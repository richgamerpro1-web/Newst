"""Alat bersama adegan panjang sepuluh hero (kisah_<hero>.py): dron, sasaran, batu, serpihan, dan putaran badan yang tetap tajam.
Semua benda di sini rancangan sendiri; badan heronya selalu rig aslinya."""
from aksi import *
GT=(24,26,36); B0=(58,64,80); B1=(92,100,120); B2=(134,144,166); B3=(188,198,214)      # baja: tepi, gelap, badan, terang, kilau
JG=(255,184,64); JT=(255,238,186)                                                       # mata dron: jingga dan intinya
BT=[(38,36,44),(70,68,80),(104,102,116),(142,140,152),(182,180,188)]                    # batu dan beton: tepi .. terang
def seni(teks,warna):
    """gambar huruf -> {(x,y):(r,g,b)}; titik dan spasi = bening"""
    return {(x,y):warna[c] for y,r in enumerate(teks.strip('\n').split('\n')) for x,c in enumerate(r) if c not in ' .'}
def tempel(o,part,x,y,a=255,lantai=None):
    for (u,v),c in part.items():
        q=(rnd(x)+u,rnd(y)+v)
        if lantai is None or q[1]<=lantai: o[q]=A(c,a)
    return o
def pusatkan(part):
    xs=[x for x,_ in part]; ys=[y for _,y in part]; cx,cy=(min(xs)+max(xs))//2,(min(ys)+max(ys))//2; return {(x-cx,y-cy):c for (x,y),c in part.items()}
def geserkan(part,deg):
    """potongan kecil berputar pada pusatnya; warna selalu warna aslinya"""
    return rot(part,0,0,deg) if abs(deg)%360>4 else part
# ------------------------------------------------------------------ dron
_DW={'a':GT,'b':B0,'c':B1,'d':B2,'e':B3,'m':JG,'n':JT}
DRON=pusatkan(seni("""
...a.......a...
...b.......b...
..aba.aaa.aba..
.abcbadddabcba.
.acccdeeedccca.
..aabdmnmdbaa..
...abbmmmbba...
....aabbbaa....
.....a...a.....
.....a...a.....""",_DW))
def dron(o,x,y,t,miring=0.0,a=255,mata=JG,marah=False,lantai=None):
    """dron pengintai 15 x 10: dua baling-baling berkedip di atasnya, matanya berdenyut"""
    q={(u,v+rnd(miring*u/7)):(mata if c==JG else c) for (u,v),c in DRON.items()}; tempel(o,q,x,y,a,lantai)
    for s in (-1,1):
        L=(4,2,3)[(t+s)%3]; yy=rnd(y)-6+rnd(miring*s*.6)
        for i in range(-L,L+1): o[(rnd(x)+s*4+i,yy)]=A(B3 if abs(i)<2 else B2,a*(.9 if abs(i)<L else .5))
    if marah: o[(rnd(x)+0,rnd(y)+1)]=A(PUTIH if t%4<2 else mata,a)
    return o
class Serpih:
    """pecahan balistik yang berputar, memantul sekali di lantai, lalu memudar: [(t0,x,y,vx,vy,part,putaran,umur)]"""
    def __init__(s,items,g=.26,lantai=71,pantul=.32): s.i=items; s.g=g; s.l=lantai; s.p=pantul
    def at(s,t):
        o={}
        for t0,x,y,vx,vy,part,w,L in s.i:
            q=t-t0
            if q<0 or q>L: continue
            r=max(1,max(abs(v) for _,v in part)*.7); lt=s.l-r; g=s.g; D=vy*vy+2*g*max(0,lt-y); T1=(-vy+math.sqrt(D))/g; v1=(vy+g*T1)*-s.p; T2=-2*v1/g if v1<0 else 0
            if q<T1: X,Y,d=x+vx*q,y+vy*q+g*q*q/2,w*q
            elif q<T1+T2: z=q-T1; X,Y,d=x+vx*T1+vx*.45*z,lt+v1*z+g*z*z/2,w*T1+w*.5*z
            else: X,Y,d=x+vx*T1+vx*.45*T2,lt,w*T1+w*.5*T2
            tempel(o,geserkan(part,round(d/15)*15),X,Y,255 if q<L-9 else 255*(L-q)/9,73)
        return o
PECAH=[pusatkan(seni(s,_DW)) for s in ("""
.aa.
abca
acda
.aa.""","""
aaa..
abcda
.aaa.""","""
.aa
aca
aba
aa.""","""
aaaaa
.aba.""","""
aa
ca""")]
def rongsok(t0,x,y,seed,n=7,v=1.0,part=PECAH,umur=(30,46)):
    """serpihan dari satu ledakan"""
    R=fx.random.Random(seed); return [(t0,x+R.uniform(-3,3),y+R.uniform(-2,2),R.uniform(-1.7,1.7)*v,R.uniform(-2.6,-.4)*v,part[i%len(part)],R.uniform(-24,24),R.uniform(*umur)) for i in range(n)]
# ------------------------------------------------------------------ batu dan beton
def batu(seed,rx,ry=None,sudut=9,nada=BT,retak_=True):
    """bongkah bersegi: garis tepi gelap, sisi atas-kiri terang, retakan dan bintik tetap"""
    R=fx.random.Random(seed); ry=ry or rx; P=[]
    for i in range(sudut): a=2*math.pi*(i+R.uniform(-.28,.28))/sudut; k=R.uniform(.78,1.0); P.append((math.cos(a)*rx*k,math.sin(a)*ry*k))
    def dalam(x,y):
        c=False; j=len(P)-1
        for i in range(len(P)):
            (a,b),(d,e)=P[i],P[j]
            if (b>y)!=(e>y) and x<(d-a)*(y-b)/(e-b)+a: c=not c
            j=i
        return c
    isi={(x,y) for x in range(-int(rx)-1,int(rx)+2) for y in range(-int(ry)-1,int(ry)+2) if dalam(x+.01,y+.01)}; o={}
    F=[(R.uniform(-.8,.8)*rx,R.uniform(-.8,.8)*ry,R.uniform(-.7,.7)) for _ in range(5)]
    for (x,y) in isi:
        i=min(range(len(F)),key=lambda k:(x-F[k][0])**2+(y-F[k][1])**2); l=-(x/rx)*.55-(y/ry)*.95+F[i][2]*.8; o[(x,y)]=nada[4 if l>.95 else 3 if l>.35 else 2 if l>-.35 else 1]
    for (x,y) in list(isi):
        if R.random()<.05: o[(x,y)]=nada[1]
        if any((x+a,y+b) not in isi for a,b in ((1,0),(-1,0),(0,1),(0,-1))): o[(x,y)]=nada[0]
    if retak_ and rx>5:
        x,y=R.uniform(-.3,.3)*rx,-ry*.7
        while (rnd(x),rnd(y)) in isi and y<ry*.5: o[(rnd(x),rnd(y))]=nada[0]; x+=R.uniform(-1.1,1.1); y+=1
    return o
KERIKIL=[batu(i+40,r,r*.8,6,retak_=False) for i,r in enumerate((2.2,1.7,2.6,1.5,2.0))]
# ------------------------------------------------------------------ tembakan dan bidikan
def bidik(o,x,y,r,c,a=255,putar_=0,titik=True):
    """empat siku pembidik yang mengecil ke sasarannya"""
    x,y=rnd(x),rnd(y); r=rnd(r); n=max(2,r//2)
    for sx in (-1,1):
        for sy in (-1,1):
            for q in range(n): o[(x+sx*(r-q),y+sy*r)]=A(c,a); o[(x+sx*r,y+sy*(r-q))]=A(c,a)
    if titik: o[(x,y)]=A(c,a)
    return o
def peluru(o,x0,y0,x1,y1,u,L,inti,tepi,w=0):
    """garis tembakan sepanjang L yang sudah menempuh bagian u dari jalurnya"""
    d=math.hypot(x1-x0,y1-y0); ax,ay=(x1-x0)/d,(y1-y0)/d; h=d*u
    for j in range(int(L)+1):
        s=h-j
        if 0<=s<=d:
            for k in range(-w,w+1): o[(rnd(x0+ax*s-ay*k),rnd(y0+ay*s+ax*k))]=A(inti if j<L*.4 and not k else tepi,255*(1-j/(L+2))**.6)
    return o
def arahkan(sh,x,y):
    """sudut lengan (0 = ke bawah, 90 = ke depan, 180 = ke atas, negatif = ke belakang) dari bahu ke titik (x,y)"""
    return math.degrees(math.atan2(x-sh[0],y-sh[1]))
def asap_tipis(o,t,t0,x,y,L=34,n=9,c=((206,212,220),(150,158,170)),seed=1):
    """satu garis asap yang naik berliku dari moncong"""
    q=t-t0
    if q<0 or q>L+16: return o
    for i in range(int(min(q,n*2.4)*2)):
        s=i*.5; umur=q-s
        if umur<0 or s>L: continue
        yy=y-umur*.62; xx=x+math.sin(umur*.24+s*.12+seed)*(umur*.10); al=210*(1-umur/(n*2.6))*(1-max(0,(q-L)/16))
        if al>12: o[(rnd(xx),rnd(yy))]=A(c[0 if (i//3)%2 else 1],al)
    return o
# ------------------------------------------------------------------ putaran badan yang tetap tajam
def _dua(a):
    """perbesaran dua kali yang menghaluskan tangga pikselnya tanpa warna baru"""
    p=np.pad(a,1,mode='edge'); B,D,F_,H_=p[:-2,1:-1],p[1:-1,:-2],p[1:-1,2:],p[2:,1:-1]; o=np.repeat(np.repeat(a,2,0),2,1); ok=(B!=H_)&(D!=F_)
    o[0::2,0::2]=np.where(ok&(D==B),D,a); o[0::2,1::2]=np.where(ok&(B==F_),F_,a); o[1::2,0::2]=np.where(ok&(D==H_),D,a); o[1::2,1::2]=np.where(ok&(H_==F_),F_,a); return o
def gulir(im,cx,cy,deg,skala=1.0,sx=1.0,W2=None,ox=0,oy=0):
    """putar gambar badan sebesar sudut apa pun: diperbesar 8 kali dengan tepi halus, lalu diambil lagi; warnanya tetap warna aslinya.
    sx = lebar tampak (berputar pada sumbu tegaknya)."""
    deg%=360
    if deg<.6 and skala==1 and sx==1 and not W2: return im
    H2,Wd=im.shape[:2]; a=im.copy(); a[a[...,3]==0]=0; b=np.ascontiguousarray(a).view(np.uint32)[...,0]
    for _ in range(3): b=_dua(b)
    HO,WO=W2 or (H2,Wd); r=math.radians(deg); c,s=math.cos(r),math.sin(r); Y,X=np.mgrid[0:HO,0:WO]; u=(X-ox-cx)/skala; v=(Y-oy-cy)/skala
    x=np.floor((cx+.5+(u*c+v*s)/sx)*8).astype(int); y=np.floor((cy+.5-u*s+v*c)*8).astype(int); ok=(x>=0)&(x<Wd*8)&(y>=0)&(y<H2*8); o=np.zeros((HO,WO),np.uint32); o[ok]=b[y[ok],x[ok]]
    return o.view(np.uint8).reshape(HO,WO,4).copy()
def besar_(im,cx,cy,deg,sx=1.0):
    """seperti gulir, tetapi hasilnya gambar 200 x 172 dengan badan di tengahnya supaya sayap dan jubah tidak terpotong; -> (gambar, geser x, geser y)"""
    return gulir(im,cx,cy,deg,1.0,sx,(172,200),40,40)
def cahaya_mata(im,pilih,warna):
    """ganti warna piksel mata yang lolos pilih(r,g,b,y,x)"""
    im=im.copy(); a=im[...,:3].astype(int); Y,X=np.mgrid[0:im.shape[0],0:im.shape[1]]; e=pilih(a[...,0],a[...,1],a[...,2],Y,X)&(im[...,3]>0); im[e,:3]=warna; return im
def hidup(P,t,w=1.0,f=20,skala=1.0):
    """napas dan ayunan kecil di atas pose kunci supaya tidak pernah membeku"""
    s=math.sin(2*math.pi*t/f); c=math.sin(2*math.pi*(t-4)/f); P=dict(P)
    for k,g in (('b',.55),('bh',.6)):
        if k in P: P[k]=P[k]+g*(s if k=='b' else c)*w*skala
    for k,g in (('aN',3.2),('aF',-3.2)):
        if k in P: P[k]=(P[k][0]+g*c*w*skala,P[k][1]+g*1.4*math.sin(2*math.pi*(t-7)/f)*w*skala)
    return P
def getar(t,a,seed=0): R=fx.random.Random(seed*1009+int(t)); return R.uniform(-a,a),R.uniform(-a,a)
def ukur(S,nama='kisah'):
    """perkiraan memori sheet: jumlah luas potongan yang berbeda"""
    luas=0; ada=set()
    for f in S.seq[nama]['frames']:
        a=f[...,3]; ys,xs=np.where(a>0); c=f[ys.min():ys.max()+1,xs.min():xs.max()+1]; k=c.tobytes()
        if k not in ada: ada.add(k); luas+=c.shape[0]*c.shape[1]
    n=len(S.seq[nama]['frames']); print('%s %s: %d gambar, %d unik, %.1f MB dari 12,6 (kotak rata-rata %d px), kotak %s'%(S.mod,nama,n,len(ada),luas*4/1e6,luas//max(1,len(ada)),kotak(S.seq[nama]['frames'],0)),flush=True)
def periksa(S,k=2,cols=10,langkah=4,nama='kisah',dari=0,sampai=None):
    """lembar periksa tiap beberapa gambar + pemeriksaan gambar pertama dan terakhir"""
    fr=S.seq[nama]['frames']; ukur(S,nama); print('   awal = akhir:',np.array_equal(fr[0],fr[-1])); lihat(S,nama,list(range(dari,sampai or len(fr),langkah)),k=k,cols=cols,out='kisah_%s.png'%S.mod)
def panggung(im,un,ov,X,Y,ox=0,oy=0):
    """stage() untuk gambar badan yang kanvasnya lebih besar: (ox,oy) = pinggiran tambahannya"""
    o=stage(im,un,ov,rnd(X)-ox,rnd(Y)-oy); LETAK[id(o)]=(rnd(X),rnd(Y)); return o
_PUDAR=np.clip((np.arange(166)+1)/26,0,1)[:,None]**1.3*np.minimum(1,np.minimum(np.arange(260)+1,260-np.arange(260))/16)[None,:]
def pudar_tepi(S,nama='kisah'):
    """layar ponsel jauh lebih tinggi dari kanvasnya: yang datang dari langit atau pergi ke sana memudar di tepi, tidak terpotong garis lurus.
    Gambarnya diubah di tempat, karena letak badannya dicatat menurut gambar itu"""
    for f in {id(f):f for f in S.seq[nama]['frames']}.values(): a=f[...,3]*_PUDAR; f[...,3]=np.where(_PUDAR==1,f[...,3],np.where(a<10,0,np.floor(a+.5))).astype(np.uint8); f[f[...,3]==0]=0
def belah(part,x=0,miring=.35):
    """benda terpotong dua oleh garis miring, tepi potongannya menyala"""
    A_={}; B_={}
    for (u,v),c in part.items(): d=u-x-miring*v; (A_ if d<0 else B_)[(u,v)]=JT if abs(d)<.8 else c
    return pusatkan(A_),pusatkan(B_)
def bayang(o,x,r,a,y=73):
    """bayangan benda yang sedang jatuh"""
    for X in range(-int(r),int(r)+1):
        h=1.8*math.sqrt(max(0,1-(X/max(r,1))**2))
        for j in range(-int(h+.5),int(h+.5)+1): o[(rnd(x)+X,y+j)]=A((20,18,30),a)
    return o
_h=lambda s:'\n'.join(r+r[-2::-1] for r in s.strip('\n').split('\n'))
BESAR=pusatkan(seni(_h("""
.......aaaaaaaa
.aaa..aabbbbbbb
abcdaaabcccdddd
abcccccccddeeee
abbccccbbbaaaaa
.aabbbbaaabmmmm
...aabbbabmmnnn
....aabbabmnnnn
.....aabbbmmnnn
......aabbbmmmm
.......aabbbbbb
........aaabbbb
...........aaaa"""),_DW))
def dron_besar(o,x,y,t,mata=JG,inti=JT,miring=0.0,a=255):
    """dron berat bermeriam: matanya sekaligus larasnya; dua semburan kecil menahannya di udara"""
    q={(u,v+rnd(miring*u/14)):(mata if c==JG else inti if c==JT else c) for (u,v),c in BESAR.items()}
    for s in (-1,1):
        for j in range(5+(t+s)%3): w=1 if j<3 else 0; [o.__setitem__((rnd(x)+s*12+k,rnd(y)-1+j+rnd(miring*s*.85)),A(JT if j<2 else JG,a*(1-j/8))) for k in range(-w,w+1)]
    return tempel(o,q,x,y,a)
