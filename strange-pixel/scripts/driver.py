#!/usr/bin/env python3
"""Robust segmented render of all clips + the full film.

Each clip is rendered in short segments (one render.py + ffmpeg process per segment).
Particle simulation in render.py is deterministic and runs for every frame, so a
segment can start at any frame and still match its neighbours exactly.
Finished segments are kept, so the driver can be re-run to resume after a crash.
Segments are joined without re-encoding.

  python3 scripts/driver.py            # all clips + film
  python3 scripts/driver.py walk       # only some clips (no film)
"""
import os
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
OUT = os.path.join(ROOT, "out")
SEG = os.path.join(OUT, "seg")
CLIPS = [("portal", "01_portal_strange_muncul.mp4"),
         ("walk", "02_jalan.mp4"),
         ("spheres", "03_spheres.mp4")]
FILM = "00_film_lengkap.mp4"
SEGLEN = 120
RETRIES = 25


def log(*a):
    print(time.strftime("%H:%M:%S"), *a, flush=True)


def packets(path):
    """Number of video packets in a finished mp4 (-1 if missing or broken)."""
    if not os.path.exists(path) or os.path.getsize(path) < 1000:
        return -1
    r = subprocess.run(["ffprobe", "-v", "error", "-select_streams", "v:0", "-count_packets",
                        "-show_entries", "stream=nb_read_packets", "-of", "csv=p=0", path],
                       capture_output=True, text=True)
    try:
        return int(r.stdout.strip().split()[0])
    except (ValueError, IndexError):
        return -1


def nframes(clip):
    r = subprocess.run([sys.executable, os.path.join(HERE, "render.py"), clip, "--info"],
                       capture_output=True, text=True, cwd=HERE)
    return int(r.stdout.strip().splitlines()[-1])


def mem_available_mb():
    with open("/proc/meminfo") as f:
        for line in f:
            if line.startswith("MemAvailable:"):
                return int(line.split()[1]) // 1024
    return 0


def wait_for_memory(min_mb=900, max_wait=90):
    """Android kills big processes when RAM is tight; start a segment only when there is headroom."""
    t = time.time()
    while mem_available_mb() < min_mb and time.time() - t < max_wait:
        time.sleep(3)


def render_seg(clip, f0, f1, path):
    tmp = path[:-4] + ".part.mp4"
    for attempt in range(1, RETRIES + 1):
        if os.path.exists(tmp):
            os.remove(tmp)
        wait_for_memory()
        t = time.time()
        r = subprocess.run([sys.executable, os.path.join(HERE, "render.py"), clip,
                            "--f0", str(f0), "--f1", str(f1), "--out", tmp],
                           capture_output=True, text=True, cwd=HERE)
        n = packets(tmp)
        if r.returncode == 0 and n == f1 - f0:
            os.replace(tmp, path)
            log(f"seg ok {clip} {f0}-{f1} ({time.time() - t:.0f}s, try {attempt})")
            return True
        err = (r.stderr.strip().splitlines() or [""])[-1][-200:]
        log(f"seg retry {clip} {f0}-{f1} try {attempt}: rc={r.returncode} frames={n} {err}")
        time.sleep(min(30, 4 + 2 * attempt))
    return False


def concat(files, out, expect):
    lst = out[:-4] + ".list.txt"
    with open(lst, "w") as f:
        for p in files:
            f.write(f"file '{os.path.abspath(p)}'\n")
    tmp = out[:-4] + ".part.mp4"
    r = subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "concat", "-safe", "0", "-i", lst,
                        "-c", "copy", "-movflags", "+faststart", tmp], capture_output=True, text=True)
    os.remove(lst)
    n = packets(tmp)
    if r.returncode != 0 or n != expect:
        log(f"ERROR concat {os.path.basename(out)} rc={r.returncode} frames={n}/{expect} {r.stderr[-200:]}")
        return False
    os.replace(tmp, out)
    log(f"concat ok {os.path.basename(out)} ({n} frames, {n / 60:.1f}s)")
    return True


def main():
    want = sys.argv[1:] or [c for c, _ in CLIPS]
    os.makedirs(SEG, exist_ok=True)
    plan = []
    for clip, name in CLIPS:
        if clip in want:
            nfr = nframes(clip)
            plan.append((clip, name, nfr, [(f0, min(nfr, f0 + SEGLEN)) for f0 in range(0, nfr, SEGLEN)]))
    total = sum(len(p[3]) for p in plan)
    log(f"plan: {', '.join(f'{c} {n} frames/{len(s)} seg' for c, _, n, s in plan)}")
    done = 0
    finals = []
    t0 = time.time()
    for clip, name, nfr, segs in plan:
        final = os.path.join(OUT, name)
        paths = []
        for f0, f1 in segs:
            p = os.path.join(SEG, f"{clip}_{f0:04d}.mp4")
            if packets(p) != f1 - f0 and not render_seg(clip, f0, f1, p):
                log(f"ERROR giving up on {clip} {f0}-{f1}")
                sys.exit(1)
            paths.append(p)
            done += 1
            log(f"progress {done}/{total} segments ({time.time() - t0:.0f}s)")
        if packets(final) != nfr and not concat(paths, final, nfr):
            sys.exit(1)
        finals.append((final, nfr))
    if len(finals) == len(CLIPS):
        film = os.path.join(OUT, FILM)
        if not concat([f for f, _ in finals], film, sum(n for _, n in finals)):
            sys.exit(1)
    log("ALL DONE")


if __name__ == "__main__":
    main()
