"""War Machine: kawanan dron mengepung; ia mengunci semuanya, lalu menghabisinya dengan meriam bahu, tembakan pergelangan tanpa menoleh, dan roket kawanan."""
from kisah import *
from aksi_war import *
from aksi_war import m
T=216; UCAP,TEMBAK,ROKET,JATUH,HABISI=60,70,110,148,166
# dron: tempat melayangnya, saat ia terkunci, saat ia kena
DR=[((118,36),30,73),((128,14),35,82),((104,-6),40,92),((-4,28),45,103),((-12,2),50,126),((44,-20),55,130)]
def jalur(i,t):
    """turun dari atas dengan melengkung, lalu melayang gelisah"""
    (x,y),_,_=DR[i]; u=min(1,max(0,(t-1-i*1.4)/22)); k=1-(1-u)**2.6; s=1 if x>55 else -1; X=x+s*10*(1-k); Y=-84+(y+84)*k; w=min(1,u*1.4)
    return X+(3.2*math.sin(t*.17+i*1.9))*w,Y+(2.4*math.sin(t*.23+i*2.7))*w
def bahu(P,n=True): b=rnd(P['b']); ln=P['ln']; return (46.8+ln*.85-.7*P['tw'],45+b) if n else (57.2+ln*.85+.5*P['tw'],46+b)
def kisah(S):
    st=S.st; w=pose(st,lN=(-7.8,71,'flat'),lF=(7.4,71,'flat')); siap=pose(w,b=2.6,bh=2.6,ln=.4,aN=(-26,20),aF=(26,54),gy=.6,gx=0)
    a2=arahkan((47,48),*jalur(2,92)); a3=arahkan((47,48),*jalur(3,103))
    lur=pose(w,b=3.0,bh=2.6,ln=.6,aN=(a2,a2),aF=(-18,34),gy=1.2); blk=pose(w,b=3.0,bh=3.2,ln=1.0,aN=(a3,a3),aF=(24,60),gy=1.4)
    K=[(0,st,None),(7,pose(w,b=1.6,bh=.6,ln=-.4,aN=(-18,10),aF=(18,30),gy=-.4),ease),(13,pose(w,b=3.6,bh=3.6,ln=.8,aN=(-28,20),aF=(30,56),gy=3.0),ease),(20,pose(siap,gy=-1.4,gx=.8,b=2.2,bh=1.8),cepat),(30,siap,ease),(52,pose(siap,b=2.2,bh=1.8,ln=-.2),ease),
       (UCAP+4,pose(siap,b=2.0,bh=1.4,ln=-.4,aN=(-20,8),aF=(20,40)),ease),(TEMBAK-1,pose(siap,b=3.8,bh=4.0,ln=1.4,gy=2.6),ease)]
    tm=[TEMBAK+3*i for i in range(6)]
    for q in tm: K+=[(q,pose(siap,b=3.8,bh=4.2,ln=0,gx=-2.2,gy=1.6,aN=(-30,26)),lin),(q+2,pose(siap,b=3.6,bh=4.0,ln=1.2,gy=2.2,aN=(-28,22)),ease)]
    K+=[(89,pose(lur,b=2.8,bh=2.2),ease),(91,pose(lur,ln=1.0),ease),(92,pose(lur,ln=-1.2,aN=(a2-10,a2+16),b=2.4),lin),(95,pose(lur,ln=.2),ease),(100,pose(blk,ln=1.2),ease),(102,pose(blk,ln=.6),ease),(103,pose(blk,ln=2.4,aN=(a3+12,a3-14),b=2.6),lin),(106,pose(blk,ln=1.2,b=3.4,bh=3.8),ease)]
    rk=pose(w,b=7.0,bh=8.0,ln=3.2,aN=(16,56),aF=(32,68),gx=0,gy=7.2)
    K+=[(ROKET-1,rk,ease),(ROKET+1,pose(rk,b=8.4,bh=9.6,gy=9.0),lin),(ROKET+16,pose(rk,b=8.0,bh=8.8,gy=8.2),ease),(134,pose(siap,b=1.6,bh=.2,ln=-.8,aN=(-22,10),aF=(20,44),gy=.6),ease),(JATUH,pose(siap,b=2.0,bh=1.0,ln=-.2),ease),(JATUH+8,pose(siap,b=2.2,bh=3.0,ln=.8,gy=1.6),ease),
        (HABISI-1,pose(siap,b=2.2,bh=2.8,ln=1.0,gy=1.8),ease),(HABISI,pose(siap,b=2.6,bh=3.2,ln=-.6,gx=-2.6,gy=.8),lin),(HABISI+4,pose(siap,b=2.2,bh=2.6,ln=.8,gy=1.6),ease),(184,pose(siap,b=1.8,bh=2.0,ln=.4,aN=(-20,6),aF=(20,40),gy=1.0),ease),
        (192,pose(st,b=1.0,bh=.4,ln=-.6,aN=(-14,2),aF=(14,24),gy=.6),ease),(T-1,st,ease)]
    Pt=lambda t:track(K,t); sel=Selongsong([(q,53+rnd(Pt(q)['gx']),28+rnd(Pt(q)['gy']),i*7+1) for i,q in enumerate(tm+[HABISI])])
    kena={i:d[2] for i,d in enumerate(DR)}; rong=[]
    for i,(p,k,h) in enumerate(DR):
        if i!=5: x,y=jalur(i,h); rong+=rongsok(h+1,x,y,i+3,6,.72,umur=(20,30))
    JX,JY=106,66                      # dron terakhir jatuh terseret di depannya
    rong+=rongsok(HABISI+3,JX,JY-2,21,9,1.25); rong=Serpih(rong)
    def jatuh(t):
        a=jalur(5,130); u=min(1,(t-130)/(JATUH-130)); x=a[0]+(JX-12-a[0])*u; y=a[1]+(JY-a[1])*u**1.7
        if t>JATUH: q=t-JATUH; x+=12*(1-math.exp(-.22*q)); y=JY-abs(3.4*math.sin(q*.5))*math.exp(-.3*q)
        return x,y,(math.sin(t*.8)*5 if t<JATUH else 4.0*math.exp(-.12*(t-JATUH))+2.4)
    asap=fx.Puffs([(q+2,72+j*3,34-j*2,.5,.4,1.8,12) for q in (92,) for j in range(2)]+[(q+2,28-j*3,40,-.5,.4,1.8,12) for q in (103,) for j in range(2)]+[(ROKET+i*2+j*2,45,30+j,-.4-.2*i,.3,2.2,15) for i in range(4) for j in range(2)]
                  +[(130+i*2,*jatuh(130+i*2)[:2],0,.5,1.9,16) for i in range(9)]+[(JATUH+i,JX-10+i*3,71,.3,.35,2.0,14) for i in range(4)]+[(HABISI+4+i*2,JX+(-1)**i*4,64,(-1)**i*.5,.8,3.0,20) for i in range(5)],SMK)
    rk_=[(ROKET+1+i*2,[4,5,4,5,4,5][i],(-1)**i*(16+5*i)) for i in range(6)]      # roket kawanan: saat lepas, sasarannya, lengkung jalurnya
    def jroket(i,u):
        q0,d,k=rk_[i]; h=DR[d][2]+(i//2)*2; x1,y1=jalur(d,h); x0,y0=45,31; mx,my=(x0+x1)/2+k*.9,min(y0,y1)-14-abs(k)*.4; v=u**1.25
        return x0*(1-v)**2+2*mx*v*(1-v)+x1*v*v+2*math.sin(u*14+i),y0*(1-v)**2+2*my*v*(1-v)+y1*v*v
    balas=[(44,0,(60,44)),(49,3,(44,50)),(54,1,(62,38)),(57,4,(46,40))]       # dron menembak; zirahnya tidak bergeming
    sp=[fx.Sparks(30+i,9,x,y,2.4,180 if d in(0,1) else 0,70,[AI,AK,B3],(5,10),.14,q+4,.93,1,73) for i,(q,d,(x,y)) in enumerate(balas)]+[fx.Sparks(40,16,JX,71,2.6,-120,50,[AI,AK,AO],(8,16),.18,JATUH,.95,1,73)]+[fx.Sparks(50+j,4,JX+2,JY-2,1.5,-90,70,[JT,AK],(5,9),.14,JATUH+7+j*5,.95,1,73) for j in range(3)]
    def efek(t,P,un,ov,X,Y):
        x,y=laras(P)
        for i,(p,k,h) in enumerate(DR):          # dron dan pembidiknya
            if t<h:
                X_,Y_=jalur(i,t); vx=X_-jalur(i,t-1)[0]; dron(un,X_,Y_,t,max(-3,min(3,vx*1.2)),255,JG,t>40)
                if t>=k-8:
                    u=min(1,(t-k+8)/8); r=17-9*ease(u); c=MR if t<k or (t-k)%6>1 or t>UCAP+6 else AI; bidik(ov,X_,Y_,r,c,120+135*u,titik=False)
                    if t<k: ex,ey=62,38+P['bh']; fx.line(un,ex,ey,ex+(X_-ex)*u,ey+(Y_-ey)*u,A(MR,90))
                    if k<=t<k+3: lingkar(ov,X_,Y_,8+2*(t-k),A(MR,200-50*(t-k)),1)
            elif i!=5: ledakan(ov,un,t-h,*jalur(i,h),.78,73,i+3,ombak=False)
        for q,d,(hx,hy) in balas:
            z=t-q; a=jalur(d,q)
            if -3<=z<0: fx.disc(ov,a[0],a[1]+1,1+(z+3)*.6,A(JT))
            if 0<=z<5: peluru(ov,a[0],a[1]+1,hx,hy,(z+1)/5,12,JT,JG)
            if 4<=z<7: kilat(ov,hx,hy,[4,3,2][z-4],AK)
        for i,q in enumerate(tm):               # meriam bahu
            z=t-q; d=0 if i<2 else 1; hx,hy=jalur(d,t)
            if 0<=z<2: semprot(ov,x+1,y,[11,7][z],t+i); fx.disc(un,x+2,y,[8,5][z],A(AK,[90,50][z]))
            if 0<=z<4: peluru(ov,x+7,y,hx,hy+(i%3-1)*3,(z+1)/3.4 if z<3 else 1,16,AI,AK)
        for q,n in ((92,2),(103,3)):            # tembakan pergelangan: ke atas, lalu ke belakang tanpa menoleh
            z=t-q; hx,hy=tinju(P); tx,ty=jalur(n,q); dg=math.degrees(math.atan2(ty-hy,tx-hx))
            if -4<=z<0: fx.disc(ov,hx,hy,1.2+.5*(z+4),A(AI)); fx.tarik(ov,t,hx,hy,n,8,2,11,AK,6)
            if 0<=z<3: semprot(ov,hx,hy,[15,10,6][z],t,dg); peluru(ov,hx,hy,tx,ty,min(1,(z+1)/1.6),30,AI,AK,1)
        for i,(q0,d,k) in enumerate(rk_):        # roket kawanan dari punggung
            h=DR[d][2]+(i//2)*2; L=h-q0; q=t-q0
            if 0<=q<3: semprot(ov,46,33+rnd(P['gy'])*.4,[8,7,5][q],t+i,-95+8*(i%3-1))
            if 0<=q<L:
                u=q/L; a=jroket(i,u); b=jroket(i,min(1,u+.03)); g=math.atan2(b[1]-a[1],b[0]-a[0])
                for j in range(-3,3): c=MR if j>1 else BJ if j>-2 else BG; ov[(rnd(a[0]+math.cos(g)*j),rnd(a[1]+math.sin(g)*j))]=A(c); ov[(rnd(a[0]+math.cos(g)*j-math.sin(g)),rnd(a[1]+math.sin(g)*j+math.cos(g)))]=A(BG if j<2 else MR)
                for j in range(4,8): ov[(rnd(a[0]-math.cos(g)*j),rnd(a[1]-math.sin(g)*j))]=A(AI if j<6 else AK)
            for z in range(0,int(min(max(q,0),L)*2)):
                age=q-z*.5
                if 0<=age<13: px,py=jroket(i,z*.5/L); fx.disc(un,px,py-age*.10,.8+age*.10,A(SMK[0] if age<4 else SMK[1],190*(1-age/13)))
            if d==5 and h<=t<h+7: ledakan(ov,un,(t-h)*2,*jalur(5,h),.5,73,i+7,ombak=False)
        if DR[5][2]<=t<HABISI+3:                # dron terakhir: terbakar, jatuh, terseret, matanya masih menatap
            X_,Y_,mi=jatuh(t); dron(ov if t>JATUH else un,X_,Y_,t//2 if t<JATUH else 0,mi,255,JG if t<JATUH+4 or t%5<3 else B0,lantai=73)
            if t<JATUH:
                for j in range(5): un[(rnd(X_-j*.8+math.sin(t+j)),rnd(Y_-5-j*2))]=A(AK if j<3 else AO,230-35*j)
        z=t-HABISI                               # satu peluru terakhir
        if 0<=z<2: semprot(ov,x+1,y,[14,9][z],t); fx.disc(un,x+2,y,[11,7][z],A(AK,[110,60][z]))
        if 0<=z<3: peluru(ov,x+7,y+1,JX,JY,(z+1)/3,18,AI,AK)
        ledakan(ov,un,z-3,JX,JY-3,1.05,73,9)
        if t>=HABISI+2: asap_tipis(ov,t,HABISI+2,x+4,y-1,26)
        for s,o in ((sel,ov),(asap,un),(rong,ov)):
            for q,c in s.at(t).items(): o.setdefault(q,c)
        for s in sp:
            for q,c in s.at(t).items(): ov.setdefault(q,c)
    def gbr(P,t):
        im=m.draw(hidup(P,t,min(1,t/8,max(0,(T-9-t)/9)),18,.8)).rgba() if not(TEMBAK<=t<ROKET+4) else m.draw(P).rgba()
        if 16<=t<190: b=rnd(P['b']); im=cahaya_mata(im,lambda r,g,bb,y,x:(r>170)&(g<120)&(y<44+b),(255,90,84) if t%8<6 or t>UCAP else (255,200,180))
        return im
    rakit(S,'kisah',K,T,gbr,efek,saat=dict(ucap=32,satu=73,dua=82,tiga=92,empat=103,lima=126,jatuh=JATUH,ledak=HABISI+3))
    pudar_tepi(S)
if __name__=='__main__': S=Aksi('war'); kisah(S); periksa(S)
