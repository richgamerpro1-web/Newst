"""Spider-Man (tanpa jaring sama sekali): jurus = sapuan kaki, handspring, pukulan naik, salto mundur; gaya = jongkok, firasat bahaya, garuk kepala."""
from aksi import *
import spider as m
MR=(248,37,76); MB=(66,102,191); MT=(143,16,49); PT=(249,249,249); BM=(150,196,255)
def ujung(P,k):
    """telapak kaki atau kepalan dalam koordinat rig"""
    if k in('lN','lF'): x,y,_=P[k]; return m.CX+(m.OXN if k=='lN' else m.OXF)+x+2,y+1
    b=rnd(P['b']); n=k=='aN'; sh=(44.4+P['ln']-.7*P['tw'],45.0+b) if n else (54.0+P['ln']+.5*P['tw'],46+b); _,w=(m.armN if n else m.armF).joints(sh,*P[k]); a=math.radians(P[k][1]); return w[0]+math.sin(a)*3,w[1]+math.cos(a)*3
JK=dict(b=9.0,bh=10.0,ln=2.0,tw=0,aN=(8,18),aF=(40,14),lN=(-7.6,71,'up1'),lF=(7.4,71,'flat'),hx=.6)       # jongkok bertumpu
def serang(S):
    """serangan cepat: menerjang, pukulan lurus, tendangan samping, lalu melompat mundur"""
    st=S.st; T=44; TP,TT=12,20
    K=[(0,st,None),(6,pose(st,b=6.0,bh=6.8,ln=1.2,aN=(-46,-28),aF=(36,60)),ease),(9,pose(st,b=3.2,bh=3.4,ln=4.0,aN=(-74,-60),aF=(66,80),lN=(-13.0,69,'up2'),lF=(9.0,68,'flat')),lin),
       (TP,pose(st,b=3.4,bh=3.8,ln=3.8,aN=(84,93),aF=(-30,16),lN=(-10.4,71,'up1'),lF=(9.0,71,'flat')),cepat),(15,pose(st,b=3.6,bh=4.0,ln=3.2,aN=(76,86),aF=(-24,20),lN=(-10.4,71,'up1'),lF=(9.0,71,'flat')),ease),
       (18,pose(st,b=2.0,bh=2.2,ln=.6,aN=(-10,40),aF=(30,70),lN=(-3.0,71,'up1'),lF=(6.4,62,'down')),ease),(TT,pose(st,b=.8,bh=1.0,ln=-2.4,aN=(-58,-40),aF=(26,56),lN=(-1.4,71,'up1'),lF=(15.6,52,'down')),cepat),(24,pose(st,b=1.0,bh=1.4,ln=-2.0,aN=(-54,-34),aF=(28,56),lN=(-1.4,71,'up1'),lF=(14.6,54,'down')),ease),
       (28,pose(st,b=6.2,bh=7.0,ln=1.0,aN=(-20,20),aF=(26,50),lN=(-6.0,71,'flat'),lF=(6.4,71,'flat')),ease),(32,pose(st,b=.4,bh=.2,ln=-.6,aN=(-96,-110),aF=(92,110),lN=(-4.4,67,'down'),lF=(5.4,65,'down')),cepat),(37,pose(st,b=5.0,bh=5.8,ln=1.0,aN=(-24,8),aF=(28,44)),cepat),(43,st,ease)]
    dx=alur([(0,0,None),(6,0,None),(TP,24,cepat),(15,25,ease),(TT,29,ease),(29,29,None),(36,0,lin)]); dy=lambda t:lompat_y(t,7,12,3)+lompat_y(t,29,36,10)
    deb=fx.Puffs([(7,42,72,-1.8,.3,2.2,12),(12,68,72,-1.2,.3,2.0,11),(29,74,72,1.4,.3,2.2,12),(36,42,72,-1.4,.3,2.0,7),(36,60,72,1.4,.3,2.0,7)],DEBU); sp=[fx.Sparks(4,14,96,50,3.0,-10,60,[PUTIH,MR,BM],(6,12),.14,TP,.94,1,73),fx.Sparks(7,18,104,52,3.4,-30,64,[PUTIH,MR,BM],(7,14),.14,TT,.94,1,73)]
    def kaki(q): Q=track(K,q); x,y=ujung(Q,'lF'); return x+dx(q),y+dy(q)
    def efek(t,P,un,ov,X,Y):
        if 7<=t<=TP+1: garis_laju(un,42+X,38+P['b'],70,20,BM,t,7,4)
        if TP-1<=t<=TP+2: pita(un,lambda q:(lambda Q:(ujung(Q,'aN')[0]+dx(q),ujung(Q,'aN')[1]+dy(q)))(track(K,q)),t,3,[(-2,MR),(0,PT),(2,MB)],210)
        if TP<=t<TP+3: kilat(ov,96,49,[8,6,3][t-TP],PT)
        if TP<=t<TP+7: u=(t-TP)/7; lingkar(ov,95,49,4+13*(1-(1-u)**2),A(PT,220*(1-u)),1,rasio=1.3)
        if TT-2<=t<=TT+3: pita(ov if t<=TT else un,kaki,t,4,[(-3,MT),(-2,MR),(0,PT),(1,BM),(3,MB)],230)
        if TT<=t<TT+4: kilat(ov,104,51,[10,8,5,2][t-TT],PT)
        if TT<=t<TT+10: u=(t-TT)/10; r=5+20*(1-(1-u)**2); lingkar(ov,103,51,r*.6,A(PT,235*(1-u)),2 if u<.3 else 1,rasio=1.7); lingkar(ov,101,51,r*.4,A(MR,200*(1-u)),1,lambda d:(d+t*9)%60<20,rasio=1.7)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for s in sp:
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit(S,'serang',K,T,lambda P,t:m.draw(P),efek,dx,dy,saat=dict(pukul=TP,tendang=TT))
def jurus(S):
    st=S.st; T=126; PX,PY=49.6,53.0
    lurus=pose(st,b=-1,bh=-1.6,ln=0,aN=(-170,-178),aF=(168,176),lN=(-3.0,72,'down'),lF=(3.4,72,'down'),hx=0); buka=pose(lurus,lN=(-13.0,65.5,'down'),lF=(12.0,64.5,'down')); bola=pose(st,b=3,bh=5,ln=2.0,aN=(40,70),aF=(22,60),lN=(2.0,64.5,'down'),lF=(5.4,63,'down'),hx=.8)
    K=[(0,st,None),(6,pose(st,b=6.6,bh=7.4,ln=1.2,aN=(-40,-20),aF=(36,60)),ease),(9,pose(st,b=7.2,bh=8.2,ln=1.6,aN=(-50,-34),aF=(40,64)),ease),(13,pose(st,b=4.0,bh=4.2,ln=4.2,aN=(-78,-72),aF=(70,80),lN=(-13.4,69,'up2'),lF=(10.0,69,'flat')),lin),
       (17,pose(JK,aN=(-60,-30),aF=(44,10),lN=(-3.6,71,'up1'),lF=(9.0,70.4,'heel')),cepat),(19,pose(JK,b=9.4,bh=10.6,ln=-1.6,aN=(-50,-14),aF=(30,2),lN=(-3.4,71,'up1'),lF=(17.0,70.4,'heel')),lin),(29,pose(JK,b=9.4,bh=10.6,ln=-1.6,aN=(-50,-14),aF=(30,2),lN=(-3.4,71,'up1'),lF=(17.0,70.4,'heel')),lin),
       (33,pose(st,b=5.4,bh=6.0,ln=2.4,aN=(-120,-150),aF=(100,140),lN=(-6.0,71,'up1'),lF=(8.0,71,'flat')),ease),(37,lurus,ease),(43,buka,ease),(48,buka,ease),(53,lurus,ease),(57,pose(st,b=8.6,bh=9.8,ln=1.6,aN=(-30,30),aF=(24,50),lN=(-7.0,71,'up1'),lF=(7.0,71,'flat')),cepat),(60,pose(st,b=9.0,bh=10.4,ln=1.8,aN=(20,70),aF=(-6,40),lN=(-7.0,71,'up1'),lF=(7.0,71,'flat')),ease),
       (65,pose(st,b=-1,bh=-2.4,ln=.6,aN=(-58,-20),aF=(140,160),lN=(-4.0,69,'down'),lF=(5.6,62,'down'),hx=-.8),cepat),(72,pose(st,b=-.6,bh=-2.0,ln=.4,aN=(-66,-30),aF=(146,166),lN=(-3.0,67.5,'down'),lF=(5.0,61,'down'),hx=-.4),ease),(80,pose(st,b=0,bh=0,ln=0,aN=(-116,-134),aF=(110,130),lN=(-4.0,68,'down'),lF=(5.6,66,'down')),ease),
       (84,pose(JK,aN=(-96,-120),aF=(26,4)),cepat),(94,pose(JK,b=8.6,bh=9.0,aN=(-92,-114),aF=(26,4),hx=1.0),ease),(97,pose(JK,b=9.6,bh=11,aN=(-40,0),aF=(30,30)),ease),(101,pose(bola,b=0,bh=0,aN=(-130,-150),aF=(130,150),lN=(-2.0,69,'down'),lF=(4.0,67,'down')),cepat),(105,bola,ease),(111,bola,ease),(115,pose(st,b=0,bh=0,aN=(-110,-130),aF=(106,126),lN=(-4.6,69,'down'),lF=(5.8,68,'down')),ease),(119,pose(st,b=6.4,bh=7.4,ln=1.2,aN=(-20,20),aF=(30,50)),cepat),(125,st,ease)]
    rendah={}
    dx=alur([(0,0,None),(9,0,None),(17,30,cepat),(33,32,ease),(57,62,lin),(65,66,cepat),(82,70,lin),(98,70,None),(117,0,lin)])
    dy0=lambda t:lompat_y(t,37,43,5)+lompat_y(t,48,56,9)+(-31*(1-(1-(t-61)/11)**2) if 61<=t<=72 else -31*(1-((t-72)/11)**2) if 72<t<83 else 0)+lompat_y(t,98,118,30)
    def dy(t):      # kepala dan tangan tidak menembus lantai waktu berguling
        y=dy0(t)
        if t==int(t) and 37<=t<=56: y=min(y,72-dasar_(int(t)))
        elif 37<t<56: a=int(t); y=dy(a)+(dy(a+1)-dy(a))*(t-a)
        return y
    def dasar_(t):
        if t not in rendah: im=guling(m.draw(track(K,t)).rgba(),PX,PY,sudut(t)); rendah[t]=int(np.where(im[...,3]>0)[0].max())
        return rendah[t]
    def sudut(t): return 0 if t<34 else 360*ease_(t,34,56) if t<56 else 0 if t<100 else -360*ease_(t,100,115) if t<115 else 0
    def ease_(t,a,b): u=(t-a)/(b-a); return u*.75+ease(u)*.25
    def putar_(t): return math.cos(2*math.pi*(t-19)/10) if 19<=t<29 else 1
    deb=fx.Puffs([(10,42,72,-1.8,.3,2.2,13),(56,104,72,-1.4,.3,2.2,13),(56,122,72,1.4,.3,2.2,13),(62,114,72,1.6,.4,2.4,14),(83,108,72,-1.9,.35,2.6,15),(83,130,72,1.9,.35,2.6,15),(99,118,72,1.5,.4,2.4,14),(117,42,72,-1.4,.3,2.2,8),(117,60,72,1.4,.3,2.2,8)]+[(20+i,81+26*math.cos(i*.7),72,math.cos(i*.7)*1.1,.25,1.8,12) for i in range(9)],DEBU)
    sp=[fx.Sparks(3,14,108,68,3.0,-30,60,[PUTIH,MR,BM],(7,13),.16,20,.94,1,73),fx.Sparks(4,16,128,36,3.2,-60,70,[PUTIH,MR,BM],(8,15),.14,45,.94,1,73),fx.Sparks(5,26,122,14,3.8,-90,110,[PUTIH,MR,BM],(9,18),.16,67,.94,2,73)]
    def gbr(P,t):
        im=m.draw(P).rgba(); k=putar_(t); d=sudut(t)
        if k<1: im=pusing(im,49.6,k)
        return guling(im,PX,PY if t<60 else 56,d) if abs(d)%360>.5 else im
    def badan(t,k):
        """posisi ujung anggota badan sesudah putaran, utk jejak"""
        P=track(K,t); x,y=ujung(P,k); d=math.radians(sudut(t)); cy=PY if t<60 else 56; u,v=x-PX,y-cy; return PX+u*math.cos(d)-v*math.sin(d)+dx(t),cy+u*math.sin(d)+v*math.cos(d)+dy(t)
    def efek(t,P,un,ov,X,Y):
        if 10<=t<=18: garis_laju(un,42+X,40+P['b'],70,24,BM,t,7,4)
        if 19<=t<33:      # sapuan kaki: elips tipis di lantai
            q=t-19; a1=36*min(q,10); 
            for r,c in ((24,PT),(23,MR),(21,MB)):
                for i in range(150):
                    u=i/150; g=a1-250*(1-u)
                    if g<0: continue
                    th=math.radians(g); al=235*u**1.3*(1 if q<9 else max(0,1-(q-9)/5)); s=math.sin(th); (ov if s>0 else un)[(rnd(49.6+X+r*math.cos(th)),rnd(70+r*.17*s))]=A(c,al)
        if t in (20,21,22): kilat(ov,107,68,[7,5,3][t-20],PT)
        if 38<=t<=55:
            for k,c in (('lN',MB),('lF',MR)): pita(un,lambda q,k=k:badan(q,k),t,5,[(-1,c),(0,PT),(1,c)],200)
        if t in (45,46,47): kilat(ov,127,37,[8,6,3][t-45],PT)
        if 61<=t<=74: pita(un,lambda q:badan(q,'aF'),t,6,[(-3,MT),(-2,MR),(0,PT),(1,BM),(3,MB)],225)
        if 66<=t<70: kilat(ov,122,14,[11,9,6,3][t-66],PT)
        if 67<=t<79: u=(t-67)/12; fx.ring(ov,122,14,4+24*(1-(1-u)**2),4+24*(1-(1-u)**2),A(PT,230*(1-u)),w=2 if u<.3 else 1); fx.ring(ov,122,14,3+15*(1-(1-u)**2),3+15*(1-(1-u)**2),A(MR,200*(1-u)),gap=lambda d:(d+t*9)%60<22)
        if 83<=t<95: u=(t-83)/12; fx.shock(un,120,72,6+34*(1-(1-u)**2),PT,235*(1-u)); fx.shock(un,120,72,4+22*(1-(1-u)**2),MR,200*(1-u),gap=4,seed=3)
        if 101<=t<=114: pita(un,lambda q:badan(q,'lN'),t,4,[(-1,MB),(0,PT),(1,MR)],150)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for s in sp:
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit(S,'jurus',K,T,gbr,efek,dx,dy,saat=dict(sapu=20,tendang=45,pukul=66,mendarat=83))
def gaya(S):
    st=S.st; T=132; jk=pose(JK,aN=(16,8),aF=(24,6),ln=1.0)
    K=[(0,st,None),(10,jk,ease),(13,pose(jk,b=8.2,bh=8.6),ease),(20,pose(jk,b=8.6,bh=9.4,hx=-1.4),ease),(27,pose(jk,b=8.6,bh=9.4,hx=-1.4),ease),(33,pose(jk,b=8.6,bh=9.6,hx=1.8),ease),(38,pose(jk,b=8.6,bh=9.6,hx=1.8),ease),
       (42,pose(jk,b=6.6,bh=6.0,hx=0,aN=(-10,20),aF=(30,30)),cepat),(56,pose(jk,b=6.8,bh=6.2,hx=0,aN=(-10,20),aF=(30,30)),ease),(74,pose(jk,b=6.8,bh=6.4,hx=.6,aN=(-10,20),aF=(30,30)),ease),
       (84,pose(st,b=.4,bh=0,ln=-.4,aN=(-20,10),aF=(14,30)),ease),(92,pose(st,b=.8,bh=1.0,hx=-.6,aN=(-150,150),aF=(14,30)),ease)]
    for i in range(5): K.append((95+i*3,pose(st,b=.8,bh=1.0+.4*(i%2),hx=-.6,aN=(-154 if i%2 else -146,144 if i%2 else 156),aF=(14,30)),lin))
    K+=[(116,pose(st,b=.4,bh=.2,aN=(-60,-20),aF=(12,32)),ease),(131,st,ease)]
    KEP=m.HEAD; BLK={(101-x,y):c for (x,y),c in KEP.items()}
    def gbr(P,t):      # menoleh ke belakang memeriksa: hanya kepalanya. Selama menunggu ia tetap bernapas dan menggeser berat badannya
        m.HEAD=BLK if 60<=t<73 else KEP; w=min(1,t/9,max(0,(118-t)/9)); g=lambda k,p,f=0: k*w*math.sin(2*math.pi*(t+f)/p)
        P={**P,'b':P['b']+g(.6,22),'bh':P['bh']+g(.6,22),'hx':P['hx']+g(.5,31,6),'aN':(P['aN'][0]+g(5,22,-5),P['aN'][1]+g(6,22,-9)),'aF':(P['aF'][0]-g(5,22,-4),P['aF'][1]-g(6,22,-8))}
        try: return m.draw({**P,'hx':P['hx']+(-1 if t in(58,59,60,61) or t in(73,74) else 0)}).rgba()
        finally: m.HEAD=KEP
    def efek(t,P,un,ov,X,Y):
        if 41<=t<58:       # firasat bahaya: gelombang patah di sekitar kepala
            q=t-41; hy=39+rnd(P['bh'])-7
            for i in range(7):
                a=math.radians(-160+i*(140/6)); r0=10+(q%4)*.6; L=6 if i%2 else 8
                for j in range(L): 
                    al=255*min(1,q/2)*min(1,(58-t)/5)*(1-j/(L+3)); z=(1 if (j+t//2)%4<2 else -1)*.9; X_=50.6+math.cos(a)*(r0+j)-math.sin(a)*z; Y_=hy+4+math.sin(a)*(r0+j)+math.cos(a)*z; ov[(rnd(X_),rnd(Y_))]=A(PT if j<3 else BM,al)
        if 42<=t<46: kilat(ov,62,26+rnd(P['bh'])*.5,[2,4,3,1][t-42],MR)
        if 93<=t<108 and t%3==0: ov[(40,24)]=A(PT,200); ov[(38,27)]=A(PT,150)
    rakit(S,'gaya',K,T,gbr,efek)
def buat():
    from batin_strange import dipegang; from kisah_spider import kisah
    S=Aksi('spider'); serang(S); jurus(S); gaya(S); dipegang(S); kisah(S); return S
if __name__=='__main__':
    S=buat(); lihat(S,'jurus',[0,6,9,13,16,19,21,23,25,28,31,35,38,40,43,45,48,51,54,57,61,63,65,67,70,75,80,84,90,97,101,104,107,111,115,119],k=3,cols=6); lihat(S,'gaya',[0,6,10,20,30,36,42,48,56,58,59,64,73,80,88,92,95,98,110,120],k=4,cols=7)
