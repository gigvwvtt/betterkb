# Debug logging and observability

Debug builds keep a persistent, structured event log on the device so typing
bugs (missed autocorrect, wrong gate decisions, two-finger recovery, swipes,
hold/accent panels) can be analysed after force-stop, reboot or adb
disconnect. Release builds are silent: no files and no formatting/IO overhead.
The same pieces are the seam for future opt-in observability paths.

## Architecture

```text
Blood core (pkg/kb/logging)
  Level{debug,info,warn,error}, Field key=value, format_event, Log ring,
  Metrics (bounded counters/histograms), ObservabilityConfig, FileSink
        │
        ├── CLI/desktop: --log LEVEL [--log-file PATH] → Log ring → FileSink
        │
        └── Android FFI (app/betterkb-mobile/ffi/logging.blood)
              bkb_set_log / bkb_log_pending / bkb_log_drain
              bkb_metrics_enable / bkb_metrics_clear / bkb_metrics_snapshot
                    │
                    ▼
        ru.betterkb.mobile.logging.DebugLog (debug-only gate: BuildConfig.DEBUG)
              │  bounded queue + background thread "betterkb-log"
              ├── LogcatSink        → logcat tag betterkb.perf
              ├── DebugLogFileSink  → filesDir/logs/betterkb-perf-YYYY-MM-DD.log
              └── DebugMetrics      → bounded counters/histograms in snapshot
                    │
                    ▼
        DebugLogExport (debug-only) → externalFilesDir/debug-logs
```

- **`pkg/kb/logging/logging.blood`** owns levels, key=value field formatting,
  the bounded in-memory `Log` ring, `Log.emit` / `Log.emit_with` callback
  sink and `Log.drain_*`. Disabled logs return after a single boolean check
  before formatting or allocating. `Log` is single-owner; Android/FFI access
  is serialized by the engine box lock. An enabled log also owns a bounded
  `Metrics` catalog and records one counter per emitted `src.event`.
- **`pkg/kb/logging/metrics.blood`** owns the bounded counters/histograms
  (`count/min/max/sum/avg` per named metric, fixed capacity, dropped-name
  counter) and the `metric name=...` snapshot format. Disabled metrics are a
  single boolean check and never allocate.
- **`pkg/kb/logging/observability.blood`** is the structured sink/level config
  seam (`SinkKind`, `SinkSpec`, `ObservabilityConfig`) for future opt-in sinks.
  Existing debug file/logcat paths are still driven by `DebugLog`; release
  builds keep `observability_disabled()` and never enable a sink.
- **`pkg/kb/logging/file_sink.blood`** is the local rotating `FileSink` for
  CLI/desktop and tests. Every filesystem error is caught and returned as
  `false`; logging never breaks the engine.
- **`app/betterkb-mobile/ffi/logging.blood`** exposes log control, a bounded
  newline drain and metrics snapshot/clear/enable. Existing ABI exports are
  unchanged; call sites in the engine emit to `k.log` only when `Log.wants`
  says the level is enabled.
- **Android `logging/` package** has `DebugLog` (facade + background worker),
  `DebugLogConfig` (enable flag, minimum level, directory, prefix, 2 MiB/file,
  5 files, queue capacity), `LogSink` interface, `LogcatSink`,
  `DebugLogFileSink`, `LogFormatter`, `LogEvent`, `LogLevel`, `DebugMetrics`
  (thread-safe bounded counters/histograms), `DebugLogExportCopier` (pure-Java
  export copy) and `DebugLogExport` (debug-only external-files export),
  `DebugLogRedactor`, `DebugLogCrypto`, `DebugLogArchiveBuilder`,
  `DebugLogSharePolicy` and `DebugLogShare` (debug-only external share flow).
  The only build gate is `BuildConfig.DEBUG` in `DebugLog`/`DebugMetrics` and
  the share flow; adding a future sink or opt-in level does not touch call
  sites. Debug builds fan out to logcat and the private file sink; release
  builds return immediately.

### Settings Compose observability

The Compose settings shell (`settings/core/SettingsLogger.kt`) uses the same
debug gate. `DebugSettingsLogger` emits `ev=settings.<event>` lines under tag
`betterkb.settings` and increments bounded `settings.<event>` metrics; the
`NoopSettingsLogger` and disabled debug builds are no-ops. Events cover
navigation/search-open, engine/profile lifecycle, setting/theme/tuning/sound/
language changes, dictionary actions, quick-actions drag start/drop/preview,
share policy/prepare/launch failures and license reads. Startup boundary
failures are logged with a fallback instead of killing the shell:
`prefs.read_failed` (storage type mismatch), `engine.start_failed` /
`engine.retry_failed` / `engine.reload_failed`, `ime.checks_failed` /
`ime.observer_failed`, and `profile.resolve_failed` / `profile.persisted_failed`.
Fields contain stable keys/counts/anchors only, never typed text, dictionary
words, clipboard text or share passwords. Useful greps:
`ev=settings.engine.ready`, `ev=settings.nav`, `ev=settings.theme.change`,
`ev=settings.quick.drag_reorder`, `ev=settings.dictionary.add`,
`ev=settings.share.warning`, `ev=settings.profile.switch`,
`ev=settings.prefs.read_failed`.

The file sink is append-only and daily:
`filesDir/logs/betterkb-perf-YYYY-MM-DD.log`, with size rotation to
`.1.log`, `.2.log`, ... and a retention cap of the newest 5 matching files.
Writes happen on the background `betterkb-log` thread through a buffered
writer and are flushed per batch; a full queue drops events and increments a
counter instead of blocking the UI/IME thread. Storage full/unavailable and
sink exceptions are swallowed.

Session start writes a header line with timestamp, app version/build, device
model, API level, system language, UI language, theme, layout size/one-handed
settings and boxed-keys state; a stop marker is written on shutdown.

## std.Log adapter

`pkg/kb/logging/std_log.blood` adds a lexical `std.Log` layer over the existing
`Log` facade. New engine code can use `std.Log.debug/info/warn/error`,
`std.Log.span`/`span_at`/`with_span` and borrowed `std.log.Field` values while
the adapter forwards into the same bounded ring, key=value formatter and metrics
catalog. The existing `Log`, `Metrics`, `FileSink`, `Observability`, FFI drain
exports and Android `DebugLog` path stay unchanged.

Use the adapter at the call boundary:

```blood
let log = kb.logging.configured(.Debug, 256)
let sink = kb.logging.StdLogSink.new(move log)
provide { kb.logging.StdLog(sink) } {
    std.Log.log(.Debug, "typing", "tap", [.Str("label", "п")])
    let s = std.Log.span_at(.Info, "svc", .None, "load")
    s.end_with(.Ok, [])
}
let log = kb.logging.StdLogSink.take(move sink)
```

`StdLogSink` is a shared handle because `std.Log` is `shareable`. It owns one
`Log` behind a mutex; provide the layer at the operation boundary and restore
the single-owner value with `StdLogSink.take` after the block. Do not store
`std.Log`, a `Span`, or a live provider inside `Keyboard` or `std.hot` state.
The adapter uses no `std.sys.Clock`, `std.sys.Env` or `std.sys.Stdio`
capability, so the `pkg/kb` capability profile remains `caps: [.Fs]`. Span
durations use the monotonic `std.perf.now_ns()`.

Mapping from `std.Log` to the existing key=value wire:

| std.Log input | Existing log output |
|---|---|
| `level` | `lvl=debug|info|warn|error`; `Trace` folds to `debug` |
| `target` | `src=<target>` (`src=""` when target is empty) |
| `msg` (events) | `ev=<msg>` |
| borrowed `std.log.Field` | the same key and typed value in `Field` form |
| `span_at`/`with_span` begin | `ev=span.begin` plus `name=<span name>` and begin fields |
| `span.end`/`end_with` | `ev=span.end` plus `name`, `status=unset|ok|error`, `duration_ns` and end fields |
| failed `with_span` body | end status `error`, matching `SpanStatus.Error` |

Every emitted event still increments the existing `src.event` counter in
`Metrics`; span lines increment `src.span.begin` and `src.span.end`. Field
conversion happens only after the existing `Log.wants` level check, so a
disabled log returns after a boolean check and performs no formatting or
heap allocation. `Log` remains the single-owner hot-state value; the adapter
is additive and old call sites keep their exact wire output.

Tests adopt `std.Log.Sim` directly (`provide { std.Log.Sim }`) and inspect
captures with `std.sim.Log.records/events/spans/drain/clear/len/set_min_level`.
Each `provide` creates fresh deterministic state with IDs starting at 1 and
`ts_ns`/`duration_ns` left at 0, so tests can assert levels, fields, nested
spans, failure status and isolation without a production drain. Adapter tests
wrap a configured `Log` with `StdLogSink.new` and assert the same key=value
lines and metrics snapshot.

To enable debug logs, start the CLI with `--log debug [--log-file PATH]`, or
on a debug Android build call `bkb_set_log(h, "debug", capacity)` and drain
with `bkb_log_drain`. Useful greps are `src=typing ev=tap`,
`src=autocorrect ev=decision`, `ev=span.begin`, `status="error"` and
`metric name=` in `bkb_metrics_snapshot` output or exported log files. The
`tools/analyze_debug_logs.py` report accepts the merged key=value lines and
metrics snapshots unchanged.

Call-site migration is intentionally incremental. `kb.keyboard.log_event_std`
is the representative seam; existing `log_event` and direct `Log.emit` callers
are unchanged. Follow-up candidates are state change events in `state.blood`,
`preferences.blood` and `input_policy.blood`; typing and autocorrect events in
`typing.blood` and `autocorrect.blood`; candidate refresh in `candidates.blood`;
gesture events in `gestures.blood`; loader and context-model events in
`loading.blood` and `prediction.blood`; and CLI/FFI configuration events. Each
migration keeps the same source, event name and field names.

## Diagnostics in Blood core

The existing `perf` JSON field keeps its ABI and meaning. When debug logging is
enabled, structured events flow through `kb.logging`:

- `src=candidates ev=refresh` — gate, typed word, limit, expanded, raw/corr/
  rerank/candidate counts, candidate list, perf components.
- `src=autocorrect ev=decision` — typed word, known flag, typed/candidate
  counts, max distance, candidate, cost, gate reason (`known_common`,
  `count_gate`, `confidence_gate`, `blocked`, `same`, ...) and accepted flag.
- `src=typing ev=tap` / `ev=commit` — key label, touch offsets, word, language/
  mode/shift, commit trigger (`space`/`punct`), autocorrect from/to, candidates.
- `src=autocorrect ev=calibration` — typed word, known flag, bucket
  (`short`/`medium`/`long`/`extra_long`), candidate, edit/spatial/class costs,
  evidence/confidence and floors, rival margin/floor, accepted flag and
  `gate` reason; metric `autocorrect.calibration` counts the decision path.
- `src=autocorrect ev=user_fixed` — typed spelling, candidate, and the
  `user_kept`/`user_fixed` gate when a session user-fixed spelling suppresses
  a later rewrite; the corresponding `src=autocorrect ev=decision` keeps
  `gate="user_kept"` with `typed="..."`.
- `src=gestures ev=swipe` / `side_flick` — outcome/gate, gesture, duration,
  point count, first candidate, candidate list, language/mode.
- `src=state ev=language.change|mode.change|setting.change|theme.change|
  phonetic.change|layout.variant|incognito.change|input.change|extension.toggle|tuning.preset|tuning.reset`
  and `src=engine ev=log.configured`. Tuning events carry `id=`, `unknown=`,
  `applied=`, `failed=` and `failed_keys=` plus metrics `state.tuning.preset`,
  `state.tuning.preset.<id>`, `state.tuning.reset`, `state.tuning.failed` and
  `state.tuning.change`.
- `src=cli ev=load` in CLI sessions.

The Android UI/touch layer routes its existing `betterkb.perf` strings
(tap/two-finger/hold/swipe/lifecycle/draw) through `DebugLog` behind
`DebugLog.isEnabled()` guards, and `Engine` drains the Blood ring via
`bkb_log_drain` after refresh/tap/swipe into `betterkb.core` events. The
`DebugLog` facade is initialized from `EngineHolder`/`BetterKbService`, emits
session markers on IME create/start/finish/destroy, and `NativeEngine` exposes
`setLog`/`logPending`/`drainLog`/`metricsEnable`/`metricsClear`/`metricsSnapshot`
backed by the JNI functions.

Phase 2 adds a bounded `DebugMetrics` layer on Android and richer structured
events without changing existing e2e log strings:

- touch/gesture: two-finger start/action/recovered/tap/shift/caps/hide,
  one-handed side switches, slide modifiers, flicks, candidate flicks,
  punctuation/symbol flicks, side delete, hold panel open/pick and
  accent/symbol picks, swipe trace start/result/miss, tap key/drop/symbol;
- UI/state: panel mode opens (emoji/clipboard/letters), action/quick-action
  opens, slow draw/refresh timings (`ui.draw_ms`, candidate refresh), language,
  theme, layout size, space label, one-handed, phonetic, font and engine
  setting changes (`betterkb.state` `ev=setting.change`/`language.change`/
  `theme.change`/`layout.size.change`/`one_handed.change`);
- engine/storage/exceptions: cold-open/init/save timing histograms
  (`engine.cold_open_ms`, `engine.init_*_ms`, `engine.save_ms`), state
  write/read failures, queue drop/sink failure counters, and caught
  clipboard/asset/selection/haptic/IME/settings exceptions with metric
  counters;
- tuning backend (`src=tuning`, debug only): `ev=set`, `ev=preset`,
  `ev=reset`, `ev=tuner.enable`, `ev=tuner.signal`, `ev=tuner.reject`,
  `ev=tuner.apply`, `ev=tuner.reset` with numeric/aggregate fields only
  (no typed words or clipboard text); metrics `tuning.set`,
  `tuning.set.clamped`, `tuning.set.unknown`, `tuning.preset`,
  `tuning.preset.unknown`, `tuning.tuner.accept`, `tuning.tuner.reject`,
  `tuning.tuner.clamp`. Details: [tuning.md](tuning.md).
- metrics snapshots use the shared line format
  `metric name=<name> count=<n> min=<n> max=<n> sum=<n> avg=<n>` and include
  `metrics.dropped` when the metric-name cap is exceeded.

Example line:

```text
lvl=debug src=autocorrect ev=decision typed="веером" known=true typed_count=1 maxd=2 cand="вечером" cand_count=1024 cost=0 accepted=true gate="known_rare" lang=ru blocked=0
```

## Retrieval

Pull and merge all on-device files into a local directory:

```bash
python3 tools/pull_debug_logs.py --serial <id> --out betterkb-logs
# -> betterkb-logs/betterkb-perf-merged.log, betterkb-logs/raw/..., manifest.json
```

Direct one-liner for the current day:

```bash
adb exec-out run-as ru.betterkb.mobile cat files/logs/betterkb-perf-$(date +%F).log
```

The existing host collector (`betterkb-log-collector.sh` streaming logcat tag
`betterkb.perf`) remains a fallback; `LogcatSink` preserves that tag.

### Debug-only export without `run-as`

When `run-as` is unavailable (some emulators/user builds), a debug APK can copy
its logs and metrics into the app external files directory:

```bash
adb shell am broadcast -a ru.betterkb.mobile.action.EXPORT_DEBUG_LOGS -p ru.betterkb.mobile
adb pull /sdcard/Android/data/ru.betterkb.mobile/files/debug-logs betterkb-logs-export
```

The receiver exists only in the debug manifest (`src/debug`); release builds
have no receiver, no export directory and no file/logcat sink. The export
folder contains raw `betterkb-perf-*.log` files, `metrics.txt` (Android
metrics) and, when an engine is open, `core-metrics.txt` (Blood metrics).
`DebugLogExportCopier` replaces only its managed files on each export so the
export directory stays bounded.

### Share logs (debug only)

In a debug build open Settings, open the Developer section and tap
`Отправить логи` / `Send logs`. The dialog has two
checkboxes, both on by default:

- `Скрыть набранный текст` / `Hide typed text` replaces user words,
  candidates and letter taps with non-reversible per-export tokens.
- `Зашифровать паролем` / `Encrypt with password` encrypts the archive with
  AES-256-GCM using a key derived from the passphrase with
  PBKDF2-HMAC-SHA256. Ask the owner for the passphrase.

Turning either checkbox off opens a large red `ТЫ УВЕРЕН?` / `ARE YOU SURE?`
warning dialog. Disabling encryption explains that the file will be sent
unencrypted and readable by anyone in the chat. Disabling text redaction
explains that typed words and candidates will remain in the logs. If both are
off the warning lists both risks. The checkbox stays disabled only after the
explicit confirm button is tapped; Cancel, Back or dismissing the dialog
restores the checkbox to ON. The transitions live in pure-Java
`DebugLogSharePolicy` and are unit tested.

On confirm the app flushes the log queue, builds a zip under app cache
(`cache/log-share/betterkb-logs-YYYYMMDD-HHmmss.zip` or `.zip.enc`), deletes
older share files, and opens the Android share chooser titled
`Отправить логи` / `Send logs` with a `FileProvider`
read grant. The chooser lists installed apps that accept the MIME type;
`application/zip` is used for a plain zip and `application/octet-stream` for
an encrypted file. Errors show a toast and are logged as `ev=share` /
`ev=share.launch` with `result=error reason=...` plus `share.*` metrics. The
passphrase is never logged or stored. A debug-only `FileProvider` in
`src/debug/AndroidManifest.xml` exposes only `cache/log-share/`; release builds
have no button, provider, receiver or share files.

#### Redaction policy

Redaction applies to exported logs without changing event names, gates,
reasons, flags, counts, timings, language, mode or metrics lines. It covers
the audited user-text fields and plain perf lines:

- Blood structured fields: `word`, `typed`, `cand`, `cands`, `first`, `text`
  (row rule tail), `label` when the value is a letter/digit (control labels
  `space`, `⌫`, `⏎`, `⇧`, `123`, `symbols`, `ABC` and punctuation stay), and
  `from`/`to` on commit/autocorrect events. State transitions keep their
  `from`/`to` values (`ru`/`en`, themes, modes).
- Plain Android perf lines: `engine.tap=`, `engine.slideTap=`, `tap=`,
  `label=`, `target=`, `mod=`, `value=` on hold-pick, `tapDrop` key labels,
  `candidate popover <word>` and the bracketed candidate list in
  `candidates bg=...`.
- `cands` and bracketed candidate lists are split by comma and each item is
  tokenized, so candidate order and count stay visible.
- Tokens are `u<length>_<10 hex chars>` from HMAC-SHA256 with a random
  32-byte key created for one export. Equal raw words map to the same token
  inside that export (`typed`/`from`/`word`/`cand`/`cands` correlate), and a
  fresh key per export prevents cross-export matching or dictionary lookup.
- Metrics files contain only static metric names and numbers, so they are
  copied unchanged. Session headers keep device/version/locale settings but no
  typed text. User dictionary files and private state exports are not
  included. Stack traces are not rewritten, so avoid sharing a log whose
  exception message itself contains user text.

#### Encryption format and owner decryption

Encrypted archives use a versioned binary header followed by AES-256-GCM
ciphertext and a 16-byte tag. All lengths are fixed for version 1 and all
integers are big-endian:

| Offset | Size | Field |
|---|---|---|
| 0 | 8 | magic `BKBLOG1\n` |
| 8 | 1 | version `1` |
| 9 | 4 | PBKDF2-HMAC-SHA256 iterations (`200000` in app) |
| 13 | 16 | random salt |
| 29 | 12 | random IV |
| 41 | rest | AES-256-GCM ciphertext with 16-byte tag |

The 41-byte header is authenticated as AAD. Each export uses fresh random
salt and IV. Decrypt ownership-side with the single-file Java tool:

```bash
java tools/LogDecrypt.java betterkb-logs-20270101-120000.zip.enc '<passphrase>' betterkb-logs.zip
unzip -l betterkb-logs.zip
```

The tool exits with code 0 on success, 2 for usage, 3 for a wrong passphrase
or tampered header/ciphertext, and 4 for file I/O errors. It only prints the
decrypted byte count and output path, never the passphrase or plaintext.
Plaintext zip bytes are never written to disk when encryption is enabled;
unencrypted mode writes only the sanitized zip (or raw zip if redaction was
confirmed off). Share files are deleted before the next share, so pull the
last file before sharing again if needed.

### Analysis report

```bash
python3 tools/analyze_debug_logs.py --input betterkb-logs/betterkb-perf-merged.log
# or analyze a debug export directory (logs + metrics.txt + core-metrics.txt):
python3 tools/analyze_debug_logs.py --input betterkb-logs-export \
  --report-out report.txt --json-out report.json
```

The analyzer summarizes sessions, event counts, autocorrect gate reasons,
timings, metrics and errors, flags anomalies (`dropped_logs`, `repeated_crash`,
`repeated_errors`, `missing_sessions`) and prints a one-page text report or
machine JSON. `python3 tools/analyze_debug_logs.py --self-test` runs offline.

## CLI

```bash
# File sink with rotation (implies --log debug when no level is given)
betterkb --log debug --log-file /tmp/betterkb.log repl

# Without a file path events go to stderr; default is disabled/no-op
betterkb --log info --data data autocorrect ru превет
```

## Privacy and release

- Debug logs may contain typed words, candidates and editor context by owner
  decision; they stay in app-private storage and are only read via `run-as`
  on a debuggable build. The share flow defaults to redacting that text and
  encrypting the archive; disabling either requires the loud confirmation.
- Release builds have no file sink, no logcat forwarding and no formatting/IO
  overhead from `DebugLog`; the debug flag remains off and telemetry stays off.
- Any future non-debug sink must be explicitly enabled through
  `DebugLog.configure`/a new config path rather than changing call sites, and
  must keep the same privacy gate.

## Tests

- Blood: `pkg/kb/logging/logging_tests.blood` (levels, disabled no-op,
  formatting, bounded eviction, callback sink, file rotation/retention and
  storage-failure tolerance), `pkg/kb/logging/std_log_tests.blood` (`std.Log.Sim`
  events/levels/fields/spans/failure status/isolation, adapter key=value and
  metrics mapping, disabled no-format/no-allocate proof and keyboard parity),
  `pkg/kb/logging/metrics_tests.blood` (disabled
  metrics, counters/histograms, capacity overflow/dropped accounting, log-event
  metrics), `pkg/kb/logging/observability_tests.blood` (structured sink/level
  config stub), `pkg/kb/keyboard/tests/diagnostics_tests.blood`
  (autocorrect/state diagnostics, disabled path),
  `app/betterkb/tests/logging_tests.blood` (CLI options/file output),
  `app/betterkb-mobile/tests/logging_tests.blood` (FFI enable/filter/drain and
  metrics snapshot/clear).
- Android JUnit: `logging/LogFormatterTest`, `logging/DebugLogFileSinkTest`
  (append across sessions/days, size rotation, day retention, disabled config,
  storage failure tolerance), `logging/DebugLogTest`,
  `logging/DebugMetricsTest` (disabled no-op, counters/histograms, bounded
  capacity), `logging/DebugLogExportCopierTest` (export copy/stale cleanup/
  failure tolerance), `logging/DebugLogQueueTest` (queue/sink flush, full-queue
  drop metric, shutdown), `logging/DebugLogRedactorTest` (sensitive fields,
  control labels, plain perf lines, correlation, metrics/state untouched),
  `logging/DebugLogCryptoTest` (AES-GCM roundtrip, wrong passphrase, unique
  salt/IV, tamper/truncation rejection, host `tools/LogDecrypt.java` cross-test),
  `logging/DebugLogArchiveBuilderTest` (redacted/encrypted archives, naming,
  stale cleanup, error results), `logging/DebugLogSharePolicyTest` (confirm/
  cancel checkbox transitions and combined warning), `settings/TuningSettingsTest`
  (preset/reset catalog, clipboard_suggestions exclusion, event lines/metrics).
- Tool: `python3 tools/pull_debug_logs.py --self-test` and
  `python3 tools/analyze_debug_logs.py --self-test`; `tools/LogDecrypt.java`
  is exercised from `DebugLogCryptoTest` in CI.
