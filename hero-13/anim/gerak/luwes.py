"""Gerak yang mengalir: pose kunci disambung kurva mulus tanpa berhenti di tiap kunci, lalu lengan, kepala, dan benda di punggung menyusul badan
seperti digantung pegas. Dipakai hero cincin supaya tidak patah-patah."""
import math
import numpy as np
from scipy.interpolate import PchipInterpolator
HALUS=4                                      # langkah hitungan per gambar
# medan: (kekuatan pegas, redaman); makin kecil kekuatannya makin tertinggal di belakang badan
PEGAS={'aN0':(1.45,.62),'aF0':(1.45,.62),'aN1':(1.0,.52),'aF1':(1.0,.52),'bh':(1.25,.60),'ln':(1.5,.72),'rx':(.62,.60),'ry':(.62,.60)}
KAKI=('lN','lF')
class Luwes:
    """K = [(waktu, pose, ...)]; P(t) untuk t pecahan. Gambar pertama dan terakhirnya persis pose kunci pertama dan terakhir"""
    def __init__(s,K,T,lentur=1.0,hidup=None):
        s.T,s.awal,s.akhir=T,K[0][1],K[-1][1]; w=np.array([k[0] for k in K],float); q=np.arange((T-1)*HALUS+1)/HALUS; s.nama=[k for k in s.awal if k not in KAKI]; s.d={}
        for k in s.nama:
            v=s.awal[k]
            for j in range(2) if isinstance(v,tuple) else (None,):
                y=np.array([(p[k] if k in p else v) if j is None else p[k][j] for _,p,*_ in K],float); n=k if j is None else k+str(j)
                if np.ptp(y)<1e-9 and not(hidup and n in hidup): s.d[n]=np.full(len(q),y[0]); continue
                g=PchipInterpolator(w,y,extrapolate=False); f=lambda z:np.nan_to_num(g(np.clip(z,w[0],w[-1])))
                tambah=(lambda z:hidup[n](z)) if hidup and n in hidup else (lambda z:0*z)
                if n in PEGAS and lentur>0:
                    kw,r=PEGAS[n]; kw=kw/lentur; maju=1.5*r/kw; b=f(q+maju)+tambah(q); x,vx=float(y[0]),0.0; o=np.empty(len(q)); dt=1/HALUS          # sasarannya dibaca sedikit lebih awal supaya hantamannya tetap tepat waktu
                    for i in range(len(q)): o[i]=x; vx+=((b[i]-x)*kw*kw-2*r*kw*vx)*dt; x+=vx*dt
                else: o=f(q)+tambah(q)
                u=np.clip((q-(T-9))/7,0,1); u=u*u*(3-2*u); a=np.clip(q/3,0,1); o=o*(1-u)+y[-1]*u; o=y[0]*(1-a)+o*a; s.d[n]=np.round(o,5)
    def __call__(s,t):
        if t<=0 or t>=s.T-1: return {k:(s.awal if t<=0 else s.akhir)[k] for k in s.nama}
        t=max(0.0,min(s.T-1.0,float(t)))*HALUS; i=int(t); u=t-i; j=min(i+1,(s.T-1)*HALUS); g=lambda n:float(s.d[n][i]*(1-u)+s.d[n][j]*u); return {k:((g(k+'0'),g(k+'1')) if isinstance(s.awal[k],tuple) else g(k)) for k in s.nama}
