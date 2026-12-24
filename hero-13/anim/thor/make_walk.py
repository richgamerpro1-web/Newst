"""Thor: 8-frame front-view walk-in-place (sprite-forge approach, full-colour: 553 colours + soft alpha kept).

Lightning (cyan + its semi-transparent glow) and the Stormbreaker handle are a static FRONT layer: the legs are
re-stacked per frame behind them. No body bob: the handle reaches below the hip, a bob would detach it from the hand.
Leg pixels hidden under that front layer are filled from the nearest leg pixel on the same row.
"""
from pathlib import Path
import numpy as np
from PIL import Image
from spriteforge import export

HERE = Path(__file__).parent
OUT = HERE / "out"
(OUT / "frames").mkdir(parents=True, exist_ok=True)

src = np.array(Image.open(HERE / "base_1x.png").convert("RGBA"))
H, W = src.shape[:2]
r, g, b, al = (src[..., i].astype(int) for i in range(4))

HIP, FLOOR = 43, 56
LEGS = {"L": (23, 33), "R": (34, 42)}
BOOT = (54, 55, 25, 30)                      # y0 y1 x0 x1: left boot is soft-alpha but is part of the leg

cyan = (al > 0) & (g > 150) & (b > 150) & (r < g - 30)
semi = (al > 0) & (al < 255)
blue = (al == 255) & (b > r + 40) & ~cyan
front = cyan | semi | blue
front[BOOT[0]:BOOT[1] + 1, BOOT[2]:BOOT[3] + 1] = False
front[:HIP + 1] = False                      # above the hip nothing moves anyway

# leg rows: leg pixels only, holes under the front layer filled from the nearest leg pixel on the row
leg_src = {}
for side, (x0, x1) in LEGS.items():
    for y in range(HIP + 1, FLOOR + 1):
        row = src[y, x0:x1 + 1].copy()
        own = (row[:, 3] > 0) & ~front[y, x0:x1 + 1]
        hole = front[y, x0:x1 + 1] & (al[y, x0:x1 + 1] > 0)
        idx = np.where(own)[0]
        if len(idx):
            lo, hi = idx.min(), idx.max()
            for i in np.where(hole)[0]:
                if lo < i < hi:                           # only inside the leg's own span
                    row[i] = row[idx[np.argmin(abs(idx - i))]]
                    own[i] = True
        row[~own] = 0
        leg_src[(side, y)] = row

base = src.copy()
for x0, x1 in LEGS.values():
    blk = base[HIP + 1:FLOOR + 1, x0:x1 + 1]
    blk[~front[HIP + 1:FLOOR + 1, x0:x1 + 1]] = 0        # keep only the front layer in the leg zone
front_px = np.where(front[..., None], src, 0).astype(np.uint8)

ALL = list(range(HIP + 1, FLOOR + 1))
HALF = [y for y in ALL if y not in (51,)]
FULL = [y for y in ALL if y not in (46, 50, 51, 56)]

def frame(left, right):
    f = base.copy()
    for x0, x1 in LEGS.values():
        f[HIP + 1:FLOOR + 1, x0:x1 + 1] = 0
    for side, shape in (("L", left), ("R", right)):
        x0, x1 = LEGS[side]
        for k, y_src in enumerate(shape):
            seg = leg_src[(side, y_src)]
            m = seg[:, 3] > 0
            f[HIP + 1 + k, x0:x1 + 1][m] = seg[m]
    m = front_px[..., 3] > 0                              # lightning + handle back on top
    f[m] = front_px[m]
    return f

SEQ = [(ALL, ALL), (HALF, ALL), (FULL, ALL), (HALF, ALL), (ALL, ALL), (ALL, HALF), (ALL, FULL), (ALL, HALF)]
frames = [frame(*s) for s in SEQ]

imgs = [Image.fromarray(f) for f in frames]
for i, im in enumerate(imgs):
    im.save(OUT / "frames" / f"walk_{i:02d}.png")
    im.resize((W * 4, H * 4), Image.NEAREST).save(OUT / "frames" / f"walk_{i:02d}_4x.png")
sheet = Image.new("RGBA", (W * len(imgs), H))
for i, im in enumerate(imgs):
    sheet.paste(im, (i * W, 0))
sheet.save(OUT / "thor_walk_sheet_1x.png")
sheet.resize((sheet.width * 4, H * 4), Image.NEAREST).save(OUT / "thor_walk_sheet_4x.png")
export.gif(imgs, str(OUT / "thor_walk.gif"), ms=120, scale=6, colors=256)

# checks
src_cols = set(map(tuple, src[src[..., 3] > 0]))
for i, f in enumerate(frames):
    same_upper = np.array_equal(f[:HIP + 1], src[:HIP + 1])
    new = set(map(tuple, f[f[..., 3] > 0])) - src_cols
    legpx = int(np.any(f[HIP + 1:] != src[HIP + 1:], axis=2).sum())
    print(f"thor f{i}: upper identical={same_upper} new RGBA values={len(new)} leg-zone px changed={legpx}")
