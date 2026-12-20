# Skill agen (Claude Code)

Folder ini berisi skill untuk agen pemrograman (Claude Code). Claude Code memuatnya otomatis setiap kali sesi membuka repo ini.
Skill ini **tidak** ikut masuk ke APK dan tidak memengaruhi build Gradle.

## Sumber dan lisensi

| Skill | Sumber | Lisensi |
|---|---|---|
| `pixelbolt-pixel-art` | [skulitom/Pixelbolt](https://github.com/skulitom/Pixelbolt) 0.26.0 (`npx pixelbolt skill install`) | MIT (`pixelbolt-pixel-art/LICENSE`) |
| `ui-ux-pro-max`, `design`, `design-system`, `brand`, `ui-styling`, `banner-design`, `slides` | [nextlevelbuilder/ui-ux-pro-max-skill](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill) (`.claude/skills`) | MIT (`_licenses/ui-ux-pro-max-skill-LICENSE`); `ui-styling` memakai Apache-2.0 (`ui-styling/LICENSE.txt`), font di `ui-styling/canvas-fonts` memakai SIL OFL (file `*-OFL.txt`) |
| `design-md`, `taste-design`, `extract-design-md`, `enhance-prompt`, `shadcn-ui`, `site-md`, `extract-static-html`, `generate-design`, `manage-design-system`, `upload-to-stitch`, `code-to-design`, `stitch-loop`, `react-components`, `react-native`, `react-vite-dashboard`, `remotion` | [google-labs-code/stitch-skills](https://github.com/google-labs-code/stitch-skills) (`plugins/*/skills`) | Apache-2.0 (`_licenses/stitch-skills-LICENSE`) |
| `last30days` | [mvanhorn/last30days-skill](https://github.com/mvanhorn/last30days-skill) commit `827d108` | MIT (`last30days/LICENSE`); catatan repo ini di `last30days/NEWST.md` (hanya sumber gratis tanpa kunci) |

Semua skill disalin apa adanya dari upstream, tanpa diubah.

## Yang perlu disiapkan

- **Langsung bisa dipakai:** `pixelbolt-pixel-art` (butuh Node.js 20+, berjalan lewat `npx`), `ui-ux-pro-max`, `design-system`, `brand`, `ui-styling`, `banner-design`, `slides`, `design-md`, `taste-design`, `extract-design-md`, `enhance-prompt`, `shadcn-ui`, `site-md`, `extract-static-html`.
- **Butuh API key model gambar:** fitur logo dan ikon di skill `design` (Gemini atau layanan sejenis). Simpan key di `.env` lokal, jangan di-commit.
- **Butuh server MCP Google Stitch:** `generate-design`, `manage-design-system`, `upload-to-stitch`, `code-to-design`, `stitch-loop`, `react-components`, `react-native`, `react-vite-dashboard`, `remotion`.

## Catatan untuk repo ini

- Aplikasi ini memakai Kotlin + Jetpack Compose. Skill yang menghasilkan React, Vite, shadcn atau React Native berguna untuk mockup dan pratinjau HTML, bukan untuk kode aplikasi.
- `DESIGN.md` di akar repo bisa diperbarui dengan `design-md` atau `taste-design`.
- Aturan repo tetap berlaku: jangan ubah aset Avengers.
