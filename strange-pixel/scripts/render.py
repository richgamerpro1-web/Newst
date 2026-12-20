#!/usr/bin/env python3
"""Render the three pixel-animation clips.

  python3 scripts/render.py portal|walk|spheres [--preview 0.5] [--png 30,120] [--out file.mp4]
"""
import argparse
import math
import os
import sys
import time

import numpy as np

from engine import (BLK, ROOT, Layer, Particles, Renderer, Sprite, box_blur, ease_in_out, ease_out_back,
                    plot, sstep, up)
from scenes import (Sky, bridge_deck, lantern, mist, pagoda, pine, rect, rgba, ridge, stone_path, sunset_world,
                    temple, void_bg)

FPS = 60
GY = 430  # world y of the ground line (feet)

GOLD = np.array([255, 196, 86], np.float32)
HOT = np.array([255, 240, 190], np.float32)
ORANGE = np.array([255, 140, 40], np.float32)
RED = np.array([200, 50, 14], np.float32)


# ----------------------------------------------------------------------------- shared helpers

def drawing(args, fi):
    """True if frame fi must be drawn/encoded (simulation always runs for every frame)."""
    if fi < args.f0 or fi >= args.f1:
        return False
    return not args.only or fi in args.only


def foot_rel(spr, ids):
    vals = []
    for n in ids:
        f = spr.frames[n]
        rows = np.nonzero((f["al"] > 0.5).any(axis=1))[0]
        vals.append(f["y0"] + rows.max() + f["off"][1] - spr.hy0)
    return float(np.median(vals))


def add_green_glow(spr):
    for f in spr.frames.values():
        r, g, b = f["rgb"][..., 0], f["rgb"][..., 1], f["rgb"][..., 2]
        f["green"] = ((g > r + 35) & (g > b + 15) & (f["al"] > 0.5)).astype(np.float32)


def draw_green(spr, emis, ox, oy, n, wx, wy, gain):
    f = spr.frames[n]
    if "green" not in f:
        return
    tx, ty, w, h = spr.rect(n, wx, wy)
    H, W = emis.shape[:2]
    x0, y0 = tx - ox, ty - oy
    if x0 < 0 or y0 < 0 or x0 + w > W or y0 + h > H:
        return
    emis[y0:y0 + h, x0:x0 + w] += f["rgb"] * (f["green"] * gain)[..., None]


def shadow(cv, ox, oy, x, y, rx, ry, k=0.55):
    bx0 = int(math.floor((x - rx - ox) / BLK)) - 1
    by0 = int(math.floor((y - ry - oy) / BLK)) - 1
    bx1 = int(math.ceil((x + rx - ox) / BLK)) + 1
    by1 = int(math.ceil((y + ry - oy) / BLK)) + 1
    hb, wb = cv.shape[0] // BLK, cv.shape[1] // BLK
    bx0, by0, bx1, by1 = max(0, bx0), max(0, by0), min(wb, bx1), min(hb, by1)
    if bx1 <= bx0 or by1 <= by0:
        return
    bx = (np.arange(bx0, bx1) + 0.5) * BLK + ox
    by = (np.arange(by0, by1) + 0.5) * BLK + oy
    m = (((bx[None, :] - x) / rx) ** 2 + ((by[:, None] - y) / ry) ** 2 <= 1.0).astype(np.float32)
    cv[by0 * BLK:by1 * BLK, bx0 * BLK:bx1 * BLK] *= (1.0 - (1.0 - k) * up(m))[..., None]


def glow_dot(fx, ox, oy, x, y, col, r=1):
    pts = []
    for dy in range(-r, r + 1):
        for dx in range(-r, r + 1):
            if dx * dx + dy * dy <= r * r:
                pts.append((x + dx * BLK, y + dy * BLK))
    plot(fx, ox, oy, np.array(pts, np.float32), np.repeat(np.asarray(col, np.float32)[None], len(pts), 0))


def heat_color(h):
    h = np.asarray(h, np.float32)[:, None]
    c = np.where(h > 0.66, HOT * ((h - 0.66) / 0.34) + ORANGE * (1 - (h - 0.66) / 0.34),
                 np.where(h > 0.33, ORANGE * ((h - 0.33) / 0.33) + RED * (1 - (h - 0.33) / 0.33), RED * (0.5 + h / 0.66)))
    return c


class Fireflies:
    def __init__(self, n, x0, x1, y0, y1, rng, col=(190, 255, 130)):
        self.b = np.c_[rng.uniform(x0, x1, n), rng.uniform(y0, y1, n)].astype(np.float32)
        self.ph = rng.random((n, 4)).astype(np.float32) * 6.28
        self.fq = rng.uniform(0.3, 0.9, (n, 3)).astype(np.float32)
        self.col = np.asarray(col, np.float32)

    def draw(self, fx, ox, oy, t, gain=1.0):
        p = self.b + np.c_[np.sin(t * self.fq[:, 0] + self.ph[:, 0]) * 30, np.cos(t * self.fq[:, 1] + self.ph[:, 1]) * 14]
        bl = np.clip(np.sin(t * self.fq[:, 2] * 2.2 + self.ph[:, 2]), 0, 1) ** 2
        plot(fx, ox, oy, p.astype(np.float32), (bl[:, None] * self.col * gain).astype(np.float32))


def make_layer(block_fn, p, cx0, travel, wy0, hb, view_w=966, margin=90):
    """Create a parallax layer wide enough for the camera travel (travel may be negative)."""
    lo = cx0 - view_w // 2 - margin + min(0.0, travel) * p
    hi = cx0 + view_w // 2 + margin + max(0.0, travel) * p
    wx0 = int(math.floor(lo / BLK)) * BLK
    wb = int(math.ceil((hi - wx0) / BLK)) + 2
    img, lights = block_fn(wb, hb, wx0)
    return Layer(img, p, wx0, wy0), lights


class LayerLights:
    """Point lights that live on a parallax layer (lantern, window glows)."""

    def __init__(self, layer, pts, col, size=1, flicker=0.15, rng=None):
        self.layer, self.col, self.size, self.flicker = layer, np.asarray(col, np.float32), size, flicker
        self.pts = pts
        self.ph = (rng.random(len(pts)) * 6.28) if rng is not None else np.zeros(len(pts))

    def draw(self, fx, ox, oy, cam_dx, t, gain=1.0):
        shift = int(round(cam_dx * (1.0 - self.layer.p)))
        for (pt, ph) in zip(self.pts, self.ph):
            bx, by = pt[0], pt[1]
            s = pt[2] if len(pt) > 2 else 1.0
            x = bx * BLK + 1.5 + self.layer.wx0 + shift
            y = by * BLK + 1.5 + self.layer.wy0
            fl = 1.0 - self.flicker + self.flicker * math.sin(t * 7.0 + ph) * math.sin(t * 3.1 + ph * 2)
            glow_dot(fx, ox, oy, x, y, self.col * s * fl * gain, r=self.size)


# ----------------------------------------------------------------------------- clip: WALK

def walk_shot_a(rng, cx0, travel, hb):
    wy0 = -3
    layers, lights = [], []
    sky = Sky(335, hb, [(0, (8, 6, 26)), (0.45, (26, 18, 62)), (0.78, (62, 40, 102)), (1.0, (100, 60, 120))],
              rng, moon=(256, 36, 11), wx0=-18, wy0=wy0)

    def far(wb, hb_, wx0):
        img, _ = ridge(wb, hb_, 110, 30, 60, 4, rng, (46, 34, 90), (86, 66, 140), shade=8)
        m = mist(wb, hb_, 102, 128, (130, 100, 180), rng, 0.6)
        a = m[..., 3:4] / 255.0
        img[..., :3] = img[..., :3] * (1 - a) + m[..., :3] * a
        img[..., 3] = np.maximum(img[..., 3], m[..., 3])
        return img, []

    def mid(wb, hb_, wx0):
        img, top = ridge(wb, hb_, 126, 14, 50, 3, rng, (30, 22, 64), (56, 44, 104), shade=6)
        pts = []
        for bx in range(int(rng.integers(20, 60)), wb - 20, int(rng.integers(90, 130))):
            pagoda(img, bx, int(top[bx]) + 2, int(rng.integers(3, 5)), int(rng.integers(13, 18)),
                   (24, 18, 50), (18, 14, 40), (255, 190, 100), rng, pts)
        return img, pts

    def near(wb, hb_, wx0):
        img = rgba(hb_, wb)
        x = int(rng.integers(0, 30))
        while x < wb:
            pine(img, x, 135, int(rng.integers(20, 40)), (16, 14, 38))
            x += int(rng.integers(9, 28))
        return img, []

    def ground(wb, hb_, wx0):
        img = stone_path(wb, hb_, 134, rng, (64, 56, 94), (32, 26, 52), (98, 88, 134), (22, 40, 58), (40, 70, 82))
        pts = []
        x = int(rng.integers(10, 40))
        while x < wb - 8:
            lantern(img, x, 137, (74, 66, 102), (255, 210, 130), pts)
            x += int(rng.integers(75, 110))
        return img, pts

    def front(wb, hb_, wx0):
        img = rgba(hb_, wb)
        x = int(rng.integers(0, 60))
        while x < wb:
            w = int(rng.integers(5, 12))
            for k in range(w):
                hh = int(rng.integers(2, 7))
                rect(img, x + k, hb_ - hh, x + k + 1, hb_, (10, 12, 26))
            x += int(rng.integers(40, 90))
        return img, []

    for fn, p in ((far, 0.08), (mid, 0.25), (near, 0.55), (ground, 1.0), (front, 1.25)):
        L, pts = make_layer(fn, p, cx0, travel, wy0, hb)
        layers.append(L)
        if pts:
            if fn is mid:
                lights.append(LayerLights(L, pts, (120, 80, 30), size=0, flicker=0.05, rng=rng))
            else:
                lights.append(LayerLights(L, pts, (255, 170, 80), size=2, flicker=0.12, rng=rng))
    return sky, layers, lights


def walk_shot_b(rng, cx0, travel, hb):
    wy0 = -3
    layers, lights = [], []
    sky = Sky(335, hb, [(0, (8, 12, 36)), (0.5, (26, 40, 90)), (0.8, (60, 86, 146)), (1.0, (110, 130, 178))],
              rng, moon=(90, 44, 17), wx0=-18, wy0=wy0, n_stars=120)

    def far(wb, hb_, wx0):
        img, _ = ridge(wb, hb_, 118, 44, 70, 5, rng, (54, 66, 124), (150, 168, 222), snow=(92, (196, 206, 238)), shade=10)
        return img, []

    def mist1(wb, hb_, wx0):
        return mist(wb, hb_, 108, 140, (150, 170, 220), rng, 0.8), []

    def mid(wb, hb_, wx0):
        img, _ = ridge(wb, hb_, 134, 22, 45, 4, rng, (34, 42, 92), (70, 88, 150), shade=8)
        return img, []

    def mist2(wb, hb_, wx0):
        return mist(wb, hb_, 132, 172, (120, 140, 200), rng, 0.9), []

    def deck(wb, hb_, wx0):
        img = bridge_deck(wb, hb_, 144, rng, (92, 62, 54), (132, 94, 72), (30, 20, 26), (70, 48, 44), (52, 36, 36))
        pts = []
        x = int(rng.integers(20, 50))
        while x < wb - 4:
            # hanging lamps on railing posts
            rect(img, x, 128, x + 2, 132, (52, 36, 36))
            rect(img, x, 132, x + 2, 134, (255, 200, 120))
            pts.append((x + 1, 133))
            x += int(rng.integers(80, 120))
        return img, pts

    for fn, p in ((far, 0.06), (mist1, 0.1), (mid, 0.22), (mist2, 0.4), (deck, 1.0)):
        L, pts = make_layer(fn, p, cx0, travel, wy0, hb)
        layers.append(L)
        if pts:
            lights.append(LayerLights(L, pts, (255, 170, 80), size=2, flicker=0.12, rng=rng))
    return sky, layers, lights


def clip_walk(R, args):
    rng = np.random.default_rng(7)
    S = 2.0
    cy = 270.0
    hb = 183
    # --- sprites
    wr_ids = list(range(50, 82)) + list(range(54, 82)) * 8
    wl_ids = list(range(0, 45)) + list(range(7, 45)) * 6
    spr_r = Sprite(4, sorted(set(wr_ids)), mode="lock", regkey="walk_right")
    spr_l = Sprite(4, sorted(set(wl_ids)), mode="lock", regkey="walk_left")
    add_green_glow(spr_r)
    add_green_glow(spr_l)
    fr_r = foot_rel(spr_r, sorted(spr_r.frames))
    fr_l = foot_rel(spr_l, sorted(spr_l.frames))

    TA, TB = 6.4, 6.0
    vA, vB = 86.0, 96.0
    xA0, xB0 = 380.0, 600.0
    cxA0, cxB0 = xA0 + 100, xB0 - 100
    skyA, layA, litA = walk_shot_a(np.random.default_rng(11), cxA0, vA * TA, hb)
    skyB, layB, litB = walk_shot_b(np.random.default_rng(23), cxB0, -vB * TB, hb)
    ffA = Fireflies(70, cxA0 - 500, cxA0 + vA * TA + 500, 230, 420, rng)
    snow_rng = np.random.default_rng(5)
    snow = Particles()

    total = TA + TB
    nfr = int(round(total * FPS))
    t_start = time.time()
    if args.info:
        print(nfr)
        return
    for fi in range(nfr):
        t = fi / FPS
        # --- simulation (every frame, so any segment renders identically)
        if t >= TA:
            cxb = (xB0 - vB * (t - TA)) - 100
            k = snow_rng.poisson(2.2)
            if k:
                px = cxb + snow_rng.uniform(-560, 560, k)
                snow.emit(np.c_[px, np.full(k, -10.0)], np.c_[snow_rng.uniform(-14, 6, k), snow_rng.uniform(28, 55, k)],
                          snow_rng.uniform(9, 14, k), (150, 160, 190), (120, 130, 170))
            snow.update(1.0 / FPS)
        if not drawing(args, fi):
            continue
        if t < TA:
            lt = t
            x = xA0 + vA * lt
            cx = x + 100
            cam_dx = cx - cxA0
            cv, fx, emis, ox, oy = R.begin(cx, cy, S)
            skyA.frame(t).draw(cv, ox, oy, cam_dx)
            for L in layA[:-1]:
                L.draw(cv, ox, oy, cam_dx)
            for lt_ in litA:
                lt_.draw(fx, ox, oy, cam_dx, t)
            n = wr_ids[int(lt * 30) % len(wr_ids)]
            wy = GY - fr_r
            shadow(cv, ox, oy, x - 4, GY + 2, 34, 6)
            spr_r.draw(cv, ox, oy, n, x, wy, emis=emis)
            draw_green(spr_r, emis, ox, oy, n, x, wy, 0.5)
            layA[-1].draw(cv, ox, oy, cam_dx)
            ffA.draw(fx, ox, oy, t)
            fade = sstep(0.0, 0.7, t) * (1.0 - sstep(TA - 0.45, TA, t))
        else:
            lt = t - TA
            x = xB0 - vB * lt
            cx = x - 100
            cam_dx = cx - cxB0
            cv, fx, emis, ox, oy = R.begin(cx, cy, S)
            skyB.frame(t).draw(cv, ox, oy, cam_dx)
            for L in layB:
                L.draw(cv, ox, oy, cam_dx)
            for lt_ in litB:
                lt_.draw(fx, ox, oy, cam_dx, t)
            n = wl_ids[int(lt * 13) % len(wl_ids)]
            wy = GY - fr_l
            shadow(cv, ox, oy, x + 4, GY + 2, 34, 6)
            spr_l.draw(cv, ox, oy, n, x, wy, emis=emis)
            draw_green(spr_l, emis, ox, oy, n, x, wy, 0.5)
            snow.draw(fx, ox, oy)
            fade = sstep(TA, TA + 0.55, t) * (1.0 - sstep(total - 0.6, total, t))
        png = None
        if args.png_dir is not None:
            png = os.path.join(args.png_dir, f"walk_{fi:04d}.png")
        R.finish(cv, fx, emis, bloom=1.0, fade=fade, save_png=png)
        if fi % 60 == 0:
            el = time.time() - t_start
            print(f"walk {fi}/{nfr}  {el:.0f}s", flush=True)


# ----------------------------------------------------------------------------- clip: PORTAL

def courtyard(rng):
    hb, wb = 183, 323
    wy0, wx0 = -3, -3
    sky = Sky(wb, hb, [(0, (8, 6, 26)), (0.45, (26, 18, 62)), (0.78, (62, 40, 102)), (1.0, (100, 60, 120))],
              rng, moon=(212, 30, 10), wx0=wx0, wy0=wy0)
    stat = rgba(hb, wb)
    lights = []
    far, _ = ridge(wb, hb, 112, 30, 60, 4, rng, (46, 34, 90), (86, 66, 140), shade=8)
    mid, _ = ridge(wb, hb, 128, 12, 40, 3, rng, (30, 22, 64), (56, 44, 104), shade=6)
    m = mist(wb, hb, 104, 130, (130, 100, 180), rng, 0.6)
    for L in (far, m, mid):
        a = L[..., 3:4] / 255.0
        stat[..., :3] = stat[..., :3] * (1 - a) + L[..., :3] * a
        stat[..., 3] = np.maximum(stat[..., 3], L[..., 3])
    trees = rgba(hb, wb)
    for x in (6, 18, 31, 44, 64, 300, 312):
        pine(trees, x, 135, int(rng.integers(26, 42)), (16, 14, 38))
    temple(trees, 222, 318, 135, rng, (44, 26, 54), (26, 18, 44), (70, 40, 70), (255, 176, 96), lights)
    gr = stone_path(wb, hb, 134, rng, (64, 56, 94), (32, 26, 52), (98, 88, 134), (22, 40, 58), (40, 70, 82))
    lant = []
    lantern(gr, 50, 137, (74, 66, 102), (255, 210, 130), lant)
    lantern(gr, 196, 137, (74, 66, 102), (255, 210, 130), lant)
    for L in (trees, gr):
        a = L[..., 3:4] / 255.0
        stat[..., :3] = stat[..., :3] * (1 - a) + L[..., :3] * a
        stat[..., 3] = np.maximum(stat[..., 3], L[..., 3])
    other = sunset_world(wb, hb, 134, rng)
    return sky, Layer(stat, 1.0, wx0, wy0), Layer(other, 1.0, wx0, wy0), lights, lant


class PortalFX:
    def __init__(self, rng, n=1400):
        self.th0 = rng.random(n).astype(np.float32) * 6.2832
        self.rj = rng.normal(0, 1, n).astype(np.float32)
        self.heat = rng.random(n).astype(np.float32) ** 0.7
        self.spd = rng.uniform(4.0, 6.5, n).astype(np.float32)
        self.ph = rng.random(n).astype(np.float32) * 6.28
        self.sparks = Particles()
        self.rng = rng

    def ring(self, fx, ox, oy, PX, PY, rx, ry, t, s, inten=1.0):
        if s <= 0.005:
            return
        n = int(len(self.th0) * min(1.0, 0.25 + s))
        th = self.th0[:n] + t * self.spd[:n]
        rr = 1.0 + 0.04 * self.rj[:n] + 0.025 * np.sin(t * 11 + self.ph[:n])
        flick = 0.65 + 0.35 * np.sin(t * 23 + self.ph[:n] * 3)
        col = heat_color(self.heat[:n]) * (flick * inten * 0.42)[:, None]
        pts, cols = [], []
        for k, lag in enumerate((0.0, 0.05, 0.10, 0.16)):
            a = th - lag
            pts.append(np.c_[PX + rx * s * rr * np.cos(a), PY + ry * s * rr * np.sin(a)])
            cols.append(col * (1.0 - 0.28 * k))
        # inner molten glow band
        m = n // 3
        a = self.th0[:m] * 1.7 + t * 2.0
        rr2 = 0.9 + 0.08 * np.abs(np.sin(self.ph[:m] + t * 3))
        pts.append(np.c_[PX + rx * s * rr2 * np.cos(a), PY + ry * s * rr2 * np.sin(a)])
        cols.append(np.repeat((ORANGE * 0.10 * inten)[None], m, 0))
        plot(fx, ox, oy, np.concatenate(pts).astype(np.float32), np.concatenate(cols).astype(np.float32))

    def spray(self, PX, PY, rx, ry, s, inten=1.0, rate=950.0):
        """Emit sparks thrown tangentially off the spinning ring (simulation only)."""
        if s <= 0.005:
            return
        k = self.rng.poisson(rate / FPS * (0.4 + s) * inten)
        if k:
            a = self.rng.random(k) * 6.2832
            px = PX + rx * s * np.cos(a)
            py = PY + ry * s * np.sin(a)
            tx, ty = -rx * np.sin(a), ry * np.cos(a)
            tn = np.sqrt(tx ** 2 + ty ** 2) + 1e-6
            nx, ny = np.cos(a), np.sin(a)
            sp = self.rng.uniform(140, 340, k)
            out = self.rng.uniform(10, 70, k)
            vx = tx / tn * sp + nx * out
            vy = ty / tn * sp + ny * out
            h = self.rng.random(k)
            self.sparks.emit(np.c_[px, py], np.c_[vx, vy], self.rng.uniform(0.25, 0.75, k),
                             heat_color(np.clip(h * 0.4 + 0.6, 0, 1)) * 0.95, RED * 0.45, g=520.0, drag=1.1, trail=0.03)

    def burst(self, PX, PY, rx, ry, k=160, spd=(120, 420)):
        """Sparks thrown off the ring circumference (tangential + outward)."""
        a = self.rng.random(k) * 6.2832
        px, py = PX + rx * np.cos(a), PY + ry * np.sin(a)
        sp = self.rng.uniform(*spd, k)
        tx, ty = -np.sin(a), np.cos(a)
        vx = tx * sp + np.cos(a) * sp * 0.5
        vy = ty * sp + np.sin(a) * sp * 0.5
        self.sparks.emit(np.c_[px, py], np.c_[vx, vy], self.rng.uniform(0.3, 0.8, k),
                         HOT * 0.55, RED * 0.4, g=420.0, drag=1.2, trail=0.03)

    def update(self):
        self.sparks.update(1.0 / FPS)

    def draw(self, fx, ox, oy):
        self.sparks.draw(fx, ox, oy)


def clip_portal(R, args):
    rng = np.random.default_rng(3)
    sky, stat, other, tlights, lant = courtyard(np.random.default_rng(31))
    wr_ids = list(range(50, 82)) + list(range(54, 82)) * 4
    spr_w = Sprite(4, sorted(set(wr_ids)), mode="lock", regkey="walk_right")
    add_green_glow(spr_w)
    frw = foot_rel(spr_w, sorted(spr_w.frames))
    spr_l = Sprite(3, list(range(100)), mode="smooth", sigma=1.5)
    add_green_glow(spr_l)
    frl = foot_rel(spr_l, range(0, 4))

    PX, PY, RX, RY = 300.0, GY - 100.0, 60.0, 108.0
    portal = PortalFX(np.random.default_rng(9))
    motes = Particles()
    mrng = np.random.default_rng(13)

    T_WALK0, T_CUT = 3.0, 6.9
    v = 86.0
    x0 = 238.0
    T_LEV0 = T_CUT + 0.1
    T_END = 14.2

    def portal_scale(t):
        if t < 0.6:
            return 0.0
        if t < 1.5:
            return 0.07 * ease_in_out((t - 0.6) / 0.9)
        if t < 2.7:
            return 0.07 + 0.93 * ease_out_back((t - 1.5) / 1.2, 1.4)
        if t < 5.3:
            return 1.0
        if t < 6.2:
            u = (t - 5.3) / 0.9
            return max(0.0, 1.0 - ease_in_out(u) ** 1.4)
        return 0.0

    lev_glow_max = max(f["glow_amt"] for f in spr_l.frames.values()) + 1.0
    nfr = int(round(T_END * FPS))
    t_start = time.time()
    burst_done = False
    closed_burst = False
    other_cv = None
    if args.info:
        print(nfr)
        return

    def lev_frame(t):
        lt = t - T_LEV0
        if lt < 0:
            return 0
        if lt < 5.0:
            return min(99, int(lt * 20))
        k = int((lt - 5.0) * 12) % 36
        return 99 - (k if k < 18 else 35 - k)

    x_end = x0 + v * (T_CUT - T_WALK0)
    for fi in range(nfr):
        t = fi / FPS
        # --- simulation (every frame, deterministic for segmented rendering)
        if t < T_CUT:
            s = portal_scale(t)
            inten = 1.0 + 0.8 * (1.0 - sstep(1.5, 2.9, t)) * (t > 1.4)
            if s > 0.0:
                portal.spray(PX, PY, RX, RY, s, inten=inten)
            if t >= 1.5 and not burst_done:
                portal.burst(PX, PY, RX * 0.25, RY * 0.25, k=70, spd=(160, 460))
                burst_done = True
            if t >= 6.15 and not closed_burst:
                portal.burst(PX, PY, RX * 0.12, RY * 0.12, k=80, spd=(180, 480))
                closed_burst = True
            portal.update()
        else:
            n = lev_frame(t)
            power = min(1.0, spr_l.frames[n]["glow_amt"] / (lev_glow_max * 0.6))
            k = mrng.poisson(1.6 * power + 0.15)
            if k:
                px = x_end + mrng.normal(0, 38, k)
                py = GY - mrng.uniform(0, 26, k)
                motes.emit(np.c_[px, py], np.c_[mrng.normal(0, 8, k), -mrng.uniform(24, 60, k)],
                           mrng.uniform(1.2, 2.6, k), GOLD * 0.9, (120, 60, 20), g=-6.0, drag=0.2)
            motes.update(1.0 / FPS)
        if not drawing(args, fi):
            continue
        flash = 0.0
        if t < T_CUT:
            cv, fx, emis, ox, oy = R.begin(480.0, 270.0, 2.0)
            sky.frame(t).draw(cv, ox, oy, 0.0)
            stat.draw(cv, ox, oy, 0.0)
            rx, ry = RX * max(s, 1e-3), RY * max(s, 1e-3)
            if s > 0.02:
                # other world seen through the portal (camera is static in this shot)
                if other_cv is None or other_cv.shape != cv.shape:
                    other_cv = np.zeros_like(cv)
                    other.draw(other_cv, ox, oy, 0.0)
                x0_ = max(0, int(PX - rx - ox) - 2)
                x1_ = min(cv.shape[1], int(PX + rx - ox) + 3)
                y0_ = max(0, int(PY - ry - oy) - 2)
                y1_ = min(cv.shape[0], int(PY + ry - oy) + 3)
                yy, xx = np.mgrid[y0_:y1_, x0_:x1_]
                inside = ((xx + ox + 0.5 - PX) / (rx * 0.96)) ** 2 + ((yy + oy + 0.5 - PY) / (ry * 0.96)) ** 2 <= 1.0
                sub = cv[y0_:y1_, x0_:x1_]
                sub[inside] = other_cv[y0_:y1_, x0_:x1_][inside]
            for (bx, by, gain) in tlights:
                glow_dot(fx, ox, oy, bx * BLK + 1.5 - 3, by * BLK + 1.5 - 3, np.array([255, 150, 60], np.float32) * 0.5 * gain, r=2)
            for (bx, by) in lant:
                fl = 0.9 + 0.1 * math.sin(t * 8 + bx)
                glow_dot(fx, ox, oy, bx * BLK + 1.5 - 3, by * BLK + 1.5 - 3, np.array([255, 170, 80], np.float32) * fl, r=2)
            # Strange walks out of the portal
            if t >= T_WALK0:
                lt = t - T_WALK0
                x = x0 + v * lt
                n = wr_ids[int(lt * 30) % len(wr_ids)]
                wy = GY - frw

                def mask_fn(xw, yw, rx=rx, ry=ry, s=s):
                    vis = xw >= PX
                    if s > 0.02:
                        vis = vis | ((((xw + 0.5 - PX) / (rx * 0.96)) ** 2 + ((yw + 0.5 - PY) / (ry * 0.96)) ** 2) <= 1.0)
                    return vis.astype(np.float32)

                if x - 20 > PX:
                    shadow(cv, ox, oy, x - 4, GY + 2, 34, 6)
                spr_w.draw(cv, ox, oy, n, x, wy, emis=emis, mask_fn=mask_fn)
                draw_green(spr_w, emis, ox, oy, n, x, wy, 0.5)
            if s > 0.0:
                portal.ring(fx, ox, oy, PX, PY, RX, RY, t, s, inten=inten)
            portal.draw(fx, ox, oy)
            fade = sstep(0.0, 0.7, t)
            if t > T_CUT - 0.12:
                flash = sstep(T_CUT - 0.12, T_CUT, t) * 0.85
            bloom = 0.9
        else:
            x = x_end
            cv, fx, emis, ox, oy = R.begin(x, 316.0, 3.0)
            sky.frame(t).draw(cv, ox, oy, 0.0)
            stat.draw(cv, ox, oy, 0.0)
            for (bx, by) in lant:
                fl = 0.9 + 0.1 * math.sin(t * 8 + bx)
                glow_dot(fx, ox, oy, bx * BLK + 1.5 - 3, by * BLK + 1.5 - 3, np.array([255, 170, 80], np.float32) * fl, r=2)
            for (bx, by, gain) in tlights:
                glow_dot(fx, ox, oy, bx * BLK + 1.5 - 3, by * BLK + 1.5 - 3, np.array([255, 150, 60], np.float32) * 0.5 * gain, r=2)
            n = lev_frame(t)
            power = min(1.0, spr_l.frames[n]["glow_amt"] / (lev_glow_max * 0.6))
            cv *= 1.0 - 0.22 * power
            wy = GY - frl
            pool = power * (0.8 + 0.2 * math.sin(t * 5))
            if pool > 0.02:
                a = np.linspace(0, 6.2832, 90, endpoint=False)
                for rr in (0.5, 0.75, 1.0):
                    pts = np.c_[x + 52 * rr * np.cos(a), GY + 2 + 9 * rr * np.sin(a)]
                    plot(fx, ox, oy, pts.astype(np.float32), np.repeat((GOLD * 0.10 * pool)[None], len(pts), 0))
            shadow(cv, ox, oy, x, GY + 2, 30 + 10 * power, 5, k=0.6)
            spr_l.draw(cv, ox, oy, n, x, wy, emis=emis, glow_gain=0.5)
            draw_green(spr_l, emis, ox, oy, n, x, wy, 0.6 + 0.4 * math.sin(t * 4) ** 2)
            motes.draw(fx, ox, oy)
            fade = 1.0 - sstep(T_END - 0.8, T_END, t)
            flash = (1.0 - sstep(T_CUT, T_CUT + 0.35, t)) * 0.85
            bloom = 0.9 + 0.2 * power
        png = None
        if args.png_dir is not None:
            png = os.path.join(args.png_dir, f"portal_{fi:04d}.png")
        R.finish(cv, fx, emis, bloom=bloom, fade=fade, flash=flash, save_png=png)
        if fi % 60 == 0:
            print(f"portal {fi}/{nfr}  {time.time() - t_start:.0f}s", flush=True)


# ----------------------------------------------------------------------------- clip: SPHERES

GLYPHS = [np.array(g, bool) for g in (
    [[1, 1, 1], [1, 0, 0], [1, 1, 1]], [[1, 0, 1], [0, 1, 0], [1, 0, 1]], [[0, 1, 0], [1, 1, 1], [0, 1, 0]],
    [[1, 1, 0], [0, 1, 0], [0, 1, 1]], [[1, 0, 0], [1, 1, 1], [0, 0, 1]], [[1, 1, 1], [0, 1, 0], [0, 1, 0]],
    [[0, 1, 1], [0, 1, 0], [1, 1, 0]], [[1, 0, 1], [1, 1, 1], [0, 1, 0]])]


def circle_pts(cx, cy, r, step=1.1):
    n = max(12, int(2 * math.pi * r / step))
    a = np.linspace(0, 2 * math.pi, n, endpoint=False)
    return np.c_[cx + r * np.cos(a), cy + r * np.sin(a)]


def line_pts(x0, y0, x1, y1, step=1.1):
    n = max(2, int(math.hypot(x1 - x0, y1 - y0) / step))
    u = np.linspace(0, 1, n)
    return np.c_[x0 + (x1 - x0) * u, y0 + (y1 - y0) * u]


def mandala(fx, ox, oy, cx, cy, R, t, inten, col=GOLD):
    if inten <= 0.01:
        return
    pts, w = [], []

    def add(p, k):
        pts.append(p)
        w.append(np.full(len(p), k, np.float32))

    add(circle_pts(cx, cy, R), 1.0)
    add(circle_pts(cx, cy, R * 0.86), 0.8)
    add(circle_pts(cx, cy, R * 0.56), 0.75)
    add(circle_pts(cx, cy, R * 0.34), 0.6)
    rot = t * 0.35
    for k in range(48):
        a = rot + k * 2 * math.pi / 48
        r0 = R * (0.93 if k % 4 else 0.88)
        add(line_pts(cx + r0 * math.cos(a), cy + r0 * math.sin(a), cx + R * math.cos(a), cy + R * math.sin(a)), 0.7)
    rot2 = -t * 0.5
    for sq in (0.0, math.pi / 4):
        c = [(cx + R * 0.56 * math.cos(rot2 + sq + j * math.pi / 2), cy + R * 0.56 * math.sin(rot2 + sq + j * math.pi / 2)) for j in range(4)]
        for j in range(4):
            add(line_pts(*c[j], *c[(j + 1) % 4]), 0.6)
    rot3 = t * 0.8
    star = [(cx + R * 0.34 * math.cos(rot3 + j * 2 * math.pi / 8), cy + R * 0.34 * math.sin(rot3 + j * 2 * math.pi / 8)) for j in range(8)]
    for j in range(8):
        add(line_pts(*star[j], *star[(j + 3) % 8]), 0.45)
    # runes between the outer rings
    rr = R * 0.715
    nr = 20
    for k in range(nr):
        a = -t * 0.25 + k * 2 * math.pi / nr
        gx, gy = cx + rr * math.cos(a), cy + rr * math.sin(a)
        gl = GLYPHS[k % len(GLYPHS)]
        ys, xs = np.nonzero(gl)
        add(np.c_[gx + (xs - 1) * BLK, gy + (ys - 1) * BLK], 0.9)
    P = np.concatenate(pts).astype(np.float32)
    W = np.concatenate(w)
    plot(fx, ox, oy, P, (W[:, None] * col[None] * inten).astype(np.float32))


def clip_spheres(R, args):
    S = 3.0
    CX, CY = 320.0, 182.0
    hb, wb = 126, 220
    rng = np.random.default_rng(17)
    stars = Sky(wb, hb, None, np.random.default_rng(2), n_stars=150, star_h=1.0, wx0=-6, wy0=-6,
                base=void_bg(wb, hb, rng))
    s1 = Sprite(1, list(range(100)), mode="smooth", sigma=2.0)
    s2 = Sprite(2, list(range(100)), mode="smooth", sigma=3.0)
    add_green_glow(s1)
    add_green_glow(s2)
    g1 = np.array([s1.frames[n]["glow_amt"] for n in range(100)])
    g2 = np.array([s2.frames[n]["glow_amt"] for n in range(100)])
    gmax = max(g1.max(), g2.max())

    # time map: (start_time, sprite, frame_list, fps)
    seg = []
    t0 = 0.35
    for frames, fps in ((range(0, 20), 14), (range(20, 70), 18), (range(70, 82), 15), (range(82, 100), 15)):
        seg.append((t0, s1, list(frames), fps))
        t0 += len(frames) / fps
    T_S2 = t0
    seg.append((t0, s2, list(range(100)), 18))
    t0 += 100 / 18
    T_HOLD = t0
    T_FLASH = T_HOLD + 2.2
    T_END = T_FLASH + 1.3

    def pick(t):
        if t < seg[0][0]:
            return s1, 0
        if t >= T_HOLD:
            k = int((t - T_HOLD) * 14) % 40
            return s2, 99 - (k if k < 20 else 39 - k)
        cur = seg[0]
        for sg in seg:
            if t >= sg[0]:
                cur = sg
        st, spr, frames, fps = cur
        i = min(len(frames) - 1, int((t - st) * fps))
        return spr, frames[i]

    beam_t = seg[2][0] + (78 - 70) / 15.0
    proj = Particles()
    motes = Particles()
    embers = Particles()
    mrng = np.random.default_rng(21)
    shake_rng = np.random.default_rng(4)
    glow_s = 0.0
    nfr = int(round(T_END * FPS))
    t_start = time.time()
    beam_fired = False
    if args.info:
        print(nfr)
        return
    for fi in range(nfr):
        t = fi / FPS
        spr, n = pick(t)
        amt = spr.frames[n]["glow_amt"] / gmax
        glow_s += (amt - glow_s) * 0.12
        bob = 2.5 * math.sin(2 * math.pi * t / 2.8)
        sh = (0.0, 0.0)
        if beam_t <= t < beam_t + 0.45:
            a = 3.2 * (1 - (t - beam_t) / 0.45) ** 2
            sh = (shake_rng.uniform(-a, a), shake_rng.uniform(-a, a))
        skip = not drawing(args, fi)
        if not skip:
            cv, fx, emis, ox, oy = R.begin(CX, CY + 0.6 * math.sin(t * 0.9), S)
            stars.frame(t).draw(cv, ox, oy, 0.0)
        else:
            ox = oy = 0
        # ambient embers
        k = mrng.poisson(0.9)
        if k:
            embers.emit(np.c_[CX + mrng.uniform(-330, 330, k), np.full(k, CY + 200.0)],
                        np.c_[mrng.normal(0, 6, k), -mrng.uniform(18, 40, k)], mrng.uniform(5, 9, k),
                        (90, 60, 150), (40, 30, 90))
        embers.update(1.0 / FPS)
        # orbiting golden motes when the spell is active
        k = mrng.poisson(3.2 * glow_s)
        if k:
            a = mrng.random(k) * 6.2832
            r = mrng.uniform(70, 110, k)
            px, py = CX + r * np.cos(a), CY + r * np.sin(a)
            sp = mrng.uniform(40, 90, k)
            motes.emit(np.c_[px, py], np.c_[-np.sin(a) * sp + np.cos(a) * 12, np.cos(a) * sp + np.sin(a) * 12],
                       mrng.uniform(0.8, 1.6, k), GOLD, (140, 70, 20), drag=0.3)
        motes.update(1.0 / FPS)
        wy = CY - 75 + bob
        if beam_t <= t < beam_t + 0.4 and spr is s1:
            f = spr.frames[n]
            ys_, xs_ = np.nonzero(f["glow"] > 0)
            if len(xs_):
                sel = xs_ > xs_.max() - 8
                tx_, ty_, _, _ = spr.rect(n, CX, wy)
                bx, by = tx_ + xs_.max() - 4.0, ty_ + ys_[sel].mean()
                k = 16 if not beam_fired else 9
                beam_fired = True
                proj.emit(np.c_[np.full(k, bx) + mrng.uniform(-4, 4, k), np.full(k, by) + mrng.normal(0, 3.5, k)],
                          np.c_[mrng.uniform(650, 1050, k), mrng.normal(0, 22, k)], mrng.uniform(0.3, 0.6, k),
                          HOT * 1.5, ORANGE * 0.8, drag=0.3, trail=0.035)
        proj.update(1.0 / FPS)
        if skip:
            continue
        mandala(fx, ox, oy, CX, CY, 168.0, t, 0.05 + 0.32 * glow_s)
        embers.draw(fx, ox, oy, gain=1.0)
        spr.draw(cv, ox, oy, n, CX, wy, emis=emis, glow_gain=0.7)
        draw_green(spr, emis, ox, oy, n, CX, wy, 0.6)
        motes.draw(fx, ox, oy)
        proj.draw(fx, ox, oy)
        flash = 0.0
        if beam_t <= t < beam_t + 0.3:
            flash = 0.22 * (1 - (t - beam_t) / 0.3)
        if t >= T_FLASH - 0.25:
            flash = max(flash, sstep(T_FLASH - 0.25, T_FLASH, t) * 0.9)
        fade = sstep(0.0, 0.8, t) * (1.0 - sstep(T_FLASH, T_END, t))
        png = None
        if args.png_dir is not None:
            png = os.path.join(args.png_dir, f"spheres_{fi:04d}.png")
        R.finish(cv, fx, emis, bloom=0.95 + 0.25 * glow_s, fade=fade, flash=flash, flash_col=(255, 236, 190),
                 shake=sh, save_png=png)
        if fi % 60 == 0:
            print(f"spheres {fi}/{nfr}  {time.time() - t_start:.0f}s", flush=True)


# ----------------------------------------------------------------------------- main

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("clip", choices=["walk", "portal", "spheres"])
    ap.add_argument("--preview", type=float, default=1.0)
    ap.add_argument("--png", default="")
    ap.add_argument("--out", default="")
    ap.add_argument("--crf", type=int, default=16)
    ap.add_argument("--preset", default="fast")
    ap.add_argument("--f0", type=int, default=0, help="first frame to render (inclusive)")
    ap.add_argument("--f1", type=int, default=10 ** 9, help="last frame to render (exclusive)")
    ap.add_argument("--info", action="store_true", help="print the clip frame count and exit")
    args = ap.parse_args()
    args.only = set(int(x) for x in args.png.split(",") if x) if args.png else None
    args.png_dir = os.path.join(ROOT, "work", "png") if args.png else None
    if args.png_dir:
        os.makedirs(args.png_dir, exist_ok=True)
    out = None if (args.png or args.info) else (args.out or os.path.join(ROOT, "out", f"{args.clip}.mp4"))
    R = Renderer(out, preview=args.preview, crf=args.crf, preset=args.preset)
    t0 = time.time()
    {"walk": clip_walk, "portal": clip_portal, "spheres": clip_spheres}[args.clip](R, args)
    R.close()
    if not args.info:
        print(f"done {args.clip}: {R.frames} frames in {time.time() - t0:.1f}s -> {out}", flush=True)


if __name__ == "__main__":
    main()
