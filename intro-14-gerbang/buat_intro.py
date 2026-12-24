"""Intro 13 Gerbang Arunika: 100 frame, 30 fps (3,33 detik), 1920x1080.

    python3 intro-13-gerbang/buat_intro.py          (butuh numpy, pillow, numba, ffmpeg, gifsicle, img2webp)

Yang digambar kode ini: gerbang emas, cahaya, serpihan, debu, dan panggung pratinjau. Hero tidak digambar di sini;
semua frame heronya diambil dari berkas yang sudah ada di repo (lihat hero.py) dan hanya diatur letak dan waktunya.

Fisika: satu gravitasi (G) untuk semua yang jatuh; hero terbang dan Spider-Man memakai pegas teredam yang
posisi dan kecepatannya menyambung mulus; serpihan dan debu memakai gravitasi + hambatan udara.
"""
import json
import math
import shutil
import subprocess
import sys
from dataclasses import dataclass, field
from multiprocessing import Pool
from pathlib import Path

import numba as nb
import numpy as np
from PIL import Image

import hero as berkas
from gerbang import (AMB0, AMB1, BAYER, GLD0, GLD1, HOT, LAMA_TUTUP, PAL, Gerbang, bukaan, clamp, gambar, halus, sumbu)

DI = Path(__file__).resolve().parent
N, FPS = 100, 30
VX, VY, W, H = -12, 78, 384, 216    # jendela 16:9 di koordinat gambar asli (362x294)
LANTAI = 240
SILUET = (150, 78, 8)               # hero yang masih di balik cahaya: tembaga hangat
G = 480.0                           # gravitasi, piksel/detik^2
SELESAI = 92                        # mulai frame ini semua hero persis di pose dan letak aslinya

# nama, gerak, pose gerbang, (pusat x, y), a, b, arah, mulai buka, mulai keluar
ADEGAN = [
    ("doctor-strange", "turun", "H", (189.5, 121), 37, 9, 1, 0.5, 46),
    ("thor", "jalan", "V", (197, None), 14, 32, -1, 1.9, 19),
    ("hulk", "jatuh", "H", (211.5, 163), 26, 8, 1, 3.3, 36),
    ("falcon", "turun", "H", (115.5, 108), 39, 9, 1, 4.7, 28),
    ("captain-america", "jalan", "V", (103, None), 12, 27, 1, 6.1, 21),
    ("spider-man", "ayun", "H", (260, 141), 27, 8, 1, 7.5, 60),
    ("iron-man", "jatuh", "H", (261, 201), 20, 7, 1, 8.9, 32),
    ("war-machine", "terbang", "V", None, 12, 27, -1, 10.3, 24),
    ("black-widow", "jatuh", "H", (295.5, 182), 20, 7, 1, 11.7, 47),
    ("vision", "turun", "H", (320.5, 121), 27, 8, 1, 13.1, 54),
    ("scarlet-witch", "jalan", "V", (46, None), 14, 33, 1, 14.5, 27),
    ("black-panther", "jalan", "V", (347, None), 12, 26, -1, 15.9, 36),
    ("hawkeye", "jalan", "V", (12, None), 12, 26, 1, 17.3, 34),
]
MIRING = {"war-machine": .49}
# jalan: klip penutup, sel terakhir yang dipakai sebelum pose asli, dan kecepatan putar (1 = 30 gambar/detik)
LANGKAH = {"captain-america": ("henti", 33, 1.1), "black-panther": ("henti", 41, 1.1), "hawkeye": ("henti", 40, 1.25),
           "thor": ("jalan", 26, 1.45), "scarlet-witch": ("henti", 30, 1.42)}
LAJU_KIBAR = {"vision": (16, 95), "falcon": (25, 170), "doctor-strange": (17, 95)}     # sel "turun" paling jauh, pada kecepatan sekian
PEGAS = {"doctor-strange": (5.0, .78, 45), "falcon": (7.6, .50, 110), "vision": (6.0, .66, 55), "war-machine": (7.0, .62, 80),
         }
MENDARAT = {"hulk": 18, "iron-man": 4, "black-widow": 16}      # lama klip "tapak" sebelum pose asli
V_JATUH = 70.0
SPIDER = (0, 0)                     # geser sel "jatuh" supaya kepalanya menyambung ke pose asli
DEPAN = ("doctor-strange", "falcon", "spider-man", "vision", "war-machine")     # bayangannya di lantai depan


# ---------------------------------------------------------------- peran dan lintasan
@dataclass
class Peran:
    h: berkas.Hero
    gerak: str
    g: Gerbang
    gx: float
    gy: float
    phi: float
    nx: float
    ny: float
    mulai: float
    no: int
    D: float = 0.0                  # jarak tempuh dari "ujung depan menyentuh garis gerbang" ke letak akhir
    qmin: float = 0.0
    keluar: float = 0.0             # frame saat seluruh badan sudah di luar
    napak: float = field(default=1e9)
    langkah: list = field(default_factory=list)     # hero yang berjalan: (sel, jarak ke letak akhir) per 1/30 detik klip
    laju: float = 1.0

    @property
    def lama(self):
        return len(self.langkah) / self.laju


def lembut(x):
    """0..1 dengan kecepatan dan percepatan nol di kedua ujung (kuintik)."""
    x = clamp(x)
    return x * x * x * (x * (6 * x - 15) + 10)


def pegas_dari(s, x0, v0, w, z):
    """Pegas teredam menuju 0 dari letak x0 dan kecepatan v0. Kembali (letak, kecepatan)."""
    wd = w * math.sqrt(1 - z * z)
    B = (v0 + z * w * x0) / wd
    e = math.exp(-z * w * s)
    c, q = math.cos(wd * s), math.sin(wd * s)
    x = e * (x0 * c + B * q)
    return x, -z * w * x + e * wd * (B * c - x0 * q)


def rute(h, D):
    """Putaran jalan lalu berhenti, disusun mundur dari pose akhir. Geserannya dari HeroMoveData.kt: telapak tidak meluncur."""
    akhir, batas, laju = LANGKAH[h.nama]
    jl, pj = h.klip("jalan")
    if akhir == "jalan":
        ekor, x = jl[:batas], jl[batas][1]
    else:
        ekor, x = h.klip(akhir)
        x = ekor[min(batas, len(ekor) - 1)][1]
        ekor = ekor[:batas]
    out = [(c, q - x) for c, q in ekor]
    x += h.meta[akhir]["masuk"] if akhir != "jalan" else 0
    n = len(jl)
    i = n - 1
    dasar = -x - pj
    while out[0][1] > -D:
        out.insert(0, (jl[i][0], dasar + jl[i][1]))
        i -= 1
        if i < 0:
            i, dasar = n - 1, dasar - pj
    return out, laju


def lama_jatuh(D):
    return (-V_JATUH + math.sqrt(V_JATUH ** 2 + 2 * G * D)) / G


def maju(p, t):
    """(letak, kecepatan) di sepanjang arah keluar: -D = baru menyentuh gerbang, 0 = letak akhir."""
    s = (t - p.mulai) / FPS
    k = p.h.nama
    if p.gerak == "jalan":
        i = math.floor((t - p.mulai) * p.laju + 1e-6)
        if i < 0:
            return p.langkah[0][1] + i * .8, 0.0
        if i >= len(p.langkah):
            return 0.0, 0.0
        return p.langkah[i][1], 24.0 * p.laju if p.langkah[i][1] < 0 else 0.0
    if p.gerak in ("jatuh", "ayun"):
        if s <= 0:
            return -p.D + V_JATUH * s, V_JATUH
        tl = lama_jatuh(p.D)
        if s < tl:
            return -p.D + V_JATUH * s + G * s * s / 2, V_JATUH + G * s
        if p.gerak == "jatuh":
            return 0.0, 0.0
        x, v = pegas_dari(s - tl, 0.0, V_JATUH + G * tl, 15.0, .27)     # jaring menegang tepat di letak akhirnya
        return x * (1 - lembut((t - 82) / (SELESAI - 82))), v
    w, z, v0 = PEGAS[k]
    if s <= 0:
        return -p.D + max(v0, 30) * s, v0
    x, v = pegas_dari(s, -p.D, v0, w, z)
    return x * (1 - lembut((t - 80) / (SELESAI - 80))), v


def melayang(p, t):
    """Naik-turun halus hero yang tidak menginjak lantai; nol sebelum keluar dan nol lagi di pose akhir."""
    if p.gerak not in ("turun", "terbang"):
        return 0.0
    env = lembut((t - p.keluar - 2) / 14) * (1 - lembut((t - 74) / (SELESAI - 74)))
    return 1.7 * math.sin(2 * math.pi * (t - p.keluar) / 36 + p.no) * env


def sikap(p, t):
    """Pilih sel (berkas repo) untuk saat t: (rgba, dx, dy, geser_x, geser_y)."""
    h, k = p.h, p.h.nama
    s, v = maju(p, t)
    ox, oy = p.nx * s, p.ny * s + melayang(p, t)
    if t >= SELESAI:
        return (*h.dasar, 0.0, 0.0)
    if p.gerak == "jalan":
        i = max(0, math.floor((t - p.mulai) * p.laju + 1e-6))
        return (*(h.gambar(p.langkah[i][0]) if i < len(p.langkah) else h.dasar), ox, oy)
    if p.gerak == "jatuh":
        if t < p.napak:             # udara: separuh kedua loncatan, kaki terjulur mencari lantai
            u = clamp((t - p.mulai) / (p.napak - p.mulai))
            q = h.meta["udara"]["sel"]
            return (*h.gambar(q[min(len(q) - 1, int(4 + u * (len(q) - 4)))]), ox, oy)
        r = int(t - p.napak)
        q = h.klip("tapak")[0]
        return (*(h.gambar(q[min(r, len(q) - 1)][0]) if r < MENDARAT[k] else h.dasar), ox, oy)
    if p.gerak == "ayun":
        if t < p.napak - 1:
            q = h.klip("jatuh")[0]
            img, dx, dy = h.gambar(q[max(0, int(t - p.mulai)) % len(q)][0])
            return img, dx + SPIDER[0], dy + SPIDER[1], ox, oy
        return (*h.dasar, ox, oy)
    akhir = SELESAI - (p.no * 5 % 8)
    if k in LAJU_KIBAR:             # makin kencang turunnya, makin mengembang jubahnya dan makin terlipat sayapnya
        j, vmax = LAJU_KIBAR[k]
        n = j
        for q in range(int(p.mulai) + 1, int(t) + 1):       # paling banyak 2 sel per frame: sayap dan kain tidak melompat
            n += clamp(round(j * lembut(max(maju(p, q)[1], 0) / vmax) ** .8) - n, -2, 2)
        if n > 0:
            return (*h.gambar(h.meta["turun"]["sel"][n], "turun"), ox, oy)
    if t >= akhir:
        return (*h.dasar, ox, oy)
    q = h.meta["layang"]["sel"]
    return (*h.gambar(q[int(t - akhir) % len(q)]), ox, oy)


def goyang(p, t):
    """Gerbang mengambang, bergoyang, dan tersentak balik (aksi-reaksi) waktu hero lewat, lalu mengendap."""
    tegak = p.g.pose == "V" and not p.phi
    y = (.7 if tegak else 1.8) * math.sin(2 * math.pi * t / 38 + p.no * 1.7) - (.7 if tegak else 0)
    s = (t - p.mulai) / FPS
    r = (1.6 if tegak else 4.2) * math.exp(-4.2 * s) * math.sin(11 * s) if s > 0 else 0.0
    return -p.nx * r, y - p.ny * r


def susun(H):
    out = []
    for no, (k, gerak, pose, pusat, a, b, arah, buka, mulai) in enumerate(ADEGAN):
        h, phi = H[k], MIRING.get(k, 0.0)
        g = Gerbang(k, pose, a, b, arah, buka, 1e9, fase=.37 * no)
        nx, ny = (math.cos(phi) * arah, math.sin(phi) * arah) if pose == "V" else (0.0, 1.0)
        ys, xs = np.nonzero(h.dasar[0][..., 3] > 24)
        X, Y = xs + h.x + .5, ys + h.y + .5
        if pusat is None:           # gerbang miring: tepat di ujung belakang hero, sejajar arah terbangnya
            mx, my = X.mean(), Y.mean()
            q = (X - mx) * nx + (Y - my) * ny
            gx, gy = mx + nx * (q.min() - 2), my + ny * (q.min() - 2)
        else:
            gx, gy = pusat[0], pusat[1] if pusat[1] else LANTAI + 1.5 - b
        q = (X - gx) * nx + (Y - gy) * ny
        p = Peran(h, gerak, g, gx, gy, phi, nx, ny, mulai, no, D=float(q.max() + .5), qmin=float(q.min() - .5))
        if gerak == "jalan":
            p.langkah, p.laju = rute(h, p.D + 4)
        t = float(mulai)
        while maju(p, t)[0] < -p.qmin - .01 and t < N:
            t += .1
        p.keluar = t
        g.tutup = t + .6
        if gerak in ("jatuh", "ayun"):
            p.napak = mulai + lama_jatuh(p.D) * FPS
        out.append(p)
    return out


# ---------------------------------------------------------------- serpihan emas dan debu
EMAS = (HOT, PAL, GLD1, GLD0, AMB1, AMB0)
DEBU = ((236, 222, 204), (214, 197, 184), (184, 166, 164), (150, 134, 146), (120, 106, 126), (104, 90, 116))


def serpihan(adegan):
    rng = np.random.default_rng(13)
    P = []

    def emas(t, x, y, vx, vy, umur, besar=1.0):
        P.append((t, x, y, vx, vy, umur, besar, rng.uniform(0, 6.28), rng.uniform(7, 15), rng.uniform(1, 5),
                  LANTAI + rng.uniform(2, 20), 230.0, 2.4, 0))

    def debu(t, x, y, vx, vy, umur, besar=1.0):
        P.append((t, x, y, vx, vy, umur, besar, rng.uniform(0, 6.28), 0.0, 0.0, y + 2, 55.0, 5.0, 1))

    for p in adegan:
        g, h = p.g, p.h
        for _ in range(11):         # cincin mengembang
            th, v = rng.uniform(0, 6.28), rng.uniform(35, 105)
            emas(g.buka + rng.uniform(3, 6.5), p.gx + math.cos(th) * g.a * .8, p.gy + math.sin(th) * g.b * .8,
                 math.cos(th) * v, math.sin(th) * v * .8 - 28, rng.uniform(14, 27), rng.choice([1, 1, 1.5]))
        t = p.mulai
        while t < p.keluar:         # terseret keluar bersama hero
            u = rng.uniform(-.42, .42)
            lebar = h.h if g.pose == "V" else h.w
            _, v = maju(p, t)
            cx, cy = (p.gx, h.y + h.h * (.5 + u)) if g.pose == "V" and not p.phi else (p.gx - p.ny * u * lebar, p.gy + p.nx * u * lebar)
            q = .55 * v + rng.normal(18, 16)
            emas(t, cx, cy, p.nx * q + rng.normal(0, 14), p.ny * q + rng.normal(-14, 14), rng.uniform(12, 24), rng.choice([1, 1, 1.5]))
            t += 1.0
        for _ in range(12):         # gerbang menutup
            th, v = rng.uniform(0, 6.28), rng.uniform(20, 85)
            sp = rng.uniform(-.6, .6)
            emas(g.tutup + rng.uniform(5.5, 8), p.gx + (0 if g.pose == "V" else sp * g.a), p.gy + (sp * g.b if g.pose == "V" else 0),
                 math.cos(th) * v, math.sin(th) * v * .7 - 40, rng.uniform(12, 22), rng.choice([1, 1, 1.5, 2]))
        if p.gerak == "jatuh":      # debu tersibak ke kiri dan kanan telapak
            n, kuat = {"hulk": (34, 190), "iron-man": (18, 140), "black-widow": (10, 95)}[h.nama]
            for i in range(n):
                sg = -1 if i % 2 else 1
                debu(p.napak + rng.uniform(0, 1.2), h.x + h.w / 2 + sg * rng.uniform(.25, .5) * h.w, LANTAI + rng.uniform(-1, 3),
                     sg * rng.uniform(.25, 1) * kuat, -rng.uniform(.05, .42) * kuat, rng.uniform(11, 23), rng.choice([1, 1.5, 2, 2, 2.5]))
        if p.gerak == "jalan":
            for i in range(1, 9):
                tt = p.mulai + i * 14 / p.laju
                if tt > p.mulai + p.lama:
                    break
                for _ in range(3):
                    debu(tt, h.x + h.w / 2 + p.nx * maju(p, tt)[0] + rng.uniform(-9, 9), LANTAI + rng.uniform(0, 2),
                         -p.nx * rng.uniform(8, 34), -rng.uniform(4, 16), rng.uniform(7, 12))
    return P


def letak(q, t):
    t0, x, y, vx, vy, umur, besar, fs, om, amp, lantai, g, K, jenis = q
    s = (t - t0) / FPS
    e = 1 - math.exp(-K * s)
    px = x + vx / K * e + amp * (math.sin(om * s + fs) - math.sin(fs)) * min(1, 3 * s)
    py = y + (vy - g / K) / K * e + g / K * s
    return px, min(py, lantai), py >= lantai, abs(math.cos(om * s * 1.7 + fs))


# ---------------------------------------------------------------- menempel lapisan
@nb.njit(cache=True)
def _campur(d, r, g, b, a):
    if a <= 0:
        return
    da = int(d[3])
    if a >= 255 or da == 0:
        d[0], d[1], d[2], d[3] = r, g, b, min(a, 255)
        return
    oa = a * 255 + da * (255 - a)
    w = da * (255 - a)
    d[0] = (r * a * 255 + int(d[0]) * w + oa // 2) // oa
    d[1] = (g * a * 255 + int(d[1]) * w + oa // 2) // oa
    d[2] = (b * a * 255 + int(d[2]) * w + oa // 2) // oa
    d[3] = (oa + 127) // 255


@nb.njit(cache=True)
def tempel(dst, src, X0, Y0, s, kali, batas, arah):
    """Perbesar s kali (nearest) lalu tempel. kali = 256: alpha asli. arah != 0: hanya sisi X tertentu dari batas."""
    for i in range(src.shape[0]):
        for j in range(src.shape[1]):
            a = int(src[i, j, 3])
            if a == 0:
                continue
            a = (a * kali) >> 8
            if a == 0:
                continue
            for Y in range(max(0, Y0 + i * s), min(dst.shape[0], Y0 + (i + 1) * s)):
                for X in range(max(0, X0 + j * s), min(dst.shape[1], X0 + (j + 1) * s)):
                    if arah != 0 and (X + .5 - batas) * arah < 0:
                        continue
                    _campur(dst[Y, X], int(src[i, j, 0]), int(src[i, j, 1]), int(src[i, j, 2]), a)


@nb.njit(cache=True)
def tempel_hero(dst, src, X0, Y0, s, gx, gy, nx, ny, potong, wa, wb, ca, sa, siluet, gelap):
    """Hero dipotong garis gerbang; yang belum melintas hanya tampak sebagai siluet di dalam jendela gerbang."""
    for i in range(src.shape[0]):
        for j in range(src.shape[1]):
            a = int(src[i, j, 3])
            if a == 0:
                continue
            for Y in range(max(0, Y0 + i * s), min(dst.shape[0], Y0 + (i + 1) * s)):
                for X in range(max(0, X0 + j * s), min(dst.shape[1], X0 + (j + 1) * s)):
                    dx, dy = (X + .5) / s - gx, (Y + .5) / s - gy
                    if not potong or dx * nx + dy * ny > 0:
                        _campur(dst[Y, X], int(src[i, j, 0]), int(src[i, j, 1]), int(src[i, j, 2]), a)
                    elif siluet > 0 and a > 200:
                        u, v = (dx * ca + dy * sa) / wa, (-dx * sa + dy * ca) / wb
                        if u * u + v * v < 1:
                            _campur(dst[Y, X], gelap[0], gelap[1], gelap[2], siluet)


@nb.njit(cache=True)
def sinari(dst, src, X0, Y0, s, gx, gy, nx, ny, panas, g1, g2):
    """Lapisan cahaya terpisah di atas hero: garis terang tepat di garis lintas, meredup dalam 7 piksel."""
    for i in range(src.shape[0]):
        for j in range(src.shape[1]):
            if src[i, j, 3] <= 200:
                continue
            for Y in range(max(0, Y0 + i * s), min(dst.shape[0], Y0 + (i + 1) * s)):
                for X in range(max(0, X0 + j * s), min(dst.shape[1], X0 + (j + 1) * s)):
                    q = ((X + .5) / s - gx) * nx + ((Y + .5) / s - gy) * ny
                    if 0 < q < 7:
                        c = g1 if q < 1.2 else g2
                        _campur(dst[Y, X], int(c[0]), int(c[1]), int(c[2]), int(255 * (1 - q / 7) ** 2 * panas))


@nb.njit(cache=True)
def kotak(dst, X0, Y0, w, h, r, g, b, a):
    for Y in range(max(0, Y0), min(dst.shape[0], Y0 + h)):
        for X in range(max(0, X0), min(dst.shape[1], X0 + w)):
            _campur(dst[Y, X], r, g, b, a)


@nb.njit(cache=True)
def tempel_jaring(dst, src, jx, jy, vx, vy, s, dy, jarak, buka):
    """Jaring asli, ditarik mengikuti tangan: ujung jauhnya tetap, ujung tangannya turun dy piksel."""
    for Y in range(dst.shape[0]):
        yw = (Y + .5) / s + vy
        for X in range(dst.shape[1]):
            j = int(math.floor((X + .5) / s + vx)) - jx
            if j < 0 or j >= src.shape[1]:
                continue
            atas = 0.0 if j + jx < 260 else 71.0        # titik tetap di gambar asli: (163,0) dan (361,71)
            i = int(math.floor(atas + (yw - atas) * (150 - atas) / (150 + dy - atas))) - jy
            if 0 <= i < src.shape[0] and src[i, j, 3] and jarak[i, j] <= buka:
                _campur(dst[Y, X], int(src[i, j, 0]), int(src[i, j, 1]), int(src[i, j, 2]), int(src[i, j, 3]))


# ---------------------------------------------------------------- satu frame
_C = {}


def siap():
    if not _C:
        A = berkas.muat()
        ad = susun(A)
        jr, jx, jy = A["spider-man"].lain["jaring"]
        jarak = np.full(jr.shape[:2], 9.0)
        yy, xx = np.nonzero(jr[..., 3])
        for kiri, tx in ((True, 239), (False, 283)):
            m = (xx + jx < 260) == kiri
            jarak[yy[m], xx[m]] = np.hypot(xx[m] + jx - tx, yy[m] + jy - 150) / 90
        _C.update(H=A, ad=ad, sp=serpihan(ad), jaring=(jr, jx, jy, jarak))
    return _C


def genangan(F, S, x, y, a, b, alpha, warna=GLD1):
    """Pantulan cahaya gerbang di lantai: elips bertingkat."""
    if alpha <= .02:
        return
    jx, jy = int(a + 2), int(b + 2)
    yy, xx = np.mgrid[-jy:jy, -jx:jx]
    r2 = ((xx + .5) / a) ** 2 + ((yy + .5) / b) ** 2
    lay = np.zeros(r2.shape + (4,), np.uint8)
    lay[..., :3] = warna
    lay[..., 3] = np.floor(np.clip(1 - r2, 0, 1) * 7 + BAYER[yy % 4, xx % 4]) / 7 * 150 * alpha
    tempel(F, lay, round((x - VX - jx) * S), round((y - VY - jy) * S), S, 256, 0, 0)


def gelombang(F, S, x, y, R, alpha):
    """Cincin cahaya tipis yang merambat di lantai dari titik hero menapak."""
    jx, jy = int(R + 3), int(R * .24 + 3)
    yy, xx = np.mgrid[-jy:jy, -jx:jx]
    di = np.hypot((xx + .5) / R, (yy + .5) / (R * .24)) < 1
    inti = di.copy()                # garis tepi 1 piksel yang selalu tersambung
    inti[1:] &= di[:-1]; inti[:-1] &= di[1:]; inti[:, 1:] &= di[:, :-1]; inti[:, :-1] &= di[:, 1:]
    lay = np.zeros(di.shape + (4,), np.uint8)
    lay[..., :3] = PAL
    lay[..., 3] = np.where(di & ~inti, int(215 * alpha), np.where(inti, int(34 * alpha), 0))
    tempel(F, lay, round((x - VX - jx) * S), round((y - VY - jy) * S), S, 256, 0, 0)


def frame(t, S):
    """Satu frame transparan (RGBA) pada S piksel layar per piksel sprite."""
    c = siap()
    F = np.zeros((H * S, W * S, 4), np.uint8)
    st = []
    for p in c["ad"]:
        gx, gy = goyang(p, t)
        st.append((p, p.gx + gx, p.gy + gy, bukaan(p.g, t), maju(p, t)))

    # 1. cahaya gerbang di lantai
    for p, gx, gy, o, _ in st:
        if o:
            kuat = clamp(o[2] / 7) * (1 - halus(o[3] / LAMA_TUTUP))
            depan = p.h.nama in DEPAN
            tinggi = max(0.0, LANTAI - gy - (p.g.b if p.g.pose == "V" else 0))
            genangan(F, S, gx, 272 if depan else LANTAI + 5, (p.g.a if p.g.pose == "H" else 24) + 5, 8 if depan else 9, kuat * (.9 - tinggi / 240) * (.40 if depan else 1))

    # 2. bayangan asli: ikut pemiliknya, menipis kalau pemiliknya masih tinggi
    for p, gx, gy, o, (s, v) in st:
        if t <= p.mulai:
            continue
        b, bx, by = p.h.lain["bayangan"]
        k, batas, sisi = 1.0, 0.0, 0
        if p.g.pose == "V" and not p.phi:
            batas, sisi = ((gx - VX) * S, int(p.g.arah)) if t < p.keluar else (0.0, 0)
        elif s < 0:
            k = clamp((s + p.D) / max(p.D - p.qmin, 1)) * (1 - .5 * clamp(-s / 60))
        tempel(F, b, round((bx + p.nx * s - VX) * S), (by - VY) * S, S, 256 if t >= SELESAI else int(256 * k), batas, sisi)
    sm = next(q for q in st if q[0].h.nama == "spider-man")
    tj = t - (sm[0].napak - 3.4)    # jaring ditembakkan sebelum ia sampai di titik gantungnya
    if tj > 0:
        b, bx, by = sm[0].h.lain["bayangan_jaring"]
        tempel(F, b, (bx - VX) * S, (by - VY) * S, S, 256 if tj >= 12 else int(256 * tj / 12), 0, 0)

    # 3. gelombang cahaya di lantai saat menapak
    for p, *_ in st:
        r = t - p.napak
        if p.gerak == "jatuh" and 0 < r < 13:
            R = {"hulk": 58, "iron-man": 40, "black-widow": 30}[p.h.nama]
            gelombang(F, S, p.h.x + p.h.w / 2, LANTAI + 1, 8 + (R - 8) * (1 - (1 - r / 13) ** 2.4), (1 - r / 13) ** 1.3)

    # 4. gerbang dan hero: kelompok lantai dulu, lalu kelompok terbang di depannya
    for depan in (False, True):
        kel = [q for q in st if (q[0].h.nama in DEPAN) == depan]
        for p, gx, gy, o, _ in kel:
            if o:
                riuh = lembut((t - p.mulai + 3) / 5) * (1 - lembut((t - p.keluar) / 6))
                bel, dep, x0, y0 = gambar(p.g, t, p.phi, riuh)
                for lay in (bel, dep):
                    tempel(F, lay, round((gx - VX) * S) + x0 * S, round((gy - VY) * S) + y0 * S, S, 256, 0, 0)
        if depan and tj > 0:
            jr, jx, jy, jarak = c["jaring"]
            tempel_jaring(F, jr, jx, jy, VX, VY, S, maju(sm[0], t)[0], jarak, lembut(tj / 5) * 1.05 if tj < 5 else 8.0)
        for p, gx, gy, o, _ in kel:
            if t < p.mulai - 8:
                continue
            img, dx, dy, ox, oy = sikap(p, t)
            X0, Y0 = round((p.h.x + dx + ox - VX) * S), round((p.h.y + dy + oy - VY) * S)
            wa, wb = sumbu(p.g, t) or (3.0, 3.0)
            pot = t < p.keluar
            tempel_hero(F, img, X0, Y0, S, gx - VX, gy - VY, p.nx, p.ny, pot, max(wa - 2, .4), max(wb - 2, .4), math.cos(p.phi), math.sin(p.phi),
                        int(150 * lembut((t - p.mulai + 8) / 8)) if pot else 0, np.array(SILUET))
            panas = 1 - halus((t - p.keluar) / 6)
            if panas > 0:
                sinari(F, img, X0, Y0, S, gx - VX, gy - VY, p.nx, p.ny, .95 * panas, np.array(HOT), np.array(GLD1))

    # 5. serpihan emas dan debu
    akhir = 1 - halus((t - 85) / 7)
    for q in c["sp"]:
        u = (t - q[0]) / q[5]
        if not 0 <= u < 1 or akhir <= 0:
            continue
        px, py, rebah, putar = letak(q, t)
        warna = (DEBU if q[13] else EMAS)[min(5, int(u * 6))]
        al = int(255 * akhir * min(1, (1 - u) / .35) * (.8 if q[13] else 1))
        sz = q[6] * S * (1 + .5 * u if q[13] else 1)
        w_ = max(1, round(sz * (1 if q[13] else .35 + .65 * putar)))
        h_ = max(1, round(sz * (.5 if rebah else 1)))
        kotak(F, round((px - VX) * S - w_ / 2), round((py - VY) * S - h_ / 2), w_, h_, *warna, al)
    return F


# ---------------------------------------------------------------- panggung pratinjau (tidak ada di frame transparan)
LANGIT = np.array([(14, 12, 30), (20, 16, 40), (28, 21, 51), (39, 28, 63), (53, 36, 75), (70, 46, 87), (91, 59, 98), (117, 75, 106), (147, 97, 112), (180, 125, 119)], np.uint8)
LANT = np.array([(58, 45, 86), (66, 52, 95), (75, 60, 105), (85, 69, 115), (97, 80, 126)], np.uint8)


def panggung(t):
    """Halaman batu menjelang fajar; ufuknya menghangat selagi gerbang terbuka."""
    P = _C.get("latar")
    if P is None:
        yy, xx = np.mgrid[0:H, 0:W]
        bay = BAYER[yy % 4, xx % 4]
        rng = np.random.default_rng(7)
        bint = [(int(rng.integers(0, 105) ** 1.0), int(rng.integers(0, W)), rng.uniform(0, 6.28), rng.uniform(.10, .24), int(rng.integers(0, 3))) for _ in range(58)]
        P = _C["latar"] = (yy, xx, bay, bint)
    yy, xx, bay, bint = P
    uf = LANTAI - 4 - VY
    fajar = lembut(t / 70)
    p = .4 + (5.2 + 2.3 * fajar) * np.clip(yy / uf, 0, 1) ** 1.55 + (.5 + .7 * fajar) * np.exp(-((xx - W / 2) / 150.0) ** 2) * (yy / uf) ** 3
    im = LANGIT[np.clip(np.floor(p + bay), 0, 9).astype(int)]
    # bukit jauh: kontrasnya sengaja rendah supaya hero yang gelap tetap terbaca
    bukit = uf - 7 - 5 * np.sin(xx / 31.0 + .6) - 3 * np.sin(xx / 13.0 + 2)
    m = (yy >= bukit) & (yy < uf)
    im[m] = LANGIT[np.clip(np.floor(p + bay) - 1, 0, 9).astype(int)][m]
    for y, x, f, w, b in bint:
        k = (.5 + .5 * math.sin(w * t + f)) * (1 - .55 * fajar) * (1 - y / 150)
        if k > .16:
            im[y, x] = ((120, 110, 160), (176, 166, 206), (236, 230, 246))[min(2, int(k * 3.4))]
            if b == 2 and k > .5:
                for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
                    if 0 <= y + dy < H and 0 <= x + dx < W:
                        im[y + dy, x + dx] = (96, 86, 136)
    q = (yy - uf) / (H - uf)
    lt = LANT[np.clip(np.floor(q * 2.6 + .8 * fajar * (1 - q) + bay), 0, 4).astype(int)]
    # nat batu: garis mendatar makin renggang ke depan, garis miring menuju satu titik hilang
    d = np.clip(yy - uf, 0, None)
    baris = np.isin(d, (5, 12, 22, 36))
    kol = np.floor((xx - W / 2) / (d + 14.0) * 2.1 + np.digitize(d, (5, 12, 22, 36)) % 2 * .5)
    tegak = kol != np.roll(kol, 1, 1)
    lt[(baris | tegak) & (d > 0)] = LANT[np.clip(np.floor(q * 2.6 + bay) - 1, 0, 4).astype(int)][(baris | tegak) & (d > 0)]
    im = np.where((yy >= uf)[..., None], lt, im)
    im[uf] = LANGIT[8] if fajar > .5 else LANGIT[7]
    return im.astype(np.uint8)


def di_panggung(F, t, S):
    L = np.repeat(np.repeat(panggung(t), S, 0), S, 1).astype(np.uint16)
    a = F[..., 3:4].astype(np.uint16)
    return ((F[..., :3] * a + L * (255 - a) + 127) // 255).astype(np.uint8)


# ---------------------------------------------------------------- keluaran
def tulis(i):
    F = frame(float(i), 5)
    Image.fromarray(F).save(DI / "frames" / f"{i + 1:04d}.png", compress_level=7)
    return di_panggung(F, i, 5).tobytes()


def ekspor(i):
    """Sel sheet 1x (transparan), frame 3x transparan untuk WebP, frame 2x di panggung untuk GIF."""
    T = DI / ".sementara"
    Image.fromarray(frame(float(i), 3)).save(T / f"w{i:03d}.png", compress_level=1)
    Image.fromarray(di_panggung(frame(float(i), 2), i, 2)).save(T / f"g{i:03d}.png", compress_level=1)
    return frame(float(i), 1)


def simpan_sheet(nama, sel, kolom, **meta):
    h, w = sel[0].shape[:2]
    im = np.zeros((h * -(-len(sel) // kolom), w * kolom, 4), np.uint8)
    for i, f in enumerate(sel):
        im[i // kolom * h:(i // kolom + 1) * h, i % kolom * w:(i % kolom + 1) * w] = f
    im[im[..., 3] == 0] = 0
    Image.fromarray(im).save(DI / "sheet" / f"{nama}.png", optimize=True)
    info = dict(image=f"{nama}.png", frame_width=w, frame_height=h, columns=kolom, frame_count=len(sel), fps=FPS, loop=False, filter="nearest", **meta)
    info["frames"] = [dict(index=i, x=i % kolom * w, y=i // kolom * h, w=w, h=h) for i in range(len(sel))]
    (DI / "sheet" / f"{nama}.json").write_text(json.dumps(info, indent=1))


def sheet_portal():
    """Satu gerbang utuh tanpa hero: membuka, hidup, menutup (48 frame), berdiri dan rebah, 1x dan 4x."""
    for nama, pose, a, b in (("portal_berdiri", "V", 14, 32), ("portal_rebah", "H", 37, 9)):
        g = Gerbang(nama, pose, a, b, 1, -.5, 37.6)
        lap = [gambar(g, float(t)) for t in range(48)]
        jx = max(max(-q[2], q[2] + q[0].shape[1]) for q in lap if q)
        jy = max(max(-q[3], q[3] + q[0].shape[0]) for q in lap if q)
        sel = []
        for q in lap:
            F = np.zeros((2 * jy, 2 * jx, 4), np.uint8)
            for l in (q[:2] if q else ()):
                tempel(F, l, jx + q[2], jy + q[3], 1, 256, 0, 0)
            sel.append(F)
        for k in (1, 4):
            simpan_sheet(f"{nama}_{k}x", [np.repeat(np.repeat(f, k, 0), k, 1) for f in sel], 8, buka=[0, 13], hidup=[14, 37], tutup=[38, 47], pusat_x=jx * k, pusat_y=jy * k)


def main():
    for d in ("frames", "sheet", ".sementara"):
        (DI / d).mkdir(exist_ok=True)
    frame(40.0, 1)                  # kompilasi numba sekali di proses induk
    ff = subprocess.Popen(["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W * 5}x{H * 5}", "-r", str(FPS), "-i", "-",
                           "-c:v", "libx264", "-preset", "slow", "-crf", "14", "-pix_fmt", "yuv420p", "-movflags", "+faststart", str(DI / "intro_13_gerbang.mp4")],
                          stdin=subprocess.PIPE)
    with Pool(4) as pool:
        for buf in pool.imap(tulis, range(N)):
            ff.stdin.write(buf)
        sel = pool.map(ekspor, range(N))
    ff.stdin.close()
    if ff.wait():
        sys.exit("ffmpeg gagal")
    simpan_sheet("intro_100_frame_1x", sel, 10)
    sheet_portal()
    T = DI / ".sementara"
    gif = str(DI / "intro_13_gerbang.gif")
    a = subprocess.Popen(["img2webp", "-loop", "1", "-lossless", "-m", "3", "-d", "33", *map(str, sorted(T.glob("w*.png"))), "-o",
                          str(DI / "intro_13_gerbang_transparan.webp")], stdout=subprocess.DEVNULL)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-framerate", "100/3", "-i", str(T / "g%03d.png"), "-filter_complex",
                    "split[a][b];[a]palettegen=max_colors=255[p];[b][p]paletteuse=dither=none:diff_mode=rectangle", gif], check=True)
    subprocess.run(["gifsicle", "-b", "-O3", gif], check=True)
    if a.wait():
        sys.exit("img2webp gagal")
    shutil.rmtree(T)
    print("selesai:", N, "frame", f"{W * 5}x{H * 5}")


if __name__ == "__main__":
    main()
