"""Shang-Chi: sepuluh gelang, lima di tiap lengan. Semuanya bisa lepas dari lengan, terbang, menghantam, lalu kembali ke tempatnya.

serang    = satu pukulan; lima gelang lengan depan melesat beruntun dan pulang satu per satu
jurus     = sepuluh gelang mengitarinya, ditembakkan lewat lima pukulan, berjajar jadi terowongan api, lalu pulang 5-5
gaya      = lima gelang menari di atas telapaknya, dilempar, lalu ditangkap di lengan
pamungkas = ia melayang di dalam cincin api yang membesar, cincin itu menggelinding sebagai roda api, dan gelangnya menyusul
cincin    = adegan panjangnya: pukulan, tendangan, dan lompatannya menggerakkan sepuluh cincin raksasa (cincin_shang.py)"""
from aksi import *
import shang as m
from luwes import Luwes
from logam import elips
MERAH,JINGGA,TUA,KUNING,PIJAR,EMAS=m.MERAH,m.JINGGA,m.TUA,m.KUNING,m.PIJAR,m.EMAS
GELAP=(120,30,40); GT,GP,GS,GR,GA=(255,247,200),(250,200,88),(206,130,46),(122,66,32),(30,4,20)
API4=(GELAP,MERAH,JINGGA,PIJAR)
# ------------------------------------------------------------------ gelang yang terbang
def gelang(o,x,y,r=3.4,k=.34,rot=0.0,panas=0.0,a=1.0,tepi=True,bagian=0,h=None):
    """satu gelang yang lepas dari lengan: cincin tembaga berukir, sedikit lebih besar daripada saat melingkari lengan supaya lubangnya terbaca"""
    return elips(o,x,y,r*1.32 if r<4.2 else r+.9,k,rot,max(.35,panas),a,bagian,.004*x+.07*r,h or max(.6,.13*r))
def ekor(o,P,t,n,a=190,tebal=1):
    """jejak panas di belakang gelang: P(t) -> (x,y)"""
    pita(o,P,t,n,[(0,KUNING)] if tebal<1 else [(-1,MERAH),(1,JINGGA),(0,KUNING)] if tebal==1 else [(-2,MERAH),(2,MERAH),(-1,JINGGA),(1,JINGGA),(0,PIJAR)],a,.5); return o
def rantai(o,pts,t,c=JINGGA,a=150):
    """tenaga yang menyambung satu gelang ke gelang berikutnya"""
    for i,(p,q) in enumerate(zip(pts,pts[1:])):
        z={}; B=fx.bolt(p[0],p[1],q[0],q[1],int(t)*7+i,1.6+abs(1.1*math.sin(1.9*t+2.1*i)),3); fx.drawbolt(z,B,A(KUNING if (int(t)+i)%2 else c,a),A(MERAH,a*.45))
        for k_,v in z.items(): o.setdefault(k_,v)
def lengkung(p,q,u,h=0.0,s=0.0):
    """p -> q melengkung: h = tinggi busurnya ke atas, s = ke samping"""
    k=4*u*(1-u); return (p[0]+(q[0]-p[0])*u+s*k,p[1]+(q[1]-p[1])*u-h*k)
def debu(t0,x,n=10,k=1.0): return fx.Puffs([(t0+i%3,x+(i-n/2)*1.2,71,(i-n/2)*.42*k,.25+.12*(i%3),2.0+.5*(i%3),13+i%5) for i in range(n)],DEBU)
def semburan(ov,x0,y0,x1,w,t,a=1.0):
    """api yang memancar mendatar: inti pijar, dua pita melilit, lidah di tepinya"""
    n=int(x1-x0)
    for i in range(n+1):
        u=i/max(1,n); x=rnd(x0+i); k=w*min(1,.35+i/9)*(1-.25*u)*(1+.16*math.sin(.42*i-1.7*t)+.10*math.sin(.9*i+2.3*t)); k=k*math.sqrt(max(0,min(1,(n-i+1)/7)))
        for j in range(-int(k+2),int(k+3)):
            r=abs(j+.35*math.sin(.3*i-1.1*t))/max(k,.5)
            if r<=1.12: ov[(x,rnd(y0)+j)]=A(PIJAR if r<.36 else KUNING if r<.62 else JINGGA if r<.88 else MERAH,255*a)
    for s in (0,math.pi):
        for i in range(n+1):
            z=math.sin(.24*i-1.25*t+s); y=y0+z*(w+2.4)*min(1,i/10)
            if math.cos(.24*i-1.25*t+s)>-.25: ov[(rnd(x0+i),rnd(y))]=A(KUNING if z*z<.5 else JINGGA,235*a); ov.setdefault((rnd(x0+i),rnd(y)+1),A(MERAH,170*a))
def napas(T):
    """napas dan ayunan lengan yang sangat kecil: tanpa ini ia mematung di antara dua pose kunci"""
    h=lambda f,p,a:(lambda z:a*np.sin(z*f+p)*np.clip((z-3)/8,0,1)*np.clip((T-11-z)/8,0,1)); return dict(b=h(.21,0,.3),bh=h(.21,-.7,.35),aN0=h(.17,.4,1.8),aN1=h(.17,-.5,3.6),aF0=h(.17,2.2,1.8),aF1=h(.17,1.3,3.6))
class Lakon:
    """satu aksi: K = pose kunci, T = jumlah gambar, dx/dy = perpindahan badan. Gelang 0-4 = lengan dekat, 5-9 = lengan jauh (0 dan 5 = dekat siku)"""
    def __init__(s,S,nama,K,T,dx=None,dy=None): s.S,s.nama,s.K,s.T=S,nama,K,T; s.L=Luwes(K,T,1.0,napas(T)); s.dx=dx or (lambda t:0.0); s.dy=dy or (lambda t:0.0); s.al=fase(0,(T-1)*S.k)
    def P(s,t):
        """badan mengalir dan lengannya menyusul; telapak kakinya tetap menurut pose kuncinya"""
        a=track(s.K,max(0,min(s.T-1,t))); a.update(s.L(t)); return a
    def di(s,i,t,geser=0.0):
        """titik gelang ke-i di lengannya pada saat t; geser = sudah meluncur sekian gelang ke arah tangan"""
        P=s.P(t); sN,sF=m.bahu(P); x,y=m.letak(sN,*P['aN'],i+geser) if i<5 else m.letak(sF,*P['aF'],i-5+geser); return x+s.dx(t),y+s.dy(t)
    def sudut(s,i,t): P=s.P(t); return -(P['aN'] if i<5 else P['aF'])[1]
    def tangan(s,dekat,t):
        """titik tepat di depan kepalan"""
        return s.di(0 if dekat else 5,t,6.2)
    def main(s,gl=None,efek=None,ubah=None,**k):
        """gl(i,t) -> None bila gelang ke-i ada di lengan, atau dict(x,y,r,k,rot,panas,depan,belah,a) bila terbang; ubah(t,P) mengubah pose sesaat"""
        S=s.S; fr=[]
        for t in range(s.T):
            P=s.P(t); X,Y=s.dx(t),s.dy(t); P=ubah(t,P) if ubah else P; P=tanah(m,P) if abs(Y)<.01 else P; un={}; ov={}; G={}
            if gl:
                for i in range(10):
                    g=gl(i,t)
                    if g: G[i]=g
            P['gN']=tuple(0 if i in G else 1 for i in range(5)); P['gF']=tuple(0 if i+5 in G else 1 for i in range(5))
            f,c=m.lapis(P,s.al(t*S.k)); un.update({(x+rnd(X),y+rnd(Y)):v for (x,y),v in c.items()})
            if efek: efek(t,P,un,ov,X,Y,G)
            for i,g in sorted(G.items(),key=lambda q:q[1].get('z',0)):
                q=(g['x'],g['y'],g.get('r',3.4),g.get('k',.34),g.get('rot',0),g.get('panas',0),g.get('a',1))
                if g.get('belah'): gelang(un,*q,True,-1,.5); gelang(ov,*q,True,1,.5)          # terowongannya tipis supaya apinya terlihat di dalam
                else: gelang(ov if g.get('depan',1) else un,*q)
            fr.append(stage(f,un,ov,X,Y))
        S.add(s.nama,fr,**k)
def klik(ov,un,x,y,q):
    """gelang masuk kembali ke lengan: kilap sesaat"""
    if 0<=q<4: un.update(fx.ring({},x,y,3+2*q,3+2*q,A(EMAS,200-50*q)))
    if 0<=q<2: kilat(ov,x,y,[2,1][int(q)],GP)
def pos(g): return g['x'],g['y']
def tambah(o,z):
    """cahaya tipis di belakang semuanya: tidak menimpa yang sudah lebih terang"""
    for q,c in z.items():
        if q not in o or o[q][3]<c[3]: o[q]=c
# ------------------------------------------------------------------ serang: satu pukulan, lima gelang
def serang(S):
    st=S.st; T=46; W=pose(st,hd=1.0,ut=1.0,li=.9,lN=(-5.6,71,'flat'),lF=(5.8,71,'flat'))
    A0=pose(W,b=2.2,bh=2.5,ln=-1.6,aN=(-74,62),aF=(58,96),rx=1.0,ry=1.0); P0=pose(W,b=1.6,bh=1.6,ln=2.6,sn=7.0,aN=(82,91),aF=(-34,40),lN=(-6.6,71,'up1'),lF=(6.8,71,'flat'),rx=-3.0,ry=-.4)
    K=[(0,st,None),(3,pose(st,hd=.6,b=.8,lN=(-4.6,69.4,'down'),aN=(-40,20),aF=(30,50),ut=.6),ease),(7,A0,ease),(9,pose(A0,b=2.6,bh=2.9,ln=-2.0,aN=(-80,58)),ease),(11,P0,berat),(12,pose(P0,ln=3.2,aN=(86,91)),lin),(17,pose(P0,ln=2.6,aN=(84,90)),ease),
       (24,pose(P0,ln=1.8,b=1.2,bh=1.2,aN=(80,96)),ease),(34,pose(P0,ln=.8,b=1.2,bh=1.0,sn=4.0,aN=(74,92),aF=(6,30),rx=-1.0),ease),(38,pose(W,b=.8,bh=.8,ln=.2,hd=.6,aN=(20,34),aF=(18,16),lN=(-4.4,69.6,'down'),lF=(4.4,71,'flat'),ut=.6),ease),(45,st,ease)]
    TJ=[11.0+.9*(4-i) for i in range(5)]; TB=[27.0+1.9*i for i in range(5)]; SAS=[(140+3.4*(i%2),50.5+[-5,3,-1,5,0][i]) for i in range(5)]
    kena=lambda t:-.9*max([0]+[1-(t-q)/2.0 for q in TB if 0<=t-q<2.0]); L=Lakon(S,'serang',K,T,lambda t:kena(t)+3.0*ease((t-9)/2)*(1-ease((t-30)/8)))
    def jalur(i,t):
        a,b=TJ[i],TB[i]; p=L.di(i,a); s=SAS[i]; z=a+4.2
        if t<z: return lengkung(p,s,cepat((t-a)/4.2),1.5*(i-2))
        if t<z+2.4: return (s[0]+1.2*math.sin(3*t+i),s[1]+.8*math.cos(4*t+i))
        u=ease((t-z-2.4)/(b-z-2.4)); return lengkung(s,L.di(i,t),u,17-5*(i%3) if i%2 else -7+2*i)
    def gl(i,t):
        if i>4 or not TJ[i]<=t<TB[i]: return None
        x,y=jalur(i,t); q=t-TJ[i]; maju=q<6.6; return dict(x=x,y=y,r=3.2 if maju else 3.5,k=.34 if maju else .3+.5*abs(math.sin(.6*t+i)),rot=90 if maju else 90+40*math.sin(.5*t+i),panas=.75 if maju else .35,z=i)
    sp=[fx.Sparks(11+i,9,SAS[i][0]+3,SAS[i][1],3.1,180,75,[PIJAR,KUNING,JINGGA,MERAH],(6,13),.16,TJ[i]+4.2,.94,1,73) for i in range(5)]; ds=debu(10,46,8,.8)
    def efek(t,P,un,ov,X,Y,G):
        for q,c in ds.at(t).items(): un.setdefault(q,c)
        if 5<=t<11: x,y=L.tangan(1,t); fx.tarik(ov,t,x,y,3,7,1,11,KUNING,7)
        if t in(11,12): garis_laju(un,40,46,58,26,JINGGA,t,6,3)
        for i in range(5):
            q=t-TJ[i]
            if 0<=q<TB[i]-TJ[i]: ekor(un if q>7 else ov,lambda z,i=i:jalur(i,max(TJ[i],z)),t,3.2 if q<6.6 else 4.5,a=215 if q<6.6 else 120)
            k=t-TJ[i]-4.2
            if 0<=k<4: kilat(ov,SAS[i][0]+3,SAS[i][1],[7,5,4,2][int(k)],KUNING); lingkar(un,SAS[i][0]+2,SAS[i][1],4+3.4*k,A(JINGGA,220-50*k),1)
            for z,c in sp[i].at(t).items(): ov.setdefault(z,c)
            klik(ov,un,*L.di(i,t),t-TB[i])
        maju=[pos(G[i]) for i in (4,3,2,1,0) if i in G and t-TJ[i]<6.6]
        if len(maju)>1: rantai(un,maju[::-1],t)
        if 15<=t<19: q=t-15; lingkar(un,144,50,8+7*q,A(PIJAR,210-50*q),2 if q<2 else 1)
    L.main(gl,efek,saat=dict(kena=15))
# ------------------------------------------------------------------ jurus: sepuluh gelang
def jurus(S):
    st=S.st; T=124; H=dict(hd=1.0,ut=1.0,li=1.0); W=pose(st,**H,lN=(-6.2,71,'flat'),lF=(6.2,71,'flat'),b=2.2,bh=2.2)
    buka=pose(W,hd=0.0,aN=(-58,-34),aF=(58,34),b=2.4,bh=2.4,pN=1,pF=1); silang=pose(W,hd=.2,aN=(16,132),aF=(-16,-132),b=1.6,bh=1.8)
    TP=[52,57,62,67,72]                     # lima pukulan: dekat, jauh, dekat, jauh, dekat
    pk=lambda n,m_=0:pose(W,ln=2.2,sn=7.5,sf=-1.0,aN=(84,91),aF=(-62,58),tw=-1.0,b=1.8,bh=1.8) if n else pose(W,ln=1.8,sn=-1.5,sf=2.0,aN=(-70,60),aF=(86,91),tw=1.0,b=2.0,bh=2.0)
    tarikP=lambda n:pose(pk(1-n),ln=-.6)
    muat=pose(W,ln=-2.4,b=3.0,bh=3.2,sn=1.0,sf=-3.0,aN=(-66,48),aF=(-58,62),lN=(-7.2,71,'flat'),lF=(6.6,71,'flat'),rx=2.0,ry=1.0,it=.35,R=20.5); dorong=pose(W,ln=3.2,b=1.8,bh=1.6,sn=6.0,sf=1.0,aN=(74,92),aF=(84,86),pN=1,pF=1,lN=(-8.0,71,'up1'),lF=(7.4,71,'flat'),rx=-4.0,it=.8,R=21.5,lp=.7)
    terima=pose(W,hd=0.0,ln=0,b=1.2,bh=1.2,aN=(-62,-78),aF=(62,78),lN=(-4.6,71,'flat'),lF=(4.6,71,'flat'),it=.1)
    K=[(0,st,None),(5,pose(W,hd=0.0,b=1.0,bh=1.0,aN=(-22,4),aF=(22,-4),lN=(-4.8,69.6,'down'),lF=(4.8,71,'flat')),ease),(10,silang,ease),(14,pose(silang,b=2.4,bh=2.8),ease),(17,buka,berat),(26,pose(buka,b=1.8,bh=1.8,aN=(-70,-52),aF=(70,52)),ease),
       (34,pose(W,hd=.6,aN=(-40,-120),aF=(50,96),b=1.2,bh=1.0,pN=1,pF=1),ease),(42,pose(W,hd=.9,aN=(38,120),aF=(24,62),b=2.0,bh=2.0,pN=1,pF=1,ln=.4),ease),(48,pose(tarikP(1),b=2.6,bh=2.8,ln=-1.4),ease)]
    for j,t in enumerate(TP): n=1-j%2; K+=[(t-1.6,pose(tarikP(n),ln=-1.0),ease),(t,pk(n),berat),(t+2,pose(pk(n),ln=2.8),lin)]
    K+=[(80,pose(W,ln=.2,sn=2,aN=(30,70),aF=(40,84),b=2.0,bh=2.0),ease),(87,muat,ease),(91,pose(muat,ln=-2.9,b=3.3,bh=3.6,it=.6),ease),(93,dorong,berat),(94,pose(dorong,ln=3.8),lin),(104,pose(dorong,ln=3.0,it=.9),lin),(107,pose(dorong,ln=2.0,it=.3,R=19.5,li=.8),ease),(110,terima,ease),(118,pose(terima,b=.8,bh=.8),ease),(123,st,ease)]
    TL=[17+.55*(4-(i%5)) for i in range(10)]; TT=[80+.45*i for i in range(10)]; TR=[104.5+.7*(2*(i%5)+(i//5)) for i in range(10)]; TB=[TR[i]+8 for i in range(10)]
    tembak={}                                # gelang mana dilepas pukulan mana: tiap pukulan satu dari kiri, satu dari kanan
    for j in range(5): tembak[j]=(TP[j],1-j%2,0); tembak[5+j]=(TP[j]+1.0,1-j%2,1)
    kena=lambda t:sum(.8*max(0,1-(t-q)/2.2) for q in TB if 0<=t-q<2.2)
    L=Lakon(S,'jurus',K,T,lambda t:2.0*ease((t-46)/6)*(1-ease((t-104)/6))-(2.6*max(0,1-(t-93)/8) if 93<=t<101 else 0)); SAS=lambda i:(150+4.5*math.cos(i*2.4),47+7*math.sin(i*2.4))
    def orbit(i,t):
        """sepuluh gelang berbaris mengitari badan seperti manik"""
        q=t-20; sudut=math.radians(36*(i if i<5 else i)+ (6.5*q+.17*q*q)); rx=29+2*math.sin(.2*q); ry=8.5+3*math.sin(.13*q+.6); return 54+rx*math.cos(sudut),49+ry*math.sin(sudut)-3*math.sin(.16*q+i*1.3),math.sin(sudut),abs(math.cos(sudut))
    def terowong(i,t): return 86+6.7*i,48.5+.8*math.sin(.7*t+i*.9)
    def titik(i,t):
        """-> x, y, r, k, rot, panas, depan"""
        tp,n,dua=tembak[i]
        if t<TL[i]+2.6: u=(t-TL[i])/2.6; x,y=L.di(i,TL[i]+0*t,u*(5.4-(i%5))); return x,y,3.3,.36,L.sudut(i,t),.5,1
        if t<TL[i]+10:
            u=ease((t-TL[i]-2.6)/7.4); p=L.di(i,TL[i],5.4-(i%5)); x,y,z,w=orbit(i,t); X,Y=lengkung(p,(x,y),u,10*(1-i%5/6),-9 if i<5 else 9); return X,Y,3.4,.36+.5*w*u,90*u+L.sudut(i,TL[i])*(1-u),.5,1 if z>0 or u<.5 else 0
        if t<tp-5: x,y,z,w=orbit(i,t); return x,y,3.4+.3*z,.30+.62*w,90,.35+.3*max(0,(t-40)/12),1 if z>0 else 0
        if t<tp: x,y,z,w=orbit(i,tp-5); u=ease((t-tp+5)/5); p=L.tangan(n,t); q=lengkung((x,y),p,u,5,0); return q[0],q[1],3.3,.34,90,.65,1
        s=SAS(i)
        if t<tp+4.4: p=L.tangan(n,tp); q=lengkung(p,s,cepat((t-tp)/4.4),-2+4*dua); return q[0],q[1],3.3,.34,90,.85,1
        if t<TT[i]: q=t-tp-4.4; r=4.5+2.5*min(1,q/6); a=i*2.4+.5*q; return s[0]-6*min(1,q/5)+r*math.cos(a),s[1]+r*.9*math.sin(a),3.4,.3+.6*abs(math.sin(.55*t+i)),90+50*math.sin(.4*t+i),.4,1
        if t<TR[i]:
            s2=titik(i,TT[i]-.01); u=ease((t-TT[i])/6); g=terowong(i,t); q=lengkung(s2[:2],g,u,8-4*(i%3)); besar=5.0+.75*i+(1.2*math.sin(1.3*t+i) if 93<=t<105 else 0); return q[0],q[1],3.4+(besar-3.4)*u,.36+.10*u+.010*i,90,.4+.55*ease((t-86)/6),2
        u=ease((t-TR[i])/8); g=terowong(i,TR[i]); q=lengkung(g,L.di(i,t),u,16-3*(i%5) if i>=5 else 6+14*(i%2),0); return q[0],q[1],max(3.4,(5+.75*i)*(1-u*1.4)+3.4*u*1.4),.36+.4*math.sin(math.pi*u),90+(L.sudut(i,t)-90)*ease(u*1.3-.3),.7*(1-u)+.2,0 if i<5 and 45<q[0]<78 else 1
    def gl(i,t):
        if not TL[i]<=t<TB[i]: return None
        x,y,r,k,ro,p,d=titik(i,t); return dict(x=x,y=y,r=r,k=k,rot=ro,panas=p,depan=1 if d else 0,belah=d==2,z=i)
    sp=[fx.Sparks(60+i,7,*SAS(i),2.8,180,80,[PIJAR,KUNING,JINGGA,MERAH],(6,12),.15,tembak[i][0]+4.4,.94,1,73) for i in range(10)]
    ap=fx.Sparks(7,40,162,48,4.6,-120,120,[PIJAR,KUNING,JINGGA,MERAH],(10,22),.17,95,.94,2,73); bk=fx.Sparks(9,26,54,50,2.6,-90,170,[PIJAR,KUNING,JINGGA],(8,16),.05,17,.94,1,73); ds=[debu(17,54,14,1.3),debu(93,46,10,1.0)]; tgk=[lambda q,i=i:titik(i,q)[:2] for i in range(10)]
    def efek(t,P,un,ov,X,Y,G):
        for d in ds:
            for q,c in d.at(t).items(): un.setdefault(q,c)
        if 9<=t<17: fx.tarik(ov,t,54+X,47,5,int(4+t),2,17,KUNING if t%2 else JINGGA,8)
        if 14<=t<17: fx.disc(un,54,47,[4,6,8][t-14],A(EMAS,120))
        if 17<=t<27: q=t-17; u=1-(1-q/10)**2; fx.shock(un,54,72,8+44*u,KUNING,230*(1-q/10)); fx.shock(un,54,72,4+34*u,MERAH,190*(1-q/10)); lingkar(un,54,48,8+30*u,A(PIJAR,200*(1-q/10)),1)
        for z,c in bk.at(t).items(): ov.setdefault(z,c)
        if 28<=t<52:                       # tenaga yang menyambung gelang di belakang badan, dan putaran debu di lantai
            urut=sorted((i for i in G if t<tembak[i][0]-5),key=lambda i:i)
            for a,b in zip(urut,urut[1:]):
                if not G[a]['depan'] and not G[b]['depan']: rantai(un,[pos(G[a]),pos(G[b])],t,a=120)
            fx.ring(un,54,72,25+3*math.sin(.5*t),4.5,A(JINGGA,120),gap=lambda d,t=t:(d*3+t*31)%360<150)
        for i in range(10):
            tp=tembak[i][0]; q=t-tp
            if TL[i]+3<=t<tp-5 and G[i]['depan']: ekor(ov,lambda z,i=i:titik(i,max(TL[i],z))[:2],t,2.4,a=105,tebal=0)
            if 0<=q<4.4: ekor(ov,lambda z,i=i:titik(i,max(tembak[i][0],z))[:2],t,3.4,a=225)
            k=q-4.4
            if 0<=k<4: x,y=SAS(i); kilat(ov,x+2,y,[6,5,3,2][int(k)],KUNING); lingkar(un,x,y,4+3.2*k,A(JINGGA,215-50*k),1)
            for z,c in sp[i].at(t).items(): ov.setdefault(z,c)
            if TR[i]+1<=t<TB[i]: ekor(un,lambda z,i=i:titik(i,max(TR[i],z))[:2],t,4.0,a=130)
            klik(ov,un,*L.di(i,t),t-TB[i])
        for j,q0 in enumerate(TP):
            q=t-q0
            if 0<=q<2: garis_laju(un,40+X,44,58,22,JINGGA,t,5,3+j)
        if 84<=t<93:                       # api tersedot ke telapak lewat terowongan
            x,y=L.tangan(1,t); fx.tarik(ov,t,x,y,9,int(6+(t-84)*1.6),1,15,KUNING if t%2 else JINGGA,8); fx.disc(ov,x,y,1.2+.28*(t-84),A(JINGGA)); fx.disc(ov,x,y,.8+.16*(t-84),A(PIJAR)); rantai(un,[pos(G[i]) for i in sorted(G) if t>=TT[i]+4],t,a=95)
        if 93<=t<107:
            x,y=L.tangan(1,t); x=max(x,L.tangan(0,t)[0]); u=min(1,(t-92)/3); a=1 if t<104 else (107-t)/3; w=(5.2 if t<103 else 5.2*(1-(t-103)/5)); semburan(ov,x+1,48.5,x+1+(163-x)*u,w,t,a)
            if t<96: kilat(ov,x+2,48,[9,7,4][t-93],KUNING)
            if t>=95: r=9+2.5*math.sin(2.1*t); fx.disc(ov,163,48.5,r,A(JINGGA,235*a)); fx.disc(ov,163,48.5,r*.68,A(KUNING,245*a)); fx.disc(ov,163,48.5,r*.38,A(PIJAR,250*a))
            for q0 in (95,98,101,104):
                q=t-q0
                if 0<=q<8: lingkar(un,163,48.5,9+2.2*q,A(PIJAR if q<3 else JINGGA,220*(1-q/8)),2 if q<3 else 1)
            for e in range(4): z=93+(e*4+t*3)%20; fx.shock(un,54,72,10+(t-93)*2.4+e*3,JINGGA,110*(1-(t-93)/14))
        for z,c in ap.at(t).items(): ov.setdefault(z,c)
        if t>=104: ledakan(ov,un,t-104,163,49,1.15,73,3,API4,False)
    def ubah(t,P):
        k=kena(t)
        if k: P=pose(P,aN=(P['aN'][0]+5*k,P['aN'][1]+8*k),aF=(P['aF'][0]-5*k,P['aF'][1]-8*k),b=P['b']+.5*k)
        return P
    L.main(gl,efek,ubah,saat=dict(lepas=17,**{'pukul%d'%(j+1):TP[j]+4 for j in range(5)},sembur=93,ledak=96))
# ------------------------------------------------------------------ gaya: gelang menari di atas telapak
def gaya(S):
    st=S.st; T=96; A_=pose(st,hd=.8,ut=.6,li=.5,aF=(36,122),pF=1,b=.6,bh=.4); NAIK=pose(st,hd=.5,ut=.6,li=.6,aF=(148,172),pF=0,b=.2,bh=-.4)
    K=[(0,st,None),(10,A_,ease),(24,pose(A_,b=1.0,bh=.8,aF=(34,120)),ease),(38,pose(A_,b=.4,bh=.2,aF=(37,123)),ease),(47,pose(A_,b=.8,bh=.6),ease),(51,pose(A_,b=1.8,bh=1.8,aF=(26,104),lN=(-3.2,71,'flat')),ease),(54,pose(A_,b=0,bh=-.4,aF=(62,138)),cepat),(59,NAIK,ease),(76,pose(NAIK,b=.6,bh=.2),ease),(80,pose(NAIK,b=.4,bh=.2,hd=.4),ease),(87,pose(st,aF=(30,52),b=.5,bh=.5,hd=.3),ease),(95,st,ease)]
    L=Lakon(S,'gaya',K,T); TL=[11+1.3*(9-i) for i in range(10)]; TB=[61+3.2*(i-5) for i in range(10)]
    pusat=lambda t:(L.tangan(0,t)[0]+1.0,L.tangan(0,t)[1]-14-1.2*math.sin(.18*t))
    def titik(i,t):
        j=i-5; q=t-TL[i]; naik=L.sudut(i,t)
        if q<3: u=q/3; x,y=L.di(i,t,u*(5.4-j)); return x,y,3.3,.36,naik,.3,1
        cx,cy=pusat(t)
        # menara: lima gelang bertumpuk makin lebar ke atas dan berputar goyang; lalu lima-limanya berkejaran di lintasan angka delapan mengitari bola api
        mx,my,mr,mk,mo=cx+1.7*math.sin(.34*t+j*1.1),cy+9.5-4.7*j,3.6+1.55*j,.30+.07*math.sin(.4*t+j),9*math.sin(.34*t+j*1.1+1.2); v=ease((t-33)/6)
        a=.27*(t-33)+j*1.2566; x,y,r,k,ro=mx+(cx+14*math.sin(a)-mx)*v,my+(cy+7.5*math.sin(2*a)-my)*v,mr+(3.7-mr)*v,mk+(.35+.55*abs(math.cos(a))-mk)*v,mo+(90-30*math.cos(a)-mo)*v
        if q<11: u=ease((q-3)/8); p=L.di(i,t,5.4-j); X,Y=lengkung(p,(x,y),u,2,3); return X,Y,3.3+(r-3.3)*u,.36+(k-.36)*u,naik+(ro-naik)*u,.3,1
        if t<48: return x,y,r,k,ro,.2+.35*v,1 if v<.5 or math.cos(a)>-.2 else 0
        if t<53: u=ease((t-48)/5); h=L.tangan(0,t); return x+(h[0]-x)*u,y+(h[1]-4-1.6*j-y)*u,r+(3.6-r)*u,k*(1-u)+.34*u,ro*(1-u),.6,1
        h=L.tangan(0,53); d=L.di(i,TB[i]); u=(t-53)/(TB[i]-53); puncak=h[1]-46-3.0*j; w=.45; y=h[1]-4-1.6*j+(puncak-h[1]+4+1.6*j)*(1-(1-u/w)**2) if u<w else puncak+(d[1]-puncak)*((u-w)/(1-w))**2; x=h[0]+(d[0]-h[0])*ease(u*1.4); return x,y,3.6,.28+.3*abs(math.sin(.7*t+j))*(1-u),12*math.sin(.5*t+j)*(1-u),.5*(1-u)+.1,1
    def gl(i,t):
        if i<5 or not TL[i]<=t<TB[i]: return None
        x,y,r,k,ro,p,d=titik(i,t); return dict(x=x,y=y,r=r,k=k,rot=ro,panas=p,depan=d,z=i)
    api=fx.Sparks(5,16,0,0,1.3,-90,60,[PIJAR,KUNING,JINGGA],(6,12),-.02,50,.95,1); kena=lambda t:sum(max(0,1-(t-q)/2.6) for q in TB[5:] if 0<=t-q<2.6)
    def efek(t,P,un,ov,X,Y,G):
        if 14<=t<53:
            cx,cy=pusat(t); v=ease((t-33)/6)*(1 if t<48 else 1-ease((t-48)/4)); w=ease((t-14)/8)*(1-v if t<48 else 0)
            if v>.05:
                for r_,w_ in ((15,22),(12,38),(9,56),(6,80)): tambah(un,fx.disc({},cx,cy,r_*v,A(m.CAHAYA,w_)))
                r=2.4*v+.4*math.sin(.9*t); fx.disc(ov,cx,cy,r+1.1,A(JINGGA)); fx.disc(ov,cx,cy,r,A(KUNING)); fx.disc(ov,cx,cy,max(.4,r-1),A(PIJAR))
            if w>.05:                    # api berpilin naik di dalam menara
                for e in range(26): a=.42*t-e*.5; z=e/25; ov.setdefault((rnd(cx+(1+5.5*z)*w*math.cos(a)),rnd(cy+11-25*z)),A(PIJAR if z<.3 else KUNING if z<.6 else JINGGA,225*w*(1-.55*z)))
            for e in range(3): a=.33*t+e*2.09; ov.setdefault((rnd(cx+13*w*math.cos(a)),rnd(cy+12*w*math.sin(a)*.8)),A(KUNING if e else PIJAR,210*w))
            if v>.9 and t<48:
                for i in range(5,10): ekor(un if not G[i]['depan'] else ov,lambda z,i=i:titik(i,max(39,z))[:2],t,4.5,a=170,tebal=0)
            x,y=L.tangan(0,t); fx.tarik(un,-t,x,y-2,4,5,1,9,KUNING,9)
        if 53<=t<58:
            x,y=L.tangan(0,53); garis_laju(ov,x,y-22,y-4,5,KUNING,t,3,5,1); fx.ring(un,x,y-3,3+3.2*(t-53),1.4+.9*(t-53),A(EMAS,210-40*(t-53)))
        for i in range(5,10):
            if 53<=t<TB[i]: ekor(un,lambda z,i=i:titik(i,max(53,z))[:2],t,3.0,a=150,tebal=0)
            q=t-TB[i]
            if 0<=q<5: x,y=L.di(i,t); klik(ov,un,x,y,q); fx.ring(un,x,y,4+2.4*q,1.6+.9*q,A(EMAS,200-40*q))
        for z,c in api.at(t).items(): x,y=L.tangan(0,53); ov.setdefault((z[0]+rnd(x),z[1]+rnd(y)-4),c)
    def ubah(t,P): k=kena(t); return pose(P,b=P['b']+.9*k,bh=P['bh']+.7*k) if k else P
    L.main(gl,efek,ubah)
# ------------------------------------------------------------------ pamungkas: roda api
def pamungkas(S):
    st=S.st; T=130; W=pose(st,hd=.2,ut=1.0,li=1.0); X_=pose(W,b=2.4,bh=2.6,aN=(18,134),aF=(-18,-134),lN=(-5.4,71,'flat'),lF=(5.4,71,'flat'),ry=1.4,it=.2)
    kaki=dict(lN=(-2.6,70.6,'down'),lF=(2.8,69.2,'down')); GB=30.0
    buka=pose(W,hd=0,b=0,bh=-.4,aN=(-86,-96),aF=(86,96),pN=1,pF=1,R=GB,it=.35,lp=1,ry=4.0,**kaki); layang_=pose(buka,aN=(-70,-112),aF=(70,112),it=.75,R=GB+1,li=1.2)
    hempas=pose(W,hd=1,ln=2.6,b=1.4,bh=1.6,aN=(88,84),aF=(-40,40),sn=7,ra=0.0,R=GB,ut=1,lN=(-4.6,68.4,'up2'),lF=(4.4,70.0,'flat'),it=.8,lp=1); tarik_=pose(W,hd=1,ln=-1.8,b=.4,bh=.4,aN=(-104,-160),aF=(60,120),R=GB,ra=0.0,it=.9,lp=1,**kaki)
    jongkok=pose(W,hd=1,ln=1.4,b=4.0,bh=4.6,aN=(30,64),aF=(-24,20),lN=(-6.4,71,'flat'),lF=(6.4,71,'flat'),ra=0.0,li=.6)
    berdiri=pose(W,hd=.6,b=.8,bh=.8,ln=.2,aN=(-30,-16),aF=(34,60),lN=(-4.6,71,'flat'),lF=(4.6,71,'flat'),ra=0.0,li=.6); terima=pose(berdiri,hd=0,aN=(-58,-72),aF=(58,72),b=1.2,bh=1.2)
    K=[(0,st,None),(6,pose(W,b=1.0,bh=1.2,aN=(-20,30),aF=(20,-30),lN=(-4.6,69.6,'down'),lF=(4.6,71,'flat')),ease),(12,X_,ease),(26,pose(X_,b=3.0,bh=3.4,it=.55,li=1.5,lp=1),ease),(29,buka,berat),(40,pose(buka,aN=(-78,-104),aF=(78,104)),ease),(52,layang_,ease),(66,pose(layang_,aN=(-64,-124),aF=(64,124),it=.95),ease),
       (67,pose(layang_,aN=(-64,-124),aF=(64,124),it=.95,ra=0.0),lin),(73,tarik_,ease),(76,pose(tarik_,ln=-2.4,aN=(-110,-164)),ease),(79,hempas,berat),(83,pose(hempas,ln=3.0,b=1.0),lin),(88,jongkok,berat),(91,pose(jongkok,b=4.4,bh=5.2),lin),(100,berdiri,ease),(104,terima,ease),(111,pose(terima,b=.8,bh=.8,ra=0.0,it=0),ease),(120,pose(terima,b=.5,bh=.5,aN=(-30,-34),aF=(30,34),it=0,ut=1,ra=0.0),ease),(121,pose(terima,b=.5,bh=.5,aN=(-26,-30),aF=(26,30),it=0,ut=1,ra=1.0),lin),(129,st,ease)]
    DY=alur([(0,0,None),(27,0,None),(44,-24,cepat),(56,-22,None),(68,-25,None),(76,-27,None),(88,0,berat),(129,0,None)]); TL=[28.5+.25*(4-i%5) for i in range(10)]; TB=[108.5+.8*(2*(i%5)+(i//5)) for i in range(10)]; L=Lakon(S,'pamungkas',K,T,lambda t:3.0*ease((t-76)/8)*(1-ease((t-94)/8)),lambda t:DY(t) if 27<t<88 else 0.0)
    TK=101; LANT=72.0
    def roda(t):
        """pusat dan sudut putar roda api setelah lepas dari punggungnya"""
        a=(54+L.dx(66),42+4+L.dy(66)); b=(97,LANT-GB-1)
        if t<78: u=ease((t-66)/12); return lengkung(a,b,u,6),2.4*(t-66)
        x=b[0]+.6*(t-78)+.066*(t-78)**2; return (x,b[1]+(-1.6*abs(math.sin(.55*(t-78)))*(1 if t<96 else 0))),2.4*12+math.degrees((x-b[0])/GB)
    AKHIR=roda(TK)[0]
    def titik(i,t):
        if t<TL[i]+2.4: u=(t-TL[i])/2.4; x,y=L.di(i,TL[i],u*(5.4-i%5)); return x,y,3.3,.36,L.sudut(i,TL[i]),.5,1
        s0=slot(i)
        if t<66: q=t-30; sp_=s0+2.2*q+.075*max(0,q)**2; c=(54+L.dx(t),42+L.P(t)['ry']+L.dy(t)); R=GB+1
        elif t<TK: c,g=roda(t); sp_=s0+2.2*36+.075*36**2+g*1.0+3.5*(t-66 if t<78 else 12); R=GB+1
        else:
            c,g=roda(TK); a=math.radians(titik_sudut(i)); q=t-TK; mulai=TB[i]-9
            if t<mulai: v=1-(1-min(1,q/9))**2; return c[0]+math.cos(a)*(GB+22*v),min(70,c[1]+math.sin(a)*(GB+16*v)-6*v),3.5,.3+.6*abs(math.sin(.6*t+i)),50*math.sin(.4*t+i)+90,.6,1
            p=titik(i,mulai-.01)[:2]; u=ease((t-mulai)/9); q=lengkung(p,L.di(i,t),u,14-5*(i%4)); return q[0],q[1],3.4,.36+.4*math.sin(math.pi*u),90+(L.sudut(i,t)-90)*ease(1.4*u-.4),.6*(1-u)+.15,1
        a=math.radians(sp_); X,Y=c[0]+math.cos(a)*R,c[1]+math.sin(a)*R
        if t<TL[i]+11: p=L.di(i,TL[i],5.4-i%5); u=ease((t-TL[i]-2.4)/8.6); X,Y=lengkung(p,(X,Y),u); return X,Y,3.4+1.0*u,.36+.64*u,L.sudut(i,TL[i])*(1-u),.5,1
        return X,Y,4.4,1.0,0,.55+.35*ease((t-44)/16),0 if 66<=t<85 else 1
    def titik_sudut(i): c,g=roda(TK); return slot(i)+2.2*36+.075*36**2+g+3.5*12
    def slot(i): return -108-36*i if i<5 else -72+36*(i-5)          # lengan kiri ke separuh kiri cincin, lengan kanan ke separuh kanan
    def gl(i,t):
        if not TL[i]<=t<TB[i]: return None
        x,y,r,k,ro,p,d=titik(i,t); return dict(x=x,y=y,r=r,k=k,rot=ro,panas=p,depan=d,z=i)
    bk=fx.Sparks(21,34,54,46,3.2,-90,175,[PIJAR,KUNING,JINGGA,MERAH],(9,18),.04,28,.94,1,73); lk=[fx.Sparks(300+i,46,AKHIR[0]+4,54,5.4,-95,95,[PIJAR,KUNING,JINGGA,MERAH],(12,26),.17,TK+i,.95,2,73) for i in range(2)]; ds=[debu(28,54,14,1.4),debu(88,58,14,1.4),fx.Puffs([(TK+2+i%5,AKHIR[0]+math.cos(i*.8)*13,60+math.sin(i*.8)*10,math.cos(i*.8)*1.7,.9-math.sin(i*.8)*.8,4.0+.7*(i%3),20) for i in range(12)],[(150,96,92),(104,60,68),(66,38,52)])]
    lidah=[(x,(78+math.sqrt(max(0,(x-97)/.075))-2.5)) for x in range(86,rnd(AKHIR[0])-6,5)]          # api yang tertinggal di lintasan roda
    def efek(t,P,un,ov,X,Y,G):
        for d in ds:
            for q,c in d.at(t).items(): un.setdefault(q,c)
        if 12<=t<28:
            fx.tarik(ov,t,54,47,5,int(5+(t-12)*1.1),2,24,KUNING if t%2 else JINGGA,9); fx.shock(un,54,72,30-1.4*((t-12)*1.3%16),JINGGA,60+90*((t-12)*1.3%16)/16)
            if t>=20: fx.disc(ov,54,48+rnd(P['b']),1+.35*(t-20),A(KUNING,230)); fx.disc(ov,54,48+rnd(P['b']),.6+.2*(t-20),A(PIJAR))
        if 28<=t<42: q=t-28; u=1-(1-q/14)**2; fx.shock(un,54,72,8+56*u,KUNING,235*(1-q/14)); fx.shock(un,54,72,4+42*u,MERAH,200*(1-q/14)); lingkar(un,54,44+Y,16+40*u,A(PIJAR,215*(1-q/14)),2 if q<4 else 1)
        for z,c in bk.at(t).items(): ov.setdefault(z,c)
        if 40<=t<67:                      # pusaran di lantai di bawahnya, tenaga menjalar dari gelang ke gelang
            for e in range(3): fx.ring(un,54,72,13+7*e+2*math.sin(.4*t+e),2.4+1.2*e,A((KUNING,JINGGA,MERAH)[e],190-40*e),gap=lambda d,t=t,e=e:(d*(3-e)+t*(37+9*e))%360<170)
            urut=[pos(G[i]) for i in (0,5,6,7,8,9,4,3,2,1) if i in G]
            if t>=50 and len(urut)==10: j=t%10; rantai(ov,[urut[j],urut[(j+1)%10],urut[(j+2)%10]],t,a=210); rantai(ov,[urut[(j+5)%10],urut[(j+6)%10],urut[(j+7)%10]],t+3,a=210)
            for e in range(6): a=e*1.05+.06*t; r=GB-3-((t*1.7+e*5)%20); un.setdefault((rnd(54+X+math.cos(a)*r),rnd(46+Y+math.sin(a)*r)),A(PIJAR,190))
        if 66<=t<TK:
            (cx,cy),g=roda(t); k=t-66
            for e in range(3,0,-1):        # bayangan panas di belakang roda
                if t>=79: (ex,ey),_=roda(t-e*1.1); fx.ring(un,ex,ey,GB+1,GB+1,A((KUNING,JINGGA,MERAH)[e-1],120-28*e),110,250,w=2)
            z=m.api(-g/11.25*4,cx-54,cy-42,R=GB+1,utuh=1,liar=1.25,inti=.95,tebal=1.25); lap=ov if t>=85 else un; lap.update({q:c for q,c in z.items() if q[1]<=73})
            z={}; fx.ring(z,cx,cy,GB*.62,GB*.62,A(JINGGA,150),gap=lambda d,g=g:(d-g*1.6)%60<34); fx.ring(z,cx,cy,GB*.36,GB*.36,A(KUNING,170),gap=lambda d,g=g:(d+g*2.2)%90<50); lap.update({q:c for q,c in z.items() if q[1]<=73})
            if t>=79:
                for e in range(5): R=fx.random.Random(t*5+e); x=cx-R.uniform(0,16); ov.setdefault((rnd(x),rnd(72-R.uniform(0,9))),A(PIJAR if e%2 else KUNING))
        for x,t0 in lidah:
            q=t-t0
            if 0<=q<22: fx.jet(un,x,73,(3.5+5.5*math.sin(math.pi*min(1,(q+3)/12)))*(1-q/22),t+x,[A(PIJAR),A(JINGGA),A(MERAH,210)],1.9*(1-q/26),180,73)
        if 79<=t<82: x,y=L.tangan(1,t); kilat(ov,x+3,y,[8,6,3][t-79],KUNING); garis_laju(un,40+X,40+Y,60+Y,26,JINGGA,t,6,3)
        if t>=TK:
            q=t-TK; ax=AKHIR[0]+3; ledakan(ov,un,q,ax,56,2.3,73,5,API4); ledakan(ov,un,q-4,ax-14,62,1.2,73,9,API4,False); ledakan(ov,un,q-6,ax+13,60,1.2,73,12,API4,False)
            if q<11: h=70*(1-(1-min(1,(q+1)/5))**2); w=8*(1-q/11); semb={}; [semb.__setitem__((rnd(ax+j+1.2*math.sin(.3*y+1.4*t)),73-y),A(PIJAR if abs(j)<w*.35 else KUNING if abs(j)<w*.65 else JINGGA if abs(j)<w*.9 else MERAH,250*(1-(y/max(h,1))**3))) for y in range(int(h)) for j in range(-int(w),int(w)+1)]; ov.update(semb)
            if q<3: kilat(ov,ax,52,[16,12,7][q],KUNING)
            if q<16: fx.shock(un,ax,72,10+37*(1-(1-q/16)**2),PIJAR,235*(1-q/16)); lingkar(un,ax,56,14+32*(1-(1-q/16)**2),A(JINGGA,220*(1-q/16)),2 if q<5 else 1)
            for s_ in lk:
                for z,c in s_.at(t).items(): ov.setdefault(z,c)
        for i in range(10):
            if TL[i]+3<=t<TL[i]+11: ekor(ov,lambda z,i=i:titik(i,max(TL[i]+2.4,z))[:2],t,3.0,a=190)
            if TB[i]-8<=t<TB[i]: ekor(un,lambda z,i=i:titik(i,max(TB[i]-9,z))[:2],t,4.0,a=130)
            klik(ov,un,*L.di(i,t),t-TB[i])
        if 111<=t<121:                     # cincin di punggungnya menyala lagi dari puncaknya
            u=ease((t-110)/10); tambah(un,{(x+rnd(X),y):c for (x,y),c in m.api(L.al(t*S.k),P['rx'],P['ry'],utuh=1,mulai=u,liar=.8*(1-u),inti=1-u).items()})
            for s in (-1,1): a=math.radians(180*u); ov.update(fx.disc({},54+X+s*18.5*math.sin(a),42-18.5*math.cos(a),1.7,A(PIJAR))) if a<2.2 else None
    kena=lambda t:sum(.8*max(0,1-(t-q)/2.2) for q in TB if 0<=t-q<2.2)
    def ubah(t,P):
        k=kena(t); g=0
        if 12<=t<28: g=.7*math.sin(2.6*t)*(t-12)/16
        return pose(P,aN=(P['aN'][0]+5*k,P['aN'][1]+8*k+6*g),aF=(P['aF'][0]-5*k,P['aF'][1]-8*k-6*g),b=P['b']+.5*k) if k or g else P
    L.main(gl,efek,ubah,saat=dict(lepas=29,hempas=79,mendarat=88,ledak=TK))
def buat():
    from cincin_shang import cincin
    S=Aksi('shang'); serang(S); jurus(S); gaya(S); pamungkas(S); cincin(S); return S
if __name__=='__main__':
    import sys
    S=Aksi('shang')
    for a in sys.argv[1:] or ['serang','jurus','gaya','pamungkas']:
        globals()[a](S); n=len(S.seq[a]['frames']); lihat(S,a,range(0,n,max(1,n//30)),k=2 if a in('jurus','pamungkas') else 3,cols=6)
