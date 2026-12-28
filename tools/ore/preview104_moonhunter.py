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
 "midnight":("080e24","486fa8"),"silver":("54718e","fcffff"),"gold":("81521c","ffdd87"),
 "deepgold":("38200c","d49e42"),"lapis":("101a42","5686cc"),"moon":("2ee2ff","ffffff"),
 "leather":("101725","435b74"),"enchanted":("5919ce","f2a5ff"),"ivory":("8494aa","fff6db"),
 "crystal":("0453c9","48dcff"),"darksteel":("171f3d","647ca5"),"string":("009ee4","82ffff"),
 "etched":("0b183b","71efff"),"giltetch":("78501a","ffe9b0"),"arrow":("55453a","c8b293"),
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
   if name=="string":val=.72+.17*math.sin(v*48+u*18)+rim*.3
   rgb=mix(base,high,val)
   idx=((i//4*tile+y)*N+i%4*tile+x)*4
   px[idx:idx+4]=bytes((*rgb,255))
def chunk(tag,data): return struct.pack(">I",len(data))+tag+data+struct.pack(">I",zlib.crc32(tag+data)&0xffffffff)
def png(path,w,h,pixels):
 raw=b"".join(b"\0"+pixels[y*w*4:(y+1)*w*4] for y in range(h))
 path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
png(TX/"moonhunter_atlas.png",N,N,px)
# A separate genuinely animated cyan/violet held-energy texture. No mip
# enlargement of a tiny source. Opaque bright filament, saturated outer
# band and soft cutout rim are linked to each little ribbon cuboid.
aw=128;frames=16;ah=aw*frames;buf=bytearray(aw*ah*4)
for f in range(frames):
 phase=2*math.pi*f/frames
 for y in range(aw):
  v=y/(aw-1)
  for x in range(aw):
   u=x/(aw-1);shift=.095*math.sin(u*math.pi*2+phase)
   d=abs(v-.5-shift);core=math.exp(-(d/.11)**2);band=math.exp(-(d/.31)**2)
   wave=.5+.5*math.sin(u*math.pi*6-phase)
   c=(round(58+190*core+32*wave*(1-core)),round(71+180*band),round(245+10*core))
   if band>.4:
    c=(round(c[0]*(1-band)+18*band+218*core),round(90+164*band),255)
   c=tuple(max(0,min(255,k)) for k in c)
   alpha=max(0,min(255,round(255*(.78*band+.32*core))))
   i=((f*aw+y)*aw+x)*4;buf[i:i+4]=bytes((*c,alpha))
png(TX/"moonhunter104_charge.png",aw,ah,buf)
(TX/"moonhunter104_charge.png.mcmeta").write_text(json.dumps({"animation":{"frametime":2,"interpolate":True}}),encoding="utf-8")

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
 # Argent Moonblade: a more substantial forged warbow, not a ladder-
 # like wire hoop. All heavy forms are continuous solid bevelled segments.
 # Grip center, axle, nock curve and limb tips remain at the same coordinates.
 rod((0,-1.66),(0,1.66),1.08,1.31,"midnight",edge="darksteel")
 rod((0,-1.12),(0,1.12),.93,1.36,"leather")
 for y in (-1.46,1.46):
  rod((0,y-.19),(0,y+.19),1.34,1.50,"deepgold",edge="darksteel")
  rod((0,y-.13),(0,y+.13),1.27,1.56,"gold",edge="whitegold")
  rod((0,y-.035),(0,y+.035),1.21,1.60,"silver",edge="gold")
 for y in (-.86,-.51,-.16,.19,.54,.89):
  rod((-.03,y),(.03,y+.065),.95,1.40,"darksteel")
 # Centre inset: a small moonstone diamond recessed into the real grip,
 # brighter on focusing, mounted front and back (not a floating orb).
 for zsign in (-1,1):
  z=8+zsign*.73
  for j,(y,w) in enumerate(((-.33,.20),(-.11,.50),(.11,.50),(.33,.20))):
   rod((0,y-.11),(0,y+.11),w+.15,.15,"gold",z,edge="deepgold")
   rod((0,y-.095),(0,y+.095),w,.21,"crystal",z+zsign*.055,6+int(4*charge)+min(4,focus),edge="silver")
   rod((0,y-.075),(0,y+.075),max(.08,w*.42),.245,"moon",z+zsign*.07,8+int(6*charge))
 for sign in (-1,1):
  # Original profile: a strong blade shoulder and long elegant recurved
  # horn. Draw flex is continuous; endpoint is identical to P103.
  pts=[(0,sign*1.48),(.40,sign*2.18),(1.15-pull*.055,sign*3.25),
       (2.05-pull*.09,sign*4.68),(2.34-pull*.13,sign*6.16),
       (1.73-pull*.18,sign*7.66),(.62-pull*.23,sign*9.12),
       (-.70-pull*.28,sign*(10.52-pull*.12)),
       (-.41-pull*.28,sign*(11.10-pull*.13))]
  ws=[1.12,1.50,2.08,2.28,1.75,1.09,.53,.27,.14]
  ds=[1.05,1.21,1.39,1.36,1.12,.73,.39,.23,.15]
  for i in range(len(pts)-1):
   num=4 if i in (1,2,3,4) else 3
   for j in range(num):
    lo=j/num;hi=(j+1)/num;p=(lo+hi)*.5
    a=spline(pts,i,lo);b=spline(pts,i,hi)
    w=ws[i]*(1-p)+ws[i+1]*p;d=ds[i]*(1-p)+ds[i+1]*p
    # Dark forged edge holds the complete mass. Shaped overlapping pale
    # alloy plates and inset enamel make actual relief (five depth tiers).
    rod(a,b,w,d,"darksteel",edge="midnight")
    rod(a,b,w*.89,d+.135,"silver" if i<6 else "ivory",edge="whitegold")
    rod(a,b,w*.67,d+.225,"lapis" if i<5 else "silver",edge="gold")
    if i<7:
     a1,b1=off(a,b,sign*w*.30)
     rod(a1,b1,max(.065,w*.17),d+.15,"gold",edge="deepgold")
    if i<5:
     a1,b1=off(a,b,-sign*w*.12)
     rod(a1,b1,max(.055,w*(.060+.050*charge)),d+.285,"crystal",light=5+int(9*charge)+min(1,focus),edge="silver")
    if i>=5:
     # A fine silver cutting ridge on the narrowing outer moon-tip.
     a1,b1=off(a,b,sign*w*.07)
     rod(a1,b1,max(.040,w*.21),d+.285,"whitegold",light=3+int(2*charge))
  # A solid second crescent is forged into each broad shoulder, filling the
  # entire old wire/spoke void. Overlapping blade roots remain joined as the
  # limb bends. The inner peak sweeps up like a silver lunar feather.
  wing=[(.08,sign*1.64),(-.38-pull*.025,sign*2.48),
        (-.27-pull*.05,sign*3.45),(.40-pull*.085,sign*4.60),
        (1.18-pull*.115,sign*5.57),(2.12-pull*.145,sign*6.10)]
  ww=[.72,1.17,1.62,1.57,.98,.16];dd=[.80,.98,1.08,.95,.63,.23]
  for i in range(len(wing)-1):
   for j in range(4):
    u0=j/4;u1=(j+1)/4;p=(u0+u1)*.5
    a=spline(wing,i,u0);b=spline(wing,i,u1)
    w=ww[i]*(1-p)+ww[i+1]*p;d=dd[i]*(1-p)+dd[i+1]*p
    rod(a,b,w,d,"deepgold",edge="midnight")
    rod(a,b,w*.93,d+.14,"whitegold",edge="gold")
    rod(a,b,w*.75,d+.23,"silver",edge="whitegold")
    if i in (1,2,3):
     a2,b2=off(a,b,sign*w*.08)
     rod(a2,b2,max(.045,w*.065),d+.33,"crystal",light=3+int(9*charge)+min(2,focus))
  # Two set-in crescent gemstone panels, rimmed in gold and raised from the
  # shoulder, replace all ladder rungs; 3D facets connect to the wing body.
  for zsign in (-1,1):
   # Large main engraved moonstone medallion follows the bent shoulder.
   c=spline(pts,2,.56);d=spline(pts,3,.42)
   z=8+zsign*.79
   rod(c,d,1.16,.22,"deepgold",z,edge="darksteel")
   rod(c,d,1.02,.30,"gold",z+zsign*.035,edge="whitegold")
   rod(c,d,.78,.36,"etched",z+zsign*.065,5+int(8*charge)+min(2,focus),edge="crystal")
   # Small central ivory diamond crest and sculpted crescent energy face.
   wc=spline(wing,1,.40);wd=spline(wing,2,.46)
   z=8+zsign*.63
   rod(wc,wd,.64,.245,"gold",z,edge="deepgold")
   rod(wc,wd,.48,.315,"etched",z+zsign*.055,8+int(6*charge),edge="crystal")
  # Reinforced tip catches preserve precisely the old string endpoints.
  endpoint=pts[-1];prev=spline(pts,len(pts)-2,.68);mid=(-.41-pull,0)
  rod(prev,endpoint,.230,.285,"gold",edge="whitegold")
  rod(prev,endpoint,.135,.330,"silver",edge="gold")
  # Full-bright taut string grows into a concentrated lunar conduit.
  rod(endpoint,mid,.064+.095*charge,.09+.072*charge,"crystal",light=8+int(7*charge))
  rod(endpoint,mid,.040+.058*charge,.11+.083*charge,"string",light=10+int(5*charge))
  if stage:
   rod(endpoint,mid,.030+.037*charge,.13+.087*charge,"moon",light=13+int(2*charge))

 if stage:
  # Saturated lunar spear, not pale silver stick. The same true nock moves
  # with the string and the head grows in front of the grip during draw.
  tail=(-.41-pull,0);point=(3.36+.40*charge,0)
  head_base=point[0]-.46-.19*charge;head_tip=point[0]+.36+.54*charge
  shaft_w=.14+.26*charge;shaft_d=.16+.23*charge
  rod(tail,(head_base+.08,0),shaft_w,shaft_d,"enchanted",edge="crystal",light=8+int(7*charge))
  rod(tail,(head_base+.09,0),shaft_w*.73,shaft_d+.055,"crystal",light=12+int(3*charge),edge="string")
  rod((tail[0]+.025,0),(head_base+.10,0),shaft_w*.39,shaft_d+.105,"moon",light=13+int(2*charge))
  # Concentrated moonlight enters the real nock: sculpted gold catch and two
  # attaching fins light to turquoise and purple rather than detached VFX.
  rod(tail,(tail[0]+.37+.20*charge,0),.18+.16*charge,.23+.15*charge,"gold",edge="whitegold",light=7+int(5*charge))
  for sign in (-1,1):
   a=(tail[0]+.08,0);b=(tail[0]+.27+.18*charge,sign*(.15+.29*charge));c=(tail[0]+.76+.18*charge,sign*.07)
   rod(a,b,.12+.14*charge,.14+.12*charge,"enchanted",edge="crystal",light=10+int(5*charge))
   rod(b,c,.15+.12*charge,.14+.13*charge,"crystal",edge="string",light=11+int(4*charge))
   rod(a,b,.057+.075*charge,.20+.14*charge,"moon",light=15)
   rod(b,c,.053+.063*charge,.20+.15*charge,"string",light=15)
  # 3-dimensional faceted luminous moonblade head. Purple outside, intense
  # cyan bevel and hot white inner point. Longer tip grows but stays inside
  # the P103 length envelope at every draw state.
  shape=[(0,.16),(.13,.76),(.30,1.),(.47,.84),(.65,.58),(.84,.28),(1.,.035)]
  hw=.32+.78*charge;hd=.28+.60*charge
  for i in range(len(shape)-1):
   a,w0=shape[i];b,w1=shape[i+1];cx=head_base+(head_tip-head_base)*a;nx=head_base+(head_tip-head_base)*b
   w=(w0+w1)*.5
   rod((cx,0),(nx,0),max(.055,hw*w),max(.055,hd*w),"enchanted",edge="crystal",light=8+int(7*charge))
   rod((cx,0),(nx,0),max(.035,hw*w*.72),max(.060,hd*w+.085),"crystal",edge="string",light=14)
   rod((cx,0),(nx,0),max(.023,hw*w*.38),max(.05,hd*w+.12),"moon",light=15)
  # Crescent head fins are thick, sculpted, attached and curve backwards.
  for sign in (-1,1):
   wing=[(head_base+(head_tip-head_base)*.46,0),
         (head_base+.14,sign*(.17+.22*charge)),
         (head_base-.23-.08*charge,sign*(.20+.38*charge)),
         (head_base-.52-.13*charge,sign*(.075+.13*charge))]
   for i in range(3):
    for j in range(2):
     p=(j+.5)/2;a=spline(wing,i,j/2);b=spline(wing,i,(j+1)/2)
     w=(.24+.18*charge)*(1-(i+p)/3*.77)
     rod(a,b,w,.14+.18*charge,"enchanted",edge="crystal",light=11+int(4*charge))
     rod(a,b,w*.6,.20+.19*charge,"crystal",light=14)
     rod(a,b,max(.025,w*.24),.25+.20*charge,"moon",light=15)
  # Visible attached aura encircles the shaft and feeds the head: tightly
  # wound animated twin ribbons with real volume, not floating circles.
  # Radius grows from ~.12 to .43 model units; both ends taper to the shaft.
  if stage>=2:
   length=head_base-tail[0];limit=min(1,(t-.04)/.70)
   n=30
   for side in (-1,1):
    def filament(u):
     x=tail[0]+.29+(length-.40)*u
     rad=(.11+.32*charge)*math.sin(math.pi*u)**.68
     angle=math.pi*3.5*u+(.0 if side==1 else math.pi)
     return (x,rad*math.sin(angle)),8+rad*math.cos(angle)
    for j in range(n):
     u0=j/n;u1=min(limit,(j+1)/n)
     if u0>=limit:break
     a,za=filament(u0);b,zb=filament(u1)
     if math.dist(a,b)<.006:continue
     w=(.055+.10*charge)*(.72+.28*math.sin(math.pi*(u0+u1)/2))
     rod(a,b,w,.09+.10*charge,"moon",(za+zb)*.5,15,True)
   # Shorter second crescent veil at the head. Saturated faceted teal/violet
   # emerges visibly as full pull nears, never larger than the held head.
   if stage>=9:
    for sign in (-1,1):
     for j in range(13):
      def trace(u):
       return (head_base-.20+(head_tip-head_base+.15)*u,
               sign*(.12+.36*charge)*math.sin(math.pi*u))
      a=trace(j/13);b=trace((j+1)/13)
      rod(a,b,.060+.048*charge,.09+.07*charge,"moon",8+sign*.16,15,True)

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
 (MD/(name+".json")).write_text(json.dumps({"ambientocclusion":False,"gui_light":"front","textures":{"atlas":"everterra_next:item/moonhunter_atlas","particle":"everterra_next:item/moonhunter_atlas","aura":"everterra_next:item/moonhunter104_charge"},"elements":els,"display":pose},separators=(",",":")),encoding="utf-8")
 return name,len(els)
result=[build(i) for i in range(21)]+[build(0,i) for i in range(1,6)]
def model(name):return {"type":"minecraft:model","model":"everterra_next:item/"+name}
idle={"type":"minecraft:range_dispatch","property":"everterra_next:artemis_focus","fallback":model("moonhunter"),"entries":[{"threshold":i,"model":model("moonhunter_focus98_"+str(i))} for i in range(1,6)]}
(IT/"moonhunter.json").write_text(json.dumps({"model":{"type":"minecraft:range_dispatch","property":"everterra_next:artemis_draw","fallback":idle,"entries":[{"threshold":.001 if i==1 else round(i/20,4),"model":model("moonhunter_draw98_"+str(i).zfill(2))} for i in range(1,21)]}},separators=(",",":")),encoding="utf-8")
print("MOONHUNTER 104 BOW MODEL PASS",result)

