"""Native carved silver/forest Artemis recurve with deflected limbs and nocked arrow."""
import json,math,random,struct,zlib
from pathlib import Path
root=Path(__file__).resolve().parents[2]/"src/main/resources/assets/everterra_next"
TX=root/"textures/item";MD=root/"models/item";IT=root/"items"
MATS={"silver":("617485","e9f5ff"),"steelshade":("263c4b","86a5b4"),"moon":("a5bce8","f6fbff"),
      "forest":("193828","639376"),"wood":("30352f","737d65"),"lilac":("665493","ded1ff"),
      "string":("a8bac6","f6ffff"),"arrow":("6b5639","d7bc8e"),"ivory":("aabad5","fffcf0"),
      "leaf":("294b40","adc5a2"),"rune":("486577","d6f3ff"),"binding":("29413e","8fa49a")}
mats=list(MATS)
def mix(a,b,v):return tuple(round(x+(y-x)*max(0,min(1,v))) for x,y in zip(a,b))
size=256;px=bytearray(size*size*4)
for i,(lo,hi) in enumerate(MATS.values()):
 a=bytes.fromhex(lo);b=bytes.fromhex(hi)
 for y in range(16):
  for x in range(16):
   val=.35+.27*random.Random(i*891+x*17+y*71).random()+.2*(x in (0,1,14,15))+.1*math.cos(x*.26+y*.19)
   if mats[i]=="rune":val=.12+.78*(x in (3,12) or y in (4,11) or abs(x-7.5)==abs(y-7.5))
   if mats[i]=="forest":val=.20+.52*(math.sin(x*.3+y*.73)>.65)
   if mats[i]=="moon":val=.56+.28*math.sin(x*.48+y*.18)
   ind=(y*size+i*16+x)*4;px[ind:ind+4]=bytes((*mix(a,b,val),255))
def chunk(tag,data):return struct.pack(">I",len(data))+tag+data+struct.pack(">I",zlib.crc32(tag+data)&0xffffffff)
raw=b"".join(b"\0"+px[y*size*4:(y+1)*size*4] for y in range(size))
(TX/"moonhunter_atlas.png").write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",size,size,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
faces=("north","south","east","west","up","down")
def UV(mat):i=mats.index(mat);return [i+.025,.025,i+.975,.975]
def world(p):
 x,y=p;return 8+(x+y)*.70710678,8+(-x+y)*.70710678
display={"gui":{"rotation":[16,23,3],"translation":[0,0,0],"scale":[.73,.73,.73]},
 "thirdperson_righthand":{"rotation":[-80,260,-40],"translation":[-1,-2,2.5],"scale":[.85,.85,.85]},
 "thirdperson_lefthand":{"rotation":[-80,-280,40],"translation":[-1,-2,2.5],"scale":[.85,.85,.85]},
 "firstperson_righthand":{"rotation":[0,-90,25],"translation":[1.13,3.2,1.13],"scale":[.64,.64,.64]},
 "firstperson_lefthand":{"rotation":[0,90,-25],"translation":[1.13,3.2,1.13],"scale":[.64,.64,.64]},
 "ground":{"rotation":[0,0,0],"translation":[0,2,0],"scale":[.55,.55,.55]},"fixed":{"rotation":[0,0,0],"scale":[.72,.72,.72]}}
def build(stage):
 els=[];pull=(0,1.8,3.6,5.7)[stage]
 def rod(a,b,w,depth,mat,z=8,light=0):
  a=world(a);b=world(b);x=(a[0]+b[0])/2;y=(a[1]+b[1])/2;l=math.dist(a,b);ang=math.degrees(math.atan2(a[0]-b[0],b[1]-a[1]))
  obj={"from":[round(x-w/2,4),round(y-l/2-.025,4),round(z-depth/2,4)],"to":[round(x+w/2,4),round(y+l/2+.025,4),round(z+depth/2,4)],"rotation":{"axis":"z","origin":[round(x,4),round(y,4),round(z,4)],"angle":round(ang,4),"rescale":False},"faces":{f:{"texture":"#atlas","uv":UV(mat)} for f in faces}}
  if light:obj.update(light_emission=light,shade=False)
  assert all(-16<=q<=32 for q in obj["from"]+obj["to"]);els.append(obj)
 # Bow riser carved from wood and silver; the opposed limbs bend during draw.
 rod((0,-1.58),(0,1.58),1.16,1.32,"wood")
 for y in [-1.35,-.85,-.35,.15,.65,1.15]:rod((-.04,y),(.04,y+.22),1.31,1.47,"binding")
 for sign in [-1,1]:
  pts=[(0,sign*1.46),(.6,sign*2.3),(1.22,sign*3.4),(1.51-pull*.05,sign*5.2),(1.31-pull*.15,sign*7.0),(.46-pull*.22,sign*8.9),(-.72-pull*.28,sign*(10.6-pull*.12)),(-.41-pull*.28,sign*(11.1-pull*.13))]
  for i,(a,b) in enumerate(zip(pts,pts[1:])):
   width=[1.38,1.52,1.39,1.08,.85,.56,.30][i];dep=[1.2,1.2,1.05,.88,.66,.48,.34][i]
   rod(a,b,width,dep,"steelshade")
   rod(a,b,width*.83,dep+.15,"silver")
   rod(a,b,width*.48,dep+.31,"forest" if i<4 else "moon")
   rod(a,b,width*.12,dep+.38,"moon",light=8+i%3)
   if i<4:rod((a[0]-.20,a[1]),(b[0]-.20,b[1]),width*.22,dep+.38,"rune")
  # Layered, carved leaflike projecting plates from inside the limbs.
  for j in range(4):
   y=sign*(2.4+j*.78);x=.70+j*.16-pull*.04
   left=(x-.10,y);tip=(x-.72-j*.025,y+sign*.66)
   rod(left,tip,.37,.40,"leaf",7.44);rod(left,tip,.37,.40,"leaf",8.56)
   rod(left,tip,.13,.50,"moon",7.43,5);rod(left,tip,.13,.50,"moon",8.57,5)
  # Narrow silver crescent engraving near grip only, not a mechanical ring.
  pts=[(-.51,sign*1.55),(-.91,sign*1.95),(-1.16,sign*2.48),(-1.07,sign*3.1),(-.77,sign*3.58)]
  for a,b in zip(pts,pts[1:]):rod(a,b,.25,.36,"silver",8);rod(a,b,.11,.45,"moon",8,9)
  end=(-.41-pull*.28,sign*(11.1-pull*.13));mid=(-.41-pull,0)
  rod(end,mid,.075,.11,"string",8,8)
 if stage:
  # The native draw stages show a real nocked wooden arrow in both hands.
  tail=(-.41-pull,0);point=(3.55-pull*.19,0)
  rod(tail,point,.14,.15,"arrow")
  rod((point[0]-.57,0),(point[0]+.26,0),.25,.28,"silver")
  rod((point[0]+.10,0),(point[0]+.44,0),.11,.15,"moon",8,11)
  for sign in [-1,1]:
   rod((tail[0]+.09,sign*.19),(tail[0]+.64,sign*.06),.30,.14,"ivory")
 name="moonhunter" if stage==0 else "moonhunter_draw_"+str(stage-1)
 (MD/(name+".json")).write_text(json.dumps({"ambientocclusion":False,"gui_light":"front","textures":{"atlas":"everterra_next:item/moonhunter_atlas","particle":"everterra_next:item/moonhunter_atlas"},"elements":els,"display":display},separators=(",",":")),encoding="utf-8")
 return name,len(els)
result=[build(i) for i in range(4)]
def model(name):return {"type":"minecraft:model","model":"everterra_next:item/"+name}
(IT/"moonhunter.json").write_text(json.dumps({"model":{"type":"minecraft:condition","property":"minecraft:using_item","on_false":model("moonhunter"),"on_true":{"type":"minecraft:range_dispatch","property":"minecraft:use_duration","scale":.05,"fallback":model("moonhunter_draw_0"),"entries":[{"threshold":.65,"model":model("moonhunter_draw_1")},{"threshold":.9,"model":model("moonhunter_draw_2")}]}}},separators=(",",":")),encoding="utf-8")
print("MOONHUNTER MODEL PASS",result)
