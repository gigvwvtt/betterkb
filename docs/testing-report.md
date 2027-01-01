# Отчёт о функциональном тестировании

Дата: 2026-12-30, дополнен 2026-12-31.

Сводная матрица покрытия по областям, настройкам и флагам:
[testing-matrix.md](testing-matrix.md).

## 1. TinyDroid

Запущен `tinydroid-v0.11.4.exe` (Android 11, экран 540×960, DPI 240, ARM64-трансляция),
в него установлен и запущен `Fleksy-11.2.1-3672-RU.apk`:

- `adb connect localhost:5555` — подключение работает, `adb shell screencap`,
  `am start`, `pm list packages`, `--serve http://localhost:8099/` работают;
- APK устанавливается и запускается: `ru.wave.fleksy/com.syntellia.fleksy.launcher.LauncherActivity`
  показывает онбординг (превью клавиатуры, кнопка **Activate Fleksy**, слайдер-подсказки);
- нажатие **Activate Fleksy** через веб-пульт `--serve` (WebSocket `t 0/1 x y`)
  приводит к системному тосту TinyDroid:
  **«Tinydroid has no settings page for this»**;
- `ime list -a -s` и `ime list -a` возвращают только встроенную `tinydroid/.Ime`;
  `ime enable ru.wave.fleksy/com.syntellia.fleksy.keyboard.Fleksy` — заглушка,
  настройки `enabled_input_methods`/`default_input_method` не меняются;
- в системе TinyDroid установлены только `android`, `com.keys.mobile`,
  `id.tinydroid.home`, `ru.wave.fleksy` — приложения Settings и переключателя
  методов ввода нет;
- `adb shell input tap` блокируется для неподлежащих отладке приложений:
  `input: ru.wave.fleksy is not debuggable. Tinydroid automates only apps under development`;
- в `storage\tinydroid.log` предупреждение парсера `Unknown element <manifest>: queries`
  (безвредно, APK при этом установлен).

**Вывод по TinyDroid:** в v0.11.4 невозможно активировать стороннюю IME
(Fleksy не появляется в списке методов ввода, нет страницы настроек IME),
поэтому проверить клавиатурный ввод/свайпы/подсказки оригинального APK внутри
TinyDroid нельзя. `betterkb` — нативная Windows-программа Blood, а не APK,
и в TinyDroid она не устанавливается в принципе; для неё использовано прямое
тестирование на Windows.

## 2. betterkb — прогон функционала

Сборка: `build/betterkb.exe` (Blood 0.0.25, Windows x64).

### Автотесты
- `blood test`: **54/54 passed**
- `blood check`: **ok**
- `blood lint`: **exit 0** (только advice-подсказки)

### CLI: проверены все подкоманды

| Команда | Результат |
|---|---|
| `help`, `version`, `features`, `privacy` | ожидаемый текст/код возврата 0 |
| `dict ru привет`, `dict en hello` | найдены: ru count 177992 cost 0.0294; en count 405534 cost 0.0172 |
| `dict ru неттакогослова` | `not found` |
| `suggest ru прив`, `suggest en hel` | префиксные подсказки (8 шт.) |
| `next ru "я "` | `не`, `знаю`, `хочу` (RNW2 триграмма/биграмма) |
| `next en "i "` | `am`, `have`, `will` (learned/hints/unigram) |
| `swipe ru привет` | `Привет `, кандидаты `[привет]` |
| `swipe en hello` | `Hello `, кандидаты `[hello, helo]` |
| `autocorrect ru превет` | `привет`, `changed: true` |
| `autocorrect en helllo` | `hello`, `changed: true` |
| `emoji heart` | 20 эмодзи по ключевым словам |
| `emoji-word кот` | `кот -> 🐱` |
| `themes` / `theme "Catppuccin Mocha"` | 15 открытых тем; цвета выводятся корректно |
| `layout ru` / `layout en` | 3 строки букв, RU 33 буквы с `ё` |

### REPL: проверены все команды

`help`, `lang ru|en`, `type`, `key` (`space`, `⌫`, `⏎`, `⇧`, `123`, `ABC`),
`tap X Y`, `swipe`, `choose N`, `next/prev`, `select all|left|right`, `copy`,
`cut`, `paste`, `undo/redo`, `revert`, `left/right/wordleft/wordright/home/end`,
`mode letters|numbers|symbols`, `theme`, `set`, `settings`, `emoji`, `ext list|toggle`,
`add`, `block`, `clipboard`, `launcher list|add|remove`, `flick left|right`,
`delete/del`, `clear`, `status`, `quit`.

Проверенные сценарии:

- RU: `type привет` → автокапитализация `Привет`, кандидат `👋` (WaveEmoji),
  `space` → next-word `[я, это, ребята]`;
- RU: `type превет` + `space` → автокоррекция `Привет `; `undo` ×2 →
  `Привет` → `Превет`, `redo` возвращает;
- RU: `type прив` + `choose 0` → `Привет ` (сохранение заглавной буквы);
- RU: `swipe привет` → `Привет `; `choose 1` → `Привет привет `; `revert` → `Привет `;
- RU: `type привет мир` + `flick left` ×2 → `Привет ` → пусто;
- RU: `flick right` после слова с пробелом → `. ` (`Привет. `);
- RU: `block привет` + `swipe привет` → свайп отклонён без ложного тапа
  (исправленный баг: раньше вставлялась буква `П`);
- RU: `add фывапро` + `type фыва` → подсказка `фывапро`;
- EN: `type helllo` + `space` → `Hello `; `HELLLO` → `HELLO `;
- EN: обучение пары `hello world` дважды → после `hello ` первая подсказка `world`;
- EN: `swipe hello` → `Hello `, кандидаты `[hello, helo]`;
- `copy/cut/paste`, `select`, `undo/redo` — текст и буфер обмена корректны;
- `mode numbers|symbols|letters`, `tap 60 60` (координатный хит-тест) — работают;
- `theme "Catppuccin Mocha"` → `mode ... theme: catppuccin_mocha`; `ext toggle` снимает/возвращает слот;
- `launcher add/remove` и `clipboard` — корректный вывод.

### Найденные и исправленные при тестировании дефекты

1. **Ложный tap-fallback при заблокированном свайпе.** Если все кандидаты
   отфильтрованы (blocked/junk), длинная траектория слова ошибочно проходила
   `Trace.isOutAndBack` и превращалась в тап по первой букве. Теперь tap-fallback
   срабатывает только для короткой tap-подобной траектории
   (`path_len <= 3 * min(key_w, key_h)`); добавлен `Trace.path_len`.
2. **Потеря заглавной буквы при выборе подсказки.** Выбор `привет` для набранного
   `Прив` вставлял `привет `; теперь регистр сохраняется (`Привет `).

После исправлений: `blood test` 54/54, `check` ok, `lint` exit 0, бинарник пересобран.

## 2026-12-31: automated checks added

- `blood check`, `blood test`, `blood lint`; `blood test` output is parsed by
  `tools/ci/blood_report.py` (fails on zero tests/failures/refusals).
- CLI smoke: `python3 tools/smoke_cli.py ./build/betterkb` (dictionary, suggest,
  autocorrect `превет`/`веером`, swipe `привет`/`мама`/`папа`/`работа`/`ад`,
  emoji, layouts, REPL double-space toggle and autocorrect).
- CLI latency probe (report-only): `python3 tools/ci/cli_perf.py ./build/betterkb`.
- Engine benchmark harness: `python3 tools/bench_engine.py ./build/betterkb --repeats 7 --baseline tools/perf/baseline.json`
  (baseline in `tools/perf/baseline.json`, details in [benchmarks.md](benchmarks.md), offline self-test with `--self-test`).
- Android JUnit: `cd mobile/android && ./gradlew --no-daemon testDebugUnitTest`
  (`EngineDeltaTest`, `FlickGestureTest`, `KeyboardGeometryTest`,
  `KeyboardSizeTest`, `PunctuationCycleTest`, `ThemeRolesTest`,
  `TwoFingerGestureTest`; всего 7 классов и 37 тестов).
- Device/emulator harness: `python3 tools/android_e2e.py --serial <id> --scenario all --out artifacts`
  (`--self-test` runs offline; writes `summary.md`, `results.json`, `logcat.txt`, `screenshot.png`).
- CI retries Gradle steps with `tools/ci/retry.sh` and caches Gradle/Blood;
  `.github/workflows/android-e2e.yml` runs the emulator lane manually/nightly.

## TinyDroid x86_64 (local device e2e without phone/Waydroid)

Waydroid x86_64 cannot install the APK because the Blood core is arm64-v8a only.
TinyDroid 0.11.5 (Linux x86-64, no VM/container) translates ARM64 native
libraries and runs the arm64 APK on x86-64.

```bash
# Download/extract tinydroid-v0.11.5-linux-x86_64.tar.xz (verify SHA256SUMS)
cd tinydroid-linux-x86_64
./tinydroid --serve 8080 --net --adb --no-stats --app betterkb-mobile-debug.apk
adb connect localhost:5555
python3 tools/android_e2e.py --serial localhost:5555 --scenario all --out artifacts
```

Use the debug APK: TinyDroid only allows adb input/view automation for
debuggable apps (`release` has identical engine/UI code, just not debuggable).
TinyDroid does not run third-party IMEs, so its e2e exercises `DebugActivity`'s
inline `KeyboardView`; IME service checks still need a phone/emulator.

TinyDroid pitfall: its `--app` install registers `/data/app/<apk-filename>`, while
`adb install -r` adds a second `/data/app/ru.betterkb.mobile.apk` registration.
`am start` may keep running the old APK, so new code silently does not appear.
For a clean run, stop TinyDroid, remove its `storage/` directory and start it
again with `--app <latest-debug.apk>`.

Latest clean run (Android 11, 720x1280, debug APK, `--scenario all`): 39/39 passed,
including typing/autocorrect, candidate flick, RU swipe words, swipe-left delete
with hold repeat, settings sections and new typing toggles, punctuation 2D hold
panel (`? `), magic-key actions menu, and the theme grid with search.

## 2026-12-31: IME e2e, launcher check, and benchmark gate

### Android e2e scenarios

`python3 tools/android_e2e.py --self-test` runs offline parser/geometry checks.

Device runs (`--scenario` choices: `all`, `start`, `type`, `swipe`, `delete`,
`settings`, `hold`, `actions`, `launcher`, `ime`):

- `launcher`: checks
  `cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER ru.betterkb.mobile`
  resolves to `ru.betterkb.mobile/.SettingsActivity`.
- `ime` (real arm64 phone/emulator; not TinyDroid): checks the service is listed
  by `ime list -a -s`, enables/sets `ru.betterkb.mobile/.BetterKbService`,
  verifies it is the default IME via `settings get secure default_input_method`,
  opens `SettingsActivity`, focuses the "Проверка ввода" EditText, waits for the
  IME window (`dumpsys input_method`, `mCurMethodId` + shown flag), derives key
  geometry from the IME window/uiautomator dump, taps `привет` on the RU layout,
  asserts the field commits the text, and checks logcat/pid for crashes. The
  previous default and `enabled_input_methods` are restored in a `finally`
  block.
- If the IME cannot be enabled/selected, `all` records a `SKIP` (not a failure);
  an explicit `--scenario ime` exits non-zero with a clear skip message because
  the requested check did not run.
- `.github/workflows/android-e2e.yml` accepts a `scenario` dispatch input
  (default `all`) so `ime`/`launcher` can be requested on the emulator lane.
- No real-device/emulator IME run was performed for this change; only offline
  self-test and static checks are reported.

### Engine performance gate

`tools/ci/bench_gate.py` wraps `tools/bench_engine.py`, validates the binary
and baseline JSON, compares against `tools/perf/baseline.json`, and writes
optional raw benchmark JSON, gate JSON, and a markdown summary.

```bash
# offline wrapper self-test (also run in CI Self-test tooling)
python3 tools/ci/bench_gate.py --self-test

# local strict gate (exits 2 on regression)
python3 tools/ci/bench_gate.py --binary ./build/betterkb \
  --baseline tools/perf/baseline.json --threshold-pct 50

# report-only gate for noisy/shared runners (regressions still in artifacts)
python3 tools/ci/bench_gate.py --binary ./build/betterkb \
  --baseline tools/perf/baseline.json --threshold-pct 100 --report-only \
  --out bench-results.json --json bench-gate.json --summary "$GITHUB_STEP_SUMMARY"
```

Defaults: `--threshold-pct 100`, `--repeats 7`, `--warmup 1`,
`--compare-stat median`, `--min-delta-ms 0.02`. Suggested levels: strict local
regression gate at +50% median (known floor applies to process scenarios),
report-only CI at +100% median; harness errors stay non-zero even with
`--report-only`. In `.github/workflows/ci.yml` the gate runs only on
`workflow_dispatch` as a report-only, `continue-on-error` step after the CLI
build and uploads `bench-results.json`, `bench-gate.json`, and `bench-gate.log`.


## 2026-12-31: lazy models, accessibility, async settings, volume

- Next-word models now load lazily for the active language (`load_lazy` in
  `pkg/kb/keyboard/loading.blood`): `bkb_open` parses only the current language model;
  `bkb_set_lang` / `bkb_toggle_lang` / `bkb_import_state` call
  `ensure_next_model` so the first switch loads the other model while keeping
  learned pairs intact. Unit test: `lazy load defers inactive next-word model`.
- `SettingsActivity` loads the engine asynchronously with a loading label and
  keeps the Material3 search/settings fragment; dictionary export/import dialog
  is reachable from the Dictionary category with a null-view engine fallback.
- Sound volume preference (0–100%) is wired into key feedback. Candidate strip
  gets a short fade-in, and `KeyboardView` publishes an accessibility summary
  plus key/candidate/context-fix announcements when touch exploration is on.
- Added `context_fix` offer chip (tap accepts `ни → не`), multiple-space
  punctuation toggle, trim-memory export, and dictionary dialog guards.
- Verification at 97c20b8: `blood test` 109/109, `blood check`/`lint` ok, CI
  runs green; TinyDroid clean install `--scenario all` 46 passed, 0 failed,
  1 skipped (IME needs real arm64 device); manually verified context-fix chip,
  Dictionary export/import dialog, and switching to English + typing `hello`
  with lazy model loading. Число тестов 109 относится к коммиту 97c20b8;
  позже добавлены тесты жестов и свайп-вверх (см. следующий раздел).

## 2026-12-31: PR #6 — жесты Fleksy, производительность, настройки

Состояние на коммите 0535076 (мердж PR #6):

- `blood test`: **130/130 passed** (локально, Blood 0.0.28, 2026-12-31),
  `listed=0 picked=130 executed=130 passed=130 failed=0 skipped=0 refused=0`.
- Офлайн self-test инструментов: `tools/android_e2e.py --self-test`,
  `tools/bench_engine.py --self-test`, `tools/ci/bench_gate.py --self-test`,
  `tools/ci/blood_report.py --self-test`, `tools/ci/cli_perf.py --self-test`
  прошли (`android_e2e` помечает `ime` как `SKIP unsupported` без устройства).
- Android JUnit: 7 классов, 37 `@Test` (`EngineDeltaTest`, `FlickGestureTest`,
  `KeyboardGeometryTest`, `KeyboardSizeTest`, `PunctuationCycleTest`,
  `ThemeRolesTest`, `TwoFingerGestureTest`); в этом прогоне Gradle-тесты не
  запускались, проверка была только по составу тестов.
- Android UI и настройки:
  - `SettingsActivity` это единственный экран release APK и точка входа
    лаунчера: Material3 `PreferenceFragmentCompat` с поиском, асинхронная
    загрузка движка с заглушкой, категории «Клавиатура», «Проверка ввода»,
    «Языки», «Вид», «Темы», «Жесты», «Набор», «Словарь», «Звук».
  - Диалог словаря с просмотром, экспортом JSON/TXT и импортом открывается
    из настроек; звук и громкость 0–100% подключены к feedback.
  - Темы: сетка с превью и поиском, `ThemeRoles` для стилевых ролей клавиш;
    размеры клавиатуры `XXS..XXL`, `KeyboardGeometry` считает высоту от
    канонической ширины 1000, поэтому RU и EN одной высоты на пресете.
  - Доступность: сводка клавиатуры и объявления клавиш/кандидатов/context-fix;
    кандидаты появляются с fade-in 120 мс.
- Жесты:
  - вертикальные флики по буквам, точке и строке кандидатов: циклическая
    смена кандидатов, знаков препинания после двойного пробела/smart-space,
    кандидатов предыдущего слова после пробела; свайп вверх отменяет
    автокоррекцию и затем переключает слово в словаре с inline-подсказкой
    «Отменено/Выучено/Забыто/Уже в словаре»;
  - двухпальцевые жесты: тап переключает символы, флик вверх Shift,
    удержание Caps Lock, флик вниз скрывает клавиатуру;
  - явный `bkb_set_shift` для Shift/Caps, `bkb_toggle_word` /
    `bkb_toggle_current_word` / `bkb_toggle_candidate_word` для словаря.
- Производительность: `bkb_fast_delta` передаёт текст префиксной дельтой;
  кэширование отрисовки и пулы объектов в `KeyboardView`; адаптивная задержка
  пересчёта кандидатов 80/160 мс; пропуск самовызовов синхронизации выбора;
  фоновое чтение буфера обмена; ленивая загрузка next-word моделей по языку.
- `DebugActivity` вынесен в `src/debug`; release APK его не содержит.
- Ограничение проверки: новых прогонов на реальном arm64-устройстве или
  эмуляторе для сценария `ime` в этом обновлении документации не было;
  TinyDroid сторонний IME не поддерживает, поэтому его сценарии проверяют
  `DebugActivity`, а `ime` там пропускается.
