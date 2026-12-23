"""Rimba, kurir hutan: karakter orisinal kecil untuk contoh dan tes mesin. python3 rimba.py <folder_keluar>"""
import math
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'scripts'))
from mesin import *
from periksa import periksa, periksa_langkah

P = Palet('o=#2a1b2e h=#7a4a2b H=#a86c3a k=#5a3322 s=#f0be94 S=#c98a68 w=#fff6e6 e=#2f5d62 g=#4f8a5b G=#7bb56e '
          'd=#35614a c=#e6d3a3 C=#b89d72 r=#e8743b R=#b84a2c b=#6b4630 B=#8f6240 n=#46301f')
TEPI = P['o']

KEPALA = peta('''
.....oooooo....
...ooGGGGGGoo..
..oGGGGGGGGGGo.
.odgGGGGGGGGGGo
.odggggggggggGo
odddddddddddddo
okhhhHHhhHHHooo
okhhhhHhsshsso.
okhhShhsssssso.
.okhSshsswessso
.okkhsssswesso.
..okkSsssssso..
...ooSSssSso...
.....oSSSo.....
''', P)
BADAN = peta('''
...rrrrrr...
..rRrrrrRr..
.ggRRRRRRGG.
dggggGGGGGGG
dgggggGGGGGg
.dggcgGGGGg.
.dgggcgGGGg.
.dggggcGGGg.
.ddggggcGg..
.bbbbbBBBb..
.dggggGGcg..
.ddgggGGGg..
..ddgggGg...
''', P)
KAKI = ['CcccC', 'Ccccc', 'Ccccc', 'Ccccc', 'CCccc', 'CCccc', 'CCccc', 'CCccc', 'nbbBb', 'nbbBb', 'nbbb', 'nbbb', 'nbbb']
WB = [2.3, 2.3, 2.2, 2.1, 2.0, 1.9, 1.9, 1.8, 1.9, 1.8, 1.6, 1.5, 1.5]
WF = [2.3, 2.3, 2.2, 2.1, 2.0, 2.0, 1.9, 1.8, 1.9, 1.8, 1.6, 1.5, 1.5]
SOL = {'T': P['B'], 'B': P['b'], 'G': P['n'], 'L': P['n']}
# sisi jauh: turun satu tingkat memakai warna palet yang sama
PJ = dict(P, c=P['C'], C=P['b'], B=P['b'], b=P['n'], g=P['d'], G=P['d'], s=P['S'])
SOLJ = {'T': P['b'], 'B': P['n'], 'G': P['n'], 'L': P['n']}
TANGAN = ['dgg', 'dgG', 'dgG', 'dgG', 'dgg', 'dgg', 'dgG', 'dgG', 'dgg', 'bBB', 'Sss', 'Sss', 'Sss']
WT = [1.7, 1.7, 1.6, 1.5, 1.5, 1.5, 1.5, 1.5, 1.6, 1.7, 1.7, 1.7, 1.4]
SYAL, SYALJ = ['Rrr', 'Rrr', 'Rrr', 'rRr', 'Rrr', 'www'], ['RRR'] * 6
WS = [1.2, 1.5, 1.7, 1.8, 1.8, 1.7]
KUNCIR, WK = ['khh', 'khH', 'khH', 'khh', 'kkh'], [1.3, 1.9, 1.9, 1.5, 0.8]
OX, OY = 33, 28            # pojok kiri atas kepala; badan mulai OY + 13
UKUR_SYAL, UKUR_KUNCIR = [3.2] * 5, [2.6] * 3


def leher(oy):
    return OX + 3.0, oy + 15.5


def ikat(oy):
    return OX + 1.5, oy + 9.0


def rantai(lap, titik, tex, lebar, pal=P):
    t, u = halus(titik)
    tempel(lap, garis_tepi(pita(t, u * (len(tex) - 0.01), lebar, lebar, tex, pal, ujung1=0.3), TEPI), 0, 0)


def tangan(lap, bahu, atas, lipat, pal):
    s, w = lengan(bahu, atas, lipat, 5.4, 6.2)
    t, r = lengkung([bahu, s, w], [0.3, 6.0, 12.9])
    tempel(lap, garis_tepi(pita(t, r, WT, WT, TANGAN, pal, bulat0=True, ujung1=0.4), TEPI), 0, 0)


def gambar(yk, yb, kaki_dekat, kaki_jauh, tg_dekat, tg_jauh, syal, kuncir):
    """yk/yb = tinggi kepala/badan. kaki_* = argumen kaki(); tg_* = (sudut lengan, tekuk siku)."""
    lap = kosong()
    tangan(lap, (OX + 11.0, yb + 17.5), *tg_jauh, PJ)
    for (k, pose), x, dasar, pal, sol in ((kaki_jauh, 8.6, TANAH - 2, PJ, SOLJ), (kaki_dekat, 6.4, TANAH - 1, P, SOL)):
        l = kaki(k, (OX + x, yb + 27.0), OX + 7.4, KAKI, WB, WF, pal, sol, dasar=dasar, pose=pose)
        tempel(lap, garis_tepi(l, TEPI), 0, 0)
    rantai(lap, syal, SYAL, WS)
    tempel_tepi(lap, tempel(kosong(), BADAN, OX + 1, yb + 13), TEPI)
    rantai(lap, kuncir, KUNCIR, WK)
    tempel(lap, KEPALA, OX, yk)
    tangan(lap, (OX + 4.0, yb + 17.5), *tg_dekat, P)
    return lap


def jalan():
    naik = lambda f: OY + 0.9 - 0.9 * math.cos(2 * math.pi * (f - 1.5) / 6 + math.pi)
    syal = simulasi_rantai(lambda f: leher(naik(f)), UKUR_SYAL, angin=-3.2, massa_angin=0.5, riak=0.35, sudut_awal=-55)
    kuncir = simulasi_rantai(lambda f: ikat(naik(f)), UKUR_KUNCIR, angin=-1.6, kaku=0.2, riak=0.12, sudut_awal=-30)
    return [gambar(OY + BOB[(f - 1) % 6], OY + BOB[f % 6], (f, None), (f + 6, None), ayun(f), ayun(f + 6),
                   syal[f], kuncir[f]) for f in range(N)]


# turun: ketinggian badan, tekuk lutut (px pinggul turun), menapak?, sudut lengan
TURUN = [(-22, 0, 0, 50), (-17, 0, 0, 52), (-12, 0, 0, 50), (-7, 0, 0, 44), (-3, 0, 0, 36), (0, 2, 1, 24),
         (0, 5, 1, 8), (0, 6, 1, 0), (0, 4, 1, -4), (0, 2, 1, -4), (0, 1, 1, -3), (0, 0, 1, -3)]


def turun():
    y = [OY + a + b for a, b, _, _ in TURUN]
    di = lambda f: float(np.interp(f, range(len(y)), y))
    syal = simulasi_sekali(lambda f: leher(di(f)), len(y), UKUR_SYAL, sudut_awal=-125)
    kuncir = simulasi_sekali(lambda f: ikat(di(f)), len(y), UKUR_KUNCIR, sudut_awal=-150, dorong=-0.4)
    out = []
    for f, (udara, _, tapak, tg) in enumerate(TURUN):
        dekat = (-2.6, udara - 3, 0 if tapak else 28, bool(tapak))
        jauh = (2.6, udara - (3 if tapak else 5), 0 if tapak else 15, bool(tapak))
        out.append(gambar(y[f] - (1 if f and y[f] > y[f - 1] and tapak else 0), y[f], (0, dekat), (0, jauh), (-tg, 16), (tg, 16),
                          syal[f], kuncir[f]))
    return out


if __name__ == '__main__':
    ke = sys.argv[1]
    os.makedirs(ke, exist_ok=True)
    j, t = jalan(), turun()
    salah = periksa_langkah(2) + periksa(j, P.values()) + periksa(t, P.values(), menapak=range(5, 12))
    baris = [j, [cermin(f) for f in j], t, [cermin(f) for f in t]]
    Image.fromarray(np.vstack([np.hstack(b) for b in baris]), 'RGBA').save(f'{ke}/rimba_sheet.png')
    gif_jalan(j, f'{ke}/rimba_jalan.gif')
    lembar(j + t, 6, potong=(12, 0, 68, 78)).save(f'{ke}/rimba_periksa.png')
    print('\n'.join(salah) or 'LOLOS: 24 frame + cermin')
    sys.exit(bool(salah))
