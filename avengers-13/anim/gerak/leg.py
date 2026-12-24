from engine import *
class Foot:
    """Kumpulan gambar telapak per posisi. Tiap gambar: ASCII dgn '+' / huruf; titik jangkar = sendi pergelangan (kolom ax, baris ay)."""
    # off = geseran sendi terhadap posisi telapak datar supaya ujung kaki / tumit tetap menapak
    def __init__(s,heel,flat,up1,up2,down,ax=1,off=None):
        s.g={'heel':heel,'flat':flat,'up1':up1,'up2':up2,'down':down}; s.ax=ax
        s.off=off or {'heel':(0,0),'flat':(0,0),'up1':(0,-1),'up2':(1,-2)}
    def draw(s,kind,ank):
        g,ax,ay=s.g[kind] if isinstance(s.g[kind],tuple) else (s.g[kind],s.ax,0)
        return art(g,rnd(ank[0])-ax,rnd(ank[1])-ay)
class Leg:
    def __init__(s,strip,foot,l1,l2,ground):
        s.strip=strip;s.foot=foot;s.l1=l1;s.l2=l2;s.G=ground   # ground = baris sendi pergelangan saat telapak datar
    def pose(s,g,p):
        """-> (pergelangan relatif pinggul-x, y mutlak, jenis telapak)"""
        p=p%1; S=g.S; a=g.a
        def st(p):   # tumpuan
            x=a-2*a*p/S
            k='heel' if p<0.045 else 'flat' if p<0.40 else 'up1' if p<0.505 else 'up2'
            o=s.foot.off[k]; return x+o[0],s.G+o[1],k
        if p<S-1e-9: return st(p)
        q=(p-S)/(1-S); x0,y0,_=st(S-1e-6)
        x1,y1=a,s.G
        v=-2*a/S*(1-S)
        x=(2*q**3-3*q*q+1)*x0+(q**3-2*q*q+q)*(v*0.25)+(-2*q**3+3*q*q)*(x1)+(q**3-q*q)*(v*0.55)
        # tinggi: puncak di awal ayunan, turun landai, tumit mendarat
        yk=spline([(0,y0),(0.28,s.G-g.lift),(0.55,s.G-g.lift*0.80),(0.82,s.G-g.lift*0.36),(1.0,y1),(1.6,y1),(1.9,y0)],0) if False else None
        lift0=s.G-y0
        pts=[(0,lift0),(0.30,g.lift),(0.55,g.lift*0.86),(0.80,g.lift*0.42),(1.0,0)]
        for (qa,ya),(qb,yb) in zip(pts,pts[1:]):
            if qa<=q<=qb:
                u=(q-qa)/(qb-qa); u=u*u*(3-2*u); y=ya+(yb-ya)*u; break
        k='down' if q<0.42 else 'up1' if q<0.62 else 'flat' if q<0.80 else 'heel'
        return x,s.G-y,k
    def draw(s,g,p,hip,cx,front=True):
        ax,ay,k=s.pose(g,p); ank=(cx+ax,ay)
        knee,ank2=ik(hip,ank,s.l1,s.l2)
        leg=draw_strip(s.strip,hip,knee,ank2)
        foot=s.foot.draw(k,ank2)
        return merge(leg,foot),(knee,ank2,k)
