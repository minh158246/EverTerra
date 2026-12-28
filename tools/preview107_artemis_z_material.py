"""P107 Z-only original lunar energy atlas. No reference imagery or recordings.
512 square, 4 soft procedural tiles: luminous core, volume mist, feathered ribbon,
and camera-facing radial dust/flash. White RGB preserves client vertex tint."""
import math, struct, zlib
from pathlib import Path
N=512
HALF=N//2
def clamp(x): return min(1,max(0,x))
def chunk(kind,data): return struct.pack('>I',len(data))+kind+data+struct.pack('>I',zlib.crc32(kind+data)&0xffffffff)
raw=bytearray()
for y in range(N):
    raw.append(0)
    for x in range(N):
        tile=x//HALF+2*(y//HALF)
        u=(x%HALF+.5)/HALF
        v=(y%HALF+.5)/HALF
        if tile==0:
            # Dense core with a very subtle longitudinal wave, not metallic texture.
            a=.95+.05*math.cos(2*math.pi*u)
            r,g,b=1,.99,1
        elif tile==1:
            wisps=.90+.10*math.sin(2*math.pi*(2*u+math.sin(2*math.pi*v)*.12))
            a=.65+.26*wisps
            r,g,b=.98,.99,1
        elif tile==2:
            edge=math.sin(math.pi*v)
            a=edge**1.65*(.92+.08*math.cos(2*math.pi*u))
            r,g,b=.99,1,1
        else:
            # Smooth Gaussian blended at the edge, no square silhouette.
            radius=math.hypot(2*u-1,2*v-1)
            a=clamp((math.exp(-4.4*radius*radius)-math.exp(-4.4))/(1-math.exp(-4.4)))**1.12
            r,g,b=1,1,1
        raw.extend(round(255*clamp(value)) for value in (r,g,b,a))
out=Path(__file__).resolve().parents[1]/'src/main/resources/assets/everterra_next/textures/effect/artemis107_crescent_energy.png'
out.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',N,N,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))
print(out,out.stat().st_size)
