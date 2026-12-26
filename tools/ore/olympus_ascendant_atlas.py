import math, random, struct, zlib
from pathlib import Path
N=1024;T=256
atlas=bytearray(N*N*4)
def sat(t):return max(0,min(1,t))
def mix(a,b,t):return a+(b-a)*t
def pal(a,b,t):return tuple(mix(x,y,t) for x,y in zip(a,b))
def put(tile,x,y,rgba):
 p=((tile//4*T+y)*N+(tile%4*T+x))*4
 atlas[p:p+4]=bytes(max(0,min(255,int(q))) for q in rgba)
for tile in range(16):
 for y in range(T):
  v=(y+.5)/T*2-1
  for x in range(T):
   u=(x+.5)/T*2-1;r=math.hypot(u,v);a=math.atan2(v,u)
   n1=.5+.5*math.sin(u*13+v*7+2.1*math.sin(v*8.9))
   n2=.5+.5*math.cos(v*11-u*5+2.1*math.sin(u*5.3))
   n3=.5+.5*math.sin(u*48+v*61+3.8*math.cos(v*27))
   f=sat(n1*n2*.75+n3*.13+.12)
   soft=sat((1-abs(v))*5)*sat((1-abs(u))*6)
   if tile==0: # molten golden sickle trail: white edge, layered red/orange interior
    q=sat(1-abs(v)*1.2); fil=(.5+.5*math.sin(u*18+v*39+3*n1))**3
    heat=sat(.31+q*.49+fil*.20)
    color=pal((170,25,6),(255,244,167),heat);alpha=soft*(.56+.44*heat)
   elif tile==1: # fractured epoch stone and molten seams
    fault=abs(math.sin(u*13+v*17+3*n1+2*n2))
    seam=sat((.25-fault)*4);color=pal((64+45*f,22+22*f,18+12*f),(255,198,70),seam)
    alpha=soft*(.72+.28*seam)
   elif tile==2: # gold-red time distortion scroll, rippling engraved numerals
    rift=(.5+.5*math.sin(r*48-a*6+3*n1))**4
    halo=sat((1-r)*2.8);color=pal((143,32,14),(255,229,132),sat(.2+.72*rift))
    alpha=halo*(.25+.75*rift)
   elif tile==3: # time echo spectral amber/cyan flowing wisps
    stream=(.5+.5*math.sin(v*36+u*8+n1*5))**2
    color=pal((31,124,141),(222,254,215),sat(.16+.84*stream))
    alpha=soft*(.28+.62*stream)
   elif tile==4: # accretion disk: vivid purple/blue plasma spiral and white-gold photon ring
    disk=sat((r-.22)*16)*sat((1-r)*6)
    spiral=(.5+.5*math.sin(a*5-r*43+n1*4))**3
    ring=math.exp(-((r-.31)/.045)**2)
    hot=sat(spiral*.75+ring*.95+.21*f)
    color=pal((28,15,122),(120,194,255),hot)
    color=pal(color,(255,240,175),ring*.90)
    alpha=disk*(.38+.62*hot)
   elif tile==5: # cosmic rift galaxy veil, warm pink/cyan knots and stars
    knot=(.5+.5*math.sin(u*7-v*12+n1*3))**2
    hue=.5+.5*math.cos(u*5+v*7)
    color=pal((10,9,48),(88+77*hue,113+82*(1-hue),241),sat(.14+f*.62+knot*.32))
    alpha=soft*(.64+.31*f)
   elif tile==6: # beam/tidal field plasma: braided electric core
    core=math.exp(-v*v*10)
    thread=(.5+.5*math.sin(u*30+v*55+4*n1))**3
    color=pal((30,58,178),(229,255,255),sat(core*.72+thread*.32))
    alpha=soft*(.28+.65*core+.07*thread)
   elif tile==7: # bright stellar fire surface, deep cobalt-to-gold
    corona=sat(1-r)**.40
    color=pal((112,49,166),(255,242,167),sat(.25+corona*.67+f*.25))
    alpha=sat((1-r)*5)*(.70+.30*f)
   elif tile==8: # twisted waves, broad nebula ripple laced with luminous edge
    wave=(.5+.5*math.sin(v*24+u*7+3*n1))**5
    color=pal((22,12,96),(166,235,255),sat(.22+wave*.66+f*.20))
    alpha=soft*(.32+.58*wave)
   elif tile==9: # temporal orbital forge energy, searing scarlet edge
    line=math.exp(-((abs(v)-.69)/.12)**2)
    color=pal((81,12,14),(255,189,64),sat(.24+.5*f+.38*line))
    alpha=soft*(.65+.35*line)
   elif tile==10: # diffuse dark matter surface with vivid spectral stars
    hue=.5+.5*math.sin(u*8-v*9)
    color=pal((15,13,50),(107+38*hue,155+56*(1-hue),246),sat(.19+.70*f))
    alpha=soft*(.48+.48*f)
   elif tile==11: # fractured glass effect, turquoise/violet veins
    vein=abs(math.sin(u*24-v*13+4*n1))
    color=pal((31,52,117),(204,236,255),sat(.22+.66*(1-vein)**4+.16*f))
    alpha=soft*(.24+.68*(1-vein)**2)
   elif tile==12: # solid antique hourglass bronze, etched fine engraved grooves
    groove=abs(math.sin(a*12+r*14));grain=.5+.5*math.sin(u*105+v*93+3*n2)
    color=pal((56,23,13),(255,223,124),sat(.26+.46*f+.2*grain+.27*(1-groove)**6))
    alpha=.82+.18*grain
   elif tile==13: # spectral clocks broken in chromatic layers
    wave=(.5+.5*math.cos(u*34+4*n1+v*15))**6
    ray=math.exp(-((abs(v)-.61)/.13)**2)
    color=pal((12,75,102),(241,252,173),sat(.17+wave*.60+ray*.52))
    alpha=soft*(.22+.56*wave+.22*ray)
   elif tile==14: # torn reality: nebular rose-cyan clouds, ridged white fracture edges
    vein=abs(math.sin(v*19+u*11+3*n1+2*n2))
    edge=(1-vein)**12;hue=.5+.5*math.sin(u*6+v*9)
    color=pal((17,4,40),(163+62*hue,79+123*(1-hue),248),sat(.14+.65*f+.22*n2))
    color=pal(color,(229,250,255),edge*.9)
    alpha=soft*(.54+.35*f+.11*edge)
   else: # dark coral dimensional erosion, luminous mint/magenta fissures
    cut=abs(math.sin(u*27+v*17+4*n1+3*n2));edge=(1-cut)**9
    hue=.5+.5*math.sin(u*8-v*5)
    color=pal((18,7,39),(135+112*hue,235-101*hue,252),sat(.23+.45*f+.52*edge))
    alpha=soft*(.37+.35*f+.28*edge)
   put(tile,x,y,(*color,alpha*255))
# Original seeded pixel star glints, fine enough not to resemble particles in world.
for tile in [4,5,7,8,10,14,15]:
 rng=random.Random(8100+tile)
 for i in range(340):
  x,y=rng.randrange(4,T-4),rng.randrange(4,T-4)
  p=((tile//4*T+y)*N+(tile%4*T+x))*4
  if atlas[p+3]<50:continue
  f=rng.random();atlas[p:p+4]=bytes([int(169+86*f),int(188+67*f),255,int(151+104*f)])
  if f>.96:
    for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
     q=((tile//4*T+y+dy)*N+(tile%4*T+x+dx))*4;atlas[q:q+4]=bytes([120,160,240,151])
def chunk(tag,p):return struct.pack('!I',len(p))+tag+p+struct.pack('!I',zlib.crc32(tag+p)&0xffffffff)
raw=b''.join(b'\0'+atlas[y*N*4:(y+1)*N*4] for y in range(N))
p=Path('src/main/resources/assets/everterra_next/textures/effect/olympus_ascendant_atlas.png')
p.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!2I5B',N,N,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))
print(p,p.stat().st_size)

