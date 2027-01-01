# BKD1 dictionary pack (v1)

BKD1 is the immutable binary dictionary pack derived from a public frequency
text file (`word<TAB>f`). The text file remains the authoring and fallback
source. A pack is deterministic for a given input text, generator code and
platform little-endian encoding, and loads through a flat read-only reader with
no text parsing or grid building.

## Files and commands

- `betterkb gen-dict-pack --lang ru|en --in FREQUENCY.txt --out PACK.bkdict`
  builds and writes one pack.
- `pkg/kb/public_pack/generate.blood` (`betterkb gen-public-pack`) writes
  `data/public/ru_frequency.bkdict` and `data/public/en_frequency.bkdict`
  alongside the frequency text files and records them in
  `data/public/manifest.json`.
- Manual workflow `Dictionary pack data` rebuilds both packs from the checked-in
  frequency text and uploads them as an artifact for review.
- `kb.dictionary.load_pack_file_checked(path, lang)` validates a pack and returns
  a `PackLoad` outcome. `load_file` and `load_file_with_alphabet` prefer a
  sibling `*.bkdict` when present and fall back to the text loader if the pack
  is missing, corrupt, truncated, unsupported or for another alphabet/language.
  Android `loading.blood` requests the pack explicitly and logs the result.

The public packs are staged on Android in `dict_ru`/`dict_en` groups next to the
text files.

## Header and sections

All integers are little-endian. The fixed header is 72 bytes, followed by a
20-entry section directory (12 bytes each: `u16 id`, `u16 reserved`,
`u32 offset`, `u32 length`, ids are 1-based in fixed section order), the
alphabet bytes, and the 20 contiguous payload sections.

| Offset | Size | Field |
|---:|---:|---|
| 0 | 4 | magic `BKD1` (`66 75 68 49`) |
| 4 | 2 | version (`1`) |
| 6 | 2 | flags (`bit 0`: `u8` weight LUT supported) |
| 8 | 4 | header length (bytes) |
| 12 | 4 | total file length (bytes) |
| 16 | 4 | base word count |
| 20 | 4 | front-coded block count |
| 24 | 8 | maximum frequency count (weight LUT) |
| 32 | 4 | maximum word byte length |
| 36 | 4 | alphabet byte length |
| 40 | 4 | alphabet offset |
| 44 | 4 | section directory offset (`72`) |
| 48 | 4 | section count (`20`) |
| 52 | 4 | language tag (`0` ru, `1` en) |
| 56 | 4 | hash slot count (power of two) |
| 60 | 4 | header CRC-32C |
| 64 | 4 | payload CRC-32C |
| 68 | 4 | reserved (`0`) |

Header CRC-32C covers bytes `0..60` and `64..header_len` (skipping the CRC
field itself). Payload CRC-32C covers `header_len..file_len` and is verified in
4 KiB chunks before any entry is exposed.

Sections in fixed order:

| Id | Section | Contents |
|---:|---|---|
| 1 | `META` | 12 bytes per entry: `u32` load-order id, `u32` code offset, `u32` packed meta (`len` bits 0..7, `points` bits 8..15, `text_len` bits 16..23, `weight` bits 24..31) |
| 2 | `WORDS` | Front-coded sorted lexical word blocks: 32 words per block, each word `u8 prefix_len`, `u8 suffix_len`, suffix bytes |
| 3 | `BLOCK_OFF` | `u32` byte offset per block plus final end offset |
| 4 | `WORD_REF` | `u32` lexical index per load-order entry id |
| 5 | `CODES` | Alphabet code byte per word position (`u8` mode) |
| 6 | `MASK_PACK` | `u64` packed presence/repeat mask per entry |
| 7 | `MASK_HI` | Extra mask flag byte per entry (for 33-letter alphabets) |
| 8 | `HASH_TAG` | `u16` tag per hash slot (bits 48..63 of the open-addressed hash) |
| 9 | `HASH_ID` | `u32` `entry_id + 1` per hash slot (`0` empty) |
| 10 | `PREFIX2_OFF` | CSR offsets for two-letter prefix buckets |
| 11 | `PREFIX2_IDS` | `u32` entry ids for prefix buckets |
| 12 | `SPATIAL_OFF` | CSR offsets for first/last-letter buckets |
| 13 | `SPATIAL_IDS` | `u32` entry ids for first/last-letter buckets |
| 14 | `BY_FIRST_OFF` | CSR offsets for first-letter buckets |
| 15 | `BY_FIRST_IDS` | `u32` entry ids for first-letter buckets |
| 16 | `BY_LEN_OFF` | CSR offsets for eligible length buckets |
| 17 | `BY_LEN_IDS` | `u32` entry ids for eligible length buckets |
| 18 | `ELIGIBLE` | `u32` eligible entry ids in scan order |
| 19 | `YO` | `u32` count, then sorted `u16 key_len`, key bytes, `u32 entry_id` |
| 20 | `SPELLINGS` | `u32` count, then sorted `u16 key_len`, key bytes, `u16 val_len`, value bytes |

The loader validates magic, version, flags, header/file lengths, language tag,
alphabet equality, directory identity/order/contiguity, section shape and
bucket offset monotonicity before consuming payload data. Invalid packs return a
stable status (`missing`, `io`, `bounds`, `bad_magic`, `unsupported_version`,
`unsupported_flags`, `bad_header_checksum`, `bad_checksum`, `malformed`,
`unsupported_language`, `unsupported_alphabet`) and load_file falls back to the
text loader.

## Runtime behavior

- Base entry ids, load order, text, metadata, frequencies, masks, codes, hash
  slots and CSR buckets come from the pack and decode on demand.
- User words, frequency overrides and spelling updates append to the existing
  heap overlay; base pack entries stay immutable. User removal/filtering and
  block/undo paths keep the same semantics as text-loaded dictionaries.
- `Dict.memory_bytes()` reports `packed`, `pack_bytes` and `mapped_bytes`
  separately from heap `total_bytes`. `Keyboard.memory_report()` exposes
  `dict_mapped_bytes`; the debug log `engine.memory` carries the same field.
- Logs: `src=dictionary ev=dict.pack.load` on a loaded pack (fields `lang`,
  `path`, `gate`, `result`, `version`, `words`, `blocks`, `bytes`, `mapped`,
  `checksum_ok`, `elapsed_us`) and `src=dictionary ev=dict.pack.fallback` with
  `reason` and `result` when the text loader is used.

## Mapping note

Blood 0.0.30 exposes `std.sys.Fs.mmap_ro_os` as a linear `std.ReadMap` and
`std.MmapTableBacking` as a non-linear read-only view without a public close
operation; `Dict` is a non-linear value shared across the keyboard engine. The
v1 loader therefore reads the pack once into an owned flat buffer and serves all
reads through the same bounds-checked `pack_*` accessors. `packed=true`,
`mapped=false` and `mapped_bytes=0` make that explicit; pack bytes are counted
in `pack_bytes` and in heap `total_bytes`. The on-disk layout is already flat
and section-addressed so a future public non-linear mapping handle can replace
the buffer without changing the format or the accessors.
