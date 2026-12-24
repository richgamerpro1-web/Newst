from rig import *
NAME='captain-america'; N=16; MS=60; G=71; CX=51.8
h=Hero(NAME)
FOOT=Foot(heel="""
bbbe
bb..""",flat="""
bb..
bbbe""",up1="""
bb..
bbb.
..be""",up2="""
bb.
bbb
.bb
.be""",down="""
bb.
bbb
.bb
..e""")
near=Strip("""
cc|bb
cb|cb
gb|bcc
gb|ccc
gb|cc
ee|ec
bc|e
ec|be
be|eeb
bb|bbe
ee|ee
b|b
b|b
e|b""",7)
far=Strip("""
bb|cc
bc|bc
cb|bbg
bc|bbg
bc|bg
be|ee
e|cb
eb|ce
bee|eb
ebb|bb
ee|ee
b|b
b|b
b|e""",7)
legN=Leg(near,FOOT,7.5,7.5,G); legF=Leg(far,FOOT,7.5,7.5,G)
FARLEG={'c':'b','g':'h'}
armN=Arm(Strip("""
c|dc
d|cd
c|dd
c|bb
b|cc
b|cc
e|ec
c|bb
c|bb
j|cc
j|jj""",7),("""
hh..
hhjj
hhjh
.hjj""",1,0),7,4)
armF=Arm(Strip("""
b|f
f|bb
b|bf
f|fb
b|bb
e|bb
e|eb
b|bb
b|bb
h|bb
h|hh""",7),("""
hhh
hhh
.hh""",1,0),7,4)
g=Gait(N=N,a=6.8,lift=4.0,bob=1.0)
L_={44:64,45:63,46:62,47:61,48:60,49:60,61:61,62:62,63:63}
SHIELD=biggest(h.region(lambda x,y: 44<=y<=63 and x>=L_.get(y,59)))
HEAD=h.region(lambda x,y: y<=41 or (y==42 and 47<=x<=56))
NECK=art("hhhhhh",49,42)
BODY=merge(h.region(lambda x,y: 43<=y<=57 and 46<=x<=57), h.region(lambda x,y: 49<=y<=57 and x==58))
SIDE={(45,y):'a' for y in range(44,50)}|{(58,y):'a' for y in range(44,50)}
def walkP(p):
    tw=cyc(p); aF=4+20*cyc(p,0.02); aN=-7-25*tw
    lN=legN.pose(g,p); lF=legF.pose(g,p+.5); bo=lambda q:-g.bobv(q)
    return dict(b=bo(p)+1,bh=bo(p-.06)+1,tw=tw,aN=(aN,aN+16-13*cyc(p,.10)),aF=(aF,aF+26+10*cyc(p,.10)),
        lN=lN,lF=lF,sx=2.4*cyc(p,.09),sy=1-1.1*max(0,cyc(p,.09))+0.9*bo(p-.09))
OXN,OXF=-0.8,0.8
def hips(P): b,tw=rnd(P['b']),P['tw']; return (50.0+0.9*tw,57+b),(53.6-0.9*tw,57+b)
def draw(P):
    f=Frame(h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']
    hipN,hipF=hips(P)
    A,_,_=armF.draw((58.6+0.6*tw,44+b),*P['aF']); f.part(A)
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k); f.part(recolor(L,FARLEG))
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k); f.part(L)
    f.put(shift(merge(SIDE,BODY),0,b)); f.put(shift(NECK,0,b)); f.put(shift(HEAD,0,bh))
    seal(f); f.put(shift(SHIELD,rnd(P['sx']),rnd(P['sy'])))
    A,_,_=armN.draw((44.1-0.8*tw,44+b),*P['aN']); f.part(A)
    return f
def walk(): return [draw(walkP(i/N)).rgba() for i in range(N)]
if __name__=='__main__':
    from view import *
    fr=walk(); sheet(fr,k=7,cols=8,name='cap.png',ground=74)
