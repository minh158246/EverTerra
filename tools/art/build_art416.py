"""Build reversible item visual pack and optional local module overlays.
Only assets listed in three art manifests. P144.14 gameplay and all names/models outside those paths byte-identical.
"""
from pathlib import Path
import json,zipfile,hashlib,copy,shutil
root=Path(__file__).resolve().parents[2];out=root/'build/art416-final';out.mkdir(parents=True,exist_ok=True)
old=root/'build/c9-p144.14/modules';sha=lambda b:hashlib.sha256(b).hexdigest()
checks={n:h for h,n in (l.split('  ') for l in (old.parent/'SHA256.txt').read_text().splitlines())}
for n,h in checks.items():assert sha((old/n).read_bytes())==h
manifest=[];entry={};owner={};overrides={}
for group in ['art415-access64','art416-ritual','art416-light']:
 for change in json.loads((root/'build'/group/'manifest.json').read_text()):
  assert change['path'] not in overrides;overrides[change['path']]=change
for group in ['access','material','ritual']:
 for r in json.loads((root/f'build/art415-{group}/manifest.json').read_text()):
  p=root/r['path'];name=r['path'].split('/resources/')[1]
  assert name.startswith('assets/everterra_next/') and name not in entry,(name,'overlap')
  data=p.read_bytes();later=overrides.get(r['path']);
  if later:
   assert later['sha256Before']==r['sha256After'],p
   r['sha256After']=later['sha256After']
  assert sha(data)==r['sha256After'],p
  entry[name]=data;owner[name]='c9' if r['path'].startswith('src/c9/') else 'mythology'
  manifest.append(r)
assert len(entry)==129,len(entry)
pack=out/'EverTerra-Art416-Items-and-Relics.zip'
with zipfile.ZipFile(pack,'w',zipfile.ZIP_DEFLATED) as z:
 z.writestr('pack.mcmeta',json.dumps({'pack':{'description':'EverTerra Art416 — original relics, materials & accessories; gameplay unchanged','min_format':[97,1],'max_format':[97,1]}},indent=2))
 for name,data in sorted(entry.items()):z.writestr(name,data)
with zipfile.ZipFile(pack) as z:
 assert z.testzip() is None and all(z.read(k)==v for k,v in entry.items())
# Local overlay is an alternative to the resource pack, same embedded module version for
# direct drop-in replacement; filenames differ to distinguish it, never co-install copies.
dest=out/'integrated-modules';dest.mkdir(exist_ok=True)
for p in old.glob('*.jar'):
 kind='c9' if '-c9-' in p.name else 'mythology' if '-mythology-' in p.name else None
 if kind is None:shutil.copy2(p,dest/p.name);continue
 target=dest/(p.stem+'-Art416.jar');data={k:v for k,v in entry.items() if owner[k]==kind}
 with zipfile.ZipFile(p) as a:
  assert all(k in a.namelist() for k in data)
  with zipfile.ZipFile(target,'w',zipfile.ZIP_DEFLATED) as w:
   for x in a.infolist():w.writestr(copy.copy(x),data.get(x.filename,a.read(x.filename)))
  with zipfile.ZipFile(target) as w:
   assert w.testzip() is None
   changes={n for n in a.namelist() if a.read(n)!=w.read(n)}
   assert changes==set(data),(kind,len(changes),len(data))
print('Art416 pack',pack.stat().st_size,sha(pack.read_bytes()),'assets',len(entry))
(out/'manifest.json').write_text(json.dumps(manifest,indent=2))
(out/'integrated-SHA256.txt').write_text(''.join(sha(p.read_bytes())+'  '+p.name+'\n' for p in sorted(dest.glob('*.jar'))))
# 65 unique item icons, excluding side PNGs.
ids=[]
for k in entry:
 if '/textures/item/' in k and k.endswith('.png') and not k.endswith('_side.png'):
  ids.append(Path(k).stem)
  import struct
  assert struct.unpack('>II',entry[k][16:24])==(64,64),(k,'not 64px')
assert len(ids)==65 and len(set(ids))==65,(len(ids),len(set(ids)))
(out/'item-ids.json').write_text(json.dumps(sorted(ids),indent=2))
