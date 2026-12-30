from pathlib import Path
import json,zipfile,hashlib,subprocess,copy
r=Path.cwd();base=r/'build/preview131-combat-b/everterra-next-1.0.0-preview-131-olympian-combat.jar';assert hashlib.sha256(base.read_bytes()).hexdigest()=='99036669bf99b01b810437d2bd99d9dfcccb45c8df223bdee51dc49292d87c98'
stage=r/'build/preview132-item-art';a=r/'src/main/resources';out=r/'build/preview132-inventory-a';out.mkdir(exist_ok=False);j=out/'everterra-next-1.0.0-preview-132-inventory-art.jar'
manifest=json.loads((stage/'manifest.json').read_text());staged=stage/'assets/everterra_next';assert len(manifest)==63
changes={}
for f in staged.rglob('*'):
 if f.is_file():
  dest=a/'assets/everterra_next'/f.relative_to(staged);assert dest.read_bytes()==f.read_bytes()
  changes[dest.relative_to(a).as_posix()]=dest.read_bytes()
with zipfile.ZipFile(base) as old,zipfile.ZipFile(j,'w',zipfile.ZIP_DEFLATED,compresslevel=5) as new:
 meta=json.loads(old.read('fabric.mod.json'));meta['version']='1.0.0-preview.132';changes['fabric.mod.json']=(json.dumps(meta,indent=2)+'\n').encode()
 for row in manifest:
  key='assets/everterra_next/items/'+row['id']+'.json'
  olddef=json.loads(old.read(key));newdef=json.loads(changes[key]);assert hashlib.sha256(old.read(key)).hexdigest()==row['original_item_sha256']
  assert newdef['model']['property']=='minecraft:display_context' and newdef['model']['cases'][0]['when']=='gui'
  if row['held']=='original':assert olddef['model']==newdef['model']['fallback']
 for n in old.namelist():
  if n not in changes:new.writestr(n,old.read(n))
 for n,b in changes.items():new.writestr(n,b)
with zipfile.ZipFile(base) as old,zipfile.ZipFile(j) as new:
 assert new.testzip() is None;A={i.filename:i.CRC for i in old.infolist()};B={i.filename:i.CRC for i in new.infolist()}
 delta={k for k in set(A)|set(B) if A.get(k)!=B.get(k)};assert delta==set(changes)
 assert all(A[k]==B[k] for k in A if k.endswith('.class') or k.startswith('assets/everterra_next/sounds/') or k.startswith('assets/everterra_next/models/entity'))
 print('PASS item-only',len(manifest),'definitions /',len(changes)-len(manifest)-1,'new assets; all original classes, boss models, sounds byte-identical')
subprocess.run(['python','tools/modules/package_modules.py',str(j),str(out/'modules')],check=True)
print('P132 SHA256',hashlib.sha256(j.read_bytes()).hexdigest())

