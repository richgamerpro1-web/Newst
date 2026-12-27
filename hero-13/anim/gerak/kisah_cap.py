"""Captain America: sinar dron berat mendorongnya sampai berlutut di balik perisai. Ia berdiri lagi, palu petir datang ke tangannya, lalu perisai dan palu bekerja bersama."""
from kisah import *
from aksi_cap import *
from aksi_cap import m
import thor as _th
from aksi_thor import PALU as _PALU,PALU_G,alat,petir,listrik,CY,CB,CD
T=236; SINAR,JATUH,UCAP,PALU_,SAMBAR,PUKUL,KENA,HANTAM,TANGKAP,PERGI=14,50,70,96,104,130,137,160,176,200
XD,YD=146,20                                        # dron berat: tempatnya melayang
PALU={q:(*_th.h.P[c],255) for q,c in _PALU.items()}
SN_=[(255,120,84),(255,196,120),(255,244,214)]          # sinar lawan: tepi, badan, inti
def cap_palu(P,sudut=None,sh=None):
    """gambar_cap dengan palu di tangan dekatnya (sudut = arah kepala palu, 180 = tegak ke atas)"""
    f=Frame(m.h); b,bh,tw=rnd(P['b']),rnd(P['bh']),P['tw']; hx=rnd(P.get('hx',0)); ln=P.get('ln',0); hN,hF=m.hips(P)
    A_,_,wf=m.armF.draw((58.6+.6*tw+ln*.9,44+b),*P['aF']); f.part(A_)
    x,y,k=P['lF']; L,_=leg_at(m.legF,hF,(m.CX+m.OXF+x,y),k); f.part(recolor(L,m.FARLEG)); x,y,k=P['lN']; L,_=leg_at(m.legN,hN,(m.CX+m.OXN+x,y),k); f.part(L)
    sN=(44.1-.8*tw+ln*.9,44+b); tg=genggaman(P)
    f.put(shift(shear(merge(m.SIDE,m.BODY),43,57,ln),0,b)); f.put(shift(m.NECK,rnd(ln),b)); f.put(shift(m.HEAD,rnd(ln)+hx,bh)); seal(f)
    if sh is not None: f.put(sh)
    else: f.put(shift(m.SHIELD,rnd(P['sx']+ln),rnd(P['sy'])))
    if sudut is not None: f.part(alat(PALU,PALU_G,tg,sudut))
    A_,_,wn=m.armN.draw(sN,*P['aN']); f.part(A_); return f
def genggaman(P):
    b=rnd(P['b']); ln=P.get('ln',0); _,w=m.armN.joints((44.1-.8*P['tw']+ln*.9,44+b),*P['aN']); a=math.radians(P['aN'][1]); return w[0]+math.sin(a)*2.6,w[1]+math.cos(a)*2.6
def kisah(S):
    st=S.st; kuda=dict(lN=(-11.0,71,'flat'),lF=(9.4,71,'flat')); tahan=pose(st,b=3.6,bh=4.2,ln=1.4,tw=-.4,aN=(-40,-8),aF=(64,92),lN=(-11.6,71,'up1'),lF=(8.6,71,'flat')); lutut=pose(st,b=10.0,bh=11.6,ln=2.6,tw=0,aN=(-14,10),aF=(52,78),lN=(-12.6,71,'up2'),lF=(8.0,71,'flat'))
    tegak=pose(st,b=.8,bh=.4,ln=0,aF=(30,62),lN=(-9.4,71,'flat'),lF=(8.0,71,'flat'))
    K=[(0,st,None),(6,pose(st,b=2.0,bh=1.4,ln=-.6,aN=(-24,0),aF=(34,66)),ease),(SINAR-3,pose(tahan,b=3.0,bh=3.4),cepat),(SINAR+1,pose(tahan,ln=.2,b=4.4,bh=5.0),cepat),(24,pose(tahan,ln=2.0,b=4.8,bh=5.4),ease),(34,pose(tahan,ln=2.6,b=6.0,bh=7.0,aF=(60,88)),ease),(43,pose(lutut,b=9.0,bh=10.2,aF=(62,90)),ease),(JATUH-1,pose(lutut,aF=(64,92)),ease),
       (JATUH+2,pose(lutut,b=11.0,bh=13.4,ln=-1.4,aF=(30,50),aN=(-34,-10)),cepat),(58,pose(lutut,b=10.6,bh=13.6,ln=2.8,aN=(10,22),aF=(30,54)),ease),(UCAP-3,pose(lutut,b=10.4,bh=13.2,ln=2.8,aN=(12,22),aF=(30,54)),ease),(UCAP+6,pose(lutut,b=10.0,bh=10.2,ln=1.6,aN=(8,20),aF=(34,58)),ease),
       (86,pose(tegak,b=5.0,bh=5.0,ln=1.8,aN=(-20,6),aF=(38,66),lN=(-11.4,71,'up1')),ease),(PALU_-3,pose(tegak,aN=(-140,-156)),ease),(PALU_,pose(tegak,b=1.6,bh=1.0,ln=-.8,aN=(-148,-166)),lin),(PALU_+3,pose(tegak,b=1.0,bh=.4,aN=(-152,-172)),ease),(SAMBAR,pose(tegak,b=.2,bh=-.8,aN=(-160,-178)),ease),(SAMBAR+12,pose(tegak,b=.4,bh=-.4,aN=(-156,-176)),ease),
       (PUKUL-9,pose(st,b=3.4,bh=3.8,ln=-1.6,tw=.8,aN=(-128,-150),aF=(40,70),**kuda),ease),(PUKUL-5,pose(st,b=2.4,bh=2.4,ln=-1.8,tw=.8,aN=(-120,-140),aF=(100,110),**kuda),ease),(PUKUL,pose(st,b=3.2,bh=3.4,ln=3.2,tw=-1.0,aN=(76,88),aF=(70,40),**kuda),berat),(PUKUL+3,pose(st,b=3.8,bh=4.2,ln=3.6,tw=-1.0,aN=(60,70),aF=(58,30),**kuda),ease),
       (HANTAM-14,pose(st,b=2.6,bh=2.6,ln=.4,aN=(-40,20),aF=(46,60),**kuda),ease),(HANTAM-8,pose(st,b=.4,bh=-.8,ln=-1.8,aN=(-150,-176),aF=(60,74),**kuda),ease),(HANTAM-4,pose(st,b=0,bh=-1.4,ln=-2.2,aN=(-160,-188),aF=(64,78),**kuda),ease),(HANTAM,pose(st,b=8.6,bh=10.0,ln=4.4,aN=(46,30),aF=(40,60),lN=(-12.4,71,'up2'),lF=(9.4,71,'flat')),berat),(HANTAM+7,pose(st,b=8.2,bh=9.4,ln=4.0,aN=(44,28),aF=(44,66),lN=(-12.4,71,'up2'),lF=(9.4,71,'flat')),ease),
       (TANGKAP-3,pose(tegak,b=2.4,bh=2.2,ln=.6,aN=(-10,16),aF=(84,100),**kuda),ease),(TANGKAP,pose(tegak,b=2.6,bh=2.2,ln=.8,aN=(-12,14),aF=(84,98),**kuda),ease),(TANGKAP+4,pose(tegak,b=3.6,bh=4.0,ln=-1.4,aN=(-20,8),aF=(46,72),**kuda),cepat),(190,pose(tegak,b=.8,bh=.2,aN=(-60,-30)),ease),(PERGI-4,pose(tegak,b=.4,bh=-.6,aN=(-140,-160)),ease),(PERGI,pose(tegak,b=.2,bh=-1.0,aN=(-156,-178)),ease),(PERGI+7,pose(tegak,b=.4,bh=-.8,aN=(-150,-170)),ease),
       (218,pose(st,b=.8,bh=.6,aN=(-40,-16),aF=(20,36)),ease),(T-1,st,ease)]
    dx=alur([(0,0,None),(SINAR,0,None),(SINAR+4,-3,cepat),(JATUH-2,-17,ease),(JATUH+4,-20,cepat),(80,-20,None),(90,-16,ease),(HANTAM-12,-14,None),(HANTAM,-8,ease),(TANGKAP,-8,None),(TANGKAP+4,-11,cepat),(TANGKAP+10,-11,None),(T-14,0,ease),(T-1,0,None)])
    def Pt(t):
        P=dict(track(K,t))
        if SINAR<=t<JATUH: a,b=getar(t,.8,4); P['ln']+=a*.5; P['b']+=b*.7; P['bh']+=b*.7
        if 56<=t<82: w=min(1,(t-56)/6,(82-t)/6); s=math.sin(2*math.pi*(t-56)/13); P['b']+=.7*s*w; P['bh']+=1.1*s*w
        return P
    P_=[Pt(t) for t in range(T)]
    psh=lambda t:(lambda q:(q[0]+dx(t),q[1]))(pusat_perisai(P_[int(t)])); tgn_=lambda t:(lambda q:(q[0]+dx(t),q[1]))(genggaman(track(K,t)))
    L0=(psh(PUKUL-1)[0]+6,46.0); D_=lambda t:(XD+2*math.sin(t*.13),YD+2.4*math.sin(t*.17))
    dk=D_(KENA); tk=psh(TANGKAP)
    def perisai(t):       # perisai yang dipalu: menembus dron, memantul tinggi di luar, lalu pulang
        if t<PUKUL: u=(t-PUKUL+4)/4; a=psh(PUKUL-5); return a[0]+(L0[0]-a[0])*u,a[1]+(L0[1]-a[1])*u-7*4*u*(1-u)
        if t<=KENA: u=(t-PUKUL)/(KENA-PUKUL); return L0[0]+(dk[0]-L0[0])*u,L0[1]+(dk[1]-L0[1])*u
        if t<KENA+12: u=(t-KENA)/12; return dk[0]+28*math.sin(math.pi*u*.5),dk[1]-46*math.sin(math.pi*u*.62)
        u=(t-KENA-12)/(TANGKAP-KENA-12); a=(dk[0]+28,dk[1]-46*math.sin(math.pi*.62)); return a[0]+(tk[0]-a[0])*u,a[1]+(tk[1]-a[1])*(u**1.3)
    terbang=lambda t:PUKUL-4<=t<TANGKAP
    def bentuk(t): k=min(1,(t-PUKUL+4)/4,(TANGKAP-t)/3); return 6+4.6*k,10-6.4*k,(-.38 if t<KENA else .5*math.cos((t-KENA)*.12))*k
    def datang(t): u=max(0,(t-(PALU_-15))/15); a=tgn_(PALU_); v=u**1.2; return -30+(a[0]+30)*v,-60+(a[1]+60)*v-16*math.sin(math.pi*v)*(1-v),180+(1-u)*1080
    def pergi(t): q=t-PERGI; a=tgn_(PERGI); return a[0]-.6*q,a[1]-3.2*q-.62*q*q,180-52*q
    pegang=lambda t:PALU_<=t<PERGI
    sud=alur([(PALU_,180,None),(SAMBAR+12,180,None),(PUKUL-9,205,ease),(PUKUL-4,214,ease),(PUKUL,96,berat),(PUKUL+4,76,ease),(HANTAM-14,120,ease),(HANTAM-6,196,ease),(HANTAM,58,berat),(HANTAM+8,60,ease),(TANGKAP,96,ease),(190,130,ease),(PERGI,180,ease)])
    deb=fx.Puffs([(t,54+dx(t)+8,72,1.1,.3,1.9,13) for t in range(SINAR+2,JATUH,4)]+[(JATUH,46-17,72,-1.4,.4,2.6,15),(JATUH,62-17,72,1.4,.4,2.6,15),(SAMBAR,46+dx(SAMBAR),72,-1.6,.4,2.4,15),(SAMBAR,64+dx(SAMBAR),72,1.6,.4,2.4,15)]+[(HANTAM+i%3,74+(-1)**i*(5+i*3),72,(-1)**i*(1.4+.25*i),.45+.1*i,2.8,18+i) for i in range(7)]+[(TANGKAP+1,60,72,1.4,.3,2.0,11)],DEBU)
    XH=74+dx(HANTAM); asap=fx.Puffs([(JATUH+1+i*2,64-19+i%3*5,52-i%2*6,.3*(-1)**i,.7,2.0,16) for i in range(6)]+[(KENA+2+i*3,D_(KENA)[0]+(-1)**i*3,YD-4,.1*(-1)**i,.7,2.2,17) for i in range(7)],[(206,206,214),(150,150,162),(98,98,112)])
    rong=Serpih(rongsok(KENA,*D_(KENA),13,7,1.0,umur=(22,32))+rongsok(HANTAM+8,XD,58,17,12,1.3)); 
    sp=[fx.Sparks(20,18,L0[0]+4,L0[1],3.8,-20,70,[PUTIH,CY,CB],(7,15),.14,PUKUL,.94,1,73),fx.Sparks(22,18,*D_(KENA),3.4,20,90,[JT,AK,CY],(7,15),.16,KENA,.94,1,73),fx.Sparks(24,24,XH,70,4.2,-90,70,[PUTIH,CY,CB],(8,18),.20,HANTAM,.94,2,73),fx.Sparks(26,10,tk[0]+4,tk[1],2.4,-30,80,[PUTIH,AB],(6,11),.14,TANGKAP,.94,1)]
    def dron_(t):       # -> tempat, miring, hidup
        x,y=D_(t); u=min(1,t/13); y=-66+(y+66)*(1-(1-u)**2.2)
        if t>=KENA: q=t-KENA; x+=3*(1-math.exp(-q*.3)); y+=q*.55+.030*q*q; return x,min(60,y),5*math.sin(q*.5)*min(1,q/8)
        return x,y,1.2*math.sin(t*.2)
    fr=[]
    for t in range(T):
        P=tanah(m,hidup(P_[t],t,.7*min(1,t/8,max(0,(T-9-t)/9)),20) if not(SINAR<=t<84) else P_[t]); X=dx(t); un={}; ov={}; gg=genggaman(P); hx,hy=gg[0]+X,gg[1]
        if 1<=t<HANTAM+8:                       # dron berat
            x,y,mi=dron_(t); isi=min(1,max(0,(t-6)/8)) if t<JATUH else 0; dron_besar(un if t<KENA else ov,x,y,t if t<KENA else t//3,JG if t<KENA or t%5<2 else B0,JT if t<KENA else B1,mi)
            if 6<=t<SINAR: k=(t-6)/(SINAR-6); fx.tarik(ov,t,x-2,y+2,3,int(6+10*k),2,20-6*k,SN_[1],8); fx.disc(ov,x-1,y+2,1+3*k,A(SN_[2]))
        if SINAR<=t<JATUH:                      # sinarnya terbelah di muka perisai
            k=min(1,(t-SINAR+1)/3,(JATUH-t)/3); x,y,_=dron_(t); sx,sy=psh(t); sx+=6; L=math.hypot(sx-x,sy-y); dxn,dyn=(sx-x)/L,(sy-y)/L; u=min(1,(t-SINAR+1)/2)
            for i2 in range(int(L*u*2)):
                i=i2*.5; w=(2.6+.5*math.sin(i*.5-t*1.9))*k
                for j2 in range(-int(w*2+3),int(w*2+3)+1):
                    j=j2*.5; q=(rnd(x+dxn*i-dyn*j),rnd(y+2+dyn*i+dxn*j)); a=abs(j)
                    if a<=w*.42: ov[q]=A(SN_[2])
                    elif a<=w: ov.setdefault(q,A(SN_[1],245))
                    elif a<=w+1.4: un.setdefault(q,A(SN_[0],150))
            if u>=1:
                kilat(ov,sx,sy,int(7+3*math.sin(t*2.1)),SN_[2]); R=fx.random.Random(t)
                for i in range(7):              # percikan sinar yang dibelokkan perisai
                    a=math.radians(-150+i*42+R.uniform(-9,9)); L2=R.uniform(12,24)*k; [ov.setdefault((rnd(sx+math.cos(a)*(4+j)),min(72,rnd(sy+math.sin(a)*(4+j)*.9))),A(SN_[2] if j<L2*.4 else SN_[1] if j<L2*.75 else SN_[0],235*(1-j/L2))) for j in range(int(L2)) if math.cos(a)*(4+j)>-7]
                fx.ring(ov,sx-3,sy,8+1.2*math.sin(t*1.3),11.5+1.2*math.sin(t*1.3),A(PT,210),-78,78)
        if JATUH-1<=t<JATUH+3: x,y=psh(JATUH-2); kilat(ov,x+6,y,[13,10,6,3][t-JATUH+1],SN_[2])
        if JATUH<=t<JATUH+11: u=(t-JATUH)/11; x,y=psh(JATUH-2); lingkar(ov,x+5,y,6+26*(1-(1-u)**2),A(SN_[1],230*(1-u)),2 if u<.3 else 1)
        # palu
        if PALU_-15<=t<PALU_:
            x,y,a=datang(t); pita(un,lambda q:datang(max(PALU_-15,q))[:2],t,5,[(-3,CD),(-1,CB),(0,PUTIH),(1,CY),(3,CD)],230); tempel(ov,{q:c[:3] for q,c in alat(PALU,(6,5),(0,0),a).items()},x,y); listrik(ov,x,y,11,t,2,9)
        if PALU_<=t<PALU_+3: kilat(ov,hx,hy-4,[10,7,4][t-PALU_],CY)
        if SAMBAR-1<=t<SAMBAR+9:
            for i in range(3 if t<SAMBAR+4 else 1): petir(un if i else ov,hx-6+i*9,-73,hx,hy-12,t*7+i*3,5,1,2 if i==0 and t<SAMBAR+3 else 1)
        if SAMBAR<=t<SAMBAR+3: fx.disc(un,hx,hy-10,[13,10,7][t-SAMBAR],A(CY,[150,110,70][t-SAMBAR]))
        if SAMBAR<=t<SAMBAR+13: u=(t-SAMBAR)/13; fx.shock(un,54+X,72,8+40*(1-(1-u)**2),CY,235*(1-u)); fx.shock(un,54+X,72,5+28*(1-(1-u)**2),CB,200*(1-u),gap=5,seed=4)
        if pegang(t):
            a=math.radians(sud(t)); kx,ky=hx+math.sin(a)*10,hy+math.cos(a)*10
            if t>=SAMBAR and t<PERGI-2: listrik(ov,kx,ky,9 if t<HANTAM+4 else 7,t,3 if t<HANTAM+4 else 1,3)
            if SAMBAR<=t<PUKUL-4 and t%2==0: R=fx.random.Random(t); x0,y0=50+X+R.uniform(-8,10),R.uniform(34,66); fx.drawbolt(ov,fx.bolt(x0,y0,x0+R.uniform(-9,9),y0+R.uniform(-9,9),t,2,4),A(CY,220))          # petir menjalar di badannya
            if PUKUL-4<=t<=PUKUL+2 or HANTAM-4<=t<=HANTAM+2: pita(un,lambda q:(lambda g_,s_:(g_[0]+math.sin(s_)*10,g_[1]+math.cos(s_)*10))(tgn_(q),math.radians(sud(q))),t,3.5,[(-3,CD),(-1,CB),(0,PUTIH),(1,CY),(3,CD)],230)
        if PERGI<=t<PERGI+11:
            x,y,a=pergi(t); pita(un,lambda q:pergi(max(PERGI,q))[:2],t,4,[(-2,CD),(0,PUTIH),(1,CY)],220); tempel(ov,{q:c[:3] for q,c in alat(PALU,(6,5),(0,0),a).items()},x,y) if y>-88 else None
            if t<PERGI+3: kilat(ov,hx,hy-4,[7,5,3][t-PERGI],CY)
        # perisai yang dipalu
        if PUKUL<=t<PUKUL+4: kilat(ov,L0[0],L0[1],[14,11,7,3][t-PUKUL],CY)
        if PUKUL<=t<PUKUL+11: u=(t-PUKUL)/11; r=6+26*(1-(1-u)**2); lingkar(ov,L0[0]+4,L0[1],r*.6,A(PT,235*(1-u)),2 if u<.3 else 1,rasio=1.7); lingkar(ov,L0[0]+2,L0[1],r*.4,A(CY,210*(1-u)),1,rasio=1.7); fx.shock(un,56+X,72,r*1.3,CY,200*(1-u))
        if terbang(t):
            x,y=perisai(t); rx,ry,k=bentuk(t)
            if -72<y:
                if t>=PUKUL: pita(un,lambda q:perisai(max(PUKUL,q)),t,3.5 if t<KENA else 2.5,[(-4,CD),(-2,CB),(0,PUTIH),(2,CB),(4,CD)] if t<KENA+6 else [(-2,MT),(0,PT),(2,MT)],210); listrik(ov,x,y,12,t,2 if t<KENA+6 else 0,5)
                cakram(ov,x,y,rx,ry,k,t*1.15)
        if KENA<=t<KENA+5: kilat(ov,*D_(KENA),[14,12,8,5,2][t-KENA],PUTIH)
        ledakan(ov,un,t-KENA,*D_(KENA),.7,73,6,ombak=False)
        if TANGKAP<=t<TANGKAP+3: kilat(ov,tk[0]+3,tk[1],[8,5,3][t-TANGKAP],PT)
        # hantaman: petir merambat di lantai sampai dron yang jatuh
        q=t-HANTAM
        if 0<=q<4: kilat(ov,XH,69,[15,12,8,4][q],CY)
        if 0<=q<18: u=q/18; fx.shock(un,XH,72,8+44*(1-(1-u)**2),PUTIH,245*(1-u)); fx.shock(un,XH,72,5+30*(1-(1-u)**2),CY,210*(1-u)); fx.shock(un,XH,72,4+20*(1-(1-u)**2),CB,190*(1-u),gap=5,seed=6)
        if 0<=q<13:
            ujung_=XH+(XD-XH)*min(1,(q+1)/6); al=min(1,(13-q)/5)
            for j in range(2): fx.drawbolt(ov if j==0 else un,fx.bolt(XH,71,ujung_,70-j*3,t//2*5+j,3.2),A(PUTIH if j==0 else CY,240*al),A(CB,130*al) if j==0 else None)
            for j in range(4): x=XH+(ujung_-XH)*(j+.6)/4; fx.drawbolt(ov,fx.bolt(x,71,x+4*math.sin(t+j),71-(14-q)*(.6+.25*j),t//2+j,2.4,4),A(CY,220*al))
            if q>=5: listrik(ov,XD,dron_(t)[1],14,t,3,7)
        ledakan(ov,un,t-HANTAM-8,XD,60,1.25,73,11)
        for s,o in ((deb,un),(asap,un),(rong,ov)):
            for z,c in s.at(t).items(): o.setdefault(z,c)
        for s in sp:
            for z,c in s.at(t).items(): ov.setdefault(z,c)
        f=cap_palu(genggam(P),sud(t) if pegang(t) else None,{} if terbang(t) else None); fr.append(stage(f,un,ov,X,0))
    S.add('kisah',fr,saat=dict(ucap=60,kena=SINAR+1,jatuh=JATUH,sambar=SAMBAR,pukul=PUKUL,tembus=KENA,hantam=HANTAM,ledak=HANTAM+8,tangkap=TANGKAP))
    pudar_tepi(S)
if __name__=='__main__': S=Aksi('cap'); kisah(S); periksa(S)
