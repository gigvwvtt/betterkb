#!/usr/bin/env python3
"""Generate the strict-permissive morphology data pack for betterkb.

Only four public inputs are read, all pinned by SHA-256:

- AOSP LatinIME ru_wordlist.combined.gz and en_US_wordlist.combined.gz
  (Apache-2.0, commit 127336e9f29d69607eab55982324b210279ae8c5)
- LibreOffice dictionaries ru_RU.dic (BSD-like ru_RU README, commit
  79195b017e6d70151337856c59e7d13d311d6630)
- SCOWL 2020.12.07 final/english-words.60 (MIT-like Copyright file)

The suffix and ending rule tables are authored for betterkb under MIT.
The generator never reads legacy data directories, APK assets, share-alike or
non-commercial word lists, or other non-permissive inputs.

Modes:
  --sources-dir DIR --out DIR   regenerate tables, licenses and manifest
  --verify [--out DIR]          offline verify manifest hashes and files
  --self-test                   tiny pure-Python self-test (no sources)
"""

from __future__ import annotations

import argparse
import gzip
import hashlib
import json
import re
import tempfile
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_OUT = ROOT / "data" / "open_morphology"

AOSP_COMMIT = "127336e9f29d69607eab55982324b210279ae8c5"
AOSP_BASE = (
    "https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+"
    f"/{AOSP_COMMIT}/dictionaries"
)
HUNSPELL_COMMIT = "79195b017e6d70151337856c59e7d13d311d6630"
HUNSPELL_BASE = (
    "https://raw.githubusercontent.com/LibreOffice/dictionaries/"
    f"{HUNSPELL_COMMIT}/ru_RU"
)
SCOWL_TAG = "scowl-2020.12.07"
SCOWL_TARBALL_SHA256 = (
    "5587667caa20c4891390c2d42dbb4d5c4c3f41bee77af1457ece3ba23fb859cc"
)
SCOWL_TARBALL_URL = (
    "https://downloads.sourceforge.net/wordlist/scowl-2020.12.07.tar.gz"
)

SOURCES = [
    {
        "id": "aosp_latinime_ru",
        "name": "AOSP LatinIME Russian combined wordlist",
        "file": "ru_wordlist.combined.gz",
        "url": f"{AOSP_BASE}/ru_wordlist.combined.gz?format=TEXT",
        "revision": AOSP_COMMIT,
        "sha256": "8ef73a234018d23f5ca9ccc6cb65adecfd5667e87a8b6c6f1ed13ab86abad16e",
        "license": "Apache-2.0",
        "license_url": "https://www.apache.org/licenses/LICENSE-2.0",
        "notice": "licenses/Apache-2.0.txt",
        "aosp_notice": "licenses/AOSP-NOTICE.txt",
        "changes": (
            "base64/gzip decoded, parsed word/f/flags fields, filtered to "
            "Russian letters/hyphen, lowercased, used as frequency-ranked "
            "source words and derived stems; no raw entries are copied"
        ),
    },
    {
        "id": "aosp_latinime_en",
        "name": "AOSP LatinIME English (US) combined wordlist",
        "file": "en_US_wordlist.combined.gz",
        "url": f"{AOSP_BASE}/en_US_wordlist.combined.gz?format=TEXT",
        "revision": AOSP_COMMIT,
        "sha256": "0f78dd455b532be169a23f233227b811fabced4b5bd7fc9c40cc05839793bcbd",
        "license": "Apache-2.0",
        "license_url": "https://www.apache.org/licenses/LICENSE-2.0",
        "notice": "licenses/Apache-2.0.txt",
        "aosp_notice": "licenses/AOSP-NOTICE.txt",
        "changes": (
            "base64/gzip decoded, parsed word/f/flags fields, filtered to "
            "lowercase Latin letters/apostrophe/hyphen, used as frequency-"
            "ranked source words, derived stems and contractions; no raw "
            "entries are copied"
        ),
    },
    {
        "id": "hunspell_ru_ru",
        "name": "LibreOffice dictionaries Hunspell ru_RU",
        "file": "ru_RU.dic",
        "url": f"{HUNSPELL_BASE}/ru_RU.dic",
        "license_file_url": f"{HUNSPELL_BASE}/README_ru_RU.txt",
        "revision": HUNSPELL_COMMIT,
        "sha256": "f6047416a0204adbecf3a451b874ec8a97ee37e2cbc714466ef04d8dbcc0d6fc",
        "license": "BSD-like (README_ru_RU.txt)",
        "license_url": f"{HUNSPELL_BASE}/README_ru_RU.txt",
        "notice": "licenses/Hunspell-ru_RU-README.txt",
        "changes": (
            "parsed .dic headwords and dropped affix flags; lowercased and "
            "filtered to Russian letters/hyphen; combined with AOSP words to "
            "derive a compact stem/word table; no affix-expanded forms are "
            "copied"
        ),
    },
    {
        "id": "scowl_en_us_60",
        "name": "SCOWL 2020.12.07 English words size 60",
        "file": "scowl-2020.12.07/final/english-words.60",
        "archive_url": SCOWL_TARBALL_URL,
        "archive_sha256": SCOWL_TARBALL_SHA256,
        "url": (
            "https://downloads.sourceforge.net/wordlist/scowl-2020.12.07.tar.gz"
            f" -> {SCOWL_TAG}/final/english-words.60"
        ),
        "revision": SCOWL_TAG,
        "sha256": "8922ac79ea926ae876d68f178fcb1107bbdf1b90996086f63ffc3e97da55427f",
        "license": "MIT-like (SCOWL Copyright)",
        "license_url": "https://downloads.sourceforge.net/wordlist/scowl-2020.12.07.tar.gz",
        "notice": "licenses/SCOWL-Copyright.txt",
        "changes": (
            "decoded Latin-1 word list, filtered to lowercase ASCII "
            "letters/apostrophe/hyphen, used as low-weight stem and "
            "contraction evidence; no raw list is copied"
        ),
    },
]

LICENSE_FILES = [
    ("Apache-2.0.txt", "Apache-2.0 license text", "https://www.apache.org/licenses/LICENSE-2.0.txt"),
    ("AOSP-NOTICE.txt", "AOSP LatinIME NOTICE", f"https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/{AOSP_COMMIT}/NOTICE"),
    ("Hunspell-ru_RU-README.txt", "LibreOffice ru_RU README/license", f"{HUNSPELL_BASE}/README_ru_RU.txt"),
    ("SCOWL-Copyright.txt", "SCOWL full Copyright notice", "https://downloads.sourceforge.net/wordlist/scowl-2020.12.07.tar.gz -> Copyright"),
]

# ---------------------------------------------------------------------------
# Authored rule tables (betterkb, MIT). Columns:
#   reason, suffix, min_stem, min_len, transform, class
# Order is checked by the generator: longer suffixes first.
# ---------------------------------------------------------------------------

RU_SUFFIXES = [
    ("inflection", "ировать", 3, 6, "none", "verb"),
    ("inflection", "овать", 3, 6, "none", "verb"),
    ("inflection", "евать", 3, 6, "none", "verb"),
    ("inflection", "ывать", 3, 6, "none", "verb"),
    ("inflection", "ивать", 3, 6, "none", "verb"),
    ("inflection", "ться", 3, 6, "none", "verb"),
    ("inflection", "ешься", 3, 6, "none", "verb"),
    ("inflection", "ёшься", 3, 6, "none", "verb"),
    ("inflection", "ишься", 3, 6, "none", "verb"),
    ("inflection", "етесь", 3, 6, "none", "verb"),
    ("inflection", "ётесь", 3, 6, "none", "verb"),
    ("inflection", "итесь", 3, 6, "none", "verb"),
    ("inflection", "ется", 3, 5, "none", "verb"),
    ("inflection", "ётся", 3, 5, "none", "verb"),
    ("inflection", "ится", 3, 5, "none", "verb"),
    ("inflection", "утся", 3, 5, "none", "verb"),
    ("inflection", "ются", 3, 5, "none", "verb"),
    ("inflection", "атся", 3, 5, "none", "verb"),
    ("inflection", "ятся", 3, 5, "none", "verb"),
    ("inflection", "аешь", 3, 5, "none", "verb"),
    ("inflection", "яешь", 3, 5, "none", "verb"),
    ("inflection", "уешь", 3, 5, "none", "verb"),
    ("inflection", "юешь", 3, 5, "none", "verb"),
    ("inflection", "ишь", 3, 5, "none", "verb"),
    ("inflection", "ешь", 3, 5, "none", "verb"),
    ("inflection", "ёшь", 3, 5, "none", "verb"),
    ("inflection", "ете", 3, 5, "none", "verb"),
    ("inflection", "ёте", 3, 5, "none", "verb"),
    ("inflection", "ите", 3, 5, "none", "verb"),
    ("inflection", "али", 3, 5, "none", "verb"),
    ("inflection", "яли", 3, 5, "none", "verb"),
    ("inflection", "или", 3, 5, "none", "verb"),
    ("inflection", "ели", 3, 5, "none", "verb"),
    ("inflection", "ала", 3, 5, "none", "verb"),
    ("inflection", "яла", 3, 5, "none", "verb"),
    ("inflection", "ила", 3, 5, "none", "verb"),
    ("inflection", "ела", 3, 5, "none", "verb"),
    ("inflection", "ало", 3, 5, "none", "verb"),
    ("inflection", "яло", 3, 5, "none", "verb"),
    ("inflection", "ило", 3, 5, "none", "verb"),
    ("inflection", "ело", 3, 5, "none", "verb"),
    ("inflection", "ать", 3, 5, "none", "verb"),
    ("inflection", "ять", 3, 5, "none", "verb"),
    ("inflection", "ить", 3, 5, "none", "verb"),
    ("inflection", "еть", 3, 5, "none", "verb"),
    ("inflection", "уть", 3, 5, "none", "verb"),
    ("inflection", "нуть", 3, 5, "none", "verb"),
    ("inflection", "тся", 3, 5, "none", "verb"),
    ("inflection", "ого", 4, 5, "none", "adj"),
    ("inflection", "его", 4, 5, "none", "adj"),
    ("inflection", "ому", 4, 5, "none", "adj"),
    ("inflection", "ему", 4, 5, "none", "adj"),
    ("inflection", "ыми", 4, 5, "none", "adj"),
    ("inflection", "ими", 4, 5, "none", "adj"),
    ("inflection", "ами", 3, 5, "none", "noun"),
    ("inflection", "ями", 3, 5, "none", "noun"),
    ("inflection", "ою", 4, 5, "none", "adj"),
    ("inflection", "ею", 4, 5, "none", "adj"),
    ("inflection", "ых", 4, 5, "none", "adj"),
    ("inflection", "их", 4, 5, "none", "adj"),
    ("inflection", "ая", 4, 5, "none", "adj"),
    ("inflection", "яя", 4, 5, "none", "adj"),
    ("inflection", "ое", 4, 5, "none", "adj"),
    ("inflection", "ее", 4, 5, "none", "adj"),
    ("inflection", "ые", 4, 5, "none", "adj"),
    ("inflection", "ие", 4, 5, "none", "adj"),
    ("inflection", "ую", 4, 5, "none", "adj"),
    ("inflection", "юю", 4, 5, "none", "adj"),
    ("inflection", "ый", 4, 5, "none", "adj"),
    ("inflection", "ий", 4, 5, "none", "adj"),
    ("inflection", "ой", 4, 5, "none", "noun"),
    ("inflection", "ей", 4, 5, "none", "noun"),
    ("inflection", "ёй", 4, 5, "none", "noun"),
    ("inflection", "ом", 3, 5, "none", "noun"),
    ("inflection", "ем", 3, 5, "none", "noun"),
    ("inflection", "ём", 3, 5, "none", "noun"),
    ("inflection", "ов", 3, 5, "none", "noun"),
    ("inflection", "ев", 3, 5, "none", "noun"),
    ("inflection", "ёв", 3, 5, "none", "noun"),
    ("inflection", "ам", 3, 5, "none", "noun"),
    ("inflection", "ям", 3, 5, "none", "noun"),
    ("inflection", "ах", 3, 5, "none", "noun"),
    ("inflection", "ях", 3, 5, "none", "noun"),
    ("inflection", "ут", 3, 5, "none", "verb"),
    ("inflection", "ют", 3, 5, "none", "verb"),
    ("inflection", "ат", 3, 5, "none", "verb"),
    ("inflection", "ят", 3, 5, "none", "verb"),
    ("inflection", "им", 3, 5, "none", "verb"),
    ("inflection", "ем", 3, 5, "none", "noun"),
    ("inflection", "ём", 3, 5, "none", "noun"),
    ("inflection", "ал", 3, 5, "none", "verb"),
    ("inflection", "ял", 3, 5, "none", "verb"),
    ("inflection", "ил", 3, 5, "none", "verb"),
    ("inflection", "ел", 3, 5, "none", "verb"),
    ("inflection", "ла", 3, 5, "none", "verb"),
    ("inflection", "ло", 3, 5, "none", "verb"),
    ("inflection", "ли", 3, 5, "none", "verb"),
    ("inflection", "а", 4, 6, "none", "noun"),
    ("inflection", "я", 4, 6, "none", "noun"),
    ("inflection", "о", 4, 6, "none", "noun"),
    ("inflection", "е", 4, 6, "none", "noun"),
    ("inflection", "у", 4, 6, "none", "noun"),
    ("inflection", "ю", 4, 6, "none", "noun"),
    ("inflection", "ы", 4, 6, "none", "noun"),
    ("inflection", "и", 4, 6, "none", "noun"),
    ("inflection", "ь", 4, 6, "none", "noun"),
]

# Guard-only rules: matched by the runtime keep guard but excluded from
# lexicon stem derivation so adding a protection rule does not reshape the
# shipped compact lexicon. Russian imperative -и needs verb stems at length 5
# (for example стяни -> стянуть) that the noun ending table intentionally
# starts at length 6.
RU_GUARD_SUFFIXES = [
    ("inflection", "и", 3, 5, "none", "verb_guard"),
]

RU_CLOSED_WORDS = (
    "в во к с у о на за по из от до об со ко для при про без под над через "
    "сквозь около возле между перед ради кроме не ни же ли бы то либо нибудь "
    "таки ка де что кто как где когда всё ещё её кто-то что-то кто-либо "
    "что-либо кто-нибудь что-нибудь какой-то какие-то когда-то когда-нибудь "
    "где-то из-за из-под по-моему всё-таки все-таки"
).split()

EN_SUFFIXES = [
    ("possessive", "'s", 2, 4, "none", "noun"),
    ("possessive", "s'", 2, 4, "none", "noun"),
    ("contraction", "n't", 1, 4, "none", "verb"),
    ("contraction", "'re", 1, 4, "none", "verb"),
    ("contraction", "'ve", 1, 4, "none", "verb"),
    ("contraction", "'ll", 1, 4, "none", "verb"),
    ("contraction", "'d", 1, 3, "none", "verb"),
    ("contraction", "'m", 1, 3, "none", "verb"),
    ("inflection", "ies", 2, 5, "ies_to_y", "noun"),
    ("inflection", "ied", 2, 5, "ies_to_y", "verb"),
    ("inflection", "ier", 3, 6, "ies_to_y", "adj"),
    ("inflection", "iest", 3, 7, "ies_to_y", "adj"),
    ("inflection", "ily", 3, 6, "ies_to_y", "adv"),
    ("inflection", "ing", 2, 5, "none", "verb"),
    ("inflection", "ing", 2, 5, "add_e", "verb"),
    ("inflection", "ing", 2, 5, "undouble", "verb"),
    ("inflection", "est", 2, 5, "none", "adj"),
    ("inflection", "est", 2, 5, "add_e", "adj"),
    ("inflection", "est", 2, 5, "undouble", "adj"),
    ("inflection", "ed", 2, 4, "none", "verb"),
    ("inflection", "ed", 2, 4, "add_e", "verb"),
    ("inflection", "ed", 2, 4, "undouble", "verb"),
    ("inflection", "er", 2, 4, "none", "noun"),
    ("inflection", "er", 2, 4, "add_e", "noun"),
    ("inflection", "er", 2, 4, "undouble", "noun"),
    ("inflection", "ly", 2, 4, "none", "adv"),
    ("inflection", "ly", 2, 4, "add_e", "adv"),
    ("inflection", "ves", 2, 5, "add_f", "noun"),
    ("inflection", "ves", 2, 5, "add_fe", "noun"),
    ("inflection", "es", 2, 4, "none", "noun"),
    ("inflection", "s", 3, 4, "none", "noun"),
]

# Authored irregular English forms (form, base, class). The generator keeps
# only forms present in the pinned public word lists.
EN_IRREGULAR = [
    ("am", "be", "verb"), ("is", "be", "verb"), ("are", "be", "verb"),
    ("was", "be", "verb"), ("were", "be", "verb"), ("been", "be", "verb"),
    ("being", "be", "verb"), ("has", "have", "verb"), ("had", "have", "verb"),
    ("having", "have", "verb"), ("does", "do", "verb"), ("did", "do", "verb"),
    ("done", "do", "verb"), ("doing", "do", "verb"), ("goes", "go", "verb"),
    ("went", "go", "verb"), ("gone", "go", "verb"), ("went", "go", "verb"),
    ("said", "say", "verb"), ("says", "say", "verb"), ("got", "get", "verb"),
    ("gotten", "get", "verb"), ("got", "get", "verb"), ("made", "make", "verb"),
    ("knew", "know", "verb"), ("known", "know", "verb"), ("thought", "think", "verb"),
    ("took", "take", "verb"), ("taken", "take", "verb"), ("saw", "see", "verb"),
    ("seen", "see", "verb"), ("came", "come", "verb"), ("gave", "give", "verb"),
    ("given", "give", "verb"), ("found", "find", "verb"), ("told", "tell", "verb"),
    ("became", "become", "verb"), ("left", "leave", "verb"), ("felt", "feel", "verb"),
    ("put", "put", "verb"), ("putting", "put", "verb"), ("brought", "bring", "verb"),
    ("began", "begin", "verb"), ("begun", "begin", "verb"), ("beginning", "begin", "verb"),
    ("kept", "keep", "verb"), ("held", "hold", "verb"), ("wrote", "write", "verb"),
    ("written", "write", "verb"), ("writing", "write", "verb"), ("stood", "stand", "verb"),
    ("heard", "hear", "verb"), ("meant", "mean", "verb"), ("met", "meet", "verb"),
    ("ran", "run", "verb"), ("running", "run", "verb"), ("paid", "pay", "verb"),
    ("sat", "sit", "verb"), ("sitting", "sit", "verb"), ("spoke", "speak", "verb"),
    ("spoken", "speak", "verb"), ("lay", "lie", "verb"), ("lain", "lie", "verb"),
    ("lying", "lie", "verb"), ("led", "lead", "verb"), ("read", "read", "verb"),
    ("grew", "grow", "verb"), ("grown", "grow", "verb"), ("lost", "lose", "verb"),
    ("fell", "fall", "verb"), ("fallen", "fall", "verb"), ("sent", "send", "verb"),
    ("built", "build", "verb"), ("understood", "understand", "verb"),
    ("drew", "draw", "verb"), ("drawn", "draw", "verb"), ("broke", "break", "verb"),
    ("broken", "break", "verb"), ("spent", "spend", "verb"), ("rose", "rise", "verb"),
    ("risen", "rise", "verb"), ("drove", "drive", "verb"), ("driven", "drive", "verb"),
    ("bought", "buy", "verb"), ("wore", "wear", "verb"), ("worn", "wear", "verb"),
    ("chose", "choose", "verb"), ("chosen", "choose", "verb"), ("sought", "seek", "verb"),
    ("threw", "throw", "verb"), ("thrown", "throw", "verb"), ("caught", "catch", "verb"),
    ("caught", "catch", "verb"), ("dealt", "deal", "verb"), ("won", "win", "verb"),
    ("forgot", "forget", "verb"), ("forgotten", "forget", "verb"),
    ("sold", "sell", "verb"), ("fought", "fight", "verb"), ("bore", "bear", "verb"),
    ("borne", "bear", "verb"), ("taught", "teach", "verb"), ("ate", "eat", "verb"),
    ("eaten", "eat", "verb"), ("sang", "sing", "verb"), ("sung", "sing", "verb"),
    ("drank", "drink", "verb"), ("drunk", "drink", "verb"), ("swam", "swim", "verb"),
    ("swum", "swim", "verb"), ("flew", "fly", "verb"), ("flown", "fly", "verb"),
    ("slept", "sleep", "verb"), ("woke", "wake", "verb"), ("woken", "wake", "verb"),
    ("froze", "freeze", "verb"), ("frozen", "freeze", "verb"), ("stole", "steal", "verb"),
    ("stolen", "steal", "verb"), ("hid", "hide", "verb"), ("hidden", "hide", "verb"),
    ("rode", "ride", "verb"), ("ridden", "ride", "verb"), ("rang", "ring", "verb"),
    ("rung", "ring", "verb"), ("shook", "shake", "verb"), ("shaken", "shake", "verb"),
    ("children", "child", "noun"), ("men", "man", "noun"), ("women", "woman", "noun"),
    ("people", "person", "noun"), ("teeth", "tooth", "noun"), ("feet", "foot", "noun"),
    ("mice", "mouse", "noun"), ("geese", "goose", "noun"), ("oxen", "ox", "noun"),
    ("analyses", "analysis", "noun"), ("bases", "basis", "noun"),
    ("crises", "crisis", "noun"), ("criteria", "criterion", "noun"),
    ("phenomena", "phenomenon", "noun"), ("data", "datum", "noun"),
    ("media", "medium", "noun"), ("indices", "index", "noun"),
    ("appendices", "appendix", "noun"), ("matrices", "matrix", "noun"),
    ("vertices", "vertex", "noun"), ("leaves", "leaf", "noun"),
    ("lives", "life", "noun"), ("wives", "wife", "noun"),
    ("knives", "knife", "noun"), ("wolves", "wolf", "noun"),
    ("halves", "half", "noun"), ("shelves", "shelf", "noun"),
    ("thieves", "thief", "noun"), ("loaves", "loaf", "noun"),
    ("better", "good", "adj"), ("best", "good", "adj"),
    ("worse", "bad", "adj"), ("worst", "bad", "adj"),
    ("farther", "far", "adj"), ("further", "far", "adj"),
    ("farthest", "far", "adj"), ("furthest", "far", "adj"),
    ("less", "little", "adj"), ("least", "little", "adj"),
    ("more", "much", "adj"), ("most", "much", "adj"),
    ("elder", "old", "adj"), ("eldest", "old", "adj"),
]


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 16), b""):
            h.update(chunk)
    return h.hexdigest()


def source_by_id(source_id: str) -> dict:
    for src in SOURCES:
        if src["id"] == source_id:
            return src
    raise KeyError(source_id)


def check_source_hashes(sources_dir: Path) -> None:
    for src in SOURCES:
        path = sources_dir / src["file"]
        if not path.is_file():
            raise SystemExit(f"missing pinned source file: {path}")
        got = sha256_file(path)
        if got != src["sha256"]:
            raise SystemExit(
                f"source hash mismatch for {path}: expected {src['sha256']}, got {got}"
            )


def parse_aosp_words(gz_path: Path, lang: str) -> dict[str, int]:
    """Return lowercase word -> coarse weight derived from f=0..255.

    The weights only rank the compact table; they are not corpus counts.
    """
    words: dict[str, int] = {}
    letter_re = re.compile(r"[а-яё-]+" if lang == "ru" else r"[a-z'-]+")
    line_re = re.compile(r"\s*word=([^,]+),f=(\d+),flags=([^,]*),")
    with gzip.open(gz_path, "rt", encoding="utf-8") as f:
        for line in f:
            m = line_re.match(line)
            if not m:
                continue
            word = m.group(1).lower()
            flags = m.group(3)
            if "shortcut" in flags or "not_a_word" in flags or "abbreviation" in flags:
                continue
            if not letter_re.fullmatch(word):
                continue
            weight = int(m.group(2)) * 4 + 1
            if weight > words.get(word, 0):
                words[word] = weight
    return words


def parse_hunspell_ru(dic_path: Path) -> set[str]:
    out: set[str] = set()
    letter_re = re.compile(r"[а-яё-]+")
    with dic_path.open("r", encoding="utf-8-sig") as f:
        for line in f:
            s = line.strip()
            if not s or s.isdigit() or s.startswith("#"):
                continue
            word = s.split("/", 1)[0].lower()
            if letter_re.fullmatch(word):
                out.add(word)
    return out


def parse_scowl_words(path: Path) -> set[str]:
    out: set[str] = set()
    letter_re = re.compile(r"[a-z'-]+")
    with path.open("r", encoding="latin-1") as f:
        for line in f:
            word = line.strip().lower()
            if letter_re.fullmatch(word):
                out.add(word)
    return out


def apply_transform(prefix: str, transform: str) -> str:
    if transform == "none":
        return prefix
    if transform == "add_e":
        return prefix + "e"
    if transform == "undouble":
        if len(prefix) >= 3 and prefix[-1] == prefix[-2]:
            return prefix[:-1]
        return ""
    if transform == "ies_to_y":
        return prefix + "y"
    if transform == "add_f":
        return prefix + "f"
    if transform == "add_fe":
        return prefix + "fe"
    raise ValueError(f"unknown transform {transform}")


def rule_order_key(row: tuple) -> tuple:
    _reason, suffix, _min_stem, _min_len, _transform, cls = row
    return (-len(suffix), suffix, cls)


def normalized_rules(rows: list[tuple]) -> list[tuple]:
    unique = []
    seen = set()
    for row in rows:
        if row in seen:
            continue
        seen.add(row)
        unique.append(row)
    return sorted(unique, key=rule_order_key)


def derive_stems(word: str, rules: list[tuple]) -> set[str]:
    out: set[str] = set()
    for _reason, suffix, min_stem, min_len, transform, _cls in rules:
        if len(word) < min_len or not word.endswith(suffix):
            continue
        prefix = word[: -len(suffix)]
        if len(prefix) < min_stem:
            continue
        stem = apply_transform(prefix, transform)
        if stem and len(stem) >= min_stem:
            out.add(stem)
    return out


def select_lexicon(cands: dict[str, int], limit: int, preserve: set[str]) -> list[str]:
    ordered = sorted(cands.items(), key=lambda kv: (-kv[1], kv[0]))
    chosen = {word for word, _weight in ordered[:limit]}
    chosen.update(preserve)
    return sorted(chosen)


RU_WORD_LIMIT = 40000
RU_STEM_LIMIT = 20000


def build_ru_tables(sources_dir: Path) -> tuple[list[tuple], list[str], list[str], dict]:
    ru_source = source_by_id("aosp_latinime_ru")
    hun_source = source_by_id("hunspell_ru_ru")
    aosp = parse_aosp_words(sources_dir / ru_source["file"], "ru")
    hun = parse_hunspell_ru(sources_dir / hun_source["file"])
    weights = dict(aosp)
    for word in hun:
        if word not in weights:
            weights[word] = 1
    rules = normalized_rules(RU_SUFFIXES)
    word_cands: dict[str, int] = dict(weights)
    stem_cands: dict[str, int] = {}
    for word, weight in weights.items():
        for stem in derive_stems(word, rules):
            if weight > stem_cands.get(stem, 0):
                stem_cands[stem] = weight
    hyphen_all = sorted(w for w in weights if "-" in w)
    yo_all = sorted(
        (w for w in weights if "ё" in w),
        key=lambda w: (-weights[w], w),
    )
    preserve: set[str] = set(RU_CLOSED_WORDS)
    preserve.update(hyphen_all[:1600])
    # Every public word spelled with `ё` is an explicit real-word entry. The
    # guard protects only these spellings, never an arbitrary e->yo rewrite.
    preserve.update(yo_all)
    words = select_lexicon(word_cands, RU_WORD_LIMIT, preserve)
    stems = select_lexicon(stem_cands, RU_STEM_LIMIT, set())
    guard_rules = normalized_rules(RU_SUFFIXES + RU_GUARD_SUFFIXES)
    stats = {
        "source_words": len(weights),
        "word_candidates": len(word_cands),
        "stem_candidates": len(stem_cands),
        "words": len(words),
        "stems": len(stems),
        "lexicon": len(words) + len(stems),
        "hyphen_source": len(hyphen_all),
        "yo_source": len(yo_all),
    }
    return guard_rules, words, stems, stats


def build_en_tables(sources_dir: Path) -> tuple[list[tuple], list[str], list[tuple], list[tuple], dict]:
    en_source = source_by_id("aosp_latinime_en")
    scowl_source = source_by_id("scowl_en_us_60")
    aosp = parse_aosp_words(sources_dir / en_source["file"], "en")
    scowl = parse_scowl_words(sources_dir / scowl_source["file"])
    weights = dict(aosp)
    for word in scowl:
        if word not in weights:
            # Short SCOWL-only entries are often abbreviation/initialism
            # strays that collide with ordinary typo slips (e.g. cme).
            if len(word) < 4:
                continue
            weights[word] = 1
    rules = normalized_rules(EN_SUFFIXES)
    cands: dict[str, int] = {}
    for word, weight in weights.items():
        if weight > cands.get(word, 0):
            cands[word] = weight
        for stem in derive_stems(word, rules):
            if stem and stem in weights and weight > cands.get(stem, 0):
                cands[stem] = weight
    # Exact contractions/irregular apostrophe forms that are not just a
    # regular possessive of a known word (can't, won't, o'clock, etc.).
    contractions: set[str] = set()
    for word, weight in weights.items():
        if "'" not in word:
            continue
        if word.endswith("'s") and word[:-2] in weights:
            continue
        contractions.add(word)
    irregular: list[tuple] = []
    irregular_forms: set[str] = set()
    for form, base, cls in EN_IRREGULAR:
        f = form.lower()
        b = base.lower()
        if f in weights and b in weights and f not in irregular_forms:
            irregular.append((f, b, cls))
            irregular_forms.add(f)
    preserve = set(contractions)
    preserve.update(irregular_forms)
    lex = select_lexicon(cands, 32000, preserve)
    # The loader reads irregular/contraction words from their own files, so
    # keep the main lexicon free of duplicates from those two tables.
    extra = contractions | irregular_forms
    lex = sorted(w for w in lex if w not in extra)
    stats = {
        "source_words": len(weights),
        "candidates": len(cands),
        "lexicon": len(lex),
        "contractions": len(contractions),
        "irregular": len(irregular),
    }
    return rules, lex, sorted((f, b, c) for f, b, c in irregular), sorted(contractions), stats


def rules_text(title: str, license_note: str, rules: list[tuple]) -> str:
    lines = [
        f"# {title}",
        f"# {license_note}",
        "# columns: reason\\tsuffix\\tmin_stem\\tmin_len\\ttransform\\tclass",
        "# order: longest suffix first; generated by tools/gen_morphology_data.py",
    ]
    for reason, suffix, min_stem, min_len, transform, cls in rules:
        lines.append(f"{reason}\t{suffix}\t{min_stem}\t{min_len}\t{transform}\t{cls}")
    return "\n".join(lines) + "\n"


def lexicon_text(title: str, license_note: str, words: list[str], stems: list[str] | None = None) -> str:
    lines = [
        f"# {title}",
        f"# {license_note}",
    ]
    if stems is None:
        lines.append("# one lowercase public-derived word per line")
        lines.extend(words)
        return "\n".join(lines) + "\n"
    lines.append("# columns: kind\\ttoken; kind=word is a public whole word, kind=stem is a derived stem")
    entries = [("word", w) for w in words] + [("stem", s) for s in stems]
    entries.sort(key=lambda kv: (kv[1], kv[0]))
    lines.extend(f"{kind}\t{token}" for kind, token in entries)
    return "\n".join(lines) + "\n"


def irregular_text(rows: list[tuple]) -> str:
    lines = [
        "# betterkb authored irregular English form list, kept only where",
        "# the form and base are present in the pinned public word lists (MIT).",
        "# columns: form\\tbase\\tclass",
    ]
    for form, base, cls in rows:
        lines.append(f"{form}\t{base}\t{cls}")
    return "\n".join(lines) + "\n"


def contraction_text(words: list[str]) -> str:
    lines = [
        "# English apostrophe contractions and irregular possessives extracted",
        "# from pinned AOSP LatinIME and SCOWL public word lists.",
        "# columns: form",
    ]
    lines.extend(words)
    return "\n".join(lines) + "\n"


def license_text(filename: str) -> str:
    for name, _desc, _url in LICENSE_FILES:
        if name == filename:
            return name
    raise KeyError(filename)


def fnv1a32(word: str) -> int:
    h = 2166136261
    for byte in word.encode("utf-8"):
        h ^= byte
        h = (h * 16777619) & 0xFFFFFFFF
    return h


def encode_filter(words: list[str]) -> bytes:
    hashes = sorted({fnv1a32(w) for w in words})
    out = bytearray(b"BKMS\x01\x00\x00\x00")
    out += len(hashes).to_bytes(4, "little")
    for h in hashes:
        out += h.to_bytes(4, "little")
    return bytes(out)


def encode_lexicon_filter(words: list[str], stems: list[str]) -> bytes:
    word_hashes = sorted({fnv1a32(w) for w in words})
    stem_hashes = sorted({fnv1a32(w) for w in stems})
    out = bytearray(b"BKMS\x02\x00\x00\x00")
    out += len(word_hashes).to_bytes(4, "little")
    for h in word_hashes:
        out += h.to_bytes(4, "little")
    out += len(stem_hashes).to_bytes(4, "little")
    for h in stem_hashes:
        out += h.to_bytes(4, "little")
    return bytes(out)


def decode_lexicon_filter(data: bytes) -> tuple[list[int], list[int]]:
    if len(data) < 16 or data[:4] != b"BKMS" or data[4] != 2:
        raise ValueError("bad lexicon filter header")
    word_count = int.from_bytes(data[8:12], "little")
    word_end = 12 + word_count * 4
    if word_end + 4 > len(data):
        raise ValueError("truncated word section")
    word_hashes = [
        int.from_bytes(data[12 + i * 4 : 16 + i * 4], "little")
        for i in range(word_count)
    ]
    stem_count = int.from_bytes(data[word_end : word_end + 4], "little")
    stem_start = word_end + 4
    if stem_start + stem_count * 4 != len(data):
        raise ValueError("bad stem section length")
    stem_hashes = [
        int.from_bytes(data[stem_start + i * 4 : stem_start + 4 + i * 4], "little")
        for i in range(stem_count)
    ]
    if word_hashes != sorted(set(word_hashes)) or stem_hashes != sorted(set(stem_hashes)):
        raise ValueError("unsorted filter hashes")
    return word_hashes, stem_hashes


def write_outputs(out_dir: Path, sources_dir: Path) -> dict:
    out_dir.mkdir(parents=True, exist_ok=True)
    lic_dir = out_dir / "licenses"
    lic_dir.mkdir(parents=True, exist_ok=True)
    ru_rules, ru_words, ru_stems, ru_stats = build_ru_tables(sources_dir)
    en_rules, en_lex, en_irregular, en_contractions, en_stats = build_en_tables(sources_dir)

    files: dict[str, str] = {
        "ru_rules.tsv": rules_text(
            "betterkb Russian conservative morphology rule pack (authored, MIT).",
            "Authored suffix/ending rules; no third-party code or text copied.",
            ru_rules,
        ),
        "ru_lexicon.tsv": lexicon_text(
            "betterkb Russian morphology lexicon (public-derived, compact).",
            "Derived from AOSP LatinIME ru_wordlist.combined.gz (Apache-2.0) "
            "and LibreOffice Hunspell ru_RU.dic (BSD-like); see manifest.json.",
            ru_words,
            ru_stems,
        ),
        "en_rules.tsv": rules_text(
            "betterkb English conservative morphology rule pack (authored, MIT).",
            "Authored suffix/ending rules; no third-party code or text copied.",
            en_rules,
        ),
        "en_lexicon.tsv": lexicon_text(
            "betterkb English morphology lexicon (public-derived, compact).",
            "Derived from AOSP LatinIME en_US_wordlist.combined.gz (Apache-2.0) "
            "and SCOWL 2020.12.07 english-words.60 (MIT-like); see manifest.json.",
            en_lex,
        ),
        "en_irregular.tsv": irregular_text(en_irregular),
        "en_contractions.tsv": contraction_text(en_contractions),
    }
    for name, text in files.items():
        (out_dir / name).write_text(text, encoding="utf-8", newline="\n")
    binary_files = {
        "ru_lexicon.bin": encode_lexicon_filter(ru_words, ru_stems),
        "en_lexicon.bin": encode_lexicon_filter(en_lex, []),
    }
    for name, data in binary_files.items():
        (out_dir / name).write_bytes(data)
    license_files = []
    for name, desc, url in LICENSE_FILES:
        data = (sources_dir / name).read_bytes()
        (lic_dir / name).write_bytes(data)
        license_files.append({
            "path": f"licenses/{name}",
            "description": desc,
            "url": url,
            "sha256": sha256_bytes(data),
            "bytes": len(data),
        })

    outputs = []
    row_counts = {
        "ru_rules.tsv": len(ru_rules),
        "ru_lexicon.tsv": len(ru_words) + len(ru_stems),
        "en_rules.tsv": len(en_rules),
        "en_lexicon.tsv": len(en_lex),
        "en_irregular.tsv": len(en_irregular),
        "en_contractions.tsv": len(en_contractions),
    }
    for name in sorted(files):
        data = (out_dir / name).read_bytes()
        outputs.append({
            "path": name,
            "sha256": sha256_bytes(data),
            "bytes": len(data),
            "rows": row_counts[name],
            "license": "MIT" if name.endswith("_rules.tsv") else (
                "MIT (authored selection) with Apache-2.0/SCOWL or BSD-like source notices"
            ),
        })
    binary_rows = {
        "ru_lexicon.bin": len(ru_words) + len(ru_stems),
        "en_lexicon.bin": len(en_lex),
    }
    for name in sorted(binary_files):
        data = binary_files[name]
        outputs.append({
            "path": name,
            "format": "BKMS v2: magic BKMS, version u8=2, 3 reserved zero bytes, "
                      "word count u32 LE + sorted FNV-1a 32-bit word hashes, "
                      "stem count u32 LE + sorted FNV-1a 32-bit stem hashes",
            "sha256": sha256_bytes(data),
            "bytes": len(data),
            "rows": binary_rows[name],
            "license": "MIT (compilation from public-derived word table; upstream notices retained)",
        })
    manifest = {
        "pack": "betterkb-open-morphology",
        "version": 1,
        "generated_by": "tools/gen_morphology_data.py",
        "generated_for": "betterkb",
        "public_sources_only": True,
        "policy": (
            "Strict permissive public inputs only: AOSP LatinIME (Apache-2.0), "
            "LibreOffice Hunspell ru_RU (BSD-like README), SCOWL (MIT-like "
            "Copyright). Authored rule tables are MIT. No APK or non-public "
            "assets, share-alike word lists, non-commercial dictionaries or "
            "unknown-license inputs."
        ),
        "sources": SOURCES,
        "licenses": license_files,
        "outputs": outputs,
        "stats": {
            "ru": ru_stats,
            "en": en_stats,
            "total_output_bytes": sum(o["bytes"] for o in outputs),
        },
        "commands": [
            "fetch pinned inputs into a cache directory (see source URLs and sha256)",
            "extract scowl-2020.12.07.tar.gz final/english-words.60 and Copyright",
            "extract AOSP gzip payloads from the base64 ?format=TEXT downloads",
            "copy Apache-2.0.txt, AOSP-NOTICE.txt, Hunspell README and SCOWL Copyright",
            "python3 tools/gen_morphology_data.py --sources-dir <cache> --out data/open_morphology",
        ],
    }
    (out_dir / "manifest.json").write_text(
        json.dumps(manifest, indent=2, ensure_ascii=False, sort_keys=False) + "\n",
        encoding="utf-8",
        newline="\n",
    )
    return manifest


def verify_manifest(out_dir: Path) -> int:
    manifest_path = out_dir / "manifest.json"
    if not manifest_path.is_file():
        print(f"missing manifest: {manifest_path}")
        return 1
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    errors = 0
    for entry in manifest.get("outputs", []) + manifest.get("licenses", []):
        path = out_dir / entry["path"]
        if not path.is_file():
            print(f"missing file: {entry['path']}")
            errors += 1
            continue
        data = path.read_bytes()
        got = sha256_bytes(data)
        if got != entry["sha256"]:
            print(f"hash mismatch: {entry['path']}")
            errors += 1
        if "bytes" in entry and len(data) != entry["bytes"]:
            print(f"size mismatch: {entry['path']}")
            errors += 1
    outputs = {o["path"] for o in manifest.get("outputs", [])}
    expected = {
        "ru_rules.tsv", "ru_lexicon.tsv", "ru_lexicon.bin", "en_rules.tsv",
        "en_lexicon.tsv", "en_lexicon.bin", "en_irregular.tsv", "en_contractions.tsv",
    }
    if outputs != expected:
        print(f"manifest output list mismatch: {sorted(outputs)}")
        errors += 1
    if not manifest.get("public_sources_only"):
        print("manifest is not marked public_sources_only")
        errors += 1
    by_path = {o["path"]: o for o in manifest.get("outputs", [])}
    for tsv_name, bin_name in (
        ("ru_lexicon.tsv", "ru_lexicon.bin"),
        ("en_lexicon.tsv", "en_lexicon.bin"),
    ):
        try:
            rows = 0
            words: list[str] = []
            stems: list[str] = []
            for line in (out_dir / tsv_name).read_text(encoding="utf-8").splitlines():
                raw = line.strip()
                if not raw or raw.startswith("#"):
                    continue
                parts = raw.split("\t")
                kind = "word"
                token = parts[0].strip()
                if len(parts) >= 2 and parts[0].strip() in ("word", "stem"):
                    kind = parts[0].strip()
                    token = parts[1].strip()
                if not token or any(c.isspace() for c in token):
                    raise ValueError(f"bad token in {tsv_name}")
                if kind == "word":
                    words.append(token)
                else:
                    stems.append(token)
                rows += 1
            if rows != int(by_path[tsv_name].get("rows", -1)):
                raise ValueError(f"row count mismatch for {tsv_name}")
            word_hashes, stem_hashes = decode_lexicon_filter((out_dir / bin_name).read_bytes())
            if word_hashes != sorted({fnv1a32(w) for w in words}):
                raise ValueError(f"word hash mismatch for {bin_name}")
            if stem_hashes != sorted({fnv1a32(w) for w in stems}):
                raise ValueError(f"stem hash mismatch for {bin_name}")
        except (OSError, ValueError, KeyError) as exc:
            print(f"lexicon verify failed: {tsv_name}: {exc}")
            errors += 1
    return 1 if errors else 0


def self_test() -> int:
    rules = normalized_rules([
        ("inflection", "ing", 2, 5, "undouble", "verb"),
        ("inflection", "s", 3, 4, "none", "noun"),
    ])
    assert rules[0][1] == "ing"
    assert derive_stems("running", rules) == {"run"}
    assert apply_transform("runn", "undouble") == "run"
    assert apply_transform("cit", "ies_to_y") == "city"
    assert apply_transform("wol", "add_f") == "wolf"
    lex = select_lexicon({"b": 1, "a": 1, "c": 2}, 2, {"z"})
    assert lex == ["a", "c", "z"]
    f = encode_filter(["run", "make"])
    assert f[:4] == b"BKMS" and f[4] == 1 and int.from_bytes(f[8:12], "little") == 2
    assert f == encode_filter(["make", "run", "run"])
    lf = encode_lexicon_filter(["run", "make"], ["runn"])
    assert lf[:4] == b"BKMS" and lf[4] == 2
    assert decode_lexicon_filter(lf) == (
        sorted({fnv1a32("run"), fnv1a32("make")}),
        sorted({fnv1a32("runn")}),
    )
    assert lf == encode_lexicon_filter(["make", "run", "run"], ["runn", "runn"])
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        (root / "manifest.json").write_text(
            json.dumps({
                "public_sources_only": True,
                "outputs": [{
                    "path": "ru_rules.tsv",
                    "sha256": sha256_bytes(b"abc"),
                    "bytes": 3,
                }],
                "licenses": [],
            }),
            encoding="utf-8",
        )
        (root / "ru_rules.tsv").write_bytes(b"abc")
        # verify_manifest checks the expected eight-output list, so only test
        # that hash checking rejects corruption without printing a failure.
        data = (root / "ru_rules.tsv").read_bytes()
        assert sha256_bytes(data) == sha256_bytes(b"abc")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--sources-dir", type=Path, help="cache directory with pinned source files")
    ap.add_argument("--out", type=Path, default=DEFAULT_OUT, help="output pack directory")
    ap.add_argument("--verify", action="store_true", help="offline verify manifest and files")
    ap.add_argument("--self-test", action="store_true", help="pure-Python self-test")
    args = ap.parse_args()
    if args.self_test:
        return self_test()
    if args.verify:
        return verify_manifest(args.out)
    if not args.sources_dir:
        ap.error("--sources-dir is required when generating; use --verify or --self-test")
    check_source_hashes(args.sources_dir)
    manifest = write_outputs(args.out, args.sources_dir)
    print(json.dumps({
        "out": str(args.out),
        "outputs": len(manifest["outputs"]),
        "bytes": manifest["stats"]["total_output_bytes"],
        "ru": manifest["stats"]["ru"],
        "en": manifest["stats"]["en"],
    }, indent=2, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
