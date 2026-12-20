"""Measure per-frame head position (template tracking) and foot baseline.

Writes frames/s{n}/track.json with raw positions; used by the renderer to remove
frame-to-frame jitter (the AI-generated cells are not perfectly registered).
"""
import json
import os
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def load(idx, n):
    a = np.asarray(Image.open(f"{ROOT}/frames/s{idx}/{n:03d}.png")).astype(np.float32)
    g = np.asarray(Image.open(f"{ROOT}/frames/s{idx}/{n:03d}_glow.png")) > 0
    return a, g


def body_mask(a, g):
    return (a[..., 3] > 200) & ~g


def head_box(a, g, hw=22, hh=36):
    m = body_mask(a, g)
    H, W = m.shape
    cols = m[:, W // 4: 3 * W // 4]
    rows = np.nonzero(cols.sum(axis=1) >= 4)[0]
    y_top = int(rows.min())
    ys, xs = np.nonzero(m[y_top:y_top + 24])
    cx = int(np.median(xs))
    return cx, y_top


def match(prev, cur, pbox, search=10):
    """Find (dx, dy) so that cur patch at pbox+(dx,dy) best matches prev patch at pbox."""
    x0, y0, x1, y1 = pbox
    P = prev[y0:y1, x0:x1]
    pa = P[..., 3] > 128
    best, bd = None, (0, 0)
    H, W = cur.shape[:2]
    for dy in range(-search, search + 1):
        for dx in range(-search, search + 1):
            X0, Y0, X1, Y1 = x0 + dx, y0 + dy, x1 + dx, y1 + dy
            if X0 < 0 or Y0 < 0 or X1 > W or Y1 > H:
                continue
            C = cur[Y0:Y1, X0:X1]
            ca = C[..., 3] > 128
            union = pa | ca
            n = union.sum()
            if n == 0:
                continue
            inter = pa & ca
            cost = np.logical_xor(pa, ca).sum() * 120.0
            if inter.any():
                cost += np.abs(P[inter, :3] - C[inter, :3]).sum(axis=1).sum() / 3.0
            cost = cost / n + 0.2 * (abs(dx) + abs(dy))
            if best is None or cost < best:
                best, bd = cost, (dx, dy)
    return bd, best


def track(idx, seqs):
    meta = json.load(open(f"{ROOT}/frames/s{idx}/meta.json"))
    out = {}
    for name, ids in seqs.items():
        frames = [load(idx, n) for n in ids]
        cx, ytop = head_box(*frames[0])
        hw, hh = 20, 30
        pos = [(float(cx), float(ytop))]
        costs = [0.0]
        for k in range(1, len(ids)):
            px, py = pos[-1]
            box = (int(px) - hw, int(py) - 3, int(px) + hw, int(py) + hh)
            (dx, dy), c = match(frames[k - 1][0], frames[k][0], box)
            pos.append((px + dx, py + dy))
            costs.append(round(float(c), 1))
        feet = []
        for a, g in frames:
            m = a[..., 3] > 128
            ys = np.nonzero(m.any(axis=1))[0]
            feet.append(int(ys.max()))
        out[name] = dict(ids=ids, head=pos, cost=costs, foot=feet)
        print(f"sheet {idx} {name}: head x {min(p[0] for p in pos):.0f}..{max(p[0] for p in pos):.0f}, "
              f"y {min(p[1] for p in pos):.0f}..{max(p[1] for p in pos):.0f}; max cost {max(costs):.1f}")
    json.dump(out, open(f"{ROOT}/frames/s{idx}/track.json", "w"))


if __name__ == "__main__":
    which = [int(a) for a in sys.argv[1:]] or [1, 2, 3, 4]
    for idx in which:
        if idx == 4:
            track(4, {"walk_left": list(range(0, 50)), "walk_right": list(range(50, 100))})
        else:
            track(idx, {"all": list(range(100))})
