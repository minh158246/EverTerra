"""Original procedural equirectangular planetary color maps for Chaos art, no external material."""
import math,random,struct,zlib
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'src/main/resources/assets/everterra_next/textures/effect'
OUT.mkdir(parents=True,exist_ok=True)
W,H=512,256
TAU=math.tau
R=random.Random(184322)
def png(path,pixels):
    def chunk(kind,data):return struct.pack('>I',len(data))+kind+data+struct.pack('>I',zlib.crc32(kind+data)&0xffffffff)
    raw=b''.join(b'\0'+bytes(pixels[y*W*4:(y+1)*W*4]) for y in range(H))
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',W,H,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,8))+chunk(b'IEND',b''))
def clamp(t):return max(0,min(1,t))
def mix(a,b,t):return tuple(int(a[i]+(b[i]-a[i])*clamp(t)) for i in range(3))
def ramp(n,stops):
    n=clamp(n)
    for i in range(len(stops)-1):
        a,c=stops[i];b,d=stops[i+1]
        if a<=n<=b:return mix(c,d,(n-a)/(b-a))
    return stops[-1][1]
# Smooth seeded 3D value noise avoids artificial plaid stripes from product-sine patterns.
GRID=tuple(R.uniform(-1,1) for _ in range(32**3))
def grid(x,y,z):return GRID[((x&31)*32+(y&31))*32+(z&31)]
def smooth(t):return t*t*(3-2*t)
def lerp(a,b,t):return a+(b-a)*t
def noise(x,y,z,fr):
    x=x*fr+fr*.19;y=y*fr+fr*.31;z=z*fr-fr*.43
    ix=math.floor(x);iy=math.floor(y);iz=math.floor(z)
    tx=smooth(x-ix);ty=smooth(y-iy);tz=smooth(z-iz)
    a=lerp(grid(ix,iy,iz),grid(ix+1,iy,iz),tx)
    b=lerp(grid(ix,iy+1,iz),grid(ix+1,iy+1,iz),tx)
    c=lerp(grid(ix,iy,iz+1),grid(ix+1,iy,iz+1),tx)
    d=lerp(grid(ix,iy+1,iz+1),grid(ix+1,iy+1,iz+1),tx)
    return lerp(lerp(a,b,ty),lerp(c,d,ty),tz)
def fbm(x,y,z):
    return .51*noise(x,y,z,4.7)+.26*noise(x,y,z,10.6)+.13*noise(x,y,z,24)+.065*noise(x,y,z,53)+.035*noise(x,y,z,113)
craters=[]
for i in range(35):
    z=R.uniform(-.94,.94);a=R.uniform(0,TAU);k=math.sqrt(1-z*z)
    craters.append((k*math.cos(a),z,k*math.sin(a),R.uniform(.045,.17)))
for k,name in enumerate(('planet_rocky','planet_giant','planet_ice')):
    pix=bytearray()
    for j in range(H):
        lat=math.pi*(.5-j/(H-1));y=math.sin(lat);rho=math.cos(lat)
        for i in range(W):
            lon=TAU*i/(W-1);x=rho*math.cos(lon);z=rho*math.sin(lon)
            fine=fbm(x,y,z)
            if k==0:
                terrain=.49+fine*.84+noise(x,y,z,3.2)*.22
                c=ramp(terrain,[(0,(34,24,28)),(.24,(73,38,38)),(.48,(137,70,45)),(.68,(196,123,72)),(.84,(229,167,108)),(1,(245,201,145))])
                # Finite pressure basins, shadowed interiors and sunlit rims.
                craterShade=0.0
                for cx,cy,cz,rad in craters:
                    dot=x*cx+y*cy+z*cz
                    if dot<1-rad*rad*.85:continue
                    d=math.sqrt(max(0,2-2*dot))/rad
                    if d<.83:craterShade-=.21*(1-d*.45)
                    elif d<1.04:craterShade+=.15*math.sin((d-.83)/.21*math.pi)
                c=mix(c,(25,18,26),max(0,-craterShade))
                c=mix(c,(243,189,130),max(0,craterShade))
            elif k==1:
                # Latitudinal gas bands, turbulent boundaries and a distinctive original vortex.
                flow=y*18.0+2.0*math.sin(lon*3+y*11)*rho+.72*noise(x,y,z,11)
                band=.5+.5*math.sin(flow+.3*math.sin(flow*2))
                c=ramp(band,[(0,(83,48,57)),(.22,(142,82,64)),(.46,(196,130,91)),(.64,(237,186,127)),(.82,(248,217,166)),(1,(255,235,191))])
                c=mix(c,(105,68,79),clamp(.5+fine)*.11)
                # Distinct oval storm wrapped in longitude near the equator.
                dx=math.atan2(math.sin(lon-2.2),math.cos(lon-2.2))/.35;dy=(y+.26)/.13
                dist=math.sqrt(dx*dx+dy*dy)
                if dist<1:
                    spiral=.5+.5*math.sin(dist*19+math.atan2(dy,dx)*3)
                    storm=mix((125,51,56),(246,151,89),spiral)
                    c=mix(c,storm,(1-dist)*.88)
            else:
                terrain=.46+fine*.95+noise(x,y,z,3.1)*.30
                c=ramp(terrain,[(0,(8,29,68)),(.27,(16,58,111)),(.49,(27,112,157)),(.67,(85,182,205)),(.83,(183,223,235)),(1,(235,248,252))])
                cap=clamp((abs(y)-.68)*3.3+fine*.65)
                c=mix(c,(222,241,248),cap*.78)
                # Narrow branching ice fault pattern, subdued on blue oceans.
                vein=abs(math.sin(x*25+y*16+z*19+fine*9)*math.sin(y*17-z*14+x*9+fine*6))
                if terrain>.52 and vein<.07:c=mix(c,(189,232,242),.33*(1-vein/.07))
            pix.extend((*c,255))
    png(OUT/(name+'.png'),pix)
    print(name, W,H, (OUT/(name+'.png')).stat().st_size)
