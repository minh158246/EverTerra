"""Structural redesign preview: restrained directional material ramp, painted nearest texels.
The directional light is identical for old/new and independent of the viewing camera."""
from pathlib import Path
import studio as S, mastercraft_render as M, reference_render as Base, revision_render as Old
import numpy as np, math, json, io, zipfile
from PIL import Image,ImageDraw,ImageFilter
from studio import normalize
HERE=Path(__file__).resolve().parent;OUT=HERE.parent/'mythic-structural-redesign';OUT.mkdir(exist_ok=True)
MAPS=M.MAPS;CENTERS=M.CENTERS
register=Base.register
stance=Base.stance
sample=Base.sample
def light_material(f,pattern,n,d):
 rgb=M.base_color(f)
 if getattr(f,'paint_piece','') not in MAPS:return np.clip(rgb*d,0,255)
 fam=Old.family(f.mat,f.rgb)
 # Restrained pigment ramps: steel has cool pale facing planes and dense cold recesses;
 # warm gold reflects champagne rather than saturated ochre. No emissive/high-gloss shader.
 intensity=float(np.round((max(0,n@np.array([-.27,.83,-.48]))**3)*8)/8)
 ramp={'gold':np.array([34.,28.,14.]),'light':np.array([15.,21.,25.]),
       'dark':np.array([18.,23.,29.]),'red':np.array([18.,8.,6.]),
       'cloth':np.array([4.,4.,5.])}.get(fam,np.zeros(3))
 # Authored atlas samples are nearest-neighbor, not generated with random texture noise.
 # Do not allow painted highlights to wash out silver or turn black steel into plain gray.
 return np.clip(rgb*d*pattern+intensity*ramp,0,255)
source=(HERE/'studio.py').read_text(encoding='utf-8')
start=source.index('def render(');end=source.index('FONT_PATH=',start)
code=source[start:end].replace('ss=1.25','ss=1.0').replace('scale_override=None):','scale_override=None,geometry_only=False):')
s=code.index('  d=.52+');e=code.index('  if f.alpha<.999:',s)
code=code[:s]+'''  # Fixed game-like directional light on actual facets, no camera-dependent specular.
  d=.61+.36*max(0,n@key)+.13*max(0,n@fill)+.09*max(0,n@rim)
  d=round(d*16)/16
  if geometry_only:
   rgb=np.clip(np.array([164.,167.,173.])*d,0,255)
  else:
   pattern=sample(f,a,b,c)
   rgb=light_material(f,pattern,n,d)
'''+code[e:]
code=code.replace('Image.Resampling.LANCZOS','Image.Resampling.NEAREST')
exec(code,globals())

