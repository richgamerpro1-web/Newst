"""Adegan sinema hero cincin: 7 shot, 24 gambar/detik, digambar penuh dengan kode di atas kisi piksel.

    python3 sinema.py uji 60 130 ...     # gambar tertentu saja
    python3 sinema.py palet              # hitung ulang palet tiap shot -> palet.json
    python3 sinema.py semua              # semua gambar -> hasil/bingkai/*.png
Nomor gambar i mengikuti waktu acuan (i/24 detik). Putaran penuh = gambar 8 sampai 445."""
import json, os, sys
import numpy as np
from PIL import Image
D = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, D)
from alat_langit import *
from alat_langit import _T
import tokoh as tk

AWAL, AKHIR = 8, 445                         # AKHIR+1 menyambung ke AWAL
KH, KB = Kisi(96), Kisi(192)                 # kisi shot bertokoh (piksel hero 1x) dan kisi shot langit
NW = Naskah(json.load(open(D + '/naskah_warna.json')))
q_ = lambda *P: [(x / 480, y / 480) for x, y in P]


def awan(K, dasar, k, hor=.74, uc=1.0, skala=3.0, geser=(0., 0.), ambang=.44, arah=(-.10, .16), gelap=.40, terang=1.45, pudar=.22, lentur=.35, halus=0.):
    """langit berawan dalam perspektif. Awan = massa jenis; tiap titik diterangi menurut tebal awan di antara dia dan cahaya, jadi tepinya menyala dan perutnya gelap"""
    d = 1 / np.maximum(hor + .24 - K.V, .12); X = (K.U - uc) * d ** lentur * skala + geser[0] + 40; Z = d * skala * 1.15 + geser[1] + 40
    wx = fbm(X * .5, Z * .5, k + 7, 3) - .5; wz = fbm(X * .5 + 9, Z * .5 + 5, k + 8, 3) - .5; X = X + wx * 1.1; Z = Z + wz * 1.1; D_ = lambda x, z: .50 * fbm(x * .8, z * .8, k, 5, .55) + .50 * (kol(x * 1.7, z * 1.7, k + 6, 3, .55) - .22)
    D0 = D_(X, Z); t = np.clip(.42 + (D0 - D_(X + arah[0], Z + arah[1])) * 4.2 + (D0 - D_(X + 2.4 * arah[0], Z + 2.4 * arah[1])) * 2.6, 0, 1.25)
    al = smooth(D0, ambang, ambang + .11) * smooth(hor - K.V, -.02, pudar); w = dasar * (np.array([gelap * .92, gelap * .92, gelap * 1.18]) + (np.array([terang * 1.06, terang * .98, terang * .90]) - gelap) * t[..., None]) + (.02 * t)[..., None]
    return campur(dasar * (1.10 - .12 * al)[..., None], w, al * (1 - halus)), t, al, X, Z


def serpih(K, im, X, Z, t, al, k, warna, wilayah, ambang=.52, f=.9, kuat=1., tajam=.45):
    """gumpalan awan yang terbakar cahaya: remah-remah di sisi yang menghadap cahaya saja"""
    m = smooth(fbm(X * f, Z * f, k, 3), ambang, ambang + .07) * wilayah * np.clip(al * 1.6, 0, 1); r = np.clip(.70 * t + 1.5 * (fbm(X * f * 5, Z * f * 5, k + 4, 3, .6) - .42), 0, 1.15); m = m * smooth(r, tajam, tajam + .08)
    v = smooth(r, tajam, 1.0)[..., None]; w = campur(np.broadcast_to(warna * np.array([.50, .36, .55]), im.shape), np.broadcast_to(warna, im.shape), smooth(v[..., 0], .0, .5)); w = campur(w, np.clip(warna * .5 + np.array([.5, .42, .34]), 0, 1) * np.ones_like(im), smooth(v[..., 0], .72, 1.)); return campur(im, w, np.clip(m * kuat, 0, 1))


# ================================================================== SHOT 1: langit senja, percik jadi cincin (8-121)
A_CINCIN = {  # gambar, x, y, a, b, putar, kuat (satuan layar 960x480)
    1: [(20, 410, 190, 1, 1, 20, 0), (32, 300, 150, 1, 1, 20, 0), (44, 238, 118, 3, 2, 20, .5), (56, 218, 106, 10, 6, 20, 1), (64, 212, 110, 18, 10, 20, 1), (72, 216, 108, 34, 17, 20, 1), (84, 215, 108, 48, 24, 20, 1), (96, 208, 120, 55, 29, 20, 1), (112, 205, 117, 77, 39, 21, 1), (124, 202, 114, 92, 47, 22, 1)],
    2: [(20, 527, 170, 1, 1, 0, 0), (40, 514, 72, 1, 1, 0, .3), (56, 520, 54, 7, 5, -6, .8), (64, 502, 60, 18, 14, -6, 1), (72, 506, 60, 30, 24, -4, 1), (84, 506, 57, 46, 37, 0, 1), (96, 500, 72, 49, 41, 0, 1), (112, 498, 70, 72, 55, 4, 1), (124, 500, 76, 86, 66, 6, 1)],
    3: [(20, 665, 188, 1, 1, 0, 0), (48, 815, 104, 1, 1, -20, .3), (60, 822, 100, 13, 6, -20, .8), (72, 812, 116, 28, 14, -22, 1), (84, 812, 103, 47, 26, -22, 1), (96, 810, 119, 50, 29, -20, 1), (112, 815, 117, 71, 38, -14, 1), (124, 822, 118, 86, 46, -12, 1)],
    4: [(24, 316, 236, 1, 1, 12, 0), (48, 170, 200, 1, 1, 12, .4), (60, 150, 190, 11, 4, 14, .8), (72, 156, 205, 24, 8, 13, 1), (84, 155, 202, 38, 12, 12, 1), (112, 145, 213, 68, 21, 12, 1), (124, 140, 218, 80, 25, 12, 1)],
    5: [(24, 400, 258, 1, 1, 8, 0), (60, 262, 257, 5, 2, 8, .5), (84, 246, 264, 44, 11, 9, .55), (112, 262, 277, 36, 8, 10, .8), (124, 258, 280, 46, 10, 10, .85)],
    6: [(28, 760, 190, 1, 1, -10, 0), (72, 905, 190, 12, 4, -14, .4), (84, 912, 186, 26, 9, -14, .7), (112, 930, 205, 72, 22, -11, .9), (124, 936, 206, 84, 26, -10, .9)]}
def _c480(K, i): v = kunci(K, i); return (v[0] / 480, v[1] / 480, v[2] / 480, v[3] / 480, v[4], max(0, v[5]))


def shot1(i):
    K = KB; t = (i - 8) / 24; dasar = NW(K, 'A', i); malam = ease((i - 24) / 50)
    im, e, al, X, Z = awan(K, dasar, 1, hor=.66, uc=1.12, skala=3.1, geser=(t * .02, -t * .03), ambang=.36, arah=(.10, .13), gelap=.40, terang=1.42, pudar=.30); g = al
    atas = smooth(.50 - K.V, 0, .22); im = serpih(K, im, X, Z, e, al, 9, np.array([1.0, .50, .30]), atas * smooth(K.U, .55, .8) * smooth(1.6 - K.U, 0, .3), .48, 1.3, 1., .50); im = serpih(K, im, X, Z, e, al, 12, np.array([.98, .52, .42]), atas * smooth(1.7 - K.U, 0, .3), .53, 1.9, .9, .52)
    im = serpih(K, im, X, Z, e, al, 14, np.array([.62, .62, .86]), atas * smooth(1.2 - K.U, 0, .5), .55, 1.1, .7, .6)
    mt = np.exp(-(((K.U - 1.78) / .70) ** 2 + ((K.V - .62) / .085) ** 2)); im = layar(im, mt[..., None] * np.array([1., .72, .40]) * .26)
    L = Cahaya(K)
    # kabut toska -> pusaran biru di sekeliling cincin pertama
    x, y = kunci([(8, 190, 128), (24, 210, 122), (32, 222, 126), (44, 226, 118), (56, 222, 112), (124, 205, 118)], i) / 480; k = kunci([(8, .95), (30, 1.05), (44, .9), (56, .5), (80, .22), (124, .16)], i)[0]
    r = math.radians(-38); a = (K.U - x) * math.cos(r) + (K.V - y) * math.sin(r); b = -(K.U - x) * math.sin(r) + (K.V - y) * math.cos(r); kab = np.exp(-(a / .15) ** 2 - (b / .062) ** 2) * (.65 + .7 * fbm(K.U * 9 - t, K.V * 14, 4, 3))
    L += kab[..., None] * np.array([.42, 1.0, .95]) * k
    bl = kunci([(8, .0), (36, .12), (56, .55), (84, .8), (124, .95)], i)[0]
    sw = np.hypot((K.U - x) / 1.7, K.V - y); an = np.arctan2(K.V - y, (K.U - x) / 1.7); spir = .5 + .5 * np.sin(an * 2 - sw * 26 + t * .8); L += (np.exp(-(sw / .19) ** 2) * (.2 + .8 * spir) * (.4 + fbm(K.U * 6, K.V * 10 + t * .2, 6, 3)))[..., None] * np.array([.10, .30, .85]) * bl * .8
    L += (smooth(.75 - K.U, 0, .75) * smooth(K.V, .0, .15) * smooth(.62 - K.V, 0, .3) * (.3 + g))[..., None] * np.array([.04, .12, .42]) * bl * .7
    # tirai cahaya tegak
    L += (tirai(K, 1.50, -.05, .24, .035 + .014 * bl, 3, i, .35) * bl * 1.1)[..., None] * np.array([.25, .72, 1.]); ak = ease((i - 78) / 34)
    if ak: L += ((tirai(K, .78, -.05, .13, .03, 5, i, .2) + tirai(K, 1.02, .02, .26, .10, 6, i) * .45 + tirai(K, 1.70, .14, .36, .09, 2, i) * .4 + tirai(K, .42, .5, .64, .10, 1, i) * .35) * ak)[..., None] * TOSKA
    # percik yang terlempar dari tengah lalu berhenti di tempat cincinnya
    for n, P in A_CINCIN.items():
        c = _c480(P, i); c0 = _c480(P, max(i - 3.2, 8)); s = 1 - ease((i - 46) / 12)
        if i < 58 and s > 0:
            ex, ey = 500 / 480, 262 / 480; m0 = ease((i - 10) / 10); p = kunci([(8, ex, ey)] + [(w[0], w[1] / 480, w[2] / 480) for w in P[:4]], i); p0 = kunci([(8, ex, ey)] + [(w[0], w[1] / 480, w[2] / 480) for w in P[:4]], i - 4.5)
            goris(K, L, p0[0], p0[1], p[0], p[1], np.array([1., .78, .34]), 1.1 * m0 * s); X0, Y0 = int(p[0] * K.T), int(p[1] * K.T)
            if 0 <= Y0 < K.T - 1 and 0 <= X0 < K.L - 1: L += np.exp(-np.hypot(K.U - p[0], K.V - p[1]) / .012)[..., None] * np.array([1., .7, .3]) * m0 * s * .8
        fs = {1: 200, 2: 170, 3: 210, 4: 60, 5: 20, 6: 200}[n] + (i - 60) * 1.6; ku = np.array([1., .70, .32])
        L = jejak(K, L, lambda j, P=P: _c480(P, j), i, n=5, sela=3.2, luruh=.74, p=1.25, panas=ku, ekorpanas=BARA, dingin=np.array([.98, .42, .20]) if n in (1, 3, 4) else np.array([.72, .50, .46]), fase=fs, lebar=1.25, pijar=.016, isi=.20 if n in (1, 3, 4) else .05, warnaisi=np.array([.75, .3, .2]), celah=.4)
        if i > 52:      # selubung biru yang menyusul cincinnya
            for w, (sx, al) in enumerate(((1.35, .5), (1.75, .32))): cincin(K, L, c[0] - .012 * w, c[1] - .01, c[2] * sx, c[3] * sx * 1.05, c[4] + 5 * w, p=c[5] * al * bl, panas=TOSKA * .8, dingin=BIRU, fase=130 + 60 * w + (i - 60) * 1.1, lebar=.6, pijar=.034, celah=.05)
    im = layar(im, L)
    # siluet: awan gelap di kiri, gunung, hutan di kanan
    y1 = garis(K, q_((0, 232), (60, 246), (120, 262), (190, 272), (260, 300), (330, 318), (420, 352), (470, 384), (960, 420)), .040, 2, 13); y1 = y1 - .045 * (kol(K.U[0] * 7, K.U[0] * 0 + .5, 4, 3, .6) - .45); m1 = K.V > y1; dl = K.V - y1; r = kol(K.U * 8, K.V * 11, 3, 4, .62); r2 = kol(K.U * 8 - .16, K.V * 11 + .20, 3, 4, .62); s = np.clip(.22 + (r - r2) * 2.6, 0, 1.1) * (1 - smooth(dl, .02, .20))
    im = np.where(m1[..., None], campur(campur(dasar * .55, np.array([.022, .017, .026]), smooth(dl, .02, .20) * .94) * (.35 + .9 * r)[..., None], np.array([.74, .47, .42]) * (.5 + .5 * r)[..., None], np.clip(s, 0, 1) * .62), im)
    y2 = garis(K, q_((0, 480), (400, 400), (450, 378), (500, 362), (530, 352), (545, 346), (562, 356), (600, 368), (650, 384), (700, 372), (790, 356), (860, 330), (910, 312), (960, 284)), .020, 6, 22)
    pohon = cemara(K, [((652 + 11.5 * j) / 480, float(np.interp(652 + 11.5 * j, [650, 700, 790, 860, 910, 960], [386, 374, 358, 333, 315, 288])) / 480 + .008, .026 + .022 * float(_T[2][j, 3]), .009) for j in range(27)])
    m2 = (K.V > y2) | pohon; g2 = np.array([.040, .030, .030]) * (1 - smooth(K.V - y2, 0, .1))[..., None] + np.array([.008, .006, .010]); im = np.where(m2[..., None], g2, im)
    im = campur(im, im * .12, smooth(K.V, .80, .97)); return im


# ================================================================== SHOT 2: hero di puncak bukit, cincin raksasa mengitari (120-212)
B_RAKSASA = [  # cincin mendatar sebesar bukit, bergeser karena kamera berputar
    [(116, 742, 204, 128, 22, -3, 1), (130, 712, 208, 122, 19, -2, 1), (146, 582, 214, 126, 26, 0, 1), (158, 520, 214, 118, 28, 1, 1), (170, 455, 212, 116, 32, 2, 1), (180, 400, 208, 120, 32, 3, 1), (194, 250, 206, 170, 34, 3, 1), (206, 130, 202, 210, 34, 3, 1), (214, 40, 200, 230, 34, 3, 1)],
    [(146, 1130, 190, 170, 60, -10, 0), (158, 960, 204, 170, 50, -9, .8), (170, 850, 212, 185, 48, -7, 1), (180, 800, 216, 205, 44, -5, 1), (194, 690, 214, 200, 42, -3, 1), (206, 632, 214, 188, 42, -2, 1), (214, 590, 214, 184, 42, -1, 1)],
    [(150, 120, 205, 190, 60, 10, 0), (162, 70, 205, 190, 58, 9, .7), (174, 20, 200, 185, 52, 8, 1), (186, -60, 196, 170, 44, 6, 1), (198, -160, 190, 170, 44, 6, .8), (214, -260, 190, 170, 44, 6, .4)],
    [(186, 1130, 200, 160, 40, -5, 0), (198, 1060, 210, 150, 36, -5, .8), (214, 970, 214, 140, 34, -4, 1)]]


def shot2(i):
    K = KH; t = (i - 118) / 24; dasar = NW(K, 'B', i); pan = float(kunci([(118, 0), (146, .22), (170, .52), (190, .80), (212, 1.02)], i)[0])
    im, e, al, X, Z = awan(K, dasar, 2, hor=.56, uc=1.0 - pan * .5, skala=2.0, geser=(pan * 1.5, t * .05), ambang=.36, arah=(.12, .12), gelap=.58, terang=1.30, pudar=.26)
    atas = smooth(.36 - K.V, 0, .14); gel = smooth(fbm(X * .55 + 3, Z * .55, 11, 3), .40, .54) * smooth(.36 - K.V, 0, .22) * smooth(K.U + pan * .4, .35, .9); im = campur(im, np.array([.030, .035, .085]) + dasar * .10, gel * .88)
    im = serpih(K, im, X, Z, e, np.maximum(al, .6 * atas), 4, np.array([1.0, .40, .22]), atas, .46, 1.35, 1., .46)
    L = Cahaya(K)
    # lembar cahaya biru yang membuka dari cakrawala ke kanan atas
    bk = ease((i - 134) / 46); cx, cy = 1.16 - pan * .10, .455
    an = np.degrees(np.arctan2(cy - K.V, K.U - cx)); rr = np.hypot(K.U - cx, K.V - cy); pit = np.zeros(K.U.shape)
    for a0, w, f in ((5, 4, .9), (13, 4, 1.), (22, 4.5, .7), (33, 5, .35)): pit += f * np.exp(-((an - a0 - 9 * rr) / w) ** 2)
    L += (pit * smooth(rr, .02, .25) * (.35 + .9 * fbm(an * .22, rr * 1.5 - t * .5, 8, 3)) * bk * 1.15)[..., None] * np.array([.10, .46, 1.])
    pit2 = np.exp(-((K.V - .30 - .17 * (K.U / 1.0)) / .05) ** 2) * smooth(.85 - K.U, 0, .5) * ease((i - 158) / 16); L += (pit2 * (.5 + .8 * fbm(K.U * 3 - t, K.V * 40, 5, 2)))[..., None] * np.array([1., .62, .32]) * .6
    L += ((tirai(K, .62 - pan * .2, .12, .40, .03, 4, i) + tirai(K, 1.10 - pan * .3, .34, .54, .02, 6, i) * 1.2 + tirai(K, 1.35 - pan * .4, .0, .30, .10, 2, i) * .5) * (1 - .6 * bk))[..., None] * TOSKA * .7
    for z, P in enumerate(B_RAKSASA):      # lembar biru di sekeliling cincin: menutup, karena langitnya sendiri sudah terang
        c = _c480(P, i); r = np.hypot((K.U - c[0]) / (c[2] * 1.25), (K.V - c[1] + .015) / (c[3] * 2.1)); lm = np.exp(-((r - .86) / .20) ** 2) * smooth(fbm(K.U * 2.2 + pan * 3, K.V * 26 - (K.U - c[0]) * 3, 8 + z, 3), .36, .62) * c[5]; im = campur(im, np.array([.24, .52, .92]), np.clip(lm * (.25 + .6 * bk), 0, .72))
    for z, P in enumerate(B_RAKSASA):
        c = _c480(P, i); c = (*c[:3], c[3] * .8, *c[4:])
        if c[5] <= .02: continue
        jejak(K, L, lambda j, P=P: _c480(P, j), i, n=4, sela=2.0, luruh=.8, p=c[5] * 1.25, panas=np.array([1., .62, .16]), ekorpanas=np.array([1., .50, .20]), dingin=np.array([1., .70, .46]), fase=90 + 20 * math.sin(t * 2 + z), lebar=1.5, pijar=.026, utas=3, jarak=.085, isi=.14, warnaisi=np.array([.98, .60, .42]), celah=.42, putih=.22)
        for w, (sx, sy, al) in enumerate(((1.12, 1.9, .55), (1.22, 2.7, .38))): cincin(K, L, c[0], c[1] - .012 * (w + 1), c[2] * sx, c[3] * sy, c[4], p=c[5] * al, panas=np.array([.36, .66, 1.]), dingin=np.array([.95, .7, .6]), fase=-70, lebar=.8, pijar=.045, celah=.04, putih=.2)
    L += np.exp(-(((K.U - .04 + pan * .25) / .5) ** 2 + ((K.V - .55) / .12) ** 2))[..., None] * np.array([1., .84, .62]) * .30
    im = layar(im, L)
    kab = np.exp(-((K.V - .70) / .09) ** 2) * (.2 + 1. * gulung(K.U * 3 + pan * 1.8, K.V * 9, 9, 4)); im = campur(im, np.clip(dasar * 1.10 + np.array([.05, .02, .02]), 0, 1), np.clip(kab * .8, 0, .85))
    # gunung di kanan, puncaknya kena cahaya
    gx = float(kunci([(118, 1120), (134, 1010), (146, 930), (158, 800), (170, 745), (180, 700), (194, 610), (212, 520)], i)[0]) / 480; gy = float(kunci([(118, .70), (146, .61), (158, .565), (180, .555), (212, .555)], i)[0])
    yg = gunung(K, gx, gy, (.42, .46), 5); x_ = K.U - gx; mg = K.V > yg; r = gulung(x_ * 11 + 30, (K.V - gy) * 9 - np.abs(x_) * 5 + 20, 6, 4); r2 = gulung(x_ * 11 + 30.35, (K.V - gy) * 9 - np.abs(x_) * 5 + 20.1, 6, 4); lr = np.clip(.45 + (r - r2) * 3.2, 0, 1.1)
    wg = np.array([.105, .072, .088]) * (.45 + 1.1 * lr)[..., None]; pk = np.exp(-(x_ / .19) ** 2) * smooth(gy + .17 - K.V, 0, .12); wg = campur(wg, np.array([1., .70, .48]) * (.5 + .55 * lr)[..., None], np.clip(pk * (.42 + .58 * smooth(lr, .30, .62)), 0, 1)); wg = campur(wg, np.clip(dasar * .85 + np.array([.05, .02, .02]), 0, 1), np.clip(smooth(K.V, gy + .15, gy + .33) * (.15 + 1.0 * gulung(K.U * 4 + pan * 2.6, K.V * 10, 3, 4)) * .8, 0, .85)); im = np.where(mg[..., None], wg, im)
    # tanah: punggung bukit gelap turun, lalu hamparan batu bersalju
    yt = float(kunci([(118, .765), (128, .775), (138, .83), (150, .855), (164, .875), (180, .885), (212, .885)], i)[0])
    y3 = garis(K, [(0, yt + .035), (.30, yt + .012), (.62, yt), (.95, yt + .012), (1.3, yt + .02), (2, yt - .01)], .012, 8, 7, pan * .9); m3 = K.V > y3; r3 = gulung(K.U * 5 + pan * 4.5, (K.V - yt) * 19 + 5, 10, 4); sal = smooth(r3, .56, .66) * ease((i - 132) / 14) * smooth(yt + .13 - K.V, 0, .08)
    wt = campur(np.array([.05, .032, .040]) * (.6 + r3)[..., None], np.clip(dasar.mean((0, 1)) * 1.25 + np.array([.14, .06, .04]), 0, 1), sal * .8); im = np.where(m3[..., None], wt, im)
    bd = float(kunci([(118, .742), (128, .77), (136, .84), (146, .92), (156, 1.02)], i)[0])
    if bd < 1.0: y4 = garis(K, [(0, bd + .10), (.25, bd + .055), (.5, bd + .03), (.72, bd + .035), (1.0, bd + .06), (1.2, bd + .012), (1.34, bd + .05), (1.6, bd + .14), (2, bd + .20)], .014, 3, 9, pan); im = np.where((K.V > y4)[..., None], np.array([.020, .014, .020]) * (1 + 1.4 * gulung(K.U * 7 + pan * 7, K.V * 12, 1, 3))[..., None], im)
    hx_ = float(kunci([(118, 262), (130, 268), (158, 280), (180, 296), (206, 306), (212, 308)], i)[0]) / 480
    return im, dict(gambar=tk.bukit(i), x=int(round(hx_ * K.T)) - 54, y=int(round((yt + .012) * K.T)) - 73)


# ================================================================== SHOT 3: dari atas, awan di bawah kaki (213-255)
def shot3(i):
    K = KH; t = (i - 213) / 24; dasar = NW(K, 'C', i); x, y = K.U + t * .02, K.V + t * .012
    wx, wy = fbm(x * 1.8, y * 1.8, 4, 3) - .5, fbm(x * 1.8 + 7, y * 1.8, 5, 3) - .5; H_ = lambda p, q: .74 * kol(p * 4.6 + wx * .7, q * 5.2 + wy * .7, 3, 3, .55) + .26 * fbm(p * 2, q * 2, 6, 3); n = H_(x, y); e = np.clip((n - H_(x + .014, y + .024)) * -3.0 + .10, -1, 1)
    kap = np.exp(-(((K.U - 1.12) / .42) ** 2 + ((K.V - .20) / .26) ** 2)); lub = smooth(fbm(x * 1.6 + 3, y * 1.6, 9, 4), .40, .58)
    im = dasar * np.clip(.66 + .30 * lub + (.75 + .30 * kap) * e + .14 * kap, .10, 1.75)[..., None]; im = campur(im, np.array([.07, .085, .15]) * (.5 + n)[..., None], (1 - lub) * smooth(-e, -.25, .5) * .62 * (1 - .6 * kap))
    # retakan tanah dan punggung batu
    for P, l in ((q_((0, 244), (46, 190), (70, 170), (110, 128), (150, 88), (190, 62)), .006), (q_((560, 0), (575, 22), (600, 40), (650, 70), (662, 100), (680, 128)), .005), (q_((60, 170), (30, 150), (0, 146)), .004)):
        d, s = goresan(K, P); im = campur(im, np.array([.045, .035, .055]), np.clip(l * K.T + .6 - d, 0, 1) * .85)
    r = kol(K.U * 11, K.V * 11, 12, 3, .62) ** 1.6; r2 = fbm(K.U * 7, K.V * 7, 2, 4)
    for P, tb in ((q_((225, 430), (290, 385), (360, 330), (430, 285)), .062), (q_((90, 380), (150, 335), (215, 300)), .034), (q_((690, 480), (706, 400), (720, 330), (742, 290)), .085)):
        d, s = goresan(K, P); m = smooth(tb * (.55 + .5 * np.sin(s * 3.1)) + (r2 - .5) * .16 - d / K.T, 0, .025); im = campur(im, np.clip(dasar.mean((0, 1)) * np.array([1.35, 1.05, .92]) * (.12 + 1.7 * r)[..., None], 0, 1), m * .9)
    gel = smooth(K.V, .60, .98) * (.55 + .6 * smooth(1 - r2, .3, .7)); im = campur(im, np.array([.012, .012, .024]), np.clip(gel, 0, .96))
    tk_ = K.V - .855 - .03 * (r2 - .5); p = (K.U - 1.01 < tk_ * .62) & (1.01 - K.U < tk_ * 1.75) & (tk_ > 0); im = np.where(p[..., None], np.clip(dasar.mean((0, 1)) * np.array([1.7, 1.25, 1.0]) * (.55 + .8 * r)[..., None], 0, 1), im)
    hx_, hy = kunci([(213, 622, 252), (224, 622, 252), (232, 616, 246), (242, 600, 232), (255, 566, 206)], i) / 480
    # sapuan kaki dan tangan mengaduk awan jadi pusaran
    k = ease((i - 224) / 14); L = Cahaya(K)
    if k:
        cx, cy = hx_ - .26, hy + .02; d = np.hypot((K.U - cx) / .19, (K.V - cy) / .19); a = np.arctan2(K.V - cy, K.U - cx); sw = .5 + .5 * np.sin(a * 3 - d * 7 + t * 7); im = campur(im, im * .45, np.exp(-((d - 1.02) / .13) ** 2) * k * .9 * (.45 + .6 * fbm(a * 3, d * 5, 2, 2)))
        L += (np.exp(-(d / .85) ** 2) * sw * (.3 + n) * k * .5)[..., None] * np.array([.55, .66, .85])
        R = np.random.default_rng(5)
        for z in range(46):
            a0, u0, s0 = R.uniform(0, 6.28), R.uniform(.8, 1.7), R.uniform(.5, 1.6); u = ((t * s0 + R.uniform()) % 1); X = cx + math.cos(a0 - 1.6 * u) * .19 * (u0 + .6 * u); Y = cy + math.sin(a0 - 1.6 * u) * .17 * (u0 + .6 * u); goris(K, L, X, Y, X + .012, Y - .006, np.array([.85, .85, .95]), .55 * k * (1 - u))
    im = layar(im, L); bay = np.exp(-(((K.U - hx_) / .15) ** 2 + ((K.V - hy - .11) / .12) ** 2)); im = campur(im, im * .35, bay * .7)
    return im, dict(gambar=tk.atas(i), x=int(round(hx_ * K.T)) - 54, y=int(round(hy * K.T)) - 52)


# ================================================================== SHOT 4: cincin menari di langit (256-343)
D_CINCIN = {
    'a': [(252, 398, 100, 112, 78, 8, 1), (260, 400, 105, 116, 80, 10, 1), (268, 370, 146, 104, 50, 16, 1), (274, 356, 148, 125, 48, 22, 1), (286, 320, 165, 155, 32, 24, .9), (298, 300, 172, 180, 26, 28, .85), (310, 290, 140, 180, 24, 32, .9), (322, 262, 150, 190, 60, 24, .9), (336, 238, 162, 216, 148, 14, 1), (344, 230, 168, 232, 165, 14, 1)],
    'b': [(252, 620, 128, 120, 66, 4, 1), (260, 610, 130, 126, 70, 5, 1), (268, 592, 150, 136, 80, 5, 1), (274, 560, 145, 146, 86, 9, 1), (286, 490, 112, 156, 76, 22, 1), (298, 400, 130, 158, 40, 33, 1), (310, 330, 150, 175, 22, 34, .8), (322, 300, 190, 150, 60, 14, .7), (336, 290, 196, 118, 84, 10, .8), (344, 280, 200, 120, 86, 8, .8)],
    'c': [(252, 752, 160, 102, 48, -9, .9), (260, 742, 162, 106, 52, -9, 1), (268, 730, 154, 122, 64, -8, 1), (274, 722, 152, 122, 74, -5, 1), (286, 706, 130, 137, 100, 0, 1), (298, 662, 108, 148, 118, 10, 1), (310, 540, 80, 235, 80, 52, 1), (322, 470, 100, 235, 34, 54, 1), (336, 430, 110, 210, 34, 62, 1), (344, 440, 110, 200, 40, 64, .9)],
    'd': [(252, 332, 182, 104, 40, 14, 1), (260, 335, 182, 106, 42, 14, 1), (268, 322, 200, 94, 36, 9, 1), (274, 330, 205, 104, 40, 12, 1), (286, 340, 215, 142, 32, 12, .9), (298, 330, 225, 200, 36, 9, .8), (310, 270, 212, 128, 29, 2, 1), (322, 300, 205, 200, 70, 12, .8), (336, 250, 210, 190, 96, 14, .6), (344, 250, 210, 190, 96, 14, .5)],
    'e': [(262, 790, 175, 60, 24, -14, 0), (278, 775, 180, 92, 40, -16, .6), (286, 770, 184, 112, 50, -15, .9), (298, 770, 176, 124, 74, -10, 1), (310, 732, 126, 152, 104, 0, 1), (322, 642, 118, 166, 128, 6, 1), (336, 560, 110, 120, 150, 20, .55), (344, 540, 110, 110, 150, 20, .4)],
    'f': [(300, 850, 190, 60, 30, -16, 0), (314, 815, 170, 110, 60, -14, .8), (322, 790, 150, 140, 90, -10, 1), (336, 754, 118, 164, 126, 8, 1), (344, 742, 110, 176, 138, 12, 1)],
    'g': [(320, 700, 220, 40, 20, 0, 0), (330, 745, 215, 95, 40, -8, .7), (344, 760, 210, 120, 56, -8, .9)]}


def shot4(i):
    K = KB; t = (i - 254) / 24; dasar = NW(K, 'D', i)
    im, e, al, X, Z = awan(K, dasar, 5, hor=.64, uc=1.1, skala=2.6, geser=(t * .04, -t * .05), ambang=.38, arah=(.10, .12), gelap=.55, terang=1.22, pudar=.26)
    im = serpih(K, im, X, Z, e, al, 9, np.array([1.0, .42, .20]), smooth(.42 - K.V, 0, .2) * smooth(K.U, .2, .7) * smooth(1.8 - K.U, 0, .3), .54, 1.5, .95); L = Cahaya(K); hangat = ease((i - 262) / 40)
    ff = {'a': 250, 'b': 260, 'c': 230, 'd': 60, 'e': 200, 'f': 300, 'g': 200}
    for n, P in D_CINCIN.items():
        c = _c480(P, i)
        if c[5] <= .02: continue
        ku = {'a': (1., .78, .42), 'b': (1., .76, .34), 'c': (1., .80, .45), 'd': (.75, .95, 1.), 'e': (1., .72, .38), 'f': (1., .84, .55), 'g': (1., .8, .6)}[n]; din = np.array([.45, .85, 1.]) if n != 'e' else np.array([.7, .85, .9])
        jejak(K, L, lambda j, P=P: _c480(P, max(j, 250)), i, n=6, sela=1.7, luruh=.84, p=c[5] * 1.12, panas=np.array(ku), ekorpanas=np.array(ku) * np.array([1., .72, .7]), dingin=din, fase=ff[n] + (i - 254) * 2.0, lebar=1.7, pijar=.024, utas=2, jarak=.06, isi=.34, warnaisi=np.array([.16, .42, .95]) * (1 - .6 * hangat) + np.array([.6, .4, .3]) * .6 * hangat, celah=.38)
        # benang cahaya halus di luar cincin
        cincin(K, L, c[0], c[1] - .012, c[2] * 1.07, c[3] * 1.10, c[4] - 3, p=c[5] * .35, panas=din, dingin=np.array(ku), fase=ff[n] + 120 + i, lebar=.8, pijar=.012, celah=.05)
        x_, y_ = K.U - c[0], K.V - c[1]; q = math.radians(c[4]); X_ = (x_ * math.cos(q) + y_ * math.sin(q)) / max(c[2], .02); Y_ = (-x_ * math.sin(q) + y_ * math.cos(q)) / max(c[3], .02); r = np.hypot(X_, Y_) + 1e-6; cs, sn = X_ / r, Y_ / r; al_ = fbm(cs * 1.7 + r * 1.1 + t, sn * 1.7 - r * 2.4 + 9, 3, 4); bw = fbm(cs * 1.1 + t * .8, sn * 1.1 + r * 3 + 4, 9, 3)
        dlm = smooth(1.0 - r, 0, .3) * smooth(al_, .40, .62) * .60 + np.exp(-((r - 1.06) / .17) ** 2) * smooth(al_, .34, .60) * .72; pn = np.clip({'a': .15, 'b': .62, 'c': .42, 'd': .0, 'e': .6, 'f': .5, 'g': .5}[n] + .30 * hangat + (bw - .5) * 2.4, 0, 1)
        im = campur(im, campur(np.array([.10, .40, .90]) * (.55 + .95 * al_)[..., None], np.array([1., .52, .20]) * (.50 + .85 * al_)[..., None], pn), np.clip(dlm * c[5], 0, .85))
    # kepulan putih di titik temu
    for (P, wr) in (([(252, 300, 190, .16, .05, .55), (280, 320, 200, .20, .05, .5), (300, 380, 190, .20, .05, .45), (314, 470, 190, .16, .07, .9), (324, 430, 200, .20, .11, .95), (336, 200, 215, .24, .09, .8), (344, 170, 215, .24, .10, .8)], (.82, .92, 1.)), ([(290, 640, 200, .05, .03, 0), (304, 660, 190, .10, .05, .7), (314, 690, 170, .10, .10, .8), (328, 650, 205, .09, .06, .6), (336, 648, 195, .10, .09, 1.), (344, 560, 205, .20, .12, 1.25)], (1., .93, .84))):
        v = kunci(P, i); f = np.exp(-(((K.U - v[0] / 480) / max(v[2], .01)) ** 2 + ((K.V - v[1] / 480) / max(v[3], .01)) ** 2)); L += (f * (.25 + 1.1 * gulung(K.U * 5 + t, K.V * 7 - t * .6, 7, 4)) * v[4] * .8)[..., None] * np.array(wr) * .8
    im = layar(im, L)
    # awan gelap bergerigi di cakrawala + daratan
    y1 = garis(K, q_((0, 262), (70, 262), (130, 256), (180, 300), (240, 306), (300, 330), (370, 356), (470, 368), (580, 368), (650, 360), (730, 338), (800, 326), (870, 318), (960, 300)), .034, 2, 11); y1 = y1 - .030 * (kol(K.U[0] * 9, K.U[0] * 0 + .5, 4, 3, .6) - .5); m1 = K.V > y1; r = kol(K.U * 10, K.V * 13, 4, 4, .62); r2 = kol(K.U * 10 + .16, K.V * 13 + .22, 4, 4, .62); dl = K.V - y1; s = np.clip(.30 + (r - r2) * 2.6, 0, 1.1) * (1 - smooth(dl, .01, .13)) * (.35 + .65 * smooth(np.abs(K.U - 1.05), .1, .6)); hj = np.clip(dasar.max((0, 1)) * np.array([.88, .62, .50]), 0, 1)
    im = np.where(m1[..., None], campur(np.array([.030, .024, .038]) * (.4 + r * (1 - smooth(dl, 0, .25)))[..., None], hj * (.55 + .5 * r)[..., None], np.clip(s, 0, 1) * .85), im); return im


# ================================================================== SHOT 5: hero di balik batu (344-349)
def shot5(i):
    K = KH; t = (i - 343) / 24; dasar = NW(K, 'E', i); n = fbm(K.U * 3, K.V * 3 - t, 3, 4); im = dasar * (.65 + .75 * n)[..., None]; L = Cahaya(K); geser = (i - 343) * .006
    for u, w, c, p in ((.60 + geser, .10, (1., .86, .74), 1.0), (.47 + geser, .07, (.45, .80, 1.), .6), (1.70, .07, (.35, .92, .88), .8), (1.45, .13, (.35, .85, .80), .42)): L += (np.exp(-((K.U - u) / w) ** 2) * (.6 + .6 * vn(K.U * 40, K.V * 3 - t * 4, 6)) * p * smooth(.62 - K.V, -.1, .4))[..., None] * np.array(c)
    im = layar(im, L); y = garis(K, q_((0, 100), (110, 92), (180, 96), (206, 130), (236, 182), (300, 200), (380, 202), (450, 228), (560, 244), (620, 262), (700, 250), (760, 268), (830, 300), (900, 330), (960, 352)), .012, 2, 14); r = gulung(K.U * 8, K.V * 13, 5, 4); s = np.clip((r - .5) * 3.2, 0, 1) * (1 - smooth(K.V - y, .0, .13)); batu = campur(np.array([.028, .026, .034]) * (.5 + r)[..., None], np.array([.80, .60, .52]), s * .8)
    batu = campur(batu, np.array([.004, .004, .008]), smooth(K.V, .55, .85))
    return im, dict(gambar=tk.batu(i), x=int(round(1.175 * K.T)) - 54, y=int(round(.13 * K.T)) - 29, depan=(K.V > y, batu))


# ================================================================== SHOT 6: bunga cahaya dan pilar (348-421)
def shot6(i):
    K = KB; t = (i - 350) / 24; dasar = NW(K, 'F', i); u = float(np.clip((i - 350) / 60, 0, 1.15)); n = fbm(K.U * 3.2, K.V * 3.2 - t * .1, 2, 5); n2 = fbm(K.U * 3.2 + .1, K.V * 3.2 - t * .1 + .1, 2, 5); im = dasar * (np.clip(.62 + .75 * n + 2.2 * (n - n2), .1, 1.5) * (1 - .42 * np.exp(-((K.U - 1.08) / .20) ** 2 - ((K.V - .42) / .24) ** 2)))[..., None]
    X, Z = K.U * 5 + 30, K.V * 6 + 30 - t * .05; im = serpih(K, im, X, Z, np.clip(.62 + (fbm(X * 1.6, Z * 1.6, 6, 4) - .5) * 2.6, 0, 1.2), np.ones_like(X), 9, np.array([1.0, .40, .22]), smooth(.45 - K.V, 0, .25) * smooth(K.U, .1, .4), .52, 1.2, 1., .5); L = Cahaya(K)
    gx = 505 + 26 * u; k = 1 - .15 * u; tb = 1.0 - .52 * u; PINK = np.array([1., .86, .76]); ST = lambda P, w0, w1, p=1., tepi=SIAN * .9, inti=PINK, ger=.55, pj=.034: pita(K, pita(K, L, q_(*P), (w0 * tb * 1.25, w1 * tb), inti * np.array([1., .92, .92]), tepi, p * k, pj, ger, 5, i), q_(*P), (w0 * tb * .45, w1 * tb * .3), np.array([1., .98, .95]), tepi, p * k * .8, .008, .2, 3, i)
    a = 24 * u        # lengkung kiri ikut menjauh sedikit
    ST([(gx - 46, 158), (gx - 90, 132), (gx - 175, 128), (gx - 270, 158 - .3 * a), (gx - 345, 230), (gx - 372, 318)], .012, .007, 1.); ST([(gx - 46, 176), (gx - 90, 164), (gx - 140, 190), (gx - 178, 250), (gx - 186, 340)], .010, .006, .95, np.array([.3, .8, .95]))
    ST([(gx - 40, 178), (gx - 72, 130), (gx - 125, 66), (gx - 215 - 2 * a, 6), (gx - 300 - 3 * a, -30)], .016, .008, 1.05); ST([(gx - 14, 165), (gx - 34, 80), (gx - 62 - a, -20)], .012, .009, .95); ST([(gx, 180), (gx + 1, 80), (gx + 2, -20)], .011, .008, 1., np.array([.4, .75, 1.]))
    ST([(gx + 28, 165), (gx + 52, 90), (gx + 100, 26), (gx + 140, -20)], .013, .009, .85); ST([(gx + 40, 165), (gx + 96, 118), (gx + 190, 84), (gx + 320, 72), (gx + 470, 98)], .012, .006, .95); ST([(gx + 46, 172), (gx + 90, 148), (gx + 160, 144), (gx + 250, 176), (gx + 330, 250)], .011, .005, .9)
    ST([(gx + 40, 180), (gx + 84, 196), (gx + 124, 250), (gx + 140, 330)], .009, .006, .8)
    # batang di tengah: berkas yang merekah ke tanah
    for z, (x1, y1) in enumerate(((-190, 408), (-128, 408), (-66, 412), (-6, 414), (40, 410), (104, 400), (170, 388))):
        x0 = -45 + 15 * z; ST([(gx + x0 * .9, 150), (gx + x0 * .62, 230), (gx + x0 * .8 + (x1 - x0) * .16, 310), (gx + x1 * (1 - .25 * u), y1)], .0065, .0085 * (1 - .4 * u), .72, np.array([1., .62, .5]) if z % 2 else SIAN * .8, PINK, .4, .022)
    v = (K.V - .10) / .75; bt = np.exp(-(((K.U - gx / 480) / (.075 + .10 * np.abs(v - .32) ** 1.6 * 2)) ** 2)) * smooth(K.V, -.2, .3) * smooth(.88 - K.V, 0, .1); L += bt[..., None] * np.array([1., .74, .64]) * (.24 - .10 * u)
    L.g = L.g / np.maximum(1, L.g.max(-1, keepdims=True) / .58); im = layar(im, L)          # pendar yang bertumpuk tidak boleh memutih
    # kabut merah muda di tanah dan pancuran bintang di kiri atas
    hz = np.exp(-((K.V - .77) / .10) ** 2) * (.45 + .7 * fbm(K.U * 3, K.V * 6, 7, 3)); im = campur(im, np.array([.95, .62, .52]), np.clip(hz * (.70 - .45 * u) * smooth(K.U, .1, .7), 0, .8)); R = np.random.default_rng(3); L = Cahaya(K); kp = max(0, 1 - (i - 350) / 30)
    if kp:
        for z in range(150): x, y, s = R.uniform(-.05, .62), R.uniform(0, .62), R.uniform(.4, 1); q = (t * s * 1.2 + R.uniform()) % 1; x += .12 * q; y += .10 * q * q; goris(K, L, x - .022 * s, y - .010 * s, x, y, np.array([.86, .84, 1.]), .9 * kp * s)
        L += (np.exp(-(((K.U - .06) / .22) ** 2 + ((K.V - .52) / .25) ** 2)) * kp * .6)[..., None] * np.array([1., .82, .84])
    # pilar cahaya: api miring di kanan, menyapu ke tengah, memucat jadi toska dan kuning
    xa = float(kunci([(348, 960), (355, 912), (362, 850), (370, 790), (380, 742), (392, 716), (404, 704), (420, 722)], i)[0]) / 480; xb = float(kunci([(348, 800), (355, 770), (362, 706), (370, 640), (380, 622), (392, 612), (404, 622), (420, 662)], i)[0]) / 480; wd = float(kunci([(348, 34), (355, 46), (362, 62), (374, 100), (390, 92), (404, 118), (420, 124)], i)[0]) / 480
    vv = np.clip(K.V / .84, 0, 1.2); cx = xa + (xb - xa) * vv ** .9; x = (K.U - cx) / (wd * (1.06 - .16 * vv)); x = x + (fbm(K.U * 5, K.V * 5 + t * 3, 4, 4) - .5) * .42 * ease((i - 354) / 12); alir = fbm(x * 2.6 + 9, K.V * 2.6 + t * 5.5, 11, 4); alir2 = fbm(x * 5.5, K.V * 4.2 + t * 8, 6, 4); tepi = np.abs(x) + (alir - .5) * 1.0 + (alir2 - .5) * .35; m = smooth(1.02 - tepi, 0, .34) * smooth(.875 - K.V + (alir2 - .5) * .05, 0, .04); pu = ease((i - 356) / 22)
    api = campur(np.broadcast_to(np.array([1., .45, .12]), im.shape), np.array([1., .86, .42]), smooth(alir + .25 - np.abs(x) * .4, .3, .75)); lembut = campur(np.broadcast_to(np.array([1., .80, .50]), im.shape), np.array([.99, .96, .82]), smooth(alir2, .30, .78)); tos = smooth(-x + (alir - .5) * 1.3, -.05 + .5 * (1 - ease((i - 384) / 14)), .75); lembut = campur(lembut, np.array([.42, .80, .76]) * (.7 + .55 * alir2)[..., None], np.clip(tos * ease((i - 366) / 20), 0, .9)); lembut = campur(lembut, np.array([1., .66, .36]), smooth(x + (alir2 - .5), .45, .95) * .7)
    pil = campur(api, lembut, pu); pend = np.exp(-np.maximum(np.abs(x) - .8, 0) / .42) * smooth(.95 - K.V, 0, .2); im = layar(im, pend[..., None] * campur(np.array([[[1., .45, .15]]]), np.array([[[.75, .72, .55]]]), np.full((1, 1), pu)) * .42); im = campur(im, pil, m * .94); im = layar(im, L)
    # tanah, hutan cemara, air
    y1 = garis(K, q_((0, 322 + 26 * u), (50, 346 + 20 * u), (110, 366), (180, 384), (250, 408), (300, 424), (420, 430), (700, 428), (760, 400), (840, 376), (900, 350), (960, 328)), .012, 3, 10); rk = cemara(K, [(x / 480, y / 480, h / 480, w / 480) for x, y, h, w in [(12, 332 + 26 * u, 34, 7), (30, 344 + 22 * u, 24, 6), (52, 352 + 14 * u, 22, 6), (78, 362 + 8 * u, 26, 6), (100, 368, 20, 5), (126, 374, 24, 6), (175 + 8 * u, 392, 84, 11), (205, 398, 40, 8), (258 + 10 * u, 416, 72, 9), (282, 420, 26, 6), (150, 382, 30, 6), (232, 408, 26, 6)]])
    ai = (K.V > y1) & (K.V < .955); kil = smooth(vn(K.U * 34 + t * 2, K.V * 120, 5), .62, .8) * smooth(K.U, .5, .8) * smooth(1.55 - K.U, 0, .25) * (1 - smooth(K.V, .90, .96)); tn = np.array([.020, .018, .026]) * np.ones_like(im); tn = campur(tn, np.clip(NW(K, 'F', i)[int(.8 * K.T)][None] * .95, 0, 1) * np.ones_like(im), kil * .75 * ai); im = np.where(((K.V > y1) | rk)[..., None], tn, im)
    # kabut gelap di pangkal pilar, lalu kabut pucat menutup shot
    bk = ease((i - 384) / 24); kb = np.exp(-(((K.U - 1.32) / .42) ** 2 + ((K.V - .86) / .085) ** 2)) * (.4 + 1. * gulung(K.U * 5, K.V * 7 - t * .3, 8, 4)); im = campur(im, np.array([.085, .115, .135]), np.clip(kb * bk, 0, .92)); pc = ease((i - 411) / 10)
    if pc: im = campur(im, np.clip(NW(K, 'F', 418) * (.75 + .5 * n)[..., None], 0, 1), np.clip(pc * .62 * smooth(1.35 - K.U, 0, .9) * smooth(.92 - K.V, 0, .25), 0, .8))
    return im


# ================================================================== SHOT 7: kamera menyapu lewat bahu hero, percik terlempar (422-445)
LEWAT = [(422, 240, 54), (423, 256, 54), (424, 272, 54), (425, 290, 55), (426, 310, 56), (427, 332, 60), (428, 352, 70), (429, 368, 86), (430, 380, 106), (431, 388, 124), (432, 395, 136), (433, 402, 144), (434, 410, 150), (435, 420, 158), (436, 434, 170)]


def _tata(a, X0, Y0, K):
    o = np.zeros((K.T, K.L, 4), a.dtype); h, w = a.shape[:2]; y0, y1, x0, x1 = max(0, Y0), min(K.T, Y0 + h), max(0, X0), min(K.L, X0 + w)
    if y1 > y0 and x1 > x0: o[y0:y1, x0:x1] = a[y0 - Y0:y1 - Y0, x0 - X0:x1 - X0]
    return o


def shot7(i):
    K = KB; t = (i - 422) / 24; dasar = NW(K, 'G', i); gs = float(kunci([(422, 0), (426, .34), (430, .58), (436, .72), (446, .80)], i)[0]); kab = max(0, 1 - (i - 422) / 14)
    im, e, al, X, Z = awan(K, dasar, 7, hor=.62, uc=1.0 + gs * .5, skala=2.8, geser=(-gs * 1.4, 0), ambang=.36, arah=(.12, .12), gelap=.42, terang=1.35, pudar=.24); n = al * e
    im = serpih(K, im, X, Z, e, al, 9, np.array([1.0, .42, .20]), smooth(.33 - K.V, 0, .14) * smooth(K.U, .3, .9), .50, 1.2, 1., .50); im = serpih(K, im, X, Z, e, al, 2, np.array([.96, .74, .64]), smooth(.52 - K.V, 0, .2), .56, 2.2, .45, .6); L = Cahaya(K)
    tl = ease((i - 432) / 8); L += (tirai(K, 1.46, .22, .44, .035, 3, i) * tl * 1.1)[..., None] * np.array([.12, .5, .85]); L += (np.exp(-(((K.U - 1.86) / .28) ** 2 + ((K.V - .27 - .05 * (K.U - 1.8)) / .035) ** 2)) * tl * .8)[..., None] * np.array([.25, .85, .9]); L += ((tirai(K, .26 + gs * .1, .12, .36, .06, 5, i) + tirai(K, .5, .24, .36, .05, 6, i) * .6) * smooth(i, 424, 429) * (1 - tl) * 1.1)[..., None] * np.array([.15, .55, 1.])
    # ledakan percik: melesat ke luar lalu jatuh
    q = i - 425.5; cx, cy = float(kunci([(422, 760), (428, 640), (431, 620), (446, 610)], i)[0]) / 480, .17
    if q > 0:
        R = np.random.default_rng(11); rad = 1.12 * (1 - math.exp(-q / 7)); f0 = math.exp(-q / 5.5); L += (np.exp(-(((K.U - cx) / .36) ** 2 + ((K.V - cy) / .15) ** 2)) * (1 - .8 * np.exp(-(((K.U - cx) / .10) ** 2 + ((K.V - cy) / .055) ** 2))) * f0 * 1.0 * (.4 + n))[..., None] * np.array([1., .42, .12])
        for z in range(30):
            a = 2 * math.pi * (z + R.uniform(-.3, .3)) / 30; s = R.uniform(.55, 1.1); r1 = rad * s * .8; r0 = max(.06, r1 - (.36 * math.exp(-q / 9) + .02) * s); jt = .0007 * q * q; k = min(1, 1.3 * math.exp(-q / 13)) * R.uniform(.6, 1.1); goris(K, L, cx + r0 * math.cos(a), cy + .42 * r0 * math.sin(a) + jt * .7, cx + r1 * math.cos(a), cy + .42 * r1 * math.sin(a) + jt, np.array([1., .80, .42]), 1.25 * k)
            if q < 8: goris(K, L, cx + r0 * math.cos(a), cy + .42 * r0 * math.sin(a) + jt * .7 + K.px, cx + r1 * math.cos(a), cy + .42 * r1 * math.sin(a) + jt + K.px, np.array([1., .5, .15]), .9 * k)
    im = layar(im, L); g0 = kunci([(422, 0), (428, 1), (446, 1.0)], i)[0]; P0 = [(0, .60), (.10, .58), (.30, .66), (.55, .74), (.8, .82), (1.2, .85), (2, .84)]; P1 = [(0, .64), (.30, .70), (.60, .735), (.95, .75), (1.3, .765), (1.6, .74), (2, .70)]; y1 = garis(K, [(a[0], a[1] * (1 - g0) + b[1] * g0) for a, b in zip(P0, P1)], .012, 4, 7, -gs); im = np.where((K.V > y1)[..., None], np.array([.030, .024, .034]) * (1 - .8 * smooth(K.V - y1, 0, .12))[..., None] + .003, im)
    if i >= 440: im = campur(im, shot1(i - 438), (i - 439) / 7)          # menyambung ke awal putaran
    if i > 436: return im, None
    (b, c), X0, Y0, Z = tk.lewat(i), *kunci(LEWAT, i)[:2], 8               # sprite aslinya diperbesar bulat 8x, tidak digambar ulang
    X0, Y0 = int(round(X0)) - 54 * Z, int(round(Y0)) - 44 * Z; C = np.zeros((*b.shape[:2], 4), np.float32)
    for (x, y), v in c.items():
        if 0 <= x < b.shape[1] and 0 <= y < b.shape[0]: C[y, x] = np.array(v, np.float32) / 255
    f = lambda a, dx=0: _tata(a.repeat(Z, 0).repeat(Z, 1), X0 + dx, Y0, K); C = f(C); im = campur(im, C[..., :3], C[..., 3]); M = f(b)
    for dx, p in ((-30, .14), (-20, .22), (-10, .34)): S = f(b, dx); im = campur(im, S[..., :3] / 255., (S[..., 3] > 0) * p)     # sisa gerak di belakangnya; badannya sendiri tetap utuh
    return im, dict(lukis=M)


# ================================================================== RANGKAIAN
BATAS = [(120, shot1), (213, shot2), (256, shot3), (344, shot4), (348, shot5), (422, shot6), (446, shot7)]
NAMA = ['langit', 'bukit', 'atas', 'menari', 'batu', 'bunga', 'lempar']
def shot_ke(i): return next(z for z, (b, _) in enumerate(BATAS) if i < b)


def tempel(im, h, K):
    """tokoh di atas latar: cahaya cincin apinya dicampur, badannya ditempel persis tanpa mengubah satu warna pun"""
    b, c = h['gambar']; X0, Y0 = h['x'], h['y']; L = np.zeros((*im.shape[:2], 4), np.float32)
    for (x, y), v in c.items():
        X, Y = x + X0, y + Y0
        if 0 <= X < K.L and 0 <= Y < K.T: L[Y, X] = [v[0] / 255, v[1] / 255, v[2] / 255, v[3] / 255]
    im = campur(im, L[..., :3], L[..., 3]); M = np.zeros((*im.shape[:2], 4), np.uint8); hh, ww = b.shape[:2]; y0, y1, x0, x1 = max(0, Y0), min(K.T, Y0 + hh), max(0, X0), min(K.L, X0 + ww); M[y0:y1, x0:x1] = b[y0 - Y0:y1 - Y0, x0 - X0:x1 - X0]; pj = L[..., 3] > .97; M[pj & (M[..., 3] == 0)] = np.dstack([np.round(L[..., :3] * 255), np.full(L.shape[:2], 255)]).astype(np.uint8)[pj & (M[..., 3] == 0)]
    if h.get('depan'): m, w = h['depan']; im = np.where(m[..., None], w, im); M[m] = 0
    return im, M


LARUT = [(120, 122, 0), (348, 350, 4)]       # (mulai, selesai, shot lama); larut titik demi titik (pola 4x4), jadi piksel hero tidak pernah setengah bening


def mentah(z, i):
    """-> (gambar 0..1, lapisan hero RGBA atau None, kisi) untuk shot ke-z"""
    r = BATAS[z][1](i); im, h = r if isinstance(r, tuple) else (r, None); K = KH if im.shape[0] == KH.T else KB; M = None
    if h and 'gambar' in h: im, M = tempel(im, h, K)
    if h and 'lukis' in h: M = h['lukis']
    return im, M, K


_PAL = {}
def palet(z):
    if z not in _PAL: _PAL[z] = Palet(json.load(open(D + '/palet.json'))[NAMA[z]])
    return _PAL[z]


def jadi(z, i):
    """satu shot, sudah berpalet, 384x192; hero ditempel sesudah palet supaya warnanya persis aslinya"""
    im, M, K = mentah(z, i); o = palet(z)(np.clip(im, 0, 1), 12. if K is KB else 9.); hero = np.zeros(o.shape[:2], bool)
    if M is not None: hero = M[..., 3] > 0; o[hero] = M[hero][:, :3]
    n = KB.T // K.T; return o.repeat(n, 0).repeat(n, 1), hero.repeat(n, 0).repeat(n, 1)


def bingkai(i):
    o, h = jadi(shot_ke(i), i)
    for a, b, lama in LARUT:
        if a <= i < b:
            (p, hp), (q, hq) = jadi(lama, i), jadi(lama + 1, i); B = np.kron(BAYER, np.ones((2, 2))); B = (B - B.min()) / (B.max() - B.min())
            m = np.tile(B, (KB.T // 8, KB.L // 8)) * .98 + .01 < (i - a + 1) / (b - a + 1); o = np.where(m[..., None], q, p); h = np.where(m, hq, hp)
    return o, h


def _palet1(z, n=60):
    from scipy.cluster.vq import kmeans2
    S = []
    for i in np.linspace(BATAS[z - 1][0] if z else AWAL, BATAS[z][0] - 1, 7).astype(int):
        im = mentah(z, int(i))[0].reshape(-1, 3); im = im[:: max(1, len(im) // 9000)]; j = im.max(1) - im.min(1); S += [im, im[j > np.quantile(j, .85)]]         # warna pekat dihitung dua kali supaya cincin dan bara tidak hilang
    X = np.clip(np.concatenate(S), 0, 1) * 255; w = np.array([1.5, 2., 1.4]); c, _ = kmeans2(X * w, n, iter=30, minit='++', seed=4)
    return sorted({tuple(int(round(v)) for v in q) for q in np.clip(c / w, 0, 255)}, key=sum)


def buat_palet():
    """satu palet per shot, dihitung dari gambar shot itu sendiri"""
    from multiprocessing import Pool
    with Pool() as p: P = dict(zip(NAMA, p.map(_palet1, range(len(BATAS)), chunksize=1)))
    json.dump(P, open(D + '/palet.json', 'w'))


def _simpan(i):
    o, h = bingkai(i); os.makedirs(HASIL + '/bingkai', exist_ok=True); Image.fromarray(np.dstack([o, np.where(h, 254, 255).astype(np.uint8)])).save(f'{HASIL}/bingkai/{i:04d}.png'); return i          # alfa 254 = piksel hero, dipakai pemeriksa


HASIL = os.environ.get('SINEMA_HASIL', D + '/hasil')
if __name__ == '__main__':
    from multiprocessing import Pool
    p = sys.argv[1:] or ['semua']
    if p[0] == 'palet' or not os.path.exists(D + '/palet.json'): buat_palet()
    if p[0] != 'palet':
        with Pool() as k: L = k.map(_simpan, [int(x) for x in p[1:]] if p[0] == 'uji' else range(AWAL, AKHIR + 1), chunksize=4)
        print(len(L), 'gambar ->', HASIL + '/bingkai')
