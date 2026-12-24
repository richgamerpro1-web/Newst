from gerak import *
import iron as m, fx
from fx import A
NF=cyclen(m.MS); S=Set(m); S.NF=NF
R=lambda kind,P,t: m.draw(P).rgba()
st=m.standP()
CY=(125,234,255); CW=(235,255,255); CD=(40,160,214); GOLD=(246,176,82)
def breath(st,i,n=16,amp=1.0,arm=2.0,lag=1):
    c=lambda k:.5-.5*math.cos(2*math.pi*k/n); P=dict(st); P['b']=st['b']+amp*c(i); P['bh']=st['bh']+amp*c(i-lag)
    s=math.sin(2*math.pi*(i-2)/n); P['aN']=(st['aN'][0]-arm*s,st['aN'][1]-arm*1.4*s); P['aF']=(st['aF'][0]+arm*s,st['aF'][1]+arm*1.4*s); return P
def dasar():
    walkset(S,NF,R); startset(S,st,9,R)
    stopset(S,st,11,R,lambda u:{**st,'b':st['b']+.9*math.sin(math.pi*2*u)*(1-u),'bh':st['bh']+1.1*math.sin(math.pi*2*u-.5)*(1-u),'aN':(st['aN'][0]+9*math.sin(2*math.pi*u)*(1-u),st['aN'][1]+13*math.sin(2*math.pi*u)*(1-u)),'aF':(st['aF'][0]-9*math.sin(2*math.pi*u)*(1-u),st['aF'][1]-13*math.sin(2*math.pi*u)*(1-u))},5)
    S.add('diam',[m.draw(breath(st,i)) for i in range(16)],hold=[3]*16,loop=True)
    k=m.MS/FT; n=int(round(m.T0*k)); S.add('bangun',[m.squash(0 if i/k<1 else 1).rgba() if i/k<3 else m.draw(m.riseP(i/k)).rgba() for i in range(n+1)])
def holo(t,x,y,a):
    """layar cahaya kecil di atas lengan: rangka, grafik harga, garis pindai"""
    o={}
    if a<=0: return o
    w,hh=15,10; k=max(1,int(round(hh*min(1,a*1.4)))); y0=y-k
    for i in range(w):
        for j in range(k):
            ed=i in(0,w-1) or j in(0,k-1); c=A(CY,205*a) if ed and not((i in(0,w-1)) and (j in(0,k-1))) else A(CD,70*a)
            if not(i in(0,w-1) and j in(0,k-1)): o[(x+i,y0+j)]=c
    if k>=8:
        pj=None
        for i in range(1,min(w-1,1+int(max(0,t-15)*.9))):      # grafik harga turun, tergambar dari kiri ke kanan
            q=.86-.62*(i-1)/(w-3)+.15*math.sin(i*1.5+.6); j=max(1,min(k-2,int(round(1+(k-3)*(1-q)))))
            for jj in range(min(j,pj if pj is not None else j),max(j,pj if pj is not None else j)+1): o[(x+i,y0+jj)]=A(CW,240*a)
            pj=j
        s=1+int(t*.55)%(k-2); 
        for i in range(1,w-1): o[(x+i,y0+s)]=A(CY,150*a) if o[(x+i,y0+s)][3]<200*a else o[(x+i,y0+s)]
    return o
def gaya():
    T=56; K=[(0,st,None),(4,{**st,'b':.6,'bh':1.0,'aF':(4,24)},ease),(12,{**st,'b':.4,'bh':.9,'ln':.5,'hx':.5,'aF':(58,122),'aN':(-14,18)},ease),(17,{**st,'b':.4,'bh':1.2,'ln':.6,'hx':.8,'aF':(60,124),'aN':(26,96)},ease),
       (20,{**st,'b':.6,'bh':1.4,'ln':.6,'hx':.8,'aF':(60,122),'aN':(34,108)},ease),(25,{**st,'b':.4,'bh':1.2,'ln':.6,'hx':.8,'aF':(60,124),'aN':(22,84)},ease),(30,{**st,'b':.6,'bh':1.4,'ln':.6,'hx':.8,'aF':(60,122),'aN':(36,112)},ease),
       (36,{**st,'b':.2,'bh':.6,'ln':.3,'hx':.5,'aF':(60,126),'aN':(8,50)},ease),(41,{**st,'b':-.3,'bh':-.6,'aF':(52,112),'aN':(-12,6)},ease),(49,{**st,'b':.9,'bh':1.0,'aF':(2,8),'aN':(-14,-4)},ease),(55,st,ease)]
    fr=[]
    for t,P in enumerate(act(K,T)):
        f=m.draw(P); _,wr=m.armF.joints((57.0+P['ln']+.5*P['tw'],46+rnd(P['b'])),*P['aF'])
        a=min(1,max(0,(t-10)/5))*min(1,max(0,(44-t)/4)); a*=1 if t%9 or t<16 else .75
        fr.append(stage(f,None,holo(t,rnd(wr[0])-4,rnd(wr[1])-4,a)))
    S.add('gaya',fr)
DARK={(125,234,255):(66,20,34)}
def padam(im,eye,core):
    """mata dan reaktor meredup: warna terang di helm/dada dicampur ke gelap armor"""
    o=im.copy(); a=o[...,:3].astype(int); lit=(a[...,2]>150)&(a[...,1]>150)&(o[...,3]>0); H2=o.shape[0]
    ys,xs=np.where(lit)
    for y,x in zip(ys,xs):
        k=eye if y<np.where(o[...,3]>0)[0].min()+16 else core
        if k<1: o[y,x,:3]=np.round(a[y,x]*k+np.array((62,22,30))*(1-k))
    return o
def dada(P,dx=0,dy=0): return 55+rnd(P['ln']*.7)+dx,49+rnd(P['b'])+dy
def adegan():
    """DAYA TERAKHIR: seluruh cahaya armor dikumpulkan jadi satu bola, dihantamkan ke lantai, armornya padam, lalu menyala lagi"""
    w={**st,'lN':(-7.6,71,'flat'),'lF':(7.2,71,'flat')}
    K=[(0,st,None),(6,{**st,'b':1.2,'bh':1.6},ease),(14,{**w,'b':3.0,'bh':3.4,'ln':.4,'aN':(-46,-30),'aF':(44,60)},ease),(30,{**w,'b':3.6,'bh':4.4,'ln':.6,'aN':(-54,-34),'aF':(52,70)},ease),
       (38,{**w,'b':3.0,'bh':3.2,'ln':.8,'aN':(34,74),'aF':(46,104)},ease),(56,{**w,'b':4.4,'bh':5.0,'ln':1.0,'aN':(30,78),'aF':(44,108)},ease),
       (63,{**w,'b':1.0,'bh':.2,'ln':-.4,'aN':(150,172),'aF':(158,176)},ease),(70,{**w,'b':6.6,'bh':7.2,'ln':.6,'aN':(146,168),'aF':(154,174)},ease)]
    J={**st,'b':0,'bh':-.6,'ln':-.4,'aN':(156,174),'aF':(160,178),'lN':(-4.6,69,'down'),'lF':(2.0,66.5,'down')}; J2={**J,'b':1,'bh':1.6,'ln':2.6,'aN':(118,96),'aF':(122,100),'lN':(-7.0,68,'down'),'lF':(3.6,62,'down')}
    fr=[]; T0,T1,T2,TI=70,84,92,97       # lompat, puncak, mulai menukik, benturan
    sp=fx.Sparks(5,46,56,70,4.2,-90,78,[CW,CY,CD],(9,22),.20,TI,.95,2,73); sm=fx.Puffs([(TI+4+i*5,50+(i*7)%13,56-(i*5)%9,(-1)**i*.12,.75,2.2+.5*(i%3),26) for i in range(9)],[(206,214,226),(156,166,184),(112,120,140)])
    deb=fx.Puffs([(TI,50,72,-2.6,.25,3,20),(TI,60,72,2.6,.25,3,20),(TI+1,46,72,-1.7,.5,2.5,18),(TI+1,64,72,1.7,.5,2.5,18)],[(206,214,226),(156,166,184),(112,120,140)])
    for t in range(0,TI):
        P=tanah(m,track(K,t)) if t<=T0 else mixpose(track(K,T0),J,ease((t-T0)/5)) if t<T2-3 else mixpose(J,J2,ease((t-T2+3)/6))
        dy=0
        if t>T0:
            q=(t-T0)/(T1-T0); dy=-34*(1-(1-min(1,q))**2.2) if t<=T2 else -34*(1-((t-T2)/(TI-T2))**1.7)
        f=m.draw(P).rgba(); un={}; ov={}; ln=P['ln']; b=rnd(P['b'])
        if t<=T0:
            _,wn=m.armN.joints((46.8+ln,44.5+b),*P['aN']); _,wf=m.armF.joints((57.0+ln,46+b),*P['aF'])
        else: _,wn=m.armN.joints((46.8+ln,44.5+b),*P['aN']); _,wf=m.armF.joints((57.0+ln,46+b),*P['aF'])
        hx,hy=(wn[0]+wf[0])/2+1.5,(wn[1]+wf[1])/2; cx,cy=dada(P)
        if 8<=t<38:
            k=(t-8)/30; fx.tarik(ov,t,cx,cy,3,int(6+16*k),1,20-4*k,CY,13)
            for a,(x,y) in enumerate(((wn[0],wn[1]+2),(wf[0]+2,wf[1]+1),(CXN(P,'lN'),70),(CXN(P,'lF'),70))):      # cahaya mengalir dari tangan & sepatu ke reaktor
                for j in range(3):
                    u=((t*.055+a*.25+j/3)%1); X,Y=x+(cx-x)*u,y+(cy-y)*u; ov[(rnd(X),rnd(Y))]=A(CW,240*k+15); ov.setdefault((rnd(X-(cx-x)*.05),rnd(Y-(cy-y)*.05)),A(CY,170*k))
            r=1+2.4*k; fx.disc(ov,cx,cy,r+1.2,A(CY,90)); fx.disc(ov,cx,cy,r,A(CY,220)); fx.disc(ov,cx,cy,r*.55,A(CW))
        if t>=36:
            k=min(1,(t-36)/22); r=(1.2+5.0*k)*(1+.07*math.sin(t*1.3)); zx,zy=(hx+1.5,hy) if t<57 else (hx,hy-r*.6-1)
            if t>=T2-1: zx,zy=wf[0]+3,wf[1]+1
            tgt=un if t<200 else ov
            for q in range(3): fx.ring(ov,zx,zy,r+3+q*2.2-((t*.5)%2.2),r+3+q*2.2-((t*.5)%2.2),A(CD,110-32*q),gap=lambda d,q=q:(d*3+t*11+q*60)%120<64)
            fx.orb(ov,zx,zy,r+1.4,[(A(CD,120),1.0)]); fx.orb(ov,zx,zy,r,[(A(CY),1.0),(A(CW),.68)]); fx.tarik(ov,t,zx,zy,9,int(10*k)+3,r*.7,r+9,CW,10)
            if t%5<2: fx.drawbolt(ov,fx.bolt(zx,zy,zx+math.cos(t*1.7)*(r+7),zy+math.sin(t*1.7)*(r+7),t,2.0,4),A(CW,230))
        if 40<=t<=T0:      # kerikil terangkat
            for i in range(7):
                q=((t+i*5)%17)/17; X=40+i*5+((i*7)%3); un[(X,rnd(73-13*q))]=A((168,176,192),220*(1-q)); un.setdefault((X+1,rnd(73-13*q)),A((112,120,140),200*(1-q)))
        if t>T0:
            L=9 if t<T1 else 4 if t<T2 else 0
            if L:
                for k in ('lN','lF'):
                    x,y,_=P[k]; fx.jet(un,m.CX+(m.OXN if k=='lN' else m.OXF)+x+1.4,y+3,L,t,[A(CW),A(CY),A(CD)],1.9)
            if t>=T2:
                for i in range(6): X=44+i*4; h_=6+(i*5)%9; fx.line(un,X,30-h_-4*(t-T2),X,30-2*(t-T2),A(CY,110))
        ov={(x,y+rnd(dy)):c for (x,y),c in ov.items()}; un={(x,y+rnd(dy)) if t>T0 else (x,y):c for (x,y),c in un.items()}
        if t>T0 and t<T0+16:
            for q,c in deb0.at(t).items(): un.setdefault(q,c)
        fr.append(stage(f,un,ov,0,dy))
    kn=m.squash(0).rgba(); kn1=m.squash(1).rgba(); END=TI+62; TR=END; T=TR+int(round(m.T0*m.MS/FT))+1
    for t in range(TI,T):
        q=t-TI; un={};ov={}
        if t<TR:
            fl=0 if q<34 else (1 if (q in (36,37,41,42,43) or q>=47) else .12); core=max(0,1-q/7) if q<44 else min(1,(q-44)/8); eye=max(0,1-q/9) if q<34 else fl
            f=padam(kn1 if q<5 or 30<q<=33 else kn,eye,core)
        else: f=m.draw(m.riseP((t-TR)*FT/m.MS)).rgba() if (t-TR)*FT/m.MS>=3 else kn1
        if q<4:
            r=[20,17,10,5][q]; fx.disc(ov,61,69,r,A(CY,[150,120,90,50][q]),r*.62); fx.disc(ov,61,70,r*.7,A(CW,[235,205,150,90][q]),r*.42)
        if q<18:
            r=8+58*(1-(1-q/18)**2.0); a=255*(1-q/18)**.8; fx.shock(un,57,72,r,CW,a); fx.shock(un,57,72,r-2.4,CY,a); fx.shock(un,57,72,r*.62,CD,a*.8,gap=5,seed=2)
        if q<11:
            w=5.4*(1-q/11)**.8; hgt=62*min(1,(q+1)/2)
            for X in range(int(-w)-1,int(w)+2):
                k=abs(X)/max(w,.3)
                if k<=1:
                    for Y in range(int(hgt)):
                        c=CW if k<.4 else CY if k<.8 else CD; aa=230*(1-Y/hgt)**.55*(1-q/13)
                        if (X+Y+q)%4 or k<.8: un[(61+X,72-Y)]=A(c,aa)
        for s in (sp,sm,deb):
            for z,c in s.at(t).items(): (un if s is deb else ov).setdefault(z,c)
        if 44<=q<56: k=(q-44)/12; fx.ring(ov,58,53+0,1+9*k,1+9*k,A(CY,235*(1-k)))
        fr.append(stage(f,un,ov))
    S.add('adegan',fr,saat=dict(hantam=TI,padam=TI+10,nyala=TI+47,bangun=TR))
CXN=lambda P,k:m.CX+(m.OXN if k=='lN' else m.OXF)+P[k][0]
deb0=fx.Puffs([(71,48,72,-2.0,.3,2.6,15),(71,59,72,2.0,.3,2.6,15),(72,44,72,-1.4,.5,2.0,13),(72,63,72,1.4,.5,2.0,13)],[(206,214,226),(156,166,184),(112,120,140)])
if __name__=='__main__':
    from view import sheet
    dasar(); gaya(); adegan()
    for k,v in S.seq.items(): print(k,len(v['frames']),'geser',sum(v['geser']),v.get('awal'))
    sheet(S.seq['mulai']['frames']+S.seq['henti']['frames'],k=3,cols=22,name='app/g1.png',ground=74)
    a=S.seq['adegan']['frames']; print(S.seq['adegan']['saat']); sheet([a[i] for i in (4,12,20,30,38,46,54,60,66,70,74,78,84,90,93,95)],k=4,cols=8,name='app/g3.png',ground=BY+74); T=len(a); sheet([a[i] for i in (96,97,98,99,101,104,108,112,118,126,134,142,148,156,166,T-1)],k=4,cols=6,name='app/g4.png',ground=BY+74)
    g=S.seq['gaya']['frames']; sheet([g[i] for i in range(0,56,4)],k=5,cols=7,name='app/g2.png',ground=BY+74)
