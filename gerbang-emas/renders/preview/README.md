# Pratinjau

Yang ada di repo hanya `storyboard.png`. Video dan GIF pratinjau tidak di-commit karena besar (±90 MB) dan bisa dibuat ulang dari frame.

Video portal (dijalankan dari folder `gerbang-emas/`, hasil 1086×882, 1080 frame, 30 fps):

```bash
ffmpeg -framerate 30 -i animation/portal/belakang/%04d.png -framerate 30 -i animation/portal/depan/%04d.png -filter_complex "color=c=0x0b0f1a:s=362x294:r=30[bg];[bg][0:v]overlay=shortest=1:format=auto[a];[a][1:v]overlay=format=auto,scale=iw*3:ih*3:flags=neighbor,format=yuv420p" -c:v libx264 -crf 17 -movflags +faststart renders/preview/portal_gelap.mp4
```

Untuk latar terang, ganti `c=0x0b0f1a` dengan `c=white` dan nama keluarannya dengan `portal_terang.mp4`.

`animatic.mp4` dan `animatic.gif` (hero berupa kotak berlabel) sudah dikirim lewat chat. Skrip pembuatnya tidak ada di repo.
