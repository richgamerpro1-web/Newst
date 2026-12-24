"""Potong lembar gambar pemilik repo menjadi gambar per frame, apa adanya: tidak ada yang digambar ulang atau ditambah.

python3 lembar_utuh.py lihat <folder>   menyimpan lembar contoh untuk diperiksa mata
python3 lembar_utuh.py pasang           menulis gambar untuk aplikasi (res/drawable-nodpi, 25 gambar per baris)

mandala : sources/strange_mandala_sheet.webp, 100 gambar 75x60 (10x10 sel, diperbesar 1,5x)
portal  : sources/strange_portal_sheet.webp,  100 gambar 75x60 (tata letak sama)
batu    : sources/ironman_stones_sheet.jpg,   72 gambar 32x43 (frame 101-172; latar biru tua dilepas)
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image
from scipy import ndimage

SUMBER = Path(__file__).resolve().parent / "sources"
RES = Path(__file__).resolve().parents[2] / "app/src/main/res/drawable-nodpi"
W, H, KOLOM = 75, 60, 25


def sel_strange(berkas):
    """100 sel; yang dibuang hanya nomor sel dan sisa gambar dari sel di atasnya."""
    kecil = np.array(Image.open(SUMBER / berkas).convert("RGBA").resize((750, 600), Image.NEAREST))
    kecil[..., 3] = np.where(kecil[..., 3] >= 110, 255, 0)
    hasil = []
    for k in range(100):
        r, c = divmod(k, 10)
        f = kecil[r * H:(r + 1) * H, c * W:(c + 1) * W].copy()
        label, n = ndimage.label(f[..., 3] > 0, structure=np.ones((3, 3)))
        semua = (f[..., 3] > 0).sum()
        for i in range(1, n + 1):
            m = label == i
            ys, xs = np.where(m)
            nomor = ys.max() < 11 and xs.max() < 22 and f[m][:, :3].max() < 90
            sisa = m[0].any() and m.sum() < 0.4 * semua and ys.max() < 8
            if nomor or sisa:
                f[m] = 0
        f[f[..., 3] == 0] = 0
        hasil.append(f)
    return hasil


def sel_batu():
    """72 sel; satu piksel gambar = 4,25 x 4,65 px di lembarnya. Hanya latar yang menyambung ke tepi sel yang dilepas."""
    a = np.array(Image.open(SUMBER / "ironman_stones_sheet.jpg").convert("RGB")).astype(float)
    hasil = []
    for k in range(72):
        r, c = divmod(k, 12)
        x0, y0 = 288 + c * 143, (62, 325, 592, 858, 1125, 1392)[r]
        f = np.zeros((43, 32, 4), np.uint8)
        for j in range(43):
            for i in range(32):
                x, y = int(x0 + (i + .5) * 4.25), int(y0 + (j + .5) * 4.65)
                f[j, i, :3] = np.median(a[y - 1:y + 2, x - 1:x + 2].reshape(-1, 3), axis=0)
        rgb = f[..., :3].astype(int)
        latar = np.median(np.concatenate([rgb[0], rgb[:, 0], rgb[:, -1]]), axis=0)
        mirip = np.abs(rgb - latar).max(-1) <= 22
        label, _ = ndimage.label(mirip)
        tepi = set(np.concatenate([label[0], label[-1], label[:, 0], label[:, -1]])) - {0}
        f[..., 3] = np.where(np.isin(label, list(tepi)), 0, 255)
        f[f[..., 3] == 0] = 0
        hasil.append(f)
    return hasil


LEMBAR = {"mandala": lambda: sel_strange("strange_mandala_sheet.webp"), "portal": lambda: sel_strange("strange_portal_sheet.webp"),
          "batu": sel_batu}
PASANG = {"mandala": "hero_strange_mandala", "portal": "hero_strange_portal_full", "batu": "hero_iron_stones"}


def contoh(gambar, berkas, langkah=5, kolom=10, k=3):
    g = gambar[::langkah]
    h, w = g[0].shape[:2]
    o = Image.new("RGBA", (kolom * w * k, -(-len(g) // kolom) * h * k), (110, 122, 150, 255))
    for i, f in enumerate(g):
        o.alpha_composite(Image.fromarray(f).resize((w * k, h * k), 0), (i % kolom * w * k, i // kolom * h * k))
    o.convert("RGB").save(berkas)


def pasang():
    for nama, berkas in PASANG.items():
        g = LEMBAR[nama]()
        h, w = g[0].shape[:2]
        o = np.zeros((-(-len(g) // KOLOM) * h, KOLOM * w, 4), np.uint8)
        for i, f in enumerate(g):
            y, x = i // KOLOM * h, i % KOLOM * w
            o[y:y + h, x:x + w] = f
        Image.fromarray(o).save(RES / f"{berkas}.png", optimize=True)
        assert np.array_equal(np.array(Image.open(RES / f"{berkas}.png").convert("RGBA")), o), berkas
        print(berkas, len(g), "gambar", o.shape[1], "x", o.shape[0], (RES / f"{berkas}.png").stat().st_size // 1024, "KB")


if __name__ == "__main__":
    if sys.argv[1] == "pasang":
        pasang()
        sys.exit()
    tujuan = Path(sys.argv[2])
    tujuan.mkdir(parents=True, exist_ok=True)
    for nama, baca in LEMBAR.items():
        g = baca()
        contoh(g, tujuan / f"{nama}.png")
        print(nama, len(g), "gambar", g[0].shape[1], "x", g[0].shape[0], "piksel tampak", [int((f[..., 3] > 0).sum()) for f in g[::20]])
