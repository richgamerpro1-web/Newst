"""Vision: naik, membentangkan bola jaring cahaya dari batu di dahinya, menahan hujan peluru, melipat bola itu kembali ke dahinya, lalu menembakkannya ke langit; yang turun hanya serpih cahaya yang jinak."""
from kisah import *
from aksi_vision import *
from aksi_vision import m
T=226; NAIK,JARING,PENUH,LIPAT,TEMBAK,PADAM,UCAP,TURUN=10,30,54,112,132,156,172,196
PX,PY=57.0,49.0                                             # pusat bola (koordinat badan)
def simpul(n=46):
    """titik-titik merata di permukaan bola dan sambungan ke tetangga terdekatnya"""
    g=math.pi*(3-math.sqrt(5)); P=[]
    for i in range(n): y=1-2*(i+.5)/n; r=math.sqrt(1-y*y); P.append((math.cos(g*i)*r,y,math.sin(g*i)*r))
    E=set()
    for i,a in enumerate(P):
        for j in sorted(range(n),key=lambda j:sum((p-q)**2 for p,q in zip(a,P[j])))[1:5]: E.add((min(i,j),max(i,j)))
    return P,sorted(E)
SP_,SE=simpul()
def jaring(un,ov,cx,cy,R,t,k,denyut=(),lipat=0.0):
    """bola jaring yang berputar: sisi belakangnya di balik badan. denyut = [(simpul, umur)] = tempat yang baru dihantam"""
    a=t*.045; c,s=math.cos(a),math.sin(a); tl=.32; ct,st_=math.cos(tl),math.sin(tl); Q=[]
    for (x,y,z) in SP_: X=x*c+z*s; Z=-x*s+z*c; Y=y*ct-Z*st_; Z=y*st_+Z*ct; Q.append((cx+X*R,cy+Y*R,Z))
    n=len(SP_); muncul=lambda i:max(0,min(1,k*2.0-((SP_[i][1]+1)*.5)))
    for i,j in SE:
        u=min(muncul(i),muncul(j))
        if u<=0: continue
        (x0,y0,z0),(x1,y1,z1)=Q[i],Q[j]; z=(z0+z1)/2; o=ov if z>.12 else un; x1,y1=x0+(x1-x0)*u,y0+(y1-y0)*u; nyala=max([0]+[(1-abs(q*.17-math.dist(SP_[h],SP_[i]))*3.4)*(1-q/10) for h,q in denyut if q<10]); L=int(max(abs(x1-x0),abs(y1-y0)))+1
        for q in range(L+1):
            X,Y=rnd(x0+(x1-x0)*q/L),rnd(y0+(y1-y0)*q/L); al=(78+80*(z+1)/2+150*max(0,nyala))*min(1,u*1.5); alir=((q/L+t*.09+i*.37)%1)<.16
            if o is ov and not alir and nyala<=0: al*=.62
            if Y<=73: o[(X,Y)]=A(KM if alir or nyala>.4 else KU if z>0 else KE,min(255,al*(1.7 if alir else 1)))
    for i,(x,y,z) in enumerate(Q):
        u=muncul(i)
        if u<=0 or y>72: continue
        o=ov if z>.12 else un; b=(i*7+t//3)%n<4; o[(rnd(x),rnd(y))]=A(KM,(170 if z<0 else 240)*u)
        if b or z>.55: [o.setdefault((rnd(x)+p,rnd(y)+q),A(KU if z>0 else KE,(200 if b else 130)*u)) for p,q in ((1,0),(-1,0),(0,1),(0,-1))]
    return Q
def heksa(o,x,y,r,c,a):
    q=[(x+math.cos(math.pi/6+i*math.pi/3)*r,y+math.sin(math.pi/6+i*math.pi/3)*r) for i in range(6)]
    for p,s in zip(q,q[1:]+q[:1]): fx.line(o,p[0],p[1],s[0],s[1],A(c,a))
    return o
def kisah(S):
    st=S.st; u_=dict(lN=(-3.4,69.6,'down'),lF=(2.8,67.4,'down')); w=pose(st,lN=(-6.6,71,'flat'),lF=(6.0,71,'flat'))
    K=[(0,st,None),(NAIK-2,pose(st,b=2.4,bh=3.0,aN=(-16,8),aF=(16,26)),ease),(20,pose(st,b=0,bh=-.4,aN=(-30,-14),aF=(28,20),**u_),ease),(JARING,pose(st,b=.4,bh=.8,ln=-.4,aN=(-24,60),aF=(24,96),**u_),ease),(JARING+6,pose(st,b=.4,bh=.8,ln=-.4,aN=(-22,66),aF=(26,100),**u_),ease),
       (PENUH-4,pose(st,b=-.2,bh=-1.2,ln=0,aN=(-88,-104),aF=(86,104),**u_),cepat),(66,pose(st,b=0,bh=-.8,aN=(-82,-96),aF=(82,98),**u_),ease),(78,pose(st,b=.4,bh=.2,ln=.6,aN=(-70,-84),aF=(92,96),**u_),ease),(98,pose(st,b=.2,bh=0,ln=.4,aN=(-74,-88),aF=(90,98),**u_),ease),(LIPAT-2,pose(st,b=-.2,bh=-1.0,aN=(-96,-116),aF=(94,116),**u_),ease),
       (LIPAT+12,pose(st,b=1.2,bh=2.0,ln=-.6,aN=(-18,100),aF=(22,104),lN=(-2.4,68,'down'),lF=(2.6,65,'down')),ease),(TEMBAK-3,pose(st,b=1.8,bh=2.8,ln=-1.2,aN=(-20,96),aF=(20,100),lN=(-2.4,67.4,'down'),lF=(2.6,64.6,'down')),ease),
       (TEMBAK,pose(st,b=-.6,bh=-1.8,ln=-1.6,aN=(-62,-40),aF=(56,40),lN=(-4.0,70,'down'),lF=(3.6,68,'down')),cepat),(PADAM-6,pose(st,b=-.4,bh=-1.6,ln=-1.4,aN=(-66,-46),aF=(60,46),lN=(-4.0,70,'down'),lF=(3.6,68,'down')),ease),(PADAM+4,pose(st,b=.4,bh=.4,ln=0,aN=(-26,-8),aF=(26,30),**u_),ease),
       (UCAP,pose(st,b=.2,bh=.6,ln=.2,aN=(-18,-2),aF=(34,104),**u_),ease),(TURUN-6,pose(st,b=.4,bh=1.0,ln=.2,aN=(-18,-2),aF=(36,108),**u_),ease),(TURUN+6,pose(st,b=.2,bh=0,aN=(-24,-10),aF=(22,30),**u_),ease),(TURUN+16,pose(w,b=2.0,bh=2.4,aN=(-16,2),aF=(14,24)),ease),(T-1,st,ease)]
    dy0=alur([(0,0,None),(NAIK,0,None),(28,-17,ease),(TEMBAK-3,-18,ease),(TEMBAK+2,-12,cepat),(PADAM,-14,ease),(TURUN-4,-13,ease),(TURUN+14,0,ease),(T-1,0,None)]); mel=alur([(20,0,None),(34,1,ease),(TURUN-4,1,None),(TURUN+6,0,ease)]); dy=lambda t:dy0(t)+1.3*math.sin((t-22)*.17)*mel(t)
    Pt=lambda t:track(K,t)
    kn=S.kain(Pt,T,None,dy,lambda i,k,t:((-9*mel(t)*(1+.5*math.sin(t*.16+k*.4))-26*math.exp(-((t-PENUH+4)/6)**2)*(1 if t>JARING else 0)+18*math.exp(-((t-LIPAT-8)/7)**2)-30*math.exp(-((t-TEMBAK-3)/6)**2))*(k/8),(5*math.exp(-((t-22)/7)**2)-9*math.exp(-((t-TEMBAK-4)/7)**2)-6*math.exp(-((t-TURUN-4)/9)**2))*(k/8)),akhir=22)
    R0=alur([(JARING,2,None),(JARING+8,9,ease),(PENUH,37,cepat),(LIPAT-2,39,ease),(LIPAT+14,3,berat),(TEMBAK,2,ease)]); luas=alur([(JARING+2,0,None),(PENUH+2,1.02,ease),(T,1.02,None)])
    tuju=lambda t:ease((t-LIPAT)/14)          # bola melipat ke dahinya
    # peluru yang datang dari segala arah: (saat kena, sudut datang)
    PL=[(62,-20),(67,18),(71,-48),(74,160),(78,-8),(81,-130),(84,28),(88,-34),(91,190),(95,4),(98,-62)]
    def pusat(t,P): x,y=dahi(P); k=tuju(t); return PX+rnd(P['ln'])+(x-PX)*k,PY+dy(t)+(y-PY)*k
    def titik(sd,R,cx,cy): a=math.radians(sd); return cx+math.cos(a)*R,cy+math.sin(a)*R
    def dekat(sd):       # simpul yang paling dekat dengan arah itu pada saat kena
        h=next(q for q,s in PL if s==sd); a=h*.045; c,s=math.cos(a),math.sin(a); tl=.32; X0,Y0=math.cos(math.radians(sd)),math.sin(math.radians(sd))
        return min(range(len(SP_)),key=lambda i:(SP_[i][0]*c+SP_[i][2]*s-X0)**2+(SP_[i][1]*math.cos(tl)-(-SP_[i][0]*s+SP_[i][2]*c)*math.sin(tl)-Y0)**2-(-SP_[i][0]*s+SP_[i][2]*c)*.2)
    SM={sd:dekat(sd) for _,sd in PL}
    sal=[]; R=fx.random.Random(8)            # serpih cahaya yang turun sesudah sinarnya padam
    for i in range(54): sal.append((TEMBAK+8+R.random()*46,59+R.uniform(-46,50),-66+R.random()*34,R.uniform(1.0,1.75),R.uniform(0,6.28),R.uniform(1.5,4.5),R.randrange(3)))
    pantul=Serpih([(q,*titik(sd,38,PX,PY-17),math.cos(math.radians(sd))*1.2+R.uniform(-.5,.5),math.sin(math.radians(sd))*1.0-1.0,{(0,0):JG,(1,0):B2,(-1,0):B1},R.uniform(-20,20),26) for q,sd in PL],g=.2)
    deb=fx.Puffs([(NAIK+2,46,72,-1.3,.3,2.0,14),(NAIK+2,64,72,1.3,.3,2.0,14),(TURUN+14,46,72,-1.0,.25,1.8,8),(TURUN+14,64,72,1.0,.25,1.8,8)],DEBU)
    def gbr(P,t):
        im=S.G(P,0,kn(t)); k=.5*math.exp(-((t-TEMBAK-10)/12)**2)+.30*(ease((t-PENUH+6)/8)*(1-ease((t-LIPAT-10)/8)))
        if k>.02: a=im[...,:3].astype(float); l=a.mean(-1,keepdims=True)/255; im=im.copy(); s=im[...,3]>0; im[...,:3][s]=np.clip(np.round(a+(np.array(KM)*(.35+.65*l)-a)*.42*k),0,255).astype(np.uint8)[s]
        return im
    def efek(t,P,un,ov,X,Y):
        x,y=dahi(P); y+=Y; cx,cy=pusat(t,P); R_=R0(t)
        if NAIK+6<=t<JARING+4: k=(t-NAIK-6)/(JARING-NAIK-2); fx.tarik(ov,t,x,y,4,int(5+12*k),2,20-5*k,KU,10); kilat(ov,x,y,1+int(4*k),KU)
        if JARING<=t<TEMBAK-2:
            den=[(SM[sd],t-q) for q,sd in PL if 0<=t-q<14]; jaring(un,ov,cx,cy,R_,t,luas(t),den)
            if t<PENUH: fx.line(ov,x,y,cx,cy-R_*.6,A(KM,150)); fx.line(ov,x,y,cx+R_*.7,cy,A(KU,130)); fx.line(un,x,y,cx-R_*.7,cy,A(KU,130)); kilat(ov,x,y,4+int(1.5*math.sin(t)),KU)
            elif t<LIPAT: kilat(ov,x,y,2+(t//4)%2,KU)
            if t<LIPAT: fx.shock(un,PX,72,min(R_,34)*.9,KE,90)
        for q,sd in PL:
            z=t-q; a=titik(sd,39,cx,cy) if -6<=z<9 else None
            if a is None: continue
            if z<0: b=titik(sd,39+54,cx,cy); peluru(ov,b[0],max(-72,b[1]),a[0],a[1],(z+6)/6,14,JT,JG)
            else:
                r=2+1.0*z
                if z<4: kilat(ov,a[0],a[1],[7,5,3,2][z],KM)
                if a[1]<70: heksa(ov,a[0]-math.cos(math.radians(sd))*2,a[1]-math.sin(math.radians(sd))*2,r,KM if z<4 else KU,235*(1-z/9)); heksa(ov,a[0]-math.cos(math.radians(sd))*2,a[1]-math.sin(math.radians(sd))*2,r*.55,KU,190*(1-z/9))
        if LIPAT+6<=t<TEMBAK: k=(t-LIPAT-6)/(TEMBAK-LIPAT-6); fx.disc(ov,x,y,1.2+2.6*k,A(KM)); kilat(ov,x,y,5+int(6*k)+t%2,KU); fx.tarik(ov,t,x,y,9,int(10+16*k),3,26-8*k,KU,8); fx.ring(un,x,y,30*(1-k)+4,30*(1-k)+4,A(KE,190*k))
        if TEMBAK<=t<PADAM:                      # sinar ke langit
            k=min(1,(t-TEMBAK+1)/3,(PADAM-t)/7); u=min(1,(t-TEMBAK+1)/3); X1,Y1=x+16,-74; sinar(ov,un,x+.5,y-1,x+(X1-x)*u,y+(Y1-y)*u,3.4*k,t,1); kilat(ov,x,y,int(8+3*math.sin(t*1.7)),KU)
            for j in range(3): q=((t-TEMBAK)*.055+j/3)%1; yy=y+(Y1-y)*q; xx=x+(X1-x)*q; fx.ring(ov,xx,yy,5+9*q,1.6+2.4*q,A(KM,220*(1-q)*k))
            if t<TEMBAK+8: q=t-TEMBAK; lingkar(un,x,y,6+4*q,A(KM,230-28*q),2 if q<3 else 1)
        for t0,x0,y0,v,f,am,jn in sal:           # serpih cahaya turun berayun
            q=t-t0
            if q<0: continue
            yy=y0+v*q+.4*math.sin(q*.1+f); xx=x0+am*math.sin(q*.07+f); al=min(1,q/8)*(1 if yy<70 else 0)*min(1,(T-6-t)/16)
            if al<=0 or yy>71: continue
            c=(KM,KU,HB)[jn]; o=ov if jn==0 else un; o[(rnd(xx),rnd(yy))]=A(c,235*al)
            if (int(q*.25)+jn)%3==0: [o.setdefault((rnd(xx)+a,rnd(yy)+b),A(c,120*al)) for a,b in ((1,0),(-1,0),(0,1),(0,-1))]
        if UCAP-8<=t<TURUN+2:                    # satu serpih hinggap di telapaknya
            b_=rnd(P['b']); sf=(60.6+.5*P['tw']+P['ln'],45+b_); _,wr=m.armF.joints(sf,*P['aF']); a=math.radians(P['aF'][1]); hx,hy=wr[0]+math.sin(a)*3+1,wr[1]+math.cos(a)*3-4+Y; u=ease((t-UCAP+8)/14); k=min(1,(TURUN+2-t)/8); hx+=(1-u)*16*math.sin(u*5); hy-=(1-u)*40
            heksa(ov,hx,hy,3.2+.4*math.sin(t*.4),KU,190*k); kilat(ov,hx,hy,2+(t//5)%2,KM)
        for q,c in deb.at(t).items(): un.setdefault(q,c)
        for q,c in pantul.at(t).items(): ov.setdefault(q,c)
    rakit(S,'kisah',K,T,gbr,efek,None,dy,saat=dict(ucap=UCAP,kena1=62,kena2=74,kena3=84,sinar=TEMBAK))
    pudar_tepi(S)
if __name__=='__main__': S=Aksi('vision'); kisah(S); periksa(S)
