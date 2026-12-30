# Reverse engineering report — Fleksy 11.2.1-3672-RU (Wave RU build)

## Artifact

- File: `Fleksy-11.2.1-3672-RU.apk`
- SHA-256: `ED26AA5C656110A40375A1EA8D538CD27DAF3A1F8C6AAC078B12FF0304CFD7E5`
- Size: 49,270,056 bytes
- Package: `ru.wave.fleksy`, versionCode 3672, versionName 11.2.1
- minSdk 21, targetSdk 31, compileSdk 31
- Signature verification: not performed (signature scheme inspection was not needed
  for the port; the APK was treated as a read-only behavioral reference).

### Structure (2220 entries)

| Part | Content |
|---|---|
| `classes.dex`, `classes2.dex`, `classes3.dex` | 4651464 / 3816668 / 363964 bytes; app code in `co.thingthing.fleksy.*`, `com.syntellia.fleksy.*`, plus the Wave RU mod in `fleksy.ru.test.*` (`classes3.dex`) |
| `lib/arm64-v8a/libFleksy.so` | 23,192,760 bytes; native Fleksy C++ engine with JNI entry points (`FleksyAPI_*`, `FLUserWordManager_*`), language pack reader (`jet_explorer`), NLP/emoji/swipe models |
| `assets/encrypted/resourceArchive-ru-RU.jet`, `resourceArchive-en-US.jet` | Plain **FLsa** resource archives (not encrypted): 16-byte header, info records (TOC 11/17 files, language tag, commit hashes), payload slices aligned to 4 bytes with `0xff` padding. Contain `context/file1.idx`, `file2.idx`, en `context/nwpv3.idx`, `engine/settings.json`, keyboard JSONs, DAWG wordlists, `swipe/emoji_*.mlmodel/.pt/.cereal`, `swipe/main_char_dictionary.txt` |
| `assets/ru_swipe_frequency.txt` | 5,045,635 bytes, 234,055 lines `word count` (UTF-8), added by Wave RU mod |
| `assets/ru_next_words.bin` | 4,631,328 bytes, RNW2 next-word table added by Wave RU mod |
| `assets/ru_engine_junk.txt` | junk tokens of the Russian dictionary removed at start |
| `assets/themes.json`, `fleksy-plain-themes.json`, `emojis.json`, `fleksy-emojis.json`, `extensions.json`, `chameleon.json`, `inventory.json`, `sizes.json`, `starting_inventory.json`, `lang_packs.txt` | theme/store/emoji metadata, 48 language pack IDs |
| `assets/WebStore/**` | HTML/JS theme store UI |
| `AndroidManifest.xml` | IME service (`co.thingthing.fleksy.core.keyboard.KeyboardService`), launcher, settings, webstore, billing, Firebase, ads/location permissions |

## Tooling

- `jadx 1.5.7` (downloaded from GitHub releases) decompiled the APK to
  `jadx-out/sources` (5073 Java files).
- `dexdump.exe -d classes3.dex` (Android SDK build-tools 36.0.0) was used to verify
  methods where JADX folded branches (`RussianSwipeCompact$RankedWords.withRareWords`,
  `findAlignedShiftedWord`).
- Python was used to parse the RNW2 binary, frequency file statistics, emoji rules and
  to validate JADX sources.

## Wave RU mod classes (`fleksy.ru.test.*`, `classes3.dex`)

The APK is not stock Fleksy: a "Wave" Russian mod adds an offline build with Russian
support implemented in Java on top of the native engine (because stock Fleksy's Russian
pack was unsuitable/absent). Key classes:

- **Layout**: `WaveRussianLayout` — rearranges bottom controls for Russian
  (`arrange`: shift/delete under the side columns, 14% numbers, 11% comma/magic,
  central space, 11% period, 14% enter, "magic" comma key).
- **Swipe**: `RussianSwipeCompact` (used; 1300+ lines), `RussianSwipe` (older full
  variant), `RussianIndex`, `WaveSwipeRank`, `WaveRussianUserWords`, `WaveLearnGuard`,
  `WaveBlockedWords`. `RussianSwipeCompact` loads `ru_swipe_frequency.txt` into
  33×33 endpoint buckets, builds word shapes from the 33-key Russian layout, resamples
  gestures to 24 points, computes mean/rounded/aligned distances, ranks common and
  rare words, handles shifted close forms and aligned recovery, and returns up to three
  candidates plus `ё` spellings.
- **Next-word**: `WaveNextModel` (RNW2 parser + trigram/bigram lookup + after-unknown
  fallback), `WaveNextWords` (yo spelling, learned pairs), `WaveNextLearned` (pair
  counts, halving decay every 500 updates, max 4000 pairs).
- **Gestures/typing**: `WaveRussian` (trace `gesture` 6/7/8/9, `isOutAndBack`,
  `isStraightLeft`, side-flick delete/period logic, insert spacing with
  `JOINING_BEFORE`/`JOINING_AFTER`, `cased`, layoutFor aliases е→ё and ь→ъ),
  `WaveRussianLayout`, `WaveEngine` (worker-thread tap wrapper).
- **Candidates/UI**: `WaveCandidateRow` (83 KB), `WaveRowLogic`, `WaveTopBar`,
  `WaveEmoji` (56 exact Russian word→emoji rules + 150 stems), `WaveClipboardBar`.
- **Editor/clipboard/history**: `WaveEdit`, `WaveHistory` (undo/redo coalescing,
  max 100 steps), `WaveClipboard` (AES-GCM encrypted 10-entry clipboard history),
  `WaveClipboardBar`, `WaveEditorBar`, `WaveEditorBarSettings`, `DictionaryFileTransfer`,
  `WaveDictionaryTransfer`, `WaveDictionaryEdit`.
- **Launcher/extensions/themes**: `WaveLauncher` (max 6 pinned apps, floating flag),
  `WaveLauncherSettings`, `WaveExtensions` (active slot migration removing GIF/highlights),
  `WaveThemes`, `WaveThemeRefresh`, `WaveMaterialYou`, `WaveKeyColors`, `WaveImeBar`,
  `WaveImeBarColor`, `WaveTrackPad`, `WaveVibration`, `WaveTopBar`.
- **Settings/privacy/offline**: `WaveSettings` (6 toggles with defaults
  `next_word_predictions`, `emoji_suggestions`, `clipboard_suggestions`, `auto_yo`,
  `typo_guard`, `record_gestures`), `WaveTypingDefaults` (autoCapsBox/swipeLeft/
  holdSwipeDelete), `WaveOffline`, `WavePrivacy` (tracker file cleanup list),
  `WaveRemoteConfig`, `WaveLanguages`, `WaveLanguageAssets`, `WaveProfile`.
- **QA/perf/logging**: `WaveQa`, `WavePerf`, `WaveGestureLog`, `WaveListener`.

## RNW2 binary format (`ru_next_words.bin`)

Big-endian, exactly as parsed by `WaveNextModel.read`:

```
"RNW2"
i32 word_count (60001; word 0 is "")
word_count × { u16 byte_len; UTF-8 bytes }        // lowercased + capital flag
i32 bigram_source_count (59945)
× { u16 source_id; u8 count; count × u16 next_id }
i32 trigram_group_count (250000)
× { i32 key (source_a<<16 | source_b, xor 0x80000000); u8 count; count × u16 next_id }
i32 yo_pair_count (698)
× { u16 len + UTF-8 from; u16 len + UTF-8 to }     // e.g. актерская -> актёрская
```

The trigram key array is sorted ascending as `u32`; binary search is used for
trigram lookup. `AFTER_UNKNOWN = ["и", "в", "на", "с", "не"]`; unigram fill uses
word ids 1..40.

`context(text)` extracts two preceding Russian words; a sentence boundary
(`.!?…`) yields empty context; a non-Russian token produces `"\0"` and stops.
`predictionContext(text)` uses `[.!?…]+|\s-\s|^-|\n` as sentence breaks and
`[а-яёА-ЯЁ]+(?:-[а-яёА-ЯЁ]+)*` as Russian words.

## Data findings

- `ru_swipe_frequency.txt`: 234,055 lines; first line `я 5081568`; includes
  comments and hyphenated tokens which the Java loader rejects because they are
  outside the 33-letter alphabet; 1763 lines contain hyphens/outside tokens.
  Cost = `ln(400000/count + 1) * 0.025`, weight 0 → rare, cost 0.325.
- `en_50k.txt` (FrequencyWords OpenSubtitles 2018) added as open English
  unigram dictionary; tokens such as `'s` are skipped by the alphabet filter.
- `.jet` archives are **not encrypted**: disassembly of
  `FLResourceArchive::parseArchive`/`parseTableOfContents`/`FLFileForFileName`
  in `libFleksy.so` and direct inspection show a plain FLsa container
  (`FLsa` + u16 jet_major/minor + u32 toc_bytes + u32 payload_bytes; info records
  `[u32 type][u32 len][bytes]` padded with `0xff`; type 1 TOC
  `u32 count`, `count * [u32 size][NUL name]`; type 3 language tag; type 2/4/5
  hashes; payload slices aligned to 4 bytes). `pkg/kb/jet.blood` parses it and
  `data/jet/` keeps raw archives plus extracted JSON/keyboard/DAWG files.
- `context/nwpv3.idx` (en-US, 1,124,678 bytes): unaligned little-endian:
  `u8 version=1`, `u32 word_count=52811`, `u32 reserved`, then `word_count *
  {u64 len, UTF-8 word}`; `u64 hint_count=9434`, then `hint_count *
  {u64 key_len, key, u64 val_len, "idx,idx,..."}` where indices point into the
  word list. Keys are byte-sorted; native tries lowercased input then original
  case. Examples: `I -> don't,have,was,think,just`; `the -> same,first,best,
  way,only`; `hello -> to,there,I,my,and`; `. -> I,the,you,and,I'm`.
  `pkg/kb/en_next.blood` parses it and combines learned pairs + hints + unigram
  fallback (top of the word list).
- Emoji ML assets: `emoji_dictionary.cereal` (u8 version=1, u64 1338, entries
  `{u64 emoji_len, emoji, u64 kw_count, kw*}`), `emoji_keywords.cereal`
  (1649 entries, each with 2 categories `search`/`suggestions`), and
  `emoji_net.pt` (TorchScript zip, 9 raw float32 tensors: Embedding 184x10,
  Linear 25->20, GRU 200->64, Linear 64->200). Native `forwardEmojiPrediction`
  uses `swipe/main_char_dictionary.txt` (184 chars, `_`=0 pad), input shape
  `{1,50,25}` (up to 50 words, last 25 Unicode scalars, unknown=0), fixed 50 GRU
  steps; output class `i` maps to `emoji_dictionary.entries[i].emoji` via
  `ModelBaseImpl::getEmoji`. `pkg/kb/emoji_ml.blood` implements the full forward
  pass in f64 (verified within 0.001 of a numpy reference); `emoji_net.mlmodel`
  is preserved unused.
- Fonts: `assets/fonts/*` (14 FleksyFont files from `com.syntellia.fleksy.fonts.a`)
  plus `Roboto-Bold.ttf`, `flicon.ttf`, `NotoColorEmojiCompat.ttf` — 17 files
  copied to `data/fonts/` with SFNT magic/size checks.
- Themes: `assets/themes.json` has 115 themes, `assets/fleksy-plain-themes.json`
  has 51 (166 total); flattened to `data/themes.tsv` with extra metadata and
  full JSON catalogs preserved in `data/theme_catalog/`. `chameleon.json` has 37
  app colors (40 after merging the three existing open entries).
- Languages: `data/lang_packs.txt` actually lists 49 codes (not 48) — ar-AR,
  bg-BG, ca-ES, cs-CZ, da-DK, de-DE, el-GR, five en-* variants, five es-*
  variants, et-EE, eu-ES, fi-FI, two fr-*, gl-ES, he-IL, hr-HR, hu-HU, id-ID,
  it-IT, ja-JP, ko-KR, lt-LT, lv-LV, mk-MK, ms-MY, nb-NO, nl-NL, pl-PL, two
  pt-*, ro-RO, ru-RU, sk-SK, sl-SI, sq-AL, sr-RS, sv-SE, tl-PH, tr-TR, uk-UA,
  vi-VN. Only ru-RU/en-US packs are bundled in the APK; the other packs were
  downloaded at runtime, so betterkb supplies open FrequencyWords lists
  (CC BY-SA 4.0, 38 shared files) plus alphabets/layouts/RTL metadata.
- Native `libFleksy.so` exports (`llvm-nm -D`): ~120 `Java_com_syntellia_fleksy_api_*`
  JNI functions (typing engine, predictions, swipe, emoji search, layout queries,
  user dictionary, data collection) and a large C++ symbol table (FLKeyboard,
  FLNLPModel, FLLanguageData, FLUserWordManager, etc.).

## Дополнительный аудит и исправления (2026-12-30)

После сверки реализации с декомпилированными классами APK были добавлены:

- `WaveRowLogic` (38 методов) → `pkg/kb/row_logic.blood` (clean/corrections/
  context rerank/enforce/split/junk/casing/emoji insertion) и подключён в
  `refresh_candidates`/`commit_current_word`.
- `WaveLearnGuard` → `pkg/kb/learn_guard.blood` (3-кратная защита от
  запоминания опечаток по `hasCommonNeighbour`, счётчики сохраняются).
- Оригинальные раскладки из `keyboard-global.json` / `keyboard-ru-RU.json`
  (symbols, numbers, number-pad, Russian phonetic), варианты
  `letters-twitter`/`letters-ac-off`, акценты из `keyboard-en-US.json` /
  `keyboard-cyrillic.json` → `data/accents.tsv`, `pkg/kb/accents.blood`.
- Исправлены `JOINING_BEFORE`/`JOINING_AFTER` по `WaveRussian.java`, добавлены
  `allowsSwipe` (password inputType), `cursorCapsMode` (`CAP_MODE_CHARACTERS`/
  words), `set_variant`.
- `pkg/kb/persist.blood` — сериализация/загрузка настроек, слов, блок-листа,
  буфера, swipe choices, learned pairs, расширений, лаунчера и guard-счётчиков;
  Android сохраняет `engine-data/state.txt`.
- `pkg/kb/transfer.blood` — экспорт/импорт `fleksy-dictionary` (JSON/TXT).
- `WaveTrackPad` (toggle/move) → `Editor.trackpad_toggle/move`, long-press
  space в Android; `WaveTopBar` → `pkg/kb/topbar.blood`.
- Android: `UiDialogs` (настройки, все 166 тем, эмодзи по 8 категориям APK +
  поиск, буфер обмена, редактор, лаунчер, словарь), `Accents`, `Privacy`
  (очистка tracker-файлов), шрифты Roboto/Gilroy + `flicon.ttf`, градиенты и
  hover-цвета тем, вибрация/звук, IME bar colors, сохранение состояния;
  расширенный C ABI/JNI (см. `mobile/README.md`).
- Остаются вне порта: закрытый `libFleksy.so` (собственная автокоррекция),
  разбор DAWG, облачный магазин/биллинг/Firebase, голос/контакты/GIF,
  динамическая палитра Material You и `.jet`-паки 47 остальных языков.

## Port decisions and limitations

- The core algorithms that live in readable Java (`RussianSwipeCompact`,
  `WaveNextModel/Words/Learned`, `WaveSwipeRank`, `WaveRussianLayout`,
  `WaveRussian.Trace`, `WaveBlockedWords`, `WaveSettings`, `WaveHistory`,
  `WaveClipboard`, `WaveEdit`, `WaveEmoji`, `WaveExtensions`, `WaveOffline`,
  `WavePrivacy`, `WaveLauncher`) were ported to Blood and covered by unit tests.
- The native C++ engine (`libFleksy.so`) was not ported at instruction level.
  Its user-visible behavior for Russian/English typing was reimplemented in
  Blood (autocorrect, suggestions, predictions, layouts); the data formats and
  preprocessing needed for the `.jet` archives, English `nwpv3.idx` next-word
  model and emoji neural network were reverse-engineered and ported.
- Remaining limitations: native DAWG wordlist traversal (`wordlist-master-ASCII.dawg`)
  is not parsed (raw DAWG files are extracted; open FrequencyWords dictionaries
  drive suggestions/swipe); native touch-noise/neural swipe models are not
  ported; `emoji_net.mlmodel` is kept but unused (TorchScript weights drive the
  Blood inference); the proprietary `.jet` packs for the other 47 language codes
  were cloud downloads not present in the APK, replaced by open dictionaries;
  Android UI/service shell, billing, cloud store and Firebase/ads remain out of
  scope (Wave build is an offline mod that removes trackers/cloud apps).
