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
 "midnight":("090b19","3e4b7b"),"silver":("506377","f4fbff"),"gold":("784419","ffda85"),
 "deepgold":("351c10","c88b48"),"lapis":("221443","7372c9"),"moon":("2ee2ff","ffffff"),
 "leather":("101725","435b74"),"enchanted":("5919ce","f2a5ff"),"ivory":("8494aa","fff6db"),
 "crystal":("0453c9","48dcff"),"darksteel":("111525","5b6f89"),"string":("009ee4","82ffff"),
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
   # Deliberate geometric alloy planes, chamfered edge highlights and
   # forged angular facets. No repeating corrugated bands on curved pieces.
   rim=.24*math.exp(-edge*56)-.10*math.exp(-((edge-.075)/.026)**2)
   plane1=.30 if u<.28+.12*v else .10 if u<.66-.1*v else -.09
   plane2=.13 if u+v<.65 else -.03 if u+v>1.47 else .045
   sweep=.12*math.exp(-((u-.23)/.21)**2)
   glint=.10*math.exp(-((u-.68+.13*v)/.06)**2)
   brush=.006*math.sin(v*270+u*4)+.009*noise
   val=.38+rim+plane1+plane2+sweep+glint+brush
   if name in ("gold","deepgold","whitegold","giltetch"):
    val=.36+rim+plane1*.83+plane2+.19*math.exp(-((u-.22)/.18)**2)+glint+brush
   if name in ("midnight","lapis","darksteel"):
    val=.22+rim*.55+plane1*.60+plane2*.55+.13*math.exp(-((u-.35)/.2)**2)+brush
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

# Held light is texture-driven rather than dozens of mechanical rings.
# Separate core, streaming veil, and comet-feather atlas. All procedural
# 128-square texels are authored directly with tapered opacity, moving
# pulse envelopes, and smooth cyan-white to twilight-violet gradients.
aw=128;frames=16
core=bytearray(64*64*4)
for y in range(64):
 for x in range(64):
  u=(x+.5)/64;d=abs(u-.5)*2
  white=math.exp(-(d/.46)**2);rgb=(round(48+207*white),round(213+42*white),255)
  i=(y*64+x)*4;core[i:i+4]=bytes((*rgb,255))
png(TX/"moonhunter107_core.png",64,64,core)
def clamp(q):return max(0,min(1,q))
def smooth(q):q=clamp(q);return q*q*(3-2*q)
def packet(t,p,r):
 d=min(abs(t-p),abs(t-p+1),abs(t-p-1));return math.exp(-(d/r)**2)
def create_wisps(path,kind):
 buf=bytearray(aw*aw*frames*4)
 for f in range(frames):
  phase=f/frames;theta=2*math.pi*phase
  for y in range(aw):
   t=1-(y+.5)/aw  # v=1 at nock end, v=0 at tip
   # Variations drift forward; the tail and tip taper organically instead
   # of meeting a hard rectangular edge. Flare is wider nearer its tail.
   base=math.sin(math.pi*t)**(.52 if kind=="flow" else .43)
   env=base*(.70+.30*t if kind=="flow" else 1.15-.70*t)
   surge=.56+.44*packet(t,phase,.12)
   wave=.5+.5*math.sin(math.pi*6*t-theta)
   center=.045*math.sin(5.7*t-theta)+.028*math.sin(14*t-2*theta)
   for x in range(aw):
    # A continuous veil with two uneven feather-like streamlines, never
    # a tube, segmented circle or fixed solid lattice. Texture alpha is
    # thin/faint at its outermost edge, strong cyan around the white axis.
    u=((x+.5)/aw-.5)*2
    w=max(.035,env*(.40 if kind=="flow" else .60))
    along=math.exp(-((u-center)/(w*.53))**2)
    p1=.50*env*math.sin(2.2*math.pi*t-theta*.65+.5)+.17*env
    p2=-.45*env*math.sin(2.7*math.pi*t-theta*.75+1.)-.18*env
    strand1=math.exp(-((u-p1-center)/(max(.027,w*.19)))**2)*(.40+.60*packet(t,(phase+.22)%1,.27))
    strand2=math.exp(-((u-p2-center)/(max(.027,w*.16)))**2)*(.45+.55*packet(t,(phase+.60)%1,.23))
    halo=math.exp(-((u-center)/(w*1.10))**2)
    white=clamp(along*(.60+.40*surge)+.40*max(strand1,strand2))
    alpha=clamp(base**.62*(.45*halo+.54*along+.40*max(strand1,strand2))*(.76+.24*surge))
    # Cyan base, cool purple at subtle outer tips, almost white center.
    violet=clamp((abs(u-center)/(w+.001)-.38)*.36)*(1-white)
    cr=round(17+225*white+116*violet)
    cg=round(135+119*white+55*alpha-79*violet)
    cb=round(223+32*max(white,violet))
    i=((f*aw+y)*aw+x)*4
    buf[i:i+4]=bytes((max(0,min(255,cr)),max(0,min(255,cg)),max(0,min(255,cb)),round(255*alpha)))
 png(TX/path,aw,aw*frames,buf)
 (TX/(path+".mcmeta")).write_text(json.dumps({"animation":{"frametime":1,"interpolate":True}}),encoding="utf-8")
create_wisps("moonhunter107_flow.png","flow")
create_wisps("moonhunter107_flare.png","flare")
def UV(mat,face):
 i=mats.index(mat);x=(i%4)*4;y=(i//4)*4
 # 3-pixel guard, no atlas bleeding when mip-mapped. Distinguish cut faces.
 return [x+.052,y+.052,x+3.948,y+3.948] if face not in ("up","down") else [x+.6,y+.6,x+3.4,y+3.4]
def world(p):
 x,y=p;return 8+(x+y)*.70710678,8+(-x+y)*.70710678
faces=("north","south","east","west","up","down")
display={"gui":{"rotation":[15,23,3],"translation":[0,0,0],"scale":[.73,.73,.73]},
 "thirdperson_righthand":{"rotation":[45,90,0],"translation":[-1,-2,1],"scale":[1.50,1.50,1.50]},
 "thirdperson_lefthand":{"rotation":[45,-90,0],"translation":[-1,-2,1],"scale":[1.50,1.50,1.50]},
 "firstperson_righthand":{"rotation":[153.8207,15.7859,-122.6453],"translation":[-1.92,7.76,-1.92],"scale":[.58,.58,.58]},
 "firstperson_lefthand":{"rotation":[-26.1793,-15.7859,-57.3547],"translation":[-1.92,7.76,-1.92],"scale":[.58,.58,.58]},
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
 # Selene Nightwarden: an angular relic with deliberate alternating
 # obsidian chassis and forged armor plates, not a plain symmetric C shell.
 # Every piece is sculpted using native cuboids with actual 3D cross-section
 # relief while preserving the established axis, grip and nock coordinates.
 def lerp(a,b,u):return (a[0]+(b[0]-a[0])*u,a[1]+(b[1]-a[1])*u)
 def blade(path,width,depth,metal="silver",core="lapis",steps=3,accent=True):
  # Each discrete blade segment features a dark bevel, raised metal flank,
  # recessed tinted core and a narrow highlighted edge. Angular articulation
  # is deliberate; no tiny ribs crammed along an undifferentiated curve.
  steps=min(steps,2)
  for i in range(len(path)-1):
   for j in range(steps):
    a=lerp(path[i],path[i+1],j/steps);b=lerp(path[i],path[i+1],(j+1)/steps)
    u=(j+.5)/steps;w=width[i]*(1-u)+width[i+1]*u;d=depth[i]*(1-u)+depth[i+1]*u
    rod(a,b,w,d,"darksteel",edge="midnight")
    rod(a,b,w*.84,d+.12,metal,edge="gold")
    if w>.32:rod(a,b,w*.52,d+.235,core,edge="silver")
    if accent and w>.78:
     a1,b1=off(a,b,w*.27)
     rod(a1,b1,max(.055,w*.11),d+.17,"gold",edge="deepgold")
 def gem(cx,cy,zbase,w,h,power,kind="crystal"):
  # A physically faceted raised precious stone and a thick sloping gold
  # setting. Six axial rows change cross-section and depth, no flat plaque.
  shape=[(-1.,.12),(-.53,.73),(0.,1.),(.53,.73),(1.,.12)]
  for za in (-1,1):
   z0=8+za*zbase
   for i in range(len(shape)-1):
    a,wa=shape[i];b,wb=shape[i+1];f=(wa+wb)*.5
    va=(cx,cy+a*h*.5);vb=(cx,cy+b*h*.5)
    rod(va,vb,w*(f+.13),.28,"gold",z0+za*.02,edge="deepgold")
    rod(va,vb,w*f,.19+.20*f,kind,z0+za*(.13+.04*f),power,edge="enchanted")
    rod(va,vb,max(.05,w*f*.43),.23+.22*f,"moon",z0+za*(.13+.055*f),min(15,power+3))
 def crescent(cx,cy,zbase,rx,ry,power):
  # Engraved/open lunar crescent built from a real raised beveled arc,
  # nestling around the cabochon rather than a textured square medallion.
  for za in (-1,1):
   for i in range(7):
    a=-2.3+i*4.6/7;b=-2.3+(i+1)*4.6/7
    def c(k):return (cx-rx*math.cos(k),cy+ry*math.sin(k))
    t=(i+.5)/7;w=.115+.13*math.sin(math.pi*t)
    rod(c(a),c(b),w,.215,"gold",8+za*zbase,edge="deepgold")
    rod(c(a),c(b),w*.55,.28,"whitegold",8+za*zbase,light=max(2,power-5),edge="silver")
 # Dark wrapped grip stays centered at 8,8,8. Armor at either grip end is
 # shaped like a pointed ceremonial collar with strong silver/gold contrasts.
 rod((0,-1.66),(0,1.66),1.05,1.28,"midnight",edge="darksteel")
 rod((0,-1.10),(0,1.10),.93,1.35,"leather")
 for y in (-.87,-.52,-.17,.18,.53,.88):
  rod((-.035,y),(.035,y+.07),.95,1.40,"darksteel")
 for sign in (-1,1):
  collar=[(0,sign*1.04),(0,sign*1.31),(.06,sign*1.54),(.14,sign*1.78)]
  blade(collar,[1.02,1.46,1.34,1.05],[1.24,1.51,1.43,1.24],"gold","midnight",2,False)
 # Narrow real diamond at the hand, not a big sphere at the arrow line.
 gem(0,0,.74,.48,.68,7+int(5*charge)+min(3,focus))
 for sign in (-1,1):
  accent=1. if sign>0 else .86
  # Tension-bearing spine follows hard knuckles rather than uniform smooth
  # bend. The primary endpoints, nock, and flex coefficients remain.
  pts=[(0,sign*1.48),(.48-pull*.015,sign*2.18),(1.22-pull*.055,sign*3.30),
       (2.13-pull*.095,sign*4.38),(2.45-pull*.13,sign*5.70),
       (1.91-pull*.18,sign*7.08),(1.02-pull*.22,sign*8.35),
       (.34-pull*.25,sign*9.26),(-.70-pull*.28,sign*(10.52-pull*.12)),
       (-.41-pull*.28,sign*(11.10-pull*.13))]
  # Dark prismatic chassis with articulated reinforced knuckle junctions.
  ws=[1.10,1.30,1.40,1.18,1.43,.96,.67,.43,.25,.16]
  ds=[1.04,1.16,1.28,1.07,1.30,.85,.55,.36,.25,.17]
  for i in range(len(pts)-1):
   for j in range(2):
    u=(j+.5)/2;a=lerp(pts[i],pts[i+1],j/2);b=lerp(pts[i],pts[i+1],(j+1)/2)
    w=ws[i]*(1-u)+ws[i+1]*u;d=ds[i]*(1-u)+ds[i+1]*u
    rod(a,b,w,d,"midnight",edge="darksteel")
    if i in (0,3,5,7,8):rod(a,b,w*.66,d+.12,"darksteel",edge="lapis")
    if i<8:
     rod(a,b,max(.055,w*.15),d+.19,"crystal",light=5+int(9*charge)+min(1,focus))
  # Heavy shoulder plate: twin offset weapon-blades with crisp pointed
  # shoulders and an elegant raised edge. Distinct upper/lower ornamentation.
  a=pts[1];c=pts[2];d=pts[3]
  crest=[a,(.28-pull*.045,sign*2.73),(1.16-pull*.060,sign*3.36),
         (2.10-pull*.092,sign*4.33)]
  blade(crest,[1.38,2.18,2.28,1.42],[1.24,1.43,1.39,1.04],"silver","lapis",3)
  inner=[(.22-pull*.02,sign*1.94),(-.52-pull*.04,sign*2.72),
         (-.85*accent-pull*.058,sign*3.51),(-.30-pull*.08,sign*(4.49+.20*accent))]
  blade(inner,[.92,1.28,1.03,.10],[.90,1.13,.75,.12],"whitegold","silver",3)
  outer=[(.92-pull*.048,sign*2.68),(2.08-pull*.074,sign*3.13),
         (2.89*accent-pull*.09,sign*3.77),(3.13*accent-pull*.11,sign*4.40)]
  blade(outer,[1.07,1.03,.62,.09],[.99,.88,.53,.12],"silver","midnight",3)
  # Knuckle: sapphire/obsidian middle joint stands visible between the
  # separated plates. Golden edge wings create a distinctive broken profile.
  a=pts[3];b=pts[4];c=pts[5]
  plate=[(a[0]-.09,a[1]),(b[0]+.14,b[1]),(c[0]+.05,c[1])]
  blade(plate,[1.47,2.30,1.19],[1.16,1.50,.96],"silver","lapis",4)
  # Tapered split prong on outer knuckle, mirrored but less pronounced on
  # lower limb. Its broad root enters armor before opening into a point.
  fork=[(a[0]+.12,a[1]+sign*.12),(2.82*accent-pull*.10,sign*4.93),
        (3.13*accent-pull*.14,sign*5.77),(2.92*accent-pull*.17,sign*(6.73+.12*accent))]
  blade(fork,[1.07,1.09,.67,.095],[1.00,1.05,.66,.13],"whitegold","midnight",3)
  # Three-dimensional lunar stones and their curved engraved bezels,
  # raised from the forged shoulder so their profile survives far views.
  gc=(1.16-pull*.060,sign*3.36);gem(gc[0],gc[1],.77,.93,1.06,7+int(5*charge)+min(2,focus))
  crescent(gc[0]+.055,gc[1],.91,.62,.78,6+int(6*charge))
  kc=(2.45-pull*.13,sign*5.70);gem(kc[0],kc[1],.83,1.18,1.28,8+int(6*charge)+min(1,focus),"crystal" if sign>0 else "enchanted")
  crescent(kc[0]+.07,kc[1],.97,.76,.83,7+int(5*charge))
  # Outer horn guards reveal segmented black metal and brighter silver
  # dorsal plates. The elegant taper contrasts sharply with heavy shoulders.
  mid=[pts[5],(1.55-pull*.205,sign*7.70),pts[6],pts[7]]
  blade(mid,[1.32,1.18,.82,.48],[.90,.79,.56,.32],"silver","midnight",3)
  tip=[pts[7],pts[8],pts[9]]
  blade(tip,[.51,.31,.19],[.35,.23,.16],"whitegold","silver",3,False)
  # Forked nock horn, not a smooth paper-thin hook. Each tapered prong joins
  # the main tip body, leaving the authentic cord attachment unchanged.
  horn=[pts[6],(.98*accent-pull*.23,sign*9.00),
        (.75*accent-pull*.27,sign*(10.02-pull*.09)),(.22-pull*.28,sign*(10.91-pull*.13))]
  blade(horn,[.60,.66,.38,.07],[.43,.43,.30,.10],"silver","lapis",3)
  claw=[pts[7],(-.84-pull*.27,sign*(9.73-pull*.08)),
        (-1.20*accent-pull*.28,sign*(10.57-pull*.12)),(-.90-pull*.28,sign*(11.02-pull*.13))]
  blade(claw,[.51,.65,.30,.07],[.40,.46,.27,.09],"whitegold","midnight",3)
  # Precise string catch at primary tip; every pull uses real limb endpoints.
  endpoint=pts[-1];prev=lerp(pts[-2],endpoint,.68);mid=(-.41-pull,0)
  rod(prev,endpoint,.27,.31,"gold",edge="whitegold")
  rod(prev,endpoint,.14,.36,"silver",edge="gold")
  rod(endpoint,mid,.064+.095*charge,.09+.072*charge,"crystal",light=8+int(7*charge))
  rod(endpoint,mid,.040+.058*charge,.11+.083*charge,"string",light=10+int(5*charge))
  if stage:rod(endpoint,mid,.030+.037*charge,.13+.087*charge,"moon",light=13+int(2*charge))

 if stage:
  # Exact original moving nock and arrow plane. One narrow, luminous shaft
  # born of white-cyan light. The aura is carried on a handful of crossed
  # tapered emissive sheets, not a rigid purple metal head or coiled cage.
  tail=(-.41-pull,0);point=(3.36+.40*charge,0)
  head_base=point[0]-.46-.19*charge;head_tip=point[0]+.36+.54*charge
  def light_rod(a,b,w,d,tex="core",z=8,emission=15,faces_override=None):
   rod(a,b,w,d,"moon",z,emission)
   el=els[-1];names=faces if faces_override is None else faces_override
   el["faces"]={face:{"texture":"#"+tex,"uv":[0,0,16,16]} for face in names}
  def crossed(a,b,w,tex="flow",z=8):
   # Two actual orthogonal ultra-thin planes share one axis. Transparent
   # texture edges define the irregular feather; no six-faced aura blocks.
   light_rod(a,b,w,.018,tex,z,15,("north","south"))
   light_rod(a,b,.018,w,tex,z,15,("east","west"))
  # A clean thin light core connects the true nock to the spear tip.
  shaft_w=.060+.095*charge;shaft_d=.075+.095*charge
  light_rod(tail,(head_base+.045,0),shaft_w,shaft_d)
  # The nock is a tiny purely luminous bead, not a metal fletching piece.
  light_rod(tail,(tail[0]+.14+.10*charge,0),.075+.10*charge,.085+.11*charge)
  # Four tiny connected faceted core slices yield a sharp, fully luminous
  # arrow point; all broader apparent volume derives from the living veil.
  core_profile=[(0,.95),(.22,1.),(.49,.73),(.75,.41),(1.,.055)]
  for i in range(len(core_profile)-1):
   u,wa=core_profile[i];v,wb=core_profile[i+1]
   a=(head_base+(head_tip-head_base)*u,0);b=(head_base+(head_tip-head_base)*v,0);k=(wa+wb)*.5
   light_rod(a,b,max(.020,shaft_w*k*(1.28+.30*charge)),max(.020,shaft_d*k*(1.48+.35*charge)))
  # The existing physical cord remains intact. Directional pulses stream
  # from each of its two old limb endpoints toward the moving nock. At early
  # pull only the core is visible; both strings begin to shimmer together.
  if stage>=3:
   for sign in (-1,1):
    end=(-.41-pull*.28,sign*(11.10-pull*.13))
    # Only the inward pulse is wide. It follows the real pulled line all
    # the way into the nock, never touches the central aiming region.
    crossed(end,tail,.055+.135*charge,"flow")
   # A long primary jacket hugs the actual shaft without obscuring it.
   # Animated feather veins travel along its length from nock to head.
   crossed((tail[0]+.025,0),(head_base+.06,0),.125+.58*charge,"flow")
   # The head flares as a soft, irregular tapered comet, not a metal gem.
   crossed((head_base-.19-.47*charge,0),(head_tip+.035,0),.22+.86*charge,"flare")
  if stage>=7:
   # Short curved side wisps stay attached to the core. Their wide part is
   # near the tail, swept toward the front, and each texture ends softly.
   length=head_base-tail[0]
   for sign in (-1,1):
    a=(tail[0]+.09+length*.09,0)
    b=(tail[0]+length*.48,sign*(.04+.13*charge))
    c=(tail[0]+length*.69,0)
    light_rod(a,b,.09+.19*charge,.018,"flow",8+sign*.035,15,("north","south"))
    light_rod(b,c,.075+.16*charge,.018,"flow",8+sign*.04,15,("north","south"))
   # Short nock convergence veil is concentrated on the real string/shaft
   # junction and feathers forward rather than orbiting as a ring.
   crossed((tail[0]+.025,0),(tail[0]+.74+.22*charge,0),.13+.35*charge,"flare")
  if stage>=12:
   # Two overlapping short comet-feathers feed the point. They originate
   # from its luminous shaft and taper out, no detachable foreground aura.
   for sign in (-1,1):
    a=(head_base-.65-.30*charge,sign*.018)
    b=(head_tip-.12,sign*(.095+.12*charge))
    light_rod(a,b,.105+.27*charge,.018,"flare",8+sign*.085,15,("north","south"))
   # Last remnant of the inward pulse reaches the point; this perpendicular
   # sheet adds strong full-charge depth even when viewed slightly edge-on.
   light_rod((head_base-.38,0),(head_tip-.045,0),.018,.18+.51*charge,"flow",8,15,("east","west"))

 name=("moonhunter" if focus==0 else "moonhunter_focus98_"+str(focus)) if stage==0 else "moonhunter_draw98_"+str(stage).zfill(2)
 # Native ItemInHandLayer applies Rx(-90) * Ry(180) after the arm.
 # All stages share the same wrist-coupled pose: local shaft axis maps
 # to arm +Y (toward fist instead of shoulder), local limb to arm -Z.
 # This keeps X axial roll and R upward arm aiming intact.
 pose=json.loads(json.dumps(display))
 # Native vanilla hand moves from low oblique idle into aiming. Ease only
 # the early five item states (250 ms); hold a steady grip thereafter.
 q=min(1,stage/5);q=q*q*(3-2*q)
 rx,ry,rz=[round(a+(b-a)*q,4) for a,b in zip((153.8207,15.7859,-122.6453),(191.5165,3.6385,-134.6838))]
 pos=[round(a+(b-a)*q,4) for a,b in zip((-1.92,7.76,-1.92),(.4183,5.9306,-1.297))]
 for side,angles in (("righthand",[rx,ry,rz]),("lefthand",[round(rx-180,4),-ry,round(-180-rz,4)])):
  pose["firstperson_"+side].update(rotation=angles,translation=pos,scale=[.58,.58,.58])
 textures={"atlas":"everterra_next:item/moonhunter_atlas","particle":"everterra_next:item/moonhunter_atlas","aura":"everterra_next:item/moonhunter104_charge"}
 if stage:
  textures.update(core="everterra_next:item/moonhunter107_core",flow="everterra_next:item/moonhunter107_flow",flare="everterra_next:item/moonhunter107_flare")
 (MD/(name+".json")).write_text(json.dumps({"ambientocclusion":False,"gui_light":"front","textures":textures,"elements":els,"display":pose},separators=(",",":")),encoding="utf-8")
 return name,len(els)
result=[build(i) for i in range(21)]+[build(0,i) for i in range(1,6)]
def model(name):return {"type":"minecraft:model","model":"everterra_next:item/"+name}
idle={"type":"minecraft:range_dispatch","property":"everterra_next:artemis_focus","fallback":model("moonhunter"),"entries":[{"threshold":i,"model":model("moonhunter_focus98_"+str(i))} for i in range(1,6)]}
(IT/"moonhunter.json").write_text(json.dumps({"model":{"type":"minecraft:range_dispatch","property":"everterra_next:artemis_draw","fallback":idle,"entries":[{"threshold":.001 if i==1 else round(i/20,4),"model":model("moonhunter_draw98_"+str(i).zfill(2))} for i in range(1,21)]}},separators=(",",":")),encoding="utf-8")
print("MOONHUNTER 107 BOW MODEL PASS",result)

