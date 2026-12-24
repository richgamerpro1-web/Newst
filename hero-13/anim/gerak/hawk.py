from rig import *
NAME='hawkeye'; N=16; MS=60; G=71; CX=54.4
h=Hero(NAME)
FOOT=Foot(heel="""
bddd
bb..""",flat="""
bd..
bbdd""",up1="""
bd..
bdd.
..bd""",up2="""
bd.
bdd
.bd
.bb""",down="""
bd.
bdd
.bd
..b""")
near=Strip("""
bb|ccb
cb|cbb
cb|cbb
db|cbb
db|cc
bb|dd
cb|bd
b|bb
b|dd
d|dd
c|bd
c|bd
b|dd""",6)
far=Strip("""
cc|bbc
cb|bbc
cc|bbc
cc|ccc
dd|dc
bd|bb
d|bb
b|bb
b|bd
b|cd
b|cd
d|db
d|dd""",6)
legN=Leg(near,FOOT,6.9,6.9,G); legF=Leg(far,FOOT,6.9,6.9,G)
DK={'d':'b','b':'c'}

def bowtest(x,y):
    if y==54: return x in(39,40)
    if y==55: return x in(39,40,41)
    if y==56: return x<=41 or x>=69
    if y==57: return x<=41 or x>=67
    if y==58: return x<=41 or x>=66
    if y==59: return x<=43 or x>=64
    if y==60: return x<=70
    if y==61: return True
    if y==62: return 44<=x<=68
    if y==63: return 53<=x<=57
    if y==64: return 54<=x<=57
BOW=biggest({k:c for k,c in h.region(bowtest).items()})
BOWF={k:c for k,c in BOW.items() if c!='a'}
QUIVER=h.region(lambda x,y: 40<=y<=47 and x<=48 and not(y==47 and x>46))
HR={45:(49,60),46:(52,60),47:(53,59),48:(54,58)}
HEAD=h.region(lambda x,y: (y<=44 and x>=49) or (y in HR and HR[y][0]<=x<=HR[y][1]))
BODY=h.rows({45:(61,62),46:(49,62),47:(48,62),48:(47,61),49:(47,60),50:(47,60),51:(48,59),52:(48,58),53:(49,58),54:(49,58),55:(49,58),56:(49,58),57:(49,58),58:(49,58),59:(49,58)})
# jaket di balik lengan dekat: digambar ulang dgn warna jaketnya sendiri
JACKET=art("""
cbbccb
cbcccb
bbcchb
bccchc
cccbhc
ccbbic
ccbbic
ccbbhc
cccbcc
cccccc""",49,50)
for k,c in JACKET.items():
    if k in BODY and BODY[k]!='a' or k in BODY and k[0]>=50: BODY[k]=c
for y in range(50,60): BODY[(48,y)]='a'; BODY.setdefault((58,y),'a')
TAILL=art("""
bbbbbblh
hiiiiihi
.hhhhic.""",42,57)
TAILR=art("""
liiii....
lllllii..
....lllic
......llh""",57,55)
FIST=("""
ffk.
fccf
bckf
bcf.""",0,2)
armF=Arm(Strip("""
c|cb
c|bb
c|cc
c|cc
h|ci
b|cc
b|cc
b|cc
b|c""",5),FIST,5,3.6)
armN=Strip("""
ii|ih
hb|bi
bb|ch
bb|cc
cc|cc
hi|ih
ii|hc
bb|cc
cb|bc
bb|cc
cb|bc
cc|bc
cc|b""",6)
g=Gait(N=N,a=6.4,lift=3.6,bob=1.0)
OXN,OXF=-1.0,1.0
def walkP(p):
    tw=cyc(p); bo=lambda q:-g.bobv(q); aF=4+20*cyc(p,.02)
    return dict(b=bo(p)+1,bh=bo(p-.06)+1,bq=bo(p-.10)+1,tw=tw,aF=(aF,aF+72+13*cyc(p,.11)),
        hx=-1.5*cyc(p,.06),hy=0.9*bo(p-.10)+1,tl=1.5*cyc(p,.20),
        fl=p,lN=legN.pose(g,p),lF=legF.pose(g,p+.5))
def hips(P): b,tw=rnd(P['b']),P['tw']; return (52.4+0.8*tw,59+b),(56.2-0.8*tw,59+b)
def draw(P):
    f=Frame(h); b,bh,bq,tw=rnd(P['b']),rnd(P['bh']),rnd(P['bq']),P['tw']; hipN,hipF=hips(P); fl=P['fl']
    f.put(shift(QUIVER,rnd(-.35*tw),bq))
    A,_,_=armF.draw((58.8+.4*tw,50+b),*P['aF']); f.part(A)
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k); f.part(recolor(L,DK))
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k); f.part(L)
    wv=lambda ph:(lambda d:(2.3*math.sin(2*math.pi*(2*fl)-ph-2.0*d)-0.6)*d**1.3)
    f.part(shift(flap(TAILR,57,1,9,wv(1.9)),0,b)); f.part(shift(flap(TAILL,50,-1,8,wv(0.4)),0,b))
    f.put(shift(BODY,0,b)); seal(f); f.put(shift(HEAD,0,bh))
    hx,hy=P['hx'],P['hy']; hand=(54.5+hx,60+hy)
    el,wr=ik((48.8-.4*tw,49+b),hand,6.2,6.4,-1); f.part(draw_strip(armN,(48.8-.4*tw,49+b),el,wr))
    f.part(shift(tilt(BOWF,55,P['tl'],16),rnd(hx),rnd(hy)))
    return f
def walk(): return [draw(walkP(i/N)).rgba() for i in range(N)]
if __name__=='__main__':
    from view import *
    fr=walk(); sheet([fr[i] for i in (0,2,4,6,8,10,12,14)],k=12,cols=4,name='z.png',ground=74)
