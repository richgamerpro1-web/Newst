# PROMPT ANIMASI NEWSA — VERSI BERTAHAP

Cara pakai: kirim **satu bagian per pesan**. Tunggu balasan selesai, baru kirim bagian berikutnya. Jangan kirim semua sekaligus.

---

## BAGIAN 1 — Animasi yang wajib

```
Konteks: proyek Newsa. Tugas: tambahkan Animation Engine berbasis frame khusus Doctor Strange (karakter dengan lingkaran emas). Karakter lain jangan diubah.

Animasi wajib:
1. IDLE — badan bergoyang kiri-kanan + naik-turun halus; kepala/tangan/jubah ikut bila aset mendukung; tidak kaku.
2. WALKING — kaki kiri/kanan bergantian, tangan mengikuti, badan naik-turun; bisa ke kiri & kanan; kecepatan diatur; berhenti kembali ke idle dengan halus. Bukan sekadar menggeser gambar.
3. DOWNWARD — turun dari posisi atas ke bawah; pakai easing/interpolasi; jarak, kecepatan, durasi diatur; berhenti di tujuan; kembali ke idle.
4. TRANSISI HALUS — idle↔walking, idle↔downward, walking↔downward, tanpa lompatan posisi.

Semua gerakan memakai frame animasi nyata, bukan gambar statis yang digeser.
```

---

## BAGIAN 2 — Arsitektur

```
Node.js = penggerak utama Animation Engine. Renderer = browser JavaScript + Canvas, tampil di Google AI Studio Preview.

Komponen wajib:
- AnimationEngine — koordinator seluruh animasi
- FrameController — urutan frame, FPS, timing, durasi
- SpriteProcessor — baca aset, crop, olah frame
- StateManager — state idle/walking/downward
- DirectionController — arah hadap/gerak
- MovementController — posisi, jarak, kecepatan
- TransitionController — transisi antar-animasi
- Renderer — render real-time

Integrasikan ke kode Newsa yang ada. Jangan buat proyek terpisah atau merombak struktur.
```

---

## BAGIAN 3 — Aset & tampilan

```
Aset sumber satu-satunya: dbxae9c-fafb1ccc-7978-49a0-a555-ceb19548aff8.png (362x294, RGBA). Jangan ubah, timpa, atau menambah karakter.

- Isi aset: kumpulan karakter; Doctor Strange ada di tengah dengan lingkaran emas. Crop area Dr Strange dulu; karakter lain jangan disentuh.
- Jangan ubah desain, warna, atau bentuk karakter. Jangan mengarang frame baru; frame dibuat dari transformasi aset sumber (bob, sway, lean, hem swing, squash).
- Simpan frame hasil di folder khusus: animation-engine/frames/dr-strange/<animasi>/ + manifest.json.
- Pertahankan 100% tampilan aplikasi: background, layout, warna, ukuran/posisi elemen, fitur yang sudah jalan. Jangan jadikan game atau desain baru.
```

---

## BAGIAN 4 — Performa, uji, tahapan

```
PERFORMA: hemat RAM, tanpa dependensi tak perlu, stabil di Android RAM kecil, tanpa memory leak/proses berulang.

UJI di Google AI Studio Preview:
1 idle, 2 jalan kiri, 3 jalan kanan, 4 turun, 5 berhenti di tujuan, 6 idle→walking, 7 walking→idle, 8 idle→downward, 9 downward→idle, 10 FPS & RAM stabil.

TAHAPAN:
1 periksa struktur proyek & teknologi; 2 periksa aset; 3 tentukan area Dr Strange; 4 rancang engine; 5 implementasi semua controller; 6 hubungkan renderer; 7 tampilkan animasi bergerak; 8 uji & perbaiki error.

Implementasi nyata. Bukan rancangan, gambar statis, atau simulasi.
```

---

## BAGIAN 5 — Eksekusi di repo

```
Eksekusi langsung di repo Newsa (lokal: /data/user/0/ai.antigem/files/home/projects/Newsa). Edit file di repo, bukan hanya menjelaskan.

1. Cek folder animation-engine yang sudah ada. Perbaiki/ganti bila masih memakai seluruh gambar gabungan; engine hanya boleh memproses crop Doctor Strange.
2. Buat pipeline Node.js zero-dependency: build-frames.mjs (generate frame idle/walk/downward + manifest) dan build-preview.mjs (preview HTML Canvas).
3. Jalankan build, buktikan frame ter-generate, dan tampilkan preview yang benar-benar bergerak.
4. Jangan ubah karakter lain dan jangan ubah tampilan aplikasi.
5. Selesai: tunjukkan hasil preview + daftar file yang dibuat/diubah.
```
