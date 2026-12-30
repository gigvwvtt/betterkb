# Third-party data notices

The MIT license in `LICENSE` covers the Blood source code of betterkb.
Bundled data files keep their upstream licenses:

| File | Source | License |
|---|---|---|
| `data/ru_swipe_frequency.txt` | FrequencyWords (Hermit Dave) `ru_50k.txt`/`ru_full.txt`, AOSP LatinIME Russian dictionary, OpenRussian.org rare forms, local supplements | CC BY-SA 4.0; Apache-2.0 (AOSP); CC BY-SA 4.0 (OpenRussian) — full text in `data/ru_swipe_frequency_notice.txt` |
| `data/en_50k.txt` | FrequencyWords `content/2018/en/en_50k.txt` revision `525f9b560de45753a5ea01069454e72e9aa541c6` | CC BY-SA 4.0 (`data/en_frequency_notice.txt`) |
| `data/emoji_keywords.tsv` | muan/emojilib `dist/emoji-en-US.json` | MIT (`data/emoji_keywords_notice.txt`) |
| `data/ru_next_words.bin` | Russian RNW2 table bundled in `Fleksy-11.2.1-3672-RU.apk` (Wave RU mod) | Data from APK; see `docs/reverse-engineering.md` |
| `data/emoji_rules.tsv` | Extracted from `fleksy.ru.test.WaveEmoji` in the APK | Mod data, reconstructed |
| `data/ru_engine_junk.txt`, `data/lang_packs.txt` | From the APK assets | Mod/app metadata |
| `data/themes.tsv`, `data/chameleon.tsv`, `data/extensions.tsv` | Authored for betterkb | MIT |

No proprietary Fleksy font files, encrypted `.jet` language archives, Play
billing resources, Firebase configs, or the original `themes.json` /
`fleksy-plain-themes.json` asset collections are included in this repository.
