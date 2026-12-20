# Rekomendasi repo GitHub untuk memperbagus Newst

Dicari 20 Desember 2026 lewat GitHub Search (bintang, lisensi, dan tanggal update di bawah adalah data saat itu).
Semua yang dipilih **gratis & open source**, tanpa layanan berbayar. Belum ada yang ditambahkan sebagai dependensi:
setiap library baru menambah ukuran APK, jadi pilih yang memang dipakai.

Yang **sudah dibuat sendiri** di Newst (kode orisinal, tanpa dependensi baru):
`ui/swipe/PromoSwipeDeck.kt` (Mode Swipe 3D), `ui/intro/NewstIntro.kt` (intro pembuka),
`ui/motion/AiFx.kt`, `ui/animation/liquid/` (liquid swipe).

## Animasi & efek visual

| Repo | ★ | Lisensi | Kegunaan di Newst |
|---|---|---|---|
| [airbnb/lottie-android](https://github.com/airbnb/lottie-android) | 35.809 | Apache-2.0 | Animasi After Effects (JSON) untuk intro, status "menunggu AI gratis", empty state. Butuh file animasi berlisensi bebas. |
| [chrisbanes/haze](https://github.com/chrisbanes/haze) | 2.759 | Apache-2.0 | Blur latar belakang sungguhan untuk header kaca & lembar chatbot (melengkapi efek Glasmio). |
| [skydoves/Cloudy](https://github.com/skydoves/Cloudy) | 1.307 | Apache-2.0 | Blur + efek liquid glass, termasuk untuk Android lama. |
| [skydoves/Orbital](https://github.com/skydoves/Orbital) | 1.204 | Apache-2.0 | Transisi elemen bersama (kartu promo → detail) yang mulus. |
| [DanielMartinus/Konfetti](https://github.com/DanielMartinus/Konfetti) | 3.393 | ISC | Konfeti saat promo disimpan / klaim berhasil. |
| [PiotrPrus/ParticleEmitter](https://github.com/PiotrPrus/ParticleEmitter) | 106 | (tanpa lisensi terdeteksi) | Partikel berbasis fisika; inspirasi saja, kode jangan disalin. |
| [wajahatkarim3/Flippable](https://github.com/wajahatkarim3/Flippable) | 513 | Apache-2.0 | Kartu dibalik 3D (depan: promo, belakang: syarat klaim). |
| [valentinilk/compose-shimmer](https://github.com/valentinilk/compose-shimmer) | 1.086 | Apache-2.0 | Shimmer loading yang rapi untuk kartu feed. |
| [skydoves/compose-animations](https://github.com/skydoves/compose-animations) | 318 | Apache-2.0 | Kumpulan contoh animasi Compose (referensi). |
| [davideC00/CardStack](https://github.com/davideC00/CardStack) | 52 | (tanpa lisensi) | Referensi tumpukan kartu gaya Tinder. **Jangan salin kode** — tidak berlisensi. |

## Gambar, 3D, dan contoh resmi

| Repo | ★ | Lisensi | Kegunaan |
|---|---|---|---|
| [skydoves/landscapist](https://github.com/skydoves/landscapist) | 2.588 | Apache-2.0 | Pemuat gambar dengan placeholder shimmer/palette untuk foto promo. |
| [sceneview/sceneview](https://github.com/sceneview/sceneview) | 1.404 | Apache-2.0 | 3D & AR deklaratif di Compose (mis. denah mall 3D). Berat — pertimbangkan ukuran APK. |
| [android/compose-samples](https://github.com/android/compose-samples) | 23.614 | Apache-2.0 | Contoh resmi Google: animasi, tema, arsitektur. |
| [google/accompanist](https://github.com/google/accompanist) | 7.866 | Apache-2.0 | Utilitas Compose (izin, adaptif). |

## AI & riset (tanpa biaya)

| Repo | Lisensi | Status di Newst |
|---|---|---|
| [mvanhorn/last30days-skill](https://github.com/mvanhorn/last30days-skill) | MIT | **Sudah ditambahkan** di `.claude/skills/last30days` (hanya sumber gratis tanpa kunci). Di aplikasi: tombol "📰 Ringkasan 30 Hari" di chatbot. |

## Catatan lisensi

- Apache-2.0 / MIT / ISC: boleh dipakai di APK; cantumkan di `THIRD_PARTY_NOTICES.md`.
- Repo tanpa lisensi: hanya untuk inspirasi, kodenya tidak boleh disalin.
- Sebelum menambah dependensi, cek ulang lisensi & aktivitas repo (data di atas bisa berubah).
