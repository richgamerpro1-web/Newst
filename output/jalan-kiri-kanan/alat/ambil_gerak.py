"""Ambil satu siklus jalan dari rekaman gerak manusia asli (CMU Motion Capture, format BVH).

Data: mocap.cs.cmu.edu (dana NSF EIA-0196217), salinan BVH: github.com/una-dinosauria/cmu-mocap. Bebas dipakai.
Hasil: posisi tiap sendi pada 96 fase, dalam satuan panjang tungkai, dilihat dari kerangka yang
bergerak dengan kecepatan tetap. Karena itu telapak yang menapak otomatis mundur lurus dan tidak tergelincir.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np

SENDI = {"pinggang": "Hips", "dada": "Spine1", "leher": "Neck1", "kepala": "Head",
         "kaR": "RightUpLeg", "luR": "RightLeg", "maR": "RightFoot", "jaR": "RightToeBase",
         "kaL": "LeftUpLeg", "luL": "LeftLeg", "maL": "LeftFoot", "jaL": "LeftToeBase",
         "baR": "RightArm", "siR": "RightForeArm", "taR": "RightHand",
         "baL": "LeftArm", "siL": "LeftForeArm", "taL": "LeftHand"}
F = 96


def baca_bvh(p):
    tok = Path(p).read_text().split()
    i, n = 0, []                                                  # n: [nama, induk, offset, kanal]
    tumpuk = []
    while tok[i] != "MOTION":
        t = tok[i]
        if t in ("ROOT", "JOINT"):
            n.append([tok[i + 1], tumpuk[-1] if tumpuk else -1, None, []]); i += 2
        elif t == "End":
            n.append([n[tumpuk[-1]][0] + "_ujung", tumpuk[-1], None, []]); i += 2
        elif t == "{":
            tumpuk.append(len(n) - 1); i += 1
        elif t == "}":
            tumpuk.pop(); i += 1
        elif t == "OFFSET":
            n[tumpuk[-1]][2] = np.array([float(v) for v in tok[i + 1:i + 4]]); i += 4
        elif t == "CHANNELS":
            k = int(tok[i + 1]); n[tumpuk[-1]][3] = tok[i + 2:i + 2 + k]; i += 2 + k
        else:
            i += 1
    i += 1
    nf = int(tok[i + 1]); dt = float(tok[i + 4]); i += 5
    d = np.array(tok[i:], float).reshape(nf, -1)
    return n, d, dt


def rot(ax, deg):
    r = np.radians(deg); c, s, o, z = np.cos(r), np.sin(r), np.ones_like(r), np.zeros_like(r)
    m = {"X": [o, z, z, z, c, -s, z, s, c], "Y": [c, z, s, z, o, z, -s, z, c], "Z": [c, -s, z, s, c, z, z, z, o]}[ax]
    return np.stack(m, -1).reshape(len(r), 3, 3)


def posisi(p):
    n, d, dt = baca_bvh(p)
    T = len(d); G, P, k = [], [], 0
    for nama, induk, off, kan in n:
        loc = np.tile(np.eye(3), (T, 1, 1)); t = np.tile(off, (T, 1))
        for c in kan:
            v = d[:, k]; k += 1
            if c.endswith("position"):
                t[:, "XYZ".index(c[0])] += v
            else:
                loc = loc @ rot(c[0], v)
        if induk < 0:
            G.append(loc); P.append(t)
        else:
            P.append(P[induk] + np.einsum("tij,tj->ti", G[induk], t)); G.append(G[induk] @ loc)
    ix = {a[0]: j for j, a in enumerate(n)}
    return {a: P[ix[b]] for a, b in SENDI.items()}, dt


def halus(x, w):
    k = np.hanning(w | 1); k /= k.sum()
    p = len(k) // 2
    y = np.pad(x, [(p, p)] + [(0, 0)] * (x.ndim - 1), "edge")
    return np.apply_along_axis(lambda v: np.convolve(v, k, "valid"), 0, y)


def siklus(p, simetris=True):
    J, dt = posisi(p)
    tung = np.linalg.norm(J["luR"] - J["kaR"], axis=1).mean() + np.linalg.norm(J["maR"] - J["luR"], axis=1).mean()
    pin = halus(J["pinggang"][:, [0, 2]], int(0.9 / dt))
    v = np.gradient(pin, axis=0) / dt
    laju = np.linalg.norm(v, axis=1)
    arah = np.unwrap(np.arctan2(v[:, 0], v[:, 1]))
    f = np.stack([np.sin(arah), np.cos(arah)], 1)                 # arah maju tiap frame
    maju = ((J["maR"] - J["pinggang"])[:, [0, 2]] * f).sum(1)
    maju = halus(maju[:, None], int(0.12 / dt))[:, 0]
    hs = [i for i in range(5, len(maju) - 5) if maju[i] == maju[max(0, i - int(.35 / dt)):i + int(.35 / dt)].max()
          and maju[i] > 0.15 * tung]
    calon = []
    for a, b in zip(hs, hs[1:]):
        T = (b - a) * dt
        if not 0.6 < T < 2.4:
            continue
        belok = abs(arah[b] - arah[a]); rata = laju[a:b].mean(); goyang = laju[a:b].std() / max(rata, 1e-6)
        if rata < 0.35 * tung:
            continue
        calon.append((belok + goyang * 0.8, a, b, T))
    calon.sort()
    if not calon:
        return None
    pilih = [c for c in calon[:6] if c[0] < calon[0][0] + 0.25]
    kum = []
    for _, a, b, T in pilih:
        t = np.linspace(0, 1, F, endpoint=False)
        g = np.arange(a, b + 1)
        th = math.atan2(*(pin[b] - pin[a]))
        fx, fz = math.sin(th), math.cos(th)
        pinggang0 = J["pinggang"]
        vel = ((pinggang0[b] - pinggang0[a])[0] * fx + (pinggang0[b] - pinggang0[a])[2] * fz)
        dasar = min(J["jaR"][a:b, 1].min(), J["jaL"][a:b, 1].min())
        o = {}
        for k, X in J.items():
            q = X[g] - pinggang0[a] * [1, 0, 1]
            u = (g - a) / (b - a)
            m = q[:, 0] * fx + q[:, 2] * fz - vel * u             # maju, dikurangi laju tetap
            s = q[:, 0] * fz - q[:, 2] * fx                       # ke kiri(+)/kanan(-) badan
            y = q[:, 1] - dasar
            w = np.stack([m, y, s], 1) / tung
            w -= np.outer(u, w[-1] - w[0])                        # ujung siklus = awal siklus
            o[k] = np.stack([np.interp(t, u, w[:, c]) for c in range(3)], 1)
        geser = np.mean([o["pinggang"][:, 0].mean()]); sis = o["pinggang"][:, 2].mean()
        for k in o:
            o[k][:, 0] -= geser; o[k][:, 2] -= sis
        kum.append((o, vel / tung, T))
    o = {k: np.mean([c[0][k] for c in kum], 0) for k in SENDI}
    if simetris:
        h = {}
        for k in o:
            pas = k[:-1] + {"R": "L", "L": "R"}[k[-1]] if k[-1] in "RL" else k
            z = np.roll(o[pas], F // 2, 0) * [1, 1, -1]
            h[k] = (o[k] + z) / 2
        o = h
    return {"langkah": float(np.mean([c[1] for c in kum])), "detik": float(np.mean([c[2] for c in kum])), "n": len(kum),
            "sendi": {k: np.round(v, 4).tolist() for k, v in o.items()}}


if __name__ == "__main__":
    d = Path(sys.argv[1]); hasil = {}
    for f in sys.argv[2:]:
        r = siklus(d / f"{f}.bvh")
        if r is None:
            print(f, "tidak ada siklus lurus"); continue
        s = {k: np.array(v) for k, v in r["sendi"].items()}
        y = s["pinggang"][:, 1]
        def sudut(a, b):
            q = s[b] - s[a]; return np.degrees(np.arctan2(q[:, 0], -q[:, 1]))
        paha, betis = sudut("kaR", "luR"), sudut("luR", "maR"); ln, sk = sudut("baR", "siR"), sudut("siR", "taR")
        condong = np.degrees(np.arctan2((s["leher"] - s["pinggang"])[:, 0], (s["leher"] - s["pinggang"])[:, 1]))
        print(f"{f:8} n={r['n']} T={r['detik']:.2f}s langkah={r['langkah']:.2f} naikturun={np.ptp(y):.3f} "
              f"paha {paha.min():.0f}..{paha.max():.0f} lutut {(paha-betis).min():.0f}..{(paha-betis).max():.0f} "
              f"lengan {ln.min():.0f}..{ln.max():.0f} siku {(sk-ln).min():.0f}..{(sk-ln).max():.0f} condong {condong.mean():.0f} "
              f"goyang {np.ptp(s['pinggang'][:,2]):.3f}")
        hasil[f] = r
    json.dump(hasil, open(d / "siklus.json", "w"))
