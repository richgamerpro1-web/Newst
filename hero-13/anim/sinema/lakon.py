"""Seluruh adegan sebagai sprite sheet: hero dan efeknya saja, tanpa langit. 438 gambar, 24 gambar/detik, berputar.

    python3 lakon.py            # hasil/lakon_lembar.png, hasil/lakon_transparan.png + .json, hasil/lakon.mp4, lalu pemeriksaan

Badan hero dari rig ../gerak tanpa diubah; cincin api, percik, dan kilat memakai alat efek yang sama (fx.py, aksi.py).
Waktu dan letak cincin memakai tabel yang sama dengan sinema.py. f = 0..437, dan i = f + 8 adalah nomor gambar di sinema.py."""
import json, os, subprocess, sys
import numpy as np
from PIL import Image
import sinema as s
import tokoh as tk
from alat_langit import *
from aksi import fx, A, kilat, lingkar, pita as jejak_ayun, tanah, ease
from cetak import nomor, LATAR, O
from scipy.interpolate import PchipInterpolator
import gelang as gl

m = tk.m; K = Kisi(128); PX, PY = np.meshgrid(np.arange(K.L) + 0., np.arange(K.T) + 0.); SX, SY = 74, 39          # rig (54,73) -> kisi (128,112)
KIRI, LEBAR, TINGGI, N = 32, 192, 128, 438; TEPI = np.clip(np.minimum(np.minimum(PX - KIRI, KIRI + LEBAR - 1 - PX) / 20, np.minimum(PY + 2, K.T - 1 - PY) / 8), 0, 1)          # efek memudar sebelum tepi sel, tidak terpotong
C = lambda *q: np.array(q, np.float32) / 255
PANAS = np.stack([C(*m.MERAH), C(*m.JINGGA), C(*m.KUNING), C(*m.PIJAR)]); DINGIN = np.stack([C(36, 84, 214), C(58, 146, 246), C(122, 214, 255), C(232, 250, 255)]); TOSKA_ = np.stack([C(24, 104, 122), C(52, 168, 164), C(118, 226, 206), C(222, 255, 240)]); KREM = np.stack([C(236, 128, 104), C(250, 178, 146), C(255, 222, 196), C(255, 248, 236)]); MADU = np.stack([C(238, 148, 62), C(252, 194, 92), C(255, 226, 144), C(255, 248, 214)])
tangga = lambda R, v: R[np.clip((np.asarray(v) * 4).astype(int), 0, 3)]
FASE = 272 / N          # 17 putaran pola api tepat dalam satu putaran adegan


BY = np.tile((BAYER - BAYER.min()) / (BAYER.max() - BAYER.min()) * .93 + .03, (K.T // 4, K.L // 4)).astype(np.float32); SEMUA = (slice(None), slice(None)); BATUAN = np.stack([C(46, 36, 52), C(92, 74, 86), C(150, 122, 122), C(214, 182, 166)])


class Lapis:
    """lapisan RGBA; urutan panggilan = urutan tumpuk. Tembus pandangnya enam tingkat dengan pola titik 4x4, bukan gradasi halus"""
    def __init__(s_): s_.c = np.zeros((K.T, K.L, 3), np.float32); s_.a = np.zeros((K.T, K.L), np.float32)
    def tumpuk(s_, c, a, w=SEMUA):
        a = np.floor(np.clip(a * TEPI[w], 0, 1) * 6 + BY[w]) / 6; a = np.minimum(a, 1); A0, C0 = s_.a[w], s_.c[w]; o = a + A0 * (1 - a); s_.c[w] = np.where(o[..., None] > 0, (c * a[..., None] + C0 * (A0 * (1 - a))[..., None]) / np.maximum(o, 1e-6)[..., None], 0); s_.a[w] = o
    def px(s_, x, y, c, a=1.):
        X, Y = int(math.floor(x + .5)), int(math.floor(y + .5))
        if 0 <= X < K.L and 0 <= Y < K.T and a > .06: a = min(1, a) * TEPI[Y, X]; o = a + s_.a[Y, X] * (1 - a); s_.c[Y, X] = (np.asarray(c) * a + s_.c[Y, X] * s_.a[Y, X] * (1 - a)) / max(o, 1e-6); s_.a[Y, X] = o
    def titik(s_, d):
        for (x, y), v in d.items(): s_.px(x + SX, y + SY, np.array(v[:3]) / 255, v[3] / 255)


def jendela(x, y, ex, ey): return slice(int(max(0, y - ey)), int(min(K.T, y + ey + 1))), slice(int(max(0, x - ex)), int(min(K.L, x + ex + 1)))
def acak(k, n, m_): return np.random.default_rng(k).random((n, m_))


# ------------------------------------------------------------------ cincin cahaya
def cincin_(un, ov, x, y, a, b, rot, p=1., fase=0., f=0, belah=False, R1=PANAS, R2=DINGIN, isi=0., lidah=1., bara=1., k=1, utas=False):
    """cincin tenaga: pita bertingkat dengan ukiran yang berputar, lidah api di sisi panas, asap dingin di seberangnya, isi berpusar, bara yang lepas.
    belah = separuh depannya lewat di muka badan; utas = garis tipis saja (bayangan gerak)"""
    if p <= .03 or a < 1: return
    b = max(b, .8); q = math.radians(rot); co, si = math.cos(q), math.sin(q); w = jendela(x, y, math.hypot(a * co, b * si) + 11, math.hypot(a * si, b * co) + 11); P_, Q_ = PX[w], PY[w]
    if not P_.size: return
    dx, dy = P_ - x, Q_ - y; X = (dx * co + dy * si) / a; Y = (-dx * si + dy * co) / b; r = np.hypot(X, Y) + 1e-6; g = np.hypot(X / a, Y / b) / r + 1e-6; ds = (r - 1) / g; d = np.abs(ds); th = np.arctan2(Y, X); ph = .5 + .5 * np.cos(th - math.radians(fase)); pn = ph > .46; v0 = np.where(pn, (ph - .46) / .54, (.46 - ph) / .46); warna = lambda v: np.where(pn[..., None], tangga(R1, np.clip(v, 0, .99)), tangga(R2, np.clip(v, 0, .99)))
    if utas: un.tumpuk(warna(v0 * .7), (d < .6) * p, w); return
    cs, sn = np.cos(th), np.sin(th); W_ = float(np.clip(.045 * a + .35, .55, 1.75)); W2 = W_ * np.where(Y > 0, 1.12, .82) if b < a * .6 else W_; ar = fbm(cs * 2.3 + f * .05, sn * 2.3 - f * .04 + k, 5, 2)
    if isi and a > 4:
        u = f * .055 + 2.6 * (1 - r); n = fbm(np.cos(th + u) * r * 2.1 + k, np.sin(th + u) * r * 2.1, 6, 3); dl = (r < 1) * isi * p * smooth(r, .05, .35); un.tumpuk(R2[0], dl * (n > .44) * .50, w); un.tumpuk(warna(.30 + .2 * v0), dl * (n > .53) * .62, w); un.tumpuk(warna(.58 + .2 * v0), dl * (n > .62) * .72, w)
        for z in acak(k * 7 + 3, int(3 + a * .4), 4): t = z[0] * 6.28 + f * (.03 + .05 * z[2]); q_r = .15 + .75 * z[1]; un.px(x + (a * co * math.cos(t) - b * si * math.sin(t)) * q_r, y + (a * si * math.cos(t) + b * co * math.sin(t)) * q_r, R2[3] if z[2] > .4 else R1[3], p * isi * (.35 + .9 * abs(math.sin(f * .21 + z[3] * 9))))
    un.tumpuk(warna(np.zeros_like(r)), .55 * p * np.exp(-np.maximum(d - W_, 0) / 2.3) * (d < 9), w)
    if lidah and a > 5:          # lidah api dan asap dingin yang terseret putaran
        h = (1.0 + 11 * np.clip(fbm(cs * 4.2 + f * .10, sn * 4.2 - f * .13 + k, 9, 2) - .43, 0, 1)) * lidah * (.45 + .75 * v0) * min(1, a / 14); e = (ds - W2) / np.maximum(h, .2); un.tumpuk(warna(np.clip(.74 - .72 * e, 0, .74)), ((ds > W2 - .2) & (e < 1)) * p * .92, w)
    dpn = Y > 0; t = ds / W2; ukir = (((th / 6.2832 * max(6, round(5.2 * math.sqrt((a * a + b * b) / 2) / 4.2))) + f * .11) % 1 < .26) & (np.abs(t) > .15) & (W_ > .95); v = .34 + .58 * v0 + .55 * (ar - .5) - .30 * np.abs(t) ** 2 + .12 * (t < 0) - .34 * ukir; kil = np.zeros_like(v)
    for j in range(2): kil = np.maximum(kil, np.exp(-((((th - f * .16 - j * 3.3 - k) + math.pi) % 6.2832 - math.pi) / .16) ** 2))
    v = v + .8 * kil * (np.abs(t) < .8)
    for L, z in ((un, ~dpn if belah else np.ones_like(dpn)), (ov, dpn if belah else np.zeros_like(dpn))):
        if z.any(): L.tumpuk(np.where(pn[..., None], R1[0], R2[0]) * .42, (d < W2 + .95) * z * p * .9, w); L.tumpuk(warna(v), (d < W2) * z * p, w)
    if bara:
        for z in acak(k * 31 + 5, int((4 + a * .45) * bara), 5):
            um = 9 + 12 * z[0]; u = (f / um + z[1]) % 1; t = z[2] * 6.28 + math.floor(f / um + z[1]) * 2.4; e = 1 + u * (.10 + 5.5 * z[3] / max(a, 6)); X0 = x + (a * co * math.cos(t + u * .3) - b * si * math.sin(t + u * .3)) * e; Y0 = y + (a * si * math.cos(t + u * .3) + b * co * math.sin(t + u * .3)) * e - 5 * u * u; hot = math.cos(t - math.radians(fase)) > -.1; R = R1 if hot else R2; c = R[int(3.9 * (1 - u))]; un.px(X0, Y0, c, p * (1.15 - u))
            if u < .35 and z[4] > .5: un.px(X0 + 1, Y0, R[1], p * .8)


def selubung(un, x, y, a, b, rot, p, f, R=DINGIN, k=1):
    """pusaran yang menyusul cincinnya: busur bertingkat di luar cincin, ujungnya pecah jadi titik air"""
    if p <= .03: return
    q = math.radians(rot); co, si = math.cos(q), math.sin(q)
    for j, sx in enumerate((1.30, 1.52, 1.80)):
        A_, B_ = a * sx, b * sx * 1.1 + 1; w = jendela(x, y, A_ + 6, A_ + 6); dx, dy = PX[w] - x, PY[w] - y; X = (dx * co + dy * si) / A_; Y = (-dx * si + dy * co) / B_; r = np.hypot(X, Y) + 1e-6; g = np.hypot(X / A_, Y / B_) / r + 1e-6; d = np.abs(r - 1) / g; u = (np.degrees(np.arctan2(Y, X)) - f * (4.2 - j) + 130 * j + 40 * k) % 360; z = np.clip(1 - u / (215 - 30 * j), 0, 1); tb = .35 + 1.15 * z * (1 - .25 * j)
        un.tumpuk(R[0], .42 * p * z * (d < 3.4), w); un.tumpuk(R[1], (d < tb + .6) * (z > 0) * p * (.25 + .5 * z), w); un.tumpuk(tangga(R, .30 + z * .69), (d < tb * .6) * (z > .04) * p * (.45 + .6 * z), w)
        for e in range(5): t = math.radians(f * (4.2 - j) - 130 * j - 40 * k - 6 - 9 * e); s2 = 1 + .05 * e; un.px(x + (A_ * co * math.cos(t) - B_ * si * math.sin(t)) * s2, y + (A_ * si * math.cos(t) + B_ * co * math.sin(t)) * s2, R[3 - e // 2], p * (.95 - .15 * e))


def percik_(L, x0, y0, x1, y1, p=1.):
    n = int(max(abs(x1 - x0), abs(y1 - y0))) + 1; z = {}
    for j in range(n + 1): u = j / n; z[(int(round(x0 + (x1 - x0) * u)) - SX, int(round(y0 + (y1 - y0) * u)) - SY)] = A((m.PIJAR if u > .8 else m.KUNING if u > .5 else m.JINGGA if u > .22 else m.MERAH), 255 * p * (.35 + .65 * u))
    L.titik(z)


def gumpal(L, x, y, rx, ry, p, f, k, R, miring=0.):
    """kepulan cahaya bergerigi dengan sulur dan kerlip"""
    if p <= .03: return
    w = jendela(x, y, rx * 2.3, ry * 2.6 + rx * abs(miring)); X, Y = PX[w] - x, PY[w] - y + miring * (PX[w] - x); n = fbm(PX[w] * .10 + f * .05, PY[w] * .15 - f * .04, k, 4); n2 = fbm(PX[w] * .22 - f * .07, PY[w] * .34, k + 3, 3); v = np.exp(-((X / rx) ** 2 + (Y / ry) ** 2)) * (.40 + 1.2 * n) * min(1.2, p) + .20 * (n2 - .5)
    for t, j in ((.22, 0), (.36, 1), (.52, 2), (.72, 3)): L.tumpuk(R[j], (v > t) * (.50 + .16 * j) * min(1, p * 1.3), w)
    for z in acak(k * 5, 9, 3): t = z[0] * 6.28 + f * .02; L.px(x + math.cos(t) * rx * (.7 + 1.1 * z[1]), y + math.sin(t) * ry * (.7 + 1.1 * z[1]) - miring * math.cos(t) * rx, R[3], p * abs(math.sin(f * .2 + z[2] * 9)))


def petir(L, a, b, f, k, R=DINGIN, p=1., amp=3.):
    """busur listrik bercabang, bentuknya ganti tiap dua gambar"""
    if p <= .05: return
    q = f // 2 * 7 + k; B = fx.bolt(a[0] - SX, a[1] - SY, b[0] - SX, b[1] - SY, q, amp, 5); c = lambda j, t: A(tuple(int(v * 255) for v in R[j]), 255 * t * p); z = {}; fx.drawbolt(z, B, c(3, 1), c(1, .55)); M = B[len(B) // 2]; r = np.random.default_rng(q); y = {}; fx.drawbolt(y, fx.bolt(M[0], M[1], M[0] + r.uniform(-9, 9), M[1] + r.uniform(-7, 9), q + 1, 2, 3), c(2, .8), c(0, .4)); L.titik({**y, **z})


def tirai2(L, x, w, y1, p, f, k, R=TOSKA_):
    """tirai cahaya tegak bergelombang: kolom-kolom tipis, tepi bawahnya berumbai"""
    if p <= .03: return
    j = jendela(x, 30, w * 1.6, 90); X, Y = PX[j], PY[j]; ge = X + 3.2 * np.sin(Y * .07 + f * .05 + k); n = fbm(ge * .34 + k * 3, Y * .012 + f * .02, k, 2); hl = vn(ge * 1.1 + k, Y * .03 - f * .05, k + 2); bw = y1 + 17 * (fbm(ge * .16, ge * 0 + f * .035, k + 4, 2) - .5); tp = np.exp(-((X - x) / w) ** 2) * smooth(bw - Y, 0, 9) * smooth(Y, -14, 12); v = tp * (.35 + 1.2 * (n - .25)) * (.5 + 1.0 * hl)
    L.tumpuk(R[0], (v > .10) * p * .55 * smooth(v, .06, .3), j); L.tumpuk(R[1], (v > .32) * p * .62, j); L.tumpuk(R[2], (v > .52) * p * .75, j); L.tumpuk(R[3], (v > .74) * p * .85, j)


def kolam(L, x, y, rx, ry, p, f, R=PANAS):
    """pantulan cahaya di lantai"""
    if p <= .03: return
    w = jendela(x, y, rx, ry); r = np.hypot((PX[w] - x) / rx, (PY[w] - y) / ry); n = vn(PX[w] * .22 + f * .06, PY[w] * .9, 4); L.tumpuk(R[0], np.clip(1 - r, 0, 1) * p * .75, w); L.tumpuk(R[1], np.clip(.75 - r, 0, 1) * p * (n > .5), w)


def puing(L, f, f0, n, k, laju=2.3, x=128., lebar=26.):
    """bongkah kecil terlempar lalu jatuh dan memantul sekali"""
    q = f - f0
    if not 0 <= q < 30: return
    for z in acak(k, n, 6):
        vx, vy = (z[0] - .5) * 2.6 * laju, -(1.0 + 1.7 * z[1]) * laju; X, Y, t1 = x + (z[2] - .5) * lebar + vx * q, LANT + vy * q + .17 * q * q, -vy / .17
        if q > t1: u = q - t1; X = x + (z[2] - .5) * lebar + vx * (t1 + .5 * u); Y = LANT + .35 * vy * u + .17 * u * u; Y = min(Y, LANT)
        a_ = 1 - ease((q - 20) / 9); s2 = 1 + (z[3] > .45) + (z[3] > .85); t = int(z[4] * 4 + q * .5) % 4
        for i in range(s2):
            for j in range(s2): L.px(X + i, Y + j, BATUAN[min(3, max(0, 2 - i - j + (t == 0)))], a_)


def melayang(L, f, p, k=3, n=12, R=None):
    """kerikil dan bara terangkat pelan di sekelilingnya"""
    if p <= .03: return
    for z in acak(k, n, 5):
        u = (f / (34 + 30 * z[0]) + z[1]) % 1; X = 128 + (z[2] - .5) * 104 + 3 * math.sin(f * .09 + z[3] * 9); Y = LANT + 2 - 62 * u * (.5 + .7 * z[4]); a_ = p * math.sin(math.pi * u)
        if j_ := (z[3] > .5): L.px(X, Y, BATUAN[2], a_); L.px(X + 1, Y, BATUAN[1], a_); L.px(X, Y + 1, BATUAN[0], a_)
        else: L.px(X, Y, (PANAS if R is None else R)[1 + int(2.9 * (1 - u))], a_)


def debu_(L, f, f0, x=54, n=12, k=1.1):
    if 0 <= f - f0 < 26: d = fx.Puffs([(f0 + j % 3, x + (j - n / 2) * 1.4, 71, (j - n / 2) * .42 * k, .25 + .12 * (j % 3), 2.0 + .5 * (j % 3), 13 + j % 5) for j in range(n)], [(206, 214, 226), (156, 166, 184), (112, 120, 140)]); L.titik(d.at(f))


# ------------------------------------------------------------------ pose sepanjang adegan
ps = tk.ps; W = ps(hd=0., ut=1., li=.9, lN=(-5.4, 71, 'flat'), lF=(5.4, 71, 'flat'), b=1.6, bh=1.6, pN=1, pF=1); track = tk.track
def _w(**k): q = dict(W); q.update(k); return q
LB_ = dict(lN=(-7.4, 71, 'flat'), lF=(6.6, 71, 'flat')); JK = dict(lN=(-6.8, 71, 'flat'), lF=(6.8, 71, 'flat'))
# Satu alur 438 gambar: kumpulkan, lepas, angkat, kuda-kuda, sapu, kendalikan, hantam, tarik dari tanah, panggil pulang, pecah.
GERAK = [(0, tk.ST0), (6, _w(b=2.6, bh=3.0, aN=(-28, 74), aF=(28, -74))), (9, _w(b=3.2, bh=3.6, aN=(-24, 80), aF=(24, -80))), (14, _w(b=1.2, bh=.8, aN=(-78, -92), aF=(78, 92))), (19, _w(b=2.0, bh=1.8, aN=(-86, -100), aF=(86, 100))), (40, _w(b=1.6, bh=1.5, aN=(-88, -104), aF=(88, 104))),
         (62, _w(b=1.0, bh=.7, aN=(-107, -140), aF=(107, 140))), (84, _w(b=1.5, bh=1.2, aN=(-112, -149), aF=(112, 149))), (94, _w(b=1.8, bh=1.6, aN=(-98, -112), aF=(110, 154), hd=.2, ln=.4)), (104, _w(b=3.6, bh=3.6, aN=(-16, 6), aF=(92, 159), hd=.8, ln=1.5, lN=(-10, 71, 'up1'), lF=(6, 71, 'flat'))), (113, tk.KUDA)]
GERAK += [(i - 8, P) for i, P, _ in tk.B_KUNCI if i - 8 >= 120]
GERAK += [(211, _w(b=4.6, bh=4.8, ln=1.4, hd=.8, aN=(16, 78), aF=(84, 98), lN=(-6.0, 71, 'flat'), lF=(8.0, 71, 'flat'))), (222, _w(b=5.0, bh=5.2, ln=.2, hd=.3, aN=(-24, 6), aF=(44, 30), **LB_)), (232, _w(b=4.4, bh=4.6, ln=-1.6, aN=(-74, -84), aF=(-2, -56), **LB_)), (240, _w(b=2.6, bh=2.6, ln=-1.4, aN=(-94, -116), aF=(26, -34), **LB_)),
          (251, _w(b=1.6, bh=1.4, aN=(-92, -112), aF=(88, 104), **JK)), (264, _w(b=1.0, bh=.8, aN=(-108, -143), aF=(108, 143), **JK)), (281, _w(b=2.6, bh=2.6, ln=1.8, hd=.6, aN=(-34, 40), aF=(88, 104), **LB_)), (300, _w(b=2.6, bh=2.6, ln=-1.8, aN=(-88, -104), aF=(34, -40), **LB_)), (316, _w(b=.6, bh=.2, aN=(-111, -148), aF=(111, 148), **JK)),
          (327, _w(b=1.6, bh=1.5, aN=(-86, -116), aF=(80, 152), hd=.3, **JK)), (336, {**tk.E_KUNCI[1][1], **JK}), (341, {**tk.E_KUNCI[2][1], **JK}), (346, _w(b=5.0, bh=5.6, aN=(-16, 14), aF=(16, -14), **JK)), (350, _w(b=5.2, bh=5.8, aN=(-17, 12), aF=(17, -12), **JK)),
          (364, _w(b=2.6, bh=2.6, aN=(-60, -92), aF=(60, 92), **JK)), (376, _w(b=1.2, bh=1.0, aN=(-94, -130), aF=(94, 130), **JK)), (396, _w(b=1.7, bh=1.5, aN=(-99, -136), aF=(99, 136), **JK)), (406, _w(b=2.0, bh=2.0, aN=(-62, -66), aF=(86, 104))), (414, tk.F_KUNCI[0][1])]
GERAK += [(i - 8, P) for i, P, _ in tk.F_KUNCI[1:5]] + [(431, ps(aN=(-72, -84), aF=(50, 60), b=1.0, bh=.9, ut=.7, ra=0.)), (438, dict(tk.ST0, ra=0.))]
_T = np.array([f for f, _ in GERAK], float); _S = {k: PchipInterpolator(_T, [float(P[k]) for _, P in GERAK]) for k, v in tk.ST0.items() if isinstance(v, (int, float))}; _L = {k: PchipInterpolator(_T, np.array([P[k] for _, P in GERAK], float)) for k in ('aN', 'aF')}
_u = lambda sh, a: (sh[0] + m.LA * math.sin(math.radians(a[0])) + (m.LB + 3) * math.sin(math.radians(a[1])), sh[1] + m.LA * math.cos(math.radians(a[0])) + (m.LB + 3) * math.cos(math.radians(a[1])))


def _kaki(f, k):
    """telapak yang menapak diam; kalau harus pindah ia diangkat dan melangkah, kaki dekat lebih dulu"""
    j = int(np.clip(np.searchsorted(_T, f, 'right') - 1, 0, len(_T) - 2)); a, b = GERAK[j][1][k], GERAK[j + 1][1][k]; u = (f - _T[j]) / (_T[j + 1] - _T[j])
    if a == b: return a
    w = max(0., min(1., (u - (.05 if k == 'lN' else .45)) / .5)); e = ease(w)
    if w <= 0 or w >= 1: return a if w <= 0 else b
    return (a[0] + (b[0] - a[0]) * e, a[1] + (b[1] - a[1]) * e - 2.6 * math.sin(math.pi * w) * min(1, abs(b[0] - a[0]) / 2.5), 'down' if w < .5 else 'up1' if w < .85 else b[2])


def pose_(f):
    """kurva mulus lewat semua pose kunci; lengan bawah menyusul lengan atas sedikit"""
    f = max(0., min(float(N), float(f))); P = {k: float(c(f)) for k, c in _S.items()}; q = f - 1.3 * min(1, f / 6, (N - f) / 6)
    for k, c in _L.items(): P[k] = (float(c(f)[0]), float(c(q)[1]))
    B = track(tk.B_KUNCI, f + 8) if 113 <= f <= 204 else None
    for k in ('lN', 'lF'): P[k] = B[k] if B else _kaki(f, k)
    return tanah(m, P)


def tangan(f):
    """titik telapak dekat dan jauh (koordinat rig) pada waktu f, boleh pecahan"""
    P = pose_(f); sN, sF = m.bahu(P); return _u(sN, P['aN']), _u(sF, P['aF'])


def lengan_(f):
    """-> ((siku, telapak) dekat, (siku, telapak) jauh) dalam kisi"""
    P = pose_(f); H = []
    for sh, a in zip(m.bahu(P), (P['aN'], P['aF'])): H.append((np.array(G((sh[0] + m.LA * math.sin(math.radians(a[0])), sh[1] + m.LA * math.cos(math.radians(a[0]))))), np.array(G(_u(sh, a)))))
    return H


def badan(f):
    """-> (RGBA rig, cahaya cincin api) pada gambar f"""
    al = f * FASE % 16; P = pose_(f); F, c = m.lapis(P, al); u = ease((f - 426) / 11)
    if f >= 427:          # cincin api menyala lagi dari puncaknya, ujungnya berkepala bara
        c = {**c, **m.api(al, P['rx'], P['ry'], utuh=1 - u * .999 if u > .9 else 1, mulai=u, liar=.8 * (1 - u), inti=1 - u)}
        for t in (-1, 1): a = math.radians(180 * u); c.update(fx.disc({}, 54 + t * 18.5 * math.sin(a), 42 - 18.5 * math.cos(a), 1.7, A(m.PIJAR))) if .35 < a < 2.3 else None
        if f < 431: kilat(c, 54, 23.5, [4, 6, 5, 3][f - 427], m.KUNING)
    return F.rgba(), c


G = lambda q: (q[0] + SX, q[1] + SY); LANT = 112; p1 = lambda c: (128 + (c[0] * 480 - 500) * .17, 5 + c[1] * 480 * .2, c[2] * 480 * .17, c[3] * 480 * .2, c[4], c[5])
def kun(P, i): return float(kunci(P, i)[0])
def ayunan(L, f, a, b, warna, n=7, kuat=1.):
    """jejak kedua telapak selama n gambar terakhir, tidak menyeberang potongan babak; makin cepat makin tebal"""
    for t in (0, 1):
        h = lambda q: tangan(max(a, min(b, q)))[t]; v = math.dist(h(f), h(f - 1.5)) / 1.5
        if v > 1.5: z = {}; jejak_ayun(z, h, f, n, [(-2, warna[0]), (2, warna[0]), (-1, warna[1]), (1, warna[1]), (0, warna[2])] if v > 2.2 else [(-1, warna[0]), (1, warna[1]), (0, warna[2])], min(235, 60 + 50 * v) * kuat, .5); L.titik(z)
API3 = (m.MERAH, m.JINGGA, m.KUNING); AIR3 = ((36, 84, 214), (58, 146, 246), (150, 226, 255))
def telapak(L, f, p, R=PANAS):
    """nyala kecil di kedua telapak"""
    for j, q in enumerate(tangan(f)):
        x, y = G(q); r = 2.1 + .5 * math.sin(f * .7 + j * 2); w = jendela(x, y, 9, 9); d = np.hypot(PX[w] - x, PY[w] - y); L.tumpuk(R[0], .75 * p * np.exp(-np.maximum(d - r, 0) / 2.2) * (d < 8), w); L.tumpuk(R[1], (d < r + .8) * p * .9, w); L.tumpuk(R[2], (d < r) * p, w); L.tumpuk(R[3], (d < r - 1.1) * p, w)
        for z in acak(40 + j, 6, 3): u = (f / (8 + 7 * z[0]) + z[1]) % 1; L.px(x + (z[2] - .5) * 8 * (1 - .4 * u), y - 2 - 11 * u, R[3 - int(3 * u)], p * (1.1 - u))


tebal = lambda R: dict(h=float(np.clip(.85 + .055 * R, 1.0, 3.2)), t=float(np.clip(.42 + .035 * R, .5, 1.5)))
def lepas(f, t, t0, tuju, nt, lama=26, R0=4.3):
    """cincin yang tadinya melingkari lengan bawah: meluncur melewati telapak pada gambar t0, lalu terbang berputar ke tuju. -> dict cincin atau None"""
    q = f - t0
    if q < -5: return None
    sk, tg = lengan_(min(f, t0))[t]; d = (tg - sk) / max(1e-6, np.linalg.norm(tg - sk)); nf = gl.arah((d[0], d[1], .55))
    if q <= 0: la = .22 + 1.0 * ((q + 5) / 5) ** 1.5; c = sk + (tg - sk) * la; return dict(pusat=np.array([*c, 0.]), n=nf, R=R0 * (.80 + .20 * min(1, la)), put=f * .11, p=ease((q + 5.6) / 1.6), depan='tangan', **tebal(R0))
    e = 1 - (1 - min(1, q / lama)) ** 2.4; p0 = sk + (tg - sk) * 1.22; p1 = p0 + d * 30; tuju = np.asarray(tuju, float); c = (1 - e) ** 2 * p0 + 2 * e * (1 - e) * p1 + e * e * tuju
    w = .60 * q; ax = gl.arah(np.cross(nf, (0, 0, 1))); rot = nf * math.cos(w) + np.cross(ax, nf) * math.sin(w); rot = rot if rot[2] >= 0 else -rot; b = ease((q - lama * .75) / (lama * .4)); return dict(pusat=np.array([*c, 0.]), n=gl.arah(rot * (1 - b) + np.asarray(nt) * b + 1e-4), R=R0 + .8 * e, put=f * .11, p=1., depan='tangan' if q < 3 else None, e=e, **tebal(R0))
def ekor(un, f, t, t0, tuju, nt, lama=26, p=1.):
    """jejak panas di belakang cincin yang terbang"""
    a, b = lepas(f, t, t0, tuju, nt, lama), lepas(max(t0 + .1, f - 3.2), t, t0, tuju, nt, lama)
    if f > t0 and a is not None and math.dist(a['pusat'][:2], b['pusat'][:2]) > 1.5:
        A0, B0 = b['pusat'], a['pusat']; d = B0 - A0; g = np.array([-d[1], d[0]]) / np.linalg.norm(d[:2]) * 3
        for j in (-1, 0, 1): percik_(un, A0[0] + g[0] * j, A0[1] + g[1] * j, B0[0] + g[0] * j, B0[1] + g[1] * j, p * (.8 if j == 0 else .5))


# ------------------------------------------------------------------ efek tiap babak
LEPAS = {4: (0, 15), 1: (0, 18), 5: (0, 21), 3: (1, 15), 2: (1, 18), 6: (1, 21)}          # cincin langit: (lengan, gambar saat lewat telapak)
def babak1(f, un, ov, tN, tF):
    """percik terlempar dari kedua tangan, berhenti, lalu mekar jadi enam cincin dengan pusaran biru dan tirai cahaya"""
    i = f + 8; bl = kun([(8, 0), (36, .1), (56, .6), (84, .9), (124, 1)], i); pud = 1 - ease((f - 110) / 10); tr = ease((f - 58) / 34) * pud
    kolam(un, 128, LANT, 44, 8, (.35 + .4 * math.exp(-max(0, f - 10) / 9) * (f >= 10)) * ease((f - 1) / 6) * pud, f)
    for x, w, y1, p, k, R in ((62, 13, 44, .85, 3, DINGIN), (104, 9, 34, .6, 5, TOSKA_), (152, 10, 38, .65, 6, DINGIN), (194, 13, 48, .95, 2, TOSKA_)): tirai2(un, x, w, y1, p * tr, f, k, R)
    if 1 <= f < 10: z = {}; fx.tarik(z, f, 54, 47, 5, 8 + 2 * f, 2, 26, m.KUNING, 8); fx.tarik(z, f + 3, 54, 47, 9, 5 + f, 2, 20, m.JINGGA, 7); ov.titik(z); melayang(un, f * 2.2, ease(f / 4), 3, 14)
    if 10 <= f < 26:
        q = f - 10; e = 1 - (1 - q / 16) ** 2; z = {}; fx.shock(z, 54, 72, 8 + 58 * e, m.KUNING, 235 * (1 - q / 16)); fx.shock(z, 54, 72, 5 + 47 * e, m.JINGGA, 220 * (1 - q / 16)); fx.shock(z, 54, 72, 3 + 34 * e, m.MERAH, 190 * (1 - q / 16)); lingkar(z, 54, 48, 8 + 32 * e, A(m.PIJAR, 220 * (1 - q / 16)), 2 if q < 4 else 1); un.titik(z)
        if q < 3: z = {}; [kilat(z, *h, [6, 4, 2][q], m.KUNING) for h in (tN, tF)]; ov.titik(z)
    debu_(un, f, 10, n=14, k=1.3); puing(un, f, 10, 12, 21, 1.5)
    if 47 <= f < 62: q = f - 47; e = 1 - (1 - q / 15) ** 2; z = {}; lingkar(z, 54, 40, 20 + 40 * e, A((122, 214, 255), 210 * (1 - q / 15)), 2 if q < 4 else 1); fx.shock(z, 54, 72, 10 + 50 * e, (122, 214, 255), 190 * (1 - q / 15)); un.titik(z)
    k = kun([(8, 0), (14, .7), (24, 1.05), (40, .95), (56, .45), (76, 0)], i); x, y = p1((kun([(8, 190), (32, 222), (56, 222), (124, 205)], i) / 480, kun([(8, 128), (32, 126), (56, 112), (124, 118)], i) / 480, 0, 0, 0, 0))[:2]; gumpal(un, x, y, 15, 7.5, k, f, 4, TOSKA_, .35)
    ayunan(un, f, 0, 112, API3 if f < 47 else AIR3)
    if f > 6: telapak(un, f, ease((f - 6) / 5) * (1 - ease((f - 100) / 10)), PANAS if f < 47 else DINGIN)
    L = []
    for n, P in s.A_CINCIN.items():
        c = p1(s._c480(P, i)); t, t0 = LEPAS[n]; tuju = p1((*[v / 480 for v in kunci([(w[0], w[1], w[2]) for w in P[:4]], 54)[:2]], 0, 0, 0, 0))[:2]; nt = gl.dari_elips(max(c[2], 1), max(c[3], .5), c[4]); g = lepas(f, t, t0, tuju, nt); mk = ease((i - 50) / 8)
        if g is None: continue
        ekor(un, f, t, t0, tuju, nt)
        for z in acak(n * 9, 9, 4):          # bara yang tercecer dari cincinnya
            t1 = t0 + z[0] * 22; u = (f - t1) / 13
            if 0 < u < 1: X = lepas(t1, t, t0, tuju, nt)['pusat']; un.px(X[0] + (z[1] - .5) * 8 * u, X[1] + 9 * u * u + (z[2] - .5) * 4, PANAS[int(3.9 * (1 - u))], 1.1 - u)
        if mk > 0:
            fs = {1: 200, 2: 170, 3: 210, 4: 60, 5: 20, 6: 200}[n] + (i - 60) * 1.6; pe = ease((c[2] - 3) / 5) * pud; selubung(un, c[0], c[1], max(c[2], 3), max(c[3], 2), c[4], bl * pe, f, k=n)
            for j in (3, 2, 1): e = p1(s._c480(P, i - 3 * j)); cincin_(un, ov, *e[:5], p=.5 / j * pe, fase=fs, utas=True)
            cincin_(un, ov, *c[:5], p=pe, fase=fs, isi=.95, f=f, k=n); a_ = max(g['R'], c[2]); g.update(pusat=np.array([*(np.array(g['pusat'][:2]) * (1 - mk) + np.array(c[:2]) * mk), 0.]), R=a_, put=f * .05 * (1 if n % 2 else -1), p=pud, **tebal(a_)); g['n'] = gl.arah(g['n'] * (1 - mk) + nt * mk)
        g['aura'] = PANAS if mk < .5 else DINGIN; L.append(g)
    gl.lukis(un, ov, L, f, lidah=.35 if f < 50 else .7, cahaya=.8)


def babak2(f, un, ov, tN, tF):
    """cincin raksasa mendatar mengitari kuda-kudanya; lembar biru terbuka dari tangan depan, serpih bara terseret di atas"""
    i = f + 8; msk = ease((f - 108) / 8) * (1 - ease((f - 202) / 6)); hx = kun([(118, 262), (130, 268), (158, 280), (180, 296), (206, 306), (212, 308)], i); pt = lambda c: (128 + (c[0] * 480 - hx) * .19, LANT + 13 - (372 - c[1] * 480) * .19, c[2] * 480 * .19, c[3] * 480 * .26, c[4] * .6); pan = float(kunci([(118, 0), (146, .22), (170, .52), (190, .80), (212, 1.02)], i)[0])
    kolam(un, 126, LANT, 60, 8, .5 * msk, f); bk = ease((f - 122) / 34) * msk; x, y = G(tF)
    # serpih bara: remah awan terbakar yang ikut bergeser dengan kamera
    w = (slice(0, 50), slice(None)); U_, V_ = (PX[w] + pan * 120 + f * .15) * .062, PY[w] * .13; n1 = fbm(U_, V_, 9, 4); n2 = fbm(U_ * 3.1, V_ * 3.1, 4, 3); wl = smooth(46 - PY[w], 0, 22) * smooth(PY[w], 1, 7); ma = wl * msk * smooth(n1, .545, .60); un.tumpuk(PANAS[0] * .55, ma * .85, w); un.tumpuk(tangga(PANAS, np.clip(.05 + 1.9 * (n2 - .34), 0, .8)), ma * (n1 > .565) * (n2 > .40), w)
    # lembar biru: pita-pita yang mekar dari telapak
    an = np.degrees(np.arctan2(y - PY, PX - x)); rr = np.hypot(PX - x, PY - y); wv = an + 5 * np.sin(rr * .07 - f * .16); al = fbm(wv * .16, rr * .035 - f * .09, 8, 3); lb = smooth(wv, -9, 3) * smooth(56 - wv, 0, 18) * smooth(rr, 3, 16) * smooth(100 * bk + 4 - rr, 0, 22) * (PX > x); v = lb * (.25 + 1.5 * (al - .30))
    for t, j, a_ in ((.16, 0, .55), (.36, 1, .62), (.55, 2, .75), (.72, 3, .85)): un.tumpuk(DINGIN[j], (v > t) * a_ * bk)
    for z in acak(17, 16, 4): u = (f / (12 + 10 * z[0]) + z[1]) % 1; t = math.radians(4 + 44 * z[2]); un.px(x + math.cos(t) * 84 * u, y - math.sin(t) * 84 * u, DINGIN[3 - int(2 * u)], bk * (1.1 - u)); un.px(x + math.cos(t) * (84 * u - 1.5), y - math.sin(t) * (84 * u - 1.5), DINGIN[1], bk * (1 - u))
    ayunan(un, f, 112, 204.9, API3, 8)
    L = []
    for z, P in enumerate(s.B_RAKSASA):
        c = s._c480(P, i); p = c[5] * msk; q = pt(c)
        if p < .04 or not KIRI - q[2] < q[0] < KIRI + LEBAR + q[2]: continue
        for j in (3, 2, 1): e = pt(s._c480(P, i - 2.5 * j)); cincin_(un, ov, *e, p=p * .45 / j, fase=90, utas=True)
        cincin_(un, ov, q[0], q[1] - 3, q[2] * 1.20, q[3] * 1.65, q[4], p=p * .8 * max(.35, bk), fase=-70 + f * 2, R1=DINGIN, R2=TOSKA_, lidah=.8, bara=.5, f=f, k=z + 9)
        cincin_(un, ov, *q, p=p, fase=90 + 25 * math.sin(f * .08 + z), isi=.8, f=f, R2=MADU, k=z)
        for g, (sk_, dk) in enumerate(((1., 1), (.70, -1))): L.append(dict(pusat=np.array([q[0], q[1] - 2 * g, -g * 2.]), n=gl.dari_elips(q[2], q[3], q[4], -1), R=q[2] * sk_, put=dk * f * .07, p=min(1, p * 1.1), depan='tangan', aura=PANAS if g == 0 else DINGIN, h=2.3 - .5 * g, t=1.0))
    gl.lukis(un, ov, L, f, lidah=.7, cahaya=.7)
    melayang(un, f, msk * .95, 7, 20); debu_(un, f, 172, x=50, n=8, k=.8); debu_(un, f, 192, x=60, n=8, k=.8)


def babak3(f, un, ov, tN, tF):
    """sapuan tangan dan kaki mengaduk udara jadi pusaran air dan awan"""
    ms = ease((f - 204) / 5); k = ease((f - 210) / 14) * (1 - ease((f - 245) / 6)); cx, cy = 128., LANT - 1.; X, Y = (PX - cx) / 62, (PY - cy) / 15; r = np.hypot(X, Y) + 1e-6; th = np.arctan2(Y, X); ph = 2.6 * np.log(r + .16) - (f - 205) * .17; n = fbm(np.cos(th + ph) * r * 3.3 + 5, np.sin(th + ph) * r * 3.3 + 5, 6, 4); n2 = fbm(np.cos(th + ph) * r * 9, np.sin(th + ph) * r * 9, 3, 2); tp = smooth(1.02 - r - (n - .5) * .55, 0, .16) * smooth(r, .10, .26); v = .30 + 1.9 * (n - .42) + .55 * (n2 - .5) - .12 * Y
    un.tumpuk(DINGIN[0] * .55, tp * k * .75); un.tumpuk(tangga(np.stack([DINGIN[0], TOSKA_[1], DINGIN[2], DINGIN[3]]), np.clip(v, 0, .99)), tp * k * np.clip(.35 + v, 0, 1) * (v > .12))
    for j, (e, w_) in enumerate(((1.0, 1.), (.68, .8))): cincin_(un, ov, cx, cy, 60 * e * (.55 + .45 * k), 14 * e * (.55 + .45 * k), 0, p=k * w_, fase=f * (8 - 2 * j) + 120 * j, R1=DINGIN, R2=TOSKA_, lidah=1.0 if j == 0 else .4, bara=.7, f=f * 2, k=j)
    nk = ease((f - 212) / 12) * (1 - ease((f - 242) / 7)); gl.lukis(un, ov, [dict(pusat=np.array([128., LANT - y0 - 3 * math.sin(f * .16 + j), 0.]), n=gl.dari_elips(1, .25, 5 * math.sin(f * .13 + j * 2), -1), R=(R_ + 6 * math.sin(f * .1 + j)) * (.4 + .6 * nk), put=f * (.16 if j else -.12), p=nk, depan='tangan', aura=DINGIN if j else PANAS, **tebal(R_ * .8)) for j, (R_, y0) in enumerate(((52, 5), (35, 15)))], f, lidah=.8)
    ayunan(un, f, 205, 247.9, AIR3, 9)
    for z in acak(5, 34, 5):          # titik air terlempar dari tepi pusaran
        u = (f / (13 + 12 * z[0]) + z[1]) % 1; t = z[2] * 6.28 + f * .06; e = 1 + .5 * u; X0, Y0 = cx + math.cos(t) * 60 * e * (.6 + .4 * z[3]), cy + math.sin(t) * 14 * e * (.6 + .4 * z[3]) - (34 * u - 30 * u * u) * z[4]; un.px(X0, Y0, DINGIN[3 - int(2.5 * u)], k * (1.1 - u)); un.px(X0, Y0 + 1, DINGIN[1], k * (.7 - u))
    kolam(un, 128, LANT, 44, 8, .4 * ms * (1 - k), f); melayang(un, f, (1 - k) * ms * .9, 8, 16)
    for z in acak(23, 12, 4):          # goresan angin sebelum pusarannya jadi
        u = (f / 15 + z[0]) % 1; t = z[1] * 6.28 + 2.4 * u; q = (1 - ease((f - 224) / 10)) * ms * math.sin(math.pi * u)
        for j in range(7): un.px(cx + math.cos(t - j * .05) * (30 + 32 * z[2]), cy + math.sin(t - j * .05) * (8 + 7 * z[2]), DINGIN[2 - j // 3], q * (1 - j / 8))


def utuh(x, y, a, b, rot, atas=5.):
    """mengecilkan elips yang menembus tepi atas sel; titik terbawahnya tidak berpindah"""
    t = math.radians(rot); e = math.hypot(a * math.sin(t), b * math.cos(t)); q = min(1., (y + e - atas) / max(1e-6, 2 * e)); return x, y + e * (1 - q), a * q, b * q, rot


def babak4(f, un, ov, tN, tF):
    """tujuh cincin menari di atasnya mengikuti tangannya; cincin kecil terus lepas dari kedua lengan dan menyatu dengan cincin di atas"""
    i = f + 8; pud = ease((f - 245) / 7) * (1 - ease((f - 329) / 7)); pt = lambda c: utuh(128 + (c[0] * 480 - 490) * .17, 7 + c[1] * 480 * .2, c[2] * 480 * .17, c[3] * 480 * .19, c[4]); ff = dict(a=250, b=260, c=230, d=60, e=200, f=300, g=200); kolam(un, 128, LANT, 48, 8, .5 * pud, f, DINGIN if f < 285 else PANAS); H = {}
    for j, (x, w_, y1, R) in enumerate(((60, 15, 40, DINGIN), (128, 16, 30, TOSKA_), (196, 15, 40, DINGIN))): tirai2(un, x, w_, y1, .42 * pud, f, j + 2, R)
    for n, P in s.D_CINCIN.items():
        g = lambda q: s._c480(P, max(q, 252)); c = g(i); p = c[5] * pud
        if p < .04: continue
        R1, R2 = (DINGIN, TOSKA_) if n == 'd' else (PANAS, DINGIN); H[n] = pt(c)
        for j in (5, 4, 3, 2, 1): e = g(i - 1.5 * j); cincin_(un, ov, *pt(e), p=p * .62 * .74 ** (j - 1), fase=ff[n] + f * 2, utas=True, R1=R1, R2=R2)
        cincin_(un, ov, *pt(c), p=p, fase=ff[n] + f * 2, isi=.75, f=f * 1.5, R1=R1, R2=R2, k=ord(n), lidah=1.1)
    L = [dict(pusat=np.array([H[n][0], H[n][1], -j]), n=gl.dari_elips(H[n][2], H[n][3], H[n][4]), R=max(3., H[n][2]), put=f * .05 * (1 if j % 2 else -1), p=min(1, s._c480(s.D_CINCIN[n], max(i, 252))[5] * pud * 1.2), aura=DINGIN if n in 'ad' else PANAS, **tebal(H[n][2])) for j, n in enumerate(H)]
    for z, t0 in enumerate(range(256, 318, 7)):          # cincin kecil dari lengan, bergantian kiri dan kanan
        t = z % 2; nn = [n for n in ('dab' if t == 0 else 'cef') if n in H]
        if not nn or not t0 - 5 <= f < t0 + 19: continue
        n = nn[z // 2 % len(nn)]; g = lepas(f, t, t0, H[n][:2], gl.dari_elips(*H[n][2:]), 17); g.update(R=g['R'] * (1 + 1.1 * ease((f - t0 - 9) / 9)), p=g['p'] * (1 - ease((f - t0 - 14) / 5)), aura=PANAS); ekor(un, f, t, t0, H[n][:2], gl.dari_elips(*H[n][2:]), 17, .8); L.append(g)
    gl.lukis(un, ov, L, f, lidah=.5, cahaya=.6)
    for P, R in (([(252, 300, 190, 16, 5, .45), (300, 380, 190, 18, 5, .5), (314, 470, 190, 15, 7, .85), (324, 430, 200, 18, 9, .9), (344, 170, 215, 20, 9, .7)], DINGIN), ([(290, 640, 200, 5, 3, 0), (304, 660, 190, 10, 5, .7), (314, 690, 170, 10, 9, .85), (336, 648, 195, 10, 8, .95), (344, 560, 205, 16, 10, 1.)], KREM)):
        v = kunci(P, i); x, y = 128 + (v[0] - 490) * .17, 7 + v[1] * .2; gumpal(un, x, y, v[2], v[3], v[4] * pud, f, 7, R)
        if v[4] * pud > .5:
            for j in range(12): t = j * .5236 + f * .03; l_ = (7 + 9 * vn(np.array([j * 2.3]), np.array([f * .22]), 5)[0]) * v[4]; [un.px(x + math.cos(t) * (4 + e), y + math.sin(t) * (3 + e) * .8, R[3 - int(2.9 * e / l_)], pud * (1 - e / l_)) for e in range(int(l_))]
    ayunan(un, f, 248, 335.9, API3, 8); telapak(un, f, pud, PANAS); melayang(un, f, pud * .8, 9, 14, DINGIN)


def babak5(f, un, ov, tN, tF):
    """dua tiang cahaya tegak: inti bergaris, dua serat melilit, butir cahaya naik, cipratan di kakinya"""
    k = ease((f - 330) / 5) * (1 - ease((f - 343) / 6)); kolam(un, 128, LANT, 62, 8, .6 * k, f, DINGIN); kt = k; k = min(1, k * 2.2); h = smooth(PY, 0, 24) * (PY <= LANT) * k
    for q, (x, w, R, p) in enumerate(((92, 9, KREM, 1.), (166, 8, TOSKA_, 1.), (78, 3.2, DINGIN, .8), (180, 3.2, DINGIN, .8))):
        w0, w = w, w * (.18 + .82 * kt); n = vn(PX * .95 + q * 7, PY * .055 + f * .5, 6); n2 = vn(PX * .5 + q, PY * .16 + f * .9, 3); d = np.abs(PX - x) + 2.6 * (n - .5) + 1.4 * (n2 - .5); un.tumpuk(R[0], np.exp(-np.maximum(d - w, 0) / 3.4) * (d < w + 10) * h * p * .6); un.tumpuk(R[1], (d < w) * h * p * .75); un.tumpuk(R[2], (d < w * .72) * h * p * (.35 + .8 * n2)); un.tumpuk(R[3], (d < w * .34) * h * p)
        if w0 > 5:
            for j in (0, 1): sd = np.sin(PY * .115 + f * .55 + math.pi * j); e = np.abs(PX - x - (w + 2.5) * sd); dp = np.cos(PY * .115 + f * .55 + math.pi * j) > 0; un.tumpuk(R[1], (e < 1.4) * dp * h * .8); un.tumpuk(R[3], (e < .6) * dp * h)
            for z in acak(60 + q, 22, 4): u = (f / (10 + 9 * z[0]) + z[1]) % 1; X = x + (z[2] - .5) * 2.9 * w; [un.px(X, LANT - 104 * u + e, R[3 - e], k * (1 - .8 * u) * (1 - e * .3)) for e in range(3)]
            z = {}; r = 1 + (f * .9 + q * 3) % 9; fx.shock(z, x - SX, 73, w + r * 1.6, tuple(int(v * 255) for v in R[2]), 220 * k * (1 - r / 10)); un.titik(z)
            for z in acak(80 + q + f // 3, 10, 3): t = (z[0] - .5) * 2.6; [un.px(x + t * (w + e * .8), LANT - e * (1.6 - abs(t)) * 1.3, R[3 - e // 2], k * (1 - e / 7)) for e in range(6)]
    ayunan(un, f, 336, 341.9, API3, 6)


# sepuluh cincin raksasa yang ditarik dari tanah: sudut mengelilingi hero, jari-jari, tinggi pusat, jarak dari sumbu, condong, cahaya, gambar mulai, logam di ujungnya
RAKSASA = [(98, 34, 34, 26, 0, DINGIN, 350, gl.PERSIK), (82, 27, 16, 26, 0, PANAS, 352, gl.PERSIK), (172, 36, 15, 3, 3, DINGIN, 346, gl.LAUT), (8, 36, 15, 3, -3, PANAS, 347, gl.PERSIK), (157, 43, 45, 3, -4, DINGIN, 348, gl.ES), (23, 43, 45, 3, 4, TOSKA_, 349, gl.PERSIK),
           (127, 45, 49, 4, -5, DINGIN, 350, gl.ES), (53, 45, 49, 4, 5, TOSKA_, 351, gl.LAUT), (207, 16, 7, 15, 5, TOSKA_, 353, gl.LAUT), (-27, 16, 7, 15, -5, DINGIN, 354, gl.ES)]
def raksasa(f):
    """-> (daftar cincin, daftar titik tempat cincinnya menembus lantai) pada gambar f"""
    L, T = [], []; tgn = lengan_(f)
    for j, (ph, Rr, tg, jr, co, au, t0, uj) in enumerate(RAKSASA):
        q = f - t0
        if q < 0: continue
        e = 1 - (1 - min(1, q / 12)) ** 2.2; bk = ease((q + 1) / 13); br = ease((q - 3) / 9) * (1 - ease((f - 402) / 8)); kr = ph > 90; ph0 = 90 + (ph - 90) * .55; a = ph0 + (ph - ph0) * bk + (3.5 * math.sin(f * .075 + j * 1.3) + (-1 if kr else 1) * .05 * (f - 365)) * bk * (j > 1); p = math.radians(a)
        y = -(Rr + 5) + (tg + Rr + 5) * e + 4 * math.sin(math.pi * min(1, q / 17)) + 1.4 * math.sin(f * .10 + j * 1.7) * bk; r = Rr + jr; pus = gl.layar(r * math.cos(p), y, 7 + r * math.sin(p)); n = gl.tegak(a, co * bk); R_ = Rr; put = f * .055 * (1 if j % 2 else -1); w = ease((f - 401 - .6 * j) / 9.5); t = 0 if kr else 1
        if w > 0:          # dipanggil pulang: mengecil dan masuk ke lengan
            sk, tp = tgn[t]; d = gl.arah((*(tp - sk), .55)); tj = np.array([*(sk + (tp - sk) * (1.25 - .75 * ease((w - .75) / .25))), 0.]); pus = pus * (1 - w) + tj * w; R_ = Rr * (1 - w) + 4.0 * w; n = gl.arah(n * (1 - w) + (d if d @ n > 0 else -d) * w)
        pl = 1 - ease((f - 410 - .5 * j) / 3)
        if pl > .04: L.append(dict(pusat=pus, n=n, R=R_, put=put, p=pl, aura=au, tanah=w < .55, depan='lantai' if w < .5 else 'tangan', bodi=gl.EMAS * (1 - .8 * br) + gl.PERSIK * .8 * br, ujung=uj, bara=.95 * br, **{**tebal(R_), 'h': tebal(R_)['h'] * (1.15 if w < .5 else 1)}))
        if w < .3 and abs(y) < Rr:
            c0 = Rr * math.sqrt(1 - (y / Rr) ** 2)
            for g in (-1, 1): X, Z = (r + g * c0) * math.cos(p), 7 + (r + g * c0) * math.sin(p); T.append((*gl.layar(X, 0, Z)[:2], q, j * 2 + (g > 0), au, 1 - w / .3))
    return L, T


def babak6(f, un, ov, tN, tF):
    """tanah dihantam sampai retak, cincin-cincin raksasa menembus lantai dan merekah mengelilinginya, pilar api menyapu mendekat, lalu semua cincin dipanggil pulang ke lengannya"""
    i = f + 8; u = min(1.1, max(0, (f - 342) / 60)); k = ease((f - 345) / 2) * (1 - ease((f - 405) / 10)); tb = 1.5 - .6 * u; q = lambda x, y: (128 + x * .2, LANT - (410 - y) * .24); a = 24 * u; buka = ease((f - 346) / 9); lp = 1 - ease((f - 405) / 10)
    if 342 <= f < 347: melayang(un, f * 3, ease((f - 341) / 3), 3, 18); z = {}; fx.tarik(z, f, 54, 50, 6, 14, 3, 30, m.KUNING, 9); un.titik(z)
    if f >= 346:          # retakan lantai yang menyala lalu mendingin
        pr = ease((f - 346) / 5); dg = 1 - .55 * ease((f - 366) / 30)
        for j, e in enumerate(acak(91, 11, 5)):
            t = (j + .5 * e[0]) / 11 * 6.283; X, Y = 128., LANT + 1.; n = int((10 + 17 * e[1]) * pr)
            for l_ in range(n): t2 = t + .75 * math.sin(l_ * .55 + 9 * e[2]) * (.4 + e[3]); X += 1.55 * math.cos(t2); Y += .40 * math.sin(t2); un.px(X, Y, PANAS[max(0, min(3, int(3.6 * dg * (1 - l_ / n) + .5)))], lp); un.px(X, Y + 1, BATUAN[0], lp * .8)
        kolam(un, 128, LANT - 3, 92, 19, .85 * lp * (.6 + .4 * dg), f)
        for j, (ph, Rr, tg, jr, co, au, t0, _) in enumerate(RAKSASA):          # retakan yang merambat dari titik hantam ke tempat cincinnya akan muncul
            if j < 2 or j in (6, 7): continue
            c0 = Rr * math.sqrt(1 - (tg / Rr) ** 2) if tg < Rr else 0; p_ = math.radians(ph); X1, Y1 = gl.layar((Rr + jr + c0) * math.cos(p_), 0, 7 + (Rr + jr + c0) * math.sin(p_))[:2]; pj = ease((f - 345) / max(1.5, t0 - 344)); nl = int(abs(X1 - 128) * pj)
            for l_ in range(nl): u_ = l_ / max(1, abs(X1 - 128)); z_ = (abs((l_ + 4 * j) % 14 - 7) - 3.5) * .42 + (abs((l_ + j) % 5 - 2.5) - 1.2) * .35; X, Y = 128 + (X1 - 128) * u_, LANT + 1 + (Y1 - LANT) * u_ + z_; un.px(X, Y, PANAS[max(0, min(2, int(2.7 * dg * (1 - .55 * u_))))], lp); un.px(X, Y + 1, PANAS[0] * .45, lp * .9)
    if 346 <= f < 364:
        v = f - 346; e = 1 - (1 - v / 18) ** 2; z = {}; fx.shock(z, 54, 72, 10 + 74 * e, m.PIJAR, 240 * (1 - v / 18)); fx.shock(z, 54, 72, 7 + 60 * e, m.KUNING, 220 * (1 - v / 18)); fx.shock(z, 54, 72, 5 + 44 * e, m.JINGGA, 200 * (1 - v / 18)); un.titik(z)
        if v < 3: z = {}; kilat(z, 54, 68, [13, 9, 5][v], m.KUNING); un.titik(z)
    debu_(un, f, 346, n=18, k=1.7); puing(un, f, 346, 26, 33, 2.4)
    if f < 380:
        kp = (1 - ease((f - 362) / 18)) * ease((f - 345) / 4)
        for z in acak(3, 60, 4):          # pancuran bintang di kiri atas
            v = (f / 24 * (.7 + .8 * z[0]) + z[1]) % 1; X, Y = 34 + 74 * z[2] + 15 * v, 2 + 78 * z[3] + 13 * v * v; [un.px(X - e, Y - e * .55, DINGIN[3 - e], kp * (.5 + .5 * z[0]) * (1 - v) * (1 - .28 * e) * 1.2) for e in range(3)]
    Lr, Tt = raksasa(f)
    ks = ease((f - 349) / 9) * (1 - ease((f - 400) / 9))
    def sumbu(p):
        """tiang cahaya tempat semua cincinnya bertemu: ramping di tengah, mekar di atas dan di lantai"""
        w_ = jendela(128, 56, 34, 57); X, Y = PX[w_] - 128, PY[w_]; lb = 2.6 + 7.5 * np.clip(np.abs(Y - 60) / 52, 0, 1) ** 2.4; n = vn(PX[w_] * .85, Y * .06 + f * .42, 8); d = np.abs(X) / lb + (n - .5) * .9; h = smooth(Y, 2, 30) * (Y <= LANT + 1) * p
        un.tumpuk(KREM[0], np.exp(-np.maximum(np.abs(X) - lb, 0) / 5) * h * .5, w_); [un.tumpuk(KREM[c_], (d < t_) * h * q_, w_) for c_, t_, q_ in ((1, 1.05, .6), (2, .70, .8), (3, .38, .95))]
    if ks > .03: sumbu(ks)
    def tembus(x, y, q_, z, au, p, depan):
        """lubang menyala, retakan, dan gundukan tanah di tempat cincinnya menembus lantai"""
        bs = math.exp(-q_ / 9)
        if not depan: kolam(un, x, y, 15, 5.5, 1.1 * p, f, au); w_ = jendela(x, y, 9, 4); r_ = np.hypot((PX[w_] - x) / 6.5, (PY[w_] - y) / 2.3); un.tumpuk(au[1], (r_ < 1.35) * p * .9, w_); un.tumpuk(au[3], (r_ < .9) * p, w_)
        if not depan:
            for e in acak(300 + z, 12, 5): u_ = (f / (8 + 7 * e[0]) + e[1]) % 1; tg = (7 + 24 * bs) * (.4 + .6 * e[3]); un.px(x + (e[2] - .5) * (8 + 14 * u_), y - tg * (u_ * 2 - u_ * u_ * 1.3), (au if e[4] > .4 else PANAS)[3 - int(2.9 * u_)], p * (1.2 - u_) * (.6 + bs))
            for j_ in range(4): X, Y, t_ = x, y + 1., [.25, 2.75, .9, 2.2][j_]; [(un.px(X + 1.5 * l_ * math.cos(t_), Y + .5 * l_ * math.sin(t_) + (l_ * 5 + z + j_) % 2, PANAS[max(0, 2 - l_ // 2)], p)) for l_ in range(3, 8)]
            return
        for e in acak(500 + z, 11, 3): X, Y = x + (e[0] - .5) * 13, y + 1.6 - 2.4 * e[1] * (1 - abs(e[0] - .5) * 1.6); [un.px(X + a_, Y + b_, BATUAN[max(0, min(3, 2 - a_ - b_ + (e[2] > .6)))], p) for a_ in (0, 1) for b_ in (0, 1)]
        for l_ in range(9): un.px(x - 4 + l_, y + 2.6 - .10 * (l_ - 4) ** 2, au[2 if (l_ + f // 3) % 3 else 3], p * .9)
        if q_ < 24: d_ = fx.Puffs([(0, x - SX + (h - 3) * 1.1, y - SY, (h - 3) * .20, .55 + .16 * (h % 3), 1.5 + .4 * (h % 3), 11 + 2 * (h % 5)) for h in range(7)], [(196, 160, 138), (138, 102, 96), (88, 62, 70)]); un.titik(d_.at(q_, None))
    for t_ in Tt: tembus(*t_, False)
    for z, t0 in enumerate((348, 351, 354)): puing(un, f, t0, 9, 60 + z, 1.9, 128 + (-34, 36, 0)[z], 70)
    gl.lukis(un, ov, Lr, f, lidah=1.0, cahaya=.9)
    if ks > .03: sumbu(ks * .55)          # logamnya memutih di sumbu
    for t_ in Tt: tembus(*t_, True)
    if 408 <= f < 414: z = {}; [kilat(z, *h, [3, 5, 6, 5, 4, 2][f - 408], m.KUNING) for h in (tN, tF)]; ov.titik(z)
    # pilar
    pq = ease((f - 341) / 8) * (1 - ease((f - 402) / 11)); pk = min(1, pq * 1.8)
    if pk > .03:
        xa = kun([(348, 960), (355, 912), (362, 850), (370, 790), (380, 742), (392, 716), (404, 704), (420, 722)], i) - 505; xb = kun([(348, 800), (355, 770), (362, 706), (370, 640), (380, 622), (392, 612), (404, 622), (420, 662)], i) - 505; wd = kun([(348, 34), (355, 46), (362, 62), (374, 100), (390, 92), (404, 118), (420, 124)], i) * .10 * (.22 + .78 * pq); vv = np.clip(PY / LANT, 0, 1.1); cx = 128 + 14 + (xa + (xb - xa) * vv ** .9) * .20; j_ = (slice(None), slice(120, 256)); X_, Y_, cx = PX[j_], PY[j_], cx[j_]; vv = vv[j_]
        x = (X_ - cx) / (wd * (1.06 - .16 * vv)); t = f / 24; x = x + (fbm(X_ * .05, Y_ * .05 + t * 3, 4, 3) - .5) * .6; al = fbm(x * 2.2 + 9, Y_ * .035 + t * 5, 11, 3); a2 = fbm(x * 4.5, Y_ * .055 + t * 8, 6, 3); a3 = fbm(X_ * .30, Y_ * .085 + t * 9, 2, 2); mm = np.abs(x) + (al - .5) * 1.0 + (a2 - .5) * .4 - np.clip(a3 - .52, 0, 1) * 2.6; h = smooth(Y_, 0, 18) * (Y_ < LANT + 1.5 * np.cos(x * 1.4)) * pk; pu = ease((f - 348) / 22); lilit = np.sin(x * 1.5 + Y_ * .13 - f * .75); v = .10 + 1.0 * al * (1.15 - .5 * np.abs(x)) + .75 * (a2 - .45) + .22 * (lilit > .72) - .20 * (lilit < -.80)
        RP_ = PANAS if pu < .6 else MADU; tos = (-x + (al - .5) * 1.3 > .75 - .75 * ease((f - 374) / 14)) & (f > 358); wr = np.where(tos[..., None], tangga(TOSKA_, np.clip(v - .02, 0, .99)), tangga(RP_, np.clip(v + .04, 0, .99))); un.tumpuk(np.where(tos[..., None], TOSKA_[0], PANAS[0]), h * .62 * np.exp(-np.maximum(mm - 1, 0) * wd / 3.2), j_); un.tumpuk(np.where(tos[..., None], TOSKA_[0], PANAS[0]), h * (mm < 1.10), j_); un.tumpuk(wr, h * (mm < .97), j_)
        xk = 128 + 14 + xb * .20; z = {}
        for e, c in ((1.3, m.KUNING), (1.75, m.JINGGA if pu < .5 else (118, 226, 206)), (2.3, m.MERAH if pu < .5 else (52, 168, 164))): fx.ring(z, xk - SX, 73, wd * e + 2 * math.sin(f * .6 + e), 1.9 * e, A(c, 235 * pk / e ** .4), gap=lambda d, e=e: (d * 3 + f * 31 * (1 if e < 1.5 else -1)) % 360 < 110)
        un.titik(z); R3 = lambda X: TOSKA_ if pu > .5 and X < xk else PANAS
        for z in acak(120 + f // 2, 18, 3): t = (z[0] - .5) * 3.2; l_ = int((4 + 9 * z[1]) * (1 - .22 * abs(t))); [un.px(xk + t * wd * .9 + t * e * .35, LANT - e * .9, R3(xk + t)[3 - int(3.9 * e / (l_ + 1))], pk * (1 - e / (l_ + 1))) for e in range(l_)]          # mahkota cipratan
        for z in acak(77, 26, 5): v = (f / (11 + 9 * z[0]) + z[1]) % 1; X = xk + (z[2] - .5) * wd * (2.4 + 3 * v) + (xa - xb) * .2 * v * .9; Y = LANT - 96 * v * (.5 + .5 * z[3]); un.px(X, Y, R3(X)[3 - int(2.9 * v)], pk * (1.1 - v)); un.px(X, Y + 1, R3(X)[1], pk * (.8 - v))
        if 366 < f < 404 and f % 8 < 3: petir(un, G(tF), (xk - wd, 78), f, 9, TOSKA_, pk, 4)
    ayunan(un, f, 342, 413.9, API3, 8); telapak(un, f, ease((f - 350) / 5) * lp, KREM)


def babak7(f, un, ov, tN, tF):
    """cincin apinya pecah: pecahannya berputar ke luar, percik melesat lalu jatuh dan memantul, asap tersisa"""
    q = f + 8 - 425.5; kolam(un, 128, LANT, 40, 8, .4 if q <= 0 else .9 * math.exp(-q / 7), f)
    if q <= 0: z = {}; fx.tarik(z, f, 54, 42, 5, 16, 19, 40, m.KUNING, 9); un.titik(z); melayang(un, f * 2, .9, 3, 16); return
    cx, cy = 128., 39 + 42.; e = 1 - math.exp(-q / 6); rad = 74 * e; z = {}; v = q / 9; r = np.hypot(PX - cx, (PY - cy) / .88); n = fbm((PX - cx) * .085, (PY - cy) * .085 - f * .12, 3, 4); n2 = fbm(PX * .2, PY * .2 - f * .2, 6, 2)
    if v < 1: B_ = 1.25 - r / (15 + 42 * min(1, v * 1.5)) + 1.5 * (n - .5) - .9 * v; [un.tumpuk(PANAS[j], (B_ + .25 * (n2 - .5) > t) * min(1, 1.6 * (1 - v)) * .95) for t, j in ((.10, 0), (.32, 1), (.56, 2), (.82, 3))]
    if 4 < q < 19: as_ = np.exp(-((r - 26 - 30 * e) / 13) ** 2) * (n + .12 * (n2 - .5)); a_ = 1 - (q - 4) / 15; un.tumpuk(BATUAN[0], (as_ > .46) * a_ * .75); un.tumpuk(BATUAN[1], (as_ > .55) * a_ * .7)
    if q < 6: kilat(z, 54, 42, [20, 16, 12, 8, 5, 3][int(q)], m.KUNING)
    if q < 16: v = q / 16; o = 1 - (1 - v) ** 2; lingkar(z, 54, 42, 18.5 + 58 * o, A(m.PIJAR if q < 5 else m.JINGGA, 235 * (1 - v)), 2 if q < 6 else 1); lingkar(z, 54, 42, 14 + 44 * o, A(m.KUNING, 180 * (1 - v)), 1); [fx.shock(z, 54, 72, 8 + 64 * o * g, c, 225 * (1 - v)) for g, c in ((1, m.PIJAR), (.82, m.KUNING), (.62, m.JINGGA))]
    un.titik(z)
    for j, w_ in enumerate(acak(55, 12, 4)):          # pecahan cincin: busur pendek yang berputar
        t = (j + .4 * w_[0]) / 12 * 6.283; D_ = 18.5 + rad * (.55 + .5 * w_[1]); X, Y = cx + D_ * math.cos(t), cy + .86 * D_ * math.sin(t) + .055 * q * q; put = t + 1.57 + q * (.35 + .4 * w_[2]) * (1 if j % 2 else -1); l_ = 5 * (1 - q / 21); a_ = min(1, 1.6 * (1 - q / 17))
        if l_ > .8 and a_ > 0 and Y < LANT + 1:
            for g in np.arange(-l_, l_ + .1, .5): bk = .055 * g * g; X1, Y1 = X + g * math.cos(put) - bk * math.sin(put), Y + g * math.sin(put) + bk * math.cos(put); un.px(X1, Y1 + 1, PANAS[0], a_); un.px(X1, Y1, PANAS[3 if abs(g) < l_ * .35 else 2 if abs(g) < l_ * .7 else 1], a_)
    for j, w_ in enumerate(acak(11, 46, 3)):
        t = 2 * math.pi * (j + .6 * (w_[0] - .5)) / 46; v = .5 + .62 * w_[1]; r1 = 18.5 + rad * v; r0 = max(18.5 * min(1, q / 3), r1 - (38 * math.exp(-q / 8) + 3) * v); jt = .075 * q * q; p = min(1, 1.5 * math.exp(-q / 9)) * (.7 + .4 * w_[2]) * (1 - ease((q - 11) / 8)); y0, y1 = cy + .84 * r0 * math.sin(t) + jt * .7, cy + .84 * r1 * math.sin(t) + jt
        if y1 > LANT: y1 = LANT - (y1 - LANT) * .3; y0 = min(y0, LANT)
        if p > .06:
            if q < 9 and j % 2: percik_(un, cx + r0 * math.cos(t) + 1, y0 + 1, cx + r1 * math.cos(t), y1 + 1, p * .7)
            percik_(un, cx + r0 * math.cos(t), y0, cx + r1 * math.cos(t), y1, p)
    for w_ in acak(66, 26, 5): t0 = 2 + 9 * w_[0]; g = (q - t0) / (9 + 7 * w_[1]); un.px(cx + (w_[2] - .5) * 130 + 5 * math.sin(q * .4 + w_[3] * 9), 34 + 60 * w_[4] + 22 * g * g, PANAS[int(3.9 * (1 - g))], 1.1 - g) if 0 < g < 1 else None          # abu bara melayang turun
    ayunan(un, f, 414, 437, API3, 8, .9)


BABAK = [(0, 122, babak1), (108, 209, babak2), (205, 250, babak3), (245, 342, babak4), (331, 350, babak5), (341, 418, babak6), (414, 438, babak7)]
NAMA = [('percik', 0), ('kuda_kuda', 112), ('sapuan', 205), ('menari', 248), ('tiang', 336), ('bunga', 342), ('pecah', 414)]


def gambar(f):
    """-> (RGBA 192x128, topeng piksel badan yang tidak tertutup efek)"""
    B, c = badan(f); tN, tF = tangan(f); un, ov = Lapis(), Lapis()
    for a, b, g in BABAK:
        if a <= f < b: g(f, un, ov, tN, tF)
    un.titik(c); h, w = B.shape[:2]; o = np.dstack([un.c, un.a]); al = np.zeros((K.T, K.L), bool); y0, x0 = SY, SX; bd = np.zeros((K.T, K.L, 4), np.uint8); hh = min(h, K.T - y0); bd[y0:y0 + hh, x0:x0 + w] = B[:hh]; al = bd[..., 3] > 0; o = np.round(np.clip(o, 0, 1) * 255).astype(np.uint8); o[al] = bd[al]
    d = ov.a > 0; q = ov.a[d][:, None]; ba = o[d][:, 3:] / 255.; ha = q + ba * (1 - q); o[d] = np.round(np.concatenate([(ov.c[d] * 255 * q + o[d][:, :3] * ba * (1 - q)) / np.maximum(ha, 1e-6), ha * 255], 1)).astype(np.uint8); o[o[..., 3] == 0] = 0
    z = slice(KIRI, KIRI + LEBAR); return o[:, z], (al & ~d)[:, z], bd[:, z]


def di_latar(a, k): t = Image.fromarray(a); W_ = Image.new('RGB', t.size, LATAR); W_.paste(t, (0, 0), t); return W_.resize((t.width * k, t.height * k), 0)


def semua():
    from multiprocessing import Pool
    os.makedirs(O, exist_ok=True)
    with Pool() as p: H = p.map(gambar, range(N), chunksize=6)
    F = [h[0] for h in H]; k, kol = 2, 8; L = list(range(0, N, 3)); V = Image.new('RGB', (kol * LEBAR * k, -(-len(L) // kol) * TINGGI * k), LATAR)
    for j, f in enumerate(L): x, y = j % kol * LEBAR * k, j // kol * TINGGI * k; V.paste(di_latar(F[f], k), (x, y)); nomor(V, x + 6, y + 4, f)
    V.save(O + '/lakon_lembar.png', optimize=True); kl = 24; T = Image.new('RGBA', (kl * LEBAR, -(-N // kl) * TINGGI)); J = []
    for f, a in enumerate(F): x, y = f % kl * LEBAR, f // kl * TINGGI; T.paste(Image.fromarray(a), (x, y)); J.append(dict(gambar=f, aksi=[n for n, b in NAMA if f >= b][-1], x=x, y=y, w=LEBAR, h=TINGGI))
    T.save(O + '/lakon_transparan.png', optimize=True); json.dump(dict(lembar='lakon_transparan.png', fps=24, sel=[LEBAR, TINGGI], jangkar=[128 - KIRI, LANT], bingkai=J), open(O + '/lakon_transparan.json', 'w'), indent=1)
    p = subprocess.Popen(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{LEBAR}x{TINGGI}', '-r', '24', '-i', '-', '-vf', 'scale=iw*6:ih*6:flags=neighbor', '-c:v', 'libx264', '-crf', '16', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', O + '/lakon.mp4'], stdin=subprocess.PIPE)
    for a in F: p.stdin.write(di_latar(a, 1).tobytes())
    p.stdin.close(); assert p.wait() == 0; print('lembar', V.size, len(L), 'sel; transparan', T.size, N, 'gambar')
    asli = {tuple(int(v) for v in c[:3]) for c in m.h.P.values()}; sal = [f for f, (o, t, b) in enumerate(H) if not (o[t] == b[t]).all() or not {tuple(int(v) for v in c) for c in np.unique(b[b[..., 3] > 0][:, :3], axis=0)} <= asli]; hil = [f for f, (o, t, b) in enumerate(H) if (b[..., 3] > 0).sum() < 350]
    D = [float(np.abs(a.astype(int) - b.astype(int)).mean()) for a, b in zip(F, F[1:] + F[:1])]; print('piksel hero terlihat', sum(int(h[1].sum()) for h in H), 'dari', sum(int((h[2][..., 3] > 0).sum()) for h in H), '| berubah:', sal or 'tidak ada', '| hero hilang:', hil or 'tidak ada', '| kembar:', [f for f, d in enumerate(D) if d < .01] or 'tidak ada'); print('loncatan terbesar', [(f, round(D[f], 1)) for f in np.argsort(D)[::-1][:8]], 'tengah', round(float(np.median(D)), 2), 'putaran', round(D[-1], 2)); return not (sal or hil)


if __name__ == '__main__': sys.exit(0 if semua() else 1)
