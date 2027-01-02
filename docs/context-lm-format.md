# BKLM context language model format (v1, v2 and v3)

BKLM is the compact binary format written by the host CLI command
`betterkb gen-ngrams`. It stores a pruned unigram/bigram/trigram word model
for Russian or English with deterministic ordering, explicit section offsets,
checksum validation, canonical vocabulary keys, surface flags, and explicit
backoff. Version 1 remains the default generator output for compatibility;
version 2 is the packed layout selected by `--format-version 2`; version 3
(`--format-version 3`) keeps the v2 packed word sections and adds baked
interpolated absolute-discount Kneser-Ney smoothing plus a morphology/suffix
class section. All three versions are decoded by the runtime. The generator is
a host-only Blood tool. The runtime loader and scorer live in
`pkg/kb/context_lm/runtime.blood` and are documented in
[context-lm-runtime.md](context-lm-runtime.md).

## Source and CLI contract

```text
betterkb gen-ngrams --input FILE --lang ru|en --out FILE [options]
```

The input is plain UTF-8 text with one sentence per line. The generator has no
network access and reads the input in bounded chunks. Options:

| Option | Default | Meaning |
|---|---|---|
| `--input FILE` | required | UTF-8 text, one sentence per line |
| `--lang ru\|en` | required | language tag stored in metadata |
| `--out FILE` | required | output BKLM binary |
| `--format-version N` | 1 | BKLM binary format version, `1`, `2` or `3` |
| `--vocab-size N` | 50000 | maximum retained real vocabulary size |
| `--top-k-bigram N` | 6 | maximum bigram continuations per context |
| `--top-k-trigram N` | 4 | maximum trigram continuations per context |
| `--holdout-mod N` | 0 | stable hash split modulus, `0` disables held-out |
| `--holdout-salt TEXT` | empty | salt included in the sentence hash |
| `--holdout-out FILE` | none | write held-out source lines to this file |
| `--valid-mod N` | 0 | stable hash validation split modulus, `0` disables validation |
| `--valid-salt TEXT` | empty | salt included in the validation sentence hash |
| `--valid-out FILE` | none | write validation source lines to this file |
| `--max-vocab-candidates N` | auto | bounded candidate table cap (`0` = auto) |
| `--max-bigram-entries N` | auto | bounded bigram table cap (`0` = auto) |
| `--max-trigram-entries N` | auto | bounded trigram table cap (`0` = auto) |
| `--max-bytes N` | 0 | fail if encoded size exceeds N (`0` = off) |
| `--max-rss-mb N` | 0 | fail if process RSS exceeds N MiB during generation (`0` = off) |
| `--kn-discount-bigram F` | 0 (auto) | absolute bigram discount `0.1..0.9`; `0` estimates from count-of-counts |
| `--kn-discount-trigram F` | 0 (auto) | absolute trigram discount `0.1..0.9`; `0` estimates from count-of-counts |
| `--class-weight-bigram F` | 0.35 | class bigram interpolation weight `(0..1]` (v3) |
| `--class-weight-trigram F` | 0.45 | class trigram interpolation weight `(0..1]` (v3) |
| `--class-oov-mass F` | 0.02 | bounded OOV class prior mass `[0..1]` (v3) |
| `--morphology-dir DIR` | empty | read `ru_rules.tsv`/`en_rules.tsv` for v3 suffix classes; empty uses built-in subset |
| `--meta KEY=VALUE` | none | repeatable extra metadata; lowercase ASCII key |

Auto caps are deterministic from the requested values:

- `max(100000, vocab_size * 8)` candidate words
- `max(250000, vocab_size * top_k_bigram * 4)` bigram entries
- `max(500000, vocab_size * top_k_trigram * 8)` trigram entries

The generator returns a nonzero exit code with a message on stdout/stderr for
missing or unknown flags, invalid flag values, unreadable input, invalid UTF-8,
or an input line over 1048576 bytes. Empty or whitespace-only input is valid
and produces a well-formed model with zero real vocabulary words and zero
n-gram rows. Special token entries are still present in an empty model.

## Tokenization, canonical keys, and shared normalization

Each input line is one sentence. Lines are split on LF; one trailing CR before
LF or at ASCII EOF is removed. Blank lines (`trim().is_empty()`) are ignored
and do not contribute to sentence counts or held-out output. Non-blank lines
are counted as sentences even if they contain no word tokens.

The normalization contract is implemented in `pkg/kb/context_lm/tokenize.blood`
and is shared by the generator and the runtime loader and scorer:

1. `tokenize_line_tokens(line)` scans the line and returns sentence segments of
   `Token { text, flags }`.
2. `canonical_key(token.text, lang)` produces the vocabulary key: Unicode
   lowercase, and for `ru` folds `ё` (U+0451) to `е` (U+0435).
3. `token.flags` records surface evidence before canonical folding and is ORed
   across all occurrences of a vocabulary key.

Tokenizer rules:

- Lowercase via `kb.text.lower_cp` (Russian and English letters, including
  `Ё`/`ё`).
- Word characters are Unicode letters (`kb.text.is_letter_cp`) and ASCII
  digits `0-9`.
- The connectors ASCII `'`, U+2019 RIGHT SINGLE QUOTATION MARK, and `-` are
  kept only when internal: the token must already contain a word character
  and the next character must be a word character. Leading, trailing, and
  doubled connectors split or are dropped. A token may contain connectors and
  digits, for example `don’t`, `foo-bar`, `word2`.
- Every other character ends the current token. `.`, `!`, `?`, and `…`
  (U+2026) also start a new sentence segment, resetting bigram/trigram context.
  Other punctuation separates tokens without resetting context within a line.
- Tokens are emitted as lowercase surface strings preserving `ё`. The
  generator stores canonical keys; a Russian `ёлка` and `елка` therefore share
  one id `елка` with `TOKEN_FLAG_YO` set. Case variants such as `Hello` and
  `hello` share one id `hello` with `TOKEN_FLAG_CAPITALIZED` set.

Token flag bits:

| Bit | Constant | Meaning |
|---|---|---|
| 0 | `TOKEN_FLAG_CAPITALIZED` | source token contained an uppercase letter |
| 1 | `TOKEN_FLAG_YO` | source token contained lowercase or uppercase `ё` |
| 2..7 | reserved | must be zero in files and flags |

The `yo_policy` metadata value is `fold-e` for Russian and `keep` for English.
For English, `canonical_key` does not fold `ё`; for Russian it always folds,
so mixed spelling variants cannot create duplicate vocabulary ids.

## Special tokens and context extraction

Three explicit special tokens always occupy fixed vocabulary ids:

| Id | Token | Metadata key | Role |
|---:|---|---|---|
| 0 | `<s>` | `bos_token` | bos |
| 1 | `</s>` | `eos_token` | eos |
| 2 | `<unk>` | `unk_token` | unk |

Real vocabulary words start at id `3` and are sorted ascending by canonical key
byte order. There is no empty-string sentinel. `BkLmModel.words` contains the
three special tokens followed by the sorted real words; `vocab_count` in
metadata counts only real words.

For every non-empty train sentence segment, the generator builds the token id
sequence `[BOS, token ids..., EOS]`. An out-of-vocabulary token maps to `UNK`
instead of breaking context. Unigrams count BOS and EOS once per segment, real
words from retained vocabulary counts, and UNK for train tokens whose canonical
key was not retained. Bigrams are all consecutive pairs in
`[BOS, ids..., EOS]`; trigrams are all consecutive triples. This makes
start-of-sentence, end-of-sentence, and unknown-token behavior explicit and
testable.

## Deterministic held-out and validation splits

Splits are decided per non-blank line from the raw line bytes (without the
line ending) before any token counting. Held-out is checked first, then
validation, so a line matching both hashes is counted and written only as
held-out and never enters training.

1. Start `h = 14695981039346656037` (FNV-1a 64 offset basis) and prime
   `1099511628211`.
2. For each UTF-8 byte of `--holdout-salt`: `h = (h xor byte) * prime`.
3. Feed the single byte `0x1f`.
4. For each UTF-8 byte of the raw line: `h = (h xor byte) * prime`.
5. Finalize with `h = mix64(h)`, where `mix64` is Blood's
   `std.hash.mix64` (MurmurHash3 64-bit finisher):
   `h ^= h >> 33; h *= 0xff51afd7ed558ccd; h ^= h >> 33; h *= 0xc4ceb9fe1a85ec53; h ^= h >> 33`.
6. The line is held out when `holdout_mod > 0` and `h % holdout_mod == 0`.

Validation uses the same hash function with `--valid-salt` and `--valid-mod`.
Validation lines are counted in `sentences_validation`, are skipped by both
the vocabulary and n-gram counting passes, and are never tokenized for
counting. When `--valid-out` is set, each validation non-blank line that is not
held-out is written with a trailing LF while scanning the input, without
buffering the whole corpus. `--valid-out` requires `--valid-mod > 0`. A
validation split that exactly matches the held-out split modulus and salt is
rejected. `sentences_train` excludes both held-out and validation lines.

Held-out lines are counted in `sentences_heldout`, are skipped by both the
vocabulary and n-gram counting passes, and are never tokenized for counting.
When `--holdout-out` is set, each held-out non-blank line is written with a
trailing LF while scanning the input, without buffering the whole corpus.
`--holdout-out` requires `--holdout-mod > 0`. Held-out and validation counts
and split configuration are recorded in metadata.

## Generation and pruning

The generator makes two streaming passes over the input (plus an optional
held-out copy pass). Memory is bounded by the table caps; the model never
accumulates an unbounded map of all n-grams or the full corpus. The caps still
cost real memory (`Map<str,u64>` candidates, `Map<u64,u64>` bigram/trigram
counters and their prune copies), so `--max-rss-mb` provides a hard process RSS
guard checked at pass boundaries, every 256 lines, during pruning and row
construction, and around encoding. The summary reports `peak_rss_bytes` in the
CLI output without changing model bytes or metadata. The streaming/partitioned
design for larger NEWSru corpora and the sizing audit are in
[memory-architecture.md](memory-architecture.md).

1. Pass 1 counts canonical unigram candidates and ORs surface flags in
   `Map<str,u64>` (packed count and flag bits). When the map exceeds
   `max_vocab_candidates`, it is cleared and rebuilt with the top
   `floor(cap / 2)` entries ordered by count descending, then word byte order
   ascending.
2. Final vocabulary selection sorts candidates by count descending, then word
   byte order ascending, takes the first `vocab_size`, and then re-sorts the
   retained words by byte order ascending. Real ids are `3..V+2` in that order.
   Real vocabulary above 1000000 words is rejected.
3. Pass 2 maps canonical tokens to 20-bit-safe ids; special ids `0..2` and real
   ids fit in 20 bits (`MAX_VOCAB + 3 <= 2^20`). Counts use flat 64-bit keys:
   - bigram: `(w1 << 20) | w2`
   - trigram: `(w1 << 40) | (w2 << 20) | w3`

   Each map is bounded by its cap. When a map exceeds its cap it is cleared
   and rebuilt with the top `floor(cap / 2)` entries ordered by count
   descending, then unsigned key ascending. Pruning is deterministic because
   both sort keys are total orders.
4. For every bigram or trigram context, entries are ordered by count
   descending, then continuation word id ascending (canonical byte order). The
   first `top_k_*` entries form the row. The row probability denominator is
   the sum of all counted continuations in that context, including entries
   dropped by top-K pruning.
5. Row continuations and vocabulary arrays are emitted in id/context order.
   The same input, flags, salt, and code version always produce identical
   bytes.

## Size budgets

The target for a language pack is 2 to 6 MB before any external compression.
With 50000 real vocabulary words, top-K bigram 6, and top-K trigram 4, a
typical model is roughly:

| Section | Typical size |
|---|---|
| Header, section directory and metadata | under 2 KB |
| Front-coded vocabulary (50k words) | 250 to 450 KB |
| Unigram costs, backoff and flags | about 200 KB |
| Bigram rows and entries | 1.0 to 2.0 MB |
| Trigram rows and entries | 1.5 to 3.5 MB |
| Total | 3 to 6 MB |

Front coding, delta context/word ids, and varints keep rows compact. If a
model is over budget, reduce `--vocab-size`, `--top-k-bigram`, or
`--top-k-trigram`, tighten the bounded caps, or use `--max-bytes` and
`--max-rss-mb` as hard build guards. Small or empty corpora produce
proportionally smaller files.

## Binary layout

All fixed-width integers are little-endian. `varint` is canonical unsigned
LEB128: groups of 7 bits, least significant group first, high bit set on all
but the last byte, at most 10 bytes, the 10th byte at most `0x01`, and no
overlong encoding (a multi-byte varint whose final byte has zero payload bits
is rejected). A decoder rejects any malformed or non-canonical varint.

### Header (16 bytes)

| Offset | Size | Field |
|---|---|---|
| 0 | 4 | magic ASCII `BKLM` (`0x42 0x4b 0x4c 0x4d`) |
| 4 | 2 | `u16` version = `1` |
| 6 | 2 | `u16` flags = `1` (`HAS_META`; all other bits reserved) |
| 8 | 4 | `u32` payload length in bytes |
| 12 | 4 | `u32` CRC-32 of the payload |
| 16 | payload_len | payload with section directory and sections |

CRC-32 is CRC-32/ISO-HDLC (reflected polynomial `0xEDB88320`, initial value
`0xFFFFFFFF`, final xor `0xFFFFFFFF`). The check vector for ASCII `123456789`
is `0xCBF43926`. The payload length must equal `file_len - 16` and must not
exceed 64 MiB. The checksum covers bytes `16..16 + payload_len` only.

### Payload section directory

The payload starts with a fixed little-endian directory:

```text
u32 section_count                         (must be 5)
repeat section_count (12 bytes each):
  u16 section_id                          (1..5, ascending exactly once)
  u16 reserved                            (must be 0)
  u32 offset                              (relative to payload start)
  u32 length                              (non-zero)
```

Section ids and order are fixed: `1` metadata, `2` vocabulary, `3` unigrams,
`4` bigrams, `5` trigrams. Offsets must start at 64 (the directory size) and
be contiguous with no gaps; the final section must end exactly at
`payload_len`, so trailing bytes are rejected. Future bounded additions (for
example optional 4-grams) require a new format version or an explicitly
documented optional section id; v1 accepts exactly these five sections.

Each section is a byte slice inside the payload and its parser must consume its
declared length exactly.

### 1. Metadata table (section id 1)

```text
varint entry_count              (0..256)
repeat entry_count:
  varint key_len                (1..64)
  bytes  key                    (UTF-8)
  varint value_len              (0..4096)
  bytes  value                  (UTF-8)
```

Entries are sorted by key byte order (`std.text.cmp`) and keys are unique.
Keys and values are UTF-8. Unknown keys are allowed and exposed by the
reference decoder. Keys supplied by `--meta` must be 1..64 lowercase ASCII
letters, digits, `.`, `_`, or `-`, must not duplicate another key, and must not
use a reserved key.

The generator writes these reserved keys, with unsigned integers in decimal:
`format` (`BKLM1` or `BKLM2`), `lang` (`ru` or `en`), `tokenizer` (`bklm-tokenize-v1`),
`normalizer` (`lowercase-internal-connectors-fold-e-ru`), `quantization`
(`cost_q16_log2_q10_backoff_q8` for v1, `cost_q8_scale64_backoff_q8_unigram_q8_scale128_v2`
for v2), `bos_token` (`<s>`), `eos_token` (`</s>`),
`unk_token` (`<unk>`), `context_policy` (`bos-eos-unk-v1`), `yo_policy`
(`fold-e` for `ru`, `keep` otherwise), `flags_policy` (`case+yo-v1`),
`vocab_limit`, `vocab_count` (real words only), `top_k_bigram`,
`top_k_trigram`, `heldout_mod`, `heldout_salt`, `heldout_path` (empty when
absent), `validation_mod`, `validation_salt`, `validation_path` (empty when
absent; the four validation metadata keys are emitted only when a validation
split is configured), `sentences_total`, `sentences_train`, `sentences_heldout`,
`sentences_validation` (when validation is configured), `tokens_train`, `tokens_vocab` (sum of retained real word counts),
`bigram_rows`, `bigram_entries`, `trigram_rows`, `trigram_entries`,
`max_vocab_candidates`, `max_bigram_entries`, `max_trigram_entries`,
`max_bytes`, and `prune_policy` (`deterministic-half-v1`).

### 2. Front-coded vocabulary (section id 2)

This section stores only real vocabulary words. Special token ids 0, 1, 2 are
implicit and prepended by the decoder; real word at front-coded index `i` has
id `3 + i`.

```text
varint vocab_count              (0..1000000 real words)
varint restart_interval         (must be 16)
varint restart_count            (must be ceil(vocab_count / 16), 0 if empty)
varint word_data_len
restart_count * varint offset   (byte offset into word_data)
word_data_len bytes of word entries
```

Restart offsets are strict ascending; the first is 0 and each offset is less
than `word_data_len`. Real words are sorted strictly ascending by canonical
key UTF-8 byte order (which equals code point order).

Word entries are decoded sequentially from offset 0 to `word_data_len`. Each
entry is:

```text
varint shared_prefix_bytes
varint suffix_len               (1..256)
suffix_len bytes suffix
```

The reconstructed word is `previous_word[0..shared_prefix_bytes]` concatenated
with `suffix_bytes`. The result must be valid UTF-8, non-empty, at most 256
bytes, and strictly greater than the previous real word. Entry index 0 and
every entry at a restart interval boundary must have `shared_prefix_bytes == 0`.
For every other entry, `shared_prefix_bytes` must equal the longest common
byte prefix length of the previous word and the reconstructed word. Because
prefix sharing is by bytes, a suffix may begin in the middle of a UTF-8 code
point; only the reconstructed word must be valid UTF-8. The entries must
consume `word_data_len` exactly.

### 3. Unigram table (section id 3)

```text
varint unigram_count            (must equal vocab_count + 3)
repeat unigram_count:
  varint cost_q16               (0..65535)
  u8     backoff_q8             (1..255; 255 means 1.0)
  u8     flags                  (bits 0..1 only; 0 for special ids)
```

Entries align with total vocabulary ids: entries `0..2` are BOS, EOS, UNK
(with zero flags), then real words sorted by canonical key. `cost_q16` is the
quantized negative log2 probability with scale 1024:
`probability = 2^(-cost_q16 / 1024)`. `backoff_q8` is the backoff weight for
the word as a bigram context, `weight = backoff_q8 / 255`. A word with no
bigram row uses 255. `flags` carries ORed `TOKEN_FLAG_CAPITALIZED` and
`TOKEN_FLAG_YO` surface bits for real words; reserved bits 2..7 must be zero.

The unigram denominator is `tokens_train + 2 * segments_train`, covering real
tokens, UNK, and one BOS and EOS per non-empty sentence segment. The unigram
accounting is therefore explicit: retained real word counts plus UNK count
equals `tokens_train`, plus BOS and EOS counts.

### 4. Bigram table (section id 4)

```text
varint row_count                (<= vocab_count + 3 and <= 1000000)
repeat row_count:
  varint context_delta
  varint continuation_count     (1..256)
  repeat continuation_count:
    varint word_delta
    varint cost_q16             (0..65535)
```

Rows are sorted by context id ascending. Context ids include special ids and
real ids, and must be less than `vocab_count + 3`. The first row stores its
context id as an absolute value; later rows store a positive delta from the
previous context id. `context_delta` must be non-zero for rows after the first.

Within a row, continuations are sorted by word id ascending. The first
continuation stores its word id as an absolute value; later continuations
store a positive delta. Word ids must be less than total ids (`vocab_count + 3`).
`cost_q16` is computed from the retained continuation count over the full
pre-top-K context total.

### 5. Trigram table (section id 5)

```text
varint row_count                (<= 1000000)
repeat row_count:
  varint context_delta          (u64 packed pair key)
  u8     backoff_q8
  varint continuation_count     (1..256)
  repeat continuation_count:
    varint word_delta
    varint cost_q16             (0..65535)
```

A trigram context key is `(w1 << 32) | w2` using 32-bit halves, with both ids
including special ids less than `vocab_count + 3`. Rows are sorted by this
packed key ascending. The first row stores the absolute key; later rows store
a positive delta from the previous key, with overflow rejected. Continuations
use the same absolute first word id, positive later deltas, ascending word
ids, and cost encoding as the bigram table. `backoff_q8` is the row backoff
weight for backing off to the bigram table.

### BKLM v2 packed layout

BKLM v2 keeps the v1 header shape, five-section directory, metadata table,
front-coded vocabulary section, row ordering, word delta encoding and
backoff semantics, but packs the numeric sections more tightly. The header
version is `2` and flags are still `1` (`HAS_META`); metadata `format` is
`BKLM2` and `quantization` is
`cost_q8_scale64_backoff_q8_unigram_q8_scale128_v2`.

Bit streams are little-endian bits inside bytes (low bit first). Unused high
bits of the final byte of every bit stream must be zero. A row count or packed
value is never zero-extended with overlong bytes; counts are stored as
`continuation_count - 1` in the section's `count_bits` width, and
`count_bits` is `1` when every row has one continuation.

Unigram section v2 (section id 3):

```text
varint unigram_count            (must equal vocab_count + 3)
repeat unigram_count:
  u8 cost_u8                    (255 = cost_q16 65535 sentinel; otherwise cost/128, rounded)
  u8 backoff_q8
ceil(unigram_count * 2 / 8) bytes packed flags (2 bits per id, 0..3)
```

`cost_q16 = cost_u8 * 128` except sentinel `255 -> 65535`; values at least
`254 * 128` clamp to `254`. Special ids have zero flags. This keeps the
maximum observed unigram costs (about 21,312 q16) within one byte at 0.125-bit
precision.

Bigram section v2 (section id 4):

```text
varint row_count
u8 count_bits                   (1..8; encodes continuation_count - 1)
ceil(total_ids / 8) bytes       dense context presence bitmap (bit ctx = row exists)
ceil(row_count * count_bits / 8) bytes packed counts
repeat rows in ascending context:
  repeat continuation_count:
    varint word_delta           (first absolute, later positive delta)
    u8 cost_u8                  (cost_q16 / 64, rounded; 0..255 -> 0..16320)
```

The decoder derives contexts from set bits in the bitmap in ascending order,
so no context deltas are stored. Bitmap popcount must equal `row_count`.

Trigram section v2 (section id 5):

```text
varint row_count
u8 count_bits                   (1..8; encodes continuation_count - 1)
row_count bytes backoff_q8
ceil(row_count * count_bits / 8) bytes packed counts
repeat rows in ascending packed context key:
  row context:
    first row:  varint w1, varint w2
    later row:  varint tag
                tag == 0: varint w1_delta (>0), varint w2 (absolute)
                tag > 0:  same w1 as previous row, w2 = prev_w2 + tag
  repeat continuation_count:
    varint word_delta
    u8 cost_u8
```

The split context encoding avoids 64-bit packed-key deltas when a row changes
`w1`, while same-`w1` rows store only the positive `w2` delta. Row keys must
be strictly ascending and both ids must be below `total_ids`. Cost bytes use
the same scale-64 rounding as bigrams. Backoff remains a full 8-bit q8 value
in this version; 4-bit log quantization is a separate future experiment, not
part of BKLM v2.

### BKLM v3 smoothed layout

BKLM v3 keeps the 16-byte header (version `3`, flags `1`), the v2 packed
sections 1..5 and the same directory entry size, but the directory has six
sections (ids `1..6`) and payload starts with `SECTION_DIR_BYTES_V3 = 76`
bytes (`4 + 6 * 12`). Metadata `format` is `BKLM3`, `quantization` is
`cost_q8_scale64_backoff_q8_unigram_q8_scale128_class_q8_scale64_v3`,
`smoothing` is `interpolated-absolute-kn-v1`, and `class_policy` is
`morph-suffix-class-v1`. Required v3 keys also include `class_rules`,
`class_rule_count`, `class_count` (`16`), `class_endings` (`3`),
`class_weight_bigram_q8`, `class_weight_trigram_q8`, `class_oov_mass_q8`,
`discount_bigram_q16` and `discount_trigram_q16`. Metadata keys are sorted.

Sections 1..5 have the same byte layout as v2, with v3 value meanings:

- Unigram probability `P1(w)` is a continuation-count Kneser-Ney estimate:
  `cont[w]` is the number of distinct retained bigram contexts before `w`,
  and `P1(w) = (cont[w] + 0.02) / (sum(cont) + 0.02 * total_ids)` quantized to
  the unigram q8/scale-128 log2 cost.
- Bigram row backoff byte stores the interpolation weight
  `lambda2(w1) = 1 - sum_kept((c - D2) / row_total)` quantized q8 (minimum 1),
  where `D2` is the estimated or configured absolute discount. A retained
  bigram cost stores `P2 = (c - D2) / row_total + lambda2 * B2lower`, where
  `B2lower` mixes the class bigram distribution and `P1` (see below).
- Trigram row backoff byte stores `lambda3(w1,w2)` analogously, and a retained
  trigram cost stores `P3 = (c - D3) / row_total + lambda3 * B3lower`, where
  `B3lower` mixes the class trigram distribution with the full bigram
  probability `P2`. Row-absent trigram contexts use `B3lower` directly
  (`lambda3 = 1`); row-absent bigram contexts use `B2lower` directly.
- Costs are quantized with the same scale-64 q8 row encoding as v2.

Class section (id 6) layout:

```text
varint class_count              (16)
varint ending_count             (3)
varint class_name_count         (16)
repeat class_name_count:
  varint name_len               (1..32)
  name bytes                    UTF-8
u8 weight_bigram_q8             (1..255)
u8 weight_trigram_q8            (1..255)
u8 oov_mass_q8                  (0..255)
16 bytes  class_unigram_cost_q8     P(class)
256 bytes class_bigram_cost_q8      P(class_next | class_prev)
4096 bytes class_trigram_cost_q8    P(class_next | class_prev2, class_prev1)
ceil(total_ids * 4 / 8) bytes packed word_class ids (4 bits per id, low nibble first)
varint rule_count               (<= 256)
repeat rule_count in longest-suffix-first order:
  u8 class_id
  u8 min_len
  u8 suffix_len                 (1..32)
  suffix bytes                  UTF-8
```

Class ids `0..14` are `base * 3 + ending_group` for bases
`other=0, noun=1, verb=2, adj=3, adv=4`; id `15` is reserved for special
tokens. Ending groups are language-specific coarse endings (`ru`:
consonant/vowel/soft; `en`: other/s/dy). A class cost byte decodes as
`2^(-byte / 16)` (q8 log2 cost at scale 64). Rules come from the authored
clean-room `data/open_morphology/{ru,en}_rules.tsv` tables when
`--morphology-dir` is set, otherwise from a small built-in subset of the same
suffixes; the source tag is stored in metadata `class_rules`
(`morphology-rules-v1` or `builtin-suffix-v1`). Rules are deduplicated by
suffix and ordered by descending UTF-8 suffix length then byte order.

Class backoff is fully determined by the stored tables. For known word `w`,
class `c`, unigram `P1(w)`, class unigram `Pclass1(c)`, and class
conditionals `Pclass2`, `Pclass3` decoded from the class costs:

```text
within(w) = min(1, P1(w) / Pclass1(c))
B2lower(w | w1) = mu2 * Pclass2(c | class(w1)) * within(w) + (1 - mu2) * P1(w)
B3lower(w | w1, w2) = mu3 * Pclass3(c | class(w2), class(w1)) * within(w)
                      + (1 - mu3) * P2(w | w1)
```

where `mu2 = weight_bigram_q8 / 255` and `mu3 = weight_trigram_q8 / 255`.
Class distributions are trained from the retained bigram/trigram counts with
Dirichlet smoothing toward the lower-order class distribution (prior strength
8.0 for bigrams and trigrams; class unigram floor 0.0005). For an OOV
candidate (canonical key not in vocabulary), the suffix rules classify it and
the runtime uses a bounded prior
`min(0.002, (oov_mass_q8 / 255) * Pclass_context(c))`, where `Pclass_context`
is the class trigram conditional when a previous word exists, otherwise the
class bigram conditional; the prior is positive and capped instead of zero.
No raw corpus text, user text or rule references to private data are stored.

### Quantization and backoff

For a count `c` and denominator `total`:

```text
cost_q16 = clip(round(-log2(c / total) * 1024), 0, 65535)
```

with `c == 0` or `total == 0` encoding 65535, and `c >= total` encoding 0.
Probability decoding is `2^(-cost_q16 / 1024)`.

For a context with denominator `total` and retained continuation count sum
`kept`:

```text
if total == 0: backoff_q8 = 255
left = total - min(kept, total)
q = (255 * (left + 1) + (total + 2) / 2) / (total + 2)   // integer floor
backoff_q8 = clamp(q, 1, 255)
```

Scoring rules implied by the stored data:

- `P1(w) = 2^(-unigram[w].cost_q16 / 1024)`.
- `P2(w2|w1) = stored bigram cost probability` when the bigram row for `w1`
  contains `w2`; otherwise `backoff_q8[w1] / 255 * P1(w2)`.
- `P3(w3|w1,w2) = stored trigram cost probability` when the trigram row for
  `(w1,w2)` contains `w3`; otherwise `row.backoff_q8 / 255 * P2(w3|w2)`.
  When the trigram row is absent, `P3(w3|w1,w2) = P2(w3|w2)`.

## Runtime integration and non-goals

User and learned history remains a separate runtime layer; BKLM files store
only the packaged model. The runtime scorer exposes probability and cost
components for every layer so next-word ranking can combine Q6 scores with
dictionary, user-history and blocked-word policy. Runtime loading, status
classification, the `context_model` flag, ranking integration and diagnostics
are described in [context-lm-runtime.md](context-lm-runtime.md).

The current committed RU/EN models, their sizes and SHA-256 hashes are listed
in [q6-public-data.md](q6-public-data.md).
The decoder rejects malformed files and returns no model; consumers check
metadata values such as `format` and `lang` before use. Runtime loading accepts
all three header versions: v1, v2 and v3 decode to the same `BkLmModel`
scoring structure (`classes` is empty for v1/v2). BKLM v1/v2/v3 do not persist
learned updates and do not define 4-grams.

### Empty model behavior

An empty corpus produces a valid model with `vocab_count = 0`, three special
unigram entries (`<s>`, `</s>`, `<unk>`) at cost 65535 with backoff 255, and
zero bigram/trigram rows. This keeps the format total and self-describing.

## Rejection rules

A decoder must reject a file (return no model and never index out of bounds)
when any of these hold:

- File length is below the 16-byte header, magic/version/flags mismatch, the
  header payload length does not equal `file_len - 16`, payload exceeds 64 MiB
  or is smaller than the section directory, or the CRC-32 does not match.
- Any varint is truncated, overflows 64 bits, or is non-canonical.
- Section directory count is not 5 (v1/v2) or 6 (v3), ids/reserved/offsets/
  lengths are not the exact contiguous layout described above, or the final
  offset does not equal `payload_len`.
- Metadata count exceeds 256, key/value lengths exceed their limits, bytes are
  not UTF-8, keys are duplicated, or keys are not strictly ascending.
- Vocabulary count exceeds 1000000, restart interval is not 16, restart count
  or offsets are inconsistent, word data is truncated or has trailing bytes,
  shared prefixes are non-canonical or too long, a suffix is empty, a
  reconstructed word is invalid UTF-8 or over 256 bytes, or real words are not
  strictly ascending.
- Unigram count differs from `vocab_count + 3`, a cost exceeds 65535, a
  cost/backoff/flags byte is missing, reserved flag bits are set, or a special
  id has non-zero flags.
- Bigram row count exceeds total ids or 1000000, context deltas are zero for
  later rows or out of range, row ordering is not strict ascending,
  continuation count is zero or above 256, continuation word ids are
  non-increasing or out of range, or cost exceeds 65535.
- Trigram row count exceeds 1000000, context keys overflow, are not strictly
  ascending, or contain a word id outside total ids, backoff byte is missing,
  or continuations fail the same checks as bigrams.
- v3 class section fails validation: class/ending/name counts are not 16/3/16,
  names are empty or over 32 bytes, weights are zero, cost table bounds are
  wrong, packed word classes contain an id >= 16, bit padding is non-zero,
  rules exceed 256 or have class id >= 16, zero min_len or suffix, are not
  ordered longest-first, or trailing bytes remain; v3 metadata misses the
  required `BKLM3`/quantization/smoothing/class policy values.
- Any payload bytes remain after the trigram table or outside section bounds.
- v2 only: a count-width byte is outside `1..8`, a padding bit in a bitmap or
  packed-count stream is set, bitmap popcount differs from `row_count`,
  unigram flags reserve bits or set special-id flags, a split-context tag is
  inconsistent with strict key ordering, a word id or continuation count is
  out of range, or any section does not end exactly at its directory boundary.
  A v1 header payload presented with version 2 is rejected as malformed rather
  than misdecoded.

The reference decoder checks structural invariants, section boundaries, and
the checksum. Required metadata keys are written by the generator; small test
models may carry only a subset, so consumers that need semantic metadata (for
example `format` or `lang`) should read it via metadata lookup and reject
unexpected values.

The reference decoder expands bigram and trigram rows into flat CSR tables
(`contexts`, `offsets`, `words`, `costs`, plus trigram `backoffs`) without
changing the encoded file. The production runtime validates the same sections
and retains the encoded image with compact source-range indexes, decoding
vocabulary and row entries on demand instead of expanding those tables. Both
paths share the same validation rules, and encoding iterates the flat arrays,
so round-tripped bytes stay identical.
