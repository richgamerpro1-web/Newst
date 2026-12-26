"""Alat gambar untuk adegan sinema: awan, siluet, cincin cahaya, pilar, percik, palet, dan dither.

Semuanya digambar dengan rumus di atas kisi piksel; tidak ada gambar luar yang dibaca.
Koordinat: u 0..2 mendatar, v 0..1 ke bawah (jadi satu satuan = tinggi layar), i = nomor gambar 24/detik."""
import math
import numpy as np
from scipy.ndimage import map_coordinates, distance_transform_edt
from scipy.interpolate import PchipInterpolator

_R = np.random.default_rng(20)
_T = [_R.random((256, 256)).astype(np.float32) for _ in range(16)]


class Kisi:
    """kanvas LxT piksel; U,V = titik tengah tiap piksel"""
    def __init__(s, T):
        s.T, s.L = T, 2 * T
        s.V, s.U = np.mgrid[0:s.T, 0:s.L].astype(np.float32)
        s.U = (s.U + .5) / T; s.V = (s.V + .5) / T
        s.px = 1.0 / T


# ------------------------------------------------------------------ derau
_GX = [np.cos(t * 2 * np.pi) for t in _T]; _GY = [np.sin(t * 2 * np.pi) for t in _T]


def vn(x, y, k):
    """derau gradien 0..1 (tidak berkotak-kotak)"""
    k %= 16; xi = np.floor(x).astype(int); yi = np.floor(y).astype(int); fx = x - xi; fy = y - yi; X0, X1, Y0, Y1 = xi & 255, (xi + 1) & 255, yi & 255, (yi + 1) & 255; gx, gy = _GX[k], _GY[k]
    a = gx[Y0, X0] * fx + gy[Y0, X0] * fy; b = gx[Y0, X1] * (fx - 1) + gy[Y0, X1] * fy; c = gx[Y1, X0] * fx + gy[Y1, X0] * (fy - 1); d = gx[Y1, X1] * (fx - 1) + gy[Y1, X1] * (fy - 1)
    u = fx * fx * fx * (fx * (fx * 6 - 15) + 10); v = fy * fy * fy * (fy * (fy * 6 - 15) + 10); return .5 + .95 * ((a + (b - a) * u) * (1 - v) + (c + (d - c) * u) * v)


def kol(x, y, k, o=3, g=.5):
    """gumpalan bulat seperti kembang kol: kubah di tiap sel, bertingkat"""
    s = 0; w = 1; n = 0
    for j in range(o):
        xi = np.floor(x).astype(int); yi = np.floor(y).astype(int); A, B = _T[(k + j) % 16], _T[(k + j + 5) % 16]; m = np.full(np.shape(x), 9., np.float32)
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                p, q = (xi + dx) & 255, (yi + dy) & 255; m = np.minimum(m, (xi + dx + A[q, p] - x) ** 2 + (yi + dy + B[q, p] - y) ** 2)
        s = s + w * np.sqrt(np.clip(1 - m, 0, 1)); n += w; w *= g; x = x * 2.13 + 7.7; y = y * 2.13 + 3.9
    return s / n


def fbm(x, y, k, o=4, g=.5):
    s = 0; w = 1; n = 0
    for j in range(o):
        s = s + w * vn(x, y, k + j); n += w; w *= g; x = x * 2.03 + 17.1; y = y * 2.03 + 9.7
    return s / n


def gulung(x, y, k, o=4, g=.52):
    """awan bergumpal: tonjolan bulat dengan lekuk tajam"""
    s = 0; w = 1; n = 0
    for j in range(o):
        s = s + w * np.abs(2 * vn(x, y, k + j) - 1); n += w; w *= g; x = x * 2.07 + 5.3; y = y * 2.07 + 3.1
    return .24 + .86 * s / n


def smooth(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)


def ease(u): u = max(0., min(1., u)); return u * u * (3 - 2 * u)


def kunci(K, i):
    """K = [(gambar, nilai...), ...] -> nilai pada gambar i, mulus dan tidak melewati kuncinya"""
    a = np.asarray(K, float); x = a[:, 0]; i = min(max(i, x[0]), x[-1])
    if len(x) == 1: return a[0, 1:]
    return PchipInterpolator(x, a[:, 1:], axis=0)(i)


# ------------------------------------------------------------------ warna
def hx(h): return np.array([int(h[j:j + 2], 16) for j in (0, 2, 4)], np.float32) / 255


class Naskah:
    """naskah warna: 12x6 warna rata-rata per saat kunci, dihaluskan jadi gradasi suasana"""
    def __init__(s, data): s.d = {n: ([k[0] for k in v], np.array([[[hx(c) for c in r] for r in k[1]] for k in v])) for n, v in data.items()}
    def __call__(s, K, n, i, pekat=1.32):
        t, a = s.d[n]; i = min(max(i, t[0]), t[-1]); j = min(np.searchsorted(t, i, 'right') - 1, len(t) - 2); f = (i - t[j]) / (t[j + 1] - t[j])
        g = a[j] * (1 - f) + a[j + 1] * f; P = (K.V * 6 - .5, K.U / 2 * 12 - .5)
        o = np.dstack([map_coordinates(g[..., z], P, order=3, mode='nearest') for z in range(3)]).astype(np.float32); y = (o * np.array([.3, .59, .11], np.float32)).sum(-1, keepdims=True)
        return np.clip(y + (o - y) * pekat, 0, 1)          # merata-ratakan warna membuatnya kusam; kepekatannya dikembalikan


class Cahaya:
    """lapisan cahaya: g = pendar yang ditambahkan (screen), c/a = garis inti yang menutup latar supaya warnanya tetap pekat"""
    def __init__(s, K): s.g = np.zeros((K.T, K.L, 3), np.float32); s.c = np.zeros((K.T, K.L, 3), np.float32); s.a = np.zeros((K.T, K.L), np.float32)
    def __iadd__(s, x): s.g += x; return s
    def tutup(s, warna, a): a = np.clip(a, 0, 1).astype(np.float32); s.c = s.c * (1 - a[..., None]) + warna * a[..., None]; s.a = s.a * (1 - a) + a


def layar(b, l):
    """tambah cahaya tanpa gosong (screen)"""
    if isinstance(l, Cahaya): return (1 - (1 - np.clip(b, 0, 1)) * (1 - np.clip(l.g, 0, 1))) * (1 - l.a[..., None]) + l.c
    return 1 - (1 - np.clip(b, 0, 1)) * (1 - np.clip(l, 0, 1))


def campur(a, b, m): m = m[..., None] if np.ndim(m) == 2 else m; return a * (1 - m) + b * m


# ------------------------------------------------------------------ siluet
def garis(K, P, kasar=0., k=3, f=20., geser=0.):
    """garis tanah: titik (u,v) disambung, tepinya bergerigi"""
    P = np.asarray(P, float); y = np.interp(K.U[0], P[:, 0], P[:, 1])
    if kasar: y = y + kasar * (fbm(K.U[0] * f + geser * f, K.U[0] * 0 + .5, k, 4, .6) - .5) * 2
    return y


def gunung(K, gx, gy, lereng, k, geser=0., amp=.075, f=5.5):
    """garis punggung gunung: puncak di (gx, gy), dua lereng tak sama, bergerigi"""
    x = K.U[0] - gx; y = gy + np.where(x < 0, -x * lereng[0], x * lereng[1]) ** .92; r = 0; w = 1.
    for j in range(4): r = r + w * (1 - np.abs(2 * vn((x + geser) * f * 2 ** j + 11.3 * j + 50, x * 0 + .3 + j, k + j) - 1) - .5); w *= .52
    return y - r * amp * (.35 + np.clip(np.abs(x) * 2.2, 0, 1))


def cemara(K, daftar):
    """pohon cemara: (u, v pangkal, tinggi, lebar)"""
    m = np.zeros(K.U.shape, bool)
    for q, (u, v, t, w) in enumerate(daftar):
        d = (K.V - (v - t)) / t; tepi = w * d * (.65 + .35 * np.abs(((d * 6.5 + q * .37) % 1) * 2 - 1)); m |= (d > 0) & (d < 1.15) & (np.abs(K.U - u) < np.maximum(tepi, K.px * .5))
    return m


# ------------------------------------------------------------------ cahaya
EMAS, API, BARA = np.array([1., .86, .52]), np.array([1., .55, .2]), np.array([.95, .33, .12])
BIRU, SIAN, TOSKA, PUCAT = np.array([.16, .42, .95]), np.array([.35, .82, 1.]), np.array([.35, .85, .8]), np.array([1., .93, .86])


def cincin(K, L, cx, cy, a, b, rot, p=1., panas=EMAS, dingin=SIAN, fase=0., lebar=1., pijar=.02, utas=1, jarak=.035, isi=0., warnaisi=BIRU, celah=.25, putih=.55):
    """cincin cahaya miring: garis inti utuh setipis piksel + pendar. panas di sisi fase, dingin di seberangnya"""
    if p <= .004 or a < K.px or b < K.px * .3: return L
    c, s = math.cos(math.radians(rot)), math.sin(math.radians(rot)); dx, dy = K.U - cx, K.V - cy; x = (dx * c + dy * s) / a; y = (-dx * s + dy * c) / b
    r = np.hypot(x, y) + 1e-6; g = np.hypot(x / a, y / b) / r + 1e-6; th = np.arctan2(y, x); m = .5 + .5 * np.cos(th - math.radians(fase)); w = celah + (1 - celah) * m ** 1.3
    warna = dingin * (1 - m[..., None]) + panas * m[..., None]
    for j in range(utas):
        q = 1 - j * jarak * (1 + .35 * math.sin(j * 2.3 + rot)); d = np.abs(r - q) / g; inti = np.clip(.5 + lebar * .5 - d * K.T, 0, 1); f = p * (1 if j == 0 else .5 / j)
        L.tutup(campur(warna, PUCAT, smooth(m, .82, 1.) * putih), inti * np.clip(w * f * 1.1, 0, 1))
        if j == 0: L += warna * (np.exp(-d / pijar) * w * p * .55)[..., None]
    if isi: L += warnaisi * (smooth(1.02 - r, 0, .25) * isi * p * np.clip(3.4 * (fbm(x * 1.6 + fase * .01, y * 2.6 + r * 1.5, 6, 4) - .34), .1, 2.2))[..., None]
    return L


def jejak(K, L, F, i, n=6, sela=1.5, luruh=.72, p=1., **k):
    """cincin bergerak yang meninggalkan lembar cahaya: F(i) -> (cx,cy,a,b,rot,kuat)"""
    for j in range(n, -1, -1):
        c = F(i - j * sela); e = dict(k)
        if j: e['utas'] = 1; e['lebar'] = k.get('ekorlebar', -.4); e['pijar'] = k.get('pijar', .02) * (1.1 + .12 * j); e['panas'] = e.get('ekorpanas', e.get('panas', EMAS)); e['dingin'] = e.get('dingin', SIAN)
        e.pop('ekorpanas', None); e.pop('ekorlebar', None); e['isi'] = k.get('isi', 0) if not j else 0
        cincin(K, L, *c[:5], p=p * c[5] * (1 if not j else .30 * luruh ** j), **e)
    return L


def goresan(K, P):
    """garis lengkung lewat titik P -> (jarak dalam piksel, posisi 0..1 di sepanjang garis)"""
    P = np.asarray(P, float); n = len(P); s = np.linspace(0, n - 1, 260)
    pts = np.stack([PchipInterpolator(np.arange(n), P[:, z])(s) if n > 2 else np.interp(s, np.arange(n), P[:, z]) for z in (0, 1)], 1) * K.T
    pad = 24; M = np.ones((K.T + 2 * pad, K.L + 2 * pad), bool); R = np.zeros(M.shape, np.float32)
    for (x0, y0), (x1, y1), t in zip(pts, pts[1:], s):
        m = int(max(abs(x1 - x0), abs(y1 - y0))) + 1
        for q in range(m):
            X = int(x0 + (x1 - x0) * q / m) + pad; Y = int(y0 + (y1 - y0) * q / m) + pad
            if 0 <= X < M.shape[1] and 0 <= Y < M.shape[0]: M[Y, X] = False; R[Y, X] = t / (n - 1)
    if M.all(): return np.full(K.U.shape, 1e3, np.float32), np.zeros(K.U.shape, np.float32)
    d, (iy, ix) = distance_transform_edt(M, return_indices=True); c = (slice(pad, pad + K.T), slice(pad, pad + K.L)); return d[c].astype(np.float32), R[iy, ix][c]


def pita(K, L, P, tebal=(.01, .01), inti=PUCAT, tepi=SIAN, p=1., pijar=.03, bergerigi=0., k=5, i=0, pudar=(0, 0)):
    """aliran cahaya: tebal di pangkal dan ujung, inti pucat, pendar di tepinya"""
    d, t = goresan(K, P); d = d / K.T; w = tebal[0] + (tebal[1] - tebal[0]) * t
    if bergerigi: w = w * (1 + bergerigi * (fbm(K.U * 26 - i * .1, K.V * 26 + i * .06, k, 3) - .5) * 2)
    a = np.ones_like(t)
    if pudar[0]: a = a * smooth(t, 0, pudar[0])
    if pudar[1]: a = a * smooth(1 - t, 0, pudar[1])
    c = np.clip((np.maximum(w, K.px * .55) - d) * K.T + .5, 0, 1); L.tutup(inti, c * np.clip(p * a, 0, 1) * .92); L += tepi * (np.exp(-np.maximum(d - w * .6, 0) / pijar) * .55 * p * a)[..., None]; return L


def goris(K, L, x0, y0, x1, y1, warna, p=1.):
    """garis percik satu piksel, ujungnya paling terang"""
    n = int(max(abs(x1 - x0), abs(y1 - y0)) * K.T) + 1
    for q in range(n + 1):
        t = q / max(1, n); X = int((x0 + (x1 - x0) * t) * K.T); Y = int((y0 + (y1 - y0) * t) * K.T)
        if 0 <= X < K.L and 0 <= Y < K.T: al = min(1, p * (.25 + .75 * t)); L.c[Y, X] = L.c[Y, X] * (1 - al) + warna * al; L.a[Y, X] = L.a[Y, X] * (1 - al) + al
    return L


def tirai(K, u, v0, v1, w, k, i, miring=0., f=60.):
    """tirai cahaya tegak yang bergerak halus"""
    x = K.U - u - miring * (K.V - v0); s = np.exp(-(x / w) ** 2) * smooth(K.V, v0 - .05, v0 + .02) * smooth(v1 - K.V, 0, (v1 - v0) * .6 + .02); return s * (.35 + .9 * fbm(x * f, K.V * 2 - i * .05, k, 2))


# ------------------------------------------------------------------ palet
BAYER = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]) / 16 - .47


class Palet:
    """palet terbatas; tabel 48^3 supaya cepat"""
    N = 48
    def __init__(s, warna):
        s.w = np.asarray(warna, np.float32); g = (np.arange(s.N) + .5) / s.N * 255; R, G, B = np.meshgrid(g, g, g, indexing='ij'); q = np.stack([R, G, B], -1).reshape(-1, 3); s.t = np.empty(len(q), np.uint8)
        for a in range(0, len(q), 8192):
            z = q[a:a + 8192, None] - s.w[None]; m = (q[a:a + 8192, None, 0] + s.w[None, :, 0]) / 2; s.t[a:a + 8192] = ((2 + m / 256) * z[..., 0] ** 2 + 4 * z[..., 1] ** 2 + (3 - m / 256) * z[..., 2] ** 2).argmin(1)
    def __call__(s, im, dither=16.):
        """im 0..1 -> gambar berpalet; dither teratur 4x4"""
        h, w = im.shape[:2]; b = np.tile(BAYER, (h // 4 + 1, w // 4 + 1))[:h, :w, None]; q = np.clip(im * 255 + b * dither, 0, 255); j = np.minimum((q / 255 * s.N).astype(int), s.N - 1); x = s.t[j[..., 0] * s.N * s.N + j[..., 1] * s.N + j[..., 2]]
        return s.w[x].astype(np.uint8)
