# avengers-13/anim — animasi pixel dari sprite avengers-13

File di sini **baru dan terpisah**. PNG asli di `avengers-13/` tidak diubah, dan aplikasi (`app/`) belum
memakai file ini.

Semua frame dibuat dari pixel sprite asli yang diperkecil ke 1x (skala asli 4x). Animasinya satu arah, sesuai
pose asli, dan tidak ada warna RGB baru.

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
```
