import numpy as np, sys, json, os
from PIL import Image
LET='abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789'
D=os.path.join(os.path.dirname(os.path.abspath(__file__)),'data','')
def load(n,pre='c'): return np.asarray(Image.open(f'{D}{pre}_{n}.png').convert('RGBA'))
def palette(n):
    """huruf->warna, dibekukan di pal_<hero>.json supaya tidak berubah-ubah"""
    f=f'{D}pal_{n}.json'
    if os.path.exists(f): return [(l,tuple(c),k) for l,c,k in json.load(open(f))]
    a=load(n); c=a[a[...,3]==255][:,:3]; u,k=np.unique(c,axis=0,return_counts=True)
    o=np.argsort(-k,kind='stable'); r=[(LET[i] if i<len(LET) else chr(0x100+i),tuple(int(v) for v in u[j]),int(k[j])) for i,j in enumerate(o)]
    json.dump(r,open(f,'w')); return r
def ascii_map(n,box=None):
    a=load(n); p={c:l for l,c,_ in palette(n)}
    ys,xs=np.where(a[...,3]>0); x0,x1,y0,y1=(xs.min(),xs.max(),ys.min(),ys.max()) if box is None else box
    print('     '+''.join(str((x//10)%10) if x%10==0 else ' ' for x in range(x0,x1+1)))
    print('     '+''.join(str(x%10) for x in range(x0,x1+1)))
    for y in range(y0,y1+1): print(f'{y:3d}  '+''.join(p[tuple(int(v) for v in a[y,x,:3])] if a[y,x,3] else '.' for x in range(x0,x1+1)))
if __name__=='__main__':
    for n in sys.argv[1:]:
        print('==',n); print(' '.join(f'{l}#%02x%02x%02x:{k}'%c for l,c,k in palette(n))); ascii_map(n)
