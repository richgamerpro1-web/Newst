from rig import *
NAME='hulk'; N=16; MS=75; G=70; CX=55.6
h=Hero(NAME,line='b')
FOOT=Foot(heel="""
acac..dd
accccddc
.ccd....""",flat="""
aacc....
accccdd.
acdccdcdc""",up1="""
aac.....
acccd...
.acccdd.
....dcdc""",up2="""
aac...
accc..
.accd.
..accd
...cdcd""",down="""
aac..
accc.
.accd
..ccd
...cd""",ax=2,off={'heel':(0,0),'flat':(0,0),'up1':(0.5,-1),'up2':(1.5,-2)})
near=Strip("""
feee|eeefe
eeee|eeeff
eeef|eeeff
feee|feeff
ffee|fefef
ffff|feefh
eeee|ffeeh
ffff|feeh
aaca|aac
aaca|aac
aaca|ccc
aaca|cca
.aca|cca
.aac|cca
.aac|cda
.aaa|cd
.aac|cd
.aac|cd
.aaa|c
.aca|c""",10)
far=Strip("""
hfhf|hhfh
hhff|hhfh
hhhf|hfhf
fhhh|fhff
hhhf|hfhf
hhfh|hfhh
ffhh|hfhf
fhhh|hhfh
aaaa|cdd
aaaa|cdd
caaa|cdc
caa|cdcc
ddd|ccc
.cd|ccc
.dc|cd
.dc|cd
.ac|ad
.ac|cd
.cc|cd
.cc|cd""",10)
legN=Leg(near,FOOT,9.8,9.8,G); legF=Leg(far,FOOT,9.8,9.8,G)
FISTN=[(35,("""
dcaac.
dacaaa
cacaac
acaaca
.dcac.""",2,0)),(999,("""
.caac.
dacaaa
dcacaa
dacaac
.ccac.""",1,1))]
FISTF=FISTN
armN=Arm(Strip("""
.aac|ad
caaa|cadd
caac|aacd
caac|aaad
caac|ccad
cddd|ccad
daca|acd
daca|acd
dcaa|cad
adac|aad
adac|aadd
cdac|aadc
cdaa|cadc
dcaa|cac
.dca|acc
.dca|acd
..da|cd""",8),FISTN,8,7.4)
armF=Arm(Strip("""
aad|ccd
aad|ccd
aac|cdd
aac|cdd
caa|cdd
dca|cdd
cda|acd
daa|accd
daaa|cccd
dcca|ccdd
cadd|cad
.dda|cad
.dac|aac
.aca|acd
..da|cd""",7),FISTF,7,6.6)
g=Gait(N=N,a=8.8,lift=4.6,bob=1.4,stance=0.62)
OXN,OXF=-1.6,1.6
def headtest(x,y):
    if y<=27: return x>=54
    if y<=29: return x>=57
    if y<=33: return x>=58
    return y==34 and 60<=x<=65
HEAD=h.region(headtest)
BODY=h.rows({27:(54,60),28:(52,62),29:(51,64),30:(47,66),31:(46,66),32:(45,66),33:(44,67),34:(45,68),35:(45,69),36:(45,69),37:(45,69),38:(45,69),39:(45,68),40:(46,66),41:(46,64),42:(47,62),43:(47,61),44:(47,61),45:(47,60),46:(47,60),47:(46,60),48:(46,61),49:(46,62),50:(46,63),51:(46,64)})
def walkP(p):
    # berat: badan jatuh dalam ke setiap langkah, bahu menggulung, kepala menyusul
    tw=cyc(p,.01); bo=lambda q:-g.bobv(q); aN=-8-24*tw; aF=10+22*cyc(p,.03)
    return dict(b=bo(p)+1.4,bh=bo(p-.07)+1.4,tw=tw,aN=(aN,aN+26-12*cyc(p,.13)),aF=(aF,aF+30+12*cyc(p,.13)),
        lN=legN.pose(g,p),lF=legF.pose(g,p+.5),hx=0.5*cyc(2*p,.35))
def hips(P): b,tw=rnd(P['b']),P['tw']; return (52.0+1.3*tw,52+b),(59.0-1.3*tw,52+b)
def draw(P):
    f=Frame(h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']; hipN,hipF=hips(P)
    A,_,_=armF.draw((65.6+.9*tw,38+b),*P['aF']); f.part(recolor(A,{'a':'c'} if 0 else {}))
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k); f.part(recolor(L,{'a':'c'}))
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k); f.part(L)
    f.put(shift(BODY,0,b)); f.put(shift(HEAD,rnd(P['hx']),bh)); seal(f)
    A,_,_=armN.draw((43.6-1.3*tw,37+b),*P['aN']); f.part(A)
    return f
def walk(): return [draw(walkP(i/N)).rgba() for i in range(N)]
if __name__=='__main__':
    from view import *
    fr=walk(); sheet([fr[i] for i in (0,2,4,6,8,10,12,14)],k=9,cols=4,name='z.png',ground=74)
