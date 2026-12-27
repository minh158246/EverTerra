from pathlib import Path
import struct,zlib,math
base=Path('src/main/resources/assets/everterra_next/textures/effect');src=(base/'olympus_ascendant_atlas.png').read_bytes();pos=8;data=[]
while pos<len(src):
 n=struct.unpack_from('!I',src,pos)[0];tag=src[pos+4:pos+8];v=src[pos+8:pos+8+n];pos+=n+12
 if tag==b'IHDR':header=v
 if tag==b'IDAT':data.append(v)
w,h,depth,color,*_=struct.unpack('!2I5B',header);assert depth==8 and color==6;raw=bytearray(zlib.decompress(b''.join(data)));stride=w*4+1
# Original neutral high-range material values; individual casts supply category hues.
for y in range(h):
 basei=y*stride;assert raw[basei]==0
 for i in range(basei+1,basei+stride,4):
  r,g,b,a=raw[i:i+4];x=(i-basei-1)//4;tile=(y//512)*4+x//512;f=(max(r,g,b)*3+(54*r+183*g+19*b)/256)/(4*255)
  k=int(255*f**(.65 if tile in (11,12,13) else .86));k=min(255,max(0,k))
  if tile in (11,13):a=min(255,int(a*1.18))
  raw[i:i+4]=bytes((k,k,k,a))
def chunk(k,v):return struct.pack('!I',len(v))+k+v+struct.pack('!I',zlib.crc32(k+v)&0xffffffff)
# Re-author the 4096 atlas from the 2048 material base with fine independently
# generated sub-pixel crystalline/nebular detail. Preserve alpha and UV layout.
W,H=w*2,h*2;scan=bytearray();S=W*4+1
for yy in range(H):
 row=bytearray(S);sy=yy//2;stride0=sy*stride+1
 for xx in range(W):
  i=stride0+(xx//2)*4;k=raw[i];a=raw[i+3];tile=(yy//1024)*4+xx//1024
  x=xx%1024;y=yy%1024
  if a:
   # Multi-octave deterministic cellular grain, delicate fractures and fine ridges;
   # retain original macro alpha so zone edges and geometry remain legible.
   hsh=(x*3+y*5+((x//23)^(y//19))*7+tile*11)&31
   fine=((hsh&7)-3)
   if tile in (8,10,13,14):
    ridge=abs((x*5+y*3+((x//31)^(y//23))*19)%137-68)
    k=max(0,min(255,k+fine+(14 if ridge<2 else -5 if ridge<7 else 0)))
   else:k=max(0,min(255,k+fine))
  k=round(k/4)*4;k=min(255,k);off=xx*4+1;row[off]=k;row[off+1]=k;row[off+2]=k;row[off+3]=a
 scan.extend(row)
out=base/'chaos_origin_vfx.png';head=struct.pack('!2I5B',W,H,8,6,0,0,0)
out.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',head)+chunk(b'IDAT',zlib.compress(scan,9))+chunk(b'IEND',b''));print(out,W,H,out.stat().st_size)