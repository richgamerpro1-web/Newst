"""Serangan cepat sambil melayang untuk empat hero terbang. Badannya gambar melayang aplikasi itu sendiri; titik pijak kanvasnya 32 px
di bawah pusat badan (HOVER_FOOT), dan aksinya mulai serta berakhir persis di gambar pertama pose melayang."""
from aksi import *
import layang
from kotlin import LAYANG
from udara import falcon_air
TITIK=32
def melayang(S):
    q=type(S)(S.mod); getattr(layang,S.mod+'_layang')(q); return q.seq['layang']['frames']
def rakit_udara(S,T,badan,efek,dx=None,dy=None,**k):
    """badan(t) = gambar rig 120x92; (dx,dy) = hentakan badan"""
    import paket_aksi; hx,hy=LAYANG[paket_aksi.NAMES[S.mod]]; dx=dx or (lambda t:0); dy=dy or (lambda t:0); fr=[]
    for t in range(T):
        X,Y=rnd(dx(t)),rnd(dy(t)); un={}; ov={}; efek(t,un,ov,X,Y); o=big(BW,BH); sisa=min(1,(T-1-t)/3)      # cahaya terakhir padam sebelum gambar penutup
        if sisa<1: un,ov=({z:A(c,c[3]*sisa) for z,c in w.items() if sisa>0} for w in (un,ov))
        LETAK[id(o)]=(X,Y); light(o,un,BX,BY); paste(o,badan(t),BX-hx+X,BY+hy-TITIK+Y); light(o,ov,BX,BY); fr.append(o)
    S.add('udara',fr,**k)
def tolak(tb,k,lama=3): return lambda t:-k*max([0]+[(1-(t-q)/lama) for q in tb if 0<=t-q<lama])
def war(S):
    from aksi_war import semprot,KN,SMK
    H=melayang(S); N=len(H); T=N+1; tb=[7,10,13,16,19,22]; LX,LY=77,24
    kulit=[fx.Sparks(30+q,2,62,26,2.1,-118,16,KN,(9,10),.34,q,.99,1) for q in tb]; asap=fx.Puffs([(q+1,LX+3,LY-1,.5,.7,1.7,10) for q in tb[::2]],SMK)
    def efek(t,un,ov,X,Y):
        for i,q in enumerate(tb):
            z=t-q
            if 0<=z<2: semprot(ov,LX+X,LY+Y,[13,8][z],t+i); fx.disc(un,LX+1,LY,[8,5][z],A(AK,[100,60][z]))
            if 0<=z<8:      # peluru pelacak: ekor pendek yang melesat
                bx=LX+8+z*14; by=LY+(bx-LX)*.10*(1 if i%2 else .55)
                for j in range(11): ov[(rnd(bx+j),rnd(by+j*.06))]=A(AI if j>7 else AK if j>3 else AO,255*(.25+.75*j/11)*(1 if z<6 else .55))
            if z==8: kilat(ov,LX+8+z*14+4,LY+(8+z*14)*.10*(1 if i%2 else .55),4,AK)
        for k in kulit:
            for z,c in k.at(t).items(): ov.setdefault(z,c)
        for z,c in asap.at(t).items(): ov.setdefault(z,c)
    rakit_udara(S,T,lambda t:H[t%N],efek,tolak(tb,1.6),saat=dict(satu=tb[0],dua=tb[2],tiga=tb[4]))
def falcon(S):
    from aksi_falcon import drone_di
    m=S.m; H=melayang(S); N=len(H); T=N+1; tb=[14,18,22]; MR=(255,54,60); PT=(255,232,226); hx,hy=LAYANG['falcon']
    AX,AY=0,-14                                     # tempat drone di gambar melayang pertama
    def letak(t):
        a=2*math.pi*t/N; p=(1.5*math.sin(a),max(-15,-14+1.6*math.sin(2*a))); b=(62+2*math.sin(t*.7),-9+1.5*math.sin(t*.9))
        if t<=3: return p
        if t<12: u=ease((t-3)/9); return p[0]+(b[0]-p[0])*u,p[1]+(b[1]-p[1])*u-7*math.sin(math.pi*u)
        if t<25: q=next((x for x in tb if 0<=t-x<3),None); return b[0]-(3-(t-q) if q is not None else 0),b[1]
        if t<34: u=ease((t-25)/9); return b[0]+(p[0]-b[0])*u,b[1]+(p[1]-b[1])*u-9*math.sin(math.pi*u)
        return p
    def badan(t):
        a=2*math.pi*t/N; k=1+1.1*math.exp(-((t-13)/6)**2); f=Frame(m.h); x,y=letak(t); f.put(m.drone(x,max(-15,y))); f.put(falcon_air(m,-14,k*(3.0*math.sin(a)+1.1*math.sin(2*a)))); return f.rgba()
    sp=[fx.Sparks(3+i,10,152+6*i,56,2.6,-110,70,[PT,MR,(150,30,44)],(6,12),.14,q+3,.94,1) for i,q in enumerate(tb)]
    def efek(t,un,ov,X,Y):
        x,y=letak(t); mx,my=46+x-hx,17+max(-15,y)+hy-TITIK+4
        for i,q in enumerate(tb):
            z=t-q
            if q-3<=t<q: fx.disc(ov,mx,my,[1,1.6,2.2][z+3],A(PT)); fx.disc(un,mx,my,[2,3,4][z+3],A(MR,120))
            if 0<=z<4:
                X1,Y1=152+6*i,56; u=min(1,(z+1)/2); a=[255,255,190,90][z]; fx.line(ov,mx,my,mx+(X1-mx)*u,my+(Y1-my)*u,A(MR,a),2); fx.line(ov,mx,my,mx+(X1-mx)*u,my+(Y1-my)*u,A(PT,a),1)
                if u>=1: kilat(ov,X1,Y1,[0,6,5,3][z],MR); lingkar(ov,X1,Y1,2+3*z,A(PT,200-40*z),1)
            for z_,c in sp[i].at(t).items(): ov.setdefault(z_,c)
        if 9<=t<17:       # kepakan kuat: angin turun di bawah sayap
            for s in (-1,1): garis_laju(un,54+s*30,54+(t-9)*2,60+(t-9)*2,9,(206,214,226),t,3,s+2,s)
    rakit_udara(S,T,badan,efek,None,lambda t:-2.4*math.sin(math.pi*max(0,min(1,(t-8)/16))),saat=dict(satu=tb[0]+1,dua=tb[1]+1,tiga=tb[2]+1))
def strange(S):
    from aksi_strange import mandala,EM,EO,ET
    H=melayang(S); N=len(H); T=N+1; TD=14
    sp=fx.Sparks(5,26,128,44,3.4,0,66,[ET,EM,EO],(7,13),.10,TD+5,.93,1)
    def efek(t,un,ov,X,Y):
        x=79; q=t-TD
        if 3<=t<TD: k=ease((t-3)/8); mandala(ov,x,42,15*k+2*ease((t-10)/4),t*1.3,1,.60); mandala(un,53,48,9*k,t*1.7,.6,1)
        if 0<=q<16:
            u=cepat(min(1,(q+1)/7)); X1=x+u*46; a=max(0,1-max(0,q-6)/9); mandala(ov,X1,42,17+q*.7,t*1.7,a,.50)
            for j in range(4): fx.ring(ov,X1-6-j*7,42,(17+q*.7)*.42,17+q*.7-j*2.4,A(EO,150*a*(1-j*.24)*max(0,1-q/9)),-90,90)
        if 4<=q<8: kilat(ov,128,42,[7,11,8,4][q-4],EM)
        if 5<=q<18: u=(q-5)/13; r=8+30*(1-(1-u)**2); lingkar(ov,126,42,r*.5,A(ET,235*(1-u)),2 if u<.3 else 1,None,200,2); lingkar(ov,122,42,r*.36,A(EO,200*(1-u)),1,None,200,2.2)
        for z,c in sp.at(t).items(): ov.setdefault(z,c)
    rakit_udara(S,T,lambda t:H[t%N],efek,lambda t:2.4*ease((t-TD)/3)*(1-ease((t-TD-6)/9)) if t>TD else -1.6*ease((t-6)/6) if t>6 else 0,saat=dict(dorong=TD+4))
def vision(S):
    from aksi_vision import sinar,KU,KE,KM,OR
    H=melayang(S); N=len(H); T=N+1; B0,B1=11,25; XE,YE=146,62; GX,GY=60,24
    sp=[fx.Sparks(20+i,6,XE,YE,2.8,180,80,[KM,KU,OR],(6,12),.14,B0+2+i*2,.94,1) for i in range(5)]
    def efek(t,un,ov,X,Y):
        x,y=GX+X,GY+Y
        if 2<=t<B0: k=(t-2)/(B0-2); fx.tarik(ov,t,x,y,4,int(5+12*k),2,20-6*k,KU,9); kilat(ov,x,y,1+int(4*k),KU); fx.ring(un,x,y,18*(1-k)+3,18*(1-k)+3,A(KE,170*k))
        if B0<=t<B1:
            k=min(1,(t-B0+1)/2,(B1-t)/4); u=min(1,(t-B0+1)/3); X1,Y1=x+(XE-x)*u,y+(YE-y)*u; sinar(ov,un,x+2,y+1,X1,Y1,1.9*k,t,1); kilat(ov,x+1,y,int(4+2*math.sin(t*1.7)),KU)
            if u>=1: kilat(ov,X1,Y1,int(6+2*math.sin(t*2.1)),KU); q=(t-B0)%5; lingkar(ov,X1,Y1,3+3*q,A(KM,220-40*q),1,None,200,1.3)
        if B0<=t<B0+6: q=t-B0; lingkar(un,x+3,y,4+4*q,A(KE,220-34*q),1)
        for s in sp:
            for z,c in s.at(t).items(): ov.setdefault(z,c)
    rakit_udara(S,T,lambda t:H[t%N],efek,lambda t:-2.2*ease((t-B0)/2)*(1-ease((t-B1+2)/8)) if t>B0 else 0,saat=dict(sinar=B0+2))
def udara(S): globals()[S.mod](S)
if __name__=='__main__':
    import sys
    for mod in sys.argv[1:] or ('war','falcon','strange','vision'):
        S=Aksi(mod); udara(S); lihat(S,'udara',list(range(0,len(S.seq['udara']['frames']),2)),k=2,cols=5,out='u_%s.png'%mod)
