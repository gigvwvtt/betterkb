# Feature matrix

Status legend: **implemented** = available in Blood with automated tests;
**partial** = core behavior exists with documented gaps; **not implemented** =
outside the current open engine or Android app scope.

## Core keyboard engine

| Area | Status | Where and notes |
|---|---|---|
| Layouts | implemented | `pkg/kb/layout/layout.blood`, `layout_builders.blood`. EN QWERTY (26 letters), RU ЙЦУКЕН (33 letters including `ё`), symbols, numbers, number pad and phonetic RU. Declared widths normalize per layout family (EN/symbols/numbers 1000, arranged RU 1200, number pad 500). Blood bounds and full-width tests cover key geometry. New-field input resets transient symbols/numbers modes to letters while same-field re-show keeps the user's mode (`set_input_for_field`). |
| RU arrangement | implemented | `arrange_ru` places shift and delete in the corners and reserves 14%/11% slots around space, including the magic comma key. Tests check ordering and overlap. |
| Hit testing | implemented | `Layout.nearest`, `Key.distance2`. |
| Tap typing | implemented | `kb.keyboard.tap_key`, `effective_shift`. Letters, digits, symbols, punctuation, shift/caps cycle, numbers mode and sentence-start capitalization. Double-tap caps is not timed. |
| Auto-capitalization | implemented | `sentence_start` and `autoCapsBox` restore. |
| Autocorrect | partial | `kb.keyboard.spatial_suggest_cached`, `commit_current_word`. Corrects on space, punctuation and enter with layout-weighted fuzzy edit distance, length-bucket index, casing, user/blocked filters and learning. Calibrated confidence and rival-margin gates, morphology/phrase/typo guards, shape/caps protection for mixed case, digits/URLs, short all-caps acronyms (`gate="all_caps_abbrev"`), short proper-like OOV vowel substitutions (`gate="proper_like_oov"`) and short multi-edit length-changing OOV candidates (`gate="short_length_edit"`), known-word paradigm protection (`gate="morph_known_keep"`), a narrow RU `вы-` prefix guard against antonym drops, a bounded deeper scan for multi-edit OOV commits, a bounded same-length one-edit dictionary neighbor fallback (`ev=neighbor_search`, stronger per-path evidence thresholds only for flagged same-length one-edit candidates), bounded RU missing-space split recovery for clean concatenations and one extra join character (`ev=split_search`, `gate="split"`, suggestion-strip `split=`/`candidates.split_shown` with a reserved visible slot), next-word context resolution of OOV rival-margin ties (`gate="context_resolved"`), narrow Russian е/ё accent folding for one-slip candidates, weak known-rare protection, debug decision logs and session user-fixed spellings (`pkg/kb/keyboard/autocorrect_policy.blood`, `autocorrect_prefix.blood`, `autocorrect.blood`, `autocorrect_search.blood`, `autocorrect_guards.blood`, `autocorrect_phrases.blood`, `candidates.blood`, `spatial.blood`, `autocorrect_features.blood`, `user_fixed_tests.blood`, `autocorrect_recall_tests.blood`, `autocorrect_known_limits_tests.blood`, `autocorrect_known_morph_tests.blood`, `autocorrect_shape_guard_tests.blood`, `autocorrect_log_followups_tests.blood`, `autocorrect_split_neighbor_tests.blood`, `autocorrect_features_tests.blood`, `autocorrect_contract_tests.blood`). Experimental mechanics (`deep_scan`, `known_weak_kept`, `verb_guard`, `ru_yo_fold`) are debug-only runtime feature flags with `legacy`/`safe`/`balanced` profiles and persistence in tuning state; hard safety guards are not toggleable. Default calibration/profile and guard thresholds are frozen in `autocorrect_contract_tests.blood`; the knob inventory and removed dead helpers are recorded in [tuning.md](tuning.md). No neural touch-noise model. |
| Typo guard | partial | `typo_guard` limits corrections to safe cases. Simplified heuristic. |
| Morphology guards | implemented | `pkg/kb/morphology/morphology.blood` and `autocorrect_morphology.blood` keep-only guard for RU/EN. Authored rules and public-derived compact tables in `data/open_morphology/` (AOSP LatinIME, Hunspell `ru_RU`, SCOWL; 292 KB runtime BKMS filters). Protects productive endings, particles, `ё`, hyphen, possessives, contractions and inflection forms, and keeps known words from being rewritten to another form of the same stem (`morph_known_keep`). No word generation, no Q6/context LM use and no split/join rewrite. |
| Current-word suggestions | implemented | `refresh_candidates`, `spatial_suggest_cached`. Prefix and layout-weighted fuzzy suggestions plus emoji candidates. |
| Next-word RU | implemented | `pkg/kb/nextword/nextword.blood`, learned pairs with decay, context rules and public Q6 ranking via `kb.context_lm`. Without an RNW2 file the public profile still learns pairs and falls back to the public frequency dictionary. The public profile loads `data/public/q6/q6_ru.bin`; optional local model files load only when present in the active data directory. Production Q6 merge prepares the context rows and predecoded score tables once per refresh, carries known model ids from the bounded union (trigram/bigram rows, 64 top unigrams, learned pairs, n-grams, user dictionary, low-prior dictionary fallback), looks up non-model/OOV candidates once, and ranks staged candidates with one fused score in `pkg/kb/keyboard/prediction_rank.blood`; stale learned pairs no longer preempt strong context and unknown context falls back neutrally. Russian dictionary lookup folds `ё`/`е` through an alias index so `зашел`, `еще` and `трех` are known without duplicate entries; Q6 display restores unambiguous `ё` spellings (`еще` -> `ещё`) while minimal pairs (`все`/`всё`) stay folded (`pkg/kb/dictionary/yo_display.blood`, `q6_display_tests.blood`, `q6_display_eval_tests.blood`). |
| Next-word EN | implemented | `pkg/kb/nextword/en_next.blood`, learned pairs, unigram fallback and public Q6 ranking via `kb.context_lm`. The public profile loads `data/public/q6/q6_en.bin`; missing optional files fall back safely. Production evaluation and logs are covered by `pkg/kb/eval/production_nextword_eval.blood` and `context_lm.pred.*` metrics. |
| Swipe typing RU | implemented | `pkg/kb/swipe/matcher.blood`, `pkg/kb/swipe/geometry.blood`. Endpoint buckets, word shape, 24-sample distance, rounded/aligned error, rare/common lists, close-form and endpoint recovery, and spelling map. Tested on the public dictionary. |
| Swipe typing EN | implemented | Generalized matcher on QWERTY with public English frequency data. |
| Swipe ranking | implemented | `pkg/kb/swipe/ranking.blood`: preference learning, context preference, auto-`ё`, top 4, typed-choice memory and revert counts. |
| Swipe candidates | implemented | `choose_candidate`, `cycle_candidate`, joining rules for punctuation spacing. |
| Spacebar gestures | implemented | `side_flick`, `space`, `toggleLanguage`. Spacebar swipe switches language; side-flick deletes or adds space/punctuation; double-space period requires a word-enabled text field; optional repeated-space punctuation; selection is replaced first. Settings: `doubleSpaceTapAddsPunctuation`, `multipleSpaceTapAddsPunctuation`, `swipeLeft`, `swipeRightToAddSpace`, `holdSwipeDelete`. |
| Vertical flick | partial | `swipe_points`, `cycle_trailing_punctuation`, `toggle_user_word`, `toggle_current_word`, `toggle_candidate_word`. Cycles current-word candidates, period-key punctuation, trailing punctuation and previous-word candidates. Android `KeyboardView` routes key, period and candidate-strip flicks and shows revert/learn/forget feedback. |
| Two-finger gestures | implemented | `TwoFingerGesture` and `KeyboardView`. Tap toggles symbols/letters, flick up switches Shift, hold up enables Caps Lock, flick down dismisses the keyboard. `bkb_set_shift` exposes explicit shift state. |
| Gesture trace | implemented | `Trace` in `pkg/kb/swipe/gesture.blood`: 320-point downsample, out-and-back tap detection, 6/7/8/9 classification, straight-left detection. |
| Dictionary packs | implemented | BKD1 and BKD2 immutable binary packs (`pkg/kb/dictionary/pack_format.blood`, `pack_codec.blood`, `pack_write.blood`, `pack_load.blood`, `pack_view.blood`); BKD2 compresses `PREFIX2_IDS`/`SPATIAL_IDS`/`BY_FIRST_IDS`/`BY_LEN_IDS` as 128-id delta/bit-packed blocks and optionally stores `CODES` as 6-bit values when alphabet <= 63 (committed public packs use raw `u8` codes), with deterministic generator flags (`--format`, `--codes`), validated load statuses, text fallback, memory/log fields and seeded Blood parity/codec tests. |
| User dictionary | implemented | `Dict.add_user_word/remove_user_word`, `add_user_word`, `maybe_learn_word`. Manual (60000) and learned (8000) limits with spelling preservation. |
| User-provided local frequency override | implemented | Settings → Dictionary → Local frequency list (`Screen.PRIVATE_PACK`) imports a self-provided file chosen through the system picker into app-private `engine-data/<lang>_frequency.user.txt` with `PrivateFrequencyPack` strict UTF-8 plain-text validation (max 8 MiB, RU Cyrillic/EN Latin, comments, count per line; ZIP archives and binary BKD packs explicitly rejected) and `PrivateFrequencyPackStore` atomic replace/remove/rollback. `loading.blood` prefers `<lang>_frequency.user.txt` over public dictionaries; `Engine.reloadData()` reloads while preserving state, and failed reload/removal restores the previous file. Dedicated RU/EN screen explains that the file is self-provided, stays on device and is outside support. Public assets and default dictionaries are unchanged; no ZIP/binary parser, data or GPL/CC BY-SA content is bundled. |
| Blocked and junk words | implemented | `pkg/kb/dictionary/blocked.blood`, `pkg/kb/keyboard/blocked_sync.blood`, `dictionary_ops.blood`. Case-insensitive block/unblock, junk tokens from `data/public/ru_engine_junk.txt`, user-added junk kept, cache invalidation across candidates, fuzzy, swipe, next-word and learning. |
| Key feedback | implemented | Android boundary only: `ui/KeyboardFeedback.java`, pure `ui/KeyFeedback.java`, `settings/HapticSettings.java`. Sound categories by key kind, vibration, volume, release haptic and gesture ticks scaled by duration. Audio and vibration feel need a device. |
| Emoji suggestion | implemented | `data/public/emoji_rules.tsv` bundled into `assets/data/emoji_rules.tsv`. |
| Emoji search | implemented | `data/public/emoji_keywords.tsv` (emojilib MIT), public `emojis.json` categories and `kb.emoji`. |
| Emoji categories and skin UI | not implemented | Category catalog exists in the public data pack; skin variations and recents UI are absent. |
| Settings | implemented | `pkg/kb/config/settings.blood`; thin Android `SettingsActivity` host (`SettingsHost`) plus feature controllers in `settings/{core,theme,ui,home,tuning,appearance,sound,language,gestures,dictionary,quick,info,developer}`. Keeps three-card home (`Theme/Typing/Sound`), search, onboarding/readiness with 1300 ms collapse, live preview/fullscreen preview, tuning presets/reset/tuner, dictionary tabs/live swipe/search, quick actions drag/reorder/preview, sound/vibration test, language/phonetic/one-handed, gestures, localized licenses, RU/EN parity, and release-gated debug Developer (profile, autocorrect features, log share). Gateways isolate engine/prefs/IME/audio/share; structured debug telemetry `ev=variant.final.*` covers all flows and is silent in release. Async engine load and dictionary import/export remain. See [settings-frontend-architecture.md](settings-frontend-architecture.md). |
| Appearance and live preview | implemented | `AppearanceController` + `PreviewController` render the settings appearance route and fullscreen preview with the real `KeyboardView`; themes, fonts, keyboard size, text size, space label, transparent/boxed keys, hints and icon style apply and persist immediately. Opens from Settings «Appearance»; the Themes quick action cycles the next theme inline with feedback without opening a screen. |
| Themes | implemented | 16 open/original themes plus System in `data/themes.tsv` generated by `tools/gen_themes.py`: Catppuccin (4), Nord, Dracula, Gruvbox (2), Solarized (2), Rosé Pine (3), Fresh, Graphite and AMOLED, plus System. MIT texts in `data/licenses/themes/`. Authored `data/chameleon.tsv` (8 apps); `pkg/kb/config/themes.blood`; `ThemeRoles` rendering. Unknown or removed keys fall back to `fresh`; keyboard size presets `XXS..XXL` use `KeyboardGeometry`/`KeyboardSize`. |
| Extensions | implemented | `pkg/kb/config/extensions.blood`: registry, slot costs (max 3), active storage, slot migration and toggle. Numbers/editor/launcher behavior is partial. |
| Launcher | implemented | Max 6 pinned apps, filter, reorder, add/remove and floating flag. Desktop has the data model only; Android starts launch intents. |
| Editor | implemented | `pkg/kb/editor/editor.blood`: cursor/word/home/end, selection, cut/copy/paste, word deletion and delete surrounding. |
| Undo and redo | implemented | `Editor.undo/redo` with coalescing for word typing and backspace, max 100 steps and 20000 chars. |
| Clipboard history | implemented | `ClipboardHistory` with `clear_unpinned`: 10 entries, 2000 chars, dedupe, dismiss/delete/clear, pin/expiry and latest suggestion. In memory only, no Android Keystore encryption. Android panel supports pin/unpin and clear keeps pinned entries. The `clipboard_suggestions` setting key remains accepted in persisted state for compatibility but has no UI toggle and no runtime consumer. |
| Snippets | prototype (unmerged draft) | Draft `snippets` quick action (opt-in from Hidden) opens an in-place panel over existing pinned clipboard entries, inserts the full pinned text on tap, supports drag scroll and Close, and logs only debug-only bounded length/counter fields. No dedicated snippet store/editor/Blood state change yet; design, concrete use cases, benefits and open product questions are in [snippets-pins-prototype.md](snippets-pins-prototype.md). |
| Revert | implemented | Swipe and autocorrect revert with revert counters. |
| Offline policy | implemented | `pkg/kb/config/privacy.blood`: offline apps list/filter, cloud refusal message, tracker file list. Predicates only; no Android private storage cleanup in CLI. |
| Data transfer | implemented | `UiDialogs.showDictionary` with JSON/TXT export/import from Settings; import uses the system file picker, export has no SAF selector. |
| Editor and clipboard bar UI | partial | Clipboard panel and editor dialogs open from magic quick actions. Clipboard panel draws pin/unpin, clear keeps pinned and swipe delete; editor stays a `UiDialogs` dialog. The draft Snippets panel reuses pinned clipboard entries in place. |
| Launcher and editor bar settings UI | partial | Launcher and editor dialogs exist; no separate launcher/editor settings screens. |
| Theme refresh and Material You | not implemented | Material3 settings exist; dynamic OS color extraction is absent. |
| Trackpad, vibration, IME bar colors | partial | Vibration and system bar colors exist in `KeyboardView` and `BetterKbService.applySystemBars`. Engine and JNI trackpad toggle/move exist without a dedicated UI mode. |
| Gesture log and QA metrics | partial | `record_gestures`, `gesture_log` and logging events exist. |
| Cloud features | not implemented | No store, billing, ads, analytics or remote config. |

## Platform and app shell

| Area | Status | Notes |
|---|---|---|
| Public data staging and APK assets | implemented | Gradle `syncEngineAssets`/`syncLicenseAssets` stage `data/public/**`, `data/public/q6/**`, `data/open_morphology/**`, open themes/fonts and `data/licenses/**`; `generateEngineDataManifest` writes `assets/data/engine_manifest.tsv`. `EngineData` lazily stages manifest groups (base tables and active dictionary on startup, Q6 on background `startup_q6` warmup when `context_model` is enabled or synchronously on language/context toggle, emoji index on first search) with per-file SHA-256/size markers, atomic temp+rename writes and incremental update/recovery. `EngineDataTest`, `EngineDataStagingTest`, `StagedAssetsTest`, `EngineLifecycleTest` and the CI APK asset check assert required public files and reject non-public data assets. |
| Tuning presets and reset | implemented | Typed backend `pkg/kb/keyboard/tuning.blood` (54 numeric parameters with bounds, plus `AutocorrectFeatures` from `autocorrect_features.blood`) and local tuner `tuner.blood`; C ABI/JNI and Android `Engine` APIs (`tuningCatalog`, `tuningParam`, `setTuningValue`, `setAutocorrectFeature`, `applyAutocorrectProfile`, `applyTuningPreset`, `resetTuning`, `tunerStatus`), `TuningCatalog`/`TuningParam`/`TunerStatus`/`AutocorrectFeatureSettings`; Android `TuningSettings.java` 19-key catalog, Strict/Balanced/Relaxed presets, reset and `detectPreset`; engine feature profiles `legacy`/`safe`/`balanced` and debug-only Developer controls; event lines `ev=tuning.*`/`ev=feature*`/`ev=tuning.preset`/`ev=tuning.reset` and metrics `tuning.*`/`state.tuning.*`/`autocorrect.feature.*`; docs [tuning.md](tuning.md). `clipboard_suggestions` is excluded from UI, presets and catalog. |
| Debug log sharing | implemented | Debug-only Developer share flow exports redacted and password-encrypted archives to the Android share chooser, with explicit unredacted/unencrypted warning confirmation; `DebugLogSharePolicy`, `DebugLogShare`, `DebugLogRedactor`, `DebugLogCrypto`, `DebugLogArchiveBuilder`, JUnit tests and `docs/logging.md`. Release has no button, provider or developer section. |
| Debug data profiles | implemented | Debug builds switch between `public` and a `private` local data directory outside git and APK. `DataProfile` and `EngineHolder` handle resolution, switch, badge and logs. Missing or incomplete directories fall back to public. Release always uses public (unit-tested). |
| Licenses and About screen | implemented | Settings → About → Licenses and data screens inside `SettingsActivity` list public pack, Q6/Tatoeba attribution, morphology, themes, fonts, icons and full selectable license texts from `assets/licenses/`. `StagedAssetsTest` asserts catalog and asset coverage. |
| Android IME and rendering | implemented | `mobile/android`: `BetterKbService`, `KeyboardView` drawing, taps, swipes, vertical flicks, two-finger gestures, accessibility and animations. The engine runs from `libbetterkb_core.so` through JNI with fast delta `bkb_fast_delta`. The real IME scenario `ime` in `tools/android_e2e.py` requires an arm64 device/emulator. |
| Launcher, settings and onboarding | partial | `SettingsActivity` is the only launcher entry and release screen: Final Material3 UI with three home cards, search, live preview, tuning, dictionary, quick actions, localized licenses, sound/vibration test and async engine load. Developer profile switch and log sharing are debug-only. `DebugActivity` is debug-only. Material You and the system emoji panel are not implemented. |
| Server and store surfaces | not implemented | No web store, Play Billing, coins, achievements, Firebase, Amplitude, ads or tracking. |
| Engine boundary | implemented | Blood core in `pkg/kb`, C ABI in `app/betterkb-mobile` (`bkb_*` exports with `std.json.Writer` state and delta payloads), JNI bridge `mobile/android/.../jni/betterkb_jni.c`. |
| Fonts and icons | implemented | 12 open fonts in `data/fonts/` (Manrope Medium/SemiBold/Bold default, Roboto x4, Fira Sans, Montserrat, Oswald, Titillium Web, Zilla Slab). `pkg/kb/assets/fonts.blood` exposes `fonts`/`font` CLI. Only Latin+Cyrillic fonts are selectable. `KeyboardIcons` Material Icons vector drawables (Apache-2.0) in outline/filled styles. |
| Languages | implemented | `data/public/languages.tsv` and `data/public/lang_packs.txt` list 49 language codes with alphabets, three-row layouts and RTL flags. Public frequency lists cover RU and EN; entries without a bundled frequency source use `-` until public sources are added. |
| Voice, contacts, GIF and highlights | not implemented | Not part of the offline build. |

## Tests

`blood test` runs the workspace Blood suite covering text and Unicode,
layouts, arrangement, frequency dictionary loading and filtering, user-provided
frequency override priority/removal/log source, user words,
fuzzy and prefix suggestions, learned next-word pairs, Q6 runtime and scoring,
swipe geometry and decoding, ranking, blocked words, public emoji rules and
search, morphology guards, 16 open/original themes plus System, chameleon
colors, 12 open fonts
and vector icons, 49-language registry, extension slots, settings defaults,
calibrated autocorrect, user-fixed spellings, autocorrect feature flags and
profiles, editor undo/redo, clipboard
history, privacy, launcher, integrated keyboard
typing/autocorrect/next-word/swipe/candidates/flicks, public data pack
manifest and guard tests, CLI/REPL behavior and the mobile C ABI. Tests use the
authored `fixtures/mini/` corpus and `data/public/` where full-size data is
needed.

Android JUnit covers Java helpers plus `DataProfileTest` (debug public/private,
missing/incomplete fallback, release forced public) and
`StagedAssetsTest`/`EngineDataTest`/`EngineDataStagingTest` (public staging
manifest and groups, lazy active-language/Q6/emoji staging, incremental update
and recovery, no non-public assets, license catalog coverage), along with
`EngineDeltaTest`, `FlickGestureTest`,
`KeyboardGeometryTest`, `KeyboardSizeTest`, `PunctuationCycleTest`,
`ThemeRolesTest`, `ClipboardPanelStateTest`, `TuningSettingsTest` and
`TwoFingerGestureTest`, `AutocorrectFeatureSettingsTest` and
`TuningBackendTest` (feature state parsing), plus settings frontend tests
`SettingsNavigatorTest`, `SettingsTelemetryTest`, `ThemePaletteCacheTest`,
`SettingsSearchIndexTest`, `DictionaryModelTest`, `QuickActionsModelTest`,
`HomeReadinessTest`, `SearchMatcherTest`, `StringsParityTest` and
`PrivateFrequencyPackTest` (strict validation/rejection statuses, bounded read,
store install/replace/remove/rollback and metadata); Blood
`user_pack_tests.blood` covers override priority per language, user-word
retention, removal restoring public and source log fields.
`tools/android_e2e.py --self-test` checks the device harness offline. Device
e2e scenarios exercise the debug-only `DebugActivity` (rendering, taps,
candidates, next-word, RU/EN, swipe, delete, settings, hold, actions, themes);
`ime` checks the real `BetterKbService` on an arm64 device/emulator.
