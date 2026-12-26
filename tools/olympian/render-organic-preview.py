"""Multi-angle renders from exact generated sectional Minecraft model JSON.
No generated/painted illustration and no third-party model mesh.
"""
import pathlib,json,math,zlib,struct
P=pathlib.Path(__file__).resolve().parents[2];A=P/'src/main/resources/assets/everterra_next'
out=P/'Output/alpha/OlympianReferenceStatues';out.mkdir(parents=True,exist_ok=True)
W,H=270,310
gods=['zeus','poseidon','hades','athena','apollo','hermes','hera','hestia','ares','artemis','hephaestus','aphrodite','demeter','dionysus','chaos','cronus','ananke']
def color_from_png(p):
 # PNG is simple unfiltered RGB synthetic texture; recover mean color for preview.
 b=p.read_bytes();i=8;d=b''
 while i<len(b):
  n=struct.unpack('>I',b[i:i+4])[0];t=b[i+4:i+8]
  if t==b'IDAT':d+=b[i+8:i+8+n]
  i+=n+12
 raw=zlib.decompress(d);px=[raw[y*49+1:y*49+49] for y in range(16)];vals=b''.join(px)
 return tuple(sum(vals[j::3])//256 for j in range(3))
mats={p.stem:color_from_png(p) for p in (A/'textures/block/olympian').glob('*.png')}
def png(path,buf):
 def chunk(tag,d):return struct.pack('>I',len(d))+tag+d+struct.pack('>I',zlib.crc32(tag+d)&0xffffffff)
 raw=b''.join(b'\x00'+buf[y*W*3:(y+1)*W*3] for y in range(H))
 path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',W,H,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))
def model(god):
 occ={};used=set()
 d=json.loads((A/'blockstates'/f'statue_{god}.json').read_text())['variants']
 for key,v in d.items():
  if 'facing=north' not in key or v['model'].endswith('/empty'):continue
  i=int(key.split('part=')[1]);bx=i%5*8-20
  if i<150:by=i//15*8;bz=(i//5%3+1)*8-20
  else:by=(i-150)//10*8;bz=(0 if (i-150)%10<5 else 4)*8-20
  f=A/'models'/(v['model'].split(':')[1]+'.json');used.add(f.name)
  for e in json.loads(f.read_text())['elements']:
   x1,y1,z1=[int(v/2) for v in e['from']];x2,y2,z2=[int(v/2) for v in e['to']]
   m=e['faces']['north']['texture'][1:]
   for x in range(x1,x2):
    for y in range(y1,y2):
     for z in range(z1,z2):occ[(x+bx,y+by,z+bz)]=m
 return occ
def polygons(occ,yaw,elev):
 a=math.radians(yaw);b=math.radians(elev)
 sx=math.sin(a);cz=-math.cos(a);sinb=math.sin(b);cosb=math.cos(b)
 def proj(p):
  x,y,z=p;dep=x*sx+z*cz
  return 135+(x*math.cos(a)+z*math.sin(a))*3.28,280-(y*cosb-dep*sinb)*3.28
 normals=[((-1,0,0),.76),((1,0,0),.70),((0,-1,0),.5),((0,1,0),1.13),((0,0,-1),.95),((0,0,1),.84)]
 vis=[(n,light) for n,light in normals if n[0]*sx*cosb+n[1]*sinb+n[2]*cz*cosb>1e-6]
 faces=[]
 for (x,y,z),m in occ.items():
  for n,light in vis:
   dx,dy,dz=n
   if (x+dx,y+dy,z+dz) in occ:continue
   if dx:
    xx=x+(1 if dx>0 else 0);q=((xx,y,z),(xx,y,z+1),(xx,y+1,z+1),(xx,y+1,z))
   elif dy:
    yy=y+(1 if dy>0 else 0);q=((x,yy,z),(x+1,yy,z),(x+1,yy,z+1),(x,yy,z+1))
   else:
    zz=z+(1 if dz>0 else 0);q=((x,y,zz),(x+1,y,zz),(x+1,y+1,zz),(x,y+1,zz))
   depth=sum((p[0]*sx+p[2]*cz)*cosb+p[1]*sinb for p in q)/4
   rgb=mats[m];lit=tuple(min(255,int(c*light)) for c in rgb)
   faces.append((depth,[proj(p) for p in q],lit))
 return sorted(faces,key=lambda f:f[0])
def raster(points,col,buf):
 lo=max(0,int(min(y for _,y in points)));hi=min(H-1,math.ceil(max(y for _,y in points)))
 lox=max(0,int(min(x for x,_ in points)));hix=min(W-1,math.ceil(max(x for x,_ in points)))
 rgb=bytes(col)
 for y in range(lo,hi+1):
  for x in range(lox,hix+1):
   signs=[]
   for i in range(4):
    ax,ay=points[i];bx,by=points[(i+1)%4]
    signs.append((bx-ax)*(y+.5-ay)-(by-ay)*(x+.5-ax))
   if all(k>=-.001 for k in signs) or all(k<=.001 for k in signs):
    k=(y*W+x)*3;buf[k:k+3]=rgb
for god in gods:
 occ=model(god);keys=set(occ);n=len(keys);comp=[]
 while keys:
  stack=[keys.pop()];v=0
  while stack:
   xx,yy,zz=stack.pop();v+=1
   for q in ((xx-1,yy,zz),(xx+1,yy,zz),(xx,yy-1,zz),(xx,yy+1,zz),(xx,yy,zz-1),(xx,yy,zz+1)):
    if q in keys:keys.remove(q);stack.append(q)
  comp.append(v)
 print(god,len(occ),round(max(comp)*100/n,2),'components',len(comp),flush=True)
 for angle,tag in [(28,'front'),(105,'side'),(205,'rear')]:
  buf=bytearray()
  for y in range(H):
   for x in range(W):
    v=int(15*math.hypot((x-W/2)/W,(y-H/2)/H));buf.extend((31-v,39-v,51-v))
  for _,poly,rgb in polygons(occ,angle,17):raster(poly,rgb,buf)
  png(out/(god+'-'+tag+'.png'),buf)
