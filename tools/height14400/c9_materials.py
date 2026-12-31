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
    # P144.23: original material-specific 16px textures; generated straight into mod JAR.
    from c9_pixel_materials import material
    return material(i,kind,variant,CARVINGS)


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
