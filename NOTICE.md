# Third-party data notices

The MIT license in `LICENSE` covers the Blood source code of betterkb.
Bundled data files keep their upstream licenses:

| File | Source | License |
|---|---|---|
| `data/ru_swipe_frequency.txt` | FrequencyWords (Hermit Dave) `ru_50k.txt`/`ru_full.txt`, AOSP LatinIME Russian dictionary, OpenRussian.org rare forms, local supplements | CC BY-SA 4.0; Apache-2.0 (AOSP); CC BY-SA 4.0 (OpenRussian) — full text in `data/ru_swipe_frequency_notice.txt` |
| `data/en_50k.txt` | FrequencyWords `content/2018/en/en_50k.txt` revision `525f9b560de45753a5ea01069454e72e9aa541c6` | CC BY-SA 4.0 (`data/en_frequency_notice.txt`) |
| `data/emoji_keywords.tsv` | muan/emojilib `dist/emoji-en-US.json` | MIT (`data/emoji_keywords_notice.txt`) |
| `data/ru_next_words.bin` | Russian RNW2 table bundled in `Fleksy-11.2.1-3672-RU.apk` (Wave RU mod) | Data from APK; see `docs/reverse-engineering.md` |
| `data/jet/`, `data/en_nwpv3.idx` | FLsa `.jet` archives and extracted files from the APK (`resourceArchive-en-US.jet`, `resourceArchive-ru-RU.jet`) | Assets/data from the user-provided APK; format documented in `docs/reverse-engineering.md` |
| `data/ml/` | `emoji_dictionary.cereal`, `emoji_keywords.cereal`, `emoji_net.pt`, `emoji_net.mlmodel`, `main_char_dictionary.txt` extracted from the APK; `emoji_net_weights.bin` is a raw float32 conversion of the TorchScript weights | Assets/data from the user-provided APK |
| `data/fonts/` | APK keyboard fonts (`assets/fonts/*`) plus `NotoColorEmojiCompat.ttf` | Proprietary font files from the user-provided APK (`data/fonts/NOTICE.md`) |
| `data/theme_catalog/`, `data/themes.tsv`, `data/chameleon.tsv` | `themes.json` (115), `fleksy-plain-themes.json` (51), `chameleon.json` (37 apps) from the APK, flattened/merged for betterkb | Assets/data from the user-provided APK |
| `data/languages.tsv`, `data/lang_packs.txt` | Language code list from APK `lang_packs.txt` (49 codes); alphabets/layouts authored for betterkb | Mod/app metadata + MIT |
| `data/dicts/*.txt` | [hermitdave/FrequencyWords](https://github.com/hermitdave/FrequencyWords) `content/2018/<lang>/<lang>_50k.txt` (+ `ja_full.txt`, `tl_full.txt`, `no_50k.txt` for nb) | CC BY-SA 4.0 (`data/dicts/NOTICE.md`) |
| `data/emoji_rules.tsv` | Extracted from `fleksy.ru.test.WaveEmoji` in the APK | Mod data, reconstructed |
| `data/ru_engine_junk.txt`, `data/extensions.tsv` | From the APK assets | Mod/app metadata |

The original `Fleksy-*.apk` is not committed (`.gitignore`); the extracted
proprietary font, theme, `.jet`/next-word and emoji-ML assets listed above come
from the user-provided APK and keep the rights of their original authors. The
MIT license applies to the Blood source code and to files marked MIT only.
Play Billing/Firebase/cloud-store resources are not included.
