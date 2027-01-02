# Context-LM corpus data (Tatoeba RU/EN)

This document defines the manual, reproducible Tatoeba pipeline that feeds the
Q6 context-LM generator. Corpus acquisition is offline/manual. The repository
does not contain the Tatoeba training corpus or prepared pipeline files, and PR
CI does not download or parse it. A small frozen report-only held-out sample
for external next-word evaluation is committed under
`pkg/kb/eval/fixtures/external/` with per-row authors, CC BY 2.0 FR license
text, notice and manifest hashes; see [eval.md](eval.md).

All heavy work (TSV parsing, language filtering, validation, sentence
extraction, attribution and metadata writing) runs in Blood under
`pkg/kb/corpus_prep/`. Shell is limited to network fetch, compressed-artifact
size/SHA-256 verification, and `bzip2 -dc` piping into the Blood CLI. There are
no Python preprocessing scripts. The generated RU/EN models and attribution
files are committed under `data/public/q6/`; their sizes, hashes and counts are
in [q6-public-data.md](q6-public-data.md). BKLM v3 generation additionally
reads only the authored clean-room suffix rule tables in `data/open_morphology/`
through `--morphology-dir data/open_morphology`; no corpus text or private
vocabulary is added to those tables.

## Source and license findings

Official source pages and files checked on 2027-01-01:

- Download page: <https://tatoeba.org/en/downloads>
- Files: Tatoeba weekly exports, updated every Saturday at 06:30 UTC by
  overwriting the same URLs (rolling exports; no immutable snapshot URLs).
- License shown on the download page and Terms of Use: **CC BY 2.0 FR**
  (Creative Commons Attribution 2.0 France), with a subset also offered under
  CC0 1.0. The RU/EN detailed exports are treated as CC BY 2.0 FR.
- Official legal code (French authoritative text):
  <https://creativecommons.org/licenses/by/2.0/fr/legalcode.fr>.
  Local copy: `data/licenses/Tatoeba-CC-BY-2.0-FR.txt`.

The pipeline uses Tatoeba's per-language **Detailed Sentences** exports instead
of the all-language `sentences_detailed.tar.bz2`:

| File | URL | Last-Modified at pin | Compressed bytes / SHA-256 | Decompressed bytes / SHA-256 | Rows |
|---|---|---|---|---|---|
| RU | <https://downloads.tatoeba.org/exports/per_language/rus/rus_sentences_detailed.tsv.bz2> | Sat, 26 Dec 2026 06:36:55 GMT | 23,911,649 / `cfdecc586e863919f49cbcb641e7a34a8b7943fe5403767130be37a58464deca` | 152,366,338 / `4e5f97ac0b0914d3237ece89a03c7b6dcab06a8c2f9c8d9c6e11558fa54b175b` | 1,248,197 |
| EN | <https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences_detailed.tsv.bz2> | Sat, 26 Dec 2026 06:36:55 GMT | 35,065,217 / `5f86db739866d0b2950a3fe91bf8d1070843f5c1f9eaf8378eeb84c8877782f4` | 199,360,143 / `70420f5662fe17684ee0b13f913fd8c917a80504a281e8112e5cbfb3d5603a34` | 2,044,152 |

These per-language detailed files carry the same official 6-column schema as
the global detailed export and are much smaller than the all-language 1.4 GB
TSV. They still include the sentence author needed for attribution.

Official detailed-export schema (UTF-8 TSV, headerless, one row per sentence):

```text
sentence_id <TAB> lang <TAB> text <TAB> username <TAB> date_added <TAB> date_modified
```

- `lang` uses ISO 639-3: `rus` for Russian, `eng` for English.
- `username` is the sentence author. `\N` appears for deleted/unknown owners
  (44,334 EN rows and 48 RU rows at this pin); it is preserved verbatim in the
  attribution output.
- Dates use `YYYY-MM-DD HH:MM:SS` or `\N`. The pipeline ignores both date
  columns but requires exactly six tab-separated fields.
- Rows at this pin have LF line endings, no embedded tabs/newlines, no empty
  texts, no control characters, strictly increasing numeric IDs, and a trailing
  newline.

Pin file: `pkg/kb/corpus_prep/tatoeba.lock` (TSV `key<TAB>value`, comments with
`#`). It records URL, snapshot date (`2026-12-26`), Last-Modified, compressed
and decompressed byte sizes/SHA-256, and expected sentence counts. The
compressed SHA-256/size pins the downloaded `.bz2`; the decompressed SHA-256
pins the canonical LF TSV stream seen by the Blood parser.

## License and attribution obligations

Tatoeba text is CC BY 2.0 FR. Reusers must:

- credit Tatoeba with a link to <https://tatoeba.org> and mention CC BY 2.0 FR;
- attribute the author of each reused sentence (or provide a list of authors);
- indicate modifications (for this pipeline: language filtering and skipping
  malformed/empty/control rows);
- include the license notice or a link to
  <https://creativecommons.org/licenses/by/2.0/fr/> with any distribution.

The pipeline writes a per-sentence `sentence_id<TAB>username` attribution file
so every output line can be traced to its Tatoeba author. Keep the attribution
file, metadata, and license notice with any published derived corpus or
artifact. Audio is out of scope; its licenses differ and are not covered here.

## CLI contract

`betterkb prepare-corpus` streams input and never stores the whole TSV or all
sentences in memory.

```text
betterkb prepare-corpus --lang ru|en --in <decompressed.tsv|-> --out <sentences.txt>
  [--attribution <file>] [--meta <json>] [--lock <tatoeba.lock>]
  [--expect-sha256 <hex>] [--expect-count <n>]
```

- `--in` is a decompressed detailed TSV file, or `-` for stdin.
- `--out` is required and receives one accepted sentence per line in UTF-8,
  LF-terminated, preserving the original Tatoeba sentence text exactly (no
  trimming or tokenization), with no tabs/newlines inside a sentence.
- `--attribution` is optional; when given, writes one line per accepted sentence
  in the same order as `--out`: `sentence_id<TAB>username` (raw username,
  including `\N`; no header).
- `--meta` is optional; writes deterministic JSON metadata (no timestamps or
  input paths). It records format/corpus/source/license/attribution notice,
  language codes, lock provenance (`source_snapshot`, `source_url`,
  `source_last_modified`, `source_compressed_bytes`,
  `source_compressed_sha256`, `source_decompressed_bytes`),
  `input_sha256`, expected/verified SHA-256 and count fields, total/sentences,
  unique authors, first/last accepted sentence IDs, and skipped counts under
  `skipped` (`other_lang`, `malformed_rows`, `bad_utf8`, `bad_id`,
  `bad_author`, `empty_text`, `control_text`, `unsorted_or_duplicate_id`,
  `blank_lines`).
- `--lock` loads the pinned language entry, verifies the input canonical
  SHA-256 and accepted sentence count against the lock, and fills provenance in
  metadata. `--expect-sha256`/`--expect-count` add explicit checks; conflicting
  values against a lock fail.
- `--expect-sha256` uses the canonical TSV stream hash: each input row's bytes
  without its line terminator, followed by one LF. For the pinned LF exports
  this equals the decompressed file SHA-256 above; CRLF input normalizes to the
  same hash. The wrapper separately verifies the compressed `.bz2` size and
  SHA-256.

Processing rules, applied in this order per line:

1. Count every input line. Lines over 1,048,576 bytes fail with the line-limit
   error; a line with invalid UTF-8 increments `skipped.bad_utf8` and is
   skipped.
2. Empty lines increment `skipped.blank_lines` and are skipped.
3. Rows without exactly 6 tab-separated fields increment `skipped.malformed_rows`.
4. Rows whose `lang` is not `rus` (for `--lang ru`) or `eng` (for `--lang en`)
   increment `skipped.other_lang`.
5. IDs must parse as unsigned decimal integers (`skipped.bad_id` otherwise).
6. Authors must be non-empty after trimming and contain no control characters
   (`skipped.bad_author`). `\N` is accepted.
7. Text is preserved verbatim (no trimming or normalization). Empty or
   whitespace-only text increments `skipped.empty_text`; C0/C1 controls
   (U+0000..U+001F, U+007F..U+009F) and Unicode line/paragraph separators
   U+2028/U+2029 increment `skipped.control_text`. Such rows are rejected, never
   rewritten.
8. Accepted target IDs must be strictly greater than the previous accepted ID;
   duplicates/out-of-order rows increment `skipped.unsorted_or_duplicate_id`.
9. Accepted text is written as one LF-terminated line in input order, and its
   ID/author pair is appended to attribution. Because IDs are required strictly
   increasing, output order is deterministic ID order. Tokenization and n-gram
   counting are intentionally not in this module.

Exit code is `0` on success and `1` on usage errors, I/O errors, line-limit
errors, or lock/SHA-256/count mismatch. On verification mismatch the command
removes `--out`, `--attribution`, and `--meta` files and prints the expected
and actual values.

`tools/fetch_tatoeba.sh` is a thin wrapper over the same contract. It reads the
lock, caches the pinned `.bz2` under
`${XDG_CACHE_HOME:-$HOME/.cache}/betterkb/tatoeba`, verifies compressed size
and SHA-256, then runs `bzip2 -dc ... | betterkb prepare-corpus --lock ...`.
A mismatch fails; it never rewrites the lock.

## Manual pipeline

Build the CLI first (CI does this on every PR). From the repository root:

```bash
(cd app/betterkb && blood build -o ../../build/betterkb)
mkdir -p build/corpus/ru build/corpus/en
```

Russian:

```bash
curl -fSL -o build/corpus/ru/rus_sentences_detailed.tsv.bz2 \
  https://downloads.tatoeba.org/exports/per_language/rus/rus_sentences_detailed.tsv.bz2
test "$(wc -c < build/corpus/ru/rus_sentences_detailed.tsv.bz2 | tr -d ' ')" = 23911649
printf '%s  %s\n' \
  cfdecc586e863919f49cbcb641e7a34a8b7943fe5403767130be37a58464deca \
  build/corpus/ru/rus_sentences_detailed.tsv.bz2 | sha256sum -c -
bzip2 -dc build/corpus/ru/rus_sentences_detailed.tsv.bz2 | \
  build/betterkb prepare-corpus --lang ru --in - \
    --out build/corpus/ru/sentences.txt \
    --attribution build/corpus/ru/attribution.tsv \
    --meta build/corpus/ru/meta.json \
    --lock pkg/kb/corpus_prep/tatoeba.lock
build/betterkb gen-ngrams --input build/corpus/ru/sentences.txt --lang ru --out build/corpus/ru/ngrams.bin
```

English:

```bash
curl -fSL -o build/corpus/en/eng_sentences_detailed.tsv.bz2 \
  https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences_detailed.tsv.bz2
test "$(wc -c < build/corpus/en/eng_sentences_detailed.tsv.bz2 | tr -d ' ')" = 35065217
printf '%s  %s\n' \
  5f86db739866d0b2950a3fe91bf8d1070843f5c1f9eaf8378eeb84c8877782f4 \
  build/corpus/en/eng_sentences_detailed.tsv.bz2 | sha256sum -c -
bzip2 -dc build/corpus/en/eng_sentences_detailed.tsv.bz2 | \
  build/betterkb prepare-corpus --lang en --in - \
    --out build/corpus/en/sentences.txt \
    --attribution build/corpus/en/attribution.tsv \
    --meta build/corpus/en/meta.json \
    --lock pkg/kb/corpus_prep/tatoeba.lock
build/betterkb gen-ngrams --input build/corpus/en/sentences.txt --lang en --out build/corpus/en/ngrams.bin
```

Equivalent wrapper form (handles fetch, cache, size/SHA-256 verification, and
decompression):

```bash
tools/fetch_tatoeba.sh --lang ru --out build/corpus/ru/sentences.txt \
  --attribution build/corpus/ru/attribution.tsv --meta build/corpus/ru/meta.json
tools/fetch_tatoeba.sh --lang en --out build/corpus/en/sentences.txt \
  --attribution build/corpus/en/attribution.tsv --meta build/corpus/en/meta.json
```

`build/` is git-ignored, so corpus inputs, prepared sentence files, attribution
maps, metadata, and n-grams never enter git.

## BKLM v3 model generation

The manual `q6-data.yml` workflow generates both language models as BKLM v3
with baked interpolated absolute-discount Kneser-Ney smoothing, continuation
count unigrams, and morphology/suffix class backoff:

```bash
build/betterkb gen-ngrams --input build/q6/ru/sentences.txt --lang ru \
  --out build/q6/ru/q6_ru.bin --format-version 3 \
  --vocab-size 50000 --top-k-bigram 14 --top-k-trigram 14 \
  --holdout-mod 20 --holdout-salt betterkb-q6-v1 \
  --holdout-out build/q6/ru/heldout-ru.txt \
  --max-bigram-entries 1200000 --max-trigram-entries 1600000 \
  --max-bytes 6291456 \
  --kn-discount-bigram 0 --kn-discount-trigram 0 \
  --class-weight-bigram 0.35 --class-weight-trigram 0.45 \
  --class-oov-mass 0.02 --morphology-dir data/open_morphology \
  --meta corpus=Tatoeba --meta source_snapshot=2026-12-26 \
  --meta source_lock_sha256=158ae95750e4477ac629949a40b41430adbaa0537f27acedb4fbf2b3017cab53 \
  --meta source_license=CC-BY-2.0-FR \
  --meta attribution_url=https://tatoeba.org
```

Discounts of `0` mean automatic count-of-counts estimation clamped to
`0.1..0.9`; class weights and OOV mass are stored quantized in metadata and
the class section. Rule tables come from `data/open_morphology/{ru,en}_rules.tsv`
and the metadata `class_rules` tag records `morphology-rules-v1`; when
`--morphology-dir` is omitted a small built-in suffix subset tagged
`builtin-suffix-v1` is used. The workflow records all pipeline commands and
non-default options in `manifest.json` and `provenance.json`; generated
models are never created locally.

## Refresh procedure for rolling exports

Tatoeba overwrites the export URLs weekly, so content changes without a URL
change. The lock makes a mismatch visible and loud.

1. Download the current RU and EN `.bz2` files into a temporary directory.
2. Record each `Last-Modified`/snapshot date (Saturday 06:30 UTC export date),
   compressed byte size and `sha256sum`.
3. Compute decompressed byte size, decompressed `sha256sum`, and row count
   (`bzip2 -dc file.bz2 | wc -c`, `bzip2 -dc file.bz2 | sha256sum`,
   `bzip2 -dc file.bz2 | wc -l`). Confirm the schema and counts are still sane.
4. Update `pkg/kb/corpus_prep/tatoeba.lock` (snapshot date, Last-Modified,
   sizes, SHA-256 values, sentence counts) and the table in this document.
5. Run the manual pipeline with `--lock` (or `tools/fetch_tatoeba.sh` with a
   fresh `--cache-dir`) and confirm `prepare-corpus` reports success and writes
   `meta.json` with matching counts.
6. Commit the lock and doc update. Do not commit any corpus artifact.

If the live URL no longer matches the lock, fetch/prepare fails and does not
overwrite the lock. A previously cached pinned file in the wrapper cache remains
usable; the old upstream snapshot cannot be re-downloaded once Tatoeba
overwrites it.

## NEWSru.com slice experiment

For corpus feasibility work, `q6-data.yml` has an experimental
`experiment=newsru-slice` job that samples NEWSru.com articles under the site's
CC BY 4.0 footer license without changing the committed Tatoeba pack. On a
branch with the manual workflow:

```bash
gh workflow run q6-data.yml --ref <branch> \
  -f experiment=newsru-slice \
  -f slice_years=2000,2005,2010,2015,2021 \
  -f slice_per_year=200 \
  -f slice_skip_per_year=0 \
  -f slice_sleep=1.0 \
  -f slice_holdout_mod=5 \
  -f experiment_sample_mod=1
```

`tools/fetch_newsru_slice.sh` downloads yearly sitemaps from
`https://www.newsru.com/sitemap/sitemapYYYY.xml`, runs `betterkb select-newsru`
to pick a deterministic salted-hash slice, and fetches each page once with a
polite delay while writing `manifest.tsv` (URL, HTTP status, bytes, SHA-256,
local path), `sitemaps.tsv`, and `urls.tsv`. `select-newsru --skip-per-year N`
skips the first N hash-ordered URLs per year, so repeated runs with the same
salt and offset `N * per_year` select disjoint bounded batches; it logs
`ev=newsru.select` and `ev=newsru.fetch_done` lines with `skip_per_year`,
`per_year`, `picked` and counts, and exits with `gate=empty_batch` when an
offset exhausts the available URLs. `betterkb prep-newsru` requires the
article title, canonical URL, publication timestamp, `.article-text` body, and
CC BY license footer; it splits whole articles into train and held-out sets by
salted URL hash, and writes `train.txt`, `heldout.txt`, `attribution.tsv`,
`rejected.tsv`, and `meta.json`. Missing or malformed markers reject the page
with a reason code instead of silently extracting partial text.

The job generates a BKLM v3 model from `train.txt`, evaluates it on
`heldout.txt` together with the committed `data/public/q6/q6_ru.bin` baseline,
and uploads only reports, metadata, manifests, and attribution under the
`q6-newsru-slice` artifact. Raw HTML and extracted sentences stay on the
runner and are never committed or uploaded. This is an experiment job, not a
public-data refresh path: a slice model does not replace the committed pack
unless separately reviewed and published.

## Why manual/offline and not PR CI

- The pinned downloads are ~59 MB compressed and ~352 MB decompressed across
  both languages; CI should not spend bandwidth/disk or depend on a rolling
  third-party URL for every PR.
- License attribution and corpus provenance are reviewed manually when the lock
  changes.
- PR CI runs Blood `check`/`test`/`lint` and the synthetic fixture tests in
  `pkg/kb/corpus_prep/corpus_prep_tests.blood` (no real corpus, no network).
  Those tests cover filtering, malformed/blank/control rows, invalid UTF-8,
  deterministic file/stdin output, attribution/meta, lock parsing, hash/count
  mismatch flags, and bounded line handling.

## Memory and time expectations

- The Q6 generator streams the corpus and bounds maps by `--max-vocab-candidates`,
  `--max-bigram-entries` and `--max-trigram-entries`. Use `--max-rss-mb` in
  large-corpus ingestion workflows as a hard memory guard; the sizing audit and
  partitioned generator plan are in [memory-architecture.md](memory-architecture.md).
- Memory is bounded by the line limit (1 MiB), input/output buffers (64 KiB
  flushes), and the `Set<str>` of unique authors (about 1.6k RU and 6.9k EN
  values at the pinned snapshot). It does not grow with the number of accepted
  sentences.
- Decompressed input is ~152 MB RU and ~199 MB EN, 1.25M and 2.04M rows. Expect
  bzip2 decompression plus streaming parse/write to take tens of seconds per
  language on a desktop, dominated by decompression and output I/O. No Python
  processing is involved.
- The wrapper cache holds only the `.bz2` (about 59 MB both languages) unless
  you separately save the optional decompressed TSV.

## NEWSru.com slice experiment (manual)

A separate manual feasibility path in `q6-data.yml` (`experiment=newsru-slice`)
measures a small permissively licensed Russian news slice without changing the
committed Q6 pack. It uses NEWSru.com public archive pages, whose footer
declares CC BY 4.0, fetched politely from yearly sitemaps at
`https://www.newsru.com/sitemap/sitemapYYYY.xml`. Expected runtime is dominated
by the article request delay.

The host-only path has three steps, all driven by dispatch inputs so no corpus
or model is committed:

1. `tools/fetch_newsru_slice.sh` downloads the yearly sitemaps, calls
   `betterkb select-newsru` for a deterministic salted-hash article sample per
   year, fetches each selected article sequentially with a delay, and records
   URL/status/bytes/SHA-256 in `manifest.tsv` plus the downloaded pages.
2. `betterkb prep-newsru` extracts `.article-text` prose, fails closed when the
   CC BY 4.0 footer, title, canonical URL, published time or body is missing,
   drops short or marker-bearing sentences, and splits whole articles into
   `train.txt` and `heldout.txt` by salted URL hash. It also writes
   `attribution.tsv` (`url`, `canonical`, `split`, `published`, `title`),
   `rejected.tsv` and `meta.json`. Article-level splitting avoids sentence
   leakage between train and held-out sets.
3. `betterkb gen-ngrams` trains a BKLM v3 model on the train split with
   `--holdout-mod 0`. `betterkb eval q6 --corpus heldout.txt` scores that model
   and the committed `data/public/q6/q6_ru.bin` baseline on the same held-out
   sentences. Both eval commands run under `/usr/bin/time -v`; the artifact
   includes their timing files and `out/eval-metrics.txt` with concise
   `ev=newsru.eval` lines for peak RSS, wall time, model bytes, load/eval time,
   and quality metrics.

Dispatch inputs `slice_years`, `slice_per_year`, `slice_sleep` and
`slice_holdout_mod` control the sample; the `q6-newsru-slice` artifact contains
only metadata, attribution/rejection TSVs, timing/eval logs and sitemap/manifest
files, not raw HTML, extracted sentences or the model binary. The slice is a
feasibility probe, not a replacement for the committed Tatoeba pack.

Measured run `53257933835` (2027-01-02, five years x 200 articles, 1.0 s polite
delay) fetched 1000/1000 pages (53,666,074 bytes, 39m 35s), extracted 1000
articles into 801 train / 199 held-out articles (246,533 / 60,908 tokens),
trained a 2,316,959-byte BKLM v3 model in 4.31 s, and scored top1 0.1310, MRR
0.1756, PPL 5093.16 on held-out NEWSru text versus top1 0.0699, MRR 0.1043, PPL
1975.87 for `data/public/q6/q6_ru.bin`. At ~0.42 page/s the ~1.17M sitemap items
would take ~32 days of sequential polite fetching, so full-archive ingestion in
one CI job is not viable and needs an owner decision on bulk source/scope or a
bounded year slice. Details are in `docs/q6-public-data.md`.

## Deferred / out of scope

- Tokenization and n-gram/model counting belong to the generator package
  (`pkg/kb/context_lm/**`, `betterkb gen-ngrams`); this change only prepares the
  sentence file plus attribution/metadata.
- Automated corpus refresh in CI, committing corpus files, and UI/Android
  license screens are out of scope.
- Content-quality filtering beyond the strict-permissive structural/control
  checks (for example tags, speaker skill, or profanity) is not part of this
  pipeline.
