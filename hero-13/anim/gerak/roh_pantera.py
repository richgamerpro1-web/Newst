"""Roh pantera dari cahaya: rangka bertulang (punggung, leher, rahang, empat kaki, ekor) yang dihitung ulang tiap gambar, lalu diisi piksel ungu.
Dirancang sendiri; warnanya dari energi di kostum Black Panther."""
from kisah import *
UN=(186,120,255); UT=(124,66,214); UG=(70,34,140); PT=(240,236,255); UM=(46,20,98)
RW,RH=132,84; RX,RY=62,70                               # kanvas roh dan titik lantainya di bawah tengah badan
_Y,_X=np.mgrid[0:RH,0:RW].astype(float)
_ACAK=np.random.default_rng(5).random((RH,RW))
def _tulang(D,a,b,ra,rb):
    """kapsul meruncing dari a ke b: D = jarak bertanda terkecil"""
    ax,ay=a[0]+RX,a[1]+RY; bx,by=b[0]+RX,b[1]+RY; dx,dy=bx-ax,by-ay; L=dx*dx+dy*dy+1e-6; u=np.clip(((_X-ax)*dx+(_Y-ay)*dy)/L,0,1); np.minimum(D,np.hypot(_X-ax-dx*u,_Y-ay-dy*u)-(ra+(rb-ra)*u),out=D)
def _kaki(pangkal,ujung,l1,l2,tekuk):
    e,w=ik(pangkal,ujung,l1,l2,tekuk); return e,w
def pose_lari(p,k=1.0):
    """sikap lari cepat pada fase p (0..1): badan memanjang saat melayang, melengkung saat menghimpun kaki. k = 0 jalan mengendap"""
    c=math.cos(2*math.pi*p); s=math.sin(2*math.pi*p); lengkung=(-3.0-4.5*c)*k; naik=(3.6*abs(math.sin(math.pi*p+.4)))*k; pj=(19+3.4*c*k)
    pinggul=(-pj+1,-23.5-naik+1.6*s*k); bahu=(pj-2,-24.5-naik-1.8*s*k); tengah=(0,-22.5-naik+lengkung*.6+2)
    def kaki(depan,f):
        q=2*math.pi*(p+f); A_=(21 if depan else 22)*k+(7 if not k else 0); x=(bahu[0]+2 if depan else pinggul[0]+1)+A_*math.cos(q); angkat=max(0,-math.sin(q)); return x,-1-(13 if depan else 11)*k*angkat-(3 if not k else 0)*angkat
    return dict(pinggul=pinggul,bahu=bahu,tengah=tengah,kaki=[kaki(True,.02),kaki(True,.14),kaki(False,.54),kaki(False,.66)],kepala=(bahu[0]+16.5,bahu[1]-3+1.4*s*k),ekor=(.5*s*k,.25),rahang=.15)
def pose_diam(t,raung=0.0,rendah=0.0):
    """berdiri tegap; raung 0..1 mengangkat kepala dan membuka rahangnya, rendah = mengendap sebelum menerkam"""
    n=math.sin(t*.22); y=-25.5+6*rendah; pinggul=(-18,y+.6*n+(-3*rendah)); bahu=(16,y-1+.8*n+3*rendah)
    return dict(pinggul=pinggul,bahu=bahu,tengah=(0,y+2.4+.7*n),kaki=[(19,-1),(12,-1),(-15,-1),(-24,-1)],kepala=(bahu[0]+15-1.5*raung,bahu[1]-6-6*raung+6*rendah),ekor=(.6*math.sin(t*.16),.5+.5*raung),rahang=.12+.88*raung+.05*n)
def campur(a,b,u):
    f=lambda p,q:tuple(x+(y-x)*u for x,y in zip(p,q)); o={k:(f(a[k],b[k]) if k!='kaki' and k!='rahang' else None) for k in a}; o['kaki']=[f(p,q) for p,q in zip(a['kaki'],b['kaki'])]; o['rahang']=a['rahang']+(b['rahang']-a['rahang'])*u; return o
def gambar_roh(Q,t,muncul=1.0,terang=1.0,arah=1):
    """-> gambar RH x RW rgba. muncul 0..1: tersusun dari titik-titik cahaya, dari kaki ke kepala"""
    J=np.full((RH,RW),99.0); D=np.full((RH,RW),99.0); K=np.full((RH,RW),99.0); pg,bh,tg=Q['pinggul'],Q['bahu'],Q['tengah']; kp=Q['kepala']; r=Q['rahang']
    for i in (1,3):                              # kaki jauh
        a=(bh[0]-1,bh[1]+4) if i==1 else (pg[0]+1,pg[1]+3); e,w=_kaki(a,Q['kaki'][i],12.4,13,-1 if i==1 else 1); _tulang(J,a,e,6.0,3.8); _tulang(J,e,w,3.5,2.6); _tulang(J,w,(w[0]+3.6,min(-1.4,w[1]+.2)),2.8,2.4)
    _tulang(D,pg,tg,9.0,7.4); _tulang(D,tg,bh,7.6,9.8); leher=(kp[0]-5,kp[1]+2.4); _tulang(D,bh,leher,8.8,6.6)
    for i in (0,2):
        a=(bh[0]+1,bh[1]+4) if i==0 else (pg[0]-1,pg[1]+2); e,w=_kaki(a,Q['kaki'][i],12.4,13,-1 if i==0 else 1); _tulang(D,a,e,6.8 if i==0 else 7.8,4.0); _tulang(D,e,w,3.7,2.8); _tulang(D,w,(w[0]+4.0,min(-1.4,w[1]+.2)),3.1,2.6)
    px,py=pg[0]-7,pg[1]-3.5; n=13; g,ang=Q['ekor']        # ekor panjang: turun dulu, lalu melengkung naik di ujungnya; ombaknya menyusul
    for i in range(n): a=math.radians(148+18*ang+i*(6.5+5*ang)+g*22*math.sin(i*.42-t*.16)*(i/n+.3)); qx,qy=px+math.cos(a)*3.9,min(-3,py+math.sin(a)*3.9); _tulang(D,(px,py),(qx,qy),2.6-i*.07,2.5-i*.07); px,py=qx,qy
    _tulang(K,(kp[0]-2.4,kp[1]),(kp[0]+1,kp[1]),7.6,7.0); _tulang(K,(kp[0]+2,kp[1]+1.4-1.0*r),(kp[0]+6.6,kp[1]+2.2-2.4*r),4.6,3.6); rh=math.radians(16+44*r); _tulang(K,(kp[0]+0,kp[1]+4.2),(kp[0]+0+6.8*math.cos(rh),kp[1]+4.0+6.8*math.sin(rh)),3.2,2.4)
    for ex in (-6.2,.2): _tulang(K,(kp[0]+ex,kp[1]-5),(kp[0]+ex-.7,kp[1]-7.6),3.0,1.9)
    if r>.45: mul=np.hypot((_X-RX-kp[0]-6.0)/1.5,(_Y-RY-kp[1]-4.2-1.4*r)/(1.7*r)); K=np.where(mul<1.5,3.0,K)
    A_=np.minimum(D,K); isi=A_<=0; jauh=(J<=0)&~isi; o=np.zeros((RH,RW,4),np.uint8)
    alir=np.sin(_X*.21+_Y*.34-t*.42)+np.sin(_X*.09-_Y*.27+t*.27); loreng=(np.sin(_X*.55+_Y*.2)+np.sin(_Y*.7-_X*.18))>1.05
    def cat(m,c,a): o[m]=(*c,int(max(0,min(255,a*terang))))
    cat(jauh,UG,150); cat(jauh&(J>-1.1),UT,205); cat(isi,UG,176); cat(isi&(A_<-3.2),UM,160); cat(isi&(alir>.95),UT,190); cat(isi&loreng&(A_<-2),UG,205); cat(isi&(A_>-2.2),UT,220); cat(isi&(A_>-1.1),UN,250)
    atas=isi&(A_>-1.1)&(np.roll(A_,2,0)>0); cat(atas,PT,255)
    kepala=(K<=0); batas=kepala&(K>-1.0)&(D<-1.2); cat(batas,UT,235)
    ex,ey=rnd(kp[0]+RX+2),rnd(kp[1]+RY-1-.6*r)                                   # mata
    for a,b,c in ((0,0,PUTIH),(1,0,PUTIH),(-1,-1,PT),(0,-1,PT),(2,1,PT)): o[max(0,min(RH-1,ey+b)),max(0,min(RW-1,ex+a))]=(*c,255)
    nx,ny=rnd(kp[0]+RX+9),rnd(kp[1]+RY+1-2.4*r); o[ny:ny+2,nx-1:nx+1]=(*PT,255)
    if r>.45:                                    # taring
        for a,b in ((7,3.4-1.6*r),(4,4.0-1.4*r),(3.6,6.0*r+2.4),(5.6,6.4*r+2.0)): X,Y=rnd(kp[0]+RX+a),rnd(kp[1]+RY+b+1); o[Y:Y+2,X]=(*PUTIH,255)
    if muncul<1:
        h=_ACAK; tinggi=1-(_Y/RH); m=(h*.55+tinggi*.45)<muncul*1.05; tepi=m&~((h*.55+tinggi*.45)<muncul*1.05-.10); o[~m]=0; o[tepi&(o[...,3]>0)]=(*PT,255)
    return o[:,::-1].copy() if arah<0 else o
def taruh_roh(o,im,x,arah=1,y=72,a=1.0):
    """tempel roh ke kamus cahaya: x = tengah badannya, y = lantai"""
    ys,xs=np.where(im[...,3]>0); ox=(RW-1-RX) if arah<0 else RX
    for Y,X in zip(ys,xs):
        q=(rnd(x)+int(X)-ox,rnd(y)+int(Y)-RY)
        if q[1]<=73: c=im[Y,X]; o[q]=(int(c[0]),int(c[1]),int(c[2]),int(c[3]*a))
    return o
if __name__=='__main__':
    fr=[gambar_roh(pose_lari(i/8),i*2) for i in range(8)]+[gambar_roh(pose_diam(i*6,(0,0,.5,1)[i],(0,1,0,0)[i]),i*6) for i in range(4)]+[gambar_roh(pose_diam(9),9,m_) for m_ in (.2,.45,.7,.9)]
    from view import sheet; sheet(fr,k=4,cols=4,name='roh.png',ground=RY+1)
