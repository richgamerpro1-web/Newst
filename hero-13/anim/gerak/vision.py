from cape import *
NAME='vision'; N=16; MS=64; G=71; CX=54.2
h=Hero(NAME)
FOOT=Foot(heel="""
egge
je...""",flat="""
eg..
egge""",up1="""
eg..
egg.
..ge""",up2="""
eg.
egg
.eg
.jg""",down="""
eg.
jgg
.eg
..g""")
near=Strip("""
dd|dfd
dd|ddf
df|ddi
fd|ddi
fd|dfi
fd|dii
fd|dfi
ii|fi
ff|di
ff|fi
fi|fi
jj|e
ee|g
ee|g
je|g""",7)
FARC={'d':'f','f':'i','e':'j','g':'e'}
legN=Leg(near,FOOT,7.7,7.7,G); legF=legN
HN=[(-40,("""
.gg.
gegg
egje
.gg.""",1,1)),(30,("""
gge.
geeg
egej
.gj.""",1,0)),(999,("""
.gge
gegg
egej
.jg.""",0,1))]
armN=Arm(Strip("""
.d|d
dd|fd
dd|fi
dd|fi
fd|fi
ff|i
fd|f
fd|i
kl|k
ge|j
ge|j""",6),HN,5.6,5.0)
armF=armN
FARM={'d':'f','f':'i','g':'e','e':'j','k':'l'}
HR={y:(48,62) for y in range(26,41)}
HEAD=h.rows(HR)
TR={40:(50,59),41:(46,61),42:(46,61),43:(47,61),44:(46,62),45:(46,62),46:(47,60),47:(47,59),48:(49,59),49:(50,58),50:(51,58),51:(51,58),52:(51,59),53:(51,59),54:(50,60),55:(50,59)}
TORSO=h.rows(TR)
for y,(p,q) in {47:(47,59),48:(49,59)}.items(): TORSO[(46 if y==47 else 48,y)]='a'
for q in ((61,45),(62,45),(60,47)): TORSO.setdefault(q,'a')
g=Gait(N=N,a=6.9,lift=3.4,bob=0.9)
OXN,OXF=-0.7,0.7
def walkP(p):
    tw=cyc(p); bo=lambda q:-g.bobv(q); aN=-8-18*tw; aF=8+18*cyc(p,.02)
    return dict(b=bo(p)+1,bh=bo(p-.06)+1,ln=0,tw=tw,aN=(aN,aN+12-11*cyc(p,.11)),aF=(aF,aF+16+10*cyc(p,.11)),
        lN=legN.pose(g,p),lF=legF.pose(g,p+.5),w=0.0)
def hips(P): b,tw=rnd(P['b']),P['tw']; return (52.6+0.8*tw,56+b),(57.0-0.8*tw,56+b)
def draw(P,cp=None):
    f=Frame(h); b,bh,tw,ln=rnd(P['b']),rnd(P['bh']),P['tw'],P['ln']; hipN,hipF=hips(P)
    if cp: f.part(cp); lay=f.n
    A,_,_=armF.draw((60.2+ln+.5*tw,45.6+b),*P['aF']); f.part(recolor(A,FARM))
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k); f.part(recolor(L,FARC))
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k); f.part(L)
    f.put(shift(shear(TORSO,43,55,ln),0,b)); f.put(shift(HEAD,rnd(ln),bh)); seal(f)
    A,_,_=armN.draw((47.4+ln-.7*tw,45.6+b),*P['aN']); f.part(A)
    if cp: specks(f,lay)
    return f
# ---------- jubah: 9 tali dari tepi kiri sampai tepi kanan
SP=[]
for s,side,rx,ry,hang,spr,wf in [(1.0,'L',44.6,44.6,21,17.5,1.0),(.70,'L',45.6,43.6,22,16,.88),(.40,'L',47.0,42.8,22.5,16,.76),(.12,'L',49.2,42.2,23,17,.68),(0,'C',52.4,42.0,23,19,.64),(0,'C',55.6,42.0,23,19,.62),(.12,'R',58.0,42.4,23,17,.60),(.45,'R',59.8,43.4,22.5,17,.58),(1.0,'R',61.0,44.6,21,18,.56)]:
    SP.append(dict(s=s,side=side,rx=rx,ry=ry,hang=hang,spr=spr,wf=wf,gap=5.6))
def attach(sp,P):
    """titik ikat: saat terbang mengikuti lengan yang terentang, setelah mendarat jatuh ke bahu"""
    b=P['b']; w=P['w']; tw=P['tw']; rx,ry=sp['rx']-.6*tw,sp['ry']+b
    if sp['side']=='C' or w<=0: return rx,ry
    (sx,sy),(tu,tf),arm=((47.4,45.6+b),P['aN'],armN) if sp['side']=='L' else ((60.2,45.6+b),P['aF'],armF)
    el,wr=arm.joints((sx,sy),tu,tf); d=sp['s']*1.25
    q=(sx+(wr[0]-sx)*d,sy+(wr[1]-sy)*d+2.6)
    return rx+(q[0]-rx)*w,ry+(q[1]-ry)*w
def segf(sp,Pt): return lambda t:(sp['hang']+(sp['spr']-sp['hang'])*Pt(t)['w'])/8
def shade(u,v,x,y):
    if u<0.075 or u>0.945: return 'h'
    if u<0.115: return 'b'
    if u<0.165: return 'c'
    if u<0.235: return 'b'
    if u<0.36: return 'c'
    if u<0.52: return 'b'
    if u<0.62: return 'c'
    if u<0.76: return 'b'
    if u<0.86: return 'c'
    return 'b'
def _walkwind(i,k,t):
    ph=2*math.pi*(2*t/N)-0.62*k-0.25*i; wf=SP[i]['wf']; q=k/8
    return (-6.4*wf*(.10+.90*q)+8.5*math.sin(ph)*q**1.3,-0.2+8.0*math.sin(ph+1.2)*q**1.3)
for sp in SP: sp['seg']=(lambda sp:(lambda t:sp['hang']/8))(sp)
WC=simcape(SP,lambda i,t:attach(SP[i],walkP((t%N)/N)),_walkwind,N,warm=N*5,floor=72,mingap=2.2)
def walk(): return [draw(walkP(i/N),cloth(WC[i],shade)).rgba() for i in range(N)]
# ---------- turun: melayang -> kaki menjulur -> menapak pelan -> lengan & jubah jatuh -> langkah pertama
def standP(): return dict(b=0,bh=0,ln=0,tw=0,aN=(-9,1),aF=(9,14),lN=(-3.6,71,'flat'),lF=(3.6,71,'flat'),w=0.0)
F0=dict(b=-13,bh=-13,ln=0,tw=0,aN=(-74,-66),aF=(72,64),lN=(-3.0,51.5,'down'),lF=(2.2,56,'down'),w=1.0)
F1={**F0,'b':-7,'bh':-7.4,'aN':(-80,-74),'aF':(78,72),'lN':(-3.4,60,'down'),'lF':(2.8,63,'down')}
F2={**F0,'b':-0.6,'bh':-1,'aN':(-86,-82),'aF':(84,80),'lN':(-3.6,70,'up1'),'lF':(3.6,69,'down')}
F3={**F0,'b':3.4,'bh':4.0,'aN':(-66,-56),'aF':(64,58),'lN':(-3.6,71,'flat'),'lF':(3.6,71,'flat'),'w':.85}
F4={**standP(),'b':-.4,'bh':-.3,'aN':(-24,-18),'aF':(22,20),'w':.12}
STEP=lambda u:{**mixpose(standP(),walkP(0),u)}
LAND=[(3,F0,None),(6,F1,lambda u:u),(8,F2,lambda u:u),(10,F3,ease),(14,F4,ease),(16,standP(),ease)]
T0=16; TF=T0+FS; TL=TF+N        # mendarat+berdiri, langkah pertama, lalu 1 siklus sampai jubah menyatu dgn putaran jalan
def landP(t):
    if t<=T0: return track(LAND,t)
    if t<TF: return firststep(standP(),walkP,(t-T0)/FS)
    return walkP(((t-TF)%N)/N)
ORIG=h.region(lambda x,y:True)
def landsim():
    sp=[dict(s) for s in SP]
    for s in sp: s['seg']=segf(s,landP)
    def wind(i,k,t):
        P0,P1=landP(t),landP(t+.5); vy=(P1['b']-P0['b'])*2
        out=(-1 if SP[i]['side']=='L' else 1 if SP[i]['side']=='R' else 0)
        wx,wy=out*P0['w']*2.4,-1.5*max(0,vy)
        if t>T0: a=min(1,(t-T0)/FS); q=_walkwind(i,k,t-TF); wx+=q[0]*a; wy+=q[1]*a
        return wx+0.5*math.sin(.9*t-.6*k),wy
    return melt(simcape(sp,lambda i,t:attach(SP[i],landP(max(3,t))),wind,TL,warm=0,floor=72,drag=lambda t:lerp(.13,.085,ease((t-T0+2)/6)),grav=lambda t:lerp(1.0,.42,ease((t-T0+2)/6)),mingap=2.3),WC,TF,11)
def land():
    o=[]; LC=landsim()
    for dy in (-15,-14,-14):
        f=Frame(h); f.put(shift(ORIG,0,dy)); o.append(f.rgba())
    for t in range(3,TL): o.append(draw(landP(t),cloth(LC[t],shade)).rgba())
    return o
if __name__=='__main__':
    from view import *
    fr=walk(); sheet([fr[i] for i in (0,2,4,6,8,10,12,14)],k=10,cols=4,name='z.png',ground=74)
    sheet(land(),k=5,cols=7,name='y.png',ground=74)
