# Blood 0.0.30 upgrade and upstream capability audit

Status: toolchain pin updated to Blood `0.0.30`; no engine source migration is
required for the version bump. Logging and standard-library overlap findings
are documented below as follow-up work, not mixed into this upgrade.

## 1. Upstream release selected

| Item | Value |
|---|---|
| Release | Blood `v0.0.30` |
| Tag commit | `c28f09053cb2fdabfd3bd6ee6aa8222ad3614309` |
| Release published | 2027-01-01 |
| Previous pin | `v0.0.28`, commit `c3b7430d145ebedb7248e0b92a86780d14c8c211` |
| Release path | `v0.0.29` (feature release) + `v0.0.30` (point fixes) |

Verification performed against the upstream repository at tag `v0.0.30`:

- `v0.0.30` resolves to commit `c28f09053cb2fdabfd3bd6ee6aa8222ad3614309`;
  the GitHub release `v0.0.30` targets the same commit.
- Release assets exist for `linux-x86_64`, `linux-arm64`, `macos-arm64`, and
  `windows-x86_64`, plus `SHA256SUMS.txt`, `UPGRADE.md`, `api-diff.txt`, and
  `api-sigs.tar.gz`.
- `tools/install/install.sh` at `v0.0.30` is generic and accepts
  `--version 0.0.30`; its SHA-256 is
  `aa370ee4ec5204e7c76273840e27af55ca55a72f8171f29de323aae0ad6a2a6e`.
  The setup-blood action now pins the matching `v0.0.30` script hash.
- `v0.0.30` reports `api-diff`: 0 removed, 0 changed, 0 added relative to
  `v0.0.29`. The feature changes listed by the owner are from `v0.0.29`.

No local Blood toolchain installation, check, test, lint, or build was run.
All verification is through GitHub Actions using `.github/actions/setup-blood`.

## 2. Files changed for the pin

- `.github/actions/setup-blood/action.yml`: default version `0.0.30`, installer
  SHA-256 updated to the `v0.0.30` script.
- `README.md`, `docs/build.md`, `docs/development.md`,
  `docs/troubleshooting.md`, `mobile/README.md`: current requirement/reference
  version text updated to `0.0.30`.
- `docs/blood-update.md`, `docs/README.md`: this report and its index link.

Historical measurement notes in `docs/benchmarks.md` and
`docs/testing-report.md` keep `0.0.28` because they describe measurements
taken with that compiler; they are not install pins and were not rewritten.

No manifest change was needed:

- `workspace.blood` and package manifests have no `toolchain:` pin.
- `app/betterkb-mobile/package.blood` declares only
  `ffi: Ffi { symbols: ["bkb_*"] }`; it uses no `Ffi.links`, no legacy OS
  link sections, and no `Ffi.archives`.
- No `pkg/log`, `pkg/crypto`, `crypto.awslc`, `@sealed`, `pub impl`,
  `priv impl`, or `ui.android` APIs are used. `crypto` hashing is limited to
  `std.crypto.Sha256` in `pkg/kb/corpus_prep/corpus_prep.blood`.

## 3. Breaking changes and migration impact

### Blood 0.0.30

| Change | Impact on betterkb |
|---|---|
| Non-Windows AArch64 targets require Clang 18+ or Apple Clang 17+ | CI installs Clang on `ubuntu-24.04` and builds `android-arm64` with NDK 27; check android jobs after the bump. Windows/x86-64 floors are unchanged. |
| Rebinding a lent local while an inline slot borrow is live is rejected; returning/storing a `view` from a lent local is rejected | Static ownership rule, possible compile-only break. No known pattern identified by inspection; `blood check` is the gate. |
| `pkg/grammar` cumulative tag-dispatch limits (65,536 states / 262,144 suffixes) | `pkg/grammar` is not a dependency; no impact. |
| `OLDEST_CHECKOUT_PIN` raised to `0.0.30` | No manifest `toolchain:` pin exists; setup-blood installs `0.0.30` as default. Older pinned checkouts need `BLOOD_TOOLCHAIN=local`, not used here. |
| Compiler constant/ownership fixes, Mach-O scratch linking, `grpc`, `tar`, `walk`, `grammar` fixes | No action. |

### Blood 0.0.29

| Change | Impact on betterkb |
|---|---|
| `std.Log.Sim`, `std.sim.Log`, owned `pkg/log` record types moved to `std.log` | Not used by current code (`pkg/kb/logging` is custom). No compile dependency; see logging migration plan. |
| `Ffi.links` and `Ffi.archives` musl triples | Manifests use only `Ffi.symbols`; legacy link sections remain accepted. `blood rewrite --pass ffi-links` is not needed. |
| `blood build --emit staticlib` on `android-arm64` | Not used; mobile builds a shared library with `--emit cdylib`. Future option only. |
| `BLOOD_ALIGNAS` C header output | No `--emit-header` or `@derive(abi.C)` output in this repository; no action. |
| New packages `s3.sigv4`, `epub`, `bibtex`, `html`, `xml`, `pdf` | Not dependencies; no action. |
| RSA/ECDSA on `crypto.Crypto`; `crypto.Disabled`; `crypto.awslc` now needs `.Random` | Not used; only `std.crypto.Sha256` is used. No action. |
| `@sealed`, stricter `impl` visibility, package-scoped impl keys | No `sealed` attributes or `impl` blocks in this repository; no action. `~impl:` test titles are not used. |
| Scoped `blood check` / `blood test` / incremental `blood build` per package closure | Behavior improvement; workspace has three members and CI exercises all of them. No manifest change. |
| API-twin cleanup across `arrow`, `audio`, `decimal`, `lz4`, `metrics`, `msgpack`, `otel`, `parquet`, `tree_sitter`, `trie`, `tui`, `uint`, `yaml` | None of those packages are dependencies; no action. |
| `std.ffi.CStr`, `std.os.from_raw`, `std.sys.Poller`, handle/`watch` capability changes | Not used in `pkg/kb`, `app/betterkb`, or `app/betterkb-mobile`; no action. |
| `std.hot` state ABI v15 / box tag v3; cache format bumps | Transient in-process handles only, rebuilt from source each build; no persisted store to migrate. CI runs `blood load` implicitly through check/build. |
| `std.text` additions, `std.hash.crc32c`/`crc32`, `std.json` features | Available for the wheel-audit follow-ups below; no direct breakage. |

No automatic migration rule is required for `0.0.29` or `0.0.30` in this
repository: all changed APIs are unused, and no manifest rewrite is needed.

## 4. Feature compatibility matrix

| Feature | Upstream package/API | betterkb use and impact | Recommendation |
|---|---|---|---|
| Structured log service and in-memory testing | `std.Log`, `std.log.Level/Field/Record/OwnedField/Value`, `std.Log.Sim`, `std.sim.Log` | Custom `pkg/kb/logging` ring/format/metrics and Android FFI drain. No compile overlap. | Keep domain facade and ABI; use `std.Log.Sim` for new log/span logic behind an adapter later. |
| Log sinks and filters | `pkg/log` `Ring`, `File` (JSONL rotation), `Stderr`, `Filter`, `Filter.By`, `With`, `SpanTracker` | Custom `FileSink` (text rotation), `Log` ring, `ObservabilityConfig`. Wire format and capability profile differ. | Keep custom for current key=value wire and Android drain; consider `pkg/log` only if JSONL output is accepted. |
| Per-target native linking | `Ffi.links`, `Ffi.archives` with musl triples | Only `Ffi.symbols`; JNI wrapper is built and linked manually by `mobile/build.*`. | No change now. Future option: declare NDK/JNI link flags or prebuilt archives if native deps appear. |
| Android static library output | `blood build --emit staticlib --target android-arm64` | Current build emits `libbetterkb_core.so` (`cdylib`) and JNI wrapper links it. | No change now. Evaluate static linking to reduce `.so` count/size only with a measured mobile benchmark. |
| Portable C header alignment | `--emit-header`, `@derive(abi.C)` `BLOOD_ALIGNAS` | No generated C headers in repo; JNI header is fixed. | No-op. Re-check only if a future ABI export uses `@derive(abi.C)`. |
| S3 signing | `pkg/s3/sigv4` (`AWS4-HMAC-SHA256`) | Offline keyboard; no cloud/network paths. | No-op. Keep offline/privacy boundary. |
| E-book/document formats | `pkg/epub`, `pkg/bibtex`, `pkg/html`, `pkg/xml`, `pkg/pdf` | No EPUB/BibTeX/HTML/XML/PDF workflows in the keyboard. | No-op. |
| Asymmetric crypto | `crypto.Crypto` RSA/P-256/P-384, typed `crypto.rsa/p256/p384`, `crypto.Disabled`, `crypto.awslc` | Only `std.crypto.Sha256` for corpus content hashing. No TLS, signatures, or key storage. | No-op. Do not add a crypto backend for the upgrade; `.Random` cap only matters if `crypto.awslc` is later added. |

## 5. `std.Log` / `std.Log.Sim` versus `pkg/kb/logging`

### Current custom surface (keep as the domain boundary)

- `pkg/kb/logging/logging.blood`: `Level{Debug,Info,Warn,Error}`, owned
  `Field` builders, `format_event` key=value formatter, bounded `Log` ring
  with `dropped`/`total`, `drain_text`/`drain_lines`/`drain_text_max`, and
  `emit`/`emit_with`.
- `pkg/kb/logging/metrics.blood`: bounded named counter/histogram catalog with
  `count/min/max/sum/avg` text snapshots and dropped-name counter.
- `pkg/kb/logging/file_sink.blood`: rotating text file sink with all I/O
  errors converted to `false`.
- `pkg/kb/logging/observability.blood`: sink/level config vocabulary stub.
- `app/betterkb/cli/runtime.blood` and `app/betterkb-mobile/ffi/logging.blood`:
  CLI stderr/file flush and the stable `bkb_set_log`, `bkb_log_pending`,
  `bkb_log_drain`, `bkb_metrics_enable`, `bkb_metrics_clear`,
  `bkb_metrics_snapshot` exports.
- `docs/logging.md`, `tools/analyze_debug_logs.py`, Android
  `ru.betterkb.mobile.logging.*` consume the current key=value lines and
  `metric name=...` snapshot format.

### What upstream provides and does not

- `std.Log` is a shareable lexical service with `enabled`, `emit`,
  `begin_span`/`end_span` and helper functions (`std.Log.info/debug/warn/error`,
  `span_at`, `Span.end`, `mark_error`). It adds `Trace`, OTLP severity numbers
  (1/5/9/13/17), borrowed `Field` views, spans/trace context, and no built-in
  sink (default `std.Log.Null`). It has no drain ABI, bounded drop marker,
  metrics catalog, file rotation, or key=value formatter.
- `std.Log.Sim` is a terminal test layer. Each `provide { std.Log.Sim }` opens
  fresh mutex-guarded state with `std.sim.Log.{records,events,spans,drain,clear,len,set_min_level}`,
  deterministic IDs starting at 1, and `ts_ns`/`duration_ns` left at 0. It
  needs no `std.sys.Clock` or outer sink, but it is not a production drain and
  not a drop-in Android backend.
- `pkg/log` owns the reusable sinks: `Ring.Buffer` (bounded shared ring),
  `File` (append-only JSONL with rotation, mode, open-regular checks, drops
  and clear), `Stderr`, `Filter`, `With`, `SpanTracker`. `pkg/log` declares
  `caps: [.Clock, .Env, .Fs, .Stdio]`; the `File` sink alone needs `.Fs` and
  `.Clock` for timestamps.
- Owned record types (`std.log.Record`, `OwnedField`, `Value`, `Record.Kind`,
  `SpanStatus`, `own_fields`, `Field.key`) now live in `std.log`; `pkg/log`
  reuses them. `Record` has `kind`, `level`, `target`, `ts_ns`, `ctx`,
  `parent_id`, `msg`, `fields`, `duration_ns`, and `status`.
- `pkg/metrics` is a separate Prometheus/OpenMetrics registry with
  lock-free counters/gauges/histograms and labeled families; it does not emit
  the current bounded `metric name=... count=... min=... max=... sum=... avg=...`
  snapshot expected by the Android debug export.

### Recommendation

Keep `pkg/kb/logging` as the production facade and stable wire/ABI layer.
Do not replace it wholesale with `std.Log.Sim` or `pkg/log` in this upgrade.

1. **Keep:** `format_event` and key=value line shape; bounded `Log` ring and
   `drain_text_max`; `Metrics` snapshot format; rotating `FileSink`; release
   silence and zero-allocation disabled path; single-owner state inside
   `Keyboard` via `std.hot`; all `bkb_*` exports and Android `DebugLog`.
2. **Wrap later (recommended first step):** add a `pkg/kb/logging` adapter
   layer implementing `std.Log` that forwards `enabled`/`emit`/span hooks into
   the existing ring/metrics formatter. New engine code can then call
   `std.Log.debug/info` or open spans with borrowed fields, while existing
   lines, tests, analyzer, and Android drain stay unchanged. Default
   `std.Log.Null` keeps tests that do not inspect logs unchanged.
3. **Adopt `std.Log.Sim` in tests:** use `provide { std.Log.Sim }` for new
   log/span behavior tests (records, span fields, failure status, target/level
   filtering) instead of building a second in-memory capture type. Use
   `std.sim.Log` control ops (`drain`, `clear`, `set_min_level`) in tests that
   need isolation. Do not stack clocked `pkg/log` sinks over `Log.Sim`; its
   timestamps/IDs are deterministic test values.
4. **Do not use `pkg/log.File` as the Android/CLI default yet:** it emits JSONL,
   not the existing key=value format parsed by `tools/analyze_debug_logs.py`
   and Android export; it also needs `.Clock`/`.Fs` capabilities that would
   widen `pkg/kb` from `caps: [.Fs]` and add `std.sys.Clock` requirements to
   Android paths. Keep `FileSink` unless a versioned wire-format migration is
   worth the tooling changes.
5. **Do not replace `Metrics` with `pkg/metrics` yet:** the Android export
   contract and bounded-cardinality snapshot are simpler than Prometheus
   naming/label rules; revisit only if Prometheus/OpenMetrics or OTLP export is
   actually needed.

### Test impact, risks, and scope

- Tests: existing `logging_tests.blood`, `metrics_tests.blood`,
  `observability_tests.blood`, `app/betterkb/tests/logging_tests.blood`, and
  `app/betterkb-mobile/tests/logging_tests.blood` remain valid. Add adapter
  tests with `std.Log.Sim` for spans/fields and at least one test proving
  disabled `Log` does not format or allocate.
- Risks: changes to caps (`pkg/log` pulls `.Clock`, `.Env`, `.Stdio`), lexical
  service lifetime versus `Engine.hot` state, JSONL/level/severity/format
  mismatch, trace/span ID nondeterminism in production, and Android ABI drift.
  `std.Log` cannot be stored inside the hot box; it must be provided at the
  call boundary or adapted to the existing per-engine log object.
- Estimate: adapter + tests ~0.5-1 day; migrating selected call sites to
  `std.Log` fields/spans ~1-2 days; optional `pkg/log` sink replacement with
  wire-format migration ~1-2 days. Recommendation: follow-up PR after this
  toolchain bump, priority medium.

## 6. Standard-library and package wheel audit

Scope: bounded scan of `pkg/kb/**`, `app/betterkb/**`,
`app/betterkb-mobile/**`, and `mobile/` against upstream `std/` and `pkg/` at
`v0.0.30`. No runtime code was changed by this audit.

| # | Our path / custom wheel | Upstream capability | Overlap and gap | Recommendation | Priority / effort / risk | Do now? |
|---|---|---|---|---|---|---|
| 1 | `pkg/kb/logging/**` ring, fields, formatting, capture, file rotation, metrics, observability config | `std.Log`, `std.log.Record/OwnedField`, `std.Log.Sim`, `pkg/log` `Ring/File/Stderr/Filter/With`, `pkg/metrics` | Upstream covers records/spans, test capture, JSONL ring/file rotation, filters, Prometheus metrics. It does not cover our key=value wire, bounded Android drain/max-bytes semantics, release gate, single-owner hot ABI, or `metric name=... avg=...` snapshot. | Keep facade/ABI/metrics/file; add `std.Log` adapter and use `Log.Sim` in tests; defer `pkg/log` sink replacement. | Medium / 0.5-2 days / medium | Defer (documented plan above) |
| 2 | `app/betterkb-mobile/json/{writer,state,layout,themes}.blood` manual JSON builder/quoting and UTF-16 prefix delta | `std.json.Writer`, `std.json.put_str`/`push_str`, `std.json.encode` + `@derive(std.Json)`, `std.text.utf16_count` | Full JSON escaping/writer is duplicated by hand. Our payloads are dynamic read-only snapshots with fixed field order and byte-prefix deltas, not simple structs. | Replace `JsonWriter`/`json_quote` internals with `std.json.Writer` or `std.json.push_str` while preserving field order; use `std.text.utf16_count` after char-boundary slice. Add golden JSON tests. | High / 1-2 days / medium (wire format + fast delta tests) | Defer to focused PR |
| 3 | `pkg/kb/dictionary/transfer.blood` custom `json_escape` + hand-rolled `parse_json_array` | `std.json.Doc`/`Value`/`Cursor`, `std.json.Writer`, `std.json.decode`, `std.json.Bad` | Manual parser handles only simple arrays, does not support full JSON escapes/unicode/ordering and finds `]` naively. Upstream parser fully covers import and writer covers export. | Migrate importer to `std.json.Doc`/`Value` (validate format/version/arrays) and exporter to `std.json.Writer`; preserve field names/version and error-as-zero behavior. | Medium-high / 0.5-1 day / low-medium (input compatibility tests) | Defer, next batch |
| 4 | `pkg/kb/corpus_prep/corpus_prep.blood` custom `json_quote`/`json_u64_or_null` metadata writer | `std.json.Writer` or `std.json.put_str` | Small manual JSON emission; upstream writer removes escaping duplication. | Use `std.json` helpers or `Writer`; keep field order and null semantics; tests assert substrings only. | Low / <0.5 day / low | Defer |
| 5 | `pkg/kb/eval/unified_scorecard.blood` custom `json_escape` report JSON | `std.json.Writer` or `std.json.encode` on a report type | Local escaping duplicated for a flat report. | Build report with `std.json.Writer` or typed encode; keep schema string/field names. | Low / <0.5 day / low | Defer |
| 6 | `pkg/kb/text/text.blood` manual UTF-8 counting/slicing and custom `lower_cp`/`upper_cp`/letter classifiers | `std.text.char_count`, `utf16_count`, `decode_char`, `chars`, `char_indices`, `lower`/`upper`, `lower_char`/`upper_char`; `std.unicode` grapheme/width/`is_alphabetic`/`is_whitespace` | Foundational UTF-8 and case mapping overlap. Upstream uses full simple Unicode data and SIMD; our classifiers are intentionally range-based for keyboard wildcard scripts. Differences (`std.text.upper("ß")` stays `ß`, our `upper_cp` maps to `ẞ`; `std.text.is_alphabetic` vs our ranges) must be settled by golden tests. | Keep domain helpers (`RU_ALPHABET`, `ru_index`, yo folding, word/separator rules); replace `char_count`, `lower`/`upper`, `prev_boundary`/`char_slice` internals with `std.text` after behavior-diff tests; keep wrappers to avoid call-site churn. | Medium / 1-2 days / medium | Defer |
| 7 | `app/betterkb-mobile/json/state.blood` `common_prefix_bytes`/`utf16_len_prefix` | `std.text.utf16_count(s, max)`, `std.text.is_char_boundary`/`floor_char_boundary` | Counting UTF-16 units is provided; prefix boundary logic is app-specific delta protocol. Current code already snaps to a UTF-8 boundary. | Keep delta protocol; replace counting helper with `std.text.utf16_count(s[0..boundary])` if it stays allocation-free/perf-clean. | Low / <0.5 day / low | Defer |
| 8 | `pkg/kb/swipe/geometry.blood` manual `utf8_decode_at`/`utf8_decode_before` | `std.text.decode_char`, `char_indices`, `floor_char_boundary`, `std.bytes.utf8_step` | Manual decoder overlaps upstream scalar decoding; hot paths call it many times. | Replace with `std.text.decode_char`/`floor_char_boundary` in a microbenchmarked change; keep shared-prefix byte scan if faster. | Low-medium / 0.5 day / low-medium (hot path) | Defer |
| 9 | `pkg/kb/context_lm/format.blood` custom IEEE CRC-32 nibble table `crc32` | `std.hash.crc32(bytes)` (`std/hash_fast.blood`) | Exact same polynomial and init/final XOR; upstream is SIMD/table optimized. | Replace custom function with `std.hash.crc32`; verify fixed test vector and model header check. | Low / minutes / very low | Defer (trivial follow-up) |
| 10 | `pkg/kb/context_lm/tokenize.blood`, `nextword/nextword.blood`, `dictionary/word_index.blood` manual FNV-1a loops + `std.hash.mix64` | `std.hash.fnv1a`, `std.hash.fnv1a_from`, `std.hash.Fnv64` | Same 64-bit FNV-1a offset/prime for `sentence_hash`, nextword hash, and word index hash; upstream streams over `[u8]`. Morphology `word_hash32` is FNV-1 (not 1a), so not `fnv1a32`. | Use `std.hash.fnv1a`/`Fnv64` streaming for the three FNV-1a sites after asserting identical hashes; keep morphology FNV-1 or document it. | Low / <0.5 day / low (persisted format hashes must stay stable) | Defer |
| 11 | `pkg/kb/assets/jet.blood`, `morphology/morphology.blood`, `nextword/en_next.blood` manual `le16`/`le32`/`le64` byte assembly | `std.bytes.load_u16_le/load_u32_le/load_u64_le` and `store_*` | Duplicate little-endian helpers; upstream primitives are bounds-checked intrinsics. | Replace helpers with `std.bytes.load_*`/`store_*`; keep parser bounds checks and existing error behavior. | Low / <0.5 day / low | Defer |
| 12 | `pkg/kb/context_lm/format.blood` custom LEB128 `push_varint`/`read_varint` | `pkg/proto` internal varint, `pkg/quic` RFC 9000 varint | Not compatible: BKLM uses canonical LEB128 for a frozen binary format; QUIC varint is 62-bit width-tagged, proto encoder is package-internal. | Keep custom; keep canonical/truncation tests. | No-op / n/a / n/a | Keep |
| 13 | `pkg/kb/config/persist.blood` custom tab/backslash line persistence format | `pkg/config` (`.env`/TOML snapshots), `pkg/toml`, `std.json` | No drop-in upstream serializer for the existing versioned state file and line tags; pkg/config targets app configuration files, not per-feature state graphs. | Keep for backward compatibility. If a new state format is introduced, use `std.json.Writer`/`Doc` with a version field and migration reader. | No-op now / new format 1-2 days / medium | Keep |
| 14 | `pkg/kb/assets/languages.blood`, `text/accents.blood`, `morphology/morphology.blood`, `config/themes.blood`, `extensions.blood` custom TSV/line parsers | `pkg/csv`, `pkg/config`, `pkg/json`/`std.json` | Files are small TSV/key-value assets with historical row-quirk tolerance; `pkg/csv` changes quoting/error semantics and adds dependency for little gain. | Keep lightweight parsers; use `std.json` only where the asset is actually JSON. | Low / no-op / low | Keep |
| 15 | `pkg/kb/assets/jet.blood` custom `.jet` container parser | `pkg/zip`/`pkg/tar` do not match the format | Legacy binary container with custom TOC/alignment; not ZIP/tar. | Keep custom; isolate format parsing and bounds tests as already done. | No-op / n/a / n/a | Keep |
| 16 | `pkg/kb/assets/fonts.blood` font registry + 4-byte SFNT magic check | `pkg/text/font` `Face.from_bytes`, `Store`, metrics/cmap/outline parser | Upstream parses TrueType/OpenType far beyond our magic check; our keyboard renders via the platform UI and only verifies bundled asset magic/sizes. | Keep registry; if we need font validation/coverage/metrics in Blood, use `pkg/text/font` instead of extending manual parsing. | Low / when needed / low | Keep / future |
| 17 | `pkg/kb/emoji/ml_net.blood`, `ml_data.blood` custom ML inference and `.cereal` binary reader | No upstream ML runtime/format package | No equivalent in Blood stdlib/packages. | Keep custom; bounded memory tests are the guard. | No-op / n/a / n/a | Keep |
| 18 | `pkg/kb/dictionary/**`, `nextword/**`, `swipe/**`, `accent`/morphology logic, `layout/**`, `keyboard/**` | No direct upstream package; `pkg/trie`/`pkg/cache` are generic structures | Domain algorithms, scoring, compact models, and candidate ranking require keyboard-specific weights, aging, undo/redo, and memory budgets. | Keep custom; use std containers/algorithms only where they remove code without changing behavior. | No-op / n/a / n/a | Keep |
| 19 | `pkg/kb/keyboard/fuzzy_prefix*.blood`, `dictionary_suggest.blood` edit-distance/prefix ranking | `pkg/fuzzy` (Smith-Waterman picker matcher), `pkg/regex`, `pkg/diff` | `pkg/fuzzy` optimizes interactive picker ranking, not Damerau-Levenshtein autocorrect costs/proximity/dictionary weights. | Keep custom; optionally benchmark `pkg/fuzzy` for non-keyboard search UI later. | Low / no-op / n/a | Keep |
| 20 | `app/betterkb/main.blood` / `cli/**` manual arg parsing and help dispatch | `std.cli` specs/help/completion | Our CLI has custom dynamic commands and existing exact stdout/exit contracts; `std.cli` would be a broader rewrite with little functional gain. | Keep custom; consider `std.cli` only for new completion/help features. | Low / 1+ day / medium | Defer/no-op |
| 21 | `app/betterkb/cli/runtime.blood`, `ffi/io.blood`, `eval/timing.blood`, `corpus_prep/corpus_prep.blood` env/path/stdio/clock/SHA-256 helpers | `std.sys.Env`, `std.sys.Stdio`, `std.sys.Fs`, `std.path.join`, `std.perf.now_ns`, `std.time.Timer`, `std.crypto.Sha256`, `std.enc.hex_32` | Already using the upstream facilities; no custom crypto/process/clock reimplementation found. `join_from` is domain arg joining, `write_out` is a C ABI buffer copy, `utf8_arg` already uses `std.text.from_utf8_slice`. | Keep; no migration needed. | No-op / n/a / n/a | Keep |
| 22 | `pkg/kb/eval/timing.blood` load timing | `std.perf.now_ns` (already used), `std.time.Timer` | No custom clock wheel; `std.perf` is the measurement primitive used by existing benchmarks. | Keep. | No-op / n/a / n/a | Keep |
| 23 | `pkg/kb/config/privacy.blood`, `settings.blood`, `extensions.blood`, `launcher.blood`, `themes.blood` | `pkg/config` (dotenv/TOML), `std.url` | These are domain policy/state structures and legacy asset parsers; no URL parser wheel found. | Keep. | No-op / n/a / n/a | Keep |

### Summary of confirmed wheel overlaps

1. **JSON** is the largest duplicated wheel: five custom writers/escapers and
   one fragile hand parser (`mobile/json/*`, `dictionary/transfer.blood`,
   `corpus_prep.blood`, `eval/unified_scorecard.blood`). `std.json` fully
   covers parsing, validation, escaping, writer state, and typed encoding.
2. **Text/UTF-8/case** duplicates `std.text` and `std.unicode` in
   `pkg/kb/text/text.blood`, `swipe/geometry.blood`, and
   `mobile/json/state.blood`; keep keyboard-specific classifiers, migrate
   foundational primitives after golden comparison.
3. **Hashing/bytes** duplicates `std.hash.crc32`, `std.hash.fnv1a`, and
   `std.bytes.load_*` in `context_lm`, `nextword`, `dictionary`, `morphology`,
   and `assets/jet`. LEB128 varint has no compatible upstream replacement and
   stays custom.
4. **Logging/metrics** partially duplicates `std.Log`, `std.Log.Sim`,
   `pkg/log`, and `pkg/metrics`, but the custom bounded ring, key=value wire,
   Android drain ABI, release gate, and snapshot format are product
   requirements; keep the facade and use an adapter/`Log.Sim` opportunistically.
5. **No wheel found** for: state persistence line format, TSV asset readers,
   `.jet` container, font magic check (use `pkg/text/font` if it grows), ML
   inference, dictionary/nextword/swipe/morphology/layout engines, or CLI
   dispatch. `std.crypto.Sha256`, `std.enc`, `std.path`, `std.sys`, and
   `std.perf` are already used where present.

## 7. Prioritized follow-up tasks

1. **P0 (verify this PR in CI):** run `check` (includes `blood check`,
   `blood test`, `blood lint`), `android`, and `gate` with the pinned
   `0.0.30` setup-blood action; fix only minimal compile compatibility if the
   new ownership/toolchain rules expose an error.
2. **P1 (small, high confidence):** replace `pkg/kb/dictionary/transfer.blood`
   hand JSON parser/exporter with `std.json` (`Doc`/`Value` + `Writer`), add
   malformed/unicode-escape/round-trip tests, keep the existing format/version
   contract and invalid-input-as-zero behavior.
3. **P1 (logging follow-up):** add a `pkg/kb/logging` adapter implementing
   `std.Log` over the existing ring/metrics formatter; add `std.Log.Sim`
   tests for spans/fields/failure status; keep `bkb_*` wire/ABI unchanged.
4. **P2 (JSON mobile):** replace `JsonWriter`/`json_quote` internals with
   `std.json.Writer`/`std.json.push_str` and `std.text.utf16_count`, guarded by
   JSON golden tests and Android delta tests; preserve field ordering and
   fast-delta protocol.
5. **P2 (text primitives):** migrate `kb.text.char_count`, `lower`/`upper`,
   `prev_boundary`, and slices to `std.text` after adding behavior-diff tests
   (especially `ß`/Greek/Cyrillic extensions and keyboard separators); keep
   RU/EN alphabet helpers and wildcard classifiers.
6. **P3 (trivial cleanups):** use `std.hash.crc32` in
   `context_lm/format.blood`; use `std.hash.fnv1a`/`Fnv64` for identical
   FNV-1a sites; use `std.bytes.load_*` in `assets/jet.blood`,
   `morphology.blood`, and `nextword/en_next.blood`; use `std.json` helpers in
   `corpus_prep.blood` and `eval/unified_scorecard.blood`.
7. **P3 (optional/revisit):** evaluate `pkg/log.File`/`Ring` or `pkg/metrics`
   only if JSONL logging or Prometheus/OTLP export becomes a product
   requirement; evaluate Android `--emit staticlib` and `Ffi.links` for
   mobile packaging after a benchmark/size measurement; use `pkg/text/font`
   if font metric/coverage validation moves into Blood.

## 8. Verification notes

Local verification was intentionally not run (owner rule: CI only). The PR CI
run with the updated setup-blood action is the evidence for toolchain install
and `check`/`android`/`gate`. The upstream version/tag/SHA checks above were
read-only inspections of the cloned upstream repository and GitHub release
metadata; no Blood binary was installed or executed locally.
