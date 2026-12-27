"""Black Widow: dua tiang laser mengurungnya. Ia melompati yang rendah, meliuk di bawah yang tinggi, menyelam di antara dua sinar, menyetrum tiang depan, lalu melumpuhkan tiang belakang dengan lemparan tanpa menoleh."""
from kisah import *
from aksi_widow import *
from aksi_widow import m
T=222; L1,L2,L3,SETRUM,LEDAK1,LEMPAR,KENA,TANGKAP,PULANG,UCAP=(26,38),(50,64),(76,94),108,118,132,141,158,164,190
XA,XB=-16,124                                             # tiang belakang dan depan
MR=(255,48,64); ML=(255,150,150); MI=(255,236,232)
KN=(68,48); PJ=22                                         # badan yang berguling: pusat putarnya
def badan(P,lepas=False):
    """gambar_widow; lepas = tongkat tangan dekatnya sedang terbang"""
    f=Frame(m.h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']; ln=P.get('ln',0); hN,hF=m.hips(P)
    A_,_,wf=m.armF.draw((59.4+.5*tw+ln*.85,50+b),*P['aF']); f.part(rod((wf[0]+1.2,wf[1]+1.4),P['rF'],7.0,'hjdjdj',2.0)); f.part(A_)
    x,y,k=P['lF']; L,_=leg_at(m.legF,hF,(m.CX+m.OXF+x,y),k); f.part(recolor(L,m.DK)); x,y,k=P['lN']; L,_=leg_at(m.legN,hN,(m.CX+m.OXN+x,y),k); f.part(L)
    sw=lambda y:(P['hx']-1.0)*((y-33)/13)**1.3; lift=rnd(-.9*P['hv']); hd=rnd(ln); f.put(shift(shear(merge(m.SIDE,m.BODY),46,57,ln),0,b)); seal(f)
    hh=swayrows(m.HAIR,sw,'f'); top={k:c for k,c in hh.items() if k[1]<40}; low={k:c for k,c in hh.items() if k[1]>=40}; f.put(shift(low,hd,bh+lift))
    if lift>0: f.put(shift({k:c for k,c in low.items() if k[1]==40},hd,bh))
    f.put(shift(top,hd,bh)); g=max(-1,min(1,rnd(.45*(P['hx']-.6)))); f.put(shift(m.FRONT,hd,bh)) if g>0 else None; f.put(shift(m.FRONT,hd+g,bh+(1 if P['hv']>.7 else 0))); f.put(shift(m.HEAD,hd,bh))
    A_,_,wn=m.armN.draw((49.6-.6*tw+ln*.85,49+b),*P['aN'])
    if not lepas: f.part(rod((wn[0]+.2,wn[1]+1.4),P['rN'],7.0,'hjdjdj',2.0))
    f.part(A_); return f.rgba()
def tiang(o,x,k,lampu,arah,rusak=0,t=0,a=255):
    """tiang baja 52 px yang naik dari lantai; lampu = [(y, terang 0..1)]"""
    h=rnd(52*k)
    for j in range(h):
        y=72-j; e=j>=h-2 or j<3
        for i in range(-3 if j<4 else -2,(4 if j<4 else 3)): c=GT if abs(i)==(3 if j<4 else 2) or j in(0,h-1) else B3 if i==-1 and not e else B1 if i<1 else B0; o[(x+i,y)]=A(c if not(rusak and (j*7+i*3)%11<rusak*3 and j>h*.45) else GT,a)
    for y,g in lampu:
        if y>72-h+2:
            for i in range(-1,3):
                for q in (-1,0,1): o[(x+arah*(1+i),rnd(y)+q)]=A(GT if i==-1 or abs(q)>1 else (ML if g>.5 else MR if g>.05 else (96,34,44)),a)
            if g>.5: kilat(o,x+arah*3,y,int(1+3*g)+t%2,ML)
    return o
def laser(ov,un,y0,y1,k,t,x0=XA+4,x1=XB-4):
    """sinar dari tiang ke tiang; k 0..1 = kuatnya, k<0 = garis peringatan putus-putus"""
    n=x1-x0
    for i in range(n+1):
        x=x0+i; y=y0+(y1-y0)*i/n
        if k<0:
            if (i+t*2)%7<3: un[(x,rnd(y))]=A(MR,130)
            continue
        w=1.6*k+.35*math.sin(i*.4-t*2.1)
        for j in range(-3,4):
            q=(x,rnd(y)+j); d=abs(j)
            if d<=w*.45: ov[q]=A(MI,255*min(1,k*1.5))
            elif d<=w: ov.setdefault(q,A(ML,240*k))
            elif d<=w+1.3: un.setdefault(q,A(MR,150*k))
def kisah(S):
    st=S.st; g=pose(st,lN=(-6.4,71,'flat'),lF=(6.0,71,'flat'),ln=0); gumpal=pose(st,b=2.0,bh=5.0,ln=2.6,aN=(40,96),aF=(36,92),rN=60,rF=60,hx=-1.6,hv=-.6,lN=(2.0,62,'down'),lF=(5.6,61,'down')); lurus=pose(st,b=0,bh=-1.0,ln=0,aN=(-168,-178),aF=(168,176),rN=178,rF=176,hx=-2.6,hv=-1,lN=(-1.6,72.4,'down'),lF=(2.0,72.0,'down'))
    K=[(0,pose(st,ln=0),None),(6,pose(g,b=1.0,bh=.4,ln=.2,hx=1.4),ease),(14,pose(g,b=3.6,bh=4.0,ln=1.0,aN=(-44,-20),aF=(36,60),rN=-60,rF=80,hx=-.6),ease),(L1[0]-7,pose(g,b=6.6,bh=7.8,ln=1.6,aN=(-60,-40),aF=(50,60),rN=-70,rF=70,hx=.8,hv=.6),ease),(L1[0]-3,pose(g,b=.2,bh=-.8,ln=.4,aN=(-140,-160),aF=(136,156),rN=190,rF=170,hx=1.6,hv=-1,lN=(-4,68,'down'),lF=(4,66,'down')),cepat),
       (L1[0]+1,gumpal,ease),(L1[1]-4,gumpal,ease),(L1[1],pose(g,b=.4,bh=0,aN=(-110,-130),aF=(106,126),rN=-130,rF=130,hx=2.6,hv=-1,lN=(-4.6,68,'down'),lF=(5,66,'down')),ease),(L1[1]+3,pose(g,b=7.4,bh=8.8,ln=1.6,aN=(-50,-20),aF=(44,40),rN=-60,rF=60,hx=-1.4,hv=1.0),cepat),
       (L2[0]-4,pose(g,b=8.6,bh=9.4,ln=-1.0,aN=(-70,-60),aF=(50,70),rN=-80,rF=80,hx=.6,lN=(-10,71,'up1'),lF=(10,71,'flat')),ease),(L2[0],pose(g,b=12.4,bh=17.4,ln=-3.4,aN=(-78,-86),aF=(66,84),rN=-90,rF=90,hx=2.8,hv=.8,lN=(-14.6,71,'up1'),lF=(15.6,71,'heel')),cepat),(L2[1]-2,pose(g,b=12.6,bh=17.6,ln=-3.6,aN=(-80,-88),aF=(68,86),rN=-90,rF=90,hx=1.6,hv=.6,lN=(-14.6,71,'up1'),lF=(15.6,71,'heel')),ease),
       (L3[0]-5,pose(g,b=6.4,bh=7.4,ln=2.4,aN=(-70,-60),aF=(60,50),rN=-80,rF=60,hx=-.6,hv=.4,lN=(-9,71,'up1'),lF=(8,71,'flat')),ease),(L3[0]+1,lurus,cepat),(L3[1]-4,lurus,ease),(L3[1]+1,gumpal,ease),(L3[1]+6,pose(g,b=9.0,bh=10.4,ln=2.0,aN=(-60,-40),aF=(50,60),rN=-70,rF=60,hx=-1.8,hv=.8,lN=(-9.0,71,'up1'),lF=(8.0,71,'flat')),cepat),
       (SETRUM-4,pose(g,b=5.0,bh=5.6,ln=1.0,aN=(-110,-130),aF=(-20,30),rN=-150,rF=-60,hx=1.4),ease),(SETRUM,pose(g,b=2.6,bh=2.6,ln=3.6,aN=(82,96),aF=(86,100),rN=100,rF=108,hx=-2.4,lN=(-11.0,71,'up1'),lF=(9.0,71,'flat')),berat),(LEDAK1-2,pose(g,b=3.0,bh=3.0,ln=3.4,aN=(80,94),aF=(84,98),rN=98,rF=106,hx=-.6,lN=(-11.0,71,'up1'),lF=(9.0,71,'flat')),ease),(LEDAK1+3,pose(g,b=3.6,bh=4.0,ln=-1.6,aN=(-20,20),aF=(40,60),rN=-30,rF=60,hx=2.6,hv=-.6),cepat),
       (LEMPAR-5,pose(g,b=2.4,bh=2.4,ln=.8,aN=(34,96),aF=(30,50),rN=130,rF=50,hx=.4),ease),(LEMPAR,pose(g,b=2.4,bh=2.6,ln=.6,aN=(-96,-90),aF=(26,40),rN=-90,rF=46,hx=-1.4),berat),(LEMPAR+6,pose(g,b=2.0,bh=1.8,ln=.4,aN=(-90,-76),aF=(24,34),rN=-80,rF=44,hx=.4),ease),(TANGKAP-7,pose(g,b=1.6,bh=1.2,ln=.2,aN=(-70,-90),aF=(24,34),rN=-90,rF=44),ease),(TANGKAP,pose(g,b=1.6,bh=1.2,ln=.2,aN=(-88,-100),aF=(24,34),rN=-100,rF=44),ease),(TANGKAP+2,pose(g,b=2.0,bh=1.8,ln=.8,aN=(-76,-80),aF=(26,36),rN=-80,rF=46,hx=.8),cepat),
       (PULANG,pose(g,b=6.6,bh=7.6,ln=-.6,aN=(-40,-20),aF=(36,30),rN=-50,rF=46,hx=.6),ease),(PULANG+4,pose(lurus,b=-.4),cepat),(PULANG+9,gumpal,ease),(PULANG+14,gumpal,ease),(PULANG+18,pose(g,b=.4,bh=0,aN=(-100,-120),aF=(96,116),rN=-110,rF=110,hx=2.4,hv=-1,lN=(-3.6,68,'down'),lF=(4,66,'down')),ease),(PULANG+22,pose(g,b=7.0,bh=8.4,ln=1.0,aN=(-46,-16),aF=(40,40),rN=-54,rF=54,hx=-1.6,hv=1.2),cepat),
       (UCAP+4,pose(st,b=1.4,bh=1.6,ln=0,aN=(-40,-22),aF=(28,28),hx=-2.6,hv=.8),ease),(UCAP+9,pose(st,b=.6,bh=-.6,ln=-.4,aN=(-44,-26),aF=(28,28),hx=3.6,hv=-1.2),cepat),(UCAP+15,pose(st,b=1.0,bh=1.2,ln=0,aN=(-38,-22),aF=(27,27),hx=-2.4,hv=.8),ease),(UCAP+21,pose(st,b=.8,bh=.8,ln=0,hx=1.0),ease),(T-1,pose(st,ln=0),ease)]
    dx=alur([(0,0,None),(L1[0]-6,0,None),(L1[1]+1,8,lin),(L2[0]-3,8,None),(L2[0]+3,16,cepat),(L2[1]-2,24,ease),(L3[0]-4,24,None),(L3[1]+2,42,lin),(L3[1]+6,43,ease),(SETRUM-3,43,None),(SETRUM,47,cepat),(LEDAK1,47,None),(LEDAK1+5,41,cepat),(PULANG+1,41,None),(PULANG+20,0,lin),(T-1,0,None)])
    dy=lambda t:lompat_y(t,L1[0]-5,L1[1]+1,27)+lompat_y(t,L3[0]-4,L3[1]+2,13)+lompat_y(t,PULANG+1,PULANG+20,30)
    def sudut(t):
        if L1[0]-3<=t<L1[1]: return 360*(lambda u:u*.7+ease(u)*.3)((t-L1[0]+3)/(L1[1]-L1[0]+3))
        if L3[0]-3<=t<L3[1]+3: return 88*ease((t-L3[0]+3)/5) if t<L3[1]-5 else 88+272*ease((t-L3[1]+5)/8)
        if PULANG+3<=t<PULANG+18: return -360*(lambda u:u*.7+ease(u)*.3)((t-PULANG-3)/15)
        return 0
    putar_=lambda t:math.cos(2*math.pi*(t-L3[0]-3)/11) if L3[0]+3<=t<L3[0]+14 else 1          # menyelam sambil berpilin
    CXb,CYb=55.6,50.0
    Pt=lambda t:track(K,t)
    def tangan_(q): P=Pt(q); x,y=tg(P,True); return x+dx(q),y+dy(q)
    lt=lambda t:LEMPAR<=t<TANGKAP
    pA=(XA+4,34); a0=tangan_(LEMPAR); a1=tangan_(TANGKAP)
    def tongkat(t):      # lempar lurus ke belakang, mental tinggi, jatuh lagi ke tangannya
        if t<KENA: u=(t-LEMPAR)/(KENA-LEMPAR); return a0[0]+(pA[0]-a0[0])*u,a0[1]+(pA[1]-a0[1])*u-5*math.sin(math.pi*u),-90-u*1080
        u=(t-KENA)/(TANGKAP-KENA); return pA[0]+(a1[0]-pA[0])*u,pA[1]+(a1[1]-pA[1])*u-30*4*u*(1-u)*.9,-90-1080-u*1070
    deb=fx.Puffs([(L1[0]-5,46,72,-1.4,.3,2.0,12),(L1[1]+2,58,72,-1.2,.3,2.0,12),(L1[1]+2,72,72,1.2,.3,2.0,12)]+[(L2[0]+i,76+i*2,72,1.0,.25,1.7,12) for i in range(0,8,2)]+[(L3[0]-4,74,72,-1.6,.3,2.2,13),(L3[1]+4,92,72,-1.4,.3,2.2,13),(L3[1]+4,106,72,1.0,.3,2.2,13),(PULANG+1,102,72,1.2,.3,2.0,12),(PULANG+20,46,72,-1.2,.3,1.9,11),(PULANG+20,64,72,1.2,.3,1.9,11)],DEBU)
    asap=fx.Puffs([(LEDAK1+2+i*3,XB+(-1)**i*2,36,.1*(-1)**i,.7,2.0,16) for i in range(9)]+[(KENA+2+i*3,XA+(-1)**i*2,36,.1*(-1)**i,.7,2.0,16) for i in range(9)],[(206,206,214),(150,150,162),(98,98,112)])
    rong=Serpih(rongsok(LEDAK1,XB,34,3,8,1.0,umur=(22,32))+rongsok(KENA+2,XA,34,9,8,1.0,umur=(22,32)))
    sp=[fx.Sparks(30,18,XB-6,54,3.4,-160,70,[PUTIH,LS,LB],(6,13),.14,SETRUM,.94,1,73),fx.Sparks(31,20,XB,34,3.6,-90,150,[JT,AK,LS],(8,16),.16,LEDAK1,.94,1,73),fx.Sparks(32,20,XA,34,3.6,-60,120,[JT,AK,LS],(8,16),.16,KENA,.94,1,73),fx.Sparks(33,8,a1[0],a1[1],2.0,-120,80,[PUTIH,LS],(5,9),.12,TANGKAP,.94,1)]
    # (saat, y kiri, y kanan): sinar tiap babak. Yang ketiga dua sinar, dan ia lewat di antaranya
    SN=[(L1,[(63,63)]),(L2,[(38,38),(43,43)]),(L3,[(24,24),(61,61)])]
    def efek(t,P,un,ov,X,Y):
        ka=min(1,max(0,(t-1)/9)); ka=ka if t<200 else 1-ease((t-200)/14); lamp=[]
        for (t0,t1),ys in SN:
            if t0-9<=t<t1+3 and t<LEDAK1: lamp+=[(a,1 if t0<=t<t1 else .4) for a,_ in ys]
        incar=LEDAK1+5<=t<KENA; lA=lamp+([(34,.4 if t<KENA-6 else 1)] if incar else [])
        if ka>0: tiang(un,XB,ka,lamp or [(34,0)],-1,0 if t<LEDAK1 else 1,t); tiang(un,XA,ka,lA or [(34,0)],1,0 if t<KENA else 1,t)
        for (t0,t1),ys in SN:
            for a,b in ys:
                if t0-9<=t<t0: laser(ov,un,a,b,-1,t)
                elif t0<=t<t1: k=min(1,(t-t0+1)/2,(t1-t)/3); laser(un if (t0==L3[0] and a<40) or t0==L2[0] else ov,un,a,b,k,t)
        if SETRUM<=t<LEDAK1:                     # tongkatnya menempel di tiang depan
            x,y=XB-3,52; setrum(ov,x,y,9+t%4,t,4); fx.disc(ov,x,y,2+t%2,A(PUTIH)); q=t-SETRUM
            for j in range(3): fx.drawbolt(ov,fx.bolt(XB-1+j,70,XB-1+j-1,24,t*3+j,2.6),A(LS if j else PUTIH,235)) if q>=2 else None
            for i in range(0,60,1):              # sisa lasernya berkedip lalu mati
                if t%3==0 and q<6: un[(XB-6-i*2,34+(-1)**i)]=A(MR,150*(1-i/60))
        if SETRUM<=t<SETRUM+4: kilat(ov,XB-4,52,[12,9,6,3][t-SETRUM],LS)
        if SETRUM-3<=t<=SETRUM+1: pita(un,lambda q:(lambda Q:(uj(Q,True)[0]+dx(q),uj(Q,True)[1]))(Pt(q)),t,3.5,[(-3,LD),(-1,LB),(0,PUTIH),(1,LS),(3,LB)],240)
        ledakan(ov,un,t-LEDAK1,XB,34,.80,73,4,ombak=False); ledakan(ov,un,t-KENA-2,XA,34,.80,73,8,ombak=False)
        if incar:                                # tiang belakang membidik punggungnya
            hx,hy=52+X,48; u=min(1,(t-LEDAK1-5)/6); [un.__setitem__((rnd(XA+4+(hx-XA-4)*i/90),rnd(34+(hy-34)*i/90)),A(MR,150)) for i in range(int(90*u)) if (i+t)%5<3]
            if t>KENA-7: fx.disc(ov,XA+5,34,1+.4*(t-KENA+7),A(ML))
        if lt(t):
            x,y,a=tongkat(t); pita(un,lambda q:tongkat(max(LEMPAR,q))[:2],t,4,[(-2,LD),(-1,LB),(0,PUTIH),(1,LS)],220); q=rod((x-math.sin(math.radians(a))*4.5,y-math.cos(math.radians(a))*4.5),a,9.0,'hjdjdj',0); [ov.__setitem__(p,(*m.h.P[c],255)) for p,c in q.items()]; setrum(ov,x,y,5,t,1)
        if KENA<=t<KENA+4: kilat(ov,pA[0]-2,pA[1],[11,9,6,3][t-KENA],LS); setrum(ov,pA[0]-3,pA[1],14,t,4)
        if TANGKAP<=t<TANGKAP+3: kilat(ov,a1[0],a1[1],[5,4,2][t-TANGKAP],PUTIH)
        if L3[0]-2<=t<L3[1]-4: garis_laju(un,34+X,40+Y,56+Y,22,LB,t,6,5)
        if L2[0]<=t<L2[1]:                       # ujung rambutnya nyaris tersentuh
            if t%4<2: ov[(50+rnd(X)-6,42)]=A(ML); ov[(50+rnd(X)-8,41)]=A(MR,180)
        for i in range(2):                       # percik kecil di ujung tongkatnya selama ia siaga
            if 6<=t<L3[1] and t%3==0 and not(lt(t) and i==0) and sudut(t)==0: x,y=uj(P,i==0); setrum(ov,x+X,y+Y,3.5,t,1,i*7)
        for s,o in ((deb,un),(asap,un),(rong,ov)):
            for q,c in s.at(t).items(): o.setdefault(q,c)
        for s in sp:
            for q,c in s.at(t).items(): ov.setdefault(q,c)
    fr=[]
    for t in range(T):
        P=Pt(t); X,Y=dx(t),dy(t); P=tanah(m,P) if abs(Y)<.01 else P; P=hidup(P,t,min(1,t/8,max(0,(T-9-t)/9)),18,.6) if abs(Y)<.01 else P; im=badan(P,lt(t)); d=sudut(t); k=putar_(t); k=k if abs(k)>.4 else .4*(1 if k>=0 else -1); un={}; ov={}; efek(t,P,un,ov,X,Y); b=abs(d)%360>.6 or k!=1
        fr.append(panggung(besar_(im,CXb,CYb,d,k) if b else im,un,ov,X,Y,40 if b else 0,40 if b else 0))
    S.add('kisah',fr,saat=dict(ucap=UCAP,setrum=SETRUM,ledak1=LEDAK1,kena=KENA,tangkap=TANGKAP))
    pudar_tepi(S)
if __name__=='__main__': S=Aksi('widow'); kisah(S); periksa(S)
