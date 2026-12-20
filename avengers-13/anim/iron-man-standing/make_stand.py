"""Tony (Iron Man) standing, front view — a NEW pose built from existing avengers-13 pixels:

* body + legs: Captain America's standing pose (same 4x scale, 45x60), shield removed, the screen-left arm/torso
  half mirrored to the right so the armour is symmetric, then recoloured into Iron Man's own armour palette;
* head: Iron Man's helmet from his landing sprite (interior see-through holes closed);
* arc reactor painted at the chest centre in his own cyan/white.
Output: base_1x.png (used by walk_front.py and idle.py).
"""
from pathlib import Path
import numpy as np
from PIL import Image
from scipy import ndimage

HERE = Path(__file__).parent
ANIM = HERE.parent
cap = np.array(Image.open(ANIM / "captain-america/base_1x.png").convert("RGBA"))
im = np.array(Image.open(ANIM / "iron-man/base_1x.png").convert("RGBA"))
H, W = cap.shape[:2]

# ---- 1. Captain body without head and shield, left half mirrored onto the right (rows 22..40)
body = cap.copy()
body[:22] = 0                                     # head goes (Iron Man helmet comes in below)
AX = 39                                           # mirror axis: x' = AX - x  (torso centre 19.5)
for y in range(22, 41):
    left = cap[y, :20].copy()
    body[y, 20:] = 0
    for x in range(20):
        xm = AX - x
        if 0 <= xm < W and left[x, 3]:
            body[y, xm] = left[x]
body[51:53, 20] = 0                               # Captain's ground tick between the feet
body[41:44, 31:] = 0                              # bottom tip of the shield below the mirrored rows

# ---- 2. recolour Captain's suit into Iron Man's armour colours (all taken from the Iron Man sprite)
OUT, DK1, DK2, RED, PINK = (38, 4, 16), (63, 10, 34), (102, 22, 50), (204, 40, 92), (255, 155, 180)
GOLD, GOLD_D, HOT = (228, 184, 108), (165, 80, 39), (255, 250, 242)
MAP = {
    (6, 8, 25): OUT, (28, 38, 39): DK1, (45, 53, 65): DK2, (80, 93, 153): RED, (131, 155, 168): PINK,
    (237, 239, 239): GOLD, (240, 242, 242): HOT, (102, 43, 38): GOLD_D, (143, 16, 49): DK2,
    (248, 37, 76): GOLD, (190, 115, 116): GOLD, (196, 115, 104): GOLD, (57, 102, 151): RED,
    (146, 155, 183): GOLD, (255, 205, 168): GOLD, (45, 149, 153): RED, (0, 0, 0): (0, 0, 0),
}
rgb = body[..., :3].copy()
for src_c, dst_c in MAP.items():
    m = np.all(body[..., :3] == src_c, axis=2) & (body[..., 3] > 0)
    rgb[m] = dst_c
left_over = {tuple(int(v) for v in p) for p in body[body[..., 3] > 0][:, :3]} - set(MAP)
assert not left_over, left_over
body[..., :3] = rgb

# ---- 3. Iron Man helmet (his sprite rows 6..18), placed so the chin meets the collar at row 21
head = im[6:19, 8:30].copy()
head[:, 27 - 8:] = 0                                        # his raised arm starts at column 27: not part of the helmet
solid = head[..., 3] > 0
holes = ndimage.binary_fill_holes(solid) & ~solid          # see-through pixels inside the helmet
for y, x in zip(*np.where(holes)):
    row = np.where(solid[y])[0]
    head[y, x] = head[y, row[np.argmin(abs(row - x))]]      # nearest helmet pixel on the same row
HY, HX = 9, 8                                               # helmet rows 6..18 -> 9..21
m = head[..., 3] > 0
body[HY:HY + head.shape[0], HX:HX + head.shape[1]][m] = head[m]

# close the cut right edge of the helmet with his outline colour
for y in range(HY, HY + head.shape[0]):
    xs = np.where(body[y, :, 3] > 0)[0]
    xs = xs[(xs >= HX) & (xs <= 26)]
    if len(xs) and xs.max() == 26 and body[y, 27, 3] == 0 and tuple(body[y, 26, :3]) != OUT:
        body[y, 27, :3], body[y, 27, 3] = OUT, 255

# ---- 4. arc reactor (cyan ring, hot centre, dark rim) at chest centre
REACT = {(19, 24): (134, 255, 252), (20, 24): (134, 255, 252), (18, 25): (134, 255, 252),
         (19, 25): (255, 255, 255), (20, 25): (255, 255, 255), (21, 25): (134, 255, 252),
         (19, 26): (134, 255, 252), (20, 26): (134, 255, 252)}
for (x, y), c in REACT.items():
    body[y, x, :3] = c
    body[y, x, 3] = 255

Image.fromarray(body).save(HERE / "base_1x.png")
print("saved", body.shape[1], "x", body.shape[0])
