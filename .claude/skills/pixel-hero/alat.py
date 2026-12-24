#!/usr/bin/env python3
"""Satu perintah untuk semua pekerjaan piksel di repo ini: dari gambar sampai hero-nya berjalan di aplikasi.

  petak    gambar pixel art yang diperbesar/kabur -> sprite 1x yang persis, latar, cahaya, dan bayangannya dipisah
  lembar   lembar banyak pose -> gambar satu per satu pada satu kisi dan satu palet
  periksa  cari yang kaku atau rusak: gambar kembar, loncatan, kedip warna, titik lepas, tepi setengah bening, sambungan putaran
  gif      pratinjau bergerak dari strip atau folder gambar
  hero     gambar ulang, bungkus, dan pasang hero ke aplikasi lewat rig avengers-13/anim/gerak
  peta     cari di mana sesuatu dipakai di kode (codebase-memory-mcp, tanpa jaringan)
  pasang   unduh alat luar yang belum ada di komputer ini
  lama     jalankan alat piksel lain yang sudah ada di repo (tidak ada yang dihapus)

Contoh ada di SKILL.md. Hanya butuh Python 3, Pillow, dan numpy. Tidak ada satu pun perintah yang memanggil layanan berbayar.
"""
import argparse, json, math, os, re, shutil, subprocess, sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageSequence
import forge_pixelgrid as fp

SINI = Path(__file__).resolve().parent
SKILL = SINI.parent
REPO = SKILL.parent.parent
GERAK = REPO / "avengers-13/anim/gerak"
ALAT = Path(os.environ.get("PIXEL_HERO_ALAT", Path.home() / ".cache/pixel-hero"))


# ------------------------------------------------------------------ dasar
def buka(p):
    return np.asarray(Image.open(p).convert("RGBA"))


def simpan(a, p):
    Path(p).parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.asarray(a, np.uint8)).save(p, optimize=True)


def warna(s):
    s = s.strip().lstrip("#")
    if not re.fullmatch(r"[0-9a-fA-F]{6}", s):
        raise SystemExit(f"warna harus #rrggbb, bukan {s!r}")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


def hexa(c):
    return "#%02x%02x%02x" % tuple(int(v) for v in c[:3])


def sama(a, warna_, dekat=0):
    """topeng piksel yang warnanya salah satu dari warna_"""
    m = np.zeros(a.shape[:2], bool)
    for w in warna_:
        m |= np.abs(a[..., :3].astype(int) - np.array(w)).max(-1) <= dekat
    return m


def tetangga(m):
    """topeng m melebar satu piksel ke empat arah"""
    o = m.copy()
    o[1:] |= m[:-1]; o[:-1] |= m[1:]; o[:, 1:] |= m[:, :-1]; o[:, :-1] |= m[:, 1:]
    return o


def pulau(m, delapan=True):
    """gumpalan piksel yang menyambung: daftar topeng, terbesar dulu"""
    m = m.copy(); h, w = m.shape; o = []
    arah = [(0, 1), (0, -1), (1, 0), (-1, 0)] + ([(1, 1), (1, -1), (-1, 1), (-1, -1)] if delapan else [])
    for y, x in zip(*np.where(m)):
        if not m[y, x]:
            continue
        m[y, x] = False; st = [(y, x)]; g = [(y, x)]
        while st:
            b, k = st.pop()
            for dy, dx in arah:
                q = (b + dy, k + dx)
                if 0 <= q[0] < h and 0 <= q[1] < w and m[q]:
                    m[q] = False; st.append(q); g.append(q)
        t = np.zeros((h, w), bool); t[tuple(np.array(g).T)] = True; o.append(t)
    return sorted(o, key=lambda t: -int(t.sum()))


def lab(w):
    """warna di ruang OKLab, supaya jaraknya sama dengan yang dilihat mata"""
    return np.asarray(fp.to_oklab(np.asarray(w, np.float32).reshape(-1, 3)), np.float32)


def ringkas_palet(w, n, putaran=12):
    """n warna yang mewakili semua piksel: k-means berbobot; tiap warna hasil = warna terbanyak di kelompoknya, jadi memang ada di gambar"""
    u, k = np.unique(np.asarray(w, np.uint8).reshape(-1, 3) & 0xFC, axis=0, return_counts=True); u = u | 2
    if len(u) > 6000:
        pilih = np.argsort(-k, kind="stable")[:6000]; u, k = u[pilih], k[pilih]
    if len(u) <= n:
        return u
    x = lab(u); c = [x[int(k.argmax())]]; d = ((x - c[0]) ** 2).sum(1)
    for _ in range(n - 1):
        c.append(x[int((d * k ** .35).argmax())]); d = np.minimum(d, ((x - c[-1]) ** 2).sum(1))
    c = np.array(c)
    for _ in range(putaran):
        g = ((x[:, None] - c[None]) ** 2).sum(2).argmin(1)
        for i in np.unique(g):
            c[i] = np.average(x[g == i], axis=0, weights=k[g == i])
    return np.array([u[g == i][k[g == i].argmax()] for i in np.unique(g)], np.uint8)


def ke_palet(w, pal):
    """tiap warna -> warna palet terdekat"""
    u, b = np.unique(np.asarray(w, np.uint8).reshape(-1, 3), axis=0, return_inverse=True); p = lab(pal)
    d = np.concatenate([((x[:, None] - p[None]) ** 2).sum(2).argmin(1) for x in np.array_split(lab(u), max(1, len(u) // 4000))])
    return np.asarray(pal, np.uint8)[d][b.reshape(-1)]


# ------------------------------------------------------------------ petak: gambar -> sprite 1x
def kisi_bulat(a, dugaan):
    """kisi bilangan bulat yang paling cocok: (kemurnian, sel, x awal, y awal). Kemurnian = bagian tepi warna yang jatuh tepat di garis kisi"""
    baik = (0.0, 1, 0, 0); b = a.astype(int)
    tepi = [(np.abs(np.diff(b, axis=s)).max(-1) > 8).sum(1 - s) for s in (1, 0)]      # letak pergantian warna per kolom dan per baris
    for n in sorted({max(2, int(round(dugaan)) + d) for d in (-1, 0, 1)}):
        x, y = ([t[(np.arange(len(t)) + 1) % n == f].sum() for f in range(n)] for t in tepi)
        k = (max(x) + max(y)) / max(1, sum(x) + sum(y))
        if k > baik[0] + 1e-4:
            baik = (float(k), n, int(np.argmax(x)), int(np.argmax(y)))
    return baik


def baca_kisi(a, sel=None):
    """-> (piksel 1x RGBA, keterangan). Kisi bulat dibaca persis; yang kabur atau tidak bulat lewat agent-sprite-forge"""
    rgb = rata(a)
    if sel == 1:
        return a, dict(sel=1, kemurnian=1.0, cara="sudah 1x")
    if sel is None:
        c = fp.find_cells(*[fp._smooth(fp.edge_profile(rgb.astype(np.float32), s, 0, rgb.shape[s])) for s in (1, 0)])["cell"]
        sel = float(np.median([v for v in c if v and v >= 2] or [1]))
    k, n, ox, oy = kisi_bulat(a, sel)
    if k >= 0.97:
        h, w = (a.shape[0] - oy) // n, (a.shape[1] - ox) // n
        b = a[oy:oy + h * n, ox:ox + w * n].reshape(h, n, w, n, 4)
        return np.median(b, axis=(1, 3)).astype(np.uint8), dict(sel=n, kemurnian=round(k, 4), cara="persis")
    r = fp.snap_picture(rgb, colors=256, gap=0.0, key=(255, 0, 255) if (a[..., 3] < 128).any() else None)
    return r["sprite"], dict(sel=r["cell"], kemurnian=r["purity"], cara="kisi " + r["method"])


def rata(a, latar=(255, 0, 255)):
    """RGBA -> RGB di atas warna latar"""
    al = a[..., 3:] / 255.0
    return np.round(a[..., :3] * al + np.array(latar) * (1 - al)).astype(np.uint8)


def pisah_latar(s, latar="auto", langkah=30):
    """buang latar dan cahaya lembutnya: merambat dari tepi gambar selama warnanya berubah sedikit demi sedikit"""
    o = s.copy(); tepi = np.concatenate([s[0], s[-1], s[:, 0], s[:, -1]])
    if latar == "tidak" or (tepi[:, 3] == 0).mean() > .5:
        cahaya = o.copy(); cahaya[(o[..., 3] == 0) | (o[..., 3] == 255)] = 0; o[o[..., 3] < 255] = 0
        return o, cahaya, None
    if latar == "auto":
        u, k = np.unique(tepi[:, :3], axis=0, return_counts=True); c = u[k.argmax()]
    else:
        c = np.array(warna(latar))
    a = s[..., :3].astype(int); m = np.abs(a - c).max(-1) <= 12; luar = np.zeros(m.shape, bool)
    luar[0], luar[-1], luar[:, 0], luar[:, -1] = m[0], m[-1], m[:, 0], m[:, -1]
    def rambat(luar):            # sel berikutnya ikut bila hampir sama dengan sel luar di sebelahnya
        while True:
            baru = luar.copy()
            for sb, d in ((0, 1), (0, -1), (1, 1), (1, -1)):
                t, l = np.roll(a, d, sb), np.roll(luar, d, sb); l[(0 if d == 1 else -1,) if sb == 0 else (slice(None), 0 if d == 1 else -1)] = False
                baru |= l & (np.abs(a - t).max(-1) <= langkah)
            if (baru == luar).all():
                return luar
            luar = baru
    luar = rambat(luar)
    for p in pulau(m & ~luar, False):          # celah tertutup, mis. di antara lengan dan badan atau di dalam cincin
        if p.sum() >= 3:
            luar |= p
    luar = rambat(luar)
    cahaya = np.zeros_like(s); beda = np.abs(a - c).max(-1); g = luar & (beda > 1)
    # warna cahaya = arah terjauh dari latar; alfa = seberapa jauh ke arah itu
    if g.any():
        al = np.clip(np.max(np.where(a > c, (a - c) / np.maximum(255 - c, 1), (c - a) / np.maximum(c, 1)), -1), 0, 1)
        w = np.clip(c + (a - c) / np.maximum(al[..., None], 1e-3), 0, 255)
        cahaya[g] = np.dstack([w, al * 255]).round().astype(np.uint8)[g]
    o[luar] = 0
    return o, cahaya, tuple(int(v) for v in c)


def petak(a):
    s, info = baca_kisi(buka(a.gambar), a.sel)
    s, cahaya, latar = pisah_latar(s, a.latar)
    buang = [warna(c) for c in a.buang.split(",") if c] if a.buang else []
    if buang:
        s[sama(s, buang)] = 0
    lapis = {}
    for spec in a.lapis or []:
        nama, _, daftar = spec.partition("="); m = sama(s, [warna(c) for c in daftar.split(",")]) & (s[..., 3] > 0)
        lapis[nama] = np.where(m[..., None], s, 0); s = np.where(m[..., None], 0, s).astype(np.uint8)
    lepas = [p for p in pulau(s[..., 3] > 0)[1:] if p.sum() < a.titik]
    for p in lepas:
        s[p] = 0
    ada = s[..., 3] > 0; pal = np.unique(s[ada][:, :3], axis=0)
    if a.warna and len(pal) > a.warna:
        p, i = fp.merge_palette(s[ada][:, :3], a.warna); s[ada, :3] = p[i]
        pal = np.unique(s[ada][:, :3], axis=0)
    ys, xs = np.where(ada); k = (int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1)
    p = Path(a.keluar); simpan(s, p)
    for nama, l in lapis.items():
        simpan(l, p.with_name(f"{p.stem}_{nama}.png"))
    if cahaya[..., 3].any():
        simpan(cahaya, p.with_name(f"{p.stem}_cahaya.png"))
    info.update(latar=hexa(latar) if latar else None, kotak=k, ukuran=[k[2] - k[0], k[3] - k[1]], warna=len(pal), titik_dibuang=len(lepas), lapis=list(lapis), palet=[hexa(c) for c in pal])
    p.with_suffix(".json").write_text(json.dumps(info, indent=1) + "\n")
    print(f"{p}: sprite {info['ukuran'][0]}x{info['ukuran'][1]}, sel {info['sel']} px, cara {info['cara']}, kemurnian {info['kemurnian']}, {len(pal)} warna" + (f", lapis {', '.join(lapis)}" if lapis else ""))
    return s


# ------------------------------------------------------------------ lembar: banyak pose
def lembar(a):
    im = buka(a.gambar)
    x0, y0, w, h = (int(v) for v in a.kotak.split(",")) if a.kotak else (0, 0, im.shape[1], im.shape[0])
    sw, sh = w / a.kolom, h / a.baris; skala = [float(v) for v in str(a.skala).split(",")]; sx, sy = skala[0], skala[-1]
    fw, fh = int(round(sw / sx)), int(round(sh / sy)); frames = []
    pilih = a.frame and [int(v) for v in re.split("[-,]", a.frame)]; pilih = range(pilih[0], pilih[-1] + 1) if pilih else range(a.kolom * a.baris)
    latar = warna(a.latar) if a.latar else None
    for i in pilih:
        X, Y = x0 + (i % a.kolom) * sw, y0 + (i // a.kolom) * sh
        f = np.zeros((fh, fw, 4), np.uint8)
        gx = np.clip((X + (np.arange(fw) + .5) * sx).astype(int), 0, im.shape[1] - 1); gy = np.clip((Y + (np.arange(fh) + .5) * sy).astype(int), 0, im.shape[0] - 1)
        r = max(0, int(min(sx, sy) / 2 - .75))
        if r == 0:
            f[:] = im[np.ix_(gy, gx)]
        else:               # median bagian dalam sel: derau kompresi di tepi sel tidak ikut
            t = np.stack([im[np.ix_(np.clip(gy + dy, 0, im.shape[0] - 1), np.clip(gx + dx, 0, im.shape[1] - 1))] for dy in range(-r, r + 1) for dx in range(-r, r + 1)])
            f[:] = np.median(t, axis=0)
        if latar:
            f[np.abs(f[..., :3].astype(int) - latar).max(-1) <= a.dekat] = 0
        frames.append(f)
    cahaya = [np.where((f[..., 3:] < a.tegas) & (f[..., 3:] > 0), f, 0).astype(np.uint8) for f in frames] if a.cahaya else None
    for f in frames:
        f[..., 3] = np.where(f[..., 3] >= a.tegas, 255, 0); f[f[..., 3] == 0] = 0
        isi = int((f[..., 3] > 0).sum())
        for p in pulau(f[..., 3] > 0):            # ekor pose di atasnya yang bocor ke sel ini
            if p[0].any() and p.sum() < .12 * isi and not p[fh // 3:].any():
                f[p] = 0
    semua = np.concatenate([f[f[..., 3] > 0][:, :3] for f in frames])
    if a.palet:
        s = buka(a.palet); pal = np.unique(s[s[..., 3] > 0][:, :3], axis=0)
    else:
        pal = ringkas_palet(semua, a.warna)
    lama = None
    for f in frames:                              # satu palet untuk semua, dan warna yang diam tidak berkedip
        ada = f[..., 3] > 0; mentah = f.copy()
        f[ada, :3] = ke_palet(f[ada][:, :3], pal)
        if lama is not None:
            diam = ada & (lama[0][..., 3] > 0) & (np.abs(mentah[..., :3].astype(int) - lama[1][..., :3]).max(-1) <= a.tenang)
            f[diam] = lama[0][diam]; mentah[diam] = lama[1][diam]
        lama = (f, mentah.astype(int))
    d = Path(a.keluar); d.mkdir(parents=True, exist_ok=True)
    for i, f in enumerate(frames):
        simpan(f, d / f"{pilih[i] + 1:03d}.png")
        if cahaya:
            simpan(cahaya[i], d / f"{pilih[i] + 1:03d}_cahaya.png")
    print(f"{d}: {len(frames)} gambar {fw}x{fh}, {len(pal)} warna")
    return frames


# ------------------------------------------------------------------ periksa dan gif
def urutan(masukan, n=None, kolom=None):
    """strip, lembar, GIF, folder, atau daftar PNG -> daftar gambar RGBA berukuran sama"""
    p = [Path(q) for q in masukan]
    if len(p) == 1 and p[0].is_dir():
        p = sorted(q for q in p[0].glob("*.png") if not q.stem.endswith("_cahaya"))
    if len(p) > 1:
        fr = [buka(q) for q in p]
    elif p[0].suffix.lower() == ".gif":
        fr = [np.asarray(f.convert("RGBA")) for f in ImageSequence.Iterator(Image.open(p[0]))]
    elif n:
        a = buka(p[0]); k = kolom or n; b = -(-n // k); w, h = a.shape[1] // k, a.shape[0] // b
        fr = [a[i // k * h:(i // k + 1) * h, i % k * w:(i % k + 1) * w] for i in range(n)]
    else:
        fr = [buka(p[0])]
    H, W = max(f.shape[0] for f in fr), max(f.shape[1] for f in fr); o = []
    for f in fr:
        k = np.zeros((H, W, 4), np.uint8); k[H - f.shape[0]:, (W - f.shape[1]) // 2:(W - f.shape[1]) // 2 + f.shape[1]] = f; o.append(k)
    return o


def beda(a, b):
    """berapa piksel yang berubah"""
    x, y = a.astype(int), b.astype(int); x[x[..., 3] == 0] = 0; y[y[..., 3] == 0] = 0
    return int((np.abs(x - y).max(-1) > 8).sum())


def periksa(a):
    fr = urutan(a.gambar, a.frame, a.kolom); masalah = []; n = len(fr); badan = np.median([max(1, (f[..., 3] > 0).sum()) for f in fr])
    pal = None
    if a.palet:
        s = buka(a.palet); pal = np.unique(s[s[..., 3] > 0][:, :3], axis=0).astype(int)
    setengah = [int(((f[..., 3] > 0) & (f[..., 3] < 255)).sum()) for f in fr]
    lepas = [sum(int(p.sum()) for p in pulau(f[..., 3] > 128)[1:] if p.sum() <= 2) for f in fr]
    asing = [0 if pal is None else int((np.abs(f[f[..., 3] == 255][:, None, :3].astype(int) - pal[None]).max(-1).min(1) > 0).sum()) for f in fr]
    ubah = [beda(p, q) / badan for p, q in zip(fr, fr[1:])]
    if max(setengah) and not a.cahaya:
        masalah.append(f"tepi setengah bening, sampai {max(setengah)} px (gambar {setengah.index(max(setengah)) + 1}); bila itu cahaya, pakai --cahaya")
    if max(lepas) > 3 and not a.cahaya:
        masalah.append(f"titik lepas, sampai {max(lepas)} px (gambar {lepas.index(max(lepas)) + 1})")
    if max(asing):
        masalah.append(f"warna di luar palet, sampai {max(asing)} px (gambar {asing.index(max(asing)) + 1})")
    if ubah:
        kembar = [i + 2 for i, u in enumerate(ubah) if u == 0]; tengah = float(np.median(ubah))
        lompat = [i + 2 for i, u in enumerate(ubah) if u > max(.55, 3.2 * tengah)]
        if len(kembar) > .25 * len(ubah):
            masalah.append(f"kaku: {len(kembar)} dari {len(ubah)} pergantian tidak mengubah apa pun")
        if lompat:
            masalah.append(f"loncatan mendadak ke gambar {', '.join(map(str, lompat[:12]))}")
        if a.putar and beda(fr[-1], fr[0]) / badan > max(.12, 1.8 * tengah):
            masalah.append("sambungan akhir ke awal melompat")
        if a.kembali and beda(fr[-1], fr[0]):
            masalah.append(f"gambar terakhir tidak sama dengan yang pertama ({beda(fr[-1], fr[0])} px)")
    print(f"{n} gambar {fr[0].shape[1]}x{fr[0].shape[0]}" + (f", rata-rata berubah {100 * np.mean(ubah):.0f}% badan per gambar" if ubah else ""))
    print("\n".join("  - " + m for m in masalah) if masalah else "  tidak ada masalah")
    if masalah and a.ketat:
        raise SystemExit(1)
    return masalah


def gif(a):
    fr = urutan(a.gambar, a.frame, a.kolom); c = warna(a.latar); o = []
    for f in fr:
        k = rata(f, c); o.append(Image.fromarray(k).resize((k.shape[1] * a.skala, k.shape[0] * a.skala), 0).quantize(255, dither=0))
    ms = [max(20, 10 * (round((i + 1) * a.ms / 10) - round(i * a.ms / 10))) for i in range(len(o))]
    Path(a.keluar).parent.mkdir(parents=True, exist_ok=True)
    o[0].save(a.keluar, save_all=True, append_images=o[1:], duration=ms, loop=0, optimize=True)
    print(f"{a.keluar}: {len(o)} gambar, {os.path.getsize(a.keluar) // 1024} KB")


# ------------------------------------------------------------------ hero: rig -> aplikasi
def hero(a):
    """tiap hero digambar di prosesnya sendiri, paling banyak sejumlah inti komputer, lalu datanya ditulis sekali"""
    sys.path.insert(0, str(GERAK)); import paket
    nama = a.nama or paket.ORDER; asing = [n for n in nama if n not in paket.ORDER]
    if asing:
        raise SystemExit(f"tidak ada di rig: {', '.join(asing)}; yang ada: {', '.join(paket.ORDER)}")
    env = {**os.environ, "PYTHONDONTWRITEBYTECODE": "1"}; n = max(1, min(a.serentak or os.cpu_count() or 1, len(nama)))
    def jalankan(perintah):
        antre = [[sys.executable, *p] for p in perintah]; hidup = []; gagal = []
        while antre or hidup:
            while antre and len(hidup) < n:
                hidup.append(subprocess.Popen(antre.pop(0), cwd=GERAK, env=env))
            p = hidup.pop(0)
            if p.wait():
                gagal.append(" ".join(p.args[1:]))
        if gagal:
            raise SystemExit("gagal: " + "; ".join(gagal))
    # semua data .json harus ada sebelum Kotlin ditulis; yang belum pernah dibungkus di komputer ini ikut digambar
    P = REPO / "build/hero-paket"; kurang = [m for m in paket.ORDER if not (P / f"{paket.NAMES[m]}.json").exists()]
    jalankan([["paket.py", m] for m in dict.fromkeys(list(nama) + kurang)]); jalankan([["kotlin.py"]])
    kurang = [m for m in paket.ORDER if not (P / f"aksi_{m}.json").exists()]
    jalankan([["paket_aksi.py", m] for m in dict.fromkeys(list(nama) + kurang)])
    jalankan([["paket_aksi.py", "geser"]] if not all((P / f"geser_{m}.json").exists() for m in ("cap", "spider", "thor", "war")) or a.geser else [])
    jalankan([["paket_aksi.py", "kotlin"]])


# ------------------------------------------------------------------ peta kode dan alat luar
def cbm():
    for p in (ALAT / "codebase-memory-mcp", Path.home() / ".local/bin/codebase-memory-mcp", shutil.which("codebase-memory-mcp")):
        if p and Path(p).exists():
            return str(p)
    raise SystemExit("codebase-memory-mcp belum terpasang di komputer ini; jalankan: alat.py pasang")


def peta(a):
    prog = [cbm(), "cli", "--quiet"]
    if shutil.which("unshare") and subprocess.run(["unshare", "-n", "true"], capture_output=True).returncode == 0:
        prog = ["unshare", "-n"] + prog       # alat ini tidak butuh jaringan sama sekali
    def tanya(alat, **isi):
        r = subprocess.run(prog + [alat, json.dumps(isi)], capture_output=True, text=True, cwd=ALAT.parent)
        if r.returncode:
            raise SystemExit(r.stderr.strip() or r.stdout.strip())
        return r.stdout
    proyek = str(REPO).strip("/").replace("/", "-"); ALAT.parent.mkdir(parents=True, exist_ok=True)
    d = json.loads(tanya("index_repository", repo_path=str(REPO), mode="fast"))
    print(f"{d.get('nodes', '?')} simpul, {d.get('edges', '?')} hubungan")
    if a.nama:
        if not re.fullmatch(r"[\w.]+", a.nama):
            raise SystemExit("nama hanya boleh huruf, angka, titik, dan garis bawah")
        print(tanya("query_graph", project=proyek, query=f'MATCH (a)-[r]->(b) WHERE b.name = "{a.nama}" RETURN type(r), a.name, a.file_path LIMIT {a.batas}'))


def pasang(a):
    ALAT.mkdir(parents=True, exist_ok=True)
    try:
        print("codebase-memory-mcp:", cbm())
    except SystemExit:
        s = ALAT / "install.sh"
        subprocess.run(["curl", "-fsSL", "-o", str(s), "https://raw.githubusercontent.com/DeusData/codebase-memory-mcp/main/install.sh"], check=True)
        subprocess.run(["bash", str(s), "--dir", str(ALAT), "--skip-config"], check=True)
        print("codebase-memory-mcp:", cbm())
    f = ALAT / "agent-sprite-forge"
    if not f.exists():
        subprocess.run(["git", "clone", "-q", "--depth", "1", "https://github.com/0x0funky/agent-sprite-forge.git", str(f)], check=True)
    print("agent-sprite-forge:", f)


LAMA = {"codeart2d": "codeart2d/scripts", "pixel-art-studio": "pixel-art-studio/scripts"}


def lama(a):
    ada = {}
    for d in LAMA.values():
        for p in sorted((SKILL / d).glob("*.py")):
            if "__main__" in p.read_text():
                ada[p.stem] = p
    f = ALAT / "agent-sprite-forge/skills/generate2dsprite/scripts"
    for p in sorted(f.glob("*.py")) if f.exists() else []:
        # hanya alat yang bekerja pada berkas di komputer; pembuat gambar/video memanggil layanan berbayar
        if "__main__" in p.read_text() and p.stem not in ada and not p.stem.startswith(("generate2d", "master_still", "forge_")):
            ada[p.stem] = p
    if not a.nama:
        for n, p in ada.items():
            t = re.search(r'"""\s*(.+)', p.read_text()); print(f"  {n:20} {(t.group(1) if t else '').strip()[:110]}")
        print("  pixelbolt            npx pixelbolt (Node.js 20+), panduan di .claude/skills/pixelbolt-pixel-art/SKILL.md")
        print("  codixel              Node.js, panduan di .claude/skills/codixel/SKILL.md")
        return
    if a.nama == "pixelbolt":
        raise SystemExit(subprocess.run(["npx", "--yes", "pixelbolt", *a.sisa]).returncode)
    if a.nama not in ada:
        raise SystemExit(f"tidak ada alat {a.nama}; lihat daftarnya dengan: alat.py lama")
    raise SystemExit(subprocess.run([sys.executable, str(ada[a.nama]), *a.sisa]).returncode)


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter); s = p.add_subparsers(dest="perintah", required=True)
    q = s.add_parser("petak"); q.set_defaults(f=petak); q.add_argument("gambar"); q.add_argument("keluar")
    q.add_argument("--sel", type=float, help="ukuran satu piksel seni di gambar itu (bawaan: dicari)"); q.add_argument("--latar", default="auto", help="auto, tidak, atau #rrggbb")
    q.add_argument("--buang", help="warna yang dibuang, mis. bayangan: #000000"); q.add_argument("--lapis", action="append", help="pisahkan warna ke file sendiri: nama=#rrggbb,#rrggbb")
    q.add_argument("--warna", type=int, default=0, help="paling banyak sekian warna (0 = apa adanya)"); q.add_argument("--titik", type=int, default=3, help="gumpalan di bawah sekian piksel dibuang")
    q = s.add_parser("lembar"); q.set_defaults(f=lembar); q.add_argument("gambar"); q.add_argument("keluar"); q.add_argument("--kolom", type=int, required=True); q.add_argument("--baris", type=int, required=True)
    q.add_argument("--kotak", help="x,y,lebar,tinggi bagian yang berisi pose"); q.add_argument("--skala", default="1", help="px gambar per piksel seni, mis. 1.5 atau 4.27,4.56"); q.add_argument("--frame", help="mis. 0-19")
    q.add_argument("--latar", help="warna latar #rrggbb bila gambarnya tidak bening"); q.add_argument("--dekat", type=int, default=40); q.add_argument("--tegas", type=int, default=110, help="alfa minimal piksel badan")
    q.add_argument("--warna", type=int, default=48); q.add_argument("--palet", help="kunci ke warna sprite ini"); q.add_argument("--tenang", type=int, default=14, help="perubahan warna di bawah ini dianggap derau"); q.add_argument("--cahaya", action="store_true", help="simpan cahaya lembutnya terpisah")
    for n, f in (("periksa", periksa), ("gif", gif)):
        q = s.add_parser(n); q.set_defaults(f=f); q.add_argument("gambar", nargs="+")
        if n == "gif": q.add_argument("--keluar", required=True); q.add_argument("--ms", type=float, default=100 / 3); q.add_argument("--skala", type=int, default=4); q.add_argument("--latar", default="#181a26")
        else: q.add_argument("--palet"); q.add_argument("--putar", action="store_true", help="gerakan berputar"); q.add_argument("--kembali", action="store_true", help="harus berakhir di pose awal"); q.add_argument("--cahaya", action="store_true", help="cahaya lembut memang ada"); q.add_argument("--ketat", action="store_true", help="kode keluar 1 bila ada masalah")
        q.add_argument("--frame", type=int, help="jumlah gambar di strip"); q.add_argument("--kolom", type=int)
    q = s.add_parser("hero"); q.set_defaults(f=hero); q.add_argument("nama", nargs="*"); q.add_argument("--serentak", type=int); q.add_argument("--geser", action="store_true", help="gerakan Mode Swipe juga digambar ulang")
    q = s.add_parser("peta"); q.set_defaults(f=peta); q.add_argument("nama", nargs="?"); q.add_argument("--batas", type=int, default=40)
    q = s.add_parser("pasang"); q.set_defaults(f=pasang)
    q = s.add_parser("lama"); q.set_defaults(f=lama); q.add_argument("nama", nargs="?"); q.add_argument("sisa", nargs=argparse.REMAINDER)
    a = p.parse_args(); a.f(a)


if __name__ == "__main__":
    main()
