"""Recessed stone panels. Thick rails cast real shadows across a sunken carved face."""
import json
from c9_materials import THEMES, png


def relief(texture):
    elements=[]
    def box(x,y,z,a,b,c):
        faces={}
        for direction,outer in [('up',b==16),('down',y==0),('east',a==16),('west',x==0),
                                ('south',c==16),('north',z==0)]:
            f={'texture':'#panel'}
            if outer:f['cullface']=direction
            faces[direction]=f
        elements.append({'from':[x,y,z],'to':[a,b,c],'faces':faces})
    box(0,0,0,16,3,16)
    box(0,13,0,16,16,16)
    box(2,3,2,14,13,14)
    for x in (0,14):
        for z in (0,14):box(x,3,z,x+2,13,z+2)
    return {'parent':'minecraft:block/block','textures':{'particle':texture,'panel':texture},'elements':elements}
def emit(jar,langs):
    a='assets/everterra_c9/'; data='data/everterra_c9/loot_table/blocks/'
    def write(path,o):jar.writestr(path+'.json',json.dumps(o,ensure_ascii=False).encode('utf8'))
    label=['Cinder Kiln','Umbra Sepulchre','Midgard Timber','Taixu Rift','Kunlun Cloud','Penglai Tide','Olympian Key','Shanhai Fang','Sakura Crest','Astral Star']
    for i,(stem,realm,*colors) in enumerate(THEMES):
        key=stem+'_frieze';model='everterra_c9:block/'+key;code='everterra_c9:'+key
        langs['en_us']['block.everterra_c9.'+key]=label[i]+' Frieze'
        langs['vi_vn']['block.everterra_c9.'+key]='Phù điêu '+realm
        jar.writestr(a+'textures/block/'+key+'.png',png(i,'frieze',colors))
        write(a+'blockstates/'+key,{'variants':{'':{'model':model}}})
        write(a+'models/block/'+key,relief(model))
        write(a+'items/'+key,{'model':{'type':'minecraft:model','model':model}})
        write(data+key,{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':code}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
    for n,lang in langs.items():write(a+'lang/'+n,lang)
