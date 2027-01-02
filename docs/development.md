# Разработка

## Структура репозитория

```text
betterkb/
├─ workspace.blood            # workspace: pkg/kb, app/betterkb, app/betterkb-mobile
├─ pkg/kb/                    # переносимое ядро на Blood
├─ app/betterkb/              # desktop CLI (main.blood) + cli/ + tests/
├─ app/betterkb-mobile/       # C ABI движка: mobile.blood, ffi/, json/, tests/
├─ mobile/
│  ├─ build.ps1               # сборка APK на Windows
│  ├─ build.sh                # сборка APK на Linux/macOS
│  ├─ README.md               # описание Android-приложения
│  └─ android/                # Gradle-проект, Java-слой, JNI-мост (jni/betterkb_jni.c)
├─ data/
│  ├─ public/                 # публичный пак: manifest, частоты, таблицы, лицензии
│  ├─ public/q6/              # модели BKLM v3, manifest и атрибуция
│  ├─ open_morphology/        # морфология: правила, BKMS-фильтры, manifest, лицензии
│  ├─ fonts/, licenses/, themes.tsv, chameleon.tsv
├─ tools/                     # публичные генераторы, e2e, бенчмарки, CI-скрипты
├─ docs/                      # документация
├─ build/                     # артефакты сборки (в .gitignore)
└─ e2e/                       # Maestro flows и вспомогательные файлы
```

Полный список пакетов и их назначение есть в [backend-architecture.md](backend-architecture.md)
и в таблице «Package map» корневого [README.md](../README.md).

## Архитектура

- `pkg/kb/**/*.blood` содержит платформенно-независимое ядро в тематических
  папках. Namespace'ы `kb.*` сохраняют публичный контракт; вложенные папки не
  являются отдельными пакетами Blood.
- `app/betterkb/` содержит точку входа `main.blood`, диспетчер `cli/commands.blood`,
  команды данных и оценки, REPL, симуляцию и сборку BKLM моделей.
- `app/betterkb-mobile/` содержит `mobile.blood` (`Engine`), JSON-сериализаторы
  на `std.json.Writer` и экспорты `bkb_*` в `ffi/`. Handle движка живёт через
  `std.hot.box_*`, JNI-поток регистрируется через `blood_thread_enter()`.
- `mobile/android` содержит Java-слой: `NativeEngine` → JNI →
  `libbetterkb_core.so`, IME-сервис `BetterKbService`, отрисовку
  `KeyboardView`, настройки `SettingsActivity`, debug-only `DebugActivity`,
  распаковку данных `EngineData` и чистые классы жестов и геометрии.
  Подробная карта модулей в [android-architecture.md](android-architecture.md).

Поток desktop-версии: каталог данных → `kb.keyboard.load` → `Keyboard`
(редактор, словарь, свайп, next-word, Q6, темы) → CLI/REPL/eval/bench.
Android: Gradle-задачи `syncEngineAssets`, `syncLicenseAssets` и
`generateEngineDataManifest` копируют только публичный пак, Q6, открытую
морфологию, открытые темы, шрифты и лицензии в `assets/` и пишут
`assets/data/engine_manifest.tsv`; затем `EngineData` лениво распаковывает
нужные группы в `filesDir/engine-data`. JNI вызывает C ABI движка.

## Публичные данные и лицензии

Публичный пак `data/public/` генерируется Blood-модулем
`pkg/kb/public_pack/` и проверяется командой:

```bash
./build/betterkb check-public-assets --verify
```

Пак содержит только источники из allowlist (MIT, Apache-2.0, BSD, ISC,
Unicode-3.0, CC0, CC-BY 2.0 FR/3.0/4.0 и OFL). Модели Q6 лежат отдельно в
`data/public/q6/` и происходят из Tatoeba под CC BY 2.0 FR. Морфология лежит
в `data/open_morphology/`. Политика, источники, изменения и атрибуция описаны
в [public-data-pack.md](public-data-pack.md), [q6-public-data.md](q6-public-data.md)
и [clean-room.md](clean-room.md). Проверка морфологии:

```bash
python3 tools/gen_morphology_data.py --verify
```

Каталог данных для desktop CLI задаётся переменной `BETTERKB_DATA`, затем
подготовленным каталогом `data` или `../../data`, затем fallback на
`data/public` или `../../data/public`. Подготовленный каталог содержит файлы в
корне: `ru_frequency.txt`, `en_frequency.txt`, `emojis.json`,
`emoji_keywords.tsv`, `emoji_rules.tsv`, `accents.tsv`, `extensions.tsv`,
`languages.tsv`, `lang_packs.txt`, `ru_engine_junk.txt`, `themes.tsv`,
`chameleon.tsv`, `fonts/`, `open_morphology/`, `q6_ru.bin`, `q6_en.bin`.
Android staging и CI package собирают эту раскладку из `data/public`,
`data/public/q6`, `data/open_morphology`, `data/themes.tsv`,
`data/chameleon.tsv`, `data/fonts` и `data/licenses`. Для локального запуска
соберите её в `build/data` и укажите `BETTERKB_DATA` на этот каталог.

Тесты используют синтетический корпус `fixtures/mini/` (см.
`fixtures/mini/README.md` и `fixtures/mini/manifest.json`) и публичный пак
`data/public/` для полноразмерных проверок; приватные данные не коммитятся и
не требуются в CI.

## Автотесты и проверки

Blood-тесты лежат в `*_tests.blood` в `pkg/kb/**`, `app/betterkb/tests/` и
`app/betterkb-mobile/tests/`. Они покрывают движок, раскладки, словари,
свайп, next-word, Q6, морфологию, эмодзи, логирование, редактор, буфер,
настройки, персистентность, публичный пак, corpus prep, eval, CLI/REPL и
C ABI. Точное число тестов CI печатает в summary шага Blood.

```bash
blood test      # все тесты workspace
blood check     # проверка типов и семантики
blood lint      # линтер; advice-подсказки не считаются ошибками
```

Android JUnit-тесты:

```bash
cd mobile/android
./gradlew --no-daemon testDebugUnitTest
cd ../..
```

JUnit покрывает чистые классы жестов, геометрию, темы, настройки,
`EngineDelta`, `DataProfileTest`, `StagedAssetsTest`, `EngineDataTest`,
`EngineDataStagingTest` (группы манифеста, активный язык, Q6 по
`context_model`, ленивый emoji, инкрементальное обновление и восстановление),
логирование и разбор состояния. Инструментальные тесты собираются задачей
`:app:assembleDebugAndroidTest`. Сквозные сценарии устройства и эмулятора
описаны в [android.md](android.md) и [testing-matrix.md](testing-matrix.md).

Оффлайн self-test инструментов:

```bash
python3 tools/android_e2e.py --self-test
python3 tools/phone_e2e.py --self-test
python3 tools/maestro_e2e.py --self-test
python3 tools/bench_engine.py --self-test
python3 tools/bench_interaction.py --self-test
python3 tools/ci/bench_trend.py --self-test
python3 tools/ci/bench_gate.py --self-test
python3 tools/gen_morphology_data.py --self-test
python3 tools/pull_debug_logs.py --self-test
```

Анализ debug-логов реализован на Blood (`./build/betterkb analyze-logs`),
поэтому отдельного Python self-test у него нет; его тесты идут в `blood test`.

Полезные команды Blood 0.0.30:

```bash
blood guide
blood show --docs <символ>
blood map --sig <пакет>
```

Чек-лист перед завершением изменений:

```bash
blood check
blood test
blood lint
```

Если менялся код Android-движка, ABI или публичные данные, дополнительно
соберите APK по [build.md](build.md), прогоните JUnit и проверьте
`check-public-assets --verify` и APK assets.

## Инструменты

`tools/` содержит публичные генераторы, проверки и CI-скрипты:

| Скрипт | Что делает | Запуск |
|---|---|---|
| `gen_morphology_data.py` | Генерирует или проверяет `data/open_morphology/` из pinned AOSP LatinIME, Hunspell ru_RU и SCOWL | `python3 tools/gen_morphology_data.py --verify` |
| `fetch_tatoeba.sh` | Скачивает pinned Tatoeba экспорт, проверяет размер и SHA-256 и запускает `prepare-corpus` | `tools/fetch_tatoeba.sh --lang ru --out ...` |
| `fetch_newsru_slice.sh` | Скачивает sitemap NEWSru.com и выбранные статьи с задержкой, пишет manifest и SHA-256 | `tools/fetch_newsru_slice.sh --out-dir ... --betterkb ./build/betterkb` |
| `gen_themes.py` | Генерирует открытые темы и chameleon-таблицу | `python3 tools/gen_themes.py` |
| `gen_icons.py` | Конвертирует SVG Material Icons в Android vector drawables | `python3 tools/gen_icons.py` |
| `smoke_cli.py` | Дымовые проверки CLI: словари, подсказки, автокоррекция, свайп, эмодзи, раскладки, ошибки, `eval golden`, `eval report --json`, логирование | `python3 tools/smoke_cli.py ./build/betterkb` |
| `bench_engine.py` | Замеры CLI и in-process сценариев движка, сравнение с baseline | `python3 tools/bench_engine.py ./build/betterkb --repeats 7` |
| `bench_interaction.py` | Замеры взаимодействий и границ FFI/JSON | `python3 tools/bench_interaction.py ./build/betterkb --ffi-lib ./build/libbetterkb_core.so --repeats 7` |
| `ci/bench_gate.py` | Гейт регрессий вокруг `bench_engine.py` | `python3 tools/ci/bench_gate.py --self-test` |
| `ci/bench_trend.py` | Сравнение артефактов `bench.yml` и `android-bench.yml`, отчёт JSON/Markdown и опциональный `--gate` | `python3 tools/ci/bench_trend.py --self-test` |
| `ci/blood_report.py` | Разбор вывода `blood test`, падение на нуле тестов или ошибках | `python3 tools/ci/blood_report.py --log blood-test.log` |
| `ci/cli_perf.py` | Report-only замер латентности CLI | `python3 tools/ci/cli_perf.py ./build/betterkb` |
| `ci/jni_signature_check.py` | Проверка соответствия JNI сигнатур Java и C | `python3 tools/ci/jni_signature_check.py` |
| `ci/retry.sh` | Повтор Gradle/Maven шагов в CI | `bash tools/ci/retry.sh <cmd>` |
| `android_e2e.py` | E2E сценарии через adb и `uiautomator`, `--self-test` без устройства | `python3 tools/android_e2e.py --serial <id> --scenario all --out artifacts` |
| `phone_e2e.py` | Обёртка с бэкапом и восстановлением `betterkb_ui.xml` и `state.txt` | `python3 tools/phone_e2e.py --serial <id> --scenario all` |
| `maestro_e2e.py` | Обёртка Maestro flows для debug APK | `python3 tools/maestro_e2e.py --serial <id> --flow smoke` |
| `pull_debug_logs.py` | Выгрузка и слияние debug-логов с устройства | `python3 tools/pull_debug_logs.py --serial <id> --out betterkb-logs` |
| `analyze-logs` (Blood CLI) | Отчёт по merged логам и метрикам, фильтры и JSON для агентов | `./build/betterkb analyze-logs betterkb-logs/betterkb-perf-merged.log` |

## Работа с публичными данными

### Как пересобрать `data/public/`

1. Скачайте pinned источники в кэш вне репозитория по таблице в
   [public-data-pack.md](public-data-pack.md) и проверьте их SHA-256.
2. Запустите `./build/betterkb gen-public-pack --sources-dir <cache>`.
3. Проверьте diff `data/public/`, `data/licenses/public/` и манифеста.
   Генератор детерминирован: одинаковый кэш даёт одинаковые байты.
4. Запустите `./build/betterkb check-public-assets --verify` и тесты Blood в
   CI.

### Как обновить модели Q6

Модели генерируются только вручную через `.github/workflows/q6-data.yml` из
pinned Tatoeba экспорта. Порядок действий, конфигурация и копирование
артефактов в `data/public/q6/` описаны в [q6-public-data.md](q6-public-data.md).
Не коммитьте сырые корпуса, подготовленные предложения, held-out файлы или
полные карты атрибуции.

### Как добавить данные в APK

1. Добавьте файл в публичный источник подходящего пакета (`data/public/`,
   `data/public/q6/` или `data/open_morphology/`) и обновите manifest.
2. Если файл нужен Android-приложению, добавьте его в `syncEngineAssets` или
   `syncLicenseAssets` в `mobile/android/app/build.gradle`.
3. Если движок должен распаковывать файл в `filesDir/engine-data`, добавьте
   его в нужную группу `engineDataGroups` в `build.gradle` (манифест
   сгенерируется автоматически) и в `FILES` в `EngineData.java` для
   compat-проверок.
4. Обновите проверки в CI и документацию. Пересоберите APK по
   [build.md](build.md).

### Как добавить ABI-функцию движка

1. Добавьте `@export("bkb_*")` функцию в подходящий
   `app/betterkb-mobile/ffi/*.blood`.
2. Объявите её в `mobile/android/app/src/main/jni/betterkb_jni.c`.
3. Добавьте обёртку в `NativeEngine.java` и при необходимости метод в
   `Engine.java`.
4. Покройте тестом в `app/betterkb-mobile/tests/`, проверьте JNI parity и
   пересоберите APK.

## CI и ветки

- Рабочая ветка разработки: `dev`. Pull request'ы открываются в `dev`.
- `.github/workflows/ci.yml` запускается на PR в `dev`, push в `dev` и
  `workflow_dispatch` при изменениях в `pkg/**`, `app/**`, `data/**`,
  `fixtures/**`, `mobile/**`, `tools/**`, `docs/**`, `e2e/**`, `workspace.blood`,
  `.github/workflows/*.yml` или `.github/actions/**`.
- Jobs: `check` выполняет `blood check/test/lint`, JNI signature parity,
  self-test инструментов, `gen_morphology_data.py --verify`, сборку CLI,
  `check-public-assets --verify`, `smoke_cli.py` и на manual dispatch
  report-only benchmark gate. `android` собирает debug и release APK,
  проверяет публичные и обязательные license assets, запускает JUnit и
  компилирует instrumentation tests. `gate` проверяет, что `check` и
  `android` прошли.
- Общая настройка Android вынесена в `.github/actions/setup-android/action.yml`;
  установка Blood и кэш тулчейна в `.github/actions/setup-blood/action.yml`.
- Concurrency отменяет предыдущий запуск в той же ветке.
- Ручные workflow: `evals.yml`, `bench.yml`, `android-bench.yml`,
  `android-e2e.yml`, `android-release.yml`, `dict-pack.yml`, `q6-data.yml`.
  `evals.yml` запускает report-only эвалы по `suite` (`all` по умолчанию или
  `external_q6`, `scoring`, `pool`, `deferred`, `guard`, `replays`, `latency`).
  Их входные параметры и артефакты описаны в [eval.md](eval.md),
  [build.md](build.md) и [q6-public-data.md](q6-public-data.md).
- Артефакты CI хранятся ограниченное время: `betterkb-linux-x64`,
  `betterkb-mobile-apk`, `betterkb-android-test-reports`,
  `betterkb-bench-gate`, `betterkb-bench-results`,
  `betterkb-android-bench-results`, `betterkb-maestro-e2e`,
  `betterkb-release-<abi>`, `dict-packs`, `q6-data`, `q6-eval-data`,
  `betterkb-autocorrect-scoring-diag`, `betterkb-autocorrect-guard-diag`.

## Документация и процесс

- Обзор проекта и быстрый старт: [README.md](../README.md).
- Сборка и окружение: [build.md](build.md).
- Карта backend: [backend-architecture.md](backend-architecture.md).
- Android: [android.md](android.md) и
  [android-architecture.md](android-architecture.md).
- Публичные данные и модели: [public-data-pack.md](public-data-pack.md),
  [q6-public-data.md](q6-public-data.md), [context-lm-format.md](context-lm-format.md),
  [context-lm-runtime.md](context-lm-runtime.md).
- Лицензии и clean-room политика: [clean-room.md](clean-room.md).
- Оценка, бенчмарки и workflow: [eval.md](eval.md).
- Ошибки и решения: [troubleshooting.md](troubleshooting.md).

При изменении поведения, команд или публичных данных обновляйте
соответствующее руководство, индекс [README.md](README.md) и корневой README.
