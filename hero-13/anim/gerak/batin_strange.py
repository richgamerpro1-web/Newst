"""Doctor Strange MEMEGANG KEPALA Spider-Man dan melihat isi hatinya. Dua sheet yang diputar bersamaan: "batin" milik Strange (badannya, jam
sihir, benang cahaya) dan "dipegang" milik Spider-Man (badannya, ditambah jari Strange yang menyentuh dahinya, karena Spider-Man digambar
paling depan). Kartu-kartu kenangan yang mengitari mereka digambar aplikasi (MindCards.kt) dari lembar cuplikan buatan kartu_batin.py.

Strange menghadap kanan di titik pijaknya, Spider-Man menghadapnya, JARAK px di depannya. Badan keduanya dari rig yang dipakai semua geraknya."""
from aksi import *
import strange as m, spider as sp
JARAK=24; KAKI,KAKI_SP=rnd(m.CX),rnd(sp.CX); CERMIN=KAKI+KAKI_SP+JARAK-1       # kolom x Strange = kolom CERMIN-x di gambar Spider-Man
HJ=(98,226,128); HT=(196,255,190); HG=(40,132,92); EM=(252,205,72); ET=(255,240,176); EG=(214,146,44); MR=(255,74,88)
SENTUH,BUKA=24,48                      # jarinya sampai di dahi; kartu pertama muncul
PUTAR,KALI=68,6                        # selama melihat, geraknya berulang tiap PUTAR tick
TUTUP=BUKA+PUTAR*KALI                  # semua kartu sudah terlihat
LEPAS,PUNDAK,UCAP=TUTUP+12,TUTUP+42,TUTUP+50      # tersentak melepaskan; tangan di pundaknya; mulai bicara
HABIS=TUTUP+176; TL=HABIS-TUTUP
CX_,CY_=KAKI+JARAK//2,45.0            # pusat jam sihir: di antara keduanya
MATA={(54,35):HT,(55,35):ET,(59,35):HT,(60,35):ET}
def kunci(a,b,mulai):
    """pose kunci keduanya; -> (Strange, Spider-Man). mulai = tick saat jarinya lepas dari dahi (LEPAS bila tidak diulang)"""
    g=dict(b=.4,bh=.4,turn=1,fr=1); p=pose(a,**g,aN=(-20,84),aF=(112,96)); L=mulai
    A=[(0,a,None),(8,pose(a,b=1.0,bh=.8,turn=1,aN=(-16,30),aF=(18,46)),ease),(18,pose(a,**g,aN=(-20,80),aF=(88,128)),ease),(SENTUH,p,cepat),(L-3,p,None),
       (L+3,pose(a,b=1.6,bh=-.4,turn=1,fr=1,aN=(-34,40),aF=(74,132)),cepat),(L+12,pose(a,b=1.0,bh=1.2,turn=1,fr=1,aN=(-24,50),aF=(44,86)),ease),(L+20,pose(a,b=.6,bh=.8,turn=1,fr=1,aN=(-18,40),aF=(46,84)),ease),
       (L+30,pose(a,b=.4,bh=.8,turn=1,fr=1,aN=(-14,14),aF=(80,86)),ease),(L+126,pose(a,b=.4,bh=.6,turn=1,fr=1,aN=(-14,14),aF=(80,86)),ease),(L+142,pose(a,b=.4,bh=.2,turn=1,aN=(-12,8),aF=(24,40)),ease),(L+154,a,ease),(L+400,a,None)]
    t=pose(b,b=4,bh=7,hx=2,ln=1.5,aN=(2,10),aF=(8,14))
    B=[(0,b,None),(9,pose(b,b=.7,bh=1.0,hx=.3,aN=(-9,6),aF=(12,14)),ease),(17,pose(b,b=.2,bh=-.4,aN=(-14,-2),aF=(16,26)),ease),(SENTUH,pose(b,b=.2,bh=-.6,hx=-.6,ln=-.6,aN=(-34,-14),aF=(26,56)),cepat),(28,pose(b,b=.6,bh=.4,hx=-.4,ln=-.3,aN=(-30,-6),aF=(24,50)),ease),(38,t,ease),(L-3,t,None),(L+3,pose(t,b=5.4,bh=9.2,hx=2.2),cepat),(L+14,pose(t,b=4.6,bh=8,hx=2),ease),
       (L+26,pose(t,b=4,bh=7),ease),(L+34,pose(t,b=3,bh=5),ease),(L+48,pose(b,b=1.0,bh=1.0,hx=.2,ln=.2,aN=(-6,10),aF=(8,20)),ease),(L+128,pose(b,b=.8,bh=.8,aN=(-8,12),aF=(10,26)),ease),(L+144,pose(b,b=.5,bh=.7,aN=(-7,6),aF=(6,18)),ease),(L+162,b,ease),(L+400,b,None)]
    return A,B
def getar(t,k=1.0):
    """gemetar halus yang berulang tepat tiap PUTAR tick"""
    d=2*math.pi*t/PUTAR; return k*(.5*math.sin(d*7)+.35*math.sin(d*11+1)+.25*math.sin(d*4+2))
def lihat_(t,L): return min(1,max(0,(t-SENTUH-8)/14),max(0,(L-4-t)/6))
def gerak(L):
    """-> (pose Strange, pose Spider-Man) pada tick t; L = saat jarinya lepas"""
    A,B=kunci(Aksi_.st,Aksi_sp.st,L)
    def f(t):
        p,q=track(A,t),track(B,t); k=lihat_(t,L); g=getar(t,k); n=.35*math.sin(t*.13) if t>L+20 else 0
        p['bh']=p['bh']+.9*g; p['b']=p['b']+.35*g; x,y=p['aN']; p['aN']=(x+5*g+4*n,y+9*getar(t+9,k)+6*n); x,y=p['aF']; p['aF']=(x+1.6*g+1.5*n,y-1.6*g+2*n)
        w=min(1,max(0,(t-L-8)/8),max(0,(L+158-t)/10)); s=lambda c,f=.31:w*math.sin(t*f+c)      # napasnya masih berat sesudah semuanya terlihat
        q['bh']=q['bh']+1.0*getar(t+5,k)+.8*s(0); q['b']=q['b']+.5*getar(t+5,k)+.5*s(-.8); x,y=q['aN']; q['aN']=(x+6*getar(t+21,k)+7*s(.6),y+8*getar(t+30,k)+10*s(.2)); x,y=q['aF']; q['aF']=(x+6*getar(t+13,k)-7*s(.9),y+8*getar(t+40,k)-10*s(.4)); return p,q
    return f
def lengan(P):
    """lengan Strange yang terulur, persis seperti di dalam gambar badannya"""
    f=Frame(m.h); A_,_,ujung_=m.armF.draw((60.6+.5*P['tw'],44.6+rnd(P['b'])),*P['aF']); f.part(A_); return f.rgba()
def tangan(P): _,w=m.armF.joints((60.6+.5*P['tw'],44.6+rnd(P['b'])),*P['aF']); a=math.radians(P['aF'][1]); return w[0]+math.sin(a)*2.5,w[1]+math.cos(a)*2.5
def jam(o,t,a):
    """jam sihir hijau di sekeliling keduanya: dua belas garis, dua jarum, dan lingkar luar yang terputus"""
    if a<=0: return
    d=2*math.pi*t/PUTAR; r=36
    for j in range(12):
        th=math.radians(j*30)+d/12; L=5 if j%3==0 else 3
        for q in range(L): o[(rnd(CX_+math.cos(th)*(r-q)),rnd(CY_+math.sin(th)*(r-q)))]=A(HT if q==0 else HJ,(225 if j%3==0 else 170)*a)
    fx.ring(o,CX_,CY_,r+2,r+2,A(HJ,125*a),gap=lambda q:(q*2+720*t/PUTAR)%90<24)
    for n,p,L in ((28,1,14),(21,0,9)):
        th=-math.pi/2+d*(3 if p else 1)
        for q in range(n-L,n): o.setdefault((rnd(CX_+math.cos(th)*q),rnd(CY_+math.sin(th)*q)),A(HJ,150*a))
def benang(o,t,a,hx,hy):
    """kenangan yang ditarik keluar dari kepalanya: titik-titik cahaya naik menuju kartu di atasnya"""
    if a<=0: return
    for j in range(22):
        u=((t*(2 if j%2 else 1)/PUTAR*3+j*.381966)%1.0); s=(-1 if j%2 else 1)*(3+(j*7)%13); x=hx+s*u**.7+1.6*math.sin(u*9+j); y=hy-9-21*u; c=(HT,HJ,EM)[j%3]; o[(rnd(x),rnd(y))]=A(c,230*a*math.sin(math.pi*min(1,u*1.05))**.6); o.setdefault((rnd(x),rnd(y)+1),A(c,95*a*math.sin(math.pi*min(1,u))))
def susun():
    """-> daftar (gambar Strange, gambar Spider-Man) untuk seluruh adegan"""
    global Aksi_,Aksi_sp
    Aksi_,Aksi_sp=Aksi('strange'),Aksi('spider'); st=Aksi_.st; P2=BUKA+2*PUTAR+20; T2=BUKA+PUTAR+TL
    def angin(L):
        def w(i,k,t):
            q=(k/8)**1.4; a=lihat_(t,L); d=2*math.pi*t/PUTAR; sent=math.exp(-((t-L-2)/3.0)**2); s=1 if i>=5 else -1; return ((6*math.sin(d*5-.6*k-.4*i)*a+s*(9*a+30*sent))*q,(-(4+6*math.sin(d*3+i*.7-.5*k))*a-16*sent)*q)
        return w
    Fl,Fk=gerak(9999),gerak(BUKA+PUTAR+LEPAS-TUTUP); Kl=Aksi_.kain(lambda t:Fl(t)[0],P2,angin=angin(9999),akhir=1); Ka=Aksi_.kain(lambda t:Fk(t)[0],T2,angin=angin(BUKA+PUTAR+LEPAS-TUTUP),akhir=30); Kt=Aksi_.kain(lambda t:Fk(t)[0],T2,akhir=30)
    Kk=lambda t:mixstr(Ka(t),Kt(t),ease((t-(BUKA+PUTAR+LEPAS-TUTUP)-10)/46))      # sesudah tersentak jubahnya turun dan tenang lagi
    sp1=fx.Sparks(5,26,KAKI+JARAK-5,39,2.6,-90,180,[ET,HT,EM],(8,18),.04,SENTUH,.93,1,73); L=BUKA+PUTAR+LEPAS-TUTUP; sp2=fx.Sparks(9,34,KAKI+JARAK-4,40,3.4,-90,180,[HT,HJ,EM],(9,20),.05,L,.93,1,73); deb=fx.Puffs([(L+3,KAKI-6,72,-1.4,.3,2.2,12),(L+3,KAKI+8,72,.8,.3,2.0,11)],DEBU)
    def satu(t,F,cape,L):
        p,q=F(t); p,q=tanah(m,p),tanah(sp,q); k=lihat_(t,L); un={}; ov={}; f=Aksi_.G(p,0,cape); f=f if isinstance(f,np.ndarray) else f.rgba(); hx,hy=tangan(p); f=f.copy()
        if k>.5:                          # matanya menyala selama melihat
            for (x,y),c in MATA.items(): Y=y+rnd(p['bh']); f[Y,x+0]=(*c,255)
        g=sp.draw(q).rgba(); lg=lengan(p); depan=np.zeros_like(g); ys,xs=np.where(lg[...,3]>0)
        if SENTUH-2<=t<=L+2 or t>=L+22:   # jarinya di depan kepala atau pundak Spider-Man
            for y,x in zip(ys,xs):
                X=CERMIN-x
                if 0<=X<W and g[y,X,3]: depan[y,X]=lg[y,x]
        g=g.copy(); g[depan[...,3]>0]=depan[depan[...,3]>0]; kx=KAKI+JARAK-(rnd(q['hx']+q['ln'])+1); ky=37+rnd(q['bh'])
        jam(un,t,k*(.92+.08*math.sin(2*math.pi*t/PUTAR*4))); benang(un,t,k,kx,ky)
        if SENTUH<=t<SENTUH+16: u=(t-SENTUH)/16; r=3+34*(1-(1-u)**2); lingkar(un,hx,hy,r,A(HT,235*(1-u)),2 if u<.3 else 1); lingkar(un,hx,hy,r*.62,A(EM,210*(1-u)),1,lambda d:(d+t*11)%60<20)
        if L<=t<L+14: u=(t-L)/14; r=4+38*(1-(1-u)**2); lingkar(un,hx,hy,r,A(HT,235*(1-u)),2 if u<.3 else 1); lingkar(un,hx,hy,r*.6,A(MR,190*(1-u)),1,lambda d:(d+t*13)%70<26)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for s in (sp1,sp2):
            for z,c in s.at(t).items(): un.setdefault(z,c)
        dp={}                             # cahaya di titik sentuh, di depan kepala
        if SENTUH<=t<SENTUH+5: kilat(dp,hx,hy,[4,7,6,4,2][t-SENTUH],HT)
        elif L<=t<L+4: kilat(dp,hx,hy,[8,6,4,2][t-L],HT)
        elif k>0:
            v=.5+.5*math.sin(2*math.pi*t/PUTAR*6)
            for a_,b_,z in ((0,-3,200),(3,-2,150),(-3,-2,150),(4,1,120),(-1,-4,120+90*v),(1,-4,210-90*v),(5,-1,110*v)): dp[(rnd(hx+a_),rnd(hy+b_))]=A(HT if (a_+b_)%2 else ET,z*k)
        return stage(f,un,ov),stage(g,None,{(CERMIN-x,y):c for (x,y),c in dp.items()})
    awal=[satu(t,Fl,Kl(t),9999) for t in range(BUKA+PUTAR)]
    ulang_=[satu(BUKA+t,Fl,mixstr(Kl(BUKA+t+PUTAR),Kl(BUKA+t),t/PUTAR),9999) for t in range(PUTAR)]
    akhir=[satu(BUKA+PUTAR+t,Fk,Kk(BUKA+PUTAR+t),L) for t in range(TL)]
    return awal+ulang_*(KALI-1)+akhir
_S=None
def _semua():
    global _S
    if _S is None: _S=susun()
    return _S
def batin(S): S.add('batin',[a for a,_ in _semua()],saat=dict(sentuh=SENTUH,ucap=UCAP)); return S
def dipegang(S): S.add('dipegang',[b for _,b in _semua()],saat={}); return S
def gabung(a,b):
    """keduanya dalam satu gambar, seperti yang terlihat di aplikasi"""
    o=a.copy(); z=np.zeros_like(b); xs=np.arange(b.shape[1]); q=2*BX+CERMIN-xs; ok=(q>=0)&(q<b.shape[1]); z[:,xs[ok]]=b[:,q[ok]]; return paste(o,z,0,0)
if __name__=='__main__':
    F=_semua(); np.savez_compressed(sys.argv[1],f=np.stack([gabung(a,b) for a,b in F[:BUKA+2*PUTAR]+F[TUTUP:]])); print('tick',len(F),dict(SENTUH=SENTUH,BUKA=BUKA,TUTUP=TUTUP,LEPAS=LEPAS,PUNDAK=PUNDAK,UCAP=UCAP,HABIS=HABIS),'kotak',kotak([a for a,_ in F],0),kotak([b for _,b in F],0),'unik',len({a.tobytes() for a,_ in F}),len({b.tobytes() for _,b in F}))
