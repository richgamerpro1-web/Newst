"""Iron Man tampak depan sebagai boneka yang bisa digerakkan, dan zirah nanonya yang mengalir keluar dari reaktor di dadanya.

Zirahnya seluruhnya piksel frame 184 dari sources/ironman_land_dust_sheet.webp, dipotong menjadi kepala, badan, lengan, dan kaki.
Yang tidak ada di lembar mana pun hanya orang di dalamnya: kepala tanpa helm dan baju hitamnya digambar di sini, sebesar badan zirahnya.
"""
import math
import numpy as np
from jentik import U
from engine import rnd
Z=U(184).copy(); Z[Z[...,3]<200]=0; H,W=Z.shape[:2]      # 39 x 41; tengah kedua kaki di x = 20, sol di y = 38
KAKI=(20,38); RX,RY=21,16      # titik pijak dan reaktornya
def huruf(baris,x0,y0,pal):
    o=np.zeros((H,W,4),np.uint8)
    for j,b in enumerate(baris):
        for i,h in enumerate(b):
            if h!='.': o[y0+j,x0+i]=(*pal[h],255)
    return o
# ------------------------------------------------------------------ potongan zirah: (y, x awal, x akhir) tiap baris
def pilih(baris):
    m=np.zeros((H,W),bool)
    for y,a,b in baris: m[y,a:b+1]=True
    return m&(Z[...,3]>0)
M_KEPALA=pilih([(y,14,25) for y in range(1,12)]+[(12,18,23)])
KIRI={12:14,13:14,14:14,15:14,16:14,17:14,18:13,19:13,20:12,21:12,22:12,23:12,24:13,25:13,26:12}; KANAN={y:27 if y>=22 else 25 for y in range(12,26)}
M_LKI=pilih([(y,0,x) for y,x in KIRI.items()]); M_LKA=pilih([(y,x,W-1) for y,x in KANAN.items()])      # lengan di kiri dan kanan layar
M_KKI=pilih([(y,10,17) for y in range(27,38)]+[(26,14,18),(27,14,18),(28,14,18)]); M_KKA=pilih([(y,22,30) for y in range(27,38)]+[(26,22,26)])
M_BADAN=(Z[...,3]>0)&~(M_KEPALA|M_LKI|M_LKA|M_KKI|M_KKA)
# ------------------------------------------------------------------ orang di dalamnya
PK={'K':(24,15,18),'h':(46,29,27),'H':(82,53,41),'y':(126,84,60),'s':(232,180,142),'S':(249,212,176),'d':(196,138,106),'D':(150,94,76),'b':(58,36,32),'w':(244,240,234),'e':(38,24,26),
    'a':(17,20,28),'c':(30,35,46),'g':(44,51,64),'l':(62,72,88),'p':(34,44,54),'q':(52,66,78),'r':(72,89,102),'o':(15,17,22),'t':(108,126,138)}
KEPALA=huruf([
"...KKKKKK...",
"..KHyyyHHK..",
".KhHyyHyHHK.",
".KhHHyHyHhhK",
"KhhHhHhHhhHK",
"KhhhdsSSsshK",
"KhKdsSSSSssK",
"KhdbbbSSbbbK",
"KDdswesSsweK",
".KDdssSSdssK",
".KDdssSddssK",
".KDdsbbbbbsK",
"..KDdbdDDbK.",
"...KDbbbbK..",
"....DddK...."],14,0,PK)
def kain():
    """sweter hitam, celana kelabu, sepatu gelap: bentuk zirahnya tanpa pelatnya, satu px lebih ramping"""
    o=np.zeros((H,W,4),np.uint8)
    B=[(13,16,24,"aacDddaca"),(14,14,26,"aclgccaacccca"),(15,14,26,"acglgccccggca"),(16,15,25,"acgggccccga"),(17,15,25,"accggcccgga"),(18,16,24,"accccccca"),(19,16,24,"acgccccga"),(20,16,24,"acglccgca"),(21,16,24,"accgccgca"),(22,16,24,"acgccccca"),(23,16,24,"accglgcca"),(24,16,24,"aacccccaa"),(25,16,24,"oppqqqppo"),(26,16,25,"oqqrqoqrqo")]
    for y,a,b,h in B:
        for i,z in enumerate(h): o[y,a+i]=(*PK[z],255)
    return o
KAIN=kain()
def kaki(sisi):
    o=np.zeros((H,W,4),np.uint8); M=M_KKI if sisi=='ki' else M_KKA
    for y in range(26,38):
        xs=np.where(M[y])[0]
        if not len(xs): continue
        a,b=int(xs[0]),int(xs[-1])
        if y<34 and b-a>=4: (a,b)=(a+(sisi=='ka' and y>28),b-(sisi=='ki' and y>28))
        n=b-a
        for x in range(a,b+1):
            i=x-a; sepatu=y>=(35 if sisi=='ki' else 34)
            if sepatu: c='o' if i in (0,n) or y==(37 if sisi=='ki' else 36) else 'g' if i==1 and y<=35 else 'c'
            else: c='o' if i in (0,n) else 'r' if i==(2 if sisi=='ki' else 1)+(y%5==0) else 'q' if i<=n//2 else 'p'
            o[y,x]=(*PK[c],255)
    return o
KAKI_KI,KAKI_KA=kaki('ki'),kaki('ka')
# ------------------------------------------------------------------ lengan: gambar tegak (bahu di atas) yang diputar pada sendinya
def lajur(M,y0,y1,poros):
    """baris-baris lengan zirah diluruskan: tiap baris digeser sampai porosnya di tengah (kolom 3)"""
    o=np.zeros((y1-y0+1,7,4),np.uint8)
    for y in range(y0,y1+1):
        for x in np.where(M[y])[0]:
            i=int(x)-poros[y]+3
            if 0<=i<7: o[y-y0,i]=Z[y,x]
    return o
P_KI={12:13,13:13,14:12,15:12,16:12,17:12,18:11,19:10,20:10,21:10,22:10,23:10,24:10,25:10,26:10}; P_KA={12:26,13:26,14:26,15:26,16:26,17:26,18:26,19:26,20:27,21:28,22:28,23:28,24:28,25:28}
def L_(baris): return np.array([[(*PK[h],255) if h!='.' else (0,0,0,0) for h in b] for b in baris],np.uint8)
ATAS_KI=(lajur(M_LKI,12,18,P_KI),L_([".aaaa..",".aclga.",".aglca.",".agcca.",".accca.",".accca.","..aca.."]))
BAWAH_KI=(lajur(M_LKI,18,26,P_KI),L_(["..aca..",".aggca.",".aclca.",".accca.","..aca..","..KdK..",".KsSdK.",".KssdK.","..KKK.."]))
ATAS_KA=(lajur(M_LKA,12,18,P_KA),L_([".aaaa..",".accga.",".accga.",".accca.",".accca.",".accca.","..aca.."]))
BAWAH_KA=(lajur(M_LKA,18,25,P_KA),L_(["..aca..",".accga.",".acgca.",".accca.","..aca..",".KdsdK.",".KdssK.","..KKK.."]))
SK,SA=(13.0,13.0),(25.9,13.0); PA,PB=5.2,7.0      # letak bahu, panjang lengan atas dan lengan bawah sampai pergelangan
KI0,KA0=(-14,-10),(6,14)      # sudut lengan frame 184: derajat dari bawah, positif ke kanan layar
def putar_lajur(tex,sendi,sudut,skala=1.0,n=5):
    """gambar tegak diputar pada sendinya; tiap px diambil suara terbanyak dari n x n titik supaya tepinya tidak bergerigi -> {(x,y): (i tekstur, j tekstur)}"""
    a=math.radians(sudut); c,s=math.cos(a),math.sin(a); h,w=tex.shape[:2]; R=int(h*skala)+4; o={}
    for Y in range(int(sendi[1])-R,int(sendi[1])+R+1):
        for X in range(int(sendi[0])-R,int(sendi[0])+R+1):
            hit={}; kosong=0
            for u in range(n):
                for v in range(n):
                    dx,dy=X+(u+.5)/n-.5-sendi[0],Y+(v+.5)/n-.5-sendi[1]; j=(dx*s+dy*c)/skala; i=(dx*c-dy*s)/skala; q=(int(math.floor(i+3.5)),int(math.floor(j+1.0)))
                    if 0<=q[0]<w and 0<=q[1]<h and tex[q[1],q[0],3]: hit[q]=hit.get(q,0)+1
                    else: kosong+=1
            if sum(hit.values())>=kosong: o[(X,Y)]=max(hit,key=lambda k:(hit[k],-abs(k[0]-3)))
    return o
def raih(bahu,x,y,tekuk=-1):
    """sudut (lengan atas, lengan bawah) supaya telapaknya sampai di (x,y); tekuk -1 = sikunya ke kiri layar"""
    dx,dy=x-bahu[0],y-bahu[1]; d=max(abs(PA-PB)+.05,min(PA+PB-.05,math.hypot(dx,dy))); a=math.degrees(math.atan2(dx,dy)); b=math.degrees(math.acos((PA*PA+d*d-PB*PB)/(2*PA*d))); s=ujung(bahu,a+tekuk*b,PA)
    return a+tekuk*b,math.degrees(math.atan2(bahu[0]+math.sin(math.radians(a))*d-s[0],bahu[1]+math.cos(math.radians(a))*d-s[1]))
def ujung(sendi,sudut,p): a=math.radians(sudut); return sendi[0]+math.sin(a)*p,sendi[1]+math.cos(a)*p
# ------------------------------------------------------------------ aliran nano: kapan zirahnya sampai di tiap piksel (tick sesudah reaktornya diketuk)
def rapat(M,luar,tepi,lutut):
    """kaki melayang: geseran tiap baris yang membuat tepi luarnya lurus ke bawah, telapaknya ikut baris terakhir betis"""
    o={}
    for y in range(24,38):
        xs=np.where(M[y])[0]
        if len(xs): o[y]=tepi-int(xs[0] if luar=='kiri' else xs[-1]) if y<=lutut else o[lutut]
    return o
RAPAT={'ki':rapat(M_KKI,'kiri',15,33),'ka':rapat(M_KKA,'kanan',26,33)}
def acak(*k):
    n=0
    for v in k: n=(n*1103515245+int(v)*12345+7919)&0x7fffffff
    n^=n>>13; n=(n*1274126177)&0x7fffffff; return ((n^(n>>16))&0xffff)/65535
def jalan(m,mulai):
    """jarak terpendek di dalam badan dari titik mulai (Dijkstra pada delapan tetangga)"""
    import heapq
    d=np.full((H,W),1e9); q=[]
    for (x,y),v in mulai.items(): d[y,x]=v; q.append((v,x,y))
    heapq.heapify(q)
    while q:
        v,x,y=heapq.heappop(q)
        if v>d[y,x]: continue
        for a in (-1,0,1):
            for b in (-1,0,1):
                X,Y=x+a,y+b
                if (a or b) and 0<=X<W and 0<=Y<H and m[Y,X] and v+math.hypot(a,b)<d[Y,X]: d[Y,X]=v+math.hypot(a,b); heapq.heappush(q,(d[Y,X],X,Y))
    return d
def lidah(x,y,cx=RX,cy=RY):
    """tepinya menjulur seperti lidah, bukan lingkaran rapi"""
    a=math.atan2(y-cy,x-cx); r=math.hypot(x-cx,y-cy); return 2.6*math.sin(a*5+1.3)+1.5*math.sin(a*9-r*.5+.4)+1.0*(acak(x,y,3)-.5)
LAJU=1.75      # tick untuk tiap px yang dilalui
_badan=(Z[...,3]>0)|(KAIN[...,3]>0)|(KAKI_KI[...,3]>0)|(KAKI_KA[...,3]>0); _d=jalan(_badan&~M_KEPALA,{(RX,RY):0})
TIBA=np.where(_d<1e8,_d*LAJU,0)
for _y in range(H):
    for _x in range(W): TIBA[_y,_x]=max(0,TIBA[_y,_x]+lidah(_x,_y)*min(1,TIBA[_y,_x]/6))
TANGAN=8*LAJU      # saat alirannya sampai di bahu; lengan dan tangan menyusul
def tiba_lengan(atas,i,j): return TANGAN+(j if atas else 6+j)*1.9+.9*(acak(i,j,5 if atas else 6)-.5)+1.9*math.sin(i*1.9+j*.5)
WAJAH=np.zeros((H,W),bool); WAJAH[4:12,18:25]=True; WAJAH[12,18:24]=True; WAJAH[4,24]=False
HELM,TOPENG=46,72      # helmnya tumbuh dari tengkuk ke ubun-ubun, lalu topengnya menutup dari atas
_h=(M_KEPALA|(KEPALA[...,3]>0))&~WAJAH; _d=jalan(_h,{(16,11):0,(17,12):0}); TIBA_K=np.where(WAJAH,TOPENG+(np.mgrid[0:H,0:W][0]-4)*1.15,HELM+np.where(_d<1e8,_d,14)*1.25)
for _y in range(H):
    for _x in range(W): TIBA_K[_y,_x]+=(.9 if WAJAH[_y,_x] else 1.6)*(acak(_x,_y,8)-.5)+(.9*math.sin(_x*1.7) if WAJAH[_y,_x] else 0)
SELESAI=TOPENG+8*1.15+13
BATU=[(24,32,42),(46,60,74),(82,102,122),(134,160,178),(196,216,226)]      # logam nano sebelum menjadi pelat merah-emas
def warna(kain,zirah,umur,h,t):
    """satu piksel menurut umurnya sejak aliran nanonya sampai: kain -> tepi putih -> logam kelabu berkilau -> pelat zirah"""
    if umur<0: return (tuple(int(v) for v in kain[:3]) if umur<-2.5 or h>.3 else (104,150,172)) if kain[3] else None
    if umur<1.7: return (246,251,255) if kain[3] or zirah[3] else None
    if not zirah[3]: return None if umur>3 else (150,180,198) if kain[3] else None
    r,g,b=(int(v) for v in zirah[:3]); l=(r*3+g*6+b)/10; k=0 if l<40 else 1 if l<72 else 2 if l<120 else 3
    if umur<3.4: return BATU[min(4,k+2)]
    ganti=8.5+4.5*h
    if umur<ganti: return BATU[min(4,k+(1 if math.sin(umur*1.5+h*6.3)>.45 else 0))]
    if umur<ganti+1.6: return tuple(min(255,int(v*.6+100)) for v in (r,g,b))
    return r,g,b
MATA=[(19,8),(20,8),(23,8),(24,8)]
def boneka(ki=KI0,ka=KA0,nano=1e9,t=0,kepala=(0,0),badan=0,mata=1.0,kaki_=(0,0),depan='ki',serpih=None,asal=(34,36)):
    """gambar badannya di koordinat rig -> kanvas 86 x 120. nano = tick sejak reaktornya diketuk; sebelum itu ia masih memakai baju"""
    o=np.zeros((86,120,4),np.uint8); ox,oy=asal
    def taruh(x,y,c):
        if c and 0<=x+ox<120 and 0<=y+oy<86: o[y+oy,x+ox]=(*c,255)
    def lapis(kn,m,T,dx=0,dy=0,z=Z,condong=None):
        geser=abs(dx)/3
        for y in range(H):
            if condong: dx=rnd(geser*RAPAT[condong].get(y,0)) if dx or geser else 0
            for x in range(W):
                k,q=kn[y,x],(z[y,x] if m[y,x] else (0,0,0,0))
                if not (k[3] or q[3]): continue
                u=nano-T[y,x]; taruh(x+dx,y+dy,warna(k,q,u,acak(x,y,1),t))
                if serpih is not None and 0<=u<7 and acak(x,y,4)<.2: serpih.append((x+dx+ox,y+dy+oy,u,acak(x,y,9)))
    def lengan(sisi,sudut):
        atas,bawah=(ATAS_KI,BAWAH_KI) if sisi=='ki' else (ATAS_KA,BAWAH_KA); bahu=SK if sisi=='ki' else SA; bahu=(bahu[0],bahu[1]+badan); siku=ujung(bahu,sudut[0],PA)
        for (kn,zr),s,a,at in ((bawah[::-1],siku,sudut[1],False),(atas[::-1],bahu,sudut[0],True)):
            for (x,y),(i,j) in putar_lajur(np.where((kn[...,3:]>0)|(zr[...,3:]>0),255,0).astype(np.uint8).repeat(4,-1),s,a).items():
                u=nano-tiba_lengan(at,i,j); taruh(x,y,warna(kn[j,i],zr[j,i],u,acak(i,j,2),t))
                if serpih is not None and 0<=u<7 and acak(i,j,4)<.2: serpih.append((x+ox,y+oy,u,acak(i,j,9)))
        return ujung(siku,sudut[1],PB)
    lapis(KAKI_KI,M_KKI,TIBA,kaki_[0],condong='ki'); lapis(KAKI_KA,M_KKA,TIBA,kaki_[1],condong='ka')
    if depan!='ka': lengan('ka',ka)
    lapis(KAIN,M_BADAN,TIBA,0,badan)
    if nano<TIBA[RY,RX]+12:      # reaktornya menyala menembus bajunya
        for x,y,c in ((20,15,(150,226,255)),(21,15,(255,255,255)),(22,15,(150,226,255)),(20,16,(96,190,244)),(21,16,(255,255,255)),(22,16,(96,190,244)),(21,17,(120,210,250))): taruh(x,y+badan,c)
    lapis(KEPALA,M_KEPALA,TIBA_K,kepala[0],kepala[1]+badan)
    if nano>TOPENG+8*1.15:
        for x,y in MATA: c=np.array((66,50,44))*(1-mata)+np.array((214,250,255) if mata>.99 else (150,220,240))*mata; taruh(x+kepala[0],y+kepala[1]+badan,tuple(int(v) for v in c))
    if depan=='ka': lengan('ka',ka)
    p=lengan('ki',ki); a=ujung(ujung((SA[0],SA[1]+badan),ka[0],PA),ka[1],PB)
    return o,(p[0]+ox,p[1]+oy),(a[0]+ox,a[1]+oy)
