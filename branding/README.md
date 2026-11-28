# សរសេរខ្មែរ · Write Khmer: logo

| File | Use |
|---|---|
| `logo.svg`, `logo-512.png` | App icon (store listing, website). |
| `logo-wordmark.svg`, `logo-wordmark.png` | Icon + name, for banners and the About screen. |
| `../android/app/src/main/res/drawable/ic_launcher_foreground.xml` | Android adaptive-icon foreground (also used for the themed/monochrome icon). |

**Design:** the letter **ស** (the first letter of សរសេរ, "write") in white over a gold pen stroke on deep indigo.
Colours: indigo `#1E3A8A`, white `#FFFFFF`, gold `#F2B632`.

**Font:** letter shapes come from **Noto Sans Khmer** Bold, licensed under the SIL Open Font License 1.1
(`OFL-NotoSansKhmer.txt`). The OFL allows using the glyph outlines in a logo. All text in the SVGs is converted
to outlines, so no font needs to be installed to show them.

**Regenerate** (Python 3 with `fonttools` and `uharfbuzz`, plus the Noto Sans Khmer variable font from
github.com/google/fonts, `ofl/notosanskhmer/`):

```powershell
python tools/branding/make_logo.py NotoSansKhmer[wdth,wght].ttf - android/app/src/main/res branding
```
