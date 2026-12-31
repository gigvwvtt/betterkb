# Сборка betterkb

В этом руководстве — сборка desktop-версии (`betterkb.exe`, CLI + REPL) и
Android-приложения (`betterkb-mobile-*.apk`). Все команды выполняются из корня
репозитория, если не указано иное.

## 1. Требования

### Общие

| Компонент | Версия / где взять | Зачем |
|---|---|---|
| Blood | 0.0.25 в CI (`blood --version`); локально проверялся 0.0.28 | компилятор языка Blood |
| Clang + lld-link + MSVC Build Tools | Clang 16+ | сборка desktop-версии на Windows |
| PowerShell | Windows PowerShell 5.1+ или PowerShell 7 (`pwsh`) | запуск `mobile/build.ps1` |
| JDK | 17+ (проверено на Temurin 21), задать `JAVA_HOME` | Gradle и компиляция Java-слоя Android |
| Android SDK | `platforms/android-36`, `build-tools/36.0.0`, `platform-tools` | сборка и установка APK |
| Android NDK | `27.1.12297006` | кросс-компиляция движка и JNI под Android |
| Python | 3.10+ (опционально) | скрипты из `tools/` для извлечения данных |
| adb | входит в `platform-tools` (опционально) | установка и отладка APK на устройстве |

Проверка Blood-тулчейна в этом окружении:

```powershell
~/.config/opencode/scripts/doctor.ps1
```

Установка компонентов Android SDK через `sdkmanager` (пример):

```powershell
sdkmanager "platforms;android-36" "build-tools;36.0.0" "platform-tools" "ndk;27.1.12297006"
```

> `mobile/build.ps1` рассчитан на Windows (ищет `windows-x86_64` в NDK и
> запускает `gradlew.bat`). На Linux/macOS используйте `mobile/build.sh`
> (`--debug`, `--release` или `--all`), он делает те же шаги через `./gradlew`.

### Переменные окружения

| Переменная | Назначение |
|---|---|
| `JAVA_HOME` | каталог JDK 17+ |
| `ANDROID_HOME` / `ANDROID_SDK_ROOT` | каталог Android SDK |
| `ANDROID_NDK_HOME` / `ANDROID_NDK_ROOT` | каталог Android NDK (если не задан, скрипт берёт последний NDK из `%ANDROID_HOME%\ndk`) |
| `BLOOD_CC` | компилятор C для Blood; `build.ps1` сам выставляет его в NDK `clang.exe` |
| `BETTERKB_DATA` | каталог с данными движка для desktop-версии (переопределяет поиск `data` / `../../data`) |

`mobile/build.ps1` умеет находить SDK сам: проверяет `ANDROID_HOME`,
`ANDROID_SDK_ROOT`, затем `D:\Programs\Android\Sdk` и
`%LOCALAPPDATA%\Android\Sdk`. NDK ищется в `ANDROID_NDK_HOME`,
`ANDROID_NDK_ROOT`, затем берётся последняя версия из `%ANDROID_HOME%\ndk`.

## 2. Сборка desktop-версии (CLI и REPL)

```powershell
cd D:\repos\personal\betterkb

blood test                                   # 130 тестов движка, свайпа, CLI, mobile ABI
blood check                                  # проверка типов/семантики
blood lint                                   # линтер (advice-подсказки допустимы)

cd app\betterkb
blood run -- features                        # запуск без сборки exe
blood run -- swipe ru привет
blood build -o ..\..\build\betterkb.exe      # готовый бинарник
cd ..\..
build\betterkb.exe help
```

Данные ищутся так: переменная `BETTERKB_DATA` → каталог `data` в текущей
рабочей папке → `../../data` (для запуска из `app/betterkb`). Поэтому
`build\betterkb.exe` запускайте из корня репозитория или задавайте
`BETTERKB_DATA`. Подробнее о командах — в [usage.md](usage.md).

## 3. Сборка Android APK

### Быстрый способ

```powershell
# debug APK -> build\betterkb-mobile-debug.apk
pwsh -File mobile\build.ps1

# release APK -> build\betterkb-mobile-release.apk
pwsh -File mobile\build.ps1 -Release

# если blood не в PATH, можно указать путь явно
pwsh -File mobile\build.ps1 -Release -Blood "C:\path\to\blood.exe"
```

На Linux/macOS те же шаги запускает `mobile/build.sh`:

```bash
bash mobile/build.sh --debug
bash mobile/build.sh --release
bash mobile/build.sh --all
```

Результат:

| Команда | Артефакт | Подпись |
|---|---|---|
| `mobile\build.ps1` / `mobile/build.sh --debug` | `build\betterkb-mobile-debug.apk` | dev-ключ `betterkb-dev.keystore`, `android:debuggable` |
| `mobile\build.ps1 -Release` / `mobile/build.sh --release` | `build\betterkb-mobile-release.apk` | dev-ключ `betterkb-dev.keystore` (устанавливается напрямую, но не для публикации в магазинах) |

`mobile/build.sh` дополнительно принимает `--abi <abi>`, `--version-name <name>`
и `--version-code <n>` (и `--list-abis`). С `--abi` APK получает имя с ABI:
`build/betterkb-mobile-release-arm64-v8a.apk`. Без `--abi` сохраняются старые
имена. `build.gradle` принимает override-свойства `-PbetterkbVersionName` и
`-PbetterkbVersionCode`, значения по умолчанию — `0.1.0` / `1`.

### Ручной релизный workflow (GitHub Actions)

Файл `.github/workflows/android-release.yml` лежит в default-ветке `main` (иначе
ручной `workflow_dispatch` не появляется в UI) и по умолчанию собирает код из
`dev`. Запуск: Actions → **Android Release** → **Run workflow**.

Входные параметры: `source_ref` (ветка/тег/коммит, по умолчанию `dev`),
`version_name` (`0.1.0`), `version_code` (`1`), `tag` (необязательный тег
GitHub Release; пусто — только artifacts) и `prerelease`.

Workflow собирает release-APK для каждого ABI из матрицы (сейчас только
`arm64-v8a`: Blood поддерживает лишь цель `android-arm64`), проверяет наличие
`lib/<abi>/libbetterkb_core.so`, `libbetterkb_jni.so` и подпись через
`apksigner`, выкладывает artifacts `betterkb-release-<abi>`. Если задан `tag`,
создаётся или обновляется GitHub Release с APK и `SHA256SUMS`. Для подключения
следующих ABI нужно добавить строку в матрицу workflow и маппинг target/clang
в `mobile/build.sh`.

Что делает `mobile/build.ps1`:

1. Находит SDK, NDK и задаёт `BLOOD_CC` = NDK `clang.exe`.
2. Собирает движок:
   `blood build app/betterkb-mobile --emit cdylib --target android-arm64 -o mobile/android/app/src/main/jniLibs/arm64-v8a/libbetterkb_core.so`.
3. Компилирует JNI-мост NDK-компилятором
   `aarch64-linux-android28-clang` из `mobile/android/app/src/main/jni/betterkb_jni.c`
   в `libbetterkb_jni.so` (линковка с `-lbetterkb_core -llog -Wl,-rpath,$ORIGIN`,
   `jni.h` берётся из sysroot NDK).
4. Записывает `mobile/android/local.properties` с `sdk.dir` и запускает
   `gradlew.bat --no-daemon assembleDebug` или `assembleRelease`.
5. Копирует готовый APK в `build/betterkb-mobile-{debug,release}.apk`.

### Ручная сборка (по шагам)

Если нужно собрать без `build.ps1` (или посмотреть, что происходит внутри):

```powershell
$sdk = $env:ANDROID_HOME
$ndk = $env:ANDROID_NDK_HOME
$ndkBin = Join-Path $ndk "toolchains\llvm\prebuilt\windows-x86_64\bin"
$env:BLOOD_CC = Join-Path $ndkBin "clang.exe"
$jniDir = "mobile\android\app\src\main\jniLibs\arm64-v8a"
New-Item -ItemType Directory -Force $jniDir | Out-Null

# 1. Движок Blood -> libbetterkb_core.so
blood build app/betterkb-mobile --emit cdylib --target android-arm64 -o "$jniDir\libbetterkb_core.so"

# 2. JNI-мост -> libbetterkb_jni.so
& (Join-Path $ndkBin "aarch64-linux-android28-clang.cmd") -shared -fPIC -O2 `
    mobile\android\app\src\main\jni\betterkb_jni.c `
    "-L$jniDir" -lbetterkb_core -llog "-Wl,-rpath,`$ORIGIN" `
    -o "$jniDir\libbetterkb_jni.so"

# 3. Gradle (debug или release)
Set-Content -Path mobile\android\local.properties -Value "sdk.dir=$($sdk -replace '\\', '\\')" -Encoding ascii
Push-Location mobile\android
.\gradlew.bat --no-daemon assembleDebug     # или assembleRelease
Pop-Location

# 4. Забрать APK
Copy-Item mobile\android\app\build\outputs\apk\debug\app-debug.apk build\betterkb-mobile-debug.apk
# для release: ...\outputs\apk\release\app-release.apk -> build\betterkb-mobile-release.apk
```

### Gradle-проект

- Gradle wrapper `8.14.3`, Android Gradle Plugin `8.13.2` (`mobile/android/build.gradle`).
- `applicationId` / `namespace`: `ru.betterkb.mobile`, `minSdk 28` (Android 9),
  `compileSdk`/`targetSdk 36`, Java 17, `versionCode 1`, `versionName 0.1.0`.
- Debug- и release-сборки подписаны dev-ключом из `betterkb-dev.keystore`
  (`signingConfig signingConfigs.dev`), `minifyEnabled false`.
- Задача `syncEngineAssets` перед сборкой копирует данные из корневого `data/`
  в `mobile/android/app/src/main/assets/data/` по списку `engineFiles` в
  `mobile/android/app/build.gradle`: 10 базовых файлов движка
  (`ru_swipe_frequency.txt`, `en_50k.txt`, `ru_next_words.bin`, `en_nwpv3.idx`,
  `emoji_rules.tsv`, `emoji_keywords.tsv`, `themes.tsv`, `chameleon.tsv`,
  `extensions.tsv`, `ru_engine_junk.txt`), а также `accents.tsv`, `emojis.json`,
  `fleksy-emojis.json`, `chameleon.json`, `extensions.json` и `fonts/*`
  (кроме `fonts/NotoColorEmojiCompat.ttf`: эмодзи рисуются системным шрифтом,
  поэтому ассет не упаковывается в APK).
- `EngineData` при первом запуске распаковывает 10 базовых файлов из assets в
  `filesDir/engine-data` (см. [android.md](android.md)).
- В APK попадают только нативные библиотеки `arm64-v8a`
  (`libbetterkb_core.so`, `libbetterkb_jni.so`): Blood собирает цель
  `android-arm64`, других Android-целей у сборки движка сейчас нет.

### Подпись release-APK своим ключом

Собранный `build/betterkb-mobile-release.apk` уже подписан dev-ключом и
устанавливается на устройство. Для распространения вне отладки переподпишите
его собственным ключом:

```powershell
$bt = "$env:ANDROID_HOME\build-tools\36.0.0"

# 1. Создать keystore (один раз; пароли и алиас задаются вами)
keytool -genkeypair -v -keystore betterkb-release.jks -alias betterkb `
    -keyalg RSA -keysize 2048 -validity 10000

# 2. Выровнять и подписать
& "$bt\zipalign.exe" -f -p 4 build\betterkb-mobile-release.apk build\betterkb-mobile-aligned.apk
& "$bt\apksigner.bat" sign --ks betterkb-release.jks --ks-key-alias betterkb `
    --out build\betterkb-mobile-signed.apk build\betterkb-mobile-aligned.apk

# 3. Проверить подпись
& "$bt\apksigner.bat" verify --print-certs build\betterkb-mobile-signed.apk
```

### Проверка APK

```powershell
$bt = "$env:ANDROID_HOME\build-tools\36.0.0"
& "$bt\aapt2.exe" dump badging build\betterkb-mobile-release.apk
# в выводе должны быть package: name='ru.betterkb.mobile', provides-component:'ime',
# native-code: 'arm64-v8a'

adb install -r build\betterkb-mobile-release.apk
```

Android JUnit-тесты (7 классов, 37 тестов):

```bash
cd mobile/android
./gradlew --no-daemon testDebugUnitTest
```

Сквозные проверки без устройства и на устройстве:

```bash
python3 tools/android_e2e.py --self-test
python3 tools/android_e2e.py --serial <id> --scenario all --out artifacts
```

UI-сценарии требуют debug APK (с `DebugActivity`), сценарий `ime` требует
arm64-устройство или эмулятор с поддержкой сторонних IME. Инструкция по
включению клавиатуры и отладке в [android.md](android.md).

### Очистка перед пересборкой

```powershell
Remove-Item -Recurse -Force mobile\android\app\build, mobile\android\build, mobile\android\.gradle -ErrorAction SilentlyContinue
Remove-Item -Recurse -Force mobile\android\app\src\main\assets\data -ErrorAction SilentlyContinue
# при необходимости также удалить собранные .so и итоговые APK/EXE
Remove-Item -Recurse -Force mobile\android\app\src\main\jniLibs -ErrorAction SilentlyContinue
Remove-Item -Force build\betterkb-mobile-debug.apk, build\betterkb-mobile-release.apk -ErrorAction SilentlyContinue
```

`mobile/android/.gradle/`, `build/`, `mobile/android/app/build/`,
`mobile/android/local.properties`, `mobile/android/app/src/main/jniLibs/` и
`mobile/android/app/src/main/assets/data/` — генерируемые каталоги, они в
`.gitignore`.

## 4. Полезные команды Blood для разработки

```powershell
blood guide                          # краткая справка по языку/CLI
blood show --docs <символ>           # документация стандартной функции
blood map --sig <пакет>              # сигнатуры пакета
blood test                           # все тесты workspace
blood check                          # статическая проверка
blood lint                           # линтер
```

Blood 0.x — pre-alpha: API и синтаксис могут меняться без обратной
совместимости, поэтому сверяйтесь с установленным компилятором. Подробнее —
в [development.md](development.md) и [troubleshooting.md](troubleshooting.md).
