#!/usr/bin/env python3
"""Standalone interaction/editor/FFI benchmark harness for betterkb.

Runs `betterkb bench-interaction` and reports per-iteration timings for
keystroke dispatch, editor/text operations, layout, emoji, persistence and
mobile FFI/JSON snapshots. Python 3 stdlib only.

The existing `tools/bench_engine.py` and `tools/perf/baseline.json` are not
touched by this harness. Use `--baseline` with a JSON file produced by `--out`
to compare medians.
"""

import argparse
import ctypes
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

SCENARIOS = [
    "tap_letter_deferred",
    "tap_letter_eager",
    "tap_word_deferred",
    "tap_shift",
    "tap_space",
    "tap_punctuation",
    "tap_backspace_short",
    "editor_insert_end_short",
    "editor_insert_end_10k_steady",
    "editor_insert_end_10k_reset",
    "editor_backspace_end_10k_steady",
    "editor_replace_range_10k",
    "editor_move_word_left_10k",
    "editor_word_delete_start_10k",
    "word_start_10k",
    "text_cp_index_10k",
    "text_char_slice_10k",
    "text_lower_10k",
    "text_upper_10k",
    "layout_build_ru",
    "layout_nearest_ru",
    "layout_key_by_label_ru",
    "emoji_search_heart",
    "emoji_rule_for_word",
    "emoji_index_load",
    "context_correction_offer",
    "persist_serialize",
    "persist_apply",
]

FFI_SCENARIOS = [
    "ffi_state_json",
    "ffi_fast_state_json",
    "ffi_fast_delta_json",
    "ffi_state_export",
    "ffi_import_state",
    "ffi_layout_json",
    "ffi_emoji_search",
    "ffi_tap_deferred",
    "ffi_tap_deferred_delta",
]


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
        "median_us": round(statistics.median(vals) * 1000.0, 3),
        "p95_us": round(percentile(vals, 95.0) * 1000.0, 3),
        "min_us": round(vals[0] * 1000.0, 3),
        "max_us": round(vals[-1] * 1000.0, 3),
        "median_ms": round(statistics.median(vals), 6),
    }


def parse_bench_output(text):
    parsed = {}
    for line in text.splitlines():
        if not line.startswith("bench\t"):
            continue
        parts = line.split("\t")
        if len(parts) != 5:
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


def validated_rows(text):
    rows = parse_bench_output(text)
    for name in SCENARIOS:
        if name not in rows:
            raise RuntimeError("bench-interaction output missing scenario %s" % name)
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


def resolve_data_dir():
    env = os.environ.get("BETTERKB_DATA")
    if env:
        return os.path.abspath(env)
    for rel in ("data", os.path.join("data", "public"), os.path.join("fixtures", "mini")):
        candidate = os.path.join(REPO_ROOT, rel)
        if (os.path.isfile(os.path.join(candidate, "ru_frequency.txt"))
                or os.path.isfile(os.path.join(candidate, "ru_swipe_frequency.txt"))):
            return candidate
    return os.path.join(REPO_ROOT, "data")


def run_suite(binary, timeout=300):
    t0 = time.perf_counter()
    proc = subprocess.run(
        [binary, "bench-interaction"],
        cwd=REPO_ROOT,
        capture_output=True,
        text=True,
        timeout=timeout,
    )
    elapsed_ms = (time.perf_counter() - t0) * 1000.0
    if proc.returncode != 0:
        raise RuntimeError(
            "%s bench-interaction failed rc=%d: %s"
            % (binary, proc.returncode, proc.stderr.strip())
        )
    return elapsed_ms, validated_rows(proc.stdout)


def measure(binary, repeats, warmup):
    data_dir = resolve_data_dir()
    if not os.path.isdir(data_dir):
        raise RuntimeError("data directory not found: %s" % data_dir)
    if not os.path.exists(binary):
        raise RuntimeError("binary not found: %s" % binary)
    for _ in range(max(0, warmup)):
        run_suite(binary)
    samples = {name: [] for name in SCENARIOS}
    suite_ms = []
    for _ in range(repeats):
        elapsed_ms, rows = run_suite(binary)
        suite_ms.append(elapsed_ms)
        for name in SCENARIOS:
            row = rows[name]
            samples[name].append(row["total_ns"] / float(row["iters"]) / 1e6)
    scenarios = {}
    for name in SCENARIOS:
        scenarios[name] = {
            "unit": "ms",
            "ms": summarize(samples[name]),
            "samples_ms": [round(v, 6) for v in samples[name]],
        }
    return scenarios, suite_ms



def load_ffi(lib_path):
    lib = ctypes.CDLL(os.path.abspath(lib_path))
    u64 = ctypes.c_uint64
    c_u8p = ctypes.POINTER(ctypes.c_uint8)
    c_bytes = ctypes.c_char_p
    lib.bkb_open.argtypes = [c_bytes, ctypes.c_size_t, c_bytes, ctypes.c_size_t]
    lib.bkb_open.restype = u64
    lib.bkb_close.argtypes = [u64]
    lib.bkb_close.restype = None
    lib.bkb_state.argtypes = [u64, c_u8p, ctypes.c_size_t]
    lib.bkb_state.restype = u64
    lib.bkb_fast_state.argtypes = [u64, c_u8p, ctypes.c_size_t]
    lib.bkb_fast_state.restype = u64
    lib.bkb_fast_delta.argtypes = [u64, c_u8p, ctypes.c_size_t]
    lib.bkb_fast_delta.restype = u64
    lib.bkb_export_state.argtypes = [u64, c_u8p, ctypes.c_size_t]
    lib.bkb_export_state.restype = u64
    lib.bkb_import_state_at.argtypes = [u64, c_bytes, ctypes.c_size_t, ctypes.c_int64]
    lib.bkb_import_state_at.restype = u64
    lib.bkb_layout.argtypes = [u64, c_u8p, ctypes.c_size_t]
    lib.bkb_layout.restype = u64
    lib.bkb_emoji_search.argtypes = [u64, c_bytes, ctypes.c_size_t, u64, c_u8p, ctypes.c_size_t]
    lib.bkb_emoji_search.restype = u64
    lib.bkb_set_text.argtypes = [u64, c_bytes, ctypes.c_size_t]
    lib.bkb_set_text.restype = u64
    lib.bkb_tap_deferred.argtypes = [u64, c_bytes, ctypes.c_size_t, ctypes.c_double, ctypes.c_double]
    lib.bkb_tap_deferred.restype = u64
    return lib


def measure_ffi(lib_path, repeats, warmup):
    lib = load_ffi(lib_path)
    data_dir = resolve_data_dir()
    data = data_dir.encode("utf-8")
    h = lib.bkb_open(data, len(data), b"ru", 2)
    if h == 0:
        raise RuntimeError("bkb_open failed for data_dir=%s" % data_dir)
    h2 = lib.bkb_open(data, len(data), b"ru", 2)
    if h2 == 0:
        lib.bkb_close(h)
        raise RuntimeError("bkb_open failed for second handle at data_dir=%s" % data_dir)
    cap = 65536
    buf = (ctypes.c_uint8 * cap)()
    buf_p = ctypes.cast(buf, ctypes.POINTER(ctypes.c_uint8))
    buf2 = (ctypes.c_uint8 * cap)()
    buf2_p = ctypes.cast(buf2, ctypes.POINTER(ctypes.c_uint8))
    now_ns = time.perf_counter_ns
    samples = {name: [] for name in FFI_SCENARIOS}
    sizes = {}
    try:
        # One-time warmup and size capture.
        lib.bkb_set_text(h, b"\xd0\xbf\xd1\x80\xd0\xb8\xd0\xb2\xd0\xb5\xd1\x82", 12)
        n = lib.bkb_state(h, buf_p, cap)
        sizes["state_json_bytes"] = int(n)
        sizes["fast_state_json_bytes"] = int(lib.bkb_fast_state(h, buf_p, cap))
        lib.bkb_set_text(h, b"\xd0\xbf\xd1\x80\xd0\xb8\xd0\xb2", 8)
        lib.bkb_fast_delta(h, buf_p, cap)
        lib.bkb_set_text(h, b"\xd0\xbf\xd1\x80\xd0\xb8\xd0\xb2\xd0\xb5\xd1\x82", 12)
        n = lib.bkb_fast_delta(h, buf_p, cap)
        sizes["fast_delta_json_bytes"] = int(n)
        lib.bkb_set_text(h, b"", 0)
        lib.bkb_fast_delta(h, buf_p, cap)
        n = lib.bkb_export_state(h, buf_p, cap)
        sizes["export_state_bytes"] = int(n)
        state_text = ctypes.string_at(buf_p, int(n))
        sizes["layout_json_bytes"] = int(lib.bkb_layout(h, buf_p, cap))
        lib.bkb_set_text(h, b"\xd0\xbf\xd1\x80\xd0\xb8\xd0\xb2\xd0\xb5\xd1\x82", 12)

        def run_once(name):
            if name == "ffi_state_json":
                lib.bkb_set_text(h, b"\xd0\xbf\xd1\x80\xd0\xb8\xd0\xb2\xd0\xb5\xd1\x82", 12)
                t0 = now_ns()
                n = lib.bkb_state(h, buf_p, cap)
                t1 = now_ns()
                return t1 - t0, n > 100 and buf[0] == 123 and b"\"theme\":" in bytes(buf[:n])
            if name == "ffi_fast_state_json":
                lib.bkb_set_text(h, b"\xd0\xbf\xd1\x80\xd0\xb8\xd0\xb2\xd0\xb5\xd1\x82", 12)
                t0 = now_ns()
                n = lib.bkb_fast_state(h, buf_p, cap)
                t1 = now_ns()
                return t1 - t0, n > 20 and buf[0] == 123 and b"\"candidates\":" in bytes(buf[:n])
            if name == "ffi_fast_delta_json":
                lib.bkb_set_text(h, b"\xd0\xbf\xd1\x80\xd0\xb8\xd0\xb2", 8)
                lib.bkb_fast_delta(h, buf_p, cap)
                lib.bkb_set_text(h, b"\xd0\xbf\xd1\x80\xd0\xb8\xd0\xb2\xd0\xb5\xd1\x82", 12)
                t0 = now_ns()
                n = lib.bkb_fast_delta(h, buf_p, cap)
                t1 = now_ns()
                return t1 - t0, n > 20 and b"\"s\":\"\xd0\xb5\xd1\x82\"" in bytes(buf[:n])
            if name == "ffi_state_export":
                t0 = now_ns()
                n = lib.bkb_export_state(h, buf_p, cap)
                t1 = now_ns()
                return t1 - t0, n > 20 and bytes(buf[:15]) == b"betterkb-state\t"
            if name == "ffi_import_state":
                t0 = now_ns()
                r = lib.bkb_import_state_at(h2, state_text, len(state_text), 0)
                t1 = now_ns()
                return t1 - t0, r == 1
            if name == "ffi_layout_json":
                t0 = now_ns()
                n = lib.bkb_layout(h, buf_p, cap)
                t1 = now_ns()
                return t1 - t0, n > 200 and buf[0] == 123 and b"\"keys\":[" in bytes(buf[:n])
            if name == "ffi_emoji_search":
                q = b"heart"
                t0 = now_ns()
                n = lib.bkb_emoji_search(h, q, len(q), 20, buf_p, cap)
                t1 = now_ns()
                return t1 - t0, n > 4 and buf[0] == 91 and buf[n - 1] == 93
            if name == "ffi_tap_deferred":
                lib.bkb_set_text(h, b"", 0)
                t0 = now_ns()
                r = lib.bkb_tap_deferred(h, b"\xd0\xbf", 2, 0.0, 0.0)
                t1 = now_ns()
                return t1 - t0, r == 1
            if name == "ffi_tap_deferred_delta":
                lib.bkb_set_text(h, b"", 0)
                lib.bkb_fast_delta(h, buf_p, cap)
                t0 = now_ns()
                r = lib.bkb_tap_deferred(h, b"\xd0\xbf", 2, 0.0, 0.0)
                n = lib.bkb_fast_delta(h, buf_p, cap)
                t1 = now_ns()
                data_out = bytes(buf[:n])
                return t1 - t0, r == 1 and n > 20 and b"\"s\":\"\xd0" in data_out and b"\"candidates\":" in data_out
            raise KeyError(name)

        for name in FFI_SCENARIOS:
            for _ in range(max(0, warmup)):
                _, good = run_once(name)
                if not good:
                    raise RuntimeError("ffi warmup check failed for %s" % name)
            for _ in range(repeats):
                ns, good = run_once(name)
                if not good:
                    raise RuntimeError("ffi check failed for %s" % name)
                samples[name].append(ns / 1e6)
    finally:
        lib.bkb_close(h2)
        lib.bkb_close(h)
    scenarios = {}
    for name in FFI_SCENARIOS:
        scenarios[name] = {
            "unit": "ms",
            "ms": summarize(samples[name]),
            "samples_ms": [round(v, 6) for v in samples[name]],
        }
    return scenarios, sizes

def compare(baseline, current, threshold_pct, min_delta_ms=0.005):
    rows = []
    failures = []
    base_scenarios = baseline.get("scenarios", {})
    cur_scenarios = current.get("scenarios", {})
    for name in base_scenarios:
        if name not in cur_scenarios:
            failures.append("%s: missing from current run" % name)
            rows.append((name, "-", "-", "missing", "FAIL"))
            continue
        b = base_scenarios[name]["ms"].get("median_ms")
        c = cur_scenarios[name]["ms"].get("median_ms")
        if b is None or c is None or b <= 0:
            continue
        delta_pct = (c - b) / b * 100.0
        limit = b * (1.0 + threshold_pct / 100.0)
        regressed = c > limit and (c - b) > min_delta_ms
        rows.append((name, b, c, delta_pct, "REGRESSION" if regressed else "ok"))
        if regressed:
            failures.append(
                "%s: %.6f ms > baseline %.6f ms (+%.1f%%, limit +%.1f%%)"
                % (name, c, b, delta_pct, threshold_pct)
            )
    return rows, failures


def print_table(scenarios, names=None):
    print("| scenario | median us | min us | p95 us | max us | samples |")
    print("|---|---|---|---|---|---|")
    for name in (names or list(scenarios.keys())):
        ms = scenarios[name]["ms"]
        print(
            "| %s | %.3f | %.3f | %.3f | %.3f | %d |"
            % (
                name,
                ms["median_us"],
                ms["min_us"],
                ms["p95_us"],
                ms["max_us"],
                ms["repeats"],
            )
        )


def self_test():
    prev_data = os.environ.get("BETTERKB_DATA")
    try:
        os.environ["BETTERKB_DATA"] = "bench-data"
        assert resolve_data_dir() == os.path.abspath("bench-data")
        os.environ.pop("BETTERKB_DATA", None)
        assert os.path.isdir(resolve_data_dir())
    finally:
        if prev_data is None:
            os.environ.pop("BETTERKB_DATA", None)
        else:
            os.environ["BETTERKB_DATA"] = prev_data

    stats = summarize([0.010, 0.010, 0.011, 0.012, 0.012, 0.012, 0.013])
    assert stats["median_us"] == 12.0, stats
    assert stats["min_us"] == 10.0 and stats["max_us"] == 13.0, stats
    assert stats["p95_us"] == 13.0, stats
    assert percentile([1.0, 2.0, 3.0, 4.0, 5.0], 50.0) == 3.0
    assert percentile([], 95.0) == 0.0

    lines = []
    for i, name in enumerate(SCENARIOS):
        lines.append(
            "bench\t%s\titers=10\ttotal_ns=%d\tchecked=10" % (name, 100000 + i)
        )
    parsed = validated_rows("\n".join(lines) + "\n")
    assert parsed["tap_letter_deferred"]["checked"] == 10
    assert parsed[SCENARIOS[-1]]["total_ns"] == 100000 + len(SCENARIOS) - 1
    try:
        bad = "\n".join(lines[:-1]) + "\n"
        validated_rows(bad)
    except RuntimeError:
        pass
    else:
        raise AssertionError("missing scenario was accepted")
    bad_check = [l for l in lines]
    bad_check[0] = "bench\ttap_letter_deferred\titers=10\ttotal_ns=100000\tchecked=9"
    try:
        validated_rows("\n".join(bad_check) + "\n")
    except RuntimeError:
        pass
    else:
        raise AssertionError("failed check count was accepted")

    base = {
        "scenarios": {
            "persist_serialize": {"ms": {"median_ms": 0.01}},
            "slow": {"ms": {"median_ms": 0.01}},
        }
    }
    cur = {
        "scenarios": {
            "persist_serialize": {"ms": {"median_ms": 0.012}},
            "slow": {"ms": {"median_ms": 0.5}},
        }
    }
    rows, failures = compare(base, cur, 50.0)
    assert len(rows) == 2 and len(failures) == 1 and "slow" in failures[0], (rows, failures)

    # Offline parser checks only; the CLI is not executed by --self-test.
    print("self-test ok")


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("binary", nargs="?", default="./build/betterkb")
    ap.add_argument("--self-test", action="store_true")
    ap.add_argument("--repeats", type=int, default=7)
    ap.add_argument("--warmup", type=int, default=1)
    ap.add_argument("--out", help="write JSON results")
    ap.add_argument("--baseline", help="compare medians against this JSON file")
    ap.add_argument("--threshold-pct", type=float, default=50.0)
    ap.add_argument("--min-delta-ms", type=float, default=0.005)
    ap.add_argument("--ffi-lib", help="optional desktop cdylib for FFI/JSON scenarios")
    args = ap.parse_args()

    if args.self_test:
        self_test()
        return 0
    if args.repeats <= 0:
        ap.error("--repeats must be positive")

    scenarios, suite_ms = measure(args.binary, args.repeats, args.warmup)
    ffi_sizes = {}
    if args.ffi_lib:
        ffi_scenarios, ffi_sizes = measure_ffi(args.ffi_lib, args.repeats, args.warmup)
        scenarios.update(ffi_scenarios)
    result = {
        "generated_at": datetime.datetime.now(datetime.timezone.utc).isoformat(),
        "host": {
            "system": platform.system(),
            "release": platform.release(),
            "machine": platform.machine(),
            "cpus": os.cpu_count(),
            "python": platform.python_version(),
        },
        "binary": os.path.abspath(args.binary),
        "repeats": args.repeats,
        "warmup": args.warmup,
        "suite_ms": [round(v, 3) for v in suite_ms],
        "ffi_lib": os.path.abspath(args.ffi_lib) if args.ffi_lib else None,
        "payload_sizes": ffi_sizes,
        "scenarios": scenarios,
    }
    print_table(scenarios)
    if ffi_sizes:
        print("payload sizes: " + ", ".join("%s=%d" % kv for kv in sorted(ffi_sizes.items())))
    print(
        "\nsuite wall ms: median %.1f, min %.1f, max %.1f"
        % (
            statistics.median(suite_ms),
            min(suite_ms),
            max(suite_ms),
        )
    )
    if args.out:
        with open(args.out, "w", encoding="utf-8") as f:
            json.dump(result, f, indent=2)
        print("wrote %s" % args.out)
    rc = 0
    if args.baseline:
        with open(args.baseline, encoding="utf-8") as f:
            baseline = json.load(f)
        rows, failures = compare(
            baseline, result, args.threshold_pct, args.min_delta_ms
        )
        print("\n| scenario | baseline ms | current ms | delta % | status |")
        print("|---|---|---|---|---|")
        for name, b, c, delta, status in rows:
            if isinstance(b, float):
                print("| %s | %.6f | %.6f | %+.1f | %s |" % (name, b, c, delta, status))
            else:
                print("| %s | %s | %s | %s | %s |" % (name, b, c, delta, status))
        for failure in failures:
            print("REGRESSION: %s" % failure, file=sys.stderr)
        rc = 2 if failures else 0
    return rc


if __name__ == "__main__":
    sys.exit(main())
