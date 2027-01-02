#!/usr/bin/env python3
"""Counts-only golden decision-trace verifier for ext_verifier_trace files.

Reads one or more `ext_verifier_trace` files emitted by `eval external
--verifier-trace`, validates the finite schema, canonicalizes rows by stable
synthetic id, and emits deterministic counts-only histograms plus a SHA-256
digest over the normalized header and rows. Compare mode checks an expected
snapshot JSON without printing or accepting raw typed, expected, candidate or
context text. Record/update mode writes a snapshot only when explicitly asked.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sys
import tempfile
from collections import Counter

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import eval_verifier as ev  # noqa: E402

TRACE_SCHEMA = ev.TRACE_SCHEMA
SNAPSHOT_SCHEMA = "betterkb.eval.golden_trace.v1"
HEADER_FIELDS = ev.HEADER_FIELDS
ROW_FIELDS = ev.ROW_FIELDS
ROW_FIELD_SET = ev.ROW_FIELD_SET
BOOL_FIELDS = ev.BOOL_FIELDS
INT_FIELDS = ev.INT_FIELDS
TOKEN_RE = ev.TOKEN_RE
ID_RE = ev.ID_RE
HISTOGRAM_FIELDS = ("scope", "outcome", "gate", "gate_family", "stage", "source")
HEADER_VALUE_FIELDS = ("label", "mode", "variant", "pool", "decision", "guard")
HEADER_ROW_FIELDS = HEADER_VALUE_FIELDS + ("rows",)
DIGEST_RE = re.compile(r"^[0-9a-f]{64}$")
ABSENT = "<absent>"

EXIT_MATCH = 0
EXIT_MISMATCH = 1
EXIT_INVALID = 2


class GoldenError(Exception):
    def __init__(self, kind, message):
        super().__init__(message)
        self.kind = kind
        self.message = message


def invalid(kind, message):
    raise GoldenError(kind, message)


def canonical_json(value):
    return json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(",", ":"))


def parse_tokens_safe(body, expected_fields, where):
    out = {}
    for index, tok in enumerate(body.split()):
        if "=" not in tok:
            invalid("trace", f"{where}: token {index} has no '='")
        key, value = tok.split("=", 1)
        if key not in expected_fields:
            invalid("trace", f"{where}: token {index} has unknown field")
        if key in out:
            invalid("trace", f"{where}: duplicate field {key!r}")
        if not value or not TOKEN_RE.match(value):
            invalid("trace", f"{where}: field {key!r} is not a finite token")
        out[key] = value
    missing = [field for field in expected_fields if field not in out]
    if missing:
        invalid("trace", f"{where}: missing fields {','.join(missing)}")
    return out


def parse_int_safe(raw, field, where):
    try:
        value = int(raw)
    except ValueError:
        invalid("trace", f"{where}: field {field!r} is not an integer")
    if field != "shape_rank_delta" and value < 0:
        invalid("trace", f"{where}: field {field!r} must be non-negative")
    return value


def parse_row_values(tokens, where):
    row = {}
    for field in ROW_FIELDS:
        raw = tokens[field]
        if field in BOOL_FIELDS:
            if raw not in ("true", "false"):
                invalid("trace", f"{where}: field {field!r} is not a boolean")
            row[field] = raw == "true"
        elif field in INT_FIELDS:
            row[field] = parse_int_safe(raw, field, where)
        else:
            row[field] = raw
    if not ID_RE.match(row["id"]):
        invalid("trace", f"{where}: id is not a 16-hex synthetic hash")
    if row["scope"] not in ev.SCOPES:
        invalid("trace", f"{where}: unknown scope")
    if row["lang"] not in ev.LANGS:
        invalid("trace", f"{where}: unknown lang")
    if row["split"] not in ev.SPLITS:
        invalid("trace", f"{where}: unknown split")
    if row["outcome"] not in ev.OUTCOMES:
        invalid("trace", f"{where}: unknown outcome")
    return row


def load_trace_file(path):
    try:
        with open(path, "r", encoding="utf-8") as handle:
            text = handle.read()
    except (OSError, UnicodeError):
        invalid("trace", f"cannot read trace {path}")
    lines = [line.strip() for line in text.splitlines() if line.strip()]
    if not lines:
        invalid("trace", f"trace {path} is empty")
    header_line = lines[0]
    if not header_line.startswith("ext_verifier_trace "):
        invalid("trace", f"trace {path} line 1: not a trace header")
    header_tokens = parse_tokens_safe(
        header_line[len("ext_verifier_trace ") :],
        HEADER_FIELDS,
        f"trace {path} header",
    )
    if header_tokens["schema"] != TRACE_SCHEMA:
        invalid("trace", f"trace {path} header: unsupported schema")
    expected_rows = parse_int_safe(header_tokens["rows"], "rows", f"trace {path} header")
    rows = {}
    for line_no, line in enumerate(lines[1:], start=2):
        if not line.startswith("ext_verifier_row "):
            invalid("trace", f"trace {path} line {line_no}: not a row line")
        where = f"trace {path} line {line_no}"
        tokens = parse_tokens_safe(
            line[len("ext_verifier_row ") :], ROW_FIELD_SET, where
        )
        row = parse_row_values(tokens, where)
        if row["id"] in rows:
            invalid("trace", f"{where}: duplicate row id {row['id']}")
        rows[row["id"]] = row
    if len(rows) != expected_rows:
        invalid(
            "trace",
            f"trace {path}: header rows={expected_rows} parsed={len(rows)}",
        )
    normalized = {}
    for field in HEADER_VALUE_FIELDS:
        normalized[field] = header_tokens[field]
    normalized["rows"] = expected_rows
    return normalized, rows


def load_traces(paths):
    headers = []
    rows = {}
    for path in paths:
        header, file_rows = load_trace_file(path)
        headers.append(header)
        for row_id, row in file_rows.items():
            if row_id in rows:
                invalid("trace", f"duplicate row id {row_id} across trace files")
            rows[row_id] = row
    sorted_headers = sorted(headers, key=canonical_json)
    header_summary = {
        "schema": TRACE_SCHEMA,
        "trace_count": len(sorted_headers),
        "headers": sorted_headers,
    }
    return header_summary, rows


def build_histograms(rows_sorted):
    histograms = {}
    for field in HISTOGRAM_FIELDS:
        counts = Counter(row[field] for row in rows_sorted)
        histograms[field] = {key: counts[key] for key in sorted(counts)}
    return histograms


def compute_digest(header_summary, rows_sorted):
    payload = {
        "header": header_summary,
        "rows": [
            {field: row[field] for field in ROW_FIELDS} for row in rows_sorted
        ],
    }
    raw = canonical_json(payload).encode("utf-8")
    return hashlib.sha256(raw).hexdigest()


def build_row_map(rows_sorted):
    return {
        row["id"]: {field: row[field] for field in ROW_FIELDS if field != "id"}
        for row in rows_sorted
    }


def build_summary(paths, include_rows=True):
    header_summary, rows = load_traces(paths)
    rows_sorted = [rows[row_id] for row_id in sorted(rows)]
    summary = {
        "schema": SNAPSHOT_SCHEMA,
        "header": header_summary,
        "row_count": len(rows_sorted),
        "histograms": build_histograms(rows_sorted),
        "digest": compute_digest(header_summary, rows_sorted),
    }
    if include_rows:
        summary["rows"] = build_row_map(rows_sorted)
    return summary


def validate_finite_string(value, where):
    if not isinstance(value, str) or not value or not TOKEN_RE.match(value):
        invalid("snapshot", f"{where}: expected a finite token string")
    return value


def validate_expected_value(field, value, where):
    if field in BOOL_FIELDS:
        if not isinstance(value, bool):
            invalid("snapshot", f"{where}: field {field!r} must be a boolean")
        return value
    if field in INT_FIELDS:
        if not isinstance(value, int) or isinstance(value, bool):
            invalid("snapshot", f"{where}: field {field!r} must be an integer")
        if field != "shape_rank_delta" and value < 0:
            invalid("snapshot", f"{where}: field {field!r} must be non-negative")
        return value
    return validate_finite_string(value, f"{where}.{field}")


def validate_expected_header(header):
    if not isinstance(header, dict):
        invalid("snapshot", "header must be an object")
    allowed = {"schema", "trace_count", "headers"}
    if set(header) != allowed:
        invalid("snapshot", "header has missing or unknown fields")
    if header.get("schema") != TRACE_SCHEMA:
        invalid("snapshot", "header.schema must match trace schema")
    trace_count = header.get("trace_count")
    if not isinstance(trace_count, int) or isinstance(trace_count, bool) or trace_count < 0:
        invalid("snapshot", "header.trace_count must be a non-negative integer")
    headers = header.get("headers")
    if not isinstance(headers, list) or len(headers) != trace_count:
        invalid("snapshot", "header.headers length must match trace_count")
    for index, entry in enumerate(headers):
        where = f"header.headers[{index}]"
        if not isinstance(entry, dict) or set(entry) != set(HEADER_ROW_FIELDS):
            invalid("snapshot", f"{where} has missing or unknown fields")
        for field in HEADER_VALUE_FIELDS:
            validate_finite_string(entry[field], f"{where}.{field}")
        row_count = entry["rows"]
        if not isinstance(row_count, int) or isinstance(row_count, bool) or row_count < 0:
            invalid("snapshot", f"{where}.rows must be a non-negative integer")
    return header


def validate_expected_histograms(histograms):
    if not isinstance(histograms, dict):
        invalid("snapshot", "histograms must be an object")
    if set(histograms) != set(HISTOGRAM_FIELDS):
        invalid("snapshot", "histograms has missing or unknown dimensions")
    for dimension in HISTOGRAM_FIELDS:
        values = histograms[dimension]
        if not isinstance(values, dict):
            invalid("snapshot", f"histograms.{dimension} must be an object")
        for key, count in values.items():
            validate_finite_string(key, f"histograms.{dimension} key")
            if not isinstance(count, int) or isinstance(count, bool) or count < 0:
                invalid(
                    "snapshot",
                    f"histograms.{dimension}.{key} must be a non-negative integer",
                )
    return histograms


def validate_expected_rows(rows):
    if not isinstance(rows, dict):
        invalid("snapshot", "rows must be an object")
    allowed_fields = ROW_FIELD_SET - {"id"}
    normalized = {}
    for row_id, values in rows.items():
        if not isinstance(row_id, str) or not ID_RE.match(row_id):
            invalid("snapshot", "rows has a non-synthetic id")
        if not isinstance(values, dict) or not values:
            invalid("snapshot", f"rows.{row_id} must be a non-empty object")
        unknown = set(values) - allowed_fields
        if unknown:
            invalid("snapshot", f"rows.{row_id} has unknown fields")
        normalized[row_id] = {}
        for field in ROW_FIELDS:
            if field in values:
                normalized[row_id][field] = validate_expected_value(
                    field, values[field], f"rows.{row_id}"
                )
    return normalized


def load_expected_snapshot(path):
    try:
        with open(path, "r", encoding="utf-8") as handle:
            snapshot = json.load(handle)
    except OSError:
        invalid("snapshot", f"cannot read snapshot {path}")
    except (json.JSONDecodeError, UnicodeError):
        invalid("snapshot", f"snapshot {path} is not valid JSON")
    if not isinstance(snapshot, dict):
        invalid("snapshot", "snapshot must be an object")
    required = {"schema", "header", "row_count", "histograms", "digest"}
    allowed = required | {"rows"}
    unknown = sorted(set(snapshot) - allowed)
    if unknown:
        invalid("snapshot", "snapshot has unknown top-level fields")
    missing = sorted(required - set(snapshot))
    if missing:
        invalid("snapshot", f"snapshot missing top-level fields: {','.join(missing)}")
    if snapshot.get("schema") != SNAPSHOT_SCHEMA:
        invalid("snapshot", "snapshot schema is unsupported")
    row_count = snapshot.get("row_count")
    if not isinstance(row_count, int) or isinstance(row_count, bool) or row_count < 0:
        invalid("snapshot", "snapshot row_count must be a non-negative integer")
    digest = snapshot.get("digest")
    if not isinstance(digest, str) or not DIGEST_RE.match(digest):
        invalid("snapshot", "snapshot digest must be 64 lowercase hex characters")
    normalized = {
        "schema": snapshot["schema"],
        "header": validate_expected_header(snapshot["header"]),
        "row_count": row_count,
        "histograms": validate_expected_histograms(snapshot["histograms"]),
        "digest": digest,
    }
    header_rows = sum(entry["rows"] for entry in normalized["header"]["headers"])
    if header_rows != row_count:
        invalid("snapshot", "header row sum does not match row_count")
    if "rows" in snapshot:
        normalized["rows"] = validate_expected_rows(snapshot["rows"])
        if len(normalized["rows"]) != row_count:
            invalid("snapshot", "rows length does not match row_count")
    return normalized


def format_scalar(value):
    if value is ABSENT:
        return ABSENT
    if isinstance(value, bool):
        return "true" if value else "false"
    return str(value)


def flatten_scalars(value, prefix, out):
    if isinstance(value, dict):
        for key in sorted(value):
            flatten_scalars(value[key], f"{prefix}.{key}", out)
    elif isinstance(value, list):
        for index, item in enumerate(value):
            flatten_scalars(item, f"{prefix}[{index}]", out)
    else:
        out[prefix] = value


def add_mismatch(mismatches, field, expected, actual):
    mismatches.append({"field": field, "expected": expected, "actual": actual})


def compare_snapshots(expected, actual):
    mismatches = []
    if expected["header"] != actual["header"]:
        expected_flat = {}
        actual_flat = {}
        flatten_scalars(expected["header"], "header", expected_flat)
        flatten_scalars(actual["header"], "header", actual_flat)
        for path in sorted(set(expected_flat) | set(actual_flat)):
            want = expected_flat.get(path, ABSENT)
            got = actual_flat.get(path, ABSENT)
            if want != got:
                add_mismatch(mismatches, path, want, got)
    if expected["row_count"] != actual["row_count"]:
        add_mismatch(
            mismatches, "row_count", expected["row_count"], actual["row_count"]
        )
    for dimension in HISTOGRAM_FIELDS:
        expected_hist = expected["histograms"][dimension]
        actual_hist = actual["histograms"][dimension]
        for key in sorted(set(expected_hist) | set(actual_hist)):
            want = expected_hist.get(key, 0)
            got = actual_hist.get(key, 0)
            if want != got:
                add_mismatch(mismatches, f"histograms.{dimension}.{key}", want, got)
    if "rows" in expected:
        expected_rows = expected["rows"]
        actual_rows = actual.get("rows")
        if actual_rows is None:
            add_mismatch(mismatches, "rows", "present", ABSENT)
        else:
            for row_id in sorted(set(expected_rows) | set(actual_rows)):
                if row_id not in actual_rows:
                    add_mismatch(mismatches, f"rows.{row_id}", "present", ABSENT)
                    continue
                if row_id not in expected_rows:
                    add_mismatch(mismatches, f"rows.{row_id}", ABSENT, "present")
                    continue
                expected_values = expected_rows[row_id]
                actual_values = actual_rows[row_id]
                for field in ROW_FIELDS:
                    if field not in expected_values:
                        continue
                    want = expected_values[field]
                    got = actual_values.get(field, ABSENT)
                    if want != got:
                        add_mismatch(mismatches, f"rows.{row_id}.{field}", want, got)
    if expected["digest"] != actual["digest"]:
        add_mismatch(mismatches, "digest", expected["digest"], actual["digest"])
    return mismatches


def summary_lines(summary):
    header = summary["header"]
    lines = [
        "eval_golden_trace summary schema="
        f"{summary['schema']} traces={header['trace_count']} "
        f"row_count={summary['row_count']} digest={summary['digest']}"
    ]
    for index, entry in enumerate(header["headers"]):
        prefix = "header" if len(header["headers"]) == 1 else f"header[{index}]"
        lines.append(
            f"{prefix} label={entry['label']} mode={entry['mode']} "
            f"variant={entry['variant']} pool={entry['pool']} "
            f"decision={entry['decision']} guard={entry['guard']} rows={entry['rows']}"
        )
    for dimension in HISTOGRAM_FIELDS:
        values = summary["histograms"][dimension]
        parts = [f"{key}={values[key]}" for key in sorted(values)]
        lines.append(f"hist {dimension}" + (" " + " ".join(parts) if parts else ""))
    return lines


def write_snapshot(path, snapshot):
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(snapshot, handle, ensure_ascii=False, indent=2, sort_keys=True)
        handle.write("\n")


def write_self_test_trace(path, rows, rows_override=None, header_overrides=None):
    header = {
        "schema": TRACE_SCHEMA,
        "label": "unified-default",
        "mode": "unified",
        "variant": "default",
        "pool": "legacy",
        "decision": "staged",
        "guard": "off",
        "rows": len(rows) if rows_override is None else rows_override,
    }
    if header_overrides:
        header.update(header_overrides)
    lines = [
        "ext_verifier_trace "
        + " ".join(f"{field}={header[field]}" for field in HEADER_FIELDS)
    ]
    for row in rows:
        tokens = []
        for field in ROW_FIELDS:
            value = row[field]
            if isinstance(value, bool):
                text = "true" if value else "false"
            else:
                text = str(value)
            tokens.append(f"{field}={text}")
        lines.append("ext_verifier_row " + " ".join(tokens))
    with open(path, "w", encoding="utf-8") as handle:
        handle.write("\n".join(lines) + "\n")


def make_row(row_id, **overrides):
    row = {
        "id": row_id,
        "scope": "typo",
        "lang": "ru",
        "split": "dev",
        "outcome": "kept",
        "exact": False,
        "folded": False,
        "gate": "rank_gate",
        "gate_family": "pre_accept_filter",
        "stage": "policy_reject",
        "source": "policy_reject",
        "target_state": "no_trace",
        "has_candidate": True,
        "has_winner": False,
        "winner": "none",
        "typed_len": 8,
        "typed_known": False,
        "family": "spelling",
        "category": "mini",
        "scoring": "unified",
        "pool": "legacy",
        "taps": 0,
        "shape_status": "absent",
        "shape_active": False,
        "shape_rank_delta": 0,
        "spatial_active": False,
        "tap_state": "none",
        "deep_attempted": False,
        "deep_on_empty_attempted": False,
        "deep_on_empty_found": False,
        "deep_on_empty_reason": "absent",
        "morph_guard": False,
        "morph_point": "none",
        "guard_blocked": False,
        "evidence_active": False,
        "threshold_pass": "fail",
        "rival_pass": "no_runner",
    }
    row.update(overrides)
    return row


def expect_invalid(call, label, failures):
    try:
        call()
    except GoldenError as exc:
        if exc.kind not in ("trace", "snapshot"):
            failures.append(f"{label}: unexpected error kind {exc.kind!r}")
        if "RAW_SECRET" in exc.message or "тайна" in exc.message:
            failures.append(f"{label}: raw text leaked in error")
        return
    failures.append(f"{label}: expected invalid input")


def self_test():
    failures = []
    with tempfile.TemporaryDirectory() as tmpdir:
        rows = [
            make_row("0000000000000001"),
            make_row(
                "0000000000000002",
                scope="negative",
                outcome="negative_kept",
                gate="known_common",
                gate_family="known_guard",
                stage="known",
                source="known_common",
                has_candidate=False,
            ),
            make_row(
                "0000000000000003",
                outcome="ok",
                exact=True,
                folded=True,
                gate="accepted",
                gate_family="accepted",
                stage="unified",
                source="tier1",
                has_winner=True,
                winner="target",
                threshold_pass="pass",
                rival_pass="pass",
            ),
        ]
        trace_path = os.path.join(tmpdir, "base.trace")
        write_self_test_trace(trace_path, rows)
        summary = build_summary([trace_path])
        if summary["row_count"] != 3:
            failures.append("summary: expected row_count=3")
        if summary["histograms"]["scope"] != {"negative": 1, "typo": 2}:
            failures.append("summary: scope histogram mismatch")
        if summary["histograms"]["outcome"] != {"kept": 1, "negative_kept": 1, "ok": 1}:
            failures.append("summary: outcome histogram mismatch")
        if summary["histograms"]["gate_family"] != {"accepted": 1, "known_guard": 1, "pre_accept_filter": 1}:
            failures.append("summary: gate_family histogram mismatch")

        # Deterministic digest and row order independence.
        summary_again = build_summary([trace_path])
        if summary_again["digest"] != summary["digest"]:
            failures.append("digest: not deterministic across calls")
        reversed_path = os.path.join(tmpdir, "reversed.trace")
        write_self_test_trace(reversed_path, list(reversed(rows)))
        reversed_summary = build_summary([reversed_path])
        if reversed_summary["digest"] != summary["digest"]:
            failures.append("digest: row order changed canonical digest")
        if canonical_json(reversed_summary) != canonical_json(summary):
            failures.append("summary: row order changed normalized snapshot")

        # Multiple files: reverse file order, same canonical summary.
        other_path = os.path.join(tmpdir, "other.trace")
        write_self_test_trace(
            other_path,
            [make_row("0000000000000004", scope="protected")],
            header_overrides={"label": "unified-other"},
        )
        multi_a = build_summary([trace_path, other_path])
        multi_b = build_summary([other_path, trace_path])
        if multi_a["digest"] != multi_b["digest"]:
            failures.append("multi: file order changed canonical digest")
        if multi_a["header"]["trace_count"] != 2 or multi_a["row_count"] != 4:
            failures.append("multi: expected trace_count=2 row_count=4")

        # Record snapshot only via explicit write path, compare match.
        snapshot = build_summary([trace_path])
        snapshot_path = os.path.join(tmpdir, "expected.json")
        write_snapshot(snapshot_path, snapshot)
        expected = load_expected_snapshot(snapshot_path)
        mismatches = compare_snapshots(expected, build_summary([trace_path]))
        if mismatches:
            failures.append(f"compare: expected match, got {len(mismatches)} mismatches")
        summary_path = os.path.join(tmpdir, "summary.json")
        write_snapshot(summary_path, build_summary([trace_path], include_rows=False))
        expected_without_rows = load_expected_snapshot(summary_path)
        mismatches = compare_snapshots(
            expected_without_rows, build_summary([trace_path], include_rows=False)
        )
        if mismatches:
            failures.append("compare: expected match without rows")

        # Mismatch reporting: field/count diffs plus missing/extra per-row ids.
        changed_path = os.path.join(tmpdir, "changed.trace")
        changed_rows = [dict(row) for row in rows[:-1]]
        changed_rows.append(
            make_row(
                "0000000000000005",
                outcome="wrong",
                has_winner=True,
                winner="other",
                gate="unified_below_margin",
                gate_family="threshold",
                stage="unified",
                source="tier1",
            )
        )
        write_self_test_trace(changed_path, changed_rows)
        changed_summary = build_summary([changed_path])
        mismatches = compare_snapshots(expected, changed_summary)
        fields = {item["field"] for item in mismatches}
        required_fields = {
            "histograms.outcome.wrong",
            "histograms.gate.accepted",
            "rows.0000000000000003",
            "rows.0000000000000005",
            "digest",
        }
        missing_fields = sorted(required_fields - fields)
        if missing_fields:
            failures.append(f"mismatch: missing reported fields {missing_fields}")
        if any(item["field"] == "rows.0000000000000003" for item in mismatches):
            pass
        else:
            failures.append("mismatch: missing removed row id report")

        # Row count mismatch reporting.
        short_path = os.path.join(tmpdir, "short.trace")
        write_self_test_trace(short_path, rows[:2])
        mismatches = compare_snapshots(expected, build_summary([short_path]))
        if not any(
            item["field"] == "row_count"
            and item["expected"] == 3
            and item["actual"] == 2
            for item in mismatches
        ):
            failures.append("mismatch: missing row_count diff")

        # Header mismatch reporting.
        changed_header_path = os.path.join(tmpdir, "changed-header.trace")
        write_self_test_trace(
            changed_header_path,
            rows,
            header_overrides={"variant": "candidate", "label": "unified-candidate"},
        )
        mismatches = compare_snapshots(
            expected, build_summary([changed_header_path])
        )
        header_fields = {
            item["field"]
            for item in mismatches
            if item["field"].startswith("header.")
        }
        if "header.headers[0].variant" not in header_fields:
            failures.append("mismatch: missing header variant diff")

        # Per-row field mismatch on same id.
        mislabeled_path = os.path.join(tmpdir, "mislabeled.trace")
        mislabeled_rows = [dict(row) for row in rows]
        mislabeled_rows[0]["gate"] = "cost_limit"
        write_self_test_trace(mislabeled_path, mislabeled_rows)
        mismatches = compare_snapshots(expected, build_summary([mislabeled_path]))
        if not any(
            item["field"] == "rows.0000000000000001.gate"
            and item["expected"] == "rank_gate"
            and item["actual"] == "cost_limit"
            for item in mismatches
        ):
            failures.append("mismatch: missing per-row gate diff")

        # Malformed row/header rejection without echoing raw text.
        bad_path = os.path.join(tmpdir, "raw.trace")
        with open(bad_path, "w", encoding="utf-8") as handle:
            handle.write(
                "ext_verifier_trace schema="
                + TRACE_SCHEMA
                + " label=unified-default mode=unified variant=default "
                "pool=legacy decision=staged guard=off rows=1\n"
            )
            handle.write(
                "ext_verifier_row id=0000000000000001 scope=typo lang=ru "
                "split=dev outcome=kept exact=false folded=false gate=rank_gate "
                "gate_family=pre_accept_filter stage=policy_reject "
                "source=policy_reject target_state=no_trace has_candidate=true "
                "has_winner=false winner=none typed_len=8 typed_known=false "
                "family=spelling category=RAW_SECRET_тайна scoring=unified "
                "pool=legacy taps=0 shape_status=absent shape_active=false "
                "shape_rank_delta=0 spatial_active=false tap_state=none "
                "deep_attempted=false deep_on_empty_attempted=false "
                "deep_on_empty_found=false deep_on_empty_reason=absent "
                "morph_guard=false morph_point=none guard_blocked=false "
                "evidence_active=false threshold_pass=fail rival_pass=no_runner\n"
            )
        expect_invalid(lambda: load_trace_file(bad_path), "raw_text_token", failures)
        unknown_field_path = os.path.join(tmpdir, "unknown.trace")
        with open(unknown_field_path, "w", encoding="utf-8") as handle:
            handle.write(
                "ext_verifier_trace schema="
                + TRACE_SCHEMA
                + " label=unified-default mode=unified variant=default "
                "pool=legacy decision=staged guard=off rows=1\n"
                "ext_verifier_row id=0000000000000001 rawfield=RAW_SECRET\n"
            )
        expect_invalid(
            lambda: load_trace_file(unknown_field_path),
            "unknown_field",
            failures,
        )
        malformed_path = os.path.join(tmpdir, "malformed.trace")
        with open(malformed_path, "w", encoding="utf-8") as handle:
            handle.write("not a trace RAW_SECRET\n")
        expect_invalid(
            lambda: load_trace_file(malformed_path), "malformed_header", failures
        )
        bad_schema_path = os.path.join(tmpdir, "bad-schema.trace")
        write_self_test_trace(
            bad_schema_path,
            rows[:1],
            header_overrides={"schema": "betterkb.eval.other.v1"},
        )
        expect_invalid(
            lambda: load_trace_file(bad_schema_path), "bad_schema", failures
        )
        bad_id_path = os.path.join(tmpdir, "bad-id.trace")
        bad_id_rows = [make_row("NOT-A-HASH")]
        write_self_test_trace(bad_id_path, bad_id_rows)
        expect_invalid(lambda: load_trace_file(bad_id_path), "bad_id", failures)
        bad_row_count_path = os.path.join(tmpdir, "bad-row-count.trace")
        write_self_test_trace(bad_row_count_path, rows[:1], rows_override=2)
        expect_invalid(
            lambda: load_trace_file(bad_row_count_path), "bad_row_count", failures
        )
        duplicate_path = os.path.join(tmpdir, "duplicate.trace")
        write_self_test_trace(duplicate_path, [rows[0], rows[0]])
        expect_invalid(
            lambda: load_trace_file(duplicate_path), "duplicate_row", failures
        )
        bad_bool_path = os.path.join(tmpdir, "bad-bool.trace")
        bool_tokens = []
        for field in ROW_FIELDS:
            if field == "exact":
                text = "maybe"
            elif isinstance(rows[0][field], bool):
                text = "true" if rows[0][field] else "false"
            else:
                text = str(rows[0][field])
            bool_tokens.append(f"{field}={text}")
        with open(bad_bool_path, "w", encoding="utf-8") as handle:
            handle.write(
                "ext_verifier_trace schema="
                + TRACE_SCHEMA
                + " label=unified-default mode=unified variant=default "
                "pool=legacy decision=staged guard=off rows=1\n"
                "ext_verifier_row "
                + " ".join(bool_tokens)
                + "\n"
            )
        expect_invalid(lambda: load_trace_file(bad_bool_path), "bad_bool", failures)

        # Duplicate row id across distinct files is rejected.
        second_dup = os.path.join(tmpdir, "second-dup.trace")
        write_self_test_trace(second_dup, [rows[0]])
        expect_invalid(
            lambda: load_traces([trace_path, second_dup]),
            "duplicate_across_files",
            failures,
        )

        # Snapshot validation rejects raw or malformed payloads.
        bad_snapshot_path = os.path.join(tmpdir, "bad-snapshot.json")
        with open(bad_snapshot_path, "w", encoding="utf-8") as handle:
            handle.write('{"schema": "bad", "RAW_SECRET": "тайна"}')
        expect_invalid(
            lambda: load_expected_snapshot(bad_snapshot_path),
            "bad_snapshot",
            failures,
        )
        non_json_path = os.path.join(tmpdir, "not.json")
        with open(non_json_path, "w", encoding="utf-8") as handle:
            handle.write("RAW_SECRET тайна")
        expect_invalid(
            lambda: load_expected_snapshot(non_json_path),
            "bad_snapshot_json",
            failures,
        )

        # Counts-only outputs carry no raw markers or raw text field names.
        serialized = canonical_json(summary)
        for marker in ("RAW_SECRET", "тайна", '"typed"', '"expected"', '"candidate"', '"context"'):
            if marker in serialized:
                failures.append(f"counts-only: output leaked {marker!r}")
        rendered = "\n".join(summary_lines(summary))
        for marker in ("RAW_SECRET", "тайна"):
            if marker in rendered:
                failures.append("counts-only: text summary leaked raw marker")

    if failures:
        for failure in failures:
            print("FAIL: " + failure)
        return 1
    print("eval_golden_trace: self-test ok")
    return 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--trace",
        action="append",
        help="ext_verifier_trace file (repeat for multiple trace files)",
    )
    parser.add_argument("--expected", help="expected snapshot JSON to compare")
    parser.add_argument(
        "--record",
        "--update",
        dest="record",
        help="explicitly write expected snapshot JSON to this path",
    )
    parser.add_argument(
        "--omit-rows",
        action="store_true",
        help="omit per-row decision fields from recorded/output snapshot",
    )
    parser.add_argument(
        "--json",
        dest="json_path",
        help="write counts-only snapshot JSON for the current trace input",
    )
    parser.add_argument(
        "--max-mismatches",
        type=int,
        default=25,
        help="max mismatch lines shown on compare failure",
    )
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    if args.self_test:
        return self_test()
    if not args.trace:
        print("eval_golden_trace: --trace is required", file=sys.stderr)
        return EXIT_INVALID
    if args.max_mismatches < 0:
        print("eval_golden_trace: --max-mismatches must be non-negative", file=sys.stderr)
        return EXIT_INVALID
    if args.record and args.expected:
        print(
            "eval_golden_trace: --record/--update cannot be combined with --expected",
            file=sys.stderr,
        )
        return EXIT_INVALID
    if args.record and args.json_path:
        print(
            "eval_golden_trace: --record/--update cannot be combined with --json",
            file=sys.stderr,
        )
        return EXIT_INVALID
    include_rows = not args.omit_rows
    try:
        if args.record:
            summary = build_summary(args.trace, include_rows=include_rows)
            write_snapshot(args.record, summary)
            print(
                "eval_golden_trace verdict=RECORDED "
                f"path={args.record} row_count={summary['row_count']} "
                f"digest={summary['digest']}"
            )
            return EXIT_MATCH
        if args.expected:
            expected = load_expected_snapshot(args.expected)
            need_rows = "rows" in expected
            summary = build_summary(args.trace, include_rows=need_rows)
            if args.json_path:
                actual_snapshot = build_summary(args.trace, include_rows=include_rows)
                write_snapshot(args.json_path, actual_snapshot)
            mismatches = compare_snapshots(expected, summary)
            if mismatches:
                shown = mismatches[: args.max_mismatches]
                print(
                    "eval_golden_trace verdict=MISMATCH "
                    f"mismatch_count={len(mismatches)} shown={len(shown)}"
                )
                for item in shown:
                    print(
                        f"mismatch field={item['field']} "
                        f"expected={format_scalar(item['expected'])} "
                        f"actual={format_scalar(item['actual'])}"
                    )
                if len(mismatches) > len(shown):
                    print(
                        f"eval_golden_trace more_mismatches={len(mismatches) - len(shown)}"
                    )
                return EXIT_MISMATCH
            print(
                "eval_golden_trace verdict=MATCH "
                f"row_count={summary['row_count']} digest={summary['digest']}"
            )
            return EXIT_MATCH
        summary = build_summary(args.trace, include_rows=include_rows)
        if args.json_path:
            write_snapshot(args.json_path, summary)
        for line in summary_lines(summary):
            print(line)
        return EXIT_MATCH
    except GoldenError as exc:
        print(
            f"eval_golden_trace verdict=GOLDEN_INVALID kind={exc.kind} "
            f"error={exc.message}",
            file=sys.stderr,
        )
        return EXIT_INVALID


if __name__ == "__main__":
    sys.exit(main())
