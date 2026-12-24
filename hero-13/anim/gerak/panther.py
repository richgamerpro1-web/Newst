from rig import *
NAME='black-panther'; N=16; MS=60; G=71; CX=54.5
h=Hero(NAME)
FOOT=Foot(heel="""
ddbe
bb..""",flat="""
ddb.
bbbe""",up1="""
dd..
bdb.
..be""",up2="""
dd.
bdb
.bb
.be""",down="""
dd.
bdb
.bb
..e""")
near=Strip("""
bc|ebb
cc|bcb
cb|ccc
bb|ccc
cc|bcc
cc|bb
dd|d
dd|b
bb|db
bb|d
b|bd
b|b
b|b""",6)
far=Strip("""
ec|cc
cc|bbb
cc|bcc
cb|cc
cb|cc
cb|bd
cc|db
cc|db
d|bb
b|bd
d|d
d|b
b|b""",6)
DK={'c':'b','e':'c','f':'e'}
legN=Leg(near,FOOT,7,7,G); legF=Leg(far,FOOT,7,7,G)
CLAWN=[(-20,("""
bb..
bbbb
bdb.
f.bf
..f.""",1,0)),(30,("""
bbb.
bdbb
b.bb
f.f.""",1,0)),(999,("""
.bb.
bbcb
bdbb
.f.f""",0,1))]
CLAWF=[(22,("""
bc.
bbcb
fbbb
.fbf""",1,0)),(58,("""
bb..
bbcb
bbbb
f.bf
..f.""",1,0)),(999,("""
.bcb
bbbcb
bbdbb
.f.bf
...f.""",0,1))]
armN=Arm(Strip("""
d|db
d|bb
d|bc
b|db
b|bb
b|e
d|be
d|d
b|b
b|b""",5),CLAWN,5.5,5)
armF=Arm(Strip("""
c|cb
c|cb
c|cb
b|bd
c|bb
c|bf
b|fc
e|ec
b|c
b|c""",5),CLAWF,5.5,5)
g=Gait(N=N,a=7.4,lift=3.4,bob=1.0)
OXN,OXF=-1.2,1.2
HEAD=h.region(lambda x,y: y<=44 and 48<=x<=61 and (x,y) not in ((48,44),))
R_={45:(48,58),46:(48,58),47:(48,59),48:(48,59),49:(48,59),50:(49,59),51:(50,59),52:(50,59),53:(50,59),54:(50,59),55:(50,58),56:(50,58),57:(50,58)}
BODY=h.rows(R_)
SIDE={(60,y):'a' for y in range(46,53)}|{(47,y):'a' for y in range(46,50)}|{(48,50):'a',(49,51):'a'}
def walkP(p):
    # mengendap: badan rendah, langkah panjang, bahu bergulir
    tw=cyc(p); bo=lambda q:-g.bobv(q); aN=-4-27*tw; aF=8+25*cyc(p,.02)
    return dict(b=bo(p)+2,bh=bo(p-.07)+2,lean=1.6,tw=tw,aN=(aN,aN+34-14*cyc(p,.12)),aF=(aF,aF+34+14*cyc(p,.12)),
        lN=legN.pose(g,p),lF=legF.pose(g,p+.5))
def hips(P): b,tw=rnd(P['b']),P['tw']; return (52.2+1.0*tw,58+b),(56.6-1.0*tw,58+b)
def draw(P):
    f=Frame(h); b,bh,tw,ln=rnd(P['b']),rnd(P['bh']),P['tw'],P['lean']
    hipN,hipF=hips(P)
    A,_,_=armF.draw((60.2+ln*.8+0.9*tw,48+b),*P['aF']); f.part(recolor(A,{'c':'b'}))
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k); f.part(recolor(L,DK))
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k); f.part(L)
    f.put(shift(shear(merge(SIDE,BODY),45,57,ln),0,b))
    f.put(shift(HEAD,rnd(ln),bh)); seal(f)
    A,_,_=armN.draw((48.0+ln*.8-1.0*tw,47+b),*P['aN']); f.part(A)
    return f
def walk(): return [draw(walkP(i/N)).rgba() for i in range(N)]
if __name__=='__main__':
    from view import *
    fr=walk(); sheet(fr,k=7,cols=8,name='o.png',ground=74)
