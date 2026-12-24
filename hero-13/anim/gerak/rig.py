"""Rig umum: pose -> gambar. Semua bagian tubuh digambar ulang per frame dengan palet hero; kepala/badan = pixel asli."""
from engine import *
from arm import Arm
from leg import Foot, Leg

def shear(part,ytop,ybot,dx):
    """condongkan badan: tiap baris digeser bulat, atas paling jauh"""
    if abs(dx)<0.5: return dict(part)
    o={}
    for (x,y),c in part.items():
        k=min(1.4,max(0,(ybot-y)/(ybot-ytop))); o[(x+rnd(dx*k),y)]=c
    return o
def bbox_(p): xs=[x for x,_ in p]; ys=[y for _,y in p]; return min(xs),min(ys),max(xs),max(ys)
def seal(f,skip=None,line=None):
    """tutup garis tepi yang bolong setelah semua bagian ditumpuk"""
    line=line or f.h.line; add={}
    for (x,y),c in f.px.items():
        if c==line or not isinstance(c,str): continue
        if skip and skip(x,y,c): continue
        for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
            q=(x+dx,y+dy)
            if q not in f.px: add[q]=line
    f.px.update(add); return f
def despeck(f,minsize=4):
    """buang pulau pixel kecil yang lepas"""
    left=set(f.px); 
    while left:
        st=[next(iter(left))]; comp=set(st); left.discard(st[0])
        while st:
            x,y=st.pop()
            for dx in (-1,0,1):
                for dy in (-1,0,1):
                    q=(x+dx,y+dy)
                    if q in left: left.discard(q); comp.add(q); st.append(q)
        if len(comp)<minsize:
            for q in comp: f.px.pop(q,None)
    return f
def specks(f,layer,minsize=6):
    """sisa kain yang cuma mengintip beberapa pixel di sela kaki/lengan -> jadi bayangan (garis tepi)"""
    L=f.h.line; vis={k for k,n in f.own.items() if n==layer and f.px.get(k)!=L and k in f.px}; left=set(vis)
    while left:
        st=[next(iter(left))]; comp=set(st); left.discard(st[0])
        while st:
            x,y=st.pop()
            for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
                q=(x+dx,y+dy)
                if q in left: left.discard(q); comp.add(q); st.append(q)
        if len(comp)<minsize:
            for q in comp: f.px[q]=L
    return f
def biggest(part):
    left=set(part); best=set()
    while left:
        st=[next(iter(left))]; comp=set(st); left.discard(st[0])
        while st:
            x,y=st.pop()
            for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
                q=(x+dx,y+dy)
                if q in left: left.discard(q); comp.add(q); st.append(q)
        if len(comp)>len(best): best=comp
    return {k:part[k] for k in best}
def leg_at(L,hip,ank,kind,bend=1):
    knee,ank2=ik(hip,ank,L.l1,L.l2,bend)
    if knee[1]>L.G-0.8: knee=(knee[0],L.G-0.8)       # lutut tidak boleh menembus lantai
    return merge(draw_strip(L.strip,hip,knee,ank2),L.foot.draw(kind,ank2)),(knee,ank2)
def cyc(p,ph=0): return math.cos(2*math.pi*(p-ph))
def lerp(a,b,u): return a+(b-a)*u
def ease(u): u=max(0,min(1,u)); return u*u*(3-2*u)
def eio(u,k=2): u=max(0,min(1,u)); return 0.5*(2*u)**k if u<.5 else 1-0.5*(2*(1-u))**k
def mixpose(a,b,u):
    o={}
    for k in b:
        va,vb=a.get(k,b[k]),b[k]
        if isinstance(vb,(int,float)): o[k]=lerp(va,vb,u)
        elif isinstance(vb,tuple) and vb and all(isinstance(q,(int,float)) for q in vb): o[k]=tuple(lerp(p,q,u) for p,q in zip(va,vb))
        elif isinstance(vb,tuple): # (x,y,kind)
            o[k]=tuple(lerp(p,q,u) if isinstance(q,(int,float)) else (p if u<0.5 else q) for p,q in zip(va,vb))
        else: o[k]=va if u<0.5 else vb
    return o
def track(keys,t):
    """keys: [(t,pose,ease)] -> pose pada waktu t"""
    if t<=keys[0][0]: return dict(keys[0][1])
    for (t0,a,_),(t1,b,e) in zip(keys,keys[1:]):
        if t<=t1: return mixpose(a,b,(e or ease)((t-t0)/(t1-t0)))
    return dict(keys[-1][1])

def firststep(st,walkP,u,G=71,lift=3.2):
    """berdiri -> kontak pertama siklus jalan. Kaki jauh tetap menancap di tanah (badan yang maju), kaki dekat melangkah."""
    W0=walkP(0); P=mixpose(st,W0,ease(u))
    P['lN']=(lerp(st['lN'][0],W0['lN'][0],ease(u)),G-lift*math.sin(math.pi*u),'down' if .12<u<.45 else 'up1' if u<.62 else 'flat' if u<.95 else W0['lN'][2])
    P['lF']=(lerp(st['lF'][0],W0['lF'][0],u),lerp(G,W0['lF'][1],max(0,(u-.6)/.4)),'flat' if u<.7 else W0['lF'][2]); return P
FS=6    # jumlah frame langkah pertama
# ------------------------------------------------------------ fisika: tali Verlet (jubah, rambut, tali)
def simulate(anchor,n,seg,steps,sub=6,grav=0.10,drag=0.06,wind=lambda t,i:(0,0),dirs=None,stiff=0.0,rest=None,warm=0,dt=1.0,floor=None):
    """anchor(t)->[(x,y),...] titik ikat (1 atau 2 titik awal). Kembalikan posisi node per frame.
       stiff: tarikan ke bentuk istirahat rest(i,t) (untuk rambut yang punya bentuk)."""
    a0=anchor(-warm); P=[list(a0[min(i,len(a0)-1)]) for i in range(n)]
    for i in range(len(a0),n):
        d=dirs or (0,1); P[i]=[P[i-1][0]+d[0]*seg,P[i-1][1]+d[1]*seg]
    Q=[p[:] for p in P]; out=[]; h=dt/sub
    for k in range(-warm*sub,steps*sub):
        t=k/sub; A=anchor(t); m=len(A)
        for i in range(n):
            if i<m: Q[i]=P[i][:]; P[i]=list(A[i]); continue
            vx,vy=P[i][0]-Q[i][0],P[i][1]-Q[i][1]
            wx,wy=wind(t,i)
            # hambatan udara relatif terhadap angin
            f=(1-drag/sub*2.2)
            nx=P[i][0]+vx*f+(wx*drag)*h*h; ny=P[i][1]+vy*f+(grav+wy*drag)*h*h
            if rest and stiff:
                rx,ry=rest(i,t); nx+=(rx-nx)*stiff/sub; ny+=(ry-ny)*stiff/sub
            Q[i]=P[i][:]; P[i]=[nx,ny]
        for _ in range(8):
            for i in range(1,n):
                dx,dy=P[i][0]-P[i-1][0],P[i][1]-P[i-1][1]; d=math.hypot(dx,dy) or 1e-6; e=(d-seg)/d
                if i<m: continue
                if i-1<m: P[i][0]-=dx*e; P[i][1]-=dy*e
                else: P[i][0]-=dx*e*.5; P[i][1]-=dy*e*.5; P[i-1][0]+=dx*e*.5; P[i-1][1]+=dy*e*.5
            if floor is not None:
                for i in range(m,n):
                    if P[i][1]>floor: P[i][1]=floor
        if k>=0 and k%sub==0: out.append([tuple(p) for p in P])
    return out
def curve(nodes,v):
    """titik di sepanjang tali (Catmull-Rom), v 0..1"""
    n=len(nodes)-1; s=min(max(v,0),1)*n; i=min(int(s),n-1); u=s-i
    g=lambda j:nodes[min(max(j,0),n)]
    a,b,c,d=g(i-1),g(i),g(i+1),g(i+2)
    f=lambda k:0.5*((2*b[k])+(-a[k]+c[k])*u+(2*a[k]-5*b[k]+4*c[k]-d[k])*u*u+(-a[k]+3*b[k]-3*c[k]+d[k])*u**3)
    return f(0),f(1)
def cloth(strands,shade,nu=60,nv=90):
    """isi kain di antara beberapa tali. shade(u,v,x,y)->huruf"""
    o={}; m=len(strands)-1; pr={}
    gap=max(math.hypot(a[0]-b[0],a[1]-b[1]) for p,q in zip(strands,strands[1:]) for a,b in zip(p,q)); nu=max(nu,int(m*gap*1.7)+1)
    for iv in range(nv+1):
        v=iv/nv; pts=[curve(s,v) for s in strands]
        for iu in range(nu+1):
            s=iu/nu*m; i=min(int(s),m-1); u=s-i
            x=pts[i][0]*(1-u)+pts[i+1][0]*u; y=pts[i][1]*(1-u)+pts[i+1][1]*u
            k=(rnd(x),rnd(y)); d=abs(x-k[0])+abs(y-k[1])
            if k not in pr or d<pr[k]: 
                c=shade(iu/nu,v,k[0],k[1])
                if c: pr[k]=d; o[k]=c
    return o
def hairsway(part,root,off,y0,y1,pw=1.4):
    """rambut: baris makin jauh dari akar makin bergeser. off(d)->px, d 0..1"""
    o={}
    for (x,y),c in part.items():
        d=min(1,max(0,(y-y0)/(y1-y0))); o[(x+rnd(off(d)*d**pw),y)]=c
    return o

def rod(p0,ang,length,pat,start=0.0):
    """batang 1px (tongkat/gagang) dari p0 ke arah ang (derajat dari vertikal, + = kanan)."""
    a=math.radians(ang); dx,dy=math.sin(a),math.cos(a); m=max(abs(dx),abs(dy)); n=max(1,int(round(length*m))); o={}
    for i in range(n+1):
        t=start+i/m; o[(rnd(p0[0]+dx*t),rnd(p0[1]+dy*t))]=pat[i%len(pat)]
    return o
def swayrows(part,k,fill,side='r'):
    """geser tiap baris k(y) px; celah di sisi akar (side) diisi warna rambut supaya tidak bolong"""
    o={}; rows={}
    for (x,y),c in part.items(): rows.setdefault(y,{})[x]=c
    for y,r in rows.items():
        d=rnd(k(y)); xs=sorted(r)
        if d<0 and side=='r':
            for q in range(xs[-1]+d+1,xs[-1]+1): o[(q,y)]=fill
        if d>0 and side=='l':
            for q in range(xs[0],xs[0]+d): o[(q,y)]=fill
        for x,c in r.items(): o[(x+d,y)]=c
    return o

def tilt(part,cx,k,span):
    """miringkan benda panjang: tiap kolom digeser vertikal, ujung paling jauh k px"""
    return {(x,y+rnd(k*(x-cx)/span)):c for (x,y),c in part.items()}
def flap(part,x0,dirn,span,off):
    """kain datar: kolom makin jauh dari pangkal x0 makin berkibar; off(d)->px, d 0..1"""
    o={}
    for (x,y),c in part.items():
        d=max(0,min(1,(x-x0)*dirn/span)); o[(x,y+rnd(off(d)))]=c
    return o
def dilate_line(part,line='a'): return merge(outline(part,line),part)

def slab(p0,ang,t0,t1,colA,colB=None,side=1):
    """bilah 2px: garis inti colA(t) + garis tepi terang colB(t) di sisi 'side'. -> (inti,tepi)"""
    a=math.radians(ang); dx,dy=math.sin(a),math.cos(a); m=max(abs(dx),abs(dy)); n=int(round((t1-t0)*m)); A={};B={}
    ox,oy=((side,0) if abs(dy)>=abs(dx) else (0,-side))
    for i in range(n+1):
        t=t0+i/m; x,y=rnd(p0[0]+dx*t),rnd(p0[1]+dy*t); A[(x,y)]=colA(t)
        if colB and colB(t): B[(x+ox,y+oy)]=colB(t)
    return A,B
class Wisps:
    """garis petir/aura asli dari sheet: tiap garis mengalir di jalurnya sendiri (bentuk tidak diubah)"""
    def __init__(s,px,minlen=3):
        left=set(px); s.paths=[]; s.px=px
        while left:
            st=[next(iter(left))]; comp=set(st); left.discard(st[0])
            while st:
                x,y=st.pop()
                for dx in (-1,0,1):
                    for dy in (-1,0,1):
                        q=(x+dx,y+dy)
                        if q in left: left.discard(q); comp.add(q); st.append(q)
            if len(comp)<minlen: continue
            nb=lambda q:sum((q[0]+dx,q[1]+dy) in comp for dx in(-1,0,1) for dy in(-1,0,1) if dx or dy)
            cur=min(comp,key=lambda q:(nb(q),q)); path=[cur]; rest=set(comp)-{cur}
            while rest:
                q=min(rest,key=lambda r:(r[0]-cur[0])**2+(r[1]-cur[1])**2); rest.discard(q); path.append(q); cur=q
            s.paths.append(path)
        s.paths.sort(key=lambda p:p[0])
    def at(s,p,win=0.62,cycles=1,fade=0.18):
        """p 0..1: jendela terang bergerak sepanjang jalur, dgn ekor memudar"""
        o={}
        for i,path in enumerate(s.paths):
            n=len(path); head=((p*cycles+i*0.381966)%1.0)*(1+win)
            for j,q in enumerate(path):
                d=head-(j+.5)/n
                if 0<=d<=win:
                    a=min(1,d/0.05+.35,(win-d)/fade); c=s.px[q]; o[q]=(c[0],c[1],c[2],int(c[3]*max(0,a)))
        # titik redup hanya boleh ada di samping garis yang sedang menyala
        lit={q for q,c in o.items() if c[3]>140}
        return {q:c for q,c in o.items() if q in lit or any((q[0]+dx,q[1]+dy) in lit for dx in(-1,0,1) for dy in(-1,0,1))}
def compose(under,body,over=None):
    """gabungkan lapisan cahaya (rgba float) di bawah/atas badan"""
    out=np.zeros((H,W,4),np.uint8)
    def blend(px):
        for (x,y),c in px.items():
            if 0<=x<W and 0<=y<H and c[3]>0:
                a=c[3]/255; b=out[y,x].astype(float); ba=b[3]/255; oa=a+ba*(1-a)
                rgb=(np.array(c[:3])*a+b[:3]*ba*(1-a))/oa; out[y,x]=(*np.round(rgb).astype(int),int(round(oa*255)))
    blend(under or {}); m=body[...,3]>0; out[m]=body[m]; blend(over or {}); return out
