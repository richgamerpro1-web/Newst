"""Mencetak adegan Doctor Strange untuk dilihat manusia: lembar bernomor, lembar transparan ukuran asli beserta letak potongannya, dan GIF.

python3 cetak_adegan.py gerbang jubah
"""
import json,os,sys
from aksi import *
from PIL import Image,ImageDraw
from gerbang_strange import gerbang
from jubah_strange import jubah
P=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','preview','')
def cetak(nama,isi,kol):
    q=isi(Aksi('strange')).seq[nama]; fr=q['frames']; N=len(fr); a=np.stack(fr)[...,3].max(0); ys,xs=np.where(a>0); x0,x1,y0,y1=int(xs.min())-3,int(xs.max())+4,int(ys.min())-3,int(ys.max())+4; w,h=x1-x0,y1-y0; im=[Image.fromarray(f[max(0,y0):y1,max(0,x0):x1]) for f in fr]; w,h=im[0].size
    k,tepi,judul=3,6,16; W,H_=w*k+tepi,h*k+judul+tepi; br=-(-N//kol); L=Image.new('RGB',(kol*W+tepi,br*H_+tepi),(16,14,24)); d=ImageDraw.Draw(L); T=Image.new('RGBA',(kol*w,br*h)); gif=[]
    for i,g in enumerate(im):
        X,Y=i%kol,i//kol; T.paste(g,(X*w,Y*h)); x,y=tepi+X*W,tepi+Y*H_; b=g.resize((w*k,h*k),0); d.rectangle((x,y+judul,x+w*k-1,y+judul+h*k-1),fill=(27,22,38)); L.paste(b,(x,y+judul),b); d.text((x+2,y+2),'%03d'%(i+1),fill=(196,255,190)); o=Image.new('RGB',(w*4,h*4),(27,22,38)); c=g.resize((w*4,h*4),0); o.paste(c,(0,0),c); gif.append(o.quantize(255,dither=0))
    F=P+'strange_'+nama; L.quantize(255,dither=0).save(F+'_sheet.png',optimize=True); T.save(F+'_sheet_1x.png',optimize=True)
    json.dump(dict(gambar=N,per_detik=30,lebar=w,tinggi=h,kolom=kol,pijak=[BX+54-max(0,x0),BY+74-max(0,y0)],saat={n:t+1 for n,t in q['saat'].items()},frames=[dict(x=i%kol*w,y=i//kol*h,w=w,h=h) for i in range(N)]),open(F+'_sheet.json','w'),separators=(',',':'))
    gif[0].save(F+'.gif',save_all=True,append_images=gif[1:],duration=([30,30,40]*N)[:N],loop=0); print(nama,N,L.size,T.size,(w,h),[os.path.getsize(F+e)//1024 for e in ('.gif','_sheet.png','_sheet_1x.png','_sheet.json')])
if __name__=='__main__':
    for n in sys.argv[1:] or ('gerbang','jubah'): cetak(n,dict(gerbang=gerbang,jubah=jubah)[n],dict(gerbang=8,jubah=12)[n])
