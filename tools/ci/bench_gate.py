#!/usr/bin/env python3
"""Performance baseline gate wrapper around tools/bench_engine.py.

Runs the engine benchmark and compares it against a checked-in baseline with an
explicit regression threshold. Shared CI runners are noisy, so pass
--report-only there: regressions are still reported in JSON/summary artifacts
but exit 0. Harness errors (missing binary/baseline, benchmark crash) stay
non-zero so broken setup is not hidden.
"""

import argparse
import datetime
import json
import os
import shlex
import subprocess
import sys

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BENCH_ENGINE = os.path.join(REPO_ROOT, "tools", "bench_engine.py")
DEFAULT_BINARY = "./build/betterkb"
DEFAULT_BASELINE = os.path.join(REPO_ROOT, "tools", "perf", "baseline.json")
DEFAULT_THRESHOLD_PCT = 100.0


def build_command(python, engine, binary, baseline, threshold_pct, repeats, warmup,
                  compare_stat, min_delta_ms, out_json):
    cmd = [
        python,
        engine,
        binary,
        "--repeats", str(repeats),
        "--warmup", str(warmup),
        "--baseline", baseline,
        "--threshold-pct", "%g" % threshold_pct,
        "--compare-stat", compare_stat,
        "--min-delta-ms", "%g" % min_delta_ms,
    ]
    if out_json:
        cmd += ["--out", out_json]
    return cmd


def classify(returncode, report_only):
    if returncode == 0:
        return "ok", 0
    if returncode == 2:
        return "regression", 0 if report_only else 2
    return "error", returncode or 1


def validate_baseline_data(data):
    if not isinstance(data, dict):
        raise ValueError("baseline must be a JSON object")
    scenarios = data.get("scenarios")
    if not isinstance(scenarios, dict) or not scenarios:
        raise ValueError("baseline has no scenarios")
    for name, row in scenarios.items():
        if not isinstance(row, dict) or not isinstance(row.get("ms"), dict):
            raise ValueError("baseline scenario %r has no ms stats" % name)
        if "median_ms" not in row["ms"]:
            raise ValueError("baseline scenario %r has no median_ms" % name)
    return scenarios


def load_baseline(path):
    with open(path, encoding="utf-8") as f:
        return validate_baseline_data(json.load(f))


def render_summary(status, returncode, threshold_pct, compare_stat, repeats, warmup,
                   binary, baseline, report_only, output_text):
    lines = [
        "",
        "## Engine benchmark gate",
        "",
        "| field | value |",
        "|---|---|",
        "| status | %s |" % status,
        "| bench rc | %d |" % returncode,
        "| report-only | %s |" % ("yes" if report_only else "no"),
        "| threshold | +%g%% (%s) |" % (threshold_pct, compare_stat),
        "| repeats / warmup | %d / %d |" % (repeats, warmup),
        "| binary | %s |" % binary,
        "| baseline | %s |" % baseline,
        "",
        "```text",
        output_text.strip(),
        "```",
        "",
    ]
    return "\n".join(lines)


def self_test():
    cmd = build_command("python3", "bench_engine.py", "./build/betterkb", "base.json",
                        100.0, 5, 1, "median", 0.02, "out.json")
    assert "--threshold-pct" in cmd and cmd[cmd.index("--threshold-pct") + 1] == "100", cmd
    assert "--out" in cmd and cmd[-1] == "out.json", cmd
    assert "--binary" not in cmd
    cmd_no_out = build_command("python3", "engine.py", "bin", "base.json",
                               50.0, 7, 0, "both", 0.05, None)
    assert "--out" not in cmd_no_out, cmd_no_out

    assert classify(0, False) == ("ok", 0)
    assert classify(2, False) == ("regression", 2)
    assert classify(2, True) == ("regression", 0)
    assert classify(1, False) == ("error", 1)
    assert classify(1, True) == ("error", 1)

    good = validate_baseline_data(
        {"scenarios": {"a": {"kind": "process", "ms": {"median_ms": 1.0}}}}
    )
    assert "a" in good
    for bad in ({}, {"scenarios": {}}, {"scenarios": {"a": {}}},
                {"scenarios": {"a": {"ms": {"p95_ms": 1.0}}}}):
        try:
            validate_baseline_data(bad)
        except ValueError:
            pass
        else:
            raise AssertionError("accepted bad baseline: %r" % (bad,))

    summary = render_summary("regression", 2, 100.0, "median", 5, 1,
                             "./build/betterkb", "tools/perf/baseline.json",
                             True, "hello bench output")
    assert "Engine benchmark gate" in summary and "+100%" in summary
    assert "hello bench output" in summary and "regression" in summary

    proc = subprocess.run(
        [sys.executable, BENCH_ENGINE, "--self-test"],
        cwd=REPO_ROOT,
        capture_output=True,
        text=True,
        timeout=60,
    )
    assert proc.returncode == 0, (proc.returncode, proc.stdout, proc.stderr)
    print("self-test ok")
    return 0


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--binary", default=os.environ.get("BETTERKB_BINARY", DEFAULT_BINARY))
    ap.add_argument("--baseline", default=DEFAULT_BASELINE)
    ap.add_argument("--threshold-pct", type=float, default=DEFAULT_THRESHOLD_PCT,
                    help="allowed median/p95 regression %% (default 100)")
    ap.add_argument("--repeats", type=int, default=7)
    ap.add_argument("--warmup", type=int, default=1)
    ap.add_argument("--compare-stat", choices=("median", "p95", "both"), default="median")
    ap.add_argument("--min-delta-ms", type=float, default=0.02)
    ap.add_argument("--out", help="raw benchmark JSON output path")
    ap.add_argument("--json", help="gate status JSON output path")
    ap.add_argument("--summary", help="append a markdown summary to this path")
    ap.add_argument("--report-only", action="store_true",
                    help="exit 0 on regression (harness errors still fail)")
    ap.add_argument("--self-test", action="store_true", help="run offline synthetic checks and exit")
    args = ap.parse_args()

    if args.self_test:
        return self_test()
    if args.threshold_pct < 0:
        ap.error("--threshold-pct must be >= 0")
    if args.repeats < 1:
        ap.error("--repeats must be >= 1")
    if args.warmup < 0:
        ap.error("--warmup must be >= 0")
    if args.min_delta_ms < 0:
        ap.error("--min-delta-ms must be >= 0")

    binary = os.path.abspath(args.binary)
    baseline = os.path.abspath(args.baseline)
    if not os.path.isfile(binary) or not os.access(binary, os.X_OK):
        print("bench gate error: binary not found or not executable: %s" % args.binary,
              file=sys.stderr)
        return 1
    if not os.path.isfile(baseline):
        print("bench gate error: baseline not found: %s" % args.baseline, file=sys.stderr)
        return 1
    try:
        load_baseline(baseline)
    except (OSError, ValueError, json.JSONDecodeError) as exc:
        print("bench gate error: invalid baseline %s: %s" % (args.baseline, exc),
              file=sys.stderr)
        return 1

    out_json = os.path.abspath(args.out) if args.out else None
    if out_json:
        parent = os.path.dirname(out_json)
        if parent:
            os.makedirs(parent, exist_ok=True)

    cmd = build_command(
        sys.executable, BENCH_ENGINE, binary, baseline, args.threshold_pct,
        args.repeats, args.warmup, args.compare_stat, args.min_delta_ms, out_json,
    )
    print("+ " + shlex.join(cmd))
    sys.stdout.flush()
    try:
        proc = subprocess.run(
            cmd,
            cwd=REPO_ROOT,
            capture_output=True,
            text=True,
            timeout=1800,
        )
    except (OSError, subprocess.TimeoutExpired) as exc:
        print("bench gate error: benchmark failed to run: %s" % exc, file=sys.stderr)
        return 1

    output = proc.stdout
    if proc.stderr:
        output = (output + "\n" + proc.stderr).strip()
    print(output)
    status, exit_code = classify(proc.returncode, args.report_only)
    print("bench gate status=%s bench_rc=%d exit=%d report_only=%s" % (
        status, proc.returncode, exit_code, "yes" if args.report_only else "no"))

    if args.summary:
        summary = render_summary(
            status, proc.returncode, args.threshold_pct, args.compare_stat,
            args.repeats, args.warmup, args.binary, args.baseline,
            args.report_only, output,
        )
        parent = os.path.dirname(os.path.abspath(args.summary))
        if parent:
            os.makedirs(parent, exist_ok=True)
        with open(args.summary, "a", encoding="utf-8") as f:
            f.write(summary)
    if args.json:
        gate = {
            "schema": 1,
            "generated_utc": datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="seconds"),
            "status": status,
            "bench_returncode": proc.returncode,
            "exit_code": exit_code,
            "report_only": bool(args.report_only),
            "binary": args.binary,
            "baseline": args.baseline,
            "threshold_pct": args.threshold_pct,
            "compare_stat": args.compare_stat,
            "repeats": args.repeats,
            "warmup": args.warmup,
            "results_path": args.out,
        }
        path = os.path.abspath(args.json)
        parent = os.path.dirname(path)
        if parent:
            os.makedirs(parent, exist_ok=True)
        with open(path, "w", encoding="utf-8") as f:
            json.dump(gate, f, ensure_ascii=False, indent=2)
            f.write("\n")
    return exit_code


if __name__ == "__main__":
    sys.exit(main())
