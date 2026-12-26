"""Baca sprite jadi peta huruf + palet, siap ditempel ke Palet()/peta(). Opsional: gambar zoom berkoordinat.

python3 peta_piksel.py sprite.png [--alfa 200] [--zoom keluar.png --skala 14]
"""
import argparse
from collections import Counter

from PIL import Image, ImageDraw

HURUF = 'abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789'

if __name__ == '__main__':
    a = argparse.ArgumentParser(description=__doc__)
    a.add_argument('sprite')
    a.add_argument('--alfa', type=int, default=200)
    a.add_argument('--zoom')
    a.add_argument('--skala', type=int, default=14)
    a = a.parse_args()
    im = Image.open(a.sprite).convert('RGBA')
    w, h = im.size
    px = im.load()
    hit = Counter(px[x, y][:3] for y in range(h) for x in range(w) if px[x, y][3] >= a.alfa)
    urut = [c for c, _ in hit.most_common()]
    nama = {c: HURUF[i] if i < len(HURUF) else '~' for i, c in enumerate(urut)}
    print(im.size, 'jumlah warna:', len(urut), '(terlalu banyak: perkecil ke 1x dulu)' if len(urut) > len(HURUF) else '')
    print(' '.join('%s=#%02x%02x%02x' % ((nama[c],) + c) for c in urut[:len(HURUF)]))
    print('    ' + ''.join(str(x % 10) for x in range(w)))
    for y in range(h):
        print('%3d ' % y + ''.join(nama[px[x, y][:3]] if px[x, y][3] >= a.alfa else '.' for x in range(w)))
    if a.zoom:
        z = a.skala
        out = Image.new('RGB', (w * z + 24, h * z + 24), (96, 100, 112))
        besar = im.resize((w * z, h * z), Image.NEAREST)
        out.paste(besar, (24, 24), besar)
        d = ImageDraw.Draw(out)
        for x in range(0, w + 1, 5):
            d.line([24 + x * z, 18, 24 + x * z, 24 + h * z], fill=(150, 150, 160))
            d.text((25 + x * z, 4), str(x), fill=(255, 255, 120))
        for y in range(0, h + 1, 5):
            d.line([18, 24 + y * z, 24 + w * z, 24 + y * z], fill=(150, 150, 160))
            d.text((2, 25 + y * z), str(y), fill=(255, 255, 120))
        out.save(a.zoom)
