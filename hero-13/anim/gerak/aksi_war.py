"""War Machine: jurus = rentetan meriam bahu, tembakan pergelangan, lalu roket kecil; gaya = cek senjata."""
from aksi import *
from aksi_udara import udara
import war as m
BJ=(152,161,170); BG=(70,77,87); MR=(255,54,60); KN=[(232,190,96),(176,128,58)]
SMK=[(196,202,210),(140,148,160),(92,99,112)]
def laras(P): return 61.5+rnd(P['ln']+P['gx']),28.5+rnd(P['gy'])
def tinju(P,n=True):
    b=rnd(P['b']); ln=P['ln']; sh=(46.8+ln*.85-.7*P['tw'],45+b) if n else (57.2+ln*.85+.5*P['tw'],46+b); _,w=m.armN.joints(sh,*P['aN' if n else 'aF']); a=math.radians(P['aN' if n else 'aF'][1]); return w[0]+math.sin(a)*4,w[1]+math.cos(a)*4
def semprot(o,x,y,r,t,ang=0):
    """api moncong: lidah tiga cabang yang berganti bentuk tiap gambar"""
    for i,(d,l) in enumerate(((0,1.0),(-34,.62),(34,.62),(-14,.8) if t%2 else (14,.8))):
        a=math.radians(ang+d+(4 if t%2 else -4)); n=int(r*l*1.7)
        for j in range(n+1):
            u=j/max(1,n); w=1.5*(1-u)*(1.4 if i==0 else 1)
            for k in range(-int(w+.5),int(w+.5)+1): o[(rnd(x+math.cos(a)*j-math.sin(a)*k),rnd(y+math.sin(a)*j+math.cos(a)*k))]=A(AI if u<.4 and abs(k)<=w*.6 else AK if u<.75 else AO)
    fx.disc(o,x+1,y,max(1,r*.22),A(AI)); return o
class Selongsong:
    """selongsong peluru: terlempar ke belakang, memantul sekali di lantai, lalu diam dan memudar"""
    def __init__(s,items): s.i=items       # (t0,x,y,seed)
    def at(s,t):
        o={}
        for t0,x,y,sd in s.i:
            q=t-t0
            if q<0 or q>34: continue
            R=fx.random.Random(sd); vx=-1.0-1.1*R.random(); vy=-1.9-1.0*R.random(); g=.30; T1=(-vy+math.sqrt(vy*vy+2*g*(72-y)))/g; v1=(vy+g*T1)*-.34; T2=-2*v1/g
            if q<T1: X,Y=x+vx*q,y+vy*q+g*q*q/2
            elif q<T1+T2: z=q-T1; X,Y=x+vx*T1+vx*.5*z,72+v1*z+g*z*z/2
            else: X,Y=x+vx*T1+vx*.5*T2,72
            al=255 if q<24 else 255*(1-(q-24)/10); d=(q*2+sd)%4 if q<T1+T2 else 0; dx,dy=((1,0),(1,1),(0,1),(1,-1))[int(d)]
            o[(rnd(X),rnd(Y))]=A(KN[0],al); o[(rnd(X)+dx,rnd(Y)+dy if q<T1+T2 else rnd(Y))]=A(KN[1],al)
        return o
def pulsa(un,ov,t,q,i,P):
    """tembakan pergelangan yang lepas pada gambar q: mengisi, menyembur, lalu melesat"""
    z=t-q; hx,hy=tinju(P)
    if t in (q-3,q-2,q-1): fx.disc(ov,hx+1,hy,[1,1.8,2.6][t-q+3],A(AI)); fx.tarik(ov,t,hx+1,hy,i,7,2,11,AK,6)
    if 0<=z<3: semprot(ov,hx+1,hy,[17,12,7][z],t); fx.disc(un,hx+2,hy,[12,9,5][z],A(AK,[100,70,40][z]))
    if 0<=z<7:
        bx=hx+10+z*17
        for j in range(16):
            for k in ((-1,0,1) if j>9 else (0,)): ov[(rnd(bx+j),50+k)]=A(AI if j>9 and not k else AK if j>5 else AO,255*(.3+.7*j/16))
    if 0<=z<6: lingkar(un,hx+5,hy,3+4*z,A(AI,220-36*z),1,None,73,1.2)
def serang(S):
    """serangan cepat: tiga tembakan pergelangan dengan tolakan ke seluruh badan"""
    st=S.st; T=40; w=pose(st,lN=(-7.4,71,'flat'),lF=(7.0,71,'flat')); tb=[12,17,23]; lur=pose(w,b=3.2,bh=3.4,ln=1.0,aN=(84,91),aF=(-20,30),gy=1.6,gx=0)
    K=[(0,st,None),(5,pose(w,b=2.8,bh=3.6,ln=-1.0,aN=(-34,44),aF=(12,46),gy=1.0),ease),(9,pose(lur,b=3.6,bh=4.0),cepat)]
    for i,q in enumerate(tb): k=1.5 if i==2 else 1; K+=[(q-1,pose(lur,ln=1.6),ease),(q,pose(lur,ln=-1.6*k,b=2.8,bh=2.6,aN=(70-4*k,104+4*k),gx=-.6*k,gy=1.0),lin),(q+3,pose(lur,ln=.6),ease)]
    K+=[(32,pose(st,b=1.4,bh=1.8,ln=0,aN=(-20,4),aF=(16,34),gy=.8),ease),(39,st,ease)]; Pt=lambda t:track(K,t)
    asap=fx.Puffs([(q+1,75,49,.4,.5,2.0,12) for q in tb]+[(q,46,72,-1.2,.3,1.8,9) for q in tb],SMK)
    def efek(t,P,un,ov,X,Y):
        for i,q in enumerate(tb): pulsa(un,ov,t,q,i,P)
        for z,c in asap.at(t).items(): ov.setdefault(z,c)
    rakit(S,'serang',K,T,lambda P,t:m.draw(P),efek,saat=dict(satu=tb[0],dua=tb[1],tiga=tb[2]))
def jurus(S):
    st=S.st; T=122; w=pose(st,lN=(-7.4,71,'flat'),lF=(7.0,71,'flat')); tm=[12+3*i for i in range(9)]; tb=[47,53,59]
    dasar_=pose(w,b=4.0,bh=4.4,ln=1.6,aN=(-26,30),aF=(30,64),gx=0,gy=3.4)
    K=[(0,st,None),(7,dasar_,ease),(11,pose(dasar_,b=4.4,bh=5.0,gy=4.0),ease)]
    for q in tm: K+=[(q,pose(dasar_,ln=.4,b=4.2,bh=4.6,gx=-2.2,gy=3.0,aF=(27,60)),lin),(q+2,pose(dasar_,ln=1.4,b=4.2,bh=4.8,gx=0,gy=3.8),ease)]
    lur=pose(w,b=3.4,bh=3.6,ln=1.0,aN=(84,91),aF=(-20,30),gy=3.0,gx=0)
    K+=[(43,pose(lur,b=3.6,bh=4.0),ease)]
    for q in tb: K+=[(q-1,pose(lur,ln=1.6),ease),(q,pose(lur,ln=-1.6,b=2.8,bh=2.6,aN=(70,104),gx=-.6,gy=2.0),lin),(q+4,lur,ease)]
    rk=pose(w,b=7.2,bh=8.2,ln=3.6,aN=(20,60),aF=(34,70),gx=0,gy=7.6)
    K+=[(69,rk,ease),(71,pose(rk,b=7.6,bh=8.6),ease),(73,pose(rk,b=8.6,bh=9.8,gy=9.4),lin),(82,pose(rk,b=8.2,bh=9.2,gy=8.6),ease),(94,pose(st,b=.4,bh=0,aN=(-22,-4),aF=(20,34),gy=.4),ease),(110,pose(st,b=.9,bh=1.2),ease),(121,st,ease)]
    Pt=lambda t:track(K,t); sel=Selongsong([(q,53+rnd(Pt(q)['gx']),28+rnd(Pt(q)['gy']),i*7+1) for i,q in enumerate(tm)])
    asap=fx.Puffs([(q+1+j*2,61+j,27+rnd(Pt(q)['gy']),.1+.1*j,.55,1.7+.3*j,15) for q in (tm[-1],tm[-1]+4,tm[-1]+9,tm[-1]+15) for j in range(2)]+[(q+1,75,49,.4,.5,2.0,13) for q in tb],SMK)
    tj=[(122,0),(140,1),(158,2)]; R0=73; LR=19        # roket: titik jatuh, jeda
    def rlin(i,u):
        x1=tj[i][0]; x0,y0=44,34; h=66+6*i; return x0+(x1-x0)*(u**1.12),y0+(72-y0)*u*u-h*4*u*(1-u)*.72
    def efek(t,P,un,ov,X,Y):
        x,y=laras(P)
        for i,q in enumerate(tm):
            z=t-q
            if 0<=z<2: semprot(ov,x+1,y,[11,7][z],t+i); fx.disc(un,x+2,y,[8,5][z],A(AK,[90,50][z]))
            if 0<=z<9:
                X0=x+8+z*15
                for j in range(12): ov[(rnd(X0+j),rnd(y+(i%3-1)*.6*z*.5))]=A(AI if j>7 else AK,255*(.25+.75*j/12))
            if 8<=z<13: kilat(ov,184,rnd(y+(i%3-1)*2.2),max(1,5-(z-8)*1),AK)
        for i,q in enumerate(tb): pulsa(un,ov,t,q,i,P)
        for i in range(3):
            q=t-(R0+i*3)
            if 0<=q<4: semprot(ov,46,33+rnd(P['gy'])*.4,[8,7,5,3][q],t,-90)
            if 0<=q<LR:
                u=q/LR; a=rlin(i,u); b=rlin(i,min(1,u+.02)); d=math.atan2(b[1]-a[1],b[0]-a[0]); 
                for j in range(-3,4):
                    c=(AI if j>2 else MR if j>1 else BJ if j>-2 else BG)
                    for k in (0,1): ov[(rnd(a[0]+math.cos(d)*j-math.sin(d)*k),rnd(a[1]+math.sin(d)*j+math.cos(d)*k))]=A(c)
                for j in range(4,9): ov[(rnd(a[0]-math.cos(d)*j),rnd(a[1]-math.sin(d)*j))]=A(AI if j<6 else AK if j<8 else AO)
            for z in range(0,min(q,LR)*2):
                qq=q-z*.5; uu=(z*.5)/LR; age=q-z*.5
                if 0<=age<15 and uu<=1: px,py=rlin(i,uu); r=1.0+age*.12; fx.disc(un,px,py-age*.12,r,A(SMK[0] if age<5 else SMK[1],200*(1-age/15)))
            ledakan(ov,un,t-(R0+i*3+LR),tj[i][0],66,1.0+.12*i,73,i+3)
        for s,o in ((sel,ov),(asap,ov)):
            for z,c in s.at(t).items(): o.setdefault(z,c)
    rakit(S,'jurus',K,T,lambda P,t:m.draw(P),efek,saat=dict(tembak=12,tinju1=47,tinju2=53,tinju3=59,roket=73,ledak=92))
def gaya(S):
    st=S.st; T=76
    K=[(0,st,None),(6,pose(st,b=.8,bh=1.6,ln=.4,aN=(30,92),aF=(12,24)),ease),(12,pose(st,b=.8,bh=1.8,ln=.6,aN=(38,108)),ease),(16,pose(st,b=1.0,bh=1.8,ln=.6,aN=(36,100)),ease),(20,pose(st,b=.8,bh=1.6,ln=.6,aN=(40,112)),ease),
       (25,pose(st,b=.4,bh=.4,aN=(10,40),gy=-1),ease),(29,pose(st,b=1.2,bh=1.4,aN=(-14,0),gy=5.0,gx=-1.0),ease),(33,pose(st,b=.4,bh=.2,aN=(-16,-4),gy=-1.6,gx=1.6),cepat),(36,pose(st,b=.4,bh=.4,aN=(-14,0),gy=0,gx=1.0),ease),(58,pose(st,b=.4,bh=.4,aN=(-14,0),gy=0,gx=1.0),ease),
       (62,pose(st,b=1.6,bh=2.0,aN=(-10,12),gy=1.4,gx=0),ease),(75,st,ease)]
    def efek(t,P,un,ov,X,Y):
        hx,hy=tinju(P)
        if 10<=t<24:       # lampu cek amunisi di lengan
            k=(t-10)/14
            for i in range(6):
                on=i<int(k*7); 
                for j in (0,1): ov[(rnd(hx)+3+j,rnd(hy)-1-i*2)]=A((126,238,166) if on else BG,240 if on else 130)
            if t==22 or t==23: kilat(ov,hx+3,hy-13,3,(126,238,166))
        x,y=laras(P)
        if 30<=t<34: kilat(ov,x-6,y-1,[3,4,3,2][t-30],PUTIH)
        if 38<=t<58:       # garis bidik menyapu, lalu terkunci
            u=(t-38)/20; yy=y+18*math.sin(u*math.pi*2.2)*(1-ease((u-.55)/.25)); X1=132
            for i in range(0,int(X1-x)):
                if (i+t)%4<3: xx=x+i; ov[(rnd(xx),rnd(y+(yy-y)*(i/(X1-x))))]=A(MR,70+110*(i/(X1-x)))
            r=6 if u<.75 else 4; kd=u>=.75 and t%3<2
            for a in (-1,1):
                for b in (-1,1):
                    for q in range(3): ov[(X1+a*(r-q),rnd(yy)+b*r)]=A(MR if not kd else AI); ov[(X1+a*r,rnd(yy)+b*(r-q))]=A(MR if not kd else AI)
            ov[(X1,rnd(yy))]=A(AI)
    def gbr(P,t):
        im=m.draw(P).rgba()
        if 30<=t<60:       # mata menyala merah terang
            a=im[...,:3].astype(int); e=(a[...,0]>170)&(a[...,1]<120)&(im[...,3]>0); e[44+rnd(P['b']):]=False; im[e,:3]=(255,90,84) if t%6<4 else (255,190,170)
        return im
    rakit(S,'gaya',K,T,gbr,efek)
def buat():
    from kisah_war import kisah
    S=Aksi('war'); serang(S); udara(S); jurus(S); gaya(S); kisah(S); return S
if __name__=='__main__':
    S=buat(); lihat(S,'jurus',[0,5,11,12,13,15,18,22,27,34,38,43,46,47,48,49,53,55,59,62,69,73,75,79,84,88,92,93,95,98,101,105],k=3,cols=6); lihat(S,'gaya',[0,6,12,16,22,27,29,31,33,36,40,45,50,54,56,62,68],k=4,cols=6)
