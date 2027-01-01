# betterkb — open-source Blood-порт Fleksy (11.2.1-3672)

> **Честно о полноте.** Перенесено и покрыто тестами ядро клавиатуры: раскладки,
> набор, автокоррекция, предсказания слов и следующего слова, свайп-набор (полный
> порт `RussianSwipeCompact`), ранжирование кандидатов, редактор с undo/redo,
> буфер обмена, эмодзи, темы, расширения, лаунчер, офлайн-политика, а также
> открытые шрифты (Manrope и др.), 15 открытых/оригинальных тем, FLsa-архивы `.jet`
> (оказались не зашифрованы), английская next-word модель `nwpv3.idx`, веса и
> инференс эмодзи-нейросети (`emoji_net.pt`), словари `.cereal` и все 49 кодов
> языков из `lang_packs.txt` с открытыми частотными словарями FrequencyWords.
> Android-приложение работает на этом движке через JNI: IME-сервис
> `BetterKbService`, настройки Material3 `SettingsActivity`, жесты Fleksy,
> темы с отдельным экраном настройки вида и живым превью, словарь с экспортом/импортом. **Не перенесены** Material You
> (динамические цвета ОС), Play Billing, Firebase/аналитика, облачный магазин,
> обход нативных DAWG-словарей и нейросетевой свайп; проприетарные `.jet`-паки
> для остальных 47 языков не входили в APK (грузились из облака) и заменены
> открытыми словарями. Подробная матрица функций и пробелов в
> [docs/feature-matrix.md](docs/feature-matrix.md), отчёт о реверс-инжиниринге в
> [docs/reverse-engineering.md](docs/reverse-engineering.md).

## Документация

- [docs/README.md](docs/README.md) — оглавление всех руководств.
- [docs/build.md](docs/build.md) — сборка desktop-версии и Android APK (требования, debug/release, ручная сборка, подпись, проверка, очистка).
- [docs/android.md](docs/android.md) — установка APK, включение IME-клавиатуры, использование, жесты, отладка через adb, ограничения.
- [docs/android-architecture.md](docs/android-architecture.md) — карта Android-слоя, потоки, быстрый путь JNI, тесты и CI.
- [docs/usage.md](docs/usage.md) — все команды CLI и REPL с примерами.
- [docs/development.md](docs/development.md) — архитектура, автотесты, данные и Python-инструменты, чек-лист изменений.
- [docs/backend-architecture.md](docs/backend-architecture.md) — карта backend-модулей, границы ответственности и правила расширения.
- [docs/benchmarks.md](docs/benchmarks.md) — замеры движка и baseline-гейт.
- [docs/testing-report.md](docs/testing-report.md) — отчёты о функциональном тестировании.
- [docs/troubleshooting.md](docs/troubleshooting.md) — частые ошибки и решения.
- [mobile/README.md](mobile/README.md) — Android-приложение: возможности, архитектура, сборка.

## Быстрый старт

Требуется Blood 0.0.30 (Windows: Clang 16+, lld-link, MSVC Build Tools; проверка:
`~/.config/opencode/scripts/doctor.ps1`).

```powershell
cd D:\repos\personal\betterkb
blood test                       # 147 тестов: движок, свайп, RNW2/nwpv3, ассеты, языки, ML, CLI, mobile ABI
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
blood run -- dict de der         # открытый словарь FrequencyWords
blood run -- languages           # все 49 кодов языков
blood run -- fonts               # открытые шрифты (Manrope по умолчанию)
blood run -- theme "Catppuccin Mocha"  # любая из 15 открытых тем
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

Собираются `build/betterkb-mobile-release.apk` и
`build/betterkb-mobile-debug.apk`. Release-вариант это системная клавиатура
(IME-сервис `ru.betterkb.mobile/.BetterKbService`) с экраном настроек
`SettingsActivity` в качестве единственного экрана и точки входа лаунчера.
Debug-вариант дополнительно содержит `DebugActivity` для `tools/android_e2e.py`.
Возможности: раскладки RU/EN, набор, автокоррекция, строка кандидатов,
next-word с ленивой загрузкой моделей, свайп-набор, экран «Настройка вида»
с живым превью клавиатуры (15 тем, открытые шрифты, контурные/залитые иконки,
размер), вертикальные флики Fleksy, свайп-вверх по словарю, двухпальцевые
жесты, настройки Material3 с поиском, словарь с экспортом/импортом, звук и
громкость, accessibility-сводка. Логика ввода в Blood-движке
`libbetterkb_core.so` через JNI; Java-слой отвечает за отрисовку, настройки и
ввод. APK пока только для `arm64-v8a`, потому что Blood собирает цель
`android-arm64`. Подробная инструкция по сборке в
[docs/build.md](docs/build.md), установка и включение клавиатуры в
[docs/android.md](docs/android.md), описание приложения в
[mobile/README.md](mobile/README.md), скриншоты:
[docs/screenshots/keyboard-ru-amoled.png](docs/screenshots/keyboard-ru-amoled.png),
[docs/screenshots/keyboard-light.png](docs/screenshots/keyboard-light.png),
[docs/screenshots/themes-grid.png](docs/screenshots/themes-grid.png),
[docs/screenshots/keyboard-reverted-feedback.png](docs/screenshots/keyboard-reverted-feedback.png).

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
`launcher list|add LABEL|COMPONENT|remove COMPONENT`, `clipboard`, `clear`,
`status`, `help`, `quit`/`exit`.

## Что внутри

| Путь | Назначение |
|---|---|
| `pkg/kb/text/` | `text.blood`: UTF-8, регистр ASCII/кириллицы, `ё`, границы слов, алфавиты. `lang.blood`: `Lang { Ru, En }`, теги и имена раскладок Wave. `accents.blood`: долгие нажатия из APK |
| `pkg/kb/layout/` | `layout.blood`: типы клавиш, геометрия, `layout`/`letter_metrics`; `layout_builders.blood`: EN QWERTY, RU ЙЦУКЕН, символы/цифры, `arrange_ru` (порт `WaveRussianLayout.arrange`). `row_logic/`: `text.blood` (регистр, слова, edit distance), `filters.blood` (junk, corrections, emoji), `ranking.blood` (контекст, rerank, `enforce`) |
| `pkg/kb/dictionary/` | `dictionary.blood`: типы `Dict`/`Entry`, бакеты, `ё`-написания, пользовательские слова; `word_index.blood`: open-addressed индекс; `dictionary_load.blood`: разбор и загрузка частотных файлов; `dictionary_suggest.blood`: edit distance, префиксные и fuzzy-подсказки. `blocked.blood`: `WaveBlockedWords` и junk-токены. `learn_guard.blood`: порог автозаучивания. `transfer.blood`: экспорт/импорт словаря |
| `pkg/kb/swipe/` | `geometry.blood`: ресемплинг, deviation и aligned distance. `gesture.blood`: `SwipeLayout` и `Trace`. `shape.blood`: форма слова и ошибка жеста. `matcher.blood`: кандидаты, эндпойнт-бакеты и recovery. `ranking.blood`: `WaveSwipeRank`, выбор и revert |
| `pkg/kb/nextword/` | `nextword.blood`: RNW2 (`ru_next_words.bin`) и `NextModel`; `nextword_predict.blood`: контекст и предсказание; `nextword_learned.blood`: learned-пары и `NextWords`. `en_next.blood`: английская модель `context/nwpv3.idx` |
| `pkg/kb/emoji/` | `emoji.blood`: `WaveEmoji` и поиск по ключевым словам. `ml_data.blood`: `.cereal`-словари и vocab. `ml_net.blood`: веса `emoji_net` и инференс GRU/Linear |
| `pkg/kb/morphology/` | `morphology.blood`: чистая RU/EN защита морфологии (суффиксы/окончания, притяжательные/сокращения, дефис/`ё`, публичный лексикон), парсер правил и компактных BKMS-фильтров, no-op при отсутствии данных |
| `pkg/kb/config/` | `settings.blood`, `themes.blood`, `extensions.blood`, `persist.blood`, `launcher.blood`, `privacy.blood`: ключи и дефолты настроек, 15 открытых тем и chameleon-цвета, расширения, формат `state.txt`, лаунчер, офлайн-политика |
| `pkg/kb/assets/` | `jet.blood`: парсер FLsa `.jet`-архивов. `fonts.blood`: 12 открытых шрифтов. `languages.blood`: 49 кодов языков, алфавиты, RTL и словари |
| `pkg/kb/editor/` | `editor.blood`: буфер, вставка/удаление, курсор и выделение; `editor_ops.blood`: undo/redo с коалесценцией `WaveHistory`, word-delete, trackpad, range replace и буфер; `clipboard.blood`: история буфера `WaveClipboard` (10 записей, pin, expiry) |
| `pkg/kb/keyboard/` | Интеграция `Keyboard`: `state.blood` (типы, поля, раскладка), `input_policy.blood` (InputType, caps/shift/регистр), `loading.blood` (FS и `state`), `candidates.blood` и `prediction.blood` (строка кандидатов и next-word), `context_fix.blood`, `previous_word.blood`, `typing.blood` (тапы, пробел, double-space), `autocorrect.blood` (замена слова), `editing.blood` (backspace/enter, undo/redo, курсор, синхронизация текста), `gestures.blood` (свайп и флики), `picker.blood` (выбор и цикл кандидатов), `dictionary_ops.blood` (словарь и блокировки), `learning.blood`, `clipboard.blood`, `preferences.blood`. Тесты в `tests/` |
| `app/betterkb/` | `main.blood`: точка входа CLI. `cli/runtime.blood`: `BETTERKB_DATA`, загрузка клавиатуры, словари. `cli/commands.blood`: диспетчер; `cli/dict_commands.blood` и `cli/catalog_commands.blood`: обработчики команд. `cli/repl.blood`: REPL. `cli/bench.blood` и `cli/bench_interaction.blood`: сценарии и команда `bench`. `cli/render.blood`: текст статуса, help и раскладок. `cli/simulation.blood`: `type_text` и `ideal_trace`. Тесты в `tests/` |
| `app/betterkb-mobile/` | `mobile.blood`: `Engine` и карта пакета. `json/`: `writer.blood` (`JsonWriter`, `json_quote`), `codec.blood`, `state.blood` (state/fast/delta/context fix), `layout.blood`, `themes.blood`. `ffi/`: C ABI `bkb_*` по группам (`lifecycle`, `input`, `candidates`, `dictionary`, `controls`, `io`). Тесты в `tests/` |
| `mobile/` | Android-приложение: Java IME-сервис `BetterKbService`, настройки `SettingsActivity` (точка входа), debug-only `DebugActivity` для e2e, `KeyboardView`, `NativeEngine`, JNI-мост `betterkb_jni.c`, Gradle-проект, `build.ps1` и `build.sh` |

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
- `data/fonts/` — 12 открытых шрифтов (Manrope по умолчанию, Roboto, Fira Sans,
  Montserrat, Oswald, Titillium Web, Zilla Slab); происхождение, лицензии и
  SHA-256 — в `data/fonts/NOTICE.md` и `data/licenses/fonts/`.
- `data/themes.tsv` (15 открытых/оригинальных тем, генератор `tools/gen_themes.py`),
  `data/chameleon.tsv` / `data/chameleon.json` (авторская таблица) — лицензии в
  `data/licenses/themes/`; иконки клавиатуры — Material Icons (Apache-2.0,
  `data/licenses/icons/`, генератор `tools/gen_icons.py`).
- `data/languages.tsv` + `data/dicts/` — реестр 49 кодов из APK и 38 открытых
  словарей [hermitdave/FrequencyWords](https://github.com/hermitdave/FrequencyWords)
  (CC BY-SA 4.0, см. `data/dicts/NOTICE.md`); для en-* используется `data/en_50k.txt`,
  для ru-RU — `data/ru_swipe_frequency.txt`.
- `data/emoji_rules.tsv` — извлечено из `WaveEmoji.java` (правила русского ввода эмодзи).
- `data/emoji_keywords.tsv` — [muan/emojilib](https://github.com/muan/emojilib), MIT
  (`data/emoji_keywords_notice.txt`).
- `data/extensions.tsv` — метаданные расширений; `data/ru_engine_junk.txt`,
  `data/lang_packs.txt` — из APK.
- `data/open_morphology/` — отдельный strict-permissive пак для морфологии
  (AOSP LatinIME Apache-2.0, Hunspell `ru_RU` BSD-like README, SCOWL MIT-like
  Copyright; авторские правила MIT), генератор
  `tools/gen_morphology_data.py`, провенанс и лицензии в
  `data/open_morphology/manifest.json` и `licenses/`; старые словари/модели
  не заменяются.

## Реверс-инжиниринг

APK SHA-256: `ED26AA5C656110A40375A1EA8D538CD27DAF3A1F8C6AAC078B12FF0304CFD7E5`.
JADX 1.5.7 + `dexdump -d` (Android SDK 36) использованы для декомпиляции 5000+
Java-классов и проверки спорных методов по байткоду. 60+ классов `fleksy.ru.test.Wave*`
реализуют русскую раскладку, свайп, next-word, буфер обмена, редактор, темы и
офлайн-режим поверх нативного `libFleksy.so`. Полный отчёт — в
[docs/reverse-engineering.md](docs/reverse-engineering.md).
