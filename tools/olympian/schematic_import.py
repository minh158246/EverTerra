"""Sponge/Java structure NBT reader and deterministic 3D schematic voxel resampler.
No external dependencies or executable extraction. Authoritative source files are local archives.
"""
from __future__ import annotations
import gzip,struct,pathlib,collections,math
class NBT:
 def __init__(self,b):self.b=b;self.i=0
 def read(self,n):r=self.b[self.i:self.i+n];self.i+=n;return r
 def unpack(self,f):return struct.unpack('>'+f,self.read(struct.calcsize('>'+f)))[0]
 def string(self):return self.read(self.unpack('H')).decode('utf8','replace')
 def value(self,t):
  if t in (1,2,3,4,5,6):return self.unpack({1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[t])
  if t==7:return self.read(self.unpack('i'))
  if t==8:return self.string()
  if t==9:
   ty=self.unpack('B');return [self.value(ty) for _ in range(self.unpack('i'))]
  if t==10:
   out={}
   while True:
    ty=self.unpack('B')
    if not ty:return out
    k=self.string();out[k]=self.value(ty)
  if t in (11,12):return [self.unpack('i' if t==11 else 'q') for _ in range(self.unpack('i'))]
  raise ValueError(f'unsupported NBT type {t}')
 def root(self):
  t=self.unpack('B');self.string();return self.value(t)
def load_nbt(path):
 data=pathlib.Path(path).read_bytes()
 if data[:2]==b'\x1f\x8b':data=gzip.decompress(data)
 return NBT(data).root()
def varints(data):
 v=shift=0
 for b in data:
  v|=(b&127)<<shift
  if not b&128:yield v;v=shift=0
  else:shift+=7
 if shift:raise ValueError('incomplete varint')
def state_name(p):return p if isinstance(p,str) else p['Name']+('['+','.join(f'{k}={v}' for k,v in p['Properties'].items())+']' if 'Properties' in p else '')
def air(name):return name.split('[')[0].split(':')[-1] in ('air','cave_air','void_air','structure_void','barrier')
def read_schematic(path):
 d=load_nbt(path)
 if 'Schematic' in d:d=d['Schematic']
 if 'size' in d and 'palette' in d:
  dims=tuple(d['size']);pal=[state_name(p) for p in d['palette']];occ={tuple(b['pos']):pal[b['state']] for b in d['blocks'] if not air(pal[b['state']])}
  return dims,occ
 w,h,l=[d[k] for k in ('Width','Height','Length')];sub=d.get('Blocks',d);pal={v:k for k,v in sub['Palette'].items()};data=sub.get('Data',sub.get('BlockData'))
 ids=list(varints(data));assert len(ids)==w*h*l,(len(ids),w*h*l)
 occ={}
 for i,n in enumerate(ids):
  name=pal[n]
  if not air(name):x=i%w;y=i//(w*l);z=(i//w)%l;occ[x,y,z]=name
 return (w,h,l),occ

def bbox(occ):return tuple((min(p[i] for p in occ),max(p[i] for p in occ)) for i in range(3))
if __name__=='__main__':
 p=pathlib.Path(__file__).resolve().parents[2]/'Output/alpha/OlympianSchematicImports'
 for f in p.rglob('*.schem'):
  d,b=read_schematic(f);print(f.name,d,len(b),bbox(b),collections.Counter(b.values()),flush=True)

# Source palette stays material-faithful; texture ids are vanilla blocks. RGBs only for CPU previews.
PALETTE={'polished_diorite':(193,194,192),'smooth_stone':(161,161,161),'polished_andesite':(131,134,134),'polished_blackstone':(50,44,53),'polished_blackstone_bricks':(45,38,47),'stone_bricks':(122,121,121),'cracked_polished_blackstone_bricks':(43,37,45),'dark_oak_leaves':(59,78,38),'cracked_stone_bricks':(117,115,114),'ochre_froglight':(249,215,138),'blue_ice':(109,169,224),'packed_ice':(142,180,232),'andesite':(133,133,133),'diorite':(190,188,186),'pearlescent_froglight':(227,204,225),'cobblestone':(126,126,126),'mossy_stone_bricks':(113,122,104)}
def material(state):return state.split('[')[0].split(':')[-1]
def rotate(occ,turns):
 for _ in range(turns%4):occ={(-z,y,x):v for (x,y,z),v in occ.items()}
 b=bbox(occ);return {(x-b[0][0],y-b[1][0],z-b[2][0]):v for (x,y,z),v in occ.items()}
def resample(occ,resolution=16,uniform=True):
 # Preserve the full 3D geometry. Each source cube contributes exact overlap volume into destination cells.
 b=bbox(occ);dims=[hi-lo+1 for lo,hi in b];limits=(5*resolution,10*resolution,5*resolution)
 scale=min(a/d for a,d in zip(limits,dims));factors=[scale]*3 if uniform else [min(1.0,limits[0]/dims[0]),limits[1]/dims[1],min(1.0,limits[2]/dims[2])]
 origin=[-limits[0]/2+(limits[0]-dims[0]*factors[0])/2,0,-limits[2]/2+(limits[2]-dims[2]*factors[2])/2]
 # Weight contributions so thin weapons/flowing ribbons survive (native 1/16 nearly exact).
 votes={};total={}
 for p,state in occ.items():
  intervals=[(origin[i]+(p[i]-b[i][0])*factors[i],origin[i]+(p[i]-b[i][0]+1)*factors[i]) for i in range(3)]
  spans=[[(k,min(hi,k+1)-max(lo,k)) for k in range(math.floor(lo+1e-7),math.ceil(hi-1e-7)) if min(hi,k+1)-max(lo,k)>1e-8] for lo,hi in intervals]
  m=material(state)
  for x,dx in spans[0]:
   for y,dy in spans[1]:
    for z,dz in spans[2]:
     key=(x,y,z);weight=dx*dy*dz
     if not(-limits[0]//2<=x<limits[0]//2 and 0<=y<limits[1] and -limits[2]//2<=z<limits[2]//2):continue
     votes.setdefault(key,collections.Counter())[m]+=weight;total[key]=total.get(key,0)+weight
 threshold=.115 if resolution==8 else .21
 result={p:v.most_common(1)[0][0] for p,v in votes.items() if total[p]>=threshold}
 return result,factors

def source_materials(occ):return {p:material(v) for p,v in occ.items()}
