"""Generate the Mythic item from Chronos' exact scythe submesh, voxelized
at half a model unit with atlas tile colours. Preserves blade/gear silhouette."""
import math,json,pathlib
import import_chronos as m
P=m.P;A=P/'src/main/resources/assets/everterra_next'
def add(a,b):return tuple(x+y for x,y in zip(a,b))
def sub(a,b):return tuple(x-y for x,y in zip(a,b))
def dot(a,b):return sum(x*y for x,y in zip(a,b))
def norm(a):v=max(1e-9,math.sqrt(dot(a,a)));return tuple(x/v for x in a)
def cross(a,b):return(a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
trans=[]
for i,n in enumerate(m.joints):
 node=m.nodes[n];parent=m.idx.get(m.parents.get(n),-1);off=tuple(node.get('translation',[0,0,0]));trans.append(add(trans[parent],off) if parent>=0 else off)
# Preserve the original weapon orientation, grip at model centre.
grip=trans[23];fit=4.15;steps=2
def model(p):return tuple((p[i]-grip[i])*fit+(8 if i<2 else 8) for i in range(3))
def original(p):return tuple((p[i]-8)/fit+grip[i] for i in range(3))
cells={}
for k in range(0,len(m.faces),6):
 fs=m.faces[k:k+6];b=fs[0][0]
 if b not in (24,25,26,27,28):continue
 pts=[add(trans[b],v[:3])for _,_,vs in fs for v in vs]
 u=norm(sub(pts[1],pts[0]));v=norm(sub(pts[3],pts[0]));w=norm(cross(u,v));axes=(u,v,w)
 lo=[min(dot(p,a)for p in pts)for a in axes];hi=[max(dot(p,a)for p in pts)for a in axes]
 uv=fs[0][2];tile=1+max(0,min(7,int(sum(v[6]for v in uv)/4*8)))+8*max(0,min(3,int(sum(v[7]for v in uv)/4*4)))
 ps=[model(p)for p in pts];mn=[min(p[i]for p in ps)for i in range(3)];mx=[max(p[i]for p in ps)for i in range(3)]
 found=False
 for y in range(math.floor(mn[1]*steps),math.ceil(mx[1]*steps)):
  for z in range(math.floor(mn[2]*steps),math.ceil(mx[2]*steps)):
   for x in range(math.floor(mn[0]*steps),math.ceil(mx[0]*steps)):
    p=original(tuple((a+.5)/steps for a in (x,y,z)))
    if all(l-.022<=dot(p,a)<=h+.022 for a,l,h in zip(axes,lo,hi)):cells[x,y,z]=tile;found=True
 if not found:
  p=tuple(math.floor((mn[i]+mx[i])*.5*steps)for i in range(3));cells.setdefault(p,tile)
faces=('north','south','west','east','up','down')
out=[];tiles=set(cells.values())
for x,y,z in sorted(cells,key=lambda p:(p[1],p[2],p[0])):
 t=cells.get((x,y,z));
 if t is None:continue
 X=x+1;Y=y+1;Z=z+1
 while cells.get((X,y,z))==t:X+=1
 while all(cells.get((xx,y,Z))==t for xx in range(x,X)):Z+=1
 while all(cells.get((xx,Y,zz))==t for xx in range(x,X) for zz in range(z,Z)):Y+=1
 for yy in range(y,Y):
  for zz in range(z,Z):
   for xx in range(x,X):del cells[xx,yy,zz]
 fr=[x/steps,y/steps,z/steps];to=[X/steps,Y/steps,Z/steps];assert min(fr)>=-16 and max(to)<=32
 out.append({'from':fr,'to':to,'faces':{f:{'texture':'#'+str(t)}for f in faces}})
old=json.loads((A/'models/item/cronus_scythe_3d.json').read_text(encoding='utf8'))
display=old['display']
# The original item used a different grip/pivot. Raise the new 3D blade
# into the first-person window and turn its XY face toward third-person view.
display['firstperson_righthand']={'rotation':[3,-20,-12],'translation':[-1.0,8.5,1.2],'scale':[.44]*3}
display['firstperson_lefthand']={'rotation':[3,20,12],'translation':[1.0,8.5,1.2],'scale':[.44]*3}
display['thirdperson_righthand']={'rotation':[0,130,-12],'translation':[-.2,7.0,1.0],'scale':[.73]*3}
display['thirdperson_lefthand']={'rotation':[0,-130,12],'translation':[.2,7.0,1.0],'scale':[.73]*3}
d={'ambientocclusion':False,'textures':{'particle':'everterra_next:block/olympian/chronos_tile_1',**{str(t):'everterra_next:block/olympian/chronos_tile_'+str(t)for t in tiles}},'elements':out,'display':display}
(A/'models/item/chronos_scythe_3d.json').write_text(json.dumps(d,separators=(',',':'))+'\n',encoding='utf8')
for n in ('chronos_scythe','cronus_scythe'):
 (A/'items'/f'{n}.json').write_text('{"model":{"type":"minecraft:model","model":"everterra_next:item/chronos_scythe_3d"}}\n',encoding='utf8')
print('Chronos scythe:',len(out),'beveled voxel cuboids')
