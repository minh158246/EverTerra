"""Original native 3D thunderbolt: jagged white-gold blade, bronze grip,
crystalline golden heart and sculpted halo. Procedural hi-res animated atlas."""
import math,json,random,struct,zlib
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]/"src/main/resources/assets/everterra_next"
TX=ROOT/"textures/item";MODEL=ROOT/"models/item/zeus_thunderbolt.json"
SIZE=256;TILE=16;FRAMES=10
MATS={
"shadow":("282219","705133","metal"),"bronze":("57341f","d7a365","metal"),
"gold":("986125","fff0af","metal"),"white_gold":("c8ae65","fffdf0","metal"),
"ivory":("e9d891","ffffff","metal"),"yellow_core":("b87c07","fff9a0","core"),
"yellow_arc":("c97b08","ffea49","core"),"white_energy":("ffe674","ffffff","core"),
"rune0":("49321f","f9c776","rune"),"rune1":("594229","ffeea8","rune"),
"rune2":("362b1c","fff1a8","rune"),"grip":("2b241a","625044","grip"),
"gold_rune":("8b5a27","fff9c7","rune"),"facet":("694528","dfb675","metal"),
"ion":("cf9610","ffffdf","core")}
T=list(MATS)
def rgb(h):return tuple(bytes.fromhex(h))
def mix(a,b,x):x=max(0,min(1,x));return tuple(round(u+(v-u)*x) for u,v in zip(a,b))
def tile(name):i=T.index(name);return [i+.045,.045,i+.955,.955]
def png(path,w,h,px):
 def chunk(tag,data):return struct.pack(">I",len(data))+tag+data+struct.pack(">I",zlib.crc32(tag+data)&0xffffffff)
 raw=b"".join(b"\0"+px[k*w*4:(k+1)*w*4] for k in range(h))
 path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
def frame(t):
 data=bytearray(SIZE*SIZE*4)
 for i,name in enumerate(T):
  lo,hi,kind=MATS[name];lo=rgb(lo);hi=rgb(hi)
  for y in range(TILE):
   for x in range(TILE):
    rng=random.Random(i*1009+x*13+y*31);phase=.5+.5*math.sin((t+i*.6)*math.tau/FRAMES)
    if kind=="metal":v=.20+.28*rng.random()+.34*(x<2 or y<2)+.15*math.sin(x*.23+y*.06)
    elif kind=="core":v=.32+.40*phase+.22*(x in (2,3,7,8,13))+.12*math.sin(y*.5+t*.64)
    elif kind=="grip":v=.08+.20*rng.random()+.25*((x+y*2)%7==0)
    else:
     s=i%3
     on=(x==3 or x==12) and 3<=y<=12 or (y in (4,8,12) and 3<=x<=12) or (s==0 and abs(x-y)<=1 and 2<y<13) or (s==1 and abs(x+y-15)<=1 and 2<y<13) or (s==2 and abs(x-7)==abs(y-7))
     v=.22+.08*rng.random()+(.70 if on else .06)
    c=mix(lo,hi,v);off=(y*SIZE+i*TILE+x)*4;data[off:off+4]=bytes((*c,255))
 return bytes(data)
atlas=TX/"zeus94_thunderbolt_atlas.png"
png(atlas,SIZE,SIZE*FRAMES,b"".join(frame(t) for t in range(FRAMES)))
atlas.with_suffix(".png.mcmeta").write_text(json.dumps({"animation":{"frametime":2,"width":SIZE,"height":SIZE,"interpolate":True}},separators=(",",":")),encoding="utf-8")
FACES=("north","south","east","west","up","down");els=[]
def q(x):return round(x,4)
def box(a,b,mat,emit=0,rot=None,facets=None):
 fs={face:{"texture":"#atlas","uv":tile(facets.get(face,mat) if facets else mat)} for face in FACES}
 o={"from":[q(x) for x in a],"to":[q(x) for x in b],"faces":fs}
 if emit:o.update(light_emission=emit,shade=False)
 if rot:o["rotation"]=rot
 assert all(-16<=x<=32 for x in o["from"]+o["to"]) and all(x<y for x,y in zip(a,b)),(a,b)
 els.append(o)
def rod(a,b,width,depth,mat,emit=0,z=8):
 x=(a[0]+b[0])/2;y=(a[1]+b[1])/2;L=math.hypot(b[0]-a[0],b[1]-a[1]);angle=math.degrees(math.atan2(a[0]-b[0],b[1]-a[1]))
 box((x-width/2,y-L/2-.035,z-depth/2),(x+width/2,y+L/2+.035,z+depth/2),mat,emit,{"origin":[q(x),q(y),q(z)],"axis":"z","angle":q(angle),"rescale":False})
# Bronze handle with gold terminal and layered, engraved cuffs.
box((7.36,2.6,7.36),(8.64,8.35,8.64),"grip",facets={"east":"rune0","west":"rune1"})
box((7.50,2.45,7.5),(8.5,8.55,8.5),"shadow")
for y in [2.7,3.1,4.9,6.6,8.10]:
 w=1.65 if y in (2.7,8.10) else 1.46
 box((8-w/2,y,8-w/2),(8+w/2,y+.25,8+w/2),"bronze",facets={"north":"rune0","south":"rune1"})
 box((8-w/2-.08,y+.21,8-w/2-.08),(8+w/2+.08,y+.33,8+w/2+.08),"gold")
for side in [-1,1]:
 z=8+side*.72
 box((7.83,3.4,z-.055),(8.17,7.87,z+.055),"rune2",6)
# Four tier crystal heart and metal crown at the base.
for y,w,h in [(8.10,.80,.25),(8.35,1.45,.5),(8.85,1.95,.52),(9.37,1.2,.35),(9.72,.68,.28)]:
 box((8-w/2,y,8-w/2),(8+w/2,y+h,8+w/2),"yellow_core",15)
box((6.55,8.2,7.5),(7.15,9.4,8.5),"bronze")
box((8.85,8.2,7.5),(9.45,9.4,8.5),"bronze")
# Segmented Greek-style halo surrounding the golden heart in actual volume.
for k in range(18):
 if k in (3,8,12,17):continue
 a=k*math.tau/18;b=(k+.80)*math.tau/18
 p=(8+2.25*math.cos(a),9.05+2.25*math.sin(a));q1=(8+2.25*math.cos(b),9.05+2.25*math.sin(b))
 rod(p,q1,.30,.61,"gold_rune",2)
 rod(p,q1,.085,.65,"white_gold",4)
 if k%3==0:
  tip=(8+2.68*math.cos(a),9.05+2.68*math.sin(a));rod(p,tip,.19,.64,"yellow_core",13)
# Two massive sawtooth bends give a readable lightning-bolt silhouette;
# the body is true thickness, beveled gold body, ivory sides, plasma seams.
pts=[(8.1,9.5),(12.55,13.1),(9.0,13.75),(13.8,17.8),(10.05,18.45),(15.1,24.5)]
widths=[1.45,1.72,1.95,1.62,1.42]
for i,(a,b) in enumerate(zip(pts,pts[1:])):
 w=widths[i];dep=1.48 if i<3 else 1.18
 rod(a,b,w,dep,"gold")
 rod(a,b,w*.69,dep+.235,"white_gold",7)
 rod(a,b,w*.43,dep+.39,"ivory",12)
 rod(a,b,w*.11,dep+.48,"white_energy",15)
 # Small engraved raised gold facets on both side edges.
 dx=b[0]-a[0];dy=b[1]-a[1];L=math.hypot(dx,dy);nx=-dy/L;ny=dx/L
 for side in [-1,1]:
  aa=(a[0]+nx*w*.47*side,a[1]+ny*w*.47*side);bb=(b[0]+nx*w*.42*side,b[1]+ny*w*.42*side)
  rod(aa,bb,.13,dep*.83,"facet")
  if i%2==0:
   cc=(a[0]+dx*.20-nx*w*.24*side,a[1]+dy*.20-ny*w*.24*side);dd=(a[0]+dx*.65-nx*w*.12*side,a[1]+dy*.65-ny*w*.12*side)
   rod(cc,dd,.081,dep+.51,"yellow_core",15)
# Actual sharp crystal tip and paired branch fragments, no large orb.
rod((14.42,23.66),(15.65,25.0),.59,.82,"white_gold",13)
rod((15.14,24.54),(15.87,25.32),.24,.40,"white_energy",15)
for i,path in enumerate([
 [(7.4,10.7),(6.1,12.0),(6.9,12.3),(5.5,14.3)],
 [(13.4,12.8),(15.0,13.6),(14.3,14.1),(15.65,15.5)],
 [(10.6,17.9),(8.9,19.2),(9.5,19.9),(8.5,21.5)],
 [(15.1,19.3),(16.2,21.1),(15.9,21.7),(17.4,22.8)]
 ]):
 for j,(a,b) in enumerate(zip(path,path[1:])):
  rod(a,b,.13 if j else .21,.26,"yellow_arc",12,z=8+(.52 if i%2 else -.52))
  rod(a,b,.065,.32,"white_energy",15,z=8+(.52 if i%2 else -.52))
display={
 "gui":{"rotation":[17,-27,-13],"translation":[-2.3,-3.7,0],"scale":[.68,.68,.68]},
 "firstperson_righthand":{"rotation":[8,-19,12],"translation":[-.9,.8,.7],"scale":[.52,.52,.52]},
 "firstperson_lefthand":{"rotation":[8,19,-12],"translation":[.9,.8,.7],"scale":[.52,.52,.52]},
 "thirdperson_righthand":{"rotation":[2,0,9],"translation":[0,3.0,.7],"scale":[.82,.82,.82]},
 "thirdperson_lefthand":{"rotation":[2,0,-9],"translation":[0,3.0,.7],"scale":[.82,.82,.82]},
 "ground":{"rotation":[0,0,0],"translation":[0,2.3,0],"scale":[.45,.45,.45]},
 "fixed":{"rotation":[0,0,0],"translation":[-1.6,-2.8,0],"scale":[.70,.70,.70]},
 "head":{"rotation":[0,180,0],"translation":[0,7,0],"scale":[.5,.5,.5]}}
MODEL.write_text(json.dumps({"ambientocclusion":False,"gui_light":"front","textures":{"atlas":"everterra_next:item/zeus94_thunderbolt_atlas","particle":"everterra_next:item/zeus94_thunderbolt_atlas"},"elements":els,"display":display},separators=(",",":")),encoding="utf-8")
print("ZEUS MODEL PASS",len(els),"3D elements,",FRAMES,"animated hi-res atlas frames",atlas.stat().st_size,"bytes")