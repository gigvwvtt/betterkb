# BKLM v1 context language model format

BKLM v1 is the compact binary format written by the host CLI command
`betterkb gen-ngrams`. It stores a pruned unigram/bigram/trigram word model
for Russian or English with deterministic ordering, checksum validation, and
backoff. The generator is a host-only Blood tool. Android runtime loading and
scoring integration are out of scope for this change.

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
| `--out FILE` | required | output BKLM v1 binary |
| `--vocab-size N` | 50000 | maximum retained vocabulary size |
| `--top-k-bigram N` | 6 | maximum bigram continuations per context |
| `--top-k-trigram N` | 4 | maximum trigram continuations per context |
| `--holdout-mod N` | 0 | stable hash split modulus, `0` disables held-out |
| `--holdout-salt TEXT` | empty | salt included in the sentence hash |
| `--holdout-out FILE` | none | write held-out source lines to this file |
| `--max-vocab-candidates N` | auto | bounded candidate table cap (`0` = auto) |
| `--max-bigram-entries N` | auto | bounded bigram table cap (`0` = auto) |
| `--max-trigram-entries N` | auto | bounded trigram table cap (`0` = auto) |
| `--max-bytes N` | 0 | fail if encoded size exceeds N (`0` = off) |
| `--meta KEY=VALUE` | none | repeatable extra metadata; lowercase ASCII key |

Auto caps are deterministic from the requested values:

- `max(100000, vocab_size * 8)` candidate words
- `max(250000, vocab_size * top_k_bigram * 4)` bigram entries
- `max(500000, vocab_size * top_k_trigram * 8)` trigram entries

The generator returns a nonzero exit code with a message on stdout/stderr for
missing or unknown flags, invalid flag values, unreadable input, invalid UTF-8,
or an input line over 1048576 bytes. Empty or whitespace-only input is valid
and produces a well-formed model with zero vocabulary and zero n-gram rows.

## Tokenization and normalization

Each input line is one sentence. Lines are split on LF; one trailing CR before
LF or at ASCII EOF is removed. Blank lines (`trim().is_empty()`) are ignored
and do not contribute to sentence counts or held-out output. Non-blank lines
are counted as sentences even if they contain no word tokens.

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
- Tokens are stored as their normalized lowercase strings. There is no capital
  restoration table and no `<unk>` token. In the counting pass, an out-of-
  vocabulary token resets the bigram/trigram context.

## Deterministic held-out split

The split is decided per non-blank line from the raw line bytes (without the
line ending) before any token counting:

1. Start `h = 14695981039346656037` (FNV-1a 64 offset basis) and prime
   `1099511628211`.
2. For each UTF-8 byte of `--holdout-salt`: `h = (h xor byte) * prime`.
3. Feed the single byte `0x1f`.
4. For each UTF-8 byte of the raw line: `h = (h xor byte) * prime`.
5. Finalize with `h = mix64(h)`, where `mix64` is Blood's
   `std.hash.mix64` (MurmurHash3 64-bit finisher):
   `h ^= h >> 33; h *= 0xff51afd7ed558ccd; h ^= h >> 33; h *= 0xc4ceb9fe1a85ec53; h ^= h >> 33`.
6. The line is held out when `holdout_mod > 0` and `h % holdout_mod == 0`.

Held-out lines are counted in `sentences_heldout`, are skipped by both the
vocabulary and n-gram counting passes, and are never tokenized for counting.
When `--holdout-out` is set, each held-out non-blank line is written with a
trailing LF while scanning the input, without buffering the whole corpus.
`--holdout-out` requires `--holdout-mod > 0`. Held-out counts and the split
configuration are recorded in metadata.

## Generation and pruning

The generator makes two streaming passes over the input (plus an optional
held-out copy pass). Memory is bounded by the table caps; the model never
accumulates an unbounded map of all n-grams.

1. Pass 1 counts unigram candidates in `Map<str,u64>`. When the map exceeds
   `max_vocab_candidates`, it is cleared and rebuilt with the top
   `floor(cap / 2)` entries ordered by count descending, then word byte order
   ascending.
2. Final vocabulary selection sorts candidates by count descending, then word
   byte order ascending, takes the first `vocab_size`, and then re-sorts the
   retained words by byte order ascending. Vocabulary ids are `0..V-1` in that
   sorted order. Words above 1000000 are rejected for id packing.
3. Pass 2 maps vocabulary tokens to 20-bit ids. Counts use flat 64-bit keys:
   - bigram: `(w1 << 20) | w2`
   - trigram: `(w1 << 40) | (w2 << 20) | w3`

   Each map is bounded by its cap. When a map exceeds its cap it is cleared
   and rebuilt with the top `floor(cap / 2)` entries ordered by count
   descending, then unsigned key ascending. Pruning is deterministic because
   both sort keys are total orders.
4. For every bigram or trigram context, entries are ordered by count
   descending, then continuation word id ascending (which is word byte
   order). The first `top_k_*` entries form the row. The row probability
   denominator is the sum of all counted continuations in that context,
   including entries dropped by top-K pruning.
5. Row continuations and vocabulary arrays are emitted in id/context order.
   The same input, flags, salt, and code version always produce identical
   bytes.

## Size budgets

The target for a language pack is 2 to 6 MB before any external compression.
With 50000 vocabulary, top-K bigram 6, and top-K trigram 4, a typical model is
roughly:

| Section | Typical size |
|---|---|
| Header and metadata | under 1 KB |
| Front-coded vocabulary (50k words) | 250 to 450 KB |
| Unigram costs and backoff | about 150 KB |
| Bigram rows and entries | 1.0 to 2.0 MB |
| Trigram rows and entries | 1.5 to 3.5 MB |
| Total | 3 to 6 MB |

Front coding, delta context/word ids, and varints keep rows compact. If a
model is over budget, reduce `--vocab-size`, `--top-k-bigram`, or
`--top-k-trigram`, tighten the bounded caps, or use `--max-bytes` as a hard
build guard. Small or empty corpora produce proportionally smaller files.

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
| 16 | payload_len | payload sections below |

CRC-32 is CRC-32/ISO-HDLC (reflected polynomial `0xEDB88320`, initial value
`0xFFFFFFFF`, final xor `0xFFFFFFFF`). The check vector for ASCII `123456789`
is `0xCBF43926`. The payload length must equal `file_len - 16` and must not
exceed 64 MiB. The checksum covers bytes `16..16 + payload_len` only.

The payload is the concatenation of five sections, with no padding and no
trailing bytes.

### 1. Metadata table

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

`format` (`BKLM1`), `lang` (`ru` or `en`), `tokenizer` (`bklm-tokenize-v1`),
`normalizer` (`lowercase-internal-connectors`), `quantization`
(`cost_q16_log2_q10_backoff_q8`), `vocab_limit`, `vocab_count`,
`top_k_bigram`, `top_k_trigram`, `heldout_mod`, `heldout_salt`,
`heldout_path` (empty when absent), `sentences_total`, `sentences_train`,
`sentences_heldout`, `tokens_train`, `tokens_vocab`,
`bigram_rows`, `bigram_entries`, `trigram_rows`, `trigram_entries`,
`max_vocab_candidates`, `max_bigram_entries`, `max_trigram_entries`,
`max_bytes`, and `prune_policy` (`deterministic-half-v1`).

`tokens_train` counts every token in training lines. `tokens_vocab` is the sum
of unigram counts for retained vocabulary words.

### 2. Front-coded vocabulary

```text
varint vocab_count              (0..1000000)
varint restart_interval         (must be 16)
varint restart_count            (must be ceil(vocab_count / 16), 0 if empty)
varint word_data_len
restart_count * varint offset   (byte offset into word_data)
word_data_len bytes of word entries
```

Restart offsets are strict ascending; the first is 0 and each offset is less
than `word_data_len`. Words are sorted strictly ascending by UTF-8 byte order
(which equals code point order).

Word entries are decoded sequentially from offset 0 to `word_data_len`. Each
entry is:

```text
varint shared_prefix_bytes
varint suffix_len               (1..256)
suffix_len bytes suffix
```

The reconstructed word is `previous_word[0..shared_prefix_bytes]` concatenated
with `suffix_bytes`. The result must be valid UTF-8, non-empty, at most 256
bytes, and strictly greater than the previous word. Entry index 0 and every
entry at a restart interval boundary must have `shared_prefix_bytes == 0`.
For every other entry, `shared_prefix_bytes` must equal the longest common
byte prefix length of the previous word and the reconstructed word. Because
prefix sharing is by bytes, a suffix may begin in the middle of a UTF-8 code
point; only the reconstructed word must be valid UTF-8. The entries must
consume `word_data_len` exactly.

### 3. Unigram table

```text
varint unigram_count            (must equal vocab_count)
repeat unigram_count:
  varint cost_q16               (0..65535)
  u8     backoff_q8             (1..255; 255 means 1.0)
```

Entries align with vocabulary ids. `cost_q16` is the quantized negative log2
probability with scale 1024: `probability = 2^(-cost_q16 / 1024)`.
`backoff_q8` is the backoff weight for the word as a bigram context,
`weight = backoff_q8 / 255`. A word with no bigram row uses 255.

### 4. Bigram table

```text
varint row_count                (<= vocab_count and <= 1000000)
repeat row_count:
  varint context_delta
  varint continuation_count     (1..256)
  repeat continuation_count:
    varint word_delta
    varint cost_q16             (0..65535)
```

Rows are sorted by context word id ascending. The first row stores its context
id as an absolute value; later rows store a positive delta from the previous
context id. `context_delta` must be non-zero for rows after the first, and the
context id must be less than `vocab_count`.

Within a row, continuations are sorted by word id ascending. The first
continuation stores its word id as an absolute value; later continuations
store a positive delta. Word ids must be less than `vocab_count`. `cost_q16` is
computed from the retained continuation count over the full pre-top-K context
total.

### 5. Trigram table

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
less than `vocab_count`. Rows are sorted by this packed key ascending. The
first row stores the absolute key; later rows store a positive delta from the
previous key, with overflow rejected. Continuations use the same absolute
first word id, positive later deltas, ascending word ids, and cost encoding as
the bigram table. `backoff_q8` is the row backoff weight for backing off to
the bigram table.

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

## Rejection rules

A decoder must reject a file (return no model and never index out of bounds)
when any of these hold:

- File length is below the 16-byte header, magic/version/flags mismatch, the
  header payload length does not equal `file_len - 16`, payload exceeds 64 MiB,
  or the CRC-32 does not match.
- Any varint is truncated, overflows 64 bits, or is non-canonical.
- Metadata count exceeds 256, key/value lengths exceed their limits, bytes are
  not UTF-8, keys are duplicated, or keys are not strictly ascending.
- Vocabulary count exceeds 1000000, restart interval is not 16, restart count
  or offsets are inconsistent, word data is truncated or has trailing bytes,
  shared prefixes are non-canonical or too long, a suffix is empty, a
  reconstructed word is invalid UTF-8 or over 256 bytes, or words are not
  strictly ascending.
- Unigram count differs from vocabulary count, a cost exceeds 65535, or a
  cost/backoff byte is missing.
- Bigram row count exceeds vocabulary count or 1000000, context deltas are
  zero for later rows or out of range, row ordering is not strict ascending,
  continuation count is zero or above 256, continuation word ids are
  non-increasing or out of range, or cost exceeds 65535.
- Trigram row count exceeds 1000000, context keys overflow, are not strictly
  ascending, or contain a word id outside the vocabulary, backoff byte is
  missing, or continuations fail the same checks as bigrams.
- Any payload bytes remain after the trigram table.

The reference decoder checks structural invariants and the checksum. Required
metadata keys are written by the generator; small test models may carry only a
subset, so consumers that need semantic metadata (for example `format` or
`lang`) should read it via metadata lookup and reject unexpected values.

## Deferred work

Runtime loading, scoring, user-history updates, and server integration are
intended for a later change. The current module exposes byte encode/decode,
validation, metadata lookup, vocabulary lookup, and unigram/bigram/trigram
probability helpers for tests and future integration.
