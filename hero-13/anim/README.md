# hero-13/anim — animasi pixel dari sprite hero-13

File di sini **baru dan terpisah**. PNG asli di `hero-13/` tidak diubah. Aplikasi memakai sebagian hasilnya
untuk reaksi hero di Mode Swipe (lihat [Aset aplikasi](#aset-aplikasi-mode-swipe)).

Hasil idle kaku yang lama sudah dihapus dari repo; skripnya (`idle.py`) tetap disimpan.

## Pratinjau



**Serangan, spesial, dan ultimate Captain America, Iron Man, dan Thor** (111 frame dari gambar gerakan pemilik repo; lihat [cara kerja](#cara-kerja)):

| | Serangan | Spesial | Ultimate |
|---|---|---|---|
| Captain America | ![](captain-america/out/aksi/captain_america_attack.gif) | ![](captain-america/out/aksi/captain_america_special.gif) | ![](captain-america/out/aksi/captain_america_ultimate.gif) |
| Iron Man | ![](iron-man/out/aksi/iron_man_attack.gif) | ![](iron-man/out/aksi/iron_man_special.gif) | ![](iron-man/out/aksi/iron_man_ultimate.gif) |
| Thor | ![](thor/out/aksi/thor_attack.gif) | ![](thor/out/aksi/thor_special.gif) | ![](thor/out/aksi/thor_ultimate.gif) |

**Lembar adegan Doctor Strange** (80 frame dari lembar gerakan pemilik repo, latar hitamnya sudah bening; di aplikasi menjadi badan adegan barunya di bawah ini):

![](doctor-strange/out/aksi/doctor_strange_scene.gif)

**Adegan, jurus, dan gaya santai** (bagian dari 71 aksi, 8.158 gambar berbeda, 30 gambar per detik; lihat [Jurus, gaya santai, dan adegan](#jurus-gaya-santai-dan-adegan)). GIF ini 15 gambar per detik:

![Doctor Strange melihat masa depan, Iron Man menjentikkan jari, dan Thor berganti senjata](preview/hero_adegan.gif)

**Cerita sepuluh hero** (7–8 detik per cerita, 30 gambar per detik, 2 kali ukuran asli; tiap GIF punya lembar bernomor `preview/<nama>_kisah_sheet.png`):

| | |
|---|---|
| ![Enam dron dikunci satu per satu, lalu ditembak jatuh](preview/war_machine_kisah.gif) | ![Falcon berputar penuh di udara dan memotong dron dengan sayapnya](preview/falcon_kisah.gif) |
| ![Spider-Man tertimpa beton, lalu mengangkat dan melemparnya](preview/spider_man_kisah.gif) | ![Jaring cahaya Vision menahan peluru, lalu sinarnya menembus langit](preview/vision_kisah.gif) |
| ![Tiga sasaran, tiga panah tepat di tengah, dan satu panah yang jatuh dari langit](preview/hawkeye_kisah.gif) | ![Sembilan batu dilebur menjadi satu titik, lalu mekar menjadi kupu-kupu](preview/scarlet_witch_kisah.gif) |
| ![Captain America bertahan, lalu palu petir terbang ke tangannya](preview/captain_america_kisah.gif) | ![Hulk meremukkan batu, melompat ke langit, dan jatuh seperti meteor](preview/hulk_kisah.gif) |
| ![Black Widow melewati laser dan melumpuhkan tiangnya](preview/black_widow_kisah.gif) | ![Roh pantera bangkit dan menerkam bersama Black Panther](preview/black_panther_kisah.gif) |

**Berduka untuk Iron Man** (panggung aplikasi yang dirender di komputer, 14 gambar per detik):

![Hero lain mendekat, berlutut, menangis, dan berdoa bergiliran](preview/iron_man_duka.gif)

[Sprite sheet rombongannya](preview/iron_man_duka_rombongan.png) (dibuat sebelum armadanya ditambahkan): 172 gambar bening ukuran asli, 6 kolom, 500 × 112 px per gambar. Gambar 1-99 batu menyala, jentikan jari, dan hancur jadi partikel (15 per detik), 100-115 yang lain mendekat dan berlutut (10 per detik), 116-135 terisak (10 per detik), 136-172 ia tersusun lagi dan semua bangkit (15 per detik).

**Doctor Strange membaca hati Spider-Man** ([sheet](preview/strange_batin_sheet.png)):

![Kenangan Spider-Man mengitari mereka sebagai kartu, pecah satu per satu, dan yang terakhir berubah emas](preview/strange_batin.gif)

**Memakai zirah nano** (3 kali ukuran asli, [sheet](preview/iron_man_zirah_sheet.png)):

![Zirah terserap ke reaktor, lalu mengalir keluar lagi menutup seluruh badannya](preview/iron_man_zirah.gif)

**Armadanya sebelum jentikan** (3 kali ukuran asli, [sheet](preview/iron_man_armada_sheet.png)):

![Sepuluh zirah datang dari kejauhan, melayang di sekelilingnya, ikut mengangkat tangan, lalu melesat pergi](preview/iron_man_armada.gif)

**Jentikan jarinya dari dekat** (4 kali ukuran asli, direkam sebelum armadanya ditambahkan):

![Lima batu menyala, Iron Man berdiri, menjentikkan jari, hancur jadi partikel, lalu tersusun lagi](preview/iron_man_jentikan.gif)

![Jurus dua belas hero](preview/hero_jurus.gif)

![Gaya santai tiga belas hero](preview/hero_gaya.gif)

**Main bareng: kipas aksi dan delapan permainan** (tampilan aplikasi yang dirender di komputer):

![Kipas aksi, lalu bola, cahaya, bintang, balon, balapan, joget, ola, dan bulan](preview/hero_main_bareng.gif)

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
- `out/aksi/` (khusus captain-america, iron-man, thor: `attack`, `special`, `ultimate`; doctor-strange: `scene`), per aksi:
  - `<nama>_<aksi>_sheet_1x.png` dan `_4x.png`: sprite sheet transparan, 6 kolom
  - `<nama>_<aksi>.json`: ukuran dan posisi frame, titik pijak (`foot_x`, `foot_y`), dan urutan main dengan lama tahan tiap frame (`play`)
  - `<nama>_<aksi>.gif`: pratinjau

Di folder ini sendiri:
- `pulihkan_frame.py`: alat lama yang menyusun ulang frame serangan terpotong dari piksel sprite asli. Hasilnya sudah tidak dipakai aplikasi dan sudah dihapus; skripnya disimpan.
- `lembar_utuh.py`: memotong lembar pemilik repo menjadi gambar per frame apa adanya, tanpa gambar tambahan (lihat [Aset aplikasi](#aset-aplikasi-mode-swipe))

Tampilkan dengan filter **nearest-neighbor / Point**, tanpa smoothing.

## Cara kerja

- **idle** (`idle.py`, alat lama):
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
  - Aplikasi memakai salinannya di `app/src/main/assets/atlas/aksi/`; urutan mainnya di `HeroActData.kt`.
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
| War Machine | 114: rentetan meriam bahu, tembakan pergelangan, roket kecil | 63: memeriksa senjata | 214: enam dron mengepungnya, dikunci satu per satu, lalu dijatuhkan dengan meriam bahu, tembakan tanpa menoleh, dan roket kawanan (`gerak/kisah_war.py`) |
| Falcon | 127: tebasan sayap, hantaman angin, drone menembak | 130: meregangkan sayap, drone hinggap di lengan | 210: berputar penuh di udara sambil ditembaki, dua dron dipotong sayapnya, satu ditembak dronenya (`gerak/kisah_falcon.py`) |
| Doctor Strange | 120: perisai mandala, lalu pukulan lewat dua gerbang | 116: jubahnya usil menepuk pipinya | 355: melihat masa depan, dengan babak trans di tengahnya (`gerak/trans_strange.py`); 186: gerbang api (`gerak/gerbang_strange.py`); 194: syal menjadi jubah (`gerak/jubah_strange.py`); 353: membaca hati Spider-Man (`gerak/batin_strange.py`). Lembarnya dicetak `gerak/cetak_adegan.py` |
| Spider-Man | 125: sapuan kaki, *handspring*, pukulan naik, salto mundur | 127: jongkok, firasat bahaya, garuk kepala | 251: dipegang Doctor Strange (`gerak/batin_strange.py`); 218: tertimpa bongkahan beton, mengangkatnya sedikit demi sedikit, lalu melemparnya (`gerak/kisah_spider.py`) |
| Vision | 132: sinar dari dahi, lalu memadat dan jatuh menghantam | 135: menembus lantai dan muncul lagi | 225: jaring cahaya menahan peluru, dilipat menjadi sinar ke langit, satu kepingnya mendarat di telapaknya (`gerak/kisah_vision.py`) |
| Hawkeye | 104: panah biasa, listrik, dan peledak | 76: memutar dan melempar-tangkap panah | 206: tiga panah ke tiga arah, dan panah keempat jatuh tepat di dron yang mengendap di belakangnya (`gerak/kisah_hawk.py`) |
| Scarlet Witch | 83: dua bola sihir menyatu lalu dilontarkan | 77: bola sihir berpindah tangan | 225: lantai retak, sembilan batu mengorbit, lebur menjadi satu titik, lalu mekar menjadi kupu-kupu (`gerak/kisah_scarlet.py`) |
| Captain America | 60: terjang perisai | 57: lempar-tangkap perisai sambil hormat | 231: terdesak sinar sampai berlutut, berdiri lagi, palu petir datang, perisainya dipukul menembus dron (`gerak/kisah_cap.py`) |
| Thor | | 59: memutar pedang | 221: pedang ke punggung, palu petir, lalu kapak |
| Hulk | 76: tepuk guntur, lalu menghantam lantai | 59: memukul dada dan meraung | 219: menangkap dan meremukkan batu, meninju lantai, melompat ke langit, dan jatuh seperti meteor (`gerak/kisah_hulk.py`) |
| Iron Man | 112: bola daya dihantamkan ke lantai | 51: layar cahaya di lengan | 351: batu menyala, armada zirahnya datang (`gerak/armada_iron.py`), "I am Iron Man.", jentikan jari, hancur jadi partikel, tersusun lagi (`gerak/jentik.py`); 266: memakai zirah nanonya (`gerak/pakai_zirah.py`) |
| Black Widow | 73: rentetan tongkat listrik, tendangan putar, sengatan lantai | 64: memutar tongkat, mengibas rambut | 218: melompati, meliuk di bawah, dan menyelam di antara laser, lalu melumpuhkan kedua tiangnya (`gerak/kisah_widow.py`) |
| Black Panther | 73: tiga cakaran, lalu ledakan energi | 70: meregang seperti kucing | 227: kostumnya menyerap tembakan, roh pantera bangkit, menerkam bersamanya, dan mengaum (`gerak/kisah_panther.py`, rohnya `gerak/roh_pantera.py`) |
| Shang-Chi | 123: sepuluh cincin, lima di tiap lengan | 95: memutar cincin | 305: sepuluh cincin raksasa mengikuti tangan dan kakinya (`gerak/cincin_shang.py`, cincinnya dari `sinema/gelang.py`) |

**Gerakan bermain** (`_tendang`, `_joget`, `_sorak`, `_geli`; 14 hero × 4 = 56 sheet) dibuat `gerak/aksi_main.py` dengan rig yang
sama, jadi wajah, kostum, dan senjatanya tidak berubah: menendang bola (36 gambar), joget empat ketukan (73, jeda antarketukan
15 gambar), bersorak dengan dua loncatan (48), dan kegelian saat diusap (44). Dipakai [permainan di aplikasi](../../README.md#hero-berjalan-di-atas-ikon-aplikasi).

- **Gerak Shang-Chi mengalir.** `gerak/luwes.py` menyambung pose kuncinya dengan kurva yang tidak berhenti di tiap kunci; lengan bawah, kepala, dan condong badan menyusul seperti digantung pegas. Gelangnya yang lepas digambar `gerak/logam.py` sebagai cincin tiga dimensi, bukan keping.
- **Menyambung tanpa loncatan.** Gambar pertama dan terakhir tiap aksi sama persis dengan gambar pertama pose diamnya, dan badannya kembali ke titik berangkat. `HeroActSheetsTest` memeriksanya dari piksel sheet.
- **Bukan salinan adegan film.** Gerakan dan urutan adegannya disusun sendiri. Kecuali isi kartu kenangan di bawah ini: itu cuplikan video.
- **Adegan membaca hati** digambar `gerak/batin_strange.py` sebagai dua sheet yang diputar bersamaan, dari rig yang dipakai semua gerak mereka. Jari Doctor Strange yang menutupi kepala Spider-Man ada di sheet Spider-Man, karena ia selalu digambar paling depan. Isi kartunya (`assets/atlas/batin/`, 410 gambar, 23,976 per detik) dipotong dari video pemilik repo oleh `gerak/kartu_batin.py`: hanya bingkainya yang dipotong dan ukurannya dikecilkan. Hak cuplikan itu tetap milik pembuatnya. Orbit, pecah, dan kartu emasnya dihitung aplikasi (`MindCards.kt`).
- **Yang dirancang baru:** efek cahaya, batu, kartu harga, dan palu Thor. Kapak Thor dari lembar gerakan pemilik repo. Badan Doctor Strange di adegannya memakai 80 pose lembar pemilik repo dengan urutan yang sama.
- **Adegan Iron Man** dirangkai `gerak/jentik.py`: badannya dari `sources/ironman_stones_sheet.jpg` (frame 101–172), `sources/ironman_land_dust_sheet.webp` (frame 175–231: jentikannya di 197–199, hancurnya di 215–231), dan gerakan berlutut di sheet geraknya. Yang digambar hanya efeknya: batu, kilat, gelombang, bara, dan partikel. Tiap partikel adalah satu piksel badannya, lepas pada saat piksel itu hilang dari lembarnya; saat kembali, partikel menyusun gambar berlututnya piksel demi piksel.
- **Zirah nano dan armada Iron Man.** `gerak/zirah_iron.py` memotong frame 184 lembar yang sama menjadi kepala, badan, lengan, dan kaki yang bisa digerakkan. Tiap pikselnya punya saat tibanya sendiri, dihitung dari jarak terpendek di dalam badan sejak reaktornya, jadi alirannya merambat seperti di badan sungguhan. Yang digambar baru hanya kepala tanpa helm dan bajunya. Armadanya memakai boneka yang sama; `gerak/armada_iron.py` hanya mengganti tangga warnanya, memutar, dan mengubah besarnya. Selama melayang diam gambarnya 15 per detik supaya sheet adegannya tetap di bawah batas memori.
- **Cerita sepuluh hero** (`<nama>_kisah.png`) selalu dimainkan di lantai; yang bisa terbang mendarat dulu. Badannya rig hero itu sendiri dengan sprite aslinya. Yang digambar baru hanya lawan dan efeknya: dron, batu, beton, tiang laser, papan sasaran, kupu-kupu, dan roh pantera. Alat bersamanya di `gerak/kisah.py`: pecahan yang jatuh menurut gravitasi, putaran badan tanpa piksel cacat, dan tepi kanvas yang memudar supaya yang datang dari langit tidak terpotong garis lurus. Palu yang dipinjam Captain America adalah palu Thor dari `gerak/aksi_thor.py`.
- **Berduka** (`<nama>_duka.png`, semua hero kecuali Iron Man, 234 gambar). Dirangkai `gerak/duka.py` dari gambar yang sudah ada, tanpa menggambar badan baru: dicari urutan yang beda antargambarnya paling kecil, dari pose diam sampai pose berlutut. Lima hero tidak punya gambar berlutut satu kaki (War Machine, Falcon, Doctor Strange, Vision, Captain America); badan mereka diturunkan, dan yang di bawah lantai dipotong. Shang-Chi memakai gambar mendaratnya yang menyamping, dengan cincin api di belakangnya. Air matanya partikel, bukan bagian gambarnya.
- **Data waktunya** (`HeroActData.kt`) ditulis `gerak/paket_aksi.py`; jangan diubah dengan tangan.

Membuat ulang (hanya butuh Python 3, Pillow, dan numpy):

```bash
cd hero-13/anim/gerak
python3 paket.py             # gerak semua hero, atau misalnya: python3 paket.py thor cap
python3 kotlin.py            # salin sheet gerak ke aplikasi dan tulis HeroMoveData.kt
# serangan, jurus, gaya santai, dan adegan (boleh dibagi ke beberapa proses), lalu HeroActData.kt dari ke-14 hasilnya
python3 paket_aksi.py war falcon strange spider vision hawk scarlet cap thor hulk iron widow panther shang
python3 paket_aksi.py kotlin
python3 kartu_batin.py video.mp4 1080:720:0:840    # cuplikan di kartu kenangan; butuh ffmpeg dan videonya, yang tidak disimpan di sini
python3 duka.py              # gerakan berduka dan MournData.kt; jalankan sesudah kotlin.py dan paket_aksi.py
python3 pratinjau_aksi.py    # GIF adegan, jurus, dan gaya santai -> ../preview/
python3 cetak_adegan.py kisah_hulk kisah_widow    # GIF dan lembar bernomor cerita sepuluh hero (kisah_war, kisah_falcon, dan seterusnya) -> ../preview/
```

## Aset aplikasi (Mode Swipe)

`build_app_assets.py` menulis strip horizontal transparan ke `app/src/main/res/drawable-nodpi/hero_*.png`.
Spesifikasinya ada di `ui/swipe/HeroSwipeAssets.kt`:

| Strip | Frame | Asal |
|---|---|---|
| `hero_strange_mandala` | 100 | `sources/strange_mandala_sheet.webp`, semua gambar; dibuat `lembar_utuh.py`, 25 gambar per baris |
| `hero_strange_portal_full` | 100 | `sources/strange_portal_sheet.webp`, semua gambar; dibuat `lembar_utuh.py`, 25 gambar per baris |
| `hero_iron_stones` | 72 | `sources/ironman_stones_sheet.jpg`, frame 101–172, latar biru tuanya dilepas; dibuat `lembar_utuh.py`, 25 gambar per baris |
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
- **Hasilnya:** sedikit lebih lembut daripada sprite hero-13 yang asli bersih.

`make_swipe_previews.py` merender GIF di `preview/` dengan strip dan timeline yang sama dengan aplikasi (port Python
dari `HeroReactionMath`). GIF ini simulasi, bukan rekaman HP.

## Batasan (terus terang)

- Yang di `gerak/` digambar per frame. Tidak ada arah lain (belakang, diagonal); arah kiri adalah cerminan arah kanan.
- Serangan, spesial, dan ultimate dari gambar gerakan pemilik repo ada untuk 3 hero. Sepuluh hero lain memakai jurus dari `gerak/`; baris serangan di atlasnya hanya tampil saat semua hero beraksi serentak ("Kumpul!" dan sesudah pamungkas Hulk), atau kalau sheet jurusnya gagal dimuat.

## Membuat ulang

Butuh Python 3, Pillow, numpy, scipy, dan [sprite-forge](https://github.com/isabellagreco1997/sprite-forge) (MIT,
`pip install -e sprite-forge`). Sprite-forge tidak disalin ke repo ini.

```bash
python3 iron-man-standing/make_stand.py   # pose berdiri Tony -> iron-man-standing/base_1x.png
python3 idle.py                  # alat lama: idle kaku ke-13 karakter (hasilnya tidak lagi disimpan di repo)
python3 make_idle_preview.py     # alat lama: pratinjau gabungan idle
python3 build_app_assets.py      # strip dari lembar pemilik repo -> app/src/main/res/drawable-nodpi (--lama: juga strip kaku lama -> lama/)
python3 lembar_utuh.py pasang    # lembar utuh: mandala, gerbang, dan lima batu
python3 make_swipe_previews.py   # GIF simulasi reaksi Mode Swipe -> preview/
```
