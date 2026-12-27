"""Original geometric Stygian bident and 3-D spell material atlas.
No image samples: deterministic geometry, dark stone/silver patina, pomegranate
facets and two independent animated soul veins. Run from project root.
"""
from pathlib import Path
import math,json,random,struct,zlib
ROOT=Path("src/main/resources/assets/everterra_next")
def cap(x):return max(0,min(255,round(x)))
def png(p,w,h,rows):
 def chunk(t,d):return struct.pack("!I",len(d))+t+d+struct.pack("!I",zlib.crc32(t+d)&0xffffffff)
 p.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack("!2I5B",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(b"".join(b"\0"+r for r in rows),7))+chunk(b"IEND",b""))
def mix(a,b,t):return tuple(cap(x*(1-t)+y*t) for x,y in zip(a,b))
def r4(x):return round(x,4)
faces=("north","south","east","west","up","down")
display=json.loads((ROOT/"models/item/hades_bident.json").read_text())["display"]
els=[]
def box(x,y,z,w,h,d,tile,angle=0,ax="z",emit=0):
 f=[r4(x-w/2),r4(y-h/2),r4(z-d/2)]; t=[r4(x+w/2),r4(y+h/2),r4(z+d/2)]
 assert all(-16<=a<=32 for a in f+t) and all(a<b for a,b in zip(f,t))
 u=(tile%4)*4;v=(tile//4)*4
 e={"from":f,"to":t,"faces":{side:{"uv":[u+.045,v+.045,u+3.955,v+3.955],"texture":"#light"} for side in faces}}
 if abs(angle)>.001:e["rotation"]={"origin":[r4(x),r4(y),r4(z)],"axis":ax,"angle":r4(angle),"rescale":False}
 if emit:e["light_emission"]=emit;e["shade"]=False
 els.append(e)
def segment(a,b,w,d,tile,z=8,emit=0,extend=.028):
 x=(a[0]+b[0])/2;y=(a[1]+b[1])/2;dx=b[0]-a[0];dy=b[1]-a[1]
 box(x,y,z,w,math.hypot(dx,dy)+extend,d,tile,math.degrees(math.atan2(-dx,dy)),emit=emit)
# Weighted haft and textured leather grip; dark steel rails instead of gold pipe.
box(8,5.2,8,.80,10.4,.93,0)
box(8,5.2,8,.63,10.2,.72,2,45,"y")
for s in (-1,1):
 box(8+s*.283,5.2,8,.13,9.4,.83,4)
 box(8,5.36,8+s*.495,.14,6.2,.085,8 if s<0 else 9,emit=11)
for j in range(9):
 y=1.48+j*.66
 box(8,y,8,.92,.34,.99,3,12 if j%2==0 else -12)
 box(8,y-.20,8,.96,.082,1.04,5)
for y,w,d in ((.35,1.04,1.10),(7.55,1.08,1.20),(9.42,1.20,1.23)):
 box(8,y,8,w,.29,d,4);box(8,y+.06,8,w*.78,.36,d*.83,2,45,"y")
# Lower spear pommel; sculpted obsidian and faint embossed red seed.
box(8,-.05,8,.54,.55,.68,0,45)
box(8,-.26,8,.29,.41,.43,5,45)
box(8,10.13,8,1.30,1.30,1.25,0,45)
box(8,10.13,8,.94,.94,1.39,15,45)
# Central pomegranate crystal with beveled dark rose facets and visible tiny heart.
box(8,10.13,8,.72,.77,1.48,11,45)
box(8,10.13,8,.52,.59,1.58,10,45,emit=12)
box(8,10.14,8,.24,.45,1.65,12,0,emit=14)
for s in (-1,1):
 box(8+s*.66,9.56,8,.48,.90,.92,2,signangle:=s*26)
 box(8+s*.66,9.56,8,.20,.63,1.08,4,signangle)
# Independently layered mirrored prongs, sweeping outward and returning inward.
path=[(.46,10.32),(1.20,10.73),(1.96,11.19),(2.58,11.87),(2.91,12.72),(2.96,13.61),(2.70,14.49),(2.27,15.35),(1.79,16.10),(1.46,16.75)]
for s in (-1,1):
 pts=[(8+s*x,y) for x,y in path]
 for i,(a,b) in enumerate(zip(pts,pts[1:])):
  f=i/(len(pts)-2);w=.84*(1-f)+.18;depth=1.27*(1-f)+.30
  # Chiseled dark core plus silvered lateral face and inner energy fracture.
  segment(a,b,w,depth,0,extend=.13)
  segment(a,b,w*.63,depth*.94,2,extend=.105)
  segment(a,b,w*.94,depth*.42,4,z=8,extend=.071)
  segment(a,b,w*.37,depth*1.05,7,z=8,extend=.051)
  segment(a,b,max(.072,w*.14),depth*.16,8 if s==-1 else 9,z=8-depth*.48,emit=13,extend=.030)
  segment(a,b,max(.072,w*.14),depth*.16,8 if s==-1 else 9,z=8+depth*.48,emit=13,extend=.030)
  if i in (1,3,5):
   x=(a[0]+b[0])/2;y=(a[1]+b[1])/2
   box(x+s*w*.37,y,8,w*.27,.32,depth*1.08,5,angle=s*(25+9*i))
 # taper tip, distinctly separate prongs: never a third blade.
 a=pts[-2];b=pts[-1];tip=(b[0]-s*.13,b[1]+.30)
 segment(b,tip,.12,.23,4)
 segment(b,tip,.072,.26,12 if s==-1 else 13,emit=15)
# Slightly reduce previous GUI transform to fit the taller sculpt.
display["gui"]["scale"]=[.78,.78,.78]
display["firstperson_righthand"]["scale"]=[.72,.72,.72]
display["firstperson_lefthand"]["scale"]=[.72,.72,.72]
model={"ambientocclusion":False,"gui_light":"side","textures":{"light":"everterra_next:item/hades_bident_light","particle":"everterra_next:item/hades_bident_side"},"elements":els,"display":display}
(ROOT/"models/item/hades_bident.json").write_text(json.dumps(model,separators=(",",":"))+"\n")
palette=[((8,9,13),(50,51,63)),((30,32,42),(126,135,146)),((16,15,26),(66,62,81)),((16,18,24),(65,58,65)),((38,42,57),(174,182,194)),((44,31,28),(149,111,74)),((8,10,18),(39,47,55)),((10,26,24),(50,121,93)),((8,38,27),(113,255,190)),((28,10,48),(188,137,255)),((49,4,21),(243,53,96)),((24,4,15),(124,29,57)),((10,63,43),(204,255,225)),((48,14,79),(230,192,255)),((70,75,88),(232,237,243)),((21,8,29),(122,56,138))]
rows=[]
frames=16;T=32;W=T*4
for f in range(frames):
 for y in range(W):
  row=bytearray()
  for x in range(W):
   tile=(y//T)*4+x//T;u=(x%T)/T;v=(y%T)/T
   q=.5+.5*math.sin(u*33+v*57+2.7*math.sin(v*18))
   grain=.5+.5*math.cos(u*93-v*53)
   facet=.5+.5*math.sin((u*4+v*3)*math.tau+math.cos(v*12))
   if tile in (8,9,12,13):
    # Staggered phases: left green and right violet each pulse independently.
    pulse=.53+.47*math.sin(math.tau*f/frames+(0 if tile in (8,12) else 2.6)+v*3)
    seam=(1-abs(math.sin(u*17+v*26+math.sin(v*14)*2)))**4
    t=max(.15,min(1,.25+.37*pulse+.55*seam))
   elif tile in (10,11,15):
    t=.17+.53*facet+.18*q+.10*math.sin(math.tau*f/frames+u*7)
   else:
    t=.17+.44*q+.11*grain+.17*facet
    if tile in (0,2,6,7):
     vein=(1-abs(math.sin(u*18-v*21+3*math.sin(v*10))))**15
     t+=.20*vein
   rgb=mix(*palette[tile],max(0,min(1,t)))
   row.extend((*rgb,255))
  rows.append(bytes(row))
tex=ROOT/"textures/item"
png(tex/"hades_bident_light.png",W,W*frames,rows)
png(tex/"hades_bident_side.png",W,W,rows[:W])
(tex/"hades_bident_light.png.mcmeta").write_text(json.dumps({"animation":{"width":W,"height":W,"frametime":2,"interpolate":True}})+"\n")
print("Bident:",len(els),"independent elements,",W,"px,",frames,"two-phase texture frames",flush=True)
# Separate 2048 x 2048 world spell atlas. 4x4 tiles, preserving native mesh UV
# material selection. Matte obsidian/dark water, ghost fissures and black gate.
T=512;W=T*4
base=[(5,10,14),(13,8,27),(5,21,17),(11,13,20),(49,31,17),(5,30,21),(8,35,32),(39,10,42),(9,20,31),(10,38,35),(164,180,173),(2,4,12),(28,5,17),(54,8,26),(23,8,42),(2,3,4)]
glow=[(56,103,86),(118,70,196),(46,168,117),(114,125,139),(182,127,79),(83,224,164),(109,251,202),(203,81,198),(72,124,168),(106,217,168),(255,255,255),(66,104,115),(165,33,64),(228,68,91),(156,75,224),(2,3,5)]
world=[]
for ty in range(4):
 for y in range(T):
  v=y/(T-1);row=bytearray()
  for tx in range(4):
   tile=ty*4+tx
   for x in range(T):
    u=x/(T-1);w=math.sin(u*8.5+v*11+tile*1.7)*math.sin(v*13-u*9+tile*.7)
    a=.5+.5*math.sin(u*28+v*13+w*3)
    b=.5+.5*math.cos(v*41-u*19+2*math.sin(u*16))
    grain=.5+.5*math.sin(u*187+v*201+w*19)
    slit=abs(math.sin(u*17+v*29+w*4+tile))
    vein=(1-slit)**9
    if tile==11:
     # Underworld depth: near black, vertical shadow smoke and faint wandering
     # luminous soul streaks, not a reused galaxy/star pattern.
     haze=max(0,(.59+.41*math.sin(u*12+w*2))*(.42+.58*b)-.57)**1.9
     glint=(1-abs(math.sin(u*47+w*3)))**17*(.3+.7*a)*(.28+.72*math.sin(v*math.pi)**2)
     amt=.28*haze+.12*glint
     rgb=tuple(cap(base[tile][i]+glow[tile][i]*amt) for i in range(3))
    elif tile==15:
     rgb=(3+int(grain*2),4+int(a*2),5+int(b*2))
    elif tile==10:
     rgb=tuple(cap(189+57*a+9*b+18*vein) for i in range(3))
    else:
     liquid=tile in (2,5,6,9,14)
     t=.14+.42*a*b+.07*grain+.25*vein+(0.14 if liquid else .04)*b
     rgb=tuple(cap(base[tile][i]+glow[tile][i]*t) for i in range(3))
    row.extend((*rgb,255))
  world.append(bytes(row))
 print("world atlas row",ty+1,"/4",flush=True)
png(ROOT/"textures/effect/hades94_material.png",W,W,world)
print("Hades world material",W,W,flush=True)
