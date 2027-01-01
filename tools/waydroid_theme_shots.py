#!/usr/bin/env python3
"""Capture theme, font, icon and keyboard-size screenshots from a Waydroid device.

The script drives the debug APK over adb and writes:
  <out>/themes/<key>.png + <key>_keyboard.png
  <out>/fonts/<font>.png + <font>_keyboard.png
  <out>/icons/<style>.png + <style>_keyboard.png
  <out>/sizes/<key>.png + <key>_keyboard.png
  <out>/manifest.json
  <out>/gallery.html

It uses the existing DebugActivity controls (theme cycle, sample text) and the
native SettingsActivity Appearance screen (font chips, icon style, size slider). No build or
unit-test commands are run; pass --apk to install a CI-built debug APK first.

Usage:
  python3 tools/waydroid_theme_shots.py --serial 192.168.240.112:5555 \
      --apk build/betterkb-mobile-debug.apk --out build/theme-shots --clear-data
"""
from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
REPO_ROOT = TOOLS_DIR.parent
sys.path.insert(0, str(TOOLS_DIR))
import android_e2e as e2e  # noqa: E402

PKG = "ru.betterkb.mobile"
DEBUG_ACTIVITY = PKG + "/.DebugActivity"
SIZE_KEYS = ["XXS", "XS", "S", "M", "M+", "L", "XL", "XXL"]
SAMPLE_RU = "привет"
THEME_LABEL_RE = re.compile(r"^(?:Theme|Тема):\s*(.+)$")
STATE_THEME_RE = re.compile(r"theme\s+(\S+)")


def adb(serial: str | None, *args: str, check: bool = True, timeout: int = 60) -> subprocess.CompletedProcess:
    cmd = ["adb"]
    if serial:
        cmd += ["-s", serial]
    cmd += list(args)
    p = subprocess.run(cmd, capture_output=True, timeout=timeout)
    if check and p.returncode != 0:
        raise RuntimeError("adb failed: %s\n%s" % (
            " ".join(cmd), p.stderr.decode("utf-8", "replace")))
    return p


def shell(serial: str | None, script: str, check: bool = True, timeout: int = 60) -> subprocess.CompletedProcess:
    return adb(serial, "shell", script, check=check, timeout=timeout)


def online_serials() -> list[str]:
    out = adb(None, "devices", check=False).stdout.decode("utf-8", "replace")
    serials = []
    for line in out.splitlines()[1:]:
        parts = line.split()
        if len(parts) >= 2 and parts[1] == "device":
            serials.append(parts[0])
    return serials


def resolve_serial(explicit: str | None) -> str:
    if explicit:
        return explicit
    env = os.environ.get("ANDROID_SERIAL")
    if env:
        return env
    serials = online_serials()
    if not serials:
        raise SystemExit("no adb device found; pass --serial or set ANDROID_SERIAL")
    for s in serials:
        model = shell(s, "getprop ro.product.model", check=False).stdout.decode("utf-8", "replace").strip()
        if "waydroid" in model.lower():
            return s
    return serials[0]


def ui_dump(serial: str) -> ET.Element:
    shell(serial, "uiautomator dump /sdcard/betterkb_theme_ui.xml >/dev/null", check=False)
    p = adb(serial, "exec-out", "cat", "/sdcard/betterkb_theme_ui.xml", check=False)
    data = p.stdout
    start = data.find(b"<?xml")
    if start < 0:
        start = data.find(b"<hierarchy")
    if start > 0:
        data = data[start:]
    return ET.fromstring(data)


def bounds(node: ET.Element) -> tuple[int, int, int, int]:
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    if not m:
        raise RuntimeError("bad bounds: " + node.get("bounds", ""))
    return tuple(int(x) for x in m.groups())


def center(node: ET.Element) -> tuple[int, int]:
    l, t, r, b = bounds(node)
    return (l + r) // 2, (t + b) // 2


def all_nodes(root: ET.Element):
    return list(root.iter("node"))


def find_node(root: ET.Element, *, rid: str | None = None, text: str | None = None,
              text_contains: str | None = None, desc: str | None = None):
    for n in all_nodes(root):
        if rid is not None and n.get("resource-id") != rid:
            continue
        if text is not None and (n.get("text") or "") != text:
            continue
        if text_contains is not None and text_contains not in (n.get("text") or ""):
            continue
        if desc is not None and (n.get("content-desc") or "") != desc:
            continue
        return n
    return None


def find_text_regex(root: ET.Element, pattern: re.Pattern):
    for n in all_nodes(root):
        t = n.get("text") or ""
        m = pattern.match(t)
        if m:
            return n, m.group(1).strip()
    return None, None


def tap_node(serial: str, node: ET.Element) -> None:
    x, y = center(node)
    shell(serial, "input tap %d %d" % (x, y))


def wait_for(serial: str, predicate, timeout: float = 12.0, interval: float = 0.35):
    deadline = time.time() + timeout
    last = None
    while time.time() < deadline:
        last = ui_dump(serial)
        if predicate(last):
            return last
        time.sleep(interval)
    return last


def screencap(serial: str, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    shell(serial, "screencap -p /sdcard/betterkb_theme_shot.png")
    adb(serial, "pull", "/sdcard/betterkb_theme_shot.png", str(path), timeout=60)
    shell(serial, "rm -f /sdcard/betterkb_theme_shot.png", check=False)
    if not path.exists() or path.stat().st_size == 0:
        raise RuntimeError("empty screenshot: %s" % path)


def crop_image(src: Path, dst: Path, box: tuple[int, int, int, int]) -> bool:
    tool = shutil.which("magick") or shutil.which("convert")
    if not tool:
        return False
    l, t, r, b = box
    w, h = r - l, b - t
    if w <= 0 or h <= 0:
        return False
    cmd = [tool, str(src), "-crop", "%dx%d+%d+%d" % (w, h, l, t), "+repage", str(dst)]
    p = subprocess.run(cmd, capture_output=True)
    return p.returncode == 0 and dst.exists() and dst.stat().st_size > 0


def magick_tool() -> str | None:
    return shutil.which("magick") or shutil.which("convert")


def rgb6(value: str) -> str:
    v = (value or "").strip().lower().lstrip("#")
    if len(v) == 8:
        v = v[2:]
    if len(v) != 6:
        return "#" + v
    return "#" + v


def pixel_hex(path: Path, x: int, y: int) -> str:
    tool = magick_tool()
    if not tool:
        return ""
    p = subprocess.run([tool, str(path), "-format", "%%[hex:p{%d,%d}]" % (x, y), "info:"],
                       capture_output=True, timeout=60)
    out = p.stdout.decode("utf-8", "replace").strip().lower().lstrip("#")
    if len(out) >= 6:
        return "#" + out[:6]
    return ""


def color_counts(path: Path, crop: tuple[int, int, int, int] | None = None) -> dict[str, int]:
    tool = magick_tool()
    if not tool:
        return {}
    cmd = [tool, str(path)]
    if crop is not None:
        l, t, r, b = crop
        w, h = max(0, r - l), max(0, b - t)
        if w <= 0 or h <= 0:
            return {}
        cmd += ["-crop", "%dx%d+%d+%d" % (w, h, l, t), "+repage"]
    cmd += ["-format", "%c", "histogram:info:-"]
    p = subprocess.run(cmd, capture_output=True, timeout=90)
    counts: dict[str, int] = {}
    for line in p.stdout.decode("utf-8", "replace").splitlines():
        m = re.match(r"\s*(\d+):\s*\([^)]*\)\s*#([0-9A-Fa-f]{6})", line)
        if not m:
            continue
        color = "#" + m.group(2).lower()
        counts[color] = counts.get(color, 0) + int(m.group(1))
    return counts


def image_diff_pixels(a: Path, b: Path, crop: tuple[int, int, int, int] | None = None) -> int:
    tool = magick_tool()
    if not tool:
        return -1
    if crop is None:
        p = subprocess.run(
            [tool, str(a), str(b), "-compose", "difference", "-composite",
             "-threshold", "0", "-format", "%[fx:round(mean*w*h)]", "info:"],
            capture_output=True, timeout=90)
        text = p.stdout.decode("utf-8", "replace").strip()
        try:
            return int(float(text))
        except ValueError:
            return -1
    with tempfile.TemporaryDirectory(prefix="bkb-shot-diff-") as tmp:
        ca = Path(tmp) / "a.png"
        cb = Path(tmp) / "b.png"
        if not crop_image(a, ca, crop) or not crop_image(b, cb, crop):
            return -1
        return image_diff_pixels(ca, cb, None)


def device_night_mode(serial: str) -> bool:
    p = shell(serial, "cmd uimode night", check=False)
    out = (p.stdout.decode("utf-8", "replace") + p.stderr.decode("utf-8", "replace")).lower()
    if "night mode: yes" in out or out.strip().endswith("yes"):
        return True
    if "night mode: no" in out or out.strip().endswith("no"):
        return False
    p = shell(serial, "settings get secure ui_night_mode", check=False)
    value = p.stdout.decode("utf-8", "replace").strip()
    return value == "2"


def screen_size(serial: str) -> tuple[int, int]:
    out = shell(serial, "wm size", check=False).stdout.decode("utf-8", "replace")
    m = re.search(r"(\d+)x(\d+)", out)
    return (int(m.group(1)), int(m.group(2))) if m else (540, 960)


def scroll_controls_to_top(serial: str) -> None:
    root = ui_dump(serial)
    node = find_node(root, rid=PKG + ":id/customization_scroll")
    if node is None:
        return
    l, t, r, b = bounds(node)
    x = (l + r) // 2
    for _ in range(3):
        shell(serial, "input swipe %d %d %d %d 180" % (x, t + (b - t) // 4,
                                                      x, t + (b - t) * 3 // 4), check=False)
        time.sleep(0.2)
    time.sleep(0.2)


def scroll_node_into_view(serial: str, root: ET.Element, rid: str) -> ET.Element:
    sw, sh = screen_size(serial)
    for _ in range(4):
        node = find_node(root, rid=rid)
        if node is None:
            time.sleep(0.2)
            root = ui_dump(serial)
            continue
        l, t, r, b = bounds(node)
        cy = (t + b) // 2
        if 0 < cy < sh - 10:
            return root
        scroll = find_node(root, rid=PKG + ":id/customization_scroll")
        if scroll is None:
            return root
        sl, st, sr, sb = bounds(scroll)
        x = (sl + sr) // 2
        if cy >= sh - 10:
            shell(serial, "input swipe %d %d %d %d 220" % (x, st + (sb - st) * 3 // 4,
                                                          x, st + (sb - st) // 4), check=False)
        else:
            shell(serial, "input swipe %d %d %d %d 220" % (x, st + (sb - st) // 4,
                                                          x, st + (sb - st) * 3 // 4), check=False)
        time.sleep(0.25)
        root = ui_dump(serial)
    return root


def canonical_theme_name(name: str | None) -> str:
    if not name:
        return ""
    if name.strip().lower() in ("системная", "system"):
        return "System"
    return name.strip()


def parse_themes(root: Path) -> list[dict]:
    themes = []
    path = root / "data" / "themes.tsv"
    for line in path.read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        cols = line.split("\t")
        if len(cols) < 20:
            continue

        def col(i: int) -> str:
            return cols[i] if i < len(cols) else ""

        key = col(29) or col(0)
        themes.append({
            "key": key,
            "name": col(1),
            "dark": col(2) == "1",
            "bg1": col(4), "bg2": col(5), "bg3": col(6),
            "key_bg": col(7), "key_fg": col(8),
            "button_bg": col(9), "button_fg": col(10),
            "action_bg": col(11), "action_fg": col(12),
            "space_bg": col(13), "space_fg": col(14),
            "suggestion_fg": col(15), "selected_fg": col(16),
            "swipe": col(17), "hover_bg": col(18), "hover_fg": col(19),
            "style": col(20),
            "prefers_no_space_shape": col(25) == "1",
            "source": col(28),
        })
    return themes


def parse_fonts(root: Path) -> list[dict]:
    java = (root / "mobile/android/app/src/main/java/ru/betterkb/mobile/ui/KeyboardFonts.java").read_text(encoding="utf-8")
    out = []
    pattern = r'new Entry\("([^"]+)",\s*"([^"]+)",\s*"([^"]+)",\s*(?:"([^"]+)"|null),\s*(true|false)\)'
    for m in re.finditer(pattern, java):
        out.append({"key": m.group(1), "name": m.group(2), "file": m.group(3),
                    "bold_file": m.group(4), "selectable": m.group(5) == "true"})
    return out


def slug(text: str) -> str:
    return re.sub(r"[^a-z0-9]+", "_", text.lower()).strip("_")


def get_theme_name(serial: str, root: ET.Element) -> str | None:
    _, name = find_text_regex(root, THEME_LABEL_RE)
    if name:
        return name
    n = find_node(root, rid=PKG + ":id/debug_state_summary")
    if n is not None:
        m = STATE_THEME_RE.search(n.get("text") or "")
        if m:
            return m.group(1)
    return None


def capture_pair(serial: str, root: ET.Element, out_dir: Path, stem: str,
                 rid: str) -> dict:
    full = out_dir / (stem + ".png")
    crop = out_dir / (stem + "_keyboard.png")
    screencap(serial, full)
    node = find_node(root, rid=PKG + ":id/" + rid)
    box = None
    cropped = False
    if node is not None:
        box = bounds(node)
        cropped = crop_image(full, crop, box)
    return {
        "full": str(full),
        "keyboard": str(crop) if cropped else None,
        "keyboard_bounds": list(box) if box else None,
    }


def launch_debug(serial: str, clear_data: bool) -> ET.Element:
    if clear_data:
        shell(serial, "pm clear " + PKG, check=False)
    shell(serial, "am force-stop " + PKG, check=False)
    shell(serial, "am start -W -n " + DEBUG_ACTIVITY, timeout=60)
    root = wait_for(serial, lambda r: (
        find_node(r, rid=PKG + ":id/debug_keyboard_view") is not None
        and find_node(r, rid=PKG + ":id/debug_state_summary") is not None
        and "Loading" not in (find_node(r, rid=PKG + ":id/debug_state_summary").get("text") or "")
    ), timeout=20)
    if find_node(root, rid=PKG + ":id/debug_keyboard_view") is None:
        raise RuntimeError("DebugActivity keyboard view not found; is the debug APK installed?")
    # Collapse the debug control panel so screenshots show the real keyboard.
    scroll = find_node(root, rid=PKG + ":id/debug_controls_scroll")
    if scroll is not None:
        l, t, r, b = bounds(scroll)
        if b - t > 10:
            toggle = find_node(root, rid=PKG + ":id/debug_controls_toggle")
            if toggle is not None:
                tap_node(serial, toggle)
                time.sleep(0.4)
                root = ui_dump(serial)
    time.sleep(0.5)
    return root


def type_debug_sample(serial: str) -> ET.Element:
    root = ui_dump(serial)
    node = find_node(root, rid=PKG + ":id/debug_keyboard_view")
    if node is None:
        raise RuntimeError("debug keyboard view missing")
    kb = e2e.Keyboard(serial=serial, view_bounds=bounds(node))
    kb.type(SAMPLE_RU)
    time.sleep(0.9)
    return ui_dump(serial)


def cycle_theme(serial: str, root: ET.Element) -> ET.Element:
    old = get_theme_name(serial, root)
    node, _ = find_text_regex(root, THEME_LABEL_RE)
    if node is None:
        # The toolbar button starts as "Themes"/"Темы" before the first theme update.
        node = find_node(root, text="Themes") or find_node(root, text="Темы")
    if node is None:
        raise RuntimeError("theme cycle button not found in DebugActivity")
    x, y = center(node)
    shell(serial, "input swipe %d %d %d %d 700" % (x, y, x, y))
    deadline = time.time() + 3.0
    new_root = ui_dump(serial)
    while time.time() < deadline:
        time.sleep(0.25)
        new_root = ui_dump(serial)
        new = get_theme_name(serial, new_root)
        if new and new != old:
            return new_root
    return new_root


def capture_themes(serial: str, out_dir: Path, themes: list[dict]) -> tuple[list[dict], list[str]]:
    by_name = {canonical_theme_name(t["name"]): t for t in themes}
    by_name["System"] = by_name.get("System") or next(
        (t for t in themes if t["key"] == "system"), None)
    by_key = {t["key"]: t for t in themes}
    captured: dict[str, dict] = {}
    missing: list[str] = []
    out_dir.mkdir(parents=True, exist_ok=True)
    root = ui_dump(serial)
    max_cycles = len(themes) * 2 + 8
    for _ in range(max_cycles):
        name = canonical_theme_name(get_theme_name(serial, root))
        if name and name in by_name and by_name[name] is not None and name not in captured:
            meta = dict(by_name[name])
            stem = slug(meta["key"])
            paths = capture_pair(serial, root, out_dir, stem, "debug_keyboard_view")
            meta.update(paths)
            meta["slug"] = stem
            captured[name] = meta
        if len(captured) == len(themes):
            break
        old = name
        root = cycle_theme(serial, root)
        new = canonical_theme_name(get_theme_name(serial, root))
        if new == old:
            # Try once more; if still stuck, stop and report missing names.
            root = cycle_theme(serial, root)
            if canonical_theme_name(get_theme_name(serial, root)) == old:
                break
    for t in themes:
        if canonical_theme_name(t["name"]) not in captured:
            missing.append(t["name"])
    # Return the current theme to Fresh for later captures when possible.
    for _ in range(len(themes) + 2):
        current = canonical_theme_name(get_theme_name(serial, ui_dump(serial)))
        if current == "Fresh":
            break
        root = cycle_theme(serial, ui_dump(serial))
    return [captured[canonical_theme_name(t["name"])] for t in themes
            if canonical_theme_name(t["name"]) in captured], missing


def open_customization(serial: str) -> ET.Element:
    root = ui_dump(serial)
    node, _ = find_text_regex(root, THEME_LABEL_RE)
    if node is None:
        node = find_node(root, text="Themes") or find_node(root, text="Темы")
    if node is None:
        raise RuntimeError("cannot open SettingsActivity Appearance: theme button not found")
    tap_node(serial, node)
    root = wait_for(serial, lambda r: find_node(r, rid=PKG + ":id/customization_keyboard") is not None,
                    timeout=12)
    if find_node(root, rid=PKG + ":id/customization_keyboard") is None:
        raise RuntimeError("SettingsActivity Appearance did not open")
    time.sleep(0.8)
    return ui_dump(serial)


def type_preview_sample(serial: str) -> ET.Element:
    root = ui_dump(serial)
    node = find_node(root, rid=PKG + ":id/customization_keyboard")
    if node is None:
        raise RuntimeError("customization keyboard view missing")
    kb = e2e.Keyboard(serial=serial, view_bounds=bounds(node))
    kb.type(SAMPLE_RU)
    time.sleep(0.8)
    return ui_dump(serial)


def customization_group_box(root: ET.Element) -> tuple[int, int, int, int]:
    node = find_node(root, rid=PKG + ":id/customization_font_group")
    if node is None:
        raise RuntimeError("font chip group not found")
    return bounds(node)


def find_chip(root: ET.Element, name: str):
    for n in all_nodes(root):
        if (n.get("text") or "") == name or (n.get("content-desc") or "") == name:
            cls = n.get("class") or ""
            if cls.endswith("RadioButton") or cls.endswith("Button") or n.get("clickable") == "true":
                return n
    return None


def swipe_group(serial: str, root: ET.Element, direction: str, distance: int = 280) -> None:
    l, t, r, b = customization_group_box(root)
    y = (t + b) // 2
    if direction == "left":
        x1, x2 = r - 18, max(l + 18, r - 18 - distance)
    else:
        x1, x2 = l + 18, min(r - 18, l + 18 + distance)
    shell(serial, "input swipe %d %d %d %d 260" % (x1, y, x2, y))
    time.sleep(0.35)


def select_font(serial: str, name: str, root: ET.Element) -> ET.Element:
    for direction in ("left", "left", "left"):
        chip = find_chip(root, name)
        if chip is not None:
            tap_node(serial, chip)
            time.sleep(0.55)
            return ui_dump(serial)
        swipe_group(serial, root, direction)
        root = ui_dump(serial)
    # Final search after the last swipe.
    chip = find_chip(root, name)
    if chip is not None:
        tap_node(serial, chip)
        time.sleep(0.55)
        return ui_dump(serial)
    raise RuntimeError("font chip not found: " + name)


def reset_font_scroll(serial: str, root: ET.Element, name: str) -> ET.Element:
    for _ in range(12):
        chip = find_chip(root, name)
        if chip is not None:
            tap_node(serial, chip)
            time.sleep(0.55)
            return ui_dump(serial)
        swipe_group(serial, root, "right")
        root = ui_dump(serial)
    raise RuntimeError("could not scroll back to font chip: " + name)


def find_toggle(root: ET.Element, labels: tuple[str, ...]):
    for label in labels:
        node = find_node(root, text=label)
        if node is not None:
            return node
    return None


def capture_customization(serial: str, out_dir: Path, fonts: list[dict],
                          only: set[str]) -> dict:
    result = {"fonts": [], "icons": [], "sizes": [], "missing": []}
    root = open_customization(serial)
    preview_node = find_node(root, rid=PKG + ":id/customization_preview_text")
    preview_text = (preview_node.get("text") or "") if preview_node is not None else ""
    if not preview_text or "Tap" in preview_text or "Нажмите" in preview_text:
        root = type_preview_sample(serial)

    if "icons" in only:
        icon_dir = out_dir / "icons"
        icon_dir.mkdir(parents=True, exist_ok=True)
        for style, label, labels in (
            ("outline", "Outline", ("Outline", "Контурные")),
            ("filled", "Filled", ("Filled", "Залитые")),
        ):
            if style == "outline":
                node = find_toggle(root, labels)
                if node is not None:
                    tap_node(serial, node)
                    time.sleep(0.45)
                    root = ui_dump(serial)
            else:
                node = find_toggle(root, labels)
                if node is not None:
                    tap_node(serial, node)
                    time.sleep(0.45)
                    root = ui_dump(serial)
            paths = capture_pair(serial, root, icon_dir, style, "customization_keyboard")
            result["icons"].append({"style": style, "label": label, **paths})
        # Restore outline.
        node = find_toggle(root, ("Outline", "Контурные"))
        if node is not None:
            tap_node(serial, node)
            time.sleep(0.45)
            root = ui_dump(serial)

    if "fonts" in only:
        font_dir = out_dir / "fonts"
        font_dir.mkdir(parents=True, exist_ok=True)
        for font in fonts:
            if not font["selectable"]:
                continue
            try:
                root = select_font(serial, font["name"], root)
            except RuntimeError:
                result["missing"].append(font["name"])
                continue
            path = font["file"]
            stem = re.sub(r"\.(ttf|otf)$", "", path)
            paths = capture_pair(serial, root, font_dir, stem, "customization_keyboard")
            result["fonts"].append({**font, **paths, "stem": stem})
        # Return to the safe default chip.
        try:
            root = reset_font_scroll(serial, root, "Manrope Medium")
        except RuntimeError:
            pass

    if "sizes" in only:
        size_dir = out_dir / "sizes"
        size_dir.mkdir(parents=True, exist_ok=True)
        slider = find_node(root, rid=PKG + ":id/customization_size_slider")
        if slider is None:
            result["missing"].append("size slider")
        else:
            denom = max(1, len(SIZE_KEYS) - 1)
            for idx, key in enumerate(SIZE_KEYS):
                # The keyboard height changes with size, which moves the
                # controls below it; re-read the slider bounds every step.
                scroll_controls_to_top(serial)
                root = ui_dump(serial)
                root = scroll_node_into_view(serial, root,
                                             PKG + ":id/customization_size_slider")
                slider = find_node(root, rid=PKG + ":id/customization_size_slider")
                if slider is None:
                    result["missing"].append("size slider for " + key)
                    continue
                l, t, r, b = bounds(slider)
                y = (t + b) // 2
                pad = round((r - l) * 0.09)
                x = l + pad + round((r - l - 2 * pad) * idx / denom)
                shell(serial, "input tap %d %d" % (x, y))
                time.sleep(0.45)
                root = ui_dump(serial)
                shown = find_node(root, rid=PKG + ":id/customization_size_value")
                shown_text = shown.get("text") if shown is not None else ""
                if shown_text != key:
                    # Try small offsets around the predicted tick.
                    for delta in (-8, 8, -16, 16, -24, 24):
                        slider = find_node(root, rid=PKG + ":id/customization_size_slider")
                        if slider is None:
                            break
                        l, t, r, b = bounds(slider)
                        y = (t + b) // 2
                        shell(serial, "input tap %d %d" % (max(l, min(r, x + delta)), y))
                        time.sleep(0.35)
                        root = ui_dump(serial)
                        shown = find_node(root, rid=PKG + ":id/customization_size_value")
                        if shown is not None and (shown.get("text") or "") == key:
                            break
                stem = key.lower().replace("+", "_plus")
                scroll_controls_to_top(serial)
                root = ui_dump(serial)
                paths = capture_pair(serial, root, size_dir, stem, "customization_keyboard")
                shown_node = find_node(root, rid=PKG + ":id/customization_size_value")
                shown_text = (shown_node.get("text") or "") if shown_node is not None else ""
                result["sizes"].append({"key": key, "shown": shown_text, **paths})
    return result


def image_dimensions(path: Path) -> tuple[int, int]:
    tool = magick_tool()
    if not tool:
        return (0, 0)
    p = subprocess.run([tool, "identify", "-format", "%w %h", str(path)],
                       capture_output=True, timeout=60)
    parts = p.stdout.decode("utf-8", "replace").strip().split()
    if len(parts) >= 2:
        try:
            return int(parts[0]), int(parts[1])
        except ValueError:
            pass
    return (0, 0)


def verify_themes(out_dir: Path, captured: list[dict], all_themes: list[dict],
                  night_mode: bool, startup_theme: str, clear_data: bool) -> list[dict]:
    checks: list[dict] = []
    by_key = {t["key"]: t for t in all_themes}

    def check(name: str, ok: bool, detail: str) -> None:
        checks.append({"name": name, "ok": bool(ok), "detail": detail})

    canonical_startup = canonical_theme_name(startup_theme)
    if clear_data:
        check("cold_start_theme", canonical_startup == "Fresh",
              "startup theme after clear-data: %r" % startup_theme)
    if not magick_tool():
        check("magick_available", False, "ImageMagick magick/convert not found")
        return checks
    for meta in captured:
        key = meta["key"]
        expected = meta
        resolved = key
        if key == "system":
            resolved = "graphite" if night_mode else "fresh"
            expected = by_key.get(resolved, meta)
        kb = meta.get("keyboard")
        if not kb or not Path(kb).exists():
            check("theme:%s:keyboard_crop" % key, False, "missing keyboard crop")
            continue
        kb_path = Path(kb)
        bounds = meta.get("keyboard_bounds") or [0, 0, 504, 274]
        l, t, r, b = bounds
        w, h = r - l, b - t
        if w <= 0 or h <= 0:
            w, h = image_dimensions(kb_path)
        bg1 = rgb6(expected["bg1"])
        key_bg = rgb6(expected["key_bg"])
        key_fg = rgb6(expected["key_fg"])
        button_bg = rgb6(expected["button_bg"])
        action_bg = rgb6(expected["action_bg"])
        action_fg = rgb6(expected["action_fg"])
        space_bg = rgb6(expected["space_bg"])
        suggestion_fg = rgb6(expected["suggestion_fg"])
        selected_fg = rgb6(expected["selected_fg"])
        counts = color_counts(kb_path)
        prefix = "theme:%s:" % key
        check(prefix + "flat_bg_top", pixel_hex(kb_path, 2, 2) == bg1,
              "top-left=%s expected %s" % (pixel_hex(kb_path, 2, 2), bg1))
        bottom_y = max(0, h - 4)
        check(prefix + "flat_bg_bottom", pixel_hex(kb_path, 2, bottom_y) == bg1,
              "bottom-left=%s expected %s" % (pixel_hex(kb_path, 2, bottom_y), bg1))
        check(prefix + "flat_bg_edge", pixel_hex(kb_path, 2, h // 2) == bg1,
              "mid-left=%s expected %s" % (pixel_hex(kb_path, 2, h // 2), bg1))
        kx = max(0, min(w - 1, int(round(w * 27.0 / 504.0))))
        ky = max(0, min(h - 1, int(round(h * 52.0 / 274.0))))
        check(prefix + "letter_keycap", pixel_hex(kb_path, kx, ky) == key_bg,
              "(%d,%d)=%s expected %s" % (kx, ky, pixel_hex(kb_path, kx, ky), key_bg))
        sx = max(0, min(w - 1, int(round(w * 235.0 / 504.0))))
        sy = max(0, min(h - 1, int(round(h * 242.0 / 274.0))))
        check(prefix + "space_cap", pixel_hex(kb_path, sx, sy) == space_bg,
              "(%d,%d)=%s expected %s" % (sx, sy, pixel_hex(kb_path, sx, sy), space_bg))
        ex = max(0, min(w - 1, int(round(w * 468.0 / 504.0))))
        check(prefix + "enter_key", pixel_hex(kb_path, ex, sy) == action_bg,
              "(%d,%d)=%s expected %s" % (ex, sy, pixel_hex(kb_path, ex, sy), action_bg))
        check(prefix + "key_bg_pixels", counts.get(key_bg, 0) >= 1000,
              "key_bg %s count=%d" % (key_bg, counts.get(key_bg, 0)))
        check(prefix + "button_bg_pixels", counts.get(button_bg, 0) >= 500,
              "button_bg %s count=%d" % (button_bg, counts.get(button_bg, 0)))
        check(prefix + "space_bg_pixels", counts.get(space_bg, 0) >= 200,
              "space_bg %s count=%d" % (space_bg, counts.get(space_bg, 0)))
        check(prefix + "action_bg_pixels", counts.get(action_bg, 0) >= 200,
              "action_bg %s count=%d" % (action_bg, counts.get(action_bg, 0)))
        enter_region = (int(w * 0.78), int(h * 0.72), w, h)
        enter_counts = color_counts(kb_path, enter_region)
        check(prefix + "enter_action_fill", enter_counts.get(action_bg, 0) >= 100,
              "enter action fill count=%d" % enter_counts.get(action_bg, 0))
        check(prefix + "enter_action_fg", enter_counts.get(action_fg, 0) > 0,
              "enter action_fg %s count=%d" % (action_fg, enter_counts.get(action_fg, 0)))
        top_region = (0, 0, w, max(20, int(h * 0.14)))
        top_counts = color_counts(kb_path, top_region)
        check(prefix + "selected_candidate", top_counts.get(selected_fg, 0) > 0,
              "selected_fg %s count=%d" % (selected_fg, top_counts.get(selected_fg, 0)))
        check(prefix + "suggestion_candidate", top_counts.get(suggestion_fg, 0) > 0,
              "suggestion_fg %s count=%d" % (suggestion_fg, top_counts.get(suggestion_fg, 0)))
        check(prefix + "key_fg_pixels", counts.get(key_fg, 0) > 0,
              "key_fg %s count=%d" % (key_fg, counts.get(key_fg, 0)))
        for forbidden in ("#e6dfcb", "#0b3f4c", "#bdc3d6"):
            check(prefix + "no_forbidden_" + forbidden[1:], counts.get(forbidden, 0) == 0,
                  "%s count=%d" % (forbidden, counts.get(forbidden, 0)))
        if resolved != "graphite":
            check(prefix + "no_neutral_111827", counts.get("#111827", 0) == 0,
                  "#111827 count=%d" % counts.get("#111827", 0))
        check(prefix + "key_vs_bg", key_bg != bg1, "key_bg=%s bg1=%s" % (key_bg, bg1))
    return checks


def verify_customization(out_dir: Path, manifest: dict) -> list[dict]:
    checks: list[dict] = []

    def check(name: str, ok: bool, detail: str) -> None:
        checks.append({"name": name, "ok": bool(ok), "detail": detail})

    if not magick_tool():
        check("magick_available", False, "ImageMagick magick/convert not found")
        return checks
    forbidden = ("#30d158", "#4a4458", "#e8def8")

    full_images: list[Path] = []
    for section in ("icons", "fonts", "sizes"):
        for item in manifest.get(section, []):
            if item.get("full") and Path(item["full"]).exists():
                full_images.append(Path(item["full"]))
    if not full_images:
        return checks
    for image in full_images:
        counts = color_counts(image)
        for color in forbidden:
            check("customization:%s:no_%s" % (image.name, color[1:]),
                  counts.get(color, 0) == 0, "%s count=%d" % (color, counts.get(color, 0)))
        w, h = image_dimensions(image)
        check("customization:%s:light_chrome" % image.name,
              pixel_hex(image, 4, max(4, min(h - 4, 10))) == "#f8fafc",
              "chrome pixel=%s expected #f8fafc" % pixel_hex(image, 4, max(4, min(h - 4, 10))))
        check("customization:%s:fresh_accent" % image.name,
              counts.get("#0f766e", 0) >= 100,
              "#0f766e count=%d" % counts.get("#0f766e", 0))
        check("customization:%s:surface_pixels" % image.name,
              counts.get("#f8fafc", 0) >= 5000,
              "#f8fafc count=%d" % counts.get("#f8fafc", 0))

    icons = {it.get("style"): it for it in manifest.get("icons", [])}
    outline = icons.get("outline")
    filled = icons.get("filled")
    if outline and filled and outline.get("full") and filled.get("full"):
        a, b = Path(outline["full"]), Path(filled["full"])
        if a.exists() and b.exists():
            full_diff = image_diff_pixels(a, b)
            w, h = image_dimensions(a)
            kb_bottom = (outline.get("keyboard_bounds") or [0, 0, w, int(h * 0.6)])[3]
            crop = (0, max(0, min(h - 1, kb_bottom + 4)), w, h)
            control_diff = image_diff_pixels(a, b, crop)
            check("customization:icon_toggle_controls_differ", control_diff >= 200,
                  "control-region diff pixels=%d" % control_diff)
            check("customization:icon_toggle_icon_differs",
                  full_diff > control_diff, "full diff=%d control diff=%d" % (
                      full_diff, control_diff))
    return checks


def write_gallery(out_dir: Path, manifest: dict, themes: list[dict]) -> None:
    def img_card(title: str, meta: str, full: str, keyboard: str | None) -> str:
        rel_full = os.path.relpath(full, str(out_dir))
        thumb = os.path.relpath(keyboard, str(out_dir)) if keyboard else rel_full
        return (
            '<div class="card"><div class="name">%s</div><div class="meta">%s</div>'
            '<a href="%s"><img loading="lazy" src="%s" alt="%s"></a></div>'
            % (title, meta, rel_full, thumb, title)
        )

    parts = [
        "<!doctype html><html lang='en'><meta charset='utf-8'>",
        "<title>betterkb theme screenshots</title>",
        "<style>body{margin:0;background:#0b1020;color:#e8eefc;font:14px/1.5 system-ui,sans-serif}"
        "header{padding:24px 28px;border-bottom:1px solid #29375c}"
        "h1{margin:0 0 4px;font-size:24px}h2{margin:30px 28px 12px;font-size:18px}"
        ".grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(230px,1fr));gap:14px;padding:0 28px}"
        ".card{background:#162039;border:1px solid #29375c;border-radius:12px;padding:10px}"
        ".name{font-weight:700}.meta{color:#9fb0d0;font-size:12px;margin-bottom:8px}"
        "img{width:100%;border-radius:8px;display:block;background:#000}</style>",
        "<header><h1>betterkb theme screenshots</h1><div>%s · device %s</div></header>"
        % (manifest.get("generated_at", ""), manifest.get("serial", "")),
    ]
    sections = [
        ("Themes", themes),
        ("Fonts", manifest.get("fonts", [])),
        ("Icons", manifest.get("icons", [])),
        ("Sizes", manifest.get("sizes", [])),
    ]
    for title, items in sections:
        if not items:
            continue
        parts.append("<h2>%s (%d)</h2><div class='grid'>" % (title, len(items)))
        for it in items:
            if "name" in it:
                name = it["name"]
                meta = "theme · %s · %s · bg %s / %s / %s" % (
                    it.get("source", ""), it.get("style", ""),
                    it.get("bg1", ""), it.get("bg2", ""), it.get("bg3", ""))
            elif "file" in it:
                name = it["name"]
                meta = "font · " + it["file"]
            elif "style" in it:
                name = it["style"]
                meta = "icon style"
            else:
                name = it.get("key", "size")
                meta = "size · shown %s" % it.get("shown", "")
            if it.get("full"):
                parts.append(img_card(name, meta, it["full"], it.get("keyboard")))
        parts.append("</div>")
    parts.append("</html>")
    (out_dir / "gallery.html").write_text("\n".join(parts), encoding="utf-8")


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--serial", default=None)
    ap.add_argument("--apk", default=None, help="install this debug APK before capturing")
    ap.add_argument("--out", default=str(REPO_ROOT / "build" / "theme-shots"))
    ap.add_argument("--repo-root", default=str(REPO_ROOT))
    ap.add_argument("--clear-data", action="store_true", default=True,
                    help="pm clear app data before the first launch (default)")
    ap.add_argument("--keep-data", dest="clear_data", action="store_false",
                    help="keep persisted app data instead of clearing it")
    ap.add_argument("--only", default="themes,fonts,icons,sizes",
                    help="comma-separated subset of themes,fonts,icons,sizes")
    args = ap.parse_args()

    serial = resolve_serial(args.serial)
    repo = Path(args.repo_root)
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    only = {x.strip().lower() for x in args.only.split(",") if x.strip()}

    version = shell(serial, "getprop ro.product.model", check=False).stdout.decode("utf-8", "replace").strip()
    print("device:", serial, version)
    if args.apk:
        p = adb(serial, "install", "-r", args.apk, timeout=180)
        print(p.stdout.decode("utf-8", "replace").strip().splitlines()[-1])

    themes_meta = parse_themes(repo)
    fonts_meta = parse_fonts(repo)
    manifest_path = out / "manifest.json"
    if only != {"themes", "fonts", "icons", "sizes"} and manifest_path.exists():
        try:
            manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        except Exception:
            manifest = {}
        for section in only:
            if section in manifest:
                manifest[section] = []
        manifest["missing"] = [x for x in manifest.get("missing", [])
                               if x.split(":", 1)[0] not in only]
    else:
        manifest = {}
    manifest.update({
        "generated_at": time.strftime("%Y-%m-%d %H:%M:%S"),
        "serial": serial,
        "device_model": version,
    })
    for section in ("themes", "fonts", "icons", "sizes"):
        manifest.setdefault(section, [])
    manifest.setdefault("missing", [])

    night_mode = device_night_mode(serial)
    manifest["night_mode"] = night_mode
    startup_theme = ""
    if only & {"themes", "fonts", "icons", "sizes"}:
        startup_root = launch_debug(serial, args.clear_data)
        startup_theme = get_theme_name(serial, startup_root) or ""
        manifest["startup_theme"] = startup_theme
        if "themes" in only:
            type_debug_sample(serial)
            captured, missing = capture_themes(serial, out / "themes", themes_meta)
            manifest["themes"] = captured
            manifest["missing"].extend("theme:" + x for x in missing)
            print("themes: %d/%d captured (system resolves to %s)" % (
                len(captured), len(themes_meta),
                "graphite" if night_mode else "fresh"))
        if only & {"fonts", "icons", "sizes"}:
            cap = capture_customization(serial, out, fonts_meta, only)
            if "fonts" in only:
                manifest["fonts"] = cap["fonts"]
            if "icons" in only:
                manifest["icons"] = cap["icons"]
            if "sizes" in only:
                manifest["sizes"] = cap["sizes"]
            manifest["missing"].extend(cap["missing"])
            print("fonts: %d, icons: %d, sizes: %d" % (
                len(cap["fonts"]), len(cap["icons"]), len(cap["sizes"])))
        # Leave the app in a predictable place rather than on the last preview.
        shell(serial, "input keyevent 4", check=False)

    checks: list[dict] = []
    if "themes" in only and manifest.get("themes"):
        checks.extend(verify_themes(out, manifest["themes"], themes_meta, night_mode,
                                    startup_theme, args.clear_data))
    if only & {"fonts", "icons", "sizes"} and (
            manifest.get("icons") or manifest.get("fonts") or manifest.get("sizes")):
        checks.extend(verify_customization(out, manifest))
    manifest["checks"] = checks
    failed = [c for c in checks if not c.get("ok")]
    manifest["checks_failed"] = len(failed)

    (out / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    write_gallery(out, manifest, manifest["themes"])
    print("manifest:", out / "manifest.json")
    print("gallery:", out / "gallery.html")
    if checks:
        print("checks: %d/%d passed" % (len(checks) - len(failed), len(checks)))
        for c in failed[:30]:
            print("FAIL:", c["name"], "-", c["detail"])
        if len(failed) > 30:
            print("... and %d more failures" % (len(failed) - 30))
    if manifest["missing"]:
        print("missing:", ", ".join(manifest["missing"]))
    if manifest["missing"] or failed:
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
