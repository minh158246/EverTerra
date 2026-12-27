"""Original 256px native material atlas; grayscale tiles tinted by AionMaterialPass.
Metal etch lines, brushed alloy, faceted energy and frosted ceramic textures.
No external image assets."""
from pathlib import Path
import math,struct,zlib
p=Path("src/main/resources/assets/everterra_next/textures/item/aion_native_materials.png")
w=h=256;raw=bytearray()
for y in range(h):
    raw.append(0)
    for x in range(w):
        tile=(y//64)*4+x//64;u=x%64;v=y%64
        f=.86+.07*math.sin(u*.23+v*.11)**2+.07*math.sin(v*.62)**2
        edge=min(u,v,63-u,63-v)
        if edge<3:f*=.71
        if edge in (4,5):f*=.89
        if tile==0:
            f=.84+.09*math.sin(v*.63)**2
            if (u+v//2)%17 in (0,1):f*=.77
            if (u-v)%29 in (0,1):f*=.78
        elif tile==1:
            f=.90+.09*math.sin(u*.16+v*.12)**2
            if (u+v)%23==0 or (u-v)%29==0:f*=.86
            if edge<3:f*=.79
        elif tile==2:
            f=.80+.17*math.sin(v*.38)**2+.035*math.sin(u*.91+v*.14)
            if edge in (4,5) or (u+v//2)%31 in (0,1):f*=.74
        elif tile==3:
            f=.84+.13*math.sin(u*.31+v*.08)**2
            if (u+v)%16 in (0,1) or (u-v)%16 in (0,1):f*=.78
            if edge in (4,5):f*=1.12
        elif tile>=4 and tile<=7:
            q=math.sin((u+v)*.18+math.sin(v*.13+tile)*2)+math.cos((u-v)*.24+math.sin(u*.09)*2)
            f=.77+.13*(q*.5+.5)+.07*math.sin(u*.81-v*.32+tile)**2
            if (u+v+tile*3)%23 in (0,1) or (u-v*2)%29 in (0,1):f=1.01
            if ((u*73856093)^(v*19349663)^tile)%137==0:f=1.04
            if edge<2:f*=.88
        value=min(255,max(0,int(255*f)))
        raw.extend((value,value,value,255))
def chunk(k,v):return struct.pack("!I",len(v))+k+v+struct.pack("!I",zlib.crc32(k+v)&0xffffffff)
p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack("!2I5B",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
print(p,p.stat().st_size)
