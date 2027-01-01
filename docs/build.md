# Сборка betterkb

В этом руководстве описана сборка desktop-версии (`betterkb`, CLI + REPL) и
Android-приложения (`betterkb-mobile-*.apk`). Все команды выполняются из корня
репозитория, если не указано иное.

## 1. Требования

### Общие

| Компонент | Версия или источник | Зачем |
|---|---|---|
| Blood | 0.0.30, закреплён в CI (`blood --version`) | компилятор и тесты Blood |
| Clang | 16+ | сборка desktop-версии |
| PowerShell | Windows PowerShell 5.1+ или PowerShell 7 (`pwsh`) | `mobile/build.ps1` |
| JDK | 17+ (проверено на Temurin 21), задать `JAVA_HOME` | Gradle и компиляция Java-слоя |
| Android SDK | `platforms/android-36`, `build-tools/36.0.0`, `platform-tools` | сборка и установка APK |
| Android NDK | `27.1.12297006` | кросс-компиляция движка и JNI |
| Python | 3.10+ | публичные генераторы, проверки, e2e и бенчмарки |
| adb | из `platform-tools` | установка и отладка на устройстве |

Проверка Blood-тулчейна:

```powershell
~/.config/opencode/scripts/doctor.ps1
```

Установка Android SDK:

```powershell
sdkmanager "platforms;android-36" "build-tools;36.0.0" "platform-tools" "ndk;27.1.12297006"
```

`mobile/build.ps1` рассчитан на Windows и запускает `gradlew.bat`. На
Linux/macOS используйте `mobile/build.sh` (`--debug`, `--release` или
`--all`); он делает те же шаги через `./gradlew`.

### Переменные окружения

| Переменная | Назначение |
|---|---|
| `JAVA_HOME` | каталог JDK 17+ |
| `ANDROID_HOME` или `ANDROID_SDK_ROOT` | каталог Android SDK |
| `ANDROID_NDK_HOME` или `ANDROID_NDK_ROOT` | каталог Android NDK; если не задан, скрипт берёт последний NDK из `ANDROID_HOME/ndk` |
| `BLOOD_CC` | компилятор C для Blood; `build.ps1`/`build.sh` выставляют его в NDK clang |
| `BETTERKB_DATA` | каталог данных движка для desktop-версии |

`mobile/build.ps1` ищет SDK в `ANDROID_HOME`, `ANDROID_SDK_ROOT`,
`D:\Programs\Android\Sdk` и `%LOCALAPPDATA%\Android\Sdk`. NDK ищется в
`ANDROID_NDK_HOME`, `ANDROID_NDK_ROOT`, затем берётся последняя версия из
`ANDROID_HOME/ndk`. `mobile/build.sh` проверяет `ANDROID_HOME`,
`ANDROID_SDK_ROOT` и `$HOME/Android/Sdk`.

## 2. Сборка desktop-версии

```bash
blood check
blood test
blood lint

cd app/betterkb
blood run -- features
blood run -- swipe ru привет
blood build -o ../../build/betterkb
cd ../..
./build/betterkb help
```

CLI ищет каталог данных в таком порядке:

1. переменная окружения `BETTERKB_DATA`;
2. подготовленный каталог `data` в текущей рабочей папке;
3. fallback на `data/public`;
4. каталог `../../data` или `../../data/public`.

В корне каталога данных должны лежать файлы в публичных именах:
`ru_frequency.txt`, `en_frequency.txt`, `emojis.json`, `emoji_keywords.tsv`,
`emoji_rules.tsv`, `accents.tsv`, `extensions.tsv`, `languages.tsv`,
`lang_packs.txt`, `ru_engine_junk.txt`, `themes.tsv`, `chameleon.tsv`,
`fonts/`, `open_morphology/`, `q6_ru.bin`, `q6_en.bin`. Канонические файлы
пакета лежат в `data/public/`, `data/public/q6/` и `data/open_morphology/`.
Android staging и CI package собирают плоскую раскладку автоматически; для
desktop можно подготовить каталог из этих файлов, например:
`build/data` = `data/public/.` + `data/public/q6/.` + `data/open_morphology` +
`data/themes.tsv` + `data/chameleon.tsv` + `data/fonts` + `data/licenses`, и
указать его в `BETTERKB_DATA`.

Проверка публичного пакета и оценок:

```bash
./build/betterkb check-public-assets --verify
./build/betterkb eval golden
./build/betterkb eval report
./build/betterkb eval report --json
```

Проверка морфологических данных:

```bash
python3 tools/gen_morphology_data.py --verify
```

Подробнее о командах CLI и REPL в [usage.md](usage.md). Описание eval и
workflow в [eval.md](eval.md).

## 3. Сборка Android APK

### Быстрый способ

```powershell
# debug APK -> build\betterkb-mobile-debug.apk
pwsh -File mobile\build.ps1

# release APK -> build\betterkb-mobile-release.apk
pwsh -File mobile\build.ps1 -Release

# если blood не в PATH
pwsh -File mobile\build.ps1 -Release -Blood "C:\path\to\blood.exe"
```

На Linux/macOS:

```bash
bash mobile/build.sh --debug
bash mobile/build.sh --release
bash mobile/build.sh --all
```

Результат:

| Команда | Артефакт | Подпись |
|---|---|---|
| `mobile/build.ps1` или `mobile/build.sh --debug` | `build/betterkb-mobile-debug.apk` | dev-ключ `betterkb-dev.keystore`, `android:debuggable` |
| `mobile/build.ps1 -Release` или `mobile/build.sh --release` | `build/betterkb-mobile-release.apk` | dev-ключ `betterkb-dev.keystore`; подходит для прямой установки, не для публикации в магазинах |

`mobile/build.sh` принимает `--abi <abi>`, `--version-name <name>` и
`--version-code <n>`. Сейчас поддерживается только `arm64-v8a`. С явным
`--abi` APK получает имя с ABI, например
`build/betterkb-mobile-release-arm64-v8a.apk`; без `--abi` используются имена
`build/betterkb-mobile-{debug,release}.apk`. Gradle принимает свойства
`-PbetterkbVersionName` и `-PbetterkbVersionCode`; значения по умолчанию
`0.1.0` и `1`.

### Ручной релизный workflow

Файл `.github/workflows/android-release.yml` запускается вручную через
Actions, Android Release, Run workflow. Входные параметры: `source_ref`
(по умолчанию `dev`), `version_name`, `version_code`, `tag` и `prerelease`.

Workflow собирает release APK для матрицы ABI (сейчас `arm64-v8a`),
проверяет наличие `lib/<abi>/libbetterkb_core.so` и
`lib/<abi>/libbetterkb_jni.so` и подпись через `apksigner`. Артефакт
называется `betterkb-release-<abi>` и хранится 30 дней. Если задан `tag`,
создаётся или обновляется GitHub Release с APK и `SHA256SUMS`.

### Что делает `mobile/build.ps1` и `mobile/build.sh`

1. Находит SDK и NDK, задаёт `BLOOD_CC` равным NDK clang.
2. Собирает движок:
   `blood build app/betterkb-mobile --emit cdylib --target android-arm64 -o mobile/android/app/src/main/jniLibs/arm64-v8a/libbetterkb_core.so`.
3. Компилирует JNI-мост `aarch64-linux-android28-clang` из
   `mobile/android/app/src/main/jni/betterkb_jni.c` в
   `libbetterkb_jni.so` с линковкой `-lbetterkb_core -llog` и
   `-Wl,-rpath,$ORIGIN`; `jni.h` берётся из sysroot NDK.
4. Запускает Gradle `assembleDebug` или `assembleRelease`. Перед сборкой
   задачи `syncEngineAssets` и `syncLicenseAssets` копируют публичные файлы в
   `mobile/android/app/src/main/assets/`.
5. Копирует готовый APK в `build/betterkb-mobile-{debug,release}.apk`.

### Ручная сборка по шагам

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

# 3. Gradle debug или release
Set-Content -Path mobile\android\local.properties -Value "sdk.dir=$($sdk -replace '\\', '\\')" -Encoding ascii
Push-Location mobile\android
.\gradlew.bat --no-daemon assembleDebug
Pop-Location

# 4. Забрать APK
Copy-Item mobile\android\app\build\outputs\apk\debug\app-debug.apk build\betterkb-mobile-debug.apk
```

Для release используйте `assembleRelease` и путь
`mobile/android/app/build/outputs/apk/release/app-release.apk`.

### Gradle-проект и публичные assets

- Gradle wrapper `8.14.3`, Android Gradle Plugin `8.13.2`, Kotlin plugin
  `2.2.20`.
- `applicationId` и `namespace`: `ru.betterkb.mobile`; `minSdk 28`,
  `compileSdk` и `targetSdk 36`; Java 17; `versionCode 1`,
  `versionName 0.1.0`.
- Debug и release подписаны dev-ключом `betterkb-dev.keystore`;
  `minifyEnabled false`.
- `syncEngineAssets` копирует в `assets/data/`:
  `data/public/` (`ru_frequency.txt`, `en_frequency.txt`, `emojis.json`,
  `emoji_keywords.tsv`, `emoji_rules.tsv`, `accents.tsv`, `extensions.tsv`,
  `languages.tsv`, `lang_packs.txt`, `ru_engine_junk.txt`),
  `data/public/q6/` (`q6_ru.bin`, `q6_en.bin`),
  `data/open_morphology/` (шесть runtime-файлов: правила, lexicon binaries,
  irregular и contraction таблицы), `data/themes.tsv`, `data/chameleon.tsv` и
  `data/fonts/*`.
- `syncLicenseAssets` копирует `data/licenses/`, manifest и NOTICE
  публичного пака, manifest и attribution Q6, manifest/README/лицензии
  морфологии в `assets/licenses/`.
- `generateEngineDataManifest` пишет `assets/data/engine_manifest.tsv` с
  группами, размерами и SHA-256 файлов движка. `EngineData` при старте
  распаковывает в `filesDir/engine-data` только нужные группы (core,
  morphology, словарь активного языка, Q6 при включённой `context_model`,
  emoji при первом поиске) и обновляет только изменённые файлы по маркеру
  `.staged`. `emojis.json`, `accents.tsv` и `fonts/*` читает Java-слой из
  активного профиля.
- В APK попадают только нативные библиотеки `arm64-v8a`
  (`libbetterkb_core.so`, `libbetterkb_jni.so`). Других Android-целей у
  Blood сейчас нет.

### Подпись release APK своим ключом

Собранный release APK уже подписан dev-ключом и устанавливается напрямую.
Для распространения вне отладки переподпишите его своим ключом:

```powershell
$bt = "$env:ANDROID_HOME\build-tools\36.0.0"

keytool -genkeypair -v -keystore betterkb-release.jks -alias betterkb `
    -keyalg RSA -keysize 2048 -validity 10000

& "$bt\zipalign.exe" -f -p 4 build\betterkb-mobile-release.apk build\betterkb-mobile-aligned.apk
& "$bt\apksigner.bat" sign --ks betterkb-release.jks --ks-key-alias betterkb `
    --out build\betterkb-mobile-signed.apk build\betterkb-mobile-aligned.apk

& "$bt\apksigner.bat" verify --print-certs build\betterkb-mobile-signed.apk
```

### Проверка APK

```powershell
$bt = "$env:ANDROID_HOME\build-tools\36.0.0"
& "$bt\aapt2.exe" dump badging build\betterkb-mobile-release.apk

adb install -r build\betterkb-mobile-release.apk
```

В выводе `aapt2` должны быть `package: name='ru.betterkb.mobile'`,
`provides-component:'ime'` и `native-code: 'arm64-v8a'`. CI в job `android`
дополнительно распаковывает debug и release APK и проверяет обязательные
публичные и license assets, а также отсутствие непубличных данных.

Android JUnit-тесты:

```bash
cd mobile/android
./gradlew --no-daemon testDebugUnitTest
```

Компиляция instrumentation tests:

```bash
cd mobile/android
./gradlew --no-daemon :app:assembleDebugAndroidTest
```

Оффлайн и устройственные e2e:

```bash
python3 tools/android_e2e.py --self-test
python3 tools/android_e2e.py --serial <id> --scenario all --out artifacts
```

UI-сценарии требуют debug APK с `DebugActivity`. Сценарий `ime` требует
arm64-устройство или эмулятор с поддержкой сторонних IME. Инструкции по
включению клавиатуры и отладке в [android.md](android.md).

### Очистка перед пересборкой

```powershell
Remove-Item -Recurse -Force mobile\android\app\build, mobile\android\build, mobile\android\.gradle -ErrorAction SilentlyContinue
Remove-Item -Recurse -Force mobile\android\app\src\main\assets\data -ErrorAction SilentlyContinue
Remove-Item -Recurse -Force mobile\android\app\src\main\assets\licenses -ErrorAction SilentlyContinue
Remove-Item -Recurse -Force mobile\android\app\src\main\jniLibs -ErrorAction SilentlyContinue
Remove-Item -Force build\betterkb-mobile-debug.apk, build\betterkb-mobile-release.apk -ErrorAction SilentlyContinue
```

`mobile/android/.gradle/`, `build/`, `mobile/android/app/build/`,
`mobile/android/local.properties`,
`mobile/android/app/src/main/jniLibs/`,
`mobile/android/app/src/main/assets/data/` и
`mobile/android/app/src/main/assets/licenses/` являются генерируемыми и
игнорируются Git.

## 4. Полезные команды Blood

```bash
blood guide
blood show --docs <символ>
blood map --sig <пакет>
blood test
blood check
blood lint
```

Blood 0.x находится в стадии pre-alpha: API и синтаксис могут меняться без
обратной совместимости. Сверяйтесь с установленным компилятором и
[blood-update.md](blood-update.md). Дополнительно см.
[development.md](development.md) и [troubleshooting.md](troubleshooting.md).
