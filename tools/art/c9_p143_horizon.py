"""Create an original grayscale 512px landmark material atlas, stdlib only."""
import math,random,struct,zlib
from pathlib import Path
root=Path(__file__).resolve().parents[2]
size=512
rng=random.Random(143)
data=bytearray()
for y in range(size):
    data.append(0)
    for x in range(size):
        t=(x//256)+(y//256)*2
        u=(x%256)/256.;v=(y%256)/256.
        grain=rng.random()
        if t==0:
            bend=3.2*math.sin(v*math.tau*1.25)+.9*math.sin(v*math.tau*4.0)
            a=math.sin(u*math.tau*17+bend+.62*math.sin(v*math.tau*6))
            b=math.sin(u*math.tau*43+bend*2.2)
            crack=(1-abs(a))**15
            val=217+19*a+9*b+6*math.sin(v*math.tau*14+u*27)-35*crack+12*(grain-.5)
        elif t==1:
            a=math.sin(u*math.tau*14+1.2*math.sin(v*math.tau*5))*math.sin(v*math.tau*16+1.4*math.cos(u*math.tau*6))
            b=math.sin((u+v)*math.tau*29)*math.cos((u-v)*math.tau*23)
            val=223+23*a+13*b+18*(grain-.5)
        elif t==2:
            a=math.sin(v*math.tau*8+1.1*math.sin(u*math.tau*4))
            val=218+16*a+6*math.sin(u*math.tau*11)+20*(grain-.5)
        else:
            val=236+14*math.sin(u*math.tau*3+v*math.tau*2)+5*(grain-.5)
        c=max(130,min(255,round(val)))
        data.extend((c,c,c,255))
def chunk(tag,buf):
    return struct.pack(">I",len(buf))+tag+buf+struct.pack(">I",zlib.crc32(tag+buf)&0xffffffff)
path=root/'src/c9/resources/assets/everterra_next/textures/entity/yggdrasil_horizon.png'
path.parent.mkdir(parents=True,exist_ok=True)
path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',size,size,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(bytes(data),9))+chunk(b'IEND',b''))
print(path, path.stat().st_size)

# Real near-field bark: high-resolution organic grain, knot distortions and veins.
# These are independent from the horizon atlas and preserve vanilla block geometry.
def bark(name, base, upper, vein, seed):
    n=128;rng=random.Random(seed);pixels=bytearray()
    knots=[(rng.random(),rng.random(),rng.uniform(.025,.055)) for _ in range(5)]
    for y in range(n):
        v=y/n;pixels.append(0)
        for x in range(n):
            u=x/n
            shift=0.018*math.sin(v*math.tau*2)+.008*math.sin(v*math.tau*7+seed)
            ring=0.
            for kx,ky,rad in knots:
                dx=min(abs(u-kx),1-abs(u-kx));dy=min(abs(v-ky),1-abs(v-ky))*0.65
                d=math.hypot(dx,dy)
                if d<rad*3:
                    w=1-d/(rad*3)
                    shift+=.015*w*math.sin(d*math.tau/rad)
                    ring+=.125*w*math.cos(d*math.tau/rad)
            t=u+shift
            g=.49+.25*math.sin(t*math.tau*11)+.15*math.sin(t*math.tau*27)+.065*math.cos(t*math.tau*51+v*6)+ring+(rng.random()-.5)*.045
            g=max(0,min(1,g))
            deep=(1-abs(math.sin(t*math.tau*11)))**19
            sap=abs(math.sin(t*math.tau*6+.17*math.sin(v*math.tau*3)))<.027
            c=[(a+(b-a)*g)*(1-.16*deep) for a,b in zip(base,upper)]
            if sap:c=[.45*a+.55*b for a,b in zip(c,vein)]
            pixels.extend(tuple(max(0,min(255,round(i))) for i in c)+(255,))
    out=root/f'src/c9/resources/assets/everterra_next/textures/block/{name}.png'
    out.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',n,n,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(bytes(pixels),9))+chunk(b'IEND',b''))
    print(out.name,n)
bark('world_tree_bark',(51,38,29),(135,101,64),(204,162,85),143)
bark('nether_root_bark',(39,22,30),(119,61,49),(241,112,54),144)
bark('crown_bark',(22,42,46),(80,119,104),(91,213,173),145)
bark('living_sapwood',(48,44,28),(168,126,61),(244,207,104),146)
