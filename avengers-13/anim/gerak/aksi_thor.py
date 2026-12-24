"""Thor: serang = pedang disambar petir lalu dihantamkan, petirnya merambat di lantai; senjata = pedang ke punggung, palu petir datang, putaran dan hantaman petir, kapak datang, tebasan, pedang ditarik lagi; gaya = putar pedang."""
from aksi import *
import lembar
import thor as m
CY=(182,255,251); CB=(106,192,203); CD=(45,120,160); BAJA=(146,155,183)
# palu petir: rancangan sendiri (kepala berpinggang dengan inti cahaya), warna dari palet Thor. Gagang ke bawah, titik genggam = baris GP
PALU=art("""
.wGGGw.wGGGw.
wGKKGwdwGKKGw
GKRKGdadGKRKG
GKKGGaaaGGKKG
GKGGGaaaGGGKG
wGGGwdadwGGGw
.wwww.d.wwww.
.....iYi.....
.....eie.....
.....iYi.....
.....eie.....
.....iYi.....
.....eie.....
.....iYi.....
.....wGw.....""")
PALU_G=(6,12)
# kapak: pixel dari lembar serangan Thor milik pemilik repo (atlas/aksi/thor_special, gambar tangan terangkat)
KAPAK=art("""
....GGdGG....
..ddGGwdGGd..
.dGddeeddGdd.
.GdddwieddG..
.Gdd.e.eYdG..
.dG..ie.G....
......ie.....
......ee.....
......ei.....
......ii.....
......ei.....
......ei.....
......ii.....
......ii.....
......ei.....
......ie.....
......ii.....
......ei.....
......ie.....
......ee.....""")
KAPAK_G=(6.5,14)
SIKU0=ST['thor'](m)['aN'][1]
def putaran(t,T,k):
    """fase kilau petir di badannya: laju yang sama dengan pose diam, tetapi tepat bulat di gambar terakhir"""
    return (t*max(1,round((T-1)*k/16))/(T-1))%1
def alat(art_,g,tangan,ang):
    """benda bergagang di tangan; ang = arah kepala benda dari bawah (180 = tegak ke atas)"""
    a=math.radians(ang); d=(math.sin(a),math.cos(a)); n=(-d[1],d[0]); o={}
    for X in range(-24,25):
        for Y in range(-24,25):
            v=X*d[0]+Y*d[1]; u=X*n[0]+Y*n[1]; q=art_.get((rnd(g[0]+u),rnd(g[1]-v)))
            if q: o[(rnd(tangan[0])+X,rnd(tangan[1])+Y)]=q
    return o
def ujung(tangan,ang,r): a=math.radians(ang); return tangan[0]+math.sin(a)*r,tangan[1]+math.cos(a)*r
def gambar_thor(P,cp,pegang='pedang',ang=None,punggung=False,alat_=None,angkat=0):
    """thor.draw dengan senjata yang bisa berganti; alat_ = benda lepas yang sudah ditempatkan"""
    f=Frame(m.h); b,bh,bf,tw=rnd(P['b']),rnd(P['bh']),rnd(P['bf']),P['tw']; ln=P.get('ln',0); hN,hF=m.hips(P)
    if cp: f.part(cp)
    sh=(45.9-.7*tw+ln*.9,43+b); A_,el,wr=m.armN.draw(sh,*P['aN'],hand=tangan(P['aN'][1])); tg=tgn(P)
    if punggung: m.sword(f,(44.0+ln,38+b-angkat),-11)
    elif pegang=='pedang' and P.get('blk'): m.sword(f,tg,P['sw'])
    f.put(shift(m.FARM,rnd(P['fx']+ln),bf))
    x,y,k=P['lF']; L,_=leg_at(m.legF,hF,(m.CX+m.OXF+x,y),k); f.part(L)
    x,y,k=P['lN']; L,_=leg_at(m.legN,hN,(m.CX+m.OXN+x,y),k); f.part(L)
    f.put(shift(shear(m.BODY,42,59,ln),0,b)); seal(f,skip=lambda x,y,c:x>=57 or c in 'amA')
    f.put(shift(m.HEAD,rnd(ln),bh)); f.put(shift(m.NECKB,rnd(ln),b))
    if pegang=='pedang' and not punggung and not P.get('blk'): m.sword(f,tg,P['sw'])
    if pegang=='palu': f.part(alat(PALU,PALU_G,tg,P['sw']))
    if pegang=='kapak': f.part(alat(KAPAK,KAPAK_G,tg,P['sw']))
    if alat_: f.part(alat_)
    f.part(A_); return f,tg
def petir(o,x0,y0,x1,y1,seed,amp=5,cabang=2,w=1):
    P=fx.bolt(x0,y0,x1,y1,seed,amp); fx.drawbolt(o,P,A(PUTIH),A(CB,150),w); R=fx.random.Random(seed*7+1)
    for _ in range(cabang):
        i=R.randrange(1,len(P)-1); q=P[i]; fx.drawbolt(o,fx.bolt(q[0],q[1],q[0]+R.choice((-1,1))*R.uniform(7,16),q[1]+R.uniform(6,16),seed+31,2.5,4),A(CY,220))
    return o
def listrik(o,x,y,r,t,n=2,seed=0):
    for i in range(n):
        a=fx.random.Random(seed+t//2*13+i*7).uniform(0,2*math.pi); fx.drawbolt(o,fx.bolt(x+math.cos(a)*1.5,y+math.sin(a)*1.5,x+math.cos(a)*r,y+math.sin(a)*r,seed+t+i*5,1.8,4),A(CY,235))
    return o
def tangan(tf):
    """kepalan ikut arah lengan bawah"""
    c,q=math.cos(math.radians(tf)),math.sin(math.radians(tf)); txt="ggf\nggq\nQgf"
    return (txt,1,0) if c>.5 else (txt,1,2) if c<-.5 else (txt,0,1) if q>0 else (txt,2,1)
def serang(S):
    """pedang diangkat, disambar petir, lalu dihantamkan ke lantai; petirnya merambat ke depan"""
    st=S.st; T=52; TA,TH=12,20; kuda=dict(lN=(-9.6,71,'flat'),lF=(8.4,71,'flat')); R0=st['sw']
    K=[(0,st,None),(4,pose(st,b=2.6,bh=3.0,bf=2.2,ln=.4,aN=(10,36),sw=R0+26,lN=(-8.0,71,'flat'),lF=(5.6,69.6,'up1')),ease),(8,pose(st,b=1.0,bh=.4,bf=.8,ln=-.6,aN=(112,132),sw=148,lN=(-9.0,71,'flat'),lF=(7.6,69.6,'down')),ease),
       (TA,pose(st,b=-.4,bh=-1.6,bf=-.2,ln=-1.4,aN=(182,192),sw=206,**kuda),cepat),(16,pose(st,b=.4,bh=-.6,bf=.4,ln=-1.8,aN=(192,206),sw=226,**kuda),ease),
       (TH,pose(st,b=7.0,bh=8.2,bf=7.0,ln=4.0,aN=(72,58),sw=52,lN=(-11.6,71,'up1'),lF=(9.6,71,'flat')),berat),(TH+3,pose(st,b=7.6,bh=9.0,bf=7.6,ln=4.4,aN=(64,50),sw=44,lN=(-11.6,71,'up1'),lF=(9.6,71,'flat')),cepat),(30,pose(st,b=6.8,bh=7.8,bf=6.8,ln=3.8,aN=(62,48),sw=44,lN=(-11.6,71,'up1'),lF=(9.6,71,'flat')),ease),
       (38,pose(st,b=2.4,bh=2.2,bf=2.2,ln=.8,aN=(20,14),sw=50,lN=(-9.4,71,'flat'),lF=(7.6,70.2,'up1')),ease),(44,pose(st,b=.6,bh=.2,bf=.6,ln=0,aN=(-16,-10),sw=56),ease),(T-1,pose(st,sw=R0),ease)]
    Pt=lambda t:track(K,t); C=S.kain(Pt,T,angin=lambda i,k,t:(-8.0*(k/8)*math.exp(-((t-TH-2)/4)**2)-3.0*(k/8)*math.exp(-((t-TA)/4)**2),-4.4*(k/8)*math.exp(-((t-TH-2)/4)**2)))
    s1=fx.Sparks(14,22,92,70,3.4,-80,70,[PUTIH,CY,CB],(8,16),.18,TH,.94,1,73); deb=fx.Puffs([(TH,80,72,-1.8,.35,2.6,15),(TH,98,72,2.0,.35,2.6,15),(5,46,72,-1.0,.3,1.8,9)],DEBU)
    fr=[]
    for t in range(T):
        P=tanah(m,Pt(t)); un={}; ov={}; f,tg=gambar_thor(P,m.cloth(C(t),thorshade(m,putaran(t,T,S.k)))); kp=ujung(tg,P['sw'],15)
        if 4<=t<TH+1: listrik(ov,*ujung(tg,P['sw'],9),4+4*min(1,t/TA),t,1 if t<TA else 2,3)
        if TA-1<=t<17 and t%4!=2: petir(un,kp[0]+(9 if t%4<2 else -7),-22,*kp,t//2,4.5,1,2 if t in(TA,TA+1) else 1)
        if TA<=t<TA+3: kilat(ov,*kp,[10,8,5][t-TA],CY)
        if TA<=t<TA+8: u=(t-TA)/8; fx.ring(un,kp[0],kp[1],4+17*(1-(1-u)**2),4+17*(1-(1-u)**2),A(CY,215*(1-u)))
        if 17<=t<=TH+1: pita(un,lambda q:ujung(tgn(track(K,q)),track(K,q)['sw'],14),t,4,[(-5,CD),(-3,CB),(-1,CY),(0,PUTIH),(1,PUTIH),(2,CY),(4,CB)],245)
        if TH<=t<TH+16:      # benturan dan petir yang merambat di lantai
            q=t-TH; X=88
            if q<4: kilat(ov,X,69,[14,11,7,4][q],CY)
            u=q/16; r=6+44*(1-(1-u)**2); fx.shock(un,X,72,r,PUTIH,250*(1-u)); fx.shock(un,X,72,r*.64,CB,205*(1-u),gap=4,seed=5)
            for i in range(3):
                G=fx.random.Random(i*11+q//2); j=X+10+min(62,(q+1)*11)*(1-.22*i); fx.drawbolt(un,fx.bolt(X+2,70-i,j,71-G.uniform(0,7),q//2+i*9,2.6+i*.6),A(PUTIH if not i else CY,250*(1-u)**.7),A(CB,120*(1-u)) if not i else None)
                if q%3!=2: fx.drawbolt(un,fx.bolt(j-9,70,j+G.uniform(-4,6),72-G.uniform(8,20),q//2+i*5+40,1.8,4),A(CY,225*(1-u)))
        if TH+3<=t<40 and t%3!=0: listrik(ov,*ujung(tg,P['sw'],10),6,t,1,31)
        for q,c in s1.at(t).items(): ov.setdefault(q,c)
        for q,c in deb.at(t).items(): un.setdefault(q,c)
        un={**m.WISP.at(putaran(t,T,S.k)),**un}; fr.append(stage(f,un,ov))
    S.add('serang',fr,saat=dict(sambar=TA,hantam=TH))
def senjata(S):
    """pedang ke punggung, palu datang, putaran, hantaman, palu dilempar ke langit, kapak datang, tebasan, pedang ditarik lagi"""
    st=S.st; w=pose(st,lN=(-8.4,71,'flat'),lF=(7.4,71,'flat')); T=222; L=-810
    K=[(0,st,None),(9,pose(st,b=.4,bh=.2,bf=.4,aN=(-118,-160),sw=172),ease),(12,pose(st,b=0,bh=-.4,bf=0,aN=(-136,-176),sw=200),ease),(19,pose(st,b=.8,bh=1.0,bf=.8,aN=(-150,-196),sw=349),berat),
       (23,pose(st,b=1.8,bh=2.0,bf=1.6,aN=(-146,-188),sw=349),ease),(31,pose(st,aN=(-34,-28),sw=349),ease),(36,pose(w,b=2.4,bh=2.8,bf=2,aN=(-52,-60),sw=180),ease),
       (43,pose(w,b=0,bh=-1.4,bf=0,aN=(-160,-172),sw=180),ease),(50,pose(w,b=0,bh=-1.4,bf=0,aN=(-162,-174),sw=180),ease),(53,pose(w,b=3.4,bh=3.0,bf=3,aN=(-146,-158),sw=192),cepat),(60,pose(w,b=.6,bh=-.4,bf=.6,aN=(-164,-176),sw=180),ease),
       (72,pose(w,b=.4,bh=-.4,bf=.4,aN=(-166,-178),sw=180),ease),(76,pose(w,b=1.6,bh=1.6,bf=1.4,aN=(-52,-84),sw=270),ease),
       (97,pose(w,b=2.6,bh=3.0,bf=2.4,aN=(-60,-90),sw=L),lin),(100,pose(w,b=5.0,bh=5.6,bf=4.4,ln=-.6,aN=(-92,-128),sw=L-40),ease),
       (104,pose(w,b=.4,bh=-.6,bf=.4,ln=.4,aN=(-160,-186),sw=L-84,lN=(-6.4,68,'down'),lF=(5.6,66,'down')),cepat),(111,pose(w,b=.6,bh=-.4,bf=.4,ln=.8,aN=(-172,-200),sw=L-100,lN=(-5.4,66,'down'),lF=(7.0,63,'down')),ease),
       (116,pose(w,b=8.4,bh=9.6,bf=8.4,ln=4.4,aN=(70,58),sw=L-270,lN=(-11.4,71,'up1'),lF=(9.6,71,'flat')),berat),(126,pose(w,b=8.0,bh=9.0,bf=8,ln=4.2,aN=(68,56),sw=L-270,lN=(-11.4,71,'up1'),lF=(9.6,71,'flat')),ease),
       (135,pose(w,b=2.2,bh=2.4,bf=2.0,aN=(-26,-14),sw=L-240),ease),(139,pose(w,b=3.6,bh=4.0,bf=3.2,aN=(-44,-44),sw=L-222),ease),(143,pose(w,b=-.4,bh=-1.6,bf=0,aN=(-166,-178),sw=L-90),berat),(153,pose(w,b=0,bh=-1.4,bf=0,aN=(-162,-174),sw=L-90),ease),
       (156,pose(w,b=3.8,bh=3.4,bf=3.2,aN=(-146,-158),sw=L-78),cepat),(163,pose(w,b=.6,bh=-.2,bf=.6,aN=(-164,-176),sw=L-90),ease),(168,pose(w,b=2.4,bh=2.6,bf=2.2,ln=-1.4,aN=(-118,-150),sw=L-28),ease),(171,pose(w,b=2.8,bh=3.0,bf=2.4,ln=-1.8,aN=(-122,-154),sw=L-18),ease),
       (175,pose(w,b=3.4,bh=3.2,bf=3.0,ln=2.6,aN=(72,84),sw=L-186,lN=(-10.6,71,'up1'),lF=(9.0,71,'flat')),berat),(178,pose(w,b=3.6,bh=3.6,bf=3.2,ln=2.8,aN=(64,74),sw=L-236,lN=(-10.6,71,'up1'),lF=(9.0,71,'flat')),cepat),(185,pose(w,b=3.2,bh=3.2,bf=3.0,ln=2.4,aN=(62,72),sw=L-238,lN=(-10.6,71,'up1'),lF=(9.0,71,'flat')),ease),
       (193,pose(w,b=0,bh=-.8,bf=.2,aN=(-162,-174),sw=L-90),ease),(199,pose(w,b=0,bh=-1.0,bf=.2,aN=(-164,-176),sw=L-90),ease),(203,pose(w,b=.8,bh=.8,bf=.8,aN=(-148,-190),sw=-11),ease),(205,pose(w,b=1.4,bh=1.6,bf=1.2,aN=(-148,-192),sw=-11),ease),
       (211,pose(st,b=0,bh=-.4,bf=0,aN=(-132,-170),sw=-176),berat),(216,pose(st,b=1.6,bh=1.8,bf=1.4,aN=(-40,-30),sw=-306),ease),(221,pose(st,sw=48-360),ease)]
    dy=lambda t:lompat_y(t,101,116,17); Pt=lambda t:track(K,t); C=S.kain(Pt,T,dy=dy,angin=lambda i,k,t:(-7.0*(k/8)*math.exp(-((t-54)/5)**2)-9.0*(k/8)*math.exp(-((t-119)/4)**2)-6.0*(k/8)*math.exp(-((t-157)/5)**2),-5.0*(k/8)*math.exp(-((t-119)/4)**2)))
    HT=(43.6,30.0)      # tangan terangkat
    def palu_datang(t): u=max(0,(t-34)/16); v=u**1.25; x=172+(HT[0]-172)*v; y=-52+(HT[1]+52)*v-26*math.sin(math.pi*v)*(1-v); return x,y,180+(1-u)*1260
    def palu_pergi(t): u=(t-143); return HT[0]+.5*u,HT[1]-4*u-.55*u*u,L-90+48*u
    def kapak_datang(t): u=(t-143)/10; return HT[0]+26*(1-u)**1.3,-72+(HT[1]+72)*u**1.2,L-90+(1-u)*900
    deb=fx.Puffs([(101,44,72,-1.4,.3,2.4,14),(102,60,72,1.4,.3,2.4,14),(116,52,72,-2.4,.4,3.0,20),(116,72,72,2.4,.4,3.0,20),(118,46,72,-1.6,.6,2.4,18),(118,80,72,1.7,.6,2.4,18)],DEBU)
    bat=fx.Sparks(12,22,64,70,4.0,-90,62,[(156,166,184),(112,120,140),CB],(12,22),.24,116,.95,2,73); s1=fx.Sparks(4,20,HT[0],HT[1]-8,3.0,-90,180,[PUTIH,CY,CB],(7,14),.12,50,.93,1); s2=fx.Sparks(6,20,HT[0],HT[1]-10,3.0,-90,180,[PUTIH,CY,CB],(7,14),.12,153,.93,1)
    fr=[]
    for t in range(T):
        P=Pt(t); P=tanah(m,P) if dy(t)==0 else P; Y=dy(t); un={}; ov={}; lepas=None
        pg='pedang' if t<19 or t>=205 else 'palu' if 50<=t<143 else 'kapak' if 153<=t<199 else None; blk=19<=t<205
        P['blk']=13<=t<19 or 205<=t<208
        if 36<=t<50: x,y,a=palu_datang(t); lepas=alat(PALU,(6,4),(x,y-6),a)
        if 143<=t<152: x,y,a=palu_pergi(t); lepas=alat(PALU,(6,4),(x,y-8),a)
        if 143<=t<153: x,y,a=kapak_datang(t); lepas2=alat(KAPAK,(6.5,6),(x,y-8),a)
        else: lepas2=None
        f,tg=gambar_thor(P,m.cloth(C(t),thorshade(m,putaran(t,T,S.k))),pg,None,blk,lepas,6*(1-ease((t-19)/4)) if t<23 else 6*ease((t-203)/2) if t>=203 else 0)
        if lepas2: f.part(lepas2)
        kepala=ujung(tg,P['sw'],10); tg=(tg[0],tg[1]+Y); kp=(kepala[0],kepala[1]+Y)
        if 28<=t<50: listrik(ov,tg[0],tg[1]-2,3+4*(t-28)/22,t,2,3)
        if 36<=t<50:
            q=lambda z:(lambda a:(a[0],a[1]-6))(palu_datang(z)); pita(un,q,t,5,[(-3,CD),(-1,CB),(0,PUTIH),(1,CY),(3,CD)],235); x,y=q(t); listrik(ov,x,y,12,t,3,9); a=q(t-5) if t>41 else q(36); fx.drawbolt(un,fx.bolt(a[0],a[1],x,y,t,3.5),A(CY,220))
        if 143<=t<152: pita(un,lambda z:(lambda a:(a[0],a[1]-8))(palu_pergi(max(143,z))),t,4,[(-2,CD),(0,PUTIH),(1,CY)],220)
        if 143<=t<153: pita(un,lambda z:(lambda a:(a[0],a[1]-8))(kapak_datang(max(143,z))),t,4,[(-3,CD),(-1,CB),(0,PUTIH),(1,CY),(3,CD)],235); x,y,_=kapak_datang(t); listrik(ov,x,y-8,12,t,3,21)
        for t0,sp in ((50,s1),(153,s2)):
            q=t-t0
            if 0<=q<3: kilat(ov,HT[0],HT[1]-9,[13,9,6][q],CY)
            if 0<=q<11 and q%4!=3: petir(un,HT[0]+(6 if q<4 else -8 if q<8 else 3),-70,HT[0],HT[1]-13,t0+q//2,6,3,2 if q<5 else 1)
            if 0<=q<12: r=4+26*(1-(1-q/12)**2); fx.ring(un,HT[0],HT[1]-9,r,r,A(CY,220*(1-q/12))); fx.shock(un,54,72,6+34*q/12,CY,190*(1-q/12))
            for z,c in sp.at(t).items(): ov.setdefault(z,c)
        if 53<=t<100: listrik(ov,*kp,8,t,2 if t<76 else 3,5)
        if 160<=t<175 or 178<=t<199: listrik(ov,*kp,8,t,2,17)
        if 77<=t<=99:       # palu berputar: lingkaran cahaya
            pita(un,lambda q:(lambda g:ujung((g[0],g[1]),track(K,q)['sw'],11))(tg),t,6,[(-4,CD),(-3,CD),(-1,CB),(0,PUTIH),(1,CY),(3,CB)],235)
            if t>=84: k=min(1,(t-84)/12); fx.ring(un,tg[0],tg[1],17+2*math.sin(t),17+2*math.sin(t),A(CY,120*k),gap=lambda d:(d*2+t*37)%90<45)
        if 104<=t<=116: pita(un,lambda q:(lambda R:(R[0],R[1]+dy(q)))(ujung(tgn(track(K,q)),track(K,q)['sw'],11)),t,4.5,[(-4,CD),(-2,CB),(-1,CY),(0,PUTIH),(1,PUTIH),(2,CY),(4,CD)],240)
        if 101<=t<=113 and t%3!=2: petir(un,tg[0]+8,-60,*kp,t//2,5,1)
        if 116<=t<138:      # benturan
            q=t-116; X=61
            if q<4: kilat(ov,X,70,[16,12,8,5][q],CY)
            if q<18: u=q/18; r=8+62*(1-(1-u)**2); fx.shock(un,X,72,r,PUTIH,255*(1-u)); fx.shock(un,X,72,r-3,CY,235*(1-u)); fx.shock(un,X,72,r*.6,CB,200*(1-u),gap=5,seed=3)
            if q<13 and q%4!=3:
                for i,(bx,am) in enumerate(((28,5),(98,6),(82,4),(44,4))):
                    if (q//4+i)%2==0 or q<2: petir(un,bx+(-1)**i*7,-68,bx,72,40+i*9+q//4,am,2,2 if q<6 and i<2 else 1)
            if q<14:
                for i in range(4): R=fx.random.Random(i*5+q//2); a=X+(-1)**i*(8+q*2.4); fx.drawbolt(un,fx.bolt(X+(-1)**i*4,71,a+(-1)**i*R.uniform(4,14),72-R.uniform(0,5),q//2+i*3,2.6),A(CY,240*(1-q/14)))
            if q>=3 and q<20: listrik(ov,60,64,9,t,2,33)
        if 172<=t<=179: pita(un,lambda q:ujung(tgn(track(K,q)),track(K,q)['sw'],13),t,4,[(-5,CD),(-3,CB),(-2,CY),(0,PUTIH),(1,PUTIH),(2,CY),(4,CB)],245)
        if 175<=t<190:      # sabit petir melesat ke depan
            q=t-175; X=78+52*(1-(1-q/15)**1.7); al=255*(1-q/15)**.7
            for j,(c,k) in enumerate(((PUTIH,0),(PUTIH,1),(CY,2),(CB,3),(CD,5))): fx.ring(ov if j<2 else un,X-k-9,55,9,17,A(c,al*(1-.12*j)),-62,62)
            if q%3<2: petir(un,X-2,44,X+4,69,q,3,0)
        if 192<=t<200 and t%3!=1: petir(un,tg[0]-5,-70,*kp,t,5,1,2)
        if 199<=t<205: q=t-199; pita(un,lambda z:(tg[0]+2,tg[1]-9-13*max(0,z-199)**1.2),t,2.5,[(-2,CB),(0,PUTIH),(1,CY)],230); kilat(ov,tg[0],tg[1]-8,max(1,8-2*q),CY)
        for s_ in (deb,bat):
            for z,c in s_.at(t).items(): (un if s_ is deb else ov).setdefault(z,c)
        for z,c in m.WISP.at(putaran(t,T,S.k)).items(): un.setdefault((z[0],z[1]+rnd(Y)),c)
        fr.append(stage(f,un,ov,0,Y))
    S.add('senjata',fr,saat=dict(palu=50,hantam=116,kapak=153,tebas=175))
def tgn(P):
    b=rnd(P['b']); sh=(45.9-.7*P['tw']+P.get('ln',0)*.9,43+b); _,wr=m.armN.joints(sh,*P['aN']); a=math.radians(P['aN'][1]); u=ease(min(1,abs(P['aN'][1]-SIKU0)/14)); return wr[0]+.4+1.2*math.sin(a)*u,wr[1]+1.4*(1-u)+1.2*math.cos(a)*u       # di pose diam genggamannya sama persis dengan thor.draw
def gaya(S):
    st=S.st; T=60
    K=[(0,st,None),(7,pose(st,b=1.8,bh=2.0,bf=1.6,aN=(-40,-20),sw=30),ease),(12,pose(st,b=.6,bh=.4,bf=.6,aN=(4,64),sw=96),ease),(16,pose(st,b=.6,bh=.4,bf=.6,aN=(6,74),sw=156),lin),(33,pose(st,b=.6,bh=.2,bf=.6,aN=(6,74),sw=56+360*2),lin),
       (40,pose(st,b=1.2,bh=.8,bf=1.0,aN=(34,86),sw=100+720),cepat),(48,pose(st,b=1.0,bh=.6,bf=.8,aN=(32,84),sw=98+720),ease),(54,pose(st,b=2.0,bh=2.0,bf=1.6,aN=(-30,-16),sw=48+720),ease),(59,pose(st,sw=48+720),ease)]
    Pt=lambda t:track(K,t); C=S.kain(Pt,T); fr=[]
    for t in range(T):
        P=tanah(m,Pt(t)); f,tg=gambar_thor(P,m.cloth(C(t),thorshade(m,putaran(t,T,S.k)))); un={}; ov={}
        if 13<=t<=42: pita(un,lambda q:ujung(tg,track(K,q)['sw'],13.5),t,5,[(-2,CD),(-1,CB),(0,PUTIH),(1,CY)],230)
        if 40<=t<=47: x,y=ujung(tg,P['sw'],3+12*(t-40)/7); kilat(ov,x,y,[3,3,3,4,5,6,5,3][t-40],CY)
        wisp=m.WISP.at(putaran(t,T,S.k)); un={**{q:c for q,c in wisp.items()},**un}; fr.append(stage(f,un,ov))
    S.add('gaya',fr)
def buat(): S=Aksi('thor'); serang(S); senjata(S); gaya(S); lembar.semua(S); return S
if __name__=='__main__':
    S=buat(); lihat(S,'gaya',list(range(0,60,4)),k=4,cols=8)
    lihat(S,'senjata',list(range(0,222,6)),k=2,cols=10)
