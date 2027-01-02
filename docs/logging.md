# Debug logging and observability

Debug builds keep a persistent, structured event log on the device so typing
bugs (missed autocorrect, wrong gate decisions, two-finger recovery, swipes,
hold/accent panels) can be analysed after force-stop, reboot or adb
disconnect. Release builds are silent: no files and no formatting/IO overhead.
The same pieces are the seam for future opt-in observability paths.

## Architecture

```text
Blood core (pkg/kb/logging)
  Level{debug,info,warn,error}, Field key=value, format_event, Log ring,
  Metrics (bounded counters/histograms), ObservabilityConfig, FileSink
        │
        ├── CLI/desktop: --log LEVEL [--log-file PATH] → Log ring → FileSink
        │
        └── Android FFI (app/betterkb-mobile/ffi/logging.blood)
              bkb_set_log / bkb_log_pending / bkb_log_drain
              bkb_metrics_enable / bkb_metrics_clear / bkb_metrics_snapshot
                    │
                    ▼
        ru.betterkb.mobile.logging.DebugLog (debug-only gate: BuildConfig.DEBUG)
              │  bounded queue + background thread "betterkb-log"
              ├── LogcatSink        → logcat tag betterkb.perf
              ├── DebugLogFileSink  → filesDir/logs/betterkb-perf-YYYY-MM-DD.log
              └── DebugMetrics      → bounded counters/histograms in snapshot
                    │
                    ▼
        DebugLogExport (debug-only) → externalFilesDir/debug-logs
```

- **`pkg/kb/logging/logging.blood`** owns levels, key=value field formatting,
  the bounded in-memory `Log` ring, `Log.emit` / `Log.emit_with` callback
  sink and `Log.drain_*`. Disabled logs return after a single boolean check
  before formatting or allocating. `Log` is single-owner; Android/FFI access
  is serialized by the engine box lock. An enabled log also owns a bounded
  `Metrics` catalog and records one counter per emitted `src.event`.
- **`pkg/kb/logging/metrics.blood`** owns the bounded counters/histograms
  (`count/min/max/sum/avg` per named metric, fixed capacity, dropped-name
  counter) and the `metric name=...` snapshot format. Default capacity is 512
  names so the finite autocorrect gate catalog fits beside existing metrics.
  Disabled metrics are a single boolean check and never allocate.
- **`pkg/kb/logging/observability.blood`** is the structured sink/level config
  seam (`SinkKind`, `SinkSpec`, `ObservabilityConfig`) for future opt-in sinks.
  Existing debug file/logcat paths are still driven by `DebugLog`; release
  builds keep `observability_disabled()` and never enable a sink.
- **`pkg/kb/logging/file_sink.blood`** is the local rotating `FileSink` for
  CLI/desktop and tests. Every filesystem error is caught and returned as
  `false`; logging never breaks the engine.
- **`app/betterkb-mobile/ffi/logging.blood`** exposes log control, a bounded
  newline drain and metrics snapshot/clear/enable. Existing ABI exports are
  unchanged; call sites in the engine emit to `k.log` only when `Log.wants`
  says the level is enabled.
- **Android `logging/` package** has `DebugLog` (facade + background worker),
  `DebugLogConfig` (enable flag, minimum level, directory, prefix, 2 MiB/file,
  5 files, queue capacity), `LogSink` interface, `LogcatSink`,
  `DebugLogFileSink`, `LogFormatter`, `LogEvent`, `LogLevel`, `DebugMetrics`
  (thread-safe bounded counters/histograms), `DebugLogExportCopier` (pure-Java
  export copy) and `DebugLogExport` (debug-only external-files export),
  `DebugLogRedactor`, `DebugLogCrypto`, `DebugLogArchiveBuilder`,
  `DebugLogSharePolicy` and `DebugLogShare` (debug-only external share flow).
  The only build gate is `BuildConfig.DEBUG` in `DebugLog`/`DebugMetrics` and
  the share flow; adding a future sink or opt-in level does not touch call
  sites. Debug builds fan out to logcat and the private file sink; release
  builds return immediately.

The file sink is append-only and daily:
`filesDir/logs/betterkb-perf-YYYY-MM-DD.log`, with size rotation to
`.1.log`, `.2.log`, ... and a retention cap of the newest 5 matching files.
Writes happen on the background `betterkb-log` thread through a buffered
writer and are flushed per batch; a full queue drops events and increments a
counter instead of blocking the UI/IME thread. Storage full/unavailable and
sink exceptions are swallowed.

Session start writes a header line with timestamp, app version/build, device
model, API level, system language, UI language, theme, layout size/one-handed
settings and boxed-keys state; a stop marker is written on shutdown.

## std.Log adapter

`pkg/kb/logging/std_log.blood` adds a lexical `std.Log` layer over the existing
`Log` facade. New engine code can use `std.Log.debug/info/warn/error`,
`std.Log.span`/`span_at`/`with_span` and borrowed `std.log.Field` values while
the adapter forwards into the same bounded ring, key=value formatter and metrics
catalog. The existing `Log`, `Metrics`, `FileSink`, `Observability`, FFI drain
exports and Android `DebugLog` path stay unchanged.

Use the adapter at the call boundary:

```blood
let log = kb.logging.configured(.Debug, 256)
let sink = kb.logging.StdLogSink.new(move log)
provide { kb.logging.StdLog(sink) } {
    std.Log.log(.Debug, "typing", "tap", [.Str("label", "п")])
    let s = std.Log.span_at(.Info, "svc", .None, "load")
    s.end_with(.Ok, [])
}
let log = kb.logging.StdLogSink.take(move sink)
```

`StdLogSink` is a shared handle because `std.Log` is `shareable`. It owns one
`Log` behind a mutex; provide the layer at the operation boundary and restore
the single-owner value with `StdLogSink.take` after the block. Do not store
`std.Log`, a `Span`, or a live provider inside `Keyboard` or `std.hot` state.
The adapter uses no `std.sys.Clock`, `std.sys.Env` or `std.sys.Stdio`
capability, so the `pkg/kb` capability profile remains `caps: [.Fs]`. Span
durations use the monotonic `std.perf.now_ns()`.

Mapping from `std.Log` to the existing key=value wire:

| std.Log input | Existing log output |
|---|---|
| `level` | `lvl=debug|info|warn|error`; `Trace` folds to `debug` |
| `target` | `src=<target>` (`src=""` when target is empty) |
| `msg` (events) | `ev=<msg>` |
| borrowed `std.log.Field` | the same key and typed value in `Field` form |
| `span_at`/`with_span` begin | `ev=span.begin` plus `name=<span name>` and begin fields |
| `span.end`/`end_with` | `ev=span.end` plus `name`, `status=unset|ok|error`, `duration_ns` and end fields |
| failed `with_span` body | end status `error`, matching `SpanStatus.Error` |

Every emitted event still increments the existing `src.event` counter in
`Metrics`; span lines increment `src.span.begin` and `src.span.end`. Field
conversion happens only after the existing `Log.wants` level check, so a
disabled log returns after a boolean check and performs no formatting or
heap allocation. `Log` remains the single-owner hot-state value; the adapter
is additive and old call sites keep their exact wire output.

Tests adopt `std.Log.Sim` directly (`provide { std.Log.Sim }`) and inspect
captures with `std.sim.Log.records/events/spans/drain/clear/len/set_min_level`.
Each `provide` creates fresh deterministic state with IDs starting at 1 and
`ts_ns`/`duration_ns` left at 0, so tests can assert levels, fields, nested
spans, failure status and isolation without a production drain. Adapter tests
wrap a configured `Log` with `StdLogSink.new` and assert the same key=value
lines and metrics snapshot.

To enable debug logs, start the CLI with `--log debug [--log-file PATH]`, or
on a debug Android build call `bkb_set_log(h, "debug", capacity)` and drain
with `bkb_log_drain`. Useful greps are `src=typing ev=tap`,
`src=autocorrect ev=decision`, `src=autocorrect ev=spatial_gate`,
`family="`, `ev=span.begin`, `status="error"`, `metric name=` and
`metric name=autocorrect.gate.` in `bkb_metrics_snapshot` output or exported
log files. Gate attribution metrics are recorded only when debug logging is
enabled (for example `--log debug` on the CLI or `bkb_set_log(h, "debug",
capacity)` on Android); an info-level or disabled log keeps the metrics
snapshot empty. The
`betterkb analyze-logs` accepts the merged key=value lines and metrics
snapshots unchanged (see [Analysis report](#analysis-report)).

Call-site migration is intentionally incremental. `kb.keyboard.log_event_std`
is the representative seam; existing `log_event` and direct `Log.emit` callers
are unchanged. Follow-up candidates are state change events in `state.blood`,
`preferences.blood` and `input_policy.blood`; typing and autocorrect events in
`typing.blood` and `autocorrect.blood`; candidate refresh in `candidates.blood`;
gesture events in `gestures.blood`; loader and context-model events in
`loading.blood` and `prediction.blood`; and CLI/FFI configuration events. Each
migration keeps the same source, event name and field names.

## Diagnostics in Blood core

The existing `perf` JSON field keeps its ABI and meaning. When debug logging is
enabled, structured events flow through `kb.logging`:

- `src=candidates ev=refresh` — gate, typed word, limit, expanded, raw/corr/
  rerank/candidate counts, visible `split` suggestion count (`split=`), candidate
  list, perf components. When a missing-space split stays in the strip, metric
  `candidates.split_shown` counts the refresh (debug only).
- `src=autocorrect ev=decision` — typed word, known flag, typed/candidate
  counts, max distance, candidate, cost, gate reason (`known_common`,
  `count_gate`, `confidence_gate`, `blocked`, `same`, `prefix_drop_guard`, ...),
  `pipeline` (`precheck`, `hard_guard`, `candidate_generation`, `policy`,
  `ranking`, `commit`), `stage` (the concrete branch such as `known_guard`,
  `morph_early`, `morph_post_candidate`, `morph_no_candidate`, `tier1`, `deep`,
  `split`, `neighbor`, `tier2`, `context_resolved`, `policy_reject`) and
  accepted flag, `feature_profile` (`legacy`/`safe`/`balanced`/`custom`)
  and `features` (`deep_scan=1,known_weak_kept=1,verb_guard=1,ru_yo_fold=1`
  by default). `prefix_drop_guard` marks a RU candidate that would drop the
  `вы-` prefix and change the word to its antonym. `morph_known_keep` marks a
  protected known word kept instead of rewriting it to another form of the
  same stem; metric `autocorrect.morph_known_keep` counts those suppressions.
  `all_caps_abbrev` marks a short all-caps acronym kept by the shape guard
  (metric `autocorrect.guard.all_caps_abbrev`); `proper_like_oov` marks a
  short OOV token whose only candidate is one non-adjacent vowel substitution
  away, kept as proper-name-like (metric `autocorrect.guard.proper_like_oov`);
  `short_length_edit` marks a short OOV token (<= 5 letters) kept because the
  selected candidate both changes length and needs at least two edits
  (metric `autocorrect.guard.short_length_edit`). `context_resolved` marks an
  accepted OOV correction whose rival-margin abstention was resolved by strong
  next-word context. `same_length_neighbor` and `split` mark accepted fallback
  paths. A rejected split or neighbor attempt updates the decision candidate
  and reason from the fallback, except when tier 1 already stopped on a hard
  guard reason (`short_length_edit`, `proper_like_oov`, `blocked`,
  `prefix_drop_guard`, `multiword_guard`, `phrase_guard`,
  `morphology_guard`, `safety_guard`); that guard reason stays on the decision.
  A safety-guard rejection is terminal and does not fall through to split,
  neighbor or tier-2 candidate stages. The line also carries attribution
  fields `family`, `decision` (the `gate` reason code), `outcome`
  (`accepted`/`kept`), `typed_len` and `cand_len`; none are raw text. Every
  `ev=decision` records `autocorrect.gate.final.<decision>` when debug logging
  is active.
- **Autocorrect gate attribution** (debug only, release-silent): the
  bounded family/decision counters live at
  `autocorrect.gate.<family>.<decision>` in the metrics snapshot. Families
  and finite decision codes:
  - `shape` (`accepted`, `empty`, `digit`, `non_letter`, `mixed_case`,
    `all_caps_abbrev`), `precheck_empty.empty`,
    `user_fixed.blocked|accepted`, `typo_guard.blocked|accepted|disabled`,
    `url_or_path.blocked|accepted` and `spatial` (`bypass`, `raw_block`,
    `geometry_block`, `habits_block`, `bias_block`, `adapt_block`,
    `habits_saved`, `geometry_saved`, `bias_saved`, `adapt_saved`,
    `geometry_envelope`, `geometry_applied`, `habits_applied`,
    `bias_applied`, `raw_allow`). A blocked spatial precheck emits
    `src=autocorrect ev=spatial_gate` with `gate="spatial_gate"`,
    `decision`, `raw_allowed`, `allowed`, `bias_active`, `geometry_enabled`,
    `geometry_used`, `geometry_envelope`, `habits_enabled`, `habits_used`,
    `samples` and `lang`; no typed word is included.
  - `known_guard` (`user`, `zero`, `common`, `candidate_weak`,
    `candidate_moderate`, `rewrite`, `short`, `weak`, `rare`, `valid`, `cost`,
    `policy_other`) and `learned_choice.accepted`.
  - candidate selection guards: `word_allowed.blocked`,
    `candidate_guard.prefix_protect|multiword_protect`,
    `prefix_guard.prefix_drop`,
    `phrase_guard.too_short|consecutive_single|space_edit_cap|weak_language|
    next_word_weak|russian_split|phrase_shape`,
    `unified_hard.length_diff|cost_limit_weighted|cost_limit_known|
    known_valid|known_short_kept|known_weak_kept|known_rare_kept|
    distant_edits_short|distant_edits_avg`, `feedback.suppressed` and
    `selection.accepted`. Policy rejections record
    `policy.length_diff|cost_limit_weighted|cost_limit_known|rank_zero|
    rank_neighbor|rank_split_boundary|rank_split_clean|rank_plain|
    freq_neighbor|freq_split_boundary|freq_split_clean|freq_plain|
    distant_edits_short|distant_edits_avg|weak_evidence|low_confidence|
    known_valid|known_short_kept|known_weak_kept|known_rare_kept`.
  - generation stages `tier1`, `deep`, `split`, `neighbor`, `tier2` with
    `accepted`, `zero_hits`, `rejected` and `skipped_<reason>` (`pool`,
    `not_needed`, `short`, `lang`, `candidate_found`, `terminal_reason`,
    `feature_disabled`); pool decisions `pool.cap_shallow|cap_deep|
    cap_neighbor|cap_split|cap_tier2|dropped_cap|time_budget_elongation|
    time_budget_tier1|time_budget_deep|time_budget_neighbor|
    time_budget_split|time_budget_tier2|empty|within_budget`; and deferred
    decisions `deferred.accepted|kept|winner_none|winner_tier1|winner_deep|
    winner_split|winner_neighbor|winner_tier2`.
  - scoring and context: `ctx_gate.inactive|aux_neutral|neg_clamp|pass`,
    `scoring_gate.below_margin|threshold_ok|below_rival_margin|rival_ok|
    runner_missing`, `evidence_guard.<guard-reason>`, `context_gate.resolved|
    no_model|no_candidate|no_alternative|known_skip|no_context|
    too_few_candidates`, `feature.enabled|disabled` and
    `final.<decision>`. Decision codes are finite; raw typed, candidate or
    context text never enters a metric name or a new field. Metrics are
    recorded only when debug logging is enabled, so off/info logs and release
    builds stay silent.
- `src=autocorrect ev=candidate_trace` also carries `family`, `decision`,
  `value` and `limit` for the exact guard/detail branch (for example
  `policy` with `rank_plain`, or `unified_hard` with `known_short_kept`).
  `ev=availability` adds `deep_skip`, `split_skip`, `neighbor_skip` and
  `tier2_skip`; `ev=pool_search` adds `time_budget_stage`; and
  `ev=deferred_decision` adds `family`, `decision`, `outcome` and the same
  skip fields. Legacy `ev=calibration` adds `decision`, `outcome`,
  `context_gate` and `margin_ok`. Unified `ev=scoring`, `ev=scoring_decision`
  and `ev=calibration` add `ctx_gate_rule`, `threshold_ok`, `rival_ok`,
  `runner_gap`, `evidence_guard`, `guard_rejected`, `family`, `decision` and
  `outcome`.
- `src=typing ev=tap` / `ev=commit` — key label, touch offsets, word, language/
  mode/shift, commit trigger (`space`/`punct`), autocorrect from/to, candidates.
- `src=typing ev=ngram.flush` — deferred n-gram flush boundary: `gate`
  (`uncaptured`/`capture`/`merge`), `lang`, `items`, `merged`, `undo_edits`.
  A repeated capture under the latest rollback receipt merges its undo timeline
  instead of replacing it; fields stay numeric/locale only and never include
  typed text. Emitted at debug level only.
- `src=dictionary ev=ngram.forget` — blocked-word n-gram purge boundary:
  `gate` (`block`/`state_load`/`history_undo`/`history_redo`), `lang`,
  `entries_removed`, `denoms_removed`, `pending_cancelled`; metrics
  `dictionary.ngram_forget.entries`, `dictionary.ngram_forget.denoms` and
  `dictionary.ngram_forget.pending`. Emitted at debug level only when at least
  one n-gram entry, denominator or pending write was removed; fields stay
  numeric/locale only and never include typed text.
- `src=state ev=history.clear` — state load/import invalidates transient commit
  receipts, redo entries and pending n-gram evidence before the imported store
  can be hit by a stale undo capture, and drops pending n-gram evidence that
  state-driven candidate refreshes staged from pre-import text: `gate="state_load"`,
  `had_receipt`, `had_redo`, `had_pending`, `pending_items`, `refresh_items`.
  Emitted at debug level only, and only when something transient was present.
- `eval external --verifier-trace PATH` writes counts-only
  `ext_verifier_trace` header and `ext_verifier_row` lines. Rows are parsed
  from the debug-only autocorrect events above (`decision`,
  `scoring_decision`, `availability`, `morph_guard`, optional `deep_on_empty`,
  `context_resolution`, `tap_bias_gate`, `tap_geometry_apply`, optional shape
  scoring fields) and carry a synthetic hash id plus finite labels: scope,
  language, dev/val/test split, outcome, gate, gate family, stage, source,
  target state, typed length/known class, family/category, taps, shape status
  and activation flags, spatial active flag, deep/deep-on-empty flags, morph
  guard point, guard/evidence flags and threshold/rival pass. The trace flag
  only changes file output; debug logging stays temporary inside evaluation and
  release logging stays silent. No raw typed, expected, candidate or context
  text enters the trace. See `docs/eval.md` for the spec schema and verifier
  verdict classes.
- `src=autocorrect ev=scoring` (debug only, release-silent, unified mode) —
  one line per scored candidate with `mode`, `variant_mode`, `spatial_mode`,
  `ctx_weight`, `spatial_weight`, `q6_model`, `q6_flag`, `context_empty`,
  `context_terms`, `typed`, `cand`, `typed_ctx_logp`, `cand_ctx_logp`,
  `typed_ctx_prob`, `cand_ctx_prob`, `typed_ctx_lift`, `cand_ctx_lift`,
  `typed_ctx_term`, `cand_ctx_term`, `typed_ctx_known`, `cand_ctx_known`,
  `typed_ctx_floor`, `cand_ctx_floor`, `ctx_gated`, `ctx_active_relief`,
  `shape_status`, `shape_matched`, `shape_skipped`, `shape_clamped`,
  `shape_log_likelihood`, `shape_mean_sq`, `shape_per_tap_likelihood`,
  `shape_term`, `spatial`, `word_prior`, `class_prior`, `personal`,
  `typed_no_error_score`, `candidate_score`, `margin`, `threshold`,
  `rival_margin`, `correction_class`, `edits`, `typed_class`, `cand_type`,
  `accepted` and `gate`. `shape_status` is `disabled` when the variant has no
  shape weight, `ok` when recorded taps scored the candidate, or a bounded
  `shape_likelihood_status_name` value such as `length_mismatch` when taps are
  absent; `shape_term` is zero unless `shape_status="ok"`. Decision and
  calibration events also carry counts-only `shape_rank_delta` (positive when
  removing the shape term would worsen the top candidate's score rank). No
  shape field contains word text or tap coordinates. `ctx_gated=true` means an
  iteration 4 report-only context gate changed `cand_ctx_term` (negative clamp
  or auxiliary-channel neutralization to the typed no-error term); default
  variants log `ctx_gated=false`. `ctx_active_relief=true` means an iteration
  6 combo applied its report-only acceptance-threshold or rival-margin relief
  because context terms were active and the candidate context delta met
  `ctx_active_min_delta` (default `-1000.0`, `0.0` for non-negative-support
  `_sup_` variants); variants without that relief, or below the delta
  threshold, log `ctx_active_relief=false`. The `ext_scoring_diag` lines count
  these rows in `ctx_active_relief=<n>`, the
  `autocorrect_scoring_variant_params` line records
  `ctx_active_threshold_relief`, `ctx_active_margin_relief` and
  `ctx_active_min_delta`, and the
  candidate audit emits `dimension=ctx_relief` (`active`/`inactive`) plus
  `dimension=evidence_guard` with the terminal guard reason so activation is
  measurable per outcome. The
  per-word `src=autocorrect ev=scoring_decision` summary repeats the fields
  for the selected or top candidate plus `source`, `runner`, `runner_score`,
  `has_runner`, `accepted=true|false` and the selected/kept `gate` reason
  (`accepted`, `unified_below_margin`, `unified_rival_margin`,
  `short_oov_kept`, `distant_plain_kept`, or a hard-guard reason). Unified
  scoring events also carry `edit_cost` for raw touch-cost attribution.
  Metrics `autocorrect.unified.accepted` and
  `autocorrect.unified.kept` count the unified decisions. Unified passes also
  emit bounded `src=autocorrect ev=candidate_trace` lines and one
  `src=autocorrect ev=calibration` line carrying the unified score fields
  (`typed_no_error_score`, `candidate_score`, `margin`, `threshold`,
  `rival_margin`) so candidate/winner attribution stays populated. Legacy mode
  emits neither scoring event; release logs stay silent because every event
  checks debug level first.
- `src=autocorrect ev=evidence_guard` (debug only, release-silent, opt-in
  report-only variants) — structured decision for the candidate evidence guard:
  `variant="unified"`, `source`, `typed_known`, `typed_len`, `cand_type`,
  `edit_cost`, `context_terms`, `context_delta`, `short_keep_len`,
  `noctx_cost_min`, `noctx_len_max`, `rejected`, `reason`
  (`short_oov_keep`/`noctx_distant_plain`/`context_pass`/`known_skip`/
  `non_plain_skip`/`pass`/`off`) and `lang`. Metrics
  `autocorrect.evidence_guard.checked`, `.rejected` and `.passed` count
  active-guard decisions. Default parameters (`off`) and release/disabled
  logging emit no line or metric. A rejection keeps the typed word with
  `gate="short_oov_kept"` or `gate="distant_plain_kept"`.
- `src=autocorrect ev=safety_guard` (debug only, release-silent, opt-in) —
  structured decision for the default-off OOV safety guard: `guard`, `mode`
  (`legacy`/`unified`), `source`, `typed_known`, `edits`, `margin`,
  `threshold`, `decision_margin`, `margin_ratio`, `has_runner`, `rival_gap`,
  `rival_floor`, `rival_ratio`, `context_terms`, `context_delta`, `spatial`,
  `rejected`, `reason` (`ratio_floor`/`ratio_pass`/`rival_floor`/`rival_pass`/
  `known_skip`/`no_runner`/`no_threshold`/`off`/`unknown_guard`), `lang`.
  Metrics `autocorrect.safety_guard.checked`, `.rejected` and `.passed` count
  decisions. The `off` default, disabled debug logs and release builds emit
  no line or metric. Rejected candidates keep the typed word with
  `gate="safety_guard"` on `ev=decision`, legacy `ev=calibration` and unified
  `ev=scoring_decision`/`ev=calibration`.
- `src=autocorrect ev=calibration` — in legacy mode: typed word, known flag,
  `typed_class`, bucket (`short`/`medium`/`long`/`extra_long`), candidate,
  `cand_type` (`plain`/`elongation`/`split`/`neighbor`/`user`), edit/spatial/class
  costs, evidence/confidence and floors, rival margin/floor, accepted flag,
  `gate` reason, `feature_profile` and `features`; metric
  `autocorrect.calibration` counts the decision path. Unified calibration
  lines also carry `typed_class`, `cand_type`, `correction_class` and
  `edit_cost`.
- `src=autocorrect ev=user_fixed` — typed spelling, candidate, and the
  `user_kept`/`user_fixed` gate when a session user-fixed spelling suppresses
  a later rewrite; the corresponding `src=autocorrect ev=decision` keeps
  `gate="user_kept"` with `typed="..."`. The store records the restored
  spelling on backspace, side-flick, undo/revert and retype after space,
  punctuation and punctuation-plus-smart-space commits.
- `src=autocorrect ev=feedback` (debug only, release-silent, opt-in) -
  bounded session correction-feedback events for exact lowercase
  `(lang, typed, candidate)` pairs: `action="enable"` (`enabled`, `lang`,
  `entries`), `action="clear"` (`via="policy"`, `entries_before`, `entries`,
  `pending_cleared`), `action="write"` (`kind="positive|negative"`, `via`,
  `lang`, `typed`, `cand`, `positive`, `negative`, `adj`, `entries`, `tick`,
  `evictions`, `evicted`), `action="read"` (`via`, `lang`, `typed`, `cand`,
  `positive`, `negative`, `adj`, `suppressed`, `entries`),
  `action="decision"` (`source`, `lang`, `typed`, `cand`, `has_candidate`,
  `adj`, `suppressed`, `accepted`, `gate`, `entries`) and
  `action="prune"` (`via="blocked"`, `lang`, `removed`, `entries`). Suppressed
  candidates keep `gate="feedback_suppressed"` in `ev=decision` and bounded
  `ev=candidate_trace` lines; unified scoring lines add `feedback=` to
  `ev=scoring`, `ev=scoring_decision` and `ev=calibration`. Metrics are
  `autocorrect.feedback.write`, `.write.positive`, `.write.negative`,
  `.read`, `.suppressed`, `.decision`, `.clear`, `.evict` and `.prune`.
  Word fields are bounded to `FEEDBACK_MAX_WORD_CHARS`; no raw sentences,
  tap coordinates or history are stored. Events and metrics check debug
  level first, so logging off and release builds stay silent. The store and
  privacy clearing rules are documented in [tuning.md](tuning.md).
- `src=autocorrect ev=noise_habits` (debug only, release-silent, opt-in
  setting `noise_habits`) - bounded aggregate axis and habit events:
  `action` (`enable`, `observe`, `reject`, `evict`, `cap`, `habit`, `decay`,
  `decision`, `clear`, `rollback`, `redo`), `via`, `gate`, `reason`, `lang`,
  `accepted`, `rejected`, `samples`, `samples_before`, `accepts`, `reverts`,
  `accepts_before`, `tick`, `halvings`, `outliers`, `caps`, `mean_x/y`,
  `var_x/y`, `scale_x/y`, `habit_scale`, `active`, `enabled`, `evicted`
  (true on window-halving eviction and history rollback/redo) and `capped`
  (true on saturation events). `evict` carries `gate="window"`,
  `reason="window_halve"`; `reject` carries `gate="tap_axis"`,
  `reason="outlier"`; `cap` carries `gate="counter"` and
  `reason="accept_cap|revert_cap|tick_cap"`; `clear` carries the policy
  `gate` and `samples_before`/`samples`; `rollback`/`redo` carry
  `via="history"` and `gate="history_undo|history_redo"`. Metrics are
  `noise_habits.observe`, `.reject`, `.evict`, `.cap`, `.habit`,
  `.habit.accept`, `.habit.revert`, `.decay`, `.clear`, `.rollback`, `.redo`
  and `.enable`. No raw coordinates, words or pair text are stored.
- `src=autocorrect ev=noise_habits_apply` (debug only, opt-in setting
  `noise_habits`) - spatial gate decision fields: `gate="spatial_gate"`,
  `reason` (`applied`/`cold`), typed word, `samples`, `accepts`, `reverts`,
  `scale_x/y`, `habit_scale`, `base_dist2`, `dist2`, `threshold=0.35`,
  `raw_allowed`, `base_allowed`, `allowed`, `blocked`, `active` and `lang`;
  metrics `autocorrect.noise_habits_apply`,
  `autocorrect.noise_habits_apply.applied|cold|blocked`. A paired
  `ev=noise_habits` `action="decision"` line carries the same aggregate
  transition. Cold state and low-noise input keep the legacy distance and
  `reason="cold"`. Events and metrics check debug level first, so logging off
  and release builds stay silent.
- `src=autolearn ev=store` (debug only, release-silent, opt-in setting
  `autolearn_store`) — bounded temporary user auto-learn buffer and promotion
  decisions: `action="enable|disable"` (`enabled`, `gate="setting"`,
  `entries`, `tick`, `promotions`), `action="evidence|accept"`
  (`via`, `gate="buffer|acceptance|manual"`, `reason`, `lang`, `word`,
  `count`, `accepts`, `entries`, `tick`, `evictions`, `promotions`),
  `action="promote"` (`gate="threshold"`, `reason="repeat_evidence"`,
  `word`, `count`, `accepts`, `entries`), `action="evict"` (`gate="capacity"`,
  `reason="lru"`, `word`, `count`, `entries`, `evicted=true`),
  `action="decay"` (`gate="tick"`, `reason="stale_evidence"`, `word`,
  `count`), `action="reject"` (`gate="policy|word_shape|blocked|known|
  typo_guard"`, `reason`, `word`, `entries`), `action="prune"`
  (`gate="blocked|forget"`, `via`, `reason`, `word`, `count=removed`,
  `entries`), `action="clear"` (`gate`, `via="policy"`,
  `entries_before`, `entries`, `tick`), `action="rollback|redo"`
  (`via="history"`, `gate="history_undo|history_redo"`, `count`, `entries`).
  Word fields are bounded to `AUTOLEARN_MAX_WORD_CHARS`; no raw sentences,
  tap coordinates or unbounded history are stored. Metrics are
  `autolearn.evidence`, `.accept`, `.promote`, `.evict`, `.decay`, `.reject`,
  `.prune`, `.clear`, `.rollback` and `.redo`. Events and metrics check debug
  level first, so logging off and release builds stay silent. The bounds and
  privacy clearing rules are documented in [tuning.md](tuning.md).
- `src=autocorrect ev=deep_search` — multi-edit commit path that retries the
  tier-1 candidate search with `scan_limit=12000`: typed word, shallow
  candidate/edits, `trigger` (`multi_edit_deep_scan`, or
  `no_shallow_candidate` when the default-off `deep_scan_trigger` knob is on
  and the shallow pick accepts nothing), deep candidate, accepted/changed
  flags, `feature="deep_scan"`, `enabled=true` and `gate`. When the
  `deep_scan` flag is off during a debug run the same event is emitted with
  `enabled=false`, `scan_limit=0` and `gate="feature_disabled"`; metrics
  `autocorrect.deep_search` and `autocorrect.feature.deep_scan.enabled|disabled`
  count the path. Only emitted at debug level.
- `src=autocorrect ev=commit_scan` (debug only, release-silent) — emitted when
  the default-off `commit_scan_cap` knob raises the commit tier-1 scan cap:
  `lang`, `feature="commit_scan_cap"`, `scan_limit=12000`,
  `gate="commit_scan_cap"` and `enabled=true`; metric
  `autocorrect.commit_scan_cap.enabled` counts the path.
- `src=autocorrect ev=availability` — per-unknown-word candidate stage trace
  with counts and stage gates only: `lang`, `tier1_hits`, `tier1_gate`,
  `pool_used`, `pool_size`, `pool_cap_hit`, and
  `deep`/`split`/`neighbor`/`tier2` each with `*_attempted`, `*_hits` and
  `*_gate`, plus pre-tier-2 attribution `pre_tier2_gate`, `pre_tier2_reason`,
  `pre_tier2_word` and `pre_tier2_count`. When tier-2 finds zero candidates
  the production keep reason, word and count from earlier stages are preserved
  rather than overwritten with `no_candidate`. Counts are bounded by the
  candidate search limits; debug-only raw fields are bounded to the current
  word and candidate lists and release builds stay silent.
- `src=autocorrect ev=pool_search` (debug only, release-silent) — bounded
  opt-in unified candidate pool summary emitted once per pool generation:
  `lang`, `typed`, selected `pool_size` and `pool_limit`,
  `dedup_before_cap`, `raw_added`, `dedup_replaced`, `dedup_kept`,
  `dropped_by_cap`, per-stage hits `elongation_hits`, `shallow_hits`,
  `deep_hits`, `neighbor_hits`, `split_hits`, `tier2_hits`, scan budgets
  `shallow_scan`, `deep_scan`, `tier2_scan`, per-stage cap booleans
  `shallow_capped`, `deep_capped`, `neighbor_capped`, `split_capped`,
  `tier2_capped`, aggregate `cap_hit`, `max_elapsed_us`, `time_budget_hit`
  and measured `elapsed_us`. Metrics are `autocorrect.pool_search`,
  `autocorrect.pool_search.cap_hit`, `autocorrect.pool_search.time_budget_hit`
  and bounded observations `autocorrect.pool_elapsed_us` and
  `autocorrect.pool_size`. The event returns before formatting when debug
  logging is off, and no raw text or timing is written in release builds.
- `src=autocorrect ev=deferred_decision` (debug only, release-silent) — bounded
  opt-in deferred-decision summary emitted once per unknown-word decision when
  `Keyboard.autocorrect_deferred_decision=true` and the pool is off: `lang`,
  `typed`, `scoring`, `pool_used`, per-stage `*_hits` and `*_attempted` counts,
  `merged_candidates`, `winner_stage` (`tier1|deep|split|neighbor|tier2|none`),
  selected `cand`, `accepted` and `gate`. The `ev=decision` line uses
  `gate="deferred"`, `pipeline="deferred_decision"` and `stage="deferred"`.
  Metrics are `autocorrect.deferred_decision`, `.accepted`, `.kept` and the
  bounded observation `autocorrect.deferred_merged_candidates`. The event
  returns before formatting when debug logging is off; release builds emit
  neither the event nor metrics.
- `src=autocorrect ev=candidate_trace` (debug only) — one bounded line per
  attempted production candidate in a pick pass (at most 16 per pass) with
  `source` (`tier1`, `deep`, `split`, `neighbor`, `tier2`, `known_rare`),
  `cand`, `verdict` (`guard`, `policy`, `accepted`), fixed `reason` and
  `confidence`. `src=autocorrect ev=calibration` additionally carries
  `source`, `accepted_count`, `top_score`, `runner_present` and
  `runner_score`. The external typo eval drains these bounded lines per case
  and emits only counts-only `ext_typo_winner_trace` buckets; release-silence
  tests in `autocorrect_log_followups_tests.blood` cover the new events. The
  external typo eval enables debug logging for one bounded case at a time,
  drains the buffer immediately and emits only aggregate partition, pipeline,
  gate, stage, winner-trace and no-candidate target-coverage counts. `ext_typo_partition_eval` splits every
  typo row into target-present and target-absent totals with additive
  corrected/kept/wrong counts, accepted/rejected e/ё-folded metrics and absent
  source/disposition counts. Owner decision 2027-01-02: Russian e/ё folded
  equivalence is accepted in scoring and decision semantics; exact `ё`/`target_has_yo`
  differences are informational, not failure or rollout blockers.
  `ext_typo_pipeline_eval` groups each outcome by `pipeline`, `stage`, `gate`
  and `accepted` (`true` when actual matches expected under e/ё folding);
  `ext_typo_eval` also reports `folded_equiv`, `exact_yo` and
  `exact_yo_informational=true`, and deterministic `split:dev|val|test`
  groups. `ext_typo_winner_trace` reports counts-only candidate/winner buckets
  for kept target-present spelling rows. `ext_context_typo_eval` and
  `ext_context_typo_family` report the evaluation-only Tatoeba held-out
  context fixture derived in Blood; `ext_context_v2_eval`,
  `ext_context_v2_family`, `ext_context_v2_split` and
  `ext_context_v2_tuning` report the expanded committed context v2 fixture
  (typo families plus `untouched`, `injected` and `distractor` negatives) with
  dev/val/test split counts; the tuning line aggregates typo and negative
  counters for `dev` and `val` only. `ext_autocorrect_scoring_split_eval`
  reports isolated typo counters for `dev` and `val`, and
  `autocorrect_scoring_variant_params` records the resolved unified variant
  parameters (context mode/weight/floor, negative clamp, auxiliary-channel
  neutralization, spatial mode/weight, margins, thresholds) for report-only
  runs. CI extracts only dev/val tuning lines and
  excludes `test` from the variant summary.
  `ext_negative_eval` and `ext_negative_summary` report the expanded
  protected-negative fixture with Wilson and rule-of-three bounds;
  `ext_hard_negative_eval` and `ext_hard_negative_summary` report the expanded
  hard-negative fixture including `distractor` and `injected` categories, also
  with deterministic split counts. No raw text is emitted by any of these
  lines. For kept spelling rows whose expected target
  exists in the public dictionary the same eval also emits counts-only
  `ext_typo_candidate_probe` lines for bounded report-only cap/scope probes
  (`stage`, `probe`, `state`, `reason`, `gate`, `count`) without changing
  defaults or emitting text. Kept `no_candidate` rows with an absent expected
  target also emit counts-only `ext_typo_absent_source_eval` classifications
  against the open morphology lexicon, morphology guard rules and loaded Q6
  vocabulary, with categories and `q6_model=present|absent`. The same eval
  also emits counts-only `ext_typo_policy_census` axis/bucket counts and
  `ext_typo_policy_sensitivity` bounded policy-variant counts (`scope`,
  `outcome`, `variant`, `gate`, `reason`, `probe`, `metric`, `count`) with
  calibration/class and guard-stage splits. The same eval emits counts-only
  row-disposition cross-audit lines `ext_row_funnel lang=... scope=... split=...
  family=... scoring=... pool=... disposition=... stage=... reason=... count=N`,
  with `ext_row_funnel_summary` aggregated by disposition and
  `ext_row_funnel_total` per scope/mode. The taxonomy classifies every typo,
  context typo/untouched and protected-negative row once into accepted,
  lexicon/generation unreachable, extended/pool starvation, production
  guard/morphology/policy/threshold/rival-margin/rival/final-gate rejection or
  negative safety, using only stable finite names and counts. Context eval
  captures the same bounded debug events per case and drains its buffer before
  each generator audit; no raw typed, expected or candidate text leaves the
  eval and no production log level or release path changes. Silent when
  logging is off.
- `src=autocorrect ev=morph_guard` (debug only, release-silent) — guarded
  block attribution with bounded metadata and no word or candidate text:
  `lang`, `gate` (`morphology_guard`/`morph_known_keep`/`no_candidate`), `point`
  (`early`/`post_candidate`/`no_candidate`/`known_candidate`/`shape`),
  `action="block"`, `decision` (stable finite terminal path code from
  `kb.morphology.Decision`: `empty_word`, `invalid_plain`, `invalid_hyphen`,
  `too_few_segments`, `elongation_known`, `lexicon_hit`, `lexicon_yo`,
  `folded_yo`, `hyphen_lexicon`, `hyphen_particle`, `hyphen_segments_known`,
  `hyphen_segment_unknown`, `contraction_hit`, `contraction_miss`,
  `apostrophe_invalid`, `rule_hit`, `rule_miss`, `irregular_hit`,
  `inflection_rule_hit`, `verb_guard_hit`, `verb_guard_disabled`,
  `stem_unknown`, `no_rule_match`), `matched_set`
  (`word`/`segment`/`stem`/`none`), `correction_decision` (`none`,
  `allow_not_protected`, `allow_inflection`, `deny_non_inflection`,
  `deny_cand_unprotected`, `deny_cand_not_inflection`,
  `deny_suffix_mismatch`, `deny_stem_mismatch`), `deny_branch` (the deny code
  or `none`), `reason`
  (`public_lexicon`/`hyphenated`/`particle`/`possessive`/`contraction`/
  `inflection`/`irregular`/`yo_form`), `rule_class` (`noun`/`adj`/`verb`/
  `verb_guard`/`none`), `rule_suffix`, `suffix_bucket`, `feature`, `protected`,
  `typed_len`, `len_bucket`, `typed_oov`, `stem_len`, `stem_known_via`
  (`none`/`lexicon`/`filter`/`dict`/`base`/`irregular`),
  `matched_rule_index` (`-1` when no rule matched), `rules_seen`,
  `rules_total`, `rules_skipped_min_len`, `rules_skipped_suffix`,
  `rules_skipped_too_short`, `rules_skipped_min_stem`,
  `rules_skipped_stem_unknown`, `rules_skipped_verb_guard`, `pack_empty` and
  `pack_errors`; for candidate checks `cand_protected`, `cand_decision`,
  `cand_matched_set`, `cand_reason`, `cand_rule_class`, `cand_rule_suffix`,
  `cand_stem_known_via`, `cand_matched_rule_index`, `cand_rules_seen`,
  `cand_rules_total`, `stem_match` and `suffix_match`. On `post_candidate`
  deny the candidate fields come from the deciding correction check
  (`match_rules` result) instead of a second full-word guard pass. Emitted
  only when a morphology or known-morphology guard blocks a row, or when a
  protected inflection reaches `no_candidate` with gate `no_candidate` (that
  row stays outside `ext_typo_morph_guard_eval` and `no_candidate`). The
  external typo eval drains the debug buffer per case and emits only
  counts-only
  `ext_typo_morph_guard_eval` lines.
- `src=autocorrect ev=morph_oov_strict` (debug only, release-silent) — opt-in
  `morph_variant=oov_strict` decision attribution with bounded fields only:
  `lang`, `variant="oov_strict"`, `point`, `decision` (`allow`/`block`),
  `reason` (`allow`, `not_protected`, `reason_not_lexicon`, `typed_short`,
  `typed_known`, `reason_unsupported`, `same_word`, `cand_not_dict`,
  `distance_zero`, `distance_far`), `morph_reason`, `rule_class`,
  `suffix_bucket`, `typed_len`, `len_bucket`, `typed_oov`, `cand_in_dict` and
  `edit_bucket`. Metrics `autocorrect.morph_oov_strict.checked`, `.allowed` and
  `.blocked` count the variant path. No typed or candidate text is emitted.
- `src=autocorrect ev=morph_guard_allow` (debug only, release-silent) — paired
  allow attribution with the same bounded guard fields and no word or
  candidate text: `point` (`early`/`post_candidate`/`no_candidate`/`shape`),
  `action` (`allow`/`inflection_pending`/`correction_allow`/`correction_deny`),
  `decision`, `matched_set`, `correction_decision`, `deny_branch`, rule
  counters and, for correction checks, the deciding `cand_*` guard fields plus
  `stem_match`/`suffix_match`. Covers blank/non-protected allows, protected
  inflection passing early or corrected to the same stem/suffix
  (`allow_inflection`), elongation/invalid/rule-miss/verb-guard-disabled
  paths and the shape-boundary hyphen/particle/contraction decisions.
- `src=autocorrect ev=morph_pack` (debug only, release-silent) — one bounded
  load summary emitted on the first debug-logged guard call (or explicitly by
  the CLI after debug logging is configured): `lang`, `status`
  (`ok`/`partial`/`missing`/`malformed`), `missing_files`, `malformed_filters`,
  `parse_errors`, `ru_rules`, `en_rules`, `ru_filter_words`,
  `en_filter_words`, `en_irregular`, `en_contractions`. Missing or malformed
  tables remain a non-fatal no-op pack; the event explains why the guard is
  silent.
- Morphology guard metrics (debug-log gated, silent when logging is off and in
  release): `autocorrect.morph.decision.<decision>` counts every runtime
  `morphology_guard` evaluation by finite decision code;
  `autocorrect.morph.call.<point>` counts evaluations per call point
  (`early`/`deferred`/`shape`/`pick_typed`/`known_candidate`/`probe`);
  `autocorrect.morph.point.<point>.allow|block` counts decision-point outcomes;
  `autocorrect.morph.correction.allow|deny` and
  `autocorrect.morph.correction.<correction_decision>` count correction checks;
  `autocorrect.morph.rules_seen` observes the number of rules visited per
  evaluation; `autocorrect.morph.rule_skip.<min_len|suffix|too_short|min_stem|
  stem_unknown|verb_guard>` counts evaluations that skipped at least one rule
  for that reason; `autocorrect.morph.pack.empty`, `autocorrect.morph.pack.errors`
  and `autocorrect.morph.pack.status.<status>` count pack degradation. Grep
  debug logs with `ev=morph_guard`, `ev=morph_guard_allow` and `ev=morph_pack`,
  or copy the metrics snapshot (`metric name=autocorrect.morph.`). Enable debug
  logging with `betterkb --log debug --log-file PATH` or on Android debug
  builds with `bkb_set_log(h, "debug", capacity)`.
- `src=autocorrect ev=neighbor_search` — bounded same-length one-edit
  dictionary neighbor fallback used when tier 1, deep scan and split found
  nothing: `lang`, `typed`, `hits`, `cand` (the accepted or rejected attempted
  neighbor), `accepted`, `gate` (`same_length_neighbor`, `no_neighbor`,
  `neighbor_rejected`), and `reason` (`accepted`, `no_candidate` or the
  `keep_reason_name` gate such as `blocked`/`rank_gate`). Metrics
  `autocorrect.neighbor_search`, `autocorrect.neighbor_search.accepted` and
  `autocorrect.neighbor_search.rejected` count searches, accepted fallbacks
  and rejected neighbor attempts (`hits > 0`). Silent when logging is off.
- `src=autocorrect ev=split_search` — bounded RU missing-space split fallback
  (clean concatenations and one extra character at the join): `lang`, `typed`,
  `hits` (bounded raw split candidates), `cand` (attempted/accepted split),
  `accepted`, `gate` (`split`, `no_split`, `split_rejected`), and `reason`
  (`accepted`, `no_candidate` or the rejection gate such as `phrase_guard`,
  `rank_gate`, `blocked`). Metrics `autocorrect.split_search`,
  `autocorrect.split_search.accepted` and `autocorrect.split_search.rejected`
  count the path. Suggestion refresh logs the visible split count and
  `candidates.split_shown`. Silent when logging is off and in release.
- `src=autocorrect ev=context_resolution` — next-word context resolved an OOV
  rival-margin abstention: `typed`, `original` (top candidate before context),
  `cand` (chosen candidate), `accepted_count`, `accepted=true` and
  `gate="context_resolved"`; metric `autocorrect.context_resolution`. The
  accepted `ev=decision` line uses `gate="context_resolved"` and the normal
  `src=row_rules ev=decision rule="context-choice"` line records the row-rule
  step. Silent when logging is off.
- `src=autocorrect ev=tap_bias_gate` (debug only) — per-user tap-bias
  calibration decision for the spatial gate when bounded evidence is active:
  `gate="spatial_gate"`, typed word, `samples`, `bias_x`/`bias_y`,
  `raw_dist2`, calibrated `dist2`, `raw_allowed`, `allowed`, `saved`,
  `blocked` and `lang`; metrics `autocorrect.tap_bias_gate`,
  `autocorrect.tap_bias_gate.saved` and `autocorrect.tap_bias_gate.blocked`.
  The threshold `0.35` is unchanged and an inactive or zero-bias state uses
  the raw distance. Silent when logging is off and in release.
- `src=autocorrect ev=tap_geometry_apply` (debug only, opt-in adaptation) —
  per-key tap geometry decision for the spatial gate: `gate="spatial_gate"`,
  `reason` (`applied`/`cold`), typed word, `labels` (letter positions with
  active per-key evidence), `fallback_labels`, summed `samples`, weighted
  `bias_x`/`bias_y`, `scatter_x`/`scatter_y`, `threshold=0.35`,
  `raw_dist2`/`dist2`, `raw_allowed`, `allowed`, `envelope`, `saved`,
  `blocked` and `lang`;
  metrics `autocorrect.tap_geometry_apply`,
  `autocorrect.tap_geometry_apply.applied|cold|envelope|saved|blocked`. Cold
  states use the exact legacy distance and log reason `cold`; `envelope=true`
  means baseline-scatter per-key geometry fell back to the closer legacy
  aggregate distance so adaptation never becomes stricter than the cold
  fallback. Emitted only when
  `Keyboard.tap_geometry_enabled` is on; silent when logging is off and in
  release.
- `src=spatial ev=tap_geometry_apply` (debug only, opt-in adaptation) —
  cached spatial key-cost matrix build decision: `gate="spatial_cost"`,
  `reason` (`applied`/`cold`), active `labels`, `samples`, weighted
  `bias_x`/`bias_y`, `scatter_x`/`scatter_y`, `max_bias`, `max_scatter`,
  `adjacent_cost=6`, `normal_cost=10` and `lang`; metrics
  `spatial.tap_geometry_apply` and
  `spatial.tap_geometry_apply.applied|cold`. The matrix rebuilds only on
  layout/mode/variant changes, geometry revision changes or explicit cache
  trim, never per keystroke with unchanged evidence. Silent when logging is off
  and in release.
- `src=autocorrect ev=feature_gate` — debug feature decision for a gated
  mechanic: `feature` (`known_weak_kept`/`verb_guard`), `enabled`, `gate`
  (`known_weak_kept`, `morphology_guard`, `feature_disabled`), `lang` and
  `profile`; metrics `autocorrect.feature_gate` and
  `autocorrect.feature.<id>.enabled|disabled`. `deep_scan` emits its own
  `ev=deep_search` event and `autocorrect.feature.deep_scan.*` metrics;
  `ru_yo_fold` changes spatial cost only and is visible through the
  `feature_profile`/`features` snapshot on decision/calibration events.
  These events and metrics are silent when logging is off and in release.
- `src=gestures ev=swipe` / `side_flick` — outcome/gate, gesture, duration,
  point count, first candidate, candidate list, language/mode.
  `src=gestures ev=double_space` — trigger (`space`/`side_flick`), `applied`,
  `gate` (`accepted`/`no_words`), language, mode and text length; logged only
  at debug level and silent when logging is off.
- `src=state ev=language.change|mode.change|setting.change|theme.change|
  phonetic.change|layout.variant|incognito.change|input.change|extension.toggle|
  learned.trim|tuning.preset|tuning.reset|tap_bias.observe|tap_bias.clear|
  tap_geometry.observe|tap_geometry.clear`
  and `src=engine ev=log.configured`. `input.change` carries `input_type`,
  `caps_mode`, `ime_options`, `new_field`, `mode_reset`, `mode_before`, `mode`,
  `allows_words`, `allows_learning`, `allow_swipe` and `secret`, so a new-field
  symbols/numbers reset is visible alongside the `mode.change` line.
  `learned.trim` (debug only) carries `gate="state_load"`, `lang`,
  `pairs_before` and `pairs_after` when persisted learned state exceeded
  retention bounds and was trimmed on load. `tap_bias.observe` (debug only)
  carries `gate="tap_bias"`, `accepted`, `samples`, `bias_x`/`bias_y`,
  `active` and `lang` after each committed word with tap geometry;
  `tap_bias.clear` (debug only) carries `reason` (`incognito`,
  `input_policy`, `state_load`) and `samples_before`/`samples`. Privacy
  clearing removes the aggregate on incognito, non-learning fields and state
  load; metrics `tap_bias.observe` and `tap_bias.clear` count the path.
  `tap_geometry.observe` and `tap_geometry.clear` (debug only, opt-in
  adaptation enabled) record the bounded per-key-label model: observe carries
  `gate="tap_geometry"`, `accepted`, `labels`, `active_labels`, `samples`,
  `bias_x`/`bias_y`, `scatter_x`/`scatter_y`, `active` and `lang`; clear
  carries `reason` (`incognito`, `input_policy`, `state_load`, `language`,
  `mode`, `phonetic`, `layout_variant`, `layout_change`, `trim_memory`),
  `labels_before`, `samples_before`, `active_labels_before`, zeroed
  `labels`/`samples`/bias and unit scatter; metrics `tap_geometry.observe` and
  `tap_geometry.clear` count the path. The model stores only letter-label
  aggregate sums/counts and never words, sentence text, raw coordinates or tap
  sequences; logging and metrics stay silent when disabled or in release.
  Tuning events carry `id=`, `unknown=`,
  `applied=`, `failed=` and `failed_keys=` plus metrics `state.tuning.preset`,
  `state.tuning.preset.<id>`, `state.tuning.reset`, `state.tuning.failed` and
  `state.tuning.change`.
- `src=engine ev=init.open` (debug, once per handle when debug logging is first
  enabled) — `lang`, `gate=open`, `total_us`, `load_us`, `dict_us`, `next_us`,
  `config_us`, `layout_us`, `morph_us`, `q6_us`, `switch_us`,
  `dict_gate=pack|text|text_fallback`, `dict_source=public|user`,
  `pack_status`, `dict_pack_bytes`, `dict_words`, `q6_deferred=true`; metrics
  `engine.open.total_us`, `engine.open.load_us`, `engine.open.dict_us`,
  `engine.open.next_us`, `engine.open.config_us`, `engine.open.layout_us`,
  `engine.open.morph_us`, `engine.open.switch_us`.
- `src=dictionary ev=dict.load` (debug) — `lang`, `gate=load`, result,
  `freq_mode=weight_u8_lut|raw_counts`, `code_mode=u8|u16|none`, entries,
  entry/word/code/mask/index/bucket/eligible/map/freq/other/total bytes,
  `pack_version` (`0` for text, `1`/`2` for packed), `pack_ids_encoding`
  (`none|u32|delta128`), `pack_codes_encoding` (`none|u8|u6`),
  `pack_ids_bytes`, `pack_codes_bytes`, `packed`, `pack_bytes`,
  `mapped_bytes`, `heap_bytes`, `allocs_delta`, `heap_bytes_delta` and
  `elapsed_us` after a lazy dictionary load; metrics
  `dictionary.retained_bytes` and `dictionary.load_ns`.
  Failure logs `src=loading ev=resource.load_failed` with `reason=io|malformed`.
- `src=dictionary ev=dict.pack.load` (debug) — loaded a sibling BKD1 or BKD2
  pack: `lang`, `path`, `source=public|user` (user overrides use
  `engine-data/<lang>_frequency.user.txt`), `gate=pack`, `result=loaded`,
  `version` (`1` or `2`),
  `ids_encoding` (`u32|delta128`), `codes_encoding` (`u8|u6`), `words`,
  `meta_record_bytes` (`8` compact or `12` explicit-order), `bytes`,
  `ids_bytes`, `codes_bytes`, `mapped`, `checksum_ok`, `elapsed_us`, `read_us`,
  `validate_us` and `crc_us` (`read_us` is companion exists/read, `validate_us`
  is in-buffer validation and parsing including CRC, `crc_us` is the payload
  CRC subset). A rejected/missing pack
  logs `src=dictionary ev=dict.pack.fallback` with `source=public|user`,
  `reason` from the pack loader
  (`missing|io|bounds|bad_magic|unsupported_version|unsupported_flags|
  bad_header_checksum|bad_checksum|malformed|unsupported_language|
  unsupported_alphabet`) and the text fallback `result`.
- `src=context_lm ev=q6.load` (debug) — existing load fields plus
  `retained_bytes`, `source_bytes`, `vocab_bytes`, `unigram_bytes`,
  `bigram_bytes`, `trigram_bytes`, `class_bytes`, `table_bytes`, `id_width`,
  `cost_width` and `vocab_restarts` for the source-image model. `q6.state`
  repeats `retained_bytes`, `source_bytes`, `id_width`, `cost_width` and
  `vocab_restarts`. Metrics `context_lm.retained_bytes`,
  `context_lm.source_bytes`, `context_lm.class_bytes` and
  `context_lm.table_bytes` record the loaded model's retained total,
  source-image capacity, v3 class-section bytes (`0` for v1/v2) and predecoded
  score-table bytes. `q6.score` (debug) carries `ctx_unknown`, `prev1_known`,
  `considered`, `rejected_blocked`, `rejected_repeat`, `rejected_duplicate`,
  source counts, top source mask/layer/final score/user evidence, fallback and
  reason. `q6.phase` (debug, one line per refresh) carries `gate=merge`,
  `reason=row_once`, context row presence/counts, `context_us`, `staging_us`,
  `vocab_us`, `score_us`, `rank_us`, `merge_us`, `staged`, `union_ids`,
  `id_scored`, `vocab_lookups`, `oov_scored` and `predecode=true`.
  `q6.candidate` (debug, up to three lines) carries `source_mask`,
  `lm_layer`, score components (`lm_term`, `uni_term`, `dict_term`,
  `user_term`, `recency_term`, `penalty_term`, `final_score`), `dict_prior`,
  `user_count`, `pair_prob`, `recency`, `user_evidence`, `fallback`,
  `odd_low_frequency`, `class`, `class_applied`, `class_backoff`,
  `class_within`, `oov_prior`, `reason` and candidate `gate`. Enable with
  `--log debug` and grep `src=context_lm ev=q6.phase` (or `ev=q6.load`,
  `ev=q6.score`, `ev=q6.candidate`); metrics are available through the shared
  logging seam without debug event lines. `uni_term` stays present
  as `0` because fused ranking no longer adds the redundant unigram prior, and
  `odd_low_frequency` is false for candidates with explicit user, learned or
  n-gram evidence. Logs never include the typed context or candidate text.
  Bounded metrics are `context_lm.pred.{refresh,considered,ctx_unknown,
  prev1_known,fallback_top,odd_low_top,user_top,user_demoted,user_candidates}`
  and `context_lm.pred.source.<category>`, plus phase timings/counts
  `context_lm.merge.context_ns`, `context_lm.merge.staging_ns`,
  `context_lm.merge.vocab_ns`, `context_lm.merge.score_ns`,
  `context_lm.merge.rank_ns`, `context_lm.merge.merge_ns`,
  `context_lm.merge.staged`, `context_lm.merge.union_ids`,
  `context_lm.merge.id_scored`, `context_lm.merge.vocab_lookups`,
  `context_lm.merge.oov_scored`, `context_lm.merge.context_bigram_row` and
  `context_lm.merge.context_trigram_row`. Phase timers and `q6.phase` are
  disabled when neither metrics nor debug logging are enabled; info-only logs
  keep q6 debug events silent, and disabled/release logs record no q6 lines.
- `src=memory ev=language.unload` (debug) — `gate=switch|trim`, released
  language, `dict_loaded`, `dict_bytes`, `next_loaded`, `q6_loaded`,
  `q6_bytes`, `result=unloaded`.
- `src=memory ev=memory.trim` (debug) — `gate=trim`, `emoji_released=true` when
  the emoji keyword index was loaded and cleared.
- `src=memory ev=engine.memory` (debug) — `gate=cli`, active language, loaded
  flags, `dict_bytes`, `dict_heap_bytes`, `dict_mapped_bytes`,
  `dict_pack_bytes`, `dict_pack_ids_bytes`, `dict_pack_codes_bytes`,
  `q6_bytes`, `model_bytes`, RSS and heap counters. `dict_bytes` is
  heap-retained dictionary storage (including the flat pack buffer when not
  mapped); `dict_heap_bytes` is `dict_bytes` minus `dict_mapped_bytes`;
  `dict_mapped_bytes` is the file-backed mapping total, currently 0 while the
  flat loader snapshots packs into the owned buffer. The pack sums cover the
  loaded RU/EN dictionaries and are `0` before lazy load.
- `src=cli ev=load` in CLI sessions.

The Android UI/touch layer routes its existing `betterkb.perf` strings
(tap/two-finger/hold/swipe/lifecycle/draw) through `DebugLog` behind
`DebugLog.isEnabled()` guards, and `Engine` drains the Blood ring via
`bkb_log_drain` after refresh/tap/swipe into `betterkb.core` events. The
`DebugLog` facade is initialized from `EngineHolder`/`BetterKbService`, emits
session markers on IME create/start/finish/destroy, and `NativeEngine` exposes
`setLog`/`logPending`/`drainLog`/`metricsEnable`/`metricsClear`/`metricsSnapshot`
backed by the JNI functions.

Phase 2 adds a bounded `DebugMetrics` layer on Android and richer structured
events without changing existing e2e log strings:

- touch/gesture: two-finger start/action/recovered/tap/shift/caps/hide,
  one-handed side switches, slide modifiers, flicks, candidate flicks,
  punctuation/symbol flicks, side delete, hold panel open/pick and
  accent/symbol picks, swipe trace start/result/miss, tap key/drop/symbol;
- UI/state: panel mode opens (emoji/clipboard/snippets/themes/letters), action/quick-action
  opens, slow draw/refresh timings (`ui.draw_ms`, candidate refresh), language,
  theme (including debug toolbar cycle `source=cycle`/`result`/`themes` fields,
  in-keyboard picker `ev=theme.picker.open`/`apply`/`close` with bounded
  `key`/`result`/`to`/`stored`/`night`/`themes` fields and counters
  `theme.picker.open`, `theme.picker.apply(.applied/.failed)`,
  `theme.picker.close`), layout size, space label, one-handed, phonetic, font and engine
  setting changes (`betterkb.state` `ev=setting.change`/`language.change`/
  `theme.change`/`layout.size.change`/`one_handed.change`), candidate strip
  show/hide decisions and live motion settings (`betterkb.ui`
  `ev=strip.transition gate=target|collapse target=show|hide layout=expanded|collapsed duration_ms=... slide_dp=... ease_pct=... interrupted=0|1`
  and `betterkb.state ev=strip.motion.change gate=settings|reload ...` with
  `ui.strip.*`/`state.strip_motion.*` metrics; no candidate/text content);
  debug-only `ev=snippets.insert len=<n>` and counter `snippets.insert`.
- engine/storage/exceptions: cold-open/init/save timing histograms
  (`engine.cold_open_ms`, `engine.cold_profile_ms`, `engine.cold_hints_ms`,
  `engine.cold_stage_ms`, `engine.cold_engine_ms`, `engine.cold_data_ms`,
  `engine.init_library_ms`, `engine.init_library_wait_ms`,
  `engine.init_native_ms`, `engine.init_state_ms`, `engine.init_refresh_ms`,
  `engine.init_total_ms`, background `engine.init_q6_ms`,
  `engine.init_q6.loaded`/`engine.init_q6.unavailable`,
  `engine.preload.failed`, `engine.trim_memory`, `engine.trim_ms`,
  `engine.save_ms`), lazy data staging events `betterkb.data`
  `ev=data.stage`/`ev=data.stage_failed` (`trigger`, `profile`, `groups`,
  `requested`, `copied`, `skipped`, `copied_bytes`, `skipped_bytes`,
  `stale_removed`, `state`, `marker`, `manifest_ms`, `state_ms`, `copy_ms`,
  `marker_ms`, `elapsed_ms`, `result`, `reason`, public asset `file`) with
  metrics `data.stage.*`, state write/read failures, queue drop/sink failure
  counters, and caught clipboard/asset/selection/haptic/IME/settings
  exceptions with metric counters;
- tuning backend (`src=tuning`, debug only): `ev=set`, `ev=preset`,
  `ev=feature`, `ev=feature_profile`, `ev=reset`, `ev=tuner.enable`,
  `ev=tuner.signal`, `ev=tuner.reject`, `ev=tuner.apply`, `ev=tuner.reset`
  with numeric/config fields only (no typed words or clipboard text);
  metrics `tuning.set`, `tuning.set.clamped`, `tuning.set.unknown`,
  `tuning.preset`, `tuning.preset.unknown`, `tuning.feature.set`,
  `tuning.feature.unknown`, `tuning.feature_profile`,
  `tuning.feature_profile.unknown`, `tuning.tuner.accept`,
  `tuning.tuner.reject`, `tuning.tuner.clamp`. Details: [tuning.md](tuning.md).
- `src=autocorrect ev=runtime_config` (debug only, release-silent) -
  opt-in runtime scoring/guard configuration changes and persisted fallbacks:
  `field` (`mode`/`variant`/`guard`/`reset`), `ok`, `changed`, `mode`
  (`legacy`/`unified`), `variant`, `guard`, `gate` (`config`/`state_load`) and
  `reason` (`applied`/`persisted`/`unknown_value`/`unknown_fallback`/`reset`).
  Metrics `autocorrect.runtime_config.set`, `.unknown`, `.fallback` and
  `.reset`. No user text is logged; disabled debug logs and release builds
  emit no line or metric. Details: [tuning.md](tuning.md).
- IME input-view lifecycle (debug only, `betterkb.session`):
  `ime.input_view action=create|recreate|reuse|attach|skip parent=<type> detach=none|removed|failed elapsed_ms=<n> reason=<source>`
  records view creation, framework reuse, stale-parent detach in
  `onCreateInputView`/`setInputView`, and post-destroy skips without logging
  normal `release()` calls. `ime.profile_reload action=restart|skip reason=<why> elapsed_ms=<n>`
  records the coalesced profile-change release/start.
  `ime.start_input type=<n> caps=<n> options=<n> restarting=<true|false> new_field=<true|false> mode_before=<mode>`
  records each input-view start and whether Android began a new field, so a
  symbols/numbers reset on field switch is traceable without typing text.
  Metrics:
  `ime.input_view.action.<action>`, `ime.input_view.detach`,
  `ime.input_view.detach_failed`, `ime.start_input.new_field`,
  `ime.start_input.same_field`, histograms `ime.input_view_ms` and
  `ime.profile_reload_ms`, and `ime.profile_reload.<action>`. Grep
  `betterkb.session: ime.input_view` or `ime.profile_reload` in the exported
  log; release builds emit neither logs nor metrics.
- metrics snapshots use the shared line format
  `metric name=<name> count=<n> min=<n> max=<n> sum=<n> avg=<n>` and include
  `metrics.dropped` when the metric-name cap is exceeded.

Example line:

```text
lvl=debug src=autocorrect ev=decision typed="веером" known=true typed_count=1 maxd=2 cand="вечером" cand_count=1024 cost=0 accepted=true gate="known_rare" pipeline="commit" stage="known_rare" family="known_guard" decision="known_rare" outcome="accepted" typed_len=6 cand_len=6 lang=ru blocked=0 feature_profile="balanced" features="deep_scan=1,known_weak_kept=1,verb_guard=1,ru_yo_fold=1"
```

## Retrieval

Pull and merge all on-device files into a local directory:

```bash
python3 tools/pull_debug_logs.py --serial <id> --out betterkb-logs
# -> betterkb-logs/betterkb-perf-merged.log, betterkb-logs/raw/..., manifest.json
```

Direct one-liner for the current day:

```bash
adb exec-out run-as ru.betterkb.mobile cat files/logs/betterkb-perf-$(date +%F).log
```

The existing host collector (`betterkb-log-collector.sh` streaming logcat tag
`betterkb.perf`) remains a fallback; `LogcatSink` preserves that tag.

### Debug-only export without `run-as`

When `run-as` is unavailable (some emulators/user builds), a debug APK can copy
its logs and metrics into the app external files directory:

```bash
adb shell am broadcast -a ru.betterkb.mobile.action.EXPORT_DEBUG_LOGS -p ru.betterkb.mobile
adb pull /sdcard/Android/data/ru.betterkb.mobile/files/debug-logs betterkb-logs-export
```

The receiver exists only in the debug manifest (`src/debug`); release builds
have no receiver, no export directory and no file/logcat sink. The export
folder contains raw `betterkb-perf-*.log` files, `metrics.txt` (Android
metrics) and, when an engine is open, `core-metrics.txt` (Blood metrics).
`DebugLogExportCopier` replaces only its managed files on each export so the
export directory stays bounded.

### Share logs (debug only)

In a debug build open Settings, open the Developer section and tap
`Отправить логи` / `Send logs`. The dialog has two
checkboxes, both on by default:

- `Скрыть набранный текст` / `Hide typed text` replaces user words,
  candidates and letter taps with non-reversible per-export tokens.
- `Зашифровать паролем` / `Encrypt with password` encrypts the archive with
  AES-256-GCM using a key derived from the passphrase with
  PBKDF2-HMAC-SHA256. Use the passphrase agreed with the log recipient.

Turning either checkbox off opens a large red `ТЫ УВЕРЕН?` / `ARE YOU SURE?`
warning dialog. Disabling encryption explains that the file will be sent
unencrypted and readable by anyone in the chat. Disabling text redaction
explains that typed words and candidates will remain in the logs. If both are
off the warning lists both risks. The checkbox stays disabled only after the
explicit confirm button is tapped; Cancel, Back or dismissing the dialog
restores the checkbox to ON. The transitions live in pure-Java
`DebugLogSharePolicy` and are unit tested.

On confirm the app flushes the log queue, builds a zip under app cache
(`cache/log-share/betterkb-logs-YYYYMMDD-HHmmss.zip` or `.zip.enc`), deletes
older share files, and opens the Android share chooser titled
`Отправить логи` / `Send logs` with a `FileProvider`
read grant. The chooser lists installed apps that accept the MIME type;
`application/zip` is used for a plain zip and `application/octet-stream` for
an encrypted file. Errors show a toast and are logged as `ev=share` /
`ev=share.launch` with `result=error reason=...` plus `share.*` metrics. The
passphrase is never logged or stored. A debug-only `FileProvider` in
`src/debug/AndroidManifest.xml` exposes only `cache/log-share/`; release builds
have no button, provider, receiver or share files.

#### Redaction policy

Redaction applies to exported logs without changing event names, gates,
reasons, flags, counts, timings, language, mode or metrics lines. It covers
the audited user-text fields and plain perf lines:

- Blood structured fields: `word`, `typed`, `cand`, `cands`, `first`, `text`
  (row rule tail), `label` when the value is a letter/digit (control labels
  `space`, `⌫`, `⏎`, `⇧`, `123`, `symbols`, `ABC` and punctuation stay), and
  `from`/`to` on commit/autocorrect events. State transitions keep their
  `from`/`to` values (`ru`/`en`, themes, modes).
- Plain Android perf lines: `engine.tap=`, `engine.slideTap=`, `tap=`,
  `label=`, `target=`, `mod=`, `value=` on hold-pick, `tapDrop` key labels,
  `candidate popover <word>` and the bracketed candidate list in
  `candidates bg=...`.
- `cands` and bracketed candidate lists are split by comma and each item is
  tokenized, so candidate order and count stay visible.
- Tokens are `u<length>_<10 hex chars>` from HMAC-SHA256 with a random
  32-byte key created for one export. Equal raw words map to the same token
  inside that export (`typed`/`from`/`word`/`cand`/`cands` correlate), and a
  fresh key per export prevents cross-export matching or dictionary lookup.
- Metrics files contain only static metric names and numbers, so they are
  copied unchanged. Session headers keep device/version/locale settings but no
  typed text. User dictionary files and private state exports are not
  included. Stack traces are not rewritten, so avoid sharing a log whose
  exception message itself contains user text.

#### Encryption format and decryption

Encrypted archives use a versioned binary header followed by AES-256-GCM
ciphertext and a 16-byte tag. All lengths are fixed for version 1 and all
integers are big-endian:

| Offset | Size | Field |
|---|---|---|
| 0 | 8 | magic `BKBLOG1\n` |
| 8 | 1 | version `1` |
| 9 | 4 | PBKDF2-HMAC-SHA256 iterations (`200000` in app) |
| 13 | 16 | random salt |
| 29 | 12 | random IV |
| 41 | rest | AES-256-GCM ciphertext with 16-byte tag |

The 41-byte header is authenticated as AAD. Each export uses fresh random
salt and IV. Decrypt with the single-file Java tool:

```bash
java tools/LogDecrypt.java betterkb-logs-20270101-120000.zip.enc '<passphrase>' betterkb-logs.zip
unzip -l betterkb-logs.zip
```

The tool exits with code 0 on success, 2 for usage, 3 for a wrong passphrase
or tampered header/ciphertext, and 4 for file I/O errors. It only prints the
decrypted byte count and output path, never the passphrase or plaintext.
Plaintext zip bytes are never written to disk when encryption is enabled;
unencrypted mode writes only the sanitized zip (or raw zip if redaction was
confirmed off). Share files are deleted before the next share, so pull the
last file before sharing again if needed.

### Analysis report

`betterkb analyze-logs` is the Blood log analyzer (`pkg/kb/log_analysis`,
CLI `app/betterkb/cli/log_commands.blood`). It reads one or more merged log
files or a debug export directory (`betterkb-perf-merged.log`, or sorted
`*.log` plus `metrics.txt`/`core-metrics.txt`) and produces a compact human
report and deterministic JSON. Run it locally; never commit exported logs,
raw user text or generated reports to the repository.

```bash
# Default human report: overview, autocorrect, settings/UI, next-word, perf, errors
./build/betterkb analyze-logs betterkb-logs/betterkb-perf-merged.log

# Debug export directory, only the autocorrect and perf sections, 12 rows/sample max
./build/betterkb analyze-logs --section autocorrect,perf --top 12 betterkb-logs-export

# Time/session/language/gate filters and changed-events only
./build/betterkb analyze-logs --since "2027-01-01 10:00" --until "2027-01-01 11:00" \
  --session 2 --lang ru --gate no_candidate betterkb-logs-export
./build/betterkb analyze-logs --only-changed --section settings betterkb-logs/betterkb-perf-merged.log

# Machine JSON to stdout, or to a file together with a text report copy
./build/betterkb analyze-logs --json - betterkb-logs-export
./build/betterkb analyze-logs --json report.json --report-out report.txt betterkb-logs-export
```

Filters: `--since TS`/`--until TS` (inclusive, `YYYY-MM-DD[ HH:MM[:SS[.mmm]]]`),
`--session N` (1-based after session grouping; rotated files keep the current
session until `session.start`), `--lang CODE` (lines carrying `lang=`),
`--source NAME` (structured `src` or tag source), `--gate NAME` (lines carrying
`gate=`), `--only-changed` (suppresses consecutive identical fields for the
same `source/event`), `--section NAME` (repeatable/comma:
`overview|summary`, `autocorrect`, `settings`, `nextword|next-word`, `perf`,
`errors`, or `all`), `--top N` (default 8; bounds rows, examples, slowest
samples and list records). Inputs are positional or `--input PATH` and can be
repeated. Exit codes: `0` ok, `1` unreadable/non-UTF-8 input, write failure or
input with only malformed lines, `2` usage/missing input. Errors go to stderr;
the tool never silently succeeds on a missing path.

Session grouping creates an implicit session `#1` for valid lines that appear
before the first `session.start`. When that first explicit `session.start`
arrives while the implicit session has no `version` or `build`, the implicit
session inherits both fields from the header. Logs with no explicit
`session.start` keep an empty build on the implicit session. `builds` counts
session records by `version/build` (or `version` when build is empty), so its
total matches the sessions that carry build metadata.

The report keeps raw refresh spam collapsed: candidate refreshes are counted
by gate/kind, next-word sets and words are aggregated, settings/UI events are
counted with bounded records, and timings are summarized. The default report is
one terminal page; each section can be selected independently.

JSON uses `"schema":"betterkb.logs.analysis.v1"` and deterministic field order:
top-level `schema`, `filters`, `inputs`, and only the selected sections
`overview`, `autocorrect`, `settings`, `nextword`, `perf`, `errors`. All count
maps are objects with lexicographically sorted keys; list records are in
input order or sorted by count/name as documented below and bounded by
`--top`. Every retained record includes `file` and 1-based `line` for
drill-down into the raw log.

- `filters`: `since`, `until`, `lang`, `source`, `gate`, `has_session`,
  `session`, `only_changed`, `sections`, `top`.
- `inputs`: `files`, `file_count`, `lines_scanned`, `blank_lines`,
  `malformed_lines`, `lines_valid`, `lines_matched`, `suppressed_unchanged`,
  `malformed_samples` (`{file,line,example}`).
- `overview`: `time` (`{first,last,gap_threshold_ms}` where gaps are >=120000
  ms), `levels` (`{debug,info,warn,error}`), `counts` (`events`, `sessions`,
  `warnings`, `errors`, `fatal_crashes`, `dropped_logs`, `anomalies`),
  `sessions` (`{index,label,start,end,stopped,version,build,model,api,lang,
  ui_lang,theme,layout,boxed_keys,engine_lang,engine_theme,engine_layout,
  events,warnings,errors}`), count maps `builds`, `themes`, `languages`,
  `ui_langs`, `models`, `sources`, `events`, `gates`, `candidate_refresh`
  (`{total,gates,kinds}`), `gaps` (`{count,max_gap_ms,top:[{from,to,gap_ms}]}`),
  `rotations` (`{files,boundaries,timestamp_regressions,regression_samples}`),
  and `anomalies` (`{code,severity,detail}`; codes include `dropped_logs`,
  `crash`, `repeated_crash`, `repeated_errors`, `missing_sessions`,
  `malformed_lines`, `timestamp_regressions`).
- `autocorrect`: `decisions_total`, `accepted`, `rejected`, `known_user`,
  `user_fixed_events`; `corrections` (accepted decisions with `timestamp`,
  `file`, `line`, `lang`, `typed`, `to`, `cand`, `gate`, `accepted`, `blocked`,
  `known`, `typed_count`, `maxd`, `cand_count`, `cost`, `has_evidence`,
  `evidence`, `has_confidence`, `confidence`, `has_margin`, `margin`, `cands`,
  `source_event`); `rejected_gates` (`{gate,count,examples}` where examples
  keep up to 2 rejected records); `calibration` (`events`, `accepted`,
  `evidence`/`confidence`/`margin` float summaries `{count,min,max,avg}`,
  `decisions` records); `user_fixed` (`{word,lang,events,max_count,
  last_timestamp,file,line}`); `known_user_records`; `commits` (`total`,
  `autocorrected`, `corrections` with `typed/from/to/trigger/cands`).
- `settings`: count maps `state_events`, `theme_transitions` (`from->to`),
  `language_transitions`, `setting_changes` (`key=value`), `ui_events`,
  `share_warnings` (`kind/result`), `quick_preview_actions`,
  `dictionary_swipes` (`from->to`), plus `state_records`/`ui_records`
  (`{timestamp,file,line,source,event,fields}`). UI count keys and rendered
  record labels leave an event unchanged when it already starts with
  `variant.` or `${source}.`, and otherwise prefix it with `${source}.`;
  duplicate labels such as `final.variant.final.*` or
  `variant.c.variant.c.*` do not appear. JSON records keep the raw `source`
  and `event` fields.
- `nextword`: `refreshes`, `deferred_refreshes`, `empty_sets`,
  `duplicate_entry_sets`, `distinct_sets`, `distinct_words`, `top_sets`
  (`{cands,count}`), `top_words` (`{word,count}`), `q6` (`{score_count,
  score_gates,load_count,load_results,ctx_unknown,prev1_known,fallback_top,
  user_top,top_layers,reasons}`). `refreshes` and `top_sets` count actual
  `gate=next_word` predictions (plus legacy kind-only lines without a gate);
  `gate=defer kind=next-word` strip repeat lines are counted separately in
  `deferred_refreshes` so one prediction repeated while typing the next word
  does not look like a repeated suggestion set.
- `perf`: `timings` sorted by name, each `{name,unit,count,min,median,p95,
  max,mean,outliers,slowest:[{timestamp,file,line,value,unit}]}`; `unit` is
  explicit (`ms` for legacy timings, `us` for `q6_*_us`, `ns` for
  `span_*_ns`). Median is nearest-rank/average for even counts; outliers count
  values strictly above p95. `metrics` sorted by name (`{name,count,min,max,
  sum,avg}`).
- `errors`: `warnings`, `errors`, `fatal_crashes`, `groups`, `groups_list`
  sorted by count desc then signature (`{signature,level,count,first_ts,
  last_ts,file,line,example}`).

All analyzer fixtures/tests use synthetic authored logs only:
`pkg/kb/log_analysis/log_analysis_tests.blood` (parser/fields/escapes,
normalization, sessions/rotations/gaps, each report section, filters, JSON
determinism, empty input) and `app/betterkb/tests/log_analysis_tests.blood`
(CLI files/JSON/export directory/error exits). CI runs them through the normal
`blood test` job; there is no Python analyzer self-test.

## CLI

```bash
# File sink with rotation (implies --log debug when no level is given)
betterkb --log debug --log-file /tmp/betterkb.log repl

# Without a file path events go to stderr; default is disabled/no-op
betterkb --log info --data data autocorrect ru превет
```

## Privacy and release

- Debug logs may contain typed words, candidates and editor context while
  debug logging is enabled; they stay in app-private storage and are only read
  via `run-as` on a debuggable build. The share flow defaults to redacting
  that text and encrypting the archive; disabling either requires the loud
  confirmation.
- Release builds have no file sink, no logcat forwarding and no formatting/IO
  overhead from `DebugLog`; the debug flag remains off and telemetry stays off.
- Any future non-debug sink must be explicitly enabled through
  `DebugLog.configure`/a new config path rather than changing call sites, and
  must keep the same privacy gate.

## Tests

- Blood: `pkg/kb/logging/logging_tests.blood` (levels, disabled no-op,
  formatting, bounded eviction, callback sink, file rotation/retention and
  storage-failure tolerance), `pkg/kb/logging/std_log_tests.blood` (`std.Log.Sim`
  events/levels/fields/spans/failure status/isolation, adapter key=value and
  metrics mapping, disabled no-format/no-allocate proof and keyboard parity),
  `pkg/kb/logging/metrics_tests.blood` (disabled
  metrics, counters/histograms, capacity overflow/dropped accounting, log-event
  metrics), `pkg/kb/logging/observability_tests.blood` (structured sink/level
  config stub), `pkg/kb/keyboard/tests/diagnostics_tests.blood`
  (autocorrect/state diagnostics, disabled path),
  `pkg/kb/keyboard/tests/tap_bias_tests.blood` (bounded tap-bias estimator,
  raw-gate parity, saved biased correction, privacy clearing and debug-only
  `tap_bias.observe`/`tap_bias_gate`/`tap_bias.clear` fields and metrics),
  `pkg/kb/keyboard/tests/tap_geometry_tests.blood` (bounded per-key-label
  geometry estimator cold defaults, outlier/window/clamp/scatter/label-cap
  bounds, baseline-scatter gate envelope fallback, byte-identical cold
  gate/cost parity, per-key
  gate/cost application, privacy/layout/trim resets and debug-only
  `tap_geometry.observe`/`tap_geometry_apply`/`tap_geometry.clear` fields,
  `envelope`, and metrics),
  `app/betterkb/tests/logging_tests.blood` (CLI options/file output),
  `pkg/kb/log_analysis/log_analysis_tests.blood` and
  `app/betterkb/tests/log_analysis_tests.blood` (Blood log parser/analyzer and
  `analyze-logs` CLI, synthetic logs only),
  `app/betterkb-mobile/tests/logging_tests.blood` (FFI enable/filter/drain,
  `ev=init.open` timing fields/metrics and snapshot/clear),
  `app/betterkb-mobile/tests/lazy_tests.blood` (`bkb_ensure_q6` absent-model
  fallback).
- Android JUnit: `EngineDataStagingTest` (stable `data.stage` log/metric
  fields and failure reasons), `logging/LogFormatterTest`, `logging/DebugLogFileSinkTest`
  (append across sessions/days, size rotation, day retention, disabled config,
  storage failure tolerance), `logging/DebugLogTest`,
  `logging/DebugMetricsTest` (disabled no-op, counters/histograms, bounded
  capacity), `logging/DebugLogExportCopierTest` (export copy/stale cleanup/
  failure tolerance), `logging/DebugLogQueueTest` (queue/sink flush, full-queue
  drop metric, shutdown), `logging/DebugLogRedactorTest` (sensitive fields,
  control labels, plain perf lines, correlation, metrics/state untouched),
  `logging/DebugLogCryptoTest` (AES-GCM roundtrip, wrong passphrase, unique
  salt/IV, tamper/truncation rejection, host `tools/LogDecrypt.java` cross-test),
  `logging/DebugLogArchiveBuilderTest` (redacted/encrypted archives, naming,
  stale cleanup, error results), `logging/DebugLogSharePolicyTest` (confirm/
  cancel checkbox transitions and combined warning), `settings/TuningSettingsTest`
  (preset/reset catalog, clipboard_suggestions exclusion, event lines/metrics),
  settings frontend observability tests `settings/core/SettingsTelemetryTest`
  (stable `ev=variant.final.*` formatter, timed `duration_ms` and `.ms`
  metric, bounded newline-safe fields, silent disabled/release-gated sink),
  `SettingsNavigatorTest`, `SettingsSearchIndexTest`, `ThemePaletteCacheTest`,
  `DictionaryModelTest`, `QuickActionsModelTest`, `StripMotionSettingsTest`
  (strip animation bounds/defaults, normalization, fake `PrefsGateway`
  persistence) and model tests.

### Settings frontend observability (`betterkb.final`)

Android settings emits debug-only structured events through
`settings/core/SettingsTelemetry` (tag `betterkb.final`, line
`ev=variant.final.<event> ...`, metric `variant.final.<event>`; timed events
also observe `variant.final.<event>.ms`). The facade writes only through the
existing `DebugLog`/`DebugMetrics` gates; when `DebugLog.isEnabled()` is false
(release or logging disabled) it performs no formatting, logging or metrics.
Fields are key=value only, newline-sanitized and bounded to 280 characters;
typed input, dictionary words, clipboard content and passwords are never
logged. Grep `ev=variant.final.` (or `variant.final.` in metrics snapshots)
for navigation/render reasons, palette cache hits/misses, theme sync/change,
home search/readiness/collapse/test-input transitions, home test completion persistence (`ev=variant.final.home.test_persist` with `action=save|clear`, bounded `source=`, `reason=`, `persisted=` fields; never typed text), tuning presets/editor/
tuner, appearance keys/font/size/preview (including
`ev=variant.final.appearance.strip_motion gate=live|reset duration_ms=... slide_dp=... ease_pct=...`
when the advanced strip motion sliders change or reset), sound/vibration test
results, language/phonetic/one-handed, dictionary tab/filter/add/block/unblock/forget/
swipe/refresh, local frequency-list picker/import/apply/remove
(`ev=variant.final.private_pack.*` with `gate=`, `lang=`, `result=`, `reason=`,
`bytes=`, `words=`, `line=`, `sha256=`, `duration_ms=`; never the file name or
file contents), quick drag/reorder/preview, license open/read and debug-only
profile/autocorrect/share flows. Keyboard runtime (debug only) also logs
`betterkb.state ev=strip.motion.change gate=settings|reload ...` and
`betterkb.ui ev=strip.transition gate=target|collapse target=show|hide layout=expanded|collapsed duration_ms=... slide_dp=... ease_pct=... interrupted=0|1`
with bounded `state.strip_motion.*`/`ui.strip.*` counters.
`betterkb analyze-logs --section settings`
classifies these lines as UI events/counts and keeps the existing
`theme.change`, `language.change`, `setting.change`, `share.warning`,
`dictionary.swipe` and `quick.preview.open` aggregations.
- Matrix/exploration traces: `eval external --experiment-state` emits
  `autocorrect_experiment_state` (all effective knob values, counts-only; no
  typed/candidate text), `autocorrect_deep_on_empty_config`, and
  `ext_activation_total` lines with bounded `mechanism`/`state`/`count`
  counters. `ext_candidate_score_audit` and `ext_candidate_score_audit_cross`
  provide gate/cross-tab decision counts; `eval_matrix.py` aggregates them into
  `activation.csv`, `gating.csv`, `crosses.csv`, `states.csv` and
  `matrix.json` without raw logs in the dashboard. A requested mechanism with
  zero activation is reported as `MECHANISM_NOT_ACTIVE` with a stable reason
  instead of a quality score. For a single-arm debug replay use
  `./build/betterkb --log debug --log-file /tmp/betterkb-arm-<id>.log eval
  external --data-dir build/data --experiment-state "<spec>"`; release builds
  stay silent and hard guards stay locked on in production settings.
- Tool: `python3 tools/pull_debug_logs.py --self-test`; `tools/LogDecrypt.java`
  is exercised from `DebugLogCryptoTest` in CI. The log analyzer is Blood code
  tested by `blood test` and has no Python counterpart.

### Eval tap-simulation diagnostics

`betterkb eval external --tap-sim <profile>` writes counts-only
`ext_tap_sim_*` lines to CLI stdout; it adds no runtime log events and leaves
release/diagnostic logging gates unchanged. Typing during a tap-sim run still
goes through the existing debug-only `src=typing ev=tap` and autocorrect events
(which contain words in debug builds), and the eval drains those lines per case
as it already does. New diagnostic lines contain only stable enum names and
counts: profile/mode/radius/bias, rows, taps, gate active/samples/allowed/
blocked/bypass, tap-bias/geometry/noise-habits live state, shape-likelihood
status/matched/nonzero counts, skip reasons and outcome buckets. Use
`ext_tap_sim_gate ... active=`/`samples=` and `ext_tap_sim_shape ... term_nonzero=`
to prove the tap-dependent mechanism activated; zero activation means
`MECHANISM_NOT_ACTIVE`, not "no gain". Unit assertions live in
`pkg/kb/eval/tap_sim_tests.blood` (tap coordinates, gate allowed/blocked,
context prefix, unsupported skips, counts-only output, logging silence when
the log is disabled) and `app/betterkb/tests/eval_tests.blood` (CLI usage).
