# Engine benchmarks

`tools/bench_engine.py` measures betterkb engine scenarios and compares them
against a checked-in baseline. It needs only Python 3 stdlib and a built CLI.

## Build and run

From the repository root:

```bash
PATH="$HOME/.blood/bin:$PATH" blood build app/betterkb -o build/betterkb
python3 tools/bench_engine.py --self-test
python3 tools/bench_engine.py ./build/betterkb --repeats 7 --out tools/perf/baseline.json
python3 tools/bench_engine.py ./build/betterkb --repeats 7 \
  --baseline tools/perf/baseline.json --threshold-pct 50
```

`--self-test` uses synthetic data, runs offline, and does not execute the CLI.
`--out` writes JSON results. `--baseline` compares current medians against a
baseline JSON file and exits 2 on a regression. `--compare-stat both` compares
both median and p95 instead of median only.

## Measured scenarios

Process scenarios time the CLI wall clock from spawn to exit, including engine
data load:

| scenario | command | notes |
|---|---|---|
| `startup_version` | `version` | process startup floor, no data load |
| `engine_load_next_word` | `next ru "я "` | full keyboard/data load plus next-word candidates |
| `cli_autocorrect_veerom` | `autocorrect ru веером` | load plus `веером` to `вечером` |
| `cli_layout_ru` | `layout ru` | load plus RU layout rendering |

In-process scenarios call `betterkb bench`, which times each operation with
`std.perf.now_ns()` and prints `total_ns` per scenario. Every iteration checks
the expected result (`checked == iters`), and the harness rejects runs with
missing or failed checks:

| scenario | operation | iterations |
|---|---|---|
| `tap_typing_deferred_candidates` | type `привет` with `defer_candidates`, then one refresh | 100 |
| `tap_typing_eager_candidates` | type `привет` and refresh after every tap | 100 |
| `candidate_refresh` | refresh candidates for `прив` | 30 |
| `autocorrect_veerom` | `commit_current_word` on `веером` | 50 |
| `swipe_rabota`, `swipe_privet`, `swipe_mama`, `swipe_papa` | ideal trace, swipe decode, ranking | 10 each |
| `swipe_match_rabota` | swipe matcher only on ideal `работа` trace | 10 |
| `next_word_prediction` | refresh next-word candidates after `я ` | 30 |
| `nextword_predict_ru` | `NextWords.predict` for `я ` | 30 |
| `nextword_model_next` | `NextModel.next` lookup for `я ` | 100 |
| `nextword_load_ru` | load `data/ru_next_words.bin` RNW2 model | 1 |
| `emoji_search` | emoji keyword search for `heart`, limit 20 | 100 |
| `emoji_load_index` | parse `data/emoji_keywords.tsv` | 3 |
| `dictionary_load_ru`, `dictionary_load_en` | load frequency dictionary files | 1 each |
| `dictionary_prefix_ru` | prefix `прив`, limit 8 | 1000 |
| `dictionary_fuzzy_candidate` | fuzzy `веером`, radius 2, scan limit 3000 | 30 |
| `dictionary_fuzzy_10k`, `dictionary_fuzzy_50k`, `dictionary_fuzzy_full` | fuzzy `пользоватся`, radius 2, scan limit 10k/50k/full, checks `пользоваться` | 10 / 5 / 1 |
| `layout_render` | render RU layout rows | 500 |
| `state_serialize` | `kb.persist.serialize` keyboard state | 100 |

## Evaluation scorecards, noise sweeps and golden snapshots

`pkg/kb/eval` holds the deterministic local evaluation suite; details and
fixture provenance are in [testing-matrix.md](testing-matrix.md#evaluation-scorecards-golden-snapshots-and-noise-sweeps).
The CLI exposes it as:

```bash
./build/betterkb eval report            # one-page RU/EN scorecard
./build/betterkb eval report --json     # machine-readable rows
./build/betterkb eval golden            # check snapshots, exit 1 on diff
./build/betterkb eval golden --update   # explicit local refresh
./build/betterkb eval timing            # cold-first / warm median load ms
```

The report aggregates autocorrect (dev corpus), swipe (curated + dictionary
traces), spatial gate sweeps at 0.13/0.22/0.31/0.60 key spacing, candidate-prefix
presence across those noise levels, and learned next-word top-1/top-3 per
language. Rows carry pass and protection rates so over-correction on protected
inputs is visible next to correction accuracy.

`eval timing` measures `kb.keyboard.load` and `kb.keyboard.load_lazy` in one
process: the first full load is the cold sample and repeated full/lazy loads
are medians. These are load approximations only, not keyboard-show latency or
device numbers; use `bench.yml` and `android-bench.yml` for those. Golden
snapshots are checked read-only by `blood test`; update them only with the
explicit CLI flag and review the diff. All fixtures are local or synthesised
from our own dictionaries and layouts. CI also runs `eval golden` and
`eval report --json` in `tools/smoke_cli.py` so the built CLI exercises the
eval wiring without updating fixtures.

## Baseline

`tools/perf/baseline.json` was measured on 2026-12-31 on this host:

- OS: Linux 7.3.11-arch1-2 x86_64, 8 logical CPUs
- Blood: 0.0.28
- Python: 3.14.10
- Command: `python3 tools/bench_engine.py ./build/betterkb --repeats 3 --warmup 1 --out tools/perf/baseline.json`
- Binary: `blood build app/betterkb -o build/betterkb`

The baseline was refreshed after the data-path optimizations (dictionary index,
next-word clone removal, swipe shape reuse, emoji loader), the spatial fuzzy
search merge (PR #24) and the interaction/emoji optimizations (PR #26). Fast typing refreshes
still compute up to 6 candidates; the full 20 are expanded only when the user
flicks the candidate strip or opens the candidate popover. The host was busy
with other test jobs during this refresh, so process-load wall times are noisy.

| scenario | kind | median ms | p95 ms | min ms | max ms |
|---|---|---|---|---|---|
| startup_version | process | 1.3607 | 1.4187 | 1.2526 | 1.4187 |
| engine_load_next_word | process | 437.7280 | 472.7856 | 424.8000 | 472.7856 |
| cli_autocorrect_veerom | process | 460.1761 | 491.3320 | 431.5522 | 491.3320 |
| cli_layout_ru | process | 483.4503 | 547.0311 | 472.1910 | 547.0311 |
| tap_typing_deferred_candidates | in_process | 0.1273 | 0.1426 | 0.1095 | 0.1426 |
| tap_typing_eager_candidates | in_process | 0.4321 | 0.4566 | 0.3671 | 0.4566 |
| candidate_refresh | in_process | 0.0590 | 0.0614 | 0.0526 | 0.0614 |
| autocorrect_veerom | in_process | 2.3979 | 2.5240 | 2.1650 | 2.5240 |
| swipe_rabota | in_process | 6.9754 | 7.6530 | 6.1760 | 7.6530 |
| swipe_privet | in_process | 7.7875 | 8.3895 | 7.3914 | 8.3895 |
| swipe_mama | in_process | 2.9093 | 3.1774 | 2.6728 | 3.1774 |
| swipe_papa | in_process | 2.5141 | 2.7353 | 2.3758 | 2.7353 |
| swipe_match_rabota | in_process | 7.2063 | 7.8740 | 6.8099 | 7.8740 |
| next_word_prediction | in_process | 0.0100 | 0.0100 | 0.0083 | 0.0100 |
| nextword_predict_ru | in_process | 0.0066 | 0.0102 | 0.0063 | 0.0102 |
| nextword_model_next | in_process | 0.0015 | 0.0020 | 0.0012 | 0.0020 |
| nextword_load_ru | in_process | 48.3479 | 49.0578 | 39.1777 | 49.0578 |
| emoji_search | in_process | 0.1756 | 0.1846 | 0.1687 | 0.1846 |
| emoji_load_index | in_process | 8.5578 | 10.0418 | 6.9705 | 10.0418 |
| dictionary_prefix_ru | in_process | 0.0026 | 0.0028 | 0.0020 | 0.0028 |
| dictionary_fuzzy_candidate | in_process | 0.2775 | 0.2911 | 0.2229 | 0.2911 |
| dictionary_fuzzy_10k | in_process | 0.1639 | 0.2480 | 0.1608 | 0.2480 |
| dictionary_fuzzy_50k | in_process | 0.3513 | 0.6096 | 0.3258 | 0.6096 |
| dictionary_fuzzy_full | in_process | 2.4745 | 3.1117 | 2.0692 | 3.1117 |
| dictionary_load_ru | in_process | 347.7956 | 373.0780 | 312.3483 | 373.0780 |
| dictionary_load_en | in_process | 42.2285 | 43.8154 | 39.3463 | 43.8154 |
| layout_render | in_process | 0.0047 | 0.0052 | 0.0046 | 0.0052 |
| state_serialize | in_process | 0.0058 | 0.0059 | 0.0050 | 0.0059 |

The deferred tap path is about 2.8x faster than eager per-tap candidate
refresh in this run. Swipe timing depends on the word and its candidate set.
Process load (`next`, `autocorrect`, `layout`) is roughly 0.5-0.6 seconds per
CLI invocation because each command reloads the dictionaries and models.

## Startup data and swipe hot paths (2026-12-31)

GitHub Actions run `52997164540` (`.github/workflows/bench.yml`, `suite=both`,
`repeats=5`, `warmup=1`, `compare_ref=dev`) compared this branch with `dev` on
the same `ubuntu-24.04` runner in one job. Medians:

| scenario | dev median ms | branch median ms | delta |
|---|---|---|---|
| `dictionary_load_ru` | 155.374 | 84.665 | -45.5% |
| `dictionary_load_en` | 16.890 | 10.390 | -38.5% |
| `engine_load_next_word` | 217.513 | 130.504 | -40.0% |
| `cli_autocorrect_veerom` | 213.311 | 138.578 | -35.0% |
| `cli_layout_ru` | 213.107 | 126.815 | -40.5% |
| `nextword_load_ru` | 18.621 | 15.331 | -17.7% |
| `emoji_load_index` | 3.292 | 2.058 | -37.5% |
| `swipe_rabota` | 3.338 | 2.462 | -26.2% |
| `swipe_privet` | 4.299 | 2.130 | -50.4% |
| `swipe_mama` | 1.192 | 0.698 | -41.5% |
| `swipe_papa` | 1.185 | 0.692 | -41.6% |
| `swipe_match_rabota` | 3.203 | 2.171 | -32.2% |

The dictionary loader now parses each line from the source bytes in one pass,
validates, lowercases, builds masks and swipe codes while reading the token,
and fills entry, index, length and endpoint buckets without intermediate line
views or tuples. The Russian and English lowercase tokens use direct byte
mapping; other alphabets keep the generic path. Endpoint, prefix and length
bucket grids are reserved before loading, and `Dict.index` is an open-addressed
`WordIndex` that stores entry ids and compares against `Entry.text` instead of
duplicating every word as a `Map` key. `NextModel.id_index` uses the same id-only
index design.

Swipe matching computes the sampled word error directly from the shape instead
of writing sample vectors, exits early once a candidate exceeds its error limit
when corner rounding cannot apply, measures word segments with `sqrt`, reuses
pre-sized shape vectors, and compares UTF-8 prefixes and suffixes without
allocating char vectors. The emoji index reserves its haystack capacity and
lowercases ASCII keywords without the full case-mapping chain.

## Core engine hot paths (2027-01-01)

GitHub Actions run `53088680584` (`.github/workflows/bench.yml`, `suite=both`,
`repeats=5`, `warmup=1`, `compare_ref=dev`) compared `perf/core-max` with `dev`
on the same `ubuntu-24.04` runner in one job. Medians:

| scenario | dev median ms | branch median ms | delta |
|---|---|---|---|
| `dictionary_load_ru` | 50.908 | 43.150 | -15.2% |
| `dictionary_load_en` | 5.668 | 4.185 | -26.2% |
| `engine_load_next_word` | 81.719 | 73.328 | -10.3% |
| `cli_autocorrect_veerom` | 83.379 | 75.770 | -9.1% |
| `cli_layout_ru` | 83.933 | 74.739 | -11.0% |
| `nextword_load_ru` | 9.623 | 8.968 | -6.8% |
| `emoji_load_index` | 1.217 | 0.485 | -60.2% |
| `dictionary_fuzzy_candidate` | 0.0446 | 0.0330 | -26.0% |
| `dictionary_fuzzy_10k` | 0.0400 | 0.0280 | -30.1% |
| `dictionary_fuzzy_full` | 1.297 | 0.765 | -41.0% |
| `swipe_rabota` | 1.675 | 1.497 | -10.6% |
| `swipe_privet` | 1.245 | 1.173 | -5.8% |
| `swipe_mama` | 0.364 | 0.250 | -31.4% |
| `swipe_papa` | 0.374 | 0.206 | -44.8% |
| `swipe_match_rabota` | 1.447 | 1.275 | -11.9% |
| `tap_typing_deferred_candidates` | 0.0104 | 0.0058 | -44.5% |
| `candidate_expand` | 0.0316 | 0.0056 | -82.3% |
| `nextword_model_next` | 0.00034 | 0.00010 | -70.6% |

The dictionary and next-word indexes now pack a 32-bit hash tag beside the
entry id in 64-bit slots, so collisions check the tag before comparing entry
strings. Dictionary loading parses plain word/count lines directly from the
source bytes, hashes the token while validating it, caches the last frequency
cost, and bulk-inserts entries into a pre-sized index. Length buckets exclude
rare entries, and entries store their popcount mask size and distinct swipe
points. Spatial and fuzzy-prefix search share the cached `SpatialMatrix`;
fuzzy prefix no longer rebuilds keyboard geometry per query.

Swipe candidate filtering lower-bounds word length from distinct points before
building a shape, rejects over-long shapes during construction, and reuses the
per-segment inverse distance in `sample_error` instead of dividing per sample.
Emoji index loading uses a byte fast path, `kb.text.lower`/`upper` add ASCII and
Cyrillic byte paths, and mobile JSON state writers pre-size their output. The
interaction suite in the same run also showed `tap_space` -37.8%,
`tap_punctuation` -39.2%, `text_lower_10k` -46.0%, `text_upper_10k` -42.3%,
`emoji_index_load` -61.3%, `context_correction_offer` -12.5%,
`ffi_state_json` -11.2%, and `ffi_import_state` -11.2%. Deferred single-tap
timings are sub-microsecond and their percent changes are noise.

## Dictionary fuzzy index design

`Dict.suggest_fuzzy` keeps UTF-8 byte-level capped OSA distance and the original
frequency-order scan limit / 400-scan early stop, so results are unchanged for
the same arguments. Lookup uses the shared `by_len` length buckets (also used by
the spatial search from PR #24), two 64-bit character masks per entry (presence
`mask` and repeat `rep_mask`) as a safe lower bound on byte edit distance, then
verifies candidates with a fixed-buffer byte DP. `Entry.code_off` and
`Dict.codes` also store alphabet indices for swipe shapes. The spatial search
API (`spatial_suggest`, `Entry.mask`, public `by_len`) is unchanged.

Prototypes on the Russian dictionary (132,762 eligible entries of 232,762):

| design | index size / build evidence | query evidence | verdict |
|---|---|---|---|
| original full frequency scan | 0 | 18-25 ms full radius 2; 699 us candidate scan | baseline |
| SymSpell symmetric-delete | depth 1: 1.14M signatures / 1.28M postings; depth 2: 4.84M signatures / 6.12M postings (Python prototype, 2.7 s / 16.1 s build) | depth 2 returns 4-460 ids | rejects: depth 2 memory/build too high, depth 1 misses radius 2 |
| character trie + Levenshtein walk | 257k nodes (~5 MB arrays) but +228-382 ms Blood load (linear insert / temporary hash edge map) | 1.5-2.9 ms full radius 2 | rejects: load overhead too high |
| n-gram inverted index | trigrams: 10,947 keys / 1.16M postings, 1.5 s Python build | 3.3k-11k candidates per radius-2 query | rejects: heavier load and more verification work than masks |
| length buckets + 2-layer character masks | shared `by_len` ids plus 8B mask/rep_mask per entry + eligible order (~4-5 MB); load cost in noise | 0.16-2.5 ms candidate/full radius 2 (2.5-12x scan speedup; single-iter full scan noisy) | chosen |
| length buckets + BK-tree | O(n log n) edit-distance inserts over 132k words | not built in Blood | rejected on build-cost analysis |

The before/after runs were interleaved on the same noisy host; treat wall-clock
medians as directional (host load varied by up to ~2x during the session).

## Noise and comparison

These numbers come from a shared VM. Full-run medians drifted by 20-50% for
most in-process scenarios (up to about 80% for the smallest `layout_render` and
`state_serialize` timings) and 10-60% for process load across repeated runs on
the same binary, so treat small differences as noise. `p95` with 7 repeats is
near the maximum sample; it shows tail spread, not a stable high-percentile
estimate.

The baseline comparison uses relative thresholds and absolute floors:

- default threshold: +50% (`--threshold-pct`)
- default statistic: median (`--compare-stat median|p95|both`)
- absolute floor: 2 ms for process scenarios, 0.02 ms for in-process scenarios
  (`--min-delta-ms`)

The harness reports `median`, `p95`, `min`, and `max` and keeps raw repetition
samples in JSON. Normal CI runs only `--self-test`; a manual
`workflow_dispatch` additionally runs `tools/ci/bench_gate.py` report-only with
the `betterkb-bench-gate` artifact. Run the full benchmark before and after
engine changes on the same host and compare medians.

## Android real-device check (2026-12-31)

Device: Redmi Note 13 4G (`sapphiren_ru`, Android 15, 1080x2400 @ 440 dpi).
APK: debug `25b2ee8`, RU layout, XXL size. Method: 38-character Russian phrase
typed into the Settings test field with 38 adb taps in one shell script
(15.9 chars/s wall time including adb process spawn); `dumpsys gfxinfo
ru.betterkb.mobile reset` before the run and `betterkb.perf` logcat captured.

- Perf log: no `draw >= 8ms`, no `refreshFast >= 3ms`, one `afterChange 4ms`;
  deferred candidate refresh worst `bg=24ms` (single refresh after the final
  pause), `saveState 6ms` on the background IO executor.
- `gfxinfo`: 103 frames rendered, 50th percentile 11ms, 90th 14ms, 95th 15ms,
  99th 19ms, 0 missed vsync, 51/103 janky frames (49.5%), 45 slow-UI-thread,
  30 high-input-latency, 16 slow-draw frames.

Caveat: `gfxinfo` covers the whole `ru.betterkb.mobile` process, including the
SettingsActivity list/field, and adb process spawning limits tap cadence, so
these are an end-to-end IME/Settings stress snapshot, not a pure KeyboardView
frame trace. Repeat with Perfetto or a macrobenchmark before treating
percentile differences as a regression.


## Interaction and FFI benchmark harness (`tools/bench_interaction.py`)

`tools/bench_interaction.py` is a standalone Python 3 stdlib harness for the
keystroke, editor/text, layout, emoji, persistence and mobile FFI/JSON paths.
It does not modify or depend on `tools/bench_engine.py` or
`tools/perf/baseline.json`. `--self-test` runs offline parser/validation
checks without a binary.

The in-process part calls the new `betterkb bench-interaction [ITERS]` CLI
command (implemented in `app/betterkb/cli/bench_interaction.blood`). It emits
the same `bench\t<name>\titers=\t total_ns=\t checked=` line format as
`betterkb bench`, but every scenario has its own iteration count and
verification. When `--ffi-lib` is passed, the harness loads a locally built
desktop cdylib with `ctypes` and measures the C ABI boundary used by Android
(`bkb_state`, `bkb_fast_state`, `bkb_fast_delta`, `bkb_export_state`,
`bkb_import_state_at`, `bkb_layout`, `bkb_emoji_search`, `bkb_tap_deferred`).

```bash
export PATH="$HOME/.blood/bin:$PATH"
blood build app/betterkb -o build/betterkb
blood build app/betterkb-mobile --emit cdylib -o build/libbetterkb_core.so
python3 tools/bench_interaction.py --self-test
python3 tools/bench_interaction.py ./build/betterkb \
  --ffi-lib ./build/libbetterkb_core.so --repeats 7 --warmup 1 \
  --out interaction-after.json
python3 tools/bench_interaction.py ./build/betterkb \
  --ffi-lib ./build/libbetterkb_core.so --repeats 7 --warmup 1 \
  --baseline interaction-before.json
```

`--baseline` compares medians and exits 2 on a regression above
`--threshold-pct` (default +50%) and `--min-delta-ms` (default 0.005 ms).
The JSON includes raw repetition samples, payload byte sizes
(`payload_sizes`) and repeat metadata.

### Interaction hot-path results (2026-12-31)

Host: Linux x86_64, shared VM (load average ~6 on 8 logical CPUs during the
run), Blood 0.0.28, Python 3.14. Baseline binary built from the harness-only
commit (`c5384e4` before the rebase onto `dev`, re-based as `a70825e`); after
binary from the optimization commits on the same branch. Command lines above with
`--repeats 7 --warmup 1`; values are per-iteration medians on the same host.
The shared VM drifted noticeably between runs, so small deltas under ~20%
are noise; the FFI section also repeats a dedicated 20-repeat run of only the
FFI scenarios because the 7-repeat medians were noisier.

| scenario | before median | after median | change | after min |
|---|---|---|---|---|
| `tap_letter_deferred` | 4.310 us | 0.240 us | -94.4% | 0.235 us |
| `tap_letter_eager` | 49.941 us | 41.510 us | -16.9% | 34.539 us |
| `tap_word_deferred` | 29.053 us | 3.513 us | -87.9% | 2.803 us |
| `tap_shift` | 0.036 us | 0.034 us | -5.6% | 0.030 us |
| `tap_space` | 58.426 us | 55.016 us | -5.8% | 48.018 us |
| `tap_punctuation` | 61.832 us | 51.365 us | -16.9% | 43.775 us |
| `tap_backspace_short` | 0.533 us | 0.191 us | -64.2% | 0.124 us |
| `editor_insert_end_short` | 0.557 us | 0.136 us | -75.6% | 0.111 us |
| `editor_insert_end_10k_steady` | 573.399 us | 1.032 us | -99.8% | 0.915 us |
| `editor_insert_end_10k_reset` | 733.683 us | 1.958 us | -99.7% | 1.624 us |
| `editor_backspace_end_10k_steady` | 605.429 us | 2.025 us | -99.7% | 1.740 us |
| `editor_replace_range_10k` | 598.074 us | 1.989 us | -99.7% | 1.560 us |
| `editor_move_word_left_10k` | 142.528 us | 0.178 us | -99.9% | 0.133 us |
| `editor_word_delete_start_10k` | 150.228 us | 20.403 us | -86.4% | 17.234 us |
| `word_start_10k` | 912.612 us | 18.666 us | -98.0% | 18.007 us |
| `text_cp_index_10k` | 117.585 us | 18.877 us | -83.9% | 16.529 us |
| `text_char_slice_10k` | 148.086 us | 12.777 us | -91.4% | 11.155 us |
| `text_lower_10k` | 390.396 us | 375.099 us | -3.9% | 340.667 us |
| `text_upper_10k` | 430.223 us | 352.710 us | -18.0% | 334.282 us |
| `layout_build_ru` | 3.541 us | 2.911 us | -17.8% | 2.682 us |
| `layout_nearest_ru` | 0.269 us | 0.232 us | -13.8% | 0.212 us |
| `layout_key_by_label_ru` | 0.057 us | 0.044 us | -22.8% | 0.039 us |
| `emoji_search_heart` | 555.103 us | 155.293 us | -72.0% | 143.601 us |
| `emoji_rule_for_word` | 1.456 us | 1.218 us | -16.3% | 1.078 us |
| `emoji_index_load` | 11.040 ms | 6.778 ms | -38.6% | 6.067 ms |
| `context_correction_offer` | 38.715 ms | 179.299 us | -99.5% | 166.907 us |
| `persist_serialize` | 22.258 us | 5.053 us | -77.3% | 4.775 us |
| `persist_apply` | 3.961 us | 3.802 us | -4.0% | 3.376 us |
| `ffi_state_json` | 60.900 us | 34.230 us | -43.8% | 19.806 us |
| `ffi_fast_state_json` | 10.409 us | 7.884 us | -24.3% | 7.328 us |
| `ffi_fast_delta_json` | 13.277 us | 15.740 us | +18.6% | 7.677 us |
| `ffi_state_export` | 22.965 us | 10.726 us | -53.3% | 9.379 us |
| `ffi_import_state` | 29.611 us | 27.508 us | -7.1% | 27.156 us |
| `ffi_layout_json` | 30.837 us | 34.082 us | +10.5% | 27.826 us |
| `ffi_emoji_search` | 483.632 us | 168.982 us | -65.1% | 144.168 us |
| `ffi_tap_deferred` | 15.279 us | 9.982 us | -34.7% | 9.923 us |
| `ffi_tap_deferred_delta` | 24.884 us | 10.294 us | -58.6% | 9.247 us |

The deferred tap path is the Android fast path: single-key dispatch drops to
about 0.24 us and a six-letter word to 3.5 us. The eager path still pays
dictionary fuzzy candidate refresh (owned elsewhere). `tap_space` and
`tap_punctuation` remain dominated by previous-word fuzzy lookup in the
dictionary layer. The large editor wins are on 10k-character fields: appends
and backspaces previously copied/snapshotted the whole text on every key;
they are now O(1) plus UTF-8 boundary work. Context-correction scoring
previously cloned the 60k-word RNW2 model per call; it now borrows the model
through the whole scoring path.

FFI/JSON dedicated 20-repeat medians (same host, same two cdylibs):

| scenario | before median | after median | change | after min |
|---|---|---|---|---|
| `ffi_state_json` | 29.419 us | 15.009 us | -49.0% | 13.599 us |
| `ffi_fast_state_json` | 9.324 us | 6.764 us | -27.5% | 6.576 us |
| `ffi_fast_delta_json` | 9.104 us | 6.920 us | -24.0% | 6.704 us |
| `ffi_state_export` | 19.084 us | 8.477 us | -55.6% | 8.332 us |
| `ffi_import_state` | 25.530 us | 24.581 us | -3.7% | 24.375 us |
| `ffi_layout_json` | 27.671 us | 25.348 us | -8.4% | 24.895 us |
| `ffi_emoji_search` | 430.752 us | 127.711 us | -70.4% | 125.807 us |
| `ffi_tap_deferred` | 7.660 us | 4.066 us | -46.9% | 3.981 us |
| `ffi_tap_deferred_delta` | 12.691 us | 8.509 us | -33.0% | 8.419 us |

The full `ffi_fast_delta_json` median in the mixed 7-repeat run above was
noisy; the dedicated 20-repeat run shows the append-prefix delta path at
6.9 us versus 9.1 us before. Payload sizes recorded by the harness:
`state_json_bytes=1815`, `fast_state_json_bytes=330`,
`fast_delta_json_bytes=334`, `export_state_bytes=958`,
`layout_json_bytes=3581`.

Note: the locally built desktop cdylib is only a benchmark target for the
C ABI; Android APK/Gradle/JUnit work still runs in CI.

## CI benchmark workflow (`workflow_dispatch`)

`.github/workflows/bench.yml` runs benchmarks on a clean free GitHub-hosted
`ubuntu-24.04` runner, without touching the developer machine. It is manual
only (`workflow_dispatch`) and builds the CLI plus the desktop cdylib.

Inputs:
- `suite`: `both` (default), `engine`, or `interaction`
- `repeats`: measured repetitions (default `7`)
- `warmup`: unmeasured warmup passes (default `1`)
- `compare_ref`: optional git ref (for example `dev` or a commit SHA) built and
  benchmarked in the same job as `baseline` before/alongside the current ref
- `threshold_pct`: optional regression threshold for `tools/ci/bench_trend.py`.
  Leave empty for report-only output; set it together with `compare_ref` to
  turn the trend step into a gate (exit 2 on a regression).

The job uploads `betterkb-bench-results` with `current/` and, when
`compare_ref` is set, `baseline/` folders containing `engine.json`,
`engine.txt`, `interaction.json`, and `interaction.txt`, and writes the tables
to the Actions step summary. It also runs `tools/ci/bench_trend.py` over the
current and baseline folders, adds a `Benchmark trend` section to the summary,
and uploads `bench-artifacts/trend.json`.

```bash
# Current branch only
gh workflow run bench.yml --ref <branch> -f suite=both -f repeats=7

# Current branch compared with dev in one job (report-only trend)
gh workflow run bench.yml --ref <branch> -f compare_ref=dev -f repeats=7

# Same comparison as an optional threshold gate
gh workflow run bench.yml --ref <branch> -f compare_ref=dev -f repeats=7 -f threshold_pct=30
gh run watch "$(gh run list --workflow bench.yml --limit 1 --json databaseId -q '.[0].databaseId')"

# Download the JSON/text artifacts
gh run download <run-id> -n betterkb-bench-results -D /tmp/bench-results
```

### Trend and gate results (`tools/ci/bench_trend.py`)

`tools/ci/bench_trend.py` reads benchmark artifacts and diagnostic logs and
prints one comparison table. It accepts files or directories for `--current`
and optional `--baseline`, and scans `.json`, `.log`, and `.txt` files in a
directory. Use it to compare `bench.yml` `current/` and `baseline/` folders,
`android-bench.yml` `current-bench.log` and `baseline-bench.log` files, or
pulled debug logs with `betterkb.perf` timings.

Rows are grouped by metric prefix:

| prefix | unit | source and interpretation |
|---|---|---|
| `engine.*` | ms | `engine.json` median and p95 from `bench_engine.py`. Process scenarios keep a 2 ms noise floor, in-process scenarios 0.02 ms. |
| `interaction.*` | us | `interaction.json` median and p95 from `bench_interaction.py`. 5 us noise floor. |
| `android.*` | us | Per-iteration time from `BKB_BENCH` instrumentation log lines. 1 us noise floor. |
| `perf.*` | ms or us | Median and p95 from `betterkb.perf` debug logs. `bg`, `refresh`, `tap_native`, `tap_act`, and `ui_tap` are ms; `p`, `z`, `c`, `r`, `f` are us from `candidates.blood` (`(ns delta) / 1000`), the candidate refresh phases: prefix lookup, fuzzy append, corrected candidates and row enforcement, rerank, then filter/limit/context fix. Floors are 1 ms for ms fields and 50 us for `p/z/c/r/f`. Pass a debug export directory or merged log to inspect a phone/e2e run. |

The table marks each selected statistic (`--stat median|p95|both`, default
median). `delta` is `(current - baseline) / baseline`; a negative delta is an
improvement. `REGRESSION` appears when current exceeds
`baseline * (1 + threshold_pct / 100)` and the absolute delta is above the
kind noise floor. Missing baseline metrics are failures; metrics only in the
current run are marked `new`. The default is report-only (exit 0). Pass
`--gate` to exit 2 on a regression; a gate requires `--baseline`. Without a
baseline the table reports current values with status `no_baseline`.

```bash
# Offline self-test (also run by ci.yml and bench.yml)
python3 tools/ci/bench_trend.py --self-test

# Compare downloaded bench.yml artifacts
python3 tools/ci/bench_trend.py \
  --current /tmp/bench-results/current \
  --baseline /tmp/bench-results/baseline \
  --stat median --out trend.json --summary "$GITHUB_STEP_SUMMARY"

# Optional gate against a baseline directory or JSON file
python3 tools/ci/bench_trend.py --current /tmp/android-bench \
  --baseline /tmp/android-baseline --threshold-pct 30 --gate

# Analyze pulled debug/perf logs (trend only)
python3 tools/ci/bench_trend.py --current betterkb-logs --out trend.json
```

On shared runners use `compare_ref=dev` so baseline and current run in the same
job, prefer medians over a single run, and treat small `p/z/c/r/f` changes as
noise. The optional gate is intended for stable scenarios or dedicated runner
capacity, not as a default requirement on every pull request.

## Android instrumentation benchmark workflow (`workflow_dispatch`)

`.github/workflows/android-bench.yml` runs Java/Kotlin instrumentation
benchmarks on a free GitHub-hosted `ubuntu-24.04` emulator (API 35
`google_apis` x86_64 with KVM), so Android-layer measurements do not run on
the developer machine. It is manual only (`workflow_dispatch`).

Inputs:
- `bench_class`: instrumentation test class to run, for example
  `ru.betterkb.mobile.bench.EngineBridgeBenchTest` or
  `ru.betterkb.mobile.bench.UiPipelineBenchTest`
- `compare_ref`: optional git ref whose debug APK is installed after the
  current APK and measured by the same current test APK in the same emulator
  session

The job builds the current debug + androidTest APKs, optionally builds the
compare-ref debug APK, starts the emulator, runs `adb shell am instrument` for
the class, and collects `BKB_BENCH` lines written through
`ru.betterkb.mobile.bench.BenchReport.record(scenario, iterations, totalNs)`.
Artifacts `betterkb-android-bench-results` contain `current-bench.log`,
`current-instrument.txt`, and for a compare ref `baseline-bench.log`,
`baseline-instrument.txt`, plus `trend.json` from
`tools/ci/bench_trend.py`. Benchmark tests must use only public APIs that
exist on `dev` so the same test APK can run against the baseline app APK.

```bash
gh workflow run android-bench.yml --ref <branch> \
  -f bench_class=ru.betterkb.mobile.bench.EngineBridgeBenchTest \
  -f compare_ref=dev
gh run download <run-id> -n betterkb-android-bench-results -D /tmp/android-bench
```
