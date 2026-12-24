from rig import *
NAME='iron-man'; N=16; MS=60; G=71; CX=52.0; UP=-9
h=Hero(NAME)
FOOT=Foot(heel="""
bdiib
db...""",flat="""
bdii.
bdbbb""",up1="""
bd...
bdii.
..bbb""",up2="""
bd..
bdi.
.bdi
..bb""",down="""
bd..
bdi.
.bdi
...b""")
near=Strip("""
ff|cgc
fc|cgc
fc|cgf
fc|cgc
hf|cgc
hf|cg
fc|gg
bb|di
eb|bi
eb|bdi
eb|bdi
eb|bd
e|bd
e|bd""",7)
FARC={'c':'f','g':'c','f':'h','d':'b','b':'e','i':'d'}
legN=Leg(near,FOOT,7.4,7.4,G); legF=legN
FN=[(28,("""
idb.
didb
bdbe
.bb.""",1,0)),(999,("""
.idb.
bdidb
bbdbe
.bbb.""",0,1))]
armN=Arm(Strip("""
.i|d
di|db
di|be
db|be
di|be
cc|cf
fc|gf
fc|gf
dd|bb
di|be
di|be
db|be""",6),FN,6,5.4)
FF=[(28,("""
dbb.
bdbe
.be.""",1,0)),(999,("""
.dbb
bbdb
.bbe""",0,1))]
armF=Arm(Strip("""
b|be
b|be
b|de
b|be
f|fh
h|fh
b|be
b|be
b|de
b|be""",5),FF,5.4,5)
HEAD=h.rows({**{y:(46,59) for y in range(40,48)},48:(46,59),49:(46,59),50:(47,58),51:(50,58),52:(52,57),53:(52,56)})
TORSO=art("""
.bdb.......
bibdb......
bdbbeeeeeee
bbbeefbddeb
bbbebeeeebb
bbbedddleb.
ebbebblkgj.
.ebbebggj..
.ebbbebj...
..ebbedj...
..ebbdbe...
.bebbbbeb..
.bbeeebbb..
.dbbeebdd..
.bbebbbdb..""",47,51)
g=Gait(N=N,a=6.7,lift=3.7,bob=1.0)
OXN,OXF=-0.6,0.6
def walkP(p):
    tw=cyc(p); bo=lambda q:-g.bobv(q); aN=-8-22*tw; aF=6+22*cyc(p,.02)
    return dict(b=bo(p)+1,bh=bo(p-.06)+1,ln=0.0,tw=tw,aN=(aN,aN+18-13*cyc(p,.11)),aF=(aF,aF+20+12*cyc(p,.11)),
        lN=legN.pose(g,p),lF=legF.pose(g,p+.5),hx=0.0)
def hips(P): b,tw=rnd(P['b']),P['tw']; return (50.8+0.9*tw,57+b),(54.0-0.9*tw,57+b)
def draw(P):
    f=Frame(h); b,bh,tw,ln=rnd(P['b']),rnd(P['bh']),P['tw'],P['ln']; hipN,hipF=hips(P)
    A,_,_=armF.draw((57.0+ln+.5*tw,46+b),*P['aF']); f.part(recolor(A,{'b':'e'} if 0 else {}))
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k); f.part(recolor(L,FARC))
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k); f.part(L)
    f.part(shift(shear(TORSO,53,64,ln),0,UP+b)); f.put(shift(HEAD,rnd(ln+P['hx']),UP+bh))
    A,_,_=armN.draw((46.8+ln-.7*tw,44.5+b),*P['aN']); f.part(A)
    return f
# ---------- bangkit dari posisi berlutut (frame 0 = sprite asli persis)
KNEEL=dict(b=9,bh=9,ln=0.6,tw=0,aN=(14,20),aF=(98,84),lN=(-8.4,69,'up2'),lF=(10.2,71,'flat'),hx=0)
def standP(): return dict(b=0,bh=0,ln=0,tw=0,aN=(-10,4),aF=(8,18),lN=(-3.2,71,'flat'),lF=(3.4,71,'flat'),hx=0)
RISE=[(2,KNEEL,None),(3,{**KNEEL,'b':7.6,'bh':8,'ln':1.2,'aN':(6,26),'aF':(88,78)},ease),(7,{**KNEEL,'b':1.6,'bh':2.4,'ln':1.7,'aN':(-30,0),'aF':(40,54),'lN':(-7.6,70,'up1'),'lF':(8.6,71,'flat')},ease),
    (9,{**standP(),'b':-1,'bh':-1,'ln':.4,'aN':(-26,-18),'aF':(0,8),'lN':(-5.0,71,'flat'),'lF':(5.6,71,'flat')},ease),(11,{**standP(),'b':1.0,'bh':.6,'aN':(-4,16),'aF':(14,30),'lN':(-3.6,71,'flat'),'lF':(4.0,71,'flat')},ease),(14,standP(),ease)]
ORIG=h.region(lambda x,y:True,0,1)   # telapak asli disejajarkan dgn garis tanah rig
def squash(k):
    """ancang-ancang: badan atas sprite asli turun k px, tangan & kaki tetap menapak"""
    f=Frame(h); f.put(ORIG)
    if k: f.put({(x,y+k):c for (x,y),c in ORIG.items() if y<62})
    for x in range(40,70):
        for y in range(39,63):
            if k and (x,y) in f.px and (x,y-k) not in ORIG and (x,y) in ORIG and y<61: f.px.pop((x,y))
    return f
T0=14; TF=T0+FS; TL=TF
def riseP(t):
    if t>T0: return firststep(standP(),walkP,(t-T0)/FS)
    P=track(RISE,t)
    if 7<t<11: u=(t-7)/4; x,y,_=P['lN']; P['lN']=(x,71-2.6*math.sin(math.pi*u),'up1' if u<.6 else 'flat')    # kaki belakang diangkat, bukan diseret
    return P
def rise():
    o=[squash(0).rgba(),squash(1).rgba(),squash(1).rgba()]
    for t in range(3,TL): o.append(draw(riseP(t)).rgba())
    return o
def walk(): return [draw(walkP(i/N)).rgba() for i in range(N)]
if __name__=='__main__':
    from view import *
    fr=walk(); sheet([fr[i] for i in (0,2,4,6,8,10,12,14)],k=12,cols=4,name='z.png',ground=74)
    sheet(rise(),k=9,cols=5,name='y.png',ground=74)
