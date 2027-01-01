#!/usr/bin/env python3
"""Fetch the pinned Material Icons SVGs and write Android vector drawables.

Source: google/material-design-icons at commit 10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7,
Apache-2.0 (see data/licenses/icons/Apache-2.0-MaterialIcons.txt). Only the paths
are converted to Android VectorDrawable XML; tinting is applied at runtime.

Usage:
    python3 tools/gen_icons.py [--root <repo-root>]
"""
from __future__ import annotations

import argparse
import re
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

COMMIT = "10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7"
BASE = f"https://raw.githubusercontent.com/google/material-design-icons/{COMMIT}/src/"
ICONS = {
    "shift_off": ("navigation/arrow_upward", "arrow_upward"),
    "shift_on": ("hardware/keyboard_capslock", "keyboard_capslock"),
    "enter": ("hardware/keyboard_return", "keyboard_return"),
    "backspace": ("content/backspace", "backspace"),
    "numbers": ("action/123", "123"),
    "emoji": ("social/emoji_emotions", "emoji_emotions"),
    "letters": ("action/abc", "abc"),
    "symbols": ("social/emoji_symbols", "emoji_symbols"),
    "mic": ("av/mic", "mic"),
    "clipboard": ("content/content_paste", "content_paste"),
    "editor": ("editor/edit_note", "edit_note"),
    "launcher": ("navigation/apps", "apps"),
    "settings": ("action/settings", "settings"),
    "themes": ("image/palette", "palette"),
}
VARIANTS = (("outline", "materialiconsoutlined"), ("filled", "materialicons"))


def fmt(value: float) -> str:
    text = f"{value:.3f}".rstrip("0").rstrip(".")
    return "0" if text in ("-0", "") else text


def matrix_transform(transform: str | None, x: float, y: float) -> tuple[float, float]:
    if not transform:
        return x, y
    match = re.search(r"matrix\(([^)]+)\)", transform)
    if not match:
        return x, y
    a, b, c, d, e, f = (float(v) for v in re.split(r"[\s,]+", match.group(1).strip()))
    return a * x + c * y + e, b * x + d * y + f


def element_path(el: ET.Element) -> str | None:
    if el.get("fill") == "none" or el.get("opacity") == "0":
        return None
    tag = el.tag.split("}")[-1]
    if tag == "path":
        d = el.get("d")
        return d.strip() if d else None
    if tag == "rect":
        x = float(el.get("x", "0"))
        y = float(el.get("y", "0"))
        w = float(el.get("width", "0"))
        h = float(el.get("height", "0"))
        if w <= 0 or h <= 0:
            return None
        corners = [(x, y), (x + w, y), (x + w, y + h), (x, y + h)]
        points = [matrix_transform(el.get("transform"), px, py) for px, py in corners]
        return "M" + " L".join(f"{fmt(px)},{fmt(py)}" for px, py in points) + " Z"
    if tag == "polygon":
        raw = [float(v) for v in re.split(r"[\s,]+", el.get("points", "").strip()) if v]
        pts = list(zip(raw[0::2], raw[1::2]))
        if not pts:
            return None
        return "M" + " L".join(f"{fmt(x)},{fmt(y)}" for x, y in pts) + " Z"
    if tag == "circle":
        cx = float(el.get("cx", "0"))
        cy = float(el.get("cy", "0"))
        r = float(el.get("r", "0"))
        if r <= 0:
            return None
        return (f"M{fmt(cx - r)},{fmt(cy)} A{fmt(r)},{fmt(r)} 0 1,0 "
                f"{fmt(cx + r)},{fmt(cy)} A{fmt(r)},{fmt(r)} 0 1,0 "
                f"{fmt(cx - r)},{fmt(cy)} Z")
    return None


def svg_to_drawable(svg: str) -> str:
    root = ET.fromstring(svg)
    paths: list[str] = []
    for el in root.iter():
        d = element_path(el)
        if d:
            paths.append(d)
    if not paths:
        raise ValueError("no drawable paths found")
    body = "\n".join(
        f'    <path\n        android:fillColor="#FFFFFFFF"\n        android:pathData="{d}" />'
        for d in paths
    )
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="24dp"\n'
        '    android:height="24dp"\n'
        '    android:viewportWidth="24"\n'
        '    android:viewportHeight="24">\n'
        f"{body}\n"
        "</vector>\n"
    )


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default=str(Path(__file__).resolve().parent.parent))
    args = parser.parse_args()
    out_dir = Path(args.root) / "mobile/android/app/src/main/res/drawable"
    out_dir.mkdir(parents=True, exist_ok=True)
    for key, (category, name) in ICONS.items():
        for style, folder in VARIANTS:
            url = f"{BASE}{category}/{folder}/24px.svg"
            with urllib.request.urlopen(url, timeout=20) as response:
                svg = response.read().decode("utf-8")
            target = out_dir / f"ic_kb_{key}_{style}.xml"
            target.write_text(svg_to_drawable(svg), encoding="utf-8")
            print(f"{target.name}: {name} ({folder})")


if __name__ == "__main__":
    main()
