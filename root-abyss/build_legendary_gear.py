from pathlib import Path
import sys,subprocess,shutil,hashlib,json,zipfile
home=Path(__file__).resolve().parent;root=home.parent
sys.path.insert(0,str(root/'lowspec-chunks-c9'))
from build import compile_java,pack
tag=sys.argv[1]
dest=home/'build'/tag;dest.mkdir(exist_ok=False)
prior=home/'build/alpha9'
res=dest/'assets';shutil.copytree(prior/'assets',res)
subprocess.run([sys.executable,home/'legendary_art.py',res],check=True)
shutil.copytree(home/'back-slot-assets',res,dirs_exist_ok=True)
mx=res/'abyss.mixins.json'; md=json.loads(mx.read_text());md['client']=['RootGearFlightPoseMixin','RootGearDirectionalFlightMixin','RootGearFlightLegMixin','RootGearClawFirstPersonMixin','RootGearClawFirstPersonGameMixin'];mx.write_text(json.dumps(md,separators=(',',':')))
lang=res/'assets/everterra_abyss/lang/en_us.json'; ld=json.loads(lang.read_text(encoding='utf8'));ld.update({'key.everterra_abyss.corpsewing_activate':'Corpsewing: Takeoff / Abyssal Surge','key.categories.everterra_abyss.wing_controls':'EverTerra Wings'});lang.write_text(json.dumps(ld,ensure_ascii=False),encoding='utf8')
manifest=res/'fabric.mod.json';d=json.loads(manifest.read_text(encoding='utf8'));d['version']='0.1.0-'+tag;manifest.write_text(json.dumps(d,ensure_ascii=False),encoding='utf8')
compile_java(list((home/'java').rglob('*.java')),dest/'classes',sorted((root/'build/c9-verified-p25-g/modules').glob('*.jar')))
old=prior/'everterra-root-abyss-0.1.0-alpha9+mc26.3.jar'
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(old)=='212359ab8792bfaa7a60bf28c86c7344390116f9cc9f8fcc2dfe74a9f8b9daca'
# All previously approved boss classes except the two registration entrypoints preserved.
with zipfile.ZipFile(old) as a:
 for n in a.namelist():
  if n.endswith('.class') and n not in ('abyss/RootAbyss.class','abyss/AbyssClient.class'):
   p=dest/'classes'/n;p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(a.read(n))
jar=dest/f'everterra-root-abyss-0.1.0-{tag}+mc26.3.jar'
pack(dest/'classes',jar,res)
with zipfile.ZipFile(old) as a,zipfile.ZipFile(jar) as b:
 assert not (set(a.namelist())-set(b.namelist()))
 changed=[n for n in a.namelist() if a.read(n)!=b.read(n)]
 assert set(changed)<={'abyss/RootAbyss.class','abyss/AbyssClient.class','fabric.mod.json','abyss.mixins.json','assets/everterra_abyss/lang/en_us.json'},changed
 added=set(b.namelist())-set(a.namelist());assert all(n.startswith(('abyss/RootGear','abyss/GearRootFx','abyss/mixin/RootGearFlightPoseMixin','abyss/mixin/RootGearDirectionalFlightMixin','abyss/mixin/RootGearFlightLegMixin','abyss/mixin/RootGearClawFirstPersonMixin','abyss/mixin/RootGearClawFirstPersonGameMixin','assets/everterra_abyss/','data/everterra_abyss/','data/trinkets/')) for n in added)
 assert b.testzip() is None
 print('Nidhogg gear candidate',sha(jar),'changed',changed,'added',len(added))
# Embed new child into alpha41 C9 (Fenrir approved preview remains byte-identical).
src=root/'build/c9-mythic-realms-dev3-legendary-alpha41/release'
out=root/f'build/c9-mythic-realms-dev3-nidhogg-legendary-{tag}/release';out.mkdir(parents=True,exist_ok=False)
expected={l.split()[1]:l.split()[0].lower() for l in (src/'SHA256.txt').read_text().splitlines() if l}
inner='META-INF/jars/'+jar.name
for p in src.glob('*.jar'):
 assert sha(p)==expected[p.name]
 if not p.name.startswith('everterra-c9-'):
  if p.name.startswith('everterra-core-'):
   replacement=root/'build/pantheon-native-latest-20270102/candidate'/p.name
   assert sha(replacement)=='8ebe2b47a4b75d999552bb4c2a6f2141eec4c80f5576a5cef01c9b4cd312a4d7'
   shutil.copy2(replacement,out/p.name)
   print('Core: latest four Olympian armor meshes integrated; mechanics unchanged')
  else:shutil.copy2(p,out/p.name)
  continue
 target=out/f'everterra-c9-1.0.0-preview.144.25-MythicRealms-dev3-NidhoggLegendary-{tag}.jar'
 with zipfile.ZipFile(p) as a,zipfile.ZipFile(target,'w') as b:
  md=json.loads(a.read('fabric.mod.json'));oldn=next(x['file'] for x in md['jars'] if 'root-abyss-' in x['file'])
  assert hashlib.sha256(a.read(oldn)).hexdigest()==sha(old)
  md['jars']=[{'file':inner} if x['file']==oldn else x for x in md['jars']]
  md['custom']['everterra:release']='MythicRealms-dev3-NidhoggLegendary-'+tag
  for info in a.infolist():
   if info.filename==oldn:continue
   b.writestr(info,json.dumps(md,separators=(',',':')).encode() if info.filename=='fabric.mod.json' else a.read(info.filename))
  b.writestr(inner,jar.read_bytes(),compress_type=zipfile.ZIP_STORED)
 with zipfile.ZipFile(p) as a,zipfile.ZipFile(target) as b:
  for n in a.namelist():
   if n not in (oldn,'fabric.mod.json'):assert a.read(n)==b.read(n),n
  assert b.read(inner)==jar.read_bytes() and b.testzip() is None
  print('C9 embeds new root gear; Fenrir alpha41 and old C9 unchanged')
jars=sorted(out.glob('*.jar'));assert len(jars)==7
(out/'SHA256.txt').write_text(''.join(f'{sha(p)}  {p.name}\n' for p in jars))






