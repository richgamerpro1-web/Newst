from rig import *
NAME='spider-man'; N=16; MS=58; G=71; CX=49.6; UP=-7
h=Hero(NAME)
FOOT=Foot(heel="""
bbbd
dc...""",flat="""
bbd.
cbbd""",up1="""
bb..
cbd.
..cb""",up2="""
bb.
cbd
.cb
.cc""",down="""
bb.
cbd
.cb
..c""")
near=Strip("""
hh|ffj
hh|hfj
hh|hfj
fh|hff
fh|hf
fh|hf
hh|fj
fh|hj
fh|fj
ii|i
bb|d
bd|c
bb|c
bd|c""",7)
FARC={'h':'f','f':'j','j':'i','b':'c','d':'e','c':'e'}
legN=Leg(near,FOOT,7.4,7.4,G); legF=legN
HN=[(-20,("""
db..
bbd.
cbbd
.cd.""",1,0)),(35,("""
bbd.
dbbd
cbdc
.cc.""",1,0)),(999,("""
.bb.
bbdb
dbbc
.cc.""",0,1))]
armN=Arm(Strip("""
.b|d
db|bc
bd|bf
db|hf
db|hf
ch|hf
ii|i
cb|b
db|d
cb|b
cb|d""",6),HN,5.8,5.0)
armF=Arm(Strip("""
h|hf
h|hf
h|hf
h|hf
f|hf
i|ii
i|ib
b|bd
d|bd
b|bd""",5),HN,5.4,5.0)
HEAD=h.rows({38:(48,53),39:(47,54),40:(46,55),41:(45,56),42:(45,56),**{y:(44,57) for y in range(43,49)},49:(45,56),50:(46,56)})
TORSO=art("""
cceebdbbdbcc
ecedebbdbcce
cedbbedbbcef
.dbbdceeeecf
.dbdcbbdbcfh
.dbacabdbcjh
.ddaadbddjfh
..dcadbbcihf
..bbccccihf.
..ccbdiihf..
..edccihhf..
..ebbdihhf..
..ccbdiihf..
...ffhhfj...""",43,51)
WEB={k:c for k,c in h.region(lambda x,y:True).items() if c=='g' and (k[1]<=46 or k[0]<=39) and not(44<=k[0]<=57)}
g=Gait(N=N,a=6.9,lift=4.4,bob=1.2)
OXN,OXF=-0.6,0.6
def walkP(p):
    # ringan & mantul: lutut sedikit menekuk, siku lentur
    tw=cyc(p); bo=lambda q:-g.bobv(q); aN=-6-25*tw; aF=8+25*cyc(p,.02)
    return dict(b=bo(p)+1.6,bh=bo(p-.07)+1.6,ln=0.0,tw=tw,aN=(aN,aN+28-15*cyc(p,.12)),aF=(aF,aF+30+14*cyc(p,.12)),
        lN=legN.pose(g,p),lF=legF.pose(g,p+.5),hx=0.0)
def hips(P): b,tw=rnd(P['b']),P['tw']; return (48.2+0.9*tw,57.4+b),(51.0-0.9*tw,57.4+b)
def draw(P):
    f=Frame(h); b,bh,tw,ln=rnd(P['b']),rnd(P['bh']),P['tw'],P['ln']; hipN,hipF=hips(P)
    A,_,_=armF.draw((54.0+ln+.5*tw,46+b),*P['aF']); f.part(recolor(A,{'b':'d','d':'c','h':'f'}))
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k,P.get('kF',1)); f.part(recolor(L,FARC))
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k,P.get('kN',1)); f.part(L)
    f.part(shift(shear(TORSO,51,63,ln),0,UP+b)); f.put(shift(HEAD,rnd(ln+P['hx']),UP+bh))
    A,_,_=armN.draw((44.4+ln-.7*tw,45.0+b),*P['aN']); f.part(A)
    return f
# ---------- turun dari ayunan: lepas jaring -> kaki terbuka -> mendarat jongkok -> berdiri
def standP(): return dict(b=0.6,bh=0.6,ln=0,tw=0,aN=(-10,14),aF=(12,34),lN=(-5.6,71,'flat'),lF=(6.2,71,'flat'),hx=0)
A0=dict(b=-14,bh=-14,ln=0,tw=0,aN=(-104,-128),aF=(98,112),lN=(4.4,53.5,'down'),lF=(10.0,50.5,'down'),hx=0)
A1=dict(b=-12,bh=-12.4,ln=0,tw=0,aN=(-118,-138),aF=(112,122),lN=(0.4,60,'down'),lF=(6.6,57,'down'),hx=0)
A2=dict(b=-7,bh=-7.4,ln=0,tw=0,aN=(-122,-142),aF=(118,140),lN=(-3.4,67,'down'),lF=(5.2,65,'down'),hx=0)
C0=dict(b=1,bh=0,ln=.4,tw=0,aN=(-104,-120),aF=(104,124),lN=(-5.6,71,'flat'),lF=(6.2,71,'flat'),hx=0)
C1=dict(b=8,bh=8.6,ln=2.0,tw=0,aN=(10,24),aF=(118,100),lN=(-5.6,71,'flat'),lF=(6.2,71,'flat'),hx=.6)
LAND=[(3,A0,None),(4,A1,lambda u:u),(5,A2,lambda u:u),(6,C0,lambda u:u),(8,C1,ease),(9,{**C1,'b':8.6,'bh':9.4},ease),(13,{**standP(),'b':-.6,'bh':-.8,'aN':(-24,-10),'aF':(-4,10)},ease),(15,standP(),ease)]
ORIG=h.region(lambda x,y:True)
T0=15; TF=T0+FS; TL=TF
def landP(t): return track(LAND,t) if t<=T0 else firststep(standP(),walkP,(t-T0)/FS)
def land():
    o=[]
    for dy in (-22,-22,-21):
        f=Frame(h); f.put(shift(ORIG,0,dy)); o.append(f.rgba())
    for t in range(3,TL):
        f=draw(landP(t)); body=f.rgba()
        # jaring yang dilepas: melayang naik & memudar
        a=max(0,1-(t-2)/4.0); w={(x,y-21-int((t-2)*2.0)):(249,249,249,int(255*a)) for (x,y),c in WEB.items()} if a>0 else {}
        o.append(compose(w,body))
    return o
def walk(): return [draw(walkP(i/N)).rgba() for i in range(N)]
if __name__=='__main__':
    from view import *
    fr=walk(); sheet([fr[i] for i in (0,2,4,6,8,10,12,14)],k=12,cols=4,name='z.png',ground=74)
    sheet(land(),k=6,cols=8,name='y.png',ground=74)
