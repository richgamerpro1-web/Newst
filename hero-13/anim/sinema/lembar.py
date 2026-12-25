"""Hasil akhir adegan sinema, dibuat dari hasil/bingkai (jalankan `sinema.py semua` dulu).

    python3 lembar.py            # lembar adegan, lembar hero (transparan + JSON), video, lalu pemeriksaan
    python3 lembar.py periksa    # pemeriksaan saja"""
import json, os, subprocess, sys
import numpy as np
from PIL import Image, ImageDraw
import sinema as s
import tokoh as tk

O = s.HASIL; LATAR = (26, 20, 40); KUNING = (255, 255, 120)
ADEGAN = [('bukit', 120, 213, tk.bukit), ('atas', 213, 256, tk.atas), ('batu', 344, 350, tk.batu), ('lewat', 422, 437, tk.lewat)]
def baca(i): return Image.open(f'{O}/bingkai/{i:04d}.png')


def nomor(W, x, y, n, k=2):
    t = Image.new('L', (40, 12)); ImageDraw.Draw(t).text((0, 0), str(n), fill=255); t = t.point(lambda v: 255 if v > 110 else 0).resize((40 * k, 12 * k), 0)
    for dx, dy, c in ((k // 2, k // 2, (0, 0, 0)), (0, 0, KUNING)): W.paste(Image.new('RGB', t.size, c), (x + dx, y + dy), t)


def lembar_adegan(kol=8, tiap=4, sela=4):
    L = list(range(s.AWAL, s.AKHIR + 1, tiap)); w, h = s.KB.L, s.KB.T; W = Image.new('RGB', (kol * (w + sela) + sela, -(-len(L) // kol) * (h + sela) + sela), LATAR)
    for k, i in enumerate(L): x, y = sela + k % kol * (w + sela), sela + k // kol * (h + sela); W.paste(baca(i).convert('RGB'), (x, y)); nomor(W, x + 5, y + 2, i - s.AWAL)
    W.save(O + '/lembar_adegan.png', optimize=True); return W.size, len(L)


def hero(b, c):
    """badan di atas cahaya cincin apinya, alfa apa adanya"""
    u = Image.new('RGBA', (b.shape[1], b.shape[0])); p = u.load()
    for (x, y), v in c.items():
        if 0 <= x < u.width and 0 <= y < u.height: p[x, y] = tuple(int(q) for q in v)
    a = np.array(u); m = b[..., 3] > 0; a[m] = b[m]; return a


def lembar_hero(kol=16):
    F = [(n, i, hero(*f(i))) for n, a, b, f in ADEGAN for i in range(a, b)]; H, L = F[0][2].shape[:2]; W = Image.new('RGBA', (kol * L, -(-len(F) // kol) * H)); J = []
    for k, (n, i, a) in enumerate(F): x, y = k % kol * L, k // kol * H; W.paste(Image.fromarray(a), (x, y)); J.append(dict(nama=f'{n}_{i:03d}', aksi=n, gambar=i - s.AWAL, x=x, y=y, w=L, h=H))
    W.save(O + '/hero_transparan.png', optimize=True); json.dump(dict(lembar='hero_transparan.png', fps=24, sel=[L, H], jangkar=[54, 73], bingkai=J), open(O + '/hero_transparan.json', 'w'), indent=1)
    P = [q for q in F if (q[1] - s.AWAL) % 4 == 0 or q[0] in ('batu', 'lewat') and q[1] % 2 == 0]; k_ = 3; V = Image.new('RGB', (8 * L * k_, -(-len(P) // 8) * H * k_), LATAR)
    for k, (n, i, a) in enumerate(P): t = Image.fromarray(a).resize((L * k_, H * k_), 0); x, y = k % 8 * L * k_, k // 8 * H * k_; V.paste(t, (x, y), t); nomor(V, x + 6, y + 4, i - s.AWAL)
    V.save(O + '/lembar_hero.png', optimize=True); return W.size, len(F), V.size, len(P)


def video(k=4):
    p = subprocess.Popen(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{s.KB.L}x{s.KB.T}', '-r', '24', '-i', '-', '-vf', f'scale=iw*{k}:ih*{k}:flags=neighbor', '-c:v', 'libx264', '-preset', 'medium', '-crf', '17', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', O + '/adegan.mp4'], stdin=subprocess.PIPE)
    for i in range(s.AWAL, s.AKHIR + 1): p.stdin.write(baca(i).convert('RGB').tobytes())
    p.stdin.close(); assert p.wait() == 0; return os.path.getsize(O + '/adegan.mp4')


def periksa():
    """warna dan bentuk hero harus persis dari rig aslinya; tidak boleh ada gambar kosong, kembar, atau putaran yang meloncat"""
    asli = {tuple(int(v) for v in c[:3]) for c in tk.m.h.P.values()}; sal = []; n = 0; larut = {i for a, b, _ in s.LARUT for i in range(a, b)}
    for nm, a, b, f in ADEGAN:
        for i in range(a, b):
            B, _ = f(i); al = B[..., 3]; W = {tuple(int(v) for v in c) for c in np.unique(B[al > 0][:, :3], axis=0)}
            if not W <= asli: sal.append((i, 'warna asing', W - asli))
            if set(np.unique(al)) - {0, 255}: sal.append((i, 'badan setengah bening'))
            if i in larut: continue
            r = dict(bukit=s.shot2, atas=s.shot3, batu=s.shot5, lewat=s.shot7)[nm](i)[1]; g = np.array(baca(i))
            if 'lukis' in r: M = r['lukis']; m = M[..., 3] > 0; ok = (g[m][:, :3] == M[m][:, :3]).all(); n += m.sum()
            else:
                K = s.KH; m = np.zeros((K.T, K.L), bool); C = np.zeros((K.T, K.L, 3), np.uint8); q = s._tata(B, r['x'], r['y'], K); m = q[..., 3] > 0
                if r.get('depan'): m &= ~r['depan'][0]
                ok = (g[::2, ::2, :3][m] == q[m][:, :3]).all() and (g[1::2, 1::2, :3][m] == q[m][:, :3]).all(); n += m.sum()
            if not ok: sal.append((i, 'piksel hero berubah'))
    G = [np.array(baca(i).convert('RGB').resize((96, 48), Image.BOX), np.int16) for i in range(s.AWAL, s.AKHIR + 1)]; d = [float(np.abs(a - b).mean()) for a, b in zip(G, G[1:] + G[:1])]; kos = [k for k, a in enumerate(G) if a.std() < 8]; kem = [k for k, v in enumerate(d) if v < .02]
    pot = {b - s.AWAL - 1 for b, _ in s.BATAS}; bi = sorted(v for k, v in enumerate(d[:-1]) if k not in pot); print(f'{len(G)} gambar; {n} piksel hero dibandingkan dengan rig; masalah: {sal[:5] or "tidak ada"}'); print('kosong:', kos or 'tidak ada', '| kembar:', kem or 'tidak ada'); print(f'beda antargambar: tengah {bi[len(bi) // 2]:.2f}, terbesar di luar potongan {bi[-1]:.2f}; sambungan putaran {d[-1]:.2f}')
    return not (sal or kos)


if __name__ == '__main__':
    if sys.argv[1:] != ['periksa']: print('adegan', lembar_adegan()); print('hero', lembar_hero()); print('video', video())
    sys.exit(0 if periksa() else 1)
