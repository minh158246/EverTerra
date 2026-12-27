from pathlib import Path
import struct,zlib
base=Path('src/main/resources/assets/everterra_next/textures/effect')
src=(base/'olympus_ascendant_atlas.png').read_bytes(); pos=8; idat=[]
while pos<len(src):
 n=struct.unpack_from('!I',src,pos)[0];tag=src[pos+4:pos+8];p=src[pos+8:pos+8+n];pos+=n+12
 if tag==b'IHDR': header=p
 if tag==b'IDAT': idat.append(p)
w,h,depth,color,*_=struct.unpack('!2I5B',header);assert depth==8 and color==6
raw=bytearray(zlib.decompress(b''.join(idat))); stride=w*4+1
assert len(raw)==stride*h
# The original seeded atlas is filter-zero RGBA. Preserve all alpha and relief; neutral
# metal/glass intensity lets individual skill palettes set hue without muddy multiplication.
for row in range(h):
 start=row*stride;assert raw[start]==0
 for i in range(start+1,start+stride,4):
  r,g,b=raw[i:i+3];hi=max(r,g,b);lum=(54*r+183*g+19*b)//256
  k=min(255,(hi*3+lum)//4);raw[i:i+3]=bytes((k,k,k))
def chunk(tag,p):return struct.pack('!I',len(p))+tag+p+struct.pack('!I',zlib.crc32(tag+p)&0xffffffff)
out=base/'chronos_time_atlas.png';out.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',header)+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''));print(out,out.stat().st_size)
