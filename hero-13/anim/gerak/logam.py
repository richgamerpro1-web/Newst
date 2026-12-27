"""Cincin logam sebagai benda tiga dimensi: pita bertebal dengan bibir tembaga, sisi dalam gelap, dan aksara yang menyala di sisi luarnya."""
from aksi import *
arah=lambda v:np.asarray(v,float)/max(1e-9,float(np.linalg.norm(v)))
# ------------------------------------------------------------------ cincin logam: pita bertebal dengan ukiran yang menyala
# emas yang sama dengan ../sinema/gelang.py
LOGAM=((66,24,22),(132,54,26),(206,108,34),(248,176,66),(255,226,146),(255,252,232)); UKIR=((236,150,38),(255,212,72),(255,246,170))
AKSARA=np.array([[[int(c=='#') for c in r] for r in g.split()] for g in ('##. .## #..','.## #.# .#.','#.# ### .#.','.#. ##. .##','### ..# ##.','#.. ### .#.','.## .#. ##.')])
def permukaan(c,n,R,putar,h=None,tb=None):
    """-> titik (x,y,z), terang 0..1, dan apakah titik itu ukiran; hanya sisi yang menghadap penonton. z ke arah penonton, y ke bawah"""
    # cincin kecil dibuat tipis supaya lubangnya terbaca
    n=arah(n); z_=max(0,min(1,(R-5)/5)); h=h or max(.55,R*(.135+.07*z_)); tb=tb or max(.30,R*(.055+.04*z_)); b=np.array([0.,-1.,0.]) if abs(n[1])<.9 else np.array([1.,0.,0.]); e1=arah(np.cross(b,n)); e2=np.cross(n,e1); k=max(30,int(13*(R+tb))); th=np.arange(k)/k*2*math.pi; o=np.cos(th)[:,None]*e1+np.sin(th)[:,None]*e2
    L=arah((-.45,-.75,.48)); v=np.linspace(-h,h,max(3,int(h*4)+1)); w=np.abs(v)/h; H=[]; pt=(th/(2*math.pi)+putar)%1; kol=np.floor(pt*max(8,round(2*math.pi*R/4))*4).astype(int); kil=np.exp(-(((pt*2*math.pi+2.0)%(2*math.pi)-math.pi)/.20)**2)
    for sg in (1,-1):
        N=sg*o; tampak=N[:,2]>.02
        if not tampak.any(): continue
        P=np.asarray(c,float)+(R+sg*tb)*o[:,None,:]+v[None,:,None]*n; cah=np.clip(N@L,0,1)[:,None]
        if sg>0:
            br=np.clip(((v/h/.66+1)*1.5).astype(int),0,2); uk=(w[None,:]<.66)&(kol[:,None]%4<3)&(AKSARA[(kol//4*5+3)%7][np.arange(k)[:,None],br[None,:],np.minimum(kol%4,2)[:,None]]>0)&(R>5.5); te=.18+.30*cah+.34*kil[:,None]+np.where(w>.66,.40,0)
        else: uk=np.zeros((k,len(v)),bool); te=.04+.20*cah+np.where(w>.72,.24,0)+.10*(v[None,:]/h>0)
        te=np.broadcast_to(te,(k,len(v))); H.append((P[tampak].reshape(-1,3),te[tampak].ravel(),uk[tampak].ravel()))
    sg=1 if n[2]>=0 else -1; q=np.linspace(-tb,tb,max(2,int(tb*4)+1)); P=np.asarray(c,float)+(R+q)[None,:,None]*o[:,None,:]+sg*h*n; te=np.broadcast_to(.56+.22*(o@L)[:,None]+.3*kil[:,None],(k,len(q))); H.append((P.reshape(-1,3),te.ravel(),np.zeros(te.size,bool)))
    return [np.concatenate(z) for z in zip(*H)]
def logam(un,ov,L):
    """semua cincin logam sekaligus, saling menutupi menurut kedalamannya. L: dict(c,n,R,putar,panas 0..1,a,sela = z yang memisahkan depan dan belakang badan)"""
    for depan,lap in ((0,un),(1,ov)):
        Z={}
        for r in L:
            if r['R']<1.1: continue
            P,te,uk=permukaan(r['c'],r['n'],r['R'],r.get('putar',0),r.get('h')); d=P[:,2]>r.get('sela',-99); s=d if depan else ~d; X=np.floor(P[:,0]+.5).astype(int); Y=np.floor(P[:,1]+.5).astype(int); p=r.get('panas',1.)
            for x,y,z,e,u in zip(X[s],Y[s],P[s,2],te[s],uk[s]):
                q=Z.get((x,y))
                if q is None or z>q[0]: Z[(x,y)]=(z,(UKIR[min(2,int(e*2.6))] if u and p>.35 else LOGAM[max(0,min(5,int((e+.10*p)*6)))]),r.get('a',1.),p)
        tepi={}
        for (x,y),(z,c,a,p) in Z.items():
            for i in range(-3,4):
                for j in range(-3,4):
                    q=(x+i,y+j); e=abs(i)+abs(j)
                    if q in Z or e>4 or q[1]>73: continue
                    v=(3,0) if e==1 else (2,p) if e==2 else (1,p) if i*i+j*j<=5 else (0,p); tepi[q]=max(tepi.get(q,(-1,0)),v)
        for q,(e,p) in tepi.items():
            if e==3: lap[q]=A((58,12,20),235)
            elif p>.15: lap.setdefault(q,A(((250,92,30),(255,122,36),(255,150,48))[e],(26,58,104)[e]*p))
        for q,(z,c,a,p) in Z.items(): 
            if q[1]<=73: lap[q]=A(c,255*a)
def elips(o,x,y,r,k,rot,panas=1.0,a=1.0,bagian=0,putar=0.0,h=None):
    """satu cincin yang di layar tampak sebagai elips selebar r, pipihnya k, diputar rot derajat. bagian: 0 utuh, 1 separuh dekat, -1 separuh jauh"""
    q=math.radians(rot); k=max(.12,min(1,k)); s=math.sqrt(1-k*k); r_=dict(c=(x,y,0.),n=(-math.sin(q)*s,math.cos(q)*s,k),R=r,putar=putar,panas=panas,a=a,h=h,sela=0 if bagian else -99); z={}; logam({} if bagian>=0 else z,z if bagian>=0 else {},[r_]); o.update({p:c for p,c in z.items() if c[3]>200 or p not in o}); return o
