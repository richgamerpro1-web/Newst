"""GitHub preview GIFs of the Mode Swipe hero reactions.

This is a SIMULATION rendered in Python, not a phone recording: it uses the same drawable strips the app ships
(app/src/main/res/drawable-nodpi/hero_*.png), a port of HeroReactionMath (same timings, positions and pixel
scales) and the Compose easing curves. Card look is simplified (flat gradient, no 3D tilt).
Output: avengers-13/anim/preview/swipe_*.gif (30 fps).
"""
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

ANIM = Path(__file__).parent
RES = ANIM.parent.parent / "app/src/main/res/drawable-nodpi"
OUT = ANIM / "preview"
OUT.mkdir(exist_ok=True)
FPS = 30
DT = 1000.0 / FPS
W, H = 540, 760            # deck area (the Box that holds the cards)
PAD = 20
CW, CH = W + 2 * PAD, H + 2 * PAD


# ------------------------------------------------------------------ easing (androidx.compose.animation.core)
def cubic_bezier(x1, y1, x2, y2):
    def f(t):
        t = min(1.0, max(0.0, t))
        lo, hi = 0.0, 1.0
        for _ in range(40):
            s = (lo + hi) / 2
            x = 3 * (1 - s) ** 2 * s * x1 + 3 * (1 - s) * s ** 2 * x2 + s ** 3
            lo, hi = (s, hi) if x < t else (lo, s)
        s = (lo + hi) / 2
        return 3 * (1 - s) ** 2 * s * y1 + 3 * (1 - s) * s ** 2 * y2 + s ** 3
    return f


FAST_OUT_SLOW_IN = cubic_bezier(0.4, 0.0, 0.2, 1.0)
LINEAR_OUT_SLOW_IN = cubic_bezier(0.0, 0.0, 0.2, 1.0)
FAST_OUT_LINEAR_IN = cubic_bezier(0.4, 0.0, 1.0, 1.0)


# ------------------------------------------------------------------ port of HeroReactionMath
def clamp(v, a, b): return max(a, min(b, v))
def lerp(a, b, t): return a + (b - a) * clamp(t, 0.0, 1.0)
def ease_out(t): u = 1 - clamp(t, 0, 1); return 1 - u ** 3
def ease_in(t): u = clamp(t, 0, 1); return u ** 3


def ease_out_back(t):
    x = clamp(t, 0, 1) - 1
    c1 = 1.70158
    return 1 + (c1 + 1) * x ** 3 + c1 * x ** 2


def pixel_scale(area_w, fw, frac): return max(1, int(math.floor(area_w * frac / fw + 0.5)))
def loop_frame(ms, frame_ms, count): return int(max(0, ms) // frame_ms) % count


def push_x(approach, card_right, area_w, sw):
    return lerp(area_w / 2 + sw, card_right + sw * 0.38, approach)


def bez(a, c, b, t):
    u = clamp(t, 0, 1); v = 1 - u
    return v * v * a + 2 * v * u * c + u * u * b


def save_pose(t, aw, ah, cw, chh, sw):
    hidden, shown = -aw / 2 - cw, -aw / 2 + cw * 0.45
    if t < 260: cx = lerp(hidden, shown, ease_out(t / 260))
    elif t < 1250: cx = shown
    else: cx = lerp(shown, hidden, ease_in((t - 1250) / 300))
    cy = ah / 2 - chh / 2
    hx, hy = cx + cw * 0.30, cy - chh * 0.05
    tx, ty = aw / 2 - sw, -ah * 0.30
    holding = t < 320 or t >= 1180
    sx, sy = hx, hy
    if not holding:
        if t < 760:
            p = (t - 320) / 440; sx, sy = bez(hx, 0, tx, p), bez(hy, -ah * 0.55, ty, p)
        else:
            p = (t - 760) / 420; sx, sy = bez(tx, 0, hx, p), bez(ty, ah * 0.15, hy, p)
    return cx, cy, holding, sx, sy, loop_frame(t, 45, 8)


def portal_frame(t, n): return int(clamp(t / 28.0, 0, n - 1))


def strange_alpha(t):
    if t < 0: return 0
    if t < 120: return t / 120
    if t < 1150: return 1
    if t < 1450: return 1 - (t - 1150) / 300
    return 0


def emerge_scale(t): return 0.12 + 0.88 * ease_out_back((t - 700) / 520)
def emerge_alpha(t): return clamp((t - 700) / 200, 0, 1)


def spidey_pos(t, aw, ah, sw, from_left):
    hidden, shown = -aw / 2 - sw / 2, -aw / 2 + sw * 0.30
    if t < 200: x = lerp(hidden, shown, ease_out(t / 200))
    elif t < 650: x = shown
    else: x = lerp(shown, hidden, ease_in((t - 650) / 300))
    return (x if from_left else -x), -ah * 0.08


def web_hand(pos, sw, sh, from_left):
    return pos[0] + sw * 0.22 * (1 if from_left else -1), pos[1] - sh * 0.05


def web_target(card_x, card_y, aw, ah, from_left):
    return card_x - aw * 0.30 * (1 if from_left else -1), card_y - ah * 0.08


def web_visible(t): return 160 <= t < 180 + 420 + 20


def thor_alpha(t):
    if t < 0: return 0
    if t < 100: return t / 100
    if t < 450: return 1
    if t < 650: return 1 - (t - 450) / 200
    return 0


def bolt_visible(t): return 80 <= t < 420 and int(t / 45) % 3 != 2


def i32(x):
    x &= 0xFFFFFFFF
    return x - 0x100000000 if x >= 0x80000000 else x


def bolt_points(seed, x0, y0, x1, y1, n, jit):
    dx, dy = x1 - x0, y1 - y0
    ln = max(1.0, math.hypot(dx, dy))
    nx, ny = -dy / ln, dx / ln
    h = i32(seed * 0x2C1B3C6D + 0x297A2D39)
    pts = []
    for i in range(n + 1):
        t = i / n
        h = i32(h ^ ((h & 0xFFFFFFFF) >> 15)); h = i32(h * 0x2C1B3C6D); h = i32(h ^ ((h & 0xFFFFFFFF) >> 12))
        r = 0.0 if i in (0, n) else (((h & 0xFFFF) / 65535.0) * 2 - 1) * jit
        pts.append((x0 + dx * t + nx * r, y0 + dy * t + ny * r))
    return pts


def assemble_pose(t, i, n, aw, ah, sw, sh):
    per = max(1, math.ceil(n / 2))
    back = i < per
    col = i if back else i - per
    sp = aw / (per + 0.5)
    x = -aw / 2 + sp * (col + (1.0 if back else 0.5))
    base = ah / 2 - sh / 2 - (ah * 0.10 if back else 0)
    enter = lerp(ah * 0.6, 0, ease_out((t - i * 25) / 350))
    ex = lerp(0, ah * 0.6, ease_in((t - 1950) / 350))
    jump = ah * 0.06 * abs(math.sin(math.pi * (t - 350) / 450 + i * 0.45)) if 350 <= t <= 1950 else 0
    return x, base + enter + ex - jump


INTRO_MS = [70] * 12 + [130] * 5 + [65] * 24
INTRO_TOTAL = 280 + sum(INTRO_MS)


def intro_frame(t):
    t -= 280
    if t < 0: return 0
    for i, d in enumerate(INTRO_MS):
        if t < d: return i
        t -= d
    return len(INTRO_MS) - 1


def intro_pos(t, aw, ah, sw, sh):
    floor = ah / 2 - sh / 2
    y = lerp(-ah / 2 - sh, floor, ease_in(t / 280)) if t < 280 else floor
    return aw / 2 - sw * 0.6, y


# ------------------------------------------------------------------ drawing
def strip(name, fw):
    im = Image.open(RES / f"{name}.png").convert("RGBA")
    return [im.crop((i * fw, 0, (i + 1) * fw, im.height)) for i in range(im.width // fw)]


S = {
    "wm": strip("hero_idle_war_machine", 57), "cap": strip("hero_idle_captain_america", 45),
    "cap_throw": strip("hero_cap_throw", 45), "shield": strip("hero_shield_spin", 12),
    "portal": strip("hero_strange_portal", 75), "spidey": strip("hero_idle_spider_man", 53),
    "thor": strip("hero_idle_thor", 64), "iron": strip("hero_ironman_land", 42),
    "aura": strip("hero_strange_aura", 75),
}
ASSEMBLE = [("falcon", 80), ("doctor_strange", 78), ("vision", 53), ("scarlet_witch", 59), ("war_machine", 57),
            ("spider_man", 53), ("iron_man", 42), ("hawkeye", 45), ("black_widow", 43), ("captain_america", 45),
            ("hulk", 54), ("thor", 64), ("iron_man_standing", 45), ("black_panther", 41)]
S_ASM = [strip(f"hero_idle_{n}", w) for n, w in ASSEMBLE]


def sprite(canvas, fr, k, cx, cy, alpha=1.0):
    """Paste frame at pixel scale k with its CENTRE at (cx, cy) relative to the deck centre."""
    if alpha <= 0: return
    im = fr.resize((fr.width * k, fr.height * k), Image.NEAREST)
    if alpha < 1:
        a = np.array(im); a[..., 3] = (a[..., 3] * alpha).astype(np.uint8); im = Image.fromarray(a)
    x = int(round(CW / 2 + cx - im.width / 2)); y = int(round(CH / 2 + cy - im.height / 2))
    canvas.alpha_composite(im, (x, y)) if 0 <= x and 0 <= y and x + im.width <= CW and y + im.height <= CH \
        else paste_clipped(canvas, im, x, y)


def paste_clipped(canvas, im, x, y):
    x0, y0 = max(0, x), max(0, y)
    x1, y1 = min(CW, x + im.width), min(CH, y + im.height)
    if x1 <= x0 or y1 <= y0: return
    canvas.alpha_composite(im.crop((x0 - x, y0 - y, x1 - x, y1 - y)), (x0, y0))


def pixel_line(d, a, b, block, color):
    steps = max(1, int(max(abs(b[0] - a[0]), abs(b[1] - a[1])) / block))
    for i in range(steps + 1):
        t = i / steps
        x = math.floor((a[0] + (b[0] - a[0]) * t) / block) * block
        y = math.floor((a[1] + (b[1] - a[1]) * t) / block) * block
        d.rectangle([x, y, x + block - 1, y + block - 1], fill=color)


CARD_COLORS = [((255, 122, 69), (255, 193, 69)), ((123, 97, 255), (255, 95, 162)), ((34, 181, 115), (155, 225, 93))]
CARD_TEXT = [("Gratis Kopi Susu", "Grand Indonesia"), ("Festival Diskon 70%", "Pakuwon Mall"),
             ("Free Es Krim", "Mall Kelapa Gading")]


def make_card(i, w, h):
    c0, c1 = CARD_COLORS[i % 3]
    g = np.zeros((h, w, 4), np.uint8)
    t = np.linspace(0, 1, w)[None, :, None] * 0.6 + np.linspace(0, 1, h)[:, None, None] * 0.4
    g[..., :3] = (np.array(c0) * (1 - t) + np.array(c1) * t).astype(np.uint8)
    g[..., 3] = 255
    img = Image.fromarray(g)
    shade = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shade)
    for y in range(int(h * 0.45), h):
        sd.line([(0, y), (w, y)], fill=(11, 11, 22, int(238 * (y - h * 0.45) / (h * 0.55))))
    img.alpha_composite(shade)
    d = ImageDraw.Draw(img)
    title, place = CARD_TEXT[i % 3]
    d.text((18, h - 70), "PROMO · @mallhunt", fill=(230, 230, 230))
    d.text((18, h - 52), title, fill=(255, 255, 255))
    d.text((18, h - 34), "Lokasi: " + place, fill=(220, 220, 220))
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, w - 1, h - 1], radius=22, fill=255)
    img.putalpha(Image.fromarray(np.minimum(np.array(img)[..., 3], np.array(mask))))
    ImageDraw.Draw(img).rounded_rectangle([0, 0, w - 1, h - 1], radius=22, outline=(255, 255, 255, 40), width=1)
    return img


CARD_W, CARD_H = W, int(H * 0.88)
CARDS = [make_card(i, CARD_W, CARD_H) for i in range(6)]


def background():
    g = np.zeros((CH, CW, 4), np.uint8)
    t = np.abs(np.linspace(-1, 1, CH))[:, None, None]
    g[..., :3] = (np.array((27, 19, 64)) * (1 - t) + np.array((14, 16, 32)) * t).astype(np.uint8)
    g[..., 3] = 255
    return Image.fromarray(g)


BG = background()


def stack_scale(depth, p):
    p = clamp(abs(p), 0, 1); base = 1 - 0.07 * depth; nxt = 1 - 0.07 * (depth - 1)
    return base + (nxt - base) * p


def draw_card(canvas, card, cx, cy, rot=0.0, scale=1.0, alpha=1.0, dim=0.0, origin_bottom=False):
    if alpha <= 0 or scale <= 0: return
    w, h = max(1, int(card.width * scale)), max(1, int(card.height * scale))
    im = card.resize((w, h), Image.BILINEAR)
    if dim > 0:
        over = Image.new("RGBA", im.size, (11, 11, 22, int(255 * min(0.8, dim))))
        a = im.split()[3]; im = Image.alpha_composite(im, over); im.putalpha(a)
    if alpha < 1:
        a = np.array(im); a[..., 3] = (a[..., 3] * alpha).astype(np.uint8); im = Image.fromarray(a)
    if rot:
        im = im.rotate(-rot, resample=Image.BICUBIC, expand=True)
    yoff = (card.height - h) / 2 if origin_bottom else 0
    x = int(round(CW / 2 + cx - im.width / 2)); y = int(round(CH / 2 + cy + yoff - im.height / 2))
    paste_clipped(canvas, im, x, y)


def deck(canvas, top, off_x=0.0, off_y=0.0, scale=1.0, alpha=1.0, behind=None):
    p = clamp(off_x / (W * 0.32), -1, 1)
    for depth in (2, 1):
        s = stack_scale(depth, p)
        ty = (26 * depth - 26 * abs(p)) * 1.5
        draw_card(canvas, CARDS[(top + depth) % 6], 0, ty, scale=s, dim=0.35 * depth, origin_bottom=True)
    if behind: behind(canvas)
    draw_card(canvas, CARDS[top % 6], off_x, off_y, rot=p * 9, scale=scale, alpha=alpha)


def label(canvas, text):
    d = ImageDraw.Draw(canvas)
    d.rectangle([0, 0, CW, 22], fill=(0, 0, 0, 150))
    d.text((8, 5), text, fill=(255, 255, 255))


def save_gif(frames, name, title):
    out = []
    for f in frames:
        label(f, title)
        out.append(f.convert("RGB").quantize(colors=255, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE))
    out[0].save(OUT / f"{name}.gif", save_all=True, append_images=out[1:], duration=int(DT), loop=0, optimize=True)
    print(name, len(out), "frames", round((OUT / f"{name}.gif").stat().st_size / 1024), "KB")


def timeline(total_ms):
    return [i * DT for i in range(int(total_ms / DT) + 1)]


# ------------------------------------------------------------------ scenes
def scene_skip():
    k = pixel_scale(W, 57, 0.34); ww = 57 * k
    frames = []
    for t in timeline(1500):
        c = BG.copy()
        drag = -0.22 * W
        if t < 300:
            off = drag * FAST_OUT_SLOW_IN(t / 300); approach = 0; top = 0
        elif t < 520:
            off = drag; approach = LINEAR_OUT_SLOW_IN((t - 300) / 220); top = 0
        elif t < 1000:
            off = lerp(drag, -1.6 * W, FAST_OUT_LINEAR_IN((t - 520) / 480)); approach = 1; top = 0
        else:
            off = 0; approach = None; top = 1
        deck(c, top, off)
        if approach is not None and t >= 300:
            sprite(c, S["wm"][loop_frame(t - 300, 70, 16)], k, push_x(approach, off + W / 2, W, ww), -ww * 0.08)
        frames.append(c)
    save_gif(frames, "swipe_skip_war_machine", "Lewati: War Machine mendorong kartu")


def scene_save():
    k = pixel_scale(W, 45, 0.30)
    frames = []
    for t in timeline(2100):
        c = BG.copy()
        if t < 300:
            deck(c, 0, 0.25 * W * FAST_OUT_SLOW_IN(t / 300))
        elif t < 560:
            deck(c, 0, lerp(0.25 * W, 1.6 * W, FAST_OUT_SLOW_IN((t - 300) / 260)))
        else:
            deck(c, 1)
        r = t - 300
        if 0 < r < 1550:
            cx, cy, holding, sx, sy, sf = save_pose(r, W, H, 45 * k, 60 * k, 12 * k)
            fr = S["cap"][loop_frame(r, 110, 16)] if holding else S["cap_throw"][0]
            sprite(c, fr, k, cx, cy)
            if not holding:
                sprite(c, S["shield"][sf], k, sx, sy)
        frames.append(c)
    save_gif(frames, "swipe_save_cap_shield", "Simpan: Captain America melempar perisai")


def scene_undo():
    k = pixel_scale(W, 75, 0.95)
    frames = []
    for t in timeline(1900):
        c = BG.copy()
        if t < 300:
            deck(c, 1)
        else:
            u = t - 300
            a = strange_alpha(u)

            def behind(cv, u=u, a=a):
                if u < 1500 and a > 0:
                    sprite(cv, S["portal"][portal_frame(u, 40)], k, 0, 0, a)
            deck(c, 0, scale=emerge_scale(u), alpha=emerge_alpha(u), behind=behind)
        frames.append(c)
    save_gif(frames, "swipe_undo_strange_portal", "Kembali: Doctor Strange membuka portal")


def scene_cancel():
    k = pixel_scale(W, 53, 0.30); sw, sh = 53 * k, 53 * k
    frames = []
    x0 = 0.25 * W
    for t in timeline(1500):
        c = BG.copy()
        if t < 350:
            off = x0 * FAST_OUT_SLOW_IN(t / 350)
        elif t < 350 + 180:
            off = x0                                    # waits for the web to stick
        else:
            off = lerp(x0, 0, FAST_OUT_SLOW_IN((t - 530) / 420))   # reeled back in
        deck(c, 0, off)
        r = t - 350
        if 0 <= r < 950:
            pos = spidey_pos(r, W, H, sw, True)
            if web_visible(r):
                d = ImageDraw.Draw(c)
                hx, hy = web_hand(pos, sw, sh, True)
                tx, ty = web_target(off, 0, W, H, True)
                a = (CW / 2 + hx, CH / 2 + hy)
                b = (CW / 2 + tx, CH / 2 + ty)
                pixel_line(d, (a[0] + k, a[1]), (b[0] + k, b[1]), k, (200, 205, 216))
                pixel_line(d, a, b, k, (249, 249, 249))
            sprite(c, S["spidey"][loop_frame(r, 110, 16)], k, pos[0], pos[1])
        frames.append(c)
    save_gif(frames, "swipe_cancel_spider_web", "Batal: Spider-Man menarik kartu dengan jaring")


def scene_fast():
    k = pixel_scale(W, 64, 0.30); tw, th = 64 * k, 63 * k
    frames = []
    target = -0.15 * W
    for t in timeline(1200):
        c = BG.copy()
        if t < 120:
            deck(c, 0, target * t / 120)
        elif t < 380:
            deck(c, 0, lerp(target, -1.6 * W, FAST_OUT_SLOW_IN((t - 120) / 260)))
        else:
            deck(c, 1)
        r = t - 120
        if 0 <= r < 650:
            tx, ty = W / 2 - tw * 0.45, -H / 2 + th * 0.45
            if bolt_visible(r):
                pts = bolt_points(int(r / 45), CW / 2 + tx, CH / 2 + ty + th * 0.1, CW / 2 + target, CH / 2, 7, k * 6)
                d = ImageDraw.Draw(c)
                for (a, b) in zip(pts, pts[1:]):
                    pixel_line(d, (a[0] - k, a[1]), (b[0] - k, b[1]), k, (180, 255, 251))
                    pixel_line(d, (a[0] + k, a[1]), (b[0] + k, b[1]), k, (180, 255, 251))
                for (a, b) in zip(pts, pts[1:]):
                    pixel_line(d, a, b, k, (255, 255, 255))
            sprite(c, S["thor"][loop_frame(r, 110, 16)], k, tx, ty, thor_alpha(r))
        frames.append(c)
    save_gif(frames, "swipe_fast_thor_bolt", "Lempar cepat: petir Thor")


def scene_assemble():
    k = pixel_scale(W, 80, 0.24)
    frames = []
    for t in timeline(2400):
        c = BG.copy()
        deck(c, 2)
        for i, fr in enumerate(S_ASM):
            x, y = assemble_pose(t, i, len(S_ASM), W, H, fr[0].width * k, fr[0].height * k)
            sprite(c, fr[loop_frame(t + i * 37, 110, 16)], k, x, y)
        frames.append(c)
    save_gif(frames, "swipe_assemble", "Tiap 10 simpanan: Avengers Assemble")


def scene_intro():
    k = pixel_scale(W, 42, 0.32); sw, sh = 42 * k, 39 * k
    frames = []
    for t in timeline(INTRO_TOTAL + 200):
        c = BG.copy()
        deck(c, 0)
        if t < INTRO_TOTAL:
            x, y = intro_pos(t, W, H, sw, sh)
            sprite(c, S["iron"][intro_frame(t)], k, x, y)
        frames.append(c)
    save_gif(frames, "swipe_intro_iron_man", "Buka Mode Swipe: Iron Man mendarat lalu jadi debu")


def ping_pong(ms, frame_ms, count):
    """Port of HeroStageMath.pingPongFrame."""
    if count <= 1:
        return 0
    period = 2 * count - 2
    i = int(max(0, ms) // frame_ms) % period
    return i if i < count else period - i


def scene_empty():
    # StrangeAuraBadge(widthDp = 120): about 330 px of a 960 px deck on a phone -> same share of this preview.
    k = pixel_scale(W * 330 / 960, 75, 1.0)
    frames = []
    for t in timeline(94 * 60):
        c = BG.copy()
        sprite(c, S["aura"][ping_pong(t, 60, 48)], k, 0, -80)
        d = ImageDraw.Draw(c)
        lines = [("Semua kartu semua sudah dilihat", (255, 255, 255)), ("Tekan Sync di beranda untuk promo baru.", (190, 190, 205))]
        for j, (txt, col) in enumerate(lines):
            w = d.textlength(txt)
            d.text((CW / 2 - w / 2, CH / 2 + 10 + j * 22), txt, fill=col)
        d.rounded_rectangle([CW / 2 - 80, CH / 2 + 62, CW / 2 + 80, CH / 2 + 94], radius=16, fill=(123, 97, 255))
        w = d.textlength("Ulangi dari awal")
        d.text((CW / 2 - w / 2, CH / 2 + 72), "Ulangi dari awal", fill=(255, 255, 255))
        frames.append(c)
    save_gif(frames, "swipe_empty_strange_aura", "Dek selesai: Doctor Strange beraura api emas")


if __name__ == "__main__":
    scene_skip(); scene_save(); scene_undo(); scene_cancel(); scene_fast(); scene_assemble(); scene_intro()
    scene_empty()
