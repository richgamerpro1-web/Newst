# Adegan sinema hero cincin

Satu adegan berputar 18,25 detik (438 gambar, 24 gambar/detik), digambar penuh dengan kode di atas kisi piksel 384x192.

```bash
pip install numpy pillow scipy          # video juga butuh ffmpeg
python3 sinema.py semua                 # semua gambar -> hasil/bingkai (sekitar satu menit di 4 inti)
python3 lembar.py                       # lembar, video, dan pemeriksaan
python3 lembar.py periksa               # pemeriksaan saja
```

Folder hasil bisa dipindah dengan `SINEMA_HASIL=/folder/lain`.

| Berkas | Isi |
|---|---|
| `sinema.py` | tujuh shot, potongan, larut, palet, penempelan hero |
| `alat_langit.py` | awan, cincin, pita cahaya, percik, gunung, pohon, palet dan dither |
| `tokoh.py` | pose hero; semua pikselnya dari rig `../gerak` |
| `naskah_warna.json` | warna rata-rata kasar 12x6 per shot |
| `palet.json` | 60 warna per shot; hitung ulang dengan `sinema.py palet` |
| `hasil/lembar_adegan.png` | lembar kontak: 8 kolom, satu kotak tiap 4 gambar |
| `hasil/lembar_hero.png` | lembar pose hero, diperbesar 3x |
| `hasil/hero_transparan.png` + `.json` | semua pose hero ukuran asli, latar transparan, sel 120x92, jangkar sol sepatu (54,73) |
| `hasil/adegan.mp4` | adegan 1536x768 tanpa suara |

## Aturan yang dijaga

- Hero tidak digambar ulang. Ia ditempel sesudah palet latar dihitung, jadi warnanya persis warna sprite. `lembar.py periksa` membandingkan pikselnya dengan rig (4 gambar larut dilewati karena polanya memang berlubang).
- Larut antar-shot memakai pola titik, bukan bening, supaya badan hero tidak pernah setengah transparan.
- Di shot terakhir hero diperbesar bulat 8x karena lewat dekat kamera; di shot lain satu piksel hero = 2 piksel kisi.
