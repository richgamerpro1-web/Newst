"""GIF pratinjau jurus, gaya santai, dan adegan, dari sheet dan waktu yang dipakai aplikasi (15 gambar per detik).

python3 pratinjau_aksi.py      menulis ../preview/hero_jurus.gif, hero_gaya.gif, dan hero_adegan.gif
"""
import os,re
from PIL import Image,ImageDraw
SINI=os.path.dirname(os.path.abspath(__file__)); APP=os.path.join(SINI,'../../../app/src/main/'); KELUAR=os.path.join(SINI,'../preview/')
NAMA={'war_machine':'War Machine','falcon':'Falcon','doctor_strange':'Doctor Strange','spider_man':'Spider-Man','vision':'Vision','hawkeye':'Hawkeye','scarlet_witch':'Scarlet Witch',
      'captain_america':'Captain America','thor':'Thor','hulk':'Hulk','iron_man':'Iron Man','black_widow':'Black Widow','black_panther':'Black Panther'}
LATAR=(24,27,38); LANTAI=(52,58,78); TULIS=(150,158,182)

def panjang(teks):
    o=[]
    for kata in teks.split():
        v,_,n=kata.partition('*'); a,_,b=v.partition('-') if '-' in v[1:] else (v,'','')
        o+=(list(range(int(a),int(b)+1)) if b else [int(v)])*int(n or 1)
    return o

class Aksi:
    """Satu aksi: gambar(t) = potongan pada tick t dan letaknya terhadap titik pijak."""
    def __init__(s,sheet):
        kt=open(APP+'java/id/newst/ui/components/desktop/HeroActData.kt').read()
        naskah=''.join(re.findall(r'"([^"]*)"',re.search(r'sheet = "aksi/%s".*?\n((?:\s*"[^\n]*\n)+)'%sheet,kt).group(1))).split('|')
        s.sheet=Image.open(APP+'assets/atlas/aksi/%s.png'%sheet).convert('RGBA'); s.sel=[tuple(map(int,b.split())) for b in open(APP+'assets/atlas/aksi/%s.txt'%sheet)]
        s.urut=[c for c,tahan in zip(panjang(naskah[1]),panjang(naskah[2])) for _ in range(tahan)]
        x=[q[4] for q in s.sel]; s.kiri=min(x); s.kanan=max(q[4]+q[2] for q in s.sel); s.atas=min(q[5] for q in s.sel); s.bawah=max(q[5]+q[3] for q in s.sel)
    def tempel(s,o,t,x,y,k):
        px,py,w,h,ox,oy=s.sel[s.urut[min(t,len(s.urut)-1)]]; im=s.sheet.crop((px,py,px+w,py+h)).resize((w*k,h*k),0)
        X,Y=x+ox*k,y+oy*k; sx,sy=max(0,-X),max(0,-Y); o.alpha_composite(im,(max(0,X),max(0,Y)),(sx,sy))

def simpan(nama,ukuran,isi,lama):
    """isi = [(aksi, x pijak, y lantai, skala, tulisan, (x,y) tulisan, garis lantai (x0,x1) atau None)]"""
    dasar=Image.new('RGBA',ukuran,LATAR+(255,)); d=ImageDraw.Draw(dasar); frame=[]
    for a,x,y,k,tulis,di,garis in isi:
        if garis: d.rectangle((garis[0],y,garis[1],y+2*k-1),fill=LANTAI)
        d.text(di,tulis,fill=TULIS)
    for t in range(0,lama,2):
        o=dasar.copy()
        for a,x,y,k,*_ in isi: a.tempel(o,t,x,y,k)
        frame.append(o.convert('RGB').quantize(255,dither=0))
    frame[0].save(KELUAR+nama,save_all=True,append_images=frame[1:],duration=[60 if i%3 else 80 for i in range(len(frame))],loop=0,optimize=True)
    print(nama,ukuran,len(frame),'gambar',round(os.path.getsize(KELUAR+nama)/1e6,2),'MB')

def kisi(nama,jenis,kolom,lebar,tinggi,pijak,lama,k=1):
    isi=[]
    for i,(h,judul) in enumerate([(h,n) for h,n in NAMA.items() if os.path.exists(APP+'assets/atlas/aksi/%s_%s.png'%(h,jenis))]):
        x,y=(i%kolom)*lebar,(i//kolom)*tinggi; isi.append((Aksi('%s_%s'%(h,jenis)),x+pijak,y+tinggi-18*k,k,judul,(x+6,y+4),(x+4,x+lebar-5)))
    simpan(nama,(kolom*lebar,((len(isi)+kolom-1)//kolom)*tinggi),isi,lama)

if __name__=='__main__':
    kisi('hero_jurus.gif','jurus',4,204,126,64,140)
    kisi('hero_gaya.gif','gaya',7,116,104,46,144)
    s,i,t=Aksi('doctor_strange_adegan'),Aksi('iron_man_adegan'),Aksi('thor_senjata'); k=2; H=350
    simpan('hero_adegan.gif',(1062,H),[
        (s,174,H-76,k,'Doctor Strange melihat masa depan',(8,6),None),
        (i,546,H-40,k,'"Jarvis always with you", lalu "I am Iron Man."',(364,6),(356,736)),
        (t,826,H-40,k,'Pedang ke punggung, palu, lalu kapak',(750,6),(744,1058))],432)
