"""Black Panther: kostumnya menyerap tembakan dua dron, roh pantera bangkit di belakangnya, mereka menerkam bersama, lalu roh itu mengaum dan kembali ke dalam kostumnya."""
from kisah import *
from aksi_panther import *
from aksi_panther import m
from roh_pantera import gambar_roh,pose_lari,pose_diam,campur,taruh_roh
T=228; BANGKIT,UCAP,LARI,CAKAR1,CAKAR2,DARAT,PUTAR,AUM,MASUK,PULANG,HORMAT=44,64,90,101,110,118,122,144,162,184,200
D1,D2=(104,38),(124,16)
TB=[(14,0),(18,1),(23,0),(27,1),(31,0),(35,1),(39,0)]      # tembakan: saat kena, dron ke berapa
SILANG=dict(aN=(40,132),aF=(-34,-128))
def kisah(S):
    st=S.st; g=pose(st,lN=(-9.8,71,'flat'),lF=(8.6,71,'flat'),ln=0); tahan=pose(g,b=3.0,bh=3.2,ln=.4,**SILANG)
    K=[(0,pose(st,ln=0),None),(6,pose(g,b=3.0,bh=2.6,ln=.8,aN=(-60,-30),aF=(50,24)),ease),(11,tahan,cepat)]
    for q,_ in TB: K+=[(q-1,pose(tahan,ln=.8),ease),(q,pose(tahan,ln=-1.4,b=3.6,bh=4.2),lin)]
    K+=[(BANGKIT,pose(tahan,b=4.0,bh=5.4,ln=.6),ease),(54,pose(tahan,b=2.6,bh=3.8,ln=.2),ease),(UCAP-4,pose(g,b=.8,bh=-.6,ln=-.6,aN=(-50,-40),aF=(46,40)),cepat),(UCAP+8,pose(g,b=1.0,bh=-.2,ln=-.4,aN=(-46,-34),aF=(42,34)),ease),(LARI-5,pose(g,b=7.4,bh=8.8,ln=2.8,aN=(-90,-58),aF=(68,30),lN=(-12.6,71,'up1')),ease),
       (LARI,pose(g,b=1.0,bh=.6,ln=4.4,aN=(-140,-170),aF=(96,104),lN=(-15.0,67,'up2'),lF=(9.0,62,'down')),lin),(CAKAR1-3,pose(g,b=1.4,bh=1.4,ln=4.8,aN=(-150,-186),aF=(80,70),lN=(-15.0,64,'down'),lF=(10.0,64,'down')),lin),(CAKAR1,pose(g,b=2.4,bh=2.8,ln=4.6,aN=(66,50),aF=(-10,20),lN=(-13.0,66,'down'),lF=(8.0,64,'down')),berat),
       (CAKAR2-3,pose(g,b=.6,bh=-.6,ln=2.6,aN=(20,-10),aF=(140,168),lN=(-10.0,64,'down'),lF=(6.0,60,'down')),ease),(CAKAR2,pose(g,b=1.4,bh=1.4,ln=4.4,aN=(-40,-20),aF=(80,50),lN=(-12.0,65,'down'),lF=(7.0,62,'down')),berat),(DARAT,pose(g,b=7.6,bh=9.2,ln=3.4,aN=(30,10),aF=(-20,10),lN=(-12.6,71,'up1'),lF=(10.6,71,'flat')),berat),(DARAT+8,pose(g,b=6.8,bh=8.0,ln=2.8,aN=(24,8),aF=(-14,14),lN=(-12.0,71,'up1'),lF=(10.6,71,'flat')),ease),
       (AUM-6,pose(g,b=1.6,bh=1.0,ln=.4,aN=(-30,-10),aF=(30,30)),ease),(AUM,pose(g,b=.4,bh=-1.2,ln=-1.0,aN=(-70,-90),aF=(66,88)),cepat),(MASUK-4,pose(g,b=.6,bh=-.8,ln=-.8,aN=(-66,-84),aF=(62,82)),ease),(MASUK+8,pose(g,b=1.4,bh=1.2,ln=.2,aN=(-34,-16),aF=(32,20)),ease),
       (PULANG-1,pose(g,b=6.6,bh=7.6,ln=.4,aN=(-40,-20),aF=(38,20)),ease),(PULANG+3,pose(g,b=1.0,bh=.4,ln=-.6,aN=(-80,-70),aF=(76,66),lN=(-5.6,66,'down'),lF=(6.0,64,'down')),cepat),(PULANG+10,pose(g,b=5.0,bh=6.0,ln=.8,aN=(-44,-20),aF=(38,18)),cepat),(HORMAT,pose(g,b=1.0,bh=.6,ln=0,**SILANG),ease),(HORMAT+4,pose(g,b=1.4,bh=1.4,ln=.2,**SILANG),ease),(HORMAT+13,pose(g,b=1.0,bh=.8,ln=0,**SILANG),ease),(T-1,pose(st,ln=0),ease)]
    dx=alur([(0,0,None),(11,0,None),(40,-4,lin),(LARI-3,-4,None),(CAKAR1,30,lin),(CAKAR2,46,lin),(DARAT,54,ease),(PULANG,54,None),(PULANG+9,0,lin),(T-1,0,None)]); dy=lambda t:lompat_y(t,LARI-3,CAKAR1+4,14)*(1 if t<CAKAR1 else 0)+(alur([(CAKAR1,-6.5,None),(CAKAR2-1,-27,cepat),(CAKAR2+1,-27,ease),(DARAT,0,berat)])(t) if CAKAR1<=t<DARAT else 0)+lompat_y(t,PULANG,PULANG+9,18)
    Pt=lambda t:track(K,t); nyala_=alur([(0,0,None),(12,0,None),(40,.75,ease),(BANGKIT+8,1,ease),(UCAP+10,.55,ease),(LARI,.6,ease),(DARAT,.35,ease),(MASUK,.3,ease),(MASUK+18,1,ease),(PULANG+6,.5,ease),(HORMAT+4,.8,ease),(T-6,0,ease),(T-1,0,None)])
    # roh: x tengah badan, arah, sikap
    lx=alur([(BANGKIT,30,None),(LARI-6,30,None),(CAKAR1,72,lin),(CAKAR2,100,lin),(DARAT+4,118,ease),(PUTAR+4,120,ease),(PUTAR+14,64,ease),(AUM-6,58,ease),(T,58,None)])
    ly=lambda t:lompat_y(t,LARI-4,CAKAR1-1,9)+lompat_y(t,CAKAR1,DARAT+1,26)
    def roh(t):
        """-> (sikap, x, y lantai, arah, muncul) atau None"""
        if t<BANGKIT or t>=MASUK+20: return None
        mun=min(1,(t-BANGKIT)/18) if t<MASUK else max(0,1-(t-MASUK)/18); ar=1; diam_=pose_diam(t,.9*max(0,math.sin(math.pi*min(1,max(0,(t-UCAP+6)/18)))) if t<LARI-10 else 0,ease((t-LARI+14)/9) if t<LARI else 0)
        if t<LARI-5: Q=diam_
        elif t<PUTAR+14:
            p=(t-LARI+5)/11.0; Q=campur(diam_,pose_lari(p%1),ease((t-LARI+5)/4))
            if PUTAR+1<=t: ar=-1
        else:
            r=ease((t-AUM+5)/5)*(1-ease((t-MASUK+3)/6)); Q=campur(pose_lari(((PUTAR+14-LARI+5)/11.0)%1),pose_diam(t,r),ease((t-PUTAR-14)/6))
        return Q,lx(t),72+ly(t),ar,mun
    A1,A2=(dx(CAKAR1)+68,46+dy(CAKAR1)),(dx(CAKAR2)+66,48+dy(CAKAR2))
    def dron_(i,t): x,y=(D1,D2)[i]; u=min(1,max(0,(t-1-i*2)/10)); k=1-(1-u)**2.4; return x+16*(1-k)+2*math.sin(t*.2+i*2),y-40*(1-k)+1.8*math.sin(t*.27+i)
    kn=[CAKAR1,CAKAR2]; rong=[]; bl,br=belah(DRON)
    for i,h in enumerate(kn): x,y=dron_(i,h); rong+=[(h,x-2,y-2,-.8,-1.8,bl,-11,34),(h,x+3,y+1,1.2,-.9,br,13,34)]+rongsok(h,x,y,i+50,5,.9,umur=(20,30))
    rong=Serpih(rong)
    sp=[fx.Sparks(70+i,9,50+dx(q),46,2.6,-10,80,[PT,UN,JT],(6,12),.10,q,.93,1,73) for i,(q,_) in enumerate(TB)]+[fx.Sparks(80+i,18,*dron_(i,h),3.4,0,120,[PT,UN,JT],(7,15),.14,h,.94,1,73) for i,h in enumerate(kn)]
    deb=fx.Puffs([(LARI-3,36,72,-1.8,.3,2.4,14),(LARI-2,24,72,-1.6,.3,2.4,14),(DARAT,100,72,-1.6,.35,2.4,14),(DARAT,122,72,1.4,.35,2.4,14),(PUTAR+2,130,72,1.4,.4,2.8,16),(PUTAR+4,126,72,1.2,.5,2.4,16),(PULANG,104,72,1.2,.3,2.0,12),(PULANG+9,46,72,-1.2,.3,1.9,10),(PULANG+9,64,72,1.2,.3,1.9,10)],DEBU)
    R=fx.random.Random(2); balik_=[(MASUK+R.random()*14,R.uniform(-34,34),R.uniform(26,70),R.uniform(9,15),R.uniform(34,66)) for _ in range(70)]       # titik roh yang mengalir pulang ke garis kostumnya
    def efek(t,P,un,ov,X,Y):
        for i,h in enumerate(kn):
            if 1+i*2<=t<h: x,y=dron_(i,t); dron(un,x,y,t,1.4*math.sin(t*.3+i),255,JG,t>10)
        for j,(q,i) in enumerate(TB):            # peluru diserap: riak ungu di kostumnya
            z=t-q; a=dron_(i,q-4); hx,hy=60+dx(q),46+(j%3-1)*6
            if -7<=z<-4: fx.disc(ov,a[0]-3,a[1]+2,1+.5*(z+7),A(JT))
            if -4<=z<0: peluru(ov,a[0]-3,a[1]+2,hx,hy,(z+4.6)/4.6,12,JT,JG)
            if 0<=z<3: kilat(ov,hx,hy,[6,4,2][z],PT)
            if 0<=z<8: lingkar(ov,hx-4,hy,2+2.0*z,A(UN,230-28*z),1,rasio=1.3)
        r=roh(t)
        if r:
            Q,x,yl,ar,mun=r; im=gambar_roh(Q,t,mun,1.0,ar); taruh_roh(un,im,x,ar,yl,.94)
            if LARI-3<=t<PUTAR+14:               # jejak larinya
                for j in (3,6):
                    b=roh(t-j)
                    if b and b[3]==ar: z={}; taruh_roh(z,gambar_roh(b[0],t-j,.42,1,b[3]),b[1],b[3],b[2],.34-.04*j); [un.setdefault(q,c) for q,c in z.items()]
            if t<BANGKIT+18:                     # cahaya naik dari lantai saat ia tersusun
                for i in range(12): z=((t*1.7+i*9)%30)/30; X_=x-34+i*6.2; un.setdefault((rnd(X_),rnd(72-44*z)),A(PT if i%3==0 else UN,230*(1-z)))
                fx.shock(un,x,72,34*min(1,(t-BANGKIT)/10),UN,170)
            if AUM<=t<MASUK-2:                   # auman
                q=t-AUM; hx,hy=x+(Q['kepala'][0]+8)*ar,yl+Q['kepala'][1]+3
                for j in range(4): rr=7+((q*2.8+j*11)%44); fx.ring(ov,hx,hy,rr,rr,A(PT if j%2 else UN,235*(1-rr/54)*min(1,q/3)*min(1,(MASUK-2-t)/4)),-44,40,w=2 if rr<20 else 1)
        if BANGKIT<=t<BANGKIT+4: fx.disc(un,54+X,50,[12,17,20,20][t-BANGKIT],A(PT if t<BANGKIT+2 else UN,[220,160,100,50][t-BANGKIT]))
        if BANGKIT<=t<BANGKIT+14: u=(t-BANGKIT)/14; rr=8+44*(1-(1-u)**2.2); lingkar(un,54+X,50,rr,A(PT,235*(1-u)),2 if u<.3 else 1); lingkar(un,54+X,50,max(1,rr-4),A(UN,210*(1-u))); fx.shock(un,54+X,72,rr*1.1,UN,220*(1-u))
        if LARI-1<=t<=CAKAR2: garis_laju(un,44+X,36+Y,66+Y,22,(170,150,220),t,7,6)
        for n,h in ((True,CAKAR1),(False,CAKAR2)):
            if h-3<=t<=h+1: pita(un,lambda q,n=n:(lambda Q:(th(Q,n)[0]+dx(q),th(Q,n)[1]+dy(q)))(Pt(q)),t,3.0,CAKAR,220)
        for i,h in enumerate(kn):
            x,y=dron_(i,h); bekas(ov,x-13,y-15,x+11,y+14,t-h+1,13,-5 if i==0 else 5)
            if h<=t<h+4: kilat(ov,x,y,[11,8,5,2][t-h],PT)
            ledakan(ov,un,t-h-3,x,y,.55,73,i+4,(UG,UT,UN,PT),False)
        if DARAT<=t<DARAT+12: u=(t-DARAT)/12; fx.shock(un,56+X,72,8+34*(1-(1-u)**2),PT,230*(1-u)); fx.shock(un,56+X,72,5+22*(1-(1-u)**2),UN,200*(1-u),gap=5,seed=6)
        if MASUK-2<=t<PULANG:                    # roh mengalir masuk
            for t0,a,b,L,c in balik_:
                q=t-t0
                if 0<=q<L:
                    u=ease(q/L); x0,y0=lx(MASUK)+a,b; x1,y1=54+X+(a*.12),c; k=math.sin(math.pi*u)*7*(1 if a>0 else -1); xx,yy=x0+(x1-x0)*u,y0+(y1-y0)*u-abs(k); ov[(rnd(xx),rnd(yy))]=A(PT if u>.6 else UN,250); un.setdefault((rnd(xx-(x1-x0)/L),rnd(yy-(y1-y0)/L)),A(UT,190))
            if t>=MASUK+6: k=min(1,(t-MASUK-6)/10); fx.ring(un,55+X,50,30*(1-k)+9,30*(1-k)+9,A(UN,200*k),gap=lambda d:(d+t*11)%50<18)
        if MASUK+18<=t<MASUK+30: u=(t-MASUK-18)/12; lingkar(un,55+X,50,8+30*(1-(1-u)**2),A(PT,230*(1-u)),2 if u<.3 else 1); fx.shock(un,55+X,72,8+36*(1-(1-u)**2),UN,210*(1-u))
        if HORMAT<=t<HORMAT+9: u=(t-HORMAT)/9; kilat(ov,59,50,max(1,int(7*(1-u))),PT); lingkar(un,56,50,6+20*(1-(1-u)**2),A(UN,210*(1-u)),1)
        for q,c in deb.at(t).items(): un.setdefault(q,c)
        for q,c in rong.at(t).items(): ov.setdefault(q,c)
        for s in sp:
            for q,c in s.at(t).items(): ov.setdefault(q,c)
    def gbr(P,t): P=hidup(P,t,min(1,t/8,max(0,(T-9-t)/9)),18,.6) if abs(dy(t))<.01 else P; return gambar_panther(P,nyala_(t),t)
    rakit(S,'kisah',K,T,gbr,efek,dx,dy,saat=dict(ucap=BANGKIT+14,bangkit=BANGKIT,cakar1=CAKAR1,cakar2=CAKAR2,darat=DARAT,aum=AUM+1,masuk=MASUK+18))
    pudar_tepi(S)
if __name__=='__main__': S=Aksi('panther'); kisah(S); periksa(S)
