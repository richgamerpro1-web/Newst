"""Tokoh untuk adegan sinema. Semua pikselnya dari rig hero yang sudah ada (../gerak): wajah, baju, gelang, dan cincin api tidak digambar ulang.

Tiap fungsi mengembalikan (badan 120x92 RGBA, cahaya {(x,y):rgba}) dalam koordinat rig: sol sepatu di y = 73, sumbu badan di x = 54."""
import os, sys
D = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, os.path.join(D, '..', 'gerak'))
from aksi import *          # noqa: alat rig
import shang as m

ST0 = m.standP()
def ps(**k): P = dict(ST0); P.update(k); return P


HADAP = dict(hd=1.0, ut=1.0, li=.8, pN=1, pF=1)
# ------------------------------------------------------------------ shot 2: kuda-kuda di puncak bukit (gambar 120-212)
KUDA = ps(**HADAP, ln=2.0, b=5.0, bh=5.0, aN=(46, 58), aF=(84, 158), lN=(-13, 71, 'up1'), lF=(6, 71, 'flat'))
def _k(P, **k): Q = dict(P); Q.update(k); return Q
B_KUNCI = [(118, KUDA, None),
           (128, _k(KUDA, aF=(82, 152), aN=(48, 60)), ease),
           (140, _k(KUDA, aF=(80, 146), aN=(44, 54), b=4.7, bh=4.8), ease),
           (152, _k(KUDA, aF=(80, 138), aN=(42, 50), b=4.5, bh=4.6, ln=1.8), ease),
           (162, _k(KUDA, aF=(76, 128), aN=(38, 42), b=4.2, bh=4.2, ln=1.6, lN=(-12.4, 71, 'up1')), ease),
           (170, _k(KUDA, aF=(76, 122), aN=(36, 34), b=3.8, bh=3.8, ln=1.4, lN=(-11.2, 71, 'up1')), ease),
           (177, _k(KUDA, aF=(77, 114), aN=(31, 22), b=3.2, bh=3.2, ln=1.2, lN=(-9.2, 71, 'up1'), lF=(5, 71, 'flat')), ease),
           (183, _k(KUDA, aF=(80, 104), aN=(25, 12), b=2.6, bh=2.6, ln=1.0, lN=(-6.8, 70.2, 'up2'), lF=(4.2, 71, 'flat')), ease),
           (189, _k(KUDA, aF=(82, 99), aN=(20, 22), b=2.4, bh=2.4, ln=1.0, lN=(-4.6, 69.4, 'down'), lF=(3.6, 71, 'flat')), ease),
           (195, _k(KUDA, aF=(82, 97), aN=(14, 52), b=2.6, bh=2.7, ln=.8, lN=(-3.0, 70.4, 'up1'), lF=(3.4, 71, 'flat')), ease),
           (200, _k(KUDA, aF=(80, 98), aN=(9, 82), b=2.8, bh=3.0, ln=.4, lN=(-3.4, 71, 'flat'), lF=(5.0, 69.2, 'down')), ease),
           (205, _k(KUDA, aF=(80, 97), aN=(7, 100), b=3.0, bh=3.2, ln=.2, lN=(-3.6, 71, 'flat'), lF=(8.6, 70.6, 'heel')), ease),
           (212, _k(KUDA, aF=(82, 95), aN=(6, 104), b=3.2, bh=3.4, ln=.4, lN=(-3.6, 71, 'flat'), lF=(9.8, 71, 'heel')), ease)]


def bukit(i):
    P = tanah(m, track(B_KUNCI, i)); f, c = m.lapis(P, (i - 118) * .62 % 16); return f.rgba(), c


# ------------------------------------------------------------------ shot 3: dilihat dari atas (gambar 213-255)
_DADA = {}
for _n, _y in enumerate((47, 48, 49, 50, 51, 53, 55, 57, 59, 61)):
    _DADA.update({(x, 47 + _n): c for (x, y), c in m.TORSO.items() if y == _y})
KAKI = [r for r in m.near.rows for _ in range(1)] + m.near.rows[-3:]
SEPATU = """
.ddf
dddf
dddf
ddff"""


def _kepala(tunduk, x, y):
    """kepala menunduk: blok rambut asli (utuh, 8 baris) turun menutupi dahi dan mata; hidung sampai dagu tetap piksel asli"""
    muka = {q: c for q, c in m.HD0.items() if q[1] >= 37 + (tunduk if tunduk < 4 else 0) - 0}
    return shift(merge(muka, shift({q: c for q, c in m.HD0.items() if q[1] <= 36}, 0, tunduk)), x, y)


def _kaki(a, tp, tb):
    """paha + betis + sepatu dilihat dari atas; sudut 0 = ke bawah layar, minus = ke kiri"""
    P1 = m.near.rows[:5]; P2 = m.near.rows[5:]; r = math.radians(tp); L1 = 5.0
    lut = (a[0] + L1 * math.sin(r), a[1] + L1 * math.cos(r)); s = math.radians(tb); uj = (lut[0] + 5 * math.sin(s), lut[1] + 5 * math.cos(s))
    A = m.ruas(P1, a, tp); B = m.ruas(P2 + P2[-1:], lut, tb); S = {}
    for (x, y), c in art(SEPATU).items(): S[(rnd(uj[0]) + x - 2, rnd(uj[1]) + y - 1)] = c
    return merge(A, B, S)


C_KUNCI = [(213, dict(x=0., y=0., tunduk=4., ln=0., aN=(26, 84), aF=(-22, -78), kN=(-6, 4), kF=(8, 0)), None),
           (218, dict(x=0., y=0., tunduk=4., ln=0., aN=(24, 74), aF=(-20, -80), kN=(-10, 0), kF=(8, 0)), ease),
           (224, dict(x=0., y=0., tunduk=4., ln=.3, aN=(16, 34), aF=(-14, -88), kN=(-34, -14), kF=(8, 0)), ease),
           (230, dict(x=0., y=-1., tunduk=4., ln=.4, aN=(8, 6), aF=(-10, -92), kN=(-70, -52), kF=(6, 2)), ease),
           (236, dict(x=0., y=-1., tunduk=4., ln=.2, aN=(-14, -14), aF=(-2, -84), kN=(-88, -40), kF=(4, 4)), ease),
           (242, dict(x=-1., y=-2., tunduk=3., ln=-.6, aN=(-40, -46), aF=(12, -62), kN=(-92, -16), kF=(4, 6)), ease),
           (247, dict(x=-2., y=-3., tunduk=2., ln=-1.4, aN=(-66, -74), aF=(24, -44), kN=(-88, -8), kF=(8, 8)), ease),
           (255, dict(x=-3., y=-4., tunduk=1., ln=-2.2, aN=(-86, -92), aF=(32, -30), kN=(-84, 0), kF=(12, 8)), ease)]


def atas(i):
    q = track(C_KUNCI, i); X, Y, ln = rnd(q['x']), rnd(q['y']), q['ln']; f = Frame(m.h)
    pin = (54 + X - 2.6, 57 + Y); piF = (54 + X + 2.6, 57 + Y)
    f.part(_kaki(piF, *q['kF'])); f.part(_kaki(pin, *q['kN']))
    A, _, _ = m.lengan(m.ATF, m.BWF, (61.4 + X + ln * .6, 48 + Y), *q['aF'], tangan='telapak', jauh=1)
    B, _, _ = m.lengan(m.ATN, m.BWN, (46.6 + X + ln * .6, 48 + Y), *q['aN'], tangan='telapak')
    f.part(shear(shift(_DADA, X, Y), 47 + Y, 57 + Y, ln * .8)); f.put(shift(m.LEHER, X + rnd(ln * .8), Y))
    f.part(A); f.part(B)
    f.put(_kepala(rnd(q['tunduk']), X + rnd(ln * 1.2), 4 + Y))
    c = m.api((i - 213) * .8 % 16, X, Y + 4, utuh=1.0, liar=.45); m.bara(c, (i - 213) * .8 % 16, X, Y + 4)
    for k_, v in m.kilau(f.px).items():
        if k_ not in c or c[k_][3] < v[3]: c[k_] = v
    return f.rgba(), c


# ------------------------------------------------------------------ shot 5: di balik batu, telapak menahan (gambar 344-349)
E_KUNCI = [(341, ps(hd=.4, ut=1.0, li=.9, pN=1, pF=1, ln=.4, b=1., bh=1., aN=(-64, -108), aF=(52, 176)), None),
           (345, ps(hd=.4, ut=1.0, li=.9, pN=1, pF=1, ln=.8, b=1., bh=1.4, aN=(-60, -102), aF=(58, 168)), ease),
           (350, ps(hd=.4, ut=1.0, li=.9, pN=1, pF=1, ln=1.2, b=1.4, bh=1.8, aN=(-56, -96), aF=(64, 160)), ease)]


def batu(i): f, c = m.lapis(track(E_KUNCI, i), (i - 341) * 1.2 % 16); return f.rgba(), c


# ------------------------------------------------------------------ shot 7: hero lewat dekat kamera lalu mengangkat lengan; cincin apinya pecah jadi percik (gambar 422-436)
F_KUNCI = [(422, ps(aN=(-4, -2), aF=(100, 94), pN=1, pF=1, ut=1., li=.8, ra=1.), None), (425, ps(aN=(-12, -8), aF=(97, 91), pN=1, pF=1, ut=1., li=1., ra=1.), ease), (428, ps(aN=(-70, -96), aF=(90, 88), pN=1, pF=1, ut=1., li=1., ra=0.), ease),
           (430, ps(aN=(-112, -150), aF=(80, 84), pN=1, pF=1, ut=1., li=1., ra=0.), ease), (433, ps(aN=(-124, -164), aF=(70, 80), pN=1, pF=1, ut=1., li=1., ra=0.), ease), (437, ps(aN=(-118, -152), aF=(66, 76), pN=1, pF=1, ut=1., li=1., ra=0.), ease)]


def lewat(i): f, c = m.lapis(track(F_KUNCI, i), (i - 422) * 1.1 % 16); return f.rgba(), c
