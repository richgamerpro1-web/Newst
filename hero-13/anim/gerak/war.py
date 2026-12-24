from cape import *
NAME='war-machine'; N=16; MS=66; G=71; CX=52.2; HX,HY=-17,-13
h=Hero(NAME)
FOOT=Foot(heel="""
cbdde
cb...""",flat="""
cbde.
gcbbb""",up1="""
cb...
cbde.
..cbb""",up2="""
cb..
cbd.
.cbd
..bb""",down="""
cb..
cbd.
.cbd
...b""")
near=Strip("""
jd|lde
jd|lde
ed|lde
ed|dle
jd|dld
gj|ddj
gg|jjd
cb|ldd
cb|bld
gc|bld
gc|bdd
gc|bdb
gc|bd
gc|be
gc|be""",7)
FARC={'d':'e','l':'d','e':'b','b':'c','c':'g','j':'g'}
legN=Leg(near,FOOT,7.5,7.5,G); legF=legN
HN=[(28,("""
bbc.
gbcb
gcbg
.cg.""",1,0)),(999,("""
.cbb
gbcb
gcbg
.gc.""",0,1))]
armN=Arm(Strip("""
.b|d
bb|de
bd|le
bb|de
cb|be
gc|c
ed|l
cd|le
cd|de
cb|de
cb|be
gc|b""",6),HN,5.8,5.2)
armF=armN
FARM={'d':'e','l':'d','e':'b','b':'c','c':'g'}
LX={44:(67,71),45:(65,73),46:(65,74),47:(64,74),48:(64,75),49:(64,75),50:(64,75),51:(64,75),52:(64,75),53:(65,74),54:(65,74),55:(66,73),56:(66,73),57:(67,72)}
HEAD=h.rows(LX); HEAD[(64,49)]=HEAD[(65,49)]='g'; HEAD[(64,50)]='g'
HEAD.update({(65,44):'e',(66,44):'e'})          # puncak helm yang di aset tertutup laras
HEAD=shift(HEAD,HX,HY)
GUN=shift(h.region(lambda x,y: y<=43 or (y<=45 and x<=64) or (y==46 and x<=63)),HX,HY)
TORSO=art("""
.bdb.gggg..
bdlb.cggcb.
bddbbccccbd
bbbbbbpbbbd
cbbbbbpbbde
cbbblvybbd.
gcbleyvebd.
.gcdeemedc.
.gcbddmdb..
..gcbemeb..
..gcbemeb..
.ecbbcmcbe.
.dbbccgcbd.
.dlbcggcde.
.bdbcggcdb.""",47,42)
g=Gait(N=N,a=6.6,lift=3.4,bob=1.0)
OXN,OXF=-0.6,0.6
def walkP(p):
    tw=cyc(p); bo=lambda q:-g.bobv(q); aN=-8-20*tw; aF=7+20*cyc(p,.02)
    return dict(b=bo(p)+1,bh=bo(p-.06)+1,ln=0.0,tw=tw,aN=(aN,aN+18-12*cyc(p,.11)),aF=(aF,aF+20+11*cyc(p,.11)),lN=legN.pose(g,p),lF=legF.pose(g,p+.5),
        gx=0.35*cyc(2*p,.35)-.2,gy=(bo(p-.13)+1)*1.5)
def hips(P): b,tw=rnd(P['b']),P['tw']; return (50.8+0.9*tw,57+b),(54.2-0.9*tw,57+b)
def gunpart(P):
    """meriam bahu: laras persis aset + tiang ke punggung; gerakannya telat dari badan"""
    b=rnd(P['b']); ln=P['ln']; dx,dy=rnd(ln+P['gx']),rnd(P['gy'])
    o={}; x0,y0=45+dx,33+dy; x1,y1=46+ln*.8,43+b; n=int(max(1,y1-y0))
    for i in range(n+1):
        u=i/n; x=rnd(x0+(x1-x0)*u*u); y=rnd(y0+i)
        o[(x-1,y)]='e' if i in (3,7) else 'b'; o[(x,y)]='c'
    return o,shift(GUN,dx,dy)
def draw(P,flames=None):
    f=Frame(h); b,bh,tw,ln=rnd(P['b']),rnd(P['bh']),P['tw'],P['ln']; hipN,hipF=hips(P)
    if flames: f.put(flames)
    A,_,_=armF.draw((57.2+ln*.85+.5*tw,46+b),*P['aF']); f.part(recolor(A,FARM))
    x,y,k=P['lF']; L,_=leg_at(legF,hipF,(CX+OXF+x,y),k); f.part(recolor(L,FARC))
    x,y,k=P['lN']; L,_=leg_at(legN,hipN,(CX+OXN+x,y),k); f.part(L)
    post,gun=gunpart(P); f.part(post)
    f.part(shift(shear(TORSO,44,56,ln),0,b))
    f.part(shift(HEAD,rnd(ln),bh)); f.put(gun)
    A,_,_=armN.draw((46.8+ln*.85-.7*tw,45+b),*P['aN']); f.part(A)
    return f
def walk(): return [draw(walkP(i/N)).rgba() for i in range(N)]
# ---------- api roket: inti kuning, lidah oranye, tepi asap (warna api asli dari aset)
def flame(o,org,ang,L,t,w0=2.7,floor=None):
    a=math.radians(ang); d=(math.sin(a),math.cos(a)); nrm=(d[1],-d[0]); s=0.0
    while s<=L:
        u=s/L; w=w0*(1-u)**.62*(1+.16*math.sin(2.3*t+.9*s)); m=.7*math.sin(1.9*t+.6*s)*u; q=-w-1.1
        while q<=w+1.1:
            x,y=rnd(org[0]+d[0]*s+nrm[0]*(q+m)),rnd(org[1]+d[1]*s+nrm[1]*(q+m)); r=abs(q)/max(w,.01); k=(x,y)
            if floor is None or y<=floor:
                if s<1.4 and r<=1: c='o' if r>.5 else 'w'
                elif r<=.45 and u<.70: c='i'
                elif r<=.92 and u<.93: c='n' if (x+y+t)%3 else 'k'
                elif r<=1 or u>=.93: c='t'
                else: c=('f','h','s',None)[(x*3+y*5+t)%4]
                if c and (k not in o or 'ihnktows'.find(o[k])<0 or (c in 'i' ) or (o[k] in 'fhs' and c not in 'fhs')): o[k]=c
            q+=.5
        s+=.5
def splash(o,x0,k,t):
    """semburan api yang mental di tanah"""
    for sd in (-1,1):
        for i in range(int(k)):
            x=rnd(x0+sd*(2+i)); y=72-(1 if i>k*.35 and (i+t)%2 else 0)
            o[(x,y)]='i' if i<k*.4 else 'n' if i<k*.7 else 't'
            if i<k*.5: o[(x,y-1)]='n'
def dust(t):
    """debu pendaratan: melebar, naik pelan, memudar"""
    o={}
    if t<0 or t>7: return o
    col={'a':h.P['f'],'b':h.P['h'],'c':h.P['s']}
    for sd in (-1,1):
        for j,(vx,vy,r0,dl) in enumerate(((2.6,.25,2.2,0),(1.9,.55,1.9,.4),(3.3,.12,1.6,.2),(1.2,.75,1.5,.9))):
            q=t-dl
            if q<0: continue
            cx=CX+sd*(6+vx*(1-math.exp(-.45*q))/.45); cy=71.5-vy*(1-math.exp(-.4*q))/.4-.5*j%2; r=r0*(1+.16*q)*(1-q/9)
            al=int(235*max(0,1-q/7.2)**1.1)
            for x in range(int(cx-r)-1,int(cx+r)+2):
                for y in range(int(cy-r)-1,int(cy+r)+2):
                    dd=math.hypot(x-cx,(y-cy)*1.15)
                    if dd<=r and y<=73 and ((x+y)%2==0 or dd<r*.7-.12*q):
                        c=col['c'] if (y-cy)<-.25*r else col['a'] if (y-cy)<.4*r else col['b']; o[(x,y)]=(*c,al)
    return o
# ---------- turun
FC=set('fhikntsoqruwxzAy')
ALL=h.region(lambda x,y:True)
BODYBOX=lambda x,y: (x>=49 and y<=63) or (x>=52 and y<=66 and not(y>=66 and x<=59))
def orig(dx,dy,t):
    """sprite asli persis; hanya lidah api yang berkedip"""
    o={}
    for (x,y),c in ALL.items():
        fl=c in 'iknt' and not BODYBOX(x,y)
        if fl and t%2:
            if c=='t': continue
            c={'i':'i','k':'n','n':'k'}[c]
        o[(x+dx,y+dy)]=c
    if t%2:      # lidah api memanjang 1px searah semburan
        for (x,y),c in ALL.items():
            if c=='t' and not BODYBOX(x,y): o.setdefault((x+dx-1,y+dy+1),'t'); o.setdefault((x+dx,y+dy),'k')
    return o
def standP(): return dict(b=0,bh=0,ln=0,tw=0,aN=(-9,6),aF=(9,20),lN=(-4.2,71,'flat'),lF=(4.2,71,'flat'),gx=0,gy=0)
K4=dict(b=-11,bh=-11,ln=8,tw=0,aN=(-66,-62),aF=(30,96),lN=(-10.6,57.5,'down'),lF=(-4.4,60,'down'),gx=0,gy=-11)
LAND=[(4,K4,None),
 (5,{**K4,'b':-10.4,'bh':-10.6,'ln':5.6,'aN':(-50,-50),'aF':(34,84),'lN':(-7.2,60,'down'),'lF':(-1.0,62,'down'),'gy':-11.2},lambda u:u),
 (6,{**K4,'b':-8.6,'bh':-8.8,'ln':2.8,'aN':(-40,-34),'aF':(36,62),'lN':(-4.6,62.5,'down'),'lF':(2.2,63,'down'),'gy':-10},lambda u:u),
 (7,{**K4,'b':-5.4,'bh':-5.8,'ln':.6,'aN':(-36,-24),'aF':(34,44),'lN':(-4.0,65.6,'up1'),'lF':(3.8,66,'up1'),'gy':-7.2},lambda u:u),
 (8,{**K4,'b':-1.6,'bh':-2.2,'ln':0,'aN':(-38,-22),'aF':(36,40),'lN':(-4.2,69.6,'flat'),'lF':(4.2,69.6,'flat'),'gy':-3.6},lambda u:u),
 (9,{**standP(),'b':2.4,'bh':1.8,'ln':.6,'aN':(-34,-10),'aF':(32,34),'lN':(-4.2,71,'flat'),'lF':(4.2,71,'flat'),'gy':1.0},lambda u:u),
 (10,{**standP(),'b':4.8,'bh':5.2,'ln':1.4,'aN':(-24,10),'aF':(24,44),'lN':(-4.2,71,'flat'),'lF':(4.2,71,'flat'),'gy':5.4},ease),
 (11,{**standP(),'b':4.6,'bh':5.2,'ln':1.4,'aN':(-20,16),'aF':(22,46),'lN':(-4.2,71,'flat'),'lF':(4.2,71,'flat'),'gy':6.4},ease),
 (14,{**standP(),'b':.2,'bh':.4,'ln':.2,'aN':(-13,2),'aF':(12,20),'lN':(-4.2,71,'flat'),'lF':(4.2,71,'flat'),'gy':-1.6},ease),
 (15,{**standP(),'b':-.4,'bh':-.2,'gy':-.9},ease),(17,standP(),ease)]
T0=17; TF=T0+FS; TL=TF
def landP(t):
    if t<=T0: return track(LAND,t)
    return firststep(standP(),walkP,(t-T0)/FS)
FL={4:(9.5,-46,-40,8),5:(11,-30,-24,7.5),6:(12.5,-12,-6,6.5),7:(10,-4,2,5),8:(4.5,-2,2,3)}   # panjang api kaki, sudut dekat/jauh, api telapak tangan
def rocket(P,t):
    L,an,af,lp=FL[t]; o={}; hipN,hipF=hips(P)
    for (x,y,k),off,an_ in ((P['lF'],OXF,af),(P['lN'],OXN,an)):
        a=math.radians(an_); flame(o,(CX+off+x+.6+math.sin(a)*1.5,y+1+math.cos(a)*1.5),an_,L,t,floor=72)
    _,wr=armN.joints((46.8+P['ln']*.85,45+rnd(P['b'])),*P['aN']); a=math.radians(P['aN'][1]); flame(o,(wr[0]+math.sin(a)*3,wr[1]+math.cos(a)*3),P['aN'][1],lp,t+1,w0=2.1)
    if t==7: splash(o,CX-3.4,3,t); splash(o,CX+4.4,3,t)
    if t==8: splash(o,CX-3.6,6,t); splash(o,CX+4.8,6,t)
    return o
OF=[(-12,-22),(-10,-23),(-9,-24),(-9,-24)]
def land():
    o=[]
    for t in range(4):
        f=Frame(h); f.put(orig(*OF[t],t)); o.append(f.rgba())
    for t in range(4,TL):
        P=landP(t); fr=draw(P,rocket(P,t) if t in FL else None).rgba(); o.append(compose(dust(t-9),fr) if 9<=t<=16 else fr)   # debu di belakang badan: pixel sepatu tetap utuh
    return o
if __name__=='__main__':
    from view import *
    fr=walk(); sheet([fr[i] for i in (0,2,4,6,8,10,12,14)],k=10,cols=4,name='z.png',ground=74)
    sheet(land(),k=5,cols=6,name='y.png',ground=74)
