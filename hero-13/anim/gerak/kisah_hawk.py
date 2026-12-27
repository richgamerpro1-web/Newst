"""Hawkeye: tiga papan sasaran muncul di depan, di atas, dan di belakangnya. Tiga panah, tiga tengah. Panah keempat dilepas ke langit; sebuah dron menyelinap mendekat, dan panah itu jatuh tepat menembusnya."""
from kisah import *
from aksi_hawk import *
from aksi_hawk import m
T=216; TA,TB_,TC,TD=33,56,82,116; UCAP,JATUH,LEDAK=138,157,178        # saat tiap panah lepas
S1,S2,S3=(130,50),(112,8),(-18,50)                                      # papan: depan, atas (bergantung pada balon), belakang
PH=(238,232,224); PM=(214,62,62); PB_=(150,40,50); KY=[(66,42,34),(120,78,52),(160,110,70)]
def papan(o,x,y,k,goyang=0.0,balon=False,a=255,t=0):
    """papan sasaran bundar dilihat serong; k 0..1 = seberapa jauh ia sudah tegak"""
    if k<=0.02: return o
    if balon:
        by=y-28+1.2*math.sin(t*.13); bx=x+3*math.sin(t*.09)+goyang*.6
        for j in range(11): u=j/10; o[(rnd(bx+(x-bx)*u+math.sin(u*3)*1.0),rnd(by+9+(y-9-by-9)*u))]=A((206,198,214),a)
        fx.disc(o,bx,by,8.4,A((58,24,58),a),9.4); fx.disc(o,bx,by,7.4,A(UNGU,a),8.4); fx.disc(o,bx-1.4,by-1.6,5.0,A((186,84,172),a),5.6); fx.disc(o,bx-3,by-4,1.5,A((236,190,228),a)); o[(rnd(bx),rnd(by)+10)]=A((58,24,58),a)
    else:
        for s in (-1,1):
            for j in range(rnd(24*k)): q=j/24; o[(rnd(x+s*(1.5+6*q)),72-rnd(24*k)+j+1)]=A(KY[1] if s<0 else KY[0],a); o[(rnd(x+s*(1.5+6*q))+1,72-rnd(24*k)+j+1)]=A(KY[0],a)
    r=9.6; yy=y if balon else 72-(72-y)*k; w=.62*(1 if balon else 1); mir=goyang*.05
    for X in range(-8,9):
        for Y in range(-11,12):
            u,v=(X-mir*Y)/(r*w),Y/(r*(1 if balon else max(.12,k))); d=math.hypot(u,v)
            if d<=1.12: c=KY[0] if d>1.0 else PH if d>.78 else PM if d>.56 else PH if d>.36 else PM if d>.15 else (255,214,96); o[(rnd(x)+X,rnd(yy)+Y)]=A(tuple(int(q*(.86 if X>2 else 1)) for q in c),a)
        if X in(-6,-5): continue
    return o
def panah_di(o,x,y,arah,L=17,sisa=None,jenis=0,a=255):
    """anak panah dengan ujung di (x,y) dan menghadap arah (derajat, 0 = kanan, 90 = bawah); sisa = panjang yang masih terlihat"""
    r=math.radians(arah); c,s=math.cos(r),math.sin(r); P=m.h.P; n=sisa or L
    for i in range(n+1):
        j=i+(L-n); X,Y=x-c*(i),y-s*(i); o[(rnd(X),rnd(Y))]=A(P['n'] if j<2 else P['e'] if j%5 else P['g'],a)
        if L-3<=j: 
            for k in (-1,1): o[(rnd(X-s*k-c*.6),rnd(Y+c*k-s*.6))]=A(P['i'],a)
    if n==L:
        for k in (-1,1): o[(rnd(x-c*1.2-s*k),rnd(y-s*1.2+c*k))]=A(P['n'],a)
    return o
def busur2(cx,cy,phi,p):
    """busur() dengan lengkung yang mengikuti arah bidiknya"""
    a=math.radians(phi); c,s=math.cos(a),math.sin(a); o={}; w=max(0,min(1,phi/90))
    for X in range(-19,20):
        for Y in range(-19,20):
            u=X*c-Y*s; v=X*s+Y*c+3.4*p*w*(abs(u)/16)**2; q=m.BOWF.get((rnd(BC[0]+u),rnd(BC[1]+v)))
            if q: o[(rnd(cx)+X,rnd(cy)+Y)]=q
    f=lambda u,v:(cx+u*c+v*s,cy-u*s+v*c); return o,f(14.5,-4.5-3.0*p*w),f(-15.0,-4.5-3.0*p*w)
def bidikan(P,ada):
    """badan membidik dengan sudut naik P['e']; P['tr'] 0..1 = tarikannya. -> (gambar, ujung panah, arah)"""
    f=Frame(m.h); b,bh,bq,tw=rnd(P['b']),rnd(P['bh']),rnd(P['bq']),P['tw']; ln=P['ln']; hN,hF=m.hips(P); fl=P['fl']; mo=P['m']; e=P['e']; r=math.radians(e); D=(math.cos(r),-math.sin(r))
    f.put(shift(m.QUIVER,rnd(-.35*tw+ln),bq)); sF=(58.8+.4*tw+ln*.8,50+b); aF=(P['aF'][0]+e*mo,P['aF'][1]+e*mo); AF,_,wf=m.armF.draw(sF,*aF)
    if mo<.5: f.part(AF)
    x,y,k=P['lF']; L,_=leg_at(m.legF,hF,(m.CX+m.OXF+x,y),k); f.part(recolor(L,m.DK)); x,y,k=P['lN']; L,_=leg_at(m.legN,hN,(m.CX+m.OXN+x,y),k); f.part(L)
    wv=lambda ph:(lambda d:(2.3*math.sin(2*math.pi*(2*fl)-ph-2.0*d)-.6)*d**1.3)
    f.part(shift(flap(m.TAILR,57,1,9,wv(1.9)),0,b)); f.part(shift(flap(m.TAILL,50,-1,8,wv(.4)),0,b)); 
    a=math.radians(aF[1]); gx,gy=wf[0]+math.sin(a)*3.2,wf[1]+math.cos(a)*2.0; cx=lerp(55.5+P['hx']+ln*.4,gx,mo); cy=lerp(61+P['hy'],gy,mo); k=P['pg']; tr=P['tr']      # pg 0..1 = jari memegang talinya
    hd=P['hd']; nock=(cx-D[0]*(5.5+11.5*tr),cy-D[1]*(5.5+11.5*tr)); hx,hy=hd[0]+(nock[0]-hd[0])*k,hd[1]+(nock[1]-hd[1])*k; sN=(48.8-.4*tw+ln*.8,49+b); ujung_=None; an=None
    def busurnya():
        bw,ua,ub=busur2(cx,cy,(90+e)*mo,P['p']); f.part(bw)
        if mo>.55:
            z={}; tali=(hx+1,hy) if k>.5 else ((ua[0]+ub[0])/2+P['getar'],(ua[1]+ub[1])/2)
            for g in (ua,ub): fx.line(z,g[0],g[1],tali[0],tali[1],'d')
            f.put(z)
    tinggi=e>45 and mo>.9
    if tinggi: busurnya()          # membidik ke langit: busurnya di belakang kepala, tidak menutupi mukanya
    f.put(shift(shear(m.BODY,46,59,ln),0,b)); seal(f); f.put(shift(m.HEAD,rnd(ln-e*.012),bh+rnd(e*-.008)))
    if mo>=.5: f.part(AF)
    if ada:
        ar=-e if k>.5 or hd[0]>58 else 62*(1-ease((hd[0]-46.5)/16))*-1-e*ease((hd[0]-46.5)/16); q=math.radians(ar); ujung_=(hx+math.cos(q)*17.5,hy+math.sin(q)*17.5); an={}; panah_di(an,*ujung_,ar); an={z:(*c[:3],255) for z,c in an.items()}
    if mo>0:
        if not tinggi: busurnya()
        if mo>=.98: f.part(AF)
    if an: f.part(an)
    el,wr=ik(sN,(hx,hy),6.2,6.4,-1); f.part(draw_strip(m.armN,sN,el,wr))
    if mo<=0: f.part(shift(tilt(m.BOWF,55,P['tl'],16),rnd(P['hx']),rnd(P['hy'])))
    else: f.part(art('jj\nfj',rnd(wr[0])-1,rnd(wr[1])-1))
    return f.rgba(),ujung_
def kisah(S):
    st=S.st; g=pose(st,hd=(54.5,61),m=0,p=0,tr=0,pg=0,getar=0,e=0,ln=0); w=pose(g,b=1.6,bh=1.6,bq=1.6,lN=(-11.0,71,'flat'),lF=(9.0,71,'flat'),aF=(88,92),m=1); Q=(46.5,42.5); Q2=(46.8,41.2)
    K=[(0,g,None),(6,pose(g,b=.4,bh=-.2),ease),(13,pose(g,b=2.0,bh=2.2,bq=1.8,lN=(-10.4,71,'flat'),lF=(8.4,71,'flat')),ease)]
    def tembak(t0,lepas,e,pe,e2):       # cabut, pasang, tarik, tahan, lepas
        w1=pose(w,e=e); K.extend([(t0,pose(w,e=pe,hd=Q,ln=-.4,aF=(82,90)),ease),(t0+2,pose(w,e=pe,hd=Q2,ln=-.4),ease),(t0+6,pose(w1,hd=(60,51),ln=.3,pg=.2),ease),(t0+7,pose(w1,hd=(60,51),ln=.3,pg=1),lin),(lepas-4,pose(w1,ln=-.9,b=2.3,bh=2.1,p=1,tr=1,pg=1),ease),(lepas-1,pose(w1,ln=-1.1,b=2.4,bh=2.2,p=1.05,tr=1.03,pg=1),ease),
            (lepas,pose(w1,hd=(50.0,47.4+e*.05),b=1.8,bh=1.4,ln=.7,p=-.25,getar=2),lin),(lepas+2,pose(w1,hd=(48.6,45.6+e*.05),ln=.4,p=.1,getar=-1),ease)])
    tembak(17,TA,0,0,0); eB=math.degrees(math.atan2(50-S2[1],S2[0]-70)); tembak(40,TB_,eB,20,0); tembak(67,TC,0,8,0); tembak(97,TD,68,30,0)
    K+=[(TD+6,pose(w,e=60,hd=(48.6,48),ln=.2,bh=.4),ease),(TD+15,pose(g,b=1.0,bh=.4,m=0,e=0,hd=(53.4,60)),ease),(UCAP,pose(g,b=.6,bh=.2,hd=(54.5,61)),ease),(JATUH-2,pose(g,b=.8,bh=.6),ease),(JATUH+1,pose(g,b=1.8,bh=1.8,ln=-.6),cepat),(JATUH+8,pose(g,b=.6,bh=.2),ease),(LEDAK-1,pose(g,b=.8,bh=.4),ease),(LEDAK+2,pose(g,b=1.6,bh=1.4,ln=-.8),cepat),(LEDAK+12,pose(g,b=.6,bh=.4),ease),(LEDAK+22,pose(g,b=1.1,bh=1.3,ln=-.3),ease),(T-6,pose(g,b=.5,bh=.3),ease),(T-1,g,ease)]
    Pt=lambda t:track(K,t); LJ=15
    def hadap(t): return 1 if t<60 or t>=93 else -1 if 64<=t<89 else math.cos(math.pi*(t-60)/4) if t<64 else -math.cos(math.pi*(t-89)/4)
    cer=lambda x:110-x
    def data(t):
        P=Pt(t); P['fl']=st['fl']+ease(t/(T-1)); ada=any(a-0<=t<b for a,b in ((19,TA),(42,TB_),(69,TC),(99,TD))); w_=min(1,t/8,max(0,(T-9-t)/9)); P['b']+=.45*math.sin(2*math.pi*t/20)*w_; P['bh']+=.5*math.sin(2*math.pi*(t-4)/20)*w_; return bidikan(P,ada)
    G={}
    def lepasan(t):      # tempat ujung panah sesaat sebelum dilepas
        if t not in G: G[t]=data(t-1)[1]
        return G[t]
    a=lepasan(TA); b=lepasan(TB_); c=lepasan(TC); d=lepasan(TD); c=(cer(c[0]),c[1])
    def terbang(p0,p1,q): D=math.hypot(p1[0]-p0[0],p1[1]-p0[1]); return D/LJ,(p0[0]+(p1[0]-p0[0])*min(1,q*LJ/D),p0[1]+(p1[1]-p0[1])*min(1,q*LJ/D)),math.degrees(math.atan2(p1[1]-p0[1],p1[0]-p0[0]))
    XD,YD=90,34
    def dr_(t):          # dron yang menyelinap
        u=ease((t-122)/26); return 136+(XD-136)*u+1.5*math.sin(t*.4),-16+(YD+16)*u+(1-u)*10*math.sin(t*.21)
    tegak=lambda t,t0,t1:(min(1.0,max(0,(t-t0)/5))+.16*math.sin(min(1,max(0,(t-t0-5)/8))*2*math.pi)*(1 if t-t0<13 else 0)) if t<t1 else 1-ease((t-t1)/9)
    hit=[]
    for (p0,s_,q0) in ((a,S1,TA),(b,S2,TB_),(c,S3,TC)): hit.append(q0+terbang(p0,s_,0)[0])
    rong=Serpih(rongsok(LEDAK,XD,66,5,7,.9,umur=(20,28))+[(h,s_[0],s_[1],R_*.5,-1.4,{(0,0):KY[2]},9,18) for h,s_ in zip(hit,(S1,S2,S3)) for R_ in (-2,-1,1,2)])
    sp=[fx.Sparks(70+i,4,XD,64,1.8,-90,70,[JT,AK,ES],(5,10),.14,JATUH+3+i*4,.94,1,73) for i in range(5)]+[fx.Sparks(80,18,XD,34,3.2,-90,120,[JT,AK,PUTIH],(6,13),.16,JATUH-1,.94,1,73)]
    deb=fx.Puffs([(JATUH,XD-4,72,-1.4,.3,2.2,14),(JATUH,XD+4,72,1.4,.3,2.2,14),(LEDAK+2,XD-3,66,-.6,.7,2.6,18),(LEDAK+3,XD+3,64,.6,.8,2.8,18)],DEBU)
    fr=[]
    for t in range(T):
        im,uj_=data(t); im=pusing(im,55,hadap(t)) if hadap(t)<1 else im; un={}; ov={}
        for i,(s_,t0,h,ar) in enumerate(((S1,4,hit[0],0),(S2,8,hit[1],None),(S3,12,hit[2],180))):
            pergi=(190,78,102)[i]; k=tegak(t,t0,pergi); q=t-h; go=(7*math.exp(-q*.13)*math.cos(q*.75) if q>=0 else 0); by=0
            if i==1: k=min(1,max(0,(t-t0)/12)); by=60*(1-ease(k)); by=(1-ease(k))*-30 if t<pergi else -34*((t-pergi)/14)**1.6; al=255*(1 if t<pergi+4 else max(0,1-(t-pergi-4)/10))*min(1,k*2)
            else: al=255*(1 if t<pergi+4 else max(0,1-(t-pergi-4)/8))
            sx,sy=s_[0]+go*(.5 if i==1 else .12),s_[1]+by
            if al>0 and k>0: papan(un,sx,sy,1 if i==1 else k,go,i==1,al,t)
            if q>=0 and al>0 and k>.5: aa=ar if ar is not None else terbang(b,S2,0)[2]; panah_di(un,sx+math.cos(math.radians(aa))*3,sy+math.sin(math.radians(aa))*3+(1-k)*20*(i!=1),aa+go*.5,17,13,a=al)
            if 0<=q<4: kilat(ov,sx,sy,[8,6,4,2][int(q)],PUTIH); 
            if 0<=q<7: lingkar(ov,sx,sy,4+2.6*q,A((255,236,190),220-30*q),1)
        for p0,p1,q0 in ((a,S1,TA),(b,S2,TB_),(c,S3,TC)):       # panah yang sedang terbang
            q=t-q0; L,(x,y),ar=terbang(p0,p1,q)
            if 0<=q<L:
                r=math.radians(ar)
                for i in range(26):
                    X,Y=x-math.cos(r)*(17+i),y-math.sin(r)*(17+i)
                    if (X-p0[0])*math.cos(r)+(Y-p0[1])*math.sin(r)>-6: un[(rnd(X),rnd(Y))]=A((226,220,240),200*(1-i/26))
                panah_di(ov,x,y,ar)
            if 0<=q<3: kilat(un,p0[0]-(17*math.cos(math.radians(ar))),p0[1]-(17*math.sin(math.radians(ar))),[6,4,2][q],(230,222,244))
        q=t-TD                                   # panah ke langit, lalu jatuh
        if 0<=q<9: r=math.radians(-68); x,y=d[0]+math.cos(r)*13*q,d[1]+math.sin(r)*13*q; panah_di(ov,x,y,-68); [un.__setitem__((rnd(x-math.cos(r)*(17+i)),rnd(y-math.sin(r)*(17+i))),A((226,220,240),200*(1-i/22))) for i in range(22) if y-math.sin(r)*(17+i)<d[1]+4]
        if 122<=t<JATUH: x,y=dr_(t); dron(ov,x,y,t,-1.5*(1-ease((t-122)/26)),255,(255,90,84) if t>146 else JG,t>146)
        if 148<=t<JATUH-1 and t%6<3: x,y=dr_(t); bidik(ov,60,40,7,(255,90,84),150)       # dron itu mengira ia yang membidik
        z=t-(JATUH-4)
        if 0<=z<4: y=-74+(YD+12+74)*(z+1)/4; panah_di(ov,XD,y,90); [un.__setitem__((XD,rnd(y-17-i)),A((226,220,240),220*(1-i/34))) for i in range(34)]
        if JATUH<=t<LEDAK:
            q=t-JATUH; y=min(66,YD+(66-YD)*min(1,(q+1)/2)); dron(ov,XD,y,0,2.2*math.sin(q*1.9)*math.exp(-q*.2)+1.6,255,JG if q%7<4 and q<16 else B0,lantai=73); panah_di(ov,XD+1,min(72,y+7),90)
        if JATUH-1<=t<JATUH+3: kilat(ov,XD,YD,[10,8,5,2][t-JATUH+1],PUTIH)
        if JATUH+1<=t<JATUH+10: u=(t-JATUH-1)/9; fx.shock(un,XD,72,6+18*(1-(1-u)**2),PUTIH,210*(1-u))
        ledakan(ov,un,t-LEDAK,XD,65,.72,73,8,ombak=False)
        for s_,o in ((deb,un),(rong,ov)):
            for z_,c_ in s_.at(t).items(): o.setdefault(z_,c_)
        for s_ in sp:
            for z_,c_ in s_.at(t).items(): ov.setdefault(z_,c_)
        fr.append(stage(im,un,ov))
    h=[int(math.ceil(x)) for x in hit]; S.add('kisah',fr,saat=dict(ucap=LEDAK+8,satu=h[0],dua=h[1],tiga=h[2],jatuh=JATUH,ledak=LEDAK))
    pudar_tepi(S)
if __name__=='__main__': S=Aksi('hawk'); kisah(S); periksa(S)
