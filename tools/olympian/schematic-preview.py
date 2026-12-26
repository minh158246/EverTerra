"""Preview exact original source schematic and resampled geometry without modifying mod assets."""
from schematic_import import *
import zlib
W,H=340,420
P=pathlib.Path(__file__).resolve().parents[2]/'Output/alpha/OlympianSchematicImports'
def png(path,buf):
 def chunk(tag,d):return struct.pack('>I',len(d))+tag+d+struct.pack('>I',zlib.crc32(tag+d)&0xffffffff)
 raw=b''.join(b'\x00'+buf[y*W*3:(y+1)*W*3] for y in range(H));path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',W,H,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))
def render(occ,yaw,path,elev=12):
 b=bbox(occ);cx=(b[0][0]+b[0][1]+1)/2;cz=(b[2][0]+b[2][1]+1)/2;miny=b[1][0];height=b[1][1]-miny+1
 scale=min(310/height,260/max(b[0][1]-b[0][0]+1,b[2][1]-b[2][0]+1))
 a=math.radians(yaw);b=math.radians(elev);sx=math.sin(a);czn=-math.cos(a);sinb=math.sin(b);cosb=math.cos(b)
 def proj(p):
  x,y,z=p;x-=cx;z-=cz;y-=miny;dep=x*sx+z*czn
  return W/2+(x*math.cos(a)+z*math.sin(a))*scale,H-46-(y*cosb-dep*sinb)*scale
 normals=[((-1,0,0),.76),((1,0,0),.70),((0,-1,0),.5),((0,1,0),1.13),((0,0,-1),.95),((0,0,1),.84)]
 vis=[(n,li) for n,li in normals if n[0]*sx*cosb+n[1]*sinb+n[2]*czn*cosb>1e-6];faces=[]
 for (x,y,z),m in occ.items():
  for n,li in vis:
   dx,dy,dz=n
   if (x+dx,y+dy,z+dz) in occ:continue
   if dx:
    xx=x+(dx>0);q=((xx,y,z),(xx,y,z+1),(xx,y+1,z+1),(xx,y+1,z))
   elif dy:
    yy=y+(dy>0);q=((x,yy,z),(x+1,yy,z),(x+1,yy,z+1),(x,yy,z+1))
   else:
    zz=z+(dz>0);q=((x,y,zz),(x+1,y,zz),(x+1,y+1,zz),(x,y+1,zz))
   depth=sum((p[0]*sx+p[2]*czn)*cosb+p[1]*sinb for p in q)/4
   col=bytes(min(255,int(v*li)) for v in PALETTE[m]);faces.append((depth,[proj(p) for p in q],col))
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
 for g in ('Poseidon','Athena'):
  f=next((P/g).glob('*.schem'));dims,occ=read_schematic(f);orig=source_materials(occ)
  for a in (0,90,180,270):render(orig,a,P/g/f'original-{a}.png')
  for res in (8,16):
   o,factors=resample(occ,res,True);print(g,res,factors,len(o),bbox(o),flush=True)
   for a in (0,90,180,270):render(o,a,P/g/f'scale{res}-{a}.png')
  o,factors=resample(occ,16,False);print(g,'anisotropic',factors,len(o),bbox(o),flush=True)
  for a in (0,90,180,270):render(o,a,P/g/f'aniso16-{a}.png')
