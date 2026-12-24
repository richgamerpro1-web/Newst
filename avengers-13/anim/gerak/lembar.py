"""Serangan, spesial, dan pamungkas Captain America, Thor, dan Iron Man dari lembar gerakan pemilik repo, dijadikan aksi seperti
yang lain: 30 gambar/detik, mulai dan berakhir persis di pose diam. Gambar dan urutannya tidak diubah; hanya ujungnya disambung."""
import json,os
import numpy as np
from PIL import Image
from gerak import *
from kotlin import P as PAKET,APP
ANIM=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..')
# aksi -> (file, geser mendatar supaya badannya tepat di tempat pose diam, kejadian: nama = nomor gambar di lembarnya)
ISI={'cap':dict(serang=('captain_america_attack',3,dict(kena=4)),spesial=('captain_america_special',3,dict(dorong=8)),pamungkas=('captain_america_ultimate',3,dict(hantam=6))),
     'thor':dict(serang=('thor_attack',0,dict(hantam=4)),spesial=('thor_special',0,dict(sambar=4,hentak=10)),pamungkas=('thor_ultimate',0,dict(hantam=8))),
     'iron':dict(serang=('iron_man_attack',2,dict(tembak=4)),spesial=('iron_man_special',2,dict(sinar=5)),pamungkas=('iron_man_ultimate',2,dict(misil=7,sinar=11,mendarat=15)))}
FOLDER={'cap':'captain-america','thor':'thor','iron':'iron-man'}
def sel_gerak(berkas,m,klip):
    """gambar rangkaian [klip] dari sheet gerak aplikasi, di kanvas besar"""
    d=json.load(open(PAKET+berkas+'.json')); im=np.asarray(Image.open(APP+'res/drawable-nodpi/hero_move_%s.png'%berkas).convert('RGBA')); o=[]
    for n in d['klip'][klip]['f']:
        x,y=n%d['kolom']*d['w'],n//d['kolom']*d['h']; c=big(BW,BH); paste(c,im[y:y+d['h'],x:x+d['w']],BX+rnd(m.CX)-d['kakiX'],BY+74-d['kakiY']); LETAK[id(c)]=(0,0); o.append(c)
    return o,d['klip'][klip]['hold']
def kepala(acuan,f):
    """perpindahan badan: cocokkan kepala gambar berdiri ke gambar ini"""
    ys,xs=np.where(acuan[...,3]>0); y0=int(ys.min()); k=acuan[y0:y0+12]; q=np.where((k[...,3]>0).any(0))[0]; x0,x1=int(q.min()),int(q.max())+1; k=k[:,x0:x1].astype(int); tp=k[...,3]>0; best=(1e18,0,0)
    for dy in range(-60,20):
        for dx in range(-40,41):
            Y,X=y0+dy,x0+dx
            if Y<0 or X<0 or Y+k.shape[0]>f.shape[0] or X+k.shape[1]>f.shape[1]: continue
            c=f[Y:Y+k.shape[0],X:X+k.shape[1]].astype(int); e=(np.abs(c[...,:3]-k[...,:3]).sum(-1)*(c[...,3]>0)+600*(c[...,3]==0))[tp].sum()+.5*(abs(dx)+abs(dy))
            if e<best[0]: best=(e,dx,dy)
    return best[1],best[2]
def dari_lembar(S,aksi,ekor=None):
    """[ekor] = (gambar, tahan) yang menyambung gambar terakhir lembar ke pose diam"""
    file,geser,saat=ISI[S.mod][aksi]; p='%s/%s/out/aksi/%s'%(ANIM,FOLDER[S.mod],file); d=json.load(open(p+'.json')); im=np.asarray(Image.open(p+'_sheet_1x.png').convert('RGBA')); m=S.m
    berkas=file.rsplit('_',1)[0]; diam=sel_gerak(berkas,m,'diam')[0][0]; w,h=d['frame_width'],d['frame_height']
    def sel(i): return im[i//d['columns']*h:][:h,i%d['columns']*w:][:,:w]
    berdiri=sel(0); fr=[diam]; tahan=[1]; ms=0; lalu=0; ke={}
    for q in d['play']:
        i=q['frame']; ms+=q['ms']; kini=int(ms*30/1000+.5); c=big(BW,BH); paste(c,sel(i),BX+rnd(m.CX)+geser-d['foot_x'],BY+74-d['foot_y']); LETAK[id(c)]=kepala(berdiri,sel(i)); ke.setdefault(i,len(fr)); fr.append(c); tahan.append(kini-lalu); lalu=kini
    if ekor: fr+=ekor[0]; tahan+=ekor[1]
    S.add(aksi,fr+[diam],hold=tahan+[1],saat={k:ke[i] for k,i in saat.items()})
def semua(S):
    for aksi in ('serang','spesial','pamungkas'):
        if aksi not in S.seq: dari_lembar(S,aksi,sel_gerak('iron_man',S.m,'bangun') if (S.mod,aksi)==('iron','pamungkas') else None)
if __name__=='__main__':
    from aksi import *
    import sys
    for mod in sys.argv[1:] or ('cap','thor','iron'):
        S=Aksi(mod); semua(S)
        for k,v in S.seq.items(): print(mod,k,len(v['frames']),'gambar',sum(v['hold']),'tick',v['saat'],[LETAK.get(id(f)) for f in v['frames']])
