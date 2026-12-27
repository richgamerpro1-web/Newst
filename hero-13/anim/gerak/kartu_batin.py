"""Kartu kenangan di adegan batin (batin_strange.py): cuplikan video dipotong per babak, tiap babak satu lembar WebP. Gambarnya apa adanya, hanya
dipotong bingkainya dan dikecilkan; tidak dibuat piksel.

python3 kartu_batin.py video.mp4 1080:720:0:840      potongan bingkai menurut ffmpeg (lebar:tinggi:x:y)

Hasil: assets/atlas/batin/1.webp ... dan film.txt. Satu baris per babak: lebar dan tinggi satu gambar, banyak kolom, lalu gambar yang diputar
(23,976 per detik; "0*2 1-15" = gambar 0 dua kali, lalu 1 sampai 15)."""
import sys,os,subprocess
import numpy as np
from PIL import Image
from kotlin import APP,rentang
OUT=APP+'assets/atlas/batin/'; KOLOM=13
BABAK=[(36,105),(106,167),(168,214),(215,262),(263,310),(311,378),(379,431),(432,462),(463,476)]       # gambar pertama dan terakhir tiap babak, dihitung dari 1
UK=[(150,100)]*8+[(300,200)]                                                                           # yang terakhir tampil besar
def baca(video,potong):
    w,h=map(int,potong.split(':')[:2]); b=subprocess.run(['ffmpeg','-v','error','-i',video,'-vf','crop='+potong,'-fps_mode','passthrough','-f','rawvideo','-pix_fmt','rgb24','-'],capture_output=True,check=True).stdout
    return np.frombuffer(b,np.uint8).reshape(-1,h,w,3)
def lembar(F,uk):
    """gambar yang sama persis di mata (rekaman layar mengulangnya) disimpan sekali"""
    simpan=[]; main=[]
    for f in F:
        a=np.asarray(Image.fromarray(f).resize(uk,Image.LANCZOS))
        if not simpan or np.abs(a.astype(int)-simpan[-1]).mean()>.6: simpan.append(a)
        main.append(len(simpan)-1)
    k=min(KOLOM if uk[0]<200 else 6,len(simpan)); o=np.zeros((-(-len(simpan)//k)*uk[1],k*uk[0],3),np.uint8)
    for i,a in enumerate(simpan): y,x=i//k*uk[1],i%k*uk[0]; o[y:y+uk[1],x:x+uk[0]]=a
    return Image.fromarray(o),k,main
if __name__=='__main__':
    F=baca(*sys.argv[1:3]); os.makedirs(OUT,exist_ok=True); L=[]; mem=0
    for n,((a,b),uk) in enumerate(zip(BABAK,UK),1):
        im,k,main=lembar(F[a-1:b],uk); im.save(OUT+'%d.webp'%n,quality=80,method=6); L.append('%d %d %d %s'%(*uk,k,rentang(main))); mem+=im.width*im.height*2; print(n,im.size,main[-1]+1,'gambar',os.path.getsize(OUT+'%d.webp'%n)//1024,'KB')
    open(OUT+'film.txt','w').write('\n'.join(L)+'\n'); print('memori %.1f MB (dua bait per piksel)'%(mem/1e6))
