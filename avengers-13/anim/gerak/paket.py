"""Bungkus gerak dasar 14 hero: satu sheet per hero + data gerak (Kotlin)."""
import sys,json,hashlib,os
from dasar import *
import udara, laba, layang
from lompat import lompat, henti2
OUT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','..','build','hero-paket',''); os.makedirs(OUT,exist_ok=True)
NAMES={'war':'war_machine','falcon':'falcon','strange':'doctor_strange','spider':'spider_man','vision':'vision','hawk':'hawkeye','scarlet':'scarlet_witch','cap':'captain_america','thor':'thor','hulk':'hulk','iron':'iron_man','widow':'black_widow','panther':'black_panther','shang':'shang_chi'}
ORDER=['war','falcon','strange','spider','vision','hawk','scarlet','cap','thor','hulk','iron','widow','panther','shang']
def susun(mod):
    S=dasar(mod); henti2(S)
    if mod not in('vision','falcon','strange','war'): lompat(S)
    if mod=='spider': laba.spider_udara(S)
    elif mod in FLY: getattr(udara,mod+'_turun')(S); getattr(udara,mod+'_naik')(S); getattr(layang,mod+'_layang')(S)
    elif mod=='iron':
        m=S.m; k=m.MS/FT; n=int(round(m.T0*k)); S.add('bangun',[m.squash(0 if i/k<1 else 1).rgba() if i/k<3 else m.draw(m.riseP(i/k)).rgba() for i in range(n+1)])
    return S
def pijak(mod,S,gy=74):
    """gambar di tanah: baris terbawah tepat di garis lantai. Ujung senjata yang menembus lantai dipotong, telapak digeser 1 px"""
    for k in ('ancang','tapak','bangun','darat'):
        if k not in S.seq: continue
        for i,f in enumerate(S.seq[k]['frames']):
            low=int(np.where((f[...,3]>200).any(1))[0].max())+1-gy
            if low==0: continue
            f=f.copy()
            if low>0 and mod in('thor','widow'): f[gy:]=0
            elif abs(low)==1: f=np.roll(f,-low,0)
            else: continue
            S.seq[k]['frames'][i]=f
def ringkas(v):
    """gambar kembar yang berurutan (dan tidak menggeser badan) -> satu gambar ditahan lebih lama"""
    fr,ge,ho=v['frames'],v['geser'],v['hold']; F=[];G=[];Hh=[];mp=[]
    for i,f in enumerate(fr):
        if F and np.array_equal(F[-1],f) and G[-1]==0 and not v.get('loop') and not v.get('utuh') and 'tangan' not in v: Hh[-1]+=ho[i]; G[-1]=ge[i]
        else: F.append(f);G.append(ge[i]);Hh.append(ho[i])
        mp.append(len(F)-1)
    return F,G,Hh,mp
def bungkus(mod,S,maxw=2040):
    m=S.m; cx=rnd(m.CX); gy=74; seqs={}; allf=[]
    for k,v in S.seq.items():
        F,G,Hh,mp=ringkas(v); seqs[k]=dict(F=F,geser=G,hold=Hh,v=v,mp=mp); allf+=F
    a=np.max(np.stack([f[...,3] for f in allf]),0); ys,xs=np.where(a>0); x0,x1,y0,y1=int(xs.min()),int(xs.max())+1,int(ys.min()),int(ys.max())+1
    w,h_=x1-x0,y1-y0; idx={}; cells=[]; data={}
    for k,v in seqs.items():
        ids=[]
        for f in v['F']:
            c=f[y0:y1,x0:x1]; key=c.tobytes()
            if key not in idx: idx[key]=len(cells); cells.append(c)
            ids.append(idx[key])
        d=dict(f=ids,geser=v['geser'],hold=v['hold']); src=v['v']
        if src.get('awal'): d['awal']=src['awal']
        if 'saat' in src: d['saat']={q:v['mp'][min(t,len(v['mp'])-1)] for q,t in src['saat'].items()}
        if 'tangan' in src: d['tangan']=[(rnd(x)-cx,rnd(y)-gy) for x,y in src['tangan']]
        data[k]=d
    cols=min(len(cells),maxw//w); rows=(len(cells)+cols-1)//cols; o=np.zeros((rows*h_,cols*w,4),np.uint8)
    for i,c in enumerate(cells): X,Y=(i%cols)*w,(i//cols)*h_; o[Y:Y+h_,X:X+w]=c
    return Image.fromarray(o),dict(nama=NAMES[mod],w=w,h=h_,kolom=cols,jumlah=len(cells),kakiX=cx-x0,kakiY=gy-y0,klip=data)
def satu(mod):
    S=susun(mod); pijak(mod,S); im,d=bungkus(mod,S); im.save(OUT+'hero_move_%s.png'%NAMES[mod],optimize=True); json.dump(d,open(OUT+NAMES[mod]+'.json','w')); 
    print('%-16s %3d gambar %dx%d sheet %s %4d KB, memori %.1f MB'%(NAMES[mod],d['jumlah'],d['w'],d['h'],im.size,os.path.getsize(OUT+'hero_move_%s.png'%NAMES[mod])//1024,im.size[0]*im.size[1]*4/1e6),{k:len(v['f']) for k,v in d['klip'].items()},'geser min',min(min(v['geser']) for v in d['klip'].values()))
if __name__=='__main__':
    for mod in (sys.argv[1:] or ORDER): satu(mod)
