# Fonts notice

All bundled font files are open-licensed. Full license texts are in
`data/licenses/fonts/`. The project MIT license does not apply to these font
files; each file keeps its upstream license.

| File | Family / weight | License | Provenance |
|---|---|---|---|
| `Manrope-Medium.ttf`, `Manrope-SemiBold.ttf`, `Manrope-Bold.ttf` | Manrope 500/600/700 (default keyboard font) | SIL OFL 1.1 (`OFL-Manrope.txt`) | `googlefonts/manrope` commit `468c0dbe38efa331b80bfe9448256abe27be44c3`, `fonts/ttf/manrope-{medium,semibold,bold}.ttf` |
| `Roboto-Light.ttf`, `Roboto-Regular.ttf`, `Roboto-Medium.ttf`, `Roboto-Bold.ttf` | Roboto | Apache-2.0 (`Apache-2.0-Roboto.txt`) | Existing bundled open fonts (Google Roboto, Apache-2.0) |
| `FiraSans-Regular.ttf` | Fira Sans | SIL OFL 1.1 (`OFL-FiraSans.txt`) | Existing bundled open font; license text from `google/fonts` commit `d50d12f162efc7bde4ce60f64b03949c56c9f317`, `ofl/firasans/OFL.txt` |
| `Montserrat-Regular.ttf` | Montserrat | SIL OFL 1.1 (`OFL-Montserrat.txt`) | Existing bundled open font; license text from `google/fonts` commit `d50d12f162efc7bde4ce60f64b03949c56c9f317`, `ofl/montserrat/OFL.txt` |
| `Oswald-Regular.ttf` | Oswald | SIL OFL 1.1 (`OFL-Oswald.txt`) | Existing bundled open font; license text from `google/fonts` commit `d50d12f162efc7bde4ce60f64b03949c56c9f317`, `ofl/oswald/OFL.txt` |
| `TitilliumWeb-Regular.ttf` | Titillium Web | SIL OFL 1.1 (`OFL-TitilliumWeb.txt`) | Existing bundled open font; license text from `google/fonts` commit `d50d12f162efc7bde4ce60f64b03949c56c9f317`, `ofl/titilliumweb/OFL.txt` |
| `ZillaSlab-Medium.ttf` | Zilla Slab | SIL OFL 1.1 (`OFL-ZillaSlab.txt`) | Existing bundled open font; license text from `google/fonts` commit `d50d12f162efc7bde4ce60f64b03949c56c9f317`, `ofl/zillaslab/OFL.txt` |

## Selection rules

- The Android keyboard font picker and the registry in
  `pkg/kb/assets/fonts.blood` expose as selectable only fonts with both Latin
  and Cyrillic coverage (`Manrope`, `Roboto`, `Fira Sans`, `Montserrat`,
  `Oswald`).
- `TitilliumWeb-Regular.ttf` and `ZillaSlab-Medium.ttf` remain bundled as
  open-licensed assets for the CLI/registry but have no Cyrillic glyphs and are
  not user-selectable in the RU/EN keyboard.
- The default keyboard font is `Manrope-Medium.ttf`; `Manrope-Bold.ttf` is used
  for bold labels. Removed legacy values (`Gilroy-*`, `HelveticaNeue.ttf`,
  `flicon.ttf`, `fliconsettings.ttf`, `flbadges.ttf`) and unknown values fall
  back to `Manrope-Medium.ttf` in `KeyboardFonts.normalize` and
  `KeyboardCanvas.reloadFont`.
- `NotoColorEmojiCompat.ttf` is not bundled: Android draws emoji with the system
  emoji font.

## SHA-256 of bundled files

| File | Bytes | SHA-256 |
|---|---|---|
| `Manrope-Medium.ttf` | 144696 | `502ee33a6e140ad6ef10ef8b762a8e5cf01f33316f318800795725f4cfd539d9` |
| `Manrope-SemiBold.ttf` | 145104 | `f43edb46a08e1538413ea2383ef01ed93cdab191a2c57d2489d9590985858cf7` |
| `Manrope-Bold.ttf` | 146104 | `484d10f0683e9e9f588de978f70cd3ad17cb3522bc0ca6efc4491c83429d323c` |
| `Roboto-Light.ttf` | 162420 | `e7ea653ddec2d2a74d0dcbff099c009cc7469ec323a50c89a2915ce44ca4c0b4` |
| `Roboto-Regular.ttf` | 171272 | `017c0be9aaa6d0359737e1fa762ad304c0e0107927faff5a6c1f415c7f5244ed` |
| `Roboto-Medium.ttf` | 171656 | `e35252aa3dc2e84e9d7211586fee9aede2a426d3230c8b131881d985f16ff836` |
| `Roboto-Bold.ttf` | 170348 | `c9cc991deb5d27f267830a19f2301eb164d9e61ec08669c1a1a291c5620ff40a` |
| `FiraSans-Regular.ttf` | 440560 | `b89e7484258508a768db6059a1de1a6229a9fa66a25b6f97804429afbb878d1d` |
| `Montserrat-Regular.ttf` | 245708 | `077cdab15161232a9ba7124d2ddd7a9425145750788e9a966c156cc66274f525` |
| `Oswald-Regular.ttf` | 91400 | `264639732f5adf80fac1e4a9ef3f0eb58e58b5aead07850087662dedeba11b12` |
| `TitilliumWeb-Regular.ttf` | 57392 | `189cc1458ad1364bc49e46f5e41dc33165e2dd6d66f3df3be2f224934c413190` |
| `ZillaSlab-Medium.ttf` | 242968 | `aadc72a76ca45db39099034966fc81097289f450253f609778ea94c18ac04760` |
