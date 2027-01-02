# BKD1 and BKD2 dictionary packs

A dictionary pack is the immutable binary representation of a public frequency
text file (`word<TAB>f`). The text file remains the authoring and fallback
source. A pack is deterministic for a given input text, generator code and
platform little-endian encoding, and loads through a flat read-only reader with
no text parsing or grid building.

## User-provided local frequency override

Android settings also accept a user-supplied local frequency list for the active
language. This is a separate, self-provided feature outside support: the app
does not download, upload, bundle or host such files, and the repository ships
no third-party user lists.

- The accepted input is strict UTF-8 plain text up to 8 MiB with one entry per
  line: `word count` or `word<TAB>weight`, where `count` is an unsigned
  integer. Blank lines and lines starting with `#` are ignored; a leading BOM
  and CRLF line endings are accepted.
- RU accepts Cyrillic words with an internal hyphen; EN accepts Latin words.
  Words are limited to 32 characters, and a file containing words exclusively
  from the other language is rejected. Lines with a malformed word or count are
  rejected with the line number.
- ZIP archives and BKD binary packs are rejected with their own statuses; they
  are not parsed as text.
- On Android the validated file is written atomically to app-private storage as
  `engine-data/<lang>_frequency.user.txt` with a small
  `<lang>_frequency.user.meta` summary (language, word count, bytes, SHA-256).
  A stale companion `<lang>_frequency.user.bkdict` is removed so the user file
  loads through the text loader.
- `pkg/kb/keyboard/loading.blood` prefers `<lang>_frequency.user.txt` over the
  public `<lang>_frequency.txt` (and compatibility fallback name) when loading a
  language dictionary. Removing the override restores the public dictionary on
  the next engine load; the Android settings page reloads the engine and rolls
  back the stored file if reload fails. Public data staging only touches
  manifest-owned files and never overwrites the `.user.txt`/`.user.meta` files.
- Debug builds disable this import while the debug private data profile is
  active; the public profile is the supported target.
- Debug engine logs mark the source on existing dictionary events:
  `dict.pack.load` and `dict.pack.fallback` include `source="public|user"`,
  `init.open` includes `dict_source="public|user"`, and settings emits
  `ev=variant.final.private_pack.*` debug events without filenames or file
  contents.

BKD1 (version 1) stores raw `u32` CSR id columns and `u8` codes. BKD2
(version 2) keeps the same header, directory and entry semantics but stores the
four CSR id columns as delta/bit-packed 128-id blocks and can store `CODES` as
6-bit values when the alphabet has at most 63 letters. The committed public
packs keep raw `u8` `CODES` (flag bit 4 clear) because short-word swipe scans
are faster without per-candidate 6-bit decoding; public pack size remains
smaller than BKD1 thanks to the compressed id columns. Both versions load
through the same reader; BKD1 remains supported on disk.

## Files and commands

- `betterkb gen-dict-pack --lang ru|en --in FREQUENCY.txt --out PACK.bkdict
  [--format bkd2|bkd1] [--codes auto|6bit|u8]` builds and writes one pack from
  a frequency text file. The default is BKD2 with `--codes u8`, which keeps
  raw 8-bit codes for the public packs and swipe performance. `--codes auto` or
  `--codes 6bit` opts into 6-bit codes when the alphabet has at most 63 letters
  (otherwise raw 8-bit codes are used); `--format bkd1` writes the BKD1 layout.
  The generator prints `format=`, `ids_encoding=` and `codes_encoding=` in its
  summary.
- `pkg/kb/public_pack/generate.blood` (`betterkb gen-public-pack`) writes
  `data/public/ru_frequency.bkdict` and `data/public/en_frequency.bkdict`
  with `generate_pack_bytes_format(..., PACK_FORMAT_BKD2, false)`, i.e. BKD2
  raw `u8` codes, alongside the frequency text files and records them in
  `data/public/manifest.json`.
- The committed public packs are rebuilt from the checked-in
  `*_frequency.txt` files by the manual `Dictionary pack data`
  (`.github/workflows/dict-pack.yml`) workflow, which uploads the two packs as
  an artifact for review. That path preserves the checked-in zero-weight rows
  instead of regenerating them from upstream sources.
- `kb.dictionary.load_pack_file_checked(path, lang)` validates a pack and returns
  a `PackLoad` outcome. `load_file` and `load_file_with_alphabet` prefer a
  sibling `*.bkdict` when present, accept BKD2 or BKD1 by magic/version, and
  fall back to the text loader if the pack is missing, corrupt, truncated,
  unsupported or for another alphabet/language. Android `loading.blood`
  requests the pack explicitly and logs the result.
- `kb.dictionary.generate_pack_bytes` remains the BKD1 encoder for
  compatibility tests and older callers. `generate_pack_bytes_v2` is a BKD2
  convenience encoder with automatic 6-bit codes when eligible, and
  `generate_pack_bytes_format(lang, text, format, prefer_6bit)` exposes the
  format and code-width choice used by the CLI and public generator.

The public packs are staged on Android in `dict_ru`/`dict_en` groups next to the
text files.

## Header and sections

All integers are little-endian. The fixed header is 72 bytes, followed by a
19-entry section directory (12 bytes each: `u16 id`, `u16 reserved`,
`u32 offset`, `u32 length`, ids are 1-based in fixed section order), the
alphabet bytes, and the 19 contiguous payload sections.

| Offset | Size | Field |
|---:|---:|---|
| 0 | 4 | magic `BKD1` for v1 or `BKD2` for v2 |
| 4 | 2 | version (`1` for BKD1, `2` for BKD2) |
| 6 | 2 | flags: `bit 0` `u8` weight LUT, `bit 1` order is id, `bit 2` eligible ids are a prefix, `bit 3` BKD2 delta/bit-packed id columns, `bit 4` BKD2 6-bit `CODES` |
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

BKD1 accepts only flags bits 0..2 and requires none of the BKD2 bits. BKD2
accepts flags bits 0..4 and requires `bit 3`; `bit 4` is set only when the
alphabet has at most 63 letters. An unknown flag bit returns `unsupported_flags`.

Header CRC-32C covers bytes `0..60` and `64..header_len` (skipping the CRC
field itself). Payload CRC-32C covers `header_len..file_len` and is verified
over one slice of the owned flat buffer before any entry is exposed.

Sections in fixed order:

| Id | Section | Contents |
|---:|---|---|
| 1 | `META` | 8 bytes per entry when `bit 1` is set: `u32` code offset, `u32` packed meta (`len` bits 0..7, `points` bits 8..15, `text_len` bits 16..23, `weight` bits 24..31); otherwise 12 bytes per entry with a leading `u32` load-order id followed by code offset and packed meta |
| 2 | `WORDS` | Raw UTF-8 word bytes concatenated in load-order entry id order |
| 3 | `WORD_OFF` | `u32` byte offsets into `WORDS`, `word_count + 1` entries (first is `0`, last is `WORDS` length) |
| 4 | `CODES` | Alphabet code per word position: raw `u8` bytes in BKD1 and BKD2 without `bit 4`, or BKD2 6-bit layout with `bit 4` |
| 5 | `MASK_PACK` | `u64` packed presence/repeat mask per entry |
| 6 | `MASK_HI` | Extra mask flag byte per entry (for 33-letter alphabets) |
| 7 | `HASH_TAG` | `u16` tag per hash slot (bits 48..63 of the open-addressed hash) |
| 8 | `HASH_ID` | `u32` `entry_id + 1` per hash slot (`0` empty) |
| 9 | `PREFIX2_OFF` | CSR offsets for two-letter prefix buckets |
| 10 | `PREFIX2_IDS` | CSR entry ids for prefix buckets: BKD1 raw `u32`, BKD2 compressed id column |
| 11 | `SPATIAL_OFF` | CSR offsets for first/last-letter buckets |
| 12 | `SPATIAL_IDS` | CSR entry ids for first/last-letter buckets: BKD1 raw `u32`, BKD2 compressed id column |
| 13 | `BY_FIRST_OFF` | CSR offsets for first-letter buckets |
| 14 | `BY_FIRST_IDS` | CSR entry ids for first-letter buckets: BKD1 raw `u32`, BKD2 compressed id column |
| 15 | `BY_LEN_OFF` | CSR offsets for eligible length buckets |
| 16 | `BY_LEN_IDS` | CSR entry ids for eligible length buckets: BKD1 raw `u32`, BKD2 compressed id column |
| 17 | `ELIGIBLE` | `u32` eligible entry ids in scan order when `bit 2` is clear; empty when `bit 2` is set (eligible ids are then `0..eligible_count - 1`) |
| 18 | `YO` | `u32` count, then sorted `u16 key_len`, key bytes, `u32 entry_id` |
| 19 | `SPELLINGS` | `u32` count, then sorted `u16 key_len`, key bytes, `u16 val_len`, value bytes |

`META`, `WORDS`, `WORD_OFF`, masks, hash, `ELIGIBLE`, `YO` and `SPELLINGS`
are unchanged between BKD1 and BKD2. No `ё` normalization data is added or
removed by the format change.

### BKD2 compressed id columns

The four sections `PREFIX2_IDS`, `SPATIAL_IDS`, `BY_FIRST_IDS` and `BY_LEN_IDS`
use one deterministic block-checkpointed delta layout when `bit 3` is set:

- section header: `u32 id_count`, `u32 block_count`;
- `block_count + 1` `u32` block offsets relative to the section start, where
  `block_count = ceil(id_count / 128)`, the first offset is
  `8 + (block_count + 1) * 4` and the last offset equals the section length;
- each block stores `u32 first_id`, one `u8` zigzag gap width in `0..33`, then
  `ceil((count - 1) * width / 8)` bytes of LSB-first packed signed gaps for the
  remaining ids in that block, where `count` is 128 except for the last block.
  Gaps are `id[k] - id[k - 1]` encoded with zigzag
  (`2 * gap` for non-negative, `-2 * gap - 1` for negative). Width `0` stores no
  gap bytes and repeats `first_id`.

Offsets must be contiguous and exact, the first id and every decoded id must
stay below `word_count`, and each block's byte length must equal the exact
packed size. The loader rejects violating sections as `malformed`. Absolute
first ids per block preserve O(1) block seeking and bounded sequential decode;
hot base scan paths decode one 128-id block into a reusable fixed buffer, while
`pack_id_column_at` supports random access for exact entry lookup.

### BKD2 6-bit `CODES`

When `bit 4` is set, `CODES` starts with `u32 code_count` followed by
`ceil(code_count * 6 / 8)` bytes of LSB-first 6-bit codes. Code values are
`0..n_alpha-1`; value `63` is a sentinel that decodes to the raw `u8` invalid or
hyphen value `255`. The loader checks `code_count`, exact section length and
that every value is either below `n_alpha` or the sentinel. Without `bit 4`
the section is the raw `u8` code bytes as in BKD1. `META` code offsets and
lengths refer to decoded code indexes, so the same bounds check applies to both
encodings.

## Loader validation

The loader validates magic, matching version (1 with `BKD1`, 2 with `BKD2`),
flags, header/file lengths, language tag, alphabet equality, directory
identity/order/contiguity, section shape and bucket offset monotonicity before
consuming payload data. It then validates compressed id columns and 6-bit code
sections, checks that every metadata code range fits the decoded code count,
verifies the payload CRC and parses `YO`/`SPELLINGS`. Invalid packs return a
stable status (`missing`, `io`, `bounds`, `bad_magic`, `unsupported_version`,
`unsupported_flags`, `bad_header_checksum`, `bad_checksum`, `malformed`,
`unsupported_language`, `unsupported_alphabet`) and `load_file` falls back to
the text loader.

Both metadata layouts and both eligible-id layouts are supported. Public RU
uses compact 8-byte `META` with a prefix eligible range (BKD1 flags `7`, BKD2
flags `15` for the committed `u8` public pack or `31` with 6-bit codes);
public EN uses 12-byte `META` with a prefix eligible range (BKD1 flags `5`,
BKD2 flags `13` for the committed `u8` pack or `29` with 6-bit codes). A pack with
skipped input lines, zero-weight rows in the middle, or a non-prefix eligible
set stores the 12-byte records and/or the explicit `ELIGIBLE` section and sets
the corresponding flag bits clear. Base zero-weight rows stay in the pack and
are marked rare (`weight == 0`) rather than dropped.

## Runtime behavior

- Base entry ids, load order, raw word bytes, metadata, frequencies, masks,
  codes, hash slots and CSR buckets come from the pack and are read through
  bounds-checked direct views. Pack hash sections keep the original 16-bit tag
  plus 32-bit `entry_id + 1` layout (6 bytes per slot, 1,572,864 B for 262,144
  slots). The unpacked text-fallback `WordIndex` uses 32-bit runtime slots
  (26-bit id plus 6-bit tag, 4 bytes per slot, 1,048,576 B at the same
  capacity); its bytes appear as `index_bytes` in memory reports and the
  `dict.load` debug event. `entry_bytes` returns a borrowed byte slice
  from the pack buffer or user overlay without decoding. `entry_text` checks
  UTF-8 and returns an owned copied `str`, not a pack-buffer slice. Both
  require `id < entries_len()`. BKD2 decodes one 128-id block at
  a time in hot prefix, fuzzy, spatial and swipe scans; when flag bit 4 is set
  it decodes 6-bit codes on demand, while public packs with raw `u8` codes use
  the direct byte path. Random access through the compressed id columns decodes
  the block prefix.
- User words, frequency overrides and spelling updates append to the existing
  heap overlay; base pack entries stay immutable. The base eligible entries come
  from the pack header/section, while `Dict.eligible_order` stores only user
  overlay additions. User removal/filtering and block/undo paths keep the same
  semantics as text-loaded dictionaries.
- `Dict.memory_bytes()` reports `packed`, `pack_bytes`, `mapped_bytes`,
  `pack_version`, `pack_ids_bytes`, `pack_codes_bytes`, `pack_ids_delta`,
  `pack_codes_6bit`, `pack_ids_encoding` (`u32`/`delta128`) and
  `pack_codes_encoding` (`u8`/`u6`) separately from heap `total_bytes`.
  `Keyboard.memory_report()` exposes `dict_mapped_bytes`, `dict_pack_version`,
  `dict_pack_ids_bytes`, `dict_pack_codes_bytes`, `dict_pack_ids_encoding` and
  `dict_pack_codes_encoding`; the debug log `engine.memory` also carries
  `dict_heap_bytes`, `dict_pack_bytes`, `dict_pack_ids_bytes` and
  `dict_pack_codes_bytes`.
- Logs: `src=dictionary ev=dict.pack.load` on a loaded pack (fields `lang`,
  `path`, `source` (`public|user`), `gate`, `result`, `version`,
  `ids_encoding`, `codes_encoding`, `words`, `meta_record_bytes`, `bytes`,
  `ids_bytes`, `codes_bytes`, `mapped`, `checksum_ok`, `elapsed_us`, `read_us`,
  `validate_us`, `crc_us`) and `src=dictionary ev=dict.pack.fallback` with
  `source`, `reason` and `result` when the text loader is used. `read_us` is the companion-file exists plus read time,
  `validate_us` is the in-buffer validation/parse time including payload CRC,
  and `crc_us` is the payload CRC subset. `meta_record_bytes` is `8` for
  compact metadata and `12` for explicit-order records. `dict.load` adds
  `pack_version`, `pack_ids_encoding`, `pack_codes_encoding`, `pack_ids_bytes`,
  `pack_codes_bytes` and `heap_bytes`.

## Mapping note

Blood 0.0.30 exposes `std.sys.Fs.mmap_ro_os` and `mmap_ro_fd` as linear
`std.ReadMap` handles. `std.MmapTableBacking` is a non-linear read-only view
built with `from_map`; it wraps the internal `std.rt.ReadView`, which is hidden
from `std.sig`, and exposes no public read, `close`, `slice` or `view_of`
operation. `std.SharedReadMap` is a public safe read-only handle, but it is
linear as well and uses `MAP_SHARED` live-mapping semantics for files another
process may modify. Because `Dict` is shared and
returns borrowed `[u8]` slices while copying `str` text, the loader reads the
pack once into an owned flat buffer and serves reads through the same
bounds-checked `pack_*` accessors. `packed=true`, `mapped=false` and
`mapped_bytes=0` make that explicit; pack bytes are counted in `pack_bytes`
and in heap `total_bytes`. The on-disk layout is flat and section-addressed,
so adopting mapping requires a safe view-owning or copy-on-read accessor
redesign and non-linear ownership; the format does not need to change. The
ownership, accessor, and migration contract is recorded in
[decisions/0001-dictionary-pack-mapping-ownership.md](decisions/0001-dictionary-pack-mapping-ownership.md).
