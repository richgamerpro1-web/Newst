"""Procedural pixel-art backgrounds, drawn on the block grid (1 block = BLK world px)."""
import math

import numpy as np

from engine import BLK, Layer, bayer, dgrad, fbm, fbm1d


def rgba(h, w):
    return np.zeros((h, w, 4), np.float32)


def put(img, mask, col, a=255.0):
    img[mask, :3] = col
    img[mask, 3] = a


def rect(img, x0, y0, x1, y1, col):
    h, w = img.shape[:2]
    x0, x1 = max(0, int(x0)), min(w, int(x1))
    y0, y1 = max(0, int(y0)), min(h, int(y1))
    if x1 > x0 and y1 > y0:
        img[y0:y1, x0:x1, :3] = col
        img[y0:y1, x0:x1, 3] = 255


def disc_mask(h, w, cx, cy, r, ry=None):
    ry = r if ry is None else ry
    yy, xx = np.ogrid[0:h, 0:w]
    return ((xx + 0.5 - cx) / r) ** 2 + ((yy + 0.5 - cy) / ry) ** 2 <= 1.0


# ----------------------------------------------------------------------------- sky

class Sky:
    """Screen-locked sky with dithered gradient, moon and twinkling stars."""

    def __init__(self, wb, hb, stops, rng, n_stars=170, star_h=0.7, moon=None, wx0=0, wy0=0, base=None):
        if base is not None:
            self.base = base.astype(np.float32).copy()
        else:
            t = np.repeat(np.linspace(0, 1, hb, dtype=np.float32)[:, None], wb, 1)
            self.base = np.concatenate([dgrad(t, stops, 14), np.full((hb, wb, 1), 255, np.float32)], axis=2)
        self.wb, self.hb = wb, hb
        n = n_stars
        self.sx = rng.integers(0, wb, n)
        self.sy = (rng.random(n) ** 1.6 * hb * star_h).astype(int)
        self.sb = rng.random(n) ** 2.2 * 150 + 40
        self.sph = rng.random(n) * 6.28
        self.sfr = rng.random(n) * 2.5 + 0.8
        self.big = rng.random(n) < 0.07
        if moon:
            self._moon(*moon, rng=rng)
        self.layer = Layer(self.base, 0.0, wx0, wy0)

    def _moon(self, mx, my, mr, rng):
        h, w = self.hb, self.wb
        yy, xx = np.mgrid[0:h, 0:w]
        d = np.sqrt((xx + 0.5 - mx) ** 2 + (yy + 0.5 - my) ** 2)
        halo = np.clip(1.0 - (d - mr) / (mr * 2.6), 0, 1) ** 2
        q = np.floor(halo * 5 + bayer(h, w)) / 5.0
        self.base[..., :3] += q[..., None] * np.array([34, 30, 58], np.float32)
        disc = d <= mr
        self.base[disc, :3] = (236, 230, 204)
        shade = disc & ((xx + 0.5 - (mx - mr * 0.45)) ** 2 + (yy + 0.5 - (my - mr * 0.2)) ** 2 > (mr * 1.05) ** 2)
        self.base[shade, :3] = (206, 198, 182)
        for _ in range(7):
            a = rng.random() * 6.28
            rr = rng.random() * mr * 0.7
            cr = rng.random() * mr * 0.18 + 0.8
            c = disc_mask(h, w, mx + math.cos(a) * rr, my + math.sin(a) * rr, cr) & disc
            self.base[c, :3] = (214, 206, 186)

    def frame(self, t):
        img = self.base.copy()
        tw = 0.55 + 0.45 * np.sin(self.sph + t * self.sfr)
        b = (self.sb * tw)[:, None] * np.array([0.9, 0.92, 1.0], np.float32)
        np.add.at(img, (self.sy, self.sx), np.concatenate([b, np.zeros((len(b), 1), np.float32)], 1))
        bi = self.big
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            yy = np.clip(self.sy[bi] + dy, 0, self.hb - 1)
            xx = np.clip(self.sx[bi] + dx, 0, self.wb - 1)
            np.add.at(img, (yy, xx), np.concatenate([b[bi] * 0.45, np.zeros((bi.sum(), 1), np.float32)], 1))
        self.layer.img = np.repeat(np.repeat(np.clip(img, 0, 255).astype(np.uint8), BLK, 0), BLK, 1)
        return self.layer


# ----------------------------------------------------------------------------- terrain

def ridge(wb, hb, base, amp, cell, octaves, rng, col, rim, snow=None, shade=0.0):
    img = rgba(hb, wb)
    top = (base - amp * fbm1d(wb, cell, octaves, rng)).astype(int)
    yy = np.arange(hb)[:, None]
    mask = yy >= top[None, :]
    c = np.asarray(col, np.float32)
    img[mask, :3] = c
    img[mask, 3] = 255
    if shade:
        depth = np.clip((yy - top[None, :]) / 30.0, 0, 1)
        q = np.floor(depth * 3 + bayer(hb, wb)) / 3.0
        img[..., :3] -= (q * shade)[..., None] * mask[..., None]
    if snow is not None:
        line, scol = snow
        s = mask & (yy < top[None, :] + 3 + (line - top[None, :]).clip(0, 6) // 2) & (top[None, :] < line)
        img[s, :3] = scol
    edge = mask & (yy <= top[None, :])
    img[edge, :3] = rim
    return img, top


def pine(img, cx, base, h, col):
    """Layered conifer silhouette: overlapping triangular tiers, widest at the bottom."""
    rect(img, cx, base - 4, cx + 1, base + 1, col)
    tiers = max(3, h // 9)
    top = base - h
    body = h - 3
    for i in range(tiers):
        ty0 = top + (i * body) // (tiers + 1)
        ty1 = top + ((i + 2) * body) // (tiers + 1)
        for y in range(ty0, ty1):
            frac = (y - ty0) / max(1, ty1 - ty0 - 1)
            half = int(round(frac * (2.2 + i * 1.6)))
            rect(img, cx - half, y, cx + half + 1, y + 1, col)
    rect(img, cx, top - 1, cx + 1, top, col)


def pagoda(img, cx, base, tiers, w0, wall, roof, win, rng, lights):
    y = base
    w = w0
    for i in range(tiers):
        wh = max(3, 7 - i)
        rect(img, cx - w // 2, y - wh, cx + w // 2 + 1, y, wall)
        if rng.random() < 0.8:
            for wx in range(cx - w // 2 + 2, cx + w // 2 - 1, 3):
                if rng.random() < 0.55:
                    rect(img, wx, y - wh + 2, wx + 1, y - 1, win)
                    lights.append((wx, y - wh + 2))
        y -= wh
        rw = w + 8
        for r in range(3):
            rect(img, cx - rw // 2 + r, y - r - 1, cx + rw // 2 - r + 1, y - r, roof)
        rect(img, cx - rw // 2 - 1, y - 2, cx - rw // 2 + 1, y - 1, roof)
        rect(img, cx + rw // 2, y - 2, cx + rw // 2 + 2, y - 1, roof)
        y -= 3
        w = max(5, w - 3)
    rect(img, cx, y - 5, cx + 1, y, roof)


def lantern(img, cx, base, stone, light, lights):
    rect(img, cx - 2, base - 2, cx + 3, base, stone)
    rect(img, cx - 1, base - 6, cx + 2, base - 2, stone)
    rect(img, cx - 2, base - 9, cx + 3, base - 6, stone)
    rect(img, cx - 1, base - 8, cx + 2, base - 7, light)
    rect(img, cx - 3, base - 10, cx + 4, base - 9, stone)
    rect(img, cx - 1, base - 11, cx + 2, base - 10, stone)
    lights.append((cx, base - 8))


def stone_path(wb, hb, top, rng, base_col, mortar, hi, grass, grass_hi, dark_bottom=0.55):
    img = rgba(hb, wb)
    img[top:, :, :3] = base_col
    img[top:, :, 3] = 255
    y = top + 2
    row = 0
    while y < hb:
        rh = 3 + row // 2
        x = -int(rng.integers(0, 8))
        while x < wb:
            sw = int(rng.integers(6, 11)) + row
            v = rng.normal(0, 7, 3).clip(-12, 12)
            col = np.asarray(base_col, np.float32) + v.mean() + v * 0.3
            rect(img, x + 1, y + 1, x + sw, y + rh, col)
            rect(img, x + 1, y + 1, x + sw, y + 2, np.asarray(hi, np.float32) + v.mean())
            x += sw
        rect(img, 0, y, wb, y + 1, mortar)
        for xx in range(0, wb):
            pass
        y += rh
        row += 1
    # vertical depth shading
    yy = np.arange(hb)[:, None]
    depth = np.clip((yy - top) / max(1, hb - top), 0, 1)
    q = np.floor(depth * 4 + bayer(hb, wb)) / 4.0
    img[..., :3] *= (1.0 - dark_bottom * q)[..., None] * (yy >= top)[..., None] + (yy < top)[..., None]
    # grass edge
    rect(img, 0, top, wb, top + 2, grass)
    for x in range(wb):
        hgt = int(rng.integers(0, 4))
        if hgt:
            rect(img, x, top - hgt, x + 1, top, grass if rng.random() < 0.7 else grass_hi)
    return img


def bridge_deck(wb, hb, top, rng, plank, plank_hi, gap, rail, post):
    img = rgba(hb, wb)
    th = 7
    x = 0
    while x < wb:
        pw = int(rng.integers(3, 5))
        v = rng.normal(0, 6)
        rect(img, x, top, x + pw - 1, top + th, np.asarray(plank, np.float32) + v)
        rect(img, x, top, x + pw - 1, top + 1, np.asarray(plank_hi, np.float32) + v)
        rect(img, x + pw - 1, top, x + pw, top + th, gap)
        x += pw
    rect(img, 0, top + th, wb, top + th + 2, gap)
    # support beams under the deck
    for bx in range(0, wb, 26):
        rect(img, bx, top + th + 2, bx + 2, hb, post)
        for k in range(0, hb - top - th, 2):
            yy = top + th + 2 + k
            xx = bx + 2 + k // 2
            rect(img, xx, yy, xx + 1, yy + 1, post)
    # railing (back)
    for px in range(4, wb, 18):
        rect(img, px, top - 12, px + 2, top, post)
        rect(img, px, top - 13, px + 2, top - 12, plank_hi)
    rect(img, 0, top - 11, wb, top - 10, rail)
    rect(img, 0, top - 6, wb, top - 5, rail)
    return img


def mist(wb, hb, y0, y1, col, rng, amount=0.5):
    img = rgba(hb, wb)
    n = fbm(hb, wb, 24, 4, rng)
    yy = np.arange(hb)[:, None]
    band = np.clip(1.0 - np.abs((yy - (y0 + y1) / 2) / ((y1 - y0) / 2)), 0, 1)
    d = np.clip(band * (0.35 + n) * amount, 0, 1)
    q = np.floor(d * 4 + bayer(hb, wb)) / 4.0
    img[..., :3] = col
    img[..., 3] = q * 120
    return img


def temple(img, x0, x1, base, rng, wall, roof, trim, door, lights):
    h = 34
    rect(img, x0 + 4, base - h, x1 - 4, base, wall)
    for px in range(x0 + 6, x1 - 6, 10):
        rect(img, px, base - h, px + 2, base, trim)
    # big doorway glow
    dc = (x0 + x1) // 2
    rect(img, dc - 6, base - 20, dc + 6, base, door)
    lights.append((dc, base - 10, 2.0))
    for k in range(4):
        wx = x0 + 10 + k * ((x1 - x0 - 20) // 4)
        if abs(wx - dc) > 10:
            rect(img, wx, base - 26, wx + 3, base - 20, door)
            lights.append((wx + 1, base - 23, 0.6))
    # curved roof
    ry = base - h
    for r in range(8):
        rect(img, x0 - 6 + r, ry - r - 1, x1 + 6 - r, ry - r, roof)
    rect(img, x0 - 8, ry - 3, x0 - 4, ry - 1, roof)
    rect(img, x1 + 4, ry - 3, x1 + 8, ry - 1, roof)
    rect(img, x0 + 2, ry - 9, x1 - 2, ry - 8, trim)


def sunset_world(wb, hb, ground_top, rng):
    t = np.repeat(np.linspace(0, 1, hb, dtype=np.float32)[:, None], wb, 1)
    stops = [(0.0, (70, 44, 128)), (0.35, (186, 92, 140)), (0.6, (250, 150, 110)), (0.8, (255, 206, 140)), (1.0, (255, 226, 170))]
    img = np.concatenate([dgrad(t, stops, 14), np.full((hb, wb, 1), 255, np.float32)], 2)
    sun_x, sun_y = wb * 0.31, ground_top - 15
    yy, xx = np.mgrid[0:hb, 0:wb]
    d = np.sqrt((xx - sun_x) ** 2 + (yy - sun_y) ** 2)
    halo = np.clip(1 - (d - 8) / 34.0, 0, 1) ** 2
    q = np.floor(halo * 5 + bayer(hb, wb)) / 5
    img[..., :3] += q[..., None] * np.array([40, 30, 10], np.float32)
    img[d <= 8, :3] = (255, 234, 186)
    for base, amp, col, rim in ((ground_top - 8, 30, (150, 70, 110), (200, 110, 130)),
                                (ground_top - 2, 18, (104, 44, 84), (150, 70, 100))):
        r, _ = ridge(wb, hb, base, amp, 40, 4, rng, col, rim)
        m = r[..., 3] > 0
        img[m, :3] = r[m, :3]
    g = stone_path(wb, hb, ground_top, rng, (176, 108, 96), (120, 64, 66), (214, 150, 120),
                   (150, 110, 70), (196, 150, 90), dark_bottom=0.35)
    m = g[..., 3] > 0
    img[m, :3] = g[m, :3]
    return img


def void_bg(wb, hb, rng):
    yy, xx = np.mgrid[0:hb, 0:wb].astype(np.float32)
    r = np.sqrt(((xx - wb / 2) / (wb / 2)) ** 2 + ((yy - hb / 2) / (hb / 2)) ** 2)
    t = np.clip(1 - r / 1.25, 0, 1)
    stops = [(0.0, (5, 3, 16)), (0.4, (16, 8, 40)), (0.75, (34, 14, 66)), (1.0, (52, 22, 88))]
    img = dgrad(t, stops, 12)
    n1 = fbm(hb, wb, 40, 5, rng)
    n2 = fbm(hb, wb, 28, 4, rng)
    neb = np.clip((n1 - 0.42) * 2.6, 0, 1)
    q = np.floor(neb * 5 + bayer(hb, wb)) / 5
    tint = np.where((n2 > 0.5)[..., None], np.array([30, 70, 96], np.float32), np.array([96, 30, 110], np.float32))
    img += q[..., None] * tint * 0.75
    out = np.concatenate([img, np.full((hb, wb, 1), 255, np.float32)], 2)
    return out
