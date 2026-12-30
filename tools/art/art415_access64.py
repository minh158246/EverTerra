"""Original accessory inventory art for art415. Hand-redrawn 64px silhouettes, colored
occlusion, metal/cloth/glass ramps. No model/texture copying from reference mods.
Only P132 GUI sprites and their silhouette reliefs/side textures are changed."""
from pathlib import Path
import struct,zlib
def _color(c):
    if c is None:return (0,0,0,0)
    if isinstance(c,str):return tuple(int(c[i:i+2],16) for i in (1,3,5))+(255,)
    return tuple(c)+(255,) if len(c)==3 else tuple(c)
class Bitmap:
    def __init__(self,sz,c=None):
        self.width,self.height=sz; self.size=sz;self.p=[_color(c)]*(self.width*self.height)
    def __getitem__(self,xy): x,y=xy;return self.p[y*self.width+x]
    def __setitem__(self,xy,c):
        x,y=xy
        if 0<=x<self.width and 0<=y<self.height:self.p[y*self.width+x]=_color(c)
    def copy(self):
        out=Bitmap(self.size);out.p=self.p.copy();return out
    def load(self):return self
    def convert(self,fmt):return self
    def resize(self,sz,*a):
        out=Bitmap(sz)
        out.p=[self[min(self.width-1,(2*x+1)*self.width//(2*sz[0])),min(self.height-1,(2*y+1)*self.height//(2*sz[1]))] for y in range(sz[1]) for x in range(sz[0])]
        return out
    def alpha_composite(self,im,pos):
        for y in range(im.height):
            for x in range(im.width):
                if im[x,y][3]:self[x+pos[0],y+pos[1]]=im[x,y]
    def save(self,path):
        def chunk(k,v):return struct.pack('>I',len(v))+k+v+struct.pack('>I',zlib.crc32(k+v)&0xffffffff)
        raw=b''.join(b'\0'+bytes(v for q in self.p[y*self.width:(y+1)*self.width] for v in q) for y in range(self.height))
        path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',*self.size,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))
class Image:
    class Resampling:NEAREST=0
    @staticmethod
    def new(fmt,sz,c=None):return Bitmap(sz,c)
    @staticmethod
    def open(path):
        b=path.read_bytes();i=8;d=b''
        while i<len(b):
            n=struct.unpack('>I',b[i:i+4])[0];k=b[i+4:i+8];v=b[i+8:i+8+n];i+=12+n
            if k==b'IHDR':w,h,depth,typ,_,_,_=struct.unpack('>IIBBBBB',v);assert depth==8 and typ==6,(path,depth,typ)
            elif k==b'IDAT':d+=v
        raw=zlib.decompress(d);out=Bitmap((w,h));prev=[0]*(w*4);stride=w*4+1
        for y in range(h):
            f=raw[y*stride];row=list(raw[y*stride+1:(y+1)*stride])
            for j in range(len(row)):
                a=row[j-4] if j>=4 else 0;b=prev[j];c=prev[j-4] if j>=4 else 0
                if f==1:v=a
                elif f==2:v=b
                elif f==3:v=(a+b)//2
                elif f==4:
                    p=a+b-c;v=min((a,b,c),key=lambda k:abs(p-k))
                else:v=0
                row[j]=(row[j]+v)&255
            out.p[y*w:(y+1)*w]=[tuple(row[x*4:x*4+4]) for x in range(w)];prev=row
        return out
class Draw:
    def __init__(self,im):self.im=im
    def point(self,p,fill):self.im[p]=fill
    def line(self,pts,fill,width=1):
        for (x,y),(u,v) in zip(pts,pts[1:]):
            dx=abs(u-x);dy=-abs(v-y);sx=1 if x<u else -1;sy=1 if y<v else -1;err=dx+dy
            while True:
                for j in range(width):
                    for i in range(width):self.im[x+i-(width-1)//2,y+j-(width-1)//2]=fill
                if (x,y)==(u,v):break
                e=2*err
                if e>=dy:err+=dy;x+=sx
                if e<=dx:err+=dx;y+=sy
    def rectangle(self,b,fill):
        x,y,u,v=b
        for yy in range(y,v+1):
            for xx in range(x,u+1):self.im[xx,yy]=fill
    def polygon(self,pts,fill):
        for y in range(max(0,min(y for x,y in pts)),min(self.im.height,max(y for x,y in pts)+1)):
            for x in range(max(0,min(x for x,y in pts)),min(self.im.width,max(x for x,y in pts)+1)):
                yes=False
                for (x1,y1),(x2,y2) in zip(pts,pts[1:]+pts[:1]):
                    if (y1>y+.5)!=(y2>y+.5) and x+.5<(x2-x1)*(y+.5-y1)/(y2-y1)+x1:yes=not yes
                if yes:self.im[x,y]=fill
        self.line(pts+[pts[0]],fill)
    def ellipse(self,b,fill):
        x0,y0,x1,y1=b;rx=(x1-x0+1)/2;ry=(y1-y0+1)/2;cx=(x0+x1)/2;cy=(y0+y1)/2
        for y in range(y0,y1+1):
            for x in range(x0,x1+1):
                if ((x-cx)/rx)**2+((y-cy)/ry)**2<=1:self.im[x,y]=fill
    def rounded_rectangle(self,b,radius,fill,outline):
        self.rectangle(b,outline);x,y,u,v=b;self.rectangle((x+1,y+1,u-1,v-1),fill)
    def text(self,p,s,fill,font=None):
        # contact-sheet index labels; actual IDs listed in manifest
        glyphs={'0':'111101101101111','1':'010110010010111','2':'111001111100111','3':'111001111001111','4':'101101111001001','5':'111100111001111','6':'111100111101111','7':'111001001001001','8':'111101111101111','9':'111101111001111'}
        for i,c in enumerate(s):
            for z,k in enumerate(glyphs.get(c,'000000000000000')):
                if k=='1':
                    x=p[0]+i*8+z%3*2;y=p[1]+z//3*2
                    self.rectangle((x,y,x+1,y+1),fill)
class ImageDraw:Draw=Draw
class ImageFont:
    @staticmethod
    def load_default():return None
import math, json, hashlib, shutil, sys
ROOT=Path(__file__).resolve().parents[2]; AS=ROOT/'src/main/resources/assets/everterra_next'
OUT=ROOT/'build/art415-access64'; STAGE=OUT/'stage'; BACKUP=OUT/'backup'
N=64; transparent=(0,0,0,0)
def color(hex): return '#'+hex
class Sprite:
    def __init__(self,colors,edge):
        self.im=Image.new('RGBA',(N,N));self.d=ImageDraw.Draw(self.im);self.palette=colors.split();self.edge=edge
    def c(self,v):return color(self.palette[v]) if isinstance(v,int) else color(v) if isinstance(v,str) else v
    def p(self,points,c):self.d.polygon([(round(2*x+1),round(2*y+1)) for x,y in points],fill=self.c(c))
    def l(self,points,c,w=1):self.d.line([(round(2*x+1),round(2*y+1)) for x,y in points],fill=self.c(c),width=2*w)
    def e(self,box,c):self.d.ellipse(tuple(2*a+(1 if i>1 else 0) for i,a in enumerate(box)),fill=self.c(c))
    def r(self,box,c):self.d.rectangle(tuple(2*a+(1 if i>1 else 0) for i,a in enumerate(box)),fill=self.c(c))
    def dot(self,x,y,c):self.d.rectangle((2*x,2*y,2*x+1,2*y+1),fill=self.c(c))
    def ring(self,cx,cy,rx,ry,t,ang,cols):
        # Tilted band from polygonal radial segments, a genuinely open hole.
        # Distinct shadow of far/lower side, not flat outline.
        n=48;phi=math.radians(ang);cs=math.cos(phi);sn=math.sin(phi)
        def xy(a,rr,ss):
            x=rr*math.cos(a);y=ss*math.sin(a)
            return (cx+x*cs-y*sn,cy+x*sn+y*cs)
        for k in range(n):
            a=k*math.tau/n;b=(k+1)*math.tau/n
            shade=(math.cos((a+b)/2+2.35)+1)/2
            idx=min(4,int(shade*4.98));self.p([xy(a,rx,ry),xy(b,rx,ry),xy(b,rx-t,ry-t),xy(a,rx-t,ry-t)],cols[idx])
        for k in range(n):
            a=k*math.tau/n;b=(k+1)*math.tau/n
            if math.cos((a+b)/2+2.35)>.48:self.l([xy(a,rx-1,ry-1),xy(b,rx-1,ry-1)],cols[4])
    def facet(self,pts,mid,colors):
        self.p(pts,colors[1])
        # Top-left and bottom-right planes. pts ordered clockwise, first upper vertex.
        self.p([pts[0],pts[1],mid,pts[-1]],colors[3]); self.p([pts[-1],mid,pts[-2]],colors[2])
        self.p([mid,*pts[2:-1]],colors[1]);self.l([pts[-1],pts[0],pts[1]],colors[4]);self.l([pts[0],mid],colors[4]);self.dot(*mid,colors[3])
    def finish(self):
        old=self.im.copy()
        # Thin, colored occlusion on silhouette only, not a uniform charcoal cage.
        pix=old.load(); dst=self.im.load()
        for y in range(1,N-1):
            for x in range(1,N-1):
                if pix[x,y][3]==0:
                    nb=[pix[u,v] for u,v in [(x-1,y),(x+1,y),(x,y-1),(x,y+1)] if pix[u,v][3]]
                    if nb:
                        # Highlights have a softer/darker material-aware edge, no black outline.
                        av=tuple(sum(p[i] for p in nb)//len(nb) for i in range(3))
                        base=tuple(int(self.edge[i:i+2],16) for i in (0,2,4))
                        dst[x,y]=tuple(round(base[i]*.68+av[i]*.18) for i in range(3))+(255,)
        return self.im
# Each object authored separately, not palette-swapped or produced from a generic coin.
arts={}
def begin(id,pal,edge):
    s=Sprite(pal,edge); arts[id]=s;return s
# Athena's Aegis: curved shoulder clasp / cloth fold, ivory edge and woven blue hem.
s=begin('aegis_mantle','25355d 3b5f9b 5285c9 82b5e8 b8d7f4 f9f2db b38639 e5b552 ffe49b','29354f')
s.p([(10,3),(17,3),(23,6),(25,10),(27,20),(29,26),(23,25),(20,28),(13,27),(8,25),(4,27),(5,18),(6,9)],0)
s.p([(11,5),(16,4),(22,7),(24,10),(25,20),(27,25),(22,23),(19,26),(13,25),(8,23),(6,25),(7,16),(8,10)],2)
s.p([(11,5),(15,5),(14,12),(11,19),(8,23),(6,25),(7,15),(8,10)],3)
s.p([(17,6),(22,8),(24,11),(25,21),(27,25),(22,23),(19,26),(20,15)],1)
s.p([(15,10),(16,17),(14,25),(10,24),(12,16)],4)
s.l([(8,11),(11,7),(16,6)],5,2);s.l([(7,24),(11,22),(14,25),(19,25),(22,22),(27,25)],5,2)
s.p([(12,6),(18,5),(21,8),(18,12),(13,11),(10,8)],6)
s.p([(13,6),(17,6),(19,8),(16,10),(13,9),(11,8)],8)
s.dot(14,8,0);s.dot(17,8,0);s.dot(16,9,7);s.l([(19,16),(22,20),(21,23)],3,1)
# Hera: tilted gold oval, royal setting with garnet cabochon and asymmetric prongs.
s=begin('sovereign_signet','61402b 98632d cb933a f1c360 ffe3a0 fff5c8 6b215d ad337e e65bad ff9dca 772e84','55332e')
s.ring(15,19,12,8.4,4.0,-28,[0,1,2,3,4]);s.l([(6,19),(7,23),(12,25),(15,24)],5,2)
s.p([(13,10),(19,4),(25,5),(29,10),(27,16),(20,18),(14,15)],1)
s.p([(14,10),(20,5),(26,6),(28,11),(24,15),(18,16)],3)
s.p([(17,9),(20,7),(24,7),(26,10),(24,14),(20,15),(16,13)],6)
s.p([(17,9),(20,7),(24,7),(23,10),(19,12),(16,13)],8)
s.p([(19,12),(24,9),(25,11),(23,14),(20,15)],7)
s.l([(18,9),(20,8),(22,8)],9,2);s.r((15,6,17,9),4);s.r((25,6,27,9),4);s.dot(23,13,10)
# Hephaestus: fist/gauntlet rotated with forging joints and heated inset.
s=begin('forgeheart_gauntlet','303342 485064 737e8c a3adb2 d1d8d7 6d4134 b66d34 f29b3f ffdf78 ff6334 983625','352b35')
s.p([(5,23),(8,14),(12,10),(12,6),(17,3),(20,5),(23,3),(27,6),(29,11),(27,19),(23,23),(19,29),(11,29)],0)
s.p([(6,23),(10,16),(16,17),(22,23),(18,27),(11,27)],5)
s.p([(8,22),(12,18),(16,20),(20,23),(17,25),(11,25)],6)
s.l([(8,22),(12,18),(16,20)],8,2);s.l([(11,28),(17,28),(20,25)],1,2)
s.p([(10,15),(13,10),(19,8),(26,11),(25,18),(21,23),(15,21)],1)
s.p([(12,15),(15,10),(19,9),(24,12),(23,17),(19,20),(15,19)],2)
s.p([(14,12),(18,11),(22,13),(22,16),(18,19),(15,17)],10)
s.p([(17,12),(20,14),(19,15),(21,16),(17,18),(17,15),(15,15)],7)
s.l([(16,13),(19,13),(18,16),(17,17)],8,1);s.l([(12,14),(14,11),(16,11)],4,2)
for pts in [[(12,8),(14,5),(17,4),(19,6),(17,11),(14,11)],[(19,6),(22,4),(25,6),(24,11),(20,11)],[(25,7),(28,9),(27,14),(24,13)]]:
    s.p(pts,2);s.l(pts[:3],4,2);s.l(pts[-2:],1,1)
s.p([(8,13),(12,11),(14,14),(13,18),(10,19),(8,17)],2);s.l([(8,13),(11,12),(12,14)],4,1);s.r((11,24,14,25),8)
# Aphrodite belt: purple woven loop and rose-gold hinge, a heart with volume.
s=begin('cestus_of_desire','422746 693c60 9d5680 cc7aa5 f6b5d3 995047 da845e f9b791 ffded0 a51f64 e14c9a ffabd9','5b3550')
s.ring(14,17,12,8.5,4,-32,[0,1,2,3,4])
s.l([(5,15),(9,11),(14,8),(19,8)],7,2);s.l([(5,21),(9,25),(16,25)],6,2)
for x,y in [(7,18),(10,22),(15,24),(19,21)]:s.r((x,y,x+2,y+1),7);s.dot(x,y,8)
s.p([(17,11),(21,7),(26,7),(29,10),(28,18),(23,23),(17,19),(15,15)],5)
s.p([(18,11),(22,8),(26,8),(28,11),(27,17),(23,21),(18,18),(16,15)],7)
s.p([(19,12),(21,10),(23,12),(25,10),(27,12),(26,16),(23,19),(18,15)],9)
s.p([(19,12),(21,10),(23,12),(25,10),(26,12),(23,15),(20,16),(18,15)],10)
s.l([(19,12),(21,11),(22,12)],11,2);s.dot(24,17,4)
# Demeter: golden wheat-stalk sweep attached to a green vine hoop.
s=begin('harvest_ring','4b562f 68773d 90a753 cce095 f1f4b5 84572e c99538 e9be5a fbe78e fff5ce 397a48 70b562','44472d')
s.ring(15,19,11,8,3.2,-24,[0,1,10,11,3])
s.l([(6,18),(8,15),(11,13),(13,9),(14,5)],6,2)
s.p([(8,17),(4,13),(4,8),(9,10),(12,14)],10);s.l([(5,9),(8,12),(10,14)],3,1)
s.p([(17,11),(19,5),(22,2),(24,6),(21,10),(18,14)],6)
s.p([(13,9),(12,5),(14,2),(16,6),(15,10)],7);s.p([(16,12),(17,7),(21,5),(21,9),(18,13)],7)
s.p([(18,14),(22,10),(27,9),(27,13),(23,16),(20,18)],6)
s.p([(13,9),(14,3),(16,6),(15,9)],8);s.p([(18,8),(22,3),(23,6),(21,9)],8)
s.p([(21,14),(26,10),(27,12),(24,14)],8);s.l([(14,5),(15,7),(15,9)],9,1);s.l([(20,8),(22,4)],9)
s.p([(20,20),(25,15),(28,15),(27,20),(22,23)],10);s.l([(22,21),(26,17)],3,1)
# Hestia: a miniature open brazier/lantern hanging from a sculpted loop.
s=begin('hearthbound_charm','4a3035 855036 bb803b e6ac52 ffe095 fff5cf 652b39 b43b39 f06d35 ffc152 fff6a8','51343a')
s.l([(11,6),(13,3),(18,3),(21,6),(20,9),(16,10),(12,9),(11,6)],1,3);s.l([(12,5),(14,3),(18,3),(20,5)],4)
s.p([(9,9),(22,9),(25,13),(24,24),(20,28),(12,28),(8,24),(7,13)],0)
s.p([(9,10),(22,10),(24,13),(21,15),(11,15),(8,13)],2);s.l([(9,10),(21,10),(23,12)],4,2)
s.p([(10,15),(22,15),(22,23),(19,25),(13,25),(10,22)],6)
s.p([(12,24),(11,20),(14,16),(15,18),(17,13),(21,18),(22,22),(19,25),(15,25)],7)
s.p([(13,23),(13,20),(17,16),(17,20),(20,18),(21,22),(19,24)],8)
s.p([(15,24),(15,21),(18,19),(19,22),(18,24)],10)
s.l([(9,14),(9,22),(12,25)],3,2);s.l([(23,14),(23,23),(20,26)],2,2)
s.p([(10,24),(22,24),(23,26),(19,28),(13,28),(9,26)],2);s.l([(10,25),(22,25)],4,2)
# Wyrmheart jade pendant: carved curling dragon, gold eye and milk-white jade highlights.
s=begin('jade_pendant','154f4b 24856a 48b98a 96e5ad d5f8bf 80593b c8a267 f7d998 277b7f 2faaaa','243b36')
s.l([(6,3),(8,8),(12,12),(15,14),(20,12),(24,7),(25,3)],5,3);s.l([(6,3),(8,8),(12,11),(15,13),(20,11),(24,6),(25,3)],7,1)
s.p([(14,11),(21,11),(27,15),(29,22),(24,27),(17,30),(9,26),(4,21),(6,15)],0)
s.p([(13,12),(21,12),(26,16),(27,21),(23,26),(16,28),(9,25),(6,20),(8,15)],2)
s.p([(8,15),(14,12),(21,12),(24,15),(17,17),(10,21),(6,20)],3)
s.p([(25,17),(27,21),(23,26),(16,28),(16,23),(21,21)],1)
# dragon snakes and cutout bevel
s.l([(22,16),(18,14),(13,17),(11,20),(13,24),(19,24),(21,21),(19,19),(16,20)],0,3)
s.l([(22,16),(18,15),(14,17),(12,20),(14,23),(19,23),(20,21),(18,20),(16,21)],4,1)
s.p([(21,13),(24,16),(22,19),(19,18),(19,15)],3);s.dot(22,16,7);s.dot(22,17,0);s.l([(7,17),(12,14),(16,13)],4,2)
# Archer ring: angled slender gold ring crowned with a distinct sharp jade kite.
s=begin('jade_ring','55492d 987036 c8a34f e8ce81 f9ebba 14604f 25896e 51bd93 b8f6b7 deffe1','3c4935')
s.ring(14,19,11.8,8.7,3.8,30,[0,1,2,3,4]);s.l([(6,15),(6,18),(11,23),(15,24)],4,2)
s.p([(17,5),(26,3),(29,6),(27,12),(20,17),(15,13)],1)
s.p([(18,5),(26,4),(28,6),(26,11),(20,15),(17,12)],3)
s.p([(18,7),(26,5),(26,10),(20,14),(18,11)],5)
s.p([(18,7),(26,5),(22,9),(18,11)],8);s.p([(22,9),(26,5),(26,10),(20,14)],7)
s.l([(18,7),(25,5),(22,9)],9,1);s.dot(24,10,8);s.r((17,12,19,14),2)
# Twinwyrm bangle: broad split serpentine clasp with two articulated golden eyes.
s=begin('jade_bracelet','164c49 237861 3fbc8b 91e5bc d5ffe0 75512d bf8841 f4ce76 fff1bb','283e35')
s.ring(15,17,12.5,9.6,5.0,-30,[0,1,2,3,4]);s.l([(6,15),(8,12),(12,9),(17,8),(21,9)],4,2)
s.l([(5,22),(10,25),(15,26),(19,24)],1,2)
for i,(x,y) in enumerate([(7,16),(9,12),(13,10),(17,9),(22,10),(24,14),(24,18),(19,23),(14,25),(9,24)]):
    if i%2==0:s.l([(x-1,y-1),(x,y),(x+1,y+1)],3,2)
    else:s.dot(x,y,0)
s.p([(17,8),(22,4),(27,5),(29,9),(25,13),(22,11),(18,12)],0)
s.p([(18,8),(22,5),(27,6),(28,9),(25,11),(22,10),(19,11)],2);s.l([(19,8),(22,6),(25,6)],4,2)
s.p([(18,17),(22,15),(26,17),(27,21),(22,24),(19,22),(15,23)],0)
s.p([(18,18),(22,16),(25,18),(26,21),(22,23),(19,21),(16,22)],2);s.l([(19,18),(22,17),(25,18)],3,2)
s.dot(25,8,8);s.dot(24,9,5);s.dot(24,20,8);s.dot(23,21,5);s.l([(20,12),(22,13),(21,15)],7,2)
# Heavenstorm: a bold lightning silhouette, golden opal in cobalt frame, not a flat circle.
s=begin('thunder_pendant','3c345d 625f9b 6d80c8 88c4e8 bdefff 805238 c18a36 f4c85c fff1ad fffff0','3b3458')
s.l([(5,3),(7,7),(11,10),(14,11),(20,9),(24,5),(26,2)],5,3);s.l([(5,3),(8,7),(12,10),(14,10),(20,8),(24,5),(26,2)],8,1)
s.p([(15,9),(21,10),(26,13),(28,18),(24,24),(16,30),(8,26),(4,20),(6,15)],0)
s.p([(15,10),(21,11),(25,14),(26,18),(23,23),(16,28),(8,24),(6,20),(8,16)],2)
s.p([(14,11),(21,11),(23,14),(17,16),(9,20),(6,20),(8,16)],3)
s.p([(25,16),(26,18),(23,23),(16,28),(17,22),(21,20)],1)
s.l([(7,18),(9,14),(15,11),(20,12)],4,2)
s.p([(19,10),(11,17),(10,19),(15,19),(11,28),(24,18),(25,16),(19,16),(23,11)],5)
s.p([(19,10),(12,17),(16,17),(13,25),(23,17),(17,17),(22,11)],7)
s.l([(19,11),(15,16),(19,16),(15,22)],9,2);s.dot(11,13,4);s.dot(24,21,4)
# Frostcore ring: icy pointed asymmetric crystal, bright cyan/purple facets on silver band.
s=begin('frostcore_ring','374c6c 6683a3 99b8cc c8e4eb f1ffff 315b95 4a91d3 78c7fa c9f6ff 8d80da','333e61')
s.ring(14,19,11.8,8.8,4.0,29,[0,1,2,3,4])
s.l([(5,17),(6,20),(11,24),(14,25)],4,2)
s.p([(14,10),(17,3),(23,2),(29,8),(26,14),(22,19),(15,16)],5)
s.facet([(17,3),(23,2),(29,8),(26,14),(22,19),(15,16),(14,10)],(21,10),[5,6,7,8,4])
s.p([(14,10),(11,7),(10,12),(14,15),(18,15)],6);s.l([(11,8),(12,12),(15,14)],8,1)
s.p([(24,14),(27,13),(28,19),(24,20),(22,17)],7);s.l([(24,14),(26,14),(27,17)],8,1);s.dot(20,7,4)
# Lyre of Apollo: open sculpted musical instrument, opposite brass posts and string resonance.
s=begin('lyre_of_the_sun','5e4437 95622d cb9040 efbc64 fce090 fff5c4 7b4935 9d332c cd6e39','533d37')
s.p([(6,4),(10,2),(12,5),(9,9),(8,14),(11,21),(16,25),(21,21),(24,14),(23,9),(20,5),(22,2),(27,4),(27,9),(25,13),(26,18),(23,23),(18,27),(18,29),(12,29),(12,26),(8,23),(5,17),(5,11)],0)
s.l([(7,5),(10,4),(9,8),(7,12),(7,17),(10,22),(15,26),(20,24),(24,19),(25,15),(24,10),(23,6),(25,4)],2,3)
s.l([(7,4),(10,3),(9,7),(7,10),(7,15),(8,18)],5,2)
s.l([(22,4),(25,4),(24,7),(24,10),(25,13)],4,2);s.l([(8,10),(24,10)],3,3);s.l([(8,9),(24,9)],5,1)
for x,y in [(11,20),(14,23),(17,23),(21,20)]:s.l([(x,11),(x,y)],4,1)
s.p([(11,24),(16,26),(21,24),(20,27),(18,29),(12,29)],1);s.l([(12,26),(18,26),(20,25)],4,2);s.dot(14,27,5)
s.r((10,6,12,7),4);s.r((19,6,21,7),3)
# Dionysus goblet: shaped dark red wine surface inside silver-gold cup, hanging grape decoration.
s=begin('thyrsian_chalice','4b2a55 724076 a36b9d e2a7d3 f9d8f0 68412e b07c42 e6b95e ffe9a9 6f2449 c34472 b6e2a2','443147')
s.e((4,3,27,11),5);s.p([(5,7),(27,7),(25,15),(21,20),(18,21),(18,25),(24,27),(24,29),(7,29),(7,27),(14,25),(14,21),(9,19),(7,16)],5)
s.p([(6,8),(25,8),(24,14),(20,18),(17,20),(14,20),(10,18),(8,14)],1)
s.p([(7,8),(14,10),(13,18),(10,17),(8,13)],3);s.p([(20,10),(25,8),(24,14),(20,18),(17,20),(17,14)],0)
s.e((5,3,26,10),7);s.e((7,4,24,8),9);s.l([(8,5),(12,4),(18,4),(23,5)],10,2);s.l([(6,4),(12,3),(21,3),(26,5)],8)
s.r((14,20,17,26),6);s.l([(14,21),(14,25)],8);s.p([(9,27),(14,25),(18,25),(23,27),(21,28),(9,28)],7);s.l([(9,27),(22,27)],8)
s.l([(20,11),(24,12),(26,15)],11,1);s.e((23,11,27,15),2);s.e((21,15,25,19),1);s.e((25,15,28,18),3);s.dot(24,12,4);s.dot(22,16,4)
# Pandora's jar: an antique asymmetric lidded vessel, turquoise band, purple smoke peeking.
s=begin('pandoras_pithos','442e4e 73496d 9a7691 c6aabd e8d6dc 235c66 4192a0 88d1c5 bff0d6 845c32 d8b868 d9a1ee','4e354c')
s.p([(12,4),(15,3),(18,3),(19,5),(23,5),(25,8),(22,10),(23,13),(27,18),(28,24),(25,28),(21,29),(10,29),(5,25),(5,19),(8,14),(10,10),(7,8),(9,5)],0)
s.p([(10,10),(22,10),(22,13),(26,18),(26,23),(24,27),(20,28),(11,28),(7,24),(7,19),(10,14)],1)
s.p([(10,12),(15,11),(14,16),(11,19),(11,24),(14,27),(10,27),(7,24),(7,19)],2)
s.p([(20,12),(22,13),(26,18),(26,23),(24,27),(20,28),(20,20),(18,17)],0)
s.p([(8,16),(11,14),(22,14),(25,17),(24,19),(11,19),(7,21)],5)
s.l([(10,16),(14,16),(21,16),(24,17)],7,2);s.l([(9,22),(13,24),(20,24),(24,22)],6,2)
s.p([(9,5),(23,5),(25,8),(22,10),(10,10),(8,8)],9);s.l([(9,6),(23,6),(24,7)],10,2)
s.p([(14,4),(15,2),(18,2),(20,5),(14,5)],2);s.dot(16,3,4)
s.l([(13,11),(17,11),(19,13),(19,21)],11,2);s.r((17,16,19,20),10);s.dot(18,17,8)
# Fatebound spindle: distinct diagonal gold staff and amethyst thread skein.
s=begin('fatebound_spindle','382d53 64478b 9d72cf d4a7f8 ebcaff 765139 b68242 efc36d ffe9ad c0c5db','453654')
s.p([(5,26),(5,22),(23,5),(22,3),(26,2),(30,6),(29,9),(26,8),(9,28),(7,29)],5)
s.l([(7,26),(25,6)],7,3);s.l([(7,25),(24,6)],8,1);s.p([(23,5),(26,2),(29,6),(27,8)],8)
s.p([(9,14),(14,9),(20,8),(24,11),(24,17),(19,23),(13,24),(8,21)],1)
s.p([(10,14),(14,10),(20,9),(22,11),(22,14),(18,17),(12,18),(9,17)],2)
s.p([(10,20),(13,23),(18,22),(23,16),(22,12),(18,16),(16,19)],0)
for pts in [[(10,14),(13,17),(18,17),(23,13)],[(9,17),(13,20),(18,20),(23,16)],[(12,11),(15,14),(20,14),(22,11)]]:
    s.l(pts,3,2);s.l(pts[:2],4,1)
s.l([(18,21),(22,23),(25,22),(25,17),(23,15)],9,1);s.dot(15,12,4);s.dot(20,14,4)
# Tideward pearl: nacre sphere cradled in tidal gold-shell crescent, different from abyssal trophy.
s=begin('tideward_pearl','234d5c 25758a 43a8ac 80d9c5 c8f9e5 e8fffa 77512d b8894a e8be79 fff0b9','254d54')
s.e((5,4,25,24),0);s.e((6,4,24,23),1);s.e((7,5,21,20),2)
s.e((8,6,19,16),3);s.e((10,7,15,12),4);s.e((11,8,13,9),5)
s.l([(7,14),(10,18),(16,21),(22,18),(24,14)],3,2);s.dot(21,17,4)
s.p([(4,12),(9,14),(10,20),(16,23),(22,20),(24,12),(28,14),(29,20),(25,25),(16,29),(8,27),(3,22),(2,17)],6)
s.p([(4,13),(7,15),(9,22),(15,25),(22,22),(25,14),(28,16),(27,21),(23,25),(16,28),(9,26),(4,21)],7)
s.p([(4,13),(7,15),(9,22),(15,25),(16,28),(9,26),(4,21)],8)
s.l([(5,15),(6,20),(10,24),(15,26)],9,2);s.l([(24,17),(23,22),(20,24)],9,2)
s.l([(12,24),(16,26),(20,24)],9,1);s.dot(16,27,5)
# Elixir: a pear-shaped emerald-cyan flask, brass stopper and a tiny living sprig suspension.
s=begin('longevity_elixir','24535c 2b8190 49b9ad 8ee9c8 dbffe6 91704a cb9e59 f1d18b fff0c3 5da57b 287e4d','324e51')
s.p([(12,5),(20,5),(21,8),(20,11),(21,14),(26,18),(28,23),(25,27),(20,29),(11,29),(6,26),(4,22),(6,18),(11,14),(12,10),(11,8)],0)
s.p([(12,10),(20,10),(20,14),(25,18),(26,22),(24,26),(20,27),(11,27),(7,25),(6,22),(8,18),(12,14)],1)
s.p([(12,12),(15,12),(15,15),(9,19),(8,22),(10,25),(7,24),(6,22),(8,18),(12,14)],3)
s.p([(8,20),(13,18),(18,19),(24,17),(25,22),(23,25),(19,27),(11,26),(7,23)],2)
s.p([(8,21),(13,20),(18,21),(24,19),(25,22),(22,25),(19,26),(11,25),(7,23)],3)
s.l([(15,25),(15,22),(17,19),(17,16)],10,1);s.p([(16,21),(11,17),(11,20),(15,22)],9);s.p([(17,19),(21,16),(22,18)],9);s.dot(14,23,4)
s.l([(9,19),(12,16),(13,15)],4,2);s.l([(8,21),(8,23)],4,1);s.dot(21,25,4)
s.p([(11,8),(12,5),(20,5),(22,8),(20,10),(12,10)],5);s.p([(12,5),(20,5),(21,7),(19,8),(12,8)],7);s.l([(12,6),(19,6)],8,2)
s.r((14,2,18,4),6);s.l([(14,2),(17,2)],8)
# Hand-placed marks use the 64px pixel grid—no dithering/noise. 
# These are construction details: stitching, prongs, facets, glass reflections.
def hair(id,pts,col,width=1):
    s=arts[id];s.d.line(pts,fill=s.c(col),width=width)
def pin(id,pts,col):
    s=arts[id]
    for xy in pts:s.d.point(xy,fill=s.c(col))
def patch(id,pts,col):
    s=arts[id];s.d.polygon(pts,fill=s.c(col))
# Aegis woven border and two embroidered geometric motifs; lighter central fabric fold.
hair('aegis_mantle',[(23,23),(20,34),(16,43)],3)
hair('aegis_mantle',[(30,23),(28,34),(25,45)],4)
hair('aegis_mantle',[(43,20),(44,31),(48,42)],3)
hair('aegis_mantle',[(14,48),(20,45),(28,51),(39,50),(46,44),(53,50)],8)
pin('aegis_mantle',[(16,47),(22,46),(26,49),(33,51),(39,49),(44,46),(49,46),(51,48)],6)
# Signet: inner garnet bevel plane, fine-prong highlights and individual engraved strokes.
hair('sovereign_signet',[(35,19),(40,15),(46,16)],9)
hair('sovereign_signet',[(49,19),(47,25),(42,28)],7)
hair('sovereign_signet',[(38,21),(42,20),(44,22),(42,25)],8)
pin('sovereign_signet',[(31,13),(32,14),(51,14),(52,15),(10,39),(12,42),(16,47),(20,49)],5)
# Forgeheart: precisely etched mechanical plate seams, hot metal edge.
hair('forgeheart_gauntlet',[(31,14),(34,15),(36,13)],0)
hair('forgeheart_gauntlet',[(40,14),(44,15),(46,13)],0)
hair('forgeheart_gauntlet',[(49,19),(53,21),(52,24)],3)
hair('forgeheart_gauntlet',[(28,32),(33,40),(41,40),(45,35)],0)
hair('forgeheart_gauntlet',[(33,26),(37,26),(40,29)],8)
pin('forgeheart_gauntlet',[(25,25),(42,23),(20,43),(24,45),(37,47),(23,53)],4)
# Rose belt: clasp wire and fine loop stitching.
hair('cestus_of_desire',[(35,25),(40,20),(45,24),(50,20),(54,26)],11)
hair('cestus_of_desire',[(50,30),(46,35),(43,36)],4)
pin('cestus_of_desire',[(11,33),(13,36),(16,41),(19,44),(22,46),(26,48),(29,49),(33,48)],7)
# Wheat: individual kernel contours and vine leaf structure.
hair('harvest_ring',[(27,11),(26,20),(22,27),(18,34)],6)
hair('harvest_ring',[(34,9),(33,17),(29,23)],9)
hair('harvest_ring',[(17,30),(20,31),(22,27)],3)
pin('harvest_ring',[(27,8),(29,10),(35,12),(38,16),(25,17),(31,19),(18,27)],9)
# Hearth lantern: glazing inner edge, tiny highlights on bail.
hair('hearthbound_charm',[(25,11),(28,8),(35,8),(39,11)],4)
hair('hearthbound_charm',[(18,28),(18,39),(24,45)],4)
hair('hearthbound_charm',[(43,28),(44,38),(40,45)],7)
pin('hearthbound_charm',[(22,24),(40,24),(24,49),(39,49)],4)
# Distinct jade: carved scroll, bevel facets and polished bracelet seams.
hair('jade_pendant',[(20,28),(24,22),(33,21),(41,25)],4)
hair('jade_pendant',[(29,31),(34,27),(39,31),(36,36)],0)
pin('jade_pendant',[(20,35),(23,38),(25,40),(42,35),(40,40)],3)
hair('jade_ring',[(46,13),(51,17),(48,24)],3)
hair('jade_ring',[(40,18),(45,23),(49,20)],4)
pin('jade_ring',[(12,36),(15,42),(19,45),(23,47)],4)
hair('jade_bracelet',[(27,16),(25,22),(19,24)],4)
hair('jade_bracelet',[(18,31),(21,35),(28,38)],1)
hair('jade_bracelet',[(38,46),(43,41),(49,38)],3)
pin('jade_bracelet',[(13,29),(16,25),(18,43),(44,18),(46,20)],4)
# Thunder pendant lightning inset: fine hot core and metal bevel.
hair('thunder_pendant',[(39,23),(30,32),(35,32),(27,44)],4)
hair('thunder_pendant',[(20,29),(25,23),(31,22)],3)
hair('thunder_pendant',[(43,31),(40,39),(35,43)],1)
# Ice ring: extra pale bevels on angular gem; crisp reflection not glitter.
hair('frostcore_ring',[(37,11),(40,20),(35,25)],4)
hair('frostcore_ring',[(45,14),(48,21),(44,26)],3)
hair('frostcore_ring',[(34,30),(40,34),(45,32)],1)
pin('frostcore_ring',[(17,39),(18,43),(23,47),(27,49)],4)
# Lyre: small string-to-bridge and frame ornaments.
hair('lyre_of_the_sun',[(20,15),(20,41)],4)
hair('lyre_of_the_sun',[(42,16),(42,40)],4)
pin('lyre_of_the_sun',[(24,40),(28,41),(32,41),(36,41),(40,40)],4)
hair('lyre_of_the_sun',[(13,14),(16,18),(17,28)],5)
# Chalice: engraved gold collar, glint on rim and faceted amethyst stem.
hair('thyrsian_chalice',[(19,22),(23,24),(31,25),(40,24),(45,22)],4)
hair('thyrsian_chalice',[(23,28),(26,34),(31,36)],3)
pin('thyrsian_chalice',[(24,50),(29,51),(35,51),(40,50)],4)
# Pithos: narrow engraved lip and ceramic spiral.
hair('pandoras_pithos',[(23,19),(29,21),(37,20),(43,18)],3)
hair('pandoras_pithos',[(20,33),(24,28),(28,27),(33,30),(31,34),(27,34)],10)
hair('pandoras_pithos',[(36,41),(43,39),(46,35)],3)
# Thread: finer stitched strands and shaft cap.
hair('fatebound_spindle',[(23,27),(30,33),(38,31),(43,27)],4)
hair('fatebound_spindle',[(21,37),(30,43),(38,41)],4)
hair('fatebound_spindle',[(46,9),(51,7),(54,10)],8)
# Pearl: nacre band, asymmetrical gleam, etched shell lip.
hair('tideward_pearl',[(17,17),(20,14),(25,14),(30,16)],5)
hair('tideward_pearl',[(17,32),(26,39),(35,39),(44,31)],3)
hair('tideward_pearl',[(12,34),(16,43),(23,48),(32,50),(43,46),(51,39)],9)
# Elixir: narrow glass reflections and suspended green vein.
hair('longevity_elixir',[(19,37),(22,33),(26,30),(27,25)],4)
hair('longevity_elixir',[(32,46),(33,39),(37,35)],10)
hair('longevity_elixir',[(44,40),(42,47),(39,49)],4)
pin('longevity_elixir',[(30,46),(38,42),(43,45),(27,41)],4)
def rects(im):
    a={};out=[];pix=im.load()
    for y in range(N):
        runs=[];st=None
        for x in range(N+1):
            v=x<N and pix[x,y][3]>0
            if v and st is None:st=x
            elif not v and st is not None:runs.append((st,x));st=None
        for k in list(a):
            if k not in runs:out.append((k[0],a.pop(k),k[1],y))
        for k in runs:a.setdefault(k,y)
    for k,y in a.items():out.append((k[0],y,k[1],N))
    return out
manifest=[];captures=[]
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def record(path,output,kind):
    p=path.relative_to(ROOT);bp=BACKUP/p
    src=bp if bp.exists() else path
    manifest.append(dict(path=str(p).replace('\\','/'),sha256Before=digest(src),sha256After=digest(output),kind=kind))
def stage_img(path,im):
    out=STAGE/path.relative_to(ROOT);out.parent.mkdir(parents=True,exist_ok=True);im.save(out);record(path,out,'texture')
def stage_json(path,d):
    out=STAGE/path.relative_to(ROOT);out.parent.mkdir(parents=True,exist_ok=True);out.write_text(json.dumps(d,indent=2)+'\n',encoding='utf8');record(path,out,'relief')
for name,s in arts.items():
    p=AS/'textures/item/p132'/f'{name}.png';im=s.finish();old=Image.open(BACKUP/p.relative_to(ROOT) if (BACKUP/p.relative_to(ROOT)).exists() else p).convert('RGBA')
    stage_img(p,im);captures.append((name,old,im))
    m=AS/'models/item/p132'/f'{name}_relief.json'
    if m.exists():
        original=json.loads(m.read_text());old_e=original['elements'][0];depth=old_e['to'][2]-old_e['from'][2]
        r=rects(im);assert len(r)<=200,(name,len(r))
        elements=[]
        for x0,y0,x1,y1 in r:
            uv=[x0/4,y0/4,x1/4,y1/4];side={'texture':'#side','uv':[0,0,16,16]}
            elements.append({'from':[x0/4,(N-y1)/4,8-depth/2],'to':[x1/4,(N-y0)/4,8+depth/2],'faces':{'north':{'texture':'#front','uv':uv},'south':{'texture':'#front','uv':uv},'up':side,'down':side,'east':side,'west':side}})
        original['elements']=elements
        # GUI-only lighting; intended brightness in compact inventory aligned to original held/worn model.
        original['gui_light']='front'
        stage_json(m,original)
        sm=AS/'textures/item/p132'/f'{name}_side.png'
        side=Image.new('RGBA',(8,8));sd=ImageDraw.Draw(side)
        for i,c in enumerate([s.palette[3],s.palette[2],s.palette[1],s.palette[0]]):sd.rectangle((0,2*i,7,2*i+1),fill=color(c))
        stage_img(sm,side)
assert len(arts)==17
OUT.mkdir(parents=True,exist_ok=True)
# Inventory scale preview on charcoal plus title, with original and revised full 32px nearest pixel rendering, and native-size row.
w,h=900,math.ceil(len(arts)/4)*140+36;sheet=Image.new('RGBA',(w,h),'#24272e');d=ImageDraw.Draw(sheet)
font=ImageFont.load_default()
d.text((10,8),'EverTerra | accessory inventory art — original left / revised right',fill='#f4d9a3',font=font)
for i,(name,old,new) in enumerate(captures):
    x=(i%4)*225+5;y=(i//4)*140+36
    d.rounded_rectangle((x,y,x+214,y+126),radius=4,fill='#333942',outline='#4a535e')
    d.text((x+6,y+5),str(i+1),fill='#fff3d9',font=font)
    for j,im in enumerate([old,new]):
        show=im.resize((80,80),Image.Resampling.NEAREST);sheet.alpha_composite(show,(x+19+j*95,y+23))
        sheet.alpha_composite(im.resize((16,16),Image.Resampling.NEAREST),(x+23+j*95,y+105));sheet.alpha_composite(im.resize((32,32),Image.Resampling.NEAREST),(x+44+j*95,y+95))
sheet.save(OUT/'changes-before-after.png')
(OUT/'manifest.json').write_text(json.dumps(manifest,indent=2)+'\n',encoding='utf8')
if '--apply' in sys.argv:
    for m in manifest:
        p=ROOT/m['path'];src=STAGE/m['path'];bak=BACKUP/m['path'];bak.parent.mkdir(parents=True,exist_ok=True)
        if not bak.exists():shutil.copy2(p,bak)
        shutil.copy2(src,p);assert digest(p)==m['sha256After']
print('Original accessory art:',len(arts),'icons;',len(manifest),'files;', 'applied' if '--apply' in sys.argv else 'stage only')
