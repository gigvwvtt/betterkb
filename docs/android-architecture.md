# Android-слой: карта кода

## Поток данных

```text
data/ + assets/data
        │
        ▼
EngineData.ensure() ──► filesDir/engine-data
        │
        ▼
EngineHolder (betterkb-init thread)
        │
        ▼
Engine (Java JSON-мост) ──► NativeEngine (JNI, synchronized) ──► libbetterkb_jni.so
                                                                    │
                                                                    ▼
                                                          libbetterkb_core.so
                                                          (app/betterkb-mobile/mobile.blood)
                                                                    │
                                                                    ▼
                                                            pkg/kb (движок)
```

## Потоки и ответственность

- **main (UI)** — отрисовка `KeyboardView`, обработка касаний, разбор состояния в `Engine`.
- **`betterkb-init`** — `EngineHolder.prewarm()` создаёт `Engine` и грузит движок; UI не ждёт загрузку, а получает движок через `whenReady()`.
- **`betterkb-candidates`** — фоновый пересчёт кандидатов через `bkb_refresh_candidates`; `refreshSeq` отбрасывает устаревшие результаты, `candidateDirty` не даёт пересчитывать дважды.
- **`betterkb-io`** — `saveStateNow()`: экспорт состояния и запись `state.txt` вне main-потока.
- **`NativeEngine`** — все JNI-вызовы `synchronized` на инстансе; Blood-движок создаётся через `std.hot.box_new_shared` и может вызываться с разных потоков.

## Быстрый путь и телеметрия

- `bkb_tap` вызывается с `defer_candidates=true`: нажатие только вставляет символ, кандидаты пересчитываются через 70 мс после последнего нажатия (`Engine.scheduleCandidateRefresh`).
- `bkb_fast_state` возвращает только динамические поля (`text/lang/mode/shift/candidates/sel/perf`); полный `bkb_state` читается на старте и после статических изменений (настройки, темы, словарь, буфер).
- JNI `read_json` переиспользует thread-local буфер вместо `malloc(256 KiB)` на каждый вызов.
- `keyboard.blood` пишет в `perf`: `p=` prefix/fuzzy, `z=` fuzzy, `c=` corrections/emoji, `r=` rerank, `f=` filter (микросекунды). Лог: `betterkb.perf: candidates bg=..ms refresh=..ms p=.. z=.. c=.. r=.. f=.. [...]`.
- `Engine.tap` логирует медленные нажатия (`native`/`act` >= 3 мс), `Engine.refresh` — разбор >= 3 мс, `saveState` — >= 4 мс.

## Где что менять

| Задача | Файлы |
|---|---|
| Новая логика ввода/предиктов | `pkg/kb/*.blood`, при необходимости `app/betterkb-mobile/mobile.blood` |
| Новый JNI-метод | `mobile.blood` → `betterkb_jni.c` → `NativeEngine.java` → `Engine.java` |
| Внешний вид клавиш/подсказок | `KeyboardView.java` |
| Размеры клавиатуры | `KeyboardSize.java`, `KeyboardView.java` |
| Жесты и свайпы | `KeyboardView.java` (`onTouchEvent`), `pkg/kb/keyboard.blood` (`swipe_points`, `side_flick`), `pkg/kb/swipe_geom.blood` |
| Настройки | `SettingsActivity.java`, `pkg/kb/settings.blood` |
| IME-окно и системные бары | `BetterKbService.java`, `DebugActivity.java`, `EdgeToEdge.java` |
| Упаковка и сборка | `mobile/build.sh`, `mobile/build.ps1`, `mobile/android/app/build.gradle` |
| Тесты и CI | `pkg/kb/*.blood` (`test`), `mobile/android/app/src/test/`, `tools/android_e2e.py`, `tools/smoke_cli.py`, `tools/ci/`, `.github/workflows/` |

## Ключевые классы Java

- **`EngineHolder.java`** — процессный singleton: `prewarm`/`whenReady` (неблокирующий прогрев движка), `get` для фоновых/сервисных путей; миграция авто-капса по умолчанию (`autoCapsBox=false`) сохраняется синхронно.
- **`Engine.java`** — разбор состояния, `refresh`/`refreshFast`, воркер кандидатов, асинхронный свайп, IO-сохранение, `context_fix`, `trimMemory`.
- **`NativeEngine.java`** — JNI-обёртка, `synchronized` методы (включая `trimMemory`, `acceptContextFix`).
- **`KeyboardView.java`** — отрисовка, разбитые на хендлеры тач/жесты/флики, 2D hold-панель, magic-меню действий, side-delete, feedback, анимация строки кандидатов, accessibility-сводка/объявления.
- **`ThemeRoles.java`** — чистая логика ролей тем (семейства стилей, метрики, тени/контуры, hover/candidate цвета) с JUnit-тестами.
- **`BetterKbService.java`** — `InputMethodService`, `EditorInfo` (`inputType`/`imeOptions`/caps) → `setInput`, синхронизация текста, `onTrimMemory`.
- **`SettingsActivity.java`** — Material3 `AppCompatActivity` + `PreferenceFragmentCompat` с поиском, асинхронной загрузкой движка, категорией «Клавиатура» и словарём/экспортом; единственный экран release APK и launcher-точка входа.
- **`DebugActivity.java`** (source set `src/debug`) — отладочная площадка с inline `KeyboardView` для `tools/android_e2e.py`; в release APK не входит.
- **`UiDialogs.java`** — тематические диалоги эмодзи/буфера/редактора/лаунчера/тем/действий/словаря.
- **`Accents.java`**, **`PunctuationCycle.java`**, **`KeyboardSize.java`**, **`ThemeRoles.java`** — чистые классы с JUnit-тестами.

## Тесты и проверка

- Blood: `blood check`, `blood test`, `blood lint`. В CI `blood test` пишется в лог, `tools/ci/blood_report.py` строит summary и валит zero-test/failed.
- Host CLI: `tools/smoke_cli.py ./build/betterkb` проверяет словарь, предикты, автокоррекцию, свайпы (`привет`, `мама`, `папа`, `работа`, `ад`), emoji, раскладки и ошибки.
- Android JUnit: `PunctuationCycleTest`, `KeyboardSizeTest`, `ThemeRolesTest` (`./gradlew testDebugUnitTest`).
- Устройство/эмулятор: `tools/android_e2e.py --serial <id> --scenario all --out artifacts` — лаунчер, тапы, автокоррекция, флик, свайп-набор, удаление, hold-delete, настройки, hold-панель, magic-меню, чип context fix; сценарий `ime` для реального arm64 устройства (на TinyDroid пропускается). Есть `--self-test` без устройства.
- Бенчмарки: `tools/bench_engine.py` + `tools/ci/bench_gate.py` (baseline `tools/perf/baseline.json`, отчёт `docs/benchmarks.md`).
- CI: `.github/workflows/ci.yml` (check + android + gate), `.github/workflows/android-e2e.yml` (эмулятор, ручной запуск/расписание, input сценария). Установка Blood — `.github/actions/setup-blood` с кэшем и pinned SHA; Maven-шаги обёрнуты в `tools/ci/retry.sh`.

## Целевая разбивка Java

`KeyboardView` уже разбит на хендлеры, `ThemeRoles` вынесен; `Engine` и `UiDialogs` ещё крупные. Дальнейшая целевая разбивка без изменения поведения:

```text
ru/betterkb/mobile/
  SettingsActivity.java
  DebugActivity.java            # src/debug only
  ime/BetterKbService.java
  engine/NativeEngine.java
  engine/Engine.java
  engine/EngineModels.java       # Theme, Layout, Key
  engine/EngineData.java
  keyboard/KeyboardView.java
  keyboard/KeyboardRenderer.java
  keyboard/KeyboardGeometry.java
  keyboard/KeyboardGestures.java
  keyboard/KeyboardSize.java
  keyboard/PunctuationCycle.java
  keyboard/Accents.java
  prefs/KeyboardPrefs.java
  ui/SettingsActivity.java
  ui/ThemePicker.java
  ui/EmojiPanel.java
  ui/ClipboardPanel.java
  ui/EditorPanel.java
  ui/LauncherPanel.java
```
