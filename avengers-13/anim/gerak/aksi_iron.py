"""Iron Man: serang = sinar repulsor yang mendorong badannya sendiri mundur; jurus = bola daya dihantamkan ke lantai; gaya = layar cahaya di lengan; adegan = jentikan terakhir (batu bercahaya, armor padam, menyala lagi)."""
from aksi import *
import lembar
import iron as m, iron_g as g
CY,CW,CD=g.CY,g.CW,g.CD; EM=(246,176,82); ET=(255,236,176); EO=(214,120,40); BG=(18,58,98); EG=(112,56,20)
BATU=["...o...","..oao..",".oaabo.","oaaabbo","oaabbbo","oaabbco",".obbco.","..oco..","...o..."]; KECIL=["..o..",".oao.","oaabo","oabbo","oabco",".obo.","..o.."]
def batu(o,un,x,y,k,emas,t,a=1.0):
    """kerikil lantai (k<.4) yang berubah jadi kristal bercahaya"""
    x,y=rnd(x),rnd(y)
    if k<.4:
        for i,j,c in ((0,0,DEBU[0]),(1,0,DEBU[1]),(0,1,DEBU[1]),(1,1,DEBU[2])): o[(x+i,y+j)]=A(c,255*a)
        return
    W=dict(o=EG,a=ET,b=EM,c=EO) if emas else dict(o=BG,a=CW,b=CY,c=CD); G=BATU if k>.7 else KECIL; h_,w_=len(G),len(G[0]); q=.5+.5*math.sin(t*.35+x)
    fx.disc(un,x,y,6.0+1.4*q,A(EM if emas else CD,(54+30*q)*a*k)); fx.disc(un,x,y,4.6,A(ET if emas else CY,80*a*k))
    for j,row in enumerate(G):
        for i,c in enumerate(row):
            if c!='.': o[(x+i-w_//2,y+j-h_//2)]=A(W[c],255*a)
    s=(t+x*3)%26
    if s<4 and k>.7: kilat(o,x-1,y-2,[1,2,2,1][s],ET if emas else CY)
def tangan(P):
    e,w=m.armF.joints((57.0+P['ln']+.5*P['tw'],46+rnd(P['b'])),*P['aF']); a=math.radians(P['aF'][1]); return (57.0+P['ln'],46+rnd(P['b'])),e,(w[0]+math.sin(a)*3.4,w[1]+math.cos(a)*3.4)
def serang(S):
    """sinar repulsor dari telapak depan; dorongannya menyeret sepatunya mundur"""
    st=S.st; T=54; TB,TE=14,27; kuda=dict(lN=(-9.0,71,'flat'),lF=(7.6,71,'flat')); lur=pose(st,b=2.8,bh=2.8,ln=-1.0,aN=(-34,-6),aF=(88,92),**kuda)
    K=[(0,st,None),(4,pose(st,b=1.4,bh=1.8,ln=.4,aN=(-16,8),aF=(18,50),lN=(-5.6,69.6,'up1'),lF=(4.0,71,'flat')),ease),(8,pose(st,b=2.6,bh=3.0,ln=.6,aN=(-26,6),aF=(40,86),lN=(-9.0,71,'flat'),lF=(5.6,69.8,'up1')),ease),(12,pose(lur,b=3.2,bh=3.4,ln=.8),cepat),
       (TB,pose(lur,b=2.6,bh=2.4,ln=-1.8,aF=(92,97),aN=(-44,-20)),lin),(TB+3,pose(lur,ln=-1.4),ease),(TE,pose(lur,ln=-1.2,b=3.0,bh=3.0),ease),(TE+3,pose(lur,ln=.8,b=3.2,bh=3.6,aF=(82,84)),ease),(36,pose(lur,ln=.4,b=2.6,bh=3.0,aF=(70,92),aN=(-24,4)),ease),
       (42,pose(st,b=1.4,bh=1.4,ln=0,aN=(-14,6),aF=(26,40),lN=(-7.0,71,'flat'),lF=(5.0,69.8,'up1')),ease),(47,pose(st,b=.6,bh=.2,lN=(-4.4,69.8,'down'),lF=(3.8,71,'flat'),aF=(6,14)),ease),(T-1,st,ease)]
    dx=alur([(0,0,None),(TB,0,None),(TE,-5,cepat),(36,-5,None),(47,0,lin)]); XE=172
    def telapak(t): P=track(K,t); h_=tangan(P)[2]; return h_[0]+dx(t)+1.5,h_[1]
    asap=fx.Puffs([(TE+1+i*3,68+i*.3,48,.12,.7,1.5,15) for i in range(3)],DEBU); deb=fx.Puffs([(TB+1+i*3,38-i,72,-1.2,.3,2.0,11) for i in range(4)]+[(TB+2+i*4,56-i,72,-1.0,.25,1.7,10) for i in range(3)],DEBU)
    sp=[fx.Sparks(40+i,7,XE,47,3.2,180,76,[CW,CY,EM],(6,12),.15,TB+2+i*2,.94,1,73) for i in range(6)]
    def efek(t,P,un,ov,X,Y):
        hx,hy=telapak(t); cx,cy=g.dada(P)
        if 4<=t<TB:       # mengisi: cahaya dari reaktor mengalir ke telapak
            k=(t-4)/(TB-4); fx.orb(ov,hx,hy,1+2.4*k,[(A(CD,140),1.35),(A(CY),1.0),(A(CW),.6)]); fx.tarik(ov,t,hx,hy,8,int(5+12*k),3,20-5*k,CY,9)
            for j in range(3): u=((t*.13+j/3)%1); ov[(rnd(cx+(hx-cx)*u),rnd(cy+(hy-cy)*u))]=A(CW,230)
        if TB<=t<TE+3:
            k=min(1,(t-TB+1)/2)*(1 if t<TE else 1-(t-TE+1)/4); u=min(1,(t-TB+1)/2.5); X1=hx+(XE-hx)*u
            if k>0: fx.beam(ov,hx+1,hy,X1,3.4*k,A(CW),A(CY),A(CD,190),t,u<1); fx.disc(un,hx,hy,8*k,A(CY,86)); kilat(ov,hx,hy,int(5+2*(t%2))*(1 if k>.6 else 0),CY)
            if u>=1 and k>.3: kilat(ov,XE,hy,int(8+3*math.sin(t*2.1)),CY); q=(t-TB)%4; lingkar(ov,XE,hy,3+3.4*q,A(CW,230-50*q),1,rasio=1.5)
            for i in range(3): q=((t+i*3)%9)/9; lingkar(un,hx+8+q*(XE-hx-12),hy,6.5*k,A(CY,170*(1-q)),1,None,73,1.0) if u>=1 else None
        if TB<=t<TB+7: q=t-TB; lingkar(un,hx+3,hy,4+4*q,A(CW,225-32*q),2 if q<2 else 1,rasio=1.3)
        for z,c in asap.at(t).items(): ov.setdefault(z,c)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        for s_ in sp:
            for z,c in s_.at(t).items(): ov.setdefault(z,c)
    rakit(S,'serang',K,T,lambda P,t:m.draw(P),efek,dx,saat=dict(tembak=TB+2))
def adegan(S):
    st=S.st; KN=m.KNEEL; TS,TJ,TK,TN,TB=106,122,133,188,204; T=TB+int(round(m.T0*m.MS/FT))+1; N=5
    w=pose(st,lN=(KN['lN'][0],71,'flat') if KN['lN'][2]=='flat' else (KN['lN'][0],70.4,'up1'),lF=(KN['lF'][0],71,'flat'))
    ang=dict(b=2.2,bh=1.8,ln=.4,aN=(-26,30),aF=(92,150)); tahan=dict(b=3.4,bh=3.6,ln=-.2,aN=(-18,52),aF=(86,158))
    K=[(0,st,None),(9,pose(st,b=.9,bh=2.0,aN=(-14,-2),aF=(12,16)),ease),(20,pose(w,b=2.2,bh=3.4,aN=(-32,-14),aF=(26,34)),ease),(48,pose(w,b=2.4,bh=3.2,aN=(-36,-20),aF=(32,42)),ease),(62,pose(w,**ang),ease),(92,pose(w,**tahan),ease),(TS-1,pose(w,**{**tahan,'b':3.8,'bh':4.2,'aF':(82,162)}),ease),
       (TS,pose(w,b=1.4,bh=.6,ln=-1.0,aN=(-40,10),aF=(98,122)),None),(TS+6,pose(w,b=1.6,bh=1.0,ln=-.9,aN=(-38,8),aF=(98,124)),ease),(TJ,pose(w,b=2.4,bh=3.4,ln=.2,aN=(-20,-6),aF=(84,112)),ease),(TK,{**KN},berat)]
    dasarX=[24,38,72,86,55]; tinggi=[46,58,60,44,18]; lahir=[12+5*i for i in range(N)]
    R=fx.random.Random(9); debu=[(R.uniform(0,2*math.pi),R.uniform(.5,1.0),R.randrange(5),R.uniform(34,80),R.uniform(0,6.28)) for _ in range(64)]
    deb=fx.Puffs([(TK,47,72,-1.9,.3,2.4,16),(TK,62,72,1.9,.3,2.4,16),(TS,44,72,-2.0,.3,2.2,14),(TS,66,72,2.0,.3,2.2,14)],DEBU); asap=fx.Puffs([(TS+8+i*4,69+i*.4,41,.16,.7,1.6,18) for i in range(3)],DEBU)
    def orbit(i,t):
        """posisi batu ke-i: naik dari lantai -> mengitari badan -> mengecil ke tangan -> lenyap di kepalan"""
        q=t-lahir[i]; nx,ny=dasarX[i],72-(72-tinggi[i])*ease(q/20)+1.4*math.sin(t*.17+i*2)*min(1,max(0,q)/20)
        P=track(K,min(t,TS-1)); hx,hy=tangan(P)[2]; u=ease((t-46)/16); v=ease((t-64)/26); z=ease((t-(TS-7))/5)
        fi=2*math.pi*i/N+.055*max(0,t-46)+.0022*max(0,t-60)**2; cx,cy=54+(hx-54)*v,50+(hy-50)*v; rx,ry=(29-19*v)*(1-z),(8-4*v)*(1-z)
        ox,oy=cx+rx*math.cos(fi),cy+ry*math.sin(fi); return nx+(ox-nx)*u,ny+(oy-ny)*u,math.sin(fi)>0 or u<.5,z
    def gbr(P,t):
        if t<TK:
            g_=1.0*max(0,(t-74)/30) if t<TS-3 else 0; P2={**P,'ln':P['ln']+.8*g_*(-1)**(t//2),'bh':P['bh']+.9*g_*(1 if (t//2)%2 else 0)} if g_ else P; im=m.draw(tanah(m,P2)).rgba()
            e=1-.45*ease((t-60)/38) if t<TS else 0 if t>TS+7 else (1-(t-TS)/8); c=1-.70*ease((t-60)/38) if t<TS else 0; return g.padam(im,e,c)
        if t<TB:
            q=t-TK; im=m.squash(1 if q<4 or 10<q<TN-TK+3 else 0).rgba(); n=t-TN; c=0 if n<0 else 1 if n in(0,1,4,5) or n>8 else .15; e=0 if n<6 else 1 if n in(6,7) or n>10 else .2; return g.padam(im,e,c)
        u=(t-TB)*FT/m.MS; return m.draw(m.riseP(u)).rgba() if u>=3 else m.squash(0 if u<1 else 1).rgba()
    def efek(t,P,un,ov,X,Y):
        if t<TS:
            for i in range(N):
                q=t-lahir[i]
                if q<0: continue
                x,y,depan,z=orbit(i,t); k=max(0,(q-9)/9); o=ov if depan else un
                if z<1: batu(o,un if not depan else ov if k<.4 else un,x,y,min(1,k) if k>0 else .1,i%2,t)
                if 9<=q<14: kilat(ov,x,y,[3,5,4,3,1][q-9],ET if i%2 else CY)
                if q<16: 
                    for j in range(3): un.setdefault((rnd(dasarX[i]-3+j*3),rnd(72-(q*(.5+.3*j))%9)),A(DEBU[1],190*(1-q/16)))
                if t>56 and z<1:       # ekor cahaya sepanjang lintasan
                    for j in range(1,int(5+9*ease((t-64)/26))): 
                        a,b,d,_=orbit(i,t-j*.45); (ov if d else un).setdefault((rnd(a),rnd(b)),A(EM if i%2 else CY,200*(1-j/15)))
        s,e,h_=tangan(P); cx,cy=g.dada(P)
        if 60<=t<TS:       # daya mengalir: reaktor -> bahu -> siku -> kepalan
            k=ease((t-60)/30); J=[(cx,cy),s,e,h_]; L=[math.dist(a,b) for a,b in zip(J,J[1:])]; tot=sum(L)
            def di(d):
                for a,b,l in zip(J,J[1:],L):
                    if d<=l: return a[0]+(b[0]-a[0])*d/max(l,.1),a[1]+(b[1]-a[1])*d/max(l,.1)
                    d-=l
                return h_
            for j in range(int(tot)): p=di(j); ov[(rnd(p[0]),rnd(p[1]))]=A(CY,130*k)
            for j in range(4): p=di(((t*.9+j*tot/4)%tot)); ov[(rnd(p[0]),rnd(p[1]))]=A(CW); ov.setdefault((rnd(p[0])-1,rnd(p[1])),A(CY,180))
            r=(1.4+3.0*k)*(1+.12*math.sin(t*1.7)) if t<TS-3 else [2.6,1.7,1.2][t-TS+3]; fx.orb(ov,h_[0],h_[1],r+1.2,[(A(CD,130),1.0)]); fx.orb(ov,h_[0],h_[1],r,[(A(CY),1.0),(A(CW),.66)])
            if t>70 and t<TS-4 and t%3<2: a=t*2.3; fx.drawbolt(ov,fx.bolt(h_[0],h_[1],h_[0]+math.cos(a)*(8+8*k),h_[1]+math.sin(a)*(6+6*k),t,2.2,4),A(CW,235),A(CD,90) if k>.6 else None)
            if t<TS-4: fx.tarik(ov,t,h_[0],h_[1],8,int(6+12*k),4,24-6*k,ET if t%2 else CW,17)
            if t<TS-4 and t>78:
                for j in range(6): q=((t+j*5)%15)/15; un.setdefault((38+j*6+(j*7)%3,rnd(73-15*q)),A(DEBU[0],210*(1-q)))
        if TS<=t<TS+16:
            q=t-TS; hx,hy=h_
            if q<6: kilat(ov,hx,hy,[15,24,19,13,8,4][q],CY)
            if q<9:
                for j in range(12):
                    a=2*math.pi*j/12+.13; r0=6+q*7; r1=r0+(20 if j%2 else 13)*(1-q/9)
                    if hy+math.sin(a)*r1<73: fx.line(ov,hx+math.cos(a)*r0,hy+math.sin(a)*r0,hx+math.cos(a)*r1,hy+math.sin(a)*r1,A(EM if j%3==0 else CW,240*(1-q/9)))
            for j,(c,w_) in enumerate(((CW,2),(CY,1),(EM,1))):
                u=(q-j*2)/14
                if 0<=u<1: lingkar(ov,hx,hy,5+66*(1-(1-u)**2.2),A(c,245*(1-u)),w_ if u<.35 else 1)
        if t>=TS+1:        # sisa batu: debu cahaya yang melayang pelan lalu padam
            q=t-TS-1; hx,hy=69.0,37.0
            for a,v,i,L,f in debu:
                if q>L: continue
                k=1-math.exp(-q/7.0); x=hx+math.cos(a)*v*58*k+2.2*math.sin(q*.09+f); y=hy+math.sin(a)*v*34*k+.10*q+1.2*math.sin(q*.13+f)
                if y>72: continue
                c=((EM,ET) if i%2 else (CY,CW))[int(q*.25+f)%2]; al=255*min(1,(L-q)/(L*.45)); ov.setdefault((rnd(x),rnd(y)),A(c,al))
                if v>.85 and q<26: ov.setdefault((rnd(x)+1,rnd(y)),A(c,al*.7))
        if TK+14<=t<TN:    # satu percikan terakhir turun seperti bulu ke reaktor
            u=(t-TK-14)/(TN-TK-14); x=58+13*math.cos(u*9.0)*(1-u)**.8; y=6+50*u**1.15; fx.disc(ov,x,y,2.6,A(EM,70)); ov[(rnd(x),rnd(y))]=A(ET); 
            for d in ((1,0),(-1,0),(0,1),(0,-1)): ov[(rnd(x)+d[0],rnd(y)+d[1])]=A(EM,230)
            for j in range(1,7): v=u-j*.012; ov.setdefault((rnd(58+13*math.cos(v*9.0)*(1-v)**.8),rnd(6+50*max(0,v)**1.15)),A(EM,150*(1-j/7)))
        if TN<=t<TN+14:
            q=t-TN; u=q/14; kilat(ov,57,57,[4,6,4,2][q],ET) if q<4 else None; lingkar(ov,57,57,2+24*(1-(1-u)**2),A(CY,235*(1-u)),2 if u<.3 else 1); lingkar(ov,57,57,1+13*(1-(1-u)**2),A(EM,210*(1-u)))
        if TB-6<=t<TB+12:
            for j in range(8): q=((t+j*5)%16)/16; ov.setdefault((43+j*3+(j*5)%3,rnd(72-40*q)),A(CY,200*(1-q)*min(1,(TB+12-t)/6)))
        for s_ in (deb,asap):
            for z,c in s_.at(t).items(): un.setdefault(z,c)
    fr=[]
    for t in range(T):
        P=track(K,min(t,TK)); P=tanah(m,P) if t<TJ else P; un={}; ov={}; f=gbr(P,t); efek(t,P,un,ov,0,0); fr.append(stage(f,un,ov))
    S.add('adegan',fr,saat=dict(batu=lahir[0]+9,ucap=62,jentik=TS,padam=TS+7,jatuh=TK,nyala=TN,bangun=TB))
def buat():
    S=Aksi('iron'); g.gaya(); g.hantam(); S.seq['jurus']=g.S.seq['jurus']; S.seq['gaya']=g.S.seq['gaya']; serang(S); adegan(S); lembar.semua(S); return S
if __name__=='__main__':
    S=buat(); print({k:(len(v['frames']),v.get('saat')) for k,v in S.seq.items()})
    lihat(S,'adegan',[0,10,18,22,26,32,40,50,58,64,72,80,88,94,99,102,105,106,107,108,109,111,114,119,125,130,133,136,142,155,170,180,187,189,192,197,203,210,218,229],k=3,cols=8); lihat(S,'jurus',list(range(0,len(S.seq['jurus']['frames']),5)),k=3,cols=8)
