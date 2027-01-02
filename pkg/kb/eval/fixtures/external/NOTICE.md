# External evaluation fixtures notice

This directory contains two frozen, report-only external evaluation inputs for
betterkb. Neither input changes production models, ranking, autocorrect policy
or public data packs. Both sources pass the strict-permissive license allowlist
in `docs/clean-room.md`. File sizes, SHA-256 hashes, source URLs, revisions,
input hashes and transformations are recorded in `manifest.json`.

## Russian spelling pairs (`ru_spelling.tsv`)

- Source: RuSpellGold, <https://huggingface.co/datasets/RussianNLP/RuSpellGold>
- Revision: Hugging Face revision `8b6694e45ac9222bc705ee4af9d6367ac083ff5c`
  (`2023-05-26`).
- License: Apache-2.0. The license text is in `licenses/Apache-2.0.txt`.
- Source files used: `data/aranea/split.json`, `data/literature/split.json`,
  `data/news/split.json`, `data/social_media/split.json` and
  `data/strategic_documents/split.json` (1,711 sentence pairs in total).
- Transformation: tokenize each source/correction sentence pair with a
  letter/word tokenizer, keep pairs with equal token counts and exactly one
  changed token, require both changed tokens to be lowercase Cyrillic words,
  skip case-only differences, deduplicate by `(typed, expected)` keeping the
  first domain in the fixed source order, classify `kind=yo` when the two words
  are equal after `е`/`ё` folding and `kind=spelling` otherwise, then sort by
  domain, kind, typed and expected. No source sentences are committed, only the
  442 derived word pairs with their domain and kind.
- Copyright caveat: the RuSpellGold dataset card declares the corpus under
  Apache-2.0 and also notes that copyright of texts from the linguistic
  publications and resources remains with the original authors or publishers.
  The fixture keeps only derived word pairs with this notice. If a future
  redistribution policy rejects even derived word pairs under that caveat,
  remove this fixture and keep the Tatoeba next-word evaluation.

## Tatoeba held-out next-word samples (`tatoeba_ru_heldout.tsv`, `tatoeba_en_heldout.tsv`)

- Source: Tatoeba per-language Detailed Sentences exports, pinned snapshot
  `2026-12-26` (weekly Saturday 06:30 UTC overwrite),
  <https://tatoeba.org/en/downloads>.
- License: CC BY 2.0 FR, <https://creativecommons.org/licenses/by/2.0/fr/>.
  The license text is in `licenses/Tatoeba-CC-BY-2.0-FR.txt`.
- Attribution: create credit to Tatoeba (<https://tatoeba.org>), name the
  license CC BY 2.0 FR, indicate the changes below, and keep the per-row author
  in the `author` column of each sample. The sample includes 500 Russian
  sentences by 48 distinct authors and 500 English sentences by 77 distinct
  authors.
- Transformation: read the pinned language exports with the corpus-prep
  validation rules (target language, strictly increasing numeric ID, non-empty
  text and author, no control characters, no `\N` author), keep rows matching
  the model held-out split `sentence_hash(text, "betterkb-q6-v1") % 20 == 0`,
  require 4 to 12 word tokens, at most 200 text bytes, at least 3 distinct
  lowercase tokens and unique sentence texts, then take the first 500 rows in
  sentence ID order. Each fixture row stores `sentence_id`, `author` and the
  unchanged `text`.

## License texts and policy

The fixture directory is evaluation data only. It is not staged into the APK
and is not part of `data/public/`. Licenses follow the repository allowlist:
Apache-2.0 and CC-BY-2.0-FR are both accepted; no non-commercial, share-alike,
no-derivatives or unknown-license source was copied.
