"""P415: hand-directed original material icons. Native pixel clusters, no imported assets."""
from pathlib import Path
import math,random,struct,zlib,json,hashlib,shutil,subprocess,argparse
ROOT=Path(__file__).resolve().parents[2]
ASSET=ROOT/'src/main/resources/assets/everterra_next'
OUT=ROOT/'build/art415-material';STAGE=OUT/'stage';BACK=OUT/'backup'
N=64;S=N/32
parser=argparse.ArgumentParser();parser.add_argument('--apply',action='store_true');args=parser.parse_args()
def col(h):return tuple(bytes.fromhex(h))+(255,)
def png(path,w,h,pix):
    path.parent.mkdir(parents=True,exist_ok=True)
    def ch(t,b):return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b)&0xffffffff)
    raw=b''.join(b'\0'+bytes(q for p in pix[y*w:(y+1)*w] for q in p) for y in range(h))
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',w,h,8,6,0,0,0))+ch(b'IDAT',zlib.compress(raw,9))+ch(b'IEND',b''))
R={
 'jade':'193f32 286c51 42976b 68c990 9be8b6 ebf9c7',
 'stone':'303344 4a4f58 69716e 999d87 c1c2a5 e7e4c5',
 'sky':'235265 298796 55c1c5 96e7ee d2fbf6 f3ffea',
 'violet':'3b245e 62439c 8774df b4afff dcecff fffff9',
 'storm':'503651 925a4c d29a40 f8ca55 ffe88c ffffdd',
 'copper':'624052 9d5848 dc784b f4a269 ffd69a fff4ca',
 'silver':'384968 587e9c 86bac3 b1e2df e2f8ef fffff7',
 'gold':'69452e aa6940 dba34c f7d878 fff0a4 ffffea',
 'bronze':'423648 72544d b18b5a d7b276 f5dab0 fff4d2',
 'void':'261f3f 45366e 7052ab 9b7adf c8b3ff e8edff',
 'aqua':'254b65 346e89 459caa 74ced0 adf0e8 eefff4',
 'red':'542b59 a44365 e76b75 ff9a93 ffc4ab fff7dc',
 'blue':'303f7d 485caa 608ddd 83b8ff c1dfff f5fcff',
 'soul':'295272 337d96 51b6c3 7ddad0 b5f3de f8ffea',
 'obsidian':'292338 39304c 524462 74688b a49abb dbd1ee',
 'wood':'67493b 9c684e c89163 e7b57c f6d59d fff0ca'
}
R={k:tuple(col(h) for h in v.split()) for k,v in R.items()}
def C(c):
    if isinstance(c,tuple):return c
    if ':' in c:
        k,i=c.split(':');return R[k][int(i)]
    return col(c)
class Art:
    def __init__(self):self.a=[(0,0,0,0)]*(N*N)
    def dot(self,x,y,c):
        x=int(x*S);y=int(y*S)
        if 0<=x<N and 0<=y<N: self.a[y*N+x]=C(c)
    def set(self,x,y,c):
        if 0<=x<N and 0<=y<N:self.a[y*N+x]=C(c)
    def poly(self,pts,c,gradient=0):
        ps=[(x*S,y*S) for x,y in pts]
        lx=max(0,int(min(x for x,y in ps)));hx=min(N,int(max(x for x,y in ps))+1)
        ly=max(0,int(min(y for x,y in ps)));hy=min(N,int(max(y for x,y in ps))+1)
        for y in range(ly,hy):
            for x in range(lx,hx):
                inside=False
                for (x0,y0),(x1,y1) in zip(ps,ps[1:]+ps[:1]):
                    if (y0>y+.5)!=(y1>y+.5) and x+.5<(x1-x0)*(y+.5-y0)/(y1-y0)+x0:inside=not inside
                if inside:
                    value=c
                    if gradient and isinstance(c,str) and ':' in c:
                        k,i=c.split(':'); t=((x-lx)*.7+(y-ly)*1.1)/max(1,.7*(hx-lx)+1.1*(hy-ly))
                        value=f'{k}:{max(0,min(5,int(i)+int((.54-t)*gradient*3)))}'
                    self.set(x,y,value)
    def ell(self,cx,cy,rx,ry,c,light=False):
        for y in range(max(0,int((cy-ry)*S)),min(N,int((cy+ry)*S)+1)):
            for x in range(max(0,int((cx-rx)*S)),min(N,int((cx+rx)*S)+1)):
                u=(x+.5-cx*S)/(rx*S);v=(y+.5-cy*S)/(ry*S)
                if u*u+v*v<=1:
                    shade=c
                    if light:
                        k,i=c.split(':');i=int(i);value=(max(0,1-((u+.37)**2+(v+.42)**2)*.95))
                        shade=f'{k}:{max(0,min(5,int(i+3*value-.7)))}'
                    self.set(x,y,shade)
    def line(self,x,y,u,v,c,w=.7):
        x,y,u,v=map(lambda n:round(n*S),(x,y,u,v));dx=abs(u-x);dy=-abs(v-y);sx=1 if x<u else -1;sy=1 if y<v else -1;e=dx+dy;w=max(1,round(w*S))
        while True:
            for j in range(w):
                for i in range(w):self.set(x+i-(w-1)//2,y+j-(w-1)//2,c)
            if (x,y)==(u,v):break
            e2=e*2
            if e2>=dy:e+=dy;x+=sx
            if e2<=dx:e+=dx;y+=sy
    def path(self,p,c,w=.7):
        for a,b in zip(p,p[1:]):self.line(*a,*b,c,w)
    def rect(self,x,y,w,h,c):self.poly([(x,y),(x+w,y),(x+w,y+h),(x,y+h)],c)
    def sparkle(self,x,y,c):
        self.dot(x,y,c);self.line(x-.7,y,x+.7,y,c,.6);self.line(x,y-.7,x,y+.7,c,.6)
    def fringe(self,c):
        old=self.a[:]
        for y in range(N):
            for x in range(N):
                if not old[y*N+x][3] and any(0<=x+i<N and 0<=y+j<N and old[(y+j)*N+x+i][3] for i,j in ((1,0),(-1,0),(0,1),(0,-1))):self.set(x,y,c)
    def facet(self,pts,pal,hub):
        self.poly(pts,pal+':2',1)
        for i,(a,b) in enumerate(zip(pts,pts[1:]+pts[:1])):
            t=(a[0]+b[0])/2+(a[1]+b[1])/2
            hx,hy=hub
            lum=4 if t<hx+hy-3 else 3 if t<hx+hy else 1 if t>hx+hy+5 else 2
            self.poly([a,b,hub],f'{pal}:{lum}',1)
        self.path([pts[-1],pts[0],pts[1],hub],pal+':5',.6)
    def shard(self,tip,base,w,pal,twist=0):
        x,y=tip;u,v=base;dx=u-x;dy=v-y;d=math.hypot(dx,dy);px=-dy/d*w/2;py=dx/d*w/2
        a=(x,y);b=(x+dx*.35+px,y+dy*.35+py);c=(u+px*.75,v+py*.75);e=(u-px*.7,v-py*.7);f=(x+dx*.42-px,y+dy*.42-py);m=(x+dx*.5+px*.12,y+dy*.5+py*.12)
        self.poly([a,b,c,(u,v),e,f],pal+':1');self.poly([a,b,c,(u,v),m],pal+':3',1);self.poly([a,m,(u,v),e,f],pal+':2',1);self.poly([a,b,m],pal+':5');self.path([a,m,(u,v)],pal+':4',.6)
        self.path([a,b,c],pal+':5',.55)
def raw():
 a=Art()
 a.poly([(3,17),(6,9),(11,5),(17,7),(22,4),(27,9),(30,17),(27,23),(23,28),(11,29),(4,24)],'stone:0')
 a.poly([(5,16),(7,10),(12,6),(17,8),(21,5),(26,10),(26,15),(18,18),(11,16),(8,21)],'stone:3',2)
 a.poly([(4,18),(9,21),(18,18),(27,15),(28,21),(23,26),(12,27),(5,23)],'stone:1',1)
 a.poly([(9,8),(13,6),(17,9),(15,14),(11,17),(8,14)],'jade:2');a.poly([(9,8),(13,6),(14,10),(10,13)],'jade:4',1)
 a.poly([(18,9),(22,6),(26,10),(25,15),(21,17),(18,14)],'jade:3',1);a.path([(18,11),(22,8),(25,10)],'jade:5',.8);a.path([(16,11),(16,15),(11,19),(13,22),(12,27)],'jade:0',1.4);a.path([(16,11),(16,15),(11,19),(13,22),(12,27)],'jade:3',.75)
 a.poly([(20,18),(25,16),(27,20),(22,25),(19,23)],'jade:2',1);a.path([(21,18),(24,18),(25,20)],'jade:4')
 for x,y,c in [(7,14,'stone:5'),(7,21,'stone:3'),(10,25,'stone:2'),(17,25,'jade:3'),(17,17,'stone:5'),(27,12,'stone:5'),(7,10,'stone:4')]:a.line(x,y,x+1.3,y-.3,c,.7)
 return a,'stone:0'
def polish():
 a=Art();p=[(5,10),(14,4),(24,5),(29,12),(26,22),(17,28),(8,25),(3,19)]
 a.poly(p,'jade:0');a.poly([(5,10),(14,4),(24,5),(29,12),(24,16),(12,17),(7,14)],'jade:3',2);a.poly([(7,14),(12,17),(24,16),(29,12),(26,22),(17,28),(8,25),(3,19)],'jade:1',2)
 a.poly([(8,11),(15,6),(23,7),(26,12),(22,14),(12,15)],'jade:4',1);a.poly([(4,19),(8,23),(17,25),(24,21),(22,17),(12,19)],'jade:2',1)
 a.path([(5,10),(14,4),(24,5),(29,12)],'jade:5',.8);a.path([(8,11),(15,6),(23,7)],'jade:5',1.1);a.path([(5,19),(9,23),(17,25),(24,21)],'jade:3',.7)
 a.path([(10,11),(14,9),(18,10),(21,8)],'jade:2',.6);a.path([(14,17),(17,20),(23,20)],'jade:4',.7)
 a.sparkle(16,7,'jade:5');return a,'jade:0'
def storm():
 a=Art()
 # dark fractured fulgurite with sharp gold lightning running along diagonal
 a.poly([(5,26),(4,19),(10,14),(8,10),(18,3),(24,2),(29,7),(23,13),(28,15),(22,21),(15,23),(13,29)],'violet:0')
 a.poly([(5,26),(4,19),(10,14),(13,15),(11,21),(15,23),(13,29)],'violet:2',1)
 a.poly([(8,10),(18,3),(24,2),(29,7),(23,13),(17,12),(13,15)],'violet:3',1)
 a.poly([(16,13),(23,13),(28,15),(22,21),(15,23),(18,18)],'violet:1',1)
 a.poly([(24,3),(13,13),(18,14),(9,24),(21,17),(17,16),(27,7)],'storm:3',2)
 a.path([(24,3),(15,12),(20,13),(12,22)],'storm:5',1.2)
 a.path([(8,18),(9,16),(13,15)],'storm:4',.8);a.path([(22,19),(24,17),(26,17)],'storm:4',.7)
 a.path([(8,10),(18,3),(24,2)],'violet:4',.85);a.sparkle(20,8,'storm:5');return a,'violet:0'
def cloud():
 a=Art()
 # sea-foam reflective translucent shard, grouping blade and gently curved smaller points
 a.shard((19,2),(16,25),10,'sky');a.shard((7,7),(13,25),8,'sky');a.shard((29,9),(19,27),7,'sky')
 a.poly([(9,24),(14,23),(18,25),(22,24),(19,29),(13,29)],'sky:1',1)
 a.path([(7,7),(9,15),(13,25)],'sky:5',.8);a.path([(19,2),(18,12),(17,22)],'sky:5',.8)
 a.path([(23,15),(22,19),(21,21)],'sky:4',.7)
 a.sparkle(16,10,'sky:5');return a,'sky:0'
def aether():
 a=Art()
 a.shard((17,2),(12,26),13,'violet');a.shard((4,9),(11,28),9,'violet');a.shard((29,10),(20,27),10,'violet')
 a.poly([(6,23),(12,23),(17,26),(22,23),(24,27),(20,30),(10,29)],'violet:1',1);a.path([(7,23),(12,23),(17,26),(22,23)],'violet:4')
 a.path([(17,2),(15,12),(14,18)],'silver:5',1.2);a.path([(29,10),(24,17),(20,23)],'violet:5',.7);a.sparkle(15,8,'silver:5');return a,'violet:0'
def copper():
 a=Art()
 # Multiple granular copper nuggets not cut gems: overlapping irregular sinter ore clumps.
 for cx,cy,w,h in [(10,10,8,6),(20,8,7,6),(24,16,7,7),(8,20,7,7),(18,22,12,9)]:
  p=[(cx-w*.5,cy-h*.15),(cx-w*.35,cy-h*.5),(cx+w*.16,cy-h*.42),(cx+w*.5,cy-h*.08),(cx+w*.35,cy+h*.38),(cx-w*.15,cy+h*.5),(cx-w*.46,cy+h*.22)]
  a.poly(p,'copper:0');a.poly([p[0],p[1],p[2],p[3],(cx,cy),p[-1]],'copper:3',2);a.poly([(cx,cy),p[3],p[4],p[5],p[6]],'copper:1',1)
  a.path([p[1],p[2],p[3]],'copper:4',.8)
  a.path([(cx-.7,cy+.45),(cx+.6,cy-.5),(cx+1.7,cy)],'copper:5',.55)
 for x,y in [(4,15),(14,4),(27,22),(24,25),(6,27),(29,13)]:a.ell(x,y,.8,1,'copper:3')
 a.path([(19,18),(20,20),(22,20)],'sky:2',.9);return a,'copper:0'
def ingot():
 a=Art()
 a.poly([(3,15),(9,9),(23,5),(29,10),(30,17),(23,24),(9,28),(3,23)],'silver:0')
 a.poly([(3,15),(9,9),(23,5),(29,10),(23,17),(8,21)],'silver:3',2)
 a.poly([(8,21),(23,17),(23,24),(9,28),(3,23),(3,15)],'silver:1',1)
 a.poly([(23,17),(29,10),(30,17),(23,24)],'silver:2',1)
 a.poly([(7,14),(11,10),(23,7),(26,10),(22,14),(10,18)],'silver:4',2)
 a.path([(3,15),(9,9),(23,5),(29,10),(23,17),(8,21)],'silver:5',1)
 a.path([(8,22),(23,18),(27,14)],'silver:2',.65)
 a.path([(12,13),(15,11),(20,10)],'blue:2',.75);a.path([(14,14),(20,12),(22,11)],'silver:5',.7)
 a.sparkle(10,10,'silver:5');return a,'silver:0'
def ichor():
 a=Art()
 # Short golden fluid ampoule, angled shoulder and translucent glass, brass cork
 a.poly([(13,3),(20,3),(21,6),(20,9),(23,12),(27,20),(25,26),(21,29),(9,28),(5,24),(4,20),(9,12),(13,8)],'gold:0')
 a.poly([(14,8),(19,8),(19,10),(23,14),(25,20),(24,25),(21,27),(10,27),(7,24),(6,20),(10,14),(14,10)],'silver:2',1)
 a.poly([(7,20),(9,15),(13,16),(16,17),(22,16),(25,20),(23,25),(20,26),(10,26)],'gold:2',2)
 a.poly([(7,20),(10,17),(16,18),(21,17),(24,20),(22,22),(16,23),(10,22)],'gold:3',2)
 a.ell(11,19,2,2,'gold:4',True);a.path([(8,24),(10,26),(20,26),(23,24)],'gold:1',.75)
 a.rect(13,4,7,3,'bronze:2');a.line(13,4,20,4,'gold:4',1);a.line(14,7,19,7,'bronze:0',.8)
 a.path([(14,9),(11,14),(8,19),(9,22)],'silver:5',1);a.path([(24,20),(23,24),(20,26)],'silver:3',.7)
 a.sparkle(12,16,'gold:5');a.dot(12,20,'gold:5');a.dot(18,23,'gold:4');return a,'gold:0'
def alloy():
 a=Art()
 # Massive angular black bronze plate, visibly distinct from silver ingot
 a.poly([(4,11),(11,5),(24,4),(29,8),(29,20),(22,26),(8,29),(3,23)],'bronze:0')
 a.poly([(4,11),(11,5),(24,4),(29,8),(24,15),(11,18),(5,16)],'bronze:3',2)
 a.poly([(5,16),(11,18),(24,15),(24,22),(22,26),(8,29),(3,23)],'bronze:1',1)
 a.poly([(24,15),(29,8),(29,20),(24,22)],'bronze:2',1)
 a.poly([(7,11),(12,7),(22,6),(25,8),(21,12),(10,15)],'obsidian:1',1)
 a.path([(7,11),(12,7),(22,6),(25,8)],'bronze:4',1)
 a.path([(4,11),(5,16),(11,18),(24,15),(29,8)],'bronze:4',.9)
 a.path([(10,21),(21,18),(24,20)],'bronze:3',.7)
 a.path([(11,11),(14,9),(16,9),(17,11),(19,9),(22,8)],'blue:3',.9)
 a.sparkle(12,7,'bronze:5');return a,'bronze:0'
def clock():
 a=Art()
 # Broken clockwork gear arc with teeth, central visible hole, irregular fracture
 cx,cy=16,16
 pts=[]
 for i in range(42):
  t=math.radians(-130+i*(270/41));r=12.6 if i%4 in (1,2) else 10.8;pts.append((cx+r*math.cos(t),cy+r*math.sin(t)))
 inn=[(cx+6.5*math.cos(math.radians(140-i*270/24)),cy+6.5*math.sin(math.radians(140-i*270/24))) for i in range(25)]
 a.poly(pts+inn,'bronze:0')
 pts2=[(cx+(x-cx)*.91,cy+(y-cy)*.91-1) for x,y in pts];inn2=[(cx+(x-cx)*1.12,cy+(y-cy)*1.12-1) for x,y in inn]
 a.poly(pts2+inn2,'gold:2',2)
 a.path(pts2,'gold:4',.8)
 a.path(inn2,'bronze:1',.9)
 for t in (-110,-60,-10,45,95):
  t=math.radians(t);x=cx+9*math.cos(t);y=cy+9*math.sin(t)
  a.ell(x,y,.9,.9,'obsidian:1');a.dot(x-.4,y-.4,'gold:5')
 a.path([(11,5),(14,10),(17,6)],'sky:4',1);a.path([(9,24),(12,22),(15,25)],'sky:3',.75);a.sparkle(20,6,'gold:5')
 return a,'bronze:0'
def origin():
 a=Art()
 p=[(7,4),(24,2),(29,9),(24,15),(27,24),(14,30),(4,23),(8,16),(3,10)]
 a.poly(p,'obsidian:0');a.facet([(7,4),(24,2),(29,9),(24,15),(27,24),(14,30),(4,23),(8,16),(3,10)],'obsidian',(16,14))
 a.poly([(7,4),(24,2),(15,9),(8,16),(3,10)],'void:3',2);a.poly([(15,9),(24,2),(29,9),(24,15),(16,14)],'violet:2',2)
 a.poly([(16,14),(24,15),(27,24),(14,30),(19,20)],'void:1',1)
 a.path([(7,4),(24,2),(29,9),(24,15)],'violet:5',.9)
 a.path([(3,10),(8,16),(15,9),(16,14),(19,20),(14,30)],'sky:3',.8)
 a.path([(8,8),(12,7),(15,9)],'violet:4',.8);a.path([(20,20),(24,22),(24,15)],'violet:3',.8)
 for x,y in [(11,12),(21,7),(22,23),(9,22)]:a.sparkle(x,y,'violet:5')
 return a,'obsidian:0'
def star():
 a=Art()
 # asymmetric imploding orange-gold stellar corpse, torn rings, dark singularity
 cx,cy=16,16;pts=[]
 for i in range(20):
  t=math.tau*i/20-.34;r=[13,7,9,5,12,7,10,6,12,6,13,8,11,6,9,5,13,7,10,6][i];pts.append((cx+r*math.cos(t),cy+r*math.sin(t)))
 a.poly(pts,'storm:0');a.poly([(cx+(x-cx)*.9,cy+(y-cy)*.9) for x,y in pts],'storm:2',1)
 a.ell(cx,cy,9.7,9.7,'storm:3',True);a.ell(cx,cy,6.4,6.1,'storm:1');a.ell(cx,cy,4.6,4.6,'obsidian:0')
 a.path([(7,19),(8,11),(13,7),(20,7),(24,12)],'storm:5',1.1)
 a.path([(24,13),(22,22),(17,25),(9,22)],'red:3',1.15);a.path([(9,19),(11,10),(17,9)],'storm:4',.7)
 a.path([(19,11),(21,15),(18,20),(13,21)],'storm:5',.85)
 a.sparkle(11,10,'storm:5');a.sparkle(22,20,'storm:5');return a,'storm:0'
def titan():
 a=Art()
 # Chronal mechanical heart: two heavy bronze shells embrangle a rebounding hourglass.
 p=[(3,11),(8,5),(14,4),(16,8),(20,3),(27,6),(30,13),(27,21),(21,28),(16,30),(10,26),(4,21)]
 a.poly(p,'bronze:0');a.poly([(3,11),(8,5),(14,4),(16,8),(14,14),(10,17),(4,14)],'bronze:3',2)
 a.poly([(20,3),(27,6),(30,13),(25,16),(20,13),(17,9)],'gold:2',2)
 a.poly([(4,14),(10,17),(14,14),(16,18),(16,30),(10,26),(4,21)],'bronze:1',1)
 a.poly([(20,13),(25,16),(30,13),(27,21),(21,28),(16,30),(16,18)],'bronze:2',1)
 a.path([(3,11),(8,5),(14,4),(16,8)],'gold:4',.9);a.path([(20,3),(27,6),(30,13)],'gold:4',.8)
 a.poly([(11,10),(21,10),(20,14),(17,17),(20,21),(21,25),(11,25),(12,21),(15,17),(12,14)],'obsidian:0')
 a.rect(10,9,12,2,'gold:3');a.rect(10,24,12,2,'gold:3');a.line(11,9,21,9,'gold:5',.8);a.line(11,24,21,24,'gold:4',.7)
 a.poly([(12,11),(20,11),(19,14),(16,16),(13,14)],'sky:3',1);a.poly([(16,18),(19,21),(20,23),(12,23),(13,21)],'sky:4',1);a.path([(12,11),(13,14),(16,17),(13,21),(12,23)],'sky:5',.7)
 a.ell(16,17,.7,.7,'sky:5');a.sparkle(9,8,'gold:5');return a,'bronze:0'
def chaos():
 a=Art()
 # tilted primordial fissure / black cosmic crystal with asymmetrical violet and crimson edges
 p=[(5,5),(12,3),(18,7),(25,2),(28,9),(25,14),(31,19),(24,22),(22,29),(17,27),(11,30),(8,22),(2,20),(7,13)]
 a.poly(p,'void:0');a.poly([(5,5),(12,3),(18,7),(12,12),(7,13)],'violet:2',1)
 a.poly([(18,7),(25,2),(28,9),(25,14),(21,12)],'red:2',1)
 a.poly([(2,20),(7,13),(12,12),(11,19),(8,22)],'blue:2',1);a.poly([(25,14),(31,19),(24,22),(22,29),(17,27),(20,21)],'void:2',1)
 a.poly([(8,22),(11,19),(14,22),(17,27),(11,30)],'violet:2',1)
 a.ell(17,16,8.8,9,'void:3');a.ell(17,16,6.6,6.6,'obsidian:0');a.ell(17.5,16.3,4.8,4.8,'261a35')
 a.path([(4,19),(9,15),(11,10),(12,5)],'blue:4',1.1);a.path([(25,3),(21,8),(23,12),(27,17),(22,21)],'red:4',1)
 a.path([(10,29),(13,24),(19,24),(22,29)],'violet:4',.9)
 a.path([(12,11),(15,8),(20,9),(25,14)],'blue:5',.85);a.path([(25,17),(23,22),(19,24)],'red:4',.9)
 a.path([(10,19),(12,22),(16,24)],'violet:5',.65)
 for x,y in [(8,9),(11,18),(20,10),(23,19),(17,25)]:a.sparkle(x,y,'violet:5')
 return a,'void:0'
def thunder():
 a=Art()
 p=[(3,11),(7,5),(13,4),(16,9),(20,3),(26,4),(30,10),(28,18),(23,23),(16,30),(9,25),(4,20)]
 a.facet(p,'blue',(16,16));a.poly([(3,11),(7,5),(13,4),(16,9),(13,13),(7,15)],'blue:4',2)
 a.poly([(20,3),(26,4),(30,10),(28,18),(21,19),(16,15)],'violet:3',2)
 a.poly([(8,15),(13,13),(16,15),(14,21),(9,25),(4,20)],'blue:2',1)
 a.poly([(16,15),(21,19),(28,18),(23,23),(16,30),(14,21)],'blue:1',1)
 a.poly([(20,4),(9,15),(15,16),(10,27),(25,14),(18,13)],'storm:3',1)
 a.path([(20,4),(12,14),(17,15),(11,25)],'storm:5',1.4)
 a.path([(7,5),(13,4),(16,9)],'blue:5',.8);a.path([(20,3),(26,4),(30,10)],'violet:5',.8);a.sparkle(21,11,'storm:5')
 return a,'blue:0'
def pearl():
 a=Art()
 # Caged ocean pearl: asymmetrical rising wave in sea bronze, opalescent round nucleus
 a.ell(16,15,10,10,'aqua:0');a.ell(16,15,9.2,9.2,'aqua:1',True)
 a.ell(12.5,11,4.6,3.8,'aqua:3',True);a.ell(11.7,10,1.5,1.3,'aqua:5')
 a.path([(7,19),(11,22),(18,24),(25,19),(25,12)],'aqua:4',1)
 a.poly([(3,25),(5,20),(3,14),(6,8),(9,5),(8,14),(12,21),(17,24),(20,22),(24,16),(27,14),(29,17),(28,24),(23,28),(12,30),(5,28)],'bronze:0')
 a.poly([(4,24),(7,21),(5,14),(7,9),(7,15),(12,22),(17,26),(20,24),(24,18),(28,16),(27,23),(23,26),(12,28),(6,27)],'gold:2',1)
 a.path([(7,9),(5,14),(7,21),(12,26),(17,26),(22,23),(27,17)],'gold:4',1)
 a.path([(6,26),(12,28),(23,26),(27,23)],'bronze:2',.75)
 a.poly([(11,27),(15,24),(20,25),(18,28),(14,29)],'sky:3',1);a.sparkle(11,10,'aqua:5')
 return a,'aqua:0'
def soul():
 a=Art()
 p=[(4,26),(2,20),(7,16),(6,11),(11,14),(13,7),(18,3),(19,10),(24,5),(25,13),(30,16),(28,22),(24,26),(20,29),(11,30)]
 a.poly(p,'void:0');a.poly([(4,25),(4,20),(9,16),(8,13),(11,16),(13,9),(17,5),(17,14),(22,12),(24,7),(24,16),(28,17),(26,22),(22,26),(18,28),(11,29)],'soul:1',1)
 a.poly([(7,24),(7,20),(12,16),(12,21),(16,11),(21,16),(21,20),(25,17),(24,23),(19,27),(12,27)],'soul:3',2)
 a.poly([(12,26),(10,22),(14,18),(16,14),(19,18),(22,21),(20,25),(17,27)],'soul:4',1)
 a.ell(14,21,1.45,2.0,'void:0');a.ell(19,21,1.45,2,'void:0');a.ell(16.5,24,1.7,1,'soul:0')
 a.path([(3,20),(7,16),(6,11)],'violet:3',1);a.path([(13,7),(18,3),(17,11)],'soul:5',1);a.sparkle(18,10,'soul:5');a.path([(23,10),(25,13),(28,16)],'violet:4',.75)
 return a,'void:0'
def crown():
 a=Art()
 # true tilted gold crown with open arches and gem sockets. Not a flat tiara.
 p=[(3,11),(8,14),(8,5),(13,9),(16,2),(20,9),(23,5),(24,14),(29,10),(27,23),(24,27),(14,30),(7,27),(5,23)]
 a.poly(p,'bronze:0');a.poly([(4,12),(9,15),(9,7),(13,11),(16,4),(20,11),(23,7),(24,15),(27,12),(25,21),(8,24)],'gold:2',2)
 a.poly([(8,24),(25,21),(24,27),(14,30),(7,27)],'gold:1',2)
 a.path([(4,12),(9,15),(9,7),(13,11),(16,4),(20,11),(23,7),(24,15),(27,12)],'gold:4',1)
 a.path([(8,24),(14,26),(24,23),(26,20)],'gold:4',1.05)
 a.poly([(9,15),(13,11),(15,15),(12,20),(9,20)],'bronze:1');a.poly([(21,14),(23,10),(24,17),(22,20),(19,20)],'bronze:1')
 a.poly([(12,15),(20,14),(21,17),(19,21),(14,23),(11,20)],'bronze:0')
 a.facet([(12,15),(20,14),(19,18),(21,20),(15,22),(13,19)],'sky',(16,18));a.path([(12,15),(20,14),(17,18),(15,22)],'sky:5',.8)
 for x,y in [(8,23),(23,22),(15,26)]:a.ell(x,y,1.1,1.1,'gold:4')
 a.sparkle(16,4,'gold:5');a.sparkle(8,7,'gold:5');return a,'bronze:0'
SPECS=[('raw_nephrite',raw),('polished_nephrite',polish),('stormshard',storm),('cloudjade_shard',cloud),('aether_crystal',aether),('copper_concentrate',copper),('adamant_ingot',ingot),('divine_ichor',ichor),('titan_alloy',alloy),('clockwork_shard',clock),('origin_glass',origin),('collapsed_star',star),('titan_heart',titan),('chaos_core',chaos),('thunderheart',thunder),('abyssal_pearl',pearl),('stygian_soul',soul),('crown_of_eternity',crown)]
def pack(mask):
 active={};out=[]
 for y in range(N):
  runs=[];on=False
  for x in range(N+1):
   v=x<N and mask[y*N+x][3]>0
   if v and not on:st=x;on=True
   if not v and on:runs.append((st,x));on=False
  for k in list(active):
   if k not in runs:out.append((k[0],active.pop(k),k[1],y))
  for k in runs:active.setdefault(k,y)
 for k,b in active.items():out.append((k[0],b,k[1],N))
 return out
written=[];previews=[];info=[]
def stage(path,data):
 dest=STAGE/path.relative_to(ROOT);dest.parent.mkdir(parents=True,exist_ok=True);dest.write_bytes(data);written.append((path,dest))
def put_png(path,w,h,pixels):
 dest=STAGE/path.relative_to(ROOT);png(dest,w,h,pixels);written.append((path,dest));return dest
for name,fn in SPECS:
 a,edge=fn();a.fringe(edge)
 tex=ASSET/'textures/item/p132'/f'{name}.png'
 dst=put_png(tex,N,N,a.a);backup=BACK/tex.relative_to(ROOT);previews.append((name,backup if backup.exists() else tex,dst))
 model=ASSET/'models/item/p132'/f'{name}_relief.json'
 boxes=pack(a.a)
 if model.exists():
  old=json.loads(model.read_text());depth=old['elements'][0]['to'][2]-old['elements'][0]['from'][2];elems=[]
  for x0,y0,x1,y1 in boxes:
   uv=[x0*16/N,y0*16/N,x1*16/N,y1*16/N];side={'texture':'#side','uv':[0,0,16,16]}
   elems.append({'from':[x0*16/N,(N-y1)*16/N,8-depth/2],'to':[x1*16/N,(N-y0)*16/N,8+depth/2],'faces':{'north':{'texture':'#front','uv':uv},'south':{'texture':'#front','uv':uv},'up':side,'down':side,'east':side,'west':side}})
  assert len(elems)<145,(name,len(elems))
  old['elements']=elems;stage(model,(json.dumps(old,indent=2)+'\n').encode())
  pal=C(edge);base=[p for p in a.a if p[3] and 45<sum(p[:3])/3<180];shade=sorted(base,key=lambda p:sum(p[:3]))[len(base)//2]
  brighter=tuple(min(255,round(c*1.3+6)) for c in shade[:3])+(255,)
  dark=tuple(round(c*.68) for c in shade[:3])+(255,)
  side_pixels=[brighter if y<2 else shade if y<6 else dark for y in range(8) for x in range(8)]
  put_png(ASSET/'textures/item/p132'/f'{name}_side.png',8,8,side_pixels)
 info.append(dict(id=name,size=N,alphaPixels=sum(p[3]>0 for p in a.a),boxes=len(boxes) if model.exists() else 0))
# contact sheet actual 64 -> 96 nearest full comparison, lower strip at 16px GUI-like size.
def decode(p,n):
 return subprocess.check_output(['ffmpeg','-v','error','-i',str(p),'-vf',f'scale={n}:{n}:flags=area' if n==16 else f'scale={n}:{n}:flags=neighbor','-frames:v','1','-threads','1','-pix_fmt','rgba','-f','rawvideo','-'])
W,H=6*200,3*138
pix=[(45,49,58,255)]*(W*H)
def blit(raw,n,x,y):
 for j in range(n):
  for i in range(n):
   px=tuple(raw[(j*n+i)*4:(j*n+i)*4+4]);a=px[3]
   if a:
    k=(y+j)*W+x+i;bg=pix[k];pix[k]=tuple((px[c]*a+bg[c]*(255-a))//255 for c in range(3))+(255,)
for i,(name,old,new) in enumerate(previews):
 x=(i%6)*200;y=(i//6)*138
 for v,p in enumerate((old,new)):
  blit(decode(p,88),88,x+5+96*v,y+4);blit(decode(p,16),16,x+41+96*v,y+107)
  for yy in range(y+98,y+100):
   for xx in range(x+9+96*v,x+86+96*v):pix[yy*W+xx]=((160,102,88,255) if v==0 else (90,179,157,255))
png(OUT/'compare.png',W,H,pix)
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
manifest=[]
for p,d in written:
 old=BACK/p.relative_to(ROOT)
 manifest.append(dict(path=p.relative_to(ROOT).as_posix(),sha256Before=digest(old if old.exists() else p),sha256After=digest(d)))
(OUT/'manifest.json').write_text(json.dumps(manifest,indent=2)+'\n')
(OUT/'review.json').write_text(json.dumps(info,indent=2)+'\n')
(OUT/'order.txt').write_text('\n'.join(n for n,_ in SPECS)+'\n')
if args.apply:
 for p,d in written:
  old=BACK/p.relative_to(ROOT);old.parent.mkdir(parents=True,exist_ok=True)
  if not old.exists():shutil.copy2(p,old)
  shutil.copy2(d,p)
print('P415 materials:', len(SPECS),'icons;',len(written),'files; max exact relief boxes',max(i['boxes'] for i in info),'applied',args.apply)
