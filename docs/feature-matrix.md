# Feature matrix — Fleksy Wave RU vs betterkb

Status legend: **ported** = implemented in Blood with tests; **partial** = core
behavior implemented with documented differences/edge cases; **not ported** =
Android/platform/proprietary surface outside the Blood engine.

## Core keyboard engine

| Area | Fleksy / Wave feature | Status | Where / notes |
|---|---|---|---|
| Layouts | EN QWERTY (26 letters), RU ЙЦУКЕН (33 incl. ё), symbols, numbers, number pad | ported | `pkg/kb/layout/layout.blood`, `layout_builders.blood`; declared widths normalized per layout family (EN/symbols/numbers 1000, arranged RU 1200, number pad 500) and keys fill bounds; Blood bounds/full-width tests |
| RU arrangement | `WaveRussianLayout.arrange`: shift/delete corners, 14%/11% slots around space | ported (geometry modeled, magic comma included) | `arrange_ru`, tested ordering/no-overlap |
| Hit testing | nearest key by normalized distance, in-key lookup | ported | `Layout.nearest`, `Key.distance2` |
| Tap typing | letters, digits, symbols, punctuation, shift/caps cycle, numbers mode, auto-caps at sentence start | ported | `kb.keyboard.tap_key`, `effective_shift`; double-tap caps not timed |
| Auto-capitalization | `autoCapsBox` restore, sentence detection | ported | `sentence_start`, `WaveTypingDefaults` |
| Autocorrect | correct word on space/punctuation/enter, layout-weighted fuzzy edit distance with length-bucket index, casing, user/blocked filters, learning | partial | `kb.keyboard.spatial_suggest`, `commit_current_word`; Fleksy native noise/ML model not available |
| Typo guard | `typo_guard` setting respected (no 1-letter corrections, limits) | partial | simplified heuristic |
| Morphology guards | RU productive endings/particles/ё/hyphen; EN possessive/contraction/apostrophe/inflection compounds; public lexicon and irregular forms protect valid rare forms | ported (additive) | `pkg/kb/morphology/morphology.blood` keep-only guard + `pkg/kb/keyboard/autocorrect_morphology.blood` bridge; authored rules MIT, public-derived compact tables in `data/open_morphology/` (AOSP/Hunspell `ru_RU`/SCOWL, 292 KB runtime BKMS filters); same-stem doubling/e-drop inflection typos still corrected; no word generation, no Q6/context LM, no split/join rewrite |
| Current-word suggestions | prefix + layout-weighted fuzzy suggestions, emoji candidate | ported | `refresh_candidates`, `spatial_suggest` |
| Next-word RU | learned pairs + decay, context rules, optional owner-supplied model, public Q6 context model ranking | ported | `pkg/kb/nextword/nextword.blood`; Android public profile loads `data/public/q6/q6_ru.bin` via `kb.context_lm`; optional owner-supplied model loads only when present in the active profile |
| Next-word EN | learned pairs, optional owner-supplied hint table, unigram frequency fallback, public Q6 context model ranking | ported | `pkg/kb/nextword/en_next.blood`, `kb.context_lm`; Android public profile loads `data/public/q6/q6_en.bin`; missing optional model falls back safely |
| Swipe typing RU | `RussianSwipeCompact`: endpoints, word shape, 24-sample distance, rounded/aligned error, rare/common lists, close-form and endpoint recovery, spelling map | ported | `pkg/kb/swipe/matcher.blood`, `pkg/kb/swipe/geometry.blood`; real gazetteer tested |
| Swipe typing EN | same generalized matcher on QWERTY + `en_50k` | ported | generalized alphabet/layout |
| Swipe ranking | preference learning, context preference, auto-ё, top 4, typed-choice memory, revert counts | ported | `pkg/kb/swipe/ranking.blood` |
| Swipe candidates | cycling, choose replacement, spacing before/after punctuation | ported | `choose_candidate`, `cycle_candidate`, joining sets |
| Spacebar gestures | spacebar horizontal swipe switches language; side-flick on letter keys left deletes word/punctuation, right adds space / ". "; double-space period, optional repeated-space punctuation (selection is replaced first) | ported | `side_flick`, `space`, `toggleLanguage`; settings `doubleSpaceTapAddsPunctuation`, `multipleSpaceTapAddsPunctuation`, `swipeLeft`, `swipeRightToAddSpace`, `holdSwipeDelete`; localized summaries describe autocorrect and repeat rules |
| Vertical flick | quick up/down cycles current-word candidates; period-key flick cycles key symbols (`. , ? ! : ; - — … " ' ( )`); after double-space/smart-space flick cycles trailing punctuation; after space cycles previous-word candidates; swipe up reverts autocorrect first, then toggles the current/candidate word (learn/forget/re-learn, base words unchanged outside the revert chain) | partial | `swipe_points`, `cycle_trailing_punctuation`, `toggle_user_word`, `toggle_current_word`, `toggle_candidate_word`; Android `KeyboardView` routes key, period and candidate-strip flicks with `FlickGesture`/`PunctuationCycle` and shows "Отменено/Выучено/Забыто/Уже в словаре"; original delegates up/down to native `onSwipe`/candidate row |
| Two-finger gestures | tap toggles symbols/letters, flick up Shift, hold up Caps Lock, flick down dismisses keyboard | ported | `TwoFingerGesture` + `KeyboardView`; `bkb_set_shift` exposes explicit shift state |
| Gesture trace | 320-point downsample, out-and-back tap detection, 6/7/8/9 classification, straight-left | ported | `Trace` in `pkg/kb/swipe/gesture.blood` |
| User dictionary | manual (60000) and learned (8000) user words, spelling preservation | ported | `Dict.add_user_word/remove_user_word`, `add_user_word`, `maybe_learn_word` |
| Blocked/junk words | canonical case-insensitive block/unblock, junk tokens from `ru_engine_junk.txt`, keep user-added junk, synchronous cache invalidation across candidates/fuzzy/swipe/next-word/learning | ported | `pkg/kb/dictionary/blocked.blood`, `pkg/kb/keyboard/blocked_sync.blood`, `dictionary_ops.blood` |
| Key feedback | sound categories by key kind, key vibration, volume, release haptic, opt-in gesture ticks scaled by configured duration | ported (Android boundary) | `ui/KeyboardFeedback.java`, pure `ui/KeyFeedback.java`, `settings/HapticSettings.java`; JUnit `KeyFeedbackTest`, `HapticSettingsTest`; audio/vibration device-only |
| Emoji suggestion | public exact + stem rules | ported | `data/public/emoji_rules.tsv` bundled as `assets/data/emoji_rules.tsv` |
| Emoji search | keyword search, ranking | ported | `data/public/emoji_keywords.tsv` (emojilib MIT) and `emojis.json` categories |
| Emoji categories/skin UI | categories, skin variations, recents | not ported | UI/data layer of Fleksy |
| Settings | WaveSettings 6 toggles + typing defaults + theme/language/offline | ported (model + Android screen) | `pkg/kb/config/settings.blood`; Android `SettingsActivity` (Material3 + search, RU/EN strings with full key parity, `SettingsFilter` pure label matching) с категориями «Клавиатура», «Проверка ввода», «Языки», «Вид», «Жесты», «Набор», «Словарь», «Звук», «Быстрые действия», асинхронной загрузкой движка и словарём/экспортом/импортом; отдельный экран «Настройка вида» (`CustomizationActivity`) с живым превью клавиатуры, темами, шрифтами, стилем иконок и размером; release не показывает experimental-флаги |
| Customization screen | live interactive keyboard preview, swipe theme pager, native controls | ported (Android) | `CustomizationActivity` + XML layouts (`activity_customization`, `item_theme_card`, `pref_nav`); opens from Settings «Вид → Настройка вида» (native Preference row with chevron/ripple) and from «Темы» quick action; `RecyclerView`+`PagerSnapHelper` theme cards + swipe on preview, Material `ChipGroup` fonts, `MaterialButtonToggleGroup` icon style (outline/filled), Material `Slider` size; live KeyboardView typing and immediate persistence/fallback (`KeyboardFonts`, `IconStyle`, `CustomizationPager`, `FeaturePolicy` + JUnit) |
| Themes | schema, gradient, colors, companion, chameleon app colors, list/select | ported (15 open/original themes) | `data/themes.tsv` generated by `tools/gen_themes.py`: Catppuccin (4), Nord, Dracula, Gruvbox (2), Solarized (2), Rosé Pine (3), original Fresh/Graphite; full MIT texts in `data/licenses/themes/`; authored `data/chameleon.tsv` (8 apps) and `data/chameleon.json`; `pkg/kb/config/themes.blood`; `CustomizationActivity` with live interactive preview and swipe theme cards; `ThemeRoles` style-aware rendering; removed legacy keys fall back to `fresh`; keyboard size presets `XXS..XXL` via `KeyboardGeometry`/`KeyboardSize` |
| Extensions | registry, slot costs (max 3), active storage, Wave migration, toggle | ported | `pkg/kb/config/extensions.blood`; numbers/editor/launcher behavior partially |
| Launcher | max 6 pinned apps, filter, reorder, add/remove, floating flag | ported (data model) | actual Android launch intent not possible on desktop |
| Editor | text editing, cursor/word/home/end, selection, cut/copy/paste, word deletion, delete surrounding | ported | `pkg/kb/editor/editor.blood` |
| Undo/redo | WaveHistory coalescing (word typing, backspace, max 100 steps, 20000 chars) | ported | `Editor.undo/redo` tests |
| Clipboard history | 10 entries, 2000 chars, dedupe, dismiss/delete/clear, pin/expiry, latest suggestion | ported (in memory; no AES/Keystore) | `ClipboardHistory` with `clear_unpinned`; pin/expiry always on (stable product behavior), Android panel pin/unpin and clear keeps pinned; Android keystore encryption not portable |
| Snippets | persistent user text snippets inserted from a keyboard panel | not ported (design open) | Proposed storage in keyboard state plus clipboard/editor entry; pending owner choice of entry point before adding UX |
| Revert | swipe/autocorrect revert + revert counters | ported | `revert` |
| Offline policy | offline apps list/filter, cloud refusal message, tracker file list | ported (predicates) | `pkg/kb/config/privacy.blood`; actual Android file deletion not applicable |
| Data transfer | dictionary import/export UI | ported (app dialog) | `UiDialogs.showDictionary` с `transferExport`/`transferImport` (JSON/TXT) из настроек; импорт выбором файла, без SAF-селектора экспорта |
| Editor bar / clipboard bar UI | overlay bars, settings dialogs | partial | панель буфера и редактор открываются из magic quick actions; панель буфера рисуется в `KeyboardView` (pin/Unpin, очистка с сохранением закреплённых, свайп-удаление), редактор остаётся диалогом `UiDialogs` |
| Launcher/Editor bar settings UI | dialogs, app picker | partial | диалог лаунчера и редактора есть; отдельных экранов настроек лаунчера/редактора нет |
| Theme refresh/Material You | dynamic OS color extraction | not ported | Material3 settings есть, динамические цвета ОС не извлекаются |
| Trackpad mode, vibration, IME bar colors | Android input/UI integration | partial | vibration and system bar colors ported (`KeyboardView`, `BetterKbService.applySystemBars`); trackpad toggle/move есть в движке и JNI, отдельного UI-режима нет |
| Gesture log / QA / perf | logging hooks | partial | `record_gestures`, `gesture_log`, events |
| Remote config / cloud languages | Firebase remote config, language downloads | intentionally not ported | offline build replaces them |

## Platform / app shell

| Area | Status | Notes |
|---|---|---|
| Public data staging and APK assets | ported | Gradle `syncEngineAssets`/`syncLicenseAssets` package `data/public/**`, `data/public/q6/**`, `data/open_morphology/**`, open themes/fonts and `data/licenses/**`; `EngineDataTest`, `StagedAssetsTest`, `EngineLifecycleTest` and CI APK asset check assert required public files and reject non-public data assets |
| Debug data profiles (`public` ↔ `private` local) | ported (debug only) | `DataProfile` + `EngineHolder` profile switch/badge/logs; debug `DebugActivity` buttons and Settings → Data profile (debug); private local folder outside git/APK; missing/incomplete folder falls back to public; release always public (unit-tested) |
| Licenses / About screen | ported | Settings → About → Licenses and data (`LicenseActivity`, `LicenseTextActivity`) lists public pack, Q6/Tatoeba attribution, morphology, themes, fonts, icons and full selectable license texts from `assets/licenses/`; `StagedAssetsTest` asserts catalog and asset coverage |
| Android IME service, input view rendering, candidate bar drawing | ported (app) | `mobile/android`: `BetterKbService` (InputMethodService), `KeyboardView` рисует клавиатуру/кандидатов, обрабатывает тапы, свайпы, вертикальные флики, двухпальцевые жесты, доступность и анимацию; движок — `app/betterkb-mobile` (`libbetterkb_core.so`) через JNI с fast-delta `bkb_fast_delta`; реальный IME-сценарий `ime` в `tools/android_e2e.py` требует arm64-устройство/эмулятор, в TinyDroid он пропускается |
| Launcher/settings/onboarding activities, Material UI | partial | `SettingsActivity`: точка входа лаунчера и единственный экран release APK, Material3 с поиском, асинхронная загрузка движка, словарь/экспорт/импорт, звук и громкость; `DebugActivity` только в debug для e2e; Material You и системная панель эмодзи не портированы |
| WebStore theme/extension store, Play Billing, coins/achievements | intentionally not ported | offline build removes cloud/store |
| Firebase, Amplitude, ads, tracking | intentionally not ported | offline privacy policy filters/removes them |
| Native `libFleksy.so` C++ engine (JNI) | replaced by Blood port for RU/EN core + EN next-word | only data formats/preprocessing needed for port were reverse-engineered at instruction level |
| `.jet` language packs | ported (FLsa reader) | Container is a plain FLsa archive, not encrypted: `pkg/kb/assets/jet.blood` parses header/TOC/entries; `data/jet/` holds raw en-US/ru-RU archives and extracted JSON/keyboard/wordlist files |
| English next-word model (`nwpv3.idx`) | ported | `pkg/kb/nextword/en_next.blood`: 52811 words, 9434 hints, learned pairs + hints + unigram fallback |
| Emoji ML models (`emoji_net.pt/.mlmodel`, `.cereal` dicts) | ported | `data/ml/` + `pkg/kb/emoji/ml_net.blood`: `emoji_dictionary.cereal` (1338), `emoji_keywords.cereal` (1649), TorchScript weight loader and full GRU/Linear inference verified against Python reference; CoreML `.mlmodel` preserved but unused |
| DAWG wordlists (`wordlist-master-ASCII.dawg`) | partial | extracted raw DAWG files from both `.jet` archives; native DAWG traversal not parsed (typing/swipe use open FrequencyWords dictionaries) |
| Fonts and icons | ported (assets + registry) | 12 open-licensed fonts in `data/fonts/` (Manrope Medium/SemiBold/Bold default; Roboto x4; Fira Sans; Montserrat; Oswald; Titillium Web; Zilla Slab; `pkg/kb/assets/fonts.blood` `fonts`/`font` CLI; licenses in `data/licenses/fonts/`); user-selectable only Latin+Cyrillic fonts; `KeyboardIcons` Material Icons vector drawables in outline/filled (Apache-2.0); terminal UI renders Unicode text |
| Other language packs | ported (open dictionaries) | `data/lang_packs.txt` has 49 codes (not 48); `data/languages.tsv` + `pkg/kb/assets/languages.blood` cover all 49 with alphabets, 3-row layouts, RTL flags and 38 open FrequencyWords dictionaries in `data/dicts/` (CC BY-SA 4.0); original proprietary `.jet` packs for other languages were cloud downloads, not in the APK |
| Voice input, contacts, GIF/highlights extension | not ported | Android integrations/cloud |
| Offline file cleanup of tracker files | not ported | predicate list available; no Android private storage in CLI |

## Tests

`blood test` in the workspace runs 130 tests covering: text/Unicode,
layouts, arrangement, frequency dictionary loading/filtering/costs, user words,
fuzzy and prefix suggestions, RNW2 parsing and real 60001-word model prediction,
learned pairs decay/forget, FLsa `.jet` archive parsing/extraction, `nwpv3.idx`
English hints/learned/unigram prediction, swipe geometry, trace classification,
real Russian and English ideal-gesture decoding, swipe ranking/preferences/auto-ё/
typed choices, blocked words, emoji rules/search, `emoji_dictionary.cereal`/
`emoji_keywords.cereal`/`emoji_net` inference (verified vs Python reference),
15 open/original themes + chameleon colors, 12 open fonts + vector icons, 49-language registry +
open dictionaries + generic layouts, extensions slots/migration, settings defaults,
editor coalescing/undo/redo, clipboard history, privacy, launcher, integrated
Keyboard (Russian/English typing, autocorrect, next-word, swipe, candidate and
punctuation flicks, previous-word flicks, swipe-up dictionary toggle and revert
chain, two-finger shift state, lazy next-word model loading, context fix,
multiple-space punctuation, revert, themes, emoji, blocking, clipboard),
CLI/REPL command behavior, and the mobile C ABI (engine handle lifecycle, tap,
text sync, fast delta, word toggles, language/theme switching).
Android JUnit covers the Java helpers plus `DataProfileTest` (debug public/private,
missing/incomplete fallback, release forced public) and
`StagedAssetsTest`/`EngineDataTest` (public staging, no non-public assets, license
catalog coverage), including `EngineDeltaTest`, `FlickGestureTest`,
`KeyboardGeometryTest`, `KeyboardSizeTest`, `PunctuationCycleTest`,
`ThemeRolesTest`, `ClipboardPanelStateTest`, `TwoFingerGestureTest`;
`tools/android_e2e.py --self-test`
checks the device harness offline. Device e2e (`--scenario all`) on TinyDroid
covers the debug-only `DebugActivity` (rendering, taps, candidates, next-word,
RU/EN, swipe, delete, settings, hold, actions, themes); the `ime` scenario
checks real `BetterKbService` on an arm64 device/emulator and is skipped where
third-party IMEs cannot be enabled (TinyDroid's `ime` command only exposes its
own keyboard).
