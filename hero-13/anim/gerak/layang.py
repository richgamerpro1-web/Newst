"""Melayang di udara (putaran 32..36 gambar): sprite asli + api, kepakan, jubah, dan cincin yang hidup."""
from udara import *
def sayap(px,L,R,span,f,dy):
    """geser kolom di luar badan naik-turun; d = 0 di badan .. 1 di ujung"""
    o={}
    for (x,y),c in px.items():
        d=min(1.15,max(0,(L-x)/span,(x-R)/span)); o[(x,y+dy+rnd(f(d)))]=c
    return o
def vision_layang(S):
    m=S.m; N=36; fr=[]
    for i in range(N):
        a=2*math.pi*i/N; fr.append(ORIGf(m,sayap(m.ORIG,47,62,12,lambda d:1.9*d**1.2*math.sin(a)+1.0*d**2*math.sin(2*a),-15)))
    S.add('layang',fr,loop=True)
def falcon_layang(S):
    m=S.m; N=36; fr=[]
    for i in range(N):
        a=2*math.pi*i/N; f=Frame(m.h); f.put(m.drone(1.5*math.sin(a),max(-15,-14+1.6*math.sin(2*a)))); f.put(falcon_air(m,-14,3.0*math.sin(a)+1.1*math.sin(2*a))); fr.append(f.rgba())
    S.add('layang',fr,loop=True)
def strange_layang(S):
    m=S.m; N=36; fr=[]; per=2*math.pi/.9
    for i in range(N):
        a=2*math.pi*i/N; o={}; k1=2.1*math.sin(a); k2=1.2*math.sin(2*a)
        for (x,y),c in m.ORIG.items():
            d=max(0,(40-x)/17,(x-69)/17); d=min(1.15,d); o[(x,y-14+rnd(k1*d**1.2+k2*d**2))]=c
        fr.append(compose(m.ring(per*i/N,-14,1),ORIGf(m,o)))
    S.add('layang',fr,loop=True)
def war_layang(S): S.add('layang',[war_terbang(S.m,i,-12,-22) for i in range(WAR_N)],loop=True)
if __name__=='__main__':
    from view import sheet
    al=[]
    for mod in ('vision','falcon','strange','war'):
        S=dasar(mod); globals()[mod+'_layang'](S); f=S.seq['layang']['frames']; globals()[mod+'_turun'](S); t=S.seq['turun']['frames']; al=[t[0]]+[f[int(i*len(f)/8)] for i in range(8)]+[t[8]]
        sheet(al,k=3,cols=10,name='app/y_%s.png'%mod,ground=74)
