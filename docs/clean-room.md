# Clean-room policy and licensing

betterkb publishes source code and data that can be redistributed under
permissive or attribution licenses. Public builds and the public data packs
contain no
proprietary assets, no share-alike data, and no material derived from
non-public binaries or private external files. The tracked `data/` tree contains
only the public data pack, Q6 models, open morphology pack, open themes and
fonts, and license texts. The optional debug private profile reads an external
local directory that is never committed, bundled, or required by public CI.
This page lists the policy, the evidence files, and the checks that enforce
it.

## Scope and license split

The Blood source code in `pkg/`, `app/`, `mobile/`, and `tools/` is MIT,
except for third-party files that carry their own notice. The repository root
`LICENSE` is the MIT text for betterkb.

Bundled data keeps the license of its upstream source:

| Artifact | Location | License and evidence |
|---|---|---|
| Public data pack | `data/public/` | MIT for authored tables, Apache-2.0 for AOSP LatinIME wordlists, Unicode-3.0 for Unicode data, MIT for muan/emojilib keywords. `data/public/manifest.json` and `data/licenses/public/` |
| Q6 context models | `data/public/q6/` | CC BY 2.0 FR from Tatoeba with attribution and modification notes. `data/public/q6/manifest.json`, `data/public/q6/attribution-*.txt`, `data/licenses/Tatoeba-CC-BY-2.0-FR.txt` |
| Open morphology pack | `data/open_morphology/` | MIT for authored rules, Apache-2.0 for AOSP LatinIME, BSD-like terms for LibreOffice Hunspell ru_RU, MIT-like Copyright for SCOWL. `data/open_morphology/manifest.json` and `data/open_morphology/licenses/` |
| Themes | `data/themes.tsv`, `data/chameleon.tsv` | MIT for original themes and chameleon table; upstream palette notices in `data/licenses/themes/` |
| Fonts | `data/fonts/` | SIL OFL 1.1 and Apache-2.0. `data/fonts/NOTICE.md` and `data/licenses/fonts/` |
| Keyboard icons | `mobile/android/app/src/main/res/drawable/ic_kb_*.xml` | Apache-2.0, Material Icons. `data/licenses/icons/` |
| Test fixtures | `fixtures/mini/` | MIT, authored synthetic test data with `fixtures/mini/manifest.json` |
| External eval fixtures | `pkg/kb/eval/fixtures/external/` | Apache-2.0 RuSpellGold derived Russian word pairs (source-text copyright caveat recorded in `NOTICE.md`) and CC BY 2.0 FR Tatoeba held-out RU/EN sentences with per-row author attribution. Evaluation-only, not staged into APKs or `data/public/`. `manifest.json`, `NOTICE.md`, `licenses/Apache-2.0.txt`, `licenses/Tatoeba-CC-BY-2.0-FR.txt` |

`data/public/NOTICE.txt` is the short human-readable summary for the public
data pack. `data/public/manifest.json` is the machine-readable record of every
file, source URL and revision, SHA-256, byte size, row count, license and
attribution.

## Input license allowlist

The public data pack accepts only these licenses:

- MIT
- Apache-2.0
- BSD-2-Clause and BSD-3-Clause
- ISC
- Unicode-3.0
- CC0-1.0
- CC-BY-2.0-FR, CC-BY-3.0, CC-BY-4.0
- OFL-1.1

The guard rejects share-alike, MPL, GPL family, non-commercial,
no-derivatives, proprietary, and unknown licenses. Source changes are recorded
in the manifest: AOSP wordlists are decoded, filtered, lowercased, sorted and
weighted; Unicode data is filtered to accent and emoji tables; emojilib
keywords are lowercased and split; authored tables keep the MIT notice.

The Q6 models use Tatoeba RU/EN exports under CC BY 2.0 FR. The committed pack
keeps the required attribution and modification notes. The full Tatoeba
license text is at `data/licenses/Tatoeba-CC-BY-2.0-FR.txt`.

The report-only external eval fixtures follow the same allowlist. RuSpellGold
is Apache-2.0; its dataset card notes that source-text copyright remains with
the original authors or publishers, so the fixture stores only derived
single-token word pairs with the caveat in `NOTICE.md` and commits no source
sentences. The Tatoeba held-out sample is CC BY 2.0 FR with per-row sentence
authors and a full license copy. Neither fixture enters `data/public/`, the Q6
model pack or the Android APK.

## Attribution obligations

When you redistribute betterkb or a derived data pack, keep the license texts
and notices with the artifacts:

- `data/public/manifest.json`, `data/public/NOTICE.txt` and
  `data/licenses/public/` for the public data pack, including the AOSP
  LatinIME NOTICE.
- `data/public/q6/manifest.json`, `attribution-ru.txt`,
  `attribution-en.txt` and `data/licenses/Tatoeba-CC-BY-2.0-FR.txt` for the Q6
  models. Credit Tatoeba with a link to <https://tatoeba.org>, name CC BY 2.0
  FR, state the modifications, and keep the author lists.
- `data/open_morphology/manifest.json`, `data/open_morphology/README.md` and
  `data/open_morphology/licenses/` for morphology data.
- `data/licenses/themes/`, `data/licenses/fonts/` and
  `data/licenses/icons/` for themes, fonts and icons.
- `pkg/kb/eval/fixtures/external/manifest.json`, `NOTICE.md` and
  `licenses/` for the external evaluation fixtures. Keep the per-row Tatoeba
  author column and the RuSpellGold source/caveat notice with the fixtures.

The Android app shows the same texts under Settings → About → Licenses and data.

## Enforcement in code and CI

The public data pack is generated and checked by Blood code in
`pkg/kb/public_pack/`:

```bash
./build/betterkb gen-public-pack --sources-dir <cache>
./build/betterkb check-public-assets --verify
```

`gen-public-pack` checks the pinned SHA-256 of every source in the cache
before it writes anything. It renders all pack files, license copies and
`manifest.json` deterministically from those inputs. `check-public-assets`
verifies the manifest schema, source pins, license allowlist, every listed file
and license hash and size, unlisted files under `data/public/`, and the
optional `data/public/q6/` pack when present. It also rejects forbidden
non-public filenames, hashes and content tokens.

`python3 tools/gen_morphology_data.py --verify` checks the morphology manifest,
output hashes, sizes and license copies. CI runs it in the `check` job.

`pkg/kb/eval/external_eval_tests.blood` checks the external fixture manifest
schema, license allowlist, file sizes and SHA-256 hashes, verifies every
Tatoeba sample row belongs to the pinned held-out split, checks parser skip
counts and report fields, and checks coverage and deterministic dev/val/test
split metadata for the expanded context v2 and hard-negative fixtures.
`./build/betterkb eval external` runs only committed fixtures with no network
access.

Android Gradle tasks `syncEngineAssets` and `syncLicenseAssets` stage only the
public pack, Q6 models, morphology runtime files, open themes and fonts, and
license texts; `generateEngineDataManifest` writes a generated manifest from
those staged files. The CI `android` job builds debug and release APKs and
checks the APK asset list: required public and license files (including the
engine manifest) must be present and non-public data assets must be absent.

## Rules for new data

1. Record the source URL, revision, input SHA-256, license and changes in the
   relevant manifest.
2. Use only allowlisted licenses. Do not add share-alike or non-commercial
   inputs to `data/public/`, `data/public/q6/` or `data/open_morphology/`.
3. Keep raw downloads, extracted archives and intermediate files outside the
   repository. Commit only the derived files listed in the manifest.
4. Keep attribution files and full license texts with the derived data.
5. Update the relevant docs and run the verification commands in CI. Do not
   mark a data change complete while `check-public-assets` or the morphology
   verification fails.

## Current status and pending items

- The public pack and Q6 models cover Russian and English. The other 47
  language codes in `data/public/languages.tsv` have registry entries and
  layouts but `-` in the dictionary column.
- Emoji keyword search and Russian emoji rules are public. ML emoji scoring
  assets are not part of the public pack.
- The public tree ships only the public data packs and open assets listed
  above. Test-only synthetic data lives in `fixtures/mini/`. The debug private
  profile is an external local data directory and is not part of the repository
  or public CI.
- Public evaluation numbers and public comparison runs are not published as a
  fixed table yet for the internal synthetic suite. External report-only
  fixtures have provenance and a workflow baseline in [eval.md](eval.md); see
  that page for the current evaluation and workflow commands.
