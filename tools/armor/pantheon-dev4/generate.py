from pathlib import Path
import importlib,json,struct,sys,math
ROOT=Path(__file__).resolve().parents[2]
HERE=Path(__file__).resolve().parent
CONCEPTS=HERE/'concepts'
sys.path.insert(0,str(CONCEPTS))
import studio as S,structural_render as R,mastercraft_render as M
import numpy as np
from PIL import Image
OUT=HERE/'assets'
JOINT={'head':0,'body':1,'arm_r':2,'arm_l':3,'leg_r':4,'leg_l':5,'cheek_r':0,'cheek_l':0,'crest':0,'wing_-1':0,'wing_1':0}
MODULES={'athena':'enclosing_athena','ares':'refined_ares','hephaestus':'fitted_hephaestus','hermes':'refined_hermes'}
GLOW={'athena':('sapphire faceted eye',),'ares':('blood_channel_inside_rib',),'hephaestus':('_emissive_optional',),'hermes':('shin_sapphire_crest','clamshell_wind_inlay')}
def mesh(key,faces):
 out=bytearray(b'DPA1')
 out.extend(struct.pack('>I',len(faces)*3))
 for f in faces:
  assert f.joint in JOINT,(key,f.joint)
  k=int(np.argmax(np.abs(f.n)));n=np.asarray(f.n,np.float32)
  rgb=np.clip(np.round(M.base_color(f)*255./200.),0,255).astype(np.uint32)
  argb=(255<<24)|(int(rgb[0])<<16)|(int(rgb[1])<<8)|int(rgb[2])
  for v in f.v:
   if k==1:u=w=.5/256
   else:
    ix=2 if k==0 else 0
    ox=(128 if n[0]>0 else 0) if k==0 else (128 if n[2]>0 else 0)
    oy=128 if k==0 else 0
    u=(ox+64+6*float(v[ix])+.5)/256
    w=(oy+64+6*(R.CENTERS[key]-float(v[1]))+.5)/256
   assert 0<=u<=1 and 0<=w<=1,(key,f.name,u,w)
   out.extend(struct.pack('>B8fI',JOINT[f.joint],float(v[0]),float(v[1]),float(v[2]),float(n[0]),float(n[1]),float(n[2]),u,w,argb))
 assert len(out)==8+len(faces)*3*37
 return out
results={}
for key,module in MODULES.items():
 mod=importlib.import_module(module)
 atlas=OUT/(key+'-authored.png');mod.paint(atlas)
 model=R.register(key,mod.build(),atlas)
 tex=np.asarray(Image.open(atlas).convert('RGB'),np.float32).copy()
 tex[0,0,:]=128
 mapped=np.clip(np.round(tex/128.*200.),0,255).astype(np.uint8)
 Image.fromarray(mapped,'RGB').save(OUT/(key+'.png'))
 faces=[f for f in model.faces if f.alpha>=.999]
 glow=[f for f in faces if any(t in f.name.lower() for t in GLOW[key])]
 # Keep the old resource-driven, tiny active-only glow on existing gems and seams,
 # with no new mesh, paint or altered gameplay behavior.
 (OUT/(key+'.mesh')).write_bytes(mesh(key,faces))
 (OUT/(key+'.glow')).write_bytes(mesh(key,glow))
 results[key]={'source':module+'.py','triangles':len(faces),'filtered_transparent_triangles':len(model.faces)-len(faces),'glow_triangles':len(glow),'jointCounts':{j:sum(f.joint==j for f in faces) for j in JOINT},'atlas':'256x256'}
(OUT/'NATIVE-DATA-STATS.json').write_text(json.dumps(results,indent=2),encoding='utf8')
print(json.dumps(results,indent=2),flush=True)
