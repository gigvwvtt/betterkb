# Open frequency dictionaries for betterkb languages

These files are unmodified UTF-8 `word count` lists from **hermitdave/FrequencyWords**
(OpenSubtitles 2018 corpus), fetched with `tools/fetch_language_dicts.py`.

- Upstream: https://github.com/hermitdave/FrequencyWords
- Data path: `content/2018/<lang>/<lang>_<size>.txt`
- License: Creative Commons Attribution-ShareAlike 4.0 International
  (CC BY-SA 4.0), https://creativecommons.org/licenses/by-sa/4.0/
- The existing `data/en_frequency_notice.txt` and
  `data/ru_swipe_frequency_notice.txt` reference upstream revision
  `525f9b560de45753a5ea01069454e72e9aa541c6`; the files below were downloaded
  from the `master` branch on 2026-12-30.

## Files

Each file is stored once per base language and shared by all regional tags
listed in `data/languages.tsv`.

| File | Upstream file | Used by tags |
|---|---|---|
| `ar.txt` | `ar/ar_50k.txt` | ar-AR |
| `bg.txt` | `bg/bg_50k.txt` | bg-BG |
| `ca.txt` | `ca/ca_50k.txt` | ca-ES |
| `cs.txt` | `cs/cs_50k.txt` | cs-CZ |
| `da.txt` | `da/da_50k.txt` | da-DK |
| `de.txt` | `de/de_50k.txt` | de-DE |
| `el.txt` | `el/el_50k.txt` | el-GR |
| `es.txt` | `es/es_50k.txt` | es-ES, es-LA, es-US, es-MX |
| `et.txt` | `et/et_50k.txt` | et-EE |
| `eu.txt` | `eu/eu_50k.txt` | eu-ES |
| `fi.txt` | `fi/fi_50k.txt` | fi-FI |
| `fr.txt` | `fr/fr_50k.txt` | fr-CA, fr-FR |
| `gl.txt` | `gl/gl_50k.txt` | gl-ES |
| `he.txt` | `he/he_50k.txt` | he-IL |
| `hr.txt` | `hr/hr_50k.txt` | hr-HR |
| `hu.txt` | `hu/hu_50k.txt` | hu-HU |
| `id.txt` | `id/id_50k.txt` | id-ID |
| `it.txt` | `it/it_50k.txt` | it-IT |
| `ja.txt` | `ja/ja_full.txt` (only list available; 34,504 lines) | ja-JP |
| `ko.txt` | `ko/ko_50k.txt` | ko-KR |
| `lt.txt` | `lt/lt_50k.txt` | lt-LT |
| `lv.txt` | `lv/lv_50k.txt` | lv-LV |
| `mk.txt` | `mk/mk_50k.txt` | mk-MK |
| `ms.txt` | `ms/ms_50k.txt` | ms-MY |
| `nb.txt` | `no/no_50k.txt` (alias directory for Norwegian) | nb-NO |
| `nl.txt` | `nl/nl_50k.txt` | nl-NL |
| `pl.txt` | `pl/pl_50k.txt` | pl-PL |
| `pt.txt` | `pt/pt_50k.txt` | pt-BR, pt-PT |
| `ro.txt` | `ro/ro_50k.txt` | ro-RO |
| `sk.txt` | `sk/sk_50k.txt` | sk-SK |
| `sl.txt` | `sl/sl_50k.txt` | sl-SI |
| `sq.txt` | `sq/sq_50k.txt` | sq-AL |
| `sr.txt` | `sr/sr_50k.txt` | sr-RS |
| `sv.txt` | `sv/sv_50k.txt` | sv-SE |
| `tl.txt` | `tl/tl_full.txt` (only list available; 10,665 lines) | tl-PH |
| `tr.txt` | `tr/tr_50k.txt` | tr-TR |
| `uk.txt` | `uk/uk_50k.txt` | uk-UA |
| `vi.txt` | `vi/vi_50k.txt` | vi-VN |

`ru-RU` points to the existing `data/ru_swipe_frequency.txt`; `en-US`,
`en-AU`, `en-CA`, `en-IN` and `en-UK` point to the existing `data/en_50k.txt`.
See `data/ru_swipe_frequency_notice.txt` and `data/en_frequency_notice.txt`
for their notices (both are FrequencyWords-based; the Russian file also has
AOSP/OpenRussian supplements and a local supplement).

## Fetch notes / fallbacks

- Every base language except `ja` and `tl` exists upstream as `*_50k.txt`
  (the `*_10k.txt` paths returned HTTP 404; `*_50k.txt` is used instead, which
  is a superset of the 10k list).
- `ja` and `tl` only publish `*_full.txt`; those files were downloaded.
- `nb` is served from the upstream `no` directory.
- All other 35 base languages use the direct `content/2018/<lang>/<lang>_50k.txt` URL.
