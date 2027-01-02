# Shape/tap likelihood module

Status: experimental, not wired into production scoring. The evaluator lives in
`pkg/kb/keyboard/shape_likelihood.blood` and has deterministic tests in
`pkg/kb/keyboard/tests/shape_likelihood_tests.blood`. Production defaults and
scoring code are unchanged.

## Why a separate layer

Existing spatial modules answer narrower questions:

| Module | What it has | What it lacks |
|---|---|---|
| `spatial.blood` | Rounded per-letter substitution costs derived from key-center distance, used inside edit cost DP | Continuous per-candidate evidence for the actual taps of a word; offsets are reduced to one integer spatial cost |
| `spatial_gate.blood` | Hard pass/fail gate on average normalized squared tap distance (`0.35`) with optional bias or geometry adjustment | A graded candidate likelihood, per-tap geometric mean, and explicit bounded residual diagnostics |
| `tap_bias.blood` | Aggregate per-user offset estimate (mean dx/dy) | Candidate-specific offset likelihood |
| `tap_geometry.blood` | Per-key bias and scatter estimates from aggregate samples | A standalone evaluator that scores a candidate word against a tap sequence |
| `autocorrect_costs.blood` | Edit cost profile and normalized edit price | Geometry likelihood per letter |
| `autocorrect_shape_guard_tests.blood` | Caps/mixed-case/OOV shape guards | Tap geometry scoring |

So the repository had geometry-aware gate and cost primitives but no
self-contained probabilistic tap-offset likelihood layer producing a bounded
continuous score for a candidate word. This module fills that gap without
changing any existing behavior.

## Independent model

For a candidate word `w` of `n` letters and tap coordinates `(px_i, py_i)`:

1. Resolve the key rectangle `(cx_i, cy_i, width_i, height_i)` for each letter
   from `kb.layout.letter_metrics(layout, lowercased_letter)`.
2. Normalize the offset by the key size and subtract the optional bias:

   ```
   dx_i = (px_i - cx_i) / width_i - bias_x
   dy_i = (py_i - cy_i) / height_i - bias_y
   ```

   Letters without usable geometry are skipped and counted. Each offset axis is
   clamped to `[-4.0, 4.0]`; non-finite values map to the positive clamp edge
   and increment the clamp counter.
3. Standardize by per-axis Gaussian scale and form the relative per-letter
   likelihood:

   ```
   ux_i = dx_i / sigma_x
   uy_i = dy_i / sigma_y
   r2_i = ux_i^2 + uy_i^2
   log_rel_i = -0.5 * r2_i
   likelihood_i = exp(log_rel_i)
   ```

   A tap at the key center scores `1.0`; offsets decay smoothly and
   symmetrically. This is a Gaussian offset density relative to the key center,
   derived directly from the two-axis hit model, not a copy of any external
   engine formula.
4. Aggregate over matched letters:

   ```
   sum_sq    = Σ r2_i
   mean_sq   = sum_sq / matched
   log_likelihood = max(-0.5 * sum_sq, -48.0)
   likelihood = exp(log_likelihood)
   per_tap_likelihood = exp(-0.5 * min(mean_sq, 48.0))
   ```

`likelihood` is a joint relative likelihood for the whole word (useful for
equal-length candidate comparison). `per_tap_likelihood` is a geometric-mean
proxy that is less length-sensitive. `log_likelihood`, `sum_sq_x`,
`sum_sq_y`, `mean_sq`, `matched`, `skipped` and `clamped` expose the score
components for future diagnostics.

## Parameters

`ShapeLikelihoodParams` carries `sigma_x`, `sigma_y`, `bias_x`, `bias_y`.
`fresh_shape_likelihood_params()` returns zero bias and default scales.

Default sigma is `0.42` on both axes. The prior comes from the existing spatial
gate calibration: `SPATIAL_GATE_MAX_AVG_DIST2 = 0.35` is an average squared
distance over both normalized axes, so one axis carries about `0.175` variance
and `sqrt(0.175) = 0.418`, rounded to `0.42`. This is a starting prior, not a
fitted constant.

Bounds in `shape_likelihood_sanitize_params`:

| Parameter | Bounds | Fallback |
|---|---|---|
| `sigma_x`, `sigma_y` | `[0.05, 1.5]` | `0.42` for non-finite or non-positive input |
| `bias_x`, `bias_y` | `[-1.0, 1.0]` | `0.0` for non-finite input |

## Statuses and limits

`ShapeLikelihoodStatus` values and stable names:

| Status | Name | Meaning |
|---|---|---|
| `Empty` | `empty` | zero-length word |
| `LengthMismatch` | `length_mismatch` | tap array length differs from character count |
| `TooLong` | `too_long` | word exceeds `SHAPE_LIKELIHOOD_MAX_CHARS = 36` |
| `NoGeometry` | `no_geometry` | no letter resolved to a usable key rectangle |
| `Ok` | `ok` | at least one letter matched |

Computation is a single fixed loop over at most 36 letters with no allocation,
no I/O, no logging and no retained state. Results are deterministic f64
arithmetic in a fixed order. Output contains only counts and numeric
diagnostics, never word text or tap sequences.

Release silence holds by construction: the module has no log calls and is not
called from any runtime path.

## Later report-only integration and measurement

Next step is a report-only experiment outside production defaults:

1. Add an opt-in diagnostics path that evaluates typed and top candidate words
   with the tap sequence already recorded for the current word, using the
   existing gate/geometry bias values as `bias_x`/`bias_y` and default sigma.
2. Log only bounded fields: `status`, `matched`, `skipped`, `clamped`,
   `log_likelihood` rounded to fixed precision and `per_tap_likelihood`
   rounded to fixed precision, plus the candidate count. Do not log words,
   raw coordinates or tap sequences.
3. Replay a labeled RU/EN typo corpus with deterministic synthetic and
   recorded tap offsets. Compare candidate ranking with and without the
   likelihood term at several sigma values and check separation between the
   typed word and the intended correction.
4. Only after the report-only sweep shows a useful margin, evaluate a small
   linear blend in candidate ranking under an opt-in feature flag, with the
   spatial gate deciding hard rejection first. Keep defaults unchanged until
   the sweep shows no regression on the existing autocorrect scorecard.

Measurement is not done in this change; the module is pure and unintegrated.
No local builds, checks, tests or benchmarks were run. CI owns verification.

## Report-only scoring integration

Scoring now exposes opt-in, default-off variants `shape_default`, `shape_rank`
(`raw_s035` base) and `shape_rank_evshort2` (`raw_s035` plus `evshort2`
evidence guard) with `shape_weight = 0.25`. `unified_score_candidate_for_source`
evaluates `shape_likelihood_eval` against recorded `word_tap_x`/`word_tap_y`
using the active aggregate tap bias, adds the bounded per-tap log-likelihood
term (`shape_weight * ln(per_tap_likelihood)`) to the candidate total, and
emits counts-only debug fields `shape_status`, matched/skipped/clamped counts,
log likelihood, mean squared residual, per-tap likelihood, `shape_term` and
`shape_rank_delta`. When taps are absent or mismatched the module returns a
non-`ok` status and the term is exactly zero, so text-synced fixtures keep
baseline counts and production defaults (`shape_weight = 0.0`) are unchanged.
No word text or raw coordinates are logged.
