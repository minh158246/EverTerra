"""Offline Mastercraft art renderer: authored per-piece projection maps + actual shaped geometry.
No PBR, random noise, shader pack, particles or game integration.
Projection maps are approval assets, not a finalized Minecraft UV bake."""
from pathlib import Path
import studio as S,revision_render as Old
import numpy as np, math, json, io, zipfile
from PIL import Image,ImageDraw,ImageFilter
from studio import normalize
HERE=Path(__file__).resolve().parent
OUT=HERE.parent/'mastercraft-visual';OUT.mkdir(exist_ok=True)
CENTERS={'athena':4.8,'ares':-4.0,'hephaestus':-15.3,'hermes':-21.5}
MAPS={}
def register(key,model,atlas):
 arr=np.asarray(Image.open(atlas).convert('RGB'),np.float32)/128
 assert arr.shape==(256,256,3),arr.shape
 MAPS[key]=arr
 for f in model.faces:
  f.paint_piece=key;f.paint_v=f.v.copy();f.paint_n=f.n.copy()
 return model
def tag_previous(key,model):
 for f in model.faces:
  f.paint_piece='previous';f.paint_v=f.v.copy();f.paint_n=f.n.copy()
 return model
def transform(model,poses):
 m=model.transformed(model.name,poses)
 # Preserve original object coordinates on each triangle for pose-correct painted maps.
 for src,dst in zip(model.faces,m.faces):
  if hasattr(src,'paint_piece'):
   dst.paint_piece=src.paint_piece;dst.paint_v=src.paint_v;dst.paint_n=src.paint_n
 return m
def stance(models,armed=False):
 poses={'arm_l':(S.rotation((0,0,5)),np.array((5.,-2,0))),
        'arm_r':(S.rotation((0,0,-20 if armed else -5)),np.array((-5.,-2,0))),
        'leg_l':(S.rotation((0,0,2.1)),np.array((2.,-12,0))),
        'leg_r':(S.rotation((0,0,-2.1)),np.array((-2.,-12,0)))}
 return [transform(m,poses)for m in models]
def sample(f,a,b,c):
 key=getattr(f,'paint_piece','')
 if key=='previous':
  v=f.paint_v;world=a[:,:,None]*v[0]+b[:,:,None]*v[1]+c[:,:,None]*v[2]
  pattern=Old.sample_tile(f,world)
  return pattern[:,:,None] if isinstance(pattern,np.ndarray) else pattern
 if key not in MAPS:return 1.0
 v=f.paint_v;n=f.paint_n
 # The four views are deliberate directional paintings, sampled nearest at 6 texels/model px.
 k=int(np.argmax(np.abs(n)))
 if k==1:return 1.0 # no mismatched projected forehead pattern on roof; use geometry shading.
 if k==0:
  x=2;offx=0 if n[0]<0 else 128;offy=128
 else:
  x=0;offx=0 if n[2]<0 else 128;offy=0
 X=a*v[0,x]+b*v[1,x]+c*v[2,x];Y=a*v[0,1]+b*v[1,1]+c*v[2,1]
 u=np.clip(np.floor(64+6*X+.5).astype(int),0,127)+offx
 vv=np.clip(np.floor(64+6*(CENTERS[key]-Y)+.5).astype(int),0,127)+offy
 return MAPS[key][vv,u]
def base_color(f):
 # color-correct only the new approval models, preserve original distinct deity identities
 rgb=np.asarray(f.rgb,np.float32)
 if getattr(f,'paint_piece','') not in MAPS:return rgb
 fam=Old.family(f.mat,f.rgb)
 # antique gold ramp: warm shadows, pale rich edge; silver cool neutral; rich dark bronze.
 if fam=='gold':
  # retain named dark recesses, increase midtone gold saturation and tame orange-yellow
  l=rgb.mean()
  if l>90:rgb=rgb*.94+np.array([12,10,3])
 elif fam=='light':
  rgb=rgb*.95+np.array([3,6,10])
 elif fam=='red':
  rgb=rgb*np.array([1.10,.99,1.02])+np.array([5,0,1])
 elif fam=='dark':
  rgb=rgb*1.05+np.array([3,2,3])
 return np.clip(rgb,0,255)
# Actual mesh rasterization from common studio, replacing smooth studio gradients with
# deliberate per-piece painted texture sampling. Lighting is stable from both directions.
source=(HERE/'studio.py').read_text(encoding='utf-8')
start=source.index('def render(');end=source.index('FONT_PATH=',start)
code=source[start:end].replace('ss=1.25','ss=1.0').replace('scale_override=None):','scale_override=None,geometry_only=False):')
s=code.index('  d=.52+');e=code.index('  if f.alpha<.999:',s)
code=code[:s]+'''  # Subtle normal-based flat lighting; avoid large low-poly gemstone color jumps.
  d=.77+.23*max(0,n@key)+.065*max(0,n@fill)+.065*max(0,n@rim)
  d=round(d*20)/20
  if geometry_only:
   rgb=np.clip(np.array([162.,165.,171.])*d,0,255)
  else:
   pattern=sample(f,a,b,c)
   rgb=np.clip(base_color(f)*d*pattern,0,255)
'''+code[e:]
# Keep actual skin pixel faces and painted map filtering nearest, no spec/glow.
code=code.replace('Image.Resampling.LANCZOS','Image.Resampling.NEAREST')
exec(code,globals())
def old_render(models,w,h,**kw):
 return Old.render(models,w,h,**kw)

