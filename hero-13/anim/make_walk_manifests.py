"""Write a JSON manifest next to each walk sprite sheet (walk_front.py / thor/make_walk.py output)."""
import json
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).parent
WALK = ["captain-america", "black-panther", "hawkeye", "hulk", "thor", "iron-man-standing"]
FRAMES, MS = 8, 120
for n in WALK:
    t = n.replace("-", "_")
    out = ROOT / n / "out"
    sheet = Image.open(out / f"{t}_walk_sheet_1x.png")
    W, H = sheet.width // FRAMES, sheet.height
    assert sheet.width == W * FRAMES and sheet.mode == "RGBA", n
    for i in range(FRAMES):
        f = Image.open(out / "frames" / f"walk_{i:02d}.png")
        assert f.size == (W, H), (n, i)
    m = {"character": t, "animation": "walk_in_place", "direction": "front (original pose)",
         "image": f"{t}_walk_sheet_1x.png", "image_4x": f"{t}_walk_sheet_4x.png",
         "frame_width": W, "frame_height": H, "frame_count": FRAMES, "frame_ms": MS,
         "fps": round(1000 / MS, 2), "loop": True, "filter": "nearest",
         "frames": [{"index": i, "x": i * W, "y": 0, "w": W, "h": H} for i in range(FRAMES)]}
    (out / f"{t}_walk.json").write_text(json.dumps(m, indent=1))
    print(n, W, H, "ok")
