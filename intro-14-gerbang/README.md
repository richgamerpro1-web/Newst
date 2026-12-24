# Intro 14 Gerbang (100 frame, 30 fps)

Empat belas gerbang emas terbuka, tiap hero keluar dari gerbangnya sendiri, lalu semua berhenti di pose PNG asli (tanpa logo A). Shang-Chi jatuh terakhir.

## Di aplikasi

Diputar setiap aplikasi dibuka oleh `app/src/main/java/id/newst/ui/intro/NewstIntro.kt`. Ketuk untuk melewati.

| Berkas di `app/src/main/assets/intro/` | Isi |
|---|---|
| `gerbang_0..9.webp` | Sheet susunan HP: 93 gambar, 5x2 sel per berkas, sel 216x440, WebP lossless tanpa latar |
| `panggung_malam.webp`, `panggung_fajar.webp` | Latar 960x480 |

Berkas itu ditulis `buat_intro.py`; jangan diubah dengan tangan. Kalau ukuran atau jumlah gambarnya berubah, ubah juga angka di `IntroMath.kt` (diperiksa `IntroSheetsTest`).

## Di folder ini

| Berkas | Isi |
|---|---|
| `intro_hp.mp4` | Susunan HP, 1080x2200 |
| `intro_lebar.mp4`, `intro_lebar.gif` | Susunan lebar dengan letak hero persis gambar asli, 1920x1080 dan 960x540 |
| `sheet/intro_hp_1x.png`, `sheet/intro_lebar_1x.png` | Frame sheet 10x10 tanpa latar, dengan `.json` |
| `sheet/portal_berdiri_*`, `sheet/portal_rebah_*` | Gerbang saja: 48 frame (buka 0-13, hidup 14-37, tutup 38-47), 1x dan 4x |

Perbesar sheet 1x dengan mode *nearest* supaya pikselnya tetap tajam.

- **Gerak hero** diambil apa adanya dari `app/src/main/res/drawable-nodpi/hero_move_*.png` dan `HeroMoveData.kt`. Kode di sini hanya memilih sel serta mengatur letak dan waktunya.
- **Pose akhir** memakai `gerbang-emas/assets/original_heroes/` dan `hero-13/anim/sources/grup_14_hero.png`.
- **Gerbang, serpihan, debu, dan panggung** digambar kode (`gerbang.py`, `buat_intro.py`).

Buat ulang (butuh numpy, pillow, numba, ffmpeg, gifsicle): `python3 intro-14-gerbang/buat_intro.py`. Folder `frames/` (100 PNG 1920x1080) ikut dibuat tetapi tidak di-commit.
