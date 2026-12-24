"""Shang-Chi: badan dan kepala = piksel sprite asli; lengan dengan lima gelang di tiap lengan bawah; cincin api di belakangnya.

Pose diamnya sama persis dengan gambar pemilik repo. Saat berjalan ia menoleh: raut muka dan garis bajunya bergeser 1-2 px ke arah jalan."""
from rig import *
NAME='shang-chi'; N=16; MS=54; G=71; CX=54.0
h=Hero(NAME)
RX,RY=54,42                                   # titik tengah cincin api di pose diam
# ---------------------------------------------------------------- kaki
FOOT=Foot(heel="""
ddfdf
dddd.
fd...""",flat="""
ddf
dddf
ddddf""",up1="""
dd..
ddd.
dddf
..ddf""",up2="""
dd.
ddd
.ddd
..ddf
...df""",down="""
dd.
ddd
.ddf
..df""")
FOOT.g['luar']=("""
..fdd
.fddd
fdddd""",3,0)                                 # pose diam: ujung sepatu kiri mengarah ke luar, seperti aslinya
def baris(rows,j0,j1,n):
    """baris piksel asli {y:(x0,x1)} -> baris isi relatif terhadap sumbu tulang j0->j1 yang tegak, jadi di pose diam hasilnya persis"""
    o=[]; src=h.rows(rows); y0=min(rows)
    for i in range(n):
        cx=j0[0]+(j1[0]-j0[0])*(i+.5)/n; o.append([(x-cx,src[(x,y0+i)]) for x in range(rows[y0+i][0],rows[y0+i][1]+1) if (x,y0+i) in src])
    return o
class Batang(Strip):
    """dua ruas; ruas ke-2 mulai di baris 'split'"""
    def __init__(s,a,b): s.rows=a+b; s.split=len(a); s.n=len(s.rows)
HIP,LUT,KIK=(51.0,62.0),(50.8,66.5),(50.4,71.0)
near=Batang(baris({y:(49,52) for y in range(62,67)},HIP,LUT,5),baris({67:(49,52),68:(49,51),69:(49,51),70:(49,51)},LUT,KIK,4))
C=lambda p:(108-p[0],p[1])
far=Batang(baris({y:(56,59) for y in range(62,67)},C(HIP),C(LUT),5),baris({67:(56,59),68:(57,59),69:(57,59),70:(57,59)},C(LUT),C(KIK),4))
legN=Leg(near,FOOT,4.9,4.9,G); legF=Leg(far,FOOT,4.9,4.9,G)
# ---------------------------------------------------------------- lengan: lengan atas 6 baris, lengan bawah 9 baris (gelang di baris 0,2,4,6,8)
BAHU,SIKU,TANGAN=(46.2,48.0),(44.5,54.0),(44.0,63.0)
ATN=baris({48:(45,47),49:(44,47),50:(44,47),51:(43,47),52:(43,47),53:(42,46)},BAHU,SIKU,6)
BWN=baris({54:(42,46),55:(42,46),56:(42,46),57:(42,46),58:(42,46),59:(42,45),60:(42,45),61:(42,45),62:(42,45)},SIKU,TANGAN,9)
ATF=baris({48:(60,63),49:(61,64),50:(61,64),51:(61,65),52:(61,65),53:(62,66)},C(BAHU),C(SIKU),6)
BWF=baris({54:(62,66),55:(62,66),56:(62,66),57:(62,66),58:(62,66),59:(63,66),60:(63,66),61:(63,66),62:(63,66)},C(SIKU),C(TANGAN),9)
LA,LB=math.hypot(BAHU[0]-SIKU[0],6),math.hypot(SIKU[0]-TANGAN[0],9)
DIAMN=(math.degrees(math.atan2(SIKU[0]-BAHU[0],6)),math.degrees(math.atan2(TANGAN[0]-SIKU[0],9))); DIAMF=(-DIAMN[0],-DIAMN[1])
KEPAL=[(28,("""
cchg
chcg
hghg""",2,0)),(66,("""
.cch.
cchhg
chchg
.hgg.""",1,0)),(116,("""
cch.
chchg
hchhg
.ggg.""",0,2)),(999,("""
.hgg
cchhg
chchg
cchg.""",2,3))]
TELAPAK=[(28,("""
cchg
cchg
c.hg
c.c.""",2,0)),(66,("""
.cchc
ccchg
cchcc
.hg..""",1,0)),(116,("""
.cc..
cccgc
ccchg
hccgc
.hg..""",0,2)),(999,("""
c.c..
ccchg
ccchg
cchg.""",2,3))]
def pilih(L,t):
    t=((t+180)%360)-180
    for lim,g in L:
        if abs(t)<=lim: break
    txt,ax,ay=g
    if t<-28:                                 # lengan ke belakang: tangannya dicermin
        R=[l.ljust(5,'.')[::-1] for l in txt.strip('\n').split('\n')]; return '\n'.join(R),4-ax,ay
    return txt,ax,ay
def ruas(rows,a,th):
    """gambar satu ruas sepanjang sudut th (0 = ke bawah, 90 = ke kanan) mulai titik a. Baris tegak/mendatar tetap utuh, jadi gelangnya selalu lima"""
    n=len(rows); r=math.radians(th); d=(math.sin(r),math.cos(r)); o={}; t=((th+180)%360)-180
    if abs(t)<=24:
        for i,row in enumerate(rows):
            cx=a[0]+d[0]*(i+.5)
            for q,c in row: o[(rnd(cx+q),rnd(a[1])+i)]=c
    elif abs(t)>=156:
        for i,row in enumerate(rows):
            cx=a[0]+d[0]*(i+.5)
            for q,c in row: o[(rnd(cx-q),rnd(a[1])-1-i)]=c
    elif 66<=abs(t)<=114:
        s=1 if t>0 else -1; x0=rnd(a[0]) if s>0 else rnd(a[0])-1
        for i,row in enumerate(rows):
            cy=a[1]+d[1]*(i+.5)
            for q,c in row: o[(x0+s*i,rnd(cy-s*q))]=c
    else:
        nx,ny=d[1],-d[0]; m=int(n+6)
        for X in range(int(a[0])-m,int(a[0])+m+1):
            for Y in range(int(a[1])-m,int(a[1])+m+1):
                u=(X-a[0]+.01)*d[0]+(Y+.5-a[1])*d[1]; v=(X-a[0])*nx+(Y+.5-a[1])*ny
                if not 0<=u<n: continue
                row=rows[int(u)]; k=rnd(v-row[0][0])
                if 0<=k<len(row): o[(X,Y)]=row[k][1]
    return o
KOSONG={'p':'g','t':'k','s':'g','r':'g'}       # lengan bawah tanpa gelang: kain lengan bajunya saja
def lengan(at,bw,sh,tu,tf,gelang=(1,1,1,1,1),tangan='kepal',jauh=0):
    """-> (piksel, siku, pergelangan). gelang[i]=0 berarti gelang ke-i (0 = dekat siku) sedang lepas dari lengan"""
    a,b=math.radians(tu),math.radians(tf); el=(sh[0]+LA*math.sin(a),sh[1]+LA*math.cos(a)); wr=(el[0]+LB*math.sin(b),el[1]+LB*math.cos(b))
    B=[[(q,KOSONG.get(c,c)) for q,c in r] if i%2==0 and not gelang[i//2] else r for i,r in enumerate(bw)]
    A=ruas(at,sh,tu); F=ruas(B,el,tf); t,ax,ay=pilih(TELAPAK if tangan=='telapak' else KEPAL,tf); H_=art(t,rnd(wr[0])-ax+(1 if jauh and -28<=tf<=28 else 0),rnd(wr[1])-ay)
    return merge(A,F,H_),el,wr
def letak(sh,tu,tf,i):
    """titik tengah gelang ke-i di lengan bawah"""
    a,b=math.radians(tu),math.radians(tf); el=(sh[0]+LA*math.sin(a),sh[1]+LA*math.cos(a)); u=2*i+.5; return el[0]+u*math.sin(b),el[1]+u*math.cos(b)
# ---------------------------------------------------------------- kepala: depan (asli), menoleh 1, menoleh 2
HD0=h.rows({y:(47,61) for y in range(29,45)})
def toleh(ganti):
    o=dict(HD0)
    for y,l in ganti.items():
        for x in range(47,62): o.pop((x,y),None)
        o.update(art(l,47,y))
    return o
HD1=toleh({39:'ahhcuuucccuuuha',40:'aghcczycccyzhga',42:'.aghcccchcchga.',44:'.aaghccxxxhgaa.'})
HD2=toleh({38:'afhcccccccccchfa'[:15],39:'ahhccuuucccuuha',40:'aghccczycccyzga',41:'.ahhccccccccca.',42:'.aghccccchccga.',43:'..ahhcccccca...',44:'.aaghcccxxhgaa.'})
HEAD=[HD0,HD1,HD2]
def kedip(p,k):
    """mata terpejam: kelopak menggantikan mata, alisnya tetap"""
    o=dict(p)
    for x in range(47,62):
        c=o.get((x,40))
        if c in ('z','y'): o[(x,40)]='h' if k<1 else 'u'
    return o
# ---------------------------------------------------------------- badan: syal, dada, sisik, sabuk
LEHER=h.rows({45:(47,61),46:(46,62)})
TR={47:(47,61),48:(48,60),49:(48,60),50:(48,60),51:(48,60),52:(48,60),53:(48,60),54:(48,60),55:(49,59),56:(49,59),57:(49,59),58:(49,59),59:(49,59),60:(48,60),61:(48,60)}
TORSO=h.rows(TR); PINGGUL={(x,62):c for x,c in ((53,'o'),(54,'m'),(55,'o'))}; PINGGUL.update({(53,63):'m',(54,63):'a',(55,63):'m'})
def geserisi(p,k):
    """raut di dalam garis tepi bergeser k px ke kanan; garis tepinya tetap"""
    if not k: return dict(p)
    o={}; B={}
    for (x,y),c in p.items(): B.setdefault(y,{})[x]=c
    for y,r in B.items():
        xs=sorted(r); lo,hi=xs[0],xs[-1]
        while r.get(lo)=='a' and lo<hi: lo+=1
        while r.get(hi)=='a' and hi>lo: hi-=1
        for x in xs: o[(x,y)]=r[max(lo,x-k)] if lo<=x<=hi and max(lo,x-k) in r else r[x]
    return o
BADAN=[TORSO,geserisi(TORSO,1),geserisi(TORSO,2)]; SYAL=[LEHER,geserisi(LEHER,1),geserisi(LEHER,1)]
# ---------------------------------------------------------------- cincin api
_F=np.asarray(Image.open(f'{DATA}fx_{NAME}.png').convert('RGBA'))
ASLI={(int(x),int(y)):tuple(int(v) for v in _F[y,x]) for y,x in zip(*np.where(_F[...,3]>0))}
MERAH,JINGGA,TUA,KUNING=(246,70,36),(255,140,40),(255,120,40),(255,204,72); PIJAR=(255,240,190); PANAS={MERAH:TUA,JINGGA:KUNING,TUA:(255,226,130),KUNING:(255,252,224)}; CAHAYA=(255,84,30); EMAS=(255,170,50)
_G=[(-8.5,1),(-7.5,2),(-6.5,4),(-6,8),(-5.5,11),(-5,16),(-4.5,23),(-4,33),(-3.5,44),(-3,62),(-2.5,78),(-2,100),(-1.95,105),(1.95,107),(2.5,97),(3,75),(3.5,56),(4,41),(4.5,31),(5,21),(5.5,13),(6,9),(6.5,5),(7,3),(8,1),(8.6,0)]
def _cahaya(d):
    """alfa cahaya merah menurut jarak d dari tengah pita (px); diukur dari gambar aslinya"""
    if d<=_G[0][0] or d>=_G[-1][0]: return 0
    for (a,x),(b,y) in zip(_G,_G[1:]):
        if d<=b: return x+(y-x)*(d-a)/(b-a)
PUTAR=4                                       # pola apinya maju 4 petak (dari 32) tiap 16 satuan waktu
def api(t=0.0,dx=0.0,dy=0.0,R=18.5,utuh=0.0,a=1.0,liar=0.0,tebal=1.0,inti=0.0,mulai=None):
    """cincin api. t: 16 satuan = satu putaran pola; R jari-jari; utuh 0 = berakhir di belakang lengan seperti aslinya, 1 = lingkaran penuh;
    liar 0..1 lidah api; inti 0..1 = memutih; mulai (0..1) = bagian lingkaran yang sudah tergambar dari puncaknya"""
    f=t/16*PUTAR; bulat=abs(f-round(f))<1e-6; diam=bulat and not dx and not dy and R==18.5 and not liar and a==1 and not inti and mulai is None and tebal==1
    if diam and utuh<=0: return dict(ASLI)
    o={}; X0,Y0=RX+rnd(dx),RY+rnd(dy); m=int(R+10); per=360/32; w=1.95*tebal; bts=135+45*max(0,min(1,utuh)) if mulai is None else 180*mulai
    for x in range(X0-m,X0+m+1):
        for y in range(Y0-m,Y0+m+1):
            r=math.hypot(x-X0,y-Y0); d=r-R
            if d<-8.5 or d>8.6+3*liar: continue
            th=math.degrees(math.atan2(-(y-Y0),x-X0)); dari=abs(((90-th+180)%360)-180)      # derajat dari puncak
            if dari>bts+.01: 
                if dari<bts+14: 
                    q=_cahaya(d)*a*(1-(dari-bts)/14)
                    if q>=1: o[(x,y)]=(*CAHAYA,int(q))
                continue
            lidah=0
            if liar:
                q=math.sin(math.radians(7*th)+2*math.pi*t/16)+.8*math.sin(math.radians(11*th)-4*math.pi*t/16)+.6*math.sin(math.radians(17*th)+6*math.pi*t/16); lidah=max(0,q-.35)*2.0*liar
            if -w<=d<=w+lidah:
                if d>w*.485 : c=MERAH if d>.48*tebal+lidah*.55+.45 else JINGGA
                elif d>.05*tebal: c=JINGGA
                elif d>=-.82*tebal:
                    z=((th+f*per+per/2)%per)-per/2; c=KUNING if abs(z)<3.7 else TUA
                    if bulat and not liar and tebal==1 and R==18.5: k=ASLI.get((x-rnd(dx),y-rnd(dy))); c=k[:3] if k and k[3]==255 else c
                else: c=MERAH
                if inti: c=tuple(rnd(p+(q-p)*min(1,inti)) for p,q in zip(c,PANAS[c]))
                o[(x,y)]=(*c,int(255*a))
            else:
                q=_cahaya(d-(lidah if d>0 else 0))
                if q and q*a>=1: o[(x,y)]=(*CAHAYA,int(q*a))
    return o
def bara(o,t,dx=0.0,dy=0.0,R=18.5,n=5,a=1.0,seed=3):
    """bara yang lepas dari cincin dan naik; tiap bara lahir dan padam di dalam satu putaran 16 satuan"""
    import random
    Q=random.Random(seed)
    for i in range(n):
        th=math.radians(Q.uniform(12,168)); lahir=Q.uniform(.6,7.5); umur=Q.uniform(5,7.6); u=((t%16)-lahir)/umur; z=Q.uniform(2.5,6)
        if not 0<=u<1: continue
        r=R+1.5+z*u; x=RX+dx+math.cos(th)*r+1.2*math.sin(5*u+i); y=RY+dy-math.sin(th)*r-3.5*u*u; c=PIJAR if u<.25 else KUNING if u<.55 else JINGGA if u<.8 else MERAH
        o[(rnd(x),rnd(y))]=(*c,int(255*a*(1 if u<.7 else (1-u)/.3)))
    return o
def kilau(px):
    """cahaya emas di sekitar gelang yang ada di gambar"""
    src=[k for k,c in px.items() if c in 'pt' and 40<=k[1]]; g={}
    for (x,y) in src:
        for i in range(-5,6):
            for j in range(-5,6):
                d=math.hypot(i,j)
                if d<=5.2:
                    a=50 if d<1.5 else 50*math.exp(-(d-1)*.62); q=(x+i,y+j); g[q]=max(g.get(q,0),a)
    return {k:(*EMAS,int(v)) for k,v in g.items() if v>=2}
# ---------------------------------------------------------------- jalan
g=Gait(N=N,a=6.0,lift=3.0,bob=1.0)
OXN,OXF=-.6,.6
KHUSUS=dict(sn=0.0,sf=0.0,pN=0.0,pF=0.0,R=18.5,ra=1.0,it=0.0,lp=0.0)      # untuk jurus: bahu maju, telapak terbuka, besar/terang/panas cincin api
def standP(): return dict(b=0.0,bh=0.0,ln=0.0,tw=0.0,hd=0.0,aN=DIAMN,aF=DIAMF,lN=(-3.0,71,'flat'),lF=(3.0,71,'flat'),rx=0.0,ry=0.0,ut=0.0,li=0.0,kd=0.0,**KHUSUS)
def walkP(p):
    tw=cyc(p); bo=lambda q:-g.bobv(q); aN=-2-25*tw; aF=2+25*cyc(p,.02)
    return dict(b=bo(p)+1.1,bh=bo(p-.06)+1.1,ln=.7,tw=tw,hd=1.0,aN=(aN,aN+17-13*cyc(p,.11)),aF=(aF,aF+17+13*cyc(p,.11)),
        lN=legN.pose(g,p),lF=legF.pose(g,p+.5),rx=-1.4+.5*cyc(2*p,.2),ry=.7*bo(p-.16)+.6,ut=1.0,li=.55,kd=0.0)
def hips(P): b,tw,k=rnd(P['b']),P['tw'],P['hd']; d=lerp(3.0,1.7,k); return (54-d+.6*tw*k,62+b),(54+d-.6*tw*k,62+b)
def bahu(P):
    b,tw,k,ln=rnd(P['b']),P['tw'],P['hd'],P['ln']; return (BAHU[0]+.8*k-.6*tw+ln+P.get('sn',0),48+b),(108-BAHU[0]-1.0*k+.5*tw+ln+P.get('sf',0),48+b)
GELANG5=(1,1,1,1,1); LANTAI=73
def draw(P):
    f=Frame(h); b,bh,k,ln=rnd(P['b']),rnd(P['bh']),P['hd'],P['ln']; hipN,hipF=hips(P); shN,shF=bahu(P); v=0 if k<.34 else 1 if k<.72 else 2
    bawah=lambda x,y:y>LANTAI
    for L,hp,q,ox in ((legN,hipN,P['lN'],OXN),(legF,hipF,P['lF'],OXF)):       # menghadap depan: lututnya menekuk ke arah kita, jadi kakinya hanya memendek
        lurus=math.hypot(CX+ox+q[0]-hp[0],q[1]-hp[1])/2+.01; L.l1=L.l2=4.95 if k>=.34 else max(2.0,min(4.95,lurus))
    A,_,wF=lengan(ATF,BWF,shF,*P['aF'],P.get('gF',GELANG5),'telapak' if P.get('pF',0)>.5 else 'kepal',1); atasF=P.get('atasF',0)
    if not atasF: f.part(A,noline=bawah)
    x,y,q=P['lF']; Z,_=leg_at(legF,hipF,(CX+OXF+x,y),q); f.part(Z,noline=bawah)
    x,y,q=P['lN']; q='luar' if q=='flat' and k<.5 else q; Z,_=leg_at(legN,hipN,(CX+OXN+x,y),q); f.part(Z,noline=bawah)
    B=shear(BADAN[v],47,61,ln); f.put(shift(B,0,b)); f.put(shift(PINGGUL,0,b)) if k<.34 and b<=1 else None
    f.put(shift(SYAL[v],rnd(ln),b)); H_=HEAD[v]; H_=kedip(H_,P['kd']) if P.get('kd',0)>.3 else H_
    for z in range(bh+1,b+1): f.put(shift({q:c for q,c in H_.items() if q[1]>=43},rnd(ln*1.2),z))      # kepala terangkat: lehernya ikut memanjang
    f.put(shift(H_,rnd(ln*1.2),bh))
    if atasF: f.part(A,noline=bawah)
    A,_,wN=lengan(ATN,BWN,shN,*P['aN'],P.get('gN',GELANG5),'telapak' if P.get('pN',0)>.5 else 'kepal'); f.part(A,noline=(lambda x,y:y>LANTAI or (x>=48+rnd(ln) and y<=49+b) or (x>=47+rnd(ln) and y<=47+b)) if P.get('sn',0)<1.5 else bawah)
    f.px={q:c for q,c in f.px.items() if q[1]<=LANTAI}; f.wN,f.wF=wN,wF; return f
def lapis(P,t=0.0,cincin=True,**k):
    """-> (badan, cahaya di belakangnya): cincin api, bara, dan pantulan emas gelangnya; t dalam satuan 1/16 putaran"""
    f=draw(P); R=P.get('R',18.5); dx,dy=P.get('rx',0),P.get('ry',0); a=P.get('ra',1.0)
    un=api(t,dx,dy,R=R,utuh=P.get('ut',0),liar=P.get('li',0)*max(P.get('lp',0),math.sin(math.pi*((t/16)%1))**2),a=a,inti=P.get('it',0),**k) if cincin and a>.02 else {}
    if cincin and a>.02: bara(un,t,dx,dy,R=R,a=a)
    if P.get('b',0) or P.get('hd',0) or any(abs(p-q)>1e-6 for p,q in zip((*P['aN'],*P['aF']),(*DIAMN,*DIAMF))):       # pose diam sudah punya pantulan aslinya
        for q,c in kilau(f.px).items():
            if q not in un or un[q][3]<c[3]: un[q]=c
    return f,un
def gbr(P,t=0.0,**k): f,un=lapis(P,t,**k); return compose(un,f.rgba())
def walk(): return [gbr(walkP(i/N),i) for i in range(N)]
if __name__=='__main__':
    from view import *
    d=gbr(standP(),0); asli=np.zeros((H,W,4),np.uint8); asli[:90,:110]=h.a; o=compose(ASLI,asli); print('pose diam beda dari gambar asli:',int((np.abs(d.astype(int)-o.astype(int)).max(-1)>0).sum()),'px')
    e=(np.abs(d.astype(int)-o.astype(int)).max(-1)>0); print(sorted((int(x),int(y)) for y,x in zip(*np.where(e)))[:40])
    fr=walk(); sheet([d]+fr[:15],k=6,cols=8,name='sc.png',ground=74)
