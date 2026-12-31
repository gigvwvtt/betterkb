#!/usr/bin/env python3
"""Report-only CLI latency probe (dict load, suggest, autocorrect, swipe)."""

import argparse
import json
import statistics
import subprocess
import sys
import time

CASES = [
    ("dict", ["dict", "ru", "привет"]),
    ("suggest", ["suggest", "ru", "прив"]),
    ("autocorrect", ["autocorrect", "ru", "веером"]),
    ("swipe", ["swipe", "ru", "привет"]),
]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("binary", nargs="?")
    ap.add_argument("--runs", type=int, default=3)
    ap.add_argument("--json")
    ap.add_argument("--summary")
    ap.add_argument("--self-test", action="store_true")
    args = ap.parse_args()
    if args.self_test:
        assert statistics.median([1.0, 3.0, 2.0]) == 2.0
        print("self-test ok")
        return 0
    if not args.binary:
        ap.error("binary is required")
    out = {}
    for name, argv in CASES:
        times = []
        for _ in range(args.runs):
            t0 = time.perf_counter()
            p = subprocess.run([args.binary, *argv], capture_output=True, text=True, timeout=120)
            dt = (time.perf_counter() - t0) * 1000.0
            if p.returncode != 0:
                raise SystemExit("%s failed: %s" % (name, p.stderr))
            times.append(dt)
        out[name] = {
            "ms_min": round(min(times), 2),
            "ms_median": round(statistics.median(times), 2),
            "ms_max": round(max(times), 2),
        }
    table = "| case | min ms | median ms | max ms |\n|---|---|---|---|\n"
    table += "".join(
        "| %s | %.2f | %.2f | %.2f |\n" % (k, v["ms_min"], v["ms_median"], v["ms_max"])
        for k, v in out.items()
    )
    print(table)
    if args.summary:
        with open(args.summary, "a", encoding="utf-8") as f:
            f.write("\n## CLI latency (report-only)\n\n" + table)
    if args.json:
        with open(args.json, "w", encoding="utf-8") as f:
            json.dump(out, f, indent=2)
    return 0


if __name__ == "__main__":
    sys.exit(main())
