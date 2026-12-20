"""Slice the 10x10 sprite sheets into clean RGBA frames without redrawing the art.

Techniques adapted from nb3-pixel-character-craft (extract_nb3_strip.py):
  - flood-fill background removal from the cell border (interior colors stay intact)
  - 1px fringe cleanup on the silhouette edge
  - drop specks and slivers from neighbouring cells
Additions for these sheets:
  - black-background sheets: the outline is very dark navy, separated from the
    black background by its blue channel
  - golden glow pixels are "unblended from black" (alpha = brightness) so the glow
    blends onto any new background instead of leaving a black box
"""
import json
import os
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CW, CH = 2048 / 10.0, 1638 / 10.0
PAD = 4  # transparent padding around every cell crop

SHEETS = {
    1: dict(kind="dark", navy=7),
    2: dict(kind="dark", navy=10),
    3: dict(kind="light"),
    4: dict(kind="light"),
}


def dilate(m):
    o = m.copy()
    o[1:] |= m[:-1]
    o[:-1] |= m[1:]
    o[:, 1:] |= m[:, :-1]
    o[:, :-1] |= m[:, 1:]
    return o


def dilate8(m):
    o = dilate(m)
    o[1:, 1:] |= m[:-1, :-1]
    o[1:, :-1] |= m[:-1, 1:]
    o[:-1, 1:] |= m[1:, :-1]
    o[:-1, :-1] |= m[1:, 1:]
    return o


def flood_from_border(passable):
    seed = np.zeros_like(passable)
    seed[0, :] = passable[0, :]
    seed[-1, :] = passable[-1, :]
    seed[:, 0] |= passable[:, 0]
    seed[:, -1] |= passable[:, -1]
    reach = seed
    while True:
        nxt = dilate(reach) & passable
        if nxt.sum() == reach.sum():
            return nxt
        reach = nxt


def label(mask):
    """8-connected component labels via iterative min propagation (numpy only)."""
    h, w = mask.shape
    big = np.int32(h * w + 1)
    lab = np.where(mask, np.arange(h * w, dtype=np.int32).reshape(h, w), big)
    while True:
        p = np.pad(lab, 1, constant_values=big)
        m = lab.copy()
        for dy in (0, 1, 2):
            for dx in (0, 1, 2):
                m = np.minimum(m, p[dy:dy + h, dx:dx + w])
        m = np.where(mask, m, big)
        if np.array_equal(m, lab):
            break
        lab = m
    return lab, big


def gold_mask(rgb):
    r, g, b = (rgb[..., i].astype(np.int16) for i in range(3))
    return (r > b + 22) & (g > b + 8) & (g * 100 > r * 42) & (b * 100 < r * 46) & (r > 30)


def clean_cell(rgb, kind, navy=8):
    r, g, b = (rgb[..., i].astype(np.int16) for i in range(3))
    mx = np.maximum(np.maximum(r, g), b)
    mn = np.minimum(np.minimum(r, g), b)
    if kind == "dark":
        rg = np.maximum(r, g)
        fg_c = (rg > 14) | (b - rg > navy) | (b > 28)
    else:
        fg_c = (mn < 232) | (mx - mn > 28)
    bg = flood_from_border(~fg_c)
    # Background colour enclosed by rings/arms (not reachable from the border):
    # remove big pockets, keep tiny ones (outline pinholes, eye whites, sparkle cores).
    if kind == "dark":
        pocket = ~fg_c & ~bg
    else:
        pocket = ~fg_c & ~bg & (mn > 238) & (mx - mn < 16)
    if pocket.any():
        plab, pbig = label(pocket)
        pids, pcounts = np.unique(plab[pocket], return_counts=True)
        for pid, pc in zip(pids, pcounts):
            if pc > (6 if kind == "dark" else 10):
                bg |= plab == pid
    fg = ~bg

    if kind == "light":
        # Fringe cleanup: pale, unsaturated pixels on the silhouette are JPEG/blend halo
        for _ in range(2):
            edge = fg & dilate(~fg)
            lum = (r * 3 + g * 6 + b) / 10
            halo = edge & (lum > 165) & (mx - mn < 45)
            fg &= ~halo
        # Blend pixels left on the edge are lighter than the outline: pull them to the
        # darkest neighbouring body colour so the silhouette stays crisp on dark scenes.
        edge = fg & dilate(~fg)
        lum = (r * 3 + g * 6 + b) / 10
        inner = fg & ~edge
        out = rgb.copy()
        ys, xs = np.nonzero(edge)
        for y, x in zip(ys, xs):
            y0, y1, x0, x1 = max(0, y - 1), y + 2, max(0, x - 1), x + 2
            sub_in = inner[y0:y1, x0:x1]
            if not sub_in.any():
                continue
            sl = lum[y0:y1, x0:x1].astype(np.float32)
            sl[~sub_in] = 1e9
            k = np.unravel_index(np.argmin(sl), sl.shape)
            if lum[y, x] - sl[k] > 45 and (mx[y, x] - mn[y, x]) < 60:
                out[y, x] = rgb[y0 + k[0], x0 + k[1]]
        rgb = out

    # Remove specks and slivers that belong to neighbouring cells
    lab, big = label(fg)
    ids, counts = np.unique(lab[fg], return_counts=True)
    if len(ids):
        main = counts.max()
        gm = gold_mask(rgb)
        h, w = fg.shape
        border = np.zeros_like(fg)
        border[:2, :] = border[-2:, :] = True
        border[:, :2] = border[:, -2:] = True
        for i, cnt in zip(ids, counts):
            comp = lab == i
            touches = (comp & border).any()
            is_gold = gm[comp].mean() > 0.5
            if touches and cnt < max(40, main * 0.12):
                fg &= ~comp
            elif cnt <= 3 and not is_gold:
                fg &= ~comp
            elif kind == "dark" and cnt < 14 and not is_gold and mx[comp].max() < 40:
                fg &= ~comp  # dark JPEG noise blobs

    alpha = np.where(fg, 255, 0).astype(np.uint8)
    rgb = rgb.copy()
    if kind == "dark":
        # Glow pixels: treat as light emitted over black -> alpha = brightness
        warm_dim = (mx < 90) & (r >= b) & (g * 100 >= r * 45)
        gm = (gold_mask(rgb) | warm_dim) & fg
        lum = mx.astype(np.float32)
        a = np.clip(lum / 200.0, 0.0, 1.0)
        a = np.where(gm, a, 1.0)
        # keep a solid core for bright effect lines so they stay crisp
        a = np.where(gm & (lum > 170), 1.0, a)
        un = np.clip(rgb.astype(np.float32) / np.maximum(a, 1e-3)[..., None], 0, 255)
        rgb = np.where(gm[..., None], un, rgb).astype(np.uint8)
        alpha = np.where(fg, np.round(a * 255), 0).astype(np.uint8)
        glow = gm
    else:
        pale_gold = (r > 200) & (g > 165) & (r - b > 40)
        glow = (gold_mask(rgb) | pale_gold) & fg
    rgba = np.dstack([rgb, alpha])
    rgba[alpha == 0] = 0
    return rgba, glow


def main():
    os.makedirs(os.path.join(ROOT, "frames"), exist_ok=True)
    only = [int(a) for a in sys.argv[1:]] or list(SHEETS)
    for idx in only:
        cfg = SHEETS[idx]
        sheet = np.asarray(Image.open(os.path.join(ROOT, "src", f"{idx}.jpg")).convert("RGB"))
        H, W = sheet.shape[:2]
        out_dir = os.path.join(ROOT, "frames", f"s{idx}")
        os.makedirs(out_dir, exist_ok=True)
        meta = []
        cw, ch = int(np.ceil(CW)) + 1, int(np.ceil(CH)) + 1
        for n in range(100):
            rr, cc = divmod(n, 10)
            x0, y0 = int(np.floor(cc * CW)), int(np.floor(rr * CH))
            x1, y1 = min(W, x0 + cw), min(H, y0 + ch)
            cell = sheet[y0:y1, x0:x1]
            rgba, glow = clean_cell(cell, cfg["kind"], cfg.get("navy", 8))
            canvas = np.zeros((ch + 2 * PAD, cw + 2 * PAD, 4), np.uint8)
            canvas[PAD:PAD + rgba.shape[0], PAD:PAD + rgba.shape[1]] = rgba
            gcan = np.zeros(canvas.shape[:2], np.uint8)
            gcan[PAD:PAD + glow.shape[0], PAD:PAD + glow.shape[1]] = glow * 255
            Image.fromarray(canvas, "RGBA").save(os.path.join(out_dir, f"{n:03d}.png"))
            Image.fromarray(gcan, "L").save(os.path.join(out_dir, f"{n:03d}_glow.png"))
            ys, xs = np.nonzero(canvas[..., 3] > 0)
            meta.append(dict(i=n, origin=[x0 - PAD, y0 - PAD],
                             bbox=[int(xs.min()), int(ys.min()), int(xs.max()), int(ys.max())] if len(xs) else None))
        with open(os.path.join(out_dir, "meta.json"), "w") as f:
            json.dump(dict(sheet=idx, kind=cfg["kind"], cell=[cw + 2 * PAD, ch + 2 * PAD], frames=meta), f)
        print(f"sheet {idx}: done")


if __name__ == "__main__":
    main()
