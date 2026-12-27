"""Vision: jurus = sinar dari batu di dahi, lalu memadatkan tubuh dan jatuh menghantam; gaya = menembus lantai dan muncul lagi."""
from aksi import *
from aksi_udara import udara
import vision as m
KU=(255,223,63); KE=(228,184,108); KM=(255,250,206); OR=(238,132,40); HJ=(65,137,123); HB=(140,240,214)
def dahi(P): return 60.0+rnd(P['ln']),31.0+rnd(P['bh'])
def sinar(o,un,x0,y0,x1,y1,w,t,k=1.0):
    """sinar miring bertingkat dengan denyut yang mengalir ke ujung"""
    L=math.hypot(x1-x0,y1-y0); dx,dy=(x1-x0)/L,(y1-y0)/L; n=int(L*1.4)
    for i in range(n+1):
        s=i/n*L; ww=w*(.62+.38*min(1,s/9))*(1+.16*math.sin(s*.45-t*1.9)); 
        for j in range(-int((ww+1.4)*2),int((ww+1.4)*2)+1):
            q=j/2; a=abs(q); X,Y=rnd(x0+dx*s-dy*q),rnd(y0+dy*s+dx*q)
            if Y>73: continue
            if a<=ww*.42: o[(X,Y)]=A(KM,255*k)
            elif a<=ww: o.setdefault((X,Y),A(KU,250*k))
            elif a<=ww+1.2: un.setdefault((X,Y),A(OR,150*k))
def serang(S):
    """serangan cepat: batu di dahi terisi, lalu satu sinar lurus"""
    st=S.st; T=42; w=pose(st,lN=(-6.6,71,'flat'),lF=(6.0,71,'flat')); B0,B1=13,25; XE,YE=146,46
    K=[(0,st,None),(6,pose(w,b=2.0,bh=2.8,ln=-1.0,aN=(-16,14),aF=(16,34)),ease),(11,pose(w,b=2.4,bh=3.6,ln=-1.8,aN=(-24,4),aF=(24,40)),ease),(B0,pose(w,b=1.4,bh=1.6,ln=2.0,aN=(-50,-46),aF=(40,50),lN=(-8.6,71,'up1'),lF=(7.0,71,'flat')),cepat),
       (B1-1,pose(w,b=1.6,bh=1.8,ln=1.6,aN=(-46,-40),aF=(38,48),lN=(-8.6,71,'up1'),lF=(7.0,71,'flat')),ease),(33,pose(st,b=.8,bh=.8,ln=0,aN=(-14,-2),aF=(14,22)),ease),(41,st,ease)]
    Pt=lambda t:track(K,t); kn=S.kain(Pt,T,None,None,lambda i,k,t:((-30*math.exp(-((t-B0-1)/4)**2)-12*(1 if B0<t<B1 else 0)*abs(math.sin(t*.6+k*.5)))*(k/8),(-8*math.exp(-((t-B0-2)/5)**2))*(k/8)),akhir=15)
    sp=[fx.Sparks(20+i,6,XE,YE,2.8,180,80,[KM,KU,OR],(6,13),.16,B0+2+i*2,.94,1,73) for i in range(5)]
    def efek(t,P,un,ov,X,Y):
        x,y=dahi(P)
        if 3<=t<B0: k=(t-3)/(B0-3); fx.tarik(ov,t,x,y,4,int(5+12*k),2,20-6*k,KU,9); kilat(ov,x,y,1+int(4*k),KU); fx.ring(un,x,y,18*(1-k)+3,18*(1-k)+3,A(KE,170*k))
        if B0<=t<B1:
            k=min(1,(t-B0+1)/2,(B1-t)/4); u=min(1,(t-B0+1)/3); X1,Y1=x+(XE-x)*u,y+(YE-y)*u; sinar(ov,un,x+2,y,X1,Y1,2.0*k,t,1); kilat(ov,x+1,y,int(4+2*math.sin(t*1.7)),KU)
            if u>=1: kilat(ov,X1,Y1,int(6+2*math.sin(t*2.1)),KU); q=(t-B0)%5; lingkar(ov,X1,Y1,3+3*q,A(KM,220-40*q),1,rasio=1.4)
        if B0<=t<B0+6: q=t-B0; lingkar(un,x+3,y,4+4*q,A(KE,220-34*q),1)
        for s in sp:
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit(S,'serang',K,T,lambda P,t:S.G(P,0,kn(t)),efek,saat=dict(sinar=B0+1))
def jurus(S):
    st=S.st; T=134; u_=dict(lN=(-3.6,69.4,'down'),lF=(2.8,67.2,'down')); w=pose(st,lN=(-6.6,71,'flat'),lF=(6.4,71,'flat'))
    K=[(0,st,None),(8,pose(st,b=2.6,bh=3.2,aN=(-18,10),aF=(18,30)),ease),(18,pose(st,b=0,bh=-.4,aN=(-40,-24),aF=(38,30),**u_),ease),(30,pose(st,b=.4,bh=0,aN=(-54,-36),aF=(50,40),**u_),ease),(38,pose(st,b=.8,bh=1.4,ln=-1.4,aN=(-60,-30),aF=(54,30),**u_),ease),
       (41,pose(st,b=.6,bh=1.2,ln=1.6,aN=(-66,-60),aF=(48,56),**u_),cepat),(70,pose(st,b=.4,bh=.6,ln=1.2,aN=(-62,-54),aF=(46,54),**u_),ease),(76,pose(st,b=0,bh=-1.0,ln=-.6,aN=(-40,-30),aF=(40,36),**u_),ease),
       (84,pose(st,b=-.4,bh=-1.4,ln=0,aN=(-150,-172),aF=(146,170),lN=(-3.0,66,'down'),lF=(3.8,63,'down')),ease),(89,pose(st,b=-.2,bh=-1.2,ln=.4,aN=(-154,-176),aF=(150,174),lN=(-3.0,65,'down'),lF=(4.0,62,'down')),ease),
       (94,pose(w,b=8.6,bh=9.8,ln=3.0,aN=(-60,-50),aF=(24,4),lN=(-9.0,71,'up1'),lF=(8.0,71,'flat')),berat),(106,pose(w,b=8.2,bh=9.2,ln=2.8,aN=(-56,-44),aF=(24,4),lN=(-9.0,71,'up1'),lF=(8.0,71,'flat')),ease),(118,pose(st,b=.6,bh=.6,aN=(-14,-4),aF=(14,20)),ease),(133,st,ease)]
    dy0=alur([(0,0,None),(9,0,None),(22,-13,ease),(76,-13,ease),(87,-30,ease),(94,0,berat)]); dy=lambda t:dy0(t)+(1.1*math.sin((t-22)*.25) if 22<t<76 else 0)
    Pt=lambda t:track(K,t); kn=S.kain(Pt,T,None,dy,lambda i,k,t:((-26*math.exp(-((t-44)/9)**2)-12*(1 if 41<t<70 else 0)*abs(math.sin(t*.5+k*.5)))*(k/8),(-16*math.exp(-((t-92)/4)**2)+6*math.exp(-((t-20)/6)**2))*(k/8)),akhir=26)
    B0,B1=41,70; arah=alur([(B0,84,None),(B0+5,96,ease),(B1-4,176,ease),(B1,180,ease)])
    sp=[fx.Sparks(20+i,5,arah(B0+2+i*2),71,2.8,-120,50,[KM,KU,OR],(7,15),.20,B0+2+i*2,.95,1,73) for i in range(13)]+[fx.Sparks(60,34,58,70,4.6,-90,70,[KM,KE,HB],(10,22),.24,94,.95,2,73)]
    deb=fx.Puffs([(94,58+(-1)**i*(8+i*3),72,(-1)**i*(1.6+.3*i),.45+.1*i,2.8,18+i) for i in range(8)],DEBU); asap=fx.Puffs([(B0+6+i*2,arah(B0+4+i*2),70,-.1,.6,1.9,22) for i in range(12)],[(214,196,170),(160,140,124),(110,98,96)])
    def gbr(P,t):
        im=S.G(P,0,kn(t))
        if 84<=t<118:       # tubuh memadat: warnanya mengeras lalu kembali
            k=ease((t-84)/6)*(1-ease((t-104)/13)); a=im[...,:3].astype(float); l=a.mean(-1,keepdims=True); im=im.copy(); s=im[...,3]>0; im[...,:3][s]=np.round(a+(l*np.array((1.22,1.18,1.05))-a)*.55*k).clip(0,255).astype(np.uint8)[s]
        return im
    def efek(t,P,un,ov,X,Y):
        x,y=dahi(P); x+=X; y+=Y
        if 14<=t<B0: k=(t-14)/(B0-14); fx.tarik(ov,t,x,y,4,int(6+14*k),2,22-6*k,KU,11); kilat(ov,x,y,1+int(4*k*(.7+.3*math.sin(t*1.3))),KU); fx.ring(un,x,y,26*(1-k)+3,26*(1-k)+3,A(KE,160*k))
        if B0<=t<B1:
            k=min(1,(t-B0+1)/3,(B1-t)/4); X1=arah(t); sinar(ov,un,x+2,y,X1,71,2.2*k,t,1); kilat(ov,x+1,y,int(4+2*math.sin(t*1.7)),KU); kilat(ov,X1,71,int(6+2*math.sin(t*2.1)),KU); fx.shock(un,X1,72,9+2*math.sin(t),KU,200*k)
        if t>=B0+3:           # bekas terbakar di lantai: menyala lalu mendingin
            for X1 in range(86,181):
                tb=next((q for q in range(B0,B1) if arah(q)>=X1),None)
                if tb is None or t<tb: continue
                q=t-tb
                if q<34: c=KM if q<3 else KU if q<8 else OR if q<16 else (120,60,40); ov.setdefault((X1,72),A(c,255*(1-max(0,q-16)/18))); (un.setdefault((X1,71),A(OR,140*(1-q/10))) if q<10 else None)
        if 86<=t<94:
            for i in range(7): xx=48+i*3.4; h_=8+(i*5)%10; fx.line(un,xx,24+Y-h_,xx,24+Y,A(HB if i%2 else KM,120*(t-85)/8))
        if t>=94:
            q=t-94; X0=60
            if q<4: kilat(ov,X0+4,70,[14,10,6,3][q],KM)
            if q<20: u=q/20; r=8+58*(1-(1-u)**2); fx.shock(un,X0,72,r,KM,250*(1-u)); fx.shock(un,X0,72,r-3,KU,220*(1-u)); fx.shock(un,X0,72,r*.6,HB,200*(1-u),gap=5,seed=4)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for z,c in asap.at(t).items(): un.setdefault(z,c)
        for s in sp:
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit(S,'jurus',K,T,gbr,efek,None,dy,saat=dict(sinar=B0,habis=B1,hantam=94))
def gaya(S):
    st=S.st; T=140
    K=[(0,st,None),(10,pose(st,b=.6,bh=1.4,aN=(10,96),aF=(12,18)),ease),(26,pose(st,b=.4,bh=1.2,aN=(12,104),aF=(12,18)),ease),(36,pose(st,b=.2,bh=0,aN=(-22,-8),aF=(20,26)),ease),(100,pose(st,b=.2,bh=0,aN=(-22,-8),aF=(20,26)),ease),(112,pose(st,b=1.4,bh=1.6,aN=(-14,0),aF=(12,18)),ease),(139,st,ease)]
    turun=alur([(0,0,None),(42,0,None),(66,54,berat),(80,54,None),(100,-2,cepat),(108,0,ease)]); tembus=alur([(0,0,None),(8,0,None),(16,.35,ease),(28,.35,None),(40,1,ease),(98,1,None),(112,0,ease)])
    kn=S.kain(lambda t:track(K,t),T,None,None,lambda i,k,t:((3*math.sin(t*.3+k*.4)*(k/8)),(-13*(1 if 44<t<68 else 0)+9*(1 if 82<t<98 else 0))*(k/8)),akhir=30)
    def gbr(P,t):
        im=S.G(P,0,kn(t)); k=tembus(t); d=rnd(turun(t))
        if d: o=np.zeros_like(im); (o.__setitem__(slice(d,None),im[:im.shape[0]-d]) if d>0 else o.__setitem__(slice(None,d),im[-d:])); o[74:]=0; im=o
        if k>0:
            im=im.copy(); s=im[...,3]>0; Yg,Xg=np.mgrid[0:im.shape[0],0:im.shape[1]]; pita_=((Yg+t)//2)%4==0; a=im[...,:3].astype(float); l=a.mean(-1,keepdims=True)/255
            if t<30: s=s&(Xg>=56)&(Yg>=36)&(Yg<=52) if 8<=t else s&False       # mula-mula hanya tangannya
            c=a*(1-.42*k)+np.array(HB)*(.30+.8*l)*.42*k; im[...,:3][s]=np.clip(np.round(c),0,255).astype(np.uint8)[s]; al=im[...,3].astype(float); al[s]*=1-.42*k; al[s&pita_]*=1-.35*k; im[...,3]=np.clip(np.round(al/8)*8,0,255)
        return im
    def efek(t,P,un,ov,X,Y):
        if 44<=t<70 or 78<=t<102:       # riak di lantai tempat ia menembus
            for j in range(3):
                q=((t*.8+j*7)%21)/21; fx.shock(un,54,72,6+22*q,HB if j%2 else KE,210*(1-q)*min(1,(t-43)/4 if t<70 else (t-77)/4)*min(1,(70-t)/5 if t<70 else (102-t)/6))
        if 70<=t<79: fx.shock(un,54,72,4+1.5*math.sin(t*1.2),HB,150)
        if 100<=t<105: kilat(ov,*dahi(P),[3,5,4,2,1][t-100],KU)
        if 12<=t<26 and t%4<2: x,y=62,40; ov[(x+(t%7),y-(t%5))]=A(HB,200)
    rakit(S,'gaya',K,T,gbr,efek)
def buat():
    from kisah_vision import kisah
    S=Aksi('vision'); serang(S); udara(S); jurus(S); gaya(S); kisah(S); return S
if __name__=='__main__':
    S=buat(); lihat(S,'jurus',[0,8,14,20,28,34,38,41,43,46,52,58,64,69,74,82,88,91,93,94,96,99,103,109,116,126],k=3,cols=6); lihat(S,'gaya',[0,8,14,22,30,38,46,52,58,63,68,74,82,86,90,95,102,108,120],k=4,cols=7)
