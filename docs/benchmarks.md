# Бенчмарки и оценка производительности

В репозитории есть два основных Python-харнесса: `tools/bench_engine.py` для
сценариев движка и CLI и `tools/bench_interaction.py` для взаимодействий,
редактора и границ FFI/JSON. Оба используют только стандартную библиотеку
Python и требуют собранный CLI или cdylib. Реальные замеры выполняются в
GitHub Actions на чистых runner'ах; локально запускаются только оффлайн
`--self-test` проверки.

## Сборка и запуск

```bash
PATH="$HOME/.blood/bin:$PATH" blood build app/betterkb -o build/betterkb
python3 tools/bench_engine.py --self-test
python3 tools/bench_engine.py ./build/betterkb --repeats 7 \
  --out tools/perf/baseline.json
python3 tools/bench_engine.py ./build/betterkb --repeats 7 \
  --baseline tools/perf/baseline.json --threshold-pct 50
```

`--self-test` работает оффлайн на синтетических данных и не запускает CLI.
`--out` пишет JSON с медианой, p95, min/max и сырыми повторами. `--baseline`
сравнивает медианы с baseline JSON и завершается кодом 2 при регрессии.
`--compare-stat both` сравнивает медиану и p95 вместо только медианы.

## Сценарии движка

Процессные сценарии измеряют время CLI от запуска до выхода вместе с загрузкой
данных:

| Сценарий | Команда | Примечание |
|---|---|---|
| `startup_version` | `version` | Нижняя граница запуска процесса без загрузки данных |
| `engine_load_next_word` | `next ru "я "` | Полная загрузка клавиатуры и данных плюс next-word кандидаты |
| `cli_autocorrect_veerom` | `autocorrect ru веером` | Загрузка и автокоррекция `веером` в `вечером` |
| `cli_layout_ru` | `layout ru` | Загрузка и отрисовка RU-раскладки |

Внутренние сценарии вызывает `betterkb bench`: каждая операция измеряется
через `std.perf.now_ns()` и печатает `total_ns`; харнесс проверяет
`checked == iters` и отвергает запуск с ошибками проверки:

| Сценарий | Операция | Итерации |
|---|---|---:|
| `tap_typing_deferred_candidates` | ввод `привет` с `defer_candidates` и одним обновлением | 100 |
| `tap_typing_eager_candidates` | ввод `привет` с обновлением после каждого тапа | 100 |
| `candidate_refresh` | обновление кандидатов для `прив` | 30 |
| `autocorrect_veerom` | `commit_current_word` для `веером` | 50 |
| `swipe_rabota`, `swipe_privet`, `swipe_mama`, `swipe_papa` | идеальная траектория, декодирование и ранжирование | по 10 |
| `swipe_match_rabota` | только matcher на идеальной траектории `работа` | 10 |
| `next_word_prediction` | обновление next-word кандидатов после `я ` | 30 |
| `q6_score_merge` | production Q6 merge (`refresh_candidates`) для RU-контекста `я не ` (триграмма + биграмма + top unigrams) с публичной моделью; покрывает подготовку контекста, staging id-кандидатов, score math и merge; отчёт `allocs`, `heap_bytes`, `rss_bytes` | 30 |
| `nextword_predict_ru` | `NextWords.predict` для `я ` | 30 |
| `nextword_model_next` | `NextModel.next` для `я ` | 100 |
| `nextword_load_ru` | загрузка минимальной русской next-word модели из `fixtures/mini/` | 1 |
| `q6_load_ru`, `q6_load_en` | загрузка публичной Q6 модели из каталога данных (`BETTERKB_DATA`), с отчётом `heap_allocs`, `heap_bytes` и `rss_bytes` | по 1 |
| `gen_ngrams_slice` | генерация BKLM из ограниченного синтетического корпуса (512 строк, 1024 vocab, caps 4096/4096) с отчётом `allocs`, `heap_bytes` и `rss_bytes` | 1 |
| `emoji_search` | поиск эмодзи по `heart`, лимит 20 | 100 |
| `emoji_load_index` | разбор `emoji_keywords.tsv` | 3 |
| `dictionary_load_ru`, `dictionary_load_en` | загрузка частотных словарей с отчётом `allocs`, `heap_bytes` и `rss_bytes` | по 1 |
| `dictionary_prefix_ru` | префикс `прив`, лимит 8 | 1000 |
| `dictionary_fuzzy_candidate` | fuzzy `веером`, радиус 2, лимит сканирования 5000 | 30 |
| `dictionary_fuzzy_10k`, `dictionary_fuzzy_50k`, `dictionary_fuzzy_full` | fuzzy `пользоватся`, радиус 2, лимит 10k/50k/полный, проверка `пользоваться` | 10 / 5 / 1 |
| `layout_render` | отрисовка строк RU-раскладки | 500 |
| `state_serialize` | сериализация состояния клавиатуры | 100 |

## Interaction и FFI харнесс

`tools/bench_interaction.py` измеряет пути нажатий, редактора, текста,
раскладки, эмодзи, персистентности и мобильного C ABI. `--self-test` проверяет
парсинг и валидацию без бинарника.

```bash
export PATH="$HOME/.blood/bin:$PATH"
blood build app/betterkb -o build/betterkb
blood build app/betterkb-mobile --emit cdylib -o build/libbetterkb_core.so
python3 tools/bench_interaction.py --self-test
python3 tools/bench_interaction.py ./build/betterkb \
  --ffi-lib ./build/libbetterkb_core.so --repeats 7 --warmup 1 \
  --out interaction-after.json
python3 tools/bench_interaction.py ./build/betterkb \
  --ffi-lib ./build/libbetterkb_core.so --repeats 7 --warmup 1 \
  --baseline interaction-before.json
```

Внутренняя часть вызывает `betterkb bench-interaction [ITERS]` из
`app/betterkb/cli/bench_interaction.blood` и печатает строки
`bench\t<name>\titers=\t total_ns=\t checked=`. С `--ffi-lib` харнесс через
`ctypes` измеряет `bkb_state`, `bkb_fast_state`, `bkb_fast_delta`,
`bkb_export_state`, `bkb_import_state_at`, `bkb_layout`, `bkb_emoji_search` и
`bkb_tap_deferred`. `--baseline` сравнивает медианы и завершается кодом 2 при
регрессии выше `--threshold-pct` (по умолчанию +50%) и `--min-delta-ms`
(по умолчанию 0.005 ms). JSON содержит сырые повторы, `payload_sizes` и
метаданные повторов.

## Eval scorecards и golden snapshots

`pkg/kb/eval` содержит детерминированные eval-наборы; подробности и
происхождение фикстур в [testing-matrix.md](testing-matrix.md#evaluation-scorecards-golden-snapshots-and-noise-sweeps).
CLI предоставляет:

```bash
./build/betterkb eval report            # сводный RU/EN scorecard
./build/betterkb eval report --json     # те же строки в JSON
./build/betterkb eval golden            # проверка снимков, код 1 при расхождении
./build/betterkb eval golden --update   # явное локальное обновление
./build/betterkb eval timing            # холодная/тёплая загрузка, медианы ms
```

`eval report` агрегирует автокоррекцию, свайп, spatial gate на 0.13/0.22/0.31/
0.60 key spacing, наличие префиксов кандидатов и learned next-word top-1/top-3
для RU и EN. `eval timing` измеряет `kb.keyboard.load` и
`kb.keyboard.load_lazy` в одном процессе. Это приближение загрузки, а не
задержка показа клавиатуры; для Android используйте `android-bench.yml`.
Golden fixtures проверяются read-only в `blood test` и CI; обновляйте их только
явным флагом `--update` и просматривайте diff.

## Baseline, шум и интерпретация

Актуальный baseline хранится в `tools/perf/baseline.json`. Документ не
дублирует числовую таблицу baseline: значения меняются после оптимизаций и
пересборок, а источник истины находится в JSON и артефактах workflow.

При сравнении на общем runner'е:

- по умолчанию порог +50% (`--threshold-pct`), статистика median
  (`--compare-stat median|p95|both`);
- абсолютный пол шума: 2 ms для process-сценариев и 0.02 ms для in-process
  (`--min-delta-ms`);
- небольшие колебания p95 и sub-microsecond сценариев считайте шумом;
- сравнивайте baseline и текущий запуск в одном job через `compare_ref`, а не
  по таблицам прошлых недель.

Харнесс печатает `median`, `p95`, `min`, `max` и хранит сырые повторы в JSON.
Для сценариев загрузки Q6 (`q6_load_ru`, `q6_load_en`), словарей
(`dictionary_load_ru`, `dictionary_load_en`) и генератора (`gen_ngrams_slice`)
строки `betterkb bench` дополнительно содержат счётчики `allocs`, `heap_bytes`
и `rss_bytes`; харнесс пишет их медианы в поле `memory` сценария и отдельную
таблицу в выводе. Строки Q6 также печатают поля удержанной памяти модели
`q6_total_bytes`, `q6_source_bytes`, `q6_vocab_bytes`, `q6_unigram_bytes`,
`q6_bigram_bytes`, `q6_trigram_bytes`, `q6_metadata_bytes`, `q6_class_bytes`,
`q6_table_bytes` и `q6_top_bytes`. Для сценариев, добавленных позже
(например, `q6_score_merge` и `gen_ngrams_slice`), старый baseline без них
не считается ошибкой (`OPTIONAL_BENCH_SCENARIOS`).

Обычный CI запускает только `--self-test`; manual dispatch запускает
report-only `bench_gate.py` и публикует артефакт `betterkb-bench-gate`.
In-process сценарии `betterkb bench` запускаются с фиксированным
`GLIBC_TUNABLES=glibc.malloc.mmap_threshold=131072` (для current и baseline
одинаково): это отключает динамическое изменение порога mmap, чтобы
освобождённые крупные аллокации одного сценария не оставляли прогретые
страницы кучи, ускоряя или замедляя загрузку словаря в следующем сценарии.

Постоянный отчёт по памяти активного языка без бенчмарка:

```bash
BETTERKB_DATA="$PWD/build/data" ./build/betterkb memory ru
BETTERKB_DATA="$PWD/build/data" ./build/betterkb memory en
```

Команда поднимает lazy-движок, загружает активный словарь и Q6 (если файл есть
и флаг включён) и печатает `key=value` байты по компонентам, `model_bytes`,
`process_rss_bytes`, `process_heap_allocs` и `process_heap_bytes`. Модель
памяти, аудит представления словарей и план streaming-генератора для NEWSru
описаны в [memory-architecture.md](memory-architecture.md).

## CI benchmark workflows

### `bench.yml` (manual dispatch)

`.github/workflows/bench.yml` запускается на чистом GitHub-hosted
`ubuntu-24.04` runner'е, собирает CLI и desktop cdylib.

Входные параметры:

- `suite`: `both` (по умолчанию), `engine` или `interaction`;
- `repeats`: число измеряемых повторов (по умолчанию 7);
- `warmup`: число разогревочных проходов (по умолчанию 1);
- `compare_ref`: git ref (например `dev` или SHA), который собирается и
  измеряется в том же job как baseline;
- `threshold_pct`: порог регрессии для `tools/ci/bench_trend.py`. Пустое
  значение включает report-only; вместе с `compare_ref` включает gate.

Job загружает `betterkb-bench-results` с папками `current/` и `baseline/`
(`engine.json`, `engine.txt`, `interaction.json`, `interaction.txt`), пишет
таблицы в summary и запускает `tools/ci/bench_trend.py`, который добавляет
секцию `Benchmark trend` и артефакт `bench-artifacts/trend.json`.

```bash
# Текущая ветка без сравнения
gh workflow run bench.yml --ref <branch> -f suite=both -f repeats=7

# Сравнение с dev в одном job
gh workflow run bench.yml --ref <branch> -f compare_ref=dev -f repeats=7

# Сравнение с порогом
gh workflow run bench.yml --ref <branch> -f compare_ref=dev -f repeats=7 -f threshold_pct=30

# Скачать артефакты
gh run download <run-id> -n betterkb-bench-results -D /tmp/bench-results
```

### `tools/ci/bench_trend.py`

`bench_trend.py` читает артефакты бенчмарков и диагностические логи и печатает
таблицу сравнения. Он принимает файлы или каталоги для `--current` и
опционального `--baseline` и сканирует `.json`, `.log` и `.txt`. Rows
группируются по префиксам:

| Префикс | Единицы | Источник и интерпретация |
|---|---|---|
| `engine.*` | ms | Медиана и p95 из `engine.json` (`bench_engine.py`). Process floor 2 ms, in-process 0.02 ms. |
| `interaction.*` | us | Медиана и p95 из `interaction.json` (`bench_interaction.py`). Floor 5 us. |
| `android.*` | us | Время итерации из строк `BKB_BENCH` instrumentation-логов. Floor 1 us. |
| `memory.*` | kb | Память процесса из строк `BKB_BENCH` `value=... unit=...` (`MemoryBenchTest`). Байты переводятся в kB, медиана и p95 по повторным сэмплам. Floor 4096 kB. |
| `perf.*` | ms или us | Медиана и p95 из debug-логов `betterkb.perf`. `bg`, `refresh`, `tap_native`, `tap_act`, `ui_tap` в ms; `p`, `z`, `c`, `r`, `f` в us из `candidates.blood`. Floors 1 ms и 50 us. |

Нулевые, отрицательные и неизвестные по единицам memory-сэмплы
отбрасываются с предупреждением в stderr; отсутствующая в текущем логе
memory-метрика baseline получает статус `missing`.

`delta` равен `(current - baseline) / baseline`; отрицательное значение это
улучшение. `REGRESSION` появляется, когда текущее значение превышает
`baseline * (1 + threshold_pct / 100)` и абсолютная разница выше пола шума.
Отсутствующие в baseline метрики считаются ошибкой; новые метрики получают
статус `new`. По умолчанию режим report-only (код 0). `--gate` возвращает
код 2 при регрессии и требует `--baseline`.

```bash
python3 tools/ci/bench_trend.py --self-test
python3 tools/ci/bench_trend.py \
  --current /tmp/bench-results/current \
  --baseline /tmp/bench-results/baseline \
  --stat median --out trend.json --summary "$GITHUB_STEP_SUMMARY"
python3 tools/ci/bench_trend.py \
  --current /tmp/android-bench --baseline /tmp/android-baseline \
  --threshold-pct 30 --gate
python3 tools/ci/bench_trend.py --current betterkb-logs --out trend.json
```

На общих runner'ах используйте `compare_ref=dev`, медианы и запас по шуму.
Порог gate предназначен для стабильных сценариев или выделенных runner'ов.

## Android instrumentation benchmark (`android-bench.yml`)

`.github/workflows/android-bench.yml` запускает Java/Kotlin instrumentation
бенчмарки на GitHub-hosted `ubuntu-24.04` эмуляторе API 35 `google_apis`
x86_64 с ARM-трансляцией. Workflow работает только вручную.

Входные параметры:

- `bench_class`: класс instrumentation-теста, например
  `ru.betterkb.mobile.bench.EngineBridgeBenchTest`,
  `ru.betterkb.mobile.bench.UiPipelineBenchTest` или
  `ru.betterkb.mobile.bench.MemoryBenchTest`;
- `compare_ref`: git ref, чей debug APK устанавливается после текущего и
  измеряется тем же текущим test APK в той же сессии эмулятора.

Job собирает текущие debug и androidTest APK, при необходимости APK из
`compare_ref`, запускает эмулятор, выполняет `adb shell am instrument` и
собирает строки `BKB_BENCH` через
`ru.betterkb.mobile.bench.BenchReport.record(scenario, iterations, totalNs)` и
`BenchReport.recordMemory(scenario, value, unit)`.
Артефакты `betterkb-android-bench-results`: `current-bench.log`,
`current-instrument.txt`, для сравнения `baseline-bench.log`,
`baseline-instrument.txt` и `trend.json` от `bench_trend.py`. Тесты бенчмарка
должны использовать только публичные API, существующие на `dev`, чтобы тот же
test APK работал с baseline APK.

```bash
gh workflow run android-bench.yml --ref <branch> \
  -f bench_class=ru.betterkb.mobile.bench.EngineBridgeBenchTest \
  -f compare_ref=dev
gh workflow run android-bench.yml --ref <branch> \
  -f bench_class=ru.betterkb.mobile.bench.MemoryBenchTest \
  -f compare_ref=dev
gh run download <run-id> -n betterkb-android-bench-results -D /tmp/android-bench
```

### Memory и startup-профиль (`MemoryBenchTest`)

`MemoryBenchTest` запускается тем же runner'ом и тем же
`tools/ci/android-bench.sh`, отдельным классом, чтобы память измерялась в
чистом процессе без helper-движков других тестов. `warm_bench` заранее
прогревает процесс и раскладывает public-данные; измеряемый запуск начинает с
удалённого `state.txt`.

Сценарий использует только публичные API, доступные на baseline `dev`:
`EngineData.ensure(context)`, `new Engine(dataDir, "ru")`, `setLanguage`,
`trimMemory`, `close`. Активный язык RU, `context_model` остаётся публичным
дефолтом (Q6 включён), остальные настройки не меняются скрытым образом.

Фазы и метрики:

- `memory_open_*`: после открытия engine и устоявшегося простоя (1.2 s).
- `memory_trimmed_*`: после переключения RU -> EN -> RU и `engine.trimMemory()`,
  чтобы поймать удержание неактивных словарей/Q6/кэшей.
- В каждой фазе берутся 5 сэмплов с паузой 500 ms; `bench_trend.py` считает
  медиану и p95. Поля: `total_pss`, `native_pss`, `dalvik_pss`, `other_pss`,
  `total_private_dirty`, `total_shared_dirty` из
  `ActivityManager.getProcessMemoryInfo(Process.myPid())` в kB;
  `native_heap_alloc`, `native_heap_size`, `native_heap_free` из
  `Debug.getNativeHeap*` в байтах (парсер переводит в kB).

Формат строки в logcat:

```text
I/BKB_BENCH: memory_open_total_pss	value=164641	unit=kB
I/BKB_BENCH: memory_open_native_heap_alloc	value=55173120	unit=bytes
```

`bench_trend.py` превращает их в `memory.open_total_pss`,
`memory.open_native_heap_alloc` и т.д. с единицей `kb`, kind `memory` и
floor 4096 kB; нулевые/отрицательные значения отбрасываются. Ожидаемый
порядок величин на эмуляторе не фиксируется: смотрите относительную дельту
current против `compare_ref` в одном job и `trend.json`.

Оговорки: эмулятор использует x86_64 + ARM-трансляцию и SwiftShader, поэтому
абсолютные PSS/native heap нельзя сравнивать с Redmi или Waydroid. Общие
страницы кода и `.so`, Java heap и системные буферы добавляют шум в
`total_pss`; для регрессий словарей и Q6 наиболее показательны `native_pss`,
`native_heap_alloc` и `native_heap_size`, а также фаза `trimmed`. Запускайте
только сравнение same-job same-emulator; для gate используйте
`python3 tools/ci/bench_trend.py --threshold-pct 15 --gate` на стабильном
runner'е.

## BKD1 dictionary pack load (engine bench)

Замер `Bench` run [53187580780](https://github.com/gigvwvtt/betterkb/actions/runs/53187580780) на ветке `perf/dict-binary-pack` с `suite=engine`, `repeats=7`, `warmup=1`, `compare_ref=dev` в одном job. `trend.json` имеет `status=ok`, 0 срабатываний порога +50%. Отрицательная дельта это ускорение или уменьшение памяти.

| Сценарий | dev median | ветка median | delta |
|---|---:|---:|---:|
| `engine.dictionary_load_ru` | 46.839 ms | 3.294 ms | -93.0% |
| `engine.dictionary_load_en` | 20.432 ms | 1.636 ms | -92.0% |
| `engine.dictionary_fuzzy_candidate` | 0.0502 ms | 0.0246 ms | -50.9% |
| `engine.dictionary_fuzzy_10k` | 0.0441 ms | 0.0169 ms | -61.7% |
| `engine.dictionary_fuzzy_50k` | 0.1187 ms | 0.0721 ms | -39.3% |
| `engine.dictionary_fuzzy_full` | 1.1809 ms | 0.8745 ms | -25.9% |
| `engine.dictionary_prefix_ru` | 0.00616 ms | 0.00659 ms | +7.0% |
| `engine.tap_typing_deferred_candidates` | 0.0646 ms | 0.0696 ms | +7.7% |
| `engine.tap_typing_eager_candidates` | 0.0913 ms | 0.0998 ms | +9.3% |
| `engine.swipe_papa` | 0.310 ms | 0.426 ms | +37.2% |
| `engine.autocorrect_veerom` | 0.472 ms | 0.474 ms | +0.3% |
| `engine.next_word_prediction` | 1.631 ms | 1.420 ms | -12.9% |

Память из того же `engine.json` (медианы, байты; `dict_total_bytes` это heap-retained словарь вместе с owned flat pack-буфером, `dict_mapped_bytes=0`):

| Метрика | RU dev | RU ветка | EN dev | EN ветка |
|---|---:|---:|---:|---:|
| `dict_total_bytes` | 19,111,197 | 15,957,590 | 11,930,260 | 8,912,663 |
| `dict_pack_bytes` | 0 | 15,707,773 | 0 | 8,897,157 |
| `dict_mapped_bytes` | 0 | 0 | 0 | 0 |
| process `heap_bytes` | 24,197,958 | 16,118,022 | 13,886,192 | 8,915,822 |
| `heap_allocs` | 2837 | 846 | 40 | 32 |

`dict_total_bytes` уменьшился на 16.5% для RU и 25.3% для EN. Пакетный буфер пока является owned heap-буфером (`packed=true`, `mapped=false`, `mapped_bytes=0`): отдельные `dict_pack_bytes` и `dict_mapped_bytes` показывают это без смешивания с будущим file-backed mapping. Полные сценарии и пороги остаются в артефакте Actions.

### BKD1 startup load in-place CRC (2027-01-02)

Замер `Bench` run [53201794225](https://github.com/gigvwvtt/betterkb/actions/runs/53201794225) на ветке `perf/dict-pack-load` с `suite=engine`, `repeats=7`, `warmup=1`, `compare_ref=dev` в одном job; `trend.json` имеет `status=ok` и 0 срабатываний порога. Загрузчик читает payload CRC и YO/CSR-секции напрямую из owned pack-буфера без промежуточной копии через 4 KiB stack chunk; debug-событие `ev=dict.pack.load` дополнительно пишет `read_us`, `validate_us` и `crc_us` для разделения фаз на устройстве.

| Сценарий | dev median | ветка median | delta |
|---|---:|---:|---:|
| `engine.dictionary_load_ru` | 7.081 ms | 6.541 ms | -7.6% |
| `engine.dictionary_load_en` | 3.658 ms | 3.507 ms | -4.1% |

| Метрика | RU dev | RU ветка | EN dev | EN ветка |
|---|---:|---:|---:|---:|
| `dict_total_bytes` | 15,957,590 | 15,957,590 | 8,912,663 | 8,912,663 |
| `dict_pack_bytes` | 15,707,773 | 15,707,773 | 8,897,157 | 8,897,157 |
| process `heap_bytes` | 16,118,022 | 15,978,470 | 8,915,822 | 8,915,822 |
| `heap_allocs` | 846 | 821 | 32 | 32 |

`dict_total_bytes`, `dict_pack_bytes` и `dict_mapped_bytes=0` не изменились. RU `heap_allocs` уменьшился на 25 за счёт предварительного резерва YO-таблицы, `heap_bytes` на 139,552 B. Предыдущий run [53201217616](https://github.com/gigvwvtt/betterkb/actions/runs/53201217616) на том же коде показал -11.1% RU и -9.4% EN; абсолютные миллисекунды на общем runner меняются между запусками, направление и неизменность памяти совпадают.

## BKD2 compressed columns (engine bench)

Замер `Bench` run [53246117717](https://github.com/gigvwvtt/betterkb/actions/runs/53246117717) на ветке `feat/bkd2-compression` (head `5839db3`) с `suite=engine`, `repeats=7`, `warmup=1`, `compare_ref=dev` в одном job. Публичные RU/EN паки пересобраны через `Dictionary pack data` run [53244158313](https://github.com/gigvwvtt/betterkb/actions/runs/53244158313) (head `3f3414c`): RU 13,023,925 B, EN 7,362,232 B; в заголовках `version=2`, `IDS_DELTA` и `CODES_6BIT` включены (`flags=31` RU, `flags=29` EN). Отрицательная дельта это ускорение или уменьшение памяти.

`trend.json` имеет `status=regression` и 2 срабатывания порога +50%: `engine.swipe_mama` +78.8% и `engine.swipe_papa` +99.7%. Baseline `dev` не читает BKD2 и на staged BKD2-данных падает в текстовый fallback (`dict_pack_bytes=0`, `dict_pack_version` отсутствует), поэтому это сравнение BKD2-пака с in-heap текстовым словарём, а не с BKD1-паком. Короткие свайпы (4 буквы) сканируют много кандидатов, и декодирование 6-bit `CODES` плюс compressed-id блоков на кандидата дороже прямого чтения текстовых массивов; длинные свайпы и остальные сценарии в порог укладываются.

| Сценарий | dev median | ветка median | delta |
|---|---:|---:|---:|
| `engine.dictionary_load_ru` | 62.329 ms | 20.572 ms | -67.0% |
| `engine.dictionary_load_en` | 31.410 ms | 10.848 ms | -65.5% |
| `engine.dictionary_prefix_ru` | 0.00881 ms | 0.00937 ms | +6.4% |
| `engine.dictionary_fuzzy_candidate` | 0.04518 ms | 0.05056 ms | +11.9% |
| `engine.dictionary_fuzzy_10k` | 0.03438 ms | 0.03853 ms | +12.1% |
| `engine.dictionary_fuzzy_50k` | 0.21199 ms | 0.17392 ms | -18.0% |
| `engine.dictionary_fuzzy_full` | 1.75035 ms | 0.84262 ms | -51.9% |
| `engine.autocorrect_veerom` | 0.51727 ms | 0.52772 ms | +2.0% |
| `engine.autocorrect_deep_scan` | 1.27759 ms | 1.18708 ms | -7.1% |
| `engine.swipe_rabota` | 2.46249 ms | 2.89619 ms | +17.6% |
| `engine.swipe_privet` | 1.46378 ms | 2.10525 ms | +43.8% |
| `engine.swipe_mama` | 0.51999 ms | 0.92964 ms | +78.8% |
| `engine.swipe_papa` | 0.41298 ms | 0.82455 ms | +99.7% |
| `engine.swipe_match_rabota` | 2.43046 ms | 2.87904 ms | +18.5% |
| `engine.tap_typing_deferred_candidates` | 0.09738 ms | 0.09999 ms | +2.7% |
| `engine.tap_typing_eager_candidates` | 0.13442 ms | 0.13171 ms | -2.0% |
| `engine.next_word_prediction` | 9.58562 ms | 5.94011 ms | -38.0% |
| `engine.engine_load_next_word` | 133.786 ms | 80.189 ms | -40.1% |
| `engine.cli_autocorrect_veerom` | 124.331 ms | 73.511 ms | -40.9% |
| `engine.cli_layout_ru` | 123.564 ms | 72.711 ms | -41.2% |

Память из того же `engine.json` (медианы, байты; baseline `dev` читает текстовый fallback, поэтому `dict_pack_bytes=0`):

| Метрика | RU dev | RU ветка | EN dev | EN ветка |
|---|---:|---:|---:|---:|
| `dict_total_bytes` | 19,111,197 | 13,273,742 | 11,930,260 | 7,377,738 |
| `dict_pack_bytes` | 0 | 13,023,925 | 0 | 7,362,232 |
| `dict_pack_ids_bytes` | нет поля | 1,319,250 | нет поля | 748,555 |
| `dict_pack_codes_bytes` | нет поля | 1,472,735 | нет поля | 808,505 |
| `dict_pack_version` | нет поля | 2 | нет поля | 2 |
| `dict_mapped_bytes` | 0 | 0 | 0 | 0 |
| process `heap_bytes` | 37,235,820 | 13,294,622 | 21,262,361 | 7,380,897 |
| `heap_allocs` | 2860 | 821 | 63 | 32 |
| process `rss_bytes` | 66,088,960 | 51,245,056 | 57,651,200 | 45,584,384 |

RU ids-секции: 3,512,192 B в BKD1 -> 1,319,250 B в BKD2; codes: 1,963,641 -> 1,472,735. EN ids: 2,013,984 -> 748,555; codes: 1,078,001 -> 808,505. Против раннего BKD1 `dict_total_bytes` (15,957,590 RU, 8,912,663 EN) BKD2 уменьшил словарь на 2,683,848 B RU (-16.8%) и 1,534,925 B EN (-17.2%); `dict_mapped_bytes=0` потому что буфер всё ещё owned heap, CRC и валидация читают его in-place.

## Исторические заметки

Ранее в этом файле хранились таблицы замеров с конкретных машин и запусков
декабря 2026 и января 2027. Они относились к промежуточным коммитам, старым
наборам данных и общим VM и не являются текущим baseline. Для новых
изменений запускайте `bench.yml` с `compare_ref=dev` и сравнивайте медианы в
одном job; числовые результаты остаются в артефактах Actions и в
`tools/perf/baseline.json`.
