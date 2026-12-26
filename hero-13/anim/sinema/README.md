# Adegan sinema hero cincin

Satu adegan berputar 18,25 detik (438 gambar, 24 gambar/detik), digambar penuh dengan kode di atas kisi piksel 384x192.

```bash
pip install numpy pillow scipy          # video juga butuh ffmpeg
python3 sinema.py semua                 # semua gambar -> hasil/bingkai (sekitar satu menit di 4 inti)
python3 cetak.py                       # lembar, video, dan pemeriksaan
python3 cetak.py periksa               # pemeriksaan saja
python3 lakon.py                       # sprite sheet hero + efek seluruh adegan (sekitar setengah menit)
```

Folder hasil bisa dipindah dengan `SINEMA_HASIL=/folder/lain`.

| Berkas | Isi |
|---|---|
| `sinema.py` | tujuh shot, potongan, larut, palet, penempelan hero |
| `alat_langit.py` | awan, cincin, pita cahaya, percik, gunung, pohon, palet dan dither |
| `tokoh.py` | pose hero; semua pikselnya dari rig `../gerak` |
| `cetak.py` | lembar adegan, lembar pose, video, dan pemeriksa |
| `lakon.py` | adegan yang sama sebagai aksi hero: hero dan efeknya saja, tanpa langit |
| `gelang.py` | cincin sebagai benda tiga dimensi: pita logam berukir, sisi dalam gelap, bisa terbenam di tanah |
| `naskah_warna.json` | warna rata-rata kasar 12x6 per shot |
| `palet.json` | 60 warna per shot; hitung ulang dengan `sinema.py palet` |
| `hasil/lakon_lembar.png` | **sprite sheet utama**: 146 kotak, 8 kolom, tiap 3 gambar, hero ada di semua kotak |
| `hasil/lakon_transparan.png` + `.json` | 438 gambar lengkap, latar transparan, sel 192x128, jangkar sol sepatu (96,112) |
| `hasil/lakon.mp4` | aksi itu bergerak, 1152x768 tanpa suara |
| `hasil/lembar_adegan.png` | lembar kontak: 8 kolom, satu kotak tiap 4 gambar |
| `hasil/lembar_hero.png` | lembar pose hero, diperbesar 3x |
| `hasil/hero_transparan.png` + `.json` | semua pose hero ukuran asli, latar transparan, sel 120x92, jangkar sol sepatu (54,73) |
| `hasil/adegan.mp4` | adegan 1536x768 tanpa suara |

## Aturan yang dijaga

- Hero tidak digambar ulang. Ia ditempel sesudah palet latar dihitung, jadi warnanya persis warna sprite. `cetak.py periksa` membandingkan pikselnya dengan rig (4 gambar larut dilewati karena polanya memang berlubang).
- Larut antar-shot memakai pola titik, bukan bening, supaya badan hero tidak pernah setengah transparan.
- Di shot terakhir hero diperbesar bulat 8x karena lewat dekat kamera; di shot lain satu piksel hero = 2 piksel kisi.
- Di `lakon.py` separuh depan cincin memang lewat di muka badan. Piksel hero yang tidak tertutup efek dicek sama persis dengan rig tiap kali skripnya dijalankan.
- Di `lakon.py` cincin selalu punya asal. Yang kecil meluncur di sepanjang lengan bawah lalu lepas lewat telapak (`lepas`), sepuluh yang raksasa menembus lantai sesudah hantaman (`raksasa`) dan pulang ke lengannya.
- Gerak hero di `lakon.py` satu daftar pose (`GERAK`) dengan kurva mulus. Telapak kaki yang menapak diam; kalau harus pindah, ia melangkah.
