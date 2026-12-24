# avengers-13/anim — animasi pixel dari sprite avengers-13

File di sini **baru dan terpisah**. PNG asli di `avengers-13/` tidak diubah. Aplikasi memakai sebagian hasilnya
untuk reaksi hero di Mode Swipe (lihat [Aset aplikasi](#aset-aplikasi-mode-swipe)).

Animasi idle dan walk dibuat dari pixel sprite asli yang diperkecil ke 1x (skala asli 4x). Animasinya satu arah,
sesuai pose asli, dan tidak ada warna RGB baru.

## Pratinjau

**Idle 16 frame, 14 hero** (napas bertahap, kedip, gerakan ikutan, efek):

![Idle 14 hero](all_13_idle_preview.gif)

**Siklus jalan 8 frame** (versi pertama, tidak dipakai aplikasi lagi; penggantinya ada di [Gerak di panggung aplikasi](#gerak-di-panggung-aplikasi-gerak)):

| Captain America | Black Panther | Hawkeye | Hulk | Thor | Tony berdiri |
|---|---|---|---|---|---|
| ![](captain-america/out/captain_america_walk.gif) | ![](black-panther/out/black_panther_walk.gif) | ![](hawkeye/out/hawkeye_walk.gif) | ![](hulk/out/hulk_walk.gif) | ![](thor/out/thor_walk.gif) | ![](iron-man-standing/out/iron_man_standing_walk.gif) |

**Serangan, spesial, dan ultimate Captain America, Iron Man, dan Thor** (111 frame dari gambar gerakan pemilik repo; lihat [cara kerja](#cara-kerja)):

| | Serangan | Spesial | Ultimate |
|---|---|---|---|
| Captain America | ![](captain-america/out/aksi/captain_america_attack.gif) | ![](captain-america/out/aksi/captain_america_special.gif) | ![](captain-america/out/aksi/captain_america_ultimate.gif) |
| Iron Man | ![](iron-man/out/aksi/iron_man_attack.gif) | ![](iron-man/out/aksi/iron_man_special.gif) | ![](iron-man/out/aksi/iron_man_ultimate.gif) |
| Thor | ![](thor/out/aksi/thor_attack.gif) | ![](thor/out/aksi/thor_special.gif) | ![](thor/out/aksi/thor_ultimate.gif) |

**Lembar adegan Doctor Strange** (80 frame dari lembar gerakan pemilik repo, latar hitamnya sudah bening; di aplikasi menjadi badan adegan barunya di bawah ini):

![](doctor-strange/out/aksi/doctor_strange_scene.gif)

**Adegan, jurus, dan gaya santai** (28 aksi, 2.966 gambar berbeda, 30 gambar per detik; lihat [Jurus, gaya santai, dan adegan](#jurus-gaya-santai-dan-adegan)). GIF ini 15 gambar per detik:

![Doctor Strange melihat masa depan, Iron Man menjentikkan jari, dan Thor berganti senjata](preview/hero_adegan.gif)

![Jurus dua belas hero](preview/hero_jurus.gif)

![Gaya santai tiga belas hero](preview/hero_gaya.gif)

**Hero berjalan di atas ikon aplikasi** (tampilan aplikasi yang dirender di komputer; lihat [README utama](../../README.md#hero-berjalan-di-atas-ikon-aplikasi)):

![Hero berjalan di atas navigasi bawah](preview/hero_desktop_jalan.gif)

![Hulk diangkat lalu dijatuhkan ke tombol chat](preview/hero_desktop_angkat.gif)

![Serangan, spesial, dan ultimate Captain America, Iron Man, dan Thor](preview/hero_aksi_baru.gif)

**Reaksi di Mode Swipe** (simulasi; lihat [README utama](../../README.md#reaksi-hero-pixel-di-mode-swipe)):

| Lewati | Simpan | Kembali | Batal | Lempar cepat | Tiap 10 simpanan | Saat dibuka | Dek selesai |
|---|---|---|---|---|---|---|---|
| ![](preview/swipe_skip_war_machine.gif) | ![](preview/swipe_save_cap_shield.gif) | ![](preview/swipe_undo_strange_portal.gif) | ![](preview/swipe_cancel_spider_web.gif) | ![](preview/swipe_fast_thor_bolt.gif) | ![](preview/swipe_assemble.gif) | ![](preview/swipe_intro_iron_man.gif) | ![](preview/swipe_empty_strange_aura.gif) |

## Isi

| Animasi | Karakter | Frame | Waktu |
|---|---|---|---|
| idle | ke-13 karakter + `iron-man-standing` | 16 | 110 ms, loop |
| walk_in_place | captain-america, black-panther, hawkeye, hulk, thor, iron-man-standing | 8 | 120 ms, loop |
| attack | captain-america, iron-man, thor | 9, 8, 9 | 850 ms, sekali main |
| special | captain-america, iron-man, thor | 12, 12, 12 | 1,1–1,35 detik, sekali main |
| ultimate | captain-america, iron-man, thor | 16, 16, 17 | 1,55–1,85 detik, sekali main |
| scene | doctor-strange | 80 | 6,2 detik, sekali main |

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
- `out/aksi/` (khusus captain-america, iron-man, thor: `attack`, `special`, `ultimate`; doctor-strange: `scene`), per aksi:
  - `<nama>_<aksi>_sheet_1x.png` dan `_4x.png`: sprite sheet transparan, 6 kolom
  - `<nama>_<aksi>.json`: ukuran dan posisi frame, titik pijak (`foot_x`, `foot_y`), dan urutan main dengan lama tahan tiap frame (`play`)
  - `<nama>_<aksi>.gif`: pratinjau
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

- **attack, special, ultimate** (`out/aksi/`):
  - Asalnya satu gambar JPG berisi 111 pose yang dikirim pemilik repo. Gambarnya diperkecil dan dikompres, jadi pikselnya kabur.
  - Tiap frame dikembalikan ke piksel tegas dengan mencari susunan piksel yang, kalau diperkecil dan dikompres dengan cara yang sama, cocok dengan gambar itu. Warna badannya dibatasi ke palet hero itu sendiri.
  - Pada pose berdiri yang piksel aslinya diketahui, hasilnya sama persis di 99,2% piksel (Captain America), 98,3% (Iron Man), dan 94% (Thor; jubah dan wajahnya di gambar memang sedikit berbeda).
  - Latar abu-abu dan label nomor frame dibuang. Ujung sinar yang terpotong tepi gambar dibulatkan.
  - Tidak ada pose tambahan di antara frame. Yang diatur hanya lama tahan tiap frame: ancang-ancang lebih lama, benturan ditahan sebentar.
  - Aplikasi memakai salinannya di `app/src/main/assets/atlas/aksi/`; urutan mainnya di `pixelengine/data/HeroActionSheets.kt`.
- **scene Doctor Strange** (`out/aksi/doctor_strange_scene*`):
  - Asalnya satu gambar JPG berisi 80 pose berlatar hitam (10 kolom, 8 baris) yang dikirim pemilik repo. Semua pose dipakai dengan urutan yang sama; tidak ada pose tambahan.
  - Pose pertamanya sama dengan sprite diam di atlas, jadi ukuran piksel aslinya dicari dengan mencocokkan keduanya. Hasilnya 1 piksel sheet = 1 piksel sprite aplikasi, dan ukuran badannya tidak berubah saat adegan mulai.
  - Latar hitam dibuat bening. Lingkaran emas dan sihir hijau menjadi cahaya tembus pandang, sehingga cocok di mode terang dan gelap.
  - Derau JPG diredam per piksel sepanjang waktu supaya pose yang diam tidak berkedip.
  - Pada frame 1–14 ujung jubahnya terpotong batas sel gambar. Ujungnya diambil dari sprite diam di atlas, yang jubahnya sama persis.
  - Aplikasi tidak memutar lembar ini langsung. `gerak/adegan_strange.py` memakai ke-80 posenya sebagai badan adegan yang baru.

## Gerak di panggung aplikasi (`gerak/`)

Hero yang berjalan di atas navigasi bawah memakai `app/src/main/res/drawable-nodpi/hero_move_<nama>.png`: satu sheet per
hero, 30 gambar per detik, semuanya menghadap kanan. Isinya digambar oleh rig di [`gerak/`](gerak/): kepala, badan, dan
senjata dari piksel sprite asli hero itu sendiri, sedangkan lengan dan kaki yang harus menekuk (serta bagian yang di
sprite aslinya tertutup, misalnya badan tegak War Machine) digambar ulang per piksel dengan palet warna hero yang sama.

| Rangkaian | Hero | Keterangan |
|---|---|---|
| diam, mulai, jalan, henti, henti2 | 13 | Bernapas, langkah pertama, satu putaran jalan (28–36 gambar), dan berhenti dari kaki mana pun |
| ancang, udara, tapak | 9 yang berdiri | Jongkok, melayang, menapak |
| bangun | Iron Man | Dari pose mendarat berlutut (sprite aslinya) sampai berdiri |
| layang, turun, naik | War Machine, Falcon, Doctor Strange, Vision | Melayang, turun sampai menapak di lantai, lepas landas |
| tembak, ayun, salto, jatuh, darat | Spider-Man | Menembak jaring, berayun, salto, jatuh, mendarat. Jaringnya digambar aplikasi, hanya selama ia berayun. |

- **Telapak tidak meluncur.** Tiap gambar punya geseran badannya sendiri, dihitung dari telapak yang sedang menapak. Di
  aplikasi badan hanya berpindah sebanyak itu, bersama gambarnya. `HeroMovesTest` memeriksanya dari piksel sheet: satu
  titik lantai yang sama tertutup telapak 56–61% dari satu putaran jalan.
- **Jubah, rambut, dan senjata** disimulasikan (rantai Verlet) atau digerakkan menyusul badan.
- **Data geraknya** (`HeroMoveData.kt`) ditulis `gerak/kotlin.py`; jangan diubah dengan tangan.

### Jurus, gaya santai, dan adegan

Aksi panjang ada di `app/src/main/assets/atlas/aksi/<nama>_<jenis>.png`, digambar rig yang sama, 30 gambar per detik.
Angka di tabel = jumlah gambar berbeda.

| Hero | Jurus | Gaya santai | Adegan |
|---|---|---|---|
| War Machine | 114: rentetan meriam bahu, tembakan pergelangan, roket kecil | 63: memeriksa senjata | |
| Falcon | 127: tebasan sayap, hantaman angin, drone menembak | 130: meregangkan sayap, drone hinggap di lengan | |
| Doctor Strange | 120: perisai mandala, lalu pukulan lewat dua gerbang | 116: jubahnya usil menepuk pipinya | 235: melihat masa depan |
| Spider-Man | 125: sapuan kaki, *handspring*, pukulan naik, salto mundur | 127: jongkok, firasat bahaya, garuk kepala | |
| Vision | 132: sinar dari dahi, lalu memadat dan jatuh menghantam | 135: menembus lantai dan muncul lagi | |
| Hawkeye | 105: panah biasa, listrik, dan peledak | 76: memutar dan melempar-tangkap panah | |
| Scarlet Witch | 83: dua bola sihir menyatu lalu dilontarkan | 77: bola sihir berpindah tangan | |
| Captain America | 60: terjang perisai | 57: lempar-tangkap perisai sambil hormat | |
| Thor | | 59: memutar pedang | 221: pedang ke punggung, palu petir, lalu kapak |
| Hulk | 76: tepuk guntur, lalu menghantam lantai | 59: memukul dada dan meraung | |
| Iron Man | 112: bola daya dihantamkan ke lantai | 51: layar cahaya di lengan | 226: jentikan jari, "I am Iron Man." |
| Black Widow | 73: rentetan tongkat listrik, tendangan putar, sengatan lantai | 64: memutar tongkat, mengibas rambut | |
| Black Panther | 73: tiga cakaran, lalu ledakan energi | 70: meregang seperti kucing | |

- **Menyambung tanpa loncatan.** Gambar pertama dan terakhir tiap aksi sama persis dengan gambar pertama pose diamnya, dan badannya kembali ke titik berangkat. `HeroActSheetsTest` memeriksanya dari piksel sheet.
- **Bukan salinan adegan film.** Gerakan dan urutan adegannya disusun sendiri.
- **Yang dirancang baru:** efek cahaya, batu, kartu harga, dan palu Thor. Kapak Thor dari lembar gerakan pemilik repo. Badan Doctor Strange di adegannya memakai 80 pose lembar pemilik repo dengan urutan yang sama.
- **Data waktunya** (`HeroActData.kt`) ditulis `gerak/paket_aksi.py`; jangan diubah dengan tangan.

Membuat ulang (hanya butuh Python 3, Pillow, dan numpy):

```bash
cd avengers-13/anim/gerak
python3 paket.py             # gerak semua hero, atau misalnya: python3 paket.py thor cap
python3 kotlin.py            # salin sheet gerak ke aplikasi dan tulis HeroMoveData.kt
# jurus, gaya santai, dan adegan (boleh dibagi ke beberapa proses), lalu HeroActData.kt dari ke-13 hasilnya
python3 paket_aksi.py war falcon strange spider vision hawk scarlet cap thor hulk iron widow panther
python3 paket_aksi.py kotlin
python3 pratinjau_aksi.py    # GIF adegan, jurus, dan gaya santai -> ../preview/
```

## Aset aplikasi (Mode Swipe)

`build_app_assets.py` menulis strip horizontal transparan ke `app/src/main/res/drawable-nodpi/hero_*.png`.
Spesifikasinya ada di `ui/swipe/HeroSwipeAssets.kt`:

| Strip | Frame | Asal |
|---|---|---|
| `hero_idle_<nama>` (14 hero) | 16 | idle di folder ini |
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

- Idle dan walk 8 frame di folder tiap hero **bukan** pose baru yang digambar ulang. Yang di `gerak/` digambar per frame. Tidak ada arah lain (belakang, diagonal); arah kiri adalah cerminan arah kanan.
- Serangan, spesial, dan ultimate dari gambar gerakan pemilik repo ada untuk 3 hero. Sepuluh hero lain memakai jurus dari `gerak/`; baris serangan di atlasnya hanya tampil saat semua hero beraksi serentak ("Kumpul!" dan sesudah pamungkas Hulk), atau kalau sheet jurusnya gagal dimuat.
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
