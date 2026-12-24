"""Combined 13-character idle preview GIF + idle_index.json + sheet/manifest validation. Run after idle.py."""
import json
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).parent
ORDER = ["iron-man", "iron-man-standing", "war-machine", "falcon", "doctor-strange", "spider-man", "vision", "hawkeye",
         "scarlet-witch", "captain-america", "thor", "hulk", "black-widow", "black-panther"]

rep = {d["character"]: d for d in json.load(open(ROOT / "idle_report.json"))}
cw, ch, cols, S = 80, 69, 5, 3
rows = (len(ORDER) + cols - 1) // cols
n_frames = json.load(open(ROOT / "iron-man/out/idle/iron_man_idle.json"))["frame_count"]
frames = []
for k in range(n_frames):
    c = Image.new("RGBA", (cw * cols, ch * rows), (34, 34, 46, 255))
    for i, n in enumerate(ORDER):
        im = Image.open(ROOT / f"{n}/out/idle/frames/idle_{k:02d}.png")
        c.alpha_composite(im, ((i % cols) * cw + (cw - im.width) // 2, (i // cols) * ch + (ch - im.height)))
    frames.append(c.resize((c.width * S, c.height * S), Image.NEAREST).convert("RGB")
                  .quantize(colors=255, method=Image.Quantize.MEDIANCUT))
frames[0].save(ROOT / "all_13_idle_preview.gif", save_all=True, append_images=frames[1:], duration=110, loop=0)

index = {"animation": "idle", "frame_count": n_frames, "frame_ms": 110, "loop": True,
         "direction": "original pose only", "characters": {}}
bad = []
for n in ORDER:
    t = n.replace("-", "_")
    m = json.load(open(ROOT / f"{n}/out/idle/{t}_idle.json"))
    sh = Image.open(ROOT / f"{n}/out/idle/{m['image']}")
    ok = (sh.size == (m["frame_width"] * m["frame_count"], m["frame_height"]) and sh.mode == "RGBA"
          and len(m["frames"]) == m["frame_count"] and all(f["x"] + f["w"] <= sh.width for f in m["frames"]))
    if not ok:
        bad.append(n)
    index["characters"][t] = {"sheet": f"{n}/out/idle/{m['image']}", "manifest": f"{n}/out/idle/{t}_idle.json",
                              "frame_width": m["frame_width"], "frame_height": m["frame_height"],
                              "mode": rep[n]["mode"], "distinct_frames": rep[n]["distinct_frames"]}
json.dump(index, open(ROOT / "idle_index.json", "w"), indent=1)
print("sheets validated:", len(ORDER) - len(bad), "/", len(ORDER), "bad:", bad)
