"""Direct (non-chained) sub-pixel head registration against a reference frame."""
import json, os, sys
import numpy as np
from PIL import Image
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

def load(idx, n):
    a = np.asarray(Image.open(f"{ROOT}/frames/s{idx}/{n:03d}.png")).astype(np.float32)
    g = np.asarray(Image.open(f"{ROOT}/frames/s{idx}/{n:03d}_glow.png")) > 0
    a = a.copy(); a[g, 3] = 0  # ignore glow/effect pixels when matching
    return a

def cost_at(P, pa, cur, X0, Y0):
    h, w = pa.shape
    C = cur[Y0:Y0 + h, X0:X0 + w]
    if C.shape[:2] != (h, w):
        return 1e9
    ca = C[..., 3] > 128
    union = pa | ca
    n = union.sum()
    if n == 0:
        return 1e9
    inter = pa & ca
    cost = np.logical_xor(pa, ca).sum() * 120.0
    if inter.any():
        cost += np.abs(P[inter, :3] - C[inter, :3]).sum() / 3.0
    return cost / n

def register(ref, box, cur, guess, search):
    x0, y0, x1, y1 = box
    P = ref[y0:y1, x0:x1]; pa = P[..., 3] > 128
    gx, gy = guess
    best = (1e18, 0, 0)
    costs = {}
    for dy in range(gy - search, gy + search + 1):
        for dx in range(gx - search, gx + search + 1):
            c = cost_at(P, pa, cur, x0 + dx, y0 + dy)
            costs[(dx, dy)] = c
            if c < best[0]:
                best = (c, dx, dy)
    c, dx, dy = best
    def sub(cm, c0, cp):
        den = cm - 2 * c0 + cp
        return 0.0 if den <= 1e-6 else float(np.clip(0.5 * (cm - cp) / den, -0.5, 0.5))
    def get(ddx, ddy):
        k = (dx + ddx, dy + ddy)
        return costs[k] if k in costs else cost_at(P, pa, cur, x0 + k[0], y0 + k[1])
    sx = sub(get(-1, 0), c, get(1, 0))
    sy = sub(get(0, -1), c, get(0, 1))
    return dx + sx, dy + sy, c, (dx, dy)

def run(idx, name, ids, search=6):
    fr = [load(idx, n) for n in ids]
    ref = fr[0]
    m = ref[..., 3] > 128
    H, W = m.shape
    rows = np.nonzero(m[:, W // 4:3 * W // 4].sum(axis=1) >= 4)[0]
    ytop = int(rows.min())
    ys, xs = np.nonzero(m[ytop:ytop + 24])
    cx = int(np.median(xs))
    box = (cx - 20, ytop - 3, cx + 20, ytop + 30)
    res = []
    prev = (0, 0)
    for k, cur in enumerate(fr):
        dx, dy, c, ip = register(ref, box, cur, prev, search)
        res.append((round(dx, 2), round(dy, 2), round(c, 1)))
        prev = ip
    return dict(ids=ids, box=box, reg=res)

if __name__ == "__main__":
    out = {}
    for idx in [int(a) for a in sys.argv[1:]] or [1, 2, 3, 4]:
        seqs = {"walk_left": list(range(50)), "walk_right": list(range(50, 100))} if idx == 4 else {"all": list(range(100))}
        out = {}
        for name, ids in seqs.items():
            r = run(idx, name, ids)
            out[name] = r
            print(f"s{idx} {name} dx:", ' '.join(f'{v[0]:+.1f}' for v in r['reg']))
            print(f"s{idx} {name} dy:", ' '.join(f'{v[1]:+.1f}' for v in r['reg']))
            print(f"s{idx} {name} c :", ' '.join(f'{v[2]:.0f}' for v in r['reg']))
        json.dump(out, open(f"{ROOT}/frames/s{idx}/reg.json", "w"))
