"""Gerakan untuk main bareng: tendang = menendang bola; joget = empat ketukan (15 gambar per ketukan) lalu kembali diam; sorak = dua loncatan
gembira dengan tangan terangkat; geli = menggeliat saat diusap. Badan, warna, dan senjatanya digambar rig hero itu sendiri; tidak ada yang diubah."""
from aksi import *
KETUK=15
def titik(m,mod,P,b,aN):
    """Hawkeye: arah lengan dekat -> titik tangannya"""
    _,w=ujung_lengan((48.8-.4*P['tw'],49+b),6.2,6.4,*aN); return w
def ujung_lengan(s,l1,l2,a,c):
    a,c=math.radians(a),math.radians(c); e=(s[0]+l1*math.sin(a),s[1]+l1*math.cos(a)); return e,(e[0]+l2*math.sin(c),e[1]+l2*math.cos(c))
class Badan:
    """satu cara menyusun pose dan menggambarnya untuk semua hero"""
    def __init__(s,S):
        s.S=S; s.m=m=S.m; s.mod=S.mod; s.st=dict(S.st); s.st.setdefault('ln',0)
        if s.mod=='scarlet': s.st.update(m=0,aN=(101,101))
        if s.mod=='hawk': s.st.update(hd=(54.5,61))
        s.mulai=[(0,s.st,None)]
        if s.mod=='scarlet': s.mulai.append((1,pose(s.st,m=1),lin))
    def akhir(s,T): return ([(T-2,pose(s.st,m=1),ease)] if s.mod=='scarlet' else [])+[(T-1,s.st,lin if s.mod=='scarlet' else ease)]
    def p(s,b=0,bh=None,ln=0,tw=0,N=None,F=None,kN=None,kF=None,rambut=0):
        """pose dari pose diam. b/bh/ln = tambahan; N/F = (lengan atas, lengan bawah) dalam derajat; kN/kF = (geser x, tinggi, telapak)"""
        st,mod=s.st,s.mod; q=pose(st); bh=b if bh is None else bh; q['b']=st['b']+b; q['bh']=st['bh']+bh; q['tw']=tw; q['ln']=ln*(.6 if mod in('thor','hawk') else 1)
        if mod=='panther': q['lean']=q['ln']
        for k,v in (('lN',kN),('lF',kF)):
            if v: q[k]=(st[k][0]+v[0],s.m.G-v[1],v[2])
        if mod=='scarlet': q['m']=1; q['hx']=rambut; q['hv']=-b*.35; q['sk']=rambut*.5; q['cy']=st['cy']+b; q['aN']=N or (-24,20); q['aF']=F or st['aF']
        elif mod=='hawk':
            q['hy']=st['hy']+b; q['bq']=st['bq']+b; q['aF']=(-4,22)
            q['hd']=titik(s.m,mod,q,rnd(q['b']),N) if N else (54.5+q['hx'],60+q['hy'])
        elif mod=='thor':
            q['bf']=st['bf']+b; q['fx']=0
            if N: q['aN']=N; q['sw']=max(40,min(172,48+(max(0,abs(N[1]))-20)*.86))
        else:
            if N: q['aN']=N
            if F: q['aF']=F
            if mod=='widow': q['rN']=q['aN'][1]-26; q['rF']=q['aF'][1]+18; q['hx']=rambut; q['hv']=-b*.35
        return q
    def gambar(s,Pt,T,dy=None):
        """-> f(P,t)"""
        S,m,mod=s.S,s.m,s.mod; U=max(1,round((T-1)*S.k/16)); fas=lambda t:t*U/(T-1); u=lambda t:fas(t)*16
        if mod in('thor','vision','strange'): kn=S.kain(Pt,T,None,dy)
        if mod=='cap': import aksi_cap as a; return lambda P,t:a.gambar_cap(a.genggam(P))[0]
        if mod=='hulk': import aksi_hulk as a; return lambda P,t:a.gambar_hulk(P)[0]
        if mod=='widow': import aksi_widow as a; return lambda P,t:a.gambar_widow(P)
        if mod=='panther': import aksi_panther as a; return lambda P,t:a.gambar_panther(P)
        if mod=='hawk': import aksi_hawk as a; return lambda P,t:a.gambar_gaya(P,None)
        if mod=='scarlet': import aksi_scarlet as a; return lambda P,t:compose(a.aura2(fas(t),1),a.gambar_scarlet(P).rgba())
        if mod=='thor':
            import aksi_thor as a
            def g(P,t): return compose(m.WISP.at(fas(t)%1),a.gambar_thor(P,m.cloth(kn(t),thorshade(m,fas(t)%1)))[0].rgba())
            return g
        if mod=='falcon':
            import aksi_falcon as a
            def g(P,t):
                q=fas(t); gn,gf=a.goyang(q); buka=lambda k:.0; w=a.sayap(P,buka,buka,gn,gf); d=a.diam_d(q); return a.gambar(P,*w,m.drone(*d))
            return g
        if mod=='shang': return lambda P,t:m.gbr(P,u(t))
        if mod in('vision','strange'): return lambda P,t:S.G(P,0,kn(t))
        return lambda P,t:m.draw(P)
def rangkai(B,nama,K,T,efek=None,dy=None,**k):
    K=B.mulai+K+B.akhir(T); rakit(B.S,nama,K,T,B.gambar(lambda t:track(K,t),T,dy),efek,None,dy,**k)
# ------------------------------------------------------------------ tendang: ayun ke belakang, sentak, sisa ayunan
def tendang(B):
    T=36; C=12; L=1.25 if B.mod=='hulk' else 1.0; ay=(lambda a,b:dict(N=a,F=b))
    K=[(5,B.p(b=1.8,bh=2.2,ln=-.6,kF=(-5,4,'down'),**ay((28,60),(-20,6))),ease),
       (9,B.p(b=2.6,bh=3.2,ln=.8,tw=.6,kF=(-13*L,9,'down'),**ay((46,84),(-46,-20)),rambut=.8),ease),
       (C,B.p(b=.6,bh=.4,ln=-1.4,tw=-.8,kF=(9*L,8,'up1'),kN=(0,.6,'up1'),**ay((-52,-24),(58,84)),rambut=-1.6),berat),
       (C+3,B.p(b=-.6,bh=-1.4,ln=-2.2,tw=-1,kF=(11*L,16,'up1'),kN=(0,1.2,'up1'),**ay((-66,-40),(74,104)),rambut=-2),cepat),
       (C+7,B.p(b=.2,bh=-.4,ln=-1.4,tw=-.6,kF=(9*L,12,'down'),**ay((-52,-26),(56,80)),rambut=-1),ease),
       (C+13,B.p(b=1.8,bh=2.2,ln=.4,kF=(3,1.4,'up1'),**ay((-16,8),(12,34)),rambut=.6),ease),(C+18,B.p(b=1.2,bh=1.6),ease)]
    deb=fx.Puffs([(C,B.m.CX+4,72,-1.2,.3,1.8,10),(C+1,B.m.CX+7,72,-.8,.4,1.5,9)],DEBU)
    def efek(t,P,un,ov,X,Y):
        if C-2<=t<=C+5: kaki=lambda q:(B.m.CX+B.m.OXF+track(KK,q)['lF'][0]+4,track(KK,q)['lF'][1]+1); pita(un,kaki,t,4,[(-1,(206,220,250)),(0,PUTIH),(1,(206,220,250))],170)
        for q,c in deb.at(t).items(): un.setdefault(q,c)
    KK=B.mulai+K+B.akhir(T); rangkai(B,'tendang',K,T,efek,saat=dict(kena=C))
# ------------------------------------------------------------------ joget: tiap hero punya gayanya
def gaya_joget(mod):
    """lengan per setengah ketukan: 8 pose (N, F)"""
    turun=(-16,6),(14,30)
    if mod in('iron','shang','falcon','cap'):       # menunjuk langit, lalu menyilang ke lantai
        a=((-34,-70),(140,160)); b=((-10,40),(26,-14)); c=((-150,-164),(24,60)); d=((12,-24),(-6,30)); return [a,b,a,b,c,d,c,d]
    if mod in('hulk','spider','scarlet','strange'):  # kedua tangan di atas, melambai kiri kanan
        a=((-128,-168),(118,150)); b=((-112,-196),(132,178)); c=((-138,-186),(108,168)); return [a,b,c,b,a,b,c,b]
    if mod in('war','vision','thor'):               # robot: siku bersudut, patah-patah tetapi tetap beruluran
        a=((-84,-176),(84,4)); b=((-84,-6),(84,176)); return [a,a,b,b,a,a,b,b]
    a=((38,72),(-34,4)); b=((-52,-26),(52,86)); return [a,b,a,b,b,a,b,a]                # panther, widow, hawk: pompa bergantian
def joget(B):
    T=5+4*KETUK+8; G_=gaya_joget(B.mod); K=[]; h=KETUK/2
    for i in range(8):
        t=5+i*h; N,F=G_[i]; n=(i//2)%2==0; sisi=1 if n else -1; turun=i%2==0
        if turun:      # ketukan: lutut menekuk, berat di satu kaki
            K.append((t,B.p(b=3.4,bh=4.0,ln=1.8*sisi,tw=.8*sisi,N=N,F=F,rambut=1.8*sisi),berat)); K.append((t+2,B.p(b=3.0,bh=3.8,ln=2.0*sisi,tw=.8*sisi,N=N,F=F,rambut=2.2*sisi),ease))
        else:          # di antaranya: kaki yang bebas terangkat, badan naik
            kaki=dict(kN=(1.0,6.5,'down')) if n else dict(kF=(-1.0,6.5,'down')); K.append((t,B.p(b=-.8,bh=-1.6,ln=-1.4*sisi,tw=-.5*sisi,N=N,F=F,rambut=-1.8*sisi,**kaki),cepat))
    rangkai(B,'joget',K,T)
# ------------------------------------------------------------------ sorak: dua loncatan
def sorak(B):
    T=48; A1,A2=(7,18),(23,34); naik=dict(N=(-132,-170),F=(130,168)); tekuk=dict(N=(-40,-8),F=(34,60)); lantai=B.m.CX
    K=[(5,B.p(b=4.4,bh=5.2,ln=1.0,**tekuk),ease),(8,B.p(b=-.8,bh=-1.4,kN=(-1,-0,'up2'),kF=(1,0,'up1'),**naik),cepat),(13,B.p(b=-.6,bh=-1.4,kN=(1.6,5,'down'),kF=(2.4,6,'down'),N=(-146,-196),F=(142,196),rambut=-1.4),ease),
       (18,B.p(b=.6,bh=.4,N=(-128,-160),F=(126,158)),ease),(21,B.p(b=4.6,bh=5.6,ln=.6,N=(-60,-30),F=(56,90),rambut=1),cepat),(24,B.p(b=-.8,bh=-1.6,kN=(-1,0,'up2'),kF=(1,0,'up1'),**naik),cepat),
       (29,B.p(b=-.6,bh=-1.6,kN=(2.4,6,'down'),kF=(-1.6,5,'down'),N=(-150,-200),F=(146,200),rambut=-1.6),ease),(34,B.p(b=.6,bh=.4,N=(-120,-150),F=(120,150)),ease),(37,B.p(b=3.8,bh=4.6,N=(-46,-16),F=(40,66),rambut=1),cepat),(42,B.p(b=.4,bh=.2,N=(-24,0),F=(20,36)),ease)]
    dy=lambda t:lompat_y(t,*A1,13)+lompat_y(t,*A2,17)
    deb=fx.Puffs([(a,lantai+s*5,72,s*1.3,.3,1.8,9) for a in (18,34) for s in (-1,1)],DEBU)
    def efek(t,P,un,ov,X,Y):
        for q,c in deb.at(t).items(): un.setdefault(q,c)
    rangkai(B,'sorak',K,T,efek,dy)
# ------------------------------------------------------------------ geli: tangan melindungi perut, lutut bergantian, badan bergetar tawa
def geli(B):
    T=44; K=[(4,B.p(b=1.4,bh=1.8,ln=-1.4,N=(26,84),F=(12,-50)),cepat)]
    for i in range(6):
        t=8+i*5; s=1 if i%2 else -1; kaki=dict(kN=(1.4,5.5,'down')) if i%2 else dict(kF=(-1.4,5.5,'down'))
        K.append((t,B.p(b=1.0,bh=.4+1.6*(i%2),ln=2.2*s,tw=.8*s,N=(20+8*s,78+10*s),F=(16-8*s,-46-10*s),rambut=2.2*s,**kaki),ease)); K.append((t+2.5,B.p(b=2.8,bh=3.8,ln=1.2*s,tw=.4*s,N=(30,92),F=(20,-60),rambut=1.0*s),ease))
    K.append((39,B.p(b=1.0,bh=1.0,N=(-6,30),F=(14,20)),ease)); rangkai(B,'geli',K,T)
def tambah(S): B=Badan(S); tendang(B); joget(B); sorak(B); geli(B); return S
if __name__=='__main__':
    import sys
    for mod in sys.argv[1:] or list(ST):
        S=Aksi(mod); tambah(S)
        for n in ('tendang','joget','sorak','geli'): f=S.seq[n]['frames']; lihat(S,n,list(range(0,len(f),max(1,len(f)//9)))+[len(f)-1],k=3,cols=11)
