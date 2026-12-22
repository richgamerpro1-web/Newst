"""Pulihkan frame ATTACK/SPECIAL yang badannya terpotong atau melar di assets/atlas/char_*.png.

File atlas asli TIDAK diubah. Hasilnya:
  app/src/main/assets/atlas/utuh/char_XX_<crc>.png   hanya sel yang dipulihkan (letaknya sama dengan di atlas), sisanya
                                                     transparan; <crc> = CRC32 atlas asalnya, dicek HeroAtlas.kt
  frame_utuh.json                                    daftar sel yang dipulihkan
  preview/frame_utuh.png                             sebelum dan sesudah, untuk diperiksa mata
Kalau sebuah atlas diganti, jalankan ulang skrip ini; sampai itu dilakukan aplikasi memakai atlas barunya apa adanya.

Cara kerja: setiap frame serangan aslinya adalah sprite asli (<hero>/base_1x.png) yang digeser per baris (condong maju),
lalu terpotong di tepi kotak badan, dan di ATTACK lima hero sebagian barisnya dilebarkan. Skrip ini membaca geseran tiap
baris dari piksel yang masih cocok, meletakkan sprite asli yang utuh dengan geseran yang sama, lalu menaruh efek asli
frame itu di atasnya. Tidak ada piksel atau warna baru.
"""
import json
import zlib
from multiprocessing import Pool
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ANIM = Path(__file__).parent
ATLAS = ANIM.parent.parent / "app/src/main/assets/atlas"
OUT = ATLAS / "utuh"
CELL = 80
ROWS = {"ATTACK": (2, 6), "SPECIAL": (3, 8)}       # MOVEMENT tidak rusak: di sana kakinya memang digerakkan
HEROES = ["war-machine", "falcon", "doctor-strange", "spider-man", "vision", "hawkeye", "scarlet-witch",
          "captain-america", "thor", "hulk", "iron-man", "black-widow", "black-panther"]
SMEARED = {"spider-man", "captain-america", "hulk", "black-widow", "black-panther"}     # ATTACK-nya melar ke samping
WHOLE = {"iron-man"}    # badannya utuh di semua frame; hanya nyala kecil di bawah tangannya yang memang berubah
MIN_BROKEN = 7          # piksel badan yang hilang atau tertimpa sebelum sebuah frame dianggap cacat


def cell(sheet, row, col):
    return sheet[row * CELL:(row + 1) * CELL, col * CELL:(col + 1) * CELL]


def drop_specks(body, smallest=8):
    """Buang titik lepas (percikan) dari badan; kalau frame aslinya punya titik itu, ia tetap ikut sebagai efek."""
    left = body[..., 3] > 0
    while left.any():
        blob, stack = [], [tuple(np.argwhere(left)[0])]
        left[stack[0]] = False
        while stack:
            y, x = stack.pop()
            blob.append((y, x))
            for yy in range(max(0, y - 1), min(CELL, y + 2)):
                for xx in range(max(0, x - 1), min(CELL, x + 2)):
                    if left[yy, xx]:
                        left[yy, xx] = False
                        stack.append((yy, xx))
        if len(blob) < smallest:
            for y, x in blob:
                body[y, x] = 0
    return body


def place_body(hero, sheet):
    """Sprite asli 1x di dalam sel 80x80, di letak yang pikselnya sama dengan atlas (tanpa efek pose diam)."""
    if hero == "doctor-strange":        # sprite aslinya setengah transparan; SPECIAL 0 = badan utuh tanpa efek
        return cell(sheet, 3, 0).copy(), 1.0
    idle = cell(sheet, 0, 0)
    art = np.array(Image.open(ANIM / hero / "base_1x.png").convert("RGBA")).astype(int)
    h, w = art.shape[:2]
    ys, xs = np.where(art[..., 3] > 0)
    best = None
    for top in range(-8, CELL - 8):
        for left in range(-8, CELL - 8):
            y, x = ys + top, xs + left
            ok = (y >= 0) & (y < CELL) & (x >= 0) & (x < CELL)
            hit = int((idle[y[ok], x[ok]] == art[ys[ok], xs[ok]]).all(-1).sum())
            if best is None or hit > best[0]:
                best = (hit, top, left)
    hit, top, left = best
    body = np.zeros((CELL, CELL, 4), int)
    y, x = ys + top, xs + left
    ok = (y >= 0) & (y < CELL) & (x >= 0) & (x < CELL)
    body[y[ok], x[ok]] = art[ys[ok], xs[ok]]
    return drop_specks(body), hit / len(ys)


def shift_of_rows(base, frame):
    """Geseran (dy, dx) setiap baris frame terhadap pose utuh; baris yang rusak diisi dari baris utuh di dekatnya."""
    sure = {}
    for y in range(CELL):
        if not (frame[y, :, 3] > 0).any():
            continue
        best = None
        for sy in range(max(0, y - 9), min(CELL, y + 10)):
            xs = np.where(base[sy, :, 3] > 0)[0]
            if len(xs) < 4:
                continue
            for dx in range(-16, 17):
                x = xs + dx
                ok = (x >= 0) & (x < CELL)
                hit = int((frame[y, x[ok]] == base[sy, xs[ok]]).all(-1).sum())
                score = (hit, -abs(sy - y) - abs(dx) * 0.1)
                if best is None or score > best[0]:
                    best = (score, sy - y, dx, hit / len(xs))
        if best and best[3] >= 0.93:
            sure[y] = (best[1], best[2])
    return sure


def fill_rows(sure, base):
    """Lengkapi geseran: interpolasi di antara baris yang pasti, dan teruskan di kedua ujungnya."""
    ys = sorted(sure)
    dy = np.interp(np.arange(-20, CELL + 20), ys, [sure[y][0] for y in ys])
    dx = np.interp(np.arange(-20, CELL + 20), ys, [sure[y][1] for y in ys])
    return {y: (int(round(dy[y + 20])), int(round(dx[y + 20]))) for y in range(CELL)}


def rebuild(base, frame):
    """Badan utuh dengan geseran frame ini. None kalau framenya bukan geseran pose asli (mis. dicerminkan)."""
    sure = shift_of_rows(base, frame)
    body_rows = int((base[..., 3] > 0).any(1).sum())
    if len(sure) < 0.35 * body_rows:
        return None
    rows = fill_rows(sure, base)
    for y in range(CELL):                                        # baris tipis (jaring, rambut): cocokkan +-1 piksel
        if y in sure:
            continue
        def hits(dy, dx):
            if not 0 <= y + dy < CELL:
                return 0
            xs = np.where(base[y + dy, :, 3] > 0)[0]
            x = xs + dx
            ok = (x >= 0) & (x < CELL)
            return int((frame[y, x[ok]] == base[y + dy, xs[ok]]).all(-1).sum())
        dy, dx = rows[y]
        near = max(((hits(dy + a, dx + b), -abs(a) - abs(b), dy + a, dx + b) for a in (-1, 0, 1) for b in (-2, -1, 0, 1, 2)))
        if near[0] > hits(dy, dx):
            rows[y] = near[2:]
    body = np.zeros_like(base)
    lost = 0
    for y in range(CELL):
        dy, dx = rows[y]
        sy = y + dy
        if not 0 <= sy < CELL:
            continue
        xs = np.where(base[sy, :, 3] > 0)[0]
        x = xs + dx
        ok = (x >= 0) & (x < CELL)
        lost += int((~ok).sum())
        body[y, x[ok]] = base[sy, xs[ok]]
    return body, lost


def restore(base, frame, smeared):
    made = rebuild(base, frame)
    if made is None:
        return None
    body, lost = made
    has, want = frame[..., 3] > 0, body[..., 3] > 0
    same = has & want & (frame == body).all(-1)
    other = has & ~same                                          # efek, atau badan yang melar
    smear = np.zeros_like(has)
    if smeared:
        palette = {tuple(c) for c in base[base[..., 3] > 0]}
        known = np.array([[tuple(p) in palette for p in line] for line in frame])
        edge = np.where(same.any(0))[0][-1]                      # tepi kotak yang memotong badan
        for y in range(CELL):
            wrong = other[y] & known[y]
            wrong[edge + 1:] = False                             # di luar kotak = efek (mis. inti perisai terbang)
            if wrong.sum() >= 3:
                smear[y] = wrong
    out = body.copy()
    keep = other & ~smear
    out[keep] = frame[keep]
    broken = int((want & ~has).sum() + smear.sum())
    return out, broken, lost


def one_hero(job):
    n, hero = job
    source = ATLAS / f"char_{n:02d}.png"
    sheet = np.array(Image.open(source).convert("RGBA")).astype(int)
    base, match = place_body(hero, sheet)
    patch = np.zeros_like(sheet)
    report, pairs = [], []
    for name, (row, count) in ROWS.items():
        for i in range(count):
            frame = cell(sheet, row, i)
            if hero in WHOLE:
                continue
            got = restore(base, frame, name == "ATTACK" and hero in SMEARED)
            if got is None or got[1] < MIN_BROKEN:
                continue
            fixed, broken, lost = got
            cell(patch, row, i)[:] = fixed
            report.append(dict(hero=hero, atlas=f"char_{n:02d}", anim=name, row=row, col=i,
                               piksel_rusak=broken, piksel_di_luar_sel=lost))
            pairs.append((hero, name, i, frame.copy(), fixed))
    for old in OUT.glob(f"{source.stem}_*.png"):
        old.unlink()
    if pairs:
        crc = zlib.crc32(source.read_bytes())
        Image.fromarray(patch.astype(np.uint8)).save(OUT / f"{source.stem}_{crc:08x}.png", optimize=True)
    return hero, match, report, pairs


def main():
    OUT.mkdir(exist_ok=True)
    report, before_after = [], []
    with Pool() as pool:
        for hero, match, rows, pairs in pool.map(one_hero, list(enumerate(HEROES, 1)), chunksize=1):
            print(f"{hero:16s} sprite asli cocok {match:.0%} dengan IDLE 0, {len(pairs)} frame dipulihkan")
            report += rows
            before_after += pairs
    lines = ",\n".join(" " + json.dumps(r) for r in report)
    (ANIM / "frame_utuh.json").write_text(f"[\n{lines}\n]\n")
    return before_after


def poster(pairs):
    """Satu frame terparah per hero, sebelum di atas dan sesudah di bawah."""
    show = [("captain-america", "ATTACK", 5), ("hulk", "ATTACK", 5), ("black-widow", "ATTACK", 5),
            ("spider-man", "ATTACK", 5), ("war-machine", "SPECIAL", 3), ("black-panther", "ATTACK", 5),
            ("hulk", "SPECIAL", 2), ("falcon", "SPECIAL", 3)]
    found = {(h, n, i): (a, b) for h, n, i, a, b in pairs}
    z, pad, top = 4, 12, 34
    size = CELL * z
    pic = Image.new("RGB", (4 * size + 5 * pad, 2 * (2 * size + top + 3 * pad) + pad), (226, 230, 238))
    d = ImageDraw.Draw(pic)
    font = ImageFont.load_default(20)
    for k, key in enumerate(show):
        x = pad + (k % 4) * (size + pad)
        y = pad + (k // 4) * (2 * size + top + 3 * pad)
        d.text((x + 4, y + 4), f"{key[0].replace('-', ' ').title()} ({key[1].lower()} {key[2] + 1})", fill=(20, 24, 34), font=font)
        for j, (f, tag, tint) in enumerate(zip(found[key], ("SEBELUM", "SESUDAH"), ((255, 226, 222), (217, 243, 224)))):
            yy = y + top + j * (size + pad)
            panel = Image.new("RGBA", (size, size), tint + (255,))
            panel.alpha_composite(Image.fromarray(f.astype(np.uint8)).resize((size, size), Image.NEAREST))
            pic.paste(panel.convert("RGB"), (x, yy))
            d.text((x + 8, yy + 6), tag, fill=(150, 30, 20) if j == 0 else (10, 100, 50), font=font)
    pic.save(ANIM / "preview/frame_utuh.png", optimize=True)
    print(pic.size)


if __name__ == "__main__":
    poster(main())
