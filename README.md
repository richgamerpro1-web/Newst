# MallHunt AI

Aplikasi Android (Kotlin + Jetpack Compose) untuk memantau promo mall, gratis/giveaway, event, dan kabar AI terbaru dari Threads serta sumber publik lain. Postingan diambil, diringkas, dikategorikan, lalu ditampilkan dalam feed bergaya Liquid Glass.

## Fitur

- **Radar multi-kategori**: Semua, Mall, Promo, Gratisan, AI, dan Tersimpan.
- **Sumber Threads**: postingan publik, akun yang dipantau, serta feed pribadi/Following/My Profile setelah login lewat browser dalam aplikasi. Token **Threads Graph API resmi** (opsional, di Pengaturan → 4b) dipakai lebih dulu karena paling stabil; scraping web punya percobaan ulang dan batas waktu total 45 detik.
- **Sumber lain, tanpa kunci**: berita promo, acara, dan AI dari RSS Google Berita, serta promo dan acara harian dari RSS katalogpromosi.com. Keduanya punya tanggal terbit asli dan selalu ditautkan ke sumbernya.
- **Hasil yang segar**: tanggal unggah dibaca dari kode postingan, yang lebih dari 7 hari dibuang kecuali masa berlakunya tertulis dan belum lewat (paling lama 45 hari). Topik dan akun bergiliran di tiap sinkronisasi (`data/scraper/SourcePlan.kt`).
- **Yang tampil memang penawaran**: pertanyaan, keluhan, lowongan, cari tenant, dan jualan pribadi disaring di HP (`data/PostJudge.kt`, `data/AiNewsJudge.kt`). Postingan dari Threads yang diragukan hanya muncul bila hasil pencariannya sedikit.
- **Pencarian**: "promo kopi bandung", "bazaar jakarta", "sepatu atau tas", atau "berita chatgpt" dipahami sebagai barang, tempat, acara, atau topik, lalu dicari di internet dan di HP sekaligus. Bila yang persis tidak ada, yang tampil yang paling mendekati, dengan keterangan (`data/search/PromoSearch.kt`).
- **Ringkasan AI — AI cloud GRATIS saja**: ekstraksi lokal + AI tanpa akun/API key: gerbang **Kilo** (AI-10, mati sampai kamu menekan "Nyalakan", hanya model yang semua harganya nol) dan Pollinations (AI-1..8). Beberapa postingan dibaca sekaligus, lalu jawabannya dicocokkan ke teks asli: harga, tanggal, dan tempat yang tidak tertulis dibuang. Tidak ada pembayaran otomatis, upgrade otomatis, request berbayar, atau fallback berbayar: penyedia yang terdeteksi berubah jadi berbayar (HTTP 402, butuh akun/tier, error billing, katalog berubah) dinonaktifkan otomatis, model yang hilang dari katalog gratis juga dinonaktifkan, request tanpa akun dijatah 1 per 45 detik (batas gratis Pollinations; "Free limit reached" = menunggu, bukan tagihan), dan bila tidak ada AI gratis yang siap, AI menunggu (postingan memakai AI Offline lalu diperkaya ulang nanti). Cek langsung 20–23 Des 2026: satu-satunya model gratis Pollinations sedang error di server, jadi tanpa Kilo ekstraksi praktis memakai AI Offline. **AI-9 Gemini lewat Firebase terkunci** sampai pengguna memastikan proyek Firebase di paket Spark (tanpa billing), dengan batas 100 panggilan/hari. Detail & status audit: [`docs/AUDIT_BIAYA.md`](docs/AUDIT_BIAYA.md).
- **Auto Free Cloud Recovery**: status kuota tiap penyedia disimpan di HP, jeda coba-ulang naik eksponensial, dan setiap request lewat Free Tier Validator (harga tidak diketahui = ditolak). Penyedia aktif kembali otomatis setelah jawaban gratis pertama yang berhasil.
- **Offline Degraded Mode**: bila semua AI cloud gratis habis, aplikasi tetap berguna — spanduk jujur, berita tersimpan, terjemahan ML Kit, AI Offline, jawaban tersimpan (cache) atau ringkasan dari data di HP berlabel "bukan AI generatif", dan pertanyaan masuk antrean aman yang dijawab otomatis saat AI gratis pulih.
- **Chatbot ringkas APK**: memakai AI cloud gratis yang sama. Yang ditanyakan dan belum ada di HP dicari dulu di internet, pertanyaan lanjutan ("nomor 2 sampai kapan?") dipahami, dan tautan, angka, serta kota dalam jawaban AI diperiksa lagi di HP. Postingan pribadi, judul berita, dan isi artikel katalog tidak pernah dikirim ke AI; pertanyaan tentang itu dijawab langsung dari HP. Jeda singkat tampil hitung mundur *Menunggu AI gratis*. Tombol **📰 Ringkasan 30 Hari** (gaya skill last30days) meringkas 30 hari terakhir, tetap jalan saat offline.
- **Mode Swipe 3D** (menu ⋯): kartu promo bertumpuk yang miring 3D mengikuti jari; geser kanan simpan, kiri lewati, tombol kembali; filter Makanan & Minuman / Gratisan / Event; promo makanan yang disimpan memicu semburan emoji ☕🍔🍕. Hero pixel ikut bereaksi (lihat [Reaksi hero pixel](#reaksi-hero-pixel-di-mode-swipe)).
- **Intro pembuka**: logo berputar 3D, titik-titik mengorbit, nama aplikasi jatuh per huruf, lalu lingkaran menyingkap aplikasi (±1,9 detik, ketuk untuk lewati, otomatis singkat bila animasi dimatikan).
- **Tanggal promo**: tanggal berakhir dibaca dari teks ("s/d 31 Des", "dari tgl 20-27 Des", "hingga 25/12", "terakhir besok" dihitung dari hari postingannya). Promo yang lewat tanggal ditandai kedaluwarsa; filter "Sembunyikan Habis/Berakhir" ikut menyembunyikannya.
- **Notifikasi**: promo baru setelah sinkronisasi latar belakang (mengikuti filter kota), serta pengingat H-1 dan hari terakhir untuk promo tersimpan. Bisa dimatikan di Pengaturan → 4c.
- **Bagikan promo**: tombol bagikan di detail promo mengirim ringkasan rapi ke WhatsApp, Telegram, dll.
- **Kartu promo**: indikator suhu promo, status stok/validitas, media, tautan sumber, dan penyimpanan sementara.
- **Sinkronisasi**: sync manual, live auto-sync saat aplikasi terbuka, dan sync periodik lewat WorkManager.
- **Tambah manual / share**: tempel teks atau tautan Threads, atau kirim teks dari aplikasi lain ke MallHunt AI.
- **Ikon APK**: ilustrasi hadiah Natal pixel (adaptive icon; sumber gambar di `docs/app-icon-source.png`).
- **Tampilan**: tema terang/gelap/otomatis, efek Liquid Glass, dan Pixel Worlds sebagai bonus interaktif.
- **Gerak (UI tidak statis)**: cincin aurora berputar di avatar chatbot saat AI berpikir, titik "mengetik" bergelombang, jawaban muncul seperti mesin ketik, hitung mundur melingkar saat menunggu AI gratis, perisai "gratis saja" yang bergoyang saat penyedia dinonaktifkan, gelembung chat memantul dari ekornya, dan kartu miring 3D mengikuti jari (`ui/motion/AiFx.kt`, matematika geraknya diuji di `AiFxMathTest`). Kartu muncul berurutan dengan pegas, memantul saat ditekan, bergeser halus saat urutan/filter berubah, skeleton berkilau saat memuat, angka jumlah postingan bergulir, dan transisi tab Tersimpan. Semua efek ada di `ui/motion/MotionKit.kt` dan otomatis mati bila "Hapus animasi" aktif di Android. Detail sentuhan: getar halus saat simpan/bagikan/ubah status, ikon bookmark memantul saat disimpan, angka berlebar tetap (tidak bergeser saat berubah), dan label TalkBack pada kartu.
- **Mode Ringan Otomatis**: saat aplikasi terukur tersendat di HP (≥20% frame lebih lambat dari 32 ms pada dua pengukuran berturut-turut), blur kaca dan hiasan feed dimatikan sendiri. Hasil ukur hanya disimpan di HP. Bisa dimatikan di Pengaturan (`ui/motion/SmoothnessMonitor.kt`).
- **Musik (menu ⋯ → Musik)**: pencarian otomatis saat mengetik (tanpa input manual per lagu), Beranda (baru diputar, trending, rekomendasi dari artis favorit/riwayat, genre), Cari, Discover (genre + tangga lagu), Trending, halaman Artis & Album, Koleksi (Favorit, Baru diputar, Playlist, Lagu di HP), Now Playing (sampul besar beranimasi, seek bar gelombang, visualizer, acak/ulang) dan Antrean (lompat, naik/turun, hapus). Latar gelap "liquid glass": permukaan kaca, gradien dinamis dari warna sampul, blur (Android 12+), bottom navigation dengan indikator cair, mini player melayang. Pemutaran tetap lewat `PlaybackService` Media3: jalan di latar belakang, kontrol di notifikasi & layar kunci.
  - **Sumber legal**: metadata (judul, artis, album, sampul, durasi, genre, tahun) dari **Deezer API** publik, cadangan otomatis **iTunes Search API** + Apple Marketing Tools RSS bila Deezer gagal. Keduanya tanpa API key. Audio online hanya **pratinjau resmi ±30 detik** yang disediakan API tersebut (berlabel "30 dtk", ada tombol buka di sumber); lagu penuh hanya dari file milik pengguna di HP. Tidak ada scraping, unduhan audio, atau pembobolan DRM.
  - Metadata disimpan di cache (memori + `cacheDir/music-meta`, TTL 1–6 jam, genre 7 hari) dan dipakai saat offline; pencarian memakai pagination. Favorit, playlist, dan riwayat disimpan di `filesDir/music/library.json`. URL pratinjau Deezer yang kedaluwarsa diambil ulang otomatis sekali saat gagal diputar.
  - Visualizer dan bentuk gelombang seek bar adalah animasi dekoratif (bentuk stabil per lagu), bukan analisis sinyal audio, karena itu butuh izin rekam audio.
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
| ![War Machine mendorong kartu](avengers-13/anim/preview/swipe_skip_war_machine.gif) | ![Captain America melempar perisai](avengers-13/anim/preview/swipe_save_cap_shield.gif) | ![Doctor Strange membuka portal](avengers-13/anim/preview/swipe_undo_strange_portal.gif) |
| War Machine masuk dari kanan, menempel di kartu, lalu mendorongnya keluar | Captain America melempar perisai (8 frame putar) lalu menangkapnya kembali | Doctor Strange membuka portal (40 frame), kartu keluar dari portal |

| Swipe dibatalkan | Lempar cepat | Tiap 10 simpanan | Saat dibuka |
|---|---|---|---|
| ![Spider-Man menarik kartu](avengers-13/anim/preview/swipe_cancel_spider_web.gif) | ![Petir Thor](avengers-13/anim/preview/swipe_fast_thor_bolt.gif) | ![Avengers Assemble](avengers-13/anim/preview/swipe_assemble.gif) | ![Iron Man mendarat](avengers-13/anim/preview/swipe_intro_iron_man.gif) |
| Spider-Man menarik kartu kembali dengan jaring | Thor menyambar kartu dengan petir | 14 hero melompat bergelombang | Iron Man mendarat, berdiri, lalu jadi debu (41 frame) |

| Semua kartu sudah dilihat |
|---|
| ![Doctor Strange beraura api emas](avengers-13/anim/preview/swipe_empty_strange_aura.gif) |
| Doctor Strange beraura api emas, 48 frame dari sheet pengguna, diputar maju-mundur. Kalau "Hapus animasi" aktif, tampil emoji 🎉. |

Keterangan:
- GIF di atas adalah **simulasi**, bukan rekaman HP. GIF dirender di Python dengan strip PNG dan timeline yang sama
  dengan aplikasi ([`avengers-13/anim/make_swipe_previews.py`](avengers-13/anim/make_swipe_previews.py)).
- Kode reaksi ada di `ui/swipe/HeroReactions.kt` dan `ui/swipe/HeroReactionMath.kt` (diuji di `HeroReactionMathTest`).
- Animasi idle 14 hero, sheet jalan, dan asal setiap frame dijelaskan di
  [`avengers-13/anim/README.md`](avengers-13/anim/README.md).

## Hero berjalan di atas ikon aplikasi

Ke-13 hero berjalan di layar aplikasi seperti *desktop pet*: berpindah tempat sungguhan di atas navigasi bawah,
tombol `+`, tombol chat, dan pemutar musik. Hero terbang berkeliling di atasnya. Tidak ada kotak atau latar gelap di
belakang mereka.

![Hero berjalan di atas navigasi bawah, pindah tab, lalu Kumpul!](avengers-13/anim/preview/hero_desktop_jalan.gif)

![Hulk diangkat, dibawa, lalu dijatuhkan ke tombol +](avengers-13/anim/preview/hero_desktop_angkat.gif)

| Kejadian | Reaksi |
|---|---|
| Tidak disentuh | Hero berdiri berjalan, berlari, berbalik, berhenti, dan meloncat naik-turun ke tombol. Hero terbang melayang dan sesekali memutari layar. |
| Tap hero | Tap pertama menyerang, tap berikutnya jurus spesial, dan 5 tap cepat memicu ultimate. 5 tap ke Hulk membuat semua hero ikut menyerang. |
| **Tahan hero lalu seret** | Hero terangkat dan mengikuti jari. Saat dilepas, hero terlempar: jatuh kena gravitasi, memantul, lalu mendarat di navigasi bawah, tombol, atau kartu di bawahnya. |
| **Bawa Black Widow ke kartu promo** | Bidikan pixel muncul di jari. Kalau dilepas di atas kartu, kartunya dipindai lalu detail promonya terbuka. |
| Pindah tab | Penjaga tab berlari ke ikon tabnya: Semua → Iron Man, Mall → Black Panther, Promo → Black Widow, Makan → Thor, Gratisan → Hulk, AI → Vision, Tersimpan → Captain America |
| Promo disimpan | Captain America berlari ke ikon Simpan |
| Item baru masuk setelah sinkronisasi | Vision menyorot; kalau ada 5 item atau lebih, Spider-Man ikut |
| Sinkronisasi dimulai | Thor menyambar |
| Feed digulir cepat | Hero terbang ikut melesat |
| Sesekali | Duet dua hero, dan ultimate dari **hero hari ini**. Ke-13 hero mendapat giliran dalam 13 hari. |
| Malam (22.00–05.00), mode hemat daya, atau baterai ≤15% | Hero lebih santai, tanpa duet dan ultimate otomatis. Saat hemat baterai, animasinya 15 fps. |

**Toolbar hero** ada di kiri bawah, bergambar wajah hero hari ini:
- **Gerak:** Otomatis, Jalan terus, atau Santai.
- **Jumlah hero:** 13, 6, 3, atau 0 (sembunyikan semua).
- **Kumpul!:** semua hero berkumpul.
- **Pixel Worlds:** membuka layar Pixel Worlds.

Pilihan gerak dan jumlah hero tersimpan di HP.

Keterangan:
- **Feed tetap berfungsi.** Scroll dan tap kartu tetap jalan di sela-sela hero. Yang diambil hero hanya tap yang tepat mengenai badannya, dan geseran saat ia sedang dipegang.
- **Saat feed tertutup** layar lain (baca artikel, musik, radar), hero berhenti digambar supaya tidak membebani HP.
- **"Hapus animasi" aktif:** gerak awalnya Santai, dan reaksi otomatis mati.
- **File gambar hero tidak diubah.** Semua piksel berasal dari `assets/atlas/` dan sheet di [`avengers-13/anim/`](avengers-13/anim/README.md), diperbesar dengan kelipatan bulat tanpa penghalusan.
- **Frame serangan utuh.** Di atlas, badan hero pada 83 frame serangan dan spesial terpotong atau melar. Aplikasi menampilkan versi utuhnya dari `assets/atlas/utuh/`, yang disusun ulang dari sprite asli hero yang sama ([sebelum dan sesudah](avengers-13/anim/preview/frame_utuh.png)).
- **GIF di atas** direkam dari tampilan aplikasi yang dirender di komputer (Robolectric), bukan dari HP.
- **Kode:** `ui/components/desktop/` (gerak di `DesktopHeroWorld.kt`, gambar di `DesktopHeroStage.kt`, toolbar di `HeroDock.kt`) dan `ui/components/HeroStageInteraction.kt`. Tesnya `DesktopHeroWorldTest`, `HeroStageTouchTest`, dan `DesktopHeroStageUiTest`.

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
RUN_LIVE_SCRAPER_TESTS=true ./gradlew testDebugUnitTest --tests "id.hpdealfinder.ThreadsDiagnosticTest.crosscheckEndToEndThreadsSyncAndFreeAiExtraction"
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
- Musik online hanya pratinjau ±30 detik dari Deezer/iTunes; ketersediaan, isi, dan masa berlaku pratinjau diatur penyedia. Proyek ini tidak berafiliasi dengan Deezer atau Apple.
- Proyek ini tidak berafiliasi dengan Meta/Threads, Firebase, atau merek yang muncul di konten promo.

## Dokumentasi

- [`docs/REKOMENDASI_REPO.md`](docs/REKOMENDASI_REPO.md): repo GitHub open source yang cocok untuk memperbagus aplikasi.
- Skill Claude Code `last30days` ada di `.claude/skills/last30days` (lihat `NEWST.md` di folder itu).
- `DESIGN.md` — sistem desain dan token visual.
- `docs/AVENGERS_RESEARCH.md` — catatan riset animasi pixel.
- `THIRD_PARTY_NOTICES.md` — atribusi pihak ketiga.
