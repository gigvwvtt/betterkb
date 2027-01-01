# Synthetic fixture corpus for Blood, CLI and mobile tests

`fixtures/mini/` is a small authored corpus used by tests instead of full-size
data packs. It contains no private, scraped, share-alike or third-party data.

License: MIT, same as the repository root `LICENSE` (own project work).

## Contents

- `ru_frequency.txt`, `en_frequency.txt`: `word count` frequency lists with
  controlled counts. They include the common words used by typing,
  suggestion, autocorrect and evaluation tests, plus synthetic padding rows
  for rank-band tests.
- Binary next-word model fixtures read by `kb.nextword` and `kb.en_next`.
- `emoji_rules.tsv`, `emoji_keywords.tsv`, `emojis.json`: small emoji rule,
  keyword and catalog fixture files used by keyboard and emoji tests.
- `ml/emoji_dictionary.cereal`, `ml/emoji_keywords.cereal`,
  `ml/emoji_net_weights.bin`, `ml/main_char_dictionary.txt`: small binary
  fixture files for the optional local emoji model loaders (dictionary and
  keyword data plus a tiny `BKEM` weight file with its vocabulary). None of
  these are part of the public Android data pack.
- `q6/q6_en.bin`, `q6/q6_ru.bin`: minimal `BKLM v1` context model fixtures.
  They live under `q6/` so loading the root fixture as a keyboard data
  directory keeps context models absent unless a test installs them.
- `themes.tsv` (Fresh, Graphite, AMOLED), `chameleon.tsv`, `extensions.tsv`,
  `accents.tsv`, `ru_engine_junk.txt`: small authored tables. Language
  registry metadata uses the public registry format with a tiny German stub
  at `dicts/de.txt`.
- `open_morphology/`: authored rule tables, tiny word lists and deterministic
  `BMKS` hash filters for the morphology guard.
- A minimal two-entry binary archive fixture under `jet/` used by the archive
  parser tests.

All binary fixtures were authored synthetically for tests; no bytes from
private or non-public sources are copied. Extend fixtures by editing these
files and update `manifest.json` hashes and this README when contents change.

Tests that need full-size public data use `data/public/` and
`data/open_morphology/` directly. The optional private profile used for local
debug comparison is an external, non-committed data directory configured on
the device; public CI never requires it and never bundles it.
