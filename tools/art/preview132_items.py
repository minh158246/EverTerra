"""Preview132 original Minecraft-style inventory icon family.
New pixel-art textures; context-select inventory relief only; existing worn/active models unchanged.
Python stdlib, no external art. --stage for review, --apply after approval by integrator."""
from pathlib import Path
import math,struct,zlib,json,hashlib,sys,argparse,shutil
R=Path.cwd();A=R/'src/main/resources/assets/everterra_next';O=R/'build/preview132-item-art';S=O/'assets/everterra_next'
P=argparse.ArgumentParser();P.add_argument('--apply',action='store_true');args=P.parse_args()
N=32
def co(s):return tuple(int(s[i:i+2],16) for i in (0,2,4))+(255,)
def pal(s):return tuple(co(t) for t in s.split())
def png(path,w,h,pixels):
 path.parent.mkdir(parents=True,exist_ok=True)
 def chunk(t,b):return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b)&0xffffffff)
 data=b''.join(b'\0'+bytes(q for px in pixels[y*w:(y+1)*w] for q in px) for y in range(h))
 path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(data,9))+chunk(b'IEND',b''))
class Art:
 def __init__(self,p):self.p=p;self.pix=[(0,0,0,0)]*(N*N)
 def dot(self,x,y,c):
  x=int(x);y=int(y)
  if 0<=x<N and 0<=y<N:self.pix[y*N+x]=self.p[c] if isinstance(c,int) else c
 def rect(self,x0,y0,x1,y1,c):
  for y in range(y0,y1+1):
   for x in range(x0,x1+1):self.dot(x,y,c)
 def poly(self,pts,c):
  for y in range(max(0,min(y for x,y in pts)),min(N,max(y for x,y in pts)+1)):
   for x in range(max(0,min(x for x,y in pts)),min(N,max(x for x,y in pts)+1)):
    inside=False
    for (x1,y1),(x2,y2) in zip(pts,pts[1:]+pts[:1]):
     if (y1>y+.5)!=(y2>y+.5) and x+.5<(x2-x1)*(y+.5-y1)/(y2-y1)+x1:inside=not inside
    if inside:self.dot(x,y,c)
 def line(self,x,y,u,v,c,w=1):
  dx=abs(u-x);dy=-abs(v-y);sx=1 if x<u else -1;sy=1 if y<v else -1;err=dx+dy
  while True:
   for j in range(w):
    for i in range(w):self.dot(x+i-(w-1)//2,y+j-(w-1)//2,c)
   if x==u and y==v:break
   e=2*err
   if e>=dy:err+=dy;x+=sx
   if e<=dx:err+=dx;y+=sy
 def path(self,pts,c,w=1):
  for a,b in zip(pts,pts[1:]):self.line(*a,*b,c,w)
 def ellipse(self,cx,cy,rx,ry,c):
  for y in range(max(0,int(cy-ry)-1),min(N,int(cy+ry)+2)):
   for x in range(max(0,int(cx-rx)-1),min(N,int(cx+rx)+2)):
    if ((x+.5-cx)/rx)**2+((y+.5-cy)/ry)**2<=1:self.dot(x,y,c)
 def outline(self):
  old=self.pix[:]
  for y in range(N):
   for x in range(N):
    if old[y*N+x][3]==0 and any(0<=x+i<N and 0<=y+j<N and old[(y+j)*N+x+i][3] for i,j in [(1,0),(-1,0),(0,1),(0,-1)]):self.dot(x,y,0)
 def spark(self,x,y):self.dot(x,y,4);self.dot(x-1,y,3);self.dot(x,y-1,3)
 def gem(self,cx,cy,w,h):
  pts=[(cx,cy-h//2),(cx+w//2,cy-h//5),(cx+w//2-1,cy+h//4),(cx,cy+h//2),(cx-w//2,cy+h//5),(cx-w//2+1,cy-h//5)]
  self.poly(pts,1);self.poly([pts[0],pts[1],(cx+1,cy-1),pts[5]],3);self.poly([pts[5],(cx+1,cy-1),pts[3],pts[4]],2);self.poly([pts[1],pts[2],pts[3],(cx+1,cy-1)],1)
  self.path([pts[5],pts[0],(cx+1,cy-1),pts[3]],4);self.line(cx-w//3,cy-1,cx-1,cy-3,3)
 def glyph(self,key,cx=16,cy=15,col=4,shadow=0):
  # Compact emblem shapes, recognizable at 16 GUI pixels; each actual deity gets its own mark.
  P=lambda pts,col=col,w=1:self.path([(cx+x,cy+y) for x,y in pts],col,w)
  D=lambda x,y,c=col:self.dot(cx+x,cy+y,c)
  E=lambda x,y,rx,ry,c=col:self.ellipse(cx+x,cy+y,rx,ry,c)
  if key=='lightning':self.poly([(cx+1,cy-7),(cx-5,cy+1),(cx-1,cy+1),(cx-3,cy+7),(cx+6,cy-2),(cx+1,cy-2)],col)
  elif key=='trident':P([(0,-7),(0,7)],col,2);P([(-5,-6),(-5,-2),(0,1),(5,-2),(5,-6)],col,2);P([(-6,-4),(-5,-7),(-3,-4)]);P([(3,-4),(5,-7),(6,-4)])
  elif key=='soul':self.poly([(cx-5,cy+3),(cx-4,cy-1),(cx-1,cy-4),(cx-2,cy-7),(cx+3,cy-3),(cx+5,cy+1),(cx+4,cy+5),(cx,cy+7)],col);D(-1,1,shadow);D(2,1,shadow)
  elif key=='owl':P([(-6,-5),(-4,-1),(-5,4),(0,7),(5,4),(4,-1),(6,-5),(2,-3),(0,-5),(-2,-3),(-6,-5)],col,2);E(-3,0,2,2);E(3,0,2,2);D(-3,0,shadow);D(3,0,shadow);P([(0,2),(-1,3),(1,3)])
  elif key=='sword':P([(-5,6),(4,-5),(7,-6),(6,-3),(-4,6)],col,2);P([(-6,1),(-1,6)],col,2);D(-6,7)
  elif key=='anvil':self.poly([(cx-7,cy-3),(cx+7,cy-3),(cx+5,cy),(cx+2,cy+1),(cx+2,cy+4),(cx+5,cy+5),(cx-5,cy+5),(cx-2,cy+3),(cx-2,cy),(cx-6,cy-1)],col)
  elif key=='wing':P([(-6,5),(-1,2),(1,-5),(6,-7),(5,-3),(1,1),(4,-1),(3,3),(-1,5),(-6,5)],col,2);P([(-4,3),(2,-3)]);P([(-2,4),(3,0)])
  elif key=='moon':E(0,0,6,7);E(3,-2,5,6,shadow);D(-5,-5)
  elif key=='peacock':P([(0,6),(0,1),(-5,-3),(-6,-6),(-2,-7),(0,-2),(2,-7),(6,-6),(5,-3),(0,1)],col,2);E(0,3,2,3);D(-4,-5,shadow);D(4,-5,shadow)
  elif key=='heart':E(-3,-2,3,3);E(3,-2,3,3);self.poly([(cx-6,cy-1),(cx+6,cy-1),(cx,cy+7)],col)
  elif key=='wheat':P([(0,-7),(0,7)],col,2);P([(-5,-5),(0,-2),(5,-5)],col,2);P([(-5,-1),(0,2),(5,-1)],col,2);P([(-4,3),(0,5),(4,3)],col,2)
  elif key=='flame':self.poly([(cx-6,cy+3),(cx-4,cy-3),(cx-1,cy),(cx+1,cy-7),(cx+5,cy-2),(cx+6,cy+3),(cx+2,cy+7),(cx-3,cy+7)],col);self.poly([(cx-2,cy+4),(cx+1,cy-1),(cx+3,cy+4),(cx+1,cy+6)],shadow)
  elif key=='sun':E(0,0,4,4)
  elif key=='grapes':
   for x,y in [(-3,-2),(2,-2),(-4,2),(1,2),(-2,5)]:E(x,y,2,2)
   P([(0,-3),(3,-6),(6,-5)],col,2)
  elif key=='box':P([(-6,-3),(5,-3),(5,5),(-6,5),(-6,-3)],col,2);P([(-6,-3),(-3,-6),(6,-6),(5,-3)]);P([(-6,1),(5,1)]);D(0,2)
  elif key=='infinity':P([(-6,0),(-5,-3),(-2,-3),(3,3),(6,2),(6,-2),(3,-3),(-3,3),(-6,2),(-6,0)],col,2)
  elif key=='wave':P([(-7,3),(-3,-2),(1,-4),(6,-2),(3,1),(0,0),(-3,2),(1,5),(6,4)],col,2)
  elif key=='oath':P([(-6,-5),(0,1),(6,-5)],col,2);P([(-6,5),(0,-1),(6,5)],col,2);E(0,0,2,2)
  elif key=='eye':P([(-7,0),(-3,-4),(3,-4),(7,0),(3,4),(-3,4),(-7,0)],col,2);E(0,0,2,3)
  elif key=='mountain':P([(-7,5),(-3,-3),(0,0),(3,-6),(7,5)],col,2);P([(-2,0),(3,-6),(5,1)])
  elif key=='island':P([(-7,2),(-3,0),(0,-3),(3,0),(7,2),(3,5),(-3,5),(-7,2)],col,2);P([(-4,-4),(0,-6),(4,-5)])
  elif key=='horizon':P([(-6,2),(6,2)],col,2);E(0,-1,4,4);P([(-6,5),(-3,4),(0,5),(3,4),(6,5)])
  elif key=='cloud':P([(-7,3),(-4,3),(-4,-1),(-2,-4),(1,-4),(3,-2),(6,-2),(7,1),(5,4),(1,4),(1,1),(4,1)],col,2)
  elif key=='time':E(0,0,6,6,shadow);P([(0,-6),(0,-2),(3,1)],col,2);D(-4,0);D(4,0);D(0,4)
  else:P([(0,-6),(6,0),(0,6),(-6,0),(0,-6)],col,2);E(0,0,2,2)
  if key=='sun':
   for x,y in [(0,-7),(0,7),(-7,0),(7,0),(-5,-5),(5,-5),(-5,5),(5,5)]:P([(x//2,y//2),(x,y)],col,1)
def coin(a,glyph):
 a.poly([(7,4),(23,4),(28,9),(28,22),(23,28),(9,28),(4,23),(4,10)],0)
 a.poly([(8,5),(22,5),(27,10),(27,21),(22,26),(10,26),(5,21),(5,10)],1)
 a.poly([(8,5),(22,5),(27,10),(25,11),(22,8),(10,8),(7,11),(5,10)],4)
 a.poly([(5,10),(7,12),(7,21),(10,24),(23,24),(26,21),(27,21),(22,26),(10,26),(5,21)],2)
 a.ellipse(16,15.6,9,9,2);a.ellipse(16,15.7,7.5,7.5,1);a.glyph(glyph,16,15,4,1)
 for x,y in [(8,10),(24,10),(8,22),(24,22)]:a.dot(x,y,3)
def seal(a,glyph):
 a.poly([(8,3),(23,3),(27,7),(27,24),(23,28),(8,28),(4,24),(4,8)],0)
 a.poly([(8,5),(22,5),(25,8),(25,23),(22,26),(9,26),(6,23),(6,9)],1)
 a.poly([(8,5),(22,5),(25,8),(23,10),(20,7),(9,7),(6,10),(6,9)],4)
 a.poly([(7,10),(9,8),(22,8),(24,10),(24,22),(22,24),(9,24),(7,22)],2)
 a.rect(10,11,21,21,1);a.glyph(glyph,16,16,4,1)
 a.line(9,25,21,25,3);a.dot(12,8,3);a.dot(19,8,3)
def ingot(a):
 a.poly([(4,12),(9,7),(24,7),(28,14),(27,22),(21,26),(4,21)],0)
 a.poly([(5,12),(10,8),(23,8),(27,14),(21,18),(6,16)],3)
 a.poly([(6,16),(21,18),(21,24),(5,20)],2)
 a.poly([(21,18),(27,14),(26,21),(21,24)],1)
 a.path([(6,12),(10,9),(23,9),(26,14)],4);a.line(7,17,20,19,3)
 a.line(11,11,20,11,2);a.line(11,12,19,12,4)
def crystal(a,seed=0):
 a.gem(17,14,19,23);a.gem(8,20,8,13);a.gem(24,21,7,13);a.spark(14,7);a.dot(19,23,5)
def raw(a,seed):
 a.poly([(3,18),(5,12),(11,9),(16,5),(23,8),(28,15),(27,22),(21,27),(10,26),(4,23)],0)
 a.poly([(5,18),(7,13),(13,10),(17,7),(24,11),(27,16),(21,19),(12,18)],2)
 a.poly([(5,18),(12,18),(21,19),(26,17),(26,22),(21,25),(10,25),(5,22)],1)
 a.poly([(8,13),(13,9),(17,8),(20,13),(16,17),(10,16)],3)
 a.poly([(19,12),(24,13),(24,18),(19,20),(15,16)],2)
 a.line(9,13,13,11,4);a.line(19,13,23,14,3);a.line(13,18,18,22,0);a.line(18,22,22,21,3)
 for x,y in ([(7,18),(12,22),(22,10),(24,20),(16,11)] if seed else [(8,18),(11,23),(23,17),(18,12)]):a.dot(x,y,5)
def pearl(a):
 a.ellipse(16,16,12,12,0);a.ellipse(16,16,11,11,1);a.ellipse(14.5,14,9,9,2);a.ellipse(12.5,11.5,6,5,3);a.ellipse(11,10,2.5,2,4)
 a.path([(7,20),(11,24),(18,25),(23,21)],3);a.spark(10,8);a.dot(22,15,5)
def heart(a):
 a.poly([(6,5),(12,4),(16,8),(20,4),(26,5),(29,12),(26,19),(16,28),(5,19),(3,12)],0)
 a.poly([(7,6),(12,6),(16,10),(20,6),(25,6),(27,12),(24,18),(16,25),(6,18),(5,12)],2)
 a.poly([(7,6),(12,6),(16,10),(9,16),(6,13)],3);a.poly([(20,6),(25,6),(27,12),(24,18),(16,25),(16,17)],1)
 a.path([(7,8),(11,7),(14,11)],4);a.path([(16,10),(14,16),(18,19),(16,24)],5,2)
def gear(a):
 a.ellipse(16,16,10,10,0)
 for x,y in [(13,3),(13,24),(3,13),(24,13),(6,6),(23,6),(6,23),(23,23)]:a.rect(x,y,x+4,y+4,1)
 a.ellipse(16,16,11,11,2);a.ellipse(15,14,9,9,3);a.ellipse(16,16,5,5,0);a.ellipse(16,16,3,3,1);a.line(9,8,14,6,4);a.line(19,23,23,18,1);a.spark(12,9)
def star(a):
 a.poly([(16,2),(20,11),(28,7),(23,16),(30,22),(21,22),(16,30),(12,22),(3,24),(9,16),(4,7),(12,11)],1)
 a.poly([(16,5),(20,12),(25,10),(21,16),(26,20),(19,20),(16,27),(13,20),(7,21),(11,16),(7,10),(13,12)],2)
 a.ellipse(16,16,8,8,0);a.ellipse(16,16,6.5,6.5,4);a.ellipse(16,16,4.5,4.5,1);a.ellipse(15,15,2.5,2.5,5);a.spark(12,10)
def scroll(a):
 a.poly([(6,5),(10,3),(25,4),(27,7),(25,11),(24,23),(28,26),(24,29),(8,28),(4,24),(7,19)],0)
 a.poly([(7,7),(22,7),(22,23),(25,26),(9,26),(6,24),(9,20)],2);a.rect(10,8,20,23,3)
 a.line(11,11,19,11,1);a.line(11,13,17,13,1);a.line(11,15,19,15,1);a.ellipse(17,21,4,4,5);a.dot(16,19,4)
 a.ellipse(16,6,10,3,1);a.ellipse(16,5,10,2,3);a.line(8,5,22,5,4)
def bottle(a):
 a.poly([(11,3),(21,3),(22,7),(20,11),(25,15),(27,22),(24,27),(8,27),(5,22),(7,15),(13,11),(11,7)],0)
 a.rect(12,4,20,7,1);a.line(12,4,20,4,4);a.rect(13,8,19,12,3);a.poly([(13,12),(19,12),(24,16),(25,22),(22,25),(10,25),(7,22),(8,16)],2)
 a.poly([(8,18),(13,16),(22,19),(25,19),(24,23),(21,25),(10,25),(7,22)],5);a.line(10,14,8,17,4);a.line(10,17,10,20,4);a.dot(18,21,3)
def bowl(a):
 a.ellipse(16,12,13,5,0);a.poly([(3,12),(5,21),(11,26),(21,26),(27,21),(29,12)],1);a.poly([(5,14),(8,22),(13,24),(21,24),(26,17),(27,14)],2)
 a.ellipse(16,12,11,4,4);a.ellipse(16,12,9,3,1);a.ellipse(16,12,6,2,2);a.path([(6,16),(10,22),(16,24)],3);a.line(9,15,21,15,3)
def ring(a,glyph=None,wide=False):
 a.ellipse(16,18,11,9,0);a.ellipse(16,18,9.5,7.5,1);a.ellipse(15,17,8.5,6.5,3);a.ellipse(16,18,6.5,4.5,(0,0,0,0))
 a.path([(6,16),(9,11),(16,10),(22,12)],4);a.path([(10,24),(16,26),(22,23)],2)
 if glyph:a.gem(16,7,12 if wide else 10,10);a.dot(15,5,5)
 else:a.gem(16,8,8,8)
def pendant(a,glyph='diamond'):
 a.path([(6,3),(5,7),(7,12),(13,16),(16,17),(20,14),(25,7),(25,3)],0,2);a.path([(6,3),(6,7),(8,11),(14,15),(16,16),(20,13),(24,7),(24,3)],3,1)
 a.poly([(16,11),(24,15),(25,22),(16,29),(7,22),(8,15)],0);a.poly([(16,13),(22,16),(23,22),(16,27),(9,22),(10,16)],2);a.glyph(glyph,16,20,4,1)
def cloak(a):
 a.poly([(10,3),(22,3),(27,8),(29,27),(21,25),(16,29),(10,25),(3,27),(5,8)],0);a.poly([(11,5),(21,5),(25,9),(26,24),(20,23),(16,27),(11,23),(6,24),(7,9)],2)
 a.poly([(12,6),(16,10),(15,24),(10,23),(7,24),(8,9)],3);a.poly([(18,7),(21,5),(25,9),(26,24),(20,23),(17,26)],1);a.ellipse(16,8,5,3,4);a.dot(16,8,5)
def gauntlet(a):
 a.poly([(9,25),(6,15),(7,9),(10,8),(11,3),(15,3),(16,6),(18,2),(22,3),(22,7),(25,5),(27,8),(26,16),(23,23),(23,28),(11,28)],0)
 a.poly([(10,24),(8,15),(9,10),(12,9),(13,5),(15,5),(15,9),(19,4),(21,5),(20,9),(24,7),(25,9),(24,16),(21,23),(21,26),(12,26)],2)
 a.rect(12,19,21,24,1);a.line(12,19,21,19,4);a.gem(17,14,8,9);a.line(9,12,11,15,3);a.line(14,7,14,10,4)
def lyre(a):
 a.path([(6,4),(8,8),(6,18),(10,25),(16,28),(22,25),(26,18),(24,8),(26,4)],0,4)
 a.path([(6,4),(9,8),(8,18),(11,24),(16,26),(21,24),(24,18),(23,8),(26,4)],3,2)
 a.line(8,8,24,8,4,2)
 for x in [11,14,17,20]:a.line(x,9,x,23,5)
 a.rect(13,23,19,26,2);a.spark(6,5);a.spark(25,5)
def chalice(a):
 a.ellipse(16,6,11,4,0);a.poly([(5,6),(7,15),(12,19),(14,20),(14,25),(9,27),(9,29),(23,29),(23,27),(18,25),(18,20),(20,19),(25,15),(27,6)],0)
 a.poly([(7,7),(9,15),(14,18),(18,18),(23,15),(25,7)],2);a.ellipse(16,6,10,3,4);a.ellipse(16,6,8,1.8,1)
 a.rect(15,18,17,26,3);a.rect(11,26,21,28,2);a.line(11,26,21,26,4);a.gem(16,12,8,7)
def chest(a):
 a.poly([(4,9),(9,4),(24,4),(28,8),(28,24),(23,28),(4,24)],0);a.poly([(5,9),(10,5),(23,5),(26,8),(21,12),(5,11)],3)
 a.poly([(5,12),(21,13),(21,26),(5,23)],2);a.poly([(21,13),(27,9),(27,23),(21,26)],1);a.line(5,17,21,18,4,2);a.line(21,18,27,14,3);a.gem(13,17,7,7)
def pithos(a):
 a.poly([(11,3),(21,3),(23,7),(21,10),(25,13),(27,21),(23,27),(9,27),(5,21),(7,13),(11,10),(9,7)],0)
 a.rect(11,5,21,8,2);a.line(11,5,21,5,4);a.poly([(12,9),(20,9),(24,14),(25,21),(22,25),(10,25),(7,21),(8,14)],2)
 a.poly([(10,12),(14,9),(15,24),(10,24),(8,20)],3);a.poly([(20,10),(24,15),(25,21),(22,25),(18,24)],1)
 a.line(8,15,24,15,3);a.line(8,20,24,20,4);a.path([(10,17),(12,18),(14,16),(16,18),(18,16),(20,18),(22,17)],5)
 a.path([(9,11),(5,11),(3,15),(5,20),(8,20)],1,2);a.path([(23,11),(27,11),(29,15),(27,20),(24,20)],1,2)
def spindle(a):
 a.path([(5,26),(27,5)],0,4);a.path([(6,25),(26,5)],3,2)
 a.poly([(8,10),(14,5),(26,16),(20,23)],0);a.poly([(10,10),(14,7),(24,16),(20,21)],2)
 for q in range(5):a.line(11+q*2,10+q*2,15+q*2,7+q*2,3)
 a.spark(10,24);a.spark(25,6)
def crown(a):
 a.poly([(4,8),(9,13),(12,3),(16,11),(20,3),(23,13),(28,8),(26,24),(22,27),(10,27),(6,24)],0)
 a.poly([(6,11),(10,15),(12,6),(16,14),(20,6),(22,15),(26,11),(24,23),(8,23)],2)
 a.path([(6,11),(10,15),(12,6),(16,14),(20,6),(22,15),(26,11)],4);a.rect(9,22,23,25,3);a.gem(16,19,8,9)
spec={}
def add(name,kind,colors,glyph=None,three=False,held='flat'):spec[name]=(kind,pal(colors),glyph,three,held)
GREEN='173426 38694e 579e6c 8acc9a c9f3cb 2fd89f'
JADE='13362f 255d4f 43a182 83d3af d7fae1 59dbc9'
CLOUD='193e51 347c87 5eb2b6 9ee1de e0f9ec abf6ff'
STORM='362046 654d9f 8ca8dd cce3f7 fff6aa f9cc42'
AETHER='28224a 594f9b 8c86d5 bdcaff e5edff 86ebff'
COPPER='3a2524 7a493b c07b51 e7ab73 ffddb2 b9e2bc'
STEEL='202c42 445973 8297b2 b7ccdb e8f8ff e9bd71'
GOLD='50341f 916128 c19442 f5cc69 fff0bd 77d7d7'
TITAN='292333 55444d 81727c b5a2a5 f6ded1 d97877'
BRONZE='362722 7d4c32 c18a49 e9bf73 fce6b0 38d3c0'
VOID='160f2c 30234d 6351a4 a38de8 e1d3ff 64c5eb'
ABYSS='0a2630 194e56 33818c 7ac4c9 cff9e8 4dd8c3'
SOUL='1b1830 47345f 7b539b bb91d8 e8daf2 79e3be'
FIRE='48201e 8b3c2a c66c36 f0ae55 ffe6a2 ffd06a'
ROSE='462339 81465e c97996 f8afbd ffe6e4 e7bf73'
for n,k,p,g,t in [
 ('raw_nephrite','raw',GREEN,None,True),('polished_nephrite','gem',JADE,None,True),('cloudjade_shard','crystal',CLOUD,None,True),
 ('stormshard','crystal',STORM,None,True),('aether_crystal','crystal',AETHER,None,True),('copper_concentrate','raw',COPPER,None,False),
 ('adamant_ingot','ingot',STEEL,None,True),('divine_ichor','bottle','50341f 916128 c19442 f5cc69 fff0bd f5ba42',None,False),('titan_alloy','ingot',TITAN,None,True),
 ('clockwork_shard','gear',BRONZE,None,True),('origin_glass','gem',VOID,None,True),('collapsed_star','star',VOID,None,True)]:add(n,k,p,g,t)
for n,g,p in [
 ('athena','owl',STEEL),('ares','sword',FIRE),('hephaestus','anvil',BRONZE),('hermes','wing',GOLD),('artemis','moon',AETHER),('hera','peacock',JADE),('aphrodite','heart',ROSE),('demeter','wheat',GREEN),('hestia','flame',FIRE),('apollo','sun',GOLD),('dionysus','grapes',SOUL),('pandora','box',TITAN),('ananke','infinity',VOID)]:add(n+'_emblem','coin',p,g)
for n,k,p,g,t in [
 ('thunderheart','heart',STORM,None,True),('abyssal_pearl','pearl',ABYSS,None,True),('stygian_soul','soul',SOUL,None,False),
 ('crown_of_eternity','crown',BRONZE,None,True),('titan_heart','heart',TITAN,None,True),('chaos_core','star',VOID,None,True),
 ('zeus_seal','seal',GOLD,'lightning',False),('poseidon_seal','seal',ABYSS,'trident',False),('hades_seal','seal',SOUL,'soul',False),
 ('oath_seal','seal',STEEL,'oath',False),('tide_seal','seal',CLOUD,'wave',False),('dawn_seal','seal',GOLD,'sun',False),
 ('titan_writ','scroll',BRONZE,None,False),('titans_witness','coin',TITAN,'eye',True),('void_germ','pearl',VOID,None,True),
 ('origin_sigil','seal',VOID,'infinity',True),('jade_seal','seal',JADE,'cloud',True),('jade_bowl','bowl',JADE,None,True),
 ('penglai_seal','seal',CLOUD,'island',False),('fangzhang_seal','seal',GREEN,'mountain',False),('yingzhou_seal','seal',AETHER,'horizon',False)]:add(n,k,p,g,t)
for n,k,p,g,t in [
 ('aegis_mantle','cloak',STEEL,None,False),('sovereign_signet','ring',GOLD,'gem',True),('forgeheart_gauntlet','gauntlet',BRONZE,None,True),
 ('cestus_of_desire','gauntlet',ROSE,None,True),('harvest_ring','ring',GREEN,'gem',True),('hearthbound_charm','pendant',FIRE,'heart',False),
 ('jade_pendant','pendant',JADE,'diamond',False),('jade_ring','ring',JADE,'gem',True),('jade_bracelet','ring',JADE,None,True),
 ('thunder_pendant','pendant',STORM,'lightning',False),('frostcore_ring','ring',AETHER,'gem',True),('lyre_of_the_sun','lyre',GOLD,None,True),
 ('thyrsian_chalice','chalice',SOUL,None,True),('pandoras_pithos','pithos',BRONZE,None,True),('fatebound_spindle','spindle',VOID,None,True),
 ('tideward_pearl','pearl',ABYSS,None,True),('longevity_elixir','bottle',JADE,None,False)]:add(n,k,p,g,t,'original')
assert len(spec)==63,len(spec)
def paint(name,k,p,g):
 a=Art(p)
 if k=='coin':coin(a,g)
 elif k=='seal':seal(a,g)
 elif k=='gem':a.gem(16,16,23,24);a.spark(12,7)
 elif k=='raw':raw(a,name=='copper_concentrate')
 elif k=='ring':ring(a,g,name=='sovereign_signet')
 elif k=='pendant':pendant(a,g)
 elif k=='soul':
  a.poly([(6,23),(4,16),(9,8),(12,12),(16,3),(20,8),(23,4),(27,14),(25,23),(18,29),(11,27)],1)
  a.glyph('soul',16,16,3,1);a.path([(6,18),(10,15),(9,11),(11,7)],4);a.spark(17,9)
 elif k=='crystal':
  if name=='cloudjade_shard':a.gem(12,14,15,24);a.gem(22,19,11,17);a.spark(10,7)
  elif name=='stormshard':a.gem(17,15,18,26);a.gem(9,21,7,12);a.glyph('lightning',17,15,5,1)
  else:crystal(a)
 else:globals()[k](a)
 # Unique style tweaks for similar materials.
 if name=='origin_glass':
  a=Art(p);a.poly([(5,22),(11,6),(23,3),(27,14),(21,24),(12,28)],1);a.poly([(11,6),(23,3),(18,17),(5,22)],3);a.poly([(23,3),(27,14),(21,24),(18,17)],2);a.poly([(5,22),(18,17),(21,24),(12,28)],1);a.path([(11,6),(23,3),(18,17),(12,28)],4);a.line(11,14,15,19,5)
 if name=='harvest_ring':a.poly([(12,8),(12,5),(16,2),(21,3),(20,7),(16,10)],5);a.path([(13,7),(18,4)],4)
 if name=='cestus_of_desire':a.glyph('heart',17,14,4,1)
 if name=='void_germ':a.ellipse(16,16,7,7,0);a.path([(11,18),(15,11),(20,15),(17,21),(14,21)],5,2);a.spark(10,9)
 if name=='thunderheart':a.glyph('lightning',16,16,4,1)
 if name=='tideward_pearl':a.path([(6,20),(7,24),(16,28),(25,24),(26,20)],4,2)
 if name=='titan_heart':a.glyph('time',16,15,4,1)
 if name=='chaos_core':a.ellipse(16,16,5,5,0);a.path([(9,9),(15,6),(22,10),(25,17)],5,1)
 if name=='copper_concentrate':a.spark(12,11);a.spark(22,14)
 if name=='jade_bracelet':a.ellipse(9,16,3,3,3);a.ellipse(23,16,3,3,3);a.ellipse(16,25,3,2,3)
 a.outline()
 return a
def rects(pix):
 active={};out=[]
 for y in range(N):
  runs=[];on=False
  for x in range(N+1):
   v=x<N and pix[y*N+x][3]>0
   if v and not on:st=x;on=True
   if not v and on:runs.append((st,x));on=False
  for k in list(active):
   if k not in runs:out.append((k[0],active.pop(k),k[1],y))
  for k in runs:active.setdefault(k,y)
 for k,b in active.items():out.append((k[0],b,k[1],N))
 return out
def dump(path,obj):
 path.parent.mkdir(parents=True,exist_ok=True);path.write_text(json.dumps(obj,indent=2)+'\n',encoding='utf8')
def overlay(name,a,three,held):
 tex=f'everterra_next:item/p132/{name}';old=json.loads((A/'items'/f'{name}.json').read_text())
 texture=S/'textures/item/p132'/f'{name}.png';png(texture,N,N,a.pix)
 flat=f'everterra_next:item/p132/{name}_flat'
 dump(S/'models/item/p132'/f'{name}_flat.json',{'parent':'minecraft:item/generated','textures':{'layer0':tex}})
 inv=flat;count=0
 if three:
  side=tuple(a.p[1]);png(S/'textures/item/p132'/f'{name}_side.png',4,4,[side]*16)
  depth=2.0 if spec[name][0] in ('coin','seal','ring') else 3.0 if spec[name][0] in ('ingot','heart','pearl','crystal','star','gem','raw') else 2.5
  elems=[]
  for x0,y0,x1,y1 in rects(a.pix):
   uv=[x0/2,y0/2,x1/2,y1/2];sf={'texture':'#side','uv':[0,0,16,16]}
   elems.append({'from':[x0/2,(N-y1)/2,8-depth/2],'to':[x1/2,(N-y0)/2,8+depth/2],
     'faces':{'north':{'texture':'#front','uv':uv},'south':{'texture':'#front','uv':uv},'up':sf,'down':sf,'east':sf,'west':sf}})
  count=len(elems);assert count<=100,(name,count)
  inv=f'everterra_next:item/p132/{name}_relief'
  dump(S/'models/item/p132'/f'{name}_relief.json',{'ambientocclusion':False,'gui_light':'side','textures':{'front':tex,'side':tex+'_side','particle':tex},'elements':elems,'display':{'gui':{'rotation':[8,-15,0],'translation':[0,0,0],'scale':[1.02,1.02,1.02]}}})
 # Actual held/worn accessory assets untouched; ordinary stackables use the vanilla-generated sprite.
 def model(ref):return {'type':'minecraft:model','model':ref}
 new=dict(old)
 new['model']={'type':'minecraft:select','property':'minecraft:display_context','cases':[{'when':'gui','model':model(inv)}],'fallback':old['model'] if held=='original' else model(flat)}
 dump(S/'items'/f'{name}.json',new)
 return {'id':name,'family':spec[name][0],'gui':'relief' if three else 'pixel-art','held':held,'elements':count,'opaque_pixels':sum(p[3]>0 for p in a.pix),'original_item_sha256':hashlib.sha256((A/'items'/f'{name}.json').read_bytes()).hexdigest()}
O.mkdir(parents=True,exist_ok=True)
sprites={}; rows=[]
for name,(kind,p,g,three,held) in spec.items():
 a=paint(name,kind,p,g);sprites[name]=a;rows.append(overlay(name,a,three,held))
assert len({hashlib.sha256(bytes(c for px in a.pix for c in px)).hexdigest() for a in sprites.values()})==len(sprites),'duplicated art'
# Pixel-perfect contact sheet, enlarged nearest-neighbour only; no altered icon pixels.
w=9*40;h=7*40;bg=(43,45,50,255);out=[bg]*(w*h)
for idx,a in enumerate(sprites.values()):
 x0=idx%9*40+4;y0=idx//9*40+4
 for y in range(N):
  for x in range(N):
   px=a.pix[y*N+x]
   if px[3]:out[(y0+y)*w+x0+x]=px
factor=3;big=[out[(y//factor)*w+x//factor] for y in range(h*factor) for x in range(w*factor)]
png(O/'inventory-art-sheet.png',w*factor,h*factor,big)
(O/'manifest.json').write_text(json.dumps(rows,indent=2)+'\n')
print('P132 stage',len(rows),'unique icons',sum(r['gui']=='relief' for r in rows),'voxel reliefs',sum(r['held']=='original' for r in rows),'original active held models',max(r['elements'] for r in rows),'max relief boxes')
if args.apply:
 B=O/'backup';B.mkdir(exist_ok=True)
 for row in rows:
  f=A/'items'/f"{row['id']}.json";b=B/f"{row['id']}.json"
  if not b.exists():assert hashlib.sha256(f.read_bytes()).hexdigest()==row['original_item_sha256'];shutil.copy2(f,b)
 for f in sorted(S.rglob('*')):
  if f.is_file():
   dest=A/f.relative_to(S);dest.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(f,dest)
 print('APPLIED item-only assets and definitions; no gameplay/model/armor files overwritten')

