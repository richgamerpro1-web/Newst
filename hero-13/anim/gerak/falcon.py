from cape import *
NAME='falcon'; N=16; MS=62; G=71; CX=53.8
h=Hero(NAME)
FOOT=Foot(heel="""
eeme
em...""",flat="""
ee..
emee""",up1="""
ee..
eem.
..ee""",up2="""
ee.
eem
.ee
.me""",down="""
ee.
eem
.ee
..e""")
near=Strip("""
eh|heh
eh|heh
eh|heh
eh|hhe
eh|he
hh|he
ff|bb
fb|bb
cf|fb
cc|f
cc|f
cc|f
ff|c
ee|f
ee|e""",6)
FARC={'h':'e','b':'c','c':'f','f':'k','e':'m','m':'i'}
legN=Leg(near,FOOT,7.7,7.7,G); legF=legN
HN=[(-40,("""
.hh.
hehh
hhee
.hh.""",1,1)),(30,("""
hhe.
hehh
hhee
.hh.""",1,0)),(999,("""
.hhe
hehh
hhee
.hh.""",0,1))]
armN=Arm(Strip("""
.d|e
de|ee
de|eh
de|ee
jl|l
jl|l
jj|l
ee|e
ee|h
dd|d""",6),HN,5.6,4.6)
armF=armN
FARM={'h':'e','e':'m','l':'j','j':'m','d':'d'}
HEAD=h.rows({y:(48,61) for y in range(28,41)})
HEAD.update(h.rows({41:(50,59)}))
TR={41:(52,58),42:(48,58),43:(47,62),44:(47,62),45:(47,62),46:(47,62),47:(48,62),48:(49,59),49:(50,58),50:(50,57),51:(49,57),52:(49,57),53:(49,57),54:(48,55)}
TORSO=h.rows(TR)
TORSO[(47,47)]='a'; TORSO[(56,54)]='h'
HIP=art("""
ehhheeheh
ehhheeheh
.hhheehe.""",48,55)
g=Gait(N=N,a=6.7,lift=3.4,bob=0.9)
OXN,OXF=-0.7,0.7
def walkP(p):
    tw=cyc(p); bo=lambda q:-g.bobv(q); aN=-9-19*tw; aF=9+19*cyc(p,.02)
    return dict(b=bo(p)+1,bh=bo(p-.06)+1,tw=tw,aN=(aN,aN+14-12*cyc(p,.11)),aF=(aF,aF+18+11*cyc(p,.11)),lN=legN.pose(g,p),lF=legF.pose(g,p+.5),kN=1)
def hips(P): b,tw=rnd(P['b']),P['tw']; return (51.6+0.8*tw,56.2+b),(56.0-0.8*tw,56.2+b)
def draw(P,wn=None,wf=None,dr=None):
    f=Frame(h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']; hipN,hipF=hips(P)
    if dr: f.put(dr)
    if wf: f.part(wf)
    if wn: f.part(wn)
    A,_,_=armF.draw((60.4+.5*tw,46.4+b),*P['aF']); f.part(recolor(A,FARM))
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k); f.part(recolor(L,FARC))
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k,P['kN']); f.part(L)
    f.part(shift(merge(HIP,TORSO),0,b)); seal(f)
    f.put(shift(HEAD,0,bh)); seal(f)
    A,_,_=armN.draw((48.0-.7*tw,46.4+b),*P['aN']); f.part(A)
    return f
# ---------- sayap: tepi depan (gelap), tengah (garis merah), tepi belakang (bulu terang)
def mid(a,b,q=.5): return [((1-q)*x0+q*x1,(1-q)*y0+q*y1) for (x0,y0),(x1,y1) in zip(a,b)]
OLl=[(47,41),(44,39.5),(41,37.6),(38,36),(34.5,34),(31,32.6),(28,31),(25,28.8),(22.3,26)]
OLt=[(45.6,47),(42,46),(39,44.5),(36,42.8),(33.5,40.5),(31,38),(27,36.3),(24,34),(21,31.2)]
ORl=[(62.5,43),(66,41),(69,40.8),(73,39.5),(76,37.3),(78.5,36),(81,34.8),(83.5,33.3),(86,31.5)]
ORt=[(63.6,50),(68,49),(71.5,47.8),(74.5,46),(77,43.8),(79,42),(81.5,40),(84.5,38.5),(87,37)]
FLl=[(47,42),(44.2,39.6),(41.2,38.2),(38.4,39.4),(36.6,43),(35.4,47.8),(34.8,53),(35.0,58),(36.2,62.6)]
FLt=[(46,47),(44.8,46.2),(43.6,46.4),(42.9,48.4),(42.4,51),(41.8,54),(41,57),(39.6,60),(37.4,63)]
FRl=[(61.5,42),(64.2,39.8),(66.8,38.8),(69,40.4),(70.4,44),(71,48.4),(71.1,53),(70.6,57.6),(69.2,61.8)]
FRt=[(62,47),(63.4,46.2),(64.4,46.6),(65,48.6),(65.4,51.2),(65.9,54),(66.4,56.8),(67.1,59.4),(68.2,62)]
def shade(side):
    def f(u,v,x,y):
        fe=(v*8.0+u*1.6)%1
        if u<.12: return 'c'
        if u<.26: return 'f' if fe>.22 else 'c'
        if u<.35: return 'c' if fe<.7 else 'b'
        if u<.45: return 'd' if fe<.75 else 'g'
        if u<.58: return 'g' if fe<.60 else 'd'
        if u<.69: return 'd' if v<.93 else 'c'
        return 'c' if fe<.20 else 'b'
    return f
def trio(l,t): return [l,mid(l,t),t]
OL,OR,FL,FR=trio(OLl,OLt),trio(ORl,ORt),trio(FLl,FLt),trio(FRl,FRt)
def wing(P,O,F,op,sw,side):
    """op(k): 1 = terbentang, 0 = terlipat (per ruas, ujung telat). sw(k): ayunan tambahan derajat per ruas"""
    b=rnd(P['b']); st=[]
    for a,c in zip(O,F):
        (A0,S0),(A1,S1)=angs(a),angs(c); A=[];S=[]
        for k in range(8):
            q=op(k); A.append(A1[k]+(A0[k]-A1[k])*q+math.radians(sw(k))*side); S.append(S1[k]+(S0[k]-S1[k])*max(0,min(1,q)))
        r=(c[0][0]*(1-op(0))+a[0][0]*op(0),c[0][1]*(1-op(0))+a[0][1]*op(0)); st.append(chain((r[0]-.4*P['tw']*side*0,r[1]+b),A,S))
    return biggest(cloth(st,shade(side)))
DRONE=h.region(lambda x,y: y<=26 and 26<=x<=46 and not(x<30 and y>=25))
def drone(dx,dy): return shift(DRONE,rnd(dx),rnd(dy))
def walkwings(P,p):
    # sayap terlipat membal ikut langkah (2x per siklus), ujungnya telat; angin mendorong ke belakang
    a=lambda k:(1.2+4.2*(k/7)**1.2)*math.sin(2*math.pi*(2*p-.10-.045*k))
    return wing(P,OL,FL,lambda k:0,lambda k:-(3+5*k/7)-a(k),1),wing(P,OR,FR,lambda k:0,lambda k:(-4*k/7)+.7*a(k),1)
def walk():
    o=[]
    for i in range(N):
        p=i/N; P=walkP(p); wn,wf=walkwings(P,p)
        o.append(draw(P,wn,wf,drone(1.4*math.sin(2*math.pi*(p-.1)),1.5+1.5*math.sin(2*math.pi*(p+.2)))).rgba())
    return o
# ---------- turun
ORIG=h.region(lambda x,y:(x,y) not in DRONE)
TD=8; T0=18; TF=T0+FS; TL=TF
DY=[-14,-14,-13,-12,-10,-7,-4,-1]
FLAPS=[0,1.6,2.6,1.0,-2.6,-4.2,-2.0,2.2]    # + = ujung sayap turun, - = naik
def airborne(t):
    """sprite asli, hanya kolom sayap yang naik turun (kepakan pengereman)"""
    o={}; A=FLAPS[t]
    for (x,y),c in ORIG.items():
        d=0
        if x<=46 and y<50 and not (x>=43 and y>=47): d=(47-x)/26
        elif x>=64 and y<=51 and not (x<=66 and y>=51): d=(x-63)/24
        o[(x,y+DY[t]+rnd(A*d**1.25))]=c
    return o
def standP(): return dict(b=0,bh=0,tw=0,aN=(-10,2),aF=(10,16),lN=(-4.0,71,'flat'),lF=(4.0,71,'flat'),kN=1)
SQ=dict(b=1.4,bh=1.0,tw=0,aN=(-36,-58),aF=(34,56),lN=(-4.0,71,'flat'),lF=(4.0,71,'flat'),kN=-1)
LAND=[(8,SQ,None),(10,{**SQ,'b':4.6,'bh':5.2,'aN':(-52,-30),'aF':(50,34)},ease),(12,{**SQ,'b':3.0,'bh':3.4,'aN':(-34,-8),'aF':(32,22)},ease),(15,{**standP(),'b':-.4,'bh':-.2,'kN':-1},ease),(18,standP(),ease)]
def landP(t):
    if t<=T0: return track(LAND,max(8,t))
    return firststep(standP(),walkP,(t-T0)/FS)
def dronedy(t):
    q=max(0,min(7,t-2.5)); i=int(q); d=DY[i]+(DY[min(i+1,7)]-DY[i])*(q-i)
    if t>9.5: s=t-9.5; d=1.5+(-1-1.5)*math.exp(-.5*s)*math.cos(.9*s)
    return d
def land():
    o=[]
    for t in range(TD):
        f=Frame(h); f.put(drone(.8*math.sin(t*.8),max(-15,dronedy(t)))); f.put(airborne(t)); o.append(f.rgba())
    for t in range(TD,TL):
        P=landP(t); s=t-TD
        op=lambda k:fall(s-1.0-.34*k,.70,.72)
        a=max(0,(t-T0)/FS); q=lambda k:(1.2+4.2*(k/7)**1.2)*math.sin(2*math.pi*(2*(t-TF)/N-.10-.045*k))*a
        up=lambda k:-10*math.exp(-((s-1.6)/1.6)**2)*(k/7)      # sisa dorongan: ujung sayap terangkat saat badan berhenti
        wn=wing(P,OL,FL,op,lambda k:up(k)-a*(3+5*k/7)-q(k),1); wf=wing(P,OR,FR,op,lambda k:-up(k)-a*4*k/7+.7*q(k),1)
        o.append(draw(P,wn,wf,drone(.8*math.sin(t*.8)*(1-a)+a*1.4*math.sin(2*math.pi*((t-TF)/N-.1)),(1-a)*dronedy(t)+a*(1.5+1.5*math.sin(2*math.pi*((t-TF)/N+.2))))).rgba())
    return o
if __name__=='__main__':
    from view import *
    fr=walk(); sheet([fr[i] for i in (0,2,4,6,8,10,12,14)],k=8,cols=4,name='z.png',ground=74)
    sheet(land(),k=4,cols=6,name='y.png',ground=74)
