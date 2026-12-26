"""Cek otomatis frame hasil. Pakai dari skrip hero: periksa(frames, warna_boleh, ...) -> daftar masalah (kosong = lolos)."""
import numpy as np

from mesin import N, TANAH, jejak


def periksa(frames, warna_boleh, menapak=None, tanah=TANAH):
    """menapak = indeks frame yang wajib menyentuh tanah (default semua).
    Kaki jauh boleh 1 px lebih tinggi (kedalaman), jadi dua baris terbawah dihitung menapak."""
    masalah = []
    boleh = {tuple(int(v) for v in c) for c in warna_boleh}
    menapak = range(len(frames)) if menapak is None else menapak
    for i, f in enumerate(frames):
        m = f[..., 3] > 0
        if m[tanah:].any():
            masalah.append(f'frame {i}: ada piksel di bawah tanah')
        if i in menapak and not m[tanah - 2:tanah].any():
            masalah.append(f'frame {i}: melayang')
        if m[0].any() or m[:, 0].any() or m[:, -1].any():
            masalah.append(f'frame {i}: menyentuh tepi sel, mungkin terpotong')
        asing = {tuple(int(v) for v in c) for c in np.unique(f[m][:, :3], axis=0)} - boleh
        if asing:
            masalah.append(f'frame {i}: warna di luar palet {sorted(asing)}')
        if not set(np.unique(f[..., 3])) <= {0, 255}:
            masalah.append(f'frame {i}: ada piksel setengah bening')
    return masalah


def periksa_langkah(v):
    """Telapak yang rata di tanah harus mundur tepat v px per frame."""
    x = [jejak(k, v)[0] for k in range(1, 5)]
    return [] if all(abs(a - b - v) < 1e-6 for a, b in zip(x, x[1:])) and N == 12 else ['telapak meluncur']
