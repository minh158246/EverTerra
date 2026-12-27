"""Original 1024x1024 Aion high-resolution material atlas. Nine independent
256px grayscale tiles with quiet high-frequency ornamental engraving and bright
energy cores. Standard-library generation, no external material or artwork."""
from pathlib import Path
import math,struct,zlib
p=Path('src/main/resources/assets/everterra_next/textures/item/aion_native_materials.png')
S=256; W=H=S*4; raw=bytearray()
def tile_value(tile,x,y):
    u=(x+.5)/S; v=(y+.5)/S; edge=min(x,y,S-1-x,S-1-y)
    # Fine brushed metal, deterministic subpixel grain. Avoid conspicuous
    # diagonals on adjacent quads: the structural etch follows the tile axis.
    grain=((x*374761393+y*668265263+tile*1442695041)&0xffff)/65535-.5
    brush=.018*math.sin(y*1.93)+.010*math.sin(y*4.35)+.016*grain
    axis=abs(u-.5); band=abs(v-.5)
    if tile<4:
        base=(.82,.95,.91,.94)[tile]; f=base+brush
        # Anisotropic brushed reflection band, softened at its shoulders.
        sheen=.09*math.exp(-((u-.29-.10*v)/.08)**2)+.04*math.exp(-((u-.38-.10*v)/.025)**2)
        f+=sheen-.035*math.exp(-((u-.84)/.16)**2)
        # Doubling hairline and fine inlay on extruded edges, not black bevels.
        if 8<=edge<10:f-=.12
        if 14<=edge<16:f-=.06
        if tile in (0,2,3):
            if abs(axis-.29)<.005 or abs(axis-.33)<.005:f-=.115
            if (y//24)%2==0 and abs(axis-.31)<.009:f-=.085
            # Triad studs and geometric engraved motif beside longitudinal rail.
            for cy in (.19,.50,.81):
                diamond=abs(u-.5)*1.8+abs(v-cy)
                if abs(diamond-.073)<.004:f-=.17
                if abs(v-cy)<.004 and axis<.016:f+=.10
        if tile==1:
            f-=.035*math.exp(-((v-.73)/.08)**2)
            if abs(axis-.40)<.004:f-=.10
        return f
    if tile<=8:
        # A brilliant electric rail and energy fibers; smooth, almost white
        # cores remain genuinely luminous instead of a noisy dark material.
        wave=.022*math.sin(2*math.pi*(u*4+math.sin(v*9)*.22+tile*.1))
        pulse=.04*math.sin(v*math.pi*6+u*1.8)**2
        center=math.exp(-((u-.5-.065*math.sin(v*8+tile))/.16)**2)
        f=.83+wave+pulse+.15*center+.012*grain
        if tile==7:f=.985+.011*grain
        return f
    return .99
for y in range(H):
    raw.append(0)
    for x in range(W):
        tile=(y//S)*4+x//S
        value=max(0,min(255,round(255*tile_value(tile,x%S,y%S))));raw.extend((value,value,value,255))
def chunk(k,v):return struct.pack('!I',len(v))+k+v+struct.pack('!I',zlib.crc32(k+v)&0xffffffff)
p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!2I5B',W,H,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''));print(p,p.stat().st_size)
