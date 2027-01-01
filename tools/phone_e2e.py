#!/usr/bin/env python3
"""Safe wrapper around tools/android_e2e.py for a real adb device.

Backs up the app's shared_prefs/betterkb_ui.xml and
files/engine-data/state.txt through `adb`/`run-as` into a timestamped
directory, runs the e2e harness, and restores the backed-up files in a
finally path even when the test fails or times out.

`--self-test` runs offline against a fake adb/filesystem and never touches a
device.
"""

import argparse
import hashlib
import json
import os
import re
import shlex
import subprocess
import sys
import tempfile
import time

PKG = "ru.betterkb.mobile"
DEFAULT_BACKUP_DIR = os.path.join(tempfile.gettempdir(), "betterkb-phone-backups")
STATE_FILES = (
    "shared_prefs/betterkb_ui.xml",
    "files/engine-data/state.txt",
)
REMOTE_TMP_PREFIX = "/data/local/tmp/betterkb-e2e-restore"


class AdbError(RuntimeError):
    pass


class Adb:
    def __init__(self, serial=None):
        self.serial = serial

    def base(self):
        cmd = ["adb"]
        if self.serial:
            cmd += ["-s", self.serial]
        return cmd

    def run(self, args, check=True, timeout=60):
        cmd = self.base() + list(args)
        try:
            p = subprocess.run(cmd, capture_output=True, timeout=timeout)
        except FileNotFoundError as exc:
            raise AdbError("adb not found in PATH") from exc
        except subprocess.TimeoutExpired as exc:
            raise AdbError("adb timed out: %s" % " ".join(cmd)) from exc
        if check and p.returncode != 0:
            err = p.stderr.decode("utf-8", "replace").strip()
            raise AdbError("adb failed (%d): %s: %s" % (p.returncode, " ".join(cmd), err))
        return p

    def shell(self, script, check=True, timeout=60):
        return self.run(["shell", script], check=check, timeout=timeout)

    def exec_out(self, args, check=True, timeout=60):
        return self.run(["exec-out"] + list(args), check=check, timeout=timeout)


def device_state(adb):
    p = adb.run(["get-state"], check=False, timeout=15)
    state = p.stdout.decode("utf-8", "replace").strip()
    if p.returncode != 0 or state != "device":
        raise AdbError("no usable adb device (state=%r, stderr=%r)" % (
            state, p.stderr.decode("utf-8", "replace").strip()))
    return state


def force_stop(adb, pkg=PKG):
    adb.shell("am force-stop %s" % shlex.quote(pkg), check=False, timeout=30)


def backup_files(adb, pkg, backup_dir, files=STATE_FILES, stamp=None):
    """Capture each existing private file. Returns (result, backup_path)."""
    stamp = stamp or time.strftime("%Y%m%d-%H%M%S")
    backup_dir = os.path.abspath(backup_dir)
    dest = os.path.join(backup_dir, stamp)
    suffix = 1
    while os.path.exists(dest):
        dest = os.path.join(backup_dir, "%s-%d" % (stamp, suffix))
        suffix += 1
    os.makedirs(dest, exist_ok=False)

    force_stop(adb, pkg)
    print("Backup directory: %s" % dest)

    captured = []
    missing = []
    failed = []
    for rel in files:
        local = os.path.join(dest, rel)
        os.makedirs(os.path.dirname(local), exist_ok=True)
        # Check existence first so a missing file is distinct from run-as denial.
        probe = adb.shell(
            "run-as %s sh -c %s" % (
                shlex.quote(pkg),
                shlex.quote('test -f %s && echo PRESENT || echo MISSING' % shlex.quote(rel)),
            ),
            check=False,
            timeout=30,
        )
        probe_text = probe.stdout.decode("utf-8", "replace").strip()
        if probe.returncode != 0 or "PRESENT" not in probe_text and "MISSING" not in probe_text:
            err = (probe.stderr or probe.stdout).decode("utf-8", "replace").strip()
            print("WARN cannot inspect %s via run-as: %s" % (rel, err or "no output"))
            failed.append(rel)
            continue
        if "MISSING" in probe_text:
            print("INFO %s does not exist on device; nothing to back up for it" % rel)
            missing.append(rel)
            continue
        # Use exec-out so the file is transferred byte-for-byte without shell newline edits.
        try:
            p = adb.exec_out(["run-as", pkg, "cat", rel], timeout=60)
        except AdbError as exc:
            print("WARN failed to capture %s: %s" % (rel, exc))
            failed.append(rel)
            continue
        data = p.stdout
        with open(local, "wb") as f:
            f.write(data)
        if not os.path.isfile(local):
            print("ERROR backup file was not written: %s" % local)
            failed.append(rel)
            continue
        digest = hashlib.sha256(data).hexdigest()[:12]
        print("OK backed up %s (%d bytes, sha256 %s)" % (rel, len(data), digest))
        captured.append(rel)

    for rel in missing:
        local = os.path.join(dest, rel)
        if os.path.exists(local):
            os.remove(local)

    manifest = {
        "package": pkg,
        "created": time.strftime("%Y-%m-%dT%H:%M:%S%z"),
        "captured": captured,
        "missing": missing,
        "failed": failed,
    }
    with open(os.path.join(dest, "manifest.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=2)
        f.write("\n")

    if captured:
        print("Backup captured %d file(s): %s" % (len(captured), ", ".join(captured)))
    else:
        print("WARN no state files captured (fresh install, missing app, or run-as denied)")
    if failed:
        print("WARN backup could not inspect/capture: %s" % ", ".join(failed))
    result = {"dir": dest, "captured": captured, "missing": missing, "failed": failed}
    return result, dest


def restore_files(adb, pkg, backup, remote_tmp=None):
    """Restore all captured files. Returns True when every copy succeeded."""
    captured = backup.get("captured") or []
    if not captured:
        print("Restore skipped: no backed-up files were captured.")
        return True
    dest = backup["dir"]
    remote_tmp = remote_tmp or "%s-%d" % (REMOTE_TMP_PREFIX, os.getpid())
    print("Restoring %d backed-up file(s) from %s" % (len(captured), dest))
    force_stop(adb, pkg)
    ok = True
    pushed = []
    try:
        adb.shell("mkdir -p %s" % shlex.quote(remote_tmp), timeout=30)
        for rel in captured:
            local = os.path.join(dest, rel)
            if not os.path.isfile(local):
                print("ERROR backup file missing on host: %s" % local)
                ok = False
                continue
            remote = "%s/%s" % (remote_tmp, os.path.basename(rel))
            try:
                adb.run(["push", local, remote], timeout=60)
                pushed.append((rel, remote))
            except AdbError as exc:
                print("ERROR push failed for %s: %s" % (rel, exc))
                ok = False
        for rel, remote in pushed:
            parent = os.path.dirname(rel) or "."
            script = "run-as %s sh -c %s" % (
                shlex.quote(pkg),
                shlex.quote(
                    "mkdir -p %s && cat %s > %s && chmod 600 %s" % (
                        shlex.quote(parent), shlex.quote(remote),
                        shlex.quote(rel), shlex.quote(rel),
                    )
                ),
            )
            try:
                adb.shell(script, timeout=30)
                print("OK restored %s" % rel)
            except AdbError as exc:
                print("ERROR restore failed for %s: %s" % (rel, exc))
                ok = False
    finally:
        adb.shell("rm -rf %s" % shlex.quote(remote_tmp), check=False, timeout=30)
        if ok:
            print("Restore complete; temporary device files removed.")
        else:
            print("WARN restore finished with errors; backup is kept at %s" % dest)
    return ok


def build_e2e_command(args):
    script = os.path.join(os.path.dirname(os.path.abspath(__file__)), "android_e2e.py")
    cmd = [sys.executable, "-u", script]
    if args.serial:
        cmd += ["--serial", args.serial]
    cmd += ["--scenario", args.scenario]
    if args.out:
        cmd += ["--out", args.out]
    return cmd


def run_e2e_subprocess(cmd, timeout=600):
    """Return (rc, output, timed_out)."""
    try:
        p = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)
        return p.returncode, (p.stdout or "") + (p.stderr or ""), False
    except subprocess.TimeoutExpired as exc:
        out = exc.stdout or ""
        if isinstance(out, bytes):
            out = out.decode("utf-8", "replace")
        err = exc.stderr or ""
        if isinstance(err, bytes):
            err = err.decode("utf-8", "replace")
        return 124, out + err + "\nERROR e2e timed out after %ss\n" % timeout, True


def run_checks(args, adb, runner, pkg=PKG):
    """Backup, install, run, restore. Returns process exit code."""
    rc = 0
    backup = {"dir": None, "captured": [], "missing": [], "failed": []}
    backed_up = False
    try:
        if args.apk:
            print("Installing %s" % args.apk)
            out = adb.run(["install", "-r", args.apk], timeout=120)
            text = out.stdout.decode("utf-8", "replace").strip()
            if text:
                print(text.splitlines()[-1])
        backup, _ = backup_files(adb, pkg, args.backup_dir)
        backed_up = True
        force_stop(adb, pkg)
        cmd = build_e2e_command(args)
        print("Running: %s" % " ".join(shlex.quote(c) for c in cmd))
        rc, output, timed_out = runner(cmd, args.timeout)
        sys.stdout.write(output)
        if not output.endswith("\n"):
            sys.stdout.write("\n")
        if backup["dir"]:
            log_path = os.path.join(backup["dir"], "e2e.log")
            try:
                with open(log_path, "w", encoding="utf-8") as f:
                    f.write(output)
                print("e2e output saved to %s" % log_path)
            except OSError as exc:
                print("WARN could not save e2e log: %s" % exc)
        if timed_out:
            print("ERROR android_e2e timed out after %ss" % args.timeout)
    except AdbError as exc:
        print("ERROR %s" % exc)
        rc = rc or 2
    except KeyboardInterrupt:
        print("Interrupted; restoring state before exit.")
        rc = rc or 130
    finally:
        if backed_up:
            try:
                restored = restore_files(adb, pkg, backup)
            except Exception as exc:  # noqa: BLE001 - must surface restore failure
                print("ERROR restore crashed: %s" % exc)
                restored = False
            if not restored and rc == 0:
                rc = 1
        else:
            print("Restore skipped: backup did not run.")
    return rc


class FakeAdb:
    """In-memory adb double for --self-test."""

    def __init__(self, files=None, allow_run_as=True):
        self.files = dict(files or {})
        self.allow_run_as = allow_run_as
        self.calls = []

    def run(self, args, check=True, timeout=60):
        self.calls.append(["adb"] + list(args))
        args = list(args)
        if args[0] == "get-state":
            return FakeResult(0, b"device\n", b"")
        if args[0] == "install":
            return FakeResult(0, b"Success\n", b"")
        if args[0] == "push" and len(args) >= 3:
            self._pushed = getattr(self, "_pushed", {})
            self._pushed[args[2]] = open(args[1], "rb").read()
            return FakeResult(0, b"", b"")
        if args[0] == "exec-out" and len(args) >= 5 and args[1] == "run-as" and args[3] == "cat":
            if not self.allow_run_as:
                return FakeResult(1, b"", b"run-as: package not debuggable\n") if not check else self._fail()
            rel = args[4]
            if rel not in self.files:
                return FakeResult(1, b"", b"No such file\n") if not check else self._fail()
            return FakeResult(0, self.files[rel], b"")
        if args[0] == "shell":
            script = args[1]
            if not self.allow_run_as and "run-as" in script:
                return FakeResult(1, b"", b"run-as: package not debuggable\n") if not check else self._fail()
            if "test -f" in script and "PRESENT" in script:
                # Extract relative path between escaped quotes.
                for rel in STATE_FILES:
                    if rel in script:
                        if rel in self.files:
                            return FakeResult(0, b"PRESENT\n", b"")
                        return FakeResult(0, b"MISSING\n", b"")
                return FakeResult(0, b"MISSING\n", b"")
            if script.startswith("rm -rf") or script.startswith("mkdir -p") or script.startswith("am force-stop"):
                return FakeResult(0, b"", b"")
            if "cat " in script and ">" in script:
                m = re.search(r"cat\s+(\S+)\s+>\s+(\S+)", script)
                if m and m.group(1) in getattr(self, "_pushed", {}):
                    self.files[m.group(2)] = self._pushed[m.group(1)]
                    return FakeResult(0, b"", b"")
                return FakeResult(1, b"", b"restore parse failed\n") if not check else self._fail()
            return FakeResult(0, b"", b"")
        if args[0] in ("cat",):
            return FakeResult(1, b"", b"unsupported\n")
        return FakeResult(0, b"", b"")

    def _fail(self):
        raise AdbError("fake adb failure")

    def shell(self, script, check=True, timeout=60):
        return self.run(["shell", script], check=check, timeout=timeout)

    def exec_out(self, args, check=True, timeout=60):
        return self.run(["exec-out"] + list(args), check=check, timeout=timeout)


class FakeResult:
    def __init__(self, returncode, stdout, stderr):
        self.returncode = returncode
        self.stdout = stdout
        self.stderr = stderr


def self_test():
    assert device_state(FakeAdb()) == "device"

    with tempfile.TemporaryDirectory() as tmp:
        prefs = b'<?xml version="1.0" encoding="utf-8"?><map><string name="theme">fresh</string></map>\n'
        state = b"setting auto_correct=true\n"
        adb = FakeAdb({
            "shared_prefs/betterkb_ui.xml": prefs,
            "files/engine-data/state.txt": state,
        })
        backup, dest = backup_files(adb, PKG, tmp, stamp="20260101-000000")
        assert backup["captured"] == list(STATE_FILES), backup
        assert not backup["missing"] and not backup["failed"]
        with open(os.path.join(dest, STATE_FILES[0]), "rb") as f:
            assert f.read() == prefs
        with open(os.path.join(dest, STATE_FILES[1]), "rb") as f:
            assert f.read() == state
        # Simulate a test mutating private files, then restore.
        adb.files["shared_prefs/betterkb_ui.xml"] = b"changed"
        adb.files["files/engine-data/state.txt"] = b"changed"
        assert restore_files(adb, PKG, backup, remote_tmp="/data/local/tmp/bkb-test")
        assert adb.files["shared_prefs/betterkb_ui.xml"] == prefs, adb.files
        assert adb.files["files/engine-data/state.txt"] == state, adb.files

        # Fresh install: no files to capture, restore is a graceful no-op.
        empty = FakeAdb({}, allow_run_as=False)
        backup_empty, _ = backup_files(empty, PKG, tmp, stamp="fresh")
        assert backup_empty["captured"] == [] and backup_empty["failed"] == list(STATE_FILES)
        assert restore_files(empty, PKG, backup_empty)

        adb_missing = FakeAdb({"shared_prefs/betterkb_ui.xml": prefs})
        backup_missing, _ = backup_files(adb_missing, PKG, tmp, stamp="partial")
        assert backup_missing["captured"] == ["shared_prefs/betterkb_ui.xml"], backup_missing
        assert backup_missing["missing"] == ["files/engine-data/state.txt"], backup_missing
        assert restore_files(adb_missing, PKG, backup_missing, remote_tmp="/data/local/tmp/bkb-test2")
        assert adb_missing.files["shared_prefs/betterkb_ui.xml"] == prefs

        # Failure path still restores and preserves the child exit code.
        run_adb = FakeAdb({
            "shared_prefs/betterkb_ui.xml": prefs,
            "files/engine-data/state.txt": state,
        })

        def failing_runner(cmd, timeout):
            run_adb.files["shared_prefs/betterkb_ui.xml"] = b"mutated-by-test"
            return 7, "FAIL simulated\n", False

        class Argv:
            apk = None
            backup_dir = tmp
            serial = "fake-serial"
            scenario = "all"
            out = None
            timeout = 5

        rc = run_checks(Argv(), run_adb, failing_runner)
        assert rc == 7, rc
        assert run_adb.files["shared_prefs/betterkb_ui.xml"] == prefs
        assert run_adb.files["files/engine-data/state.txt"] == state

        # Timeout path restores and returns 124.
        timeout_adb = FakeAdb({
            "shared_prefs/betterkb_ui.xml": prefs,
            "files/engine-data/state.txt": state,
        })

        def timeout_runner(cmd, timeout):
            timeout_adb.files["files/engine-data/state.txt"] = b"mutated-by-timeout"
            return 124, "partial\n", True

        rc = run_checks(Argv(), timeout_adb, timeout_runner)
        assert rc == 124, rc
        assert timeout_adb.files["files/engine-data/state.txt"] == state

        # Passing tests still fail if restore cannot complete.
        restore_fail_adb = FakeAdb({
            "shared_prefs/betterkb_ui.xml": prefs,
        })

        def deny_push(argsv, check=True, timeout=60):
            if argsv and argsv[0] == "push":
                raise AdbError("simulated push failure")
            return FakeAdb.run(restore_fail_adb, argsv, check=check, timeout=timeout)

        restore_fail_adb.run = deny_push

        class OkArgv(Argv):
            backup_dir = tmp

        rc = run_checks(OkArgv(), restore_fail_adb, lambda cmd, timeout: (0, "PASS\n", False))
        assert rc == 1, rc
        assert restore_fail_adb.files["shared_prefs/betterkb_ui.xml"] == prefs

    print("phone_e2e self-test ok")
    return 0


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--serial", default=os.environ.get("ANDROID_SERIAL"),
                    help="adb device serial (default: ANDROID_SERIAL)")
    ap.add_argument("--apk", help="optional APK to install before testing")
    ap.add_argument("--scenario", default="all",
                    help="scenario passed to tools/android_e2e.py (default: all)")
    ap.add_argument("--out", help="artifact directory passed to tools/android_e2e.py")
    ap.add_argument("--backup-dir", default=DEFAULT_BACKUP_DIR,
                    help="root directory for timestamped backups")
    ap.add_argument("--timeout", type=int, default=600,
                    help="android_e2e timeout in seconds (default: 600)")
    ap.add_argument("--self-test", action="store_true",
                    help="run offline self-tests and exit")
    args = ap.parse_args()
    if args.self_test:
        return self_test()
    adb = Adb(args.serial)
    try:
        device_state(adb)
    except AdbError as exc:
        print("ERROR %s" % exc)
        return 2
    return run_checks(args, adb, run_e2e_subprocess)


if __name__ == "__main__":
    sys.exit(main())
