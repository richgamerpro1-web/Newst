"""Sepuluh cincin raksasa: gerak tangan dan kaki dari jurusnya, cincinnya dari adegan sinema (../sinema/gelang.py).

Tiap pukulan melepas dua gelang lewat kepalannya; di udara mereka membesar. Tendangannya menyalakan semuanya, sapuan tangannya memutar mereka di lantai,
lalu mengangkatnya menari di atas kepala. Ia melompat, menghantam lantai, dan cincinnya menembus tanah sebagai bunga raksasa sebelum pulang ke lengannya."""
import os,sys
sys.path.insert(0,os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','sinema'))
from aksi import *
from luwes import Luwes
import lakon as k
import gelang as gl
from gerak import LETAK
from scipy.cluster.vq import kmeans2
m=k.m; np_=np.asarray; T=306; LT=112.0; AX=128.0
PUKUL=[23,30,37,44,60]; TENDANG=52; RENDAH=66; ATAS=112; LOMPAT=169; HANTAM=189; PANGGIL=243; HORMAT=284
# gelang 0-4 di lengan dekat, 5-9 di lengan jauh; yang paling dekat tangan lepas lebih dulu
TL={4:23,3:24.6,9:30,8:31.6,2:37,1:38.6,7:44,6:45.6,0:60,5:60.8}; TB={i:PANGGIL+13+2.1*j for j,i in enumerate((0,5,1,6,2,7,3,8,4,9))}
# ------------------------------------------------------------------ gerak badan
def poses(st):
    W=pose(st,hd=1.0,ut=1.0,li=.9,b=2.2,bh=2.2); D=pose(W,hd=0.0); silang=pose(W,hd=.2,aN=(16,132),aF=(-16,-132),b=1.6,bh=1.8)
    pk=lambda n,**q:pose(W,**{**(dict(ln=2.4,sn=7.5,sf=-1.0,aN=(84,91),aF=(-62,58),tw=-1.0,b=2.0,bh=1.9) if n else dict(ln=2.0,sn=-1.5,sf=2.0,aN=(-70,60),aF=(86,91),tw=1.0,b=2.2,bh=2.1)),**q})
    kiri=pose(D,ln=-2.4,sn=-2.5,sf=-1.0,aN=(-84,-91),aF=(62,-58),b=2.2,bh=2.1); kanan=pose(D,ln=2.4,sf=2.5,aN=(-62,58),aF=(96,102),b=2.0,bh=1.9)
    K=[(0,st),(5,pose(D,b=1.0,bh=1.0,aN=(-22,4),aF=(22,-4))),(10,silang),(14,pose(silang,b=2.8,bh=3.2)),(17.5,pose(D,aN=(-58,-34),aF=(58,34),b=2.0,bh=1.6)),
       (21,pose(W,ln=-1.6,b=2.8,bh=3.0,sn=-1.0,aN=(-70,60),aF=(58,96))),(23,pk(1)),(25,pk(1,ln=3.0)),(28,pk(1,ln=-.6,aN=(20,112),aF=(-66,60),b=2.8,bh=2.9)),(30,pk(0)),(32,pk(0,ln=2.6)),
       (35,pose(D,ln=.8,b=2.9,bh=3.1,aN=(-20,70),aF=(48,110))),(37,kiri),(39,pose(kiri,ln=-3.0)),(42,pose(D,ln=-1.0,b=2.9,bh=3.1,aN=(-50,-120),aF=(24,-60))),(44,kanan),(46,pose(kanan,ln=3.0)),
       (49,pose(W,hd=.8,ln=-1.0,b=1.4,bh=1.4,aN=(30,104),aF=(-10,60))),(52,pose(W,ln=-3.0,b=.6,bh=.2,aN=(-66,-28),aF=(56,112),tw=.8)),(55,pose(W,ln=-2.8,b=.7,bh=.3,aN=(-72,-40),aF=(50,104),tw=.8)),
       (58,pose(D,hd=.3,ln=0,b=3.0,bh=3.2,aN=(-26,-120),aF=(26,120))),(60.5,pose(D,b=.8,bh=.2,aN=(-128,-168),aF=(128,168),pN=1,pF=1)),(63,pose(D,b=.8,bh=.4,aN=(-122,-160),aF=(122,160),pN=1,pF=1)),
       (70,pose(D,b=4.4,bh=4.8,aN=(-40,-18),aF=(40,18),pN=1,pF=1)),(79,pose(D,b=4.0,bh=4.2,ln=-2.2,aN=(-78,-92),aF=(-6,-62),pN=1,pF=1)),(87,pose(D,b=4.6,bh=5.0,ln=-.4,aN=(-30,30),aF=(16,-34),pN=1,pF=1)),
       (95,pose(D,hd=.5,b=3.9,bh=4.1,ln=2.2,aN=(4,60),aF=(80,94),pN=1,pF=1)),(103,pose(D,b=4.7,bh=5.2,ln=.2,aN=(-20,22),aF=(24,-14),pN=1,pF=1)),(112,pose(D,b=.8,bh=.2,aN=(-111,-150),aF=(111,150),pN=1,pF=1)),
       (122,pose(D,b=.4,bh=0,ln=.8,aN=(-104,-52),aF=(104,152),pN=1,pF=1)),(130,pose(D,b=.5,bh=.2,ln=1.0,aN=(-98,-44),aF=(112,166),pN=1,pF=1)),(139,pose(D,b=2.8,bh=2.9,ln=-2.4,aN=(-90,-108),aF=(30,-44),pN=1,pF=1)),
       (149,pose(D,hd=.3,b=2.6,bh=2.7,ln=2.2,aN=(-30,46),aF=(92,112),pN=1,pF=1)),(158,pose(D,b=1.0,bh=.6,aN=(-112,-150),aF=(112,150),pN=1,pF=1)),(166,pose(D,b=4.4,bh=5.0,aN=(-44,-6),aF=(44,6))),(171,pose(D,b=.2,bh=-.8,aN=(-126,-162),aF=(126,162))),
       (180,pose(D,b=0,bh=-.8,aN=(-140,-196),aF=(140,196),ra=.5)),(185,pose(D,b=.6,bh=.4,aN=(-128,-176),aF=(128,176),ra=.2)),(189,pose(D,b=5.0,bh=5.8,aN=(-16,14),aF=(16,-14),ra=0)),(194,pose(D,b=5.2,bh=5.9,aN=(-17,12),aF=(17,-12),ra=0)),
       (203,pose(D,b=2.8,bh=2.9,aN=(-58,-90),aF=(58,90),pN=1,pF=1,ra=0)),(213,pose(D,b=1.6,bh=1.4,ln=-1.4,aN=(-92,-126),aF=(74,98),pN=1,pF=1,ra=0)),(224,pose(D,b=2.4,bh=2.3,ln=1.6,aN=(-72,-94),aF=(96,134),pN=1,pF=1,ra=0)),
       (234,pose(D,b=1.4,bh=1.0,aN=(-102,-140),aF=(102,140),pN=1,pF=1,ra=0)),(241,pose(D,b=.8,bh=.2,aN=(-114,-156),aF=(114,156),pN=1,pF=1,ra=0)),(248,pose(D,b=3.2,bh=3.4,aN=(-34,-70),aF=(34,70),ra=0)),(256,pose(D,b=2.0,bh=1.9,aN=(-62,-80),aF=(62,80),ra=.2)),
       (276,pose(D,b=1.6,bh=1.5,aN=(-56,-70),aF=(56,70),ra=.9)),(284,pose(D,b=1.0,bh=1.2,aN=(12,124),aF=(-12,-124),pF=1)),(291,pose(D,b=1.3,bh=2.2,aN=(12,122),aF=(-12,-122),pF=1,li=.4)),(299,pose(st,b=.5,bh=.4,aN=(-8,20),aF=(8,-20))),(T-1,st)]
    sel=lambda z,a,b,q:np.clip((z-a)/q,0,1)*np.clip((b-z)/q,0,1); hd=lambda f,p,a:(lambda z:a*np.sin(z*f+p)*sel(z,62,T-26,8))
    return Luwes(K,T,1.15,dict(b=hd(.21,0,.35),bh=hd(.21,-.7,.4),aN0=hd(.17,.4,2.0),aN1=hd(.17,-.5,4.0),aF0=hd(.17,2.2,2.0),aF1=hd(.17,1.3,4.0)))
DX=alur([(0,0,None),(20,-1,ease),(24,3.2,cepat),(30,6.0,ease),(33,5,ease),(38,-3.5,cepat),(43,-1.4,ease),(46,2.2,cepat),(52,.5,ease),(60,0,ease),(70,0,None),(80,-3,ease),(95,3,ease),(108,0,ease),(118,2.6,ease),(131,2.6,ease),(140,-3,ease),(150,2.6,ease),(160,0,ease),(203,0,None),(214,-1.8,ease),(225,1.8,ease),(236,0,ease),(T,0,None)])
DY=alur([(0,0,None),(LOMPAT,0,None),(180,-25,cepat),(183,-25,None),(HANTAM,0,berat),(T,0,None)])
# langkah: (mulai, selesai, tempat baru di lantai); di antaranya telapaknya menancap
JEJAK=dict(lN=(-3.0,[(3,7,-5.4),(14,17,-6.8),(24.8,28.8,.2),(32.5,37,-9.0),(43,46,-6.0),(47.5,50,-3.0),(56,60,-6.4),(65,69,-9.0),(82,86,-6.6),(89,93,-5.4),(104,108,-6.0),(133,138,-10.4),(144,148,-6.0),(155,159,-6.4),(206,211,-8.0),(228,232,-6.6),(246,249,-6.0),(292,297,-3.0)]),
           lF=(3.0,[(6,10,5.4),(15,18,6.8),(19.5,23,11.6),(34,37.5,4.0),(40,43,8.6),(57,60.5,6.4),(66,70,9.0),(75,79,5.6),(91,95,10.4),(105,109,6.0),(114,118,3.4),(135,139,5.4),(145,149,10.4),(156,160,6.4),(217,222,8.6),(229,233,6.6),(247,250,6.0),(294,299,3.0)]))
def kaki(t):
    """telapak menapak diam di lantai; badan yang berpindah. Menendang dan bertumpu satu kaki ada di sini juga"""
    o={}; x0=DX(t); y=DY(t)
    for n,(x,L) in JEJAK.items():
        a,b,g=None,None,0
        for p,q,z in L:
            if t>=q: x=z
            elif t>p: u=(t-p)/(q-p); a=x+(z-x)*ease(u); g=(1.4+min(2.2,abs(z-x)*.32))*math.sin(math.pi*u); b='down' if u<.45 else 'up1' if u<.8 else 'flat'; break
            else: break
        o[n]=[(a if a is not None else x)-x0,71-g,b or 'flat']
    if TENDANG-5<t<TENDANG+7:          # tendangan lurus: lutut naik, betis melecut, lalu ditarik lagi
        u=ease((t-TENDANG+5)/3.2); v=ease((t-TENDANG+2)/2.2); z=ease((t-TENDANG-3)/4); a=[lerp(o['lF'][0],4.5,u),lerp(71,65.5,u)]; a=[lerp(a[0],11.6,v),lerp(a[1],58.8,v)]; o['lF']=[lerp(a[0],o['lF'][0],z),lerp(a[1],71,z),'heel' if v>.3 and z<.5 else 'down']
    u=ease((t-118)/6)*(1-ease((t-132)/5))
    if u>0: o['lN']=[lerp(o['lN'][0],-2.2,u),lerp(o['lN'][1],64.6,u),'down']          # bangau: bertumpu satu kaki
    if y<-.4:
        u=min(1,-y/7); s=.5*math.sin(t*.3); lp=1-ease((t-181)/6); o['lN']=[lerp(o['lN'][0],-3.4,u*lp)+s*u,lerp(71,65.4+3.6*(1-lp),u),'down']; o['lF']=[lerp(o['lF'][0],3.6,u*lp)+s*u,lerp(71,66.6+2.4*(1-lp),u),'down']
    return {n:(max(-10.2,min(12,q[0])),q[1],q[2]) for n,q in o.items()}
def lerp(a,b,u): return a+(b-a)*u
class Badan:
    def __init__(s,st): s.Q=poses(st); s.c={}
    def P(s,t):
        t=max(0.,min(T-1.,t)); q=round(t*20)
        if q not in s.c:
            P=s.Q(t); P.update(kaki(t))
            for i,a in TL.items():          # tiap cincin yang lepas menolak lengannya sedikit
                z=t-a-1
                if 0<=z<5: w=math.sin(math.pi*z/5); n='aF' if i>4 else 'aN'; P[n]=(P[n][0]*(1-.05*w),P[n][1]*(1-.07*w)); P['b']+=.35*w
            z=sum(max(0,1-(t-a)/3) for a in TB.values() if 0<=t-a<3)
            if z: P['aN']=(P['aN'][0]+4*z,P['aN'][1]+9*z); P['aF']=(P['aF'][0]-4*z,P['aF'][1]-9*z); P['b']+=.6*z; P['bh']+=.5*z
            s.c[q]=tanah(m,P) if DY(t)>-.4 else P
        return dict(s.c[q])
    def lengan(s,t):
        """((siku, telapak) dekat, (siku, telapak) jauh) dalam kisi 256x128"""
        P=s.P(t); H=[]; g=np.array([k.SX+DX(t),k.SY+DY(t)])
        for sh,a in zip(m.bahu(P),(P['aN'],P['aF'])): H.append((np.array([sh[0]+m.LA*math.sin(math.radians(a[0])),sh[1]+m.LA*math.cos(math.radians(a[0]))])+g,np.array(k._u(sh,a))+g))
        return H
    def telapak(s,t): return [q[1] for q in s.lengan(t)]
# ------------------------------------------------------------------ cincin: satu keadaan (pusat, poros, jari-jari) per cincin yang mengalir dari babak ke babak
UDARA={4:(176,54,10),3:(170,34,10),9:(150,25,11),8:(180,76,8),2:(80,54,10),1:(86,34,10),7:(106,25,11),6:(76,76,8),0:(116,42,7),5:(140,42,7)}
LANTAI_={2:(56,4,.24,1),0:(52,3,.24,0),6:(47,2,.24,-2),5:(42,2,.25,2),1:(37,1,.26,-2),7:(32,1,.27,2),3:(43,27,.34,24),8:(43,27,.34,-24),4:(31,34,.66,-14),9:(31,34,.66,16)}          # jari-jari, tinggi, pipih, putar
MENARI={0:(-37,6,19,60,.0),5:(36,7,19,58,2.4),1:(-19,-4,22,50,1.2),6:(18,-3,23,54,3.7),3:(-4,6,15,66,4.4),8:(44,17,12,52,.9)}          # x, y, jari-jari, rebah, sudut
JUGEL={2:(0,.0),4:(0,3.14),7:(1,1.2),9:(1,4.34)}          # empat yang kecil tetap mengitari kedua tangannya: tangan, sudut
URUT=(0,2,4,6,8),(1,3,5,7,9); BUNGA={i:URUT[i>4][i%5] for i in range(10)}; SK=.755
ar=gl.arah
def campur(a,b,w):
    """a -> b; porosnya dibalik kalau perlu supaya cincinnya tidak pernah terlipat"""
    if w<=0: return a
    if w>=1: return b
    n=b[1] if np.dot(a[1],b[1])>=0 else -b[1]; return a[0]*(1-w)+b[0]*w,ar(a[1]*(1-w)+n*w+1e-5),a[2]*(1-w)+b[2]*w
class Cincin:
    def __init__(s,B): s.B=B
    def tangan(s,i,t): a=s.B.telapak(max(0,t-3)); b=s.B.telapak(max(0,t-6)); j=int(i>4); return (a[j]+b[j])/2
    def lengan(s,i,t,la):
        sk,tg=s.B.lengan(t)[int(i>4)]; d=(tg-sk)/max(1e-6,np.linalg.norm(tg-sk)); return np.array([*(sk+(tg-sk)*la),0.]),ar((d[0],d[1],.55)),d
    def udara(s,i,t):
        x,y,R=UDARA[i]; n=1+.35*ease((t-TENDANG-1)/8); a=.09*t+i*1.7; return np.array([AX+(x-AX)*1.0+1.6*math.sin(a),y+1.8*math.cos(a*.8),0.]),gl.dari_elips(1,.52+.30*math.sin(.13*t+i*2.1),20*math.sin(.07*t+i),1),R*n
    def lepas(s,i,t):
        """meluncur melewati kepalan, terlempar searah pukulan, lalu melengkung naik sambil berputar dan membesar"""
        q=t-TL[i]
        if q<=0: la=.35+.9*((q+3)/3)**1.4; c,n,_=s.lengan(i,t,la); return c,n,4.0+.6*(q+3)/3
        c0,nf,d=s.lengan(i,TL[i],1.25); lama=17 if i not in(0,5) else 12; e=1-(1-min(1,q/lama))**2.2; U=s.udara(i,t); p1=c0+np.array([*(d*(38 if i not in(0,5) else 18)),0.]); c=(1-e)**2*c0+2*e*(1-e)*p1+e*e*U[0]
        w=.55*q; ax=ar(np.cross(nf,(0,0,1))); r=nf*math.cos(w)+np.cross(ax,nf)*math.sin(w); return campur((c,ar(r),4.6+(U[2]-4.6)*ease(q/14)),(c,U[1],4.6+(U[2]-4.6)*ease(q/14)),ease((q-9)/9))
    def rendah(s,i,t):
        """dua lapis cincin rebah berputar mengelilingi kakinya, empat yang miring berdiri di belakangnya; semuanya miring ke arah sapuan tangan"""
        R,h,p,ro=LANTAI_[i]; L,J=s.tangan(0,t),s.tangan(5,t); arahnya=np.clip(((L[0]+J[0])/2-AX)/14,-1,1); u=ease((t-RENDAH)/16); a=.11*t+i*1.3; g=1 if i in(3,4,8,9) else .25
        return np.array([AX+DX(t)*.5+arahnya*5*g,LT-h-1.6*math.sin(a),0.]),gl.dari_elips(1,p+.03*math.sin(a),ro+arahnya*(5+7*g)+2.5*math.sin(a*.7),-1),R*(.62+.38*u)*(1+.03*math.sin(a*1.4))
    def atas(s,i,t):
        """sepuluh cincin saling menembus di atas kepala; tiap sisi mengikuti tangannya sendiri, sedikit terlambat"""
        if i in JUGEL:
            j,f=JUGEL[i]; sk,tg=s.B.lengan(max(0,t-1.5))[j]; d=(tg-sk)/max(1e-6,np.linalg.norm(tg-sk)); g=np.array([-d[1],d[0]]); a=.21*(t-ATAS)*(1 if j else -1)+f; return np.array([*(tg+d*(3+3.5*math.sin(a*.5+f))+g*10.5*math.cos(a)),9*math.sin(a)]),ar((d[0]*.8+g[0]*math.sin(a)*.5,d[1]*.8+g[1]*math.sin(a)*.5,.5+.2*math.cos(a))),5.2+.7*math.sin(a)
        x,y,R,mi,f=MENARI[i]; h=s.tangan(i,t); r=np.array([AX+(-17 if i<5 else 17),66.]); g=(h-r)*np.array([.55,.42]); a=f+.062*(t-ATAS)*(1 if i%2 else -1); z=math.radians(mi+9*math.sin(.08*t+i))
        return np.array([AX+x+g[0],max(R*.70+20,46+y+g[1])+1.5*math.sin(.12*t+i),-6.]),np.array([math.sin(z)*math.cos(a),math.sin(z)*math.sin(a),math.cos(z)]),R
    def bunga(s,i,t):
        """berdiri mengelilinginya seperti kelopak: jatuh dari atas, terbenam, lalu menembus lantai (../sinema/lakon.py, babak 6)"""
        ph,Rr,tg,jr,co,au,t0,uj=k.RAKSASA[BUNGA[i]]; Rr,tg,jr=Rr*SK,tg*SK,jr*SK; q=t-(HANTAM+2+(t0-346)*.55); kr=ph>90; ph0=90+(ph-90)*.55; bk=ease((q+1)/14); f=t-HANTAM
        geser=9*math.sin((s.B.telapak(max(0,t-4))[0][1]-s.B.telapak(max(0,t-4))[1][1])*.03)*ease((q-12)/10); a=ph0+(ph-ph0)*bk+(3.5*math.sin(f*.07+i*1.3)+(-1 if kr else 1)*.06*(f-20)+geser)*bk*(BUNGA[i]>1); p=math.radians(a); e=1-(1-min(1,max(0,q)/13))**2.2
        if q>0: y=-(Rr+5)+(tg+Rr+5)*e+4*math.sin(math.pi*min(1,q/18))+1.4*math.sin(f*.1+i*1.7)*bk
        else: j=ease((t-LOMPAT)/11); y=lerp(46+3*(i%3),62,j)-(62+Rr+6)*berat(max(0,min(1,(t-HANTAM+6)/7)))          # terangkat bersamanya, lalu ikut dihantamkan ke tanah
        r=Rr+jr; return gl.layar(r*math.cos(p),y,7+r*math.sin(p)),gl.tegak(a,co*bk),Rr
    def pulang(s,i,t):
        z=max(0,min(1,(t-TB[i]+4)/4)); c,n,_=s.lengan(i,t,1.3-.85*z); return c,n,4.0
    def __call__(s,i,t):
        """-> (pusat, poros, jari-jari) atau None bila masih melingkari lengannya"""
        if t<TL[i]-3 or t>=TB[i]: return None
        a=s.lepas(i,t) if t<RENDAH+14 else None; j=(i%5)*.9
        w=ease((t-RENDAH+2-j)/13)
        if w>0 and t<ATAS+16: a=campur(a,s.rendah(i,t),w) if a else s.rendah(i,t)
        w=ease((t-ATAS+9-j)/14)
        if w>0 and t<LOMPAT+14: a=campur(a,s.atas(i,t),w) if t<ATAS+16 else s.atas(i,t)
        w=ease((t-LOMPAT-1)/11)
        if w>0: a=campur(a,s.bunga(i,t),w) if t<LOMPAT+14 else s.bunga(i,t)
        w=ease((t-TB[i]+15)/12)
        if w>0: a=campur(a,s.pulang(i,t),w)
        return a
# ------------------------------------------------------------------ cahaya dan tanah
def nyala(L,x,y,p,t,R,j):
    """nyala kecil di telapak atau kaki"""
    if p<=.05: return
    r=2.0+.5*math.sin(t*.7+j*2); w=k.jendela(x,y,9,9); d=np.hypot(k.PX[w]-x,k.PY[w]-y); L.tumpuk(R[0],.7*p*np.exp(-np.maximum(d-r,0)/2.0)*(d<7),w); L.tumpuk(R[1],(d<r+.7)*p*.9,w); L.tumpuk(R[2],(d<r)*p,w); L.tumpuk(R[3],(d<r-1.1)*p,w)
def jejak(L,h,t,a,b,warna,n=5,kuat=1.0,ambang=1.6):
    """goresan ayunan: hanya muncul selama anggota badannya benar-benar cepat"""
    g=lambda q:tuple(h(max(a,min(b,q)))-np.array([k.SX,k.SY])); v=math.dist(g(t),g(t-1.2))/1.2
    if v>ambang: z={}; pita(z,g,t,n,[(-2,warna[0]),(2,warna[0]),(-1,warna[1]),(1,warna[1]),(0,warna[2])] if v>3 else [(-1,warna[0]),(1,warna[1]),(0,warna[2])],min(225,50+42*v)*kuat,.5); L.titik(z)
def pusaran(un,t,p):
    """air dan awan yang ikut teraduk di lantai"""
    if p<=.03: return
    X,Y=(k.PX-AX)/60,(k.PY-LT+1)/14.5; r=np.hypot(X,Y)+1e-6; th=np.arctan2(Y,X); ph=2.6*np.log(r+.16)-t*.14; n=k.fbm(np.cos(th+ph)*r*3.3+5,np.sin(th+ph)*r*3.3+5,6,4); n2=k.fbm(np.cos(th+ph)*r*9,np.sin(th+ph)*r*9,3,2); tp=k.smooth(1.0-r-(n-.5)*.55,0,.16)*k.smooth(r,.12,.30); v=.30+1.9*(n-.42)+.55*(n2-.5)-.12*Y
    un.tumpuk(k.tangga(np.stack([k.DINGIN[0],k.TOSKA_[1],k.DINGIN[2],k.DINGIN[3]]),np.clip(v,0,.99)),tp*p*np.clip(.30+v,0,1)*(v>.14))
def retak(un,t,p):
    """lantai retak menyala dari titik hantamnya, lalu mendingin"""
    q=t-HANTAM
    if q<0 or p<=.03: return
    pr=ease(q/5); dg=1-.55*ease((q-20)/28)
    for j,e in enumerate(k.acak(91,11,5)):
        a=(j+.5*e[0])/11*6.283; X,Y=AX,LT+1.; n=int((9+14*e[1])*pr)
        for l in range(n): a2=a+.75*math.sin(l*.55+9*e[2])*(.4+e[3]); X+=1.55*math.cos(a2); Y+=.40*math.sin(a2); un.px(X,Y,k.PANAS[max(0,min(3,int(3.6*dg*(1-l/n)+.5)))],p); un.px(X,Y+1,k.BATUAN[0],p*.8)
def lubang(un,ov,c,n,R,t,q,i,au,p,depan):
    """tempat cincinnya menembus lantai: lubang menyala di belakang, gundukan dan semburan tanah di depannya"""
    Y=-(c[1]-LT)*gl.CM+c[2]*gl.SM
    if abs(Y)>=R or p<=.04: return
    c0=math.sqrt(R*R-Y*Y); d=np.cross(n,(0,-1,0)); d=ar(d); bs=math.exp(-max(0,q)/9)
    for g in (-1,1):
        X=c[0]+g*c0*d[0]; Z=-(c[1]-LT)*gl.SM-c[2]*gl.CM+g*c0*(-(d[1])*gl.SM-d[2]*gl.CM); y=LT-Z*gl.SM; z=i*2+(g>0)
        if not depan:
            w=k.jendela(X,y,8,4); r=np.hypot((k.PX[w]-X)/5.6,(k.PY[w]-y)/2.1); un.tumpuk(au[1],(r<1.35)*p*.9,w); un.tumpuk(au[3],(r<.9)*p,w)
            for e in k.acak(300+z,8,5): u=(t/(8+7*e[0])+e[1])%1; h=(6+19*bs)*(.4+.6*e[3]); un.px(X+(e[2]-.5)*(8+12*u),y-h*(u*2-u*u*1.3),(au if e[4]>.4 else k.PANAS)[3-int(2.9*u)],p*(1.2-u)*(.5+bs))
        else:
            for e in k.acak(500+z,9,3): x1,y1=X+(e[0]-.5)*11,y+1.6-2.2*e[1]*(1-abs(e[0]-.5)*1.6); [un.px(x1+a,y1+b,k.BATUAN[max(0,min(3,2-a-b+(e[2]>.6)))],p) for a in (0,1) for b in (0,1)]
WARNA=[(k.PANAS,k.DINGIN),(k.PANAS,k.DINGIN),(k.DINGIN,k.TOSKA_)]
def elipsnya(c,n,R):
    """cincin 3D -> elips di layar: x, y, a, b, putar"""
    n=n if n[2]>=0 else -n; return c[0],c[1],R,max(.8,R*n[2]),math.degrees(math.atan2(-n[0],n[1])) if math.hypot(n[0],n[1])>1e-3 else 0.0
def gambar(B,C,t,al,ps):
    P=B.P(t); X,Y=DX(t),DY(t); un,ov=k.Lapis(),k.Lapis(); L=[]; st_={i:C(i,t) for i in range(10)}; P['gN']=tuple(int(st_[i] is None) for i in range(5)); P['gF']=tuple(int(st_[i+5] is None) for i in range(5)); f,c=m.lapis(P,al); tN,tF=B.telapak(t); z={}
    biru=ease((t-TENDANG)/5)*(1-ease((t-PANGGIL-2)/14)); bw=ease((t-HANTAM-6)/12)*(1-ease((t-PANGGIL+1)/10)); rd=ease((t-RENDAH)/10)*(1-ease((t-ATAS+6)/8)); ats=ease((t-ATAS-2)/10)*(1-ease((t-LOMPAT)/8)); lp=1-ease((t-PANGGIL-2)/12)
    k.kolam(un,AX+X,LT,40,7,.5*ease((t-14)/6)*(1-ease((t-HORMAT)/8)),t,k.DINGIN if .5<rd else k.PANAS); pusaran(un,t,rd*.95); retak(un,t,lp)
    if 8<=t<17: fx.tarik(z,t,54+X,47,5,int(4+t),2,18,m.KUNING if t%2 else m.JINGGA,8)
    for t0,r,w in ((17,40,(m.KUNING,m.MERAH)),(TENDANG,46,((122,214,255),(58,146,246))),(60,40,(m.KUNING,m.JINGGA)),(HANTAM,70,(m.PIJAR,m.KUNING,m.JINGGA))):
        q=t-t0; D=11 if t0!=HANTAM else 17
        if 0<=q<D: u=1-(1-q/D)**2; [fx.shock(z,54+X,72,6+r*u*(1-.17*j),w_,225*(1-q/D)) for j,w_ in enumerate(w)]
        if 0<=q<D and t0 in (TENDANG,60): lingkar(z,54+X+(12 if t0==TENDANG else 0),46 if t0==TENDANG else 30,8+34*u,A(w[0],205*(1-q/D)),2 if q<3 else 1)
    un.titik(z); z={}
    for d in ps['debu']: un.titik(d.at(t))
    k.puing(un,t*.8,HANTAM*.8,20,33,2.1); k.puing(un,t*.8,(HANTAM+4)*.8,8,61,1.7,AX,64)
    # goresan ayunan tangan dan kaki
    api=(m.MERAH,m.JINGGA,m.KUNING); air=((36,84,214),(58,146,246),(150,226,255)); w_=air if rd>.4 else api
    for j in (0,1): jejak(un,lambda q,j=j:B.telapak(q)[j],t,2,T-22,w_,5 if t<62 else 7,.9)
    if TENDANG-3<=t<TENDANG+5: jejak(ov,lambda q:np.array([54.6+DX(q)+B.P(q)['lF'][0]+2+k.SX,B.P(q)['lF'][1]-1+k.SY]),t,TENDANG-4,TENDANG+6,air,5,1.0,.6)
    # cincinnya
    for i,s in st_.items():
        if s is None: continue
        c_,n,R=s; q=t-TL[i]; A1=k.RAKSASA[BUNGA[i]]; au=(k.PANAS if (i%5+i//5)%2 else k.DINGIN); au=k.PANAS*(1-biru)+(au*(1-bw)+A1[5]*bw)*biru; pulang=t>TB[i]-9
        depan='tangan' if q<3 or pulang or (RENDAH+12+(i%5)*.9<t<ATAS-8+(i%5)*.9 and i not in(3,4,8,9)) else ('semua' if c_[2]>0 else None) if i in JUGEL and ATAS+4<t<LOMPAT else 'lantai' if t>HANTAM-3 else None; g=k.tebal(R); L.append(dict(pusat=np.asarray(c_,float),n=n,R=R,put=t*.05*(1 if i%2 else -1)+i*.13,p=1.,aura=au,depan=depan,tanah=t>HANTAM-7 and t<TB[i]-9,bodi=gl.EMAS*(1-.8*bw)+gl.PERSIK*.8*bw,ujung=A1[7],bara=.9*bw,h=g['h']*(1.1 if R>20 else 1),t=g['t']))
        tampak=1-bw; e=elipsnya(*s)
        if R>7 and tampak>.05 and t<TB[i]-12 and not (t>HANTAM-7):
            for j in (3,2,1):          # bayangan geraknya
                s2=C(i,t-1.4*j)
                if s2 is not None: k.cincin_(un,ov,*elipsnya(*s2),p=.42/j*tampak,fase=40*i+t*2,utas=True)
            pe=ease((R-7)/4)*tampak; k.cincin_(un,ov,*e,p=pe*(.85 if rd<.5 else .7),fase=40*i+t*2,isi=(.85*biru if rd<.4 else 0),f=t*1.1,k=i,R1=k.PANAS if ats<.5 or i%3 else k.DINGIN,R2=k.DINGIN if ats<.5 or i%3 else k.TOSKA_,lidah=.75,bara=.6)
        if 0<q<11 or (TB[i]-13<t<TB[i]-1):          # jejak panas di belakang cincin yang terbang
            a,b=C(i,t),C(i,max(TL[i]+.1,t-2.6))
            if b is not None and math.dist(a[0][:2],b[0][:2])>1.5:
                d=np.asarray(b[0][:2])-a[0][:2]; g=np.array([-d[1],d[0]])/np.linalg.norm(d)*2.4
                for j in (-1,0,1): k.percik_(un,b[0][0]+g[0]*j,b[0][1]+g[1]*j,a[0][0]+g[0]*j,a[0][1]+g[1]*j,.8 if j==0 else .5)
    if ats>.05:          # dua kumpulan cahaya di tengah cincin yang menari
        for sg,Rw,j in ((-1,k.DINGIN,3),(1,k.KREM,5)): h=C.tangan(0 if sg<0 else 5,t); k.gumpal(un,AX+sg*22+(h[0]-AX)*.25,48+(h[1]-66)*.3,8+2.5*math.sin(t*.2+j),6,.9*ats,t,j,Rw)
    tb=[(i,s) for i,s in st_.items() if s is not None and HANTAM-1<=t<TB[i]-13]
    for i,s in tb: lubang(un,ov,*s,t,t-HANTAM-2,i,k.RAKSASA[BUNGA[i]][5],lp,False)
    gl.lukis(un,ov,L,t,lidah=.55+.35*bw,cahaya=.75)
    for i,s in tb: lubang(un,ov,*s,t,t-HANTAM-2,i,k.RAKSASA[BUNGA[i]][5],lp,True)
    for i,a in TL.items():          # kilat saat lepas dan bunyi "klik" saat pulang
        q=t-a
        if 0<=q<3: h=B.telapak(a)[int(i>4)]; kilat(z,h[0]-k.SX,h[1]-k.SY,[5,4,2][int(q)],m.KUNING)
        q=t-TB[i]
        if 0<=q<5: h=C.lengan(i,t,.45)[0]; y={}; fx.ring(y,h[0]-k.SX,h[1]-k.SY,3+2.0*q,3+2.0*q,A(m.KUNING,215-42*q)); un.titik(y)
        if 0<=q<2: kilat(z,h[0]-k.SX,h[1]-k.SY,[3,2][int(q)],m.KUNING)
    if TENDANG<=t<TENDANG+3: kilat(z,54.6+X+B.P(t)['lF'][0]+4,57,[8,6,3][t-TENDANG],(122,214,255))
    if HANTAM<=t<HANTAM+3: y={}; kilat(y,54,68,[12,9,5][t-HANTAM],m.KUNING); un.titik(y)
    if HORMAT<=t<HORMAT+3: kilat(z,54+X,55,[4,3,2][t-HORMAT],m.KUNING)
    ov.titik(z); gp=ease((t-58)/4)*(1-ease((t-LOMPAT)/6))+ease((t-HANTAM-8)/5)*lp
    for j,h in enumerate((tN,tF)): nyala(ov if gp>.05 else un,h[0],h[1],gp*.9,t,k.DINGIN if rd>.5 else k.KREM if bw>.3 else k.PANAS,j)
    if ats+bw>.1: k.melayang(un,t,min(1,ats+bw)*.8,9,12,k.DINGIN if ats>bw else k.PANAS)
    kosong=un.a<=0; un.titik({(a+rnd(X),b+rnd(Y)):v for (a,b),v in c.items()})
    # susun: cahaya belakang, badan asli tanpa diubah, lalu yang lewat di depannya
    o=np.dstack([un.c,un.a]); o=np.round(np.clip(o,0,1)*255).astype(np.uint8); F=f.rgba(); bd=np.zeros((k.K.T,k.K.L,4),np.uint8); y0,x0=k.SY+rnd(Y),k.SX+rnd(X); hh=min(F.shape[0],k.K.T-y0); bd[y0:y0+hh,x0:x0+F.shape[1]]=F[:hh]; asli=bd[...,3]>0; o[asli]=bd[asli]
    d=ov.a>0; q=ov.a[d][:,None]; ba=o[d][:,3:]/255.; ha=q+ba*(1-q); o[d]=np.round(np.concatenate([(ov.c[d]*255*q+o[d][:,:3]*ba*(1-q))/np.maximum(ha,1e-6),ha*255],1)).astype(np.uint8); o[o[...,3]<64]=0; halo=np.zeros_like(asli)
    for (a,b),v in c.items():          # cahaya cincin api di punggungnya tetap persis, supaya tidak berkedip saat adegannya mulai
        x,y=a+rnd(X)+k.SX,b+rnd(Y)+k.SY
        if 0<=x<k.K.L and 0<=y<k.K.T and kosong[y,x] and not asli[y,x] and not d[y,x]: o[y,x]=v; halo[y,x]=True
    return o,(asli&~d)|halo
def satu_palet(F,M,n=255):
    """semua cahaya memakai satu palet; warna badan tetap persis warna aslinya"""
    badan=np.unique(np.concatenate([f[q&(f[...,3]==255)] for f,q in zip(F,M)]),axis=0); H={}
    for f,q in zip(F,M):
        c=f[(f[...,3]>0)&~q].copy(); c[:,3]=np.clip(np.round(c[:,3]/42.5)*42.5,42,255); u,j=np.unique(c.view(np.uint32),return_counts=True)
        for a,b in zip(u,j): H[int(a)]=H.get(int(a),0)+int(b)
    W=np.frombuffer(np.array(list(H),np.uint32).tobytes(),np.uint8).reshape(-1,4).astype(float); b=np.array(list(H.values()),float); r=np.random.default_rng(3); sk=np.array([1,1.2,.8,1.6]); s=W[r.choice(len(W),24000,p=b**.6/(b**.6).sum())]*sk; z,_=kmeans2(s,n-len(badan),18,minit='++',seed=3); P=np.clip(np.round(z/sk),0,255).astype(np.uint8); P[:,3]=np.clip(np.round(np.round(P[:,3]/42.5)*42.5),42,255); from scipy.spatial import cKDTree; tr=cKDTree(P*sk); O=[]
    for f,q in zip(F,M): g=f.copy(); d=(f[...,3]>0)&~q; g[d]=P[tr.query(f[d]*sk)[1]]; O.append(g)
    return O
def cincin(S):
    B=Badan(S.st); C=Cincin(B); al=fase(0,(T-1)*S.k); debu=lambda t0,x,n,q:fx.Puffs([(t0+i%3,x+(i-n/2)*1.4,71,(i-n/2)*.42*q,.25+.12*(i%3),2.0+.5*(i%3),13+i%5) for i in range(n)],DEBU)
    ps=dict(debu=[debu(17,54,12,1.1),debu(23,62,7,.7),debu(30,58,6,.6),debu(37,47,7,.7),debu(44,60,7,.7),debu(LOMPAT,54,10,1.0),debu(HANTAM,54,18,1.7),debu(79,48,6,.7),debu(95,62,6,.7),debu(138,45,6,.6),debu(149,62,6,.6)]); F=[]; M=[]
    for t in range(T): o,q=gambar(B,C,t,al(t*S.k),ps); F.append(o); M.append(q)
    F=satu_palet(F,M); fr=[]; dx,dy=BX+54-128,BY+73-112
    for t,o in enumerate(F):
        z=np.zeros((BH,BW,4),np.uint8); z[dy:dy+k.K.T,:k.K.L+dx]=o[:,-dx:][:,:BW]; fr.append(z); LETAK[id(z)]=(rnd(DX(t)),rnd(DY(t)))
    S.add('cincin',fr,saat=dict(lepas=PUKUL[0],tendang=TENDANG,hantam=HANTAM,pulang=rnd(TB[0]))); return S
if __name__=='__main__':
    S=Aksi('shang'); cincin(S); f=np.stack(S.seq['cincin']['frames']); np.savez_compressed(sys.argv[1],f=f); q=0
    for z in f: ys,xs=np.where(z[...,3]>0); q+=(xs.max()-xs.min()+1)*(ys.max()-ys.min()+1)
    print(f.shape,'luas potongan',q/1e6,'juta px =',q*4/1e6,'MB')
