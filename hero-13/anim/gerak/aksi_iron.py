"""Iron Man: serang = sinar repulsor yang mendorong badannya sendiri mundur; jurus = bola daya dihantamkan ke lantai; gaya = layar cahaya di lengan; adegan = jentikan terakhir bersama armadanya (jentik.py, armada_iron.py); zirah = memakai zirah nanonya (pakai_zirah.py)."""
from aksi import *
import lembar
import iron as m, iron_g as g
from jentik import adegan
from pakai_zirah import zirah
CY,CW,CD=g.CY,g.CW,g.CD; EM=(246,176,82); ET=(255,236,176); EO=(214,120,40); BG=(18,58,98); EG=(112,56,20)
def tangan(P):
    e,w=m.armF.joints((57.0+P['ln']+.5*P['tw'],46+rnd(P['b'])),*P['aF']); a=math.radians(P['aF'][1]); return (57.0+P['ln'],46+rnd(P['b'])),e,(w[0]+math.sin(a)*3.4,w[1]+math.cos(a)*3.4)
def serang(S):
    """sinar repulsor dari telapak depan; dorongannya menyeret sepatunya mundur"""
    st=S.st; T=54; TB,TE=14,27; kuda=dict(lN=(-9.0,71,'flat'),lF=(7.6,71,'flat')); lur=pose(st,b=2.8,bh=2.8,ln=-1.0,aN=(-34,-6),aF=(88,92),**kuda)
    K=[(0,st,None),(4,pose(st,b=1.4,bh=1.8,ln=.4,aN=(-16,8),aF=(18,50),lN=(-5.6,69.6,'up1'),lF=(4.0,71,'flat')),ease),(8,pose(st,b=2.6,bh=3.0,ln=.6,aN=(-26,6),aF=(40,86),lN=(-9.0,71,'flat'),lF=(5.6,69.8,'up1')),ease),(12,pose(lur,b=3.2,bh=3.4,ln=.8),cepat),
       (TB,pose(lur,b=2.6,bh=2.4,ln=-1.8,aF=(92,97),aN=(-44,-20)),lin),(TB+3,pose(lur,ln=-1.4),ease),(TE,pose(lur,ln=-1.2,b=3.0,bh=3.0),ease),(TE+3,pose(lur,ln=.8,b=3.2,bh=3.6,aF=(82,84)),ease),(36,pose(lur,ln=.4,b=2.6,bh=3.0,aF=(70,92),aN=(-24,4)),ease),
       (42,pose(st,b=1.4,bh=1.4,ln=0,aN=(-14,6),aF=(26,40),lN=(-7.0,71,'flat'),lF=(5.0,69.8,'up1')),ease),(47,pose(st,b=.6,bh=.2,lN=(-4.4,69.8,'down'),lF=(3.8,71,'flat'),aF=(6,14)),ease),(T-1,st,ease)]
    dx=alur([(0,0,None),(TB,0,None),(TE,-5,cepat),(36,-5,None),(47,0,lin)]); XE=172
    def telapak(t): P=track(K,t); h_=tangan(P)[2]; return h_[0]+dx(t)+1.5,h_[1]
    asap=fx.Puffs([(TE+1+i*3,68+i*.3,48,.12,.7,1.5,15) for i in range(3)],DEBU); deb=fx.Puffs([(TB+1+i*3,38-i,72,-1.2,.3,2.0,11) for i in range(4)]+[(TB+2+i*4,56-i,72,-1.0,.25,1.7,10) for i in range(3)],DEBU)
    sp=[fx.Sparks(40+i,7,XE,47,3.2,180,76,[CW,CY,EM],(6,12),.15,TB+2+i*2,.94,1,73) for i in range(6)]
    def efek(t,P,un,ov,X,Y):
        hx,hy=telapak(t); cx,cy=g.dada(P)
        if 4<=t<TB:       # mengisi: cahaya dari reaktor mengalir ke telapak
            k=(t-4)/(TB-4); fx.orb(ov,hx,hy,1+2.4*k,[(A(CD,140),1.35),(A(CY),1.0),(A(CW),.6)]); fx.tarik(ov,t,hx,hy,8,int(5+12*k),3,20-5*k,CY,9)
            for j in range(3): u=((t*.13+j/3)%1); ov[(rnd(cx+(hx-cx)*u),rnd(cy+(hy-cy)*u))]=A(CW,230)
        if TB<=t<TE+3:
            k=min(1,(t-TB+1)/2)*(1 if t<TE else 1-(t-TE+1)/4); u=min(1,(t-TB+1)/2.5); X1=hx+(XE-hx)*u
            if k>0: fx.beam(ov,hx+1,hy,X1,3.4*k,A(CW),A(CY),A(CD,190),t,u<1); fx.disc(un,hx,hy,8*k,A(CY,86)); kilat(ov,hx,hy,int(5+2*(t%2))*(1 if k>.6 else 0),CY)
            if u>=1 and k>.3: kilat(ov,XE,hy,int(8+3*math.sin(t*2.1)),CY); q=(t-TB)%4; lingkar(ov,XE,hy,3+3.4*q,A(CW,230-50*q),1,rasio=1.5)
            for i in range(3): q=((t+i*3)%9)/9; lingkar(un,hx+8+q*(XE-hx-12),hy,6.5*k,A(CY,170*(1-q)),1,None,73,1.0) if u>=1 else None
        if TB<=t<TB+7: q=t-TB; lingkar(un,hx+3,hy,4+4*q,A(CW,225-32*q),2 if q<2 else 1,rasio=1.3)
        for z,c in asap.at(t).items(): ov.setdefault(z,c)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for s_ in sp:
            for z,c in s_.at(t).items(): ov.setdefault(z,c)
    rakit(S,'serang',K,T,lambda P,t:m.draw(P),efek,dx,saat=dict(tembak=TB+2))
def buat():
    S=Aksi('iron'); g.gaya(); g.hantam(); S.seq['jurus']=g.S.seq['jurus']; S.seq['gaya']=g.S.seq['gaya']; serang(S); adegan(S); zirah(S); lembar.semua(S); return S
if __name__=='__main__':
    S=buat(); print({k:(len(v['frames']),v.get('saat')) for k,v in S.seq.items()})
    lihat(S,'adegan',list(range(0,240,6)),k=3,cols=8); lihat(S,'jurus',list(range(0,len(S.seq['jurus']['frames']),5)),k=3,cols=8)
