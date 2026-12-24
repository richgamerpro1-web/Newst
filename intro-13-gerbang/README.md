# Intro 13 Gerbang (100 frame, 30 fps)

Tiga belas gerbang emas terbuka, tiap hero keluar dari gerbangnya sendiri, lalu semua berhenti persis di pose dan letak PNG asli (tanpa logo A).

| Berkas | Isi |
|---|---|
| `intro_13_gerbang.mp4` | 1920x1080, 30 fps, dengan panggung |
| `intro_13_gerbang.gif` | 768x432, 33 fps (GIF tidak bisa tepat 30 fps) |
| `intro_13_gerbang_transparan.webp` | 1152x648, tanpa latar |
| `frames/0001..0100.png` | 1920x1080, tanpa latar |
| `sheet/intro_100_frame_1x.png` + `.json` | Frame sheet 10x10, sel 384x216, tanpa latar |
| `sheet/portal_berdiri_*`, `sheet/portal_rebah_*` | Frame sheet gerbang saja: 48 frame (buka 0-13, hidup 14-37, tutup 38-47), 1x dan 4x |

Perbesar sheet 1x dengan mode *nearest* supaya pikselnya tetap tajam.

- **Gerak hero** diambil apa adanya dari `app/src/main/res/drawable-nodpi/hero_move_*.png` dan `HeroMoveData.kt`. Kode di sini hanya memilih sel serta mengatur letak dan waktunya.
- **Pose akhir** (frame 93-100) memakai `gerbang-emas/assets/original_heroes/`, potongan persis PNG asli.
- **Gerbang, serpihan, debu, dan panggung** digambar kode (`gerbang.py`, `buat_intro.py`).

Buat ulang (butuh numpy, pillow, numba, ffmpeg, gifsicle, img2webp): `python3 intro-13-gerbang/buat_intro.py`
