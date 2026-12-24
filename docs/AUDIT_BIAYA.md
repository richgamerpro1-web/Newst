# Audit Biaya & Jalur Request

Tanggal audit: 20 Desember 2026, jalur Kilo, Google Berita, dan katalog promo ditambahkan 23 Desember 2026.
Cakupan: seluruh kode `app/src/main`, dependensi Gradle (`gradle/libs.versions.toml`, `app/build.gradle.kts`),
dan workflow CI (`.github/workflows/build-apk.yml`).

## Aturan final

> **Newst harus memakai AI cloud GRATIS saja.** Tidak boleh ada pembayaran otomatis, upgrade otomatis,
> request berbayar, atau fallback ke layanan berbayar. Jika tidak ada penyedia gratis yang tersedia,
> AI menunggu, tidak mengeluarkan uang pengguna. Penyedia yang terdeteksi berubah (jadi berbayar)
> dinonaktifkan otomatis.

## Status: belum boleh diklaim "bebas biaya"

Seluruh jalur request di dalam kode sudah diaudit (tabel di bawah), tetapi **tiga hal tidak bisa
diverifikasi dari repositori** sehingga aplikasi dan dokumen ini **tidak** mengklaim sistem bebas biaya:

1. **Paket billing proyek Firebase** (Spark atau Blaze). `google-services.json` hanya ada sebagai secret CI,
   dan status billing tidak bisa dibaca dari aplikasi. Di paket Blaze, Gemini via Firebase (AI-9 dan
   chatbot Gemini) dan penilaian reCAPTCHA App Check di atas kuota gratis **bisa ditagih**.
   → AI-9 **terkunci secara bawaan** sampai pengguna sendiri memastikan paket Spark.
2. **Kondisi layanan Pollinations bisa berubah kapan saja.** Jalur ini tanpa akun dan tanpa kartu, jadi
   secara teknis tidak bisa menagih siapa pun; risikonya layanan berubah (butuh tier/akun/bayar) atau
   berhenti melayani. → Aplikasi mengecek katalog sendiri tiap 12 jam dan mematikan model yang berubah
   atau hilang. Hasil cek langsung saat audit ada di bagian berikut.
3. **Model berharga nol di gerbang Kilo juga bisa berubah kapan saja.** Jalur ini tanpa akun dan tanpa kartu,
   jadi tidak ada yang bisa ditagih, tetapi penyedianya bisa mengubah harga, batas, atau syaratnya. → Hanya model
   yang semua harganya tertulis nol yang dipakai, dan jalurnya mati sampai pengguna sendiri menyalakannya.

## Cek langsung Pollinations (20 Desember 2026)

Dicek dari lingkungan audit dengan request tanpa akun, seperti yang dikirim aplikasi:

| Request | Hasil | Arti untuk Newst |
|---|---|---|
| `GET /models` | Hanya **1** model: `openai-fast` (`tier: anonymous`, alias `openai`, `gpt-oss`, `gpt-oss-20b`, `ovh-reasoning`) | Hanya AI-1 yang masih gratis tanpa akun. AI-2..AI-8 **tidak ada** di katalog gratis → dinonaktifkan otomatis setelah cek katalog pertama. AI-1 dikirim dengan nama resmi `openai-fast`. |
| `POST /` model `openai`, `openai-fast`, mode JSON, dan `GET /{prompt}` | HTTP 400 `Invalid model or alias: "openai/gpt-6-luna:classic"` | Error di sisi server, bukan tagihan. AI-1 istirahat 30 menit lalu dicoba lagi; selama itu promo memakai AI Offline. |
| `POST /` model `mistral` | HTTP 404 `Model "mistral" isn't on the Classic API` | Model tidak tersedia gratis → nonaktif otomatis (aktif lagi sendiri jika katalog kembali mencantumkannya gratis). |
| Request kedua dalam 45 detik | **HTTP 402** `Free limit reached: 1 reply every 45 seconds per network. Please wait 44 seconds or [get unlimited replies](…)` | 402 di sini = **batas gratis**, bukan tagihan. Newst **menunggu** sesuai detik yang disebut, tidak pernah membuka tautan "unlimited" dan tidak memakai API key. |
| Header jawaban | `access-control-expose-headers: Payment-Required, Payment-Response, Retry-After` | Server mendukung protokol bayar-otomatis berbasis HTTP 402. Newst **tidak punya** klien pembayaran apa pun: 402 tanpa pesan batas gratis → penyedia dinonaktifkan; 402 dengan pesan batas gratis → menunggu. |

Kesimpulan: **saat audit, AI cloud tanpa akun praktis tidak bisa menjawab** (satu-satunya model gratis
sedang error). Sesuai aturan, Newst tidak mencari jalur berbayar: ekstraksi memakai AI Offline dan chatbot
menunggu/berhenti dengan pesan jujur. AI-9 (Gemini via Firebase) hanya bisa dipakai setelah pemilik
memastikan paket Spark.

## Cek langsung gerbang Kilo (22–23 Desember 2026)

Dicek tanpa akun dan tanpa API key, seperti yang dikirim aplikasi:

| Yang dicek | Hasil | Arti untuk Newst |
|---|---|---|
| `GET /api/v1/models` | Katalog memuat model berbayar dan model gratis; harga tiap model tertulis | Model dipakai hanya bila `isFree` benar, **semua** harga di katalog terbaca nol, dan namanya berakhiran `free`. Harga tidak ada atau tidak terbaca = ditolak. |
| `POST /api/v1/chat/completions` | `upstage/solar-mini-4-5-free` menjawab dengan baik; model gratis lain sering ramai atau lambat | Satu permintaan mencoba paling banyak 3 model dalam 40 detik. Model yang ramai, lambat, atau hilang diistirahatkan sendiri. |
| Ketentuan layanan | Isi permintaan ke model gratis boleh disimpan dan dipakai melatih AI; pengguna minimal 18 tahun | Mati secara bawaan. Kartu persetujuan menjelaskan apa saja yang dikirim, dan sebelum disetujui **tidak ada request apa pun** ke Kilo, termasuk cek katalog. |

## Jalur AI cloud

| Jalur | Host | Untuk | Kredensial | Bisa menagih? | Penjaga di kode |
|---|---|---|---|---|---|
| AI-1..AI-8 (Pollinations, tanpa akun) | `text.pollinations.ai` | Ekstraksi promo, chatbot | Tidak ada | Tidak: tanpa akun, API key, atau metode bayar | `FreeOnlyInterceptor` (host lain, header `Authorization`/API key, parameter `token`/`key`/`referrer`, dan redirect ke host lain ditolak sebelum keluar HP). `KeylessRateGate`: semua request tanpa akun (sinkronisasi + chatbot) dijatah **1 per 45 detik** sesuai batas gratis per jaringan. Hanya POST JSON (prompt tidak pernah ditaruh di URL). HTTP 402 tanpa pesan batas gratis, HTTP 401, pesan tier/kredit → nonaktif otomatis; 402/429 "Free limit reached" → menunggu sesuai detik yang diminta. HTTP 404 / model hilang dari katalog → nonaktif otomatis. Katalog `/models` dicek tiap 12 jam. Request memakai `private: true`. |
| AI-10 (gerbang Kilo, tanpa akun) | `ai-gateway.kilo.ai` | Ekstraksi promo, chatbot | Tidak ada | Tidak: tanpa akun, API key, atau metode bayar | Mati bawaan; menyala setelah pengguna menekan "Nyalakan" dan bisa dimatikan lagi di Pengaturan. Hanya model yang semua harganya nol di katalog (dicek tiap 12 jam, kedaluwarsa setelah 36 jam). Batas sendiri 120 panggilan/jam, dipesan sebelum request. HTTP 401 → nonaktif otomatis; 402 → model dicoret; 429 → menunggu jam berikutnya, atau hanya modelnya yang istirahat bila batasnya dari pembuat model. Penjaga host dan kredensialnya sama dengan AI-1..AI-8. |
| AI-9 Gemini via Firebase AI Logic | Endpoint Firebase AI Logic (`*.googleapis.com`) | Ekstraksi (cadangan), chatbot | `google-services.json` + token App Check | **Ya, jika proyek di paket Blaze** | Terkunci bawaan; dibuka hanya setelah pengguna mengonfirmasi paket Spark. Jatah aman 100 panggilan/hari (reset tengah malam Pasifik, sama dengan kuota gratis Gemini), dipesan sebelum request. Error billing → nonaktif otomatis. Kuota habis (429) → menunggu, tidak pindah ke jalur lain yang berbayar. |
| Firebase App Check | Layanan App Check / reCAPTCHA (rilis), penyedia debug (debug & cepat) | Token untuk Firebase AI Logic | Kunci situs reCAPTCHA di resource | Penilaian reCAPTCHA di atas kuota gratis bisa ditagih di proyek ber-billing | Perbarui-otomatis token dimatikan (`isTokenAutoRefreshEnabled = false`): token hanya diminta saat AI-9 benar-benar dipakai, dan AI-9 terkunci bawaan. |
| AI lokal (Transformers.js di WebView) | `cdn.jsdelivr.net`, `huggingface.co` | Unduh library & model, lalu jalan di HP | Tidak ada | Tidak | CDN publik; inferensi di perangkat. |
| AI Offline v1.0 | — | Ekstraksi lokal | — | Tidak | Selalu tersedia; dipakai saat AI cloud gratis belum siap. |

### Apa yang dikirim ke AI cloud

Berlaku untuk semua penyedia di atas. Aturannya ada di `ChatContext.isShareable`, `ChatContext.isFullyShareable`, dan
`AI_READABLE_CHANNELS`, dan diuji di `ChatContextTest` dengan memeriksa isi request yang keluar.

| Data | Perapian promo | Chatbot |
|---|---|---|
| Teks postingan publik Threads | Dikirim. Nama akun hanya untuk akun resmi. | Dikirim dengan nama akun publik dan tautannya, paling banyak 24 postingan yang cocok dengan pertanyaan |
| Teks yang ditempel pengguna dan pertanyaan chat | Dikirim | Dikirim |
| Artikel katalogpromosi.com | **Tidak** | Hanya fakta kartunya: judul, satu kalimat keuntungan, masa berlaku, tempat, tautan. Syarat dan isi artikelnya tidak. |
| Judul dari Google Berita | **Tidak** | **Tidak** |
| Postingan dari Feed Pribadi, Following, dan My Profile | **Tidak** | **Tidak** |
| Jawaban chat yang dibuat dari data di HP | — | **Tidak**: riwayatnya hanya memuat keterangan "dijawab dari data di HP" |

Pertanyaan tentang isi yang tidak boleh dikirim ("berita chatgpt terbaru", atau "nomor 2 syaratnya apa?" untuk artikel dan
postingan pribadi) dijawab langsung dari HP, tanpa request ke AI mana pun. Ringkasan dari AI ditutup dengan berita AI
terbaru yang ditulis HP sendiri; bagian itu dibuang lagi sebelum jawabannya dikirim sebagai riwayat.

### Auto Free Cloud Recovery (pemulihan otomatis)

Kode: `data/ai/FreeAiRecovery.kt`, dipakai router ekstraksi, chatbot, dan `FreeAiRecoveryWorker`.

| Aturan | Cara kerja |
|---|---|
| Pantau kuota | Status tiap penyedia disimpan di HP (`ProviderHealth`): sinyal terakhir, kapan mulai bermasalah, jumlah gagal beruntun, kapan boleh dicoba lagi, sukses terakhir. |
| Bedakan sinyal | `RATE_LIMITED` (429 / 402 "Free limit reached", tunggu detik yang diminta), `FREE_QUOTA_EXHAUSTED` (kuota harian/bulanan), `AUTH_FAILED` (App Check/kunci proyek tidak valid — bukan tagihan), `PAYMENT_REQUIRED` (402 tanpa pesan batas gratis, 401 tanpa akun, billing) → **blokir**, `MODEL_UNAVAILABLE` (404) → blokir sampai katalog menyatakan gratis lagi. |
| Free Tier Validator | `FreeTierValidator.check` dipanggil tepat sebelum SETIAP request. Ditolak bila: diblokir; model tanpa akun belum pernah divalidasi katalog, tier kosong/tidak dikenal (harga tidak diketahui), tier berbayar, atau validasi > 36 jam; Firebase belum dikonfirmasi Spark atau batas aman harian tercapai. |
| Fallback gratis | Hanya ke penyedia berikutnya yang lolos validator. Tidak pernah ke model berbayar; tidak ada billing/upgrade otomatis. Header bayar-otomatis x402 (`X-PAYMENT`, `Payment-Signature`) ditolak `FreeOnlyInterceptor` sebelum keluar HP. |
| Backoff eksponensial | Jeda dasar per sinyal ×2 tiap kegagalan beruntun, dengan batas (rate limit 10 menit, kuota 6 jam, gangguan 30 menit, autentikasi 12 jam); permintaan tunggu dari server selalu dihormati. Kuota Gemini gratis menunggu sampai tengah malam Pasifik. |
| Cek ulang hemat kuota | Tidak ada ping terpisah: request nyata berikutnya setelah jeda habis menjadi pemeriksaannya. Sukses → penyedia aktif kembali dan backoff direset. Katalog gratis dicek terjadwal (12 jam, atau 30 menit setelah gagal) dan hanya saat ada yang butuh AI. |

### Saat semua AI cloud gratis habis: Offline Degraded Mode

- **Spanduk jujur** di beranda & chatbot: "Mode Offline · AI cloud gratis tidak tersedia", dengan perkiraan jam cek ulang.
  Selama tawaran AI Kilo belum dijawab, tawaran itu yang tampil di sana. Tombol "Nyalakan" baru ada setelah penjelasan
  tentang teks yang dikirim terbuka (`FreeAiOfferCardTest`).
- **Ekstraksi promo**: postingan tetap masuk dengan label `Dijawab oleh AI Offline v1.0`; sinkronisasi berikutnya
  memperkayanya lagi saat AI gratis pulih. Berita tersimpan, Radar Global, dan terjemahan ML Kit tidak bergantung pada AI cloud.
- **Chatbot**: jeda singkat (≤ 3 menit) → hitung mundur *Menunggu AI gratis*. Lebih lama → jawaban **tersimpan** dari cache
  (diberi label "Jawaban tersimpan … bukan jawaban baru") atau ringkasan/pencarian dari data di HP berlabel
  "bukan AI generatif". Tidak pernah berpura-pura AI generatif sedang bekerja.
- **Antrean aman**: pertanyaan disimpan (maks 10, ≤ 1.000 karakter, tanpa kata sandi/token/nomor kartu, kedaluwarsa 7 hari,
  maks 4 percobaan) dan dijawab otomatis saat AI gratis pulih — di aplikasi (1 per 45 detik) atau oleh `FreeAiRecoveryWorker`.
- **Baterai**: worker hanya dijadwalkan bila antrean berisi, sekali jalan (bukan polling), butuh internet & baterai tidak lemah,
  dan dibatalkan saat antrean kosong. Status di UI dihitung dari cache tanpa jaringan.

## Jalur non-AI

| Jalur | Host | Kredensial | Bisa menagih? |
|---|---|---|---|
| Threads web (scraping) | `www.threads.com`, `www.threads.net` | Cookie login milik pengguna (opsional) | Tidak |
| Threads Graph API resmi (opsional) | `graph.threads.net` | Token pengguna (opsional) | Tidak (API gratis) |
| Berita promo, acara, dan AI | `news.google.com` (RSS) | Tidak ada | Tidak. Umpannya untuk pembaca pribadi non-komersial, jadi judulnya hanya tampil di HP dengan nama media dan tautannya. |
| Katalog promo | `katalogpromosi.com` (RSS dan gambar posternya) | Tidak ada | Tidak. Diambil judul, kutipan singkat, dan keterangan klaim, selalu dengan tautan ke artikelnya. Umpan disimpan di cache HP dan dicek ulang secara kondisional; gagal karena jaringan atau server dicoba sekali lagi, ditolak (4xx) tidak. |
| Radar Global: RSS/Atom (60+ sumber), GitHub REST/Atom, arXiv, CISA, dll. | Lihat `intel/IntelSources.kt` | Token GitHub opsional | Tidak |
| Reddit Data API (opsional) | `www.reddit.com`, `oauth.reddit.com` | Client ID pengguna | Tidak untuk pemakaian pribadi dalam batas gratis Reddit |
| Terjemahan ML Kit | Server unduhan model Google | Tidak ada | Tidak (model gratis, inferensi di HP) |
| Gambar/video postingan (Coil, Media3) | CDN media sumber | Tidak ada | Tidak |
| Peta & pencarian Google (termasuk "Cari terdekat" di Roda makan) | `www.google.com` / tautan `geo:` (dibuka di aplikasi lain lewat intent) | Tidak ada | Tidak (bukan panggilan API) |
| Lagu di HP | — (file lokal MediaStore) | — | Tidak |
| Katalog & pratinjau 30 detik | `api.deezer.com`, `itunes.apple.com`, `rss.applemarketingtools.com`, CDN suara & sampulnya | Tidak ada | Tidak |
| Radio: daftar stasiun | `all.api.radio-browser.info` dan server Radio Browser lain yang didaftarkannya | Tidak ada | Tidak (direktori komunitas) |
| Radio: suara | Server masing-masing stasiun (`https` saja) | Tidak ada | Tidak dari stasiun; **kuota internet terpakai terus** selama siaran berjalan |
| Lagu penuh | `api.audius.co` dan server isi Audius | Tidak ada (hanya nama aplikasi) | Tidak |
| Lirik | `lrclib.net` | Tidak ada | Tidak; diminta hanya saat panel lirik dibuka, menunggu bila server meminta (429/503) |
| Suara tenang, equalizer, visualizer, Alat | — (dihitung di HP) | — | Tidak |
| Feed pintar: RSS resmi mall & ANTARA | Lihat `assets/smartfeed/sources.json` | Tidak ada | Tidak |
| Feed pintar: pembaruan katalog, paling sering sekali sehari | `raw.githubusercontent.com` (repo publik ini) | Tidak ada | Tidak |
| Push (opsional) | Firebase Cloud Messaging | `google-services.json`; pengirimnya memakai secret CI `FIREBASE_SERVICE_ACCOUNT` | Tidak: FCM termasuk layanan tanpa biaya di paket Spark maupun Blaze |
| Lokasi HP | — (`LocationManager` Android, bukan API berbayar) | — | Tidak |
| Scraper bridge (opsional) | URL `https://` milik pengguna | Diatur pengguna | Biaya server itu di luar aplikasi |

Jalur musik dan Alat ditambahkan & diperiksa 23 Desember 2026: tidak satu pun memakai AI, API key, akun, atau
library baru, jadi aturan "AI cloud gratis saja" di atas tidak berubah.

Jalur feed pintar ditambahkan & diperiksa 24 Desember 2026. Peringkat, wilayah, dan verifikasi dihitung di HP tanpa AI. Promo dari
RSS resmi tidak dikirim ke AI untuk dirapikan; saat pengguna bertanya ke chatbot, faktanya bisa ikut sebagai bahan jawaban. Berita
tidak pernah dikirim. Promo dari Threads tetap memakai jalur AI gratis yang lama, dengan penjaga yang sama.

## Konfigurasi billing yang diperiksa

- Tidak ada Google Play Billing, pembelian dalam aplikasi, SDK iklan, atau API pembayaran di dependensi.
- Firebase yang aktif hanya `firebase-ai`, `firebase-appcheck-recaptcha`, `firebase-appcheck-debug`, `firebase-messaging`
  (Firestore & Auth dikomentari). Tidak ada API key AI di kode; `.env.example` tidak mewajibkan key apa pun.
- Tidak ada kode yang bisa mengubah paket Firebase/Google Cloud atau mengaktifkan billing ("upgrade otomatis" tidak mungkin dari aplikasi).
- CI (GitHub Actions) berjalan di repo publik → menit Actions gratis. Jika repo dijadikan privat,
  pastikan batas belanja (*spending limit*) Actions tetap $0.

## Yang perlu dipastikan pemilik proyek

1. Firebase Console → proyek aplikasi → **Usage and billing**: paket **Spark (No-cost)**.
2. Google Cloud Console → **Billing → My projects**: proyek Firebase tidak tertaut ke akun billing.
3. Baru setelah itu buka kunci AI-9 di aplikasi (Pengaturan → 2. AI Cloud Gratis Saja). Jika ragu, biarkan
   terkunci: aplikasi tetap jalan dengan AI tanpa akun dan AI Offline.
4. Jika repo privat: spending limit GitHub Actions = $0.

## Pengujian

Jalur yang ditambahkan 23 Desember 2026: `FreeGatewayTest` (hanya model berharga nol, tidak ada request sebelum
disetujui, batas per jam, arti 401/402/429), `PromoReaderTest` (jawaban AI dicocokkan ke teks asli), `ChatContextTest`
(isi request chatbot, termasuk yang tidak boleh ada di dalamnya), serta `FreshSourcesTest`, `NewsFeedTest`, dan
`PromoCatalogTest` (umpan berita dan katalog).

`app/src/test/java/id/hpdealfinder/FreeAiRecoveryTest.kt` menjalankan skenario lewat server palsu di BELAKANG
`FreeOnlyInterceptor`: penyedia A kuota habis, penyedia B kena rate limit (backoff ×2), penyedia gratis berikutnya
menjawab; semua penyedia tidak tersedia (Offline Degraded Mode, antrean, nol request); penyedia gratis pulih (antrean
dijawab, cache terisi); penyedia berubah jadi berbayar (katalog & HTTP 402 → diblokir, tidak dipanggil lagi). Setelah
setiap skenario dicek bahwa tidak ada request ke host lain atau yang membawa kredensial/bukti bayar.
`app/src/test/java/id/hpdealfinder/FreeAiPolicyTest.kt` menguji klasifikasi 402/401/429/billing (termasuk
teks asli "Free limit reached" dari Pollinations → menunggu 45 detik), 404/400 model, isi katalog asli
(hanya `openai-fast` → AI-2..AI-8 nonaktif, AI-1 memakai nama resmi), jatah 1 request/45 detik, deteksi
perubahan katalog (termasuk keputusan pengguna mengaktifkan lagi), jatah harian Firebase & reset Pasifik,
penolakan host/kredensial sebelum request keluar, serta router dan chatbot yang menunggu (tanpa jaringan)
saat tidak ada penyedia gratis.
