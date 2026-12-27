"""Spider-Man: firasat bahaya datang terlambat, lempeng beton menimpanya. Ia tertindih, hampir menyerah, lalu mengangkatnya sedikit demi sedikit dan melemparnya."""
from kisah import *
from aksi_spider import *
from aksi_spider import m
from aksi_hulk import retak
T=226; TIMPA,UCAP,A1,A2,A3,TEGAK,LEMPAR,PECAH_=21,50,64,92,114,134,150,163
LW,LH=76,25
def lempeng():
    """potongan lantai beton: sisi atasnya terang, mukanya kasar dan retak, ujung-ujungnya patah miring dengan besi tulangan yang bengkok"""
    R=fx.random.Random(12); o={}; W2,H2=LW//2,LH//2; isi=set(); kiri=[(-H2,-W2+9),(-6,-W2+3),(-1,-W2+6),(3,-W2),(8,-W2+8),(H2,-W2+15)]; kanan=[(-H2,W2-4),(-7,W2-9),(-2,W2-3),(4,W2-12),(9,W2-9),(H2,W2-18)]
    def tepi(L,y):
        for (y0,x0),(y1,x1) in zip(L,L[1:]):
            if y0<=y<=y1: return x0+(x1-x0)*(y-y0)/(y1-y0)
    for y in range(-H2,H2+1):
        for x in range(rnd(tepi(kiri,y)),rnd(tepi(kanan,y))+1):
            if y>H2-2 and ((x*7+y*3)%11<4 or x%23<5): continue             # sisi bawahnya rompal
            isi.add((x,y))
    for (x,y) in isi: o[(x,y)]=BT[4] if y<-H2+5 else BT[3] if y==-H2+5 else BT[2] if y<H2-3 else BT[1]
    for x,y in sorted(isi):
        r=R.random()
        if y<-H2+5: o[(x,y)]=BT[3] if r<.10 else o[(x,y)]
        elif y>-H2+5: o[(x,y)]=BT[1] if r<.07 else BT[3] if r<.15 else o[(x,y)]
    for x in (-24,-4,16):                                       # sambungan cetakan dan lubang bautnya
        for y in range(-H2+6,H2-3):
            if (x,y) in isi and y%7: o[(x,y)]=BT[1]
        for a,b in ((5,-1),(5,4)):
            for i in (0,1): o[(x+a+i,b)]=BT[0]; o[(x+a+i,b+1)]=BT[1]
    for x0,arah,pj in ((-15,1,LH),(9,-1,15),(25,-1,18),(-29,1,11)):
        x,y=x0,-H2
        while (rnd(x),rnd(y)) in isi and y<-H2+pj:
            o[(rnd(x),rnd(y))]=BT[0]
            if (rnd(x)+1,rnd(y)) in isi and y>-H2+5: o[(rnd(x)+1,rnd(y))]=BT[3]
            x+=arah*R.uniform(-.5,1.5); y+=1
    for q in list(isi):
        if any((q[0]+a,q[1]+b) not in isi for a,b in ((1,0),(-1,0),(0,1),(0,-1))): o[q]=BT[0]
    for y,s,L,k in ((-4,-1,9,.10),(4,-1,7,-.12),(-5,1,10,.12),(1,1,7,-.10),(8,1,8,.16)):         # besi tulangan
        x=rnd(tepi(kiri if s<0 else kanan,y))
        for i in range(1,L): o[(x+s*i,y+rnd(k*i*i*.5))]=(176,112,80) if i%3 else (104,64,56)
    return o
BETON=lempeng()
def kisah(S):
    st=S.st; tekuk=pose(JK,b=12.0,bh=14.0,ln=3.0,aN=(-122,-172),aF=(120,172),lN=(-11.4,71,'up2'),lF=(8.6,71,'flat'),hx=.4); tegak=pose(st,b=-1,bh=-1.0,ln=0,aN=(-164,-180),aF=(162,180),lN=(-6.2,71,'flat'),lF=(6.2,71,'flat'),hx=0)
    n=lambda u,**k:{**mixpose(tekuk,tegak,u),**k}
    K=[(0,st,None),(4,pose(st,b=1.0,bh=.4,hx=1.0),ease),(9,pose(JK,b=4.0,bh=3.6,ln=.4,aN=(-30,10),aF=(34,50),hx=-1.0),cepat),(15,pose(JK,b=4.4,bh=3.0,ln=-.6,aN=(-60,-30),aF=(56,70),hx=-1.4,lN=(-8,71,'flat')),ease),(19,n(.72,bh=1.6),cepat),(TIMPA,n(.60),lin),(TIMPA+4,n(-.08,b=13.0,bh=15.6),cepat),(TIMPA+8,n(.06),ease),
       (38,n(.04,hx=1.4),ease),(44,n(-.06,hx=1.8,b=12.8,bh=15.6),ease),(UCAP,n(-.08,hx=1.8,b=13.0,bh=15.8),ease),(58,n(-.02,hx=.2),ease),(A1,n(-.04,b=12.6),ease),(74,n(.26,hx=-.4),ease),(78,n(.27,hx=-.2),ease),(83,n(.05,hx=1.0),berat),(A2-2,n(.02,hx=1.2),ease),
       (106,n(.52,hx=-.6),ease),(A3-3,n(.47,hx=-.2),ease),(127,n(.90,hx=-.8),ease),(TEGAK,n(1,bh=-1.8,hx=-1.0),ease),(142,n(.98,bh=-1.6,hx=-.8),ease),(LEMPAR-3,n(.66,ln=-1.8,hx=-.6),ease),
       (LEMPAR,pose(st,b=2.6,bh=2.8,ln=3.8,aN=(112,96),aF=(120,102),lN=(-11.0,70,'up2'),lF=(9.0,71,'flat')),cepat),(LEMPAR+5,pose(st,b=4.4,bh=5.4,ln=4.0,aN=(58,40),aF=(66,46),lN=(-11.0,71,'up1'),lF=(9.0,71,'flat')),ease),(PECAH_+3,pose(st,b=5.0,bh=6.2,ln=2.8,aN=(8,34),aF=(20,44),lN=(-8.4,71,'flat'),lF=(8.0,71,'flat')),ease),
       (174,pose(st,b=5.6,bh=7.6,ln=2.6,aN=(14,30),aF=(26,34),lN=(-7.6,71,'flat'),lF=(7.6,71,'flat'),hx=1.0),ease),(194,pose(st,b=5.4,bh=7.4,ln=2.4,aN=(14,30),aF=(26,34),lN=(-7.6,71,'flat'),lF=(7.6,71,'flat'),hx=1.0),ease),
       (204,pose(st,b=.4,bh=-.6,ln=-.8,aN=(-16,4),aF=(18,26),hx=-1.0),ease),(212,pose(st,b=1.0,bh=1.2,ln=0,aN=(-14,4),aF=(14,22),hx=.4),ease),(T-1,st,ease)]
    kuat=alur([(TIMPA,1.0,None),(TIMPA+6,.5,ease),(A1-4,.35,ease),(A1+6,1.0,ease),(84,.5,ease),(A2+6,1.0,ease),(A3,1.0,None),(TEGAK,.8,ease),(LEMPAR,0,ease)])       # seberapa kuat ia gemetar
    def Pt(t):
        P=dict(track(K,t))
        if TIMPA<=t<LEMPAR: a,b=getar(t,kuat(t),3); P['b']+=b*.6; P['bh']+=b*.8; P['ln']+=a*.45; P['hx']+=a*.3
        if 168<=t<200: w=min(1,(t-168)/5,(200-t)/5); s=math.sin(2*math.pi*(t-168)/13); P['b']+=1.0*s*w; P['bh']+=1.5*s*w; P['ln']-=.5*s*w                 # terengah-engah
        return P
    P_=[Pt(t) for t in range(T)]
    def telapak(P): a,b=ujung(P,'aN'),ujung(P,'aF'); return a,b
    def alas(t):       # sisi bawah beton bertumpu di telapaknya, atau di punggungnya saat ia tertindih
        P=P_[max(TIMPA,min(LEMPAR-1,int(t)))]; a,b=telapak(P); return min(a[1]+.5,b[1]+.5,32.0+P['bh'])
    miring_=alur([(TIMPA,0,None),(TIMPA+4,-3,cepat),(44,4,ease),(A1,2,ease),(74,-3,ease),(83,4,ease),(106,-4,ease),(A3,2,ease),(127,3,ease),(TEGAK,-1,ease),(LEMPAR-3,-6,ease),(LEMPAR,8,cepat)])
    XB=52.0; y0=alas(LEMPAR-1)-LH/2; XJ,YJ=124,63
    def beton(t):
        """-> pusat dan sudut lempengnya"""
        if t<TIMPA: u=(t-11)/(TIMPA-11); return XB,-100+(alas(TIMPA)-LH/2+100)*u**1.7,0
        if t<LEMPAR: j=getar(t,kuat(t)*.8,7); return XB+j[0]+(P_[int(t)]['ln']-1)*.5,alas(t)-LH/2,miring_(t)
        u=(t-LEMPAR)/(PECAH_-LEMPAR); return XB+(XJ-XB)*u,y0+(YJ-y0)*u-23*4*u*(1-u),8+64*u
    BP=[batu(70+i,r,r*.8,8) for i,r in enumerate((11,9,7.5,6,5,4))]
    pec=Serpih([(PECAH_,XJ-15+i*7,YJ-4-(i%3)*4,(-1.2+i*.42),-1.5-.5*(i%3),b,(-1)**i*(5+i*2),44+i) for i,b in enumerate(BP)]+[(PECAH_,XJ+R_*1.2-8,YJ-4,(R_-6)*.32,-2.2-.3*(R_%3),KERIKIL[R_%5],15,32+R_) for R_ in range(12)],g=.24,lantai=72,pantul=.25)
    butir=[]; R=fx.random.Random(5)
    for t in list(range(TIMPA,TIMPA+8))*2+[int(A1+R.random()*22) for _ in range(9)]+[int(A2+R.random()*46) for _ in range(20)]+[int(30+R.random()*30) for _ in range(6)]:
        x,y,_=beton(t); butir.append((t,x+R.uniform(-30,30),y+LH/2+1,R.uniform(-.3,.3),R.uniform(-.2,.4),KERIKIL[R.randrange(5)] if R.random()<.45 else {(0,0):BT[2]},R.uniform(-9,9),R.uniform(18,30)))
    butir=Serpih(butir,g=.22,lantai=72,pantul=.3)
    deb=fx.Puffs([(TIMPA+i%3,52+(-1)**i*(8+i*3),72,(-1)**i*(1.3+.24*i),.3+.07*i,2.8,17+i) for i in range(10)]+[(TEGAK,42,72,-1.0,.3,2.0,12),(TEGAK,62,72,1.0,.3,2.0,12)]+[(PECAH_+i%3,XJ+(-1)**i*(5+i*3),72,(-1)**i*(1.0+.2*i),.5+.12*i,3.4,20+i) for i in range(9)],[BT[4],BT[3],BT[2]])
    runt=fx.Puffs([(t,52+math.sin(t*2.1)*26,beton(t)[1]+LH/2+2,0,-.55,1.3,12) for t in (34,47,56,68,73,96,101,107,118,124,130,137)],[BT[4],BT[3],BT[2]])
    def efek(t,P,un,ov,X,Y):
        if 3<=t<17:          # firasat bahaya: gelombang patah di sekitar kepala
            q=t-3; hy=39+rnd(P['bh'])-7
            for i in range(7):
                a=math.radians(-160+i*(140/6)); r0=10+(q%4)*.6; L=6 if i%2 else 8
                for j in range(L): al=255*min(1,q/2)*min(1,(17-t)/4)*(1-j/(L+3)); z=(1 if (j+t//2)%4<2 else -1)*.9; ov[(rnd(50.6+math.cos(a)*(r0+j)-math.sin(a)*z),rnd(hy+4+math.sin(a)*(r0+j)+math.cos(a)*z))]=A(PT if j<3 else BM,al)
        if 5<=t<LEMPAR: k=min(1,(t-5)/14); bayang(un,XB,34*k,120*k)
        if LEMPAR<=t<PECAH_: x,y,_=beton(t); bayang(un,x,24,110)
        if TIMPA<=t<190: retak(un,52,72,8,30*(1 if t<150 else max(.2,(190-t)/40)),min(1,(t-TIMPA+1)/3))
        if 11<=t<PECAH_: x,y,d=beton(t); tempel(un if TIMPA<=t<LEMPAR+2 else ov,geserkan(BETON,round(d/2)*2) if abs(d)>1 else BETON,x,y,255,73)
        if TIMPA<=t<TIMPA+4: q=t-TIMPA; kilat(ov,52,alas(t),[13,10,6,3][q],PT)
        if TIMPA<=t<TIMPA+13: u=(t-TIMPA)/13; fx.shock(un,52,72,16+38*(1-(1-u)**2),PT,235*(1-u)); fx.shock(un,52,72,10+28*(1-(1-u)**2),BT[3],200*(1-u),gap=5,seed=3)
        if A1<=t<TEGAK+4 and not 78<t<A2:          # garis tenaga di lengannya, dan lantai bergetar
            for i,h in enumerate(telapak(P)):
                if (t//2+i)%3==0: s=-1 if i==0 else 1; [ov.__setitem__((rnd(h[0]+s*(4+j)),rnd(h[1]+3+j*.6)),A(PT,230-45*j)) for j in range(4)]
            if t%5<2: fx.shock(un,52,72,15+(t%5)*3,PT,110)
        if TEGAK<=t<TEGAK+9: u=(t-TEGAK)/9; lingkar(un,52,46,14+26*(1-(1-u)**2),A(PT,220*(1-u)),1); lingkar(un,52,46,9+18*(1-(1-u)**2),A(BM,190*(1-u)),1)
        if LEMPAR<=t<LEMPAR+5: x,y,_=beton(t); garis_laju(un,x-30,y-10,y+12,20,PT,t,6,3)
        if PECAH_<=t<PECAH_+4: kilat(ov,XJ,YJ+2,[15,12,7,3][t-PECAH_],PT)
        if PECAH_<=t<PECAH_+14: u=(t-PECAH_)/14; fx.shock(un,XJ,72,12+34*(1-(1-u)**2),PT,235*(1-u)); fx.shock(un,XJ,72,8+24*(1-(1-u)**2),BT[3],190*(1-u),gap=4,seed=6)
        for s,o in ((deb,un),(runt,un)):
            for q,c in s.at(t).items(): o.setdefault(q,c)
        for s in (pec,butir):
            for q,c in s.at(t).items(): ov.setdefault(q,c)
    fr=[]
    for t in range(T):
        P=tanah(m,P_[t]); un={}; ov={}; efek(t,P,un,ov,0,0); fr.append(stage(m.draw(P),un,ov))
    S.add('kisah',fr,saat=dict(ucap=UCAP,timpa=TIMPA,tegak=TEGAK,pecah=PECAH_))
    pudar_tepi(S)
if __name__=='__main__': S=Aksi('spider'); kisah(S); periksa(S)
