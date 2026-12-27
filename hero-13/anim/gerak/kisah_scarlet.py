"""Scarlet Witch: lantai retak dan bebatuan terangkat mengelilinginya, bertabrakan jadi satu bola di atas kepalanya, diremas sampai tinggal setitik cahaya, lalu dibuka menjadi kupu-kupu."""
from kisah import *
from aksi_scarlet import *
from aksi_scarlet import m
T=226; RETAK_,NAIK,UCAP,KUMPUL,TUMBUK,REMAS,BUKA,TURUN=12,18,62,92,108,118,142,186
NB=[(44,40,54),(80,66,92),(112,96,124),(150,130,160),(196,172,200)]                    # batu dengan bayangan ungu
CX_=57.0
BATU_=[batu(200+i,r,r*.82,8,NB) for i,r in enumerate((8.5,5.0,6.8,4.0,7.4,5.6,3.6,6.0,4.6))]
# tiap batu: saat lepas dari lantai, jari-jari orbit, tinggi orbit, sudut awal, putaran sendiri
OR=[(20,40,44,20,3.0),(23,30,22,140,-5.0),(26,44,30,250,2.2),(29,34,58,75,6.0),(32,42,12,190,-2.6),(35,36,50,310,4.2),(38,28,8,45,-7.0),(41,46,36,115,3.4),(44,38,4,280,-4.8)]
def tepi_cahaya(o,part,x,y,c,a):
    for (u,v) in part:
        for d,e in ((1,0),(-1,0),(0,1),(0,-1)):
            if (u+d,v+e) not in part: o[(rnd(x)+u+d,rnd(y)+v+e)]=A(c,a)
    return o
KUPU=[seni(s,{'a':MU,'b':MJ,'c':MM,'d':MP}) for s in ("""
bb...bb
bcb.bcb
bccdccb
.bcdcb.
.bb.bb.""","""
.b...b.
.bb.bb.
.bcdcb.
..bdb..
..b.b..""","""
...b...
...b...
..bdb..
...d...
...b...""")]
KUPU=[{(x-3,y-2):c for (x,y),c in q.items()} for q in KUPU]
def kisah(S):
    st=pose(S.st,m=0,aN=(101,101),ln=0); g=pose(st,m=1); u_=dict(lN=(-4.6,68.6,'down'),lF=(3.0,66.4,'down')); atas=dict(aN=(-154,-196),aF=(156,196))
    K=[(0,st,None),(1,pose(st,m=1),lin),(8,pose(g,b=3.6,bh=4.2,aN=(-26,18),aF=(18,-4),hx=.6,hv=-.4,sk=.4),ease),(NAIK-2,pose(g,b=4.2,bh=5.0,aN=(-30,14),aF=(22,-8),hx=.8),ease),(30,pose(g,b=.4,bh=-.2,aN=(-66,-108),aF=(66,106),hx=1.6,hv=2.0,sk=-.8,**u_),ease),
       (46,pose(g,b=.2,bh=-.8,aN=(-82,-126),aF=(82,124),hx=1.0,hv=2.2,sk=.4,**u_),ease),(UCAP,pose(g,b=.4,bh=.2,ln=.6,aN=(-60,-96),aF=(84,112),hx=.6,hv=1.8,sk=-.4,**u_),ease),(78,pose(g,b=.4,bh=0,ln=.4,aN=(-70,-112),aF=(76,108),hx=1.4,hv=2.2,sk=.6,**u_),ease),(KUMPUL,pose(g,b=1.0,bh=1.0,ln=-.4,aN=(-52,-92),aF=(56,92),hx=.8,hv=1.2,sk=-.6,**u_),ease),
       (TUMBUK-3,pose(g,b=-.4,bh=-1.8,ln=-.4,hx=-1.4,hv=2.8,sk=.8,**atas,**u_),ease),(REMAS,pose(g,b=0,bh=-1.4,ln=-.2,aN=(-156,-200),aF=(158,200),hx=-.6,hv=2.6,sk=.2,**u_),ease),(130,pose(g,b=.8,bh=-.4,ln=0,aN=(-162,-214),aF=(164,212),hx=.6,hv=1.6,sk=-.4,**u_),ease),(BUKA-3,pose(g,b=1.6,bh=1.0,ln=0,aN=(-160,-216),aF=(162,214),hx=1.0,hv=1.0,sk=-.6,**u_),ease),
       (BUKA+2,pose(g,b=-.6,bh=-2.2,ln=-.6,aN=(-106,-128),aF=(106,128),hx=-2.0,hv=3.0,sk=1.4,**u_),cepat),(156,pose(g,b=-.2,bh=-1.6,ln=-.4,aN=(-96,-112),aF=(96,114),hx=-.8,hv=2.6,sk=.6,**u_),ease),(168,pose(g,b=.4,bh=.4,ln=.4,aN=(-30,-14),aF=(62,102),hx=.6,hv=1.8,**u_),ease),(TURUN-4,pose(g,b=.4,bh=.8,ln=.5,aN=(-28,-10),aF=(60,104),hx=1.0,hv=2.0,**u_),ease),
       (TURUN+8,pose(g,b=.6,bh=.2,aN=(-20,20),aF=(44,96),hx=.6,hv=1.6,lN=(-6.8,69.6,'down'),lF=(4.8,69.0,'down')),ease),(TURUN+14,pose(g,b=3.0,bh=3.2,aN=(30,66),aF=(24,60),hx=-.4,hv=-.6,sk=.5),cepat),(T-6,pose(g,b=1.1,bh=1.1,aN=(98,99),aF=(4,20),hx=.3),ease),(T-2,pose(st,m=1),ease),(T-1,st,lin)]
    dy0=alur([(0,0,None),(NAIK,0,None),(34,-13,ease),(KUMPUL,-12,ease),(TUMBUK,-15,ease),(BUKA,-11,ease),(BUKA+4,-17,cepat),(TURUN-4,-13,ease),(TURUN+11,0,berat),(T-1,0,None)]); mel=alur([(24,0,None),(38,1,ease),(TURUN-6,1,None),(TURUN+4,0,ease)]); dy=lambda t:dy0(t)+1.3*math.sin(t*.16)*mel(t)
    fas=alur([(0,0,None),(T-1,7,lin)]); terang=alur([(0,1,None),(16,1.4,ease),(44,1.9,ease),(TUMBUK,2.2,ease),(BUKA,3,ease),(BUKA+14,1.4,ease),(T-1,1,ease)])
    BX_,BY_=57.0,3.0                          # tempat bebatuan berkumpul (koordinat panggung)
    putar_=lambda t:(t-20)*2.0+.020*max(0,t-20)**2
    def di(i,t):
        """-> x, y, z (di depan / belakang badan), sudut putar"""
        t0,R,h,a0,w=OR[i]; a=math.radians(a0+putar_(t)); q=t-t0; u=ease(q/18); x0=CX_+math.cos(math.radians(a0+putar_(t0)))*R; ox=CX_+math.cos(a)*R; oy=h+math.sin(a)*R*.24-6; z=math.sin(a)
        x=x0+(ox-x0)*u; y=71+(oy-71)*u; k=berat(max(0,min(1,(t-KUMPUL-i*.6)/(TUMBUK-KUMPUL-3)))); s=1-k; x=BX_+(x-BX_)*(1-k); y=BY_+(y-BY_)*(1-k); return x,y,z,w*q*(1+2*k)
    gb=batu(77,17,16,11,NB); RB=alur([(TUMBUK-2,.70,None),(TUMBUK,1.0,cepat),(REMAS,.96,ease),(124,.72,berat),(128,.74,ease),(134,.40,berat),(137,.42,ease),(BUKA,.10,berat)])
    def kecil_(part,k):       # bola batunya menyusut tanpa mengaburkan pikselnya
        R=int(18*k)+1; return {(X,Y):part[(rnd(X/k),rnd(Y/k))] for X in range(-R,R+1) for Y in range(-R,R+1) if (rnd(X/k),rnd(Y/k)) in part}
    ker=fx.random.Random(4); butir=Serpih([(t0+ker.random()*3,di(i,t0)[0]+ker.uniform(-5,5),70,ker.uniform(-.8,.8),ker.uniform(-2.6,-1.0),KERIKIL[ker.randrange(5)] if ker.random()<.4 else {(0,0):NB[3]},ker.uniform(-14,14),26) for i,(t0,*_) in enumerate(OR) for _ in range(4)]
                 +[(TUMBUK+ker.random()*2,BX_+ker.uniform(-12,12),BY_+ker.uniform(-8,8),ker.uniform(-2.2,2.2),ker.uniform(-1.8,.4),KERIKIL[j%5],ker.uniform(-14,14),34) for j in range(16)],g=.20,lantai=72)
    deb=fx.Puffs([(t0,di(i,t0)[0]+(-1)**j*4,72,(-1)**j*.8,.4,2.2,13) for i,(t0,*_) in enumerate(OR) for j in range(2)]+[(TUMBUK+j%2,BX_+math.cos(j*.8)*14,BY_+math.sin(j*.8)*12,math.cos(j*.8)*1.6,-math.sin(j*.8)*1.2,2.8,15) for j in range(8)]+[(TURUN+11,46,72,-1.2,.3,2.0,11),(TURUN+11,66,72,1.2,.3,2.0,11)],[NB[4],NB[3],NB[2]])
    s1=fx.Sparks(4,44,BX_,BY_,4.0,-90,180,[MP,MM,MJ],(9,20),.05,BUKA,.93,2,73); s2=fx.Sparks(6,22,BX_,BY_,3.0,-90,180,[MP,MM,MJ],(6,14),.08,TUMBUK,.93,1,73)
    R=fx.random.Random(11); kup=[]                # kupu-kupu: (lahir, sudut, jarak, naik, laju putar, umur)
    for i in range(18): kup.append((BUKA+1+R.random()*4,R.uniform(0,6.28),R.uniform(20,56),R.uniform(-.34,.22),R.choice((-1,1))*R.uniform(.030,.055),R.uniform(40,64),R.randrange(6)))
    def kupu(k,t):
        t0,a,J,v,w,L,f=k; q=t-t0; r=J*(1-math.exp(-q*.075)); return BX_+math.cos(a+w*q)*r+2.2*math.sin(q*.31+f),BY_+8+math.sin(a+w*q)*r*.62+v*q+2.4*math.sin(q*.43+f*2)
    KH=(0,1,2,1)
    def gbr(P,t): return compose(aura2(fas(t),terang(t)),gambar_scarlet(P).rgba())
    def efek(t,P,un,ov,X,Y):
        hn,hf=tgn(P); hn,hf=(hn[0]+X,hn[1]+Y),(hf[0]+X,hf[1]+Y)
        if RETAK_-6<=t<BUKA:                    # sihir di kedua telapaknya
            k=min(1,(t-RETAK_+6)/8,(BUKA-t)/4)
            for j,h_ in enumerate((hn,hf)): bola(ov,h_[0],h_[1],(2.2+.5*math.sin(t*.8+j))*k,t+j*5)
        if RETAK_<=t<96:                         # retakan yang menyala di lantai
            q=t-RETAK_; k=min(1,q/10)*min(1,(96-t)/14); Rr=fx.random.Random(9)
            for s in (-1,1):
                for j in range(3):
                    x,y=CX_+s*4,72+(j-1)*.8
                    while abs(x-CX_)<(20+12*j)*min(1,q/12):
                        x2,y2=x+s*Rr.uniform(2,5),max(71,min(76,y+Rr.uniform(-1.4,1.4))); fx.line(un,x,y+1,x2,y2+1,A(MG,200*k)); fx.line(un,x,y,x2,y2,A(MJ if (int(x)+t//2)%5 else MP,235*k)); x,y=x2,y2
            for i in range(9): z=((t*1.3+i*7)%26)/26; Xp=CX_-38+i*9.4; un.setdefault((rnd(Xp),rnd(71-26*z)),A(MM,200*k*(1-z)))
        if 48<=t<BUKA:                           # lingkaran sihir di belakangnya
            k=min(1,(t-48)/12,(BUKA-t)/6); hx,hy=CX_,40+Y; r=27+1.2*math.sin(t*.13)
            fx.ring(un,hx,hy,r,r,A(MJ,150*k)); fx.ring(un,hx,hy,r-3,r-3,A(MM,120*k),gap=lambda d:(d+t*3)%30<9); segi(un,hx,hy,r-3,t*.035,A(MJ,120*k),3); segi(un,hx,hy,r-3,-t*.035+.5,A(MM,95*k),3)
            for j in range(6): a=t*.05+j*math.pi/3; [un.__setitem__((rnd(hx+math.cos(a)*r)+p,rnd(hy+math.sin(a)*r)+q),A(MP,230*k)) for p,q in ((0,0),(1,0),(-1,0),(0,1),(0,-1))]
        for i,(t0,*_) in enumerate(OR):          # bebatuan
            if t0<=t<TUMBUK-1:
                x,y,z,d=di(i,t); part=geserkan(BATU_[i],round(d/12)*12); o=ov if z>0 and y>-4 or t>=KUMPUL+8 else un; part={q:c for q,c in part.items() if rnd(y)+q[1]<=73}
                if t>t0+8 and (t+i*3)%9<3 and t<KUMPUL+10: h_=hf if x>CX_ else hn; fx.drawbolt(un,fx.bolt(h_[0],h_[1],x,y,t//2+i,2.6),A(MM,170))
                tempel(o,part,x,y); tepi_cahaya(o,part,x,y,MJ if (t+i*2)%10<7 else MM,150)
                for j in range(1,4): a=di(i,t-j*1.4); (o if j<2 else un).setdefault((rnd(a[0]),rnd(a[1])),A(MM,150-40*j)) if t-j*1.4>t0 else None
        if TUMBUK-1<=t<BUKA:                     # satu bola yang diremas
            k=RB(t); jx,jy=getar(t,.4+1.1*(1-k),5); x,y=BX_+jx,BY_+jy
            if k>.16:
                part=geserkan(kecil_(gb,k),round((t-TUMBUK)*(3+8*(1-k))/12)*12); n=1-k; part={q:(tuple(int(v+(w-v)*min(1,n*1.15)) for v,w in zip(c,MJ if c!=NB[0] else MP)) if n>.05 else c) for q,c in part.items()}
                fx.disc(un,x,y,17*k+3+math.sin(t*.9),A(MU,100)); tempel(ov,part,x,y); tepi_cahaya(ov,part,x,y,MP if t%4<2 else MM,230)
                Rr=fx.random.Random(t//3)
                for j in range(4): a=Rr.uniform(0,6.28); fx.drawbolt(ov,fx.bolt(x,y,x+math.cos(a)*16*k,y+math.sin(a)*15*k,t//3+j,2.2,4),A(MP,235))
            else: bola(ov,x,y,3.4+math.sin(t*1.6),t)
            fx.tarik(ov,t,x,y,8,int(8+22*(1-k)),16*k+2,30,MM if t%2 else MP,8)
            for h_ in (hn,hf): fx.drawbolt(un,fx.bolt(h_[0],h_[1],x,y+14*k,t//2+int(h_[0]),2.2,4),A(MM,220))
            for q0 in (119,129,137):             # tiap remasan mengirim satu denyut
                z=t-q0
                if 0<=z<8: lingkar(un,x,y,34-4*z,A(MP,60+22*z),1)
        if TUMBUK-1<=t<TUMBUK+4: kilat(ov,BX_,BY_,[13,11,7,4,2][t-TUMBUK+1],MP)
        if BUKA<=t<BUKA+15:
            q=t-BUKA; u=q/15; r=6+42*(1-(1-u)**2.2)
            if q<7: fx.disc(ov,BX_,BY_,[8,13,16,16,13,9,4][q],A(MJ,[255,235,205,160,110,70,30][q])); fx.disc(ov,BX_,BY_,[6,9,10,9,6,4,2][q],A(MP,[255,255,220,170,110,60,20][q]))
            lingkar(un,BX_,BY_,r,A(MP,240*(1-u)),2 if q<6 else 1); lingkar(un,BX_,BY_,r*.62,A(MJ,220*(1-u)),1,lambda d:(d+q*13)%60<18); fx.shock(un,CX_,72,r,MJ,170*(1-u))
        for k in kup:
            t0,a,J,v,w,L,f=k; q=t-t0
            if 0<=q<L:
                x,y=kupu(k,t); al=255*min(1,(L-q)/14); tempel(ov if (f%2==0) else un,KUPU[KH[(int(q*.7)+f)%4]],x,y,al,71)
                if t%3==f%3: un.setdefault((rnd(x-math.sin(q)),rnd(y+4)),A(MM,al*.6))
        if 160<=t<TURUN+8:                       # satu kupu-kupu hinggap di ujung jarinya, lalu pergi
            u=ease((t-160)/14); v=ease((t-TURUN+4)/12); x,y=hf[0]+2+(1-u)*22+v*16,hf[1]-3-(1-u)*22-v*26; jeda=u>=1 and v<=0; tempel(ov,KUPU[KH[(t//6 if jeda else t*7//10)%4]],x,y+(0 if jeda else 1.5*math.sin(t*.7)),255*min(1,(t-160)/5)*(1-v**3))
        for q,c in deb.at(t).items(): un.setdefault(q,c)
        for s in (butir,s1,s2):
            for q,c in s.at(t).items(): ov.setdefault(q,c)
    rakit(S,'kisah',K,T,gbr,efek,None,dy,saat=dict(ucap=UCAP,retak=RETAK_+2,tumbuk=TUMBUK,buka=BUKA))
    pudar_tepi(S)
if __name__=='__main__': S=Aksi('scarlet'); kisah(S); periksa(S)
