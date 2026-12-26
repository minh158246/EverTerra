"""Verify every exposed subvoxel face from source geometry appears in the baked model JSON."""
from schematic_bake import *
A=P/'src/main/resources/assets/everterra_next'
for g in sorted(BAKED_GODS):
 occ,*_=load(g,16);expected=set()
 for (x,y,z),m in occ.items():
  for name,(dx,dy,dz) in FACES:
   if (x+dx,y+dy,z+dz) not in occ:expected.add((x,y,z,name))
 covered=set();total_area=0;variants=json.loads((A/'blockstates'/f'statue_{g}.json').read_text())['variants'];elements=0
 for key,v in variants.items():
  if not key.startswith('facing=north') or v['model'].endswith('/empty'):continue
  i=int(key.split('part=')[1]);x0,y0,z0={i:(x,y,z) for i,x,y,z in part_cells(g)}[i]
  raw=json.loads((A/'models'/(v['model'].split(':')[1]+'.json')).read_text())
  for e in raw['elements']:
   elements+=1;xx,yy,zz=e['from'];xe,ye,ze=e['to'];assert all(type(v)==int and 0<=v<=16 for v in e['from']+e['to'])
   assert xx<xe and yy<ye and zz<ze
   for name in e['faces']:
    n=dict(FACES)[name];dx,dy,dz=n
    total_area+=(ye-yy)*(ze-zz) if dx else (xe-xx)*(ze-zz) if dy else (xe-xx)*(ye-yy)
    if dx:
     x=xx if dx<0 else xe-1
     for y in range(yy,ye):
      for z in range(zz,ze):covered.add((x+x0,y+y0,z+z0,name))
    elif dy:
     y=yy if dy<0 else ye-1
     for x in range(xx,xe):
      for z in range(zz,ze):covered.add((x+x0,y+y0,z+z0,name))
    else:
     z=zz if dz<0 else ze-1
     for x in range(xx,xe):
      for y in range(yy,ye):covered.add((x+x0,y+y0,z+z0,name))
 missing=expected-covered;extra=covered-expected;assert not missing and not extra and total_area==len(covered),(g,len(missing),len(extra),total_area,len(covered))
 print(g,'PASS',len(expected),'exposed native voxel faces, all covered; rendered elements',elements,flush=True)
