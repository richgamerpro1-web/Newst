"""Berduka: semua hero berlutut merunduk, terisak, lalu bangkit lagi. Tidak ada gambar baru: tiap gambarnya disalin apa adanya dari
sheet gerak dan aksi hero itu sendiri. Yang tidak punya gambar berlutut diturunkan sampai betisnya tertutup lantai.

python3 duka.py            membungkus <hero>_duka.png dan .txt, lalu menulis MournData.kt
"""
import glob,os,heapq,re
import numpy as np
from PIL import Image
from scipy import ndimage
from kotlin import rentang,ulang,pecah,APP
from paket_aksi import rak,OUT
NAMES=['war_machine','falcon','doctor_strange','spider_man','vision','hawkeye','scarlet_witch','captain_america','thor','hulk','iron_man','black_widow','black_panther','shang_chi']
# hero: (pose berlutut, gambar lain selama terisak, turun berapa px, mata tempat air matanya keluar terhadap titik pijak)
POSE={1:(('jurus',68),[],5,(9,-20)),2:(('serang',5),[],8,(3,-21)),3:(('gerak',176),[],10,(3,-23)),4:(('gaya',22),[],0,(-2,-21)),5:(('gerak',168),[],8,(3,-23)),
      6:(('gerak',130),[],0,(3,-17)),7:(('gerak',150),[149,150,151,150],2,(1,-20)),8:(('gerak',119),[],7,(2,-18)),9:(('pamungkas',13),[],0,(10,-26)),10:(('gerak',171),[],0,(5,-33)),
      12:(('gerak',112),[],2,(1,-19)),13:(('gerak',130),[],0,(3,-20)),14:(('sujud',91),list(range(910,918)),2,(6,-28))}
TURUN,BANGKIT=20,18              # tick 1/30 detik
CW,CH,OX,OY=150,120,70,100      # kanvas pembanding dan titik pijaknya
def semua(h):
    n=NAMES[h-1]; k=open(APP+'java/id/newst/ui/components/desktop/HeroMoveData.kt').read()
    m=re.search(r'heroId = %d, frameWidth = (\d+), frameHeight = (\d+), columns = (\d+), cells = (\d+), footX = (\d+), footY = (\d+).*?"diam\|(\d+)'%h,k,re.S); w,hh,kol,jml,fx,fy,diam=map(int,m.groups())
    im=np.asarray(Image.open(APP+'res/drawable-nodpi/hero_move_%s.png'%n).convert('RGBA')); c={('gerak',i):(im[i//kol*hh:i//kol*hh+hh,i%kol*w:i%kol*w+w],-fx,-fy) for i in range(jml)}
    for f in sorted(glob.glob(OUT+n+'_*.txt')):
        s=os.path.basename(f)[len(n)+1:-4]
        if s not in ('serang','spesial','jurus','pamungkas','gaya','senjata'): continue
        im=np.asarray(Image.open(f[:-3]+'png').convert('RGBA'))
        for i,l in enumerate(open(f).read().split('\n')):
            if l.strip(): x,y,a,b,ox,oy=map(int,l.split()); c[(s,i)]=(im[y:y+b,x:x+a],ox,oy)
    if h==14: c.update(sujud_shang(c))
    return c,('gerak',diam)
def sujud_shang(c):
    """Shang-Chi hanya menghadap ke samping sambil menekuk lutut di gerakan mendaratnya, saat cincin apinya sedang terlempar.
    Badannya diambil apa adanya dari sana (tanpa debu dan potongan cincin yang jauh); cincin apinya digambar lagi di belakangnya."""
    import shang; o={}
    for i,n in [(i,i) for i in range(88,101)]+[(91,910+j) for j in range(8)]:      # 910..917: pose berlututnya, dengan apinya yang terus menyala
        g,ox,oy=c[('pamungkas',i)]; a=ndimage.label(g[...,3]==255)[0]; b=np.where((a==np.bincount(a[:,max(0,-ox-10):-ox+10].ravel())[1:].argmax()+1)[...,None],g,0); ys,xs=np.where(b[...,3]>0); g=b[ys.min():ys.max()+1,xs.min():xs.max()+1]; ox+=xs.min(); oy+=ys.min(); kepala=np.where(g[:9,:,3].any(0))[0]; ox=2-int(round((kepala[0]+kepala[-1])/2))
        f=np.zeros((80,90,4),np.uint8); y=-oy-44
        for (X,Y),w in shang.api(2*(n-910) if n>900 else i-91,1,-y,utuh=1).items():
            if 0<=X-54+45<90 and 0<=Y-74+75<75: f[Y-74+75,X-54+45]=w
        z=f[75+oy:75+oy+g.shape[0],45+ox:45+ox+g.shape[1]]; z[g[...,3]>0]=g[g[...,3]>0]; o[('sujud',n)]=(f,-45,-75)
    return o
def kanvas(q):
    g,ox,oy=q; o=np.zeros((CH+20,CW,4),np.int16); H,W=g.shape[:2]; x0=max(0,-(OX+ox)); y0=max(0,-(OY+oy)); g=g[y0:,x0:][:CH+20-max(0,OY+oy),:CW-max(0,OX+ox)]; o[max(0,OY+oy):max(0,OY+oy)+g.shape[0],max(0,OX+ox):max(0,OX+ox)+g.shape[1]]=g
    a=o[...,3]; w=o[...,0]*2+o[...,1]*5+o[...,2]; return np.stack([a,(w//8)*a//255],-1)
def jarak(A):
    """beda tiap pasang gambar, dalam px penuh"""
    B=A.reshape(len(A),-1).astype(np.int16); return np.stack([np.abs(B-b).reshape(len(B),-1,2).max(-1).sum(1)/255. for b in B])
def jalur(K,D,dari,ke):
    """urutan gambar dari satu pose ke pose lain yang perubahan antargambarnya paling halus"""
    dekat={dari:0.}; asal={}; q=[(0.,K.index(dari))]; selesai=set()
    while q:
        d,i=heapq.heappop(q)
        if i in selesai: continue
        selesai.add(i); a=K[i]
        if a==ke: break
        for j,b in enumerate(K):
            if j in selesai: continue
            n=d+D[i][j]**2.6+2000
            if n<dekat.get(b,1e18): dekat[b]=n; asal[b]=a; heapq.heappush(q,(n,j))
    p=[ke]
    while p[-1]!=dari: p.append(asal[p[-1]])
    return p[::-1]
def halus(t): return t*t*(3-2*t)
def susun(h):
    """-> daftar (gambar, turun px, tahan) dan batas bagian terisaknya"""
    c,diam=semua(h); ke,isak,dalam,mata=POSE[h]
    def pijak(q): g,ox,oy=q; ys=np.where((g[...,3]>40).sum(1)>=3)[0]; return len(ys)>0 and -2<=ys[-1]+oy+1<=4 and -ys[0]-oy<=80 and ox>-62 and ox+g.shape[1]<72
    K=[k for k,q in c.items() if pijak(q) or k in (diam,ke)]; D=jarak(np.stack([kanvas(c[k]) for k in K])); p=jalur(K,D,diam,ke); naik=p[::-1]
    beda=[int(D[K.index(a)][K.index(b)]) for a,b in zip(p,p[1:])]
    def lewat(p,a,b,lama):     # sekian tick melewati jalurnya, badannya turun atau naik bersama
        o=[]
        for t in range(lama):
            q=(p[min(len(p)-1,int(halus((t+.5)/lama)*len(p)))],round(a+(b-a)*halus(t/(lama-1))))
            if o and o[-1][:2]==q: o[-1]=(*q,o[-1][2]+1)
            else: o.append((*q,1))
        return o
    F=[(diam,0,1)]+lewat(p,0,dalam,TURUN)
    awal=len(F); T=isak and [(ke[0],i) for i in isak] or [ke]
    pola=[(0,12+h%4*2),(1,3),(0,3),(1,3),(0,3),(1,4),(0,9+h%3*3),(1,3),(0,4),(1,5)]      # diam menahan napas, tiga isakan, diam, dua isakan
    if len(T)==1: F+=[(ke,dalam+d,t) for d,t in pola]
    else: F+=[(T[i%len(T)],dalam+(1 if i%8 in (3,5) else 0),4) for i in range(16)]
    akhir=len(F)-1
    F+=lewat(naik,dalam,0,BANGKIT)+[(diam,0,2)]
    print('%-16s turun %2d gambar, bangkit %2d gambar, beda terbesar %d px, jalur %s'%(NAMES[h-1],len(p),len(naik),max(beda),' '.join('%s%d'%(k[0][:2],k[1]) for k in p)),flush=True)
    return c,F,awal,akhir,mata
def potong(q,d):
    """gambar yang sama, diturunkan [d] px; yang di bawah lantai tidak ikut"""
    g,ox,oy=q
    if d: g=g[:max(1,-oy-d)]; oy+=d
    a=g[...,3]; ys,xs=np.where(a>0); x0,x1,y0,y1=xs.min(),xs.max()+1,ys.min(),ys.max()+1; return g[y0:y1,x0:x1],int(ox+x0),int(oy+y0)
def bungkus(h):
    c,F,awal,akhir,mata=susun(h); pot=[]; kunci={}; cells=[]; sel={}; main=[]; tahan=[]
    for k,d,t in F:
        g,ox,oy=potong(c[k],d); s=(g.shape,g.tobytes())
        if s not in kunci: kunci[s]=len(pot); pot.append(g)
        q=(kunci[s],ox,oy)
        if q not in sel: sel[q]=len(cells); cells.append(q)
        main.append(sel[q]); tahan.append(t)
    uk=[(g.shape[1],g.shape[0]) for g in pot]; W=min((w for w in range(max(256,max(u[0] for u in uk)),1025,8) if rak(uk,w)[1]<=1024),key=lambda w:w*rak(uk,w)[1]); L,H=rak(uk,W); o=np.zeros((H,W,4),np.uint8)
    for g,(x,y) in zip(pot,L): o[y:y+g.shape[0],x:x+g.shape[1]]=g
    b='%s_duka'%NAMES[h-1]; warna=np.unique(np.ascontiguousarray(o).view(np.uint32))
    if len(warna)<=256:
        rgba=np.frombuffer(warna.tobytes(),np.uint8).reshape(-1,4); im=Image.fromarray(np.searchsorted(warna,np.ascontiguousarray(o).view(np.uint32)[...,0]).astype(np.uint8),'P'); im.putpalette(rgba[:,:3].tobytes()); im.save(OUT+b+'.png',optimize=True,transparency=rgba[:,3].tobytes())
    else: Image.fromarray(o).save(OUT+b+'.png',optimize=True)
    e=np.asarray(Image.open(OUT+b+'.png').convert('RGBA')); assert np.array_equal(e[...,3],o[...,3]) and np.array_equal(e[o[...,3]>0],o[o[...,3]>0]),b
    open(OUT+b+'.txt','w').write('\n'.join('%d %d %d %d %d %d'%(*L[p],*uk[p],ox,oy) for p,ox,oy in cells)+'\n')
    kuat=lambda g:np.where((g[...,3]>=150).any(0))[0]; depan=max(ox+int(kuat(pot[p])[-1])+1 for p,ox,_ in cells); belakang=max(-ox-int(kuat(pot[p])[0]) for p,ox,_ in cells)
    s='|'.join(['duka',rentang(main),ulang(tahan),'0*%d'%len(main),'0*%d'%len(main),''])
    kt=['        // %s: %d gambar'%(b,len(pot)),'        Mourning(','            HeroAct(','                heroId = %d, sheet = "aksi/%s", width = %d, height = %d, front = %d, back = %d, top = %d, bottom = %d,'%(h,b,W,H,depan,belakang,min(q[2] for q in cells),max(q[2]+uk[q[0]][1] for q in cells)),'                '+' +\n                    '.join('"%s"'%q for q in pecah(s,112))+',','                loop = %d..%d,'%(awal,akhir),'            ),','            eyeX = %d, eyeY = %d,'%mata,'        ),']
    return kt,len(pot),os.path.getsize(OUT+b+'.png')
if __name__=='__main__':
    from multiprocessing import Pool
    with Pool(4) as kerja: R=kerja.map(bungkus,POSE,chunksize=1)
    L=['package id.newst.ui.components.desktop','','/** Satu hero berduka: berlutut, terisak selama [HeroAct.loop], lalu bangkit. ([eyeX], [eyeY]) = matanya selama terisak (px sprite dari titik pijak, menghadap kanan). */','internal class Mourning(val act: HeroAct, val eyeX: Int, val eyeY: Int)','','/**',' * Hero berduka di hadapan Iron Man yang gugur. Gambarnya disalin apa adanya dari sheet gerak dan aksi masing-masing.',' * Dibuat oleh hero-13/anim/gerak/duka.py; jangan diubah dengan tangan. Formatnya sama dengan [HeroActData].',' */','internal object MournData {','    val all: Map<Int, Mourning> = listOf(']
    for kt,_,_ in R: L+=kt
    L+=['    ).associateBy { it.act.heroId }','','    fun actOf(heroId: Int): Map<ActKind, HeroAct> = all[heroId]?.let { mapOf(ActKind.MOURN to it.act) }.orEmpty()','}','']; open(APP+'java/id/newst/ui/components/desktop/MournData.kt','w').write('\n'.join(L)); print('%d hero, %d gambar, %d KB'%(len(R),sum(r[1] for r in R),sum(r[2] for r in R)//1024))
