# Synthetic fixture corpus for Blood/CLI/mobile tests

This directory is a small, authored, synthetic fixture corpus used by tests
instead of the legacy `data/` files (old frequency lists, next-word models,
emoji ML assets, morphology pack, themes and `.jet` archives). It contains no
private, scraped, share-alike or third-party data.

License: MIT, same as the repository root `LICENSE` (own project work).

## Contents and formats

- `ru_frequency.txt`, `en_frequency.txt`: space-separated `word count` lines
  with controlled counts, typos/negative cases absent and a fixed prefix pool.
- `ru_next_words.bin`: minimal `RNW2` next-word table (19 words, bigrams,
  one trigram, one `ё` pair) read by `kb.nextword`.
- `en_nwpv3.idx`: minimal little-endian `nwpv3` model (50 words, 7 hints).
- `emoji_rules.tsv`, `emoji_keywords.tsv`, `emojis.json`: tiny emoji rules,
  keyword index and catalog used by keyboard/emoji tests.
- `ml/emoji_dictionary.cereal`, `ml/emoji_keywords.cereal`: tiny length-prefixed
  cereal dictionaries; `ml/emoji_net_weights.bin` is a minimal `BKEM` weight
  file (8 vocab, dims 2/2/3/2/2, 3 classes); `ml/main_char_dictionary.txt` is
  its matching 8-entry vocabulary.
- `q6/q6_en.bin`, `q6/q6_ru.bin`: minimal `BKLM v1` context models used by
  fixture loader tests. They live under `q6/` so loading the root fixture as a
  keyboard data dir keeps context models absent unless a test installs them.
- `themes.tsv` (Fresh, Graphite, AMOLED), `chameleon.tsv`, `extensions.tsv`,
  `accents.tsv`, `ru_engine_junk.txt`: small authored tables; language registry
  metadata is copied from the project-authored `data/public/languages.tsv`
  (MIT) with a tiny German stub at `dicts/de.txt`.
- `open_morphology/`: authored rule tables, tiny word lists and deterministic
  `BMKS` hash filters for the morphology guard.
- `jet/resourceArchive-fixture.jet`: minimal FLsa archive with two entries.

All binary fixtures were authored synthetically for tests; no legacy `data/`
bytes are copied. Regenerate or extend them with your own fixture edits; keep
the synthetic provenance note and update `manifest.json` hashes when files
change.

Tests that need full-size public data use `data/public/` and
`data/open_morphology/` directly. The optional private lane, when present on
the owner machine, is a local non-committed data directory outside the
public CI; public CI never requires it.
