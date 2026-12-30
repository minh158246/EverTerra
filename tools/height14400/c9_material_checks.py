"""Check artwork, block bindings, collisions, and preservation of authored C9 content in the actual JAR."""
from pathlib import Path
import json,struct,sys,zipfile
from verified_c9 import verify
from c9_materials import THEMES

old=verify(Path(sys.argv[1]))
release=Path(sys.argv[2])
new=verify(release)
assert all(old[k].read_bytes()==new[k].read_bytes() for k in new if k!='everterra_c9')
ns='assets/everterra_c9/'
with zipfile.ZipFile(new['everterra_c9']) as z,zipfile.ZipFile(old['everterra_c9']) as prior:
    def load(k):return json.loads(z.read(k+'.json'))
    assert z.testzip() is None
    assert len(set(z.namelist()))==len(z.namelist())
    protected=[k for k in prior.namelist() if k.startswith(('assets/everterra_next/',ns+'sounds','c9/','data/everterra_next/'))]
    assert all(prior.read(k)==z.read(k) for k in protected)
    names={stem+'_'+kind for stem,*_ in THEMES for kind in ('earth','strata','masonry','frieze','skystone','lantern')}
    for suffix in ('items','blockstates'):
        assert {Path(k).stem for k in z.namelist() if k.startswith(ns+suffix+'/')}==names
    for n in ('en_us','vi_vn'):
        assert set(load(ns+'lang/'+n))=={'block.everterra_c9.'+k for k in names}
    def model(path):
        m=load(ns+'models/'+path.split(':')[1])
        for v in m['textures'].values():
            p=ns+'textures/'+v.split(':')[1]+'.png'
            data=z.read(p)
            assert struct.unpack('>II',data[16:24])==(16,16),p
        return m
    for k in names:
        item=load(ns+'items/'+k)['model']['model']
        assert item=='everterra_c9:block/'+k
        v=load(ns+'blockstates/'+k)['variants']['']
        for variant in v if isinstance(v,list) else [v]:model(variant['model'])
        assert load('data/everterra_c9/loot_table/blocks/'+k)['pools'][0]['entries'][0]['name']=='everterra_c9:'+k
    raw=iter(z.read('c9/lanterns.bin'))
    shapes=set()
    for stem,*_ in THEMES:
        mesh=model('everterra_c9:block/'+stem+'_lantern')['elements']
        assert next(raw)==len(mesh)
        coords=tuple(tuple(e['from']+e['to']) for e in mesh)
        assert all(next(raw)==v for e in coords for v in e)
        shapes.add(coords)
        assert len(model('everterra_c9:block/'+stem+'_frieze')['elements'])==7
    assert len(shapes)==10 and next(raw,None) is None
    print('PASS 60 blocks/items/drops, 2 locales, 16px textures, 10 distinct 3D lights with matching boxes, 10 recessed panels')
    print('PASS 5 unchanged modules and',len(protected),'protected sound/blueprint/data assets byte-for-byte')
