# Public data pack

`data/public/` is the clean-room, strict-permissive data pack for betterkb.
The top-level manifest does not include Q6 models or duplicate the open
morphology pack. Q6 lives under `data/public/q6/` and is verified separately;
morphology lives under `data/open_morphology/` and is linked from the manifest
as a related pack. Android staging copies the public pack, Q6 and morphology
into the app assets.

The generator, manifest builder and asset guard are Blood-native in
`pkg/kb/public_pack/`. Thin shell is used only to fetch and decompress pinned
upstream files into a cache outside the repository.

## Contents

All paths below are relative to the repository root. `manifest.json` records
the exact SHA-256, byte size, row count where applicable, source ids, license,
attribution and generation command for every file in the table.

| Path | Rows | Format and purpose |
|---|---:|---|
| `data/public/ru_frequency.txt` | 219518 | TSV `word<TAB>f`, sorted by descending `f` then word. Russian frequency candidates from the AOSP LatinIME wordlist. |
| `data/public/en_frequency.txt` | 154733 | TSV `word<TAB>f` with the same sorting. English (US) frequency candidates from the AOSP LatinIME wordlist. |
| `data/public/ru_frequency.bkdict`, `en_frequency.bkdict` | derived | Immutable BKD2 dictionary packs generated from the two frequency text files by `kb.dictionary.generate_pack_bytes_format(..., false)` (delta/bit-packed CSR id columns and raw `u8` codes); BKD1 remains readable. See `docs/dictionary-pack-format.md`. The text files remain the authoring and fallback source. |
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

The tab-separated weights are mapped to synthetic counts at dictionary load
time. Space-separated count files pass through unchanged, and weight `0` stays
count `0`. For a clamped weight `w` in `1..255` the loader computes:

```text
log_count = 0.04 * (w - 1)
          + 6.0 * (sigmoid((w - 88) / 4.5) - sigmoid((1 - 88) / 4.5))
count = round(exp(log_count) - 1), minimum 1
```

The curve is monotone non-decreasing and has two regimes. The linear tail keeps
bounded frequency ratios inside the rare and common bands, and the smooth
logistic knee around weight `88` crosses the common-word gate so words in the
top band stay out of the known-rare autocorrect path while lower-weight words
keep the candidate and rare-word gates. The mapping gives counts from `1` to
about `10.4M` at weight `255` (RU weight `192` is about `839k`, EN weight `222`
about `2.8M`). Representative RU pairs from the committed pack are `не`/`ну`
(`191`/`101`) at about `50x` instead of four orders of magnitude, and
`веером`/`вечером` (`85`/`121`) at about `220x` so the rare-word correction
still passes the `>=25x` ratio gate.

The morphology lexicon and rules stay in `data/open_morphology/`. Its manifest
is referenced from `data/public/manifest.json` under `related` so the two
packs share provenance without copying files.

## Russian `е`/`ё` lookup normalization

The public Russian frequency list stores the forms present in the pinned AOSP
source, so some words exist only with `ё` (`зашёл`, `ещё`, `трёх`). The
dictionary loader builds a deterministic alias map from those entries to their
`е`-folded lookup key. Exact keys win, so `все` and `всё` stay distinct entries;
an alias is skipped when an exact `е` entry already exists. Aliases never add
entries, candidates, prefix buckets or frequencies to the dictionary.

The loader also records every active `ё` spelling by folded key for the
display layer (`pkg/kb/dictionary/yo_display.blood`). When no exact `е` entry
exists, unambiguous `ё` forms are restored in Q6 next-word display (`еще` ->
`ещё`, `зашел` -> `зашёл`, `трех` -> `трёх`). Minimal pairs such as
`все`/`всё`, `берет`/`берёт` and `все-таки`/`всё-таки` stay folded because
both spellings are valid and share one canonical model key. Restoring never
changes stored entries, counts, canonical scoring keys, model bytes or
`q6_*.bin` hashes.

Russian `lookup`, `contains`, `word_count` and `is_common` use the exact key
first, then the `ё` alias map, then a folded query fallback. Russian prefix
matching compares `е` and `ё` as equivalent, so typing `заше`, `еще` or `трех`
still finds the stored `зашёл`, `ещё` or `трёх`. This keeps e-spelled input
known to autocorrect and next-word code without changing autocorrect policy,
calibration thresholds or `user_fixed` decisions. `auto_yo` is unchanged: it
still uses the optional RNW2 yo spelling map when a local model supplies one;
the public profile does not rewrite the typed spelling in the buffer.

## Sources and licenses

Every source is pinned by URL and revision and by the SHA-256 of its input
file. AOSP wordlists are stored compressed upstream; the manifest records the
compressed artifact hash and the decompressed text hash. The manifest allowlist
is MIT, Apache-2.0, BSD-2-Clause, BSD-3-Clause, ISC, Unicode-3.0, CC0-1.0,
CC-BY-2.0-FR, CC-BY-3.0, CC-BY-4.0 and OFL-1.1. The guard rejects share-alike,
MPL, GPL family, non-commercial, no-derivatives, proprietary and unknown
licenses.

| Source id | Input | Revision pin | License | Local license text |
|---|---|---|---|---|
| `aosp_latinime_ru` | AOSP LatinIME `ru_wordlist.combined.gz` | `127336e9f29d69607eab55982324b210279ae8c5` | Apache-2.0 | `data/licenses/public/Apache-2.0.txt`, `data/licenses/public/AOSP-LatinIME-NOTICE.txt` |
| `aosp_latinime_en` | AOSP LatinIME `en_US_wordlist.combined.gz` | `127336e9f29d69607eab55982324b210279ae8c5` | Apache-2.0 | `data/licenses/public/Apache-2.0.txt`, `data/licenses/public/AOSP-LatinIME-NOTICE.txt` |
| `unicode_ucd_18` | UnicodeData 18.0.0 | `unicode-18.0.0` | Unicode-3.0 | `data/licenses/public/Unicode-3.0.txt` |
| `unicode_emoji_test_18` | Unicode emoji-test 18.0 | `unicode-18.0.0` | Unicode-3.0 | `data/licenses/public/Unicode-3.0.txt` |
| `emojilib` | `dist/emoji-en-US.json` | `b4da69426d5dc6e8c8c02c09b163ff3e7160b316` | MIT | `data/licenses/public/MIT-emojilib.txt` |
| `authored_betterkb` | `pkg/kb/public_pack/authored_data.blood` | `generator-1.0.0` | MIT | `data/licenses/public/MIT-betterkb.txt` |

Exact input hashes are in `pkg/kb/public_pack/generate.blood` and repeated in
manifest sources. The pack contains no raw corpora, no proprietary assets and
no share-alike dictionaries.

## Regenerate

Source downloads happen manually outside the repository. Thin shell only
fetches and decompresses pinned inputs into a cache directory, for example
`/tmp/betterkb-public-src`; all parsing, filtering, sorting,
rendering, hashing and manifest writing runs in Blood.

| Cache filename | Fetch command |
|---|---|
| `ru_wordlist.combined.txt` | `curl -fsSL 'https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/127336e9f29d69607eab55982324b210279ae8c5/dictionaries/ru_wordlist.combined.gz?format=TEXT' \| base64 -d \| gzip -dc > ru_wordlist.combined.txt` |
| `en_US_wordlist.combined.txt` | same LatinIME path with `en_US_wordlist.combined.gz?format=TEXT` |
| `UnicodeData.txt` | `curl -fsSL https://www.unicode.org/Public/18.0.0/ucd/UnicodeData.txt -o UnicodeData.txt` |
| `emoji-test.txt` | `curl -fsSL https://www.unicode.org/Public/18.0.0/emoji/emoji-test.txt -o emoji-test.txt` |
| `emoji-en-US.json` | `curl -fsSL https://raw.githubusercontent.com/muan/emojilib/b4da69426d5dc6e8c8c02c09b163ff3e7160b316/dist/emoji-en-US.json -o emoji-en-US.json` |
| `Apache-2.0.txt` | `curl -fsSL https://www.apache.org/licenses/LICENSE-2.0.txt -o Apache-2.0.txt` |
| `AOSP-NOTICE.txt` | `curl -fsSL 'https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/127336e9f29d69607eab55982324b210279ae8c5/NOTICE?format=TEXT' \| base64 -d > AOSP-NOTICE.txt` |
| `Unicode-3.0.txt` | `curl -fsSL https://www.unicode.org/license.txt -o Unicode-3.0.txt` |
| `MIT-emojilib.txt` | `curl -fsSL https://raw.githubusercontent.com/muan/emojilib/b4da69426d5dc6e8c8c02c09b163ff3e7160b316/LICENSE -o MIT-emojilib.txt` |
| `MIT-betterkb.txt` | copy repository root `LICENSE` |

Expected hashes for those cache files:

```text
ru_wordlist.combined.txt   f6c8b98629e1e6a03a63b5b51bbbd73007eb1ed639e733f7f60a4b7315cbe103
en_US_wordlist.combined.txt b039d9f26aa3e9e999f045158271728e6664f0123fc65a4d9a3725c4040c746c
UnicodeData.txt            0736451de439ae7baf1425136617da495e09ee5afbe6e394374db7009ea08950
emoji-test.txt             8f3735cda1f92a779d78af67cf86066bb1f07143dc22f2ac29394d9bc57ab21a
emoji-en-US.json           7974e9162e1505aa1b02d07a04e4eefa5c51864d6c32e477121c635201e2eca2
Apache-2.0.txt             cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30
AOSP-NOTICE.txt            d04394c729fc9fda050d5733d8ee11663fb54fe54d94532de968cf85c1cc42fb
Unicode-3.0.txt            03a3b92269da0ea598414e4bd3a1684731ab824ee00c25069f1229c8df07210d
MIT-emojilib.txt           da00c2955742e85d06f80a34f5142f96a6167df2d8762b2dc5a998c9f919a715
MIT-betterkb.txt           cde7fddaa97a1ed0396e99407199a7a43bd65c872e0f09ee479c0a53d5a83106
```

Run the Blood generator from the repository root:

```bash
betterkb gen-public-pack --sources-dir /tmp/betterkb-public-src
```

The command checks every input hash before writing anything. A missing or
wrong input fails with `[FAIL]` lines that show the path, expected hash and
actual hash, then `SUMMARY: gen_public_pack status=FAIL failures=...`. On
success it prints one `[input] ok` line per pinned file, one `[output]` line
per written file with path, bytes, rows and SHA-256, one `[manifest]` line and:

```text
SUMMARY: gen_public_pack status=OK files=13 bytes=27388856 licenses=5 sources=6
```

The renderers, hash helpers and manifest writer are deterministic. Running
the generator again with the same cache produces identical bytes. Regeneration
is manual because it needs pinned upstream downloads; CI never downloads
sources. The committed `ru_frequency.bkdict` and `en_frequency.bkdict` files
are rebuilt from the checked-in `*_frequency.txt` files by the manual
`Dictionary pack data` workflow (`.github/workflows/dict-pack.yml`) so
zero-weight rows already in the text stay unchanged; `gen-public-pack` also
generates packs when regenerating a pack from upstream sources. The manifest
hashes both packs and counts them in `output_files`/`output_bytes`.

The committed BKD2 packs came from `Dictionary pack data` run
[53248916129](https://github.com/gigvwvtt/betterkb/actions/runs/53248916129)
on branch `feat/bkd2-compression` (`./build/betterkb gen-dict-pack` default
BKD2, `--codes u8`):

| Pack | Rows | Bytes | SHA-256 |
|---|---:|---:|---|
| `data/public/ru_frequency.bkdict` | 219518 | 13514831 | `1c5b6b1a76ec1169f6f35e8d9daf2862e8aeb1c3d13dcc69d1c19f5d0bdd702a` |
| `data/public/en_frequency.bkdict` | 154733 | 7631728 | `4bf75b775a9cc66d26965d477f367139eb7a05061ba8ebbbbd770e6063a83e17` |

Both packs report `format=bkd2 ids_encoding=delta128 codes_encoding=u8`; the
previous BKD1 files were 15,707,773 B (RU) and 8,897,157 B (EN). The earlier
6-bit versus `u8` tradeoff is documented in `docs/benchmarks.md`: 6-bit packs were
490,906 B (RU) and 269,496 B (EN) smaller but regressed short-word swipe
candidate decoding, so public packs keep raw `u8` codes and compressed ids.

## Verify

The guard is pure Blood and runs offline:

```bash
betterkb check-public-assets --verify
```

It checks the manifest schema, source pins and license allowlist, every listed
file and license text hash and size, every unlisted file under `data/public/`,
and forbidden non-public names, hashes and content tokens. It scans
`data/public/` recursively. If `data/public/q6/` exists, the guard checks its
manifest and files; an absent `q6/` directory is allowed on branches that do
not carry it. Failures print one `[FAIL]` line per problem, capped at 80
lines, then a final summary:

```text
SUMMARY: check_public_assets status=PASS files=11 hashes=... licenses=5 sources=6 related=1 q6=present q6_files=5 failures=0
```

Useful grep tokens are `[FAIL]` and `SUMMARY:`.

`blood test` runs the Blood tests for manifest parsing, SHA-256 and sizes,
allowlist and license rejection, forbidden names/hashes/content, optional q6
validation, deterministic renderers and failure cases. CI runs those Blood
tests in the normal test step and runs `./build/betterkb
check-public-assets --verify` in the `check` job after building the CLI.
Blood checks and tests stay unchanged. All verification and measurements run in GitHub Actions CI. Use the CI
workflow logs and artifacts as evidence instead of local runs.

## Staging, coverage and pending work

- Android Gradle tasks `syncEngineAssets` and `syncLicenseAssets` stage the
  public pack, Q6 models, open morphology runtime files, open themes and fonts,
  and all license texts. CI checks the APK asset list and fails on missing
  public files or forbidden non-public files.
- Only RU and EN have frequency files in this pack. The 47 other language
  entries in `languages.tsv` carry `-` in the dictionary column until public
  frequency sources are added under the same allowlist.
- `emoji_rules.tsv` is an authored Russian rule set, not a full replacement
  for every historical rule. `emoji_keywords.tsv` covers the emojilib entries
  pinned above.
- The tracked `data/` tree contains only the public pack, Q6 models, open
  morphology pack, open themes/fonts and license texts. Synthetic test fixtures
  live under `fixtures/mini/` with their own manifest; report-only external
  eval fixtures live under `pkg/kb/eval/fixtures/external/` with their own
  manifest, notice and license texts, and are never staged into `data/`.
- Q6 model data stays out of this manifest. It lives in `data/public/q6/` and
  the guard validates `data/public/q6/manifest.json` when that directory is
  present.

## Tatoeba attribution

The Q6 context models in `data/public/q6/` are built from the pinned Tatoeba
RU/EN exports under CC BY 2.0 FR. Keep the Tatoeba credit, license link,
modification notes and author lists in `data/public/q6/attribution-ru.txt` and
`attribution-en.txt` when redistributing those models. The full license text
is at `data/licenses/Tatoeba-CC-BY-2.0-FR.txt`. Pipeline, pin and attribution
details live in [q6-public-data.md](q6-public-data.md) and
[context-lm-data.md](context-lm-data.md). The report-only external eval sample
in `pkg/kb/eval/fixtures/external/` uses the same pinned snapshot and carries
its own notice, license copy, manifest and per-row author columns; it is not
part of `data/public/` or the APK.
