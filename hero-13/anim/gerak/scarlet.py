from rig import *
NAME='scarlet-witch'; N=16; MS=60; G=71; CX=56.4
h=Hero(NAME,line='g')
FOOT=Foot(heel="""
OFFx
xx..""",flat="""
OF..
Cxxx""",up1="""
OF..
HOF.
..xx""",up2="""
OF.
HOF
.HF
.xx""",down="""
OF.
HOF
.HF
..x""")
near=Strip("""
nn|npn
nn|npn
mm|mmk
mm|mmk
mm|mmk
nn|pnn
nn|pn
nn|p
nn|p
nn|pn
pn|nn
pn|n
HF|F
HF|e
OF|F""",7)
FARC={'m':'k','k':'z','n':'g','p':'n','F':'H','O':'F','H':'e'}
legN=Leg(near,FOOT,7.7,7.7,G); legF=legN
armF=Arm(Strip("""
yy|sy
ys|sy
ss|sy
ys|sy
yy|y
kk|z
kk|z
kk|z
pp|n
pp|n""",5),[(30,("""
kz.
kkz
k.k""",1,0)),(999,("""
.kk.
kkzk
kk.z""",0,1))],5,5)
HAIRL=set('eifjgvKHB')
def hairtest(x,y):
    if x>48: return False
    lo={32:38,33:39,34:38,35:37,36:37,37:37,38:38,39:39,40:39,41:39,42:40,43:41,44:43}.get(y,99)
    return y>=32 and x>=lo
HAIR={k:c for k,c in h.region(hairtest).items() if c in HAIRL}
HR={28:(49,58),29:(48,59),30:(44,61),31:(43,62),32:(49,63),33:(49,63),34:(49,63),35:(49,63),36:(49,63),37:(49,63),38:(49,63),39:(49,63),40:(49,62),41:(49,61),42:(49,60),43:(49,59),44:(53,57)}
HEAD={k:c for k,c in h.rows(HR).items() if c in 'gjefikzmEMPKFGHyv'}
CAST=h.rows({39:(65,71),40:(65,71),41:(65,70),42:(65,70),43:(63,69),44:(59,70),45:(60,69),46:(61,64)})
CAST={k:c for k,c in CAST.items() if c in 'gjmkTvDzEfp'}
BODY={k:c for k,c in h.rows({44:(49,57),45:(49,59),46:(50,60),47:(50,61),48:(51,62),49:(51,61),50:(50,60),51:(49,61),52:(49,61)}).items() if c in 'jrsygDnpkm'}
SKIRT={k:c for k,c in h.rows({53:(52,60),54:(53,61),55:(52,62),56:(51,63),57:(55,60)}).items() if c in 'gnpj'}
SKF={k:('n' if c in 'gj' else c) for k,c in SKIRT.items() if not(c in 'gj')}
m=np.load(DATA+'m_scarlet-witch.npy'); BGc=np.array([69,76,92.])
taken=set(HAIR)|set(HEAD)|set(CAST)|set(BODY)|set(SKIRT); AUR={}
hh=h.region(lambda x,y:True); ink=set('gjefikzmEMPKFGHyvrsnpDTOxCIBN')
for y in range(m.shape[0]):
    for x in range(m.shape[1]):
        q=(x+16,y+16)
        if q in taken: continue
        c=hh.get(q)
        if c in ink and 46<=q[0]<=69 and q[1]>=28 and c not in 'v': continue
        d=m[y,x]-BGc; al=max(max(d/(255-BGc)),max(-d/BGc))
        if al<0.05: continue
        C=np.clip(d/al+BGc,0,255)
        if not (C[0]>C[1]+60 and C[0]>140 and C[2]>C[1]+15): continue     # hanya cahaya merah muda; bekas garis gelap dibuang
        AUR[q]=(int(C[0]),int(C[1]),int(C[2]),int(min(1,al)*255))
def aura(p,k=1.0):
    """pita hex merah muda berputar mengelilingi badan (pixel aura asli, terangnya yang mengalir)"""
    o={}
    for (x,y),c in AUR.items():
        th=math.atan2((y-46)*1.0,(x-55)*1.15); w=0.5+0.5*math.cos(2*th-2*math.pi*p*1-0.0)
        a=(0.10+0.90*w**1.6)*k; dy=rnd(0.9*math.sin(2*math.pi*p+x*0.22)); q=(x,y+dy)
        v=(c[0],c[1],c[2],int(c[3]*a))
        if q not in o or o[q][3]<v[3]: o[q]=v
    return o
g=Gait(N=N,a=6.7,lift=3.6,bob=1.0)
OXN,OXF=-0.4,0.4
def walkP(p):
    tw=cyc(p); bo=lambda q:-g.bobv(q); aF=2+24*cyc(p,.02)
    return dict(b=bo(p)+1,bh=bo(p-.06)+1,tw=tw,aF=(aF,aF+16+12*cyc(p,.11)),
        cx=0.9*cyc(p,.30),cy=1.2*bo(p-.12)+1,hx=1.1*cyc(2*p,.42),hv=bo(p-.16)-bo(p-.02),sk=1.3*cyc(p,.55),hip=0.5*cyc(p,.75),p=p,
        lN=legN.pose(g,p),lF=legF.pose(g,p+.5))
def hips(P): b,tw,s=rnd(P['b']),P['tw'],P['hip']; return (55.0+0.9*tw+s,56+b),(58.8-0.9*tw+s,56+b)
def draw(P):
    f=Frame(h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']; hipN,hipF=hips(P)
    # rambut belakang: makin ke ujung makin telat & melambung
    lift=rnd(-1.0*P['hv']); sw=lambda y:(P['hx']-1.1)*(max(0,y-32)/12)**1.25
    A,_,_=armF.draw((57.6+.6*tw,46.6+b),*P['aF']); f.part(A)
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k); f.part(recolor(L,FARC))
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k); f.part(L)
    s=P['sk']; f.part(shift(swayrows(SKF,lambda y:s*((y-52)/5)**1.2,'n'),0,b))
    f.put(shift(BODY,0,b)); seal(f,skip=lambda x,y,c:c in 'xD')
    H1=swayrows(HAIR,sw,'f'); low={k:c for k,c in H1.items() if k[1]>=38}; top={k:c for k,c in H1.items() if k[1]<38}
    f.put(shift(low,0,bh+lift))
    if lift>0: f.put(shift({k:c for k,c in low.items() if k[1]==38},0,bh))
    f.put(shift(top,0,bh)); f.put(shift(HEAD,0,bh))
    f.put(shift(CAST,rnd(P['cx']),rnd(P['cy'])))
    return f
def walk(): return [compose(aura(i/N),draw(walkP(i/N)).rgba()) for i in range(N)]
if __name__=='__main__':
    from view import *
    fr=walk(); sheet([fr[i] for i in (0,2,4,6,8,10,12,14)],k=9,cols=4,name='z.png',ground=74)
