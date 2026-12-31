#!/usr/bin/env python3
"""Parse `blood test` output into a summary and fail on zero/failed tests."""

import argparse
import json
import re
import sys


def parse_log(text):
    runs = re.findall(
        r"listed=(\d+)\s+picked=(\d+)\s+executed=(\d+)\s+passed=(\d+)\s+failed=(\d+)\s+skipped=(\d+)\s+refused=(\d+)",
        text,
    )
    totals = {k: 0 for k in ("listed", "picked", "executed", "passed", "failed", "skipped", "refused")}
    for row in runs:
        for key, val in zip(("listed", "picked", "executed", "passed", "failed", "skipped", "refused"), row):
            totals[key] += int(val)
    return totals


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--log")
    ap.add_argument("--summary")
    ap.add_argument("--json")
    ap.add_argument("--self-test", action="store_true")
    args = ap.parse_args()

    if args.self_test:
        sample = "ok listed=0 picked=2 executed=2 passed=2 failed=0 skipped=0 refused=0\n"
        parsed = parse_log(sample)
        assert parsed["passed"] == 2 and parsed["failed"] == 0, parsed
        bad = parse_log("listed=0 picked=0 executed=0 passed=0 failed=0 skipped=0 refused=0")
        assert bad["passed"] == 0
        print("self-test ok")
        return 0
    if not args.log:
        ap.error("--log is required")
    import os
    if os.path.exists("golden_dump.txt"):
        with open("golden_dump.txt", encoding="utf-8") as gf:
            print(gf.read())

    with open(args.log, encoding="utf-8", errors="replace") as f:
        text = f.read()
    totals = parse_log(text)
    ok = totals["failed"] == 0 and totals["passed"] > 0 and totals["refused"] == 0
    summary = "| passed | failed | skipped | refused |\n|---|---|---|---|\n| %d | %d | %d | %d |\n" % (
        totals["passed"], totals["failed"], totals["skipped"], totals["refused"]
    )
    print(summary)
    if args.summary:
        with open(args.summary, "a", encoding="utf-8") as f:
            f.write("\n## Blood tests\n\n" + summary)
    if args.json:
        with open(args.json, "w", encoding="utf-8") as f:
            json.dump(totals, f, indent=2)
    if not ok:
        print("FAILED: zero tests or failures/refusals", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
