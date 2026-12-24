"""Mesin gambar frame pixel art. Semua warna berasal dari palet hero; tidak ada rotasi bitmap / anti-alias."""
import math, sys
import numpy as np
from PIL import Image
from pal import D as DATA, load, palette
W,H=120,92
def rnd(v): return int(math.floor(v+0.5))

class Hero:
    def __init__(s,name,line='a'):
        s.name=name; s.a=load(name); s.P={l:c for l,c,_ in palette(name)}; s.line=line
        s.inv={c:l for l,c in s.P.items()}
    def region(s,test,dx=0,dy=0):
        """Salin pixel asli yang memenuhi test(x,y) -> {(x,y):huruf}"""
        ys,xs=np.where(s.a[...,3]>0); o={}
        for x,y in zip(xs,ys):
            x=int(x);y=int(y)
            if test(x,y): o[(x+dx,y+dy)]=s.inv[tuple(int(v) for v in s.a[y,x,:3])]
        return o
    def rows(s,spec):
        """spec: baris 'y x0 x1' -> potongan persis dari sprite asli"""
        o={}
        for y,(x0,x1) in spec.items():
            for x in range(x0,x1+1):
                if s.a[y,x,3]: o[(x,y)]=s.inv[tuple(int(v) for v in s.a[y,x,:3])]
        return o

def art(txt,x0=0,y0=0,skip='. '):
    """Gambar tangan ASCII -> {(x,y):huruf}"""
    o={}
    for j,l in enumerate(txt.strip('\n').split('\n')):
        for i,c in enumerate(l):
            if c not in skip: o[(x0+i,y0+j)]=c
    return o
def shift(p,dx,dy): return {(x+dx,y+dy):c for (x,y),c in p.items()}
def recolor(p,m): return {k:m.get(c,c) for k,c in p.items()}
def merge(*ps):
    o={}
    for p in ps: o.update(p)
    return o
def outline(fill,col,diag=False):
    o={}; nb=[(1,0),(-1,0),(0,1),(0,-1)]+([(1,1),(1,-1),(-1,1),(-1,-1)] if diag else [])
    for (x,y) in fill:
        for dx,dy in nb:
            q=(x+dx,y+dy)
            if q not in fill: o[q]=col
    return o
def tidy(fill,keep=()):
    """Buang taji 1px (pixel yang cuma punya satu tetangga) & tutup lubang 1px, seperti merapikan garis dengan tangan."""
    f=dict(fill)
    for (x,y) in list(f):
        n=sum(((x+dx,y+dy) in f) for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)))
        if n==0 and (x,y) not in keep: del f[(x,y)]
    xs=[x for x,_ in f]; ys=[y for _,y in f]
    if xs:
        for y in range(min(ys),max(ys)+1):
            for x in range(min(xs),max(xs)+1):
                if (x,y) in f: continue
                l,r,u,d=((x-1,y) in f,(x+1,y) in f,(x,y-1) in f,(x,y+1) in f)
                if l and r and u and d: f[(x,y)]=f[(x-1,y)]
    return f

class Frame:
    def __init__(s,hero): s.h=hero; s.px={}; s.own={}; s.n=0
    def put(s,p,clip=None):
        s.n+=1
        for k,c in p.items():
            if c=='~': s.px.pop(k,None); continue
            if clip is None or clip(*k): s.px[k]=c; s.own[k]=s.n
        return s
    def part(s,fill,line=None,noline=None,diag=False,under=None):
        """Gambar bagian lengkap dengan garis tepinya. noline(x,y) True = garis tepi tidak digambar di situ (sambungan)."""
        line=line or s.h.line; s.n+=1
        for k,c in outline(fill,line,diag).items():
            if noline and noline(*k): continue
            if under and k in under: continue
            s.px[k]=c; s.own[k]=s.n
        s.px.update(fill)
        for k in fill: s.own[k]=s.n
        return s
    def rgba(s,extra=None):
        o=np.zeros((H,W,4),np.uint8)
        for (x,y),c in s.px.items():
            if 0<=x<W and 0<=y<H: o[y,x]=(*(s.h.P[c] if isinstance(c,str) else c[:3]),255 if isinstance(c,str) or len(c)<4 else c[3])
        return o

# ---------------------------------------------------------------- garis tubuh (strip) mengikuti tulang
def seglen(a,b): return math.hypot(b[0]-a[0],b[1]-a[1])
class Strip:
    """Baris-baris isi (tanpa garis tepi) dari bahu/pinggul ke ujung. '|' menandai posisi sumbu tulang sebelum kolom itu.
       Contoh 'gb|ccc' = 2 pixel di kiri sumbu, 3 di kanan."""
    def __init__(s,txt,split):
        s.rows=[]
        for l in txt.strip('\n').split('\n'):
            l=l.strip(); i=l.index('|'); r=l.replace('|','')
            s.rows.append([(k-i,c) for k,c in enumerate(r) if c!='.'])
        s.split=split   # jumlah baris segmen pertama (paha / lengan atas)
        s.n=len(s.rows)
def draw_strip(strip,j0,j1,j2,front=1,horiz=1.15):
    """Gambar strip sepanjang j0->j1->j2. Segmen curam digambar per baris (pixel baris tetap utuh, hanya bergeser);
       segmen landai (> ~49 derajat) digambar per kolom dengan sisi depan tetap di sisi depan."""
    out={}
    segs=[(j0,j1,0,strip.split),(j1,j2,strip.split,strip.n)]
    for a,b,r0,r1 in segs:
        n=r1-r0; dx,dy=b[0]-a[0],b[1]-a[1]
        if n<=0: continue
        if abs(dx)<=abs(dy)*horiz or abs(dy)>=n-0.6:
            y0,y1=a[1],b[1]; sgn=1 if y1>=y0 else -1
            ya,yb=rnd(min(y0,y1)),rnd(max(y0,y1))
            for y in range(ya,max(yb,ya+1)):
                t=((y+0.5)-y0)/(y1-y0) if abs(y1-y0)>1e-6 else 0
                t=min(max(t,0),0.999); row=strip.rows[r0+int(t*n)]
                cx=a[0]+dx*t
                for o,c in row: out[(rnd(cx+o),y)]=c
        else:
            x0,x1=a[0],b[0]; xa,xb=rnd(min(x0,x1)),rnd(max(x0,x1)); d=1 if dx>0 else -1
            for x in range(xa,max(xb,xa+1)):
                t=((x+0.5)-x0)/(x1-x0); t=min(max(t,0),0.999); row=strip.rows[r0+int(t*n)]
                cy=a[1]+dy*t
                for o,c in row:
                    # arah maju (dx>0): sisi depan (kanan) menjadi sisi atas; arah mundur: sisi depan menjadi sisi bawah
                    oy=(-o-1) if d>0 else o
                    out[(x,rnd(cy+oy))]=c
    return out
def ik(hip,ank,l1,l2,bend=1):
    """IK dua tulang; lutut selalu menekuk ke arah bend (+1 = kanan/depan)."""
    dx,dy=ank[0]-hip[0],ank[1]-hip[1]; d=math.hypot(dx,dy); m=(l1+l2)*0.999
    if d>m: 
        k=m/d; dx*=k; dy*=k; d=m
    d=max(d,abs(l1-l2)+0.3)
    ca=(l1*l1+d*d-l2*l2)/(2*l1*d); ca=max(-1,min(1,ca)); sa=math.sqrt(1-ca*ca)
    ux,uy=dx/d,dy/d
    px,py=uy,-ux
    if px*bend<0: px,py=-px,-py
    return (hip[0]+l1*(ux*ca+px*sa),hip[1]+l1*(uy*ca+py*sa)),(hip[0]+dx,hip[1]+dy)

# ---------------------------------------------------------------- kurva langkah
def spline(keys,p):
    """Interpolasi periodik Catmull-Rom (waktu tidak seragam) untuk (p,nilai...)."""
    p=p%1.0; n=len(keys)
    for i in range(n):
        p0=keys[i][0]; p1=keys[(i+1)%n][0]+(1 if i==n-1 else 0)
        q=p if p>=keys[0][0] else p+1
        if p0<=q<p1 or (i==n-1): break
    k_=lambda j:(keys[j%n][0]+(j//n),keys[j%n][1:])
    (ta,va),(tb,vb),(tc,vc),(td,vd)=k_(i-1),k_(i),k_(i+1),k_(i+2)
    h=tc-tb; u=(q-tb)/h; out=[]
    for a,b,c,d in zip(va,vb,vc,vd):
        m0=(c-a)/(tc-ta)*h; m1=(d-b)/(td-tb)*h
        # batasi supaya tidak melewati puncak (monoton)
        s0=(c-b)
        if s0==0: m0=m1=0
        else:
            if m0/s0<0: m0=0
            if m1/s0<0: m1=0
            m0=math.copysign(min(abs(m0),3*abs(s0)),m0); m1=math.copysign(min(abs(m1),3*abs(s0)),m1)
        u2,u3=u*u,u*u*u
        out.append((2*u3-3*u2+1)*b+(u3-2*u2+u)*m0+(-2*u3+3*u2)*c+(u3-u2)*m1)
    return out if len(out)>1 else out[0]

class Gait:
    """Siklus jalan: kontak -> turun -> lewat -> naik. Kaki tumpuan bergerak mundur dengan kecepatan tetap (tidak meluncur)."""
    def __init__(s,N=16,a=5.0,lift=4.0,bob=1.0,stance=0.60,bob_phase=0.07,toeoff=55,heel=18):
        s.N=N;s.a=a;s.lift=lift;s.bob=bob;s.S=stance;s.bp=bob_phase;s.to=toeoff;s.he=heel
        s.v=2*a/(stance*N)          # px per frame
        s.dist=s.v*N                # jarak tempuh per siklus
    def foot(s,p):
        """-> (x telapak datar relatif titik tengah pinggul, tinggi pergelangan, sudut kaki; + = ujung kaki naik)"""
        p=p%1; S=s.S; a=s.a
        if p<S:
            x=a-2*a*p/S
            pitch=spline([(0,s.he),(0.06,0.0),(0.36,0.0),(0.48,-s.to*.42),(S,-s.to),(0.99,s.he)],p) if True else 0
            if 0.055<p<0.36: pitch=0.0
            return x,0.0,pitch
        q=(p-S)/(1-S)
        # ayunan: posisi mulus dgn kecepatan awal/akhir menyambung ke tumpuan
        v0=-2*a/S*(1-S)
        x0,x1=-a,a; h=q
        x=(2*h**3-3*h*h+1)*x0+(h**3-2*h*h+h)*v0*0.6+(-2*h**3+3*h*h)*x1+(h**3-h*h)*v0*0.9
        y=s.lift*(math.sin(math.pi*min(1,q**0.72)))**1.0
        pitch=-s.to+( s.to+s.he)*(3*h*h-2*h**3)
        if q<0.25: pitch=-s.to-6*math.sin(math.pi*q/0.25)
        return x,y,pitch
    def bobv(s,p): return -s.bob*math.cos(4*math.pi*(p-s.bp))   # - = turun, + = naik
