# Feature matrix — Fleksy Wave RU vs betterkb

Status legend: **ported** = implemented with tests / Android UI; **partial** = core
behavior implemented with documented differences; **intentionally not ported** =
cloud/store/platform surface removed by the offline build or outside the APK.

## Core keyboard engine

| Area | Fleksy / Wave feature | Status | Where / notes |
|---|---|---|---|
| Layouts | EN QWERTY, RU ЙЦУКЕН (33 incl. ё), **Russian (phonetic)**, original symbols, numbers, number-pad | ported | `pkg/kb/layout.blood`; symbols/numbers/number-pad rows copied from APK `keyboard-global.json`; phonetic rows from `keyboard-ru-RU.json`; EN layout has shift/backspace on row 3 and numbers/magic/space/./enter bottom row |
| Layout variants | `letters-twitter` (@/#), `letters-ac-off` (@ + auto-caps-off row) | ported | `Layout.with_variant`, `Keyboard.variant`, `bkb_set_variant`; tested |
| Accents | Long-press accents from `keyboard-en-US.json` / `keyboard-cyrillic.json` | ported | `data/accents.tsv`, `pkg/kb/accents.blood`; Android long-press popup in `KeyboardView` |
| RU arrangement | `WaveRussianLayout.arrange`: shift/delete corners, 14%/11% slots around space | ported (geometry modeled, magic comma included) | `arrange_ru`, tested ordering/no-overlap |
| Hit testing | nearest key by normalized distance, in-key lookup | ported | `Layout.nearest`, `Key.distance2` |
| Tap typing | letters, digits, symbols, punctuation, shift/caps cycle, modes, auto-caps at sentence start, cursor caps modes | ported | `kb.keyboard.tap_key`, `effective_shift`; `set_input` maps Android `cursorCapsMode` (`CAP_MODE_CHARACTERS`/words) |
| Password fields | `WaveRussian.allowsSwipe`: swipe disabled for password input types | ported | `Keyboard.set_input`/`allow_swipe`; `swipe_points` refuses when disabled |
| Auto-capitalization | `autoCapsBox` restore, sentence detection | ported | `sentence_start`, `WaveTypingDefaults.migrate_typing_defaults` |
| Autocorrect | correction on space/punctuation/enter, fuzzy distance, casing, user/blocked filters, learning | partial | `commit_current_word`; own algorithms instead of closed native `libFleksy.so` noise/ML model |
| Typo guard / learning | `WaveLearnGuard`: 3-strike protection for likely Russian typos, common-neighbour check, sweep candidates | ported | `pkg/kb/learn_guard.blood`, `maybe_learn_word`; counters persisted |
| Candidate row logic | `WaveRowLogic` (38 methods): known-only, junk/unwanted, clean, corrections, casing/text spelling, learned spelling, context score/rerank/choice, split/close alternatives, `enforce` rules | ported | `pkg/kb/row_logic.blood`; wired into `refresh_candidates`/`commit_current_word` |
| Current-word suggestions | prefix + fuzzy, cleaned/cased/reranked, emoji inserted at index 1 | ported | `refresh_candidates` uses `row_logic.corrections`, `in_text_case`, `with_emoji`, `rerank` |
| Next-word RU | RNW2 parser, bigrams/trigrams, after-unknown fill, ё spelling, learned pairs + decay, context rules | ported | `pkg/kb/nextword.blood`, 60001-word real model tested |
| Next-word EN | learned pairs, nwpv3 hint table, unigram frequency fallback | ported | `pkg/kb/en_next.blood`; 52811 words, 9434 hint keys |
| Swipe typing RU | `RussianSwipeCompact`: endpoints, shapes, 24 samples, aligned error, rare/common, close-form/endpoint recovery, spelling map | ported | `pkg/kb/swipe.blood`, `swipe_geom.blood`; real gazetteer tested |
| Swipe typing EN | same matcher on QWERTY + `en_50k` | ported | generalized alphabet/layout |
| Swipe ranking | preference learning, context preference, auto-ё, top 4, typed-choice memory, revert counts | ported | `pkg/kb/swipe_rank.blood` |
| Swipe candidates / spacing | cycling, choose replacement, `JOINING_BEFORE`/`JOINING_AFTER` from `WaveRussian` | ported | `choose_candidate`, `cycle_candidate`, `side_flick`, fixed joining sets (incl. `„“` and NBSP) |
| Spacebar gestures | side-flick left deletes word/punctuation, right adds space / ". ", double-space period | ported | `side_flick`, `space` |
| Vertical flick | quick up/down cycles candidates when candidates exist | partial | original delegates up/down to native `onSwipe` when no candidates |
| Gesture trace | 320-point downsample, out-and-back tap, 6/7/8/9 classification, straight-left | ported | `Trace` in `swipe.blood` |
| User dictionary | manual (60000) and learned (8000) words, spelling preservation, persistence | ported | `Dict.add_user_word`, `maybe_learn_word`, `pkg/kb/persist.blood` |
| Blocked/junk words | block/unblock, junk tokens from `ru_engine_junk.txt`, keep user-added junk, persistence | ported | `pkg/kb/blocked.blood` |
| Emoji suggestion | WaveEmoji 56 exact + 150 stem rules | ported | `data/emoji_rules.tsv` extracted from Java |
| Emoji search / panel | keyword search + APK emoji categories (`emojis.json` face/flower/cake/car/ball/crown/triangle/flag) | ported | `pkg/kb/emoji.blood`; Android `UiDialogs.showEmoji` with search and 8 categories |
| Emoji skin variations / recents | skin-tone picker and recents list | not ported | APK has no skin UI data in the offline assets used; category panel implemented |
| Settings | `WaveSettings` 6 toggles + typing defaults + theme/language/offline, Android settings dialog | ported | `pkg/kb/settings.blood`; `UiDialogs.showSettings` (all 11 toggles, phonetic, sound/vibration, extension slots) |
| Themes | schema, gradient (bg1/bg2/bg3), colors, hover, style, companion, chameleon; 166 themes selectable | ported | `data/themes.tsv` (115+51); Android theme picker 166 items; `KeyboardView` uses gradient/hover/prefers_no_space_shape |
| Theme background images / previews | `background_image`/`preview` metadata from store | partial | metadata preserved in `themes.tsv`; image files are not bundled in the APK assets |
| Extensions | registry, slot costs (max 3), active storage, migration, toggle | ported | `pkg/kb/extensions.blood`; Android settings checkboxes; editor/launcher/numbers behaviour implemented |
| Launcher | max 6 pinned apps, picker, reorder/remove, floating flag, Android launch intent | ported | `pkg/kb/launcher.blood`; `UiDialogs.showLauncher/showAppPicker` launches apps via `ComponentName` |
| Editor | text editing, cursor/word/home/end, selection, cut/copy/paste, word deletion, delete forward/surrounding | ported | `pkg/kb/editor.blood`; Android `UiDialogs.showEditor` |
| Undo/redo | WaveHistory coalescing (max 100 steps, 20000 chars) | ported | `Editor.undo/redo`; Android editor panel + ABI |
| Trackpad mode | `WaveTrackPad`: word selection toggle, extend/shrink selection, haptics | ported | `Editor.trackpad_toggle/move`; long-press space + drag in `KeyboardView`; selection synced to host |
| Clipboard history | 10 entries, 2000 chars, dedupe, dismiss/delete/clear, latest suggestion, Android listener/panel | ported (storage unencrypted) | `ClipboardHistory`; Android `ClipboardManager` listener + `UiDialogs.showClipboard`; stored in app-private state file instead of AES/Keystore |
| Revert | swipe/autocorrect revert + revert counters | ported | `revert` |
| Persistence | settings, user/learned words, blocked, clipboard, swipe choices, learned pairs, extensions, launcher, guard counts | ported | `pkg/kb/persist.blood`; Android saves `engine-data/state.txt` (debounced + on pause/destroy) |
| Offline policy / cleanup | offline app filter, refusal message, tracker file detection + deletion on Android startup | ported | `pkg/kb/privacy.blood`; Android `Privacy.cleanup` called by service/activity |
| Data transfer | `fleksy-dictionary` JSON + TXT export/import, dictionary editor UI | ported | `pkg/kb/transfer.blood`, `DictionaryFileTransfer` format; Android `UiDialogs.showDictionary` (app external files dir) |
| Editor/clipboard/launcher bars | original floating overlay bars vs toolbar + dialogs | ported (simplified UI) | Android toolbar + functional dialogs; original themed floating bar visuals are approximated |
| Theme refresh / Material You | static MY01–MY04 palettes; dynamic system palette mapping from `wave_dynamic` | partial | MY01–MY04 selectable; dynamic `system_accent*` resolution is not applied to the engine theme |
| Gesture log / QA / perf | `WaveGestureLog`, `WaveQa`, `WavePerf` | partial | `record_gestures` and `gesture_log` events; full JSONL writer/perf watchdog not ported |
| Top bar paging | `WaveTopBar`: count/index/start/withoutPredictions | ported | `pkg/kb/topbar.blood` |
| Remote config / cloud languages | Firebase remote config, language downloads | intentionally not ported | offline build replaces them |
| Voice input / contacts / GIF / highlights | Android integrations and cloud | not ported | mic key is drawn in symbols/numbers layout but voice recognizer is not wired |

## Platform / app shell

| Area | Status | Notes |
|---|---|---|
| Android IME service, rendering, candidate bar, toolbar | ported | `BetterKbService` (InputMethodService), `KeyboardView` with Fleksy fonts/flicon icons, 3-color theme gradient, hover/pressed colors, accents popup, trackpad, haptics + system key sound |
| Android settings / theme picker / emoji / clipboard / editor / launcher / dictionary | ported | `UiDialogs`; settings persisted; launcher opens installed apps; dictionary import/export to app external files |
| WebStore theme/extension store, Play Billing, coins/achievements | intentionally not ported | offline build removes cloud/store |
| Firebase, Amplitude, ads, tracking | intentionally not ported | privacy cleanup removes known tracker files |
| Native `libFleksy.so` C++ engine | replaced by Blood port for RU/EN core + EN next-word | data/preprocessing reverse-engineered; own autocorrect/noise model remains simplified |
| `.jet` language packs | ported (FLsa reader) | `pkg/kb/jet.blood`; raw en-US/ru-RU archives + extracted JSON/keyboards/DAWG |
| English next-word model (`nwpv3.idx`) | ported | `pkg/kb/en_next.blood` |
| Emoji ML models (`emoji_net.pt/.mlmodel`, `.cereal`) | ported (CLI/engine) | `pkg/kb/emoji_ml.blood`; Android APK bundles rules/keywords/categories, not the weight file |
| DAWG wordlists | partial | raw DAWG extracted; traversal not parsed; open FrequencyWords dictionaries drive typing/swipe |
| Fonts (17 APK fonts) | ported | `data/fonts/`; Android bundles them and uses Roboto-Medium/Bold + flicon.ttf icons |
| Other 47 language codes | partial | 49-code registry, alphabets, layouts and 38 open dictionaries available in CLI; bundled APK engine/IME supports RU/EN (the only packs in the APK) |
| Android state persistence | ported | `engine-data/state.txt` via `bkb_export_state`/`bkb_import_state`; background autosave debounce |

## Tests

`blood test` runs **86 tests**: text/Unicode, layouts (incl. original
symbols/numbers/number-pad/phonetic/variants/accents), arrangement, dictionary,
suggestions, row logic, learn guard, RNW2 + learned pairs, `.jet` archives,
`nwpv3.idx`, swipe geometry/trace/real RU/EN decoding, swipe ranking, blocked
words, emoji rules/search, emoji ML, 166 themes + chameleon, 17 fonts, 49-language
registry + 38 dictionaries, extensions, settings, persistence roundtrip,
dictionary transfer, editor/undo/redo/clipboard/trackpad, privacy, launcher,
topbar, integrated Keyboard (typing, autocorrect, next-word, swipe, cycling,
revert, themes, emoji, blocking, clipboard), CLI/REPL, and the extended mobile
C ABI (state JSON, settings, themes, export/import, transfer, trackpad).

Android APK (`mobile/build.ps1`) was rebuilt and smoke-tested in TinyDroid
(Android 11, ARM64): launch, typing, candidates, theme picker (166 themes,
Fresh/Charcoal), accent popup, settings dialog, emoji panel, theme persistence
across restart. System IME activation remains untestable in TinyDroid (it only
exposes `tinydroid/.Ime`).
