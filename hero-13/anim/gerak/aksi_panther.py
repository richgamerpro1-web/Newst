"""Black Panther: jurus = terkaman tiga cakaran lalu ledakan energi; gaya = meregang seperti kucing."""
from aksi import *
import panther as m
UN=(186,120,255); UT=(124,66,214); UG=(70,34,140); PT=(240,236,255)
def gambar_panther(P,nyala=0.0,t=0):
    """panther.draw; nyala 0..1 = garis kostum menyala ungu, mengalir dari bawah ke atas"""
    f=m.draw({**P,'lean':P.get('ln',P.get('lean',0))}); im=f.rgba()
    if nyala>0:
        a=im[...,:3].astype(int); lit=(a.min(-1)>84)&(im[...,3]>0); ys,xs=np.where(lit)
        for y,x in zip(ys,xs):
            k=nyala*(.55+.45*math.cos(2*math.pi*(y/16+t*.09))); c=np.array(PT if k>.8 else UN); im[y,x,:3]=np.round(a[y,x]*(1-min(1,k*1.2))+c*min(1,k*1.2))
    return im
def th(P,n):
    b=rnd(P['b']); ln=P.get('ln',0); sh=(48.0+ln*.8-1.0*P['tw'],47+b) if n else (60.2+ln*.8+.9*P['tw'],48+b)
    _,w=(m.armN if n else m.armF).joints(sh,*P['aN' if n else 'aF']); a=math.radians(P['aN' if n else 'aF'][1]); return w[0]+math.sin(a)*4,w[1]+math.cos(a)*4
CAKAR=[(-4,UT),(-3,UN),(0,UN),(1,PT),(4,UN),(5,UT)]
def bekas(o,x0,y0,x1,y1,q,L=11,lengkung=5):
    """tiga garis cakar melengkung yang tertinggal di udara lalu memudar dari ekornya"""
    if not 0<=q<L: return o
    d=math.hypot(x1-x0,y1-y0); nx,ny=-(y1-y0)/d,(x1-x0)/d; a=255*(1-q/L)**.8; awal=min(.85,q/L*1.1)
    for j,k in enumerate((-5,0,5)):
        n=int(d*1.5); s=abs(k)*.02
        for i in range(n+1):
            u=i/n
            if u<awal+s or u>1-s: continue
            z=lengkung*math.sin(math.pi*u); x,y=x0+(x1-x0)*u+nx*(k+z),y0+(y1-y0)*u+ny*(k+z); w=2 if .2<u<.85 and q<5 else 1
            for e in range(w): o[(rnd(x+nx*e),rnd(y+ny*e))]=A(PT if e==0 and q<6 else UN,a)
            o.setdefault((rnd(x-nx),rnd(y-ny)),A(UT,a*.7))
    return o
def serang(S):
    """serangan cepat: menerkam, dua cakaran bersilang, lalu melompat mundur"""
    st=S.st; T=42; g=pose(st,lN=(-9.8,71,'flat'),lF=(8.6,71,'flat')); T1,T2=14,20
    K=[(0,st,None),(6,pose(g,b=6.8,bh=8.0,ln=2.6,aN=(-88,-56),aF=(66,30),lN=(-12.4,71,'up1')),ease),(10,pose(g,b=1.2,bh=.8,ln=4.4,aN=(-140,-170),aF=(92,96),lN=(-15.0,66,'up2'),lF=(9.4,63,'down')),lin),(12,pose(g,b=1.6,bh=1.8,ln=4.8,aN=(-150,-186),aF=(76,66),lN=(-15.0,65,'down'),lF=(10.0,65,'down')),lin),
       (T1,pose(g,b=3.8,bh=4.4,ln=4.4,aN=(58,40),aF=(-10,20),lN=(-11.6,71,'up1'),lF=(10.6,71,'flat')),berat),(17,pose(g,b=4.0,bh=4.6,ln=4.0,aN=(38,8),aF=(120,150),lN=(-11.6,71,'up1'),lF=(10.6,71,'flat')),ease),(T2,pose(g,b=4.6,bh=5.2,ln=4.8,aN=(-30,-10),aF=(54,22),lN=(-11.6,71,'up1'),lF=(10.6,71,'flat')),berat),
       (24,pose(g,b=5.6,bh=6.6,ln=3.2,aN=(-24,0),aF=(40,16),lN=(-11.0,71,'up1'),lF=(10.6,71,'flat')),ease),(28,pose(g,b=1.0,bh=.4,ln=0,aN=(-76,-60),aF=(72,60),lN=(-5.6,66,'down'),lF=(6.0,64,'down')),cepat),(33,pose(g,b=5.0,bh=6.0,ln=1.0,aN=(-44,-20),aF=(38,18)),cepat),(41,st,ease)]
    dx=alur([(0,0,None),(7,0,None),(T1,28,lin),(T2,32,ease),(25,32,None),(32,0,lin)]); dy=lambda t:lompat_y(t,7,T1,10)+lompat_y(t,25,32,11)
    deb=fx.Puffs([(7,40,72,-1.8,.3,2.2,13),(T1,78,72,-1.0,.3,2.0,11),(T1,98,72,1.4,.3,2.0,11),(32,44,72,-1.2,.3,1.9,7),(32,62,72,1.2,.3,1.9,7)],DEBU); sp=[fx.Sparks(5+i,12,x,y,3.0,a,60,[PT,UN,UT],(6,12),.10,t0,.94,1,73) for i,(t0,x,y,a) in enumerate(((T1,106,60,10),(T2,108,62,30)))]
    def efek(t,P,un,ov,X,Y):
        if 8<=t<=T1: garis_laju(un,46+X,34+Y,66+Y,22,(150,140,190),t,8,6)
        if 3<=t<=8: x,y=th(P,True); kilat(ov,x,y,[2,3,4,3,2,1][t-3],PT)
        for n,(a,b_) in ((True,(T1-3,T1+1)),(False,(T2-3,T2+1))):
            if a<=t<=b_: pita(un,lambda q:(lambda Q:(th(Q,n)[0]+dx(q),th(Q,n)[1]+dy(q)))(track(K,q)),t,3.0,CAKAR,220)
        bekas(ov,92,34,116,64,t-(T1-1),12,-5); bekas(ov,120,30,104,66,t-(T2-1),12,5)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for s in sp:
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit(S,'serang',K,T,lambda P,t:gambar_panther(P,.55*max(0,1-abs(t-T2)/7),t),efek,dx,dy,saat=dict(satu=T1,dua=T2))
def jurus(S):
    st=S.st; T=74; g=pose(st,lN=(-9.8,71,'flat'),lF=(8.6,71,'flat')); ln='ln'
    K=[(0,st,None),(8,pose(g,b=6.6,bh=7.6,ln=2.4,aN=(-84,-54),aF=(66,30),lN=(-12.4,71,'up1')),ease),(11,pose(g,b=7.2,bh=8.4,ln=2.6,aN=(-90,-58),aF=(68,30),lN=(-12.6,71,'up1')),ease),
       (14,pose(g,b=1.0,bh=.6,ln=4.4,aN=(-140,-170),aF=(96,104),lN=(-15.0,67,'up2'),lF=(9.0,62,'down')),lin),(18,pose(g,b=1.4,bh=1.4,ln=4.8,aN=(-150,-186),aF=(80,70),lN=(-15.0,64,'down'),lF=(10.0,64,'down')),lin),
       (21,pose(g,b=3.8,bh=4.4,ln=4.4,aN=(58,40),aF=(-10,20),lN=(-11.6,71,'up1'),lF=(10.6,71,'flat')),berat),(24,pose(g,b=4.0,bh=4.6,ln=4.0,aN=(40,10),aF=(120,150),lN=(-11.6,71,'up1'),lF=(10.6,71,'flat')),ease),
       (28,pose(g,b=4.6,bh=5.2,ln=4.8,aN=(-30,-10),aF=(56,24),lN=(-11.6,71,'up1'),lF=(10.6,71,'flat')),berat),(31,pose(g,b=5.4,bh=6.2,ln=3.0,aN=(-10,30),aF=(30,10),lN=(-11.0,71,'up1'),lF=(10.6,71,'flat')),ease),
       (35,pose(g,b=0,bh=-1.4,ln=2.0,aN=(138,160),aF=(-30,10),lN=(-10.6,71,'up2'),lF=(10.6,71,'flat')),cepat),(38,pose(g,b=.4,bh=-1.0,ln=1.8,aN=(142,166),aF=(-32,8),lN=(-10.6,71,'up2'),lF=(10.6,71,'flat')),ease),
       (44,pose(g,b=3.0,bh=2.4,ln=0,aN=(-58,40),aF=(60,-30),lN=(-10.2,71,'flat'),lF=(10.2,71,'flat')),ease),(47,pose(g,b=6.4,bh=7.6,ln=1.6,aN=(-40,60),aF=(44,-50),lN=(-10.2,71,'flat'),lF=(10.2,71,'flat')),ease),
       (51,pose(g,b=.8,bh=-.4,ln=-.6,aN=(-112,-124),aF=(108,122),lN=(-10.2,71,'flat'),lF=(10.2,71,'flat')),cepat),(57,pose(g,b=1.2,bh=.4,ln=-.4,aN=(-106,-116),aF=(102,114),lN=(-10.2,71,'flat'),lF=(10.2,71,'flat')),ease),
       (60,pose(g,b=4.8,bh=5.0,ln=1.0,aN=(-50,-20),aF=(40,30)),ease),(65,pose(g,b=1.4,bh=.8,ln=0,aN=(-70,-60),aF=(70,60),lN=(-5.4,65,'down'),lF=(5.6,63,'down')),ease),(69,pose(g,b=4.6,bh=5.4,ln=.8,aN=(-40,-16),aF=(36,20)),cepat),(73,st,ease)]
    dx=alur([(0,0,None),(11,0,None),(20,34,lin),(28,38,ease),(35,41,ease),(60,41,None),(69,0,lin)]); dy=lambda t:lompat_y(t,11,20,11)+lompat_y(t,60,69,17)
    deb=fx.Puffs([(11,40,72,-1.8,.3,2.2,13),(20,84,72,-1.0,.3,2.0,11),(20,104,72,1.4,.3,2.0,11),(51,82,72,-2.2,.5,2.8,16),(51,110,72,2.2,.5,2.8,16),(66,44,72,-1.2,.3,1.9,7),(66,64,72,1.2,.3,1.9,7)],DEBU)
    sp=[fx.Sparks(5+i,12,x,y,3.0,a,60,[PT,UN,UT],(6,12),.10,t0,.94,1,73) for i,(t0,x,y,a) in enumerate(((21,112,60,10),(28,116,62,30),(35,116,34,-60)))]+[fx.Sparks(9,34,96,50,4.4,-90,180,[PT,UN,UT],(8,18),.08,51,.94,2,73)]
    def gbr(P,t): return gambar_panther(P,0 if t<21 or t>=66 else min(1,(t-20)/26) if t<51 else max(0,1-(t-51)/14),t)
    def efek(t,P,un,ov,X,Y):
        if 12<=t<=19: garis_laju(un,46+X,34+Y,66+Y,24,(150,140,190),t,8,6)
        if 5<=t<=10: x,y=th(P,True); kilat(ov,x,y,[2,3,4,3,2,1][t-5],PT)
        for n,(a,b_) in ((True,(18,22)),(False,(24,29)),(True,(31,36))):
            if a<=t<=b_: pita(un,lambda q:(lambda Q:(th(Q,n)[0]+dx(q),th(Q,n)[1]+dy(q)))(track(K,q)),t,3.0,CAKAR,220)
        bekas(ov,94,34,118,64,t-20,12,-5); bekas(ov,112,30,102,66,t-27,12,5); bekas(ov,98,66,120,32,t-34,13,4)
        if 40<=t<51: k=(t-40)/11; fx.tarik(ov,t,55+X,50+P['b'],8,int(16*k)+3,2,24,UN,9); fx.ring(un,55+X,50+P['b'],24*(1-k)+4,24*(1-k)+4,A(UN,200*k))
        if t>=51:
            q=t-51
            if q<4: fx.disc(un,55+X,50,[13,18,21,22][q],A(PT if q<2 else UN,[230,170,110,50][q]))
            if q<16: u=q/16; r=8+54*(1-(1-u)**2.2); lingkar(un,55+X,50,r,A(PT,250*(1-u)),2 if q<6 else 1); lingkar(un,55+X,50,max(1,r-4),A(UN,220*(1-u))); lingkar(un,55+X,50,r*.62,A(UT,200*(1-u)),1,lambda d:(d+q*9)%45<15); fx.shock(un,55+X,72,r*1.15,UN,230*(1-u)); fx.shock(un,55+X,72,r*.7,UG,220*(1-u),gap=5,seed=6)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for s in sp:
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit(S,'jurus',K,T,gbr,efek,dx,dy,saat=dict(kena=21,ledak=51))
def gaya(S):
    st=S.st; T=72
    K=[(0,st,None),(8,pose(st,b=3.0,bh=3.4,ln=1.6,aN=(-30,10),aF=(40,50)),ease),(20,pose(st,b=8.4,bh=12.4,ln=6.4,aN=(74,66),aF=(70,60),lN=(-10.4,71,'flat'),lF=(5.8,71,'flat')),ease),(28,pose(st,b=8.8,bh=13.2,ln=6.8,aN=(78,70),aF=(74,64),lN=(-10.4,71,'flat'),lF=(5.8,71,'flat')),ease),
       (38,pose(st,b=.4,bh=-1.4,ln=-2.4,aN=(-140,-178),aF=(148,186)),ease),(47,pose(st,b=.2,bh=-1.8,ln=-2.8,aN=(-146,-186),aF=(152,192)),ease),(54,pose(st,b=2.4,bh=2.6,ln=.4,aN=(-20,80),aF=(44,20)),ease),(60,pose(st,b=2.0,bh=2.0,ln=.4,aN=(-16,96),aF=(44,18)),ease),(71,st,ease)]
    def efek(t,P,un,ov,X,Y):
        if 40<=t<48:
            for n in (True,False): x,y=th(P,n); kilat(ov,x,y,[1,2,3,4,3,2,1,1][t-40],PT)
        if 54<=t<62: x,y=th(P,True); kilat(ov,x+1,y,[1,2,4,5,4,3,2,1][t-54],PT); 
    rakit(S,'gaya',K,T,lambda P,t:gambar_panther(P),efek)
def buat():
    from kisah_panther import kisah
    S=Aksi('panther'); serang(S); jurus(S); gaya(S); kisah(S); return S
if __name__=='__main__':
    S=buat(); lihat(S,'jurus',[0,5,8,11,13,16,18,20,21,23,25,27,28,30,33,35,37,41,45,48,50,51,52,54,57,61,65,69],k=3,cols=6); lihat(S,'gaya',[0,6,12,20,28,33,38,43,47,52,57,64],k=4,cols=6)
