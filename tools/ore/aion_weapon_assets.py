"""Generate Aion's original matching 3D baked GUI/drop/frame model.
The authoritative held morphing geometry is AionWeaponModel.java.
Run from the EverTerra workspace root. No external assets.
"""
from pathlib import Path
import math
import json
import struct
import zlib
ROOT = Path("src/main/resources/assets/everterra_next")
TEX = ROOT / "textures/item"
MODELS = ROOT / "models/item"
PALETTE = {"ivory": (234,230,220), "silver":(174,187,201), "gold":(217,180,95),
           "dark":(25,21,46), "cyan":(67,217,245), "blue":(53,88,206), "white":(244,251,255)}
def chunk(type_, data):
    return struct.pack(">I",len(data))+type_+data+struct.pack(">I",zlib.crc32(type_+data)&0xffffffff)
def make_png(path, col, energy=False):
    w=h=32
    raw=bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            gleam=0.75+0.18*math.sin((x+y)*0.15)**2+0.12*math.sin(x*0.70+y*0.20)**2
            if x in (0,31) or y in (0,31): gleam*=0.77
            if energy:
                gleam=0.7+0.3*math.sin(x*.24+y*.38)**2
                if (x+y)%11==0: gleam=1.05
            raw.extend(max(0,min(255,round(j*gleam))) for j in col)
            raw.append(255)
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR", struct.pack(">2I5B",w,h,8,6,0,0,0))+
                     chunk(b"IDAT", zlib.compress(bytes(raw),9))+chunk(b"IEND",b""))
for name,val in PALETTE.items():
    make_png(TEX / ("aion_"+name+".png"),val,name in ("cyan","blue","white"))
elements=[]
def box(x1,y1,z1,x2,y2,z2,mat):
    if max(abs(x1-x2),abs(y1-y2),abs(z1-z2))<0.01: return
    if not all(-16<=v<=32 for v in [x1,y1,z1,x2,y2,z2]): return
    elements.append({"from":[round(v,3) for v in (x1,y1,z1)],"to":[round(v,3) for v in (x2,y2,z2)],"faces":{
        face:{"texture":"#"+mat} for face in ("north","south","west","east","up","down")}})
# Local hand coordinates scaled to Minecraft model element bounds; grip center 8,8,8.
S=13.3
def b(x1,y1,z1,x2,y2,z2,mat):
    box(*(8+v*S for v in [x1,y1,z1,x2,y2,z2]),mat)
b(-.06,-1.15,-.06,.06,.84,.06,"dark")
b(-.075,-1.08,-.075,.075,-.27,.075,"dark")
for sign in (-1,1):
    b(sign*.065-.012,-1.06,-.02,sign*.065+.012,.82,.02,"silver")
    for j in range(12):
        y=-1.04+j*.157
        b(sign*.074-.010,y,.042,sign*.074+.010,y+.080,.064,"cyan")
for y in (-1.1,-.28,.70,.83): b(-.095,y-.035,-.09,.095,y+.035,.09,"gold")
b(-.16,-1.37,-.10,.16,-1.12,.10,"silver")
b(-.095,-1.33,-.15,.095,-1.16,.15,"cyan")
# Sculptural concentric core around the shaft / blade joint, rings are solid voxels.
for radius,th,offset,mat in ((.23,.036,0,"ivory"),(.31,.025,.045,"gold"),(.36,.022,-.045,"cyan")):
    for j in range(28):
        q=j*math.tau/28
        if (j%7)==6: continue
        x=math.cos(q)*radius;y=1.02+math.sin(q)*radius
        b(x-th/2,y-th/2,offset-th/2,x+th/2,y+th/2,offset+th/2,mat)
b(-.13,.85,-.095,.13,1.19,.095,"dark")
b(-.083,.92,-.125,.083,1.12,.125,"cyan")
# Arc of six physically separated crescent blade segments. Each cross section
# contains dark inset, gold structural strip, white cutting edge.
step=.035
for ix in range(-38,12):
    for iy in range(10,50):
        x=ix*step;y=iy*step
        theta=math.atan2(-x+.08,y-.42)
        rad=math.hypot(-x+.08,y-.42)
        if not -.19 <= theta <= -.19+6*.287:continue
        p=(theta+.19)/(.287*6)
        local=(theta+.19)%.287
        if local<.020 or local>.265:continue
        outer=1.12-.1*p*p
        width=.33*(1-p)**.64+.02
        dist=outer-rad
        if dist<0 or dist>width:continue
        # Outer edge is ivory; thin structural gold then cyan lane in the dark inset.
        mat="ivory" if dist<.055 else "gold" if dist<.080 else "cyan" if abs(dist-width*.47)<.026 else "dark" if .12<dist<width-.035 else "silver"
        thickness=.045 if mat in ("ivory","silver") else .065
        # Modest merge per cell is fine, item only ~200–500 cuboids.
        b(x-step*.51,y-step*.51,-thickness,x+step*.51,y+step*.51,thickness,mat)
display={
 "gui":{"rotation":[0,0,-8],"translation":[2,-.5,0],"scale":[.53,.53,.53]},
 "firstperson_righthand":{"rotation":[3,-20,-12],"translation":[-1,8.5,1.2],"scale":[.58,.58,.58]},
 "firstperson_lefthand":{"rotation":[3,20,12],"translation":[1,8.5,1.2],"scale":[.58,.58,.58]},
 "thirdperson_righthand":{"rotation":[0,130,-12],"translation":[-.2,7,1],"scale":[.73,.73,.73]},
 "thirdperson_lefthand":{"rotation":[0,-130,12],"translation":[.2,7,1],"scale":[.73,.73,.73]},
 "ground":{"translation":[1.0,3.1,0],"scale":[.40,.40,.40]},
 "fixed":{"rotation":[0,0,0],"translation":[1.8,0,0],"scale":[.53,.53,.53]}}
model={"credit":"Original EverTerra Aion procedural source","ambientocclusion":False,
       "textures":{"particle":"everterra_next:item/aion_silver",**{m:"everterra_next:item/aion_"+m for m in PALETTE}},
       "elements":elements,"display":display}
MODELS.mkdir(parents=True,exist_ok=True)
(MODELS/"aion_3d.json").write_text(json.dumps(model,separators=(",",":")),encoding="utf-8")
print("Aion baked 3D fallback",len(elements),"elements")
