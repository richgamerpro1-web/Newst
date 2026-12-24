"""Captain America: jurus = terjang perisai; gaya = lempar-tangkap perisai sambil hormat."""
from aksi import *
import cap as m
BIRU=(86,111,191); MERAH=(214,40,64)
OTOT={'c':'b'}
def gambar_cap(P,perisai=True,sh=None,depan=False):
    """cap.draw dengan perisai yang bisa lepas (sh = potongan perisai yang sudah ditempatkan)"""
    f=Frame(m.h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']; hx=rnd(P.get('hx',0)); ln=P.get('ln',0)
    hN,hF=m.hips(P)
    A_,_,wf=m.armF.draw((58.6+.6*tw+ln*.9,44+b),*P['aF']); f.part(A_)
    x,y,k=P['lF']; L,_=leg_at(m.legF,hF,(m.CX+m.OXF+x,y),k); f.part(recolor(L,m.FARLEG))
    x,y,k=P['lN']; L,_=leg_at(m.legN,hN,(m.CX+m.OXN+x,y),k); f.part(L)
    f.put(shift(shear(merge(m.SIDE,m.BODY),43,57,ln),0,b)); f.put(shift(m.NECK,rnd(ln),b)); f.put(shift(m.HEAD,rnd(ln)+hx,bh)); seal(f)
    if sh is not None: f.put(sh)
    elif perisai: f.put(shift(m.SHIELD,rnd(P['sx']+ln),rnd(P['sy'])))
    A_,_,wn=m.armN.draw((44.1-.8*tw+ln*.9,44+b),*P['aN']); f.part(A_)
    return f,wn,wf
SX0,SX1=lebar(m.SHIELD); SCX=(SX0+SX1)/2; SCY=53.5
def jurus(S):
    st=S.st; T=62
    K=[(0,st,None),(7,pose(st,b=4.2,bh=4.8,ln=-1.2,aN=(-62,-26),aF=(34,82),sx=-3.6,sy=4.0),ease),(10,pose(st,b=4.6,bh=5.2,ln=-1.4,aN=(-66,-30),aF=(34,84),sx=-4,sy=4.4),ease),
       (13,pose(st,b=2.4,bh=2.6,ln=2.4,aN=(-70,-58),aF=(66,92),sx=5.0,sy=1.4,lN=(-13.0,70,'up2'),lF=(11.0,68,'flat')),lin),
       (17,pose(st,b=1.8,bh=2.0,ln=3.0,aN=(-74,-64),aF=(76,94),sx=7.4,sy=.6,lN=(-12.0,68.5,'down'),lF=(12.0,69,'flat')),lin),
       (19,pose(st,b=3.4,bh=3.0,ln=2.2,aN=(-52,-30),aF=(70,92),sx=5.0,sy=2.0,lN=(-10.4,71,'up1'),lF=(9.6,71,'flat')),lin),
       (23,pose(st,b=5.4,bh=6.2,ln=1.6,aN=(-40,-8),aF=(28,70),sx=1.0,sy=8.4,lN=(-10.4,71,'up1'),lF=(9.6,71,'flat')),ease),
       (28,pose(st,b=-1.4,bh=-2.2,ln=.6,aN=(-34,-10),aF=(134,152),sx=2.0,sy=-20.0,lN=(-9.6,71,'up2'),lF=(9.6,71,'flat')),cepat),
       (32,pose(st,b=-1.0,bh=-1.8,ln=.4,aN=(-30,-8),aF=(140,156),sx=.6,sy=-21.4,lN=(-9.4,71,'up2'),lF=(9.6,71,'flat')),ease),
       (36,pose(st,b=5.8,bh=6.4,ln=3.0,aN=(-56,-34),aF=(58,64),sx=5.6,sy=8.4,lN=(-10.4,71,'up1'),lF=(9.6,71,'flat')),berat),
       (41,pose(st,b=5.4,bh=6.0,ln=2.6,aN=(-50,-26),aF=(56,64),sx=5.2,sy=8.4,lN=(-10.4,71,'up1'),lF=(9.6,71,'flat')),ease),
       (44,pose(st,b=3.0,bh=2.4,ln=-1.4,aN=(-20,10),aF=(40,60),sx=1.4,sy=3.0,lN=(-6.0,70,'down'),lF=(6.0,71,'up1')),ease),
       (49,pose(st,b=2.6,bh=2.0,ln=-.6,aN=(-64,-40),aF=(56,80),sx=2.0,sy=1.4,lN=(-4.6,65,'down'),lF=(5.6,63,'down')),ease),
       (53,pose(st,b=2.0,bh=1.4,ln=0,aN=(-54,-30),aF=(40,66),sx=1.0,sy=1.4),ease),(56,pose(st,b=4.4,bh=5.0,ln=.6,aN=(-22,10),aF=(24,46),sx=0,sy=4.2),ease),(61,st,ease)]
    dx=alur([(0,0,None),(10,0,None),(13,16,berat),(17,37,lin),(19,40,cepat),(41,40,lin),(43,38,lin),(53,0,lambda u:u)]); dy=lambda t:lompat_y(t,12,18,3.2)+lompat_y(t,43,53,15)
    deb=fx.Puffs([(11,42,72,-1.6,.3,2.4,14),(12,47,72,-1.1,.5,2.0,14),(18,92,72,1.0,.3,2.0,12),(36,100,72,1.9,.35,2.6,16),(36,90,72,-1.9,.35,2.6,16),(53,46,72,-1.4,.3,2.2,12),(53,60,72,1.4,.3,2.2,12)],DEBU)
    s1=fx.Sparks(3,18,113,52,3.6,-20,70,[PUTIH,(214,226,250),BIRU],(7,14),.16,18,.94,1,73); s2=fx.Sparks(4,26,106,70,3.8,-90,70,[PUTIH,(255,214,120),MERAH],(8,16),.22,36,.94,1,73)
    fr=[]
    for t,P in enumerate(act(K,T)):
        P=tanah(m,P) if dy(t)==0 else P; f,_,_=gambar_cap(P); X,Y=dx(t),dy(t); un=deb.at(t); ov={}
        if 13<=t<=18: garis_laju(un,48+X,32,66,26,(206,220,250),t,8,3)
        if t in(18,19): kilat(ov,113,51,[9,6][t-18],(190,214,255))
        if 18<=t<27: r=3+17*(1-(1-(t-18)/9)**2); fx.ring(ov,112,51,r*.45,r,A((214,228,255),230*(1-(t-18)/9)),w=2 if t<21 else 1)
        if 24<=t<=30 or 33<=t<=38: pita(un,lambda q:(SCX+dx(q)+track(K,q)['sx']+track(K,q)['ln'],SCY+track(K,q)['sy']),t,4.5 if t<30 else 3.5,[(-6,MERAH),(-5,MERAH),(-3,PUTIH),(-2,PUTIH),(0,BIRU),(1,BIRU),(3,PUTIH),(5,MERAH),(6,MERAH)],220)
        if t in(36,37): kilat(ov,107,70,[10,7][t-36],(255,226,150))
        if 36<=t<50: u=(t-36)/14; r=6+40*(1-(1-u)**2); fx.shock(un,105,72,r,(226,236,255),240*(1-u)); fx.shock(un,105,72,r*.66,BIRU,200*(1-u),gap=4,seed=5)
        for z in (s1,s2):
            for q,c in z.at(t).items(): ov.setdefault(q,c)
        fr.append(stage(f,un,ov,X,Y))
    S.add('jurus',fr,saat=dict(hantam=36,kena=18))
def gaya(S):
    st=S.st; T=66; T0,T1=13,43; H=46
    K=[(0,st,None),(6,pose(st,b=3.2,bh=3.4,aF=(20,40),sx=-1.0,sy=5.0),ease),(9,pose(st,b=3.6,bh=3.8,aF=(16,34),sx=-1.6,sy=5.6),ease),(13,pose(st,b=-1.2,bh=-1.6,aF=(118,150),aN=(-34,-14),sx=0,sy=-12),berat),
       (17,pose(st,b=0,bh=-.8,aF=(132,158),aN=(-30,-8)),ease),(23,pose(st,b=.4,bh=0,aF=(26,40),aN=(-70,40)),ease),(27,pose(st,b=.2,bh=-.6,aF=(20,30),aN=(-116,130)),ease),(34,pose(st,b=.4,bh=-.4,aF=(20,30),aN=(-118,132)),ease),
       (37,pose(st,b=.8,bh=0,aF=(60,110),aN=(-74,40)),ease),(42,pose(st,b=-.4,bh=-1.0,aF=(112,146),aN=(-26,0)),ease),(45,pose(st,b=2.6,bh=2.6,aF=(74,112),aN=(-32,-8),sx=0,sy=-2),cepat),(50,pose(st,b=3.4,bh=3.8,aF=(26,48),aN=(-30,-4),sx=.6,sy=3.4),ease),(57,pose(st,b=.4,bh=.2,aF=(14,28),sx=0,sy=.2),ease),(65,st,ease)]
    fr=[]; sp=fx.Sparks(8,9,66,24,1.6,-90,120,[PUTIH,(214,226,250)],(6,11),.10,T1,.95,1)
    def pusat(t):       # lintasan perisai: parabola dari tangan ke atas kepala, kembali ke tangan
        u=(t-T0)/(T1-T0); x=66+5*math.sin(math.pi*u)*0+(68-66)*u; y0,y1=36.5,29.5; return x,y0+(y1-y0)*u-H*4*u*(1-u)*.62
    for t,P in enumerate(act(K,T)):
        P=tanah(m,P); ov={}; un={}; b=rnd(P['b'])
        if t<=T0: f,_,_=gambar_cap(P)
        elif t<T1:
            x,y=pusat(t); th=2*math.pi*2.5*(t-T0)/(T1-T0); q=putar(m.SHIELD,th,'f',SCX); f,_,_=gambar_cap(P,sh={})
            f.put(shift(q,rnd(x-SCX),rnd(y-SCY)))
            if t<T0+6 or t>T1-7:
                for i in range(1,4): X,Y=pusat(t-i*.9); [un.setdefault((rnd(X)+j,rnd(Y+(6 if t<T0+15 else -6))),A((206,220,250),120-34*i)) for j in range(-3,4)]
        else:
            x,y=pusat(T1); u=ease((t-T1)/7); P2=dict(P); q=shift(m.SHIELD,rnd((x-SCX)*(1-u)+P['sx']*u),rnd((y-SCY)*(1-u)+P['sy']*u)); f,_,_=gambar_cap(P,sh=q)
        for q,c in sp.at(t).items(): ov[q]=c
        fr.append(stage(f,un,ov))
    S.add('gaya',fr)
def buat(): S=Aksi('cap'); jurus(S); gaya(S); return S
if __name__=='__main__':
    S=buat(); lihat(S,'jurus',list(range(0,62,3))[:21],k=4,cols=5); lihat(S,'gaya',list(range(0,66,4)),k=5,cols=9)
