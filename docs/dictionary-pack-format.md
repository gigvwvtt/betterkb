# BKD1 dictionary pack (v1)

BKD1 is the immutable binary dictionary pack derived from a public frequency
text file (`word<TAB>f`). The text file remains the authoring and fallback
source. A pack is deterministic for a given input text, generator code and
platform little-endian encoding, and loads through a flat read-only reader with
no text parsing or grid building.

## Files and commands

- `betterkb gen-dict-pack --lang ru|en --in FREQUENCY.txt --out PACK.bkdict`
  builds and writes one pack from a frequency text file.
- `pkg/kb/public_pack/generate.blood` (`betterkb gen-public-pack`) writes
  `data/public/ru_frequency.bkdict` and `data/public/en_frequency.bkdict`
  alongside the frequency text files and records them in
  `data/public/manifest.json`.
- The committed public packs are rebuilt from the checked-in
  `*_frequency.txt` files by the manual `Dictionary pack data`
  (`.github/workflows/dict-pack.yml`) workflow, which uploads the two packs as
  an artifact for review. That path preserves the checked-in zero-weight rows
  instead of regenerating them from upstream sources.
- `kb.dictionary.load_pack_file_checked(path, lang)` validates a pack and returns
  a `PackLoad` outcome. `load_file` and `load_file_with_alphabet` prefer a
  sibling `*.bkdict` when present and fall back to the text loader if the pack
  is missing, corrupt, truncated, unsupported or for another alphabet/language.
  Android `loading.blood` requests the pack explicitly and logs the result.

The public packs are staged on Android in `dict_ru`/`dict_en` groups next to the
text files.

## Header and sections

All integers are little-endian. The fixed header is 72 bytes, followed by a
19-entry section directory (12 bytes each: `u16 id`, `u16 reserved`,
`u32 offset`, `u32 length`, ids are 1-based in fixed section order), the
alphabet bytes, and the 19 contiguous payload sections.

| Offset | Size | Field |
|---:|---:|---|
| 0 | 4 | magic `BKD1` (`42 4B 44 31` hex) |
| 4 | 2 | version (`1`) |
| 6 | 2 | flags: `bit 0` `u8` weight LUT, `bit 1` order is id, `bit 2` eligible ids are a prefix |
| 8 | 4 | header length (bytes) |
| 12 | 4 | total file length (bytes) |
| 16 | 4 | base word count |
| 20 | 4 | eligible entry count |
| 24 | 8 | maximum frequency count (weight LUT) |
| 32 | 4 | maximum word byte length |
| 36 | 4 | alphabet byte length |
| 40 | 4 | alphabet offset |
| 44 | 4 | section directory offset (`72`) |
| 48 | 4 | section count (`19`) |
| 52 | 4 | language tag (`0` ru, `1` en) |
| 56 | 4 | hash slot count (power of two) |
| 60 | 4 | header CRC-32C |
| 64 | 4 | payload CRC-32C |
| 68 | 4 | reserved (`0`) |

Header CRC-32C covers bytes `0..60` and `64..header_len` (skipping the CRC
field itself). Payload CRC-32C covers `header_len..file_len` and is verified
over one slice of the owned flat buffer before any entry is exposed.

Sections in fixed order:

| Id | Section | Contents |
|---:|---|---|
| 1 | `META` | 8 bytes per entry when `bit 1` is set: `u32` code offset, `u32` packed meta (`len` bits 0..7, `points` bits 8..15, `text_len` bits 16..23, `weight` bits 24..31); otherwise 12 bytes per entry with a leading `u32` load-order id followed by code offset and packed meta |
| 2 | `WORDS` | Raw UTF-8 word bytes concatenated in load-order entry id order |
| 3 | `WORD_OFF` | `u32` byte offsets into `WORDS`, `word_count + 1` entries (first is `0`, last is `WORDS` length) |
| 4 | `CODES` | Alphabet code byte per word position (`u8` mode) |
| 5 | `MASK_PACK` | `u64` packed presence/repeat mask per entry |
| 6 | `MASK_HI` | Extra mask flag byte per entry (for 33-letter alphabets) |
| 7 | `HASH_TAG` | `u16` tag per hash slot (bits 48..63 of the open-addressed hash) |
| 8 | `HASH_ID` | `u32` `entry_id + 1` per hash slot (`0` empty) |
| 9 | `PREFIX2_OFF` | CSR offsets for two-letter prefix buckets |
| 10 | `PREFIX2_IDS` | `u32` entry ids for prefix buckets |
| 11 | `SPATIAL_OFF` | CSR offsets for first/last-letter buckets |
| 12 | `SPATIAL_IDS` | `u32` entry ids for first/last-letter buckets |
| 13 | `BY_FIRST_OFF` | CSR offsets for first-letter buckets |
| 14 | `BY_FIRST_IDS` | `u32` entry ids for first-letter buckets |
| 15 | `BY_LEN_OFF` | CSR offsets for eligible length buckets |
| 16 | `BY_LEN_IDS` | `u32` entry ids for eligible length buckets |
| 17 | `ELIGIBLE` | `u32` eligible entry ids in scan order when `bit 2` is clear; empty when `bit 2` is set (eligible ids are then `0..eligible_count - 1`) |
| 18 | `YO` | `u32` count, then sorted `u16 key_len`, key bytes, `u32 entry_id` |
| 19 | `SPELLINGS` | `u32` count, then sorted `u16 key_len`, key bytes, `u16 val_len`, value bytes |

The loader validates magic, version, flags, header/file lengths, language tag,
alphabet equality, directory identity/order/contiguity, section shape and
bucket offset monotonicity before consuming payload data. Invalid packs return a
stable status (`missing`, `io`, `bounds`, `bad_magic`, `unsupported_version`,
`unsupported_flags`, `bad_header_checksum`, `bad_checksum`, `malformed`,
`unsupported_language`, `unsupported_alphabet`) and load_file falls back to the
text loader.

Both metadata layouts and both eligible-id layouts are supported. Public RU
uses compact 8-byte `META` with a prefix eligible range (flags `7`); public EN
uses 12-byte `META` with a prefix eligible range (flags `5`). A pack with
skipped input lines, zero-weight rows in the middle, or a non-prefix eligible
set stores the 12-byte records and/or the explicit `ELIGIBLE` section and sets
the corresponding flag bits clear. Base zero-weight rows stay in the pack and
are marked rare (`weight == 0`) rather than dropped.

## Runtime behavior

- Base entry ids, load order, raw word bytes, metadata, frequencies, masks,
  codes, hash slots and CSR buckets come from the pack and are read through
  bounds-checked direct views. `entry_bytes` and `entry_text` return the
  pack-buffer slice directly without decoding; hot prefix, fuzzy, spatial and
  swipe scans read pack sections and metadata directly.
- User words, frequency overrides and spelling updates append to the existing
  heap overlay; base pack entries stay immutable. The base eligible entries come
  from the pack header/section, while `Dict.eligible_order` stores only user
  overlay additions. User removal/filtering and block/undo paths keep the same
  semantics as text-loaded dictionaries.
- `Dict.memory_bytes()` reports `packed`, `pack_bytes` and `mapped_bytes`
  separately from heap `total_bytes`. `Keyboard.memory_report()` exposes
  `dict_mapped_bytes`; the debug log `engine.memory` carries the same field.
- Logs: `src=dictionary ev=dict.pack.load` on a loaded pack (fields `lang`,
  `path`, `gate`, `result`, `version`, `words`, `meta_record_bytes`, `bytes`,
  `mapped`, `checksum_ok`, `elapsed_us`, `read_us`, `validate_us`, `crc_us`)
  and `src=dictionary ev=dict.pack.fallback` with `reason` and `result` when
  the text loader is used. `read_us` is the companion-file exists plus read
  time, `validate_us` is the in-buffer validation/parse time including payload
  CRC, and `crc_us` is the payload CRC subset. `meta_record_bytes` is `8` for
  compact metadata and `12` for explicit-order records.

## Mapping note

Blood 0.0.30 exposes `std.sys.Fs.mmap_ro_os` and `mmap_ro_fd` as linear
`std.ReadMap` handles. `std.MmapTableBacking` is a non-linear read-only view
built with `from_map`; it wraps the internal `std.rt.ReadView`, which is hidden
from `std.sig`, and exposes no public `close`, `slice` or `view_of`. Public
zero-copy access is linear only. Because `Dict` is shared and lends borrowed
`[u8]` and `str` slices, the v1 loader reads the pack once into an owned flat
buffer and serves reads through the same bounds-checked `pack_*` accessors.
`packed=true`, `mapped=false` and `mapped_bytes=0` make that explicit; pack
bytes are counted in `pack_bytes` and in heap `total_bytes`. The on-disk layout
is flat and section-addressed, so adopting mapping requires a view-owning or
copy-on-read accessor redesign, or a public non-linear handle; the format does
not need to change.
