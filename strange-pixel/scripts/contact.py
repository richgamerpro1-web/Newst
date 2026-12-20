import sys, os, json
import numpy as np
from PIL import Image
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
idx = int(sys.argv[1]); sel = [int(x) for x in sys.argv[2].split(',')] if len(sys.argv) > 2 else list(range(100))
scale = int(sys.argv[3]) if len(sys.argv) > 3 else 1
bgc = (34, 24, 66)
frames = [Image.open(f'{ROOT}/frames/s{idx}/{i:03d}.png') for i in sel]
w, h = frames[0].size
cols = min(10, len(sel)); rows = (len(sel) + cols - 1) // cols
out = Image.new('RGB', (cols * w, rows * h), bgc)
# checker stripe to reveal halos: left half dark purple, right half lighter teal per cell
for k, fr in enumerate(frames):
    x, y = (k % cols) * w, (k // cols) * h
    tile = Image.new('RGB', (w, h), bgc)
    tile.paste(Image.new('RGB', (w // 2, h), (70, 110, 120)), (w // 2, 0))
    tile.paste(fr, (0, 0), fr)
    out.paste(tile, (x, y))
if scale > 1:
    out = out.resize((out.width * scale, out.height * scale), Image.NEAREST)
name = sys.argv[4] if len(sys.argv) > 4 else f'contact_s{idx}.png'
out.save(f'{ROOT}/work/{name}')
print(out.size)
