# Sampel Hasil Uji — Riset Avengers Pixel Art

Semua file di sini dihasilkan dan diverifikasi langsung di Termux (10–11 Des 2026),
bukan hanya disalin dari dokumentasi repo.

| Folder | Isi | Sumber | Lisensi | Cara reproduksi |
|---|---|---|---|---|
| `character/` | `testhero_sheet.png` 64×64 (4×4), `testhero_sheet.json`, QA `pass` | Agent Skill PixelForge | MIT | `character_gen.py --archetype hero --size 16 --dirs 2 --actions idle,attack --frames 4 --fps 8` |
| `vfx-portal/` | `portal.png` 32×32, 8 frame @ 12 fps + JSON | PixelForge `vfx_gen.py` | MIT | `vfx_gen.py --type portal --size 32 --frames 8 --fps 12` |
| `pixelfx-portal/` | `portal.png` 1216×1044, 72 frame @ 30 fps + JSON Aseprite | pixelfx `arcane/portal` | MIT | `node tools/render.mjs arcane/portal --sheet` |
| `pixelfx-disintegrate/` | 1408×1300, 103 frame @ 30 fps | pixelfx `spawn/disintegrate` | MIT | `node tools/render.mjs spawn/disintegrate --sheet` |
| `pixelfx-arcane-beam/` | 1056×900, 36 frame @ 30 fps | pixelfx `arcane/arcane-beam` | MIT | `node tools/render.mjs arcane/arcane-beam --sheet` |
| `pixelfx-chain-lightning/` | 1240×1144, 55 frame @ 30 fps | pixelfx `lightning/chain-lightning` | MIT | `node tools/render.mjs lightning/chain-lightning --sheet` |
| `pixelfx-shield-block/` | 740×728, 34 frame @ 30 fps | pixelfx `impacts/shield-block` | MIT | `node tools/render.mjs impacts/shield-block --sheet` |

Catatan:
- Format JSON pixelfx mengikuti format Aseprite (`frames[]`, `meta.frameTags`), fps 30, durasi per frame 33 ms.
- Palet bisa diganti lewat opsi `palette` di kode efek (mis. Time Stone → hijau, Iron Man → emas/cyan).
- Untuk rilis publik gunakan karakter homage original; jangan pakai aset/audio Marvel.
