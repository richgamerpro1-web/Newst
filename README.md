# MallHunt AI

Aplikasi Android (Kotlin + Jetpack Compose) untuk memantau promo mall, gratis/giveaway, event, dan kabar AI terbaru dari Threads serta sumber publik lain. Postingan diambil, diringkas, dikategorikan, lalu ditampilkan dalam feed bergaya Liquid Glass.

## Fitur

- **Radar multi-kategori**: Semua, Mall, Promo, Gratisan, AI, dan Tersimpan.
- **Sumber Threads**: postingan publik, akun yang dipantau, serta feed pribadi/Following/My Profile setelah login lewat browser dalam aplikasi.
- **Ringkasan AI**: ekstraksi lokal + Multi-AI keyless, dengan fallback ke AI Offline bila jaringan atau kuota bermasalah. Model lokal Transformers.js opsional.
- **Kartu promo**: indikator suhu promo, status stok/validitas, media, tautan sumber, dan penyimpanan sementara.
- **Sinkronisasi**: sync manual, live auto-sync saat aplikasi terbuka, dan sync periodik lewat WorkManager.
- **Tambah manual / share**: tempel teks atau tautan Threads, atau kirim teks dari aplikasi lain ke MallHunt AI.
- **Tampilan**: tema terang/gelap/otomatis, efek Liquid Glass, dan Pixel Worlds sebagai bonus interaktif.
- **Penyimpanan lokal**: Room + DataStore. Tidak ada backend milik aplikasi ini.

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
