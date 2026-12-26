"""Ananke 1/16-block voxel study, separate from production. x/z=80, y=160.
All forms are geometrical, carved from cubes, and original. North-facing front (-Z).
Outputs exact voxel previews and sectional Minecraft model JSON (prototype only).
"""
from pathlib import Path
import math, struct, zlib,json
PI=math.pi
P=Path(__file__).resolve().parents[2]
OUT=P/'Output/alpha/AnankeColorPrototype'
PAL={'navy':(22,39,84),'blue':(34,62,121),'blue_light':(63,100,164),'blue_dark':(15,26,61),'sky':(100,148,188),'cream':(227,214,173),'ivory':(250,236,198),'gold':(194,150,58),'gold_light':(255,218,128),'gold_shadow':(143,102,43),'skin':(211,168,137),'skin_light':(238,197,166),'skin_shade':(174,125,105),'lip':(156,80,82),'brow':(55,51,47),'eye':(27,60,64),'eye_light':(246,237,209),'hair':(36,111,108),'hair_dark':(15,65,77),'hair_light':(66,157,133),'hair_gold':(102,169,143),'green':(87,152,104),'water':(48,119,158),'water_dark':(31,78,127),'stone':(71,76,105),'stone_dark':(43,48,71),'marble':(151,149,142)}

def smoothstep(t):return t*t*(3-2*t)
def lerp(a,b,t):return a+(b-a)*t

def profile(points,y):
 for a,b in zip(points,points[1:]):
  if a[0]<=y<=b[0]:
   t=smoothstep((y-a[0])/(b[0]-a[0]));return tuple(lerp(a[i],b[i],t) for i in range(1,len(a)))
 return points[0][1:] if y<points[0][0] else points[-1][1:]

class Voxel:
 def __init__(self):self.v={}
 def set(self,x,y,z,m):
  assert -40<=x<40 and 0<=y<160 and -40<=z<40,(x,y,z,m)
  self.v[x,y,z]=m
 def ell(self,x,y,z,rx,ry,rz,m):
  for yy in range(max(0,math.floor(2*(y-ry))),min(160,math.ceil(2*(y+ry)))):
   a=((yy+.5)*.5-y)/ry
   for zz in range(max(-40,math.floor(2*(z-rz))),min(40,math.ceil(2*(z+rz)))):
    b=((zz+.5)*.5-z)/rz
    if a*a+b*b>1:continue
    for xx in range(max(-40,math.floor(2*(x-rx))),min(40,math.ceil(2*(x+rx)))):
     c=((xx+.5)*.5-x)/rx
     if a*a+b*b+c*c<=1:self.set(xx,yy,zz,m)
 def path(self,pts,r,m):
  if isinstance(r,(float,int)):r=(r,r,r)
  for a,b in zip(pts,pts[1:]):
   n=max(1,math.ceil(math.dist(a,b)*3))
   for j in range(n+1):self.ell(*(lerp(a[k],b[k],j/n) for k in range(3)),*r,m)
 def tapered(self,a,b,r1,r2,m):
  n=max(1,math.ceil(math.dist(a,b)*3))
  if isinstance(r1,(float,int)):r1=(r1,)*3
  if isinstance(r2,(float,int)):r2=(r2,)*3
  for j in range(n+1):
   t=j/n;self.ell(*(lerp(a[k],b[k],t) for k in range(3)),*(lerp(r1[k],r2[k],t) for k in range(3)),m)
 def loft(self,points,base,folds=0,amp=0):
  for yy in range(max(0,int(points[0][0]*2)),min(160,math.ceil(points[-1][0]*2))):
   y=(yy+.5)/2;cx,cz,rx,rz=profile(points,y)
   for zz in range(max(-40,int(2*(cz-rz-amp-1))),min(40,math.ceil(2*(cz+rz+amp+1)))):
    for xx in range(max(-40,int(2*(cx-rx-amp-1))),min(40,math.ceil(2*(cx+rx+amp+1)))):
     u=((xx+.5)/2-cx)/rx;w=((zz+.5)/2-cz)/rz; rr=math.hypot(u,w);a=math.atan2(w,u)
     f=math.sin(a*folds+y*.15+1.1*math.sin(2*a-y*.12)) if folds else 0
     if rr<=1+amp*f/min(rx,rz):
      m=base
      if base=='blue' and rr>.80:m='blue_light' if f>.52 else 'navy' if f<-.28 else 'blue'
      self.set(xx,yy,zz,m)

def ring(s,rx,ry,cy,z,thick,m):
 for i in range(280):
  a=i*math.tau/280;s.ell(rx*math.sin(a),cy+ry*math.cos(a),z,thick,thick,.95,m)

def star(s,x,y,z,r,m):
 s.ell(x,y,z,.40,r,.46,m);s.ell(x,y,z,r*.76,.36,.46,m);s.ell(x,y,z,.67,.67,.55,m)

def make_ananke():
 s=Voxel()
 # Short, minimal plinth: navy celestial disc, thin gilt ring, pale edge and feet.
 s.ell(0,1.2,0,15.6,1.2,12.4,'stone_dark');s.ell(0,2.4,0,15,1,11.9,'navy');s.ell(0,3.05,0,14.7,.54,11.6,'gold_shadow');s.ell(0,3.6,0,13.8,.66,11,'stone')
 # Outer celestial dial is behind the figure; an inner amber solar halo is closer to head.
 ring(s,17.1,17.2,60.9,6.8,1.48,'navy');ring(s,17.9,17.9,60.9,6.8,.5,'gold_shadow');ring(s,16.0,16.0,60.9,6.8,.37,'gold')
 for i in range(16):
  a=i*math.tau/16;xx=17.05*math.sin(a);yy=60.9+17.2*math.cos(a)
  if i%4==0:star(s,xx,yy,5.78,1.25,'gold_light')
  else:s.ell(xx,yy,5.73,.52,.52,.38,'gold_light')
 ring(s,11.4,11.8,65.1,4.5,1.00,'gold_light');ring(s,12.4,12.8,65.1,4.7,.52,'gold_shadow')
 for i in (1,3,5,7,9,11,13,15):
  a=i*math.tau/16;star(s,11.4*math.sin(a),65.1+11.8*math.cos(a),3.48,.64,'ivory')
 # Modelling the figure with broad lower folds and a corseted slender waist.
 s.loft([(3.5,-1.4,0,11.8,7.7),(8,-1.7,.1,11.0,7.25),(15,-1.7,.6,10.3,6.1),(23,-.7,0,7.7,4.7),(33,.45,0,6.0,4.45),(40,.5,.1,5.2,3.6),(45,.25,.2,5.2,3.6),(50,0,.1,6.5,4.05),(55,0,.6,6.8,3.75),(56.7,0,.7,4.6,3.1)],'blue',10,.94)
 # The back of the garment has additional long curved flow down to the pedestal.
 for i in range(6):
  coords=[]
  for j in range(44):
   t=j/43;y=5+47*t;x=lerp((i-2.5)*3.4,(i-2.5)*1.7,t)+1.5*math.sin(t*3.9+i*.55);z=lerp(7.7,3.2,t)+1.35*math.sin(i*1.1+t*6)
   coords.append((x,y,z))
  s.path(coords,(.87,1.2,1.0),'navy' if i%2 else 'blue_light')
 # Cream wrap across chest and shoulders, double gold seam.
 for side in (-1,1):
  s.ell(side*3,52.2,-2.82,2.95,3.75,1.52,'blue_light')
  pp=[(side*5.0,55.7,-.8),(side*4.4,54.6,-3.0),(side*2.6,52.4,-4.2),(side*.75,49.75,-4.2)]
  s.path(pp,(1.00,1.03,.8),'cream');s.path([(x,y+.65,z-.18) for x,y,z in pp],(.35,.46,.4),'gold')
 # A sculpted, gold-trimmed sash, flowing spirally around gown rather than painted flat stripes.
 for k in (0,1):
  for j in range(154):
   t=j/153;y=6+41*t;a=-2.6+4.9*t+k*2.95;r=10.4-5.3*t
   x=lerp(-1.55,.25,t)+r*math.sin(a);z=(8.35-4.85*t)*math.cos(a)
   width=1.15+.4*math.sin(PI*t);s.ell(x,y,z,width,1.3,1.05,'cream')
   s.ell(x,y+.98,z+.15,.86,.50,1.06,'gold_light')
 # Two sweeping independent scarf ribbons wrap behind hips and then flare forwards near the base.
 for side in (-1,1):
  for j in range(90):
   t=j/89;y=5.5+52*t;x=side*(6.8+4.2*math.sin(PI*t)+1.3*math.sin(t*7))+(.7*math.sin(t*3));z=3.8+3.5*math.sin(t*4.4+side*.7)
   # Shoulders anchored; long curled streamers are volumetric bands.
   if t>.86:x=lerp(x,side*5.4,(t-.86)/.14);z=lerp(z,.6,(t-.86)/.14)
   s.ell(x,y,z,1.65,1.45,.72,'cream');s.ell(x+side*1.37,y,z,.38,1.22,.8,'gold');s.ell(x-side*1.37,y,z,.38,1.15,.75,'gold_light')
 # Open, long adult arms, bare shoulders, wrists turned upwards; hands and fingers individuated.
 for side in (-1,1):
  sh=(side*6,55,.25);el=(side*11.65,48.5,-.8);wr=(side*15.35,46.8,-4.2)
  s.ell(*sh,2.45,2.55,2.65,'skin')
  s.tapered(sh,el,(2.2,2.4,2.2),(1.45,1.55,1.5),'skin');s.tapered(el,wr,(1.55,1.63,1.6),(.92,1.1,1.15),'skin_light')
  s.ell(*wr,1.12,1.0,1.18,'gold')
  s.ell(side*16.75,47.0,-4.95,1.55,.7,1.45,'skin_light')
  for i in range(4):
   x=side*(16.75 +.22*i);z=-6.1+i*.6
   s.tapered((x,47.0,z),(side*(18.5-.19*i),47.4,z-.5),(.38,.36,.37),(.30,.32,.30),'skin_light')
  s.tapered((side*15.8,47.2,-5.3),(side*16.05,48.2,-6.4),.47,.34,'skin')
 # Neck, shoulders, elegant elongated adult face. Hair surrounds but does not conceal face.
 s.ell(0,57.1,.25,2.9,2.65,2.5,'skin');s.tapered((0,57,.3),(0,62,.3),(2.2,2.3,2.2),(1.9,2.35,1.92),'skin')
 # Face is front (negative z) and skull comes back naturally. Soft narrow chin and upper hair line.
 s.ell(0,66.5,.35,4.15,5.7,4.10,'skin')
 s.ell(0,65.15,-2.2,3.9,4.7,2.8,'skin_light');s.ell(0,62.45,-1.45,2.40,2.25,2.15,'skin_light')
 for side in (-1,1):
  s.ell(side*3.74,66.2,.0,.62,1.5,.87,'skin_shade');s.ell(side*2.65,65.55,-3.49,1.14,1.31,1.06,'skin')
 # Nose rendered as small protruding bridge and tip, not beak. Lips sculpted shallow.
 s.ell(0,66.45,-4.30,.65,1.95,.88,'skin_light');s.ell(0,64.95,-4.65,.80,.55,.64,'skin');s.ell(0,63.64,-4.04,1.17,.34,.48,'lip');s.ell(0,63.25,-3.98,1.06,.25,.45,'skin_shade')
 for side in (-1,1):
  x=side*1.73;s.ell(x,67.55,-4.24,1.16,.34,.57,'skin_shade');s.ell(x,67.33,-4.56,1.04,.34,.4,'eye_light');s.ell(x-side*.12,67.32,-4.87,.39,.38,.31,'eye');s.ell(x+side*.36,67.4,-4.75,.35,.23,.29,'brow');s.ell(x,68.22,-4.30,1.05,.26,.43,'brow')
 # Layered turquoise hair; body of skull behind and flow from temples and down back.
 s.ell(0,69.65,.55,4.45,3.4,4.35,'hair_dark');s.ell(0,68.1,2.32,4.35,5.3,2.65,'hair')
 for side in (-1,1):
  for k in range(5):
   pp=[]
   for j in range(55):
    t=j/54;y=70-(25+1.8*k)*t;xx=side*(3.2+.57*k+2.1*math.sin(t*6.6+.83*k)*t+2.7*t);zz=.9+1.00*k+2.25*t+1.25*math.sin(t*5+k*.7)
    pp.append((xx,y,zz));s.ell(xx,y,zz,1.12-.18*t,1.35,1.1,'hair' if k%3 else 'hair_dark')
   s.path([(x+side*.58,y,z-.55) for x,y,z in pp],(.37,.8,.42),'hair_light' if k%2 else 'hair_gold')
  # Side-swept bangs frame the forehead and keep eyes exposed.
  pp=[(side*.2,71.9,-2.5),(side*2.00,71.1,-3.15),(side*3.25,69.8,-3.16),(side*3.6,68.1,-2.4),(side*4.4,66.6,-1.1)]
  s.path(pp,(.92,.80,.68),'hair');s.path([(x,y+.45,z-.40) for x,y,z in pp],(.37,.4,.38),'hair_light')
 # Rear center locks hide the base of skull and form a complete, thick head of hair.
 for k in range(6):
  pp=[]
  for j in range(61):
   t=j/60;y=70-(27.5+2.0*(k%3))*t;x=(k-2.5)*1.20+1.45*math.sin(t*5.7+k*.68)*t;z=4.4+2.4*t+.80*math.sin(t*7+k*.59)
   pp.append((x,y,z));s.ell(x,y,z,1.02-.17*t,1.35,1.18,'hair' if k%2 else 'hair_dark')
  s.path([(x,y,z+.90) for x,y,z in pp],(.43,.82,.48),'hair_light' if k%2 else 'hair_gold')
 # Star diadem, brass chain following the forehead. Join to hair at all three anchors.
 for i in range(44):
  a=-1.25+2.5*i/43;x=4.65*math.sin(a);z=.55-4.2*math.cos(a);s.ell(x,71.25+.52*math.cos(a),z,.5,.48,.52,'gold')
 for x,y,z,r in [(0,73.55,-3.8,1.95),(-3.25,71.95,-2.45,1.1),(3.25,71.95,-2.45,1.1)]:
  s.path([(x,y-1.1,z+.32),(x,y,z)],.48,'gold');star(s,x,y,z-.22,r,'gold_light');s.ell(x,y,z-.65,.52,.54,.35,'ivory')
 # Earth, float illusion with carved thin support from waist plus hanging arcs of fate from each palm.
 s.path([(.35,40.5,-3.2),(.35,44.5,-8),(0,45.3,-9.8)],(.5,.62,.66),'gold_shadow')
 cx,cy,cz=0,45.5,-12.0;R=5.0
 for y in range(80,103):
  for z in range(-36,-13):
   for x in range(-11,11):
    dx=(x*.5+.25-cx)/R;dy=(y*.5+.25-cy)/R;dz=(z*.5+.25-cz)/R;rr=dx*dx+dy*dy+dz*dz
    if rr>1:continue
    a=math.atan2(dx,-dz);b=math.asin(max(-1,min(1,dy)));h=.77*math.sin(a*2.2+b*1.2)+.53*math.cos(a*4.2-b*2.9)+.26*math.sin(a*7+b*5.2)
    m='ivory' if abs(dy)>.87 else 'green' if h>.37 else 'water' if h<.21 else 'sky';s.set(x,y,z,m)
 # Faint gold arcs from both open hands cradle the globe: thin, sculpted tracks, not overlapping its front.
 for side in (-1,1):
  pts=[]
  for j in range(40):
   t=j/39;pts.append((side*lerp(16.9,4.9,t),lerp(46.7,43.6,t)+1.35*math.sin(PI*t),lerp(-4.9,-10.8,t)))
  s.path(pts,.39,'gold_light')
 return s

W,H=600,680

def png(path,buf):
 def chunk(t,d):return struct.pack('>I',len(d))+t+d+struct.pack('>I',zlib.crc32(t+d)&0xffffffff)
 raw=b''.join(b'\x00'+buf[y*W*3:(y+1)*W*3] for y in range(H));path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',W,H,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))

def preview(occ,yaw,elev,name):
 a,b=math.radians(yaw),math.radians(elev);sx,cz=math.sin(a),-math.cos(a);sb,cb=math.sin(b),math.cos(b)
 def proj(p):
  x,y,z=p;dep=x*sx+z*cz
  return W/2+(x*math.cos(a)+z*math.sin(a))*3.72,H-29-(y*cb-dep*sb)*3.72
 normals=[((-1,0,0),.78),((1,0,0),.70),((0,-1,0),.56),((0,1,0),1.17),((0,0,-1),1.03),((0,0,1),.86)]
 vis=[(n,l) for n,l in normals if n[0]*sx*cb+n[1]*sb+n[2]*cz*cb>1e-6];faces=[]
 for (x,y,z),m in occ.items():
  for n,light in vis:
   dx,dy,dz=n
   if (x+dx,y+dy,z+dz) in occ:continue
   if dx:
    xx=x+(dx>0);q=((xx,y,z),(xx,y,z+1),(xx,y+1,z+1),(xx,y+1,z));tang=[(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)]
   elif dy:
    yy=y+(dy>0);q=((x,yy,z),(x+1,yy,z),(x+1,yy,z+1),(x,yy,z+1));tang=[(1,0,0),(-1,0,0),(0,0,1),(0,0,-1)]
   else:
    zz=z+(dz>0);q=((x,y,zz),(x+1,y,zz),(x+1,y+1,zz),(x,y+1,zz));tang=[(1,0,0),(-1,0,0),(0,1,0),(0,-1,0)]
   ao=sum((x+dx+tx,y+dy+ty,z+dz+tz) in occ for tx,ty,tz in tang);shade=light*(1-.07*ao)
   depth=sum((p[0]*sx+p[2]*cz)*cb+p[1]*sb for p in q)/4
   col=bytes(min(255,int(c*shade)) for c in PAL[m]);faces.append((depth,[proj(p) for p in q],col))
 buf=bytearray()
 for y in range(H):
  for x in range(W):
   v=int(14*math.hypot((x-W/2)/W,(y-H/2)/H));buf.extend((25-v,33-v,48-v))
 for _,p,col in sorted(faces,key=lambda f:f[0]):
  for y in range(max(0,int(min(v for _,v in p))),min(H-1,math.ceil(max(v for _,v in p)))+1):
   for x in range(max(0,int(min(v for v,_ in p))),min(W-1,math.ceil(max(v for v,_ in p)))+1):
    signs=[]
    for i in range(4):
     ax,ay=p[i];bx,by=p[(i+1)%4];signs.append((bx-ax)*(y+.5-ay)-(by-ay)*(x+.5-ax))
    if min(signs)>=-.001 or max(signs)<=.001:
     k=(y*W+x)*3;buf[k:k+3]=col
 png(OUT/(name+'.png'),buf)

def export_sections(occ):
 # Greedily merge 1/16 voxels to cube elements within each native 16x16x16 block cell.
 from collections import defaultdict
 groups=defaultdict(dict)
 for (x,y,z),m in occ.items():
  groups[(x+40)//16,y//16,(z+40)//16][(x+40)%16,y%16,(z+40)%16]=m
 target=OUT/'native_5x5x10_sections';target.mkdir(exist_ok=True)
 total=0;maxe=0;covered=0
 for cell,c in groups.items():
  elements=[];covered+=len(c)
  while c:
   x,y,z=min(c,key=lambda p:(p[1],p[2],p[0]));m=c[x,y,z];xx=x+1
   while xx<16 and c.get((xx,y,z))==m:xx+=1
   zz=z+1
   while zz<16 and all(c.get((a,y,zz))==m for a in range(x,xx)):zz+=1
   yy=y+1
   while yy<16 and all(c.get((a,yy,b))==m for a in range(x,xx) for b in range(z,zz)):yy+=1
   for a in range(x,xx):
    for b in range(y,yy):
     for d in range(z,zz):del c[a,b,d]
   elements.append({'from':[x,y,z],'to':[xx,yy,zz],'faces':{f:{'texture':'#'+m} for f in ('north','south','east','west','up','down')}})
  total+=len(elements);maxe=max(maxe,len(elements))
  (target/('cell_%d_%d_%d.json'%cell)).write_text(json.dumps({'ambientocclusion':False,'textures':{m:'everterra_next:block/ananke_prototype/'+m for m in PAL},'elements':elements},separators=(',',':')))
 print('native section cells',len(groups),'elements',total,'max per cell',maxe,'voxels covered',covered)

if __name__=='__main__':
 OUT.mkdir(parents=True,exist_ok=True);s=make_ananke();occ=s.v;keys=set(occ);cs=[]
 while keys:
  stack=[keys.pop()];count=0
  while stack:
   x,y,z=stack.pop();count+=1
   for q in ((x+1,y,z),(x-1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z+1),(x,y,z-1)):
    if q in keys:keys.remove(q);stack.append(q)
  cs.append(count)
 print('bounds',[(min(p[i] for p in occ),max(p[i] for p in occ)) for i in range(3)],'voxels',len(occ),'components',sorted(cs,reverse=True)[:20],flush=True)
 for a,b,n in [(8,7,'ananke-front'),(48,7,'ananke-quarter'),(92,8,'ananke-side'),(188,8,'ananke-rear')]:preview(occ,a,b,n)
 export_sections(occ)
 (OUT/'palette.json').write_text(json.dumps(PAL,indent=2))
 tex=OUT/'textures_ananke_prototype';tex.mkdir(exist_ok=True)
 def chunk(t,d):return struct.pack('>I',len(d))+t+d+struct.pack('>I',zlib.crc32(t+d)&0xffffffff)
 for name,c in PAL.items():
  rows=[]
  for y in range(16):
   row=[]
   for x in range(16):
    v=round(1.8*math.sin(.71*x+.63*y)+.8*math.sin(1.35*x-1.8*y));row.extend(max(0,min(255,cc+v)) for cc in c)
   rows.append(b'\x00'+bytes(row))
  (tex/(name+'.png')).write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',16,16,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(rows),9))+chunk(b'IEND',b''))


