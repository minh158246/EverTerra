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
 "midnight":("17233f","435d84"),"silver":("9aabc8","f3f7ff"),"gold":("887344","e3c88c"),
 "deepgold":("574930","b79d69"),"lapis":("223452","81a9e0"),"moon":("2ee2ff","ffffff"),
 "leather":("101725","435b74"),"enchanted":("5919ce","f2a5ff"),"ivory":("bdcbe1","f3f7ff"),
 "crystal":("1768b4","86d7ff"),"darksteel":("17233f","577298"),"string":("009ee4","82ffff"),
 "etched":("0b183b","71efff"),"giltetch":("78501a","ffe9b0"),"arrow":("55453a","c8b293"),
 "whitegold":("c1b483","fff9e7")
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
png(TX/"moonhunter111_atlas.png",N,N,px)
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
 # Mooncrown: a continuous silver arc over a recessed midnight spine,
 # sculpted shoulder armor and two opening crescent wings. Preserve the
 # exact bow-relative grip, nock and limb tip coordinates used by the
 # native grip/hand and projectile renderer. All 20 draw models are
 # independently evaluated, not one model moved as a rigid object.
 def sculpt(path,width,depth,metal="silver",inlay="lapis",steps=3,accent=True,shift=0):
  for i in range(len(path)-1):
   for j in range(steps):
    a=spline(path,i,j/steps);b=spline(path,i,(j+1)/steps)
    f=(j+.5)/steps;w=width[i]*(1-f)+width[i+1]*f;d=depth[i]*(1-f)+depth[i+1]*f
    if w<.04:continue
    rod(a,b,w,d,metal,8+shift,edge="silver")
    rod(a,b,w*.88,d+.12,metal,8+shift,light=2+int(charge*2),edge="silver")
    # Narrow inset seam, not a dark plate covering the silver face.
    a1,b1=off(a,b,-w*.29)
    rod(a1,b1,max(.035,w*.075),d+.16,"whitegold",8+shift,edge="deepgold")
    if accent and w>.25:
     a1,b1=off(a,b,w*.22)
     rod(a1,b1,max(.035,w*.15),d+.20,inlay,8+shift,light=4+int(9*charge)+min(2,focus))
 # Compact wrapped center with silver collar and central cut stone; no
 # oversized jewel at the hand or arrow shaft.
 rod((0,-1.50),(0,1.50),1.0,1.23,"midnight",edge="silver")
 rod((0,-1.03),(0,1.03),.88,1.30,"leather")
 for y in (-.82,-.41,0,.41,.82):rod((-.04,y),(.04,y+.09),.93,1.34,"darksteel")
 for sign in (-1,1):
  collar=[(0,sign*.96),(.025,sign*1.23),(.08,sign*1.62),(.32,sign*2.04)]
  sculpt(collar,[.90,1.46,1.38,.91],[1.27,1.48,1.43,1.15],"whitegold","crystal",2)
  # Broad silver recurve: twin crescent shapes with a thin swept tip,
  # continuous edges rather than a row of dark blocky armor scales.
  pts=[(0,sign*1.45),(.44-.03*pull,sign*2.18),(1.46-.06*pull,sign*3.25),
       (2.63-.10*pull,sign*4.51),(3.12-.15*pull,sign*5.87),
       (2.73-.19*pull,sign*7.13),(1.67-.22*pull,sign*8.43),
       (.47-.25*pull,sign*9.50),(-.72-.28*pull,sign*(10.55-.12*pull)),
       (-.41-.28*pull,sign*(11.10-.13*pull))]
  ws=[.95,1.26,1.66,1.78,1.55,1.24,.88,.55,.30,.14]
  ds=[1.13,1.24,1.34,1.35,1.20,1.03,.73,.53,.32,.17]
  sculpt(pts,ws,ds,"silver","crystal",3)
  # Dark central channel and an actual blue emissive ribbon along the spine.
  for i in range(len(pts)-1):
   for j in range(2):
    a=spline(pts,i,j/2);b=spline(pts,i,(j+1)/2)
    u=(j+.5)/2;w=ws[i]*(1-u)+ws[i+1]*u;d=ds[i]*(1-u)+ds[i+1]*u
    rod(a,b,max(.055,w*.31),d+.17,"midnight",edge="deepgold")
    rod(a,b,max(.038,w*.11),d+.20,"crystal",light=7+int(7*charge)+min(1,focus))
  # Float crescent armor away from the body as the divine bow awakens.
  # The backbone and string endpoints never change from their actual hooks.
  deploy=.18+.95*charge+.05*focus
  wing=[(.66-.045*pull,sign*2.48),
        (1.65-.07*pull+deploy*.38,sign*3.34),
        (3.09-.10*pull+deploy*.79,sign*4.48),
        (3.95-.15*pull+deploy,sign*5.93),
        (3.60-.19*pull+deploy*.82,sign*7.29),
        (2.55-.22*pull+deploy*.49,sign*8.36),
        (1.42-.25*pull+deploy*.21,sign*9.42)]
  sculpt(wing,[.12,.64,1.04,1.27,.98,.55,.10],[.20,.60,.71,.90,.65,.42,.14],"ivory","crystal",3)
  # Smaller inner moon blade and pointed antler-like fork, opening in a
  # coherent direction. Silver and gold edges frame a dark gap.
  inner=[(.28-.025*pull,sign*1.82),(-.47-.045*pull-deploy*.25,sign*2.77),
         (-.72-.075*pull-deploy*.38,sign*4.02),(-.42-.12*pull-deploy*.27,sign*5.28),
         (.39-.16*pull,sign*6.27)]
  sculpt(inner,[.08,.56,.88,.53,.075],[.14,.60,.73,.45,.12],"whitegold","crystal",3)
  fork=[pts[6],(2.12-.25*pull+.25*deploy,sign*9.03),
        (1.46-.28*pull+.28*deploy,sign*10.05),(.62-.28*pull,sign*10.78)]
  sculpt(fork,[.54,.62,.42,.065],[.46,.53,.36,.10],"silver","lapis",3,False)
  # Raised lunar stones act as the focus indicators. The claw guard is
  # smaller than the main crescent and does not crowd the silhouette.
  for i,(x,y,size) in enumerate([(1.46-.06*pull,sign*3.25,.81),(3.12-.15*pull,sign*5.87,1.04)]):
   gem(x,y,.79,size,size*1.15,6+int(7*charge)+min(2,focus),"crystal")
   crescent(x+.04,y,1.03,size*.59,size*.72,7+int(6*charge))
  # Floating bright diamonds linked to the outer arc at high charge; the
  # elements grow/deploy with the same smooth charge variable.
  if stage>=5 or focus>=3:
   power=6+int(charge*8)
   f=max(.16,charge)
   for k,(x,y) in enumerate([(3.27-.13*pull+deploy*.88,sign*4.64),(3.68-.18*pull+deploy*.91,sign*6.48)]):
    offset=.20+.36*f
    cx=x+offset;h=.25+.17*f
    rod((cx,y-h),(cx,y),.14+.14*f,.28,"crystal",8,power,edge="silver")
    rod((cx,y),(cx,y+h),.18+.14*f,.29,"moon",8,power,edge="crystal")
    rod((cx,y-h*.40),(cx,y+h*.40),.090+.05*f,.33,"moon",8,15)
  endpoint=pts[-1];prev=lerp(pts[-2],endpoint,.68);mid=(-.41-pull,0)
  rod(prev,endpoint,.27,.31,"whitegold",edge="silver")
  rod(endpoint,mid,.062+.09*charge,.095+.069*charge,"crystal",light=8+int(7*charge))
  rod(endpoint,mid,.037+.057*charge,.115+.085*charge,"string",light=11+int(4*charge))
  if stage:rod(endpoint,mid,.025+.026*charge,.135+.080*charge,"moon",light=15)
 gem(0,0,.74,.44,.65,7+int(5*charge)+min(3,focus))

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
  shaft_w=.072+.11*charge;shaft_d=.085+.11*charge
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
   for sign in (-1,1):
    a=(head_base-.63,sign*.022);b=(head_base-.37,sign*(.12+.14*charge));c=(head_tip-.17,0)
    light_rod(a,b,.085+.06*charge,.064,"core",8,15)
    light_rod(b,c,.065+.04*charge,.055,"core",8,15)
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
 textures={"atlas":"everterra_next:item/moonhunter111_atlas","particle":"everterra_next:item/moonhunter111_atlas","aura":"everterra_next:item/moonhunter104_charge"}
 if stage:
  textures.update(core="everterra_next:item/moonhunter107_core",flow="everterra_next:item/moonhunter107_flow",flare="everterra_next:item/moonhunter107_flare")
 (MD/(name+".json")).write_text(json.dumps({"ambientocclusion":False,"gui_light":"front","textures":textures,"elements":els,"display":pose},separators=(",",":")),encoding="utf-8")
 return name,len(els)
result=[build(i) for i in range(21)]+[build(0,i) for i in range(1,6)]
def model(name):return {"type":"minecraft:model","model":"everterra_next:item/"+name}
idle={"type":"minecraft:range_dispatch","property":"everterra_next:artemis_focus","fallback":model("moonhunter"),"entries":[{"threshold":i,"model":model("moonhunter_focus98_"+str(i))} for i in range(1,6)]}
(IT/"moonhunter.json").write_text(json.dumps({"model":{"type":"minecraft:range_dispatch","property":"everterra_next:artemis_draw","fallback":idle,"entries":[{"threshold":.001 if i==1 else round(i/20,4),"model":model("moonhunter_draw98_"+str(i).zfill(2))} for i in range(1,21)]}},separators=(",",":")),encoding="utf-8")
print("DIVINE CELESTIAL GREATBOW 111 MODEL PASS",result)

