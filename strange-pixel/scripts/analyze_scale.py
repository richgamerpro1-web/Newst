import numpy as np
from PIL import Image

def period_scan(sig, pmin=2.0, pmax=8.0, step=0.002):
    # sig: 1D gradient energy profile. Score = |sum sig * exp(2pi i x / p)| normalized
    x = np.arange(len(sig))
    sig = sig - sig.mean()
    best = []
    for p in np.arange(pmin, pmax, step):
        z = np.abs(np.sum(sig * np.exp(2j * np.pi * x / p))) / (np.abs(sig).sum() + 1e-9)
        best.append((z, p))
    best.sort(reverse=True)
    return best[:8]

for idx in [1, 2, 3, 4, 5]:
    a = np.asarray(Image.open(f'src/{idx}.jpg').convert('RGB')).astype(np.float32)
    g = a.mean(axis=2)
    gx = np.abs(np.diff(g, axis=1))
    gy = np.abs(np.diff(g, axis=0))
    # whole-sheet profiles
    px = gx.sum(axis=0)
    py = gy.sum(axis=1)
    bx = period_scan(px)
    by = period_scan(py)
    print(f'sheet {idx} X:', [(round(float(z),3), round(float(p),3)) for z, p in bx[:5]])
    print(f'sheet {idx} Y:', [(round(float(z),3), round(float(p),3)) for z, p in by[:5]])
