"""Front-view walk-in-place for the avengers-13 sprites, built on sprite-forge.

Legs are re-stacked per frame from their own source rows (knee lift = thigh/shin rows dropped, foot raised),
the upper body rises 1px on the high-lift frames, an optional hanging fist swings opposite the lifted leg.
Head/torso/props stay pixel-identical; no new colours. Output: 1x/4x frames, sprite sheets, preview gif.

Usage:  python3 walk_front.py <character>      (configs below; run from anywhere)
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image
from spriteforge import Sprite, export

ROOT = Path(__file__).parent

# hip: last row that belongs to the body. floor: sole row. legs: (x0, x1) column ranges of screen-left / right leg
# below the hip. half/full: source rows dropped for a half / full knee lift (full also drops the bottom sole row
# so the toe hangs). stretch: row repeated in the planted leg when the body is 1px up. fist: (x0, x1, y0, y1).
CONFIGS = {
    "captain-america": dict(hip=40, floor=53, legs={"L": (9, 18), "R": (21, 31)},
                            half=(48,), full=(42, 48, 49, 53), stretch=47, fist=(6, 12, 29, 38)),
    "black-panther":   dict(hip=35, floor=47, legs={"L": (7, 19), "R": (21, 35)},
                            half=(42,), full=(37, 41, 42, 47), stretch=40, fist=(5, 13, 31, 35)),
    "hawkeye":         dict(hip=37, floor=48, legs={"L": (9, 20), "R": (26, 37)},
                            half=(43,), full=(39, 43, 44, 48), stretch=44, fist=None),
    "iron-man-standing": dict(hip=40, floor=53, legs={"L": (9, 18), "R": (21, 31)},
                            half=(48,), full=(42, 48, 49, 53), stretch=47, fist=(6, 12, 29, 38)),
    "hulk":            dict(hip=45, floor=64, legs={"L": (6, 28), "R": (29, 50)},
                            half=(53,), full=(47, 52, 53, 54, 64), stretch=52, fist=(8, 16, 32, 35), shadow=[(0, 0, 0)], outline=(0, 38, 0)),
}


def build(name):
    c = CONFIGS[name]
    d = ROOT / name
    src = Sprite.load(str(d / "base_1x.png"))
    H, W = src.a.shape[:2]
    hip, floor, legs = c["hip"], c["floor"], c["legs"]
    ALL = list(range(hip + 1, floor + 1))

    # ground shadow colours (optional) never move with a leg: they stay on the floor
    shadow = np.zeros(src.a.shape[:2], bool)
    for rgb in c.get("shadow", []):
        shadow |= np.all(src.a[..., :3] == rgb, axis=2) & (src.a[..., 3] > 0)
    shadow[:hip + 1] = False
    body = src.copy()
    for x0, x1 in legs.values():
        body.a[hip + 1:floor + 1, x0:x1 + 1] = 0
    body.a[shadow] = 0
    ground = np.where(shadow[..., None], src.a, 0).astype(np.uint8)

    def planted(dy):
        rows = list(ALL)
        if dy < 0:
            rows.insert(rows.index(c["stretch"]), c["stretch"])
        return rows
    half = [r for r in ALL if r not in c["half"]]
    full = [r for r in ALL if r not in c["full"]]

    def frame(dy, left, right, fist_dy):
        f = Sprite(np.zeros_like(src.a), src.pal)
        g = floor - 2                         # rows >= g are ground marks and stay put; above moves with the body
        f.a[max(0, dy):g + dy] = body.a[max(0, -dy):g]
        low = body.a[g:]
        f.a[g:] = np.where(low[..., 3:4] > 0, low, f.a[g:])
        f.a = np.where(ground[..., 3:4] > 0, ground, f.a)   # shadow stays on the floor, under the legs
        for side, shape in (("L", left), ("R", right)):
            x0, x1 = legs[side]
            y = hip + 1 + dy
            lowest = np.full(x1 - x0 + 1, -1)     # lowest painted leg row per column
            for r in shape:
                seg = src.a[r, x0:x1 + 1]
                m = (seg[:, 3] > 0) & ~shadow[r, x0:x1 + 1]
                f.a[y, x0:x1 + 1][m] = seg[m]
                lowest[m] = y
                y += 1
            if c.get("outline") and shape[-1] != floor:
                # lifted foot: close the sole with the sprite's own outline colour, column by column
                foot_top = lowest.max() - 2
                for i, ly in enumerate(lowest):
                    if ly >= foot_top and ly + 1 < H and f.a[ly + 1, x0 + i, 3] == 0:
                        f.a[ly + 1, x0 + i] = (*c["outline"], 255)
        if fist_dy and c["fist"]:
            x0, x1, y0, y1 = c["fist"]
            f = f.shift_region(f.box(x0, x1, y0 + dy, y1 + dy) & f.solid(), dy=fist_dy)
        return f

    seq = [(0, planted(0), planted(0), 0), (0, half, planted(0), 0),
           (-1, full, planted(-1), 1), (0, half, planted(0), 0),
           (0, planted(0), planted(0), 0), (0, planted(0), half, 0),
           (-1, planted(-1), full, -1), (0, planted(0), half, 0)]
    frames = [frame(*s) for s in seq]

    out = d / "out"
    (out / "frames").mkdir(parents=True, exist_ok=True)
    for i, f in enumerate(frames):
        f.save(str(out / "frames" / f"walk_{i:02d}.png"))
        f.save(str(out / "frames" / f"walk_{i:02d}_4x.png"), scale=4)
    sheet = Image.new("RGBA", (W * len(frames), H))
    for i, f in enumerate(frames):
        sheet.paste(f.image(), (i * W, 0))
    tag = name.replace("-", "_")
    sheet.save(out / f"{tag}_walk_sheet_1x.png")
    sheet.resize((sheet.width * 4, sheet.height * 4), Image.NEAREST).save(out / f"{tag}_walk_sheet_4x.png")
    export.gif(frames, str(out / f"{tag}_walk.gif"), ms=120, scale=6)

    # checks: body identical (outside fist columns), no new colours, legs actually change
    fx = c["fist"]
    for i, (dy, *_rest) in enumerate(seq):
        a = frames[i].a
        up, s = a[6 + dy:hip + 1 + dy].copy(), src.a[6:hip + 1].copy()
        if fx:
            up[:, fx[0]:fx[1] + 1] = 0; s[:, fx[0]:fx[1] + 1] = 0
        new = set(map(tuple, a[a[..., 3] > 0][:, :3])) - set(map(tuple, src.a[src.a[..., 3] > 0][:, :3]))
        legpx = int(np.any(a[hip + 1:] != src.a[hip + 1:], axis=2).sum())
        print(f"{name} f{i}: body identical={np.array_equal(up, s)} new colours={len(new)} leg px changed={legpx}")
    return frames


if __name__ == "__main__":
    for n in sys.argv[1:] or CONFIGS:
        build(n)
