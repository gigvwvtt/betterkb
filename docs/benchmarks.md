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

The baseline was refreshed after the backend/frontend refactors and lazy
20-candidate expansion (dev after PR #12). Fast typing refreshes still compute
up to 6 candidates; the full 20 are expanded only when the user flicks the
candidate strip or opens the candidate popover.

| scenario | kind | median ms | p95 ms | min ms | max ms |
|---|---|---|---|---|---|
| startup_version | process | 0.8849 | 0.9762 | 0.7599 | 0.9762 |
| engine_load_next_word | process | 483.6736 | 489.0670 | 473.8479 | 489.0670 |
| cli_autocorrect_veerom | process | 484.1414 | 517.1581 | 476.7880 | 517.1581 |
| cli_layout_ru | process | 582.6429 | 617.1079 | 501.7029 | 617.1079 |
| tap_typing_deferred_candidates | in_process | 0.0931 | 0.1398 | 0.0838 | 0.1398 |
| tap_typing_eager_candidates | in_process | 0.2618 | 0.3649 | 0.2417 | 0.3649 |
| candidate_refresh | in_process | 0.0359 | 0.0418 | 0.0340 | 0.0418 |
| autocorrect_veerom | in_process | 0.9454 | 1.1031 | 0.9202 | 1.1031 |
| swipe_rabota | in_process | 10.9338 | 17.0862 | 10.1629 | 17.0862 |
| swipe_privet | in_process | 13.2198 | 16.6820 | 11.8177 | 16.6820 |
| swipe_mama | in_process | 6.7560 | 8.8871 | 6.2812 | 8.8871 |
| swipe_papa | in_process | 6.8798 | 8.0108 | 6.5622 | 8.0108 |
| next_word_prediction | in_process | 3.1760 | 4.5241 | 2.9231 | 4.5241 |
| emoji_search | in_process | 0.3482 | 0.3965 | 0.3408 | 0.3965 |
| layout_render | in_process | 0.0029 | 0.0037 | 0.0026 | 0.0037 |
| state_serialize | in_process | 0.0135 | 0.0246 | 0.0133 | 0.0246 |

The deferred tap path is about 2.8x faster than eager per-tap candidate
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
