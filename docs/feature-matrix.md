# Feature matrix — Fleksy Wave RU vs betterkb

Status legend: **ported** = implemented in Blood with tests; **partial** = core
behavior implemented with documented differences/edge cases; **not ported** =
Android/platform/proprietary surface outside the Blood engine.

## Core keyboard engine

| Area | Fleksy / Wave feature | Status | Where / notes |
|---|---|---|---|
| Layouts | EN QWERTY (26 letters), RU ЙЦУКЕН (33 incl. ё), symbols, numbers | ported | `pkg/kb/layout.blood`; row/order/X11 geometry |
| RU arrangement | `WaveRussianLayout.arrange`: shift/delete corners, 14%/11% slots around space | ported (geometry modeled, magic comma included) | `arrange_ru`, tested ordering/no-overlap |
| Hit testing | nearest key by normalized distance, in-key lookup | ported | `Layout.nearest`, `Key.distance2` |
| Tap typing | letters, digits, symbols, punctuation, shift/caps cycle, numbers mode, auto-caps at sentence start | ported | `kb.keyboard.tap_key`, `effective_shift`; double-tap caps not timed |
| Auto-capitalization | `autoCapsBox` restore, sentence detection | ported | `sentence_start`, `WaveTypingDefaults` |
| Autocorrect | correct word on space/punctuation/enter, fuzzy edit distance, casing, user/blocked filters, learning | partial | own implementation; Fleksy native noise/ML model not available |
| Typo guard | `typo_guard` setting respected (no 1-letter corrections, limits) | partial | simplified heuristic |
| Current-word suggestions | prefix + fuzzy suggestions, emoji candidate | ported | `refresh_candidates` |
| Next-word RU | RNW2 parser, bigrams/trigrams, after-unknown fill, yo spelling, learned pairs + decay, context rules | ported | `pkg/kb/nextword.blood`, 60001-word real model tested |
| Next-word EN | learned pairs, common-hint table, unigram frequency fallback | partial | no English bigram/trigram model (inside encrypted `.jet`) |
| Swipe typing RU | `RussianSwipeCompact`: endpoints, word shape, 24-sample distance, rounded/aligned error, rare/common lists, close-form and endpoint recovery, spelling map | ported | `pkg/kb/swipe.blood`, `swipe_geom.blood`; real gazetteer tested |
| Swipe typing EN | same generalized matcher on QWERTY + `en_50k` | ported | generalized alphabet/layout |
| Swipe ranking | preference learning, context preference, auto-ё, top 4, typed-choice memory, revert counts | ported | `pkg/kb/swipe_rank.blood` |
| Swipe candidates | cycling, choose replacement, spacing before/after punctuation | ported | `choose_candidate`, `cycle_candidate`, joining sets |
| Spacebar gestures | side-flick left deletes word/punctuation, right adds space / ". ", double-space period | ported | `side_flick`, `space` |
| Vertical flick | quick up/down dispatches candidate cycling when candidates exist | partial | original delegates up/down to native `onSwipe`/candidate row |
| Gesture trace | 320-point downsample, out-and-back tap detection, 6/7/8/9 classification, straight-left | ported | `Trace` in `swipe.blood` |
| User dictionary | manual (60000) and learned (8000) user words, spelling preservation | ported | `Dict.add_user_word/remove_user_word`, `add_user_word`, `maybe_learn_word` |
| Blocked/junk words | block/unblock, junk tokens from `ru_engine_junk.txt`, keep user-added junk | ported | `pkg/kb/blocked.blood` |
| Emoji suggestion | WaveEmoji 56 exact + 150 stem rules | ported | `data/emoji_rules.tsv` extracted from Java |
| Emoji search | keyword search, ranking | ported | emojilib keywords (1914 emoji) |
| Emoji categories/skin UI | categories, skin variations, recents | not ported | UI/data layer of Fleksy |
| Settings | WaveSettings 6 toggles + typing defaults + theme/language/offline | ported (model) | `pkg/kb/settings.blood`; Android settings screens not ported |
| Themes | schema, gradient, colors, companion, chameleon app colors, list/select | ported (open 12-theme set) | proprietary 115+51 theme assets omitted |
| Extensions | registry, slot costs (max 3), active storage, Wave migration, toggle | ported | `pkg/kb/extensions.blood`; numbers/editor/launcher behavior partially |
| Launcher | max 6 pinned apps, filter, reorder, add/remove, floating flag | ported (data model) | actual Android launch intent not possible on desktop |
| Editor | text editing, cursor/word/home/end, selection, cut/copy/paste, word deletion, delete surrounding | ported | `pkg/kb/editor.blood` |
| Undo/redo | WaveHistory coalescing (word typing, backspace, max 100 steps, 20000 chars) | ported | `Editor.undo/redo` tests |
| Clipboard history | 10 entries, 2000 chars, dedupe, dismiss/delete/clear, latest suggestion | ported (in memory; no AES/Keystore) | `ClipboardHistory`; Android keystore encryption not portable |
| Revert | swipe/autocorrect revert + revert counters | ported | `revert` |
| Offline policy | offline apps list/filter, cloud refusal message, tracker file list | ported (predicates) | `pkg/kb/privacy.blood`; actual Android file deletion not applicable |
| Data transfer | dictionary import/export UI | not ported | Android SAF/UI layer |
| Editor bar / clipboard bar UI | overlay bars, settings dialogs | partial | operations exist in engine/REPL; overlay UI not ported |
| Launcher/Editor bar settings UI | dialogs, app picker | not ported | data model only |
| Theme refresh/Material You | dynamic OS color extraction | not ported | Android UI |
| Trackpad mode, vibration, IME bar colors | Android input/UI integration | not ported | engine settings absent |
| Gesture log / QA / perf | logging hooks | partial | `record_gestures`, `gesture_log`, events |
| Remote config / cloud languages | Firebase remote config, language downloads | intentionally not ported | offline build replaces them |

## Platform / app shell

| Area | Status | Notes |
|---|---|---|
| Android IME service, input view rendering, candidate bar drawing | not ported | Blood target is a native binary; CLI/REPL simulates the keyboard |
| Launcher/settings/onboarding activities, Material UI | not ported | |
| WebStore theme/extension store, Play Billing, coins/achievements | intentionally not ported | offline build removes cloud/store |
| Firebase, Amplitude, ads, tracking | intentionally not ported | offline privacy policy filters/removes them |
| Native `libFleksy.so` C++ engine (JNI) | replaced by Blood port for RU/EN core | not reverse-engineered at instruction level |
| Encrypted `.jet` language packs, DAWG, ML models, emoji prediction nets | not ported | opaque container; key features reimplemented |
| Fonts (`NotoColorEmoji`, FiraSans, etc.), res/drawables | not ported | proprietary/asset size; CLI uses terminal Unicode |
| Japanese/other 46 language packs | not ported | API lists supported codes; RU/EN implemented |
| Voice input, contacts, GIF/highlights extension | not ported | Android integrations/cloud |
| Offline file cleanup of tracker files | not ported | predicate list available; no Android private storage in CLI |

## Tests

`blood test` in the workspace runs 54 tests covering: text/Unicode, layouts,
arrangement, frequency dictionary loading/filtering/costs, user words, fuzzy and
prefix suggestions, RNW2 parsing and real 60001-word model prediction, learned
pairs decay/forget, swipe geometry, trace classification, real Russian and English
ideal-gesture decoding, swipe ranking/preferences/auto-ё/typed choices, blocked
words, emoji rules/search, themes, extensions slots/migration, settings defaults,
editor coalescing/undo/redo, clipboard history, privacy, launcher, integrated
Keyboard (Russian/English typing, autocorrect, next-word, swipe, cycling, revert,
themes, emoji, blocking, clipboard), and CLI/REPL command behavior.
