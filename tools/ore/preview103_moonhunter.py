"""Artemis Moonhunter P103 — luminous lunar recurve with 26 native geometric states.
One compact 1024-square atlas, 256-square authored material tiles. No custom
runtime renderer or change to normal bow/skill timing. Keep native item
render and the existing 20-stage dispatch identifiers for save compatibility.
"""
import json,math,struct,zlib
from pathlib import Path
root=Path(__file__).resolve().parents[2]/"src/main/resources/assets/everterra_next"
TX=root/"textures/item";MD=root/"models/item";IT=root/"items"
# Each tile is an independently generated material, not a stretched pixel.
MATS={
 "midnight":("0a0f24","536b95"),"silver":("657b9b","fbfeff"),"gold":("73501d","ffe5a3"),
 "deepgold":("432d13","c49c58"),"lapis":("111b40","7f94d9"),"moon":("69a6c8","f3ffff"),
 "leather":("101725","435b74"),"enchanted":("473461","e5ceff"),"ivory":("8494aa","fff6db"),
 "crystal":("193b83","c8faff"),"darksteel":("222b46","788aa6"),"string":("4cbdde","efffff"),
 "etched":("263955","d9f4ff"),"giltetch":("886020","ffecc5"),"arrow":("55453a","c8b293"),
 "whitegold":("9a8765","fffbe6")
}
mats=list(MATS)
def mix(a,b,v): return tuple(round(x+(y-x)*max(0,min(1,v))) for x,y in zip(a,b))
N=1024;tile=256;px=bytearray(N*N*4)
for i,(low,hi) in enumerate(MATS.values()):
 base=bytes.fromhex(low);high=bytes.fromhex(hi);name=mats[i]
 for y in range(tile):
  v=(y+.5)/tile
  for x in range(tile):
   u=(x+.5)/tile;edge=min(u,1-u,v,1-v)
   noise=((x*73856093 ^ y*19349663 ^ (i+1)*83492791)&1023)/1023-.5
   # Smooth sculpted rim light, broad metallic sheen, fine directional brushing
   rim=.20*math.exp(-edge*48)-.12*math.exp(-((edge-.085)/.029)**2)
   sweep=.40*math.exp(-((u-.33-.10*math.sin(v*6.283))/.15)**2)
   glint=.12*math.exp(-((u-.72+.07*math.sin(v*10))/.04)**2)
   brush=.015*math.sin(v*270+u*3)+.012*noise
   val=.30+rim+sweep+glint+brush
   if name in ("gold","deepgold","whitegold","giltetch"):
    val=.35+rim+.43*math.exp(-((u-.29+.1*math.sin(v*5))/.19)**2)+glint+brush
   if name in ("midnight","lapis","darksteel"):
    val=.17+rim*.45+.19*math.sin(v*math.pi)**2+.23*math.exp(-((u-.35)/.16)**2)+brush
   if name=="leather":
    seam=math.sin((v+.11*u)*math.pi*22);grain=.025*math.sin(70*u+8*math.sin(v*30))+.018*noise
    val=.32+.12*seam+.10*max(0,seam)**16+grain+.2*rim
   if name in ("crystal","moon","enchanted"):
    a=math.sin(13*u+8*v+1.4*math.sin(v*11));b=math.sin(26*v-15*u)
    facet=.3*max(0,math.cos((u-v)*math.pi*5))**8
    val=.36+.27*a*a+.12*b*b+facet+rim*.35
   if name in ("etched","giltetch"):
    # Interleaved crescents with a thin bright border and engraved braided line
    xq=(u-.5)*2;yq=(v-.5)*2
    arc=abs(math.hypot(xq+.18,yq)-.62)
    arc2=abs(math.hypot(xq-.20,yq)-.47)
    glyph=max(math.exp(-(arc/.032)**2)*(.12<u<.73),math.exp(-(arc2/.025)**2)*(.21<u<.76))
    braid=math.exp(-((u-.17-.07*math.sin(v*math.pi*6))/.012)**2)+math.exp(-((u-.83+.07*math.sin(v*math.pi*6))/.012)**2)
    val=.23+.62*glyph+.24*braid+rim*.45+brush
   if name=="ivory":val=.62+sweep*.4+.035*math.sin(u*66+v*11)+rim*.55
   if name=="arrow":val=.27+.20*math.sin(u*20+1.5*math.sin(v*7))+.13*sweep+brush
   if name=="string":val=.67+.16*math.sin(v*48+u*18)+rim*.4
   rgb=mix(base,high,val)
   idx=((i//4*tile+y)*N+i%4*tile+x)*4
   px[idx:idx+4]=bytes((*rgb,255))
def chunk(tag,data): return struct.pack(">I",len(data))+tag+data+struct.pack(">I",zlib.crc32(tag+data)&0xffffffff)
def png(path,w,h,pixels):
 raw=b"".join(b"\0"+pixels[y*w*4:(y+1)*w*4] for y in range(h))
 path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
png(TX/"moonhunter_atlas.png",N,N,px)
# Preserve the P100 animated charge atlas (shared with existing state visuals).
def UV(mat,face):
 i=mats.index(mat);x=(i%4)*4;y=(i//4)*4
 # 3-pixel guard, no atlas bleeding when mip-mapped. Distinguish cut faces.
 return [x+.052,y+.052,x+3.948,y+3.948] if face not in ("up","down") else [x+.6,y+.6,x+3.4,y+3.4]
def world(p):
 x,y=p;return 8+(x+y)*.70710678,8+(-x+y)*.70710678
faces=("north","south","east","west","up","down")
display={"gui":{"rotation":[15,23,3],"translation":[0,0,0],"scale":[.73,.73,.73]},
 "thirdperson_righthand":{"rotation":[-80,240,-35],"translation":[-1,-2,2.5],"scale":[1.50,1.50,1.50]},
 "thirdperson_lefthand":{"rotation":[-80,-260,35],"translation":[-1,-2,2.5],"scale":[1.50,1.50,1.50]},
 "firstperson_righthand":{"rotation":[12,165,14],"translation":[-1.4,5.4,-.3],"scale":[.58,.58,.58]},
 "firstperson_lefthand":{"rotation":[12,-15,-14],"translation":[-1.4,5.4,-.3],"scale":[.58,.58,.58]},
 "ground":{"rotation":[0,0,0],"translation":[0,2,0],"scale":[.55,.55,.55]},"fixed":{"rotation":[0,0,0],"scale":[.72,.72,.72]}}
def build(stage,focus=0):
 els=[];t=stage/20;charge=t*t*(3-2*t);pull=5.7*charge
 def rod(a,b,w,depth,mat,z=8,light=0,aura=False,edge=None):
  a=world(a);b=world(b);x=(a[0]+b[0])/2;y=(a[1]+b[1])/2;l=math.dist(a,b);ang=math.degrees(math.atan2(a[0]-b[0],b[1]-a[1]))
  overlap=min(.095,max(.022,w*.13))
  obj={"from":[round(x-w/2,4),round(y-l/2-overlap,4),round(z-depth/2,4)],
    "to":[round(x+w/2,4),round(y+l/2+overlap,4),round(z+depth/2,4)],
    "rotation":{"axis":"z","origin":[round(x,4),round(y,4),round(z,4)],"angle":round(ang,4),"rescale":False},
    "faces":{f:{"texture":"#atlas","uv":UV(edge if edge and f in ("east","west","up","down") else mat,f)} for f in faces}}
  if aura:obj["faces"]={f:{"texture":"#aura","uv":[0,0,16,16]} for f in faces}
  if light:obj.update(light_emission=light,shade=False)
  assert all(-16<=q<=32 for q in obj["from"]+obj["to"])
  els.append(obj)
 def spline(pts,i,u):
  a=pts[max(0,i-1)];b=pts[i];c=pts[i+1];d=pts[min(len(pts)-1,i+2)]
  return tuple(.5*((2*b[k])+(-a[k]+c[k])*u+(2*a[k]-5*b[k]+4*c[k]-d[k])*u*u+(-a[k]+3*b[k]-3*c[k]+d[k])*u*u*u) for k in (0,1))
 def off(a,b,s):
  dx=b[0]-a[0];dy=b[1]-a[1];length=max(.0001,math.hypot(dx,dy));nx=dy/length;ny=-dx/length
  return (a[0]+s*nx,a[1]+s*ny),(b[0]+s*nx,b[1]+s*ny)
 # Graceful handle: arched navy riser with a silver casing, gold bands and a
 # tactile leather center. Keep the handle center where the hand expects it.
 rod((0,-1.66),(0,1.66),1.02,1.28,"midnight",edge="darksteel")
 rod((0,-1.25),(0,1.25),.91,1.35,"leather")
 for y in [-1.50,-1.10,1.10,1.50]:
  rod((0,y-.08),(0,y+.08),1.16,1.47,"gold",edge="deepgold")
 for y in [-.92,-.54,-.16,.22,.60]:
  rod((-.03,y),(.03,y+.09),.92,1.38,"darksteel")
 # Jewel is a small true double-faced moonstone set into the front/back
 # casing, not a floating orb (avoids casting/arrow view obstruction).
 for zsign in (-1,1):
  z=8+zsign*.72
  rod((-.12,-.34),(-.12,.34),.55,.16,"gold",z,edge="deepgold")
  rod((-.12,-.23),(-.12,.23),.37,.21,"crystal",z+zsign*.075,5+min(9,focus+int(charge*3)),edge="silver")
  rod((-.12,-.09),(-.12,.09),.22,.24,"moon",z+zsign*.08,7+int(charge*3))
 # sculpted crescent limbs taper toward hooked silver tips; front face is
 # blue enamel with a gilt root, dorsal titanium blade with gold filigree.
 for sign in (-1,1):
  pts=[(0,sign*1.48),(.56,sign*2.18),(1.48-pull*.06,sign*3.34),
       (2.10-pull*.11,sign*5.17),(1.85-pull*.17,sign*7.15),
       (.76-pull*.23,sign*8.94),(-.70-pull*.28,sign*(10.52-pull*.12)),
       (-.41-pull*.28,sign*(11.10-pull*.13))]
  ws=[1.10,1.34,1.43,1.16,.79,.48,.24,.125]
  ds=[1.06,1.13,1.02,.82,.61,.40,.22,.15]
  for i in range(7):
   num=4
   for j in range(num):
    s0=j/num;s1=(j+1)/num;m=(s0+s1)*.5
    a=spline(pts,i,s0);b=spline(pts,i,s1)
    w=ws[i]*(1-m)+ws[i+1]*m;d=ds[i]*(1-m)+ds[i+1]*m
    rod(a,b,w,d,"silver",edge="darksteel")
    # Slight central tapered relief, back larger than rim: no coplanar faces.
    rod(a,b,w*.70,d+.11,"lapis" if i<5 else "ivory",edge="gold")
    if i<6:
     a1,b1=off(a,b,sign*w*.23)
     rod(a1,b1,max(.055,w*.115),d+.23,"gold",edge="deepgold")
     a2,b2=off(a,b,-sign*w*.28)
     rod(a2,b2,max(.043,w*.085),d+.17,"whitegold")
    if i<5:
     a1,b1=off(a,b,-sign*w*.08)
     rod(a1,b1,max(.05,w*(.065+.035*charge)),d+.16,"moon",light=3+int(5*charge)+min(3,focus))
   # Inlaid separate medallion at broad root of limb and engraved tendons.
   if i in (1,2,3):
    a=spline(pts,i,.28);b=spline(pts,i,.73)
    for zsign in (-1,1):
     z=8+zsign*(ds[i]*.5+.09)
     rod(a,b,ws[i]*.48,.12,"giltetch" if i==1 else "etched",z,edge="gold")
  # Secondary elongated crescent branches form the characteristic Artemis
  # silhouette. Mirror both limbs, follow bending root but remain attached.
  arc=[(.33-pull*.02,sign*2.10),(-.57-pull*.04,sign*3.12),(-.77-pull*.06,sign*4.32),
       (-.22-pull*.09,sign*5.42),(1.08-pull*.12,sign*6.16),(1.85-pull*.16,sign*6.87)]
  widths=[.31,.43,.39,.29,.18,.10];depths=[.50,.49,.42,.32,.22,.16]
  for i in range(5):
   for j in range(3):
    m=(j+.5)/3;a=spline(arc,i,j/3);b=spline(arc,i,(j+1)/3)
    w=widths[i]*(1-m)+widths[i+1]*m;d=depths[i]*(1-m)+depths[i+1]*m
    rod(a,b,w,d,"gold",edge="deepgold")
    rod(a,b,w*.57,d+.13,"ivory" if i<3 else "silver")
    if i in (1,2,3):rod(a,b,w*.18,d+.18,"moon",light=5+min(5,focus+int(charge*3)))
  # Petal struts truly connect each sculpted branch to the moving limb;
  # sample the spline for every draw state rather than eyeballing locations.
  def at_y(curve,y):
   samples=(spline(curve,i,k/40) for i in range(len(curve)-1) for k in range(41))
   return min(samples,key=lambda p:abs(p[1]-y))
  for j in range(3):
   y=sign*(3.25+j*.84)
   c=at_y(pts,y);p=at_y(arc,y+sign*.40)
   mid=((c[0]+p[0])*.5,(c[1]+p[1])*.5-sign*.09)
   for zsign in (-1,1):
    z=8+zsign*.235
    rod(c,mid,.22,.28,"silver",z,edge="deepgold")
    rod(mid,p,.14,.24,"gold",z,edge="deepgold")
    rod(c,mid,.07,.31,"crystal",z,5+min(4,focus))
    rod(mid,p,.045,.27,"moon",z,6+min(4,focus))
  # Fine lunar crescent shoulder, seated in the riser, elegantly opening
  # with focus but no detached orbiting furniture or mechanical shapes.
  for i in range(15):
   a=.24+i*2.05/15;b=.24+(i+1)*2.05/15
   def flank(q):return (1.16+.36*math.sin(q)-pull*.05,sign*(2.78+.96*math.cos(q)))
   rod(flank(a),flank(b),.13,.29,"gold")
   rod(flank(a),flank(b),.055,.34,"moon",light=6+min(5,focus))
  # Taut bowstrings connect real limb tips, nock never ceases to be held.
  endpoint=pts[-1];mid=(-.41-pull,0)
  # The real bent cord itself emits moonlight, rather than spawning loops
  # around the hand. Outer cyan line and a more intense white-cyan core use
  # different non-coplanar cross-sections; both share the moving nock.
  rod(endpoint,mid,.064+.068*charge,.085+.052*charge,"crystal",light=5+int(9*charge))
  rod(endpoint,mid,.043+.044*charge,.100+.068*charge,"string",light=8+int(7*charge))
  if stage:
   rod(endpoint,mid,.029+.030*charge,.112+.075*charge,"moon",light=11+int(4*charge))
  # A single small moonstone catch at each nock, not a mass of cubes.
  prev=spline(pts,6,.78)
  rod(prev,endpoint,.145,.205,"whitegold",edge="gold")
 if stage:
  # One real silver-lunar energy arrow physically nocked on the same moving
  # cord in every draw state. Charge grows its shaft, collar and facets, never
  # a detached world-space loop or oversized foreground sprite. Coordinates
  # are the bow's native XY plane and Z depth (same model in either hand).
  tail=(-.41-pull,0)
  point=(3.36+.40*charge,0)
  head_base=point[0]-.46-.19*charge
  head_tip=point[0]+.36+.54*charge
  shaft_w=.105+.105*charge
  shaft_d=.13+.14*charge
  shaft_light=10+int(5*charge)
  # The shaft runs exactly from the moving string to the central head.
  rod(tail,(head_base+.07,0),shaft_w,shaft_d,"crystal",edge="silver",light=shaft_light-2)
  rod((tail[0]+.035,0),(head_base+.08,0),shaft_w*.54,shaft_d+.06,"moon",light=shaft_light)
  # Slender antique gold nock hugs the string; full-draw silver petals
  # remain connected to the actual arrow rather than orbiting the camera.
  rod(tail,(tail[0]+.32+.13*charge,0),.18+.07*charge,.19+.06*charge,"whitegold",edge="gold",light=6+int(4*charge))
  for sign in (-1,1):
   a=(tail[0]+.12,0);b=(tail[0]+.27+.16*charge,sign*(.12+.08*charge));c=(tail[0]+.74+.14*charge,sign*.045)
   rod(a,b,.10+.045*charge,.12+.04*charge,"silver",edge="gold")
   rod(b,c,.125+.06*charge,.12+.04*charge,"ivory",edge="silver")
   rod(a,b,.049+.025*charge,.164+.04*charge,"moon",light=11+int(4*charge))
   rod(b,c,.043+.025*charge,.164+.04*charge,"string",light=11+int(4*charge))
  # Sculpt the long 3D lance-head in tightening sections. Its bright central
  # core and beveled shoulders taper to one recognizable silver moon point.
  shape=[(0,.20),(.15,.65),(.32,1.),(.60,.69),(.83,.31),(1.,.055)]
  hw=.25+.31*charge;hd=.25+.26*charge
  for i in range(len(shape)-1):
   u0,w0=shape[i];u1,w1=shape[i+1];cx=head_base+(head_tip-head_base)*u0;nx=head_base+(head_tip-head_base)*u1
   w=(w0+w1)*.5
   rod((cx,0),(nx,0),max(.05,hw*w),max(.055,hd*w),"silver",edge="crystal",light=8+int(4*charge))
   rod((cx,0),(nx,0),max(.027,hw*w*.46),max(.05,hd*w+.055),"moon",light=12+int(3*charge))
  # Paired backward-facing head facets: their glowing roots attach to the
  # same shaft. Small at the first pull, sharper and deeper at full moonlight.
  for sign in (-1,1):
   a=(head_base+(head_tip-head_base)*.35,0)
   b=(head_base-.10-.14*charge,sign*(.16+.14*charge))
   c=(head_base-.37-.16*charge,sign*.05)
   rod(a,b,.12+.07*charge,.16+.09*charge,"whitegold",edge="gold",light=7+int(4*charge))
   rod(b,c,.075+.065*charge,.12+.07*charge,"silver",edge="crystal",light=9+int(4*charge))
   rod(a,b,.045+.04*charge,.19+.09*charge,"moon",light=12+int(3*charge))
  if stage>=4:
   # A pair of minute charged ribbons holds tightly to the actual shaft.
   # All vertices remain within 0.24 model units of its axis; no broad ring.
   length=head_base-tail[0]
   for sign in (-1,1):
    n=16
    limit=min(1,(t-.12)/.70)
    def thread(u):
     x=tail[0]+.40+(length-.58)*u
     radius=(.055+.15*charge)*math.sin(math.pi*u)**.75
     ang=4*math.pi*u+sign*math.pi*.5
     return (x,sign*radius*math.sin(ang)),8+sign*radius*math.cos(ang)
    for j in range(n):
     a=j/n;b=(j+1)/n
     if a>=limit:break
     pa,za=thread(a);pb,zb=thread(min(b,limit))
     if math.dist(pa,pb)<.007:continue
     rod(pa,pb,.032+.052*charge,.045+.035*charge,"moon",(za+zb)*.5,14,True)

 name=("moonhunter" if focus==0 else "moonhunter_focus98_"+str(focus)) if stage==0 else "moonhunter_draw98_"+str(stage).zfill(2)
 # Upright resting grip, ease to native aiming orientation over early draw stages.
 pose=json.loads(json.dumps(display));q=min(1,stage/4);pitch=round(-25-55*q*q*(3-2*q),4)
 for side in ("righthand","lefthand"):pose["thirdperson_"+side]["rotation"][0]=pitch
 # Native vanilla hand moves from low oblique idle into aiming. Ease only
 # the early five item states (250 ms); hold a steady grip thereafter.
 q=min(1,stage/5);q=q*q*(3-2*q)
 rx=round(12+8*q,4);ry=round(165+13*q,4);rz=round(14+36*q,4)
 pos=[round(a+(b-a)*q,4) for a,b in zip((-1.4,5.4,-.3),(.03,4.89,-.27))]
 for side,angles in (("righthand",[rx,ry,rz]),("lefthand",[rx,ry-180,-rz])):
  pose["firstperson_"+side].update(rotation=angles,translation=pos,scale=[.58,.58,.58])
 (MD/(name+".json")).write_text(json.dumps({"ambientocclusion":False,"gui_light":"front","textures":{"atlas":"everterra_next:item/moonhunter_atlas","particle":"everterra_next:item/moonhunter_atlas","aura":"everterra_next:item/moonhunter_aura_strip"},"elements":els,"display":pose},separators=(",",":")),encoding="utf-8")
 return name,len(els)
result=[build(i) for i in range(21)]+[build(0,i) for i in range(1,6)]
def model(name):return {"type":"minecraft:model","model":"everterra_next:item/"+name}
idle={"type":"minecraft:range_dispatch","property":"everterra_next:artemis_focus","fallback":model("moonhunter"),"entries":[{"threshold":i,"model":model("moonhunter_focus98_"+str(i))} for i in range(1,6)]}
(IT/"moonhunter.json").write_text(json.dumps({"model":{"type":"minecraft:range_dispatch","property":"everterra_next:artemis_draw","fallback":idle,"entries":[{"threshold":.001 if i==1 else round(i/20,4),"model":model("moonhunter_draw98_"+str(i).zfill(2))} for i in range(1,21)]}},separators=(",",":")),encoding="utf-8")
print("MOONHUNTER 103 BOW MODEL PASS",result)

