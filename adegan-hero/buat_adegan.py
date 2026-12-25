"""Adegan jurus tiap hero, 30 gambar per detik, akhir menyambung ke awal.

    python3 adegan-hero/buat_adegan.py                       semua hero, kedua susunan
    python3 adegan-hero/buat_adegan.py shang-chi hulk        hero tertentu
    python3 adegan-hero/buat_adegan.py --susunan hp thor     satu susunan saja

Gerakan hero diambil apa adanya dari app/src/main/assets/atlas/aksi (serang, jurus, ...) dan hero_move_*.png.
Waktu hantaman ("saat" di HeroActData.kt) yang menggerakkan langit: percikan, cincin, gelombang awan, dan ledakan.
"""
import argparse
import math
import multiprocessing
import os
import re
import subprocess
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image

os.environ.setdefault("NUMBA_NUM_THREADS", "1")     # satu proses per adegan sudah memakai semua inti

from langit import Langit, halus
from warna import TEMA, warna

DI = Path(__file__).resolve().parent
REPO = DI.parent
AKSI = REPO / "app/src/main/assets/atlas/aksi"
GERAK = REPO / "app/src/main/res/drawable-nodpi"
DATA = REPO / "app/src/main/java/id/newst/ui/components/desktop"
FPS = 30

URUT = {k: ("serang", "jurus") for k in TEMA} | {
    "shang-chi": ("jurus", "pamungkas"), "thor": ("spesial", "senjata"),
    "captain-america": ("serang", "spesial", "pamungkas", "jurus"), "iron-man": ("serang", "pamungkas", "jurus")}
# lebar, tinggi, cakrawala, titik pijak, pusat cincin, jari-jari cincin, skala video
SUSUNAN = {"hp": (216, 440, 312, (66, 372), (118, 150), 78, 3), "lebar": (320, 180, 112, (104, 150), (210, 56), 42, 3)}
KUAT = {"K": 1, "G1": 2, "G2": 3, "G3": 4}


def runs(teks):
    out = []
    for w in teks.split():
        if "-" in w[1:]:
            a, b = w.split("-")
            out += range(int(a), int(b) + 1)
        else:
            a, _, n = w.partition("*")
            out += [int(a)] * int(n or 1)
    return out


def sambung(berkas):
    return re.sub(r'" \+\s*\n\s*"', "", (DATA / berkas).read_text())


class Hero:
    """Semua gambar disimpan sebagai (rgba, dx, dy) dari titik pijak."""

    def __init__(s, nama):
        s.nama, garis = nama, nama.replace("-", "_")
        kt = sambung("HeroActData.kt")
        s.aksi = {}
        for m in re.finditer(rf'sheet = "aksi/{garis}_(\w+)".*?\n\s*"([^"]*)"', kt):
            kunci, sel, tahan, _, _, saat = m[2].split("|")
            tahan = runs(tahan)
            mulai = np.cumsum([0] + tahan)
            s.aksi[m[1]] = ([c for c, n in zip(runs(sel), tahan) for _ in range(n)],
                            [(int(mulai[int(a)]), KUAT[b]) for a, b in (q.split(":") for q in saat.split()) if b in KUAT])
        s.gambar = {}
        for k in URUT[nama]:
            im = np.array(Image.open(AKSI / f"{garis}_{k}.png").convert("RGBA"))
            kotak = [tuple(map(int, b.split())) for b in (AKSI / f"{garis}_{k}.txt").read_text().splitlines() if b.strip()]
            s.gambar[k] = [(im[y:y + h, x:x + w], dx, dy) for x, y, w, h, dx, dy in kotak]
        blok = re.search(rf"// {garis}: \d+ gambar(.*?)(?=// \w+: \d+ gambar|\Z)", sambung("HeroMoveData.kt"), re.S)[1]
        f = {k: int(re.search(k + r" = (-?\d+)", blok)[1]) for k in ("frameWidth", "frameHeight", "columns", "footX", "footY")}
        klip = {q.split("|")[0]: q.split("|") for q in re.findall(r'^\s*"(\w+\|.*?)"', blok, re.M)}
        diam = klip.get("diam") or klip["layang"]
        im = np.array(Image.open(GERAK / f"hero_move_{garis}.png").convert("RGBA"))
        fw, fh, kol = f["frameWidth"], f["frameHeight"], f["columns"]
        s.diam = []
        for c, n in zip(runs(diam[1]), runs(diam[3])):
            s.diam += [(im[c // kol * fh:(c // kol + 1) * fh, c % kol * fw:(c % kol + 1) * fw], -f["footX"], -f["footY"])] * n


def tempel(dst, spr, x, y):
    h, w = spr.shape[:2]
    H, W = dst.shape[:2]
    x0, y0, x1, y1 = max(0, x), max(0, y), min(W, x + w), min(H, y + h)
    if x0 >= x1 or y0 >= y1:
        return
    p = spr[y0 - y:y1 - y, x0 - x:x1 - x].astype(float)
    a = p[..., 3:] / 255
    dst[y0:y1, x0:x1] = dst[y0:y1, x0:x1] * (1 - a) + p[..., :3] * a


class Adegan:
    N = 10

    def __init__(s, nama, susunan):
        s.nama, s.susunan = nama, susunan
        s.w, s.h, hor, s.pijak, s.pusat, s.jari, s.skala = SUSUNAN[susunan]
        s.hero, s.c = Hero(nama), warna(nama)
        n = len(s.hero.diam)
        awal = n * max(1, round(48 / n))
        s.film, s.saat, s.mulai = [s.hero.diam[i % n] for i in range(awal)], [], []
        for k in URUT[nama]:
            s.mulai.append(len(s.film))
            sel, saat = s.hero.aksi[k]
            s.saat += [(len(s.film) + t, q) for t, q in saat]
            s.film += [s.hero.gambar[k][c] for c in sel]
        s.film += [s.hero.diam[i % n] for i in range(n * max(1, math.ceil(66 / n)))]
        s.lama = len(s.film)
        s.puncak = max(s.saat, key=lambda q: (q[1], q[0]))[0]
        s.satu = max(s.mulai[0] + 34, min(s.mulai[-1], s.puncak - 62))       # cincin mulai menyatu
        s.langit = Langit(s.c, s.w, s.h, hor, s.pijak, s.pusat, s.jari, s.lama, list(TEMA).index(nama))
        s.hor = hor
        s._lampu()
        benih = list(TEMA).index(nama)
        r = np.random.default_rng(11 + benih)
        i = np.arange(s.N)
        s.cx = s.w * (.10 + .80 * ((i * .618 + .30 + .17 * benih) % 1))
        s.cy = hor * (.10 + .50 * ((i * .414 + .15 + .29 * benih) % 1))
        s.cr, s.cs, s.cm = s.jari * (.20 + .16 * r.random(s.N)), .35 + .5 * r.random(s.N), r.random(s.N) * 3.14
        s.buka = s.mulai[0] - 6 + (i * (s.satu - s.mulai[0] - 12) / s.N).round()
        m, v = 230 if susunan == "hp" else 150, r.random
        s.bunga = np.stack([v(m) * 6.283, .4 + 8.2 * v(m) ** .9, 34 + 44 * v(m), v(m) * 6.28], 1) * [1, s.jari / 60, 1, 1]
        s.debu = np.stack([v(34) * s.w, v(34) * s.h, 1 + (v(34) * 2).astype(int), v(34) * 6.28], 1)

    def _lampu(s):
        """Cahaya di lantai mengikuti piksel terang sheet, dihitung di atas terangnya pose diam."""
        def ukur(g):
            p, dx, _ = g
            t = (p[..., 3] > 200) & (p[..., :3].max(-1) > 235) & (p[..., :3].astype(int).sum(-1) > 430)
            x = np.nonzero(t)[1] + dx
            return x
        dasar = len(ukur(s.hero.diam[0]))
        L = []
        for g in s.film:
            x = ukur(g)
            L.append((max(0, len(x) - dasar) / 420, x.mean() if len(x) else 0))
        L = np.array(L)
        k = np.array([.12, .2, .36, .2, .12])
        s.lampu = np.stack([np.convolve(np.pad(L[:, j], 2, "edge"), k, "valid") for j in (0, 1)], 1)

    def keadaan(s, t):
        N, C, J, pc = s.N, s.pusat, s.jari, s.puncak
        lewat = t - pc
        pukul = sum(math.exp(-(t - m) / 5) * q for m, q in s.saat if t >= m and m != pc)
        satu, rapat = float(halus(t, s.satu, s.satu + 30)), float(halus(t, pc - 15, pc - 1))
        cin = []
        if lewat < 0:
            for i in range(N):
                umur = t - s.buka[i]
                if umur <= 0:
                    continue
                m = float(halus(t, s.satu + 1.2 * i, s.satu + 24 + 1.2 * i))
                putar = .10 * umur + (max(0, t - s.satu) ** 2) * .0016
                a0, a1 = s.cr[i] * (1 + .12 * pukul), J * (.60 + .044 * i) * (1 + .05 * pukul)
                fase = i * math.pi / N + max(0, t - s.satu) * .035 + (max(0, t - s.satu) ** 2) * .00022
                b0, b1 = a0 * s.cs[i], a1 * max(.07, abs(math.cos(fase)))
                a, b = (a0 + (a1 - a0) * m) * (1 - .93 * rapat), (b0 + (b1 - b0) * m) * (1 - .93 * rapat)
                q = m * (1 - .10 * math.sin(m * math.pi))
                x, y = s.cx[i] + (C[0] - s.cx[i]) * q, s.cy[i] + (C[1] - s.cy[i]) * q
                miring = s.cm[i] * (1 - m) + (i * .314 + .012 * max(0, t - s.satu)) * m
                ekor = float(halus(umur, 0, 26)) * 1.05
                cin.append((x, y, a, max(b, .8), miring, putar, max(ekor, .02), 1.15 + .25 * m, min(1.15, .62 + .30 * m + .25 * pukul + .3 * rapat)))
        else:
            for j, (telat, laju, terang) in enumerate(((0, 6.4, 1.3), (3, 5.0, 1.0), (7, 3.7, .8), (12, 2.5, .6))):
                u = lewat - telat
                if u >= 0:
                    a = J * .10 + laju * J / 78 * 13 * (1 - math.exp(-u / 13)) * 1.9
                    cin.append((*C, a, a * (.97 - .10 * j), .3 * j, .2 * u * (-1) ** j, 1.05, 1.5 + u * .05, terang * math.exp(-u / 15)))
        ekor = s.lama - pc
        lepas = math.exp(-lewat / 13) if lewat >= 0 else 0
        gel = [(t - m, q * 4.5) for m, q in s.saat if 0 <= t - m < 70]
        L = [(s.lampu[t, 1], min(1.15, s.lampu[t, 0]), 34)]
        if s.nama == "shang-chi":
            L.append((0, .30 + .05 * math.sin(2 * math.pi * 12 * t / s.lama), 26))
        return dict(cincin=cin, gelombang=gel, lampu=L,
                    pusar=2.1 * float(halus(t, s.satu, pc)) * (1 - float(halus(t, pc, pc + min(60, ekor - 6)))),
                    lubang=float(halus(lewat, 0, 12)) * (1 - float(halus(lewat, 26, ekor - 4))),
                    kilat=(.80 * math.exp(-lewat / 5) if lewat >= 0 else 0) + min(.16, .05 * pukul),
                    pijar=.45 * satu * (lewat < 0) + .75 * rapat * (lewat < 0) + 1.1 * lepas,
                    dingin=.75 * satu * (lewat < 0) + .5 * lepas,
                    bintik=rapat if lewat < 0 else math.exp(-lewat / 4))

    def titik(s, out, x, y, panas, besar=False):
        x, y = int(math.floor(x)), int(math.floor(y))
        w = s.c.bara[int(np.clip(panas, 0, 1) * 5)]
        for i, j in ((0, 0), (1, 0), (0, 1), (1, 1)) if besar else ((0, 0),):
            if 0 <= x + i < s.w and 0 <= y + j < s.h:
                out[y + j, x + i] = w

    def bara(s, out, t):
        f = t / s.lama
        for x, y, n, p in s.debu:                                   # bara yang naik pelan, menyambung di ujung adegan
            yy = (y - n * s.h * f) % s.h
            s.titik(out, (x + 5 * math.sin(p + 6.283 * 3 * f)) % s.w, yy, .30 + .28 * math.sin(p + 6.283 * 7 * f))
        px, py = s.pijak
        for i in range(s.N):                                        # percikan dari badan hero menyalakan tiap cincin
            for j in range(9):
                u = (t - s.buka[i] + 16 - j * .55) / 16
                if 0 < u < 1:
                    e = u * u * (3 - 2 * u)
                    x = px + (s.cx[i] - px) * e + 22 * math.sin(math.pi * u) * (-1) ** i
                    y = py - 32 + (s.cy[i] - py + 32) * e
                    s.titik(out, x, y, 1 - j * .11, j < 2)
        u = t - s.puncak
        if 0 <= u < 80:                                             # hamburan ledakan: terhambat udara, lalu jatuh
            for th, v, umur, p in s.bunga:
                if u >= umur:
                    continue
                d = 15 * (1 - math.exp(-u / 15))
                x = s.pusat[0] + math.cos(th) * v * d
                y = s.pusat[1] + math.sin(th) * v * d * .9 + .5 * .055 * s.jari / 78 * u * u
                q = 1 - u / umur
                if q > .3 or math.sin(p + u * .9) > -.2:
                    s.titik(out, x, y, q * 1.05, q > .62)

    def frame(s, t):
        out = s.langit.gambar(t, s.keadaan(t)).astype(float)
        s.bara(out, t)
        p, dx, dy = s.film[t]
        tempel(out, p, s.pijak[0] + dx, s.pijak[1] + dy)
        gx = gy = 0.0                                               # lantai berguncang saat hantaman besar
        for m, q in s.saat:
            u = t - m
            if 0 <= u < 14 and q > 1:
                gx += (q - .6) * math.exp(-u / 4) * math.cos(u * 2.3)
                gy += (q - .6) * math.exp(-u / 4) * math.sin(u * 2.9 + 1)
        gx, gy = round(gx), round(gy)
        if gx or gy:
            out = out[np.clip(np.arange(s.h) - gy, 0, s.h - 1)][:, np.clip(np.arange(s.w) - gx, 0, s.w - 1)]
        return np.clip(np.round(out), 0, 255).astype(np.uint8)


def render(nama, susunan):
    a = Adegan(nama, susunan)
    k = a.skala
    keluar = DI / "video" / f"{nama}_{susunan}.mp4"
    keluar.parent.mkdir(exist_ok=True)
    p = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{a.w}x{a.h}", "-r", str(FPS), "-i", "-",
                          "-vf", f"scale={a.w * k}:{a.h * k}:flags=neighbor", "-c:v", "libx264", "-preset", "medium", "-crf", "28", "-tune", "animation", "-threads", "1",
                          "-pix_fmt", "yuv420p", "-movflags", "+faststart", str(keluar)], stdin=subprocess.PIPE)
    for t in range(a.lama):
        p.stdin.write(a.frame(t).tobytes())
    p.stdin.close()
    if p.wait():
        raise SystemExit(f"ffmpeg gagal: {keluar}")
    return f"{nama:16} {susunan:6} {a.lama} frame, ledakan di {a.puncak}, {keluar.stat().st_size / 1e6:.1f} MB"


def main():
    p = argparse.ArgumentParser()
    p.add_argument("hero", nargs="*", help="kosong = semua")
    p.add_argument("--susunan", choices=[*SUSUNAN, "semua"], default="semua")
    a = p.parse_args()
    salah = set(a.hero) - set(TEMA)
    if salah:
        p.error(f"hero tidak dikenal: {', '.join(salah)}. Pilihan: {', '.join(TEMA)}")
    kerja = [(h, s) for h in a.hero or TEMA for s in (SUSUNAN if a.susunan == "semua" else [a.susunan])]
    with ProcessPoolExecutor(min(os.cpu_count() or 1, len(kerja)), multiprocessing.get_context("spawn")) as ex:
        for baris in ex.map(render, *zip(*kerja)):
            print(baris, flush=True)


if __name__ == "__main__":
    main()
