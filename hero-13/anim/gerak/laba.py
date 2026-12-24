"""Spider-Man: menembak jaring, mengayun (pose mengikuti sudut bandul), salto, mendarat. Jaringnya sendiri digambar aplikasi."""
from dasar import *
HAND=(3,1)
def hand_of(m,P):
    """ujung tangan jauh (tempat jaring keluar), koordinat rig"""
    b=rnd(P['b']); _,wr=m.armF.joints((54.0+P['ln']+.5*P['tw'],46+b),*P['aF']); a=math.radians(P['aF'][1]); return wr[0]+math.sin(a)*2.6,wr[1]+math.cos(a)*2.6
AY=21
def P_ayun(q):
    """q -1 (awal, jaring condong ke depan) .. 0 (titik terendah) .. +1 (akhir, badan mendahului jaring)"""
    K=[(-1.0,dict(b=0,bh=.4,ln=3.6,tw=0,aN=(-62,-96),aF=(152,150),lN=(-11.0,64.0,'down'),lF=(-4.0,60.0,'down'),hx=.6)),
       (-.45,dict(b=0,bh=.6,ln=2.6,tw=0,aN=(-70,-98),aF=(153,157),lN=(-10.0,66.0,'down'),lF=(-5.0,65.5,'down'),hx=.5)),
       (0.0,dict(b=0,bh=.2,ln=.6,tw=0,aN=(-58,-80),aF=(154,161),lN=(-6.4,69.0,'down'),lF=(-.6,68.6,'down'),hx=.2)),
       (.5,dict(b=0,bh=-.4,ln=-1.8,tw=0,aN=(-40,-58),aF=(155,165),lN=(3.8,67.0,'down'),lF=(9.4,63.0,'down'),hx=-.3)),
       (1.0,dict(b=0,bh=-.8,ln=-3.4,tw=0,aN=(-30,-40),aF=(155,168),lN=(9.6,61.0,'down'),lF=(13.0,56.0,'down'),hx=-.6))]
    if q<=K[0][0]: return dict(K[0][1])
    for (a,x),(b,y) in zip(K,K[1:]):
        if q<=b: return mixpose(x,y,ease((q-a)/(b-a))*.5+.5*(q-a)/(b-a))
    return dict(K[-1][1])
def spider_udara(S):
    m=S.m; st=S.st; k=m.MS/FT
    # -- tembak: rebah sedikit, lengan jauh menyapu ke atas
    K=[(0,st,None),(3,{**st,'b':2.0,'bh':2.6,'aF':(-10,40),'aN':(-20,20)},ease),(7,{**st,'b':3.0,'bh':3.2,'ln':-.6,'aF':(120,166),'aN':(-34,-20)},ease),(10,{**st,'b':2.6,'bh':2.6,'ln':-.4,'aF':(150,158),'aN':(-40,-40)},ease),(12,{**st,'b':3.4,'bh':3.6,'ln':.6,'aF':(150,154),'aN':(-44,-56)},ease)]
    fr=[];hd=[]
    for t in range(1,13): P=tanah(m,track(K,t)); fr.append(m.draw(P).rgba()); hd.append(hand_of(m,P))
    S.add('tembak',fr,tangan=hd,saat=dict(keluar=7))
    # -- ayun: tangan dikunci di satu titik
    fr=[];hd=[]
    for i in range(AY):
        P=P_ayun(-1+2*i/(AY-1)); fr.append(m.draw(P).rgba()); hd.append(hand_of(m,P))
    S.add('ayun',fr,tangan=hd)
    # -- salto: menekuk jadi bola, berputar 90 derajat tepat (piksel utuh), lalu membuka
    A=P_ayun(.8); tuck=dict(b=2,bh=4.0,ln=1.8,tw=0,aN=(38,62),aF=(18,48),lN=(2.6,64.0,'down'),lF=(5.6,62.0,'down'),hx=.8); op=dict(b=0,bh=0,ln=0,tw=0,aN=(-96,-116),aF=(94,110),lN=(-1.0,64,'down'),lF=(6.8,60.0,'down'),hx=0); siap={**m.A2,'b':0,'bh':-.4,'lN':(-3.4,69,'down'),'lF':(5.2,67.5,'down')}
    fr=[m.draw(mixpose(A,tuck,ease(t/5))).rgba() for t in range(1,5)]; ball=m.draw(tuck).rgba(); ys,xs=np.where(ball[...,3]>0); cx,cy=(xs.min()+xs.max()+1)//2,(ys.min()+ys.max()+1)//2
    for r in range(4):
        R_=24; box=np.zeros((2*R_,2*R_,4),np.uint8); src=ball[cy-R_:cy+R_,cx-R_:cx+R_]; box[:src.shape[0],:src.shape[1]]=src; rot=np.rot90(box,-r); o=np.zeros_like(ball); o[cy-R_:cy-R_+2*R_,cx-R_:cx+R_]=rot[:o[cy-R_:cy+R_].shape[0]]; fr+= [o,o]
    fr.append(ball); fr+=[m.draw(mixpose(tuck,op,ease(t/6))).rgba() for t in range(1,7)]+[m.draw(mixpose(op,siap,ease(t/6))).rgba() for t in range(1,7)]
    S.add('salto',fr)
    # -- jatuh: diputar bolak-balik selama di udara; badan condong & tangan mencari pijakan
    S.add('jatuh',[m.draw({**siap,'aN':(-118+7*math.sin(2*math.pi*i/8),-138+12*math.sin(2*math.pi*i/8-.6)),'aF':(114-7*math.sin(2*math.pi*i/8+.5),134-12*math.sin(2*math.pi*i/8)),'lN':(-3.4+.8*math.sin(2*math.pi*i/8),69,'down')}).rgba() for i in range(8)],loop=True,hold=[2]*8)
    # -- mendarat: telapak menyentuh -> jongkok -> berdiri
    n=int(round((m.T0-6)*k)); S.add('darat',[m.draw(tanah(m,track(m.LAND,6+i/k))).rgba() for i in range(n+1)])
if __name__=='__main__':
    from view import sheet
    S=dasar('spider'); spider_udara(S); q=S.seq; print({k:len(v['frames']) for k,v in q.items()})
    sheet(q['tembak']['frames'][::2]+q['ayun']['frames'][::2]+q['salto']['frames'][::2]+q['jatuh']['frames'][::3]+q['darat']['frames'][::2],k=4,cols=10,name='app/u_spider.png',ground=74)
    print([tuple(round(a,1) for a in h) for h in q['ayun']['tangan']][::4])
