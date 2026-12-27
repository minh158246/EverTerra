"""Original Olympian wearable texture atlas, fallback equipment skins and 3D item models."""
from pathlib import Path
import struct,zlib
class Image:
    def __init__(self,size):
        self.w,self.h=size
        self.p=bytearray(self.w*self.h*4)
    @classmethod
    def new(cls,mode,size):return cls(size)
    def load(self):return self
    def __getitem__(self,xy):
        x,y=xy;i=4*(y*self.w+x);return tuple(self.p[i:i+4])
    def __setitem__(self,xy,c):
        x,y=xy;i=4*(y*self.w+x);self.p[i:i+4]=bytes(c)
    def save(self,path):
        def chunk(t,b):return struct.pack(">I",len(b))+t+b+struct.pack(">I",zlib.crc32(t+b)&0xffffffff)
        raw=b"".join(b"\0"+self.p[y*self.w*4:(y+1)*self.w*4] for y in range(self.h))
        path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",self.w,self.h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
class ImageDraw:
    class Draw:
        def __init__(self,im):self.im=im
        def rectangle(self,xy,fill):
            x,y,x2,y2=xy
            for yy in range(y,y2+1):
                for xx in range(x,x2+1):self.im[xx,yy]=fill
import random,json,math
R=Path("src/main/resources/assets/everterra_next")
for d in ["textures/item","textures/entity/equipment","textures/entity/equipment/humanoid","textures/entity/equipment/humanoid_baby","textures/entity/equipment/humanoid_leggings","equipment","items","models/item"]:
    (R/d).mkdir(parents=True,exist_ok=True)
palette=[(224,177,72),(113,76,38),(151,93,46),(43,70,95),(36,124,153),(232,224,200),(38,39,48),(149,26,40),(179,102,52),(246,152,49),(76,89,98),(172,192,196),(181,232,241),(91,64,42),(85,13,28),(43,188,164)]
im=Image.new("RGBA",(256,256));px=im.load()
for m,(r,g,b) in enumerate(palette):
    rr=random.Random(917+m*211)
    for y in range(64):
        for x in range(64):
            grad=1.04+.09*math.cos((y+x*.3)*.23)+.04*math.sin(x*.53)+rr.uniform(-.055,.055)
            if x%13==0 or y%17==0:grad*=.94
            if m in [0,4,5,8,9,11,12,15]:grad+=.04*math.exp(-((x-24)/8)**2)
            ox=m%4*64;oy=m//4*64
            px[ox+x,oy+y]=tuple(max(0,min(255,int(q*grad))) for q in (r,g,b))+(255,)
im.save(R/"textures/entity/equipment/olympian_armor_atlas.png")
im.save(R/"textures/item/olympian_armor_material.png")
names=["owlcrest_helm","warborn_plate","divine_forged_greaves","talaria"]
# Vanilla UV fallback is painted independently from the custom renderer.
def c(m,f=1):return tuple(min(255,int(v*f)) for v in palette[m])+(255,)
def fallback(kind):
    im=Image.new("RGBA",(128,64));d=ImageDraw.Draw(im)
    def rect(x,y,x2,y2,m,f=1):d.rectangle((2*x,2*y,2*x2-1,2*y2-1),fill=c(m,f))
    if kind==0:
        rect(0,0,32,8,3);rect(0,8,32,13,3)
        for x in [0,8,16,24]:rect(x,8,x+8,9,0)
        rect(8,11,16,12,0);rect(8,12,10,16,0);rect(14,12,16,16,0)
        rect(10,9,12,10,4);rect(12,9,14,10,4)
    elif kind==1:
        rect(16,16,40,32,6);rect(40,16,56,24,2)
        rect(20,20,28,25,2);rect(20,20,28,21,0)
        for y in [25,27,29]:rect(20,y,28,y+1,2)
        rect(20,30,28,32,7);rect(24,30,26,31,0)
        for x in [40,44,48,52]:rect(x,20,x+4,21,0)
    elif kind==2:
        rect(16,16,40,32,6);rect(20,29,28,32,8)
        rect(0,16,16,32,6)
        for x in [0,4,8,12]:rect(x,20,x+4,23,10);rect(x,24,x+4,26,8);rect(x,26,x+4,29,10)
        rect(5,20,7,23,9);rect(5,24,7,25,9)
    else:
        rect(0,26,16,32,13)
        for x in [0,4,8,12]:rect(x,26,x+4,27,5);rect(x,28,x+4,31,11);rect(x,31,x+4,32,0)
        rect(5,27,7,29,4)
    # mild subtle original texture detail, no reused vanilla art
    rr=random.Random(420+kind);data=im.load()
    for y in range(64):
        for x in range(128):
            a=data[x,y]
            if a[3]:f=rr.uniform(.92,1.08);data[x,y]=tuple(min(255,int(t*f)) for t in a[:3])+(255,)
    return im
def write(path,data):path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
for k,n in enumerate(names):
    a=fallback(k)
    layer="humanoid_leggings" if k==2 else "humanoid"
    a.save(R/f"textures/entity/equipment/{layer}/{n}.png")
    layers={layer:[{"texture":"everterra_next:"+n}]}
    if k!=2:
        a.save(R/f"textures/entity/equipment/humanoid_baby/{n}.png")
        layers["humanoid_baby"]=[{"texture":"everterra_next:"+n}]
    write(R/f"equipment/{n}.json",{"layers":layers})
# Item models use actual hollow 3D forms, same palette atlas as wearable mesh.
elements=[]
def box(m,x,y,z,w,h,d,rot=None,glow=False):
    tile_x=4*(m%4);tile_y=4*(m//4)
    f={n:{"uv":[tile_x+.18,tile_y+.18,tile_x+3.82,tile_y+3.82],"texture":"#material"} for n in ["down","up","north","south","west","east"]}
    el={"from":[round(x,3),round(y,3),round(z,3)],"to":[round(x+w,3),round(y+h,3),round(z+d,3)],"faces":f}
    if rot is not None:
        axis,angle=rot
        el["rotation"]={"origin":[round(x+w/2,3),round(y+h/2,3),round(z+d/2,3)],"axis":axis,"angle":angle,"rescale":False}
    if glow:el["light_emission"]=5
    elements.append(el)
def make(k):
    elements.clear()
    if k==0:
        # hollow open-face Attic helmet / owl mask
        box(3,3,7.2,3,10,4.4,10);box(3,2.55,4,4.4,1.1,5,8.8);box(3,12.35,4,4.4,1.1,5,8.8)
        box(3,3.2,4,12.3,9.6,4.8,1.1)
        box(0,2.4,7.3,2.35,11.2,.8,1.4);box(1,2.7,10.55,2.7,10.6,.6,10.6)
        box(5,7.6,4.8,1.9,.8,3.1,1)
        for s in [-1,1]:
            x=2.35 if s<0 else 12.2
            box(0,x,4.2,3,1.45,4.0,1.2)
            xx=4.15 if s<0 else 9.4
            box(4,xx,8.0,2.0,2.45,1.8,.9);box(12,xx+.6,8.5,1.65,1.1,.75,.4,glow=True)
            for j in range(3):
                box(5,xx+s*j*.55,9.75+j*.7,2.15,1.25,.6,.6,("z",22.5*s))
        for i in range(6):
            y=11.3+2.2*math.sin(math.pi*(i+.5)/6);z=3.4+i*1.55
            box(0,7.1,11.0,z,1.8,y-10.6,1.45)
            box(4,7.55,y+.25,z,.90,.8,1.4)
    elif k==1:
        box(6,4.15,2.8,4.9,7.7,10.4,6.0)
        box(2,3.95,8,4,8.1,4.8,1.5);box(0,3.8,12.5,3.8,8.4,.65,1.7)
        for j in range(4):box(2 if j%2==0 else 1,4.25+j*.12,6.9-j*.95,4.3,7.5-j*.24,.9,1.15)
        box(7,3.9,2.55,4.1,8.2,1.5,7.1);box(0,6.75,2.6,3.7,2.5,1.6,.65)
        box(14,7.0,9.1,3.25,2,2,.9,("z",45));box(7,7.55,9.65,2.9,.9,.9,.55,("z",45),True)
        for s in [-1,1]:
            x=.45 if s<0 else 11.3
            box(6,x+.3,8.0,5.1,4.2,4.8,5.8);box(2,x,11.35,4.3,4.25,2.2,6.7)
            box(0,x,13.3,4.2,4.25,.48,6.9);box(14,x+.25,9.5,4.55,3.75,1.8,6.2)
            box(0,x if s<0 else x+2.8,12.4,4.2,1.5,1.45,6.8,("z",s*22.5))
    elif k==2:
        box(6,2.15,12,5.1,11.7,2.7,5.8);box(8,2.1,13.7,4.6,11.8,1.1,6.7)
        box(9,6.8,12.9,4.0,2.4,1.6,1.1)
        for x in [2.4,8.4]:
            box(6,x,1.6,5.6,5.2,10.9,5.3);box(10,x-.12,7.5,4.6,5.45,5.0,1.5)
            box(8,x-.1,7.75,4.25,.68,4.8,.55);box(8,x+4.68,7.75,4.25,.68,4.8,.55)
            box(9,x+2.15,8.0,4,1,3.9,.55,glow=True)
            box(8,x-.18,5.1,4.35,5.5,2.65,1.5);box(10,x+.4,5.65,3.88,4.4,1.7,.70)
            box(9,x+1.75,6.05,3.65,1.7,.9,.6,glow=True)
            box(10,x,1.8,4.55,5.2,3.5,1.3);box(8,x-.12,1.65,4.2,5.44,.8,1.6)
    else:
        # paired boots with aerodynamic articulated feather silhouettes
        for s,x in [(-1,3.1),(1,8.5)]:
            box(13,x,4.4,5.4,4.4,5.4,4.65);box(11,x-.18,2.5,3.55,4.75,2.75,6.8)
            box(0,x-.28,2.1,3.4,4.95,.55,7.1);box(5,x-.15,9.2,5.2,4.7,.75,5)
            box(4,x+1.75,7.7,4.9,.9,1.15,.6,glow=True)
            mount=x-.6 if s<0 else x+4.0
            box(0,mount,6.15,7,.8,2.6,2.45)
            for j in range(5):
                wing=x-.72-j*.32 if s<0 else x+4.35+j*.32
                box(5,wing,7.05+j*.72,7.65+j*.43,.65,.61,2.8+j*.22,("y",s*22.5))
                box(12,wing+.08,7.13+j*.72,10.04+j*.44,.48,.45,.9,("y",s*22.5))
    name=names[k]
    display={"gui":{"rotation":[17,33,0],"translation":[0,0,0],"scale":[.92,.92,.92]},
      "ground":{"rotation":[0,0,0],"translation":[0,3,0],"scale":[.38,.38,.38]},
      "fixed":{"rotation":[0,180,0],"translation":[0,0,0],"scale":[.8,.8,.8]},
      "firstperson_righthand":{"rotation":[15,-22,0],"translation":[1,3,1],"scale":[.5,.5,.5]},
      "firstperson_lefthand":{"rotation":[15,22,0],"translation":[1,3,1],"scale":[.5,.5,.5]},
      "thirdperson_righthand":{"rotation":[0,-45,0],"translation":[0,2,1],"scale":[.42,.42,.42]},
      "thirdperson_lefthand":{"rotation":[0,45,0],"translation":[0,2,1],"scale":[.42,.42,.42]}}
    write(R/f"models/item/{name}_3d.json",{"ambientocclusion":False,"textures":{"material":"everterra_next:item/olympian_armor_material","particle":"everterra_next:item/olympian_armor_material"},"gui_light":"side","elements":elements,"display":display})
    write(R/f"items/{name}.json",{"model":{"type":"minecraft:model","model":"everterra_next:item/"+name+"_3d"}})
    print(name,len(elements),"elements")
for k in range(4):make(k)
