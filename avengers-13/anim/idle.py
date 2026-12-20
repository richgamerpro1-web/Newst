"""Idle loops for the 13 avengers-13 sprites, sprite-forge rules (one direction, from the original pose).

stand : breathing. Everything above one "sink row" (picked automatically as the most uniform row in a leg band)
        drops 1px for part of the loop; feet stay planted, no seams.
float : the whole sprite bobs on a sine (amp px).
lag   : colour+region masks (hair, cape, wings, claw hand) follow the body one beat late (max 1px relative).
sat   : detached satellites (a drone) float on their own phase.
front : static front layer (lightning / chaos energy) that does not breathe; body holes under it are filled from
        the nearest body pixel on the row. Detached front pieces crackle (each visible ~3/4 of the loop).
flame : flame columns grow/shrink 1px per frame (redrawn tip), alpha-pulse: glow alpha breathes,
swap  : colour swaps on chosen frames (gauntlet glow pulse), blink: eye pixels -> lid/lash colours for one frame.
Only colours already in the sprite are used (alpha-pulse changes alpha of glow pixels only).

python3 idle.py [name ...]
"""
import json
import math
import sys
from pathlib import Path
import numpy as np
from PIL import Image
from scipy import ndimage
from spriteforge import Sprite, export

ROOT = Path(__file__).parent
N, MS = 16, 110


def rgbmask(a, rgbs, box=None, tol=0):
    m = np.zeros(a.shape[:2], bool)
    for c in rgbs:
        m |= (np.abs(a[..., :3].astype(int) - np.array(c)).max(axis=2) <= tol)
    m &= a[..., 3] > 0
    return m & boxmask(a, box) if box else m


def boxmask(a, box):
    x0, x1, y0, y1 = box
    m = np.zeros(a.shape[:2], bool)
    m[y0:y1 + 1, x0:x1 + 1] = True
    return m


def pred(a, f, box=None):
    r, g, b, al = (a[..., i].astype(int) for i in range(4))
    m = f(r, g, b, al) & (al > 0)
    return m & boxmask(a, box) if box else m


# ---------------------------------------------------------------- per-character configs
CYAN = lambda r, g, b, al: (g > 150) & (b > 150) & (r < g - 30)
PINK = lambda r, g, b, al: (r > 150) & (b > 90) & (g < 120)
SEMI = lambda r, g, b, al: (al > 0) & (al < 255)

CONFIGS = {
    "captain-america": dict(mode="stand", band=(45, 51), mid=(31, 39),
        lag=[lambda a: boxmask(a, (5, 12, 30, 38)) & (a[..., 3] > 0)],                 # hanging fist
        blink=dict(top=[(20, 17), (21, 17)], bottom=[(21, 18), (22, 18)], lid=(196, 115, 104), lash=(102, 43, 38))),
    "black-panther": dict(mode="stand", band=(37, 44), mid=(24, 34),
        lag=[lambda a: boxmask(a, (28, 35, 22, 28)) & (a[..., 3] > 0)]),            # raised claw hand
    "hawkeye": dict(mode="stand", band=(39, 46), mid=(22, 30),
        lag=[lambda a: boxmask(a, (10, 16, 14, 20)) & (a[..., 3] > 0)],                # arrows in the quiver
        blink=dict(top=[(23, 19), (24, 19)], bottom=[(24, 20), (25, 20)], lid=(196, 115, 104), lash=(104, 57, 65))),
    "hulk": dict(mode="stand", band=(48, 60), mid=(26, 44),
        lag=[lambda a: rgbmask(a, [(0, 38, 0), (41, 61, 41)], (27, 45, 6, 12)),         # hair
             lambda a: boxmask(a, (8, 16, 32, 35)) & (a[..., 3] > 0),                  # left fist
             lambda a: boxmask(a, (40, 47, 33, 40)) & (a[..., 3] > 0)]),               # right fist
    "thor": dict(mode="stand", band=(47, 55), mid=(26, 42),
        front=lambda a: pred(a, CYAN) | pred(a, SEMI),
        blink=dict(top=[(33, 19), (34, 19)], bottom=[(32, 20), (33, 20)], lid=(196, 115, 104), lash=(106, 61, 69))),
    "black-widow": dict(mode="stand", band=(43, 50), mid=(26, 42),
        lag=[lambda a: rgbmask(a, [(93, 4, 55), (145, 42, 58), (48, 7, 59)], (10, 34, 6, 20))],   # hair
        blink=dict(top=[], bottom=[(18, 21), (19, 21)], lid=(255, 205, 168), lash=(104, 57, 65)),
        swap=dict(pairs=[((157, 255, 250), (130, 154, 206))], frames=[6, 7, 8])),             # Widow's Bite pulse, once per loop
    "scarlet-witch": dict(mode="stand", band=(44, 54), mid=(33, 43),
        front=lambda a: pred(a, PINK) | pred(a, SEMI),
        lag=[lambda a: pred(a, lambda r, g, b, al: (r > 80) & (r < 200) & (g < 70) & (b < 60), (12, 40, 10, 30))],
        blink=dict(top=[(30, 28), (31, 28)], bottom=[(31, 29), (32, 29)], lid=(196, 115, 104), lash=(104, 57, 65))),
    "iron-man": dict(mode="stand", band=(26, 33), mid=(17, 24),
        flame=lambda a: pred(a, lambda r, g, b, al: (r > 240) & (g > 190), (14, 29, 39, 43))),   # jets under fist/foot
    "iron-man-standing": dict(mode="stand", band=(45, 51), mid=(31, 39),
        lag=[lambda a: boxmask(a, (5, 12, 30, 38)) & (a[..., 3] > 0),                 # left fist
             lambda a: boxmask(a, (27, 34, 30, 38)) & (a[..., 3] > 0)],                # right fist
        swap=dict(pairs=[((134, 255, 252), (255, 255, 255))], frames=[6, 7, 8])),     # arc reactor + eyes flare
    "vision": dict(mode="float", amp=2,
        lag=[lambda a: pred(a, lambda r, g, b, al: (r > g) & (b < 120) & ~((r > 150) & (g < 60)), (6, 46, 34, 52))]),  # cape hem
    "falcon": dict(mode="float", amp=2,
        lag=[lambda a: boxmask(a, (0, 21, 18, 39)) & (a[..., 3] > 0),                  # left wing, outer half
             lambda a: boxmask(a, (53, 79, 15, 39)) & (a[..., 3] > 0)],                # right wing, outer half
        sat=dict(box=(46, 70, 6, 19), amp=2, phase=2.2)),                             # Redwing drone
    "war-machine": dict(mode="float", amp=2,
        alpha_pulse=lambda a: pred(a, SEMI),
        flame=None),
    "spider-man": dict(mode="float", amp=2,
        lag=[lambda a: boxmask(a, (18, 42, 33, 47)) & (a[..., 3] > 0)]),               # dangling legs
    "doctor-strange": dict(mode="float", amp=2,
        lag=[lambda a: boxmask(a, (0, 22, 18, 40)) & (a[..., 3] > 0) & ~pred(a, SEMI),   # cape tips
             lambda a: boxmask(a, (55, 68, 18, 40)) & (a[..., 3] > 0) & ~pred(a, SEMI)],
        alpha_pulse=lambda a: pred(a, SEMI)),
}


# ---------------------------------------------------------------- helpers
def fill_holes(a, holes):
    """Fill hole pixels from the nearest opaque non-hole pixel on the same row (for body under a front layer)."""
    out = a.copy()
    for y in np.unique(np.where(holes)[0]):
        own = np.where((a[y, :, 3] > 0) & ~holes[y])[0]
        if not len(own):
            continue
        for x in np.where(holes[y])[0]:
            if own.min() < x < own.max():
                out[y, x] = a[y, own[np.argmin(abs(own - x))]]
            else:
                out[y, x] = 0
    return out


def shift(a, mask, dy):
    return Sprite(a, {"_": (0, 0, 0)}).shift_region(mask, dy=dy).a if dy else a.copy()


def sink_row(a, band):
    """Most uniform row in the band: dropping it (row above takes its place) changes the fewest pixels."""
    best = None
    for r in range(band[0] + 1, band[1] + 1):
        diff = int(np.any(a[r] != a[r - 1], axis=1).sum())
        if best is None or diff < best[0]:
            best = (diff, r)
    return best[1], best[0]


def mid_row(a, band):
    """Row whose neighbours above and below match it best: dropping or duplicating it is least visible."""
    best = None
    for r in range(band[0] + 1, band[1]):
        diff = int(np.any(a[r] != a[r - 1], axis=1).sum()) + int(np.any(a[r] != a[r + 1], axis=1).sum())
        if best is None or diff < best[0]:
            best = (diff, r)
    return best[1], best[0]


def remap(a, drop=None, dup=None):
    """Rebuild the frame from source rows: drop one row (everything above slides down 1) and/or duplicate one."""
    H = a.shape[0]
    rows = list(range(H))
    if drop is not None:
        rows.remove(drop)
    if dup is not None:
        rows.insert(rows.index(dup), dup)
    while len(rows) < H:
        rows.insert(0, -1)
    out = np.zeros_like(a)
    for i, r in enumerate(rows[-H:]):
        if r >= 0:
            out[i] = a[r]
    return out


# overlapping breath, 16 frames: torso (T) sinks first, head (Hd) one frame later, both rise torso-first
T_SEQ = [0, 0, 0, 0, 0, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0]
H_SEQ = [0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0]
BLINK = {13: "half", 14: "closed", 15: "half"}


def squash(a, r):
    out = a.copy()
    out[1:r + 1] = a[0:r]
    out[0] = 0
    return out


def move(a, dy):
    out = np.zeros_like(a)
    H = a.shape[0]
    if dy >= 0:
        out[dy:] = a[:H - dy]
    else:
        out[:H + dy] = a[-dy:]
    return out


def flame_frame(a, m, k):
    """k=-1: tips 1px shorter, +1: 1px longer (bottom pixel of each flame column repeated), 0: as drawn."""
    out = a.copy()
    for x in np.unique(np.where(m)[1]):
        ys = np.where(m[:, x])[0]
        bot = ys.max()
        if k < 0 and len(ys) > 1:
            out[bot] [x] = 0
        elif k > 0 and bot + 1 < a.shape[0] and a[bot + 1, x, 3] == 0:
            out[bot + 1, x] = a[bot, x]
    return out


# ---------------------------------------------------------------- build
def build(name):
    c = CONFIGS[name]
    d = ROOT / name
    src = np.array(Image.open(d / "base_1x.png").convert("RGBA"))
    H, W = src.shape[:2]

    front = c["front"](src) if c.get("front") else np.zeros((H, W), bool)
    body = fill_holes(src, front) if front.any() else src.copy()
    body[front & ~((body[..., 3] > 0) & front)] = 0
    front_px = np.where(front[..., None], src, 0).astype(np.uint8)

    # front-layer crackle: only pieces not touching the body may disappear
    pieces, flick = [], []
    if front.any():
        lab, nlab = ndimage.label(front, structure=np.ones((3, 3)))
        solid_body = (src[..., 3] > 0) & ~front
        touch = ndimage.binary_dilation(solid_body)
        rng = np.random.default_rng(13)
        for i in range(1, nlab + 1):
            m = lab == i
            if (m & touch).sum() == 0 and m.sum() >= 3:
                off = rng.integers(0, N)
                pieces.append(m)
                ramp = {0: 0.5, 1: 0.0, 2: 0.0, 3: 0.5}                      # fade, gone, gone, fade
                flick.append([ramp.get((k + off) % N, 1.0) for k in range(N)])

    sat = np.zeros((H, W), bool)
    if c.get("sat"):
        sat = boxmask(src, c["sat"]["box"]) & (src[..., 3] > 0)
        body[sat] = 0
    sat_px = np.where(sat[..., None], src, 0).astype(np.uint8)

    lags = [f(src) & ~sat & ~front for f in c.get("lag", [])]
    fl = c["flame"](src) if c.get("flame") else None
    ap = c["alpha_pulse"](src) if c.get("alpha_pulse") else None

    if c["mode"] == "stand":
        r, cost = sink_row(body, c["band"])
        rm, mcost = mid_row(body, c["mid"])
        # lag masks hanging off the head follow the head, the rest follow the torso
        carrier = ["H" if np.where(m)[0].mean() < rm else "T" for m in lags]
    frames, info = [], []
    for i in range(N):
        ph = i / N * 2 * math.pi
        if c["mode"] == "stand":
            seq = {"T": T_SEQ, "H": H_SEQ}
            dls = [int(np.clip(seq[cr][i - 1] - seq[cr][i], -1, 1)) for cr in carrier]   # one frame late
            bdy = T_SEQ[i]
        else:
            amp = c["amp"]
            bdy = round(-amp * math.sin(ph))
            lag = round(-amp * math.sin(ph - 0.9))
            dls = [int(np.clip(lag - bdy, -1, 1))] * len(lags)

        f = body.copy()
        for m, dl in zip(lags, dls):
            f = shift(f, m, dl)
        if c.get("blink") and i in BLINK:
            bl = c["blink"]
            for x, y in bl["top"]:
                f[y, x, :3] = bl["lid"]
            if BLINK[i] == "closed":
                for x, y in bl["bottom"]:
                    f[y, x, :3] = bl["lash"]
        if c.get("swap") and i in c["swap"]["frames"]:
            for a_rgb, b_rgb in c["swap"]["pairs"]:
                m = rgbmask(f, [a_rgb])
                f[m, :3] = b_rgb
        if fl is not None:
            f = flame_frame(f, fl, [0, 1, 0, -1][i % 4])
        if ap is not None:
            k = 0.78 + 0.22 * (0.5 + 0.5 * math.cos(ph * 2))
            f[ap, 3] = np.clip(src[ap, 3] * k, 1, 255).astype(np.uint8)

        if c["mode"] == "stand":
            t, h = T_SEQ[i], H_SEQ[i]
            if t and h:
                f = remap(f, drop=r)                 # whole upper body down
            elif t:
                f = remap(f, drop=r, dup=rm)         # torso down, head not yet
            elif h:
                f = remap(f, drop=rm)                # torso back up, head still down
        else:
            f = move(f, bdy)
        if sat.any():
            s = c["sat"]
            sdy = round(-s["amp"] * math.sin(ph + s["phase"]))
            sp = move(sat_px, sdy)
            m = sp[..., 3] > 0
            f[m] = sp[m]
        if front.any():
            fp = front_px.copy()
            for m, vis in zip(pieces, flick):
                if vis[i] < 1:
                    fp[m, 3] = (fp[m, 3] * vis[i]).astype(np.uint8)
            m = fp[..., 3] > 0
            f[m] = fp[m]
        frames.append(f)
        info.append(bdy)

    # ---- output
    out = d / "out" / "idle"
    (out / "frames").mkdir(parents=True, exist_ok=True)
    imgs = [Image.fromarray(f) for f in frames]
    for i, im in enumerate(imgs):
        im.save(out / "frames" / f"idle_{i:02d}.png")
        im.resize((W * 4, H * 4), Image.NEAREST).save(out / "frames" / f"idle_{i:02d}_4x.png")
    sheet = Image.new("RGBA", (W * N, H))
    for i, im in enumerate(imgs):
        sheet.paste(im, (i * W, 0))
    tag = name.replace("-", "_")
    sheet.save(out / f"{tag}_idle_sheet_1x.png")
    sheet.resize((W * N * 4, H * 4), Image.NEAREST).save(out / f"{tag}_idle_sheet_4x.png")
    export.gif(imgs, str(out / f"{tag}_idle.gif"), ms=MS, scale=6, colors=256)
    manifest = {
        "character": tag, "animation": "idle", "direction": "front (original pose)",
        "image": f"{tag}_idle_sheet_1x.png", "image_4x": f"{tag}_idle_sheet_4x.png",
        "frame_width": W, "frame_height": H, "frame_count": N, "frame_ms": MS, "fps": round(1000 / MS, 2),
        "loop": True, "filter": "nearest",
        "frames": [{"index": i, "x": i * W, "y": 0, "w": W, "h": H} for i in range(N)],
    }
    (out / f"{tag}_idle.json").write_text(json.dumps(manifest, indent=1))

    # ---- checks
    src_rgb = set(map(tuple, src[src[..., 3] > 0][:, :3]))
    new_rgb = set()
    for f in frames:
        new_rgb |= set(map(tuple, f[f[..., 3] > 0][:, :3])) - src_rgb
    lost = [int((src[..., 3] > 0).sum()) - int((f[..., 3] > 0).sum()) for f in frames]
    distinct = len({f.tobytes() for f in frames})
    edge = any(f[0, :, 3].any() or f[-1, :, 3].any() for f in frames) and not (src[0, :, 3].any() or src[-1, :, 3].any())
    rep = dict(character=name, mode=c["mode"], frames=N, distinct_frames=distinct, new_rgb=len(new_rgb),
               touches_new_edge=bool(edge), min_opaque_delta=min(lost), max_opaque_delta=max(lost),
               sink_row=(r if c["mode"] == "stand" else None),
               sink_row_cost=(cost if c["mode"] == "stand" else None),
               mid_row=(rm if c["mode"] == "stand" else None), mid_row_cost=(mcost if c["mode"] == "stand" else None),
               crackle_pieces=len(pieces), size=[W, H])
    print(json.dumps(rep))
    return rep


if __name__ == "__main__":
    names = sys.argv[1:] or list(CONFIGS)
    reps = [build(n) for n in names]
    if not sys.argv[1:]:
        (ROOT / "idle_report.json").write_text(json.dumps(reps, indent=1))
