# Context LM runtime

The runtime layer loads BKLM v1 or v2 files as an optional Q6 context model for
next-word suggestions. It never replaces the existing next-word models or
dictionaries. When a model is absent, malformed, checksum-bad, unsupported or
disabled by the `context_model` setting, the non-Q6 prediction path runs
unchanged.

The binary format and tokenizer contract are documented in
[context-lm-format.md](context-lm-format.md). Corpus preparation is documented
in [context-lm-data.md](context-lm-data.md).

## File locations

The runtime looks for two flat files in the active data directory:

| File | Language | Metadata requirement |
|---|---|---|
| `<data_dir>/q6_ru.bin` | Russian (`ru`) | `format=BKLM1` or `BKLM2`, `lang=ru` |
| `<data_dir>/q6_en.bin` | English (`en`) | `format=BKLM1` or `BKLM2`, `lang=en` |

The committed RU/EN files live in `data/public/q6/`; Android staging copies
them into the active data directory under the runtime names `q6_ru.bin` and
`q6_en.bin`. Both files are optional at runtime and can be installed without
rebuilding the engine. Language-specific loaders reject a file when its magic or section structure is
invalid, the CRC-32 does not match, the format version or flags are unsupported,
or the metadata language/policy fields do not match the target language. Versions
1 and 2 are accepted; their quantization metadata strings are validated per
format version. These checks return a status and never panic.

The loader reads the model file once, verifies the header length and payload
CRC-32 over the whole file, then decodes into compact arrays and drops the file
bytes. The full CRC remains on the load path because reading and validating one
file per language per session is cheaper than exposing corrupted model bytes to
the scorer. Corrupt, truncated, overlong, out-of-order, reserved-bit and
unsupported-version inputs are rejected before any compact table is built.
`q6_load_ru` and `q6_load_en` in the CI benchmark measure the resulting load
time and heap churn.

## Loading lifecycle

Loading is on demand:

- `kb.keyboard.load_lazy` constructs the startup keyboard without reading Q6
  files.
- `kb.keyboard.ensure_q6(k, lang)` reads one language file and caches either
  the loaded model or the unavailable state for the session.
- `kb.keyboard.ensure_language` and `kb.keyboard.switch_language` attempt
  `ensure_q6` for the target language after the dictionary and next-word model
  load. A missing or bad Q6 file does not fail the language switch.
- A successful `kb.keyboard.switch_language` unloads the previous language's
  dictionary body, next-word model and Q6 model after the new language is
  active. User dictionary entries and learned pairs stay in the inactive
  placeholders. A failed switch leaves the previous language untouched.
- `kb.keyboard.load` matches its eager contract and attempts both languages.
- `kb.keyboard.trim_memory` releases the inactive language Q6 model and clears
  its checked flag so it can reload later. The active language stays loaded.
- `kb.keyboard.ensure_q6` returns `false` without reading files when the
  `context_model` setting is off.

Statuses returned by the loader:

| Status | Meaning |
|---|---|
| `loaded` | Valid model for the requested language |
| `absent` | File does not exist |
| `malformed` | Bad magic, truncated payload, invalid structure or unreadable file |
| `checksum` | Header CRC-32 does not match the payload |
| `unsupported` | Version, flags, metadata language or policy mismatch |
| `disabled` | `context_model` setting is off; no file read |

## Feature flag and state

`context_model` is a boolean setting in `kb.settings`. It defaults to `true`.
The key accepts `context_model` and the `contextModel` alias.

- `kb.settings.Settings.on` reads it.
- `kb.settings.Settings.set_bool` writes it.
- The persisted engine state stores it as `setting<TAB>context_model<TAB>1|0`.
- The mobile state JSON exposes it through `BOOL_KEYS`.
- Older saved states without this line load with the default value `true`.

Turning the flag off skips Q6 loading and candidate merging. Existing models
already in memory are ignored while the flag is off and become active again
when it is turned on.

## Compact runtime representation

The runtime does not expand all 50k words into `Vec<str>` and does not store
`u32`/`u64`/`u16` tables for every row entry when a narrower form fits. The
implementation is split by responsibility under `pkg/kb/context_lm/`:
`runtime.blood` (public load/API facade), `runtime_compact.blood` (compact
types and memory accounting), `runtime_vocab.blood` (front-coded vocabulary),
`runtime_decode.blood` (BKLM v1/v2 compact decoder) and `runtime_score.blood`
(context extraction, scoring and suggestions).

- Vocabulary: `word_data: Vec<u8>` keeps the front-coded word bytes and
  `restarts: Vec<u32>` keeps the restart offsets (16-word blocks). No `Vec<str>`
  is allocated at load. Word to id lookup binary-searches restart words and
  decodes at most 15 entries inside the selected block into a fixed 256-byte
  stack buffer. Id to word decodes on demand through the same block and only
  materializes the string returned for a suggestion. A small bounded cache
  holds the decoded words for the top 16 unigram ids, so repeated suggestion
  and context lookups for common words avoid block decode; all other words
  decode on demand and never expand the full vocabulary. The committed files
  are validated for strict UTF-8 ordering, canonical shared prefixes and exact
  section consumption before they become compact vocabulary.
- Id width: when total ids including the three special tokens are at most
  65,535, compact ids use `Vec<u16>`; larger private or experimental models use
  `Vec<u32>`. Only the active vector is allocated. The decoder rejects total ids
  above the format limit `1,000,003`; `q6.load` reports `id_width=16|32`.
- Costs: BKLM v2 keeps raw `u8` unigram costs (scale 128, 255 sentinel) and row
  costs (scale 64) and converts each code with the exact format mapping on
  read. BKLM v1 keeps `u16` q16 costs. There is no v2 `u8` to `u16` table
  expansion and no precision change; scores and suggestion probabilities match
  the full decoder. `q6.load` reports `cost_width=8|16`.
- Trigram contexts: instead of `Vec<u64>` packed keys, rows use a two-level
  index with sorted unique `w1` ids, `w1_offsets` ranges and a per-row `w2`
  array. Row lookup binary-searches `w1`, then `w2` inside that range. Bigram
  contexts and all word-id arrays use the same width-aware id storage. Row
  offsets remain `u32`, count widths and backoffs remain `u8`.
- Metadata and the top 16 unigram ids are retained as before. The source file
  bytes are not retained after decoding.

`betterkb memory` and `Keyboard.memory_report` count the compact vector
capacities. `q6.load` and `q6.state` report `retained_bytes`, component bytes
(`vocab_bytes`, `unigram_bytes`, `bigram_bytes`, `trigram_bytes`),
`id_width`, `cost_width` and `vocab_restarts`. A loaded v2 RU model retains
roughly 8.7 MB and the v1 EN model roughly 5.9 MB, down from the expanded CSR
models that retained about 17.9 MB and 9.8 MB. CI `bench.yml` run
`53170958550` measured 30 heap allocations per `q6_load_ru`/`q6_load_en`
load (down from 58,972/50,052), 14.7/10.4 MB heap-bytes churn including the
temporary file buffer, 45.1/33.8 ms median load time, and 82.7 MB RSS after
load versus 103.1 MB on the `dev` baseline; see
[memory-architecture.md](memory-architecture.md).

## Runtime API

The runtime module is `pkg/kb/context_lm/runtime.blood` (namespace
`kb.context_lm`), with compact helpers in the sibling runtime files.

| Symbol | Purpose |
|---|---|
| `model_file_name(lang)` / `model_path(data_dir, lang)` | Resolve `q6_ru.bin` or `q6_en.bin` |
| `load_bytes_checked(data, lang)` | Classify and decode bytes without filesystem access |
| `load_path_checked(path, lang)` | Classify a file path |
| `load_model_checked(data_dir, lang)` / `load_model(data_dir, lang)` | Load from `<data_dir>` with status or `Option` |
| `wrap_model(model, lang)` | Validate metadata and wrap a decoded `BkLmModel` |
| `extract_context(lang, text)` | Return canonical `(prev2, prev1)` words for a text prefix |
| `canonical_candidate(lang, word)` | Canonical single-word key using the shared tokenizer |
| `canonical_candidate_id(model, lang, word)` | Vocabulary id for a canonical candidate |
| `context_ids(model, lang, text)` / `context_ids_for(...)` | Map context words to ids, folding OOV to `UNK_ID` |
| `score_ids(...)` / `score_candidate(...)` | Return `ScoreComponents` for a candidate |
| `RuntimeModel.suggest_ids(prev2, prev1, limit)` | Ranked model continuations with score components |
| `RuntimeModel.suggest(text, limit)` | Ranked model continuations after context extraction |
| `RuntimeModel.memory_bytes(model)` | Capacity-based retained bytes for compact vocabulary, unigrams, rows, metadata and top ids |
| `empty_model_memory()` | Zeroed `ContextModelMemory` for inactive language reports |

`RuntimeModel` holds the compact decoded model, its language code, its source
file byte size and a small top-unigram id list used as the unigram backoff
source.

## Context and canonicalization

Runtime context extraction uses `tokenize_line_tokens` and `canonical_key`
from `pkg/kb/context_lm/tokenize.blood`, the same contract as the generator.

- Tokens are lowercase Unicode words. English keeps `ё`; Russian folds `ё` to
  `е`, so `ёлка` and `елка` address one vocabulary id.
- Internal `'`, U+2019 and `-` connectors follow the shared tokenizer rules.
- `.`, `!`, `?` and `…` reset context. Other punctuation separates words
  within the same context.
- Candidate words use the same canonical key path. A candidate with multiple
  tokens or no word token is treated as out of vocabulary for Q6 scoring.
- Context words missing from the model vocabulary map to `UNK_ID`, matching
  the generator's context policy. A missing `prev1` uses the `BOS_ID` bigram
  context and no trigram layer. A missing `prev2` with a present `prev1` uses
  `BOS_ID` as the trigram prefix, matching the generator's `[BOS, ...]`
  sentence sequences. Both scoring and model suggestions query the
  `(BOS_ID, prev1)` trigram row in that case.
- Special ids `BOS`, `EOS` and `UNK` are always valid in the model and are
  never suggested as candidate words.

## Russian display restoration

Q6 vocabulary and scoring keys stay `е`-folded, so model bytes, hashes,
canonical metrics and eval probes are unchanged. The keyboard display layer
restores the preferred public spelling only when dictionary evidence is
unambiguous (`pkg/kb/dictionary/yo_display.blood`,
`kb.dictionary.restore_yo_display`):

| Rule | Dictionary evidence | Result |
|---|---|---|
| `restored` | No exact `е` entry exists and one active `ё` spelling aliases to the folded key (`еще` -> `ещё`, `зашел` -> `зашёл`, `трех` -> `трёх`, `елка` -> `ёлка`) | Surface `ё` spelling |
| `ambiguous_pair` | Both exact `е` and `ё` entries exist (`все`/`всё`, `берет`/`берёт`, `все-таки`/`всё-таки`) | Keep folded key; context cannot disambiguate canonical id |
| `exact_key` | Only an exact entry exists (`привет`) | Keep input |
| `no_yo_entry` | No exact entry and no `ё` alias | Keep input |
| `already_yo` / `not_ru` / `empty` | Input already has `ё`, dictionary is not Russian, or key is empty | Keep input |

The restored surface word is used for next-word row display, blocked checks,
dedupe and insertion; scoring still calls `canonical_candidate_id` on the
display word, which folds back to the same canonical id. Candidate prefix/fuzzy
rows, swipe matches and legacy next-word dictionary fallback already read
unfolded dictionary entries. Autocorrect keeps the typed spelling and
`user_fixed` decisions unchanged; persisted user words with an exact `е` key
win over restoration. `kb.eval.evaluate_q6_display` with authored synthetic
cases (`pkg/kb/eval/q6_display_eval.blood`) checks restored, ambiguous and
negative cases without private logs.

## Scoring and backoff

For a candidate `w` and context `(prev2, prev1)`:

```text
P1(w)     = 2^(-unigram[w].cost_q16 / 1024)
P2(w|p1)  = stored bigram cost for (p1, w)
            if present, otherwise (backoff_q8[p1] / 255) * P1(w)
P3(w|p2,p1) = stored trigram cost for ((p2,p1), w)
              if present,
              otherwise (trigram_row.backoff_q8 / 255) * P2(w|p1)
              when the trigram row exists,
              otherwise P2(w|p1)
```

When `prev1` is absent the bigram context is `BOS_ID` and the effective
probability is the bigram layer. When `prev1` is present and `prev2` is absent,
the trigram lookup key is `(BOS_ID, prev1)`; if that row is missing the
trigram layer backs off to the bigram layer. An OOV candidate returns
probability `0.0`, cost `65535` and source `oov`. Missing rows, unknown context
ids and out-of-range internal ids fall back safely to the next lower layer or
zero probability.

`ScoreComponents` exposes every layer and gate:

| Field | Meaning |
|---|---|
| `probability` | Effective selected probability |
| `cost_q16` | `clip(round(-log2(probability) * 1024), 0, 65535)` |
| `p_unigram`, `p_bigram`, `p_trigram` | Per-layer probabilities, including backed-off values |
| `source` | `trigram`, `bigram`, `unigram` or `oov` |
| `candidate_id`, `candidate_known`, `candidate_flags` | Vocabulary id, known flag and surface flags |
| `trigram_row`, `trigram_direct` | Trigram row presence and direct-continuation hit |
| `bigram_row`, `bigram_direct` | Bigram row presence and direct-continuation hit |
| `trigram_backoff_q8`, `bigram_backoff_q8` | Quantized backoff weight actually applied (`255` means `1.0`) |

## Next-word integration

`predict_next_word` calls `apply_context_model` after the existing Russian or
English next-word candidates are produced. When Q6 is disabled or no model is
loaded, the existing list is returned untouched. When a model is active:

1. Existing candidates are scored for the current context.
2. Model continuations come from the current trigram row, the current bigram
   row and the top unigrams, deduplicated and bounded to `SHOWN` results.
   Each model word gets the display decision from the public dictionary
   (`restored`, `ambiguous_pair`, `exact_key`, `no_yo_entry`); only canonical
   keys are scored and deduplicated.
3. Candidates backed by user words, learned words, learned pairs or user
   n-gram history are placed first in existing order.
4. Remaining candidates sort by Q6 probability with deterministic existing
   order as the tiebreaker.
5. Blocked and junk words are filtered with the existing blocked-word policy
   against both the canonical key and restored display spelling before a model
   suggestion enters the row. Incognito still blocks learning and history
   writes; Q6 scoring is read-only and stores no personal text.
6. The result is capped to `kb.nextword.SHOWN` base candidates before the
   existing emoji insertion step.

The existing parsers and the no-model path stay in place. Manual QA with a
Q6 file present should verify user learned words and blocked words still win.

## Diagnostics and metrics

All Q6 logs use `kb.logging.Log` and are gated by `Log.wants(.Debug)`. Release
and info-level logs stay silent for Q6 events. Events use source `context_lm`:

| Event | Fields | When |
|---|---|---|
| `q6.load` | `lang`, `path`, `flag`, `gate`, `result`, `bytes`, `retained_bytes`, `vocab_bytes`, `unigram_bytes`, `bigram_bytes`, `trigram_bytes`, `words`, `bigram_rows`, `trigram_rows`, `id_width`, `cost_width`, `vocab_restarts`, `elapsed_us` | `ensure_q6` load attempt, flag-off skip or result |
| `q6.state` | `lang`, `path`, `flag`, `gate`, `result`, `bytes`, `words`, `bigram_rows`, `trigram_rows`, `id_width`, `cost_width`, `vocab_restarts` | CLI startup snapshot after logging is configured |
| `q6.gate` | `gate`, `flag`, `lang`, `incognito` | Next-word prediction skipped because the flag is off or the model is absent |
| `q6.score` | `gate`, `flag`, `lang`, `context_words`, `context_unknown`, `bos_prev2`, `legacy`, `added`, `blocked`, `kept`, `elapsed_us`, `top_source`, `top_origin`, `top_cost`, `top_prob`, `incognito` | One summary per Q6-merged next-word refresh |
| `q6.candidate` | `rank`, `origin`, `source`, `bos_prev2`, `known`, `p1`, `p2`, `p3`, `prob`, `cost`, `bo_bi_q8`, `bo_tri_q8`, `tri_row`, `tri_direct`, `bi_row`, `bi_direct`, `display_rule` | Up to `SHOWN` selected candidates per refresh |

`bos_prev2=true` marks a one-word context where the trigram lookup used
`BOS_ID` as the missing `prev2`. `display_rule` records the display branch
(`restored`, `ambiguous_pair`, `exact_key`, `no_yo_entry`, `already_yo`,
`not_ru`, `empty` or `legacy`); it never includes candidate text. Logs never
include the typed context or candidate text for Q6 events. Bounded fields keep
per-refresh output to at most one summary line and three candidate lines.
Enable debug logs with the existing CLI flags, for example:

```text
betterkb --log debug --log-file /tmp/betterkb.log next ru "я "
```

Search for `src=context_lm ev=q6.load`, `ev=q6.gate`, `ev=q6.score` and
`ev=q6.candidate`. Metrics recorded through the shared logging seam are
`context_lm.load_ns`, `context_lm.model_bytes` and `context_lm.score_ns`.
Event counts are also recorded automatically as `context_lm.q6.load`,
`context_lm.q6.score` and related metric names when metrics are enabled.

## Memory and latency budgets

- The format hard cap is 64 MiB per file. The documented target for a full
  language pack is 2 to 6 MB before external compression. The committed RU
  (BKLM v2) and EN (BKLM v1) models are 6,047,208 and 4,459,791 bytes; see
  [q6-public-data.md](q6-public-data.md) for hashes and counts.
- In-memory storage is front-coded vocabulary bytes plus restart offsets,
  compact unigram cost/backoff/flag arrays, width-aware row id arrays, row
  offsets/backoffs, v2 byte costs or v1 q16 costs, and one `Vec<u32>` of at most
  16 top-unigram ids. A model with 561k continuation rows allocates one buffer
  per compact array instead of one heap `Vec` per row or one string per word.
  The decoder reserves exact capacities after bounded row and count checks, so
  malformed counts fail before large allocations. The binary format is
  unchanged. The model is held only for languages loaded through `ensure_q6`;
  successful language switches and `trim_memory` release the inactive
  language. `betterkb memory [ru|en]` prints the active model's capacity-based
  retained bytes and process RSS/heap counters; the `q6.load` debug event
  includes `retained_bytes`, component sizes, `id_width`, `cost_width` and
  `vocab_restarts`. See [memory-architecture.md](memory-architecture.md).
- No file I/O runs on the per-key or per-candidate hot path. Scoring does one
  context tokenization per refresh, one binary search per layer and a bounded
  scan of the top-K row entries (rows are capped at 64 continuations by the
  format generator). The model suggestion gather is capped to twice `SHOWN`
  candidates plus the top-unigram list. Scoring a candidate does not allocate.
- With no Q6 files, `load_lazy` does no Q6 I/O; the only added hot-path work is
  the disabled-check and a null option test. With files present, loading cost
  and merge cost are measured through the existing CI benchmark workflows
  (`bench.yml`) and the `context_lm.load_ns` and `context_lm.score_ns` metrics.
  The `q6_load_ru` and `q6_load_en` bench scenarios also report heap
  allocation counts, heap bytes and RSS after load. Compact runtime numbers
  come from CI run `53170958550`, not local measurements: 30 allocations per
  load, 45.1/33.8 ms median load time, 82.7 MB RSS after load versus 103.1 MB
  on `dev`, and score/suggestion parity is asserted against the full decoder
  for synthetic v1/v2 models and the committed RU/EN models.

## Deferred work

The current layer is additive and static. It does not persist learned model
updates, does not mix user-history probabilities into the BKLM probability
formula, and does not ship 4-grams. Ranking uses explicit hard precedence for
user and blocked rules plus the Q6 probability ordering for the remaining
candidates.
