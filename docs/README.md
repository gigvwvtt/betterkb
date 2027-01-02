# Документация betterkb

Полный набор инструкций по сборке, использованию, данным, моделям и
разработке проекта. Публичная документация описывает только открытое ядро
betterkb и данные под permissive- или attribution-лицензиями.

## Обзор и разработка

| Документ | О чём |
|---|---|
| [../README.md](../README.md) | Обзор проекта, быстрый старт, карта пакетов и лицензии |
| [build.md](build.md) | Сборка desktop-версии и Android APK: требования, staging публичных данных, debug/release, подпись, проверка, очистка |
| [development.md](development.md) | Структура репозитория, тесты, инструменты, работа с публичными данными и CI |
| [backend-architecture.md](backend-architecture.md) | Карта Blood-пакетов, поток данных, логирование, точки расширения и проверки |
| [memory-architecture.md](memory-architecture.md) | Модель retained-памяти словарей и Q6, аудит представления и план streaming-генератора |
| [android-architecture.md](android-architecture.md) | Карта Android-слоя: потоки, быстрый путь JNI, классы Java, тесты и CI |
| [settings-frontend-architecture.md](settings-frontend-architecture.md) | Архитектура настроек: хост, feature-контроллеры, порты, оптимизации, observability и QA-чеклист |
| [tuning.md](tuning.md) | Тюнинг автокоррекции: параметры, границы, пресеты, адаптивный тюнер и наблюдаемость |
| [troubleshooting.md](troubleshooting.md) | Частые ошибки сборки, данных и Android |
| [usage.md](usage.md) | CLI и REPL: команды, примеры, каталог данных |
| [logging.md](logging.md) | Debug-логи, метрики, экспорт с устройства и анализатор |
| [blood-update.md](blood-update.md) | Закрепление Blood 0.0.30 и статус миграции на stdlib |
| [decisions/README.md](decisions/README.md) | Решения по архитектуре: владение словарными паками, границы доступа и отложенный mmap |
| [superpowers/specs/2026-12-30-betterkb-design.md](superpowers/specs/2026-12-30-betterkb-design.md) | Заметка об открытой архитектуре и решениях по публичным данным |

## Публичные данные, модели и лицензии

| Документ | О чём |
|---|---|
| [public-data-pack.md](public-data-pack.md) | Состав `data/public/`, источники, лицензии, генерация и проверка |
| [dictionary-pack-format.md](dictionary-pack-format.md) | Формат BKD1/BKD2 словарных паков, загрузчик и пользовательский локальный частотный список |
| [q6-public-data.md](q6-public-data.md) | Закоммиченные модели Q6: размеры, SHA-256, источник, лицензия и атрибуция |
| [context-lm-format.md](context-lm-format.md) | Токенизация, train/held-out/validation split, подсчёт, прунинг, квантизация, backoff и формат BKLM v1/v2/v3 |
| [context-lm-runtime.md](context-lm-runtime.md) | Загрузка моделей, скоринг, интеграция с next-word, флаг `context_model` и диагностика |
| [context-lm-data.md](context-lm-data.md) | Ручной пайплайн подготовки корпуса Tatoeba и обязательства атрибуции |
| [clean-room.md](clean-room.md) | Политика чистых лицензий, allowlist, атрибуция, проверки и правила добавления данных |
| [eval.md](eval.md) | Детерминированные eval-наборы, golden-снимки, бенчмарки и GitHub Actions |

## Дополнительно

| Документ | О чём |
|---|---|
| [../mobile/README.md](../mobile/README.md) | Android-приложение: возможности, архитектура, сборка и проверка |
| [android.md](android.md) | Установка приложения, включение IME, жесты и отладка через adb |
| [android-public-data.md](android-public-data.md) | Публичные данные в APK, debug-профили и экран лицензий |
| [android-instrumentation.md](android-instrumentation.md) | Инструментальные тесты жестов на устройстве или эмуляторе |
| [enter-key-actions.md](enter-key-actions.md) | Обработка клавиши Enter в Android IME: редакторные действия, key event и многострочный ввод |
| [benchmarks.md](benchmarks.md) | Бенчмарки движка и взаимодействий, baseline, тренды и CI workflow |
| [testing-matrix.md](testing-matrix.md) | Матрица покрытия и ручных проверок |
| [testing-report.md](testing-report.md) | Обзор проверок, CI и результатов тестирования |
| [feature-matrix.md](feature-matrix.md) | Матрица возможностей движка и Android-слоя |

## Быстрая сборка и проверка

```bash
blood check
blood test
blood lint

cd app/betterkb
blood build -o ../../build/betterkb
cd ../..

./build/betterkb check-public-assets --verify
./build/betterkb eval golden
```

Подробности по зависимостям и окружению в [build.md](build.md) и
[development.md](development.md). Правила публичных данных и лицензий в
[clean-room.md](clean-room.md). Список workflow и метрик в [eval.md](eval.md).
