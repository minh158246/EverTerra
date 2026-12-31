from pathlib import Path
import json,zipfile,hashlib,shutil,sys,struct
root=Path(__file__).resolve().parents[2]
if len(sys.argv)!=3: raise SystemExit('Usage: python build_c9_p14423_art.py <P144.22 release folder with modules/> <new output folder>')
base=Path(sys.argv[1]).resolve()/'modules';folder=Path(sys.argv[2]).resolve()
if folder.exists(): raise SystemExit('Choose a fresh output folder')
folder.mkdir(parents=True)
sys.path.insert(0,str(root/'tools/height14400'))
from c9_materials import THEMES,CARVINGS
from c9_pixel_materials import material,bark,BARK
out=folder/'modules';out.mkdir(exist_ok=True)
source=next(base.glob('everterra-c9*.jar'));target=out/'everterra-c9-1.0.0-preview.144.23.jar'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(source)=='fe097e0414b577ebf23afbb6101d1b58c1afd63c20aa2b2aa55f2e5e2b87209f'
textures={}
for i,(name,*_) in enumerate(THEMES):
 for kind in ['earth','earth_side','strata','masonry','skystone','frieze']:
  for v in range(3 if kind=='earth' else 1):
   key=name+'_'+kind+('' if v==0 else '_'+str(v))
   textures['assets/everterra_c9/textures/block/'+key+'.png']=material(i,kind,v,CARVINGS)
for k in BARK:textures['assets/everterra_next/textures/block/'+k+'.png']=bark(k)
with zipfile.ZipFile(source) as a,zipfile.ZipFile(target,'w',zipfile.ZIP_DEFLATED) as b:
 assert set(textures)<=set(a.namelist())
 for info in a.infolist():
  data=a.read(info.filename)
  if info.filename in textures:data=textures[info.filename]
  elif info.filename=='fabric.mod.json':
   meta=json.loads(data);meta['version']='1.0.0-preview.144.23';data=json.dumps(meta,ensure_ascii=False,indent=2).encode()
  b.writestr(info,data)
for f in base.glob('*.jar'):
 if f!=source:shutil.copyfile(f,out/f.name)
with zipfile.ZipFile(source) as a,zipfile.ZipFile(target) as b:
 assert a.namelist()==b.namelist() and b.testzip() is None
 changed={k for k in a.namelist() if a.read(k)!=b.read(k)}
 assert changed==set(textures)|{'fabric.mod.json'},(changed-set(textures),set(textures)-changed)
 for k in textures:
  n=32 if 'everterra_next' in k else 16
  assert struct.unpack('>II',b.read(k)[16:24])==(n,n)
 assert len(set(textures.values()))==len(textures)
 print('PASS',len(textures),'original textures,',len(a.namelist())-len(changed),'entries identical; no gameplay or model changes.',flush=True)
(folder/'SHA256.txt').write_text(''.join(sha(f)+'  '+f.name+'\n' for f in sorted(out.glob('*.jar'))))
print('CANDIDATE',target,sha(target),flush=True)
