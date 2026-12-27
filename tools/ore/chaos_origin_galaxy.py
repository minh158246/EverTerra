"""Substitute an original, coherent black-hole galaxy in tile 9 of the
existing RGBA material atlas. Input/output PNG is standard filter-0 RGBA."""
from pathlib import Path
import sys,struct,zlib,math,random
p=Path(sys.argv[1]);raw=p.read_bytes();off=8;data=bytearray()
while off<len(raw):
 n=struct.unpack_from("!I",raw,off)[0];kind=raw[off+4:off+8];v=raw[off+8:off+8+n];off+=n+12
 if kind==b"IHDR": W,H,depth,color,_,_,_=struct.unpack("!2I5B",v)
 if kind==b"IDAT":data.extend(v)
assert W==H==2048 and depth==8 and color==6
pixels=bytearray(zlib.decompress(data));stride=W*4+1;assert all(pixels[y*stride]==0 for y in range(H))
T=W//4;ox=T;oy=2*T
rng=random.Random(120271);stars={(rng.randrange(T),rng.randrange(T)):rng.uniform(.45,1) for _ in range(950)}
sat=lambda x:max(0.,min(1.,x))
for y in range(T):
 for x in range(T):
  X=(x+.5)/T*2-1;Y=(y+.5)/T*2-1;r=math.hypot(X,Y);a=math.atan2(Y,X)
  n=.5+.20*math.sin(X*13+Y*8+2*math.sin(Y*9))+.16*math.cos(Y*21-X*14+2.8*math.sin(X*7))+.08*math.sin(X*57+Y*39)+.04*math.sin(X*137-Y*112)
  twist=a*2.0-7.4*math.log(max(.12,r))+.7*n+.25*math.sin(a*7)
  warm=sat(.5+.5*math.cos(twist))**7;cold=sat(.5+.5*math.cos(twist+math.pi))**7
  envelope=math.exp(-((r-.54)/.41)**2)*sat((r-.13)/.11)
  photon=math.exp(-((r-.20)/.035)**2)*(0.45+.55*n)
  outer=sat((1.04-r)/.24)
  nebula=(n*n)*.28*envelope
  R=7+180*warm*envelope+75*cold*envelope+88*photon+50*nebula
  G=6+94*warm*envelope+121*cold*envelope+190*photon+29*nebula
  B=27+68*warm*envelope+239*cold*envelope+253*photon+125*nebula
  if r<.145:R,G,B=2,2,8
  else:
   star=stars.get((x,y),0);R+=225*star;G+=240*star;B+=255*star
  R=5+(R-5)*outer;G=5+(G-5)*outer;B=15+(B-15)*outer
  at=(oy+y)*stride+1+(ox+x)*4;pixels[at:at+4]=bytes((int(min(255,R)),int(min(255,G)),int(min(255,B)),255))
def chunk(k,v):return struct.pack("!I",len(v))+k+v+struct.pack("!I",zlib.crc32(k+v)&0xffffffff)
tmp=p.with_suffix(".tmp")
tmp.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b'IHDR',struct.pack("!2I5B",W,H,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(pixels,9))+chunk(b'IEND',b''))
tmp.replace(p);print("Coherent galaxy material packed:",p,p.stat().st_size)
