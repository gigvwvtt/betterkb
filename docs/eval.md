# Evaluation, benchmarks and CI workflows

betterkb keeps deterministic evaluation fixtures in the repository and runs
measurements in GitHub Actions. This page describes what the evaluation
modules cover, how to run them, and which CI workflow owns each result.

## Deterministic evaluation

The modules in `pkg/kb/eval/` build their local inputs from the authored
synthetic corpus in `fixtures/mini/`, the repository's own public dictionaries
and layouts in `data/public/`, or authored test cases. Dev/golden/noise/spatial
tests load `fixtures/mini/`; the rank-band held-out split and swipe replay
tests load `data/public/`. A separate report-only external suite adds two
small frozen fixtures with full provenance under
`pkg/kb/eval/fixtures/external/`: RuSpellGold derived Russian word pairs
(Apache-2.0) and Tatoeba held-out RU/EN sentences (CC BY 2.0 FR). No gesture,
touch or swipe corpus is copied into the repository.

| Module | Responsibility |
|---|---|
| `autocorrect_corpus.blood`, `autocorrect_scorecard.blood` | Curated, logged-regression, reported and synthetic RU/EN typing slips, protected negative inputs and outcome rates. Phrase, quote, apostrophe and multiword families are separate from the base set. |
| `morphology_cases.blood` | Authored RU/EN morphology protection cases kept separate from the base corpus. |
| `heldout_corpus.blood` | Dictionary rank-band held-out targets, deterministic synthetic mutations and OOV negatives. Also reads the held-out swipe replay manifest `pkg/kb/eval/fixtures/replay_traces.tsv`. |
| `swipe_corpus.blood`, `swipe_scorecard.blood` | Synthesized swipe traces from the layouts and dictionary words, with top-1, top-3, rank-miss and beam-miss counts. |
| `spatial_noise_eval.blood`, `noise_sweep.blood` | Deterministic touch noise at 0, 0.13, 0.22, 0.31 and 0.60 key spacing. Measures autocorrect accuracy, protected-input preservation, false corrections and candidate prefix presence. |
| `tap_bias_eval.blood` | Deterministic per-user tap-bias experiment: authored training words with a rotating 0.13 noise pattern and fixed `(0.25, 0.0)` bias train the bounded aggregate; tap sweeps at 0.31/0.55/0.60 compare raw (bias-inactive) and calibrated (bias-subtracted) spatial gate decisions on curated and `data/public` held-out cases. |
| `tap_geometry_eval.blood` | Deterministic opt-in per-key-label tap geometry experiment: authored training words with row-derived or asymmetric per-label bias and rotating 0.13 noise train the bounded per-key bias/scatter model; paired sweeps at 0.13/0.22/0.31/0.40/0.48/0.55/0.60 compare opt-in cold geometry (legacy aggregate-bias fallback) against adapted per-key geometry on dev/validation splits, unified scoring and pool modes, and `data/public` held-out cases without raw device data. |
| `nextword_eval.blood` | Learned next-word ranking over authored RU/EN pairs. |
| `production_nextword_eval.blood` | Production next-word pipeline evaluation through `kb.keyboard.refresh_candidates` (legacy candidates, Q6 union, fused ranking, display restoration): top-1/top-3 accuracy, wider coverage, MRR, non-empty rate, OOV-context rate, generic fallback rate, odd-low-frequency top-1 rate, user-top rate, source mix, and authored personalization replay before/after adaptation and rollback. The odd-low metric counts model-only rare/fallback top-1 without explicit user, learned or n-gram evidence. Output uses stable `prod_nextword_eval` and `prod_personalization_eval key=value` lines. |
| `q6_eval.blood` | Q6 context-model next-word evaluation over authored probes or a held-out corpus: top-1, top-5, coverage, MRR, in-vocabulary rate and next-token perplexity. Output uses stable `q6_eval key=value` lines. |
| `q6_display_eval.blood` | Authored synthetic display-side Russian `е`/`ё` restoration cases for Q6 surface output: restored (`еще` -> `ещё`), ambiguous minimal pairs (`все`/`всё`, `берет`/`берёт`, `все-таки`/`всё-таки`) and negative exact/already-`ё`/missing cases. Output uses stable `q6_display_eval key=value` counts; canonical Q6 metrics stay unchanged. |
| `unified_scorecard.blood` | Shared rows, text report and `betterkb.eval.unified.v1` JSON. Rates come from the same helpers for both renderers. |
| `autocorrect_feedback_eval.blood` | Report-only deterministic replay for opt-in correction feedback: revert suppresses a repeat, accepted evidence boosts the next use, incognito and no-learning fields write nothing, decay/LRU bounds, and empty-feedback legacy/unified parity. Reads `pkg/kb/eval/fixtures/feedback_replay.tsv` and prints stable `autocorrect_feedback_eval key=value` lines. |
| `noise_habits_eval.blood` | Report-only deterministic synthetic replay for opt-in adaptive tap noise habits: high-noise training tightens noisy gate decisions, revert counters tighten conservatively and accepted-only counters stay neutral, low-noise parity and protected negatives are preserved, privacy/incognito/no-learning/language/trim/state-load/learned-clear/disable clearing, window/counter bounds and decay, history undo/redo rollback, and debug-only/release-silent logging. Prints stable `noise_habits_eval key=value` lines for legacy and unified modes. |
| `tap_sim.blood`, `tap_sim_tests.blood` | Opt-in synthetic tap simulation for the external eval suite: `--tap-sim off|center|noise:<radius>|bias:<dx>:<dy>:<radius>` types each eligible target token through production `tap_key_at` with rotating `noise_offset` and optional fixed bias, so the spatial gate, shape-likelihood evaluator and word-tap state see real `word_tap_x`/`word_tap_y`. Default `off` keeps the plain `set_text` path. Emits counts-only `ext_tap_sim_config`, `ext_tap_sim_taps`, `ext_tap_sim_gate`, `ext_tap_sim_state`, `ext_tap_sim_shape`, `ext_tap_sim_skip` and `ext_tap_sim_outcome` lines. Knob for matrix sweeps: `--tap-sim` profile, default `off`, radius range `0.0..2.0`, bias range `-2.0..2.0`; activation is reported by `ext_tap_sim_gate active`/`samples` and `ext_tap_sim_shape term_nonzero`, and a zero-activation run is `MECHANISM_NOT_ACTIVE`. |
| `external_eval.blood` | Report-only external evaluation over frozen RuSpellGold word pairs, Tatoeba held-out sentences, clean-room protected negatives and expanded context/hard-negative fixtures: parsers with skip-reason counts, fixture bytes/SHA-256, deterministic bootstrap/Wilson confidence intervals, deterministic dev/val/test split metadata, per-group typo breakdowns, folded-ё `folded_equiv` and informational `exact_yo` fields, counts-only kept-row gate and candidate-stage attribution, candidate-generation probe and kept-row candidate/winner trace, hard-guard morphology attribution and no-candidate target-coverage diagnostics, evaluation-only context typo fixture builder/eval plus committed v2 context typo fixture parser/eval, row-disposition funnel cross-audit, Q6 corpus metrics and production next-word pipeline metrics. Output uses stable `ext_typo_eval`, `ext_typo_partition_eval`, `ext_typo_pipeline_eval`, `ext_typo_gate_eval`, `ext_typo_stage_eval`, `ext_typo_candidate_probe`, `ext_typo_winner_trace`, `ext_typo_morph_guard_eval`, `ext_typo_coverage_eval`, `ext_typo_absent_source_eval`, `ext_context_typo_eval`, `ext_context_typo_family`, `ext_context_v2_eval`, `ext_context_v2_family`, `ext_context_v2_split`, `ext_context_v2_tuning`, `ext_negative_eval`, `ext_negative_summary`, `ext_hard_negative_eval`, `ext_hard_negative_summary`, `ext_row_funnel`, `ext_row_funnel_summary`, `ext_row_funnel_total`, `ext_autocorrect_scoring_eval`, `ext_autocorrect_scoring_split_eval`, `ext_scoring_diag` and `ext_nextword_eval key=value` lines. |
| `scoring_diag.blood` | Bounded counts-only aggregation of debug-only unified scoring events for report-only evaluation: parses `src=autocorrect ev=scoring_decision` and the matching final `ev=decision` gate, then emits `ext_scoring_diag` lines grouped by scope, language, family, deterministic split and outcome. Fields cover candidate counts, accepted gates, context terms and floor/OOV counts, margin and rival pass counts, means and fixed-bucket histograms. No raw word text. |
| `candidate_score_audit.blood` | Bounded counts-only candidate scoring/filter/final-gate attribution for both legacy and unified reports. Parses debug-only `ev=decision`, `ev=calibration` and `ev=candidate_trace` lines for typo, context, context-v2 typo/negative and protected/hard-negative rows and emits `ext_candidate_score_audit` lines for `dev`/`val`/`devval` splits only. Fixed axes cover final gate, gate family, target candidate trace/winner state, candidate source/type, correction class, typed class/length, shape guard, candidate raw touch cost, context activity/length/spatial cross-tabs, threshold/evidence/rival pass, score margins/ratios and scoring components. Raw typed, expected and candidate text never enters output. |
| `verifier_trace.blood` | Counts-only per-row expected-change trace rows (`ext_verifier_row`) and trace header (`ext_verifier_trace`) emitted by `eval external --verifier-trace PATH`. Each row carries a stable 16-hex synthetic id, scope/language/dev-val split, finite outcome class (`ok`/`kept`/`wrong`/`negative_kept`/`false_correction`), final gate/gate-family/stage/source, target/winner state, typed length/known class, family/category and mechanism activation fields (`taps`, `shape_status`, `shape_active`, `shape_rank_delta`, `spatial_active`, `tap_state`, `deep_attempted`, `deep_on_empty_attempted/found/reason`, `morph_guard/point`, `guard_blocked`, `evidence_active`, threshold/rival pass). No raw typed, expected, candidate or context text can enter a row. |
| `timing.blood` | In-process `kb.keyboard.load` and `load_lazy` samples. The first full load is the cold sample and later loads are warm-cache medians. These are load approximations, not keyboard-show or device timings. |
| `golden.blood`, `golden_snapshots.blood` | Builders for autocorrect, candidates, swipe, next-word and spatial-gate snapshots, plus read-only check and explicit update helpers. |

Fixtures live in `pkg/kb/eval/fixtures/`:

- `golden_autocorrect.txt`
- `golden_candidates.txt`
- `golden_swipe.txt`
- `golden_nextword.txt`
- `golden_spatial_gate.txt`
- `replay_traces.tsv`
- `feedback_replay.tsv` (local scenario manifest: `id`, `lang`, `scenario`, `typed`, `candidate`)
- `external/ru_spelling.tsv` (442 RuSpellGold derived word pairs)
- `external/tatoeba_ru_heldout.tsv`, `external/tatoeba_en_heldout.tsv`
  (500 held-out sentences per language with per-row author attribution)
- `external/protected_negatives_ru.tsv`, `external/protected_negatives_en.tsv`
  (425/417 clean-room protected negatives; original files unchanged)
- `external/context_typo_ru_v2.tsv`, `external/context_typo_en_v2.tsv`
  (3,760/3,901 expanded deterministic context typo and negative rows with
  per-row author and dev/val/test split metadata)
- `external/hard_negatives_ru.tsv`, `external/hard_negatives_en.tsv`
  (940/940 expanded clean-room hard negatives including `distractor` and
  `injected` categories, with dev/val/test split metadata)
- `external/NOTICE.md`, `external/manifest.json`,
  `external/licenses/Apache-2.0.txt`,
  `external/licenses/Tatoeba-CC-BY-2.0-FR.txt`

Autocorrect feature switches (`deep_scan`, `known_weak_kept`, `verb_guard`,
`ru_yo_fold`) default to the `balanced` profile, so the committed RU/EN
scorecards and golden fixtures stay pinned to current dev behavior.
`pkg/kb/keyboard/tests/autocorrect_features_tests.blood` covers flag on/off
behavior, profile persistence and hard-guard independence without changing the
default evaluation outputs; `docs/tuning.md` lists the profile matrix.

The golden check never writes in normal test or CI runs. Refresh snapshots
only from a built CLI with an intentional command and review the diff:

```bash
./build/betterkb eval report
./build/betterkb eval report --json
./build/betterkb eval golden
./build/betterkb eval golden --update
./build/betterkb eval timing
./build/betterkb eval q6 --lang ru --probes --model data/public/q6/q6_ru.bin --data-dir data/public
./build/betterkb eval q6 --lang en --model build/q6/en/q6_en.bin --corpus build/q6/en/heldout-en.txt --sample-mod 20
./build/betterkb eval external --data-dir build/data
./build/betterkb eval feedback --data-dir fixtures/mini
```

`eval report` loads the active data directory and prints RU/EN rows for
autocorrect, swipe, spatial-gate noise levels, tap-bias raw/calibrated
sweeps, opt-in tap-geometry cold/adapted sweeps, candidate prefixes and learned
next-word ranking. The tap-bias rows
form `tap_bias_raw_<label>` and `tap_bias_cal_<label>` pairs at labels
`0.31`, `0.55` and `0.60`, using fresh non-incognito keyboards trained by
`train_tap_bias_eval` and frozen during evaluation. The paired
`tap_geometry_cold_<label>` and `tap_geometry_adapted_<label>` rows use
`train_tap_geometry_eval` with row-derived per-label bias and compare cold
opt-in geometry (legacy aggregate-bias fallback) against trained per-key
geometry on identical biased taps. When per-key scatter stays at baseline and
the legacy aggregate distance is closer, the gate uses that fallback envelope
so adaptation never behaves worse than cold fallback; the high-noise 0.60
boundary stays non-regressing while scatter penalties still take precedence.
Legacy rows cover the broader 0.13/0.22/0.31/0.40/0.48/0.55/0.60 ladder;
prefixed rows add the validation case split (`tap_geometry_val_*`),
asymmetric mixed-axis bias (`tap_geometry_asym_*`), legacy-pool
(`tap_geometry_legacy_pool_*`), unified scoring (`tap_geometry_unified_*`) and
unified+pool (`tap_geometry_unified_pool_*`) pairs at 0.31/0.55/0.60.
Adaptation stays opt-in (`tap_geometry_enabled=false` by default) and cold
output reproduces legacy decisions. `eval report --json`
prints the same rows as JSON. The manual `evals.yml` workflow (suite `replays`)
appends the paired report rows to the job summary (`tap-geometry-eval.log`) as a
report-only check.

`eval q6` loads one BKLM v1, v2 or v3 model and prints stable `q6_eval key=value` lines.
Without `--corpus`, it evaluates the authored RU/EN probes through the model
and through the production keyboard next-word row with the context model off
and on, then prints `prod_nextword_eval` pipeline metrics (top-1/top-3,
coverage/MRR, OOV context, generic fallback, odd-low-frequency, source mix)
and a `prod_personalization_eval` authored adaptation/rollback replay. With
`--corpus`, it evaluates a UTF-8 file of one sentence per line (for example a
held-out Tatoeba artifact from `q6-data.yml`) using deterministic line
sampling (`--sample-mod`), ranking limit and token cap. The manual `evals.yml`
workflow (suite `external_q6`) runs the probe evaluation on the committed
public Q6 models and writes the results to the job summary and `q6-eval.log`;
`q6-data.yml` runs the held-out corpus evaluation after generating new models.

## External report-only evaluation

`betterkb eval external` reads only committed, frozen fixtures and the public
data/models already in the repository. It performs no network access, writes no
files and changes no production model, autocorrect policy or ranking behavior.
The manual `evals.yml` workflow (suite `external_q6`; the `guard` suite also
runs it to build its baseline) runs it report-only against the staged public
CLI data (`build/data`, which combines `data/public/` and
`data/open_morphology/`) and appends the output to the job summary and
`external-eval.log`.

Fixture provenance and license evidence live in
`pkg/kb/eval/fixtures/external/manifest.json`, `NOTICE.md` and `licenses/`.
The source table is:

| Fixture | Source | License | Rows | Transformation and caveat |
|---|---|---|---:|---|
| `ru_spelling.tsv` | RuSpellGold (`2023-05-26`, HF revision `8b6694e45ac9222bc705ee4af9d6367ac083ff5c`) | Apache-2.0 | 442 | Single-token lowercase Cyrillic edits from 1,711 sentence pairs across five domains; deduplicated; `kind=yo` for `е`/`ё`-only pairs (122) and `kind=spelling` otherwise (320); no sentences committed. The dataset card notes source-text copyright remains with original authors/publishers; the caveat is recorded in `NOTICE.md`. |
| `tatoeba_ru_heldout.tsv` | Tatoeba detailed export snapshot `2026-12-26` | CC BY 2.0 FR | 500 | Rows matching `sentence_hash(text, "betterkb-q6-v1") % 20 == 0`, 4 to 12 tokens, unique text, first 500 in ID order; per-row author preserved. 48 authors. |
| `tatoeba_en_heldout.tsv` | Tatoeba detailed export snapshot `2026-12-26` | CC BY 2.0 FR | 500 | Same selection rules as RU; 77 authors. |
| `context_typo_ru_v2.tsv` | Tatoeba held-out snapshot `2026-12-26` | CC BY 2.0 FR | 3,760 | Deterministic `betterkb-context-typo-v2` derivation from 235 eligible held-out sentences: 940 typo rows (`single_key`, `omission`, `transposition`, `two_edit`) and 2,820 negative rows (940 each `untouched`, `injected`, `distractor`); per-row author and split metadata (`dev`/`val`/`test` = 2,144/784/832). |
| `context_typo_en_v2.tsv` | Tatoeba held-out snapshot `2026-12-26` | CC BY 2.0 FR | 3,901 | Same derivation from 245 eligible sentences: 961 typo rows (226 `transposition` due to deterministic no-change skips) and 2,940 negatives (980 each); splits `dev`/`val`/`test` = 2,456/795/650. |
| `hard_negatives_ru.tsv` | betterkb clean-room + public AOSP-derived frequency wordlists (`data/public/ru_frequency.txt`, Apache-2.0) | Apache-2.0 | 940 | Expansion of protected negatives: 200 `valid_words`, 120 `inflections`, 40 `names`, 40 `slang`, 40 `abbreviations`, 100 `oov`, 200 `distractor` (valid one-edit neighbors of higher-frequency public words) and 200 `injected` (synthetic one-edit tokens absent from the frequency list). Splits `dev`/`val`/`test` = 567/196/177. |
| `hard_negatives_en.tsv` | Same public AOSP-derived EN frequency wordlist | Apache-2.0 | 940 | Same categories/counts as RU; splits `dev`/`val`/`test` = 573/174/193. |

Added fixture and license bytes total 1,152,753 including `NOTICE.md` and
`manifest.json`-listed files; the manifest lists each file's bytes and SHA-256.
The tests verify manifest hashes/allowlist, parse skip counters, every Tatoeba
row belongs to the held-out hash split, and every expanded context/hard-negative
row matches its deterministic split metadata.

The command prints deterministic `ext_typo_eval` and `ext_nextword_eval`
`key=value` lines. No timing or raw input text is printed. Every aggregate
field has counts and rates plus `*_ci_low`/`*_ci_high` from 1,000 bootstrap
replicates with fixed seed `20270102`; resampling units are cases for typo
groups and sentences for next-word metrics. Typo groups are `all`,
`kind:spelling`, `kind:yo` and `domain:<name>`; next-word emits `mode=q6_corpus`
(top-1/top-3/top-5, coverage, MRR, in-vocab/OOV, perplexity) and
`mode=production_pipeline` (top-1/top-3, coverage, MRR, non-empty,
OOV-context, generic fallback, odd-low, source mix).

Kept typo rows also report counts-only attribution for groups `all`,
`kind:spelling` and `kind:yo`. Every typo row is first partitioned by whether
its expected target exists in the active production dictionary. The
target-present rows are the primary autocorrect algorithm-quality denominator;
target-absent rows cannot be corrected from the active dictionary and are
reported separately as dictionary/source coverage debt.
`ext_typo_partition_eval` lines emit `total_rows`/`total_corrected`/
`total_kept`/`total_wrong`, `present_rows` with `present_corrected`,
`present_kept`, `present_wrong`, `present_corrected_rate`, `present_kept_rate`,
`present_wrong_rate`, `present_folded_ok`, `present_folded_ok_rate`,
`present_accepted`, `present_accepted_rate` and `present_rejected`, then
`absent_rows` with `absent_corrected`/`absent_kept`/`absent_wrong`,
`absent_folded_ok`, `absent_accepted`, `absent_accepted_rate`, `absent_rejected`
and absent source counts `absent_lexicon_exact`, `absent_lexicon_folded`,
`absent_morph_rule`, `absent_q6_only`, `absent_q6_vocab`, `absent_any_public`
and `absent_none`. Disposition counts partition the same absent rows:
`absent_disposition_lexicon` (explicit or folded open lexicon entry),
`absent_disposition_morphology` (morphology rule/stem derived),
`absent_disposition_source_decision` (Q6 vocabulary only, needs a public-source
decision) and `absent_disposition_scope_or_new_source` (no public evidence).
Invariants: present and absent rows sum to `total_rows`; present and absent
corrected/kept/wrong each sum to the matching total; each side's
corrected/kept/wrong sums to its row count; absent source categories and
dispositions each sum to `absent_rows`. `ext_typo_pipeline_eval` lines report
counts-only `outcome` (`corrected`/`kept`/`wrong`), `target`
(`present`/`absent`), `pipeline` (`precheck`/`hard_guard`/`candidate_generation`/
`policy`/`ranking`/`commit`), `stage`, `gate`, `count` and `accepted`
(`true` when the actual output matches the expected target under e/ё folding)
for groups `all`, `kind:spelling` and `kind:yo`. Per the owner decision of
2027-01-02, Russian `е`/`ё` folded equivalence is accepted in scoring and
decision semantics. `target_has_yo`/`typed_has_yo`, exact `ё` correction and
`kind:yo` e/ё-only differences are informational, not failed correctable
targets and not candidate-acceptance, ranking, policy or rollout blockers;
`present_accepted` and `absent_accepted` are the e/ё-folded acceptance counts.
`ext_typo_gate_eval` lines carry the final
`gate` and `count` per kept row; `ext_typo_stage_eval` lines carry the
candidate search `stage` (`tier1`, `deep`, `split`, `neighbor`, `tier2`),
presence `state` (`present`/`absent`) and stage `gate` with a `count`.
`ext_typo_morph_guard_eval` lines break the kept hard-guard rows down by
`lang`, `group`, `gate`, `point` (`early`, `post_candidate`, `no_candidate`,
`known_candidate`), guard `reason`/`rule_class`/`rule_suffix`/`feature`,
`typed_len`, `stem_len`, code-point `edit`, `typed_in_dict`,
`target_in_dict`, candidate guard fields (`cand_protected`, `cand_reason`,
`cand_rule_class`, `cand_rule_suffix`, `stem_match`, `suffix_match`) and
`count`. The eval temporarily enables the bounded debug log to read these
stable gate fields and drains it per case; no word, candidate or sentence text
is emitted. Kept rows whose final `gate=no_candidate` also emit
`ext_typo_coverage_eval` counts per active language and group (`all`,
`kind:spelling`, `kind:yo`). The eval looks the expected target up in the
active production dictionary and records `target_present`/`target_absent`,
target `target_user`, `target_rare_only` and `target_zero_count` subsets,
edit-distance buckets `dist_0`/`dist_1`/`dist_2`/`dist_3plus` split by target
presence (`present_dist_*`/`absent_dist_*`), length relation (`same_len`,
`target_longer`, `target_shorter`), typed and target length windows (`<=4`,
`5-8`, `>=9`) and `neighbor_eligible` (a present usable target at distance 1
with same length and typed length >= 5, which the same-length neighbor
fallback can generate). Distance is the policy code-point
optimal-string-alignment count used by autocorrect; its saturated `9` value
falls in `3plus`. These are counts only: no typed, expected or candidate word
and no dictionary entry ID is emitted.
For kept `no_candidate` rows whose expected target is absent from the active
production dictionary, the eval also emits counts-only
`ext_typo_absent_source_eval` lines per active language and group (`all`,
`kind:spelling`, `kind:yo`). Each absent target is classified against other
allowed public-derived data already staged in the repo: exact membership in the
open morphology lexicon runtime filter/table (`lexicon_exact`), an e/ё-folded
lexicon match for a target containing `ё` (`lexicon_folded`), morphology guard
stem/rule protection when neither lexicon match applies (`morph_rule`), and
membership in the loaded Q6 context-model vocabulary (`q6_vocab`; `q6_only`
counts rows whose first matching category is Q6 vocabulary). Categories
`lexicon_exact`, `lexicon_folded`, `morph_rule`, `q6_only` and `none` partition
`absent_rows`; `any_public` is the union of the first four. `target_has_yo` and
`typed_has_yo` count absent rows containing `ё`, and `q6_model` reports
`present` or `absent` for the loaded model. Typed, expected and candidate text
and entry IDs are never emitted. The evaluation-only Tatoeba held-out fixture
is excluded because it is held out from Q6 training and using it to admit
dictionary words would leak evaluation data.
Kept `kind:spelling` rows whose expected target exists in the public dictionary
also get a counts-only `ext_typo_candidate_probe` line per
`gate`/`stage`/`probe`/`state`/`reason` combination. The probe replays
candidate generation around the target without changing defaults: production
tier-1 shallow (`scan_limit=3000`, candidate limit 12), deep
(`scan_limit=12000`), neighbor (limit 12), split (limit 8) and tier-2
(`scan_limit=4000`) membership, plus report-only extended tier-1/tier-2 scans
(`scan_limit=32000`, candidate limit 64) and neighbor limit 64. It also records
target length-bucket position (`lt3000`, `3000_5999`, `6000_11999`,
`12000_31999`, `ge32000`, `not_indexed`), plain edit and length-delta buckets,
runtime stage attempt state from the availability event, and the target's base
policy decision reason, cost, rank and log-frequency buckets. The extended cap
is bounded and covers the current public RU length buckets; values are only
counts and fixed enum tokens, never typed, expected or candidate text.

Owner decision 2027-01-02 on Russian `е`/`ё`: folded equality is accepted
success and exact `ё` restoration is informational. `ext_typo_eval` lines now
report `folded_equiv` (folded success beyond exact correction), `exact_yo`
(exact restorations whose expected target contains `ё`) and `exact_yo_informational=true`;
`folded_ok`/`folded_ok_rate` remain the primary success figure and `wrong`
keeps every real wrong substitution including the six `kind=yo` wrong rows.
`ext_typo_winner_trace` lines classify each kept `kind:spelling` row whose
expected target is in the dictionary by probe state (`accepted`/`blocked`/`not_generated`)
and exactly one bucket (`not_generated_production`, `filtered_guard`,
`filtered_policy`, `lost_to_winner`, `rival_margin`, `final_gate_other`), with
the production candidate `stage`, fixed `reason` token and final `gate`. The
trace is derived from bounded debug-only `ev=candidate_trace` lines emitted by
the production pick loop for the attempted candidate lists, plus the existing
availability/calibration/decision events; eval emits counts only and no typed,
expected, candidate or dictionary text. Tests assert additivity and text-free
output. The tier-2 zero-hit path now preserves the pre-tier-2 keep reason, word
and count instead of overwriting them with `no_candidate`, and the availability
event records `pre_tier2_gate`, `pre_tier2_reason`, `pre_tier2_word` and
`pre_tier2_count`; behavior is unchanged except corrected attribution labels.
`ext_typo_eval` groups now include deterministic `split:dev`, `split:val` and
`split:test` (plus `kind:<kind>:split:<split>`) computed by
`sentence_hash(domain<TAB>kind<TAB>typed<TAB>expected, "betterkb-eval-split-v1") % 100`
with `<60` dev, `<80` val, else test; the original 442 rows and manifest file
hash are unchanged, and the `test` split must never be used for tuning.

### Tap-aware external eval simulation

By default `eval external` sets the full editor buffer with `set_text`, which
clears `word_tap_x`/`word_tap_y`; tap-dependent gates therefore see empty taps
and bypass. The opt-in `--tap-sim PROFILE` flag switches evaluated target
tokens (typo rows, context and context-v2 targets, protected and hard negatives,
and existing negative cases) onto the production tap path:

| Profile | Behavior |
|---|---|
| `off` | Default when the flag is omitted. Plain `set_text` path, no tap coordinates, no tap diagnostics. An explicit `--tap-sim off` still emits only the `ext_tap_sim_config` line for the sweep matrix. |
| `center` | Each target token is typed through `tap_key_at` at exact key centers (`dx=0, dy=0`, radius `0`). |
| `noise:<radius>` | Rotating deterministic `noise_offset(radius, i)` offsets per character; `radius` is in [0, 2.0] key-spacing units. |
| `bias:<dx>:<dy>:<radius>` | Fixed normalized bias `(dx, dy)` plus rotating noise; bias is within [-2.0, 2.0]. |

Context rows keep the existing context prefix: the prefix (or prefix plus
space for context-v2) is set with `set_text` first, then only the target token
is tapped, so `word_tap_x`/`word_tap_y` length equals the typed token length
and the context before the target stays unchanged. Unsupported tokens
(punctuation, hyphen, apostrophe, uppercase, or a letter with no layout
geometry) are skipped with a counts-only `ext_tap_sim_skip reason=...` line
instead of silently falling back. Emitted diagnostics are counts-only:

- `ext_tap_sim_config profile= mode= radius= bias_x= bias_y= default_off=false`
  is emitted only when `--tap-sim` is explicit; `default_off=false` marks an
  explicit flag run rather than the implicit default path.
- `ext_tap_sim_taps lang= scope= split= rows= taps=`
- `ext_tap_sim_gate lang= scope= split= active= samples= allowed= blocked= bypass=`
  where `active` counts rows whose gate consumed real tap coordinates and
  `samples` is the number of taps supplied to the gate.
- `ext_tap_sim_state lang= scope= split= tap_bias_active= tap_bias_samples=
  tap_geometry_enabled= tap_geometry_active= tap_geometry_labels=
  tap_geometry_used_rows= noise_habits_enabled= noise_habits_active=
  noise_habits_samples= noise_habits_used_rows=`
- `ext_tap_sim_shape lang= scope= split= rows= integration=absent status_ok=
  status_empty= status_length_mismatch= status_too_long= status_no_geometry=
  matched_letters= skipped_letters= term_nonzero= term_zero=`
  The shape row reports the pure `shape_likelihood_eval` result over the
  supplied taps; on this branch the shape term is not wired into production
  scoring, so `integration=absent` is explicit.
- `ext_tap_sim_skip lang= scope= split= reason= count=` for `non_letter`,
  `uppercase`, `missing_letter`, `empty` and `tap_length_mismatch`.
- `ext_tap_sim_outcome lang= scope= split= rows= target_delivered=
  wrong_rewrite= kept= negative_preserved= false_correction= other=` with
  folded-ё equality counted as `target_delivered`.

External eval keyboards remain incognito and start with fresh tap state, so
tap bias, per-key geometry and noise habits stay inactive there (the existing
separate `tap_bias_eval`, `tap_geometry_eval` and `noise_habits_eval` sweeps
train and exercise them). The tap-sim tests verify the observation path
activates those states on a learning-enabled keyboard, while the external eval
lines report their live state honestly. No raw typed, expected or candidate
text appears in any `ext_tap_sim_*` line and no runtime logging is added.
`ext_context_typo_eval` and `ext_context_typo_family` lines report the
deterministic evaluation-only context fixture generated in Blood from the
pinned Tatoeba held-out sentences (`betterkb-context-typo-v1`, first 40
eligible sentences per language, four typo families `single_key`, `omission`,
`transposition`, `two_edit` plus four untouched token negatives per sentence),
by language and family with counts only, deterministic fixture `sha256` and
`untouched_changed`. It never enters production data, dictionaries, Q6
training or `data/public/`. `ext_context_v2_eval`, `ext_context_v2_family`,
`ext_context_v2_split` and `ext_context_v2_tuning` lines report the committed
expanded fixture
(`betterkb-context-typo-v2`, `context_typo_ru_v2.tsv` / `context_typo_en_v2.tsv`):
same four typo families plus `untouched`, `injected` and `distractor`
negatives, per-family and per-split counts only, deterministic fixture
`sha256`, and `negative_changed`. The tuning line sums typo and negative
counters for the `dev` and `val` splits only. Every row carries deterministic split
metadata `sentence_hash(lang<TAB>sent_id, "betterkb-eval-split-v1") % 100`
with `<60` dev, `<80` val, else test; all cases from one sentence share a split
and `test` must never be used for tuning. `dev` and `val` are the analysis
splits. Protected negatives in `protected_negatives_ru.tsv` and
`protected_negatives_en.tsv` (clean-room authored categories plus deterministic
samples of the public AOSP-derived frequency wordlists; 425 RU and 417 EN
fixture rows, combined with the existing local negatives) emit
`ext_negative_eval` per `group`/`split`/`category` with `rows`, `kept`,
`false_corrections`, Wilson `ci_low`/`ci_high` and `rule_of_three_upper`, plus
an `ext_negative_summary`. The expanded hard-negative fixtures
`hard_negatives_ru.tsv` and `hard_negatives_en.tsv` (940 rows each, eight
categories including `distractor` and `injected`, every row with deterministic
split metadata) emit `ext_hard_negative_eval` with the same fields and
`ext_hard_negative_summary`. They also emit counts-only
`ext_hard_negative_attr` and `ext_hard_negative_attr_summary` lines for dev and
val false corrections, bucketed by the debug decision, scoring, calibration,
context and tap-bias fields (`source`, `edits`, `typed_oov`, `class`,
`length`, `context`, `tap`, `prior`, `spatial`, `decision_margin`, `rival`)
with category scopes `all` and `injected`. No raw word or sentence text appears
in these lines, the test split is excluded from attribution output, and the
original protected-negative files and hashes are unchanged.

The suite is report-only: tests assert runner success, determinism, parser
counts and metric bounds, not a quality floor.

Rerun locally from the repository root after building the CLI:

```bash
./build/betterkb eval external --data-dir build/data
./build/betterkb eval external --help
```

### Unified autocorrect scoring (opt-in)

`pkg/kb/keyboard/autocorrect_scoring.blood` adds an opt-in unified scoring
path selected by `Keyboard.autocorrect_scoring` (`legacy|unified`). The default
stays `legacy`; existing golden fixtures, scorecards and the smoke contract are
unchanged. Unified selection scores every candidate with Q6 context evidence
(active only when a Q6 model is loaded, the `context_model` flag is on and
`context_before` is non-empty), spatial edit cost, dictionary word prior, a
length/class-scaled correction prior and bounded user, learned, n-gram and
learned-pair evidence. The typed word is scored as an explicit no-error
candidate; acceptance requires the candidate-vs-no-error delta above a
length/known-scaled threshold and the rival margin. Legacy rank/frequency and
calibration floors are replaced by score and margin, while hard safety guards
(shape/case, URL/path, blocked/user-fixed, incognito/field policy, morphology,
proper-like OOV, short-length-edit, prefix/phrase/split/known-word guards)
still run first.

Context evidence has two parameterized modes. `RawLogProb` is the first
unified implementation: the floor-clamped Q6 log probability times
`ctx_weight`. `Lift` compares each word or OOV class against its unigram
distribution, so common-word frequency enters once through the unigram base
instead of through both the Q6 probability and the dictionary prior.
`Keyboard.autocorrect_scoring_variant` selects report-only variants:
`base` (raw log probability, normalized spatial cost, margins `0.10`/`0.18`),
`default` (lift, weight `0.55`, normalized spatial weight `0.20`, margins
`0.05`/`0.08`), `lift_lo` (`0.30`), `lift_hi` (`0.90`), `lift_margin`
(same as `default`), `lift_spatial` (flat spatial weight `1.0`),
`lift_thresh` (flat spatial plus thresholds `0.24`/`0.40`) and `old_fix` (raw
log probability plus flat spatial and lower margins). Iteration 3 adds
report-only calibration variants: `raw_s035`, `raw_s050`, `raw_s070` and
`raw_s085` (raw log probability with middle normalized spatial weights `0.35`,
`0.50`, `0.70` and `0.85` between the normalized `0.20` base and flat `1.0`
endpoint, with margins `0.05`/`0.08`), `raw_c035_s050` (raw context weight
`0.35` at normalized spatial weight `0.50`) and `lift_s050` (lift weight `0.55`
at normalized spatial weight `0.50`). Iteration 4 adds report-only context
contribution gating variants on the `default` lift parameters:
`ctxclip_mild_s040` and `ctxclip_strong_s020`/`ctxclip_strong_s040` clamp the
candidate-side negative context term at `-0.90` or `-0.50` score units and set
normalized spatial weight to `0.40` where the suffix says so; `ctxaux_s020`
neutralizes the context term of auxiliary search channels (`deep`, `split`,
`neighbor`, `tier2`) to the typed no-error context term so context lift or
penalty neither boosts nor rejects those channels; `ctxcombo_s020` and
`ctxcombo_s040` combine the `-0.50` negative clamp for primary channels with
auxiliary-channel neutralization, at spatial weight `0.20` and `0.40`.
Clipping does not change positive context terms, typed no-error baseline or
the `default` parameters; neutralization leaves primary `tier1` and merged
`pool` candidates unchanged. Iteration 5 adds report-only candidate evidence
guards on the `default` parameters: `evshort2`/`evshort3` keep short OOV plain
candidates of length `<= 2`/`<= 3` when the candidate has no positive context
support; `evshort3_far10l7` and `evshort3_far8l5` combine the short keep with
a no-context raw touch-cost floor (`>= 10` up to length `7`, or `>= 8` up to
length `5`); `evfar10l7` and `evfar8l5` apply only the no-context distant-plain
floor. Known typed words, user/neighbor/split/elongation candidates and
candidates with positive context support (`context_terms` active and context
delta `> 0`) bypass the guard. Rejections keep the typed word with
`gate="short_oov_kept"` or `gate="distant_plain_kept"` and are terminal.
Iteration 6 adds seven report-only promotion combos on `raw_s035`
(raw log probability, `ctx_weight=0.22`, normalized spatial weight `0.35`,
margins `0.05`/`0.08`) with the recall-neutral `evshort2` short-OOV guard:
`combo_raw035_ev2` adds only the guard;
`combo_raw040_ctxrel15_mrel04_ev2`, `combo_raw045_ctxrel15_mrel04_ev2` and
`combo_raw045_ctxrel20_mrel06_ev2` raise normalized spatial weight to
`0.40`/`0.45`/`0.45` and add acceptance-threshold relief
(`0.15`/`0.15`/`0.20`) and rival-margin relief (`0.04`/`0.04`/`0.06`) applied
only when context terms are active (`context_terms=true`). The three
`..._sup_ev2` variants use the same spatial weight and relief pairs but apply
relief only when the candidate context delta is non-negative
(`ctx_active_min_delta=0.0`). The threshold floors at `0.05` and the rival
margin at `0.01`; neither relief applies to no-context isolated typo scoring.
Relief requires context terms active and context delta at or above
`ctx_active_min_delta` (default `-1000.0`, any active context). All combo
values remain report-only; defaults stay at thresholds `0.28`/`0.50` and
dictionary prior weights `1.15`/`0.85`. No variant changes the production
`Legacy` default.

Iteration 6 also adds report-only shape likelihood variants: `shape_default` adds the
shape/tap likelihood term (weight `0.25` of bounded per-tap log likelihood) to
the `default` lift parameters, while `shape_rank` and `shape_rank_evshort2` add
the same term to the `raw_s035` parameters, the latter also enabling the
`evshort2` short-OOV evidence guard. The term reads recorded word taps through
`shape_likelihood_eval` and stays zero with `shape_status="disabled"` when the
variant weight is zero, or when taps are absent or do not match the candidate
length/geometry. Text-synced evaluation paths therefore keep baseline counts
for these variants; tap-typed paths exercise the term. Unchanged defaults keep
thresholds `0.28`/`0.50` and dictionary prior weights `1.15`/`0.85`. No variant
changes the production `Legacy` default.

Paired report-only commands:

```bash
./build/betterkb eval external --data-dir build/data --autocorrect-scoring legacy | grep -E '^ext_(autocorrect_scoring_eval|typo_eval|context_typo_eval|context_typo_family|negative_eval|negative_summary)'
./build/betterkb eval external --data-dir build/data --autocorrect-scoring unified --autocorrect-scoring-variant default | grep -E '^ext_(autocorrect_scoring_eval|typo_eval|context_typo_eval|context_typo_family|negative_eval|negative_summary)'
```

`eval external` keeps its stable `ext_typo_eval` and related lines unchanged;
the explicit scoring flag sets `Keyboard.autocorrect_scoring` for the typo,
context-typo, next-word pipeline and protected-negative evaluations and appends
one compact `ext_autocorrect_scoring_eval` line for the isolated word-pair
partition plus `ext_autocorrect_scoring_split_eval` lines for the `dev` and
`val` splits. `--autocorrect-scoring-variant NAME` selects a unified parameter
variant and records it on the `autocorrect_scoring_config` line; unified runs
also print `autocorrect_scoring_variant_params` with the resolved context mode,
context weight, floor, negative clamp `ctx_neg_floor`, auxiliary neutralization
`ctx_aux_neutral`, context-active threshold relief
`ctx_active_threshold_relief`, context-active rival-margin relief
`ctx_active_margin_relief`, context-active minimum context delta
`ctx_active_min_delta`, evidence-guard limits `short_oov_keep_len`,
`noctx_cost_min`, `noctx_len_max`, shape weight `shape_weight`, spatial mode,
spatial weight, margins and thresholds.
The context-bearing `ext_context_typo_eval` and `ext_context_typo_family` lines
evaluate the trailing target token with non-empty `context_before` from the
pinned Tatoeba held-out sentences, and `ext_negative_eval`/`ext_negative_summary`
evaluate the protected negatives. `ext_context_v2_tuning` aggregates the
expanded context v2 typo families and negatives for the `dev` and `val` splits
only. The `ext_scoring_diag` lines include `ctx_active_relief` counts, and
`ext_candidate_score_audit` adds `ctx_relief` and `evidence_guard` dimensions
for per-outcome activation checks. Unified passes also emit bounded,
counts-only `ext_scoring_diag` lines
grouped by language, family, deterministic split and outcome with gate counts,
floor/OOV counts, margin/rival pass counts, means and histograms; no word text
is included. The manual `evals.yml` workflow (suite `scoring`) runs legacy and
the unified variant matrix on the same external evaluation, extracts only the
`dev` and `val` tuning lines plus isolated and protected-negative summaries,
appends them and timing lines to `autocorrect-scoring-eval.log`, uploads the
full diagnostics as the `betterkb-autocorrect-scoring-diag` artifact and prints
bounded context diag rows (dev/val typo families) into the job log. Tuning uses
only the `dev` and `val` splits; the `test` split is excluded from the tuning
summary and stays a final check.

### Hard-negative attribution and opt-in safety guard experiment

`pkg/kb/keyboard/autocorrect_safety_guard.blood` adds an opt-in, default-off
guard applied after the existing legacy or unified acceptance decision for OOV
typed tokens. `Keyboard.autocorrect_guard` defaults to `off`;
`eval external --autocorrect-guard NAME` accepts `off`, `oov_ratio_1_25`,
`oov_ratio_1_5`, `oov_rival_2` and `oov_rival_4`. The ratio presets require
the accepted decision margin to reach `1.25` or `1.5` times the applicable
confidence/threshold floor. The rival presets require the accepted top-vs-runner
gap to reach `2` or `4` times the applicable rival floor when a runner exists.
Known typed words, missing runners and non-positive floors skip the guard.
A rejection keeps the typed word with `gate="safety_guard"` and stops fallback
candidate stages so the kept decision is terminal. The guard does not change
scoring weights and is not enabled by production defaults. `eval external`
records an explicit selection on `autocorrect_guard_config`.

`eval external` captures bounded debug decision lines while replaying hard
negatives and emits only counts-only `ext_hard_negative_attr` rows plus
`ext_hard_negative_attr_summary` (split `dev`, `val`, and aggregate `devval`)
for false corrections. `pkg/kb/eval/hard_negative_attr.blood` parses legacy
calibration and unified scoring decisions into fixed feature buckets and
never prints typed or candidate text. Only `dev` and `val` rows leave the
evaluator; `test` rows are rejected there. The manual `evals.yml` workflow
(suite `guard`) runs the report-only `Autocorrect safety guard experiment` step,
which evaluates each preset in both scoring modes and writes compact dev/val
negative, context-v2 and isolated-typo comparisons to
`autocorrect-guard-eval.log`; `Hard-negative attribution baseline` writes the
baseline counts to `hard-negative-attr-eval.log`. Both files are uploaded as
`betterkb-autocorrect-guard-diag`. The guard is kept only if the dev/val hard
negatives improve without losing isolated-typo or context-v2 recall; otherwise
the attribution stays report-only and the guard experiment is removed.

### Candidate-generator recall audit and bounded candidate pool (opt-in)

`pkg/kb/keyboard/autocorrect_pool.blood` adds two report-only/diagnostic
surfaces that do not change the default legacy path:

- `autocorrect_generator_audit` replays the bounded production stage scopes
  (elongation, tier-1 shallow cap 3000 limit 12, deep cap 12000 limit 12,
  neighbor cap 12, split cap 8 common-only, tier-2 cap 4000 limit 12 and a
  residual extended cap 32000 limit 64 probe) around each target-present
  fixture row and records bucket position, target cost, pool rank, per-stage
  presence and finite miss reasons (`scan_limit_rank`, `candidate_cap`,
  `max_dist`, `length_gate`, `rare_only`, `zero_count`, `not_indexed`,
  `single_token_only`, `no_common_halves`, `below_min_len`, `search_unreachable`
  and `target_filtered`). It reports generation separately from downstream
  policy acceptance. `eval external` emits counts-only
  `ext_candidate_audit lang=ru scope=typo|context outcome=corrected|kept|wrong stage=... probe=... state=... reason=... count=N`
  lines and a bounded timing/recall summary
  `ext_candidate_pool_eval lang=... scope=... target_present=... generated_production=... generated_pool=... generated_extended=... pool_cases=... pool_elapsed_us_total=... pool_elapsed_us_max=...`.
  No typed, expected or candidate text is emitted.
- `autocorrect_candidate_pool` runs the same bounded stages under an explicit
  `AutocorrectPoolBudget` (per-stage scan limits and candidate limits, final
  pool limit 16, optional emergency elapsed cap 25 ms), deduplicates by
  lowercase word, keeps the lower-cost candidate and prefers stronger
  dictionary evidence on equal cost, sorts deterministically by cost then
  evidence then word, and returns bounded stage hit, dedup, cap, elapsed and
  selected-size fields. `Keyboard.autocorrect_pool` is `false` by default;
  `eval external --autocorrect-pool legacy|pool` (also accepts `off|on`)
  selects the opt-in pool path together with either scoring mode. The manual
  `evals.yml` workflow (suite `pool`) runs `Autocorrect candidate pool eval
  legacy vs opt-in`, pairing `legacy|pool` across `legacy|unified` scoring and
  appending timing, `ext_candidate_pool_eval`, partition, context and
  protected-negative lines to `autocorrect-pool-eval.log`; the default remains
  legacy unless paired CI shows a recall gain without wrong-exposure or latency
  regression.

### Deferred decision orchestration (opt-in)

`Keyboard.autocorrect_deferred_decision` (default `false`) selects an
alternative orchestration for unknown words when the candidate pool is off.
The staged path accepts the first stage that produces an accepted candidate,
so later stages never run. The deferred path gathers the bounded tier-1, deep
(when the shallow minimum edit count is at least two and `deep_scan` is on),
split, neighbor and tier-2 candidate lists regardless of early acceptance,
deduplicates by lowercase word keeping the lower-cost candidate, and runs one
`pick_correction` decision over the merged list with the configured scoring
mode (`legacy` or `unified`). Hard guards, morphology post-candidate guard,
phrase/split guards and the final threshold/rival-margin policy still apply
once to the merged decision. The default staged path, defaults, thresholds and
candidate generation limits are unchanged. `Keyboard.autocorrect_pool` keeps
its existing merged-pool behavior; the deferred flag applies to the staged
generator path.

Paired report-only commands:

```bash
./build/betterkb eval external --data-dir build/data --autocorrect-scoring legacy --autocorrect-decision staged
./build/betterkb eval external --data-dir build/data --autocorrect-scoring legacy --autocorrect-decision deferred
./build/betterkb eval external --data-dir build/data --autocorrect-scoring unified --autocorrect-decision staged
./build/betterkb eval external --data-dir build/data --autocorrect-scoring unified --autocorrect-decision deferred
```

The manual `evals.yml` workflow (suite `deferred`) runs all four combinations
in the report-only `Autocorrect deferred decision eval` step and appends
timing, typo partition/pipeline, context and protected-negative lines to
`autocorrect-deferred-eval.log`. The default stays staged.

Measured paired result after rebasing onto `dev` `835608c` (CI run
53303932252, head `d11ec05`, `build/data`):

| Scoring / decision | Typo corrected | Typo wrong (present / absent) | Typo kept | Context RU untouched changed | Negatives RU / EN false | eval_external ms |
|---|---:|---|---:|---:|---|---:|
| legacy / staged | 137 | 36 (25 / 11) | 269 | 1 | 28 / 26 | 12927 |
| legacy / deferred | 134 | 46 (28 / 18) | 262 | 1 | 29 / 26 | 14525 |
| unified / staged | 142 | 42 (29 / 13) | 258 | 0 | 29 / 17 | 12903 |
| unified / deferred | 148 | 49 (31 / 18) | 245 | 0 | 30 / 17 | 14125 |

Deferred legacy loses 3 corrected rows, adds 10 wrong rows and 1 RU negative
false correction at +12.4% eval time. Deferred unified adds 6 corrected rows
and 6 folded-accepted rows, adds 7 wrong rows (2 target-present, 5
target-absent) and 1 RU negative false correction at +9.5% eval time;
protected EN negatives and context untouched-change counts stay unchanged.
Accepted deferred rows log `pipeline="deferred_decision"`,
`stage="deferred"`, `gate="deferred"`, and the debug event records the winning
source stage. The measured wrong-exposure, negative and latency regressions
keep the default staged and deferred off.

### Correction feedback replay (opt-in, report-only)

`pkg/kb/keyboard/autocorrect_feedback.blood` stores bounded session-only
evidence for exact lowercase `(lang, typed, candidate)` pairs behind a
default-off gate (`set_correction_feedback_enabled`). Positive evidence is
staged after a committed autocorrection and confirmed by the next
non-reverting action; revert, backspace, undo and user edits cancel it and
record a negative count that suppresses the exact pair (`gate="feedback_suppressed"`).
Counts decay every `FEEDBACK_DECAY_TICKS`, saturate at `FEEDBACK_MAX_COUNT`,
and the table is LRU-capped at `FEEDBACK_MAX_ENTRIES`. The additive legacy and
unified scoring term is bounded by `FEEDBACK_MAX_BOOST` and
`FEEDBACK_MAX_PENALTY`; an empty table leaves both scoring paths unchanged.
Incognito, `allows_learning=false`, blocked words, user-fixed spellings,
language switches, `trim_memory`, state load and learned-word clearing drop
the session table.

`pkg/kb/eval/autocorrect_feedback_eval.blood` replays the checked-in
`feedback_replay.tsv` manifest through the real keyboard APIs for both
`legacy` and `unified` scoring. The scenarios cover revert suppression,
accepted boost (including the unified `feedback_term`), incognito and
no-learning write isolation, count/decay/LRU bounds, and empty-feedback
parity. The command prints one stable line per mode:

```bash
./build/betterkb eval feedback --data-dir fixtures/mini
./build/betterkb eval feedback --data-dir fixtures/mini --autocorrect-scoring unified
```

The line format is
`autocorrect_feedback_eval mode=<legacy|unified> cases=N passed=N revert=p/t accept=p/t privacy=p/t bounds=p/t empty=p/t`.
The manual `evals.yml` workflow (suite `replays`) runs both modes in the
report-only `Autocorrect feedback replay` step and writes the summary to
`autocorrect-feedback-replay.log`. The replay is
report-only for quality baselines, while `pkg/kb/keyboard/tests/autocorrect_feedback_tests.blood`
and `pkg/kb/eval/autocorrect_feedback_eval_tests.blood` assert all deterministic
scenarios pass.

### Noise habits replay (opt-in, report-only)

`pkg/kb/keyboard/noise_habits.blood` keeps bounded session-only aggregate
per-axis tap noise statistics and decaying accepted/reverted correction habit
counters behind the default-off `Settings.noise_habits` setting. It observes
the same committed-word tap offsets as tap bias/geometry and receives only
aggregate lifecycle signals from the correction feedback hooks; it does not
store a second correction-pair table. Learned per-axis scales and revert
pressure only raise the spatial distance (`max(legacy or geometry, ax *
scale_x + ay * scale_y)`), bounded by `NOISE_HABITS_MAX_SCALE`, so cold state
and ordinary low-noise input keep the legacy gate result. Incognito,
non-learning fields, language/layout/mode/trim/state-load changes, learned-word
clearing and disabling the setting drop the evidence; history commit receipts
restore the pre-commit snapshot on undo and the post-commit snapshot on redo.

`pkg/kb/eval/noise_habits_eval.blood` runs synthetic training at 0.55 key
spacing and low-noise parity at 0.13 through the real keyboard APIs and prints
one stable line per mode:

```bash
./build/betterkb eval noise-habits --data-dir fixtures/mini
./build/betterkb eval noise-habits --data-dir fixtures/mini --autocorrect-scoring unified
```

The line format is
`noise_habits_eval mode=<legacy|unified> cases=N passed=N effect=p/t safety=p/t privacy=p/t bounds=p/t rollback=p/t silent=p/t`.
The scenarios cover high-noise gate tightening and habit counter pressure,
monotonic safety (no new allows) and protected known words, privacy and reset
clearing, window/counter bounds and decay, history rollback, and silence when
debug logging is off or only info is enabled. The manual `evals.yml` workflow
(suite `replays`) runs both modes in the report-only `Autocorrect noise habits
replay` step and writes the summary to `noise-habits-eval.log`. Tests in
`pkg/kb/keyboard/tests/noise_habits_tests.blood` and
`pkg/kb/eval/noise_habits_eval_tests.blood` assert the same deterministic
behavior and debug log fields.

### Report-only row-disposition funnel cross-audit

`external_eval.blood` reconciles the overlapping generation, recall, winner
trace, paired scoring/pool and negative-safety classifications into one
deterministic per-row funnel taxonomy. `ext_row_funnel_classify` is a pure
classifier over counts-only signals; every row maps to exactly one disposition
and the per-scope rows sum to the evaluated row count. No typed, expected or
candidate text enters the classifier, logs or output.

| Stage | Dispositions |
|---|---|
| `accepted` | `accepted_exact`, `accepted_folded`, `accepted_folded_kept`, `accepted_wrong` |
| `lexicon` | `unreachable_lexicon` (target absent from the active dictionary) |
| `generation` | `unreachable_generation` (present target unreachable by production, bounded pool and extended scan; reason is the finite miss code) |
| `extended` | `starved_extended_only` (reachable only in the extended probe; production/pool scan or cap starvation) |
| `pool` | `starved_pool_only` (in the bounded pool but not the production union; staged early accept/scope starvation) |
| `production` | `rejected_guard`, `rejected_morphology`, `rejected_policy`, `rejected_threshold`, `rejected_rival_margin`, `rejected_rival`, `rejected_final_gate` (target generated in production but not selected; reason is the finite gate/decision code) |
| `negative` | `negative_safe`, `negative_false_correction` |

`eval external` emits counts-only lines for every evaluation scope
(`typo`, `context`, `negative`, `negative_existing`) with the cross-tab
dimensions `lang`, fixture `split` (`dev`/`val`/`test`), error `family`,
`scoring` (`legacy`/`unified`), `pool` (`legacy`/`pool`), `disposition`,
`stage`, `reason` and `count`:

```
ext_row_funnel lang=ru scope=typo split=dev family=spelling scoring=legacy pool=legacy disposition=... stage=... reason=... count=N
ext_row_funnel_summary lang=ru scope=typo scoring=legacy pool=legacy disposition=... count=N
ext_row_funnel_total lang=ru scope=typo scoring=legacy pool=legacy rows=N
```

Typo families are `spelling` and `yo`; context families are `single_key`,
`omission`, `transposition`, `two_edit` and `untouched`; negative families are
the fixture category. Context splits use `ext_context_split` over
`lang`/`sent_id`/`family`/`typed_token` with the same `betterkb-eval-split-v1`
salt and dev/val/test thresholds; negative splits reuse `ext_word_split`.
`ext_row_funnel_summary` aggregates across split/family/reason and
`ext_row_funnel_total` reports the scope row total for partition checks. The
manual `evals.yml` workflow (suite `replays`) runs the `Autocorrect row
disposition funnel (report-only)` step, which writes these lines for all four
`legacy|unified` scoring x `legacy|pool` runs to
`autocorrect-row-funnel-eval.log` and appends the totals and summaries to the
job summary. Blood tests in `external_eval_tests.blood` assert deterministic
classification, coverage of every disposition, additive summary/total
invariants and absence of raw text.

Prior CI observations reconciled by the funnel (report-only, not a quality
floor):

- Winner trace from PR #171, 104 kept target-present spelling rows:
  `not_generated_production` 52, `filtered_policy` 27, `final_gate_other` 20,
  `rival_margin` 3, `lost_to_winner` 1, `filtered_guard` 1. In funnel terms
  `rival_margin` 3 maps to `rejected_rival_margin`, `lost_to_winner` 1 to
  `rejected_rival`, `filtered_guard` 1 to `rejected_guard`, while
  `filtered_policy` 27 and `final_gate_other` 20 split by finite reason into
  `rejected_policy`, `rejected_morphology`, `rejected_threshold`,
  `rejected_guard` and `rejected_final_gate`. The 52
  `not_generated_production` rows resolve into generation starvation versus
  unreachable generation.
- Candidate generator recall audit from PR #173, target-present typo rows:
  358 total, production union 343, bounded pool 344, extended probe 353;
  context RU production/pool 143 of 156 and extended 149; context EN 132 of
  154 and extended 133. Funnel stage counts preserve this reconciliation:
  generation-reachable but non-production rows are `starved_pool_only` or
  `starved_extended_only`, while rows missing from all three probes are
  `unreachable_generation`.
- Paired eval from PR #173 CI run
  [`53293093375`](https://github.com/gigvwvtt/betterkb/actions/runs/53293093375)
  across legacy/unified scoring and legacy/pool:

| Scoring / pool | Typo corrected / wrong / absent wrong | Context RU folded / wrong | Context EN folded / wrong | Negatives RU / EN |
|---|---|---|---|---|
| `legacy` / `legacy` | 137 / 36 / 11 | 94 / 12 | 102 / 28 | 28 / 26 |
| `legacy` / `pool` | 135 / 49 / 19 | 97 family folded / 11 | 29 wrong | 29 / 26 |
| `unified` / `legacy` | 141 / 36 / 12 | 93 / 17 | 97 / 14 | 25 / 13 |
| `unified` / `pool` | 151 / 42 / 16 | 96 / 12 | 96 / 12 | 25 / 13 |

  Funnel `scoring` and `pool` dimensions label each row set from its own run,
  so the same disposition cross-tab can be compared directly across the four
  modes without mixing overlapping legacy classifications. In particular
  `accepted_wrong` tracks wrong corrections per mode and `negative_safe` /
  `negative_false_correction` track protected-negative safety per mode.

### Report-only CI baseline

The current baseline comes from CI run
[`53264822375`](https://github.com/gigvwvtt/betterkb/actions/runs/53264822375)
on `2027-01-02`, commit `2b5a160` (check job `164951910046`), using staged
public CLI data (`build/data`). Brackets are 95% bootstrap confidence
intervals. These values are a report-only snapshot, not a quality floor. The
next-word rows match the earlier `202f7e5` snapshot; the typo rows reflect
current `dev` autocorrect behavior.

Typo metrics over `ru_spelling.tsv` (442 cases; 320 spelling and 122 `ё`):

| Group | Rows | Corrected rate [CI] | Folded-`ё` ok rate [CI] | Kept | Wrong |
|---|---:|---|---|---:|---:|
| `all` | 442 | 0.3100 [0.2670, 0.3552] | 0.5724 [0.5271, 0.6176] | 269 | 36 |
| `kind:spelling` | 320 | 0.4281 [0.3781, 0.4750] | 0.4281 [0.3781, 0.4750] | 153 | 30 |
| `kind:yo` | 122 | 0.0000 [0.0000, 0.0000] | 0.9508 [0.9098, 0.9836] | 116 | 6 |
| `domain:aranea` | 222 | 0.4324 [0.3694, 0.5000] | 0.5270 [0.4640, 0.5901] | 107 | 19 |
| `domain:literature` | 63 | 0.1746 [0.0794, 0.2698] | 0.5714 [0.4444, 0.6984] | 44 | 8 |
| `domain:news` | 58 | 0.0172 [0.0000, 0.0517] | 0.7931 [0.6897, 0.8966] | 56 | 1 |
| `domain:social_media` | 54 | 0.2593 [0.1481, 0.3889] | 0.3704 [0.2593, 0.5000] | 33 | 7 |
| `domain:strategic_documents` | 45 | 0.3333 [0.2000, 0.4667] | 0.7556 [0.6222, 0.8667] | 29 | 1 |

Next-word metrics over the 500-sentence held-out samples per language
(`limit=10`; production pipeline capped at 3 targets per sentence):

| Lang / mode | Tokens or probes | Top-1 [CI] | Top-3 [CI] | Top-5 [CI] | Coverage [CI] | MRR [CI] | OOV or ctx-unknown [CI] | PPL [CI] |
|---|---:|---|---|---|---|---|---|---|
| RU `q6_corpus` | 3,155 tokens | 0.1762 [0.1629, 0.1901] | 0.2777 [0.2616, 0.2947] | 0.3306 [0.3127, 0.3489] | 0.4114 [0.3928, 0.4306] | 0.2420 [0.2285, 0.2561] | 0.0384 [0.0304, 0.0466] | 730.6067 [620.5915, 856.3723] |
| RU `production_pipeline` | 1,498 probes | 0.1829 [0.1637, 0.2023] | 0.2897 [0.2657, 0.3138] | n/a | 0.4146 [0.3905, 0.4403] | 0.2518 [0.2333, 0.2714] | 0.0534 [0.0400, 0.0700] | n/a |
| EN `q6_corpus` | 3,762 tokens | 0.2068 [0.1942, 0.2189] | 0.3442 [0.3297, 0.3597] | 0.4160 [0.3998, 0.4323] | 0.5013 [0.4863, 0.5184] | 0.2927 [0.2806, 0.3049] | 0.0024 [0.0008, 0.0042] | 435.3479 [376.2962, 502.6866] |
| EN `production_pipeline` | 1,500 probes | 0.2100 [0.1920, 0.2293] | 0.3600 [0.3380, 0.3827] | n/a | 0.5020 [0.4800, 0.5253] | 0.3028 [0.2861, 0.3206] | 0.0027 [0.0000, 0.0067] | n/a |

Production pipeline `non_empty_rate` was `1.0000` for both languages. Generic
fallback rates were RU `0.0327 [0.0240, 0.0427]` and EN
`0.0400 [0.0307, 0.0493]`; odd-low-frequency top-1 rates were RU
`0.0120 [0.0067, 0.0174]` and EN `0.0173 [0.0113, 0.0247]`. The source mix was
RU trigram 3,222 / bigram 1,093 / unigram 179, and EN trigram 3,709 / bigram
690 / unigram 91 / legacy 10; `display_candidates` were 4,494 and 4,500.
The run used the staged public profile with `data/open_morphology/`; the
`kind:yo` group shows folded-`ё` preservation is higher than exact `ё`
correction, and none of the 122 `yo` pairs were changed to the exact `ё`
spelling in this baseline. Exact `ё` is informational under the owner decision
of 2027-01-02: e/ё-folded equivalence is accepted in scoring and decision
semantics and must not block candidate acceptance, ranking, policy or rollout.
No metric gates CI.

### Report-only gate attribution baseline

The kept-row gate attribution snapshot comes from CI run
[`53271139864`](https://github.com/gigvwvtt/betterkb/actions/runs/53271139864)
on `2027-01-02`, commit `c976aa0` (check job `164971810631`). It uses the same
staged public CLI data and produces the same typo totals as the baseline above.

| Kept gate | `all` (269) | `kind:spelling` (153) | `kind:yo` (116) |
|---|---:|---:|---:|
| `cost_limit` | 21 | 18 | 3 |
| `distant_edits` | 14 | 12 | 2 |
| `known_common` | 82 | 7 | 75 |
| `known_weak_kept` | 1 | 0 | 1 |
| `length_diff` | 20 | 19 | 1 |
| `morph_known_keep` | 3 | 1 | 2 |
| `morphology_guard` | 45 | 41 | 4 |
| `multiword_guard` | 1 | 1 | 0 |
| `no_candidate` | 57 | 32 | 25 |
| `phrase_guard` | 2 | 1 | 1 |
| `proper_like_oov` | 1 | 1 | 0 |
| `rank_gate` | 14 | 13 | 1 |
| `rival_margin` | 6 | 6 | 0 |
| `short_length_edit` | 2 | 1 | 1 |

The `kind:spelling` kept stage rows sum to 134 of 153 because 19 rows stop at
the early known-common or morphology guard before candidate search:

| Stage | `absent` | `present` (top stage gates) |
|---|---:|---|
| `tier1` | 74 | 60 (`distant_edits` 40, `rank_gate` 8, `rival_margin` 6, `length_diff` 2, one each for `multiword_guard`, `prefix_guard`, `proper_like_oov`, `short_length_edit`) |
| `deep` | 0 | 2 (`distant_edits` 1, `rank_gate` 1) |
| `split` | 91 | 11 (`phrase_guard` 10, `rank_gate` 1) |
| `neighbor` | 83 | 21 (`rank_gate` 18, `no_candidate` 1, `proper_like_oov` 1, `rival_margin` 1) |
| `tier2` | 23 | 53 (`length_diff` 22, `cost_limit` 19, `rank_gate` 7, `distant_edits` 3, `multiword_guard` 1, `rival_margin` 1) |

Of the 153 kept spelling rows, 46 stop on morphology, known-morphology,
proper-like, short-length, phrase or multiword guards, 62 on the pre-calibration
length, cost, rank or distant-edit filters, 7 on `known_common`, 32 on
`no_candidate`, and 6 on `rival_margin`. These are report-only counts, not a
quality floor, and no production default changes with this measurement.

### Report-only candidate probe baseline

The candidate-generation probe snapshot comes from CI run
[`53274532004`](https://github.com/gigvwvtt/betterkb/actions/runs/53274532004)
on `2027-01-02`, commit `f93f9f0` (check job `164982755041`), using the same
staged public CLI data. Of the 153 kept `kind:spelling` rows, 104 have an
expected target present in the public dictionary (`common`, indexed, nonzero
count, none rare). Typed words were unknown on 95 rows and known on 9; plain
edit distance was 1 on 86 rows, 2 on 16 and 3 on 2. Length delta was same on
40, target longer by one on 40, typed longer by one on 18, and 2+ longer on 6.

Target bucket positions: `lt3000` 54, `3000_5999` 13, `6000_11999` 20,
`12000_31999` 17, `ge32000` 0, `not_indexed` 0.

| Probe (production unless marked extended) | Present | Absent |
|---|---:|---:|
| `tier1` shallow `cap_3000_limit12` | 52 | 52 |
| `deep` `cap_12000_limit12` | 85 | 19 |
| `tier1` extended `cap_32000_limit64` | 102 | 2 |
| `neighbor` `cap_12` / extended `cap_64` | 29 | 75 |
| `split` `cap_8` | 0 | 104 |
| `tier2` `cap_4000_limit12` | 25 | 79 |
| `tier2` extended `cap_32000_limit64` | 57 | 47 |

Runtime stage attempts over the 104 rows: `tier1` attempted 85, not reached 19;
`deep` attempted 1, not attempted 84, not reached 19; `split` attempted 54,
not attempted 31, not reached 19; `neighbor` attempted 56, not attempted 29,
not reached 19; `tier2` attempted 38, not attempted 47, not reached 19.

The target candidate was generated by the extended scan in 102 rows (2 not
generated) and its base policy decision was accepted in 43, blocked in 59 and
unavailable in 2. Blocking reasons across the 104 rows were `accepted` 43,
`rank_gate` 37, `distant_edits` 9, `known_valid` 7, `length_diff` 4,
`not_generated` 2, `cost_limit` 1 and `known_weak_kept` 1. Candidate cost
buckets were `le6` 3, `le10` 84, `le20` 15, `unavailable` 2; rank buckets
`lt058` 26, `058_075` 13, `ge075` 65; log-frequency buckets `lt025` 26,
`025_030` 3, `030_042` 10, `ge042` 65.

The single bounded search-scope signal is that 10 of the 43 policy-accepted
targets are absent from the production shallow scan (`scan_limit=3000`) and
all 10 are present at `scan_limit=12000` and at the extended cap. Their bucket
positions are `3000_5999` 8 and `6000_11999` 2; no policy-accepted target needs
a cap above 12000. By final kept gate those 10 rows are `distant_edits` 4,
`length_diff` 2, `morphology_guard` 2, `cost_limit` 1 and `no_candidate` 1,
and the runtime `deep` retry was attempted on none of them. A separate
production experiment could therefore test extending the deep-scan trigger
(no shallow accepted candidate) or raising the commit-time tier-1 shallow cap
up to at most 12000, with an upper bound of 10 kept rows (8 excluding
`morphology_guard` rows). That experiment must measure runtime, wrong-rate and
negative-input effects; this PR remains report-only and changes no default,
guard or calibration.

### Report-only pre-accept policy census and sensitivity

`betterkb eval external` also emits counts-only `ext_typo_policy_census`
lines for the target-present kept `kind:spelling` rows and
`ext_typo_policy_sensitivity` lines for bounded report-only policy variants.
Both are computed only in the report-only probe/eval modules: no production
default, hard guard, calibration table or ranking behavior changes, and no
raw typed, expected or candidate text is emitted.

`ext_typo_policy_census` breaks the target-present kept spelling rows down by
probe decision reason and final kept gate, with axes for decision subtype,
candidate stage/class, rank bucket, log-frequency bucket, cost bucket, edit
distance, length delta, typed class, calibration class/reason, target count
bucket, and the candidate's evidence/confidence buckets. The calibration
class/reason and evidence/confidence buckets show whether a pre-accept-gate
candidate would still hit calibration if the pre-accept gate were relaxed.

`ext_typo_policy_sensitivity` simulates bounded policy variants without
touching production behavior: rank floors `0.70`, `0.65`, `0.58`, `0.50`,
`0.40`, log-frequency floors `0.25` and `0.20`, cost ceiling `+2`/`+4`,
distant-edit average ratios `10.0`/`12.0`, length-diff cap `2`, short
unknown-substitution allowed, `known_weak_kept` disabled, and the combined
`rank_floor_058 + freq_floor_025` neighbor-floor variant, next to a `base`
control. Each target variant reports newly accepted targets and newly
pre-accept-passing targets still blocked by default calibration, split by
policy-relaxable final gate vs guarded final gate and candidate reach stage.
A bounded exposure probe replays production candidate scans for external
spelling rows and authored RU protected negative inputs, applies the
unchanged guard chain, and counts rows where a previously rejected candidate
would become accepted, split into expected-target vs non-target (wrong-risk)
and protected-negative exposure. Rival-margin and final selected-winner
effects are not simulated; these counts are upper-bound exposure diagnostics,
not a quality floor or a production policy change.

### Report-only pre-accept policy baseline

The pre-accept policy census snapshot comes from CI run
[`53282059111`](https://github.com/gigvwvtt/betterkb/actions/runs/53282059111)
on `2027-01-02`, commit `33856aa` (check job `165006798168`, `external-eval.log`
from the check job), using staged public CLI data. It reproduces the PR #162
baseline: of the 104 target-present kept `kind:spelling` rows, the probe base
decision is `accepted` on 43, blocked on 59 and `not_generated` on 2. Blocked
reasons are `rank_gate` 37, `distant_edits` 9, `known_valid` 7, `length_diff`
4, `cost_limit` 1 and `known_weak_kept` 1.

| Census axis | Blocked 59 row counts |
|---|---|
| `decision_subtype` | `rank_below_floor` 37, `known_common` 7, `avg_edit_cost` 5, `short_unknown_sub` 4, `length_delta_ge2` 4, `cost_over_ceiling` 1, `known_weak_kept` 1 |
| `candidate_stage` | `deep` 23, `shallow` 19, `extended` 17 |
| `rank_bucket` | `lt040` 10, `040_050` 6, `050_058` 10, `058_065` 2, `065_070` 5, `070_075` 6, `ge075` 20 |
| `logfreq_bucket` | `lt020` 7, `020_025` 19, `025_030` 3, `030_042` 10, `ge042` 20 |
| `cost_bucket` | `le6` 2, `le10` 43, `le20` 14 |
| `edit_bucket` | `1` 44, `2` 15 |
| `length_delta` | `same` 31, `target_longer_1` 17, `typed_longer_1` 7, `typed_longer_ge2` 3, `target_longer_ge2` 1 |
| `typed_class` | `unknown` 50, `known_common` 7, `known_weak` 2 |
| `calibration_class` | `oov_long` 32, `oov_extra_long` 8, `oov_medium` 6, `oov_short` 4, `known_long` 4, `known_medium` 4, `known_short` 1 |
| `calibration_reason` | `acceptable` 34, `weak_evidence` 25 |
| `target_count_bucket` | `le25` 25, `gt2000` 18, `026_100` 8, `101_500` 6, `501_2000` 2 |
| `evidence_bucket` | `lt040` 14, `040_050` 12, `050_060` 7, `060_070` 7, `ge070` 19 |
| `confidence_bucket` | `lt025` 10, `025_035` 11, `035_045` 13, `045_055` 8, `ge055` 17 |

`rank_gate` rows are mostly deep or extended probe reach (`deep` 20,
`extended` 16, `shallow` 1) and low log frequency (`lt020` 7, `020_025` 18,
`025_030` 3, `030_042` 9); 24 of the 37 would still hit calibration
`weak_evidence` if the rank gate were relaxed. By contrast `distant_edits` (8
shallow, 1 deep), `length_diff` (3 shallow, 1 deep), `known_valid` (6 shallow,
1 extended), `cost_limit` (1 shallow) and `known_weak_kept` (1 deep) are
mostly shallow-reach candidates with calibration `acceptable`. Final kept
gates over the 59 blocked rows are `length_diff` 12, `cost_limit` 10,
`rank_gate` 9, `known_common` 7, `no_candidate` 7, `morphology_guard` 5,
`distant_edits` 3, `rival_margin` 3, `morph_known_keep` 1, `multiword_guard` 1
and `phrase_guard` 1, so relaxing one pre-accept filter often still leaves an
unchanged later guard in the path.

| Policy variant | New accepted targets | New calibration-blocked | Non-target spelling rows (kept/corrected/wrong) | RU negative rows |
|---|---:|---:|---|---:|
| `base` | 0 | 0 | 0/0/0 | 0 |
| `rank_floor_070` | 3 | 0 | 2/9/3 | 0 |
| `rank_floor_065` | 6 | 0 | 2/12/3 | 0 |
| `rank_floor_058` | 6 | 0 | 2/12/3 | 0 |
| `rank_floor_050` | 6 | 0 | 2/12/3 | 0 |
| `rank_floor_040` | 6 | 0 | 2/12/3 | 0 |
| `freq_floor_025` | 0 | 0 | 0/0/0 | 0 |
| `freq_floor_020` | 0 | 0 | 0/0/0 | 0 |
| `cost_ceiling_plus2` | 0 | 0 | 6/22/2 | 1 |
| `cost_ceiling_plus4` | 0 | 0 | 10/25/2 | 1 |
| `distant_ratio_100` | 5 | 0 | 34/107/18 | 1 |
| `distant_ratio_120` | 5 | 0 | 34/107/18 | 1 |
| `length_diff_2` | 3 | 0 | 7/44/9 | 0 |
| `short_sub_allowed` | 4 | 0 | 4/0/0 | 0 |
| `known_weak_off` | 1 | 0 | 2/0/0 | 1 |
| `rank058_freq025` | 8 | 0 | 4/19/4 | 0 |

`new accepted targets` counts the 104 target-present kept rows whose base
probe rejected the target and the variant accepts it (`policy`/`guarded` final
gate split in the emitted lines; `rank058_freq025` is 5 policy and 3 guarded,
`rank_floor_*` are 3 policy and 3 guarded, `length_diff_2` is 1 policy and 2
guarded, `short_sub_allowed` is 1 policy and 3 guarded, `known_weak_off` is 1
guarded). None of the variants turned a previously pre-accept-blocked target
into a calibration-blocked target. Non-target spelling rows count upper-bound
exposure over all external spelling rows where the variant accepts a
previously rejected non-target candidate under unchanged guards; no rival
margin or final winner simulation is applied, and the negative column counts
authored RU protected negative rows where the variant accepts any newly
rejected candidate.

The largest target gain is `rank058_freq025` at 8 rows, but it exposes 27
non-target rows across kept/corrected/wrong spelling rows; the rank-floor
variants gain 3 to 6 rows with 14 to 17 non-target rows; `short_sub_allowed`
gains 4 rows with 4 non-target kept rows; `known_weak_off` gains 1 guarded row
with 2 non-target kept rows and 1 RU negative; `distant_ratio` variants gain 5
with 159 non-target rows and 1 negative; `cost_ceiling` variants gain 0 with
30 to 37 non-target rows and 1 negative; `length_diff_2` gains 3 with 60
non-target rows; frequency floors gain 0. No bounded policy variant improves
target recovery without exceeding wrong-risk or negative exposure, so no
production policy change or follow-up policy PR is recommended. These are
report-only counts; no production default, guard, calibration or ranking
behavior changes.

### Report-only candidate score/filter/final-gate audit

`candidate_score_audit.blood` adds a counts-only attribution layer across both
scoring paths without changing production defaults, thresholds, weights or
ranking. `eval external` captures bounded debug decision, calibration and
candidate-trace events per evaluated row for isolated typo rows, the generated
and committed context typo fixtures, protected negatives and hard negatives,
and emits `ext_candidate_score_audit` lines only for the deterministic `dev`,
`val` and combined `devval` splits (`test` rows are discarded inside the
aggregator):

```
ext_candidate_score_audit lang=... scope=... split=... family=... scoring=... pool=... outcome=... dimension=... bucket=... count=N
ext_candidate_score_audit_total lang=... scope=... split=... family=... scoring=... pool=... outcome=... rows=N accepted=N
```

Every row appears under its own family and the `all` family aggregate, and
under `dev`/`val` plus `devval`. Outcomes use finite names (`exact`,
`folded_kept`, `folded`, `wrong`, `kept`, `negative_safe`,
`negative_false_correction`). Dimensions cover `final_gate`, `gate_family`,
`target_state` (target trace accepted/winner, guard/policy reason or no trace),
`target_stage`, `source`, `candidate_type` (`plain`, `elongation`, `split`,
`neighbor`, `user`), `correction_class`, `edits`, `typed_class`,
`typed_length`, `shape_guard`, `threshold_pass`, `evidence_pass`,
`rival_pass`, signed `decision_margin`, `margin_ratio`, `rival_ratio`, and
scoring components, raw candidate touch cost (`cand_cost`), and context
activity (`context_band`: `inactive`/`zero`/`positive`/`negative`). Cross-tabs
`length_cost`, `context_length`, `context_spatial`, `length_class` and
`length_source` expose the combined evidence profile for short protected
negatives, hard-negative plain candidates and real typo/context-v2 positives
without emitting raw text. Legacy components are spatial/class cost, evidence,
confidence and top score; unified components are context term/lift/log-prob,
spatial, word prior, class prior, personal, feedback, candidate score and typed
score. Length-dependent threshold and rival adjustments are visible through
the `typed_length` cross-tab and the ratio buckets; no threshold is tuned by
this audit. Raw typed, expected and candidate text is used only for local
matching and never enters emitted lines.

Debug `ev=calibration` and `ev=scoring` lines also carry bounded `typed_class`,
`cand_type`, `edit_cost` and (unified) `correction_class` fields so both
scoring modes can attribute candidate types and raw touch cost without
changing release logging. The manual
`evals.yml` workflow (suite `scoring`) saves `autocorrect-scoring-audit-*.log`
next to the scoring diagnostics, and suite `replays` saves the four
`legacy|unified` scoring x `legacy|pool` logs as
`betterkb-autocorrect-score-audit` with compact dev/val totals in the job
summary. Blood tests in `candidate_score_audit_tests.blood` assert parser
fields, counts-only output, deterministic ordering, dev/val filtering and
absence of raw text.

### Expected-change verifier (hypothesis trace and executable spec)

`eval external` accepts `--verifier-trace PATH`. When set it writes one
counts-only trace file after the existing `ext_*` output; stdout and existing
formats stay unchanged. The file starts with one header line and then one
`ext_verifier_row` line per evaluated row across `typo`, `context`,
`context_v2`, `negative`, `hard_negative` and `protected` scopes, for `ru`/`en`
and deterministic `dev`/`val`/`test` splits:

```
ext_verifier_trace schema=betterkb.eval.verifier_trace.v1 label=<mode>-<variant> mode=... variant=... pool=... decision=... guard=... rows=N
ext_verifier_row id=<16-hex> scope=... lang=... split=... outcome=... exact=... folded=... gate=... gate_family=... stage=... source=... target_state=... has_candidate=... has_winner=... winner=... typed_len=... typed_known=... family=... category=... scoring=... pool=... taps=... shape_status=... shape_active=... shape_rank_delta=... spatial_active=... tap_state=... deep_attempted=... deep_on_empty_attempted=... deep_on_empty_found=... deep_on_empty_reason=... morph_guard=... morph_point=... guard_blocked=... evidence_active=... threshold_pass=... rival_pass=...
```

Outcome is per row and includes folded `е`/`ё` delivery: `ok` means the
expected target was delivered (`exact` or `folded`), `kept` means the typed word
was preserved without delivery, `wrong` means a non-target rewrite, and on
negative rows `negative_kept` means the negative was preserved while
`false_correction` means it was changed. Each id is `sha256(scope, lang,
family, split, local fixture row key)[:16]`; raw text is used only for local
matching and never written. `test` rows are present in the trace but excluded
by the verifier unless a spec explicitly selects them and `--include-test` is
passed. Existing curated protected negatives have no fixture split metadata and
use fixed `split=dev`. Mechanism fields are parsed from existing debug events
(`decision`, `scoring_decision`, `availability`, `morph_guard`,
`deep_on_empty`, `tap_bias_gate`, `tap_geometry_apply`, optional shape fields)
plus the actual word-tap count captured before commit; a row without a shape
field reports `shape_status=absent`, and a text-synced `set_text` path reports
`taps=0`. `scoring=unified`, `pool`, `decision`, `guard` and variant are also in
the trace header and checked against the spec.

`tools/ci/eval_verifier.py` is a Python 3 stdlib verifier with `--self-test`:

```bash
python3 tools/ci/eval_verifier.py \
  --baseline baseline.trace --candidate candidate.trace \
  --spec tools/eval_specs/unified_raw_s035_vs_default.json \
  --json verifier-result.json
```

A spec is JSON with `schema=betterkb.eval.verifier.v1`, `baseline`/`candidate`
labels and config (`mode`, `variant`, `pool`, `decision`, `guard`), `selection`
(`splits` default `["dev","val"]`, optional `scopes`/`langs`), optional
`mechanism` activation constraints, `expected_change`, `invariants` and
`unexpected_flips`. `expected_change` has a `selector` matched against baseline
rows, a `require` selector matched against candidate rows, `min_expected_rows`
and `min_achieved`; a change is achieved only when the candidate row satisfies
`require` and its outcome differs from baseline. `mechanism.activation`
constraints evaluate an aggregate (`sum`, `count_true`, `count_eq`, `max`,
`min`, `distinct_count`) of a trace field against a numeric threshold; optional
`detail_by` prints failure distributions (for example `shape_status` and
`taps`) and `row_active_field` tags per-row inactive reasons. Invariants default
to zero allowed recall drop, wrong-rewrite increase and false-correction
increase, checked per scope and overall; `unexpected_flips` counts outcome
changes outside the expected selector (with optional `allow` baseline/candidate
selectors).

Verdict classes and exit codes:

| Verdict | Exit | Meaning |
|---|---:|---|
| `PASS_EXPECTED_CHANGE` | 0 | Activation passed, expected transitions met the minimum, all invariants passed and no unexpected flips occurred. |
| `REJECT_MECHANISM_NOT_ACTIVE` | 1 | A declared activation constraint failed (for example `taps=0` or `shape_status=length_mismatch`). Decided before outcome comparison; reasons and detail distributions are printed. |
| `REJECT_NO_EXPECTED_CHANGE` | 1 | Activation passed but fewer than `min_achieved` expected rows delivered the required outcome; unchanged rows are grouped by final gate/gate family/stage/source, missing candidate/winner, guard blocked or per-row mechanism inactive. |
| `REJECT_TRADEOFF` | 1 | Expected gains met the minimum, but wrong-rewrite or false-correction invariants increased. Exact deltas, new false-correction/wrong-rewrite rows and accepting gate/source branches are listed. |
| `REJECT_REGRESSION` | 1 | Recall dropped or invariants increased without sufficient expected gain. |
| `REJECT_UNEXPECTED_FLIPS` | 1 | Outcome changed on rows outside the expected selector beyond the allowed maximum. |
| `VERIFY_INVALID` | 2 | Malformed trace/spec, raw-text or non-finite token in a trace, config/label mismatch, row-set mismatch, or a test split without `--include-test`. |

The text output states what a user would get on these offline fixture inputs
and why (achieved/not-achieved expected rows, ordinary kept rows by blocking
branch, new false corrections and wrong rewrites with gate/source, mechanism
activation failure). It also labels the scope: this is a counts-only offline
fixture check on dev/val rows, not a real IME/tap/device measurement. No raw
fixture text is emitted. Exit code 0 only on PASS; all rejections exit 1 and
invalid input exits 2.

Example specs live in `tools/eval_specs/`:
`unified_raw_s035_vs_default.json` (real trace pair: improves recall and
reduces overall false corrections, but per-scope context and context-v2 false
corrections increase, so it rejects with `REJECT_TRADEOFF`),
`unified_evshort2_vs_default.json` (real trace pair: excludes test rows,
resolves short-OOV false corrections, allows wrong-to-kept guard prevention and
expects `PASS_EXPECTED_CHANGE`), `shape_rank_vs_raw_s035.json` (mechanism
activation requires `taps>0`, `shape_status=ok` and `shape_active>0`) and
`unified_deep_on_empty_vs_default.json`. Reproduced trace pairs under
`tools/eval_specs/reproduced/` document the text-synced shape failure
(`taps=0`, `shape_status=length_mismatch`, `REJECT_MECHANISM_NOT_ACTIVE`) and a
deep-on-empty tradeoff (`kept` long typo rows recovered, wrong and
false-correction counts increased, `REJECT_TRADEOFF`). They are synthetic
fixture reproductions, not live measurements; when tap-aware eval simulation
supplies real synthetic taps, regenerate traces with `--verifier-trace` and
rerun the same specs so shape/spatial activation is proven on real tap counts
instead of the no-tap `set_text` path.

The manual `evals.yml` suite `scoring` writes traces for `legacy`,
`unified-default`, `unified-raw_s035` and `unified-evshort2`, then runs the
verifier on the real trace pairs and the two reproduced pairs. This step is
report-only: each verdict and its exit code are appended to the job summary
and `verifier-summary.log`, the JSON results and traces are uploaded with the
scoring diagnostics artifact, and a rejection does not fail the workflow. CI
(`ci.yml` self-test tooling) runs `tools/ci/eval_verifier.py --self-test`
covering PASS, mechanism-not-active (shape-like), tradeoff (deep-on-empty-like),
no expected change, negative/protected regression, unexpected flips, raw-text
and malformed traces, and spec/config validation.

### Report-only no_candidate coverage baseline

The kept `no_candidate` target-coverage snapshot comes from CI run
[`53273966109`](https://github.com/gigvwvtt/betterkb/actions/runs/53273966109)
on `2027-01-02`, commit `a3c5caf` (check job `164980937870`, `external-eval.log`
from the check job). It uses the same staged public CLI data and reproduces the
57/32/25 kept `no_candidate` counts above.

| Coverage field | `all` (57) | `kind:spelling` (32) | `kind:yo` (25) |
|---|---:|---:|---:|
| `target_present` | 23 | 9 | 14 |
| `target_absent` | 34 | 23 | 11 |
| `dist_1` / `dist_2` / `dist_3plus` | 49 / 7 / 1 | 24 / 7 / 1 | 25 / 0 / 0 |
| `present_dist_1` / `present_dist_2` / `present_dist_3plus` | 19 / 3 / 1 | 5 / 3 / 1 | 14 / 0 / 0 |
| `absent_dist_1` / `absent_dist_2` / `absent_dist_3plus` | 30 / 4 / 0 | 19 / 4 / 0 | 11 / 0 / 0 |
| `same_len` / `target_longer` / `target_shorter` | 41 / 7 / 9 | 16 / 7 / 9 | 25 / 0 / 0 |
| `typed_len_le4` / `typed_len_5_8` / `typed_len_ge9` | 1 / 19 / 37 | 1 / 8 / 23 | 0 / 11 / 14 |
| `target_len_le4` / `target_len_5_8` / `target_len_ge9` | 0 / 19 / 38 | 0 / 8 / 24 | 0 / 11 / 14 |
| `neighbor_eligible` | 14 | 0 | 14 |

`dist_0`, `target_user`, `target_rare_only` and `target_zero_count` were `0` in
every group. For the 32 kept spelling rows, 23 expected targets are absent from
the active public dictionary and 9 are present (5 at distance 1, 3 at distance
2, 1 at distance 3+); none of the 9 present targets satisfies the neighbor
fallback preconditions (`neighbor_eligible=0`). All 25 kept `kind:yo` rows are
same-length distance-1 pairs; 14 targets are present and neighbor-eligible. The
`no_candidate` gate can be overwritten by an empty final `tier2` stage for typed
length >= 9, so some of these rows may have had earlier candidates rejected
instead of none generated. These are report-only counts, not a quality floor.

### Report-only absent-target source baseline

The absent-target source snapshot comes from CI run
[`53278720080`](https://github.com/gigvwvtt/betterkb/actions/runs/53278720080)
on `2027-01-02`, commit `72726db` (check job `164996236520`,
`external-eval.log` from the check job). It uses the same staged public CLI
data and reproduces the 34 absent targets from the coverage baseline (23
`kind:spelling`, 11 `kind:yo`).

| Source field | `all` (34) | `kind:spelling` (23) | `kind:yo` (11) |
|---|---:|---:|---:|
| `absent_rows` | 34 | 23 | 11 |
| `lexicon_exact` | 0 | 0 | 0 |
| `lexicon_folded` | 0 | 0 | 0 |
| `morph_rule` | 4 | 4 | 0 |
| `q6_only` | 2 | 0 | 2 |
| `q6_vocab` | 2 | 0 | 2 |
| `any_public` | 6 | 4 | 2 |
| `none` | 28 | 19 | 9 |
| `target_has_yo` | 12 | 1 | 11 |
| `typed_has_yo` | 0 | 0 | 0 |

`q6_model` was `present` in every group. None of the 34 absent targets is an
exact or e/ё-folded entry in the open morphology lexicon. Four spelling targets
are protected by morphology rules from known public stem/base evidence, and two
`kind:yo` targets are present only in the loaded Q6 vocabulary (all 11 absent
`kind:yo` targets contain `ё`, and their typed forms contain none). The
remaining 28 targets (19 spelling, 9 `kind:yo`) have no evidence in the active
dictionary, open morphology lexicon, morphology rules, or Q6 vocabulary. The
evaluation-only Tatoeba held-out fixture is excluded. Adding explicit open
morphology lexicon entries would close 0 of these 34; morphology-derived
coverage could reach 4 of 34 (11.8%), admitting Tatoeba-derived Q6 vocabulary
could reach 2 more (5.9%), and 28 of 34 (82.4%) require a new allowed public
source or are rare, proper, out-of-vocabulary, or typo forms rather than a gap
in the existing public lexicon. These are report-only counts, not a quality
floor.

### Report-only target-present partition and pipeline baseline

The target-present partition snapshot comes from CI run
[`53282392342`](https://github.com/gigvwvtt/betterkb/actions/runs/53282392342)
on `2027-01-02`, commit `44edfb8` (check job `165007950941`,
`external-eval.log` from the check job). It uses the same staged public CLI
data and reproduces the 442 typo totals from the baseline above. Target-present
rows are the primary autocorrect algorithm-quality denominator because the
expected target exists in the active dictionary. Target-absent rows are
dictionary/source coverage debt and report separately.

| Partition field | `all` | `kind:spelling` | `kind:yo` |
|---|---:|---:|---:|
| `total_rows` | 442 | 320 | 122 |
| `total_corrected` / `total_kept` / `total_wrong` | 137 / 269 / 36 | 137 / 153 / 30 | 0 / 116 / 6 |
| `present_rows` | 358 | 265 | 93 |
| `present_corrected` / `present_kept` / `present_wrong` | 137 / 196 / 25 | 137 / 104 / 24 | 0 / 92 / 1 |
| `present_corrected_rate` | 0.3827 | 0.5170 | 0.0000 |
| `present_kept_rate` | 0.5475 | 0.3925 | 0.9892 |
| `present_wrong_rate` | 0.0698 | 0.0906 | 0.0108 |
| `present_folded_ok` / `present_accepted` / rate | 229 / 229 / 0.6397 | 137 / 137 / 0.5170 | 92 / 92 / 0.9892 |
| `present_rejected` | 129 | 128 | 1 |
| `absent_rows` | 84 | 55 | 29 |
| `absent_corrected` / `absent_kept` / `absent_wrong` | 0 / 73 / 11 | 0 / 49 / 6 | 0 / 24 / 5 |
| `absent_folded_ok` / `absent_accepted` / rate | 24 / 24 / 0.2857 | 0 / 0 / 0.0000 | 24 / 24 / 0.8276 |
| `absent_rejected` | 60 | 55 | 5 |
| `absent_target_has_yo` / `absent_typed_has_yo` | 30 / 0 | 1 / 0 | 29 / 0 |

Every additive invariant holds on the measured output: present and absent rows
sum to the totals; present and absent corrected/kept/wrong sum to the matching
totals; `absent_rows` equals both the source category sum and the disposition
sum. Under the owner decision of 2027-01-02, e/ё-folded equivalence is accepted
in scoring and decision semantics, so `present_accepted`/`present_accepted_rate`
and `absent_accepted`/`absent_accepted_rate` are the primary acceptance
metrics; exact `ё` output is informational and must not block candidate
acceptance, ranking, policy or rollout. Of the 30 absent rows with `target_has_yo`,
24 are already accepted under folding (`absent_accepted=24`, all `kind:yo`) and
only 5 `kind:yo` absent rows are actual wrong changes; the `target_has_yo`
count itself is not a failure metric. The 36 raw wrong corrections split into 25
on target-present rows (6.98% of present rows) and 11 on target-absent rows
(13.10% of absent rows). The 34-row absent-source baseline above is the kept
`no_candidate` subset; the 84 absent rows in this partition also include 39
absent rows kept under other gates and 11 absent-target wrong corrections.

| Absent source / disposition field | `all` (84) | `kind:spelling` (55) | `kind:yo` (29) |
|---|---:|---:|---:|
| `absent_lexicon_exact` / `absent_lexicon_folded` | 1 / 0 | 1 / 0 | 0 / 0 |
| `absent_morph_rule` | 18 | 14 | 4 |
| `absent_q6_only` / `absent_q6_vocab` | 8 / 10 | 5 / 7 | 3 / 3 |
| `absent_any_public` | 27 | 20 | 7 |
| `absent_none` | 57 | 35 | 22 |
| `absent_disposition_lexicon` | 1 | 1 | 0 |
| `absent_disposition_morphology` | 18 | 14 | 4 |
| `absent_disposition_source_decision` | 8 | 5 | 3 |
| `absent_disposition_scope_or_new_source` | 57 | 35 | 22 |

The earlier 34-row kept `no_candidate` audit remains the source for the
4 `morph_rule`, 2 Q6-only `yo` and 28 `none` dispositions. Across all 84
target-absent rows the same dispositions are 1 open-lexicon entry, 18
morphology-derived targets, 8 Q6-only targets, and 57 with no public evidence.
Adding explicit entries from the open morphology lexicon closes only the 1
exact row; morphology-derived coverage could reach 18 (21.4%); Q6-only rows
need a separate public-source decision; 57 (67.9%) need a new allowed public
source or are rare, proper, out-of-vocabulary or typo forms. Absolute numbers
are 0 of 34 for explicit open-lexicon entries, at most 4 of 34 for morphology
rules, 2 of 34 for Q6-only `yo`, and 28 of 34 with no usable public source in
the kept `no_candidate` slice. The evaluation-only Tatoeba held-out fixture
must not be used for dictionary admission because it is held out from Q6
training and would leak evaluation data. Do not copy held-out rows into
production dictionaries or add Q6 vocabulary without an allowed public-source
decision.

`ext_typo_pipeline_eval` attributes every outcome by pipeline and stage. On
the measured baseline, target-present corrected rows come from tier1 115,
neighbor 18, deep 3 and tier2 1 (all `kind:spelling`). Target-present kept rows
(`all` 196) are known-word guards 82 (`known_common` 75 of them `kind:yo`),
morphology guard 36 (early 10, post_candidate 23, no_candidate 3), policy
rejections 50 (`length_diff` 14, `cost_limit` 10, `rank_gate` 9, `distant_edits`
7, `rival_margin` 6, other guards 4), known-keep decisions 19, and
`no_candidate` candidate-generation misses 9. Target-present wrong corrections
(25) come from tier1 10, deep 9, neighbor 2, tier2 2, split 1 and known rare 1.
Target-absent wrong corrections (11) come from tier2 4, tier1 3, split 2, deep
1 and neighbor 1. The `kind:yo` present rows are 92 kept, 92 accepted under
e/ё folding (`folded_ok_rate=0.9892`) and one rejected/wrong row; exact `ё`
correction is 0 and is informational, not a missed correctable target, because
the production path keeps known `е`-form words (`known_guard` 75, known-keep 17)
and the owner decision of 2027-01-02 accepts e/ё folded equivalence.
`ext_typo_pipeline_eval` `accepted=true` marks corrected output and e/ё-folded
kept rows; do not spend a tuning round forcing `ё` restoration unless a free
and measured-harmless change appears. The big measured recall loss on
target-present spelling is morphology guard (36 of 104 kept present spelling)
and policy rejection (50); the big wrong-correction signal is the deep retry
accepting 10 wrong against 3 corrected target-present rows plus 1 wrong
target-absent row (deep precision 3 of 13 accepted), while neighbor accepts
18 corrected and 3 wrong. These are report-only counts, not a quality floor,
and no production default, guard or calibration changed in this PR.

### Report-only morphology-guard attribution baseline

The kept hard-guard morphology snapshot comes from CI run
[`53275556199`](https://github.com/gigvwvtt/betterkb/actions/runs/53275556199)
on `2027-01-02`, commit `b5bc93b` (check job `164986043786`,
`external-eval.log` from the check job). It uses the same staged public CLI
data. The 46 kept `kind:spelling` hard-guard rows are `morphology_guard` 41,
`morph_known_keep` 1, `proper_like_oov` 1, `short_length_edit` 1,
`phrase_guard` 1 and `multiword_guard` 1.

Of the 41 kept spelling `morphology_guard` rows:

| Dimension | Counts |
|---|---|
| Guard point | `early` 10 (`public_lexicon`), `post_candidate` 25 (`inflection`), `no_candidate` 6 (`inflection`) |
| Reason / rule class | `public_lexicon` 10 (`none`); `inflection` 31 (`adj` 11, `noun` 10, `verb` 10) |
| Typed in dictionary | `false` 41 |
| Target in dictionary | `true` 36, `false` 5 |
| Code-point edit distance to target | `1` 39, `2` 2 |
| Typed length / stem length | Typed 5-15 chars; no `verb_guard` feature hit |
| Post-candidate guard | 25/25 candidates are themselves morphology-protected: `public_lexicon` 22, `inflection` 3; 2 same-stem and 1 same-suffix candidate mismatches |

The 10 early stops are all `public_lexicon` matches where the typed word is
absent from the active dictionary but present in the morphology lexicon, and
the target is present at distance 1. The 25 post-candidate stops are all typed
productive inflections whose selected candidate is protected by the lexicon or
by a different inflection, so `correction_allowed` rejects it. The 6
`no_candidate` stops keep the `morphology_guard` label because the typed
inflection is protected, but no candidate was generated; 3 of those 6 targets
are present in the dictionary. Inflection suffixes are spread across 26
distinct endings (largest group `ых` 3; `ивать`, `ые`, `ь` 2 each), so no
single suffix dominates.

The single-row spelling remainder rows all have `target_in_dict=true`:
`morph_known_keep` (known-candidate inflection, `ятся`, distance 1),
`proper_like_oov` (length 5, distance 1), `short_length_edit` (length 5,
distance 3), `phrase_guard` (length 7, distance 1) and `multiword_guard`
(length 12, distance 2). The 4 kept `kind:yo` `morphology_guard` rows are 3
`no_candidate` inflections and 1 `post_candidate` inflection with an
unprotected candidate; all 4 targets are absent from the active dictionary.
These are report-only counts, not a quality floor.

### Report-only combinatorial experiment matrix and knob registry

`betterkb eval knobs` prints the machine-readable knob registry (JSON; `--text`
for one-line `knob name=... kind=... default=...` records). Every knob carries a
stable id, kind, default, range or levels, description, status and provenance
receipt. The registry is additive: rejected arms remain registered with an
explicit rejected/default-off status and are never deleted because a run lost.
Production Legacy defaults stay unchanged; experiment overrides are reachable
only through `eval external --experiment-state NAME|SPEC` and repeatable
`--set KNOB=VALUE`, never through a user-facing setting. Hard safety guards stay
locked on in release builds; the corresponding diagnostic toggles exist only in
the experiment state for eval leave-one-out attribution.

Registry axes include scoring mode and variant/params, pool and deferred
decision, feature profile/toggles, calibration preset, safety guard preset,
feedback, autolearn, noise habits, tap geometry/bias/source, spatial gate,
morphology subclasses, known guards, proper-like and short-length post-guards,
prefix/phrase/multiword/blocked/precheck guards, legacy rank/frequency/distant/
length/cost/confidence/evidence floors, unified threshold/rival margin and the
restored default-off mechanisms (`deep_on_empty`, RE-J shape weight and
`shape_default`/`shape_rank`/`shape_rank_evshort2`, RE-L `morph_variant=
default|oov_strict`, deep-scan trigger/cap). `eval external --experiment-state`
prints one counts-only `autocorrect_experiment_state` line with the effective
value of every knob, so an arm is reproducible from its spec string.

`tools/ci/eval_matrix.py` is the matrix machine. It reads a JSON spec with
explicit `baselines` (the demo spec always includes separate `legacy` and
`unified-default` points), dimensions and plans: `ofat`, `grid1d`/`grid2d`,
`pairwise`, `factorial` (with `max_states` and explicit skipped entries),
`stepwise`, `guard_ablation` (leave-one-out, all-off, incremental add-back per
baseline), `selected` and budget caps. It runs `eval external` per state, caches
parsed output, parses only counts-only lines, and writes:

- `states.csv`/`states.tsv`: state, baseline, plan, status, compatibility,
  outcomes, activation trace, replay command and debug replay command;
- `outcomes.csv`, `activation.csv`, `gating.csv`, `crosses.csv`: counts-only
  per-state outcome, activation, gate and cross-tab traces;
- `effects.csv`, `interactions.csv`, `stepwise.csv`, `invariants.csv`;
- `pareto.csv`: per-baseline tradeoff profiles over target delivered, wrong
  rewrites, false corrections, negative preservation and wall time, with
  Pareto-frontier and dominance flags instead of a single winner;
- `conflicts.csv`: exclusive-mode/incompatible reasons (for example a
  unified-only knob on Legacy, or tap-dependent shape/tap geometry with
  `tap_profile=none`) plus pairwise interaction classifications
  (`synergy`, `conflict`, `tradeoff_interaction`, `neutral`);
- `arms.csv`: flattened knob and retired-arm registry with status/provenance;
- `summary.md`, `matrix.json`, SVG charts (tornado, guard ablation waterfall,
  interaction heatmap, tradeoff/Pareto scatter, conflict matrix, activation
  coverage) and a self-contained `dashboard.html` with embedded counts-only
  JSON, state/knob selectors, activation table and reproducible CLI/debug
  replay commands. No external resources or live engine run on the page.

Activation is evaluated explicitly. When a requested mechanism never executed
(zero activation counts), the row reports `MECHANISM_NOT_ACTIVE` with the
blocking reason (for example `taps_absent_length_mismatch` for RE-J text-only
`shape_status=length_mismatch`, `tap_profile_none` for spatial/tap rows,
`no_eligible_rows_observed` for `deep_on_empty`,
`no_oov_strict_checked_rows` for `morph_variant=oov_strict`,
`no_no_shallow_candidate_rows` for `deep_scan_trigger`,
`no_commit_scan_events` for `commit_scan_cap`, or
`guard_enabled_but_no_blocks`). A zero activation count is never reported as a
quality verdict. Incompatible mode combinations get status `incompatible` with
the reason string and no outcome numbers. The text-only shape rows are an
explicit witness of the invalid old evaluation signal; tap-aware rows require
the RE-S `--tap-profile` seam and must stay default-off.

`tools/ci/eval_matrix_provenance.json` stores retired patch receipts (RE-J
`c61ee39`, RE-I `11f86b7..8f997e3`, RE-L branch head `9ec578d`, deep-scan
trigger/cap, sensitivity flags, swipe rescue radius, BKD2 cache, merged
baseline lanes RE-K/RE-Q and report-only gaps) so dangling commits are not
needed to audit
provenance. Manual workflow `evals.yml` `suite=matrix` runs the matrix on the
public dev/val fixtures (never test holdout), appends `summary.md` to the job
summary and uploads the whole matrix directory, registry JSON/text and logs as
`betterkb-autocorrect-experiment-matrix`.

## Benchmarks

Benchmark scripts use only the Python standard library and need a built CLI,
or a built core cdylib for bridge measurements.

| Script | What it measures |
|---|---|
| `tools/bench_engine.py` | CLI process startup and load scenarios, plus in-process `betterkb bench` operations: typing, candidate refresh, autocorrect, swipe, next-word, emoji, dictionary and state serialization. |
| `tools/bench_interaction.py` | Interaction and boundary scenarios, including FFI and JSON paths. |
| `tools/ci/bench_gate.py` | Compares a run against a baseline JSON and can fail on a threshold regression. |
| `tools/ci/bench_trend.py` | Compares current and baseline results from `bench.yml` or `android-bench.yml`, writes JSON and a Markdown summary, and supports an optional threshold gate. |
| `tools/ci/cli_perf.py` | Report-only CLI latency probe used by the manual `evals.yml` suite `latency`. |

All scripts have offline `--self-test` modes. Real measurements run on clean
GitHub-hosted runners, not on a developer machine. Older measurement notes
belong to earlier data packs and compiler versions; use a fresh workflow run
as the current measurement for a change.

## GitHub Actions workflows

| Workflow | Trigger | What it runs |
|---|---|---|
| `.github/workflows/ci.yml` | Pull request to `dev`, push to `dev`, manual | Jobs `check`, `android` and `gate`. `check` runs Blood check, tests, lint, JNI signature parity, tool self-tests, morphology verification, CLI build, public asset verification, CLI smoke tests and an optional report-only benchmark gate on manual dispatch. `android` builds debug and release APKs, checks public APK assets, runs Android unit tests and compiles instrumentation tests. `gate` requires both jobs to succeed. |
| `.github/workflows/evals.yml` | Manual (`workflow_dispatch`) | Builds the CLI and staged public data once, then runs the selected report-only evaluation jobs in parallel: `suite=all` (default) or one of `external_q6` (Public Q6 next-word eval + External eval fixtures), `scoring` (Autocorrect scoring legacy vs unified variants including RE-J shape variants, deep-on-empty opt-in rows, restored RE-L morph variant, D9 deep-scan trigger, D10 commit scan cap, calibration/feature-profile sensitivity rows, report-only expected-change verifier and diagnostics upload), `matrix` (combinatorial experiment matrix from `matrix_spec`, default `tools/ci/eval_matrix_demo_spec.json`, with registry dump and matrix artifacts upload), `pool` (Autocorrect candidate pool eval), `deferred` (Autocorrect deferred decision eval), `guard` (Autocorrect safety guard experiment + Hard-negative attribution baseline + diagnostics upload), `replays` (Tap geometry paired eval, feedback replay, noise habits replay, row disposition funnel), `tap_sim` (synthetic tap simulation eval) and `latency` (CLI latency probe). Each suite publishes its own job summary and logs; the `scoring`, `guard` and `matrix` jobs upload diagnostics/artifacts. |
| `.github/workflows/bench.yml` | Manual | Builds current and optional `compare_ref` CLI and cdylib on `ubuntu-24.04`, runs engine and interaction suites, publishes summary and trend artifacts. Optional `threshold_pct` with `compare_ref` turns on the trend gate. |
| `.github/workflows/android-bench.yml` | Manual | Builds debug APKs, runs instrumentation benchmarks on an API 35 x86_64 emulator with ARM translation, and compares optional `compare_ref` results. |
| `.github/workflows/android-e2e.yml` | Manual | Runs Maestro flows on an API 35 x86_64 emulator with ARM translation using the debug APK and `DebugActivity`. |
| `.github/workflows/android-release.yml` | Manual | Builds a release APK for the ABI matrix, verifies native libraries and signature, uploads workflow artifacts and optionally publishes a GitHub Release with `SHA256SUMS`. |
| `.github/workflows/dict-pack.yml` | Manual | Builds the CLI and regenerates `ru_frequency.bkdict` and `en_frequency.bkdict` with `betterkb gen-dict-pack` from the checked-in public frequency text, then uploads both packs as the `dict-packs` artifact for review. It never runs on push or pull request. |
| `.github/workflows/q6-data.yml` | Manual | Downloads pinned Tatoeba RU/EN exports, prepares sentences, generates BKLM v3 models with Kneser-Ney smoothing and morphology class backoff and manifest, and uploads data and evaluation artifacts. An optional experiment dispatch invokes `betterkb q6-experiments` to run validation/held-out matrices, or `experiment=newsru-slice` to fetch and evaluate a small NEWSru.com CC BY 4.0 slice. It never runs on push or pull request. |

The `check` job verifies the committed public data pack with
`./build/betterkb check-public-assets --verify`. It also runs `eval golden` and
`eval report --json` through `tools/smoke_cli.py`. CI never downloads
third-party corpus data for normal PR checks. Report-only evaluations and
latency probes run only in the manual `evals.yml` workflow, for example:

```bash
gh workflow run evals.yml --ref <branch> -f suite=all
gh workflow run evals.yml --ref <branch> -f suite=external_q6
gh workflow run evals.yml --ref <branch> -f suite=scoring
```

## Evidence, logs and metrics

- Blood summary: `blood test` output is parsed by `tools/ci/blood_report.py`,
  which fails on zero tests or failures and uploads the summary JSON in the
  check job.
- Public data guard: `check-public-assets --verify` prints `[FAIL]` lines and a
  final `SUMMARY: check_public_assets ...` line.
- Correction feedback replay: `eval feedback` prints stable
  `autocorrect_feedback_eval mode=... cases=... passed=... revert=... accept=... privacy=... bounds=... empty=...`
  lines for legacy and unified modes; the manual `evals.yml` workflow (suite
  `replays`) writes them to the job summary and `autocorrect-feedback-replay.log`.
- Noise habits replay: `eval noise-habits` prints stable
  `noise_habits_eval mode=... cases=... passed=... effect=... safety=... privacy=... bounds=... rollback=... silent=...`
  lines for legacy and unified modes; the manual `evals.yml` workflow (suite
  `replays`) writes them to the job summary and `noise-habits-eval.log`.
- External eval: `eval external` prints `ext_typo_eval`,
  `ext_typo_partition_eval`, `ext_typo_pipeline_eval`, `ext_typo_gate_eval`,
  `ext_typo_stage_eval`, `ext_typo_candidate_probe`, `ext_typo_winner_trace`,
  `ext_typo_morph_guard_eval`, `ext_typo_coverage_eval`,
  `ext_typo_absent_source_eval`, `ext_context_typo_eval`,
  `ext_context_typo_family`, `ext_context_v2_eval`, `ext_context_v2_family`,
  `ext_context_v2_split`, `ext_context_v2_tuning`, `ext_negative_eval`,
  `ext_negative_summary`, `ext_hard_negative_eval`,
  `ext_hard_negative_summary`, `ext_hard_negative_attr`,
  `ext_hard_negative_attr_summary`, `ext_candidate_score_audit`,
  `ext_candidate_score_audit_total`, `autocorrect_guard_config`,
  `ext_candidate_audit`, `ext_candidate_pool_eval`, `ext_row_funnel`,
  `ext_row_funnel_summary`, `ext_row_funnel_total`,
  `ext_autocorrect_scoring_eval`, `ext_autocorrect_scoring_split_eval`,
  `ext_scoring_diag`, `autocorrect_scoring_variant_params`,
  `ext_verifier_trace`/`ext_verifier_row` (only with `--verifier-trace`) and
  `ext_nextword_eval` lines with fixture bytes/SHA-256, input/skip counters,
  metric counts/rates, bootstrap CI fields, deterministic split groups and
  counts-only kept-row gate, stage, candidate-probe, winner-trace,
  candidate-score/filter/final-gate, morphology-guard, no-candidate
  target-coverage, absent-target public-source, context-typo,
  protected-negative, expanded hard-negative and unified scoring diagnostic
  attribution; the manual `evals.yml` workflow writes them to the job summary
  and `external-eval.log` (suite `external_q6`, and the `guard` baseline).
- APK asset check: the `android` job prints required and forbidden asset lines
  and ends with `SUMMARY: apk_public_assets status=PASS` or `FAIL`.
- Context model diagnostics: debug logs use `src=context_lm` with events
  `q6.load`, `q6.state`, `q6.gate`, `q6.score` and `q6.candidate`. Metrics are
  `context_lm.load_ns`, `context_lm.model_bytes`, `context_lm.retained_bytes`,
  `context_lm.source_bytes`, `context_lm.class_bytes`, `context_lm.score_ns` and the
  bounded `context_lm.pred.*` production counters for source mix, fallback,
  odd-low-frequency, OOV context, user evidence and user demotion.
  See [context-lm-runtime.md](context-lm-runtime.md).
- xUnit, benchmark and trend artifacts are uploaded by their workflows with
  bounded retention. Pull a failing job summary first and then the artifact;
  logs are bounded per run.

## Current status and pending measurements

- The repository does not publish a committed numeric table measured from the
  current public data pack. CI validates wiring, golden snapshots and
  report-only probes; real numbers come from manual `evals.yml` job summaries
  and artifacts.
- Comparison between the public profile and an external local data folder is
  manual. It uses the debug-only profile switch on a device; public CI never
  bundles local data. See `docs/android-public-data.md` for the manual
  procedure.
- Known autocorrect limits are locked by Blood regression tests. `выключабтся`
  stays typed instead of becoming the antonym `включаются`: the public pack
  lacks `выключаются`, and the narrow RU `вы-` prefix guard rejects a candidate
  that keeps `в` but drops `ы`. `сделай` is below the existing candidate rank
  and log-frequency floors, so `сдклай` never resolves to that intended spelling
  and stays kept when no competing candidate passes; the floors are not
  weakened. See `pkg/kb/keyboard/tests/autocorrect_known_limits_tests.blood`.
- Known Russian paradigm forms stay locked by `morph_known_keep` and the
  logged regression corpus: `предположим` and `ТЕЛЕФОНЕ` stay instead of
  becoming `предположил` or `телефон`, while positive typo pairs keep
  correcting. The case lives in
  `pkg/kb/keyboard/tests/autocorrect_known_morph_tests.blood` and the golden
  fixtures stay unchanged because the guard only rejects same-stem form
  rewrites.
- The Q6 held-out evaluation runs in `q6-data.yml` after each generation and
  writes `ru/eval-report.txt` and `en/eval-report.txt` into the `q6-eval-data`
  artifact and job summary. The numbers are not committed as a static table;
  read the workflow run summary or artifact for the measurement.
