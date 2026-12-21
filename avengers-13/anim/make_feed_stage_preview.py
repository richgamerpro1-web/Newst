"""GitHub preview GIF of the interactive hero stage in the feed (AssemblePixelStageOverlay).

SIMULATION rendered in Python, not a phone recording: the 13 atlases the app ships (app/src/main/assets/atlas,
80x80 cells, one row per animation), positions/pivots/z-order from CharacterCatalog, the CharacterAnimState
frame/hold/travel logic and the tap/feed reactions of HeroStageMath. Particle VFX are not drawn.
Output: avengers-13/anim/preview/feed_stage_interaksi.gif, feed_stage_lempar_duet.gif
"""
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

ANIM = Path(__file__).parent
ATLAS = ANIM.parent.parent / "app/src/main/assets/atlas"
OUT = ANIM / "preview"
OUT.mkdir(exist_ok=True)

SCENE_W, SCENE_H, S = 356, 148, 2
CW, CH = SCENE_W * S + 24, SCENE_H * S + 150
STAGE_Y = CH - SCENE_H * S - 8
FPS = 20
DT = 1000 / FPS
CELL = 80
FB, SIDE, HOP, NONE = "FB", "SIDE", "HOP", "NONE"
# id, name, anchorX, anchorY, floating, moveMode, movePx, specialMode, specialPx, idleTick, attackTick, ultTick, zBias
SPECS = [
    (1, "War Machine", 48, 58, True, FB, 6, SIDE, 6, 150, 62, 86, 0),
    (2, "Falcon", 112, 42, True, FB, 6, SIDE, 6, 128, 70, 80, 0),
    (3, "Doctor Strange", 186, 55, True, FB, 4, NONE, 0, 172, 76, 96, 1),
    (4, "Spider-Man", 254, 64, True, FB, 7, HOP, 9, 120, 58, 72, 0),
    (5, "Vision", 317, 49, True, FB, 5, SIDE, 5, 160, 72, 92, 0),
    (6, "Hawkeye", 26, 138, False, SIDE, 6, NONE, 0, 156, 68, 88, 0),
    (7, "Scarlet Witch", 70, 138, False, FB, 4, NONE, 0, 164, 74, 92, 0),
    (8, "Captain America", 117, 138, False, FB, 6, FB, 8, 146, 66, 84, 0),
    (9, "Thor", 165, 138, False, FB, 5, NONE, 0, 158, 78, 98, 0),
    (10, "Hulk", 208, 139, False, FB, 4, HOP, 8, 190, 92, 108, 2),
    (11, "Iron Man", 258, 138, False, FB, 7, SIDE, 6, 148, 64, 82, 0),
    (12, "Black Widow", 292, 138, False, SIDE, 7, HOP, 9, 124, 56, 76, 0),
    (13, "Black Panther", 328, 138, False, FB, 8, HOP, 10, 132, 54, 74, 0),
]


class Anim:
    def __init__(self, typ, row, count, tick, loop, holds=None, nxt="IDLE", mode=NONE, px=0):
        self.typ, self.row, self.tick, self.loop, self.nxt, self.mode, self.px = typ, row, tick, loop, nxt, mode, px
        self.holds = [(holds or {}).get(i, 1) for i in range(count)]


class Hero:
    """Port of CharacterAnimState (play / advance / computeTravel)."""

    def __init__(self, spec):
        (self.id, self.name, self.ax, self.ay, self.floating, mm, mp, sm, sp, it, at, ut, zb) = spec
        self.z = self.ay * 10 + zb
        self.atlas = Image.open(ATLAS / f"char_{self.id:02d}.png").convert("RGBA")
        self.anims = {
            "IDLE": Anim("IDLE", 0, 4, it, True, nxt=None),
            "MOVEMENT": Anim("MOVEMENT", 1, 6, 90, False, mode=mm, px=mp),
            "ATTACK": Anim("ATTACK", 2, 6, at, False, holds={3: 2}),
            "SPECIAL": Anim("SPECIAL", 3, 8, 80, False, holds={4: 2}, mode=sm, px=sp),
            "ULTIMATE": Anim("ULTIMATE", 4, 12, ut, False, holds={2: 3, 7: 2}),
        }
        self.play("IDLE")
        self.th = [0.0, 0.0, 0.0, 0.0, "HOME", 0]   # x, y, vx, vy, phase, bounces (HeroStageMath.Throw)

    def play(self, typ):
        self.cur = self.anims[typ]
        self.frame = 0
        self.acc = 0.0
        self.hold = self.cur.holds[0]
        self.elapsed = 0
        self.total = sum(self.cur.holds)
        self.travel = (0, 0)

    def advance(self, dt):
        a = self.cur
        self.acc += dt
        while self.acc >= a.tick:
            self.acc -= a.tick
            self.elapsed += 1
            self.hold -= 1
            if self.hold > 0:
                continue
            last = self.frame == len(a.holds) - 1
            if last and not a.loop:
                if a.nxt and a.nxt != a.typ:
                    self.play(a.nxt)
                    return
                self.hold = a.holds[-1]
                return
            if last:
                self.frame, self.elapsed = 0, 0
            else:
                self.frame += 1
            self.hold = a.holds[self.frame]
        if a.mode == NONE or a.px == 0:
            self.travel = (0, 0)
        else:
            p = min(1.0, max(0.0, self.elapsed / self.total)) if self.total else 0
            d = int(math.floor(math.sin(p * math.pi) * a.px + 0.5))
            self.travel = {FB: (d, 0), SIDE: (-d, 0), HOP: (0, -d)}[a.mode]

    def center(self):
        x = self.ax + self.travel[0] + self.th[0]
        y = ((self.ay + self.travel[1]) if self.floating else (self.ay + self.travel[1] - 30)) + self.th[1]
        return x, y

    def off(self):
        return int(round(self.th[0])), int(round(self.th[1]))

    def draw(self, canvas, ox, oy):
        a = self.cur
        fr = self.atlas.crop((self.frame * CELL, a.row * CELL, (self.frame + 1) * CELL, (a.row + 1) * CELL))
        fr = fr.resize((CELL * S, CELL * S), Image.NEAREST)
        piv = (0.5, 0.5) if self.floating else (0.5, 0.9)
        ex, ey = self.off()
        x = ox + (self.ax + self.travel[0] + ex) * S - int(piv[0] * CELL * S + 0.5)
        y = oy + (self.ay + self.travel[1] + ey) * S - int(piv[1] * CELL * S + 0.5)
        canvas.alpha_composite(fr, (x, y)) if x >= 0 and y >= 0 else paste_clipped(canvas, fr, x, y)

    def shadow(self, d, ox, oy):
        floor = 138 if self.floating else self.ay
        ex, ey = self.off()
        lift = max(0, floor - (self.ay + self.travel[1] + ey))
        w = max(10, (26 if self.id == 10 else 18) - lift // 12) * S
        h = (2 if self.floating else 3) * S
        cx = ox + (self.ax + self.travel[0] + ex) * S
        cy = oy + floor * S
        d.rectangle([cx - w // 2, cy, cx + w // 2, cy + h], fill=(0, 0, 0, 56 if self.floating else 107))


def paste_clipped(canvas, im, x, y):
    x0, y0 = max(0, x), max(0, y)
    x1, y1 = min(canvas.width, x + im.width), min(canvas.height, y + im.height)
    if x1 > x0 and y1 > y0:
        canvas.alpha_composite(im.crop((x0 - x, y0 - y, x1 - x, y1 - y)), (x0, y0))


HEROES = [Hero(s) for s in SPECS]
BY_ID = {h.id: h for h in HEROES}
ORDERED = sorted(HEROES, key=lambda h: h.z)
FLYERS = [h for h in HEROES if h.floating]
OX = (CW - SCENE_W * S) // 2
OY = STAGE_Y


def tap_action(n):
    return "ULTIMATE" if n >= 5 else ("ATTACK" if n % 2 == 1 else "SPECIAL")


# timeline: (ms, kind, arg, caption)
EVENTS = [
    (600, "tap", 10, "Tap hero: menyerang"),
    (1500, "tap", 10, "Tap lagi: jurus spesial"),
    (2600, "tap", 10, "5 tap cepat ke Hulk..."), (2850, "tap", 10, None), (3100, "tap", 10, "...semua hero menyerang!"),
    (4800, "scroll", None, "Scroll feed cepat: hero melayang ikut terbang"),
    (6300, "react", (8, "SPECIAL"), "Promo disimpan: Captain America"),
    (7600, "react", (5, "SPECIAL"), "Item baru masuk: Vision (5+ item: Spider-Man juga)"),
    (7650, "react", (4, "SPECIAL"), None),
    (8900, "react", (10, "SPECIAL"), "Pindah ke tab Gratisan: Hulk"),
    (10100, "react", (9, "ATTACK"), "Sync dimulai: Thor"),
]
TOTAL = 11400


def feed_layer(t, scroll_from):
    """Fake feed cards behind the stage; scrolls during the fast-scroll beat."""
    img = Image.new("RGBA", (CW, CH), (16, 18, 30, 255))
    d = ImageDraw.Draw(img)
    off = 0
    if scroll_from is not None:
        u = min(1.0, max(0.0, (t - scroll_from) / 700))
        off = int((1 - (1 - u) ** 3) * 520)
    for k in range(-1, 8):
        y = 10 + k * 104 - off % 104
        d.rounded_rectangle([18, y, CW - 18, y + 92], radius=14, fill=(34, 38, 60, 255), outline=(255, 255, 255, 30))
        d.rectangle([30, y + 14, 120, y + 78], fill=(70 + (k * 37) % 90, 90, 140, 255))
        d.rectangle([134, y + 18, CW - 60, y + 30], fill=(200, 200, 215, 255))
        d.rectangle([134, y + 40, CW - 140, y + 50], fill=(140, 140, 160, 255))
    stage = Image.new("RGBA", (CW, CH), (0, 0, 0, 0))
    sd = ImageDraw.Draw(stage)
    for yy in range(STAGE_Y - 20, CH):
        p = (yy - (STAGE_Y - 20)) / (CH - STAGE_Y + 20)
        a = int(194 * min(1, p * 1.4))
        sd.line([(0, yy), (CW, yy)], fill=(9, 12, 18, a))
    img.alpha_composite(stage)
    return img


def main():
    frames = []
    combo = {}
    caption = ""
    taps = []
    scroll_from = None
    ev = list(EVENTS)
    t = 0.0
    while t <= TOTAL:
        while ev and ev[0][0] <= t:
            ms, kind, arg, cap = ev.pop(0)
            if cap:
                caption = cap
            if kind == "tap":
                h = BY_ID[arg]
                last, n = combo.get(arg, (-10_000, 0))
                n = 1 if ms - last > 2500 else n + 1
                act = tap_action(n)
                h.play(act)
                if act == "ULTIMATE":
                    n = 0
                    if arg == 10:
                        for o in HEROES:
                            if o is not h:
                                o.play("ATTACK")
                combo[arg] = (ms, n)
                cx, cy = h.center()
                taps.append((ms, OX + cx * S, OY + cy * S))
            elif kind == "scroll":
                scroll_from = ms
                for h in FLYERS:
                    h.play("MOVEMENT")
            elif kind == "react":
                BY_ID[arg[0]].play(arg[1])
        for h in HEROES:
            h.advance(DT)
        c = feed_layer(t, scroll_from)
        d = ImageDraw.Draw(c)
        for h in ORDERED:
            h.shadow(d, OX, OY)
        for h in ORDERED:
            h.draw(c, OX, OY)
        for (ms, x, y) in taps:
            age = t - ms
            if 0 <= age < 260:
                r = 10 + age / 260 * 14
                d.ellipse([x - r, y - r, x + r, y + r], outline=(255, 255, 255, int(230 * (1 - age / 260))), width=3)
        d.rectangle([0, 0, CW, 24], fill=(0, 0, 0, 170))
        d.text((10, 6), "Panggung hero di feed  |  " + caption, fill=(255, 255, 255))
        frames.append(c.convert("RGB").quantize(colors=255, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE))
        t += DT
    path = OUT / "feed_stage_interaksi.gif"
    frames[0].save(path, save_all=True, append_images=frames[1:], duration=int(DT), loop=0, optimize=True)
    print(path.name, len(frames), "frames", round(path.stat().st_size / 1024), "KB")


# ------------------------------------------------------------------ scenario 2: angkat & lempar, duet, malam
G, WALK, KEEP, MINB, MAXB, SK, SC, EDGE, SKY = 0.0016, 0.07, 0.38, 0.18, 3, 0.00004, 0.009, 8, 10


def step_throw(th, dt, floating, ax, ay):
    """Port of HeroStageMath.stepThrow (same constants, 16 ms substeps)."""
    x, y, vx, vy, ph, b = th
    if ph in ("HOME", "HELD"):
        return th, False
    landed = False
    min_x, max_x, min_y = EDGE - ax, SCENE_W - EDGE - ax, SKY - ay
    left = min(max(dt, 0), 100)
    while left > 0 and ph != "HOME":
        d = min(16, left)
        left -= d
        if ph == "RETURN":
            st = WALK * d
            if abs(x) <= st:
                x, ph = 0.0, "HOME"
            else:
                x -= st * (1 if x > 0 else -1)
            continue
        if floating:
            vx += (-SK * x - SC * vx) * d
            vy += (-SK * y - SC * vy) * d
        else:
            vy += G * d
        x += vx * d
        y += vy * d
        if x < min_x: x, vx = min_x, abs(vx) * 0.5
        if x > max_x: x, vx = max_x, -abs(vx) * 0.5
        if y < min_y: y, vy = min_y, abs(vy) * 0.3
        if floating:
            max_y = (SCENE_H - SKY) - ay
            if y > max_y: y, vy = max_y, -abs(vy) * 0.3
            if abs(x) < 0.6 and abs(y) < 0.6 and abs(vx) < 0.02 and abs(vy) < 0.02:
                x = y = vx = vy = 0.0
                ph = "HOME"
        elif y >= 0 and vy > 0:
            y = 0.0
            if vy > MINB and b < MAXB:
                vy, vx, b = -vy * KEEP, vx * 0.7, b + 1
            else:
                vx = vy = 0.0
                ph, landed = "RETURN", True
    return [x, y, vx, vy, ph, b], landed


# (hold_ms, pick_ms, release_ms, heroId, drag_to (x, y) px scene, release velocity px scene/ms)
GRABS = [(700, 1050, 1650, 8, (55, -70), (0.35, -0.45)), (4300, 4650, 5250, 5, (-70, 45), (-0.9, 0.35))]
EVENTS2 = [
    (300, "Tahan hero ~0,3 dtk lalu seret: hero terangkat, feed tidak ikut tergulir"),
    (1650, "Lepas: dilempar, memantul, mendarat (hentakan), lalu jalan pulang"),
    (4300, "Hero melayang (Vision) juga bisa diangkat..."),
    (5250, "...dan ditarik pegas kembali ke posisinya"),
    (6800, "Duet: perisai Cap memantul ke palu Thor"),
    (8200, "Duet: panah Hawkeye ditangkap Black Panther"),
    (9500, "Malam (22.00-05.00): panggung redup, hero santai"),
]
DUET_EVENTS = [(6800, 8, "ATTACK", 9, "SPECIAL", 320), (8200, 6, "ATTACK", 13, "SPECIAL", 260)]
TOTAL2 = 11000


def ease(u):
    u = min(1.0, max(0.0, u))
    return 1 - (1 - u) ** 3


def main2():
    for h in HEROES:
        h.play("IDLE")
        h.th = [0.0, 0.0, 0.0, 0.0, "HOME", 0]
    frames, caption, t = [], "", 0.0
    caps = list(EVENTS2)
    pending = []
    while t <= TOTAL2:
        while caps and caps[0][0] <= t:
            caption = caps.pop(0)[1]
        for (ms, lead, la, partner, pa, delay) in DUET_EVENTS:
            if ms <= t < ms + DT:
                BY_ID[lead].play(la)
                pending.append((ms + delay, partner, pa))
        for p in list(pending):
            if p[0] <= t:
                BY_ID[p[1]].play(p[2])
                pending.remove(p)
        finger = None
        for (hold, pick, rel, hid, to, vel) in GRABS:
            h = BY_ID[hid]
            if hold <= t < pick:
                finger = h.center()
            elif pick <= t < rel:
                if h.th[4] != "HELD":
                    h.th = [0.0, 0.0, 0.0, 0.0, "HELD", 0]
                    h.play("IDLE")
                u = ease((t - pick) / (rel - pick))
                h.th[0], h.th[1] = to[0] * u, to[1] * u
                finger = h.center()
            elif rel <= t < rel + DT:
                h.th = [h.th[0], h.th[1], vel[0], vel[1], "AIR", 0]
        for h in HEROES:
            h.advance(DT)
            if h.th[4] in ("AIR", "RETURN"):
                h.th, landed = step_throw(h.th, DT, h.floating, h.ax, h.ay)
                if landed:
                    h.play("ATTACK")
                elif h.th[4] == "RETURN" and h.cur.typ == "IDLE":
                    h.play("MOVEMENT")
        c = feed_layer(t, None)
        d = ImageDraw.Draw(c)
        for h in ORDERED:
            h.shadow(d, OX, OY)
        for h in ORDERED:
            h.draw(c, OX, OY)
        if t >= 9500:
            tint = Image.new("RGBA", (CW, CH - STAGE_Y + 20), (0, 10, 30, 61))
            c.alpha_composite(tint, (0, STAGE_Y - 20))
            d = ImageDraw.Draw(c)
        if finger:
            fx, fy = OX + finger[0] * S, OY + finger[1] * S
            d.ellipse([fx - 16, fy - 16, fx + 16, fy + 16], outline=(255, 255, 255, 255), width=3)
            d.ellipse([fx - 4, fy - 4, fx + 4, fy + 4], outline=(255, 255, 255, 255), width=2)
        d.rectangle([0, 0, CW, 24], fill=(0, 0, 0, 170))
        d.text((10, 6), "Panggung hero di feed  |  " + caption, fill=(255, 255, 255))
        frames.append(c.convert("RGB").quantize(colors=255, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE))
        t += DT
    path = OUT / "feed_stage_lempar_duet.gif"
    frames[0].save(path, save_all=True, append_images=frames[1:], duration=int(DT), loop=0, optimize=True)
    print(path.name, len(frames), "frames", round(path.stat().st_size / 1024), "KB")


if __name__ == "__main__":
    main()
    main2()
