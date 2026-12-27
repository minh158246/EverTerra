"""Moonhunter 98: original slender lunar recurve, twenty draw states, luminous inlaid charge crescents."""
import json,math,random,struct,zlib
from pathlib import Path
root=Path(__file__).resolve().parents[2]/"src/main/resources/assets/everterra_next"
TX=root/"textures/item";MD=root/"models/item";IT=root/"items"
MATS={"silver":("90a5bb","f4faff"),"steelshade":("3f536d","8bbfe8"),"moon":("a5bce8","f6fbff"),
      "forest":("3d5274","abc8e6"),"wood":("152035","4d688e"),"lilac":("665493","ded1ff"),
      "string":("a8bac6","f6ffff"),"arrow":("6b5639","d7bc8e"),"ivory":("aabad5","fffcf0"),
      "leaf":("334b68","c1afeb"),"rune":("486577","d6f3ff"),"binding":("26354f","9aafc7")}
mats=list(MATS)
def mix(a,b,v):return tuple(round(x+(y-x)*max(0,min(1,v))) for x,y in zip(a,b))
size=2048;tile=size//16;height=tile;px=bytearray(size*height*4)
# True 128 x 128 texels per original material tile. Brushed metal, micro-engraving,
# anodized edge bands, leather grain and luminous crystal interference; no upscale.
for i,(lo,hi) in enumerate(MATS.values()):
 a=bytes.fromhex(lo);b=bytes.fromhex(hi);kind=mats[i]
 for y in range(tile):
  v=y/(tile-1)
  for x in range(tile):
   u=x/(tile-1);edge=min(u,1-u,v,1-v)
   noise=((x*73856093 ^ y*19349663 ^ (i+1)*83492791)&1023)/1023
   brushing=.04*math.sin(v*310+2*math.sin(u*22))+.025*(noise-.5)
   band=.20*math.exp(-((u-.30-.06*math.sin(v*8))/.10)**2)
   bevel=.30*math.exp(-edge*33)-.15*math.exp(-((edge-.075)/.033)**2)
   val=.33+band+bevel+brushing+.09*math.cos((u+v)*math.pi*2)
   if kind=="wood":val=.27+.16*math.sin(33*u+4*math.sin(v*8))+.07*math.sin(87*u+v*13)+brushing+bevel
   if kind=="binding":val=.28+.27*(math.sin(v*60+u*9)>.45)+.08*math.sin(u*53)+bevel
   if kind=="rune":
    diamond=abs(abs(u-.5)+abs(v-.5)-.31)
    glyph=max(math.exp(-(diamond/.023)**2),math.exp(-((u-.50)/.021)**2)*(.22<v<.78))
    val=.20+.67*glyph+bevel*.45+brushing
   if kind=="forest":val=.22+.25*math.sin(9*u+5*v)**2+.18*math.cos(43*u-17*v)**6+bevel+brushing
   if kind=="moon":val=.58+.24*math.sin(u*15+v*8+math.sin(v*5))**2+.11*math.sin(u*49-v*22)**2
   if kind=="leaf":val=.27+.46*math.exp(-((u-.50-.09*math.sin(v*math.pi))/.07)**2)+.10*math.sin(34*v+u*6)**2+bevel
   if kind=="ivory":val=.64+.12*math.sin(66*u+v*12)+bevel*.4
   ind=(y*size+i*tile+x)*4;px[ind:ind+4]=bytes((*mix(a,b,val),255))
def chunk(tag,data):return struct.pack(">I",len(data))+tag+data+struct.pack(">I",zlib.crc32(tag+data)&0xffffffff)
raw=b"".join(b"\0"+px[y*size*4:(y+1)*size*4] for y in range(height))
(TX/"moonhunter_atlas.png").write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",size,height,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
# Tiny 8-frame emissive white/cyan glow material, alpha clear at the edges.
aw=128;frames=16;ah=aw*frames;pixels=bytearray(aw*ah*4)
for f in range(frames):
 for y in range(aw):
  for x in range(aw):
   u=x/(aw-1);v=y/(aw-1);phase=f/frames
   spine=math.exp(-((v-.5-.08*math.sin(6.28*(u-phase)))*4.5)**2)
   filament=math.exp(-((v-.5-.19*math.sin(12.56*(u-phase)))*12)**2)
   shine=.52+.48*math.sin(2*math.pi*(u-phase))**2
   rgb=(int(70+171*shine),int(156+99*shine),255)
   alpha=int(255*min(1,.20+.61*spine+.19*filament))
   i=((f*aw+y)*aw+x)*4;pixels[i:i+4]=bytes((*rgb,alpha))
awraw=b"".join(b"\0"+pixels[y*aw*4:(y+1)*aw*4] for y in range(ah))
(TX/"moonhunter_aura_strip.png").write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",aw,ah,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(awraw,9))+chunk(b"IEND",b""))
(TX/"moonhunter_aura_strip.png.mcmeta").write_text(json.dumps({"animation":{"frametime":2,"interpolate":True}}),encoding="utf-8")
faces=("north","south","east","west","up","down")
def UV(mat):i=mats.index(mat);return [i+.025,.4,i+.975,15.6]
def world(p):
 x,y=p;return 8+(x+y)*.70710678,8+(-x+y)*.70710678
display={"gui":{"rotation":[16,23,3],"translation":[0,0,0],"scale":[.73,.73,.73]},
 "thirdperson_righthand":{"rotation":[-80,240,-35],"translation":[-1,-2,2.5],"scale":[1.13,1.13,1.13]},
 "thirdperson_lefthand":{"rotation":[-80,-260,35],"translation":[-1,-2,2.5],"scale":[1.13,1.13,1.13]},
 "firstperson_righthand":{"rotation":[0,-90,25],"translation":[.68,2.43,1.05],"scale":[.46,.46,.46]},
 "firstperson_lefthand":{"rotation":[0,90,-25],"translation":[.68,2.43,1.05],"scale":[.46,.46,.46]},
 "ground":{"rotation":[0,0,0],"translation":[0,2,0],"scale":[.55,.55,.55]},"fixed":{"rotation":[0,0,0],"scale":[.72,.72,.72]}}
def build(stage,focus=0):
 els=[];t=stage/20;charge=t*t*(3-2*t);pull=5.7*charge
 def rod(a,b,w,depth,mat,z=8,light=0,aura=False):
  a=world(a);b=world(b);x=(a[0]+b[0])/2;y=(a[1]+b[1])/2;l=math.dist(a,b);ang=math.degrees(math.atan2(a[0]-b[0],b[1]-a[1]))
  obj={"from":[round(x-w/2,4),round(y-l/2-.025,4),round(z-depth/2,4)],"to":[round(x+w/2,4),round(y+l/2+.025,4),round(z+depth/2,4)],"rotation":{"axis":"z","origin":[round(x,4),round(y,4),round(z,4)],"angle":round(ang,4),"rescale":False},"faces":{f:{"texture":"#atlas","uv":UV(mat)} for f in faces}}
  if aura:obj["faces"]={f:{"texture":"#aura","uv":[0,0,16,16]} for f in faces}
  if light:obj.update(light_emission=light,shade=False)
  assert all(-16<=q<=32 for q in obj["from"]+obj["to"]);els.append(obj)
 # Offset luminous moonstone, physical two-sided faceted setting.
 rod((-.35,-.4),(-.35,.4),.53,.52,"silver",7.35)
 rod((-.35,-.20),(-.35,.20),.35,.35,"moon",7.08,5+min(10,focus*2+int(charge*4)))
 # Bow riser carved from wood and silver; the opposed limbs bend during draw.
 rod((0,-1.58),(0,1.58),1.16,1.32,"wood")
 for y in [-1.35,-.85,-.35,.15,.65,1.15]:rod((-.04,y),(.04,y+.22),1.31,1.47,"binding")
 for sign in [-1,1]:
  pts=[(0,sign*1.46),(.6,sign*2.3),(1.22,sign*3.4),(1.51-pull*.05,sign*5.2),(1.31-pull*.15,sign*7.0),(.46-pull*.22,sign*8.9),(-.72-pull*.28,sign*(10.6-pull*.12)),(-.41-pull*.28,sign*(11.1-pull*.13))]
  ws=[1.23,1.28,1.15,.87,.63,.39,.24,.14];ds=[.94,.88,.78,.64,.48,.32,.24,.16]
  def smooth(i,u):
   a=pts[max(0,i-1)];b=pts[i];c=pts[i+1];d=pts[min(len(pts)-1,i+2)]
   return tuple(.5*((2*b[k])+(-a[k]+c[k])*u+(2*a[k]-5*b[k]+4*c[k]-d[k])*u*u+(-a[k]+3*b[k]-3*c[k]+d[k])*u*u*u) for k in (0,1))
  for i in range(len(pts)-1):
   for j in range(3):
    t0=j/3;t1=(j+1)/3;mid=(t0+t1)*.5;a=smooth(i,t0);b=smooth(i,t1)
    width=ws[i]*(1-mid)+ws[i+1]*mid;dep=ds[i]*(1-mid)+ds[i+1]*mid
    rod(a,b,width,dep,"steelshade")
    rod(a,b,width*.88,dep+.12,"silver",8,2)
    rod(a,b,width*.55,dep+.26,"forest" if i<4 else "moon")
    rod(a,b,width*(.09+.10*charge),dep+.29,"moon",light=5+int(6*charge)+int((focus>=1 and sign<0)or(focus>=2 and sign>0))*3)
    # Narrow opposite bevel/inlay accent follows actual bent limb, not floating ornament.
    if i<5:
     for shift in (-1,1):
      delta=shift*width*.28
      rod((a[0]+delta,a[1]),(b[0]+delta,b[1]),max(.055,width*.08),dep+.32,"silver")
    if i<4 and j==1:rod((a[0]-.18,a[1]),(b[0]-.18,b[1]),max(.07,width*.18),dep+.39,"rune")
  # Layered, carved leaflike projecting plates from inside the limbs.
  for j in range(4):
   y=sign*(2.4+j*.78);x=.70+j*.16-pull*.04
   left=(x-.10,y);tip=(x-.72-j*.025,y+sign*.66)
   rod(left,tip,.37,.40,"leaf",7.44);rod(left,tip,.37,.40,"leaf",8.56)
   rod(left,tip,.13,.50,"moon",7.43,5);rod(left,tip,.13,.50,"moon",8.57,5)
  # Small suspended crescent ornaments; progressively open as Lunar Focus grows.
  lift=.36+.17*focus+.22*charge
  for i in range(12):
   a0=.12+i*(1.55/12);a1=.12+(i+1)*(1.55/12)
   def leafArc(a):return (1.20+lift+.40*math.sin(a),sign*(5.75+.85*math.cos(a)))
   rod(leafArc(a0),leafArc(a1),.11+.018*focus,.19,"silver",8)
   rod(leafArc(a0),leafArc(a1),.055,.22,"moon",8,6+min(9,focus*2))
  if focus>=4:
   for j in range(3):
    y=sign*(4.8+j*.72);x=2.15+lift
    rod((x,y),(x-.42,y+sign*.4),.12,.12,"moon",8,15)
  # Narrow silver crescent engraving near grip only, not a mechanical ring.
  pts=[(-.51,sign*1.55),(-.91,sign*1.95),(-1.16,sign*2.48),(-1.07,sign*3.1),(-.77,sign*3.58)]
  for a,b in zip(pts,pts[1:]):rod(a,b,.25,.36,"silver",8);rod(a,b,.11,.45,"moon",8,9)
  end=(-.41-pull*.28,sign*(11.1-pull*.13));mid=(-.41-pull,0)
  rod(end,mid,.065+.045*charge,.085+.06*charge,"string",8,7+int(8*charge))
 if stage:
  if t>.12:
   for sign in [-1,1]:
    for j in range(24):
     # Original Artemis crescent: grows inward as the draw tightens.
     f=j/24;g=(j+1)/24
     if f>min(1,(t-.12)/.75):break
     def cres(u):
      a=.28+u*1.55
      return (1.36+(.85+.48*charge)*math.sin(a)-pull*.11,sign*(2.0+u*6.4))
     a,b=cres(f),cres(g)
     rod(a,b,.14+.17*charge,.22,"moon",8,15,True)
     if j%3==0:rod((a[0]-.13,a[1]),(a[0]-.43,a[1]+sign*.16),.09,.09,"moon",8,15,True)
    if t>.80:
     for k in range(3):
      y=sign*(2.6+k*1.6);x=2.45-pull*.1
      rod((x-.14,y-.13),(x+.14,y+.13),.13,.13,"moon",8,15)
  # The native draw stages show a real nocked wooden arrow in both hands.
  tail=(-.41-pull,0);point=(3.55-pull*.19,0)
  rod(tail,point,.14,.15,"arrow");rod((tail[0]+.1,0),(point[0]-.1,0),.14+.12*charge,.30,"moon",8,15,True)
  # Condensed white-cyan moonlight wraps the nocked arrow. Short, parallel,
  # tapering ribbons are attached to the item and never cross the reticle.
  if t>.16:
   segments=24
   for sign in (-1,1):
    for j in range(segments):
     a=j/segments;b=(j+1)/segments
     if a>min(1,(t-.16)/.72):break
     def thread(u):
      return (tail[0]+.12+(point[0]-tail[0]-.24)*u,sign*(.19+.38*charge*math.sin(math.pi*u)*math.sin(u*math.pi*2+.55)))
     wa=.072+.08*charge*math.sin(math.pi*(a+b)/2)
     rod(thread(a),thread(b),max(.065,wa),.13,"moon",8+sign*.21,15,True)
   if t>.80:
    for i in range(4):
     u=(i+.5)/4;cx=tail[0]+(point[0]-tail[0])*u;y=.12+.13*math.sin(u*math.pi)
     rod((cx-.14,y),(cx+.10,y+.07),.045,.06,"moon",8.2,15,True)
     rod((cx-.14,-y),(cx+.10,-y-.07),.045,.06,"moon",7.8,15,True)
  rod((point[0]-.57,0),(point[0]+.26,0),.25,.28,"silver")
  rod((point[0]+.10,0),(point[0]+.44,0),.11,.15,"moon",8,11)
  for sign in [-1,1]:
   rod((tail[0]+.09,sign*.19),(tail[0]+.64,sign*.06),.30,.14,"ivory")
 name=("moonhunter" if focus==0 else "moonhunter_focus98_"+str(focus)) if stage==0 else "moonhunter_draw98_"+str(stage).zfill(2)
 (MD/(name+".json")).write_text(json.dumps({"ambientocclusion":False,"gui_light":"front","textures":{"atlas":"everterra_next:item/moonhunter_atlas","particle":"everterra_next:item/moonhunter_atlas","aura":"everterra_next:item/moonhunter_aura_strip"},"elements":els,"display":display},separators=(",",":")),encoding="utf-8")
 return name,len(els)
result=[build(i) for i in range(21)]+[build(0,i) for i in range(1,6)]
def model(name):return {"type":"minecraft:model","model":"everterra_next:item/"+name}
idle={"type":"minecraft:range_dispatch","property":"everterra_next:artemis_focus","fallback":model("moonhunter"),"entries":[{"threshold":i,"model":model("moonhunter_focus98_"+str(i))} for i in range(1,6)]}
(IT/"moonhunter.json").write_text(json.dumps({"model":{"type":"minecraft:range_dispatch","property":"everterra_next:artemis_draw","fallback":idle,"entries":[{"threshold":.001 if i==1 else round(i/20,4),"model":model("moonhunter_draw98_"+str(i).zfill(2))} for i in range(1,21)]}},separators=(",",":")),encoding="utf-8")
print("MOONHUNTER 98 NATIVE DRAW MODEL PASS",result)
