# Устранение неполадок

## Сборка desktop-версии

### `blood` не найден или не компилирует

- Проверьте `blood --version`: ожидается `0.0.30`; `blood` должен быть в
  `PATH`.
- Windows-тулчейн Blood: Clang 16+, `lld-link`, MSVC Build Tools.
  Проверьте `blood --version` (ожидается `0.0.30`) и `clang --version` (16+).
- Для сборки под Android `mobile/build.ps1` и `mobile/build.sh` сами задают
  `BLOOD_CC`; не переопределяйте его на обычный clang.

### `data not found` или пустые словари и раскладки

- Запускайте `build/betterkb` из корня репозитория или из `app/betterkb`
  (тогда используется подготовленный `data`/`../../data`, а при его отсутствии
  fallback на `data/public`/`../../data/public`).
- Либо задайте явно:
  ```bash
  export BETTERKB_DATA=/path/to/betterkb-data
  ./build/betterkb dict ru привет
  ```
- В корне каталога данных должны лежать публичные файлы:
  `ru_frequency.txt`, `en_frequency.txt`, `emojis.json`,
  `emoji_keywords.tsv`, `emoji_rules.tsv`, `accents.tsv`, `extensions.tsv`,
  `languages.tsv`, `lang_packs.txt`, `ru_engine_junk.txt`, `themes.tsv`,
  `chameleon.tsv`, `fonts/`, `open_morphology/`, `q6_ru.bin`, `q6_en.bin`.
  Канонические файлы находятся в `data/public/`, `data/public/q6/`,
  `data/open_morphology/`, `data/themes.tsv`, `data/chameleon.tsv`,
  `data/fonts/` и `data/licenses/`. Android staging и CI package собирают
  плоскую раскладку автоматически; для локального CLI можно собрать её в
  `build/data` и указать `BETTERKB_DATA`.
- Отсутствующие необязательные таблицы и модели не должны ронять запуск:
  движок использует пустые таблицы или безопасный fallback, а в debug-лог
  пишет `resource.load_failed` или `context_lm` событие с результатом
  `absent`.

### Флаг `--data DIR` не переключает каталог

В текущей сборке `--data` пропускается парсером глобальных опций и не меняет
путь. Используйте `BETTERKB_DATA`.

### `check-public-assets --verify` завершается с ошибкой

Команда печатает строки `[FAIL]` с путями и причинами и итоговую строку
`SUMMARY: check_public_assets status=FAIL ...`. Типичные причины:

- изменён или отсутствует файл из `data/public/manifest.json`;
- не совпал размер или SHA-256 файла либо лицензии;
- в `data/public/` или `data/public/q6/` лежит неучтённый файл;
- изменён `data/public/q6/manifest.json` без обновления файлов моделей и
  атрибуции;
- в пакете обнаружены запрещённые непубличные имена, хэши или токены.

Не обходите проверку правкой манифеста вручную. Исправьте источник или
пересоберите пакет командой `betterkb gen-public-pack` по
[public-data-pack.md](public-data-pack.md).

### `gen_morphology_data.py --verify` завершается с ошибкой

Проверяет manifest, SHA-256 и размеры файлов `data/open_morphology/` и
копии лицензий. Пересоберите пакет из pinned источников по
`data/open_morphology/README.md`; не правьте manifest вручную.

### Модель Q6 не загружается

- Проверьте, что `q6_ru.bin` или `q6_en.bin` лежит в корне каталога данных
  (в репозитории исходники лежат в `data/public/q6/`; Android staging кладёт
  их плоско в `assets/data/` и `filesDir/engine-data/`).
- Запустите CLI с `--log debug --log-file /tmp/betterkb.log` и найдите
  `src=context_lm ev=q6.load`. Поле `result=` покажет `loaded`, `absent`,
  `malformed`, `checksum` или `unsupported`.
- Проверьте включён ли `context_model` в настройках: при выключенном флаге
  модель не читается, результат `disabled`, а обычный путь предсказания
  продолжает работать.
- Если модель отсутствует или повреждена, движок не падает и использует
  learned-пары и пользовательские n-граммы.

## Сборка Android APK

### `Android SDK not found. Set ANDROID_HOME.`

Скрипт ищет SDK в `ANDROID_HOME`, `ANDROID_SDK_ROOT`,
`D:\Programs\Android\Sdk`, `%LOCALAPPDATA%\Android\Sdk` и
`$HOME/Android/Sdk`. Задайте:

```powershell
$env:ANDROID_HOME = "D:\Programs\Android\Sdk"
```

Убедитесь, что установлены `platforms;android-36`, `build-tools;36.0.0`,
`platform-tools`.

### `Android NDK not found. Set ANDROID_NDK_HOME.`

Установите NDK `27.1.12297006`:

```powershell
sdkmanager "ndk;27.1.12297006"
$env:ANDROID_NDK_HOME = "D:\Programs\Android\Sdk\ndk\27.1.12297006"
```

Скрипт проверяет `ANDROID_NDK_HOME`, `ANDROID_NDK_ROOT`, затем берёт последний
NDK из `ANDROID_HOME/ndk`.

### Ошибка JDK, `JAVA_HOME` или Gradle не стартует

Нужен JDK 17+ (проверено на Temurin 21). Проверьте `java -version` и
`JAVA_HOME`:

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21..."
```

### Gradle не скачивает зависимости

Gradle wrapper скачивает `gradle-8.14.3-bin.zip` с `services.gradle.org` при
первом запуске. Нужен доступ в сеть или прокси; проверьте
`mobile/android/gradle/wrapper/gradle-wrapper.properties` и каталог
`~/.gradle`.

### `libbetterkb_core.so` или JNI не собираются

- Убедитесь, что NDK 27.x установлен и в
  `<NDK>/toolchains/llvm/prebuilt/<host>/bin` есть `clang` и
  `aarch64-linux-android28-clang`.
- Запускайте `mobile/build.ps1` из PowerShell или `mobile/build.sh` из bash.
- `local.properties` создаётся скриптом; при ручной сборке задайте
  `ANDROID_HOME` или создайте файл с `sdk.dir=...`.
- Сейчас Blood собирает только цель `android-arm64`; другие ABI вернут
  ошибку.

### Изменения в данных не попали в APK

Проверьте, что файл входит в `syncEngineAssets` или `syncLicenseAssets` в
`mobile/android/app/build.gradle`. Если файл должен распаковываться в
`filesDir/engine-data`, добавьте его в нужную группу `engineDataGroups`
(манифест генерируется задачей `generateEngineDataManifest`) и в
`EngineData.FILES`. Очистите сборочные каталоги и пересоберите APK по
[build.md](build.md). CI job `android` проверяет список assets в debug и
release APK и упадёт, если обязательный публичный файл (включая
`assets/data/engine_manifest.tsv`) отсутствует или присутствует непубличный.

## Установка и запуск APK

### `INSTALL_FAILED_NO_MATCHING_ABIS`

APK содержит только `arm64-v8a`. Нужно реальное ARM64-устройство или
эмулятор с поддержкой ARM-трансляции; x86/x86_64-образ без трансляции не
подойдёт.

### `INSTALL_FAILED_UPDATE_INCOMPATIBLE` или подпись не совпадает

Установленная версия подписана другим ключом. Удалите её и установите
заново:

```bash
adb uninstall ru.betterkb.mobile
adb install -r build/betterkb-mobile-release.apk
```

### Клавиатура не включена или не появляется в списке

```bash
adb shell ime list -s
adb shell ime enable ru.betterkb.mobile/.BetterKbService
adb shell ime set ru.betterkb.mobile/.BetterKbService
adb shell settings get secure default_input_method
```

Также проверьте вручную: «Настройки → Система → Языки и ввод → Экранная
клавиатура» → включить **betterkb (RU/EN)** и выбрать её как текущую.

### Мало памяти или клавиатура тормозит после смены языка

`switch_language` после успешной загрузки нового языка сразу выгружает
словарь, next-word и Q6 прежнего языка. `bkb_trim_memory` дополнительно
выгружает неактивный словарь/модель и emoji-индекс и возвращает освобождённые
native-страницы ОС; `bkb_close` делает то же после освобождения handle. При
старте Q6 активного языка копируется и загружается фоновой задачей
`startup_q6`, поэтому первые подсказки с контекстом доступны после её
завершения. Активный язык и пользовательские данные остаются. Если неактивный
язык нужен снова, он загрузится при переключении; ошибка загрузки оставит
прежний язык активным. Для отчёта по памяти без устройства используйте
`betterkb memory ru|en`, для debug-логов ищите `src=memory ev=language.unload`,
`ev=engine.memory`, `engine q6 load` и `engine trim`; см.
[memory-architecture.md](memory-architecture.md).

### `android_e2e.py` не находит `DebugActivity` или пропускает `ime`

- `DebugActivity` есть только в debug APK
  (`build/betterkb-mobile-debug.apk`); release его не содержит.
- `--self-test` работает без устройства и проверяет парсинг геометрии и
  IME-вывода; сценарий `ime` в нём помечается `SKIP unsupported`.
- Сценарий `ime` требует arm64-устройство или эмулятор с ARM-трансляцией и
  включением стороннего IME. В `--scenario all` невозможность включить IME
  даёт `SKIP`, явный `--scenario ime` завершается ненулевым кодом.

### Приложение падает при запуске

Посмотрите стек:

```powershell
adb logcat -c
adb shell am start -n ru.betterkb.mobile/.SettingsActivity
adb logcat AndroidRuntime:E *:S
```

Частые причины: неподходящая ABI, повреждённые или отсутствующие данные в
assets (пересоберите APK), несовместимая версия Android (нужен API 28+).
Настройки загружают движок асинхронно; если упал `EngineHolder` или не
хватает файла в `EngineData.FILES`, проверьте, что staging положил все
публичные файлы и `assets/data/engine_manifest.tsv` в APK, а в debug-логах
`betterkb.data` есть `ev=data.stage_failed` с `reason=`. Повреждённый
`filesDir/engine-data/.staged` восстанавливается автоматически; при
необходимости удалите каталог `files/engine-data`.

### Debug-логи и метрики

Debug-сборка пишет `betterkb.perf` в logcat и ротируемые файлы в
`filesDir/logs/betterkb-perf-YYYY-MM-DD.log`. Release-сборка не пишет логи и
не создаёт файлы. Как включить и выгрузить диагностику, описано в
[logging.md](logging.md).

## Проверки Blood

### `blood lint` выдаёт замечания

Advice-подсказки допустимы; warning'и и ошибки нужно исправлять. Запускайте
`blood check`, `blood test`, `blood lint` из корня репозитория, где находится
`workspace.blood`.
