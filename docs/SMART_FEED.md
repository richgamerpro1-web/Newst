# Feed pintar Newst

Feed yang sudah ada kini mencampur berita, promo, mall, makanan, barang gratis, giveaway, voucher, dan flash sale, lalu
mengurutkannya menurut wilayah dan minat. Semuanya dihitung di HP. Newst tidak punya server, akun, atau basis data pengguna.

## Alur

```
RSS resmi mall & media ───────┐
Threads (seperti dulu) ───────┤
Google Berita, katalogpromosi ┼─> kategori, wilayah, status verifikasi ─> tanpa duplikat ─> peringkat ─> halaman 20 kartu
Tambah manual ────────────────┘                                                   └─> notifikasi (wilayah tersimpan, tanpa GPS)
```

| Bagian | Folder | Isi |
|---|---|---|
| Wilayah | `location/` | Batas administratif, deteksi sekali jalan, wilayah tersimpan |
| Promo & mall | `discovery/` | Katalog, sumber resmi, verifikasi, pembaruan katalog |
| Peringkat | `smartfeed/` | Kategori, mesin peringkat, dedup, pagination, minat |
| Notifikasi | `notify/`, `worker/` | Aturan kirim, riwayat, push opsional |
| Layar | `ui/`, `ui/location/`, `ui/mall/` | Filter, pemilih wilayah, halaman mall, pengaturan |

## Peringkat

Bobotnya ada di `assets/smartfeed/ranking.json`: lokasi 0,22; kebaruan 0,20; minat 0,16; kualitas sumber 0,12;
popularitas 0,10; kategori 0,08; masa berlaku 0,08; keterlibatan 0,04.

- Faktor yang datanya tidak ada **dilewati**, bukan diisi tebakan. RSS resmi tidak punya jumlah suka, jadi popularitasnya kosong.
- Minat baru dipakai setelah **8 interaksi positif**. Sebelum itu aplikasi menulis "Belum cukup data".
- Yang sudah dilihat, dibuka, atau disimpan turun. Yang disembunyikan hilang. Promo kedaluwarsa tidak pernah masuk.
- Sumber atau kategori yang sama tidak ditumpuk berurutan.
- Saat mencari, yang persis cocok selalu di atas yang cuma mirip. Menyebut kota ("kopi bandung") mencari di kota itu, tanpa mengubah
  wilayah yang tersimpan.
- Alasan peringkat bisa dibaca di menu `...` setiap kartu.

## Lokasi

| Mode | Cara kerja |
|---|---|
| Otomatis | Baca lokasi **sekali** setiap Newst dibuka (paling lama 20 detik), lalu GPS dilepas |
| Terakhir diketahui | Wilayah hasil deteksi sebelumnya, selalu ditulis "bukan posisi sekarang" |
| Pilih sendiri | Tanpa GPS dan tanpa izin |
| Semua wilayah | Tidak memakai wilayah |

- Yang disimpan hanya id wilayah, kecamatan, dan waktunya. Koordinat tidak disimpan dan tidak dikirim.
- Tidak ada izin lokasi latar belakang dan tidak ada layanan lokasi. `onStop` melepas pendengar GPS saat itu juga.
- Batas wilayah berasal dari data BPS, jadi titik di Denpasar tidak pernah dihitung sebagai Badung.

## Status promo

| Status | Label | Artinya |
|---|---|---|
| `VERIFIED` | Sumber resmi | Diumumkan situs atau akun resmi di `sources.json`, dan tautan aslinya ada |
| `UNVERIFIED` | Belum terverifikasi | Dari akun lain, pengumpul promo, atau tanpa tautan |
| `EXPIRED` | Kedaluwarsa | Tanggal berakhirnya sudah lewat atau sumbernya menyatakan selesai |
| `UNAVAILABLE` | Habis | Stok atau kuotanya dinyatakan habis |

Jawaban AI tidak pernah menjadi bukti. Besaran, tanggal, dan syarat yang tidak ditulis sumber tampil sebagai "tidak disebutkan".
Promo dari katalogpromosi.com selalu "Belum terverifikasi", karena situs itu mengumpulkan promo pihak lain. Judul berita tentang promo
masuk filter Berita dan tab promonya, tanpa status promo, dan tidak pernah dikabarkan sebagai promo.
"Sumber resmi" berarti promonya benar diumumkan di sana, bukan jaminan stok masih ada.

## Menambah mall, sumber, atau wilayah tanpa rilis aplikasi

Ubah berkas di `app/src/main/assets/smartfeed/`, lalu gabungkan ke `main`. HP mengambil perubahannya paling lama sehari kemudian.

| Berkas | Isi |
|---|---|
| `malls.json` | 41 mall: alamat, asal alamat, koordinat, tautan resmi |
| `sources.json` | Akun dan RSS resmi, beserta buktinya |
| `tenants.json` | 720 tenant dari 4 mall. Perbarui dengan `tools/smartfeed/update_tenants.py` |
| `regions.json` | Nama dan kata kunci wilayah |
| `ranking.json` | Bobot peringkat |
| `boundaries.json` | Batas wilayah. Hanya ikut lewat rilis aplikasi (`tools/smartfeed/build_regions.py`) |

HP menolak katalog baru bila koordinat mall di luar wilayah yang ditulis, ada wilayah yang hilang, atau daftarnya terpotong.
Sebelum menggabungkan, jalankan:

```bash
./gradlew testDebugUnitTest --tests '*SmartCatalogTest'
```

Hanya tambahkan sumber yang mengizinkannya: RSS yang diterbitkan situsnya sendiri dan tidak dilarang `robots.txt`.

## Notifikasi

1. **Pemeriksaan berkala di HP** (sudah aktif). WorkManager memeriksa tiap jam, juga saat Newst ditutup. Android bisa menundanya
   demi baterai.
2. **Push lewat Firebase Cloud Messaging** (opsional, gratis). Hanya mempercepat nomor 1.

Aturan kirim: sesuai jenis yang dipilih, hanya sumber resmi (bawaan), di wilayah tersimpan, di luar jam tenang 22.00-07.00 WIB, paling
banyak 4 per hari, umur promo di bawah 48 jam, belum kedaluwarsa, dan belum pernah dikabarkan.

### Menyalakan push

Isi push hanya "silakan periksa". HP yang mengambil promo dan menyaringnya, jadi pengirimnya tidak tahu wilayah atau minat siapa pun.
Google tetap memegang token perangkat supaya push bisa sampai. Token itu baru dibuat setelah notifikasi promo diizinkan, dan dihapus
saat notifikasinya dimatikan.

1. Pastikan secret `GOOGLE_SERVICES_JSON` sudah ada (dipakai juga oleh Gemini).
2. Firebase Console → Project settings → Service accounts → **Generate new private key**.
3. Simpan isi berkasnya sebagai secret Actions **`FIREBASE_SERVICE_ACCOUNT`**. Jangan pernah commit berkasnya.
4. Actions → **Push cek promo** → Run workflow. Setelah itu berjalan sendiri 4 kali sehari dari branch `main`.

Uji skripnya tanpa mengirim apa pun:

```bash
python3 tools/smartfeed/push_ping.py --state seen.json --dry-run
```

Pengiriman push dari ujung ke ujung **belum pernah diuji**, karena butuh kunci Firebase dan HP sungguhan.

## Model data

| Model di PRD | Tempatnya di Newst |
|---|---|
| `users` | Tidak ada. Newst tidak punya akun |
| `user_preferences`, `user_categories`, `notification_preferences` | DataStore: `SmartFeedPrefs`, `NotificationPrefs` |
| `saved_locations` | DataStore: `SavedLocation` |
| `regions`, `malls`, `mall_tenants`, `promotion_sources` | `assets/smartfeed/*.json` + pembaruannya |
| `promotions`, `content_items`, `saved_content` | Tabel `promos` yang sudah ada (ditambah wilayah, mall, sumber, status, waktu cek) dan basis data Radar Global untuk berita |
| `promotion_verifications` | Tabel `promotion_verifications` |
| `recommendation_events` | Tabel `recommendation_events` dan `content_states` di basis data terpisah yang tidak ikut dicadangkan |
| `notification_history` | Tabel `notification_history` di basis data yang sama |

## Batasan

- Dari 41 mall, hanya 3 yang menerbitkan RSS promo: Mall of Indonesia, PIK Avenue, dan Discovery Mall Bali (yang terakhir sedang kosong).
  Mall lain bergantung pada postingan publik dan katalogpromosi.com, sehingga promonya sering berstatus "Belum terverifikasi".
- Direktori tenant baru ada untuk Mall of Indonesia, PIK Avenue, Mal Bali Galeria, dan Discovery Mall Bali.
- Alamat sebagian mall baru berasal dari OpenStreetMap. Halamannya menuliskan hal itu.
- Berita daerah dari RSS ANTARA; Google Berita hanya untuk berita promo, acara, dan AI.
- "Tandai tidak akurat" hanya tersimpan di HP itu, karena tidak ada server penerima laporan.
