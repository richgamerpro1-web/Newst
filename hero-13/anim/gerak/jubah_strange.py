"""Doctor Strange memanggil JUBAHNYA: ia berjalan menjauh sementara jubahnya melipat diri menjadi syal, berbalik, menatap, lalu berjalan maju
sambil menarik syal itu dari lehernya. Syalnya diayun lewat atas kepala, terbuka menjadi jubah yang berkibar, dan mata ketiganya terbuka."""
from aksi import *
import strange as m
from gerbang_strange import tgn,kibar
HJ=(98,226,128); HT=(196,255,190); EM=(252,205,72); ET=(255,240,190)
T=196; BALIK=62; MAJU=82; LEPAS=102; AYUN=107; LEMPAR=117; TIBA=MAJU+61; BUKA=153; PEJAM=179      # berbalik, mulai maju, syal lepas dari leher, jadi jubah, sampai, mata ketiga
NF_=24; DL=2.9; NB=15; NA=7                                                          # gambar per putaran langkah; ruas syal: panjang, jumlah titik kanan dan kiri
def lerp(a,b,u): return a+(b-a)*u
# ------------------------------------------------------------------ langkah: 62 gambar dari diam sampai diam, telapak yang menapak tidak bergeser
def langkah(st):
    v=m.g.dist/16; W0=m.walkP(0); TM=(st['lF'][0]-W0['lF'][0])*1.36/v; TS=(W0['lN'][0]-st['lN'][0])*1.5/v; NF=cyclen(m.MS); n1=int(round(TM*NF/16)); n2=int(round(TS*NF/16))
    P=[dict(st)]+[tanah(m,startstep(m,st,TM,(i+1)/(n1+1),k=1.36)) for i in range(n1)]+[m.walkP(i/NF_) for i in range(NF_)]+[m.walkP(0)]+[tanah(m,stopstep(m,st,TS,(i+1)/n2,k=1.5)) for i in range(n2)]
    k=['lF']*(n1+1)+['lN' if i<NF_//2 else 'lF' for i in range(NF_)]+['lN']*n2; x=[0]
    for i in range(len(P)-1): x.append(x[-1]+fcol(m,P[i],k[i])-fcol(m,P[i+1],k[i]))
    return P,x,n1
# ------------------------------------------------------------------ badan dengan syal, jubah, dan mata ketiga
LILIT=art("""
...ccbbbbbbccg..
..cbbbbbbbbbbcg.
.cbbbbccccbbbbcg
.cbbcccbbbcccbbg
.gcccbbbbbbbbccg
..gcbbbbbbbbccg.
....ggccccccg...""",47,40)
def gambar2(P,cp=None,kerah=1.0,lilit=0.0,polos=False,depan=(),atas=(),belakang=(),mata=0):
    """seperti strange.draw, dengan bagian jubah yang bisa dilepas: kerah, lilitan syal, dan pita kainnya"""
    f=Frame(m.h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']; hN,hF=m.hips(P); fr=P.get('fr',0)>.5
    if cp: f.part(m.cloth(cp,m.shade)); lay=f.n
    for q in belakang: f.part(q)
    A_,_,_=m.armF.draw((60.6+.5*tw,44.6+b),*P['aF'])
    if not fr: f.part(recolor(A_,m.FARM))
    x,y,k=P['lF']; L,_=leg_at(m.legF,hF,(m.CX+m.OXF+x,y),k); f.part(recolor(L,m.FARC)); x,y,k=P['lN']; L,_=leg_at(m.legN,hN,(m.CX+m.OXN+x,y),k); f.part(L)
    Lt,Rt,Mid=m.skirt(P); f.part(Mid); f.part(Rt); f.part(Lt)
    D=m.TORSO if not polos else {(x,y):({'b':'e','q':'d','p':'d','g':'e'}.get(c,c) if y<=43 else c) for (x,y),c in m.TORSO.items()}
    f.part(shift(D,0,b)); f.put({(x,y+b):c for (x,y),c in m.COLL.items() if y>=43-15*kerah}) if kerah>0 else None; seal(f)
    if lilit>0: f.part({(x,y+b):c for (x,y),c in LILIT.items() if abs(y-43)<=3*lilit+.2})
    for q in depan: f.part(q)
    H=dict(m.TURN if P['turn']>.5 else m.HEAD)
    if mata>0:
        for x in range(53,57): H[(x,34)]='a' if mata<2 else 's' if x in(54,55) else 'n'
        if mata>1:
            for x in range(53,57): H[(x,33)]='a'
            H[(52,34)]=H[(57,34)]='a'; H[(54,35)]=H[(55,35)]='j'
    f.put(shift(H,0,bh)); seal(f)
    for q in atas: f.part(q)
    if fr: f.part(A_)
    A_,_,_=m.armN.draw((48.6-.6*tw,44.6+b),*P['aN']); f.part(A_)
    if cp: specks(f,lay,4)
    return f.rgba()
def pita_kain(N_,w=2.0):
    """titik-titik syal -> kain berlebar 2w dengan lipatan"""
    p=[N_[0]]
    for q in N_[1:]:
        if math.hypot(q[0]-p[-1][0],q[1]-p[-1][1])>.8: p.append(q)
    if len(p)<3: return None
    L=[[],[],[]]
    for i,(x,y) in enumerate(p):
        a,b=p[max(0,i-1)],p[min(len(p)-1,i+1)]; d=math.hypot(b[0]-a[0],b[1]-a[1]) or 1; nx,ny=-(b[1]-a[1])/d,(b[0]-a[0])/d; k=w*(.75+.25*min(1,i/2))
        for j in (-1,0,1): L[j+1].append((x+nx*k*j,y+ny*k*j))
    return cloth(L,lambda u,v,x,y:'g' if u<.10 else 'c' if u<.30 else 'b' if u<.62 else 'c' if u<.72 else 'b',nu=14)
class Syal:
    """dua ujung syal sebagai rantai: titik yang belum keluar dari lilitan tertahan di leher, sisanya jatuh dan terayun"""
    def __init__(s): s.A=None; s.B=None; s.dulu=None
    def maju(s,lA,lB,nA,nB,tangan,angin,lepas=False,sub=8):
        """lA,lB leher kiri dan kanan (dunia); nA,nB panjang yang sudah keluar; tangan = letak genggaman atau None"""
        if s.A is None: s.A=[[*lA,*lA] for _ in range(NA)]; s.B=[[*lB,*lB] for _ in range(NB)]
        ini=[lA,lB,tangan or s.B[2][:2]]; dulu=s.dulu or ini; s.dulu=ini                    # leher dan tangan bergerak halus di antara dua gambar
        for z in range(1,sub+1):
            lA,lB,tg=[(lerp(a[0],c[0],z/sub),lerp(a[1],c[1],z/sub)) for a,c in zip(dulu,ini)]; tangan=tg if tangan else None
            for R,l,n,g in ((s.A,lA,nA,None),(s.B,lB,nB,tangan)):
                for j,q in enumerate(R):
                    if (j*DL>=n-.01 and not(lepas and R is s.B)) or n<=0: q[:]=[l[0],l[1],l[0],l[1]]; continue
                    vx,vy=(q[0]-q[2])*(1-.10/sub*2),(q[1]-q[3])*(1-.10/sub*2); wx,wy=angin(j); q[2],q[3]=q[0],q[1]; q[0]+=vx+wx/sub/sub; q[1]+=vy+(.46+wy)/sub/sub
                for _k in range(12):
                    if g: R[2][0],R[2][1]=g
                    for j in range(len(R)-1):
                        a,b=R[j],R[j+1]; d=math.hypot(b[0]-a[0],b[1]-a[1]) or 1e-6; L=DL
                        if d<=L: continue
                        e=(d-L)/d*.5; fa=(j*DL>=n-.01 and not(lepas and R is s.B)) or (g and j==2); fb=((j+1)*DL>=n-.01 and not(lepas and R is s.B)) or (g and j+1==2); ka,kb=(0,2) if fa and not fb else (2,0) if fb and not fa else (0,0) if fa and fb else (1,1)
                        a[0]+=(b[0]-a[0])*e*ka; a[1]+=(b[1]-a[1])*e*ka; b[0]-=(b[0]-a[0])*e*kb; b[1]-=(b[1]-a[1])*e*kb
        return [(q[0],q[1]) for q in s.A],[(q[0],q[1]) for q in s.B]
def jubah(S):
    st=S.st; K=S.K; PL,XL,n1=langkah(st); st1=pose(st,turn=1); PR,XR,_=langkah(st1); NL=len(PL); JAUH=XL[-1]; kk=S.k; assert JAUH==XR[-1]
    LIPAT=lambda t:ease((t-14)/24)                                    # jubah -> syal
    ha=alur([(74,0,None),(MAJU,1,ease),(LEMPAR+6,1,None),(LEMPAR+17,0,ease)])
    AF=alur([(74,20,None),(MAJU,34,ease),(MAJU+6,60,ease),(MAJU+14,92,cepat),(LEPAS,82,ease),(AYUN,112,ease),(LEMPAR-3,150,cepat),(LEMPAR+4,152,None),(LEMPAR+9,104,ease),(LEMPAR+15,50,ease)])
    BF=alur([(74,30,None),(MAJU,-62,ease),(MAJU+6,70,ease),(MAJU+14,102,cepat),(LEPAS,108,ease),(AYUN,136,ease),(LEMPAR-3,172,cepat),(LEMPAR+4,170,None),(LEMPAR+9,98,ease),(LEMPAR+15,54,ease)])
    KA=[(TIBA,None,None),(BUKA-3,pose(st,b=.8,bh=.8,turn=0,aN=(-16,6),aF=(16,22)),ease),(BUKA+4,pose(st,b=.4,bh=0,aN=(-20,2),aF=(20,20)),ease),(PEJAM,pose(st,b=.7,bh=.5,aN=(-16,4),aF=(16,20)),ease),(T-1,st,ease)]
    def Pt(t):
        """pose dalam ruang hadap kanan"""
        t=max(0,min(T-1,t)); i=int(t); u=t-i
        if t<NL: a,b=PL[i],PL[min(NL-1,i+1)]; P=mixpose(a,b,u) if u>0 else dict(a); P['turn']=1 if t>2 else 0
        elif t<MAJU:
            P=dict(st1); q=(t-NL)/(MAJU-NL); P['b']=st['b']+.8*math.sin(math.pi*min(1,q*2.2)); P['bh']=st['bh']+1.0*math.sin(math.pi*min(1,max(0,q*2.2-.15))); P['aN']=(-12+4*math.sin(q*5),2)
        elif t<TIBA+.001: j=min(len(PR)-1,i-MAJU); a,b=PR[j],PR[min(len(PR)-1,j+1)]; P=mixpose(a,b,u) if u>0 else dict(a); P['turn']=1
        else: P=track([(TIBA,PR[-1],None)]+KA[1:],t); P['turn']=1 if t<BUKA-7 else 0
        w=ha(t)
        if w>0: P['aF']=(lerp(P['aF'][0],AF(t),w),lerp(P['aF'][1],BF(t),w))
        P['fr']=1 if 76<=t<LEMPAR+8 else 0; return tanah(m,P)
    def X(t):
        i=max(0,min(T-1,int(round(t))))
        return -XL[i] if i<NL else -JAUH if i<MAJU else -JAUH+XR[min(len(XR)-1,i-MAJU)]
    def hadap(t): return {0:1,1:.72,2:-.6,3:-.86}.get(t,-1) if t<BALIK+3 else {BALIK+3:-.8,BALIK+4:-.55,BALIK+5:.62,BALIK+6:.85}.get(t,1)
    def dunia(p,t): h=hadap(t); return X(t)+m.CX+.1+(p[0]-m.CX-.1)*h,p[1]
    def lokal(p,t): h=hadap(t); h=(1 if h>0 else -1); return m.CX+.1+(p[0]-X(t)-m.CX-.1)*h,p[1]
    PJ_A=alur([(16,0,None),(40,15,ease),(MAJU+5,15,None),(LEPAS-5,0,lin)]); PJ_B=alur([(18,0,None),(42,17,ease),(MAJU+2,17,None),(LEPAS,42,lin)])
    sy=Syal(); fr=[]; mt=fx.Sparks(31,20,0,0,2.2,0,180,[ET,EM,(214,42,90)],(9,18),.05,LEMPAR+2,.92,1); mg=fx.Sparks(32,22,54.5,34,2.0,-90,170,[HT,HJ],(10,20),-.02,BUKA+1,.93,1)
    SUDUT=alur([(AYUN-2,-22,None),(AYUN+1,-8,ease),(AYUN+5,120,ease),(AYUN+8,215,lin),(AYUN+11,262,ease),(AYUN+18,280,ease)])      # arah syal dari tangan: turun, depan, atas, belakang
    def cambuk(t,h_):
        """syal diayun dari tangan; ujungnya selalu terlambat, jadi melengkung seperti cambuk"""
        x,y=h_; o=[(x,y)]
        for j in range(1,14): a=math.radians(SUDUT(t-j*.27)); x+=math.sin(a)*2.75; y+=math.cos(a)*2.75; o.append((x,y))
        return o
    TH=alur([(LEMPAR-2,120,None),(LEMPAR+5,108,ease),(LEMPAR+14,86,ease),(LEMPAR+22,90,ease),(TIBA,82,ease),(TIBA+10,42,ease),(BUKA+1,30,ease),(BUKA+7,58,cepat),(BUKA+20,24,ease),(PEJAM+2,6,ease),(T-7,-2,ease),(T-1,0,ease)])
    AY=alur([(LEMPAR,.4,None),(LEMPAR+10,1.15,ease),(TIBA,1.0,ease),(PEJAM,.5,ease),(T-4,0,ease)]); PJ=alur([(LEMPAR,1.2,None),(LEMPAR+12,1.55,ease),(TIBA,1.5,ease),(TIBA+16,1.15,ease),(PEJAM,1,ease)]); d0=K.diam(0)
    for t in range(T):
        P=Pt(t); h=hadap(t); kanan=1 if h>0 else -1; b=P['b']; un={}; ov={}; a_=dunia((51.6,45.5+b),t); c_=dunia((58.0,45.5+b),t); cp=None; kw={}
        if t<LEMPAR:                                                    # syal
            g=tgn(P,False) if t>=MAJU-2 else None; g=dunia((g[0]-.4,g[1]),t) if g else None
            if g and t<MAJU+3: u=ease((t-MAJU+3)/5); g=(lerp(sy.B[2][0],g[0],u),lerp(sy.B[2][1],g[1],u))
            tiup=.05*math.sin(t*.35)-.03
            A_,B_=sy.maju(a_,c_,PJ_A(t),PJ_B(t),g,lambda j:(tiup*(1.6 if j<3 else 1),.02*math.sin(t*.5+j)),lepas=t>=LEPAS)
            pA=pita_kain([lokal(p,t) for p in A_]) if PJ_A(t)>3 else None; pB=pita_kain([lokal(p,t) for p in B_]) if PJ_B(t)>3 else None; L_=[q for q in (pA,pB) if q]
            if t>=AYUN: hl=tgn(P,False); hl=(hl[0]-.4,hl[1]); u=ease((t-AYUN+1)/4); z=B_[2:]; z=[lokal(z[min(len(z)-1,j)],t) for j in range(14)]; L_=[pita_kain([(lerp(a[0],c[0],u),lerp(a[1],c[1],u)) for a,c in zip(z,cambuk(t,hl))])]; L_=[q for q in L_ if q]
            kw['belakang' if t>=AYUN+5 else 'atas' if LEPAS-4<=t else 'depan']=L_
        else:
            hl=tgn(P,False); z=cambuk(min(t,LEMPAR+4),hl); w=kibar(K,P,t,TH,AY(t),PJ(t)); cp=[]          # jubah: tiap tali mulai rapat di sepanjang syal, lalu bahu dan kainnya melebar
            for i,q in enumerate(w):
                r=[]
                for k,c in enumerate(q): f=k/8*13; j=min(12,int(f)); dx,dy=(z[j+1][0]-z[j][0])/2.75,(z[j+1][1]-z[j][1])/2.75; n=(i-4.5)*(.55+.35*ease((t-LEMPAR)/5)); a=(lerp(z[j][0],z[j+1][0],f-j)+dy*n,lerp(z[j][1],z[j+1][1],f-j)-dx*n); u=ease((t-LEMPAR+1.5-.30*k)/6.5); r.append((lerp(a[0],c[0],u),lerp(a[1],c[1],u)))
                cp.append(r)
            u=ease((t-(T-14))/12); cp=mixstr(cp,d0,u if t<T-1 else 1)
        u=LIPAT(t)
        if t<40 and u<.96:                                              # jubahnya naik dan melilit leher
            cp=K.diam(0) if t==0 else K.mulai(t*16/cyclen(m.MS),n1*16/cyclen(m.MS)) if t<=n1 else K.jalan((t-n1-1)/NF_*16)
            if u>0: cp=[[(lerp(lerp(s[0][0],55,u*.7)+(p[0]-s[0][0])*(1-u),p[0],0)+5*math.sin(math.pi*u)*k/8*math.sin(k*.8+t*.7),lerp(s[0][1],43,u*.7)+(p[1]-s[0][1])*(1-u)**1.2) for k,p in enumerate(s)] for s in cp]
        kerah=1-ease((t-15)/14) if t<60 else ease((t-LEMPAR-3)/9); lilit=ease((t-22)/12)*(1-ease((t-LEPAS+7)/6)) if t<LEPAS-3 else 0
        mata=0 if t<BUKA or t>=PEJAM+3 else 1 if t<BUKA+2 or t>=PEJAM else 2
        im=gambar2(P,cp,kerah=kerah,lilit=lilit,polos=30<t<LEMPAR+5,mata=mata,**kw)
        if abs(h)<1: im=pusing(im,m.CX+.1,h)
        elif h<0: im=balik(im,m.CX+.1)
        x0=X(t)
        if LEMPAR<=t<LEMPAR+22:                                         # kilau emas saat syalnya menjadi jubah
            for (x,y),c in mt.at(t).items(): un[(x+rnd(m.CX-8+X(LEMPAR+4)),y+34)]=c
        if mata:                                                        # mata ketiga: kilau hijau dan dua denyut
            y=34+rnd(P['bh']); q=t-BUKA
            if q<7: kilat(ov,54+x0,y,[1,2,3,4,3,2,1][q],HT); ov={k_:c for k_,c in ov.items() if not(q>3 and -2<=k_[0]-54-x0<=3 and abs(k_[1]-y)<=1)}
            for a in (2,12):
                z=(q-a)/13
                if 0<=z<1: fx.ring(un,54.5+x0,y,17+15*(1-(1-z)**2),17+15*(1-(1-z)**2),A(HT if a==2 else HJ,225*(1-z)),w=1)
            for z,c in mg.at(t).items(): un.setdefault((z[0]+x0,z[1]),c)
        fr.append(stage(im,un,ov,x0,0))
    S.add('jubah',fr,saat=dict(berbalik=BALIK,tarik=MAJU,jadi_jubah=LEMPAR,mata=BUKA)); return S
if __name__=='__main__':
    S=Aksi('strange'); jubah(S); np.savez_compressed(sys.argv[1],f=np.stack(S.seq['jubah']['frames'])) if len(sys.argv)>1 else None
