"""Selective, reproducible material sculpt pass for Chaos. Run after atlas
and galaxy generation. Changes only tiles 0,2,3,5,13; leaves tile 9 and all
other tiles byte-exact. Original procedural image data, no external reference."""
import math,random,struct,zlib,sys
from pathlib import Path
from array import array
p=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[2]/'src/client/resources/assets/everterra_next/textures/entity/chaos_origin_atlas.png'
raw=p.read_bytes();off=8;data=bytearray()
while off<len(raw):
 n=struct.unpack_from('!I',raw,off)[0];kind=raw[off+4:off+8];v=raw[off+8:off+8+n];off+=n+12
 if kind==b'IHDR': W,H,depth,color,_,_,_=struct.unpack('!2I5B',v)
 if kind==b'IDAT': data.extend(v)
assert (W,H,depth,color)==(2048,2048,8,6)
buf=bytearray(zlib.decompress(data));stride=W*4+1;assert all(buf[y*stride]==0 for y in range(H))
T=W//4
def sat(v):return max(0.,min(1.,v))
def blend(a,b,t):
 t=sat(t);return tuple(a[i]+(b[i]-a[i])*t for i in range(3))
def field(u,v,phase):
 return .5+.21*math.sin(11*u+8*v+2*math.sin(7*v+phase))+.15*math.sin(24*u-18*v+2.1*math.sin(8*u-phase))+.08*math.cos(45*u+31*v+phase)+.035*math.cos(99*u-81*v+1.1*phase)
# Rasterize jagged branching fissures with genuine connected branches and
# varied physical cross section (narrow incandescent center, wide red halo).
rng=random.Random(227120)
heat=array('f',[0])*(T*T);core=array('f',[0])*(T*T)
def stroke(a,b,w):
 ax,ay=a;bx,by=b;dx=bx-ax;dy=by-ay;l=max(.01,dx*dx+dy*dy);reach=w*4.9
 for y in range(max(0,int(min(ay,by)-reach)),min(T,int(max(ay,by)+reach)+1)):
  for x in range(max(0,int(min(ax,bx)-reach)),min(T,int(max(ax,bx)+reach)+1)):
   q=sat(((x-ax)*dx+(y-ay)*dy)/l);d=math.hypot(x-ax-q*dx,y-ay-q*dy);i=y*T+x
   if d<reach:heat[i]=max(heat[i],(1-d/reach)**2)
   if d<w:core[i]=max(core[i],(1-d/w)**.7)
def jagged(a,b,w,segments,branch=True):
 ax,ay=a;bx,by=b;dx=bx-ax;dy=by-ay;norm=math.hypot(dx,dy);sx=-dy/max(1,norm);sy=dx/max(1,norm)
 points=[a]
 for i in range(1,segments):
  t=i/segments;offset=rng.uniform(-1,1)*norm*.11*math.sin(t*math.pi)
  points.append((ax+dx*t+sx*offset,ay+dy*t+sy*offset))
 points.append(b)
 for i in range(segments):
  stroke(points[i],points[i+1],w*(.65+.50*rng.random()))
  if branch and i%2==1 and rng.random()<.88:
   x,y=points[i];length=rng.uniform(25,104);sign=rng.choice((-1,1))
   end=(x+sx*sign*length+dx*.11,y+sy*sign*length+dy*.11)
   jagged((x,y),end,w*.48,4,False)
for a,b,w in [((-25,72),(490,478),3.0),((160,-12),(455,370),2.3),((-19,365),(260,496),2.1),((300,-35),(534,167),1.8),((30,5),(165,210),1.6)]:jagged(a,b,w,12)
def plate(u,v,tile):
 # Beveled oval and sweeping warm specular band: transfer to curved geometry
 # with richer shadow around the edges rather than texture whitewash.
 x=2*u-1;y=2*v-1;rr=math.sqrt(x*x*.88+y*y*.74)
 bevel=sat((1.09-rr)/.42);center=sat(1-rr*.58)
 soft=math.exp(-((x+.24+.22*y)/.39)**2)*(.64+.36*math.cos(y*1.7))
 gloss=math.exp(-((x+.40+.30*y)/.095)**2)*sat(1-abs(y)*.55)
 ridge=math.exp(-((rr-.83)/.036)**2)
 vein=math.sin((u*3.4+v*2.2+.10*math.sin(v*9))*math.tau)
 etch=sat((.045-abs(vein))/.045)**2
 n=field(u,v,tile*.2)
 if tile==0:
  c=blend((89,66,42),(240,224,187),.18+.55*bevel+.23*center)
  c=blend(c,(255,244,215),soft*.40+gloss*.36);c=blend(c,(160,110,48),ridge*.28)
 else:
  c=blend((90,98,108),(237,237,222),.18+.52*bevel+.26*center)
  c=blend(c,(255,254,235),soft*.42+gloss*.37);c=blend(c,(122,105,72),ridge*.23)
 c=blend(c,(96,83,66),etch*.09*(.4+.6*n))
 return c
def spectral(u,v,tile):
 # Angularly advected nebula bands with luminous sheet-like ridges.
 x=2*u-1;y=2*v-1;r=math.hypot(x,y);a=math.atan2(y,x)
 n=field(u,v,tile*.31);w=(n-.5)*1.9
 flow=(u*2.4-v*3.7+w*.48+.28*math.sin(v*9+u*3))*math.tau
 stream=.5+.5*math.sin(flow);ridge=stream**8
 halo=stream**2.5
 cloud=sat((n-.26)*1.45)
 center=.65+.35*sat(1-r*.67)
 if tile==5:
  c=blend((2,10,24),(7,85,102),cloud*center)
  c=blend(c,(14,193,220),halo*.66);c=blend(c,(119,255,246),ridge*.80)
  c=blend(c,(225,255,255),ridge**3*.63)
 else:
  c=blend((5,5,25),(48,30,120),cloud*center)
  c=blend(c,(105,95,250),halo*.61);c=blend(c,(166,181,255),ridge*.78)
  c=blend(c,(235,228,255),ridge**3*.55)
 # occasional crisp points, not uniform noisy grain
 h=(int(u*(T-1))*73856093^int(v*(T-1))*19349663^tile*83492791)&0xffff
 if h%491==0:c=blend(c,(225,247,255),.55+((h>>5)&7)*.05)
 return c
for tile in (0,2,3,5,13):
 ox=(tile%4)*T;oy=(tile//4)*T
 for y in range(T):
  v=y/(T-1)
  for x in range(T):
   u=x/(T-1);i=y*T+x
   if tile in (0,3):c=plate(u,v,tile)
   elif tile in (5,13):c=spectral(u,v,tile)
   else:
    n=field(u,v,2.4);x2=2*u-1;y2=2*v-1
    sheen=math.exp(-((x2+.27+.22*y2)/.34)**2)*.25
    c=blend((5,5,11),(52,44,63),sat(.11+.55*n+sheen))
    h=heat[i];e=core[i]
    c=blend(c,(125,4,19),h*.95);c=blend(c,(247,24,28),h**3*.76)
    c=blend(c,(255,81,35),e*.96);c=blend(c,(255,221,143),e**4*.82)
   pos=(oy+y)*stride+1+(ox+x)*4
   buf[pos:pos+4]=bytes([max(0,min(255,int(k))) for k in c]+[255])
 print('Refined tile',tile,flush=True)
def chunk(k,v):return struct.pack('!I',len(v))+k+v+struct.pack('!I',zlib.crc32(k+v)&0xffffffff)
tmp=p.with_suffix('.refined.tmp');tmp.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!2I5B',W,H,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(buf,6))+chunk(b'IEND',b''));tmp.replace(p);print('Sculpt material pass complete',p.stat().st_size)
