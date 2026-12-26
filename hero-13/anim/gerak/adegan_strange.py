"""Doctor Strange MELIHAT MASA DEPAN. Badannya 80 pose dari lembar pemilik repo (urutannya tetap); cincin emas lembar itu dipisah supaya
bisa berputar halus, lalu ditambah babak trans (trans_strange.py), bayangan dirinya sendiri dan kartu kemungkinan harga yang gugur satu per satu sampai tersisa satu."""
from aksi import *
import strange as m
import trans_strange as tr
from PIL import Image
import os
LW,LH=66,60; CXF,CYF=34,28                    # sel lembar dan pusat cincinnya
OX,OY=BX+rnd(m.CX)-34,BY+74-60                # sel lembar di kanvas besar (titik pijak lembar = 34,60)
CX_,CY_=OX+CXF,OY+CYF                         # pusat cincin di kanvas besar
LEMBARAN=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','doctor-strange','out','aksi','doctor_strange_scene_sheet_1x.png')
HJ=(98,226,128); HT=(196,255,190); HG=(40,132,92); EM=(252,205,72); ET=(255,240,176); EG=(214,146,44); MR=(255,74,88); KB=(18,22,44); KG=(134,206,255)
def muat():
    im=np.asarray(Image.open(LEMBARAN).convert('RGBA')); return [im[(i//6)*LH:(i//6)*LH+LH,(i%6)*LW:(i%6)*LW+LW].copy() for i in range(80)]
def pisah(F):
    """lembar -> (badan per pose, cincin emas, bagian cincin yang selalu tertutup badan). Cincinnya diam di semua pose"""
    a=np.stack(F).astype(float); R,G,B,L=(a[...,i] for i in range(4)); emas=((L>0)&(L<250)&(R>150)&(G>110)&(R>B+30)&~((G>R+8)&(G>B+4)))|((R>G+18)&(G>B+36)&(R>205)&(G>150)&(B<130))
    cin=np.zeros((LH,LW,4)); tutup=(L>=250).mean(0)>.96
    for y in range(LH):
        for x in range(LW):
            k=emas[:,y,x]
            if k.sum()>=6: cin[y,x]=np.median(a[k,y,x],axis=0); tutup[y,x]=False
    dekat=np.abs(a-cin).max(-1)<34; badan=[]
    for i,f in enumerate(F):
        o=f.copy(); hijau=(G[i]>R[i]+12)&(G[i]>B[i]+4); buang=(emas[i]&((cin[...,3]>0)&(dekat[i]|(L[i]<250))))|((L[i]<235)&~hijau); o[buang]=0
        for _ in range(2):        # sisa pixel emas yang menempel di tepi badan
            isi=o[...,3]>0; p=np.pad(isi,1); n=sum(p[1+dy:LH+1+dy,1+dx:LW+1+dx].astype(int) for dx in(-1,0,1) for dy in(-1,0,1) if dx or dy); r,g,b=(o[...,c].astype(int) for c in range(3))
            o[isi&((n<=1)|((r>g+18)&(g>b+44)&(n<8)&(r>118)&~(np.abs(r-g)>70)))]=0
        badan.append(o)
    return badan,cin,tutup
def kutub(cin,tutup):
    """cincin dalam koordinat kutub (jari-jari x sudut); bagian yang tertutup badan diteruskan dari pixel di luarnya"""
    NA=720; NR=60; P=np.zeros((NR,NA,4)); cx,cy=CXF-.5,CYF+.2
    for j in range(NA):
        th=2*math.pi*j/NA; akhir=None
        for i in range(NR-1,-1,-1):
            r=i*.5; x,y=rnd(cx+r*math.cos(th)),rnd(cy+r*math.sin(th))
            if 0<=x<LW and 0<=y<LH and not tutup[y,x]: akhir=cin[y,x]; P[i,j]=akhir
            elif akhir is not None: P[i,j]=akhir*np.array([1,1,1,.94]); akhir=P[i,j]
    return P,cx,cy
def cincin(K,cin,deg,k=1.0):
    """cincin dengan jari-jari berputar deg derajat; lingkar luarnya persis dari lembar. Warnanya dibulatkan ke tingkat emas"""
    P,cx,cy=K; Y,X=np.mgrid[0:LH,0:LW]; u=X-cx; v=Y-cy; r=np.hypot(u,v); th=(np.arctan2(v,u)-math.radians(deg))%(2*math.pi)*P.shape[1]/(2*math.pi)
    i=np.clip(np.floor(r*2+.5).astype(int),0,P.shape[0]-1); j=np.floor(th+.5).astype(int)%P.shape[1]; o=np.where((r<22.4)[...,None],P[i,j],cin)
    o[...,3]=np.round(np.clip(o[...,3]*k,0,255)/8)*8; o[...,:3]=np.round(o[...,:3]/6)*6; return np.clip(o,0,255).astype(np.uint8)
def warnai(im,c,k,a):
    """bayangan diri: warna dicampur ke cahaya sihir, tembus pandang"""
    o=im.astype(float); l=o[...,:3].mean(-1,keepdims=True)/255; o[...,:3]=o[...,:3]*(1-k)+(np.array(c)*(.35+.9*l))*k; o[...,3]*=a; return np.clip(o,0,255).astype(np.uint8)
def grafik(seed,n,turun):
    """garis harga kecil: n titik 0..1 (0 = atas)"""
    R=fx.random.Random(seed); y=[(.15 if turun else .85)]
    for i in range(1,n): y.append(min(.98,max(.02,y[0]+(.72 if turun else -.72)*(i/(n-1))+R.uniform(-.17,.17))))
    return y
def kartu(o,x,y,w,h,seed,turun,tepi,garis,a=255,sisi=1.0,pecah=0):
    """kartu cahaya berisi grafik harga. sisi = cos putaran (menyempit); pecah>0 = belah dua dan jatuh"""
    ww=max(1,rnd(w*abs(sisi))); x0=rnd(x)-ww//2; y0=rnd(y)-h//2; g=grafik(seed,max(3,ww-2),turun)
    for i in range(ww):
        gy=[1+int(round(q*(h-3))) for q in g]; j0=gy[min(len(gy)-1,max(0,i-1))]; j1=gy[min(len(gy)-1,max(0,i-2))]
        for j in range(h):
            if ww>2 and i in(0,ww-1) and j in(0,h-1): continue
            ed=i in(0,ww-1) or j in(0,h-1); lo,hi=min(j0,j1),max(j0,j1); c,al=(tepi,a) if ed else (garis,a) if ww>4 and lo<=j<=hi else (KB,a*.72)
            dx=dy=0
            if pecah: s=1 if i+j*.6>(ww+h*.6)/2 else -1; dx=s*pecah*.55; dy=pecah*pecah*.10*(1.25 if s>0 else .9)
            o[(rnd(x0+i+dx),rnd(y0+j+dy))]=A(c,al)
    return o
def taruh(o,im,x,y): return paste(o,im,rnd(x),rnd(y))
N_=9; TG=[104,112,119,125,130,134,138,141]           # saat tiap kartu gugur; kartu 0 bertahan
TA,TB_,TC,TD,TE,TF_=30,66,124,156,206,236            # batas babak
def indeks(t):
    f=alur([(0,0,None),(TA,15,lin),(TB_,33,lin),(TC,57,lin),(TD,72,lin),(TD+16,79,lin),(TE,79,lin),(TF_-1,0,ease)]); return max(0,min(79,rnd(f(t))))
LEBUR=9; SISIP=TB_                                 # babak trans disisipkan sebelum gambar ini; gambar lama tidak berubah
def melayang(S):
    """gambar pertama pose melayang di aplikasi (layang.py), diletakkan di kanvas besar"""
    import layang; from kotlin import LAYANG
    q=type(S)('strange'); layang.strange_layang(q); f=q.seq['layang']['frames'][0]; hx,hy=LAYANG['doctor_strange']; o=big(BW,BH); paste(o,f,BX-hx,BY+hy-32); return o
def lebur(a,b,u):
    """perpindahan warna dari a ke b (alfa ikut dihitung), tanpa menggeser satu piksel pun"""
    if u<=0: return a.copy()
    A_,B_=a.astype(float),b.astype(float); al=A_[...,3:]*(1-u)+B_[...,3:]*u; c=np.where(al>0,(A_[...,:3]*A_[...,3:]*(1-u)+B_[...,:3]*B_[...,3:]*u)/np.maximum(al,1e-6),0); return np.dstack([np.round(c),np.round(al)]).astype(np.uint8)
def adegan(S):
    B,C,Tt=pisah(muat()); K=kutub(C,Tt); T=TF_; fr=[]
    putaran=alur([(0,0,None),(TA,34,berat),(TB_,150,lin),(TC,470,lin),(TD,650,lin),(TE,760,cepat),(T-1,0,ease)])
    apung=lambda t:1.4*math.sin(2*math.pi*t/47.0)*min(1,t/10,(T-1-t)/10)
    pud=lambda t,a,b,c,d:max(0,min(1,(t-a)/max(1,b-a),(d-t)/max(1,d-c)))
    geser=[23,42,57]; muncul=[72,80,88]
    pas=[(3,1),(-4,0),(9,2),(-9,1),(15,0),(-14,2)]                       # tiap bayangan memainkan pose dari waktu yang berbeda
    jari=(OX+22,OY+23); JX=jari[0]-7; dada=(CX_,OY+31)
    sp=fx.Sparks(6,30,JX,jari[1]-13,2.6,-90,180,[ET,EM,HT],(10,22),.05,TD+20,.93,2); sp2=fx.Sparks(7,44,CX_,CY_,4.2,0,180,[HT,HJ,EM],(10,24),.0,TC+15,.92,2)
    def kp(i,t):
        """posisi kartu ke-i pada orbit miring; -> (x,y,kedalaman)"""
        th=2*math.pi*i/N_+.9+.028*(t-66)+.00052*max(0,t-66)**2; k=ease((t-66-i*1.3)/14); return CX_+math.cos(th)*76*k,CY_-3+math.sin(th)*19*k-4*(1-k),math.sin(th)
    def jam(un,t,dy,a,put,w0=0,jarum=0,laju=0):
        """jam sihir hijau: 12 garis dan dua jarum"""
        if a>0:
            r=33+7*ease((t-TA)/40)-9*ease((t-TE)/26); w=-put*.55+w0
            for j in range(12):
                if j/12>ease((t-TA-6)/30): continue
                th=math.radians(j*30+w); L=5 if j%3==0 else 3
                for q in range(L): un[(rnd(CX_+math.cos(th)*(r-q)),rnd(CY_+dy+math.sin(th)*(r-q)))]=A(HT if q==0 else HJ,(225 if j%3==0 else 170)*a)
            fx.ring(un,CX_,CY_+dy,r+2,r+2,A(HJ,120*a),gap=lambda d:(d*2+t*7+laju)%90<24)
            for pj,la in ((r-8,3.2),(r-15,.55)):
                th=math.radians(-90+put*la+jarum); [un.setdefault((rnd(CX_+math.cos(th)*q),rnd(CY_+dy+math.sin(th)*q)),A(HJ,150*a)) for q in range(12,int(pj))]
    for t in range(T):
        o=big(BW,BH); i=indeks(t); dy=apung(t); un={}; ov={}
        kuat=1+.35*pud(t,TA,TB_,TC,TD)+.10*math.sin(t*.25)*pud(t,6,16,T-16,T-6); taruh(o,cincin(K,C,putaran(t),kuat),OX,OY+dy)
        jam(un,t,dy,pud(t,TA+6,TB_-6,TE-4,T-6),putaran(t))
        kd=[]
        if 66<=t<TD+30:
            for c in range(N_):
                x,y,z=kp(c,t); seed=c*31+(t//4 if t<TG[c-1]-3 else TG[c-1]//4) if c else (t//4 if t<TC else 5); g=min(1,(t-66-c*1.3)/8)
                if g<=0: continue
                w=rnd(14+2.2*z); h_=rnd(11+1.6*z)
                if c==0:
                    if t>=TC:     # kartu terpilih: berhenti berganti, berubah emas, lalu melayang ke ujung jari
                        x0,y0,_=kp(0,TC); u=ease((t-TC-6)/(TD+14-TC-6)); x=x0+(JX-x0)*u; y=y0+(jari[1]-14-y0)*u-18*math.sin(math.pi*u); w,h_=17,13; sisi=math.cos(math.pi*2*ease((t-TC)/(TD+14-TC))); kd.append((2,x,y,w,h_,seed,True,EM,HJ,255,sisi,0)); continue
                    kd.append((z,x,y,w,h_,seed,t%8<4,KG,HT if t%8<4 else MR,(150+80*(z>0))*g,1,0))
                else:
                    q=t-TG[c-1]
                    if q<0: kd.append((z,x,y,w,h_,seed,(t//4+c)%3==0,KG if q<-3 else MR,MR if (t//4+c)%3 else HT,(150+80*(z>0))*g,1,0))
                    elif q<11: x,y,z=kp(c,TG[c-1]); kd.append((z,x,y,w,h_,seed,False,MR,MR,235*(1-q/11),1,q+1)); kilat(ov,x,y,[4,3,2][q],MR) if q<3 else None
        for q in sorted(kd): 
            if q[0]<0: kartu(un,*q[1:9],a=q[9],sisi=q[10],pecah=q[11])
        light(o,un)
        # bayangan masa depan: muncul bertahap ke kiri dan kanan, tiap satu kartu gugur satu bayangan ikut padam, sisanya kembali menyatu
        if muncul[0]<=t<TC+18:
            tarikan=ease((t-TC)/15)
            for j in (2,1,0):
                k=ease((t-muncul[j])/12)*(1-tarikan)
                for s in (-1,1):
                    n=j*2+(s>0); padam=TG[7-n] if n<6 else 999; a=[.62,.46,.32][j]*min(1,(t-muncul[j])/8)*(1-max(0,min(1,(t-TC-9)/8)))
                    if t>=padam and n>=2: a*=max(0,1-(t-padam)/7)
                    if a<=.02 or k<=.01: continue
                    ii=max(33,min(60,i+pas[n][0]+int(3*math.sin(t*.21+n)))); g=warnai(B[ii],HJ if (j+(s>0))%2 else EM,.62 if t<padam else .9,a*(.86+.14*math.sin(t*.9+n*2))); taruh(o,g,OX+s*geser[j]*k,OY+dy+math.sin(t*.17+n)*1.4)
        taruh(o,B[i],OX,OY+dy)
        for q in sorted(kd):
            if q[0]>=0: kartu(ov,*q[1:9],a=q[9],sisi=q[10],pecah=q[11])
        if TC+13<=t<TC+30:       # semua kemungkinan menyatu
            q=t-TC-13; r=5+48*(1-(1-q/17)**2); fx.ring(ov,CX_,CY_,r,r,A(HT,235*(1-q/17)),w=2 if q<6 else 1); fx.ring(ov,CX_,CY_,r*.7,r*.7,A(EM,200*(1-q/17)),gap=lambda d:(d+q*11)%60<20)
        if TD+14<=t<TE+6:        # satu masa depan di ujung jari
            q=t-TD-14; X,Y=JX,jari[1]-13
            if q<5: kilat(ov,X,Y,[5,9,11,8,4][q],EM)
            u=max(0,(t-TE)/6); x,y=X+(dada[0]-X)*ease(u),Y+dy+(dada[1]-Y)*ease(u)
            if t>=TD+30 or t>=TE: kartu(ov,x,y,17,13,5,True,ET if t%16<3 else EM,HJ,255*(1-u*.6),1-.75*u)
            for j in range(3): r=11+((t*.5+j*4)%12); fx.ring(ov,X,Y+dy,r,r*.86,A(EM,170*(1-(r-11)/12)*(1-u)),gap=lambda d,j=j:(d*2+t*9+j*70)%120<66)
            if t%12<6 and u==0: ov[(X+7,rnd(Y+dy)+3)]=A(PUTIH); ov[(X+6,rnd(Y+dy)+3)]=A(ET); ov[(X+7,rnd(Y+dy)+2)]=A(ET)
        if TE+4<=t<TE+16: q=t-TE-4; kilat(ov,dada[0],dada[1]+dy,max(1,[3,6,9,7,5,3,2,1,1,1,1,1][q]),HT)
        if TE<=t<T-8:            # waktu diputar balik: garis spiral masuk ke dada
            for j in range(16):
                th=j*.39+t*.33; q=((t*1.5+j*5)%30)/30; r=44*(1-q)+8; ov.setdefault((rnd(CX_+math.cos(th)*r),rnd(CY_+dy+math.sin(th)*r*.9)),A(HT if j%2 else EM,215*q))
        for s in (sp,sp2):
            for z,c in s.at(t).items(): ov.setdefault(z,c)
        light(o,ov); fr.append(o)
    H0=melayang(S)
    for t in range(LEBUR): u=ease(t/LEBUR); fr[t]=lebur(H0,fr[t],u); fr[T-1-t]=lebur(H0,fr[T-1-t],u)
    # babak trans: cincin dan jarum jam berputar genap, jadi sebelum dan sesudahnya menyambung tepat dengan gambar lama
    def latar(o,q,dy):
        u=q/tr.N; v=u+.10*math.sin(2*math.pi*u)/math.pi; un={}; taruh(o,cincin(K,C,putaran(TB_)+720*v,1.10+.12*math.sin(math.pi*u)),OX,OY+dy); jam(un,TB_,dy,1.0,putaran(TB_),-360*v,1440*v,rnd(720*v)); light(o,un)
    n=tr.N; fr[SISIP:SISIP]=tr.babak(tr.bahan(B),K,apung(TB_),(OX,OY),latar)
    S.add('adegan',fr,saat=dict(mata=40,trans=SISIP+4,sadar=SISIP+tr.SADAR,ramalan=72+n,pilih=TC+n,satu=TD+16+n,balik=TE+n)); return S
if __name__=='__main__':
    S=Aksi('strange'); adegan(S); a=S.seq['adegan']['frames']
    F=muat(); z=a[0][OY:OY+LH,OX:OX+LW]; print('pose awal vs lembar: beda pixel badan',int((np.abs(z.astype(int)-F[0].astype(int)).max(-1)>40).sum()),'beda awal-akhir',int((a[0]!=a[-1]).any(-1).sum()))
    lihat(S,'adegan',[0,12,24,34,44,54,64,70,76,84,92,100,106,113,120,126,130,134,138,142,148,156,164,171,173,178,190,204,209,214,220,226,231,235],k=3,cols=6)
