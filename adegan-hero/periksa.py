"""Memeriksa adegan: python3 adegan-hero/periksa.py. Hero harus sama persis dengan sheet-nya, dan akhir harus menyambung ke awal."""
import json
import multiprocessing
import subprocess
from concurrent.futures import ProcessPoolExecutor

import numpy as np

from buat_adegan import DI, SUSUNAN, TEMA, Adegan


def periksa(kerja):
    nama, susunan = kerja
    a = Adegan(nama, susunan)
    salah = solid = luar = 0
    besar = {m + u for m, q in a.saat if q > 1 for u in range(14)}
    for t in sorted({0, a.lama - 1, *range(5, a.lama, 23)} - besar):    # saat lantai berguncang seluruh gambar bergeser
        f, (p, dx, dy) = a.frame(t), a.film[t]
        ys, xs = np.nonzero(p[..., 3] == 255)
        Y, X = ys + a.pijak[1] + dy, xs + a.pijak[0] + dx
        ada = (Y >= 0) & (Y < a.h) & (X >= 0) & (X < a.w)
        luar += int((~ada).sum())
        salah += int((f[Y[ada], X[ada]] != p[ys[ada], xs[ada], :3]).any(-1).sum())
        solid += int(ada.sum())
    beda = lambda i, j: float(np.abs(a.frame(i).astype(int) - a.frame(j)).mean())
    wajar, ujung = max(beda(1, 2), beda(a.lama - 3, a.lama - 2)), beda(a.lama - 1, 0)
    q = json.loads(subprocess.run(["ffprobe", "-v", "error", "-count_packets", "-select_streams", "v", "-show_entries",
                                   "stream=width,height,avg_frame_rate,nb_read_packets", "-of", "json", str(DI / "video" / f"{nama}_{susunan}.mp4")],
                                  capture_output=True, text=True).stdout or "{}").get("streams", [{}])[0]
    video = int(q.get("nb_read_packets", 0)) == a.lama and q["avg_frame_rate"] == "30/1"
    lulus = salah == 0 and ujung < 1.6 * wajar and video
    return lulus, (f"{'OK   ' if lulus else 'GAGAL'} {nama:16} {susunan:6} hero {salah}/{solid} piksel beda, {luar} di luar layar | "
                   f"sambungan {ujung:.2f} (antarframe biasa {wajar:.2f}) | video {q.get('width')}x{q.get('height')} {q.get('nb_read_packets')}/{a.lama} frame")


if __name__ == "__main__":
    with ProcessPoolExecutor(None, multiprocessing.get_context("spawn")) as ex:
        hasil = list(ex.map(periksa, [(n, s) for n in TEMA for s in SUSUNAN]))
    print(*(b for _, b in hasil), sep="\n")
    raise SystemExit(0 if all(l for l, _ in hasil) else 1)
