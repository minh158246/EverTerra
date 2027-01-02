"""Stage 3 actual mesh render. Deliberately painted pixel tile samples; no specular, bloom or noise.
Texel density 4/model unit; broad palette-specific marks are baked into GLB tile textures.
Not the game's renderer or a runtime asset integration."""
from pathlib import Path
import studio as S
import numpy as np, math, json, struct, io, zipfile
from PIL import Image,ImageDraw,ImageFilter
from studio import normalize
HERE=Path(__file__).resolve().parent
OUT=HERE.parent/'major-visual-revision';OUT.mkdir(exist_ok=True)
# Authored discrete metal and cloth tone maps. No random positions/noise.
def pattern(variant):
 im=Image.new('L',(32,32),100);d=ImageDraw.Draw(im)
 if variant=='light':
  d.polygon([(0,0),(13,0),(13,2),(18,2),(18,5),(22,5),(22,8),(17,8),(17,6),(10,6),(10,4),(4,4),(4,3),(0,3)],fill=115)
  d.polygon([(0,19),(7,19),(7,16),(12,16),(12,19),(18,19),(18,22),(9,22),(9,23),(0,23)],fill=87)
  d.polygon([(24,9),(31,9),(31,14),(28,14),(28,12),(24,12)],fill=92)
  d.rectangle((3,8,7,8),fill=108);d.rectangle((21,25,26,26),fill=110);d.rectangle((25,30,31,31),fill=90)
 elif variant=='gold':
  d.polygon([(0,0),(11,0),(11,2),(17,2),(17,4),(10,4),(10,3),(0,3)],fill=116)
  d.polygon([(6,12),(11,12),(11,14),(16,14),(16,16),(11,16),(11,15),(6,15)],fill=91)
  d.polygon([(18,26),(26,26),(26,23),(32,23),(32,26),(27,26),(27,30),(18,30)],fill=84)
  d.rectangle((20,7,23,7),fill=114);d.rectangle((2,24,7,25),fill=108)
 elif variant=='dark':
  d.polygon([(0,0),(11,0),(11,2),(17,2),(17,4),(9,4),(9,6),(0,6)],fill=119)
  d.polygon([(0,18),(6,18),(6,21),(13,21),(13,23),(6,23),(6,22),(0,22)],fill=85)
  d.polygon([(22,11),(31,11),(31,16),(27,16),(27,14),(22,14)],fill=111)
  d.rectangle((21,28,27,29),fill=85);d.rectangle((11,10,14,10),fill=116)
 elif variant=='red':
  d.polygon([(0,1),(9,1),(9,3),(14,3),(14,5),(9,5),(9,4),(3,4),(3,6),(0,6)],fill=115)
  d.polygon([(1,19),(8,19),(8,17),(15,17),(15,20),(10,20),(10,23),(1,23)],fill=86)
  d.rectangle((23,10,30,11),fill=112);d.rectangle((24,26,30,28),fill=91)
 else:
  # Fabric represented by restrained staggered weave groups, not shiny metal.
  for x,y in ((2,3),(16,8),(25,16),(8,25),(21,29)):d.rectangle((x,y,x+4,y+1),fill=109)
  for x,y in ((8,4),(21,12),(3,19),(13,28)):d.rectangle((x,y,x+3,y+1),fill=91)
 return np.asarray(im,dtype=np.float32)/100
TILES={f:pattern(f) for f in ('light','gold','dark','red','cloth')}
def family(mat,rgb):
 if not isinstance(mat,str):return 'dark' if np.mean(rgb)<115 else 'light'
 m=mat.lower()
 if any(v in m for v in ('cloth','fabric','navy','linen','leather','undersuit')):return 'cloth'
 if any(v in m for v in ('crimson','war_energy','red')):return 'red'
 if any(v in m for v in ('gold','copper','amber','bronze_edge')):return 'gold'
 if any(v in m for v in ('silver','ivory','cyan','blue','wind')):return 'light'
 if m in ('skin','hair','bow'):return 'none'
 r,g,b=rgb
 if r>g*1.4 and r>b*1.15:return 'red'
 if r>b*1.35 and r>120:return 'gold'
 return 'dark' if np.mean(rgb)<125 else 'light'
def texel_axis(n):
 k=int(np.argmax(np.abs(n)))
 return (2,1) if k==0 else ((0,2) if k==1 else (0,1))
def sample_tile(f,world):
 fam=family(f.mat,f.rgb)
 if fam=='none':return 1.0
 u,v=texel_axis(f.n);a=np.floor(world[:,:,u]*4).astype(np.int32)%32;b=np.floor(world[:,:,v]*4).astype(np.int32)%32
 return TILES[fam][b,a]
# Render same actual triangles using a flat game-like fixed light and nearest texels.
source=(HERE/'studio.py').read_text(encoding='utf-8')
start=source.index('def render(');end=source.index('FONT_PATH=',start)
code=source[start:end].replace('ss=1.25','ss=1.0').replace('scale_override=None):','scale_override=None,geometry_only=False):')
s=code.index('  d=.52+');e=code.index('  if f.alpha<.999:',s)
code=code[:s]+'''  d=.64+.36*max(0,n@key)+.06*max(0,n@fill)
  d=round(d*12)/12
  if geometry_only:
   rgb=np.clip(np.array([165.,169.,174.])*d,0,255)
  else:
   world=a[:,:,None]*verts[0]+b[:,:,None]*verts[1]+c[:,:,None]*verts[2]
   pattern=sample_tile(f,world)
   rgb=np.clip(f.rgb*d*(pattern[:,:,None] if isinstance(pattern,np.ndarray) else pattern),0,255)
'''+code[e:]
code=code.replace('Image.Resampling.LANCZOS','Image.Resampling.NEAREST')
code=code.replace('+.32','+.32') # keep contact occlusion, no glossy specular
exec(code,globals())
def export_glb(path,models):
 # Base color texture tile per original material; UV coordinates are in world-space / 8.
 # Nearest-neighbor filtering mirrors the preview, no glow or PBR dependency.
 data=bytearray();views=[];acc=[];materials=[];textures=[];images=[];nodes=[];meshes=[];cache={}
 def append(raw,target=None):
  while len(data)%4:data.append(0)
  d={'buffer':0,'byteOffset':len(data),'byteLength':len(raw)}
  if target:d['target']=target
  views.append(d);data.extend(raw);return len(views)-1
 def accessor(a,kind):
  n=2 if kind=='uv' else 3;a=np.asarray(a,dtype='<f4').reshape(-1,n)
  d={'bufferView':append(a.tobytes(),34962),'componentType':5126,'count':len(a),'type':'VEC2' if n==2 else 'VEC3'}
  if kind=='pos':d.update(min=a.min(0).astype(float).tolist(),max=a.max(0).astype(float).tolist())
  acc.append(d);return len(acc)-1
 for model in models:
  groups={}
  for f in model.faces:
   family_key=family(f.mat,f.rgb);k=(family_key,tuple(np.round(f.rgb,0).astype(int)))
   groups.setdefault(k,[]).append(f)
  prim=[]
  for k,faces in groups.items():
   if k not in cache:
    fam,rgb=k;tile=TILES.get(fam,np.ones((32,32),float))
    a=np.clip(np.asarray(rgb)[None,None,:]*tile[:,:,None],0,255).astype(np.uint8)
    img=Image.fromarray(a,'RGB');buf=io.BytesIO();img.save(buf,format='PNG')
    images.append({'bufferView':append(buf.getvalue()),'mimeType':'image/png','name':str(faces[0].mat)})
    textures.append({'sampler':0,'source':len(images)-1})
    materials.append({'name':str(faces[0].mat),'pbrMetallicRoughness':{'baseColorTexture':{'index':len(textures)-1},'metallicFactor':0.0,'roughnessFactor':1.0}})
    cache[k]=len(materials)-1
   positions=np.concatenate([f.v for f in faces])/16.;positions[:,1]+=1.5
   normals=np.concatenate([np.broadcast_to(f.n,(3,3))for f in faces])
   uv=np.concatenate([f.v[:,list(texel_axis(f.n))]/8 for f in faces])
   prim.append({'attributes':{'POSITION':accessor(positions,'pos'),'NORMAL':accessor(normals,'n'),'TEXCOORD_0':accessor(uv,'uv')},'material':cache[k],'mode':4})
  meshes.append({'name':model.name,'primitives':prim});nodes.append({'name':model.name,'mesh':len(meshes)-1})
 while len(data)%4:data.append(0)
 gltf={'asset':{'version':'2.0','generator':'EverTerra Divine Pantheon visual revision'},'scenes':[{'nodes':list(range(len(nodes)))}],'scene':0,'nodes':nodes,'meshes':meshes,'materials':materials,'textures':textures,'images':images,'samplers':[{'magFilter':9728,'minFilter':9728,'wrapS':10497,'wrapT':10497}],'accessors':acc,'bufferViews':views,'buffers':[{'byteLength':len(data)}]}
 blob=json.dumps(gltf,separators=(',',':')).encode();blob+=b' '*((-len(blob))%4)
 path.write_bytes(struct.pack('<4sII',b'glTF',2,12+8+len(blob)+8+len(data))+struct.pack('<I4s',len(blob),b'JSON')+blob+struct.pack('<I4s',len(data),b'BIN\0')+data)
