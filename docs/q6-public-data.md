# Q6 public data (Tatoeba RU/EN BKLM)

This document describes the public Q6 context language model pack built from
the pinned Tatoeba Russian and English exports with the Blood corpus and BKLM
pipeline in `pkg/kb/corpus_prep/` and `pkg/kb/context_lm/`.

All generation runs in the manual GitHub Actions workflow
`.github/workflows/q6-data.yml`. Local checkouts do not build, download or
regenerate these models.

## Current state

The workflow and this document are in place. The committed model files,
`manifest.json` and attribution lists are produced by the first successful
workflow run and copied into `data/public/q6/` with the steps below. GitHub
registers `workflow_dispatch` workflows only when the workflow file exists on
the default branch (`main`), so dispatch stays unavailable until
`.github/workflows/q6-data.yml` reaches `main`. The `gh workflow run` call
returns HTTP 404 "workflow q6-data.yml not found on the default branch" before
that.

## Pack contents (after generation)

| File | Purpose |
|---|---|
| `data/public/q6/q6_ru.bin` | Russian BKLM v1 model, byte size at most 6,291,456 |
| `data/public/q6/q6_en.bin` | English BKLM v1 model, byte size at most 6,291,456 |
| `data/public/q6/manifest.json` | Source pin, hashes, generator config, holdout config, counts, artifact hashes, license and attribution policy |
| `data/public/q6/attribution-ru.txt` | Three `#` notice lines plus sorted unique Russian sentence-author usernames |
| `data/public/q6/attribution-en.txt` | Three `#` notice lines plus sorted unique English sentence-author usernames |

Runtime naming contract: the runtime loads `<data_dir>/q6_ru.bin` and
`<data_dir>/q6_en.bin`. Copy `data/public/q6/q6_ru.bin` to `<data_dir>/q6_ru.bin`
and `data/public/q6/q6_en.bin` to `<data_dir>/q6_en.bin` when packaging a data
directory. The files in `data/public/q6/` already use those exact base names.

Authoritative sizes, SHA-256 hashes and counts live in
`data/public/q6/manifest.json`:

```bash
jq '{ru: .outputs.ru | {bytes, sha256, contributors, unknown_author_sentences},
     en: .outputs.en | {bytes, sha256, contributors, unknown_author_sentences}}' \
  data/public/q6/manifest.json
```

Do not commit raw Tatoeba exports, prepared sentence files, held-out sentences
or per-sentence attribution maps. The workflow keeps those in Actions
artifacts only.

## Pinned source and license

Source: Tatoeba per-language Detailed Sentences exports, snapshot `2026-12-26`,
weekly export schedule (Saturday 06:30 UTC, rolling overwrite).

Lock file: `pkg/kb/corpus_prep/tatoeba.lock`, SHA-256
`158ae95750e4477ac629949a40b41430adbaa0537f27acedb4fbf2b3017cab53`.
The wrapper `tools/fetch_tatoeba.sh` and `betterkb prepare-corpus --lock`
verify compressed size/SHA-256, decompressed canonical SHA-256 and sentence
count before generation.

| Lang | URL | Compressed bytes / SHA-256 | Decompressed bytes / SHA-256 | Sentences |
|---|---|---|---|---:|
| `ru` | <https://downloads.tatoeba.org/exports/per_language/rus/rus_sentences_detailed.tsv.bz2> | 23,911,649 / `cfdecc586e863919f49cbcb641e7a34a8b7943fe5403767130be37a58464deca` | 152,366,338 / `4e5f97ac0b0914d3237ece89a03c7b6dcab06a8c2f9c8d9c6e11558fa54b175b` | 1,248,197 |
| `en` | <https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences_detailed.tsv.bz2> | 35,065,217 / `5f86db739866d0b2950a3fe91bf8d1070843f5c1f9eaf8378eeb84c8877782f4` | 199,360,143 / `70420f5662fe17684ee0b13f913fd8c917a80504a281e8112e5cbfb3d5603a34` | 2,044,152 |

License: Tatoeba text is CC BY 2.0 FR (Creative Commons Attribution 2.0
France). License text: `data/licenses/Tatoeba-CC-BY-2.0-FR.txt`, SHA-256
`e65989256a3464c7569b5bdcf1e8c03c9da7cc73bbbb77c07d05909e0ba69ccc`.
License URL: <https://creativecommons.org/licenses/by/2.0/fr/>. Source page:
<https://tatoeba.org/en/downloads>.

The workflow reads only these pinned public Tatoeba exports.

### Attribution and changes

- Credit Tatoeba with a link to <https://tatoeba.org> and name CC BY 2.0 FR.
- `attribution-ru.txt` and `attribution-en.txt` list the sorted unique sentence
  author usernames for each language in UTF-8 byte order. The `\N` placeholder
  for unknown or deleted owners is excluded from the contributor list and
  counted in `outputs.<lang>.unknown_author_sentences` in `manifest.json`.
- The full per-sentence `sentence_id<TAB>username` mapping is uploaded in the
  `q6-eval-data` artifact only and is not committed.
- Changes from the source corpus: streaming language filtering, rejection of
  malformed rows, duplicates/out-of-order IDs, empty texts and control
  characters with the remaining sentence text preserved verbatim, Unicode
  lowercase tokenization with Russian `ё` folded to `е`, salted deterministic
  held-out split (every 20th line by hash), n-gram counting, deterministic
  pruning and top-K truncation, and BKLM v1 binary encoding. No raw corpus text
  is committed.

## Generation configuration

Workflow defaults, recorded in `manifest.json` under `generator.config`:

| Setting | Value |
|---|---|
| `--vocab-size` | 50000 |
| `--top-k-bigram` | 6 |
| `--top-k-trigram` | 4 |
| `--holdout-mod` | 20 |
| `--holdout-salt` | `betterkb-q6-v1` |
| `--max-bytes` | 6291456 (6 MiB per model) |
| Auto caps | vocab candidates 400000, bigram entries 1200000, trigram entries 1600000 |

The workflow builds the CLI with `(cd app/betterkb && blood build -o
../../build/betterkb)`, then runs from the repository root:

```bash
tools/fetch_tatoeba.sh --lang ru \
  --out build/q6/ru/sentences.txt \
  --attribution build/q6/ru/attribution.tsv \
  --meta build/q6/ru/meta.json \
  --betterkb ./build/betterkb
tools/fetch_tatoeba.sh --lang en \
  --out build/q6/en/sentences.txt \
  --attribution build/q6/en/attribution.tsv \
  --meta build/q6/en/meta.json \
  --betterkb ./build/betterkb
./build/betterkb gen-ngrams --input build/q6/ru/sentences.txt --lang ru \
  --out build/q6/ru/q6_ru.bin --vocab-size 50000 --top-k-bigram 6 --top-k-trigram 4 \
  --holdout-mod 20 --holdout-salt betterkb-q6-v1 \
  --holdout-out build/q6/ru/heldout-ru.txt --max-bytes 6291456 \
  --meta corpus=Tatoeba --meta source_snapshot=2026-12-26 \
  --meta source_lock_sha256=158ae95750e4477ac629949a40b41430adbaa0537f27acedb4fbf2b3017cab53 \
  --meta source_license=CC-BY-2.0-FR --meta attribution_url=https://tatoeba.org
./build/betterkb gen-ngrams --input build/q6/en/sentences.txt --lang en \
  --out build/q6/en/q6_en.bin --vocab-size 50000 --top-k-bigram 6 --top-k-trigram 4 \
  --holdout-mod 20 --holdout-salt betterkb-q6-v1 \
  --holdout-out build/q6/en/heldout-en.txt --max-bytes 6291456 \
  --meta corpus=Tatoeba --meta source_snapshot=2026-12-26 \
  --meta source_lock_sha256=158ae95750e4477ac629949a40b41430adbaa0537f27acedb4fbf2b3017cab53 \
  --meta source_license=CC-BY-2.0-FR --meta attribution_url=https://tatoeba.org
```

If a model exceeds 6,291,456 bytes, `gen-ngrams` exits nonzero and the
workflow fails before upload. Lower `vocab_size`, `top_k_bigram` or
`top_k_trigram` through the dispatch inputs (or update the workflow defaults),
rerun, and record the exact final config in `manifest.json` and in this table.
Never commit a model over 6 MiB per language.

## Manual workflow instructions

GitHub registers the workflow for dispatch only after
`.github/workflows/q6-data.yml` exists on the default branch `main`. After
that, trigger it from a ref that contains the final pipeline code:

```bash
gh workflow run q6-data.yml --ref dev
gh run list --workflow q6-data.yml --limit 1
gh run watch <run-id>
```

The workflow is `workflow_dispatch` only, has `permissions: contents: read`
with `permissions: {}` at top level, a 60-minute job timeout, and a single
`q6-public-data` concurrency group with `cancel-in-progress: true`, so runs do
not stack. It never runs on push or pull request.

Artifacts per run:

- `q6-data`: `manifest.json`, `ru/q6_ru.bin`, `en/q6_en.bin`,
  `ru/attribution-ru.txt`, `en/attribution-en.txt`, `ru/meta.json`,
  `en/meta.json`, `ru/gen-report.txt`, `en/gen-report.txt`.
- `q6-eval-data`: `ru/heldout-ru.txt`, `en/heldout-en.txt`,
  `ru/attribution-ru.tsv`, `en/attribution-en.tsv`, `ru/meta.json`,
  `en/meta.json`. Keep this artifact for later evaluation; do not commit it.

Logs are concise and bounded. Each run logs `source=`, `config=`, per-language
`prepared <lang>:` summaries, `generated <lang>:` byte size/hash/counts, and
`artifact q6-data files:` sizes. Failures print the expected/actual hash, size
or count without sentence text and exit nonzero.

After the run, download the model artifact and copy final files flat:

```bash
mkdir -p build/q6-download build/q6-eval
gh run download <run-id> --name q6-data --dir build/q6-download
gh run download <run-id> --name q6-eval-data --dir build/q6-eval
mkdir -p data/public/q6
cp build/q6-download/manifest.json data/public/q6/manifest.json
cp build/q6-download/ru/q6_ru.bin data/public/q6/q6_ru.bin
cp build/q6-download/en/q6_en.bin data/public/q6/q6_en.bin
cp build/q6-download/ru/attribution-ru.txt data/public/q6/attribution-ru.txt
cp build/q6-download/en/attribution-en.txt data/public/q6/attribution-en.txt
rm -rf build/q6-download build/q6-eval
```

Then update the hash/size summary in this document from
`data/public/q6/manifest.json`, commit only `data/public/q6/*` and this
document, and leave the eval artifact in Actions for later model evaluation.

## Refresh when the Tatoeba lock changes

1. Refresh `pkg/kb/corpus_prep/tatoeba.lock` and the source table in
   `docs/context-lm-data.md` through the manual procedure described there.
2. Merge the new lock to the default branch so the workflow runs on the
   updated pin.
3. Dispatch `q6-data.yml` with the defaults above.
4. Download `q6-data`, replace `data/public/q6/q6_ru.bin`, `q6_en.bin`,
   `manifest.json`, `attribution-ru.txt` and `attribution-en.txt`.
5. Update the source table and hash/size summary in this document from the
   new `manifest.json`.
6. Commit only the refreshed pack and docs. The old `q6-eval-data` artifact is
   superseded; use the new run's artifact for evaluation.

## Why manual and not PR CI

The pinned downloads are about 59 MB compressed and 352 MB decompressed, the
upstream URLs roll weekly, and generation is heavy. PR CI must not fetch
third-party data, rebuild large models or depend on network content. PR CI
runs the Blood checks, tests and lints plus the synthetic fixture tests in
`pkg/kb/corpus_prep/corpus_prep_tests.blood` and
`pkg/kb/context_lm/context_lm_tests.blood`; it does not run this workflow or
the generator on real corpora.
