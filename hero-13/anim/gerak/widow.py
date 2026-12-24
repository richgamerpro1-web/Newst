from rig import *
NAME='black-widow'; N=16; MS=60; G=71; CX=55.6
h=Hero(NAME)
FOOT=Foot(heel="""
hddd
hh..""",flat="""
hd..
hddh""",up1="""
hd..
hdd.
..hh""",up2="""
hd.
hdd
.hd
.hh""",down="""
hd.
hdd
.hd
..h""")
near=Strip("""
ee|edd
ee|ed
ee|ed
ee|dd
e|ed
e|ed
d|ed
e|jd
j|dd
d|dd
hd|d
d|dh
d|h
d|h""",7)
far=Strip("""
hd|ee
hh|ee
hd|ee
d|ed
d|ed
h|dd
h|md
h|md
hh|d
hh|d
h|dh
h|h
h|h
h|h""",7)
legN=Leg(near,FOOT,7.3,7.3,G); legF=Leg(far,FOOT,7.3,7.3,G)
DK={'e':'d'}
HANDN=[(20,("""
ee..
edde
.dde""",1,0)),(999,("""
.ee
eddd
eede""",0,1))]
HANDF=[(20,("""
dd.
ddhh
dhd.""",1,0)),(999,("""
.dd
ddhd
dhhd""",0,1))]
armN=Arm(Strip("""
e|e
d|de
d|ed
e|d
l|ll
l|nl
n|n
l|l
e|e""",4),HANDN,4.5,4.6)
armF=Arm(Strip("""
e|h
d|hh
h|h
h|d
l|ll
o|on
o|o
l|l
l|l""",4),HANDF,4.5,4.6)
g=Gait(N=N,a=6.4,lift=3.3,bob=1.0)
OXN,OXF=-0.2,0.2
HAIR=h.region(lambda x,y: y>=33 and x<=(50 if y<43 else 51) and y<=46)
FRONT=h.region(lambda x,y: 31<=y<=41 and x>=62)
HEAD={k:c for k,c in h.region(lambda x,y: y<=45).items() if k not in HAIR and k not in FRONT}
BODY=h.rows({46:(51,57),47:(50,58),48:(49,59),49:(49,60),50:(50,60),51:(50,59),52:(52,58),53:(52,58),54:(52,59),55:(52,59),56:(52,60),57:(51,60)})
SIDE={(60,48):'a',(60,51):'a',(51,51):'a'}
def walkP(p):
    tw=cyc(p); bo=lambda q:-g.bobv(q); aN=-10-22*tw; aF=10+22*cyc(p,.02)
    return dict(b=bo(p)+1,bh=bo(p-.06)+1,tw=tw,aN=(aN,aN+12-12*cyc(p,.11)),aF=(aF,aF+14+12*cyc(p,.11)),
        rN=-46-15*cyc(p,.17),rF=44+14*cyc(p,.17),hv=bo(p-.16)-bo(p-.02),hx=0.9*cyc(2*p,.42),
        hip=0.5*cyc(p,.75),lN=legN.pose(g,p),lF=legF.pose(g,p+.5))
def hips(P): b,tw,s=rnd(P['b']),P['tw'],P['hip']; return (54.0+0.9*tw+s,58+b),(57.4-0.9*tw+s,58+b)
def draw(P):
    f=Frame(h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']; hipN,hipF=hips(P)
    # lengan jauh + tongkat
    A,el,wr=armF.draw((59.4+.5*tw,50+b),*P['aF'])
    f.part(rod((wr[0]+1.2,wr[1]+1.4),P['rF'],7.0,'hjdjdj',2.0)); f.part(A)
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k); f.part(recolor(L,DK))
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k); f.part(L)
    # rambut: ujungnya menyusul, melambung saat badan turun
    sw=lambda y:(P['hx']-1.0)*((y-33)/13)**1.3
    lift=rnd(-0.9*P['hv']) 
    f.put(shift(merge(SIDE,shear(BODY,46,57,-rnd(0))),0,b))
    seal(f)
    hh=swayrows(HAIR,sw,'f'); top={k:c for k,c in hh.items() if k[1]<40}; low={k:c for k,c in hh.items() if k[1]>=40}
    f.put(shift(low,0,bh+lift)); f.put(shift({k:c for k,c in low.items() if k[1]==40},0,bh)) if lift>0 else None; f.put(shift(top,0,bh)); 
    f.put(shift(FRONT,rnd(0.45*(P['hx']-.6)),bh+(1 if P['hv']>.7 else 0))); f.put(shift(HEAD,0,bh))
    A,el,wr=armN.draw((49.6-.6*tw,49+b),*P['aN'])
    f.part(rod((wr[0]+0.2,wr[1]+1.4),P['rN'],7.0,'hjdjdj',2.0)); f.part(A)
    return f
def walk(): return [draw(walkP(i/N)).rgba() for i in range(N)]
if __name__=='__main__':
    from view import *
    fr=walk(); sheet(fr,k=7,cols=8,name='o.png',ground=74); sheet([fr[i] for i in (0,2,4,6,8,10,12,14)],k=12,cols=4,name='z.png')
