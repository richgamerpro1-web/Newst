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
| `codeart2d` | [0x0funky/agent-sprite-forge](https://github.com/0x0funky/agent-sprite-forge) commit `7c9266a` (`skills/codeart2d`) | MIT (`codeart2d/LICENSE`) |
| `pixel-art-studio` | [Gamezxz/pixel-art-studio](https://github.com/Gamezxz/pixel-art-studio) commit `f8c2466` (tanpa `docs`, `examples`, `pixel-art`) | MIT (`pixel-art-studio/LICENSE`) |
| `pixel-art-motion` | [AmeerBashaK/claude-skills](https://github.com/AmeerBashaK/claude-skills) commit `17150bd` (tanpa `assets`) | MIT atau GPL-3.0; di sini dipakai MIT (`pixel-art-motion/LICENSE`) |
| `gamedev-2d-art-animation-frames` | [claude-dev-suite/claude-dev-suite](https://github.com/claude-dev-suite/claude-dev-suite) commit `522d405` (`skills/gamedev/2d-art/animation-frames`) | MIT (`gamedev-2d-art-animation-frames/LICENSE`) |
| `codixel` | [mankidev/codixel](https://github.com/mankidev/codixel) commit `604a9dc` (tanpa `images`) | MIT (`codixel/LICENSE`) |
| `gambar-pixel` | Dibuat untuk repo ini (Python 3, Pillow, numpy; offline) | Milik repo ini |

Semua skill selain `gambar-pixel` disalin apa adanya dari upstream, tanpa diubah.

## Yang perlu disiapkan

- **Langsung bisa dipakai:** `pixelbolt-pixel-art` (butuh Node.js 20+, berjalan lewat `npx`), `ui-ux-pro-max`, `design-system`, `brand`, `ui-styling`, `banner-design`, `slides`, `design-md`, `taste-design`, `extract-design-md`, `enhance-prompt`, `shadcn-ui`, `site-md`, `extract-static-html`.
- **Pixel art tanpa API key:** `codeart2d` dan `pixel-art-studio` (Python 3, Pillow, numpy), `codixel` (Node.js); `pixel-art-motion` dan `gamedev-2d-art-animation-frames` berupa panduan.
- **Butuh API key model gambar:** fitur logo dan ikon di skill `design` (Gemini atau layanan sejenis). Simpan key di `.env` lokal, jangan di-commit.
- **Butuh server MCP Google Stitch:** `generate-design`, `manage-design-system`, `upload-to-stitch`, `code-to-design`, `stitch-loop`, `react-components`, `react-native`, `react-vite-dashboard`, `remotion`.

## Catatan skill pixel art

- **Hanya jalur gratis.** Skill lain di agent-sprite-forge (`generate2dsprite`, `generate2dmedia`, `video2dsprite`, `generate2dmap`) sengaja tidak dipasang: bawaannya memanggil API gambar/video berbayar. Karena itu, lewati cek `route_media.py` di `codeart2d` dan anggap hasilnya `no-route`. Abaikan juga resep Higgsfield di `pixel-art-motion`.
- `pixel-art-studio` menulis contoh path milik pembuatnya; di repo ini pakai `.claude/skills/pixel-art-studio/scripts`.
- [asaeed/sprite-animation-skill](https://github.com/asaeed/sprite-animation-skill) tidak disalin karena tidak punya lisensi; cukup dibaca di sumbernya.
- **Yang sudah diterapkan di aplikasi:** tempo serangan dan ultimate 13 hero (ancang-ancang, hit-stop, kilatan) lewat `holdTicks` di `AnimBuilders.kt`, diuji di `HeroTimingTest`. Piksel atlas tidak diubah.

## Catatan untuk repo ini

- Aplikasi ini memakai Kotlin + Jetpack Compose. Skill yang menghasilkan React, Vite, shadcn atau React Native berguna untuk mockup dan pratinjau HTML, bukan untuk kode aplikasi.
- `DESIGN.md` di akar repo bisa diperbarui dengan `design-md` atau `taste-design`.
- Aturan repo tetap berlaku: jangan ubah aset Avengers.
