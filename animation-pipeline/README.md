# animation-pipeline — sprite sheet animasi 13 hero lewat Pixelbolt

Hasilnya sprite sheet animasi seperti di [Pixelbolt playground](https://skulitom.github.io/Pixelbolt/playground/), bukan video.
Tiap hero punya satu resep Pixelbolt (`<hero>.pixel.json`) berisi 9 animasi:

| Animasi | Frame | fps | Loop |
|---|---|---|---|
| idle | 8 | 8 | ya |
| walk | 8 | 10 | ya |
| run | 6 | 14 | ya |
| jump | 8 | 12 | tidak |
| land | 6 | 12 | tidak |
| move (fly / dash / leap / swing) | 8 | 10 | ya |
| attack | 8 | 14 | tidak |
| special | 10 | 12 | ya |
| ultimate | 14 | 14 | tidak |

## Menjalankan

Perlu Python 3 dengan Pillow dan numpy, serta Node.js 20+ (Pixelbolt 0.26.0 diunduh otomatis lewat `npx`).

```bash
python3 animation-pipeline/pipeline.py all
```

Langkah terpisah: `inventory`, `characters [--only thor,hulk]`, `verify`.

## Cara kerjanya

1. **Sumber**: `gerbang-emas/assets/original_heroes/<hero>/badan.png`. Ini potongan piksel-persis dari
   `dbxae9c-fafb1ccc-7978-49a0-a555-ceb19548aff8.png`; `inventory` mencocokkannya ulang dengan PNG sumber.
   `avengers-13/` tidak dipakai karena kotaknya ikut memuat piksel tetangga
   (`avengers-13/doctor-strange.png` tertutup lingkaran emas). `heroes/` (1024×1024) adalah gambar lain, bukan perbesaran.
2. **Resep Pixelbolt**: badan asli masuk sebagai simbol grid, dengan satu kunci palet per warna asli dan tanpa kuantisasi.
   Gerak dibuat dari operasi `copy` pita-baris simbol itu: geser, condong per baris, dan squash/stretch vertikal nearest.
   Efeknya memakai operasi Pixelbolt (`ellipse`, `line`, `pixel`, `rect`), sedangkan aura, kilat, dan bayangan sisa
   memakai siluet badan yang diwarnai lewat `remap`.
   Hero dengan lebih dari 255 warna asli (Thor, Doctor Strange, Scarlet Witch, War Machine) melebihi batas palet
   Pixelbolt (256). Badan mereka disimpan sekali sebagai frame tersembunyi `src-b` berisi piksel warna penuh, dan
   frame animasi menyalin dari situ.
3. **Siklus jalan sungguhan** untuk Hawkeye, Iron Man, Captain America, Hulk, dan Black Panther dibuat dengan
   `pixelbolt import --cutout`: piksel kaki asli dipisah lalu diayun. Hasilnya diterima hanya bila pose berdirinya
   identik dengan PNG asli dan cek sambungan kaki Pixelbolt tidak melaporkan frame `weak` atau terpotong
   (lihat `pixelbolt_walk/walk_review.png`).
4. **Render** sepenuhnya oleh Pixelbolt: `pixelbolt render --look --embed-recipe --expect ... --gif`.
   Hasilnya sheet, atlas, frame, APNG, GIF, `preview.html`, dan Godot `.tres`.
5. **Link playground** dari `pixelbolt share`, bila muat dalam batas 16.384 karakter (lihat `output/animations/PLAYGROUND_LINKS.md`).

## Isi `output/animations/<hero>/`

| Berkas | Isi |
|---|---|
| `<hero>.pixel.json` | Resep Pixelbolt (sumber yang bisa diedit) |
| `pixelbolt/<hero>.png`, `.atlas.json` | Sheet dan atlas buatan Pixelbolt (resep tertanam di PNG) |
| `pixelbolt/frames/`, `animations/*.png`, `gifs/*.gif`, `preview.html` | Frame PNG, APNG, GIF ×4, pemutar HTML |
| `sheet_rows.png` + `manifest.json` | Satu baris per aksi, dalam format `AvengersSheetLoader.loadCharacter` di app (`special` → `cast`) |
| `frames@4x/<aksi>/0000.png…` | Urutan PNG ×4 nearest |
| `animation.json` | Metadata: sel, pivot, teknik dan batasan tiap aksi, frameTags, info Pixelbolt |
| `playground_link.txt` | Link playground, atau alasan kenapa tidak ada |
| `pixelbolt_walk/` | Sumber pose cutout, `cuts.json`, dan gambar review jalan (hanya 5 hero) |

## Batasan yang jujur

- Selain siklus jalan cutout, tidak ada pose baru yang digambar. Run, jump, land, attack, special, dan ultimate
  menggerakkan badan asli secara utuh (geser, condong, squash) ditambah efek. Lengan atau senjata tidak bergerak
  terpisah, dan kaki tidak menekuk saat melompat. Pose seperti itu butuh gambar baru; tiap aksi mencatat batasannya
  di `animation.json` (`limitation`).
- Siklus jalan Thor, Scarlet Witch, dan Black Widow tidak bisa dibuat dari kaki asli: kakinya tertutup efek atau
  bersilang. Vision, Spider-Man, War Machine, Falcon, dan Doctor Strange digambar melayang. Untuk 8 hero ini, walk
  hanya berupa bob + condong.
- GIF hero dengan lebih dari 256 warna dibuat oleh Pillow, karena Pixelbolt menolak GIF di atas 256 warna dan tidak
  mau mengkuantisasi. GIF ini hanya pratinjau (dikuantisasi, di atas latar gelap); sheet, frame, dan APNG tetap warna penuh.
- Status lisensi PNG sumber tidak tercatat di repo. Semua hasil di sini adalah turunan dari gambar itu dan mewarisi statusnya.

## Lisensi alat

- Pixelbolt 0.26.0: MIT, <https://github.com/skulitom/Pixelbolt> (skill sudah tersalin di `.claude/skills/pixelbolt-pixel-art/LICENSE`).
- Pillow: MIT-CMU (HPND). numpy: BSD-3-Clause. Keduanya hanya dipanggil, tidak disalin ke repo.
