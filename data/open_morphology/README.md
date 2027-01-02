# Open morphology pack

Clean-room, strict-permissive data for `pkg/kb/morphology`. The pack only
protects valid-looking RU/EN forms from autocorrect; it does not generate
words, does not contain Q6/context LM data, and does not modify other data
files under `data/`.

## Contents

| File | Size | Purpose |
|---|---:|---|
| `ru_rules.tsv` | 3.5 KB | Authored RU suffix/ending rule table (MIT) |
| `en_rules.tsv` | 1.2 KB | Authored EN suffix/possessive/contraction rules (MIT) |
| `ru_lexicon.tsv` | 1,612 KB | Readable derived RU table; each line is `word<TAB>token` or `stem<TAB>token` (audit/provenance) |
| `en_lexicon.tsv` | 270 KB | Readable derived EN whole-word table (audit/provenance) |
| `ru_lexicon.bin` | 279 KB | Runtime BKMS v2 sorted 32-bit hash filter for RU whole words and derived stems |
| `en_lexicon.bin` | 124 KB | Runtime BKMS v2 sorted 32-bit hash filter for EN words (empty stem section) |
| `en_irregular.tsv` | 2.8 KB | Authored irregular EN forms checked against public words |
| `en_contractions.tsv` | 13 KB | Public apostrophe contractions/irregular possessives |
| `manifest.json` | 8.6 KB | Pinned source URLs/revisions/SHA-256, license fields, changes, output hashes/sizes |
| `licenses/` | 26 KB | Full Apache-2.0, AOSP NOTICE, Hunspell ru_RU README, SCOWL Copyright |

Runtime code loads only the rules, irregular/contraction tables and the two
`.bin` filters (about 423 KB total on disk, 403 KB of hashes in memory). BKMS v2
stores sorted whole-word hashes followed by sorted derived-stem hashes; a
legacy BKMS v1 file is still read as whole words with an empty stem section. The
printable lexicon TSVs exist for review and offline regeneration; Android
assets copy only the runtime files.

## Inputs and licenses

Only these pinned public inputs are read by `tools/gen_morphology_data.py`:

- AOSP LatinIME `ru_wordlist.combined.gz` and `en_US_wordlist.combined.gz`,
  commit `127336e9f29d69607eab55982324b210279ae8c5`, Apache-2.0 (full text and
  NOTICE under `licenses/`).
- LibreOffice dictionaries Hunspell `ru_RU.dic` and `README_ru_RU.txt`, commit
  `79195b017e6d70151337856c59e7d13d311d6630`, BSD-like terms (README copied).
- SCOWL 2020.12.07 `final/english-words.60`, MIT-like Copyright (copied).
- Authored rule/irregular lists in `tools/gen_morphology_data.py`, MIT.

The generator reads only the pinned public inputs listed above. It does not
read app or non-public assets, share-alike wordlists or non-commercial
dictionaries. Exact URLs, SHA-256 hashes, change statements and output hashes
are in `manifest.json`.

## Regeneration and CI checks

Fetch the pinned inputs into a cache outside the repo, extract SCOWL
`final/english-words.60` plus the four license files, then run:

```bash
python3 tools/gen_morphology_data.py --sources-dir <cache> --out data/open_morphology
python3 tools/gen_morphology_data.py --verify
python3 tools/gen_morphology_data.py --self-test
```

`--verify` is offline and checks manifest output/license hashes and sizes; CI
runs it with the tool self-tests. Default tests do not use the network.

## Limitations

RU rules cover a conservative closed ending set plus particles, hyphen
compounds, `ё/е` and public stem evidence (with optional runtime dictionary
base-form hints). Whole-word lexicon entries and derived stems are separate:
stems feed rule matching only, so a derived stem typo is not early-blocked as a
valid word. Explicit `ё` spellings are protected only when the exact form is a
real lexicon/dictionary entry, never through an arbitrary `е -> ё` rewrite. EN
rules cover possessive/contraction/apostrophe endings and regular inflection
with doubling/e-drop/y/f reconstruction; irregular forms come from the filtered
authored/public table. The tables are pruned from public sources rather than a
full morphological dictionary, and the guard is keep-only (no new word
generation, no aggressive suffix stripping, no split/join rewrite). Same-stem
inflection corrections such as `occured -> occurred`, `hopeing -> hoping` and
`runing -> running` remain allowed across all transforms of the shared suffix.
