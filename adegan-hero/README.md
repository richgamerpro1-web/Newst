# Adegan jurus 14 hero

Satu adegan untuk tiap hero: ia mengeluarkan jurusnya di atas tebing, percikannya menyalakan sepuluh cincin cahaya di langit, cincin itu menyatu jadi bola, lalu meledak dan menyibak awan tepat saat pukulan terkuatnya kena. Akhir adegan menyambung ke awalnya, jadi bisa diputar berulang.

| Berkas | Isi |
|---|---|
| `video/<hero>_hp.mp4` | Susunan berdiri untuk HP, 648x1320 |
| `video/<hero>_lebar.mp4` | Susunan mendatar, 960x540 |
| `buat_adegan.py` | Urutan adegan, percikan, guncangan, dan pembuatan video |
| `langit.py` | Langit, awan, gunung, tebing, dan cincin cahaya |
| `warna.py` | Warna tiap hero |
| `periksa.py` | Pemeriksaan otomatis |

## Membuat ulang

Butuh Python 3.10+ dengan `numpy pillow numba`, dan `ffmpeg`. Jalankan dari akar repo:

```bash
pip install numpy pillow numba
```

```bash
python3 adegan-hero/buat_adegan.py
```

Satu hero saja, atau satu susunan saja:

```bash
python3 adegan-hero/buat_adegan.py shang-chi --susunan hp
```

Memeriksa hasilnya (piksel hero, sambungan akhir ke awal, jumlah frame video):

```bash
python3 adegan-hero/periksa.py
```

## Mengubah

- **Jurus yang dipakai:** `URUT` di `buat_adegan.py`. Pilihannya nama aksi di `app/src/main/assets/atlas/aksi/<hero>_<aksi>.png`.
- **Warna:** satu baris per hero di `warna.py` (langit, awan, cincin, tepi cincin).
- **Ukuran video:** angka terakhir tiap baris `SUSUNAN` adalah perbesarannya. Pakai bilangan bulat supaya pikselnya tetap tajam.

Gerakan hero diambil apa adanya dari sheet yang dipakai aplikasi, dan waktu hantamannya dari `HeroActData.kt`. Kalau sheet atau datanya berubah, cukup buat ulang. Langit dan efeknya digambar kode, bukan potongan film atau video lain.

Folder ini tidak ikut masuk APK.
