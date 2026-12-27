"""Hawkeye: jurus = tiga panah (biasa, listrik, peledak); gaya = putar panah di jari, lempar, tangkap, simpan lagi."""
from aksi import *
import hawk as m
UNGU=(153,53,143); ES=(150,226,255); API=[(255,240,190),(255,178,72),(226,84,48),(120,44,60)]
BC=(55.5,61.0)
def busur(cx,cy,phi,p):
    """busur asli diputar phi derajat (90 = tegak, perut ke depan) dan melengkung saat ditarik (p 0..1). -> (busur, ujung atas, ujung bawah)"""
    a=math.radians(phi); c,s=math.cos(a),math.sin(a); o={}; w=max(0,s)
    for X in range(-19,20):
        for Y in range(-19,20):
            u0=X*c-Y*s; X2=X+3.4*p*w*(abs(u0)/16)**2; u=X2*c-Y*s; v=X2*s+Y*c; q=m.BOWF.get((rnd(BC[0]+u),rnd(BC[1]+v)))
            if q: o[(rnd(cx)+X,rnd(cy)+Y)]=q
    f=lambda u,v:(cx+u*c+v*s-3.4*p*w,cy-u*s+v*c); return o,f(14.5,-4.5),f(-15.0,-4.5)
def panah(x,y,L=17,jenis=0,nyala=0):
    """panah mendatar; (x,y) = pangkal di jari"""
    o={}; 
    for i in range(L): o[(rnd(x)+i,rnd(y))]='e' if i%5 else 'g'
    for i in range(3): o[(rnd(x)+i,rnd(y)-1)]='i'; o[(rnd(x)+i-1,rnd(y)+1)]='i'
    k={0:'n',1:'m',2:'n'}[jenis]; X=rnd(x)+L
    for i,h_ in enumerate((1,1,0)):
        for j in range(-h_,h_+1): o[(X+i,rnd(y)+j)]=k if jenis<2 else (*(API[0] if nyala else API[2]),255)
    return o
def gambar_hawk(P,t=0,anak=None):
    """hawk.draw dengan busur di tangan depan (P['m'] 0 = pose diam, 1 = membidik), tali, dan panah"""
    f=Frame(m.h); b,bh,bq,tw=rnd(P['b']),rnd(P['bh']),rnd(P['bq']),P['tw']; ln=P.get('ln',0); hN,hF=m.hips(P); fl=P['fl']; mo=P.get('m',0)
    f.put(shift(m.QUIVER,rnd(-.35*tw+ln),bq)); sF=(58.8+.4*tw+ln*.8,50+b)
    AF,_,wf=m.armF.draw(sF,*P['aF'])
    if mo<.5: f.part(AF)
    x,y,k=P['lF']; L,_=leg_at(m.legF,hF,(m.CX+m.OXF+x,y),k); f.part(recolor(L,m.DK))
    x,y,k=P['lN']; L,_=leg_at(m.legN,hN,(m.CX+m.OXN+x,y),k); f.part(L)
    wv=lambda ph:(lambda d:(2.3*math.sin(2*math.pi*(2*fl)-ph-2.0*d)-.6)*d**1.3)
    f.part(shift(flap(m.TAILR,57,1,9,wv(1.9)),0,b)); f.part(shift(flap(m.TAILL,50,-1,8,wv(.4)),0,b))
    f.put(shift(shear(m.BODY,46,59,ln),0,b)); seal(f); f.put(shift(m.HEAD,rnd(ln),bh))
    if mo>=.5: f.part(AF)
    hx,hy=P['hd'] if 'hd' in P else (54.5+P['hx'],60+P['hy']); sN=(48.8-.4*tw+ln*.8,49+b)
    if mo>0:
        a=math.radians(P['aF'][1]); gx,gy=wf[0]+math.sin(a)*3.2,wf[1]+math.cos(a)*1.0; cx=lerp(55.5+P['hx']+ln*.4,gx,mo); cy=lerp(61+P['hy'],gy,mo); bw,ua,ub=busur(cx,cy,90*mo,P.get('p',0)); f.part(bw)
        if mo>.55:
            tali=(hx+1,hy) if P.get('tarik',0)>.5 else ((ua[0]+ub[0])/2+P.get('getar',0),(ua[1]+ub[1])/2); z={}
            for e in (ua,ub): fx.line(z,e[0],e[1],tali[0],tali[1],'d')
            f.put(z)
        if mo>=.98: f.part(AF)
    if anak: f.part(anak)
    el,wr=ik(sN,(hx,hy),6.2,6.4,-1); f.part(draw_strip(m.armN,sN,el,wr))
    if mo<=0: f.part(shift(tilt(m.BOWF,55,P['tl'],16),rnd(P['hx']),rnd(P['hy'])))
    else: f.part(art('jj\nfj',rnd(wr[0])-1,rnd(wr[1])-1))
    return f,(hx,hy)
def jurus(S):
    st=S.st; T=106; g=pose(st,hd=(54.5,61),m=0,p=0,tarik=0,getar=0); w=pose(g,b=1.6,bh=1.6,bq=1.6,lN=(-11.0,71,'flat'),lF=(9.0,71,'flat'),aF=(88,92),m=1)
    Q=(46.5,42.5); C=(53.4,48.4)       # tabung panah di punggung, pipi
    N=(62.5,51.4)
    K=[(0,g,None),(9,pose(w,m=1,hd=Q,ln=-.6,aF=(80,88)),ease),(12,pose(w,hd=(46.8,41.4),ln=-.4),ease),(17,pose(w,hd=N,b=2.0,ln=.4),ease),(18,pose(w,hd=N,b=2.0,ln=.4,tarik=1),lin),(25,pose(w,hd=C,b=2.2,bh=2.0,ln=-.8,p=1,tarik=1),ease),(29,pose(w,hd=(52.8,48.2),b=2.2,bh=2.0,ln=-1.0,p=1.05,tarik=1),ease),
       (30,pose(w,hd=(50.0,47.4),b=1.8,bh=1.4,ln=.6,p=-.25,getar=2),lin),(32,pose(w,hd=(48.6,45.6),b=1.6,bh=1.4,ln=.4,p=.1,getar=-1),ease),
       (35,pose(w,hd=Q,ln=-.2),ease),(37,pose(w,hd=(46.8,41.4),ln=-.2),ease),(41,pose(w,hd=N,ln=.4),ease),(42,pose(w,hd=N,ln=.4,tarik=1),lin),(47,pose(w,hd=C,b=2.2,bh=2.0,ln=-.8,p=1,tarik=1),ease),(50,pose(w,hd=(52.8,48.2),b=2.2,bh=2.0,ln=-1.0,p=1.05,tarik=1),ease),
       (51,pose(w,hd=(50.0,47.4),b=1.8,bh=1.4,ln=.6,p=-.25,getar=2),lin),(53,pose(w,hd=(48.6,45.6),b=1.6,ln=.4,p=.1,getar=-1),ease),
       (56,pose(w,hd=Q,ln=-.2),ease),(58,pose(w,hd=(46.8,41.4),ln=-.2),ease),(62,pose(w,hd=N,ln=.4),ease),(63,pose(w,hd=N,ln=.4,tarik=1),lin),(70,pose(w,hd=C,b=3.0,bh=3.0,ln=-1.2,p=1,tarik=1),ease),(76,pose(w,hd=(52.4,48.2),b=3.2,bh=3.2,ln=-1.4,p=1.1,tarik=1),ease),
       (77,pose(w,hd=(49.4,47.0),b=1.8,bh=1.2,ln=1.0,p=-.3,getar=2),lin),(80,pose(w,hd=(48.0,46.0),b=1.8,bh=1.6,ln=.4,p=.1,getar=-1),ease),(86,pose(w,hd=(48.6,50.0),b=1.8,bh=1.8,ln=0),ease),(97,pose(g,b=1.6,bh=1.6),ease),(105,g,ease)]
    memanah(S,'jurus',K,T,((12,30,0),(37,51,1),(58,77,2)),[82,148,50],saat=dict(lepas1=30,lepas2=51,lepas3=77,ledak=82))
def memanah(S,nama,K,T,TB,led=None,**opsi):
    """gambar rangkaian memanah: TB = (dicabut, dilepas, jenis panah 0 biasa / 1 listrik / 2 peledak), led = (saat, x, y) ledakannya"""
    Pt=lambda t:track(K,t); st=S.st; LJ=15; led=led or [T+99,148,50]; s0=fx.Sparks(4,34,led[1],led[2],5.0,-90,180,[API[0],API[1],API[2]],(9,20),.16,led[0],.94,2,73); s1=fx.Sparks(5,16,led[1],led[2],3.0,-90,180,[UNGU,(214,120,206)],(10,18),.10,led[0],.95,1,73)
    asap=fx.Puffs([(led[0]+1+i%4,led[1]+math.cos(i*.9)*7,led[2]+math.sin(i*.9)*6,math.cos(i*.9)*1.3,.5-math.sin(i*.9)*.9,3.2+.6*(i%3),15) for i in range(8)],[(206,196,206),(150,136,152),(96,84,104)])
    def anak_t(t):
        for a,z,j in TB:
            if a<=t<z: return j,z
        return None,None
    fr=[]
    for t in range(T):
        P=Pt(t); P['fl']=st['fl']+ease(t/(T-1)); un={}; ov={}; j,z=anak_t(t); an=None
        if j is not None:
            hx,hy=P['hd']; naik=t<z-LJ+1+3 and P.get('tarik',0)<.5 
            if P.get('tarik',0)>.5 or hx>58: an=panah(hx+1,hy,17,j,(t//2)%2)
            else:       # baru dicabut dari tabung: masih miring di tangan
                q=ease((hx-46.5)/(62.5-46.5)); a=math.radians(-62*(1-q)); an={}
                for i in range(18): an[(rnd(hx+1+math.cos(a)*i),rnd(hy+math.sin(a)*i))]='e' if i<16 else ('n' if j==0 else 'm' if j==1 else (*API[2],255))
        f,hd=gambar_hawk(P,t,an)
        if j is not None and P.get('tarik',0)>.5:
            X=hd[0]+19; Y=hd[1]
            if j==0 and t in(27,28,29): kilat(ov,X,Y,[2,4,2][t-27],PUTIH)
            if j==1: 
                for i in range(2): a=fx.random.Random(t//2*7+i).uniform(0,6.28); fx.drawbolt(ov,fx.bolt(X,Y,X+math.cos(a)*6,Y+math.sin(a)*6,t+i,1.6,4),A(ES,235))
            if j==2: k=(t-63)/14; fx.tarik(ov,t,X,Y,5,int(8*k)+2,1,13,API[1],8); fx.disc(ov,X,Y,1+1.6*k*((t//2)%2),A(API[0],220))
        for (a,z0,jn),y0 in zip(TB,(48.2,48.2,48.2)):
            q=t-z0
            if 0<=q<16:
                x=70+LJ*q
                if jn==2 and t>=led[0]: continue
                for i in range(26): ov[(rnd(x)-i,rnd(y0)+1)]=A((ES if jn==1 else API[1] if jn==2 else (222,214,236)),225*(1-i/26)) if x-i>66 else (0,0,0,0)
                w=Frame(m.h); w.part(panah(x,y0+1,17,jn,1)); im=w.rgba() if x<100 else None
                for (X,Y),c in panah(x,y0+1,17,jn,1).items(): ov[(X,Y)]=(*(m.h.P[c] if isinstance(c,str) else c[:3]),255)
                if jn==1:
                    for i in range(3): R=fx.random.Random(t*3+i); fx.drawbolt(ov,fx.bolt(x+4+i*6,y0+1,x-2+i*7,y0+1+R.uniform(-7,7),t+i,2,4),A(ES,230))
            if 0<=q<3: kilat(un,70,49,[7,5,3][q],(230,222,244))
        if t>=led[0]:
            q=t-led[0]; x,y=led[1],led[2]
            ledakan(ov,un,q,x,y,1.35,73,5,(API[3],API[2],API[1],API[0]),False)
            if q<14: r=8+34*(1-(1-q/14)**2); lingkar(un,x,y,r,A(API[0],240*(1-q/14)),2 if q<5 else 1); lingkar(un,x,y,r*.75,A((214,120,206),190*(1-q/14)),1,lambda d:(d*2+q*20)%90<40)
        for s_ in (asap,s0,s1):
            for zz,c in s_.at(t).items(): (un if s_ is asap else ov).setdefault(zz,c)
        fr.append(stage(f,un,ov))
    S.add(nama,fr,**opsi)
def serang(S):
    """serangan cepat: cabut satu panah, tarik, lepas"""
    st=S.st; T=46; g=pose(st,hd=(54.5,61),m=0,p=0,tarik=0,getar=0); w=pose(g,b=1.6,bh=1.6,bq=1.6,lN=(-11.0,71,'flat'),lF=(9.0,71,'flat'),aF=(88,92),m=1); Q=(46.5,42.5); C=(53.4,48.4); N=(62.5,51.4)
    K=[(0,g,None),(7,pose(w,m=1,hd=Q,ln=-.6,aF=(80,88)),ease),(9,pose(w,hd=(46.8,41.4),ln=-.4),ease),(13,pose(w,hd=N,b=2.0,ln=.4),ease),(14,pose(w,hd=N,b=2.0,ln=.4,tarik=1),lin),(20,pose(w,hd=C,b=2.4,bh=2.2,ln=-1.0,p=1,tarik=1),ease),(23,pose(w,hd=(52.6,48.2),b=2.4,bh=2.2,ln=-1.2,p=1.05,tarik=1),ease),
       (24,pose(w,hd=(50.0,47.4),b=1.8,bh=1.4,ln=.8,p=-.25,getar=2),lin),(27,pose(w,hd=(48.6,45.6),b=1.6,bh=1.4,ln=.4,p=.1,getar=-1),ease),(31,pose(w,hd=(48.8,50.0),b=1.8,bh=1.8,ln=0),ease),(39,pose(g,b=1.6,bh=1.6),ease),(45,g,ease)]
    memanah(S,'serang',K,T,((9,24,1),),saat=dict(lepas=24))
def gaya(S):
    st=S.st; T=78; g=pose(st,hd=(54.5,61)); Q=(46.5,42.5); H=(50.5,55.0)
    K=[(0,g,None),(8,pose(g,hd=Q,b=1.4,bh=1.4,aF=(-4,24)),ease),(11,pose(g,hd=(46.8,41.0),b=1.0,bh=.8,aF=(-4,22)),ease),(18,pose(g,hd=H,b=1.4,bh=1.6,aF=(-4,22)),ease),(38,pose(g,hd=(51.0,55.4),b=1.2,bh=1.4,aF=(-4,22)),ease),(41,pose(g,hd=(51.0,58.0),b=2.4,bh=2.6,aF=(-4,22)),ease),(44,pose(g,hd=(52.6,49.0),b=.6,bh=-.2,aF=(-4,22)),cepat),
       (56,pose(g,hd=(53.0,49.4),b=.8,bh=-.2,aF=(-4,22)),ease),(59,pose(g,hd=(52.4,54.6),b=2.0,bh=2.0,aF=(-4,22)),cepat),(66,pose(g,hd=Q,b=1.0,bh=.8,aF=(-4,22)),ease),(69,pose(g,hd=(46.4,44.2),b=1.2,bh=1.2,aF=(-4,24)),ease),(77,g,ease)]
    T0,T1=44,57
    def sudut(t): return -62 if t<14 else -62+(t-14)*(360*3+62)/24 if t<38 else 1080 if t<44 else 1080+(t-44)/13*720 if t<57 else 1800-(62*ease((t-59)/7)) if t>59 else 1800
    fr=[]
    for t in range(T):
        P=track(K,t); un={}; ov={}; an=None; hx,hy=P['hd']
        if 10<=t<69:
            if T0<=t<T1: u=(t-T0)/(T1-T0); px,py=52.6+.6*u,49-30*4*u*(1-u)*.9
            else: px,py=hx,hy
            a=math.radians(sudut(t)); an={}; geser=4 if 14<=t<38 or T0<=t<T1 else 2
            for i in range(-geser,18-geser): an[(rnd(px+1+math.cos(a)*i),rnd(py+math.sin(a)*i))]='i' if i<-geser+3 else 'e' if i<15-geser else 'n'
            if 15<=t<=40: pita(un,lambda q:(hx+1+math.cos(math.radians(sudut(q)))*(17-geser),hy+math.sin(math.radians(sudut(q)))*(17-geser)),t,4,[(0,(236,230,246)),(1,(196,150,206))],205)
            if T0<t<T1: pita(un,lambda q:(52.6+.6*(q-T0)/(T1-T0)+1+math.cos(math.radians(sudut(q)))*13,49-30*4*((q-T0)/(T1-T0))*(1-(q-T0)/(T1-T0))*.9+math.sin(math.radians(sudut(q)))*13),t,3,[(0,(236,230,246))],180)
        f=gambar_gaya(P,an); fr.append(stage(f,un,ov))
    S.add('gaya',fr)
def gambar_gaya(P,an):
    """busur tetap di tangan jauh; tangan dekat bebas memainkan panah"""
    f=Frame(m.h); b,bh,bq,tw=rnd(P['b']),rnd(P['bh']),rnd(P['bq']),P['tw']; hN,hF=m.hips(P); fl=P['fl']
    f.put(shift(m.QUIVER,rnd(-.35*tw),bq)); sF=(58.8+.4*tw,50+b); AF,_,_=m.armF.draw(sF,*P['aF']); f.part(AF)
    x,y,k=P['lF']; L,_=leg_at(m.legF,hF,(m.CX+m.OXF+x,y),k); f.part(recolor(L,m.DK))
    x,y,k=P['lN']; L,_=leg_at(m.legN,hN,(m.CX+m.OXN+x,y),k); f.part(L)
    wv=lambda ph:(lambda d:(2.3*math.sin(2*math.pi*(2*fl)-ph-2.0*d)-.6)*d**1.3)
    f.part(shift(flap(m.TAILR,57,1,9,wv(1.9)),0,b)); f.part(shift(flap(m.TAILL,50,-1,8,wv(.4)),0,b)); f.put(shift(m.BODY,0,b)); seal(f); f.put(shift(m.HEAD,0,bh))
    hx,hy=P['hd']; sN=(48.8-.4*tw,49+b); el,wr=ik(sN,(hx,hy),6.2,6.4,-1); lama=abs(hx-54.5)+abs(hy-61)<.8
    if not lama: f.part(shift(tilt(m.BOWF,55,P['tl'],16),rnd(P['hx']),rnd(P['hy'])))
    if an: f.part(an)
    f.part(draw_strip(m.armN,sN,el,wr))
    if lama: f.part(shift(tilt(m.BOWF,55,P['tl'],16),rnd(P['hx']),rnd(P['hy'])))
    else: f.part(art('jj\nfj',rnd(wr[0])-1,rnd(wr[1])-1))
    return f
def buat():
    from kisah_hawk import kisah
    S=Aksi('hawk'); serang(S); jurus(S); gaya(S); kisah(S); return S
if __name__=='__main__':
    S=buat(); lihat(S,'jurus',[0,3,6,9,12,15,18,21,25,29,30,31,33,37,41,47,50,51,53,60,66,72,76,77,79,81,82,83,85,88,92,96],k=3,cols=6); lihat(S,'gaya',[0,4,8,11,14,18,20,22,24,26,30,34,38,41,44,46,48,50,53,56,59,63,67,72],k=4,cols=8)
