# Linimasa kemunculan (30 fps, frame 1–1080, 36 detik)

## Portal "Gerbang Surya" (satu portal, di tanah, posisinya tidak berubah)
Pusat elips (181, 232), jari-jari 132×22 px (perspektif lantai), di kanvas 362×294.

| Frame | Fase | Isi |
|---|---|---|
| 1–60 | partikel | Partikel emas kecil muncul di tanah; garis energi tipis mulai menggambar lingkaran |
| 61–120 | mengembang | Lingkaran emas mengembang; cincin-cincin terbentuk dan mulai berputar |
| 121–180 | menyala | Bukaan makin terang; percikan dan aliran energi keluar |
| 181–240 | penuh | Ukuran penuh; bagian dalam menjadi pusaran emas; tiang cahaya naik |
| 241–270 | stabil | Portal stabil dan bersiap untuk hero pertama |

## 13 hero
Setiap jendela terdiri dari tiga bagian: **naik** (badan muncul dari tepi depan portal, kepala dan bahu dulu, lalu kaki), **tempuh** (bergerak ke formasi), dan **tiba** (diam di posisi akhir).

| # | Hero | Jendela | Naik | Tempuh | Tiba | Titik keluar | Posisi formasi | Gaya |
|---|---|---|---|---|---|---|---|---|
| 01 | Hawkeye | 271–330 | 271–294 | 295–322 | 322 | (105.2, 211.5) | (29.5, 219.5) | langkah |
| 02 | Iron Man | 331–390 | 331–354 | 355–382 | 382 | (221.0, 215.5) | (261.0, 223.5) | zirah |
| 03 | Captain America | 391–450 | 391–414 | 415–442 | 442 | (150.8, 209.0) | (120.5, 217.0) | perisai |
| 04 | Vision | 451–510 | 451–474 | 475–502 | 502 | (250.8, 208.5) | (320.5, 153.5) | kosmik |
| 05 | Thor | 511–570 | 511–534 | 535–562 | 562 | (174.0, 203.5) | (167.0, 216.5) | petir |
| 06 | Scarlet Witch | 571–630 | 571–594 | 595–622 | 622 | (127.5, 203.0) | (74.0, 216.0) | mistik |
| 07 | Black Widow | 631–690 | 631–654 | 655–682 | 682 | (238.2, 209.5) | (295.5, 217.5) | cepat |
| 08 | Hulk | 691–750 | 691–714 | 715–742 | 742 | (196.2, 204.0) | (211.5, 212.0) | berat |
| 09 | Spider-Man | 751–810 | 751–774 | 775–802 | 802 | (220.5, 212.5) | (260.0, 169.5) | lincah |
| 10 | War Machine | 811–870 | 811–834 | 835–862 | 862 | (116.8, 212.5) | (52.5, 163.5) | api |
| 11 | Falcon | 871–930 | 871–894 | 895–922 | 922 | (148.2, 203.0) | (115.5, 146.0) | terbang |
| 12 | Black Panther | 931–990 | 931–954 | 955–982 | 982 | (256.2, 205.5) | (331.5, 213.5) | kuat |
| 13 | Doctor Strange | 991–1080 | 991–1035 | 1036–1060 | 1060 | (189.0, 200.5) | (189.5, 160.5) | final |

### Gerak per hero
- **01 Hawkeye**: Langkah maju yang yakin: naik, lalu berjalan ke kiri dengan hentakan langkah kecil (4 langkah), berdiri dengan pose heroik.
- **02 Iron Man**: Gerak mekanis terkendali: naik stabil, melayang rendah (hover) ke kanan, lalu menapak mantap dengan sedikit hentakan.
- **03 Captain America**: Naik dengan perisai tetap di posisi aslinya, lompatan pendek ke kiri, mendarat dalam pose bertahan.
- **04 Vision**: Naik lembut, melayang ke atas kanan ke posisi udaranya; partikel emas mengorbit tubuh.
- **05 Thor**: Masuk paling kuat: lonjakan energi dan percikan petir emas di portal, lompatan ke kiri tengah, pendaratan dengan semburan percikan.
- **06 Scarlet Witch**: Naik anggun, mengapung turun pelan ke kiri; lingkar titik-titik emas berputar di bawah kaki; pendaratan lembut.
- **07 Black Widow**: Naik cepat, lalu melesat ke kanan (akselerasi singkat dengan garis kecepatan) dan melambat alami sebelum berhenti.
- **08 Hulk**: Naik berat, lompatan tinggi, pendaratan berat dengan gelombang kejut di lantai dan debu lebar.
- **09 Spider-Man**: Naik ringan, lompatan akrobatik melengkung ke posisi gantungnya; percikan kecil mengikuti lintasan; jaring muncul di akhir.
- **10 War Machine**: Naik, lalu terbang dengan dorongan ke kiri atas; jejak bara oranye dari pendorong.
- **11 Falcon**: Naik, lalu meluncur melengkung lebar ke kiri atas dengan kilau emas di belakang sayap; turun terkendali ke posisinya.
- **12 Black Panther**: Naik mantap, lompatan kuat ke kanan jauh, pendaratan dengan cincin energi dan debu.
- **13 Doctor Strange**: Masuk paling dramatis (90 frame): portal mencapai intensitas tertinggi, naik pelan dari tengah, melayang ke posisinya tepat di atas portal, lalu denyut emas terakhir menyapu seluruh lantai.

### Efek yang sudah disinkron di `animation/portal/`
- Saat naik: tepi depan portal menyala di sekitar hero, pendar emas lembut, berkas cahaya tipis, dan percikan. Pada akhir fase naik ada semburan percikan.
- Saat mulai bergerak: riak kecil di lantai dari titik keluar.
- Saat bergerak: jejak partikel emas yang memudar, ditambah efek khusus sesuai gaya (garis kecepatan, bara, partikel mengorbit, lingkar titik di kaki, kilau, petir emas).
- Saat tiba: debu dan riak di kaki (hero darat), garis kejut untuk Hulk, Thor, dan Black Panther, kilau untuk hero terbang.
- Denyut emas terakhir: frame 1058 (gelombang besar di lantai, kilat hangat, 120 percikan).

### Aturan penyusunan
- Urutan lapisan: `animation/portal/belakang/####.png` → hero → `animation/portal/depan/####.png`.
- Saat naik, hero hanya boleh terlihat di area putih `animation/portal/mask_muncul.png` (di atas tepi depan portal).
- Hero yang sedang naik berada di belakang hero yang sudah berdiri. Setelah keluar, ia berada di depan.
- Bayangan tetap di lantai, x-nya mengikuti badan, dan muncul perlahan menjelang tiba. Jaring Spider-Man muncul setelah ia tiba.
- Di posisi formasi, setiap bagian ditempel di (x, y) aslinya sehingga identik dengan PNG.

Data lengkap yang bisa dibaca mesin (termasuk titik kontrol lintasan): `emergence_timeline.json`.
