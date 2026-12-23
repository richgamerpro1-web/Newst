# Newst / MallHunt AI — catatan untuk agen AI

## Aturan final: AI cloud GRATIS saja

- Tidak ada pembayaran otomatis, upgrade otomatis, request berbayar, atau fallback ke layanan berbayar.
- Jika tidak ada penyedia gratis yang siap, AI menunggu / Offline Degraded Mode — jangan menambah jalur berbayar.
- Semua penyedia AI cloud wajib lewat `FreeTierValidator` (`app/src/main/java/id/hpdealfinder/data/ai/FreeAiRecovery.kt`);
  harga tidak diketahui = ditolak. Detail: `docs/AUDIT_BIAYA.md`.
- Jangan klaim sistem bebas biaya sebelum jalur request dan konfigurasi billing diaudit ulang.

## Skill

- `.claude/skills/last30days` (MIT, dari `mvanhorn/last30days-skill`): riset 30 hari terakhir.
  Pakai hanya sumber gratis tanpa kunci; jangan menyimpan API key berbayar. Lihat `.claude/skills/last30days/NEWST.md`.

- `.claude/skills/gambar-pixel` (buatan sendiri, gratis & offline): gambar/animasi pixel art, jalan kiri-kanan, mendarat,
  kain/rambut, rapikan spritesheet. Baca dulu `SKILL.md`-nya sebelum bikin alat baru.

## Build & tes

- `./gradlew testDebugUnitTest` (UI screenshot: `UI_SHOTS=true`), `./gradlew assembleDebug`.
- Uji kelancaran di HP dengan `./gradlew assembleCepat` (tidak debuggable); APK debug selalu lebih lambat.
- Tes aturan gratis: `FreeAiPolicyTest`, `FreeAiRecoveryTest`.
