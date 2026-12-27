from pathlib import Path
import struct,zlib,math
base=Path('src/main/resources/assets/everterra_next/textures/effect')
src=(base/'olympus_ascendant_atlas.png').read_bytes(); pos=8; idat=[]
while pos<len(src):
 n=struct.unpack_from('!I',src,pos)[0];tag=src[pos+4:pos+8];p=src[pos+8:pos+8+n];pos+=n+12
 if tag==b'IHDR': header=p
 if tag==b'IDAT': idat.append(p)
w,h,depth,color,*_=struct.unpack('!2I5B',header);assert depth==8 and color==6
raw=bytearray(zlib.decompress(b''.join(idat))); stride=w*4+1
assert len(raw)==stride*h
# Neutral high-energy silver/glass materials. Do not inherit antique bronze/sand
# colour or muddy grain from the original atlas. Preserve cosmic texture detail.
for row in range(h):
 start=row*stride;assert raw[start]==0
 for i in range(start+1,start+stride,4):
  x=(i-start-1)//4;tile=(row//512)*4+x//512
  r,g,b,a=raw[i:i+4];hi=max(r,g,b);lum=(54*r+183*g+19*b)//256
  f=(hi*3+lum)/(4*255)
  if tile==12:
   # Clean polished metal: tightly controlled satin bands, not granular ochre.
   u=(x%512+.5)/512;v=(row%512+.5)/512
   shine=(.5+.5*math.sin(2*math.pi*(u*2.5+v*.9)))**4
   k=round(188+57*shine+10*f);a=max(a,225)
  elif tile in (11,13):
   k=round(105+150*f**.42);a=min(255,round(a*1.25))
  elif tile in (0,2,9):
   k=round(75+180*f**.60)
  else:k=round(255*f**.80)
  k=min(255,max(0,k));raw[i:i+4]=bytes((k,k,k,a))
def chunk(tag,p):return struct.pack('!I',len(p))+tag+p+struct.pack('!I',zlib.crc32(tag+p)&0xffffffff)
out=base/'chronos_time_atlas.png';out.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',header)+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''));print(out,out.stat().st_size)
