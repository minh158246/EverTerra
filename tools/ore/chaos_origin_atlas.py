from pathlib import Path
import math,zlib,struct,random
# Original 2048px material atlas, independent crisp palettes; no references embedded.
N=2048;T=512;raw=bytearray();palette=[(227,235,239),(245,207,105),(27,25,41),(160,190,221),(91,100,115),(113,237,186),(111,21,44),(27,75,154),(31,37,77),(92,44,144),(100,70,181),(9,7,24),(237,55,70),(52,223,250),(247,249,255),(23,38,89)]
for y in range(N):
 raw.append(0)
 for x in range(N):
  tile=(y//T)*4+x//T;u=x%T;v=y%T;c=palette[tile];f=.80+.13*math.sin(u*.029+v*.015)**2+.05*math.sin(u*.105-v*.075)+.021*math.sin(u*.57+v*.37)
  if tile in (8,9,10,11,15):
   h=(math.sin(u*.065+math.sin(v*.024)*3)+math.cos(v*.041+math.sin(u*.020)*3))/2;f=.30+.68*(h*.5+.5)+.10*math.sin(u*.25+v*.19)*math.cos(v*.33-u*.18)
   seed=(u*73856093^v*19349663^tile*83492791)&0xffff
   if seed%347==0:c=(180+seed%75,200+seed%55,255);f=1
  else:
   # Clean parallel etching and polished bevels rather than granular noise.
   if min(u,v,T-1-u,T-1-v)<7:f*=1.13
   if (u+v//2)%93 in (0,1,2):f*=.72
   if (u*3+v*2)%83==0:f*=1.15
   if (u//16+v//16)%7==0:f*=.96
  raw.extend((min(255,int(c[0]*f)),min(255,int(c[1]*f)),min(255,int(c[2]*f)),255))
def chunk(k,v):return struct.pack('!I',len(v))+k+v+struct.pack('!I',zlib.crc32(k+v)&0xffffffff)
p=Path('src/client/resources/assets/everterra_next/textures/entity/chaos_origin_atlas.png');p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!2I5B',N,N,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''));print(p,p.stat().st_size)
