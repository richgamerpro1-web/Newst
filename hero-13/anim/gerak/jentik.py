"""Adegan pengorbanan Iron Man: berlutut, lima batu menyala, berdiri, menjentikkan jari, tangannya hangus, lalu ia hancur jadi partikel.
Sesudah didoakan, partikelnya berkumpul lagi menjadi badannya.

Badannya seluruhnya dari gambar yang sudah ada, tanpa pose baru:
  sheet gerak aplikasi (berlutut dan bangkit), sources/ironman_stones_sheet.jpg (frame 101-172, batu menyala),
  sources/ironman_land_dust_sheet.webp (frame 175-232: berdiri, tangan naik, jentikan di 197-199, ledakan, tangan hangus, hancur di 215-231).
Yang ditambahkan hanya efek: cahaya batu, kilat, gelombang, bara, dan tiap piksel badannya yang terbang sebagai partikel.
"""
import os,re,sys
import numpy as np
from PIL import Image
from scipy import ndimage
AN=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))+'/'; APP=AN+'../../app/src/main/'
_land=np.pad(np.asarray(Image.open(AN+'sources/ironman_land_dust_sheet.webp').convert('RGBA')).astype(float),((0,12),(0,0),(0,0))); _batu=np.asarray(Image.open(AN+'sources/ironman_stones_sheet.jpg').convert('RGB')).astype(float)
BARIS={14:56,15:225,16:394,17:564,18:733}
def rapat(f,ax,ay): ys,xs=np.where(f[...,3]>0); return f[ys.min():ys.max()+1,xs.min():xs.max()+1],ax-int(xs.min()),ay-int(ys.min())
def G(i,_c={}):
    """gambar ke-i dari sheet gerak -> (gambar, titik pijak x, y)"""
    if not _c:
        k=open(APP+'java/id/newst/ui/components/desktop/HeroMoveData.kt').read(); _c['u']=tuple(map(int,re.search(r'heroId = 11, frameWidth = (\d+), frameHeight = (\d+), columns = (\d+), cells = \d+, footX = (\d+), footY = (\d+)',k).groups())); _c['g']=np.asarray(Image.open(APP+'res/drawable-nodpi/hero_move_iron_man.png').convert('RGBA'))
    w,h,c,fx,fy=_c['u']; return rapat(_c['g'][i//c*h:i//c*h+h,i%c*w:i%c*w+w].copy(),fx,fy)
def lantai(f):
    """garis pijak (di bawah sol) dan tengah kedua kaki"""
    p=f[...,3]>200; b=int(np.where(p.sum(1)>=3)[0][-1])+1; xs=np.where(p[b-4:b].any(0))[0]; return int(round((xs[0]+xs[-1]+1)/2)),b
def U(n):
    """frame 175..214: 1 px asli = 3 px. Badan = median tegas; cahaya di luarnya = rata-rata yang tembus pandang."""
    r,c=divmod(n-173,12); a=_land[BARIS[14+r]:BARIS[14+r]+118,c*125:c*125+125]; p=a[...,3]>200; l=a[...,:3].sum(-1)*p
    f=lambda d:max(range(3),key=lambda o:d[(o-1)%3::3].sum()); ox,oy=f(np.abs(np.diff(l,axis=1)).sum(0)),f(np.abs(np.diff(l,axis=0)).sum(1))
    H,W=(118-oy)//3,(125-ox)//3; q=a[oy:oy+H*3,ox:ox+W*3].reshape(H,3,W,3,4).transpose(0,2,1,3,4).reshape(H,W,9,4); o=np.zeros((H,W,4)); al=q[...,3]; m=np.median(al,-1); tegas=m>=170
    o[...,:3]=np.median(q[...,:3],2); o[...,3]=255; s=al.sum(-1); hal=(q[...,:3]*al[...,None]).sum(2)/np.maximum(s,1)[...,None]
    o[~tegas,:3]=hal[~tegas]; o[~tegas,3]=np.round(al.mean(-1)[~tegas]/32)*32; o[o[...,3]<24]=0
    tepi=~tegas&(o[...,:3].max(-1)<120); o[tepi&(o[...,3]>=112),3]=255; o[tepi&(o[...,3]<112),3]=0      # pinggir badan yang setengah tembus: tegas atau hilang
    putih=(o[...,:3].min(-1)>200)&(np.arange(H)[:,None]<3); o[putih]=0      # sisa nomor frame di atasnya
    return np.clip(o,0,255).astype(np.uint8)
SK=(4.72,5.17)      # px lembar per px gambar: disamakan dengan besar pose berlutut di aplikasi
def B(n):
    """frame 101..172; latar biru tua yang menyambung ke tepi sel dilepas, cahaya batunya ikut"""
    r,c=divmod(n-101,12); x0,y0=288+c*143,(62,325,592,858,1125,1392)[r]; W,H=29,39; f=np.zeros((H,W,3))
    for j in range(H):
        for i in range(W): x,y=int(x0+(i+.5)*SK[0]),int(y0+(j+.5)*SK[1]); f[j,i]=np.median(_batu[y-1:y+2,x-1:x+2].reshape(-1,3),0)
    latar=np.median(np.concatenate([f[0],f[:,0],f[:,-1]]),0); lab,_=ndimage.label(np.abs(f-latar).max(-1)<=22); tepi=set(np.concatenate([lab[0],lab[-1],lab[:,0],lab[:,-1]]))-{0}
    return np.dstack([f,np.where(np.isin(lab,list(tepi)),0,255)]).astype(np.uint8)
def geser(f,acuan,dx=3,dy=1):
    """titik pijak [f] yang membuat kakinya paling pas dengan kaki [acuan]"""
    def tempat(q,x,y):
        o=np.zeros((60,90,4)); g,a,b=q; X,Y=45-a+x,52-b+y; o[Y:Y+g.shape[0],X:X+g.shape[1]]=g; return o[34:60]
    A_=tempat(acuan,0,0); b=lantai(f); q=(f,*b); n=lambda c:np.abs(np.where(c[...,3:]>200,c,0)-np.where(A_[...,3:]>200,A_,0)).sum()
    x,y=min(((x,y) for x in range(-dx,dx+1) for y in range(-dy,dy+1)),key=lambda z:(n(tempat(q,*z)),abs(z[0])+abs(z[1]))); return f,b[0]-x,b[1]-y
def serpih(n):
    """frame 215..232: titik partikelnya lebih kecil dari satu px gambar, jadi warnanya diambil dari titik yang paling pekat di petaknya"""
    f=U(n); r,c=divmod(n-173,12); a=_land[BARIS[14+r]:BARIS[14+r]+118,c*125:c*125+125]; H,W=f.shape[:2]; q=a[:H*3,:W*3].reshape(H,3,W,3,4).transpose(0,2,1,3,4).reshape(H,W,9,4)
    i=np.argsort(-q[...,3],-1)[...,:3]; z=np.take_along_axis(q,i[...,None],2); al=z[...,3].mean(-1); w=(z[...,:3]*z[...,3:]).sum(2)/np.maximum(z[...,3].sum(-1),1)[...,None]
    o=np.dstack([w,np.where(al>=135,255,np.where(al>=70,190,np.where(al>=40,80,0)))]); o[(o[...,:3].min(-1)>200)&(np.arange(H)[:,None]<3)]=0
    utuh=f[...,3]>200; o[utuh]=f[utuh]; return np.clip(o,0,255).astype(np.uint8)
def cocok(f,q,d=2):
    """titik pijak [f] yang membuat sisa badannya paling pas di atas gambar [q]"""
    g,x,y=q; P=np.pad(g.astype(float),((d+2,d+2),(d+2,d+2),(0,0))); m=f[...,3]>200
    def beda(a,b): z=P[d+2-b:d+2-b+f.shape[0],d+2-a:d+2-a+f.shape[1]]; return (np.abs(z[...,:3]-f[...,:3]).sum(-1)*m).sum()+255*3*(m&(z[...,3]<200)).sum()
    a,b=min(((a,b) for a in range(-d,d+1) for b in range(-d,d+1)),key=lambda z:(beda(*z),abs(z[0])+abs(z[1]))) if m.sum()>60 else (0,0); return f,x+a,y+b
def adegan(S):
    from aksi import fx,A,kilat,lingkar,ease,DEBU,rnd,math,stage; import iron as m
    WARNA=[((150,70,220),(214,160,255)),((40,120,230),(150,216,255)),((214,40,44),(255,150,130)),((40,170,80),(160,244,170)),((232,140,30),(255,220,130))]; PUTIH=(255,255,255)
    KRISTAL=["..o..",".oao.","oaabo","oabbo","oabbo",".obo.","..o.."]; CX=rnd(m.CX); L0=74
    dasar=U(184); dasar=(dasar,*lantai(dasar)); batu=B(101); batu=(batu,*lantai(batu))
    u={n:geser(U(n),dasar) for n in range(177,215)}; u.update({n:cocok(serpih(n),u[214]) for n in range(215,232)}); u[175],u[176]=(lambda a,b:((a,*lantai(a)),(b,*lantai(b))))(U(175),U(176)); b={n:geser(B(n),batu) for n in range(101,173)}
    F=[]; T={}; DIAM=59      # gambar pertama pose diamnya, dan yang pertama dari gerakan bangkitnya nanti berakhir di sana
    def tambah(daftar,lama,nama=None):
        if nama: T[nama]=len(F)
        for i in range(lama): F.append(daftar[min(len(daftar)-1,int(i*len(daftar)/lama))])
    tambah([G(DIAM)],1); tambah([G(i) for i in range(135,116,-1)],19); tambah([G(117),G(116)],3)
    tambah([b[n] for n in range(107,113)],4,'nyala1'); [tambah([b[n] for n in range(113+12*k,125+12*k)],8,'batu%d'%k) for k in range(5)]
    tambah([u[n] for n in range(175,185)],15,'berdiri')
    def tony(dx,dy,turun):
        """berdiri di frame 184, kepalanya mendongak dan dadanya naik turun"""
        o=np.zeros((H_+4,W_,4),np.uint8); o[4:]=Z_; o[4:][M_]=0
        if turun: a=o[:30].copy(); o[:30]=0; b=a.any(-1); o[1:31][b[:30]]=a[b]
        for j in range(0,dy-1,-1) or (0,):
            for y,x in zip(*np.where(M_)): o[4+y+j+turun,x+dx]=Z_[y,x]
        return o,20,42
    from zirah_iron import Z as Z_,M_KEPALA as M_,H as H_,W as W_; from armada_iron import Armada,DATANG,PUTAR
    dongak=lambda t:(1 if 26<t<44 else 0,-1 if 7<t<DATANG-6 else 0); tambah([tony(*dongak(t),0) for t in range(DATANG)],DATANG,'datang'); tambah([tony(0,0,1 if 6<=t%PUTAR<18 else 0) for t in range(3*PUTAR)],3*PUTAR,'setia')
    tambah([u[n] for n in range(185,190)],10,'tangan'); tambah([u[n] for n in range(190,197)],25,'daya'); tambah([u[197]],7,'jepit')
    tambah([u[198]],3,'jentik'); tambah([u[199]],3,'kilat'); tambah([u[n] for n in range(200,207)],20,'ledak'); tambah([u[n] for n in range(207,215)],16,'hangus')
    tambah([u[n] for n in range(215,232)],51,'urai'); T['hilang']=T['urai']+21; tambah([None],32,'kosong'); tambah([None],26,'nyala'); tambah([G(117)],5,'utuh'); tambah([G(i) for i in range(117,136)],19,'bangkit'); tambah([G(DIAM)],2)
    T['ucap']=T['jentik']-44; T['ucap2']=T['setia']+2; armada=Armada(CX,L0,T); T['tahan']=T['nyala']-25; PUTARAN=24      # bagian yang diulang aplikasi selama ia didoakan: GONE di DesktopHeroWorld.kt
    HX,HY=CX+12,L0-25; KX,KY=CX+12,L0-19      # tangan saat berdiri, dan saat berlutut
    asalX=[-26,25,-15,36,-35]; ts=T['kilat']; R=np.random.default_rng(4); bara=[(R.uniform(0,6.28),R.uniform(.45,1),int(R.integers(5)),R.uniform(30,72),R.uniform(0,6.28)) for _ in range(56)]
    debu=fx.Puffs([(ts,CX-10,72,-2.0,.3,2.2,14),(ts,CX+12,72,2.0,.3,2.2,14)],DEBU); asap=fx.Puffs([(T['hangus']+4+i*6,CX+13,L0-22+i,.16,.7,1.5,15) for i in range(2)],DEBU)
    # Tiap piksel badannya terbang pada saat piksel itu hilang dari lembarnya: sebagian melayang, sebagian jatuh dan tinggal di lantai.
    def titik(q): f,x,y=q; return {(CX-x+int(i),L0-y+int(j)):tuple(int(v) for v in f[j,i,:3]) for j,i in zip(*np.where(f[...,3]>200)) if L0-y+int(j)<L0}
    tinggal=[titik(u[n]) for n in range(214,222)]; R=np.random.default_rng(9); terbang=[]; lantai_=[]
    for (x,y),c in tinggal[0].items():
        n=next((k for k,p in enumerate(tinggal) if k and (x,y) not in p),8); t0=T['urai']+3*(n-1)+R.uniform(0,3.5 if n<8 else 7); terang=c if sum(c)>150 else tuple(min(255,v+50) for v in c)
        if R.random()<.075: lantai_.append((t0,x,y,R.uniform(-.8,.95),R.uniform(-.9,.1),terang,72+int(R.integers(2))))
        elif R.random()<.74: terbang.append((t0,x,y,R.uniform(.15,1.25),R.uniform(-.95,-.15),R.uniform(15,31),R.uniform(0,6.28),terang,WARNA[int(R.integers(5))]))
    def jatuh_(p,t):
        t0,x,y,vx,vy,c,dasar_=p; q=t-t0; X=x+vx*(1-.95**q)/.05; Y=y+vy*q+.085*q*q; return X,min(Y,dasar_),Y>=dasar_
    tumpuk={}      # tempat berhentinya di lantai
    for p in lantai_:
        q=next(k for k in range(200) if jatuh_(p,p[0]+k)[2]); tumpuk[(rnd(jatuh_(p,p[0]+q)[0]),p[6])]=(p[0]+q,p[5])
    # Kembalinya: partikel dari lantai dan sekitarnya menyusun gambar berlututnya, dari kaki ke kepala.
    pulang=[]; asal=[k for k in tumpuk]
    for (x,y),c in titik(G(117)).items():
        t1=T['nyala']+7+(72-y)/30*13+R.uniform(0,5.5); a=R.uniform(0,6.28); v=R.uniform(16,34)
        if R.random()<.25: X,Y=asal[int(R.integers(len(asal)))]
        else: X,Y=CX+math.cos(a)*v*1.2,min(72,L0-16+math.sin(a)*v*.8)
        pulang.append((min(t1,T['utuh']-.5),x,y,X,Y,R.uniform(7,11),c,WARNA[int(R.integers(5))][1],R.uniform(-6,6)))
    def kristal(o,un,x,y,i,t,k):
        g,c=WARNA[i]; q=.5+.5*math.sin(t*.4+i); fx.disc(un,x,y,5.4+1.2*q,A(g,(56+30*q)*k)); fx.disc(un,x,y,3.8,A(c,70*k)); w=dict(o=tuple(int(v*.45) for v in g),a=c,b=g)
        for j,row in enumerate(KRISTAL):
            for z,h in enumerate(row):
                if h!='.': o[(rnd(x)+z-2,rnd(y)+j-3)]=A(w[h],255*min(1,k*1.4))
    def efek(t,un,ov):
        for i in range(5):      # tiap batu terangkat dari lantai, melayang, lalu masuk ke tangan tepat saat batunya menyala
            t0,t1=3+i*3,T['batu%d'%i]; q=t-t0
            if 0<=q and t<t1+1:
                z=ease(max(0,(t-(t1-9))/9)); x=CX+asalX[i]; y=70-(22+5*(i%3))*ease(q/14)+1.3*math.sin(t*.2+i*2); X,Y=x+(KX-x)*z,y+(KY-y)*z-9*math.sin(math.pi*z)
                kristal(ov if x>CX else un,un,X,Y,i,t,min(1,(q+1)/8)*(1-.5*z))
                for j in range(1,7):
                    zz=ease(max(0,(t-j*.6-(t1-9))/9)); a,c=x+(KX-x)*zz,y+(KY-y)*zz-9*math.sin(math.pi*zz)
                    if z>0: un.setdefault((rnd(a),rnd(c)),A(WARNA[i][1],190*(1-j/7)))
                if q<12:
                    for j in range(3): un.setdefault((rnd(x)-3+j*3,rnd(72-(q*(.5+.3*j))%9)),A(DEBU[1],190*(1-q/12)))
            if 0<=t-t1<5: kilat(ov,KX,KY,[4,7,5,3,1][t-t1],WARNA[i][1])
        if T['tangan']+4<=t<ts:      # daya kelima batu tersedot ke jari yang akan menjentik; saat jarinya menekan, tangannya bersih dari cahaya
            k=ease((t-T['tangan']-4)/30); a=[.5+.5*math.cos(2*math.pi*(t/40-i/5)) for i in range(5)]; warna=tuple(int(sum(w[0][c]*v for w,v in zip(WARNA,a))/sum(a)) for c in range(3))
            if t<T['jepit']:
                for i in range(5): fx.tarik(ov,t+i*3,HX,HY,20+i,int(2+4*k),3,14+13*k,WARNA[i][1],15)
                fx.disc(un,HX,HY,3+4*k+.8*math.sin(t*.5),A(warna,70+60*k))
            for j in range(6): q=((t+j*5)%15)/15; un.setdefault((CX-16+j*6+(j*7)%3,rnd(73-15*q)),A(DEBU[0],200*(1-q)*k))
        if ts<=t<ts+17:
            q=t-ts
            if q<6: kilat(ov,HX,HY,[13,22,17,12,7,3][q],WARNA[4][1])
            if q<9:
                for j in range(12):
                    a=2*math.pi*j/12+.13; r0=6+q*7; r1=r0+(20 if j%2 else 13)*(1-q/9)
                    if HY+math.sin(a)*r1<73: fx.line(ov,HX+math.cos(a)*r0,HY+math.sin(a)*r0,HX+math.cos(a)*r1,HY+math.sin(a)*r1,A(WARNA[j%5][1] if j%2 else PUTIH,240*(1-q/9)))
            for j,c in enumerate([PUTIH]+[w[1] for w in WARNA]):
                v=(q-j*1.2)/11
                if 0<=v<1: lingkar(ov,HX,HY,5+66*(1-(1-v)**2.2),A(c,245*(1-v)),2 if j==0 and v<.4 else 1)
        for a,v,i,L,f in bara:       # sisa cahaya batu: melayang pelan lalu padam
            q=t-ts-1
            if not 0<=q<=L: continue
            k=1-math.exp(-q/7); x=HX+math.cos(a)*v*56*k+2.2*math.sin(q*.09+f); y=HY+math.sin(a)*v*32*k+.10*q+1.2*math.sin(q*.13+f)
            if y<=72: ov.setdefault((rnd(x),rnd(y)),A(WARNA[i][int(q*.25+f)%2],255*min(1,(L-q)/(L*.45))))
        if T['urai']<=t<T['nyala']+30:
            for t0,x,y,vx,vy,L,f,c,w in terbang:
                q=t-t0
                if not 0<=q<L: continue
                X=x+vx*q*.8+1.5*math.sin(q*.2+f); Y=y+vy*q+.7*math.sin(q*.16+f)
                if Y<=72: ov.setdefault((rnd(X),rnd(Y)),A(c if q<L*.4 else w[1] if int(q*.3+f)%2 else w[0],255*min(1,(L-q)/(L*.4))))
            for p in lantai_:
                if p[0]<=t: X,Y,z=jatuh_(p,t); z or ov.setdefault((rnd(X),rnd(Y)),A(p[5]))
            for (x,y),(t0,c) in tumpuk.items():
                if t0<=t: ov.setdefault((x,y),A(c,255*(1 if t<T['nyala'] else max(0,1-(t-T['nyala'])/12))))
        if T['kosong']+4<=t<T['nyala']+3:      # yang tersisa di tempatnya: cahaya kecil dan partikel yang melayang; polanya berulang tiap PUTARAN tick
            m_=min(1,(t-T['kosong']-3)/5) if t<T['nyala'] else 1-(t-T['nyala']+1)/4; d=2*math.pi*t/PUTARAN; x,y=CX+3,L0-19+1.4*math.sin(d); b_=.5+.5*math.sin(d*2)
            for r,al in ((6.4+b_,34),(4.4+b_*.6,70),(2.6,150)): fx.disc(un,x,y,r,A(WARNA[1][1],al*m_))
            for a_,b2 in ((0,0),(1,0),(-1,0),(0,1),(0,-1)): ov[(rnd(x)+a_,rnd(y)+b2)]=A(PUTIH if not(a_ or b2) or b_>.5 else WARNA[1][1],255*m_)
            for j in range(16):
                q=((t+j*7)%PUTARAN)/PUTARAN; ov.setdefault((CX-17+j*2+(j*5)%5+rnd(1.8*math.sin(2*math.pi*q+j)),rnd(L0-3-(j*11)%22-15*q)),A(WARNA[j%5][j%2],235*math.sin(math.pi*q)*m_))
        if T['nyala']<=t<T['bangkit']:
            q=t-T['nyala']; x,y=CX+3,L0-17
            if q<4: kilat(ov,CX+3,L0-19,[4,6,4,2][q],WARNA[1][1])
            for t1,X,Y,x0,y0,L,c,w,l in pulang:
                if t>=t1: ov[(X,Y)]=A(PUTIH if t-t1<1.5 else c)
                elif t1-L<=t:
                    z=ease((t-t1+L)/L); a_,b2=x0+(X-x0)*z,y0+(Y-y0)*z-l*math.sin(math.pi*z)
                    if b2<=73: ov.setdefault((rnd(a_),rnd(b2)),A(w if z<.6 else c,255*min(1,z*3+.25)))
        if T['utuh']-2<=t<T['utuh']+12:
            q=t-T['utuh']+2; v=q/14; x,y=CX+3,L0-17
            if q<4: kilat(ov,x,y,[5,7,5,2][q],WARNA[1][1])
            lingkar(ov,x,y,2+24*(1-(1-v)**2),A(WARNA[1][1],235*(1-v)),2 if v<.3 else 1); lingkar(ov,x,y,1+13*(1-(1-v)**2),A(WARNA[4][1],210*(1-v)))
        if T['bangkit']-6<=t<T['bangkit']+14:
            for j in range(8): q=((t+j*5)%16)/16; ov.setdefault((CX-11+j*3+(j*5)%3,rnd(72-40*q)),A(WARNA[1][1],200*(1-q)*min(1,(T['bangkit']+14-t)/6)))
        for s_ in (debu,asap):
            for z,c in s_.at(t).items(): un.setdefault(z,c)
    fr=[]
    for t,q in enumerate(F):
        bd=np.zeros((86,120,4),np.uint8)
        if q: f,x,y=q; X,Y=CX-x,L0-y; bd[Y:Y+f.shape[0],X:X+f.shape[1]]=f; bd[L0:]=0
        s=t//2*2 if T['setia']<=t<T['jentik'] and not T['tangan']<=t<T['daya'] else t      # melayang diam: 15 gambar per detik cukup
        un={}; ov={}
        if T['datang']<=t<T['kilat']+25: armada.gambar(s,un,ov)
        efek(s,un,ov); fr.append(stage(bd,un,ov))
    S.add('adegan',fr,saat={k:T[k] for k in ('ucap2','ucap','jentik','hilang','nyala')}); print('adegan',len(F),'tick',T); return S
if __name__=='__main__':
    from aksi import Aksi; S=adegan(Aksi('iron')); v=S.seq['adegan']; I=[f for f,h in zip(v['frames'],v['hold']) for _ in range(h)]; a,b,l=map(int,sys.argv[2:5]) if len(sys.argv)>4 else (0,999,4); P=list(range(a,min(b,len(I)),l)); k=3 if l<4 else 2; W,H=150,92; o=Image.new('RGB',(8*W*k,-(-len(P)//8)*H*k),(221,243,233)); from PIL import ImageDraw; d=ImageDraw.Draw(o)
    for n,t in enumerate(P):
        q=Image.new('RGBA',(W,H),(221,243,233,255)); q.alpha_composite(Image.fromarray(I[t]).crop((55,60,205,152))); o.paste(q.convert('RGB').resize((W*k,H*k),Image.NEAREST),(n%8*W*k,n//8*H*k)); d.text((n%8*W*k+3,n//8*H*k+2),str(t),fill=(0,0,0))
    o.save(sys.argv[1]); print(o.size)
