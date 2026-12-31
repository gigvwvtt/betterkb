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
| `next_word_prediction` | refresh next-word candidates after `я ` | 30 |
| `emoji_search` | emoji keyword search for `heart`, limit 20 | 100 |
| `layout_render` | render RU layout rows | 500 |
| `state_serialize` | `kb.persist.serialize` keyboard state | 100 |

## Baseline

`tools/perf/baseline.json` was measured on 2026-12-31 on this host:

- OS: Linux 7.3.11-arch1-2 x86_64, 8 logical CPUs
- Blood: 0.0.28
- Python: 3.14.10
- Command: `python3 tools/bench_engine.py ./build/betterkb --repeats 7 --warmup 1 --out tools/perf/baseline.json`
- Binary: `blood build app/betterkb -o build/betterkb`

The baseline was recorded before the gesture/dictionary engine changes merged
in PR #6 (`e0bf6a1`, `d332c39` and related commits). Re-measure on the same
host before comparing after engine work; numbers below describe that earlier
binary, not a fresh run on the current `dev`.

| scenario | kind | median ms | p95 ms | min ms | max ms |
|---|---|---|---|---|---|
| startup_version | process | 1.1731 | 2.9575 | 0.9647 | 2.9575 |
| engine_load_next_word | process | 652.3116 | 724.3590 | 599.7435 | 724.3590 |
| cli_autocorrect_veerom | process | 739.3061 | 802.0542 | 606.7185 | 802.0542 |
| cli_layout_ru | process | 633.6295 | 690.6623 | 590.9840 | 690.6623 |
| tap_typing_deferred_candidates | in_process | 0.0974 | 0.1246 | 0.0819 | 0.1246 |
| tap_typing_eager_candidates | in_process | 0.2835 | 0.3056 | 0.2339 | 0.3056 |
| candidate_refresh | in_process | 0.0314 | 0.0432 | 0.0295 | 0.0432 |
| autocorrect_veerom | in_process | 1.1769 | 1.3209 | 1.0732 | 1.3209 |
| swipe_rabota | in_process | 13.6488 | 16.1057 | 12.4026 | 16.1057 |
| swipe_privet | in_process | 16.6351 | 23.5872 | 15.3408 | 23.5872 |
| swipe_mama | in_process | 8.9234 | 9.2180 | 8.0725 | 9.2180 |
| swipe_papa | in_process | 9.1578 | 10.4763 | 8.4020 | 10.4763 |
| next_word_prediction | in_process | 4.3764 | 5.4501 | 4.1585 | 5.4501 |
| emoji_search | in_process | 0.4429 | 0.5637 | 0.4201 | 0.5637 |
| layout_render | in_process | 0.0035 | 0.0060 | 0.0033 | 0.0060 |
| state_serialize | in_process | 0.0090 | 0.0160 | 0.0089 | 0.0160 |

The deferred tap path is about 3x faster than eager per-tap candidate
refresh in this run. Swipe timing depends on the word and its candidate set.
Process load (`next`, `autocorrect`, `layout`) is roughly 0.6-0.7 seconds per
CLI invocation because each command reloads the dictionaries and models.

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
