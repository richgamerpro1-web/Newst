# Aset pixel MallHunt AI (Pixelbolt)

Semua pixel art di aplikasi dibuat dari **resep JSON** di `recipes/` memakai
[Pixelbolt](https://github.com/skulitom/Pixelbolt) (MIT), lalu diekspor ke strip PNG di
`app/src/main/res/drawable-nodpi/pb_*.png` dan indeks Kotlin `ui/pixel/PixelArtAssets.kt`.

| Resep | Dipakai di |
|---|---|
| `christmas-sky`, `christmas-gift`, `snowfall` | Layar kosong/loading: adegan Natal 2.5D (lapisan bergeser saat HP dimiringkan) |
| `save-sparkle` (turunan contoh `coin-sparkle` Pixelbolt) | Percikan pixel saat promo disimpan |
| `icon-*` (10 ikon 12×12) | Ikon kategori di Radar Global |

## Membuat ulang

```bash
python3 art/pixelbolt/gen_recipes.py          # tulis ulang resep (deterministik)
python3 art/pixelbolt/build_assets.py         # render via npx pixelbolt@0.26.0 → PNG + PixelArtAssets.kt
# atau pakai klon lokal: python3 art/pixelbolt/build_assets.py /path/pixelbolt/bin/pixelbolt.js
```

Butuh Node.js 20+ dan Python 3 + Pillow. Pixelbolt **tidak** ikut masuk APK; yang masuk hanya PNG kecil
(total ±50 KB). Animasi otomatis berhenti bila "Hapus animasi" di pengaturan aksesibilitas Android aktif.
