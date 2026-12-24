"""Salin sheet gerak ke aplikasi dan tulis datanya sebagai Kotlin (tanpa Android, supaya dunia hero bisa diuji di JVM)."""
import json,os,shutil
REPO=os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','..')); P=REPO+'/build/hero-paket/'; APP=REPO+'/app/src/main/'
ID=['war_machine','falcon','doctor_strange','spider_man','vision','hawkeye','scarlet_witch','captain_america','thor','hulk','iron_man','black_widow','black_panther','shang_chi']
LAYANG={'war_machine':(-11,38),'falcon':(-1,44),'vision':(1,39),'doctor_strange':(1,43)}
URUT=['diam','mulai','jalan','henti','henti2','ancang','udara','tapak','bangun','layang','turun','naik','tembak','ayun','salto','jatuh','darat']
def rentang(v):
    o=[];i=0
    while i<len(v):
        j=i
        while j+1<len(v) and v[j+1]==v[j]+1: j+=1
        if j-i>=2: o.append('%d-%d'%(v[i],v[j])); i=j+1; continue
        j=i
        while j+1<len(v) and v[j+1]==v[i]: j+=1
        o.append('%d*%d'%(v[i],j-i+1) if j>i else str(v[i])); i=j+1
    return ' '.join(o)
def ulang(v):
    o=[];i=0
    while i<len(v):
        j=i
        while j+1<len(v) and v[j+1]==v[i]: j+=1
        o.append('%d*%d'%(v[i],j-i+1) if j-i>=2 else ' '.join([str(v[i])]*(j-i+1))); i=j+1
    return ' '.join(o)
def baris(k,c):
    x=[]
    if c.get('awal'): x.append('masuk=%d'%c['awal'])
    for q in (c.get('saat') or {}).values(): x.append('saat=%d'%q)
    if c.get('tangan'): x.append('tangan='+' '.join('%d,%d'%tuple(t) for t in c['tangan']))
    return '|'.join([k,rentang(c['f']),ulang(c['geser']),ulang(c['hold'])]+([';'.join(x)] if x else []))
def pecah(s,n=118):
    """potong string panjang di spasi"""
    o=[]
    while len(s)>n: i=s.rfind(' ',0,n); o.append(s[:i+1]); s=s[i+1:]
    return o+[s]
if __name__=='__main__':
    L=['package id.hpdealfinder.ui.components.desktop','','/**',' * Isi sheet hero_move_*: sel yang diputar, pergeseran badan, dan lamanya tiap gambar (1/30 detik).',' * Dibuat oleh avengers-13/anim/gerak/kotlin.py dari rig yang juga menggambar sheet-nya; jangan diubah dengan tangan.',' *',' * Format satu rangkaian: nama|sel|geser|tahan|masuk=..;saat=..;tangan=x,y ... ("a-b" = berurutan, "v*n" = n kali).',' */','internal object HeroMoveData {','    val all: Map<Int, HeroMoves> = listOf(']
    tot=0
    for i,n in enumerate(ID,1):
        d=json.load(open(P+n+'.json')); tot+=d['jumlah']; hx,hy=LAYANG.get(n,(0,0))
        L.append('        // %s: %d gambar'%(n,d['jumlah']))
        L.append('        HeroMoves(\n            heroId = %d, frameWidth = %d, frameHeight = %d, columns = %d, cells = %d, footX = %d, footY = %d,%s'%(i,d['w'],d['h'],d['kolom'],d['jumlah'],d['kakiX'],d['kakiY'],' hoverX = %d, hoverY = %d,'%(hx,hy) if hy else ''))
        L.append('            script = listOf(')
        for k in URUT:
            if k in d['klip']: L.append('                '+' +\n                    '.join('"%s"'%s for s in pecah(baris(k,d['klip'][k])))+',')
        assert set(d['klip'])<=set(URUT),set(d['klip'])-set(URUT)
        L.append('            ),\n        ),')
        shutil.copy(P+'hero_move_%s.png'%n,APP+'res/drawable-nodpi/')
    L+=['    ).associateBy { it.heroId }','','    fun of(heroId: Int): HeroMoves = all.getValue(heroId)','}','']
    open(APP+'java/id/hpdealfinder/ui/components/desktop/HeroMoveData.kt','w').write('\n'.join(L)); print('gambar',tot,'baris',len(L),'karakter',sum(map(len,L)))
