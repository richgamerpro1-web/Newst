# MallHunt AI

Aplikasi Android (Kotlin + Jetpack Compose) untuk memantau promo mall, gratis/giveaway, event, dan kabar AI terbaru dari Threads serta sumber publik lain. Postingan diambil, diringkas, dikategorikan, lalu ditampilkan dalam feed bergaya Liquid Glass.

## Fitur

- **Feed pintar**: berita, promo, mall, makanan, barang gratis, giveaway, voucher, dan flash sale dalam satu feed, diurutkan menurut wilayah, minat, kebaruan, dan kualitas sumber. Filternya menempel saat digulir. Semua dihitung di HP. Detail: [`docs/SMART_FEED.md`](docs/SMART_FEED.md).
- **Wilayah**: otomatis, terakhir diketahui, atau pilih sendiri (Jakarta, Badung, dan sekitarnya). GPS hanya dibaca saat Newst terbuka.
- **Mall**: 41 mall dengan alamat, tautan resmi, promo, acara, dan daftar tenant bila tersedia.
- **Status promo**: sumber resmi, belum terverifikasi, kedaluwarsa, atau habis, lengkap dengan tautan asli dan waktu terakhir diperiksa.
- **Radar multi-kategori**: Semua, Mall, Promo, Gratisan, AI, dan Tersimpan.
- **Sumber Threads**: postingan publik, akun yang dipantau, serta feed pribadi/Following/My Profile setelah login lewat browser dalam aplikasi. Token **Threads Graph API resmi** (opsional, di Pengaturan → 4b) dipakai lebih dulu karena paling stabil; scraping web punya percobaan ulang dan batas waktu total 45 detik.
- **Sumber lain, tanpa kunci**: berita promo, acara, dan AI dari RSS Google Berita, serta promo dan acara harian dari RSS katalogpromosi.com. Keduanya punya tanggal terbit asli dan selalu ditautkan ke sumbernya.
- **Hasil yang segar**: tanggal unggah dibaca dari kode postingan, yang lebih dari 7 hari dibuang kecuali masa berlakunya tertulis dan belum lewat (paling lama 45 hari). Topik dan akun bergiliran di tiap sinkronisasi (`data/scraper/SourcePlan.kt`).
- **Yang tampil memang penawaran**: pertanyaan, keluhan, lowongan, cari tenant, dan jualan pribadi disaring di HP (`data/PostJudge.kt`, `data/AiNewsJudge.kt`). Postingan dari Threads yang diragukan hanya muncul bila hasil pencariannya sedikit.
- **Pencarian**: "promo kopi bandung", "bazaar jakarta", "sepatu atau tas", atau "berita chatgpt" dipahami sebagai barang, tempat, acara, atau topik, lalu dicari di internet dan di HP sekaligus. Bila yang persis tidak ada, yang tampil yang paling mendekati, dengan keterangan (`data/search/PromoSearch.kt`).
- **Ringkasan AI — AI cloud GRATIS saja**: ekstraksi lokal + AI tanpa akun/API key: gerbang **Kilo** (AI-10, mati sampai kamu menekan "Nyalakan", hanya model yang semua harganya nol) dan Pollinations (AI-1..8). Beberapa postingan dibaca sekaligus, lalu jawabannya dicocokkan ke teks asli: harga, tanggal, dan tempat yang tidak tertulis dibuang. Tidak ada pembayaran otomatis, upgrade otomatis, request berbayar, atau fallback berbayar: penyedia yang terdeteksi berubah jadi berbayar (HTTP 402, butuh akun/tier, error billing, katalog berubah) dinonaktifkan otomatis, model yang hilang dari katalog gratis juga dinonaktifkan, request tanpa akun dijatah 1 per 45 detik (batas gratis Pollinations; "Free limit reached" = menunggu, bukan tagihan), dan bila tidak ada AI gratis yang siap, AI menunggu (postingan memakai AI Offline lalu diperkaya ulang nanti). Cek langsung 20–23 Des 2026: satu-satunya model gratis Pollinations sedang error di server, jadi tanpa Kilo ekstraksi praktis memakai AI Offline. **AI-9 Gemini lewat Firebase terkunci** sampai pengguna memastikan proyek Firebase di paket Spark (tanpa billing), dengan batas 100 panggilan/hari. Detail & status audit: [`docs/AUDIT_BIAYA.md`](docs/AUDIT_BIAYA.md).
- **Auto Free Cloud Recovery**: status kuota tiap penyedia disimpan di HP, jeda coba-ulang naik eksponensial, dan setiap request lewat Free Tier Validator (harga tidak diketahui = ditolak). Penyedia aktif kembali otomatis setelah jawaban gratis pertama yang berhasil.
- **Offline Degraded Mode**: bila semua AI cloud gratis habis, aplikasi tetap berguna — spanduk jujur, berita tersimpan, terjemahan ML Kit, AI Offline, jawaban tersimpan (cache) atau ringkasan dari data di HP berlabel "bukan AI generatif", dan pertanyaan masuk antrean aman yang dijawab otomatis saat AI gratis pulih.
- **Chatbot ringkas APK**: memakai AI cloud gratis yang sama. Yang ditanyakan dan belum ada di HP dicari dulu di internet, dan bila data di HP sudah lewat 10 menit, chat menunggu yang baru sebentar (paling lama 12 detik). Pertanyaan lanjutan ("nomor 2 sampai kapan?") dipahami, dan tautan, angka, serta kota dalam jawaban AI diperiksa lagi di HP. Postingan pribadi, judul berita, dan isi artikel katalog tidak pernah dikirim ke AI; pertanyaan tentang itu dijawab langsung dari HP, dan ringkasan ditutup berita AI terbaru yang ditulis HP sendiri. Jeda singkat tampil hitung mundur *Menunggu AI gratis*. Tombol **📰 Ringkasan 30 Hari** (gaya skill last30days) meringkas 30 hari terakhir, tetap jalan saat offline.
- **Mode Swipe 3D** (menu ⋯): kartu promo bertumpuk yang miring 3D mengikuti jari; geser kanan simpan, kiri lewati, tombol kembali; filter Makanan & Minuman / Gratisan / Event; promo makanan yang disimpan memicu semburan emoji ☕🍔🍕. Hero pixel ikut bereaksi (lihat [Reaksi hero pixel](#reaksi-hero-pixel-di-mode-swipe)).
- **Intro pembuka**: logo berputar 3D, titik-titik mengorbit, nama aplikasi jatuh per huruf, lalu lingkaran menyingkap aplikasi (±1,9 detik, ketuk untuk lewati, otomatis singkat bila animasi dimatikan).
- **Tanggal promo**: tanggal berakhir dibaca dari teks ("s/d 31 Des", "dari tgl 20-27 Des", "hingga 25/12", "terakhir besok" dihitung dari hari postingannya). Promo yang lewat tanggal ditandai kedaluwarsa; filter "Sembunyikan Habis/Berakhir" ikut menyembunyikannya.
- **Notifikasi**: promo baru setelah sinkronisasi latar belakang (mengikuti wilayah tersimpan, tanpa GPS), serta pengingat H-1 dan hari terakhir untuk promo tersimpan. Jenis promo, jam tenang, dan batas per hari bisa diatur di Pengaturan → 4c. Push lewat Firebase opsional.
- **Bagikan promo**: tombol bagikan di detail promo mengirim ringkasan rapi ke WhatsApp, Telegram, dll.
- **Kartu promo**: indikator suhu promo, status stok/validitas, media, tautan sumber, dan penyimpanan sementara.
- **Sinkronisasi**: sync manual, live auto-sync saat aplikasi terbuka, dan sync periodik lewat WorkManager.
- **Tambah manual / share**: tempel teks atau tautan Threads, atau kirim teks dari aplikasi lain ke MallHunt AI.
- **Ikon APK**: ilustrasi hadiah Natal pixel (adaptive icon; sumber gambar di `docs/app-icon-source.png`).
- **Tampilan**: tema terang/gelap/otomatis, efek Liquid Glass, dan Pixel Worlds sebagai bonus interaktif.
- **Gerak (UI tidak statis)**: cincin aurora berputar di avatar chatbot saat AI berpikir, titik "mengetik" bergelombang, jawaban muncul seperti mesin ketik, hitung mundur melingkar saat menunggu AI gratis, perisai "gratis saja" yang bergoyang saat penyedia dinonaktifkan, gelembung chat memantul dari ekornya, dan kartu miring 3D mengikuti jari (`ui/motion/AiFx.kt`, matematika geraknya diuji di `AiFxMathTest`). Kartu muncul berurutan dengan pegas, memantul saat ditekan, bergeser halus saat urutan/filter berubah, skeleton berkilau saat memuat, angka jumlah postingan bergulir, dan transisi tab Tersimpan. Semua efek ada di `ui/motion/MotionKit.kt` dan otomatis mati bila "Hapus animasi" aktif di Android. Detail sentuhan: getar halus saat simpan/bagikan/ubah status, ikon bookmark memantul saat disimpan, angka berlebar tetap (tidak bergeser saat berubah), dan label TalkBack pada kartu.
- **Mode Ringan Otomatis**: saat aplikasi terukur tersendat di HP (≥20% frame lebih lambat dari 32 ms pada dua pengukuran berturut-turut), blur kaca dan hiasan feed dimatikan sendiri. Hasil ukur hanya disimpan di HP. Bisa dimatikan di Pengaturan (`ui/motion/SmoothnessMonitor.kt`).
- **Musik** (tombol *Musik* di beranda, atau menu ⋯): Beranda, Cari, Radio, Discover, dan Koleksi (Favorit, Baru diputar, Playlist, Lagu di HP), halaman Artis & Album, serta Antrean. Pemutaran lewat `PlaybackService` Media3: tetap jalan di latar belakang, kontrolnya ada di notifikasi & layar kunci.
  - **Radio**: ratusan stasiun Indonesia (dangdut & koplo, pop, kenangan, jazz, Islami, rohani, berita, dll.) dan pencarian stasiun sedunia dari **Radio Browser**. Judul lagu yang sedang disiarkan tampil bila stasiunnya mengirimkannya. Hanya siaran `https` yang bisa diputar.
  - **Lagu penuh gratis**: lagu utuh yang diunggah sendiri oleh musisinya di **Audius**. Nama musisi dan tautan ke lagunya selalu tampil; isinya tidak disimpan ke HP (syarat API Audius).
  - **Suara tenang**: hujan, ombak, sungai, angin, api unggun, jangkrik, guntur, dan kipas angin. Dihitung langsung oleh aplikasi, jadi tidak butuh internet dan tidak ada berkas suara. Bisa dicampur, dan bisa diputar bersama lagu.
  - **Lirik** dari **LRCLIB**, berjalan mengikuti lagu bila ada versi bertanda waktu; ketuk baris untuk lompat. Hanya diambil saat panel lirik dibuka dan tidak disimpan ke HP.
  - **Suara**: equalizer 5 pita + 8 preset, tempo, nada, lewati jeda hening, dan **timer tidur** yang mengecilkan suara pelan-pelan.
  - **Visualizer** kini mengikuti suara yang benar-benar terdengar (batang, cermin, gelombang, lampu, dan hero menari), dibaca di dalam pemutar tanpa izin mikrofon. Bentuk gelombang di seek bar tetap hiasan.
  - **Katalog**: judul, artis, album, sampul, dan pratinjau resmi ±30 detik (berlabel "30 dtk") dari **Deezer API** publik, cadangan **iTunes Search API** + Apple Marketing Tools RSS. Semua sumber musik tanpa API key. Tidak ada scraping, unduhan lagu, atau pembobolan DRM.
  - Metadata Deezer/iTunes disimpan di cache (memori + `cacheDir/music-meta`, TTL 1–6 jam, genre 7 hari) dan dipakai saat offline. Favorit, playlist, dan riwayat disimpan di `filesDir/music/library.json`.
- **Alat** (tombol *Alat* di beranda, `ui/tools/`):
  - **Hitung diskon**: diskon bertingkat (50% + 20% = 60%, bukan 70%), batas potongan, voucher, pajak & servis resto, dan patungan. Kalau promonya punya batas potongan, aplikasi memberi tahu belanja paling pas. Hasilnya bisa dibagikan.
  - **Roda makan**: putar atau sentil rodanya untuk memilih menu sendiri atau promo makan yang masih berlaku, lalu buka promonya atau cari tempat terdekat di aplikasi peta.
  - **Gosok kejutan**: satu promo acak yang belum habis, ditutup lapisan perak. Bukan undian dan tidak ada hadiah tambahan.
  - **Gambar pixel**: editor pixel art [Pixcil](https://github.com/sile/pixcil) (MIT/Apache-2.0) yang jalan tanpa internet: pensil, penghapus, ember warna, pipet, seleksi, undo, layer, dan animasi. Gambar tersimpan otomatis sebagai draf di HP; tombol simpan menaruh PNG di galeri (Pictures/MallHunt), dan PNG bisa dibuka lagi untuk diedit.
- **Penyimpanan lokal**: Room + DataStore. Tidak ada backend milik aplikasi ini. Database tidak lagi dihapus saat update skema: setiap perubahan `PromoEntity` wajib disertai migrasi (lihat `AppDatabase.kt`), dan skema diekspor ke `app/schemas/`.

## Radar Global (berita AI, Linux, GitHub, keamanan & teknologi)

Dibuka dari ikon globe di header. Semua berjalan di HP, tanpa server sendiri; sumbernya feed/API publik tanpa biaya (lihat [`docs/AUDIT_BIAYA.md`](docs/AUDIT_BIAYA.md)).

- **Sumber**: 60+ sumber bawaan (RSS/Atom resmi, GitHub REST API untuk rilis, repo baru & advisori keamanan, arXiv, kernel.org, distro Linux, CISA, media teknologi, Hacker News). Bisa tambah/nonaktifkan/tes sumber sendiri. Setiap sumber divalidasi saat sinkron pertama (Terverifikasi / Gagal / Butuh kredensial).
- **Tanpa token**: semua sumber berjalan otomatis tanpa API key. Rilis GitHub diambil dari feed Atom publik resmi (tidak memakai kuota API); token GitHub hanya opsional.
- **Reddit**: hanya lewat Reddit Data API resmi (OAuth). Sumber Reddit otomatis nonaktif sampai Client ID aplikasi Reddit yang disetujui diisi di Pengaturan, lalu otomatis menyala.
- **Tanpa batas 10 berita**: semua item dari setiap sumber disimpan; daftar memuat 60 per halaman dan otomatis menambah saat digulir.
- **Hemat**: request kondisional ETag/Last-Modified (304 tidak diunduh ulang), robots.txt dihormati, maks 3 sumber bersamaan & 1 detik antar request per host, backoff eksponensial, WorkManager (Doze, baterai tidak lemah, opsi Wi-Fi saja), mode hemat data, batas cache & pembersihan otomatis (bookmark tidak pernah dihapus).
- **Dedup & event**: URL kanonik (tanpa utm/fbclid), kemiripan judul (ambang bisa diatur), entitas (CVE, GHSA, repo@versi, nama diri). Satu peristiwa = satu kartu dengan jumlah sumber; semua sumber tetap tersimpan; sumber resmi diutamakan dari komunitas.
- **Terjemahan**: Google ML Kit di HP (gratis, offline setelah model ±30 MB/bahasa terunduh). Mode Otomatis / Saat dibuka / Mati, judul & teks asli selalu bisa dilihat.
- **Dashboard**: angka nyata dari database + log sinkronisasi per sumber.

## Tampilan

- Satu set ikon garis yang seragam ([Lucide](https://lucide.dev), ISC) di `ui/icons/MhIcons.kt`, dibuat dari SVG oleh `art/icons/lucide2kt.py`.
- Huruf Plus Jakarta Sans (SIL OFL) dengan file asli per ketebalan (Regular sampai ExtraBold), angka tabular untuk hitungan.
- CI memotret UI (Robolectric + Roborazzi) di langkah terpisah dan mencetak PNG-nya di log, supaya perubahan tampilan bisa dicek tanpa HP.

## Pixel art (Pixelbolt)

Layar kosong memakai adegan Natal pixel 2.5D (langit, kado memantul, salju) yang bergeser saat HP
dimiringkan. Menyimpan promo memunculkan percikan pixel, dan Radar Global punya ikon pixel per kategori.
Semua dibuat dari resep [Pixelbolt](https://github.com/skulitom/Pixelbolt) di `art/pixelbolt/`
(cara membuat ulang ada di README folder itu). Animasi berhenti bila "Hapus animasi" aktif.

## Reaksi hero pixel di Mode Swipe

Setiap aksi di Mode Swipe memicu satu reaksi hero pixel art. Reaksi tidak menangkap sentuhan dan mati
otomatis bila "Hapus animasi" aktif. Dalam kondisi itu, tombol Lewati/Simpan kembali langsung berpindah kartu
seperti sebelumnya.

| Lewati | Simpan | Kembali |
|---|---|---|
| ![War Machine mendorong kartu](hero-13/anim/preview/swipe_skip_war_machine.gif) | ![Captain America melempar perisai](hero-13/anim/preview/swipe_save_cap_shield.gif) | ![Doctor Strange membuka portal](hero-13/anim/preview/swipe_undo_strange_portal.gif) |
| War Machine masuk dari kanan, menempel di kartu, lalu mendorongnya keluar | Captain America melompat masuk, melempar perisai, lalu menangkapnya kembali | Doctor Strange membuka portal (40 frame), kartu keluar dari portal |

| Swipe dibatalkan | Lempar cepat | Tiap 10 simpanan | Saat dibuka |
|---|---|---|---|
| ![Spider-Man menarik kartu](hero-13/anim/preview/swipe_cancel_spider_web.gif) | ![Petir Thor](hero-13/anim/preview/swipe_fast_thor_bolt.gif) | ![Semua Hero Berkumpul](hero-13/anim/preview/swipe_assemble.gif) | ![Iron Man mendarat](hero-13/anim/preview/swipe_intro_iron_man.gif) |
| Spider-Man menarik kartu kembali dengan jaring | Thor menyambar kartu dengan petir | 14 hero melompat bergelombang | Iron Man mendarat, berdiri, lalu jadi debu (41 frame) |

| Semua kartu sudah dilihat |
|---|
| ![Doctor Strange beraura api emas](hero-13/anim/preview/swipe_empty_strange_aura.gif) |
| Empat lembar gambar pemilik repo bergantian, masing-masing diputar maju lalu mundur: mandala (100 gambar), Iron Man dengan lima batu (72), gerbang besar (100), dan api emas (48). Kalau "Hapus animasi" aktif, tampil emoji 🎉. |

**Selama kartunya masih digeser**, satu hero datang dan membantu mendorong dengan jurusnya sendiri, ke kiri maupun ke kanan; begitu
jarinya lepas, jurus itu melempar kartunya keluar (jurusnya ada di tabel di bawah). Sembilan hero bergantian: Iron Man, Vision, Hulk, Black Widow, Black Panther, Shang-Chi, Hawkeye, Scarlet Witch, dan Falcon (lima lainnya sudah
punya peran di atas). Kalau geserannya dibatalkan ia mundur dan Spider-Man menarik kartunya pulang; War Machine datang untuk tombol
Lewati. Setiap hero yang beraksi mengatakan sesuatu lewat balon ucapan.

![Hero bergantian mendorong kartu Mode Swipe](hero-13/anim/preview/swipe_dorong_hero.gif)

Keterangan:
- GIF di dalam tabel adalah **simulasi**, bukan rekaman HP, dan dibuat sebelum gerakan 30 gambar per detik dipasang. Di aplikasi gerakannya lebih halus,
  dan halaman terakhirnya memutar empat lembar, bukan satu. Pembuatnya [`hero-13/anim/make_swipe_previews.py`](hero-13/anim/make_swipe_previews.py).
- Kode reaksi ada di `ui/swipe/HeroReactions.kt` dan `ui/swipe/HeroReactionMath.kt` (diuji di `HeroReactionMathTest`).
- Asal setiap lembar gambar dijelaskan di
  [`hero-13/anim/README.md`](hero-13/anim/README.md).

## Semua hero mendorong artikel

Di layar baca, artikel yang digeser didorong keluar oleh ke-14 hero bergantian, masing-masing **dengan jurusnya sendiri**:

| Hero | Jurusnya | Hero | Jurusnya |
|---|---|---|---|
| Iron Man | Sinar repulsor | Black Widow | Tongkat listrik |
| Vision | Sinar dari dahi, sambil melayang | Black Panther | Cakaran beruntun |
| Spider-Man | Pukulan, lalu tendangan | Shang-Chi | Cincin yang terbang dan kembali |
| Hulk | Tinju | Hawkeye | Panah listrik: ditarik selama digeser, lepas saat jarinya lepas |
| Captain America | Lemparan perisai, lalu ditangkap lagi | Scarlet Witch | Bola sihir |
| War Machine | Tembakan beruntun | Falcon | Hempasan sayap |
| Thor | Petir ke lantai | Doctor Strange | Mandala api |

Ia datang mengikuti jari sambil bersiap, menahan tepi artikelnya, dan mundur lagi bila geserannya dibatalkan. Begitu jarinya lepas,
jurusnya melempar artikel itu keluar, lalu ia berbalik dan pergi. Menggeser lagi dengan cepat membuatnya segera menyingkir. Tombol
panah di bawah memanggilnya juga, dan gilirannya diteruskan di artikel berikutnya. Semua gambarnya dari lembar jurus yang sudah
dipakai di layar utama; hanya percikan di tepi artikelnya yang digambar aplikasi.

![Ke-14 hero bergantian mendorong artikel](hero-13/anim/preview/artikel_dorong_14_hero.gif)

Hero juga mampir ke layar baca untuk menanggapi tombolnya: ia melompat masuk dari kiri bawah, beraksi, mengatakan sesuatu, lalu
melompat keluar. Itu terjadi saat artikel disimpan atau dilepas, dibagikan, sumbernya dibuka, stoknya dilaporkan, dan saat
digeser melewati artikel pertama atau terakhir. Di Roda Makan dan Kartu Gosok mereka datang merayakan hasilnya.

Kalau "Hapus animasi" aktif, semuanya tidak muncul. Kedua GIF di atas difoto dari layar aplikasi dengan sentuhan simulasi, bukan
rekaman HP. Kodenya di `ui/reader/ArticlePush.kt` dan `ui/components/desktop/HeroCameo.kt` (diuji di `ArticlePushTest`,
`ArticleSwipeMotionTest`, `SwipeDeckMotionTest`, dan `HeroCameoTest`).

## Hero berjalan di atas ikon aplikasi

Ke-13 hero berjalan di layar aplikasi seperti *desktop pet*: berpindah tempat sungguhan di atas navigasi bawah,
tombol `+`, tombol chat, dan pemutar musik. Hero terbang berkeliling di atasnya, dan bergantian turun lalu ikut
berjalan. Tidak ada kotak atau latar gelap di belakang mereka.

![Kipas aksi, lalu bola, cahaya, bintang, balon, balapan, joget, ola, dan bulan](hero-13/anim/preview/hero_main_bareng.gif)

![Hero berjalan di atas navigasi bawah, pindah tab, lalu Kumpul!](hero-13/anim/preview/hero_desktop_jalan.gif)

![Hulk diangkat, dibawa, lalu dijatuhkan ke tombol chat](hero-13/anim/preview/hero_desktop_angkat.gif)

![Doctor Strange melihat masa depan, Iron Man menjentikkan jari, dan Thor berganti senjata](hero-13/anim/preview/hero_adegan.gif)

![Doctor Strange membuka gerbang api ke perpustakaannya](hero-13/anim/preview/strange_gerbang.gif)

![Syal yang ditarik Doctor Strange menjadi jubahnya, lalu mata ketiganya terbuka](hero-13/anim/preview/strange_jubah.gif)

![Hulk meremukkan batu, melompat ke langit, dan jatuh seperti meteor](hero-13/anim/preview/hulk_kisah.gif)

![Black Widow melewati laser dan melumpuhkan tiangnya](hero-13/anim/preview/black_widow_kisah.gif)

![Roh pantera bangkit dan menerkam bersama Black Panther](hero-13/anim/preview/black_panther_kisah.gif)

![Doctor Strange memegang kepala Spider-Man; kenangannya mengitari mereka sebagai kartu](hero-13/anim/preview/strange_batin.gif)

![Pukulan, tendangan, dan lompatan hero cincin menggerakkan sepuluh cincin raksasa](hero-13/anim/preview/hero_cincin.gif)

![Zirah nano mengalir dari reaktor di dada Iron Man sampai menutup seluruh badannya](hero-13/anim/preview/iron_man_zirah.gif)

![Sepuluh zirah terbang datang dan melayang di sekeliling Iron Man sebelum ia menjentikkan jarinya](hero-13/anim/preview/iron_man_armada.gif)

![Iron Man gugur; hero lain mendekat, berlutut, menangis, dan berdoa bergiliran](hero-13/anim/preview/iron_man_duka.gif)

![Jurus dua belas hero](hero-13/anim/preview/hero_jurus.gif)

![Gaya santai tiga belas hero](hero-13/anim/preview/hero_gaya.gif)

![Serangan, spesial, dan ultimate Captain America, Iron Man, dan Thor di mode terang dan gelap](hero-13/anim/preview/hero_aksi_baru.gif)

| Kejadian | Reaksi |
|---|---|
| Tidak disentuh | Hero berjalan, berlari, berbalik, berhenti, dan meloncat naik-turun ke tombol. Di sela-selanya mereka bergaya santai (memutar perisai, meregang, menggaruk kepala) dan bergantian memamerkan jurusnya. Iron Man mulai berlutut, lalu bangkit dan ikut berjalan. Spider-Man berayun dengan jaringnya. Hero terbang (War Machine, Falcon, Doctor Strange, Vision) melayang, sesekali memutari layar, lalu bergantian turun, berjalan di bar, dan lepas landas lagi. |
| Adegan panjang | Bergiliran: Doctor Strange melihat masa depan, Iron Man menjentikkan jari bersama armada zirahnya ("Jarvis always with you", lalu "I am Iron Man."), Thor menyarungkan pedangnya lalu memakai palu dan kapak, dan Shang-Chi menggerakkan sepuluh cincin raksasa. Di sela-selanya sepuluh hero lain bergantian memainkan ceritanya masing-masing, dan yang bercerita lebih dulu berganti tiap hari. Yang pertama kira-kira 9 detik setelah hero muncul, berikutnya paling cepat tiap 34 detik. Hero lain menyingkir, lalu menonton. Doctor Strange punya empat adegan yang dimainkan bergantian: masa depan, membaca hati Spider-Man, gerbang api, lalu syal yang menjadi jubah. Iron Man punya dua: jentikan jarinya, lalu memakai zirah nanonya. |
| Iron Man mengorbankan diri | Begitu ia hancur jadi partikel, hero lain berjalan ke hadapannya (yang terbang turun dulu), berlutut merunduk menghadap cahaya yang tersisa, dan menangis. Mereka berdoa satu per satu lewat balon ucapan, dengan kalimat masing-masing. Sesudah doa terakhir partikelnya menyusun Iron Man kembali, dan mereka bangkit bersamanya. Seluruhnya kira-kira 37 detik untuk 14 hero. Menyentuh salah satu yang berduka hanya memanggil dia; mengangkat Iron Man, menggoyang HP, atau "Kumpul!" mengakhirinya. |
| Tap hero sekali | Adegan jurusnya terbuka selayar penuh dari badan hero itu: sepuluh cincin cahaya menyala, menyatu, lalu meledak tepat di hantaman terkuatnya. 5,6–10,1 detik; tap atau tombol kembali menutupnya. Langitnya digambar langsung di HP, tanpa video. Tidak tampil saat hemat daya, mode ringan, atau animasi Android dimatikan; saat itu, dan selama adegan panjang di panggung, tap langsung memainkan gerakan di panggung. |
| Tap hero cepat beruntun | Bergiliran: jurus, gerak cepat, lalu gaya santai. 5 tap cepat memicu pamungkas, dan hero lain bersorak. Pamungkas tiap hero adalah adegan panjangnya, bergantian dengan jurus atau ultimate biasanya. Pamungkas Hulk mengguncang satu layar, lalu semua hero ikut menyerang. |
| Hantaman keras | Hero di dekatnya terpental. Kalau aksinya diminta lewat tap, HP ikut bergetar. |
| **Tahan hero lalu seret** | Hero terangkat dan mengikuti jari. Saat dilepas, hero terlempar: jatuh kena gravitasi, memantul, lalu mendarat di navigasi bawah, tombol, atau kartu di bawahnya. Spider-Man tergantung di jari pada jaring pendek dan ikut terayun. |
| **Usap badan hero bolak-balik** | Hero kegelian, dan muncul hati kecil. Usapan sekali lewat tetap milik feed. |
| **Jatuhkan hero di atas hero lain** | Keduanya berhadapan, lalu beraksi berdua. |
| **Goyang HP** | Hero yang berpijak terlempar lalu mendarat lagi, dan yang terbang terombang-ambing. |
| Charger dicolok | Thor memanggil petir berantai, dan Iron Man memeriksa dayanya. |
| Musik diputar, atau layar 12 detik tidak disentuh | Hero lebih sering bergaya santai. |
| **Bawa Black Widow ke kartu promo** | Bidikan pixel muncul di jari. Kalau dilepas di atas kartu, kartunya dipindai lalu detail promonya terbuka. |
| Pindah tab | Penjaga tab berlari ke ikon tabnya: Semua → Iron Man, Mall → Black Panther, Promo → Black Widow, Makan → Thor, Gratisan → Hulk, AI → Vision, Tersimpan → Captain America. Sesampainya di sana ia mengatakan sesuatu. |
| Promo disimpan | Captain America berlari ke ikon Simpan dan memasang perisai cahaya |
| Item baru masuk setelah sinkronisasi | Vision menyorot dan menyebut jumlahnya; kalau ada 5 item atau lebih, Spider-Man ikut |
| **Feed di-refresh** (tarik ke bawah atau tombol sinkron) | Doctor Strange melihat masa depan, lalu berkata "Aku sudah melihat 19 juta kemungkinan". Kalau ia sedang tidak dipilih di toolbar, ia datang sebentar lalu pergi lagi. Thor menyambar. |
| Feed digulir cepat | Hero terbang ikut melesat |
| Sesekali | Duet dua hero, dan ultimate dari **hero hari ini**. Ke-13 hero mendapat giliran dalam 13 hari. |
| Malam (22.00–05.00), mode hemat daya, atau baterai ≤15% | Hero lebih santai, tanpa duet, ultimate, dan adegan otomatis. Tap dan refresh tetap bekerja. Saat hemat baterai, animasinya 15 fps dan goyangan HP tidak dibaca. |

**Tombol yang ditekan juga dijawab.** Satu hero yang sedang bebas beraksi sambil bicara; kalau yang biasanya menjawab sedang sibuk
atau tidak tampil, hero lain menggantikannya. Mereka tidak menyela permainan atau hero yang berduka.

| Tombol atau kejadian | Yang menjawab |
|---|---|
| Cari | Scarlet Witch menembakkan sinar sihir, Hawkeye, atau Falcon |
| Sembunyikan kartu | Hulk atau Thor; di depannya sebuah patung hancur jadi debu |
| Filter, urutan, kategori | Black Widow, Doctor Strange; Black Panther, Shang-Chi; Spider-Man, Falcon, War Machine, Hawkeye |
| Tambah (+) dan chat | Hero yang berdiri di atas tombolnya terpental, lalu Spider-Man, Iron Man, atau Vision menjawab |
| Bar bawah dan tombol hero | Hero di dekat ikon yang ditekan terpental kecil |
| Musik: putar, jeda, lagu berikutnya | Berjoget bergantian; saat dijeda ada yang protes |
| Sinkron selesai tanpa kabar baru, atau gagal | Falcon, Hawkeye; War Machine, Iron Man |
| Simpanan dilepas, lokasi diganti | Captain America, Black Widow; Falcon, Doctor Strange dengan portalnya |
| Feed digulir sampai habis, kembali dari artikel | Spider-Man, Captain America; Iron Man, Black Panther, Shang-Chi, Hulk |
| Hero dilempar atau diusap | Ia berkomentar begitu mendarat, atau tertawa |
| Tidak ada apa-apa | Kira-kira tiap 45 detik seseorang mengobrol (tidak saat malam atau hemat baterai) |

![Hero menjawab tombol di feed](hero-13/anim/preview/hero_jawab_tombol.gif)

Kalimat dan pemerannya di `ui/components/desktop/HeroReplies.kt` (diuji di `HeroRepliesTest` dan `HeroCuesTest`).

**Kipas aksi** ada di kiri bawah, di tombol bergambar wajah hero hari ini. Ditekan, gelembung-gelembungnya memantul keluar
melengkung di sekitar tombol. Gelembungnya bisa diketuk, atau tombolnya langsung digeser ke gelembung yang dimau lalu dilepas.
Di layar pendek (HP dimiringkan) gelembungnya sebaris dan bisa digeser.

| Permainan | Lama | Yang terjadi |
|---|---|---|
| **Bola** | 40 detik | Bola memantul di layar. Lempar bolanya, hero di dekatnya menendang atau menyundulnya balik; yang terbang bergantian turun ikut menendang. |
| **Cahaya** | 30 detik | Setitik cahaya terbang ke sana kemari. Geser cahayanya, semua hero mengejar. |
| **Bintang** | 24 detik | Bintang berjatuhan. Ketuk sebelum ditangkap hero. |
| **Balon** | 30 detik | Beberapa hero naik terbawa balon. Ketuk balonnya sampai meletus, heronya jatuh lalu mendarat. |
| **Balapan** | 22 detik | Sampai lima hero berbaris, hitung mundur, lalu lari ke bendera. Ketuk jagoanmu berkali-kali supaya ngebut. |
| **Joget** | 13 detik | Lantai dansa menyala dan semua hero berjoget sesuai ketukan, masing-masing dengan gayanya. |
| **Ola** | 18 detik | Hero meloncat bergiliran seperti ombak penonton. Ketuk hero mana saja untuk memulai ombak baru dari sana. |
| **Bulan** | 26 detik | Gravitasinya ringan: loncatan dan lemparan melayang jauh. |

Permainan hanya mulai kalau dipilih, satu per satu, dan selesai sendiri; cincin di sekeliling tombol menunjukkan sisa
waktunya. Memilih permainan yang sama sekali lagi menghentikannya. Selama bermain, ketukan ke hero menjadi bagian dari
permainannya, jadi adegan jurus layar penuh tidak terbuka.

Gelembung lainnya:
- **Kumpul!:** semua hero berkumpul lalu beraksi bersama.
- **Gerak:** Otomatis, Jalan terus, atau Santai.
- **Jumlah hero:** semua, 6, 3, atau sembunyi.
- **Worlds:** membuka layar Pixel Worlds.

Pilihan gerak dan jumlah hero tersimpan di HP.

Keterangan:
- **Feed tetap berfungsi.** Scroll dan tap kartu tetap jalan di sela-sela hero. Yang diambil hero hanya tap yang tepat mengenai badannya, dan geseran saat ia sedang dipegang.
- **Saat feed tertutup** layar lain (baca artikel, musik, radar), hero berhenti digambar supaya tidak membebani HP.
- **"Hapus animasi" aktif:** gerak awalnya Santai, dan reaksi otomatis mati.
- **Gerak 30 gambar per detik.** Jalan, berhenti, meloncat, turun, lepas landas, jurus, gaya santai, dan adegan digambar per frame dari sprite tiap hero ([cara kerjanya](hero-13/anim/README.md#gerak-di-panggung-aplikasi-gerak)). Serangan, jurus, gaya, dan adegan berisi 8.158 gambar berbeda dalam 71 aksi, ditambah 56 gerakan bermain (tendang, joget, sorak, dan geli untuk tiap hero). Badan hanya berpindah bersama gambarnya, jadi telapak kaki tidak meluncur di lantai.
- **Jaring Spider-Man** hanya tampak selama ditembakkan dan selama ia berayun atau tergantung di jari. Ayunannya bandul sungguhan: tali tidak mulur, lalu ia lepas dan jatuh mengikuti gravitasi.
- **File gambar hero tidak diubah.** Kepala, badan, dan senjata hero memakai piksel sprite aslinya. Lengan dan kaki yang menekuk, efek cahaya, serta palu Thor digambar per piksel di [`hero-13/anim/gerak/`](hero-13/anim/README.md#gerak-di-panggung-aplikasi-gerak). Semuanya diperbesar dengan kelipatan bulat tanpa penghalusan.
- **Serangan Captain America, Iron Man, dan Thor.** Serangan, spesial, dan ultimate singkat ketiganya memakai 111 frame dari gambar gerakan pemilik repo (`assets/atlas/aksi/`): perisai terlempar lalu kembali, sinar dan misil Iron Man, kapak dan petir Thor. Efeknya menjangkau jauh, jadi di dekat tepi layar hero berbalik ke sisi yang lapang.
- **Adegan Doctor Strange** (355 gambar, 11,9 detik). Badannya 80 pose dari lembar gerakan pemilik repo ([pratinjau](hero-13/anim/doctor-strange/out/aksi/doctor_strange_scene.gif)): bersila, mata ketiga terbuka, tangan menjadi banyak. Ditambah bayangan dirinya di masa depan lain dan kartu kemungkinan harga yang gugur satu per satu sampai tersisa satu. Di tengahnya ada babak trans 4 detik ([pratinjau](hero-13/anim/preview/strange_trans.gif), [sheet](hero-13/anim/preview/strange_trans_sheet.png)): kepalanya tersentak ke segala arah, jubahnya berkibar, gelang mantra berputar di kedua pergelangan, dan asap hijau mengelilinginya sampai ia tersentak sadar. Kepala, badan, dan jubahnya piksel dari lembar yang sama.
- **Doctor Strange membaca hati Spider-Man** (604 gambar berbeda untuk mereka berdua, 21 detik, [sheet](hero-13/anim/preview/strange_batin_sheet.png)). Ia memegang dahi Spider-Man, dan kenangannya keluar satu per satu menjadi sembilan kartu yang mengitari mereka, seperti kartu kemungkinan di adegan masa depannya. Isi kartunya cuplikan video dari pemilik repo, tidak dibuat piksel. Kartunya pecah satu per satu sampai tersisa satu; yang itu berubah emas, membesar di atas kepala mereka, lalu kembali ke pemiliknya. Doctor Strange tersentak, memegang pundaknya, dan berkata "Kamu manusia paling kuat yang aku kenal." Seret salah satunya ke yang lain untuk memulainya kapan saja. Keduanya main di gambar yang sama terus: kalau salah satunya diangkat, yang lain langsung berhenti.
- **Gerbang Doctor Strange** (188 gambar, 6,3 detik, [sheet](hero-13/anim/preview/strange_gerbang_sheet.png)). Satu tangan menahan, tangan lainnya memutar: percik kecil menjadi busur api yang berputar makin besar sampai menjadi gerbang ke perpustakaannya, lalu kursinya dipanggil meluncur masuk dan gerbangnya menutup.
- **Jubah Doctor Strange** (196 gambar, 6,5 detik, [sheet](hero-13/anim/preview/strange_jubah_sheet.png)). Jubahnya melipat jadi syal, ia berbalik dan berjalan maju sambil menarik syal itu dari lehernya, mengayunkannya lewat atas kepala, dan kainnya terbuka lagi menjadi jubah yang berkibar. Mata ketiganya terbuka di akhir. Wajah, badan, dan bajunya piksel aslinya.
- **Adegan Iron Man** (351 gambar, 14,2 detik, [sheet armadanya](hero-13/anim/preview/iron_man_armada_sheet.png)). Ia berlutut, lima batu terangkat dari lantai dan menyala satu per satu di tangannya, lalu ia berdiri. Sepuluh zirah datang sebagai komet kecil dari kejauhan, satu terbang tepat ke arah layar, lalu semuanya melayang di sekelilingnya dan berkata "Jarvis always with you". Saat ia mengangkat tangan, mereka ikut mengangkat tangan. Ia berkata "I am Iron Man." dan menjentikkan jari, lalu mereka melesat pergi. Dari tepi layar ia berjalan dulu ke tempat yang memuat seluruh armadanya (kecuali di Mode Santai). Hero lain menunggu di luar armadanya, baru mendekat sesudah ia hilang. Spider-Man selalu paling depan: digambar di atas semua hero lain, dan menunggu serta berlutut paling dekat dengan Iron Man di sisinya. Tangannya hangus dan badannya hancur jadi partikel; yang tersisa hanya cahaya kecil di tempatnya. Lalu partikelnya berkumpul, badannya tersusun lagi dari kaki ke kepala, dan ia bangkit. Badannya dari dua lembar gambar pemilik repo (frame 101–172 dan 175–231); yang ditambahkan hanya efek cahaya dan partikelnya. Badan armadanya sama persis dengan badannya sendiri; hanya catnya yang berbeda-beda.
- **Zirah nano Iron Man** (266 gambar, 9,6 detik, [sheet](hero-13/anim/preview/iron_man_zirah_sheet.png)). Zirahnya terserap ke reaktor di dada sampai tinggal orangnya dengan baju hitam. Ia mengetuk reaktornya dua kali, dan logam nano mengalir ke seluruh badan: tepinya putih menyala, di belakangnya logam kelabu yang berubah menjadi pelat merah-emas. Telapaknya menyala dan menerangi badannya dari samping, helmnya tumbuh dari tengkuk, topengnya menutup dari atas, matanya menyala. Lalu ia terangkat dengan pendorongnya dan mendarat berlutut. Zirahnya piksel dari lembar gambar pemilik repo; kepala tanpa helm dan bajunya digambar baru karena tidak ada di lembar mana pun.
- **Adegan sepuluh cincin** (306 gambar, 10,2 detik, [sheet](hero-13/anim/preview/hero_cincin_sheet.png)). Tiap pukulan melepas dua gelang lewat kepalannya, dan di udara gelang itu membesar. Tendangannya menyalakan semuanya, sapuan tangannya memutar cincin di lantai lalu mengangkatnya menari di atas kepala. Ia melompat dan menghantam lantai, sepuluh cincin menembus tanah seperti bunga raksasa, lalu semuanya pulang ke lengannya. Telapak yang menapak tidak bergeser sama sekali; wajah, baju, dan gelangnya piksel aslinya.
- **Cerita sepuluh hero** (206–231 gambar per hero, 7,1–7,9 detik, [semua GIF-nya](hero-13/anim/README.md)). Masing-masing cerita utuh dengan satu kalimat: War Machine mengunci enam dron, Falcon berputar di antara tembakan, Spider-Man mengangkat beton yang menimpanya, Vision menahan peluru dengan jaring cahaya, Hawkeye tidak pernah meleset, Scarlet Witch melebur sembilan batu menjadi kupu-kupu, Captain America memanggil palu petir, Hulk jatuh dari langit seperti meteor, Black Widow menembus laser, dan Black Panther berlari bersama roh pantera. Selalu di lantai; dari tepi layar ia berjalan dulu ke tempat yang memuat semuanya, dan balon ucapannya hilang sebelum kejadian berikutnya.
- **Hero yang berduka** (234 gambar untuk 13 hero). Tidak ada badan baru yang digambar: semuanya disalin dari sheet gerak dan aksi hero itu sendiri. War Machine, Falcon, Doctor Strange, Vision, dan Captain America tidak punya gambar berlutut satu kaki, jadi gambar menunduknya diturunkan sampai tulang keringnya tertutup lantai. Pose Shang-Chi dari gerakan mendaratnya, dengan cincin api digambar lagi di belakangnya.
- **Suara doa dan jentikan jarinya** dihitung di HP (`HeroVoices.kt`). Doanya isakan dan gumaman tanpa kata, dengan nada berbeda untuk tiap hero. Bukan rekaman dan bukan tiruan suara pemain film. Hanya berbunyi kalau adegannya diminta (5 tap cepat pada Iron Man), HP tidak senyap atau bergetar, dan tidak ada musik yang sedang diputar.
- **Adegan Thor** (221 gambar, 7,4 detik). Pedangnya disarungkan ke punggung, palu datang bersama petir, lalu ia menebas dengan kapak dan mencabut pedangnya lagi. Kapaknya dari lembar gerakan pemilik repo; palunya rancangan baru.
- **Memori.** Gambar jurus dan adegan dimuat saat dibutuhkan (paling banyak kira-kira 24 MB; adegan membaca hati memakai 21 MB karena cuplikannya) dan dilepas saat layarnya tertutup atau Android meminta memori.
- **GIF di atas** bukan rekaman HP. Yang menampilkan layar aplikasi direkam dari tampilan yang dirender di komputer (Robolectric). GIF adegan, jurus, dan gaya santai dirender dari gambar dan waktu yang sama dengan aplikasi (`gerak/pratinjau_aksi.py`).
- **Kode:** `ui/components/desktop/` (gerak di `DesktopHeroWorld.kt`, `HeroBody.kt`, dan `WebSwing.kt`, jurus dan adegan di `HeroActs.kt` dan `HeroActSheets.kt`, goyangan dan charger di `HeroPhoneEvents.kt`, gambar di `DesktopHeroStage.kt`, kipas aksi di `HeroDock.kt`, permainan di `HeroPlay.kt` dan `HeroPlayArt.kt`) dan `ui/components/HeroStageInteraction.kt`. Tesnya `DesktopHeroWorldTest`, `HeroPlayTest` (permainannya), `HeroActsWorldTest`, `HeroVigilTest` (berduka untuk Iron Man dan suaranya), `HeroWorldChaosTest` (sentuhan dan kejadian HP dalam urutan acak), `HeroActSheetsTest`, `HeroMovesTest`, `HeroStageTouchTest`, `HeroSpeechBubbleTest`, `ShakeDetectorTest` (goyangan HP), dan `DesktopHeroStageUiTest`.

## Rust

Logika inti (tanggal promo, deteksi stok habis, dedup, pengelompokan berita Radar Global, filter makanan Mode Swipe) berjalan di Rust lewat `libnewst.so`, dengan cadangan Kotlin yang identik sehingga pratinjau AI Studio tetap jalan. Detail: [`rust/README.md`](rust/README.md).

## Build APK

GitHub Actions membangun APK setiap push ke branch `main`, setiap pull request, atau saat workflow dijalankan manual:

1. Buka tab **Actions**.
2. Pilih workflow **Build MallHunt AI APK**.
3. Unduh artifact **MallHunt-AI-cepat**.

| Artifact | Untuk apa |
| --- | --- |
| **MallHunt-AI-cepat** | Dipakai sehari-hari. Tidak debuggable dan membawa baseline profile, jadi scroll dan animasi lebih lancar. |
| **MallHunt-AI-debug** | Mencari bug. Android menjalankan Compose jauh lebih lambat di APK debug. |

Keduanya memakai kunci yang sama, jadi bisa saling memperbarui selama [kunci APK tetap](#kunci-apk-tetap) sudah dipasang.

Workflow juga menjalankan `testDebugUnitTest` dan `lintDebug` sebelum membangun APK. Laporan test dan lint diunggah sebagai artifact **MallHunt-AI-reports**.

### Kunci APK tetap

Android hanya mau memperbarui aplikasi bila APK baru ditandatangani dengan kunci yang sama. Simpan satu keystore debug
(alias `androiddebugkey`, sandi `android`) dalam bentuk base64 sebagai secret Actions **`DEBUG_KEYSTORE_BASE64`**
(Settings → Secrets and variables → Actions). Tanpa secret itu, setiap build memakai kunci sementara dan aplikasi lama
harus dihapus dulu.

- Sidik jari kunci muncul di ringkasan setiap build dan harus selalu sama.
- Simpan cadangan kuncinya. Jangan commit kunci ke repo: siapa pun yang memilikinya bisa membuat "pembaruan" palsu.

### Build lokal

Prasyarat: JDK 21 dan Android SDK 36.

```bash
./gradlew testDebugUnitTest lintDebug assembleCepat   # atau assembleDebug
```

Opsional:
- `GOOGLE_SERVICES_JSON` / `app/google-services.json` untuk Firebase AI & App Check. Pakai proyek Firebase paket **Spark** (tanpa billing); di paket Blaze Gemini bisa ditagih, karena itu AI-9 terkunci di aplikasi sampai dikonfirmasi.
- `debug.keystore` untuk signing APK cepat dan debug (di CI diambil dari secret, lihat [Kunci APK tetap](#kunci-apk-tetap)).
- `.env` mengikuti `.env.example`; tidak ada API key client-side yang wajib.

### Test integrasi live

Test end-to-end yang mengambil Threads dan memanggil AI remote dinonaktifkan secara default agar CI tidak flaky. Jalankan manual dengan:

```bash
RUN_LIVE_SCRAPER_TESTS=true ./gradlew testDebugUnitTest --tests "id.newst.ThreadsDiagnosticTest.crosscheckEndToEndThreadsSyncAndFreeAiExtraction"
```

## Batasan penting

- Scraping Threads publik bukan API resmi dan bisa berubah atau diblokir kapan saja. Login dilakukan sendiri oleh pengguna di browser dalam aplikasi; kata sandi tidak pernah diminta oleh MallHunt AI.
- Cookie sesi Threads disimpan di perangkat agar fitur feed pribadi bisa dipakai. Jangan bagikan backup perangkat yang berisi sesi login.
- AI tanpa akun dapat terkena rate limit; penyedia diistirahatkan sebentar dan aplikasi memakai AI Offline sambil menunggu — tidak pernah beralih ke layanan berbayar.
- Klaim "bebas biaya" belum dibuat: paket billing proyek Firebase tidak bisa diperiksa dari repo/aplikasi. Lihat daftar yang perlu dipastikan di [`docs/AUDIT_BIAYA.md`](docs/AUDIT_BIAYA.md).
- Feed aktif disimpan 7 hari, atau sampai masa berlakunya habis bila tertulis (paling lama 45 hari). Item Tersimpan otomatis dihapus setelah 14 hari.
- Isi dan ketersediaan sumber di luar Threads (Google Berita, katalogpromosi.com) diatur pemiliknya. Selalu cek syarat dan masa berlaku di tautan aslinya.
- Pertanyaan ke AI Kilo boleh disimpan dan dipakai melatih AI oleh penyedianya. Jangan tulis data pribadi di chat.
- APK cepat dan debug cocok untuk pemakaian pribadi; belum ditandatangani untuk rilis Play Store.
- Lagu dari Deezer/iTunes hanya pratinjau ±30 detik; ketersediaan, isi, dan masa berlakunya diatur penyedia. Radio, lagu Audius, dan lirik LRCLIB juga layanan pihak luar yang bisa berubah atau berhenti kapan saja. Proyek ini tidak berafiliasi dengan mereka atau dengan stasiun radionya.
- Radio dan lagu penuh online memakai kuota data selama diputar: siaran 128 kbps menghabiskan sekitar 60 MB per jam.
- Proyek ini tidak berafiliasi dengan Meta/Threads, Firebase, atau merek yang muncul di konten promo.

## Peta graf kode

[![Peta graf kode MallHunt AI](docs/peta-graf.jpg)](graphify-out/GRAPH_REPORT.md)

Peta hubungan antar kelas, fungsi, dan file di `app/` dan `rust/`, dibuat dengan [Graphify](https://github.com/Graphify-Labs/graphify) secara lokal tanpa AI cloud. Tiap titik adalah satu bagian kode, dan warnanya menandai kelompok yang saling terkait.

- [`graphify-out/GRAPH_REPORT.md`](graphify-out/GRAPH_REPORT.md): ringkasan yang bisa dibaca langsung di GitHub.
- [`graphify-out/graph.html`](graphify-out/graph.html): peta interaktif. Unduh lalu buka di browser (perlu internet untuk memuat pustaka grafnya).
- `graphify-out/graph.json`: data graf untuk agen AI, misalnya `graphify query "bagaimana promo disimpan?"`.

Peta tidak ikut berubah otomatis saat kode berubah. Untuk memperbaruinya: `uv tool install graphifyy`, lalu `graphify update .` dari folder repo. Cakupannya diatur di `.graphifyignore`.

## Dokumentasi

- [`docs/SMART_FEED.md`](docs/SMART_FEED.md): feed pintar, wilayah, mall, verifikasi promo, dan cara menyalakan push.
- [`docs/REKOMENDASI_REPO.md`](docs/REKOMENDASI_REPO.md): repo GitHub open source yang cocok untuk memperbagus aplikasi.
- Skill Claude Code `last30days` ada di `.claude/skills/last30days` (lihat `NEWST.md` di folder itu).
- `DESIGN.md` — sistem desain dan token visual.
- `docs/HERO_RESEARCH.md` — catatan riset animasi pixel.
- `THIRD_PARTY_NOTICES.md` — atribusi pihak ketiga.
