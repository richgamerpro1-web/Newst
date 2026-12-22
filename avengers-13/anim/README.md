# avengers-13/anim — animasi pixel dari sprite avengers-13

File di sini **baru dan terpisah**. PNG asli di `avengers-13/` tidak diubah. Aplikasi memakai sebagian hasilnya
untuk reaksi hero di Mode Swipe (lihat [Aset aplikasi](#aset-aplikasi-mode-swipe)).

Animasi idle dan walk dibuat dari pixel sprite asli yang diperkecil ke 1x (skala asli 4x). Animasinya satu arah,
sesuai pose asli, dan tidak ada warna RGB baru.

## Pratinjau

**Idle 16 frame, 14 hero** (napas bertahap, kedip, gerakan ikutan, efek):

![Idle 14 hero](all_13_idle_preview.gif)

**Siklus jalan 8 frame** (di file ini kakinya melangkah di tempat; di aplikasi hero berpindah sejauh langkahnya):

| Captain America | Black Panther | Hawkeye | Hulk | Thor | Tony berdiri |
|---|---|---|---|---|---|
| ![](captain-america/out/captain_america_walk.gif) | ![](black-panther/out/black_panther_walk.gif) | ![](hawkeye/out/hawkeye_walk.gif) | ![](hulk/out/hulk_walk.gif) | ![](thor/out/thor_walk.gif) | ![](iron-man-standing/out/iron_man_standing_walk.gif) |

**Hero berjalan di atas ikon aplikasi** (tampilan aplikasi yang dirender di komputer; lihat [README utama](../../README.md#hero-berjalan-di-atas-ikon-aplikasi)):

![Hero berjalan di atas navigasi bawah](preview/hero_desktop_jalan.gif)

![Hulk diangkat lalu dijatuhkan ke tombol +](preview/hero_desktop_angkat.gif)

**Reaksi di Mode Swipe** (simulasi; lihat [README utama](../../README.md#reaksi-hero-pixel-di-mode-swipe)):

| Lewati | Simpan | Kembali | Batal | Lempar cepat | Tiap 10 simpanan | Saat dibuka | Dek selesai |
|---|---|---|---|---|---|---|---|
| ![](preview/swipe_skip_war_machine.gif) | ![](preview/swipe_save_cap_shield.gif) | ![](preview/swipe_undo_strange_portal.gif) | ![](preview/swipe_cancel_spider_web.gif) | ![](preview/swipe_fast_thor_bolt.gif) | ![](preview/swipe_assemble.gif) | ![](preview/swipe_intro_iron_man.gif) | ![](preview/swipe_empty_strange_aura.gif) |

## Isi

| Animasi | Karakter | Frame | Waktu |
|---|---|---|---|
| idle | ke-13 karakter + `iron-man-standing` | 16 | 110 ms, loop |
| walk_in_place | captain-america, black-panther, hawkeye, hulk, thor, iron-man-standing | 8 | 120 ms, loop |

**`iron-man-standing` (Tony berdiri) adalah pose baru**, karena sprite Iron Man asli berpose mendarat. Isinya
digabung dari pixel yang sudah ada (lihat `iron-man-standing/make_stand.py`):
- badan dan kaki dari pose berdiri Captain America, tanpa perisai dan dengan separuh kiri dicerminkan;
- warnanya diganti ke palet armor Iron Man sendiri;
- helm diambil dari sprite Iron Man, dengan lubang tembus di dalamnya ditambal;
- arc reactor dicat di tengah dada.

Isi folder setiap karakter:
- `base_1x.png`: sprite asli yang diperkecil 4x dengan nearest-neighbor
- `out/idle/`:
  - `<nama>_idle_sheet_1x.png` dan `_4x.png`: sprite sheet horizontal transparan
  - `<nama>_idle.json`: ukuran frame, posisi x/y/w/h, ms, dan loop
  - `frames/idle_NN.png` (1x) dan `idle_NN_4x.png`
  - `<nama>_idle.gif`: pratinjau, warnanya dikompres
- `out/` (khusus 6 karakter yang punya animasi walk): `<nama>_walk_sheet_1x.png`/`_4x.png`, `<nama>_walk.json`, `frames/walk_NN*.png`, dan GIF

Di folder ini sendiri:
- `idle_index.json`: daftar semua sheet idle
- `idle_report.json`: hasil cek per karakter
- `all_13_idle_preview.gif`: pratinjau gabungan
- `pulihkan_frame.py`: menyusun ulang 83 frame serangan dan spesial yang di `app/src/main/assets/atlas/` badannya terpotong atau melar, hanya dari piksel sprite aslinya. Lihat [sebelum dan sesudah](preview/frame_utuh.png) dan daftarnya di `frame_utuh.json`. Hasilnya di `app/src/main/assets/atlas/utuh/` dan dipasang aplikasi saat atlas dimuat (`HeroAtlas.kt`); file atlas aslinya tidak diubah. Kalau sebuah atlas diganti, jalankan ulang skrip ini.

Tampilkan dengan filter **nearest-neighbor / Point**, tanpa smoothing.

## Cara kerja

- **walk_in_place** (`walk_front.py`, `thor/make_walk.py`):
  - Kaki dibangun ulang per frame dari baris pixelnya sendiri. Lutut naik karena baris paha dan sepatu dibuang, dan telapak terangkat.
  - Badan naik 1 px saat lutut di posisi tertinggi, kecuali Thor.
  - Pada Hulk, bayangan tetap di lantai.
  - Pada Thor, petir dan gagang Stormbreaker menjadi lapisan depan yang diam.
- **idle** (`idle.py`):
  - **Karakter berdiri:** napas bertahap. Perut turun dulu, kepala menyusul satu frame kemudian. Caranya dengan membuang atau menggandakan satu baris paling seragam di betis dan di pinggang.
  - **Karakter melayang:** naik-turun 2 px mengikuti kurva sinus.
  - **Gerakan ikutan:** rambut, kepalan, anak panah, jubah, sayap, dan kaki menyusul satu ketukan (maksimal 1 px).
  - **Efek:**
    - Kedip 3 frame.
    - Petir dan energi merah muda yang terlepas dari badan memudar lalu muncul lagi.
    - Api Iron Man memanjang dan memendek.
    - Cahaya Doctor Strange dan War Machine berdenyut. Hanya alpha-nya yang berubah.
    - Sarung tangan Black Widow berdenyut.
    - Drone Redwing melayang dengan fase sendiri.

## Aset aplikasi (Mode Swipe)

`build_app_assets.py` menulis strip horizontal transparan ke `app/src/main/res/drawable-nodpi/hero_*.png`.
Spesifikasinya ada di `ui/swipe/HeroSwipeAssets.kt`:

| Strip | Frame | Asal |
|---|---|---|
| `hero_idle_<nama>` (14 hero) | 16 | idle di folder ini |
| `hero_walk_<nama>` (6 hero) | 8 | siklus jalan di folder ini; dipakai hero yang berjalan di atas navigasi bawah |
| `hero_cap_throw` | 1 | Captain America tanpa perisai: perisai dibuang, separuh kiri badan dicerminkan |
| `hero_shield_spin` | 8 | perisai dipotong dari sprite Captain America, lalu diputar (dipipihkan dan dicerminkan) |
| `hero_strange_portal` | 40 | sheet pengguna `sources/strange_portal_sheet.webp` (portal emas) |
| `hero_strange_aura` | 48 | sheet pengguna `sources/strange_aura_sheet.webp` (frame 013–060, api emas; label nomor frame di tiap sel dibuang) |
| `hero_ironman_land` | 41 | sheet pengguna `sources/ironman_land_dust_sheet.webp` (mendarat, berdiri, jadi debu) |

**Cara sheet pengguna dirapikan:**
- **Masalah aslinya:** keduanya pixel art yang sudah diperbesar dengan skala tidak bulat, berbentuk WEBP lossy, dan punya cahaya lembut.
- **Strange:**
  - diperkecil tepat 1/1,5 menjadi sel 75×60;
  - bagian yang bocor dari sel di atasnya dibuang.
- **Iron Man:**
  - grid pixel 3 px dideteksi per sel, lalu diambil median 3×3 di tiap pixel;
  - label baris dan nomor frame dilewati.
- **Pembersihan yang sama untuk keduanya:** transparansi dibuat tegas (tanpa alpha setengah) dan semua frame memakai satu palet 48 warna supaya warnanya tidak berkedip.
- **Hasilnya:** sedikit lebih lembut daripada sprite avengers-13 yang asli bersih.

`make_swipe_previews.py` merender GIF di `preview/` dengan strip dan timeline yang sama dengan aplikasi (port Python
dari `HeroReactionMath`). GIF ini simulasi, bukan rekaman HP.

## Batasan (terus terang)

- Ini **bukan** pose baru yang digambar ulang. Tidak ada arah lain (belakang, samping, diagonal).
- Idle berupa napas/melayang dengan gerakan ikutan dan efek. Jumlah frame yang benar-benar berbeda ada di `idle_report.json` (`distinct_frames`).
- Walk hanya dibuat untuk 5 karakter yang berdiri dengan kaki terpisah, ditambah Tony berdiri (`iron-man-standing`). Iron Man asli (pose mendarat), karakter yang terbang atau melayang, dan Black Widow (kaki menyilang) tidak cocok untuk metode ini.

## Membuat ulang

Butuh Python 3, Pillow, numpy, scipy, dan [sprite-forge](https://github.com/isabellagreco1997/sprite-forge) (MIT,
`pip install -e sprite-forge`). Sprite-forge tidak disalin ke repo ini.

```bash
python3 iron-man-standing/make_stand.py   # pose berdiri Tony -> iron-man-standing/base_1x.png
python3 walk_front.py            # walk: captain-america, black-panther, hawkeye, hulk, iron-man-standing
python3 thor/make_walk.py        # walk: thor
python3 make_walk_manifests.py   # JSON walk
python3 idle.py                  # idle ke-13 karakter + iron-man-standing + idle_report.json
python3 make_idle_preview.py     # pratinjau gabungan + idle_index.json + validasi sheet
python3 build_app_assets.py      # strip hero_* untuk Mode Swipe -> app/src/main/res/drawable-nodpi
python3 make_swipe_previews.py   # GIF simulasi reaksi Mode Swipe -> preview/
python3 make_feed_stage_preview.py   # GIF feed_stage_*: simulasi panggung lama, sudah diganti hero berjalan
```
