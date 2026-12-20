#!/usr/bin/env python3
"""Video portal 5:4 (1080x864), 30 fps, 1200 frame = 40 detik, dari lapis yang membuat portal_gelap.mp4.
Frame 1-1080: lapis belakang + depan. Frame 1081-1200: loop 90 frame, indeks (n-180) % 90 (fasenya cocok)."""
import json
import os
import subprocess

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
P = lambda *p: os.path.join(ROOT, *p)
CW, CH, S, CX, CY, OW, OH = 362, 294, 3, 3, 9, 1080, 864
BG = (0x0b, 0x0f, 0x1a, 255)
OUT = P('renders', 'final', 'portal_emas_5x4_40detik.mp4')

sheet = Image.open(P('spritesheets', 'portal', 'gerbang_surya_loop_90f.png')).convert('RGBA')
meta = json.load(open(P('spritesheets', 'portal', 'gerbang_surya_loop_90f.json')))
LOOP = [sheet.crop((f['x'], f['y'], f['x'] + f['w'], f['y'] + f['h'])) for f in meta['frames']]


def frame(n):
    im = Image.new('RGBA', (CW, CH), BG)
    if n <= 1080:
        for lap in ('belakang', 'depan'):
            im.alpha_composite(Image.open(P('assets', 'portal', 'lapis', lap, f'{n:04d}.png')).convert('RGBA'))
    else:
        im.alpha_composite(LOOP[(n - 180) % 90])
    a = np.asarray(im.convert('RGB'))
    a = np.repeat(np.repeat(a, S, 0), S, 1)
    return np.ascontiguousarray(a[CY:CY + OH, CX:CX + OW])


def main():
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    ff = subprocess.Popen(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24',
                           '-s', f'{OW}x{OH}', '-r', '30', '-i', '-', '-c:v', 'libx264', '-preset', 'slow',
                           '-tune', 'animation', '-crf', '16', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', OUT],
                          stdin=subprocess.PIPE)
    for n in range(1, 1201):
        ff.stdin.write(frame(n).tobytes())
    ff.stdin.close()
    ff.wait()
    m = np.asarray(Image.open(P('assets', 'portal', 'mask_muncul.png')).convert('L'))
    m = np.repeat(np.repeat(m, S, 0), S, 1)[CY:CY + OH, CX:CX + OW]
    Image.fromarray(m).save(P('assets', 'portal', 'mask_muncul_5x4.png'))
    print('selesai', OUT)


if __name__ == '__main__':
    main()
