"""Local-only mesh to 1/16 voxel proof. No paid models, no production assets.
Exact triangle ray-column intersections on a uniform Minecraft-sized lattice.
"""
import pathlib,struct,math,gzip,json,collections,sys,importlib.util
P=pathlib.Path(__file__).resolve().parents[2]/'Output/alpha/OlympianOpenMesh'
from schematic_import import bbox,PALETTE
PALETTE['marble']=(202,200,193)

def triangles_stl(p):
 b=p.read_bytes();count=struct.unpack_from('<I',b,80)[0];assert len(b)==84+50*count
 for i in range(count):
  a=struct.unpack_from('<12fH',b,84+50*i)[3:12]
  yield tuple((a[k],a[k+2],a[k+1]) for k in (0,3,6)) # source Z-up -> Minecraft Y-up

def triangles_glb(p):
 b=p.read_bytes();n,t=struct.unpack_from('<I4s',b,12);d=json.loads(b[20:20+n]);m,t=struct.unpack_from('<I4s',b,20+n);blob=b[28+n:28+n+m]
 for mesh in d['meshes']:
  for prim in mesh['primitives']:
   if 'KHR_draco_mesh_compression' in prim.get('extensions',{}):
    sys.path.insert(0,str(P/'deps'));import DracoPy
    dv=d['bufferViews'][prim['extensions']['KHR_draco_mesh_compression']['bufferView']];bo=dv.get('byteOffset',0);decoded=DracoPy.decode(blob[bo:bo+dv['byteLength']]);v,f=decoded.points,decoded.faces
    for x,y,z in f:yield (tuple(map(float,v[x])),tuple(map(float,v[y])),tuple(map(float,v[z])))
   else:
    def accessor(i):
     a=d['accessors'][i];bv=d['bufferViews'][a['bufferView']];fmt={5121:'B',5123:'H',5125:'I',5126:'f'}[a['componentType']]*{'SCALAR':1,'VEC3':3}[a['type']];stride=bv.get('byteStride',struct.calcsize('<'+fmt));off=bv.get('byteOffset',0)+a.get('byteOffset',0)
     return [struct.unpack_from('<'+fmt,blob,off+j*stride) for j in range(a['count'])]
    v=accessor(prim['attributes']['POSITION']);f=accessor(prim['indices'])
    for j in range(0,len(f),3):yield (v[f[j][0]],v[f[j+1][0]],v[f[j+2][0]])

def voxels(path):
 tris=list(triangles_stl(path) if path.suffix=='.stl' else triangles_glb(path));lo=[min(p[i] for t in tris for p in t) for i in range(3)];hi=[max(p[i] for t in tris for p in t) for i in range(3)];dim=[hi[i]-lo[i] for i in range(3)];scale=min(80/dim[0],160/dim[1],80/dim[2]);off=[-(hi[0]+lo[0])*.5*scale,-lo[1]*scale,-(hi[2]+lo[2])*.5*scale]
 cols=collections.defaultdict(list)
 def trans(p):return tuple(p[i]*scale+off[i] for i in range(3))
 for tr in tris:
  a,b,c=map(trans,tr);ax,ay,az=a;bx,by,bz=b;cx,cy,cz=c
  vx=bx-ax;vy=by-ay;wx=cx-ax;wy=cy-ay;den=vx*wy-vy*wx
  if abs(den)<1e-10:continue
  for y in range(max(0,math.ceil(min(ay,by,cy)-.50000001)),min(160,math.floor(max(ay,by,cy)-.49999999)+1)):
   yy=y+.5-ay
   for x in range(max(-40,math.ceil(min(ax,bx,cx)-.50000001)),min(40,math.floor(max(ax,bx,cx)-.49999999)+1)):
    xx=x+.5-ax;u=(xx*wy-yy*wx)/den;v=(vx*yy-vy*xx)/den
    if u>=-1e-8 and v>=-1e-8 and u+v<=1+1e-8:cols[x,y].append(az+u*(bz-az)+v*(cz-az))
 occ={};odd=0
 for (x,y),v in cols.items():
  v.sort();a=[]
  for z in v:
   if not a or z-a[-1]>.0001:a.append(z)
  if len(a)%2:odd+=1;a=a[:-1] if len(a)>1 else a
  if len(a)==1:
   z=max(-40,min(39,math.floor(a[0])));occ[x,y,z]='marble';continue
  for l,r in zip(a[::2],a[1::2]):
   z0=max(-40,math.ceil(l-.5));z1=min(39,math.floor(r-.5))
   if z1<z0:z0=z1=max(-40,min(39,math.floor((l+r)/2)))
   for z in range(z0,z1+1):occ[x,y,z]='marble'
 print(path.name,'triangles',len(tris),'source dimensions',dim,'scale',scale,'voxels',len(occ),'columns',len(cols),'odd',odd,'bbox',bbox(occ),flush=True)
 return occ

def components(occ):
 keys=set(occ);comp=[]
 while keys:
  q=keys.pop();stack=[q];v=[q]
  while stack:
   x,y,z=stack.pop()
   for q in [(x+1,y,z),(x-1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z+1),(x,y,z-1)]:
    if q in keys:keys.remove(q);stack.append(q);v.append(q)
  comp.append(v)
 return sorted(comp,key=len,reverse=True)
if __name__=='__main__':
 spec=importlib.util.spec_from_file_location('preview',P.parents[2]/'tools/olympian/schematic-preview.py');mod=importlib.util.module_from_spec(spec);spec.loader.exec_module(mod)
 for f in sorted(P.glob('*.stl'))+sorted(P.glob('*.glb')):
  try:
   occ=voxels(f);cc=components(occ);print('components',len(cc),[len(c) for c in cc[:6]],flush=True)
   # Remove isolated ray-sampling dust (components of one or two voxels only); retain all meaningful/source pieces.
   for c in cc:
    if len(c)<=2:
     for v in c:occ.pop(v,None)
   with gzip.open(P/(f.stem+'.vox.json.gz'),'wt',encoding='utf8') as w:json.dump([[*p,m] for p,m in sorted(occ.items())],w,separators=(',',':'))
   for angle in (0,90,180,270):mod.render(occ,angle,P/(f.stem+'-'+str(angle)+'.png'))
  except Exception as e:print('FAILED',f.name,type(e).__name__,str(e),flush=True)
