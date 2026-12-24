"""Gerakan untuk aplikasi pada 30 gambar/detik: transisi, diam, jurus, gaya. Memakai rig hero yang sama (pixel dan palet asli)."""
from cape import *
import numpy as np
FT=100/3                      # ms per gambar
def dense(specs,anchor,wind,T,sub=6,**k):
    """simcape yang menyimpan setiap sublangkah; ambil dgn samp()"""
    # waktu diperhalus: satu langkah luar = 1/sub satuan
    s2=[dict(s) for s in specs]
    for s,o in zip(s2,specs): s['seg']=(lambda g:(lambda t:g(t/sub)))(o['seg'])
    gr=k.pop('grav',0.42); dr=k.pop('drag',0.085)
    g2=(lambda t:(gr(t/sub) if callable(gr) else gr)/sub/sub); d2=(lambda t:(dr(t/sub) if callable(dr) else dr)/sub)
    # angin & gravitasi diskalakan supaya hasilnya sama dgn simcape(sub=sub)
    def w2(i,kk,t): 
        a,b=wind(i,kk,t/sub); return a/sub,b/sub
    return simcape(s2,lambda i,t:anchor(i,t/sub),w2,int(T*sub)+1,warm=k.pop('warm',0)*sub,sub=1,grav=g2,drag=d2,**k),sub
def samp(D,t,loop=None):
    F,sub=D; q=t*sub
    if loop: q%=loop*sub
    i=int(math.floor(q)); u=q-i; n=len(F)
    a=F[i%int(loop*sub) if loop else min(i,n-1)]; b=F[(i+1)%int(loop*sub) if loop else min(i+1,n-1)]
    return [[(p[0]+(r[0]-p[0])*u,p[1]+(r[1]-p[1])*u) for p,r in zip(s,w)] for s,w in zip(a,b)]
def mixstr(A,B,u): return [[(p[0]+(q[0]-p[0])*u,p[1]+(q[1]-p[1])*u) for p,q in zip(s,w)] for s,w in zip(A,B)]
# ------------------------------------------------------------------ langkah pertama & terakhir (kaki tumpuan diam di dunia)
def go(u,k): return u**k
def startstep(m,st,T,u,lift=3.4,k=1.32):
    """diam -> kontak pertama. u 0..1; badan dipercepat dari nol, kaki jauh menancap, kaki dekat melangkah"""
    G=m.G; W0=m.walkP(0); D=st['lF'][0]-W0['lF'][0]; s=D*u**k
    P=mixpose(st,W0,ease(u)); lean=math.sin(math.pi*min(1,u*1.15))
    P['b']=P.get('b',0)+.9*lean*(1-u); P['bh']=P.get('bh',0)+1.0*lean*(1-u)
    X0,X1=st['lN'][0],D+W0['lN'][0]; q=ease((u-.10)/.90) if u>.10 else 0
    up=math.sin(math.pi*max(0,min(1,(u-.10)/.90)))**.85
    P['lN']=(X0+(X1-X0)*q-s,G-lift*up,'flat' if u<=.10 else 'up1' if u<.18 else 'down' if u<.50 else 'up1' if u<.66 else 'flat' if u<.96 else W0['lN'][2])
    yF=max(0,(u-.62)/.38); P['lF']=(st['lF'][0]-s,G+(W0['lF'][1]-G)*yF,'flat' if u<.60 else 'up1' if u<.86 else W0['lF'][2]); return P
def stopstep(m,st,T,u,lift=3.2,k=1.62):
    """kontak -> diam. Kaki dekat menancap (menahan badan), kaki jauh melangkah ke tempat diamnya"""
    G=m.G; W0=m.walkP(0); D=W0['lN'][0]-st['lN'][0]; s=D*(1-(1-u)**k)
    P=mixpose(W0,st,ease(min(1,u*1.05))); dip=math.sin(math.pi*u)
    P['b']=P.get('b',0)+1.0*dip; P['bh']=P.get('bh',0)+1.2*dip
    P['lN']=(W0['lN'][0]-s,G,W0['lN'][2] if u<.06 else 'flat')
    X0,X1=W0['lF'][0],D+st['lF'][0]; q=ease(min(1,u/.80)); up=math.sin(math.pi*min(1,u/.80))**.8
    y0=W0['lF'][1]; P['lF']=(X0+(X1-X0)*q-s,(y0+(G-y0)*min(1,u/.3) if u<.8 else G)-(lift*up if u<.8 else 0),W0['lF'][2] if u<.05 else 'down' if u<.42 else 'up1' if u<.58 else 'flat'); return P
def fcol(m,P,k): return rnd(m.CX+(m.OXN if k=='lN' else m.OXF)+P[k][0])
def roots(m,Ps,foot):
    """geser bulat per gambar menurut kaki tumpuan foot(i)"""
    o=[]
    for i in range(len(Ps)-1):
        k=foot(i); o.append(fcol(m,Ps[i],k)-fcol(m,Ps[i+1],k))
    return o+[0]
LIM={'heel':0,'flat':0,'up1':-1,'up2':-2,'down':-2}
def tanah(m,P):
    """telapak tidak boleh menembus lantai, apa pun gambar telapaknya"""
    for k in ('lN','lF'):
        x,y,q=P[k]; P[k]=(x,min(y,m.G+LIM[q]),q)
    return P
# ------------------------------------------------------------------ kerangka gerak dasar hero
class Set:
    """kumpulan rangkaian gambar hero: nama -> dict(frames, geser, tahan)"""
    def __init__(s,m): s.m=m; s.seq={}
    def add(s,name,frames,geser=None,hold=None,**k):
        n=len(frames); s.seq[name]=dict(frames=[f if isinstance(f,np.ndarray) else f.rgba() for f in frames],geser=geser or [0]*n,hold=hold or [1]*n,**k); return s
def cyclen(ms): return int(round(ms*16/FT/2))*2
def walkset(S,NF,render):
    m=S.m; Ps=[m.walkP(i/NF) for i in range(NF)]
    st=[fcol(m,Ps[i],k)-fcol(m,m.walkP((i+1)/NF),k) for i in range(NF) for k in (('lN',) if i<NF//2 else ('lF',))]
    S.add('jalan',[render('jalan',P,i/NF*16) for i,P in enumerate(Ps)],st,loop=True)
def startset(S,st,T,render,k=1.32):
    """T satuan (1/16 putaran); -> gambar menuju jalan[0]"""
    m=S.m; n=int(round(T*S.NF/16)); Ps=[tanah(m,startstep(m,st,T,(i+1)/(n+1),k=k)) for i in range(n)]+[m.walkP(0)]
    fr=[render('mulai',P,(i+1)*16/S.NF) for i,P in enumerate(Ps[:-1])]; g=roots(m,Ps,lambda i:'lF')[:-1]
    # langkah dari pose diam ke gambar pertama juga menggeser badan
    S.add('mulai',fr,g,awal=fcol(m,st,'lF')-fcol(m,Ps[0],'lF'))
def stopset(S,st,T,render,settle=None,Ts=0,k=1.62):
    m=S.m; n=int(round(T*S.NF/16)); Ps=[m.walkP(0)]+[tanah(m,stopstep(m,st,T,(i+1)/n,k=k)) for i in range(n)]
    g=roots(m,Ps,lambda i:'lN'); awal=g[0]; Ps=Ps[1:]; g=g[1:]
    if settle:
        ns=int(round(Ts*S.NF/16))
        for i in range(ns): Ps.append(settle((i+1)/ns)); g.append(0)
    fr=[render('henti',P,(i+1)*16/S.NF) for i,P in enumerate(Ps)]
    S.add('henti',fr,g,awal=awal)
# ------------------------------------------------------------------ jurus: pose kunci dalam gambar (30/detik)
def act(keys,T): return [track(keys,t) for t in range(T)]
def shiftf(f,dx,dy=0):
    """geser Frame bulat"""
    f.px={(x+dx,y+dy):c for (x,y),c in f.px.items()}; f.own={(x+dx,y+dy):c for (x,y),c in f.own.items()}; return f
def big(W2=200,H2=140): return np.zeros((H2,W2,4),np.uint8)
def paste(o,im,x,y):
    h,w=im.shape[:2]; H2,W2=o.shape[:2]; x0,y0,x1,y1=max(0,x),max(0,y),min(W2,x+w),min(H2,y+h)
    if x1<=x0 or y1<=y0: return o
    s=im[y0-y:y1-y,x0-x:x1-x].astype(float); a=s[...,3:]/255; d=o[y0:y1,x0:x1].astype(float); da=d[...,3:]/255; oa=a+da*(1-a)
    rgb=np.where(oa>0,(s[...,:3]*a+d[...,:3]*da*(1-a))/np.maximum(oa,1e-6),0); o[y0:y1,x0:x1]=np.dstack([np.round(rgb),np.round(oa*255)]).astype(np.uint8); return o
def light(o,px,ox=0,oy=0):
    """tempel titik cahaya {(x,y):rgba} di atas gambar besar"""
    H2,W2=o.shape[:2]
    for (x,y),c in px.items():
        X,Y=x+ox,y+oy
        if 0<=X<W2 and 0<=Y<H2 and c[3]>0:
            a=c[3]/255; b=o[Y,X].astype(float); ba=b[3]/255; oa=a+ba*(1-a); rgb=(np.array(c[:3])*a+b[:3]*ba*(1-a))/oa; o[Y,X]=(*np.round(rgb).astype(int),int(round(oa*255)))
    return o
# ------------------------------------------------------------------ kanvas besar utk aksi
BX,BY=70,74                   # titik (0,0) rig di kanvas besar
BW,BH=260,166                 # lantai (y rig 73) ada di BY+73
LETAK={}                      # id gambar -> perpindahan badannya; dipakai pembungkus aksi supaya sentuhan mengenai badan yang terlihat
def stage(body,under=None,over=None,dx=0,dy=0):
    o=big(BW,BH); LETAK[id(o)]=(rnd(dx),rnd(dy))
    if under: light(o,under,BX,BY)
    if body is not None: paste(o,body if isinstance(body,np.ndarray) else body.rgba(),BX+rnd(dx),BY+rnd(dy))
    if over: light(o,over,BX,BY)
    return o
def hide(px,body,dx=0,dy=0):
    """buang titik cahaya yang tertutup badan"""
    b=body if isinstance(body,np.ndarray) else body.rgba(); H2,W2=b.shape[:2]
    return {(x,y):c for (x,y),c in px.items() if not(0<=x-dx<W2 and 0<=y-dy<H2 and b[y-dy,x-dx,3])}
def dedupe(fr,hold=None):
    """gambar berurutan yang sama persis digabung jadi satu dgn tahanan lebih lama"""
    o=[];h=[]
    for i,f in enumerate(fr):
        k=hold[i] if hold else 1
        if o and np.array_equal(o[-1],f): h[-1]+=k
        else: o.append(f); h.append(k)
    return o,h
