"""Falcon: jurus = sayap terbuka, putaran tebas, hantaman angin, lalu drone menembak; gaya = meregangkan sayap, drone hinggap di lengan."""
from aksi import *
from aksi_udara import udara
import falcon as m
PR=(248,37,76); PG=(127,15,45); PB=(151,159,178); PC=(76,85,102); PT=(236,240,248); SN=(255,96,112)
def sayap(P,on,of,sn=lambda k:0,sf=lambda k:0): return m.wing(P,m.OL,m.FL,on,sn,1),m.wing(P,m.OR,m.FR,of,sf,1)
def ujung(P,O,F,op,sw,side=1):
    """ujung sayap (utk jejak): sama dengan rumus m.wing pada ruas terakhir"""
    b=rnd(P['b']); (A0,S0),(A1,S1)=m.angs(O[1]),m.angs(F[1]); A=[];S=[]
    for k in range(8): q=op(k); A.append(A1[k]+(A0[k]-A1[k])*q+math.radians(sw(k))*side); S.append(S1[k]+(S0[k]-S1[k])*max(0,min(1,q)))
    r=(F[1][0][0]*(1-op(0))+O[1][0][0]*op(0),F[1][0][1]*(1-op(0))+O[1][0][1]*op(0)); return m.chain((r[0],r[1]+b),A,S)[-1]
def tangan(P,n):
    b=rnd(P['b']); sh=(48.0-.7*P['tw'],46.4+b) if n else (60.4+.5*P['tw'],46.4+b); _,w=m.armN.joints(sh,*P['aN' if n else 'aF']); a=math.radians(P['aN' if n else 'aF'][1]); return w[0]+math.sin(a)*2,w[1]+math.cos(a)*2
def diam_d(p): return 1.2*math.sin(2*math.pi*p),1.5+1.5*math.sin(2*math.pi*(p+.2))
def goyang(p): return (lambda k:-.9*(k/7)*math.sin(2*math.pi*(p-.05*k))),(lambda k:.63*(k/7)*math.sin(2*math.pi*(p-.05*k)))
BD=seal(Frame(m.h).put(m.DRONE)).px; DX0=(min(x for x,_ in BD)+max(x for x,_ in BD))/2; DY0=(min(y for _,y in BD)+max(y for _,y in BD))/2
def drone_di(x,y,arah=1,miring=0):
    """drone asli dipindah utuh ke pusat (x,y); arah -1 = cermin; miring = kolom digeser"""
    o={}
    for (a,b),c in BD.items(): u=(a-DX0)*arah; o[(rnd(x+u),rnd(y+(b-DY0)+miring*u/8))]=c
    return o
def gambar(P,wn,wf,dr,depan=False):
    f=m.draw(P,wn,wf,None if depan else dr)
    if depan and dr: f.put(dr)
    return f
def jurus(S):
    st=S.st; T=128; w=pose(st,lN=(-6.8,71,'flat'),lF=(6.4,71,'flat')); pg=alur([(0,0,None),(T-1,3,lin)])
    K=[(0,st,None),(6,pose(w,b=3.6,bh=4.2,aN=(-26,-6),aF=(24,30)),ease),(9,pose(w,b=4.0,bh=4.6,aN=(-20,4),aF=(20,34)),ease),(13,pose(w,b=.4,bh=0,aN=(-78,-86),aF=(78,88)),cepat),(17,pose(w,b=2.2,bh=2.6,aN=(-84,-92),aF=(82,92)),ease),
       (28,pose(w,b=2.4,bh=2.8,aN=(-84,-92),aF=(82,92)),ease),(34,pose(w,b=6.6,bh=7.6,aN=(-50,-30),aF=(46,40)),ease),(38,pose(w,b=0,bh=-.8,aN=(-118,-140),aF=(116,140),lN=(-5.0,66,'down'),lF=(4.6,64,'down')),cepat),(46,pose(w,b=-.4,bh=-1.2,aN=(-126,-150),aF=(124,150),lN=(-4.0,62,'down'),lF=(5.0,59,'down')),ease),
       (51,pose(w,b=5.4,bh=6.4,aN=(-40,-30),aF=(40,34)),berat),(60,pose(w,b=5.0,bh=5.8,aN=(-38,-26),aF=(38,32)),ease),(68,pose(w,b=1.0,bh=1.0,aN=(-20,-6),aF=(96,104)),ease),(74,pose(w,b=.8,bh=.6,aN=(-18,-4),aF=(92,96)),ease),(98,pose(w,b=.8,bh=.6,aN=(-18,-4),aF=(92,96)),ease),
       (110,pose(st,b=.4,bh=.4,aN=(-12,2),aF=(20,30)),ease),(127,st,ease)]
    buka=lambda t:0 if t<9 else 1-fall1_(t-9-0,.55) if t<100 else 0
    def op(t):      # terbuka seperti pegas sejak t=9, terlipat lagi sejak t=100
        def f(k):
            if t<9: return -.06*ease(t/6)
            a=1-m.fall(t-9-.3*k,.62,.62)
            if t>=100: a=m.fall(t-100-.6*k,.34,.86)*(1-ease((t-116)/10))
            return max(-.1,min(1.12,a))
        return f
    ay=alur([(0,0,None),(28,0,None),(34,24,ease),(39,-34,cepat),(46,34,ease),(51,-42,berat),(58,-32,ease),(68,4,ease),(80,-3,ease),(92,4,ease),(100,0,ease)])
    def sw(t):
        gn,gf=goyang(pg(t)); a=ay(t); z=lambda k:a*(.35+.65*k/7); return (lambda k:gn(k)-z(k)),(lambda k:gf(k)+z(k))
    dy=lambda t:lompat_y(t,36,51,20); putar_=lambda t:math.cos(2*math.pi*(t-18)/10) if 18<=t<28 else 1
    TB=[80,85,90]; TG_=[(150,66),(164,60),(178,67)]; HX,HY=37.0,20.0
    def drp(t):     # lintasan drone: dari atas bahu, melesat ke depan, melayang menembak, pulang
        p=diam_d(pg(t)); a=(DX0+p[0],DY0+p[1]); b=(100+3*math.sin(t*.5),18+2*math.sin(t*.8))
        if t<66: return a
        if t<78: u=ease((t-66)/12); return a[0]+(b[0]-a[0])*u,a[1]+(b[1]-a[1])*u-10*math.sin(math.pi*u)
        if t<98: q=next((x for x in TB if 0<=t-x<3),None); return b[0]-(3-(t-q) if q is not None else 0),b[1]
        if t<116: u=ease((t-98)/18); return b[0]+(a[0]-b[0])*u,b[1]+(a[1]-b[1])*u-16*math.sin(math.pi*u)
        return a
    def gbr(P,t):
        on=op(t); sn,sf=sw(t); wn,wf=sayap(P,on,on,sn,sf); x,y=drp(t); vx=drp(min(T-1,t+1))[0]-drp(max(0,t-1))[0]; dr=None if 66<=t<116 or 18<=t<28 else drone_di(x,y)
        im=gambar(P,wn,wf,dr).rgba(); k=putar_(t); return pusing(im,55,k) if k<1 else im
    deb=fx.Puffs([(37,44,72,-1.8,.3,2.6,15),(37,64,72,1.8,.3,2.6,15)]+[(51+i%2,55+(-1)**i*(5+i*4),72,(-1)**i*(1.6+.35*i),.4+.1*i,2.8,17+i) for i in range(6)],DEBU)
    sp=[fx.Sparks(3+i,14,x,y,3.0,-110,70,[PT,SN,PR],(7,14),.16,q+2,.94,1,73) for i,(q,(x,y)) in enumerate(zip(TB,TG_))]
    def efek(t,P,un,ov,X,Y):
        if 10<=t<16:      # hembusan saat sayap terbuka
            q=t-10
            for s in (-1,1):
                for i in range(4): garis_laju(un,55+s*(30+q*3),28+i*9,31+i*9,10,PT,t+i,1,i+1,-s)
        if 18<=t<28:      # drone tidak ikut berputar
            x,y=drp(t); un.update({q:(*m.h.P[c],255) for q,c in drone_di(x,y).items()})
        if 18<=t<32:      # tebasan melingkar: elips tipis setinggi sayap
            q=t-18; a1=-90+36*min(q,11)
            for r,c,w_ in ((46,PT,1),(44,PR,2),(41,PB,1)):
                n=200
                for i in range(n):
                    u=i/n; th=math.radians(a1-300*(1-u)); al=235*u**1.4*(1 if q<9 else max(0,1-(q-9)/5))
                    if th<math.radians(-90): continue
                    x,y=55+r*math.cos(th),46+r*.24*math.sin(th); o=ov if math.sin(th)>0 else un
                    for j in range(w_): o[(rnd(x),rnd(y)+j)]=A(c,al)
        if 45<=t<=53:
            for O,F,side in ((m.OL,m.FL,0),(m.OR,m.FR,1)):
                pita(un,lambda q:(lambda z:(z[0],z[1]+dy(q)))(ujung(track(K,q),O,F,op(q),sw(q)[side])),t,4,[(-2,PC),(-1,PB),(0,PT),(1,PR),(2,PG)],215)
        if t>=51:
            q=t-51
            if q<18:
                u=q/18
                for s in (-1,1):       # dua gulungan angin merayap di lantai
                    x=55+s*(16+78*(1-(1-u)**1.8))
                    for j in range(3): fx.ring(un,x-s*j*5,66-j*1.5,7-j*1.6+3*u,7-j*1.4+2*u,A(PT if j==0 else PB,230*(1-u)),0,360,gap=lambda d,j=j:(d*s+q*22+j*50)%360<150)
                fx.shock(un,55,72,10+60*(1-(1-u)**2),PT,235*(1-u)); fx.shock(un,55,72,6+44*(1-(1-u)**2),PR,200*(1-u),gap=5,seed=4)
        if 66<=t<116:
            x,y=drp(t); a=drp(t-1); vx=x-a[0]; mir=max(-2.4,min(2.4,vx*.45)); 
            for (X_,Y_),c in drone_di(x,y,1 if t<100 else -1,mir if t<100 else -mir).items(): ov[(X_,Y_)]=(*m.h.P[c],255)
            if abs(vx)>2: pita(un,lambda q:(drp(q)[0]-8*(1 if vx>0 else -1),drp(q)[1]),t,4,[(-2,PB),(0,PT),(2,PR)],170)
            for q,(tx,ty) in zip(TB,TG_):
                z=t-q
                if -3<=z<0: fx.disc(ov,x+9,y+4,1.4+z*.3+1,A(SN,220))
                if 0<=z<4:
                    x0,y0=x+9,y+4; u=min(1,(z+1)/2)
                    for w_,c in ((1,SN),(0,PT)):
                        for j in range(-w_,w_+1): fx.line(ov,x0,y0+j,x0+(tx-x0)*u,y0+(ty-y0)*u+j,A(c,255 if z<2 else 255-90*(z-1)))
                if 2<=z<8: kilat(ov,tx,ty,[8,7,5,3,2,1][z-2],SN); lingkar(ov,tx,ty,2+3*(z-2),A(PT,230-36*(z-2)),1)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for s in sp:
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit(S,'jurus',K,T,gbr,efek,None,dy,saat=dict(tebas=20,hantam=51,laser1=81,laser2=86,laser3=91))
def serang(S):
    """serangan cepat: melompat, sayap terbuka, lalu satu kepakan melempar bilah angin ke depan"""
    st=S.st; T=42; w=pose(st,lN=(-6.8,71,'flat'),lF=(6.4,71,'flat')); pg=alur([(0,0,None),(T-1,1,lin)]); TK=16
    K=[(0,st,None),(6,pose(w,b=4.6,bh=5.4,aN=(-34,-10),aF=(30,36)),ease),(11,pose(w,b=.2,bh=-.6,aN=(-112,-134),aF=(110,134),lN=(-5.0,67,'down'),lF=(4.8,64,'down')),cepat),(14,pose(w,b=.2,bh=-.4,aN=(-118,-140),aF=(116,140),lN=(-4.4,66,'down'),lF=(5.2,63,'down')),ease),
       (TK+1,pose(w,b=3.8,bh=4.6,ln=0,aN=(-30,-20),aF=(34,26)),cepat),(23,pose(w,b=3.2,bh=3.8,aN=(-28,-16),aF=(32,26)),ease),(33,pose(st,b=.8,bh=.8,aN=(-14,-2),aF=(18,28)),ease),(41,st,ease)]
    def op(t):
        def f(k):
            if t<7: return -.06*ease(t/6)
            a=1-m.fall(t-7-.25*k,.8,.62)
            if t>=24: a=m.fall(t-24-.5*k,.40,.86)*(1-ease((t-34)/6))
            return max(-.1,min(1.12,a))
        return f
    ay=alur([(0,0,None),(7,0,None),(13,32,ease),(TK+1,-46,cepat),(23,-26,ease),(29,0,ease)]); dy=lambda t:lompat_y(t,7,TK+1,11)
    def sw(t):
        gn,gf=goyang(pg(t)); a=ay(t); z=lambda k:a*(.35+.65*k/7); return (lambda k:gn(k)-z(k)),(lambda k:gf(k)+z(k))
    def gbr(P,t):
        on=op(t); sn,sf=sw(t); wn,wf=sayap(P,on,on,sn,sf); p=diam_d(pg(t)); return gambar(P,wn,wf,drone_di(DX0+p[0],DY0+p[1]))
    deb=fx.Puffs([(7,44,72,-1.6,.3,2.2,12),(7,64,72,1.6,.3,2.2,12)]+[(TK+1,55+s*7,72,s*2.2,.4,2.6,15) for s in(-1,1)]+[(TK+2,55+s*12,72,s*2.6,.3,2.2,15) for s in(-1,1)],DEBU); sp=fx.Sparks(6,16,142,50,2.8,0,120,[PT,SN,PR],(7,13),.10,TK+8,.94,1,73)
    def efek(t,P,un,ov,X,Y):
        if 8<=t<13:
            for s in (-1,1):
                for i in range(3): garis_laju(un,55+s*(28+(t-8)*3),28+i*9,31+i*9,8,PT,t+i,1,i+1,-s)
        if 13<=t<=TK+2:
            for O,F,side in ((m.OL,m.FL,0),(m.OR,m.FR,1)): pita(un,lambda q:(lambda z:(z[0],z[1]+dy(q)))(ujung(track(K,q),O,F,op(q),sw(q)[side])),t,3.5,[(-2,PC),(-1,PB),(0,PT),(1,PR),(2,PG)],215)
        q=t-TK
        if 0<=q<9:       # bilah angin: sabit berlapis yang makin lebar
            x=66+q*9.6; r=10+q*1.1; al=255*(1 if q<5 else 1-(q-5)/4)
            for j,(c,w_) in enumerate(((PT,2),(PR,1),(PB,1),(PC,1))): fx.ring(ov,x-j*3-2,50,r*.46,r-j*1.4,A(c,al*(1-j*.18)),-74,74,w=w_)
            for i in range(5): garis_laju(ov,x-6,42+i*4,44+i*4,16,PT if i%2 else PB,t+i,1,i+1)
        if 8<=q<12: kilat(ov,142,50,[8,6,4,2][q-8],PT)
        if 1<=q<11: u=(q-1)/10; fx.shock(un,55,72,8+30*(1-(1-u)**2),PT,220*(1-u))
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for z,c in sp.at(t).items(): ov.setdefault(z,c)
    rakit(S,'serang',K,T,gbr,efek,None,dy,saat=dict(kibas=TK))
def fall1_(q,w): return m.fall(q,w,.62)
def gaya(S):
    st=S.st; T=132; pg=alur([(0,0,None),(T-1,3,lin)])
    K=[(0,st,None),(14,pose(st,b=.4,bh=-.4,aN=(-60,-70),aF=(12,18)),ease),(24,pose(st,b=.2,bh=-.8,aN=(-66,-76),aF=(12,18)),ease),(34,pose(st,b=.4,bh=-.4,aN=(-16,-4),aF=(62,74)),ease),(44,pose(st,b=.2,bh=-.8,aN=(-14,-2),aF=(66,78)),ease),
       (54,pose(st,b=1.0,bh=1.0,aN=(-10,2),aF=(40,96)),ease),(64,pose(st,b=.6,bh=.6,aF=(56,98)),ease),(72,pose(st,b=.6,bh=.6,aF=(58,98)),ease),(75,pose(st,b=2.0,bh=2.0,aF=(48,92)),cepat),(82,pose(st,b=1.0,bh=.8,aF=(54,96)),ease),(104,pose(st,b=1.0,bh=.8,aF=(54,96)),ease),(108,pose(st,b=.2,bh=-.2,aF=(66,108)),cepat),(118,pose(st,b=.6,bh=.6,aF=(20,30)),ease),(131,st,ease)]
    def op1(t,t0,t1):
        def f(k):
            a=ease((t-t0-.6*k)/14) if t<t1 else 1-ease((t-t1-.5*k)/10); g=.05*math.sin(t*2.1+k)*(1 if t0+12<t<t1 else 0); return a+g*(k/7)
        return f
    TH=74       # drone hinggap
    def hinggap(t): x,y=tangan(track(K,t),False); return x-1,y-6.4
    def drp(t):
        p=diam_d(pg(t)); a=(DX0+p[0],DY0+p[1])
        if t<46: return (*a,0)
        if t<TH:      # satu putaran mengelilingi badan lalu turun ke lengan
            u=(t-46)/(TH-46); e=ease(u); h_=hinggap(t); th=math.pi*(-.80)+2*math.pi*1.12*e; cx=(56+34*math.cos(th),26+9*math.sin(th)); k1=ease(min(1,u/.22)); k2=ease((u-.78)/.22); x,y=a[0]+(cx[0]-a[0])*k1,a[1]+(cx[1]-a[1])*k1; return x+(h_[0]-x)*k2,y+(h_[1]-y)*k2,math.sin(th)
        if t<106: return (*hinggap(t),1)
        u=ease((t-106)/20); h_=hinggap(106); return h_[0]+(a[0]-h_[0])*u,h_[1]+(a[1]-h_[1])*u-9*math.sin(math.pi*u),1 if u<.4 else 0
    def gbr(P,t):
        gn,gf=goyang(pg(t)); wn,wf=sayap(P,op1(t,4,28),op1(t,24,48),gn,gf); x,y,z=drp(t); a=drp(max(0,t-1)); vx=x-a[0] if 46<=t<126 else 0; arah=-1 if vx<-.3 and t<106 or t>=112 and vx<-.3 else 1
        dr=drone_di(x,y,arah,max(-2,min(2,vx*.4))*arah); return gambar(P,wn,wf,dr,z>0)
    def efek(t,P,un,ov,X,Y):
        x,y,z=drp(t)
        if TH<=t<TH+5: q=t-TH; lingkar(ov,x,y+4,2+2*q,A(PT,220-44*q),1)
        if 84<=t<104 and (t//5)%2==0: kilat(ov,x+8,y+1,2,SN)          # lampu drone berkedip: laporan masuk
        if 106<=t<111: garis_laju(un,x,y-2,y+4,9,PT,t,3,2,1)
    rakit(S,'gaya',K,T,gbr,efek)
def buat():
    from kisah_falcon import kisah
    S=Aksi('falcon'); serang(S); udara(S); jurus(S); gaya(S); kisah(S); return S
if __name__=='__main__':
    S=buat(); lihat(S,'jurus',[0,6,10,12,15,18,20,22,24,26,29,34,38,43,47,49,51,53,57,62,68,72,77,81,83,86,92,98,103,108,114,122],k=3,cols=6); lihat(S,'gaya',[0,8,14,20,27,33,40,46,50,54,58,62,67,71,74,78,86,96,106,110,116,122],k=4,cols=8)
