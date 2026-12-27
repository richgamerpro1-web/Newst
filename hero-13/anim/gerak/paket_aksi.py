"""Bungkus serangan, jurus, gaya santai, adegan, dan gerakan main bareng (aksi_main.py): satu sheet per aksi (tiap gambar dipotong pas) + letak potongannya, lalu waktunya sebagai Kotlin.

python3 paket_aksi.py cap thor ...   menggambar dan membungkus hero itu (bisa dijalankan bersamaan)
python3 paket_aksi.py geser          menggambar dan membungkus gerakan khusus Mode Swipe (aksi_geser.py)
python3 paket_aksi.py kotlin         menulis HeroActData.kt dan SwipeActData.kt dari semua hasil bungkusnya
"""
import sys,os,json,importlib
import numpy as np
from PIL import Image
from kotlin import rentang,ulang,pecah,P,APP
ORDER=['war','falcon','strange','spider','vision','hawk','scarlet','cap','thor','hulk','iron','widow','panther','shang']
NAMES={'war':'war_machine','falcon':'falcon','strange':'doctor_strange','spider':'spider_man','vision':'vision','hawk':'hawkeye','scarlet':'scarlet_witch','cap':'captain_america','thor':'thor','hulk':'hulk','iron':'iron_man','widow':'black_widow','panther':'black_panther','shang':'shang_chi'}
JENIS=['serang','udara','spesial','jurus','pamungkas','gaya','senjata','adegan','batin','dipegang','gerbang','jubah','cincin','zirah','kisah','tendang','joget','sorak','geli']; OUT=APP+'assets/atlas/aksi/'
# kejadian yang dirasakan dunia: G = lantai bergetar (1 ringan .. 3 dahsyat), K = benturan, B = mulai bicara (Bx,y = yang bicara ada di x,y dari tengah badannya)
SAAT={('cap','jurus'):dict(kena='K',hantam='G2'),('thor','senjata'):dict(palu='G1',hantam='G3',kapak='K',tebas='G2'),('hulk','jurus'):dict(tepuk='G1',hantam='G3'),('hulk','gaya'):dict(raung='G1'),
      ('widow','jurus'):dict(kena='K',tendang='K',hantam='G1'),('panther','jurus'):dict(kena='K',ledak='G2'),('hawk','jurus'):dict(lepas1='K',lepas2='K',lepas3='K',ledak='G1'),('scarlet','jurus'):dict(lepas='K',ledak='G2'),
      ('war','jurus'):dict(tinju1='K',tinju2='K',tinju3='K',ledak='G2'),('falcon','jurus'):dict(tebas='K',hantam='G2',laser1='K',laser2='K',laser3='K'),('strange','jurus'):dict(dorong='G1',tinju='G2'),
      ('strange','adegan'):dict(satu='B'),('strange','batin'):dict(ucap='B'),('strange','gerbang'):dict(terbuka='G1'),('spider','jurus'):dict(tendang='K',pukul='K',mendarat='G1'),('vision','jurus'):dict(sinar='K',hantam='G3'),('iron','jurus'):dict(hantam='G3'),('iron','adegan'):dict(ucap2='B0,-59',ucap='B',jentik='G3',hilang='K',nyala='K'),('iron','zirah'):dict(ketuk='K',nano='K',telapak='K',darat='G1'),
      ('war','serang'):dict(satu='K',dua='K',tiga='K'),('falcon','serang'):dict(kibas='K'),('strange','serang'):dict(dorong='K'),('spider','serang'):dict(pukul='K',tendang='K'),('vision','serang'):dict(sinar='K'),
      ('hawk','serang'):dict(lepas='K'),('scarlet','serang'):dict(lepas='K'),('hulk','serang'):dict(pukul='G1'),('widow','serang'):dict(satu='K',dua='K'),('war','udara'):dict(satu='K',dua='K',tiga='K'),('falcon','udara'):dict(satu='K',dua='K',tiga='K'),('strange','udara'):dict(dorong='K'),('vision','udara'):dict(sinar='K'),('panther','serang'):dict(satu='K',dua='K'),
      ('cap','serang'):dict(kena='K',tangkap='K'),('cap','spesial'):dict(dorong='K'),('cap','pamungkas'):dict(hantam='G2'),('thor','serang'):dict(sambar='K',hantam='G2'),('thor','spesial'):dict(sambar='K',hentak='G1'),('thor','pamungkas'):dict(hantam='G3'),
      ('shang','serang'):dict(kena='K'),('shang','jurus'):dict(lepas='K',pukul1='K',pukul2='K',pukul3='K',pukul4='K',pukul5='K',sembur='K',ledak='G2'),('shang','cincin'):dict(lepas='K',tendang='K',hantam='G3',pulang='K'),('shang','pamungkas'):dict(lepas='G1',hempas='K',mendarat='G1',ledak='G3'),
      ('iron','serang'):dict(tembak='K'),('iron','spesial'):dict(sinar='K'),('iron','pamungkas'):dict(misil='K',sinar='K',mendarat='G1')}
SAAT.update({(h,'kisah'):v for h,v in dict(
    war=dict(ucap='B',satu='K',dua='K',tiga='K',empat='K',lima='K',jatuh='G1',ledak='G2'),falcon=dict(ucap='B',satu='K',dua='K',tiga='K',mendarat='G1'),spider=dict(ucap='B',timpa='G3',tegak='K',pecah='G2'),
    vision=dict(ucap='B',kena1='K',kena2='K',kena3='K',sinar='K'),hawk=dict(ucap='B',satu='K',dua='K',tiga='K',jatuh='G1',ledak='K'),scarlet=dict(ucap='B',retak='G1',tumbuk='K',buka='G2'),
    cap=dict(ucap='B',kena='K',jatuh='G1',sambar='G1',pukul='K',tembus='K',hantam='G3',ledak='K',tangkap='K'),hulk=dict(ucap='B',tangkap='G1',remuk='K',p1='G1',p2='G1',p3='G2',p4='G2',lompat='G1',jatuh='G3'),
    widow=dict(ucap='B',setrum='K',ledak1='K',kena='K'),panther=dict(ucap='B',bangkit='K',cakar1='K',cakar2='K',darat='G1',aum='G1',masuk='K')).items()})
for _q in ORDER: SAAT[(_q,'tendang')]=dict(kena='K')
def rak(uk,W):
    """susun potongan di rak, dari yang tertinggi; -> letak dan tinggi sheet"""
    x=y=t=0; o=[None]*len(uk)
    for i in sorted(range(len(uk)),key=lambda i:(-uk[i][1],-uk[i][0])):
        w,h=uk[i]
        if x+w>W: x=0; y+=t; t=0
        o[i]=(x,y); x+=w; t=max(t,h)
    return o,y+t
def bungkus(mod,nama,v,m,BX,BY,LETAK,rnd):
    fx_,fy=BX+rnd(m.CX),BY+74; potong={}; pot=[]; sel={}; cells=[]; main=[]; tahan=[]; badan=[]; peta=[]; depan=belakang=0
    for i,f in enumerate(v['frames']):
        a=f[...,3]; ys,xs=np.where(a>0); x0,x1,y0,y1=int(xs.min()),int(xs.max())+1,int(ys.min()),int(ys.max())+1; c=f[y0:y1,x0:x1]; k=(c.shape,c.tobytes())
        if k not in potong: potong[k]=len(pot); pot.append(c)
        q=(potong[k],x0-fx_,y0-fy)
        if q not in sel: sel[q]=len(cells); cells.append(q)
        kuat=np.where((a>=150).any(0))[0]; depan=max([depan]+[int(x)+1-fx_ for x in kuat[-1:]]); belakang=max([belakang]+[fx_-int(x) for x in kuat[:1]]); d=LETAK.get(id(f),(0,0))
        if main and main[-1]==sel[q] and badan[-1]==d: tahan[-1]+=v['hold'][i]
        else: main.append(sel[q]); tahan.append(v['hold'][i]); badan.append(d)
        peta.append(len(main)-1)
    uk=[(c.shape[1],c.shape[0]) for c in pot]; W=min((w for w in range(max(256,max(u[0] for u in uk)),2049,8) if rak(uk,w)[1]<=2048),key=lambda w:w*rak(uk,w)[1]); L,H=rak(uk,W); o=np.zeros((H,W,4),np.uint8)
    for c,(x,y) in zip(pot,L): o[y:y+c.shape[0],x:x+c.shape[1]]=c
    warna=np.unique(o.reshape(-1,4)[:, :].view(np.uint32)); im=Image.fromarray(o); berkas='%s_%s'%(NAMES[mod],nama)
    if len(warna)<=256:      # sama persis, tetapi memakai palet supaya filenya kecil
        rgba=np.frombuffer(warna.tobytes(),np.uint8).reshape(-1,4); idx=np.searchsorted(warna,o.view(np.uint32)[...,0]).astype(np.uint8); im=Image.fromarray(idx,'P'); im.putpalette(rgba[:,:3].tobytes()); im.info['transparency']=rgba[:,3].tobytes(); im.save(OUT+berkas+'.png',optimize=True,transparency=rgba[:,3].tobytes())
    else: im.save(OUT+berkas+'.png',optimize=True)
    kembali=np.asarray(Image.open(OUT+berkas+'.png').convert('RGBA')); assert np.array_equal(kembali[...,3],o[...,3]) and np.array_equal(kembali[o[...,3]>0],o[o[...,3]>0]),berkas
    open(OUT+berkas+'.txt','w').write('\n'.join('%d %d %d %d %d %d'%(*L[p],*uk[p],ox,oy) for p,ox,oy in cells)+'\n')
    saat=[(peta[v['saat'][k]],c) for k,c in SAAT.get((mod,nama),{}).items()]; d=dict(berkas=berkas,jenis=nama,main=main,tahan=tahan,badan=badan,saat=sorted(saat),depan=depan,belakang=belakang,atas=min(q[2] for q in cells),bawah=max(q[2]+uk[q[0]][1] for q in cells),gambar=len(pot),w=W,h=H)
    print('%-26s %3d gambar, %3d unik, sheet %4dx%-4d %4d KB, memori %.1f MB, warna %d, jangkauan -%d..%d, saat %s'%(berkas,len(v['frames']),len(pot),W,H,os.path.getsize(OUT+berkas+'.png')//1024,W*H*4/1e6,len(warna),belakang,depan,d['saat']),flush=True); return d
def cocok(mod,S,BX,BY,LAYANG):
    """aksi harus mulai dan berakhir persis di pose diam yang dipakai aplikasi: cocokkan dengan sheet geraknya"""
    d=json.load(open(P+NAMES[mod]+'.json')); im=np.asarray(Image.open(APP+'res/drawable-nodpi/hero_move_%s.png'%NAMES[mod]).convert('RGBA')); rnd=lambda v:int(np.floor(v+.5))
    for k,v in S.seq.items():
        diudara=k=='udara' or (k=='adegan' and mod=='strange'); n=d['klip']['layang' if diudara else 'diam']['f'][0]; x,y=n%d['kolom']*d['w'],n//d['kolom']*d['h']; c=im[y:y+d['h'],x:x+d['w']]; o=np.zeros((166,260,4),np.uint8); X,Y=BX+rnd(S.m.CX)-d['kakiX'],BY+74-d['kakiY']
        if diudara: X-=LAYANG[0]; Y+=LAYANG[1]-32       # di udara: titik pijak sheet ada 32 px di bawah pusat badannya
        for yy in range(d['h']):
            for xx in range(d['w']):
                if c[yy,xx,3] and 0<=Y+yy<166 and 0<=X+xx<260: o[Y+yy,X+xx]=c[yy,xx]
        beda=[]
        for f in (v['frames'][0],v['frames'][-1]): a=f.astype(int); b=o.astype(int); a[a[...,3]==0]=0; b[b[...,3]==0]=0; beda.append(int((np.abs(a-b).max(-1)>0).sum()))
        print('   %s %s: beda dari pose diam di awal %d px, di akhir %d px'%(mod,k,*beda),flush=True)
def hero(mod):
    from gerak import LETAK,BX,BY; from engine import rnd; from kotlin import LAYANG
    os.makedirs(OUT,exist_ok=True); S=importlib.import_module('aksi_'+mod).buat(); importlib.import_module('aksi_main').tambah(S); json.dump([bungkus(mod,k,S.seq[k],S.m,BX,BY,LETAK,rnd) for k in JENIS if k in S.seq],open(P+'aksi_'+mod+'.json','w')); cocok(mod,S,BX,BY,LAYANG.get(NAMES[mod]))
# gerakan khusus Mode Swipe: (hero, nama, tetapan Kotlin, keterangan)
GESER=[('cap','lempar','CAP_THROW','Melompat masuk, melempar perisai, menunggu, menangkapnya, lalu melompat keluar. Titiknya = pusat perisai di tangannya.'),('cap','perisai','SHIELD','Perisai yang terbang: 3 gambar memipih, lalu 12 gambar berputar. Titik pijaknya = pusat perisai.'),
       ('spider','tarik','SPIDER_PULL','Mendarat, menembakkan jaring, menyentaknya dua kali, lalu melompat keluar. Titiknya = tangan yang memegang jaring.'),('thor','petir','THOR_STRIKE','Datang di dalam kilat, mengacungkan pedang ke kartu, lalu lenyap di dalam kilat. Titiknya = ujung pedang.'),('war','dorong','WAR_PUSH','Terbang masuk, menahan kartu, lalu mendorongnya. Titiknya = telapak yang menekan kartu.')]
def geser(mod):
    import aksi_geser; from gerak import LETAK,BX,BY; from engine import rnd
    S=aksi_geser.buat(mod); json.dump([bungkus(mod,k,v,S.m,BX,BY,LETAK,rnd) for k,v in S.seq.items()],open(P+'geser_'+mod+'.json','w'))
def tulis_geser():
    L=['package id.newst.ui.swipe','','import id.newst.ui.components.desktop.HeroAct','','/**',' * Gerakan hero khusus Mode Swipe, 30 gambar per detik, menghadap kanan. Yang terbang jauh (perisai, jaring, petir, kartu) digambar',' * aplikasi karena jaraknya mengikuti layar; bodyX dan bodyY di sini = titik yang memegang benda itu, terhadap titik pijak.',' * Dibuat oleh hero-13/anim/gerak/paket_aksi.py dari aksi_geser.py; jangan diubah dengan tangan.',' */','internal object SwipeActData {']
    for mod,nama,tetap,ket in GESER:
        d=next(q for q in json.load(open(P+'geser_'+mod+'.json')) if q['jenis']==nama); bx=[b[0] for b in d['badan']]; by=[b[1] for b in d['badan']]; s='|'.join(['geser',rentang(d['main']),ulang(d['tahan']),ulang(bx),ulang(by),''])
        L+=['    /** %s */'%ket,'    val %s = HeroAct('%tetap,'        heroId = %d, sheet = "aksi/%s", width = %d, height = %d, front = %d, back = %d, top = %d, bottom = %d,'%(ORDER.index(mod)+1,d['berkas'],d['w'],d['h'],d['depan'],d['belakang'],d['atas'],d['bawah']),'        script = '+' +\n            '.join('"%s"'%q for q in pecah(s,112))+',','    )','']
    L+=['    val all: List<HeroAct> = listOf(%s)'%', '.join(g[2] for g in GESER),'}','']; open(APP+'java/id/newst/ui/swipe/SwipeActData.kt','w').write('\n'.join(L)); print('Mode Swipe',len(GESER),'aksi')
def tulis():
    L=['package id.newst.ui.components.desktop','','/**',' * Waktu tiap serangan, jurus, gaya santai, dan adegan di assets/atlas/aksi: gambar yang diputar dan lamanya (1/30 detik), perpindahan badan',' * (px sprite, y ke bawah), dan kejadiannya. Letak potongan gambarnya ada di berkas .txt di samping sheet-nya.',' * Dibuat oleh hero-13/anim/gerak/paket_aksi.py; jangan diubah dengan tangan.',' *',' * Format: jenis|gambar|tahan|badan x|badan y|saat ("a-b" = berurutan, "v*n" = n kali). front, back, top, dan bottom =',' * jangkauan gambarnya dari titik pijak (px sprite; front dan back hanya menghitung piksel yang tegas).',' */','internal object HeroActData {','    private val acts: Map<Int, List<HeroAct>> = mapOf(']; tot=0; aksi=0
    for i,mod in enumerate(ORDER,1):
        D=json.load(open(P+'aksi_'+mod+'.json')); L.append('        %d to listOf('%i)
        for d in D:
            tot+=d['gambar']; aksi+=1; bx=[b[0] for b in d['badan']]; by=[b[1] for b in d['badan']]; s='|'.join([d['jenis'],rentang(d['main']),ulang(d['tahan']),ulang(bx) if any(bx) else '0*%d'%len(bx),ulang(by) if any(by) else '0*%d'%len(by),' '.join('%d:%s'%tuple(q) for q in d['saat'])])
            L.append('            // %s: %d gambar'%(d['berkas'],d['gambar'])); L.append('            HeroAct('); L.append('                heroId = %d, sheet = "aksi/%s", width = %d, height = %d, front = %d, back = %d, top = %d, bottom = %d,'%(i,d['berkas'],d['w'],d['h'],d['depan'],d['belakang'],d['atas'],d['bawah'])); L.append('                '+' +\n                    '.join('"%s"'%q for q in pecah(s,112))+','); L.append('            ),')
        L.append('        ),')
    L+=['    )','','    fun of(heroId: Int): Map<ActKind, HeroAct> = acts[heroId].orEmpty().associateBy { it.kind }','}','']; open(APP+'java/id/newst/ui/components/desktop/HeroActData.kt','w').write('\n'.join(L)); print('aksi',aksi,'gambar unik',tot,'karakter',sum(map(len,L)))
if __name__=='__main__':
    for a in sys.argv[1:]:
        if a=='kotlin': tulis(); tulis_geser()
        elif a=='geser': [geser(m) for m in ('cap','spider','thor','war')]
        else: hero(a)
