#!/usr/bin/env python3
"""Compare benchmark artifacts and report performance trends (stdlib only).

Reads engine and interaction benchmark JSON files, Android instrumentation
`BKB_BENCH` logs, and debug perf logs (`candidates` p/z/c/r/f components and
`engine.tap` timings). It prints a markdown comparison table, writes optional
JSON, and can gate with an absolute threshold when `--gate` is passed.
"""

from __future__ import annotations

import argparse
import datetime
import json
import math
import os
import re
import statistics
import sys

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

PERF_CANDIDATES_RE = re.compile(
    r"candidates bg=(\d+)ms refresh=(\d+)ms"
    r"(?: p=(\d+) z=(\d+) c=(\d+) r=(\d+) f=(\d+))?"
)
PERF_TAP_RE = re.compile(r"engine\.(?:tap|slideTap)=\S+ native=(\d+)ms act=(\d+)ms")
PERF_UI_TAP_RE = re.compile(r"(?:^|\s)tap=\S+ ok=\w+ (\d+)ms")
ANDROID_BENCH_RE = re.compile(r"([A-Za-z0-9_.-]+)\titers=(\d+)\tns=(\d+)")
ANDROID_MEMORY_RE = re.compile(r"(memory_[A-Za-z0-9_.-]+)\tvalue=(-?\d+)\tunit=([A-Za-z]+)")

PERF_FIELDS = ("bg", "refresh", "p", "z", "c", "r", "f")

MEMORY_UNIT_TO_KB = {
    "kb": 1.0,
    "kib": 1.0,
    "b": 1.0 / 1024.0,
    "bytes": 1.0 / 1024.0,
    "mb": 1024.0,
    "mib": 1024.0,
}

KIND_DELTAS = {
    "process": 2.0,
    "in_process": 0.02,
    "interaction": 5.0,
    "android": 1.0,
    "perf": 1.0,
    "memory": 4096.0,
}


def percentile(values, pct):
    if not values:
        return 0.0
    ordered = sorted(values)
    rank = max(1, int(math.ceil(pct / 100.0 * len(ordered))))
    return ordered[min(rank, len(ordered)) - 1]


def summarize(values):
    return {
        "median": round(statistics.median(values), 6),
        "p95": round(percentile(values, 95.0), 6),
    }


def sniff_suite(data, filename):
    scenarios = data.get("scenarios")
    if isinstance(scenarios, dict):
        for row in scenarios.values():
            if not isinstance(row, dict):
                continue
            ms = row.get("ms", {})
            if isinstance(ms, dict) and ("median_us" in ms or "p95_us" in ms):
                return "interaction"
        for row in scenarios.values():
            if isinstance(row, dict) and "kind" in row:
                return "engine"
    stem = os.path.splitext(os.path.basename(filename))[0].lower()
    if "interaction" in stem:
        return "interaction"
    if "engine" in stem or "baseline" in stem:
        return "engine"
    return stem or "engine"


def load_engine_json(data, filename):
    scenarios = data.get("scenarios")
    if not isinstance(scenarios, dict) or not scenarios:
        raise ValueError("%s: JSON has no scenarios object" % filename)
    out = {}
    for name, row in scenarios.items():
        if not isinstance(row, dict) or not isinstance(row.get("ms"), dict):
            raise ValueError("%s: scenario %r has no ms stats" % (filename, name))
        ms = row["ms"]
        if "median_ms" not in ms:
            raise ValueError("%s: scenario %r has no median_ms" % (filename, name))
        out["engine." + name] = {
            "median": float(ms["median_ms"]),
            "p95": float(ms["p95_ms"]) if "p95_ms" in ms else float(ms["median_ms"]),
            "unit": "ms",
            "kind": row.get("kind") or "in_process",
        }
    return out


def load_interaction_json(data, filename):
    scenarios = data.get("scenarios")
    if not isinstance(scenarios, dict) or not scenarios:
        raise ValueError("%s: JSON has no scenarios object" % filename)
    out = {}
    for name, row in scenarios.items():
        if not isinstance(row, dict) or not isinstance(row.get("ms"), dict):
            raise ValueError("%s: scenario %r has no ms stats" % (filename, name))
        ms = row["ms"]
        if "median_us" in ms:
            median = float(ms["median_us"])
            p95 = float(ms.get("p95_us", median))
        elif "median_ms" in ms:
            median = float(ms["median_ms"]) * 1000.0
            p95 = float(ms.get("p95_ms", ms["median_ms"])) * 1000.0
        else:
            raise ValueError("%s: scenario %r has no median stats" % (filename, name))
        out["interaction." + name] = {
            "median": median,
            "p95": p95,
            "unit": "us",
            "kind": "interaction",
        }
    return out


def load_json_file(path):
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    if not isinstance(data, dict):
        raise ValueError("%s: JSON root must be an object" % path)
    suite = sniff_suite(data, path)
    if suite == "interaction":
        return load_interaction_json(data, path)
    if suite == "engine":
        return load_engine_json(data, path)
    raise ValueError("%s: unknown benchmark JSON suite %r" % (path, suite))


def add_samples(samples, name, values):
    if not values:
        return
    samples.setdefault(name, []).extend(values)


def parse_text_file(path, samples):
    try:
        if os.path.getsize(path) > 50 * 1024 * 1024:
            return
        with open(path, encoding="utf-8", errors="replace") as f:
            text = f.read()
    except OSError:
        return
    perf = {key: [] for key in PERF_FIELDS + ("tap_native", "tap_act", "ui_tap")}
    android = {}
    memory = {}
    for line in text.splitlines():
        match = PERF_CANDIDATES_RE.search(line)
        if match:
            perf["bg"].append(float(match.group(1)))
            perf["refresh"].append(float(match.group(2)))
            for idx, key in enumerate(("p", "z", "c", "r", "f"), start=3):
                if match.group(idx) is not None:
                    perf[key].append(float(match.group(idx)))
            continue
        match = PERF_TAP_RE.search(line)
        if match:
            perf["tap_native"].append(float(match.group(1)))
            perf["tap_act"].append(float(match.group(2)))
            continue
        match = PERF_UI_TAP_RE.search(line)
        if match:
            perf["ui_tap"].append(float(match.group(1)))
            continue
        match = ANDROID_BENCH_RE.search(line)
        if match:
            name, iters, total_ns = match.group(1), int(match.group(2)), int(match.group(3))
            if iters > 0:
                android.setdefault("android." + name, []).append(total_ns / float(iters) / 1000.0)
            continue
        match = ANDROID_MEMORY_RE.search(line)
        if match:
            raw_name, raw_value, raw_unit = match.group(1), int(match.group(2)), match.group(3)
            unit = raw_unit.lower()
            scale = MEMORY_UNIT_TO_KB.get(unit)
            if raw_value <= 0:
                print("bench trend warning: %s: ignored non-positive memory sample %s=%d %s"
                      % (path, raw_name, raw_value, raw_unit), file=sys.stderr)
                continue
            if scale is None:
                print("bench trend warning: %s: ignored memory sample %s with unknown unit %r"
                      % (path, raw_name, raw_unit), file=sys.stderr)
                continue
            name = "memory." + raw_name[len("memory_"):]
            memory.setdefault(name, []).append(raw_value * scale)
    for key, values in perf.items():
        add_samples(samples, "perf." + key, values)
    for name, values in android.items():
        add_samples(samples, name, values)
    for name, values in memory.items():
        add_samples(samples, name, values)


def collect_metrics(path):
    if not os.path.exists(path):
        raise FileNotFoundError(path)
    metrics = {}
    samples = {}

    def add_text(file_path):
        parse_text_file(file_path, samples)

    if os.path.isfile(path):
        if path.endswith(".json"):
            metrics.update(load_json_file(path))
        else:
            add_text(path)
    else:
        for root, dirs, files in os.walk(path):
            dirs.sort()
            for filename in sorted(files):
                file_path = os.path.join(root, filename)
                lower = filename.lower()
                if lower == "trend.json":
                    continue
                if lower in ("engine.json", "interaction.json"):
                    metrics.update(load_json_file(file_path))
                elif lower.endswith(".log") or lower.endswith(".txt"):
                    add_text(file_path)
    for name, values in samples.items():
        stats = summarize(values)
        if name.startswith("android."):
            kind = "android"
            unit = "us"
        elif name.startswith("memory."):
            kind = "memory"
            unit = "kb"
        elif name.startswith("perf."):
            kind = "perf"
            field = name.split(".", 1)[1]
            unit = "us" if field in ("p", "z", "c", "r", "f") else "ms"
        else:
            kind = "perf"
            unit = "ms"
        metrics[name] = {
            "median": stats["median"],
            "p95": stats["p95"],
            "unit": unit,
            "kind": kind,
        }
    if not metrics:
        raise ValueError("%s: no benchmark metrics found" % path)
    return metrics


def compare_metrics(baseline, current, threshold_pct=50.0, stats=("median",)):
    rows = []
    failures = []
    for name in baseline:
        if name not in current:
            failures.append("%s: missing from current run" % name)
            for stat in stats:
                rows.append({
                    "name": name,
                    "stat": stat,
                    "unit": baseline[name].get("unit", ""),
                    "kind": baseline[name].get("kind", ""),
                    "baseline": baseline[name].get(stat),
                    "current": None,
                    "delta_pct": None,
                    "status": "missing",
                })
            continue
        base_metric = baseline[name]
        cur_metric = current[name]
        kind = cur_metric.get("kind") or base_metric.get("kind") or ""
        unit = cur_metric.get("unit") or base_metric.get("unit", "")
        floor = KIND_DELTAS.get(kind, 0.0)
        if kind == "perf":
            floor = 50.0 if unit == "us" else 1.0
        for stat in stats:
            base_val = base_metric.get(stat)
            cur_val = cur_metric.get(stat)
            if base_val is None or cur_val is None:
                continue
            delta_pct = ((cur_val - base_val) / base_val * 100.0) if base_val else 0.0
            limit = base_val * (1.0 + threshold_pct / 100.0)
            regressed = cur_val > limit and (cur_val - base_val) > floor
            status = "REGRESSION" if regressed else "ok"
            rows.append({
                "name": name,
                "stat": stat,
                "unit": cur_metric.get("unit") or base_metric.get("unit", ""),
                "kind": kind,
                "baseline": base_val,
                "current": cur_val,
                "delta_pct": round(delta_pct, 1),
                "status": status,
            })
            if regressed:
                failures.append(
                    "%s %s: %.6g %s > baseline %.6g %s (+%.1f%%, limit +%.1f%%)"
                    % (
                        name,
                        stat,
                        cur_val,
                        cur_metric.get("unit", ""),
                        base_val,
                        base_metric.get("unit", ""),
                        delta_pct,
                        threshold_pct,
                    )
                )
    for name in sorted(set(current) - set(baseline)):
        for stat in stats:
            rows.append({
                "name": name,
                "stat": stat,
                "unit": current[name].get("unit", ""),
                "kind": current[name].get("kind", ""),
                "baseline": None,
                "current": current[name].get(stat),
                "delta_pct": None,
                "status": "new",
            })
    return rows, failures


def render_summary(rows, baseline_provided, threshold_pct, stat, gate, status, failures):
    lines = [
        "",
        "## Benchmark trend",
        "",
        "| field | value |",
        "|---|---|",
        "| status | %s |" % status,
        "| baseline | %s |" % ("yes" if baseline_provided else "no"),
        "| statistic | %s |" % stat,
        "| threshold | +%g%% |" % threshold_pct,
        "| gate | %s |" % ("yes" if gate else "no (report-only)"),
        "",
        "| suite | metric | stat | unit | baseline | current | delta | status |",
        "|---|---|---|---|---|---|---|---|",
    ]
    for row in rows:
        suite = row["name"].split(".", 1)[0]
        base = "-" if row["baseline"] is None else "%.6g" % row["baseline"]
        cur = "-" if row["current"] is None else "%.6g" % row["current"]
        delta = "-" if row["delta_pct"] is None else "%+.1f%%" % row["delta_pct"]
        lines.append(
            "| %s | %s | %s | %s | %s | %s | %s | %s |"
            % (
                suite,
                row["name"].split(".", 1)[-1],
                row["stat"],
                row["unit"],
                base,
                cur,
                delta,
                row["status"],
            )
        )
    if failures:
        lines.append("")
        lines.append("Failures:")
        for failure in failures:
            lines.append("- " + failure)
    lines.append("")
    return "\n".join(lines)


def self_test():
    import tempfile

    with tempfile.TemporaryDirectory(prefix="bkb-trend-") as tmp:
        engine_base = os.path.join(tmp, "engine-base.json")
        engine_cur = os.path.join(tmp, "engine.json")
        interaction_base = os.path.join(tmp, "interaction-base.json")
        interaction_cur = os.path.join(tmp, "interaction.json")
        with open(engine_base, "w", encoding="utf-8") as f:
            json.dump({
                "scenarios": {
                    "a": {"kind": "process", "ms": {"median_ms": 100.0, "p95_ms": 120.0}},
                    "tiny": {"kind": "in_process", "ms": {"median_ms": 0.005, "p95_ms": 0.006}},
                }
            }, f)
        with open(engine_cur, "w", encoding="utf-8") as f:
            json.dump({
                "scenarios": {
                    "a": {"kind": "process", "ms": {"median_ms": 160.0, "p95_ms": 180.0}},
                    "tiny": {"kind": "in_process", "ms": {"median_ms": 0.010, "p95_ms": 0.011}},
                }
            }, f)
        with open(interaction_base, "w", encoding="utf-8") as f:
            json.dump({
                "scenarios": {
                    "tap_letter_deferred": {
                        "ms": {"median_us": 4.0, "p95_us": 5.0, "median_ms": 0.004}
                    }
                }
            }, f)
        with open(interaction_cur, "w", encoding="utf-8") as f:
            json.dump({
                "scenarios": {
                    "tap_letter_deferred": {
                        "ms": {"median_us": 12.0, "p95_us": 15.0, "median_ms": 0.012}
                    }
                }
            }, f)

        base = collect_metrics(engine_base)
        cur = collect_metrics(engine_cur)
        assert set(base) == {"engine.a", "engine.tiny"}, base
        assert base["engine.a"]["unit"] == "ms", base
        rows, failures = compare_metrics(base, cur, 50.0, ("median",))
        assert len(failures) == 1 and "engine.a" in failures[0], (rows, failures)
        by_name = {row["name"]: row for row in rows}
        assert by_name["engine.tiny"]["status"] == "ok", by_name
        assert by_name["engine.a"]["delta_pct"] == 60.0, by_name

        ibase = collect_metrics(interaction_base)
        icur = collect_metrics(interaction_cur)
        assert ibase["interaction.tap_letter_deferred"]["unit"] == "us", ibase
        assert ibase["interaction.tap_letter_deferred"]["median"] == 4.0
        _, ifail = compare_metrics(ibase, icur, 50.0, ("median",))
        assert len(ifail) == 1 and "interaction.tap_letter_deferred" in ifail[0], ifail

        log_text = (
            "D/betterkb.perf: candidates bg=2ms refresh=1ms p=3 z=4 c=5 r=6 f=7 [a,b]\n"
            "D/betterkb.perf: candidates bg=4ms refresh=3ms p=5 z=6 c=7 r=8 f=9 [a]\n"
            "D/betterkb.perf: engine.tap=а native=1ms act=4ms\n"
            "D/betterkb.perf: engine.tap=б native=3ms act=6ms\n"
            "I/BKB_BENCH: engine_tap_deferred_ru\titers=10\tns=100000\n"
            "I/BKB_BENCH: engine_tap_deferred_ru\titers=10\tns=200000\n"
        )
        log_path = os.path.join(tmp, "perf.log")
        with open(log_path, "w", encoding="utf-8") as f:
            f.write(log_text)
        perf = collect_metrics(log_path)
        assert perf["perf.p"]["median"] == 4.0, perf
        assert perf["perf.p"]["unit"] == "us", perf
        assert perf["perf.f"]["median"] == 8.0, perf
        assert perf["perf.tap_native"]["median"] == 2.0, perf
        assert perf["perf.tap_native"]["unit"] == "ms", perf
        assert perf["perf.tap_act"]["median"] == 5.0, perf
        assert perf["android.engine_tap_deferred_ru"]["unit"] == "us", perf
        assert perf["android.engine_tap_deferred_ru"]["median"] == 15.0, perf

        memory_log = (
            "I/BKB_BENCH: memory_open_total_pss\tvalue=100000\tunit=kB\n"
            "I/BKB_BENCH: memory_open_total_pss\tvalue=104000\tunit=kB\n"
            "I/BKB_BENCH: memory_open_total_pss\tvalue=120000\tunit=kB\n"
            "I/BKB_BENCH: memory_open_native_heap_alloc\tvalue=52428800\tunit=bytes\n"
            "I/BKB_BENCH: memory_open_native_heap_alloc\tvalue=62914560\tunit=bytes\n"
            "I/BKB_BENCH: memory_open_zero\tvalue=0\tunit=kB\n"
            "I/BKB_BENCH: memory_open_negative\tvalue=-5\tunit=kB\n"
        )
        memory_path = os.path.join(tmp, "memory.log")
        with open(memory_path, "w", encoding="utf-8") as f:
            f.write(memory_log)
        mem = collect_metrics(memory_path)
        assert mem["memory.open_total_pss"]["median"] == 104000.0, mem
        assert mem["memory.open_total_pss"]["unit"] == "kb", mem
        assert mem["memory.open_total_pss"]["kind"] == "memory", mem
        assert mem["memory.open_native_heap_alloc"]["median"] == 56320.0, mem
        assert "memory.open_zero" not in mem, mem
        assert "memory.open_negative" not in mem, mem

        memory_base_path = os.path.join(tmp, "memory-base.log")
        memory_cur_path = os.path.join(tmp, "memory-cur.log")
        with open(memory_base_path, "w", encoding="utf-8") as f:
            f.write(
                "I/BKB_BENCH: memory_open_total_pss\tvalue=100000\tunit=kB\n"
                "I/BKB_BENCH: memory_open_native_pss\tvalue=50000\tunit=kB\n"
                "I/BKB_BENCH: memory_open_small\tvalue=1000\tunit=kB\n"
                "I/BKB_BENCH: memory_open_missing\tvalue=50000\tunit=kB\n"
            )
        with open(memory_cur_path, "w", encoding="utf-8") as f:
            f.write(
                "I/BKB_BENCH: memory_open_total_pss\tvalue=160000\tunit=kB\n"
                "I/BKB_BENCH: memory_open_native_pss\tvalue=50000\tunit=kB\n"
                "I/BKB_BENCH: memory_open_small\tvalue=1600\tunit=kB\n"
                "I/BKB_BENCH: memory_open_trimmed_only\tvalue=2000\tunit=kB\n"
            )
        mem_base = collect_metrics(memory_base_path)
        mem_cur = collect_metrics(memory_cur_path)
        mem_rows, mem_failures = compare_metrics(mem_base, mem_cur, 50.0, ("median",))
        mem_by_name = {row["name"]: row for row in mem_rows}
        assert mem_by_name["memory.open_total_pss"]["status"] == "REGRESSION", mem_rows
        assert mem_by_name["memory.open_native_pss"]["status"] == "ok", mem_rows
        assert mem_by_name["memory.open_small"]["status"] == "ok", mem_rows
        assert mem_by_name["memory.open_missing"]["status"] == "missing", mem_rows
        assert mem_by_name["memory.open_trimmed_only"]["status"] == "new", mem_rows
        assert any("memory.open_total_pss" in item for item in mem_failures), mem_failures
        assert any("memory.open_missing" in item for item in mem_failures), mem_failures
        mem_summary = render_summary(mem_rows, True, 50.0, "median", False,
                                     "regression", mem_failures)
        assert "memory | open_total_pss" in mem_summary, mem_summary

        summary = render_summary(rows, True, 50.0, "median", False, "regression", failures)
        assert "Benchmark trend" in summary and "REGRESSION" in summary, summary
        assert "report-only" in summary, summary
    print("self-test ok")
    return 0


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--current", required=False, help="current artifacts directory or file")
    ap.add_argument("--baseline", help="baseline artifacts directory or file")
    ap.add_argument("--threshold-pct", type=float, default=50.0,
                    help="allowed regression %% (default 50)")
    ap.add_argument("--stat", choices=("median", "p95", "both"), default="median")
    ap.add_argument("--gate", action="store_true",
                    help="exit 2 on regression; default is report-only")
    ap.add_argument("--out", help="write JSON trend report to this path")
    ap.add_argument("--summary", help="append a markdown summary to this path")
    ap.add_argument("--self-test", action="store_true", help="run offline synthetic checks and exit")
    args = ap.parse_args()

    if args.self_test:
        return self_test()
    if not args.current:
        ap.error("--current is required")
    if args.threshold_pct < 0:
        ap.error("--threshold-pct must be >= 0")
    stats = ("median", "p95") if args.stat == "both" else (args.stat,)

    try:
        current = collect_metrics(args.current)
    except (OSError, ValueError, json.JSONDecodeError) as exc:
        print("bench trend error: %s" % exc, file=sys.stderr)
        return 1

    baseline = None
    if args.baseline:
        try:
            baseline = collect_metrics(args.baseline)
        except (OSError, ValueError, json.JSONDecodeError) as exc:
            print("bench trend error: %s" % exc, file=sys.stderr)
            return 1

    if baseline is None:
        if args.gate:
            print("bench trend error: --gate requires --baseline", file=sys.stderr)
            return 1
        rows = []
        for name in sorted(current):
            for stat in stats:
                rows.append({
                    "name": name,
                    "stat": stat,
                    "unit": current[name].get("unit", ""),
                    "kind": current[name].get("kind", ""),
                    "baseline": None,
                    "current": current[name].get(stat),
                    "delta_pct": None,
                    "status": "current",
                })
        failures = []
        status = "no_baseline"
    else:
        rows, failures = compare_metrics(baseline, current, args.threshold_pct, stats)
        status = "regression" if failures else "ok"

    print(render_summary(rows, baseline is not None, args.threshold_pct, args.stat,
                         args.gate, status, failures))

    if args.summary:
        path = os.path.abspath(args.summary)
        parent = os.path.dirname(path)
        if parent:
            os.makedirs(parent, exist_ok=True)
        with open(path, "a", encoding="utf-8") as f:
            f.write(render_summary(rows, baseline is not None, args.threshold_pct,
                                   args.stat, args.gate, status, failures))
    if args.out:
        path = os.path.abspath(args.out)
        parent = os.path.dirname(path)
        if parent:
            os.makedirs(parent, exist_ok=True)
        report = {
            "schema": 1,
            "generated_utc": datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="seconds"),
            "status": status,
            "baseline_provided": baseline is not None,
            "gate": bool(args.gate),
            "threshold_pct": args.threshold_pct,
            "stat": args.stat,
            "failures": failures,
            "rows": rows,
            "metrics": {"current": current, "baseline": baseline},
        }
        with open(path, "w", encoding="utf-8") as f:
            json.dump(report, f, ensure_ascii=False, indent=2)
            f.write("\n")

    if args.gate and status == "regression":
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
