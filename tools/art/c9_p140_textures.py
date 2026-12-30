"""Original seamless C9 pixel material textures, created procedurally at 64x64."""
from pathlib import Path
import math,random,json
import struct,zlib
ROOT=Path(__file__).resolve().parents[2]/'tools/height14400/p140/assets/everterra_next'
T=ROOT/'textures/block'; M=ROOT/'models/block'; B=ROOT/'blockstates'
for d in (T,M,B):d.mkdir(parents=True,exist_ok=True)
N=64
def clamp(v):return max(0,min(255,int(v)))
def png(path,pixels):
    def chunk(t,b):return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b)&0xffffffff)
    data=b''.join(b'\0'+bytes(v for row in pixels[y] for v in row) for y in range(N))
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',N,N,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(data,9))+chunk(b'IEND',b''))
class Canvas:
    def __init__(self):self.rows=[[(0,0,0)]*N for _ in range(N)]
    def set(self,x,y,c):self.rows[y][x]=tuple(c)
    def blend(self,x,y,c,t):
        t=max(0,min(1,t));self.rows[y][x]=tuple(clamp(a*(1-t)+b*t) for a,b in zip(self.rows[y][x],c))
    def line(self,points,c,w):
        for (ax,ay),(bx,by) in zip(points,points[1:]):
            vx=bx-ax;vy=by-ay;ss=vx*vx+vy*vy
            for y in range(max(0,int(min(ay,by)-w-2)),min(N,int(max(ay,by)+w+3))):
              for x in range(max(0,int(min(ax,bx)-w-2)),min(N,int(max(ax,bx)+w+3))):
                t=max(0,min(1,((x+.5-ax)*vx+(y+.5-ay)*vy)/max(ss,.001)))
                d=math.hypot(x+.5-ax-t*vx,y+.5-ay-t*vy)
                self.blend(x,y,c,w/2+.6-d)
    def circle(self,r,c,w):
        for y in range(N):
          for x in range(N):
            d=abs(math.hypot(x+.5-32,y+.5-32)-r)
            if d<w/2+.6:self.blend(x,y,c,w/2+.6-d)
def bark(name,base,light,vein,seed):
    rng=random.Random(seed);phase=[rng.random()*math.tau for _ in range(12)]
    im=Canvas()
    knots=[(rng.uniform(0,N),rng.uniform(0,N),rng.uniform(3,8)) for _ in range(7)]
    for y in range(N):
      for x in range(N):
        th=x/N*math.tau; ty=y/N*math.tau
        q=x+3.1*math.sin(ty+phase[0])+1.2*math.sin(ty*3+phase[1])+1.4*math.cos(th*2+ty*2)
        ridges=.53*math.sin(q*math.tau/8)+.25*math.sin(q*math.tau/4)+.18*math.cos(q*math.tau/16+phase[2])
        knot=0
        for kx,ky,r in knots:
          dx=min(abs(x-kx),N-abs(x-kx));dy=min(abs(y-ky),N-abs(y-ky))
          d=math.hypot(dx,dy*.4)
          if d<r*2:knot+=(1-d/(r*2))*.25*math.cos(d*2.2)
        fine=.1*math.sin(th*31+ty*2)+.07*math.cos(th*7-ty*11)+.07*(rng.random()-.5)
        bright=max(0,min(1,.42+ridges*.44+knot+fine))
        col=[base[i]*(1-bright)+light[i]*bright for i in range(3)]
        sap=abs(math.sin(q*math.tau/16+phase[4]+.22*math.sin(ty*2)))<.055
        if sap:
          blend=.35+.28*(1+math.sin(ty*3+th*2))/2
          col=[col[i]*(1-blend)+vein[i]*blend for i in range(3)]
        im.set(x,y,tuple(clamp(c) for c in col))
    png(T/(name+'.png'),im.rows)
def tile(name,base,metal,glow,seed,style):
    rng=random.Random(seed);im=Canvas()
    for y in range(N):
      for x in range(N):
        n=(rng.random()-.5)*9 + 4*math.sin(x*.5+y*.21)+3*math.cos(x*.14-y*.53)
        bevel=min(x,y,N-1-x,N-1-y)
        b=-18 if bevel<1 else 11 if bevel<=2 else -8 if bevel<=4 else 0
        im.set(x,y,tuple(clamp(v+n+b) for v in base))
    # Pixel-smooth inlaid geometry rendered at 4x; preserve defined tile border.
    def line(points,color,width=1):im.line(points,color,width)
    def box(a,b,c,d,color,width=1):line([(a,b),(c,b),(c,d),(a,d),(a,b)],color,width)
    def circle(r,color,width=1):im.circle(r,color,width)
    dark=tuple(clamp(v*.35) for v in metal); shine=tuple(clamp(v+.25*(255-v)) for v in metal)
    box(4,4,59,59,dark,2);box(6,6,57,57,metal,.9)
    for v in range(4):
      a=v*math.pi/2
      def rot(x,y):return (32+x*math.cos(a)-y*math.sin(a),32+x*math.sin(a)+y*math.cos(a))
      line([rot(-18,-25),rot(-18,-21),rot(-24,-21),rot(-24,-14)],shine,1)
      line([rot(-12,-24),rot(-6,-24),rot(-6,-20)],glow,.75)
      line([rot(-7,-17),rot(0,-24),rot(7,-17)],metal,.8)
    circle(20,dark,2.3);circle(18,metal,1);circle(15,glow,.5)
    if style=='seal':
      for k in range(8):
        a=k*math.tau/8
        line([(32+9*math.cos(a),32+9*math.sin(a)),(32+15*math.cos(a),32+15*math.sin(a))],metal,1)
      line([(32,20),(45,32),(32,44),(19,32),(32,20)],shine,1.2)
      circle(5,glow,1.2)
    else:
      for k in range(3):
        a=(k*math.tau/3)-math.pi/2
        line([(32,32),(32+13*math.cos(a),32+13*math.sin(a)),(32+8*math.cos(a+.55),32+8*math.sin(a+.55))],glow,1.2)
      circle(7,shine,1)
    png(T/(name+'.png'),im.rows)
def model(name):
    (M/(name+'.json')).write_text(json.dumps({'parent':'minecraft:block/cube_all','textures':{'all':'everterra_next:block/'+name}}),encoding='utf8')
    (B/(name+'.json')).write_text(json.dumps({'variants':{'':{'model':'everterra_next:block/'+name}}}),encoding='utf8')
bark('world_tree_bark',(35,25,28),(110,81,48),(182,143,65),41)
bark('nether_root_bark',(28,17,24),(103,49,39),(239,93,46),43)
bark('crown_bark',(16,29,42),(55,94,95),(65,209,188),73)
bark('living_sapwood',(38,37,26),(146,109,42),(239,194,87),77)
tile('celestial_seal',(25,31,44),(95,112,135),(94,200,217),1,'seal')
tile('root_vault',(29,36,41),(134,103,59),(101,221,185),2,'vault')
tile('yggdrasil_heart',(37,57,45),(181,137,63),(143,255,203),3,'vault')
tile('yggdrasil_aperture',(24,51,53),(88,133,126),(80,211,190),4,'vault')
tile('norn_sigil',(28,29,37),(181,132,58),(168,206,232),5,'seal')
for p in T.glob('*.png'):model(p.stem)
print('C9 P140 art staged',len(list(T.glob('*.png'))),'64px materials')