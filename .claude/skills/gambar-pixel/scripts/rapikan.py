"""Rapikan frame yang SUDAH ADA di spritesheet: potong per sel, samakan tanah & titik tengah, susun jadi satu baris.

Tidak menggambar apa pun dan tidak mengubah file sumber.
python3 rapikan.py sumber.png keluar.png --kolom 12 --baris 5 --ambil 0-11 [--sel 80] [--tanah 72] [--cermin]
"""
import argparse
import os

import numpy as np
from PIL import Image


def urutan(teks):
    for b in teks.split(','):
        if '-' in b:
            i, j = map(int, b.split('-'))
            yield from range(i, j + 1) if i <= j else range(i, j - 1, -1)
        else:
            yield int(b)


def rapikan(im, kolom, baris, ambil, sel=80, tanah=72, balik=False):
    im = im.convert('RGBA')
    w, h = im.width // kolom, im.height // baris
    out = Image.new('RGBA', (sel * len(ambil), sel))
    for n, i in enumerate(ambil):
        c = im.crop((i % kolom * w, i // kolom * h, i % kolom * w + w, i // kolom * h + h))
        if balik:
            c = c.transpose(Image.FLIP_LEFT_RIGHT)
        ys, xs = np.nonzero(np.array(c)[..., 3] >= 128)
        if not len(ys):
            raise SystemExit(f'sel {i} kosong')
        # titik tengah diambil dari sepertiga atas badan (kepala), karena kaki dan jubah berayun
        atas = xs[ys <= ys.min() + (ys.max() - ys.min()) / 3]
        c = c.crop((xs.min(), ys.min(), xs.max() + 1, ys.max() + 1))
        x, y = sel // 2 - round((atas.min() + atas.max() + 1) / 2) + xs.min(), tanah - c.height
        if x < 0 or y < 0 or x + c.width > sel:
            raise SystemExit(f'sel {i} ({c.width}x{c.height}) tidak muat di {sel}x{sel}; pakai --sel lebih besar')
        out.paste(c, (n * sel + int(x), int(y)))
    return out


if __name__ == '__main__':
    a = argparse.ArgumentParser(description=__doc__)
    a.add_argument('sumber')
    a.add_argument('keluar')
    a.add_argument('--kolom', type=int, required=True)
    a.add_argument('--baris', type=int, required=True)
    a.add_argument('--ambil', required=True, help='mis. 0-11 atau 5,4,3 atau 9-0 (dibalik)')
    a.add_argument('--sel', type=int, default=80)
    a.add_argument('--tanah', type=int, default=72)
    a.add_argument('--cermin', action='store_true')
    a = a.parse_args()
    if os.path.realpath(a.sumber) == os.path.realpath(a.keluar):
        raise SystemExit('keluar tidak boleh menimpa sumber')
    rapikan(Image.open(a.sumber), a.kolom, a.baris, list(urutan(a.ambil)), a.sel, a.tanah, a.cermin).save(a.keluar)
