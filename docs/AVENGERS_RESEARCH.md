# Riset Referensi Sprite, Animasi & Efek — Avengers Pixel Art untuk Newsa

Dibuat: 10 Desember 2026, 06:27 WIB
Untuk: Fable (sesi “Pemeriksaan animasi pixel art Newsa”)
Sumber klon: `~/avengers-refs/` · Metadata: `~/refs-meta.json` · README: `~/avengers-refs/_readmes/`

---

## 0. Ringkasan eksekutif

Dari 17 repo yang diminta, **4 temuan yang layak langsung dipakai**:

| Prioritas | Sumber | Kenapa |
|---|---|---|
| **P0** | **pixelfx** (MIT) | 244 efek pixel-art berupa kode + bisa **diekspor jadi sprite sheet**. Sudah diuji di Termux: `arcane/portal` → 72 frame, 152×116, 30 fps, JSON format Aseprite. Punya `spawn/disintegrate` (mirip Thanos snap), `arcane/time-stop`, `lightning/*`, `arcane/arcane-beam`, `impacts/shield-block`. |
| **P0** | **Agent Skill PixelForge** (MIT) | Generator karakter & VFX **pure Python**, jalan di Termux. Sudah diuji: `character_gen.py` menghasilkan sheet 64×64 (4×4) dengan QA `pass`; `vfx_gen.py --type portal` menghasilkan sheet 32×32 8 frame. 16 palet, 8 aksi, 12 VFX termasuk `portal`. |
| **P1** | **SpriteView-KMP** (Apache-2.0) | Player sprite sheet untuk Compose; koordinat Maven `com.stevdza-san:sprite:1.1.0`. Cocok sebagai referensi API loader/player. |
| **P1** | **AI Pixel-Snapped Game Sprites** (MIT) | Metodologi konsistensi frame: sel runtime 256×256, **foot baseline terkunci**, 6 aksi (idle/walk/attack/hurt/jump/death), prompt pipeline. Bukan kode runtime. |

**Yang harus dihindari untuk dipublikasikan:** aset/audio Marvel dari `avengers-doomsday` (repo **tanpa lisensi**), `spritekiln` (GPL-3.0), dan `pixel-vfx-codex` (lisensi `NOASSERTION`). Untuk rilis publik, pakai karakter **homage original**, bukan nama/desain Marvel.

---

## 1. Status verifikasi 17 repo

Legenda: **Clone** = repo berhasil di-clone & isinya diperiksa; **README** = hanya README/katalog yang diperiksa (repo besar/gagal clone, tidak kritis).

| # | Repo | ★ | Bahasa | Lisensi | Verifikasi | Nilai untuk Newsa |
|---|---|---|---|---|---|---|
| 1 | Ragar23/avengers-doomsday | 0 | JS | **Tanpa lisensi** | Clone | Referensi struktur game + koreografi efek; **jangan salin aset** |
| 2 | chongdashu/ai-pixel-snapped-game-sprites | 98 | — | MIT | Clone | Metodologi sprite konsisten + spritesheet contoh |
| 3 | Aelof3/sprite-sheet-generator | 4 | JS | **Tanpa lisensi** | Clone | Referensi arsitektur generator sheet (Node+Ollama+SD); tidak untuk dipakai langsung |
| 4 | 0x0funky/agent-sprite-forge | 6685 | Python | MIT | README | Skill agent `generate2dsprite`, `video2dsprite`, `generate2dmap`, `generate2dmedia`, `codeart2d`; butuh model gambar eksternal |
| 5 | ervareza/agent-skill-pixel-art (PixelForge) | 25 | Python | MIT | **Clone + diuji** | Generator karakter/VFX on-device; paling actionable |
| 6 | patch-gg/pixelfx | 12058 | JS | MIT | **Clone + diuji** | 244 efek + ekspor sprite sheet; sumber efek utama |
| 7 | skulitom/Pixelbolt | 172 | JS | MIT | README | 66 efek/editor + skill; alternatif pixelfx |
| 8 | stevdza-san/SpriteView-KMP | 59 | Kotlin | Apache-2.0 | **Clone** | Player sprite sheet Compose Multiplatform |
| 9 | bitzgroup/SpriteKit | 0 | Kotlin | MIT | Clone | Scene graph + particle + physics + Compose wrapper (baru, 0★ — uji dulu) |
| 10 | JatCool/AI-Sprite-Animation | 12 | C# | MIT | Clone | Metodologi rig-generation di Unity; tidak bisa dipakai langsung di Android |
| 11 | JimboPicton/sprite-pose-agent | 0 | JS | **Tanpa lisensi** | Clone | Web pose planner; referensi UI/alur saja |
| 12 | taotao7/FrameBaker | 222 | TS | MIT | Clone | Editor frame-by-frame (Bun); untuk produksi aset manual |
| 13 | R3mmurd/PixelWright | 2 | C++ | MIT | Clone | Editor desktop layer/timeline/bone; bukan runtime Android |
| 14 | brunocpf/spritekiln | 60 | Python | **GPL-3.0** | README | ComfyUI nodes; butuh desktop GPU (diuji di M5 Pro); jangan di-embed |
| 15 | jeffstudio-dev/Jeff-FX-forge | 119 | JS | MIT | README | 33 efek battle + ekspor sheet; alternatif efek |
| 16 | 888wing/pixel-vfx-codex | 180 | JS | **NOASSERTION** | README | 138 VFX; referensi visual sampai lisensi jelas |
| 17 | kiforsbe/pixelartist | 0 | JS | **Tanpa lisensi** | Gagal clone | Editor browser; referensi saja |

---

## 2. Peta adegan Avengers → sumber efek yang cocok

| Adegan | Efek pixelfx (ID) | Ukuran / fps | Catatan implementasi |
|---|---|---|---|
| **Doctor Strange — portal** | `arcane/portal` (loop 2.4 s) | 152×116 | Sudah diekspor: 72 frame, 30 fps. Tambah `spawn/spawn-portal` untuk versi muncul dari lantai; `arcane/magic-circle-cast` untuk rune di tanah. |
| **Doctor Strange — magic circle** | `arcane/magic-circle-cast`, `arcane/rune-circle` | 200×220 / 136×100 | Layer additive; skala integer 2×/3× agar pixel tetap tajam. |
| **Time Stone / manipulasi waktu** | `arcane/time-stop` | 196×136 | Jam + efek melambat. Recolor palette ke hijau (`#7dffb0`). Kombinasikan dengan `lightning/charge-up`. |
| **Iron Man — beam/blast** | `arcane/arcane-beam`, `lightning/charge-up` | 264×100 / 272×184 | Beam loop 1.2 s; beri glow additive + impact ring dari `impacts/*`. |
| **Thanos snap — dust** | `spawn/disintegrate` | 176×100 | Paling dekat: outline berkedip → flash putih → piksel tubuh terlepas tertiup angin. Opsi `wind` di meta. Alternatif: `spawn/dissolve-burn`, `transitions/pixel-dissolve`. |
| **Thor — lightning** | `lightning/chain-lightning`, `lightning/thunderclap`, `lightning/lightning-strike` | 248×104 / 288×156 / 240×264 | Petir bercabang; `lightning-strike` punya sigil di tanah. |
| **Captain America — shield** | `impacts/shield-block` | 148×104 | Setengah kubah energi; tint biru/merah. `avengers-doomsday/src/shield.js` untuk fisika lempar/tangkap. |
| **Transisi dimensi** | `transitions/iris`, `transitions/star-iris`, `arcane/blink-in`, `arcane/blink-out` | 320×180 / 136×96 | Untuk cut-scene masuk/keluar portal. |
| **Ledakan/impact umum** | `explosions/big-explosion`, `impacts/ground-slam`, `fire/fireball` | 360×300 / 288×208 / 136×56 | Sheet besar; pertimbangkan downscale 0.5× saat runtime. |

Katalog lengkap: `~/avengers-refs/pixelfx/docs/CATALOG.md` (bagian `arcane`, `spawn & death`, `lightning`, `impacts`, `transitions`).

---

## 3. Bukti uji di perangkat (bukan asumsi README)

### 3.1 PixelForge (pure Python, Termux)
```bash
python3 skills/pixel-art/scripts/pixel_studio.py info
# -> 16 palet, 9 archetype, 8 aksi, 12 VFX (termasuk portal), 11 terrain, 10 item

python3 skills/pixel-art/scripts/character_gen.py \
  --archetype hero --size 16 --dirs 2 --actions idle,attack \
  --frames 4 --fps 8 --output-dir .../pftest --name testhero --format simple --json
# -> testhero_sheet.png 64×64 (4×4), testhero_sheet.json, qa_frame1: "pass"

python3 skills/pixel-art/scripts/vfx_gen.py \
  --type portal --size 32 --frames 8 --fps 12 --output .../pfvfx/portal.png --json
# -> portal.png 32×32 (8 kolom × 1 baris) + portal.json
```

### 3.2 pixelfx (Node, tanpa dependensi npm)
```bash
node tools/render.mjs <efek> --sheet
# contoh: node tools/render.mjs arcane/portal --sheet
```

**Lima efek inti sudah diekspor nyata di Termux** (bukan asumsi README), semuanya 30 fps + JSON format Aseprite:

| Efek | Sheet | Frame |
|---|---|---|
| `arcane/portal` | 1216×1044 | 72 |
| `spawn/disintegrate` (Thanos snap) | 1408×1300 | 103 |
| `arcane/arcane-beam` (Iron Man beam) | 1056×900 | 36 |
| `lightning/chain-lightning` (Thor) | 1240×1144 | 55 |
| `impacts/shield-block` (Captain America) | 740×728 | 34 |

Catatan ukuran: `disintegrate` 1408×1300 masih aman untuk tekstur Android (batas umum 4096). Jika dipakai bersamaan, pertimbangkan atlas terpisah per efek — jangan gabung semua jadi satu tekstur.

Contoh hasil uji disalin ke: `~/Newsa/docs/avengers-research/samples/` (folder `character/`, `vfx-portal/`, `pixelfx-portal/`, `pixelfx-disintegrate/`, `pixelfx-arcane-beam/`, `pixelfx-chain-lightning/`, `pixelfx-shield-block/`).

---

## 4. Rekomendasi arsitektur untuk Newsa

### 4.1 Jangan ganti engine yang ada
Audit Fable menyebut Newsa sudah punya `pixelengine` dan `pixelworlds` (dua engine). Rekomendasi: **pertahankan engine yang sudah ada**, tambahkan lapisan data-driven untuk aset Avengers. SpriteView-KMP dipakai sebagai **referensi API** (`SpriteSheet`, `SpriteSpec`, frame timing), bukan dependency wajib.

### 4.2 Format aset yang disarankan
Satu karakter = satu folder:

```
assets/avengers/<karakter>/
  sheet.png          # grid baris = aksi, kolom = frame
  manifest.json      # metadata di bawah
  fx/<efek>.png      # sheet efek (hasil ekspor pixelfx)
  fx/<efek>.json     # Aseprite JSON
```

`manifest.json` minimal:
```json
{
  "cell": { "w": 64, "h": 64 },
  "pivot": { "x": 32, "y": 60 },
  "footBaseline": 60,
  "actions": {
    "idle":   { "row": 0, "frames": 8,  "fps": 8,  "loop": true },
    "walk":   { "row": 1, "frames": 8,  "fps": 12, "loop": true },
    "run":    { "row": 2, "frames": 8,  "fps": 16, "loop": true },
    "attack": { "row": 3, "frames": 6,  "fps": 14, "loop": false },
    "hurt":   { "row": 4, "frames": 4,  "fps": 12, "loop": false },
    "jump":   { "row": 5, "frames": 6,  "fps": 12, "loop": false },
    "death":  { "row": 6, "frames": 8,  "fps": 10, "loop": false }
  }
}
```
Kunci `footBaseline` + `pivot` mencegah sliding/ bobbing — pelajaran utama dari `ai-pixel-snapped`.

### 4.3 Efek: dua jalur
1. **Signature FX (disarankan)** — ekspor pixelfx jadi sheet, mainkan sebagai animated sprite + blend additive. Deterministik, murah di Android, tidak perlu port kode JS.
2. **Ambient particles** — port ringan `Particles/Palette/Rng` dari `pixelfx/src/core/sim.js` (MIT) ke Kotlin untuk asap/embers debu yang mengikuti kamera.

### 4.4 Pipeline produksi aset (on-device)
1. Generate base character:
   ```bash
   python3 ~/avengers-refs/agent-skill-pixel-art/skills/pixel-art/scripts/character_gen.py \
     --archetype hero --size 32 --dirs 4 \
     --actions idle,walk,run,jump,attack,hurt,die \
     --frames 8 --fps 12 --palette endesga-32 \
     --output-dir ~/Newsa/app/src/main/assets/avengers/hero --name hero --format simple
   ```
2. Rapikan pose/frame dengan prompt `ai-pixel-snapped` (256 cell, foot baseline) bila perlu.
3. Ekspor efek:
   ```bash
   cd ~/avengers-refs/pixelfx
   node tools/render.mjs arcane/portal --sheet
   node tools/render.mjs spawn/disintegrate --sheet
   node tools/render.mjs lightning/chain-lightning --sheet
   node tools/render.mjs impacts/shield-block --sheet
   ```
4. Packing atlas + audit: `atlas_pack.py`, `batch_audit.py` (PixelForge).
5. Uji performa: 1 sheet 64×64 × 8 frame = 64×512 px; 7 aksi ≈ 64×3584 px — aman untuk tekstur Android (maks 4096).

---

## 5. Lisensi & risiko

| Status | Repo | Aturan pakai |
|---|---|---|
| MIT | pixelfx, PixelForge, ai-pixel-snapped, agent-sprite-forge, Jeff-FX-forge, SpriteKit, FrameBaker, PixelWright | Boleh dipakai/ dimodifikasi; sertakan atribusi lisensi |
| Apache-2.0 | SpriteView-KMP | Boleh; sertakan NOTICE |
| GPL-3.0 | spritekiln | Jangan di-embed ke aplikasi tertutup |
| NOASSERTION | pixel-vfx-codex | Referensi visual saja sampai lisensi jelas |
| Tanpa lisensi | avengers-doomsday, sprite-sheet-generator, sprite-pose-agent, pixelartist | **Jangan salin kode/aset**; hanya pelajari pola |

Catatan IP: nama, desain, suara, dan aset Marvel berhak cipta. `avengers-doomsday` memuat audio/karakter Marvel — jangan dimasukkan ke APK publik. Untuk demo/portofolio, gunakan karakter homage original (“Sorcerer”, “Armored Avenger”, “Thunder God”, “Stone Wielder”).

---

## 6. Catatan pemakaian REA

REA MCP lebih tepat untuk membedah **artefak biner/APK/halaman**, bukan repo sumber. Pada riset ini, repo diperiksa dengan `git clone` + inspeksi source/katalog (lebih akurat). Setelah Fable membuat APK demo, REA bisa dipakai untuk:
- memverifikasi aset yang benar-benar terpaket (jumlah frame, ukuran tekstur, sheet yang tidak terpakai),
- memeriksa halaman demo efek (DOM/JS) bila perlu.

Jangan gunakan REA untuk mengekstrak/meniru aset Marvel berlisensi.

---

## 7. Checklist untuk Fable

**P0 — fondasi**
- [ ] Tetapkan `manifest.json` + loader sheet (cell/pivot/footBaseline/actions).
- [ ] Implementasikan 8 aksi: idle, walk, run, jump, attack, cast, hurt, die.
- [ ] Impor 4 FX inti: `arcane/portal`, `spawn/disintegrate`, `arcane/arcane-beam`, `lightning/chain-lightning` (sheet + JSON).
- [ ] Pastikan render pixel-perfect (integer scale, no smoothing) dan blend additive untuk glow.

**P1 — adegan signature**
- [ ] Doctor Strange: portal + magic circle + rune (violet/cyan).
- [ ] Time Stone: `time-stop` recolored hijau + partikel orbit.
- [ ] Iron Man: charge-up → beam → impact ring (gold/cyan).
- [ ] Thanos snap: `disintegrate` dengan `wind` + dust drift + golden sparks.

**P2 — opsional**
- [ ] Particle ambient port dari `pixelfx/src/core/sim.js`.
- [ ] Evaluasi SpriteKit hanya jika butuh scene graph/particle physics; kalau tidak, cukup Canvas/engine existing.
- [ ] Ekspor seluruh library efek ke `sheets/` untuk katalog internal.

---

## 8. Lokasi file penting

- Repo referensi: `~/avengers-refs/<nama>/`
- README tersimpan: `~/avengers-refs/_readmes/`
- Metadata GitHub: `~/refs-meta.json`
- Katalog efek: `~/avengers-refs/pixelfx/docs/CATALOG.md`
- Contoh hasil uji: `~/Newsa/docs/avengers-research/samples/`
- Laporan ini: `~/Newsa/docs/AVENGERS_RESEARCH.md`
