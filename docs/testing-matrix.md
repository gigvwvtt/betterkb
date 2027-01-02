# QA coverage and testing matrix

This matrix maps user-facing betterkb areas, settings and debug-only experiments to the
checks that prove them, and names the gaps that still need a device or a
debug-screen hook. It records what exists in the repository; it does not claim
a device run. The only checks executed for the documentation/runner change that
added this file were the offline self-tests listed at the end.

## Verification layers

| Layer | Command | What it covers |
|---|---|---|
| Blood tests | `blood test` | Engine, layouts, dictionaries, swipe, next-word, emoji, themes, editor, clipboard, settings, persistence, CLI/REPL and the mobile C ABI. Tests live in `pkg/kb/**/*_tests.blood`, `app/betterkb/tests/`, `app/betterkb-mobile/tests/`. Run with the repo Blood workspace; see [development.md](development.md). |
| Android JUnit | `cd mobile/android && ./gradlew --no-daemon testDebugUnitTest` | Java-only helpers plus `DataProfileTest` (debug public/private, missing/incomplete fallback, release forced public, public-staging policy), `StagedAssetsTest`/`EngineDataTest` (staged public pack, generated manifest coverage, no non-public assets, license catalog coverage), `EngineDataStagingTest` (group selection, active language only, startup base groups defer Q6 to `startup_q6`, Q6 disabled/enabled and language switch, lazy emoji, incremental update/per-file skip, stale cleanup, corrupt/partial recovery, bounded debug phase fields/metrics), `PrivateFrequencyPackTest` (strict UTF-8/plain-text validation, wrong-language/format/container/size rejection statuses, bounded read, atomic store install/replace/remove/rollback and metadata), `EngineStateFileTest` (state hints): `FlickGesture`, `TwoFingerGesture`, `TwoFingerTracker`, `PunctuationCycle`, `SwipeTrace`, `KeyboardGeometry`, `KeyboardSize`, `KeyboardTextSize`, `KeySurfaceStyle`, `KeyLabelLayout`, `KeyHints`, `HoldOptions`, `ThemeRoles`, `ClipboardPanelState`, `EditorPanelLayout`, `SnippetsModel`, `ThemePickerModel`, `QuickActionsLayout`, `CandidateStripVisibility`, `StripTransition`/`StripEasing` (eased show/hide math, fast show→hide continuity, live configure, bounded slide), `StripMotionSettings` (60–400 ms/0–12 dp/0–100% bounds, defaults 200 ms/6 dp/65%, `PrefsGateway` persistence), `HapticSettings`, `QuickActionsPrefs`, `ThemeCycle`, `EngineDelta` and related classes. JUnit also covers `InputFieldSessionTest` (new-field reset vs same-field restart/reshow) and instrumentation `EngineLifecycleTest` includes `newFieldResetsTransientLayoutMode`; instrumentation `AppearanceStripMotionTest` opens `APPEARANCE`, asserts the three advanced appearance sliders and current values, sets them live, checks `betterkb_ui` persistence/preview keyboard and reset defaults. |
| Offline e2e self-test | `python3 tools/android_e2e.py --self-test` | Device harness parsers/geometry/IME-output logic without adb. |
| Device e2e | `python3 tools/android_e2e.py --serial <id> --scenario <name> --out <dir>` | Debug APK on a real device/emulator. Scenarios: `start`, `type`, `swipe`, `delete`, `settings`, `hold`, `actions`, `launcher`, `ime`, `all` (writes `summary.md`, `results.json`, `logcat.txt`, `screenshot.png`). Needs the debug APK for UI scenarios because `DebugActivity` is debug-only. |
| Safe phone runner | `python3 tools/phone_e2e.py --serial <id> [--apk <apk>] [--scenario <name>] [--out <dir>]` | Wraps `android_e2e.py`: backs up `shared_prefs/betterkb_ui.xml` and `files/engine-data/state.txt` via `run-as` into `<backup-dir>/<timestamp>/` (set `--backup-dir` explicitly for a durable location), runs the chosen scenario, and restores the backed-up files in a `finally` path after force-stop/push/`run-as` copy, even on failure or timeout. Removes its temporary device files in `/data/local/tmp/` during restore. `--self-test` checks backup/restore using a fake adb and temp dirs. Requires a debug APK (`run-as` requires a debuggable package); a missing file or denied `run-as` is reported and skipped cleanly. Not device-tested in this change. |
| Maestro pilot | `maestro test --config e2e/maestro/config.yaml e2e/maestro`; safe wrapper `python3 tools/maestro_e2e.py --serial <id> [--apk <apk>] [--flow <name>] [--tag <tags>]` | Pilot YAML flows for debug-screen smoke, RU typing/candidates, emoji split/row search, clipboard pro, quick actions/settings and candidate popover. Uses `DebugActivity` only (debug APK); the wrapper starts it via `am start -n` and drives the keyboard canvas and debug-panel scroll with element-relative points/swipes. The wrapper reuses the phone backup/restore helpers, runs Maestro with `ANDROID_SERIAL`, streams output, and has `--self-test` with fake adb. See [e2e/README.md](../e2e/README.md) for setup and Maestro limits (no multi-touch, no hold-before-drag). `.github/workflows/android-e2e.yml` is manual-dispatch only (run before a release), on free `ubuntu-24.04` with the API 35 `google_apis` x86_64 emulator and ARM translation. |
| Engine/CLI perf | `python3 tools/bench_engine.py --self-test`; `python3 tools/ci/bench_trend.py --self-test`; full run in [benchmarks.md](benchmarks.md) | Benchmark harness, baseline gate and trend comparison (`engine.*`, `interaction.*`, `android.*`, `memory.*`, `p/z/c/r/f`, tap metrics, targeted `q6_score_merge` merge latency/allocations); CI runs `--self-test`, manual dispatch runs report-only gate and trend, optional threshold gate with `compare_ref` + `threshold_pct`. Android `MemoryBenchTest` via `android-bench.yml` records process PSS/native heap after RU public Q6 open and after RU/EN/RU + `trimMemory`; compare same emulator job only, not Redmi/Waydroid absolute values. |
| Eval scorecard/goldens | `blood test` (includes `pkg/kb/eval/*_tests.blood`); CLI `betterkb eval report [--json]`, `betterkb eval golden [--update]`, `betterkb eval timing`, `betterkb eval external`; CI `smoke_cli.py` runs `eval golden` and `eval report --json`; the manual `evals.yml` workflow (suites `external_q6`, `scoring`, `pool`, `deferred`, `guard`, `replays`, `latency`) runs `eval external` and the other report-only eval suites | Unified RU/EN scorecard across autocorrect, swipe, touch-noise gate, candidate prefixes and learned next-word; golden snapshot check/update; in-process cold/warm load timing approximation; report-only external RuSpellGold spelling pairs with deterministic dev/val/test split metadata and folded-ё `exact_yo` informational fields, kept-row winner-trace buckets, Tatoeba held-out next-word evaluation, evaluation-only context typo fixture builder/eval plus expanded committed context v2 fixture (3,760 RU/3,901 EN rows with `single_key`/`omission`/`transposition`/`two_edit` and `untouched`/`injected`/`distractor` negatives), 425 RU/417 EN protected-negative fixtures plus 940/940 expanded hard-negative fixtures (including `distractor`/`injected`) with Wilson/rule-of-three bounds and fixture manifest checks. See [Evaluation scorecards, golden snapshots and noise sweeps](#evaluation-scorecards-golden-snapshots-and-noise-sweeps). |
| CI | `.github/workflows/ci.yml` jobs `check`, `android`, `gate`; `.github/actions/setup-blood`, `.github/actions/setup-android`; `.github/workflows/android-e2e.yml`; `.github/workflows/evals.yml` | `blood check/test/lint`, tool self-tests (including `bench_trend.py --self-test`, `gen_morphology_data.py --self-test`, `maestro_e2e.py --self-test`), offline `gen_morphology_data.py --verify` (manifest/output/license hashes), CLI smoke on `fixtures/mini/` with a separate staged-public-data check, eval golden/report in `smoke_cli.py`, APK build, APK public-asset assertion, JUnit. Manual `evals.yml` runs the report-only Q6/external, scoring, pool, deferred, guard, replays and latency suites in parallel. Maestro e2e runs only on manual dispatch before a release, on free GitHub-hosted `ubuntu-24.04` with API 35 `google_apis` x86_64 emulator and ARM translation, followed by `connectedDebugAndroidTest`. |

`--scenario all` runs `launcher` + `start` + `type` + `swipe` + `delete` +
`settings` + `hold` + `actions` + `ime`. `ime` is skipped on devices that cannot
enable a third-party IME (for example TinyDroid), and an explicit
`--scenario ime` exits non-zero when skipped. UI scenarios exercise the
debug-only `DebugActivity` inline `KeyboardView`; `ime` exercises the real
`BetterKbService` on an arm64 device/emulator.

## Coverage matrix

Status shorthand: **auto** = asserted by a Blood/JUnit test or an existing e2e
scenario; **partial** = engine/helper tested but UI/device wiring is manual;
**manual** = device-only or visual/gesture check with no automated assertion;
**gap** = no current automated coverage.

### Keyboard, input and gestures

| Area / user-facing surface | Automated evidence (current) | Device-only / manual | Gaps and planned debug controls |
|---|---|---|---|
| RU ЙЦУКЕН / EN QWERTY layouts, symbols/numbers modes, phonetic RU layout | Blood `layout.blood` tests (`ru_phonetic` arrange), `main_tests.blood` multilingual helpers, `keyboard/tests/state_tests.blood` (`new input field resets transient symbol and number layouts`: new field resets `Numbers`/`Symbols` to letters, same-field input keeps mode, numeric field selects number pad, logs `input.change new_field/mode_reset/mode_before`) and C ABI `app/betterkb-mobile/tests/engine_tests.blood` (`ffi set input for field resets transient layouts on new field`); JUnit `InputFieldSessionTest` (new connection vs same-field restart/reshow); instrumentation `EngineLifecycleTest.newFieldResetsTransientLayoutMode` | Visual layout check on phone (existing screenshots in `docs/screenshots/`); manual IME check: type digits in `123` layout, hide keyboard, focus another text input -> letters layout; hide/show same input -> `numbers`/`symbols` preserved | No automated real-IME e2e check for `lang`/`phonetic`/mode switching; planned debug controls to switch language, layout and mode. |
| Tap typing, auto-capitalization, Shift/Caps, accents | Blood `typing_tests.blood` (`autocaps...`, `accent insertion`, `set_shift...`), `main_tests.blood`; JUnit `KeyboardGeometryTest` hit-test transform | `android_e2e` `type`: types `привет` via adb taps; `hold` picks `?` from punctuation hold panel | Accent long-press, Caps cycle and phonetic typing are not e2e; planned debug tap/hold helpers. |
| Key hit testing and dead zones | JUnit `KeyHitTest` (row/column gaps, edges, panel filtering, far outside), `KeyProximityGridTest` (grid parity with brute force), `KeyHitCacheTest` (layout/size invalidation); Blood `spatial_gate_tests.blood` (grid parity and cache invalidation); instrumentation `SideSwipeAndDeadZoneTest` (tap in a row gap types nearest key) | Real-thumb gap accuracy manual | Canvas gaps are resolved by nearest-key fallback; no Maestro coordinate check for every key cell. |
| Autocorrect, `typo_guard`, `auto_yo`, `auto_learn`, backspace undo, punctuation-after-autocorrect | Blood `typing_tests.blood`, `editing_tests.blood` (`auto_correct`, `backspace_undo...`, `autocorrect_after_punctuation...`), `autocorrect_calibration_tests.blood` (calibrated confidence, rival margin, gates, debug log/metrics), `autocorrect_recall_tests.blood` (logged regression row, deep scan log/metric, narrow Russian е/ё spatial cost, weak known-rare protection, public scorecard floor), `autocorrect_known_limits_tests.blood` (RU `вы-` prefix guard keeps `выключабтся` instead of `включаются`, valid `вы-` words stay and `выхдо` still corrects to `выход`; `сдклай` never resolves to `сделай` through the existing rank/log-frequency floors and stays kept when no competing candidate passes), `autocorrect_known_morph_tests.blood` (known forms `предположим`/`ТЕЛЕФОНЕ` kept with `gate="morph_known_keep"` and metric, still hard under `legacy`/`safe`/`balanced`, positive typo recall preserved for `вооще`, `слоыарь`, `можнр`, `сдклать`, `изза`, `ПРИЛОЖКНИИ`, `ПОЛТЗОВАТЕЛЬ`, `ПРОИСХОЛМОО`, `worss`, `веером`), `autocorrect_shape_guard_tests.blood` (all-caps abbreviations `ЛЗУ`/`ОЗУ` kept with `gate="all_caps_abbrev"` and metric, proper-like `лярда` kept with `gate="proper_like_oov"` and metric, lowercase recall `превет`/`удивлкние`/`дажк` and longer all-caps `ПОЛТЗОВАТЕЛЬ` still corrected, debug-only silence), `autocorrect_log_followups_tests.blood` (`блять` kept with `gate="short_length_edit"` and metric plus positive recall, `побрльше -> побольше` via `ev=neighbor_search` with metrics while `comput` stays, `иы` resolves to `ты` only with strong next-word context via `gate="context_resolved"`/`ev=context_resolution` and stays without it, debug-only silence), `autocorrect_split_neighbor_tests.blood` (`полкчше`/`полусше -> получше` with `gate="same_length_neighbor"`/`ev=neighbor_search` fields and metrics, rejected neighbor logs actual candidate/reason, `сдклай` stays kept, `можетбыть`/`утромтначал`/`можнотбыть` commit via `ev=split_search` `gate="split"` and appear in the suggestion row with `split=`/`candidates.split_shown`, `можеття`/`приветмир`/`переехална`/`какдела` and blocked split parts stay, debug-off silence), `autocorrect_deferred_decision_tests.blood` (default-off flag, candidate dedup keeping cheaper evidence, deferred early-accept merge letting a split candidate compete and win with `ev=deferred_decision` `winner_stage="split"`/metrics, debug-off silence), `autocorrect_features_tests.blood` (on/off behavior of `deep_scan`/`known_weak_kept`/`verb_guard`/`ru_yo_fold`, profile persistence, hard guards unchanged), `autocorrect_contract_tests.blood` (frozen default profile/calibration tables, preset deltas, hard guard thresholds, representative regression keeps/corrections and debug-off silence), `user_fixed_tests.blood` (session user-fixed spellings across backspace, punctuation-plus-space commit, side-flick, revert, toggle, candidate picks and immediate retype after revert), `commit_consistency_tests.blood` (negative ordered gates for input policy, selection, autocorrect setting, user-fixed spellings, URL/path, word shape and `typo_guard`; rejected space commits leave no rollback receipt while candidate rows stay offer-only), `state_tests.blood`, `spatial_gate_tests.blood` (touch-noise gate and proximity grid), `tap_bias_tests.blood` (bounded per-user tap-bias estimator, raw-gate parity, saved biased correction, privacy clear and debug-only events/metrics), `spatial_noise_eval_tests.blood` (RU/EN noise sweep) | `android_e2e` `type`: `веером` + space becomes `вечером` | No e2e toggle matrix for each setting; debug Developer section exposes feature profiles/switches, no device e2e scenario yet. |
| Text/keyboard boundary parser, quote-aware word bounds and cluster editing | Blood `text/text_boundary_tests.blood` (Unicode whitespace incl. U+3000/full-width, full-width Latin case/digits, safe `prev_boundary`/`next_boundary` clamps, emoji modifier/ZWJ/flag/keycap/combining grapheme clusters), `editor/editor_boundary_tests.blood` (cluster backspace/delete-forward/cursor movement, shared word-delete and `last_word_length` rules for apostrophes, underscores, U+2010/U+2011 and graphemes), `keyboard/tests/boundary_audit_tests.blood` (clamped quote-aware `current_word_start`/bounds, quoted-word space commit previous-word span and cycling preserving quotes, including length-changing correction, side-flick contraction/identifier/cluster deletion, full-width sentence whitespace and full-width digit shape guard), `nextword/ngram_store_tests.blood` (`recent_tokens`/phrase queries split punctuation and full-width spaces instead of merging words), `layout/row_logic/row_logic_tests.blood` (`previous_word_bounds` skips Unicode whitespace) | None (pure text/editor/commit boundaries) | No device e2e for boundary edge cases; covered by Blood and CI; no settings or defaults changed. |
| Morphology/guard protection RU/EN | Blood `pkg/kb/morphology/morphology.blood` (rule/lexicon parsing, malformed/empty pack no-op, BKMS filter, RU/EN possessive/contraction/inflection/particle/hyphen/ё positives, typo negatives, same-stem typo correction allow); `pkg/kb/keyboard/tests/morphology_guard_tests.blood` (loaded pack, custom mini packs, missing-pack fallback, log `gate="morphology_guard"`), `autocorrect_recall_tests.blood` (guard-only Russian imperative `-и` rule keeps `стяни` without protecting `былии`, logged corpus includes known-paradigm negatives `предположим` and `ТЕЛЕФОНЕ`), `autocorrect_known_morph_tests.blood` (known-word paradigm keep and `morph_known_keep` gate/metric); `tools/gen_morphology_data.py --self-test` and `--verify` in CI `check` | None (pure engine guard; covered by Blood + CI data verify) | Public pack is pruned/strict-permissive only; no full morphological generator and no Q6/context LM; startup cost tracked via CI latency/bench |
| Smart space, double-space period, multiple-space punctuation | Blood `typing_tests.blood`, `editing_tests.blood` (`multiple space punctuation...`, `smart_space`), `swipe_tests.blood`, `commit_consistency_tests.blood` (disabled input fields keep plain spaces on double-space and right side-flick with `ev=double_space gate="no_words"`, word-enabled fields keep punctuation with `gate="accepted"`) | Manual keyboard check | Not in `android_e2e`; planned debug typing scenario with toggles. |
| Current-word/next-word candidates, emoji suggestions, lazy 20-candidate expansion | Blood `typing_tests.blood`, `commit_consistency_tests.blood` (candidate/space commit consistency negative gates: disabled input fields clear candidates and block picks/space, selection and autocorrect-off keep typed text with no receipt, URL/path, shape and typo gates reject space commits while row offers remain explicit), `state_tests.blood` (`common Russian prefix expands candidates to 20 on demand`), `swipe_tests.blood` (EN next-word), `editing_tests.blood`, `q6_display_tests.blood` (Q6 restored/ambiguous/negative Russian `е`/`ё` display, blocked/user-fixed/prefix/swipe consistency), `q6_display_eval_tests.blood`, `context_lm/runtime_tests.blood` (compact BKLM v1/v2/v3 score and suggestion parity against the full decoder on synthetic and committed models, prepared-context `prepare_score`/`score_prepared` parity across multiple contexts, OOV, class backoff and id-vs-string paths, allocation-free raw scoring and prepared scoring budgets, v3 Kneser-Ney/quantization math, continuation counts, class and suffix backoff, bounded OOV class prior, class-section corruption/truncation rejection and release-silent debug class fields, u16/u32 width fallback above 65,535 ids, top-64 bounded cache/union, resealed corruption/truncation rejection, compact memory accounting including predecoded `table_bytes`), `context_lm/context_lm_tests.blood` (BKLM v1/v2/v3 generation roundtrip and byte canonicality, seeded `std.Tape` header bit-flip/truncation/resealed mutation rejection, strict LEB128 varint and CRC32 property tests), `keyboard/tests/prediction_rank_tests.blood` (fused ranking caps user evidence, context beats stale pairs, direct rare continuation beats common backed-off word, odd-low diagnostic excludes user evidence), `keyboard/tests/context_model_tests.blood` (fused Q6 merge, unknown-context neutralization, user-evidence candidate stays non-odd, debug score components plus bounded `q6.phase` fields and `context_lm.merge.*` metrics, info-only and disabled-log silence), `eval/production_nextword_eval_tests.blood` (production metrics, source mix, fallback/OOV rates, personalization replay), `log_analysis/log_analysis_tests.blood` (deferred next-word strip refreshes excluded from prediction refreshes and top sets) and public-dictionary display eval | `android_e2e` `type`: deferred candidate log + vertical flick changes `прив`; candidate strip visually checked | Emoji candidate UI, lazy expansion popover, 3-slot visual check not e2e; planned debug candidate-strip snapshot/control. |
| Learned pair and user n-gram retention | Blood `pkg/kb/nextword/nextword_retention_tests.blood` (grace slots keep newest context continuations under eviction, commit-clock decay protects recent evidence and ages stale entries, denominators/sample totals stay stable after pruning and decay, decay/trim capture undo redo parity, bounded store deterministic eviction, after-bucket parity across decay/trim/forget/undo/redo and rebuild after state serialization/legacy load, oversized learned context/global state trimmed on load with aging/grace and debug-only `src=state ev=learned.trim gate="state_load"` fields); `pkg/kb/nextword/ngram_store_tests.blood` (per-locale 1-4 gram counts/denominators/probabilities, locale isolation, all-locale `forget_word_all` and pending-evidence purge preserving unrelated words, deterministic eviction with grace slots, persistence roundtrip/legacy load/oversized bound, capture undo redo across decay/eviction, merged capture undo redo restoring the pre-commit baseline across repeated captures, deferred pending evidence, deterministic suggestion scorecard); `pkg/kb/keyboard/tests/ngram_history_tests.blood` (deferred staged n-gram evidence, backspace cancellation, incognito/input-policy cancellation, autocorrect receipt cancel/redo restore, refresh-after-flush and redo no-duplicate with persisted undo/redo parity across state rebuild, merged second-capture receipt undo/redo with debug-only `src=typing ev=ngram.flush` fields and info silence, state import clearing stale receipt and refresh-staged pending evidence (`src=state ev=history.clear`, `refresh_items`) before imported n-gram store loads, blocked-word n-gram purge surviving state reload, typing, undo/redo and unblock with debug-only `src=dictionary ev=ngram.forget` fields and info silence, legacy state load clearing blocked-word n-gram evidence) | None (pure engine state) | No device e2e for learned/n-gram retention; covered by Blood and CI |
| Swipe typing RU/EN, ranking, auto-ё, revert | Blood `matcher_tests.blood`, `swipe_tests.blood`, `keyboard/tests/swipe_tests.blood` | `android_e2e` `swipe`: toggles `Свайп-набор слов`, swipes `работа`, `привет`, `мама`, `папа` | No EN swipe in e2e; trace variation and ranking/revert UI manual; planned debug toggle/language + swipe scenario. |
| Vertical flicks: candidate cycle, period punctuation cycle, previous-word cycle, trailing punctuation | Blood `typing_tests.blood` (vertical cycles), `toggle_tests.blood` (swipe-up dictionary/revert); JUnit `FlickGestureTest`, `PunctuationCycleTest` | `android_e2e` `type` vertical candidate flick; real touch duration/feel manual | Period flick, previous-word flick, swipe-up learn/forget/revert feedback not e2e; planned debug flick action buttons. |
| Spacebar swipe left/right, side-swipe delete, hold-swipe delete | Blood `swipe_tests.blood` (`swipe-left delete obeys setting...`), settings `swipeLeft`, `swipeRightToAddSpace`, `holdSwipeDelete`; instrumentation `SideSwipeAndDeadZoneTest` (space swipe left/right switches language, quick letter swipe-left deletes, hold-swipe on letter repeats deletion, slight drift still taps start key) | `android_e2e` `delete`: quick word delete and hold repeat; device feel manual | No e2e coverage for disabling `swipeLeft`/`holdSwipeDelete` in the Android canvas; planned debug toggle scenario. |
| Two-finger tap/flick (symbols, Shift, Caps Lock, dismiss) and fast-typing overlap | JUnit `TwoFingerGestureTest`, `TwoFingerTrackerTest`; instrumentation `TwoFingerOverlapTypingTest` (overlapping thumbs type both keys); engine shift state tested in Blood | Device-only multi-touch gesture; not in `android_e2e` because adb shell input cannot reliably synthesize two pointers | Planned debug gesture simulator/buttons; keep gesture feel as manual device check. |
| Slide modifiers (`slide_modifiers`) | Blood `toggle_tests.blood` (`slide from shift...`, `slide from numbers...`) | Device touch slide check | No Android/e2e coverage; planned debug control or manual checklist. |
| One-handed keyboard (`one_handed_side`, two-finger left/right dock, always on) | JUnit `TwoFingerGestureTest` horizontal dock classification; instrumentation `TwoFingerMotionTest` dock gestures | Device-only two-finger dock + visual width/side check | No e2e for side; side selector in «Вид». |
| Long-press accents/punctuation hold panel | Blood `typing_tests.blood` accent insertion; JUnit `HoldOptionsTest` merges key hint symbol first with accents (hint-only, accents-only, both, duplicates, symbols/digits/case) so EN/RU hint symbols stay long-press selectable even when `key_hints` labels are off; `HoldPanelLayoutTest` covers combined hint+accent grid counts; `accent` pick uses `insertAccent` | `android_e2e` `hold` picks `?`; long-press EN q→1/RU й→1 and RU е→5/ё manual | Letter accent/hint hold panel not e2e; planned debug hold helper. |

### Settings, panels and app shell

| Area / user-facing surface | Automated evidence (current) | Device-only / manual | Gaps and planned debug controls |
|---|---|---|---|
| Settings shell, search, cards, test input field | `android_e2e` `settings` checks home cards/menu titles and test EditText; JUnit `StringsParityTest` (EN/RU key/format parity), `SettingsSearchIndexTest` (cached index, debug-only entries, filter), `SearchMatcherTest`, `HomeReadinessTest` (current text OR persisted completion, collapse/warning, clear on readiness break), `HomeOnboardingPrefsTest` (boolean-only `home_test_typed` prefs wiring, no text key), instrumentation `HomeOnboardingPrefsDeviceTest` (SharedPrefsGateway roundtrip), `SettingsNavigatorTest` (back stack/scroll/anchor/release restore), `SettingsTelemetryTest` (`ev=variant.final.*` lines/metrics, bounded fields, silent disabled/release sink), `ThemePaletteCacheTest`; debug events `ev=variant.final.render/nav.*/home.*/ime.*` with `variant.final.*` metrics | Search filtering/highlight, onboarding 1300 ms collapse, test-input transition and actual toggling UI manual; manual device checklist in `docs/settings-frontend-architecture.md` | Only titles are asserted by device e2e; release hides debug routes/telemetry; no log files in release by `DebugLog` gate. |
| Settings tuning presets and reset | Blood `pkg/kb/keyboard/tests/tuning_tests.blood` (catalog/bounds/presets/persistence/tuner/features metadata), `autocorrect_features_tests.blood` (flag/profile on/off, persistence, logs/metrics, hard guards), FFI `app/betterkb-mobile/tests/tuning_tests.blood`, JUnit `TuningSettingsTest` (19-key catalog, defaults, Strict/Balanced/Relaxed presets, reset, detectPreset, event lines/metrics, clipboard_suggestions removed from UI/presets/catalog), `AutocorrectFeatureSettingsTest` (Blood id parity and release gate), `TuningBackendTest` (`TuningCatalog`/`TunerStatus`/feature state parsing and Engine tuning state), `TuningMathTest`, `TuningToggleGroups` wiring in `TuningSettingsTest`; debug log `ev=variant.final.tuning.*` (preset/reset timed with `duration_ms=`, editor open/close) with `variant.final.*` metrics and debug-only Developer autocorrect profile/feature/scoring-mode/variant/guard controls; docs [tuning.md](tuning.md) | Choosing presets/reset and observing toasts/state on device manual; Developer feature profile/switches/runtime scoring controls manual | No device e2e for preset/feature/runtime scoring changes; release hides Developer controls and forces balanced plus Legacy scoring; settings dump hook planned. |
| Appearance route and preview (`AppearanceController` + `PreviewController`) | JUnit `KeyboardFontsTest`, `KeyboardTextSizeTest`, `KeySurfaceStyleTest`, `KeyHintsTest`, `StripMotionSettingsTest`, `ThemePaletteCacheTest`, `SettingsPaletteTest`, `FeaturePolicyTest`, `ThemePickerModelTest`; `UiDialogs.showThemes` (debug toolbar tap launches single `APPEARANCE` route, long-press cycle via `ThemeCycle`); quick action Themes opens `ThemePickerPanel` in `PanelMode.THEMES`; instrumentation `MagicQuickActionsTest` covers open/close/apply and `AppearanceStripMotionTest` (advanced appearance sliders present with defaults, live value changes update preview `KeyboardView` and persist in `betterkb_ui`, reset restores defaults); `android_e2e` `actions` verifies picker open/apply/close via debug events | Live typing preview, theme cards/horizontal scroll, font/size/text size/keys changes, fullscreen preview theme stepping and back-to-keyboard manual; advanced strip sliders extremes/reset and live preview typing manual | Real `KeyboardView` embedded in preview; visual/device pass is manual after CI. |
| Advanced appearance strip motion (`strip_anim_duration_ms`, `strip_anim_slide_dp`, `strip_anim_ease_pct`) | JUnit `StripMotionSettingsTest` (defaults 200 ms/6 dp/65%, bounds 60–400/0–12/0–100, clamp/normalize, fake `PrefsGateway` load/save), `StripTransition`/`StripEasing` tests in `CandidateStripVisibilityTest`/`StripEasingTest` (eased interpolation, interruption continuity, live configure, slide bound, zero slide), instrumentation `AppearanceStripMotionTest` (sliders present/current values shown/live update/preview keyboard/persistence/reset); debug log `variant.final.appearance.strip_motion` + `betterkb.state ev=strip.motion.change`, `betterkb.ui ev=strip.transition` | Slider extremes and live feel on Redmi (200 ms/6 dp/65% defaults, duration 60/400 ms, slide 0/12 dp, easing 0/100%, reset, preview typing) manual | Visual smoothness and platform IME window resize remain device-only; no local/device run in CI (instrumentation compiles in `android` job, runs in manual `android-e2e`). |
| `language`, `phonetic` | Blood engine language switch and phonetic layout tests; C ABI `engine_tests.blood` switches language | Settings UI toggle manual | No e2e UI switch; planned debug language/phonetic controls. |
| `keyboard_size` (`XXS..XXL`) | JUnit `KeyboardSizeTest`, `KeyboardGeometryTest`; `android_e2e` self-test covers size-factor geometry and `keyboard_size_factor()` reads prefs | Visual size check on phone | No device visual regression; planned debug size selector. |
| Appearance: `keyboard_font`, `key_text_size`, `icon_style`, `keyboard_size`, `theme`, `transparent_keys`, `key_hints` | JUnit `KeyboardFontsTest` (default Manrope, fallback for removed or unknown keys, 10 selectable Latin+Cyrillic entries), `ThemeRolesTest`, `KeyboardTextSizeTest`, `KeySurfaceStyleTest`, `KeyLabelLayoutTest`, `KeyHintsTest`, `ThemeCycleTest` (next/ wrap/missing/invalid entries), `ThemePickerModelTest` (ordering, System last, selection, night resolution, preview palette); Blood `themes.blood` (fixture themes Fresh/AMOLED/Graphite with no asset paths, removed keys fallback to `fresh`, chameleon fixture entries), `fonts.blood` (12 open files, SFNT magic, selectable/default fallback) | `android_e2e` `actions`: Themes quick action opens in-place picker and applies/closes via debug events; live typing/swipe/size/transparent/key-hints visual check manual | Screen layout on small displays/emulator screenshots manual |
| `boxed_keys`, `space_label` | JUnit `ThemeRolesTest` (`boxedSettingForcesKeycaps...`, `boxedSettingAddsKeycapOutlineForSolidAndGradient`, `boxedOutlineStaysVisibleOnSolidKeycapFills`) asserts boxed on/off toggles caps and the 1dp keycap outline for solid/gradient with visible outline contrast; `KeySurfaceStyleTest` verifies `transparent_keys` hides boxed/native caps and outlines while off restores them; `KeyPainter` draws the same outline on caps/preview, `ThemeRoles` preserves native OUTLINE/ZE_CLASSIC outline once | Visual boxed keys on Fresh/Graphite/AMOLED and space label manual | Gap: no direct test for space label modes; visual on/off still device-checked. |
| `transparent_keys` (default off; Settings → Appearance chip) | JUnit `KeySurfaceStyleTest`: transparent suppresses cap fill/shadow/1dp outline for letter, shift, backspace, numbers, action, enter and space keys; boxed/native outline override; pressed keys still get `PRESSED_HIGHLIGHT` + pressed label palette; off preserves current cap/pressed/on-surface branches; `KeyHintsTest` covers hint toggle policy; `KeyboardView`/`AppearanceController` load and persist `betterkb_ui` and log `ev=variant.final.key.transparent`; pure `KeyPainter` uses on-surface palette and skips cap draws while keeping hover/accent panels | Visual on Fresh/Graphite/AMOLED + gradient theme: RU/EN/symbols/numbers, pressed/tap highlight, hover preview, accent popup, space label, all text size modes XXS..XXL, boxed on/off interaction, transparent off restores native/boxed look | Device visual check still manual; JUnit covers policy only, not Canvas output. |
| `key_hints` (default on; Settings → Appearance chip; labels only) | JUnit `KeyHintsTest` (default true, normalization, `shouldDraw` enabled/off/empty), `KeyLabelLayoutTest` (hint size bounds across modes/sizes, non-overlap with main label ink, inside padded key), `HoldOptionsTest` (hint symbol long-press option merge for EN/RU, hint-only keys, duplicates, accents preserved); `KeyPainter.drawLabel` skips hint text when off while `KeyboardTouchRouter`/`Accents` keep long-press hint symbols; debug log `ev=key_hints.change/reload` | Visual RU/EN standard/phonetic/symbols/numbers, shift on/off, adaptive/small/large/xlarge/XXS..XXL, transparent + boxed interaction, hints hidden on too-small/overlapping keys, long-press EN q→1 and RU й→1/е→5/ё still works with hints off | Device visual and long-press feel manual. |
| `key_text_size` (`adaptive`/`small`/`large`/`xlarge`) | JUnit `KeyboardTextSizeTest`: adaptive parity with 24dp/50%-height letter formula, fixed-mode ordering across letters/punctuation/space/action/default/hints/accent, XXS..XXL height clamping, width/height clamp bounds, unknown-value normalization; `KeyLabelLayoutTest` asserts stable shared baseline per typographic class (lowercase x-height reference `x`, uppercase cap-height `H`, digit `0`; ink-centered punctuation/symbols/multi-char) so all lowercase letters including ascenders/descenders (`g/p/q/y`, `б/й`, `р/у/д/ц/щ`) keep one baseline, horizontal ink centering, digit/symbol/space/action policy, hint size bounds and non-overlap; `KeyboardCanvas.centerOffset` cache keys typeface+size+fakeBold; `KeyboardView`/`AppearanceController` load and persist `betterkb_ui`; debug log `variant.final.key.text_size`/metrics in debug builds | Visual label fit/alignment on device across RU/EN, all layouts/symbols/numbers/number pad, lowercase/uppercase/shift, same-row ascenders/descenders (`йцукенгшщзх`, `qwertyuiop`/`asdfghjkl`/`zxcvbnm`, `б/й/р/у/д/ц/щ`), space/action labels, hover preview and accent popup, adaptive/small/large/xlarge at XXS..XXL, transparent/boxed/AMOLED/light, hints not overlapping | Device visual check still manual; JUnit covers pure geometry only, not Android Paint measurement. |
| Magic key quick-actions menu and order (`QuickActionsPrefs`) | JUnit `QuickActionsPrefsTest` (default five, Snippets opt-in known/ordered), `QuickActionsLayoutTest` (icon and label centered inside cards with padding across 1..6 actions and densities, card grid inside content width; labels ellipsized horizontally), `QuickActionsModelTest` (snippets hidden/restored), `ThemePickerModelTest`; instrumentation `MagicQuickActionsTest` (Themes opens picker without cycling, Close returns to letters, card tap applies and closes; magic slide to Editor opens inline panel); `android_e2e` `actions`: checks `Буфер обмена`, `Редактор`, `Лаунчер`, `Темы`, `Настройки`, opens Themes, verifies the picker and applies/closes via debug events | Long-press/gesture-to-item selection, Snippets panel on device, and visual icon/label centering across action counts and themes manual | Device pass still manual after CI compile; planned debug action invoker. |
| Candidate strip collapse and animation | JUnit `CandidateStripVisibilityTest` (visibility matrix for letters/emoji/clipboard/editor and feedback/candidates/context-fix, 30dp height math without changing key scale, eased show/hide math, fast show→hide continuity, same-frame show/hide collapse, live configure preserving drawn value, bounded slide), `StripEasingTest` (bounded/monotonic ease-out, 0% linear, progress clamp), `KeyboardGeometryTest`; instrumentation `UiFeedbackPanelsTest` (empty text 0 strip, strip growth equals 30dp height delta, height restored on clear, clipboard/editor collapse while emoji search keeps strip) | Real IME window height/insets in third-party apps; manual Redmi checklist below (empty→non-empty→empty candidates, fast typing, interruption, clipboard/editor/emoji transitions, theme switching, slider extremes/reset, feedback, rotation/resize) | Platform IME window resize is immediate, not per-frame animated; hardware IME host resize check manual. |
| Editor panel: inline cursor, selection, cut/copy/paste, undo/redo | Blood `editor_tests.blood`, `editing_tests.blood` deferred burst/paste/undo, C ABI tests; JUnit `EditorPanelLayoutTest` (unchanged 12-action set and groups, header/close/row/button bounds across panel heights, non-overlap and hit-testing, icon/label centering); instrumentation `UiFeedbackPanelsTest` (select all, copy, paste, Close returns letters) and `MagicQuickActionsTest` (magic slide to Editor opens inline panel); debug-only logs `ev=editor.action`/`ev=editor.close`; debug action `Editor panel` | Device touch/visual pass for all 12 actions, cursor haptics and system clipboard paste manual | Modal `EditorDialog` path removed; no dedicated Maestro editor flow yet. |
| Clipboard panel/history, pin, system clipboard paste | Blood `clipboard_tests.blood` (pin, expiry, `clear_unpinned`), `editing_tests.blood`, `json_tests.blood` pin export + clear unpinned; JUnit `ClipboardPanelStateTest` (touch/title/pin policy, footer hint height and list bottom exclusion, hint center in footer, 8dp text gap before Pin, ellipsis truncation including long text), `SnippetsModelTest` (pinned-only filter/dedupe/title bounds); instrumentation manual/device | Device system clipboard + panel gestures manual (`android_e2e` checks menu label only); footer hint not overlapping cards and ellipsized text before Pin visual check manual; Snippets panel tap/scroll/close manual | Clipboard and Snippets panel UI gestures/system paste not e2e; planned debug clipboard fixture/inspector. |
| Dictionary view/add/remove/block/unblock/export/import | Blood `editing_tests.blood` blocking/user words, `state_tests.blood` learned removal, `json_tests.blood` learned listing; C ABI controls | Dictionary dialogs and file import picker manual; `settings` e2e only sees `Словарь` title | File export/import and dialogs not e2e; planned debug dictionary action + export/import fixture. |
| User-provided local frequency list import (`PRIVATE_PACK`) | Blood `pkg/kb/keyboard/tests/user_pack_tests.blood` (per-language `ru_frequency.user.txt`/`en_frequency.user.txt` priority over public, user-word retention across language switches, removal restoring public, `LoadTimings.dict_source`, debug `source="user"` and debug-off silence); JUnit `PrivateFrequencyPackTest` (valid RU/EN with BOM/CRLF/comments/tabs, wrong-language and line-numbered format errors, ZIP/BKD rejection, invalid UTF-8/NUL, empty/no-words, stream size bound and read errors, store install/read/replace/remove/restore, corrupt metadata, no overlap with public manifest files); JUnit `StringsParityTest` covers RU/EN copy; debug event schema `ev=variant.final.private_pack.pick|import|apply|remove` with `gate=`, `lang=`, `result=`, `reason=`, `bytes=`, `words=`, `line=`, `sha256=`, `duration_ms=` and no filename/content (Android logging gated by `DebugLog`) | Manual device check with system picker: valid RU and EN lists, wrong-language file, malformed line, `.zip`/ZIP archive, BKD binary pack, >8 MB file, replace, remove restoring built-in dictionary, reload failure rollback (hard to trigger), debug private profile disabled | No device/emulator e2e for Android SAF picker and engine reload on device; covered by JUnit/Blood plus release manual QA. `Engine.reloadData()` fallback path (new engine open/import failure) needs a fault-injection seam or instrumentation test. |
| Launcher dialog: add/remove/limit, launch pinned app | Blood `launcher.blood` limits/order tests; `android_e2e` `launcher` only asserts app launcher resolves to `.SettingsActivity` | Opening a real app from launcher is device-only; Settings launcher entry manual | Pinned-app launch and dialog UI not e2e; planned debug launcher list/open check. |
| Extensions registry/slots/toggle | Blood `extensions.blood`, `editing_tests.blood` toggle | No dedicated UI screen for extension management | Gap: extension UI beyond quick actions/numbers is limited; note planned debug slot view. |
| Dictionary suggestions / context-fix chip | Blood `editing_tests.blood` context recheck + accept via C ABI | Device acceptance chip visual check manual | Not in `android_e2e`; planned debug context-fix button. |
| Sound, vibration, volume, haptic ticks and duration | JUnit `HapticSettingsTest` duration clamp; `KeyboardFeedback` reads preferences and haptic setting | Device-only audio/vibration/haptic feel (`sound`, `vibrate`, `sound_volume`, haptic ticks setting, `haptic_duration_ms`) | No automated feedback assertion; planned debug value readout. |
| Accessibility summary, key/candidate announces | No JUnit/e2e coverage | Device TalkBack/touch-exploration check only | Gap; planned debug accessibility summary readout. |
| Real IME service, settings/IME activation, other-app input, window chrome, system bars | Blood engine/C ABI tests, JUnit `EngineDeltaTest`; `android_e2e` `ime` on arm64 device/emulator: list/enable/set default, show IME window, geometry, type `привет`, no crash, process alive | Real app launch and IME behavior across third-party apps device-only; TinyDroid skips (`ime` unsupported) | No automated run in this docs/runner change; use `phone_e2e.py` for a real device; planned debug IME status/launch helpers. |
| Release APK vs debug-only `DebugActivity` | Maestro `android-e2e.yml` builds and tests the debug APK; `ci.yml` builds both debug and release APKs | Install/launch release APK and onboarding/settings manual | Release UI flows beyond build/JUnit remain manual; `DebugActivity` stays debug-only. |
| Public data staging and APK assets | Blood `pkg/kb/keyboard/tests/public_data_tests.blood` (tab frequency parsing, optional-table fallback, public Q6 compact load with bounded allocations, width/cost format checks, retained-memory budgets); `pkg/kb/dictionary/pack_tests.blood` (BKD1 roundtrip parity, BKD2 parity against BKD1 and text across generated seeds, compressed id codec empty/single/127/128/129/257/300-id blocks and random access, 6-bit and `u8` code decode, seeded `std.Tape` mutation/property tests for BKD2 id/code codecs and pack checksum/truncation/resealed structural rejection, loader BKD2-then-BKD1 preference with text fallback, compact and explicit 8/12-byte metadata layouts, prefix and explicit eligible-id sections, non-prefix eligible and skipped lines, zero weights, corruption/truncation/resealed malformed sections including middle-payload corruption, public pack parity over every entry, user frequency/spelling overlay); `pkg/kb/keyboard/tests/dict_load_logs_tests.blood` (pack load/load success fields and debug-only release silence); `pkg/kb/context_lm/runtime_tests.blood` (public v1/v2/v3 compact parity); JUnit `EngineDataTest`, `EngineDataStagingTest`, `StagedAssetsTest`, `EngineStateFileTest`; instrumentation `EngineLifecycleTest` (deferred Q6 on open and explicit `ensureQ6`, lazy language/trim reload) and `MemoryBenchTest` (post-settle Q6 memory and trim); CI APK asset check sees required public/license files including `assets/data/engine_manifest.tsv` and rejects non-public assets in debug and release APKs | Phone: public debug/release typing, swipe, prediction, emoji, morphology, themes, Q6; first-launch/update extraction and language/Q6 toggle smoke | Public CI never has private data; local comparison uses the debug external data profile; release stays quiet |
| Lazy data staging and incremental updates | JUnit `EngineDataStagingTest` (manifest groups `core`/`morphology`/`dict_*`/`q6_*`/`emoji`, startup base groups defer Q6 to `startup_q6`, Q6 copied on enable/language switch, lazy emoji, per-file hash/size skip on update, stale file removal, corrupt state/partial file/temp recovery, bounded debug log/metric fields), `EngineDataTest` (generated manifest equals staged files/groups/sizes), `EngineStateFileTest` (state hints), `DataProfileTest` (private skips public staging, release public) | Phone/Waydroid: first launch vs update timing and data directory contents, toggle `context_model`, switch RU/EN, open emoji search, inspect debug `ev=data.stage`/`ev=data.stage_failed` and metrics `data.stage.*` | Device measurements are manual after merge; no local device run in CI |
| Debug data profile switch (`public`/`private` local) | JUnit `DataProfileTest` (release forced public ignores pref/intent/env; debug defaults public; pref/intent/env resolution; missing dir and incomplete dir fallback; older alias); `EngineHolder` reload/fallback logs `ev=profile.resolve`/`ev=profile.switch` with `profile=`, `source=`, `fallback=`, `reason=`; debug badge and debug-only Developer section in `SettingsActivity` (`BuildConfig.DEBUG`) | Debug device or emulator: `adb push` a local data folder, toggle Public/Private in Developer section or `adb shell am start ... --es data_profile private`, compare prediction/autocorrect/swipe/morphology/themes/Q6, verify missing-folder fallback badge | No device run in CI; release profile UI/overrides absent by compile-time debug gating; private data never in git/APK |
| Licenses/About screen | Settings → About → Licenses and data; JUnit `StagedAssetsTest` asserts every `data/licenses/**`, public/Q6 manifests, Tatoeba attribution and morphology license is in `LicenseCatalog` and staged under `assets/licenses/` | Device scroll/select check on phone | Visual layout/readability on small screen manual |

### Stable features vs debug-only experiments

The main Settings screen no longer has a "Feature flags" category. Stable
features are normal controls or always-on defaults; only the competing emoji
search experiments remain in debug UI. Release builds ignore persisted
experimental flags through `FeaturePolicy` (`BuildConfig.DEBUG == false`).

| Feature / compatibility key | Release behavior | Debug behavior / toggle | User-facing setting | Tests/docs |
|---|---|---|---|---|
| `slide_modifiers` | normal setting, default ON | debug checkbox in DebugActivity | Жесты → Слайд с Shift или ?123 | Blood `toggle_tests`; `docs/android.md` |
| `clipboard_suggestions` (compatibility key) | retained in persisted settings state, no UI toggle and no runtime consumer | removed from Settings, Tuning catalog and presets | none | JUnit `TuningSettingsTest` asserts it is not exposed; Blood settings key-parity test keeps state compatibility |
| `flag_clipboard_pro` (compatibility key) | always-on stable behavior (pin/expiry/timestamps/swipe clear keeps pinned); persisted flag ignored in Java | no debug toggle; debug settings/panel controls | none (clipboard panel is product UI) | Blood `editing_tests` expiry/pin always-on, `clipboard_tests`, `json_tests`, JUnit `ClipboardPanelStateTest`; e2e `clipboard.yaml` |
| `flag_candidate_popover` (compatibility key) | always-on long-press popover | no debug toggle; debug action `Popover` | none (candidate long-press) | Blood `state_tests` 20-candidate expansion; Java `CandidatePopoverDialog`/`KeyboardTouchRouter`; e2e `candidates_popover.yaml` |
| `flag_one_handed` (compatibility key) | always-on two-finger dock; side selector visible | debug side buttons in DebugActivity | Вид → Сторона клавиатуры одной рукой (`off/left/right`) | JUnit `TwoFingerGestureTest`, instrumentation `TwoFingerMotionTest`; e2e `quick_actions_settings.yaml` |
| `flag_incognito` (compatibility key) | normal checkbox + learned words manager always available | debug setting checkbox `Incognito` | Набор → Инкогнито | Blood `state_tests`/`engine_tests`/`json_tests`; `docs/android.md` |
| `flag_emoji_search_split` | ignored; release ships row search winner | DebugActivity experiment toggle (compared with row) | none | JUnit `FeaturePolicyTest` (release ignores persisted flags, debug compares); e2e `emoji_panels.yaml` |
| `flag_emoji_search_row` | always-on release winner (`FeaturePolicy.RELEASE_EMOJI_SEARCH_MODE = row`) | DebugActivity experiment toggle; both off => categories only | none | JUnit `FeaturePolicyTest`; Blood emoji search/model tests; e2e `emoji_panels.yaml` |
| `flag_haptic_ticks` (compatibility key reused) | normal setting, default OFF | debug reset defaults clears it | Звук → Тактильные тики + длительность (`haptic_duration_ms`) | JUnit `HapticSettingsTest`, `KeyboardFeedback` reads setting; `docs/android.md` |
| Engine autocorrect features (`deep_scan`, `known_weak_kept`, `verb_guard`, `ru_yo_fold`) and profiles (`legacy`/`safe`/`balanced`) | default `balanced`, release ignores imported overrides | Developer section: profile segment and four switches | none (engine/tuning debug profile, not a user setting) | Blood `autocorrect_features_tests`, `autocorrect_contract_tests`, `tuning_tests`; FFI `tuning_tests`; JUnit `TuningBackendTest`, `AutocorrectFeatureSettingsTest`, `FeaturePolicyTest`; `docs/tuning.md` |
| Runtime autocorrect scoring mode/variant and safety guard (`legacy`/`unified`, `default`/`evshort2`, guard presets) | default `legacy`/`default`/`off`, release ignores imported overrides and resets | Developer section: scoring mode, unified variant and safety guard segments | none (debug runtime opt-in, not a user setting) | Blood `autocorrect_runtime_tests`, `autocorrect_scoring_tests`, `autocorrect_safety_guard_tests`; FFI `autocorrect_runtime_tests`; JUnit `AutocorrectRuntimeSettingsTest`, `TuningBackendTest`, `FeaturePolicyTest`; debug event `ev=runtime_config`; `docs/tuning.md` |

### Settings keys quick reference

| Setting key | UI location / default | Evidence |
|---|---|---|
| `language` | Языки; `ru` | Blood language switch/CLI tests, C ABI; no UI e2e. |
| `phonetic` | Языки; off | Blood `ru_phonetic` layout test; no UI e2e. |
| `keyboard_size` | Настройка вида; `M` | JUnit `KeyboardSizeTest`, `KeyboardGeometryTest`; e2e self-test. |
| `space_label` | Вид; `layout` | Code only; visual manual, gap. |
| `boxed_keys` | Вид; off | JUnit `ThemeRolesTest` boxed caps + outline for solid/gradient + contrast; `KeySurfaceStyleTest` transparent override/restore; `KeyPainter` outline path; visual manual. |
| `transparent_keys` | Вид and Настройка вида (key appearance chips); off | JUnit `KeySurfaceStyleTest` all key kinds suppress fill/shadow/outline, pressed highlight/palette, boxed/native override, off parity; Settings checkbox and Appearance chip persist `betterkb_ui`; debug log `transparent_keys.change/reload`; visual manual Fresh/Graphite/AMOLED/gradient. |
| `key_hints` | Вид and Настройка вида (key appearance chips); on (labels only) | JUnit `KeyHintsTest` default/normalize/shouldDraw, `KeyLabelLayoutTest` hint bounds/non-overlap, `HoldOptionsTest` long-press hint+accent merge EN/RU; Settings checkbox and Appearance chip persist `betterkb_ui`; debug log `key_hints.change/reload`; visual manual RU/EN/symbols/shift/size modes and long-press symbols with hints off. |
| `key_text_size` | Вид and Настройка вида; `adaptive` | JUnit `KeyboardTextSizeTest` parity/scaling/clamping/normalization; `KeyLabelLayoutTest` stable shared class baseline (lowercase/uppercase/digit references, ink-centered symbols/multi-char) + hint fit/collision; Settings `ListPreference` and Appearance chips save/load; visual same-row baseline/fit and hint overlap manual. |
| `keyboard_font` | Настройка вида; `Manrope-Medium.ttf` | JUnit `KeyboardFontsTest`; visual manual, gap. |
| `one_handed_side` | Вид; `off`; two-finger dock always available | Java/KeyboardView; JUnit dock classification; Maestro side control. |
| `theme` | Настройка вида; `fresh` | Blood `themes.blood` (fixture theme catalog, removed-key fallback to `fresh`), JUnit `ThemeRolesTest`, e2e `actions` opens Appearance. |
| `icon_style` | Настройка вида; `outline` | JUnit icon style checks; release/debug both persist `outline`/`filled`; visual manual. |
| `strip_anim_duration_ms` | Настройка вида → Продвинутые настройки вида; `200` ms (60–400, step 10) | JUnit `StripMotionSettingsTest` clamp/normalize/persist; instrumentation `AppearanceStripMotionTest`; visual feel manual. |
| `strip_anim_slide_dp` | Настройка вида → Продвинутые настройки вида; `6` dp (0–12, step 1) | JUnit `StripMotionSettingsTest`/`CandidateStripVisibilityTest` slide bound; instrumentation `AppearanceStripMotionTest`; visual feel manual. |
| `strip_anim_ease_pct` | Настройка вида → Продвинутые настройки вида; `65`% (0–100, step 5) | JUnit `StripMotionSettingsTest`/`StripEasingTest`; instrumentation `AppearanceStripMotionTest`; visual feel manual. |
| `swipe_typing` | Жесты; on | Blood swipe tests; e2e `swipe` toggles on/off via settings UI. |
| `swipeLeft` | Жесты; on | Blood `swipe_tests` toggle; e2e `delete` default path only. |
| `swipeRightToAddSpace` | Жесты; on | Engine swipe/space tests; no dedicated toggle e2e. |
| `holdSwipeDelete` | Жесты; on | Code + e2e `delete` hold repeat; no toggle-off e2e. |
| `record_gestures` | Жесты; off | Engine `gestures.blood`/`dictionary_ops.blood`; no UI e2e. |
| `slide_modifiers` | Жесты; on | Blood `toggle_tests` slide modifiers; device-only UI. |
| `autoCapsBox` | Набор; on | Blood `typing_tests`, `json_tests`; C ABI toggle; no UI e2e. |
| `next_word_predictions` | Набор; on | Blood `typing_tests` (`next_word_predictions=false` branch), swipe/next-word tests; no UI e2e. |
| `emoji_suggestions` | Набор; on | Blood `state_tests` disables emoji suggestions, typing emoji test; no UI e2e. |
| `auto_yo` | Набор; on | Blood `swipe_ranking` auto-yo behavior + settings test; no UI e2e. |
| `typo_guard` | Набор; on | Blood `learn_guard` + typing guard tests; no UI e2e. |
| `auto_learn` | Набор; on | Blood learning/incognito tests; no UI e2e. |
| `auto_correct` | Набор; on | Blood `editing_tests` toggle; e2e autocorrect default only. |
| `autocorrect_after_punctuation` | Набор; off | Blood `editing_tests` gating; no UI e2e. |
| `doubleSpaceTapAddsPunctuation` | Набор; on | Blood `typing_tests`/`editing_tests` (double-space, disable branch); no UI e2e. |
| `multipleSpaceTapAddsPunctuation` | Набор; on | Blood `editing_tests` multiple-space punctuation tests; no UI e2e. |
| `smart_space` | Набор; on | Blood `typing_tests`/`editing_tests` smart-space toggle; no UI e2e. |
| `backspace_undo_autocorrection` | Набор; off | Blood `editing_tests` backspace undo; no UI e2e. |
| `incognito` | Набор; off | Blood `state_tests`/`engine_tests`; debug checkbox + toast manual. |
| `clipboard_suggestions` | compatibility key only; no UI location | Blood settings state/default tests; JUnit `TuningSettingsTest` asserts no UI toggle/preset/catalog entry. |
| Dictionary actions (`open_dictionary`, `dictionary_add/remove/block/unblock`) | Словарь | Blood dictionary/blocking/removal tests; e2e `settings` checks category title only. |
| `sound`, `vibrate`, `sound_volume` | Звук; true/true/60 | Java `KeyboardFeedback` prefs; device-only audio/vibration, gap. |
| `flag_haptic_ticks` (normal UI key `haptic_ticks`) | Звук → Тактильные тики; off | JUnit `HapticSettingsTest`; device haptic feel manual. |
| `haptic_duration_ms` | Звук (когда тики включены); `HapticSettings.DEFAULT_DURATION_MS` | JUnit `HapticSettingsTest` clamp; device haptic feel manual. |
| Quick actions order | Быстрые действия (`QuickActionsPrefs`) | JUnit `QuickActionsPrefsTest`, `ThemePickerModelTest`; instrumentation `MagicQuickActionsTest`; e2e `actions` checks Themes opens the in-place picker, Close, and apply via debug events. |

## Evaluation scorecards, golden snapshots and noise sweeps

The `pkg/kb/eval` modules own the local evaluation data and reporting. Local
test fixtures are authored in this repo or synthesised from the repo's own
synthetic corpus (`fixtures/mini/`) and public frequency dictionaries/layouts
(`data/public/ru_frequency.txt`, `data/public/en_frequency.txt`, RU/EN
layouts). Dev/golden/noise/spatial modules load `fixtures/mini/`; the rank-band
held-out split and swipe replay tests load `data/public/`. The separate
report-only external suite in `pkg/kb/eval/fixtures/external/` adds licensed
RuSpellGold derived word pairs (Apache-2.0) and a Tatoeba held-out sample
(CC BY 2.0 FR) with manifest hashes and notices. No gesture traces, touch data
or non-permissive fixtures are copied.

| Module | Responsibility |
|---|---|
| `autocorrect_corpus.blood`, `autocorrect_scorecard.blood` | Dev RU/EN corpus (curated, logged and synthetic slips, phrase/quote families) and outcome scorecard. |
| `heldout_corpus.blood` | Held-out RU/EN split from a higher dictionary rank band with separate mutation strides and generated OOV negatives; also parses `pkg/kb/eval/fixtures/replay_traces.tsv`. |
| `swipe_corpus.blood`, `swipe_scorecard.blood` | Synthetic swipe traces and top-1/top-3/rank/beam scoring over both languages. |
| `spatial_noise_eval.blood`, `noise_sweep.blood` | Deterministic touch-noise levels (0/0.13/0.22/0.31/0.60 key spacing), autocorrect gate cells (gate on/off) and candidate-prefix presence probes over production `tap_key_at`/`refresh_candidates`. |
| `tap_bias_eval.blood` | Deterministic per-user tap-bias experiment: authored training words with rotating 0.13 noise and fixed `(0.25, 0.0)` bias train the bounded aggregate; 0.31/0.55/0.60 sweeps compare raw and bias-calibrated spatial gate decisions on curated and `data/public` held-out cases. |
| `tap_geometry_eval.blood` | Deterministic opt-in per-key-label tap geometry experiment: authored training words with row-derived or asymmetric per-label bias and rotating 0.13 noise train the bounded per-key bias/scatter model; paired sweeps across broader noise levels, dev/validation split, unified/pool modes, and `data/public` held-out cases compare opt-in cold geometry (legacy aggregate-bias fallback) against adapted per-key geometry. |
| `nextword_eval.blood` | Learned next-word ranking scorecard over authored RU/EN pairs. |
| `production_nextword_eval.blood` | Full production next-word pipeline metrics, source mix, fallback/OOV rates and authored personalization replay. |
| `unified_scorecard.blood` | One-page text table and `betterkb.eval.unified.v1` JSON with per-language/per-family pass and protection rates. |
| `autocorrect_feedback_eval.blood` | Report-only deterministic correction-feedback replay over `feedback_replay.tsv` for revert suppression, accepted boost, incognito/no-learning write isolation, decay/LRU bounds and empty-feedback parity in legacy and unified modes (`autocorrect_feedback_eval key=value`). |
| `noise_habits_eval.blood` | Report-only deterministic synthetic replay for opt-in adaptive tap noise habits: noisy gate tightening, low-noise/protected-negative safety, privacy and reset clearing, bounds/decay, history rollback and debug-only silence (`noise_habits_eval key=value`). |
| `hard_negative_attr.blood` | Counts-only dev/val hard-negative false-correction attribution over captured debug decision/scoring/calibration fields; fixed feature buckets and category scopes with no raw word text and test-split exclusion. |
| `autocorrect_safety_guard.blood` | Default-off opt-in OOV safety guard presets for legacy and unified acceptance margins and rival gaps; bounded logs/metrics, terminal reject keep reason and release silence; CI report-only preset experiment. |
| `autolearn_tests.blood` | Deterministic bounded opt-in user auto-learn store tests: default-off legacy parity, repeated evidence/acceptance promotion, decay/LRU caps and stale expiry logging, privacy/block/forget/reset clearing, repeated undo/redo rollback, non-resurrection after block/forget/clear/manual-add/import, no-learning and disabled-setting history isolation, state roundtrip keeping manual and learned words distinct, blocked state-load purge, and debug-only logs/metrics. |
| `timing.blood` | In-process `kb.keyboard.load`/`load_lazy` cold-first/warm-median samples, clearly labelled as load approximations, not IME-window or device numbers. |
| `golden.blood`, `golden_snapshots.blood` | Snapshot builders for autocorrect, candidate rows, swipe top-3, next-word and spatial gate outputs over `fixtures/mini/`, plus check/update plumbing. |

Fixtures live in `pkg/kb/eval/fixtures/`:

- `golden_autocorrect.txt`, `golden_candidates.txt`, `golden_swipe.txt`,
  `golden_nextword.txt`, `golden_spatial_gate.txt` pin production outputs over
  fixed local inputs. `golden_check` only reads in check mode; CI runs the
  check-only test. Refresh them explicitly from a built CLI with
  `./build/betterkb eval golden --update` and review the diff; never update
  fixtures from CI.
- `replay_traces.tsv` is the held-out swipe replay manifest
  (`id`, `lang`, `word`, `variant`, `seed`, `expected`); tests regenerate the
  same synthetic traces through `swipe_trace_for` and replay production decode
  and ranking.
- `feedback_replay.tsv` is the local correction-feedback replay manifest
  (`id`, `lang`, `scenario`, `typed`, `candidate`); scenarios cover revert,
  accept, incognito/no-learning, bounds and empty-feedback parity. Tests
  replay it through real keyboard APIs for both legacy and unified modes.
- `external/` holds the report-only external fixtures: `ru_spelling.tsv`
  (442 RuSpellGold derived pairs), `tatoeba_ru_heldout.tsv` and
  `tatoeba_en_heldout.tsv` (500 held-out sentences each with per-row author
  attribution), `protected_negatives_ru.tsv`/`protected_negatives_en.tsv`
  (425/417), expanded `context_typo_ru_v2.tsv`/`context_typo_en_v2.tsv`
  (3,760/3,901) and expanded `hard_negatives_ru.tsv`/`hard_negatives_en.tsv`
  (940/940, including `distractor`/`injected` categories), plus `manifest.json`,
  `NOTICE.md` and license texts. Tests check manifest hashes/sizes and license
  allowlist, verify every Tatoeba row matches the held-out hash split, check
  parser skip counts, expanded fixture coverage and deterministic split
  metadata, and assert deterministic bootstrap output fields. No external
  fixture sets a quality floor; CI only runs the report.

The synthetic fixture corpus lives in `fixtures/mini/` (see
`fixtures/mini/README.md` and `fixtures/mini/manifest.json`). It is authored
MIT data with controlled counts, tiny model/archive binaries, emoji and table
fixtures; tests refer to it by relative path and CI never requires the optional
private profile directory.

Commands (from the repository root):

```bash
blood test                              # includes pkg/kb/eval/*_tests.blood
./build/betterkb eval report            # unified one-page RU/EN scorecard
./build/betterkb eval report --json     # same rows as JSON
./build/betterkb eval golden            # check fixtures, exit 1 on mismatch
./build/betterkb eval golden --update   # explicit local fixture refresh
./build/betterkb eval timing            # in-process load timing approximation
./build/betterkb eval external          # report-only external fixtures + CIs
```

Regression checks in Blood:

- `heldout_corpus_tests.blood` asserts held-out determinism, target/OOV
  disjointness from the dev corpus, replay trace determinism through
  production swipe, and autocorrect accurate/preserve floors.
- `noise_sweep_tests.blood` asserts gate behavior against the 0.35 threshold
  (agrees with gate-off through 0.31 and blocks at 0.60), deterministic cells
  and candidate presence at every level for RU and EN.
- `tap_bias_eval_tests.blood` checks the synthetic bias calibration: active
  bounded bias estimate, identical decisions at 0.31, non-regressing recall
  with no extra false corrections at 0.55, and full block at 0.60, plus the
  `data/public` held-out recall/preserve guard. `pkg/kb/keyboard/tests/tap_bias_tests.blood`
  pins estimator bounds, raw-gate parity for inactive and zero bias, a saved
  biased correction, privacy clearing and debug-only observability.
- `tap_geometry_eval_tests.blood` checks the opt-in per-key-label geometry
  estimator: active row-biased estimates with unit scatter on cold noise,
  paired sweeps that never regress recall or protected negatives versus cold
  fallback including the 0.60 high-noise RU guard, the broader noise ladder,
  dev/validation split, asymmetric mixed-axis bias, legacy/unified and pool
  mode pairs, and the `data/public` held-out public/protected guard.
  `pkg/kb/keyboard/tests/tap_geometry_tests.blood` pins estimator bounds
  (outlier, window halving, bias clamp, scatter cap, label cap),
  baseline-scatter gate envelope fallback, byte-identical cold gate/key-cost
  parity, per-key gate and cost application, layout/mode/language/trim/state
  load resets, incognito/non-learning silence and debug-only observe/apply/
  clear logs and metrics.
- `noise_habits_eval_tests.blood` checks the deterministic noise habits replay
  in legacy and unified modes plus default-off settings. `pkg/kb/keyboard/tests/noise_habits_tests.blood`
  pins default-off parity and persistence, estimator bounds/outliers/window
  halving/counter caps/decay, conservative gate tightening with low-noise
  parity, privacy/layout/trim/state-load/learned-clear/disable resets, feedback
  habit ingestion without pair duplication, history rollback, and debug-only
  log fields/metrics with release/info silence.
- `golden_tests.blood` asserts check-vs-update behavior on an in-memory
  filesystem and checks all five golden fixtures against production builders.
- `unified_scorecard_tests.blood` checks rate/text/JSON formatting and builds a
  live report across all families; `nextword_eval_tests.blood` and
  `timing_tests.blood` cover ranking determinism and stats/load sampling.
- `external_eval_tests.blood` checks fixture manifest sizes/hashes and license
  allowlist, Tatoeba held-out hash membership, parser skip-reason counts for
  the v2 context and hard-negative fixtures, coverage and deterministic split
  metadata for every expanded row, deterministic fixture hashes, bootstrap CIs,
  typo group breakdowns and stable counts-only report fields without printing
  fixture text; `autocorrect_scoring_eval_tests.blood` covers dev/val scoring
  split lines, context v2 tuning aggregates, unified variant parameter lines
  and absence of test split rows in the tuning output.

Limitations: the noise sweep models offsets in key-width/key-height units with
rotating deterministic directions, not recorded finger trajectories; the
tap-bias sweep uses a deterministic synthetic user offset and authored
training words, not recorded device taps; the
internal held-out split still comes from the repo's own frequency data; swipe
replay fixtures are synthetic, not human swipes; load timing numbers are
in-process approximations and do not replace device/IME-window measurements or
`bench.yml`/`android-bench.yml`. The external suite is report-only with small
spelling and next-word samples (442 spelling pairs, 500 sentences per language)
and expanded context/hard-negative fixtures (3,760/3,901 context rows and
940/940 hard-negative rows) split deterministically into dev/val/test; `test`
is never used for tuning, and the suite still does not cover human touch or
swipe traces.

## Device-only and manual checks

These cannot be proved by current unit tests or `android_e2e.py` alone and
should be included in a phone run or manual checklist:

- Two-finger gestures (tap mode, Shift, Caps hold, dismiss, one-handed dock).
- Real IME activation in third-party apps, system clipboard integration and
  release-APK install/launch (no `DebugActivity`).
- Touch feel: long-press hold timing, flick threshold, haptic ticks/amplitude,
  sound volume, slide modifiers.
- Visual checks: all theme styles, fonts, boxed keys, space label, keyboard
  sizes, emoji search split/row layouts, one-handed width/edge.
- Candidate strip collapse and smoothness (Redmi manual checklist after CI install):
  type into an empty field and clear it (`empty → non-empty → empty`): the 30dp
  strip expands/collapses, keys keep their size and screen position, the host
  app receives the freed height, and the strip content fades/slides without a
  first-frame pop or abrupt collapse; type fast through several words and
  punctuation to see candidate/context-fix crossfades without flicker; force
  fast `show → hide` and `hide → show` interruption (tap a letter then clear or
  switch panel immediately) and confirm no jump or stuck empty strip band;
  switch Letters → Emoji (search row/split) → Clipboard → Editor → Letters and
  confirm the strip stays/animates/collapses correctly while Clipboard/Editor
  hide it and Emoji search keeps it; trigger feedback (e.g. one-handed gesture)
  while candidates are visible/hidden; switch light/dark/system themes and
  check colors/timing; resize/rotate or switch one-handed mode and confirm no
  wrong geometry; in `Вид → Настройка вида → Продвинутые настройки вида` check
  every slider value is shown, drag duration to 60 ms and 400 ms, slide to
  0 dp and 12 dp, easing to 0% and 100%, type in the live preview, confirm the
  feel changes immediately and persists after reopening, and press «Сбросить
  анимацию строки»/“Reset strip animation” to restore 200 ms / 6 dp / 65%;
  verify the platform IME window height resize itself remains immediate (not
  per-frame animated) while in-strip content is smooth.
- Clipboard panel: swipe hint sits in its footer below the card list without
  overlapping cards, and long card text ends with an ellipsis before the Pin
  button with a clear gap.
- Quick actions overlay: icons and labels are vertically centered inside cards
  with padding across enabled action counts and themes in RU/EN.
- Editor panel: History/Clipboard/Cursor groups render icons and labels inside
  the card grid, all 12 actions trigger the same engine/system-clipboard
  behavior as before, Close returns to letters, and the keyboard height matches
  the Clipboard panel.
- Accessibility with TalkBack/touch exploration.
- File picker import/export for dictionary and the local frequency list override
  (`PRIVATE_PACK`), including EXTERNAL_STORAGE provider behavior and rollback on
  reload failure.
- Performance feel (`betterkb.perf` logs, `gfxinfo`) on the target phone; see
  [benchmarks.md](benchmarks.md).

## Parallel debug-screen/e2e expansion

Another workstream is expanding `DebugActivity` controls and the
`android_e2e.py` scenario set in parallel with this document. When that lands,
link the new control names and scenario names here and move the corresponding
"planned debug controls" gaps to automated evidence. Until then, planned
controls are intentionally not named. The current known baseline is the
`DebugActivity` inline keyboard/textarea, enable/pick/settings buttons and
themes button (tap opens grid; long-press cycles theme), plus the scenarios
listed above.

## Last verified for this document

Offline only, no phone or Android build:

- `python3 tools/android_e2e.py --self-test` — `self-test ok`.
- `python3 tools/phone_e2e.py --self-test` — `phone_e2e self-test ok`.
- `python3 tools/maestro_e2e.py --self-test` — `maestro_e2e self-test ok`.
- Maestro flow YAML and flow/subflow/id references parsed and checked offline.
- `git diff --check` — clean.

Device e2e, Gradle, Blood test suites and APK builds are not claimed by this
document update; run them via the commands above.
