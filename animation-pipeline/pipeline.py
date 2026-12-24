#!/usr/bin/env python3
"""Pipeline sprite sheet animasi 13 hero (Newst) -> resep Pixelbolt.

Langkah:  inventory -> characters -> verify   (atau `all`)

* Sumber: gerbang-emas/assets/original_heroes/<hero>/badan.png (potongan piksel-persis
  dari dbxae9c-...png; dicek ulang di `inventory`). File asli hanya dibaca.
* Untuk tiap hero ditulis satu resep Pixelbolt (`<hero>.pixel.json`) berisi 9 animasi:
  idle, walk, run, jump, land, move, attack, special, ultimate. Badan asli masuk sebagai
  simbol grid (kunci palet = warna asli, tanpa kuantisasi); gerak = stamp simbol itu
  (geser, condong per-baris, squash/stretch nearest) dan efek = operasi Pixelbolt
  (elips, garis, piksel, siluet ber-remap untuk aura/kilat/bayangan sisa).
* Pixelbolt 0.26.0 (MIT, github.com/skulitom/Pixelbolt) yang merender sheet, atlas,
  frame, APNG, GIF dan preview.html, serta membuat link playground bila muat.
* Siklus jalan 5 hero yang kakinya terpisah dibuat dengan `pixelbolt import --cutout`
  (piksel kaki asli dipindah/diayun, tidak digambar baru).
* Tidak ada video: hasilnya sprite sheet animasi seperti di Pixelbolt playground.
"""
import argparse
import hashlib
import json
import math
import os
import shutil
import subprocess
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
P = lambda *p: os.path.join(ROOT, *p)
OUT = P('output', 'animations')
SOURCE_SHEET = 'dbxae9c-fafb1ccc-7978-49a0-a555-ceb19548aff8.png'
HERO_DIR = P('gerbang-emas', 'assets', 'original_heroes')
TIMELINE = P('gerbang-emas', 'documentation', 'emergence_timeline.json')
PIXELBOLT = ['npx', '-y', 'pixelbolt@0.26.0']
PLAYGROUND_LIMIT = 16384          # batas panjang link `pixelbolt share`
SCALE = 4                         # salinan frame @4x (sama dengan avengers-13/)
BG = (0x0b, 0x0f, 0x1a)

CATEGORIES = ['idle', 'walk', 'run', 'jump', 'land', 'move', 'attack', 'special', 'ultimate']
FPS = {'idle': 8, 'walk': 10, 'run': 14, 'jump': 12, 'land': 12, 'move': 10, 'attack': 14,
       'special': 12, 'ultimate': 14}
LOOP = {'idle': True, 'walk': True, 'run': True, 'jump': False, 'land': False, 'move': True,
        'attack': False, 'special': True, 'ultimate': False}
# kunci aksi untuk AvengersSheetManifest di app (kunci yang tidak dikenal diabaikan loader)
LOADER_KEY = {'idle': 'idle', 'walk': 'walk', 'run': 'run', 'jump': 'jump', 'attack': 'attack',
              'special': 'cast', 'land': 'land', 'move': 'move', 'ultimate': 'ultimate'}

# facing = arah hadap gambar asli; move = jenis gerak pindah; motif = efek khas;
# cutout = siklus jalan Pixelbolt dari piksel kaki asli (hanya bila kaki terpisah jelas).
HERO_CFG = {
    'hawkeye':         dict(facing='left',  accent=(168, 92, 214), motif='burst',     move='dash',  cutout=True),
    'iron-man':        dict(facing='right', accent=(255, 196, 64), motif='beam',      move='fly',   cutout=True),
    'captain-america': dict(facing='left',  accent=(90, 150, 255), motif='ring',      move='dash',  cutout=True),
    'vision':          dict(facing='left',  accent=(255, 214, 90), motif='beam',      move='fly',   cutout=False),
    'thor':            dict(facing='left',  accent=(120, 230, 255), motif='lightning', move='fly',  cutout=False),
    'scarlet-witch':   dict(facing='right', accent=(255, 60, 160), motif='orbit',     move='fly',   cutout=False),
    'black-widow':     dict(facing='left',  accent=(120, 220, 255), motif='lightning', move='dash', cutout=False),
    'hulk':            dict(facing='right', accent=(120, 220, 90), motif='quake',     move='leap',  cutout=True),
    'spider-man':      dict(facing='left',  accent=(230, 60, 60), motif='burst',      move='swing', cutout=False),
    'war-machine':     dict(facing='left',  accent=(255, 140, 40), motif='beam',      move='fly',   cutout=False),
    'falcon':          dict(facing='right', accent=(230, 70, 70), motif='burst',      move='fly',   cutout=False),
    'black-panther':   dict(facing='right', accent=(170, 110, 255), motif='ring',     move='dash',  cutout=True),
    'doctor-strange':  dict(facing='right', accent=(255, 190, 40), motif='orbit',     move='fly',   cutout=False),
}
PADX, PADTOP, PADBOT = 26, 34, 10
SIL_ALPHA = 160                   # siluet (aura/kilat/bayangan sisa) hanya dari piksel inti, bukan cahaya tipis


def sha256(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for b in iter(lambda: f.read(1 << 20), b''):
            h.update(b)
    return h.hexdigest()


def load_rgba(path):
    return np.asarray(Image.open(path).convert('RGBA')).copy()


def save_png(arr, path, scale=1):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im = Image.fromarray(arr, 'RGBA')
    if scale != 1:
        im = im.resize((im.width * scale, im.height * scale), Image.NEAREST)
    im.save(path, optimize=True)


def timeline():
    return json.load(open(TIMELINE))


def hero_order():
    return [h['slug'] for h in timeline()['hero']]


# ----------------------------------------------------------------------------- inventory
def tracked_originals():
    files = [SOURCE_SHEET]
    for d in ('avengers-13', 'heroes'):
        files += [f'{d}/{f}' for f in sorted(os.listdir(P(d))) if f.endswith('.png')]
    for h in sorted(os.listdir(HERO_DIR)):
        if os.path.isdir(os.path.join(HERO_DIR, h)):
            files += [f'gerbang-emas/assets/original_heroes/{h}/{f}' for f in sorted(os.listdir(os.path.join(HERO_DIR, h)))]
    files.append('gerbang-emas/assets/original_heroes/manifest.json')
    return files


def image_info(rel):
    path = P(rel)
    info = {'file': rel, 'bytes': os.path.getsize(path), 'sha256': sha256(path)}
    if rel.endswith('.png'):
        im = Image.open(path)
        a = np.asarray(im.convert('RGBA'))[..., 3]
        info.update(width=im.width, height=im.height, mode=im.mode,
                    has_alpha=im.mode in ('RGBA', 'LA', 'PA') or 'transparency' in im.info,
                    transparent_px=int((a == 0).sum()), semi_transparent_px=int(((a > 0) & (a < 255)).sum()),
                    opaque_px=int((a == 255).sum()))
    return info


def cmd_inventory(_):
    os.makedirs(OUT, exist_ok=True)
    files = tracked_originals()
    inv = [image_info(f) for f in files]
    man = json.load(open(os.path.join(HERO_DIR, 'manifest.json')))
    src = load_rgba(P(SOURCE_SHEET))
    chars = []
    for slug in hero_order():
        b = man['hero'][slug]['bagian']['badan']
        cut = load_rgba(os.path.join(HERO_DIR, slug, 'badan.png'))
        box = src[b['y']:b['y'] + b['h'], b['x']:b['x'] + b['w']]
        m = cut[..., 3] > 0
        a13 = load_rgba(P('avengers-13', f'{slug}.png'))
        a13_is_4x = bool((a13[::4, ::4].repeat(4, 0).repeat(4, 1) == a13).all())
        chars.append({
            'slug': slug, 'name': man['hero'][slug]['nama'], 'no': man['hero'][slug]['no'],
            'pipeline_source': f'gerbang-emas/assets/original_heroes/{slug}/badan.png',
            'cutout_matches_source_sheet': bool((box[m] == cut[m]).all()),
            'source_rect': [b['x'], b['y'], b['w'], b['h']],
            'other_parts': sorted(k for k in man['hero'][slug]['bagian'] if k != 'badan'),
            'avengers13_file': f'avengers-13/{slug}.png', 'avengers13_is_exact_4x': a13_is_4x,
            'avengers13_native_size': [a13.shape[1] // 4, a13.shape[0] // 4],
            'heroes_1024_file': f'heroes/{slug}.png',
        })
    existing = {
        'gerbang-emas/animation/portal/belakang': len(os.listdir(P('gerbang-emas/animation/portal/belakang'))),
        'gerbang-emas/animation/portal/depan': len(os.listdir(P('gerbang-emas/animation/portal/depan'))),
        'gerbang-emas/animation/portal_opening': len(os.listdir(P('gerbang-emas/animation/portal_opening'))),
        'gerbang-emas/spritesheets': sorted(os.path.relpath(os.path.join(d, f), ROOT) for d, _, fs in os.walk(P('gerbang-emas/spritesheets')) for f in fs),
        'intro-portal/efek': {k: len(os.listdir(P('intro-portal/efek', k))) for k in sorted(os.listdir(P('intro-portal/efek')))},
        'strange-pixel/frames': {k: len(os.listdir(P('strange-pixel/frames', k))) for k in sorted(os.listdir(P('strange-pixel/frames')))},
        'app/src/main/assets/avengers': sorted(os.path.relpath(os.path.join(d, f), ROOT) for d, _, fs in os.walk(P('app/src/main/assets/avengers')) for f in fs)[:60],
        'gerbang-emas/renders/final': sorted(os.listdir(P('gerbang-emas/renders/final'))),
    }
    notes = [
        'avengers-13/<hero>.png adalah perbesaran 4x persis dari kotak di PNG sumber; kotak itu ikut memuat piksel tetangga '
        '(mis. doctor-strange.png berisi lingkaran emas yang menutupi badan). Pipeline memakai potongan badan.png yang bersih.',
        'heroes/<hero>.png (1024x1024) adalah versi gambar lain (bukan perbesaran integer sumber); diinventaris, tidak dipakai.',
        'Status lisensi PNG sumber tidak tercatat di repo (THIRD_PARTY_NOTICES.md tidak menyebutnya). Hasil di output/ adalah turunan '
        'dari gambar itu dan mewarisi statusnya.',
    ]
    data = {'originals': inv, 'characters': chars, 'existing_animation_assets': existing, 'notes': notes}
    json.dump(data, open(os.path.join(OUT, 'inventory.json'), 'w'), indent=1, ensure_ascii=False)
    # snapshot hash untuk dibandingkan di verify
    json.dump({i['file']: i['sha256'] for i in inv}, open(os.path.join(OUT, 'original_hashes.json'), 'w'), indent=1)
    lines = ['# Inventaris aset', '', '| # | Hero | Sumber pipeline | Ukuran | Cocok dgn PNG sumber | avengers-13 4x |', '|---|---|---|---|---|---|']
    for c in chars:
        r = c['source_rect']
        lines.append(f"| {c['no']} | {c['name']} | `{c['pipeline_source']}` | {r[2]}x{r[3]} | {'ya' if c['cutout_matches_source_sheet'] else 'TIDAK'} | {'ya' if c['avengers13_is_exact_4x'] else 'tidak'} |")
    lines += ['', '## Berkas asli (SHA-256)', '', '| Berkas | Ukuran | Mode | Alpha | SHA-256 |', '|---|---|---|---|---|']
    for i in inv:
        lines.append(f"| `{i['file']}` | {i.get('width', '-')}x{i.get('height', '-')} | {i.get('mode', '-')} | "
                     f"{'ya' if i.get('has_alpha') else '-'} | `{i['sha256']}` |")
    lines += ['', '## Catatan', ''] + [f'- {n}' for n in notes]
    open(os.path.join(OUT, 'INVENTORY.md'), 'w').write('\n'.join(lines) + '\n')
    print(f'inventory: {len(inv)} berkas asli, {len(chars)} hero, semua cocok={all(c["cutout_matches_source_sheet"] for c in chars)}')




# ----------------------------------------------------------------------------- transformasi (non-destruktif)
def hexc(rgb, a=255):
    a = int(max(0, min(255, round(a))))
    return '#%02x%02x%02x%02x' % (int(rgb[0]), int(rgb[1]), int(rgb[2]), a)


def rng(seed):
    return np.random.default_rng(seed)


# ----------------------------------------------------------------------------- resep Pixelbolt
class Recipe:
    """Mengumpulkan palet, simbol (varian badan) dan frame berisi operasi Pixelbolt."""

    def __init__(self, name, w, h):
        self.name, self.w, self.h = name, w, h
        self.palette = {}        # kunci (1 karakter) -> warna
        self.color_key = {}      # rgba tuple -> kunci
        self.symbols = {}
        self.variants = {}       # id -> (nama simbol, nama siluet, w, h)
        self.frames = []
        self.hidden = []         # frame sumber tersembunyi (tidak masuk animasi mana pun)
        self.animations = {}
        self.full_color = False  # True: >255 warna -> sumber disimpan sebagai frame tersembunyi

    def key_for(self, rgba):
        """Warna -> (grup, kunci). Palet Pixelbolt maksimal 256 warna, jadi warna ke-256 dst. masuk
        grup berikutnya: kuncinya dipakai ulang dan warnanya dikembalikan lewat `remap` saat copy."""
        idx = self.color_key.get(rgba)
        if idx is None:
            idx = len(self.color_key)
            self.color_key[rgba] = idx
            if idx < 255:
                self.palette[chr(0x4E00 + idx)] = hexc(rgba[:3], rgba[3])
        return idx // 255, chr(0x4E00 + idx % 255)

    def source(self, sid, arr):
        """Daftarkan gambar sumber (badan asli / frame jalan Pixelbolt) sebagai simbol grid per grup
        warna, plus siluetnya (kunci 'S', diwarnai lewat remap saat dipakai)."""
        if sid not in self.variants and self.full_color:
            # >255 warna: palet Pixelbolt maks 256, jadi badan asli disimpan sekali sebagai frame
            # tersembunyi berisi piksel warna penuh; frame animasi memakai `copy` dari frame itu.
            h, w = arr.shape[:2]
            name = f'src-{sid}'
            ys, xs = np.nonzero(arr[..., 3])
            self.hidden.append({'name': name, 'duration': 100, 'ops': [], 'pixels': [
                {'x': int(x), 'y': int(y), 'color': hexc(arr[y, x, :3], arr[y, x, 3])} for y, x in zip(ys, xs)]})
            sil = [''.join('S' if arr[y, x, 3] >= SIL_ALPHA else '.' for x in range(w)) for y in range(h)]
            base = f's{len(self.variants)}'
            self.symbols[base + 'x'] = sil
            self.variants[sid] = ([('frame', name)], base + 'x', w, h)
        if sid not in self.variants:
            h, w = arr.shape[:2]
            grids, remaps, sil = {}, {}, []
            for y in range(h):
                t = []
                for x in range(w):
                    p = arr[y, x]
                    if p[3] == 0:
                        t.append('.')
                        continue
                    rgba = tuple(int(v) for v in p)
                    g, k = self.key_for(rgba)
                    grids.setdefault(g, [['.'] * w for _ in range(h)])[y][x] = k
                    if g:
                        remaps.setdefault(g, {})[k] = hexc(rgba[:3], rgba[3])
                    t.append('S' if rgba[3] >= SIL_ALPHA else '.')
                sil.append(''.join(t))
            base = f's{len(self.variants)}'
            parts = []
            for g in sorted(grids):
                n = f'{base}g{g}' if g else base
                self.symbols[n] = [''.join(r) for r in grids[g]]
                parts.append((n, remaps.get(g)))
            self.symbols[base + 'x'] = sil
            self.variants[sid] = (parts, base + 'x', w, h)
        return self.variants[sid]

    def doc(self):
        pal = dict(self.palette)
        pal['S'] = '#ffffffff'
        return {'version': 1, 'name': self.name, 'width': self.w, 'height': self.h, 'palette': pal,
                'symbols': self.symbols, 'frames': self.hidden + self.frames, 'animations': self.animations}


class Frame:
    def __init__(self, hero):
        self.h = hero
        self.ops = []

    # --- badan ---------------------------------------------------------------
    def body(self, src, k=0, sy=1.0, dx=0, dy=0, anchor=None, tint=None, alpha=None):
        """Gambar sumber `src` dengan condong k (baris atas bergeser k px, kaki tetap) dan squash
        vertikal sy (nearest), berjangkar tengah-bawah di pivot (+dx, dy). Disusun dari operasi
        `copy` pita-baris simbol asli, jadi piksel yang tampil selalu piksel asli.
        tint/alpha: pakai siluet ber-remap (aura, kilat, bayangan sisa)."""
        n, ns, w, h = self.h.recipe.variants[src]
        nh = max(1, int(round(h * sy)))
        pad = abs(int(k))
        vw = w + 2 * pad
        if anchor is None:
            x0, y0 = self.h.px - vw // 2 + dx, self.h.gy - nh + dy
        else:
            x0, y0 = anchor[0] + dx - (vw - anchor[2]) // 2, anchor[1] + dy
        rows = []
        for y in range(nh):
            sr = min(h - 1, int((y + 0.5) * h / nh))
            sh = int(round(k * (nh - 1 - y) / max(1, nh - 1)))
            if rows and rows[-1][2] == sh and rows[-1][0] + rows[-1][1] == sr and rows[-1][3] + rows[-1][1] == y:
                rows[-1][1] += 1
            else:
                rows.append([sr, 1, sh, y])
        parts = n if tint is None else [(ns, {'S': hexc(tint, alpha)})]
        for sym, remap in parts:
            for sr, cnt, sh, y in rows:
                if sym == 'frame':
                    op = {'op': 'copy', 'from': remap, 'sx': 0, 'sy': sr, 'w': w, 'h': cnt, 'x': x0 + pad + sh, 'y': y0 + y}
                    self.ops.append(op)
                    continue
                op = {'op': 'copy', 'symbol': sym, 'sx': 0, 'sy': sr, 'w': w, 'h': cnt, 'x': x0 + pad + sh, 'y': y0 + y}
                if remap:
                    op['remap'] = remap
                self.ops.append(op)

    def aura(self, src, k, sy, r, rgb, a, dx=0, dy=0, anchor=None):
        offs = [(ox, oy) for oy in range(-r, r + 1) for ox in range(-r, r + 1)
                if (ox or oy) and ox * ox + oy * oy <= r * r + (1 if r == 1 else 0)]
        for ox, oy in offs:
            self.body(src, k, sy, dx + ox, dy + oy, anchor, tint=rgb, alpha=a)

    # --- efek ------------------------------------------------------------------
    def px(self, x, y, rgb, a):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < self.h.W and 0 <= y < self.h.H and a >= 8:
            self.ops.append({'op': 'pixel', 'x': x, 'y': y, 'color': hexc(rgb, a)})

    def line(self, x, y, x2, y2, rgb, a=255):
        self.ops.append({'op': 'line', 'x': int(round(x)), 'y': int(round(y)), 'x2': int(round(x2)),
                         'y2': int(round(y2)), 'color': hexc(rgb, a)})

    def ellipse(self, cx, cy, rx, ry, rgb, a, filled=False):
        rx, ry = max(1, int(round(rx))), max(1, int(round(ry)))
        if a >= 8:
            self.ops.append({'op': 'ellipse', 'x': int(round(cx)) - rx, 'y': int(round(cy)) - ry, 'w': 2 * rx + 1,
                             'h': 2 * ry + 1, 'color': hexc(rgb, a), 'filled': filled})

    def rect(self, x, y, w, h, rgb, a):
        self.ops.append({'op': 'rect', 'x': int(round(x)), 'y': int(round(y)), 'w': max(1, int(w)), 'h': max(1, int(h)),
                         'color': hexc(rgb, a), 'filled': True})

    def shadow(self, cx, w, strength=1.0):
        self.ellipse(cx, self.h.gy, max(2, w * 0.42), 2, (0, 0, 0), 80 * strength, filled=True)

    def dust(self, cx, t, seed, spread=1.0, n=10):
        r = rng(seed)
        gy = self.h.gy
        for i in range(n):
            side = -1 if i % 2 else 1
            vx = side * (2 + r.random() * 6) * spread
            vy = -(0.5 + r.random() * 3) * spread
            x = cx + side * 3 + vx * t
            y = min(gy, gy - 1 + vy * t + 4 * t * t)
            g = int(170 + r.random() * 50)
            self.px(x, y, (g, g - 10, g - 30), 220 * (1 - t))

    def speed_lines(self, x, y0, y1, direction, t, rgb, seed, n=6):
        r = rng(seed)
        for _ in range(n):
            y = y0 + r.random() * (y1 - y0)
            ln = 4 + int(r.random() * 9)
            off = (t * 14 + r.random() * 10) % 16
            xa = x - direction * off
            self.line(xa, y, xa - direction * (ln // 2), y, rgb, 210)
            self.line(xa - direction * (ln // 2 + 1), y, xa - direction * ln, y, rgb, 90)

    def particles(self, cx, cy, t, rgb, seed, mode='rise', n=16, radius=20):
        r = rng(seed)
        for i in range(n):
            ph = (r.random() + t) % 1.0
            ang = r.random() * 2 * math.pi
            if mode == 'rise':
                x = cx + (r.random() - 0.5) * radius * 1.6 + math.sin(ph * 6 + i) * 1.5
                y = cy + radius * 0.4 - ph * radius * 1.6
                a = 255 * math.sin(math.pi * ph)
            elif mode == 'converge':
                d = radius * (1 - ph)
                x, y, a = cx + math.cos(ang) * d, cy + math.sin(ang) * d * 0.8, 255 * ph
            else:
                d = radius * ph
                x, y, a = cx + math.cos(ang) * d, cy + math.sin(ang) * d * 0.8, 255 * (1 - ph)
            self.px(x, y, rgb, a)
            if i % 5 == 0:
                self.px(x, y - 1, (255, 255, 255), a * 0.6)

    def bolt(self, x0, y0, x1, y1, seed, rgb):
        r = rng(seed)
        n = max(3, int(math.hypot(x1 - x0, y1 - y0) / 4))
        pts = [(x0, y0)] + [(x0 + (x1 - x0) * i / n + (r.random() - 0.5) * 6, y0 + (y1 - y0) * i / n + (r.random() - 0.5) * 6)
                            for i in range(1, n)] + [(x1, y1)]
        for (ax, ay), (bx, by) in zip(pts, pts[1:]):
            self.line(ax, ay, bx, by, rgb)

    def beam(self, x, y, direction, length, thick, rgb, a):
        length = int(length)
        if length < 2:
            return
        x0 = x if direction > 0 else x - length
        self.rect(x0, y - thick, length, 2 * thick + 1, rgb, a)
        self.rect(x0, y - max(0, thick - 1), length, 2 * max(0, thick - 1) + 1, (255, 255, 255), a)


class Hero:
    def __init__(self, slug):
        self.slug = slug
        self.cfg = HERO_CFG[slug]
        self.spr = load_rgba(os.path.join(HERO_DIR, slug, 'badan.png'))
        self.h, self.w = self.spr.shape[:2]
        self.W = self.w + 2 * PADX
        self.H = self.h + PADTOP + PADBOT
        self.gy = self.H - PADBOT          # garis tanah = pivot y
        self.px = self.W // 2              # pivot x
        self.rx = self.px - self.w // 2    # posisi istirahat sprite (kiri-atas)
        self.ry = self.gy - self.h
        self.dir = -1 if self.cfg['facing'] == 'left' else 1
        self.acc = self.cfg['accent']
        self.recipe = Recipe(slug, self.W, self.H)
        self.walk = None                   # frame jalan Pixelbolt (h+8 x w+8, badan di (4,4))
        self.walk_info = None

    # varian badan (di-cache di resep sebagai simbol)
    def v(self, k=0, sy=1.0):
        return 'b', k, sy

    def wv(self, i, k=0):
        return f'w{i}', k, 1.0

    def register(self):
        srcs = [self.spr] + (list(self.walk) if self.walk is not None else [])
        colors = {tuple(p) for a in srcs for p in a[a[..., 3] > 0].reshape(-1, 4)}
        self.recipe.full_color = len(colors) > 255
        self.recipe.source('b', self.spr)
        if self.walk is not None:
            for i, f in enumerate(self.walk):
                self.recipe.source(f'w{i}', f)

    def walk_anchor(self):
        return (self.rx - 4, self.ry - 4, self.w + 8)

    def frame(self, cat, i, f):
        self.recipe.frames.append({'name': f'{cat}-{i}', 'duration': int(round(1000 / FPS[cat])), 'ops': f.ops})

    # --- kategori --------------------------------------------------------------
    def idle(self):
        dys = [0, 0, 1, 1, 1, 1, 0, 0]
        ks = [0, 1, 1, 0, 0, -1, -1, 0]
        breath = [0, 0, 0, 1, 1, 0, 0, 0]
        fly = self.cfg['move'] == 'fly'
        for i in range(8):
            f = Frame(self)
            f.shadow(self.px, self.w)
            f.body(*self.v(ks[i], (self.h - breath[i]) / self.h), dy=dys[i] - (1 if fly and 2 <= i <= 5 else 0))
            self.frame('idle', i, f)
        return dict(technique='stamp badan asli: bob 1px + condong 1px + napas 1 baris (squash nearest)', limitation=None)

    def walk_cat(self):
        if self.walk is not None:
            for i in range(8):
                f = Frame(self)
                f.shadow(self.px, self.w)
                f.body(*self.wv(i), anchor=self.walk_anchor())
                if i in (0, 4):
                    f.dust(self.px - self.dir * 4, 0.3, 11 + i, 0.6, 4)
                self.frame('walk', i, f)
            return dict(technique='Pixelbolt import --cutout: piksel kaki asli dipisah dan diayun (8 frame)',
                        limitation=None, pixelbolt=self.walk_info)
        dys = [0, -1, -1, 0, 0, -1, -1, 0]
        ks = [1, 2, 1, 0, 1, 2, 1, 0]
        for i in range(8):
            f = Frame(self)
            f.shadow(self.px, self.w)
            f.body(*self.v(self.dir * ks[i], (self.h - (1 if i in (0, 4) else 0)) / self.h), dy=dys[i])
            if i in (0, 4):
                f.dust(self.px - self.dir * 4, 0.3, 11 + i, 0.6, 4)
            self.frame('walk', i, f)
        return dict(technique='stamp badan asli: bob 1px + condong + squash kontak',
                    limitation='Tanpa siklus kaki: kaki di gambar asli tidak terpisah / tertutup efek / hero melayang. '
                               'Siklus kaki sungguhan butuh gambar pose baru.',
                    pixelbolt=self.walk_info)

    def run(self):
        dys = [0, -2, -1, 0, -2, -1]
        widx = (0, 1, 3, 4, 5, 7)
        for i in range(6):
            f = Frame(self)
            f.shadow(self.px, self.w, 0.8)
            f.speed_lines(self.px - self.dir * (self.w // 2 + 2), self.ry + 4, self.gy - 2, self.dir, i / 6, (230, 230, 240), 40 + i)
            if self.walk is not None:
                v = self.wv(widx[i], self.dir * 3)
                f.body(*v, -self.dir * 5, dys[i], self.walk_anchor(), tint=self.acc, alpha=90)
                f.body(*v, 0, dys[i], self.walk_anchor())
            else:
                v = self.v(self.dir * 3)
                f.body(*v, -self.dir * 5, dys[i], tint=self.acc, alpha=90)
                f.body(*v, 0, dys[i])
            if i in (0, 3):
                f.dust(self.px - self.dir * 6, 0.45, 21 + i, 0.9, 6)
            self.frame('run', i, f)
        if self.walk is not None:
            return dict(technique='frame jalan Pixelbolt dipercepat + condong 3px + bayangan sisa + garis laju', limitation=None)
        return dict(technique='stamp badan asli: condong 3px + bob 2px + bayangan sisa + garis laju',
                    limitation='Tanpa siklus kaki lari (butuh gambar pose baru).')

    def jump(self):
        keys = [(0, .88), (-6, 1.10), (-14, 1.06), (-20, 1.0), (-22, 1.0), (-18, 1.0), (-10, 1.06), (-3, 1.08)]
        for i, (dy, sy) in enumerate(keys):
            f = Frame(self)
            f.shadow(self.px, self.w * (1 + dy / 60), 1 + dy / 40)
            if i in (1, 2):
                f.dust(self.px, 0.25 if i == 1 else 0.55, 31, 1.0, 8)
            f.body(*self.v(0, sy), dy=dy)
            self.frame('jump', i, f)
        return dict(technique='stamp badan asli: antisipasi squash -> stretch -> puncak -> turun',
                    limitation='Kaki tidak ditekuk (butuh pose baru).')

    def land(self):
        keys = [(-3, 1.08, None), (0, .84, 0.15), (0, .90, 0.4), (0, 1.03, 0.65), (0, 1.0, 0.85), (0, 1.0, None)]
        for i, (dy, sy, dt) in enumerate(keys):
            f = Frame(self)
            f.shadow(self.px, self.w)
            f.body(*self.v(0, sy), dy=dy)
            if dt is not None:
                f.dust(self.px, dt, 51, 1.3, 12)
            self.frame('land', i, f)
        return dict(technique='stamp badan asli: squash tumbukan + pantul + debu', limitation=None)

    def move(self):
        mv = self.cfg['move']
        for i in range(8):
            t = i / 8
            f = Frame(self)
            if mv == 'fly':
                dy = -10 + int(round(-2 * math.sin(2 * math.pi * t)))
                f.shadow(self.px, self.w * 0.7, 0.5)
                f.particles(self.px - self.dir * 6, self.gy - 6, t, self.acc, 61, 'rise', 10, 14)
                v = self.v(self.dir * 2)
                f.body(*v, -self.dir * 6, dy + 1, tint=self.acc, alpha=64)
                f.body(*v, 0, dy)
            elif mv == 'swing':
                ang = math.sin(2 * math.pi * t)
                dx, dy = int(round(10 * ang)), int(round(-14 + 4 * abs(ang)))
                f.line(self.px, 0, self.px + dx, self.gy - self.h + dy + 2, (235, 235, 245), 230)
                f.shadow(self.px + dx, self.w * 0.7, 0.5)
                f.body(*self.v(int(round(-2 * ang))), dx=dx, dy=dy)
            else:
                hop = 16 if mv == 'leap' else 6
                dy = -int(round(hop * math.sin(math.pi * t)))
                f.shadow(self.px, self.w * (1 + dy / 60), 1 + dy / 40)
                f.speed_lines(self.px - self.dir * (self.w // 2), self.ry + 6, self.gy - 3, self.dir, t, (230, 230, 240), 70 + i, 5)
                v = self.v(self.dir * 2)
                f.body(*v, -self.dir * 7, dy, tint=self.acc, alpha=77)
                f.body(*v, 0, dy)
                if i == 0:
                    f.dust(self.px, 0.4, 71, 1.0, 8)
            self.frame('move', i, f)
        label = {'fly': 'fly: melayang + jejak partikel', 'swing': 'swing: berayun pada tali jaring',
                 'dash': 'dash: lompatan rendah + bayangan sisa', 'leap': 'leap: lompatan tinggi + bayangan sisa'}[mv]
        return dict(technique='stamp badan asli, ' + label, variant=mv, limitation=None)

    def impact(self, f, x, y, t, big=1.0):
        motif = self.cfg['motif']
        if motif == 'beam':
            f.beam(x, y, self.dir, (self.W // 2) * min(1, t * 2 + 0.3) * big, 1 + int(big), self.acc, 255 * (1 - t * 0.6))
        elif motif == 'lightning':
            for j in range(2 + int(big)):
                f.bolt(x, y, x + self.dir * (14 + 6 * j) * big, y + (j - 1) * 8, 90 + j + int(t * 10), self.acc)
        elif motif == 'quake':
            for j in range(3):
                f.ellipse(x, self.gy, (6 + 10 * t + 5 * j) * big, (2 + 3 * t + j) * big, self.acc, 220 * (1 - t))
        else:
            f.ellipse(x, y, (3 + 10 * t) * big, (3 + 10 * t) * big, (255, 255, 255), 255 * (1 - t))
            f.particles(x, y, t, self.acc, 99, 'burst', 14, 12 * big)

    def attack(self):
        keys = [(0, 0, 0), (-2, -2, 0), (-3, -3, 0), (8, 3, 77), (9, 2, 38), (6, 1, 0), (2, 0, 0), (0, 0, 0)]
        for i, (dx, k, fl) in enumerate(keys):
            f = Frame(self)
            f.shadow(self.px + self.dir * dx, self.w)
            v = self.v(self.dir * k)
            if i in (3, 4):
                f.body(*v, self.dir * (dx - 5), 0, tint=self.acc, alpha=90)
            f.body(*v, self.dir * dx)
            if fl:
                f.body(*v, self.dir * dx, tint=(255, 255, 255), alpha=fl)
            if i in (3, 4, 5):
                self.impact(f, self.px + self.dir * (self.w // 2 + dx + 2), self.gy - self.h * 0.55, (i - 3) / 3)
            self.frame('attack', i, f)
        return dict(technique=f'stamp badan asli: ancang -> terjang + kilat putih; benturan "{self.cfg["motif"]}"',
                    limitation='Lengan/senjata tidak bergerak terpisah (butuh pose serang baru).', events={'hit_frame': 3})

    def special(self):
        motif = self.cfg['motif']
        cy = self.gy - self.h // 2
        base = self.v(0)
        for i in range(10):
            t = i / 10
            f = Frame(self)
            f.shadow(self.px, self.w)
            if motif == 'orbit':
                for j in range(10):
                    a = 2 * math.pi * (j / 10 + t)
                    if math.sin(a) < 0:
                        f.px(self.px + math.cos(a) * (self.w * 0.6), cy + math.sin(a) * 6, self.acc, 150)
            elif motif == 'ring':
                f.ellipse(self.px, self.gy, self.w * (0.5 + 0.25 * t), 3 + 2 * t, self.acc, 230 * (1 - t))
            f.aura(*base, 1 + (i % 2), self.acc, 150 + 60 * math.sin(2 * math.pi * t))
            f.body(*base)
            f.body(*base, tint=self.acc, alpha=255 * (0.12 + 0.1 * math.sin(2 * math.pi * t)))
            if motif == 'orbit':
                for j in range(10):
                    a = 2 * math.pi * (j / 10 + t)
                    if math.sin(a) >= 0:
                        f.px(self.px + math.cos(a) * (self.w * 0.6), cy + math.sin(a) * 6, self.acc, 255)
            if motif == 'lightning':
                f.bolt(self.px + (i % 3 - 1) * 8, self.ry - 8, self.px + ((i + 1) % 3 - 1) * 10, self.gy - 4, 120 + i, self.acc)
            elif motif in ('beam', 'quake'):
                f.particles(self.px, cy, t, self.acc, 130, 'converge', 16, self.w * 0.8)
            else:
                f.particles(self.px, self.gy - 4, t, self.acc, 131, 'rise', 14, self.w * 0.6)
            self.frame('special', i, f)
        return dict(technique=f'aura berdenyut (siluet asli digeser 1-2px) + rona warna + motif "{motif}"', limitation=None)

    def ultimate(self):
        cy = self.gy - self.h // 2
        base = self.v(0)
        for i in range(14):
            f = Frame(self)
            f.shadow(self.px, self.w)
            if i < 6:
                f.particles(self.px, cy, i / 6, self.acc, 150, 'converge', 24, self.w)
                f.aura(*base, 1 + (i >= 3), self.acc, 120 + 20 * i, dy=-(i // 2))
                f.body(*base, dy=-(i // 2))
                f.body(*base, dy=-(i // 2), tint=self.acc, alpha=255 * 0.05 * i)
            elif i == 6:
                f.aura(*base, 2, (255, 255, 255), 255, dy=-3)
                f.body(*base, dy=-3)
                f.body(*base, dy=-3, tint=(255, 255, 255), alpha=230)
            else:
                t = (i - 7) / 7
                f.ellipse(self.px, self.gy, (self.W / 2 - 2) * (0.2 + 0.8 * t), 3 + 7 * t, (255, 255, 255), 255 * (1 - t))
                f.ellipse(self.px, self.gy, (self.W / 2 - 2) * (0.1 + 0.8 * t), 2 + 6 * t, self.acc, 255 * (1 - t))
                dy = -int(round(3 * (1 - t)))
                f.body(*base, dy=dy)
                f.body(*base, dy=dy, tint=self.acc, alpha=255 * 0.4 * (1 - t))
                self.impact(f, self.px + self.dir * (self.w // 2), cy, t, big=1.6)
            self.frame('ultimate', i, f)
        return dict(technique='isi tenaga (aura melebar + partikel memusat) -> kilat -> gelombang kejut + motif',
                    limitation=None, events={'flash_frame': 6})

    def build(self):
        self.register()
        meta = {}
        for cat in CATEGORIES:
            start = len(self.recipe.frames)
            m = (self.walk_cat if cat == 'walk' else getattr(self, cat))()
            names = [f['name'] for f in self.recipe.frames[start:]]
            self.recipe.animations[cat] = {'frames': names, 'loop': LOOP[cat]}
            meta[cat] = dict(frames=len(names), fps=FPS[cat], loop=LOOP[cat], **m)
        return meta


# ----------------------------------------------------------------------------- Pixelbolt
def pb(args, cwd):
    r = subprocess.run(PIXELBOLT + list(args), cwd=cwd, capture_output=True, text=True, timeout=900)
    try:
        out = json.loads(r.stdout or r.stderr)
    except ValueError:
        raise RuntimeError(f'pixelbolt {args[0]} rc={r.returncode}: {r.stdout[-400:]} {r.stderr[-400:]}')
    return out


def feet_rects(spr):
    a = spr[..., 3] > 0
    h, w = a.shape
    for k in range(max(6, round(h * 0.22)), 3, -1):
        occ = a[h - k:].any(0)
        groups, x = [], 0
        while x < w:
            if occ[x]:
                s = x
                while x < w and occ[x]:
                    x += 1
                groups.append((s, x - 1))
            x += 1
        groups = [g for g in groups if g[1] - g[0] >= 2]
        if len(groups) >= 2:
            groups = sorted(sorted(groups, key=lambda g: g[1] - g[0])[-2:])
            return [[g[0], h - k, g[1] - g[0] + 1, k] for g in groups]
    return None


def pixelbolt_walk(hero, workdir):
    os.makedirs(workdir, exist_ok=True)
    rects = feet_rects(hero.spr)
    if rects is None:
        return None, {'status': 'kaki tidak terpisah'}
    face = hero.cfg['facing']
    shutil.copy(os.path.join(HERO_DIR, hero.slug, 'badan.png'), os.path.join(workdir, 'standing.png'))
    json.dump({'views': {face: {'feet': rects, 'mirror': True, 'extendFeet': 3}}}, open(os.path.join(workdir, 'cuts.json'), 'w'))
    pb(['import', 'standing.png', '--cutout', 'cuts.json', '--name', hero.slug, '--out', 'walk.poses.json', '--force'], workdir)
    pb(['compile', 'walk.poses.json', '--out', 'walk.pixel.json', '--force'], workdir)
    rev = pb(['inspect', 'walk.poses.json', '--motion', f'walk-{face}', '--out', 'walk_review.png'], workdir)
    tmp = os.path.join(workdir, '_export')
    shutil.rmtree(tmp, ignore_errors=True)
    pb(['render', 'walk.pixel.json', '--out', '_export'], workdir)
    cut = rev['motion']['cutout']
    frames = [load_rgba(os.path.join(tmp, 'frames', f'walk-{face}-{i}.png')) for i in range(1, 9)]
    stand = load_rgba(os.path.join(tmp, 'frames', f'stand-{face}.png'))
    shutil.rmtree(tmp)
    os.remove(os.path.join(workdir, 'standing.png'))
    exact = stand.shape[:2] == (hero.h + 8, hero.w + 8) and bool((stand[4:4 + hero.h, 4:4 + hero.w] == hero.spr).all())
    weak = [w for j in cut['footJoints'] for w in j['weak']]
    ok = exact and not weak and not cut['clipped'] and all(f.shape == stand.shape for f in frames)
    info = {'status': 'ok' if ok else 'ditolak', 'feet_rects': rects, 'facing': face,
            'stand_pixels_identical_to_source': exact, 'weak_foot_joints': weak, 'clipped': cut['clipped'],
            'slide': cut['slide'], 'pose_source': os.path.relpath(os.path.join(workdir, 'walk.poses.json'), ROOT),
            'review_image': os.path.relpath(os.path.join(workdir, 'walk_review.png'), ROOT)}
    return (frames if ok else None), info


# ----------------------------------------------------------------------------- characters
def cmd_characters(args):
    only = set(args.only.split(',')) if args.only else None
    summary, links = [], []
    for slug in hero_order():
        if only and slug not in only:
            continue
        hero = Hero(slug)
        hd = os.path.join(OUT, slug)
        shutil.rmtree(hd, ignore_errors=True)
        os.makedirs(hd)
        if hero.cfg['cutout']:
            try:
                hero.walk, hero.walk_info = pixelbolt_walk(hero, os.path.join(hd, 'pixelbolt_walk'))
            except Exception as e:      # dicatat; jalan jatuh ke versi stamp
                hero.walk_info = {'status': 'error', 'error': str(e)[:500]}
        actions = hero.build()
        recipe = hero.recipe.doc()
        rpath = os.path.join(hd, f'{slug}.pixel.json')
        json.dump(recipe, open(rpath, 'w'), ensure_ascii=False, separators=(',', ':'))
        val = pb(['validate', f'{slug}.pixel.json'], hd)
        if not val.get('ok'):
            raise SystemExit(f'{slug}: resep tidak valid: {json.dumps(val)[:600]}')
        expect = {'width': hero.W, 'height': hero.H, 'transparent': True,
                  'frames': {c: a['frames'] for c, a in actions.items()}}
        base_args = ['render', f'{slug}.pixel.json', '--out', 'pixelbolt', '--name', slug, '--look', '--embed-recipe',
                     '--expect', json.dumps(expect), '--force']
        ren = pb(base_args + ['--gif', '--gif-scale', '4'], hd)
        gif_by = 'pixelbolt'
        if not ren.get('ok') and 'gif' in str(ren.get('path', '')) + str(ren.get('error', ''))[:4]:
            # GIF maks 256 warna/frame dan Pixelbolt tidak mengkuantisasi; badan hero ini punya >256 warna asli.
            # Sheet/frame/APNG tetap warna penuh dari Pixelbolt; GIF pratinjau dibuat Pillow (dikuantisasi, latar gelap).
            ren = pb(base_args, hd)
            gif_by = 'pillow (pratinjau dikuantisasi 255 warna di atas latar #0b0f1a; GIF Pixelbolt menolak >256 warna)'
        if not ren.get('ok'):
            raise SystemExit(f'{slug}: render gagal: {json.dumps(ren)[:600]}')
        rd = os.path.join(hd, 'pixelbolt')
        if gif_by != 'pixelbolt':
            os.makedirs(os.path.join(rd, 'gifs'), exist_ok=True)
            for cat, a in actions.items():
                ims = []
                for i in range(a['frames']):
                    fr = Image.open(os.path.join(rd, 'frames', f'{cat}-{i}.png')).convert('RGBA')
                    bg = Image.new('RGBA', fr.size, BG + (255,))
                    bg.alpha_composite(fr)
                    ims.append(bg.convert('RGB').resize((fr.width * 4, fr.height * 4), Image.NEAREST)
                               .quantize(colors=255, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE))
                # GIF menyimpan durasi per 10 ms: bagikan pembulatan agar total durasi tepat
                d = int(round(1000 / FPS[cat]))
                cum = [int(round(d * (i + 1) / 10.0)) * 10 for i in range(len(ims))]
                durs = [c - (cum[i - 1] if i else 0) for i, c in enumerate(cum)]
                ims[0].save(os.path.join(rd, 'gifs', f'{cat}.gif'), save_all=True, append_images=ims[1:],
                            duration=durs, loop=0)
        # sheet baris-per-aksi dari frame hasil Pixelbolt (format AvengersSheetLoader di app)
        cols = max(a['frames'] for a in actions.values())
        sheet = np.zeros((hero.H * len(CATEGORIES), hero.W * cols, 4), np.uint8)
        frames_json, tags, idx = [], [], 0
        for row, cat in enumerate(CATEGORIES):
            n = actions[cat]['frames']
            seen = set()
            for i in range(n):
                fr = load_rgba(os.path.join(rd, 'frames', f'{cat}-{i}.png'))
                seen.add(fr.tobytes())
                sheet[row * hero.H:(row + 1) * hero.H, i * hero.W:(i + 1) * hero.W] = fr
                d4 = os.path.join(hd, 'frames@4x', cat)
                os.makedirs(d4, exist_ok=True)
                Image.fromarray(fr).resize((hero.W * SCALE, hero.H * SCALE), Image.NEAREST).save(
                    os.path.join(d4, f'{i:04d}.png'), optimize=True)
                frames_json.append({'filename': f'{cat}-{i}.png', 'frame': {'x': i * hero.W, 'y': row * hero.H, 'w': hero.W,
                                    'h': hero.H}, 'duration': int(round(1000 / FPS[cat]))})
            actions[cat]['row'] = row
            actions[cat]['unique_frames'] = len(seen)
            tags.append({'name': cat, 'from': idx, 'to': idx + n - 1, 'direction': 'forward'})
            idx += n
        Image.fromarray(sheet).save(os.path.join(hd, 'sheet_rows.png'), optimize=True)
        share = pb(['share', f'{slug}.pixel.json'], hd)
        link = share.get('link')
        parts = []
        if not link:
            # terlalu panjang untuk satu link: bagi jadi resep "gerak" dan "aksi" (keduanya membawa sumber badan)
            for part, cats in (('gerak', CATEGORIES[:6]), ('aksi', CATEGORIES[6:])):
                sub = dict(recipe)
                keep = {n for c in cats for n in recipe['animations'][c]['frames']}
                sub['name'] = f'{slug}-{part}'
                sub['frames'] = [f for f in recipe['frames'] if f['name'] in keep or f['name'].startswith('src-')]
                sub['animations'] = {c: recipe['animations'][c] for c in cats}
                sp = os.path.join(hd, 'playground', f'{slug}-{part}.pixel.json')
                os.makedirs(os.path.dirname(sp), exist_ok=True)
                json.dump(sub, open(sp, 'w'), ensure_ascii=False, separators=(',', ':'))
                r = pb(['share', os.path.relpath(sp, hd)], hd)
                parts.append({'part': part, 'animations': cats, 'recipe': os.path.relpath(sp, hd),
                              'link': r.get('link'), 'error': r.get('error')})
        txt = link or '\n'.join(f"{q['part']} ({', '.join(q['animations'])}): {q['link'] or 'TIDAK ADA LINK: ' + str(q['error'])}"
                                for q in parts)
        open(os.path.join(hd, 'playground_link.txt'), 'w').write(
            (txt if (link or any(q['link'] for q in parts)) else f'TIDAK ADA LINK: {share.get("error")}\n' + txt) + '\n')
        meta = {
            'hero': slug, 'name': json.load(open(os.path.join(HERO_DIR, 'manifest.json')))['hero'][slug]['nama'],
            'source': f'gerbang-emas/assets/original_heroes/{slug}/badan.png',
            'source_sha256': sha256(os.path.join(HERO_DIR, slug, 'badan.png')),
            'pixelbolt_recipe': f'{slug}.pixel.json', 'pixelbolt_version': '0.26.0',
            'pixelbolt_sheet': f'pixelbolt/{slug}.png', 'pixelbolt_atlas': f'pixelbolt/{slug}.atlas.json',
            'playground_link': link, 'playground_link_chars': len(link) if link else None,
            'playground_link_parts': parts or None,
            'open_locally': f'npx -y pixelbolt@0.26.0 preview output/animations/{slug}/{slug}.pixel.json',
            'facing': hero.cfg['facing'], 'flip_for_other_direction': True,
            'cell': {'w': hero.W, 'h': hero.H}, 'pivot': {'x': hero.px, 'y': hero.gy},
            'rest_sprite_rect': [hero.rx, hero.ry, hero.w, hero.h],
            'sheet_rows': 'sheet_rows.png', 'columns': cols, 'rows': len(CATEGORIES),
            'actions': actions, 'frames': frames_json,
            'meta': {'frameTags': tags, 'size': {'w': sheet.shape[1], 'h': sheet.shape[0]}},
            'pixelbolt_check': ren.get('check'), 'gif_made_by': gif_by,
        }
        json.dump(meta, open(os.path.join(hd, 'animation.json'), 'w'), indent=1, ensure_ascii=False)
        loader = {'image': 'sheet_rows.png', 'cell': {'w': hero.W, 'h': hero.H}, 'pivot': {'x': hero.px, 'y': hero.gy},
                  'footBaseline': hero.gy,
                  'actions': {LOADER_KEY[c]: {'row': a['row'], 'frames': a['frames'], 'fps': a['fps'], 'loop': a['loop']}
                              for c, a in actions.items()}}
        json.dump(loader, open(os.path.join(hd, 'manifest.json'), 'w'), indent=1)
        n = sum(a['frames'] for a in actions.values())
        summary.append({'hero': slug, 'frames': n, 'walk_pixelbolt': (hero.walk_info or {}).get('status'),
                        'recipe_bytes': os.path.getsize(rpath), 'playground_link_chars': len(link) if link else None})
        links.append((meta['name'], slug, link, share.get('error'), parts))
        print(f'{slug:16s} {n} frame  walk={summary[-1]["walk_pixelbolt"]}  resep={os.path.getsize(rpath) // 1024} KB  '
              f'link={len(link) if link else "-"}')
    if not only:
        json.dump(summary, open(os.path.join(OUT, 'characters_summary.json'), 'w'), indent=1)
        lines = ['# Link Pixelbolt playground', '',
                 'Tiap link membawa seluruh resep di bagian `#` URL (tidak dikirim ke server). Buka, lalu pilih animasi '
                 '(idle, walk, run, jump, land, move, attack, special, ultimate) di playground.', '']
        for name, slug, link, err, parts in links:
            if link:
                lines.append(f'- **{name}**: [buka di playground]({link})')
            elif any(q['link'] for q in parts):
                lines.append(f'- **{name}**: ' + ' · '.join(f"[{q['part']}: {', '.join(q['animations'])}]({q['link']})"
                                                       if q['link'] else f"{q['part']}: tidak muat" for q in parts))
            else:
                lines.append(f'- **{name}**: tidak muat jadi link, karena data badan warna penuhnya (lebih dari 255 warna asli) '
                             f'sudah melebihi batas 16.384 karakter. Buka secara lokal dengan '
                             f'`npx -y pixelbolt@0.26.0 preview output/animations/{slug}/{slug}.pixel.json`, atau buka '
                             f'`{slug}/pixelbolt/preview.html`.')
        open(os.path.join(OUT, 'PLAYGROUND_LINKS.md'), 'w').write('\n'.join(lines) + '\n')
        contact_sheet()


def contact_sheet():
    rows = []
    for slug in hero_order():
        rows.append([Image.open(os.path.join(OUT, slug, 'pixelbolt', 'frames',
                                             f'{c}-{3 if c in ("attack", "ultimate", "jump") else 1}.png')).convert('RGBA')
                     for c in CATEGORIES])
    cw = max(im.width for r in rows for im in r) * 2
    ch = max(im.height for r in rows for im in r) * 2
    sheet = Image.new('RGBA', (cw * len(CATEGORIES), ch * len(rows)), BG + (255,))
    for y, r in enumerate(rows):
        for x, im in enumerate(r):
            im = im.resize((im.width * 2, im.height * 2), Image.NEAREST)
            sheet.alpha_composite(im, (x * cw + (cw - im.width) // 2, y * ch + (ch - im.height) // 2))
    sheet.save(os.path.join(OUT, 'contact_sheet.png'), optimize=True)


# ----------------------------------------------------------------------------- verify
def cmd_verify(_):
    rep = {'checks': [], 'failures': []}

    def check(name, ok, detail=''):
        rep['checks'].append({'check': name, 'ok': bool(ok), 'detail': str(detail)})
        if not ok:
            rep['failures'].append(name)

    snap = json.load(open(os.path.join(OUT, 'original_hashes.json')))
    changed = [f for f, h in snap.items() if sha256(P(f)) != h]
    check('SHA-256 berkas asli sama dengan saat inventory', not changed, f'{len(snap)} berkas; berubah: {changed}')
    git = subprocess.run(['git', 'status', '--porcelain', '--', *snap.keys()], cwd=ROOT, capture_output=True, text=True).stdout
    check('git: berkas asli tidak dimodifikasi', git.strip() == '', git.strip()[:300])
    inv = json.load(open(os.path.join(OUT, 'inventory.json')))
    check('13 potongan hero identik dengan PNG sumber',
          len(inv['characters']) == 13 and all(c['cutout_matches_source_sheet'] for c in inv['characters']))
    totals = dict(frames=0, frames_4x=0, sheets=0, gifs=0, apng=0, links=0)
    for slug in hero_order():
        hd = os.path.join(OUT, slug)
        meta = json.load(open(os.path.join(hd, 'animation.json')))
        loader = json.load(open(os.path.join(hd, 'manifest.json')))
        W, H = meta['cell']['w'], meta['cell']['h']
        val = pb(['validate', f'{slug}.pixel.json'], hd)
        check(f'{slug}: resep Pixelbolt valid, 9 animasi', val.get('ok') and len(val.get('animations', {})) == 9,
              f"{val.get('frames')} frame")
        miss = (meta.get('pixelbolt_check') or {}).get('missed') or (meta.get('pixelbolt_check') or {}).get('misses')
        check(f'{slug}: cek --expect Pixelbolt (ukuran, frame per animasi, transparan)', not miss, str(miss)[:200])
        atlas = json.load(open(os.path.join(hd, 'pixelbolt', f'{slug}.atlas.json')))
        pbsheet = load_rgba(os.path.join(hd, 'pixelbolt', f'{slug}.png'))
        rows = load_rgba(os.path.join(hd, 'sheet_rows.png'))
        bad, missing = [], []
        hidden = [k for k in atlas['frames'] if k.startswith('src-')]
        n_atlas = len(atlas['frames']) - len(hidden)
        rec = json.load(open(os.path.join(hd, f'{slug}.pixel.json')))
        if any(f['name'].startswith('src-') for f in rec['frames']) != bool(hidden):
            missing.append('frame sumber src-*')
        for cat in CATEGORIES:
            a = meta['actions'][cat]
            for i in range(a['frames']):
                name = f'{cat}-{i}'
                fp = os.path.join(hd, 'pixelbolt', 'frames', f'{name}.png')
                f4 = os.path.join(hd, 'frames@4x', cat, f'{i:04d}.png')
                if not os.path.exists(fp) or not os.path.exists(f4) or name not in atlas['frames']:
                    missing.append(name)
                    continue
                fr = load_rgba(fp)
                r = atlas['frames'][name]['frame']
                if fr.shape[:2] != (H, W) or (r['w'], r['h']) != (W, H):
                    bad.append(f'{name} ukuran')
                    continue
                if not (pbsheet[r['y']:r['y'] + H, r['x']:r['x'] + W] == fr).all():
                    bad.append(f'{name} != sheet Pixelbolt')
                if not (rows[a['row'] * H:(a['row'] + 1) * H, i * W:(i + 1) * W] == fr).all():
                    bad.append(f'{name} != sheet_rows')
                if not (load_rgba(f4)[::SCALE, ::SCALE] == fr).all():
                    bad.append(f'{name} != @4x')
                if fr[..., 3].min() != 0:
                    bad.append(f'{name} tanpa transparansi')
                totals['frames'] += 1
                totals['frames_4x'] += 1
            for ext, key in (('gif', 'gifs'), ('png', 'apng')):
                pth = os.path.join(hd, 'pixelbolt', 'gifs' if ext == 'gif' else 'animations', f'{cat}.{ext}')
                if not os.path.exists(pth):
                    missing.append(pth)
                    continue
                im = Image.open(pth)
                nfr = getattr(im, 'n_frames', 1)
                dur = 0
                for k in range(nfr):
                    im.seek(k)
                    dur += im.info.get('duration', 0)
                want = sum(atlas['frames'][f'{cat}-{i}']['duration'] for i in range(a['frames']))
                if abs(dur - want) > 2 * a['frames']:
                    bad.append(f'{cat}.{ext} durasi {dur}/{want} ms')
                totals[key] += 1
            if a['unique_frames'] < 3:
                bad.append(f'{cat} hanya {a["unique_frames"]} frame unik')
            spec = loader['actions'][LOADER_KEY[cat]]
            if not (spec['frames'] > 0 and spec['fps'] > 0 and spec['row'] < rows.shape[0] // H and spec['frames'] * W <= rows.shape[1]):
                bad.append(f'{cat} melanggar aturan loader')
        # non-destruktif: frame idle-0 memuat badan asli persis di posisi istirahat
        hero = Hero(slug)
        idle0 = load_rgba(os.path.join(hd, 'pixelbolt', 'frames', 'idle-0.png'))
        reg = idle0[hero.ry:hero.ry + hero.h, hero.rx:hero.rx + hero.w]
        m = hero.spr[..., 3] == 255
        exact = bool((reg[m] == hero.spr[m]).all())
        totals['sheets'] += 2
        check(f'{slug}: tidak ada frame/GIF/APNG hilang ({n_atlas} frame animasi di atlas'
              + (f', + {len(hidden)} frame sumber tersembunyi' if hidden else '') + ')', not missing and n_atlas == sum(
            a['frames'] for a in meta['actions'].values()), ', '.join(missing[:6]))
        check(f'{slug}: frame cocok dgn sheet Pixelbolt, sheet_rows & @4x; transparan; durasi GIF/APNG; >=3 frame unik; aturan loader',
              not bad, ', '.join(bad[:8]))
        check(f'{slug}: idle-0 berisi piksel badan asli tanpa diubah', exact)
        for q in meta.get('playground_link_parts') or []:
            if q['link']:
                totals['links'] += 1
                check(f"{slug}: link playground bagian {q['part']} <= {PLAYGROUND_LIMIT} karakter", len(q['link']) <= PLAYGROUND_LIMIT,
                      len(q['link']))
        if meta.get('playground_link'):
            totals['links'] += 1
            check(f'{slug}: link playground <= {PLAYGROUND_LIMIT} karakter',
                  meta['playground_link'].startswith('https://skulitom.github.io/Pixelbolt/playground/#')
                  and len(meta['playground_link']) <= PLAYGROUND_LIMIT, len(meta['playground_link']))
    rep['totals'] = totals
    json.dump(rep, open(os.path.join(OUT, 'verification_report.json'), 'w'), indent=1, ensure_ascii=False)
    ok = sum(c['ok'] for c in rep['checks'])
    lines = ['# Laporan verifikasi', '', f"Lolos {ok}/{len(rep['checks'])} cek.", '',
             f"Total: {totals['frames']} frame (+ {totals['frames_4x']} salinan @4x), {totals['sheets']} sprite sheet, "
             f"{totals['gifs']} GIF, {totals['apng']} APNG, {totals['links']} link playground.", '',
             '| Cek | Hasil | Rincian |', '|---|---|---|']
    for c in rep['checks']:
        lines.append(f"| {c['check']} | {'OK' if c['ok'] else 'GAGAL'} | {c['detail'][:160].replace('|', '/')} |")
    open(os.path.join(OUT, 'VERIFICATION.md'), 'w').write('\n'.join(lines) + '\n')
    print(f"verify: {ok}/{len(rep['checks'])} OK; total={totals}; gagal: {rep['failures']}")
    return 1 if rep['failures'] else 0


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('step', choices=['inventory', 'characters', 'verify', 'all'])
    ap.add_argument('--only', help='hero, dipisah koma (characters)')
    a = ap.parse_args()
    if a.step in ('inventory', 'all'):
        cmd_inventory(a)
    if a.step in ('characters', 'all'):
        cmd_characters(a)
    if a.step in ('verify', 'all'):
        sys.exit(cmd_verify(a))


if __name__ == '__main__':
    main()
