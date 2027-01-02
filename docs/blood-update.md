# Blood 0.0.30 pin and stdlib migration status

Status: the workspace and CI pin Blood `0.0.30`. The standard-library
migrations below were completed after the version bump; the remaining items
are tracked follow-ups. No local compiler or test runs are used for these
checks. CI through `.github/actions/setup-blood` installs the pinned
compiler.

## 1. Upstream release

| Item | Value |
|---|---|
| Release | Blood `v0.0.30` |
| Tag commit | `c28f09053cb2fdabfd3bd6ee6aa8222ad3614309` |
| Release published | 2027-01-01 |
| Previous pin | `v0.0.28`, commit `c3b7430d145ebedb7248e0b92a86780d14c8c211` |
| Release path | `v0.0.29` feature release and `v0.0.30` point fixes |

Checks against the upstream repository at tag `v0.0.30`:

- The tag resolves to commit `c28f09053cb2fdabfd3bd6ee6aa8222ad3614309`;
  the GitHub release targets the same commit.
- Release assets exist for `linux-x86_64`, `linux-arm64`, `macos-arm64`,
  `windows-x86_64`, plus `SHA256SUMS.txt`, `UPGRADE.md`, `api-diff.txt` and
  `api-sigs.tar.gz`.
- `tools/install/install.sh` accepts `--version 0.0.30`; its SHA-256 is
  `aa370ee4ec5204e7c76273840e27af55ca55a72f8171f29de323aae0ad6a2a6e`.
  `.github/actions/setup-blood` pins that installer hash.
- `api-diff` reports 0 removed, 0 changed and 0 added APIs relative to
  `v0.0.29`.

## 2. Toolchain pin

- `.github/actions/setup-blood/action.yml` defaults to `0.0.30` and verifies
  the matching installer hash.
- `README.md`, `docs/build.md`, `docs/development.md`,
  `docs/troubleshooting.md` and `mobile/README.md` reference `0.0.30`.
- `workspace.blood` and package manifests have no `toolchain:` pin.
- `app/betterkb-mobile/package.blood` declares only
  `ffi: Ffi { symbols: ["bkb_*"] }`. It uses no link sections or prebuilt
  archives.
- The codebase uses `std.crypto.Sha256` for corpus hashing and does not use
  the upstream crypto backends or grammar packages.

## 3. Compatibility impact

### Blood 0.0.30

| Change | Impact on betterkb |
|---|---|
| Non-Windows AArch64 targets require Clang 18+ or Apple Clang 17+ | CI installs Clang on `ubuntu-24.04`; Android builds use NDK 27. |
| Stricter lent-local and inline-slot borrow rules | Static ownership rule; `blood check` in CI is the gate. |
| `pkg/grammar` tag-dispatch limits | The package is not a dependency. |
| `OLDEST_CHECKOUT_PIN` raised to `0.0.30` | No manifest pin exists; setup-blood installs `0.0.30` by default. |
| Compiler and linking fixes | No source action. |

### Blood 0.0.29

| Change | Impact on betterkb |
|---|---|
| `std.Log.Sim` and owned log record types moved to `std.log` | Adopted by `pkg/kb/logging/std_log.blood` and its tests. |
| `Ffi.links` and `Ffi.archives` musl triples | Manifests use only `Ffi.symbols`; no change. |
| `--emit staticlib` on `android-arm64` | Not used. Android builds a cdylib and links the JNI wrapper. |
| `BLOOD_ALIGNAS` C header support | No generated C headers; no change. |
| New package additions outside keyboard scope | Not dependencies. |
| Stricter impl visibility and `@sealed` | No affected syntax. |
| Per-package incremental check, test and build | Workspace has three packages; CI exercises all of them. |
| `std.hot` state ABI and cache format bumps | Transient handles are rebuilt from source; nothing persisted. |
| `std.text`, `std.hash` and `std.json` additions | Used by the migrations below. |

No automatic migration rule is required for `0.0.29` or `0.0.30`.

## 4. Completed stdlib migrations

- **Logging:** `pkg/kb/logging/std_log.blood` provides a lexical `std.Log`
  adapter over the bounded `Log` facade. It forwards enabled events, borrowed
  fields, levels, spans and span status into the existing `key=value` wire and
  metrics catalog. `Trace` folds to `Debug`; disabled logs return before
  formatting. `StdLogSink` owns the single-owner `Log` behind a mutex because
  `std.Log` is shareable, and is consumed at the call boundary. Tests use
  `provide { std.Log.Sim }`, `std.sim.Log.records/events/spans/drain`, and
  assert levels, fields, nested spans, error status and isolation. See
  [logging.md](logging.md).
- **JSON:** mobile state, layout, theme and delta serializers build output
  with `std.json.Writer`; `json_quote` delegates to `std.json.encode`.
  Dictionary export and import use `std.json.Writer` and `std.json.Doc`.
  Corpus metadata uses `std.json.encode_pretty`. The unified eval report uses
  `std.json.Writer`. Field order and existing wire contracts are preserved
  and covered by JSON round-trip and golden tests.
- **Bytes and text:** BKLM parsing uses `std.bytes.load_u16_le` and
  `std.bytes.load_u32_le`. Mobile delta uses `std.text.utf16_count`.
  UTF-8 decoding in text helpers uses `std.text.decode_char`.

## 5. Remaining upstream overlap

| Area | Current state | Recommendation |
|---|---|---|
| `pkg/kb/context_lm/format.blood` CRC-32 and LEB128 | CRC-32 already uses `std.hash.crc32` (fixed vector `"123456789" -> 0xCBF43926` in context_lm tests; pack CRCs use `std.hash.crc32c`). Canonical LEB128 encoding and strict decoding remain local. | No CRC change. `std.bind.scalars` has `varint_len`, `put_u64_varint` and `read_uleb128`, and `std.bind.pack` has canonical `u64` codecs, but `read_uleb128` accepts overlong encodings. Keep the strict local reader unless we wrap it with canonicality checks and tests. |
| FNV-1a sites | `context_lm/tokenize.blood`, `nextword/nextword.blood`, `dictionary/word_index.blood` keep explicit FNV-1a loops finalized with `std.hash.mix64`. | Optionally use `std.hash.fnv1a`/`Fnv64` after asserting identical persisted hashes. Morphology uses FNV-1, not FNV-1a. |
| Little-endian parsing | `morphology/morphology.blood` and optional next-word model adapters keep local `le32` helpers. | Replace with `std.bytes.load_u32_le` and keep bounds checks. |
| Optional historical container parser in `pkg/kb/assets/` | Custom TOC parser not covered by `pkg/zip` or `pkg/tar`. | Keep isolated; it is not part of the public data pack. |
| Persistence and TSV readers | `config/persist.blood` line format and small TSV asset readers remain custom. | Keep for compatibility; use `std.json` only for new versioned state formats. |
| `pkg/kb/text/text.blood` | Range-based case mapping and alphabet helpers remain. | Keep keyboard-specific wildcard and alphabet behavior; migrate only after behavior-diff tests. |
| CLI argument parsing | Dynamic command dispatch and exact stdout contracts. | Keep custom; consider `std.cli` only for a new completion feature. |
| Metrics | Bounded `kb.logging.Metrics` snapshot format is consumed by Android export and analyzer. | Keep; Prometheus/OpenMetrics export is not a product requirement. |

## 6. Verification

CI job `check` runs `blood check`, `blood test`, `blood lint`, JNI signature
parity, tool self-tests, morphology verification, CLI build and public asset
verification. CI job `android` builds debug and release APKs, verifies public
and license assets, runs JUnit and compiles instrumentation tests. The
`gate` job requires both to pass. The upstream pin checks above were read-only
inspections of the upstream repository and release metadata; the pinned
installer is exercised by CI. Stdlib capability claims in section 5 and the
mapping notes in [memory-architecture.md](memory-architecture.md) and
[dictionary-pack-format.md](dictionary-pack-format.md) were verified against
pinned Blood `v0.0.30` source (commit
`c28f09053cb2fdabfd3bd6ee6aa8222ad3614309`).
