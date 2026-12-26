import math, random, struct, zlib
from pathlib import Path
r=random.Random(7201080)
# 4x4 pixel atlases. Each tile has a 2px safe border to prevent mip bleed.
W=256;T=64
materials=[
((61,46,34),(118,100,76),(194,164,105),'metal'), # raw bronze
((116,80,36),(214,157,60),(255,220,116),'gold'),
((18,21,29),(53,51,57),(117,115,119),'metal'),
((78,87,101),(151,155,166),(222,228,226),'blade'),
((122,81,64),(183,129,93),(229,173,122),'skin'),
((91,92,113),(163,166,184),(231,228,213),'hair'),
((38,17,29),(81,29,35),(132,52,43),'cloth'),
((36,26,25),(66,48,42),(112,74,45),'cloth'),
((8,10,25),(25,30,63),(81,93,159),'stars'),
((10,16,40),(48,38,105),(122,130,211),'nebula'),
((35,27,81),(91,79,163),(184,170,236),'metal'),
((3,3,8),(8,7,18),(16,14,31),'void'),
((221,81,23),(250,181,61),(255,240,151),'glow'),
((132,52,237),(211,142,255),(241,230,255),'glow'),
((172,179,210),(222,234,255),(255,248,216),'glow'),
((14,19,35),(34,43,70),(67,77,112),'cloth')]
atlas=bytearray(W*W*3)
def lerp(c,d,t):return tuple(round(c[k]+(d[k]-c[k])*t) for k in range(3))
for idx,(dark,base,light,kind) in enumerate(materials):
    rng=random.Random(314159+idx*917); tile=[]
    noise=[[rng.uniform(-1,1) for _ in range(32)] for y in range(32)]
    for y in range(64):
        for x in range(64):
            u=max(2,min(61,x));v=max(2,min(61,y))
            q=noise[v//2][u//2]
            diagonal=math.sin((u+v)*.15+idx)*.17
            n=.18*q+diagonal
            if kind in ('metal','gold','blade'):
                n+=.055*math.sin(u*1.2)+.05*math.sin(v*.5);n+=.22*(v<6 or v>58);n+=.35*math.exp(-((v-12-.35*u)/6.5)**2);n-=.16*math.exp(-((v-41-.12*u)/8)**2)
            elif kind=='skin':n*=.42
            elif kind=='hair':n+=.15*math.sin((u+v*.3)*1.15)
            elif kind=='cloth':n+=.1*math.sin(u*1.7)
            elif kind in ('stars','nebula'):
                n=.10*q+.30*math.exp(-((u-31+13*math.sin(v*.07))/17)**2)+.2*math.sin(v*.1)+.05*math.sin(u*.8+v*.5)
            elif kind=='void':n*=.2
            elif kind=='glow':n=.35+.16*math.sin(v*.27+u*.17)
            color=lerp(base,light,min(.85,n)) if n>0 else lerp(base,dark,min(.85,-n))
            if kind in ('stars','nebula'):
                plume=(.5+.5*math.sin(u*.20+math.sin(v*.17)*1.9+v*.045))*(.5+.5*math.sin(v*.15-u*.064))
                cloud=(.5+.5*math.sin(u*.09-v*.16+idx))*.48+plume*.52
                glow=cloud**2 * (.71 if kind=='nebula' else .38)
                tint=(72,147,222) if math.sin(u*.11+v*.04)>-.22 else (165,82,204)
                color=lerp(color,tint,glow)
            tile.append(color)
    if kind in ('stars','nebula'):
        for s in range(38):
            x,y=rng.randrange(3,60),rng.randrange(3,60)
            b=rng.random();col=lerp(light,(224,228,255),b*.8)
            tile[y*64+x]=col
            if b>.92:
                for dx,dy in ((0,1),(1,0),(-1,0),(0,-1)):
                    tile[(y+dy)*64+x+dx]=lerp(base,col,.35)
    if kind in ('gold','metal','blade'):
        for _ in range(9):
            x,y=rng.randrange(4,57),rng.randrange(4,54)
            for s in range(rng.randrange(1,5)): tile[(y+s)*64+x]=lerp(base,dark,.3)
    ox=idx%4*64;oy=idx//4*64
    for y in range(64):
        for x in range(64):
            p=((oy+y)*W+ox+x)*3
            atlas[p:p+3]=bytes(tile[y*64+x])
def chunk(tag,data):return struct.pack('!I',len(data))+tag+data+struct.pack('!I',zlib.crc32(tag+data)&0xffffffff)
raw=b''.join(b'\0'+atlas[y*W*3:(y+1)*W*3] for y in range(W))
p=Path('src/main/resources/assets/everterra_next/textures/entity/olympus_boss_atlas.png');p.parent.mkdir(parents=True,exist_ok=True)
p.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!2I5B',W,W,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))
print(p,p.stat().st_size)

