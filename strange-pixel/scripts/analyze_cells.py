import numpy as np
from PIL import Image
import sys

def scan(sig, ps):
    x = np.arange(len(sig)); sig = sig - sig.mean()
    E = np.exp(2j * np.pi * x[None, :] / ps[:, None])
    z = np.abs(E @ sig) / (np.abs(sig).sum() + 1e-9)
    return z

CW, CH = 204.8, 163.8
for idx, lo, hi in [(1, 2.4, 4.2), (2, 2.4, 4.2), (3, 1.8, 4.6), (4, 1.8, 4.6)]:
    a = np.asarray(Image.open(f'src/{idx}.jpg').convert('RGB')).astype(np.float32)
    g = a @ np.array([0.299, 0.587, 0.114], np.float32)
    ps = np.arange(lo, hi, 0.004)
    zx_tot = np.zeros(len(ps)); zy_tot = np.zeros(len(ps))
    bestx = []; besty = []
    for r in range(10):
        for c in range(10):
            x0, y0 = int(round(c * CW)), int(round(r * CH))
            x1, y1 = int(round((c + 1) * CW)), int(round((r + 1) * CH))
            cell = g[y0:y1, x0:x1]
            px = np.abs(np.diff(cell, axis=1)).sum(axis=0)
            py = np.abs(np.diff(cell, axis=0)).sum(axis=1)
            zx = scan(px, ps); zy = scan(py, ps)
            zx_tot += zx; zy_tot += zy
            bestx.append(ps[np.argmax(zx)]); besty.append(ps[np.argmax(zy)])
    bx = np.array(bestx); by = np.array(besty)
    print(f'sheet {idx}: per-cell best X period median {np.median(bx):.3f} (p10 {np.percentile(bx,10):.3f}, p90 {np.percentile(bx,90):.3f}); Y median {np.median(by):.3f} (p10 {np.percentile(by,10):.3f}, p90 {np.percentile(by,90):.3f})')
    ix = np.argsort(zx_tot)[::-1][:4]; iy = np.argsort(zy_tot)[::-1][:4]
    print('   summed X peaks', [(round(float(ps[i]),3), round(float(zx_tot[i]/100),3)) for i in ix], ' Y peaks', [(round(float(ps[i]),3), round(float(zy_tot[i]/100),3)) for i in iy])
