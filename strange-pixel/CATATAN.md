# CATATAN — strange-pixel (lanjutan pekerjaan)

## Permintaan user
- Animasi pixel HD dari sprite sheet milik user (src/1.jpg–5.jpg). JANGAN ubah aset model; frame dipakai apa adanya.
- Hanya 3 adegan, hasil dipisah per klip + 1 film gabungan:
  1. 01_portal_strange_muncul.mp4 — portal terbuka, karakter keluar, lalu melayang
  2. 02_jalan.mp4 — jalan di kuil malam, lalu jembatan bersalju
  3. 03_spheres.mp4 — spheres/mandala emas
  4. 00_film_lengkap.mp4 — gabungan (portal → jalan → spheres)
- Format: 1920x1080, 60 fps, tanpa audio, crf 16, preset fast.

## Struktur
- scripts/extract.py — potong sheet ke frames/s1..s4 (sudah dijalankan)
- scripts/motion2.py — registrasi sub-pixel (frames/*/reg.json)
- scripts/engine.py, scenes.py — renderer + latar prosedural
- scripts/render.py — klip: `python3 render.py portal|walk|spheres [--f0 N --f1 M] [--png 10,20] [--info]`
- scripts/driver.py — render per segmen 120 frame ke out/seg/, otomatis ulang kalau gagal, lalu gabung tanpa re-encode.
  `python3 scripts/driver.py` (semua + film) atau `python3 scripts/driver.py walk spheres`.

## Status (14 Des 2026)
- SELESAI: out/01_portal_strange_muncul.mp4 (852 frame)
- out/seg/: walk_0000–0360 selesai; sisa walk 480–743 dan semua spheres (937 frame).

## TODO
1. Selesaikan render walk + spheres.
2. Perbaikan melayang (permintaan user): di clip_portal bagian levitasi (t >= T_CUT), badan harus BENAR-BENAR terangkat:
   lift naik halus ~40–60 px world + bob pelan, bayangan tetap di tanah tapi mengecil/pudar, debu/partikel emas saat lepas landas,
   kamera ikut naik sedikit. Lalu hapus out/seg/portal_0360..0840 + out/01_*.mp4 dan render ulang.
3. Jalankan driver penuh untuk membuat 00_film_lengkap.mp4, cek dengan ffprobe.

## Catatan teknis
- Simulasi partikel deterministik & jalan tiap frame, jadi segmen bisa mulai dari frame mana saja.
- Di HP (Android) ffmpeg sering di-kill (rc=-9) saat RAM penuh; di cloud tidak masalah.
