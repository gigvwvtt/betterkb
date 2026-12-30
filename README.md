# betterkb — open-source Blood-порт Fleksy (11.2.1-3672)

> **Честно о полноте.** Перенесено и покрыто тестами ядро клавиатуры: раскладки
> (включая оригинальные symbols/numbers/number-pad, phonetic RU, варианты
> twitter/ac-off и long-press акценты), набор, автокоррекция, предсказания слов и
> следующего слова, свайп-набор (полный порт `RussianSwipeCompact`), ранжирование
> кандидатов, `WaveRowLogic` (очистка/rerank/правила строки кандидатов),
> `WaveLearnGuard` (защита от запоминания опечаток), редактор с undo/redo,
> trackpad, буфер обмена, эмодзи, темы, расширения, лаунчер, офлайн-политика и
> персистентность состояния, а также проприетарные ассеты из APK: 17 шрифтов,
> 166 тем (115 + 51), FLsa-архивы `.jet` (оказались не зашифрованы), английская
> next-word модель `nwpv3.idx`, веса и инференс эмодзи-нейросети (`emoji_net.pt`),
> словари `.cereal` и все 49 кодов языков из `lang_packs.txt` с открытыми
> частотными словарями FrequencyWords. Android-клавиатура получила панели
> настроек, выбора всех 166 тем, эмодзи, буфера обмена, редактора, лаунчера и
> словаря (импорт/экспорт `fleksy-dictionary`), шрифты и иконки `flicon`,
> акценты, trackpad, вибрацию/звук, сохранение состояния.
> **Не перенесены** закрытый нативный движок `libFleksy.so` (шумовая/ML-модель
> автокоррекции заменена собственной), разбор DAWG-словарей, облачный магазин
> тем/расширений, Play Billing, Firebase/аналитика, голосовой ввод/контакты/GIF,
> динамическая палитра Material You и проприетарные `.jet`-паки для остальных 47
> языков (в APK их нет, они грузились из облака; заменены открытыми словарями).
> Подробная матрица функций и пробелов — в [docs/feature-matrix.md](docs/feature-matrix.md),
> отчёт о реверс-инжиниринге — в [docs/reverse-engineering.md](docs/reverse-engineering.md).

## Документация

- [docs/README.md](docs/README.md) — оглавление всех руководств.
- [docs/build.md](docs/build.md) — сборка desktop-версии и Android APK (требования, debug/release, ручная сборка, подпись, проверка, очистка).
- [docs/android.md](docs/android.md) — установка APK, включение IME-клавиатуры, использование, отладка через adb, ограничения.
- [docs/usage.md](docs/usage.md) — все команды CLI и REPL с примерами.
- [docs/development.md](docs/development.md) — архитектура, автотесты, данные и Python-инструменты, чек-лист изменений.
- [docs/troubleshooting.md](docs/troubleshooting.md) — частые ошибки и решения.
- [mobile/README.md](mobile/README.md) — Android-приложение: возможности, архитектура, сборка.

## Быстрый старт

Требуется Blood 0.0.25 (Windows: Clang 16+, lld-link, MSVC Build Tools; проверка:
`~/.config/opencode/scripts/doctor.ps1`).

```powershell
cd D:\repos\personal\betterkb
blood test                       # 86 тестов: движок, row logic, learn guard, свайп, RNW2/nwpv3, ассеты, языки, ML, CLI, mobile ABI
blood check
blood lint                       # только advice-подсказки, без warning'ов

cd app\betterkb
blood run -- features            # карта функций
blood run -- swipe ru привет     # свайп по идеальной траектории
blood run -- next ru "я "        # предсказание следующего слова (RNW2)
blood run -- next en "hello "    # английская next-word модель (nwpv3.idx)
blood run -- autocorrect ru превет
blood run -- layout ru
blood run -- layout de-DE        # раскладка любого из 49 языков
blood run -- layout ru-phonetic  # фонетическая русская раскладка
blood run -- layout symbols      # оригинальные раскладки символов/цифр/number-pad
blood run -- layout numbers
blood run -- layout number-pad
blood run -- dict de der         # открытый словарь FrequencyWords
blood run -- languages           # все 49 кодов языков
blood run -- fonts               # 17 шрифтов из APK
blood run -- theme TValentine    # любая из 166 тем APK
blood run -- emoji-ml birthday   # инференс emoji_net (TorchScript веса)
blood run -- emoji-keywords justice
blood run -- emoji heart
blood run -- repl                # интерактивный симулятор клавиатуры

blood build -o ..\..\build\betterkb.exe
..\..\build\betterkb.exe help
```

Данные ищутся в каталоге `data` (или `../../data` при запуске из `app/betterkb`);
переопределяется переменной `BETTERKB_DATA`.

### Мобильное приложение (Android)

Собраны установочные APK: `build/betterkb-mobile-release.apk` и
`build/betterkb-mobile-debug.apk`. Это настоящая Android-клавиатура
(IME-сервис `ru.betterkb.mobile/.BetterKbService`) плюс экран-демо: раскладки
RU/EN (включая phonetic), набор, автокоррекция, строка кандидатов, next-word,
свайп-набор, 166 тем, long-press акценты, trackpad, повтор удаления, панели
настроек, эмодзи (8 категорий APK + поиск), буфера обмена, редактора
(undo/redo/cut/copy/paste/cursor), лаунчера и словаря (экспорт/импорт
`fleksy-dictionary`), а также сохранение состояния между запусками.
Логика ввода — Blood-движок в `libbetterkb_core.so` через JNI; Java-слой
отвечает за отрисовку (Roboto/Gilroy, иконки `flicon`, градиенты/цвета тем)
и ввод. Подробная инструкция по сборке —
[docs/build.md](docs/build.md), установка и включение клавиатуры —
[docs/android.md](docs/android.md), описание приложения —
[mobile/README.md](mobile/README.md), скриншоты —
[docs/mobile-main.png](docs/mobile-main.png) и
[docs/mobile-swipe.png](docs/mobile-swipe.png).

```powershell
pwsh -File mobile\build.ps1 -Release   # -> build\betterkb-mobile-release.apk
bash mobile/build.sh --release        # то же на Linux/macOS
adb install -r build\betterkb-mobile-release.apk
```

### Пример REPL

```text
betterkb> type привет
text: Привет|
candidates: [0] приветствую [1] приветик ... [5] 👋
betterkb> key space
text: Привет |
candidates: [0] я [1] это [2] ребята          # next-word модель
betterkb> swipe кот
text: Привет кот |
candidates: [0] кот [1] крот
betterkb> choose 1
text: Привет крот |
betterkb> revert
text: Привет |
betterkb> flick right
text: Привет. |
```

Команды REPL: `type`, `key`, `tap x y`, `swipe`, `choose N`, `next`, `prev`,
`lang ru|en`, `mode letters|numbers|symbols`, `theme [имя]`, `settings`,
`set KEY on|off`, `undo`, `redo`, `revert`, `left/right/wordleft/wordright/home/end`,
`select all|left|right`, `copy`, `cut`, `paste`, `flick left|right`, `delete`,
`block WORD`, `add WORD`, `emoji QUERY`, `ext list|toggle KEY`,
`launcher list|add LABEL|COMPONENT|remove COMPONENT`, `clipboard`, `clear`, `help`, `quit`.

## Что внутри

| Пакет | Назначение |
|---|---|
| `pkg/kb/text.blood` | UTF-8, регистр ASCII/кириллицы, `ё`, границы слов, русский алфавит (33 буквы, `ё` на индексе 6) |
| `pkg/kb/lang.blood` | `Lang { Ru, En }`, теги `ru-RU`/`en-US`, имена раскладок Wave |
| `pkg/kb/layout.blood` | клавиши, EN QWERTY, RU ЙЦУКЕН, символы/цифры, геометрия, `arrange_ru` (порт `WaveRussianLayout.arrange`: 14%/11% слоты, shift/delete по краям) |
| `pkg/kb/dictionary.blood` | частотные словари (`word count`), стоимость слова, бакеты по первой/последней букве, `ё`-написания, пользовательские слова, префиксные и fuzzy-подсказки |
| `pkg/kb/swipe_geom.blood` | геометрия жеста: measure, 24-точечный ресемплинг, deviation, aligned distance, скругление углов |
| `pkg/kb/swipe.blood` | обобщённый порт `RussianSwipeCompact` (формы слов, эндпойнт-бакеты, редкие слова, shifted/aligned recovery) + `Trace` классификация жестов |
| `pkg/kb/swipe_rank.blood` | `WaveSwipeRank`: обучение выбору кандидатов, контекстные предпочтения, auto-ё, typed choice, revert |
| `pkg/kb/row_logic.blood` | `WaveRowLogic`: known-only, junk/unwanted, clean, corrections, casing, learned spelling, context rerank/choice, split/close alternatives, enforce |
| `pkg/kb/learn_guard.blood` | `WaveLearnGuard`: 3-кратная защита от запоминания опечаток, `hasCommonNeighbour`, sweep-кандидаты |
| `pkg/kb/accents.blood` | long-press акценты из `data/accents.tsv` (EN + RU) |
| `pkg/kb/persist.blood` | сериализация/загрузка состояния: настройки, слова, блок-лист, буфер, swipe choices, learned pairs, расширения, лаунчер, guard |
| `pkg/kb/transfer.blood` | экспорт/импорт `fleksy-dictionary` (JSON/TXT) |
| `pkg/kb/topbar.blood` | `WaveTopBar`: пагинация top-bar и фильтр Predictions |
| `pkg/kb/nextword.blood` | парсер RNW2 (`ru_next_words.bin`, 60001 слово, биграммы, триграммы, 698 пар `ё`), `WaveNextModel`/`WaveNextWords`/`WaveNextLearned` |
| `pkg/kb/jet.blood` | парсер FLsa `.jet`-архивов: заголовок, info-записи, TOC, извлечение файлов |
| `pkg/kb/en_next.blood` | английская next-word модель из `context/nwpv3.idx` (52811 слов, 9434 подсказки): learned-пары + подсказки + unigram-fallback |
| `pkg/kb/emoji_ml.blood` | `.cereal`-словари эмодзи, веса `emoji_net` (TorchScript→f32) и полный инференс GRU/Linear, поиск по ключевым словам |
| `pkg/kb/fonts.blood` | реестр 17 шрифтов APK (FleksyFont + Roboto-Bold/flicon/NotoColorEmoji), размеры, SFNT-проверка |
| `pkg/kb/languages.blood` | реестр всех 49 кодов языков: алфавиты, 3-рядные раскладки, RTL, привязка к открытым словарям |
| `pkg/kb/blocked.blood` | `WaveBlockedWords`: блок-лист и junk-токены `ru_engine_junk.txt` |
| `pkg/kb/emoji.blood` | `WaveEmoji` (`exact`/`stem` правила для русского) + поиск по ключевым словам (emojilib) |
| `pkg/kb/themes.blood` | схема тем Fleksy (166 тем из APK + метаданные), chameleon-цвета приложений (40) |
| `pkg/kb/extensions.blood` | реестр расширений, слоты (3), миграция `WaveExtensions` (удаление highlights/GIF) |
| `pkg/kb/settings.blood` | ключи/дефолты `WaveSettings`, `WaveTypingDefaults` |
| `pkg/kb/editor.blood` | редактор, undo/redo с коалесценцией `WaveHistory`, буфер обмена `WaveClipboard` (10 записей), удаление слов `WaveEdit` |
| `pkg/kb/launcher.blood` | `WaveLauncher`: до 6 закреплённых приложений, фильтр, порядок |
| `pkg/kb/privacy.blood` | офлайн-политика `WaveOffline`/`WavePrivacy`, список tracker-файлов |
| `pkg/kb/keyboard.blood` | интеграция: ввод, автокоррекция, подсказки, свайп, next-word, жесты пробела, темы, расширения, блокировки |
| `app/betterkb/main.blood` | CLI и интерактивный REPL |
| `app/betterkb-mobile/mobile.blood` | C ABI движка для Android (`bkb_open/state/layout/tap/swipe/...`), JSON состояния и раскладки, handle через `std.hot.box_*` |
| `mobile/` | Android-приложение: Java IME-сервис `BetterKbService` + демо `MainActivity`, `KeyboardView`, `NativeEngine`, JNI-мост `betterkb_jni.c`, Gradle-проект, `build.ps1` и `build.sh` |

## Данные и лицензии

Код проекта — MIT (см. [LICENSE](LICENSE)). Данные:

- `data/ru_swipe_frequency.txt` — FrequencyWords (Hermit Dave, OpenSubtitles 2018),
  AOSP LatinIME (Apache-2.0), OpenRussian.org (CC BY-SA 4.0) и локальные дополнения.
  Текст лицензии и атрибуция — в `data/ru_swipe_frequency_notice.txt` (из APK).
- `data/en_50k.txt` — FrequencyWords, `en_50k.txt`, ревизия
  `525f9b560de45753a5ea01069454e72e9aa541c6`, CC BY-SA 4.0
  (`data/en_frequency_notice.txt`).
- `data/ru_next_words.bin` — Russian next-word таблица RNW2 из APK (данные мода Wave);
  формат восстановлен из `WaveNextModel.java` и проверен побайтово.
- `data/en_nwpv3.idx` — английская next-word таблица `context/nwpv3.idx` из
  `resourceArchive-en-US.jet`; `data/jet/` — исходные FLsa-архивы en-US/ru-RU и
  извлечённые настройки/раскладки/DAWG; формат `.jet` оказался незашифрованным.
- `data/ml/` — `emoji_dictionary.cereal`, `emoji_keywords.cereal`,
  `emoji_net.pt`, `emoji_net.mlmodel`, `main_char_dictionary.txt` из en-US `.jet`,
  а также извлечённые f32-веса `emoji_net_weights.bin`.
- `data/fonts/` — 17 шрифтов из APK (`assets/fonts/*` + `NotoColorEmojiCompat.ttf`),
  происхождение и лицензионный статус — в `data/fonts/NOTICE.md`.
- `data/themes.tsv` (166 тем), `data/theme_catalog/themes.json` и
  `fleksy-plain-themes.json`, `data/chameleon.tsv` (40 приложений) — из APK.
- `data/languages.tsv` + `data/dicts/` — реестр 49 кодов из APK и 38 открытых
  словарей [hermitdave/FrequencyWords](https://github.com/hermitdave/FrequencyWords)
  (CC BY-SA 4.0, см. `data/dicts/NOTICE.md`); для en-* используется `data/en_50k.txt`,
  для ru-RU — `data/ru_swipe_frequency.txt`.
- `data/emoji_rules.tsv` — извлечено из `WaveEmoji.java` (правила русского ввода эмодзи).
- `data/accents.tsv` — long-press акценты из `keyboard-en-US.json`, `keyboard-latin.json`, `keyboard-cyrillic.json`.
- `data/emojis.json`, `data/fleksy-emojis.json`, `data/chameleon.json`, `data/extensions.json` — оригинальные каталоги APK (категории эмодзи, chameleon, реестр расширений).
- `data/emoji_keywords.tsv` — [muan/emojilib](https://github.com/muan/emojilib), MIT
  (`data/emoji_keywords_notice.txt`).
- `data/extensions.tsv` — метаданные расширений; `data/ru_engine_junk.txt`,
  `data/lang_packs.txt` — из APK.

## Реверс-инжиниринг

APK SHA-256: `ED26AA5C656110A40375A1EA8D538CD27DAF3A1F8C6AAC078B12FF0304CFD7E5`.
JADX 1.5.7 + `dexdump -d` (Android SDK 36) использованы для декомпиляции 5000+
Java-классов и проверки спорных методов по байткоду. 60+ классов `fleksy.ru.test.Wave*`
реализуют русскую раскладку, свайп, next-word, буфер обмена, редактор, темы и
офлайн-режим поверх нативного `libFleksy.so`. Полный отчёт — в
[docs/reverse-engineering.md](docs/reverse-engineering.md).
