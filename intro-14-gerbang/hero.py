"""Memuat 14 hero dari berkas yang SUDAH ada di repo. Tidak ada piksel hero yang digambar di sini.

Sumber:
  gerbang-emas/assets/original_heroes/<hero>/          badan, bayangan, jaring (potongan persis dbxae9c-...png)
  hero-13/anim/sources/grup_14_hero.png                 Shang-Chi: badan (dengan cincin api), bayangan, dan letaknya
  app/src/main/res/drawable-nodpi/hero_move_<hero>.png  sheet gerak terbaru, 30 gambar per detik
  app/src/main/java/.../desktop/HeroMoveData.kt         urutan sel dan geseran badan (telapak tidak meluncur)

Sel sheet dipakai apa adanya; yang menghadap kiri dicerminkan, sama seperti di aplikasi.

Logo "A" tidak dipakai. Di gambar asli, cahaya Strange, Thor, Wanda, dan War Machine menimpa pelat gelap logo
(2,2,2 alpha 125). Pelat itu dilepas dengan membalik rumus tumpuk alpha; piksel solid tidak pernah disentuh.
"""
import json
import re
from pathlib import Path

import numpy as np
from PIL import Image

REPO = Path(__file__).resolve().parent.parent
POTONG = REPO / "gerbang-emas" / "assets" / "original_heroes"
SHEET = REPO / "app/src/main/res/drawable-nodpi"
GRUP = REPO / "hero-13/anim/sources/grup_14_hero.png"    # 68 kolom tambahan di kiri gambar asli
PETIR = REPO / "hero-13/anim/gerak/data/fx_thor.npy"
KOTLIN = REPO / "app/src/main/java/id/newst/ui/components/desktop/HeroMoveData.kt"

HADAP_KIRI = ("war-machine", "falcon", "thor", "black-widow", "black-panther")
KEPALA = {"vision": (13, 0, 28, 17), "falcon": (27, 13, 42, 29), "doctor-strange": (25, 8, 40, 24)}
# sel yang posenya paling dekat dengan badan.png: titik sambung dari gerak ke pose asli
ACUAN = {k: (lambda m, a=a, i=i: m[a]["sel"][i]) for k, (a, i) in {
    "captain-america": ("henti", -3), "thor": ("jalan", 25), "black-panther": ("diam", 1), "hawkeye": ("diam", -1), "scarlet-witch": ("henti", -1),
    "hulk": ("diam", 0), "shang-chi": ("diam", 0), "black-widow": ("diam", 0), "iron-man": ("bangun", 0), "spider-man": ("jatuh", 0),
    "war-machine": ("layang", 0), "falcon": ("layang", 0), "doctor-strange": ("layang", 0), "vision": ("layang", 0)}.items()}
PELAT_A, PELAT_C = 125 / 255, 2.0   # pelat logo di gambar asli
CAHAYA = ("doctor-strange", "scarlet-witch", "war-machine", "thor")


def buka(p):
    return np.array(Image.open(p).convert("RGBA"))


def kode(a):
    a = a.astype(np.uint32)
    return (a[..., 0] << 24) | (a[..., 1] << 16) | (a[..., 2] << 8) | a[..., 3]


def bersihkan(img, nama):
    """Lepas sisa logo dari piksel semi-transparan. Piksel alpha 255 dikembalikan apa adanya."""
    out = img.copy()
    A = img[..., 3].astype(float)
    semi = (A > 0) & (A < 255)
    if nama not in CAHAYA:          # hero tanpa cahaya: piksel semi-transparan = serpihan garis logo
        if nama in ("hulk", "black-panther"):
            out[semi] = 0
        return out
    C = img[..., :3].astype(float)
    V, m = C.max(-1), C.min(-1)
    murni = semi & (A < 115)
    Vref, rona = np.median(V[murni]), np.median(C[murni], 0)
    # garis tepi logo: abu-abu terang, tidak sewarna cahayanya (cahaya Thor memang pucat, jadi batasnya lebih ketat)
    lubang = semi & (V >= (90 if nama == "thor" else 30)) & (m > V * (.93 if nama == "thor" else .60)) & (A > 12)
    al = A / 255
    Ag = np.clip((al - PELAT_A) / (1 - PELAT_A), 0, 1)
    di_pelat = (Vref * Ag + PELAT_C * PELAT_A * (1 - Ag)) / np.maximum(al, 1e-6)
    pel = semi & ~lubang & (A >= 124) & (np.abs(V - di_pelat) < np.abs(V - Vref))
    Cg = (C * al[..., None] - PELAT_C * PELAT_A * (1 - Ag[..., None])) / np.maximum(Ag[..., None], 1e-6)
    Cg[pel & (Cg.max(-1) > 275) & (Ag < .5)] = rona      # campuran tipis dengan garis logo: pakai rona cahayanya
    out[pel, :3] = np.clip(np.round(Cg), 0, 255)[pel]
    out[pel, 3] = np.round(Ag * 255)[pel]
    out[pel & (Ag * 255 < 1.5)] = 0
    # bekas garis logo ditambal dengan rata-rata cahaya bersih di sekelilingnya
    sah = semi & ~lubang
    for y, x in np.argwhere(lubang):
        y0, x0 = max(0, y - 2), max(0, x - 2)
        k = sah[y0:y + 3, x0:x + 3]
        out[y, x] = 0
        if k.sum() >= 3:
            q = out[y0:y + 3, x0:x + 3][k].astype(float)
            out[y, x, :3] = (q[:, :3] * q[:, 3:]).sum(0) / max(q[:, 3].sum(), 1)
            out[y, x, 3] = q[:, 3].mean()
    return out


def rapat(img):
    """(potongan rapat, x, y); gambar kosong tidak mungkin terjadi di sini."""
    ys, xs = np.nonzero(img[..., 3])
    y0, y1, x0, x1 = ys.min(), ys.max() + 1, xs.min(), xs.max() + 1
    return img[y0:y1, x0:x1].copy(), int(x0), int(y0)


def runs(teks):
    """"0-3 7 9*2" -> 0 1 2 3 7 9 9 (format HeroMoveData.kt)"""
    out = []
    for w in teks.split():
        if "-" in w[1:]:
            a, b = w.split("-")
            out += range(int(a), int(b) + 1)
        else:
            a, _, n = w.partition("*")
            out += [int(a)] * int(n or 1)
    return out


def baca_gerak():
    """HeroMoveData.kt: sel, geseran badan, dan lama tiap gambar (1/30 detik) untuk semua hero."""
    kt = re.sub(r'" \+\s*\n\s*"', "", KOTLIN.read_text())
    out = {}
    for blok in re.split(r"// (?=\w+: \d+ gambar)", kt)[1:]:
        m = {k: int(re.search(k + r" = (-?\d+)", blok)[1]) for k in ("frameWidth", "frameHeight", "columns", "cells")}
        for baris in re.findall(r'^\s*"(\w+\|.*?)"', blok, re.M):
            q = baris.split("|")
            masuk = re.search(r"masuk=(-?\d+)", baris)
            m[q[0]] = dict(sel=runs(q[1]), geser=runs(q[2]), tahan=runs(q[3]), masuk=int(masuk[1]) if masuk else 0)
        out[blok.split(":")[0].replace("_", "-")] = m
    return out


class Hero:
    """Gambar disimpan sebagai (rgba, dx, dy) relatif ke pojok kiri atas badan.png di pose akhir."""

    def __init__(self, nama, bagian, meta):
        """bagian: {"badan" | "bayangan" | "jaring" | "bayangan_jaring": (rgba, x, y)} di koordinat gambar asli."""
        self.nama, self.meta = nama, meta
        self.asli, self.x, self.y = bagian["badan"]
        self.h, self.w = self.asli.shape[:2]
        self.lain = {n: p for n, p in bagian.items() if n != "badan"}
        self.dasar = (bersihkan(self.asli, nama), 0, 0)
        self.aura = self._aura()
        sheet = buka(SHEET / f"hero_move_{nama.replace('-', '_')}.png")
        fw, fh, kol = meta["frameWidth"], meta["frameHeight"], meta["columns"]
        self.sel = [sheet[i // kol * fh:(i // kol + 1) * fh, i % kol * fw:(i % kol + 1) * fw] for i in range(meta["cells"])]
        if nama in HADAP_KIRI:      # sheet menghadap kanan; aplikasinya juga mencerminkan untuk arah kiri
            self.sel = [f[:, ::-1] for f in self.sel]
        self._cache = {}
        self.jangkar, self.cocok = self._cocokkan(self.sel[ACUAN[nama](meta)])

    def _aura(self):
        """Piksel petir Thor (masker repo) dan sihir Wanda (merah muda), untuk dinyalakan bertahap."""
        a = self.asli.astype(int)
        if self.nama == "thor":
            m = np.zeros((130, 170, 4), int)
            m[:90, :110] = np.load(PETIR)
            m = m[15:15 + self.h, 20:20 + self.w]
            return (m[..., 3] > 0) | ((a[..., 3] > 0) & (a[..., 3] < 255))
        if self.nama == "scarlet-witch":
            return (a[..., 3] > 0) & ((a[..., 3] < 255) | ((a[..., 0] > 150) & (a[..., 2] - a[..., 1] > 50)))
        return None

    def nyala(self, k):
        """Pose asli dengan auranya seterang k (1 = persis asli)."""
        if self.aura is None or k >= 1:
            return self.dasar
        img = self.dasar[0].copy()
        img[self.aura, 3] = np.round(img[self.aura, 3] * k)
        return img, 0, 0

    def _lacak(self, klip):
        """Ikuti kepala dari sel ke sel: berapa piksel ia naik-turun di dalam sel, dihitung dari sel pertama."""
        x0, y0, x1, y1 = KEPALA[self.nama]
        x, y, P = x0 + self.jangkar[0], y0 + self.jangkar[1], 12
        w, h, awal, out, lama = x1 - x0, y1 - y0, y, {}, None
        for c in self.meta[klip]["sel"]:
            f = np.pad(self.sel[c].astype(int), ((P, P), (P, P), (0, 0)))
            f = np.where(f[..., 3:] == 255, f[..., :3], 0)
            if lama is not None:
                nilai = {(dy, dx): np.abs(f[y + dy + P:y + dy + P + h, x + dx + P:x + dx + P + w] - lama).sum(-1).clip(0, 200).mean() + .4 * (abs(dy) + abs(dx))
                         for dy in range(-3, 4) for dx in range(-3, 4)}
                dy, dx = min(nilai, key=nilai.get)
                x, y = x + dx, y + dy
            lama = f[y + P:y + P + h, x + P:x + P + w]
            out.setdefault(c, y - awal)
        return out

    def _cocokkan(self, f):
        """Letak badan.png di dalam sel yang paling banyak piksel solidnya sama."""
        ys, xs = np.nonzero(self.asli[..., 3] == 255)
        C, P = self.asli[ys, xs, :3].astype(int), 70
        K = np.pad(f.astype(int), ((P, P), (P, P), (0, 0)))
        fy, fx = np.nonzero(f[..., 3] == 255)
        cx, cy, r = round(fx.mean() - xs.mean()), int(fy.max() - ys.max()), 10
        top, di = -1, (0, 0)
        for dy in range(cy - r, cy + r + 1):
            for dx in range(cx - r, cx + r + 1):
                q = K[ys + dy + P, xs + dx + P]
                v = int(((q[:, 3] == 255) & (np.abs(q[:, :3] - C).max(1) <= 6)).sum())
                if v > top:
                    top, di = v, (dx, dy)
        return di, top / len(ys)

    def gambar(self, c, kunci=None):
        """Sel c apa adanya. kunci=nama klip: turunnya badan di dalam sel dilepas, jadi naik-turunnya hanya dari adegan."""
        if (c, kunci) not in self._cache:
            if kunci and kunci not in self._cache:
                self._cache[kunci] = self._lacak(kunci)
            img, x, y = rapat(self.sel[c])
            self._cache[c, kunci] = (img, x - self.jangkar[0], y - self.jangkar[1] - (self._cache[kunci][c] if kunci else 0))
        return self._cache[c, kunci]

    def klip(self, nama):
        """Sel per 1/30 detik beserta letak badannya: [(sel, jarak dari awal)]."""
        q, out, x = self.meta[nama], [], 0
        for c, g, n in zip(q["sel"], q["geser"], q["tahan"]):
            out += [(c, x)] * n
            x += g
        return out, x


def muat():
    man = json.loads((POTONG / "manifest.json").read_text())["hero"]
    gerak = baca_gerak()
    out = {k: Hero(k, {n: (buka(POTONG / k / f"{n}.png"), p["x"], p["y"]) for n, p in v["bagian"].items()}, gerak[k]) for k, v in man.items()}
    g = buka(GRUP)[:, :68]          # hero ke-14; telapaknya di baris 239, mulai baris 240 bayangannya
    bagian = {}
    for n, potong, atas in (("badan", g[:240], 0), ("bayangan", g[240:], 240)):
        img, x, y = rapat(potong)
        bagian[n] = (img, x - 68, y + atas)
    out["shang-chi"] = Hero("shang-chi", bagian, gerak["shang-chi"])
    return out
