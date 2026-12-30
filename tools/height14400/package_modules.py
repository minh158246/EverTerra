from pathlib import Path
import zipfile,json,shutil,hashlib,sys
root=Path.cwd()
src=root/'build/preview132-inventory-a/modules'
out=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else root/'build/preview133-height14400-c/modules'
for old in src.glob('*.jar'):
    dest=out/old.name
    if 'core-' in old.name or 'world-' in old.name:
        key='assets/everterra_next/lang/en_us.json' if 'core-' in old.name else 'data/everterra_next/dimension_type/nine_heavens.json'
        with zipfile.ZipFile(old) as a, zipfile.ZipFile(dest,'w') as b:
            for i in a.infolist():
                d=a.read(i.filename)
                if i.filename==key:
                    v=json.loads(d)
                    if 'world-' in old.name: v.update(height=16432,logical_height=16432)
                    else: v['generator.everterra_next.nine_heavens']='EverTerra: Nine Heavens (Height 14,400)'
                    d=(json.dumps(v,ensure_ascii=False,indent=2)+'\n').encode()
                b.writestr(i,d)
        with zipfile.ZipFile(old) as a,zipfile.ZipFile(dest) as b:
            A={i.filename:i.CRC for i in a.infolist()};B={i.filename:i.CRC for i in b.infolist()}
            assert {n for n in set(A)|set(B) if A.get(n)!=B.get(n)}=={key}
    else: shutil.copy2(old,dest)
files=sorted(out.glob('*.jar'))
assert len(files)==5
manifest=[dict(file=p.name,size=p.stat().st_size,sha256=hashlib.sha256(p.read_bytes()).hexdigest()) for p in files]
(out/'manifest.json').write_text(json.dumps({'profile':'height14400','experimental':True,'world_min_y':-2032,'world_max_y':14399,'max_horizontal':8000000,'modules':manifest},indent=2)+'\n')
print('PASS five modules, P132 class/sound/model assets retained; only two data changes and new safety addon')

