"""Deterministic original 2048x2048 primordial atlas. No external source.
4x4 512px tiles with domain-warped nebula clouds, luminous stellar clusters, emission veins
and original star fields. Tile 15 is near-black event horizon; 10 is white plasma; 11 is deep star aperture."""
import math, random, struct, zlib
from pathlib import Path
W=2048; T=512
root=Path(__file__).resolve().parent.parent
out=root/'src/main/resources/assets/everterra_next/textures/effect/apeiron_cosmic_material.png'
base=[(7,4,16),(11,13,42),(5,28,28),(9,11,21),(42,23,10),(7,31,26),(9,28,61),(27,5,32),(10,15,45),(15,35,56),(120,132,152),(14,5,33),(22,3,9),(46,6,9),(24,5,37),(2,1,4)]
glow=[(59,105,192),(86,60,245),(46,227,193),(108,132,182),(255,199,83),(107,251,180),(156,229,255),(254,91,214),(90,124,253),(124,210,255),(255,255,255),(190,75,255),(238,34,67),(255,104,32),(202,94,255),(4,3,8)]
def clamp(v): return max(0,min(255,int(v)))
# Smooth deterministic multiscale lattice noise, row-resampled to keep generation lightweight.
def field(tile, freq, seed):
 rng=random.Random(seed+tile*971)
 lattice=[[rng.random() for x in range(freq+1)] for y in range(freq+1)]
 xs=[]
 for x in range(T):
  u=x*freq/(T-1); i=min(freq-1,int(u)); s=u-i; xs.append((i,s*s*(3-2*s)))
 result=[]
 for y in range(T):
  v=y*freq/(T-1); j=min(freq-1,int(v)); s=v-j;s=s*s*(3-2*s)
  a=lattice[j];b=lattice[j+1]; rr=[a[k]*(1-s)+b[k]*s for k in range(freq+1)]
  result.append([rr[i]*(1-q)+rr[i+1]*q for i,q in xs])
 return result
tiles=[]
for tile in range(16):
 rng=random.Random(908721+tile*117)
 layers=[field(tile,f,41+n*71) for n,f in enumerate((3,8,19,47,111))]
 stars={}
 if tile!=15:
  for k in range(620 if tile==11 else 480 if tile!=10 else 90):
   sx=rng.randrange(12,T-12); sy=rng.randrange(12,T-12);q=rng.random();rad=(2 if q<.58 else 3 if q<.86 else 5 if q<.97 else 9) if tile==11 else (1 if q<.62 else 2 if q<.91 else 4 if q<.987 else 7)
   for dy in range(-rad,rad+1):
    for dx in range(-rad,rad+1):
     weight=(max(0,1-math.hypot(dx,dy)/(rad+.1))**1.45)*rng.uniform(.76,1.0)
     if rad>=4 and (dx==0 or dy==0): weight=max(weight,(1-max(abs(dx),abs(dy))/(rad+1))*.58)
     stars[(sx+dx,sy+dy)]=max(weight,stars.get((sx+dx,sy+dy),0))
 rows=[]
 for y in range(T):
  row=bytearray(); v=y/(T-1)
  for x in range(T):
   u=x/(T-1)
   if tile==11:
    # A genuine dark cosmic aperture, not a glossy surface material. More
    # than 80 percent of the field is near-black; violet/cobalt clusters and
    # bright differently-sized stellar points survive distant minification.
    p,q,r,s,t=(l[y][x] for l in layers)
    xx=u-.51; yy=(v-.49)*1.27; rad=math.hypot(xx,yy); theta=math.atan2(yy,xx)
    spiral=(.5+.5*math.cos(theta*2-rad*16+2.2*(q-.5)))**5
    arc=spiral*math.exp(-((rad-.25)/.20)**2)
    patch=max(0,.56*p+.26*q+.13*r+.05*s-.47)**2.1
    veil=min(1,arc*.35*patch*18+patch*.80)
    knot=math.exp(-((u-.64)**2+(v-.39)**2)/.014)*(.2+.8*r)*patch*9
    st=stars.get((x,y),0)
    hue=.5+.5*math.sin(u*8-v*5+theta*.38)
    rgb=[clamp(a+b*veil+c*knot+st*320) for a,b,c in zip((2,2,8),(103+36*hue,37+38*hue,155),(38,88,135))]
   elif tile==15:
    q=.23*layers[1][y][x]+.1*layers[3][y][x]
    rgb=[clamp(base[tile][i]+glow[tile][i]*q) for i in range(3)]
   else:
    p,q,r,s,t=(l[y][x] for l in layers)
    theta=math.atan2(v-.5,u-.5); rad=math.hypot(u-.5,v-.5)
    warp=2.1*(p-.5)+.45*(q-.5)+.12*(r-.5)
    swirl=math.sin(theta*2.5-rad*17+warp*5+tile*.74)
    cloud=max(0, .47*p+.26*q+.16*r+.075*s+.035*t-.25)
    # Bright compressed nebula folds alternating with true dark dust lanes.
    filament=(1-abs(math.sin(theta*3-rad*19+warp*7)))**5
    lane=(.65+.35*math.sin(u*11-v*7+warp*9))
    density=min(1,cloud**1.38*2.65*(.72+.28*lane)+cloud*.56*filament)
    band=math.sin((u*3.3-v*2.1+warp)*math.tau+tile*.71+1.8*swirl)
    vein=(1-min(1,abs(band)*4.3))**2
    knots=max(0,(q+r+s)*.45-.59)
    fine=(.12 + .48*knots)*vein+filament*cloud*.15
    if tile==10: density=.52+.34*density;fine*=.25
    st=stars.get((x,y),0)
    rgb=[clamp(base[tile][i]*(.65+.35*p)+glow[tile][i]*(density+fine)+st*295) for i in range(3)]
   row.extend(rgb+[255])
  rows.append(bytes(row))
 tiles.append(rows)
 print('tile',tile,'done',flush=True)
rows=[b'\x00'+b''.join(tiles[ty*4+tx][y] for tx in range(4)) for ty in range(4) for y in range(T)]
def chunk(t,b): return struct.pack('!I',len(b))+t+b+struct.pack('!I',zlib.crc32(t+b)&0xffffffff)
out.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!2I5B',W,W,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(rows),7))+chunk(b'IEND',b''))
print('Apeiron original cosmic material',W,'x',W,out.stat().st_size,'bytes')
