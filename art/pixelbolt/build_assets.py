"""
Render resep Pixelbolt → strip PNG horizontal di app/src/main/res/drawable-nodpi/ + PixelArtAssets.kt.

Pakai:  python3 art/pixelbolt/build_assets.py [path/ke/pixelbolt.js]
Tanpa argumen memakai `npx -y pixelbolt@0.26.0` (butuh Node.js 20+). Pixelbolt: MIT, github.com/skulitom/Pixelbolt.
"""
import json, os, shutil, subprocess, sys, tempfile
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
RES = os.path.join(ROOT, "app/src/main/res/drawable-nodpi")
KT = os.path.join(ROOT, "app/src/main/java/id/hpdealfinder/ui/pixel/PixelArtAssets.kt")
LOOP = {"christmas-sky": True, "christmas-gift": True, "snowfall": True, "save-sparkle": False}

def pixelbolt(args):
    cmd = (["node", sys.argv[1]] if len(sys.argv) > 1 else ["npx", "-y", "pixelbolt@0.26.0"]) + args
    out = subprocess.run(cmd, capture_output=True, text=True, timeout=300)
    if out.returncode != 0:
        raise SystemExit(out.stderr or out.stdout)
    return json.loads(out.stdout)

entries = []
for fname in sorted(os.listdir(os.path.join(HERE, "recipes"))):
    if not fname.endswith(".pixel.json"):
        continue
    name = fname[: -len(".pixel.json")]
    with tempfile.TemporaryDirectory() as tmp:
        res = pixelbolt(["render", os.path.join(HERE, "recipes", fname), "--out", os.path.join(tmp, "o"), "--force"])
        d = os.path.join(tmp, "o")
        atlas = json.load(open(os.path.join(d, res["atlas"])))
        sheet = Image.open(os.path.join(d, res["sheet"])).convert("RGBA")
        frames = list(atlas["frames"].values())
        fw, fh = frames[0]["sourceSize"]["w"], frames[0]["sourceSize"]["h"]
        strip = Image.new("RGBA", (fw * len(frames), fh), (0, 0, 0, 0))
        for i, fr in enumerate(frames):
            r = fr["frame"]
            strip.paste(sheet.crop((r["x"], r["y"], r["x"] + r["w"], r["y"] + r["h"])), (i * fw, 0))
        res_name = "pb_" + name.replace("-", "_")
        strip.save(os.path.join(RES, res_name + ".png"), optimize=False)
        entries.append((name, res_name, fw, fh, [int(fr.get("duration", 100)) for fr in frames]))
        print(f"{name}: {len(frames)} frame {fw}x{fh}")

def const(name):
    return name.upper().replace("-", "_")

lines = [
    "package id.hpdealfinder.ui.pixel",
    "",
    "import id.hpdealfinder.R",
    "",
    "// DIBUAT OTOMATIS oleh art/pixelbolt/build_assets.py dari resep Pixelbolt. Jangan edit manual.",
    "object PixelArtAssets {",
]
for name, res_name, fw, fh, durs in entries:
    lines.append(f"    val {const(name)} = PixelSpriteSpec(")
    lines.append(f"        drawableRes = R.drawable.{res_name},")
    lines.append(f"        frameWidth = {fw},")
    lines.append(f"        frameHeight = {fh},")
    lines.append(f"        durationsMs = intArrayOf({', '.join(map(str, durs))}),")
    lines.append(f"        loop = {'true' if LOOP.get(name, False) else 'false'}")
    lines.append("    )")
lines.append("}")
os.makedirs(os.path.dirname(KT), exist_ok=True)
open(KT, "w").write("\n".join(lines) + "\n")
print("PixelArtAssets.kt:", len(entries), "aset")
