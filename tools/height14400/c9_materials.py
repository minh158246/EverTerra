"""Original 16 px C9 terrain, bonded masonry and luminous cut stone. No source images."""
import json
import struct
import zlib

THEMES = [
    ('cinder','Hỏa Uyên','482d2b','553633','ff7830','ffe290'),
    ('umbra','Âm Phủ','403641','403953','46c2c7','c1ffef'),
    ('meadow','Đồng Nội','82935b','977050','ffb259','ffe497'),
    ('rift','Thái Hư','948398','564468','b47edb','f8cfff'),
    ('kunlun','Côn Luân','a5babc','606d76','83cfd8','efffff'),
    ('lagoon','Bồng Lai','66a08b','32716f','40dcc3','ddffed'),
    ('olympian','Thiên Đình','d5cdae','d9c9aa','efa53c','fff8b5'),
    ('shanhai','Sơn Hải','916542','705141','cf6328','ffd764'),
    ('sakura','Linh Lâm','73936e','bd7a86','eb91bf','ffefdd'),
    ('astral','Tinh Tú','464664','244452','7d89f1','e2d6ff'),
]


def png(i,kind,colors):
    soil,brick,jewel,shine=[bytes.fromhex(c) for c in colors]
    def pixel(x,y):
        # A repeatable speckle, a lower frequency clump and a directional grain.
        n=((x*283+y*383+i*173+37)**3>>4)%197
        k=((x//3*137+y//2*53+i*13)**2>>3)%19
        shade=n%21-10+k-9
        if kind=='earth':
            base=soil
            if n<14:base=brick
            if (x+y*(1+i%3)+i)%13==0 and k<7:shade+=17
            if n==31:base=jewel
        elif kind=='masonry':
            base=brick
            width=(8,8,16,8,16)[i%5]
            h=4 if i in (0,2,7) else 8
            a=(x+(y//h%2)*width//2)%width
            b=y%h
            shade=shade//2+(-29 if a==0 or b==0 else 14 if a==1 or b==1 else -8 if b==h-1 else 0)
            if h==8 and b==4 and abs(a-width//2)<=1:base=jewel
        else:
            u,v=abs(2*x-15),abs(2*y-15)
            r=(u+v,max(u,v),u+v//2,v+u//2,max(u,v)+(u+v)//4)[i%5]
            base=brick if max(u,v)==15 or r>16 else shine if r<=6 or 12<=r<=13 else jewel
            shade=shade//3+(6 if x<y else -15)+(10 if y<8 else -5)
            if u==v and 7<=u<=11:base=jewel
        return bytes(max(0,min(255,c+shade)) for c in base)
    def section(t,b):
        return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b))
    raw=b''.join(b'\x00'+b''.join(pixel(x,y) for x in range(16)) for y in range(16))
    return (b'\x89PNG\r\n\x1a\n'+section(b'IHDR',struct.pack('>IIBBBBB',16,16,8,2,0,0,0))
            +section(b'IDAT',zlib.compress(raw,9))+section(b'IEND',b''))


def emit(jar):
    assets='assets/everterra_c9/'
    data='data/everterra_c9/loot_table/blocks/'
    en,vi={},{}
    def write(path,obj):
        jar.writestr(path+'.json',json.dumps(obj,ensure_ascii=False).encode('utf8'))
    for i,(stem,name,*colors) in enumerate(THEMES):
        for kind,label in [('earth','Đất'),('masonry','Gạch'),('skystone','Đá trời')]:
            key=stem+'_'+kind
            code='everterra_c9:'+key
            model='everterra_c9:block/'+key
            en['block.everterra_c9.'+key]=key.replace('_',' ').title()
            vi['block.everterra_c9.'+key]=label+' '+name
            jar.writestr(assets+'textures/block/'+key+'.png',png(i,kind,colors))
            write(assets+'blockstates/'+key,{'variants':{'':{'model':model}}})
            write(assets+'models/block/'+key,{'parent':'minecraft:block/cube_all','textures':{'all':model}})
            write(assets+'items/'+key,{'model':{'type':'minecraft:model','model':model}})
            write(data+key,{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':code}],
                'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
    write(assets+'lang/en_us',en)
    write(assets+'lang/vi_vn',vi)
