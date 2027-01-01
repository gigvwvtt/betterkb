# Keyboard memory model and corpus generator budget

This document records the retained-memory model for dictionaries and Q6 context
models, the reductions implemented on the `perf/memory-audit` branch, and the
compact-storage and streaming-generator plan for larger corpora such as a
34-45M token NEWSru slice or a 246-347M token full corpus.

## Measured starting point

The Android `dumpsys meminfo` capture at `a764f0f` reported:

- PSS 131,334 KB, Native Heap PSS 73,524 KB.
- RU dictionary about 55-56 MB, RU Q6 model about 17.9 MB, together about
  73.5 MB. This matches the Native Heap PSS almost exactly.
- Pre-CSR `e66bb07` reported PSS 244,392 KB and Native Heap PSS 145,134 KB.
  Its debug log showed RU to EN to RU switches without a trim, leaving both
  dictionaries and both Q6 models resident.

The dictionary and Q6 models are the dominant engine cost. Editor state,
morphology (about 0.3 MB), emoji (lazy) and Java/Dalvik/debug JIT baselines are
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

## Reductions implemented now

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

### Compact Q6 runtime storage

BKLM v1/v2 files and their hashes stay unchanged. The runtime now decodes them
directly into compact arrays instead of materializing `Vec<str>` words and
`u32`/`u64`/`u16` CSR tables:

- vocabulary: front-coded `word_data: Vec<u8>` plus `restarts: Vec<u32>`;
  words decode on demand through restart blocks into a fixed stack buffer;
- ids: `u16` when total ids including specials fit in 65,535, `u32` fallback
  for larger private models; only the active vector is allocated;
- costs: v2 keeps raw `u8` unigram and row cost codes converted exactly on
  read; v1 keeps q16 `u16` costs;
- trigram contexts: sorted unique `w1` ids, `w1_offsets` ranges and per-row
  `w2` ids replace `Vec<u64>` packed keys; row offsets remain `u32` and
  backoffs `u8`;
- metadata and top 16 unigram ids stay as before; a tiny bounded cache holds
  the decoded words for those 16 ids (counted in `top_unigram_bytes`).

The loader still reads the file once and verifies the full payload CRC before
decoding; the source bytes are dropped after the compact arrays are built.
Load is per language per session and `q6_load_ru`/`q6_load_en` measure the cost.
Estimates from the committed counts and exact reserves:

| Component | RU compact (v2) | EN compact (v1) |
|---|---:|---:|
| Vocabulary bytes and restarts | 0.35 MB | 0.27 MB |
| Unigram costs, backoffs, flags | 0.15 MB | 0.20 MB |
| Bigram contexts, offsets, words, costs | 1.42 MB | 1.11 MB |
| Trigram w1/w2 index, backoffs, offsets, words, costs | 6.75 MB | 4.34 MB |
| Metadata and top ids | under 0.01 MB | under 0.01 MB |
| Total retained | about 8.7 MB | about 5.9 MB |
| Previous expanded CSR estimate | about 17.9 MB | about 9.8 MB |

### Capacity-model estimate

Using `data/public` counts, 72-byte entries, `u32` bucket ids without equal
bucket reserve, the 262,144-slot index and Q6 exact reserves gives this
estimate. Actual values are printed by `betterkb memory` and recorded by the
manual CI benchmark workflow.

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

With the RU Q6 model after exact reservation, active RU dictionary plus Q6 is
about 46 MB instead of about 73.5 MB. This predicts roughly 25-28 MB lower
Native Heap PSS and roughly 103-106 MB total PSS on the same device profile.
The device `dumpsys` check still needs an installed debug APK; CI numbers come
from the benchmark workflow and tests.

## Retained-memory report and logs

`kb.keyboard.Keyboard.memory_report` returns `KeyboardMemory`. It counts:

- dictionary vector capacities by field, string heap bytes above the 23-byte
  inline limit, map slots plus live rows, and the word index;
- Q6 front-coded vocabulary bytes and restarts, compact unigram arrays,
  width-aware bigram/trigram ids, row offsets, backoffs, compact cost arrays,
  metadata and top-unigram capacities plus string heap bytes;
- process RSS and cumulative heap allocation counters.

`betterkb memory [ru|en]` loads the lazy active-language engine, attempts the
active Q6 model, prints the report and exits. `betterkb bench` reports
`allocs`, `heap_bytes` and `rss_bytes` for `dictionary_load_ru`,
`dictionary_load_en`, `q6_load_ru`, `q6_load_en` and the bounded generator
scenario `gen_ngrams_slice`.

Debug logs add stable bounded events without release output:

| Event | Fields |
|---|---|
| `src=dictionary ev=dict.load` | `lang`, `gate=load`, entry/string/code/index/bucket/total bytes, elapsed us |
| `src=context_lm ev=q6.load` | existing fields plus `retained_bytes`, component bytes, `id_width`, `cost_width`, `vocab_restarts` |
| `src=memory ev=language.unload` | `gate=switch|trim`, `lang`, loaded flags, `dict_bytes`, `q6_bytes` |
| `src=memory ev=memory.trim` | `gate=trim`, `emoji_released` when the index was loaded |
| `src=memory ev=engine.memory` | `gate=cli`, active language, loaded flags, model bytes, RSS and heap counters |

Metric keys: `dictionary.retained_bytes` and existing `context_lm.model_bytes`,
`context_lm.load_ns`.

## Compact storage and generation plan for NEWSru scale

The current runtime and generator are safe to use now, but larger corpora need
a storage format and generator redesign before ingesting a 34-45M token slice or
a 246-347M token full corpus.

### Runtime storage plan

1. Replace per-entry `str` owners with one shared byte arena per dictionary.
   Entries store `text_off: u32` and `text_len: u8`; display spellings use an
   optional offset or a small side table of surface keys instead of a general
   `Map<str, str>`. Add a loader/generator test that emits identical sorted
   words and lookup results from the arena format.
2. Store alphabet codes as `u8` when `n_alpha <= 254`. RU codes cost 3.95 MB and
   EN 2.79 MB at `u16`; this halves them to about 2.0 MB and 1.4 MB.
3. Replace nested bucket `Vec`s with flat CSR pair arrays (`offsets` and `ids`)
   for `buckets`, `by_first`, `by_prefix2` and `by_len`, built once from entries
   or loaded from a generated pack. This removes per-bucket headers and growth
   slack and makes the format mmap or paged-read friendly.
4. Keep the compact entry arrays as structure-of-arrays or a 48-56 byte packed
   record. Estimated retained dictionary with arena, `u8` codes and CSR buckets
   is roughly 20-22 MB RU and 13-15 MB EN before any file-backed mmap policy.
5. Generate cache-friendly dictionary bytes directly from the public pack
   generator, with a format version and checksum, instead of reparsing text
   tables on every device. Keep text loading as the authoring path and test
   both paths against identical lookups and suggestions.
6. For Q6, keep the existing BKLM binary sections and consider loading immutable
   CSR sections directly from the file mapping or arena offsets in a later
   format version. Until then, exact reserves avoid geometric slack.

These are format changes, so they need their own PR with golden/compatibility
fixtures, public pack hash policy updates, and Android asset migration. They are
not safe to combine blindly with the current runtime reductions.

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

A 34-45M token NEWSru slice does not explode the generator by itself because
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
   and future partitioned paths. Recommended NEWSru workflow values are a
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

### Compact Q6 runtime bench evidence

Manual `bench.yml` run `53170958550` (`suite=engine`, `repeats=3`, `warmup=1`,
`compare_ref=dev`) on commit `dceebea` measured the compact runtime against the
same-run `dev` baseline (`6a87b8b`). Runtime code is unchanged after that commit
except a test-only needless-clone fix.

| Scenario | Metric | Compact current | `dev` baseline | Delta |
|---|---|---:|---:|---:|
| `q6_load_ru` | median load ms | 45.10 | 50.17 | -10.1% |
| `q6_load_ru` | heap allocs/iter | 30 | 58,972 | -99.95% |
| `q6_load_ru` | heap bytes/iter | 14,717,126 | 25,550,351 | -10,833,225 (-42.4%) |
| `q6_load_ru` | RSS after load | 82,706,432 | 103,063,552 | -20,357,120 (-19.8%) |
| `q6_load_en` | median load ms | 33.83 | 37.21 | -9.1% |
| `q6_load_en` | heap allocs/iter | 30 | 50,052 | -99.94% |
| `q6_load_en` | heap bytes/iter | 10,377,300 | 16,768,170 | -6,390,870 (-38.1%) |
| `q6_load_en` | RSS after load | 82,706,432 | 103,063,552 | -20,357,120 (-19.8%) |

The heap-bytes figure includes the temporary source file buffer (6,047,208 B
RU, 4,459,791 B EN) plus compact decode output. Subtracting the file buffer
gives about 8.67 MB retained for the RU v2 model and 5.92 MB for the EN v1
model, compared with about 17.9 MB and 9.8 MB in the expanded CSR runtime. The
same job reported `trend status=ok`; all existing benchmark rows stayed within
report-only trend handling, and `dictionary_load_ru/en` allocation and heap
figures stayed at 134,034 / 45,029,096 B and 5,547 / 24,547,622 B. Device
`dumpsys` and `q6.load` `retained_bytes` verification remain the parent
Android check.

## Verification gates

- `blood check`, `blood test`, and `blood lint` run in GitHub Actions CI.
- `tools/bench_engine.py --self-test` runs in CI.
- Manual `bench.yml` with `compare_ref=dev` records dictionary/Q6/generator
  allocation and RSS metrics plus per-scenario timings.
- Manual `android-bench.yml` and an installed debug APK remain the source for
  device `dumpsys meminfo` after this branch.
