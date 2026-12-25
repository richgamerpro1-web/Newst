"""Warna langit tiap hero. Tiap baris: langit (puncak ke cakrawala), awan (gelap ke terang), cincin, dan tepi cincinnya."""
from types import SimpleNamespace

import numpy as np

TEMA = {
    "shang-chi": ("07060f 1a1233 50265c bb4a55 fcb468", "0c0a18 261737 7c3150 d9663f ffe6ad", "d65c22 ffb04c fffbe6", "185c84 4cc0b8 d0faea"),
    "thor": ("05060f 0d1530 1d2f5e 3f6296 9cc3d8", "080b16 16213f 2f4473 6f95bd dcf2ff", "2a5fc4 7fd0ff f4fdff", "3a2f8f 8a7cf0 d9d2ff"),
    "scarlet-witch": ("0c0510 2a0b2a 5e1440 a92d4d ff9a7a", "120713 3a1030 7a1d47 cf4560 ffc2b0", "a3123f ff4f8b ffe3ec", "5b1a8c b65cf0 f0d4ff"),
    "hulk": ("050b0c 0c2326 1e4a3c 5c8f4a e6e08a", "08100f 16332c 35664a 8fb45a f4f0b4", "2f8f2a 8fe04a f4ffd0", "5a2a8c a06ae0 e6d2ff"),
    "doctor-strange": ("080612 1a1038 42205c 9a4a54 ffb765", "0d0a18 2a1842 64304f c9703f ffdd9a", "d9540f ffa52e fff3c4", "1f6f4c 58d08a d6ffe0"),
    "vision": ("080a14 1a2044 4a3f74 b0726a ffe09a", "0d0f1c 2b2c55 6a4c78 d08f62 fff0bc", "d99a10 ffd84a fffbe0", "17705f 4fd3a6 d8fff0"),
    "spider-man": ("060818 111b46 2f3a86 b0508a ffae7c", "0b0d20 1f2756 504a92 d2688c ffd0a8", "c21a2c ff5a4a ffe6dc", "1c4fb0 5aa4ff dcefff"),
    "captain-america": ("070d1c 16305a 3d6b9c c08a86 ffe0b0", "0d1424 2a4166 647fa4 dba494 fff0d8", "c02a34 ff7a6a fff4ee", "2456b8 74b4ff eef8ff"),
    "iron-man": ("0a0710 2a1228 6a2230 c4552e ffc25a", "100a14 3c1a28 862f2c e07a34 ffe09a", "d98a12 ffd050 fffbe4", "1a7fa8 6fe6ff ecfeff"),
    "war-machine": ("08090d 1b1f28 3e434e 8a6258 f0a070", "0c0d12 262a34 52525a b07a62 ffd0a2", "c8340f ff7c2e ffeec8", "4a5668 9fb2c6 eef5ff"),
    "falcon": ("08101c 1c3c5e 4c7c9c d99c7c ffe6b4", "101824 304e6c 7494a8 ecb490 fff4d8", "c01f2a ff6a58 ffeae0", "4a7890 a8d4e4 f2fcff"),
    "hawkeye": ("0a0616 221040 50246e a8507c ffb48c", "100a1e 301a50 6c3a80 cc6e86 ffd6b4", "7a2fc0 c486ff f8ecff", "b86a1a ffbe5a fff2cc"),
    "black-widow": ("08060a 20101a 4e1a26 a03a30 ff9c5c", "0e090e 30161e 6a2630 c25a3c ffc890", "c0161f ff4a3c ffe2d6", "1c5c86 58b4e0 dcf4ff"),
    "black-panther": ("06060e 141230 36265e 7a4a8c f0a890", "0b0a18 221c44 4c3676 9a68a4 ffd0c4", "6a32d0 b48cff f4ecff", "2b7c9c 74d8e8 e6fdff"),
}


def ramp(teks, n):
    a = np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in teks.split()], float)
    x = np.linspace(0, len(a) - 1, n)
    return np.round(np.stack([np.interp(x, np.arange(len(a)), a[:, k]) for k in range(3)], 1))


def warna(nama):
    langit, awan, cincin, tepi = TEMA[nama]
    L, A, C, T = ramp(langit, 14), ramp(awan, 10), ramp(cincin, 5), ramp(tepi, 4)
    c = SimpleNamespace(langit=L, awan=A, inti=C, tepi=T)
    # awan yang tersorot cincin: dari awan gelapnya sendiri ke warna tepi cincin
    c.awan_dingin = np.concatenate([A[:2], np.round(A[2:4] * .45 + T[0] * .55 * np.array([[.55], [.8]])), ramp(tepi, 6)])
    c.laut = np.round(np.stack([L[2] * .7 + A[2] * .3, A[2], L[6] * .5 + A[4] * .5, L[8], L[9] * .6 + A[6] * .4, A[7], A[8], A[9]]))
    c.gunung = np.round(np.stack([L[6] * .75 + L[8] * .25, L[4] * .8 + L[6] * .2, L[2]]))
    c.tepi_gunung = np.round(L[9] * .7 + A[7] * .3)
    dingin = L[3] / max(L[3].max(), 1)
    c.batu = np.round(np.array([6, 13, 22, 34, 50, 74, 104])[:, None] * (.42 + .68 * dingin))
    c.surya = np.round(np.stack([L[13] * .25 + 255 * .75, L[13]]))
    c.lampu = np.round(np.stack([C[0] * .55, C[0], C[2], C[3]]))
    c.bara = np.round(np.concatenate([[C[0] * .45], C]))
    return c
