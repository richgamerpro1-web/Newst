# PROMPT · Gerbang Surya + 13 hero (untuk alatmu sendiri)

Prompt ini untuk aplikasi animasi atau penyusun video milikmu. Portal dan semua efek sudah jadi sebagai frame PNG transparan. Yang perlu kamu tambahkan hanya ke-13 sprite dari PNG aslimu.

---

## A. Aturan utama (wajib)
1. **Sprite hero tidak boleh diubah:** wajah, kostum, warna, proporsi, bayangan, dan gaya pixel art harus sama persis dengan `dbxae9c-fafb1ccc-7978-49a0-a555-ceb19548aff8.png`. Tidak boleh didesain ulang, ditambah objek, atau dihaluskan. Sprite hanya digeser utuh.
2. Latar kosong. **Logo A tidak dipakai.**
3. Hanya **satu** portal, di tanah, di tengah bawah, dan posisinya tidak pernah berpindah.
4. Warna efek hanya emas/amber, tanpa ungu atau biru.
5. 30 fps, 1080 frame (36 detik). Kanvas kerja 362×294, keluaran ×3 nearest-neighbour = 1086×882.
6. File PNG asli tidak boleh ditimpa.

## B. Portal "Gerbang Surya" (desain orisinal, sudah dirender)
Portal berupa elips emas raksasa yang rata di tanah, dengan pusat (181, 232) dan jari-jari 132×22 px. Strukturnya dari luar ke dalam:
- cincin jarum (tanda setiap 15°, tanda panjang setiap 45°), berputar searah jarum jam 15°/detik;
- garis tepi utama yang tebal dan terang;
- cincin titik dan segitiga kecil, berputar berlawanan arah 15°/detik;
- cincin putus-putus, 30°/detik;
- bagian dalam berupa pusaran emas;
- tiang cahaya keemasan yang naik dari portal, pantulan di lantai, dan gelombang lantai setiap 1,5 detik.

Palet: b0 #2a1402, b1 #4a2504, a0 #7a3f05, a1 #b8650a, g0 #e0901a, g1 #ffb52e, g2 #ffd463, pale #fff0b8, hot #fffbe9, line #5a2e00, ember #ff7a1a, spark #ffc21f, glint #fff6d8, dust #d9a95a, col #ffd463, flash #fff1c2.

- **Frame 1–60 · partikel:** Partikel emas kecil muncul di tanah; garis energi tipis mulai menggambar lingkaran.
- **Frame 61–120 · mengembang:** Lingkaran emas mengembang; cincin-cincin terbentuk dan mulai berputar.
- **Frame 121–180 · menyala:** Bukaan makin terang; percikan dan aliran energi keluar.
- **Frame 181–240 · penuh:** Ukuran penuh; bagian dalam menjadi pusaran emas; tiang cahaya naik.
- **Frame 241–270 · stabil:** Portal stabil dan bersiap untuk hero pertama.

## C. 13 hero, satu per satu
Setiap hero: badan muncul dari **tepi depan portal** (kepala dan bahu dulu, lalu kaki; area terlihat = `mask_muncul.png`), lalu bergerak ke posisi formasinya, lalu diam di sana. Posisi akhir sama persis dengan posisinya di PNG asli.

### Hero 01 · Hawkeye · The First Arrival · frame 271–330
- Sprite: `assets/original_heroes/hawkeye/` (tampilan: Pakaian ungu-hitam, rambut cokelat, busur ungu di tangan, tempat anak panah di punggung.)
- Naik 271–294 dari tepi depan portal di x ≈ 105. Tempuh 295–322 ke (30, 220). Diam mulai frame 322.
- Gerak: Langkah maju yang yakin: naik, lalu berjalan ke kiri dengan hentakan langkah kecil (4 langkah), berdiri dengan pose heroik.
- Efek: kepulan debu kecil di setiap hentakan langkah.

### Hero 02 · Iron Man · The Armored Arrival · frame 331–390
- Sprite: `assets/original_heroes/iron-man/` (tampilan: Zirah merah-emas, pose mendarat setengah berjongkok, satu tangan ke bawah.)
- Naik 331–354 dari tepi depan portal di x ≈ 221. Tempuh 355–382 ke (261, 224). Diam mulai frame 382.
- Gerak: Gerak mekanis terkendali: naik stabil, melayang rendah (hover) ke kanan, lalu menapak mantap dengan sedikit hentakan.
- Efek: pendar emas tipis di bawah kaki selama melayang.

### Hero 03 · Captain America · Shield/Weapon Specialist · frame 391–450
- Sprite: `assets/original_heroes/captain-america/` (tampilan: Baju biru bintang putih, garis merah-putih, helm biru, perisai bundar merah-putih-biru di lengan kiri.)
- Naik 391–414 dari tepi depan portal di x ≈ 151. Tempuh 415–442 ke (120, 217). Diam mulai frame 442.
- Gerak: Naik dengan perisai tetap di posisi aslinya, lompatan pendek ke kiri, mendarat dalam pose bertahan.
- Efek: debu + riak + garis kejut kecil saat mendarat.

### Hero 04 · Vision · Cosmic Power Hero · frame 451–510
- Sprite: `assets/original_heroes/vision/` (tampilan: Tubuh hijau-merah, jubah kuning, melayang dengan kedua tangan terbuka.)
- Naik 451–474 dari tepi depan portal di x ≈ 251. Tempuh 475–502 ke (320, 154). Diam mulai frame 502.
- Gerak: Naik lembut, melayang ke atas kanan ke posisi udaranya; partikel emas mengorbit tubuh.
- Efek: 6 titik cahaya emas mengorbit badan selama bergerak; kilau saat tiba.

### Hero 05 · Thor · Thunder/Energy Hero · frame 511–570
- Sprite: `assets/original_heroes/thor/` (tampilan: Zirah gelap, jubah merah, rambut pirang, kilatan petir biru muda di sekelilingnya.)
- Naik 511–534 dari tepi depan portal di x ≈ 174. Tempuh 535–562 ke (167, 216). Diam mulai frame 562.
- Gerak: Masuk paling kuat: lonjakan energi dan percikan petir emas di portal, lompatan ke kiri tengah, pendaratan dengan semburan percikan.
- Efek: busur listrik emas di tepi portal saat naik; 4 busur + garis kejut saat mendarat.

### Hero 06 · Scarlet Witch · Mystic Hero · frame 571–630
- Sprite: `assets/original_heroes/scarlet-witch/` (tampilan: Mantel merah, rambut merah kecokelatan, pusaran energi merah muda di sekeliling tubuh.)
- Naik 571–594 dari tepi depan portal di x ≈ 128. Tempuh 595–622 ke (74, 216). Diam mulai frame 622.
- Gerak: Naik anggun, mengapung turun pelan ke kiri; lingkar titik-titik emas berputar di bawah kaki; pendaratan lembut.
- Efek: lingkar titik emas berputar di bawah kaki; pendaratan paling lembut (debu sedikit).

### Hero 07 · Black Widow · Fast Moving Hero · frame 631–690
- Sprite: `assets/original_heroes/black-widow/` (tampilan: Setelan hitam, rambut merah, tongkat di kedua tangan.)
- Naik 631–654 dari tepi depan portal di x ≈ 238. Tempuh 655–682 ke (296, 218). Diam mulai frame 682.
- Gerak: Naik cepat, lalu melesat ke kanan (akselerasi singkat dengan garis kecepatan) dan melambat alami sebelum berhenti.
- Efek: garis kecepatan emas di belakang badan saat melesat.

### Hero 08 · Hulk · Heavy Power Hero · frame 691–750
- Sprite: `assets/original_heroes/hulk/` (tampilan: Kulit hijau, celana ungu gelap, tubuh paling besar, kepalan siap.)
- Naik 691–714 dari tepi depan portal di x ≈ 196. Tempuh 715–742 ke (212, 212). Diam mulai frame 742.
- Gerak: Naik berat, lompatan tinggi, pendaratan berat dengan gelombang kejut di lantai dan debu lebar.
- Efek: debu paling banyak, riak lantai paling lebar, garis kejut panjang.

### Hero 09 · Spider-Man · Agile Hero · frame 751–810
- Sprite: `assets/original_heroes/spider-man/` (tampilan: Setelan merah-biru, tergantung pada dua tali jaring (ke tepi atas dan ke kanan atas).)
- Naik 751–774 dari tepi depan portal di x ≈ 220. Tempuh 775–802 ke (260, 170). Diam mulai frame 802.
- Gerak: Naik ringan, lompatan akrobatik melengkung ke posisi gantungnya; percikan kecil mengikuti lintasan; jaring muncul di akhir.
- Efek: percikan busur emas kecil di sepanjang lompatan; kilau saat tiba.

### Hero 10 · War Machine · Fire/Energy Specialist · frame 811–870
- Sprite: `assets/original_heroes/war-machine/` (tampilan: Zirah abu-abu perak, terbang mendatar dengan semburan api oranye dari pendorong.)
- Naik 811–834 dari tepi depan portal di x ≈ 117. Tempuh 835–862 ke (52, 164). Diam mulai frame 862.
- Gerak: Naik, lalu terbang dengan dorongan ke kiri atas; jejak bara oranye dari pendorong.
- Efek: jejak bara oranye dari pendorong.

### Hero 11 · Falcon · Flying Hero · frame 871–930
- Sprite: `assets/original_heroes/falcon/` (tampilan: Sayap abu-abu-merah terbentang, setelan gelap, drone kecil di atasnya.)
- Naik 871–894 dari tepi depan portal di x ≈ 148. Tempuh 895–922 ke (116, 146). Diam mulai frame 922.
- Gerak: Naik, lalu meluncur melengkung lebar ke kiri atas dengan kilau emas di belakang sayap; turun terkendali ke posisinya.
- Efek: kilau emas di belakang sayap; kilau saat tiba.

### Hero 12 · Black Panther · Powerful Formation Hero · frame 931–990
- Sprite: `assets/original_heroes/black-panther/` (tampilan: Setelan hitam penuh, pose siaga.)
- Naik 931–954 dari tepi depan portal di x ≈ 256. Tempuh 955–982 ke (332, 214). Diam mulai frame 982.
- Gerak: Naik mantap, lompatan kuat ke kanan jauh, pendaratan dengan cincin energi dan debu.
- Efek: riak + garis kejut saat mendarat.

### Hero 13 · Doctor Strange · The Final Hero · frame 991–1080
- Sprite: `assets/original_heroes/doctor-strange/` (tampilan: Jubah merah, tunik biru, lingkaran sihir emas di sekeliling tubuh.)
- Naik 991–1035 dari tepi depan portal di x ≈ 189. Tempuh 1036–1060 ke (190, 160). Diam mulai frame 1060.
- Gerak: Masuk paling dramatis (90 frame): portal mencapai intensitas tertinggi, naik pelan dari tengah, melayang ke posisinya tepat di atas portal, lalu denyut emas terakhir menyapu seluruh lantai.
- Efek: 10 titik cahaya mengorbit; 60 percikan saat keluar; denyut emas akhir (2 gelombang besar, 120 percikan, kilat hangat).

## D. Penutup
Frame 1058: denyut emas terakhir dari portal. Frame 1060–1080: ke-13 hero berdiri dalam formasi aslinya, portal tetap menyala di belakang.

## E. Yang harus dihindari
Wajah, kostum, atau warna hero yang berubah; hero tambahan; logo A; portal lebih dari satu atau yang bergeser; warna ungu atau biru di efek; buram/anti-alias pada sprite; guncangan kamera; teks di layar.

## F. Data yang bisa dibaca mesin
`documentation/emergence_timeline.json`: fase portal, jendela, titik keluar, titik kontrol lintasan, ukuran badan, dan posisi setiap potongan. Urutan lapisan dan cara memakai mask ada di `documentation/animation_report.md` bagian 7.
