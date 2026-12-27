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
out=base/'chaos_origin_vfx.png';out.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',header)+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''));print(out,out.stat().st_size)
