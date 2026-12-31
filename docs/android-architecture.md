# Android-слой: карта кода

## Поток данных

```text
data/ + assets/data
        │
        ▼
EngineData.ensure() ──► filesDir/engine-data
        │
        ▼
EngineHolder (betterkb-init thread, prewarm/whenReady)
        │
        ▼
Engine (Java JSON-мост, fast-delta) ──► NativeEngine (JNI, synchronized) ──► libbetterkb_jni.so
                                                                              │
                                                                              ▼
                                                                        libbetterkb_core.so
                                                                        (app/betterkb-mobile/ffi/*.blood,
                                                                         mobile.blood, json/*.blood)
                                                                              │
                                                                              ▼
                                                                          pkg/kb (движок)
```

## Потоки и ответственность

- **main (UI)**: отрисовка `KeyboardView`, обработка касаний, разбор состояния
  в `Engine`, экран настроек `SettingsActivity`.
- **`betterkb-init`**: `EngineHolder.prewarm()` создаёт `Engine` и грузит
  движок; `SettingsActivity` и IME не ждут загрузку, а получают движок через
  `whenReady()` (на время загрузки показывается заглушка). Миграция
  авто-капса по умолчанию (`autoCapsBox=false`) сохраняется синхронно.
- **`betterkb-candidates`**: фоновый пересчёт кандидатов через
  `bkb_refresh_candidates`; `refreshSeq` отбрасывает устаревшие результаты,
  `candidateDirty` не даёт пересчитывать дважды, задержка зависит от темпа
  набора (80 мс обычно, 160 мс при быстром вводе).
- **`betterkb-swipe`**: асинхронный разбор свайпа через `bkb_swipe`; результат
  применяется на main только если `inputGen` не изменился.
- **`betterkb-io`**: `saveStateNow()`: экспорт состояния и запись `state.txt`
  вне main-потока.
- **`betterkb-clip`**: чтение системного буфера обмена в `BetterKbService`,
  чтобы не блокировать main.
- **`NativeEngine`**: все JNI-вызовы `synchronized` на инстансе; Blood-движок
  создаётся через `std.hot.box_new_shared` и может вызываться с разных потоков.

## Быстрый путь и телеметрия

- Быстрый путь тапа: `Engine.tap` вызывает `NativeEngine.tapDeferred` →
  `bkb_tap_deferred` (`defer_candidates=true` атомарно внутри движка).
  Кандидаты пересчитываются в фоне через 80/160 мс после последнего нажатия
  (`Engine.scheduleCandidateRefresh`).
- `bkb_fast_delta` возвращает динамические поля (`text` как префиксная дельта
  `p/old_len/s`, `lang`, `mode`, `shift`, `candidates`, `sel_start/sel_end`,
  `allow_swipe`, `phonetic`, `context_fix`, `perf`). `Engine.applyTextDelta`
  склеивает дельту с прошлым текстом и при несовпадении базы падает обратно на
  полный `bkb_state`. Полный `bkb_state` читается на старте и после статических
  изменений (настройки, темы, словарь, буфер).
- `bkb_fast_state` остаётся для полного динамического снимка; `bkb_fast_delta`
  используется на каждом шаге набора.
- `BetterKbService` пропускает самовызванный `onUpdateSelection` по
  `expectedSelection`/`syncing` и сравнивает текст до курсора, чтобы не
  дёргать движок лишний раз; `syncText` отправляет в `InputConnection` только
  суффиксную правку.
- JNI `read_json` переиспользует thread-local буфер вместо `malloc(256 KiB)`
  на каждый вызов.
- `KeyboardView` переиспользует пулы `RectF` для клавиш/кандидатов/панели,
  кэширует метрики темы (`ensureThemeCache`) и шрифты; строка кандидатов
  анимируется 120 мс fade-in. `FlickGesture`, `TwoFingerGesture`,
  `KeyboardGeometry`, `KeyboardSize`, `PunctuationCycle`, `ThemeRoles` вынесены
  в чистые классы с JUnit-тестами.
- `pkg/kb/keyboard/candidates.blood` пишет в `perf`: `p=` prefix/fuzzy, `z=` fuzzy, `c=`
  corrections/emoji, `r=` rerank, `f=` filter (микросекунды). Лог:
  `betterkb.perf: candidates bg=..ms refresh=..ms p=.. z=.. c=.. r=.. f=.. [...]`.
- `Engine.tap` логирует медленные нажатия (`native`/`act` >= 3 мс),
  `Engine.refresh`/`refreshFast` разбор >= 3 мс, `saveState` >= 4 мс.

## Где что менять

| Задача | Файлы |
|---|---|
| Новая логика ввода/предиктов | `pkg/kb/**/*.blood`, при необходимости `app/betterkb-mobile/ffi/*.blood` или `json/*.blood` |
| Новый JNI-метод | `app/betterkb-mobile/ffi/*.blood` → `betterkb_jni.c` → `NativeEngine.java` → `Engine.java` |
| Внешний вид клавиш/подсказок | `KeyboardView.java`, `ThemeRoles.java` |
| Размеры и геометрия клавиатуры | `KeyboardSize.java`, `KeyboardGeometry.java`, `KeyboardView.java` |
| Жесты, флики, свайпы | `KeyboardView.java` (`onTouchEvent`), `FlickGesture.java`, `TwoFingerGesture.java`, `pkg/kb/keyboard/gestures.blood` (`swipe_points`, `side_flick`) |
| Настройки | `SettingsActivity.java`, `pkg/kb/config/settings.blood` |
| Словарь и экспорт/импорт | `UiDialogs.java`, `Engine.java`, `pkg/kb/dictionary/transfer.blood` |
| IME-окно и системные бары | `BetterKbService.java`, `EdgeToEdge.java` |
| Упаковка и сборка | `mobile/build.sh`, `mobile/build.ps1`, `mobile/android/app/build.gradle` |
| Тесты и CI | `pkg/kb/**/*_tests.blood`, `app/betterkb-mobile/tests/`, `mobile/android/app/src/test/`, `tools/android_e2e.py`, `tools/smoke_cli.py`, `tools/bench_engine.py`, `tools/ci/`, `.github/workflows/` |

## Ключевые классы Java

- **`EngineHolder.java`** — процессный singleton: `prewarm`/`whenReady`
  (неблокирующий прогрев движка), `peek` для мгновенной проверки, `get` для
  фоновых/сервисных путей; одноразовая миграция `autoCapsBox=false`
  сохраняется синхронно.
- **`Engine.java`** — разбор состояния, `refresh`/`refreshFast`, `applyTextDelta`,
  воркер кандидатов, асинхронный свайп, IO-сохранение, `context_fix`,
  `trimMemory`, обёртки словаря/буфера/экспорта.
- **`NativeEngine.java`** — JNI-обёртка, `synchronized` методы (включая
  `fastStateDeltaJson`, `setShift`, `toggleWord`/`toggleCurrentWord`/
  `toggleCandidateWord`, `trimMemory`, `acceptContextFix`).
- **`KeyboardView.java`** — отрисовка, разбитые на хендлеры тач/жесты/флики,
  2D hold-панель, magic-меню действий, side-delete, inline feedback,
  анимация строки кандидатов, звук/вибрация с громкостью, accessibility-сводка
  и объявления.
- **`FlickGesture.java`**, **`TwoFingerGesture.java`** — чистые классификаторы
  вертикальных и двухпальцевых жестов с JUnit-тестами.
- **`KeyboardGeometry.java`**, **`KeyboardSize.java`** — канонический масштаб
  по ширине 1000 единиц (RU и EN одной высоты на пресете) и пресеты
  `XXS..XXL`.
- **`ThemeRoles.java`** — чистая логика ролей тем (семейства стилей, метрики,
  тени/контуры, hover/candidate цвета) с JUnit-тестами.
- **`BetterKbService.java`** — `InputMethodService`, `EditorInfo`
  (`inputType`/`imeOptions`/caps) → `bkb_set_input`, синхронизация текста с
  `InputConnection`, фоновое чтение буфера, `onTrimMemory`.
- **`SettingsActivity.java`** — Material3 `AppCompatActivity` +
  `PreferenceFragmentCompat` с поиском, асинхронной загрузкой движка,
  категориями «Клавиатура», «Проверка ввода», «Языки», «Вид», «Темы»,
  «Жесты», «Набор», «Словарь», «Звук»; единственный экран release APK и
  launcher-точка входа.
- **`DebugActivity.java`** (source set `src/debug`) — отладочная площадка с
  inline `KeyboardView` для `tools/android_e2e.py`; в release APK не входит.
- **`UiDialogs.java`** — диалоги редактора/лаунчера/тем/попапа кандидатов; старые диалоги эмодзи и буфера заменены панелями `KeyboardView`
  (сетка с превью и поиском), действий и словаря (просмотр, экспорт
  JSON/TXT, импорт).
- **`Accents.java`**, **`PunctuationCycle.java`**, **`EngineData.java`** —
  панель акцентов, порядок знаков для флик-цикла, распаковка данных.

## Тесты и проверка

- Blood: `blood check`, `blood test`, `blood lint`; 147 тестов в workspace.
  В CI `blood test` пишется в лог, `tools/ci/blood_report.py` строит summary и
  валит zero-test/failed.
- Host CLI: `tools/smoke_cli.py ./build/betterkb` проверяет словарь, предикты,
  автокоррекцию, свайпы (`привет`, `мама`, `папа`, `работа`, `ад`), emoji,
  раскладки и ошибки.
- Android JUnit (7 классов, 37 тестов): `EngineDeltaTest`,
  `FlickGestureTest`, `KeyboardGeometryTest`, `KeyboardSizeTest`,
  `PunctuationCycleTest`, `ThemeRolesTest`, `TwoFingerGestureTest`
  (`./gradlew --no-daemon testDebugUnitTest`).
- Устройство/эмулятор: `tools/android_e2e.py --serial <id> --scenario all --out
  artifacts` (лаунчер, старт, тапы, автокоррекция, флик, свайп-набор, удаление,
  hold-delete, настройки, hold-панель, magic-меню, context fix). Сценарий
  `ime` проверяет реальный `BetterKbService` на arm64-устройстве или
  эмуляторе (на TinyDroid пропускается). Есть `--self-test` без устройства.
  Для UI-сценариев нужен debug APK с `DebugActivity`.
- Бенчмарки: `tools/bench_engine.py` + `tools/ci/bench_gate.py` (baseline
  `tools/perf/baseline.json`, отчёт `docs/benchmarks.md`).
- CI: `.github/workflows/ci.yml` (jobs `check`, `android`, `gate`; триггеры
  включают `docs/**` и `tools/**`; `check` гоняет Blood, self-test
  инструментов, CLI smoke/perf и ручной benchmark gate; `android` собирает
  debug/release APK и гоняет JUnit). `.github/workflows/android-e2e.yml`:
  ручной запуск с выбором `scenario`, self-hosted arm64-раннер,
  `android-emulator-runner` (APK содержит только `arm64-v8a`, для x86_64
  нужна отдельная сборка ядра). Установка Blood через
  `.github/actions/setup-blood` с кэшем и pinned SHA; Maven-шаги обёрнуты в
  `tools/ci/retry.sh`.

## Целевая разбивка Java

`KeyboardView` уже разбит на хендлеры, чистые классы жестов/геометрии/тем
вынесены; `Engine` и `UiDialogs` ещё крупные. Дальнейшая целевая разбивка без
изменения поведения:

```text
ru/betterkb/mobile/
  SettingsActivity.java
  DebugActivity.java            # src/debug only
  ime/BetterKbService.java
  engine/NativeEngine.java
  engine/Engine.java
  engine/EngineModels.java       # Theme, Layout, Key
  engine/EngineDelta.java        # applyTextDelta (сейчас статический в Engine)
  engine/EngineData.java
  keyboard/KeyboardView.java
  keyboard/KeyboardRenderer.java
  keyboard/KeyboardGeometry.java
  keyboard/KeyboardGestures.java
  keyboard/FlickGesture.java
  keyboard/TwoFingerGesture.java
  keyboard/KeyboardSize.java
  keyboard/PunctuationCycle.java
  keyboard/Accents.java
  keyboard/ThemeRoles.java
  prefs/KeyboardPrefs.java
  ui/SettingsActivity.java
  ui/ThemePicker.java
  ui/EmojiPanel.java
  ui/ClipboardPanel.java
  ui/EditorPanel.java
  ui/LauncherPanel.java
```
