# Устранение неполадок

## Сборка desktop-версии

### `blood` не найден или не компилирует

- Проверьте: `blood --version` (ожидается 0.0.30) и наличие `blood` в `PATH`.
- Windows-тулчейн Blood: Clang 16+, `lld-link`, MSVC Build Tools. Проверка:
  `~/.config/opencode/scripts/doctor.ps1`.
- Для сборки под Android `mobile/build.ps1` сам задаёт `BLOOD_CC` — не
  переопределяйте его вручную на обычный clang.

### `data not found` / пустые словари и раскладки

- Запускайте `build\betterkb.exe` из корня репозитория (где лежит `data/`) или
  из `app/betterkb` (тогда используется `../../data`).
- Либо задайте явно:
  ```powershell
  $env:BETTERKB_DATA = "D:\repos\personal\betterkb\data"
  ```
- Проверьте, что в каталоге данных есть `languages.tsv`, словари и т.д.

### Флаг `--data DIR` не работает

В текущей сборке каталог данных переопределяется только переменной
`BETTERKB_DATA`; `--data` в справке фактически пропускает аргументы, но не
меняет путь. Используйте `BETTERKB_DATA`.

## Сборка Android APK

### `Android SDK not found. Set ANDROID_HOME.`

Скрипт ищет SDK в `ANDROID_HOME`, `ANDROID_SDK_ROOT`,
`D:\Programs\Android\Sdk` и `%LOCALAPPDATA%\Android\Sdk`. Задайте:

```powershell
$env:ANDROID_HOME = "D:\Programs\Android\Sdk"
```

Убедитесь, что установлены `platforms;android-36`, `build-tools;36.0.0`,
`platform-tools`.

### `Android NDK not found. Set ANDROID_NDK_HOME.`

Установите NDK 27.1.12297006 (`sdkmanager "ndk;27.1.12297006"`) или задайте:

```powershell
$env:ANDROID_NDK_HOME = "D:\Programs\Android\Sdk\ndk\27.1.12297006"
```

Скрипт проверяет `ANDROID_NDK_HOME`, `ANDROID_NDK_ROOT`, затем берёт последний
NDK из `%ANDROID_HOME%\ndk`.

### Ошибка JDK / `JAVA_HOME` / Gradle не стартует

Нужен JDK 17+ (проверено на Temurin 21). Проверьте `java -version` и
`$env:JAVA_HOME`; при необходимости:

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21..."
```

### Gradle не скачивает зависимости / висит на wrapper

Gradle wrapper скачивает `gradle-8.14.3-bin.zip` с `services.gradle.org` при
первом запуске. Нужен доступ в сеть (или прокси); проверьте
`mobile/android/gradle/wrapper/gradle-wrapper.properties` и каталог
`~/.gradle`. Повторите `pwsh -File mobile\build.ps1`.

### `libbetterkb_core.so` или JNI не собираются

- Убедитесь, что NDK действительно 27.x и в
  `<NDK>\toolchains\llvm\prebuilt\windows-x86_64\bin` есть `clang.exe` и
  `aarch64-linux-android28-clang.cmd`.
- Запускайте `mobile\build.ps1` из PowerShell, а не из нестандартной оболочки,
  где не работают `.cmd` или переменные окружения.
- `local.properties` создаётся скриптом автоматически; при ручной сборке без
  него задайте `ANDROID_HOME` или создайте файл с `sdk.dir=...`.

### Изменения в `data/` не попали в APK

Проверьте, что имя файла есть в `engineFiles` в
`mobile/android/app/build.gradle` (и в `EngineData.FILES`, если файл должен
распаковываться в `filesDir`). Затем очистите сборочные каталоги и
пересоберите — команды в разделе «Очистка» в [build.md](build.md).

## Установка и запуск APK

### `INSTALL_FAILED_NO_MATCHING_ABIS`

APK содержит только `arm64-v8a`: Blood собирает цель `android-arm64`, других
Android-целей у сборки движка нет. Нужно реальное ARM64-устройство или
ARM64-эмулятор с поддержкой трансляции; x86/x86_64-эмулятор не подойдёт.

### `INSTALL_FAILED_UPDATE_INCOMPATIBLE` / подпись не совпадает

Установленная ранее версия подписана другим ключом. Удалите её и установите
заново:

```powershell
adb uninstall ru.betterkb.mobile
adb install -r build\betterkb-mobile-release.apk
```

### Клавиатура not включена / не появляется в списке

```powershell
adb shell ime list -s
adb shell ime enable ru.betterkb.mobile/.BetterKbService
adb shell ime set ru.betterkb.mobile/.BetterKbService
adb shell settings get secure default_input_method
```

Также проверьте вручную: «Настройки → Система → Языки и ввод → Экранная
клавиатура» — включить **betterkb (RU/EN)** и выбрать её как текущую.

### TinyDroid не даёт включить betterkb

В TinyDroid v0.11.4 нет страницы настроек IME и нельзя включить сторонний
`InputMethodService`: это ограничение среды, а не приложения. Проверяйте
активацию клавиатуры на реальном arm64-устройстве или обычном эмуляторе
Android. Подробности в [testing-report.md](testing-report.md).

### `android_e2e.py` не находит `DebugActivity` или пропускает `ime`

- `DebugActivity` есть только в debug APK (`build/betterkb-mobile-debug.apk`);
  release-сборка его не содержит. Для UI-сценариев устанавливайте debug APK.
- `--self-test` работает без устройства и проверяет только парсинг геометрии
  и IME-вывода. В нём сценарий `ime` помечается `SKIP unsupported`.
- Сценарий `ime` требует arm64-устройство или эмулятор, где можно включить
  сторонний `InputMethodService`. В `--scenario all` невозможность включить
  IME даёт `SKIP`, а явный `--scenario ime` завершается ненулевым кодом,
  потому что запрошенная проверка не выполнилась.
- На TinyDroid UI-сценарии идут через `DebugActivity`; после установки нового
  APK поверх старой регистрации `am start` может запустить старый файл.
  Очистите `storage/` TinyDroid и запустите его с `--app <свежий-debug.apk>`
  (см. [testing-report.md](testing-report.md)).

### Приложение падает при запуске

Посмотрите стек:

```powershell
adb logcat -c
adb shell am start -n ru.betterkb.mobile/.SettingsActivity
adb logcat AndroidRuntime:E *:S
```

Частые причины: неподходящая ABI (см. выше), повреждённые/отсутствующие
данные в assets (пересоберите APK), несовместимая версия Android (нужен API 28+).
Настройки грузят движок асинхронно; если упал `EngineHolder` или не хватает
файла в `EngineData.FILES`, проверьте, что `syncEngineAssets` положила все
10 базовых файлов в APK (`aapt2 dump` или пересборка после очистки).

## Проверки Blood

### `blood lint` выдаёт замечания

Advice-подсказки допустимы; warning'и и ошибки нужно исправлять. Запускайте
`blood test`, `blood check`, `blood lint` из корня репозитория (где находится
`workspace.blood`).
