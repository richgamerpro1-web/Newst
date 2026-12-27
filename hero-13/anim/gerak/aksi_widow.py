"""Black Widow: jurus = rentetan tongkat listrik, tendangan putar, sengatan lantai; gaya = putar tongkat dan kibas rambut."""
from aksi import *
import widow as m
LS=(157,255,250); LB=(111,167,214); LD=(46,120,170)
def gambar_widow(P):
    """widow.draw dengan badan condong dan kaki tendang (kF/kN = arah lutut)"""
    f=Frame(m.h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']; ln=P.get('ln',0); hN,hF=m.hips(P)
    A_,_,wf=m.armF.draw((59.4+.5*tw+ln*.85,50+b),*P['aF']); f.part(rod((wf[0]+1.2,wf[1]+1.4),P['rF'],7.0,'hjdjdj',2.0)); f.part(A_)
    x,y,k=P['lF']; L,_=leg_at(m.legF,hF,(m.CX+m.OXF+x,y),k); f.part(recolor(L,m.DK))
    x,y,k=P['lN']; L,_=leg_at(m.legN,hN,(m.CX+m.OXN+x,y),k); f.part(L)
    sw=lambda y:(P['hx']-1.0)*((y-33)/13)**1.3; lift=rnd(-.9*P['hv']); hd=rnd(ln)
    f.put(shift(shear(merge(m.SIDE,m.BODY),46,57,ln),0,b)); seal(f)
    hh=swayrows(m.HAIR,sw,'f'); top={k:c for k,c in hh.items() if k[1]<40}; low={k:c for k,c in hh.items() if k[1]>=40}
    f.put(shift(low,hd,bh+lift))
    if lift>0: f.put(shift({k:c for k,c in low.items() if k[1]==40},hd,bh))
    f.put(shift(top,hd,bh)); fx_=max(-1,min(1,rnd(.45*(P['hx']-.6)))); f.put(shift(m.FRONT,hd,bh)) if fx_>0 else None; f.put(shift(m.FRONT,hd+fx_,bh+(1 if P['hv']>.7 else 0))); f.put(shift(m.HEAD,hd,bh))
    A_,_,wn=m.armN.draw((49.6-.6*tw+ln*.85,49+b),*P['aN']); f.part(rod((wn[0]+.2,wn[1]+1.4),P['rN'],7.0,'hjdjdj',2.0)); f.part(A_); return f
def tg(P,n):
    b=rnd(P['b']); ln=P.get('ln',0); sh=(49.6-.6*P['tw']+ln*.85,49+b) if n else (59.4+.5*P['tw']+ln*.85,50+b)
    _,w=(m.armN if n else m.armF).joints(sh,*P['aN' if n else 'aF']); return (w[0]+(.2 if n else 1.2),w[1]+1.4)
def uj(P,n,r=9): x,y=tg(P,n); a=math.radians(P['rN' if n else 'rF']); return x+math.sin(a)*r,y+math.cos(a)*r
def setrum(o,x,y,r,t,n=2,s=0,c=LS):
    for i in range(n): a=fx.random.Random(s+t//2*17+i*5).uniform(0,2*math.pi); fx.drawbolt(o,fx.bolt(x,y,x+math.cos(a)*r,y+math.sin(a)*r,s+t+i,1.6,4),A(c,235))
    return o
def serang(S):
    """serangan cepat: menerjang rendah, dua sabetan tongkat listrik, lalu melompat mundur"""
    st=S.st; T=44; g=pose(st,lN=(-6.4,71,'flat'),lF=(6.0,71,'flat')); T1,T2=13,20
    K=[(0,st,None),(6,pose(g,b=3.8,bh=4.4,ln=.6,aN=(32,86),aF=(22,-66),rN=116,rF=-116,hx=1.8,hv=.4),ease),(10,pose(g,b=3.0,bh=2.8,ln=3.0,aN=(-70,-60),aF=(74,88),rN=-120,rF=96,hx=-4.0,hv=-.8,lN=(-12.4,69,'up2'),lF=(10.4,69,'flat')),lin),
       (T1,pose(g,b=2.6,bh=2.6,ln=3.4,aN=(82,98),aF=(-30,-60),rN=104,rF=-70,hx=-2.2,hv=0,lN=(-10.0,71,'up1'),lF=(9.0,71,'flat')),berat),(16,pose(g,b=3.0,bh=3.0,ln=2.8,aN=(70,80),aF=(-36,-70),rN=84,rF=-84,hx=-.6,hv=0,lN=(-10.0,71,'up1'),lF=(9.0,71,'flat')),ease),
       (T2,pose(g,b=2.4,bh=2.4,ln=3.6,aN=(-46,-60),aF=(88,104),rN=-100,rF=118,hx=.4,hv=0,lN=(-10.0,71,'up1'),lF=(9.0,71,'flat')),berat),(24,pose(g,b=3.0,bh=3.2,ln=2.6,aN=(-50,-50),aF=(74,88),rN=-94,rF=104,hx=.8,hv=.4,lN=(-10.0,71,'up1'),lF=(9.0,71,'flat')),ease),
       (28,pose(g,b=5.6,bh=6.4,ln=.6,aN=(-30,0),aF=(34,40),rN=-50,rF=60,hx=.8,hv=.8,lN=(-5.4,71,'flat'),lF=(5.0,71,'flat')),ease),(32,pose(g,b=1.0,bh=.4,ln=-.4,aN=(-70,-60),aF=(60,70),rN=-80,rF=70,hx=2.6,hv=-1,lN=(-3.4,67,'down'),lF=(4.0,65,'down')),cepat),(37,pose(st,b=3.6,bh=4.2,aN=(-32,-10),aF=(26,34),rN=-42,rF=42,hx=-.8,hv=1.0),cepat),(43,st,ease)]
    dx=alur([(0,0,None),(6,0,None),(T1,26,cepat),(16,27,ease),(T2,31,ease),(29,31,None),(36,0,lin)]); dy=lambda t:lompat_y(t,29,36,11)
    deb=fx.Puffs([(8,42,72,-1.6,.3,2.0,12),(29,80,72,1.4,.3,2.0,11),(36,48,72,-1.2,.3,1.8,7),(36,62,72,1.2,.3,1.8,7)],DEBU); sp=[fx.Sparks(3+i,14,x,y,3.2,a,70,[PUTIH,LS,LB],(6,12),.14,t0,.94,1,73) for i,(t0,x,y,a) in enumerate(((T1,101,54,-20),(T2,105,50,-40)))]
    def efek(t,P,un,ov,X,Y):
        if 4<=t<10: x,y=57+X,54; setrum(ov,x,y,5+t%3,t,2); fx.disc(ov,x,y,1.4,A(PUTIH))
        if 7<=t<=T1: garis_laju(un,48+X,36,66,20,LB,t,7,5)
        for n,(a,b_) in ((True,(T1-3,T1+3)),(False,(T2-3,T2+3))):
            if a<=t<=b_: pita(un,lambda q:(lambda Q:(uj(Q,n)[0]+dx(q),uj(Q,n)[1]+dy(q)))(track(K,q)),t,3.5,[(-3,LD),(-1,LB),(0,PUTIH),(1,LS),(3,LB)],240)
        for t0,x,y in ((T1,101,55),(T2,105,50)):
            q=t-t0
            if 0<=q<3: kilat(ov,x,y,[9,6,3][q],LS)
            if 0<=q<8: setrum(ov,x,y,8+q,t,3,t0); lingkar(ov,x,y,3+2.2*q,A(LS,220-27*q),1,rasio=1.2)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for s in sp:
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit(S,'serang',K,T,lambda P,t:gambar_widow(P),efek,dx,dy,saat=dict(satu=T1,dua=T2))
def jurus(S):
    st=S.st; T=74; g=pose(st,lN=(-6.4,71,'flat'),lF=(6.0,71,'flat'))
    K=[(0,st,None),(6,pose(g,b=3.6,bh=4.0,ln=.6,aN=(30,82),aF=(20,-64),rN=112,rF=-112,hx=1.6,hv=.8),ease),(9,pose(g,b=3.8,bh=4.4,ln=.6,aN=(32,86),aF=(22,-66),rN=116,rF=-116,hx=1.8,hv=0),ease),
       (13,pose(g,b=3.0,bh=2.8,ln=3.0,aN=(-70,-60),aF=(74,88),rN=-120,rF=96,hx=-4.0,hv=-.8,lN=(-12.4,69,'up2'),lF=(10.4,69,'flat')),lin),
       (17,pose(g,b=2.6,bh=2.6,ln=3.4,aN=(82,98),aF=(-30,-60),rN=104,rF=-70,hx=-2.2,hv=0,lN=(-10.0,71,'up1'),lF=(9.0,71,'flat')),berat),(19,pose(g,b=2.8,bh=2.8,ln=3.0,aN=(76,90),aF=(-34,-66),rN=92,rF=-80,hx=-1.0,hv=0,lN=(-10.0,71,'up1'),lF=(9.0,71,'flat')),ease),
       (23,pose(g,b=2.4,bh=2.4,ln=3.4,aN=(-46,-60),aF=(88,104),rN=-100,rF=118,hx=.4,hv=0,lN=(-10.0,71,'up1'),lF=(9.0,71,'flat')),berat),(25,pose(g,b=3.4,bh=3.8,ln=1.4,aN=(-50,-40),aF=(60,70),rN=-90,rF=90,hx=.8,hv=.6,lN=(-8.0,71,'flat'),lF=(6.0,71,'flat')),ease),
       (29,pose(g,b=.6,bh=.4,ln=-1.0,aN=(-40,-20),aF=(40,60),rN=-60,rF=60,hx=1.4,hv=0,lN=(-1.4,71,'up1'),lF=(7.0,58,'down')),cepat),
       (35,pose(g,b=.6,bh=1.0,ln=-3.6,aN=(-64,-50),aF=(20,50),rN=-80,rF=40,hx=2.4,hv=0,lN=(-1.0,71,'up1'),lF=(19.0,48,'down')),cepat),(39,pose(g,b=1.0,bh=1.6,ln=-3.2,aN=(-60,-44),aF=(22,50),rN=-76,rF=44,hx=1.8,hv=0,lN=(-1.0,71,'flat'),lF=(18.0,51,'down')),ease),
       (44,pose(g,b=4.6,bh=4.6,ln=1.0,aN=(-150,-168),aF=(150,166),rN=180,rF=180,hx=.6,hv=.8,lN=(-7.0,71,'flat'),lF=(7.0,71,'flat')),ease),
       (48,pose(g,b=9.6,bh=11.0,ln=4.0,aN=(36,16),aF=(34,20),rN=64,rF=72,hx=-1.6,hv=-1,lN=(-9.4,71,'up1'),lF=(8.4,71,'flat')),berat),(56,pose(g,b=9.2,bh=10.4,ln=3.8,aN=(36,16),aF=(34,20),rN=64,rF=72,hx=.8,hv=0,lN=(-9.4,71,'up1'),lF=(8.4,71,'flat')),ease),
       (60,pose(g,b=5.0,bh=5.0,ln=-1.0,aN=(-30,10),aF=(30,50),rN=-40,rF=60,hx=.4,hv=.6,lN=(-5.0,70,'down'),lF=(4.6,70,'down')),ease),(66,pose(g,b=2.0,bh=1.4,ln=0,aN=(-60,-40),aF=(50,60),rN=-60,rF=56,hx=2.4,hv=-1,lN=(-3.2,66,'down'),lF=(3.4,64,'down')),ease),
       (69,pose(st,b=4.0,bh=4.6,aN=(-30,-8),aF=(26,36),rN=-40,rF=40,hx=-.6,hv=1.0,lN=(-3.6,71,'flat'),lF=(2.6,71,'flat')),cepat),(73,st,ease)]
    dx=alur([(0,0,None),(9,0,None),(14,30,cepat),(17,32,ease),(23,36,ease),(26,38,ease),(58,38,None),(68,0,lin)]); dy=lambda t:lompat_y(t,58,68,19)
    deb=fx.Puffs([(10,42,72,-1.6,.3,2.0,12),(48,88,72,-1.6,.4,2.2,14),(48,106,72,1.6,.4,2.2,14),(66,46,72,-1.2,.3,1.8,7),(66,62,72,1.2,.3,1.8,7)],DEBU)
    sp=[fx.Sparks(3+i,14,x,y,3.2,a,70,[PUTIH,LS,LB],(6,12),.14,t0,.94,1,73) for i,(t0,x,y,a) in enumerate(((17,106,54,-20),(23,110,50,-40),(35,116,44,-30),(48,98,70,-90),(48,104,70,-90)))]
    def gbr(P,t):
        f=gambar_widow(P)
        if 27<=t<=32: k=math.cos(2*math.pi*(t-26)/7); return pusing(f.rgba(),55.6,k)      # satu putaran badan sebelum tendangan
        return f
    def efek(t,P,un,ov,X,Y):
        if t<13 and t>=5: x,y=57,54; setrum(ov,x,y,5+t%3,t,2); fx.disc(ov,x,y,1.4,A(PUTIH))
        if 10<=t<=15: garis_laju(un,48+X,36,66,22,LB,t,7,5)
        for n,(a,b_) in ((True,(14,20)),(False,(20,25))):
            if a<=t<=b_: pita(un,lambda q:(lambda Q:(uj(Q,n)[0]+dx(q),uj(Q,n)[1]))(track(K,q)),t,3.5,[(-3,LD),(-1,LB),(0,PUTIH),(1,LS),(3,LB)],240)
        for t0,x,y in ((17,106,55),(23,110,50),(35,116,43)):
            q=t-t0
            if 0<=q<3: kilat(ov,x,y,[9,6,3][q],LS)
            if 0<=q<7: setrum(ov,x,y,8+q,t,3,t0)
        if 31<=t<=37: pita(un,lambda q:(lambda Q:(m.CX+m.OXF+Q['lF'][0]+dx(q)+2,Q['lF'][1]))(track(K,q)),t,4,[(-3,LD),(-1,LB),(0,PUTIH),(2,LS)],220)
        if 40<=t<48: k=(t-40)/8; fx.tarik(ov,t,56+X,26+P['b'],3,int(12*k)+2,2,18,LS,9); setrum(ov,56+X,28+P['b'],5+3*k,t,2,9)
        if t>=48:
            q=t-48; X0=101
            if q<3: kilat(ov,X0,70,[13,9,5][q],LS)
            if q<18: u=q/18; r=6+50*(1-(1-u)**2); fx.shock(un,X0,72,r,PUTIH,250*(1-u)); fx.shock(un,X0,72,r-3,LS,220*(1-u)); fx.shock(un,X0,72,r*.62,LB,200*(1-u),gap=5,seed=7)
            if q<16:
                for i in range(6): R=fx.random.Random(i*3+q//2); s=(-1)**i; a=X0+s*(5+q*2.0+i*2); fx.drawbolt(un,fx.bolt(X0+s*3,71,a,72-R.uniform(0,3),i+q//2,2.4),A(LS,240*(1-q/16)))
                for i in range(4): x=X0+(-1)**i*(10+i*7); fx.drawbolt(un,fx.bolt(x,72,x+R.uniform(-3,3),72-(20-q)*(.5+.2*i)*.8,q//2*3+i,2.6),A(LS,220*(1-q/16)))
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for s in sp:
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit(S,'jurus',K,T,gbr,efek,dx,dy,saat=dict(kena=17,tendang=35,hantam=48))
def gaya(S):
    st=S.st; T=66
    K=[(0,st,None),(6,pose(st,b=1.6,bh=1.6,aN=(-4,60),aF=(20,24),rN=60),ease),(10,pose(st,b=1.2,bh=1.0,aN=(6,96),rN=120),ease),(28,pose(st,b=1.2,bh=.8,aN=(8,100),rN=120+360*3),lin),(32,pose(st,b=1.0,bh=.8,aN=(2,88),rN=1230),cepat),
       (38,pose(st,b=1.4,bh=1.0,aN=(-20,20),rN=1080-30,hx=0,hv=0),ease),(43,pose(st,b=.6,bh=-.4,aN=(-60,-20),rN=1080-50,aF=(24,20),hx=3.4,hv=-1.2),cepat),(48,pose(st,b=1.2,bh=1.4,aN=(-52,-34),rN=1080-50,hx=-3.6,hv=.8),ease),(53,pose(st,b=.8,bh=.6,aN=(-44,-28),rN=1080-48,hx=1.6,hv=0),ease),(58,pose(st,b=1.0,bh=1.0,aN=(-38,-22),rN=1080-46,hx=-.6),ease),(65,pose(st,rN=1080-46),ease)]
    def efek(t,P,un,ov,X,Y):
        if 9<=t<=33: pita(un,lambda q:uj(track(K,q),True),t,5,[(-2,LD),(-1,LB),(0,PUTIH),(1,LS)],225); pita(un,lambda q:uj(track(K,q),True,-3),t,4,[(0,LB)],150)
        if 29<=t<=36: x,y=uj(P,True); setrum(ov,x,y,5,t,2,4)
        if 43<=t<49: x=66+(t-43)*.4; kilat(ov,63,40,max(1,[2,4,5,4,2,1][t-43]),PUTIH) if False else None
    rakit(S,'gaya',K,T,lambda P,t:gambar_widow(P),efek)
def buat():
    from kisah_widow import kisah
    S=Aksi('widow'); serang(S); jurus(S); gaya(S); kisah(S); return S
if __name__=='__main__':
    S=buat(); lihat(S,'jurus',[0,6,9,11,13,15,17,18,20,22,23,25,27,28,29,31,33,35,38,42,44,46,48,49,51,55,59,63,66,69],k=3,cols=6); lihat(S,'gaya',[0,8,12,14,16,18,22,30,34,40,43,45,48,51,55,60],k=4,cols=8)
