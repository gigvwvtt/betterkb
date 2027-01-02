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

## Clean-room protected negatives (`protected_negatives_ru.tsv`, `protected_negatives_en.tsv`)

- Source: betterkb-authored clean-room fixture. Hand-authored/synthetic category
  lists (names, slang, abbreviations, synthetic OOV tokens) plus deterministic
  samples of the repository's public AOSP LatinIME-derived frequency wordlists
  (`data/public/ru_frequency.txt`, `data/public/en_frequency.txt`, Apache-2.0,
  see `data/public/NOTICE.txt`). No owner device logs, raw typed texts or
  third-party corpus were copied.
- License: Apache-2.0 for the sampled wordlist-derived rows; the fixture is
  evaluation-only and is not staged into the APK or `data/public/`.
- Categories: `valid_words`, `inflections`, `names`, `slang`, `abbreviations`
  and `oov`. Every row must stay untouched; zero false corrections is the
  protected-negative target. Deterministic dev/val/test split metadata uses
  `sentence_hash(lang<TAB>category<TAB>word, "betterkb-eval-split-v1") % 100`
  with `<60` dev, `<80` val, else test. Owner raw logs remain excluded.

## Deterministic split metadata and derived context fixture

- The RuSpellGold pair rows use a deterministic split computed in Blood from
  `sentence_hash(domain<TAB>kind<TAB>typed<TAB>expected, "betterkb-eval-split-v1") % 100`
  with `<60` dev, `<80` val and the remainder test. The original 442-row
  fixture file is unchanged for regression continuity; never tune on `test`.
- The context-bearing autocorrect fixture is generated deterministically in
  Blood at evaluation time from the committed Tatoeba held-out sentences
  (`betterkb-context-typo-v1`): first 40 eligible sentences per language,
  lowercased letter tokens, index chosen by
  `sentence_hash(text, "betterkb-context-typo-v1")`, four typo families
  (`single_key`, `omission`, `transposition`, `two_edit`) plus four untouched
  token negatives per sentence, no network or production data writes. It is
  evaluation-only and never enters dictionaries, Q6 training or `data/public/`.

## Expanded context typo fixture v2 (`context_typo_ru_v2.tsv`, `context_typo_en_v2.tsv`)

- Source: the same pinned Tatoeba held-out sentences (snapshot `2026-12-26`)
  with the per-row `author` column preserved. No network access at generation
  or evaluation time. License: CC BY 2.0 FR, text in
  `licenses/Tatoeba-CC-BY-2.0-FR.txt`. Attribution: Tatoeba
  <https://tatoeba.org>, CC BY 2.0 FR, per-row author, modifications described
  below.
- Transformation (`betterkb-context-typo-v2`): deterministic from the
  committed Tatoeba fixture in sentence ID order per language. Tokenize to
  lowercase letter tokens; keep sentences with at least four non-leading
  tokens of length >=4. For each sentence choose four target positions using
  `sentence_hash(text, "betterkb-context-typo-v2")` and emit one row per typo
  family `single_key`, `omission`, `transposition`, `two_edit` (same
  deterministic mutations as v1) plus three negative families for each
  selected target. `untouched`: the valid target with its original preceding
  context. `injected`: the valid target preceded by a deterministic one-edit
  synthetic distractor token derived from the target. `distractor`: the valid
  target preceded by a different valid token from the same sentence chosen
  deterministically. Typo rows have `typed != expected`; negative rows have
  `typed == expected` and must stay untouched.
- Coverage: RU 3,760 rows across 235 sentences (940 typo, 2,820 negatives:
  940 each of untouched/injected/distractor); EN 3,901 rows across 245
  sentences (961 typo, 2,940 negatives: 980 each). Split totals RU
  dev/val/test = 2,144/784/832; EN = 2,456/795/650. Deterministic split
  `sentence_hash(lang<TAB>sent_id, "betterkb-eval-split-v1") % 100` with `<60`
  dev, `<80` val, else test; every row carries its split metadata, all cases
  from one sentence share a split, and `test` is never used for tuning.
- Stored columns: `id`, `sent_id`, `lang`, `split`, `family`, `negative`,
  `source`, `author`, `prefix`, `typed`, `expected`. Rows are evaluation-only
  and never enter dictionaries, Q6 training or `data/public/`.

## Expanded hard negatives (`hard_negatives_ru.tsv`, `hard_negatives_en.tsv`)

- Source: betterkb-authored clean-room lists (names, slang, abbreviations)
  plus deterministic samples and derived tokens from the repository's public
  AOSP LatinIME-derived frequency wordlists
  (`data/public/ru_frequency.txt`, `data/public/en_frequency.txt`,
  Apache-2.0, see `data/public/NOTICE.txt`). No owner raw logs, no third-party
  product data and no network access.
- License: Apache-2.0 for sampled/derived rows; evaluation-only and not staged
  into the APK or `data/public/`. Existing `protected_negatives_ru.tsv` and
  `protected_negatives_en.tsv` files and hashes are unchanged.
- Categories per language (940 rows each): `valid_words` 200, `inflections`
  120, `names` 40, `slang` 40, `abbreviations` 40, `oov` 100, `distractor`
  200 and `injected` 200. `distractor` rows are valid lowercase words from the
  public frequency list at one edit from a higher-frequency public word.
  `injected` rows are deterministic one-edit synthetic tokens derived from
  top-frequency public words and verified absent from the frequency list.
  Every row must stay untouched; zero false corrections is the target.
- Split metadata: `sentence_hash(lang<TAB>category<TAB>word, "betterkb-eval-split-v1") % 100`
  with `<60` dev, `<80` val, else test; every row is covered. RU dev/val/test
  = 567/196/177; EN = 573/174/193; never tune on `test`.

## License texts and policy

The fixture directory is evaluation data only. It is not staged into the APK
and is not part of `data/public/`. Licenses follow the repository allowlist:
Apache-2.0 and CC-BY-2.0-FR are both accepted; no non-commercial, share-alike,
no-derivatives or unknown-license source was copied.
