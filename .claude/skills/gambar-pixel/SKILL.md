---
name: gambar-pixel
description: Gambar dan animasikan karakter pixel art per piksel dengan Python (tanpa AI gambar berbayar) - jalan kiri/kanan 12 frame, turun dan mendarat, jubah/syal/rambut ikut fisika, baca sprite jadi peta piksel, dan rapikan spritesheet yang sudah ada. Pakai saat user minta sprite, spritesheet, frame jalan, animasi pixel, atau merapikan sheet.
---

# Gambar Pixel

Semua lokal: Python 3 + Pillow + numpy. Tidak ada API, kunci, atau biaya. Balas user dengan bahasa Indonesia santai.

## Batas

- Aset sumber user tidak pernah ditimpa. Tulis hasil ke file baru.
- Frame baru hanya untuk karakter orisinal (nama, bentuk, warna sendiri). Karakter terkenal milik pihak lain, termasuk
  13 hero Marvel di repo ini, tidak digambar atau dianimasikan ulang. Untuk mereka cukup `rapikan.py` pada frame yang sudah ada.
- Bilang batas itu di awal, sebelum mulai kerja.

## Alat

| File | Guna |
|---|---|
| `scripts/mesin.py` | Mesin lukis: palet, peta ASCII, kaki IK, tangan, kain/rambut, garis tepi, GIF |
| `scripts/periksa.py` | Cek otomatis: tembus/melayang dari tanah, warna di luar palet, terpotong, telapak meluncur |
| `scripts/peta_piksel.py` | Sprite -> peta huruf + palet, bisa `--zoom` berkoordinat |
| `scripts/rapikan.py` | Potong frame yang sudah ada, samakan tanah dan titik tengah, susun ulang |
| `contoh/rimba.py` | Karakter orisinal lengkap: jalan + mendarat. Salin ini sebagai awal |

```bash
python3 .claude/skills/gambar-pixel/contoh/rimba.py /tmp/rimba
python3 .claude/skills/gambar-pixel/scripts/peta_piksel.py sprite.png --zoom zoom.png
python3 .claude/skills/gambar-pixel/scripts/rapikan.py sumber.png hasil.png --kolom 12 --baris 5 --ambil 0-11
```

`--ambil 11-0` membalik urutan (mis. naik jadi turun); `--cermin` membalik arah hadap. `rapikan.py` menyetel tiap frame
ke tanah, jadi jangan dipakai untuk frame yang memang sedang melayang. Sumber harus 1x dan latarnya bening.

## Cara bikin karakter

1. Salin `contoh/rimba.py`. Tentukan `Palet` (sekitar 12-18 warna) dan satu warna garis tepi.
2. Gambar `KEPALA` dan `BADAN` sebagai peta ASCII menghadap kanan. Keduanya hanya digeser per piksel utuh, tidak diputar.
3. Isi tekstur `KAKI`/`TANGAN`: satu string = satu irisan, dari sisi belakang ke depan; lebarnya di `WB`/`WF`.
4. Sisi jauh memakai warna lebih gelap dari palet yang sama, bukan warna baru.
5. Urutan lukis: tangan jauh, kaki jauh, kaki dekat, kain, badan, rambut, kepala, tangan dekat.
6. Jalankan, lalu LIHAT lembar periksa dan GIF-nya. Lolos cek otomatis belum berarti bagus.

## Angka penting

- Sel 80x80, `TANAH = 72` (piksel terbawah di baris 71), poros badan di x = 40.
- 12 frame per siklus, sekitar 80 ms per frame. Geser sprite tepat `v` px per frame (bawaan 2), kalau tidak telapak meluncur.
- `kaki()` mengunci sol ke tanah. Kaki jauh memakai `dasar=TANAH - 2` untuk kedalaman.
- `BOB` = naik-turun badan. Kepala menyusul satu frame.
- Jalan: `simulasi_rantai` (berulang mulus). Turun/lompat: `simulasi_sekali` (kain terangkat saat turun, jatuh setelah berhenti).
- Mendarat: turun, tapak menyentuh, jongkok 5-6 px, lalu berdiri. Lihat tabel `TURUN` di contoh.
- Arah kiri = `cermin()`. Kalau ada detail tidak simetris (tulisan, senjata satu sisi), gambar ulang bagian itu.
