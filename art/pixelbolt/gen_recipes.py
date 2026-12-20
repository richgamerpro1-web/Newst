"""Membuat resep Pixelbolt (JSON) untuk aset pixel MallHunt AI. Deterministik (seed tetap)."""
import json, random, os
OUT = os.path.join(os.path.dirname(__file__), "recipes")

def save(name, data):
    with open(os.path.join(OUT, name), "w") as f:
        json.dump(data, f, indent=1)

# ---------------------------------------------------------------- 1. Langit malam (lapisan belakang)
W, H = 96, 64
pal = {"a": "#0b1747", "b": "#13246b", "c": "#1d3a8f", "m": "#fff4c8", "M": "#f2d98a", "s": "#ffffff", "t": "#9fc4ff",
       "h": "#0d2a3a", "H": "#16465a", "w": "#e8f2ff"}
rnd = random.Random(7)
stars = [(rnd.randrange(2, W - 2), rnd.randrange(2, 38)) for _ in range(22)]
frames = []
for f in range(4):
    ops = [
        {"op": "rect", "x": 0, "y": 0, "w": W, "h": 22, "color": "a"},
        {"op": "rect", "x": 0, "y": 22, "w": W, "h": 20, "color": "b"},
        {"op": "rect", "x": 0, "y": 42, "w": W, "h": 22, "color": "c"},
        {"op": "ellipse", "x": 66, "y": 6, "w": 16, "h": 16, "color": "M"},
        {"op": "ellipse", "x": 67, "y": 7, "w": 14, "h": 14, "color": "m"},
        # bukit pinus jauh
        {"op": "ellipse", "x": -10, "y": 44, "w": 60, "h": 30, "color": "h"},
        {"op": "ellipse", "x": 40, "y": 48, "w": 70, "h": 30, "color": "H"},
    ]
    for i, (x, y) in enumerate(stars):
        twinkle = (i + f) % 4
        if twinkle == 0:
            ops += [{"op": "rect", "x": x - 1, "y": y, "w": 3, "h": 1, "color": "s"},
                    {"op": "rect", "x": x, "y": y - 1, "w": 1, "h": 3, "color": "s"}]
        else:
            ops.append({"op": "rect", "x": x, "y": y, "w": 1, "h": 1, "color": "t" if twinkle == 2 else "s"})
    frames.append({"name": f"sky-{f}", "duration": 260, "layers": [{"name": "sky", "ops": ops}]})
save("christmas-sky.pixel.json", {"version": 1, "name": "christmas-sky", "width": W, "height": H, "palette": pal, "frames": frames})

# ---------------------------------------------------------------- 2. Kado memantul (lapisan tengah)
gift = [
    "......yy....yy......",
    ".....yYYy..yYYy.....",
    ".....yYoYyyYoYy.....",
    "......yYYYYYYy......",
    ".......yyYYyy.......",
    ".kkkkkkkkYYkkkkkkkk.",
    "kwwwwwwwkYYkwwwwwwwk",
    "krrRrrrrkYYkrrrrRrrk",
    "kkkkkkkkkYYkkkkkkkkk",
    ".krrrrrrkYYkrrrrrrk.",
    ".krwrrrrkYYkrrrrwrk.",
    ".krrrrrrkYYkrrrrrrk.",
    ".kyyyyyykYYkyyyyyyk.",
    ".kYYYYYYYYYYYYYYYYk.",
    ".kyyyyyykYYkyyyyyyk.",
    ".krrrrwrkYYkrrwrrrk.",
    ".krrrrrrkYYkrrrrrrk.",
    ".krwrrrrkYYkrrrrwrk.",
    ".kRrrrrrkYYkrrrrrRk.",
    ".kkkkkkkkkkkkkkkkkk.",
]
gpal = {"k": "#3a0d12", "r": "#d8263a", "R": "#a5172a", "w": "#f6f3ff", "y": "#f5b81c", "Y": "#ffe26b", "o": "#c57a00",
        "s": "#0a153c80"}
offsets = [0, -1, -3, -4, -3, -1]
gframes = []
for i, dy in enumerate(offsets):
    sw = 16 - abs(dy) * 2
    gframes.append({"name": f"bounce-{i}", "duration": 110 if i not in (0, 3) else 200, "layers": [
        {"name": "shadow", "ops": [{"op": "ellipse", "x": 16 - sw // 2, "y": 27, "w": sw, "h": 3, "color": "s"}]},
        {"name": "gift", "y": dy, "ops": [{"op": "grid", "x": 6, "y": 8, "rows": gift}]},
    ]})
save("christmas-gift.pixel.json", {"version": 1, "name": "christmas-gift", "width": 32, "height": 32, "palette": gpal, "frames": gframes})

# ---------------------------------------------------------------- 3. Salju turun (lapisan depan, loop mulus)
SW, SH, N = 96, 64, 16
rnd = random.Random(11)
flakes = [(rnd.randrange(0, SW), rnd.randrange(0, SH), rnd.choice([1, 1, 1, 2]), rnd.choice([-1, 0, 1])) for _ in range(34)]
sframes = []
for f in range(N):
    ops = []
    for (x0, y0, size, drift) in flakes:
        speed = 4 if size == 1 else 8  # 16 frame x 4px = 64 px: kembali ke posisi awal (loop mulus)
        y = (y0 + f * speed) % SH
        x = (x0 + ((f // 4) % 2) * drift) % SW
        color = "w" if size == 2 else ("v" if (x0 + f) % 3 else "w")
        ops.append({"op": "rect", "x": x, "y": y, "w": size, "h": size, "color": color})
    sframes.append({"name": f"snow-{f}", "duration": 90, "layers": [{"name": "snow", "ops": ops}]})
save("snowfall.pixel.json", {"version": 1, "name": "snowfall", "width": SW, "height": SH,
                             "palette": {"w": "#ffffff", "v": "#cfe3ff"}, "frames": sframes})

# ---------------------------------------------------------------- 4. Ikon kategori Radar Global (12x12)
icons = {
    "ai": ["............", "..k.k..k.k..", ".kkkkkkkkkk.", "kkaaaaaaaakk", ".kaWaaaaWak.", "kkaaaaaaaakk",
           ".kaaWWWWaak.", "kkaaaaaaaakk", ".kaaaaaaaak.", "kkaaaaaaaakk", ".kkkkkkkkkk.", "..k.k..k.k.."],
    "linux": ["kkkkkkkkkkkk", "kggggggggggk", "kgWgggggggggk"[:12], "kggWggggggggk"[:12], "kgWggWWWgggk", "kggggggggggk",
              "kggggggggggk", "kggggggggggk", "kggggggggggk", "kggggggggggk", "kkkkkkkkkkkk", "....kkkk...."],
    "github": [".kk.....kk..", "kWWk...kWWk.", ".kk.....kk..", ".kk.....kk..", ".kk....kk...", ".kk...kk....",
               ".kk.kkk.....", ".kkkk.......", ".kk.........", ".kk.........", "kWWk........", ".kk........."],
    "security": [".....kk.....", "...kkbbkk...", ".kkbbbbbbkk.", "kbbbbbbbbbbk", "kbbbbWbbbbbk", "kbbbWWWbbbbk",
                 "kbbbbWbbbbbk", ".kbbbWbbbbk.", ".kbbbbbbbbk.", "..kbbbbbbk..", "...kbbbbk...", ".....kk....."],
    "mobile": ["..kkkkkkkk..", "..kssssssk..", "..kWWWWWWk..", "..kWWWWWWk..", "..kWWWWWWk..", "..kWWWWWWk..",
               "..kWWWWWWk..", "..kWWWWWWk..", "..kWWWWWWk..", "..kssssssk..", "..ksssWssk..", "..kkkkkkkk.."],
    "hardware": ["..k.k.k.k...", ".kkkkkkkkk..", "kkcccccccckk", ".kcWWWWWWck.", "kkcWccccWckk", ".kcWcWWcWck.",
                 "kkcWcWWcWckk", ".kcWccccWck.", "kkcWWWWWWckk", ".kcccccccck.", ".kkkkkkkkkk.", "..k.k.k.k..."],
    "dev": ["............", "......kk....", "..k...kk.k..", ".kk..kk..kk.", "kk...kk...kk", "kk..kk....kk",
            ".kk.kk...kk.", "..k.kk...k..", "...kk.......", "...kk.......", "............", "............"],
    "science": ["...kkkkkk...", "....kWWk....", "....kWWk....", "....kWWk....", "...kWWWWk...", "..kWWWWWWk..",
                ".kWppppppWk.", ".kpppWpppppk"[:12], "kppWpppppppk", "kpppppppWppk", "kppppppppppk", ".kkkkkkkkkk."],
    "gaming": ["............", "..kkkkkkkk..", ".kggggggggk.", "kggWggggrgk."[:12], "kgWWWggrgrgk", "kggWgggggrgk",
               "kggggggggggk", "kgggkkkkgggk", ".kgk....kgk.", "..k......k..", "............", "............"],
    "tech": [".......kk...", "......kYk...", ".....kYYk...", "....kYYk....", "...kYYYYYk..", "..kkkkYYk...",
             "....kYYk....", "...kYYk.....", "...kYk......", "..kYk.......", "..kk........", "............"],
}
ipal = {"k": "#1b1f2e", "W": "#ffffff", "a": "#7c5cff", "g": "#2e8b57", "b": "#2f6fdc", "s": "#3b4256", "c": "#4a5568",
        "p": "#22b3a6", "r": "#e0475a", "Y": "#ffd23f"}
for key, rows in icons.items():
    rows = [(r + "............")[:12] for r in rows]
    save(f"icon-{key}.pixel.json", {"version": 1, "name": f"icon-{key}", "width": 12, "height": 12, "palette": ipal,
                                    "frames": [{"name": "icon", "duration": 100, "layers": [{"name": "icon", "ops": [{"op": "grid", "x": 0, "y": 0, "rows": rows}]}]}]})
print("ok")
