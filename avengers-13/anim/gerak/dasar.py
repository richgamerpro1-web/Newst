"""Gerak dasar semua hero utk aplikasi (30 gambar/detik)."""
from gerak import *
import importlib
def fall1(u,a=1.0,f=1.0): return a*math.sin(2*math.pi*f*u)*(1-u)
ST={}
ST['cap']=lambda m:dict(b=1,bh=1,tw=0,aN=(-28,-4),aF=(16,30),lN=(-7.6,71,'flat'),lF=(6.4,71,'flat'),sx=0,sy=1)
ST['panther']=lambda m:dict(b=1,bh=1,lean=0,tw=0,aN=(-46,-26),aF=(42,14),lN=(-9.8,71,'flat'),lF=(7.8,71,'flat'))
ST['widow']=lambda m:dict(b=1,bh=1,tw=0,aN=(-36,-20),aF=(26,26),rN=-46,rF=44,hv=0,hx=0,hip=0,lN=(-2.2,71,'flat'),lF=(1.2,71,'flat'))
ST['hawk']=lambda m:dict(b=1,bh=1,bq=1,tw=0,aF=(8,78),hx=0,hy=1,tl=0,fl=0,lN=(-10,71,'flat'),lF=(7.6,71,'flat'))
ST['hulk']=lambda m:dict(b=1,bh=1,tw=0,aN=(-58,2),aF=(14,82),hx=0,lN=(-15.4,70,'flat'),lF=(9.2,70,'flat'))
ST['thor']=lambda m:dict(b=1,bh=1,bf=1,tw=0,aN=(-22,-20),sw=48,fx=0,p=0,lN=(-6.0,71,'flat'),lF=(4.6,71,'flat'))
ST['scarlet']=lambda m:dict(b=1,bh=1,tw=0,aF=(2,18),cx=0,cy=1,hx=0,hv=0,sk=0,hip=0,p=0,lN=(-7.6,71,'flat'),lF=(5.6,71,'flat'))
for q in ('iron','spider','vision','falcon','strange','war','shang'): ST[q]=lambda m:m.standP()
FLY=('spider','vision','falcon','strange','war')
def napas(st,i,n=16,amp=1.0,arm=2.0,lag=1):
    """satu tarikan napas; i=0 persis pose diam. Dada naik dulu, kepala, senjata, dan lengan menyusul"""
    c=lambda k:.5-.5*math.cos(2*math.pi*max(0,k)/n) if k<n else 0; P=dict(st); P['b']=st['b']+amp*c(i); P['bh']=st['bh']+amp*c(i-lag); s=math.sin(2*math.pi*i/n)
    for k,g in (('aN',-1),('aF',1)):
        if k in st: P[k]=(st[k][0]+g*arm*s,st[k][1]+g*arm*1.4*s)
    for k,l in (('bf',.6),('bq',.8),('sy',1.6),('cy',1.4),('hy',1.8)):
        if k in st: P[k]=st[k]+amp*c(i-l)
    for k,g in (('rN',-2.2),('rF',2.6),('hv',.7),('sw',1.6)):
        if k in st: P[k]=st[k]+g*s
    if 'ut' in st: P['ry']=st['ry']+1.3*amp*c(i-2.2); P['li']=.7       # cincin api Shang-Chi melayang menyusul napasnya
    return P
def tenang(st):
    """ayunan sisa sesudah berhenti: badan mengendap, lengan masih berayun lalu diam"""
    def f(u):
        P=dict(st); d=(1-u)**1.5; P['b']=st['b']+1.0*math.sin(2*math.pi*u)*d; P['bh']=st['bh']+1.2*math.sin(2*math.pi*u-.6)*d
        for k,sg in (('aN',1),('aF',-1)):
            if k in st: P[k]=(st[k][0]+sg*9*math.sin(2*math.pi*u)*d,st[k][1]+sg*14*math.sin(2*math.pi*u-.4)*d)
        if 'sx' in st: P['sx']=st['sx']-1.2*math.sin(2*math.pi*u)*d; P['sy']=st['sy']+1.0*math.sin(2*math.pi*u-.5)*d
        return P
    return f
# ---------------------------------------------------------------- jubah
def dsim(m):
    """tali jubah Thor, sama dgn capesim() tapi rapat"""
    sub=6; st=[]; n=9; N=16; g=m.g
    for i,(ax,ay,L,wd) in enumerate([(44.0,43.0,2.35,1.00),(45.4,42.4,2.55,.80),(47.0,42.0,2.7,.60),(48.8,42.2,2.75,.42),(50.6,43.0,2.7,.26)]):
        def anchor(q,ax=ax,ay=ay):
            t=q/sub; p=(t%N)/N; tw=cyc(p); b=-g.bobv(p)+1; return [(ax-.7*tw,ay+b),(ax-.7*tw-1.0,ay+b+1.4)]
        def wind(q,k,i=i,wd=wd):
            ph=2*math.pi*(2*(q/sub)/N)-0.75*k-0.35*i; return ((-7.6*wd+7.5*math.sin(ph)*(k/8)**1.3)/sub,(-0.4+7.0*math.sin(ph+1.2)*(k/8)**1.3)/sub)
        st.append(simulate(anchor,n,L,N*sub,sub=1,grav=0.42/36,drag=0.085/6,wind=wind,warm=N*6*sub))
    return [[s[k] for s in st] for k in range(N*sub)],sub
class Kain:
    """keadaan jubah utk jalan / diam / mulai / henti"""
    def __init__(s,m,mod,st):
        s.m=m; s.mod=mod; s.st=st
        if mod=='thor':
            s.W=dsim(m); s.SP=[dict(rx=a,ry=b,L=c*8,wf=d,gap=9.0,seg=(lambda c:(lambda t:c))(c)) for a,b,c,d in ((44.0,43.0,2.35,1.00),(45.4,42.4,2.55,.80),(47.0,42.0,2.7,.60),(48.8,42.2,2.75,.42),(50.6,43.0,2.7,.26))]
            s.anc=lambda i,P:(s.SP[i]['rx']-.7*P['tw'],s.SP[i]['ry']+P['b']); s.ww=lambda i,k,t:(-7.6*s.SP[i]['wf']+7.5*math.sin(2*math.pi*(2*t/16)-.75*k-.35*i)*(k/8)**1.3,-.4+7.0*math.sin(2*math.pi*(2*t/16)-.75*k-.35*i+1.2)*(k/8)**1.3); s.mg=.15
        else:
            s.SP=m.SP; s.ww=m._walkwind if mod=='vision' else m._ww; s.anc=(lambda i,P:m.attach(m.SP[i],P)) if mod=='vision' else (lambda i,P:m.anc(i,P)); s.mg=2.2 if mod=='vision' else 2.0
            s.W=dense(s.SP,lambda i,t:s.anc(i,m.walkP((t%16)/16)),s.ww,16,warm=80,floor=72,mingap=s.mg)
        s.LD=28.0
        soft=lambda i,k,t:(-1.0*s.SP[i]['wf']*(k/8)+2.2*math.sin(2*math.pi*t/s.LD-.35*k-.2*i)*(k/8)**1.3,.6*math.sin(2*math.pi*t/s.LD-.35*k+1)*(k/8))
        s.D=dense(s.SP,lambda i,t:s.anc(i,napas(st,(t%s.LD)/s.LD*16)),soft,s.LD,warm=int(s.LD*3),floor=72,mingap=s.mg)
        s.H=None
    def jalan(s,t): return samp(s.W,t,16)
    def diam(s,t): return samp(s.D,t,s.LD)
    def mulai(s,t,T): return mixstr(s.diam(0),s.jalan(t-T+16*4),ease(t/T))
    def henti(s,t,T,Ts,Pt):
        if s.H is None:
            def w(i,k,q):
                u=min(1,q/T); a=(1-u)**1.4; x,y=s.ww(i,k,q); f=4.6*s.SP[i]['wf']*math.exp(-((q-T*.72)/2.6)**2)*(k/8); return x*a+f,y*a
            s.H=dense(s.SP,lambda i,q:s.anc(i,Pt(q)),w,T+Ts,init=s.jalan(0),floor=72,mingap=s.mg)
        z=ease((t-T)/Ts) if t>T else 0; return mixstr(samp(s.H,t),s.diam(0),z)
def gambar(mod,m):
    """render(kind,P,t,cp) -> gambar 120x92 siap pakai, termasuk aura/petir/sayap"""
    if mod=='thor': return lambda P,t,cp=None,p=None: compose(m.WISP.at((t/16)%1),m.draw(P,m.cloth(cp,thorshade(m,(t/16)%1))).rgba())
    if mod=='scarlet': return lambda P,t,cp=None: compose(m.aura((t/16)%1),m.draw(P).rgba())
    if mod in('vision','strange'): return lambda P,t,cp=None: m.draw(P,m.cloth(cp,m.shade)).rgba()
    if mod=='shang': return lambda P,t,cp=None: m.gbr(P,t)
    return lambda P,t,cp=None: m.draw(P).rgba()
def thorshade(m,ph):
    def shade(u,v,x,y):
        w=math.sin(2*math.pi*(u*2.1-0.35*v)-2*math.pi*2*ph+0.6)
        if u<0.10: return 'D' if v<0.55 else 'B'
        if v>0.93: return 'B' if w>0.2 else 'x'
        return 'x' if w>0.55 else 'o' if w<-0.62 else 'l'
    return shade
def falconwing(m,P,p,a=1.0):
    q=lambda k:(1.2+4.2*(k/7)**1.2)*math.sin(2*math.pi*(2*p-.10-.045*k))*a
    return m.wing(P,m.OL,m.FL,lambda k:0,lambda k:-a*(3+5*k/7)-q(k),1),m.wing(P,m.OR,m.FR,lambda k:0,lambda k:-a*4*k/7+.7*q(k),1),m.drone(1.4*math.sin(2*math.pi*(p-.1))*a,1.5+1.5*math.sin(2*math.pi*(p+.2)))
def fase(t0,t1):
    """aura dan petir ikut selesai: waktu t0..t1 dipetakan supaya fase akhirnya sama dengan gambar pertama pose diam"""
    e=16*max(round(t1/16),math.floor(t0/16)+1); return lambda t:t0+(t-t0)*(e-t0)/(t1-t0)
def dasar(mod):
    m=importlib.import_module(mod); st=ST[mod](m); S=Set(m); S.NF=NF=cyclen(m.MS); v=m.g.dist/16; W0=m.walkP(0)
    TM=(st['lF'][0]-W0['lF'][0])*1.36/v; TS=(W0['lN'][0]-st['lN'][0])*1.5/v      # lama langkah mengikuti jarak, supaya lajunya menyambung dgn jalan
    G=gambar(mod,m); K=Kain(m,mod,st) if mod in('thor','vision','strange') else None; Ts=14 if K else 7; tn=tenang(st)
    def Pt(q): return tanah(m,stopstep(m,st,TS,min(1,q/TS),k=1.5)) if q<=TS else tn(min(1,(q-TS)/Ts))
    ah=fase(0,(int(round(TS*NF/16))+int(round(Ts*NF/16)))*16/NF)
    def R(kind,P,t):
        if mod=='falcon':
            a=1 if kind=='jalan' else ease(t/TM) if kind=='mulai' else 1-ease(t/(TS+2)); return m.draw(P,*falconwing(m,P,(t if kind!='mulai' else t-TM)/16,a)).rgba()
        if K: cp=K.jalan(t) if kind=='jalan' else K.mulai(t,TM) if kind=='mulai' else K.henti(t,TS,Ts,Pt); return G(P,t-TM if kind=='mulai' else ah(t) if kind=='henti' else t,cp)
        return G(P,t-TM if kind=='mulai' else ah(t) if kind=='henti' else t)
    walkset(S,NF,R); startset(S,st,TM,R,k=1.36); stopset(S,st,TS,R,tn,Ts,k=1.5)
    fr=[]; ND=24 if K or mod in('scarlet','shang') else 16
    for i in range(ND):
        q=i*16/ND; P=napas(st,q)
        if mod=='falcon':
            p=i/ND; w=lambda k:.9*(k/7)*math.sin(2*math.pi*(p-.05*k)); fr.append(m.draw(P,m.wing(P,m.OL,m.FL,lambda k:0,lambda k:-w(k),1),m.wing(P,m.OR,m.FR,lambda k:0,lambda k:.7*w(k),1),m.drone(1.2*math.sin(2*math.pi*p),1.5+1.5*math.sin(2*math.pi*(p+.2)))).rgba())
        else:
            if mod=='war': P['gy']=.8*(.5-.5*math.cos(2*math.pi*(q-2)/16))
            if mod=='shang' and 9.2<q<11.5: P['kd']=1 if 9.9<q<11 else .5
            fr.append(G(P,q,K.diam(q*K.LD/16) if K else None))
    S.add('diam',fr,hold=[48//ND]*ND,loop=True)
    S.K=K; S.G=G; S.st=st; S.mod=mod; return S
if __name__=='__main__':
    from view import sheet; import sys
    for mod in sys.argv[1:]:
        S=dasar(mod); q=S.seq; print(mod,{k:(len(v['frames']),sum(v['geser']),v.get('awal')) for k,v in q.items()})
        a=q['mulai']['frames']; b=q['henti']['frames']; d=q.get('diam',{'frames':[]})['frames']
        sheet([a[int(i*(len(a)-1)/5)] for i in range(6)]+[q['jalan']['frames'][0]]+[b[int(i*(len(b)-1)/6)] for i in range(7)]+[d[i] for i in (0,3,6,8,10,12,15) if d],k=4,cols=7,name='app/d_%s.png'%mod,ground=74)
