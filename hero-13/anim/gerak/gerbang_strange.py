"""Doctor Strange membuka GERBANG: satu tangan menahan, tangan lainnya memutar; percik kecil menjadi busur api yang berputar makin besar
sampai menjadi gerbang ke perpustakaannya. Tangannya turun, kursinya dipanggil meluncur masuk, lalu gerbangnya menutup."""
from aksi import *
import strange as m
AP=((204,66,30),(200,72,26),(226,104,30),(250,160,46),(255,214,92),(255,246,196))      # api dari tepi ke inti
T=188; GX,GY,GR=116.0,38.0,31.0                                                       # panjang, pusat, dan jari-jari gerbang (koordinat rig; lantai y = 73)
T0,PENUH,PANGGIL,MASUK,TUTUP,HABIS=13,62,98,106,152,165                               # busur pertama, gerbang utuh, tangan memanggil, kursi melintas, menutup
R_=alur([(T0,2.5,None),(18,5.5,ease),(27,10.5,ease),(38,14.5,ease),(46,20,ease),(56,28,ease),(PENUH+4,GR,cepat),(TUTUP,GR,None),(TUTUP+3,GR+1.6,ease),(HABIS,1.0,berat)])
_FI=[180.0]
for _t in range(1,T): _FI.append(_FI[-1]-(34 if _t<T0+12 else 24 if _t<T0+34 else 19 if _t<TUTUP else 30))      # sudut kepala busur: kiri, bawah, kanan, atas
FI=lambda t:_FI[max(0,min(T-1,int(t)))]
EKOR=alur([(T0,40,None),(20,150,ease),(34,215,ease),(46,300,ease),(56,362,ease)])    # panjang busur di belakang kepalanya (derajat)
ISI=alur([(48,0,None),(66,1,ease)])
# ------------------------------------------------------------------ api
_Q=np.random.default_rng(7).random((96,48))
def _nois(a,b,n=24):
    """derau yang menyambung di sepanjang lingkaran: a dalam sel 0..n, b dalam piksel"""
    i=np.floor(a).astype(int); j=np.floor(b).astype(int); u=a-i; v=b-j; u=u*u*(3-2*u); v=v*v*(3-2*v); g=lambda p,q:_Q[(p%n),(q%48)]
    return (g(i,j)*(1-u)+g(i+1,j)*u)*(1-v)+(g(i,j+1)*(1-u)+g(i+1,j+1)*u)*v
YY,XX=np.mgrid[-46:36,-48:49]
def api(t):
    """-> (kuat 0..1, jarak ke pusat): lidah api yang terseret searah putaran dan menebal keluar"""
    r=R_(t); X=XX-(GX-int(GX)); Y=YY-(GY-int(GY)); p=np.hypot(X,Y); th=np.degrees(np.arctan2(Y,X)); d=(th-FI(t))%360          # d = seberapa lama kepala busur sudah lewat
    e=EKOR(t); ada=np.clip((e-d)/max(30,e*.35),0,1)**.8 if e<360 else np.ones_like(p); ada=np.where(d>352,np.maximum(ada,(d-352)/8*.8),ada) if e<360 else ada
    ujung=np.where(e<360,np.clip(d/16,.25,1)**.7,1.0); lebar=(1.2+r*.040)*(1+.85*np.clip(1-d/200,0,1))*ujung; luar=np.maximum(0,p-r); put=FI(t)*.72
    s=_nois((th-put)/15,p*.95-d*.012)*.62+_nois((th-put)/7.5+5,p*1.7+9,48)*.38                   # serat di intinya: panjang searah putaran
    c=min(.95,14/max(r,4)); h=_nois((th-put*1.15)/3.75-luar*c,p*.20-t*.35,96)*.7+_nois((th-put)/7.5-luar*c*.5,p*.34+7-t*.5,48)*.5; h=np.clip((h-.34)*2.3,0,1.35)      # serabut di luarnya: terlempar keluar dan tertinggal di belakang putaran
    inti=np.exp(-((p-r-lebar*.35)/lebar)**2); kobar=np.exp(-luar/(1.4+r*.215))*(p>=r-1)*(.10+1.15*h); panas=.74+.42*np.exp(-d/70)+.16*np.cos(np.radians(d*2+40))
    v=(inti*(.60+.62*s)+kobar*.80)*panas*ada; v*=np.clip((44+7*h-p)/7,0,1); return v*(1-ease((t-TUTUP-9)/4)),p
class Percik:
    """percik yang terlempar dari kepala busur dan dari bibir gerbang: melesat searah putaran, melengkung keluar, lalu padam jadi bara"""
    def __init__(s):
        R=fx.random.Random(11); s.p=[]
        for t in range(T0-1,HABIS+1):
            r=R_(t); n=int(7+r*.75) if t<PENUH else int(17+4*math.sin(t*.7)) if t<TUTUP else 26
            for j in range(n):
                d=R.random()**2.2*(70 if t<PENUH else 360) if t<TUTUP else R.random()*360; a=math.radians(FI(t)+d); k=(1.0+r*.060)*(.5+.85*R.random()); lu=.15+.65*R.random()
                vx,vy=(math.sin(a)*k+math.cos(a)*k*lu),(-math.cos(a)*k+math.sin(a)*k*lu)                # searah putaran + keluar
                if t>=TUTUP: vx,vy=-math.cos(a)*k*.5+math.sin(a)*k*1.2,-math.sin(a)*k*.5-math.cos(a)*k*1.2
                s.p.append((t+R.random(),GX+math.cos(a)*(r+R.random()*2),GY+math.sin(a)*(r+R.random()*2),vx,vy,R.uniform(5,11+r*.22),R.random()))
        for t in range(3,T0+3):          # percik pertama yang gagal menyala
            for j in range(2): a=R.random()*6.28; s.p.append((t+R.random(),GX-1+R.random()*3,GY+R.random()*3,math.cos(a)*.7,math.sin(a)*.7-.3,R.uniform(3,7),.8))
        for j in range(46): a=R.random()*6.28; k=1.0+2.6*R.random(); s.p.append((HABIS-1+R.random(),GX,GY,math.cos(a)*k,math.sin(a)*k-.4,R.uniform(8,18),R.random()))
    def at(s,t):
        o={}
        for t0,x,y,vx,vy,L,z in s.p:
            q=t-t0
            if q<0 or q>L: continue
            u=q/L; k=(1-.90**q)/.10; w=.90**q; X=x+vx*k; Y=y+vy*k+.035*q*q
            if Y>72: Y=72-(Y-72)*.25
            c=AP[5 if u<.16 else 4 if u<.36 else 3 if u<.58 else 2 if u<.8 else 1]; n=max(1,int(math.hypot(vx,vy)*w*1.7))
            for j in range(n):
                P_=(rnd(X-vx*w*j/n*1.9),rnd(Y-vy*w*j/n*1.9))
                if P_ not in o or j==0: o[P_]=A(c if j<n*.5 else AP[max(1,AP.index(c)-1)],255 if u<.7 else 255*(1-(u-.7)/.3))
        return o
# ------------------------------------------------------------------ perpustakaan di balik gerbang
def perpus():
    W,H=72,68; o=np.zeros((H,W,3),int); R=fx.random.Random(5)
    def kotak(x0,y0,x1,y1,c): o[max(0,y0):y1+1,max(0,x0):x1+1]=c
    kotak(0,0,71,44,(56,52,84)); kotak(0,0,71,9,(38,34,60))
    for x in range(0,72,9): kotak(x,0,x+1,9,(70,58,86))
    kotak(0,10,71,11,(96,80,108)); kotak(0,12,71,12,(34,30,52))
    for x0,x1 in ((1,12),(15,26),(45,56),(59,70)):          # rak buku dengan lampu lengkung di atasnya
        cx=(x0+x1)/2
        for x in range(x0,x1+1):
            h=rnd(4.4*math.sqrt(max(0,1-((x-cx)/6.2)**2))); kotak(x,19-h,x,19,(150,156,226) if h>1 else (110,112,176)); o[19-h,x]=(222,228,255)
        kotak(x0,20,x1,43,(40,30,46))
        for k,y in enumerate(range(21,43,5)):
            for x in range(x0+1,x1): c=R.choice(((126,86,80),(98,70,104),(158,126,104),(84,92,140),(116,64,72),(180,160,142),(70,60,92))); h=R.choice((0,0,1)); kotak(x,y+h,x,y+3,tuple(int(v*(1.18-.07*k)) for v in c))
            kotak(x0,y+4,x1,y+4,(92,68,72))
    kotak(30,12,41,44,(70,60,92))                              # pintu tinggi di tengah
    for x in range(29,43): h=rnd(6.6*math.sqrt(max(0,1-((x-35.5)/7.2)**2))); kotak(x,15-h,x,15,(120,118,190)); o[max(0,15-h),x]=(206,210,255)
    kotak(31,17,40,43,(206,166,128)); kotak(33,18,38,42,(246,214,168)); kotak(35,17,36,43,(150,108,92)); kotak(31,29,40,29,(150,108,92)); kotak(30,16,41,16,(44,34,54))
    for x,y in ((32,5),(35,7),(38,5),(34,4),(37,4)): kotak(x,y,x,y+1,(255,226,150))       # lampu gantung
    kotak(35,0,35,4,(120,96,96))
    for y in range(45,68):                                       # lantai kayu mengilap
        for x in range(72):
            g=1-(y-45)/40; c=np.array((104,84,108))*g+(np.array((70,54,40))*max(0,1-abs(x-35.5)/(5+(y-45)*.5))); c=c*(.86 if (y-45)%4==3 else 1)*(.93 if (x+((y-45)//4)*7)%14==0 else 1); o[y,x]=c
    for x0,x1 in ((1,12),(15,26),(45,56),(59,70)): kotak(x0,45,x1,46,(60,44,64))
    for x in range(-4,5):                                        # bola dunia
        for y in range(-4,5):
            if x*x+y*y<=18: o[41+y,18+x]=(240,196,156) if x*x+y*y<4 and x+y<1 else (206,146,116) if x+y<2 else (142,92,88)
    o[41,14:23:2]=(232,186,140); kotak(17,47,19,50,(84,56,58)); kotak(15,51,21,51,(84,56,58)); kotak(50,44,63,45,(120,84,78)); kotak(52,46,52,51,(74,52,60)); kotak(61,46,61,51,(74,52,60))
    return np.clip(np.round(o/6)*6,0,255).astype(np.uint8)
PUS=perpus()
# ------------------------------------------------------------------ kursi
def kursi():
    """kursi hitam beroda dilihat serong dari belakang, 24 x 36"""
    o={}; G0,G1,G2,G3=(12,10,20),(42,42,60),(86,90,116),(226,176,84)
    def baris(y,x0,x1): 
        for x in range(x0,x1+1): o[(x,y)]=G1
    for y,(a,b) in enumerate(((8,14),(7,15),(7,15),(7,15),(7,15),(6,16),(5,17),(4,17),(4,17),(4,17),(5,17),(5,17),(5,16),(5,16),(5,16),(5,16),(5,16),(6,16),(6,16),(6,17))): baris(y,a,b)
    for y,(a,b) in zip(range(20,25),((5,20),(4,21),(4,21),(5,21),(6,19))): baris(y,a,b)
    for y in range(25,30): baris(y,11,13)
    for x in range(3,22): o[(x,30+abs(x-12)//5)]=G1; o[(x,31+abs(x-12)//5)]=G1
    for x in (3,8,16,21):
        for a in (0,1):
            for b in (0,1): o[(x+a-(x>12),33+b-(x in(8,16))*0)]=G1
    for y in range(15,18): o[(1,y)]=G1; o[(2,y)]=G1
    baris(14,0,5); baris(13,0,4); 
    for y in range(17,21): o[(2,y)]=G1; o[(3,y)]=G1
    q=dict(o)
    for (x,y) in o:
        if (x+1,y) not in o or (x,y-1) not in o: q[(x,y)]=G2
    for x in range(8,15): q[(x,4)]=G0
    for y in range(6,19): q[(8,y)]=G0; q[(14,y)]=G0
    q[(10,8)]=q[(11,8)]=q[(12,8)]=G3; q[(11,9)]=q[(11,10)]=G3
    for (x,y) in o:
        for a,b in ((1,0),(-1,0),(0,1),(0,-1)): q.setdefault((x+a,y+b),G0)
    im=np.zeros((37,26,4),np.uint8)
    for (x,y),c in q.items():
        if 0<=y+1<37 and 0<=x+1<26: im[y+1,x+1]=(*c,255)
    return im
KUR=kursi()
def kecil(im,k):
    H,W=im.shape[:2]; h,w=max(1,rnd(H*k)),max(1,rnd(W*k)); y=((np.arange(h)+.5)/k).astype(int).clip(0,H-1); x=((np.arange(w)+.5)/k).astype(int).clip(0,W-1); return im[y][:,x]
KX=alur([(MASUK,20,None),(MASUK+14,90,lin),(MASUK+22,110,ease),(144,121,cepat)]); KB=alur([(MASUK,72,None),(MASUK+15,72,None),(MASUK+22,63,ease),(144,59,cepat)]); KS=alur([(MASUK,1.0,None),(MASUK+14,1.0,None),(MASUK+22,.72,ease),(144,.50,cepat)])
def taruh_kursi(o,t,dx=0,a=1.0):
    im=kecil(KUR,KS(t)); 
    if a<1: im=im.copy(); im[...,3]=(im[...,3]*a).astype(np.uint8)
    paste(o,im,BX+rnd(KX(t)-im.shape[1]/2)+dx,BY+rnd(KB(t))-im.shape[0]+1)
# ------------------------------------------------------------------ lengan
def siku(sh,x,y,l1=5.4,l2=5.0,arah=1):
    """dua sudut lengan supaya pergelangan sampai di (x,y)"""
    dx,dy=x-sh[0],y-sh[1]; d=max(1.2,min(l1+l2-.15,math.hypot(dx,dy))); a=math.atan2(dx,dy); c=max(-1,min(1,(l1*l1+d*d-l2*l2)/(2*l1*d))); b=math.acos(c)*arah; s=a-b; ex,ey=sh[0]+math.sin(s)*l1,sh[1]+math.cos(s)*l1
    wx,wy=sh[0]+math.sin(a)*d,sh[1]+math.cos(a)*d; return math.degrees(s),math.degrees(math.atan2(wx-ex,wy-ey))
def kibar(K,P,t,TH,ay=1.0,pj=1.0,x=0.0):
    """tali jubah yang berkibar: TH(t) = arah kain (0 menjuntai, 90 mendatar ke belakang); ujungnya menyusul pangkalnya dan gelombang berjalan ke ujung"""
    o=[]
    for i,sp in enumerate(K.SP):
        ax,y=K.anc(i,P); X=ax+x; z=[(X,y)]; mendatar=min(1,max(0,TH(t)/80)); g=sp['L']/8*(1+(pj-1)*mendatar+.20*mendatar*i/9)
        for k in range(1,9):
            q=k/8; a=TH(t-1.0*k); m_=min(1,max(0,a/80)); a+=(4.5-i)*(3.6*m_+.9)*(.55+.45*q)+ay*(6+13*m_)*math.sin(t*.46-k*.78-i*.10)*q**.8; a=math.radians(a); X-=math.sin(a)*g; y+=math.cos(a)*g; z.append((X,min(72,y)))
        o.append(z)
    return o
def tgn(P,n):
    b=rnd(P['b']); sh=(48.6-.6*P['tw'],44.6+b) if n else (60.6+.5*P['tw'],44.6+b); _,w=m.armN.joints(sh,*P['aN' if n else 'aF']); a=math.radians(P['aN' if n else 'aF'][1]); return w[0]+math.sin(a)*3,w[1]+math.cos(a)*3
def gerbang(S):
    st=S.st; K_=S.K; w=pose(st,lN=(-6.4,71,'flat'),lF=(5.8,71,'flat'),turn=1); TAHAN=(56,102)
    K=[(0,st,None),(7,pose(w,b=2.0,bh=2.4,aN=(30,70),aF=(40,80),skx=-.5),ease),(12,pose(w,b=1.2,bh=1.2,aN=TAHAN,aF=(70,110),skx=.4),ease),(30,pose(w,b=1.6,bh=1.4,aN=TAHAN,aF=(70,110),skx=1.0),ease),(56,pose(w,b=2.2,bh=2.0,aN=(60,100),aF=(76,112),skx=1.6),ease),
       (PENUH+4,pose(w,b=1.0,bh=.6,aN=(66,98),aF=(96,112),skx=-1.6,lN=(-8.4,71,'flat')),cepat),(78,pose(w,b=1.2,bh=1.0,aN=(62,94),aF=(90,104),skx=-.8,lN=(-8.4,71,'flat')),ease),(90,pose(w,b=1.0,bh=1.0,aN=(6,26),aF=(20,34),skx=-.3,lN=(-8.0,71,'flat')),ease),
       (PANGGIL,pose(w,b=1.8,bh=2.0,aN=(-34,-16),aF=(16,60),skx=.5,lN=(-8.0,71,'flat')),ease),(MASUK+4,pose(w,b=2.6,bh=2.8,aN=(-62,-40),aF=(24,78),skx=1.0,lN=(-8.0,71,'flat')),ease),(MASUK+12,pose(w,b=1.0,bh=.8,aN=(58,92),aF=(84,98),skx=-1.8,lN=(-8.6,71,'flat')),cepat),(MASUK+22,pose(w,b=1.2,bh=1.0,aN=(48,80),aF=(82,100),skx=-.9,lN=(-8.6,71,'flat')),ease),
       (TUTUP-8,pose(w,b=1.0,bh=1.0,aN=(8,24),aF=(80,108),skx=-.3,lN=(-8.0,71,'flat')),ease),(TUTUP,pose(w,b=1.6,bh=1.8,aN=(2,18),aF=(92,140),skx=.3,lN=(-7.4,71,'flat')),ease),(TUTUP+8,pose(w,b=2.0,bh=2.2,aN=(-4,10),aF=(60,30),skx=.8,lN=(-7.0,71,'flat')),cepat),(TUTUP+16,pose(w,b=1.0,bh=1.0,aN=(-10,2),aF=(22,24),skx=.2),ease),
       (T-13,pose(st,b=.7,bh=.7,turn=1,skx=-.1),ease),(T-8,pose(st,b=.4,bh=.4,turn=0),ease),(T-1,st,ease)]
    def Pt(t):
        P=dict(track(K,t)); q=min(1,max(0,(t-10)/5))*(1-ease((t-PENUH+2)/9))
        if q>0:          # tangan kanan memutar seirama kepala busurnya, badan ikut terayun
            a=math.radians(FI(t)); r=2.0+1.6*ease((t-14)/30); P['tw']=P['tw']+.5*math.sin(a)*q; P['b']=P['b']+.5*math.sin(a+.8)*q; P['bh']=P['bh']+.7*math.sin(a+.3)*q
            sh=(60.6+.5*P['tw'],44.6+rnd(P['b'])); s=siku(sh,sh[0]+6.6+r*math.cos(a),sh[1]-3.2+r*math.sin(a)); P['aF']=tuple(x+(y-x)*q for x,y in zip(P['aF'],s))
        return P
    TH=alur([(4,0,None),(T0,4,ease),(30,16,ease),(PENUH-4,24,ease),(PENUH+3,84,cepat),(PENUH+12,66,ease),(92,34,ease),(PANGGIL+4,24,ease),(MASUK+8,40,ease),(MASUK+15,88,cepat),(MASUK+24,64,ease),(TUTUP-8,30,ease),(TUTUP+4,12,ease),(HABIS+2,34,cepat),(T-10,-3,ease),(T-3,0,ease)])
    AY=alur([(4,0,None),(24,1,ease),(TUTUP,1,None),(T-12,.2,ease)]); d0=K_.diam(0)
    def kn(t): u=min(1,ease((t-2)/10),1-ease((t-(T-15))/13)); return mixstr(d0,kibar(K_,Pt(t),t,TH,AY(t),1.22),u)
    pk=Percik(); fr=[]
    for t in range(T):
        P=tanah(m,Pt(t)); o=big(BW,BH); un={}; ov={}; cx,cy=BX+int(GX),BY+int(GY)
        if T0<=t<HABIS+1:
            v,p=api(t); r=R_(t); lantai=(YY+int(GY))<=72; k=ISI(t)*(1-ease((t-TUTUP-6)/5))
            if k>0:                                         # isi gerbang: perpustakaan, terang sedikit demi sedikit; bibirnya tersorot api
                D=(p<r+1)&lantai; dx=rnd(1.6*math.sin((t-60)/34)); jy=(YY+34).clip(0,67); jx=(XX+36+dx).clip(0,71); c=PUS[jy,jx].astype(float); c=c*(.25+.75*k); tepi=np.clip(1-(r-p)/5,0,1)[...,None]; c=c*(1-.55*tepi)+np.array((232,120,44))*.55*tepi
                z=np.zeros((*p.shape,4),np.uint8); z[D]=np.dstack([np.round(c/6)*6,np.full(p.shape,np.round(255*min(1,k*1.3)))]).clip(0,255).astype(np.uint8)[D]; paste(o,z,cx-48,cy-46)
                if t>=MASUK+21: 
                    q=big(BW,BH); taruh_kursi(q,t); yy,xx=np.mgrid[0:BH,0:BW]; q[np.hypot(xx-BX-GX,yy-BY-GY)>r+1]=0; paste(o,q,0,0)
            z=np.zeros((*p.shape,4),np.uint8); lv=np.digitize(v,(.20,.31,.45,.62,.84,1.08))
            for j,a in zip(range(1,7),(96,205,255,255,255,255)): z[(lv==j)&lantai]=(*AP[j-1],a)
            paste(o,z,cx-48,cy-46)
            g=min(1,r/GR)*(1-ease((t-TUTUP-6)/6))             # cahaya di lantai
            for x in range(-40,41):
                if g>.6 and abs(x)<38*g: a=(1-(x/(39*g))**2)*g; un[(int(GX)+x,73)]=A(AP[3] if (x+t)%5 else AP[4],210*a); 
                if g>.6 and abs(x)<28*g and (x+t)%2: un[(int(GX)+x,74)]=A(AP[2],120*g)
        for z,c in pk.at(t).items(): un.setdefault(z,c)
        light(o,un,BX,BY)
        if MASUK<=t<MASUK+21:
            for j in (2,1):
                if t-j*1.0>=MASUK and t<MASUK+15: taruh_kursi(o,t-j,0,.10*(3-j))
            taruh_kursi(o,t,0,min(1,(t-MASUK+1)/4))
            lj={}; garis_laju(lj,KX(t)-13,44,70,13,(196,206,224),t,5,3,-1) if t>MASUK+1 else None; light(o,lj,BX,BY)
        b=S.G(P,0,kn(t)); LETAK[id(o)]=(0,0); paste(o,b,BX,BY)
        x,y=tgn(P,True); q=ease((t-6)/5)*(1-ease((t-82)/6))      # cincin dua jari di tangan yang menahan: menyala selama mantranya berjalan
        if q>.05:
            for j,c in zip(range(-2,3),(AP[3],AP[4],AP[5],AP[4],AP[3])): ov[(rnd(x)+j,rnd(y)-1)]=A(c,255*q)
            if t%9<2: kilat(ov,rnd(x)+1,rnd(y)-1,2,AP[4])
        if 10<=t<PENUH+2:                                         # bara kecil di ujung jari yang memutar
            x,y=tgn(P,False); ov[(rnd(x)+1,rnd(y))]=A(AP[5]); ov[(rnd(x)+2,rnd(y))]=A(AP[4]); a=math.radians(FI(t)+40); ov.setdefault((rnd(x+1+2.4*math.cos(a)),rnd(y+2.4*math.sin(a))),A(AP[3],220)); a+=.8; ov.setdefault((rnd(x+1+2.8*math.cos(a)),rnd(y+2.8*math.sin(a))),A(AP[2],180))
        if HABIS-1<=t<HABIS+4: kilat(ov,rnd(GX),rnd(GY),[9,12,8,5,2][t-HABIS+1],AP[4])
        light(o,ov,BX,BY); fr.append(o)
    S.add('gerbang',fr,saat=dict(terbuka=PENUH,menutup=HABIS)); return S
if __name__=='__main__':
    S=Aksi('strange'); gerbang(S); np.savez_compressed(sys.argv[1],f=np.stack(S.seq['gerbang']['frames'])) if len(sys.argv)>1 else None
