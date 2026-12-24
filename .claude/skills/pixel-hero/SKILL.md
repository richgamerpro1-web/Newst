---
name: pixel-hero
description: Satu alat gabungan untuk semua pekerjaan pixel art di repo ini. Pakai saat diminta membuat, membaca, merapikan, atau menganimasikan sprite/hero (dari satu gambar atau satu lembar pose), memeriksa animasi yang kaku, membuat GIF pratinjau, atau memasang hero baru ke aplikasi. Mulai dari sini sebelum memakai skill pixel art lain.
---

# Pixel hero: dari gambar sampai berjalan di aplikasi

`alat.py` menggabungkan tiga hal yang tadinya terpisah:

| Bagian | Asal | Untuk apa |
|---|---|---|
| Pembaca piksel (`forge_pixelgrid.py`) | agent-sprite-forge (MIT) | gambar yang diperbesar atau kabur menjadi sprite 1x |
| Rig gerak (`avengers-13/anim/gerak`) | dibuat di repo ini | langkah yang menapak, jubah, rambut, senjata, efek, 30 gambar per detik |
| Peta kode (codebase-memory-mcp, MIT) | diunduh lewat `pasang` | menemukan semua tempat yang harus tahu ada hero baru |

Alat lama tetap ada dan tetap bisa dipakai: `alat.py lama` menampilkan daftarnya, `alat.py lama <nama> …` menjalankannya.
Tidak ada perintah yang memanggil layanan berbayar. Pembuat gambar/video AI di agent-sprite-forge sengaja tidak disambungkan (aturan `CLAUDE.md`).

## Perintah

```bash
A=.claude/skills/pixel-hero/alat.py
python3 $A petak gambar.png hasil/hero.png --buang '#000000' --lapis 'api=#f64624,#ff8c28,#ff7828,#ffcc48'
python3 $A lembar lembar.webp hasil/pose --kolom 10 --baris 10 --skala 1.5 --cahaya
python3 $A periksa hasil/pose --putar
python3 $A gif hasil/pose --keluar hasil/pose.gif
python3 $A hero shang            # tanpa nama = semua hero
python3 $A peta DesktopHeroLooks # siapa saja yang memakainya
python3 $A pasang                # unduh codebase-memory-mcp dan agent-sprite-forge
python3 $A lama
```

- **`petak`** mencari ukuran satu piksel seni sendiri, membaca tiap petak, lalu memisahkan latar, cahaya lembut (`*_cahaya.png`), dan lapisan
  yang diminta (`--lapis`). Kisi yang bulat dibaca persis; yang tidak bulat memakai kisi lentur. `--buang` menghapus warna tertentu, misalnya bayangan.
- **`lembar`** memotong lembar pose pada satu kisi dan satu palet, membuang ekor pose di atasnya yang bocor, dan menahan warna yang diam supaya
  tidak berkedip. `--skala` = berapa px gambar untuk satu piksel seni.
- **`periksa`** menjawab satu pertanyaan: apakah ini kaku atau rusak? Ia mencari gambar kembar, loncatan mendadak, warna asing, titik lepas, tepi
  setengah bening, dan sambungan putaran.

## Membuat hero baru

1. **Baca aslinya.** `petak` dulu. Jangan menggambar ulang wajah, baju, atau senjata: piksel hasil `petak` adalah hero-nya.
2. **Taruh di koordinat rig**: kanvas 110x90, baris terbawah sol sepatu di y = 73, simpan sebagai `gerak/data/c_<nama>.png`. `pal.py <nama>`
   mencetak peta hurufnya.
3. **Tulis rangkanya** di `gerak/<hero>.py`. Kepala dan badan = potongan sprite. Lengan dan kaki = baris piksel sepanjang tulang (`Strip`), warnanya
   dari sprite yang sama. Contoh paling lengkap: `shang.py`.
4. **Aksinya** di `gerak/aksi_<hero>.py`: tiap aksi mulai dan berakhir persis di pose diam. Daftarkan di `dasar.py`, `paket.py`, `kotlin.py`, dan
   `paket_aksi.py`.
5. **`alat.py hero <nama>`**, lalu `alat.py peta HERO_IDS` untuk menemukan tempat di aplikasi yang menghitung hero.
6. **Lihat hasilnya** diperbesar 4 kali atau lebih sebelum bilang selesai, dan jalankan `HeroMovesTest`, `HeroActSheetsTest`, serta `DesktopHeroWorldTest`.

## Supaya tidak kaku

- **Telapak yang menapak tidak bergerak di dunia.** Badan yang berpindah di atasnya. Geseran badan ditulis per gambar, bukan kecepatan rata.
- **Ancang-ancang, sentakan, sisa.** Berat pindah dulu, baru anggota badan. Lengan bawah menyusul lengan atas, rambut dan kain menyusul badan.
- **Yang lepas punya beban.** Benda yang dilempar melambat, berbelok, dan kembali ke tangan dengan tangan yang ikut terdorong.
- **Tahan benturannya** 2–4 gambar, lalu lepaskan cepat. Jangan membuat semua gambar sama lamanya.
- **Efek hanya muncul saat ada sebabnya.** Jaring hanya selama berayun, percik hanya di titik benturan.
- **Satu palet per hero.** Cahaya boleh setengah bening, badan tidak.
