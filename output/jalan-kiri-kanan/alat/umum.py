"""Alat bersama: kanvas, kaki, lengan, kain, rambut, dan cahaya. Tidak memuat gambar tokoh apa pun."""
import math

import numpy as np

from mesin import (Jalan, Lapis, bulat, buka, garis_px, palet, pegas, peta, poligon, potong, ruas, sendi, tali, telapak,
                   tumpuk, lutut_ik, TAU)


class Rangka:
    """Ukuran kanvas dan posisi lantai. x = 0 di tengah pinggul, y = 0 di lantai (garis bawah sepatu)."""
    def __init__(s, nama, w=84, h=76, cermin=False):
        s.nama, s.w, s.h = nama, w, h
        s.cx, s.g = w // 2, h - 6
        s.pal = palet(nama); s.a = buka(nama, cermin)

    def lapis(s, garis="A"):
        return Lapis(s.w, s.h, s.pal[garis] if garis else None)

    def t(s, x, y):
        return s.cx + x, s.g + y


def kaki(R, L, J, i, sisi, pangkal, dx, paha, betis, sepatu, l1, l2, dalam=0, bob=0, tambah=0.6, **kw):
    """Satu kaki lengkap: paha, betis (IK), telapak. pangkal = (x, tinggi pinggul)."""
    mx, my = J.mata[sisi][i]; q = J.sudut_kaki[sisi][i]
    mt = kw.get("mata", 2.0)
    A = R.t(dx + mx, -mt - my - dalam)
    H = R.t(pangkal[0] + J.maju[i], -pangkal[1] + bob)
    K = lutut_ik(H, A, l1, l2)
    ruas(L, H, K, paha, R.pal)
    ruas(L, K, (A[0], A[1] + tambah), betis, R.pal)
    menapak = J.fase[sisi][i] <= J.lepas
    telapak(L, A, q, menapak, sepatu, **kw)
    return H, K, A


def elips(a, cx, cy, rx, ry):
    """Piksel aset di dalam elips (untuk perisai)."""
    y, x = np.mgrid[:a.shape[0], :a.shape[1]]
    o = a.copy(); o[((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 > 1] = 0; o[o[..., 3] < 255] = 0
    return o


def leher(spr, baris, warna):
    """Tambah piksel leher di bawah dagu supaya kepala yang tertinggal 1 px tidak membuka celah."""
    for y, x0, x1 in baris:
        for x in range(x0, x1 + 1):
            if spr[y, x, 3] == 0:
                spr[y, x] = (*warna, 255)
    return spr


def lengan2ruas(L, R, S, q, e, atas, bawah, l1, l2, isi):
    """Lengan bersendi: bahu -> siku -> tangan. q, e = sudut lengan atas dan lengan bawah (radian)."""
    E = S[0] + l1 * math.sin(q), S[1] + l1 * math.cos(q)
    T = E[0] + l2 * math.sin(e), E[1] + l2 * math.cos(e)
    ruas(L, S, E, atas, R.pal); sendi(L, E, 1.5, R.pal[isi]); ruas(L, E, T, bawah, R.pal)
    return E, T




def pita(L, titik, lebar, warna):
    """Kain/tali tebal sepanjang garis tengah `titik`. `lebar(u)` -> (sisi belakang/atas, sisi depan/bawah) dalam px.
    `warna(u, v)`: u = 0 pangkal .. 1 ujung, v = jarak dari garis tengah (+ = depan saat menjuntai, bawah saat terbang)."""
    P = np.asarray(titik, float); D = np.diff(P, axis=0); pj = np.hypot(D[:, 0], D[:, 1]); tot = pj.sum()
    if tot < 0.5:
        return
    awal = np.concatenate([[0], np.cumsum(pj)])
    tepi = max(max(lebar(u / 10)) for u in range(11)) + 1
    x0, y0 = np.floor(P.min(0) - tepi).astype(int); x1, y1 = np.ceil(P.max(0) + tepi).astype(int)
    for y in range(max(0, y0), min(L.px.shape[0], y1 + 1)):
        for x in range(max(0, x0), min(L.px.shape[1], x1 + 1)):
            px, py = x + 0.5, y + 0.5; best = None
            for k in range(len(D)):
                if pj[k] < 1e-6:
                    continue
                t = ((px - P[k, 0]) * D[k, 0] + (py - P[k, 1]) * D[k, 1]) / pj[k] ** 2
                if (k == 0 and t < 0) or (k == len(D) - 1 and t > 1):
                    if t < -0.02 or t > 1.02:
                        continue
                t = max(0.0, min(1.0, t))
                qx, qy = P[k, 0] + t * D[k, 0], P[k, 1] + t * D[k, 1]
                d = math.hypot(px - qx, py - qy)
                if best is None or d < best[0]:
                    s = D[k, 1] * (px - qx) - D[k, 0] * (py - qy)
                    best = (d, (awal[k] + t * pj[k]) / tot, d if s >= 0 else -d)
            if best is None:
                continue
            d, u, v = best; a, b = lebar(u)
            if -a <= v <= b:
                c = warna(u, v) if callable(warna) else warna
                if c is not None:
                    L.set(x, y, c)


def miring(spr, pusat, tan):
    """Kemiringan kecil benda panjang mendatar (busur, pedang): tiap kolom turun/naik bilangan bulat."""
    ys, xs = np.nonzero(spr[..., 3])
    t = int(math.ceil(max(abs(xs - pusat)) * abs(tan))) + 1
    h, w = spr.shape[:2]; o = np.zeros((h + 2 * t, w, 4), np.uint8)
    for x in range(w):
        d = bulat((x - pusat) * tan)
        o[t + d:t + d + h, x] = spr[:, x]
    return o, t


def pilin(spr, baris, x0, x1, d):
    """Dada berputar: isi baris bergeser 1 px di dalam garis tepi yang tetap."""
    if d == 0:
        return spr
    o = spr.copy()
    for y in baris:
        for x in range(x0, x1 + 1):
            s = x - d
            s = x0 + 1 if s < x0 else x1 - 1 if s > x1 else s     # garis terang di tepi tidak jadi dua kali lebar
            if o[y, x, 3] and spr[y, s, 3]:
                o[y, x] = spr[y, s]
    return o


def pantul(J, k=0.4, redam=0.6):
    """Benda yang tergantung di badan (tabung panah, rambut): naik-turunnya tertinggal dari badan."""
    return pegas(J.bob, k, redam)


def sudut_lengan(J, sisi, ayun=1.0, tengah=0.0, siku0=8.0, siku=1.0):
    """Sudut lengan atas dan lengan bawah (radian). Ayunan dari rekaman diperbesar `ayun` kali di sekitar titik tengahnya;
    siku hampir lurus di belakang dan menekuk saat lengan maju."""
    L = J.lengan[sisi]; m = (L.max() + L.min()) / 2; B = J.siku[sisi]
    q = (L - m) * ayun + tengah; e = q + siku0 + (B - B.min()) * siku
    return np.radians(q), np.radians(e)


def perl(J, arr):
    """Nilai per frame -> fungsi waktu kontinu (untuk jangkar kain)."""
    N = J.N
    def f(t):
        i = int(math.floor(t)); u = t - i
        return arr[i % N] * (1 - u) + arr[(i + 1) % N] * u
    return f


def lentur(spr, bobot, dx, dy, garis):
    """Rambut/kain melengkung: tiap piksel digambar ulang dari tempat asalnya menurut bobot 0 (akar) .. 1 (ujung).
    Saat dx = dy = 0 hasilnya persis sama dengan aset. Garis tepi yang terputus ditutup lagi."""
    h, w = spr.shape[:2]; y, x = np.mgrid[:h, :w]
    b = bobot(x.astype(float), y.astype(float))
    sx = np.floor(x - b * dx + 0.5).astype(int); sy = np.floor(y - b * dy + 0.5).astype(int)
    ok = (sx >= 0) & (sx < w) & (sy >= 0) & (sy < h)
    o = np.zeros_like(spr); o[ok] = spr[sy[ok], sx[ok]]
    isi = o[..., 3] > 0
    dalam = isi & ~np.all(o[..., :3] == np.array(garis[:3]), axis=-1)
    d = np.zeros_like(isi)
    d[1:] |= dalam[:-1]; d[:-1] |= dalam[1:]; d[:, 1:] |= dalam[:, :-1]; d[:, :-1] |= dalam[:, 1:]
    o[d & ~isi] = (*garis[:3], 255)
    return o


def ayun_rambut(J, panjang=9.0, amp=(1.8, 1.4), g=0.5, angin=-0.10, redam=0.84, kaku=0.05, sudut=-0.5):
    """Rambut sebagai rantai tergantung di kepala: ujungnya tertinggal saat kepala naik, turun, maju, lalu mengayun balik."""
    mx, my = perl(J, J.maju), perl(J, J.bob)
    N = J.N
    P = tali(N, lambda f: (mx(f), my(f)), [panjang / 3] * 3, sudut, g=g, redam=redam, kaku=kaku, bentuk=[sudut] * 3,
             angin=lambda f, m: (angin * (1 + 0.6 * math.sin(TAU * (2 * f / N - 0.5 * m))), 0.03 * math.sin(TAU * (2 * f / N + 0.2))))
    u = P[:, -1] - P[:, 0]; u = u - u.mean(0)
    for k in (0, 1):
        m = np.abs(u[:, k]).max()
        u[:, k] *= amp[k] / m if m > 1e-6 else 0
    return u


def tepi(a, lo, hi):
    return np.clip((a - lo) / (hi - lo), 0, 1)


def condong(spr, pusat_y, geser):
    """Badan miring sedikit: baris atas bergeser maju/mundur (bilangan bulat), pinggang tetap."""
    ys = np.nonzero(spr[..., 3].any(1))[0]; atas = ys.min(); o = np.zeros_like(spr)
    for y in ys:
        d = bulat(geser * max(0.0, (pusat_y - y) / max(1, pusat_y - atas)))
        o[y] = np.roll(spr[y], d, 0)
    return o


def rantai_ayun(J, panjang, sudut, ruas=5, amp=(2.5, 2.0), g=0.25, angin=(-0.05, 0.0), gelora=0.10, redam=0.88, kaku=0.06, kali=2, fase=0.0, bob=None):
    """Rambut panjang/kain: rantai lentur yang akarnya menempel di kepala. Hasil: simpangan tiap titik dari bentuk istirahat,
    N x (ruas+1) x 2. Gelombang merambat dari akar ke ujung, jadi ujungnya selalu terlambat."""
    N = J.N; mx, my = perl(J, J.maju), perl(J, J.bob if bob is None else np.asarray(bob, float))
    P = tali(N, lambda f: (mx(f), my(f)), [panjang / ruas] * ruas, sudut, g=g, redam=redam, kaku=kaku, bentuk=[sudut] * ruas,
             angin=lambda f, m: (angin[0] + gelora * m * math.sin(TAU * (kali * f / N - 0.75 * m) + fase),
                                 angin[1] + gelora * m * math.cos(TAU * (kali * f / N - 0.75 * m) + fase)))
    U = P - P[:, :1]; U = U - U.mean(0, keepdims=True)
    for k in (0, 1):                                              # makin ke ujung makin lebar ayunannya
        for q in range(1, ruas + 1):
            m = np.abs(U[:, q, k]).max()
            U[:, q, k] *= amp[k] * (q / ruas) ** 1.25 / m if m > 1e-6 else 0
    return U


def lentur_rantai(spr, s, U, garis, bobot=1.0):
    """Seperti `lentur`, tetapi tiap piksel mengikuti titik rantai pada jarak s (0 = akar, 1 = ujung)."""
    h, w = spr.shape[:2]; y, x = np.mgrid[:h, :w].astype(float)
    t = np.clip(s(x, y), 0, 1); M = len(U) - 1; k = t * M; i = np.minimum(k.astype(int), M - 1); f = k - i
    dx = (U[i, 0] * (1 - f) + U[i + 1, 0] * f) * bobot; dy = (U[i, 1] * (1 - f) + U[i + 1, 1] * f) * bobot
    sx = np.floor(x - dx + 0.5).astype(int); sy = np.floor(y - dy + 0.5).astype(int)
    ok = (sx >= 0) & (sx < w) & (sy >= 0) & (sy < h)
    o = np.zeros_like(spr); o[ok] = spr[sy[ok], sx[ok]]
    isi = o[..., 3] > 0; dalam = isi & ~np.all(o[..., :3] == np.array(garis[:3]), axis=-1)
    d = np.zeros_like(isi)
    d[1:] |= dalam[:-1]; d[:-1] |= dalam[1:]; d[:, 1:] |= dalam[:, :-1]; d[:, :-1] |= dalam[:, 1:]
    o[d & ~isi] = (*garis[:3], 255)
    return o


def cahaya(L, warna, alfa=(105, 45)):
    """Pendar tembus pandang di sekeliling garis cahaya (sihir, petir, api), seperti di aset."""
    m = L.px[..., 3] == 255; isi = m.copy()
    for a in alfa:
        d = isi.copy()
        d[1:] |= isi[:-1]; d[:-1] |= isi[1:]; d[:, 1:] |= isi[:, :-1]; d[:, :-1] |= isi[:, 1:]
        L.px[d & ~isi] = (*warna[:3], a); isi = d
    return L


def aset_kunci(nama, cermin, huruf, tambahan=None):
    """Aset yang warnanya ternoda pendar: tiap piksel dibulatkan ke warna utama aset yang terdekat."""
    a = buka(nama, cermin); p = palet(nama); V = np.array([p[k] for k in huruf] + list((tambahan or {}).values()), int)
    q = a[..., :3].astype(int); i = ((q[:, :, None] - V[None, None]) ** 2).sum(-1).argmin(-1)
    o = a.copy(); o[..., :3] = V[i]; o[a[..., 3] < 255] = 0
    return o


def halus(pts, n=10):
    """Kurva Catmull-Rom melewati titik-titik (lintasan cahaya disalin dari aset)."""
    P = np.array(pts, float); P = np.vstack([2 * P[0] - P[1], P, 2 * P[-1] - P[-2]]); o = []
    for i in range(1, len(P) - 2):
        for k in range(n):
            t = k / n
            o.append(0.5 * (2 * P[i] + (P[i + 1] - P[i - 1]) * t + (2 * P[i - 1] - 5 * P[i] + 4 * P[i + 1] - P[i + 2]) * t * t
                            + (3 * P[i] - P[i - 1] - 3 * P[i + 1] + P[i + 2]) * t ** 3))
    o.append(P[-2]); return np.array(o)


def goresan(L, jalur, umur, tebal, warna, panjang=0.55, geser=(0, 0)):
    """Goresan cahaya yang merambat di sepanjang jalurnya: kepala di depan, ekor menyusul, menipis di kedua ujung.
    umur 0..1 = lahir .. hilang. Dipakai untuk sihir dan petir supaya bergerak, bukan diam."""
    if not 0 <= umur <= 1:
        return
    a = max(0.0, umur * (1 + panjang) - panjang); b = min(1.0, umur * (1 + panjang))
    M = len(jalur) - 1; ia, ib = a * M, b * M
    if ib - ia < 1.0:
        return
    idx = np.linspace(ia, ib, max(3, int(ib - ia) + 1))
    P = np.array([jalur[int(k)] * (1 - k % 1) + jalur[min(M, int(k) + 1)] * (k % 1) for k in idx]) + np.array(geser) * umur
    r = lambda u: tebal * (0.25 + 0.75 * math.sin(math.pi * min(1, max(0, u))))
    pita(L, P, lambda u: (r(u), r(u)), warna)


def kain(J, jangkar, panjang, ruas, sudut, g=0.34, angin=-0.28, gelora=0.16, naik=0.0, redam=0.87, kali=2, rambat=0.85, beda=0.55, bob=None, kaku=0.0):
    """Jubah: beberapa helai rantai berdampingan. jangkar = [(x, y), ...] titik jahitan di bahu/punggung (relatif badan).
    Angin dari arah jalan mendorong ke belakang, gelombang merambat dari bahu ke ujung, tiap helai sedikit terlambat dari helai
    sebelahnya sehingga lipatannya bergerak. Hasil: N x helai x (ruas+1) x 2."""
    N = J.N; mx, my = perl(J, J.maju), perl(J, J.bob if bob is None else np.asarray(bob, float)); H = []
    for k, (x, y) in enumerate(jangkar):
        pj = panjang[k] if isinstance(panjang, (list, tuple)) else panjang
        sd = sudut[k] if isinstance(sudut, (list, tuple)) else sudut
        f0 = -beda * k
        H.append(tali(N, lambda f, x=x, y=y: (x + mx(f), y + my(f)), [pj / ruas] * ruas, sd, g=g, redam=redam, kaku=kaku, bentuk=[sd] * ruas,
                      angin=lambda f, m, f0=f0: (angin * (1 + 0.25 * math.sin(TAU * f / N * kali + f0)) + gelora * m * math.sin(TAU * (kali * f / N - rambat * m) + f0),
                                                 naik + gelora * 0.45 * m * math.cos(TAU * (kali * f / N - rambat * m) + f0))))
    return np.stack(H, 1)


def gambar_kain(L, S, warna):
    """Isi kain di antara helai-helai. `warna(u, v)`: u = 0 helai pertama .. 1 helai terakhir, v = 0 bahu .. 1 ujung bawah."""
    K, M = S.shape[:2]; halus_ = 3
    k0 = np.linspace(0, K - 1, (K - 1) * halus_ + 1); m0 = np.linspace(0, M - 1, (M - 1) * halus_ + 1)
    def titik(k, m):
        a, b = min(K - 2, int(k)), min(M - 2, int(m)); s, t = k - a, m - b
        return (S[a, b] * (1 - s) + S[a + 1, b] * s) * (1 - t) + (S[a, b + 1] * (1 - s) + S[a + 1, b + 1] * s) * t
    T = np.array([[titik(k, m) for m in m0] for k in k0])
    for a in range(len(k0) - 1):
        for b in range(len(m0) - 1):
            c = warna((a + 0.5) / (len(k0) - 1), (b + 0.5) / (len(m0) - 1))
            if c is None:
                continue
            q = [T[a, b], T[a + 1, b], T[a + 1, b + 1], T[a, b + 1]]
            poligon(L, q, c)
    # tepi luar dan ujung bawah ditarik sebagai garis supaya kain tipis tidak bolong
    for ds, tetap in ((T[0], 0.0), (T[-1], 1.0)):
        for b in range(len(ds) - 1):
            c = warna(tetap, (b + 0.5) / (len(ds) - 1))
            if c is not None:
                garis_px(L, ds[b], ds[b + 1], c)
    for a in range(len(k0) - 1):
        c = warna((a + 0.5) / (len(k0) - 1), 1.0)
        if c is not None:
            garis_px(L, T[a, -1], T[a + 1, -1], c)
