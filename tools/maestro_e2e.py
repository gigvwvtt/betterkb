#!/usr/bin/env python3
"""Back up betterkb state, run Maestro flows, restore state even on failure."""
import argparse, os, shlex, shutil, subprocess, sys, tempfile
from phone_e2e import (Adb, AdbError, FakeAdb, PKG, backup_files,
                       device_state, force_stop, restore_files)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
E2E_DIR = os.path.join(ROOT, "e2e", "maestro")
CONFIG = os.path.join(E2E_DIR, "config.yaml")
DEFAULT_BACKUP_DIR = "/home/nbook/Projects/tmp/maestro-backups"


def selected_targets(args):
    if not args.flow:
        return [E2E_DIR]
    paths = []
    for raw in args.flow:
        name = raw[:-5] if raw.endswith(".yaml") else raw
        path = os.path.join(E2E_DIR, name + ".yaml")
        if not os.path.isfile(path):
            raise ValueError("unknown flow: %s" % raw)
        paths.append(path)
    return paths


def build_maestro_command(args, output_dir):
    cmd = [args.maestro, "test", "--config", CONFIG,
           "--test-output-dir", output_dir, "--format", "JUNIT",
           "--output", os.path.join(output_dir, "report.xml")]
    if args.tag:
        cmd += ["--include-tags", args.tag]
    if args.serial:
        cmd += ["--udid", args.serial]
    return cmd + selected_targets(args)


def run_maestro(cmd, timeout, env):
    try:
        p = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout, env=env)
        return p.returncode, (p.stdout or "") + (p.stderr or ""), False
    except FileNotFoundError:
        return 127, "ERROR maestro CLI not found: %s\n" % cmd[0], False
    except subprocess.TimeoutExpired as exc:
        out = exc.stdout or ""
        if isinstance(out, bytes):
            out = out.decode("utf-8", "replace")
        return 124, out + "\nERROR maestro timed out after %ss\n" % timeout, True


def run_checks(args, adb, runner):
    rc, backup = 0, None
    try:
        if args.apk:
            print("Installing %s" % args.apk)
            text = adb.run(["install", "-r", args.apk], timeout=180).stdout.decode("utf-8", "replace").strip()
            if text:
                print(text.splitlines()[-1])
        backup, _ = backup_files(adb, PKG, args.backup_dir)
        force_stop(adb, PKG)
        out_dir = os.path.join(backup["dir"], "maestro")
        os.makedirs(out_dir, exist_ok=True)
        cmd = build_maestro_command(args, out_dir)
        env = os.environ.copy()
        env["MAESTRO_CLI_NO_ANALYTICS"] = "1"
        env["MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED"] = "true"
        if args.serial:
            env["ANDROID_SERIAL"] = args.serial
        print("Running: %s" % " ".join(shlex.quote(c) for c in cmd))
        rc, output, timed_out = runner(cmd, args.timeout, env)
        if output:
            sys.stdout.write(output if output.endswith("\n") else output + "\n")
        with open(os.path.join(backup["dir"], "maestro.log"), "w", encoding="utf-8") as f:
            f.write(output)
        if timed_out:
            print("ERROR maestro timed out after %ss" % args.timeout)
    except AdbError as exc:
        print("ERROR %s" % exc)
        rc = rc or 2
    except KeyboardInterrupt:
        print("Interrupted; restoring state before exit.")
        rc = rc or 130
    finally:
        if backup is not None:
            try:
                restored = restore_files(adb, PKG, backup)
            except Exception as exc:  # noqa: BLE001 - restore failures must surface
                print("ERROR restore crashed: %s" % exc)
                restored = False
            if not restored and rc == 0:
                rc = 1
        else:
            print("Restore skipped: backup did not run.")
    return rc


def resolve_maestro(explicit):
    candidate = explicit or os.environ.get("MAESTRO_BIN") or shutil.which("maestro")
    if not candidate:
        local = os.path.expanduser("~/.maestro/bin/maestro")
        candidate = local if os.path.isfile(local) else "maestro"
    return candidate


class Args:
    def __init__(self, **kw):
        defaults = dict(serial="fake-serial", apk=None, backup_dir="", timeout=5,
                        flow=["smoke"], tag=None, all=False, maestro="maestro")
        self.__dict__.update(defaults, **kw)


def self_test():
    assert device_state(FakeAdb()) == "device"
    with tempfile.TemporaryDirectory() as tmp:
        prefs = b"<?xml version=\"1.0\"?><map></map>\n"
        state = b"setting auto_correct=true\n"
        files = {"shared_prefs/betterkb_ui.xml": prefs, "files/engine-data/state.txt": state}
        adb, seen = FakeAdb(files), {}

        def failing_runner(cmd, timeout, env):
            seen["cmd"], seen["env"] = cmd, env
            adb.files["shared_prefs/betterkb_ui.xml"] = b"changed"
            return 7, "FAIL\n", False

        assert run_checks(Args(backup_dir=tmp), adb, failing_runner) == 7
        assert adb.files["shared_prefs/betterkb_ui.xml"] == prefs
        assert adb.files["files/engine-data/state.txt"] == state
        assert seen["cmd"][:2] == ["maestro", "test"] and "--config" in seen["cmd"]
        assert seen["cmd"][-1].endswith(os.path.join("e2e", "maestro", "smoke.yaml"))
        assert seen["env"]["ANDROID_SERIAL"] == "fake-serial"
        cmd = build_maestro_command(Args(flow=[], tag="smoke,pilot"), tmp)
        assert "--include-tags" in cmd and E2E_DIR in cmd
        try:
            selected_targets(Args(flow=["does_not_exist"]))
            raise AssertionError("missing flow accepted")
        except ValueError:
            pass
        timeout_adb = FakeAdb(files)
        assert run_checks(Args(backup_dir=tmp), timeout_adb,
                          lambda c, t, e: (timeout_adb.files.update(
                              {"files/engine-data/state.txt": b"mutated"}), (124, "partial\n", True))[1]) == 124
        assert timeout_adb.files["files/engine-data/state.txt"] == state
    print("maestro_e2e self-test ok")
    return 0


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--serial", default=os.environ.get("ANDROID_SERIAL"), help="adb serial (default: ANDROID_SERIAL)")
    ap.add_argument("--apk", help="optional debug APK to install before testing")
    ap.add_argument("--flow", action="append", help="flow name without .yaml (repeatable); default: all")
    ap.add_argument("--tag", help="Maestro include-tags filter (comma-separated)")
    ap.add_argument("--all", action="store_true", help="run the whole flow folder")
    ap.add_argument("--backup-dir", default=DEFAULT_BACKUP_DIR, help="root directory for timestamped state backups")
    ap.add_argument("--timeout", type=int, default=900, help="maestro timeout in seconds (default: 900)")
    ap.add_argument("--maestro", help="maestro CLI path (default: PATH or ~/.maestro/bin)")
    ap.add_argument("--self-test", action="store_true", help="offline self-test; no device")
    args = ap.parse_args()
    if args.self_test:
        return self_test()
    if args.all and (args.flow or args.tag):
        ap.error("--all cannot be combined with --flow or --tag")
    args.maestro = resolve_maestro(args.maestro)
    try:
        selected_targets(args)
    except ValueError as exc:
        print("ERROR %s" % exc)
        return 2
    adb = Adb(args.serial)
    try:
        device_state(adb)
    except AdbError as exc:
        print("ERROR %s" % exc)
        return 2
    return run_checks(args, adb, run_maestro)


if __name__ == "__main__":
    sys.exit(main())
