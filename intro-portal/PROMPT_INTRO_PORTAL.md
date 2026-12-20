# PROMPT INTRO — "CELAH LEMBAYUNG"
### 13 karakter keluar dari portal dimensi, berdasarkan `dbxae9c-fafb1ccc-7978-49a0-a555-ceb19548aff8.png`

## Cara pakai
1. Lampirkan PNG asli ke alat video atau AI yang Anda pakai (Antigravity, AI Studio, Flow, dan lainnya).
2. Kirim **PROMPT UTAMA** di bawah. Isinya dalam bahasa Inggris dan tanpa angka teknis.
3. Kalau alatnya menerima aset tambahan, sertakan juga:
   - `potongan/`: ke-13 karakter beserta bayangan dan jaring Spider-Man. Pikselnya sama persis dengan PNG asli. Bila tiap potongan ditempel di posisi (x, y)-nya, hasilnya identik dengan PNG, sudah dicek piksel demi piksel.
   - `efek/belakang/` dan `efek/depan/`: efek portal orisinal, 480 frame PNG transparan.
   - `efek/mask_celah/`: bentuk lubang portal di tiap frame. Selama di dalam portal, karakter hanya boleh terlihat di area ini.
   - `timeline.json`: urutan, waktu, dan lintasan tiap karakter.
4. Untuk mesin animasi sendiri (misalnya di aplikasi), susun lapisannya dengan urutan: `efek/belakang` → karakter dari `potongan/` sesuai `timeline.json` → `efek/depan`.
5. **Lampiran teknis** di bagian paling bawah berisi angka (frame, detik, koordinat). Pakai hanya bila alatnya butuh.

> Catatan: file di `avengers-13/` warnanya sudah berbeda dari PNG asli. Untuk hasil yang persis, pakai `potongan/`.
> Logo huruf A besar tidak dipakai. Latarnya kosong.

---

## PROMPT UTAMA

```
MASTER ANIMATION PROMPT — "CELAH LEMBAYUNG" (VIOLET RIFT) INTRO
EXECUTION MODE: ANIMATE THE PROVIDED PNG ASSET (dbxae9c-fafb1ccc-7978-49a0-a555-ceb19548aff8.png).
The 13 characters in it must be used exactly as drawn.

1. ABSOLUTE REFERENCE PRESERVATION
- Keep the original canvas, aspect ratio and pixel-art look. Upscale only with nearest-neighbour; never blur, smooth or re-render the sprites.
- The 13 characters keep their exact pixels: same faces, hair, clothing, colours, outlines, weapons, shields, capes, wings, armour, and the glows and magic effects attached to them. No redraws, no new outfits, no face changes, no morphing, no duplicated or missing limbs.
- Their ground shadows, the flying characters' floor shadows and Spider-Man's two web lines (and their shadows) are part of the asset and must stay identical.
- Remove the large background "A" logo completely. The background stays empty and clean (transparent or plain). Do not replace it with a black, dark or textured background.
- Do not add any extra characters, logos, text or objects.
- In the final image every character, shadow and web line is in exactly the same position as in the PNG.

2. THE PORTAL — "CELAH LEMBAYUNG" (an original design; do not copy any portal from an existing film, series or game)
- Shape: a tall vertical almond/lens-shaped tear in space, pointed at the top and bottom, with jagged crystalline edges that flicker slightly while the overall outline stays stable. It sits in the upper middle of the canvas, horizontally centred over the group, directly above Doctor Strange's final position.
- Interior: a deep indigo-to-violet void with slowly rotating spiral bands, thin glowing lilac filaments, a darker core for depth and tiny drifting star-like specks.
- Rim: a three-tone edge (white-hot inner line, hot-pink middle line, deep-violet outer outline), a soft violet glow around it and a faint lavender light spilling onto the scene.
- Lightning: branching arcs with a white core and a deep-violet outline, crawling along the rim and jumping outward; each arc lives only a few frames and re-forms somewhere else.
- Atmosphere: lavender mist pouring from the lower tip of the rift and rolling outward along the ground line; faint drifting dust motes; pink and violet embers.

3. SEQUENCE
PHASE 0 — EMPTY: the canvas is empty except a few faint dust motes drifting slowly. No characters, no shadows, no web lines.
PHASE 1 — DISTURBANCE: a tiny point of light blinks at the portal centre. Two or three faint elliptical ripples expand from it, and the dust motes begin to spiral toward it.
PHASE 2 — CRACK: a thin jagged white-and-pink crack grows quickly upward and downward from the point, with small sparks crackling along it.
PHASE 3 — OPENING: the crack tears open sideways into the almond rift with a slight elastic overshoot. The interior swirl fades in, the rim lights up, lightning starts, mist begins to pour out and the light spill grows.
PHASE 4 — DOCTOR STRANGE EMERGES FIRST:
  - A dark violet-tinted silhouette appears deep inside the rift, visible only through the opening, and drifts closer.
  - He passes through the portal's surface like a membrane: a bright horizontal line sweeps from his head down to his feet. The part that has passed through is in full original colour; the part still inside stays tinted and clipped to the opening. Sparks spray from the line and arcs reach toward him.
  - He glides smoothly down to his exact place just below the portal, in front of it.
PHASE 5 — THE OTHER TWELVE, one after another, each starting a little before the previous one has finished (overlapping, steady rhythm):
  2. Falcon: exits from the upper part of the rift and glides in a wide arc to the upper left, arriving slightly from above.
  3. Vision: glides out to the right in a gentle arc and settles at the upper right.
  4. War Machine: glides out to the far left, arriving slightly from above.
  5. Spider-Man: springs out to the right in a swinging arc. Near the end his first web line extends from his hand to its anchor at the top edge and he swings into his hanging pose; then his second web line extends to the right edge. Both lines end exactly as in the PNG.
  6. Thor: hops out and falls in a parabolic arc to his ground spot left of centre. On landing: dust, a short bright streak along the ground and a few small arcs.
  7. Hulk: a heavy, high leap and the biggest landing: a wide dust burst, a long ground shock streak and small arcs around his feet.
  8. Captain America: hops out and falls to his ground spot left of centre.
  9. Iron Man: descends in a controlled glide and slows down just before touchdown at his ground spot right of centre.
  10. Scarlet Witch: floats out and drifts slowly down to her spot on the left; soft landing with very little dust.
  11. Black Widow: hops out and falls to her ground spot on the right.
  12. Hawkeye: hops out and falls to the far left.
  13. Black Panther: last one out; hops and falls to the far right.
  Rules for every character:
  - Silhouette inside first. Then head and shoulders cross the membrane, then the torso, then the legs. Never pop in, slide flat or teleport.
  - Travel along a smooth curved path with ease-in and ease-out. Ground characters accelerate on the way down and land with a believable impact.
  - Each ground shadow stays on the ground, follows the character's horizontal position and fades in during the last part of the descent. Floor shadows of flying characters fade in as they arrive.
  - Mist is pushed aside along their path, embers trail behind them, and arcs briefly intensify near whoever is crossing.
  - While still inside the rift, characters are behind the portal surface and behind Doctor Strange. Once out, they are in front.
PHASE 6 — ASSEMBLED: all 13 characters are in their exact places. The portal keeps glowing behind them with occasional arcs and drifting mist. Flying characters may bob by at most one pixel; ground characters stand still.
PHASE 7 — CLOSING: the rift narrows into a line and the line shrinks into a point. Mist is drawn back and embers are sucked in. Then a soft lavender flash and an expanding thin ring. Any bobbing stops.
PHASE 8 — FINAL HOLD: a clean final image of exactly the 13 characters with their shadows and web lines in their original PNG positions, on the empty background, with no portal and no logo. Hold for about two seconds.

4. FRAME-BY-FRAME MOTION REQUIREMENTS
- Every frame continues the previous one logically: no position jumps, no disappearing body parts, no duplicated limbs, no face distortion, no character morphing.
- Particles, mist, lightning and portal energy animate continuously and independently; nothing exists for a single frame only (except a lightning flicker); no frozen particles.
- No abrupt change in the portal's geometry; its edge flickers only slightly.
- Lighting stays consistent: portal light may tint characters only while they are inside or right at the rift, and characters always end in their exact original colours.

5. STRICT NEGATIVE INSTRUCTIONS
DO NOT: use the "A" logo; add a black or dark replacement background; change the canvas size or aspect ratio; redraw, restyle or recolour any character; invent new poses or outfits; use simple scaling or zooming instead of real movement; let characters appear instantly outside the portal; add random characters, text or objects; blur the pixel art; copy a portal design from any existing film or series.

6. OUTPUT
Same aspect ratio as the PNG, nearest-neighbour upscale (for example ×3), 30 fps, about 16 seconds, MP4 (plus a GIF preview).
```

---

## LAMPIRAN TEKNIS (opsional, berisi angka)

Koordinat dalam piksel kanvas asli 362×294 (sebelum diperbesar). Kecepatan 30 fps, total 480 frame (16 detik).

### Fase adegan
| Fase | Frame | Detik |
|---|---|---|
| Kosong | 0–44 | 0.00 s–1.47 s |
| Gangguan (titik cahaya, gelombang) | 45–65 | 1.50 s–2.17 s |
| Retakan tumbuh | 66–89 | 2.20 s–2.97 s |
| Celah membuka | 90–116 | 3.00 s–3.87 s |
| 13 karakter keluar | 117–344 | 3.90 s–11.47 s |
| Semua tiba, portal tetap menyala | 345–383 | 11.50 s–12.77 s |
| Celah menyempit | 384–398 | 12.80 s–13.27 s |
| Garis mengecil jadi titik | 398–410 | 13.27 s–13.67 s |
| Kilat penutup | 410 | 13.67 s |
| Gambar akhir persis (tanpa logo A) | 411–479 | 13.70 s–15.97 s |

### Portal "Celah Lembayung"
- Pusat (190, 118), tinggi maksimum 128 px, lebar maksimum 54 px. Saat terbuka penuh, lebarnya "bernapas" ±1,5 px.
- Palet: kekosongan #07020f, #140733, #2a0f5c, #4b1a92, #7a2cff, #b46bff; filamen #e2b8ff; tepi #fff3ff, #ff4fb8, #b04dff; garis luar #5a1fd0; pendar #c04dff; cahaya tumpah #8f45ff; percikan #ff2f92, #8b3dff, #c21cff, #ff7ac2; kabut #9f92c4 dan #cfc4ea; debu #a99cc4; kilat #ead9ff.

### Jadwal 13 karakter
Kolom "keluar" adalah posisi pusat badan saat menembus selaput. Kolom "rumah" adalah pusat badan di posisi akhir (sama dengan PNG).

| # | Karakter | Siluet mulai | Menembus | Menempuh | Tiba | Keluar (x, y) | Rumah (x, y) | Gerak |
|---|---|---|---|---|---|---|---|---|
| 1 | Doctor Strange | 117 (3.90 s) | 132–146 | 147–172 | 172 (5.73 s) | (190, 104) | (189.5, 160.5) | melayang turun |
| 2 | Falcon | 150 (5.00 s) | 162–173 | 174–203 | 203 (6.77 s) | (182, 86) | (115.5, 146.0) | terbang melengkung |
| 3 | Vision | 163 (5.43 s) | 175–186 | 187–216 | 216 (7.20 s) | (198, 90) | (320.5, 153.5) | terbang melengkung |
| 4 | War Machine | 176 (5.87 s) | 188–199 | 200–229 | 229 (7.63 s) | (182, 100) | (52.5, 163.5) | terbang melengkung |
| 5 | Spider-Man | 189 (6.30 s) | 201–212 | 213–242 | 242 (8.07 s) | (198, 78) | (260.0, 169.5) | berayun |
| 6 | Thor | 202 (6.73 s) | 214–225 | 226–251 | 251 (8.37 s) | (184, 96) | (167.0, 216.5) | melompat lalu jatuh |
| 7 | Hulk | 215 (7.17 s) | 227–238 | 239–266 | 266 (8.87 s) | (196, 92) | (211.5, 212.0) | lompatan berat |
| 8 | Captain America | 228 (7.60 s) | 240–251 | 252–278 | 278 (9.27 s) | (182, 104) | (120.5, 217.0) | melompat lalu jatuh |
| 9 | Iron Man | 241 (8.03 s) | 253–264 | 265–291 | 291 (9.70 s) | (198, 100) | (261.0, 223.5) | turun pelan (hover) |
| 10 | Scarlet Witch | 254 (8.47 s) | 266–277 | 278–306 | 306 (10.20 s) | (182, 92) | (74.0, 216.0) | mengapung turun |
| 11 | Black Widow | 267 (8.90 s) | 279–290 | 291–317 | 317 (10.57 s) | (198, 98) | (295.5, 217.5) | melompat lalu jatuh |
| 12 | Hawkeye | 280 (9.33 s) | 292–303 | 304–332 | 332 (11.07 s) | (182, 108) | (29.5, 219.5) | melompat lalu jatuh |
| 13 | Black Panther | 293 (9.77 s) | 305–316 | 317–344 | 344 (11.47 s) | (198, 106) | (331.5, 213.5) | melompat lalu jatuh |

- Lintasan lompatan: `x = lerp(keluar.x, rumah.x, easeInOutSine(t))`, `y = lerp(keluar.y, rumah.y, t^1.8) − hop·4t(1−t)`. Nilai hop: Thor 26, Hulk 36, Captain America 28, Black Widow 26, Hawkeye 30, Black Panther 32.
- Lintasan terbang, ayun, hover, dan mengapung berupa kurva Bézier kubik. Titik kontrolnya ada di `timeline.json`.
- Jaring Spider-Man: garis pertama tumbuh dari tangan ke jangkar di tepi atas pada sekitar 60% perjalanan. Garis kedua tumbuh ke tepi kanan dalam 4 frame setelah ia tiba.
- Bayangan: tetap di garis tanah (y ≈ 239), x mengikuti badan, opasitas 0→1 pada 40% akhir perjalanan.
- Frame 411–479 menampilkan susunan akhir persis. Logo A dibuang; selebihnya piksel identik dengan PNG.
