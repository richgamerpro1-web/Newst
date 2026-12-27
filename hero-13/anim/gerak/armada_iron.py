"""Armada zirah Iron Man untuk adegan jentikannya: badannya sama persis dengan dia (zirah_iron.py), hanya catnya yang berbeda-beda.

Mereka datang sebagai komet kecil dari kejauhan, membesar sambil berbelok, lalu melayang di sekelilingnya. Saat ia mengangkat tangan mereka ikut
mengangkat tangan, dan sesudah jentikannya mereka melesat pergi.
"""
from aksi import fx,A,math,rnd,ease,lingkar
import numpy as np
from functools import lru_cache
import zirah_iron as z
API=[A((255,250,222)),A((255,190,84)),A((240,98,62),225)]; EKOR=[(255,248,214),(255,196,96),(250,128,72),(226,88,112),(150,84,150)]; CB=(120,206,255); CP=(236,250,255)
# cat: (tangga warna utama, tangga warna kedua), dari gelap ke terang; None = catnya sendiri
CAT=dict(asli=None,
    biru=([(12,16,34),(24,38,78),(38,66,128),(72,112,184),(142,182,232)],[(52,58,70),(98,108,124),(146,158,174),(196,206,218),(236,242,248)]),
    hitam=([(10,11,16),(26,28,36),(46,50,62),(82,88,104),(142,150,168)],[(74,48,16),(130,88,30),(186,138,52),(230,190,96),(255,232,168)]),
    perak=([(38,42,54),(84,92,108),(134,144,162),(186,196,210),(236,242,248)],[(64,10,22),(116,20,36),(172,34,50),(214,70,78),(250,160,150)]),
    hijau=([(8,26,24),(18,58,50),(32,96,78),(64,144,112),(140,206,170)],[(74,48,16),(130,88,30),(186,138,52),(230,190,96),(255,232,168)]),
    merah=([(40,6,18),(92,14,34),(146,26,52),(198,52,78),(246,140,150)],[(52,58,70),(98,108,124),(146,158,174),(196,206,218),(236,242,248)]),
    tembaga=([(38,16,10),(84,38,20),(138,68,32),(192,108,54),(240,172,110)],[(28,32,42),(52,60,74),(86,96,112),(134,146,162),(196,206,218)]))
def cat(f,nama):
    """warna tiap piksel diganti menurut terangnya; mata dan reaktornya tetap"""
    o=f.copy()
    if CAT[nama] is None: return o
    P,Q=CAT[nama]
    for y,x in zip(*np.where(f[...,3]>0)):
        r,g,b=(int(v) for v in f[y,x,:3]); l=(r*3+g*6+b)/10
        if b>=r-12 and l>120: continue      # reaktor dan mata
        emas=g>r*.56 and r>118; T=Q if emas else P; q=(l-92)/110 if emas else (l-24)/112; k=max(0,min(3.999,q*4)); i=int(k+.5); o[y,x,:3]=T[min(4,i)]
    return o
LEPAS=((-30,-18),(26,18)); ANGKAT=((-30,-18),(58,172))      # lengan saat melayang, dan saat ikut mengangkat tangannya
def epx(f):
    """diperbesar dua kali tanpa warna baru: tepi miringnya tetap halus saat diputar"""
    p=np.pad(f,((1,1),(1,1),(0,0)),'edge'); C=p[1:-1,1:-1]; U_,D,L,R=p[:-2,1:-1],p[2:,1:-1],p[1:-1,:-2],p[1:-1,2:]; s=lambda a,b:(a==b).all(-1); o=f.repeat(2,0).repeat(2,1); beda=~s(U_,D)&~s(L,R)
    for (a,b),(j,i) in (((U_,L),(0,0)),((U_,R),(0,1)),((D,L),(1,0)),((D,R),(1,1))): k=beda&s(a,b); o[j::2,i::2][k]=a[k]
    return o
@lru_cache(None)
def dasar(nama,angkat):
    u=angkat/4; ka=tuple(a+(b-a)*u for a,b in zip(LEPAS[1],ANGKAT[1])); f,p,q=z.boneka(LEPAS[0],ka,kaki_=(3,-3),asal=(40,20)); f=cat(f,nama); f[...,:3]=np.minimum(255,(f[...,:3].astype(int)+4)//8*8)*(f[...,3:]>0); return epx(epx(f)),(p[0]-60,p[1]-38),(q[0]-60,q[1]-38)
PUSAT=(60,38)      # tengah badan di kanvas boneka itu; solnya 20 px di bawahnya
@lru_cache(None)
def zirah(nama,angkat,sudut,skala):
    """{(x,y): warna} terhadap tengah badannya; sudut dalam derajat, searah jarum jam"""
    f,_,_=dasar(nama,angkat); a=math.radians(sudut); c,s=math.cos(a),math.sin(a); k=skala/100; R=int(31*k)+2; n=4; g=np.arange(-R,R+1); q=(np.arange(n)+.5)/n-.5
    X=(g[:,None]+q).ravel(); XX,YY=np.meshgrid(X,X); u=(XX*c+YY*s)/k+PUSAT[0]+.5; v=(-XX*s+YY*c)/k+PUSAT[1]+.5; i=np.clip((u*4).astype(int),0,f.shape[1]-1); j=np.clip((v*4).astype(int),0,f.shape[0]-1); S=f[j,i].reshape(len(g),n,len(g),n,4).transpose(0,2,1,3,4).reshape(len(g),len(g),n*n,4); o={}
    for y in range(len(g)):
        for x in range(len(g)):
            m=S[y,x]; isi=m[m[:,3]>0]
            if len(isi)*2<n*n: continue
            w,h=np.unique(isi[:,:3],axis=0,return_counts=True); o[(x-R,y-R)]=tuple(int(t) for t in w[h.argmax()])
    return o
def titik(p,x,y,sudut,k):
    a=math.radians(sudut); c,s=math.cos(a),math.sin(a); return x+(p[0]*c-p[1]*s)*k,y+(p[0]*s+p[1]*c)*k
def gambar(o,nama,x,y,sudut=0,k=1.0,angkat=0,api=1.0,t=0,nyala=0.0,telapak=0.0,kabut=0.0,lantai=73):
    """satu zirah: semburan kaki dan tangannya di belakang badan, reaktornya bercahaya"""
    sudut=int(round(sudut/4)*4); sk=max(12,int(round(k*20)*5)); k=sk/100; _,ki,ka=dasar(nama,angkat); a=math.radians(sudut); kilap=1+.18*math.sin(t*2.1)+.08*math.sin(t*3.7+1)
    def jet(p,L,w,ang): X,Y=titik(p,x,y,sudut,k); fx.jet(o,X,Y,max(1.5,L*k*api*kilap),t,API,max(.5,w*k),ang-sudut,lantai)
    jet((-3.8,19.5),8.5,1.8,0); jet((5.4,18.5),8.5,1.8,0); jet(ki,3.4,.7,-10)
    if angkat<2: jet(ka,3.4,.7,10)
    for (i,j),c in zirah(nama,angkat,sudut,sk).items():
        if rnd(y)+j<=lantai: o[(rnd(x)+i,rnd(y)+j)]=A(tuple(int(v*(1-kabut)+w*kabut) for v,w in zip(c,(170,190,214))))
    X,Y=titik((1,-2),x,y,sudut,k)
    if nyala>0:      # reaktor dan matanya berdenyut saat bicara
        fx.disc(o,X,Y,1.2+1.3*nyala*k,A(CP)); 
        for i in range(-2,3): o[(rnd(X)+(i if abs(i)<2 else i*(1 if nyala<.6 else 2)),rnd(Y))]=A(CB if abs(i)==2 else CP)
        ex,ey=titik((1.6,-10),x,y,sudut,k)
        if k>.8:
            for i in (-3,-2,1,2): o[(rnd(ex)+i,rnd(ey))]=A(CP)
    if telapak>0 and angkat>=3: X,Y=titik(ka,x,y,sudut,k); fx.disc(o,X,Y,(1+1.6*telapak)*k,A(CB)); fx.disc(o,X,Y,(.4+1.1*telapak)*k,A(CP))
    return o

# ------------------------------------------------------------------ barisannya: x dari Iron Man, tengah badan di atas lantai, besar, cat
PUTAR=24      # satu ayunan melayang; bagian bicaranya berulang tiap PUTAR tick
BARIS=[dict(p=(-26,-100),k=.4,cat='hijau',t0=0,dari=(-82,-92),lewat=(-50,-110)),dict(p=(27,-101),k=.4,cat='perak',t0=3,dari=(82,-94),lewat=(54,-111)),dict(p=(-51,-98),k=.45,cat='tembaga',t0=5,dari=(-20,-104),lewat=(-64,-107)),dict(p=(52,-97),k=.45,cat='asli',t0=7,dari=(26,-104),lewat=(68,-107)),
       dict(p=(-74,-82),k=1.0,cat='perak',t0=6,dari=(-30,-101),lewat=(-92,-102)),dict(p=(73,-82),k=1.0,cat='hijau',t0=9,dari=(34,-101),lewat=(91,-102)),
       dict(p=(-66,-36),k=1.0,cat='asli',t0=11,dari=(-83,-98),lewat=(-50,-34)),dict(p=(65,-37),k=1.0,cat='biru',t0=14,dari=(82,-99),lewat=(48,-36)),
       dict(p=(36,-28),k=1.0,cat='hitam',t0=18,dari=(60,-101),lewat=(16,-58)),dict(p=(0,-83),k=1.0,cat='merah',t0=18,dari=(4,-101),lewat=(3,-56),dekat=1.8)]
KETUA=len(BARIS)-1; SAMPING=(-36,-28)      # pemimpinnya berbicara dari atas, lalu turun ke sampingnya saat ia mengangkat tangan
LAMA=27; DATANG=18+33+3
def tekuk(a,b,c,u): v=1-u; return v*v*a[0]+2*v*u*b[0]+u*u*c[0],v*v*a[1]+2*v*u*b[1]+u*u*c[1]
class Armada:
    """T = saat-saat adegannya: datang, setia (bicara), tangan, jepit, jentik, kilat"""
    def __init__(s,CX,L0,T): s.CX,s.L0,s.T=CX,L0,T
    def letak(s,i,t):
        """(x, y, besar, seberapa jauh kedatangannya 0..1, seberapa jauh kepergiannya 0..1)"""
        r,T=BARIS[i],s.T; lama=LAMA+(6 if 'dekat' in r else 0); u=(t-T['datang']-r['t0'])/lama; p=r['p']; v=0
        if u<1:
            if u<0: return None
            e=1-(1-u)**1.7; x,y=tekuk(r['dari'],r['lewat'],p,e)
            if 'dekat' in r: k=.1+(r['dekat']-.1)*ease(min(1,u/.62)) if u<.62 else r['dekat']+(r['k']-r['dekat'])*ease((u-.62)/.38)      # yang ini terbang tepat ke arah penonton dulu
            else: k=r['k']*(.1+.9*ease(min(1,u*1.05)))
            return x,y,k,u,0
        x,y=p; q=t-T['datang']-r['t0']-lama; g=0 if 'dekat' in r else max(0,1-q/14); x+=-2.6*math.sin(q*.42)*g*g*(1 if r['lewat'][0]>p[0] else -1); y+=2.4*math.sin(q*.46)*g*g      # berhentinya kelewat sedikit lalu kembali
        if i==KETUA and t>T['tangan']-8: v=ease(min(1,(t-T['tangan']+8)/17)); x,y=tekuk(p,(-44,-74),SAMPING,v)
        b=2*math.pi*(((t-T['setia'])%PUTAR)/PUTAR+i*.37); x+=.8*math.cos(b)*r['k']; y+=1.7*math.sin(b)*r['k']; w=(t-T['kilat']-3-(i*5%7)*.7)/13
        if w>0:
            if w>=1: return None
            x0=x; e=w**1.9; x,y=x+(math.copysign(1,x) if x else 1)*(8+10*r['k'])*e*(1 if abs(x)<70 else .35),y+(-106-y)*e; return x,y,r['k']*(1-.9*w**1.4),1,w
        return x,y,r['k'],1,0
    def gambar(s,t,un,ov):
        T=s.T
        for i,r in enumerate(BARIS):
            q=s.letak(i,t)
            if q is None: continue
            x,y,k,u,w=q; o=ov if 'dekat' in r and u<1 and k>1.02 else un; lama=LAMA+(6 if 'dekat' in r else 0); p0=s.letak(i,t-1) or q; vx,vy=x-p0[0],y-p0[1]; X,Y=s.CX+x,s.L0+y
            if u<1 or w>0:      # ekor komet: jingga di kepalanya, merah muda di ujungnya, menipis begitu ia mengerem
                n=22; kuat=min(1,(1-u)*1.9) if u<1 else min(1,w*2.6); P=[s.letak(i,t-j*.42) for j in range(n)]; tebal=1.7 if r['k']>.6 else 1.0
                for j in range(n-1,0,-1):
                    if P[j] is None or P[j-1] is None or kuat<=0: continue
                    a=j/n; x0,y0,x1,y1=s.CX+P[j][0],s.L0+P[j][1],s.CX+P[j-1][0],s.L0+P[j-1][1]; m=max(1,int(math.hypot(x1-x0,y1-y0)*1.5))
                    for q_ in range(m): e=q_/m; z_={}; fx.disc(z_,x0+(x1-x0)*e,y0+(y1-y0)*e,max(.55,tebal*(1-a)*(.7+k)),A(EKOR[min(4,1+int(a*4))],240*(1-a)**.6*kuat)); un.update({p:c for p,c in z_.items() if p[1]<=72 and c[3]>8})
            if k<.24: fx.disc(o,X,Y,2.0,A(EKOR[2])); fx.disc(o,X,Y,1.3,A(EKOR[1])); o[(rnd(X),rnd(Y))]=A(CP); continue
            miring=max(-34,min(34,vx*7)) if (u<1 or w>0) and 'dekat' not in r else max(-12,min(12,vx*5)) if u<1 or w>0 or i==KETUA else 0
            tt=(t-T['setia'])%PUTAR; naik=max(0,min(4,int((t-T['tangan']-2-i%4)/1.6))) if t>=T['tangan']+2 else 0
            bicara=(.5+.5*math.sin(2*math.pi*(t-T['ucap2'])*3/PUTAR-1.2)) if T['ucap2']-2<=t<T['tangan'] else 0; sentak=1 if T['jentik']<=t<T['jentik']+4 else 0
            gambar(o,r['cat'],X,Y,miring,k,naik,(1.9 if w>0 else .6 if k>1.25 else 1.0+.5*(u<1)),tt,max(bicara,sentak),0 if naik<4 else 1.0 if sentak else .25+.35*min(1,max(0,(t-T['tangan']-10)/22))*(1+.3*math.sin(tt*2*math.pi*4/PUTAR)),.22 if r['k']<.6 else 0,72)
