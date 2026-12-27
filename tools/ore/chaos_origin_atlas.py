"""Original 2048px Chaos entity material atlas.
Sixteen 512x512 keyed tiles, fixed 4x4 layout. Procedural texture only.
0 ivory, 1 gilding, 2 annihilation obsidian, 3 luminous ivory-silver, 4 spectral skin,
5 cyan seam, 6 crimson cloth, 7 dark blue leather, 8 star field,
9 galaxy, 10 violet plasma, 11 void, 12 ember, 13 blue-violet spectral tissue,
14 luminous ivory, 15 navy spectral arm. No external image data."""
from pathlib import Path
import math,zlib,struct,random
N=2048;T=N//4;root=Path(__file__).resolve().parents[2]
palette=[
 ((188,197,205),(253,249,231)), ((100,57,14),(255,225,128)),
 ((8,8,15),(58,48,61)), ((140,148,154),(255,251,232)),
 ((62,77,130),(158,193,244)), ((9,76,110),(174,255,255)),
 ((31,6,16),(141,24,48)), ((12,17,34),(48,87,153)),
 ((4,7,21),(101,145,247)), ((10,6,26),(177,87,255)),
 ((19,9,49),(164,117,255)), ((1,1,5),(9,7,20)),
 ((58,2,9),(255,72,55)), ((18,12,68),(153,172,255)),
 ((160,191,203),(255,255,252)), ((8,17,44),(97,154,245))]
def field(tile,freq,seed):
 rng=random.Random(seed+tile*823)
 grid=[[rng.random() for _ in range(freq+1)] for _ in range(freq+1)]
 xx=[]
 for x in range(T):
  u=x*freq/(T-1);i=min(freq-1,int(u));q=u-i;xx.append((i,q*q*(3-2*q)))
 res=[]
 for y in range(T):
  v=y*freq/(T-1);i=min(freq-1,int(v));q=v-i;q=q*q*(3-2*q)
  rr=[grid[i][j]*(1-q)+grid[i+1][j]*q for j in range(freq+1)]
  res.append([rr[j]*(1-s)+rr[j+1]*s for j,s in xx])
 return res
def sat(v):return min(1,max(0,v))
def rgb(base,light,t):return [int(base[i]*(1-t)+light[i]*t) for i in range(3)]
def blend(c,d,t):return [int(c[i]*(1-t)+d[i]*t) for i in range(3)]
tiles=[]
for tile,(base,light) in enumerate(palette):
 rng=random.Random(31722+tile*179)
 fs=[field(tile,f,17+j*91) for j,f in enumerate((4,11,28,83))]
 stars={}
 if tile in (8,9,10,15):
  for k in range(420 if tile in (8,9) else 190):
   x=rng.randrange(2,T-2);y=rng.randrange(2,T-2);b=rng.uniform(.28,.95)
   stars[(x,y)]=b
   if rng.random()<.07:
    for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)): stars[(x+dx,y+dy)]=b*.30
 rows=[]
 for y in range(T):
  v=y/(T-1);row=bytearray()
  for x in range(T):
   u=x/(T-1);p,q,r,t=(f[y][x] for f in fs)
   cloud=.48*p+.27*q+.17*r+.08*t; warp=(p-.5)*.25+(r-.5)*.035
   a=math.sin((u*4.9+v*2.9+warp)*math.tau+1.6*math.sin(v*8+q*3))
   b=math.sin((u*1.9-v*6.1+warp)*math.tau+2.0*math.sin(u*6+p*3))
   # Nonparallel branch cracks: no simple grid.
   crack=min(abs(a),abs(b)*1.45+.07)
   hot=sat((.11-crack)/.10)**1.6;halo=sat((.29-crack)/.29)**2
   grain=.025*math.sin(x*1.81+y*.79)+.018*math.sin(x*2.43-y*1.57)
   if tile in (8,9,10,15):
    theta=math.atan2(v-.5,u-.5);rad=math.hypot(u-.5,v-.5)
    spiral=math.sin(theta*(2 if tile==9 else 3)-rad*16+4.3*(p-.5)+tile*.7)
    arm=(.5+.5*spiral)**3
    density=sat((cloud-.24)*1.82+.25*arm)
    if tile==8: density*=.66
    if tile==9: density=sat(density+.28*math.exp(-rad*rad*36))
    c=rgb(base,light,density*density)
    c=blend(c,(224,216,255),sat(stars.get((x,y),0)+arm*max(0,.06-abs(a))*.8))
   elif tile==11:
    # Masked featureless dark face with only very subtle cloth/space texture.
    c=rgb(base,light,.16+.25*cloud)
   elif tile in (2,12,5,14,0,3,13):
    if tile==2:
     c=rgb(base,light,sat(.22+.82*cloud+grain))
     c=blend(c,(112,7,17),halo*.76);c=blend(c,(255,53,32),hot*.93)
     c=blend(c,(255,186,96),hot**6*.65)
    elif tile==12:
     c=rgb(base,light,sat(.25+.7*cloud+grain))
     c=blend(c,(255,72,20),halo*.45);c=blend(c,(255,235,164),hot*.82)
    elif tile==5:
     c=rgb(base,light,sat(.35+.62*cloud+grain))
     c=blend(c,(65,225,255),halo*.56);c=blend(c,(237,255,255),hot*.86)
    elif tile==13:
     c=rgb(base,light,sat(.28+.66*cloud+grain))
     c=blend(c,(111,97,245),halo*.56);c=blend(c,(219,217,255),hot*.70)
    else:
     c=rgb(base,light,sat(.43+.54*cloud+grain))
     c=blend(c,(69,139,170),halo*(.32 if tile==0 else .18))
     c=blend(c,(205,255,254),hot*.73)
     c=blend(c,(255,249,219),max(0,.08-abs(b))*2)
   elif tile in (1,3):
    # Polished directional facets, engraved interlacing scrollwork and rim polish.
    br=.13*math.sin((u+warp)*math.tau*2)+.04*math.sin((u*.59-v)*math.tau*42)
    c=rgb(base,light,sat(.24+.66*cloud+br+grain))
    etch=sat((.075-abs(math.sin((u*3-v*2+warp)*math.tau)*math.sin((u+v*3)*math.tau)))/.075)
    c=blend(c,base,etch*.36);c=blend(c,light,sat(1-min(x,y,T-1-x,T-1-y)/11)*.53)
   elif tile==5:
    strands=math.sin((u*34+warp*4+v*.7)*math.tau)
    c=rgb(base,light,sat(.32+.55*cloud+.09*strands+grain))
   else:
    ribs=.035*math.sin((u*47+v*.40)*math.tau)+.03*math.sin((v*55+warp)*math.tau)
    c=rgb(base,light,sat(.20+.65*cloud+ribs+grain))
   row.extend(tuple(max(0,min(255,i)) for i in c)+(255,))
  rows.append(bytes(row))
 tiles.append(rows);print('tile',tile,'ready',flush=True)
raw=b''.join(b'\x00'+b''.join(tiles[ty*4+tx][y] for tx in range(4)) for ty in range(4) for y in range(T))
def chunk(k,v):return struct.pack('!I',len(v))+k+v+struct.pack('!I',zlib.crc32(k+v)&0xffffffff)
p=root/'src/client/resources/assets/everterra_next/textures/entity/chaos_origin_atlas.png'
p.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!2I5B',N,N,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,7))+chunk(b'IEND',b''))
print('Chaos entity original atlas',N,N,p.stat().st_size)
