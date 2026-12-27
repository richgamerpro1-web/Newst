"""Cincin sebagai benda tiga dimensi: pita logam bertebal, dengan sisi luar berukir, sisi dalam yang gelap, dan bibir yang terang.

Koordinat layar: x ke kanan, y ke bawah, z ke arah penonton. Dunia: X ke kanan, Y ke atas dari lantai, Z menjauh; kamera sedikit menunduk,
jadi lingkaran di lantai tampak sebagai elips pipih yang sama dengan gelombang lantai di ../gerak/fx.py."""
import math
import numpy as np
from scipy.ndimage import distance_transform_edt as edt
from alat_langit import fbm

SM = .26; CM = math.sqrt(1 - SM * SM)
LAMPU = np.array([-.50, -.74, .45]); LAMPU = LAMPU / np.linalg.norm(LAMPU)
_c = lambda *q: np.array(q, np.float32) / 255
EMAS = np.stack([_c(66, 24, 22), _c(132, 54, 26), _c(206, 108, 34), _c(248, 176, 66), _c(255, 226, 146), _c(255, 252, 232)])
# logam yang membara: persik di dekat sumbu cincin-cincinnya, biru es dan toska di ujung yang jauh
PERSIK = np.stack([_c(92, 34, 40), _c(172, 72, 58), _c(238, 140, 98), _c(254, 192, 146), _c(255, 228, 198), _c(255, 251, 240)])
ES = np.stack([_c(24, 34, 92), _c(40, 82, 178), _c(84, 152, 236), _c(150, 208, 252), _c(212, 240, 255), _c(250, 254, 255)])
LAUT = np.stack([_c(18, 54, 74), _c(28, 108, 124), _c(78, 184, 178), _c(152, 228, 212), _c(214, 250, 236), _c(250, 255, 250)])
arah = lambda v: np.asarray(v, float) / max(1e-9, float(np.linalg.norm(v)))


def layar(X, Y, Z, x0=128., y0=112.):
    """titik dunia -> titik layar"""
    return np.array([x0 + X, y0 - Y * CM - Z * SM, Y * SM - Z * CM])


def tegak(phi, condong=0.):
    """arah poros cincin yang berdiri tegak seperti halaman buku pada sudut phi dari sumbu tengah"""
    p, c = math.radians(phi), math.radians(condong); X, Y, Z = -math.sin(p) * math.cos(c), math.sin(c), math.cos(p) * math.cos(c)
    return arah(layar(X, Y, Z, 0, 0))


def dari_elips(a, b, putar, atas=1):
    """poros cincin yang di layar tampak sebagai elips a x b yang diputar"""
    q = math.radians(putar); k = min(1., b / max(a, 1e-6)); s = math.sqrt(1 - k * k) * atas
    return np.array([-math.sin(q) * s, math.cos(q) * s, k])


def _permukaan(r):
    """-> daftar (titik, terang) semua permukaan cincin yang menghadap penonton"""
    n = arah(r['n']); R, h, t, put = r['R'], r['h'], r['t'], r['put']; P0 = np.asarray(r['pusat'], float)
    b = np.array([0., -1., 0.]) if abs(n[1]) < .9 else np.array([1., 0., 0.]); e1 = arah(np.cross(b, n)); e2 = np.cross(n, e1)
    m = max(28, int(2 * math.pi * (R + t) * 1.8)); th = np.arange(m) / m * 2 * math.pi; o = np.cos(th)[:, None] * e1 + np.sin(th)[:, None] * e2
    j = max(5, round((R + t) * .62)); fr = (th / (2 * math.pi) * j + put) % 1; besar = R > 9
    kil = np.exp(-(((th - put * 6.2832 / j * 3 + math.pi) % (2 * math.pi) - math.pi) / .22) ** 2) + .7 * np.exp(-(((th - put * 6.2832 / j * 3) % (2 * math.pi) - math.pi) / .16) ** 2)
    H = []
    v = np.linspace(-h, h, max(2, int(h * 3.6) + 1)); w = np.abs(v) / max(h, 1e-6)
    for sg in (1, -1):
        N = sg * o; lihat = N[:, 2] > .02
        if not lihat.any(): continue
        P = P0 + (R + sg * t) * o[:, None, :] + v[None, :, None] * n; cah = np.clip(N @ LAMPU, 0, 1)[:, None]
        if sg > 0: T = .40 + .40 * cah + .30 * kil[:, None] + np.where(w > .72, .20, 0) - (np.where((w < .60) & (fr[:, None] < .34), .30, 0) if besar else 0)
        else: T = .15 + .20 * cah + np.where(w > .78, .14, 0) + .10 * kil[:, None]
        H.append((P[lihat].reshape(-1, 3), np.broadcast_to(T, (m, len(v)))[lihat].ravel()))
    q = np.linspace(-t, t, max(2, int(t * 3.6) + 1)); sg = 1 if n[2] >= 0 else -1
    if abs(n[2]) > .02:
        P = P0 + (R + q)[None, :, None] * o[:, None, :] + sg * h * n; w = q / max(t, 1e-6); lk = (o @ LAMPU)[:, None]
        T = .50 + .20 * lk * w + .16 * abs(n[2]) + .34 * kil[:, None] + np.where(w > .55, .12, 0) - (np.where((np.abs(w) < .5) & (fr[:, None] < .34), .28, 0) if besar else 0)
        H.append((P.reshape(-1, 3), np.broadcast_to(T, (m, len(q))).ravel()))
    return H


def lukis(un, ov, L, f, lidah=1., cahaya=1.):
    """menggambar semua cincin di L sekaligus, saling menutupi menurut kedalamannya.
    Tiap cincin: pusat, n, R, h, t, put, p, aura (empat warna), depan ('lantai' = yang di depan hero, 'tangan' = separuh dekat, 'semua' = selalu di depan, None = selalu di belakang),
    bodi (enam warna logam), ujung + bara (warna logam di ujung yang jauh dari sumbu x = 128, dan seberapa kuat)"""
    T_, L_ = un.a.shape; X, Y, Z, V, I, D = [], [], [], [], [], []
    for i, r in enumerate(L):
        if r.get('p', 1) <= .04 or r['R'] < 1: continue
        for P, v in _permukaan(r):
            x, y, z = P.T; Yd = -(y - 112.) * CM + z * SM; Zd = -(y - 112.) * SM - z * CM; tampak = np.ones(len(x), bool)
            if r.get('tanah'): tampak = Yd > .3          # yang masih terbenam tidak kelihatan
            d = {'lantai': Zd < -1.5, 'tangan': z > r['pusat'][2] + .05, 'semua': np.ones(len(x), bool), None: np.zeros(len(x), bool)}[r.get('depan')]
            X.append(x[tampak]); Y.append(y[tampak]); Z.append(z[tampak]); V.append(v[tampak]); I.append(np.full(tampak.sum(), i)); D.append(d[tampak])
    if not X: return
    X, Y, Z, V, I, D = map(np.concatenate, (X, Y, Z, V, I, D)); xi, yi = np.floor(X + .5).astype(int), np.floor(Y + .5).astype(int); ok = (xi >= 0) & (xi < L_) & (yi >= 0) & (yi < T_)
    A = np.stack([r.get('aura', EMAS[1:5]) for r in L]); p_ = np.array([r.get('p', 1.) for r in L], np.float32); B = np.stack([r.get('bodi', EMAS) for r in L])
    for lap, pl in ((un, ok & ~D), (ov, ok & D)):
        if not pl.any(): continue
        u = np.argsort(Z[pl], kind='stable'); a, b = yi[pl][u], xi[pl][u]; id_ = np.full((T_, L_), -1); te = np.zeros((T_, L_)); id_[a, b] = I[pl][u]; te[a, b] = V[pl][u]; M = id_ >= 0
        d, (iy, ix) = edt(~M, return_indices=True); dekat = id_[iy, ix]; pp = p_[dekat]; g = A[dekat]; yy, xx = np.mgrid[0:T_, 0:L_]
        if lap is un:
            lap.tumpuk(g[..., 0, :], .66 * cahaya * pp * np.exp(-(d - 1) / 2.7) * (d > 0) * (d < 11))
            if lidah:
                e = fbm(xx * .17 + f * .06, yy * .17 + f * .16, 7, 3); hh = lidah * (1.1 + 15 * np.clip(e - .47, 0, 1)); lap.tumpuk(g[..., 1, :], (d > 0) * (d < hh) * pp * .85); lap.tumpuk(g[..., 2, :], (d > 0) * (d < hh * .5) * pp * .9)
        lap.tumpuk(g[..., 0, :] * .32, (d > 0) * (d < 1.3) * pp * .95)          # garis tepi gelap supaya bentuknya terbaca
        W = B[np.maximum(id_, 0), np.clip((te * 6).astype(int), 0, 5)]; lap.tumpuk(W, M * p_[np.maximum(id_, 0)] * 1.2)
        if any('ujung' in r for r in L):
            U = np.stack([r.get('ujung', EMAS) for r in L]); br = np.array([r.get('bara', 0.) for r in L], np.float32); j = np.maximum(id_, 0)
            lap.tumpuk(U[j, np.clip((te * 6).astype(int), 0, 5)], M * br[j] * p_[j] * np.clip((np.abs(xx - 128) - 16) / 30, 0, 1))
