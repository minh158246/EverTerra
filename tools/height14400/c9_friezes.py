"""Original 32x32 pixel-carved friezes for ten C9 materials."""
import json,struct,zlib,math
from c9_materials import THEMES

def png(i,colors):
    _,brick,jewel,shine=[tuple(bytes.fromhex(c)) for c in colors]
    # Rectangular stone frame, recessed centre with carved motifs, 32px native pixel clusters.
    def mask(x,y):
        X,Y=x-15.5,y-15.5;a,b=abs(X),abs(Y)
        if i==0:return (b<10 and abs(a-(11-b)*.58)<1.65) or (Y>0 and a<2 and b<8)
        if i==1:return (abs(a+b-10)<1.65 and a<9 and b<9) or (a<2 and b<10)
        if i==2:return ((abs(a-5)<1.45 and b<10) or (abs(b-5)<1.45 and a<10)) and (a+b<15)
        if i==3:return abs(a+b-11)<1.5 or (abs(a-b)<1.5 and a<7)
        if i==4:return (Y>=-3 and abs(b-(3+3*math.cos(X*.55)))<1.5 and a<11) or (a<2 and -9<Y<-4)
        if i==5:return abs(Y-3*math.sin(X*.45))<1.6 and a<11 or abs(Y+6-2*math.cos(X*.45))<1.4 and a<10
        if i==6:return (abs(b-7)<1.5 and a<11) or (abs(a-9)<1.4 and b<8) or (abs(a-4)<1.5 and b<4) or (b<1.4 and a<4)
        if i==7:return (abs(a-5)<1.5 and -8<Y<5) or (Y>3 and abs(a-(9-Y)*.8)<1.5 and a<7)
        if i==8:return any((X-6*math.cos(k*math.tau/5))**2+(Y-6*math.sin(k*math.tau/5))**2<9 for k in range(5)) or a+b<3
        return abs(a+b-11)<1.5 or (a<1.6 and b<9) or (b<1.6 and a<9)
    def pixel(x,y):
        edge=min(x,y,31-x,31-y)
        n=((x//2*41+y//2*67+i*19)**2>>4)%13-6
        if edge==0: base,shade=brick,-34
        elif edge==1:base,shade=brick, (29 if x<2 or y<2 else -18)
        elif edge<=3:base,shade=brick,12
        elif edge==4:base,shade=brick,-22
        elif edge==5:base,shade=brick,8
        elif mask(x,y):
            # Warm bevel, restrained metal/mineral inlay, dark carved lower edge.
            base=jewel
            shade=-25 if not mask(x,y+1) or not mask(x+1,y) else 10
            if not mask(x,y-1) and not mask(x-1,y):base=shine;shade=-15
        else:
            base=brick;shade=-13
            if (x//4+y//4+i)%7==0:shade+=6
        return bytes(max(0,min(255,c+shade+n)) for c in base)
    def chunk(t,b):return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b))
    raw=b''.join(b'\x00'+b''.join(pixel(x,y) for x in range(32)) for y in range(32))
    return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',32,32,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b'')
def emit(jar,langs):
    a='assets/everterra_c9/'; data='data/everterra_c9/loot_table/blocks/'
    def write(path,o):jar.writestr(path+'.json',json.dumps(o,ensure_ascii=False).encode('utf8'))
    label=['Cinder Kiln','Umbra Sepulchre','Midgard Timber','Taixu Rift','Kunlun Cloud','Penglai Tide','Olympian Key','Shanhai Fang','Sakura Crest','Astral Star']
    for i,(stem,realm,*colors) in enumerate(THEMES):
        key=stem+'_frieze';model='everterra_c9:block/'+key;code='everterra_c9:'+key
        langs['en_us']['block.everterra_c9.'+key]=label[i]+' Frieze'
        langs['vi_vn']['block.everterra_c9.'+key]='Phù điêu '+realm
        jar.writestr(a+'textures/block/'+key+'.png',png(i,colors))
        write(a+'blockstates/'+key,{'variants':{'':{'model':model}}})
        write(a+'models/block/'+key,{'parent':'minecraft:block/cube_all','textures':{'all':model}})
        write(a+'items/'+key,{'model':{'type':'minecraft:model','model':model}})
        write(data+key,{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':code}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
    for n,lang in langs.items():write(a+'lang/'+n,lang)
