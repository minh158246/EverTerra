"""Original hand-drawn pixel emblems for the Olympus forging progression."""
# Tiny dependency-free RGBA rasterizer; no third-party assets or Pillow.
import struct,zlib,math
def color(s):
    if isinstance(s,tuple):return s
    return tuple(int(s[i:i+2],16) for i in (1,3,5))+(255,)
class Canvas:
    def __init__(self,w,h):self.w=w;self.h=h;self.data=bytearray(w*h*4)
    def set(self,x,y,c):
        if 0<=x<self.w and 0<=y<self.h:
            i=(y*self.w+x)*4;self.data[i:i+4]=bytes(color(c))
    def save(self,path):
        def chunk(typ,data):return struct.pack(">I",len(data))+typ+data+struct.pack(">I",zlib.crc32(typ+data)&0xffffffff)
        scan=b"".join(b"\x00"+bytes(self.data[y*self.w*4:(y+1)*self.w*4]) for y in range(self.h))
        path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",self.w,self.h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(scan,9))+chunk(b"IEND",b""))
class Image:
    @staticmethod
    def new(mode,size):return Canvas(*size)
class Draw:
    def __init__(self,im):self.im=im
    def point(self,p,fill):self.im.set(*p,fill)
    def line(self,pts,fill,width=1,joint=None):
        for a,b in zip(pts,pts[1:]):
            dx=b[0]-a[0];dy=b[1]-a[1];n=max(abs(dx),abs(dy),1)
            for i in range(n+1):
                x=round(a[0]+dx*i/n);y=round(a[1]+dy*i/n)
                for u in range(-(width//2),width-width//2):
                    for v in range(-(width//2),width-width//2):self.im.set(x+u,y+v,fill)
    def polygon(self,pts,fill):
        for y in range(min(p[1] for p in pts),max(p[1] for p in pts)+1):
            for x in range(min(p[0] for p in pts),max(p[0] for p in pts)+1):
                inside=False
                for (a,b),(c,d) in zip(pts,pts[1:]+pts[:1]):
                    if (b>y)!=(d>y) and x<(c-a)*(y-b)/(d-b)+a:inside=not inside
                if inside:self.im.set(x,y,fill)
        self.line(pts+pts[:1],fill)
    def ellipse(self,b,fill):
        x0,y0,x1,y1=b;rx=max(.5,(x1-x0)/2);ry=max(.5,(y1-y0)/2);cx=(x0+x1)/2;cy=(y0+y1)/2
        for y in range(y0,y1+1):
            for x in range(x0,x1+1):
                if ((x-cx)/rx)**2+((y-cy)/ry)**2<=1.03:self.im.set(x,y,fill)
class ImageDraw:
    @staticmethod
    def Draw(im):return Draw(im)
from pathlib import Path
from random import Random
R=Path("src/main/resources/assets/everterra_next/textures/item")
R.mkdir(parents=True,exist_ok=True)
colors={
"athena":("#324754","#b6dbea","#d2b87b"),"ares":("#51251e","#f49c69","#cb9254"),
"hephaestus":("#473029","#f8bb64","#bb885b"),"hermes":("#314757","#e4f5f9","#d8bd7e"),
"artemis":("#28384d","#e2f7ff","#95d5c7"),"hera":("#4c285d","#eacaf5","#d4ae57"),
"aphrodite":("#6b3450","#ffd1d9","#f8bd87"),"demeter":("#36492d","#f4dc91","#89bc69"),
"hestia":("#562d1e","#ffe6a0","#f1aa57"),"apollo":("#584420","#fff3ac","#e5b84e"),
"dionysus":("#493150","#e6b7f9","#c89657"),"pandora":("#453e34","#e1bf9b","#c88860"),
"ananke":("#35294d","#e8d2ff","#b5a3ef")}
def emblem(g,c):
 bg,fg,trim=c;im=Image.new("RGBA",(32,32));d=ImageDraw.Draw(im)
 outline="#18151d";shadow="#5a4030";gold="#d2ac64";light="#fff2ba"
 d.polygon([(10,2),(21,2),(29,10),(29,21),(21,29),(10,29),(2,21),(2,10)],fill=outline)
 d.polygon([(10,3),(21,3),(28,10),(28,21),(21,28),(10,28),(3,21),(3,10)],fill=gold)
 d.polygon([(10,5),(21,5),(26,10),(26,21),(21,26),(10,26),(5,21),(5,10)],fill=bg)
 d.line([(4,10),(10,4),(20,4)],fill=light,width=1);d.line([(27,21),(21,27),(11,27)],fill=shadow,width=1)
 rand=Random(g)
 for _ in range(12):
  x=rand.randint(7,24);y=rand.randint(7,24)
  if (x-16)**2+(y-16)**2<90:d.point((x,y),fill=trim)
 def L(pts,w=2,col=fg):d.line(pts,fill=col,width=w,joint="curve")
 def P(pts,col=fg):d.polygon(pts,fill=col)
 def E(b,col=fg):d.ellipse(b,fill=col)
 if g=="athena":
  P([(8,8),(12,11),(19,11),(24,8),(22,21),(16,24),(10,21)])
  E((10,12,15,17),bg);E((17,12,22,17),bg);E((11,13,14,16),trim);E((18,13,21,16),trim)
  P([(14,17),(17,17),(16,20)],trim);L([(12,21),(16,22),(20,21)],1,bg)
 elif g=="ares":
  P([(15,6),(19,12),(16,15),(13,12)],trim);L([(16,13),(16,25)],2)
  P([(8,12),(12,17),(12,22),(8,20)],fg);P([(24,12),(20,17),(20,22),(24,20)],fg)
 elif g=="hephaestus":
  P([(7,17),(23,17),(20,21),(18,21),(18,24),(13,24),(13,21),(10,21)])
  P([(12,7),(22,7),(22,11),(12,11)],trim);L([(17,11),(14,17)],3,fg)
 elif g=="hermes":
  L([(16,24),(16,8)],3,trim)
  for s in (-1,1):
   P([(16,20),(16+s*7,12),(16+s*9,9),(16+s*6,17),(16+s*3,20)])
   L([(16,19),(16+s*6,14)],1,bg)
 elif g=="artemis":
  E((7,7,23,23),fg);E((11,6,25,20),bg)
  L([(8,23),(23,8)],2,trim);P([(20,8),(24,7),(23,12)],trim)
 elif g=="hera":
  P([(7,11),(11,15),(16,7),(21,15),(25,11),(23,22),(9,22)],trim)
  L([(10,23),(22,23)],2,fg);E((14,14,18,18),fg)
 elif g=="aphrodite":
  E((7,10,16,19));E((15,10,24,19));P([(7,15),(24,15),(16,24)])
  L([(9,14),(16,22),(23,14)],1,trim)
 elif g=="demeter":
  L([(15,25),(16,7)],2,fg)
  for y in (9,13,17,21):
   P([(16,y+3),(11,y-1),(10,y-4),(15,y-2)],trim)
   P([(16,y+3),(21,y-1),(22,y-4),(17,y-2)],fg)
 elif g=="hestia":
  P([(16,6),(20,13),(22,17),(21,22),(16,25),(10,22),(9,17),(13,12)],trim)
  P([(16,12),(19,17),(18,22),(14,22),(12,18)],fg)
 elif g=="apollo":
  L([(9,8),(8,17),(10,21),(16,24),(22,21),(24,17),(23,8)],3,trim)
  L([(10,9),(22,9)],2)
  for x in (12,15,18,21):L([(x,10),(x,21)],1,fg)
 elif g=="dionysus":
  L([(16,6),(16,10)],2,trim);P([(15,8),(9,6),(12,11)],trim)
  for x,y in [(12,12),(18,12),(10,16),(15,16),(20,16),(13,20),(18,20),(15,23)]:E((x-2,y-2,x+2,y+2),fg)
 elif g=="pandora":
  P([(11,7),(21,7),(20,11),(23,14),(23,22),(19,25),(12,25),(8,22),(8,14),(12,11)],trim)
  L([(10,13),(21,13)],2,bg);L([(10,20),(21,20)],2,bg)
  E((14,13,18,17),fg);P([(16,17),(18,22),(14,22)],bg)
 elif g=="ananke":
  L([(8,23),(24,7)],3,trim)
  for i in range(5):
   L([(9+i*3,19-i*2),(14+i*2,24-i*3)],2,fg)
  E((6,21,11,26),trim);E((21,5,26,10),trim)
 im.save(R/(g+"_emblem.png"))
for god,palette in colors.items():emblem(god,palette)
print("Generated",len(colors),"distinct 32px temple emblem icons")
