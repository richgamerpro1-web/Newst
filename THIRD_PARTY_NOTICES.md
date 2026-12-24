# Third-Party Notices & Attributions

Pixel Worlds & VFX subsystems in this Android application incorporate structural and behavioural ports (written natively in Kotlin and Jetpack Compose Canvas) inspired by the following open-source repositories and asset attributions:

## 1. Pixel VFX Codex (`888wing/pixel-vfx-codex`)
- **License:** MIT License
- **Attribution:** Copyright (c) 888wing / Pixel VFX Codex contributors
- **Scope in app:** Seeded PRNG, object-pooled pixel particles, timing beats (pose/charge/shape/motion/impact/aftermath/recovery), ordered Bayer dithering, VFX Kit compositional modules, Armory jagged tiered paths, and Crowd wave formation mechanics (`ArmoryPaths`, `CrowdModule`, `VfxKit`, `PxfxTiming`, `BayerDither`).
- **Upstream nested notices preserved:**
  - `00GameDevs` (MIT License)
  - `pixel-plays` by Amir Mushich (MIT License)

## 2. Jeff FX Forge (`jeffstudio-dev/Jeff-FX-forge`)
- **License:** MIT License (code/tool patterns), CC0 1.0 (reference hero shader inspiration)
- **Attribution:** Copyright (c) Jeff Studio / Jeff FX Forge contributors
- **Scope in app:** Procedural effect preset export schema (`JeffFxPreset`), Aseprite JSON array metadata exporter (`AsepriteSheet`), and seeded pixel palette synthesis.
- **Upstream nested notices preserved:**
  - `pixelfx`
  - `Sprite Fusion`
  - `Hollow Crown`

## 3. Animated-DesignsP1 (`shivas1432/Animated-DesignsP1`)
- **License:** MIT License
- **Attribution:** Copyright (c) shivas1432 / Animated-DesignsP1 contributors
- **Scope in app:** Native Jetpack Compose behavioural interaction utilities (`InteractionPatterns`: scroll reveal stagger, whole-pixel press offset, deterministic glitch jitter, staged loading cells, snapped slider steps, and toggle position curves). No HTML, CSS, or JavaScript is bundled.

## 4. pixelfx rendered sheets (`assets/avengers/fx/`)
- **License:** MIT (rendered samples generated and verified under `docs/avengers-research/samples/`)
- **Scope in app:** `portal`, `disintegrate`, `arcane-beam`, `chain-lightning`, and `shield-block` sprite sheets (PNG + Aseprite JSON) loaded by `AvengersSheetLoader.loadFx`. Sheets are copied verbatim; no source asset is modified at runtime.

## 5. PixelForge sample sheet (`assets/avengers/hero/testhero_sheet`)
- **License:** MIT (Agent Skill PixelForge sample, `docs/avengers-research/samples/character/`)
- **Scope in app:** Reference hero sheet (64x64, 4x4 grid) used to validate the manifest-driven `AvengersSheetLoader.loadCharacter` format (cell/pivot/footBaseline/actions). It is a test/sample asset, not a shipped character.

## 6. Agent skills (`.claude/skills/`)
These files are tooling for coding agents (Claude Code). They are **not** compiled into or shipped with the Android app. Each is copied verbatim from upstream with its license kept beside it; see `.claude/skills/README.md`.
- **Pixelbolt** (`skulitom/Pixelbolt`, skill `pixelbolt-pixel-art`, v0.26.0): MIT License (`.claude/skills/pixelbolt-pixel-art/LICENSE`).
- **UI UX Pro Max** (`nextlevelbuilder/ui-ux-pro-max-skill`): MIT License, Copyright (c) 2024 Next Level Builder (`.claude/skills/_licenses/ui-ux-pro-max-skill-LICENSE`). The bundled `ui-styling` skill is Apache License 2.0 (`.claude/skills/ui-styling/LICENSE.txt`); its fonts in `ui-styling/canvas-fonts/` are under the SIL Open Font License (per-font `*-OFL.txt`).
- **Stitch Skills** (`google-labs-code/stitch-skills`): Apache License 2.0 (`.claude/skills/_licenses/stitch-skills-LICENSE`).

## 7. last30days skill (`mvanhorn/last30days-skill`)

- Lokasi: `.claude/skills/last30days/` (skill Claude Code, tidak ikut masuk APK).
- Lisensi: MIT, Copyright (c) 2026 Matt Van Horn — teks lengkap di `.claude/skills/last30days/LICENSE`.
- Sumber: commit `827d1080b3dfde26158dc8705176d3dfbef8061c`; `assets/` dan skrip pengembangan tidak disalin.
- Di dalamnya ada `scripts/lib/vendor/bird-search` (MIT, lisensi di folder tersebut).

## 8. Pixelbolt CLI untuk sprite sheet 13 hero (`animation-pipeline/`, `output/animations/`)

- Alat: Pixelbolt 0.26.0 (`skulitom/Pixelbolt`), MIT. Dipanggil lewat `npx -y pixelbolt@0.26.0` untuk `import --cutout`, `validate`, `render`, dan `share`; tidak ada kodenya yang disalin ke repo.
- `output/animations/<hero>/pixelbolt/` (sheet, atlas, frame, APNG, GIF, `player.js`, `preview.html`, `.tres`) adalah keluaran render Pixelbolt dari resep `<hero>.pixel.json`.
- Piksel karakter berasal dari `dbxae9c-fafb1ccc-7978-49a0-a555-ceb19548aff8.png`, lewat `gerbang-emas/assets/original_heroes/`. Status lisensi gambar itu tidak tercatat di repo; hasil turunannya mewarisi status tersebut.
- Pillow (MIT-CMU/HPND) dan numpy (BSD-3-Clause) dipakai oleh skrip; keduanya tidak disertakan di repo.

## 9. pixelfx (`patch-gg/pixelfx`) — efek tambahan

- Lisensi: MIT, Copyright (c) 2026 Patch, Copyright (c) 2026 Hugo Duprez. https://github.com/patch-gg/pixelfx
- Dipakai: `gem-spin`, `confetti`, `hologram`, `campfire` (PNG + JSON) di `app/src/main/assets/avengers/fx/`,
  dirender dengan `node tools/render.mjs <id> --sheet --no-actor --fps 15`.

## 10. Mirage (`AndroidPoet/mirage`) — shader mesh gradient

- Lisensi: Apache License 2.0, Copyright 2026 Ranbir Singh (AndroidPoet). https://github.com/AndroidPoet/mirage
- Dipakai: adaptasi shader AGSL `MeshGradient` di `ui/discover/MeshBackdrop.kt` (4 warna tetap, tanpa grain, UV disederhanakan).
- NOTICE hulu: "This product includes shader algorithms derived from the "shaders" project by Paper Design
  (https://github.com/paper-design/shaders), licensed under the Apache License, Version 2.0."
- Teks lisensi: http://www.apache.org/licenses/LICENSE-2.0

## 11. Skill pixel art (`.claude/skills/`)

Alat untuk agen pemrograman, tidak ikut masuk APK. Semuanya MIT, teks lisensi ada di folder masing-masing:

- `codeart2d`: `0x0funky/agent-sprite-forge` commit `7c9266a`.
- `pixel-art-studio`: `Gamezxz/pixel-art-studio` commit `f8c2466`.
- `pixel-art-motion`: `AmeerBashaK/claude-skills` commit `17150bd` (lisensi ganda MIT/GPL-3.0, dipakai di bawah MIT).
- `gamedev-2d-art-animation-frames`: `claude-dev-suite/claude-dev-suite` commit `522d405`.
- `codixel`: `mankidev/codixel` commit `604a9dc`.

## 12. Library Android tambahan

- Zoomable 1.6.2 (`usuiat/Zoomable`), Apache License 2.0: perbesar foto promo di `ui/components/PhotoZoomViewer.kt`.
- Calendar 2.6.0 (`kizitonwose/Calendar`), MIT, Copyright (c) 2019 Kizito Nwose: kalender promo di `ui/calendar/`.
- LeakCanary 2.14 (`square/leakcanary`), Apache License 2.0, Copyright 2015 Square, Inc.: hanya di APK debug.
- desugar_jdk_libs 2.1.5 (Google/OpenJDK), GPL-2.0 with Classpath Exception: `java.time` untuk Android 7.

## 13. Sumber data musik (layanan daring, tidak ada kode yang disalin)

- **Radio Browser** (https://www.radio-browser.info): direktori stasiun radio buatan komunitas; datanya domain publik. Suara diputar
  langsung dari server masing-masing stasiun, tidak direkam dan tidak disimpan.
- **Audius** (https://audius.co): lagu penuh yang diunggah musisinya, diputar lewat API publik sesuai
  [API Terms](https://audius.co/legal/api-terms) dan [Open Music License](https://audius.org/open-music-license.pdf). Nama musisi dan
  tautan ke lagunya selalu ditampilkan, tautan syarat & privasinya ada di halaman Lagu penuh, dan isinya hanya disimpan di memori selama
  aplikasi berjalan.
- **LRCLIB** (https://lrclib.net): basis data lirik terbuka. Hak cipta lirik tetap milik penulisnya; dokumentasi LRCLIB tidak
  mencantumkan lisensi untuk isi liriknya. Aplikasi hanya menampilkannya saat diminta pengguna dan tidak menyimpannya.
- **Deezer API**, **iTunes Search API**, dan **Apple Marketing Tools RSS**: judul, sampul, dan pratinjau resmi ±30 detik.
- Suara alam (hujan, ombak, api unggun, dan lainnya), equalizer, dan visualizer adalah kode sendiri di `music/audio/`; tidak ada
  rekaman suara di dalam APK.

## 14. Data wilayah, mall, dan berita (feed pintar)

- **Batas wilayah** (`assets/smartfeed/boundaries.json`): Badan Pusat Statistik (BPS) melalui OCHA, *Indonesia - Subnational
  Administrative Boundaries* (https://data.humdata.org/dataset/cod-ab-idn), lisensi Creative Commons Attribution 3.0 IGO
  (CC BY 3.0 IGO, https://creativecommons.org/licenses/by/3.0/igo/). Diubah: hanya Jakarta, Bali, dan sekitarnya, lalu disederhanakan.
- **Koordinat mall** (`assets/smartfeed/malls.json`): © kontributor OpenStreetMap, Open Database License (ODbL),
  https://www.openstreetmap.org/copyright. Alamat berasal dari situs resmi mall bila `addressSource` berupa tautan.
- **Nama tenant** (`assets/smartfeed/tenants.json`): direktori publik di situs resmi mallnya; tautan sumber dan tanggalnya ikut dicatat.
- **RSS**: Mall of Indonesia, PIK Avenue, Discovery Mall Bali, dan LKBN ANTARA. Hanya judul, ringkasan, gambar, dan tautan yang
  diterbitkan di RSS yang ditampilkan; artikel lengkapnya dibuka di situs aslinya. Hak cipta tetap milik penerbitnya.
- **Firebase Cloud Messaging** (`firebase-messaging`), Apache License 2.0: push opsional.
