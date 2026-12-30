"""Read actual isolated save MCA chunks and verify native imported block placement.
No save mutation. Compare baked data against loaded saved chunk states, including rotations.
The structure center is deliberately overwritten by the Norn-safe landing."""
from pathlib import Path
from collections import Counter
from functools import lru_cache
import sys,gzip,struct,zlib,csv,json,math
sys.dont_write_bytecode=True
root=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(root/'tools/olympian'))
from schematic_import import NBT
build=Path(sys.argv[1]); path=Path(sys.argv[2])
if not path.is_dir():raise ValueError(path)
region=path/'dimensions/minecraft/overworld/region'
if not region.is_dir():region=path/'region'
if not region.is_dir():raise ValueError(region)
# Use the exact blueprints from the built JAR, not a mutable source folder.
import zipfile
jar=next((build/'modules').glob('everterra-c9-*.jar'))
def blueprint(id,variant=0):
 with zipfile.ZipFile(jar) as z:
  from io import BytesIO
  name=f'c9/blueprints/realm-{id}.bin.gz'
  if id==2 and variant!=0 and 'c9/blueprints/realm-2-market.bin.gz' in z.namelist():name='c9/blueprints/realm-2-market.bin.gz'
  with gzip.GzipFile(fileobj=BytesIO(z.read(name))) as f:
   magic,rev,n=struct.unpack('>I?H',f.read(7));assert magic==0x43394250
   pal=[f.read(struct.unpack('>H',f.read(2))[0]).decode() for i in range(n)]
   cols=struct.unpack('>H',f.read(2))[0];cells={}
   for i in range(cols):
    u,v,r=struct.unpack('>hhH',f.read(6))
    for j in range(r):
     y,l,k=struct.unpack('>HHH',f.read(6))
     for yy in range(y,y+l):cells[u,yy,v]=pal[k]
   return rev,cells
@lru_cache(maxsize=12)
def region_bytes(rx,rz):
 p=region/f'r.{rx}.{rz}.mca'
 return p.read_bytes() if p.is_file() else None
@lru_cache(maxsize=24)
def chunk(cx,cz):
 b=region_bytes(cx//32,cz//32)
 if b is None:return None
 i=((cz&31)*32+(cx&31))*4;o=int.from_bytes(b[i:i+3],'big')*4096
 if not o:return None
 ln=int.from_bytes(b[o:o+4],'big');t=b[o+4];raw=b[o+5:o+4+ln]
 if t&128:raw=(region/f'c.{cx}.{cz}.mcc').read_bytes();t&=127
 d=NBT(zlib.decompress(raw) if t==2 else gzip.decompress(raw) if t==1 else raw).root()
 if 'full' not in str(d.get('Status','')):return None
 sec={s['Y']:s['block_states'] for s in d['sections'] if 'block_states' in s}
 return sec,d.get('block_entities',[])
def native(x,y,z):
 d=chunk(x//16,z//16)
 if d is None:return None
 sec=d[0].get(y//16)
 if sec is None:return 'minecraft:air',{}
 pal=sec['palette'];bits=max(4,(len(pal)-1).bit_length());idx=((y&15)*16+(z&15))*16+(x&15)
 if len(pal)==1:n=0
 else:
  n=(sec['data'][idx//(64//bits)]>>(idx%(64//bits)*bits))&((1<<bits)-1)
 p=pal[n]
 if isinstance(p,str):return p,{}
 return p.get('id',p.get('Name',p.get(''))),p.get('properties',p.get('Properties',{}))
directions=['north','east','south','west']
def expected(state,rotation):
 name=state.split('[')[0];props={}
 if '[' in state:props=dict(kv.split('=',1) for kv in state.split('[',1)[1][:-1].split(',') if '=' in kv)
 if name=='minecraft:grass':name='minecraft:short_grass'
 def rot(v):return directions[(directions.index(v)+rotation)%4] if v in directions else v
 p={}
 for k,v in props.items():
  if k in directions:k=rot(k)
  elif k=='facing':v=rot(v)
  elif k=='axis' and rotation%2 and v in ('x','z'):v='z' if v=='x' else 'x'
  elif k=='rotation' and v.isdigit():v=str((int(v)+rotation*4)%16)
  p[k]=v
 return name,p
def pos(u,v,turn):
 return [(u,v),(-v,u),(-u,-v),(v,-u)][turn%4]
rows=[r for r in csv.DictReader((build/'C9-Sites-Seed42.csv').open(encoding='utf-8-sig')) if r['scale']=='GREAT' and int(r['diameter'])==85]
for id in (2,4,6):
 for row in (r for r in rows if int(r['realm'])==id):
  rev,cells=blueprint(id,int(row.get('variant',0)))
  bx,by,bz,turn=map(int,[row['world_x'],row['world_y'],row['world_z'],row['turn']]);by-=1
  # Group by chunk for a bounded cache. Includes 7x7 intersections if the offset crosses all boundaries.
  items=[]
  for (u,y,v),state in cells.items():
   if u==v==0 and y<=3:continue
   dx,dz=pos(u,v,turn);x,z=bx+dx,bz+dz
   items.append((x//16,z//16,x,by+y,z,state))
  items.sort()
  checked=match=fields=fieldmatch=omitted=0;diff=Counter();propdiff=Counter();chunks=set();expected_chunks={(i[0],i[1]) for i in items}
  for cx,cz,x,y,z,state in items:
   actual=native(x,y,z)
   if actual is None:continue
   chunks.add((cx,cz));checked+=1;want,wp=expected(state,(turn+(2 if rev else 0))%4)
   got,gp=actual
   if want==got:
    match+=1
    for k,v in wp.items():
     if k not in gp:omitted+=1;continue
     fields+=1
     if str(gp[k]).lower()==v:fieldmatch+=1
     else:propdiff[(want,k,v,str(gp[k]))]+=1
   else:diff[(want,got)]+=1
  if checked:
   print(f'REALM {id} anchor=({bx},{by},{bz}) turn={turn} chunks={len(chunks)}/{len(expected_chunks)} native_blocks={match}/{checked} ({match/checked:.3%}) props={fieldmatch}/{fields} defaults_omitted={omitted}')
   print('  material differences:',diff.most_common(8))
   print('  state differences:',propdiff.most_common(6))
  else: print(f'REALM {id} anchor=({bx},{by},{bz}) not loaded in this save')
