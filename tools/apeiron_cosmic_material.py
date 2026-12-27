"""Original procedural 1024px primordial material atlas. 4x4 tiles.
Star fields, layered nebulae, plasma matter and a dark event horizon.
No external imagery is sampled.
"""
import math,random,struct,zlib
from pathlib import Path
W=1024; T=256; rng=random.Random(152731)
root=Path(__file__).resolve().parent.parent
out=root/'src/main/resources/assets/everterra_next/textures/effect/apeiron_cosmic_material.png'
base=[(12,8,24),(22,24,76),(15,52,62),(15,15,24),(145,95,25),(20,112,99),(26,89,156),(92,25,110),(26,50,128),(50,96,161),(220,227,237),(58,19,88),(45,10,22),(119,30,39),(62,26,117),(4,3,8)]
glow=[(35,95,160),(86,54,201),(43,204,187),(76,87,116),(255,222,142),(132,254,219),(189,248,255),(232,129,242),(118,177,252),(174,224,255),(255,255,255),(194,102,245),(235,57,80),(255,119,75),(206,116,250),(6,5,10)]
# Each tile has original star locations and size distribution.
stars={}
for tile in range(16):
 positions={}
 if tile!=15:
  for k in range(120 if tile<10 or tile>10 else 40):
   sx=rng.randrange(T);sy=rng.randrange(T);size=1 if rng.random()<.87 else 2
   for dy in range(-size,size+1):
    for dx in range(-size,size+1):
     if 0<=sx+dx<T and 0<=sy+dy<T:
      weight=max(0,1-math.sqrt(dx*dx+dy*dy)/(size+.2))
      if weight>positions.get((sx+dx,sy+dy),0):positions[(sx+dx,sy+dy)]=weight
 stars[tile]=positions
rows=[]
for y in range(W):
 row=bytearray()
 for x in range(W):
  tile=x//T+4*(y//T);u=(x%T)/T;v=(y%T)/T
  if tile==15:
   shade=.12+.06*math.sin(u*math.tau)*math.cos(v*math.tau)
   color=[int(base[tile][i]+shade*glow[tile][i]) for i in range(3)]
  else:
   # Layered tangled cloud fields. Their spectrum and density differ per tile.
   theta=math.atan2(v-.5,u-.5);rad=math.hypot(u-.5,v-.5)
   a=math.sin((u*4.2+v*2.7)*math.tau+tile*1.31+2.1*math.sin(v*9.1))
   b=math.sin((u*9.9-v*6.2)*math.tau+.7*math.cos(u*15+v*7))
   c=math.sin((theta*2.5-rad*18)+tile*.8+1.7*math.sin(v*13))
   density=max(0,min(1,.28+.21*a+.13*b+.18*c+.21*math.sin((u-v)*24)))
   filament=max(0,1-abs(b+c)*2.5)*.23
   if tile==10:
    density=.46+.35*density; filament*=.5
   if tile<4 or tile in (11,12,14):
    density*=.65
   n=rng.uniform(-7,7);s=stars[tile].get((x%T,y%T),0)
   color=[int(max(0,min(255,base[tile][i]*(.68+n*.017)+glow[tile][i]*(density*.80+filament)+s*(230 if i==2 else 205)))) for i in range(3)]
  row.extend(color+[255])
 rows.append(b'\x00'+row)
def chunk(t,b):return struct.pack('!I',len(b))+t+b+struct.pack('!I',zlib.crc32(t+b)&0xffffffff)
out.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!2I5B',W,W,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(rows),7))+chunk(b'IEND',b''))
print('Apeiron original cosmic material',W,'x',W,out.stat().st_size,'bytes')
