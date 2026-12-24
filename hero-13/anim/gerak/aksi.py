"""Jurus, gaya santai, dan adegan (30 gambar/detik): alat bersama. Tiap hero digambar di aksi_<hero>.py."""
from dasar import *
import fx
from fx import A
DEBU=[(206,214,226),(156,166,184),(112,120,140)]
PUTIH=(255,255,255)
class Aksi(Set):
    """kumpulan aksi satu hero; tiap aksi mulai dan berakhir persis di gambar pertama pose diamnya"""
    def __init__(s,mod):
        m=importlib.import_module(mod); super().__init__(m); s.mod=mod; s.st=ST[mod](m); s.NF=cyclen(m.MS); s.G=gambar(mod,m)
        s.K=Kain(m,mod,s.st) if mod in('thor','vision','strange') else None; s.k=FT/m.MS       # satuan rig per gambar
    def kain(s,Pt,T,dx=None,dy=None,angin=None,akhir=14,lantai=72):
        """jubah mengikuti pose Pt(t) dan perpindahan badan; t dalam gambar. -> f(t) = tali dalam koordinat badan"""
        K=s.K; dx=dx or (lambda t:0); dy=dy or (lambda t:0); X=lambda t:dx(max(0,min(T-1,t))); Y=lambda t:dy(max(0,min(T-1,t)))
        def anc(i,q): t=max(0,min(T-1,q/s.k)); a=K.anc(i,Pt(t)); return a[0]+X(t),a[1]+Y(t)
        def w(i,kk,q):
            t=q/s.k; a=-1.0*K.SP[i]['wf']*(kk/8)+2.2*math.sin(2*math.pi*q/K.LD-.35*kk-.2*i)*(kk/8)**1.3; b=.6*math.sin(2*math.pi*q/K.LD-.35*kk+1)*(kk/8)
            if angin: c=angin(i,kk,t); a+=c[0]; b+=c[1]
            return a,b
        ini=[[(x+X(0),y+Y(0)) for x,y in z] for z in K.diam(0)]
        D=dense(K.SP,anc,w,int(T*s.k)+2,init=ini,floor=lantai,mingap=K.mg)
        def at(t):
            c=[[(x-X(t),y-Y(t)) for x,y in z] for z in samp(D,t*s.k)]; u=ease((t-(T-1-akhir))/akhir) if t>T-1-akhir else 0
            return mixstr(c,K.diam(0),u) if u>0 else c
        return at
# ------------------------------------------------------------------ benda dan cahaya
def lebar(part): xs=[x for x,_ in part]; return min(xs),max(xs)
def putar(part,th,tepi,cx=None):
    """benda pipih berputar pada sumbu tegaknya: lebar tampaknya cos(th); hampir tegak lurus = garis tepi saja"""
    x0,x1=lebar(part); c=(x0+x1)/2 if cx is None else cx; k=math.cos(th); o={}; r=(x1-x0)/2
    if abs(k)*r<1.2:
        ys=sorted({y for _,y in part})
        for y in ys:
            for j in (0,1): o[(rnd(c)+j,y)]='a' if y in (ys[0],ys[-1]) else tepi
            if y not in (ys[0],ys[-1]): o[(rnd(c)-1,y)]='a'; o[(rnd(c)+2,y)]='a'
        return o
    for y in {y for _,y in part}:
        row={x:q for (x,yy),q in part.items() if yy==y}; lo,hi=min(row),max(row)
        a,b=sorted((c+(lo-c)*k,c+(hi-c)*k))
        for X in range(rnd(a),rnd(b)+1):
            x=rnd(c+(X-c)/k); x=max(lo,min(hi,x)); q=row.get(x) or row.get(x+1) or row.get(x-1)
            if q: o[(X,y)]=q
    return o
def rot(part,cx,cy,deg):
    """putar benda kecil sebesar kelipatan sudut apa pun, warna diambil dari pixel aslinya (tanpa campuran)"""
    a=math.radians(deg); c,s=math.cos(a),math.sin(a); xs=[x for x,_ in part]; ys=[y for _,y in part]; R=int(max(math.hypot(x-cx,y-cy) for x,y in part))+2; o={}
    for X in range(-R,R+1):
        for Y in range(-R,R+1):
            q=part.get((rnd(cx+X*c+Y*s),rnd(cy-X*s+Y*c)))
            if q: o[(X,Y)]=q
    return o                                   # relatif terhadap pusatnya
def kilat(o,x,y,r,c,inti=PUTIH):
    """bintang benturan empat ujung"""
    for i in range(-r,r+1):
        w=(r-abs(i))//3
        for j in range(-w,w+1): o[(rnd(x)+i,rnd(y)+j)]=A(inti if abs(i)<r*.55 and not j else c); o[(rnd(x)+j,rnd(y)+i)]=A(inti if abs(i)<r*.55 and not j else c)
    for i in range(1,max(2,r//2)): 
        for a,b in ((1,1),(1,-1),(-1,1),(-1,-1)): o.setdefault((rnd(x)+a*i,rnd(y)+b*i),A(c,200))
    return o
def lingkar(o,cx,cy,r,c,w=1,gap=None,lantai=73,rasio=1.0):
    """gelombang tegak yang terpotong lantai"""
    z={}; fx.ring(z,cx,cy,r,r*rasio,c,gap=gap,w=w); o.update({k:v for k,v in z.items() if k[1]<=lantai}); return o
AI=(255,244,206); AK=(255,196,84); AO=(240,112,48); AM=(120,60,52)          # api: inti, kuning, oranye, tepi
def ledakan(ov,un,q,x,y,k=1.0,lantai=72,seed=1,warna=(AM,AO,AK,AI),ombak=True):
    """bola api bergerigi yang mengembang lalu jadi asap"""
    if q<0 or q>=22: return
    R=fx.random.Random(seed); bub=[(R.uniform(-1,1),R.uniform(-1,.7),R.uniform(.45,1.0),R.uniform(0,2.2)) for _ in range(9)]
    for c,f,umur in zip(warna,(1.0,.86,.64,.38),(15,12,9,6)):
        for bx,by,br,bt in bub:
            z=q-bt*.7
            if z<0 or z>=umur: continue
            g=(1-(1-min(1,(z+1)/5))**2); r=9*k*f*br*g*(1 if z<umur*.45 else max(0,1-(z-umur*.45)/(umur*.55))**.8); X,Y=x+bx*8*k*g,y+by*7*k*g-z*.35
            if r>.6: d={}; fx.disc(d,X,Y,r,A(c,250 if f<1 else 225)); ov.update({p:v for p,v in d.items() if p[1]<=lantai})
    if ombak and q<12: u=q/12; lingkar(un,x,y,(8+26*k*(1-(1-u)**2)),A(AI,230*(1-u)),2 if q<4 else 1); fx.shock(un,x,72,(8+30*k*(1-(1-u)**2)),AK,220*(1-u))
def garis_laju(o,x,y0,y1,L,col,t,n=6,seed=1,arah=-1):
    """garis kecepatan di belakang badan"""
    R=fx.random.Random(seed*97+t//2)
    for i in range(n):
        y=y0+(y1-y0)*(i+R.random()*.8)/n; l=L*(.45+.55*R.random()); s=R.random()*7
        for j in range(int(l)): o[(rnd(x+arah*(s+j)),rnd(y))]=A(col,190*(1-j/l)**.8)
    return o
def pita(o,P,t,n,jalur,a=210,langkah=.25):
    """jejak ayunan: beberapa garis sejajar mengikuti lintasan P(t) selama n gambar terakhir, makin ke ekor makin pudar"""
    q=t-n; L=[]
    while q<=t+1e-6: L.append((q,P(q))); q+=langkah
    for (qa,(xa,ya)),(qb,(xb,yb)) in zip(L,L[1:]):
        d=math.hypot(xb-xa,yb-ya)
        if d<.35: continue
        nx,ny=-(yb-ya)/d,(xb-xa)/d; u=1-(t-qb)/n
        for off,c in jalur:
            if abs(off)>max(abs(j) for j,_ in jalur)*(.35+.65*u): continue
            z={}; fx.line(z,xa+nx*off,ya+ny*off,xb+nx*off,yb+ny*off,A(c,a*u**1.3)); o.update(z)
    return o
def pose(s,**k): return {**s,**k}
def lompat_y(t,t0,t1,h):
    """tinggi loncatan parabola: 0 di t0 dan t1, -h di tengah"""
    if t<=t0 or t>=t1: return 0.0
    u=(t-t0)/(t1-t0); return -h*4*u*(1-u)
def alur(keys):
    """nilai yang berubah menurut waktu: [(t,nilai,ease)]"""
    def f(t):
        if t<=keys[0][0]: return keys[0][1]
        for (a,x,_),(b,y,*e) in zip(keys,keys[1:]):
            if t<=b: u=(t-a)/(b-a); u=(e[0] if e and e[0] else ease)(u); return x+(y-x)*u
        return keys[-1][1]
    return f
lin=lambda u:u
cepat=lambda u:1-(1-u)**2.4          # mulai kencang lalu mengerem
berat=lambda u:u**2.2                # mulai pelan lalu makin kencang
def rakit(S,nama,K,T,gbr,efek=None,dx=None,dy=None,**k):
    """jalankan pose kunci K selama T gambar. gbr(P,t) -> badan; efek(t,P,un,ov,X,Y) menambah cahaya di belakang (un) dan di depan (ov)"""
    dx=dx or (lambda t:0); dy=dy or (lambda t:0); fr=[]
    for t in range(T):
        P=track(K,t); X,Y=dx(t),dy(t); P=tanah(S.m,P) if abs(Y)<.01 else P; un={}; ov={}; f=gbr(P,t)
        if efek: efek(t,P,un,ov,X,Y)
        fr.append(stage(f,un,ov,X,Y))
    S.add(nama,fr,**k); return S
def balik(im,cx=None):
    """cermin kiri-kanan terhadap sumbu cx (pusat badan)"""
    H2,W2=im.shape[:2]; o=np.zeros_like(im); xs=np.arange(W2); q=rnd(2*cx)-xs; ok=(q>=0)&(q<W2); o[:,xs[ok]]=im[:,q[ok]]; return o
def pusing(im,cx,k):
    """badan berputar pada sumbu tegak: k = 1 hadap kanan, -1 hadap kiri, di antaranya menyempit (hanya sekejap, 1 gambar)"""
    if k>=.98: return im
    if k<=-.98: return balik(im,cx)
    H2,W2=im.shape[:2]; o=np.zeros_like(im); kk=max(.5,abs(k))*(1 if k>0 else -1); xs=np.arange(W2); q=np.floor(cx+(xs-cx)/kk+.5).astype(int); ok=(q>=0)&(q<W2); o[:,xs[ok]]=im[:,q[ok]]; return o
def guling(im,cx,cy,deg):
    """badan jungkir balik: kelipatan 90 derajat persis per pixel, sudut di antaranya diambil dari pixel terdekat"""
    H2,W2=im.shape[:2]; a=math.radians(deg); c,s=math.cos(a),math.sin(a); Y,X=np.mgrid[0:H2,0:W2]; u=X-cx; v=Y-cy
    x=np.floor(cx+u*c+v*s+.5).astype(int); y=np.floor(cy-u*s+v*c+.5).astype(int); ok=(x>=0)&(x<W2)&(y>=0)&(y<H2); o=np.zeros_like(im); o[ok]=im[y[ok],x[ok]]; return o
# ------------------------------------------------------------------ lembar periksa
def kotak(fr,m=1):
    a=np.max(np.stack([f[...,3] for f in fr]),0); ys,xs=np.where(a>0); return int(xs.min())-m,int(ys.min())-m,int(xs.max())+1+m,int(ys.max())+1+m
def lihat(S,nama,idx=None,k=4,cols=8,out=None):
    from view import sheet
    fr=S.seq[nama]['frames']; idx=idx or range(len(fr)); sheet([fr[i] for i in idx],k=k,cols=cols,name=out or 'aksi_%s_%s.png'%(S.mod,nama),ground=BY+74,box=kotak([fr[i] for i in idx]))
    print(S.mod,nama,len(fr),'gambar; sel',kotak(fr,0),'nomor',list(idx))
