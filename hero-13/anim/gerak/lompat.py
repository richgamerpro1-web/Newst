"""Lompat (ancang-ancang, di udara, menapak), berhenti di kaki lain, dan pose melayang Strange."""
from dasar import *
NU=14        # gambar di udara, dipilih menurut kemajuan lompatan
def arms(st,aN,aF):
    o={}
    if 'aN' in st: o['aN']=aN
    if 'aF' in st: o['aF']=aF
    return o
def pose_lompat(mod,m,st):
    H_=mod=='hulk'; G=m.G; k=1.25 if H_ else .74 if mod=='shang' else 1.0; nx,fx_=st['lN'][0],st['lF'][0]; e={}
    J=lambda P,**q:{**P,**q}
    bow=mod=='hawk'
    ax=lambda a,b:arms(st,a,b)
    C=J(st,b=st['b']+5.6*k,bh=st['bh']+6.4*k,**ax((-52,-30),(-8 if not bow else 14,24 if not bow else 82)))
    L=J(st,b=st['b']-1.6*k,bh=st['bh']-2.0*k,**ax((-30,-38),(60 if not bow else 20,96 if not bow else 92)),lN=(nx*.8,G-1,'up1'),lF=(fx_*.8,G-1,'up1'))
    U=J(st,b=st['b']-2.4*k,bh=st['bh']-2.6*k,**ax((-46,-60),(74 if not bow else 24,104 if not bow else 100)),lN=(nx*.55-3.5,G-6*k,'down'),lF=(fx_*.5-1.5,G-3.6*k,'down'))
    A_=J(st,b=st['b']-1.4*k,bh=st['bh']-1.6*k,**ax((-78,-64),(86 if not bow else 22,98 if not bow else 104)),lN=(nx*.4-1.0,G-9.0*k,'down'),lF=(fx_*.5+2.8,G-11.0*k,'down'))
    D=J(st,b=st['b']-1.8*k,bh=st['bh']-1.6*k,**ax((-104,-112),(98 if not bow else 26,116 if not bow else 100)),lN=(nx*.75,G-3.0,'down'),lF=(fx_*.8+.8,G-5.0*k,'down'))
    T=J(st,b=st['b']+1.6*k,bh=st['bh']+.8*k,**ax((-92,-92),(88 if not bow else 22,96 if not bow else 92)))
    Q=J(st,b=st['b']+7.0*k,bh=st['bh']+8.0*k,**ax((-20,16),(30 if not bow else 6,66 if not bow else 76)))
    X=J(st,b=st['b']-1.0,bh=st['bh']-1.0,**ax((st['aN'][0]+8,st['aN'][1]-6) if 'aN' in st else None,(st['aF'][0]-6,st['aF'][1]+6) if 'aF' in st else None))
    if mod=='panther':
        for P,l in ((C,3.0),(L,2.6),(U,2.2),(A_,1.6),(D,.6),(T,1.0),(Q,2.6)): P['lean']=l
    if mod=='iron':
        for P,l in ((C,1.6),(L,.8),(U,.8),(A_,.4),(D,-.2),(T,.4),(Q,1.6)): P['ln']=l
    if mod=='widow':
        for P,a,b_,hv in ((C,-70,40,-.6),(L,-40,58,-1.2),(U,-66,66,-1.4),(A_,-84,72,.2),(D,-100,84,1.8),(T,-90,80,1.6),(Q,-30,52,-1.2)): P['rN']=a; P['rF']=b_; P['hv']=hv
        for P,x in ((U,-1.4),(A_,-.6),(D,.2)): P['hx']=x
    if mod=='scarlet':
        for P,hv,sk,cy in ((C,-.6,0,5.4),(L,-1.0,-.6,-1.5),(U,-1.4,-1.4,-2.4),(A_,.2,-.6,-1.4),(D,1.8,.8,-1.8),(T,1.6,.6,1.4),(Q,-1.2,0,7.0)): P['hv']=hv; P['sk']=sk; P['cy']=cy
    if mod=='cap':
        for P,sx,sy in ((C,1.0,6.4),(L,.5,-3.0),(U,1.5,-4.0),(A_,2.2,-3.6),(D,1.6,-4.4),(T,.6,1.0),(Q,.8,8.2)): P['sx']=sx; P['sy']=sy
    if mod=='hawk':
        for P,hx,hy,tl,fl in ((C,-1.0,6.2,1.0,.10),(L,.4,-2.2,-1.0,.22),(U,.8,-3.4,-2.2,.36),(A_,.4,-2.2,-1.0,.55),(D,0,-2.8,1.8,.80),(T,-.2,1.0,1.6,.92),(Q,-.6,7.8,-1.4,1.10),(X,0,0,0,1.3)): P['hx']=hx; P['hy']=hy; P['tl']=tl; P['fl']=fl; P['bq']=P['b']
    if mod=='shang':       # menoleh ke arah lompatan; cincin apinya menyusul badan
        for P,hd,ry,ut in ((C,.8,-1.6,1),(L,1,2.4,1),(U,1,3.0,1),(A_,1,.6,1),(D,1,-2.6,1),(T,1,-3.0,1),(Q,.9,2.2,1),(X,.3,.8,.4)): P['hd']=hd; P['ry']=ry; P['ut']=ut; P['li']=.9*ut
    if mod=='thor':
        for P,sw in ((C,66),(L,40),(U,30),(A_,52),(D,74),(T,66),(Q,44)): P['sw']=sw; P['bf']=P['b']
    return dict(C=C,L=L,U=U,A=A_,D=D,T=T,Q=Q,X=X)
def lompat(S):
    m=S.m; mod=S.mod; st=S.st; P=pose_lompat(mod,m,st); H_=mod=='hulk'; na=8 if H_ else 6; nt=18 if H_ else 15
    anc=lambda t:tanah(m,track([(0,st,None),(na-1.4,P['C'],ease),(na,P['L'],lambda u:u)],t))
    ud=lambda q:track([(0,P['L'],None),(.16,P['U'],lambda u:u),(.50,P['A'],ease),(.86,P['D'],ease),(1.0,P['D'],None)],q)
    tp=lambda t:tanah(m,track([(0,P['T'],None),(3.2,P['Q'],ease),(5.0,{**P['Q'],'b':P['Q']['b']-.6,'bh':P['Q']['bh']+.2},ease),(10.5 if not H_ else 13,P['X'],ease),(nt,st,ease)],t))
    cape=None
    if S.K:
        K=S.K; tot=na+NU+nt; U_=16/S.NF         # satuan simulasi per gambar
        def Pq(q): 
            f=q/U_; return anc(f) if f<=na else ud((f-na)/NU) if f<=na+NU else tp(f-na-NU)
        def vy(f):
            if f<na or f>na+NU: return 0
            return -1+2*(f-na)/NU       # - naik, + turun
        def w(i,k,q):
            f=q/U_; v=vy(f); return -3.6*K.SP[i]['wf']*(k/8)*(1 if na<=f<=na+NU else .25)+2.0*math.sin(.8*q-.6*k)*(k/8),(-16*max(0,v)+6*max(0,-v))*(k/8)
        Z=dense(K.SP,lambda i,q:K.anc(i,Pq(q)),w,tot*U_+1,init=K.diam(0) ,floor=72,mingap=K.mg)
        cape=lambda f:mixstr(samp(Z,f*U_),K.diam(0),ease((f-na-NU-nt*.45)/(nt*.55)) if f>na+NU+nt*.45 else 0)
    G=S.G; al=fase(0,(na+NU+nt)*16/S.NF); g=lambda P_,f:G(P_,al(f*16/S.NF),cape(f) if cape else None)
    S.add('ancang',[g(anc(t),t) for t in range(1,na+1)]); S.add('udara',[g(ud(i/(NU-1)),na+i*NU/(NU-1)) for i in range(NU)],utuh=True); S.add('tapak',[g(tp(t),na+NU+t) for t in range(nt+1)])
def stop2(m,st,u,k=1.5,lift=3.0):
    """berhenti saat kaki jauh di depan: kaki jauh menancap, kaki dekat menyusul ke tempat diamnya, badan condong lalu tegak"""
    G=m.G; W=m.walkP(.5); D=W['lF'][0]-st['lF'][0]; s=D*(1-(1-u)**k); P=mixpose(W,st,ease(min(1,u*1.05))); dip=math.sin(math.pi*min(1,u*1.1))
    P['b']=P.get('b',0)+1.6*dip; P['bh']=P.get('bh',0)+2.0*dip
    for q in ('ln','lean'):
        if q in P: P[q]=P[q]+1.4*math.sin(math.pi*min(1,u*1.25))
    P['lF']=(W['lF'][0]-s,G,W['lF'][2] if u<.08 else 'flat'); X0,X1=W['lN'][0],D+st['lN'][0]; q=ease(min(1,u/.78)); up=math.sin(math.pi*min(1,u/.78))**.8; y0=W['lN'][1]
    P['lN']=(X0+(X1-X0)*q-s,(y0+(G-y0)*min(1,u/.3) if u<.78 else G)-(lift*up if u<.78 else 0),W['lN'][2] if u<.06 else 'down' if u<.42 else 'up1' if u<.58 else 'flat'); return tanah(m,P)
def henti2(S):
    m=S.m; st=S.st; v=m.g.dist/16; D=m.walkP(.5)['lF'][0]-st['lF'][0]; T=max(7.0,D*1.5/v); Ts=14 if S.K else 7; tn=tenang(st); n=int(round(T*S.NF/16)); ns=int(round(Ts*S.NF/16)); K=S.K
    Ps=[m.walkP(.5)]+[stop2(m,st,(i+1)/n) for i in range(n)]; g=roots(m,Ps,lambda i:'lF'); awal=g[0]; Ps=Ps[1:]+[tn((i+1)/ns) for i in range(ns)]; g=g[1:]+[0]*ns
    if K:
        Pt=lambda q:stop2(m,st,min(1,q/T)) if q<=T else tn(min(1,(q-T)/Ts))
        def w(i,k,q):
            u=min(1,q/T); a=(1-u)**1.4; x,y=K.ww(i,k,q+8); return x*a+4.6*K.SP[i]['wf']*math.exp(-((q-T*.72)/2.6)**2)*(k/8),y*a
        Z=dense(K.SP,lambda i,q:K.anc(i,Pt(q)),w,T+Ts,init=K.jalan(8),floor=72,mingap=K.mg); cp=lambda t:mixstr(samp(Z,t),K.diam(0),ease((t-T)/Ts) if t>T else 0)
    fr=[]; ah=fase(8,8+len(Ps)*16/S.NF)
    for i,P in enumerate(Ps):
        t=(i+1)*16/S.NF
        if S.mod=='falcon': fr.append(m.draw(P,*falconwing(m,P,(t+8)/16,1-ease(t/(T+2)))).rgba())
        else: fr.append(S.G(P,ah(t+8),cp(t) if K else None))
    S.add('henti2',fr,g,awal=awal)
if __name__=='__main__':
    from view import sheet; import sys
    for mod in sys.argv[1:]:
        S=dasar(mod); henti2(S); q=S.seq
        if mod not in('vision','falcon','strange','war'): lompat(S)
        print(mod,{k:(len(v['frames']),sum(v['geser'])) for k,v in q.items() if k in('henti','henti2','ancang','udara','tapak')},'lebar siklus',sum(q['jalan']['geser']),'setengah',sum(q['jalan']['geser'][:S.NF//2]))
        pk=lambda L,n:[L[int(round(i*(len(L)-1)/(n-1)))] for i in range(n)]
        fr=pk(q['henti2']['frames'],6)
        if 'udara' in q: fr=pk(q['ancang']['frames'],3)+pk(q['udara']['frames'],5)+pk(q['tapak']['frames'],5)+[fr[0],fr[1],fr[2]]
        sheet(fr,k=3,cols=8 if 'udara' in q else 6,name='app/l_%s.png'%mod,ground=74)
