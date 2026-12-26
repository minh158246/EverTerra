import math, random, struct, zlib
from pathlib import Path
N=512;T=256
data=bytearray(N*N*4)
def mix(a,b,t):return a+(b-a)*t
def sat(x):return max(0,min(1,x))
def put(i,x,y,rgba):
    p=((i//2*T+y)*N+(i%2*T+x))*4
    data[p:p+4]=bytes(int(max(0,min(255,n))) for n in rgba)
r=random.Random(771080)
stars=[(r.randrange(5,250),r.randrange(5,250),r.random()) for _ in range(310)]
for y in range(T):
 for x in range(T):
    u=(x+.5)/T*2-1;v=(y+.5)/T*2-1
    rad=math.hypot(u,v);theta=math.atan2(v,u)
    cloud=(.5+.5*math.sin(u*11+math.sin(v*8.3)*2.7+v*4))*(.5+.5*math.cos(v*9.7-u*5+math.sin(u*7)*2))
    cloud2=(.5+.5*math.sin(v*15+u*6+1.7*math.cos(u*4)))**2*.65+(.5+.5*math.sin(u*3-v*8))*.35
    dust=(.5+.5*math.sin(u*48)*math.cos(v*41))*.13
    f=sat(.15+cloud*.64+cloud2*.35+dust)
    hue=.5+.5*math.sin(v*6-u*4)
    rgb=(mix(13,122,f),mix(18,120+60*hue,f),mix(50,235,f))
    opacity=sat((1-abs(v))*.8+.25)*(.80+.2*f)
    put(0,x,y,(*rgb,255*opacity))
    # Hot accretion disk: dark central opening, spiralling turbulence, multiple radial tracks.
    r0=rad
    ring=sat((r0-.24)*13)*sat((.98-r0)*6)
    streak=.5+.5*math.sin(theta*4-r0*41+cloud*3.0)
    filament=(.5+.5*math.sin(r0*65+theta*2+math.sin(theta*6)))**3
    light=sat(.24+streak*.47+filament*.28)*ring
    heat=sat(1-(r0-.30)*1.7)
    rgb=(mix(49,255,light*heat),mix(30,197+45*hue,light),mix(98,255,light))
    put(1,x,y,(*rgb,255*ring*(.45+.55*light)))
    # Time machinery etched circular glyph (transparent field, many concentric teeth).
    rings=sum(math.exp(-((r0-q)/.012)**2) for q in [.23,.38,.57,.68,.81,.93])
    spoke=abs(math.sin(theta*12));teeth=abs(math.sin(theta*48))
    radial=1 if (.70<r0<.90 and spoke<.11) or (.82<r0<.98 and teeth<.12) else 0
    inner=1 if .26<r0<.57 and abs(math.sin(theta*6+rad*2.7))<.085 else 0
    diamond=math.exp(-((abs(u)+abs(v)-.65)/.018)**2)
    rune=sat(rings*.85+radial*.84+inner*.74+diamond*.65)
    gold=(255,183+37*hue,75+37*hue)
    put(2,x,y,(*gold,255*rune*sat((1-r0)*28)))
    # Plasma stellar photosphere texture with turbulent filament and hot broad flare.
    radialGlow=sat(1-rad)**.43
    turbulent=sat(.33+cloud*.55+cloud2*.24)
    heat=sat(radialGlow+turbulent*.35)
    rgb=(mix(69,255,heat),mix(88,242,heat),mix(164,255,heat))
    put(3,x,y,(*rgb,255*sat((1-rad)*4)*(.72+.28*turbulent)))
for x,y,b in stars:
 p=(y*N+x)*4
 data[p:p+4]=bytes([int(125+130*b),int(155+100*b),255,255])
 if b>.965:
    for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
       q=((y+dy)*N+x+dx)*4;data[q:q+4]=bytes([115,155,235,190])
def chunk(tag,p):return struct.pack('!I',len(p))+tag+p+struct.pack('!I',zlib.crc32(tag+p)&0xffffffff)
raw=b''.join(b'\0'+data[y*N*4:(y+1)*N*4] for y in range(N))
p=Path('src/main/resources/assets/everterra_next/textures/effect/olympus_boss_spectral_atlas.png');p.parent.mkdir(exist_ok=True,parents=True)
p.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!2I5B',N,N,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))
print(p,p.stat().st_size)

