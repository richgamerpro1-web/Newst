"""Iron Man memakai zirah nanonya: zirah lama terserap ke reaktor, reaktornya diketuk dua kali, logam nano mengalir ke seluruh badan,
telapaknya menyala, helmnya tumbuh dari tengkuk, topengnya menutup, lalu ia mengangkat diri dengan pendorongnya dan mendarat.

Badan tampak depannya dari zirah_iron.py; berlutut dan bangkitnya dari sheet gerak dan lembar yang sudah dipakai adegan jentikannya.
"""
from aksi import *
from scipy.interpolate import PchipInterpolator
import iron as m, zirah_iron as z
from jentik import G as gerak_, U, geser as pas, lantai
CB=(120,206,255); CP=(236,250,255); CT=(64,150,236); API=[A((255,250,222)),A((255,190,84)),A((240,98,62),225)]; PERAK=(206,222,232); ABU=(104,126,146)
CX_=rnd(m.CX); L0=74; ASAL=(CX_-z.KAKI[0],L0-z.KAKI[1])
def kurva(K):
    """nilai yang mengalir lewat semua kuncinya tanpa patah: [(t, nilai)] atau [(t, (a, b))]"""
    w=[k[0] for k in K]; v=np.array([np.atleast_1d(k[1]) for k in K],float); g=[PchipInterpolator(w,v[:,i]) for i in range(v.shape[1])]
    def f(t): t=max(w[0],min(w[-1],t)); q=tuple(float(h(t)) for h in g); return q if len(q)>1 else q[0]
    return f
def bara(o,x,y,L,t,ang=0,w0=1.7): fx.jet(o,x,y,L,t,API,w0,ang,72); return o
def bintang(o,x,y,r,luar=CB,dalam=CP,a=255):
    """kilau empat ujung yang setangkup: intinya terang, ujungnya menipis"""
    x,y=rnd(x),rnd(y)
    for i in range(-r,r+1):
        w=int((1-abs(i)/(r+1))**2*r*.42+.35)
        for j in range(-w,w+1):
            c=A(dalam if abs(i)<=r*.45 and abs(j)<=max(0,w-1) else luar,a*(1-.35*abs(i)/(r+1))); o[(x+i,y+j)]=c; o[(x+j,y+i)]=c
    return o
def zirah(S):
    # ---------------------------------------------------------------- waktunya (tick)
    BERDIRI=22; TEGAK=BERDIRI+15; SERAP=TEGAK+9; LAMA=30; ORANG=SERAP+LAMA; KETUK=ORANG+22; NANO=KETUK+7; ULUR=NANO+27; TELAPAK=NANO+48; HELM_=NANO+z.HELM; TUTUP=NANO+z.TOPENG; MATA=TUTUP+20; TURUN=MATA+10
    LEPAS=TURUN+20; PUNCAK=LEPAS+11; JATUH=PUNCAK+13; DARAT=JATUH+7; BANGKIT=DARAT+9; T=BANGKIT+21
    dasar=U(184); dasar=(dasar,*lantai(dasar)); u={n:pas(U(n),dasar) for n in range(177,185)}; u[175],u[176]=[(a,*lantai(a)) for a in (U(175),U(176))]
    def badan_(q,Y=0): f,x,y=q; o=np.zeros((86,120,4),np.uint8); X=CX_-x; Y=L0-y+Y; o[Y:Y+f.shape[0],X:X+f.shape[1]]=f; o[L0:]=0; return o
    R=z.raih; dada=R(z.SK,18.3,17.6); jauh=R(z.SK,16.4,19.2); rentang=(-86,-96)
    KI=kurva([(TEGAK,z.KI0),(SERAP+4,z.KI0),(SERAP+14,(-20,-14)),(ORANG+2,z.KI0),(ORANG+9,(-24,20)),(KETUK-6,jauh),(KETUK,dada),(KETUK+3,jauh),(NANO,dada),(NANO+7,dada),(NANO+13,(-24,62)),(NANO+20,(-22,4)),(ULUR,(-34,-24)),(ULUR+9,(-64,-52)),(ULUR+16,(-90,-88)),(TELAPAK-3,rentang),
             (TELAPAK,(-80,-104)),(TELAPAK+5,rentang),(MATA,(-87,-95)),(TURUN,(-80,-90)),(TURUN+8,(-34,-28)),(TURUN+13,z.KI0),(LEPAS-5,(-22,-2)),(LEPAS,(-40,-22)),(PUNCAK,(-36,-28)),(JATUH,(-44,-34)),(DARAT,(-64,-40))])
    KA=kurva([(TEGAK,z.KA0),(ORANG,z.KA0),(KETUK,(2,22)),(NANO+20,(10,22)),(TELAPAK,(4,10)),(TELAPAK+4,(12,20)),(MATA,(8,18)),(TURUN+13,z.KA0),(LEPAS-5,(16,4)),(LEPAS,(34,22)),(PUNCAK,(32,28)),(JATUH,(40,34)),(DARAT,(62,40))])
    KEP=kurva([(TEGAK,(0,0)),(SERAP+10,(0,0)),(ORANG,(0,0)),(ORANG+8,(0,.9)),(KETUK+4,(0,.9)),(NANO+16,(0,.9)),(ULUR+6,(-.8,.6)),(TELAPAK,(-.9,0)),(TELAPAK+7,(-.7,0)),(HELM_+14,(0,0)),(TUTUP+6,(0,-.6)),(MATA-4,(0,0)),(MATA+5,(0,.7)),(TURUN+4,(0,0)),(LEPAS,(0,0)),(T,(0,0))])
    TINGGI=kurva([(LEPAS-7,0),(LEPAS,0),(LEPAS+4,-7),(PUNCAK,-21),(PUNCAK+6,-22.4),(JATUH,-20),(JATUH+4,-10),(DARAT,0)])
    KK=kurva([(LEPAS,(0,0)),(LEPAS+4,(3,-3)),(JATUH+1,(3,-3)),(DARAT-1,(-1,1))])
    def nano(t):
        if t<SERAP: return 1e9
        if t<ORANG: return z.SELESAI*(1-(t-SERAP)/(LAMA-3))**1.0-6 if t<ORANG-2 else -99
        return t-NANO if t>=NANO else -99
    def napas(t): return 1 if math.sin(2*math.pi*(t-ORANG)/34)>.35 and TEGAK<t<LEPAS-6 else 0
    debu=fx.Puffs([(LEPAS+i*1.5,CX_+s*(6+i*2),72,s*(1.0+.35*i),.25,2.0,13) for i in range(4) for s in (-1,1)]+[(DARAT+i*.6,CX_+s*(7+3*i),72,s*(1.5+.5*i),.35,2.3,15) for i in range(3) for s in (-1,1)],DEBU)
    pecah=fx.Sparks(11,14,CX_+1,71,2.3,-90,80,[API[0][:3],API[1][:3],PERAK],(7,13),.16,DARAT,.95,1,73)
    fr=[]; un0={}
    for t in range(T):
        un,ov={},{}; Y=0
        if t<BERDIRI:
            n=135 if t==0 else rnd(135-(135-116)*ease(min(1,t/(BERDIRI-3)))); f=badan_(gerak_(59 if t==0 else n))
        elif t<TEGAK: f=badan_(u[min(184,175+int((t-BERDIRI)*10/15))])
        elif t<DARAT:
            q=nano(t); serpih=[]; Y=rnd(TINGGI(t)); hk=KEP(t); jong=1 if LEPAS-7<=t<LEPAS else 0
            f,tk,ta=z.boneka(KI(t),KA(t),q,t,(rnd(hk[0]),rnd(hk[1])),napas(t)+jong,0 if TUTUP<=t<MATA else 1.0,tuple(rnd(v) for v in KK(t)),serpih=serpih,asal=ASAL)
            RX_,RY_=z.RX+ASAL[0],z.RY+ASAL[1]
            # serpih nano melompat dari tepi aliran lalu ditarik kembali
            for x,y,um,h in serpih:
                a=math.atan2(y-RY_,x-RX_)+(h-.5)*1.6; r=1+4.2*math.sin(math.pi*min(1,um/7))*(.5+h); X_,Y_=rnd(x+math.cos(a)*r),rnd(y+math.sin(a)*r)
                if Y_<73: ov.setdefault((X_,Y_),A((250,253,255) if um<2.5 else PERAK if um<4.5 else ABU,240-20*um))
            if SERAP-8<=t<SERAP+LAMA:      # zirah lama tersedot ke reaktor
                k=min(1,(t-SERAP+8)/8)*min(1,(SERAP+LAMA-t)/5); fx.disc(un,RX_,RY_,8+1.5*math.sin(t*.8),A(CB,60*k)); 
                if t>=SERAP: fx.tarik(ov,t,RX_,RY_,5,9,2,17,PERAK,9)
            if ORANG<=t<NANO+10:      # reaktornya bernapas di balik bajunya
                k=.55+.45*math.sin((t-ORANG)*.36); fx.disc(un,RX_,RY_,6+1.5*k,A(CB,46+40*k))
            for t0,g in ((KETUK,.7),(NANO,1.0)):      # tiap ketukan: cincin cahaya dari reaktornya
                v=(t-t0)/12
                if 0<=v<1: lingkar(un,RX_,RY_,6+19*g*(1-(1-v)**2),A(CB,235*(1-v)),2 if v<.3 else 1)
                if 0<=t-t0<3: bintang(ov,RX_,RY_,[3,6,4][t-t0] if g==1 else [2,4,2][t-t0])
            # telapaknya mengisi, menyala, dan menerangi badannya dari samping
            nyala=max(0,min(1,(t-TELAPAK+9)/9))*.35 if t<TELAPAK else max(0,1-.25*min(1,(t-TELAPAK)/6)) if t<TURUN-2 else max(0,.75-(t-TURUN+2)/7)
            if t>=ULUR+7 and nyala>0:
                a=math.radians(KI(t)[1]); px,py=tk[0]+math.sin(a)*2.6,tk[1]+math.cos(a)*2.6; d=.5+.5*math.sin(t*1.3)
                if t<TELAPAK: fx.tarik(ov,t,px,py,7,10,2,12,CB,8)
                g=nyala*(1.0+.08*d); fx.disc(un,px,py,13*g,A(CT,30)); fx.disc(un,px,py,9.4*g,A(CB,58)); fx.disc(un,px,py,6*g,A(CB,120)); fx.disc(ov,px,py,3.6*g,A(CB,235)); fx.disc(ov,px,py,2.3*g,A(CP,255))
                if t>=TELAPAK:
                    v=(t-TELAPAK)/10; bintang(ov,px,py,rnd([12,17,14,11][t-TELAPAK] if t-TELAPAK<4 else (6+2.4*d)*nyala))
                    if v<1: lingkar(un,px,py,4+19*(1-(1-v)**2),A(CB,235*(1-v)),2 if v<.3 else 1)
                    for j in range(5): w=((t+j*3)%14)/14; b=2*math.pi*(j/5+.07*(t//14)); ov.setdefault((rnd(px+math.cos(b)*(4+10*w)),rnd(py+math.sin(b)*(4+10*w))),A(CP if w<.4 else CB,220*(1-w)))
                    q_=nyala*min(1,(t-TELAPAK+1)/2); ys,xs=np.where(f[...,3]>0); jrk=np.hypot(xs-px,ys-py); k=np.clip(1.15-jrk/30,0,1)*np.clip((CX_+9-xs)/14,0,1)*q_; k=np.floor(k*5+.5)/5*.62
                    c=f[ys,xs,:3].astype(float); f[ys,xs,:3]=np.clip(c*(1-k[:,None]*.55)+np.array(CB)*k[:,None]*.8,0,255).astype(np.uint8)
                    for i in range(-15,16):      # cahayanya jatuh di lantai
                        w=1-abs(i)/16; un.setdefault((rnd(px+4+i),73),A(CB,150*w*nyala))
            if TUTUP+7<=t<TUTUP+12: r=t-TUTUP-7; fx.ring(ov,ASAL[0]+21,ASAL[1]+8,7+r*1.3,7+r*1.3,A(PERAK,190-40*r))      # topengnya mengunci
            if t>=MATA:      # matanya menyala
                q_=t-MATA; ex,ey=ASAL[0]+rnd(hk[0]),ASAL[1]+8+rnd(hk[1])+napas(t)+jong+Y
                if q_<7:
                    for i in range(-[4,9,12,9,6,4,2][q_],[4,9,12,9,6,4,2][q_]+1): ov[(ex+21+i,ey)]=A(CP if abs(i)<5 else CB,250-14*abs(i))
                    for x_ in (19,24): bintang(ov,ex+x_,ey,[1,3,4,3,2,1,1][q_])
                fx.disc(un,ex+21,ey,9,A(CB,44)) if q_<16 else None
            if t>=LEPAS-6:      # pendorong: telapak kaki dan kedua tangannya
                k=min(1,(t-LEPAS+7)/6)*(1 if t<JATUH else .45); g=1+.16*math.sin(t*2.3)
                kx=KK(t); kaki=[(ASAL[0]+12.2+kx[0]*1.33,L0+Y-.5),(ASAL[0]+26.8+kx[1]*.33,L0+Y-1.5)]; rendah=min(1,-Y/12)
                if Y<0:
                    for i,(x,y) in enumerate(kaki): bara(un,x,y,(6+9*rendah)*k*g,t+i*3,0,2.3)
                for (x,y),a in ((tk,KI(t)[1]),(ta,KA(t)[1])): b=math.radians(a); bara(un,x+math.sin(b)*2,y+math.cos(b)*2+Y,(2.5+3*rendah)*k*g,t+5,a*.35,.9)
                if t>=LEPAS: fx.shock(un,CX_,73,(6+2.6*(t-LEPAS)),API[1][:3],200*(1-(t-LEPAS)/11)) if t<LEPAS+11 else None
                for i in range(-9,10): un.setdefault((CX_+i,73),A(API[1][:3],120*(1-abs(i)/10)*k*max(0,1+Y/24)))
        elif t<BANGKIT: f=badan_(gerak_(116 if t<DARAT+3 else 117))
        else: f=badan_(gerak_(rnd(117+18*min(1,(t-BANGKIT)/18)))) if t<T-2 else badan_(gerak_(59))
        if DARAT<=t<DARAT+12:
            q_=t-DARAT; fx.shock(un,CX_+1,73,8+26*(1-(1-q_/12)**2),CP,225*(1-q_/12)); lingkar(un,CX_+1,72,5+20*(1-(1-q_/12)**2),A(API[1][:3],150*(1-q_/12)),1)
            if q_<3: bintang(ov,CX_-3,71,[7,10,5][q_],API[1][:3],API[0][:3]); [ov.pop(p) for p in [p for p in ov if p[1]>73]]
        if t>0 and t<T-2:
            for s_ in (debu,pecah):
                for p,c in s_.at(t).items(): (un if s_ is debu else ov).setdefault(p,c)
        fr.append(stage(f,un,ov,0,Y))
    S.add('zirah',fr,saat=dict(ketuk=KETUK,nano=NANO,telapak=TELAPAK,mata=MATA,darat=DARAT)); print('zirah',T,'tick',dict(tegak=TEGAK,serap=SERAP,orang=ORANG,ketuk=KETUK,nano=NANO,ulur=ULUR,telapak=TELAPAK,helm=HELM_,tutup=TUTUP,mata=MATA,turun=TURUN,lepas=LEPAS,darat=DARAT)); return S
if __name__=='__main__':
    import sys
    from aksi import Aksi; S=zirah(Aksi('iron')); v=S.seq['zirah']; I=[f for f,h in zip(v['frames'],v['hold']) for _ in range(h)]; np.savez_compressed(sys.argv[1],f=np.stack(I)); print(len(I),kotak(I,0))
