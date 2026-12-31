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

## Baseline

`tools/perf/baseline.json` was measured on 2026-12-31 on this host:

- OS: Linux 7.3.11-arch1-2 x86_64, 8 logical CPUs
- Blood: 0.0.28
- Python: 3.14.10
- Command: `python3 tools/bench_engine.py ./build/betterkb --repeats 5 --warmup 1 --out tools/perf/baseline.json`
- Binary: `blood build app/betterkb -o build/betterkb`

The baseline was refreshed after the data-path optimizations (dictionary index,
next-word clone removal, swipe shape reuse, emoji loader). Fast typing refreshes
still compute up to 6 candidates; the full 20 are expanded only when the user
flicks the candidate strip or opens the candidate popover. The host was busy
with other test jobs during this refresh, so process-load wall times are noisy.

| scenario | kind | median ms | p95 ms | min ms | max ms |
|---|---|---|---|---|---|
| startup_version | process | 2.4611 | 4.3811 | 2.1392 | 4.3811 |
| engine_load_next_word | process | 777.0197 | 996.9864 | 675.1652 | 996.9864 |
| cli_autocorrect_veerom | process | 689.8852 | 1064.1175 | 669.1413 | 1064.1175 |
| cli_layout_ru | process | 696.8663 | 720.3715 | 673.8679 | 720.3715 |
| tap_typing_deferred_candidates | in_process | 0.2389 | 0.2649 | 0.2183 | 0.2649 |
| tap_typing_eager_candidates | in_process | 0.6606 | 0.7484 | 0.6417 | 0.7484 |
| candidate_refresh | in_process | 0.0777 | 0.0862 | 0.0654 | 0.0862 |
| autocorrect_veerom | in_process | 0.2992 | 0.3725 | 0.2616 | 0.3725 |
| swipe_rabota | in_process | 9.6807 | 9.7427 | 9.3827 | 9.7427 |
| swipe_privet | in_process | 10.6163 | 11.2199 | 10.3982 | 11.2199 |
| swipe_mama | in_process | 4.1470 | 4.7718 | 3.6254 | 4.7718 |
| swipe_papa | in_process | 4.0591 | 4.5590 | 3.8793 | 4.5590 |
| swipe_match_rabota | in_process | 10.0058 | 10.3313 | 9.6403 | 10.3313 |
| next_word_prediction | in_process | 0.0148 | 0.0174 | 0.0123 | 0.0174 |
| nextword_predict_ru | in_process | 0.0080 | 0.0146 | 0.0075 | 0.0146 |
| nextword_model_next | in_process | 0.0022 | 0.0037 | 0.0016 | 0.0037 |
| nextword_load_ru | in_process | 64.9363 | 95.9803 | 59.9768 | 95.9803 |
| emoji_search | in_process | 0.8897 | 1.0819 | 0.8452 | 1.0819 |
| emoji_load_index | in_process | 8.6893 | 9.9836 | 8.1093 | 9.9836 |
| dictionary_prefix_ru | in_process | 0.0029 | 0.0033 | 0.0027 | 0.0033 |
| dictionary_fuzzy_candidate | in_process | 0.2399 | 0.2706 | 0.1856 | 0.2706 |
| dictionary_fuzzy_10k | in_process | 0.1837 | 0.3371 | 0.1408 | 0.3371 |
| dictionary_fuzzy_50k | in_process | 0.3338 | 0.5741 | 0.2240 | 0.5741 |
| dictionary_fuzzy_full | in_process | 0.5967 | 1.2699 | 0.4031 | 1.2699 |
| dictionary_load_ru | in_process | 501.7151 | 711.0212 | 489.7000 | 711.0212 |
| dictionary_load_en | in_process | 65.4507 | 97.4981 | 56.3543 | 97.4981 |
| layout_render | in_process | 0.0088 | 0.0138 | 0.0060 | 0.0138 |
| state_serialize | in_process | 0.0343 | 0.0574 | 0.0265 | 0.0574 |

The deferred tap path is about 2.8x faster than eager per-tap candidate
refresh in this run. Swipe timing depends on the word and its candidate set.
Process load (`next`, `autocorrect`, `layout`) is roughly 0.5-0.7 seconds per
CLI invocation because each command reloads the dictionaries and models.

## Dictionary fuzzy index design

`Dict.suggest_fuzzy` keeps UTF-8 byte-level capped OSA distance and the original
frequency-order scan limit / 400-scan early stop, so results are unchanged for
the same arguments. Lookup uses character-length buckets plus two 64-bit
character masks (presence and repeat) as a safe lower bound on byte edit
distance, then verifies candidates with a fixed-buffer byte DP. `Entry.code_off`
and `Dict.codes` also store alphabet indices for swipe shapes.

Prototypes on the Russian dictionary (132,762 eligible entries of 232,762):

| design | index size / build evidence | query evidence | verdict |
|---|---|---|---|
| original full frequency scan | 0 | 18-25 ms full radius 2; 699 us candidate scan | baseline |
| SymSpell symmetric-delete | depth 1: 1.14M signatures / 1.28M postings; depth 2: 4.84M signatures / 6.12M postings (Python prototype, 2.7 s / 16.1 s build) | depth 2 returns 4-460 ids | rejects: depth 2 memory/build too high, depth 1 misses radius 2 |
| character trie + Levenshtein walk | 257k nodes (~5 MB arrays) but +228-382 ms Blood load (linear insert / temporary hash edge map) | 1.5-2.9 ms full radius 2 | rejects: load overhead too high |
| n-gram inverted index | trigrams: 10,947 keys / 1.16M postings, 1.5 s Python build | 3.3k-11k candidates per radius-2 query | rejects: heavier load and more verification work than masks |
| length buckets + 2-layer character masks | ~3.2 MB for eligible ids/masks + eligible order; load cost in noise | 0.18-0.60 ms candidate/full radius 2 (4-59x scan speedup) | chosen |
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
