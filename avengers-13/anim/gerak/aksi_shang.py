"""Shang-Chi: sepuluh gelang, lima di tiap lengan. Semuanya bisa lepas dari lengan, terbang, menghantam, lalu kembali ke tempatnya.

serang    = satu pukulan; lima gelang lengan depan melesat beruntun dan pulang satu per satu
jurus     = sepuluh gelang mengitarinya, ditembakkan lewat lima pukulan, berjajar jadi terowongan api, lalu pulang 5-5
gaya      = lima gelang menari di atas telapaknya, dilempar, lalu ditangkap di lengan
pamungkas = ia melayang di dalam cincin api yang membesar, cincin itu menggelinding sebagai roda api, dan gelangnya menyusul"""
from aksi import *
import shang as m
MERAH,JINGGA,TUA,KUNING,PIJAR,EMAS=m.MERAH,m.JINGGA,m.TUA,m.KUNING,m.PIJAR,m.EMAS
GELAP=(120,30,40); GT,GP,GS,GR,GA=(255,247,200),(250,200,88),(206,130,46),(122,66,32),(30,4,20)
API4=(GELAP,MERAH,JINGGA,PIJAR)
# ------------------------------------------------------------------ gelang yang terbang
def gelang(o,x,y,r=3.4,k=.34,rot=0.0,panas=0.0,a=1.0,tepi=True):
    """satu gelang: elips berputar rot derajat, pipihnya k. panas 0..1 = membara"""
    c,s=math.cos(math.radians(rot)),math.sin(math.radians(rot)); n=int(2*math.pi*r*1.6)+10; z={}
    for w in ((0,) if r<4.6 else (0,1)):
        for j in range(n):
            f=2*math.pi*j/n; u,v=(r-w)*math.cos(f),max(.35,(r-w)*k)*math.sin(f); X,Y=x+u*c-v*s,y+u*s+v*c; t=math.cos(f+math.radians(rot)-math.radians(235))
            q=GT if t>.62 else GP if t>.05 else GS if t>-.6 else GR
            if panas: q=tuple(rnd(e+(g-e)*panas*(.85 if t>0 else .6)) for e,g in zip(q,PIJAR if t>0 else JINGGA))
            z[(rnd(X),rnd(Y))]=A(q,255*a)
    if tepi:
        for (X,Y) in list(z):
            for d in ((1,0),(-1,0),(0,1),(0,-1)):
                q=(X+d[0],Y+d[1])
                if q not in z: o.setdefault(q,A(GA,235*a))
    o.update(z); return o
def ekor(o,P,t,n,c=JINGGA,a=190,tebal=1):
    """jejak panas di belakang gelang: P(t) -> (x,y)"""
    pita(o,P,t,n,[(0,PIJAR)] if tebal<1 else [(-1,MERAH),(1,c),(0,KUNING)] if tebal==1 else [(-2,MERAH),(2,MERAH),(-1,c),(1,c),(0,PIJAR)],a,.5); return o
def rantai(o,pts,t,c=JINGGA,a=150):
    """tenaga yang menyambung gelang satu ke gelang berikutnya"""
    for i,(p,q) in enumerate(zip(pts,pts[1:])):
        z={}; w=1.1*math.sin(1.9*t+2.1*i); B=fx.bolt(p[0],p[1],q[0],q[1],int(t)*7+i,1.6+abs(w),3); fx.drawbolt(z,B,A(KUNING if (int(t)+i)%2 else c,a),A(MERAH,a*.45)); 
        for k_,v in z.items(): o.setdefault(k_,v)
def campur(p,q,u): return tuple(a+(b-a)*u for a,b in zip(p,q))
def lengkung(p,q,u,h=0.0,s=0.0):
    """p -> q melengkung: h = tinggi busurnya ke atas, s = ke samping"""
    k=4*u*(1-u); return (p[0]+(q[0]-p[0])*u+s*k,p[1]+(q[1]-p[1])*u-h*k)
def di_lengan(P,i,X=0,Y=0):
    """titik gelang ke-i (0-4 lengan dekat, 5-9 lengan jauh; 0 = dekat siku) pada pose P"""
    sN,sF=m.bahu(P); x,y=m.letak(sN,*P['aN'],i) if i<5 else m.letak(sF,*P['aF'],i-5); return x+X,y+Y
def arah_lengan(P,i): return -(P['aN'] if i<5 else P['aF'])[1]
def debu(t0,x,n=10,k=1.0,s=1): return fx.Puffs([(t0+i%3,x+(i-n/2)*1.2,71,(i-n/2)*.42*k,.25+.12*(i%3),2.0+.5*(i%3),13+i%5) for i in range(n)],DEBU)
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
class Lakon:
    """satu aksi: K = pose kunci, T gambar. gl(i,t) -> None bila gelang ke-i ada di lengan, atau dict(x,y,r,k,rot,panas,depan) bila terbang"""
    def __init__(s,S,nama,K,T,gl=None,efek=None,dx=None,dy=None,**k):
        al=fase(0,(T-1)*S.k); dx=dx or (lambda t:0.0); dy=dy or (lambda t:0.0); fr=[]
        for t in range(T):
            P=track(K,t); X,Y=dx(t),dy(t); P=tanah(m,P) if abs(Y)<.01 else P; un={}; ov={}; G={}
            if gl:
                for i in range(10):
                    g=gl(i,t)
                    if g: G[i]=g
            P['gN']=tuple(0 if i in G else 1 for i in range(5)); P['gF']=tuple(0 if i+5 in G else 1 for i in range(5))
            f,c=m.lapis(P,al(t*S.k)); un.update({(x+rnd(X),y+rnd(Y)):v for (x,y),v in c.items()})
            if efek: efek(t,P,un,ov,X,Y,G)
            for i,g in sorted(G.items(),key=lambda q:q[1].get('z',0)): gelang(ov if g.get('depan',1) else un,g['x'],g['y'],g.get('r',3.4),g.get('k',.34),g.get('rot',0),g.get('panas',0),g.get('a',1))
            fr.append(stage(f,un,ov,X,Y))
        S.add(nama,fr,**k)
def pos(g): return g['x'],g['y']
# ------------------------------------------------------------------ serang: satu pukulan, lima gelang
def serang(S):
    st=S.st; T=46; W=pose(st,hd=1.0,ut=1.0,li=.9,lN=(-5.6,71,'flat'),lF=(5.8,71,'flat'))
    A0=pose(W,b=2.2,bh=2.5,ln=-1.6,aN=(-74,62),aF=(58,96),rx=1.0,ry=1.0); P0=pose(W,b=1.6,bh=1.6,ln=2.6,aN=(82,91),aF=(-34,40),lN=(-6.6,71,'up1'),lF=(6.8,71,'flat'),rx=-3.0,ry=-.4)
    K=[(0,st,None),(3,pose(st,hd=.6,b=.8,lN=(-4.6,69.4,'down'),aN=(-40,20),aF=(30,50),ut=.6),ease),(7,A0,ease),(9,pose(A0,b=2.6,bh=2.9,ln=-2.0,aN=(-80,58)),ease),(11,P0,berat),(12,pose(P0,ln=3.2,aN=(86,91)),lin),(17,pose(P0,ln=2.6,aN=(84,90)),ease),
       (24,pose(P0,ln=1.8,b=1.2,bh=1.2,aN=(80,96)),ease),(34,pose(P0,ln=.8,b=1.2,bh=1.0,aN=(74,92),aF=(6,30),rx=-1.0),ease),(38,pose(W,b=.8,bh=.8,ln=.2,hd=.6,aN=(20,34),aF=(18,16),lN=(-4.4,69.6,'down'),lF=(4.4,71,'flat'),ut=.6),ease),(45,st,ease)]
    Pt=lambda t:track(K,t); TJ=[11.0+.9*(4-i) for i in range(5)]; TB=[27.0+1.9*i for i in range(5)]; SAS=[(132+3.4*(i%2),50.5+[-5,3,-1,5,0][i]) for i in range(5)]
    def jalur(i,t):
        a,b=TJ[i],TB[i]; p=di_lengan(Pt(a),i); s=SAS[i]; z=a+4.2
        if t<z: return lengkung(p,s,cepat((t-a)/4.2),1.5*(i-2))
        if t<z+2.4: return (s[0]+1.2*math.sin(3*t+i),s[1]+.8*math.cos(4*t+i))
        u=ease((t-z-2.4)/(b-z-2.4)); return lengkung(s,di_lengan(Pt(t),i),u,17-5*(i%3) if i%2 else -7+2*i)
    def gl(i,t):
        if i>4 or not TJ[i]<=t<TB[i]: return None
        x,y=jalur(i,t); q=t-TJ[i]; maju=q<6.6; return dict(x=x,y=y,r=3.2 if maju else 3.5,k=.34 if maju else .3+.5*abs(math.sin(.6*t+i)),rot=90 if maju else 90+40*math.sin(.5*t+i),panas=.75 if maju else .35,z=i)
    sp=[fx.Sparks(11+i,9,SAS[i][0]+3,SAS[i][1],3.1,180,75,[PIJAR,KUNING,JINGGA,MERAH],(6,13),.16,TJ[i]+4.2,.94,1,73) for i in range(5)]; dt=[fx.Sparks(40+i,4,0,0,1.2,-90,70,[GT,GP],(4,7),.08,0,.9,1) for i in range(5)]; ds=debu(10,46,8,.8)
    def efek(t,P,un,ov,X,Y,G):
        un.update({q:c for q,c in ds.at(t).items() if q not in un})
        if 5<=t<11: x,y=m.lengan(m.ATN,m.BWN,m.bahu(P)[0],*P['aN'])[2]; fx.tarik(ov,t,x,y,3,7,1,11,KUNING,7)
        if t in(11,12): garis_laju(un,40,46,58,26,JINGGA,t,6,3); 
        for i in range(5):
            q=t-TJ[i]
            if 0<=q<TB[i]-TJ[i]: ekor(un if q>7 else ov,lambda z,i=i:jalur(i,max(TJ[i],z)),t,3.2 if q<6.6 else 4.5,a=215 if q<6.6 else 120)
            k=t-TJ[i]-4.2
            if 0<=k<4: kilat(ov,SAS[i][0]+3,SAS[i][1],[7,5,4,2][int(k)],KUNING); lingkar(un,SAS[i][0]+2,SAS[i][1],4+3.4*k,A(JINGGA,220-50*k),1)
            for z,c in sp[i].at(t).items(): ov.setdefault(z,c)
            k=t-TB[i]
            if 0<=k<3: x,y=di_lengan(P,i); fx.disc(ov,x,y,[2.6,1.8,1][int(k)],A(GT,[230,170,110][int(k)])); un.update(fx.ring({},x,y,3+2*k,3+2*k,A(EMAS,190-55*k)))
        maju=[pos(G[i]) for i in (4,3,2,1,0) if i in G and t-TJ[i]<6.6]
        if len(maju)>1: rantai(un,[di_lengan(P,4)]+maju[::-1] if t<16 else maju[::-1],t)
        if 15<=t<19: q=t-15; lingkar(un,136,50,8+7*q,A(PIJAR,210-50*q),2 if q<2 else 1)
    kena=lambda t:-.9*max([0]+[1-(t-q)/2.0 for q in TB if 0<=t-q<2.0])
    Lakon(S,'serang',K,T,gl,efek,lambda t:kena(t)+3.0*ease((t-9)/2)*(1-ease((t-30)/8)),None,saat=dict(kena=15))
if __name__=='__main__':
    S=Aksi('shang'); serang(S); lihat(S,'serang',[0,3,7,9,10,11,12,13,14,15,16,17,18,20,22,24,26,28,30,32,34,37,40,45],k=3,cols=6)
