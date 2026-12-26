"""GAIA reference study only. Native 1/8-block sculpt; not connected to production.
North/front = -Z. build_gaia(s) accepts existing Sculpt object. Preview exactly rasterizes occupied voxels.
"""
from pathlib import Path
import math, struct, zlib
import organic_shapes as o
PI=math.pi
PALETTE={'marble':(197,197,191),'white':(222,220,211),'ivory':(209,207,197),'stone':(154,155,151),'stone_dark':(90,92,92),'stone_shadow':(122,123,120),'marble_high':(219,218,210),'marble_shadow':(175,175,168),'gold_muted':(178,152,85),'gold':(217,175,70),'gold_light':(224,204,143),'blue':(75,119,157),'teal':(67,133,131),'green':(104,134,74),'silver':(163,174,178),'stellar':(192,194,208),'cosmic':(64,64,79)}

class Sculpt:
 def __init__(self):self.occ={}
 def set(self,x,y,z,m):
  assert -20<=x<20 and 0<=y<80 and -20<=z<20,(x,y,z,m)
  self.occ[x,y,z]=m
 def ell(self,x,y,z,rx,ry,rz,m):
  for yy in range(max(0,math.floor(y-ry)),min(80,math.ceil(y+ry))):
   for zz in range(max(-20,math.floor(z-rz)),min(20,math.ceil(z+rz))):
    for xx in range(max(-20,math.floor(x-rx)),min(20,math.ceil(x+rx))):
     if ((xx+.5-x)/rx)**2+((yy+.5-y)/ry)**2+((zz+.5-z)/rz)**2<=1:self.set(xx,yy,zz,m)
 def box(self,x1,y1,z1,x2,y2,z2,m):
  for y in range(y1,y2):
   for z in range(z1,z2):
    for x in range(x1,x2):self.set(x,y,z,m)

def tube(s,coords,m,r=1.0):
 for a,b in zip(coords,coords[1:]):o.tapered(s,a,b,r,r,m)

def build_gaia(s):
 # Layered round terrestrial base with concentric engraved perimeter and irregular rock fragments.
 o.plinth(s);s.ell(0,5,0,13.6,1.1,12.8,'marble_shadow')
 for j in range(18):
  a=j*math.tau/18;s.ell(14.7*math.sin(a),3.55,14.0*math.cos(a),.7,.8,.7,'silver')
 # Tall fitted garment, side swept and flaring hem. 3D fluted fabric, full circumference.
 o.loft(s,[(5,-1,0,13.3,9.4),(10,-2,1,12.5,8.3),(19,-2,0,9.6,6.2),(30,0,0,6.8,4.5),(40,1,-.3,5.4,3.8),(46,.7,0,6.8,4.5),(52,0,1,7.45,4.5),(56,0,1.3,6.3,3.8),(58,0,1.4,3.3,3)],'marble',folds=9,twist=1.45,amplitude=1.35,shadow='marble_shadow')
 # A form-fitting shoulder garment, wrapped belt and sculpted diagonal sash.
 for k in (-1,1):s.ell(k*3,50.7,-3.2,3.3,3.7,2,'marble_high')
 s.ell(1,40.5,-.4,5.7,1.1,4.4,'gold_muted')
 tube(s,[(-5.5,54,-3.7),(-3,51,-5.1),(-.5,47,-5.7),(3,43,-4.2),(4,40,-3.8)],'marble_high',.95)
 # Ribbon-like outer garment winding around the body, rear and flanks. Thick ends attach to base.
 for j in range(104):
  t=j/103;y=7+48*t; r=11-3.3*t; a=-1.1+5.0*t
  x=r*math.sin(a)-2*(1-t);z=1.4+(r*.74)*math.cos(a)
  s.ell(x,y,z,1.35+0.75*(1-t),1.3+0.6*(1-t),1.55,'marble_shadow')
  s.ell(x*.94,y+.7,z+.65,.9,1.5,1.1,'ivory')
 # Rear cloak shell opens away from arms and displays deep wavy relief.
 o.cloak(s,(0,55,1),(1,38,1),'marble_shadow',-1,True)
 # Exposed arms extended outward and slightly forward, hands upward rather than fists.
 for sign in (-1,1):
  sh=(sign*6.4,54,0.7);el=(sign*11.7,46,-1);wr=(sign*15.6,43.5,-5.6)
  s.ell(*sh,3.15,3.25,3.1,'marble')
  o.tapered(s,sh,el,(2.75,2.75,2.65),(1.95,2.25,2.05),'ivory')
  o.tapered(s,el,wr,(2.0,2.3,2.2),(1.25,1.45,1.6),'ivory')
  s.ell(*wr,1.7,1.45,2.0,'ivory')
  s.ell(sign*17.0,43.9,-6.25,2.05,1.0,2.6,'ivory')
  for n in range(4):
   a=(sign*(16.3+.5*n),44.0,-7.2+.66*n);b=(sign*(18.2+.16*n),44.7,-8.1+.8*n)
   o.tapered(s,a,b,.65,.56,'marble_high')
  s.ell(sign*16,44.5,-8,1.1,.8,1.0,'marble_high')
  s.ell(sign*14.7,43.7,-5.0,1.55,1.55,1.55,'gold_muted')
 # Oval face and massive flowing hair. Existing anatomical sculpt works with the same API.
 o.head(s,(0,66.5,1.1),'ivory','stone_shadow',False,True,-.15,.1,False)
 for x in (-2.45,2.45):
  s.ell(x,67.8,-4.55,1.3,.62,.75,'stone_shadow');s.ell(x*.92,67.9,-4.85,.44,.49,.45,'stone_dark')
 s.ell(0,62.9,-4.1,1.8,.56,.78,'stone_shadow')
 for sign in (-1,1):
  for k in range(4):
   coords=[]
   for i in range(24):
    t=i/23;y=70-(24+3*k)*t
    x=sign*(4.35+k*.66+1.8*math.sin(t*6+k*.8)+1.4*t);z=1.6+2.0*k+1.0*math.cos(t*5+k*.8)
    coords.append((x,y,z));s.ell(x,y,z,1.1+.5*(1-t),1.35,1.55,'stone' if k%2==0 else 'marble_shadow')
   # pronounced curved ridges threaded through each lock
   tube(s,[(x,y,z+.85) for x,y,z in coords],'silver',.6)
 # Halo ring in a rear plane, nearly circular vertically. Two slender concentric celestial circles.
 for j in range(112):
  a=j*math.tau/112
  for rx,ry,r,z,m in [(15.8,14.3,1.05,6.8,'gold_muted'),(14.05,12.8,.63,7.25,'silver')]:
   x=rx*math.sin(a);y=64+ry*math.cos(a);s.ell(x,y,z,r,r,1.0,m)
 for j in range(12):
  a=j*math.tau/12; x=15.8*math.sin(a);y=64+14.3*math.cos(a);z=6.3
  s.ell(x,y,z,1.5,1.4,1.4,'gold_light')
  if j%3==0:
   s.ell(x,y,z,2,.55,.8,'silver');s.ell(x,y,z,.6,1.5,.8,'silver')
 # Crown on the forehead with 3 sharp stars and 2 side crescent details.
 for j in range(13):
  a=-1.15+2.3*j/12;s.ell(5.3*math.sin(a),71.7+.7*math.cos(a),1.1-5.3*math.cos(a),.75,.75,.9,'gold_muted')
 tube(s,[(0,72.4,-3.5),(0,75.5,-3.5)],'gold_muted',.85)
 for x,y in [(-3.9,73),(0,75.4),(3.9,73)]:
  s.ell(x,y,-3.25,1.3,.6,.8,'gold_light');s.ell(x,y,-3.25,.55,1.65,.85,'gold_light');s.ell(x,y,-3.85,.65,.65,.55,'stellar')
 # Globe, distinctly spherical, olive green land, ice tips, muted blue water; continents from original map-like harmonics.
 # Narrow carved wind/support joins the world to the garment, virtually hidden from the front.
 tube(s,[(1,39,-3.5),(1,41,-6.6),(.6,44,-8.5),(0,45,-9.4)],'marble_shadow',.85)
 cx,cy,cz=0,45.0,-11.9;R=5.3
 for y in range(39,51):
  for z in range(-18,-5):
   for x in range(-6,6):
    dx=(x+.5-cx)/R;dy=(y+.5-cy)/R;dz=(z+.5-cz)/R
    if dx*dx+dy*dy+dz*dz>1:continue
    lon=math.atan2(dx,-dz);lat=math.asin(max(-1,min(1,dy)))
    h=0.73*math.sin(lon*2.1+lat*1.6)+.55*math.cos(lon*3.8-lat*3.3)+.33*math.sin(lon*6+lat*4.7)
    s.set(x,y,z,'silver' if abs(dy)>.86 else 'green' if h>.36 else 'blue' if h<.13 else 'teal')
 return s

# Standalone exact voxel preview renderer, no asset writes beyond isolated Output.
W,H=400,420

def png(path,buf):
 def chunk(tag,d):return struct.pack('>I',len(d))+tag+d+struct.pack('>I',zlib.crc32(tag+d)&0xffffffff)
 raw=b''.join(b'\x00'+buf[y*W*3:(y+1)*W*3] for y in range(H));path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',W,H,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))

def render(occ,yaw,elev,path):
 a,b=math.radians(yaw),math.radians(elev);sx,cz=math.sin(a),-math.cos(a);sinb,cosb=math.sin(b),math.cos(b)
 def proj(p):
  x,y,z=p;dep=x*sx+z*cz
  return W/2+(x*math.cos(a)+z*math.sin(a))*4.45,H-22-(y*cosb-dep*sinb)*4.45
 normals=[((-1,0,0),.83),((1,0,0),.68),((0,-1,0),.52),((0,1,0),1.14),((0,0,-1),.98),((0,0,1),.78)]
 vis=[(n,l) for n,l in normals if n[0]*sx*cosb+n[1]*sinb+n[2]*cz*cosb>1e-6];faces=[]
 for (x,y,z),m in occ.items():
  for n,light in vis:
   dx,dy,dz=n
   if (x+dx,y+dy,z+dz) in occ:continue
   if dx:
    xx=x+(dx>0);q=((xx,y,z),(xx,y,z+1),(xx,y+1,z+1),(xx,y+1,z))
   elif dy:
    yy=y+(dy>0);q=((x,yy,z),(x+1,yy,z),(x+1,yy,z+1),(x,yy,z+1))
   else:
    zz=z+(dz>0);q=((x,y,zz),(x+1,y,zz),(x+1,y+1,zz),(x,y+1,zz))
   depth=sum((p[0]*sx+p[2]*cz)*cosb+p[1]*sinb for p in q)/4
   col=bytes(min(255,int(c*light)) for c in PALETTE[m]);faces.append((depth,[proj(p) for p in q],col))
 buf=bytearray()
 for y in range(H):
  for x in range(W):
   v=int(15*math.hypot((x-W/2)/W,(y-H/2)/H));buf.extend((31-v,39-v,51-v))
 for _,p,col in sorted(faces,key=lambda f:f[0]):
  for y in range(max(0,int(min(v for _,v in p))),min(H-1,math.ceil(max(v for _,v in p)))+1):
   for x in range(max(0,int(min(v for v,_ in p))),min(W-1,math.ceil(max(v for v,_ in p)))+1):
    signs=[]
    for i in range(4):
     ax,ay=p[i];bx,by=p[(i+1)%4];signs.append((bx-ax)*(y+.5-ay)-(by-ay)*(x+.5-ax))
    if min(signs)>=-.001 or max(signs)<=.001:
     k=(y*W+x)*3;buf[k:k+3]=col
 png(path,buf)

if __name__=='__main__':
 out=Path(__file__).resolve().parents[2]/'Output/alpha/GaiaPrototype';out.mkdir(parents=True,exist_ok=True)
 occ=build_gaia(Sculpt()).occ;keys=set(occ);components=[]
 while keys:
  stack=[keys.pop()];count=0
  while stack:
   x,y,z=stack.pop();count+=1
   for q in [(x-1,y,z),(x+1,y,z),(x,y-1,z),(x,y+1,z),(x,y,z-1),(x,y,z+1)]:
    if q in keys:keys.remove(q);stack.append(q)
  components.append(count)
 print('voxels',len(occ),'bounds',[(min(p[i] for p in occ),max(p[i] for p in occ)) for i in range(3)],'components',sorted(components,reverse=True)[:10])
 for angle,tag in [(12,'front'),(58,'three-quarter'),(95,'side'),(185,'rear')]:render(occ,angle,8,out/('gaia-'+tag+'.png'))

