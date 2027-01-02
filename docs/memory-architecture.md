# Keyboard memory model and corpus generator budget

This document records the retained-memory model for dictionaries and Q6 context
models, the reductions implemented on `perf/memory-audit` and
`perf/dict-compact-layout`, and the remaining storage and streaming-generator
plan for larger corpora such as a 34-45M token mid-size slice or a 246-347M token
full corpus.

## Measured starting point

The Android `dumpsys meminfo` capture at `a764f0f` reported:

- PSS 131,334 KB, Native Heap PSS 73,524 KB.
- RU dictionary about 55-56 MB, RU Q6 model about 17.9 MB, together about
  73.5 MB. This matches the Native Heap PSS almost exactly.
- Pre-CSR `e66bb07` reported PSS 244,392 KB and Native Heap PSS 145,134 KB.
  Its debug log showed RU to EN to RU switches without a trim, leaving both
  dictionaries and both Q6 models resident.

The dictionary and Q6 models are the dominant engine cost. Editor state,
morphology (about 0.4 MB), emoji (lazy) and Java/Dalvik/debug JIT baselines are
smaller or separate.

## Dictionary representation audit

The pre-change `Dict` stored one `Entry` of 128 bytes per word. Each entry
contained a 24-byte `str` owner plus `len`, `order`, `first`, `last`, masks,
`code_off` and `points` as 64-bit fields. RU has 219,518 entries and EN has
154,733 entries in `data/public`. Additional storage duplicated or amplified
the per-word cost:

| Structure | Problem |
|---|---|
| `Vec<Entry>` at 128 B/entry | 28.1 MB RU and 19.8 MB EN just for fixed entry fields |
| Per-word `str` owners | 24 B owner plus heap bytes above 23 B; RU 40,868 such words for 1.11 MB |
| `buckets`, `by_first`, `by_prefix2`, `by_len` | four `Vec<Vec<u64>>` grids; RU entry ids alone cost 7.9 MB |
| Empty bucket reserve | `reserve_load_buckets` reserved an equal per-bucket share for all 1,089 RU two-letter buckets, wasting space on skewed buckets |
| `WordIndex` | 75% load forced 524,288 slots (4.19 MB) for 219,518 RU entries |
| Duplicate maps | `spellings`, `yo_aliases`, `yo_forms` and `user_base` each hold owned string keys; `codes` duplicate alphabet ids |
| Eager both-language load | `load` keeps RU and EN dictionaries resident until explicit trim |
| Q6 CSR growth | `words`/`costs` grew geometrically from empty instead of reserving the exact row totals |
| Q6 language switch | switching language kept both Q6 models until trim |

Surface text is small compared with the fixed per-entry structures. RU raw
UTF-8 word bytes are 3,926,016 B (17.9 B average, 3.93 MB) and EN raw word bytes
are 1,337,552 B (8.6 B average, 1.34 MB). The old parsed RU dictionary was about
14x the raw word payload; EN was about 27x. This is a representation and
generation/store-format problem, not primarily a tokenizer or UI problem.

## Reductions implemented on `perf/memory-audit` (PR #114)

These changes preserve eval metrics, golden snapshots, autocorrect/swipe/spatial
results and public data hashes.

### Packed entries and smaller bucket ids

`Entry` is packed to 72 bytes: the 24-byte inline `str`, `cost`, `mask`,
`rep_mask`, `count`, 32-bit `order` and `code_off`, then `i8` first/last, `u8`
length/points/mask count and booleans. Public alphabets have at most 33 letters,
so first/last fit `i8` and word length, point count and mask popcount fit `u8`.

Bucket grids store `u32` entry ids instead of `u64`. Equal per-bucket reserve
was removed because public bucket frequencies are skewed; growth tracks actual
bucket population. `by_len` is extended as words are loaded.

### Word index load and exact CSR reserves

`WordIndex` now uses the same 75% to 87.5% load switch as `std.Map` at 262,144
slots. RU fits in 262,144 slots instead of 524,288, saving about 2.1 MB. The
first 131,072-slot range keeps 75% load to avoid long probes on small indexes.

BKLM v1 and v2 decoders pre-scan row counts and reserve exact `words` and
`costs` vector capacities before decoding. The pre-scan is bounded by the
section byte limits and rejects malformed counts before allocating. Q6 decode
output, scoring and file format are unchanged.

### Active-language residency

Successful `switch_language` now unloads the previous language immediately. It
keeps user dictionary entries in an empty placeholder and keeps learned
next-word pairs in place, then clears the inactive next-word model, Q6 model and
Q6 checked flag. Failed switches still leave the previous language untouched.
`trim_memory` keeps its existing active-language behavior and also releases the
emoji index.

### Startup staging, Q6 deferral and allocator trim

- Android startup stages only `core`, `morphology` and the active dictionary
  before `bkb_open`; active-language Q6 staging (`trigger=startup_q6`) and
  model parsing run on a background warmup after the handle opens and startup
  preferences apply. State import uses `ensure_language_lazy` (dictionary and
  next-word only). Language switches and enabling `context_model` still load
  Q6 synchronously so their behavior is unchanged.
- JNI `nativeTrimMemory` and `nativeClose` call `trim_native_heap` after
  `bkb_trim_memory` / `bkb_close`, returning freed allocator pages to the OS.
  `betterkb_jni.c` branches on platform: `__ANDROID__` calls
  `mallopt(M_PURGE, 0)`, and `__GLIBC__` (desktop glibc) calls
  `malloc_trim(0)`. `std.mem.trim_heap()` is a separate glibc/macOS/Windows
  runtime helper with no Android `mallopt` branch, so it does not replace the
  JNI path. Active-language retention, user words, learned pairs and
  `state.txt` are unchanged.
- Debug diagnostics: `ev=data.stage` includes `manifest_ms`, `state_ms`,
  `copy_ms` and `marker_ms`; `EngineHolder open` includes
  `profile_ms`/`hints_ms`/`stage_ms`/`engine_ms`; engine init splits
  `engine.init_library_ms`/`engine.init_library_wait_ms` and
  `engine.init_q6_ms`; trim emits `engine trim active=<lang> ms=<n>` with
  `engine.trim_ms`. All are debug-only and bounded.

### Source-image Q6 runtime storage

BKLM v1/v2 files and their hashes stay unchanged. The runtime validates each
section in place and retains the file image as one `Vec<u8>`; compact indexes
locate vocabulary, unigram, bigram and trigram data inside it. The source
bytes are not copied into expanded `Vec<str>` words or `u32`/`u64`/`u16` CSR
tables.

- source image: `CompactModel.source` holds the validated header, directory and
  all sections. `RuntimeModel` remains cloneable because it owns this buffer;
  `source_bytes` reports its capacity and counts in `total_bytes`.
- vocabulary: `CompactVocab { data_off, data_len, restarts: Vec<u32> }` points
  into the front-coded source range; words decode on demand through restart
  blocks into a fixed stack buffer.
- unigrams: v2 reads the 2-byte cost/backoff entries and packed 2-bit flags
  directly from the source image; v1 keeps compact `u16` cost, `u8` backoff and
  `u8` flag arrays because its cost is a varint.
- score tables: one flat `Vec<f64>` built once after validation holds the
  predecoded unigram/row cost and q8 weight tables plus the small v3 class
  probability tables (5,136 values = 41,088 B for v3; 768 values = 6,144 B for
  v2; weight-only 256 values = 2,048 B for v1). v1 arbitrary q16 costs stay on
  the exact fallback; the table is reported as `table_bytes`.
- bigram rows: sorted width-aware contexts and one `u32` source offset per row
  plus the section end; entries are parsed on demand from the source image.
  v1 row offsets point at the row header (context delta and count are skipped
  when entering a row); v2 entries are contiguous because contexts live in the
  bitmap and counts in the packed stream. Row entry arrays are not copied.
- trigram rows: row/entry counts, a source offset checkpoint every 16 rows and
  the previous `w1`/`w2` context per checkpoint for delta/tag decoding.
  Lookups binary-search checkpoint first keys and scan at most one 16-row block
  in the source image; v2 counts and backoffs are read from source ranges and
  entries are parsed on demand. Row arrays are not copied.
- ids: `u16` when total ids including specials fit in 65,535, `u32` fallback
  for larger private models; only the active context/checkpoint vectors are
  allocated.
- metadata and top 64 unigram ids stay bounded; a small cache holds the
  decoded words for those 64 ids (counted in `top_unigram_bytes`, a few KB
  estimate).

The loader still reads the file once and verifies the full payload CRC before
validating sections; validation builds only indexes and then attaches the
source image. The payload CRC uses `std.hash.crc32`. Load is per language per
session and `q6_load_ru`/`q6_load_en` measure the cost plus `q6_*_bytes`
retained breakdown. CI bench run `53245247564` (`suite=engine`, `repeats=7`,
`warmup=1`, `compare_ref=5c083c5`) measured the committed BKLM v3 models:

| Component | RU retained (v3) | EN retained (v3) |
|---|---:|---:|
| Source image capacity | 6,077,980 B | 3,562,360 B |
| Vocabulary restarts | 12,500 B | 12,500 B |
| Unigram arrays (v1 only) | 0 B | 0 B |
| Bigram contexts and offsets | 300,016 B | 276,472 B |
| Trigram checkpoints and counts | 255,664 B | 135,504 B |
| Class suffix rules | 4,160 B | 1,000 B |
| Metadata | 3,294 B | 3,294 B |
| Predecoded score tables (`table_bytes`) | 41,088 B | 41,088 B |
| Top ids and decoded-word cache | 2,304 B | 2,304 B |
| Total retained | 6,697,006 B (6.70 MB) | 4,034,522 B (4.03 MB) |
| Previous v2/v1 total (run `53190058931`) | 6,620,943 B (6.62 MB) | 5,089,813 B (5.09 MB) |
| Previous compact-array total | about 8.7 MB | about 5.9 MB |
| Expanded CSR total | about 17.9 MB | about 9.8 MB |

The source image capacity is one byte above the file length because `Fs.read`
grows its buffer with `read_to_end`; the committed file sizes are 6,077,979 B
and 3,562,359 B. Index, rule and score-table metadata is 619,026 B for RU and
472,162 B for EN; the rest is the validated file image. v1 still keeps explicit
unigram arrays when older models are loaded.

### Capacity-model estimate (after PR #114)

Using `data/public` counts, 72-byte entries, `u32` bucket ids without equal
bucket reserve, the 262,144-slot index and Q6 exact reserves gives this
estimate for the previous PR:

| Component | RU estimated | EN estimated |
|---|---:|---:|
| Entries | 15.81 MB | 11.14 MB |
| Entry string heap | 1.11 MB | 0.00 MB |
| Code bytes | 3.95 MB | 2.79 MB |
| Word index | 2.10 MB | 2.10 MB |
| Bucket grids | 5.05 MB | 3.76 MB |
| Eligible order | 0.88 MB | 0.62 MB |
| Maps and other | 0.55 MB | 0.01 MB |
| Total dictionary | 29.44 MB | 20.41 MB |
| Old total dictionary | about 55-56 MB | about 36 MB |

## Compact dictionary layout on `perf/dict-compact-layout`

The runtime dictionary now keeps the same public API and result order while
changing how base entries, words, alphabet codes, frequencies and index grids
are retained. No Android assets, Gradle tasks, `EngineData` paths, settings UI
or text-file data format changed; the device path still loads the existing
frequency text files.

### Compact storage and load path

- **Shared lexicon arena.** `Dict.text_bytes` stores each lowercase word once;
  `Entry` keeps `text_off: u32` and `text_len: u8` instead of an owned `str`.
  Lookup compares arena slices directly and only copies a word when a candidate
  result or user-facing command needs an owned string.
- **20-byte packed entries.** `Entry` is three `u32` fields (`text_off`,
  `code_off`, `order`) plus small scalars (`first`, `last`, `len`, `points`,
  `weight`, `text_len`, `rare`, `user`). `cost`, `count`, presence masks,
  repeat masks and mask popcount are no longer stored per entry.
- **Frequency compacting.** Tab-separated public files store a `u8` weight per
  word and use a 256-entry count/cost lookup table built from the same
  `public_weight_count` and `cost_for` formulas, preserving exact counts and
  costs. Space-separated or mixed files fall back to raw count/cost side arrays.
  User entries appended to a weight-LUT dictionary keep their own tiny raw
  arrays; frequency mutation/override calls materialize raw arrays only when
  needed.
- **Narrow alphabet codes.** Normal alphabets up to 254 letters store codes in
  `Vec<u8>` with sentinel 255. Larger custom alphabets use `Vec<u16>` with
  sentinel 65535, and `*` wildcard dictionaries keep no code array. The 49
  language loader and wildcard behavior are unchanged.
- **Flat CSR grids.** `buckets`, `by_first`, `by_prefix2` and `by_len` are
  four `(offsets, ids)` CSR pairs built once after load from entry fields, in
  load order. Mutable user entries live in small `Map<u32, Vec<u32>>` overlays
  combined by the `*_len`/`*_at` accessors, so base grids are never rebuilt.
  `by_len` keeps its eligible-only semantics; `eligible_order` still drives the
  bounded fuzzy scan cutoff.
- **Single `ё` map.** Folded `ё` lookup aliases and display forms share one
  `yo_forms` map; the duplicate `yo_aliases` map is gone. The loader scans only
  entries containing `ё` before folding, avoiding per-word string allocation for
  the other ~214k Russian entries.
- **Packed masks and derivation fallback.** Alphabets up to 33 letters store
  presence/repeat masks as one packed 64-bit pair plus one flag byte per entry
  (9 bytes; `mask_bytes` in reports); larger custom alphabets and wildcard `*`
  dictionaries derive masks from codes/text on demand. `entry_mask` and
  `entry_masks` unpack the pair; `entry_mask_count` is a popcount over the
  presence mask.
- **Fewer load allocations.** The fast RU/EN script loader appends words, codes
  and packed masks directly into pre-sized vectors and builds CSR grids in
  integer passes instead of thousands of per-bucket vectors. Weight mode is
  detected from the first countable line and the word arena reserve is bounded
  from the input length; mixed files switch to raw counts when a later line is
  space-separated.

### Module layout

The dictionary code stays split by responsibility under
`pkg/kb/dictionary/`:

| Module | Responsibility |
|---|---|
| `dictionary.blood` | Public types, cost constants, construction, lookup/yo/user operations |
| `storage.blood` | Arena accessors, frequency lookup/override, code accessors, derived masks |
| `indexes.blood` | Flat CSR grid access, user overlays, CSR builder |
| `memory.blood` | `DictMemory` component estimates |
| `word_index.blood` | Open-addressed exact hash index (compact 32-bit slots) |
| `parse.blood` | Frequency line parsing and public-weight formulas |
| `load_store.blood` | Input scan, weight LUT, entry append and user-grid hooks |
| `load_lines.blood` | Fast RU/EN script lines and generic single-line loader |
| `dictionary_load.blood` | `load_text`/`load_file` orchestration and `ё` table build |
| `dictionary_suggest.blood` | Prefix/fuzzy suggestions and ranking helpers |
| `edit_distance.blood` | Bounded Damerau/OSA edit distance |
| `yo_display.blood`, `blocked.blood`, `learn_guard.blood`, `transfer.blood` | Display restoration, blocking, guards, user export/import |

### Capacity-model estimate (compact layout)

Using the loaded public entries (RU 219,518; EN 125,933 valid alphabet
entries from the 154,733 public rows, unchanged from the text loader), 20-byte
entries, shared word bytes, `u8` codes, packed 9-byte masks, flat CSR grids and
the 262,144-slot index gives this retained breakdown from CI bench run
`53175108065` on commit `a7afbfc` (and the same fields from `betterkb memory`):

| Component | RU retained | EN retained |
|---|---:|---:|
| Entries | 4.39 MB | 3.09 MB |
| Shared lexicon arena (capacity) | 4.02 MB | 1.30 MB |
| Code bytes | 1.98 MB | 1.39 MB |
| Packed masks | 1.98 MB | 1.39 MB |
| Word index | 2.10 MB | 2.10 MB |
| Flat CSR buckets | 3.52 MB | 2.02 MB |
| Eligible order | 0.88 MB | 0.62 MB |
| Maps, frequency and other | 0.25 MB | 0.02 MB |
| Total dictionary | 19.11 MB | 11.93 MB |
| Previous PR #114 total | 29.44 MB | 20.41 MB |

The public runtime loads BKD2 packs: each 262,144-slot pack hash table is
1,572,864 B (2-byte tag + 4-byte id per slot) inside the pack buffer. The
text-fallback `WordIndex` now stores 32-bit slots (26-bit `entry_id + 1` plus a
6-bit hash tag), 1,048,576 B for both RU and EN at the same 262,144-slot
capacity instead of 2,097,152 B. CI bench run `53270271123` (`suite=engine`,
`repeats=7`, `warmup=1`, `compare_ref=a73c374`) measured `dict_index_bytes`
2,097,152 -> 1,048,576 and `dict_total_bytes` RU 19,111,197 -> 18,062,621,
EN 11,930,260 -> 10,881,684 in the explicit text-load scenarios; lookup
latency stayed inside runner noise (`trend.json status=ok`, 0 failures, see
[benchmarks.md](benchmarks.md#compact-32-bit-word-index-slots-engine-bench)).
Public packs and their hash sections are unchanged; shrinking the pack hash
sections needs a pack format change and regenerated public packs.

## Retained-memory report and logs

`kb.keyboard.Keyboard.memory_report` returns `KeyboardMemory`. It counts:

- dictionary vector capacities by field: packed entries, shared lexicon word
  bytes, code bytes, packed/derived masks, word index, flat CSR bucket
  offsets/ids plus user overlays, eligible order, exception maps, frequency
  tables and other vectors;
- Q6 retained source image capacity (`source_bytes`), vocabulary restarts,
  v1 compact unigram arrays (v2 costs/flags live in the source image),
  width-aware bigram contexts and row offsets, trigram block checkpoints and
  counts, class rules, predecoded score tables (`table_bytes`), metadata and
  top-unigram capacities plus string heap bytes;
- process RSS and cumulative heap allocation counters.

`betterkb memory [ru|en]` loads the lazy active-language engine, attempts the
active Q6 model, prints the report and exits. `betterkb bench` reports
`allocs`, `heap_bytes` and `rss_bytes` for `dictionary_load_ru`,
`dictionary_load_en`, `q6_load_ru`, `q6_load_en` and the bounded generator
scenario `gen_ngrams_slice`.

Debug logs add stable bounded events without release output:

| Event | Fields |
|---|---|
| `src=dictionary ev=dict.load` | `lang`, `gate=load`, `result=loaded`, `freq_mode=weight_u8_lut|raw_counts`, `code_mode=u8|u16|none`, `pack_version`, `pack_ids_encoding`, `pack_codes_encoding`, `pack_ids_bytes`, `pack_codes_bytes`, entries, entry/word/code/mask/index/bucket/eligible/map/freq/other/total bytes, `packed`, `pack_bytes`, `mapped_bytes`, `heap_bytes`, `allocs_delta`, `heap_bytes_delta`, `elapsed_us` |
| `src=dictionary ev=dict.pack.load` | `lang`, `path`, `gate=pack`, `result=loaded`, `version`, `ids_encoding`, `codes_encoding`, `words`, `meta_record_bytes`, `bytes`, `ids_bytes`, `codes_bytes`, `mapped`, `checksum_ok`, `elapsed_us`, `read_us`, `validate_us`, `crc_us` |
| `src=dictionary ev=dict.pack.fallback` | `lang`, `path`, `gate=pack`, `reason`, `result` |
| `src=loading ev=resource.load_failed` | `resource`, `lang`, `reason=io|malformed` |
| `src=context_lm ev=q6.load` | existing fields plus `retained_bytes`, `source_bytes`, component bytes including `class_bytes`/`table_bytes`, `id_width`, `cost_width`, `vocab_restarts` |
| `src=memory ev=language.unload` | `gate=switch|trim`, `lang`, loaded flags, `dict_bytes`, `q6_bytes` |
| `src=memory ev=memory.trim` | `gate=trim`, `emoji_released` when the index was loaded |
| `src=memory ev=engine.memory` | `gate=cli|switch|trim`, active language, loaded flags, `dict_bytes`, `dict_heap_bytes`, `dict_mapped_bytes`, `dict_pack_bytes`, `dict_pack_ids_bytes`, `dict_pack_codes_bytes`, `q6_bytes`, `model_bytes`, `rss_bytes`, `heap_allocs`, `heap_bytes` |

Metric keys: `dictionary.retained_bytes`, `dictionary.load_ns`,
`context_lm.model_bytes`, `context_lm.retained_bytes`,
`context_lm.source_bytes`, `context_lm.class_bytes`,
`context_lm.table_bytes` and `context_lm.load_ns`.

## Compact storage and generation plan for large-corpus scale

The current runtime and generator are safe to use now, but larger corpora need
a storage format and generator redesign before ingesting a 34-45M token slice or
a 246-347M token full corpus.

### Runtime storage plan

1. **Implemented:** shared byte arena, 20-byte entries, `u8`/`u16` code
   fallback, flat CSR grids with user overlays, shared `ё` table, and compact
   frequency LUT/raw fallback. The text loader and public data hashes are
   unchanged.
2. **Next stage:** generate cache-friendly dictionary bytes directly from the
   public pack generator, with a format version and checksum, and switch Android
   assets/`EngineData` to staged packs with text fallback. Add parity tests over
   the arena/CSR layout and update public manifest/hash verification in that PR.
3. **Later:** consider a minimal perfect hash or trie/FST lookup and removing
   the separate `eligible_order`/mask computation if CI benches show a win.
   The compact 32-bit text `WordIndex` experiment (CI bench run `53270271123`)
   halved text-fallback index memory to 1,048,576 B; shrinking the 1,572,864 B
   pack hash sections requires a pack-format version and regenerated public
   packs. For Q6, keep the existing BKLM binary sections and consider loading
   immutable CSR sections directly from the file mapping in a later format
   version; exact reserves avoid geometric slack meanwhile.

### Corpus generator memory audit

`betterkb gen-ngrams` already streams input line by line in two passes and never
holds the full corpus. Memory scales with generator caps, not token count:

- Pass 1 stores candidates in `Map<str, u64>` capped at `max_vocab_candidates`
  (auto `max(100k, vocab*8)`). Current Tatoeba defaults cap 400k candidates.
  Estimated live map including string owners is about 17 MB.
- Pass 2 stores `Map<u64, u64>` for bigrams and trigrams, capped at
  `max(250k, vocab*top_bigram*4)` and `max(500k, vocab*top_trigram*8)`.
  Current Tatoeba caps of 1.2M bigrams and 1.6M trigrams cost roughly 34.5 MB
  and 42.5 MB live.
- Pruning calls `entries()` to copy a sortable vector before clearing and
  refilling the map. With full caps that copy can add roughly 16 B per entry,
  about 45 MB across both n-gram maps, and peak sorting memory lands near
  180-200 MB before final row building and encoding.
- Row building copies maps into `hits` (24 B per entry) and then fills CSR
  vectors. Current caps make that another tens of MB. Larger vocab or caps scale
  this linearly: a 100k vocab automatic cap set estimates about 188 MB for live
  maps and over 360 MB with prune copies before row construction.

A 34-45M token mid-size slice does not explode the generator by itself because
the input is streamed, but repeated pruning and larger requested vocabulary or
cap settings do. A full 246-347M token corpus must never be materialized as an
in-memory token list or as one giant map. An in-memory compact token array alone
would be 0.25-1.4 GB plus context and counting state.

### Streaming and partitioned generator plan

The target generator keeps deterministic caps and byte-identical output for the
current configuration:

1. Pass 1 external sort or byte-partition the canonical token stream into
   bounded shards, count each shard in memory, and merge shard top candidates
   with the same count-descending, byte-order-ascending comparator. Avoid one
   400k-entry string map for large corpora.
2. Pass 2 partition n-gram keys by high context bits or a hash prefix into
   temporary binary files of fixed-width `(key, count)` records; aggregate each
   partition in memory and run k-way merge by context and continuation id. Cap
   each partition by a configured RSS budget. Recompute row backoff denominators
   from the merged full-partition counts before top-K truncation so probabilities
   stay identical.
3. Keep files sorted in chunks with deterministic record ordering and reuse the
   same comparator as the current maps. Add equivalence tests that compare
   streamed/partitioned output bytes against the current generator on synthetic
   corpora at tiny caps, and golden snapshots for current public Q6 configs.
4. Keep the `--max-rss-mb` guard as a hard build failure in both the in-memory
   and future partitioned paths. Recommended large-corpus workflow values are a
   1024-1536 MB guard for 50k-100k vocab experiments and a separate low-cap
   profiling run before raising caps.

### Guard and benchmark added now

`gen-ngrams` accepts `--max-rss-mb N` (`0` disables). The guard checks process
RSS at pass boundaries, every 256 input lines, before and after candidate or
count pruning, inside row construction at bounded row intervals, and around
encoding. Exceeding the limit fails with the existing malformed-size path and
the CLI reports `--max-rss-mb` in the error. `GenerateSummary.peak_rss_bytes` is
printed by the CLI report and does not change model bytes or metadata.

`betterkb bench` now includes `gen_ngrams_slice`: 512 synthetic Russian lines
with 1,024 vocab and 4,096 bigram/trigram caps, reporting `allocs`,
`heap_bytes` and `rss_bytes` through `tools/bench_engine.py`. The harness treats
the scenario as optional for older baseline binaries and publishes it in the
manual `bench.yml` memory table.

## CI bench evidence

Manual `bench.yml` run 53165712624 (`suite=engine`, `repeats=3`, `warmup=1`,
`compare_ref=dev`) on commit `673da8d` measured, on the same GitHub runner:

| Scenario | Metric | Current | Baseline `dev` |
|---|---|---:|---:|
| `q6_load_ru` | heap allocs/iter | 58,972 | 59,040 |
| `q6_load_ru` | heap bytes/iter | 25,550,351 | 36,439,729 |
| `q6_load_ru` | RSS after | 103,030,784 | 137,388,032 |
| `q6_load_en` | heap allocs/iter | 50,052 | 50,118 |
| `q6_load_en` | heap bytes/iter | 16,768,170 | 28,037,488 |
| `dictionary_load_ru` | heap allocs / heap bytes / RSS | 134,034 / 45,029,096 / 114,311,168 | memory fields absent in baseline |
| `dictionary_load_en` | heap allocs / heap bytes / RSS | 5,547 / 24,547,622 / 114,315,264 | memory fields absent in baseline |
| `gen_ngrams_slice` | median ms / allocs / heap bytes / RSS | 17.42 / 8,113 / 2,375,224 / 103,096,320 | scenario absent (optional) |

The `q6_load` rows show 34,357,248 B (about 32.8 MiB) lower process RSS after
the same harness loads the engine, and 10.9 MB / 11.3 MB less cumulative heap
churn for RU/EN Q6 loads. Timing trend reported `ok` for all existing rows;
`dictionary_load_ru` median fell from 61.52 ms to 52.20 ms and
`dictionary_load_en` from 20.83 ms to 19.94 ms. `gen_ngrams_slice` establishes
the bounded generator baseline for future streaming-generator before/after
comparisons. These are CI runner measurements; the Android device comparison
remains a separate check with an installed debug APK.

### Source-image Q6 runtime bench evidence

Manual `bench.yml` run `53192515998` (`suite=engine`, `repeats=7`, `warmup=1`,
`compare_ref=dev`) on commit `1a5e6cc` measured the source-image runtime
against the same-run `dev` baseline (`b4f8d28`, previous compact-array
runtime).

| Scenario | Metric | Source-image current | `dev` baseline | Delta |
|---|---|---:|---:|---:|
| `q6_load_ru` | median load ms | 28.04 | 65.72 | -57.3% |
| `q6_load_ru` | heap allocs/iter | 21 | 31 | -32.3% |
| `q6_load_ru` | heap bytes/iter | 6,624,213 | 14,719,374 | -8,095,161 (-55.0%) |
| `q6_load_ru` | RSS after load | 48,959,488 | 53,735,424 | -4,775,936 (-8.9%) |
| `q6_load_ru` | retained model bytes | 6,620,943 | about 8,672,166 | -2.05 MB (-23.6%) |
| `q6_load_en` | median load ms | 16.60 | 53.27 | -68.8% |
| `q6_load_en` | heap allocs/iter | 24 | 31 | -22.6% |
| `q6_load_en` | heap bytes/iter | 5,093,128 | 10,379,548 | -5,286,420 (-50.9%) |
| `q6_load_en` | RSS after load | 47,394,816 | 50,814,976 | -3,420,160 (-6.7%) |
| `q6_load_en` | retained model bytes | 5,089,813 | about 5,919,757 | -0.83 MB (-14.0%) |
| `dictionary_load_ru` | median load ms | 9.08 | 9.71 | -6.5% |
| `dictionary_load_ru` | heap allocs / heap bytes | 846 / 16,118,022 | 846 / 16,118,022 | identical |
| `dictionary_load_ru` | RSS after load | 59,138,048 | 61,882,368 | -2,744,320 (-4.4%) |
| `dictionary_load_en` | median load ms | 4.48 | 5.02 | -10.6% |
| `dictionary_load_en` | heap allocs / heap bytes | 32 / 8,915,822 | 32 / 8,915,822 | identical |

The source-image current `q6_*_bytes` fields match the retained table above:
`q6_total_bytes` is 6,620,943 / 5,089,813, `q6_source_bytes` is 6,047,209 /
4,459,792, and the remaining index bytes are 574 KB / 630 KB. The previous
compact-array retained figures are the earlier bench heap bytes minus the file
buffer. The source-image `heap_bytes/iter` is now essentially the retained
model plus a small transient allocation, because the read buffer is the model
itself and is not copied into separately allocated arrays. The trend report
marked every row `ok`.

### BKLM v3 bench evidence

Manual `bench.yml` run `53245247564` (`suite=engine`, `repeats=7`, `warmup=1`,
`compare_ref=5c083c5`) reported the committed BKLM v3 models. Prior v2/v1
numbers below are from runs `53235025259` and `53190058931` on earlier CI
runners, so timing differences are informational:

| Scenario | Metric | Prior v2/v1 | BKLM v3 |
|---|---|---:|---:|
| `q6_load_ru` | median load ms | 20.83 | 22.09 |
| `q6_load_ru` | heap allocs / heap bytes | 21 / 6,624,213 | 25 / 6,700,456 |
| `q6_load_ru` | retained total bytes | 6,620,943 | 6,697,006 |
| `q6_load_ru` | RSS after load | 49,160,192 | 48,189,440 |
| `q6_load_en` | median load ms | 12.52 | 13.69 |
| `q6_load_en` | heap allocs / heap bytes | 24 / 5,093,128 | 25 / 4,037,996 |
| `q6_load_en` | retained total bytes | 5,089,813 | 4,034,522 |
| `q6_load_en` | RSS after load | 47,595,520 | 45,600,768 |

The v3 `q6_class_bytes` values are 4,160 B RU and 1,000 B EN, and
`q6_table_bytes` is 41,088 B for each model; the rest of the compact retained
breakdown matches the table above. Both models stay well within the existing
memory guards (`assert ru.memory_bytes().total_bytes < 7000000` and EN
source/retained bounds in `public_data_tests.blood`). Same-job baseline
(`compare_ref=5c083c5`) measured 24/24 load allocations and 22.16/13.73 ms
median load; the added 41,088 B score table accounts for the retained increase.

The harness pins `GLIBC_TUNABLES=glibc.malloc.mmap_threshold=131072` for both
current and baseline `betterkb bench` subprocesses. In-process scenarios share
one process, and before this pin an earlier Q6 load scenario left freed heap
pages that a later `dictionary_load_ru` pack read reused: the old compact-array
runtime freed about 14.7 MB / 10.4 MB during the Q6 scenarios, while the
source-image runtime freed only 6.6 MB / 5.1 MB, so the old baseline avoided
faulting fresh pages for the 15.7 MB dictionary pack. That made
`dictionary_load_ru` 7.2 ms vs 2.5 ms with identical dictionary allocations and
heap bytes (846 allocs / 16,118,022 B). The pinned threshold disables dynamic
mmap-threshold growth and removes that cross-scenario allocator coupling; with
the fair comparison both implementations pay the same fresh-page cost and
dictionary load timing is -6.5% / -10.6%. This is an allocator-state artifact,
not a dictionary code or Q6 scoring change. Device `dumpsys` and `q6.load`
`retained_bytes` verification remain the parent Android check.

### Compact Q6 runtime bench evidence

Manual `bench.yml` run `53171910413` (`suite=engine`, `repeats=3`, `warmup=1`,
`compare_ref=dev`) on commit `9c67e59` measured the compact runtime against the
same-run `dev` baseline (`6a87b8b`).

| Scenario | Metric | Compact current | `dev` baseline | Delta |
|---|---|---:|---:|---:|
| `q6_load_ru` | median load ms | 64.61 | 71.52 | -9.7% |
| `q6_load_ru` | heap allocs/iter | 31 | 58,972 | -99.95% |
| `q6_load_ru` | heap bytes/iter | 14,717,646 | 25,550,351 | -10,832,705 (-42.4%) |
| `q6_load_ru` | RSS after load | 82,702,336 | 102,961,152 | -20,258,816 (-19.7%) |
| `q6_load_en` | median load ms | 48.40 | 53.91 | -10.2% |
| `q6_load_en` | heap allocs/iter | 31 | 50,052 | -99.94% |
| `q6_load_en` | heap bytes/iter | 10,377,820 | 16,768,170 | -6,390,350 (-38.1%) |
| `q6_load_en` | RSS after load | 82,702,336 | 102,961,152 | -20,258,816 (-19.7%) |

The heap-bytes figure includes the temporary source file buffer (6,047,208 B
RU, 4,459,791 B EN) plus compact decode output. Subtracting the file buffer
gives about 8.67 MB retained for the RU v2 model and 5.92 MB for the EN v1
model, compared with about 17.9 MB and 9.8 MB in the expanded CSR runtime. The
same job reported `trend status=ok`; all existing benchmark rows stayed within
report-only trend handling, and `dictionary_load_ru/en` allocation and heap
figures stayed at 134,034 / 45,029,096 B and 5,547 / 24,547,622 B. Device
`dumpsys` and `q6.load` `retained_bytes` verification remain the parent
Android check.

### Compact dictionary bench evidence

Manual `bench.yml` run `53175913345` (`suite=engine`, `repeats=7`, `warmup=1`,
`compare_ref=dev`) on commit `29e36bb` measured the compact dictionary against
the same-run `dev` baseline (`0f527a1`):

| Scenario | Metric | Compact current | `dev` baseline | Delta |
|---|---|---:|---:|---:|
| `dictionary_load_ru` | median load ms | 48.56 | 55.56 | -12.6% |
| `dictionary_load_ru` | heap allocs/iter | 2,837 | 134,034 | -97.9% |
| `dictionary_load_ru` | heap bytes/iter | 24,197,958 | 45,029,096 | -20,831,138 (-46.3%) |
| `dictionary_load_ru` | RSS after load | 75,202,560 | 102,178,816 | -26,976,256 (-26.4%) |
| `dictionary_load_en` | median load ms | 20.35 | 20.25 | +0.5% |
| `dictionary_load_en` | heap allocs/iter | 40 | 5,547 | -99.3% |
| `dictionary_load_en` | heap bytes/iter | 13,886,192 | 24,547,622 | -10,661,430 (-43.4%) |
| `dictionary_load_en` | RSS after load | 75,202,560 | 102,285,312 | -27,082,752 (-26.5%) |

Earlier runs `53175108065` and `53174813466` showed RU load also faster
(-14.9% and -15.0%) and EN load at parity (+1.8% and +0.3%), so RU load is
consistently faster and EN load stays within runner noise. In the final run
fuzzy candidate/10k/50k were +2.2% / -0.6% / -24.7% and prefix was -8.8%;
full fuzzy scan ranged from -21.5% to +13.9% across runs, consistent with
runner variance on a ~1 ms query. Device `dumpsys meminfo` remains an Android
check outside this CI-only run.

## Verification gates

- `blood check`, `blood test`, and `blood lint` run in GitHub Actions CI.
- `tools/bench_engine.py --self-test` runs in CI.
- Manual `bench.yml` with `compare_ref=dev` records dictionary/Q6/generator
  allocation and RSS metrics plus per-scenario timings.
- Manual `android-bench.yml` with `bench_class=ru.betterkb.mobile.bench.MemoryBenchTest`
  and `compare_ref=dev` records emulator process PSS/native heap (`memory.open_*`,
  `memory.trimmed_*`) via `bench_trend.py`; an installed debug APK remains the
  source for device `dumpsys meminfo` and Redmi/Waydroid absolutes.

## Immutable BKD1 and BKD2 dictionary packs

`data/public/ru_frequency.bkdict` and `en_frequency.bkdict` store the base
dictionary as a versioned immutable flat image generated by the Blood CLI
(`betterkb gen-dict-pack`, also invoked by `betterkb gen-public-pack`). The
committed public packs are rebuilt from the checked-in frequency text by the
manual `Dictionary pack data` workflow. The format and validation rules are
documented in `docs/dictionary-pack-format.md`. BKD2 keeps the same metadata
and words but stores the four CSR id columns as 128-id delta/bit-packed
blocks; the committed public packs keep raw `u8` `CODES` for fast short-word
swipe scans, while 6-bit codes remain available through explicit generator
flags when the alphabet has at most 63 letters. BKD1 remains readable and
byte-for-byte compatible with older packs.

- Base metadata (8 bytes per entry when load order is id, otherwise 12),
  raw UTF-8 words with `u32` offsets, codes, masks, hash slots and all
  CSR grids stay in the pack buffer. Compressed id columns decode one 128-id
  block at a time in hot scans and support random access through block
  checkpoints. `Dict.entries`, `Dict.text_bytes`,
  `Dict.codes`, `Dict.mask_pack` and the base bucket vectors stay empty in pack
  mode; base eligible entries come from the pack header/section while user
  words, overrides and spellings live in small heap overlays.
- `Dict.memory_bytes()` reports `packed`, `pack_bytes`, `mapped_bytes`,
  `pack_version`, `pack_ids_bytes`, `pack_codes_bytes`, `pack_ids_delta`,
  `pack_codes_6bit`, `pack_ids_encoding` and `pack_codes_encoding` separately
  from heap `total_bytes`. `Keyboard.memory_report()` adds `dict_mapped_bytes`,
  per-language `*_pack_version`, `*_pack_ids_bytes`, `*_pack_codes_bytes`,
  `*_pack_ids_encoding` and `*_pack_codes_encoding`, and the debug
  `src=memory ev=engine.memory` event logs `dict_bytes`, `dict_heap_bytes`,
  `dict_mapped_bytes`, `dict_pack_bytes`, `dict_pack_ids_bytes` and
  `dict_pack_codes_bytes` next to `rss_bytes`. The `betterkb bench` memory
  suffix also reports numeric `dict_pack_version`, `dict_pack_ids_bytes`,
  `dict_pack_codes_bytes`, `dict_pack_ids_delta` and `dict_pack_codes_6bit`
  fields.
- In pinned Blood v0.0.30, `std.rt.ReadView` is a copyable, generation-checked,
  closable non-linear mapping handle with pin/unpin per read, but `std.rt` is
  internal and hidden from `std.sig`. `std.MmapTableBacking` is non-linear and
  holds a `ReadView`, yet it exposes only `from_map` and no public read,
  `close`, `slice` or `view_of`. Public zero-copy handles, `std.ReadMap` and
  `std.MmapTable`, are linear; `ReadMap.view_of` returns a raw `[u8]`.
  `std.SharedReadMap` is a public safe scalar and copy-only handle, but it is
  linear too and uses `MAP_SHARED` live-mapping semantics for files another
  process may modify.
- Because the shared `Dict` value returns borrowed `[u8]` slices and copied
  `str` text from an owned buffer, the loader snapshots each pack into an
  owned flat buffer once and reads it through bounds-checked accessors. That
  keeps the layout mmap-ready (one contiguous byte range, section offsets, no
  pointers, full CRC before exposure) while reporting `mapped=false` and
  counting the buffer in heap `total_bytes`. Adopting mapping requires a safe
  view-owning or copy-on-read accessor redesign, or exposing a public
  non-linear handle; the format does not need to change. The full ownership,
  accessor, accounting, and migration contract is in
  [decisions/0001-dictionary-pack-mapping-ownership.md](decisions/0001-dictionary-pack-mapping-ownership.md).
- Public text files remain the authoring and fallback loader. Preferring the
  sibling pack is automatic in `load_file`/`load_file_with_alphabet`; Android
  loading calls the checked pack loader explicitly and logs
  `src=dictionary ev=dict.pack.load` or `ev=dict.pack.fallback`.
