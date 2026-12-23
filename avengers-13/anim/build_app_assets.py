"""Build the Mode Swipe hero reaction strips into app/src/main/res/drawable-nodpi (horizontal strips,
nearest-neighbour, transparent, each strip < 4096 px wide). Run after idle.py.

hero_idle_<name>     : idle loop of every hero (16 frames) from <name>/out/idle (13 heroes + iron-man-standing)
hero_walk_<name>     : walk cycle (8 frames) of the six heroes that have one, from <name>/out; frame 0 = idle frame 0
hero_cap_throw       : Captain America after the throw (1 frame 45x60): shield removed, screen-left arm/torso half
                       mirrored to the right (same construction as iron-man-standing)
hero_shield_spin     : the shield cut out of Captain America, 8-frame spin (as drawn -> squashed -> edge -> flipped)
hero_strange_portal  : Doctor Strange opening a portal, 40 frames (75x60), from the user's sheet
                       sources/strange_portal_sheet.webp (1125x900 = 10x10 cells upscaled 1.5x): downscaled by 1.5,
                       one 48-colour palette for all frames, hard alpha, bleed from the row above removed
hero_strange_aura    : Doctor Strange with rising golden flames, 48 frames (75x60), frames 013-060 of the user's
                       sheet sources/strange_aura_sheet.webp (same 1.5x layout as the portal sheet; the "001"
                       frame-number labels in each cell's top-left corner are removed)
hero_ironman_land    : Iron Man lands, stands, then turns to dust, 41 frames (42x39), from the user's sheet
                       sources/ironman_land_dust_sheet.webp (12 cells of 125 px per row, native pixel 3 px):
                       sampled per cell at the detected 3 px grid phase, hard alpha, one 48-colour palette
"""
from pathlib import Path
import numpy as np
from PIL import Image
from scipy import ndimage
from spriteforge import detect_grid

ANIM = Path(__file__).parent
RES = ANIM.parent.parent / "app/src/main/res/drawable-nodpi"
RES.mkdir(parents=True, exist_ok=True)

IDLE_HEROES = ["iron-man", "iron-man-standing", "war-machine", "falcon", "doctor-strange", "spider-man", "vision",
               "hawkeye", "scarlet-witch", "captain-america", "thor", "hulk", "black-widow", "black-panther"]

WALK_HEROES = ["captain-america", "black-panther", "hawkeye", "hulk", "thor", "iron-man-standing"]


def save_strip(frames, name):
    h, w = frames[0].shape[:2]
    assert all(f.shape == frames[0].shape for f in frames), name
    assert w * len(frames) <= 4096, (name, w * len(frames))
    strip = np.concatenate(frames, axis=1).astype(np.uint8)
    Image.fromarray(strip).save(RES / f"{name}.png", optimize=True)
    print(f"{name}: {len(frames)} x {w}x{h}")
    return w, h, len(frames)


def sheet_frames(path, n):
    a = np.array(Image.open(path).convert("RGBA"))
    w = a.shape[1] // n
    return [a[:, i * w:(i + 1) * w] for i in range(n)]


def quantize_frames(frames, colors=48):
    """One palette for every frame (no palette flicker), alpha stays hard."""
    mosaic = np.concatenate(frames, axis=1)
    pal = Image.fromarray(mosaic[..., :3]).quantize(colors=colors, method=Image.Quantize.MEDIANCUT,
                                                    dither=Image.Dither.NONE)
    out = []
    for f in frames:
        q = Image.fromarray(f[..., :3]).quantize(palette=pal, dither=Image.Dither.NONE).convert("RGB")
        g = np.dstack([np.array(q), f[..., 3]]).astype(np.uint8)
        g[g[..., 3] == 0] = 0
        out.append(g)
    return out


# ---- idle loops of every hero
for n in IDLE_HEROES:
    t = n.replace("-", "_")
    save_strip(sheet_frames(ANIM / f"{n}/out/idle/{t}_idle_sheet_1x.png", 16), f"hero_idle_{t}")

# ---- walk cycles (heroes strolling on the bottom bar, ui/components/desktop)
for n in WALK_HEROES:
    t = n.replace("-", "_")
    save_strip(sheet_frames(ANIM / f"{n}/out/{t}_walk_sheet_1x.png", 8), f"hero_walk_{t}")

# ---- Captain America: shield cut-out + empty-handed body
cap = np.array(Image.open(ANIM / "captain-america/base_1x.png").convert("RGBA"))
SHIELD_X0 = {23: 32, 24: 31, 25: 29, 26: 29, 27: 28, 28: 28, 29: 27, 30: 27, 31: 27, 32: 27, 33: 27, 34: 27,
             35: 27, 36: 27, 37: 28, 38: 28, 39: 29, 40: 30, 41: 31, 42: 32}       # first shield column per row
shield = np.zeros_like(cap)
for y, x0 in SHIELD_X0.items():
    shield[y, x0:] = cap[y, x0:]
ys, xs = np.where(shield[..., 3] > 0)
shield = shield[ys.min():ys.max() + 1, xs.min():xs.max() + 1]


def squash_x(a, k):
    """Nearest-neighbour horizontal squash to k of the width, centred on the same canvas."""
    h, w = a.shape[:2]
    nw = max(1, round(w * k))
    small = np.array(Image.fromarray(a).resize((nw, h), Image.NEAREST))
    out = np.zeros_like(a)
    x0 = (w - nw) // 2
    out[:, x0:x0 + nw] = small
    return out


flip = shield[:, ::-1].copy()
spin = [shield, squash_x(shield, 0.7), squash_x(shield, 0.4), squash_x(shield, 0.18),
        squash_x(flip, 0.4), squash_x(flip, 0.7), flip, squash_x(flip, 0.85)]
save_strip(spin, "hero_shield_spin")

body = cap.copy()
for y in range(22, 41):                       # mirror the screen-left half onto the right (axis x' = 39 - x)
    left = cap[y, :20].copy()
    body[y, 20:] = 0
    for x in range(20):
        if left[x, 3] and 0 <= 39 - x < body.shape[1]:
            body[y, 39 - x] = left[x]
body[41:44, 31:] = 0                          # shield tip below the mirrored rows
save_strip([body], "hero_cap_throw")

# ---- Doctor Strange portal (user sheet, 10x10 cells upscaled 1.5x)
src = Image.open(ANIM / "sources/strange_portal_sheet.webp").convert("RGBA")
small = np.array(src.resize((750, 600), Image.NEAREST))
small[..., 3] = np.where(small[..., 3] >= 110, 255, 0)
frames = []
for k in range(20, 60):                       # arcs appear -> ring closes -> runes -> portal open
    r, c = divmod(k, 10)
    f = small[r * 60:(r + 1) * 60, c * 75:(c + 1) * 75].copy()
    lab, n = ndimage.label(f[..., 3] > 0, structure=np.ones((3, 3)))
    total = (f[..., 3] > 0).sum()
    for i in range(1, n + 1):
        m = lab == i
        if m[0].any() and m.sum() < 0.4 * total:      # feet of the frame above, bled into this cell
            f[m] = 0
    frames.append(f)
save_strip(quantize_frames(frames), "hero_strange_portal")

# ---- Doctor Strange golden-flame aura (user sheet, same 10x10 / 1.5x layout, numbered cells)
src = Image.open(ANIM / "sources/strange_aura_sheet.webp").convert("RGBA")
small = np.array(src.resize((750, 600), Image.NEAREST))
small[..., 3] = np.where(small[..., 3] >= 110, 255, 0)
frames = []
for k in range(12, 60):                       # frames 013..060: flames rise around him
    r, c = divmod(k, 10)
    f = small[r * 60:(r + 1) * 60, c * 75:(c + 1) * 75].copy()
    lab, n = ndimage.label(f[..., 3] > 0, structure=np.ones((3, 3)))
    total = (f[..., 3] > 0).sum()
    for i in range(1, n + 1):
        m = lab == i
        ys, xs = np.where(m)
        label_box = ys.max() < 11 and xs.max() < 22 and f[m][:, :3].max() < 90   # dark "013" digits
        bleed = m[0].any() and m.sum() < 0.4 * total
        if label_box or bleed:
            f[m] = 0
    frames.append(f)
save_strip(quantize_frames(frames), "hero_strange_aura")

# ---- Iron Man landing -> standing -> dust (user sheet, 125 px cells, native pixel 3 px)
im = Image.open(ANIM / "sources/ironman_land_dust_sheet.webp").convert("RGBA")
A = np.array(im)
BANDS = {14: (56, 173), 15: (225, 341), 17: (564, 680), 18: (736, 842)}   # figure bands (labels/numbers skipped)
SEQ = [(14, c) for c in range(12)] + [(15, c) for c in range(5)] + [(17, c) for c in range(12)] + \
      [(18, c) for c in range(12)]
CELL, G = 125, 3.0
FW, FH = 42, 39
frames = []
for row, col in SEQ:
    y0, y1 = BANDS[row]
    x0 = col * CELL
    cell = im.crop((x0, y0, x0 + CELL, y1))
    a = np.array(cell)
    if (a[..., 3] > 40).sum() > 50:
        _, ox, oy = detect_grid(cell, sizes=[G])
    else:
        ox = oy = 0.0
    f = np.zeros((FH, FW, 4), np.uint8)
    dx, dy = int(round(ox / G)), int(round(oy / G))
    for j in range(FH):
        sy = int(oy + G / 2 + G * j)
        for i in range(FW):
            sx = int(ox + G / 2 + G * i)
            if sy >= a.shape[0] or sx >= a.shape[1]:
                continue
            blk = a[max(0, sy - 1):sy + 2, max(0, sx - 1):sx + 2].reshape(-1, 4)
            alpha = np.median(blk[:, 3])
            ty, tx = j + dy, i + dx
            if alpha >= 128 and ty < FH and tx < FW:
                f[ty, tx, :3] = np.median(blk[:, :3], axis=0)
                f[ty, tx, 3] = 255
    frames.append(f)
save_strip(quantize_frames(frames), "hero_ironman_land")
