# last30days di Newst

Salinan skill [`mvanhorn/last30days-skill`](https://github.com/mvanhorn/last30days-skill)
(lisensi MIT, lihat `LICENSE` di folder ini), commit `827d1080b3dfde26158dc8705176d3dfbef8061c`
(19 Des 2026). Isi `SKILL.md`, `references/` dan `scripts/` tidak diubah. Yang sengaja tidak ikut disalin:
`assets/` (gambar & audio contoh, ±14 MB), `agents/`, dan skrip pengembangan yang juga dikecualikan
`.skillignore` upstream.

## Pakai

Di Claude Code, buka repo ini lalu ketik:

```
/last30days promo gratis mall Jakarta
/last30days AI agent Android
```

Butuh Python 3.12+ (`python3 --version`).

## Aturan gratis Newst

- `.claude/last30days.env` menandai setup selesai, jadi wizard yang menawarkan kunci berbayar tidak muncul.
- **Jangan** isi `SCRAPECREATORS_API_KEY`, `OPENAI_API_KEY`, `XAI_API_KEY`, `PERPLEXITY_API_KEY`,
  `OPENROUTER_API_KEY`, `PARALLEL_API_KEY`, `BRAVE_API_KEY`, `APIFY_API_TOKEN`, `TREG_API_KEY`,
  `DEEPLINE_API_KEY`: sebagian layanan itu gratis hanya sampai kuota tertentu lalu menagih.
- Tanpa kunci, skill memakai sumber gratis tanpa akun (Reddit publik, Hacker News/Algolia,
  Polymarket, `yt-dlp` untuk YouTube) ditambah pencarian web bawaan host.

## Di dalam aplikasi

Fitur serupa ada di chatbot APK: tombol **📰 Ringkasan 30 Hari** meringkas postingan 30 hari terakhir
di HP. Saat AI cloud gratis tersedia, ringkasan ditulis AI dengan statistik lokal sebagai dasar; saat
tidak tersedia, aplikasi menampilkan ringkasan dari data di HP dengan label "bukan AI generatif".
