"""Reference-led approval render. Same geometric triangles and per-piece hand-painted maps.
Metal ramp is color grading of the local painted texel, not specular, glow, shader or noise."""
from pathlib import Path
import studio as S,mastercraft_render as M,revision_render as Old
import numpy as np, math, json, io, zipfile
from PIL import Image,ImageDraw,ImageFilter
from studio import normalize
HERE=Path(__file__).resolve().parent;OUT=HERE.parent/'reference-visual';OUT.mkdir(exist_ok=True)
MAPS=M.MAPS;CENTERS=M.CENTERS
def register(key,model,atlas,previous=False):
 if previous:
  CENTERS['prev_'+key]=CENTERS[key];key='prev_'+key
 return M.register(key,model,atlas)
def stance(models,armed=False):return M.stance(models,armed)
def sample(f,a,b,c):return M.sample(f,a,b,c)
def metal_ramp(f,pattern,d):
 rgb=M.base_color(f)
 if getattr(f,'paint_piece','') not in MAPS:return np.clip(rgb*d,0,255)
 # Use the artist's value map to shift the metal hue, with 5 discrete material bands.
 # No procedural texture noise; accents are limited to authored marks.
 s=np.mean(pattern,axis=2) if isinstance(pattern,np.ndarray) else float(pattern)
 q=np.clip(np.round((s-1)*10)/10,-.38,.38)
 fam=Old.family(f.mat,f.rgb)
 l=np.mean(rgb)
 shift={
  'gold':np.array([11.,14.,19.]),'light':np.array([12.,9.,4.]),
  'red':np.array([8.,4.,-1.]),'dark':np.array([4.,5.,6.]),'cloth':np.array([1.,1.,2.])
 }.get(fam,np.zeros(3))
 # Shadows receive slight warm/cool tint, highlights pale metallic edge without bloom.
 extra=q[:,:,None]*shift*1.55 if isinstance(q,np.ndarray) else q*shift*1.55
 if fam=='gold' and l>90:
  rgb=rgb+np.array([2.,1.,-1.])
 return np.clip(rgb*d*pattern+extra,0,255)
source=(HERE/'studio.py').read_text(encoding='utf-8')
start=source.index('def render(');end=source.index('FONT_PATH=',start)
code=source[start:end].replace('ss=1.25','ss=1.0').replace('scale_override=None):','scale_override=None,geometry_only=False):')
s=code.index('  d=.52+');e=code.index('  if f.alpha<.999:',s)
code=code[:s]+'''  # Controlled Minecraft-like ambient/key lighting; preserve readable torchless gold.
  d=.72+.26*max(0,n@key)+.075*max(0,n@fill)+.065*max(0,n@rim)
  d=round(d*16)/16
  if geometry_only:
   rgb=np.clip(np.array([162.,165.,171.])*d,0,255)
  else:
   pattern=sample(f,a,b,c)
   rgb=metal_ramp(f,pattern,d)
'''+code[e:]
code=code.replace('Image.Resampling.LANCZOS','Image.Resampling.NEAREST')
exec(code,globals())
