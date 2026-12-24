from cape import *
NAME='doctor-strange'; N=16; MS=66; G=71; CX=54.4
h=Hero(NAME)
FOOT=Foot(heel="""
eede
ea...""",flat="""
ee..
aeed""",up1="""
ee..
eed.
..ed""",up2="""
ee.
eed
.ee
.ed""",down="""
ee.
eed
.ee
..e""")
near=Strip("""
de|eed
de|eed
de|eed
ee|eed
ee|eed
ee|ed
ee|ed
ae|ed
ee|ed
ee|d
ee|ed
ae|d
ee|d
ee|d""",7)
FARC={'d':'e'}
legN=Leg(near,FOOT,7.0,7.0,G); legF=legN
HN=[(28,("""
ih.
iih
hij
.h.""",1,0)),(999,("""
.ii.
hiih
.hij""",0,1))]
armN=Arm(Strip("""
.d|e
de|ee
de|ee
de|ee
de|ee
dd|ee
ee|e
ee|ae
ee|e
df|d
fd|f""",6),HN,5.4,5.0)
armF=armN
FARM={'d':'e','f':'d','i':'h','h':'j'}
# --- kepala persis; versi jalan: wajah menoleh 1px ke arah jalan (pixel yang sama)
def lx(y): return {23:53,24:50,25:50,26:47,27:47,28:48,29:47,30:47,31:48,32:48,33:48,34:48,35:48,36:48,37:49,38:50,39:51,40:51}.get(y)
def rx(y): return {23:57,24:59,25:59,26:59,27:60,28:61,29:61,30:61,31:61,32:61,33:61,34:61,35:61,36:61,37:60,38:59,39:58,40:58}.get(y)
HEAD=h.region(lambda x,y: 23<=y<=40 and lx(y)<=x<=rx(y))
TURN={}
for (x,y),c in HEAD.items():
    if y<33: TURN[(x,y)]=c; continue
    if y<=36:
        TURN.setdefault((x,y),c)
        if 51<=x<=57: TURN[(x+1,y)]=c
    else: TURN[(x+1,y)]=c
for y in range(33,37): TURN[(51,y)]='h' if y!=35 else 'j'
for y in range(37,41): TURN[(lx(y),y)]='a'
COLL=h.region(lambda x,y: 28<=y<=42 and ((x>=y+9 and x<=50) or (x<=100-y and x>=59)) and (x,y) not in HEAD)
COLL={k:c for k,c in COLL.items() if not(k[1]>=41 and 50<=k[0]<=59)}
TORSO=art("""
.gpqdeeeedqpg.
.bqpfehhefpqb.
eebbbfdeedfbbbe
eefdndffdndfee.
eefdfnffnfdfee.
.edffnffnffde..
.eddfaaaafdde..
.eddfastafdde..
..eddatsaddee..
..eedfaafddee..
..aadddddddmmm.
..afddeeddfaaam
..eddddeefddfe.""",48,41)
TORSO={(x if y!=43 else x-1,y):c for (x,y),c in TORSO.items()}
g=Gait(N=N,a=6.3,lift=3.3,bob=0.9)
OXN,OXF=-0.5,0.5
def walkP(p):
    tw=cyc(p); bo=lambda q:-g.bobv(q); aN=-9-17*tw; aF=9+17*cyc(p,.02)
    return dict(b=bo(p)+1,bh=bo(p-.06)+1,tw=tw,aN=(aN,aN+14-11*cyc(p,.11)),aF=(aF,aF+18+10*cyc(p,.11)),
        lN=legN.pose(g,p),lF=legF.pose(g,p+.5),turn=1,fr=0,skx=-1.0+1.0*cyc(2*p,.30),skn=1.5*cyc(p,.06),skl=bo(p-.12))
def hips(P): b,tw=rnd(P['b']),P['tw']; return (52.8+0.7*tw,57.5+b),(56.4-0.7*tw,57.5+b)
def skirt(P):
    """rok jubah biru: terbelah di depan, sisi-sisinya berkibar mengikuti langkah & hembusan"""
    b=rnd(P['b']); sx,sn,sl=P['skx'],P['skn'],P['skl']*0.8
    def st(x0,x1,L,k): 
        o=[]
        for i in range(5):
            v=i/4; o.append((x0+(x1-x0)*v**1.15+k*v*v,53+b+L*v-(0.8 if i==4 else 0)*0))
        return o
    Lt=cloth([st(50.0,44.0+sn*.4,8.2-sl,sx*1.6),st(51.6,47.4+sn*.7,9.0-sl*.6,sx*1.3),st(53.4,50.6+sn,8.8,sx)],lambda u,v,x,y:'d' if u<.10 else 'f' if u<.30 else 'd' if u<.45 else 'f' if u<.66 else 'd')
    Rt=cloth([st(56.2,57.4-sn,8.8,sx*.6),st(58.0,61.0-sn*.7,9.0-sl*.5,sx*.7),st(59.8,64.2-sn*.4,7.8-sl,sx*.8)],lambda u,v,x,y:'d' if u<.22 else 'f' if u<.44 else 'd' if u<.58 else 'f' if u<.92 else 'd')
    Mid=cloth([st(52.6,51.8,6.8,sx*.5),st(56.8,57.0,6.8,sx*.5)],lambda u,v,x,y:'e' if u<.2 else 'd' if u<.42 else 'e' if u<.6 else 'd' if u<.85 else 'e')
    return Lt,Rt,Mid
def draw(P,cp=None,exactarms=False):
    f=Frame(h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']; hipN,hipF=hips(P)
    if cp: f.part(cp); lay=f.n
    A,_,_=armF.draw((60.6+.5*tw,44.6+b),*P['aF']); fr=P.get('fr',0)>.5
    if not fr: f.part(recolor(A,FARM))
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k); f.part(recolor(L,FARC))
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k); f.part(L)
    Lt,Rt,Mid=skirt(P); f.part(Mid); f.part(Rt); f.part(Lt)
    f.part(shift(TORSO,0,b)); f.put(shift(COLL,0,b)); seal(f)
    f.put(shift(TURN if P['turn']>.5 else HEAD,0,bh)); seal(f)
    if fr: f.part(A)
    A,_,_=armN.draw((48.6-.6*tw,44.6+b),*P['aN']); f.part(A)
    if cp: specks(f,lay,4)
    return f
# ---------- Jubah Levitasi: 10 tali. Saat melayang terbentang seperti sayap, setelah mendarat jatuh oleh gravitasi
SP=[]
for rx_,ry_,L,wf in [(55.4,41.4,23,1.0),(56.6,41.0,24.5,.88),(58.0,40.8,25,.76),(60.0,40.8,25.5,.66),(62.6,41.0,25.5,.58),(66.2,41.0,25.5,.50),(68.8,40.8,25.5,.43),(69.4,40.8,25,.40),(69.9,41.0,24.5,.38),(70.3,41.4,23,.36)]:
    SP.append(dict(rx=rx_-10,ry=ry_,L=L,wf=wf,gap=5.0,seg=(lambda L:(lambda t:L/8))(L)))
def shade(u,v,x,y):
    if u<.05 or u>.96: return 'b'
    for lim,c in ((.13,'c'),(.155,'g'),(.31,'b'),(.40,'c'),(.425,'g'),(.57,'b'),(.66,'c'),(.685,'g'),(.82,'b'),(.92,'c')):
        if u<lim: return c
    return 'b'
def anc(i,P): return SP[i]['rx']-.6*P['tw'],SP[i]['ry']+P['b']
def _ww(i,k,t):
    ph=2*math.pi*(2*t/N)-0.62*k-0.22*i; wf=SP[i]['wf']; q=k/8
    return (-6.2*wf*(.10+.90*q)+8.5*math.sin(ph)*q**1.3,-0.2+8.0*math.sin(ph+1.2)*q**1.3)
WC=simcape(SP,lambda i,t:anc(i,walkP((t%N)/N)),_ww,N,warm=N*5,floor=72,mingap=2.0)
def walk(): return [draw(walkP(i/N),cloth(WC[i],shade)).rgba() for i in range(N)]
# ---------- turun
ORIG=h.region(lambda x,y:True)
FXA=np.load(DATA+'fx_doctor-strange.npy')
FX={(x,y):tuple(int(v) for v in FXA[y,x]) for y in range(90) for x in range(110) if FXA[y,x,3]>0}
def ring(t,dy,k):
    o={}
    for (x,y),c in FX.items():
        th=math.atan2(y-46,x-54.5); a=k*(0.78+0.22*math.cos(3*th-0.9*t)); o[(x,y+dy)]=(c[0],c[1],c[2],int(c[3]*a))
    return o
TD=8; T0=18; TF=T0+FS; TL=TF+N
DY=[-14,-14,-13,-12,-10,-7,-4,-1]
def airborne(t):
    dy=DY[t]; v=max(0,(DY[min(t+1,7)]-DY[max(t-1,0)])/2); o={}
    amp=1.1*v; wob=0.6*math.sin(1.1*t)
    for (x,y),c in ORIG.items():
        d=max(0,(40-x)/17,(x-69)/17); k=rnd(-(amp+0.4)*min(1,d)**1.2-wob*min(1,d)); o[(x,y+dy+k)]=c
    return o
def standP(): return dict(b=0,bh=0,tw=0,aN=(-10,2),aF=(10,16),lN=(-3.0,71,'flat'),lF=(3.0,71,'flat'),turn=0,fr=0,skx=-.2,skn=0,skl=0)
E1=dict(standP(),aN=(-24,78),aF=(24,-78),fr=1)
LAND=[(8,{**E1,'b':1.0,'bh':.4},None),(10,{**E1,'b':3.2,'bh':3.6,'skl':1.5},ease),(12,{**E1,'b':1.4,'bh':1.8,'aN':(-24,50),'aF':(24,-40),'skl':-.6},ease),(14,{**standP(),'b':-.4,'bh':-.2,'aN':(-20,0),'aF':(20,12),'fr':0},ease),(17,standP(),ease),(18,{**standP(),'turn':1},ease)]
def landP(t):
    if t<=T0: return track(LAND,max(8,t))
    if t<TF: return firststep({**standP(),'turn':1},walkP,(t-T0)/FS)
    return walkP(((t-TF)%N)/N)
def initwing():
    """bentuk awal tali = sayap jubah pada sprite asli"""
    L=[[(55.4,41.4),(51,34),(46,34.5),(42,35.5),(38.5,37.5),(35,38.5),(33.4,40.5),(33.2,43),(33.6,45.2)],
       [(56.6,41),(53,36.5),(49,36.5),(45.6,38),(42.5,40),(41.5,41.5),(41.6,42.6),(42.4,43.6),(43.4,44.6)],
       [(58,40.8),(55.5,38.5),(53,39.5),(51,41),(50,42),(49.4,43),(48.8,43.8),(48.4,44.4),(48.2,45)],
       [(60,40.8),(59.5,42),(59,43.2),(58.8,44.4),(58.8,46),(59,48),(59.4,50),(59.8,52),(60,54)],
       [(62.6,41)]+[(62.6,41+2*k) for k in range(1,9)]]
    R=[[(129-x,y) for x,y in s] for s in reversed(L)]
    return [[(x-10,y+0.6) for x,y in s] for s in L+R]
T1=10   # frame (dihitung dari TD) mulai melangkah
RS=rest(10,9,27,[sp['L'] for sp in SP])
def landsim():
    A=drape(initwing(),RS,lambda i,t:anc(i,landP(t+TD)),T1+1,lag=.42,w=.66,z=.66,side=lambda i:.10*abs(i-4.5))
    def wind(i,k,t):
        a=min(1,(t+1)/FS); q=_ww(i,k,t+TD+T1-TF); return q[0]*a,q[1]*a
    B=simcape(SP,lambda i,t:anc(i,landP(t+TD+T1)),wind,TL-TD-T1,init=A[T1],floor=72,mingap=2.0)
    return melt(A[:T1]+B,WC,TF-TD,13)
def land():
    o=[]; LC=landsim()
    for t in range(TD):
        f=Frame(h); f.put(airborne(t)); o.append(compose(ring(t,DY[t],1-0.10*max(0,t-3)),f.rgba()))
    for t in range(TD,TL):
        k=max(0,.6-.14*(t-TD+1)); o.append(compose(ring(t,0,k) if k>0 else {},draw(landP(t),cloth(LC[t-TD],shade)).rgba()))
    return o
if __name__=='__main__':
    from view import *
    fr=walk(); sheet([fr[i] for i in (0,2,4,6,8,10,12,14)],k=10,cols=4,name='z.png',ground=74)
    sheet(land(),k=4,cols=6,name='y.png',ground=74)
