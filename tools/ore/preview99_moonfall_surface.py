"""Original seamless lunar albedo and higher-resolution silver spell atlas."""
from pathlib import Path
from array import array
import math, random, struct, zlib

root=Path(__file__).resolve().parents[2]
dest=root/'src/main/resources/assets/everterra_next/textures/effect'
rng=random.Random(99043)

def png(path,w,h,buf):
    def chunk(tag,b): return struct.pack('>I',len(b))+tag+b+struct.pack('>I',zlib.crc32(tag+b)&0xffffffff)
    raw=b''.join(b'\0'+buf[y*w*4:(y+1)*w*4] for y in range(h))
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,6))+chunk(b'IEND',b''))

w,h=2048,1024
relief=array('f',[0])*(w*h)
# Scatter physically shaped crater rims and radiating ejecta; wrap longitude.
for k in range(1450):
    cx=rng.randrange(w);cy=rng.randrange(14,h-14)
    r=rng.uniform(5,11) if k>100 else rng.uniform(10,54)
    rx=r/min(1,max(.6,math.sin(math.pi*cy/h))); ry=r
    strength=rng.uniform(.05,.14) if k>100 else rng.uniform(.09,.18)
    for y in range(max(0,int(cy-ry*1.7)),min(h,int(cy+ry*1.7)+1)):
        v=(y-cy)/ry
        for dx in range(-int(rx*1.7),int(rx*1.7)+1):
            u=dx/rx;d=math.hypot(u,v)
            if d>1.7: continue
            bowl=-strength*max(0,1-d*d)**1.5
            rim=strength*.85*math.exp(-((d-.94)/.12)**2)
            rays=strength*.14*max(0,math.cos(math.atan2(v,u)*9+k))**5*max(0,1-abs(d-1.13)/.58)
            relief[y*w+(cx+dx)%w]+=bowl+rim+rays

# Seamless multiscale undulating albedo representing mare basalt and weathered highlands.
out=bytearray(w*h*4)
for y in range(h):
    lat=(y/h-.5)*math.pi; ry=y/h
    for x in range(w):
        theta=x/w*math.tau; a=math.cos(theta)*math.cos(lat);b=math.sin(theta)*math.cos(lat);c=math.sin(lat)
        broad=.46*math.sin(9*a+4*b+5*c)+.28*math.cos(14*b-7*c+2*a)+.22*math.sin(17*c+9*a-7*b)
        maria=max(0,min(1,(-broad-.12)*1.95));maria=maria*maria*(3-2*maria)
        fine=.035*math.sin(71*a+109*b-48*c)+.025*math.cos(248*c-110*a+175*b)+.018*math.sin(369*a-191*b+211*c)
        i=y*w+x;shade=1.1*relief[i]+.5*(relief[i]-relief[y*w+(x-1)%w])
        # Pearl-silver highlands should remain visibly white at full-bright
        # even over the night sky; retain distinct grey-blue basalt maria.
        level=1.02-.26*maria+fine*.66+shade*.78+rng.uniform(-.017,.017)
        out[i*4:i*4+4]=bytes((*[max(0,min(255,int(level*v))) for v in (243,249,255)],255))
png(dest/'artemis99_moon_surface.png',w,h,out)

n=1024; tile=n//4; atlas=bytearray(n*n*4)
palette=[(32,37,56),(44,58,83),(50,98,118),(48,56,75),(94,112,140),(114,132,162),(107,88,150),(158,177,199),(164,153,204),(146,191,208),(247,250,255),(214,221,240),(144,121,183),(131,167,191),(128,115,169),(18,24,35)]
for j,base in enumerate(palette):
    for y in range(tile):
        for x in range(tile):
            u=x/(tile-1);v=y/(tile-1)
            engrave=math.cos(math.tau*(u*2+v))*.55+math.cos(math.tau*(u*9-v*4))*.25+math.cos(math.tau*(u*23+v*17))*.20
            metallic=.86+.09*engrave+.055*max(0,math.cos(math.tau*(u-v)*3))**10
            edge=.045*max(0,math.cos(math.tau*(u*.5+v*.5)))**20
            light=[max(0,min(255,int(c*metallic+255*edge+rng.uniform(-1.5,1.5)))) for c in base]
            i=((j//4*tile+y)*n+j%4*tile+x)*4;atlas[i:i+4]=bytes((*light,255))
png(dest/'artemis98_moonfall_material.png',n,n,atlas)
