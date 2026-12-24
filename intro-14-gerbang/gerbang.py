"""Gerbang Arunika: gerbang matahari emas, desain orisinal, digambar piksel per piksel di kisi 1x.

Bentuknya cincin logam pejal dengan 12 bilah sinar yang membuka satu per satu seperti jam matahari dan
berputar pelan; isinya cahaya cair yang mengalir ke arah penonton. Ada dua posisi: "V" berdiri menyamping
(hero keluar ke kiri/kanan) dan "H" rebah di udara (hero turun dari bawahnya).
"""
import math
from dataclasses import dataclass

import numpy as np


def hx(s):
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


INK, BRZ0, BRZ1, AMB0, AMB1, GLD0, GLD1, PAL, HOT = (hx(c) for c in (
    "2b1505", "4d2a07", "7d450a", "b56a10", "dd9320", "f7b733", "ffd35c", "ffeaa0", "fffbe6"))
CAIR = np.array([INK, BRZ0, BRZ1, AMB0, AMB1, GLD0, GLD1, PAL, HOT], np.uint8)
BAYER = (np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]) + .5) / 16
CAHAYA = -2.25                      # arah cahaya: kiri atas


@dataclass
class Gerbang:
    key: str
    pose: str                       # "V" berdiri menyamping, "H" rebah
    a: float                        # setengah lebar
    b: float                        # setengah tinggi
    arah: int                       # V: +1 muka gerbang ke kanan, -1 ke kiri. H: +1 terlihat dari bawah, -1 dari atas
    buka: float                     # frame mulai membuka
    tutup: float                    # frame mulai menutup
    fase: float = 0.0


def clamp(x, a=0.0, b=1.0):
    return max(a, min(b, x))


def halus(x):
    x = clamp(x)
    return x * x * (3 - 2 * x)


def pegas(x, redam=5.2, putar=7.2):
    """0 -> 1 dengan sedikit kelebihan lalu mengendap: respons pegas teredam."""
    if x <= 0:
        return 0.0
    if x >= 1.6:
        return 1.0
    return 1 - math.exp(-redam * x) * (math.cos(putar * x) + redam / putar * math.sin(putar * x))


LAMA_TUTUP = 10


def bukaan(g, t):
    """(bukaan sumbu pendek, bukaan sumbu panjang, umur, umur tutup) atau None kalau belum/tidak ada."""
    o = t - g.buka
    c = t - g.tutup
    if o <= 0 or c >= LAMA_TUTUP:
        return None
    pj = 1 - (1 - clamp(o / 5)) ** 3
    pd = .10 * clamp(o / 2) + .90 * pegas((o - 2.5) / 9)
    if c > 0:
        pd *= 1 - .93 * clamp(c / 6.5) ** 2.2
        pj *= 1 - clamp((c - 5.5) / 4.5) ** 2
    return pd, pj, o, c


def sumbu(g, t):
    """Setengah lebar dan setengah tinggi gerbang pada frame t."""
    st = bukaan(g, t)
    if st is None:
        return None
    pd, pj = st[:2]
    return (g.a * pd, g.b * pj) if g.pose == "V" else (g.a * pj, g.b * pd)


def gambar(g, t, miring=0.0, riuh=0.0):
    """(belakang, depan, x0, y0): dua lapis RGBA uint8 di kisi 1x, x0/y0 relatif ke pusat gerbang.

    Kisinya ikut gerbang, bukan ikut layar, jadi polanya tidak berkerlip waktu gerbang bergeser.
    riuh 0..1: cahaya cair memanas selagi hero melintas."""
    st = bukaan(g, t)
    if st is None:
        return None
    pd, pj, o, c = st
    V = g.pose == "V"
    a, b = (g.a * pd, g.b * pj) if V else (g.a * pj, g.b * pd)
    a, b = max(a, .8), max(b, .8)
    M = 15
    jx = int(math.hypot(g.a * math.cos(miring), g.b * math.sin(miring)) * 1.12 + M)
    jy = int(math.hypot(g.b * math.cos(miring), g.a * math.sin(miring)) * 1.12 + M)
    x0, x1, y0, y1 = -jx, jx, -jy, jy
    yy, xx = np.mgrid[y0:y1, x0:x1]
    X, Y = xx + .5, yy + .5
    ca, sa = math.cos(miring), math.sin(miring)
    bay = BAYER[yy % 4, xx % 4]

    def lokal(px, py, geser=0.0):
        lx, ly = px * ca + py * sa, -px * sa + py * ca
        return (lx - geser, ly) if V else (lx, ly - geser)

    def jarak(lx, ly):
        u, v = lx / a, ly / b
        r = np.sqrt(u * u + v * v) + 1e-9
        grad = np.sqrt((u / a) ** 2 + (v / b) ** 2) / r
        d = (r - 1) / np.maximum(grad, 1e-6)
        luar = np.hypot(np.maximum(np.abs(lx) - a, 0), np.maximum(np.abs(ly) - b, 0))
        return r, np.where(luar > 0, np.maximum(d, luar), d), np.arctan2(v, u), u, v

    bel = np.zeros(X.shape + (4,), np.uint8)
    dep = np.zeros_like(bel)
    tebal = clamp(min(a, b) / 6.5, .25, 1)           # cincin menipis saat gerbang masih celah
    lx, ly = lokal(X, Y)
    r, d, th, u, v = jarak(lx, ly)

    # 1. pendar di luar cincin
    pendar = clamp(o / 6) * (1 - .8 * clamp(c / LAMA_TUTUP))
    celah = min(a, b) < 3.4         # gerbang masih/sudah berupa garis cahaya tipis
    fl = np.clip(1 - (d - 2) / 11, 0, 1) ** 2 * ((d > 1.5) | celah)
    al = np.floor(fl * 118 * pendar / 14 + bay) * 14
    bel[..., :3] = GLD0
    bel[..., 3] = np.clip(al, 0, 255)

    # 2. bilah sinar (dihitung di bidang cakram, jadi memendek dengan benar saat menyamping)
    R = g.b if V else g.a
    hit = np.zeros(X.shape)
    nada = np.zeros(X.shape)
    ujung = np.zeros(X.shape)
    langkah = 2 * math.pi / 12
    phi = g.fase + .065 * t * (g.arah if V else 1)
    ks = np.arange(12)
    e = np.array([pegas((o - 6 - .55 * k) / 6.5, 5.5, 8) for k in ks])
    if c > 0:
        e = e * np.array([1 - halus((c + 2.5 - .35 * k) / 5) for k in ks])
    Ls = np.where(ks % 2 == 0, 11.5, 7.0) * e
    Ws = np.where(ks % 2 == 0, 7.2, 5.0)
    sub = (np.arange(3) + .5) / 3 - .5
    for sy in sub:
        for sx in sub:
            qx, qy = lokal(X + sx, Y + sy)
            U, W_ = qx / a * R, qy / b * R
            rho, ang = np.hypot(U, W_), np.arctan2(W_, U)
            k = np.round((ang - phi) / langkah)
            dth = ang - phi - k * langkah
            ki = k.astype(int) % 12
            along = rho * np.cos(dth) - (R + 1.8)
            across = rho * np.sin(dth)
            L = Ls[ki]
            ok = (along > -1.5) & (along < L) & (L > .6)
            ok &= np.abs(across) < Ws[ki] * (1 - np.clip(along, 0, None) / np.maximum(L, .1)) + .35
            hit += ok
            nada += ok * (.52 + .40 * np.sign(across) * np.sin(ang - CAHAYA))
            ujung += ok * (along > L * .62)
    kena = hit >= 3.6
    n = np.where(kena, nada / np.maximum(hit, 1), 0)
    warna = CAIR[np.clip((n * 4.6 + 2.3 + bay * .5).astype(int), 2, 7)]
    bel[kena, :3] = warna[kena]
    bel[kena, 3] = 255
    pucuk = kena & (ujung / np.maximum(hit, 1) > .5) & (n > .45)
    bel[pucuk, :3] = PAL

    # 3. sisi tebal cincin (menjauh dari penonton)
    mundur = -g.arah * 3.0 * tebal
    _, d2, th2, _, _ = jarak(*lokal(X, Y, mundur))
    sisi = (np.abs(d2) < 2.6 * tebal) & (not celah)
    bel[sisi, :3] = np.where((np.cos(th2 - CAHAYA) > .1)[..., None], BRZ1, BRZ0)[sisi]
    bel[sisi, 3] = 255
    garis = (np.abs(d2 - .4) < .55 * tebal) & (not celah)
    bel[garis, :3] = AMB0

    # 4. cahaya cair: mengalir dari titik jauh ke arah penonton
    dalam = (d < -.8 * tebal) & (not celah)
    hu, hv = (-.34 * g.arah, 0.0) if V else (0.0, -.30 * g.arah)
    k_ = np.clip(1 - r * r, 0, 1)
    pu, pv = u - hu * k_, v - hv * k_
    rho = np.sqrt(pu * pu + pv * pv) + 1e-6
    psi = np.arctan2(pv, pu)
    alir = .5 + .5 * np.sin(2 * psi + 6.2 * np.log(rho + .16) - .40 * t + g.fase * 3)
    riak = .5 + .5 * np.sin(-3 * psi + 9.5 * np.log(rho + .22) - .62 * t + g.fase)
    terang = .20 + .27 * alir * rho ** .5 + .13 * riak + .52 * np.exp(-(rho / .30) ** 2) - .13 * np.clip((r - .62) / .3, 0, 1)
    kilat = math.exp(-((o - 4) / 2.6) ** 2) * .75 + (.55 * clamp(c / 6.5) ** 2 if c > 0 else 0) + .20 * riuh
    idx = np.clip(np.floor((terang + kilat) * 8.4 + bay * .95), 0, 8).astype(int)
    bel[dalam, :3] = CAIR[idx][dalam]
    bel[dalam, 3] = 255
    gb = (np.sin(xx * 12.9898 + yy * 78.233 + math.floor(t / 3) * 37.7) * 43758.5453) % 1
    bel[dalam & (gb > .988) & (r < .85), :3] = HOT

    if celah:
        dep[d < 1.3] = AMB1 + (255,)
        dep[d < .5] = GLD1 + (255,)
        dep[(r < 1.05) & (d < -.3)] = HOT + (255,)

    # 5. cincin depan: logam pejal dengan bibir dalam/luar, takik jam, dan kilau yang berjalan
    L_ = np.cos(th - CAHAYA)
    q = d / tebal
    lap = [((q >= -2.7) & (q < -1.7), [INK]), ((q >= -1.7) & (q < -.6), [AMB1, AMB0, BRZ1, BRZ0]),
           ((q >= -.6) & (q < .7), [GLD1, GLD1, GLD0, AMB1]), ((q >= .7) & (q < 1.7), [PAL, GLD1, AMB1, AMB0]),
           ((q >= 1.7) & (q < 2.6), [INK])]
    for i, (m, cs) in enumerate([] if celah else lap):
        li = -L_ if i == 1 else L_
        z = np.digitize(li + (bay - .5) * .35, [-.45, .05, .6])
        cs = (cs * 4)[:4]
        dep[m, :3] = np.array(cs[::-1], np.uint8)[z][m]
        dep[m, 3] = 255
    takik = np.abs((th - phi * .5 + math.pi / 24) % (math.pi / 12) - math.pi / 24) < .055
    logam = (q >= -.6) & (q < 1.7) & (not celah)
    dep[takik & logam & (q < .7), :3] = BRZ1
    jalan = (g.fase * 2 + .17 * t) % (2 * math.pi)
    bd = np.abs((th - jalan + math.pi) % (2 * math.pi) - math.pi)
    dep[(bd < .24) & logam, :3] = HOT
    dep[(bd >= .24) & (bd < .42) & logam, :3] = PAL

    # 6. kilat bintang di detik pertama dan terakhir
    f = max(1 - abs(o - 2.2) / 3.2, 1 - abs(c - 7.9) / 2.1 if c > 0 else 0)
    if f > 0:
        pjg = 4 + 15 * f
        dx, dy = np.abs(X), np.abs(Y)
        s = (dx / (pjg * (.55 if V else 1.25)) + dy / 1.4 < 1) | (dy / (pjg * (1.25 if V else .55)) + dx / 1.4 < 1)
        s2 = (dx / (pjg * .5) + dy / 2.6 < 1) | (dy / (pjg * .5) + dx / 2.6 < 1)
        dep[s2] = PAL + (255,)
        dep[s] = HOT + (255,)
    return bel, dep, x0, y0
