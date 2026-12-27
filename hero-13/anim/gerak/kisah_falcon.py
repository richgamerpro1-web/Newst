"""Falcon: lepas landas, putaran penuh sambil dihujani tembakan, dua dron dibelah sayapnya, satu ditembak dronenya, melayang di langit, lalu menukik dan mengerem tepat di atas lantai."""
from kisah import *
from aksi_falcon import *
from aksi_falcon import m
T=212; LEPAS,PUTAR,KELUAR,BELAH1,BELAH2,BALIK,LEDAK,UCAP,TUKIK,TAPAK=14,24,60,67,73,86,98,116,136,146
CX_,CY_=24,-42; R_=26                                      # pusat dan jari-jari putarannya (terhadap tempat berdirinya)
D1,D2,D3=(114,33),(136,25),(30,-4)                           # tiga dron lawan
_X=alur([(0,0,None),(LEPAS,0,None),(PUTAR,CX_,lin),(KELUAR,CX_,None),(BELAH1,59,lin),(BELAH2,80,lin),(BALIK-2,92,cepat),(BALIK+3,90,ease),(110,0,ease),(T-1,0,None)])
_Y=alur([(0,0,None),(LEPAS,0,None),(PUTAR,CY_+R_,cepat),(KELUAR,CY_+R_,None),(BELAH1,-17,lin),(BELAH2,-25,ease),(BALIK,-60,cepat),(BALIK+6,-56,ease),(110,-55,ease),(118,-59,ease),(126,-56,ease),(TUKIK-4,-61,ease),(TAPAK-2,-7,berat),(TAPAK+2,0,ease),(T-1,0,None)])
_D=alur([(0,0,None),(LEPAS,8,ease),(PUTAR,78,ease),(KELUAR,78-360,None),(BELAH1,82-360,ease),(BELAH2,70-360,ease),(BALIK-1,6-360,ease),(BALIK+3,-360,ease),(BALIK+9,-66-360,ease),(103,-62-360,ease),(110,0-360,ease),(T-1,-360,None)])
_S=alur([(0,1,None),(BALIK,1,None),(BALIK+5,-1,ease),(107,-1,None),(112,1,ease),(T-1,1,None)])
def letak(t):
    """-> dx, dy, sudut badan, lebar tampak"""
    if PUTAR<=t<=KELUAR:
        u=(t-PUTAR)/(KELUAR-PUTAR); a=2*math.pi*(u+.035*math.sin(2*math.pi*u)); return CX_+R_*math.sin(a),CY_+R_*math.cos(a),78-math.degrees(a),1.0
    s=_S(t); g=math.cos(2*math.pi*(t-BELAH1+2)/9) if BELAH1-2<=t<BELAH2+1 else 1        # berguling satu kali saat membelah
    return _X(t),_Y(t),_D(t),(s if abs(s)>.42 else .42*(1 if s>=0 else -1))*(g if abs(g)>.35 else .35*(1 if g>=0 else -1))
def di(t,x,y):
    """titik badan (koordinat rig) -> tempatnya di panggung sesudah badan berputar"""
    X,Y,d,s=letak(t); a=math.radians(d); u,v=(x-55)*s,y-50; return 55+u*math.cos(a)-v*math.sin(a)+X,50+u*math.sin(a)+v*math.cos(a)+Y
def kisah(S):
    st=S.st; w=pose(st,lN=(-6.8,71,'flat'),lF=(6.4,71,'flat')); pg=alur([(0,0,None),(T-1,4,lin)])
    gantung=dict(lN=(-3.0,72,'down'),lF=(2.6,69.4,'down')); terbang=pose(st,b=0,bh=-1.4,aN=(-58,-64),aF=(56,62),**gantung); layang=pose(st,b=0,bh=-.6,aN=(-72,-84),aF=(70,82),lN=(-3.6,70,'down'),lF=(3.4,67,'down'))
    K=[(0,st,None),(6,pose(w,b=4.6,bh=5.2,aN=(-30,-8),aF=(28,34)),ease),(LEPAS-3,pose(w,b=6.4,bh=7.4,aN=(-50,-30),aF=(46,42)),ease),(LEPAS+2,pose(terbang,aN=(-108,-128),aF=(106,128),lN=(-5,68,'down'),lF=(4.6,66,'down')),cepat),(PUTAR,terbang,ease),(42,pose(terbang,aN=(-50,-52),aF=(48,50)),ease),(KELUAR,terbang,ease),
       (BELAH1,pose(terbang,aN=(-88,-92),aF=(86,90)),ease),(BELAH2,pose(terbang,aN=(-90,-96),aF=(88,94)),ease),(BALIK,layang,ease),(BALIK+9,terbang,ease),(104,terbang,ease),(112,pose(layang,b=.6,bh=.4),ease),(UCAP+6,pose(layang,bh=-1.4,aF=(96,104)),ease),(TUKIK-6,pose(layang,bh=-1.0,aF=(92,98)),ease),
       (TUKIK,pose(terbang,b=1.0,bh=1.6,aN=(-14,-6),aF=(12,8)),ease),(TAPAK-4,pose(terbang,b=.4,bh=.2,aN=(-20,-10),aF=(18,14)),ease),(TAPAK-1,pose(layang,b=.2,bh=0,aN=(-112,-132),aF=(110,130)),cepat),(TAPAK+3,pose(w,b=6.6,bh=7.8,aN=(-46,-26),aF=(44,34)),berat),(TAPAK+9,pose(w,b=5.4,bh=6.0,aN=(-36,-14),aF=(34,30)),ease),
       (166,pose(w,b=.6,bh=-.4,aN=(-16,-2),aF=(30,86)),ease),(178,pose(w,b=.8,bh=.2,aN=(-14,0),aF=(28,82)),ease),(192,pose(st,b=.6,bh=.6,aN=(-12,2),aF=(14,22)),ease),(T-1,st,ease)]
    buka=alur([(0,0,None),(5,0,None),(13,1,cepat),(TUKIK-3,1,None),(TUKIK+1,.12,cepat),(TAPAK-5,.10,None),(TAPAK-1,1.08,cepat),(TAPAK+4,1,ease),(176,1,None),(196,0,ease),(T-1,0,None)])
    def op(t): return lambda k:buka(t-.28*k) if t<TAPAK+20 else buka(min(T-1,t-.5*k)) if t<T-6 else buka(t)
    ay=alur([(0,0,None),(7,10,ease),(LEPAS-1,34,ease),(LEPAS+4,-46,cepat),(PUTAR,6,ease),(30,-10,ease),(42,16,ease),(54,-6,ease),(BELAH1,0,ease),(BELAH2,4,ease),(BALIK-3,-40,ease),(BALIK+3,22,ease),(97,-6,ease),(106,30,ease),(112,-34,ease),(118,20,ease),(123,-28,ease),(129,18,ease),(TUKIK,30,ease),(TAPAK-5,20,None),(TAPAK-2,34,cepat),(TAPAK+2,-36,cepat),(TAPAK+10,-8,ease),(170,3,ease),(180,0,ease)])
    def sw(t):
        gn,gf=goyang(pg(t)); a=ay(t); z=lambda k:a*(.35+.65*k/7); return (lambda k:gn(k)-z(k)),(lambda k:gf(k)+z(k))
    Pt=lambda t:track(K,t)
    def ujungnya(q,n): O,F=(m.OL,m.FL) if n else (m.OR,m.FR); return di(q,*ujung(Pt(q),O,F,op(q),sw(q)[0 if n else 1]))
    D0=lambda t:(DX0+diam_d(pg(t))[0],DY0+diam_d(pg(t))[1])
    def drp(t):       # dronenya sendiri: lepas saat ia melesat, terbang di sampingnya, menembak dron ketiga, lalu pulang ke bahunya
        a=D0(t); kaw=(92+10*math.sin(t*.09),2+7*math.cos(t*.13)); b=(64+6*math.sin(t*.2),22+3*math.sin(t*.31))
        if t<LEPAS: return a
        if t<PUTAR+4: u=ease((t-LEPAS)/(PUTAR+4-LEPAS)); return a[0]+(kaw[0]-a[0])*u,a[1]+(kaw[1]-a[1])*u-18*math.sin(math.pi*u)
        if t<78: return kaw
        if t<92: u=ease((t-78)/14); return kaw[0]+(b[0]-kaw[0])*u,kaw[1]+(b[1]-kaw[1])*u
        if t<TAPAK+6: return b[0]-(3 if LEDAK-4<=t<LEDAK-1 else 0),b[1]
        if t<TAPAK+32: u=ease((t-TAPAK-6)/26); return b[0]+(a[0]-b[0])*u,b[1]+(a[1]-b[1])*u-15*math.sin(math.pi*u)
        return a
    def gbr(P,t):
        on=op(t); sn,sf=sw(t); wn,wf=sayap(P,on,on,sn,sf); dr=None
        if t<LEPAS or t>=TAPAK+32: x,y=drp(t); dr=drone_di(x,y)
        im=gambar(P,wn,wf,dr).rgba(); X,Y,d,s=letak(t)
        return im if abs(d)%360<.6 and s>.98 else besar_(im,55,50,d,s)
    def lawan(i,t):
        x,y=(D1,D2,D3)[i]; u=min(1,max(0,(t-(20,24,74)[i])/16)); k=1-(1-u)**2.4; return x+(26 if i<2 else -30)*(1-k)+2*math.sin(t*.21+i*2),-60+(y+60)*k+2*math.sin(t*.27+i)
    kn=[BELAH1,BELAH2,LEDAK]; tb=[(31,0,-5),(37,1,6),(43,0,8),(48,1,-7),(53,0,4)]
    bl,br=belah(DRON); rong=[]
    for i,h in enumerate(kn[:2]): x,y=lawan(i,h); rong+=[(h,x-2,y-2,-.9,-1.5,bl,-11,30),(h,x+3,y+1,1.1,-.7,br,13,30)]+rongsok(h,x,y,i+30,4,.8,umur=(16,26))
    rong+=rongsok(LEDAK,*lawan(2,LEDAK),44,6,.8,umur=(18,28)); rong=Serpih(rong)
    deb=fx.Puffs([(LEPAS,42,72,-1.8,.3,2.6,15),(LEPAS,66,72,1.8,.3,2.6,15)]+[(TAPAK-3+i%3,55+(-1)**i*(5+i*3),72,(-1)**i*(1.7+.3*i),.35+.1*i,2.6,17+i) for i in range(8)],DEBU)
    sp=[fx.Sparks(60+i,14,*lawan(i,h),3.0,0,60,[PT,SN,AK],(6,13),.14,h,.94,1,73) for i,h in enumerate(kn[:2])]
    def efek(t,P,un,ov):
        for i,h in enumerate(kn):
            if (18,22,72)[i]<=t<h: X_,Y_=lawan(i,t); dron(un,X_,Y_,t,1.5*math.sin(t*.3+i),255,JG,t>28)
            if i<2 and h<=t<h+4: kilat(ov,*lawan(i,h),[10,8,5,2][t-h],PT)
        ledakan(ov,un,t-LEDAK,*lawan(2,LEDAK),.95,73,5,ombak=False)
        for i,(q,d,off) in enumerate(tb):          # tembakan yang selalu terlambat setengah badan
            z=t-q; a=lawan(d,q); b=di(q-2.4,55,50); L=1.5
            if -3<=z<0: fx.disc(ov,a[0],a[1]+1,1+.6*(z+3),A(JT))
            if 0<=z<7: tx,ty=a[0]+(b[0]-a[0])*L,a[1]+(b[1]-a[1])*L; peluru(un,a[0],a[1]+1,tx,min(ty,72),(z+1)/7,15,JT,JG)
        if LEPAS<=t<=LEPAS+6 or PUTAR-3<=t<=KELUAR+2 or BELAH1-4<=t<=BELAH2+6 or BALIK+7<=t<=108:       # pita angin dari kedua ujung sayap
            for n in (True,False): pita(un,lambda q,n=n:ujungnya(q,n),t,9 if PUTAR<=t<=BELAH2 else 6,[(-1,PB),(0,PT),(1,PR)],205,.5)
        if BELAH1-3<=t<=BELAH2+4:
            X,Y,_,_=letak(t); garis_laju(un,40+X,36+Y,64+Y,26,PT,t,6,4)
        if t>=LEPAS:
            x,y=drp(t)
            if t<TAPAK+32: a=drp(t-1); vx=x-a[0]; ar=-1 if vx<-.35 or 88<=t<TAPAK+6 else 1; tempel(ov,{q:m.h.P[c] for q,c in drone_di(0,0,ar,max(-2.4,min(2.4,vx*.45))*ar).items()},x,y)
        for q in (LEDAK-5,LEDAK-2):                # dronenya menembak dron ketiga
            z=t-q; tx,ty=lawan(2,LEDAK); x0,y0=drp(q); 
            if 0<=z<3:
                for w_,c in ((1,SN),(0,PT)):
                    for j in range(-w_,w_+1): fx.line(ov,x0-8,y0-2+j,tx,ty+j,A(c,255-60*z))
                kilat(ov,tx,ty,[5,4,2][z],SN)
        if UCAP-4<=t<TUKIK-2: z=(t-UCAP+4)%14; X,Y,_,_=letak(t); fx.ring(un,55+X,50+Y,30+z*.9,30+z*.9,A(PT,70*(1-z/14)),gap=lambda d:(d+t*5)%60<34)
        if TUKIK<=t<TAPAK-3:
            Y=letak(t)[1]; L=min(22,(t-TUKIK)*4)
            for i in range(6): X_=44+i*4.4; fx.line(un,X_,30+Y-L*(.6+.4*((i*7+t)%5)/4),X_,30+Y,A(PT if i%2 else PB,150))
        if TAPAK-3<=t<TAPAK+15:
            q=t-TAPAK+3; u=q/18; fx.shock(un,55,72,8+38*(1-(1-u)**2),PT,235*(1-u)); fx.shock(un,55,72,5+26*(1-(1-u)**2),PR,190*(1-u),gap=5,seed=4)
        for q,c in deb.at(t).items(): un.setdefault(q,c)
        for q,c in rong.at(t).items(): ov.setdefault(q,c)
        for s in sp:
            for q,c in s.at(t).items(): ov.setdefault(q,c)
    fr=[]
    for t in range(T):
        P=Pt(t); X,Y,_,_=letak(t); P=tanah(m,P) if abs(Y)<.01 else P; P=hidup(P,t,min(1,t/8,max(0,(T-9-t)/9)),16,.7); un={}; ov={}; im=gbr(P,t); efek(t,P,un,ov); b=im.shape[1]>120; fr.append(panggung(im,un,ov,X,Y,40 if b else 0,40 if b else 0))
    S.add('kisah',fr,saat=dict(ucap=UCAP,satu=BELAH1,dua=BELAH2,tiga=LEDAK,mendarat=TAPAK))
    pudar_tepi(S)
if __name__=='__main__': S=Aksi('falcon'); kisah(S); periksa(S)
