"""Original 1024 lunar alloy and filament atlas; continuous UV, not upscaled art."""
import math,zlib,struct, pathlib
N=1024
data=bytearray()
for y in range(N):
    data.append(0)
    for x in range(N):
        u=(x%512+.5)/512; v=(y%512+.5)/512
        tile=x//512+2*(y//512)
        edge=math.sin(math.pi*v)
        vein=.5+.5*math.sin(32*math.pi*u+8*math.sin(v*5*math.pi))
        detail=.5+.5*math.sin(311*u+73*v+4*math.sin(v*91))
        fac=.5+.5*math.cos(2*math.pi*v)
        if tile==0: # silver metal actual fine engravings and polished broad sheen
            line=math.exp(-((v-.19-.045*math.sin(u*15))/.013)**2)
            grad=.36+.57*math.exp(-((v-.66)/.23)**2)+.08*vein+.045*detail
            pix=(grad*.82+line*.11,grad*.91+line*.08,grad+line*.04)
        elif tile==1: # plasma flowing filaments
            flow=.43+.23*math.sin(2*math.pi*(u*5+v*2))+.19*vein+.15*detail
            pix=(.27+flow*.67,.32+flow*.65,.58+flow*.42)
        elif tile==2: # iridescent lunar enamel
            a=2*math.pi*(u*2+v*.9)
            pix=(.57+.22*math.sin(a)+.10*vein,.66+.22*math.sin(a+2)+.09*detail,.83+.15*math.sin(a+4))
        else: # crystalline silver fractures
            facets=.5+.5*math.cos(57*u+27*v)*math.sin(48*v-17*u)
            pix=(.47+.42*facets,.57+.38*facets,.75+.24*facets)
        data.extend(bytes([round(255*max(0,min(1,p))) for p in pix]+[255]))
def chunk(k,b): return struct.pack('>I',len(b))+k+b+struct.pack('>I',zlib.crc32(k+b)&0xffffffff)
out=pathlib.Path(__file__).resolve().parents[1]/'src/main/resources/assets/everterra_next/textures/effect/artemis_crescent99_material.png'
out.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',N,N,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(data,9))+chunk(b'IEND',b''))
print(out,out.stat().st_size)
