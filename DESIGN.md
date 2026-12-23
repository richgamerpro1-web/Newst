---
version: "DESIGN.md Pro"
name: MallHunt AI Design System
inspiredBy:
  - "VoltAgent/awesome-design-md (threads, mydealz, apple)"
  - "NEORUAA/Glasmio (iOS 26/27 Liquid Glass)"
---

# MallHunt AI — DESIGN.md

MallHunt AI merges three design languages from `awesome-design-md` with **Glasmio's Liquid Glass** rendering architecture:

1. **Threads (`design-md/threads/DESIGN.md`)**:
   - Content-first monochrome stage (`#FFFFFF` light / `#101010` dark) with a centered max-640dp feed column, 38dp circular avatars, vertical reply spines, and `0.6dp` hairline dividers (`#D9D9D9` / `#2D2D2D`).
   - Signature **Trending Yellow Highlight (`#FAEA4E` with `#002A06` ink)** for fresh `<30m` & trending deal markers, **Verified Blue (`#0095F6`)**, and **Notification Red (`#FF0034`)**.

2. **MyDealz (`design-md/mydealz/DESIGN.md`)**:
   - Deal-community **Temperature Indicator** on every card:
     - `HOT` (`#CE1736` on `#FEE2E2` / dark `#3E0F14`)
     - `HANGAT` (`#FB6001` on `#FFF1E6` / dark `#3B1E06`)
     - `SEGAR` (`#197E25` on `#DEFDE4` / dark `#0D2E20`)
     - `DINGIN` (`#034EB1` on `#EAF3FF` / dark `#10243E`)
   - High-clarity green benefit callout pills (`#DEFDE4` / `#197E25`).

3. **Apple & Glasmio (`design-md/apple/DESIGN.md` + `NEORUAA/Glasmio`)**:
   - **Live Backdrop Recording & Optical Glass Surfaces**: Floating glass top header, glass search capsule, glass segmented sort control, and a floating **Liquid Glass Bottom Tab Bar** with an elastic draggable lens indicator (`64dp` bar height, continuous corner curves, specular rim highlights, Clear-to-Tinted diffusion slider, API 31+ `RenderEffect` blur, API 33+ AGSL refraction shader).
   - **Grouped iOS Preference Rows** (`#F2F2F7` / `#000000` grouped background with `#FFFFFF` / `#1C1C1E` elevated cards), `63x28dp` spring capsule `GlasmioSwitch` (`#34C759` / `#30D158`), and accessible `Reduce Transparency` fallback.

## Pembaruan visual (Des 2026) — berlaku bila berbeda dengan bagian di atas

- **Panggung**: `#F3F4F9` (terang) / `#0A0B12` (gelap), kartu `#FFFFFF` / `#151823` radius 28dp. Warna aksi: koral `#D9382A` / `#FF6B57`.
- **Warna kategori** (`ui/discover/CategoryStyle.kt`) dipakai header, tab aktif, tiket, dan spotlight. Kedua ujung gradien wajib
  kontras >= 4,5:1 terhadap teks putih (dijaga `DiscoverTest`).
- **Tiket benefit** (`DealTicket`) adalah elemen khas: kiri = yang didapat, sobekan = sisa hari. Tanpa tanggal valid, tanpa sobekan.
- **Puncak feed**: pintasan fitur + korsel "Paling panas" (minimal 3 promo yang masih bisa diambil).
- **Urutan & filter** ada di balik tombol di samping pencarian; lencana menunjukkan jumlah filter aktif.
- **Tab Makan** berisi promo makanan/minuman saja. **Tab AI** punya dua pilihan: News AI dan Referral Claude; hanya link resmi
  `claude.ai/referral/KODE` yang ditampilkan, dan syarat guest pass selalu terlihat. Jangan menulis kode "pasti aktif" atau "gratis murni".
- **Efek pixel** (`PixelFx`) tampil langsung di latar aplikasi, tanpa kotak gelap (di tema terang pendarannya disaring), dan semua
  gerak menghormati "Hapus animasi".
- **Layar baca** (`ui/reader/ArticleReader.kt`): artikel dibuka sebagai tumpukan kartu 3D. Geser kiri = berikutnya, kanan = sebelumnya.
  Urutan dikunci saat dibuka. Feed di belakang beku, tidak digambar, dan animasinya berhenti (`LocalAmbientPaused`);
  posisinya baru pindah ke artikel terakhir saat pengguna kembali. Layar penuh lain yang menutup feed harus mengikuti pola ini.
- **Foto** (`ui/components/PhotoZoomViewer.kt`): ketuk foto di artikel untuk layar penuh; cubit / ketuk dua kali untuk memperbesar.
  Memakai jendela sendiri supaya tidak bentrok dengan geser kartu.
- **Kalender promo** (`ui/calendar/`): titik merah = berakhir, hijau = mulai. Tanggal mulai yang sama dengan tanggal posting
  tidak ditampilkan, karena itu isian otomatis dan bukan jadwal promo.
- **Musik** (`ui/music/`): selalu gelap; latarnya diambil dari warna sampul yang dikaburkan dan digelapkan sampai teks abu-abu tetap
  terbaca >= 4,5:1 (dijaga `MusicUiMathTest`). Visualizer membaca suara asli. Nilai yang berubah tiap frame hanya boleh dibaca saat
  menggambar, dan tidak ada animasi yang berjalan saat lagunya dijeda atau layarnya tertutup.
- **Alat** (`ui/tools/`): hasil selalu di atas dalam bentuk tiket, masukan di bawahnya. Roda dan kartu gosok digambar sendiri; warna roda
  diambil dari `ToolPalette` yang cukup gelap untuk teks putih. Kartu gosok wajib menyebut bahwa ini promo acak, bukan undian.
