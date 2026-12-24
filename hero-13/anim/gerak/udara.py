"""Turun ke tanah & lepas landas hero terbang (30 gambar/detik), menyambung ke pose melayang asli dan ke pose diam."""
from dasar import *
import fx
from fx import A
def lin(L,t):
    t=max(0,min(len(L)-1,t)); i=min(int(t),len(L)-2); return L[i]+(L[i+1]-L[i])*(t-i)
def ORIGf(m,px): f=Frame(m.h); f.put(px); return f.rgba()
WHITE=(249,249,249)
# ---------------------------------------------------------------- Vision: turun tegak lurus, jubah terbuka lalu jatuh
def vision_turun(S):
    m=S.m; T=m.T0; k=m.MS/FT; n=int(round(T*k)); sp=[dict(s) for s in m.SP]; Pl=lambda t:track(m.LAND,max(3,min(T,t)))
    for s in sp: s['seg']=m.segf(s,Pl)
    def wind(i,kk,t):
        vy=(Pl(t+.5)['b']-Pl(t)['b'])*2; out=(-1 if m.SP[i]['side']=='L' else 1 if m.SP[i]['side']=='R' else 0); return out*Pl(t)['w']*2.4+.5*math.sin(.9*t-.6*kk),-1.5*max(0,vy)
    D=dense(sp,lambda i,t:m.attach(m.SP[i],Pl(t)),wind,T+16,floor=72,drag=lambda t:lerp(.13,.085,ease((t-T+2)/6)),grav=lambda t:lerp(1.0,.42,ease((t-T+2)/6)),mingap=2.3)
    fr=[]; tn=tenang(S.st); Te=T+13; ne=int(round(Te*k))
    for i in range(ne+1):
        t=i/k
        if t<3: fr.append(ORIGf(m,shift(m.ORIG,0,rnd(lin([-15,-14.6,-14,-13],t))))); continue
        P=Pl(t) if t<=T else dict(S.st); cp=mixstr(samp(D,t),S.K.diam(0),ease((t-T)/(Te-T)) if t>T else 0); fr.append(m.draw(P,m.cloth(cp,m.shade)).rgba())
    S.add('turun',fr,saat=dict(pijak=int(round(8*k))))
def vision_naik(S):
    m=S.m; k=m.MS/FT; st=S.st; T=13
    F2={**m.F2,'b':0,'bh':-.4,'w':1.0}
    K=[(0,{**st,'w':0},None),(3,{**st,'b':1.4,'bh':1.8,'aN':(-16,-4),'aF':(16,18),'w':.05},ease),(7,{**F2,'w':.8},ease),(9.5,{**m.F1,'b':-5,'bh':-5.4,'lN':(-3.4,63,'down'),'lF':(2.8,65,'down')},ease),(T,m.F0,ease)]
    Pn=lambda t:track(K,max(0,min(T,t))); sp=[dict(s) for s in m.SP]
    for s in sp: s['seg']=m.segf(s,Pn)
    def wind(i,kk,t):
        vy=(Pn(t+.5)['b']-Pn(t)['b'])*2; out=(-1 if m.SP[i]['side']=='L' else 1 if m.SP[i]['side']=='R' else 0); w=Pn(t)['w']; return out*w*9.0*(kk/8+.2),-3.0*w+3*max(0,-vy)*.3
    D=dense(sp,lambda i,t:m.attach(m.SP[i],Pn(t)),wind,T,init=S.K.diam(0),floor=72,drag=.13,grav=lambda t:lerp(.42,.9,Pn(t)['w']),mingap=2.3)
    n=int(round(T*k)); fr=[m.draw(Pn((i+1)/k),m.cloth(samp(D,(i+1)/k),m.shade)).rgba() for i in range(n)]
    for q in range(8): fr.append(ORIGf(m,shift(m.ORIG,0,rnd(-13-2.4*math.sin(math.pi*min(1,q/7)*.5)+(.4 if q==7 else 0)))))
    S.add('naik',fr,saat=dict(lepas=int(round(7*k))))
# ---------------------------------------------------------------- Falcon: kepakan pengereman, sayap dilipat; naik dgn kepakan besar
def falcon_air(m,dy,A_):
    o={}
    for (x,y),c in m.ORIG.items():
        d=0
        if x<=46 and y<50 and not (x>=43 and y>=47): d=(47-x)/26
        elif x>=64 and y<=51 and not (x<=66 and y>=51): d=(x-63)/24
        o[(x,y+rnd(dy)+rnd(A_*d**1.25))]=c
    return o
def falcon_turun(S):
    m=S.m; k=m.MS/FT; T=m.T0; fr=[]; Te=T+6
    def dronedy(t):
        d=lin(m.DY,t-2.5) if t<=9.5 else 1.5-2.5*math.exp(-.5*(t-9.5))*math.cos(.9*(t-9.5)); return d
    for i in range(int(round(Te*k))+1):
        t=i/k
        if t<m.TD:
            f=Frame(m.h); f.put(m.drone(.8*math.sin(t*.8),max(-15,dronedy(t)))); f.put(falcon_air(m,lin(m.DY,t),lin(m.FLAPS,t))); fr.append(f.rgba()); continue
        P=track(m.LAND,t) if t<=T else S.st; s=t-m.TD; op=lambda kk:fall(s-1.0-.34*kk,.70,.72)*(1-ease((t-T)/5) if t>T else 1); up=lambda kk:-10*math.exp(-((s-1.6)/1.6)**2)*(kk/7); z=ease((t-14)/10)
        dr=m.drone(.8*math.sin(t*.8)*(1-z),(1-z)*dronedy(t)+z*(1.5+1.5*math.sin(2*math.pi*.2)))
        fr.append(m.draw(P,m.wing(P,m.OL,m.FL,op,up,1),m.wing(P,m.OR,m.FR,op,lambda kk:-up(kk),1),dr).rgba())
    S.add('turun',fr,saat=dict(pijak=int(round(m.TD*k))))
def falcon_naik(S):
    m=S.m; k=m.MS/FT; st=S.st; SQ=m.SQ; fr=[]
    K=[(0,st,None),(5,{**SQ,'b':4.8,'bh':5.4,'aN':(-52,-34),'aF':(50,36)},ease),(6.5,{**SQ,'b':4.4,'bh':5.0,'aN':(-58,-60),'aF':(52,58)},ease),(8.2,{**SQ,'b':1.0,'bh':.6},ease)]
    T=8.2; d0=1.5+1.5*math.sin(2*math.pi*.2)
    n=int(round(T*k))
    for i in range(1,n+1):
        t=i/k; P=track(K,t); op=lambda kk:1-fall(t-1.0-.30*kk,.86,.80) if t-1.0-.30*kk>0 else 0; up=lambda kk:(-14*ease((t-2.5)/3.0)+20*ease((t-6.2)/2.0))*(kk/7)
        fr.append(m.draw(P,m.wing(P,m.OL,m.FL,op,up,1),m.wing(P,m.OR,m.FR,op,lambda kk:-up(kk),1),m.drone(0,d0-(d0+1)*ease(t/T))).rgba())
    DYU=[-1,-5.2,-9.4,-12.6,-14.8,-16.0,-16.2,-15.6,-14.8,-14.2,-14]; FU=[4.4,3.4,1.0,-2.4,-3.8,-2.2,1.2,2.6,1.2,0.4,0]
    for i in range(int(round(10*k))+1):
        t=i/k; f=Frame(m.h); f.put(m.drone(.5*math.sin(t),max(-15,lin(DYU,t-1.2)))); f.put(falcon_air(m,lin(DYU,t),lin(FU,t))); fr.append(f.rgba())
    S.add('naik',fr,saat=dict(lepas=n))
# ---------------------------------------------------------------- Doctor Strange
def strange_air(m,dy,v,t):
    amp=1.1*max(0,v); wob=0.6*math.sin(1.1*t); o={}
    for (x,y),c in m.ORIG.items():
        d=max(0,(40-x)/17,(x-69)/17); kk=rnd((-(amp+0.4) if v>=0 else -v*1.1)*min(1,d)**1.2-wob*min(1,d)); o[(x,y+rnd(dy)+kk)]=c
    return o
def strange_turun(S):
    m=S.m; k=m.MS/FT; T=m.T0; fr=[]; Te=T+12
    A_=drape(m.initwing(),m.RS,lambda i,t:(0,0),1); init=m.initwing(); I=[angs(s) for s in init]; R=m.RS
    def cp(t):
        P=m.landP(min(T,t+m.TD)); out=[]
        for i,((A0,S0),(A1,S1)) in enumerate(zip(I,R)):
            sd=.10*abs(i-4.5); A=[];Q=[]
            for kk in range(len(A0)):
                f=fall(t-.42*kk-sd,.66,.66); A.append(A1[kk]+(A0[kk]-A1[kk])*f); Q.append(S1[kk]+(S0[kk]-S1[kk])*max(0,fall(t-sd,.8,.98)))
            out.append(chain(m.anc(i,P),A,Q))
        return out
    for i in range(int(round(Te*k))+1):
        t=i/k
        if t<m.TD:
            v=(lin(m.DY,min(t+1,7))-lin(m.DY,max(t-1,0)))/2; fr.append(compose(m.ring(t,rnd(lin(m.DY,t)),1-0.10*max(0,t-3)),ORIGf(m,strange_air(m,lin(m.DY,t),v,t)))); continue
        P=m.landP(t) if t<=T-1 else {**m.standP(),'turn':0}; c=mixstr(cp(t-m.TD),S.K.diam(0),ease((t-m.TD-9)/(Te-m.TD-9))); kr=max(0,.6-.14*(t-m.TD+1))
        fr.append(compose(m.ring(t,0,kr) if kr>0 else {},m.draw(P,m.cloth(c,m.shade)).rgba()))
    S.add('turun',fr,saat=dict(pijak=int(round(m.TD*k))))
def strange_naik(S):
    m=S.m; k=m.MS/FT; st=S.st; fr=[]; I=[angs(s) for s in m.initwing()]; R=[angs(s) for s in S.K.diam(0)]; T=9.0; r0=3*2*math.pi/.9-2*T   # cincin selesai tepat di sudut awal putaran melayang
    E=dict(m.E1)
    K=[(0,st,None),(3,{**st,'b':1.6,'bh':2.0,'aN':(-24,20),'aF':(24,-10)},ease),(6.4,{**E,'b':3.4,'bh':3.8,'skl':1.4},ease),(T,{**E,'b':1.0,'bh':.4,'skl':-.5},ease)]
    def cp(t):
        P=track(K,t); out=[]
        for i,((A0,S0),(A1,S1)) in enumerate(zip(I,R)):
            sd=.12*abs(i-4.5); A=[];Q=[]
            for kk in range(len(A0)):
                f=1-(fall(t-1.2-.18*kk-sd,1.05,.78) if t>1.2+.18*kk+sd else 1); A.append(A1[kk]+(A0[kk]-A1[kk])*f); Q.append(S1[kk]+(S0[kk]-S1[kk])*max(0,min(1.05,f)))
            out.append(chain(m.anc(i,P),A,Q))
        return out
    n=int(round(T*k))
    for i in range(1,n+1):
        t=i/k; z=max(0,(t-3.5)/(T-3.5)); fr.append(compose(m.ring(t+r0,0,.62*z) if z>0 else {},m.draw(track(K,t),m.cloth(cp(t),m.shade)).rgba()))
    DYU=[-1,-4.4,-8.2,-11.4,-13.6,-14.9,-15.3,-15.0,-14.4,-14]
    for i in range(int(round(9*k))+1):
        t=i/k; v=lin(DYU,t+.5)-lin(DYU,t-.5) if 0<t<9 else 0; fr.append(compose(m.ring(t+T+r0,rnd(lin(DYU,t)),min(1,.66+.06*t)),ORIGf(m,strange_air(m,lin(DYU,t),v if v<0 else 0,t))))
    S.add('naik',fr,saat=dict(lepas=n))
# ---------------------------------------------------------------- War Machine: roket kaki
def war_badan(m):
    api={k for k,c in m.ALL.items() if c in 'iknt' and not m.BODYBOX(*k)}; near=lambda x,y:any((x+i,y+j) in api for i in range(-3,4) for j in range(-3,4))
    return {k:c for k,c in m.ALL.items() if k not in api and not(c in 'fhs' and not m.BODYBOX(*k) and near(*k))}
API=[((45.5,56.5),-58,8.2,2.3),((41.5,65.8),-52,11.0,2.7),((59.5,66.5),-58,8.6,2.2)]
WAR_N=32
def war_terbang(m,i,dx,dy):
    """badan asli yang sedang terbang + api roket yang hidup; i = gambar ke berapa dari putaran melayang"""
    if not hasattr(m,'_badan'): m._badan=war_badan(m)
    i%=WAR_N; a=2*math.pi*i/WAR_N; o={}
    for j,((x,y),an,L,w) in enumerate(API): m.flame(o,(x,y),an+2.5*math.sin(2*a+j),L+1.5*math.sin(4*a+2*j)+.7*math.sin(7*a+j),i//2+5*j,w0=w)
    o.update(m._badan); return ORIGf(m,shift(o,rnd(dx),rnd(dy)))
def war_rocket(m,P,t,L,an,af,lp,sp=0):
    o={}
    for (x,y,q),off,an_ in ((P['lF'],m.OXF,af),(P['lN'],m.OXN,an)):
        a=math.radians(an_); m.flame(o,(m.CX+off+x+.6+math.sin(a)*1.5,y+1+math.cos(a)*1.5),an_,L,int(t*2),floor=72)
    _,wr=m.armN.joints((46.8+P['ln']*.85,45+rnd(P['b'])),*P['aN']); a=math.radians(P['aN'][1]); m.flame(o,(wr[0]+math.sin(a)*3,wr[1]+math.cos(a)*3),P['aN'][1],lp,int(t*2)+1,w0=2.1)
    if sp: m.splash(o,m.CX-3.5,sp,int(t*2)); m.splash(o,m.CX+4.6,sp,int(t*2))
    return o
# dua pose antara: badan berputar dari tiduran (sprite asli) ke tegak
WAR_A=dict(b=-9.6,bh=-9.2,ln=12.5,aN=(-78,-84),aF=(10,60),lN=(-19.5,50.5,'down'),lF=(-14.0,53.5,'down'),gy=-9.4)
WAR_B=dict(b=-10.4,bh=-10.2,ln=10.4,aN=(-72,-73),aF=(20,80),lN=(-15.2,54.2,'down'),lF=(-9.4,57,'down'),gy=-10.4)
def war_turun(S):
    m=S.m; k=m.MS/FT; T=m.T0; fr=[]; FL=m.FL; key=sorted(FL)
    ff=lambda t:[lin([FL[q][j] for q in key],t-4) for j in range(4)]
    for i in range(int(round((T+3)*k))+1):
        t=i/k
        if t<3: dx=lin([-12,-10.6,-9.4,-9,-9],t); dy=lin([-22,-22.8,-23.6,-24,-23],t); fr.append(war_terbang(m,i,dx,dy)); continue
        P={**m.K4,**(WAR_A if t<3.4 else WAR_B)} if t<4 else track(m.LAND,min(T,t)); F_=(9,-62,-58,8) if t<3.4 else (9.2,-54,-49,8) if t<4 else ff(t)
        fl=war_rocket(m,P,t,*F_,sp=0 if t<6.6 else 3 if t<7.5 else 6) if t<8.8 else None
        f=m.draw(P,fl).rgba(); fr.append(compose(m.dust(t-9),f) if 9<=t<=16 else f)
    S.add('turun',fr,saat=dict(pijak=int(round(9*k))))
def war_naik(S):
    m=S.m; k=m.MS/FT; st=S.st; K4=m.K4; fr=[]
    K=[(0,st,None),(4,{**st,'b':4.2,'bh':4.8,'ln':1.6,'aN':(-30,-8),'aF':(26,40),'gy':5.4},ease),(5.4,{**st,'b':4.6,'bh':5.2,'ln':1.4,'aN':(-38,-20),'aF':(34,40),'gy':6.0},ease),(7,{**st,'b':-.6,'bh':-1.0,'ln':.2,'aN':(-40,-24),'aF':(36,40),'lN':(-4.2,70,'up1'),'lF':(4.2,70,'up1'),'gy':2.4},ease),
       (8.4,{**K4,'b':-5.6,'bh':-6.0,'ln':1.2,'aN':(-38,-26),'aF':(36,48),'lN':(-4.4,64.6,'down'),'lF':(3.0,65,'down'),'gy':-3.6},lambda u:u),(10,{**K4,'b':-9.4,'bh':-9.8,'ln':4.0,'aN':(-46,-44),'aF':(35,74),'lN':(-6.0,61,'down'),'lF':(.6,62,'down'),'gy':-8.4},lambda u:u),(11.6,K4,lambda u:u)]
    T=11.6; n=int(round(T*k))
    for i in range(1,n+1):
        t=i/k; P=track(K,t); fl=None
        if t>=4.6: fl=war_rocket(m,P,t,lerp(3,12,ease((t-4.6)/3)),lerp(0,-46,ease((t-7.4)/4.2)),lerp(2,-40,ease((t-7.4)/4.2)),lerp(2,8,ease((t-4.6)/3)),sp=6 if t<7 else 3 if t<8.2 else 0)
        f=m.draw(P,fl).rgba(); q=t-5.0; fr.append(compose(m.dust(q*.9),f) if 0<=q<=7 else f)
    for q,A_,fl in ((T+.5,WAR_B,(11.5,-54,-49,8)),(T+1,WAR_A,(11,-62,-58,8))):
        P={**m.K4,**A_}; P['b']-=1; P['bh']-=1; P['gy']-=1; fr.append(m.draw(P,war_rocket(m,P,q,*fl)).rgba())
    ux=[-9,-9.6,-10.6,-11.4,-12,-12.2,-12]; uy=[-24,-25.4,-26,-25.2,-23.6,-22.4,-22]
    n=int(round(6*k))
    for i in range(n+1): fr.append(war_terbang(m,i-n,lin(ux,i/k),lin(uy,i/k)))
    S.add('naik',fr,saat=dict(lepas=int(round(6.4*k))))
if __name__=='__main__':
    from view import sheet; import sys
    for mod in sys.argv[1:]:
        S=dasar(mod); globals()[mod+'_turun'](S); globals()[mod+'_naik'](S); a=S.seq['turun']['frames']; b=S.seq['naik']['frames']; print(mod,len(a),len(b),S.seq['turun']['saat'],S.seq['naik']['saat'])
        pk=lambda L,n:[L[int(round(i*(len(L)-1)/(n-1)))] for i in range(n)]
        sheet(pk(a,16)+pk(b,16),k=3,cols=8,name='app/u_%s.png'%mod,ground=74)
