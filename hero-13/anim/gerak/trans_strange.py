"""Babak trans dalam adegan masa depan Doctor Strange: kepalanya tersentak ke segala arah melihat semua kemungkinan sekaligus, jubahnya
berkibar, mata di dadanya menyala, gelang sihir berputar di kedua pergelangan, dan asap hijau mengelilinginya, sampai ia tersentak sadar.

python3 trans_strange.py      menulis ../preview/strange_trans.gif, strange_trans_sheet.png (bernomor), strange_trans_sheet_1x.png (transparan), dan .json
Semua piksel badannya dari pose 33 lembar pemilik repo (kepala terjaga dari pose 18, jubah dari pose 4); tolehan = piksel yang sama yang digeser."""
from aksi import *
import os
HJ=(98,226,128); HT=(196,255,190); HG=(40,132,92); HP=(236,255,230); HK=(142,240,160)
N=120; SADAR=100; ABU=((2,6),(55,59))                                      # panjang, saat tersentak sadar, kedip hitam-putih
MATA=(34,33); GELANG=((19,28.5,-14),(48,28,14)); KY0,KY1=6,25          # titik pada sel lembar 66x60
# arah kepala tiap saat: D depan, A atas, B bawah, L/R menoleh, LL/RR menoleh jauh
KEPALA=[(0,'D'),(6,'A'),(11,'R'),(15,'L'),(19,'R'),(23,'D'),(27,'RR'),(32,'L'),(35,'R'),(38,'L'),(41,'D'),(46,'RR'),(51,'AR'),(55,'D'),(60,'A'),(65,'L'),(68,'R'),(71,'LL'),(76,'RR'),(80,'AL'),(84,'L'),(87,'R'),(90,'A'),(94,'B'),(SADAR,'D')]
LETAK_={'D':(0,0),'A':(0,-2),'B':(0,1),'R':(2,0),'L':(-2,0),'RR':(3,0),'LL':(-3,0),'AR':(2,-2),'AL':(-2,-2)}
def rentang_(y): return (26,40) if y<15 else (28,39) if y<20 else (29,38) if y<22 else (30,37)
def ambil(f):
    """kepala satu pose: rambut, wajah, dan janggut tanpa kerah"""
    o=np.zeros_like(f)
    for y in range(KY0,KY1+1): a,b=rentang_(y); o[y,a:b+1]=f[y,a:b+1]
    return o
def toleh(h,k):
    """wajah menoleh ke kanan k piksel: pelipis dekat melebar, pelipis jauh hilang di balik wajah"""
    if k<0: q=np.zeros_like(h); q[:,1:]=h[:,1:][:,::-1]; q=np.roll(q,1,1); q=toleh(q,-k); z=np.zeros_like(h); q=np.roll(q,-1,1); z[:,1:]=q[:,1:][:,::-1]; return z
    o=h.copy()
    for y in range(15,KY1+1):
        a,b=rentang_(y); o[y,a:b+1]=0
        for x in range(a,b+1):
            s=x if x<=a+1 else x-k if x-k>=a+2 else a+1
            if x>b-(k>1): continue
            o[y,x]=h[y,s]
    if k>1:          # hidung lewat garis pipi, rambut ikut condong
        o[19:21,39]=h[20,34]; o[21,39]=h[21,30]; r=o[KY0:14].copy(); o[KY0:14]=0; o[KY0:14,1:]=r[:,:-1]
    return o
def dongak(h,leher):
    """kepala mendongak: rambut memendek, wajah naik, leher terlihat"""
    o=np.zeros_like(h); o[7:13]=h[[6,7,8,9,11,14]]; o[13:24]=h[15:26]; o[24:26,31:37]=leher; o[24:26,32:36]=(np.array(leher)*[1.18,1.18,1.18,1]).clip(0,255); return o
def tunduk(h):
    """kepala menunduk: puncak rambut turun ke depan, janggut masuk ke kerah"""
    o=np.zeros_like(h); o[6:15]=h[6:15]; o[15]=h[13]; o[16:26]=h[[15,16,17,18,19,20,21,22,23,24]]; a=o[15]; a[:28]=0; a[40:]=0; return o
def geser(im,dx,dy):
    o=np.zeros_like(im); H2,W2=im.shape[:2]; o[max(0,dy):H2+min(0,dy),max(0,dx):W2+min(0,dx)]=im[max(0,-dy):H2+min(0,-dy),max(0,-dx):W2+min(0,-dx)]; return o
def sapuan(L):
    """kepala yang bergerak terlalu cepat untuk mata: rata-rata beberapa letak, warnanya dibulatkan"""
    a=np.stack(L).astype(float); al=a[...,3:]/255; s=al.sum(0); c=np.where(s>0,(a[...,:3]*al).sum(0)/np.maximum(s,1e-6),0); p=np.clip(s/len(L)*1.7,0,1)
    return np.dstack([np.round(c/6)*6,np.round(p*255/24)*24]).clip(0,255).astype(np.uint8)
def tumpuk(L):
    o=np.zeros_like(L[0]).astype(float)
    for f in L:
        a=f[...,3:]/255; b=o[...,3:]/255; al=a+b*(1-a); o[...,:3]=np.where(al>0,(f[...,:3]*a+o[...,:3]*b*(1-a))/np.maximum(al,1e-6),0); o[...,3:]=al*255
    return np.round(o).astype(np.uint8)
_R=np.random.default_rng(14); _G=_R.random((64,64))
def derau(x,y):
    i,j=np.floor(x).astype(int),np.floor(y).astype(int); u,v=x-i,y-j; u=u*u*(3-2*u); v=v*v*(3-2*v); g=lambda a,b:_G[a%64,b%64]
    return (g(i,j)*(1-u)+g(i+1,j)*u)*(1-v)+(g(i,j+1)*(1-u)+g(i+1,j+1)*u)*v
def awan(x,y): return .5*derau(x,y)+.3*derau(x*2.1+9,y*2.1+4)+.2*derau(x*4.3+3,y*4.3+7)
def bahan(B):
    f=B[33]; h=ambil(f); badan=f.copy(); badan[h[...,3]>0]=0; leher=tuple(int(v) for v in f[21,38]); isi=(44,8,26,255)
    for y in range(20,KY1+1): a,b=rentang_(y); badan[y,a:b+1]=isi          # lubang kerah di belakang kepala
    jaga=ambil(B[18]); H_={'D':h,'R':toleh(h,1),'L':toleh(h,-1),'RR':toleh(h,3),'LL':toleh(h,-3),'A':dongak(h,leher),'B':tunduk(h),'AR':dongak(toleh(h,1),leher),'AL':dongak(toleh(h,-1),leher)}
    s=B[4].copy(); r,g,b=(s[...,i].astype(int) for i in range(3)); Y,X=np.mgrid[0:60,0:66]; luar=(X<=26)|(X>=41); s[~((r>g+18)&(r>b+6)&luar&(Y<=29)&(s[...,3]>0))]=0
    return dict(kepala=H_,jaga=jaga,badan=badan,jubah=s)
def jubah(s,q,buka,cahaya=0):
    """sayap jubah dari lembar, tiap kolomnya naik turun seperti kain yang ditiup; buka 0..1.3 = rentangannya. -> 60 x 110, sumbu di kolom 55"""
    o=np.zeros((60,110,4),np.uint8)
    if buka<.12: return o
    for X in range(110):
        u=X-55
        if abs(u)<6: continue
        d=(abs(u)-6)/buka+6; x=rnd(33.5+(d if u>0 else -d))
        if not 0<=x<66: continue
        w=min(1,(abs(u)-6)/22); f=1 if u>0 else 0; dy=rnd((3.4*w*math.sin(q*.36-abs(u)*.085+f*2.0)+1.0*w*math.sin(q*.71-abs(u)*.15+f)-3.0*w)*min(1,buka)); c=s[:,x]
        ys=np.arange(60)+dy; ok=(ys>=0)&(ys<60)&(c[:,3]>0); o[ys[ok],X]=c[ok]
    a=o[...,3]>0; p=np.pad(a,1); tepi=(p[:-2,1:-1]|p[2:,1:-1]|p[1:-1,:-2]|p[1:-1,2:])&~a; tepi[:,45:66]=False; o[tepi]=(42,8,24,255); return o
def arah(q):
    i=max(j for j,(t,_) in enumerate(KEPALA) if t<=q); return i,q-KEPALA[i][0]
def kepala(M,q):
    """-> (kepala, bayangan hijau di belakangnya)"""
    g=lambda k,ex=0,ey=0: geser(M['jaga'] if k=='D' and q>=SADAR else M['kepala'][k],LETAK_[k][0]+ex,LETAK_[k][1]+ey)
    i,u=arah(q); k=KEPALA[i][1]; lalu=KEPALA[i-1][1] if i else k; (ax,ay),(bx,by)=LETAK_[lalu],LETAK_[k]; sx=np.sign(bx-ax); sy=np.sign(by-ay)
    if i and u<2 and q<SADAR+2:
        if u==0: L=[g(lalu,int(sx)*j,int(sy)*j) for j in (0,1,2,3)]+[g(k,-int(sx)*j,-int(sy)*j) for j in (3,1)]
        else: L=[g(lalu,int(sx)*2,int(sy)*2)]+[g(k,int(sx)*j,int(sy)*j) for j in (-3,-2,-1,0,1,2)]
        H1=sapuan(L)
    else: jx=[0,1,0,-1][q%4] if 24<q<SADAR and u%5==3 else 0; H1=g(k,jx)
    B_=[]
    if q<SADAR+3:
        for j,(p,a) in enumerate(((i-1,.55),(i-2,.34))):
            if p>=0 and u<6: z=g(KEPALA[p][1],(-3-2*j)*int(sx or (1 if i%2 else -1)),-2*int(sy)*(j+1)); B_.append((z,a*(1-u/6)))
    return H1,B_
def gelang(un,ov,cx,cy,mir,q,p,arah_):
    """gelang mantra di pergelangan: tiga cincin miring yang berputar, separuh jauh di belakang lengan"""
    m_=math.radians(mir); c,s=math.cos(m_),math.sin(m_)
    k=.4+.6*min(1,p); a_=min(1,p)
    def titik(r,h,d): a=math.radians(d); x,y=r*k*math.cos(a),h*k*math.sin(a); return rnd(cx+x*c-y*s),rnd(cy+x*s+y*c)
    for d in range(0,360,5):          # cincin luar utuh, sorotnya berlari
        z=(d+arah_*q*21)%360; ov[titik(7.6,4.7,d)]=A(HP if z<40 else HT if z<150 else HJ,255*a_)
    for d in range(0,360,6):          # cincin dalam putus-putus, berlawanan arah
        if (d-arah_*q*15)%72<42: ov.setdefault(titik(4.9,2.8,d),A(HJ,240*a_))
    for j in range(6):          # rune di luar cincin
        d=j*60+arah_*q*9; ov[titik(9.4,6.1,d)]=A(HT if j%2 else HJ,235*a_)
    for j in range(5):          # percik yang terlempar dari gelangnya
        z=((q*1.3+j*7.3)%15)/15; a=j*2.4+int((q*1.3+j*7.3)/15)*1.7; un[(rnd(cx+math.cos(a)*(6+7*z)),rnd(cy+math.sin(a)*(4+6*z)-3*z))]=A(HJ if j%2 else HT,230*(1-z)*min(1,p))
def asap(q,p,kecil=1.0,depan=False):
    """asap hijau yang berpusar keluar dari mata di dada ke bahu dan kedua tangan; -> (letak x, letak y, tingkat 0..3)"""
    Y,X=np.mgrid[-34:27,-50:51]; r=np.hypot(X,Y*1.25); th=np.arctan2(Y,X)+.052*r-q*.05; w=awan(X*.07+3+q*.012,Y*.07+9+q*.05)
    n=awan(np.cos(th)*r*.095+20+w*2.2,np.sin(th)*r*.095+20+w*2.2-q*.03); e=lambda x,y,a,b:np.exp(-((X-x)/a)**2-((Y-y)/b)**2)
    m_=np.maximum.reduce([e(-19,-6,14,13),e(19,-6,14,13),e(-31,-9+4*math.sin(q*.13),13,11),e(31,-10+4*math.sin(q*.11+2),13,11),.95*e(0,-21,22,10),.9*e(0,4,25,9)]); v=(n-.27)*2.0*m_*p*kecil
    if depan: u=np.maximum((np.abs(X)-25+3*np.sin(Y*.5+q*.2))/13,np.minimum((Y-9)/8,(np.abs(X)-6)/8)).clip(0,1); v=v*u*u*(3-2*u)
    return X,Y,np.digitize(v,(.20,.31,.42))
def babak(M,K,dy0,tempat,latar):
    """N gambar trans. tempat=(OX,OY) sel lembar di kanvas besar; latar(o,q,dy) menggambar cincin emas dan jam sihirnya"""
    OX,OY=tempat; cx,cy=OX+MATA[0],OY+MATA[1]; sp=fx.Sparks(21,26,cx,cy,3.4,-90,170,[HT,HJ,HG],(12,26),-.03,8,.94,2); sp2=fx.Sparks(22,46,cx,cy-4,4.8,-90,180,[HP,HT,HJ],(10,20),.02,SADAR,.92,2); fr=[]
    for q in range(N):
        o=big(BW,BH); redup=1-ease((q-SADAR-2)/14); p=ease((q-3)/9)*redup; guncang=1 if q<SADAR and arah(q)[1]==0 and q>5 else 0; dy=dy0+1.5*math.sin(2*math.pi*q/40)*math.sin(math.pi*q/(N-1))**.5; un={}; ov={}; Y0=rnd(OY+dy)
        latar(o,q,dy)
        X,Y,t=asap(q,p)
        for z,(c,a) in enumerate(((HG,150),(HJ,165),(HK,205)),1): un.update({(cx+int(x),rnd(cy-6+dy)+int(y)):A(c,a) for x,y in zip(X[t==z],Y[t==z])})
        light(o,un); un={}
        buka=(1.22*ease((q-2)/9)+.08*math.sin(q*.23))*(1-ease((q-SADAR-5)/12)); paste(o,jubah(M['jubah'],q,buka),OX+33-55,Y0)
        H1,G_=kepala(M,q)
        for (x,y,mir),s in zip(GELANG,(1,-1)): gelang(un,ov,OX+x,OY+y+dy,mir,q,p*1.05,s) if p>.03 else None
        light(o,un)
        for z,a in G_:
            w=z.astype(float); l=w[...,:3].mean(-1,keepdims=True)/255; w[...,:3]=np.array(HJ)*(.45+.8*l); w[...,3]*=a; paste(o,np.clip(np.round(w/8)*8,0,255).astype(np.uint8),OX,Y0)
        b=M['badan']
        if SADAR<=q<SADAR+9: b=b.copy(); L_=b[18:31,:25].copy(); R_=b[18:31,43:].copy(); b[17:30,:24]=np.where(L_[:,1:,3:]>0,L_[:,1:],b[17:30,:24]); b[17:30,44:]=np.where(R_[:,:-1,3:]>0,R_[:,:-1],b[17:30,44:])          # tangannya ikut tersentak
        if q==N-1 or q==0: H1=M['kepala']['D']
        elif q>=SADAR+12: H1=M['kepala']['D']
        paste(o,tumpuk([b,H1]),OX,Y0+guncang)
        # mata di dada: bola cahaya, sinar mendatar, dan denyut
        if p>.03:
            d=.5+.5*math.sin(q*.55); r=2.2+.8*d; fx.disc(ov,cx,cy+dy,(r+2.4)*p,A(HJ,110*p)); fx.disc(ov,cx,cy+dy,(r+.8)*p,A(HJ,235*p)); fx.disc(ov,cx,cy+dy,r*p,A(HT,255*p)); fx.disc(ov,cx,cy+dy,1.2,A(HP,255*p)); l=rnd((6+3*d)*p)
            for j in range(-l,l+1): ov.setdefault((cx+j,rnd(cy+dy)),A(HT if abs(j)<l*.5 else HJ,235*(1-abs(j)/(l+1)))); ov[(cx+j,rnd(cy+dy))]=A(HP if abs(j)<l*.35 else HT if abs(j)<l*.65 else HJ,250*(1-.8*abs(j)/(l+1)))
            for j in range(3): z=(q*.045+j/3)%1; fx.ring(ov,cx,cy+dy,7+24*z,4+13*z,A(HJ,165*(1-z)*p),gap=lambda d_,j=j,q=q:(d_*2+q*13+j*80)%180<88)
        X,Y,t=asap(q+40,p,.95,True)          # gumpalan asap yang lewat di depan ujung jubah dan lutut; wajah, telapak, dan bahu tetap terbuka
        for x,y,z in zip(X[t>0],Y[t>0],t[t>0]): ov.setdefault((cx+int(x),rnd(cy-6+dy)+int(y)),A((HG,HJ,HK)[z-1],225))
        if q<9: kilat(ov,cx,rnd(cy+dy),[2,4,7,10,8,6,4,3,2][q],HT)
        if SADAR<=q<SADAR+16:
            z=q-SADAR; r=6+36*(1-(1-z/16)**2); fx.ring(ov,cx,cy-5+dy,r,r*.94,A(HT,240*(1-z/16)),w=2 if z<5 else 1); fx.ring(ov,cx,cy-5+dy,r*.66,r*.62,A(HJ,190*(1-z/16)),gap=lambda d_:(d_+z*13)%50<18)
            if z<6: kilat(ov,cx,rnd(cy+dy),[8,12,10,7,4,2][z],HT)
        for s in (sp,sp2):
            for z,c in s.at(q).items():
                if q<N-2 and not(abs(z[0]-cx)<9 and OY+6<z[1]<OY+28): ov.setdefault(z,c)
        light(o,ov)
        if any(a<=q<b_ for a,b_ in ABU): l=(o[...,:3]@np.array([.30,.59,.11])); l=np.clip((l-20)*1.12+14,0,255); o[...,:3]=np.minimum(np.round(l/4)*4,252)[...,None]
        fr.append(o)
    return fr
def cetak():
    """lembar bernomor, lembar transparan ukuran asli beserta letak potongannya, dan GIF 30 gambar per detik"""
    import json,adegan_strange as ad; from PIL import Image,ImageDraw
    P=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','preview',''); fr=ad.adegan(Aksi('strange')).seq['adegan']['frames'][ad.SISIP:ad.SISIP+N]; a=np.stack(fr)[...,3].max(0); ys,xs=np.where(a>0); x0,x1,y0,y1=xs.min()-3,xs.max()+4,ys.min()-3,ys.max()+4; w,h=int(x1-x0),int(y1-y0); im=[Image.fromarray(f[y0:y1,x0:x1]) for f in fr]
    k,kol,tepi,judul=3,12,6,16; W,H_=w*k+tepi,h*k+judul+tepi; L=Image.new('RGB',(kol*W+tepi,-(-N//kol)*H_+tepi),(16,14,24)); d=ImageDraw.Draw(L); T=Image.new('RGBA',(kol*w,-(-N//kol)*h)); gif=[]
    for i,q in enumerate(im):
        X,Y=i%kol,i//kol; T.paste(q,(X*w,Y*h)); x,y=tepi+X*W,tepi+Y*H_; b=q.resize((w*k,h*k),0); d.rectangle((x,y+judul,x+w*k-1,y+judul+h*k-1),fill=(27,22,38)); L.paste(b,(x,y+judul),b); d.text((x+2,y+2),'%03d'%(i+1),fill=(196,255,190)); g=Image.new('RGB',(w*4,h*4),(27,22,38)); c=q.resize((w*4,h*4),0); g.paste(c,(0,0),c); gif.append(g.quantize(255,dither=0))
    L.quantize(255,dither=0).save(P+'strange_trans_sheet.png',optimize=True); T.save(P+'strange_trans_sheet_1x.png',optimize=True)
    json.dump(dict(gambar=N,per_detik=30,lebar=w,tinggi=h,kolom=kol,pijak=[int(BX-x0),int(BY-y0)],kepala=[dict(mulai=t+1,arah=n) for t,n in KEPALA],hitam_putih=[[a+1,b] for a,b in ABU],tersentak_sadar=SADAR+1,frames=[dict(x=i%kol*w,y=i//kol*h,w=w,h=h) for i in range(N)]),open(P+'strange_trans_sheet.json','w'),separators=(',',':'))
    gif[0].save(P+'strange_trans.gif',save_all=True,append_images=gif[1:],duration=[30,30,40]*(N//3),loop=0); print(L.size,T.size,(w,h),[os.path.getsize(P+'strange_trans'+e)//1024 for e in ('.gif','_sheet.png','_sheet_1x.png','_sheet.json')])
if __name__=='__main__': cetak()
