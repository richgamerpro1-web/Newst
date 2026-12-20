import sys
import numpy as np
from PIL import Image

def fg_mask(a, bg, thr):
    d = np.abs(a.astype(int) - np.array(bg)[None, None, :]).max(axis=2)
    return d > thr

def runs(profile, minlen=1):
    # return list of (start, end) of True runs
    out = []
    inrun = False
    for i, v in enumerate(profile):
        if v and not inrun:
            s = i; inrun = True
        elif not v and inrun:
            if i - s >= minlen: out.append((s, i - 1))
            inrun = False
    if inrun: out.append((s, len(profile) - 1))
    return out

for idx, bg, thr in [(1, (0, 0, 0), 28), (2, (6, 5, 11), 28), (3, (255, 255, 255), 40), (4, (255, 255, 255), 40)]:
    a = np.asarray(Image.open(f'src/{idx}.jpg').convert('RGB'))
    m = fg_mask(a, bg, thr)
    rowp = m.sum(axis=1)
    colp = m.sum(axis=0)
    rr = runs(rowp > 0, 3)
    cr = runs(colp > 0, 3)
    print(f'sheet {idx}: fg rows runs ({len(rr)}):', rr)
    print(f'sheet {idx}: fg col runs ({len(cr)}):', cr)
