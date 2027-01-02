#!/usr/bin/env python3
"""On-device end-to-end checks for the betterkb Android keyboard.

Runs against a connected adb device and exercises typing, autocorrect,
swipe typing, hold-left delete, candidate flicks, settings and perf logs.
The harness reads the keyboard main activity's EditText and the custom
KeyboardView bounds from `uiautomator dump`, then derives key coordinates
from the Blood RU layout (arrange_ru) so tests do not hardcode pixels.
"""

import argparse
import json
import os
import re
import shlex
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "ru.betterkb.mobile"
ACTIVITY = PKG + "/.DebugActivity"
SETTINGS = PKG + "/.SettingsActivity"
IME_COMPONENT = PKG + "/.BetterKbService"
PERF_TAG = "betterkb.perf"
PANEL_TAG = "betterkb.panel"

RU_ROWS = ["йцукенгшщзх", "фывапролджэ", "ячсмитьбю"]
HINT_PREFIXES = ("Попробуйте набрать", "Try typing")
SETTINGS_READY = ("Клавиатура готова", "Keyboard ready", "Поиск настроек",
                  "Search settings", "Как выглядит", "Theme")
SETTINGS_TITLES = (
    ("Как выглядит", "Theme"),
    ("Как печатает", "Typing"),
    ("Звук и вибрация", "Sound"),
    ("Язык и раскладка", "Language and layout"),
    ("Словарь", "Dictionary"),
    ("Жесты", "Gestures"),
    ("Быстрые действия", "Quick actions"),
    ("Помощь", "Help"),
    ("Справка", "Help"),
    ("О приложении", "About"),
    ("О приложении и лицензии", "About and licenses"),
)
MENU_LABELS = (
    ("Буфер обмена", "Clipboard"),
    ("Редактор", "Editor"),
    ("Лаунчер", "Launcher"),
    ("Темы", "Themes"),
    ("Настройки", "Settings"),
)
THEMES_LABELS = ("Темы", "Themes")
ROW_YS = [60.0, 180.0, 300.0]
LAYOUT_W = 1200.0
LAYOUT_H = 480.0
REFERENCE_W = 1000.0

_sdk = None


def adb(*args, serial=None, check=True, timeout=30):
    cmd = ["adb"]
    if serial:
        cmd += ["-s", serial]
    cmd += list(args)
    p = subprocess.run(cmd, capture_output=True, timeout=timeout)
    if check and p.returncode != 0:
        raise RuntimeError("adb failed: %s\n%s" % (" ".join(cmd), p.stderr.decode("utf-8", "replace")))
    return p


def shell(script, serial=None, check=True, timeout=60):
    return adb("shell", script, serial=serial, check=check, timeout=timeout)


def logcat_clear(serial=None):
    adb("logcat", "-c", serial=serial)


def perf_log(serial=None):
    p = adb("logcat", "-d", "-v", "brief", "-s", PERF_TAG + ":D", serial=serial, check=False)
    return p.stdout.decode("utf-8", "replace")


def panel_log(serial=None):
    p = adb("logcat", "-d", "-v", "brief", "-s", PANEL_TAG + ":I", serial=serial, check=False)
    return p.stdout.decode("utf-8", "replace")


def wait_panel_log(pattern, serial=None, timeout=3.0):
    deadline = time.time() + timeout
    log = ""
    while time.time() < deadline:
        log = panel_log(serial=serial)
        if re.search(pattern, log):
            return log
        time.sleep(0.15)
    return log


def quick_actions_order(serial=None):
    try:
        out = shell("run-as " + PKG + " cat shared_prefs/betterkb_ui.xml",
                    serial=serial, check=False).stdout.decode("utf-8", "replace")
        m = re.search(r'name="quick_actions">([^<]+)<', out)
        if m:
            ids = [part.strip() for part in m.group(1).split(",") if part.strip()]
            if ids:
                return ids
    except Exception:
        pass
    return ["clipboard", "editor", "launcher", "themes", "settings"]


def density(serial=None):
    out = shell("wm density", serial=serial).stdout.decode("utf-8", "replace")
    override = re.search(r"Override density:\s*(\d+)", out)
    if override:
        return int(override.group(1)) / 160.0
    phys = re.search(r"Physical density:\s*(\d+)", out)
    if phys:
        return int(phys.group(1)) / 160.0
    raise RuntimeError("cannot parse wm density:\n" + out)


SIZE_FACTORS = {
    "XXS": 0.529, "XS": 0.647, "S": 0.765, "M": 1.0,
    "M+": 1.118, "L": 1.235, "XL": 1.353, "XXL": 1.471,
}


def keyboard_size_factor(serial=None):
    try:
        out = shell("run-as " + PKG + " cat shared_prefs/betterkb_ui.xml",
                    serial=serial, check=False).stdout.decode("utf-8", "replace")
        m = re.search(r'name="keyboard_size">([^<]+)<', out)
        if m and m.group(1) in SIZE_FACTORS:
            return SIZE_FACTORS[m.group(1)]
    except Exception:
        pass
    return 1.0


def ui_dump(serial=None):
    shell("uiautomator dump /sdcard/betterkb_ui.xml >/dev/null", serial=serial)
    p = adb("exec-out", "cat", "/sdcard/betterkb_ui.xml", serial=serial)
    root = ET.fromstring(p.stdout)
    return root


def bounds(node):
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    if not m:
        raise RuntimeError("bad bounds: " + node.get("bounds", ""))
    return tuple(int(x) for x in m.groups())


def ui_state(serial=None):
    root = ui_dump(serial=serial)
    text = ""
    edit = None
    view = None
    best_area = 0
    for n in root.iter("node"):
        cls = n.get("class", "")
        if cls == "android.widget.EditText" and edit is None:
            edit = n
            t = n.get("text") or ""
            text = "" if t.startswith(HINT_PREFIXES) else t
        if (cls == "android.view.View" or cls.endswith("KeyboardView")) and not n.get("text"):
            b = bounds(n)
            area = (b[2] - b[0]) * (b[3] - b[1])
            if area > best_area:
                best_area = area
                view = b
    return text, view


def horizontal_scale(view_width, layout_width=LAYOUT_W):
    return view_width / layout_width


def vertical_scale(view_width, size_factor):
    return view_width / REFERENCE_W * size_factor


class Keyboard:
    def __init__(self, serial=None, view_bounds=None):
        self.serial = serial
        self.density = density(serial)
        self.strip = 30.0 * self.density
        self.size_factor = keyboard_size_factor(serial)
        self.keys = self._ru_keys()
        self.fixed_view = view_bounds
        self.view = None
        self.text = ""
        self.refresh_geometry()

    def _ru_keys(self):
        keys = {}
        for ri, row in enumerate(RU_ROWS):
            n = len(row)
            w = 1000.0 / n
            for i, ch in enumerate(row):
                x = w * (i + 0.5)
                width = w - 2.0
                if ri == 2:
                    x = 96.0 + (x / 1000.0) * 1008.0
                    width = (width / 1000.0) * 1008.0
                else:
                    x = x * LAYOUT_W / 1000.0
                    width = width * LAYOUT_W / 1000.0
                keys[ch] = (x, ROW_YS[ri], width, 112.0)
        # shift/delete sit at the ends of the third letter row
        keys["shift"] = (48.0, 300.0, 94.0, 112.0)
        keys["delete"] = (1152.0, 300.0, 94.0, 112.0)
        # bottom row: 123 , space . enter
        y = 420.0
        keys["123"] = (84.0, y, 166.0, 112.0)
        keys[","] = (234.0, y, 130.0, 112.0)
        keys["space"] = (600.0, y, 598.0, 112.0)
        keys["."] = (966.0, y, 130.0, 112.0)
        keys["enter"] = (1116.0, y, 166.0, 112.0)
        return keys

    def refresh_geometry(self):
        self.text, state_view = ui_state(self.serial)
        self.view = self.fixed_view if self.fixed_view is not None else state_view
        if self.view is None:
            raise RuntimeError("keyboard view not found in ui dump")
        self.process_geometry()

    def process_geometry(self):
        left, top, right, bottom = self.view
        self.left = left
        self.top = top
        self.width = right - left
        self.height = bottom - top
        self.scale_x = horizontal_scale(self.width, LAYOUT_W)
        # Row heights scale from the canonical 1000-unit width and the size
        # preset, independent of the layout's own coordinate width. On devices
        # with a navigation-bar inset the view height also includes bottomInset,
        # so deriving yScale from height stretches every key and breaks gestures.
        self.scale_y = vertical_scale(self.width, self.size_factor)
        # The candidate strip collapses to 0px when there are no candidates,
        # feedback or panel content; derive its current height from the view
        # instead of assuming the 30dp maximum so key coordinates stay exact
        # in both states (the keyboard view top moves as its height changes).
        key_area_h = (LAYOUT_H - 4.0) * self.scale_y
        self.strip = max(0.0, self.height - key_area_h)

    def try_refresh_geometry(self):
        try:
            self.refresh_geometry()
        except Exception:
            pass

    def xy(self, key):
        if key in self.keys:
            x, y, _, _ = self.keys[key]
        else:
            raise KeyError("unknown key " + key)
        # Keep taps away from display edges for gesture-heavy devices.
        px = self.left + x * self.scale_x
        py = self.top + self.strip + y * self.scale_y
        return int(round(px)), int(round(py))

    def tap(self, key):
        x, y = self.xy(key)
        shell("input tap %d %d" % (x, y), serial=self.serial)

    def type(self, text):
        lines = []
        for ch in text:
            if ch == " ":
                ch = "space"
            x, y = self.xy(ch)
            lines.append("input tap %d %d" % (x, y))
        if lines:
            shell("\n".join(lines), serial=self.serial)

    def swipe_points(self, keys, hold_seconds=0.0, step=40.0):
        points = []
        coords = []
        for k in keys:
            if isinstance(k, str):
                coords.append(self.xy(k))
            else:
                coords.append(k)
        for i in range(len(coords) - 1):
            x1, y1 = coords[i]
            x2, y2 = coords[i + 1]
            dist = ((x2 - x1) ** 2 + (y2 - y1) ** 2) ** 0.5
            n = max(2, int(dist / step) + 1)
            for s in range(n):
                t = s / float(n)
                points.append((int(round(x1 + (x2 - x1) * t)), int(round(y1 + (y2 - y1) * t))))
        points.append(coords[-1])
        lines = ["input motionevent DOWN %d %d" % points[0]]
        for x, y in points[1:]:
            lines.append("input motionevent MOVE %d %d" % (x, y))
        if hold_seconds > 0:
            lines.append("sleep %.2f" % hold_seconds)
        lines.append("input motionevent UP %d %d" % points[-1])
        shell("\n".join(lines), serial=self.serial, timeout=120)

    def swipe_raw(self, coords, hold_seconds=0.0, step=40.0):
        self.swipe_points([tuple(c) for c in coords], hold_seconds=hold_seconds, step=step)

    def clear_text(self):
        self.refresh_geometry()
        if not self.text:
            return
        n = len(self.text)
        x, y = self.xy("delete")
        # Hold backspace: the keyboard repeats deletion after 400ms every 45ms.
        hold_ms = min(15000, 700 + n * 55)
        shell("input swipe %d %d %d %d %d" % (x, y, x, y, hold_ms),
              serial=self.serial, timeout=40)
        time.sleep(0.3)
        self.refresh_geometry()
        # Fallback for residual characters or a device that did not repeat.
        guard = 0
        while self.text and guard < 4:
            guard += 1
            n = min(len(self.text) + 2, 40)
            lines = ["input tap %d %d" % (x, y) for _ in range(n)]
            shell("\n".join(lines), serial=self.serial, timeout=30)
            time.sleep(0.3)
            self.refresh_geometry()


class Results:
    def __init__(self):
        self.passed = 0
        self.failed = 0
        self.skipped = 0
        self.records = []

    def check(self, name, cond, detail=""):
        if cond:
            self.passed += 1
            self.records.append({"kind": "pass", "name": name, "detail": detail})
            print("PASS  " + name + (("  (" + detail + ")") if detail else ""))
        else:
            self.failed += 1
            self.records.append({"kind": "fail", "name": name, "detail": detail})
            print("FAIL  " + name + (("  (" + detail + ")") if detail else ""))

    def skip(self, name, detail):
        self.skipped += 1
        self.records.append({"kind": "skip", "name": name, "detail": detail})
        print("SKIP  " + name + "  (" + detail + ")")

    def info(self, name, detail):
        self.records.append({"kind": "info", "name": name, "detail": detail})
        print("INFO  " + name + ": " + detail)

    def write_artifacts(self, out_dir, serial=None):
        os.makedirs(out_dir, exist_ok=True)
        with open(os.path.join(out_dir, "results.json"), "w", encoding="utf-8") as f:
            json.dump({"passed": self.passed, "failed": self.failed, "skipped": self.skipped,
                       "records": self.records}, f, ensure_ascii=False, indent=2)
        with open(os.path.join(out_dir, "summary.md"), "w", encoding="utf-8") as f:
            f.write("# betterkb Android e2e\n\n%d passed, %d failed, %d skipped\n\n"
                    % (self.passed, self.failed, self.skipped))
            f.write("| result | check | detail |\n|---|---|---|\n")
            for r in self.records:
                f.write("| %s | %s | %s |\n" % (r["kind"], r["name"].replace("|", "\\|"), r["detail"].replace("|", "\\|").replace("\n", " ")))
        with open(os.path.join(out_dir, "logcat.txt"), "w", encoding="utf-8") as f:
            f.write(perf_log(serial=serial))
        try:
            p = adb("exec-out", "screencap", "-p", serial=serial, check=False)
            if p.stdout:
                with open(os.path.join(out_dir, "screenshot.png"), "wb") as f:
                    f.write(p.stdout)
        except Exception:
            pass


def wait_engine_ready(serial=None, timeout=12.0):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if "keyboard ready" in perf_log(serial=serial):
            return True
        time.sleep(0.15)
    return False


def focus_edit(serial=None):
    try:
        root = ui_dump(serial=serial)
        for n in root.iter("node"):
            if n.get("class") == "android.widget.EditText":
                l, t, r, b = bounds(n)
                shell("input tap %d %d" % ((l + r) // 2, (t + b) // 2), serial=serial)
                time.sleep(0.15)
                return True
    except Exception:
        pass
    return False


def normalize_component(component):
    component = component.strip()
    if "/" not in component:
        return component
    pkg, cls = component.split("/", 1)
    if cls.startswith("."):
        cls = pkg + cls
    return pkg + "/" + cls


def parse_ime_list(text):
    components = set()
    for line in text.splitlines():
        m = re.search(r"([A-Za-z0-9_]+(?:\.[A-Za-z0-9_]+)+/[A-Za-z0-9_.$]+)", line)
        if m:
            components.add(normalize_component(m.group(1)))
    return components


def ime_list_text(serial=None):
    p = shell("ime list -a -s", serial=serial, check=False)
    return p.stdout.decode("utf-8", "replace")


def parse_resolve_activity(text):
    matches = re.findall(r"([A-Za-z0-9_]+(?:\.[A-Za-z0-9_]+)+/[A-Za-z0-9_.$]+)", text)
    return normalize_component(matches[-1]) if matches else None


def ime_active_component(dumpsys):
    m = re.search(r"mCurMethodId=(\S+)", dumpsys)
    return normalize_component(m.group(1)) if m else None


def ime_shown_in_dumpsys(dumpsys, component):
    return (
        ime_active_component(dumpsys) == normalize_component(component)
        and bool(re.search(r"m(?:InputShown|IsInputViewShown|ShowRequested)=true", dumpsys))
    )


def parse_ime_window_bounds(dumpsys_window):
    lines = dumpsys_window.splitlines()
    for i, line in enumerate(lines):
        if "Window{" not in line or not (
            "BetterKbService" in line or "InputMethod}" in line
        ):
            continue
        block = lines[i:min(i + 80, len(lines))]
        if not any("package=" + PKG in row for row in block):
            continue
        for row in block:
            if not row.strip().startswith("Frames:"):
                continue
            m = re.search(
                r"frame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", row
            )
            if m:
                left, top, right, bottom = (int(v) for v in m.groups())
                if right > left and bottom > top:
                    return (left, top, right, bottom)
        for row in block:
            m = re.search(
                r"m(?:Frame|Bounds)=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", row
            )
            if not m:
                m = re.search(
                    r"mBounds=Rect\((-?\d+), (-?\d+) - (-?\d+), (-?\d+)\)", row
                )
            if m:
                left, top, right, bottom = (int(v) for v in m.groups())
                if right > left and bottom > top:
                    return (left, top, right, bottom)
    return None


def ime_dumpsys(serial=None):
    p = shell("dumpsys input_method", serial=serial, check=False, timeout=30)
    return p.stdout.decode("utf-8", "replace")


def wait_ime_shown(serial=None, timeout=8.0):
    deadline = time.time() + timeout
    dump = ""
    while time.time() < deadline:
        dump = ime_dumpsys(serial=serial)
        if ime_shown_in_dumpsys(dump, IME_COMPONENT):
            return True, dump
        time.sleep(0.25)
    return False, dump


def wait_for_edit(serial=None, timeout=6.0):
    deadline = time.time() + timeout
    while time.time() < deadline:
        try:
            root = ui_dump(serial=serial)
            for n in root.iter("node"):
                if n.get("class") == "android.widget.EditText":
                    return bounds(n)
        except Exception:
            pass
        time.sleep(0.25)
    return None


def ime_keyboard_bounds(serial=None):
    try:
        root = ui_dump(serial=serial)
        best = None
        best_area = 0
        for n in root.iter("node"):
            if n.get("class", "").endswith("KeyboardView"):
                b = bounds(n)
                area = (b[2] - b[0]) * (b[3] - b[1])
                if area > best_area:
                    best_area = area
                    best = b
        if best is not None:
            return best
    except Exception:
        pass
    p = shell("dumpsys window windows", serial=serial, check=False)
    return parse_ime_window_bounds(p.stdout.decode("utf-8", "replace"))


def restore_ime(serial, original_default, original_enabled):
    try:
        if original_enabled and original_enabled not in ("null", "0"):
            shell(
                "settings put secure enabled_input_methods " + shlex.quote(original_enabled),
                serial=serial,
                check=False,
            )
        if original_default and original_default not in ("null", "0"):
            shell("ime set " + shlex.quote(original_default), serial=serial, check=False)
        else:
            shell("ime reset", serial=serial, check=False)
    except Exception:
        pass


def launch_main(serial=None, clear_logs=True):
    shell("am force-stop " + PKG, serial=serial)
    if clear_logs:
        logcat_clear(serial=serial)
    p = shell("am start -W -n " + ACTIVITY, serial=serial, timeout=60)
    out = p.stdout.decode("utf-8", "replace")
    total = None
    m = re.search(r"TotalTime:\s*(\d+)", out)
    if m:
        total = int(m.group(1))
    return total


def restart_main(kb, serial):
    shell("am force-stop " + PKG, serial=serial)
    time.sleep(0.3)
    logcat_clear(serial=serial)
    shell("am start -W -n " + ACTIVITY + " >/dev/null", serial=serial, timeout=60)
    wait_engine_ready(serial=serial)
    time.sleep(0.8)
    for _ in range(4):
        if focus_edit(serial=serial):
            break
        time.sleep(0.4)
    time.sleep(0.5)
    kb.try_refresh_geometry()


def engine_toggle(serial, title, desired):
    """Toggle a SettingsActivity CheckBoxPreference through the real UI."""
    variants = (title,) if isinstance(title, str) else tuple(title)
    label = " / ".join(variants)
    shell("am start -n " + SETTINGS, serial=serial)
    deadline = time.time() + 8.0
    root = None
    while time.time() < deadline:
        root = ui_dump(serial=serial)
        texts = {n.get("text") or "" for n in root.iter("node")}
        if any(t in texts for t in SETTINGS_READY) or any(t in texts for t in variants):
            break
        time.sleep(0.25)
    node = None
    for attempt in range(16):
        root = ui_dump(serial=serial)
        for n in root.iter("node"):
            if (n.get("text") or "") in variants:
                node = n
                break
        if node is not None:
            break
        size = shell("wm size", serial=serial).stdout.decode("utf-8", "replace")
        m = re.search(r"(\d+)x(\d+)", size)
        sw, sh = (int(m.group(1)), int(m.group(2))) if m else (720, 1280)
        shell("input swipe %d %d %d %d 280" % (sw // 2, int(sh * 0.66), sw // 2, int(sh * 0.28)),
              serial=serial)
        time.sleep(0.35)
    if node is None:
        raise RuntimeError("setting not found in UI: " + label)
    left, top, right, bottom = bounds(node)
    row_y = (top + bottom) // 2
    checkbox = None
    best = 1e9
    for n in root.iter("node"):
        if n.get("class") == "android.widget.CheckBox":
            b = bounds(n)
            d = abs((b[1] + b[3]) // 2 - row_y)
            if d < best:
                best = d
                checkbox = n
    if checkbox is None or best > 120:
        raise RuntimeError("checkbox not found next to setting: " + label)
    was = checkbox.get("checked") == "true"
    if was != desired:
        shell("input tap %d %d" % ((left + right) // 2, row_y), serial=serial)
        time.sleep(0.45)
        root = ui_dump(serial=serial)
        now = None
        for n in root.iter("node"):
            if n.get("class") == "android.widget.CheckBox":
                b = bounds(n)
                if abs((b[1] + b[3]) // 2 - row_y) < 120:
                    now = n.get("checked") == "true"
        if now != desired:
            raise RuntimeError("toggle did not change: %s -> %s" % (label, now))
    return was


def parse_metrics(log):
    taps = re.findall(r"engine\.tap=(\S+) native=(\d+)ms act=(\d+)ms", log)
    cands = re.findall(r"candidates bg=(\d+)ms refresh=(\d+)ms(.*)", log)
    launch = re.search(r"EngineHolder open (\d+)ms", log)
    init = re.search(r"engine init native=(\d+)ms state=(\d+)ms refresh=(\d+)ms", log)
    return {
        "taps": [(w, int(n), int(a)) for w, n, a in taps],
        "cands": [(int(b), int(r), w.strip()) for b, r, w in cands],
        "launch_ms": int(launch.group(1)) if launch else None,
        "init": tuple(int(x) for x in init.groups()) if init else None,
    }


def scenario_start(kb, res, serial, metrics):
    text, view = ui_state(serial=serial)
    res.check("keyboard view visible", view is not None, str(view))
    res.check("engine loaded in background", "EngineHolder open" in perf_log(serial=serial),
              "engine open=%sms" % (parse_metrics(perf_log(serial=serial))["launch_ms"]))
    res.check("textarea starts empty", text == "", repr(text))
    kb.refresh_geometry()


def scenario_typing(kb, res, serial):
    kb.clear_text()
    kb.type("привет")
    time.sleep(0.5)
    text, _ = ui_state(serial=serial)
    res.check("tap typing 'привет'", text == "привет", repr(text))
    kb.refresh_geometry()

    log = perf_log(serial=serial)
    m = parse_metrics(log)
    res.check("deferred candidates logged", len(m["cands"]) > 0, str(m["cands"][-1] if m["cands"] else None))
    if m["taps"]:
        worst_native = max(n for _, n, _ in m["taps"])
        worst_act = max(a for _, _, a in m["taps"])
        res.info("tap latency", "worst native=%dms act=%dms over %d taps" % (worst_native, worst_act, len(m["taps"])))
        res.check("tap native path fast (<=5ms)", worst_native <= 5, "worst=%dms" % worst_native)
        res.check("tap UI path fast (<=30ms)", worst_act <= 30, "worst=%dms" % worst_act)
    if m["cands"]:
        bg = max(b for b, _, _ in m["cands"])
        rf = max(r for _, r, _ in m["cands"])
        res.info("candidate refresh", "worst bg=%dms refresh=%dms" % (bg, rf))
        res.check("candidate worker not blocking UI (<=120ms)", bg <= 120, "worst=%dms" % bg)

    kb.clear_text()
    kb.type("веером")
    time.sleep(0.4)
    kb.tap("space")
    time.sleep(0.5)
    text, _ = ui_state(serial=serial)
    res.check("autocorrect веером -> вечером", text.strip() == "вечером", repr(text))
    kb.refresh_geometry()

    # Candidate flick after a misspelling: wait for deferred candidates, then flick down.
    kb.clear_text()
    kb.type("веером")
    time.sleep(0.5)
    kb.tap("space")
    time.sleep(0.3)
    kb.clear_text()
    kb.type("прив")
    time.sleep(0.5)
    log = perf_log(serial=serial)
    cand_words = re.findall(r"candidates bg=\d+ms refresh=\d+ms[^[]*\[([^\]]*)\]", log)
    res.info("candidates after 'прив'", cand_words[-1] if cand_words else "(none)")
    res.check("deferred candidates populated", bool(cand_words and cand_words[-1].strip()), cand_words[-1] if cand_words else "")
    # Vertical flick somewhere on the keyboard cycles the current word.
    # 300ms models a human flick; it must still win over swipe-typing.
    x, y = kb.xy("п")
    shell("input swipe %d %d %d %d 300" % (x, y + 60, x, y + 170), serial=serial)
    time.sleep(0.4)
    text, _ = ui_state(serial=serial)
    log = perf_log(serial=serial)
    flick = re.findall(r"flick delta=(-?\d+) dur=(\d+) ok=(\S+)", log)
    res.check("vertical flick cycles candidate", bool(flick) and flick[-1][2] == "true", "%s text=%r" % (flick[-1] if flick else None, text))
    res.check("flick changed word", text != "прив", repr(text))
    kb.refresh_geometry()


def scenario_swipe(kb, res, serial):
    swipe_title = ("Свайп-набор слов", "Swipe typing")
    original = engine_toggle(serial, swipe_title, True)
    restart_main(kb, serial)
    try:
        for word in ("работа", "привет", "мама", "папа"):
            kb.clear_text()
            kb.swipe_points(list(word))
            time.sleep(0.7)
            text, _ = ui_state(serial=serial)
            got = text.strip().lower()
            res.check("swipe typing '%s'" % word, got == word, repr(text))
            log = perf_log(serial=serial)
            traces = re.findall(r"swipe trace=(\d+) dur=(\d+) done=(\S+) (\d+)ms", log)
            res.info("swipe log", str(traces[-1]) if traces else "(none)")
            kb.try_refresh_geometry()
    finally:
        if not original:
            engine_toggle(serial, swipe_title, False)
            restart_main(kb, serial)


def scenario_delete(kb, res, serial):
    kb.clear_text()
    kb.type("раз")
    kb.tap("space")
    kb.type("два")
    time.sleep(0.5)
    text, _ = ui_state(serial=serial)
    res.check("setup 'раз два'", text.strip() == "раз два", repr(text))
    kb.refresh_geometry()

    # Quick horizontal swipe left deletes one word in the engine.
    y = kb.xy("а")[1]
    x1 = kb.left + int(kb.width * 0.82)
    x2 = kb.left + int(kb.width * 0.45)
    shell("input swipe %d %d %d %d 80" % (x1, y, x2, y), serial=serial)
    time.sleep(0.5)
    text, _ = ui_state(serial=serial)
    res.check("swipe-left deletes a word", "два" not in text, repr(text))
    kb.refresh_geometry()

    # Hold at the left end repeats deletion until the field is empty.
    kb.swipe_raw([(x1, y), (x1 - 100, y), (x1 - 200, y), (x1 - 300, y), (x2, y)],
                 hold_seconds=0.75, step=60)
    time.sleep(0.5)
    text, _ = ui_state(serial=serial)
    res.check("hold swipe-left repeats deletion", text.strip() == "", repr(text))
    log = perf_log(serial=serial)
    deletes = re.findall(r"sideDelete ok=true", log)
    res.check("sideDelete executed repeatedly", len(deletes) >= 2, "count=%d" % len(deletes))
    kb.refresh_geometry()


def scenario_settings(kb, res, serial):
    shell("am start -n " + SETTINGS, serial=serial)
    size = shell("wm size", serial=serial).stdout.decode("utf-8", "replace")
    m = re.search(r"(\d+)x(\d+)", size)
    sw, sh = (int(m.group(1)), int(m.group(2))) if m else (720, 1280)
    all_texts = set()
    has_input = False
    # Wait for the async engine load to attach the Final settings screen.
    deadline = time.time() + 8.0
    while time.time() < deadline:
        root = ui_dump(serial=serial)
        texts = set()
        for n in root.iter("node"):
            t = n.get("text") or ""
            if t:
                all_texts.add(t)
                texts.add(t)
            if n.get("class") == "android.widget.EditText":
                has_input = True
        if any(t in texts for t in SETTINGS_READY):
            break
        time.sleep(0.25)
    for attempt in range(18):
        if all(any(v in all_texts for v in variants) for variants in SETTINGS_TITLES):
            break
        shell("input swipe %d %d %d %d 300" % (sw // 2, int(sh * 0.68), sw // 2, int(sh * 0.28)),
              serial=serial)
        time.sleep(0.35)
        root = ui_dump(serial=serial)
        for n in root.iter("node"):
            t = n.get("text") or ""
            if t:
                all_texts.add(t)
            if n.get("class") == "android.widget.EditText":
                has_input = True
    joined = "\n".join(sorted(all_texts))
    for variants in SETTINGS_TITLES:
        res.check("settings section '" + " / ".join(variants) + "'",
                  any(v in joined for v in variants))
    res.check("settings test input field present", has_input)
    # Close Settings and restore DebugActivity cleanly (Back can just dismiss a
    # soft keyboard or dialog on real devices and leave Settings in front).
    shell("am force-stop " + PKG, serial=serial)
    time.sleep(0.3)
    shell("am start -W -n " + ACTIVITY + " >/dev/null", serial=serial)
    time.sleep(1.6)
    focus_edit(serial=serial)
    time.sleep(0.5)
    try:
        kb.refresh_geometry()
    except Exception:
        focus_edit(serial=serial)
        time.sleep(0.5)
        kb.try_refresh_geometry()


def hold_panel_point(kb, key_name, idx, n):
    x0, y0, w, h = kb.keys[key_name]
    d = kb.density
    cx = x0 * kb.scale_x
    key_cy = y0 * kb.scale_y
    kh = h * kb.scale_y
    key_top = kb.strip + key_cy - kh / 2.0
    key_bottom = kb.strip + key_cy + kh / 2.0
    cols = min(4, n)
    rows = (n + cols - 1) // cols
    cell_w = 40.0 * d
    cell_h = 44.0 * d
    max_cell_h = (kb.height - 8.0 * d) / rows
    if max_cell_h > 24.0 * d and cell_h > max_cell_h:
        cell_h = max_cell_h
    max_cell_w = (kb.width - 8.0 * d) / cols
    if max_cell_w > 28.0 * d and cell_w > max_cell_w:
        cell_w = max_cell_w
    pop_w = cols * cell_w
    pop_h = rows * cell_h
    top = key_top - pop_h - 4.0 * d
    if top < 2.0 * d:
        top = key_bottom + 4.0 * d
    if top + pop_h > kb.height - 2.0 * d:
        top = max(2.0 * d, kb.height - pop_h - 2.0 * d)
    left = max(4.0 * d, min(kb.width - pop_w - 4.0 * d, cx - pop_w / 2.0))
    if left < 4.0 * d:
        left = 4.0 * d
    col = idx % cols
    row = idx // cols
    px = kb.left + left + (col + 0.5) * cell_w
    py = kb.top + top + (row + 0.5) * cell_h
    return int(round(px)), int(round(py))


def scenario_hold(kb, res, serial):
    kb.clear_text()
    x, y = kb.xy(".")
    tx, ty = hold_panel_point(kb, ".", 2, 13)
    shell("input motionevent DOWN %d %d\nsleep 0.5\ninput motionevent MOVE %d %d\n"
          "sleep 0.15\ninput motionevent UP %d %d" % (x, y, tx, ty, tx, ty), serial=serial)
    time.sleep(0.5)
    text, _ = ui_state(serial=serial)
    res.check("punctuation hold panel picks '?'", text.startswith("?"), repr(text))
    kb.refresh_geometry()


def quick_action_point(kb, target_id, serial):
    ids = quick_actions_order(serial=serial)
    if target_id not in ids:
        return None
    index = ids.index(target_id)
    d = kb.density
    margin = 6.0 * d
    gap = 4.0 * d
    item_h = 56.0 * d
    bottom = kb.top + kb.strip + (420.0 - 56.0) * kb.scale_y - 8.0 * d
    total = kb.width - margin * 2.0
    item_w = (total - gap * (len(ids) - 1)) / len(ids)
    left = kb.left + margin + index * (item_w + gap)
    return int(round(left + item_w / 2.0)), int(round(bottom - item_h / 2.0))


def picker_close_point(kb):
    d = kb.density
    right = kb.left + kb.width - 6.0 * d
    return int(round(right - 22.0 * d)), int(round(kb.top + kb.strip + 18.0 * d))


def picker_card_point(kb, index):
    d = kb.density
    margin = 6.0 * d
    gap = 4.0 * d
    list_top = kb.top + kb.strip + 4.0 * d + 28.0 * d + 4.0 * d
    card_w = (kb.width - margin * 2.0 - gap) / 2.0
    card_h = 54.0 * d
    row = index // 2
    col = index % 2
    left = kb.left + margin + col * (card_w + gap)
    return int(round(left + card_w / 2.0)), int(round(list_top + row * (card_h + gap) + card_h / 2.0))


def hold_slide(start, target, serial):
    shell("input motionevent DOWN %d %d\nsleep 0.65\n"
          "input motionevent MOVE %d %d\nsleep 0.12\n"
          "input motionevent UP %d %d"
          % (start[0], start[1], target[0], target[1], target[0], target[1]),
          serial=serial)
    time.sleep(0.8)


def scenario_actions(kb, res, serial):
    focus_edit(serial=serial)
    time.sleep(0.4)
    kb.refresh_geometry()
    root = ui_dump(serial=serial)
    texts = [n.get("text") or "" for n in root.iter("node")]
    summary_before = next((t for t in texts if " \u00b7 theme " in t), "")
    target = quick_action_point(kb, "themes", serial)
    if target is None:
        res.check("themes quick action available", False, "themes not in quick actions")
        return
    magic = kb.xy(",")
    logcat_clear(serial=serial)
    hold_slide(magic, target, serial)
    log_open = wait_panel_log(r"ev=panel\.change from=.*to=themes", serial=serial)
    log = wait_panel_log(r"ev=theme\.picker\.open", serial=serial)
    if "ev=panel.change from=" not in log and "ev=panel.change from=" in log_open:
        log = log + "\n" + log_open
    root2 = ui_dump(serial=serial)
    texts2 = [n.get("text") or "" for n in root2.iter("node")]
    joined2 = "\n".join(texts2)
    summary_after = next((t for t in texts2 if " \u00b7 theme " in t), "")
    res.check("themes quick action opens in-place picker",
              "ev=panel.change from=" in log and "to=themes" in log
              and "ev=theme.picker.open" in log,
              next((row.split(": ", 1)[-1] for row in log.splitlines()
                    if "ev=theme.picker.open" in row), "theme.picker.open missing"))
    res.check("themes quick action does not cycle or open Appearance",
              bool(summary_before) and bool(summary_after)
              and summary_before == summary_after
              and not any(v in joined2 for v in ("Настройка вида", "Customization")),
              summary_after or "state summary missing")

    close = picker_close_point(kb)
    shell("input tap %d %d" % close, serial=serial)
    log_close = wait_panel_log(r"ev=theme\.picker\.close", serial=serial)
    res.check("theme picker Close returns to letters",
              "ev=theme.picker.close" in log_close
              and "ev=panel.change from=themes to=letters" in log_close,
              next((row.split(": ", 1)[-1] for row in log_close.splitlines()
                    if "ev=theme.picker.close" in row), "theme.picker.close missing"))

    logcat_clear(serial=serial)
    hold_slide(magic, target, serial)
    wait_panel_log(r"ev=theme\.picker\.open", serial=serial)
    time.sleep(0.3)
    card = picker_card_point(kb, 0)
    shell("input tap %d %d" % card, serial=serial)
    wait_panel_log(r"ev=theme\.picker\.apply", serial=serial)
    log_apply = wait_panel_log(r"ev=panel\.change from=themes to=letters", serial=serial)
    res.check("theme picker card tap applies and closes to letters",
              "ev=theme.picker.apply" in log_apply and "result=applied" in log_apply
              and "ev=panel.change from=" in log_apply and "to=letters" in log_apply,
              next((row.split(": ", 1)[-1] for row in log_apply.splitlines()
                    if "ev=theme.picker.apply" in row), "theme.picker.apply missing"))
    kb.try_refresh_geometry()


def scenario_launcher(res, serial):
    p = shell(
        "cmd package resolve-activity --brief -a android.intent.action.MAIN "
        "-c android.intent.category.LAUNCHER " + PKG,
        serial=serial,
        check=False,
    )
    out = p.stdout.decode("utf-8", "replace").strip()
    component = parse_resolve_activity(out)
    expected = normalize_component(SETTINGS)
    res.check(
        "launcher resolves to .SettingsActivity",
        component == expected,
        component or (out.splitlines()[-1] if out else "no output"),
    )


def scenario_ime(res, serial):
    component = normalize_component(IME_COMPONENT)
    listed = parse_ime_list(ime_list_text(serial=serial))
    if component not in listed:
        res.skip(
            "IME service available",
            "%s not in `ime list -a -s` (device lacks third-party IME support or APK is not installed)"
            % IME_COMPONENT,
        )
        return False
    original_default = shell(
        "settings get secure default_input_method", serial=serial, check=False
    ).stdout.decode("utf-8", "replace").strip()
    original_enabled = shell(
        "settings get secure enabled_input_methods", serial=serial, check=False
    ).stdout.decode("utf-8", "replace").strip()
    try:
        p = shell("ime enable " + IME_COMPONENT, serial=serial, check=False)
        enabled = component in parse_ime_list(ime_list_text(serial=serial))
        detail = p.stdout.decode("utf-8", "replace").strip() or p.stderr.decode("utf-8", "replace").strip()
        res.check("ime enable BetterKbService", enabled, detail or "listed=%s" % enabled)
        if not enabled:
            res.skip("IME e2e", "could not enable %s; skipping keyboard IME checks" % IME_COMPONENT)
            return False

        p = shell("ime set " + IME_COMPONENT, serial=serial, check=False)
        current = shell(
            "settings get secure default_input_method", serial=serial, check=False
        ).stdout.decode("utf-8", "replace").strip()
        selected = normalize_component(current) == component
        detail = current or p.stderr.decode("utf-8", "replace").strip()
        res.check("ime set BetterKbService as default", selected, detail)
        if not selected:
            res.skip("IME e2e", "could not select %s; skipping keyboard IME checks" % IME_COMPONENT)
            return False

        logcat_clear(serial=serial)
        shell("am force-stop " + PKG, serial=serial, check=False)
        p = shell("am start -W -n " + SETTINGS, serial=serial, check=False, timeout=60)
        out = p.stdout.decode("utf-8", "replace").strip()
        res.check(
            "settings activity started",
            p.returncode == 0 and "Error" not in out,
            out.splitlines()[-1] if out else "rc=%d" % p.returncode,
        )

        edit_bounds = wait_for_edit(serial=serial)
        res.check("settings test input found", edit_bounds is not None, str(edit_bounds))
        if edit_bounds is None:
            return True
        left, top, right, bottom = edit_bounds
        shell(
            "input tap %d %d" % ((left + right) // 2, (top + bottom) // 2),
            serial=serial,
        )
        shown, dump = wait_ime_shown(serial=serial)
        res.check(
            "IME window shown by BetterKbService",
            shown,
            "mCurMethodId=%s" % (ime_active_component(dump) or "?"),
        )
        if not shown:
            return True

        view_bounds = ime_keyboard_bounds(serial=serial)
        res.check("IME keyboard geometry found", view_bounds is not None, str(view_bounds))
        if view_bounds is None:
            return True
        try:
            kb = Keyboard(serial=serial, view_bounds=view_bounds)
            res.check("IME keyboard geometry usable", True, str(view_bounds))
        except Exception as exc:
            res.check("IME keyboard geometry usable", False, str(exc))
            return True

        kb.type("привет")
        time.sleep(0.8)
        text, _ = ui_state(serial=serial)
        res.check(
            "IME commits typed text 'привет'",
            "привет" in text.strip().lower(),
            repr(text),
        )
        log = adb(
            "logcat", "-d", "-v", "brief", serial=serial, check=False
        ).stdout.decode("utf-8", "replace")
        crash = bool(re.search(r"FATAL EXCEPTION", log)) and bool(
            re.search(r"Process: %s(?:,|\s)" % re.escape(PKG), log)
        )
        res.check("no crash during IME typing", not crash, "FATAL EXCEPTION in logcat" if crash else "clean")
        pid = shell("pidof " + PKG, serial=serial, check=False).stdout.decode("utf-8", "replace").strip()
        res.check("app process alive after IME typing", bool(pid), "pid=%s" % pid)
        return True
    finally:
        restore_ime(serial, original_default, original_enabled)


def self_test():
    log = (
        "D/betterkb.perf: engine init native=1500ms state=1ms refresh=2ms\n"
        "D/betterkb.perf: EngineHolder open 1520ms\n"
        "D/betterkb.perf: engine.tap=а native=1ms act=4ms\n"
        "D/betterkb.perf: candidates bg=2ms refresh=1ms p=3 z=4 c=5 r=6 f=7 [привет,совет]\n"
    )
    m = parse_metrics(log)
    assert m["launch_ms"] == 1520, m
    assert m["init"] == (1500, 1, 2), m
    assert m["taps"] == [("а", 1, 4)], m
    assert m["cands"][0][0] == 2 and m["cands"][0][1] == 1, m
    keys = Keyboard._ru_keys(None)
    assert keys["п"][0] == 90.9090909090909 * 4.5 * 1.2 or abs(keys["п"][0] - 490.9090909) < 1e-4, keys["п"]
    assert keys["space"][0] == 600.0 and keys["."][0] == 966.0, keys["space"]
    assert keys["delete"][0] == 1152.0 and keys["shift"][0] == 48.0
    assert abs(horizontal_scale(1080.0, LAYOUT_W) - 0.9) < 1e-9
    assert abs(vertical_scale(1080.0, 1.0) - 1.08) < 1e-9
    assert abs(vertical_scale(1080.0, SIZE_FACTORS["XL"]) - 1.08 * 1.353) < 1e-9
    assert abs(vertical_scale(1080.0, 1.0) - horizontal_scale(1080.0, REFERENCE_W)) < 1e-9

    ime_components = parse_ime_list(
        "ru.betterkb.mobile/.BetterKbService\n"
        "com.example/.Ime\n"
        "ru.betterkb.mobile/ru.betterkb.mobile.OtherIme\n"
    )
    assert normalize_component(IME_COMPONENT) in ime_components
    assert normalize_component("ru.betterkb.mobile/ru.betterkb.mobile.BetterKbService") in ime_components
    assert "com.example/com.example.Ime" in ime_components
    resolved = "priority=0 preferredOrder=0 match=0x108000\nru.betterkb.mobile/.SettingsActivity\n"
    assert parse_resolve_activity(resolved) == "ru.betterkb.mobile/ru.betterkb.mobile.SettingsActivity"
    assert parse_resolve_activity("No activity found") is None
    shown_dump = "mCurMethodId=ru.betterkb.mobile/.BetterKbService\nmInputShown=true\n"
    assert ime_shown_in_dumpsys(shown_dump, IME_COMPONENT)
    assert not ime_shown_in_dumpsys(
        "mCurMethodId=com.android/.Latin\nmInputShown=true\n", IME_COMPONENT
    )
    assert not ime_shown_in_dumpsys(
        "mCurMethodId=ru.betterkb.mobile/.BetterKbService\nmInputShown=false\n", IME_COMPONENT
    )
    window_dump = (
        "Window{abc u0 ru.betterkb.mobile/ru.betterkb.mobile.BetterKbService}:\n"
        "  package=ru.betterkb.mobile\n"
        "  mFrame=[0,1620][1080,2400]\n"
    )
    assert parse_ime_window_bounds(window_dump) == (0, 1620, 1080, 2400)
    rect_dump = (
        "Window{x BetterKbService}:\n  package=ru.betterkb.mobile\n"
        "  mBounds=Rect(0, 1000 - 1080, 2400)\n"
    )
    assert parse_ime_window_bounds(rect_dump) == (0, 1000, 1080, 2400)
    assert parse_ime_window_bounds("Window{other}:\n mFrame=[0,0][10,10]\n") is None
    api35_dump = (
        "  Window #8 Window{4e7d73 u0 InputMethod}:\n"
        "    package=ru.betterkb.mobile appop=NONE\n"
        "    Frames: parent=[0,94][1080,2400] display=[0,94][1080,2400] "
        "frame=[0,1557][1080,2400] last=[0,1557][1080,2400]\n"
    )
    assert parse_ime_window_bounds(api35_dump) == (0, 1557, 1080, 2400)
    other_ime = api35_dump.replace("ru.betterkb.mobile", "com.example.ime")
    assert parse_ime_window_bounds(other_ime) is None
    skipped = Results()
    skipped.skip("ime", "unsupported")
    assert skipped.skipped == 1 and skipped.passed == 0 and skipped.failed == 0
    print("self-test ok")
    return 0


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--serial", default=os.environ.get("ANDROID_SERIAL"))
    ap.add_argument("--apk", help="APK to install before testing")
    ap.add_argument("--scenario", default="all",
                    choices=["all", "start", "type", "swipe", "delete", "settings",
                             "hold", "actions", "launcher", "ime"])
    ap.add_argument("--self-test", action="store_true", help="run offline self-tests and exit")
    ap.add_argument("--out", help="write summary.md, results.json, logcat.txt and screenshot.png here")
    args = ap.parse_args()
    if args.self_test:
        return self_test()
    serial = args.serial

    if args.apk:
        out = adb("install", "-r", args.apk, serial=serial, timeout=120)
        print(out.stdout.decode("utf-8", "replace").strip().splitlines()[-1])

    total = launch_main(serial=serial)
    ready = wait_engine_ready(serial=serial)
    time.sleep(0.6)
    res = Results()
    kb = Keyboard(serial=serial)
    res.info("launch", "am start -W TotalTime=%sms" % total)
    if not ready:
        print("FAIL  engine never reported ready")
        return 1
    focus_edit(serial=serial)

    log = perf_log(serial=serial)
    m = parse_metrics(log)
    if m["init"]:
        res.info("engine init", "native=%dms state=%dms refresh=%dms" % m["init"])
    res.info("cold open", "EngineHolder open=%sms" % m["launch_ms"])

    if args.scenario in ("all", "launcher"):
        scenario_launcher(res, serial)
    if args.scenario in ("all", "start"):
        scenario_start(kb, res, serial, m)
    if args.scenario in ("all", "type"):
        scenario_typing(kb, res, serial)
    if args.scenario in ("all", "swipe"):
        scenario_swipe(kb, res, serial)
    if args.scenario in ("all", "delete"):
        scenario_delete(kb, res, serial)
    if args.scenario in ("all", "settings"):
        scenario_settings(kb, res, serial)
    if args.scenario in ("all", "hold"):
        scenario_hold(kb, res, serial)
    if args.scenario in ("all", "actions"):
        scenario_actions(kb, res, serial)
    ime_ran = None
    if args.scenario in ("all", "ime"):
        ime_ran = scenario_ime(res, serial)

    print("\nRESULT %d passed, %d failed, %d skipped" % (res.passed, res.failed, res.skipped))
    if args.out:
        res.write_artifacts(args.out, serial=serial)
    if res.failed:
        return 1
    if args.scenario == "ime" and ime_ran is False:
        print("IME scenario skipped: device cannot enable a third-party IME; explicit --scenario ime is not a pass")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
