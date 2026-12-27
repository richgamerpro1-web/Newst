"""Mencetak adegan panjang untuk dilihat manusia: lembar bernomor, lembar transparan ukuran asli beserta letak potongannya, dan GIF.

python3 cetak_adegan.py gerbang jubah cincin zirah armada
python3 cetak_adegan.py kisah_hulk kisah_widow ...     # cerita sepuluh hero: GIF dan lembar bernomor saja, sheet 1x-nya sudah ada di aplikasi
"""
import importlib,json,os,sys
from aksi import *
from PIL import Image,ImageDraw
from gerbang_strange import gerbang
from jubah_strange import jubah
from cincin_shang import cincin
from pakai_zirah import zirah
from jentik import adegan as jentikan
# nama: (hero, isi, kolom lembarnya, nama file[, nama aksinya, gambar pertama, gambar terakhir + 1])
ADEGAN=dict(gerbang=('strange',gerbang,8,'strange_gerbang'),jubah=('strange',jubah,12,'strange_jubah'),cincin=('shang',cincin,12,'hero_cincin'),
            zirah=('iron',zirah,12,'iron_man_zirah'),armada=('iron',jentikan,10,'iron_man_armada','adegan',67,300))
def kisah(mod): return lambda S:(importlib.import_module('kisah_'+mod).kisah(S),S)[1]
ADEGAN.update({'kisah_'+m:(m,kisah(m),12,n+'_kisah','kisah',0,None) for m,n in dict(war='war_machine',falcon='falcon',spider='spider_man',vision='vision',hawk='hawkeye',scarlet='scarlet_witch',cap='captain_america',hulk='hulk',widow='black_widow',panther='black_panther').items()})
P=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','preview','')
def cetak(nama):
    hero,isi,kol,berkas,*bag=ADEGAN[nama]; aksi,awal,akhir=bag or (nama,0,None); q=isi(Aksi(hero)).seq[aksi]; fr=q['frames'][awal:akhir]; N=len(fr); saat={n:t+1-awal for n,t in q['saat'].items() if awal<=t<awal+N}; a=np.stack(fr)[...,3].max(0); ys,xs=np.where(a>0); x0,x1,y0,y1=int(xs.min())-3,int(xs.max())+4,int(ys.min())-3,int(ys.max())+4; w,h=x1-x0,y1-y0; im=[Image.fromarray(f[max(0,y0):y1,max(0,x0):x1]) for f in fr]; w,h=im[0].size
    latar=(104,114,136) if aksi=='kisah' else (27,22,38)      # kostum hitam tidak terlihat di latar gelap
    k,tepi,judul,z=(2 if w>120 else 3),6,16,2 if aksi=='kisah' else 3 if N>250 or w>120 else 4; W,H_=w*k+tepi,h*k+judul+tepi; br=-(-N//kol); L=Image.new('RGB',(kol*W+tepi,br*H_+tepi),(16,14,24)); d=ImageDraw.Draw(L); T=Image.new('RGBA',(kol*w,br*h)); gif=[]
    for i,g in enumerate(im):
        X,Y=i%kol,i//kol; T.paste(g,(X*w,Y*h)); x,y=tepi+X*W,tepi+Y*H_; b=g.resize((w*k,h*k),0); d.rectangle((x,y+judul,x+w*k-1,y+judul+h*k-1),fill=latar); L.paste(b,(x,y+judul),b); d.text((x+2,y+2),'%03d'%(i+1),fill=(196,255,190)); o=Image.new('RGB',(w*z,h*z),latar); c=g.resize((w*z,h*z),0); o.paste(c,(0,0),c); gif.append(o.quantize(255,dither=0))
    F=P+berkas; L.quantize(255,dither=0).save(F+'_sheet.png',optimize=True)
    if aksi!='kisah':
        T.save(F+'_sheet_1x.png',optimize=True)
        json.dump(dict(gambar=N,per_detik=30,lebar=w,tinggi=h,kolom=kol,pijak=[BX+54-max(0,x0),BY+74-max(0,y0)],saat=saat,frames=[dict(x=i%kol*w,y=i//kol*h,w=w,h=h) for i in range(N)]),open(F+'_sheet.json','w'),separators=(',',':'))
    gif[0].save(F+'.gif',save_all=True,append_images=gif[1:],duration=([30,30,40]*N)[:N],loop=0); print(nama,N,L.size,T.size,(w,h),[os.path.getsize(F+e)//1024 for e in ('.gif','_sheet.png','_sheet_1x.png','_sheet.json') if os.path.exists(F+e)])
if __name__=='__main__':
    for n in sys.argv[1:] or ADEGAN: cetak(n)
