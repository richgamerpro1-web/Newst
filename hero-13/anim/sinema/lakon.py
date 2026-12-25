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
from aksi import fx, A, kilat, lingkar, pita as jejak_ayun, tanah
from cetak import nomor, LATAR, O

m = tk.m; K = Kisi(128); PX, PY = np.meshgrid(np.arange(K.L) + 0., np.arange(K.T) + 0.); SX, SY = 74, 39          # rig (54,73) -> kisi (128,112)
KIRI, LEBAR, TINGGI, N = 32, 192, 128, 438; TEPI = np.clip(np.minimum(np.minimum(PX - KIRI, KIRI + LEBAR - 1 - PX) / 24, np.minimum(PY, K.T - 1 - PY) / 10), 0, 1)          # efek memudar sebelum tepi sel, tidak terpotong
C = lambda *q: np.array(q, np.float32) / 255
PANAS = np.stack([C(*m.MERAH), C(*m.JINGGA), C(*m.KUNING), C(*m.PIJAR)]); DINGIN = np.stack([C(36, 84, 214), C(58, 146, 246), C(122, 214, 255), C(232, 250, 255)]); TOSKA_ = np.stack([C(24, 104, 122), C(52, 168, 164), C(118, 226, 206), C(222, 255, 240)]); KREM = np.stack([C(236, 128, 104), C(250, 178, 146), C(255, 222, 196), C(255, 248, 236)]); MADU = np.stack([C(238, 148, 62), C(252, 194, 92), C(255, 226, 144), C(255, 248, 214)])
tangga = lambda R, v: R[np.clip((np.asarray(v) * 4).astype(int), 0, 3)]
FASE = 272 / N          # 17 putaran pola api tepat dalam satu putaran adegan


class Lapis:
    """lapisan RGBA; urutan panggilan = urutan tumpuk"""
    def __init__(s_): s_.c = np.zeros((K.T, K.L, 3), np.float32); s_.a = np.zeros((K.T, K.L), np.float32)
    def tumpuk(s_, c, a): a = np.round(np.clip(a * TEPI, 0, 1) * 8) / 8; o = a + s_.a * (1 - a); s_.c = np.where(o[..., None] > 0, (c * a[..., None] + s_.c * (s_.a * (1 - a))[..., None]) / np.maximum(o, 1e-6)[..., None], 0); s_.a = o
    def titik(s_, d):
        for (x, y), v in d.items():
            X, Y = x + SX, y + SY
            if 0 <= X < K.L and 0 <= Y < K.T: a = v[3] / 255 * (1 if TEPI[Y, X] > .5 else TEPI[Y, X]); o = a + s_.a[Y, X] * (1 - a); s_.c[Y, X] = (np.array(v[:3]) / 255 * a + s_.c[Y, X] * s_.a[Y, X] * (1 - a)) / max(o, 1e-6); s_.a[Y, X] = o


# ------------------------------------------------------------------ cincin cahaya
def cincin_(un, ov, x, y, a, b, rot, p=1., fase=0., tebal=0., belah=False, pendar=True, R1=PANAS, R2=DINGIN, isi=0., f=0):
    """cincin dua warna: panas di sisi fase, dingin di seberangnya. belah = separuh depannya lewat di muka badan"""
    if p <= .03 or a < 1: return
    b = max(b, .8); q = math.radians(rot); dx, dy = PX - x, PY - y; X = (dx * math.cos(q) + dy * math.sin(q)) / a; Y = (-dx * math.sin(q) + dy * math.cos(q)) / b; r = np.hypot(X, Y) + 1e-6; g = np.hypot(X / a, Y / b) / r + 1e-6; d = np.abs(r - 1) / g; th = np.arctan2(Y, X); w = .5 + .5 * np.cos(th - math.radians(fase))
    wr = np.where((w > .46)[..., None], tangga(R1, (w - .46) / .54), tangga(R2, (.46 - w) / .46)); gl = np.where((w > .46)[..., None], R1[0], R2[0])
    if isi:
        n = fbm(X * 1.5 + f * .03, Y * 2.2 + r * 1.4 - f * .02, 6, 3); al = (r < .97) * isi * p; un.tumpuk(R2[0], al * (n > .47) * .45); un.tumpuk(np.where((w > .5)[..., None], R1[1], R2[1]), al * (n > .57) * .60)
    if pendar: un.tumpuk(gl, .42 * p * np.exp(-np.maximum(d - 1, 0) / 2.0) * (d < 7))
    hd = Y > 0; dim = d < 1.35 + tebal; inti = d < .62 + tebal * .6
    for L, z in ((un, ~hd if belah else np.ones_like(hd)), (ov, hd if belah else np.zeros_like(hd))):
        if z.any(): L.tumpuk(wr * .72, dim * z * p * .8); L.tumpuk(wr, inti * z * p)


def selubung(un, x, y, a, b, rot, p, f, R=DINGIN):
    """pusaran biru yang menyusul cincinnya: busur putus-putus di luar cincin"""
    if p <= .03: return
    q = math.radians(rot)
    for j, sx in enumerate((1.34, 1.72)):
        dx, dy = PX - x, PY - y; X = (dx * math.cos(q) + dy * math.sin(q)) / (a * sx); Y = (-dx * math.sin(q) + dy * math.cos(q)) / (b * sx * 1.1 + 1); r = np.hypot(X, Y) + 1e-6; g = np.hypot(X / (a * sx), Y / (b * sx * 1.1 + 1)) / r + 1e-6; d = np.abs(r - 1) / g; u = (np.degrees(np.arctan2(Y, X)) + f * (3.1 - j) + 140 * j) % 360; z = np.clip(1 - u / 210, 0, 1)
        un.tumpuk(R[0], .30 * p * z * (d < 3.2)); un.tumpuk(tangga(R, .15 + z * .6), (d < .7) * (z > 0) * p * (.35 + .6 * z))


def berkas(L, P, w=1., p=1., R=KREM, tepi=DINGIN, akhir=1.):
    """seberkas cahaya sepanjang titik-titik P (kisi): inti pucat, pendar di tepinya, makin ke ujung makin pudar"""
    if p <= .03: return
    d, t = goresan(K, [(x / K.T, y / K.T) for x, y in P]); a = p * (1 - (1 - akhir) * t); ww = w * (1 - .45 * t); L.tumpuk(tepi[1], .52 * a * np.exp(-np.maximum(d - ww, 0) / 1.9) * (d < 7)); L.tumpuk(tepi[2] * .45 + R[1] * .55, (d < ww + .7) * a * .9); L.tumpuk(R[3], (d < ww * .55 + .1) * a)


def percik_(L, x0, y0, x1, y1, p=1.):
    n = int(max(abs(x1 - x0), abs(y1 - y0))) + 1; z = {}
    for j in range(n + 1): u = j / n; z[(int(round(x0 + (x1 - x0) * u)) - SX, int(round(y0 + (y1 - y0) * u)) - SY)] = A((m.PIJAR if u > .8 else m.KUNING if u > .5 else m.JINGGA if u > .22 else m.MERAH), 255 * p * (.35 + .65 * u))
    L.titik(z)


def gumpal(L, x, y, rx, ry, p, f, k, R):
    """kepulan cahaya bergerigi"""
    if p <= .03: return
    v = np.exp(-(((PX - x) / rx) ** 2 + ((PY - y) / ry) ** 2)) * (.45 + 1.1 * fbm(PX * .11 + f * .05, PY * .13 - f * .04, k, 4)) * min(1.2, p)
    for t, j in ((.30, 0), (.42, 1), (.56, 2), (.74, 3)): L.tumpuk(R[j], (v > t) * (.45 + .17 * j) * min(1, p * 1.3))


# ------------------------------------------------------------------ pose sepanjang adegan
ps = tk.ps; W = ps(hd=0., ut=1., li=.9, lN=(-5.4, 71, 'flat'), lF=(5.4, 71, 'flat'), b=1.6, bh=1.6, pN=1, pF=1)
def _w(**k): q = dict(W); q.update(k); return q
berat = lambda u: u ** 2.2
A_K = [(0, tk.ST0, None), (5, _w(b=2.4, bh=2.8, aN=(16, 130), aF=(-16, -130), ut=1.), ease), (7, _w(b=2.8, bh=3.2, aN=(18, 136), aF=(-18, -136)), ease), (10, _w(b=1.4, bh=1.2, aN=(-72, -92), aF=(72, 92)), berat), (20, _w(b=1.8, bh=1.6, aN=(-78, -100), aF=(78, 100)), ease), (38, _w(b=1.0, bh=.8, aN=(-92, -134), aF=(84, 120)), ease),
       (52, _w(b=1.6, bh=1.4, aN=(-70, -120), aF=(98, 142), ln=.6), ease), (68, _w(b=1.2, bh=1.0, aN=(-100, -148), aF=(76, 112), ln=-.6), ease), (84, _w(b=1.4, bh=1.2, aN=(-84, -124), aF=(92, 138), ln=.3), ease), (98, _w(b=2.6, bh=2.6, aN=(-30, 30), aF=(70, 130), hd=.6, ln=1.0, lN=(-8.6, 70, 'up1'), lF=(6, 71, 'flat')), ease), (112, tk.KUDA, ease)]
D_K = [(248, _w(b=2.6, bh=2.8, aN=(-86, -92), aF=(36, -20), ln=-1.6), None), (258, _w(b=.8, bh=.6, aN=(-104, -146), aF=(100, 142)), ease), (270, _w(b=1.8, bh=1.8, aN=(-62, -24), aF=(108, 152), ln=1.2, hd=.4), ease), (284, _w(b=2.6, bh=2.6, aN=(30, 112), aF=(82, 74), ln=1.8, hd=.9, lN=(-7.4, 71, 'flat'), lF=(6.6, 71, 'flat')), ease), (298, _w(b=2.4, bh=2.4, aN=(-84, -64), aF=(16, -64), ln=-1.8, hd=.3), ease),
       (312, _w(b=.2, bh=-.2, aN=(-122, -162), aF=(122, 162), lN=(-4.4, 71, 'flat'), lF=(4.4, 71, 'flat')), ease), (324, _w(b=1.8, bh=1.8, aN=(-96, -102), aF=(96, 102)), ease), (336, tk.E_KUNCI[1][1], ease)]
F_K = [(342, tk.E_KUNCI[2][1], None), (346, _w(b=4.0, bh=4.6, aN=(28, 60), aF=(-22, 18), lN=(-6.4, 71, 'flat'), lF=(6.4, 71, 'flat'), hd=.3, ln=.8), berat), (348, _w(b=4.4, bh=5.0, aN=(30, 64), aF=(-24, 20), lN=(-6.4, 71, 'flat'), lF=(6.4, 71, 'flat'), hd=.3, ln=1.0), ease), (353, _w(b=.4, bh=0., aN=(-116, -160), aF=(116, 160)), ease), (366, _w(b=1.2, bh=1.0, aN=(-94, -132), aF=(102, 116), hd=.5, ln=.6), ease),
       (380, _w(b=2.4, bh=2.4, aN=(-72, -104), aF=(84, 92), hd=1., ln=1.8, lN=(-7.4, 71, 'flat'), lF=(6.6, 71, 'flat')), ease), (396, _w(b=1.8, bh=1.8, aN=(38, 118), aF=(72, 112), hd=.9, ln=-.4), ease), (406, _w(b=1.0, bh=1.0, aN=(-30, -12), aF=(98, 100), hd=.4), ease), (414, tk.F_KUNCI[0][1], ease)]
G_K = [(429, tk.F_KUNCI[-1][1], None), (434, ps(aN=(-40, -30), aF=(34, 40), b=.8, bh=.8, ut=.6, ra=0.), ease), (438, dict(tk.ST0, ra=0.), ease)]


def badan(f):
    """-> (RGBA rig, cahaya cincin api, tangan dekat, tangan jauh) pada gambar f"""
    i, al = f + 8, f * FASE % 16; tg = lambda sh, a: (sh[0] + (m.LA) * math.sin(math.radians(a[0])) + (m.LB + 3) * math.sin(math.radians(a[1])), sh[1] + m.LA * math.cos(math.radians(a[0])) + (m.LB + 3) * math.cos(math.radians(a[1])))
    if 205 <= f < 248: q = track(tk.C_KUNCI, i); X, Y = round(q['x']), round(q['y']); B, c = tk.atas(i); return B, c, tg((46.6 + X + q['ln'] * .6, 48 + Y), q['aN']), tg((61.4 + X + q['ln'] * .6, 48 + Y), q['aF'])
    T, q = (A_K, f) if f < 112 else (tk.B_KUNCI, i) if f < 205 else (D_K, f) if f < 336 else (tk.E_KUNCI, i) if f < 342 else (F_K, f) if f < 414 else (tk.F_KUNCI, i) if f < 429 else (G_K, f)
    P = tanah(m, tk.track(T, q)); F, c = m.lapis(P, al); u = ease((f - 426) / 11)
    if f >= 427: c = {**c, **m.api(al, P['rx'], P['ry'], utuh=1 - u * .999 if u > .9 else 1, mulai=u, liar=.8 * (1 - u), inti=1 - u)}          # cincin api menyala lagi dari puncaknya
    sN, sF = m.bahu(P); return F.rgba(), c, tg(sN, P['aN']), tg(sF, P['aF'])


track = tk.track; G = lambda q: (q[0] + SX, q[1] + SY); LANT = 112; p1 = lambda c: (128 + (c[0] * 480 - 500) * .17, 5 + c[1] * 480 * .2, c[2] * 480 * .17, c[3] * 480 * .2, c[4], c[5])
def kun(P, i): return float(kunci(P, i)[0])


# ------------------------------------------------------------------ efek tiap babak
def babak1(f, un, ov, tN, tF):
    """percik terlempar dari kedua tangan, berhenti, lalu mekar jadi enam cincin dengan pusaran biru"""
    i = f + 8; bl = kun([(8, 0), (36, .1), (56, .6), (84, .9), (124, 1)], i); pud = 1 - ease((f - 110) / 10)
    if 1 <= f < 9: z = {}; fx.tarik(z, f, 54, 47, 5, 6 + f, 2, 20, m.KUNING, 8); ov.titik(z)
    if 9 <= f < 20: q = f - 9; z = {}; fx.shock(z, 54, 72, 8 + 42 * (1 - (1 - q / 11) ** 2), m.KUNING, 220 * (1 - q / 11)); lingkar(z, 54, 48, 8 + 26 * (1 - (1 - q / 11) ** 2), A(m.PIJAR, 200 * (1 - q / 11)), 1); un.titik(z)
    k = kun([(8, 0), (14, .7), (24, 1.05), (40, .95), (56, .45), (76, 0)], i)
    x, y = p1((kun([(8, 190), (32, 222), (56, 222), (124, 205)], i) / 480, kun([(8, 128), (32, 126), (56, 112), (124, 118)], i) / 480, 0, 0, 0, 0))[:2]; gumpal(un, x, y, 15, 7.5, k, f, 4, TOSKA_)
    for n, P in s.A_CINCIN.items():
        c = p1(s._c480(P, i)); t0 = 9 + n * .7; sp = 1 - ease((i - 48) / 10)
        if f >= t0 and sp > 0:
            asal = G(tN if n in (1, 4, 5) else tF); tuju = p1((*[v / 480 for v in kunci([(w[0], w[1], w[2]) for w in P[:4]], 54)[:2]], 0, 0, 0, 0))[:2]; h = lambda q: tuple(a + (b - a) * (1 - (1 - max(0, min(1, (q - t0) / 26))) ** 2.6) for a, b in zip(asal, tuju)); a, b = h(f - 3.2), h(f); percik_(ov if f < t0 + 5 else un, *a, *b, sp)
            if f > t0 + 16: z = {}; kilat(z, b[0] - SX, b[1] - SY, 1 + (f // 2 + n) % 2, m.KUNING); un.titik(z)
        if i > 50 and c[5] * pud > .03:
            selubung(un, c[0], c[1], max(c[2], 2), max(c[3], 1.5), c[4], c[5] * bl * pud, f + 50 * n); fs = {1: 200, 2: 170, 3: 210, 4: 60, 5: 20, 6: 200}[n] + (i - 60) * 1.6
            for j in (2, 1): e = p1(s._c480(P, i - 4 * j)); cincin_(un, ov, *e[:5], p=e[5] * .30 / j * pud, fase=fs, pendar=False)
            cincin_(un, ov, *c[:5], p=c[5] * pud, fase=fs, isi=.7, f=f, tebal=.25)


def babak2(f, un, ov, tN, tF):
    """cincin raksasa mendatar mengitari kuda-kudanya; lembar biru terbuka dari tangan depan"""
    i = f + 8; msk = ease((f - 108) / 8) * (1 - ease((f - 202) / 6)); hx = kun([(118, 262), (130, 268), (158, 280), (180, 296), (206, 306), (212, 308)], i); pt = lambda c: (128 + (c[0] * 480 - hx) * .19, LANT + 8 - (372 - c[1] * 480) * .19, c[2] * 480 * .19, c[3] * 480 * .26, c[4] * .6)
    bk = ease((f - 128) / 40); x, y = G(tF)
    for j, (dy, k_) in enumerate(((-16, .9), (-30, 1.), (-46, .8), (-62, .55))): g = 2.5 * math.sin(f * .12 + j * 1.7); berkas(un, [(x, y), (x + 20, y + dy * .22 + g * .5), (x + 48, y + dy * .62 + g), (x + 84, y + dy * 1.15 - g)], .9, bk * k_ * .8, DINGIN, DINGIN, .12)
    for z, P in enumerate(s.B_RAKSASA):
        c = s._c480(P, i); p = c[5] * msk; q = pt(c)
        if p < .04 or not KIRI - q[2] < q[0] < KIRI + LEBAR + q[2]: continue
        for j in (2, 1): e = pt(s._c480(P, i - 3 * j)); cincin_(un, ov, *e, p=p * .26 / j, fase=90, pendar=False)
        cincin_(un, ov, q[0], q[1] - 2.5, q[2] * 1.14, q[3] * 1.5, q[4], p=p * .55 * max(.25, bk), fase=-70 + f, R1=DINGIN, R2=DINGIN, pendar=False); cincin_(un, ov, *q, p=p, fase=90 + 25 * math.sin(f * .08 + z), tebal=.35, belah=True, isi=.35, f=f, R2=MADU)
        cincin_(un, ov, q[0], q[1], q[2] * .84, q[3] * .8, q[4], p=p * .6, fase=90 - f, pendar=False, belah=True, R2=MADU)
    R = np.random.default_rng(7); z = {}
    for j in range(16): v = (f / 40 * R.uniform(.6, 1.3) + R.uniform()) % 1; z[(int(54 + R.uniform(-60, 60) - 22 * v), int(66 - 78 * v + 3 * math.sin(f * .2 + j)))] = A((m.MERAH, m.JINGGA, m.KUNING)[j % 3], 235 * math.sin(math.pi * v) * msk)
    un.titik(z)


def babak3(f, un, ov, tN, tF):
    """sapuan tangan dan kaki mengaduk udara jadi pusaran"""
    k = ease((f - 214) / 12) * (1 - ease((f - 244) / 6)); cx, cy = 128 - 3, 92.
    for j in range(3): cincin_(un, ov, cx, cy, (24 + 11 * j) * (.6 + .4 * k), (9 + 5 * j) * (.6 + .4 * k), -6, p=k * (.85 - .2 * j), fase=(-1) ** j * f * (9 - 2 * j) + 120 * j, R1=DINGIN, R2=TOSKA_, pendar=j == 0, isi=.5 if j == 2 else 0, f=f * 3)
    if f >= 208:
        def h(q): c = track(tk.C_KUNCI, max(213, q + 8)); X, Y = c['x'], c['y']; a = c['aN']; return 46.6 + X + c['ln'] * .6 + m.LA * math.sin(math.radians(a[0])) + (m.LB + 3) * math.sin(math.radians(a[1])), 48 + Y + m.LA * math.cos(math.radians(a[0])) + (m.LB + 3) * math.cos(math.radians(a[1]))
        z = {}; jejak_ayun(z, h, f, 9, [(-1, m.MERAH), (1, m.JINGGA), (0, m.KUNING)], 215, .5); un.titik(z)
    R = np.random.default_rng(5)
    for j in range(16):
        a0, u0, v0 = R.uniform(0, 6.28), R.uniform(.9, 1.6), R.uniform(.6, 1.5); u = (f / 24 * v0 + R.uniform()) % 1; X, Y = cx + math.cos(a0 - 2 * u) * 24 * (u0 + .7 * u), cy + math.sin(a0 - 2 * u) * 11 * (u0 + .7 * u); un.titik({(int(X) - SX, int(Y) - SY): (232, 250, 255, int(230 * k * (1 - u))), (int(X) - SX - 1, int(Y) - SY): (122, 214, 255, int(150 * k * (1 - u)))})


def babak4(f, un, ov, tN, tF):
    """tujuh cincin menari di atasnya mengikuti tangannya, kepulan putih di titik temunya"""
    i = f + 8; pud = ease((f - 245) / 7) * (1 - ease((f - 329) / 7)); pt = lambda c: (128 + (c[0] * 480 - 490) * .17, 7 + c[1] * 480 * .2, c[2] * 480 * .17, c[3] * 480 * .19, c[4]); ff = dict(a=250, b=260, c=230, d=60, e=200, f=300, g=200)
    for n, P in s.D_CINCIN.items():
        g = lambda q: s._c480(P, max(q, 252)); c = g(i); p = c[5] * pud
        if p < .04: continue
        R1, R2 = (DINGIN, TOSKA_) if n == 'd' else (PANAS, DINGIN)
        for j in (3, 2, 1): e = g(i - 2.4 * j); cincin_(un, ov, *pt(e), p=p * .42 * .66 ** (j - 1), fase=ff[n] + f * 2, pendar=False, R1=R1, R2=R2)
        cincin_(un, ov, *pt(c), p=p, fase=ff[n] + f * 2, tebal=.3, isi=.55, f=f * 1.5, R1=R1, R2=R2)
    for P, R in (([(252, 300, 190, 16, 5, .45), (300, 380, 190, 18, 5, .5), (314, 470, 190, 15, 7, .85), (324, 430, 200, 18, 9, .9), (344, 170, 215, 20, 9, .7)], DINGIN), ([(290, 640, 200, 5, 3, 0), (304, 660, 190, 10, 5, .7), (314, 690, 170, 10, 9, .85), (336, 648, 195, 10, 8, .95), (344, 560, 205, 16, 10, 1.)], KREM)): v = kunci(P, i); gumpal(un, 128 + (v[0] - 490) * .17, 7 + v[1] * .2, v[2], v[3], v[4] * pud, f, 7, R)
    for t in (tN, tF): z = {}; r = 1.6 + .5 * math.sin(f * .7); fx.disc(z, *t, r + 1.6, A(m.JINGGA, 120 * pud)); fx.disc(z, *t, r, A(m.KUNING, 210 * pud)); un.titik(z)


def babak5(f, un, ov, tN, tF):
    """dua tiang cahaya tegak di belakangnya"""
    k = ease((f - 331) / 5) * (1 - ease((f - 342) / 6))
    for x, w, R, p in ((94, 7, KREM, 1.), (84, 3.4, DINGIN, .7), (166, 6, TOSKA_, .95), (178, 2.6, DINGIN, .6)): d = np.abs(PX - x) + 1.6 * (vn(PX * .9, PY * .10 - f * .5, 6) - .5) * 2; h = smooth(PY, 2, 22) * (PY < LANT) * k * p; un.tumpuk(R[0], (d < w + 2.5) * h * .30); un.tumpuk(R[1], (d < w) * h * .55); un.tumpuk(R[2], (d < w * .6) * h * .75); un.tumpuk(R[3], (d < w * .24) * h * .9)


def babak6(f, un, ov, tN, tF):
    """tanah dihantam, bunga cahaya merekah dari tubuhnya, lalu pilar api menyapu mendekat dan berubah jadi toska dan kuning"""
    i = f + 8; u = min(1.1, max(0, (f - 342) / 60)); k = ease((f - 346) / 7) * (1 - ease((f - 405) / 10)); tb = 1.5 - .7 * u; q = lambda x, y: (128 + x * .2, LANT - (410 - y) * .24); a = 24 * u; buka = ease((f - 346) / 9)
    if 346 <= f < 360: v = f - 346; z = {}; fx.shock(z, 54, 72, 10 + 60 * (1 - (1 - v / 14) ** 2), m.PIJAR, 235 * (1 - v / 14)); fx.shock(z, 54, 72, 6 + 44 * (1 - (1 - v / 14) ** 2), m.JINGGA, 210 * (1 - v / 14)); un.titik(z)
    for z, (P, w, p, T) in enumerate((([(-46, 158), (-90, 132), (-175, 128), (-270, 158 - .3 * a), (-345, 230), (-372, 318)], 1., 1., DINGIN), ([(-46, 176), (-90, 164), (-140, 190), (-178, 250), (-186, 340)], .8, .95, TOSKA_), ([(-40, 178), (-72, 130), (-125, 66), (-215 - 2 * a, 6), (-300 - 3 * a, -30)], 1.2, 1., DINGIN), ([(-14, 165), (-34, 80), (-62 - a, -20)], 1., .95, DINGIN), ([(0, 180), (1, 80), (2, -20)], .9, 1., DINGIN),
            ([(28, 165), (52, 90), (100, 26), (140, -20)], 1., .9, KREM), ([(40, 165), (96, 118), (190, 84), (320, 72), (430, 98)], 1., .95, DINGIN), ([(46, 172), (90, 148), (160, 144), (250, 176), (330, 250)], .9, .9, KREM), ([(40, 180), (84, 196), (124, 250), (140, 330)], .8, .85, DINGIN))):
        n = max(2, int(math.ceil(len(P) * buka))); g = math.sin(f * .16 + z * 1.9) * 5; berkas(un, [q(x + g * j / len(P), y) for j, (x, y) in enumerate(P[:n])], w * tb * .75, p * k, KREM, T, .55)
    for z, x1 in enumerate((-190, -128, -66, -6, 40, 104, 170)): x0 = -45 + 15 * z; berkas(un, [q(x0 * .9, 150), q(x0 * .62, 230), q(x0 * .8 + (x1 - x0) * .16, 310), q(x1 * (1 - .25 * u), 410)], .7 * tb * .75, k * .8, KREM, KREM if z % 2 else DINGIN, .5)
    # pilar
    pk = ease((f - 341) / 8) * (1 - ease((f - 406) / 10))
    if pk > .03:
        xa = kun([(348, 960), (355, 912), (362, 850), (370, 790), (380, 742), (392, 716), (404, 704), (420, 722)], i) - 505; xb = kun([(348, 800), (355, 770), (362, 706), (370, 640), (380, 622), (392, 612), (404, 622), (420, 662)], i) - 505; wd = kun([(348, 34), (355, 46), (362, 62), (374, 100), (390, 92), (404, 118), (420, 124)], i) * .10; vv = np.clip(PY / LANT, 0, 1.1); cx = 128 + 14 + (xa + (xb - xa) * vv ** .9) * .20
        x = (PX - cx) / (wd * (1.06 - .16 * vv)); t = f / 24; x = x + (fbm(PX * .05, PY * .05 + t * 3, 4, 3) - .5) * .6; al = fbm(x * 2.2 + 9, PY * .035 + t * 5, 11, 3); a2 = fbm(x * 4.5, PY * .055 + t * 8, 6, 3); mm = np.abs(x) + (al - .5) * 1.1 + (a2 - .5) * .4; h = smooth(PY, 1, 16) * (PY < LANT + 1.5 * np.cos(x * 1.4)) * pk; pu = ease((f - 348) / 22); v = np.clip(.15 + 1.1 * al * (1.15 - .5 * np.abs(x)) + .5 * (a2 - .4), 0, .99); wr = tangga(PANAS, v) if pu < .35 else tangga(PANAS if pu < .6 else MADU, np.clip(v + .1, 0, .99)); tos = (-x + (al - .5) * 1.3 > .75 - .75 * ease((f - 374) / 14)) & (f > 358); wr = np.where(tos[..., None], tangga(TOSKA_, np.clip(v + .05, 0, .99)), wr)
        un.tumpuk(np.where(tos[..., None], TOSKA_[0], PANAS[0]), h * .32 * np.exp(-np.maximum(mm - 1, 0) * wd / 2.4)); un.tumpuk(wr, h * (mm < 1.0)); z = {}; xk = 128 + 14 + xb * .20 - SX
        fx.ring(z, xk, 73, wd * 1.3 + 2 * math.sin(f * .6), 2.6, A(m.KUNING if pu < .5 else (150, 235, 215), 220 * pk), gap=lambda d: (d * 3 + f * 31) % 360 < 120); R = np.random.default_rng(f // 2)
        for j in range(9): z[(int(xk + R.uniform(-1.6, 1.6) * wd), int(72 - R.uniform(0, 13)))] = A((m.PIJAR, m.KUNING, m.JINGGA)[j % 3], 230 * pk)
        un.titik(z)
    if f < 372:
        R = np.random.default_rng(3); kp = (1 - ease((f - 358) / 14)) * ease((f - 344) / 4)
        for j in range(34): x, y, v0 = R.uniform(34, 104), R.uniform(2, 78), R.uniform(.5, 1); v = (f / 24 * v0 * 1.3 + R.uniform()) % 1; un.titik({(int(x + 12 * v) - SX + e, int(y + 11 * v * v) - SY): (232, 250, 255, int(235 * kp * v0 * (1 - v) * (1 if e else .5))) for e in (0, 1)})


def babak7(f, un, ov, tN, tF):
    """cincin apinya pecah: percik melesat ke luar lalu jatuh"""
    q = f + 8 - 425.5
    if q <= 0: return
    cx, cy = 128., 39 + 42.; R = np.random.default_rng(11); rad = 74 * (1 - math.exp(-q / 6)); z = {}
    if q < 5: kilat(z, 54, 42, [17, 13, 9, 6, 3][int(q)], m.KUNING)
    if q < 14: v = q / 14; lingkar(z, 54, 42, 18.5 + 46 * (1 - (1 - v) ** 2), A(m.PIJAR if q < 4 else m.JINGGA, 230 * (1 - v)), 2 if q < 5 else 1); fx.shock(z, 54, 72, 10 + 50 * (1 - (1 - v) ** 2), m.KUNING, 200 * (1 - v))
    un.titik(z); v = q / 6; un.tumpuk(PANAS[1], np.clip(1.15 - np.hypot(PX - cx, (PY - cy) / .85) / (20 + 34 * min(1, v)), 0, 1) * max(0, 1 - v) * .75 * (.5 + fbm(PX * .09, PY * .09 - f * .2, 3, 3)))
    for j in range(38):
        a = 2 * math.pi * (j + R.uniform(-.3, .3)) / 38; v = R.uniform(.55, 1.1); r1 = 18.5 + rad * v; r0 = max(18.5 * min(1, q / 3), r1 - (40 * math.exp(-q / 9) + 3) * v); jt = .075 * q * q; p = min(1, 1.5 * math.exp(-q / 9)) * R.uniform(.7, 1.1)
        if q < 12: percik_(un, cx + r0 * math.cos(a) + 1, cy + .8 * r0 * math.sin(a) + jt * .7 + 1, cx + r1 * math.cos(a), min(LANT + 1, cy + .8 * r1 * math.sin(a) + jt + 1), min(1, p) * .75 * (1 - ease((q - 6) / 6)))
        if q < 19: percik_(un, cx + r0 * math.cos(a), cy + .8 * r0 * math.sin(a) + jt * .7, cx + r1 * math.cos(a), min(LANT + 1, cy + .8 * r1 * math.sin(a) + jt), min(1, p) * (1 - ease((q - 11) / 8)))


BABAK = [(0, 122, babak1), (108, 209, babak2), (205, 250, babak3), (245, 342, babak4), (331, 348, babak5), (341, 416, babak6), (414, 438, babak7)]
NAMA = [('percik', 0), ('kuda_kuda', 112), ('sapuan', 205), ('menari', 248), ('tiang', 336), ('bunga', 342), ('pecah', 414)]


def gambar(f):
    """-> (RGBA 192x128, topeng piksel badan yang tidak tertutup efek)"""
    B, c, tN, tF = badan(f); un, ov = Lapis(), Lapis()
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
    F = [h[0] for h in H]; k, kol = 2, 8; L = list(range(0, N, 4)); V = Image.new('RGB', (kol * LEBAR * k, -(-len(L) // kol) * TINGGI * k), LATAR)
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
