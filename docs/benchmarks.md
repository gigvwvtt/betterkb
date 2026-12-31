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

| scenario | kind | median ms | p95 ms | min ms | max ms |
|---|---|---|---|---|---|
| startup_version | process | 0.8804 | 1.9676 | 0.7472 | 1.9676 |
| engine_load_next_word | process | 499.2685 | 502.9148 | 489.2255 | 502.9148 |
| cli_autocorrect_veerom | process | 500.0483 | 520.9007 | 492.0216 | 520.9007 |
| cli_layout_ru | process | 521.6470 | 542.0574 | 495.7530 | 542.0574 |
| tap_typing_deferred_candidates | in_process | 0.0809 | 0.1201 | 0.0713 | 0.1201 |
| tap_typing_eager_candidates | in_process | 0.2070 | 0.2167 | 0.1963 | 0.2167 |
| candidate_refresh | in_process | 0.0273 | 0.0362 | 0.0264 | 0.0362 |
| autocorrect_veerom | in_process | 0.9569 | 1.0778 | 0.9338 | 1.0778 |
| swipe_rabota | in_process | 10.7380 | 11.1368 | 10.2085 | 11.1368 |
| swipe_privet | in_process | 12.1420 | 13.7770 | 11.8055 | 13.7770 |
| swipe_mama | in_process | 6.2473 | 6.8460 | 6.0613 | 6.8460 |
| swipe_papa | in_process | 6.7044 | 7.1928 | 6.3129 | 7.1928 |
| next_word_prediction | in_process | 3.0088 | 3.7434 | 2.9021 | 3.7434 |
| emoji_search | in_process | 0.3526 | 0.3800 | 0.3484 | 0.3800 |
| layout_render | in_process | 0.0030 | 0.0035 | 0.0028 | 0.0035 |
| state_serialize | in_process | 0.0077 | 0.0097 | 0.0077 | 0.0097 |

The deferred tap path is about 2.5x faster than eager per-tap candidate
refresh in this run. Swipe timing depends on the word and its candidate set.
Process load (`next`, `autocorrect`, `layout`) is roughly 0.5 seconds per CLI
invocation because each command reloads the dictionaries and models.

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
samples in JSON. CI runs only `--self-test`; run the full benchmark before and
after engine changes on the same host and compare medians.
