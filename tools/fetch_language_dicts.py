#!/usr/bin/env python3
"""Fetch open frequency dictionaries for betterkb's Fleksy language packs.

Source: hermitdave/FrequencyWords (OpenSubtitles 2018), CC BY-SA 4.0.
Each base language is stored once as data/dicts/<lang>.txt; English reuses the
existing data/en_50k.txt, Russian uses the APK's ru_swipe_frequency.txt.

Usage: python tools/fetch_language_dicts.py [--force]
"""

from __future__ import annotations

import sys
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "data" / "dicts"

BASE_LANGS = [
    "ar",
    "bg",
    "ca",
    "cs",
    "da",
    "de",
    "el",
    "es",
    "et",
    "eu",
    "fi",
    "fr",
    "gl",
    "he",
    "hr",
    "hu",
    "id",
    "it",
    "ja",
    "ko",
    "lt",
    "lv",
    "mk",
    "ms",
    "nb",
    "nl",
    "pl",
    "pt",
    "ro",
    "sk",
    "sl",
    "sq",
    "sr",
    "sv",
    "tl",
    "tr",
    "uk",
    "vi",
]

# Fallback directory names when the 2018/<lang>/ path is missing.
FALLBACKS = {
    "nb": ["no", "nb-NO", "no-NO"],
    "tl": ["fil", "tl-PH"],
}

# Fallback list sizes when the 10k list is missing. ja and tl only ship *_full.txt.
SIZES = ["10k", "50k", "full"]


def url_for(lang: str, size: str) -> str:
    return (
        "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/"
        f"content/2018/{lang}/{lang}_{size}.txt"
    )


def fetch_one(args: tuple[str, bool]) -> tuple[str, str, int, str]:
    lang, force = args
    dest = OUT / f"{lang}.txt"
    if dest.exists() and not force and dest.stat().st_size > 0:
        lines = len(dest.read_text(encoding="utf-8").splitlines())
        return lang, "kept", lines, ""
    candidates = []
    for cand in [lang] + FALLBACKS.get(lang, []):
        for size in SIZES:
            candidates.append((cand, size, url_for(cand, size)))
    errors = []
    for cand, size, url in candidates:
        try:
            with urllib.request.urlopen(url, timeout=60) as resp:
                data = resp.read()
        except urllib.error.HTTPError as e:
            errors.append(f"{cand}/{size}: HTTP {e.code}")
            continue
        except Exception as e:  # noqa: BLE001 - report network errors
            errors.append(f"{cand}/{size}: {e}")
            continue
        text = data.decode("utf-8-sig", errors="replace")
        lines = [ln for ln in text.splitlines() if ln.strip()]
        if len(lines) < 100:
            errors.append(f"{cand}/{size}: only {len(lines)} lines")
            continue
        dest.write_text(text, encoding="utf-8", newline="\n")
        note = "" if (cand == lang and size == "10k") else f"fallback {cand}/{size}"
        return lang, "downloaded", len(lines), note
    return lang, "FAILED", 0, "; ".join(errors)


def main() -> int:
    force = "--force" in sys.argv
    OUT.mkdir(parents=True, exist_ok=True)
    failed = 0
    with ThreadPoolExecutor(max_workers=8) as pool:
        for lang, status, lines, note in pool.map(
            fetch_one, [(l, force) for l in BASE_LANGS]
        ):
            print(f"{lang}: {status} {lines} lines {note}".rstrip())
            if status == "FAILED":
                failed += 1
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())
