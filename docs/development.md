# Разработка

## Структура репозитория

```text
betterkb/
├─ workspace.blood            # workspace: pkg/kb, app/betterkb, app/betterkb-mobile
├─ pkg/kb/                    # переносимое ядро: text, layout, dictionary, nextword,
│                             #   swipe, emoji, config, assets, editor, keyboard
├─ app/betterkb/              # desktop CLI (main.blood) + cli/ + tests/
├─ app/betterkb-mobile/       # C ABI движка: mobile.blood, ffi/, json/, tests/
├─ mobile/
│  ├─ build.ps1               # сборка APK на Windows (см. docs/build.md)
│  ├─ build.sh                # сборка APK на Linux/macOS
│  ├─ README.md               # описание Android-приложения
│  └─ android/                # Gradle-проект, Java-слой, JNI-мост (jni/betterkb_jni.c)
├─ data/                      # словари, модели, темы, шрифты, .jet-архивы
├─ tools/                     # Python-скрипты извлечения данных, e2e, бенчмарки, CI
├─ docs/                      # документация (этот каталог)
├─ build/                     # артефакты сборки (в .gitignore)
└─ Fleksy-11.2.1-3672-RU.apk  # исходный APK (референс, в .gitignore)
```

Полный список пакетов и их назначение — в таблице «Что внутри» корневого
[README.md](../README.md).

## Архитектура

Подробная карта модулей и правил расширения лежит в
[backend-architecture.md](backend-architecture.md). Кратко:

- **`pkg/kb/**/*.blood`** — независимое от платформы ядро в тематических
  папках: `text`, `layout` (`row_logic`), `dictionary`, `nextword`, `swipe`,
  `emoji`, `config`, `assets`, `editor`, `keyboard`. Namespace'ы `kb.*`
  сохраняют публичный контракт; вложенные папки не являются отдельными
  пакетами Blood.
- **`app/betterkb/`** — точка входа `main.blood` и модули `cli/`: `runtime`
  (данные и загрузка), `commands` (команды), `repl`, `bench`, `render`,
  `simulation`.
- **`app/betterkb-mobile/`** — `mobile.blood` (`Engine`), `json/` (writer,
  codec, state/fast/delta, layout, themes) и `ffi/` (экспорты `bkb_*` по
  группам). Состояние и раскладка отдаются JSON-строками в буфер, handle
  хранится через `std.hot.box_*`.
- **`mobile/android`** — Java-слой (`NativeEngine` → JNI →
  `libbetterkb_core.so`), IME-сервис `BetterKbService`, отрисовка
  `KeyboardView`, Material3-настройки `SettingsActivity` с поиском
  (единственный экран release APK и точка входа лаунчера), debug-only
  `DebugActivity` для e2e, диалоги `UiDialogs`, распаковка данных
  `EngineData`, чистые классы `FlickGesture`, `TwoFingerGesture`,
  `KeyboardGeometry`, `KeyboardSize`, `PunctuationCycle`, `ThemeRoles`.

Поток данных desktop-версии: `data/` → загрузчик `kb.keyboard.load` →
`Keyboard` (редактор, словарь, свайп, next-word, темы) → CLI/REPL.
Android: те же данные копируются в `assets/data` задачей `syncEngineAssets`
и распаковываются в `filesDir/engine-data`; JNI вызывает C ABI движка.

## Автотесты и проверки

Тесты лежат в `*_tests.blood` в папках `pkg/kb/**`, `app/betterkb/tests/` и
`app/betterkb-mobile/tests/`; сейчас их 147. Android-слой дополнительно покрыт
JUnit-тестами (7 классов, 37 тестов):
`EngineDeltaTest`, `FlickGestureTest`, `KeyboardGeometryTest`,
`KeyboardSizeTest`, `PunctuationCycleTest`, `ThemeRolesTest`,
`TwoFingerGestureTest`. Сквозные сценарии устройства в
`tools/android_e2e.py`, бенчмарк движка в `tools/bench_engine.py`.

```powershell
blood test      # все тесты workspace (147)
blood check     # проверка типов/семантики
blood lint      # линтер; advice-подсказки не считаются ошибками

cd mobile/android
./gradlew --no-daemon testDebugUnitTest   # Android JUnit
cd ../..
python3 tools/android_e2e.py --self-test   # офлайн-проверка e2e-обвязки
python3 tools/bench_engine.py --self-test  # офлайн-проверка бенчмарка
```

Полезно для разработки на Blood (0.0.30, pre-alpha):

```powershell
blood guide                  # справка по CLI/языку
blood show --docs <символ>   # документация стандартной функции
blood map --sig <пакет>      # сигнатуры пакета
```

Чек-лист перед завершением изменений:

```powershell
blood test
blood check
blood lint
```

Если менялся код Android-движка/ABI или данные, дополнительно пересоберите
APK по [build.md](build.md), прогоните Android JUnit (`./gradlew --no-daemon
testDebugUnitTest` из `mobile/android`) и проверьте по [android.md](android.md).

## CI и ветки

- Рабочая ветка — `dev`. Pull request'ы и push идут только в неё.
- `.github/workflows/ci.yml` запускается на PR в `dev`, push в `dev` и
  `workflow_dispatch` при изменениях в `pkg/**`, `app/**`, `data/**`,
  `mobile/**`, `tools/**`, `docs/**`, `e2e/**`, `workspace.blood`,
  `.github/workflows/*.yml` или `.github/actions/**`. Jobs:
  `check` (Blood check/test/lint, разбор `blood_report.py`, self-test
  инструментов, включая `ci/bench_trend.py --self-test`, сборка CLI,
  `smoke_cli.py` с `eval golden` и `eval report --json`, report-only
  `cli_perf.py`, на `workflow_dispatch` report-only `bench_gate.py`),
  `android` (NDK/SDK, `mobile/build.sh --all`, `testDebugUnitTest`, загрузка
  APK и отчётов тестов) и `gate` (проверяет, что `check` и `android` прошли).
- Общая настройка Android (`actions/setup-java@v5`, SDK/NDK, Clang, Gradle
  cache на `actions/cache@v6`) вынесена в
  `.github/actions/setup-android/action.yml`; установка Blood и кеш тулчейна
  (`actions/cache@v6`) живут в `.github/actions/setup-blood/action.yml`.
- Новый push или мердж в ту же ветку отменяет предыдущий запуск через
  `concurrency` (`cancel-in-progress`).
- PR мержится только зелёным и сразу удаляет свою ветку:
  `gh pr merge <N> --merge --delete-branch`.
- `.github/workflows/android-e2e.yml` запускается вручную с выбором
  Maestro flow (`all`, `smoke`, `typing_candidates`, `emoji_panels`,
  `clipboard`, `quick_actions_settings`, `candidates_popover`) на
  `ubuntu-24.04` с API 35 x86_64-эмулятором и ARM-трансляцией, и гоняет
  `tools/maestro_e2e.py`. APK содержит только `arm64-v8a`, поэтому нужен
  эмулятор с трансляцией.
- Ручные `bench.yml` и `android-bench.yml` дополнительно запускают
  `tools/ci/bench_trend.py` по current/baseline артефактам и пишут
  `trend.json` и таблицу в summary; подробности и опциональный гейт порога
  описаны в [benchmarks.md](benchmarks.md).
- Артефакты хранятся 14 дней: `betterkb-linux-x64`,
  `betterkb-mobile-apk` (`betterkb-mobile-debug.apk`,
  `betterkb-mobile-release.apk`), `betterkb-android-test-reports`,
  `betterkb-bench-gate`, `betterkb-bench-results`,
  `betterkb-android-bench-results`, а также артефакты e2e-прогона
  `betterkb-android-e2e`.

## Работа с данными

Данные в `data/` — извлечённые из референсного APK и открытых источников
ассеты. Лицензии и происхождение описаны в корневом [README.md](../README.md)
и файлах `*_notice.txt`, `data/fonts/NOTICE.md`, `data/dicts/NOTICE.md`.

Python-инструменты (`tools/`):

| Скрипт | Что делает | Запуск |
|---|---|---|
| `extract_jet.py` | разбирает FLsa-архивы `resourceArchive-*.jet` из APK, извлекает файлы в `data/jet/extracted/` | `python tools/extract_jet.py [--apk PATH] [--root PATH]` |
| `extract_emoji_ml.py` | достаёт `emoji_*.cereal`, `emoji_net.pt/.mlmodel`, `main_char_dictionary.txt` из `en-US.jet` и конвертирует веса в `data/ml/emoji_net_weights.bin` | `python tools/extract_emoji_ml.py [--apk PATH] [--out DIR]` |
| `fetch_language_dicts.py` | скачивает открытые частотные словари FrequencyWords в `data/dicts/` | `python tools/fetch_language_dicts.py [--force]` |
| `smoke_cli.py` | дымовые проверки CLI: словарь, подсказки, автокоррекция, свайп, эмодзи, раскладки, ошибки, `eval golden` и `eval report --json` | `python tools/smoke_cli.py ./build/betterkb` |
| `.github/workflows/bench.yml` | ручной CI-прогон замеров на чистом `ubuntu-24.04`, опционально с `compare_ref` для A/B | `gh workflow run bench.yml --ref <branch> -f compare_ref=dev` |
| `.github/workflows/android-bench.yml` | ручной instrumentation-замер Java/Kotlin слоя на эмуляторе в CI, опционально с `compare_ref` | `gh workflow run android-bench.yml --ref <branch> -f bench_class=ru.betterkb.mobile.bench.EngineBridgeBenchTest -f compare_ref=dev` |
| `bench_engine.py` | замеры CLI и in-process сценариев движка, сравнение с baseline | `python tools/bench_engine.py ./build/betterkb --repeats 7` |
| `bench_interaction.py` | отдельные замеры keystroke/editor/text/layout/emoji/state и FFI/JSON границы (Python stdlib, `--self-test`) | `python tools/bench_interaction.py ./build/betterkb --ffi-lib ./build/libbetterkb_core.so --repeats 7` |
| `ci/bench_gate.py` | обёртка гейта регрессий вокруг `bench_engine.py`, JSON/markdown отчёты | `python tools/ci/bench_gate.py --self-test` |
| `ci/bench_trend.py` | сравнивает артефакты `bench.yml`/`android-bench.yml` и debug/perf-логи (`engine.*`, `interaction.*`, `android.*`, `p/z/c/r/f` и `tap` метрики), пишет markdown/JSON, опциональный `--gate` | `python tools/ci/bench_trend.py --self-test` |
| `ci/blood_report.py` | парсит вывод `blood test`, падает на нуле/ошибках | `python tools/ci/blood_report.py --log blood-test.log` |
| `ci/cli_perf.py` | report-only замер латентности CLI | `python tools/ci/cli_perf.py ./build/betterkb` |
| `ci/retry.sh` | повтор Gradle/Maven шагов в CI | `bash tools/ci/retry.sh <cmd>` |
| `android_e2e.py` | e2e Android-клавиатуры через adb и `uiautomator`; сценарии `all`/`start`/`type`/`swipe`/`delete`/`settings`/`hold`/`actions`/`launcher`/`ime`, `--self-test` без устройства | `python tools/android_e2e.py --serial <id> --scenario all --out artifacts` |
| `phone_e2e.py` | обёртка `android_e2e.py` с бэкапом `betterkb_ui.xml`/`state.txt` и восстановлением в `finally`; `--self-test` офлайн | `python tools/phone_e2e.py --serial <id> --scenario all --out artifacts` |

Форматы данных кратко:

- `data/ru_swipe_frequency.txt`, `data/en_50k.txt`, `data/dicts/<lang>.txt` —
  частотные списки `слово count` (далее может идти spell-форма/флаги).
- `data/ru_next_words.bin` — бинарная таблица RNW2 (русская next-word модель).
- `data/en_nwpv3.idx` — английская next-word модель из `context/nwpv3.idx`.
- `data/languages.tsv` — реестр 49 кодов: тег, алфавит, раскладка, RTL,
  привязка к словарю.
- `data/themes.tsv` (генерируется `tools/gen_themes.py`), `data/chameleon.tsv`, `data/extensions.tsv`,
  `data/emoji_rules.tsv`, `data/emoji_keywords.tsv` — TSV-таблицы.
- `data/ml/` — cereal-словари и f32-веса `emoji_net_weights.bin`.
- `data/fonts/` — 12 открытых шрифтов (Manrope по умолчанию, лицензии в `data/licenses/fonts/`).
- `data/licenses/` — полные тексты лицензий шрифтов, тем и иконок.

### Как добавить данные в APK

1. Положите файл в `data/`.
2. Если движок должен читать его в Android-приложении, добавьте имя в
   `engineFiles` в `mobile/android/app/build.gradle`.
3. Если файл должен распаковываться в `filesDir/engine-data`, добавьте его в
   массив `FILES` в `mobile/android/app/src/main/java/ru/betterkb/mobile/EngineData.java`.
4. Пересоберите APK (см. [build.md](build.md)) и обновите документацию.

### Как добавить ABI-функцию движка

1. Добавьте `@export`-функцию `bkb_*` в подходящий `app/betterkb-mobile/ffi/*.blood`.
2. Объявите её в JNI-мосте `mobile/android/app/src/main/jni/betterkb_jni.c`.
3. Добавьте обёртку в `NativeEngine.java` и, при необходимости, метод в `Engine.java`.
4. Покройте тестом в `app/betterkb-mobile/tests/`, прогоните `blood test`, пересоберите APK.

## Документация и процесс

- Обзор проекта и быстрый старт — [README.md](../README.md).
- Сборка и окружение — [build.md](build.md).
- Android-устройство и IME — [android.md](android.md), карта Android-слоя —
  [android-architecture.md](android-architecture.md).
- Команды CLI/REPL — [usage.md](usage.md).
- Ошибки и решения — [troubleshooting.md](troubleshooting.md).
- Бенчмарки — [benchmarks.md](benchmarks.md).
- Статус функций — [feature-matrix.md](feature-matrix.md), результаты
  тестирования — [testing-report.md](testing-report.md), реверс-инжиниринг —
  [reverse-engineering.md](reverse-engineering.md).

При изменении поведения или команд обновляйте соответствующее руководство и
корневой README.
