"""Six hand-authored native 3D Olympus accessory models.
Voxel mesh elements and deterministic 256 px material atlases; no external assets.
Run from EverTerra Next root.
"""
from pathlib import Path
import math, random, struct, zlib, json
ROOT=Path("src/main/resources/assets/everterra_next")
IDS=("aegis_mantle","sovereign_signet","forgeheart_gauntlet","cestus_of_desire","harvest_ring","hearthbound_charm")
# material cells: gold, gold dark, bright rim, deep, body, body dark, jewel,
# jewel shadow, emissive core, engraving, leather, soft, silver, bronze, accent, shadow
PALETTES={
 "aegis_mantle": ["C99A47","78562D","FFF1B1","24304A","D5DDEE","7F91B1","2E77CA","19437E","8CEEFF","B89458","4C526B","9AB6D0","C7D8EA","967042","293D63","30364E"],
 "sovereign_signet":["DBB454","886032","FFF2B3","40293C","C9C1D7","716181","A26DDD","663A93","DDADFF","B78D57","694052","DEC9EC","E9DFE9","977145","D48CD0","4B365F"],
 "forgeheart_gauntlet":["C98A4C","683B23","FFD089","232328","55525A","303138","D4531F","772A18","FFE173","C67B39","504035","7D614D","A0A1B2","A96136","FC7535","2A2226"],
 "cestus_of_desire":["D9A473","8F5848","FFE9CC","4C2639","D27F9D","843D65","E95B87","9B325A","FFA8CC","D0957E","6D3E54","F6B4C7","E9CFD2","AA6959","F1B4A3","603047"],
 "harvest_ring":["D0AF4A","75642C","FFF0A1","394622","7E9C3A","456C2E","6CB64E","26623B","C9F88B","B79241","776035","C0D16C","E3DFAB","947238","C78A36","3C4C27"],
 "hearthbound_charm":["D7AD58","84512C","FFF2A7","492B22","7C4232","502C25","F38322","AC3A16","FFE37E","C19552","6F4932","E5A76D","F6D7A1","A86E3F","FFB347","522920"]
}
MAT=("gold","bronze","rim","dark","body","sub","gem","facet","core","engrave","leather","soft","silver","warm","accent","shadow")
INDEX={k:i for i,k in enumerate(MAT)}
def rgb(h):return tuple(int(h[i:i+2],16) for i in (0,2,4))
def png(path,w,h,pixels):
    def chunk(tag,data):return struct.pack(">I",len(data))+tag+data+struct.pack(">I",zlib.crc32(tag+data)&0xffffffff)
    raw=b"".join(b"\0"+bytes(pixels[y*w*4:(y+1)*w*4]) for y in range(h))
    path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
def atlas(id):
    pal=[rgb(h) for h in PALETTES[id]];rng=random.Random(id);out=bytearray()
    for y in range(256):
        for x in range(256):
            cell=(y//64)*4+x//64;u=x%64;v=y%64;base=pal[cell]
            metal=cell in (0,1,2,9,12,13)
            crystal=cell in (6,7,8,14)
            cloth=cell in (4,5,10,11)
            if metal:
                # Brushed gold with broad pale reflections and low edge oxidization.
                gloss=.17*math.exp(-((u/64-.29)*5)**2)-.12*math.exp(-((u/64-.90)*7)**2)
                grain=.018*math.sin(v*.78+u*.13)+.012*math.sin(v*2.05)
                edge=.052 if u in (2,3,60,61) else 0
                k=1+gloss+grain+edge-.08*(v/64)+rng.uniform(-.018,.018)
            elif crystal:
                # Facet crossings, saturated dark edges and soft internal light veins.
                a=((u//16+v//16)%3-1)*.085
                vein=.14 if abs((u*.83-v+24)%28-14)<1.15 else 0
                center=.18*math.exp(-((u-27)**2+(v-21)**2)/950)
                k=.87+a+vein+center+rng.uniform(-.025,.025)
            elif cloth:
                weave=.020*math.cos(u*1.57)*math.sin(v*1.57)
                broad=.095*math.cos(u/64*math.pi)-.065*(v/64)
                k=1+weave+broad+rng.uniform(-.012,.012)
            else:
                k=.94+.08*math.cos(u/64*math.pi)+rng.uniform(-.028,.028)
            out.extend([max(0,min(255,round(c*k))) for c in base]+[255])
    png(ROOT/"textures/item"/(id+"_atlas.png"),256,256,out)
def uv(mat):
    i=INDEX[mat];x=(i%4)*4;y=(i//4)*4;return [round(x+.08,3),round(y+.08,3),round(x+3.92,3),round(y+3.92,3)]
def n(v):return round(v,4)
class Mesh:
    def __init__(self,id):self.id=id;self.elements=[]
    def box(self,x1,y1,z1,x2,y2,z2,mat,*,rot=None,origin=None,em=0,side=None,top=None,bottom=None,front=None):
        if not(x2>x1 and y2>y1 and z2>z1):raise ValueError((self.id,x1,y1,z1,x2,y2,z2))
        faces={face:{"uv":uv(m),"texture":"#atlas"} for face,m in
          (("north",front or mat),("south",mat),("west",side or mat),("east",side or mat),("up",top or mat),("down",bottom or side or mat))}
        d={"from":[n(x1),n(y1),n(z1)],"to":[n(x2),n(y2),n(z2)],"faces":faces}
        if rot:
            axis,angle=rot
            if angle not in (-45,-22.5,0,22.5,45):raise ValueError(rot)
            d["rotation"]={"origin":[n(x) for x in (origin or ((x1+x2)/2,(y1+y2)/2,(z1+z2)/2))],"axis":axis,"angle":angle,"rescale":False}
        if em:d["light_emission"]=em;d["shade"]=False
        self.elements.append(d)
    def center(self,x,y,z,w,h,d,mat,**kw):self.box(x-w/2,y-h/2,z-d/2,x+w/2,y+h/2,z+d/2,mat,**kw)
    def xy_ring(self,cx,cy,z,r,w,depth,mat,*,count=16):
        for j in range(count):
            a=2*math.pi*j/count;deg=j*360/count+90
            length=2*r*math.sin(math.pi/count)*1.19;ww,hh=length,w
            turn=(deg+180)%360-180
            while turn>45:turn-=90;ww,hh=hh,ww
            while turn< -45:turn+=90;ww,hh=hh,ww
            self.center(cx+math.cos(a)*r,cy+math.sin(a)*r,z,ww,hh,depth,mat,rot=("z",round(turn*2)/2),side="bronze",top="rim")
    def belt_loop(self,cx,y,cz,rx,rz,h,thick,mat):
        for j in range(16):
            a=j*math.pi/8;x=cx+rx*math.cos(a);z=cz+rz*math.sin(a)
            d=math.hypot(rx*math.sin(a),rz*math.cos(a))
            length=2*d*math.sin(math.pi/16)*1.20
            # segment tangent to elliptical waist loop in x/z
            ang=math.degrees(math.atan2(-rz*math.cos(a),-rx*math.sin(a)))
            turn=round(ang/22.5)*22.5;w,dep=length,thick
            while turn>45:turn-=90;w,dep=dep,w
            while turn< -45:turn+=90;w,dep=dep,w
            self.center(x,y,z,w,h,dep,mat,rot=("y",turn),side="sub",top="rim")
    def diamond(self,x,y,z,size,depth,metal="gold",gem="gem",em=0):
        self.center(x,y,z,size,size,depth,metal,rot=("z",45),side="bronze",top="rim")
        self.center(x,y,z-depth*.52,size*.72,size*.72,depth*.52,gem,rot=("z",45),side="facet",top="core",em=em)
    def save(self,gui,scale=.94):
        root=ROOT/"models/item";root.mkdir(parents=True,exist_ok=True)
        display={
         "gui":{"rotation":gui,"translation":[0,0,0],"scale":[scale]*3},
         "ground":{"rotation":[0,0,0],"translation":[0,2,0],"scale":[.52]*3},
         "fixed":{"rotation":[12,0,0],"translation":[0,0,0],"scale":[.96]*3},
         "firstperson_righthand":{"rotation":[16,-28,14],"translation":[0,1.2,1],"scale":[.73]*3},
         "firstperson_lefthand":{"rotation":[16,28,-14],"translation":[0,1.2,1],"scale":[.73]*3},
         "thirdperson_righthand":{"rotation":[8,18,0],"translation":[0,2,0],"scale":[.64]*3},
         "thirdperson_lefthand":{"rotation":[8,-18,0],"translation":[0,2,0],"scale":[.64]*3}}
        model={"ambientocclusion":False,"gui_light":"side","textures":{"atlas":"everterra_next:item/"+self.id+"_atlas","particle":"everterra_next:item/"+self.id+"_atlas"},"elements":self.elements,"display":display}
        (root/(self.id+"_3d.json")).write_text(json.dumps(model,separators=(",",":")),encoding="utf-8")
        (root/(self.id+".json")).write_text(json.dumps({"parent":"everterra_next:item/"+self.id+"_3d"},separators=(",",":")),encoding="utf-8")
        items=ROOT/"items";items.mkdir(parents=True,exist_ok=True)
        (items/(self.id+".json")).write_text(json.dumps({"model":{"type":"minecraft:model","model":"everterra_next:item/"+self.id+"_3d"}},separators=(",",":")),encoding="utf-8")
        atlas(self.id);print(self.id,len(self.elements),"native elements; 256x256 textured material atlas")
# Athena: broad pale temple cape, navy pleats, gold hem, owl relief with twin sapphire clasps.
m=Mesh(IDS[0])
for j in range(11):
    y=.9+j*1.13;w=4.2+(j/10)*5.2;h=1.15
    # Thick curved cloth core and separate shallow sculpted folds.
    m.box(8-w/2,y,7.2+(.45*j/10),8+w/2,y+h,8.5+(.45*j/10),"body",side="sub",top="soft")
    for side in (-1,1):
        x=8+side*(w/2-.18);m.center(x,y+.56,7.12+.04*j,.38,h,.55,"gold",side="bronze")
    for jfold,xoff in enumerate((-.30,-.10,.12,.31)):
        x=8+w*xoff;z=7.0-.32*math.sin(jfold*1.6+j*.18)
        m.center(x,y+.55,z,max(.33,w*.12),h,.46,"accent" if jfold in (0,3) else "sub",side="dark")
m.box(3.3,12.6,6.9,12.7,13.5,9.0,"gold",side="bronze",top="rim")
for x in (3.9,12.1):
    m.diamond(x,13.2,6.85,1.35,.62,"gold","gem",3)
m.box(5.9,13.3,7.1,10.1,14.1,8.5,"dark",side="bronze",top="rim")
# Owl head, wings and feather rows as true raised inlay rather than a flat printed icon.
m.center(8,9.55,6.35,3.0,1.65,.48,"gold",side="bronze");m.center(8,8.2,6.28,2.4,1.9,.55,"gold",side="dark")
for x in (6.8,9.2):m.diamond(x,10.02,6.0,.87,.47,"rim","gem",5)
m.diamond(8,9.2,5.98,.45,.35,"bronze","core",3)
for sign in (-1,1):
    for k in range(4):
        m.center(8+sign*(1.8+k*.27),8.95-k*.46,6.23,1.35,.43,.45,"rim" if k%2==0 else "gold",rot=("z",sign*-22.5),side="bronze")
m.save([8,18,-3],.99)
# Hera: broad white-gold crown signet, amethyst cabochon and step-beveled setting.
m=Mesh(IDS[1]);m.xy_ring(8,6.85,8,4.05,1.03,1.92,"gold")
m.xy_ring(8,6.85,7.0,4.06,.35,.38,"rim")
m.xy_ring(8,6.85,9,4.06,.35,.38,"bronze")
m.center(8,11.05,8,4.75,1.55,2.65,"bronze",top="rim",side="gold")
m.center(8,11.6,7.25,3.95,2.42,1.93,"gold",side="bronze",top="rim")
m.diamond(8,11.95,6.37,2.25,1.2,"rim","gem",2)
for x in (-1,1):
    m.diamond(8+x*1.75,11.6,6.42,1.02,.53,"gold","facet",1)
    m.center(8+x*1.65,13.12,7.1,.55,.72,.65,"rim",rot=("z",x*22.5),top="core")
m.center(8,13.62,7.1,.7,.78,.75,"rim",top="core")
m.save([18,28,-5],1.0)
# Hephaestus: forge gauntlet with thick cuff, staggered finger plates and inset ember.
m=Mesh(IDS[2])
m.box(4,1.1,6.0,11.8,4.0,10.4,"dark",side="warm",top="bronze")
for y in (1.4,2.25,3.2):m.center(7.9,y,8.15,8.3,.28,4.8,"gold",side="bronze",top="rim")
m.box(4.65,3.6,6.3,11.1,9.8,9.9,"leather",side="dark")
for j in range(3):
    m.center(7.9,5+j*1.37,6.15,6.55,.9,1.1,"warm",side="bronze",top="rim")
    m.center(7.9,5+j*1.37,5.54,5.55,.25,.20,"gold",side="sub")
# Segmented fingers with distinct varying lengths and knuckle overlays.
for x,length in ((5.35,3.25),(7.05,4.2),(8.75,4.55),(10.45,3.65)):
    m.center(x,10.2+length*.36,8.15,1.35,length*.74,2.0,"dark",side="body")
    for j in range(3):
        yy=10.15+j*length*.29;m.center(x,yy,7.12-.1*j,1.5,.74,1.0,"warm",side="bronze",top="rim")
        m.center(x,yy+.22,6.52-.1*j,1.15,.17,.20,"gold",side="bronze")
    m.center(x,10.0,6.8,1.55,.74,1.35,"gold",side="bronze",top="rim")
m.center(3.75,7.4,8.05,1.4,3.3,1.9,"leather",rot=("z",-22.5),side="dark")
for j in range(2):m.center(3.25+j*.23,7.35+j*.9,7.0,1.55,.88,1.2,"warm",rot=("z",-22.5),side="bronze",top="rim")
m.diamond(7.9,7.25,5.5,1.95,.75,"gold","core",8)
for x in (6.1,9.7):m.center(x,7.25,5.64,.22,2.45,.26,"accent",em=5,rot=("z",22.5 if x<8 else -22.5))
m.save([15,28,-11],.96)
# Aphrodite: rose-satin sculpted belt loop with gilded links, raised heart clasp and hanging ribbon.
m=Mesh(IDS[3]);m.belt_loop(8,8.5,8,5.1,3.7,1.75,.92,"body")
m.belt_loop(8,9.36,8,5.16,3.75,.27,.42,"gold")
m.belt_loop(8,7.65,8,5.16,3.75,.27,.42,"gold")
for j in range(8):
    a=(j+.5)*math.pi/4
    m.center(8+5.2*math.cos(a),8.48,8+3.76*math.sin(a),.58,1.0,.59,"gold",top="rim")
m.center(8,8.5,3.45,3.25,2.55,1.18,"gold",side="bronze",top="rim")
# Heart: two beveled lobes and pointed central diamond, embossed rosy facets.
for s in (-1,1):
    m.center(8+s*.64,8.98,2.77,1.37,1.25,.55,"rim",rot=("z",s*22.5))
    m.center(8+s*.58,9.0,2.45,1.0,.93,.42,"gem",rot=("z",s*22.5),side="facet",top="core")
m.diamond(8,8.22,2.72,1.6,.48,"rim","gem",4)
for s in (-1,1):
    for j in range(5):
        m.center(8+s*(1.38+j*.16),7.1-j*.55,4.4+j*.16,1.02,.66,.42,"body",rot=("z",s*22.5),side="sub")
        if j==4:m.center(8+s*(1.38+j*.16),7.1-j*.55,4.12+j*.16,.97,.18,.2,"rim")
m.save([30,30,-4],.99)
# Demeter: slim gold circlet, raised wheat stalk, emerald seed and laurel leaves.
m=Mesh(IDS[4]);m.xy_ring(8,6.85,8,4.15,.83,1.34,"gold")
m.xy_ring(8,6.85,7.30,4.15,.29,.32,"rim")
for j in range(12):
    a=(j+.5)*math.pi/6
    m.diamond(8+4.0*math.cos(a),6.85+4.0*math.sin(a),6.95,.60,.25,"gold","gem",2)
# wheat cluster crown
m.center(8,11.1,7.7,2.9,1.05,1.65,"bronze",top="rim")
m.diamond(8,11.2,6.72,1.28,.62,"gold","gem",3)
for sign in (-1,0,1):
    x=8+sign*1.26;m.center(x,12.24,7.15,.22,2.8,.31,"gold",rot=("z",sign*-22.5) if sign else None)
    for j in range(3):
        yy=11.95+j*.61;xx=x+sign*.14*j
        for k in (-1,1):m.center(xx+k*.29,yy,6.95,.38,.62,.42,"rim" if j==2 else "warm",rot=("z",k*-45),side="gold")
for sign in (-1,1):
    m.center(8+sign*2.45,10.85,6.85,.6,1.8,.5,"gem",rot=("z",sign*45),side="facet",top="core")
m.save([19,24,0],.97)
# Hestia: hexagonal bronze hearth pendant, layered faceted ember suspended inside open frame.
m=Mesh(IDS[5]);m.xy_ring(8,7.35,8.15,4.55,.85,1.92,"gold")
m.xy_ring(8,7.35,7.15,4.55,.30,.35,"rim")
m.xy_ring(8,13.42,8.2,1.0,.38,1.1,"bronze",count=16)
m.center(8,12.18,8.1,.9,1.2,1.24,"gold",top="rim")
m.center(8,2.65,8.2,2.3,.7,1.6,"warm",side="gold")
# outer flame and inner luminous ember, sculpted in depth rather than flat icon.
for x,y,z,w,h,d,mat in [(8,5.08,7.9,3.3,2.5,2.25,"facet"),(7.15,6.65,7.76,2.0,2.4,2.1,"gem"),(8.55,7.1,7.9,2.0,3.35,2.0,"gem"),(8.85,9.0,7.94,1.24,2.65,1.3,"accent"),(8.58,10.38,8.1,.64,1.2,.73,"accent")]:
    m.center(x,y,z,w,h,d,mat,side="facet",top="core",rot=("z",-22.5) if y>=8 else None,em=4 if mat=="gem" else 0)
for x,y,w,h in ((8,5.15,1.7,2.1),(8.1,6.5,1.1,2.7),(8.35,7.85,.62,1.6)):
    m.center(x,y,6.67,w,h,.65,"core",side="accent",em=9)
for x in (3.45,12.55):m.diamond(x,7.35,7.0,.92,.33,"gold","gem",3)
m.save([9,24,-5],.98)
