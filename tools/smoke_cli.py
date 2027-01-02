#!/usr/bin/env python3
"""CLI smoke checks for betterkb (stdlib only)."""

import json
import os
import subprocess
import sys
import tempfile


def run(binary, *args, ok=True, stdin=None):
    p = subprocess.run([binary, *args], input=stdin, capture_output=True, text=True, timeout=120)
    if ok and p.returncode != 0:
        raise RuntimeError("%s %s failed rc=%d\n%s\n%s" % (binary, args, p.returncode, p.stdout, p.stderr))
    return p


def check(name, cond, detail=""):
    if not cond:
        raise AssertionError("%s failed %s" % (name, detail))
    print("PASS  " + name + (("  (" + detail + ")") if detail else ""))


def main():
    if len(sys.argv) != 2:
        print("usage: smoke_cli.py ./build/betterkb", file=sys.stderr)
        return 2
    binary = sys.argv[1]
    r = run(binary, "version")
    check("version", "betterkb" in r.stdout, r.stdout.strip())
    r = run(binary, "help")
    check("help", "usage" in r.stdout.lower() or "betterkb" in r.stdout.lower())
    r = run(binary, "features")
    check("features", len(r.stdout.strip()) > 0)
    r = run(binary, "privacy")
    check("privacy", "offline" in r.stdout.lower())
    r = run(binary, "dict", "ru", "привет")
    check("dict ru привет", "count:" in r.stdout, r.stdout.splitlines()[0] if r.stdout else "")
    r = run(binary, "suggest", "ru", "прив")
    lines = [line for line in r.stdout.splitlines() if line.strip()]
    check("suggest ru прив", bool(lines) and all(line.startswith("прив") for line in lines),
          r.stdout.strip().replace("\n", "; "))
    r = run(binary, "autocorrect", "ru", "превет")
    check("autocorrect ru превет", "привет" in r.stdout, r.stdout.strip().replace("\n", "; "))
    r = run(binary, "autocorrect", "ru", "веером")
    check("autocorrect ru веером", "вечером" in r.stdout, r.stdout.strip().replace("\n", "; "))
    for word in ("привет", "мама", "папа", "работа", "кот"):
        r = run(binary, "swipe", "ru", word)
        check("swipe ru " + word, word in r.stdout.lower(), r.stdout.strip().replace("\n", "; "))
    r = run(binary, "emoji", "heart")
    check("emoji heart", len(r.stdout.strip()) > 0)
    r = run(binary, "layout", "ru")
    check("layout ru", "й" in r.stdout and "я" in r.stdout)
    r = run(binary, "layout", "en")
    check("layout en", "q" in r.stdout and "m" in r.stdout)
    r = run(binary, "eval", "golden")
    check("eval golden", "golden snapshots ok" in r.stdout, r.stdout.strip())
    r = run(binary, "eval", "report", "--json")
    report = json.loads(r.stdout)
    rows = report.get("rows", [])
    families = {row.get("family") for row in rows}
    check("eval report --json", report.get("schema") == "betterkb.eval.unified.v1"
          and {"autocorrect", "swipe"} <= families, "families=%s" % sorted(families))
    bias_rows = [row for row in rows if str(row.get("family", "")).startswith("tap_bias_")]
    bias_detail = " | ".join(
        "%s:%s pass=%s/%s keep=%s/%s %s" % (
            row.get("lang"), row.get("family"), row.get("passed"), row.get("total"),
            row.get("protected_kept"), row.get("protected_total"), row.get("note"))
        for row in bias_rows)
    check("eval report tap bias rows", bool(bias_rows), bias_detail)
    geom_rows = [row for row in rows if str(row.get("family", "")).startswith("tap_geometry_")]
    geom_detail = " | ".join(
        "%s:%s pass=%s/%s keep=%s/%s" % (
            row.get("lang"), row.get("family"), row.get("passed"), row.get("total"),
            row.get("protected_kept"), row.get("protected_total"))
        for row in geom_rows)
    check("eval report tap geometry rows", bool(geom_rows), geom_detail)
    r = run(binary, "repl", stdin="type привет\nkey space\nkey space\nquit\n")
    check("double space -> period", "Привет. " in r.stdout, "; ".join(r.stdout.strip().splitlines()[-2:]))
    r = run(binary, "repl", stdin="set doubleSpaceTapAddsPunctuation off\ntype привет\nkey space\nkey space\nquit\n")
    check("double space toggle off", "Привет  " in r.stdout, "; ".join(r.stdout.strip().splitlines()[-2:]))
    r = run(binary, "repl", stdin="type веером\nkey space\nquit\n")
    check("REPL autocorrect веером", "вечером " in r.stdout.lower(), "; ".join(r.stdout.strip().splitlines()[-2:]))
    r = run(binary, "definitely-not-a-command", ok=False)
    check("unknown command exits non-zero", r.returncode != 0)
    with tempfile.TemporaryDirectory(prefix="bkb-smoke-") as tmp:
        log_path = os.path.join(tmp, "betterkb.log")
        r = run(binary, "--log", "debug", "--log-file", log_path, "autocorrect", "ru", "превет")
        log_text = open(log_path, encoding="utf-8").read() if os.path.isfile(log_path) else ""
        check("cli --log-file writes structured diagnostics", "ev=decision" in log_text and "src=cli ev=load" in log_text, log_text.splitlines()[0] if log_text else "no log")
    print("SMOKE OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
