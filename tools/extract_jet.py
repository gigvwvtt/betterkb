#!/usr/bin/env python3
"""Extract Fleksy FLsa `.jet` resource archives from the reference APK.

The `.jet` container is a plain (unencrypted) FLsa archive:

    header (16 bytes, little-endian):
        "FLsa" | u16 jet_major | u16 jet_minor
        | u32 toc_bytes | u32 payload_bytes
    info records: [u32 type][u32 len][len bytes] ... padded with 0xff to 4 bytes
        type 1 = table of contents: u32 count, count * [u32 size][NUL name]
        type 2/4/5 = hash strings, type 3 = language tag
    payload: concat of file slices, each entry aligned up to 4 bytes (0xff pad)

Usage: python tools/extract_jet.py [--apk PATH] [--root PATH]
"""

from __future__ import annotations

import argparse
import struct
import zipfile
from dataclasses import dataclass
from pathlib import Path


@dataclass
class JetArchive:
    major: int
    minor: int
    language: str
    payload_offset: int
    payload_size: int
    entries: list[tuple[str, int, int]]  # (name, size, offset)


def align4(n: int) -> int:
    return (n + 3) & ~3


def parse_jet(data: bytes) -> JetArchive:
    if len(data) < 16 or data[:4] != b"FLsa":
        raise ValueError("not an FLsa .jet archive")
    major, minor, toc_bytes, payload_bytes = struct.unpack_from("<HHII", data, 4)
    toc_end = 16 + toc_bytes
    if toc_end > len(data) or toc_end + payload_bytes > len(data):
        raise ValueError("truncated .jet archive")

    pos = 16
    language = ""
    raw_entries: list[tuple[str, int]] = []
    while pos + 8 <= toc_end:
        # Padding between records and payload is 0xff.
        if data[pos : pos + 8] == b"\xff" * 8:
            break
        rec_type, rec_len = struct.unpack_from("<II", data, pos)
        body_start = pos + 8
        body_end = body_start + rec_len
        if rec_type not in (1, 2, 3, 4, 5) or body_end > toc_end:
            break
        body = data[body_start:body_end]
        if rec_type == 1:
            if len(body) < 4:
                raise ValueError("short TOC record")
            count = struct.unpack_from("<I", body, 0)[0]
            p = 4
            for _ in range(count):
                if p + 4 > len(body):
                    raise ValueError("truncated TOC entry")
                size = struct.unpack_from("<I", body, p)[0]
                p += 4
                nul = body.find(b"\x00", p)
                if nul < 0:
                    raise ValueError("unterminated TOC name")
                name = body[p:nul].decode("utf-8")
                p = nul + 1
                raw_entries.append((name, size))
        elif rec_type == 3:
            language = body.rstrip(b"\x00").decode("utf-8")
        pos = body_end

    payload_offset = toc_end  # toc_bytes is already 4-byte aligned
    entries: list[tuple[str, int, int]] = []
    rel = 0
    for name, size in raw_entries:
        entries.append((name, size, payload_offset + rel))
        rel = align4(rel + size)
    return JetArchive(
        major=major,
        minor=minor,
        language=language,
        payload_offset=payload_offset,
        payload_size=payload_bytes,
        entries=entries,
    )


def extract_entry(data: bytes, archive: JetArchive, name: str) -> bytes:
    for entry_name, size, offset in archive.entries:
        if entry_name == name:
            return data[offset : offset + size]
    raise KeyError(name)


SELECTED_PREFIXES = (
    "engine/settings.json",
    "keyboards/",
    "swipe/main_char_dictionary.txt",
    "wordlists/wordlist-master-ASCII.dawg",
)


def selected(name: str) -> bool:
    if name == "engine/settings.json":
        return True
    if name.startswith("keyboards/") and name.endswith(".json"):
        return True
    if name == "swipe/main_char_dictionary.txt":
        return True
    if name == "wordlists/wordlist-master-ASCII.dawg":
        return True
    return False


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    repo = Path(__file__).resolve().parent.parent
    parser.add_argument("--apk", type=Path, default=repo / "Fleksy-11.2.1-3672-RU.apk")
    parser.add_argument("--root", type=Path, default=repo)
    args = parser.parse_args()

    out_root: Path = args.root
    jet_dir = out_root / "data" / "jet"
    jet_dir.mkdir(parents=True, exist_ok=True)

    with zipfile.ZipFile(args.apk) as apk:
        for lang in ("en-US", "ru-RU"):
            member = f"assets/encrypted/resourceArchive-{lang}.jet"
            raw = apk.read(member)
            (jet_dir / f"resourceArchive-{lang}.jet").write_bytes(raw)

            archive = parse_jet(raw)
            lang_dir = jet_dir / "extracted" / lang
            extracted = 0
            for name, _size, _offset in archive.entries:
                if not selected(name):
                    continue
                target = lang_dir / name
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(extract_entry(raw, archive, name))
                extracted += 1
            print(
                f"{lang}: jet {archive.major}.{archive.minor} lang={archive.language} "
                f"entries={len(archive.entries)} extracted={extracted}"
            )

            if lang == "en-US" and "context/nwpv3.idx" in [
                n for n, _, _ in archive.entries
            ]:
                (out_root / "data" / "en_nwpv3.idx").write_bytes(
                    extract_entry(raw, archive, "context/nwpv3.idx")
                )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
