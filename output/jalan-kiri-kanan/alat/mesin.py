"""Mesin gambar jalan pixel art: kerangka bersendi + fisika, digambar ulang tiap frame pada grid 1x.

Alat umum: tidak memuat gambar tokoh apa pun. Warna dan pola kulit diberikan oleh pemakainya.
Tidak ada blur, rotasi gambar, atau skala. Gambar menghadap KANAN; versi kiri adalah cerminnya.
Gerak: gerak_manusia.json, dari mocap.cs.cmu.edu (dana NSF EIA-0196217), lihat ambil_gerak.py.
"""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image

REPO = Path(__file__).resolve().parents[3]
ASET = REPO / "gerbang-emas/assets/original_heroes"
GERAK = json.loads((Path(__file__).with_name("gerak_manusia.json")).read_text())
HURUF = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789@#$%&*+=<>?"
TAU = 2 * math.pi


def bulat(v):
    return int(math.floor(v + 0.5))


# ---------------------------------------------------------------- aset
def buka(nama, cermin=False):
    a = np.array(Image.open(ASET / nama / "badan.png").convert("RGBA"))
    return a[:, ::-1].copy() if cermin else a


def palet(nama):
    """Huruf -> warna, urut dari warna terbanyak di aset (sama dengan daftar piksel yang dipelajari)."""
    a = buka(nama)
    c, urut = {}, []
    for p in a[a[..., 3] == 255][:, :3].tolist():
        k = tuple(p)
        if k not in c:
            c[k] = 0; urut.append(k)
        c[k] += 1
    urut.sort(key=lambda k: -c[k])
    return {HURUF[i]: k for i, k in enumerate(urut[:len(HURUF)])}


def peta(teks, pal):
    """Gambar dari teks: satu huruf = satu piksel, titik/spasi = kosong."""
    b = [r for r in teks.strip("\n").split("\n")]
    w = max(map(len, b))
    o = np.zeros((len(b), w, 4), np.uint8)
    for y, r in enumerate(b):
        for x, h in enumerate(r):
            if h not in ". ":
                o[y, x] = (*pal[h], 255)
    return o


def potong(a, baris):
    """Ambil piksel aset: {baris: (x0, x1)} atau daftar rentang; koordinat aset dipertahankan."""
    o = np.zeros_like(a)
    for y, r in baris.items():
        for x0, x1 in (r if isinstance(r, list) else [r]):
            o[y, x0:x1 + 1] = a[y, x0:x1 + 1]
    o[o[..., 3] < 255] = 0
    return o


# ---------------------------------------------------------------- kanvas & lapis
class Lapis:
    """Satu kelompok gambar. `isi` = piksel dalam; garis tepi 1 px dibuat dari siluet kelompok."""
    def __init__(s, w, h, garis=None, lantai=None):
        s.px = np.zeros((h, w, 4), np.uint8); s.garis = garis; s.lantai = lantai

    def set(s, x, y, c):
        if 0 <= y < s.px.shape[0] and 0 <= x < s.px.shape[1]:
            s.px[y, x] = (*c[:3], 255)

    def tempel(s, spr, x, y):
        ys, xs = np.nonzero(spr[..., 3])
        X, Y = xs + x, ys + y
        ok = (X >= 0) & (Y >= 0) & (X < s.px.shape[1]) & (Y < s.px.shape[0])
        s.px[Y[ok], X[ok]] = spr[ys[ok], xs[ok]]
        return s

    def cincin(s):
        m = s.px[..., 3] > 0
        d = m.copy()
        d[1:] |= m[:-1]; d[:-1] |= m[1:]; d[:, 1:] |= m[:, :-1]; d[:, :-1] |= m[:, 1:]
        return d & ~m

    def hasil(s):
        o = s.px.copy()
        if s.garis is not None:
            o[s.cincin()] = (*s.garis, 255)
        if s.lantai is not None:                                  # telapak tidak boleh menembus lantai
            o[s.lantai + 1:] = 0
        return o


def tumpuk(lapis):
    o = np.zeros_like(lapis[0].px)
    for l in lapis:
        h = l.hasil(); m = h[..., 3] > 0
        semi = m & (h[..., 3] < 255)
        padat = m & ~semi
        o[padat] = h[padat]
        if semi.any():                                            # cahaya tembus pandang (aura, api)
            a = h[semi][:, 3:].astype(float) / 255; b = o[semi].astype(float); ab = b[:, 3:] / 255
            ao = a + ab * (1 - a)
            rgb = (h[semi][:, :3] * a + b[:, :3] * ab * (1 - a)) / np.maximum(ao, 1e-6)
            o[semi] = np.concatenate([rgb, ao * 255], 1).round().astype(np.uint8)
    return o


# ---------------------------------------------------------------- menggambar anggota badan
def _baris_tekstur(t, pal, lebar):
    """Satu baris pola kulit, dilebarkan/dirampingkan dari tengah tanpa warna baru."""
    n = len(t)
    if lebar == n:
        return [pal[c] for c in t]
    if lebar < n:
        buang = n - lebar; k = buang // 2
        q = t[k:n - (buang - k)]
        return [pal[c] for c in q]
    m = n // 2
    return [pal[c] for c in t[:m] + t[m] * (lebar - n) + t[m:]]


def ruas(L, a, b, tek, pal, tebal=True):
    """Gambar satu tulang dari a ke b. `tek` = pola tiap baris sepanjang tulang (depan di kanan)."""
    (x0, y0), (x1, y1) = a, b
    dx, dy = x1 - x0, y1 - y0
    p = math.hypot(dx, dy)
    if p < 0.3:
        return
    if abs(dy) >= abs(dx) * 0.95:                                 # mendekati tegak: baris demi baris
        s = 1 if dy > 0 else -1
        k = p / abs(dy) if tebal else 1
        ya, yb = (y0, y1) if dy > 0 else (y1, y0)
        for y in range(math.ceil(ya - 0.5), math.ceil(yb - 0.5)):
            t = (y + 0.5 - y0) / dy
            r = tek[min(len(tek) - 1, max(0, int(t * len(tek))))]
            if not r:
                continue
            w = min(len(r) + 2, bulat(len(r) * k))
            c = _baris_tekstur(r if s > 0 else r[::-1], pal, w)
            x = bulat(x0 + dx * t - w / 2)
            for i, q in enumerate(c):
                L.set(x + i, y, q)
    else:                                                         # mendekati mendatar: kolom demi kolom
        k = p / abs(dx) if tebal else 1
        xa, xb = min(x0, x1), max(x0, x1)
        for x in range(math.ceil(xa - 0.5), math.ceil(xb - 0.5)):
            t = (x + 0.5 - x0) / dx
            r = tek[min(len(tek) - 1, max(0, int(t * len(tek))))]
            if not r:
                continue
            w = min(len(r) + 2, bulat(len(r) * k))
            c = _baris_tekstur(r[::-1] if dx > 0 else r, pal, w)
            y = bulat(y0 + dy * t - w / 2)
            for i, q in enumerate(c):
                L.set(x, y + i, q)


def sendi(L, p, r, c):
    """Isi lubang di sendi yang menekuk (hanya piksel kosong)."""
    for y in range(int(p[1] - r) - 1, int(p[1] + r) + 2):
        for x in range(int(p[0] - r) - 1, int(p[0] + r) + 2):
            if math.hypot(x + 0.5 - p[0], y + 0.5 - p[1]) <= r and 0 <= y < L.px.shape[0] and 0 <= x < L.px.shape[1]:
                if L.px[y, x, 3] == 0:
                    L.set(x, y, c)


def poligon(L, pts, warna):
    """Poligon diuji di pusat piksel. `warna` = RGB atau fungsi(x, y) -> RGB."""
    P = np.array(pts, float)
    x0, y0 = np.floor(P.min(0)).astype(int); x1, y1 = np.ceil(P.max(0)).astype(int)
    for y in range(max(0, y0), min(L.px.shape[0], y1 + 1)):
        for x in range(max(0, x0), min(L.px.shape[1], x1 + 1)):
            if di_dalam(P, x + 0.5, y + 0.5):
                c = warna(x + 0.5, y + 0.5) if callable(warna) else warna
                if c is not None:
                    L.set(x, y, c)


def di_dalam(P, x, y):
    c = False; j = len(P) - 1
    for i in range(len(P)):
        (xi, yi), (xj, yj) = P[i], P[j]
        if (yi > y) != (yj > y) and x < (xj - xi) * (y - yi) / (yj - yi) + xi:
            c = not c
        j = i
    return c


def garis_px(L, a, b, warna, tebal=1):
    """Garis pixel-perfect; `warna` = RGB atau fungsi(t 0..1) -> RGB."""
    n = max(1, bulat(max(abs(b[0] - a[0]), abs(b[1] - a[1]))))
    for i in range(n + 1):
        t = i / n
        c = warna(t) if callable(warna) else warna
        if c is not None:
            L.set(bulat(a[0] + (b[0] - a[0]) * t - 0.5), bulat(a[1] + (b[1] - a[1]) * t - 0.5), c)


# ---------------------------------------------------------------- gerak
def lutut_ik(h, m, l1, l2, arah=1):
    dx, dy = m[0] - h[0], m[1] - h[1]
    d = min(math.hypot(dx, dy), (l1 + l2) * 0.999)
    d = max(d, abs(l1 - l2) + 0.1)
    b = math.atan2(dx, dy)
    c = max(-1, min(1, (l1 * l1 + d * d - l2 * l2) / (2 * l1 * d)))
    s = b + arah * math.acos(c)
    return h[0] + l1 * math.sin(s), h[1] + l1 * math.cos(s)


class Jalan:
    """Pose tiap frame dari rekaman manusia, dalam piksel. Telapak yang menapak mundur tepat 1 px per frame."""
    def __init__(s, gaya, N, pinggul, kaki, naikturun=2.0, angkat=1.0, laju=1, tumit=1.6, bola=3.0, mata=2.0):
        g = GERAK[gaya]; s.N = N; s.laju = laju
        S = {k: np.array(v) for k, v in g["sendi"].items()}
        F = len(S["pinggang"])
        t = np.arange(N) * F / N
        def di(v, geser=0):
            x = np.concatenate([v, v[:1]])
            return np.interp((t + geser * F) % F, np.arange(F + 1), x)
        s.di, s.S = di, S
        sx = N * laju / g["langkah"]                              # piksel per satuan panjang tungkai (mendatar)
        s.sx, s.sy = sx, pinggul / S["kaR"][:, 1].mean()
        y = S["pinggang"][:, 1] - S["pinggang"][:, 1].mean()
        s.bob = -di(y) * s.sy * naikturun                         # + = turun
        s.maju = di(S["pinggang"][:, 0]) * sx
        s.goyang = di(S["pinggang"][:, 2]) * s.sy
        a, j = S["maR"], S["jaR"]
        p = np.degrees(np.arctan2(j[:, 1] - a[:, 1], j[:, 0] - a[:, 0]))
        p = np.minimum(p - np.median(p[10:34]), 27)               # jari tidak mendongak berlebihan saat tumit menyentuh
        s.sudut_kaki, s.mata = {}, {}
        vj = (np.gradient(np.concatenate([j[-3:], j, j[:3]])[:, 0])[3:-3] * F + g["langkah"])
        lepas = next(i for i in range(int(.5 * F), F) if abs(vj[i]) > 0.8 or j[i, 1] > 0.09) / F
        s.lepas = lepas
        dasar = np.median(a[12:30, 1])
        for sisi, geser in (("R", 0.0), ("L", 0.5)):
            fase = (np.arange(N) / N + geser) % 1
            sud = di(p, geser)
            x_m, y_m = di(a[:, 0], geser) * sx, (di(a[:, 1], geser) - dasar) * s.sy * angkat
            # titik tumit di tanah: x0 - fase*N*laju, dibulatkan sekali supaya langkahnya tepat 1 px
            x0 = bulat(np.interp(0.25, np.arange(F) / F, a[:, 0]) * sx + 0.25 * N * laju - tumit)
            pos, ang = [], []
            def tapak(f, q):
                hx = x0 - f * N * laju
                r = math.radians(q)
                if q > 2:                                         # tumit jadi poros
                    return hx + tumit * math.cos(r) - mata * math.sin(r), tumit * math.sin(r) + mata * math.cos(r) - mata
                if q < -2:                                        # bola kaki jadi poros
                    bx = hx + tumit + bola
                    return bx - bola * math.cos(r) - mata * math.sin(r), -bola * math.sin(r) + mata * math.cos(r) - mata
                return hx + tumit, 0.0
            fl = lepas
            xl, yl = tapak(fl, float(np.interp(fl, np.arange(F) / F, p)))
            xs, ys = tapak(0.0, float(p[0]))
            xs += 0.0
            ml = float(np.interp(fl, np.arange(F) / F, a[:, 0])) * sx, float(np.interp(fl, np.arange(F) / F, a[:, 1]) - dasar) * s.sy * angkat
            ms = a[0, 0] * sx, (a[0, 1] - dasar) * s.sy * angkat
            for f, q, xm, ym in zip(fase, sud, x_m, y_m):
                if f <= fl:
                    xx, yy = tapak(f, q)
                else:
                    u = (f - fl) / (1 - fl)
                    xx = xm + (xl - ml[0]) * (1 - u) + (xs - ms[0]) * u
                    yy = ym + (yl - ml[1]) * (1 - u) + (ys - ms[1]) * u
                    yy = max(yy, 0.0)
                pos.append((xx, yy)); ang.append(q)
            s.mata[sisi] = pos; s.sudut_kaki[sisi] = ang
        def sud(u, v):
            q = S[v] - S[u]
            return np.degrees(np.arctan2(q[:, 0], -q[:, 1]))
        s.lengan = {k: di(sud("ba" + k, "si" + k)) for k in "RL"}
        s.siku = {k: di(sud("si" + k, "ta" + k)) - s.lengan[k] for k in "RL"}
        q = S["leher"] - S["pinggang"]
        s.condong = di(np.degrees(np.arctan2(q[:, 0], q[:, 1])))
        b = S["baR"][:, 0] - S["baL"][:, 0]
        s.putar = di(b / max(1e-6, np.ptp(b)))                    # -0.5..0.5: bahu dekat maju/mundur
        s.fase = {"R": np.arange(N) / N, "L": (np.arange(N) / N + 0.5) % 1}


# ---------------------------------------------------------------- fisika tali / kain
def tali(N, jangkar, panjang, arah0, g=0.55, angin=lambda i, m: (0, 0), redam=0.90, putaran=8, sub=6, kaku=0.0, bentuk=None):
    """Rantai titik (Verlet). `jangkar(i)` = titik gantung pada frame i (float, periodik N).
    `bentuk` = sudut istirahat tiap ruas; `kaku` menariknya kembali ke bentuk itu. Hasil: N x M x 2, sudah periodik."""
    M = len(panjang) + 1
    x, y = jangkar(0.0)
    P = [np.array([x, y], float)]
    for m, l in enumerate(panjang):
        q = (bentuk[m] if bentuk is not None else arah0)
        P.append(P[-1] + l * np.array([math.sin(q), math.cos(q)]))
    P = np.array(P); Q = P.copy(); hasil = None
    dt = 1 / sub
    for c in range(putaran):
        rek = []
        for i in range(N):
            rek.append(P.copy())
            for k in range(sub):
                f = i + k * dt
                v = (P - Q) * redam ** dt
                Q = P.copy()
                acc = np.zeros_like(P); acc[:, 1] += g
                for m in range(1, M):
                    w = angin(f, m / (M - 1)); acc[m, 0] += w[0]; acc[m, 1] += w[1]
                if kaku and bentuk is not None:
                    J = np.array(jangkar(f + dt)); T = [J]
                    for m, l in enumerate(panjang):
                        T.append(T[-1] + l * np.array([math.sin(bentuk[m]), math.cos(bentuk[m])]))
                    acc += kaku * (np.array(T) - P)
                P = P + v + acc * dt * dt
                P[0] = jangkar(f + dt)
                for _ in range(8):
                    for m in range(1, M):
                        d = P[m] - P[m - 1]; e = math.hypot(*d) or 1e-6; z = d * (e - panjang[m - 1]) / e
                        if m == 1:
                            P[m] -= z
                        else:
                            P[m] -= z / 2; P[m - 1] += z / 2
        rek = np.array(rek)
        if hasil is not None and np.abs(rek - hasil).max() < 0.02:
            hasil = rek; break
        hasil = rek
    return hasil


def pegas(target, k=0.35, redam=0.72, putaran=10):
    """Benda yang mengikuti dengan pegas: tertinggal, lalu melewati sedikit, lalu diam. Periodik."""
    t = np.asarray(target, float); N = len(t); x = t[0].copy() if t.ndim > 1 else float(t[0]); v = x * 0.0
    for _ in range(putaran):
        o = []
        for i in range(N):
            v = (v + k * (t[i] - x)) * redam; x = x + v; o.append(x if t.ndim == 1 else x.copy())
    return np.array(o)


# ---------------------------------------------------------------- keluaran
def besar(f, k):
    return Image.fromarray(f).resize((f.shape[1] * k, f.shape[0] * k), Image.NEAREST)


def lembar(fs, skala=6, kolom=8, latar=(120, 125, 140, 255), tanah=None):
    h, w = fs[0].shape[:2]
    s = Image.new("RGBA", (kolom * (w + 2) * skala, math.ceil(len(fs) / kolom) * (h + 2) * skala), latar)
    for i, f in enumerate(fs):
        X, Y = i % kolom * (w + 2) * skala, i // kolom * (h + 2) * skala
        if tanah is not None:
            s.paste((90, 95, 110, 255), (X, Y + tanah * skala, X + w * skala, Y + tanah * skala + 2))
        s.alpha_composite(besar(f, skala), (X, Y))
    return s


# ---------------------------------------------------------------- telapak kaki
def telapak(L, a, sudut, menapak, warna, tumit=1.6, bola=3.0, ujung=4.6, mata=2.0, tebal=1.3, tinggi_ujung=1.3):
    """Sepatu/telapak dari samping. a = mata kaki di layar. sudut + = jari naik (tumit menyentuh).
    Saat mendorong, jari tetap rata di lantai dan hanya tumit yang naik, seperti kaki sungguhan."""
    r = math.radians(sudut)
    rj = 0.0 if (menapak and sudut < 0) else r
    def tr(x, y, q=r, o=(0, 0)):
        x, y = x - o[0], y - o[1]
        return o[0] + x * math.cos(q) - y * math.sin(q), o[1] + x * math.sin(q) + y * math.cos(q)
    b0 = tr(bola, -mata); b1 = tr(bola, -mata + tinggi_ujung + 0.5)
    def jari(x, y):
        dx, dy = x - bola, y + mata
        return b0[0] + dx * math.cos(rj) - dy * math.sin(rj), b0[1] + dx * math.sin(rj) + dy * math.cos(rj)
    pts = [tr(-tebal, 0.6), tr(-tumit, -mata + 0.6), tr(-tumit + 0.35, -mata), b0,
           jari(ujung - 0.2, -mata), jari(ujung, -mata + tinggi_ujung * 0.55), jari(ujung - 0.7, -mata + tinggi_ujung),
           b1, tr(tebal, 0.6)]
    P = [(a[0] + x, a[1] - y) for x, y in pts]
    def w(x, y):
        X, Y = x - a[0], a[1] - y
        lx = X * math.cos(r) + Y * math.sin(r); ly = -X * math.sin(r) + Y * math.cos(r)
        if rj != r and lx > bola:
            ly = Y - (b0[1]) - mata if False else (Y - b0[1]) - mata
        return warna(lx, ly + mata)
    poligon(L, P, w)
    return P
