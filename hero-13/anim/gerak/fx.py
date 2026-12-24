"""Cahaya, percikan, gelombang, asap: titik-titik tegas {(x,y):(r,g,b,a)}; warnanya diberi dari palet hero."""
from engine import rnd
import math,random
def A(c,a=255): return (c[0],c[1],c[2],int(max(0,min(255,a))))
def line(o,x0,y0,x1,y1,c,w=1):
    n=int(max(abs(x1-x0),abs(y1-y0))*1.0)+1
    for i in range(n+1):
        u=i/n; x,y=rnd(x0+(x1-x0)*u),rnd(y0+(y1-y0)*u)
        for k in range(w): o[(x,y+k) if abs(x1-x0)>=abs(y1-y0) else (x+k,y)]=c
    return o
def ring(o,cx,cy,rx,ry,c,a0=0,a1=360,gap=None,w=1):
    n=int(2*math.pi*max(rx,ry)*1.3)+8
    for i in range(n):
        th=math.radians(a0+(a1-a0)*i/n)
        if gap and gap(math.degrees(th)%360): continue
        for k in range(w): o[(rnd(cx+(rx-k)*math.cos(th)),rnd(cy+(ry-k*ry/max(rx,1))*math.sin(th)))]=c
    return o
def disc(o,cx,cy,r,c,ry=None):
    ry=ry or r
    for x in range(int(cx-r)-1,int(cx+r)+2):
        for y in range(int(cy-ry)-1,int(cy+ry)+2):
            if ((x-cx)/max(r,.1))**2+((y-cy)/max(ry,.1))**2<=1.0: o[(x,y)]=c
    return o
def orb(o,cx,cy,r,cols):
    """bola cahaya bertingkat: cols dari luar ke inti [(warna,bagian jari-jari)]"""
    for c,k in cols: disc(o,cx,cy,r*k,c)
    return o
def bolt(x0,y0,x1,y1,seed,amp=3.2,n=None):
    """petir berliku; -> daftar titik"""
    R=random.Random(seed); L=math.hypot(x1-x0,y1-y0); n=n or max(3,int(L/5)); nx,ny=-(y1-y0)/max(L,1),(x1-x0)/max(L,1); P=[(x0,y0)]
    for i in range(1,n):
        u=i/n; k=(R.random()*2-1)*amp*math.sin(math.pi*u)**.5; P.append((x0+(x1-x0)*u+nx*k,y0+(y1-y0)*u+ny*k))
    return P+[(x1,y1)]
def drawbolt(o,P,core,glow=None,w=1):
    if glow:
        for a,b in zip(P,P[1:]):
            q={}; line(q,a[0],a[1],b[0],b[1],glow)
            for (x,y) in q:
                for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)): o.setdefault((x+dx,y+dy),glow)
    for a,b in zip(P,P[1:]): line(o,a[0],a[1],b[0],b[1],core,w)
    return o
class Sparks:
    """percikan balistik: lahir pada waktu t0, terbang dgn gravitasi, redup"""
    def __init__(s,seed,n,x,y,v,ang,spread,cols,life=(8,16),g=.12,t0=0,drag=.97,size=1,floor=None):
        R=random.Random(seed); s.p=[]; s.floor=floor; s.g=g; s.drag=drag
        for i in range(n):
            a=math.radians(ang+(R.random()*2-1)*spread); k=v*(.45+.75*R.random()); s.p.append((t0+R.random()*1.5,x+R.random()*2-1,y+R.random()*2-1,math.cos(a)*k,math.sin(a)*k,R.uniform(*life),cols[i%len(cols)],size if R.random()<.5 else 1))
    def at(s,t):
        o={}
        for t0,x,y,vx,vy,L,c,sz in s.p:
            q=t-t0
            if q<0 or q>L: continue
            d=s.drag; k=(1-d**q)/(1-d) if d<1 else q; X=x+vx*k; Y=y+vy*k+s.g*q*q/2
            if s.floor is not None and Y>s.floor: Y=s.floor
            a=255 if q<L*.6 else 255*(1-(q-L*.6)/(L*.4)); 
            for i in range(sz):
                for j in range(sz): o[(rnd(X)+i,rnd(Y)+j)]=A(c,a)
            if abs(vx)*d**q>1.6: o.setdefault((rnd(X-vx*d**q*.6),rnd(Y-vy*d**q*.6)),A(c,a*.55))
        return o
class Puffs:
    """debu/asap: gumpalan melebar, naik pelan, menipis"""
    def __init__(s,items,cols): s.i=items; s.c=cols       # (t0,x,y,vx,vy,r,umur)
    def at(s,t,floor=73):
        o={}
        for t0,x,y,vx,vy,r0,L in s.i:
            q=t-t0
            if q<0 or q>L: continue
            u=q/L; cx=x+vx*(1-math.exp(-.22*q))/.22; cy=y-vy*(1-math.exp(-.2*q))/.2; r=r0*(.7+.8*u**.6)*(1-.35*u); al=235*(1-u)**1.0
            for X in range(int(cx-r)-1,int(cx+r)+2):
                for Y in range(int(cy-r)-1,int(cy+r)+2):
                    d=math.hypot(X-cx,(Y-cy)*1.12)
                    if d<=r and (floor is None or Y<=floor) and ((X+Y)%2==0 or d<r*(.80-.55*u)):
                        c=s.c[0] if (Y-cy)<-.2*r else s.c[1] if (Y-cy)<.45*r else s.c[2]; o[(X,Y)]=A(c,al)
        return o
def shock(o,cx,cy,r,c,a,flat=.26,gap=0,seed=0):
    """gelombang di lantai: elips pipih"""
    R=random.Random(seed); cut=[R.random()*360 for _ in range(gap)]
    return ring(o,cx,cy,r,max(1,r*flat),A(c,a),gap=(lambda d:any(abs((d-k+180)%360-180)<9 for k in cut)) if gap else None)
def slash(o,cx,cy,r,a0,a1,cols,w=3,ry=None):
    """bekas ayunan: busur yang menipis ke ekor. a dalam derajat (0=kanan, 90=bawah)"""
    ry=ry or r; n=int(abs(math.radians(a1-a0))*r*1.6)+2
    for i in range(n+1):
        u=i/n; th=math.radians(a0+(a1-a0)*u); k=max(1,int(round(w*u**.8)))
        for j in range(k):
            c=cols[min(len(cols)-1,int(j*len(cols)/max(1,k)))]; q=(rnd(cx+(r-j)*math.cos(th)),rnd(cy+(ry-j)*math.sin(th))); o[q]=A(c,255*min(1,.25+u*1.1))
    return o
def beam(o,x0,y0,x1,w,core,mid,edge,t=0,tip=True):
    """sinar mendatar: inti, tengah, tepi; panjangnya berdenyut halus"""
    d=1 if x1>x0 else -1; n=abs(int(x1-x0))
    for i in range(n+1):
        x=rnd(x0+d*i); k=w*(1 if i>2 else (.5+.25*i)); 
        if tip and n-i<w: k=w*math.sqrt(max(0,1-((w-(n-i))/w)**2))
        k+=.35*math.sin(i*.55-t*1.6)
        for j in range(-int(k+1),int(k+2)):
            r=abs(j)/max(k,.4)
            if r<=1: o[(x,rnd(y0)+j)]=core if r<.42 else mid if r<.78 else edge
    return o

def jet(o,x,y,L,t,cols,w0=2.2,ang=0,floor=None):
    """semburan: inti putih, badan terang, lidah berkedip; ang 0 = ke bawah"""
    a=math.radians(ang); d=(math.sin(a),math.cos(a)); n=(d[1],-d[0]); s=0.0
    while s<=L:
        u=s/max(L,1); w=w0*(1-u)**.65*(1+.18*math.sin(2.1*t+.9*s)); m=.6*math.sin(1.7*t+.7*s)*u; q=-w-.4
        while q<=w+.4:
            X,Y=rnd(x+d[0]*s+n[0]*(q+m)),rnd(y+d[1]*s+n[1]*(q+m)); r=abs(q)/max(w,.01)
            if floor is None or Y<=floor:
                c=cols[0] if r<.45 and u<.6 else cols[1] if r<.95 and u<.86 else cols[2]
                if (X,Y) not in o or c==cols[0]: o[(X,Y)]=c
            q+=.5
        s+=.5
    return o
def tarik(o,t,cx,cy,seed,n,r0,r1,col,L=12):
    """percik yang tersedot ke satu titik"""
    R=random.Random(seed)
    for i in range(n):
        a=R.random()*2*math.pi; ph=R.random()*L; q=((t+ph)%L)/L; r=r0+(r1-r0)*(1-q*q); X,Y=cx+math.cos(a)*r,cy+math.sin(a)*r*.9
        o[(rnd(X),rnd(Y))]=A(col,90+165*q); r2=r+2.2*q+.6; o.setdefault((rnd(cx+math.cos(a)*r2),rnd(cy+math.sin(a)*r2*.9)),A(col,40+90*q))
    return o
