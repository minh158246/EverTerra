"""C9 material set, generated from the local realm designs without a resource pack."""
import json
import struct
import zlib

THEMES = [
    ('cinder','Hỏa Uyên','683930','573938','dd622e','ffd48a'),
    ('umbra','Âm Phủ','504747','394351','61b2ad','caf1db'),
    ('meadow','Đồng Nội','769549','996948','e8a84f','fff3aa'),
    ('rift','Thái Hư','89768c','574962','b077ca','f7deff'),
    ('kunlun','Côn Luân','b1c8d1','576475','8ac4e3','f3ffff'),
    ('lagoon','Bồng Lai','688e5a','53847a','58cbb1','ecffdc'),
    ('olympian','Thiên Đình','cebfa0','d7c9b3','e1a64d','fffada'),
    ('shanhai','Sơn Hải','a3603c','7d4b35','e18a37','fff1a2'),
    ('sakura','Linh Lâm','658452','a56b69','ef97a4','fff5d9'),
    ('astral','Tinh Tú','45516b','363858','8d9eea','fff1bc'),
]
ROCK = [('342b31','d0572f'), ('26313b','5c9488'), ('816044','bea583'), ('3a2a48','ab73c6'),
        ('637582','dceffa'), ('45635b','80b29a'), ('dbd4c4','ae8748'), ('803e29','ce9351'),
        ('54474b','c48989'), ('22263c','868db6')]

# Inlaid cuts on the dark face of a chiseled block. One character per texel.
CARVINGS = (
    ('....#...','...##...','..###.#.','.#.##.#.','##..###.','##.#.##.','.##.##..','..###...'),
    ('...##...','..#..#..','.#....#.','.#.##.#.','..#..#..','...##...','...##...','...##...'),
    ('...##...','.#.##.#.','..####..','...##...','##.##.##','.######.','...##...','...##...'),
    ('....###.','...###..','..###...','.#####..','...##...','..##....','.##.....','.#......'),
    ('...#....','..###...','.#...#..','##.#.##.','...#..##','..###...','.#...#..','##...###'),
    ('........','...###..','..#..##.','.#..#...','.#..##..','##...###','..###...','........'),
    ('########','#......#','#.####.#','#.#..#.#','#.#.##.#','#.#....#','#.######','........'),
    ('##....##','##....##','.#....#.','.##..##.','..#..#..','..####..','...##...','...##...'),
    ('...##...','..####..','##.##.##','###..###','.##..##.','..####..','.##..##.','........'),
    ('...##...','...##...','..####..','###..###','###..###','..####..','...##...','...##...'),
)

def png(i,kind,colors,variant=0):
    from random import Random
    soil,brick,jewel,shine=[bytes.fromhex(c) for c in colors]
    rock,vein=[bytes.fromhex(c) for c in ROCK[i]]
    rng=Random(5387*i+71*variant+29*len(kind))
    def blend(a,b,f):return tuple(round(x+(y-x)*f) for x,y in zip(a,b))
    def tint(a,d):return bytes(max(0,min(255,c+d)) for c in a)
    # Small broken mineral clusters with stepped highlights, no analytic waves or gradients.
    shifts=[[rng.choice((-8,-4,0,0,0,5,8)) for x in range(16)] for y in range(16)]
    for k in range(32):
        x,y=rng.randrange(16),rng.randrange(16)
        d=rng.choice((-15,-10,-6,6,9,13))
        for j in range(rng.randint(1,5)):
            shifts[y][x]=d
            x=(x+rng.choice((0,1,1)))%16
            y=(y+rng.choice((-1,0,0,1)))%16
    marks={}
    for k in range(2+(i==8)):
        x,y=rng.randrange(16),rng.randrange(16)
        for j in range(rng.randint(2,7)):
            marks[x,y]=j
            x=(x+rng.choice((0,1,1)))%16
            y=(y+rng.choice((-1,0,0,1)))%16
    # Different courses and spacing. Break up long straight mortar seams.
    courses=((4,4,4,4),(7,5,4),(4,5,3,4),(8,8),(5,6,5),(6,4,6),(8,8),(3,5,4,4),(4,4,4,4),(6,6,4))[i]
    widths=(8,8,16,8,8,8,16,8,16,8)
    def pixel(x,y):
        n=shifts[y][x]
        if kind in ('earth','earth_side','strata'):
            hem=3+shifts[7][x//2]//6
            if kind=='strata' or kind=='earth_side' and y>=hem:
                if (x,y) in marks:return tint(blend(rock,vein,.60),n)
                if (x,y-1) in marks:n-=13
                if kind=='earth_side' and y==hem:n-=18
                return tint(rock,n)
            if (x,y) in marks and (i not in (2,5,8) or marks[x,y]<2):
                return tint(blend(soil,jewel if i in (0,2,8,9) else vein,.52),n)
            return tint(soil,n)
        if kind=='masonry':
            row=0
            while y>=courses[row]:
                y-=courses[row];row+=1
            w=widths[i];a=(x+row*w//2)%w
            shade=(7,-4,-9,3)[(row+x//w)%4]+n
            if a==w-1 or y==courses[row]-1:shade-=30 if n<8 else 17
            elif a==0 or y==0:shade+=13 if n>=-8 else 2
            if (x,y+row*4) in marks:shade-=9
            return tint(brick,shade)
        edge=min(x,y,15-x,15-y)
        if kind=='frieze':
            def cut(x,y):return 4<=x<12 and 4<=y<12 and CARVINGS[i][y-4][x-4]=='#'
            if edge==0:return tint(brick,n-29)
            if edge==1:return tint(brick,n+(18 if x==1 or y==1 else -8))
            if edge==2:return tint(brick,n-17)
            if cut(x,y):return tint(blend(brick,vein,.29),n-45)
            return tint(brick,n+(16 if cut(x,y-1) else -7))
        # Bright core surrounded by chips of mineral and an oxidised rim.
        if edge==0:return tint(rock,n-9)
        if edge==1:return tint(brick,n+10)
        if edge==2 or edge==3 and n<0:return tint(blend(rock,jewel,.48),n)
        if n<=-8:return tint(jewel,n-8)
        return tint(blend(jewel,shine,.76 if edge>=5 else .34),n)
    def section(t,b):
        return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b))
    raw=b''.join(b'\x00'+b''.join(pixel(x,y) for x in range(16)) for y in range(16))
    return (b'\x89PNG\r\n\x1a\n'+section(b'IHDR',struct.pack('>IIBBBBB',16,16,8,2,0,0,0))
            +section(b'IDAT',zlib.compress(raw,9))+section(b'IEND',b''))


def emit(jar):
    import c9_lanterns
    from c9_friezes import emit as friezes
    assets='assets/everterra_c9/'
    data='data/everterra_c9/loot_table/blocks/'
    en,vi={},{}
    binary=bytearray()
    def write(path,obj):
        jar.writestr(path+'.json',json.dumps(obj,ensure_ascii=False).encode('utf8'))
    for i,(stem,name,*colors) in enumerate(THEMES):
        prefix='everterra_c9:block/'+stem+'_'
        labels=[('earth','Đất'),('masonry','Gạch'),('skystone','Đá trời'),
                ('strata','Đá vân'),('lantern',c9_lanterns.NAMES[i])]
        for kind,label in labels:
            key=stem+'_'+kind
            code='everterra_c9:'+key
            model=prefix+kind
            en['block.everterra_c9.'+key]=key.replace('_',' ').title()
            vi['block.everterra_c9.'+key]=label if kind=='lantern' else label+' '+name
            variants=[]
            for v in range(3 if kind=='earth' else 1):
                suffix='' if not v else '_'+str(v)
                variants.append({'model':model+suffix})
                if kind=='lantern':
                    obj=c9_lanterns.mesh(i,prefix,binary)
                else:
                    jar.writestr(assets+'textures/block/'+key+suffix+'.png',png(i,kind,colors,v))
                    obj={'parent':'minecraft:block/cube_all','textures':{'all':model+suffix}}
                    if kind=='earth':
                        if v==0:jar.writestr(assets+'textures/block/'+key+'_side.png',png(i,'earth_side',colors))
                        obj={'parent':'minecraft:block/cube_bottom_top',
                             'textures':{'bottom':prefix+'strata','top':model+suffix,'side':model+'_side'}}
                write(assets+'models/block/'+key+suffix,obj)
            write(assets+'blockstates/'+key,{'variants':{'':variants if len(variants)>1 else variants[0]}})
            write(assets+'items/'+key,{'model':{'type':'minecraft:model','model':model}})
            write(data+key,{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':code}],
                'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
    jar.writestr('c9/lanterns.bin',binary)
    friezes(jar,{'en_us':en,'vi_vn':vi})
