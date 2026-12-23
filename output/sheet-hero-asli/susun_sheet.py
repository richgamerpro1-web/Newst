"""Bersihkan 13 PNG asli dan susun jadi satu sheet: baris 0 hadap kanan, baris 1 hadap kiri.

Hanya mengedit file yang sudah ada: piksel badan disalin apa adanya, tidak ada bagian yang digambar baru.
Aset di gerbang-emas/assets/original_heroes hanya dibaca, tidak ditimpa.
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

SINI = Path(__file__).resolve().parent
ASET = SINI.parents[1] / "gerbang-emas/assets/original_heroes"
HADAP_KIRI = {"black-panther", "black-widow", "thor", "falcon", "war-machine"}      # arah di file aslinya
SELA = 4


def bersihkan(a):
    """Badan (alfa 255) tidak diubah. Kabut abu-abu dibuang, pendar berwarna dipertahankan, sol tembus pandang dipadatkan."""
    o = a.copy(); padat = a[..., 3] == 255; semi = (a[..., 3] > 0) & ~padat
    if not semi.any():
        return o
    rgb = a[..., :3].astype(float); alfa = a[..., 3] / 255
    dekat = padat.copy()
    for _ in range(3):
        d = dekat.copy(); d[1:] |= dekat[:-1]; d[:-1] |= dekat[1:]; d[:, 1:] |= dekat[:, :-1]; d[:, :-1] |= dekat[:, 1:]; dekat = d
    bawah = np.nonzero(padat.any(1))[0].max()
    baris = np.arange(a.shape[0])[:, None] * np.ones(a.shape[1], int)
    sol = semi & dekat & (alfa >= 0.75) & (rgb.max(-1) < 48) & (baris >= bawah - 6)
    P = rgb * alfa[..., None]; terang = P.max(-1); jenuh = (terang - P.min(-1)) / np.maximum(terang, 1)
    kuat = terang / 255 * np.clip((jenuh - 0.18) / 0.32, 0, 1)
    warna = np.clip(P / np.maximum(terang, 1)[..., None] * 255, 0, 255)
    o[semi, :3] = warna[semi].round(); o[semi, 3] = (kuat[semi] * 255).round()
    o[(o[..., 3] < 14)] = 0
    o[sol, :3] = a[sol, :3]; o[sol, 3] = 255
    ada = np.pad(o[..., 3] > 0, 1).astype(int); h, w = a.shape[:2]
    tetangga = sum(ada[1 + dy:1 + dy + h, 1 + dx:1 + dx + w] for dy in (-1, 0, 1) for dx in (-1, 0, 1) if dx or dy)
    o[(tetangga <= 2) & (o[..., 3] < 60)] = 0                                        # titik samar yang berdiri sendiri
    return o


def muat():
    h = {}
    for d in sorted(ASET.iterdir()):
        if (d / "badan.png").exists():
            a = np.array(Image.open(d / "badan.png").convert("RGBA"))
            h[d.name] = (a, bersihkan(a))
    return h


def ukuran(a):
    """Titik tumpu: tengah badan (mendatar) dan baris telapak (tegak), dihitung dari piksel padat saja."""
    ys, xs = np.nonzero(a[..., 3] == 255)
    return (int(xs.min()) + int(xs.max())) // 2, int(ys.max())


def main():
    H = muat(); arah = {}
    for n, (_, b) in H.items():
        kanan = b[:, ::-1].copy() if n in HADAP_KIRI else b
        arah[n] = {"kanan": kanan, "kiri": kanan[:, ::-1].copy()}
    semua = [(g, *ukuran(g)) for d in arah.values() for g in d.values()]
    kr = max(tx for _, tx, _ in semua) + SELA; kn = max(g.shape[1] - tx for g, tx, _ in semua) + SELA
    at = max(ty for _, _, ty in semua) + SELA; bw = max(g.shape[0] - ty for g, _, ty in semua) + SELA
    W, T = kr + kn, at + bw
    sheet = np.zeros((2 * T, len(arah) * W, 4), np.uint8); bingkai = {}
    for i, (n, d) in enumerate(arah.items()):
        (SINI / n).mkdir(exist_ok=True)
        for r, sisi in enumerate(("kanan", "kiri")):
            g = d[sisi]; tx, ty = ukuran(g); X, Y = i * W + kr - tx, r * T + at - ty
            sheet[Y:Y + g.shape[0], X:X + g.shape[1]] = g
            Image.fromarray(g).save(SINI / n / f"{n}_{sisi}.png")
            bingkai[f"{n}_{sisi}"] = {"x": i * W, "y": r * T, "w": W, "h": T, "gambar": [X, Y, g.shape[1], g.shape[0]]}
    s = Image.fromarray(sheet); s.save(SINI / "sheet_13_hero_1x.png")
    s.resize((s.width * 4, s.height * 4), Image.NEAREST).save(SINI / "sheet_13_hero_4x.png")
    (SINI / "sheet_13_hero.json").write_text(json.dumps(
        {"sel": [W, T], "tumpu": [kr, at], "baris": ["kanan", "kiri"], "kolom": list(arah), "bingkai": bingkai}, indent=1))
    return H, arah, sheet, W, T, kr, at


def pratinjau(arah, sheet, W, T, k=4, kolom=7):
    """Gambar untuk dilihat saja: tiap hero di atas latar abu-abu, atas hadap kanan, bawah hadap kiri."""
    L = 18; baris = -(-len(arah) // kolom)
    im = Image.new("RGBA", (kolom * W * k, baris * (2 * T * k + L)), (70, 76, 92, 255)); d = ImageDraw.Draw(im)
    for i, n in enumerate(arah):
        X, Y = i % kolom * W * k, i // kolom * (2 * T * k + L)
        sel = Image.fromarray(sheet[:, i * W:(i + 1) * W])
        im.alpha_composite(sel.resize((W * k, 2 * T * k), Image.NEAREST), (X, Y + L))
        d.text((X + 8, Y + 4), n, fill=(240, 243, 250, 255))
        for r, t in enumerate(("kanan", "kiri")):
            d.text((X + 8, Y + L + r * T * k + 6), t, fill=(176, 186, 206, 255))
    im.convert("RGB").save(SINI / "pratinjau.png")


if __name__ == "__main__":
    _, arah, sheet, W, T, _, _ = main()
    pratinjau(arah, sheet, W, T)
