"""Scarlet Witch: jurus = dua bola sihir mengorbit, menyatu, lalu dilontarkan; gaya = bola sihir berpindah dari tangan ke tangan."""
from aksi import *
import scarlet as m
MJ=(255,18,143); MM=(255,120,196); MP=(255,226,242); MU=(123,66,113); MG=(93,45,75)
TG=[(-50,("""
.kk
kmk
mk.""",2,1)),(58,("""
mk.
mmk
kmk
m.k""",1,0)),(132,("""
...ff
m.kTv
Dkmkf
mkzE.
.kkz.
kEEE.""",0,4)),(999,("""
m.m.k
mkmkk
.mmk.
.mk..""",1,3))]
armN=Arm(Strip("""
ss|ry
sr|ry
sr|ry
ss|sy
ys|sy
yy|y
mm|k
mm|k
mm|k
pp|n
pp|j
pj|j""",6),TG,6,6)
def aura2(p,k):
    """aura asli, terangnya boleh dinaikkan (dibatasi penuh)"""
    return {q:(c[0],c[1],c[2],min(255,c[3])) for q,c in m.aura(p,k).items()}
def sendi(P): b=rnd(P['b']); ln=P.get('ln',0); return (54.0-.6*P['tw']+ln*.9,46.4+b),(57.6+.6*P['tw']+ln*.9,46.6+b)
def tgn(P):
    """pusat telapak dekat dan jauh"""
    sn,sf=sendi(P); _,a=armN.joints(sn,*P['aN']); _,c=m.armF.joints(sf,*P['aF']); f=lambda w,d:(w[0]+math.sin(math.radians(d))*3,w[1]+math.cos(math.radians(d))*3); return f(a,P['aN'][1]),f(c,P['aF'][1])
def gambar_scarlet(P):
    f=Frame(m.h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']; ln=P.get('ln',0); hN,hF=m.hips(P); sn,sf=sendi(P); L0=rnd(ln)
    lift=rnd(-1.0*P['hv']); sw=lambda y:(P['hx']-1.1)*(max(0,y-32)/12)**1.25
    A_,_,_=m.armF.draw(sf,*P['aF']); f.part(A_)
    x,y,k=P['lF']; L,_=leg_at(m.legF,hF,(m.CX+m.OXF+x,y),k); f.part(recolor(L,m.FARC))
    x,y,k=P['lN']; L,_=leg_at(m.legN,hN,(m.CX+m.OXN+x,y),k); f.part(L)
    s=P['sk']; f.part(shift(swayrows(m.SKF,lambda y:s*((y-52)/5)**1.2,'n'),0,b))
    f.put(shift(shear(m.BODY,44,55,ln),0,b)); seal(f,skip=lambda x,y,c:c in 'xD')
    H1=swayrows(m.HAIR,sw,'f'); low={k:c for k,c in H1.items() if k[1]>=38}; top={k:c for k,c in H1.items() if k[1]<38}
    for j in range(max(0,lift),-1,-1) if lift>0 else (): f.put(shift({k:c for k,c in low.items() if k[1]==38},L0,bh+j))
    f.put(shift(low,L0,bh+lift)); f.put(shift(top,L0,bh)); f.put(shift(m.HEAD,L0,bh))
    if P.get('m',0)<.5: f.put(shift(m.CAST,rnd(P['cx']+ln),rnd(P['cy'])))
    else: A_,_,_=armN.draw(sn,*P['aN']); f.part(A_)
    return f
def bola(o,x,y,r,t,k=1.0):
    """bola sihir: tepi berdenyut, dua pita berputar, inti hampir putih"""
    if r<.6: return o
    fx.disc(o,x,y,r+1.3,A(MU,90*k)); fx.disc(o,x,y,r,A(MJ,240*k)); fx.disc(o,x,y,r*.72,A(MM,250*k)); fx.disc(o,x,y,r*.42,A(MP,255*k))
    if r>2:
        for j in range(2):
            for i in range(7): a=t*.42+j*math.pi+i*.16; R=r+1.8+.5*math.sin(t*.7+j); o[(rnd(x+math.cos(a)*R),rnd(y+math.sin(a)*R*.8))]=A(MP if i>4 else MM,(90+22*i)*k)
    return o
def segi(o,x,y,r,rot_,c,n=3):
    """segi-n dari garis tegas"""
    q=[(x+math.cos(rot_+2*math.pi*i/n)*r,y+math.sin(rot_+2*math.pi*i/n)*r) for i in range(n)]
    for a,b in zip(q,q[1:]+q[:1]): fx.line(o,a[0],a[1],b[0],b[1],c)
    return o
def jurus(S):
    st=pose(S.st,m=0,aN=(101,101),ln=0); T=84; g=pose(st,m=1); u_=dict(lN=(-4.6,68.6,'down'),lF=(3.0,66.4,'down'))
    K=[(0,st,None),(1,pose(st,m=1),lin),(8,pose(g,b=4.0,bh=4.6,aN=(-34,8),aF=(20,-14),hx=.6,hv=-.4,sk=.6),ease),(12,pose(g,b=4.4,bh=5.0,aN=(-38,4),aF=(24,-18),hx=.8),ease),
       (22,pose(g,b=0,bh=-.6,aN=(-84,-128),aF=(84,126),hx=1.6,hv=2.0,sk=-.8,**u_),ease),(38,pose(g,b=.4,bh=-.4,aN=(-90,-136),aF=(90,134),hx=1.0,hv=2.4,sk=.6,**u_),ease),
       (44,pose(g,b=1.2,bh=1.0,ln=-2.0,aN=(-20,96),aF=(14,100),hx=2.2,hv=1.4,sk=-1.0,**u_),ease),(47,pose(g,b=1.4,bh=1.4,ln=-2.4,aN=(-26,92),aF=(8,98),hx=2.4,hv=1.0,sk=-1.0,**u_),ease),
       (50,pose(g,b=.6,bh=.8,ln=3.0,aN=(88,91),aF=(86,90),hx=-3.6,hv=.4,sk=-1.8,lN=(-8.0,67.4,'down'),lF=(1.0,68.0,'down')),cepat),(60,pose(g,b=.6,bh=.6,ln=2.4,aN=(86,92),aF=(84,92),hx=-2.6,hv=.8,sk=-1.2,lN=(-7.0,67.6,'down'),lF=(1.6,67.6,'down')),ease),
       (68,pose(g,b=.4,bh=.2,ln=.6,aN=(60,80),aF=(40,60),hx=.6,hv=2.2,sk=.4,lN=(-6.8,69.6,'down'),lF=(4.8,69.0,'down')),ease),(72,pose(g,b=4.0,bh=4.4,aN=(56,84),aF=(18,40),hx=-.4,hv=-.8,sk=.6),cepat),(80,pose(g,b=1.2,bh=1.2,aN=(98,99),aF=(4,20),hx=.4),ease),(82,pose(st,m=1),ease),(83,st,lin)]
    dy=alur([(0,0,None),(12,0,None),(23,-10,ease),(38,-11,ease),(47,-10,ease),(58,-9,ease),(69,0,berat)]); dx=alur([(0,0,None),(48,0,None),(52,-4,cepat),(72,0,ease)]); fas=alur([(0,0,None),(83,3,lin)]); terang=alur([(0,1,None),(12,1.3,ease),(30,1.9,ease),(47,2.2,ease),(56,1.4,ease),(76,1,ease)])
    melayang=lambda t:dy(t)+1.0*math.sin((t-23)*.35)*(1 if 23<t<48 else 0)
    HB=49; XE,YE=146,44; TE=56                      # lepas, laju, titik ledak
    s1=fx.Sparks(4,40,XE,YE,4.4,-90,180,[MP,MM,MJ],(9,20),.06,TE,.93,2,73); s2=fx.Sparks(9,14,76,44,3.0,0,46,[MP,MM,MJ],(6,12),.04,HB,.93,1,73); deb=fx.Puffs([(12,48,72,-1.4,.3,2.2,14),(12,64,72,1.4,.3,2.2,14),(70,48,72,-1.2,.3,2.0,12),(70,63,72,1.2,.3,2.0,12)],DEBU)
    def orbit(t,j):
        """dua bola mengelilingi badan; makin cepat, lalu ditarik ke depan dada"""
        a=.9+j*math.pi+(t-20)*(.17+.0045*max(0,t-20)); k=ease((t-39)/7); R=24*ease((t-16)/8); x,y=56+math.cos(a)*R,48+math.sin(a)*R*.30; return x+(70-x)*k,y+(46-y)*k,math.sin(a)
    def gbr(P,t): return compose(aura2(fas(t),terang(t)),gambar_scarlet(P).rgba())
    def efek(t,P,un,ov,X,Y):
        hn,hf=tgn(P); geserk=lambda q:(q[0]+X,q[1]+Y)
        if 5<=t<22:
            k=min(1,(t-5)/9); 
            for j,h_ in enumerate((hn,hf)):
                x,y=geserk(h_); a=ease((t-16)/6); ox,oy,_=orbit(t,j); x,y=x+(ox-x)*a,y+(oy+Y-y)*a; bola(ov,x,y,3.0*k,t+j*5); fx.tarik(ov,t,x,y,3+j,int(8*k),2,13,MM,9)
        if 22<=t<47:
            for j in range(2):
                x,y,z=orbit(t,j); o=ov if z>=0 or t>=42 else un; pita(o,lambda q:(orbit(q,j)[0]+X,orbit(q,j)[1]+melayang(q)),t,6 if t>27 else 3,[(-1,MJ),(0,MM),(1,MJ)],190); bola(o,x+X,y+Y,3.0+.4*math.sin(t*.9+j),t+j*5)
            fx.shock(un,56,72,15+2*math.sin(t*.3),MJ,120*min(1,(t-22)/6),gap=5,seed=t//3)
            for i in range(6): q=((t+i*4)%20)/20; Xp=40+i*6+((i*5)%4); un[(Xp,rnd(73-24*q))]=A(MM,220*(1-q)); un.setdefault((Xp,rnd(74-24*q)),A(MJ,130*(1-q)))
        if 44<=t<HB: k=(t-44)/5; bola(ov,70+X,46+Y,3.2+4.0*k,t); fx.tarik(ov,t,70+X,46+Y,8,18,6,22,MP,7)
        if t>=HB and t<TE:
            q=t-HB; x=74+(XE-74)*(q/(TE-HB)); y=46+Y*.6+(YE-46-Y*.6)*(q/(TE-HB)); r=6.6
            for i in range(26):       # ekor: dua pita saling melilit
                a=i*.5-t*1.1; al=235*(1-i/26); 
                for s,c in ((1,MJ),(-1,MM)): ov[(rnd(x-i*1.5),rnd(y+s*math.sin(a)*(4.6-i*.10)))]=A(c,al)
                if i%2==0: ov.setdefault((rnd(x-i*1.5),rnd(y)),A(MP,al*.8))
            bola(ov,x,y,r,t)
        if HB<=t<HB+4: q=t-HB; kilat(ov,76,46+Y,[11,8,5,3][q],MM); lingkar(ov,76,46+Y,5+5*q,A(MP,230-50*q),2,None,73,.9)
        if t>=TE:
            q=t-TE
            if q<16:
                u=q/16; r=7+33*(1-(1-u)**2.2)
                if q<7: fx.disc(ov,XE,YE,[9,14,17,17,14,10,5][q],A(MJ,[255,235,205,160,110,70,30][q])); fx.disc(ov,XE,YE,[7,10,11,10,7,4,2][q],A(MP,[255,255,220,170,110,60,20][q]))
                for rr,sg in ((r*.92,1),(r*.70,-1)): segi(ov,XE,YE,rr,sg*q*.09+(.4 if sg<0 else 0),A(MM if sg>0 else MJ,235*(1-u)),4)
                lingkar(ov,XE,YE,r,A(MP,240*(1-u)),2 if q<6 else 1); lingkar(ov,XE,YE,r*.58,A(MJ,220*(1-u)),1,lambda d:(d+q*13)%60<18); fx.shock(un,XE,72,r*1.1,MJ,200*(1-u))
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for s in (s1,s2):
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit(S,'jurus',K,T,gbr,efek,dx,melayang,saat=dict(lepas=HB,ledak=TE))
def serang(S):
    """serangan cepat: satu bola sihir dipadatkan di antara dua telapak lalu dilempar"""
    st=pose(S.st,m=0,aN=(101,101),ln=0); T=44; g=pose(st,m=1); HB,TE=16,22; XE,YE=140,47
    K=[(0,st,None),(1,pose(st,m=1),lin),(6,pose(g,b=2.8,bh=3.2,aN=(-26,70),aF=(16,80),hx=.8,sk=.4),ease),(12,pose(g,b=2.4,bh=2.6,ln=-1.8,aN=(-24,94),aF=(10,98),hx=2.0,hv=.8,sk=-.6),ease),(14,pose(g,b=2.6,bh=2.8,ln=-2.2,aN=(-28,92),aF=(6,96),hx=2.2,hv=.8,sk=-.8),ease),
       (HB+1,pose(g,b=2.6,bh=2.6,ln=2.8,aN=(88,91),aF=(86,90),hx=-3.2,hv=.2,sk=-1.6,lN=(-10.0,71,'up1'),lF=(7.0,71,'flat')),cepat),(24,pose(g,b=2.6,bh=2.6,ln=2.2,aN=(84,92),aF=(82,92),hx=-1.6,hv=.4,sk=-.8,lN=(-10.0,71,'up1'),lF=(7.0,71,'flat')),ease),
       (32,pose(g,b=1.4,bh=1.4,ln=.4,aN=(70,86),aF=(24,46),hx=.6,sk=.4),ease),(40,pose(g,b=1.1,bh=1.1,aN=(98,99),aF=(4,20)),ease),(42,pose(st,m=1),ease),(43,st,lin)]
    fas=alur([(0,0,None),(T-1,2,lin)]); terang=alur([(0,1,None),(12,1.6,ease),(HB,2.0,ease),(28,1.2,ease),(T-1,1,ease)]); s1=fx.Sparks(4,24,XE,YE,3.6,-90,180,[MP,MM,MJ],(7,15),.06,TE,.93,1,73); s2=fx.Sparks(9,10,78,46,2.8,0,46,[MP,MM,MJ],(5,10),.04,HB,.93,1,73)
    def efek(t,P,un,ov,X,Y):
        hn,hf=tgn(P)
        if 4<=t<HB:
            k=ease((t-4)/9); x,y=(hn[0]+hf[0])/2+4,(hn[1]+hf[1])/2; bola(ov,x,y,1.2+4.6*k,t); fx.tarik(ov,t,x,y,6,int(6+10*k),5,20-4*k,MP if t%2 else MM,8)
        if HB<=t<TE:
            q=t-HB; x=78+(XE-78)*q/(TE-HB)
            for i in range(20):
                a=i*.55-t*1.1; al=230*(1-i/20)
                for s,c in ((1,MJ),(-1,MM)): ov[(rnd(x-i*1.4),rnd(47+s*math.sin(a)*(3.6-i*.10)))]=A(c,al)
            bola(ov,x,47,5.4,t)
        if HB<=t<HB+4: q=t-HB; kilat(ov,78,46,[9,7,4,2][q],MM); lingkar(ov,78,46,4+4*q,A(MP,230-50*q),1,None,73,1.2)
        if TE<=t<TE+13:
            q=t-TE; u=q/13; r=6+22*(1-(1-u)**2.2)
            if q<6: fx.disc(ov,XE,YE,[7,11,12,10,7,3][q],A(MJ,[255,225,180,130,80,30][q])); fx.disc(ov,XE,YE,[5,7,7,5,3,1][q],A(MP,[255,240,190,130,70,20][q]))
            for rr,sg in ((r*.92,1),(r*.66,-1)): segi(ov,XE,YE,rr,sg*q*.10+(.4 if sg<0 else 0),A(MM if sg>0 else MJ,235*(1-u)),4)
            lingkar(ov,XE,YE,r,A(MP,240*(1-u)),2 if q<4 else 1)
        for s in (s1,s2):
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit(S,'serang',K,T,lambda P,t:compose(aura2(fas(t),terang(t)),gambar_scarlet(P).rgba()),efek,saat=dict(lepas=HB))
def gaya(S):
    st=pose(S.st,m=0,aN=(101,101),ln=0); T=78; g=pose(st,m=1); T0,T1,T2,T3=15,31,45,59
    lem=pose(g,b=1.4,bh=1.4,aN=(-24,112),aF=(38,96)); 
    K=[(0,st,None),(1,pose(st,m=1),lin),(9,pose(lem,b=1.8,bh=2.0,aN=(-22,104),aF=(30,86)),ease),(13,pose(lem,b=2.6,bh=2.8,aN=(-18,92),aF=(34,90),hx=.4),ease),(16,pose(lem,b=.6,bh=.4,aN=(-34,126),aF=(36,92),hx=-.8,hv=-.6),cepat),
       (29,pose(lem,b=1.0,bh=1.0,aF=(40,98),hx=.4),ease),(32,pose(lem,b=2.4,bh=2.4,aF=(34,84),hx=.6,hv=.6),cepat),(35,pose(lem,b=2.0,bh=2.0,aF=(34,86)),ease),(46,pose(lem,b=.6,bh=.2,aF=(46,112),hx=-.8,hv=-.6),cepat),
       (57,pose(lem,b=1.0,bh=1.0,aN=(-28,116),hx=.4),ease),(60,pose(lem,b=2.4,bh=2.4,aN=(-18,96),hx=.6,hv=.6),cepat),(64,pose(lem,b=1.4,bh=1.2,aN=(-14,104),aF=(20,60)),ease),(74,pose(g,b=1.2,bh=1.2,aN=(98,99)),ease),(76,pose(st,m=1),ease),(77,st,lin)]
    sp=fx.Sparks(6,16,50,40,2.0,-90,160,[MP,MM,MJ],(6,11),.04,65,.94,1)
    fas=alur([(0,0,None),(77,2,lin)])
    def pos(t):
        P=track(K,t); n,f_=tgn(P); a=(n[0],n[1]-4.4); c=(f_[0],f_[1]-4.4)
        if t<=T0: return a
        if t<T1: u=(t-T0)/(T1-T0); return a[0]+(c[0]-a[0])*u,a[1]+(c[1]-a[1])*u-24*4*u*(1-u)
        if t<=T2: return c
        if t<T3: u=(t-T2)/(T3-T2); return c[0]+(a[0]-c[0])*u,c[1]+(a[1]-c[1])*u-24*4*u*(1-u)
        return a
    def efek(t,P,un,ov,X,Y):
        if 7<=t<66:
            r=2.9*min(1,(t-7)/6)*(1 if t<64 else .7); x,y=pos(t)
            if T0<t<T1+2 or T2<t<T3+2: pita(ov,pos,t,5,[(-1,MJ),(0,MM),(1,MJ)],200)
            bola(ov,x,y,r,t)
            if t<14: fx.tarik(ov,t,x,y,2,8,1,11,MM,9)
        if 65<=t<72: q=t-65; x,y=pos(65); lingkar(ov,x,y,2+2.2*q,A(MM,240-34*q),1); kilat(ov,x,y,max(1,5-q),MM) if q<4 else None
        for z,c in sp.at(t).items(): ov.setdefault(z,c)
    rakit(S,'gaya',K,T,lambda P,t:compose(aura2(fas(t),1),gambar_scarlet(P).rgba()),efek)
def buat():
    from kisah_scarlet import kisah
    S=Aksi('scarlet'); serang(S); jurus(S); gaya(S); kisah(S); return S
if __name__=='__main__':
    S=buat(); lihat(S,'jurus',[0,1,5,8,12,16,20,24,28,32,36,40,43,46,48,49,50,52,54,56,57,58,60,63,66,69,72,76,80,82],k=3,cols=6); lihat(S,'gaya',[0,1,6,10,13,16,20,24,28,31,34,40,46,52,58,60,65,67,70,76],k=4,cols=7)
