# Decision 0001: dictionary pack mapping and ownership

Status: accepted, mapping deferred

Date: 2027-01-02

Scope: `pkg/kb/dictionary`, `pkg/kb/keyboard`, `app/betterkb-mobile`, the
Android data staging layer, and the lifecycle exported by `bkb_*`.

## Context

BKD1 and BKD2 dictionary packs are immutable flat images. They contain a
72-byte header, 19 directory entries with section offsets and lengths, and
payload sections formatted as little-endian bytes with no pointers. The header
and payload carry CRC-32C checksums, and the loader validates bounds, flags,
encodings, section layout, and both checksums before exposing a packed
dictionary. The format is therefore already suitable for a read-only byte
mapping without layout changes. See `docs/dictionary-pack-format.md` and
`pkg/kb/dictionary/pack_format.blood`.

The current loader does not map the file. `load_pack_file_checked` in
`pkg/kb/dictionary/pack_load.blood` reads the whole file through
`std.sys.Fs.read` into a `Vec<u8>`, then `pack_load_from_buffer` takes ownership
of that vector and sets `packed=true`, `pack_mapped=false`, and
`pack_bytes=file_len`. `load_pack_bytes_checked` accepts caller-owned bytes and
uses the same path. On failure the loader calls `pack_cleanup` through
`pack_fail`, returns a stable `PackLoad.status`, and the keyboard loader falls
back to the sibling text dictionary.

Packed dictionaries are shared across many accesses during suggestions,
fuzzy matching, swipe matching, and spatial lookups. Those paths call
accessors that return borrowed `[u8]` slices into pack storage. The `Dict`
value also owns a small mutable heap overlay for user words, spellings,
overridden counts, and user-only index buckets. Language switches and memory
trimming replace or release a dictionary, and Android tears down both
languages when the keyboard service closes the native engine.

This decision fixes the ownership boundary and records why an owned snapshot
is required with the pinned Blood version. It also defines the conditions under
which mapping may be introduced later.

## Decision

1. Keep the owned immutable pack buffer in the loader for now. A loaded pack
   has `packed=true`, `pack_mapped=false`, `mapped_bytes=0`, and its file bytes
   are counted in `pack_bytes` and in heap `total_bytes`. The loader must not
   return a pack to hot paths before validation completes.
2. A future mapped mode may replace the owned buffer only after all of these
   conditions hold:
   - Blood exposes a safe read-only mapping handle that can live inside the
     non-linear shared `Dict`, or the project explicitly accepts a linear
     ownership redesign of `Dict`, `Keyboard`, and the `Engine` C ABI.
     The handle must provide bounds-checked scalar or copy-out reads, length,
     and an explicit close operation. It must not expose a raw slice of mapped
     memory to application code.
   - The accessor contract is migrated so mapped bytes never escape as a
     borrowed `[u8]` outside the owning dictionary borrow.
   - Android staging guarantees that the destination file is immutable while
     it is mapped, including the non-atomic fallback in `moveReplace`.
   - CI-managed unit tests and Android benchmark workflows show that mapping
     improves the target memory or load measurements without regressing the
     interaction paths listed in `docs/benchmarks.md`.
3. If a future mapping attempt fails, the loader falls back to the owned
   snapshot path and then to the text fallback. A successful map is published
   only after full pack validation.
4. `mapped=true` means that the mapping path was selected. It does not prove
   that the operating system supplied file-backed pages. In pinned Blood
   v0.0.30, `std.ReadMap` has no public `is_mapped` query, and virtual `Fs`
   layers may return an owned snapshot. Logs and reports must keep that
   distinction explicit.

## Ownership model

`Dict` is the single owner of both the immutable base pack image and the
mutable overlay. There is no process-wide dictionary cache and no shared
reference-counted pack owner.

- The base pack image is immutable after successful validation. `pack_buffer`
  owns the bytes in the current implementation. No entry accessor mutates pack
  bytes or appends into that buffer.
- The overlay lives on the heap in `Dict` vectors and maps: user entries,
  `text_bytes`, codes, masks, user-frequency data, `user_ids`, `spellings`,
  `user_base`, overrides, and user index buckets. `add_user_word`,
  `remove_user_word`, and learning paths mutate only this overlay.
- Base entry ids remain stable for the lifetime of a loaded pack. Overlay
  entries are appended after the base entries. `append_user_entries` in
  `pkg/kb/keyboard/loading.blood` copies user words and spellings into the
  replacement dictionary before the old dictionary is released.
- `pack_cleanup(mut d)` releases the base image and clears the packed fields.
  It is the explicit release point for an owned or mapped base image. The
  current owned implementation replaces `pack_buffer` with an empty vector.

The following table fixes the release path for the current implementation and
for a future mapped owner. `Dict` remains the only owner in every row.

| Event | What happens to the base image | What happens to user overlay |
|---|---|---|
| Initial pack load | Loader allocates or maps the base image, validates it, then moves it into the new `Dict`. Failure calls `pack_cleanup` or closes the partial mapping before returning an error. | None until loaded; persisted or in-memory words are added after load. |
| Replacement or `ensure_dict` | New dictionary is loaded first. Old dictionary calls `pack_cleanup` after its user entries are copied into the new one. | Copied with `append_user_entries`; base ids from the new pack stay unchanged. |
| Language switch | Target language is loaded before switching. `release_language` releases the old language through `unload_dict` and `pack_cleanup`; the active target base stays resident. | Copied into a placeholder dictionary before the old base is released. |
| `trim_lazy_resources` | Only the inactive language is released. The active language base stays loaded. | Active and inactive user entries remain available; inactive overlay is retained in its placeholder. |
| `bkb_close` | `box_drop<Engine>` destroys the boxed engine. A future mapped owner must explicitly close and release both language mappings on this path. | Destroyed with the engine. |
| Process death | Operating system reclaims file mappings and heap allocations. | Persisted state is the only surviving copy. |

A future mapping owner must close or unmap exactly once on every release path:
successful replacement, failed validation, `pack_cleanup`, inactive-language
trim, language switch, and `bkb_close`. Callers never own or close the base
image through borrowed accessors. An owned `str` returned from text accessors
and any bytes written into a caller buffer are owned by the caller.

## Accessor contract

The current accessor boundary separates borrowed bytes, copied text, caller
buffers, and scalar reads.

| Category | Accessors | Ownership and validity |
|---|---|---|
| Borrowed storage slice | `Dict.pack_section_bytes`, `Dict.pack_entry_word_bytes`, `Dict.entry_bytes`, `Dict.entry_codes_u8` | Returns `[u8]` borrowed from pack storage or the overlay. Valid only during the borrow of that `Dict`. The caller must not store it in `Dict`, `Keyboard`, `Engine`, a long-lived cache, or a closure that escapes the call, and must not pass it across the C ABI. It does not survive replacement, language switch, trim, `pack_cleanup`, or close. |
| Owned text copy | `Dict.pack_entry_word_text`, `Dict.entry_text` | Validates UTF-8 and returns an owned `str` copy through `std.text.from_utf8_slice` and `std.bytes.to_str`. This is a copy, not a slice of pack memory. The caller owns it and it remains valid after cleanup or switch. Empty or invalid text yields the existing empty-string fallback. |
| Caller-buffer copy | `Dict.fill_entry_codes_u8`, loader-internal `pack_copy_at` | Copies requested bytes into a caller-provided buffer and returns a count or status. No pointer into pack storage is retained after the call. |
| Scalar read | Frequency, weight, mask, hash, length, eligibility, and other scalar getters | Returns a value by value. Safe to keep after the call because no storage reference is returned. |

The boundary rules are:

- Pack validation and recoverable errors belong to the load boundary. The
  loader returns `PackLoad.status` with stable reasons (`loaded`, `missing`,
  `io`, `bounds`, `bad_magic`, `unsupported_version`, `unsupported_flags`,
  `bad_header_checksum`, `bad_checksum`, `unsupported_language`,
  `unsupported_alphabet`, or `malformed`), and a failed load exposes no `Dict`.
  Keyboard loading then tries the text dictionary.
- Once a pack is validated, hot accessors are infallible. They perform
  bounds checks and return an empty slice, zero, or empty string for a missing
  section or an out-of-range read as defined by each accessor. The entry-id
  precondition is `id < entries_len()`; callers establish it from the pack
  header or dictionary count before reading a specific entry.
- A local hot loop may cache a borrowed pack slice during one read-only scan,
  for example the scan helpers in `dictionary_suggest.blood`, `swipe/shape.blood`,
  `swipe/matcher.blood`, `keyboard/spatial.blood`, and `keyboard/fuzzy_prefix.blood`.
  That cache must remain inside the call and must not outlive a dictionary
  replacement, cleanup, language switch, trim, or close.
- In mapped mode, no public accessor may return a raw slice from mapped pages.
  `std.ReadMap.view_of` is therefore not a usable backing for the public
  accessor contract. Mapped reads must use the safe handle's bounds-checked
  scalar and copy-into-caller-buffer operations, or a scoped borrow that the
  type system prevents from escaping. The exact accessor signatures must be
  fixed before mapping is enabled.

This contract also corrects the earlier wording in
`docs/dictionary-pack-format.md` and `docs/memory-architecture.md` that
described `entry_text` as lending pack storage. `entry_text` returns an owned
copy; only the `[u8]` accessors borrow storage.

## Memory accounting contract

`DictMemory` already has mapping-aware fields, but the current owned mode hides
an important formula that must be fixed before mapping can be enabled:

- `total_bytes` is the retained heap estimate. In the current owned mode it
  includes the pack bytes because `pack_buffer` is a heap allocation.
- `mapped_bytes` is the logical length of mapped pack bytes. It is `0` now.
- `pack_bytes` is the pack file length when packed, whether the backing is
  owned or mapped.
- The dictionary footprint is `total_bytes + mapped_bytes`.
- Current owned invariant: `packed=true`, `mapped_bytes=0`, `total_bytes`
  includes `pack_bytes`, and `KeyboardMemory.dict_bytes` equals the sum of
  `DictMemory.total_bytes`. The logged value
  `dict_heap_bytes = dict_bytes - dict_mapped_bytes` therefore equals
  `dict_bytes`.
- Future mapped invariant: `DictMemory.total_bytes` excludes mapped bytes,
  `mapped_bytes=pack_bytes` for a mapped pack, and `dict_bytes` in
  `KeyboardMemory` must be changed to sum `total_bytes + mapped_bytes` so it
  remains the dictionary footprint. Then `dict_heap_bytes = dict_bytes -
  dict_mapped_bytes` remains valid and equals the sum of heap `total_bytes`.
  If the implementation keeps `dict_bytes` heap-only instead, it must remove
  the subtraction and add a separate footprint field. Either way, the report
  must not subtract `mapped_bytes` twice.
- `dictionary.retained_bytes` and the `dict_bytes` logs must use the same
  footprint definition as the report. `dictionary.mapped_bytes` remains the
  mapped share. `mapped_bytes` is a logical mapping length, not resident set
  size or PSS.

## Pinned Blood v0.0.30 capabilities

The following claims were checked against the pinned Blood `v0.0.30` source at
tag commit `c28f09053cb2fdabfd3bd6ee6aa8222ad3614309`.

| API or type | Public contract at v0.0.30 | Consequence for betterkb |
|---|---|---|
| `std.sys.Fs.mmap_ro_os`, `std.sys.Fs.mmap_ro_fd` (`std/sys/fs.blood`) | Return a linear `std.ReadMap`. `SystemFs` delegates to `std.os.mmap_ro_bytes` and `std.os.mmap_ro_fd_range`. Virtual `Fs` layers may return an owned snapshot. | Mapping exists, but every result is a linear handle. `std.ReadMap` has no public `is_mapped` query. |
| `std.ReadMap` (`std/mem/mmap_table.blood`) | `pub linear struct`. Methods include `len`, `view_of`, `byte`, `read_slice`, `read_into`, `read_le`, `advise`, and `close(move m)`. `view_of` returns a raw `[u8]` slice from mapped pages; the slice has no generation check of its own. The handle must be consumed by `close`. | A linear handle cannot be stored in the current non-linear `Dict`. `view_of` would give hot loops raw mapped slices, which violates the accessor contract. |
| `std.MmapTableBacking` (`std/mem/mmap_table.blood`) | Non-linear `enum` with `Mapped { rv: std.rt.ReadView }` and `Mem { bytes }`. The only public operation is `from_map(move m)`. It exposes no public `len`, read, slice, or `close` operation. | It can consume a linear map into a non-linear value, but callers cannot read the pack through it or deterministically close it. It is not a usable pack backing. |
| `std.rt.ReadView` (`std/rt/libc.blood`) | Hidden `std.rt` `@derive(Copy)` handle with generation-tagged slots, per-read pin/unpin, `len`, `byte`, `read_le`, `read_into`, and `close`. It traps `use_after_free` after close; a second or aliased close fails `EINVAL`. Reads copy into caller buffers or return scalars and never expose a slice. Slot table constants are `RV_MAX_SLOTS=65536` and `RV_TABLE_BYTES=2097152`. | This has the non-linear lifetime shape the engine wants, but it is sealed outside `std` and `compiler`, hidden from `std.sig`, and not callable from application packages. The engine must not access `std.rt` directly. |
| `std.MmapTable` (`std/mem/mmap_table.blood`) | Linear specialized BMTB table with 32-byte keys, fanout, and its own validation. `open_map` parses only that format; `close` consumes the table. | Not applicable to BKD1 or BKD2 and does not provide arbitrary byte-range reads. |
| `std.SharedReadMap` (`std/sys/shared_map.blood`) and `Fs.mmap_shm_ro_fd` | Linear public handle (`PROT_READ | MAP_SHARED` on `SystemFs`, snapshot on virtual `Fs`) with `is_live`, `len`, bounds-checked atomic `load_u32_le`, `load_u64_le`, `copy_out`, and `close`. It never exposes a plain slice. It is intended for shared-memory files that another process may modify concurrently. | Its read API matches part of the desired safe handle, but it is linear as well, opens only from a descriptor, and uses `MAP_SHARED` live-mapping semantics intended for files another process may modify. It is not a drop-in immutable pack mapping. |
| Linear aggregate rule (`compiler/own/strict_tests.blood`) | A plain struct containing a linear field is linear by its parts. | Adding a linear mapping handle to `Dict` makes `Dict`, `Keyboard`, and `Engine` linear. `bkb_open` uses `std.hot.box_new_shared<Engine>` and `bkb_close` uses `std.hot.box_drop<Engine>`. `box_new_shared` has no `?Discard` non-trapping path, and `pack_cleanup(mut d)` takes a mutable borrow rather than consuming a linear owner. The C ABI lifecycle and cleanup signatures would need a dedicated redesign. |

`std.SharedReadMap` shows that Blood already has a safe scalar and copy-only
read handle with explicit close. The current blocker is its linear ownership
shape and shared-file semantics, not the absence of every safe read API.

## Why the loader keeps an owned snapshot

The owned snapshot is required by the current contracts, not by the parser. It
is the only backing that satisfies them without a larger ownership and
accessor change:

- The public hot accessors return borrowed `[u8]` slices and `entry_bytes`
  indexes both the pack buffer and heap overlay. `std.ReadMap` is linear,
  `std.MmapTableBacking` is not publicly usable, and `std.rt.ReadView` is
  sealed. No public non-linear handle can own a mapping inside `Dict`.
- `Dict` is shared through `Keyboard` and a boxed `Engine`. Making those
  aggregates linear would ripple through the `bkb_*` C ABI, the boxed handle
  lifecycle, language switching, trimming, and every function that currently
  takes `mut` references to the dictionary.
- Raw slices from `ReadMap.view_of` would let mapped bytes escape the owner.
  A future safe handle must copy into caller buffers or offer scalar reads,
  and the hot path accessors must be changed before a mapping can back them.
- Android `EngineData` replaces staged files with `moveReplace`, which prefers
  atomic move but has a non-atomic `Files.move` fallback. A mapping must not
  coexist with in-place truncation or replacement. The current owned snapshot
  keeps the staging and engine lifetimes independent.
- The format does not need to change for mapping. Keeping the owned buffer now
  preserves BKD1 and BKD2 compatibility and leaves mapping as an isolated
  backing change.

## Android trim and lifecycle contract

Android startup and language changes stage data before the engine opens or
switches. `EngineData.ensureForStartup` runs before `Engine` construction, and
`Engine.setLanguage` and `Engine.toggleLanguage` call `ensureLanguageData`,
which calls `EngineData.ensureForLanguage`, before invoking the native switch.
`EngineData.copyVerified` writes a temporary file, verifies length and
SHA-256, then calls `moveReplace`. `moveReplace` tries `Files.move` with
`ATOMIC_MOVE` and falls back to a normal replace on failure.

A future mapping implementation must honor these platform rules:

- Map only a verified regular file in the private staged data directory, after
  staging has completed. Do not map a compressed APK asset, a temporary copy,
  or a caller-supplied arbitrary path.
- Once mapped, the staged file must not be truncated, rewritten in place, or
  modified. Atomic rename publishes a new inode and is preferable because a
  live mapping keeps the old inode; a non-atomic fallback can affect the
  destination in place. If the fallback cannot be ruled out, close the existing
  mapping before replacement or keep the owned snapshot path for that staging
  mode.
- `BetterKbService.onTrimMemory` calls `Engine.trimMemory`, which reaches
  `bkb_trim_memory`, `Keyboard.trim_memory`, and `trim_lazy_resources`.
  `trim_lazy_resources` releases only the inactive language through
  `release_language` and `unload_dict`; the active dictionary remains loaded.
  A mapped owner must close the inactive language's mapping there and must
  leave the active mapping intact.
- The JNI cleanup helper calls `mallopt(M_PURGE, 0)` on Android or
  `malloc_trim(0)` on glibc. These calls purge heap allocator pages. They do
  not unmap file-backed pages. Trim or close must release a mapped pack through
  its own close path, not rely on the heap trim call.
- `bkb_close` reaches `std.hot.box_drop<Engine>`. A mapped owner must close
  both language mappings explicitly before or during engine destruction. A
  failed or duplicate close must not be hidden; the process death path is the
  operating system reclamation, not a deterministic cleanup path.
- User overlay storage stays on the heap and is copied across unload and
  replacement exactly as it is today. Mapping does not move overlays into the
  pack.

## Incremental migration plan

The current PR is documentation only. Later work should land in small units
with a CI gate after each unit.

1. Add regression tests for the current owned contract: `entry_text` and
   `pack_entry_word_text` own their copies after `pack_cleanup`; borrowed byte
   accessors match the original pack and overlay data; user entries survive
   replacement, switch, trim, and reopen; the existing corrupt, truncated,
   fallback, and memory tests remain green.
2. Tighten the accessor boundary so every cross-lifecycle or cross-FFI read
   uses an owned copy, caller buffer, or scalar. Keep borrowed byte accessors
   local to one dictionary borrow and one read-only scan. This step does not
   change the owned backing.
3. Make Android staging immutability explicit in code and tests. Verify that
   the mapping target is the verified private staged file, add a test for the
   atomic and non-atomic `moveReplace` paths, and disable mapping on any path
   where a live destination could be replaced non-atomically.
4. Resolve the pinned Blood prerequisite. Either upgrade to a Blood release
   with a documented public safe non-linear read-only handle (length, bounds
   checked scalar or copy reads, explicit close, no raw slice escape) or
   approve a linear `Dict`/`Keyboard`/`Engine` redesign and define every C ABI
   ownership transition. Do not vendor or patch `std.rt`.
5. Introduce a private pack-backing abstraction with `Owned(Vec<u8>)` and a
   mapped handle behind the same accessor boundary. Keep the default owned.
   Map only a validated private file. On map failure, fall back to the owned
   snapshot and then to text. Ensure validation failure closes the mapping.
6. Connect the Android lifecycle: map only after staging, close the inactive
   mapping on trim and language switch, and close both mappings on
   `bkb_close`. Exercise active, inactive, and closing states in Android tests
   and the manual device workflow.
7. Enable mapping behind a default-off switch, run the CI unit tests and
   Android benchmark workflows, and compare mock interaction latency, startup
   load time, heap bytes, RSS, and PSS. Enable it by default only if the
   measurements show a benefit. Otherwise keep the owned snapshot and remove
   dead mapping code.

## Required tests and invariants

Future mapping work must keep the following tests and invariants in the CI
gates:

- Existing `pkg/kb/dictionary/pack_tests.blood` coverage for BKD1/BKD2 parity,
  every-entry access, suggestions, corrupt and truncated files, checksum
  statuses, text fallback, overlay survival, compressed code decoding, and
  `mapped_bytes==0` in the owned mode.
- Every release path closes a mapped owner exactly once: validation failure,
  replacement, `pack_cleanup`, inactive-language trim, language switch, and
  `bkb_close`. Active-language trim leaves its mapping open. A second close or
  a use after close must be rejected by the handle contract and must not be
  produced by engine code.
- User words, spelling updates, overrides, and frequency changes survive pack
  replacement, text fallback, language switch, trim, and reopen. Base pack
  bytes remain byte-for-byte immutable.
- Owned text results remain readable after the source dictionary is cleaned
  up, proving that `entry_text` and `pack_entry_word_text` do not retain pack
  storage. Borrowed byte accessors are never stored in `Dict`, `Keyboard`,
  `Engine`, long-lived caches, or C ABI output structures.
- Loader status and fallback sequence are covered for missing, I/O failure,
  malformed header, bad checksum, unsupported flags or version, mmap failure,
  and validation failure after a successful map. A failed mapped load leaves
  no open handle.
- A mapped load is published only after full validation. A virtual `Fs` test
  must show that `mapped=true` records the selected path and that the loader
  does not require `is_mapped` to be exposed.
- Memory invariants hold in every mode: `total_bytes` is heap only,
  `mapped_bytes` is mapped length, footprint is `total_bytes + mapped_bytes`,
  and `dict_heap_bytes + dict_mapped_bytes == dict_bytes`. The owned mode
  keeps `mapped_bytes=0`, includes `pack_bytes` in `total_bytes`, and reports
  the same `dict_bytes` as before.
- Android staging tests verify that only private staged files are mapped,
  non-atomic replacement is not performed over a live mapping, trim releases
  only the inactive dictionary, and close releases both dictionaries.
- New log assertions cover the mapping fields and the release fields. Release
  builds stay silent unless the event is a real user-facing error.

## Future observability fields

The following fields should be added when mapping work starts. Keep existing
field names and their current meaning where possible.

- `src=dictionary ev=dict.pack.load`: keep `mapped`, `bytes`, `read_us`,
  `validate_us`, `crc_us`, encodings, and section sizes. Add `backing` with
  value `owned` or `mapped`, `map_attempted`, `map_ok`, `map_fail_reason` with
  a stable reason code, `map_us`, and `mapped_bytes`. `mapped` must remain the
  boolean view of `backing=mapped`.
- `src=dictionary ev=dict.pack.fallback`: add `stage` (`open`, `map`,
  `validate`, or `text`), `backing`, and `map_fail_reason` next to the existing
  `reason` and `result`, so a reader can distinguish a missing pack from a
  failed map or a bad checksum without guessing.
- `src=memory ev=engine.memory`: keep `dict_bytes`, `dict_heap_bytes`,
  `dict_mapped_bytes`, and `dict_pack_bytes`. Define `dict_bytes` as the
  footprint and assert `dict_heap_bytes + dict_mapped_bytes == dict_bytes`.
  Add bounded per-language backing flags `ru_dict_backing` and
  `en_dict_backing` with values `none`, `owned`, or `mapped`.
- `src=memory ev=language.unload` and trim events: add `dict_mapped_bytes` and
  `dict_backing` for the released language, plus `unmap_ok` and a stable
  `unmap_fail_reason` when close fails. These fields are debug-only and must
  have bounded values.
- Metrics: keep `dictionary.mapped_bytes`. Define
  `dictionary.retained_bytes` as the footprint matching `dict_bytes` (it equals
  heap retained bytes in owned mode). If the metric definition changes, update
  `docs/memory-architecture.md` in the same change.

## Non-goals

- No BKD1 or BKD2 layout, section, flag, version, checksum, or generator
  changes.
- No runtime behavior change in this documentation PR.
- No streaming, partial load, lazy section decoding, or demand paging of pack
  sections. The loader validates the whole image before exposure.
- No writable maps, no shared write mappings, and no moving the user overlay
  into the pack.
- No raw pointer or unsafe wrapper, no exposing `std.rt`, and no vendoring or
  patching Blood.
- No mapping of Android APK assets or temporary files.
- No default mapping without the safe ownership and accessor contract, Android
  immutability guarantee, and CI-controlled benchmark evidence.
- No claimed memory savings until the benchmark workflows measure them.

## Open questions and risks

- Which future Blood API will provide the safe non-linear handle? The answer
  can change on a point release, so this decision must be rechecked against
  the pinned tag during every Blood upgrade. The alternative is an explicit
  linear ownership redesign with a clear C ABI lifecycle.
- `std.ReadMap.view_of` returns a raw slice from mapped pages. A future
  accessor must not expose it or store it outside the owner. If any hot path
  cannot meet its performance target through copy or scalar reads, the design
  must choose between a slower safe path and a narrow scoped borrow that the
  compiler can prove does not escape.
- Mapped file truncation or external modification can raise `SIGBUS` or
  return changed bytes. The checksum runs at load time; it cannot protect
  against later writes. Private staging and immutable replacement are required
  invariants, not optional optimizations.
- Full CRC validation touches every payload byte. Mapping may not lower
  startup time or RSS enough to offset page faults, mapping setup, and any
  copy-out cost. Only CI-managed measurements can settle this.
- `mapped_bytes` is logical mapping length, not resident or proportional set
  size. Android page cache, zram, and process reclamation can make reported
  RSS or PSS differ from the sum of mapped lengths.
- A close operation can fail or be called after the slot generation changed.
  The current `pack_cleanup` returns no error. The migration must define
  structured logging and error behavior for cleanup without double close,
  and tests must prove that failed validation does not leak a handle.
- The mapping threshold and whether both languages should be mapped at once
  remain open. The current trim policy keeps the active language and releases
  the inactive one; benchmarks should decide whether small packs should stay
  owned.
- `bkb_*` calls may arrive from different threads through the shared boxed
  handle. A future handle must preserve the exclusive claim behavior of the
  box and must not introduce a reference-counted or cross-thread mapping owner
  without an explicit concurrency contract.

## References

- Current ownership and accessors: `pkg/kb/dictionary/dictionary.blood`,
  `pkg/kb/dictionary/storage.blood`, `pkg/kb/dictionary/pack_view.blood`,
  `pkg/kb/dictionary/pack_load.blood`, `pkg/kb/dictionary/memory.blood`.
- Lifecycle and fallback: `pkg/kb/keyboard/loading.blood`,
  `pkg/kb/keyboard/state.blood`, `pkg/kb/keyboard/memory.blood`,
  `app/betterkb-mobile/ffi/lifecycle.blood`.
- Android staging and cleanup: `mobile/android/app/src/main/java/ru/betterkb/mobile/engine/EngineData.java`,
  `Engine.java`, `NativeEngine.java`,
  `mobile/android/app/src/main/jni/betterkb_jni.c`,
  `BetterKbService.java`.
- Format and memory docs: `docs/dictionary-pack-format.md`,
  `docs/memory-architecture.md`, `docs/blood-update.md`.
- Pinned Blood v0.0.30, tag commit
  `c28f09053cb2fdabfd3bd6ee6aa8222ad3614309`:
  `std/sys/fs.blood`, `std/mem/mmap_table.blood`, `std/rt/libc.blood`,
  `std/sys/shared_map.blood`, `std/hot.blood`, `compiler/own/strict_tests.blood`,
  `compiler/resolve/names.blood`, and `apps/bdev/skill/sig.blood`.
