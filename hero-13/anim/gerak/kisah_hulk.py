"""Hulk: menangkap bongkah batu yang jatuh, meremasnya sampai hancur, meraung, memukuli lantai, melompat keluar dari layar, lalu jatuh seperti meteor sampai lantainya mencuat."""
from kisah import *
from aksi_hulk import *
from aksi_hulk import m
T=224; TANGKAP,REMUK,RAUNG_,UCAP,LOMPAT,JATUH=22,48,58,62,112,144
PK=[82,88,94,100]                                          # pukulan ke lantai, bergantian
NH=[(28,38,39),(60,72,92),(92,108,130),(131,155,168),(176,198,206)]
BB=batu(31,20,17,12,NH); KB=[batu(90+i,r,r*.8,7,NH) for i,r in enumerate((8,6.5,5,4,3.2,7,4.4))]
KR=[batu(110+i,r,r*.8,6,NH,False) for i,r in enumerate((2.4,1.8,2.8,1.5))]
def bahunya(P,n): ln=P['ln']; b=rnd(P['b']); return (43.6-1.3*P['tw']+ln*.9,37+b) if n else (65.6+.9*P['tw']+ln*.9,38+b)
def kepalan(P,n):
    _,w=(m.armN if n else m.armF).joints(bahunya(P,n),*P['aN' if n else 'aF']); a=math.radians(P['aN' if n else 'aF'][1]); return w[0]+math.sin(a)*4,w[1]+math.cos(a)*4
def taring(o,x,h,w,s,seed,a=255):
    """pecahan lantai yang mencuat miring keluar"""
    if h<1: return o
    R=fx.random.Random(seed); mir=s*h*R.uniform(.25,.5)
    for j in range(int(h)+1):
        u=j/h; L=w*(1-u)**.8; cx=x+mir*u; l,r=rnd(cx-L),rnd(cx+L)
        for X in range(l,r+1): c=NH[0] if X in(l,r) or j>=int(h) else NH[4] if X<cx-L*.2 else NH[2] if X<cx+L*.4 else NH[1]; o[(X,70-j)]=A(c,a)
    return o
def kisah(S):
    st=S.st; w=pose(st,lN=(-15.4,70,'flat'),lF=(11.0,70,'flat'),fd=0,ln=0); ats=dict(aN=(-160,-186),aF=(160,184)); 
    K=[(0,pose(st,fd=0,ln=0),None),(6,pose(w,b=1.4,bh=-.6,ln=-1.2,aN=(-60,-6),aF=(24,80),hx=-.6),ease),(13,pose(w,b=2.2,bh=-.8,ln=-1.8,aN=(-110,-130),aF=(108,128),hx=-.8),ease),(TANGKAP-2,pose(w,b=0,bh=-2.0,ln=-.4,**ats),cepat),(TANGKAP,pose(w,b=1.0,bh=-.6,ln=0,**ats),lin),
       (TANGKAP+3,pose(w,b=8.4,bh=9.4,ln=.6,aN=(-140,-196),aF=(140,196),lN=(-16.6,70,'flat'),lF=(12.4,70,'flat')),cepat),(31,pose(w,b=6.6,bh=6.0,ln=.4,aN=(-146,-194),aF=(146,194)),ease),(38,pose(w,b=2.0,bh=1.0,ln=0,aN=(-156,-190),aF=(156,190)),ease),(REMUK-3,pose(w,b=2.4,bh=.6,ln=-.2,aN=(-152,-206),aF=(152,206),hx=.4),ease),
       (REMUK,pose(w,b=2.0,bh=2.6,ln=.4,aN=(-158,-232),aF=(158,232),hx=.6),cepat),(REMUK+5,pose(w,b=4.4,bh=5.4,ln=1.2,aN=(-60,20),aF=(40,90)),ease),(RAUNG_,pose(w,b=-1.2,bh=-2.6,ln=-1.6,aN=(-92,-168),aF=(96,166),hx=.4),cepat),(72,pose(w,b=-.8,bh=-2.0,ln=-1.4,aN=(-90,-166),aF=(94,164),hx=.6),ease),
       (PK[0]-4,pose(w,b=3.4,bh=3.6,ln=1.0,aN=(-150,-180),aF=(60,40)),ease)]
    for i,q in enumerate(PK):
        n=i%2==0; k=1+.12*i; bawah,naik=dict(b=11.0+.5*i,bh=13.0+.6*i,ln=5.0),dict(b=6.0,bh=6.4,ln=2.0); K+=[(q,pose(w,**bawah,aN=(48,26) if n else (-140,-170),aF=(140,168) if n else (30,8),hx=1.4,lN=(-17.0,70,'up1'),lF=(12.6,70,'flat')),berat)]
        if i<3: K+=[(q+3,pose(w,**naik,aN=(-30,10) if n else (-156,-186),aF=(154,180) if n else (30,40),hx=1.0,lN=(-17.0,70,'up1'),lF=(12.6,70,'flat')),ease)]
    K+=[(PK[3]+4,pose(w,b=9.6,bh=11.4,ln=3.0,aN=(-50,-20),aF=(50,30)),ease),(LOMPAT-2,pose(w,b=12.4,bh=15.0,ln=2.4,aN=(-70,-40),aF=(60,40)),ease),(LOMPAT+1,pose(w,b=-1.6,bh=-3.0,ln=0,aN=(-164,-182),aF=(164,180),lN=(-12.0,67,'down'),lF=(7.0,66,'down')),cepat),(LOMPAT+10,pose(w,b=-1.0,bh=-2.0,ln=0,aN=(-168,-188),aF=(168,186),lN=(-11.0,64,'down'),lF=(8.6,61,'down')),ease),
        (JATUH-8,pose(w,b=-.6,bh=-1.0,ln=3.4,aN=(-170,-192),aF=(170,190),lN=(-13.0,60,'down'),lF=(6.0,58,'down')),ease),(JATUH-2,pose(w,b=-.6,bh=-1.0,ln=4.0,aN=(-172,-194),aF=(172,192),lN=(-13.0,61,'down'),lF=(6.0,59,'down')),ease),(JATUH,pose(w,b=13.4,bh=16.0,ln=6.0,aN=(48,30),aF=(30,10),hx=1.8,lN=(-17.4,70,'up1'),lF=(13.0,70,'flat')),lin),
        (JATUH+14,pose(w,b=12.8,bh=15.0,ln=5.6,aN=(46,28),aF=(28,8),hx=1.6,lN=(-17.4,70,'up1'),lF=(13.0,70,'flat')),ease),(174,pose(w,b=4.0,bh=4.8,ln=1.6,aN=(-40,0),aF=(26,60),hx=.6),ease),(182,pose(w,b=1.0,bh=-.4,ln=-.8,aN=(-50,14),aF=(20,84),hx=-.4),ease),(190,pose(w,b=1.4,bh=1.8,ln=.6,aN=(-44,20),aF=(18,88),hx=.8),cepat),(200,pose(w,b=1.0,bh=.8,ln=.2,aN=(-54,8),aF=(16,84),hx=.2),ease),(T-1,pose(st,fd=0,ln=0),ease)]
    def Pt(t):
        P=dict(track(K,t)); g=0
        if TANGKAP<=t<REMUK: g=.5+.5*ease((t-38)/8)
        if RAUNG_<=t<74: g=.6
        if g: a,b=getar(t,g,2); P['b']+=b*.6; P['bh']+=b*.9; P['ln']+=a*.5
        if 172<=t<204: k=min(1,(t-172)/6,(204-t)/6); s=math.sin(2*math.pi*(t-172)/15); P['b']+=.9*s*k; P['bh']+=1.4*s*k
        return P
    P_=[Pt(t) for t in range(T)]
    dy=lambda t:0 if t<=LOMPAT-1 or t>=JATUH else -(t-LOMPAT+1)*15.5+.18*(t-LOMPAT+1)**2 if t<JATUH-16 else -(JATUH-t)**1.12*17.0
    def batunya(t):
        """pusat bongkah: jatuh, lalu bertumpu di kedua kepalannya"""
        P=P_[max(TANGKAP,min(REMUK-1,int(t)))]; a,b=kepalan(P,True),kepalan(P,False); x,y=(a[0]+b[0])/2,(a[1]+b[1])/2-13.5
        if t<TANGKAP: u=t-6; u=u/(TANGKAP-6); return x,-106+(y+106)*u**1.8
        j=getar(t,.3+1.0*ease((t-36)/10),9); return x+j[0],y+j[1]
    BX2,BY2=batunya(REMUK-1); P0=[(196,202,190),(150,158,150),(104,112,108)]
    pec=Serpih([(REMUK,BX2+math.cos(i*.9)*9,BY2+math.sin(i*.9)*7,math.cos(i*.9)*1.5,math.sin(i*.9)*1.3-1.4,KB[i%7],(-1)**i*(7+i),44+i) for i in range(9)]+[(REMUK,BX2+math.cos(i*.52)*10,BY2+math.sin(i*.52)*8,math.cos(i*.52)*2.5,math.sin(i*.52)*1.8-1.6,KR[i%4],(-1)**i*16,30+i) for i in range(14)],g=.26,lantai=70)
    R=fx.random.Random(3); butir=Serpih([(t,(batunya(t)[0] if t<REMUK else 60)+R.uniform(-15,15),batunya(t)[1]+12,R.uniform(-.4,.4),R.uniform(-.2,.4),KR[R.randrange(4)] if R.random()<.5 else {(0,0):NH[3]},R.uniform(-12,12),22) for t in [TANGKAP+R.randrange(6) for _ in range(7)]+[34+R.randrange(14) for _ in range(12)]]
                 +[(q+R.random()*2,(74 if i%2==0 else 80)+R.uniform(-8,10),69,R.uniform(-1.5,1.6),R.uniform(-3.4,-1.4),KR[R.randrange(4)],R.uniform(-16,16),26) for i,q in enumerate(PK) for _ in range(7)],g=.26,lantai=70)
    XH=72; bat=Serpih([(JATUH+R.random()*2,XH+R.uniform(-14,14),67,R.uniform(-2.3,2.3),R.uniform(-5.4,-2.2),KB[i%7] if i<7 else KR[i%4],R.uniform(-15,15),R.uniform(38,54)) for i in range(22)],g=.24,lantai=70)
    deb=fx.Puffs([(TANGKAP+1,42,69,-1.6,.3,2.6,14),(TANGKAP+1,74,69,1.6,.3,2.6,14)]+[(REMUK+i%2,BX2+math.cos(i)*13,BY2+math.sin(i)*9,math.cos(i)*1.4,-math.sin(i)*1.1+.2,3.0,17) for i in range(8)]+[(q,(74 if i%2==0 else 80)+(-1)**j*5,69,(-1)**j*(1.3+.2*i),.4,2.4+.2*i,14) for i,q in enumerate(PK) for j in range(2)]
                 +[(LOMPAT+i%2,58+(-1)**i*(8+i*3),69,(-1)**i*(1.4+.2*i),.4+.08*i,3.0,20) for i in range(7)]+[(JATUH+i%4,XH+(-1)**i*(6+i*3.4),69,(-1)**i*(1.3+.24*i),.6+.13*i,3.4+.3*(i%3),22+i) for i in range(11)],P0)
    uap=fx.Puffs([(q+j,72+j,36,1.3,.10,1.1,9) for q in (186,199) for j in range(3)],[(226,232,226),(196,206,200),(166,176,170)])
    TR=[(s*(x+(3 if s<0 else 0)),JATUH+1+x*.12,h*(.86 if s<0 else 1),l,s,i) for s in (-1,1) for i,(x,h,l) in enumerate(((15,13,5.0),(24,21,7.4),(35,11,5.2),(44,15,6.0),(56,7,4.2)))]         # taring lantai: jarak, saat, tinggi, lebar, arah
    def efek(t,P,un,ov,X,Y):
        if 4<=t<TANGKAP: k=min(1,(t-4)/16); bayang(un,58,22*k,120*k,71)
        if 6<=t<REMUK:
            x,y=batunya(t); k=ease((t-34)/13) if t>34 else 0; tempel(un if t>=TANGKAP-1 else ov,BB,x,y)
            if k>0:                              # retakan yang menjalar di bongkahnya
                Rr=fx.random.Random(6)
                for j in range(6):
                    a=j*1.05+.3; px,py=x,y+2
                    for i in range(int(9*k)):
                        nx,ny=px+math.cos(a)*2+Rr.uniform(-1,1),py+math.sin(a)*1.7+Rr.uniform(-1,1)
                        if (rnd(nx-x),rnd(ny-y)) not in BB: break
                        fx.line(un,px,py,nx,ny,A(NH[0] if j%2 else (226,240,214))); px,py=nx,ny
        if TANGKAP<=t<TANGKAP+4: x,y=batunya(t); kilat(ov,x,y+15,[14,11,7,3][t-TANGKAP],ANGIN)
        if TANGKAP<=t<TANGKAP+12: u=(t-TANGKAP)/12; fx.shock(un,58,70,14+36*(1-(1-u)**2),ANGIN,235*(1-u)); fx.shock(un,58,70,9+24*(1-(1-u)**2),HJ,190*(1-u),gap=5,seed=3)
        if REMUK<=t<REMUK+4: kilat(ov,BX2,BY2,[17,14,9,4][t-REMUK],ANGIN)
        if REMUK<=t<REMUK+11: u=(t-REMUK)/11; lingkar(un,BX2,BY2,10+32*(1-(1-u)**2),A(ANGIN,235*(1-u)),2 if u<.3 else 1)
        if RAUNG_<=t<76:                         # raungan
            q=t-RAUNG_
            for j in range(4): r=8+((q*2.6+j*11)%44); fx.ring(un,64,30,r,r,A(ANGIN,230*(1-r/54)*min(1,q/3)*min(1,(76-t)/5)),-46,38,w=2 if r<20 else 1)
        for i,q in enumerate(PK):
            z=t-q; x=74 if i%2==0 else 80
            if 0<=z<3: kilat(ov,x,67,[13+i,9,5][z],ANGIN)
            if 0<=z<11: u=z/11; r=8+(26+5*i)*(1-(1-u)**2); fx.shock(un,x,70,r,ANGIN,240*(1-u)); fx.shock(un,x,70,r*.66,HJ,200*(1-u),gap=4,seed=i)
            if q-2<=t<=q+1: pita(un,lambda s,n=i%2==0:kepalan(track(K,s),n),t,3,[(-5,HT_),(-3,HJ),(0,ANGIN),(3,HJ),(5,HT_)],200)
        if PK[0]<=t<JATUH: k=sum(t>=q for q in PK)/4*min(1,(t-PK[0]+1)/3); retak(un,77,70,5,24*k*(1 if t<130 else (JATUH-t)/14 if t>130 else 1),1) if t<140 else None
        if LOMPAT<=t<LOMPAT+7:                   # tolakan lompatannya
            u=(t-LOMPAT)/7
            for i in range(7): X_=44+i*5; L=22*(1-u)+4; fx.line(un,X_,70-i%3*3,X_,70-i%3*3-L,A(ANGIN if i%2 else HJ,200*(1-u)))
        if LOMPAT<=t<LOMPAT+12: u=(t-LOMPAT)/12; fx.shock(un,58,70,12+42*(1-(1-u)**2),ANGIN,240*(1-u)); fx.shock(un,58,70,8+28*(1-(1-u)**2),HJ,200*(1-u),gap=5,seed=8)
        if LOMPAT+4<=t<JATUH: k=1-min(1,(t-LOMPAT-4)/9)*.75 if t<JATUH-14 else .25+.75*((t-JATUH+14)/14)**1.6; bayang(un,60,24*k,50+90*k,71)
        if JATUH-7<=t<JATUH:                     # udara terbelah di depannya saat jatuh
            for r,c in ((25,ANGIN),(22,HJ)): fx.ring(ov,62,52+Y,r,r*.9,A(c,210),20,160)
            for i in range(9): X_=38+i*6; L=26+((i*7+t)%5)*5; fx.line(un,X_,34+Y,X_,34+Y-L,A(ANGIN if i%2 else HJ,190))
        q=t-JATUH
        if q>=0:
            if q<5: kilat(ov,XH,64,[24,20,14,8,4][q],(250,246,214))
            if q<3: fx.disc(un,XH,64,[22,18,12][q],A((250,246,214),[190,130,70][q]))
            if q<24: u=q/24; r=12+58*(1-(1-u)**2); fx.shock(un,XH,70,r,(250,250,236),255*(1-u)); fx.shock(un,XH,70,r-3,HJ,220*(1-u)); fx.shock(un,XH,70,r*.62,HT_,220*(1-u),gap=6,seed=4)
            if q<16: u=q/16; lingkar(un,XH,66,14+44*(1-(1-u)**2),A(ANGIN,190*(1-u)),1,None,70)
            if t<206: retak(un,XH,70,5,44*min(1,(206-t)/20),min(1,(q+1)/3)); retak(un,XH,70,17,30*min(1,(206-t)/20),min(1,(q+1)/3))
            for d,t0,h,w_,s,i in TR:             # lantai mencuat menjalar ke dua arah, lalu amblas
                z=t-t0; k=min(1,z/2.2) if z<16 else 1-ease((z-16-i)/14)
                if z>0 and k>0: taring(un if i%2 else ov,XH+d,h*k*(1+.12*math.sin(z*1.3)*math.exp(-z*.3)),w_,s,i*3+s+5)
        for o,z in ((un,deb.at(t,72)),(un,uap.at(t)),(ov,pec.at(t)),(ov,butir.at(t)),(ov,bat.at(t))):
            for p,c in z.items(): o.setdefault(p,c)
    fr=[]
    for t in range(T):
        P=P_[t]; P=hidup(P,t,min(1,t/8,max(0,(T-9-t)/9)),22,.6) if t<TANGKAP or t>JATUH+20 else P; Y=dy(t); un={}; ov={}; efek(t,P,un,ov,0,Y); fr.append(panggung(gambar_hulk(P,RAUNG_-1<=t<74 or JATUH-10<=t<JATUH+12 or REMUK<=t<REMUK+4)[0],un,ov,0,max(-152,Y)))
    S.add('kisah',fr,saat=dict(ucap=UCAP,tangkap=TANGKAP,remuk=REMUK,p1=PK[0],p2=PK[1],p3=PK[2],p4=PK[3],lompat=LOMPAT,jatuh=JATUH))
    pudar_tepi(S)
if __name__=='__main__': S=Aksi('hulk'); kisah(S); periksa(S)
