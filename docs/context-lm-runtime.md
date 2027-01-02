# Context LM runtime

The runtime layer loads BKLM v1, v2 or v3 files as an optional Q6 context model for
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
| `<data_dir>/q6_ru.bin` | Russian (`ru`) | `format=BKLM1`, `BKLM2` or `BKLM3`, `lang=ru` |
| `<data_dir>/q6_en.bin` | English (`en`) | `format=BKLM1`, `BKLM2` or `BKLM3`, `lang=en` |

The committed RU/EN files live in `data/public/q6/`; Android staging copies
them into the active data directory under the runtime names `q6_ru.bin` and
`q6_en.bin`. Both files are optional at runtime and can be installed without
rebuilding the engine. Language-specific loaders reject a file when its magic or section structure is
invalid, the CRC-32 does not match, the format version or flags are unsupported,
or the metadata language/policy fields do not match the target language. Versions
1, 2 and 3 are accepted; their quantization metadata strings and v3
smoothing/class policy fields are validated per format version. These checks return a status and never panic.

The loader reads the model file once, verifies the header length and payload
CRC-32 over the whole file, then validates every section and retains the
validated file image as the single source buffer. Compact indexes point into
that image; vocabulary entries, unigram costs/flags, bigram rows and trigram
rows are parsed on demand instead of being copied into expanded arrays. The
full CRC remains on the load path because reading and validating one file per
language per session is cheaper than exposing corrupted model bytes to the
scorer. Corrupt, truncated, overlong, out-of-order, reserved-bit and
unsupported-version inputs are rejected before the source image is attached to
a runtime model. `q6_load_ru` and `q6_load_en` in the CI benchmark measure the
resulting load time, heap churn and retained breakdown.

## Loading lifecycle

Loading is on demand:

- `kb.keyboard.load_lazy` and `load_lazy_timed` construct the startup keyboard
  without reading Q6 files.
- `kb.keyboard.ensure_q6(k, lang)` reads one language file and caches either
  the loaded model or the unavailable state for the session.
- `kb.keyboard.ensure_language_lazy` loads only the target dictionary and
  next-word model; state import on Android uses it so opening a persisted
  handle does not parse Q6 on the UI path.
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

On Android, `bkb_open` uses `load_lazy_timed` and skips the same-language
switch, so Q6 is neither staged nor parsed before the handle opens. `Engine`
queues a background warmup after startup preferences that stages the active
language Q6 group (`trigger=startup_q6`) and calls `bkb_ensure_q6`; the
generation guard drops stale warmups when the language changes. Language
switches still load Q6 synchronously through `switch_language`, and enabling
`context_model` stages Q6 and reopens the handle with a synchronous
`ensureQ6` so the toggle takes effect immediately. Missing or malformed Q6
files remain non-fatal on both paths.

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

The runtime keeps the validated BKLM v1/v2/v3 file image as one `Vec<u8>` and does
not expand all 50k words into `Vec<str>` or copy every row entry into flat CSR
tables. The implementation is split by responsibility under
`pkg/kb/context_lm/`: `runtime.blood` (public load/API facade),
`runtime_compact.blood` (compact indexes, source-image views and memory
accounting), `runtime_vocab.blood` (source-image front-coded vocabulary),
`runtime_decode.blood` (BKLM v1/v2/v3 validation and index build) and
`runtime_score.blood` (context extraction, on-demand row decoding, scoring and
suggestions).

- Source image: `CompactModel.source` retains the validated file bytes,
  including the header and all sections. No re-encoding is introduced; the
  committed RU/EN models are BKLM v3. `RuntimeModel` stays cloneable because it
  owns the byte buffer.
- Vocabulary: the retained index is `CompactVocab { data_off, data_len,
  restarts: Vec<u32> }` pointing into the source image. No `Vec<str>` is
  allocated at load. Word-to-id lookup binary-searches restart words and decodes
  at most 15 entries inside the selected block into a fixed 256-byte stack
  buffer. Id-to-word decodes on demand through the same block and only
  materializes the string returned for a suggestion. A small bounded cache
  holds the decoded words for the top 64 unigram ids, so repeated suggestion
  and context lookups for common words avoid block decode; all other words
  decode on demand and never expand the full vocabulary. The committed files
  are validated for strict UTF-8 ordering, canonical shared prefixes and exact
  section consumption before they become a runtime model.
- Id width: when total ids including the three special tokens are at most
  65,535, compact id arrays use `Vec<u16>`; larger private or experimental
  models use `Vec<u32>`. Only the active vector is allocated. The decoder
  rejects total ids above the format limit `1,000,003`; `q6.load` reports
  `id_width=16|32`.
- Costs: BKLM v2 unigram costs and backoffs are read in place from the 2-byte
  source entries and the packed 2-bit flag stream is read with `read_bits`; bigram
  and trigram row costs read the 1-byte v2 source codes and convert each code
  with the exact format mapping; BKLM v3 uses the same packed v2 word sections
  plus the class section. BKLM v1 keeps compact decoded `u16` q16
  unigram costs/backoffs/flags because its unigram cost is a varint, and reads
  row entry varints from the source image. There is no v2 `u8` to `u16` table
  expansion and no precision change; scores and suggestion probabilities match
  the full decoder. `q6.load` reports `cost_width=8|16`.
- Predecoded score tables: `CompactScoreTables` holds one flat `Vec<f64>` built
  once per loaded model after validation. For v2/v3 it predecodes the 256-entry
  unigram cost table, 256-entry row-cost table and 256-entry q8 backoff weight
  table with the same `exp2` mapping used by `cost_to_probability`; for v3 it
  also predecodes the 16-entry unigram, 256-entry bigram and 4,096-entry
  trigram class probability tables. The small table is 5,136 `f64` values
  (41,088 B) for v3 and 768 values (6,144 B) for v2; v1 arbitrary q16 varint
  costs stay on the exact `cost_to_probability` fallback. `table_bytes` reports
  the table capacity in memory reports and `q6.load`.
- Bigram rows: `CompactBigramRows` keeps sorted width-aware contexts and one
  `u32` source offset per row plus the section end. Entries are parsed from the
  source image on demand during candidate lookup, union building and scoring.
  v1 row offsets point at the row header (context delta and count are skipped
  when entering a row); v2 entries are contiguous because contexts live in the
  bitmap and counts in the packed stream. Row counts are not copied.
- Prepared context: `prepare_score(model, prev2, prev1)` resolves the context
  class/backoff state, the bigram row and value range, and the trigram row hit
  once for a `(prev2, prev1)` pair. `score_prepared` scores every candidate
  against those hits; the public `score_ids_key` and `RuntimeModel.score_canonical`
  wrap the same prepare-and-score path, and the production merge prepares once
  per refresh. Known model candidates carry their vocabulary id and score
  without another vocabulary lookup; non-model or OOV candidates look up once.
- Trigram rows: `CompactTrigramRows` stores the row and entry counts, a source
  offset checkpoint every `TRIGRAM_BLOCK_ROWS = 16` rows, and the previous
  `w1`/`w2` context at each checkpoint for delta/tag decoding. Lookups
  binary-search checkpoint first keys and scan at most one 16-row block in the
  source image. v2 row counts and backoffs are read from their packed/contiguous
  source ranges; v1 row headers are parsed from source. Full row arrays are
  never copied out.
- Metadata and the top 64 unigram ids are retained. The source file bytes stay
  resident by design; `source_bytes` reports the retained buffer capacity and
  is included in `total_bytes`.

`betterkb memory` and `Keyboard.memory_report` count the retained source buffer
and compact index capacities (including `metadata_bytes`, `table_bytes` and
`top_bytes`). `q6.load` reports `retained_bytes`, `source_bytes`, component
bytes (`vocab_bytes`, `unigram_bytes`, `bigram_bytes`, `trigram_bytes`,
`class_bytes`, `table_bytes`), `id_width`, `cost_width` and `vocab_restarts`.
`q6.state` repeats `retained_bytes`, `source_bytes`, `id_width`, `cost_width`
and `vocab_restarts`. A loaded v3 RU model retains roughly 6.70 MB and the v3
EN model roughly 4.00 MB: most of each is the validated file image, while the
indexes, class rules and predecoded score tables are well under 1 MB. The previous v2/v1 models retained 6.62 MB and 5.09 MB; the compact-array
runtime retained about 8.7 MB and 5.9 MB, and the expanded CSR runtime about
17.9 MB and 9.8 MB. See [memory-architecture.md](memory-architecture.md) for CI
bench measurements.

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
| `prepare_score(model, prev2, prev1)` / `score_prepared(...)` | Resolve context rows once and score a candidate against the prepared context |
| `RuntimeModel.prepare_score_context(...)` / `score_prepared_context(...)` | RuntimeModel prepared-context scoring used by the production merge |
| `RuntimeModel.score_canonical(prev2, prev1, key)` | Public key-based scoring path with the same prepared semantics |
| `RuntimeModel.union_ids(...)` / `union_ids_prepared(...)` | Bounded candidate ids from row hits and top unigrams |
| `RuntimeModel.suggest_ids(prev2, prev1, limit)` | Ranked model continuations with score components |
| `RuntimeModel.suggest(text, limit)` | Ranked model continuations after context extraction |
| `RuntimeModel.memory_bytes(model)` | Capacity-based retained bytes for compact vocabulary, unigrams, rows, metadata, score tables and top ids |
| `empty_model_memory()` | Zeroed `ContextModelMemory` for inactive language reports |

`RuntimeModel` holds the compact source-image model, its language code, its
source file byte size and a small top-unigram id list used as the unigram
backoff source.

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
            if present, otherwise (backoff_q8[p1] / 255) * B2lower(w|p1)
            for v1/v2; v3 uses the same stored costs with
            B2lower = mu2 * Pclass2(c(w)|class(p1)) * within(w)
                      + (1 - mu2) * P1(w)
P3(w|p2,p1) = stored trigram cost for ((p2,p1), w)
              if present,
              otherwise (trigram_row.backoff_q8 / 255) * B3lower(w|p2,p1)
              when the trigram row exists,
              otherwise B3lower(w|p2,p1)
B3lower = mu3 * Pclass3(c(w)|class(p2),class(p1)) * within(w)
          + (1 - mu3) * P2(w|p1)
```

For v3, the stored costs already bake the interpolated absolute-discount
Kneser-Ney distributions, `within(w) = min(1, P1(w) / Pclass1(c(w)))`, and
`mu2`/`mu3` come from the class section weights (`q8 / 255`). Unknown context
words use the base-other class; a missing context class falls back to the plain
word layer. When `prev1` is absent the bigram context is `BOS_ID` and the
effective probability is the bigram layer. When `prev1` is present and `prev2`
is absent, the trigram lookup key is `(BOS_ID, prev1)`; if that row is missing
the trigram layer backs off to the bigram layer. For v1/v2 an OOV candidate
returns probability `0.0`, cost `65535` and source `oov`. For v3 an OOV
candidate uses stored suffix rules to classify its canonical key and returns
the bounded class prior
`min(0.002, (oov_mass_q8 / 255) * Pclass_context)`, with zero word-layer
probabilities, source `oov`, `oov_prior=true` and `class_applied=true`;
`score_ids` without a canonical key keeps OOV probability `0.0`. Missing rows,
unknown context ids and out-of-range internal ids fall back safely to the next
lower layer or zero probability.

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
| `candidate_class` | v3 class id `0..15` (`255` when no class model or unknown key without rules) |
| `class_applied` | v3 class backoff or OOV class prior contributed |
| `class_backoff`, `class_within` | v3 class conditional probability and clamped within-class ratio used |
| `oov_prior` | v3 bounded class OOV prior was applied |

## Next-word integration

`predict_next_word` calls `apply_context_model` after the existing Russian or
English next-word candidates are produced. When Q6 is disabled or no model is
loaded, the existing list is returned untouched. When a model is active:

1. A bounded candidate union is assembled before scoring: the existing legacy
   candidates, learned pairs for the current word, bounded user n-gram
   evidence, bounded user dictionary entries, the top dictionary fallback
   words as a low prior, and Q6 ids from the current trigram row (at most 64),
   bigram row (at most 64) and the top 64 unigrams. The Q6 request is no
   longer pre-truncated to six. Duplicates are merged by canonical key and
   surface spelling instead of being emitted twice. Model-vocabulary candidates
   carry their known model id through staging and duplicate merging; scoring
   resolves the context rows once per refresh, scores staged id candidates
   without a vocabulary lookup, and looks up each non-model/OOV candidate once.
2. Each candidate receives one fused score from `prediction_rank.blood`:
   `log P_lm` (weight 1.0), dictionary log-frequency prior (0.10), capped user
   count evidence (0.50 * log1p, capped at 8), learned pair probability (0.50),
   recency (0.25), explicit user-word/learned-word and n-gram bonuses, minus
   small legacy and dictionary fallback penalties. The separate unigram prior
   term keeps weight 0.0 and is logged for component parity: model backoff
   already includes the unigram probability, so adding it again overrode close
   direct trigram/bigram continuations with common backed-off words. OOV
   candidates use a low generic floor, while explicit personal words and n-gram
   evidence keep a bounded personal prior and learned pairs a smaller prior;
   user evidence is a feature rather than a hard first-slot rule, so a stale
   learned pair does not beat a strong context. Personal words still enter
   through learned pairs, n-gram evidence and user dictionary entries.
3. Display restoration applies to the candidate surface
   (`restored`, `ambiguous_pair`, `exact_key`, `no_yo_entry`); canonical keys
   are folded for dedupe and scoring, and sentence-start capitalization is
   applied after restoration. Blocked and junk words are filtered against raw,
   restored and displayed spellings; repeat candidates equal to `prev1` are
   rejected. Incognito still blocks learning and history writes; Q6 scoring is
   read-only and stores no personal text.
4. Ranking is sorted deterministically by fused score, original source order
   and canonical key. The top `kb.nextword.SHOWN` (three) base candidates are
   returned for display and the top ten ranked candidates remain available in
   `Keyboard.prediction_trace` for evaluation and diagnostics. Existing
   next-word expansion stays disabled (the expanded strip is for typed-word
   predictions); emoji insertion runs after the three base candidates.
5. Unknown context is handled conservatively in the production layer without
   changing raw `RuntimeModel.score_candidate` parity: when `prev1` is OOV the
   effective LM score is the model unigram layer (UNK-row context weights are
   ignored); when `prev2` is OOV and `prev1` is known the effective LM score
   is the bigram layer instead of the noisy `(UNK, prev1)` trigram row. The
   raw scoring API keeps its original trigram/bigram/unigram behavior.

The existing parsers and the no-model path stay in place. Manual QA with a
Q6 file present should verify user learned words, context-driven candidates
and blocked words still behave as expected.

## Diagnostics and metrics

All Q6 logs use `kb.logging.Log` and are gated by `Log.wants(.Debug)`. Release
and info-level logs stay silent for Q6 events. Events use source `context_lm`:

| Event | Fields | When |
|---|---|---|
| `q6.load` | `lang`, `path`, `flag`, `gate`, `result`, `bytes`, `retained_bytes`, `vocab_bytes`, `unigram_bytes`, `bigram_bytes`, `trigram_bytes`, `class_bytes`, `table_bytes`, `words`, `bigram_rows`, `trigram_rows`, `id_width`, `cost_width`, `vocab_restarts`, `elapsed_us` | `ensure_q6` load attempt, flag-off skip or result |
| `q6.state` | `lang`, `path`, `flag`, `gate`, `result`, `bytes`, `words`, `bigram_rows`, `trigram_rows`, `id_width`, `cost_width`, `vocab_restarts` | CLI startup snapshot after logging is configured |
| `q6.gate` | `gate`, `flag`, `lang`, `incognito` | Next-word prediction skipped because the flag is off or the model is absent |
| `q6.score` | `gate`, `flag`, `lang`, `context_words`, `context_unknown`, `ctx_unknown`, `prev1_known`, `bos_prev2`, `legacy`, `added`, `blocked`, `rejected_blocked`, `rejected_repeat`, `rejected_duplicate`, `considered`, `kept`, `model_candidates`, `user_candidates`, `fallback_candidates`, `legacy_candidates`, `elapsed_us`, `top_source`, `top_lm_layer`, `top_origin`, `top_source_mask`, `top_cost`, `top_prob`, `final_score`, `user_count`, `recency`, `fallback`, `reason`, `incognito` | One summary per Q6-merged next-word refresh |
| `q6.phase` | `gate=merge`, `reason=row_once`, `lang`, `ctx_bi_row`, `ctx_tri_row`, `ctx_tri_entries`, `context_us`, `staging_us`, `vocab_us`, `score_us`, `rank_us`, `merge_us`, `staged`, `union_ids`, `id_scored`, `vocab_lookups`, `oov_scored`, `predecode`, `incognito` | One bounded phase summary per Q6 refresh |
| `q6.candidate` | `rank`, `origin`, `source`, `lm_layer`, `source_mask`, `bos_prev2`, `ctx_unknown`, `prev1_known`, `known`, `p1`, `p2`, `p3`, `prob`, `cost`, `bo_bi_q8`, `bo_tri_q8`, `tri_row`, `tri_direct`, `bi_row`, `bi_direct`, `class`, `class_applied`, `class_backoff`, `class_within`, `oov_prior`, `display_rule`, `final_score`, `lm_log`, `lm_term`, `uni_term`, `dict_term`, `user_term`, `recency_term`, `penalty_term`, `dict_prior`, `user_count`, `pair_prob`, `recency`, `user_evidence`, `fallback`, `odd_low_frequency`, `reason`, `gate` | Up to `SHOWN` selected candidates per refresh |

`bos_prev2=true` marks a one-word context where the trigram lookup used
`BOS_ID` as the missing `prev2`. `ctx_unknown` is true when a present context
word is OOV; `prev1_known` is true when `prev1` maps to a vocabulary id.
`display_rule` records the display branch (`restored`, `ambiguous_pair`,
`exact_key`, `no_yo_entry`, `already_yo`, `not_ru`, `empty` or `legacy`); it
never includes candidate text. `gate` on candidates is `selected` or
`fallback`; `reason` is a stable category such as `model_trigram`,
`model_bigram`, `user_evidence`, `fallback_dictionary`, `fallback_legacy`,
`fallback_unigram` or `fallback_oov`. `odd_low_frequency` marks model-only
rare direct continuations or low-frequency fallback; candidates with explicit
user, learned or n-gram evidence are never marked odd-low, so private learned
words stay visible through `origin`, `source_mask` and `user_evidence` instead
of inflating the model-odd counters. Logs never include the typed context or
candidate text for Q6 events. Bounded fields keep per-refresh output to at most
one summary line and three candidate lines. Enable debug logs with the existing
CLI flags, for example:

```text
betterkb --log debug --log-file /tmp/betterkb.log next ru "я "
```

Search for `src=context_lm ev=q6.load`, `ev=q6.gate`, `ev=q6.score`,
`ev=q6.phase` and `ev=q6.candidate`. Metrics recorded through the shared
logging seam are `context_lm.load_ns`, `context_lm.model_bytes`,
`context_lm.retained_bytes`, `context_lm.source_bytes`,
`context_lm.class_bytes`, `context_lm.table_bytes`, `context_lm.score_ns`,
`context_lm.merge.context_ns`, `context_lm.merge.staging_ns`,
`context_lm.merge.vocab_ns`, `context_lm.merge.score_ns`,
`context_lm.merge.rank_ns`, `context_lm.merge.merge_ns`,
`context_lm.merge.staged`, `context_lm.merge.union_ids`,
`context_lm.merge.id_scored`, `context_lm.merge.vocab_lookups`,
`context_lm.merge.oov_scored`, `context_lm.merge.context_bigram_row`,
`context_lm.merge.context_trigram_row`, `context_lm.pred.refresh`,
`context_lm.pred.considered`,
`context_lm.pred.ctx_unknown`, `context_lm.pred.prev1_known`,
`context_lm.pred.fallback_top`, `context_lm.pred.odd_low_top`,
`context_lm.pred.user_top`, `context_lm.pred.user_demoted`,
`context_lm.pred.user_candidates` and the bounded source-mix counters
`context_lm.pred.source.{trigram,bigram,unigram,user,legacy,fallback,other}`.
Event counts are also recorded automatically as `context_lm.q6.load`,
`context_lm.q6.score` and related metric names when metrics are enabled.

## Memory and latency budgets

- The format hard cap is 64 MiB per file. The documented target for a full
  language pack is 2 to 6 MB before external compression. The committed RU
  and EN models are BKLM v3 at 6,077,979 and 3,562,359 bytes; see
  [q6-public-data.md](q6-public-data.md) for hashes and counts.
- In-memory storage is the validated BKLM source image plus compact index
  metadata: restart offsets, width-aware bigram contexts and row offsets,
  trigram block checkpoints and counts/ranges, v1 decoded unigram arrays (v2/v3
  and v3 class tables and packed word classes read in place), metadata, and one `Vec<u32>` of at most 64
  top-unigram ids plus the bounded 64-entry decoded-word cache (a few KB
  estimate; `top_unigram_bytes` reports it). Row entries and words are not
  copied out of the source image. The decoder bounds counts and reserves exact
  index capacities before allocating, so malformed counts fail before large
  allocations. The binary format is unchanged. The model is held only for
  languages loaded through `ensure_q6`; successful language switches and
  `trim_memory` release the inactive language. `betterkb memory [ru|en]` prints
  the active model's capacity-based retained bytes and process RSS/heap
  counters; the `q6.load` debug event includes `retained_bytes`, `source_bytes`,
  component sizes, `id_width`, `cost_width` and `vocab_restarts`. See
  [memory-architecture.md](memory-architecture.md).
- No file I/O runs on the per-key or per-candidate hot path. Scoring does one
  context tokenization per refresh, resolves the context bigram range and
  trigram row once in `prepare_score`, and reuses those hits for every
  candidate. `canonical_candidate` returns already-canonical lowercase single
  tokens without tokenizer segment allocation; uppercase, connector, `ё`,
  punctuation and multi-token inputs keep the shared tokenizer path.
  Bigram/trigram candidate lookups scan selected row entries in place (no row
  copy allocations). The production union streams row entries directly into
  the bounded id list: at most 64 ids per row plus the 64 retained top unigrams
  (at most 192 unique ids), scores the deduplicated union once, and keeps only
  the top ten trace slots plus the three displayed words. The merge resolves
  learned pair count, probability and recency together through
  `Learned.pair_evidence` with one denominator lookup and one pair key per
  distinct candidate spelling; when the lowercased surface equals the
  canonical key, the learned-pair, user-word and learned-word checks run once.
  Raw scoring a candidate, both through `score_ids` and through
  `prepare_score` plus `score_prepared`, does not allocate
  (`@budget(max_heap_allocs: 0)` covers both); the production union/dedupe
  arrays are bounded and the trace vector is reused across refreshes. Phase
  timings/counts and `q6.phase` are emitted only when metrics or debug logging
  are enabled, so the default hot path stays quiet.
- With no Q6 files, `load_lazy` does no Q6 I/O; the only added hot-path work is
  the disabled-check and a null option test. With files present, loading cost
  and merge cost are measured through the existing CI benchmark workflows
  (`bench.yml`) and the `context_lm.load_ns`, `context_lm.retained_bytes`,
  `context_lm.source_bytes`, `context_lm.table_bytes`, `context_lm.score_ns`
  and `context_lm.merge.*` metrics. The `q6_load_ru` and `q6_load_en` bench
  scenarios also report heap allocation counts, heap bytes, RSS after load and
  `q6_*_bytes` retained fields; `q6_score_merge` reports merge latency,
  allocations and heap bytes for the production RU context. Source-image
  runtime numbers come from CI `bench.yml` runs, not local measurements.
  Same-job run `53245247564` (`suite=engine`, `repeats=7`, `warmup=1`,
  `compare_ref=5c083c5`) measured the committed BKLM v3 models: 25/25
  allocations per load, 22.09/13.69 ms median load time, 48.2/45.6 MB RSS after
  load, and retained model bytes 6,697,006 RU / 4,034,522 EN (source
  6,077,980 / 3,562,360 B, class sections 4,160 / 1,000 B, predecoded score
  tables 41,088 B each). The baseline side of the same job measured 24/24 load
  allocations and 22.16/13.73 ms median load. For `q6_score_merge`, the same job
  measured baseline -> current median 5.04588 -> 4.97201 ms (-1.5%), p95
  5.13289 -> 5.08310 ms (-1.0%), heap allocation count 1045.8 -> 1045.8
  (unchanged) and heap bytes 16,119,782.6 -> 16,123,238.6. The latency delta is
  small and should be read as report-only measurement, not a large-speedup
  claim; the allocation count did not increase. Follow-up PR #145 run
  `53261112766` (same options, `compare_ref=dev`) measured `q6_score_merge`
  median 6.40873 -> 6.57228 ms (+2.6%, report-only), p95 6.59831 -> 6.72546 ms
  and heap allocation count 1045.8 -> 873.8 (-16.4%) with heap bytes
  13,930,296.6 -> 13,909,768.6; earlier PR #145 run `53260539343` measured
  +0.3% median and -2.4% p95. Earlier v2/v1 history is in
  [memory-architecture.md](memory-architecture.md). Score/suggestion parity is
  asserted against the full decoder for synthetic v1/v2/v3 models and the
  committed RU/EN models, including allocation-free raw scoring and prepared
  scoring (`@budget(max_heap_allocs: 0)`), prepared-context parity, and
  source-backed memory budgets; the public merge refresh also has a Blood
  allocation budget guard (`@budget(max_heap_allocs: 900)`, down from 1046).

## Autocorrect unified scoring context

Opt-in unified autocorrect scoring (`Keyboard.autocorrect_scoring = .Unified`)
prepares the Q6 context once per committed word from `context_before` with
`RuntimeModel.context_ids` and `prepare_score_context`, then reuses the
`ScorePrep` for every candidate and the typed no-error candidate across tier1,
deep-scan, split, neighbor and tier2 stages. The context term is active only
when a Q6 model is loaded for the active language, `settings.context_model` is
true and the context prefix is non-empty; isolated word-pair evals therefore
measure priors, spatial cost and class priors without context, and
`eval external --autocorrect-scoring unified` measures the context-bearing
`ext_context_typo_eval`/`ext_context_typo_family` path as well as protected
negatives (`ext_negative_eval`/`ext_negative_summary`).

The context term has two modes. `RawLogProb` multiplies the floor-clamped Q6 log
probability by `ctx_weight` (baseline floor `0.001`). `Lift` uses the
contextual lift over the unigram distribution: `log P(word|context) -
log P_unigram(word)` for Q6-known words and `log P_class(context) -
log P_class(unigram)` for Q6-OOV words, with a `1e-9` probability floor. Spatial
cost is either normalized by word length or flat per `SPATIAL_NORMAL_COST`.
The default parameter set uses lift at weight `0.55`, normalized spatial weight
`0.20`, rival margins `0.05` OOV / `0.08` known and unchanged acceptance
thresholds `0.28` OOV / `0.50` known. The public `base` variant keeps the first
unified parameter set. `Keyboard.autocorrect_scoring_variant` selects
report-only variants (`base`, `default`, `lift_lo`, `lift_hi`, `lift_margin`,
`lift_spatial`, `lift_thresh`, `old_fix`, plus iteration 3 calibration variants
`raw_s035`, `raw_s050`, `raw_s070`, `raw_s085`, `raw_c035_s050` and
`lift_s050`) and `eval external --autocorrect-scoring-variant NAME` passes one
through for paired experiments. The `raw_s*` variants keep the raw-log-prob
context term at weight `0.22` with margins `0.05`/`0.08` and move the normalized
spatial weight from `0.20` toward the flat `1.0` endpoint; `raw_c035_s050`
raises the raw context weight to `0.35` at spatial `0.50`, and `lift_s050`
pairs lift weight `0.55` with normalized spatial weight `0.50`. All new
variants are report-only and the production `Legacy` default is unchanged.

Debug logs emit `src=autocorrect ev=scoring`, `ev=scoring_decision` and
`ev=calibration` (see [logging.md](logging.md)); fields include `variant_mode`,
`spatial_mode`, `ctx_weight`, `spatial_weight`, `q6_model`, `q6_flag`,
`context_empty`, `context_terms`, typed/candidate raw log probabilities, lifts,
weighted terms, probabilities, known and floor flags, and every score component
so an agent can reconstruct why a candidate won or stayed. Evaluation
diagnostics aggregate these events into bounded counts-only `ext_scoring_diag`
lines by scope, language, family, deterministic split and outcome; no word text
is emitted. CI extracts only dev/val tuning lines and excludes the test split
from the variant summary.

## Deferred work

The current layer is additive and static. It does not persist learned model
updates, does not regenerate model weights from user history, and does not
ship 4-grams. The production next-word layer uses the bounded candidate
union and fused score described above; BKLM v3 adds baked Kneser-Ney smoothing
and morphology/suffix class backoff, while adaptive personal LM weights remain
a future phase. Blocked-word filtering and
privacy gates stay hard rules.
