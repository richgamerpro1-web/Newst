# intro-portal

Intro "Celah Lembayung": adegan kosong, portal dimensi muncul, lalu 13 karakter keluar satu per satu dan berakhir di posisi persis seperti PNG asli (tanpa logo A).

| Berkas | Isi |
|---|---|
| `PROMPT_INTRO_PORTAL.md` | Prompt utama (siap salin) dan lampiran teknis |
| `timeline.json` | Urutan, frame, titik keluar, posisi akhir, dan lintasan 13 karakter |
| `potongan/<karakter>/` | `badan.png`, `bayangan.png` (Spider-Man juga punya `jaring.png` dan `bayangan_jaring.png`). Piksel persis dari PNG asli; posisi (x, y) ada di `timeline.json` |
| `efek/belakang/`, `efek/depan/` | 480 frame efek portal orisinal (PNG transparan, 362×294) |
| `efek/mask_celah/` | Bentuk lubang portal per frame (untuk memotong siluet di dalam portal) |
| `storyboard.png` | 12 adegan kunci |

Urutan lapisan: `efek/belakang` → karakter (`potongan/`, sesuai `timeline.json`) → `efek/depan`.

Video dan GIF pratinjau (`pratinjau_efek_terang.mp4`, `pratinjau_efek_gelap.mp4`, `animatic.mp4`, `animatic.gif`) tidak di-commit karena besar. Pratinjau efek bisa dibuat ulang dari folder `intro-portal/` (hasil 1086×882, 480 frame, 30 fps):

```bash
ffmpeg -framerate 30 -i efek/belakang/%04d.png -framerate 30 -i efek/depan/%04d.png -filter_complex "color=c=white:s=362x294:r=30[bg];[bg][0:v]overlay=shortest=1:format=auto[a];[a][1:v]overlay=format=auto,scale=iw*3:ih*3:flags=neighbor,format=yuv420p" -c:v libx264 -crf 17 -movflags +faststart pratinjau_efek_terang.mp4
```

Untuk latar gelap, ganti `c=white` dengan `c=0x0b0f1a`. Versi portal terbaru ada di `gerbang-emas/`.
