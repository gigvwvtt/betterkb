#!/usr/bin/env python3
"""Pull and merge on-device betterkb debug logs from a debug APK over adb.

The debug build writes rotating daily files under filesDir/logs. This script
lists them through `run-as`, saves raw copies and writes one chronological
merged file so long runs can be analyzed without manual adb copying.

`--self-test` exercises naming, ordering, merging and output writing offline.
"""

import argparse
import datetime
import json
import os
import re
import shlex
import subprocess
import sys
import tempfile

PKG = "ru.betterkb.mobile"
REMOTE_DIR = "files/logs"
PREFIX = "betterkb-perf-"
NAME_RE = re.compile(r"^betterkb-perf-(\d{4}-\d{2}-\d{2})(?:\.(\d+))?\.log$")


class AdbError(RuntimeError):
    pass


def parse_log_name(name, prefix=PREFIX):
    """Return (day, rotation_index) or None. Rotation index 0 is active."""
    if not name.startswith(prefix):
        return None
    middle = name[len(prefix):]
    if not middle.endswith(".log"):
        return None
    middle = middle[:-4]
    if len(middle) < 10:
        return None
    day = middle[:10]
    if not re.match(r"^\d{4}-\d{2}-\d{2}$", day):
        return None
    rest = middle[10:]
    if rest == "":
        return day, 0
    if not rest.startswith("."):
        return None
    try:
        index = int(rest[1:])
    except ValueError:
        return None
    if index <= 0:
        return None
    return day, index


def sort_oldest_first(names, prefix=PREFIX):
    parsed = []
    for name in names:
        info = parse_log_name(name, prefix)
        if info is None:
            continue
        day, index = info
        # Same-day .2 is oldest, .1 next, active (.0) newest.
        parsed.append((day, -index, name))
    parsed.sort()
    return [name for _, _, name in parsed]


def merge_contents(contents):
    out = bytearray()
    for data in contents:
        if not data:
            continue
        out.extend(data)
        if not data.endswith(b"\n"):
            out.extend(b"\n")
    return bytes(out)


def adb_base(serial=None):
    cmd = ["adb"]
    if serial:
        cmd += ["-s", serial]
    return cmd


def run_adb(args, serial=None, timeout=60):
    cmd = adb_base(serial) + list(args)
    try:
        return subprocess.run(cmd, capture_output=True, timeout=timeout)
    except FileNotFoundError as exc:
        raise AdbError("adb not found in PATH") from exc
    except subprocess.TimeoutExpired as exc:
        raise AdbError("adb timed out: %s" % " ".join(cmd)) from exc


def list_remote(pkg, remote_dir, serial=None):
    shell = "run-as %s ls -1 %s" % (shlex.quote(pkg), shlex.quote(remote_dir))
    p = run_adb(["shell", shell], serial=serial)
    if p.returncode != 0:
        err = (p.stderr or p.stdout).decode("utf-8", "replace").strip()
        if "No such file" in err or "No such directory" in err:
            return []
        raise AdbError("cannot list %s: %s" % (remote_dir, err or "run-as failed"))
    names = []
    for line in p.stdout.decode("utf-8", "replace").splitlines():
        name = line.strip()
        if name and parse_log_name(name) is not None:
            names.append(name)
    return sort_oldest_first(names)


def pull_remote(pkg, remote_dir, name, serial=None):
    remote = "%s/%s" % (remote_dir.rstrip("/"), name)
    p = run_adb(["exec-out", "run-as", pkg, "cat", remote], serial=serial)
    if p.returncode != 0:
        err = p.stderr.decode("utf-8", "replace").strip()
        raise AdbError("cannot read %s: %s" % (remote, err or "run-as failed"))
    return p.stdout


def write_outputs(out_dir, files):
    """files: list of (name, bytes) already in oldest-first order."""
    os.makedirs(out_dir, exist_ok=True)
    raw_dir = os.path.join(out_dir, "raw")
    os.makedirs(raw_dir, exist_ok=True)
    for name, data in files:
        with open(os.path.join(raw_dir, name), "wb") as f:
            f.write(data)
    merged = merge_contents([data for _, data in files])
    merged_path = os.path.join(out_dir, "betterkb-perf-merged.log")
    with open(merged_path, "wb") as f:
        f.write(merged)
    manifest = {
        "created": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
        "files": [name for name, _ in files],
        "bytes": len(merged),
        "merged": "betterkb-perf-merged.log",
    }
    with open(os.path.join(out_dir, "manifest.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=2)
        f.write("\n")
    return merged_path, manifest


def self_test():
    names = [
        "betterkb-perf-2026-12-31.log",
        "betterkb-perf-2026-12-31.1.log",
        "betterkb-perf-2026-12-30.log",
        "betterkb-perf-2026-12-30.2.log",
        "other.log",
        "betterkb-perf-2026-12-31.0.log",
        "betterkb-perf-2026-12-31.bad.log",
    ]
    assert parse_log_name("betterkb-perf-2026-12-31.log") == ("2026-12-31", 0)
    assert parse_log_name("betterkb-perf-2026-12-31.2.log") == ("2026-12-31", 2)
    assert parse_log_name("other.log") is None
    assert parse_log_name("betterkb-perf-2026-12-31.0.log") is None
    ordered = sort_oldest_first(names)
    assert ordered == [
        "betterkb-perf-2026-12-30.2.log",
        "betterkb-perf-2026-12-30.log",
        "betterkb-perf-2026-12-31.1.log",
        "betterkb-perf-2026-12-31.log",
    ], ordered
    merged = merge_contents([b"a", b"b\n", b""])
    assert merged == b"a\nb\n", merged
    with tempfile.TemporaryDirectory(prefix="bkb-pull-") as tmp:
        path, manifest = write_outputs(tmp, [
            ("betterkb-perf-2026-12-30.log", b"old\n"),
            ("betterkb-perf-2026-12-31.log", b"new\n"),
        ])
        assert open(path, "rb").read() == b"old\nnew\n"
        assert os.path.isfile(os.path.join(tmp, "raw", "betterkb-perf-2026-12-30.log"))
        assert manifest["bytes"] == 8 and len(manifest["files"]) == 2
        assert os.path.isfile(os.path.join(tmp, "manifest.json"))
    print("self-test ok")
    return 0


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--serial", help="adb serial (defaults to the only device)")
    ap.add_argument("--package", default=PKG)
    ap.add_argument("--remote-dir", default=REMOTE_DIR)
    ap.add_argument("--out", default="betterkb-logs", help="local output directory")
    ap.add_argument("--self-test", action="store_true")
    args = ap.parse_args()
    if args.self_test:
        return self_test()
    try:
        names = list_remote(args.package, args.remote_dir, args.serial)
    except AdbError as exc:
        print("ERROR: %s" % exc, file=sys.stderr)
        return 1
    if not names:
        print("No on-device debug logs found in %s/%s (debug APK installed and used?)" %
              (args.package, args.remote_dir), file=sys.stderr)
        return 2
    files = []
    try:
        for name in names:
            files.append((name, pull_remote(args.package, args.remote_dir, name, args.serial)))
    except AdbError as exc:
        print("ERROR: %s" % exc, file=sys.stderr)
        return 1
    merged_path, manifest = write_outputs(args.out, files)
    print("pulled %d file(s), %d merged byte(s): %s" %
          (len(files), manifest["bytes"], merged_path))
    return 0


if __name__ == "__main__":
    sys.exit(main())
