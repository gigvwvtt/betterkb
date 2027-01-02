#!/usr/bin/env python3
"""Repeatable engine benchmark harness for betterkb (stdlib only).

Process scenarios measure end-to-end CLI command time (including data load).
In-process scenarios use `betterkb bench`, which times engine operations with
std.perf.now_ns() and verifies every iteration actually produced the expected
result before reporting.
"""

import argparse
import datetime
import json
import math
import os
import platform
import statistics
import subprocess
import sys
import time

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

PROCESS_SCENARIOS = [
    {
        "name": "startup_version",
        "args": ["version"],
        "description": "minimal CLI process startup (no data load)",
        "verify": lambda out: "betterkb" in out,
    },
    {
        "name": "engine_load_next_word",
        "args": ["next", "ru", "я "],
        "description": "CLI startup, keyboard/data load, next-word candidates",
        "verify": lambda out: bool(out.strip()) and "(no predictions)" not in out,
    },
    {
        "name": "cli_autocorrect_veerom",
        "args": ["autocorrect", "ru", "веером"],
        "description": "CLI startup, data load, autocorrect веером -> вечером",
        "verify": lambda out: "output: вечером" in out and "changed: true" in out,
    },
    {
        "name": "cli_layout_ru",
        "args": ["layout", "ru"],
        "description": "CLI startup, keyboard load, RU layout rendering",
        "verify": lambda out: "й" in out and "я" in out,
    },
]

BENCH_SCENARIOS = [
    "tap_typing_deferred_candidates",
    "tap_typing_eager_candidates",
    "candidate_refresh",
    "candidate_expand",
    "autocorrect_veerom",
    "autocorrect_deep_scan",
    "swipe_rabota",
    "swipe_privet",
    "swipe_mama",
    "swipe_papa",
    "swipe_match_rabota",
    "next_word_prediction",
    "q6_score_merge",
    "nextword_predict_ru",
    "nextword_model_next",
    "nextword_load_ru",
    "q6_load_ru",
    "q6_load_en",
    "gen_ngrams_slice",
    "emoji_search",
    "emoji_load_index",
    "dictionary_prefix_ru",
    "dictionary_fuzzy_candidate",
    "dictionary_fuzzy_10k",
    "dictionary_fuzzy_50k",
    "dictionary_fuzzy_full",
    "dictionary_load_ru",
    "dictionary_load_en",
    "dictionary_text_load_ru",
    "dictionary_text_load_en",
    "dictionary_lookup_text_ru",
    "dictionary_lookup_text_en",
    "layout_render",
    "state_serialize",
]

# Scenarios added after an existing baseline binary may not exist there; the
# harness tracks them when present but does not fail older compare_ref builds.
OPTIONAL_BENCH_SCENARIOS = {
    "candidate_expand",
    "autocorrect_deep_scan",
    "q6_load_ru",
    "q6_load_en",
    "q6_score_merge",
    "gen_ngrams_slice",
    "dictionary_text_load_ru",
    "dictionary_text_load_en",
    "dictionary_lookup_text_ru",
    "dictionary_lookup_text_en",
}


def percentile(values, pct):
    if not values:
        return 0.0
    ordered = sorted(values)
    rank = max(1, int(math.ceil(pct / 100.0 * len(ordered))))
    return ordered[min(rank, len(ordered)) - 1]


def summarize(samples):
    vals = sorted(samples)
    return {
        "repeats": len(vals),
        "median_ms": round(statistics.median(vals), 5),
        "p95_ms": round(percentile(vals, 95.0), 5),
        "min_ms": round(vals[0], 5),
        "max_ms": round(vals[-1], 5),
    }


def parse_bench_output(text):
    parsed = {}
    for line in text.splitlines():
        if not line.startswith("bench\t"):
            continue
        parts = line.split("\t")
        if len(parts) < 5:
            raise ValueError("malformed bench line: %r" % line)
        fields = {}
        for item in parts[2:]:
            if "=" not in item:
                raise ValueError("malformed bench field: %r" % item)
            key, val = item.split("=", 1)
            fields[key] = int(val)
        for key in ("iters", "total_ns", "checked"):
            if key not in fields:
                raise ValueError("missing %s in bench line: %r" % (key, line))
        parsed[parts[1]] = fields
    return parsed


def validated_bench_rows(text):
    rows = parse_bench_output(text)
    for name in BENCH_SCENARIOS:
        if name not in rows:
            if name in OPTIONAL_BENCH_SCENARIOS:
                continue
            raise RuntimeError("bench output missing scenario %s" % name)
        row = rows[name]
        if row["iters"] <= 0:
            raise RuntimeError("%s reported invalid iters" % name)
        if row["checked"] != row["iters"]:
            raise RuntimeError(
                "%s verified only %d/%d iterations" % (name, row["checked"], row["iters"])
            )
        if row["total_ns"] <= 0:
            raise RuntimeError("%s reported non-positive total_ns" % name)
    return rows


def bench_suite_env():
    """Environment for the shared-process `betterkb bench` suite.

    In-process scenarios run one after another in the same process. Pinning
    glibc's mmap threshold disables dynamic threshold growth so a freed large
    allocation from an earlier scenario (for example a Q6 load) cannot leave
    already-faulted free heap pages that make a later dictionary load look
    faster or slower. Both current and compare-ref binaries get the same env.
    """
    env = dict(os.environ)
    tunable = "glibc.malloc.mmap_threshold=131072"
    existing = env.get("GLIBC_TUNABLES", "")
    parts = [part for part in existing.split(":") if part]
    if tunable not in parts:
        parts.append(tunable)
    env["GLIBC_TUNABLES"] = ":".join(parts)
    return env


def run_cli(binary, args, stdout_check=None, timeout=180, env=None):
    t0 = time.perf_counter()
    proc = subprocess.run(
        [binary, *args],
        cwd=REPO_ROOT,
        capture_output=True,
        text=True,
        timeout=timeout,
        env=env,
    )
    elapsed_ms = (time.perf_counter() - t0) * 1000.0
    if proc.returncode != 0:
        raise RuntimeError(
            "%s %s failed rc=%d: %s"
            % (binary, " ".join(args), proc.returncode, proc.stderr.strip())
        )
    if stdout_check is not None and not stdout_check(proc.stdout):
        raise RuntimeError(
            "%s %s produced unexpected output:\n%s"
            % (binary, " ".join(args), proc.stdout[:2000])
        )
    return elapsed_ms, proc.stdout


def measure(binary, repeats, warmup):
    if not os.path.isdir(os.path.join(REPO_ROOT, "data")):
        raise RuntimeError("data directory not found under %s" % REPO_ROOT)

    def check_process(scenario):
        return run_cli(binary, scenario["args"], scenario["verify"])

    suite_env = bench_suite_env()

    def run_bench_suite():
        _, text = run_cli(binary, ["bench"], env=suite_env)
        return validated_bench_rows(text)

    # Warm page cache / CPU before measured repetitions.
    for _ in range(max(0, warmup)):
        for scenario in PROCESS_SCENARIOS:
            check_process(scenario)
        run_bench_suite()

    scenarios = {}
    order = []
    process_names = [s["name"] for s in PROCESS_SCENARIOS]
    samples = {name: [] for name in process_names + BENCH_SCENARIOS}
    memory_samples = {}
    for key in ("heap_allocs", "heap_bytes", "rss_bytes"):
        memory_samples[key] = {name: [] for name in BENCH_SCENARIOS}
    detail_samples = {name: {} for name in BENCH_SCENARIOS}

    for scenario in PROCESS_SCENARIOS:
        name = scenario["name"]
        order.append(name)
        for _ in range(repeats):
            elapsed_ms, _ = check_process(scenario)
            samples[name].append(elapsed_ms)
        scenarios[name] = {
            "kind": "process",
            "unit": "ms",
            "description": scenario["description"],
        }

    for _ in range(repeats):
        rows = run_bench_suite()
        for name in BENCH_SCENARIOS:
            if name not in rows:
                continue
            row = rows[name]
            samples[name].append(row["total_ns"] / float(row["iters"]) / 1e6)
            if "allocs" in row:
                memory_samples["heap_allocs"][name].append(
                    row["allocs"] / float(row["iters"]))
            if "heap_bytes" in row:
                memory_samples["heap_bytes"][name].append(
                    row["heap_bytes"] / float(row["iters"]))
            if "rss_bytes" in row and row["rss_bytes"] > 0:
                memory_samples["rss_bytes"][name].append(float(row["rss_bytes"]))
            for key, val in row.items():
                if key in ("iters", "total_ns", "checked", "allocs", "heap_bytes", "rss_bytes"):
                    continue
                detail_samples[name].setdefault(key, []).append(float(val))

    for name in BENCH_SCENARIOS:
        if not samples[name]:
            continue
        order.append(name)
        scenarios[name] = {
            "kind": "in_process",
            "unit": "ms",
            "description": "per-iteration engine time inside betterkb bench (verified)",
        }

    for name in order:
        scenarios[name]["ms"] = summarize(samples[name])
        scenarios[name]["samples_ms"] = [round(v, 5) for v in samples[name]]
        memory = {}
        for key in ("heap_allocs", "heap_bytes", "rss_bytes"):
            vals = memory_samples[key].get(name, [])
            if vals:
                memory[key] = round(statistics.median(vals), 2)
        for key, vals in detail_samples.get(name, {}).items():
            if vals:
                memory[key] = round(statistics.median(vals), 2)
        if memory:
            scenarios[name]["memory"] = memory

    return order, scenarios


def compare_results(baseline, current, threshold_pct, stats=("median",), min_delta_ms=0.02):
    rows = []
    failures = []
    base_scenarios = baseline.get("scenarios", {})
    cur_scenarios = current.get("scenarios", {})
    for name in base_scenarios:
        if name not in cur_scenarios:
            failures.append("%s: missing from current run" % name)
            rows.append((name, "-", "-", "missing", "FAIL"))
            continue
        kind = cur_scenarios[name].get("kind") or base_scenarios[name].get("kind")
        floor_ms = max(min_delta_ms, 2.0) if kind == "process" else min_delta_ms
        for stat in stats:
            base_val = base_scenarios[name]["ms"].get("%s_ms" % stat)
            cur_val = cur_scenarios[name]["ms"].get("%s_ms" % stat)
            if base_val is None or cur_val is None:
                continue
            delta_pct = ((cur_val - base_val) / base_val * 100.0) if base_val else 0.0
            limit = base_val * (1.0 + threshold_pct / 100.0)
            regressed = cur_val > limit and (cur_val - base_val) > floor_ms
            status = "REGRESSION" if regressed else "ok"
            rows.append((name, stat, round(base_val, 5), round(cur_val, 5), round(delta_pct, 1), status))
            if regressed:
                failures.append(
                    "%s %s: %.5f ms > baseline %.5f ms (+%.1f%%, limit +%.1f%%)"
                    % (name, stat, cur_val, base_val, delta_pct, threshold_pct)
                )
    return rows, failures


def print_table(order, scenarios):
    print("| scenario | kind | median ms | p95 ms | min ms | max ms |")
    print("|---|---|---|---|---|---|")
    for name in order:
        sc = scenarios[name]
        ms = sc["ms"]
        print(
            "| %s | %s | %.4f | %.4f | %.4f | %.4f |"
            % (name, sc["kind"], ms["median_ms"], ms["p95_ms"], ms["min_ms"], ms["max_ms"])
        )
    memory_order = [name for name in order if scenarios[name].get("memory")]
    if memory_order:
        print("")
        print("| scenario | heap allocs/iter | heap bytes/iter | rss bytes |")
        print("|---|---|---|---|")
        for name in memory_order:
            mem = scenarios[name]["memory"]
            print(
                "| %s | %.1f | %.1f | %.0f |"
                % (
                    name,
                    mem.get("heap_allocs", 0.0),
                    mem.get("heap_bytes", 0.0),
                    mem.get("rss_bytes", 0.0),
                )
            )


def self_test():
    stats = summarize([10.0, 10.0, 11.0, 12.0, 12.0, 12.0, 13.0])
    assert stats["median_ms"] == 12.0, stats
    assert stats["min_ms"] == 10.0 and stats["max_ms"] == 13.0, stats
    assert stats["p95_ms"] == 13.0, stats
    assert percentile([1.0, 2.0, 3.0, 4.0, 5.0], 50.0) == 3.0
    assert percentile([], 95.0) == 0.0

    sample = (
        "bench\ttap_typing_deferred_candidates\titers=10\ttotal_ns=2500000\tchecked=10\n"
        "bench\tcandidate_refresh\titers=4\ttotal_ns=400000\tchecked=4\n"
    )
    parsed = parse_bench_output(sample)
    assert parsed["candidate_refresh"]["total_ns"] == 400000
    assert parsed["tap_typing_deferred_candidates"]["checked"] == 10

    suite_env = bench_suite_env()
    assert "glibc.malloc.mmap_threshold=131072" in suite_env["GLIBC_TUNABLES"].split(":")

    baseline = {
        "scenarios": {
            "a": {"ms": {"median_ms": 10.0, "p95_ms": 12.0}},
            "tiny": {"ms": {"median_ms": 0.005, "p95_ms": 0.006}},
        }
    }
    passing = {
        "scenarios": {
            "a": {"ms": {"median_ms": 12.0, "p95_ms": 13.0}},
            "tiny": {"ms": {"median_ms": 0.010, "p95_ms": 0.010}},
        }
    }
    rows, failures = compare_results(baseline, passing, 30.0, ("median",), 0.02)
    assert not failures, (rows, failures)

    regressed = {
        "scenarios": {
            "a": {"ms": {"median_ms": 14.0, "p95_ms": 15.0}},
            "tiny": {"ms": {"median_ms": 0.010, "p95_ms": 0.010}},
        }
    }
    rows, failures = compare_results(baseline, regressed, 30.0, ("median",), 0.02)
    assert any("a median" in f for f in failures), failures

    missing = {"scenarios": {"a": {"ms": {"median_ms": 10.0, "p95_ms": 12.0}}}}
    _, failures = compare_results(baseline, missing, 30.0, ("median",), 0.02)
    assert any("tiny" in f for f in failures), failures

    print("self-test ok")
    return 0


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("binary", nargs="?", default="./build/betterkb")
    ap.add_argument("--repeats", type=int, default=7, help="measured repetitions (default 7)")
    ap.add_argument("--warmup", type=int, default=1, help="unmeasured warmup passes (default 1)")
    ap.add_argument("--out", help="write JSON results to this path")
    ap.add_argument("--baseline", help="compare against a baseline JSON file")
    ap.add_argument("--threshold-pct", type=float, default=50.0, help="allowed median/p95 regression %%")
    ap.add_argument("--compare-stat", choices=("median", "p95", "both"), default="median")
    ap.add_argument("--min-delta-ms", type=float, default=0.02, help="ignore absolute deltas below this (2 ms for process scenarios)")
    ap.add_argument("--self-test", action="store_true", help="run offline synthetic checks and exit")
    args = ap.parse_args()

    if args.self_test:
        return self_test()
    if args.repeats < 1:
        ap.error("--repeats must be >= 1")
    if args.warmup < 0:
        ap.error("--warmup must be >= 0")

    binary = args.binary
    if os.path.exists(binary):
        binary = os.path.abspath(binary)
    try:
        order, scenarios = measure(binary, args.repeats, args.warmup)
    except Exception as exc:
        print("benchmark failed: %s" % exc, file=sys.stderr)
        return 1

    stats = ("median", "p95") if args.compare_stat == "both" else (args.compare_stat,)
    display_binary = binary
    try:
        rel = os.path.relpath(binary, REPO_ROOT)
        if not rel.startswith(".."):
            display_binary = rel
    except ValueError:
        pass
    result = {
        "schema": 1,
        "generated_utc": datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="seconds"),
        "meta": {
            "binary": display_binary,
            "platform": platform.platform(),
            "machine": platform.machine(),
            "processor": platform.processor() or "unknown",
            "cpu_count": os.cpu_count(),
            "python": platform.python_version(),
            "repeats": args.repeats,
            "warmup": args.warmup,
            "method": "process=CLI wall clock incl. data load; in_process=per-iteration ns/iters from betterkb bench",
            "in_process_env": "glibc.malloc.mmap_threshold=131072",
        },
        "scenarios": scenarios,
    }

    print_table(order, scenarios)

    failures = []
    if args.baseline:
        with open(args.baseline, encoding="utf-8") as f:
            baseline = json.load(f)
        rows, failures = compare_results(
            baseline, result, args.threshold_pct, stats, args.min_delta_ms
        )
        print("")
        print("| scenario | stat | baseline ms | current ms | delta % | status |")
        print("|---|---|---|---|---|---|")
        for row in rows:
            if len(row) == 6:
                print("| %s | %s | %s | %s | %s | %s |" % row)
            else:
                print("| %s | %s | %s | %s | %s |" % row)
        if failures:
            print("\nbaseline comparison FAILED (threshold +%.1f%%):" % args.threshold_pct)
            for item in failures:
                print("  - " + item)
        else:
            print("\nbaseline comparison ok (threshold +%.1f%%)" % args.threshold_pct)

    if args.out:
        out_path = os.path.abspath(args.out)
        parent = os.path.dirname(out_path)
        if parent:
            os.makedirs(parent, exist_ok=True)
        with open(out_path, "w", encoding="utf-8") as f:
            json.dump(result, f, ensure_ascii=False, indent=2)
            f.write("\n")

    return 2 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
