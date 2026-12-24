from engine import *
class Arm:
    """Lengan dua tulang. strip = baris isi bahu->pergelangan; tangan = gambar kepalan terpisah per arah."""
    def __init__(s,strip,hand,l1,l2,hax=1):
        s.strip=strip; s.hand=hand; s.l1=l1; s.l2=l2; s.hax=hax
    def joints(s,sh,tu,tf):
        """tu/tf: sudut lengan atas / bawah dari vertikal (derajat, + = maju/kanan)"""
        a,b=math.radians(tu),math.radians(tf)
        el=(sh[0]+s.l1*math.sin(a),sh[1]+s.l1*math.cos(a))
        return el,(el[0]+s.l2*math.sin(b),el[1]+s.l2*math.cos(b))
    def draw(s,sh,tu,tf,hand=None):
        el,wr=s.joints(sh,tu,tf)
        arm=draw_strip(s.strip,sh,el,wr)
        g=(hand or s.pick(tf))
        if g is not None:
            txt,ax,ay=g; arm=merge(arm,art(txt,rnd(wr[0])-ax,rnd(wr[1])-ay))
        return arm,el,wr
    def pick(s,tf):
        if isinstance(s.hand,tuple): return s.hand
        for lim,g in s.hand:       # [(batas sudut atas, gambar)]
            if tf<=lim: return g
        return s.hand[-1][1]
def lag(fn,p,d): return fn((p-d)%1.0)
