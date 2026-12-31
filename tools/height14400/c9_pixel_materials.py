"""Original 16px realm material textures and 32px bark, P144.23.
No Minecraft pixels copied. Native vanilla references studied for clusters,
stepped edges, mineral character, mortar and restrained hue ramps.
"""
from random import Random
import struct,zlib,math

def rgb(h):return tuple(bytes.fromhex(h))
def mix(a,b,t):return tuple(round(x+(y-x)*t) for x,y in zip(a,b))
def palette(seq):return [rgb(x) for x in seq.split()]
# Hand-chosen material-specific hue ramps, darkest -> lightest.
GROUND=[
'392b2e 51342f 694138 835044 a25a43 c37049',
'2b3034 394044 4b4b48 625a55 77675e 8e7c6a',
'405b2d 517333 618637 749b41 8ab04f a4bc5d',
'4f455b 67556e 7d667e 947c99 ad93ad c7b0c6',
'718b9b 94aebc afc9d4 c4dbe3 d8e9ee f0f7f8',
'385c43 4b7048 5c8850 78a05c 8bb36a a2c086',
'a0967c b7a98c c8bda3 d9ceb6 ebe1cb f5eee0',
'6a3c2a 814c34 9b5938 b66e45 c98152 e0a36c',
'394c38 506b42 67844b 809b58 99af69 b8c77c',
'273148 38445b 4c5872 62708b 7b8aa7 9aa6c2']
ROCKS=[
'1f2025 30292e 463338 594042 71504b 94665a',
'1e2630 2a3640 394653 4c5964 657078 7c8589',
'523b2d 6c5039 836447 9d7d59 b59872 cbb28d',
'251d38 352743 493658 604570 785989 9d78a9',
'35444f 4c5b66 627582 798e9a 93a9b1 b8ccd1',
'284841 3a5a50 4d7164 61907b 79a693 98c1ab',
'9b927c b5aa93 cdc3ad e0d6bf ece5d2 f6f0e3',
'4c3329 643c2c 824c34 9c5d3e b97b50 d09a69',
'382e39 4c3e48 62515b 79636a 98797c b89792',
'191e32 2a2f46 3d435c 505872 69728c 8693ae']
BRICKS=[
'2b2226 483035 614044 79504b 946058 b27b69',
'242a34 34414d 45535e 5a6772 717b81 8d9595',
'503624 6e4d34 8a6244 a27a57 bd956c d5b28b',
'31253f 42314e 574365 6d557b 856a91 aa90b3',
'394753 505f70 64778a 8094a0 9cafbc bbcbd4',
'315850 44746a 5b8f82 71a595 8bb8a9 aad1bd',
'9a8d75 b7a98d cfc3a9 e0d4bb ece4d1 faf5e7',
'573221 754431 94573a ab6a49 c2875c d8a078',
'65454a 815a5e 9a7073 b68789 cda4a1 e2bfaf',
'202338 31374c 454e66 5a637f 7783a0 99a2be']
GEMS=[
'53252e 9d3e2b cd5834 f38c43 ffc46a fff2b0',
'244a53 376b70 509c9b 77c5b9 a3ead5 e3ffed',
'594020 91602b b9863b e6b75b f6d780 fff3be',
'422759 704490 a06bcc c39ae9 e5c6fb fff0ff',
'355d84 588aaf 8eb9d4 b6deea d9f4f9 f6ffff',
'235b53 368575 59b8a2 83d5bc b1f2d8 f0fff2',
'6e502f a47b39 cfa458 e8ca83 f7e2b1 fff9e4',
'693d29 a3632d d88d3e f8b95a ffdc98 fff4ce',
'74445e a06488 d78cad ecb0cc f8d0db fff0e6',
'393664 5e6099 8693d0 b5bff1 d8ddff fff4d0']
def encode(grid):
 n=len(grid);raw=b''.join(b'\0'+b''.join(bytes(p) for p in row) for row in grid)
 def chunk(t,b):return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b))
 return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',n,n,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b'')
def canvas(n,c):return [[c for x in range(n)] for y in range(n)]
def setp(g,x,y,c):
 n=len(g);g[y%n][x%n]=c
def area(g,x,y,w,h,c):
 for yy in range(y,y+h):
  for xx in range(x,x+w):setp(g,xx,yy,c)
def stroke(g,x,y,dx,dy,n,c,rng,wiggle=0):
 for k in range(n):
  setp(g,x,y,c)
  x+=dx;y+=dy
  if wiggle and rng.randrange(wiggle)==0:
   if dx:x+=0;y+=rng.choice([-1,1])
   else:x+=rng.choice([-1,1])
def cluster(g,x,y,p,rng,wide=False):
 # Stepped contiguous clusters, not independent white noise.
 mask=rng.choice([[(0,0),(1,0),(0,1)],[(0,0),(1,0),(2,0),(1,1)],[(0,0),(0,1),(-1,1),(-1,2)],[(0,0),(1,0),(1,1),(2,1)],[(0,0),(0,1),(0,2),(1,2)],[(0,0),(1,0)]])
 if wide:mask=mask+[(a+1,b) for a,b in mask if rng.randrange(3)==0]
 for a,b in mask:setp(g,x+a,y+b,p)
def grain(p,rng,style='stone',n=16):
 g=canvas(n,p[2])
 # Hand-shaped overlapping 2-6 texel patches, hue changes on the whole patch.
 for k in range(n*n//6):
  x,y=rng.randrange(n),rng.randrange(n);q=rng.choices([1,2,3,4],[3,2,5,2])[0]
  cluster(g,x,y,p[q],rng,style!='grass')
 for k in range(n*n//30):
  x,y=rng.randrange(n),rng.randrange(n)
  # Tiny occlusion + bright rim paired with material grain, not random shine.
  setp(g,x,y,p[0 if k%3==0 else 1])
  if k%2==0:setp(g,x,y-1,p[4])
  if k%5==0:setp(g,x+1,y,p[1])
 if style=='sediment':
  for y in [3,8,13]:
   start=rng.randrange(n)
   stroke(g,start,y,1,0,rng.randint(5,10),p[1],rng,4)
   stroke(g,start+1,y+1,1,0,rng.randint(3,6),p[3],rng,4)
 return g
def mineral(g,i,rng,p,vein,kind):
 # Per-realm mineral language. Each marking has a body, shade and one chipped edge.
 for k in range(3 if kind=='strata' else 4):
  x,y=rng.randrange(16),rng.randrange(16)
  if i in (0,3,9):
   for a in range(rng.randint(3,6)):
    setp(g,x+a,y+(a//2),p[0]);setp(g,x+a,y+(a//2)-1,vein[2 if a else 3])
    if a==2:setp(g,x+a,y+(a//2)-2,vein[4])
  elif i in (4,6):
   stroke(g,x,y,1,1,rng.randint(2,5),p[4],rng,3)
   setp(g,x+1,y,p[5])
  elif i in (2,7,8):
   cluster(g,x,y,p[1],rng);setp(g,x,y,p[4]);setp(g,x+1,y,p[3])
  else:
   cluster(g,x,y,vein[1],rng);setp(g,x,y,vein[3]);setp(g,x-1,y,p[0])
 return g
def material(i,kind,variant=0,carvings=None):
 rng=Random(182729+i*631+variant*127+sum(ord(x)*j for j,x in enumerate(kind)))
 ground,rock,brick,gem=map(palette,(GROUND[i],ROCKS[i],BRICKS[i],GEMS[i]))
 if kind=='strata':
  style='sediment' if i in (0,2,4,7,9) else 'stone'
  return encode(mineral(grain(rock,rng,style),i,rng,rock,gem,kind))
 if kind in ('earth','earth_side'):
  g=grain(ground,rng,'grass' if i in (2,5,8) else 'sediment' if i in (0,7) else 'stone')
  if i in (2,5,8):
   # grass/moss: interlocked green clumps, a few small detritus/petals.
   for k in range(11):
    x,y=rng.randrange(16),rng.randrange(16)
    cluster(g,x,y,ground[rng.choice([0,1,3,4])],rng)
   for k in range(3 if i==8 else 2):
    x,y=rng.randrange(16),rng.randrange(16);setp(g,x,y,gem[3] if i==8 else rock[4]);setp(g,x+1,y,gem[4] if i==8 else ground[1])
  else:mineral(g,i,rng,ground,gem,kind)
  if kind=='earth_side':
   under=mineral(grain(rock,rng,'sediment' if i in (2,4,7) else 'stone'),i,rng,rock,gem,'strata')
   # Pixel grass/soil ledge with stepped broken edge and occlusion just below.
   hem=[3,3,4,4,3,2,3,4,4,3,2,2,3,4,3,3]
   if i not in (2,5,8):hem=[v-1 for v in hem]
   for x in range(16):
    h=hem[(x+i*3)%16]
    for y in range(h,16):g[y][x]=under[y][x]
    g[h][x]=rock[0 if i in (0,1,3,9) else 1];g[h-1][x]=ground[1]
   if i in (2,5,8):
    for x,y in [(1,0),(5,1),(9,0),(14,2)]:setp(g,x,y,ground[4])
  return encode(g)
 if kind=='masonry':
  # The first native Midgard view showed overbusy, maze-like faces in long runs.
  # Keep coarse pixel grain *inside* each stone, with readable calm brick courses.
  g=canvas(16,brick[2])
  rows=[(4,4,4,4),(8,8),(5,6,5),(8,8),(5,5,6),(4,4,4,4),(8,8),(3,4,5,4),(5,6,5),(6,5,5)][i]
  widths=[(8,8,8,8),(8,8),(8,8,8),(8,8),(8,16,8),(8,8,8,8),(16,16),(8,8,8,8),(8,16,8),(8,8,8)][i]
  off=0
  for r,(h,w) in enumerate(zip(rows,widths)):
   shift=(r%2)*(w//2)
   # Baseline shading for each separate hewn block; gentle palette inside faces.
   bodies={k:mix(brick[2],brick[3],rng.choice((.0,.20,.45,.65))) for k in range(16//w)}
   for x in range(16):
    t=(x+shift)%w;key=((x+shift)%16)//w;body=bodies[key]
    for yy in range(off,off+h):
     v=yy-off
     g[yy][x]=body
     if v==h-1 or t==w-1:g[yy][x]=mix(brick[0],brick[1],.7)
     elif v==0:g[yy][x]=mix(body,brick[4],.60)
     elif t==0:g[yy][x]=mix(body,brick[3],.55)
     elif v==h-2:g[yy][x]=mix(body,brick[1],.50)
   # Only interior chips, never a dense high-contrast noise over mortar.
   for start in range(-shift,16,w):
    body=bodies[((start+shift)%16)//w]
    for k in range(max(1,w//4)):
     x=start+rng.randint(1,w-3);y=off+rng.randint(1,max(1,h-2))
     col=mix(body,brick[1 if k%2 else 4],.35)
     g[y%16][x%16]=col
     if (x+shift)%w<w-3:g[y%16][(x+1)%16]=col
     if y<off+h-2 and k%2:g[y+1][x%16]=col
   off+=h
  if i==5:
   for x,y in [(3,3),(11,11),(8,8)]:setp(g,x,y,mix(brick[2],ground[2],.55))
  if i==6:
   for x,y in [(2,5),(11,13)]:stroke(g,x,y,1,-1,3,mix(brick[2],brick[1],.30),rng,3)
  return encode(g)
 if kind=='frieze':
  g=grain(brick,rng)
  # Carved edge with shadow/highlight, chipped corners and recessed emblem.
  for x in range(16):
   for y in range(16):
    e=min(x,15-x,y,15-y)
    if e==0:g[y][x]=brick[0 if x==15 or y==15 else 1]
    elif e==1:g[y][x]=brick[4 if x==1 or y==1 else 1]
    elif e==2:g[y][x]=brick[1]
  mask=carvings[i] if carvings is not None else ('...##...',)*8
  for y,row in enumerate(mask,4):
   for x,ch in enumerate(row,4):
    if ch=='#':g[y][x]=brick[0];g[min(15,y+1)][x]=brick[4]
  # Paint only the engraved cells again, preserve sharp silhouette.
  for y,row in enumerate(mask,4):
   for x,ch in enumerate(row,4):
    if ch=='#':g[y][x]=mix(brick[0],gem[1],.13)
  for x,y in [(1,5),(13,12),(6,14)]:setp(g,x,y,brick[2])
  return encode(g)
 # Skystone: a broken crystalline vein / glassy core, not generic glowing square.
 g=grain(rock,rng);chards=(
 [(4,8,3,5),(9,4,3,8),(12,10,2,3)],
 [(6,4,5,8),(3,9,3,3),(11,8,2,4)],
 [(4,5,5,5),(9,9,4,4),(8,4,2,4)],
 [(3,8,3,5),(7,3,5,10),(12,6,2,5)],
 [(4,9,3,4),(6,3,5,10),(10,9,3,4)],
 [(3,6,4,6),(7,5,6,7),(9,10,3,3)],
 [(4,4,8,8),(3,8,2,3),(11,4,2,3)],
 [(3,8,5,5),(6,4,4,7),(10,7,4,5)],
 [(3,6,5,6),(8,4,4,8),(11,8,3,4)],
 [(6,3,4,10),(3,6,10,4),(11,11,2,2)])[i]
 for k,(x,y,w,h) in enumerate(chards):
  for yy in range(h):
   for xx in range(w):
    # stair-step cut profile and three flat planar facets
    if (xx==0 or xx==w-1) and (yy==0 or yy==h-1):continue
    q=2 if xx>w//2 else 4 if yy<h//2 else 3
    if xx==0 or yy==h-1:q=1
    setp(g,x+xx,y+yy,gem[q])
  setp(g,x+min(1,w-1),y+1,gem[5])
  if w>3:setp(g,x+2,y+1,gem[4])
 return encode(g)

BARK={
'world_tree_bark':'382a22 4b3528 684832 805c3e 9b754c b29162',
'nether_root_bark':'2a1d21 42272a 60332e 80433a a05b45 bc7860',
'crown_bark':'243d39 36534a 4b675a 637f68 83a388 a5bd9d',
'living_sapwood':'433325 60482f 846137 a57f46 c39d5c e0bd7b'}
def bark(name):
 p=palette(BARK[name]);rng=Random(sum((i+1)*ord(c) for i,c in enumerate(name))+9341);n=32
 g=grain(p,rng,'stone',n)
 # Thick irregular fibrous plates, some splitting and rejoining, no periodic sine-wave pattern.
 x=0
 while x<n:
  w=rng.randint(3,6);y=rng.randrange(n);shift=0
  for k in range(n):
   yy=(y+k)%n
   if k%5==0 and k not in (0,30):shift=max(-1,min(1,shift+rng.choice([-1,0,0,1])))
   xx=x+shift
   for z in range(w):
    q=2+(z==1 or z==2)
    if z==0:q=0 if rng.randrange(4) else 1
    if z==w-1:q=1 if k%6 else 2
    if (k//4+z)%7==0 and z>0:q=min(4,q+1)
    setp(g,xx+z,yy,p[q])
   if k%9 in (2,3):setp(g,xx+1,yy,p[4])
  x+=w
 # Break the longitudinal ridges into stepped, ragged plates and knots.
 for k in range(23):
  x,y=rng.randrange(n),rng.randrange(n)
  stroke(g,x,y,0,1,rng.randint(2,6),p[rng.choice([0,1,4])],rng,3)
  if k%3==0:cluster(g,x+1,y+2,p[3],rng)
 for x,y in [(8,9),(23,23)]:
  for dx,dy in [(-1,-2),(0,-3),(1,-2),(2,-1),(2,0),(1,2),(0,3),(-1,2),(-2,0),(-2,-1)]:setp(g,x+dx,y+dy,p[1])
  setp(g,x,y,p[0]);setp(g,x,y+1,p[0]);setp(g,x+1,y-1,p[4])
 return encode(g)
