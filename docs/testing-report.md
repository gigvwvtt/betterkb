# Обзор тестирования

В документе описаны уровни проверок betterkb, команды для локального запуска
и артефакты CI. Матрица покрытия по функциям, настройкам и ручным проверкам
находится в [testing-matrix.md](testing-matrix.md).

## Уровни проверок

| Уровень | Команда | Что проверяет |
|---|---|---|
| Blood | `blood check`, `blood test`, `blood lint` | Типы и семантика, тесты workspace, линтер. Тесты лежат в `pkg/kb/**/*_tests.blood`, `app/betterkb/tests/` и `app/betterkb-mobile/tests/`. CI разбирает вывод `blood test` через `tools/ci/blood_report.py` и падает при нуле тестов или ошибках. |
| Self-test инструментов | `python3 tools/android_e2e.py --self-test`, `python3 tools/phone_e2e.py --self-test`, `python3 tools/maestro_e2e.py --self-test`, `python3 tools/bench_engine.py --self-test`, `python3 tools/bench_interaction.py --self-test`, `python3 tools/ci/bench_trend.py --self-test`, `python3 tools/ci/bench_gate.py --self-test`, `python3 tools/gen_morphology_data.py --self-test`, `python3 tools/pull_debug_logs.py --self-test` (анализатор логов на Blood проверяется в `blood test` через `pkg/kb/log_analysis/log_analysis_tests.blood` и `app/betterkb/tests/log_analysis_tests.blood`) | Оффлайн-проверки парсинга, геометрии, бэкапов, бенчмарк-обвязки, генератора морфологии и Blood-анализатора логов без устройства и сборки. |
| Публичные данные | `./build/betterkb check-public-assets --verify`, `python3 tools/gen_morphology_data.py --verify` | Манифест, SHA-256 и размеры файлов и лицензий, allowlist, отсутствие непубличных имён, хэшей и токенов, происхождение Q6 и морфологии. |
| CLI smoke и eval | `python3 tools/smoke_cli.py ./build/betterkb`, `./build/betterkb eval golden`, `./build/betterkb eval report --json` | Словари, подсказки, автокоррекция, свайп, эмодзи, раскладки, ошибки, golden-снимки и JSON-отчёт eval. |
| Android JUnit | `cd mobile/android && ./gradlew --no-daemon testDebugUnitTest` | Java-хелперы, жесты и геометрия, темы, `EngineDelta`, `DataProfileTest`, `StagedAssetsTest`, `EngineDataTest`, `EngineDataStagingTest`, логирование и разбор состояния. |
| Android сборка | `bash mobile/build.sh --all` или `pwsh -File mobile/build.ps1` | Debug и release APK, JNI, staging публичных данных и лицензий. CI-проверка asset list падает при отсутствии обязательного публичного файла или наличии непубличного. |
| Устройство и эмулятор | `python3 tools/android_e2e.py --serial <id> --scenario all --out artifacts` | Сценарии debug-сборки через `DebugActivity`: `start`, `type`, `swipe`, `delete`, `settings`, `hold`, `actions`, `launcher`, `ime`. |
| Безопасный прогон | `python3 tools/phone_e2e.py --serial <id> --scenario all` | Бэкап `betterkb_ui.xml` и `state.txt` через `run-as`, запуск сценария и восстановление в `finally`, включая падение или таймаут. |
| Maestro | `python3 tools/maestro_e2e.py --serial <id> --all` | UI-сценарии `DebugActivity` на эмуляторе или устройстве, подробности в [e2e/README.md](../e2e/README.md). |

## Сценарии device e2e

`tools/android_e2e.py` требует debug APK для UI-сценариев, потому что
`DebugActivity` есть только в debug-сборке. Сценарий `ime` проверяет реальный
`BetterKbService` на arm64-устройстве или эмуляторе: включение и выбор IME,
показ окна, геометрию клавиш, ввод `привет` и отсутствие падений. Если IME
нельзя включить, `--scenario all` пишет `SKIP`, а явный `--scenario ime`
завершается ненулевым кодом.

TinyDroid не поддерживает сторонние IME, поэтому на нём `--scenario all`
проверяет только `DebugActivity`, а `ime` помечается как `SKIP`. Для полной
проверки IME нужен реальный arm64-девайс или эмулятор с ARM-трансляцией.

Логи и метрики debug-сборки описаны в [logging.md](logging.md). Экспорт без
`run-as` доступен через broadcast `ru.betterkb.mobile.action.EXPORT_DEBUG_LOGS`
в debug-манифесте. Release-сборка логи не пишет и не создаёт файлов.

## CI и ручные workflow

- `.github/workflows/ci.yml`: jobs `check`, `android`, `gate`.
  - `check`: `blood check/test/lint`, JNI signature parity, self-test
    инструментов, `gen_morphology_data.py --verify`, сборка CLI,
    `check-public-assets --verify`, `smoke_cli.py` и на manual dispatch
    report-only benchmark gate.
  - `android`: сборка debug и release APK, проверка публичных и license
    assets, JUnit, компиляция instrumentation tests.
  - `gate`: требует успеха `check` и `android`.
- `.github/workflows/evals.yml`: manual dispatch, input `suite` (`all` по
  умолчанию, либо `external_q6`, `scoring`, `pool`, `deferred`, `guard`,
  `replays`, `latency`). Собирает CLI и публичные данные один раз, затем
  параллельно запускает report-only эвалы, replay, latency probe и выгрузку
  диагностических артефактов.
- `.github/workflows/android-e2e.yml`: manual dispatch, запускает Maestro
  flows на API 35 `google_apis` x86_64 с ARM-трансляцией и затем
  `connectedDebugAndroidTest`.
- `.github/workflows/android-bench.yml`: manual dispatch, instrumentation
  бенчмарки на эмуляторе API 35.
- `.github/workflows/bench.yml`: manual dispatch, engine и interaction
  бенчмарки, сравнение с `compare_ref`, тренд и опциональный порог.
- `.github/workflows/android-release.yml`: manual dispatch, release APK для
  матрицы ABI, проверка библиотек и подписи, артефакты и опциональный
  GitHub Release.
- `.github/workflows/dict-pack.yml`: manual dispatch, сборка CLI и
  перегенерация `ru_frequency.bkdict` и `en_frequency.bkdict` из
  закоммиченных `data/public/*_frequency.txt` через `betterkb gen-dict-pack`
  с выгрузкой артефакта `dict-packs`.
- `.github/workflows/q6-data.yml`: manual dispatch, подготовка Tatoeba и
  генерация Q6 моделей.

## Исторические заметки

Ранние ручные прогоны проверяли debug-сборку на TinyDroid (Android 11) и
реальном Android-устройстве: отрисовку клавиатуры, тапы, кандидатов,
next-word, RU/EN, свайп, удаление, настройки, удержание, быстрые действия,
темы и экран настройки вида. Они относились к промежуточным коммитам и
использовали более старые наборы данных. Актуальные результаты и логи
следует брать из CI и артефактов workflow, а не из таблиц прошлых прогонов.
