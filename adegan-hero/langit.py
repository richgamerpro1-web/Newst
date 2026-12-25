"""Langit, lautan awan, tebing, dan cincin cahaya: semuanya desain sendiri, digambar kode di kisi piksel 1x."""
import math

import numpy as np
from numba import njit, prange

BAYER = (np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]) + .5) / 16


def hx(*s):
    return np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in s], float)


def halus(x, a=0.0, b=1.0):
    x = np.clip((x - a) / (b - a), 0, 1)
    return x * x * (3 - 2 * x)


def tekstur(benih, n=256, oktaf=6, kasar=.54):
    """Derau fraktal yang ubinnya menyambung di keempat sisi, 0..1."""
    r, out, amp = np.random.default_rng(benih), np.zeros((n, n)), 1.0
    for k in range(oktaf):
        s = 4 << k
        g = r.random((s, s))
        p = np.arange(n) * s / n
        i, f = p.astype(int), p % 1
        f = f * f * (3 - 2 * f)
        a, b = g[i % s][:, i % s], g[i % s][:, (i + 1) % s]
        c, d = g[(i + 1) % s][:, i % s], g[(i + 1) % s][:, (i + 1) % s]
        out += amp * ((a * (1 - f) + b * f) * (1 - f[:, None]) + (c * (1 - f) + d * f) * f[:, None])
        amp *= kasar
    out -= out.min()
    return out / out.max()


@njit(parallel=True, fastmath=True, cache=True)
def ambil(T, u, v):
    n, out = T.shape[0], np.empty(u.shape)
    for y in prange(u.shape[0]):
        for x in range(u.shape[1]):
            a, b = u[y, x], v[y, x]
            i, j = math.floor(a), math.floor(b)
            f, g = a - i, b - j
            i0, i1, j0, j1 = i % n, (i + 1) % n, j % n, (j + 1) % n
            out[y, x] = (T[j0, i0] * (1 - f) + T[j0, i1] * f) * (1 - g) + (T[j1, i0] * (1 - f) + T[j1, i1] * f) * g
    return out


@njit(parallel=True, fastmath=True, cache=True)
def cincin(R, w, h):
    """R: baris (x, y, a, b, miring, kepala, panjang_ekor, tebal, terang). Hasil: inti emas dan tepi dingin."""
    inti, tepi = np.zeros((h, w)), np.zeros((h, w))
    for y in prange(h):
        for x in range(w):
            p = q = 0.0
            for k in range(R.shape[0]):
                cx, cy, a, b, m, kep, ekor, tb, tr = R[k]
                if tr <= .004 or a < .6:
                    continue
                dx, dy = x + .5 - cx, y + .5 - cy
                jauh = a + 9 * tb
                if dx * dx + dy * dy > jauh * jauh:
                    continue
                c, s = math.cos(m), math.sin(m)
                X, Y = (dx * c + dy * s) / a, (-dx * s + dy * c) / b
                r = math.sqrt(X * X + Y * Y) + 1e-9
                d = (r - 1) * r / math.sqrt((X / a) ** 2 + (Y / b) ** 2 + 1e-12)
                if abs(d) > 9 * tb:
                    continue
                g = ((kep - math.atan2(Y, X)) % 6.283185307) / 6.283185307      # 0 di kepala, 1 di ujung ekor
                t = tr * (max(0.0, 1 - g / ekor) ** 1.3 if ekor < 1 else 1 - .72 * g)
                p += t * math.exp(-(d / tb) ** 2)
                q += t * (.62 * math.exp(-((d - 1.9 * tb) / (1.7 * tb)) ** 2) + .20 * math.exp(-abs(d) / (3.2 * tb)))
            inti[y, x], tepi[y, x] = p, q
    return inti, tepi


class Langit:
    def __init__(s, warna, w, h, cakrawala, pijak, pusat, jari, lama, benih=0):
        s.c = warna
        s.w, s.h, s.hor, s.pijak, s.pusat, s.jari, s.lama = w, h, cakrawala, pijak, pusat, jari, lama
        s.Y, s.X = np.mgrid[0:h, 0:w].astype(float)
        s.B = np.tile(BAYER, (h // 4 + 1, w // 4 + 1))[:h, :w]
        s.T1, s.T2, s.T3 = tekstur(7 + 100 * benih), tekstur(21 + 100 * benih, oktaf=5), tekstur(33 + 100 * benih, oktaf=5)
        s.T1 += .47 - np.quantile(s.T1 * .62 + s.T2 * .38, .56)      # tutupan awan sama banyak untuk semua pola
        s.dx, s.dy = s.X - pusat[0], s.Y - pusat[1]
        s.r = np.hypot(s.dx, s.dy) + 1e-6
        s.mth = (w * (.80 - .035 * (benih * 3 % 5)), cakrawala - 3)
        s.dsun = np.hypot(s.X - s.mth[0], (s.Y - s.mth[1]) * 1.25)
        r = np.random.default_rng(5 + benih)
        n = int(w * cakrawala / 330)
        s.bintang = [(int(x), int(y), f, k) for x, y, f, k in zip(r.integers(0, w, n), r.integers(0, int(cakrawala * .85), n), r.random(n) * 6.28, r.random(n))]
        s._gunung(r)
        s._tebing(r)

    def pilih(s, ramp, v):
        """v 0..1 -> warna ramp, peralihannya memakai pola titik 4x4."""
        return ramp[np.clip(np.floor(np.clip(v, 0, 1) * (len(ramp) - 1) + s.B[:v.shape[0], :v.shape[1]]), 0, len(ramp) - 1).astype(int)]

    def _gunung(s, r):
        s.gunung = []
        for k, (t, kasar) in enumerate(((.10, 9), (.075, 6), (.05, 5))):
            x = np.arange(s.w)
            y = np.zeros(s.w)
            for f, a in ((1.1, 1), (2.7, .55), (6.1, .28), (14, .12)):
                p = r.random() * 9
                q = (x / s.w * f + p) % 1
                y += a * (1 - np.abs(q * 2 - 1))
            y = (y - y.min()) / np.ptp(y)
            s.gunung.append((s.hor + 5 + 7 * k - np.round(y ** 1.5 * s.h * t + r.random(s.w) * .8), s.hor + 5 + 7 * k))

    def _tebing(s, r):
        """Teras batu tempat ia berdiri: muka atas yang datar, bibir terang, lalu dinding yang gelap."""
        px, py = s.pijak
        x = np.arange(s.w)
        tepi = np.repeat(r.random(s.w // 5 + 2), 5)[:s.w]
        s.atas = np.full(s.w, py - 7.0) + (tepi > .8) - (tepi < .12)
        bibir = py + 17 + np.round(tepi * 3)
        T = tekstur(91, oktaf=6)[np.arange(s.h) % 256][:, x % 256]
        s.tebing = s.Y >= s.atas
        muka = s.Y < bibir
        retak = np.zeros((s.h, s.w), bool)
        for j, x0 in enumerate(range(-30, s.w + 60, 37)):       # sambungan lempeng batu, menjauh ke titik hilang
            for y in range(int(py - 7), int(py + 20)):
                xx = int(px + (x0 - px) * (1 + (y - py) * .013) + (j % 3))
                if 0 <= xx < s.w and y < s.h:
                    retak[y, xx] = True
        for y in (py - 3, py + 5):
            retak[int(y)] |= T[int(y)] > .36
        v = np.where(muka, .60 + .50 * (T - .5) + .10 * (s.Y - py) / 17, .40 + .95 * (T - .5) - .16 * halus(s.Y, py + 20, py + 90))
        v = np.where(retak & muka, v - .22, v)
        v = np.where(np.abs(s.Y - bibir) < 1, .92, v)
        v = np.where(np.abs(s.Y - s.atas) < 1, .66, v)
        s.batu, s.muka = v, muka & s.tebing

    def gambar(s, t, a):
        """a: keadaan langit pada frame t (lihat Adegan.langit)."""
        fr = t / s.lama
        # awan diputar pusaran lalu didorong gelombang hantaman
        bebas = halus(s.hor - s.Y, s.hor * .04, s.hor * .50)      # dekat cakrawala awan tidak ikut terpuntir
        put = a["pusar"] * bebas * np.exp(-(s.r / (s.jari * 1.55)) ** 2)
        c, q = np.cos(put), np.sin(put)
        dor = np.zeros_like(s.r)
        for umur, kuat in a["gelombang"]:
            dor += kuat * np.exp(-((s.r - 4 - umur * 5.2) / 13) ** 2) * math.exp(-umur / 13)
        k = 1 - dor * bebas / s.r
        x, y = s.pusat[0] + (s.dx * c - s.dy * q) * k, s.pusat[1] + (s.dx * q + s.dy * c) * k
        tg = np.clip((s.hor - y) / s.hor, 0, 1.6)
        u, v = (x - s.w * .5) / (.30 + tg) * .62, 78 * np.log(.10 + tg)
        d = .62 * ambil(s.T1, u + 256 * fr, v) + .38 * ambil(s.T2, u * 1.9 - 256 * fr, v * 1.9 + 40)
        e = .62 * ambil(s.T1, u + 256 * fr + 1.2, v - 3.4) + .38 * ambil(s.T2, u * 1.9 - 256 * fr + 2, v * 1.9 + 34)
        lubang = a["lubang"] * halus(-s.r, -s.jari * 2.0, -s.jari * .9)
        pekat = d - lubang * .55
        silau = np.exp(-s.dsun / (s.w * .30))
        # dasar langit
        out = s.pilih(s.c.langit, (s.Y / s.hor) ** 1.45 * .93 + .12 * silau + .10 * a["kilat"] - .16 * lubang)
        ada = pekat + (s.B - .5) * .05 > .47
        for bx, by, f, kk in s.bintang:
            if not ada[by, bx] and kk * (1 - by / s.hor) > .12:
                w = .45 + .55 * math.sin(f + 2 * math.pi * 3 * fr)
                out[by, bx] = out[by, bx] * (1 - w) + np.array((255, 236, 214)) * w
        cakram = np.hypot(s.X - s.mth[0], s.Y - s.mth[1])
        out[cakram < 12.5] = s.c.surya[0]
        out[(cakram >= 12.5) & (cakram < 14)] = s.c.surya[1]
        # awan: bagian bawahnya disinari matahari rendah, sisi dekat cincin disinari cincin
        inti, tepi = cincin(np.array(a["cincin"] or [[0.] * 9]), s.w, s.h)
        sinar = a["pijar"] * np.exp(-s.r / (s.jari * .62))
        terang = .20 + 2.6 * (d - e) + .50 * (1 - np.clip(tg, 0, 1)) ** 2 + .30 * silau - .55 * (pekat - .47) + .45 * np.clip(tepi, 0, 1) + .55 * sinar + .45 * a["kilat"]
        dingin = np.clip(1.5 * tepi + .8 * a["dingin"] * np.exp(-((s.r - s.jari) / (s.jari * .55)) ** 2) - .25 * silau, 0, 1) + (s.B - .5) * .5 > .5
        aw = np.where(dingin[..., None], s.pilih(s.c.awan_dingin, terang), s.pilih(s.c.awan, terang))
        out[ada] = aw[ada]
        s._cincin(out, inti, tepi, a)
        s._bawah(out, fr, a)
        return out

    def _cincin(s, out, inti, tepi, a):
        g = np.floor(np.clip(tepi, 0, 1.2) * 5 + s.B * .95)
        for n, (warna, al) in enumerate(zip(s.c.tepi, (.42, .55, .68, .80)), 1):
            m = g >= n if n == 4 else g == n
            out[m] = out[m] * (1 - al) + np.array(warna) * al
        g = np.floor(np.clip(inti, 0, 1.3) * 5 + s.B * .9)
        for n, (warna, al) in enumerate(zip(s.c.inti, (.55, .85, 1, 1, 1)), 1):
            m = g >= n if n == 5 else g == n
            out[m] = out[m] * (1 - al) + np.array(warna) * al
        if a["bintik"] > .02:                 # kilau empat sudut di pusat
            L = a["bintik"] * s.jari * .9
            ax, ay = np.abs(s.dx), np.abs(s.dy)
            kil = np.maximum(np.exp(-ay / 1.1) * np.clip(1 - ax / L, 0, 1), np.exp(-ax / 1.1) * np.clip(1 - ay / L, 0, 1)) + np.exp(-(s.r / (2 + L * .10)) ** 2)
            lv = np.floor(np.clip(kil, 0, 1) * 4 + s.B * .9).astype(int)
            for n, warna in enumerate(s.c.inti[1:], 1):
                out[lv == n if n < 4 else lv >= 4] = warna

    def _bawah(s, out, fr, a):
        for k, (y, dasar) in enumerate(s.gunung):
            m = (s.Y >= y) & (s.Y <= dasar + 8)
            out[m] = s.c.gunung[k]
            rim = np.abs(s.Y - y) < .6
            out[rim & (s.B < .45) & (s.dsun < s.w * .45)] = s.c.tepi_gunung
            # lautan awan di depan tiap gunung
            jauh = np.clip((s.Y - dasar + 6) / (s.h - s.hor), 0, 1)
            u = (s.X - s.w * .5) / (.35 + 2.2 * jauh) * .9
            v = 60 * np.log(.08 + jauh) + 70 * k
            d = ambil(s.T3, u + 256 * fr, v)
            e = ambil(s.T3, u + 256 * fr, v - 5)
            m = (s.Y > dasar - 8 + 10 * d) & (d + 3.2 * jauh > .42)
            hangat = np.exp(-np.abs(s.X - s.mth[0]) / (s.w * .35))
            nilai = .30 + 2.0 * (d - e) + .34 * hangat * (1 - jauh) - .5 * jauh + .22 * a["kilat"] + .16 * a["pijar"] * np.exp(-np.abs(s.dx) / s.jari)
            out[m] = s.pilih(s.c.laut, nilai)[m]
        # tebing, dengan cahaya cincin api di sekitar kaki dan cahaya ledakan
        v = s.batu.copy()
        px, py = s.pijak
        lampu = np.zeros_like(v)
        for lx, kuat, lebar in a["lampu"]:
            lampu += kuat * np.exp(-(((s.X - px - lx) / lebar) ** 2 + ((s.Y - py - 3) / (lebar * .30)) ** 2))
        v = v + s.muka * lampu * .30 + .10 * a["kilat"]
        w = s.pilih(s.c.batu, v)
        n = np.floor(np.clip(lampu, 0, 1.2) * 4 * s.muka * (.6 + .8 * s.batu) + s.B * .9)
        for j, (warna, al) in enumerate(zip(s.c.lampu, (.30, .42, .52, .62)), 1):
            m = n >= j if j == 4 else n == j
            w[m] = w[m] * (1 - al) + np.array(warna) * al
        out[s.tebing] = w[s.tebing]
