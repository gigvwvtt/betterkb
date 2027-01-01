# Документация betterkb

Полный набор инструкций по сборке, установке, использованию и разработке проекта.

## Руководства

| Документ | О чём |
|---|---|
| [build.md](build.md) | Сборка desktop-версии (CLI/REPL) и Android APK: требования, `mobile/build.ps1`, ручная сборка, release/debug, подпись, проверка и очистка |
| [android.md](android.md) | Android-приложение: установка APK, включение IME-клавиатуры, использование, жесты, отладка через adb, архитектура и ограничения |
| [android-architecture.md](android-architecture.md) | Карта Android-слоя: потоки, быстрый путь JNI, экраны, ключевые классы, тесты и CI |
| [android-public-data.md](android-public-data.md) | Публичные данные в APK, debug-профили public/private, экран лицензий, adb-инструкции и debug-логи |
| [usage.md](usage.md) | Использование CLI и интерактивного REPL: все команды, примеры, каталог данных |
| [development.md](development.md) | Структура репозитория, архитектура движка, автотесты, работа с данными, Python-инструменты, чек-лист изменений |
| [backend-architecture.md](backend-architecture.md) | Карта backend-модулей Blood: точки входа, ответственность папок и правила расширения |
| [troubleshooting.md](troubleshooting.md) | Частые ошибки и способы их решения |
| [blood-update.md](blood-update.md) | Обновление тулчейна Blood 0.0.30, матрица совместимости и аудит дублирования со stdlib |

## Справочные материалы

| Документ | О чём |
|---|---|
| [../README.md](../README.md) | Обзор проекта, быстрый старт, состав пакетов, лицензии данных |
| [../mobile/README.md](../mobile/README.md) | Android-приложение: возможности, архитектура, сборка и проверка |
| [feature-matrix.md](feature-matrix.md) | Матрица перенесённых функций Fleksy Wave RU и пробелов |
| [reverse-engineering.md](reverse-engineering.md) | Отчёт о реверс-инжиниринге исходного APK |
| [benchmarks.md](benchmarks.md) | Замеры движка, baseline и гейт регрессий |
| [testing-report.md](testing-report.md) | Отчёт о функциональном тестировании |
| [testing-matrix.md](testing-matrix.md) | Матрица покрытия: область, настройка или флаг → Blood/JUnit/e2e/телефон, ручные проверки и пробелы |

## Коротко: собрать APK

```powershell
# из корня репозитория (D:\repos\personal\betterkb)
pwsh -File mobile\build.ps1            # debug  -> build\betterkb-mobile-debug.apk
pwsh -File mobile\build.ps1 -Release   # release -> build\betterkb-mobile-release.apk
adb install -r build\betterkb-mobile-release.apk
```

Подробности по требованиям и окружению в [build.md](build.md), по установке
и включению клавиатуры в [android.md](android.md). APK сейчас собирается только
для `arm64-v8a`: Blood поддерживает цель `android-arm64`.
