"""Static reference/UV/texture audit plus approximate CPU geometry contact sheet.
The sheet uses the actual cuboid faces, projected at each item's GUI angle.
It is not an in-game render; texture color is sampled from each source tile."""
from pathlib import Path
import json,math,struct,zlib,hashlib
STAGE=Path(__file__).resolve().parents[3]/"build/preview97-stage-olympus-materials"
ROOT=STAGE/"src/main/resources/assets/everterra_next"
LIVE=Path.cwd()/"src/main/resources/assets/everterra_next"
info=json.loads((STAGE/"audit.json").read_text())
assert len(info)==32 and sum(v["kind"]=="emblem" for v in info.values())==13
def read(p):
 data=p.read_bytes();assert data[:8]==b"\x89PNG\r\n\x1a\n"
 pos=8;chunks=[];wh=None
 while pos<len(data):
  ln=struct.unpack("!I",data[pos:pos+4])[0];kind=data[pos+4:pos+8];blob=data[pos+8:pos+8+ln]
  assert zlib.crc32(kind+blob)&0xffffffff==struct.unpack("!I",data[pos+8+ln:pos+12+ln])[0]
  if kind==b"IHDR":wh=struct.unpack("!2I5B",blob);assert wh[2:]==(8,6,0,0,0)
  if kind==b"IDAT":chunks.append(blob)
  pos+=ln+12
  if kind==b"IEND":break
 raw=zlib.decompress(b"".join(chunks));w,h=wh[:2];assert len(raw)==h*(w*4+1) and all(raw[y*(w*4+1)]==0 for y in range(h))
 return w,h,raw
def sample(p):
 w,h,raw=read(p);out=[]
 for i in range(16):
  ox=(i%4)*w//4;oy=(i//4)*w//4;span=w//4;vals=[]
  for y in range(oy+span//5,oy+span*4//5,4):
   for x in range(ox+span//5,ox+span*4//5,4):
    off=y*(w*4+1)+1+x*4;vals.append(raw[off:off+3])
  out.append(tuple(round(sum(v[k] for v in vals)/len(vals)) for k in range(3)))
 return out
def rot(v,axis,angle):
 x,y,z=v;a=math.radians(angle);c=math.cos(a);s=math.sin(a)
 if axis=="x":return x,y*c-z*s,y*s+z*c
 if axis=="y":return x*c+z*s,y,-x*s+z*c
 return x*c-y*s,x*s+y*c,z
def cross(a,b):return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def sub(a,b):return tuple(x-y for x,y in zip(a,b))
def draw_mesh(model,colors):
 faces=[]
 for e in model["elements"]:
  a=e["from"];b=e["to"];pts=[(x,y,z) for x in (a[0],b[0]) for y in (a[1],b[1]) for z in (a[2],b[2])]
  if "rotation" in e:
   rr=e["rotation"];o=rr["origin"];pts=[tuple(x+y for x,y in zip(rot(sub(q,o),rr["axis"],rr["angle"]),o)) for q in pts]
  transformed=[]
  for q in pts:
   q=sub(q,(8,8,8))
   for axis,ang in (("y",-23),("x",12),("z",-8)):q=rot(q,axis,ang)
   transformed.append(q)
  for ids in [(0,2,6,4),(1,5,7,3),(0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6)]:
   poly=[transformed[i] for i in ids]
   n=cross(sub(poly[1],poly[0]),sub(poly[2],poly[0]));length=math.sqrt(sum(x*x for x in n))
   if n[2]<=.00001:continue
   n=tuple(x/length for x in n)
   uv=e["faces"]["north"]["uv"];tile=int(uv[0]//4)+4*int(uv[1]//4);col=colors[tile]
   light=min(1.12,.72+.29*n[2]+.20*n[1]-.08*n[0])
   if e.get("light_emission"):light=max(.94,light)
   color=tuple(max(0,min(255,round(x*light))) for x in col)
   faces.append((sum(q[2] for q in poly)/4,poly,color))
 return sorted(faces,key=lambda f:f[0])
CELL=148;COLS=8;ROWS=4;W=COLS*CELL;H=ROWS*CELL;buf=bytearray(W*H*4)
for y in range(H):
 for x in range(W):
  c=(25,32,43) if (x//CELL+y//CELL)%2 else (31,38,49);i=(y*W+x)*4;buf[i:i+4]=bytes((*c,255))
def fill(poly,col,ox,oy):
 scale=8.9;poly=[(ox+CELL/2+x*scale,oy+CELL/2-y*scale) for x,y,z in poly]
 y0=max(oy,math.floor(min(y for x,y in poly)));y1=min(oy+CELL-1,math.ceil(max(y for x,y in poly)))
 val=bytes((*col,255))
 for y in range(y0,y1+1):
  links=[]
  for a,b in zip(poly,poly[1:]+poly[:1]):
   if min(a[1],b[1])<=y+.5<max(a[1],b[1]):links.append(a[0]+(b[0]-a[0])*(y+.5-a[1])/(b[1]-a[1]))
  links.sort()
  for xa,xb in zip(links[::2],links[1::2]):
   x0=max(ox,math.floor(xa));x1=min(ox+CELL-1,math.ceil(xb))
   if x0<=x1:
    i=(y*W+x0)*4;buf[i:i+4*(x1-x0+1)]=val*(x1-x0+1)
hashes=set()
for idx,name in enumerate(info):
 m=json.loads((ROOT/"models/item"/(name+".json")).read_text());base=LIVE/"items"/(name+".json")
 assert json.loads(base.read_text())["model"]["model"]=="everterra_next:item/"+name
 assert len(m["elements"])==info[name]["elements"]
 assert "parent" not in m
 assert m["textures"]["atlas"]=="everterra_next:item/"+name+"_p97"
 assert m["textures"]["particle"]=="everterra_next:item/"+name+"_p97_static"
 for e in m["elements"]:
  assert len(e["faces"])==6 and all(-16<=x<=32 for x in e["from"]+e["to"])
  assert all(a<b for a,b in zip(e["from"],e["to"]))
  for face in e["faces"].values():
   assert face["texture"]=="#atlas" and all(0<=x<=16 for x in face["uv"]) and face["uv"][0]<face["uv"][2] and face["uv"][1]<face["uv"][3]
  if "rotation" in e:assert e["rotation"]["axis"] in "xyz" and math.isfinite(e["rotation"]["angle"])
 for key in ("gui","firstperson_righthand","thirdperson_righthand","ground","fixed"):assert key in m["display"]
 a=ROOT/"textures/item"/(name+"_p97.png");b=ROOT/"textures/item"/(name+"_p97_static.png")
 w,h,raw=read(a);ws,hs,_=read(b);assert w==h//info[name]["frames"]==ws==hs==info[name]["atlas_width"]
 digest=hashlib.sha256(raw).digest();assert digest not in hashes;hashes.add(digest)
 meta=a.with_suffix(".png.mcmeta")
 if info[name]["animated"]:
  props=json.loads(meta.read_text())["animation"];assert props["width"]==props["height"]==w
 else:assert not meta.exists()
 colors=sample(b);faces=draw_mesh(m,colors)
 for depth,poly,col in faces:fill(poly,col,idx%COLS*CELL,idx//COLS*CELL)
def chunk(t,d):return struct.pack("!I",len(d))+t+d+struct.pack("!I",zlib.crc32(t+d)&0xffffffff)
(STAGE/"contact-sheet.png").write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack("!2I5B",W,H,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(b"".join(b"\0"+buf[y*W*4:(y+1)*W*4] for y in range(H)),6))+chunk(b"IEND",b""))
(STAGE/"contact-sheet-index.txt").write_text("\n".join(f"row {i//COLS+1} col {i%COLS+1}: {name}" for i,name in enumerate(info))+"\n")
print("PASS",len(info),"definitions unchanged;",sum(i["elements"] for i in info.values()),"cuboids, 64 PNGs,",sum(i["animated"] for i in info.values()),"mcmeta, all geometry/UV/reference and texture hashes verified.")
