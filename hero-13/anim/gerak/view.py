import os,tempfile
import numpy as np
from PIL import Image, ImageDraw
S=os.path.join(os.environ.get('LEMBAR',tempfile.gettempdir()),'')
def ubox(frames,m=1):
    a=np.max(np.stack([f[...,3] for f in frames]),0); ys,xs=np.where(a>0); return (int(xs.min())-m,int(ys.min())-m,int(xs.max())+1+m,int(ys.max())+1+m)
def sheet(frames,k=6,cols=8,box=None,bg=(120,130,150),name='out.png',labels=True,ground=None):
    ims=[Image.fromarray(f) for f in frames]; box=box or ubox(frames)
    w,h=box[2]-box[0],box[3]-box[1]; rows=(len(ims)+cols-1)//cols
    o=Image.new('RGB',(cols*w*k,rows*h*k),bg); d=ImageDraw.Draw(o)
    for i,im in enumerate(ims):
        c=im.crop(box); t=Image.new('RGBA',c.size,bg+(255,)); t.alpha_composite(c)
        X,Y=(i%cols)*w*k,(i//cols)*h*k
        o.paste(t.convert('RGB').resize((w*k,h*k),0),(X,Y))
        if ground is not None: d.line([(X,Y+(ground-box[1])*k),(X+w*k-1,Y+(ground-box[1])*k)],fill=(90,98,116))
        if labels: d.text((X+3,Y+2),str(i),fill=(255,255,120))
    o.save(S+name); print(name,o.size,'cell',w,h); return box
