# MallHunt AI

Aplikasi Android (Kotlin + Jetpack Compose) untuk memantau promo mall, gratis/giveaway, event, dan kabar AI terbaru dari Threads serta sumber publik lain. Postingan diambil, diringkas, dikategorikan, lalu ditampilkan dalam feed bergaya Liquid Glass.

## Fitur

- **Radar multi-kategori**: Semua, Mall, Promo, Gratisan, AI, dan Tersimpan.
- **Sumber Threads**: postingan publik, akun yang dipantau, serta feed pribadi/Following/My Profile setelah login lewat browser dalam aplikasi. Token **Threads Graph API resmi** (opsional, di Pengaturan → 4b) dipakai lebih dulu karena paling stabil; scraping web punya percobaan ulang dan batas waktu total 45 detik.
- **Ringkasan AI**: ekstraksi lokal + Multi-AI keyless (Pollinations AI-1..8) dengan cadangan nyata **AI-9 Gemini lewat Firebase**. Maksimal 3 AI dicoba per postingan; jawaban AI yang bukan hasil ekstraksi (mis. pesan error) ditolak; lalu fallback ke AI Offline.
- **Tanggal promo**: tanggal berakhir dibaca dari teks ("s/d 31 Des", "20-27 Des", "hingga 25/12"). Promo yang lewat tanggal ditandai kedaluwarsa; filter "Sembunyikan Habis/Berakhir" ikut menyembunyikannya.
- **Notifikasi**: promo baru setelah sinkronisasi latar belakang (mengikuti filter kota), serta pengingat H-1 dan hari terakhir untuk promo tersimpan. Bisa dimatikan di Pengaturan → 4c.
- **Bagikan promo**: tombol bagikan di detail promo mengirim ringkasan rapi ke WhatsApp, Telegram, dll.
- **Kartu promo**: indikator suhu promo, status stok/validitas, media, tautan sumber, dan penyimpanan sementara.
- **Sinkronisasi**: sync manual, live auto-sync saat aplikasi terbuka, dan sync periodik lewat WorkManager.
- **Tambah manual / share**: tempel teks atau tautan Threads, atau kirim teks dari aplikasi lain ke MallHunt AI.
- **Tampilan**: tema terang/gelap/otomatis, efek Liquid Glass, dan Pixel Worlds sebagai bonus interaktif.
- **Gerak (UI tidak statis)**: kartu muncul berurutan dengan pegas, memantul saat ditekan, bergeser halus saat urutan/filter berubah, skeleton berkilau saat memuat, angka jumlah postingan bergulir, dan transisi tab Tersimpan. Semua efek ada di `ui/motion/MotionKit.kt` dan otomatis mati bila "Hapus animasi" aktif di Android. Detail sentuhan: getar halus saat simpan/bagikan/ubah status, ikon bookmark memantul saat disimpan, angka berlebar tetap (tidak bergeser saat berubah), dan label TalkBack pada kartu.
- **Penyimpanan lokal**: Room + DataStore. Tidak ada backend milik aplikasi ini. Database tidak lagi dihapus saat update skema: setiap perubahan `PromoEntity` wajib disertai migrasi (lihat `AppDatabase.kt`), dan skema diekspor ke `app/schemas/`.

## Rust

Logika inti (tanggal promo, deteksi stok habis, dedup) berjalan di Rust lewat `libnewst.so`, dengan cadangan Kotlin yang identik sehingga pratinjau AI Studio tetap jalan. Detail: [`rust/README.md`](rust/README.md).

## Build APK

GitHub Actions membangun APK debug setiap push ke branch `main`, setiap pull request, atau saat workflow dijalankan manual:

1. Buka tab **Actions**.
2. Pilih workflow **Build MallHunt AI APK**.
3. Unduh artifact **MallHunt-AI-debug**.

Workflow juga menjalankan `testDebugUnitTest` dan `lintDebug` sebelum membangun APK. Laporan test dan lint diunggah sebagai artifact **MallHunt-AI-reports**.

### Build lokal

Prasyarat: JDK 21 dan Android SDK 36.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Opsional:
- `GOOGLE_SERVICES_JSON` / `app/google-services.json` untuk Firebase AI & App Check.
- `debug.keystore` untuk signing debug (workflow membuatnya otomatis).
- `.env` mengikuti `.env.example`; tidak ada API key client-side yang wajib.

### Test integrasi live

Test end-to-end yang mengambil Threads dan memanggil AI remote dinonaktifkan secara default agar CI tidak flaky. Jalankan manual dengan:

```bash
RUN_LIVE_SCRAPER_TESTS=true ./gradlew testDebugUnitTest --tests "id.hpdealfinder.ThreadsDiagnosticTest.crosscheckEndToEndThreadsSyncAndFreeAiExtraction"
```

## Batasan penting

- Scraping Threads publik bukan API resmi dan bisa berubah atau diblokir kapan saja. Login dilakukan sendiri oleh pengguna di browser dalam aplikasi; kata sandi tidak pernah diminta oleh MallHunt AI.
- Cookie sesi Threads disimpan di perangkat agar fitur feed pribadi bisa dipakai. Jangan bagikan backup perangkat yang berisi sesi login.
- AI keyless dapat terkena rate limit; aplikasi otomatis beralih ke AI Offline.
- Feed aktif disimpan 7 hari dan item Tersimpan otomatis dihapus setelah 14 hari.
- APK debug cocok untuk uji coba pribadi; belum ditandatangani untuk rilis Play Store.
- Proyek ini tidak berafiliasi dengan Meta/Threads, Firebase, atau merek yang muncul di konten promo.

## Dokumentasi

- `DESIGN.md` — sistem desain dan token visual.
- `docs/AVENGERS_RESEARCH.md` — catatan riset animasi pixel.
- `THIRD_PARTY_NOTICES.md` — atribusi pihak ketiga.
