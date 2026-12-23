"""Mesin gambar jalan: melukis kaki, tangan, kain, dan rambut per piksel dari warna sprite asli.

Bukan potong-putar: setiap frame, anggota badan dilukis ulang di sepanjang tulangnya pada resolusi 8x, lalu tiap
piksel akhir mengambil warna terbanyak di dalamnya. Garis tepi 1 px dibuat setelah itu, sama seperti gaya aset.
"""
import math

import numpy as np
from PIL import Image

SEL = 80          # ukuran sel spritesheet hero
TANAH = 72        # garis tanah (baris pertama di bawah telapak), sama dengan atlas lama
N = 12            # frame per siklus jalan (2 langkah)
S = 8             # sampel per sisi piksel saat melukis


# ---------------------------------------------------------------- dasar lapisan
def kosong(w=SEL, h=SEL):
    return np.zeros((h, w, 4), np.uint8)


def rgb(hexa):
    hexa = hexa.lstrip('#')
    return (int(hexa[0:2], 16), int(hexa[2:4], 16), int(hexa[4:6], 16))


class Palet(dict):
    """Huruf -> warna RGB, dibaca dari 'a=#060819 b=#2d3541 ...'."""

    def __init__(self, teks):
        super().__init__()
        for bagian in teks.split():
            k, v = bagian.split('=')
            self[k] = rgb(v.split(':')[0])


def peta(teks, pal, kosongan='. '):
    """Peta huruf (satu baris teks = satu baris piksel) -> RGBA."""
    baris = [b for b in teks.strip('\n').split('\n')]
    w = max(len(b) for b in baris)
    out = np.zeros((len(baris), w, 4), np.uint8)
    for y, b in enumerate(baris):
        for x, ch in enumerate(b):
            if ch not in kosongan:
                out[y, x, :3] = pal[ch]
                out[y, x, 3] = 255
    return out


def tempel(dst, src, x, y):
    """Tempel lapisan kecil src ke dst di (x, y); piksel bening dilewati."""
    x, y = int(round(x)), int(round(y))
    h, w = src.shape[:2]
    H, W = dst.shape[:2]
    x0, y0 = max(0, x), max(0, y)
    x1, y1 = min(W, x + w), min(H, y + h)
    if x0 >= x1 or y0 >= y1:
        return dst
    s = src[y0 - y:y1 - y, x0 - x:x1 - x]
    m = s[..., 3] > 0
    dst[y0:y1, x0:x1][m] = s[m]
    return dst


def tumpuk(*lapisan):
    out = kosong(lapisan[0].shape[1], lapisan[0].shape[0])
    for l in lapisan:
        tempel(out, l, 0, 0)
    return out


def lebar4(m):
    o = m.copy()
    o[1:] |= m[:-1]
    o[:-1] |= m[1:]
    o[:, 1:] |= m[:, :-1]
    o[:, :-1] |= m[:, 1:]
    return o


def garis_tepi(lap, warna, lewati=None):
    """Garis tepi 1 px di luar bentuk (4 tetangga, sudut tidak diisi) seperti di aset. lewati = mask tanpa garis."""
    m = lap[..., 3] > 0
    cincin = lebar4(m) & ~m
    if lewati is not None:
        cincin &= ~lewati
    out = lap.copy()
    out[cincin, :3] = warna
    out[cincin, 3] = 255
    return out


def geser(lap, dx, dy):
    out = np.zeros_like(lap)
    return tempel(out, lap, dx, dy)


def cermin(lap):
    return lap[:, ::-1].copy()


# ---------------------------------------------------------------- pelukis pita (kaki, tangan, kain, rambut)
def _mayoritas(px, py, col, w, h, nwarna, ambang=0.5):
    kunci = (py * w + px) * nwarna + col
    hit = np.bincount(kunci, minlength=w * h * nwarna).reshape(h, w, nwarna)
    tutup = hit.sum(2)
    return hit.argmax(2), tutup >= ambang * S * S


def pita(titik, baris, wb, wf, tex, pal, ujung0=0.0, ujung1=0.0, ambang=0.5, w=SEL, h=SEL, bulat0=False):
    """Lukis pita bertekstur mengikuti garis tengah.

    titik : (M,2) garis tengah; baris : (M,) koordinat baris tekstur; wb/wf : lebar ke belakang/depan per baris tekstur.
    tex   : daftar string, tiap string = warna dari sisi belakang ke sisi depan pada baris itu.
    """
    titik = np.asarray(titik, float)
    baris = np.asarray(baris, float)
    nb = len(tex)
    huruf = sorted(set(''.join(tex)))
    idx = {c: i for i, c in enumerate(huruf)}
    kolmax = max(len(t) for t in tex)
    T = np.zeros((nb, kolmax), int)
    L = np.array([len(t) for t in tex])
    for i, t in enumerate(tex):
        for j, c in enumerate(t):
            T[i, j] = idx[c]
    wb = np.asarray(wb, float)
    wf = np.asarray(wf, float)
    ax = np.arange(len(wb)) + 0.5
    Wb = np.interp(baris, ax, wb)
    Wf = np.interp(baris, ax, wf)
    t = np.gradient(titik, axis=0)
    t /= np.maximum(np.hypot(t[:, 0], t[:, 1]), 1e-6)[:, None]
    n = np.stack([t[:, 1], -t[:, 0]], 1)          # sisi depan (+) = kanan saat tulang menunjuk ke bawah
    m = max(Wb.max(), Wf.max()) + 1.5
    x0 = max(0, int(math.floor(titik[:, 0].min() - m)))
    x1 = min(w, int(math.ceil(titik[:, 0].max() + m)))
    y0 = max(0, int(math.floor(titik[:, 1].min() - m)))
    y1 = min(h, int(math.ceil(titik[:, 1].max() + m)))
    out = kosong(w, h)
    if x0 >= x1 or y0 >= y1:
        return out
    xs = x0 + (np.arange((x1 - x0) * S) + 0.5) / S
    ys = y0 + (np.arange((y1 - y0) * S) + 0.5) / S
    X, Y = np.meshgrid(xs, ys)
    P = np.stack([X.ravel(), Y.ravel()], 1)
    d2 = ((P[:, None, :] - titik[None]) ** 2).sum(2)
    k = d2.argmin(1)
    d = P - titik[k]
    v = (d * n[k]).sum(1)
    e = (d * t[k]).sum(1)
    jar = np.sqrt(d2[np.arange(len(P)), k])
    sisi = np.where(v >= 0, 1.0, -1.0)
    # di sisi luar tekukan, jarak ke sendi dipakai supaya lutut/siku membulat
    vv = np.where((k > 0) & (k < len(titik) - 1), sisi * jar, v)
    ok = (vv >= -Wb[k]) & (vv <= Wf[k])
    aw = k == 0
    ak = k == len(titik) - 1
    if bulat0:
        ok &= ~aw | (jar <= np.where(v >= 0, Wf[0], Wb[0]))
    else:
        ok &= ~aw | (e >= -ujung0)
    ok &= ~ak | (e <= ujung1)
    P, k, vv = P[ok], k[ok], vv[ok]
    if len(P) == 0:
        return out
    r = np.clip(baris[k].astype(int), 0, nb - 1)
    lebar = np.maximum(Wb[k] + Wf[k], 1e-6)
    c = np.clip(((vv + Wb[k]) / lebar * L[r]).astype(int), 0, L[r] - 1)
    warna = T[r, c]
    idxw, isi = _mayoritas(P[:, 0].astype(int), P[:, 1].astype(int), warna, w, h, len(huruf), ambang)
    tabel = np.array([pal[c] for c in huruf], np.uint8)
    out[isi, :3] = tabel[idxw[isi]]
    out[isi, 3] = 255
    return out


def lengkung(sendi, baris_sendi, bulat=1.6, n=26):
    """Garis tengah lewat sendi-sendi dengan sudut dibulatkan (Bezier kuadrat). -> (titik, baris)."""
    J = [np.asarray(j, float) for j in sendi]
    B = list(baris_sendi)
    pts, rows = [J[0]], [B[0]]
    for i in range(1, len(J) - 1):
        a, b, c = J[i - 1], J[i], J[i + 1]
        la, lc = np.linalg.norm(b - a), np.linalg.norm(c - b)
        ra, rc = min(bulat, la * 0.45), min(bulat, lc * 0.45)
        p0 = b + (a - b) / max(la, 1e-6) * ra
        p2 = b + (c - b) / max(lc, 1e-6) * rc
        b0 = B[i] - (B[i] - B[i - 1]) * ra / max(la, 1e-6)
        b2 = B[i] + (B[i + 1] - B[i]) * rc / max(lc, 1e-6)
        for u in np.linspace(0, 1, 9):
            pts.append((1 - u) ** 2 * p0 + 2 * u * (1 - u) * b + u ** 2 * p2)
            rows.append((1 - u) * b0 + u * b2)
    pts.append(J[-1])
    rows.append(B[-1])
    pts, rows = np.array(pts), np.array(rows, float)
    # titik dirapatkan merata
    seg = np.hypot(*np.diff(pts, axis=0).T)
    s = np.concatenate([[0], np.cumsum(seg)])
    m = max(n, int(s[-1] * 3))
    u = np.linspace(0, s[-1], m)
    return np.stack([np.interp(u, s, pts[:, 0]), np.interp(u, s, pts[:, 1])], 1), np.interp(u, s, rows)


# ---------------------------------------------------------------- bitmap kecil yang diputar halus (telapak, tameng, pedang)
def _epx(a):
    """Scale2x pada kunci warna, supaya tepi miring tetap mulus saat diputar."""
    h, w = a.shape
    p = np.pad(a, 1, mode='edge')
    P = p[1:-1, 1:-1]
    A, B, C, D = p[:-2, 1:-1], p[1:-1, 2:], p[1:-1, :-2], p[2:, 1:-1]
    e0 = np.where((C == A) & (C != D) & (A != B), A, P)
    e1 = np.where((A == B) & (A != C) & (B != D), B, P)
    e2 = np.where((D == C) & (D != B) & (C != A), C, P)
    e3 = np.where((B == D) & (B != A) & (D != C), D, P)
    out = np.empty((h * 2, w * 2), a.dtype)
    out[0::2, 0::2], out[0::2, 1::2], out[1::2, 0::2], out[1::2, 1::2] = e0, e1, e2, e3
    return out


def putar(src, poros, sudut, pos, skala=(1.0, 1.0), ambang=0.5, w=SEL, h=SEL):
    """Lukis bitmap kecil src dengan titik poros-nya jatuh di pos, diputar sudut derajat (searah jarum jam)."""
    if abs(sudut) < 0.01 and skala == (1.0, 1.0) and abs(pos[0] - poros[0] - round(pos[0] - poros[0])) < 1e-6 \
            and abs(pos[1] - poros[1] - round(pos[1] - poros[1])) < 1e-6:
        return tempel(kosong(w, h), src, pos[0] - poros[0], pos[1] - poros[1])
    kunci = np.where(src[..., 3] > 0, (src[..., 0].astype(int) << 16) | (src[..., 1].astype(int) << 8) | src[..., 2], -1)
    kunci = np.pad(kunci, 1, constant_values=-1)
    besar = _epx(_epx(_epx(kunci)))
    warna, balik = np.unique(besar, return_inverse=True)
    balik = balik.reshape(besar.shape)
    a = math.radians(sudut)
    ca, sa = math.cos(a), math.sin(a)
    sh, sw = src.shape[:2]
    sud = [((x - poros[0]) * skala[0], (y - poros[1]) * skala[1]) for x in (0, sw) for y in (0, sh)]
    sud = [(pos[0] + x * ca - y * sa, pos[1] + x * sa + y * ca) for x, y in sud]
    x0 = max(0, int(math.floor(min(p[0] for p in sud))) - 1)
    x1 = min(w, int(math.ceil(max(p[0] for p in sud))) + 1)
    y0 = max(0, int(math.floor(min(p[1] for p in sud))) - 1)
    y1 = min(h, int(math.ceil(max(p[1] for p in sud))) + 1)
    out = kosong(w, h)
    if x0 >= x1 or y0 >= y1:
        return out
    xs = x0 + (np.arange((x1 - x0) * S) + 0.5) / S
    ys = y0 + (np.arange((y1 - y0) * S) + 0.5) / S
    X, Y = np.meshgrid(xs, ys)
    dx, dy = X.ravel() - pos[0], Y.ravel() - pos[1]
    u = (dx * ca + dy * sa) / skala[0] + poros[0] + 1
    v = (-dx * sa + dy * ca) / skala[1] + poros[1] + 1
    ui, vi = np.floor(u * 8).astype(int), np.floor(v * 8).astype(int)
    ok = (ui >= 0) & (vi >= 0) & (ui < besar.shape[1]) & (vi < besar.shape[0])
    k = np.full(len(ui), 0)
    k[ok] = balik[vi[ok], ui[ok]]
    isi = ok & (warna[k] >= 0)
    if not isi.any():
        return out
    idxw, tutup = _mayoritas(X.ravel()[isi].astype(int), Y.ravel()[isi].astype(int), k[isi], w, h, len(warna), ambang)
    rgbs = np.stack([(warna >> 16) & 255, (warna >> 8) & 255, warna & 255], 1).astype(np.uint8)
    out[tutup, :3] = rgbs[idxw[tutup]]
    out[tutup, 3] = 255
    return out


# ---------------------------------------------------------------- gerak jalan
def rot(x, y, derajat):
    """Putar vektor searah jarum jam di layar (y ke bawah)."""
    a = math.radians(derajat)
    return x * math.cos(a) - y * math.sin(a), x * math.sin(a) + y * math.cos(a)


def ik(pinggul, kaki, l1, l2, arah=1):
    """Dua tulang: posisi lutut, selalu menekuk ke depan (arah=1 menghadap kanan)."""
    dx, dy = kaki[0] - pinggul[0], kaki[1] - pinggul[1]
    d = math.hypot(dx, dy)
    maks = (l1 + l2) * 0.999
    if d > maks:
        # kaki tidak pernah ditarik: tulang sedikit memanjang (< 1 px) supaya telapak tetap menapak
        l1, l2 = l1 * d / maks, l2 * d / maks
    d = max(d, abs(l1 - l2) + 1e-3)
    c = max(-1.0, min(1.0, (l1 * l1 + d * d - l2 * l2) / (2 * l1 * d)))
    sn = math.sqrt(max(0.0, 1 - c * c))
    ux, uy = dx / d, dy / d
    px, py = uy, -ux          # tegak lurus ke depan (kanan) saat kaki menunjuk ke bawah
    if arah < 0:
        px, py = -px, -py
    return pinggul[0] + l1 * (ux * c + px * sn), pinggul[1] + l1 * (uy * c + py * sn)


# Turun-naik badan per langkah (6 frame), dalam piksel ke bawah: kontak, turun, turun, lewat, naik, naik.
BOB = [1, 2, 2, 1, 0, 0]


def jejak(k, v=2.0, tumit=2.0, bola=2.6, tinggi=3.0, angkat=5.0, strike=16, off=(10, 28, 52)):
    """Satu telapak pada fase k (0 = tumit menyentuh tanah). -> (x_pergelangan, y_pergelangan relatif tanah, sudut).

    Frame 0-6 menapak: telapak mundur tepat v px per frame, jadi tidak meluncur saat sprite maju v px per frame.
    tumit/bola = jarak pergelangan ke tumit/bola kaki; tinggi = tinggi pergelangan dari tanah. sudut + = ujung kaki turun.
    """
    k = k % N
    xf = v * (3 - k)
    if k == 0:                                    # tumit mendarat, ujung kaki masih naik
        dx, dy = rot(tumit, -tinggi, -strike)
        return xf - tumit + dx, dy, -strike
    if k <= 4:
        return xf, -tinggi, 0.0
    if k <= 7:                                    # tumit terangkat, bola kaki masih menapak
        a = off[k - 5]
        dx, dy = rot(-bola, -tinggi, a)
        return xf + bola + dx, dy, a
    u = {8: (-1.75, 1.00, 50), 9: (0.35, 0.92, 28), 10: (2.30, 0.52, 4), 11: (3.20, 0.18, -13)}[k]
    return v * u[0], -tinggi - angkat * u[1], u[2]


def ayun(k, amp=28.0, tengah=-3.0, siku=(14.0, 34.0), telat=0.9):
    """Ayunan tangan (bandul) pada fase kaki sisi yang sama: kaki depan -> tangan belakang. -> (sudut lengan, tekuk siku)."""
    a = 2 * math.pi * k / N
    atas = tengah - amp * math.cos(a)
    lipat = siku[0] + (siku[1] - siku[0]) * (0.5 - 0.5 * math.cos(a - 2 * math.pi * telat / N))
    return atas, lipat


def lengan(bahu, atas, lipat, l1, l2):
    a, b = math.radians(atas), math.radians(atas + lipat)
    siku = (bahu[0] + l1 * math.sin(a), bahu[1] + l1 * math.cos(a))
    return siku, (siku[0] + l2 * math.sin(b), siku[1] + l2 * math.cos(b))


# ---------------------------------------------------------------- fisika kain & rambut (Verlet)
def simulasi_rantai(jangkar, panjang, massa_angin=0.30, gravitasi=0.32, angin=-2.0, redam=0.90, kaku=0.12, riak=0.0,
                    fase_riak=0.9, sudut_awal=-35.0, putaran=10, sub=4, arah_diam=None):
    """Rantai titik yang digantung di jangkar(f) (posisi pundak/kepala tiap frame) sampai geraknya berulang.

    angin = kecepatan udara relatif terhadap badan (negatif = tertiup ke belakang saat jalan ke kanan).
    kaku  = tarikan ke arah diam (kain tebal/rambut), riak = gelombang yang merambat ke ujung.
    Hasil: daftar N rangkaian titik (len(panjang)+1, 2).
    """
    n = len(panjang) + 1
    x0, y0 = jangkar(0)
    a = math.radians(sudut_awal)
    P = np.zeros((n, 2))
    P[0] = (x0, y0)
    for i, l in enumerate(panjang):
        P[i + 1] = P[i] + l * np.array([math.sin(a), math.cos(a)])
    Q = P.copy()
    if arah_diam is None:
        arah_diam = [sudut_awal] * len(panjang)
    hasil = []
    dt = 1.0 / sub
    for step in range(putaran * N * sub):
        f = step * dt
        jx, jy = jangkar(f % N)
        V = (P - Q) * (redam ** dt)
        Q = P.copy()
        F = np.zeros_like(P)
        F[:, 1] += gravitasi
        s = np.linspace(0, 1, n)
        F[:, 0] += massa_angin * (angin - V[:, 0] / dt * 0.5) * 0.5 * (0.35 + 0.65 * s)
        if riak:
            ph = 2 * math.pi * (2 * f / N) - s * 2 * math.pi * fase_riak
            F[:, 1] += riak * np.sin(ph) * s
            F[:, 0] += riak * 0.35 * np.cos(ph) * s
        P = P + V + F * dt * dt
        P[0] = (jx, jy)
        for _ in range(6):
            for i, l in enumerate(panjang):
                d = P[i + 1] - P[i]
                jr = max(np.hypot(*d), 1e-6)
                kor = d * (1 - l / jr)
                if i == 0:
                    P[i + 1] -= kor
                else:
                    P[i] += kor * 0.5
                    P[i + 1] -= kor * 0.5
            P[0] = (jx, jy)
        if kaku:
            for i, l in enumerate(panjang):
                aa = math.radians(arah_diam[i])
                tujuan = P[i] + l * np.array([math.sin(aa), math.cos(aa)])
                P[i + 1] += (tujuan - P[i + 1]) * kaku * dt
        if step >= (putaran - 1) * N * sub and step % sub == 0:
            hasil.append(P.copy())
    return hasil


def simulasi_sekali(jangkar, jumlah, panjang, gravitasi=1.0, seret=0.35, redam=0.92, sudut_awal=170.0, dorong=-0.6, sub=6):
    """Rantai untuk gerak satu kali (turun, mendarat, melompat): jangkar(f) = posisi pundak di layar.

    Hambatan udara bekerja dua arah, jadi kain terangkat saat badan turun lalu jatuh sendiri setelah berhenti.
    dorong = gaya mendatar tetap (negatif = ke belakang) supaya kain tidak masuk ke badan.
    """
    n = len(panjang) + 1
    a = math.radians(sudut_awal)
    P = np.array([jangkar(0)] * n, float)
    for i, l in enumerate(panjang):
        P[i + 1] = P[i] + l * np.array([math.sin(a), math.cos(a)])
    v0 = (np.array(jangkar(1)) - np.array(jangkar(0))) / sub
    Q = P - v0
    dt, hasil = 1.0 / sub, [P.copy()]
    for step in range(1, (jumlah - 1) * sub + 1):
        V = (P - Q) * (redam ** dt)
        Q = P.copy()
        F = -seret * V / dt
        F += (dorong, gravitasi)
        P = P + V + F * dt * dt
        P[0] = jangkar(step * dt)
        for _ in range(8):
            for i, l in enumerate(panjang):
                d = P[i + 1] - P[i]
                kor = d * (1 - l / max(np.hypot(*d), 1e-6))
                P[i + 1] -= kor if i == 0 else kor * 0.5
                if i:
                    P[i] += kor * 0.5
        if step % sub == 0:
            hasil.append(P.copy())
    return hasil


def halus(titik, n=40):
    """Kurva Catmull-Rom lewat titik-titik rantai."""
    P = np.asarray(titik, float)
    P = np.vstack([2 * P[0] - P[1], P, 2 * P[-1] - P[-2]])
    out = []
    for i in range(1, len(P) - 2):
        p0, p1, p2, p3 = P[i - 1], P[i], P[i + 1], P[i + 2]
        for u in np.linspace(0, 1, 8, endpoint=False):
            out.append(0.5 * ((2 * p1) + (-p0 + p2) * u + (2 * p0 - 5 * p1 + 4 * p2 - p3) * u ** 2
                              + (-p0 + 3 * p1 - 3 * p2 + p3) * u ** 3))
    out.append(P[-2])
    out = np.array(out)
    s = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(out, axis=0).T))])
    u = np.linspace(0, s[-1], n)
    return np.stack([np.interp(u, s, out[:, 0]), np.interp(u, s, out[:, 1])], 1), u / s[-1]


# ---------------------------------------------------------------- telapak gambar tangan
# T terang, B dasar, G gelap, L sol. Pergelangan (poros) ditandai per bentuk. Satu bentuk per sudut, tanpa putar otomatis.
SEPATU = {
    'datar': ("""
.GBB..
.BBTB.
GBBBBB
LLLLLL
""", (2.0, 1.0)),
    'tumit': ("""
.GBB...
.BBTBB.
GBBBBBB
LBBBLL.
.LLL...
""", (2.0, 1.0)),
    'angkat': ("""
.GBB..
GBBTB.
GBBBBB
.LBBBB
..LLLL
""", (2.0, 1.0)),
    'jinjit': ("""
.GBB.
GBBTB
GBBBB
.GBBB
.LBBB
..LLL
""", (2.0, 1.0)),
    'tekuk': ("""
.GBB
GGBT
GBBB
LBBB
.LBB
.LBB
..LB
""", (1.8, 0.8)),
}


def pose_telapak(sudut):
    if sudut <= -8:
        return 'tumit'
    if sudut <= 6:
        return 'datar'
    if sudut <= 20:
        return 'angkat'
    if sudut <= 40:
        return 'jinjit'
    return 'tekuk'


def telapak(sudut, pal, bentuk=SEPATU):
    teks, poros = bentuk[pose_telapak(sudut)]
    return peta(teks, pal), poros


def kaki(k, pinggul, pusat, tex, wb, wf, pal, sol, v=2.0, tulang=(6.2, 6.4), dasar=TANAH - 1, bentuk=SEPATU, pose=None):
    """Satu kaki utuh (paha, betis, telapak) pada fase k. dasar = baris garis tepi terbawah.

    Telapak yang menapak dikunci: solnya selalu tepat di atas baris dasar, jadi tidak menembus atau melayang.
    pose = (x, y, sudut, menapak) menggantikan jejak jalan, untuk mendarat/jongkok/berdiri.
    """
    if pose is None:
        x, y, a = jejak(k, v)
        menapak = k % N <= 7
    else:
        x, y, a, menapak = pose
    bmp, poros = telapak(a, sol, bentuk)
    tx, ty = round(pusat + x - poros[0]), round(dasar + y - poros[1])
    batas = dasar - bmp.shape[0]
    ty = batas if menapak else min(ty, batas)
    perg = (tx + poros[0], ty + poros[1])
    lutut = ik(pinggul, perg, *tulang)
    nb = len(tex)
    t, r = lengkung([pinggul, lutut, perg], [0.5, nb / 2, nb - 0.1])
    kk = pita(t, r, wb, wf, tex, pal, bulat0=True, ujung1=0.3)
    return tempel(kk, bmp, tx, ty)


def tempel_tepi(layar, lap, warna):
    """Tempel lapisan lalu beri garis tepi hanya di tempat yang masih bening (dipakai pinggul di atas pangkal paha)."""
    m = lap[..., 3] > 0
    cincin = lebar4(m) & ~m & (layar[..., 3] == 0)
    tempel(layar, lap, 0, 0)
    layar[cincin, :3] = warna
    layar[cincin, 3] = 255
    return layar


# ---------------------------------------------------------------- pratinjau
def lembar(frames, zoom=5, bg=(96, 100, 112), kolom=6, potong=None, garis=True):
    """Lembar kontak untuk diperiksa mata."""
    x0, y0, x1, y1 = potong or (0, 0, SEL, SEL)
    w, h = (x1 - x0) * zoom, (y1 - y0) * zoom
    br = (len(frames) + kolom - 1) // kolom
    out = Image.new('RGB', (w * kolom, h * br), bg)
    for i, f in enumerate(frames):
        im = Image.fromarray(f, 'RGBA').crop((x0, y0, x1, y1)).resize((w, h), Image.NEAREST)
        ox, oy = (i % kolom) * w, (i // kolom) * h
        if garis:
            out.paste((70, 73, 84), (ox, oy + (TANAH - y0) * zoom, ox + w, oy + (TANAH - y0) * zoom + 2))
        out.paste(im, (ox, oy), im)
    return out


def gif_jalan(frames, path, v=2, zoom=5, ms=80, lebar=None, bg=(96, 100, 112)):
    """GIF: hero di tempat, tanah bergulir v px per frame. Kalau telapak meluncur, langsung kelihatan di garis tanah."""
    w = lebar or SEL
    hasil = []
    for f, fr in enumerate(frames * 2):
        im = Image.new('RGB', (w, SEL), bg)
        p = im.load()
        for x in range(w):
            wx = x + f * v
            for y in range(TANAH, SEL):
                p[x, y] = (66, 70, 82) if (wx // 6 + (y - TANAH) // 4) % 2 == 0 else (78, 82, 94)
        s = Image.fromarray(fr, 'RGBA')
        im.paste(s, ((w - SEL) // 2, 0), s)
        hasil.append(im.resize((w * zoom, SEL * zoom), Image.NEAREST))
    hasil[0].save(path, save_all=True, append_images=hasil[1:], duration=ms, loop=0, disposal=1)
