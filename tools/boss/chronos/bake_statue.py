"""Bake a static posed version of the exact Chronos GLB into the existing
11x7x10 multipart statue system. Legacy statue block/parts remain valid in saves."""
import math,json,pathlib
import import_chronos as m
P=m.P;A=P/'src/main/resources/assets/everterra_next'; W,H,D=88,80,56
def add(a,b):return tuple(x+y for x,y in zip(a,b))
def sub(a,b):return tuple(x-y for x,y in zip(a,b))
def dot(a,b):return sum(x*y for x,y in zip(a,b))
def mul(a,s):return tuple(x*s for x in a)
def norm(a):return mul(a,1/max(1e-9,math.sqrt(dot(a,a))))
def cross(a,b):return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def rot(v,z):c,s=math.cos(z),math.sin(z);return (v[0]*c-v[1]*s,v[0]*s+v[1]*c,v[2])
trans=[]; ang=[]
pose={'upper_arm_R':math.radians(67),'forearm_R':math.radians(12),'hand_R':math.radians(-79),
      'upper_arm_L':math.radians(-69),'forearm_L':math.radians(-12),'hand_L':math.radians(81),
      'robe_R':.04,'robe_L':-.04}
for i,n in enumerate(m.joints):
 node=m.nodes[n];parent=m.idx.get(m.parents.get(n),-1);a=ang[parent] if parent>=0 else 0
 off=node.get('translation',[0,0,0]);t=add(trans[parent],rot(off,a)) if parent>=0 else tuple(off)
 trans.append(t);ang.append(a+pose.get(node['name'],0))
cubes=[]
for k in range(0,len(m.faces),6):
 fs=m.faces[k:k+6];b=fs[0][0];assert all(f[0]==b for f in fs)
 points=[add(trans[b],rot(v[:3],ang[b])) for _,_,vs in fs for v in vs]
 # Native GLB forward +Z, statue model faces NORTH(-Z).
 points=[(x,y,-z) for x,y,z in points]
 a0=norm(sub(points[1],points[0]));a1=norm(sub(points[3],points[0]));a2=norm(cross(a0,a1));axes=(a0,a1,a2)
 lo=[min(dot(p,a) for p in points) for a in axes];hi=[max(dot(p,a) for p in points) for a in axes]
 uv=fs[0][2];u=sum(v[6] for v in uv)/4;v=sum(v[7] for v in uv)/4
 tile=max(0,min(7,int(u*8)))+8*max(0,min(3,int(v*4)))+1
 cubes.append((points,axes,lo,hi,tile))
mins=[min(p[i] for c in cubes for p in c[0]) for i in range(3)];maxs=[max(p[i] for c in cubes for p in c[0]) for i in range(3)]
# Maintain height, reduce only the broad ceremonial scythe/clock silhouette
# as needed to fit the five-block temple niche.
uniform=min(9.15/(maxs[1]-mins[1]),10.65/(maxs[0]-mins[0]),6.65/(maxs[2]-mins[2]));scale=[uniform]*3
offset=[-(maxs[0]+mins[0])*scale[0]/2,.65-mins[1]*scale[1],-(maxs[2]+mins[2])*scale[2]/2]
grid=bytearray(W*H*D)
def put(x,y,z,t):
 if -44<=x<44 and 0<=y<80 and -28<=z<28:grid[(y*D+z+28)*W+x+44]=t
def get(x,y,z):
 return grid[(y*D+z+28)*W+x+44] if -44<=x<44 and 0<=y<80 and -28<=z<28 else 0
# Pedestal anchor and sturdy dark bronze foundation.
for y in range(5):
 r=14 if y<2 else 12
 for x in range(-r,r):
  for z in range(-10,10):put(x,y,z,1 if y<2 else 2)
for pts,axes,lo,hi,tile in cubes:
 pmin=[min(p[i]*scale[i]+offset[i] for p in pts) for i in range(3)]
 pmax=[max(p[i]*scale[i]+offset[i] for p in pts) for i in range(3)]
 found=False
 for y in range(max(5,math.floor(pmin[1]*8)),min(80,math.ceil(pmax[1]*8))):
  for z in range(max(-28,math.floor(pmin[2]*8)),min(28,math.ceil(pmax[2]*8))):
   for x in range(max(-44,math.floor(pmin[0]*8)),min(44,math.ceil(pmax[0]*8))):
    p=tuple(((v+.5)/8-offset[i])/scale[i] for i,v in enumerate((x,y,z)))
    if all(l-.05<=dot(p,a)<=h+.05 for a,l,h in zip(axes,lo,hi)):put(x,y,z,tile);found=True
 if not found:
  center=[(pmin[i]+pmax[i])/2 for i in range(3)];x,y,z=[math.floor(v*8)for v in center]
  if y>=5 and get(x,y,z)==0:put(x,y,z,tile)
# Crop original atlas tiles into block-model textures, preserving exact palette.
w,h,rows=m.png_rgba(m.base)
for i in range(32):
 x=i%8*32;y=i//8*32
 crop=[r[x*4:(x+32)*4] for r in rows[y:y+32]]
 # Statue is solid stone: glass texture colour preserved, transparency removed.
 for r in crop:
  for j in range(3,len(r),4):r[j]=255
 p=A/'textures/block/olympian'/f'chronos_tile_{i+1}.png';p.write_bytes(m.write_png(32,32,crop))
def merge(x0,y0,z0,w,h,d):
 a=bytearray(get(x0+x,y0+y,z0+z) for y in range(h) for z in range(d) for x in range(w));res=[]
 def ix(x,y,z):return (y*d+z)*w+x
 for y in range(h):
  for z in range(d):
   for x in range(w):
    t=a[ix(x,y,z)]
    if not t:continue
    X=x+1;Y=y+1;Z=z+1
    while X<w and a[ix(X,y,z)]==t:X+=1
    while Z<d and all(a[ix(xx,y,Z)]==t for xx in range(x,X)):Z+=1
    while Y<h and all(a[ix(xx,Y,zz)]==t for xx in range(x,X)for zz in range(z,Z)):Y+=1
    for yy in range(y,Y):
     for zz in range(z,Z):
      for xx in range(x,X):a[ix(xx,yy,zz)]=0
    res.append((x,y,z,X,Y,Z,t))
 return res
def dump(p,data):p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(data,separators=(',',':'))+'\n',encoding='utf-8')
faces=('north','east','south','west','up','down')
def model(boxes,mini=False):
 tex={'particle':'everterra_next:block/olympian/chronos_tile_1',**{str(t):'everterra_next:block/olympian/chronos_tile_'+str(t) for t in set(b[6] for b in boxes)}}
 def transform(p):return [round(8+(p[0]-44)*.165,3),round(1+p[1]*.165,3),round(8+(p[2]-28)*.165,3)] if mini else [v*2 for v in p]
 return {'ambientocclusion':False,'textures':tex,'elements':[{'from':transform(b[:3]),'to':transform(b[3:6]),'faces':{f:{'texture':'#'+str(b[6])}for f in faces}}for b in boxes]}
parts=[None]*770;variants={};restored=0
outer=[(x,z) for z in range(-3,4) for x in range(-5,6) if abs(x)>2 or abs(z)>2]
for y in range(10):
 for z in range(-3,4):
  for x in range(-5,6):
   if abs(x)<=2 and abs(z)<=2:
    X=x+2;Z=z+2;part=y*15+(Z-1)*5+X if 1<=Z<=3 else 150+y*10+(5 if Z==4 else 0)+X
   else:part=250+y*52+outer.index((x,z))
   boxes=merge(x*8-4,y*8,z*8-4,8,8,8);parts[part]=boxes
   restored+=sum((b[3]-b[0])*(b[4]-b[1])*(b[5]-b[2]) for b in boxes)
   name=f'block/olympian/chronos_{part:03d}' if boxes else 'block/olympian/empty'
   if boxes:dump(A/'models'/f'{name}.json',model(boxes))
   for i,f in enumerate(('north','east','south','west')):variants[f'facing={f},part={part}']={'model':'everterra_next:'+name,**({'y':i*90}if i else {})}
assert parts[7] and restored==sum(v!=0 for v in grid)
dump(A/'blockstates/statue_chronos.json',{'variants':variants})
mini=model(merge(-44,0,-28,88,80,56),True);mini['display']={'gui':{'rotation':[14,32,0],'scale':[.95]*3},'ground':{'translation':[0,2,0],'scale':[.5]*3},'firstperson_righthand':{'rotation':[0,25,0],'translation':[1,1,1],'scale':[.68]*3}}
dump(A/'models/item/statue_chronos.json',mini);dump(A/'items/statue_chronos.json',{'model':{'type':'minecraft:model','model':'everterra_next:item/statue_chronos'}})
java=['package com.everterra.next.mining;','','/** Generated by tools/boss/chronos/bake_statue.py from the original Chronos model. */','final class ChronosStatueGeometry {',' static int[][][] boxes(){var a=new int[770][][];'+''.join(f'p{i}(a);'for i in range(31))+'return a;}']
for group in range(31):
 java.append(f' private static void p{group}(int[][][] a){{')
 for i in range(group*25,min(770,(group+1)*25)):java.append('  a['+str(i)+']=new int[][]{'+','.join('{'+','.join(str(v*2)for v in b[:6])+'}' for b in parts[i])+'};')
 java.append(' }')
java.append('}')
(P/'src/main/java/com/everterra/next/mining/ChronosStatueGeometry.java').write_text('\n'.join(java)+'\n',encoding='utf-8')
print('Statue: occupied parts',sum(bool(b)for b in parts),'voxels',restored,'cuboids',sum(len(b)for b in parts),'mini',len(mini['elements']),'scale',scale)
