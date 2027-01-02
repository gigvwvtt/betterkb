#!/usr/bin/env python3
"""Expected-change verifier for counts-only eval external traces.

Compares baseline and candidate `ext_verifier_row` traces against a
machine-readable hypothesis spec. The verifier checks mechanism activation
first, then per-row expected outcome transitions, hard invariants and
unexpected flips, and reports counts-only reasons with synthetic row ids.
No raw typed, expected, candidate or context text is accepted or emitted.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
import tempfile
from collections import Counter, defaultdict

SPEC_SCHEMA = "betterkb.eval.verifier.v1"
TRACE_SCHEMA = "betterkb.eval.verifier_trace.v1"
RESULT_SCHEMA = "betterkb.eval.verifier_result.v1"

SCOPES = ("typo", "context", "context_v2", "negative", "hard_negative", "protected")
OUTCOMES = ("ok", "kept", "wrong", "negative_kept", "false_correction")
SPLITS = ("dev", "val", "test")
LANGS = ("ru", "en")

BOOL_FIELDS = {
    "exact",
    "folded",
    "has_candidate",
    "has_winner",
    "typed_known",
    "shape_active",
    "spatial_active",
    "deep_attempted",
    "deep_on_empty_attempted",
    "deep_on_empty_found",
    "morph_guard",
    "guard_blocked",
    "evidence_active",
}
INT_FIELDS = {"typed_len", "taps", "shape_rank_delta"}
HEADER_FIELDS = ("schema", "label", "mode", "variant", "pool", "decision", "guard", "rows")
ROW_FIELDS = (
    "id",
    "scope",
    "lang",
    "split",
    "outcome",
    "exact",
    "folded",
    "gate",
    "gate_family",
    "stage",
    "source",
    "target_state",
    "has_candidate",
    "has_winner",
    "winner",
    "typed_len",
    "typed_known",
    "family",
    "category",
    "scoring",
    "pool",
    "taps",
    "shape_status",
    "shape_active",
    "shape_rank_delta",
    "spatial_active",
    "tap_state",
    "deep_attempted",
    "deep_on_empty_attempted",
    "deep_on_empty_found",
    "deep_on_empty_reason",
    "morph_guard",
    "morph_point",
    "guard_blocked",
    "evidence_active",
    "threshold_pass",
    "rival_pass",
)
ROW_FIELD_SET = set(ROW_FIELDS)
TOKEN_RE = re.compile(r"^[A-Za-z0-9_.-]+$")
ID_RE = re.compile(r"^[0-9a-f]{16}$")

SCOPE_NOTE = (
    "counts-only offline fixture evaluation over dev/val rows; raw fixture "
    "text is never emitted and this is not a real IME, tap or device measurement"
)

VERDICT_EXIT = {
    "PASS_EXPECTED_CHANGE": 0,
    "REJECT_MECHANISM_NOT_ACTIVE": 1,
    "REJECT_NO_EXPECTED_CHANGE": 1,
    "REJECT_TRADEOFF": 1,
    "REJECT_REGRESSION": 1,
    "REJECT_UNEXPECTED_FLIPS": 1,
    "VERIFY_INVALID": 2,
}


class VerifierError(Exception):
    def __init__(self, kind, message):
        super().__init__(message)
        self.kind = kind
        self.message = message


def invalid(kind, message):
    raise VerifierError(kind, message)


def parse_tokens(line, expected_fields, where):
    out = {}
    for tok in line.split():
        if "=" not in tok:
            invalid("trace", f"{where}: token without '=': {tok!r}")
        key, value = tok.split("=", 1)
        if key not in expected_fields:
            invalid("trace", f"{where}: unknown field {key!r}")
        if key in out:
            invalid("trace", f"{where}: duplicate field {key!r}")
        if not value or not TOKEN_RE.match(value):
            invalid(
                "trace",
                f"{where}: field {key!r} has a non-finite or raw-text value",
            )
        out[key] = value
    missing = [f for f in expected_fields if f not in out]
    if missing:
        invalid("trace", f"{where}: missing fields {','.join(sorted(missing))}")
    return out


def parse_row(tokens, where):
    row = {}
    for key in ROW_FIELDS:
        raw = tokens[key]
        if key in BOOL_FIELDS:
            if raw not in ("true", "false"):
                invalid("trace", f"{where}: field {key!r} is not a boolean")
            row[key] = raw == "true"
        elif key in INT_FIELDS:
            try:
                value = int(raw)
            except ValueError:
                invalid("trace", f"{where}: field {key!r} is not an integer")
            if key != "shape_rank_delta" and value < 0:
                invalid("trace", f"{where}: field {key!r} must be non-negative")
            row[key] = value
        else:
            row[key] = raw
    if not ID_RE.match(row["id"]):
        invalid("trace", f"{where}: id is not a 16-hex synthetic hash")
    if row["scope"] not in SCOPES:
        invalid("trace", f"{where}: unknown scope {row['scope']!r}")
    if row["lang"] not in LANGS:
        invalid("trace", f"{where}: unknown lang {row['lang']!r}")
    if row["split"] not in SPLITS:
        invalid("trace", f"{where}: unknown split {row['split']!r}")
    if row["outcome"] not in OUTCOMES:
        invalid("trace", f"{where}: unknown outcome {row['outcome']!r}")
    return row


def load_trace(path):
    try:
        with open(path, "r", encoding="utf-8") as handle:
            lines = [line.strip() for line in handle if line.strip()]
    except OSError as exc:
        invalid("trace", f"cannot read trace {path}: {exc}")
    if not lines:
        invalid("trace", f"trace {path} is empty")
    header_line = lines[0]
    if not header_line.startswith("ext_verifier_trace "):
        invalid("trace", f"trace {path}: first line is not a trace header")
    header_tokens = parse_tokens(
        header_line[len("ext_verifier_trace ") :], HEADER_FIELDS, f"trace {path} header"
    )
    if header_tokens["schema"] != TRACE_SCHEMA:
        invalid("trace", f"trace {path}: unsupported schema {header_tokens['schema']!r}")
    try:
        expected_rows = int(header_tokens["rows"])
    except ValueError:
        invalid("trace", f"trace {path}: header rows is not an integer")
    rows = {}
    order = []
    for index, line in enumerate(lines[1:], start=2):
        if not line.startswith("ext_verifier_row "):
            invalid("trace", f"trace {path} line {index}: expected ext_verifier_row")
        tokens = parse_tokens(
            line[len("ext_verifier_row ") :], ROW_FIELD_SET, f"trace {path} line {index}"
        )
        row = parse_row(tokens, f"trace {path} line {index}")
        if row["id"] in rows:
            invalid("trace", f"trace {path} line {index}: duplicate row id {row['id']}")
        rows[row["id"]] = row
        order.append(row["id"])
    if len(rows) != expected_rows:
        invalid(
            "trace",
            f"trace {path}: header rows={expected_rows} but parsed {len(rows)} rows",
        )
    return {"header": header_tokens, "rows": rows, "order": order, "path": path}


def safe_name(value, where):
    if not isinstance(value, str) or not value or not TOKEN_RE.match(value):
        invalid("spec", f"{where}: expected a finite token string")
    return value


def validate_selector(selector, where):
    if not isinstance(selector, dict):
        invalid("spec", f"{where}: selector must be an object")
    for field, condition in selector.items():
        if field not in ROW_FIELD_SET:
            invalid("spec", f"{where}: unknown selector field {field!r}")
        if isinstance(condition, dict):
            allowed_ops = {"eq", "ne", "in", "not_in", "gte", "gt", "lte", "lt"}
            if not condition:
                invalid("spec", f"{where}: empty condition for {field!r}")
            for op, operand in condition.items():
                if op not in allowed_ops:
                    invalid("spec", f"{where}: unknown operator {op!r} for {field!r}")
                if op in ("in", "not_in") and not isinstance(operand, list):
                    invalid("spec", f"{where}: operator {op!r} requires a list")
        elif isinstance(condition, list):
            if not condition:
                invalid("spec", f"{where}: empty list for {field!r}")
        elif not isinstance(condition, (str, int, float, bool)):
            invalid("spec", f"{where}: invalid condition for {field!r}")


def load_spec(path, include_test=False):
    try:
        with open(path, "r", encoding="utf-8") as handle:
            spec = json.load(handle)
    except OSError as exc:
        invalid("spec", f"cannot read spec {path}: {exc}")
    except json.JSONDecodeError as exc:
        invalid("spec", f"spec {path} is not valid JSON: {exc}")
    if not isinstance(spec, dict):
        invalid("spec", "spec must be a JSON object")
    allowed_top = {
        "schema",
        "name",
        "description",
        "provenance",
        "baseline",
        "candidate",
        "selection",
        "mechanism",
        "expected_change",
        "invariants",
        "unexpected_flips",
    }
    unknown_top = sorted(set(spec) - allowed_top)
    if unknown_top:
        invalid("spec", f"unknown top-level fields: {unknown_top}")
    if spec.get("schema") != SPEC_SCHEMA:
        invalid("spec", f"schema must be {SPEC_SCHEMA!r}")
    safe_name(spec.get("name"), "name")
    for key in ("baseline", "candidate"):
        side = spec.get(key)
        if not isinstance(side, dict):
            invalid("spec", f"{key} must be an object")
        allowed_side = {"label", "mode", "variant", "pool", "decision", "guard"}
        unknown_side = sorted(set(side) - allowed_side)
        if unknown_side:
            invalid("spec", f"{key} has unknown fields: {unknown_side}")
        if "label" not in side:
            invalid("spec", f"{key}.label is required")
        for field in allowed_side:
            if field in side:
                safe_name(side[field], f"{key}.{field}")
    selection = spec.get("selection", {})
    if not isinstance(selection, dict):
        invalid("spec", "selection must be an object")
    unknown_sel = sorted(set(selection) - {"splits", "scopes", "langs"})
    if unknown_sel:
        invalid("spec", f"selection has unknown fields: {unknown_sel}")
    splits = selection.get("splits", ["dev", "val"])
    if not isinstance(splits, list) or not splits:
        invalid("spec", "selection.splits must be a non-empty list")
    for split in splits:
        if split not in SPLITS:
            invalid("spec", f"selection.splits has unknown split {split!r}")
    if "test" in splits and not include_test:
        invalid("spec", "test split requires --include-test (excluded by default)")
    scopes = selection.get("scopes", list(SCOPES))
    if not isinstance(scopes, list) or not scopes:
        invalid("spec", "selection.scopes must be a non-empty list")
    for scope in scopes:
        if scope not in SCOPES:
            invalid("spec", f"selection.scopes has unknown scope {scope!r}")
    langs = selection.get("langs", list(LANGS))
    if not isinstance(langs, list) or not langs:
        invalid("spec", "selection.langs must be a non-empty list")
    for lang in langs:
        if lang not in LANGS:
            invalid("spec", f"selection.langs has unknown lang {lang!r}")

    mechanism = spec.get("mechanism")
    if mechanism is not None:
        if not isinstance(mechanism, dict):
            invalid("spec", "mechanism must be an object")
        unknown_mech = sorted(set(mechanism) - {"name", "activation", "row_active_field"})
        if unknown_mech:
            invalid("spec", f"mechanism has unknown fields: {unknown_mech}")
        if "name" in mechanism:
            safe_name(mechanism["name"], "mechanism.name")
        if "row_active_field" in mechanism:
            if mechanism["row_active_field"] not in ROW_FIELD_SET:
                invalid("spec", "mechanism.row_active_field is not a trace field")
        activation = mechanism.get("activation")
        if not isinstance(activation, list) or not activation:
            invalid("spec", "mechanism.activation must be a non-empty list")
        for index, constraint in enumerate(activation):
            where = f"mechanism.activation[{index}]"
            if not isinstance(constraint, dict):
                invalid("spec", f"{where} must be an object")
            allowed_c = {
                "id",
                "field",
                "agg",
                "op",
                "value",
                "equals",
                "reason",
                "detail_by",
            }
            unknown_c = sorted(set(constraint) - allowed_c)
            if unknown_c:
                invalid("spec", f"{where} has unknown fields: {unknown_c}")
            if constraint.get("field") not in ROW_FIELD_SET:
                invalid("spec", f"{where}.field is not a trace field")
            if constraint.get("agg") not in (
                "sum",
                "count_true",
                "count_eq",
                "max",
                "min",
                "distinct_count",
            ):
                invalid("spec", f"{where}.agg is not supported")
            if constraint.get("op") not in (">", ">=", "<", "<=", "==", "!="):
                invalid("spec", f"{where}.op is not supported")
            if not isinstance(constraint.get("value"), (int, float)) or isinstance(
                constraint.get("value"), bool
            ):
                invalid("spec", f"{where}.value must be numeric")
            if constraint["agg"] == "count_eq" and "equals" not in constraint:
                invalid("spec", f"{where}: count_eq requires equals")
            if "detail_by" in constraint:
                details = constraint["detail_by"]
                if not isinstance(details, list):
                    invalid("spec", f"{where}.detail_by must be a list")
                for field in details:
                    if field not in ROW_FIELD_SET:
                        invalid("spec", f"{where}.detail_by has unknown field {field!r}")

    expected_change = spec.get("expected_change")
    if not isinstance(expected_change, dict):
        invalid("spec", "expected_change is required and must be an object")
    allowed_ec = {
        "description",
        "selector",
        "require",
        "min_expected_rows",
        "min_achieved",
    }
    unknown_ec = sorted(set(expected_change) - allowed_ec)
    if unknown_ec:
        invalid("spec", f"expected_change has unknown fields: {unknown_ec}")
    if "selector" not in expected_change:
        invalid("spec", "expected_change.selector is required")
    validate_selector(expected_change["selector"], "expected_change.selector")
    if "require" not in expected_change:
        invalid("spec", "expected_change.require is required")
    validate_selector(expected_change["require"], "expected_change.require")
    for key in ("min_expected_rows", "min_achieved"):
        if key in expected_change:
            value = expected_change[key]
            if not isinstance(value, int) or isinstance(value, bool) or value < 0:
                invalid("spec", f"expected_change.{key} must be a non-negative integer")

    invariants = spec.get("invariants", {})
    if not isinstance(invariants, dict):
        invalid("spec", "invariants must be an object")
    allowed_inv = {
        "max_recall_drop",
        "max_wrong_delta",
        "max_false_correction_delta",
        "per_scope",
    }
    unknown_inv = sorted(set(invariants) - allowed_inv)
    if unknown_inv:
        invalid("spec", f"invariants has unknown fields: {unknown_inv}")
    for key in ("max_recall_drop", "max_wrong_delta", "max_false_correction_delta"):
        if key in invariants:
            value = invariants[key]
            if not isinstance(value, int) or isinstance(value, bool) or value < 0:
                invalid("spec", f"invariants.{key} must be a non-negative integer")
    if "per_scope" in invariants:
        per_scope = invariants["per_scope"]
        if not isinstance(per_scope, dict):
            invalid("spec", "invariants.per_scope must be an object")
        for scope, values in per_scope.items():
            if scope not in SCOPES:
                invalid("spec", f"invariants.per_scope has unknown scope {scope!r}")
            if not isinstance(values, dict):
                invalid("spec", f"invariants.per_scope.{scope} must be an object")
            unknown_s = sorted(
                set(values)
                - {
                    "max_recall_drop",
                    "max_wrong_delta",
                    "max_false_correction_delta",
                }
            )
            if unknown_s:
                invalid("spec", f"invariants.per_scope.{scope} has unknown fields {unknown_s}")
            for key, value in values.items():
                if not isinstance(value, int) or isinstance(value, bool) or value < 0:
                    invalid("spec", f"invariants.per_scope.{scope}.{key} must be >= 0")

    unexpected = spec.get("unexpected_flips", {})
    if not isinstance(unexpected, dict):
        invalid("spec", "unexpected_flips must be an object")
    unknown_u = sorted(set(unexpected) - {"max", "allow"})
    if unknown_u:
        invalid("spec", f"unexpected_flips has unknown fields: {unknown_u}")
    if "max" in unexpected:
        value = unexpected["max"]
        if not isinstance(value, int) or isinstance(value, bool) or value < 0:
            invalid("spec", "unexpected_flips.max must be a non-negative integer")
    if "allow" in unexpected:
        allow = unexpected["allow"]
        if not isinstance(allow, list):
            invalid("spec", "unexpected_flips.allow must be a list")
        for index, entry in enumerate(allow):
            where = f"unexpected_flips.allow[{index}]"
            if not isinstance(entry, dict):
                invalid("spec", f"{where} must be an object")
            unknown_e = sorted(set(entry) - {"baseline", "candidate"})
            if unknown_e:
                invalid("spec", f"{where} has unknown fields {unknown_e}")
            if not entry or "baseline" not in entry:
                invalid("spec", f"{where} requires a baseline selector")
            if "baseline" in entry:
                validate_selector(entry["baseline"], f"{where}.baseline")
            if "candidate" in entry:
                validate_selector(entry["candidate"], f"{where}.candidate")
    return spec


def row_value_equals(row_value, expected):
    if isinstance(expected, bool):
        return isinstance(row_value, bool) and row_value == expected
    if isinstance(expected, (int, float)) and not isinstance(expected, bool):
        if isinstance(row_value, bool):
            return row_value == expected
        if isinstance(row_value, (int, float)):
            return float(row_value) == float(expected)
        return False
    return str(row_value) == str(expected)


def match_condition(value, condition):
    if isinstance(condition, list):
        return any(row_value_equals(value, item) for item in condition)
    if isinstance(condition, dict):
        for op, operand in condition.items():
            if op == "eq" and not row_value_equals(value, operand):
                return False
            if op == "ne" and row_value_equals(value, operand):
                return False
            if op == "in" and not any(row_value_equals(value, item) for item in operand):
                return False
            if op == "not_in" and any(row_value_equals(value, item) for item in operand):
                return False
            if op in ("gte", "gt", "lte", "lt"):
                if isinstance(value, bool) or not isinstance(value, (int, float)):
                    return False
                if op == "gte" and not value >= operand:
                    return False
                if op == "gt" and not value > operand:
                    return False
                if op == "lte" and not value <= operand:
                    return False
                if op == "lt" and not value < operand:
                    return False
        return True
    return row_value_equals(value, condition)


def row_matches(row, selector):
    for field, condition in selector.items():
        if not match_condition(row[field], condition):
            return False
    return True


def numeric_value(row_value):
    if isinstance(row_value, bool):
        return 1.0 if row_value else 0.0
    if isinstance(row_value, (int, float)):
        return float(row_value)
    if row_value == "true":
        return 1.0
    return 0.0


def constraint_equals(row_value, equals):
    if isinstance(equals, bool):
        return isinstance(row_value, bool) and row_value == equals
    if isinstance(equals, (int, float)) and not isinstance(equals, bool):
        if isinstance(row_value, bool):
            return False
        if isinstance(row_value, (int, float)):
            return float(row_value) == float(equals)
        return False
    return str(row_value) == str(equals)


def aggregate_rows(rows, constraint):
    field = constraint["field"]
    agg = constraint["agg"]
    if agg == "sum":
        return sum(numeric_value(row[field]) for row in rows)
    if agg == "count_true":
        return sum(1 for row in rows if numeric_value(row[field]) != 0.0)
    if agg == "count_eq":
        return sum(1 for row in rows if constraint_equals(row[field], constraint["equals"]))
    if agg == "distinct_count":
        return len({row[field] for row in rows})
    values = [numeric_value(row[field]) for row in rows]
    if not values:
        return 0.0
    if agg == "max":
        return max(values)
    if agg == "min":
        return min(values)
    invalid("spec", f"unsupported aggregation {agg!r}")


def compare_value(actual, op, required):
    if op == ">":
        return actual > required
    if op == ">=":
        return actual >= required
    if op == "<":
        return actual < required
    if op == "<=":
        return actual <= required
    if op == "==":
        return actual == required
    if op == "!=":
        return actual != required
    invalid("spec", f"unsupported op {op!r}")


def format_number(value):
    if isinstance(value, float) and value.is_integer():
        return str(int(value))
    return str(value)


def distribution(rows, field):
    counts = Counter(str(row[field]).lower() if isinstance(row[field], bool) else str(row[field]) for row in rows)
    return [[key, counts[key]] for key in sorted(counts)]


def outcome_counts(rows):
    counts = {outcome: 0 for outcome in OUTCOMES}
    folded_only = 0
    for row in rows:
        counts[row["outcome"]] += 1
        if row["outcome"] == "ok" and row["folded"] and not row["exact"]:
            folded_only += 1
    return counts, folded_only


def scope_rows(rows_by_id, ids):
    by_scope = defaultdict(list)
    for row_id in ids:
        row = rows_by_id[row_id]
        by_scope[row["scope"]].append(row)
    return by_scope


def compare_header(spec_side, header, side_name):
    if spec_side["label"] != header["label"]:
        invalid(
            "spec",
            f"{side_name}.label={spec_side['label']!r} does not match trace label={header['label']!r}",
        )
    for key in ("mode", "variant", "pool", "decision", "guard"):
        if key in spec_side and spec_side[key] != header[key]:
            invalid(
                "spec",
                f"{side_name}.{key}={spec_side[key]!r} does not match trace {key}={header[key]!r}",
            )


def format_outcome_table(baseline_rows, candidate_rows, baseline_by_scope, candidate_by_scope):
    scopes = sorted(set(baseline_by_scope) | set(candidate_by_scope))
    header = f"{'scope':<14} {'base ok/kept/wrong/neg_kept/false':<36} {'cand ok/kept/wrong/neg_kept/false':<36} delta"
    lines = [header]
    for scope in scopes + ["all"]:
        if scope == "all":
            base_counts, base_folded = outcome_counts(baseline_rows)
            cand_counts, cand_folded = outcome_counts(candidate_rows)
        else:
            base_counts, base_folded = outcome_counts(baseline_by_scope.get(scope, []))
            cand_counts, cand_folded = outcome_counts(candidate_by_scope.get(scope, []))
        base_text = f"{base_counts['ok']}({base_folded})/{base_counts['kept']}/{base_counts['wrong']}/{base_counts['negative_kept']}/{base_counts['false_correction']}"
        cand_text = f"{cand_counts['ok']}({cand_folded})/{cand_counts['kept']}/{cand_counts['wrong']}/{cand_counts['negative_kept']}/{cand_counts['false_correction']}"
        delta_text = (
            f"ok={cand_counts['ok'] - base_counts['ok']:+d}"
            f" kept={cand_counts['kept'] - base_counts['kept']:+d}"
            f" wrong={cand_counts['wrong'] - base_counts['wrong']:+d}"
            f" neg_kept={cand_counts['negative_kept'] - base_counts['negative_kept']:+d}"
            f" false={cand_counts['false_correction'] - base_counts['false_correction']:+d}"
        )
        lines.append(f"{scope:<14} {base_text:<36} {cand_text:<36} {delta_text}")
    lines.append("values are ok(folded-only)/kept/wrong/negative_kept/false_correction")
    return lines


def row_summary(row):
    return (
        f"id={row['id']} scope={row['scope']} lang={row['lang']} split={row['split']} "
        f"family={row['family']} category={row['category']} outcome={row['outcome']} "
        f"gate={row['gate']} gate_family={row['gate_family']} stage={row['stage']} "
        f"source={row['source']} target_state={row['target_state']} "
        f"guard_blocked={'true' if row['guard_blocked'] else 'false'} "
        f"winner={row['winner']} taps={row['taps']} shape_status={row['shape_status']} "
        f"shape_active={'true' if row['shape_active'] else 'false'}"
    )


def summarize_false_and_wrong(ids, base_rows, cand_rows):
    new_false = []
    resolved_false = []
    new_wrong = []
    resolved_wrong = []
    for row_id in ids:
        b = base_rows[row_id]
        c = cand_rows[row_id]
        if c["outcome"] == "false_correction" and b["outcome"] != "false_correction":
            new_false.append((row_id, b, c))
        if b["outcome"] == "false_correction" and c["outcome"] != "false_correction":
            resolved_false.append((row_id, b, c))
        if c["outcome"] == "wrong" and b["outcome"] != "wrong":
            new_wrong.append((row_id, b, c))
        if b["outcome"] == "wrong" and c["outcome"] != "wrong":
            resolved_wrong.append((row_id, b, c))
    return new_false, resolved_false, new_wrong, resolved_wrong


def branch_groups(items, baseline_side=True):
    counts = Counter()
    for _, b, c in items:
        row = c
        key = (
            b["outcome"],
            c["outcome"],
            row["scope"],
            row["gate"],
            row["gate_family"],
            row["stage"],
            row["source"],
            "true" if row["guard_blocked"] else "false",
        )
        counts[key] += 1
    out = []
    for key, count in sorted(counts.items(), key=lambda item: (-item[1], item[0])):
        out.append(
            {
                "baseline_outcome": key[0],
                "candidate_outcome": key[1],
                "scope": key[2],
                "gate": key[3],
                "gate_family": key[4],
                "stage": key[5],
                "source": key[6],
                "guard_blocked": key[7] == "true",
                "count": count,
            }
        )
    return out


def evaluate_trace_pair(baseline_path, candidate_path, spec_path, include_test=False, max_rows=25):
    spec = load_spec(spec_path, include_test=include_test)
    base_trace = load_trace(baseline_path)
    cand_trace = load_trace(candidate_path)
    compare_header(spec["baseline"], base_trace["header"], "baseline")
    compare_header(spec["candidate"], cand_trace["header"], "candidate")

    selection = spec.get("selection", {})
    splits = set(selection.get("splits", ["dev", "val"]))
    scopes = set(selection.get("scopes", list(SCOPES)))
    langs = set(selection.get("langs", list(LANGS)))

    def select(trace):
        selected = []
        excluded_test = 0
        for row_id in trace["order"]:
            row = trace["rows"][row_id]
            if row["split"] in splits and row["scope"] in scopes and row["lang"] in langs:
                selected.append(row_id)
            elif row["split"] == "test":
                excluded_test += 1
        return sorted(selected), excluded_test

    base_ids, base_excluded_test = select(base_trace)
    cand_ids, cand_excluded_test = select(cand_trace)
    if not base_ids:
        invalid("trace", "baseline selection is empty")
    if set(base_ids) != set(cand_ids):
        missing = sorted(set(base_ids) - set(cand_ids))[:5]
        extra = sorted(set(cand_ids) - set(base_ids))[:5]
        invalid(
            "trace",
            f"baseline and candidate row sets differ: missing={len(set(base_ids) - set(cand_ids))} "
            f"extra={len(set(cand_ids) - set(base_ids))} sample_missing={missing} sample_extra={extra}",
        )

    base_rows = base_trace["rows"]
    cand_rows = cand_trace["rows"]
    base_by_scope = scope_rows(base_rows, base_ids)
    cand_by_scope = scope_rows(cand_rows, base_ids)

    result = {
        "schema": RESULT_SCHEMA,
        "spec": spec["name"],
        "description": spec.get("description", ""),
        "provenance": spec.get("provenance", ""),
        "verdict": "VERIFY_INVALID",
        "exit_code": 2,
        "scope_note": SCOPE_NOTE,
        "baseline": {
            "label": base_trace["header"]["label"],
            "mode": base_trace["header"]["mode"],
            "variant": base_trace["header"]["variant"],
            "pool": base_trace["header"]["pool"],
            "decision": base_trace["header"]["decision"],
            "guard": base_trace["header"]["guard"],
            "selected_rows": len(base_ids),
            "excluded_test_rows": base_excluded_test,
        },
        "candidate": {
            "label": cand_trace["header"]["label"],
            "mode": cand_trace["header"]["mode"],
            "variant": cand_trace["header"]["variant"],
            "pool": cand_trace["header"]["pool"],
            "decision": cand_trace["header"]["decision"],
            "guard": cand_trace["header"]["guard"],
            "selected_rows": len(cand_ids),
            "excluded_test_rows": cand_excluded_test,
        },
    }

    mechanism = spec.get("mechanism")
    activation_results = []
    activation_failures = []
    if mechanism:
        for constraint in mechanism["activation"]:
            actual = aggregate_rows([cand_rows[row_id] for row_id in base_ids], constraint)
            passed = compare_value(actual, constraint["op"], constraint["value"])
            detail = {}
            for field in constraint.get("detail_by", []):
                detail[field] = distribution([cand_rows[row_id] for row_id in base_ids], field)
            entry = {
                "id": constraint.get("id", constraint["field"]),
                "field": constraint["field"],
                "agg": constraint["agg"],
                "op": constraint["op"],
                "required": constraint["value"],
                "actual": actual,
                "passed": passed,
                "reason": constraint.get("reason", "activation_failed"),
                "detail": detail,
            }
            if "equals" in constraint:
                entry["equals"] = constraint["equals"]
            activation_results.append(entry)
            if not passed:
                activation_failures.append(entry)

    base_counts_all, base_folded_all = outcome_counts([base_rows[row_id] for row_id in base_ids])
    cand_counts_all, cand_folded_all = outcome_counts([cand_rows[row_id] for row_id in base_ids])
    outcome_table = format_outcome_table(
        [base_rows[row_id] for row_id in base_ids],
        [cand_rows[row_id] for row_id in base_ids],
        base_by_scope,
        cand_by_scope,
    )
    result["activation"] = {
        "mechanism": mechanism.get("name", "unnamed") if mechanism else "",
        "constraints": activation_results,
        "failed": activation_failures,
        "outcome_comparison_used": False if activation_failures else True,
    }
    result["outcomes"] = {
        "baseline_all": base_counts_all,
        "candidate_all": cand_counts_all,
        "baseline_folded_only_ok": base_folded_all,
        "candidate_folded_only_ok": cand_folded_all,
        "scopes": {
            scope: {
                "rows": len(base_by_scope.get(scope, [])),
                "baseline": outcome_counts(base_by_scope.get(scope, []))[0],
                "candidate": outcome_counts(cand_by_scope.get(scope, []))[0],
            }
            for scope in sorted(set(base_by_scope) | set(cand_by_scope))
        },
        "table": outcome_table,
    }

    new_false, resolved_false, new_wrong, resolved_wrong = summarize_false_and_wrong(
        base_ids, base_rows, cand_rows
    )
    false_wrong_summary = {
        "new_false_corrections": len(new_false),
        "resolved_false_corrections": len(resolved_false),
        "new_wrong_rewrites": len(new_wrong),
        "resolved_wrong_rewrites": len(resolved_wrong),
        "new_false_branch_groups": branch_groups(new_false),
        "new_wrong_branch_groups": branch_groups(new_wrong),
        "new_false_rows": [row_summary(c) for _, _, c in new_false],
        "new_wrong_rows": [row_summary(c) for _, _, c in new_wrong],
    }
    result["false_and_wrong"] = false_wrong_summary

    if activation_failures:
        result["verdict"] = "REJECT_MECHANISM_NOT_ACTIVE"
        result["exit_code"] = 1
        reasons = []
        for entry in activation_failures:
            detail_text = ""
            if entry["detail"]:
                detail_text = "; details: " + ", ".join(
                    f"{field}={dist}" for field, dist in entry["detail"].items()
                )
            reasons.append(
                f"{entry['id']}: {entry['field']}.{entry['agg']}={format_number(entry['actual'])} "
                f"required {entry['op']} {format_number(entry['required'])} "
                f"(reason={entry['reason']}){detail_text}"
            )
        result["reasons"] = reasons
        result["plain_summary"] = (
            f"Mechanism {result['activation']['mechanism']} did not activate on the eval path "
            f"({'; '.join(reasons)}). The verdict was decided from activation before outcome "
            "deltas; rows that should have changed stayed on their baseline outcome because the "
            "mechanism input branch never ran. On these offline fixtures a user sees no effect "
            "from this mechanism. Check the input path (taps/shape/spatial signal) before "
            "comparing counters. Offline fixture check only; not verified on real IME/tap/device path."
        )
        result["human_lines"] = build_human_lines(result, max_rows)
        return result

    expected_change = spec["expected_change"]
    selector = expected_change["selector"]
    require = expected_change["require"]
    min_expected_rows = expected_change.get("min_expected_rows", 1)
    min_achieved = expected_change.get("min_achieved", 1)

    expected_ids = [row_id for row_id in base_ids if row_matches(base_rows[row_id], selector)]
    achieved_ids = []
    not_achieved_ids = []
    not_achieved_reasons = Counter()
    not_achieved_rows = []
    row_active_field = (mechanism or {}).get("row_active_field")
    for row_id in expected_ids:
        b = base_rows[row_id]
        c = cand_rows[row_id]
        if c["outcome"] != b["outcome"] and row_matches(c, require):
            achieved_ids.append(row_id)
        else:
            not_achieved_ids.append(row_id)
            prefix = ""
            if row_active_field and row_active_field in c:
                active_value = c[row_active_field]
                if active_value in (False, 0, "false"):
                    prefix = "mechanism_inactive_row:"
            if c["outcome"] == b["outcome"]:
                if c["outcome"] == "kept":
                    if not c["has_candidate"] and c["target_state"] in ("no_trace", "none"):
                        base_reason = "still_kept_no_candidate_or_trace"
                    elif c["guard_blocked"]:
                        base_reason = (
                            f"still_kept_guard_blocked:{c['gate_family']}:{c['gate']}:"
                            f"{c['stage']}:{c['source']}"
                        )
                    elif c["target_state"] == "no_trace":
                        base_reason = (
                            f"still_kept_no_trace:{c['gate']}:{c['gate_family']}:"
                            f"{c['stage']}:{c['source']}"
                        )
                    else:
                        base_reason = (
                            f"still_kept_gate:{c['gate']}:{c['gate_family']}:"
                            f"{c['stage']}:{c['source']}:{c['target_state']}"
                        )
                elif c["outcome"] == "negative_kept":
                    base_reason = f"still_negative_kept:{c['gate']}:{c['gate_family']}"
                else:
                    base_reason = f"still_{c['outcome']}:{c['gate']}:{c['gate_family']}"
            else:
                base_reason = (
                    f"changed_to_{c['outcome']}:{c['gate']}:{c['gate_family']}:"
                    f"{c['stage']}:{c['source']}"
                )
            reason = prefix + base_reason
            not_achieved_reasons[reason] += 1
            not_achieved_rows.append((row_id, b, c, reason))

    flips = []
    flip_groups = Counter()
    for row_id in base_ids:
        b = base_rows[row_id]
        c = cand_rows[row_id]
        if b["outcome"] == c["outcome"]:
            continue
        flips.append((row_id, b, c))
        flip_groups[
            (
                b["outcome"],
                c["outcome"],
                c["scope"],
                c["gate"],
                c["gate_family"],
                c["stage"],
                c["source"],
            )
        ] += 1
    flip_breakdown = []
    for key, count in sorted(flip_groups.items(), key=lambda item: (-item[1], item[0])):
        flip_breakdown.append(
            {
                "baseline_outcome": key[0],
                "candidate_outcome": key[1],
                "scope": key[2],
                "gate": key[3],
                "gate_family": key[4],
                "stage": key[5],
                "source": key[6],
                "count": count,
            }
        )

    expected_result = {
        "selector_matched_rows": len(expected_ids),
        "required_outcome_rows": len(expected_ids),
        "min_expected_rows": min_expected_rows,
        "min_achieved": min_achieved,
        "achieved": len(achieved_ids),
        "not_achieved": len(not_achieved_ids),
        "scope_empty": len(expected_ids) < min_expected_rows,
        "achieved_rows": [
            {
                "id": row_id,
                "scope": base_rows[row_id]["scope"],
                "family": base_rows[row_id]["family"],
                "baseline_outcome": base_rows[row_id]["outcome"],
                "candidate_outcome": cand_rows[row_id]["outcome"],
                "gate": cand_rows[row_id]["gate"],
                "gate_family": cand_rows[row_id]["gate_family"],
                "stage": cand_rows[row_id]["stage"],
                "source": cand_rows[row_id]["source"],
                "target_state": cand_rows[row_id]["target_state"],
                "row": row_summary(cand_rows[row_id]),
            }
            for row_id in achieved_ids
        ],
        "not_achieved_reasons": [
            {"reason": reason, "count": count}
            for reason, count in sorted(
                not_achieved_reasons.items(), key=lambda item: (-item[1], item[0])
            )
        ],
        "not_achieved_rows": [
            {
                "id": row_id,
                "reason": reason,
                "baseline_outcome": b["outcome"],
                "candidate_outcome": c["outcome"],
                "row": row_summary(c),
            }
            for row_id, b, c, reason in not_achieved_rows
        ],
        "flips_by_branch": flip_breakdown,
    }
    result["expected_change"] = expected_result

    inv_spec = spec.get("invariants", {})
    default_recall = inv_spec.get("max_recall_drop", 0)
    default_wrong = inv_spec.get("max_wrong_delta", 0)
    default_false = inv_spec.get("max_false_correction_delta", 0)
    per_scope_spec = inv_spec.get("per_scope", {})
    violations = []

    def check_scope(scope, allowed_recall, allowed_wrong, allowed_false):
        if scope == "all":
            base_counts, _ = outcome_counts([base_rows[row_id] for row_id in base_ids])
            cand_counts, _ = outcome_counts([cand_rows[row_id] for row_id in base_ids])
        else:
            base_counts, _ = outcome_counts(base_by_scope.get(scope, []))
            cand_counts, _ = outcome_counts(cand_by_scope.get(scope, []))
        ok_delta = cand_counts["ok"] - base_counts["ok"]
        wrong_delta = cand_counts["wrong"] - base_counts["wrong"]
        false_delta = cand_counts["false_correction"] - base_counts["false_correction"]
        if ok_delta < -allowed_recall:
            violations.append(
                {
                    "kind": "recall_drop",
                    "scope": scope,
                    "metric": "ok",
                    "baseline": base_counts["ok"],
                    "candidate": cand_counts["ok"],
                    "delta": ok_delta,
                    "allowed_max_drop": allowed_recall,
                }
            )
        if wrong_delta > allowed_wrong:
            violations.append(
                {
                    "kind": "wrong_increase",
                    "scope": scope,
                    "metric": "wrong",
                    "baseline": base_counts["wrong"],
                    "candidate": cand_counts["wrong"],
                    "delta": wrong_delta,
                    "allowed_max_delta": allowed_wrong,
                }
            )
        if false_delta > allowed_false:
            violations.append(
                {
                    "kind": "false_correction_increase",
                    "scope": scope,
                    "metric": "false_correction",
                    "baseline": base_counts["false_correction"],
                    "candidate": cand_counts["false_correction"],
                    "delta": false_delta,
                    "allowed_max_delta": allowed_false,
                }
            )

    for scope in sorted(set(base_by_scope) | set(cand_by_scope)):
        overrides = per_scope_spec.get(scope, {})
        check_scope(
            scope,
            overrides.get("max_recall_drop", default_recall),
            overrides.get("max_wrong_delta", default_wrong),
            overrides.get("max_false_correction_delta", default_false),
        )
    check_scope("all", default_recall, default_wrong, default_false)
    result["invariants"] = {
        "max_recall_drop": default_recall,
        "max_wrong_delta": default_wrong,
        "max_false_correction_delta": default_false,
        "violations": violations,
    }

    unexpected_spec = spec.get("unexpected_flips", {})
    max_unexpected = unexpected_spec.get("max", 0)
    allow_entries = unexpected_spec.get("allow", [])
    expected_id_set = set(expected_ids)
    unexpected = []
    for row_id in base_ids:
        b = base_rows[row_id]
        c = cand_rows[row_id]
        if b["outcome"] == c["outcome"]:
            continue
        if row_id in expected_id_set:
            continue
        allowed = False
        for entry in allow_entries:
            if row_matches(b, entry["baseline"]) and (
                "candidate" not in entry or row_matches(c, entry["candidate"])
            ):
                allowed = True
                break
        if not allowed:
            unexpected.append((row_id, b, c))
    result["unexpected_flips"] = {
        "max": max_unexpected,
        "count": len(unexpected),
        "branch_groups": branch_groups(unexpected),
        "rows": [row_summary(c) for _, _, c in unexpected],
    }

    recall_violations = [v for v in violations if v["kind"] == "recall_drop"]
    cost_violations = [v for v in violations if v["kind"] != "recall_drop"]
    expected_ok = len(expected_ids) >= min_expected_rows and len(achieved_ids) >= min_achieved

    if recall_violations:
        verdict = "REJECT_REGRESSION"
    elif cost_violations and expected_ok:
        verdict = "REJECT_TRADEOFF"
    elif cost_violations:
        verdict = "REJECT_REGRESSION"
    elif len(unexpected) > max_unexpected:
        verdict = "REJECT_UNEXPECTED_FLIPS"
    elif not expected_ok:
        verdict = "REJECT_NO_EXPECTED_CHANGE"
    else:
        verdict = "PASS_EXPECTED_CHANGE"
    result["verdict"] = verdict
    result["exit_code"] = VERDICT_EXIT[verdict]

    def describe_violation(v):
        if v["kind"] == "recall_drop":
            return (
                f"{v['kind']} scope={v['scope']} {v['metric']} {v['baseline']}->{v['candidate']} "
                f"delta={v['delta']:+d} allowed_drop={v['allowed_max_drop']}"
            )
        return (
            f"{v['kind']} scope={v['scope']} {v['metric']} {v['baseline']}->{v['candidate']} "
            f"delta={v['delta']:+d} allowed_delta={v['allowed_max_delta']}"
        )

    result["reasons"] = [describe_violation(v) for v in violations]
    if unexpected:
        result["reasons"].append(
            f"unexpected_flips={len(unexpected)} outside expected selector (allowed={max_unexpected})"
        )
    if not expected_ok:
        if len(expected_ids) < min_expected_rows:
            result["reasons"].append(
                f"expected_scope_too_small matched={len(expected_ids)} min={min_expected_rows}"
            )
        if len(achieved_ids) < min_achieved:
            result["reasons"].append(
                f"expected_change_not_delivered achieved={len(achieved_ids)} "
                f"required={min_achieved} expected={len(expected_ids)}"
            )

    if verdict == "PASS_EXPECTED_CHANGE":
        result["plain_summary"] = (
            f"On these offline dev/val fixtures the candidate delivered {len(achieved_ids)} "
            f"expected outcome changes out of {len(expected_ids)} selected rows "
            f"(minimum {min_achieved}) with no recall, wrong-rewrite or false-correction "
            "invariant regression and no unexpected flips. Users on these fixture inputs get "
            "the expected corrections without new wrong or false replacements. Offline fixture "
            "check only; not verified on real IME/tap/device path."
        )
    elif verdict == "REJECT_TRADEOFF":
        violation_text = "; ".join(describe_violation(v) for v in cost_violations)
        result["plain_summary"] = (
            f"On these offline dev/val fixtures the candidate delivered {len(achieved_ids)} "
            f"expected outcome changes from {len(expected_ids)} selected rows, but also worsened "
            f"hard invariants: {violation_text}. New false corrections={len(new_false)} "
            f"(branches: {len(false_wrong_summary['new_false_branch_groups'])} groups), "
            f"new wrong rewrites={len(new_wrong)}. Users on these inputs get more corrected "
            "targets and also new wrong/false replacements; reject the mechanism until the "
            "accepting guard/branch for those rows is fixed. Offline fixture check only; not "
            "verified on real IME/tap/device path."
        )
    elif verdict == "REJECT_REGRESSION":
        violation_text = "; ".join(describe_violation(v) for v in violations)
        result["plain_summary"] = (
            f"On these offline dev/val fixtures the candidate violated hard invariants without "
            f"sufficient expected gain: {violation_text}; expected achieved="
            f"{len(achieved_ids)}/{len(expected_ids)} (minimum {min_achieved}). Users on these "
            f"inputs lose delivered targets or gain wrong/false replacements. Offline fixture "
            "check only; not verified on real IME/tap/device path."
        )
    elif verdict == "REJECT_UNEXPECTED_FLIPS":
        result["plain_summary"] = (
            f"On these offline dev/val fixtures the candidate changed {len(unexpected)} rows "
            f"outside the expected selector (allowed={max_unexpected}); branch groups: "
            f"{len(result['unexpected_flips']['branch_groups'])}. Expected changes achieved="
            f"{len(achieved_ids)}/{len(expected_ids)}. Those out-of-scope rows are not covered "
            "by the hypothesis and need separate review. Offline fixture check only; not "
            "verified on real IME/tap/device path."
        )
    else:
        top_reasons = ", ".join(
            f"{item['reason']}={item['count']}"
            for item in expected_result["not_achieved_reasons"][:5]
        )
        result["plain_summary"] = (
            f"Mechanism {result['activation']['mechanism']} activated, but only "
            f"{len(achieved_ids)}/{len(expected_ids)} selector rows delivered the required "
            f"outcome (minimum {min_achieved}); {len(not_achieved_ids)} rows stayed unchanged "
            f"or changed elsewhere (top reasons: {top_reasons}). Users on these inputs see "
            "the same output as baseline for those rows. Offline fixture check only; not "
            "verified on real IME/tap/device path."
        )
    result["human_lines"] = build_human_lines(result, max_rows)
    return result


def format_activation_line(entry):
    status = "PASS" if entry["passed"] else "FAIL"
    line = (
        f"  constraint {entry['id']}: field={entry['field']} agg={entry['agg']} "
        f"actual={format_number(entry['actual'])} required {entry['op']} "
        f"{format_number(entry['required'])} status={status} reason={entry['reason']}"
    )
    if entry["detail"]:
        details = "; ".join(
            f"{field}: "
            + ", ".join(f"{value}={count}" for value, count in dist)
            for field, dist in entry["detail"].items()
        )
        line += f" details=({details})"
    return line


def build_human_lines(result, max_rows):
    lines = []
    lines.append(
        f"verifier spec={result['spec']} verdict={result['verdict']} exit={result['exit_code']}"
    )
    lines.append(f"scope_note: {result['scope_note']}")
    if result.get("provenance"):
        lines.append(f"provenance: {result['provenance']}")
    lines.append(
        f"baseline: label={result['baseline']['label']} mode={result['baseline']['mode']} "
        f"variant={result['baseline']['variant']} pool={result['baseline']['pool']} "
        f"selected_rows={result['baseline']['selected_rows']} "
        f"excluded_test_rows={result['baseline']['excluded_test_rows']}"
    )
    lines.append(
        f"candidate: label={result['candidate']['label']} mode={result['candidate']['mode']} "
        f"variant={result['candidate']['variant']} pool={result['candidate']['pool']} "
        f"selected_rows={result['candidate']['selected_rows']} "
        f"excluded_test_rows={result['candidate']['excluded_test_rows']}"
    )
    lines.append(f"what_users_get: {result['plain_summary']}")
    lines.append(f"activation: mechanism={result['activation']['mechanism']}")
    if result["activation"]["constraints"]:
        for entry in result["activation"]["constraints"]:
            lines.append(format_activation_line(entry))
    else:
        lines.append("  no activation constraints declared")
    lines.append(
        "outcome_comparison_used: "
        + ("true" if result["activation"]["outcome_comparison_used"] else "false (activation gate failed)")
    )
    lines.append("outcomes (dev/val selected rows; ok includes folded yo):")
    for line in result["outcomes"]["table"]:
        lines.append("  " + line)

    if result["verdict"] == "REJECT_MECHANISM_NOT_ACTIVE":
        lines.append("reasons:")
        for reason in result.get("reasons", []):
            lines.append("  " + reason)
    else:
        expected = result["expected_change"]
        lines.append(
            "expected_change: selector_rows="
            f"{expected['selector_matched_rows']} achieved={expected['achieved']} "
            f"not_achieved={expected['not_achieved']} min_achieved={expected['min_achieved']}"
        )
        lines.append("  achieved expected rows:")
        if expected["achieved_rows"]:
            for item in expected["achieved_rows"][:max_rows]:
                lines.append(
                    f"    {item['baseline_outcome']}->{item['candidate_outcome']} "
                    f"{item['row']}"
                )
            if len(expected["achieved_rows"]) > max_rows:
                lines.append(
                    f"    ... {len(expected['achieved_rows']) - max_rows} more rows (see JSON)"
                )
        else:
            lines.append("    none")
        lines.append("  not achieved reasons:")
        if expected["not_achieved_reasons"]:
            for item in expected["not_achieved_reasons"]:
                lines.append(f"    {item['reason']} count={item['count']}")
        else:
            lines.append("    none")
        lines.append("  not achieved rows:")
        if expected["not_achieved_rows"]:
            for item in expected["not_achieved_rows"][:max_rows]:
                lines.append(
                    f"    reason={item['reason']} "
                    f"{item['baseline_outcome']}->{item['candidate_outcome']} {item['row']}"
                )
            if len(expected["not_achieved_rows"]) > max_rows:
                lines.append(
                    f"    ... {len(expected['not_achieved_rows']) - max_rows} more rows (see JSON)"
                )
        else:
            lines.append("    none")
        lines.append("  flips by branch:")
        if expected["flips_by_branch"]:
            for item in expected["flips_by_branch"][:max_rows]:
                lines.append(
                    f"    {item['baseline_outcome']}->{item['candidate_outcome']} "
                    f"scope={item['scope']} gate={item['gate']} gate_family={item['gate_family']} "
                    f"stage={item['stage']} source={item['source']} count={item['count']}"
                )
            if len(expected["flips_by_branch"]) > max_rows:
                lines.append(
                    f"    ... {len(expected['flips_by_branch']) - max_rows} more groups (see JSON)"
                )
        else:
            lines.append("    none")

        lines.append("invariants:")
        if result["invariants"]["violations"]:
            for violation in result["invariants"]["violations"]:
                if violation["kind"] == "recall_drop":
                    lines.append(
                        f"  FAIL {violation['kind']} scope={violation['scope']} "
                        f"{violation['metric']} {violation['baseline']}->{violation['candidate']} "
                        f"delta={violation['delta']:+d} allowed_drop={violation['allowed_max_drop']}"
                    )
                else:
                    lines.append(
                        f"  FAIL {violation['kind']} scope={violation['scope']} "
                        f"{violation['metric']} {violation['baseline']}->{violation['candidate']} "
                        f"delta={violation['delta']:+d} "
                        f"allowed_delta={violation['allowed_max_delta']}"
                    )
        else:
            lines.append("  all recall/wrong/false-correction invariants passed")

        fw = result["false_and_wrong"]
        lines.append(
            "false_and_wrong: new_false_corrections="
            f"{fw['new_false_corrections']} resolved_false_corrections="
            f"{fw['resolved_false_corrections']} new_wrong_rewrites="
            f"{fw['new_wrong_rewrites']} resolved_wrong_rewrites={fw['resolved_wrong_rewrites']}"
        )
        if fw["new_false_branch_groups"]:
            lines.append("  new false correction branches:")
            for item in fw["new_false_branch_groups"][:max_rows]:
                lines.append(
                    f"    {item['baseline_outcome']}->{item['candidate_outcome']} "
                    f"scope={item['scope']} gate={item['gate']} gate_family={item['gate_family']} "
                    f"stage={item['stage']} source={item['source']} "
                    f"guard_blocked={'true' if item['guard_blocked'] else 'false'} "
                    f"count={item['count']}"
                )
        if fw["new_false_rows"]:
            lines.append("  new false correction rows:")
            for text in fw["new_false_rows"][:max_rows]:
                lines.append("    " + text)
            if len(fw["new_false_rows"]) > max_rows:
                lines.append(
                    f"    ... {len(fw['new_false_rows']) - max_rows} more rows (see JSON)"
                )
        if fw["new_wrong_branch_groups"]:
            lines.append("  new wrong rewrite branches:")
            for item in fw["new_wrong_branch_groups"][:max_rows]:
                lines.append(
                    f"    {item['baseline_outcome']}->{item['candidate_outcome']} "
                    f"scope={item['scope']} gate={item['gate']} gate_family={item['gate_family']} "
                    f"stage={item['stage']} source={item['source']} count={item['count']}"
                )
        if fw["new_wrong_rows"]:
            lines.append("  new wrong rewrite rows:")
            for text in fw["new_wrong_rows"][:max_rows]:
                lines.append("    " + text)
            if len(fw["new_wrong_rows"]) > max_rows:
                lines.append(
                    f"    ... {len(fw['new_wrong_rows']) - max_rows} more rows (see JSON)"
                )

        uf = result["unexpected_flips"]
        lines.append(
            f"unexpected_flips: count={uf['count']} allowed={uf['max']}"
        )
        if uf["branch_groups"]:
            for item in uf["branch_groups"][:max_rows]:
                lines.append(
                    f"  {item['baseline_outcome']}->{item['candidate_outcome']} "
                    f"scope={item['scope']} gate={item['gate']} gate_family={item['gate_family']} "
                    f"stage={item['stage']} source={item['source']} count={item['count']}"
                )
        if result.get("reasons"):
            lines.append("reasons:")
            for reason in result["reasons"]:
                lines.append("  " + reason)
    return lines


def write_self_test_trace(path, rows, label, mode="unified", variant="default"):
    lines = [
        f"ext_verifier_trace schema={TRACE_SCHEMA} label={label} mode={mode} "
        f"variant={variant} pool=legacy decision=staged guard=off rows={len(rows)}"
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


def make_ok(row_id, **overrides):
    base = {
        "outcome": "ok",
        "exact": True,
        "folded": True,
        "gate": "accepted",
        "gate_family": "accepted",
        "stage": "unified",
        "source": "tier1",
        "target_state": "winner_target",
        "has_winner": True,
        "winner": "target",
    }
    base.update(overrides)
    return make_row(row_id, **base)


def default_selector():
    return {"scope": ["typo"], "outcome": ["kept"], "typed_len": {"gte": 8}}


def default_require():
    return {"outcome": ["ok"]}


def self_test_spec(**overrides):
    spec = {
        "schema": SPEC_SCHEMA,
        "name": "selftest",
        "baseline": {"label": "unified-default"},
        "candidate": {"label": "unified-candidate"},
        "selection": {"splits": ["dev", "val"]},
        "expected_change": {
            "selector": default_selector(),
            "require": default_require(),
            "min_expected_rows": 1,
            "min_achieved": 1,
        },
    }
    spec.update(overrides)
    return spec


def run_case(tmpdir, name, spec, baseline_rows, candidate_rows, include_test=False):
    base_path = os.path.join(tmpdir, name + "-base.trace")
    cand_path = os.path.join(tmpdir, name + "-cand.trace")
    spec_path = os.path.join(tmpdir, name + ".json")
    write_self_test_trace(
        base_path, baseline_rows, spec["baseline"]["label"], variant=spec["baseline"].get("variant", "default")
    )
    write_self_test_trace(
        cand_path,
        candidate_rows,
        spec["candidate"]["label"],
        variant=spec["candidate"].get("variant", "default"),
    )
    with open(spec_path, "w", encoding="utf-8") as handle:
        json.dump(spec, handle)
    return evaluate_trace_pair(base_path, cand_path, spec_path, include_test=include_test)


def assert_verdict(result, expected, failures, label):
    if result["verdict"] != expected:
        failures.append(f"{label}: expected {expected}, got {result['verdict']} ({result.get('reasons')})")
    if result["exit_code"] != VERDICT_EXIT[expected]:
        failures.append(f"{label}: expected exit {VERDICT_EXIT[expected]}, got {result['exit_code']}")


def expect_invalid(call, label, failures):
    try:
        call()
    except VerifierError:
        return
    failures.append(f"{label}: expected VERIFY_INVALID")


def self_test():
    failures = []
    with tempfile.TemporaryDirectory() as tmpdir:
        # PASS: kept len>=8 rows flip to ok with activation.
        spec = self_test_spec(
            mechanism={
                "name": "deep_on_empty",
                "activation": [
                    {"id": "attempted", "field": "deep_on_empty_attempted", "agg": "count_true", "op": ">", "value": 0, "reason": "not_attempted"}
                ],
            }
        )
        base = [make_row("0000000000000001"), make_row("0000000000000002")]
        cand = [
            make_ok("0000000000000001", deep_on_empty_attempted=True),
            make_ok("0000000000000002", deep_on_empty_attempted=True),
        ]
        res = run_case(tmpdir, "pass", spec, base, cand)
        assert_verdict(res, "PASS_EXPECTED_CHANGE", failures, "pass")
        if res["expected_change"]["achieved"] != 2:
            failures.append("pass: expected achieved=2")

        # Shape-like zero activation: taps=0, shape_status=length_mismatch.
        shape_spec = self_test_spec(
            mechanism={
                "name": "shape_likelihood",
                "row_active_field": "shape_active",
                "activation": [
                    {"id": "shape_active", "field": "shape_active", "agg": "count_true", "op": ">", "value": 0, "reason": "shape_term_not_active", "detail_by": ["shape_status", "taps"]},
                    {"id": "shape_status_ok", "field": "shape_status", "agg": "count_eq", "equals": "ok", "op": ">", "value": 0, "reason": "shape_status_not_ok", "detail_by": ["shape_status"]},
                    {"id": "taps_present", "field": "taps", "agg": "sum", "op": ">", "value": 0, "reason": "tap_input_absent", "detail_by": ["taps"]},
                ],
            }
        )
        shape_base = [make_row("0000000000000003"), make_row("0000000000000004")]
        shape_cand = [
            make_row("0000000000000003", shape_status="length_mismatch", taps=0),
            make_row("0000000000000004", shape_status="length_mismatch", taps=0),
        ]
        res = run_case(tmpdir, "shape", shape_spec, shape_base, shape_cand)
        assert_verdict(res, "REJECT_MECHANISM_NOT_ACTIVE", failures, "shape")
        if res["activation"]["outcome_comparison_used"]:
            failures.append("shape: outcome comparison should not be used")
        text = "\n".join(res["human_lines"])
        if "length_mismatch" not in text or "taps" not in text:
            failures.append("shape: activation reason/details missing")
        if "shape_term_not_active" not in text:
            failures.append("shape: shape activation reason missing")

        # deep_on_empty-like tradeoff: expected flips plus wrong + negative growth.
        trade_base = [
            make_row("0000000000000011"),
            make_row("0000000000000012"),
            make_row("0000000000000013"),
            make_row("0000000000000014", scope="negative", outcome="negative_kept", gate="known_common", gate_family="known_guard"),
        ]
        trade_cand = [
            make_ok("0000000000000011", deep_on_empty_attempted=True),
            make_ok("0000000000000012", deep_on_empty_attempted=True),
            make_row("0000000000000013", outcome="wrong", gate="accepted", gate_family="accepted", stage="unified", source="tier1", winner="other", has_winner=True, deep_on_empty_attempted=True),
            make_row("0000000000000014", scope="negative", outcome="false_correction", gate="accepted", gate_family="accepted", stage="unified", source="tier1", winner="other", has_winner=True),
        ]
        trade_spec = self_test_spec(
            mechanism={
                "name": "deep_on_empty",
                "activation": [
                    {"id": "attempted", "field": "deep_on_empty_attempted", "agg": "count_true", "op": ">", "value": 0, "reason": "not_attempted"}
                ],
            }
        )
        res = run_case(tmpdir, "tradeoff", trade_spec, trade_base, trade_cand)
        assert_verdict(res, "REJECT_TRADEOFF", failures, "tradeoff")
        kinds = {v["kind"] for v in res["invariants"]["violations"]}
        if "wrong_increase" not in kinds or "false_correction_increase" not in kinds:
            failures.append(f"tradeoff: missing wrong/false violations: {kinds}")
        if res["false_and_wrong"]["new_false_corrections"] != 1:
            failures.append("tradeoff: expected new_false_corrections=1")
        if res["false_and_wrong"]["new_wrong_rewrites"] != 1:
            failures.append("tradeoff: expected new_wrong_rewrites=1")

        # No expected change: activation ok, rows stay kept with guard reason.
        no_base = [make_row("0000000000000021", guard_blocked=True, gate="morphology_guard", gate_family="morphology", stage="morph_early", source="morph_early")]
        no_cand = [make_row("0000000000000021", guard_blocked=True, gate="morphology_guard", gate_family="morphology", stage="morph_early", source="morph_early", deep_on_empty_attempted=True)]
        res = run_case(tmpdir, "nochange", trade_spec, no_base, no_cand)
        assert_verdict(res, "REJECT_NO_EXPECTED_CHANGE", failures, "nochange")
        reasons = [item["reason"] for item in res["expected_change"]["not_achieved_reasons"]]
        if not any("still_kept_guard_blocked:morphology" in reason for reason in reasons):
            failures.append(f"nochange: missing guard-blocked reason: {reasons}")

        # Protected/negative regression without expected gain -> REJECT_REGRESSION.
        neg_spec = self_test_spec(
            name="neg",
            expected_change={
                "selector": {"scope": ["negative"], "outcome": ["false_correction"]},
                "require": {"outcome": ["negative_kept"]},
                "min_expected_rows": 1,
                "min_achieved": 1,
            },
        )
        neg_base = [make_row("0000000000000031", scope="protected", outcome="negative_kept", gate="known_common", gate_family="known_guard")]
        neg_cand = [make_row("0000000000000031", scope="protected", outcome="false_correction", gate="accepted", gate_family="accepted", winner="other", has_winner=True)]
        res = run_case(tmpdir, "regression", neg_spec, neg_base, neg_cand)
        assert_verdict(res, "REJECT_REGRESSION", failures, "regression")
        if not any(v["kind"] == "false_correction_increase" for v in res["invariants"]["violations"]):
            failures.append("regression: missing false_correction violation")

        # Unexpected flip outside expected scope while invariants pass.
        exp_base = [make_row("0000000000000041"), make_row("0000000000000042", scope="context", outcome="kept")]
        exp_cand = [
            make_ok("0000000000000041"),
            make_ok("0000000000000042", scope="context"),
        ]
        res = run_case(tmpdir, "unexpected", self_test_spec(), exp_base, exp_cand)
        assert_verdict(res, "REJECT_UNEXPECTED_FLIPS", failures, "unexpected")
        if res["unexpected_flips"]["count"] != 1:
            failures.append("unexpected: expected count=1")

        # Trace validation: raw-text token and malformed line rejected.
        bad_path = os.path.join(tmpdir, "raw.trace")
        bad_row = make_row("0000000000000051")
        lines = [
            f"ext_verifier_trace schema={TRACE_SCHEMA} label=unified-default mode=unified variant=default pool=legacy decision=staged guard=off rows=1",
            "ext_verifier_row " + " ".join(
                f"{field}={'привет' if field == 'category' else (('true' if value else 'false') if isinstance(value, bool) else str(value))}"
                for field in ROW_FIELDS
                for value in [bad_row[field]]
            ),
        ]
        with open(bad_path, "w", encoding="utf-8") as handle:
            handle.write("\n".join(lines) + "\n")
        expect_invalid(lambda: load_trace(bad_path), "raw_text_trace", failures)
        malformed_path = os.path.join(tmpdir, "malformed.trace")
        with open(malformed_path, "w", encoding="utf-8") as handle:
            handle.write("not a trace\n")
        expect_invalid(lambda: load_trace(malformed_path), "malformed_trace", failures)

        # Spec validation: schema, label mismatch, test split, unknown field.
        good_base = [make_row("0000000000000061")]
        good_cand = [make_ok("0000000000000061")]
        base_path = os.path.join(tmpdir, "val-base.trace")
        cand_path = os.path.join(tmpdir, "val-cand.trace")
        write_self_test_trace(base_path, good_base, "unified-default")
        write_self_test_trace(cand_path, good_cand, "unified-candidate")
        bad_specs = [
            ("bad_schema", dict(self_test_spec(), schema="bad")),
            ("bad_label", self_test_spec(candidate={"label": "other-label"})),
            ("bad_split", self_test_spec(selection={"splits": ["test"]})),
            ("bad_selector", self_test_spec(expected_change={"selector": {"unknown": 1}, "require": {"outcome": ["ok"]}})),
        ]
        for label, bad_spec in bad_specs:
            path = os.path.join(tmpdir, label + ".json")
            with open(path, "w", encoding="utf-8") as handle:
                json.dump(bad_spec, handle)
            expect_invalid(
                lambda path=path: evaluate_trace_pair(base_path, cand_path, path),
                label,
                failures,
            )

        # JSON result stays counts-only and contains no raw text.
        res = run_case(tmpdir, "json", self_test_spec(), good_base, good_cand)
        serialized = json.dumps(res, ensure_ascii=False)
        if "привет" in serialized or "typed=" in serialized:
            failures.append("json: raw text leaked")

    if failures:
        for failure in failures:
            print("FAIL: " + failure)
        return 1
    print("eval_verifier: self-test ok")
    return 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", help="baseline trace file")
    parser.add_argument("--candidate", help="candidate trace file")
    parser.add_argument("--spec", help="hypothesis spec JSON")
    parser.add_argument("--json", dest="json_path", help="write counts-only JSON result")
    parser.add_argument("--max-rows", type=int, default=25, help="max per-row lines shown in text output")
    parser.add_argument(
        "--include-test",
        action="store_true",
        help="allow a spec that explicitly selects the test split (excluded by default)",
    )
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    if args.self_test:
        return self_test()
    if not args.baseline or not args.candidate or not args.spec:
        print("eval_verifier: --baseline, --candidate and --spec are required", file=sys.stderr)
        return 2
    if args.max_rows < 0:
        print("eval_verifier: --max-rows must be non-negative", file=sys.stderr)
        return 2
    try:
        result = evaluate_trace_pair(
            args.baseline,
            args.candidate,
            args.spec,
            include_test=args.include_test,
            max_rows=args.max_rows,
        )
        for line in result["human_lines"]:
            print(line)
        if args.json_path:
            with open(args.json_path, "w", encoding="utf-8") as handle:
                json.dump(
                    {k: v for k, v in result.items() if k != "human_lines"},
                    handle,
                    ensure_ascii=False,
                    indent=2,
                    sort_keys=True,
                )
                handle.write("\n")
        return result["exit_code"]
    except VerifierError as exc:
        result = {
            "schema": RESULT_SCHEMA,
            "verdict": "VERIFY_INVALID",
            "exit_code": 2,
            "error_kind": exc.kind,
            "errors": [exc.message],
            "scope_note": SCOPE_NOTE,
        }
        print(f"verifier spec={args.spec} verdict=VERIFY_INVALID exit=2")
        print(f"error_kind={exc.kind} error={exc.message}")
        if args.json_path:
            with open(args.json_path, "w", encoding="utf-8") as handle:
                json.dump(result, handle, ensure_ascii=False, indent=2, sort_keys=True)
                handle.write("\n")
        return 2


if __name__ == "__main__":
    sys.exit(main())
