from rig import *
NAME='thor'; N=16; MS=62; G=71; CX=53.2
h=Hero(NAME,line='c')
FOOTN=Foot(heel="""
ddhd
hb..""",flat="""
dd..
hddh""",up1="""
dd..
hdd.
..dh""",up2="""
dd.
hdd
.hd
.hh""",down="""
dd.
hdd
.hd
..h""")
FOOTF=Foot(heel="""
hhdd
br..""",flat="""
hhd.
rrrr""",up1="""
hh..
bhd.
..rr""",up2="""
hh.
bhd
.hd
.rr""",down="""
hh.
bhd
.hd
..r""")
near=Strip("""
dd|dE
bd|dh
bd|dh
bd|tb
zt|tb
zz|zb
tz|zb
It|bb
It|tb
tt|z
zz|k
hh|d
hd|d""",6)
far=Strip("""
br|rr
bh|bN
bh|hb
bw|wF
FF|Fw
Fw|ww
ww|wh
w|wwh
w|wh
F|wb
h|hw
h|hd
b|hd""",6)
legN=Leg(near,FOOTN,6.9,6.9,G); legF=Leg(far,FOOTF,6.9,6.9,G)
armN=Arm(Strip("""
bm|ms
mm|sp
mm|pm
ms|sm
fg|gf
fg|gq
qg|gf
dd|hb
bd|dh
bb|dh
bu|bh
Ed|bh""",7),("""
ggf
ggq
Qgf""",1,0),6.6,5.0)
BODY=h.rows({41:(49,57),42:(49,58),43:(49,58),44:(49,58),45:(49,58),46:(49,57),47:(49,57),48:(49,57),49:(49,57),50:(49,57),51:(49,57),52:(49,57),53:(49,57),54:(49,58),55:(49,58),56:(49,58),57:(49,58),58:(49,58),59:(49,58)})
for y in range(42,60): BODY[(48,y)]='c'
for (x,y),c in list(BODY.items()):
    if c in 'aj' : BODY[(x,y)]='b'
BODY[(49,59)]='d'; BODY[(50,59)]='d'
NECKB=art("DBB\nhxD",47,40)
def headtest(x,y):
    if y<=37: return 46<=x<=61
    if y==38: return 47<=x<=57
    if y==39: return 47<=x<=57
    if y==40: return 50<=x<=57
    if y in(41,42): return (50 if y==41 else 52)<=x<=(55 if y==41 else 54)
HEAD={k:c for k,c in h.region(headtest).items() if not(c=='a' or (c in 'jyT' and k[0]<48) or (c=='y' and k[0]>57))}
FARM=h.rows({39:(58,58),40:(58,60),41:(58,61),42:(58,65),43:(58,65),44:(58,65),45:(58,66),46:(58,66),47:(58,66),48:(57,66),49:(57,67),50:(57,68),51:(57,68)})
used=set(BODY)|set(HEAD)|set(FARM)
fxa=np.load(DATA+'fx_thor.npy'); WP={}
for y in range(90):
    for x in range(110):
        c=fxa[y,x]
        if c[3]>0: WP[(x,y)]=tuple(int(v) for v in c)
        elif h.a[y,x,3] and h.inv[tuple(int(v) for v in h.a[y,x,:3])] in 'a' and (x,y) not in used and not (48<=x<=53 and 59<=y<=65): WP[(x,y)]=(182,255,251,255)
WISP=Wisps({k:c for k,c in WP.items() if c[1]>200 or c[3]>120},4)
g=Gait(N=N,a=6.6,lift=3.7,bob=1.0)
OXN,OXF=-1.0,1.0
def walkP(p):
    tw=cyc(p); bo=lambda q:-g.bobv(q); aN=-10-17*tw
    return dict(b=bo(p)+1,bh=bo(p-.06)+1,bf=bo(p-.09)+1,tw=tw,aN=(aN,aN-6-11*cyc(p,.11)),sw=50+11*cyc(p,.2),
        fx=0.7*tw,p=p,lN=legN.pose(g,p),lF=legF.pose(g,p+.5))
def hips(P): b,tw=rnd(P['b']),P['tw']; return (51.0+0.9*tw,58.5+b),(55.6-0.9*tw,58.5+b)
# --- jubah: 5 tali Verlet, udara mendorong ke belakang + ayunan badan
def capesim():
    st=[]; n=9
    for i,(ax,ay,L,wd) in enumerate([(44.0,43.0,2.35,1.00),(45.4,42.4,2.55,.80),(47.0,42.0,2.7,.60),(48.8,42.2,2.75,.42),(50.6,43.0,2.7,.26)]):
        def anchor(t,ax=ax,ay=ay):
            p=(t%N)/N; tw=cyc(p); b=-g.bobv(p)+1
            return [(ax-.7*tw,ay+b),(ax-.7*tw-1.0,ay+b+1.4)]
        def wind(t,k,i=i,wd=wd):
            ph=2*math.pi*(2*t/N)-0.75*k-0.35*i
            return (-7.6*wd+7.5*math.sin(ph)*(k/8)**1.3,-0.4+7.0*math.sin(ph+1.2)*(k/8)**1.3)
        st.append(simulate(anchor,n,L,N,sub=6,grav=0.42,drag=0.085,wind=wind,warm=N*6))
    return st
CAPE=capesim()
def cape(i):
    s=[c[i%N] for c in CAPE]; ph=(i%N)/N
    def shade(u,v,x,y):
        w=math.sin(2*math.pi*(u*2.1-0.35*v)-2*math.pi*2*ph*1.0+0.6)
        if u<0.10: return 'D' if v<0.55 else 'B'
        if v>0.93: return 'B' if w>0.2 else 'x'
        return 'x' if w>0.55 else 'o' if w<-0.62 else 'l'
    return cloth(s,shade)
def sword(f,hand,ang):
    A,B=slab(hand,ang,3,15.5,lambda t:'s' if t<7 else 'A' if t<12 else 'H',lambda t:'m' if t<7 else 'a' if t<14.5 else None)
    C,_=slab((hand[0]-1,hand[1]) if abs(math.cos(math.radians(ang)))>=.7 else (hand[0],hand[1]+1),ang,3.5,13.5,lambda t:'s' if t<6 else 'm'); A=merge(C,A)
    Hl,_=slab(hand,ang,-6,2,lambda t:'I' if t<-5 else 'z' if t<-3 else 't' if t<-1 else 'n' if t<1 else 'k')
    f.part(merge(A,Hl),noline=lambda x,y:(x,y) in B or (x-1,y) in B or (x,y+1) in B); f.put(B)
    a=math.radians(ang); gx,gy=hand[0]+math.sin(a)*2.6,hand[1]+math.cos(a)*2.6  # pelindung tangan
    f.put({(rnd(gx+math.cos(a)*k),rnd(gy-math.sin(a)*k)):c for k,c in ((-1.2,'k'),(1.4,'n'))})
def draw(P,cp=None):
    f=Frame(h); b,bh,bf,tw=rnd(P['b']),rnd(P['bh']),rnd(P['bf']),P['tw']; hipN,hipF=hips(P)
    if cp: f.part(cp)
    f.put(shift(FARM,rnd(P['fx']),bf))
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k); f.part(L)
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k); f.part(L)
    f.put(shift(BODY,0,b)); seal(f,skip=lambda x,y,c:x>=57 or c in 'amA')
    f.put(shift(HEAD,0,bh))
    sh=(45.9-.7*tw,43+b); A,el,wr=armN.draw(sh,*P['aN'])
    f.put(shift(NECKB,0,b))
    sword(f,(wr[0]+.4,wr[1]+1.4),P['sw']); f.part(A)
    return f
def walk(): 
    o=[]
    for i in range(N):
        f=draw(walkP(i/N),cape(i)); o.append(compose(WISP.at(i/N),f.rgba()))
    return o
if __name__=='__main__':
    from view import *
    fr=walk(); sheet([fr[i] for i in (0,2,4,6,8,10,12,14)],k=9,cols=4,name='z.png',ground=74)
