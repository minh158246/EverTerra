from pathlib import Path
import zipfile,json,hashlib,io,shutil,sys
root=Path.cwd();tag=sys.argv[1]
prior=root/'build/c9-mythic-realms-dev3-nidhogg/release'
new=root/f'build/c9-mythic-realms-dev3-legendary-{tag}/release';new.mkdir(parents=True,exist_ok=False)
wolf=root/f'fenrir/build/{tag}/fenrir-c9-{tag}+mc26.3.jar'
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
expected={l.split()[1]:l.split()[0] for l in (prior/'SHA256.txt').read_text().splitlines() if l}
assert sha(wolf) in (wolf.parent/'SHA256.txt').read_text()
inner='META-INF/jars/'+wolf.name
for p in prior.glob('*.jar'):
 assert sha(p)==expected[p.name]
 if not p.name.startswith('everterra-c9-'):
  shutil.copy2(p,new/p.name);continue
 dest=new/f'everterra-c9-1.0.0-preview.144.25-MythicRealms-dev3-Legendary-{tag}.jar'
 with zipfile.ZipFile(p) as source,zipfile.ZipFile(dest,'w') as target:
  md=json.loads(source.read('fabric.mod.json'))
  old=next(x['file'] for x in md['jars'] if 'fenrir-' in x['file'])
  md['jars']=[{'file':inner} if x['file']==old else x for x in md['jars']]
  md['custom']['everterra:release']='MythicRealms-dev3-Legendary-'+tag
  for info in source.infolist():
   if info.filename==old:continue
   target.writestr(info,json.dumps(md,separators=(',',':')).encode() if info.filename=='fabric.mod.json' else source.read(info.filename))
  target.writestr(inner,wolf.read_bytes(),compress_type=zipfile.ZIP_STORED)
 with zipfile.ZipFile(p) as a,zipfile.ZipFile(dest) as b:
  assert b.testzip() is None
  for n in a.namelist():
   if n not in [old,'fabric.mod.json']:assert a.read(n)==b.read(n),n
  assert b.read(inner)==wolf.read_bytes()
  print('Embedded gear candidate SHA',sha(wolf),'Nidhogg unchanged')
jars=sorted(new.glob('*.jar'));assert len(jars)==7
(new/'SHA256.txt').write_text(''.join(f'{sha(p)}  {p.name}\n' for p in jars))

