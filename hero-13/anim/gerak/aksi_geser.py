"""Gerakan hero untuk Mode Swipe (30 gambar/detik). Kartu, perisai yang terbang jauh, jaring, dan petirnya digambar aplikasi karena
jaraknya mengikuti layar; di sini hanya badannya. Letak yang disimpan per gambar = titik yang memegang benda itu, terhadap titik pijak:
pusat perisai, tangan Spider-Man, ujung pedang Thor, dan tangan War Machine.

cap   lempar   melompat masuk, melempar, menunggu, menangkap, melompat keluar
cap   perisai  3 gambar perisai memipih, lalu 12 gambar cakram berputar (titik pijak = pusatnya)
spider tarik   mendarat, menembakkan jaring, dua kali menyentak, melompat keluar
thor  petir    datang di dalam kilat, mengacungkan pedang, lenyap di dalam kilat
war   dorong   terbang masuk, menahan kartu, lalu mendorong
"""
from aksi import *
def titik(S,o,x,y): LETAK[id(o)]=(rnd(x)-rnd(S.m.CX),rnd(y)-74); return o
def cap_geser(S):
    import aksi_cap as C
    m=S.m; st=S.st; T=48; TD,TL,TT,TO=7,10,35,39; kuda=dict(lN=(-11.0,71,'flat'),lF=(9.4,71,'flat')); turun=dict(b=-2.2,bh=-2.6,ln=1.4,tw=.8,aN=(4,44),aF=(-36,18))
    K=[(0,pose(st,**turun,lN=(-3.0,61,'down'),lF=(7.0,57,'down')),None),(4,pose(st,**turun,lN=(-8.0,66,'down'),lF=(8.4,63,'down')),ease),(TD-.6,pose(st,**{**turun,'b':-.6,'bh':-.8},lN=(-10.6,71,'flat'),lF=(8.8,71,'flat')),ease),(TD+1,pose(st,b=5.6,bh=6.4,ln=-1.6,tw=1.0,aN=(0,40),aF=(-36,16),**kuda),cepat),
       (TL,pose(st,b=2.8,bh=2.6,ln=3.0,tw=-1.0,aN=(-66,-44),aF=(112,118),**kuda),cepat),(TL+3,pose(st,b=3.8,bh=4.0,ln=3.2,tw=-1.0,aN=(-72,-52),aF=(92,78),**kuda),cepat),(TL+7,pose(st,b=4.6,bh=5.2,ln=1.6,tw=-.6,aN=(-40,-6),aF=(56,84),**kuda),ease),(22,pose(st,b=2.6,bh=2.2,ln=.4,tw=-.2,aN=(-34,-8),aF=(34,76),**kuda),ease),
       (27,pose(st,b=3.6,bh=3.6,ln=.2,tw=0,aN=(-30,0),aF=(38,86),**kuda),ease),(31,pose(st,b=2.2,bh=1.4,ln=.8,tw=-.2,aN=(-44,-20),aF=(84,112),**kuda),ease),(TT,pose(st,b=2.8,bh=2.4,ln=1.2,tw=-.2,aN=(-44,-18),aF=(92,108),**kuda),ease),(TT+2.4,pose(st,b=6.4,bh=7.4,ln=-1.4,tw=.4,aN=(-20,20),aF=(40,70),**kuda),cepat),
       (TO,pose(st,b=4.4,bh=5.0,ln=-1.0,tw=.2,aN=(-40,-10),aF=(34,62),lN=(-10.4,71,'up1'),lF=(9.0,71,'up1')),ease),(TO+2,pose(st,b=-2.0,bh=-2.4,ln=-1.2,aN=(-58,-40),aF=(50,86),lN=(-6.0,70,'down'),lF=(8.0,66,'down')),cepat),(T-1,pose(st,b=-1.6,bh=-1.6,ln=-1.8,aN=(-64,-50),aF=(46,84),lN=(0,61,'down'),lF=(11.0,56,'down')),ease)]
    dy=lambda t:lompat_y(t,-4,TD,17)+lompat_y(t,TO,T+4,22)
    deb=fx.Puffs([(TD,42,72,-1.8,.3,2.4,12),(TD,62,72,1.8,.3,2.4,12),(TL,64,72,1.3,.3,2.0,11),(TT+1,56,72,1.4,.3,2.0,10),(TO,44,72,-1.4,.3,2.2,11),(TO,60,72,1.4,.3,2.2,11)],DEBU); fr=[]
    for t in range(T):
        P=track(K,t); Y=dy(t); P=tanah(m,P) if abs(Y)<.01 else P; un={}; ov={}; Q=C.genggam(P); lepas=TL<=t<TT; f,_,_=C.gambar_cap(Q,sh={} if lepas else None); x,y=C.pusat_perisai(P); y+=Y
        if 8<=t<=TL: pita(un,lambda q:(lambda a:(a[0],a[1]+dy(q)))(C.pusat_perisai(track(K,q))),t,3,[(-5,C.MT),(-3,PUTIH),(0,C.BR),(3,PUTIH),(5,C.MT)],150)
        if TT<=t<TT+4: q=t-TT; kilat(ov,x+4,y,[8,6,4,2][q],PUTIH); lingkar(un,x,y,8+3*q,A(PUTIH,205-46*q),1)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        fr.append(titik(S,stage(f,un,ov,0,Y),x,y))
    S.add('lempar',fr,saat=dict(mendarat=TD,lepas=TL,tangkap=TT,lompat=TO)); fr=[]
    for i in range(15):
        o={}; k=[.0,.4,.8][i] if i<3 else 1; C.cakram(o,m.CX,74,6+4.6*k,10-6.4*k,0,(i-3)*5*math.pi/12); fr.append(titik(S,stage(None,None,o),m.CX,74))
    S.add('perisai',fr)
def spider_geser(S):
    m=S.m; st=S.st; T=32; TD,TB,TR,TO=5,7,21,24; kuda=dict(lN=(-10.4,71,'flat'),lF=(9.6,71,'flat')); tahan=dict(lN=(-7.0,71,'flat'),lF=(12.4,70.4,'heel'))
    K=[(0,pose(st,b=-2,bh=-2.4,ln=1.4,aN=(-64,-34),aF=(66,98),lN=(-6.0,60,'down'),lF=(6.6,55,'down')),None),(3,pose(st,b=-1.4,bh=-1.6,ln=1.0,aN=(-70,-60),aF=(70,96),lN=(-9.0,66,'down'),lF=(9.0,64,'down')),ease),(TD-.4,pose(st,b=1.0,bh=.8,ln=1.0,aN=(-60,-30),aF=(60,80),**kuda),ease),
       (TD+1,pose(st,b=7.0,bh=8.0,ln=1.4,aN=(-20,40),aF=(40,60),**kuda),cepat),(TB,pose(st,b=4.2,bh=4.4,ln=1.8,tw=-1,aN=(116,124),aF=(-34,6),**kuda),cepat),(9,pose(st,b=4.4,bh=4.8,ln=1.4,tw=-.6,aN=(110,120),aF=(104,116),**kuda),ease),
       (13,pose(st,b=6.0,bh=6.8,ln=-3.4,tw=.4,aN=(34,112),aF=(30,106),**tahan),cepat),(15,pose(st,b=5.2,bh=5.6,ln=-2.0,tw=0,aN=(82,116),aF=(30,108),**tahan),ease),(TR-1,pose(st,b=6.8,bh=7.8,ln=-5.0,tw=.8,aN=(4,104),aF=(0,98),**tahan),cepat),
       (TR+1,pose(st,b=6.2,bh=7.0,ln=-3.2,tw=.4,aN=(-40,10),aF=(20,70),lN=(-8.0,71,'flat'),lF=(10.4,71,'flat')),ease),(TO,pose(st,b=6.8,bh=7.6,ln=.4,aN=(-56,-30),aF=(-10,30),lN=(-8.0,71,'up1'),lF=(9.0,71,'up1')),ease),(TO+2,pose(st,b=-2.4,bh=-3.0,ln=-1.0,aN=(-90,-110),aF=(84,110),lN=(-6.0,69,'down'),lF=(6.0,65,'down')),cepat),
       (T-1,pose(st,b=-1.8,bh=-2.0,ln=-1.8,aN=(-104,-124),aF=(92,120),lN=(0,58,'down'),lF=(10.6,53,'down')),ease)]
    dy=lambda t:lompat_y(t,-4,TD,18)+lompat_y(t,TO,T+4,24); deb=fx.Puffs([(TD,40,72,-1.8,.3,2.2,11),(TD,60,72,1.8,.3,2.2,11),(12,60,72,1.5,.3,2.0,10),(18,60,72,1.7,.3,2.2,11),(TO,42,72,-1.4,.3,2.0,10),(TO,58,72,1.4,.3,2.0,10)],DEBU); fr=[]
    for t in range(T):
        P=track(K,t); Y=dy(t); P=tanah(m,P) if abs(Y)<.01 else P; un={}; ov={}; b=rnd(P['b']); _,w=m.armN.joints((44.4+P['ln']-.7*P['tw'],45.0+b),*P['aN']); a=math.radians(P['aN'][1]); x,y=w[0]+math.sin(a)*3,w[1]+math.cos(a)*3+Y
        if t in(TB,TB+1): kilat(ov,x+1,y-1,[4,2][t-TB],PUTIH)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        fr.append(titik(S,stage(m.draw(P),un,ov,0,Y),x,y))
    S.add('tarik',fr,saat=dict(mendarat=TD,tembak=TB,lepas=TR,lompat=TO))
def thor_geser(S):
    from aksi_thor import gambar_thor,putaran,listrik,ujung,tgn,CY,CB,CD
    m=S.m; st=S.st; T=27; TA,TS,TP=1,3,22; kuda=dict(lN=(-10.6,71,'flat'),lF=(9.6,71,'flat')); tuding=dict(b=2.4,bh=2.0,bf=2.2,ln=2.8,aN=(128,138),sw=142,**kuda)
    K=[(0,pose(st,b=5.0,bh=6.0,bf=5,ln=.6,aN=(70,90),sw=110,**kuda),None),(TS,pose(st,**tuding),cepat),(TS+2,pose(st,**{**tuding,'ln':1.2,'b':3.2,'bh':3.4,'aN':(122,134)}),ease),(14,pose(st,**{**tuding,'ln':2.0,'b':2.8,'bh':2.6}),ease),(19,pose(st,b=1.6,bh=1.4,bf=1.4,ln=.4,aN=(60,70),sw=96,**kuda),ease),(T-1,pose(st,b=2.4,bh=2.6,bf=2.0,ln=0,aN=(20,30),sw=66,**kuda),ease)]
    Pt=lambda t:track(K,t); C=S.kain(Pt,T,angin=lambda i,k,t:(-9.0*(k/8)*math.exp(-((t-3)/4)**2)-3.0*(k/8),-9.0*(k/8)*math.exp(-((t-1)/3)**2)-6.0*(k/8)*max(0,(t-19)/6)),akhir=0); fr=[]
    def kolom(un,ov,q,n,x):
        """kilat setinggi layar yang membawa badannya: inti putih yang menipis"""
        k=(1-q/n)**.8; w=11*k
        for X in range(-13,14):
            r=abs(X)/max(w,.4)
            if r<=1:
                for Y in range(-70,73):
                    if (X*3+Y+q)%5 or r<.7: (ov if q<2 else un)[(rnd(x)+X,Y)]=A(PUTIH if r<.42 else CY if r<.78 else CB,245*k)
        for i in range(3): fx.drawbolt(ov if q<3 else un,fx.bolt(x+(i-1)*7,-70,x+(i-1)*11,72,q*5+i,5),A(PUTIH if i==1 else CY,255*k),A(CB,120*k))
        fx.shock(un,x,72,8+7*q,CY,235*k); fx.shock(un,x,72,5+4.4*q,PUTIH,235*k)
    deb=fx.Puffs([(1,38,72,-2.2,.3,2.6,13),(1,70,72,2.2,.3,2.6,13),(2,46,72,-1.4,.5,2.0,12),(2,62,72,1.4,.5,2.0,12)],DEBU)
    for t in range(T):
        P=tanah(m,Pt(t)); un={}; ov={}; f,tg=gambar_thor(P,m.cloth(C(t),thorshade(m,putaran(t,T,S.k)))); kp=ujung(tg,P['sw'],15); badan=TA<=t<TP+2
        if t<7: kolom(un,ov,t,7,53)
        if TP<=t: kolom(un,ov,max(0,t-TP),5,53)
        if badan:
            un={**m.WISP.at(putaran(t,T,S.k)),**un}; listrik(ov,*ujung(tg,P['sw'],9),7,t,2,5)
            if TS<=t<15: kilat(ov,*kp,int(6+3*math.sin(t*2.1)),CY)
            if TS<=t<TS+7: q=t-TS; lingkar(un,kp[0],kp[1],4+4*q,A(CY,225-32*q),2 if q<2 else 1)
        for z,c in deb.at(t).items(): un.setdefault(z,c)
        fr.append(titik(S,stage(f if badan else None,un,ov),*kp))
    S.add('petir',fr,saat=dict(sambar=TS,pergi=TP))
def war_geser(S):
    m=S.m; T=24; TK=7; terbang=dict(m.K4,b=-10,bh=-10.4,gy=-10,gx=0,hx=0)
    F0=pose(terbang,ln=11.0,aN=(30,84),aF=(26,80),lN=(-18.0,53.0,'down'),lF=(-12.6,56.0,'down')); KN=pose(terbang,ln=5.4,b=-9.4,bh=-9.2,aN=(44,118),aF=(38,114),lN=(-13.0,58.0,'down'),lF=(-7.4,60.4,'down')); DR=pose(terbang,ln=9.4,aN=(88,91),aF=(84,90),lN=(-18.4,54.0,'down'),lF=(-13.0,57.0,'down'))
    K=[(0,F0,None),(4,pose(F0,ln=10.0,aN=(70,92),aF=(64,90)),ease),(TK,pose(DR,ln=8.0),ease),(TK+1.6,KN,cepat),(12,DR,ease),(T-1,pose(DR,ln=10.2,lN=(-19.4,52.6,'down'),lF=(-14.0,55.6,'down')),ease)]; fr=[]
    asap=fx.Puffs([(TK+i*1.5,26+3*(i%3),58+(i*5)%9,-2.6,.2,2.2,9) for i in range(9)],DEBU)
    for t in range(T):
        P=track(K,t); g=.7*math.sin(t*.8); P={**P,'b':P['b']+g,'bh':P['bh']+g*.8,'gy':P['gy']+g}; L=8+4*ease((t-TK)/4) if t>TK else 9; o={}; un={}; ov={}
        for (x,y,_),off,an in ((P['lF'],m.OXF,-58),(P['lN'],m.OXN,-62)): a=math.radians(an); m.flame(o,(m.CX+off+x+.6+math.sin(a)*1.5,y+1+math.cos(a)*1.5),an+2*math.sin(t*1.3),L+1.2*math.sin(t*1.9+off),t,w0=2.6)
        b=rnd(P['b']); _,w=m.armF.joints((57.2+P['ln']*.85+.5*P['tw'],46+b),*P['aF']); a=math.radians(P['aF'][1]); x,y=w[0]+math.sin(a)*4,w[1]+math.cos(a)*4
        if TK<=t<TK+4: q=t-TK; kilat(ov,x+1,y,[9,7,5,3][q],AI); lingkar(un,x+1,y,4+4*q,A(AI,225-50*q),1,None,200,1.5)
        for z,c in asap.at(t,None).items(): un.setdefault(z,c)
        fr.append(titik(S,stage(m.draw(P,o),un,ov),x,y))
    S.add('dorong',fr,saat=dict(kena=TK))
GESER={'cap':cap_geser,'spider':spider_geser,'thor':thor_geser,'war':war_geser}
def buat(mod): S=Aksi(mod); GESER[mod](S); return S
if __name__=='__main__':
    import sys
    for mod in sys.argv[1:] or GESER:
        S=buat(mod)
        for k,v in S.seq.items(): lihat(S,k,None,k=3,cols=12 if k!='perisai' else 15,out='g_%s_%s.png'%(mod,k)); print(k,v.get('saat'),[LETAK[id(f)] for f in v['frames']][::4])
