"""Doctor Strange: jurus = perisai mandala, hantaman, lalu pukulan lewat dua gerbang; gaya = jubahnya usil menepuk pipinya."""
from aksi import *
from aksi_udara import udara
import strange as m
from adegan_strange import adegan
from gerbang_strange import gerbang as gerbang_besar
from jubah_strange import jubah
from batin_strange import batin
EM=(252,205,72); EO=(236,140,44); ET=(255,240,190); EB=(176,84,30)
def tgn(P,n):
    b=rnd(P['b']); sh=(48.6-.6*P['tw'],44.6+b) if n else (60.6+.5*P['tw'],44.6+b); _,w=m.armN.joints(sh,*P['aN' if n else 'aF']); a=math.radians(P['aN' if n else 'aF'][1]); return w[0]+math.sin(a)*3,w[1]+math.cos(a)*3
def mandala(o,x,y,r,t,k=1.0,sisi=1.0,arah=1):
    """lingkaran sihir: dua lingkar, dua segi empat berlawanan arah, dan titik rune; sisi = lebar tampak (menghadap samping)"""
    if r<1.5: return o
    def p(th,q): return x+math.cos(th)*q*sisi,y+math.sin(th)*q
    fx.ring(o,x,y,max(1,r*sisi),r,A(EM,245*k),w=1); fx.ring(o,x,y,max(1,(r+1)*sisi),r+1,A(EO,130*k),gap=lambda d:(d*3+t*17)%90<30)
    if r>5: fx.ring(o,x,y,max(1,r*.70*sisi),r*.70,A(EO,225*k))
    if r>6:
        for s,rr,c in ((1,r*.98,EM),(-1,r*.70,ET)):
            q=[p(s*arah*t*.10+j*math.pi/2,rr) for j in range(4)]
            for a,b in zip(q,q[1:]+q[:1]): fx.line(o,a[0],a[1],b[0],b[1],A(c,215*k))
        for j in range(8): a=p(-arah*t*.07+j*math.pi/4,r*.84); o[(rnd(a[0]),rnd(a[1]))]=A(ET,255*k)
    fx.disc(o,x,y,max(1,r*.16),A(ET,235*k)); return o
def gerbang(o,x,y,rx,ry,t,k=1.0,seed=1,isi=True):
    """gerbang percikan: lingkar api berputar dengan ekor percik ke arah singgung"""
    if ry<1.5: return o
    if isi: fx.disc(o,x,y,max(.5,rx-1),A((16,18,40),150*k),ry-1)
    R=fx.random.Random(seed*131+t)
    for i in range(int(ry*7)):
        th=2*math.pi*i/(ry*7)+t*.3; j=R.random(); q=1+(R.random()-.5)*.10; X,Y=x+math.cos(th)*rx*q,y+math.sin(th)*ry*q; o[(rnd(X),rnd(Y))]=A(ET if j<.3 else EM if j<.7 else EO,255*k)
        if j<.26:
            L=2+R.random()*5
            for z in range(int(L)): u=z/L; a=th+.10*z*(ry/12)**-1*.6; o.setdefault((rnd(x+math.cos(a)*(rx*(1+.06*z))),rnd(y+math.sin(a)*(ry*(1+.06*z)))),A(EO if u<.5 else EB,235*k*(1-u)))
    return o
def serang(S):
    """serangan cepat: satu mandala terbuka di telapak lalu didorong ke depan"""
    st=S.st; T=42; w=pose(st,lN=(-6.0,71,'flat'),lF=(5.4,71,'flat')); TD=16
    K=[(0,st,None),(5,pose(w,b=2.2,bh=2.6,turn=1,aN=(-30,-50),aF=(26,60),skx=-.6),ease),(9,pose(w,b=1.0,bh=1.0,turn=1,aN=(-44,-86),aF=(66,122),skx=.6),cepat),(13,pose(w,b=3.2,bh=3.6,turn=1,aN=(-40,-80),aF=(36,118),skx=1.6),ease),
       (TD,pose(w,b=1.4,bh=1.2,turn=1,aN=(-54,-76),aF=(88,94),skx=-2.4,lN=(-9.6,70,'up1'),lF=(8.0,71,'flat')),cepat),(23,pose(w,b=1.6,bh=1.6,turn=1,aN=(-46,-60),aF=(86,94),skx=-1.4,lN=(-9.6,70,'up1'),lF=(8.0,71,'flat')),ease),
       (32,pose(st,b=.8,bh=.8,turn=1,aN=(-16,0),aF=(24,40),skx=.4),ease),(35,pose(st,b=.7,bh=.7,turn=0,skx=0),ease),(41,st,ease)]
    Pt=lambda t:track(K,t); hembus=lambda i,k,t:((-36*math.exp(-((t-TD-1)/4.5)**2)+10*math.exp(-((t-12)/3.5)**2))*(k/8)**1.1,(-8*math.exp(-((t-8)/4)**2)-12*math.exp(-((t-TD-3)/5)**2))*(k/8)**1.2); kn=S.kain(Pt,T,angin=hembus,akhir=14)
    sp=fx.Sparks(5,26,104,45,3.6,0,66,[ET,EM,EO],(8,15),.12,TD+3,.93,1,73)
    def efek(t,P,un,ov,X,Y):
        x,y=tgn(P,False); x+=2; q=t-TD
        if 6<=t<TD: k=ease((t-6)/6); mandala(ov,x+1,y,11*k+3*ease((t-11)/4),t*1.3,1,.62)
        if 0<=q<13:
            X1=x+4+min(1,(q+1)/5)*32; a=max(0,1-max(0,q-5)/8); mandala(ov,X1,45,14+q*.6,t*1.7,a,.50)
            for j in range(3): fx.ring(ov,X1-6-j*7,45,(14+q*.6)*.42,14+q*.6-j*2,A(EO,140*a*(1-j*.3)*max(0,1-q/8)),-90,90)
        if 3<=q<7: kilat(ov,106,45,[7,10,7,3][q-3],EM)
        if 4<=q<17: u=(q-4)/13; r=8+28*(1-(1-u)**2); lingkar(ov,104,45,r*.5,A(ET,235*(1-u)),2 if u<.3 else 1,rasio=2); lingkar(ov,100,45,r*.36,A(EO,200*(1-u)),rasio=2.2)
        for z,c in sp.at(t).items(): ov.setdefault(z,c)
    rakit(S,'serang',K,T,lambda P,t:S.G(P,0,kn(t)),efek,saat=dict(dorong=TD+2))
def jurus(S):
    st=S.st; T=122; w=pose(st,lN=(-6.0,71,'flat'),lF=(5.4,71,'flat'))
    K=[(0,st,None),(7,pose(w,b=2.0,bh=2.4,turn=1,aN=(-34,-60),aF=(30,60),skx=-.6),ease),(12,pose(w,b=1.0,bh=1.0,turn=1,aN=(-58,-128),aF=(56,126),skx=.6),ease),(20,pose(w,b=1.6,bh=1.6,turn=1,aN=(-44,-108),aF=(74,118),skx=1.2),ease),
       (28,pose(w,b=3.4,bh=3.8,turn=1,aN=(-40,-100),aF=(40,116),skx=1.6),ease),(33,pose(w,b=1.4,bh=1.2,turn=1,aN=(-56,-84),aF=(88,94),skx=-2.4,lN=(-9.6,70,'up1'),lF=(8.0,71,'flat')),cepat),(42,pose(w,b=1.6,bh=1.6,turn=1,aN=(-52,-80),aF=(86,94),skx=-1.4,lN=(-9.6,70,'up1'),lF=(8.0,71,'flat')),ease),
       (50,pose(w,b=1.0,bh=1.0,turn=1,aN=(-30,-10),aF=(70,112),skx=.4),ease),(60,pose(w,b=1.2,bh=1.2,turn=1,aN=(-34,-20),aF=(72,116),skx=.6),ease),(66,pose(w,b=3.0,bh=3.4,turn=1,aN=(-78,-60),aF=(40,70),skx=1.4),ease),
       (70,pose(w,b=1.4,bh=1.2,turn=1,aN=(-30,-6),aF=(90,90),skx=-2.2,lN=(-10.0,70,'up1'),lF=(8.6,71,'flat')),cepat),(80,pose(w,b=1.6,bh=1.4,turn=1,aN=(-30,-6),aF=(88,90),skx=-1.0,lN=(-10.0,70,'up1'),lF=(8.6,71,'flat')),ease),
       (90,pose(w,b=1.0,bh=.8,turn=1,aN=(-24,-8),aF=(60,80),skx=.4),ease),(101,pose(st,b=.6,bh=.6,turn=1,aN=(-12,2),aF=(16,24)),ease),(107,pose(st,b=.8,bh=.8,turn=0,skx=-.1),ease),(121,st,ease)]
    Pt=lambda t:track(K,t); hembus=lambda i,k,t:((-34*math.exp(-((t-34)/5.0)**2)-30*math.exp(-((t-71)/5.0)**2)+10*math.exp(-((t-28)/5)**2))*(k/8)**1.1,(-9*math.exp(-((t-13)/6)**2)-13*math.exp(-((t-36)/6)**2)-11*math.exp(-((t-73)/6)**2))*(k/8)**1.2)
    kn=S.kain(Pt,T,angin=hembus,akhir=22); G1=(84,45); G2=(168,46); TP=70
    s1=fx.Sparks(3,30,106,45,3.8,0,70,[ET,EM,EO],(8,16),.12,36,.93,1,73); s2=fx.Sparks(8,34,G2[0]-14,G2[1],4.2,180,70,[ET,EM,EO],(9,18),.14,TP+1,.93,2,73)
    def gbr(P,t): return S.G(P,0,kn(t))
    def efek(t,P,un,ov,X,Y):
        hn,hf=tgn(P,True),tgn(P,False)
        if 7<=t<46:       # dua perisai mandala terbuka, yang depan membesar lalu didorong
            k=ease((t-7)/8); a=1-ease((t-38)/8)
            r=8*k+7*ease((t-22)/8); x,y=hf[0]+2,hf[1]
            if t<33: mandala(ov,x+1,y,r,t,a,.62+.2*(1-ease((t-20)/10)))
            else:
                q=t-33; X1=x+4+min(1,q/4)*26; mandala(ov,X1,45,15+q*.5,t*1.6,a*max(0,1-max(0,q-5)/8),.50)
                for j in range(3): fx.ring(ov,X1-6-j*7,45,(15+q*.5)*.42,15+q*.5-j*2,A(EO,130*a*(1-j*.3)*max(0,1-q/9)),-90,90)
            mandala(ov if t<28 else un,hn[0]-1,hn[1],8*k,-t,a if t<33 else a*max(0,1-(t-33)/6),.8,-1)
        if 34<=t<38: kilat(ov,104,45,[7,10,7,3][t-34],EM)
        if 35<=t<50: u=(t-35)/15; r=8+30*(1-(1-u)**2); lingkar(ov,102,45,r*.5,A(ET,235*(1-u)),2 if u<.3 else 1,rasio=2); lingkar(ov,98,45,r*.36,A(EO,200*(1-u)),rasio=2.2)
        if 50<=t<62:      # jari menggambar lingkar
            k=ease((t-50)/11); fx.ring(ov,G1[0],G1[1],7*1,15,A(EM),-90,-90+360*k); a=math.radians(-90+360*k); kilat(ov,G1[0]+7*math.cos(a),G1[1]+15*math.sin(a),2,ET)
            for z,c in fx.Sparks(t,5,G1[0]+7*math.cos(a),G1[1]+15*math.sin(a),1.8,90,70,[ET,EM,EO],(4,8),.2,t-1.5,.95,1).at(t).items(): ov.setdefault(z,c)
        if 60<=t<96:
            k=ease((t-60)/6)*(1-ease((t-86)/9)); gerbang(ov if t<66 or t>80 else un,G1[0],G1[1],7*k+1,16*k,t,1,1); gerbang(ov,G2[0],G2[1],7*k+1,16*k,t+7,1,2)
        if TP-2<=t<TP+16:     # tinju cahaya masuk gerbang pertama, keluar raksasa dari gerbang kedua
            q=t-TP; u=max(0,min(1,(q+2)/3))
            if q<3:
                for j in range(10): ov[(rnd(hf[0]+j*(G1[0]-hf[0])/10*u),rnd(hf[1])+((j+t)%3-1))]=A(EM if j%2 else ET,220)
            if q>=0:
                k=(1-(1-min(1,q/4))**2)*(1-ease((q-9)/6)); L=30*k; al=255*(1-max(0,q-9)/7)
                for j in range(int(L)):       # lengan cahaya
                    for h_ in range(-4,5):
                        if abs(h_)==4 or (j+h_+t)%5==0: ov[(rnd(G2[0]-j),G2[1]+h_)]=A(EM if abs(h_)==4 else EO,al*.8)
                xx,yy=G2[0]-L-4,G2[1]      # kepalan
                fx.disc(ov,xx,yy,7.4*min(1,k+.2),A(EO,al*.75)); fx.ring(ov,xx,yy,7.4,7.4,A(EM,al)) if k>.3 else None
                if k>.5:
                    for j in range(4): fx.ring(ov,xx-5+j*.4,yy-4.6+j*3.1,2.4,1.7,A(ET,al))
        if t in(TP+3,TP+4,TP+5): kilat(ov,G2[0]-40,G2[1],[11,8,4][t-TP-3],ET)
        if TP+3<=t<TP+16: u=(t-TP-3)/13; r=6+34*(1-(1-u)**2); lingkar(ov,G2[0]-38,G2[1],r*.55,A(ET,230*(1-u)),2 if u<.3 else 1,rasio=1.8); lingkar(ov,G2[0]-36,G2[1],r*.38,A(EO,200*(1-u)),rasio=1.9)
        for s in (s1,s2):
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit(S,'jurus',K,T,gbr,efek,saat=dict(dorong=35,gerbang=62,tinju=TP+3))
def gaya(S):
    st=S.st; T=118
    K=[(0,st,None),(12,pose(st,b=.8,bh=.6,aN=(-14,20),aF=(20,40)),ease),(24,pose(st,b=.4,bh=.2,aN=(-20,84),aF=(26,-70),fr=1),ease),(34,pose(st,b=.6,bh=.4,aN=(-20,84),aF=(26,-70),fr=1),ease),(37,pose(st,b=1.4,bh=2.4,aN=(-20,80),aF=(26,-66),fr=1),cepat),(41,pose(st,b=.8,bh=.8,aN=(-20,84),aF=(26,-70),fr=1),ease),
       (50,pose(st,b=.4,bh=.2,aN=(-20,84),aF=(26,-70),fr=1),ease),(53,pose(st,b=1.6,bh=2.8,aN=(-20,80),aF=(26,-66),fr=1),cepat),(58,pose(st,b=.6,bh=.6,turn=0,aN=(-26,60),aF=(20,20),fr=0),ease),(64,pose(st,b=.4,bh=0,aN=(-110,-150),aF=(16,22)),cepat),(67,pose(st,b=.6,bh=.2,aN=(-92,-118),aF=(16,22)),ease),(70,pose(st,b=.4,bh=0,aN=(-112,-152),aF=(16,22)),ease),(74,pose(st,b=.8,bh=.4,aN=(-60,-50),aF=(14,20)),ease),
       (84,pose(st,b=1.2,bh=1.2,aN=(-16,-2),aF=(12,18)),ease),(100,pose(st,b=.3,bh=.1),ease),(117,st,ease)]
    Pt=lambda t:track(K,t)
    def angin(i,k,t):      # ujung kiri jubah terangkat lalu menepuk, dua kali; ditepis, lalu jatuh sendiri
        q=(k/8)**1.4; s=max(0,1-i/3.2); g=lambda a,b:math.exp(-((t-a)/b)**2)
        up=.9*g(20,8)+1.0*g(30,5)+.95*g(46,6); tepuk=g(36,2.2)+g(52,2.2); tepis=g(65,3.5)
        return ((-30*up+88*tepuk-70*tepis)*q*s+3*math.sin(t*.4+k)*up*q,(-74*up-46*tepuk+20*tepis)*q*s)
    kn=S.kain(Pt,T,angin=angin,akhir=30)
    def efek(t,P,un,ov,X,Y):
        for a in (37,53):
            if a<=t<a+4: kilat(ov,46,33,[3,4,2,1][t-a],ET)
        if 40<=t<49 or 56<=t<63:       # alis naik: titik tiga kecil di atas kepala
            n=int((t-(40 if t<49 else 56))/2.4)+1
            for j in range(min(3,n)): ov[(52+j*4,18)]=A(ET); ov[(53+j*4,18)]=A(ET); ov[(52+j*4,17)]=A(ET); ov[(53+j*4,17)]=A(ET)
        if 64<=t<70: garis_laju(un,40,34,46,7,DEBU[0],t,3,2,-1)
    rakit(S,'gaya',K,T,lambda P,t:S.G(P,0,kn(t)),efek)
def buat(): S=Aksi('strange'); serang(S); udara(S); jurus(S); gaya(S); adegan(S); gerbang_besar(S); jubah(S); batin(S); return S
if __name__=='__main__':
    S=buat(); lihat(S,'jurus',[0,6,10,14,18,24,28,31,33,35,37,40,46,52,57,61,65,68,70,72,73,74,77,82,88,94,102,112],k=3,cols=6); lihat(S,'gaya',[0,8,14,20,26,31,34,36,37,40,45,50,52,54,58,62,65,68,72,80,90,104],k=4,cols=8)
