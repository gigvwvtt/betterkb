# Public data pack

`data/public/` is the clean-room, strict-permissive data pack for betterkb.
It does not modify the existing files under `data/`, does not contain Q6
models, and does not duplicate the open morphology pack. The Q6 pack is owned
and verified separately under `data/public/q6/`.

## Contents

All paths below are relative to the repository root. `manifest.json` records
the exact SHA-256, byte size, row count where applicable, source ids, license,
attribution and generation command for every file in the table.

| Path | Rows | Format and purpose |
|---|---:|---|
| `data/public/ru_frequency.txt` | 219518 | TSV `word<TAB>f`, sorted by descending `f` then word. Russian frequency candidates from the AOSP LatinIME wordlist. |
| `data/public/en_frequency.txt` | 154733 | TSV `word<TAB>f` with the same sorting. English (US) frequency candidates from the AOSP LatinIME wordlist. |
| `data/public/accents.tsv` | 52 | TSV `lang<TAB>base<TAB>alt...` with `#` comments. Latin alternatives come from UnicodeData 18.0.0; `ru` entries `е/ё` and `Е/Ё` are authored. |
| `data/public/emojis.json` | 3963 emoji | JSON object with the eight catalog keys `face`, `flower`, `cake`, `car`, `ball`, `crown`, `triangle`, `flag`; each value is a list of fully-qualified emoji in Unicode emoji-test order. |
| `data/public/emoji_keywords.tsv` | 1914 | TSV `emoji<TAB>keyword keyword ...` from muan/emojilib. Keywords are lowercased and whitespace-split into search tokens. |
| `data/public/emoji_rules.tsv` | 227 | TSV `exact|stem<TAB>word-or-prefix<TAB>emoji`. Authored Russian word and prefix suggestion rules. |
| `data/public/extensions.tsv` | 6 | TSV extension registry with key, title, description, kind, color, bar flag, slot cost, settings flag and multiples flag. |
| `data/public/ru_engine_junk.txt` | 7 | Text list of authored Russian junk tokens with `#` comments. |
| `data/public/languages.tsv` | 49 | TSV language registry: tag, code, name, alphabet, three rows, RTL flag, dictionary path, source. `-` marks a language whose frequency list is not bundled yet. |
| `data/public/lang_packs.txt` | 49 | One BCP47 language tag per line, in the same order as `languages.tsv`. |
| `data/public/NOTICE.txt` | - | Human-readable attribution summary for the pack. |
| `data/public/manifest.json` | - | Machine-readable provenance, file hashes, source pins, license allowlist and policy. |

The frequency value `f` is the AOSP dictionary weight in the range `0..255`.
It is not a raw corpus count and must not be presented as one. The generator
keeps the maximum `f` per lowercase word, drops entries flagged as
abbreviations, shortcuts or not-a-word, and filters words to the script
allowed for each language. Ties sort by word.

The morphology lexicon and rules stay in `data/open_morphology/`. Its manifest
is referenced from `data/public/manifest.json` under `related` so the two
packs share provenance without copying files.

## Sources and licenses

Every source is pinned by URL and revision and by the SHA-256 of its input
file. The manifest allowlist is MIT, Apache-2.0, BSD-2-Clause, BSD-3-Clause,
ISC, Unicode-3.0, CC0-1.0, CC-BY-2.0-FR, CC-BY-3.0, CC-BY-4.0 and OFL-1.1.
The guard rejects share-alike, MPL, GPL family, non-commercial, no-derivatives,
proprietary and unknown licenses.

| Source id | Input | Revision pin | License | Local license text |
|---|---|---|---|---|
| `aosp_latinime_ru` | AOSP LatinIME `ru_wordlist.combined.gz` | `127336e9f29d69607eab55982324b210279ae8c5` | Apache-2.0 | `data/licenses/public/Apache-2.0.txt`, `data/licenses/public/AOSP-LatinIME-NOTICE.txt` |
| `aosp_latinime_en` | AOSP LatinIME `en_US_wordlist.combined.gz` | `127336e9f29d69607eab55982324b210279ae8c5` | Apache-2.0 | `data/licenses/public/Apache-2.0.txt`, `data/licenses/public/AOSP-LatinIME-NOTICE.txt` |
| `unicode_ucd_18` | UnicodeData 18.0.0 | `unicode-18.0.0` | Unicode-3.0 | `data/licenses/public/Unicode-3.0.txt` |
| `unicode_emoji_test_18` | Unicode emoji-test 18.0 | `unicode-18.0.0` | Unicode-3.0 | `data/licenses/public/Unicode-3.0.txt` |
| `emojilib` | `dist/emoji-en-US.json` | `b4da69426d5dc6e8c8c02c09b163ff3e7160b316` | MIT | `data/licenses/public/MIT-emojilib.txt` |
| `authored_betterkb` | generator constants | `generator-1.0.0` | MIT | `data/licenses/public/MIT-betterkb.txt` |

Exact input hashes are in `tools/gen_public_pack.py` and repeated in the
regeneration output. The pack contains no raw corpora, no proprietary assets
and no share-alike dictionaries.

## Regenerate

Source downloads happen manually outside the repository. Put these files in a
cache directory, for example `/home/nbook/Projects/tmp/public-src`:

| Cache filename | Fetch from |
|---|---|
| `ru_wordlist.combined.gz` | `https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/127336e9f29d69607eab55982324b210279ae8c5/dictionaries/ru_wordlist.combined.gz?format=TEXT` decoded from base64/gzip |
| `en_US_wordlist.combined.gz` | same LatinIME path with `en_US_wordlist.combined.gz?format=TEXT` decoded from base64/gzip |
| `UnicodeData.txt` | `https://www.unicode.org/Public/18.0.0/ucd/UnicodeData.txt` |
| `emoji-test.txt` | `https://www.unicode.org/Public/18.0.0/emoji/emoji-test.txt` |
| `emoji-en-US.json` | `https://raw.githubusercontent.com/muan/emojilib/b4da69426d5dc6e8c8c02c09b163ff3e7160b316/dist/emoji-en-US.json` |
| `Apache-2.0.txt` | `https://www.apache.org/licenses/LICENSE-2.0.txt` |
| `AOSP-NOTICE.txt` | LatinIME `NOTICE` at the pinned commit |
| `Unicode-3.0.txt` | `https://www.unicode.org/license.txt` |
| `MIT-emojilib.txt` | `https://raw.githubusercontent.com/muan/emojilib/b4da69426d5dc6e8c8c02c09b163ff3e7160b316/LICENSE` |
| `MIT-betterkb.txt` | repository root `LICENSE` |

Run the generator from the repository root:

```bash
python3 tools/gen_public_pack.py --sources-dir /home/nbook/Projects/tmp/public-src
```

The generator verifies every input hash before writing anything. A missing or
wrong input fails with `ERROR:` and a `[FAIL]` line that shows the path,
expected hash and actual hash. Each written license, output file and the
manifest gets one `[output]` or `[license]` line with size, rows and SHA-256.
The final line is:

```text
SUMMARY: gen_public_pack status=OK files=11 bytes=... licenses=5 sources=6
```

Running the generator again with the same cache produces byte-identical
files. Regeneration is manual because it needs pinned upstream downloads.
CI never downloads sources.

## Verify

The guard is pure stdlib and runs offline:

```bash
python3 tools/check_public_assets.py --self-test
python3 tools/check_public_assets.py --verify
```

`--verify` checks the manifest schema, source pins and license allowlist,
every listed file and license text hash and size, every unlisted file under
`data/public/`, and forbidden legacy names and hashes. It scans `data/public/`
recursively. If `data/public/q6/` exists, the guard checks its manifest and
files; an absent `q6/` directory is allowed on branches that do not carry it.
Failures print one `[FAIL]` line per problem, capped at 80 lines, then a final
summary:

```text
SUMMARY: check_public_assets status=PASS files=11 hashes=... licenses=5 sources=6 related=1 q6=absent q6_files=0 failures=0
```

Useful grep tokens are `[FAIL]`, `SUMMARY:` and `forbidden legacy`. The
self-test prints one `check_public_assets self-test: PASS cases=13` line on
success or `[self-test] FAIL case=...` with bounded error context.

CI runs both self-tests and `--verify` in the `check` job. Blood checks and
tests stay unchanged. Do not run the local test, lint or build commands from
the owner machine; use CI.

## Remaining work

- Android and runtime staging are separate PRs. They will copy or package the
  public files, replace legacy data paths and update tests that currently
  assert legacy filenames or counts.
- Only RU and EN have frequency files in this pack. The 47 other language
  entries in `languages.tsv` carry `-` in the dictionary column until their
  public frequency sources are added under the same allowlist.
- `emoji_rules.tsv` is an authored Russian rule set, not a full replacement
  for every historical rule. `emoji_keywords.tsv` covers the emojilib entries
  pinned above.
- Legacy cleanup happens after runtime staging and verification. This PR does
  not delete or edit any existing file under `data/`.
- Q6 model data stays out of this pack and out of this manifest. The guard
  will validate `data/public/q6/manifest.json` when that directory is present.

## Tatoeba attribution

The context-LM corpus is not part of `data/public/`. If Q6 artifacts later use
the prepared Tatoeba RU/EN corpus, keep the Tatoeba attribution and
per-sentence author mapping required by CC BY 2.0 FR. Credit Tatoeba with a
link to <https://tatoeba.org>, name CC BY 2.0 FR, state the modifications
(language filtering and malformed-row skipping) and ship the license text at
`data/licenses/Tatoeba-CC-BY-2.0-FR.txt`. The pipeline and pin details live in
`docs/context-lm-data.md`.
