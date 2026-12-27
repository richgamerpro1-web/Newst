"""Hulk: jurus = tepuk guntur lalu hantam lantai; gaya = pukul dada dan raungan."""
from aksi import *
import hulk as m
HJ=(166,203,116); HT_=(82,123,74); BATU=[(131,155,168),(77,91,113),(45,53,65)]; ANGIN=(226,240,214)
def _raung():
    """rahang turun: gigi atas dan bawah tetap pixel asli, di antaranya rongga mulut"""
    o={(x,y):c for (x,y),c in m.HEAD.items() if y<=31}
    for y in (32,33): o.update({(58+i,y):c for i,c in enumerate('cccbbbbab')})
    for (x,y),c in m.HEAD.items():
        if y>=33: o[(x,y+1)]=c
    return o
RAUNG=_raung()
def gambar_hulk(P,raung=False):
    f=Frame(m.h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']; ln=P.get('ln',0); hN,hF=m.hips(P); fd=P.get('fd',0)>.5
    AF,_,wf=m.armF.draw((65.6+.9*tw+ln*.9,38+b),*P['aF'])
    if not fd: f.part(AF)
    x,y,k=P['lF']; L,_=leg_at(m.legF,hF,(m.CX+m.OXF+x,y),k); f.part(recolor(L,{'a':'c'}))
    x,y,k=P['lN']; L,_=leg_at(m.legN,hN,(m.CX+m.OXN+x,y),k); f.part(L)
    f.put(shift(shear(m.BODY,28,51,ln),0,b)); f.put(shift(RAUNG if raung else m.HEAD,rnd(P['hx']+ln*1.1),bh)); seal(f)
    if fd: f.part(AF)
    AN,_,wn=m.armN.draw((43.6-1.3*tw+ln*.9,37+b),*P['aN']); f.part(AN); return f,wn,wf
def retak(o,x,y,seed,L,k=1.0):
    """retakan lantai: garis gelap berpinggir terang yang menjalar"""
    R=fx.random.Random(seed)
    for s in (-1,1):
        for j in range(3):
            q=[(x+s*3,y+j*.6)]; n=int(L*(.6+.4*R.random())*k)
            while len(q)<n: q.append((q[-1][0]+s*R.uniform(1.4,2.6),max(y-1,min(y+5,q[-1][1]+R.uniform(-1.0,1.4)))))
            for a,b in zip(q,q[1:]): fx.line(o,a[0],a[1],b[0],b[1],A((28,38,39),235))
    return o
def kepal(P):
    """pusat kepalan jauh"""
    ln=P.get('ln',0); _,w=m.armF.joints((65.6+.9*P['tw']+ln*.9,38+rnd(P['b'])),*P['aF']); a=math.radians(P['aF'][1]); return w[0]+math.sin(a)*4,w[1]+math.cos(a)*4
def serang(S):
    """serangan cepat: satu pukulan ayun penuh; badan berputar dulu, kepalan menyusul"""
    st=S.st; T=42; w=pose(st,lN=(-15.4,70,'flat'),lF=(11.0,70,'flat')); TP=15
    K=[(0,st,None),(7,pose(w,b=3.2,bh=2.8,ln=-2.0,aN=(-34,34),aF=(-34,96),hx=-.8,fd=1),ease),(11,pose(w,b=4.0,bh=3.6,ln=-2.6,aN=(-26,48),aF=(-46,104),hx=-1.0,fd=1),ease),(13,pose(w,b=3.0,bh=3.0,ln=1.8,aN=(-44,10),aF=(24,96),hx=.6,fd=1),lin),
       (TP,pose(w,b=3.2,bh=3.8,ln=5.4,aN=(-78,-30),aF=(88,92),hx=1.6,fd=1,lN=(-18.0,70,'up1'),lF=(12.6,70,'flat')),cepat),(18,pose(w,b=3.6,bh=4.2,ln=5.4,aN=(-82,-36),aF=(86,96),hx=1.6,fd=1,lN=(-18.0,70,'up1'),lF=(12.6,70,'flat')),ease),(24,pose(w,b=3.4,bh=3.8,ln=4.0,aN=(-72,-20),aF=(72,100),hx=1.2,fd=1,lN=(-18.0,70,'up1'),lF=(12.6,70,'flat')),ease),
       (33,pose(st,b=2.0,bh=2.2,ln=.6,aN=(-60,0),aF=(22,84),hx=.4,fd=0),ease),(41,st,ease)]
    XP,YP=106,44; deb=fx.Puffs([(TP,40,69,-1.8,.3,2.8,15),(TP,84,69,1.6,.3,2.6,14),(TP+1,34,69,-1.6,.3,2.2,13)],[(196,202,190),(150,158,150),(104,112,108)]); sp=fx.Sparks(6,22,XP,YP,4.2,-10,58,[PUTIH,ANGIN,HJ],(7,14),.12,TP,.93,2,70)
    def efek(t,P,un,ov,X,Y):
        if 12<=t<=TP+2: pita(ov if t<=TP else un,lambda q:kepal(track(K,q)),t,3.5,[(-6,HT_),(-4,HJ),(-1,ANGIN),(1,ANGIN),(4,HJ),(6,HT_)],215)
        q=t-TP
        if 0<=q<4: kilat(ov,XP,YP,[15,12,8,4][q],ANGIN)
        if 0<=q<14:
            u=q/14
            for j,(d,al) in enumerate(((0,255),(4,190),(8,120))):
                r=8+52*(1-(1-u)**2.1)-d*(1+q/8)
                if r>4: fx.ring(ov if j==0 else un,XP-4,YP,r,r*.8,A(ANGIN if j<2 else HJ,al*(1-u)**.8),-52,52,w=2 if j==0 and q<6 else 1)
            if q<9:
                for i in range(6): yy=26+i*7; garis_laju(un,XP+8+q*6,yy,yy+3,15,ANGIN,t+i,1,i+3,1)
            fx.shock(un,76,70,10+40*(1-(1-u)**2),ANGIN,200*(1-u))
        for z,c in deb.at(t,72).items(): un.setdefault(z,c)
        for z,c in sp.at(t).items(): ov.setdefault(z,c)
    rakit(S,'serang',K,T,lambda P,t:gambar_hulk(P,12<=t<26)[0],efek,saat=dict(pukul=TP))
def jurus(S):
    st=S.st; T=78; w=pose(st,lN=(-15.4,70,'flat'),lF=(11.0,70,'flat'))
    K=[(0,st,None),(8,pose(w,b=2.6,bh=1.6,ln=-1.6,aN=(-96,-84),aF=(104,98),hx=-.6),ease),(12,pose(w,b=3.0,bh=2.0,ln=-2.0,aN=(-102,-92),aF=(110,104),hx=-.8),ease),
       (16,pose(w,b=2.8,bh=3.4,ln=3.6,aN=(66,96),aF=(58,-66),hx=1.0,fd=1),berat),(18,pose(w,b=3.6,bh=4.2,ln=3.8,aN=(64,94),aF=(56,-64),hx=1.0,fd=1),ease),(26,pose(w,b=3.2,bh=3.6,ln=3.2,aN=(64,94),aF=(56,-64),hx=.8,fd=1),ease),
       (33,pose(w,b=6.4,bh=7.2,ln=.6,aN=(-40,-20),aF=(30,60),hx=0,fd=0),ease),(37,pose(w,b=-1.0,bh=-2.4,ln=-.6,aN=(-168,-186),aF=(168,184),hx=0,lN=(-12.6,65,'down'),lF=(7.0,63,'down')),cepat),
       (43,pose(w,b=-.6,bh=-1.8,ln=0,aN=(-172,-190),aF=(172,188),hx=.4,lN=(-10.6,62,'down'),lF=(9.0,59,'down')),ease),
       (49,pose(w,b=12.6,bh=15.0,ln=5.4,aN=(44,30),aF=(26,10),hx=1.6,lN=(-17.0,70,'up1'),lF=(12.6,70,'flat')),berat),(60,pose(w,b=12.0,bh=14.0,ln=5.0,aN=(42,28),aF=(24,8),hx=1.4,lN=(-17.0,70,'up1'),lF=(12.6,70,'flat')),ease),
       (69,pose(w,b=2.0,bh=2.4,ln=.6,aN=(-40,0),aF=(20,70),hx=.4,lN=(-15.4,70,'flat'),lF=(9.8,70,'flat')),ease),(77,st,ease)]
    dy=lambda t:lompat_y(t,34,49,22)
    deb=fx.Puffs([(17,50,69,-1.8,.4,2.6,14),(17,84,69,2.8,.4,2.8,16),(34,42,69,-1.8,.3,3.0,16),(34,66,69,1.8,.3,3.0,16)]+[(49+i%3,72+(-1)**i*(6+i*3),69,(-1)**i*(1.4+.3*i),.5+.12*i,3.0+.3*(i%3),18+i) for i in range(8)],[(196,202,190),(150,158,150),(104,112,108)])
    bat=fx.Sparks(7,26,76,69,5.4,-90,58,BATU,(15,26),.30,49,.96,3,70)
    def efek(t,P,un,ov,X,Y):
        if 16<=t<33:        # gelombang tepukan
            q=t-16; CXx,CY_=69,41
            if q<3: kilat(ov,CXx,CY_,[14,10,6][q],ANGIN)
            for j,(d,al) in enumerate(((0,255),(3,200),(6,130))):
                r=6+78*(1-(1-q/17)**2.1)-d*(1+q/8)
                if r>4: fx.ring(un if j else ov,CXx,CY_,r,r*.86,A(ANGIN if j<2 else HJ,al*(1-q/17)**.8),-58,58,w=2 if j==0 and q<8 else 1); fx.ring(un,CXx,CY_,r*.7,r*.62,A(HT_,al*.6*(1-q/17)),122,238)
            if q<12:
                for i in range(7): yy=24+i*8; garis_laju(un,CXx+14+q*5,yy,yy+3,14,ANGIN,t+i,1,i+3,1)
        if 45<=t<=50: pita(un,lambda q:(lambda Q:(65+Q['ln']*2,rnd(37+Q['b'])+dy(q)-14*math.cos(math.radians(Q['aN'][0]))*-1.0))(track(K,q)),t,3.5,[(-7,HT_),(-4,HJ),(-1,ANGIN),(2,ANGIN),(5,HJ),(8,HT_)],190)
        if t>=49:
            q=t-49; X0=72
            if q<4: kilat(ov,X0,67,[17,13,9,5][q],(250,246,214))
            if q<22: retak(un,X0,70,5,30,min(1,(q+1)/4)) if q<18 else None
            if q<20: u=q/20; r=10+64*(1-(1-u)**2); fx.shock(un,X0,70,r,(250,250,236),255*(1-u)); fx.shock(un,X0,70,r-3,HJ,220*(1-u)); fx.shock(un,X0,70,r*.62,HT_,220*(1-u),gap=6,seed=4)
        if t in(50,51,52,53): pass
        for z,c in deb.at(t,72).items(): un.setdefault(z,c)
        for z,c in bat.at(t).items(): ov.setdefault(z,c)
    rakit(S,'jurus',K,T,lambda P,t:gambar_hulk(P,16<=t<26 or 37<=t<60)[0],efek,None,dy,saat=dict(tepuk=16,hantam=49))
def gaya(S):
    st=S.st; T=74; w=pose(st,lN=(-14.6,70,'flat'),lF=(9.6,70,'flat')); dN,uN=(22,128),(-34,64); dF,uF=(36,-86),(62,-30)
    K=[(0,st,None),(7,pose(w,b=2.0,bh=2.4,aN=uN,aF=uF,fd=1),ease)]
    for i in range(6):
        n=i%2==0; t=10+i*4; K+=[(t,pose(w,b=.6,bh=.6-.6*(i%2),ln=.4 if n else -.4,aN=dN if n else uN,aF=uF if n else dF,fd=1),berat),(t+1,pose(w,b=1.0,bh=1.2,ln=.4 if n else -.4,aN=dN if n else uN,aF=uF if n else dF,fd=1),ease)]
    K+=[(38,pose(w,b=4.4,bh=5.4,ln=1.4,aN=(-20,40),aF=(24,60),fd=0),ease),(43,pose(w,b=-1.2,bh=-2.6,ln=-1.6,aN=(-92,-168),aF=(96,166),hx=.4,fd=0),cepat),(58,pose(w,b=-.8,bh=-2.0,ln=-1.4,aN=(-90,-166),aF=(94,164),hx=.6,fd=0),ease),
        (66,pose(w,b=2.0,bh=2.4,ln=.2,aN=(-60,-10),aF=(24,84)),ease),(73,st,ease)]
    def efek(t,P,un,ov,X,Y):
        for i in range(6):
            q=t-(10+i*4)
            if 0<=q<4: cx,cy=(55,43) if i%2==0 else (63,44); kilat(ov,cx,cy,[4,3,2,1][q],ANGIN); fx.ring(ov,cx,cy,4+3*q,4+3*q,A(HJ,220-55*q))
        if 43<=t<60:
            q=t-43
            for j in range(4):
                r=8+((q*2.6+j*11)%44); fx.ring(un,64,31-1,r,r,A(ANGIN,230*(1-r/54)*min(1,q/3)*min(1,(60-t)/5)),-46,38,w=2 if r<20 else 1)
            for z,c in fx.Puffs([(43,40,69,-1.6,.3,2.6,14),(43,72,69,1.6,.3,2.6,14)],[(196,202,190),(150,158,150),(104,112,108)]).at(t,72).items(): un.setdefault(z,c)
    rakit(S,'gaya',K,T,lambda P,t:gambar_hulk(P,43<=t<60)[0],efek,saat=dict(raung=43))
def buat():
    from kisah_hulk import kisah
    S=Aksi('hulk'); serang(S); jurus(S); gaya(S); kisah(S); return S
if __name__=='__main__':
    S=buat(); lihat(S,'jurus',[0,6,12,14,15,16,17,19,22,26,33,37,43,46,48,49,50,52,56,60,65,70],k=3,cols=6); lihat(S,'gaya',[0,5,7,10,12,14,16,18,38,41,43,46,50,56,60,66],k=4,cols=8)
