from rig import *
def simcape(specs,anchor,wind,T,n=9,warm=0,sub=6,grav=0.42,drag=0.085,init=None,floor=None,iters=10,mingap=0.35,bend=0.10):
    """Simulasi jubah: specs=list tali; anchor(i,t)->(x,y) ; seg(i,t) lewat specs[i]['seg'](t) ; wind(i,k,t)->(wx,wy). Hasil[t][i]=node"""
    M=len(specs); P=[];Q=[]
    for i in range(M):
        a=anchor(i,-warm); s=specs[i]['seg'](-warm); d=specs[i].get('dir',(0,1))
        P.append([[a[0]+d[0]*s*k,a[1]+d[1]*s*k] for k in range(n)] if init is None else [list(q) for q in init[i]])
    Q=[[p[:] for p in s] for s in P]; out=[]; h=1.0/sub
    for step in range(-warm*sub,T*sub):
        t=step/sub; gr=grav(t) if callable(grav) else grav; dr=drag(t) if callable(drag) else drag
        for i in range(M):
            a=anchor(i,t); s=specs[i]['seg'](t); p,q=P[i],Q[i]
            for k in range(1,n):
                vx,vy=p[k][0]-q[k][0],p[k][1]-q[k][1]; wx,wy=wind(i,k,t); f=1-dr/sub*2.2
                nx=p[k][0]+vx*f+wx*dr*h*h; ny=p[k][1]+vy*f+(gr+wy*dr)*h*h
                q[k]=p[k][:]; p[k]=[nx,ny]
            p[0]=[a[0],a[1]]
            for _ in range(iters):
                for k in range(1,n):
                    dx,dy=p[k][0]-p[k-1][0],p[k][1]-p[k-1][1]; d=math.hypot(dx,dy) or 1e-6; e=(d-s)/d
                    if k==1: p[k][0]-=dx*e; p[k][1]-=dy*e
                    else: p[k][0]-=dx*e*.5; p[k][1]-=dy*e*.5; p[k-1][0]+=dx*e*.5; p[k-1][1]+=dy*e*.5
            for k in range(1,n-1):      # kekakuan lentur kain
                p[k][0]+=bend*((p[k-1][0]+p[k+1][0])*.5-p[k][0]); p[k][1]+=bend*((p[k-1][1]+p[k+1][1])*.5-p[k][1])
            if floor is not None:
                for k in range(1,n): p[k][1]=min(p[k][1],floor)
        # kain: tali bertetangga tidak boleh terlalu jauh / saling menyilang
        for k in range(1,n):
            for i in range(M-1):
                a,b=P[i][k],P[i+1][k]; dx=b[0]-a[0]; mx=specs[i].get('gap',6.0)
                mn=0.35+(mingap-0.35)*(k/(n-1))
                if dx<mn: c=(mn-dx)*.5; a[0]-=c*.7; b[0]+=c*.7
                elif dx>mx: c=(dx-mx)*.5; a[0]+=c*.5; b[0]-=c*.5
        if step>=0 and step%sub==0: out.append([[tuple(q) for q in s] for s in P])
    return out
# ---------- jubah berbasis sudut: tiap ruas berayun seperti pegas teredam (jatuh pelan, sedikit lewat, lalu diam), ujung kain telat
def angs(st):
    A=[];S=[]
    for k in range(1,len(st)):
        dx,dy=st[k][0]-st[k-1][0],st[k][1]-st[k-1][1]; A.append(math.atan2(dx,dy)); S.append(math.hypot(dx,dy))
    return A,S
def chain(a,A,S):
    o=[(a[0],a[1])]
    for t,s in zip(A,S): o.append((o[-1][0]+math.sin(t)*s,o[-1][1]+math.cos(t)*s))
    return o
def fall(tau,w=.62,z=.70):
    """1 -> 0 : respon pegas orde dua"""
    if tau<=0: return 1.0
    wd=w*math.sqrt(1-z*z); return math.exp(-z*w*tau)*(math.cos(wd*tau)+z*w/wd*math.sin(wd*tau))
def rest(M,n,spread,L,cx=0.0):
    """jubah diam menggantung, melebar ke bawah"""
    out=[]
    for i in range(M):
        A=[math.radians((-spread+2*spread*i/(M-1)+cx)*(.25+.75*k/(n-1))) for k in range(1,n)]; out.append((A,[L[i]/(n-1)]*(n-1)))
    return out
def drape(init,R,anchor,T,lag=.45,w=.62,z=.70,side=lambda i:0.0):
    I=[angs(s) for s in init]; out=[]
    for t in range(T):
        fr=[]
        for i,((A0,S0),(A1,S1)) in enumerate(zip(I,R)):
            A=[];S=[]
            for k in range(len(A0)):
                f=fall(t-lag*k-side(i),w,z); A.append(A1[k]+(A0[k]-A1[k])*f); S.append(S1[k]+(S0[k]-S1[k])*max(0,fall(t-side(i),.8,.98)))
            fr.append(chain(anchor(i,t),A,S))
        out.append(fr)
    return out

def melt(L,WC,t0,dur):
    """lebur simulasi transisi ke putaran jalan supaya frame terakhirnya persis menyambung ke frame 0 putaran"""
    o=[]
    for t,fr in enumerate(L):
        u=ease((t-t0)/dur) if t>t0 else 0.0; W=WC[(t-len(L))%len(WC)]
        o.append([[(a[0]+(b[0]-a[0])*u,a[1]+(b[1]-a[1])*u) for a,b in zip(s,w)] for s,w in zip(fr,W)])
    return o
