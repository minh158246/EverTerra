"""Four original utility relic models, closed 3D parts and animated material
atlases. Run from repository root. No external images or model assets."""
from pathlib import Path
import json,math,struct,zlib
ROOT=Path("src/main/resources/assets/everterra_next")
def cap(x):return max(0,min(255,round(x)))
def png(p,w,h,rows):
 def chunk(t,d): return struct.pack("!I",len(d))+t+d+struct.pack("!I",zlib.crc32(t+d)&0xffffffff)
 p.parent.mkdir(exist_ok=True,parents=True);p.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack("!2I5B",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(b"".join(b"\0"+r for r in rows),7))+chunk(b"IEND",b""))
def mix(a,b,t):return tuple(cap(x*(1-t)+y*t) for x,y in zip(a,b))
def r(x):return round(x,3)
faces=("north","south","east","west","up","down")
display=json.loads((ROOT/"models/item/hades_bident.json").read_text())["display"]
for key in display:
 display[key]["scale"]=[.8,.8,.8] if key=="gui" else [.65,.65,.65] if "person" in key else [.75,.75,.75]
 if "person" in key:display[key]["translation"]=[0,0,0]
els=[]
def box(x,y,z,w,h,d,tile,angle=0,axis="z",emit=0):
 f=[r(x-w/2),r(y-h/2),r(z-d/2)];t=[r(x+w/2),r(y+h/2),r(z+d/2)]
 assert all(-16<=a<=32 for a in f+t) and all(a<b for a,b in zip(f,t))
 u=(tile%4)*4;v=(tile//4)*4
 e={"from":f,"to":t,"faces":{side:{"uv":[u+.045,v+.045,u+3.955,v+3.955],"texture":"#light"} for side in faces}}
 if abs(angle)>.001:e["rotation"]={"origin":[r(x),r(y),r(z)],"axis":axis,"angle":r(angle),"rescale":False}
 if emit:e["light_emission"]=emit;e["shade"]=False
 els.append(e)
def seg(a,b,w,d,tile,z=8,emit=0):
 x=(a[0]+b[0])/2;y=(a[1]+b[1])/2;dx=b[0]-a[0];dy=b[1]-a[1]
 box(x,y,z,w,math.hypot(dx,dy)+.08,d,tile,math.degrees(math.atan2(-dx,dy)),emit=emit)
def path(pts,w,d,tile,z=8,emit=0):
 for a,b in zip(pts,pts[1:]):seg(a,b,w,d,tile,z,emit)
def ring(y,rad,th,h,tile,N=16,emit=0):
 # Circumferential panels create true hollow bowl rims.
 for i in range(N):
  a=i*math.tau/N;box(8+rad*math.cos(a),y,8+rad*math.sin(a),th,h,2*rad*math.tan(math.pi/N)+.08,tile,-math.degrees(a),"y",emit)
def body(y,radii,tile):
 for h,rad in radii:ring(y+h,rad,.38,.79,tile,20)
def write(name):
 assert len(els)>15
 model={"ambientocclusion":False,"gui_light":"side","textures":{"light":"everterra_next:item/"+name+"_light","particle":"everterra_next:item/"+name+"_side"},"elements":els.copy(),"display":display}
 (ROOT/"models/item"/(name+".json")).write_text(json.dumps(model,separators=(",",":"))+"\n")
 (ROOT/"items"/(name+".json")).write_text(json.dumps({"model":{"type":"minecraft:model","model":"everterra_next:item/"+name}})+"\n")
 print(name,len(els),"parts",flush=True);els.clear()
# Lyre: carved open U arms, soundboard & independently strung gold threads.
box(8,3.0,8,5.7,2.0,1.8,0);box(8,3.05,8,4.5,2.2,2.0,2);box(8,3.0,8,3.3,1.3,2.10,1)
for s in (-1,1):
 pts=[(8+s*x,y) for x,y in [(1.9,3.7),(2.8,4.7),(3.65,6.0),(4.0,7.8),(4.1,9.7),(4,11.7),(3.57,13.15),(2.81,13.7)]]
 path(pts,.85,1.6,0);path(pts,.39,1.77,1);path(pts,.13,1.87,4,8,12)
 box(8+s*2.75,13.73,8,1.35,1.35,1.35,3,45,emit=5)
 for j in range(3):box(8+s*(3.35+.18*j),8.7+j*.81,8.88,.38,.75,.18,2,s*25)
box(8,12.2,8,7.4,.61,1.55,0)
box(8,12.2,8,7.1,.25,1.75,1)
for j in range(7):
 x=8+(j-3)*.78;box(x,7.95,8,.095,8.2,.12,4,emit=12);box(x,12.22,8,.38,.36,1.92,3)
box(8,3,9.04,.84,.84,.14,3,45,emit=11);box(8,3,6.96,.84,.84,.14,3,45,emit=11)
write("lyre_of_the_sun")
# Dionysian chalice: foot, stem, hollow bowl of plated bronze, wine surface.
for y,rad in [(2.15,2.35),(2.52,2.6),(2.85,1.9),(3.25,1.08),(3.8,.63),(4.6,.60),(5.3,.80),(5.7,1.1)]:
 box(8,y,8,rad*2,.43,rad*2,5,45,"y")
for y,rad in [(6,1.25),(6.67,1.60),(7.33,2.05),(8,2.48),(8.65,2.8),(9.3,3.1),(9.95,3.25),(10.6,3.3)]:ring(y,rad,.46,.76,5,20)
ring(10.88,3.3,.62,.35,6,24);ring(9.95,3.31,.22,.30,6,24)
box(8,10.30,8,5.95,.13,5.95,7,45,"y",5);box(8,10.31,8,4.9,.15,4.9,7)
for s in (-1,1):
 pts=[(8+s*x,y) for x,y in [(1.4,6.3),(2.25,6.5),(3.02,7.2),(3.5,8.1),(3.67,9.0),(3.3,9.9)]]
 for z in (8+3.0,8-3.0):path(pts,.23,.19,8,z,2)
 for j,(x,y) in enumerate([(2.28,8),(2.75,8.6),(2.9,7.55),(3.22,8.23),(2.55,7.3)]):
  box(8+s*x,y,11.0,.62,.63,.55,9,45,emit=4);box(8+s*x,y,5.0,.62,.63,.55,9,45,emit=4)
 for y in (8.2,9.28):box(8+s*3.25,y,8,.48,.82,.7,8,s*36)
write("thyrsian_chalice")
# Pandora pithos: broad terracotta vessel, deep rim, Greek key band and side handles.
box(8,2.45,8,4.6,.72,4.6,10,45,"y")
for y,rad in [(3,2.0),(3.6,2.32),(4.2,2.70),(4.8,3.15),(5.4,3.52),(6,3.75),(6.6,3.88),(7.2,3.91),(7.8,3.85),(8.4,3.64),(9,3.37),(9.6,3.0),(10.2,2.63),(10.8,2.28),(11.4,2.18)]:
 ring(y,rad,.54,.74,10,18)
for y,rad in [(4.7,3.26),(8.65,3.59),(9.12,3.36),(11.72,2.24)]:ring(y,rad,.68,.31,11,18)
for i in range(18):
 a=i*math.tau/18
 box(8+3.86*math.cos(a),7.45,8+3.86*math.sin(a),.19,.73,.37,11,-math.degrees(a),"y")
 box(8+3.86*math.cos(a),6.98,8+3.86*math.sin(a),.19,.21,.64,11,-math.degrees(a),"y")
for s in (-1,1):
 pts=[(8+s*x,y) for x,y in [(2.2,10.75),(3.65,11.0),(4.45,10.45),(4.64,9.45),(4.3,8.5),(3.55,8.15)]]
 path(pts,.4,.92,11)
for y,rad in [(11.96,2.30),(12.16,2.50),(12.52,1.74),(12.78,1.14)]:box(8,y,8,rad*2,.37,rad*2,10,45,"y")
box(8,13.2,8,.8,.85,.8,12,45,emit=6)
write("pandoras_pithos")
# Ananke: double tapered spindle, thread spool and gold fate knot.
box(8,8,8,.48,11.4,.48,14)
for y,rad in [(2.5,.33),(2.9,.55),(3.5,.77),(4.2,1.0),(4.8,1.4),(5.5,1.7),(6.3,1.88),(7.2,1.96),(8,2.0),(8.8,1.96),(9.7,1.88),(10.5,1.7),(11.2,1.4),(11.8,1.0),(12.5,.77),(13.1,.55),(13.5,.33)]:
 box(8,y,8,rad*1.3,.83,rad*1.3,13,45,"y")
for j in range(18):
 t=j/17.;y=5.0+6*t;rad=1.36+.52*math.sin(math.pi*t)
 ring(y,rad,.18,.23,15 if j%4 else 14,12,emit=10 if j%4 else 5)
for y in (4.35,11.65):
 box(8,y,8,3.06,.31,3.06,14,45,"y")
 box(8,y,8,2.3,.38,2.3,13,45,"y")
for s in (-1,1):
 path([(8,7.1),(8+s*2.75,7.9),(8+s*3.2,9.2),(8+s*2.1,10.0),(8,8.1)],.19,.17,15,8.4,13)
write("fatebound_spindle")
# Four material atlases with shared layout; 128px, eight independent glow frames.
base=[(61,41,27),(113,66,15),(113,66,34),(95,61,10),(164,108,29),(68,36,23),(135,92,30),(79,9,58),(14,62,25),(49,17,84),(87,45,33),(36,23,25),(88,38,54),(39,26,58),(105,67,16),(81,48,122)]
hi=[(184,113,52),(255,202,99),(231,175,87),(255,241,154),(255,249,203),(170,96,53),(241,183,99),(195,43,125),(111,213,92),(192,89,232),(213,136,92),(192,139,88),(252,127,168),(143,111,185),(231,171,67),(237,209,255)]
for name in ("lyre_of_the_sun","thyrsian_chalice","pandoras_pithos","fatebound_spindle"):
 T=32;W=T*4;rows=[]
 for fr in range(8):
  for y in range(W):
   row=bytearray()
   for x in range(W):
    tile=(y//T)*4+x//T;u=x%T/T;v=y%T/T
    grain=.5+.5*math.sin(u*61+v*77+math.sin(v*23)*2)
    facet=.5+.5*math.cos(u*18-v*27)
    pulse=.5+.5*math.sin(math.tau*fr/8+v*5)
    vein=(1-abs(math.sin(u*19+v*37+math.sin(v*9)*2)))**9
    t=.15+.40*facet+.10*grain+.19*vein+(.20*pulse if tile in (3,4,7,9,12,15) else .02*pulse)
    row.extend((*mix(base[tile],hi[tile],min(1,t)),255))
   rows.append(bytes(row))
 p=ROOT/"textures/item"
 png(p/(name+"_light.png"),W,W*8,rows);png(p/(name+"_side.png"),W,W,rows[:W])
 (p/(name+"_light.png.mcmeta")).write_text(json.dumps({"animation":{"width":W,"height":W,"frametime":3,"interpolate":True}})+"\n")
# Dedicated world material uses same 4x4 shader palette layout.
T=256;W=T*4
cols=[((7,11,17),(77,96,91)),((17,8,32),(132,83,191)),((7,21,15),(75,170,89)),((14,15,18),(112,121,137)),((63,26,6),(255,198,74)),((8,30,12),(104,220,95)),((7,30,30),(88,238,209)),((43,11,43),(212,75,158)),((7,15,38),(108,137,208)),((11,32,35),(101,218,190)),((210,209,198),(255,255,255)),((3,5,13),(18,27,45)),((31,9,16),(175,44,60)),((59,15,8),(235,114,50)),((22,8,49),(187,90,254)),((2,2,4),(8,6,14))]
rows=[]
for y in range(W):
 row=bytearray()
 for x in range(W):
  tile=y//T*4+x//T;u=x%T/T;v=y%T/T
  warp=math.sin(u*19+v*11)*math.cos(v*12-u*9)
  a=.5+.5*math.sin(u*26+v*30+warp*3)
  grain=.5+.5*math.sin(u*135+v*169+warp*11)
  vein=(1-abs(math.sin(u*22-v*28+warp*3)))**6
  t=.20+.39*a+.16*grain+.21*vein
  row.extend((*mix(*cols[tile],t),255))
 rows.append(bytes(row))
png(ROOT/"textures/effect/active96_material.png",W,W,rows)
print("World material:",W,"x",W,flush=True)
