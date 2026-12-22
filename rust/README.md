# Rust di MallHunt AI (Newst)

Logika inti aplikasi Android dipindah ke Rust tanpa mengubah tampilan atau perilaku.

| Crate | Isi |
|---|---|
| `newst-core/` | Logika murni tanpa dependensi: pembaca tanggal promo, deteksi stok habis, signature & token dedup, pengelompokan berita Radar Global, filter makanan Mode Swipe, kalender WIB. |
| `newst-jni/` | Jembatan JNI → menghasilkan `libnewst.so` yang dipanggil Kotlin (`id.hpdealfinder.core.NewstCore`). |

## Cara kerja di aplikasi

- CI GitHub membangun `libnewst.so` untuk `arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86` ke `app/src/main/jniLibs/` lalu mengemasnya di APK.
- Kotlin memanggil versi Rust bila library termuat. Jika tidak ada (mis. pratinjau **Google AI Studio**, yang tidak membangun Rust) atau terjadi error, versi Kotlin yang identik dipakai otomatis. Tampilan dan fitur tetap sama di semua lingkungan.
- `RustParityTest` membandingkan Rust vs Kotlin pada puluhan ribu input (kasus nyata + acak). CI gagal jika ada satu pun hasil berbeda.

## Fungsi yang sudah di Rust

| Kotlin (fasad) | Rust |
|---|---|
| `PromoDateParser.extractEndDateIso / normalizeToIso / daysUntil / isPast` | `dates.rs` |
| `MallHuntConstants.looksSoldOutOrEnded` | `text.rs` |
| `TextCore.dedupSignature` (dipakai `FreeAiRouter`) | `text.rs` |
| `TextCore.normalizeTokens` | `text.rs` |
| `EventMatcher` (mencari peristiwa yang sama saat sinkronisasi Radar Global) | `events.rs` |
| `EventClusterer.signature`, `looksIndonesian` | `events.rs` |
| `SwipeDeckMath.isFoodPromo` | `promos.rs` |
| `ThreadsScraperService.deduplicatePosts` (pembuangan repost) | `promos.rs` |

`EventMatcher` memegang data di memori Rust, jadi wajib ditutup (`use { }`) dan hanya dipakai satu thread pada satu waktu.

`unicode_tables.rs` dibuat otomatis: `python3 tools/gen_unicode.py > src/unicode_tables.rs`.

## Kapan pakai Rust

Rust cocok untuk hitungan berat yang berulang (membandingkan ribuan teks). Gambar, scroll, dan animasi Compose
berjalan di Android sendiri, jadi memindahkannya ke Rust tidak mungkin atau tidak membuatnya lebih cepat. Fungsi
kecil yang dipanggil sekali-sekali juga lebih baik tetap di Kotlin karena setiap panggilan JNI menyalin teksnya.

## Build lokal

```bash
cd rust/newst-core && cargo test
cd ../newst-jni && cargo build --release            # library host untuk unit test JVM
cargo install cargo-ndk
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -t x86 --output-dir ../../app/src/main/jniLibs build --release
NEWST_REQUIRE_RUST=true gradle testDebugUnitTest    # wajibkan uji kesetaraan Rust vs Kotlin
```
