"""Small pixel-art compositing engine (numpy only).

World units = sprite-sheet pixels. Backgrounds and effects are drawn on a coarser
block grid (BLK world px per block) so their pixel size matches the sprite art
blocks (~3.2 sheet px). The camera maps world -> screen with nearest-neighbour
sampling, so everything stays crisp while camera motion can be sub-pixel smooth.
"""
import json
import math
import os
import subprocess

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FR = os.path.join(ROOT, "frames")
BLK = 3

# ----------------------------------------------------------------------------- helpers

def sstep(a, b, x):
    t = min(max((x - a) / (b - a), 0.0), 1.0)
    return t * t * (3.0 - 2.0 * t)


def ease_out_back(t, k=1.7):
    t = min(max(t, 0.0), 1.0) - 1.0
    return 1.0 + t * t * ((k + 1.0) * t + k)


def ease_in_out(t):
    t = min(max(t, 0.0), 1.0)
    return 0.5 - 0.5 * math.cos(math.pi * t)


BAYER = (np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]], np.float32) + 0.5) / 16.0


def bayer(h, w):
    return np.tile(BAYER, (h // 4 + 1, w // 4 + 1))[:h, :w]


def up(a, k=BLK):
    return np.repeat(np.repeat(a, k, axis=0), k, axis=1)


def down(a, k=BLK):
    h, w = a.shape[0] // k, a.shape[1] // k
    a = a[:h * k, :w * k]
    return a.reshape(h, k, w, k, -1).mean(axis=(1, 3))


def box_blur(a, r):
    if r <= 0:
        return a
    k = 2 * r + 1
    p = np.pad(a, ((r, r), (0, 0), (0, 0)), mode="edge")
    c = np.cumsum(p, axis=0, dtype=np.float32)
    c = np.concatenate([np.zeros_like(c[:1]), c], axis=0)
    a = (c[k:] - c[:-k]) / k
    p = np.pad(a, ((0, 0), (r, r), (0, 0)), mode="edge")
    c = np.cumsum(p, axis=1, dtype=np.float32)
    c = np.concatenate([np.zeros_like(c[:, :1]), c], axis=1)
    return (c[:, k:] - c[:, :-k]) / k


def value_noise(h, w, cell, rng):
    gh, gw = h // cell + 2, w // cell + 2
    g = rng.random((gh, gw)).astype(np.float32)
    ys = np.arange(h) / cell
    xs = np.arange(w) / cell
    y0 = ys.astype(int)
    x0 = xs.astype(int)
    fy = ys - y0
    fx = xs - x0
    fy = fy * fy * (3 - 2 * fy)
    fx = fx * fx * (3 - 2 * fx)
    a = g[y0][:, x0]
    b = g[y0][:, x0 + 1]
    c = g[y0 + 1][:, x0]
    d = g[y0 + 1][:, x0 + 1]
    top = a + (b - a) * fx[None]
    bot = c + (d - c) * fx[None]
    return (top + (bot - top) * fy[:, None]).astype(np.float32)


def fbm(h, w, cell, octaves, rng, gain=0.5):
    tot = np.zeros((h, w), np.float32)
    amp, norm = 1.0, 0.0
    for o in range(octaves):
        tot += amp * value_noise(h, w, max(1, cell >> o), rng)
        norm += amp
        amp *= gain
    return tot / norm


def fbm1d(n, cell, octaves, rng):
    return fbm(1, n, cell, octaves, rng)[0]


def grad(t, stops):
    pos = np.array([s[0] for s in stops], np.float32)
    cols = np.array([s[1] for s in stops], np.float32)
    out = np.empty(t.shape + (3,), np.float32)
    for c in range(3):
        out[..., c] = np.interp(t, pos, cols[:, c])
    return out


def dgrad(t, stops, levels=12):
    """Banded + ordered-dithered gradient (classic pixel-art sky)."""
    h, w = t.shape
    q = np.floor(t * (levels - 1) + bayer(h, w)) / (levels - 1)
    return grad(np.clip(q, 0.0, 1.0), stops)


def gauss_smooth(d, sigma):
    if sigma <= 0:
        return d.copy()
    r = int(math.ceil(sigma * 3))
    k = np.exp(-0.5 * (np.arange(-r, r + 1) / sigma) ** 2)
    k /= k.sum()
    p = np.pad(d, ((r, r), (0, 0)), mode="edge")
    out = np.zeros_like(d)
    for i in range(d.shape[1]):
        out[:, i] = np.convolve(p[:, i], k, mode="valid")
    return out


# ----------------------------------------------------------------------------- layers

class Layer:
    """World-resolution RGBA layer (uint8) with a parallax factor."""

    def __init__(self, rgba_block, p, wx0, wy0):
        self.img = up(np.clip(rgba_block, 0, 255).astype(np.uint8))
        self.p = p
        self.wx0 = wx0  # world x of layer pixel 0 (at camera start)
        self.wy0 = wy0

    def draw(self, cv, ox, oy, cam_dx):
        shift = int(round(cam_dx * (1.0 - self.p)))
        H, W = cv.shape[:2]
        u0 = ox - shift - self.wx0
        v0 = oy - self.wy0
        lh, lw = self.img.shape[:2]
        cu0, cu1 = max(0, u0), min(lw, u0 + W)
        cv0, cv1 = max(0, v0), min(lh, v0 + H)
        if cu1 <= cu0 or cv1 <= cv0:
            return
        src = self.img[cv0:cv1, cu0:cu1].astype(np.float32)
        dst = cv[cv0 - v0:cv1 - v0, cu0 - u0:cu1 - u0]
        a = src[..., 3:4] / 255.0
        dst *= 1.0 - a
        dst += src[..., :3] * a


# ----------------------------------------------------------------------------- sprites

class Sprite:
    """Frames of one sequence, stabilised with the registration data (reg.json)."""

    def __init__(self, sheet, ids, mode="smooth", sigma=2.0, regkey="all"):
        reg = json.load(open(f"{FR}/s{sheet}/reg.json"))[regkey]
        id2k = {n: k for k, n in enumerate(reg["ids"])}
        d = np.array([[r[0], r[1]] for r in reg["reg"]], np.float32)
        g = np.zeros_like(d) if mode == "lock" else gauss_smooth(d, sigma)
        off = g - d
        box = reg["box"]
        self.hx0 = (box[0] + box[2]) / 2.0
        self.hy0 = box[1] + 3.0
        self.frames = {}
        for n in sorted(set(ids)):
            a = np.asarray(Image.open(f"{FR}/s{sheet}/{n:03d}.png"))
            gl = np.asarray(Image.open(f"{FR}/s{sheet}/{n:03d}_glow.png")) > 0
            ys, xs = np.nonzero(a[..., 3])
            y0, y1, x0, x1 = ys.min(), ys.max() + 1, xs.min(), xs.max() + 1
            k = id2k[n]
            al = a[y0:y1, x0:x1, 3].astype(np.float32) / 255.0
            self.frames[n] = dict(
                rgb=a[y0:y1, x0:x1, :3].astype(np.float32),
                al=al,
                glow=(gl[y0:y1, x0:x1] & (al > 0)).astype(np.float32),
                x0=int(x0), y0=int(y0), off=off[k], g=g[k],
                glow_amt=float((gl & (a[..., 3] > 0)).sum()),
            )

    def rect(self, n, wx, wy):
        f = self.frames[n]
        tx = int(round(wx - self.hx0 + f["off"][0])) + f["x0"]
        ty = int(round(wy - self.hy0 + f["off"][1])) + f["y0"]
        h, w = f["al"].shape
        return tx, ty, w, h

    def draw(self, cv, ox, oy, n, wx, wy, emis=None, mask_fn=None, alpha=1.0, tint=None, glow_gain=1.0):
        f = self.frames[n]
        tx, ty, w, h = self.rect(n, wx, wy)
        H, W = cv.shape[:2]
        x0, y0 = tx - ox, ty - oy
        cx0, cy0 = max(0, x0), max(0, y0)
        cx1, cy1 = min(W, x0 + w), min(H, y0 + h)
        if cx1 <= cx0 or cy1 <= cy0:
            return
        sx0, sy0 = cx0 - x0, cy0 - y0
        sx1, sy1 = sx0 + (cx1 - cx0), sy0 + (cy1 - cy0)
        a = f["al"][sy0:sy1, sx0:sx1] * alpha
        if mask_fn is not None:
            yy, xx = np.mgrid[cy0:cy1, cx0:cx1]
            a = a * mask_fn(xx + ox, yy + oy)
        rgb = f["rgb"][sy0:sy1, sx0:sx1]
        if tint is not None:
            rgb = rgb * np.asarray(tint, np.float32)
        dst = cv[cy0:cy1, cx0:cx1]
        dst *= 1.0 - a[..., None]
        dst += rgb * a[..., None]
        if emis is not None:
            emis[cy0:cy1, cx0:cx1] += rgb * (a * f["glow"][sy0:sy1, sx0:sx1] * glow_gain)[..., None]


# ----------------------------------------------------------------------------- particles

class Particles:
    def __init__(self):
        self.p = np.zeros((0, 2), np.float32)
        self.v = np.zeros((0, 2), np.float32)
        self.age = np.zeros(0, np.float32)
        self.life = np.zeros(0, np.float32)
        self.c0 = np.zeros((0, 3), np.float32)
        self.c1 = np.zeros((0, 3), np.float32)
        self.g = np.zeros(0, np.float32)
        self.drag = np.zeros(0, np.float32)
        self.trail = np.zeros(0, np.float32)

    def emit(self, p, v, life, c0, c1, g=0.0, drag=0.0, trail=0.0):
        n = len(p)
        if n == 0:
            return
        f = lambda x, shape: np.broadcast_to(np.asarray(x, np.float32), shape)
        self.p = np.concatenate([self.p, np.asarray(p, np.float32)])
        self.v = np.concatenate([self.v, np.asarray(v, np.float32)])
        self.age = np.concatenate([self.age, np.zeros(n, np.float32)])
        self.life = np.concatenate([self.life, f(life, (n,))])
        self.c0 = np.concatenate([self.c0, f(c0, (n, 3))])
        self.c1 = np.concatenate([self.c1, f(c1, (n, 3))])
        self.g = np.concatenate([self.g, f(g, (n,))])
        self.drag = np.concatenate([self.drag, f(drag, (n,))])
        self.trail = np.concatenate([self.trail, f(trail, (n,))])

    def update(self, dt):
        if len(self.p) == 0:
            return
        self.v[:, 1] += self.g * dt
        self.v *= (1.0 - self.drag * dt)[:, None]
        self.p += self.v * dt
        self.age += dt
        keep = self.age < self.life
        for k in ("p", "v", "age", "life", "c0", "c1", "g", "drag", "trail"):
            setattr(self, k, getattr(self, k)[keep])

    def draw(self, fx, ox, oy, gain=1.0):
        if len(self.p) == 0:
            return
        u = np.clip(self.age / self.life, 0, 1)[:, None]
        col = (self.c0 * (1 - u) + self.c1 * u) * (1.0 - u ** 2) * gain
        pts = [self.p]
        cols = [col]
        tr = self.trail > 0
        if tr.any():
            for s in (0.33, 0.66, 1.0):
                pts.append(self.p[tr] - self.v[tr] * self.trail[tr, None] * s)
                cols.append(col[tr] * (1.0 - 0.7 * s))
        plot(fx, ox, oy, np.concatenate(pts), np.concatenate(cols))


def plot(fx, ox, oy, pts, cols):
    """Additively plot world-space points into a block-resolution buffer."""
    if len(pts) == 0:
        return
    bx = np.floor((pts[:, 0] - ox) / BLK).astype(np.int64)
    by = np.floor((pts[:, 1] - oy) / BLK).astype(np.int64)
    hb, wb = fx.shape[:2]
    ok = (bx >= 0) & (by >= 0) & (bx < wb) & (by < hb)
    if not ok.any():
        return
    np.add.at(fx, (by[ok], bx[ok]), np.asarray(cols, np.float32)[ok] if np.ndim(cols) == 2 else cols)


# ----------------------------------------------------------------------------- renderer

class Renderer:
    def __init__(self, out_path, sw=1920, sh=1080, fps=60, preview=1.0, crf=16, preset="medium"):
        self.sw, self.sh = int(sw * preview), int(sh * preview)
        self.preview = preview
        self.fps = fps
        self.out_path = out_path
        cmd = ["ffmpeg", "-loglevel", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24",
               "-s", f"{self.sw}x{self.sh}", "-r", str(fps), "-i", "-",
               "-c:v", "libx264", "-preset", preset, "-crf", str(crf), "-tune", "animation", "-threads", "2",
               "-x264-params", "rc-lookahead=8:ref=3",
               "-pix_fmt", "yuv420p", "-movflags", "+faststart", out_path]
        self.proc = subprocess.Popen(cmd, stdin=subprocess.PIPE, bufsize=0) if out_path else None
        self.frames = 0

    def begin(self, cx, cy, S):
        """Allocate a world canvas covering the camera view; returns (cv, fx, emis, ox, oy)."""
        S = S * self.preview
        half_w = self.sw / (2 * S)
        half_h = self.sh / (2 * S)
        ox = int(math.floor((cx - half_w) / BLK)) * BLK - BLK
        oy = int(math.floor((cy - half_h) / BLK)) * BLK - BLK
        wb = int(math.ceil(2 * half_w / BLK)) + 3
        hb = int(math.ceil(2 * half_h / BLK)) + 3
        self._cam = (cx, cy, S, ox, oy)
        cv = np.zeros((hb * BLK, wb * BLK, 3), np.float32)
        fx = np.zeros((hb, wb, 3), np.float32)
        emis = np.zeros((hb * BLK, wb * BLK, 3), np.float32)
        return cv, fx, emis, ox, oy

    def finish(self, cv, fx, emis, bloom=0.9, bloom_r=(2, 5), fade=1.0, flash=0.0, flash_col=(255, 240, 210),
               shake=(0.0, 0.0), save_png=None):
        cx, cy, S, ox, oy = self._cam
        src = down(emis) + fx
        b1 = box_blur(box_blur(src, bloom_r[0]), bloom_r[0])
        b2 = box_blur(box_blur(src, bloom_r[1]), bloom_r[1])
        cv += up(fx + (b1 * 0.55 + b2 * 0.45) * bloom)
        # vignette / fade / flash at world resolution (much cheaper than at screen size)
        Hc, Wc = cv.shape[:2]
        vx = ((ox + np.arange(Wc, dtype=np.float32) + 0.5 - cx) * S) / (self.sw / 2)
        vy = ((oy + np.arange(Hc, dtype=np.float32) + 0.5 - cy) * S) / (self.sh / 2)
        r = np.sqrt(vx[None, :] ** 2 + vy[:, None] ** 2) / math.sqrt(2)
        vig = 1.0 - 0.42 * np.clip((r - 0.45) / 0.55, 0, 1) ** 1.6
        cv *= (vig * fade)[..., None]
        if flash > 0:
            cv += (np.asarray(flash_col, np.float32) - cv) * min(flash, 1.0)
        cv8 = np.clip(cv, 0, 255).astype(np.uint8)
        # nearest-neighbour camera gather (sub-pixel smooth position)
        cx += shake[0]
        cy += shake[1]
        X = (np.arange(self.sw, dtype=np.float32) + 0.5 - self.sw / 2) / S + cx - ox
        Y = (np.arange(self.sh, dtype=np.float32) + 0.5 - self.sh / 2) / S + cy - oy
        ix = np.clip(np.floor(X).astype(np.int64), 0, Wc - 1)
        iy = np.clip(np.floor(Y).astype(np.int64), 0, Hc - 1)
        out = cv8[iy][:, ix]
        if save_png:
            Image.fromarray(out).save(save_png)
        if self.proc:
            try:
                self.proc.stdin.write(out.tobytes())
            except BrokenPipeError:
                rc = self.proc.wait()
                raise RuntimeError(f"ffmpeg exited (rc={rc}) after {self.frames} frames")
        self.frames += 1
        return out

    def close(self):
        if self.proc:
            self.proc.stdin.close()
            self.proc.wait()
