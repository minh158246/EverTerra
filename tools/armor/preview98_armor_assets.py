"""Original Preview98 armor generator: 4 articulated Olympian rigs, runtime models,
3D item geometry and editable exports. No third-party model assets."""
from pathlib import Path
import math,random,json,struct,zlib,uuid,base64
ROOT=Path(__file__).resolve().parents[2]
R=ROOT/"src/main/resources/assets/everterra_next"
OUT=ROOT/"tools/armor/preview98_editable"
OUT.mkdir(parents=True,exist_ok=True)
JAVA=ROOT/"src/client/java/com/everterra/next/client/OlympianArmor96Client.java"
# base, dark, bright, finish, glow; original Greek palette
MAT=[
("27364c","0c1423","809ab0","metal",None),("a2854b","55401f","d7be83","gold",None),
("dcecff","49647d","ffffff","silver",None),("1857a0","061735","9fd7ff","facet","589ef4"),
("242e42","111827","526683","metal",None),("abc3d2","65788d","f1fbff","feather",None),
("7eb7ef","2a4a82","e6f6ff","trace","9ac8ff"),("64758d","293349","d7e7f2","engraved",None),
("252b3d","0b1020","74859f","hammered",None),("202b40","080d19","778ca9","metal",None),
("b01524","270711","f74946","fabric",None),("ab8849","533c27","dcc38b","gold",None),
("e44b38","6c2137","ffb06d","trace","ff6852"),("a78d5d","463620","f7d69c","gold",None),
("612031","290f1b","9d4356","fabric",None),("b25d35","4b2522","e59762","engraved",None),
("272f42","0c101d","889bb4","hammered",None),("a98142","4a331e","eaca8b","hammered",None),
("ffb347","a14b22","fff3b6","trace","ffc660"),("e66a24","742318","ffce83","trace","ff7431"),
("ffd28a","b3692d","fff7cd","facet","ffdb91"),("363440","161721","686576","fabric",None),
("ba9b60","4d3928","fbe3ac","engraved",None),("344257","151c2c","8499ae","metal",None),
("f5f4ef","8b9bb0","ffffff","ivory",None),("d4dee8","879aaa","ffffff","silver",None),
("d4b669","634522","fff0bc","gold",None),("9edfef","3c869b","e3ffff","trace","a6f5ff"),
("33445d","111729","b3cadf","metal",None),("ebe8d7","a2a9ac","ffffff","feather",None),
("a5c5dd","577b9f","e3fbff","feather",None),("27334b","101422","8499b1","fabric",None)]
NAMES=["owlcrest_helm","warborn_plate","divine_forged_greaves","talaria"]
def rgb(h):return tuple(bytes.fromhex(h))
def lerp(a,b,t):return tuple(max(0,min(255,round(x+(y-x)*max(0,min(t,1)))))for x,y in zip(a,b))
def chunk(t,b):return struct.pack(">I",len(b))+t+b+struct.pack(">I",zlib.crc32(t+b)&0xffffffff)
def png(w,h,p):
 raw=b"".join(b"\0"+p[y*w*4:(y+1)*w*4]for y in range(h))
 return b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b"")
def materials():
 n=2048;tile=256;p=bytearray(n*n*4);g=bytearray(n*n*4)
 for m,(base,dark,light,kind,glow) in enumerate(MAT):
  b,d,l=rgb(base),rgb(dark),rgb(light);rng=random.Random(98181+m*4009)
  em=rgb(glow) if glow else (0,0,0)
  for yy in range(tile):
   for xx in range(tile):
    x=(xx-8)/8.;y=(yy-8)/8.
    # Real 4x texel density per logical UV axis: extra microscopic brushed
    # grooves, pitting, grain and specular glints rendered at 2048, not resized.
    noise=rng.uniform(-.021,.021)+.010*math.sin(xx*1.19+yy*.19)+.008*math.cos(yy*1.83-xx*.29)
    v=.54+.18*math.cos(x*.51+y*.22)+.15*math.sin(y*.66)+noise
    if kind in ("gold","silver","metal","ivory"):
     # Distinct broad polished reflection, high-contrast narrow specular band,
     # directional micro-brushing. Native normals add a second shading cue.
     v+=.30*max(0,math.sin((x+y*.26)*.69))**18+.11*math.cos(y*1.22)*math.sin(x*.18)
     v+=.11*max(0,math.cos((y-x*.15)*.41))**7
     v-=.12*max(0,math.cos((x+y*.34)*.53))**11
     v+=.027*math.sin(xx*1.27+yy*.015)+.018*math.cos(yy*.82+xx*.034)
     v+=.018*max(0,math.cos(xx*.73+yy*1.11))**17
    elif kind=="hammered":
     v+=.15*math.sin(x*2.11)*math.cos(y*1.72)+.05*math.sin(x*3.5+y*2.1)+.19*max(0,math.sin((x-y*.23)*.85))**14
     if ((xx*73856093)^(yy*19349663)^(m*83492791))%53==0:v-=.15
     v+=.036*math.sin(xx*.76)*math.cos(yy*.83)
    elif kind=="fabric":v=.53+.10*math.sin(x*math.pi)*math.cos(y*math.pi)+.07*math.sin(y*.55)+noise
    elif kind=="engraved":
     ix=int(x)%7;iy=int(y)%7
     if (iy==1 and 1<=ix<=5) or (ix==5 and 2<=iy<=5) or (iy==5 and 2<=ix<=5) or (ix==2 and 3<=iy<=4):v-=.23
    elif kind=="feather":v=.66+.20*math.cos((y+x*.9)*1.2)+.08*math.sin(x*.55)+noise-.15*(int(y)%4==1)
    elif kind=="facet":v=.48+.32*math.cos((x+y)*.78)*math.sin(x*.63-y*.37)+.11*math.sin(y*.23)
    elif kind=="trace":v=.64+.15*math.sin(x*.5+y*.58)+.12*(1-abs(math.sin((x-y*.9)*1.7)))+noise
    # Small material-specific variations are visible even on bevel tips.
    if kind=="engraved":v+=.03*math.sin(xx*.63)*math.cos(yy*.74)
    if kind=="feather":v+=.027*math.cos(xx*.59+yy*1.13)
    v=max(.025,min(.99,v));color=lerp(d,b,v/.58) if v<.58 else lerp(b,l,(v-.58)/.42)
    i=(((m//8)*tile+yy)*n+(m%8)*tile+xx)*4;p[i:i+4]=bytes((*color,255))
    if glow:g[i:i+4]=bytes((*lerp(em,(255,255,255),max(0,(v-.58)*.65)),round(190+45*math.sin(x+y*.3)**2)))
 a=png(n,n,p);e=png(n,n,g)
 (R/"textures/entity/equipment/olympian_armor_atlas.png").write_bytes(a)
 (R/"textures/entity/equipment/olympian_armor_emissive.png").write_bytes(e)
 # Pack only occupied rows in the inventory atlas. Same 256px material tile, no resampling.
 ih=1<<(((len(MAT)+7)//8)*tile-1).bit_length()
 (R/"textures/item/olympian_armor_material.png").write_bytes(png(n,ih,p[:n*ih*4]))
 return a
PIVOTS={"head":(0,0,0),"hat":(0,0,0),"body":(0,0,0),"right_arm":(-5,2,0),"left_arm":(5,2,0),"right_leg":(-1.9,12,0),"left_leg":(1.9,12,0)}
class Piece:
 def __init__(self,k):
  self.k=k;self.groups={}
  for n,p in PIVOTS.items():self.group(n,"head" if n=="hat" else "root",p)
 def group(self,n,parent,at=(0,0,0),rot=(0,0,0)):
  assert n not in self.groups
  self.groups[n]={"name":n,"parent":parent,"origin":at,"rot":rot,"boxes":[]};return n
 def box(self,g,m,x,y,z,w,h,d):
  assert min(w,h,d)>0 and 0<=m<len(MAT)
  self.groups[g]["boxes"].append([m,*[round(v,3)for v in (x,y,z,w,h,d)]])
 def angle(self,g,n,m,x,y,z,w,h,d,axis,deg):
  pv=(x+w/2,y+h/2,z+d/2);rot=[0,0,0];rot["xyz".index(axis)]=math.radians(deg)
  self.group(n,g,pv,tuple(rot));self.box(n,m,-w/2,-h/2,-d/2,w,h,d);return n
 def line(self,g,n,m,x1,y1,x2,y2,z,w=.24,d=.28):
  h=math.hypot(x2-x1,y2-y1);cx=(x1+x2)/2;cy=(y1+y2)/2
  self.angle(g,n,m,cx-w/2,cy-h/2,z,w,h,d,"z",math.degrees(math.atan2(-(x2-x1),y2-y1)))
 def shell(self,g,m,x,y,z,w,h,d,t=.35,front=True):
  self.box(g,m,x,y,z,t,h,d);self.box(g,m,x+w-t,y,z,t,h,d);self.box(g,m,x+t,y,z+d-t,w-2*t,h,t)
  if front:self.box(g,m,x+t,y,z,w-2*t,h,t)
# Sculpting utilities: intersecting beveled facets with substantial thickness.
def link(p,g,n,m,a,z,w,d):
    p.line(g,n,m,a[0],a[1],a[2],a[3],z,w,d)
def plate(p,g,n,m,x,y,z,w,h,d,rx=0,ry=0,rz=0):
    q=p.group(n,g,(x,y,z),(math.radians(rx),math.radians(ry),math.radians(rz)))
    p.box(q,m,-w/2,-h/2,-d/2,w,h,d)
    return q
def curved(p,g,n,m,points,w,d):
    # Swept three-dimensional curve using genuinely rotated overlapping pieces.
    # Vary the cross-section over arc length; no coplanar stripes.
    for j,(a,b) in enumerate(zip(points,points[1:])):
        x,y,z=[(a[k]+b[k])*.5 for k in range(3)]
        dx,dy,dz=[b[k]-a[k] for k in range(3)]
        length=math.sqrt(dx*dx+dy*dy+dz*dz)
        taper=1-.52*j/max(1,len(points)-2)
        rz=math.degrees(math.atan2(-dx,dy));rx=math.degrees(math.asin(max(-1,min(1,dz/length))))
        plate(p,g,n+str(j),m,x,y,z,w*taper,length+.38,d*taper,rx=rx,rz=rz)
def convex_face(p,g,n,m,s,x,y,z,w,h,d,flare=15,rake=12):
    # Broad frontal plane + descending side facet; unlike a rectangular slab
    # the sloped facet forms a convex shell with a pointed exterior silhouette.
    plate(p,g,n+"_face",m,s*x,y,z,w,h,d,rx=rake,ry=s*15,rz=s*flare)
    plate(p,g,n+"_flank",4,s*(x+w*.48),y+.22,z+d*.65,w*.47,h*.85,d*1.1,rx=rake*.7,ry=s*48,rz=s*flare)
def athena():
    p=Piece(0);b=p.box
    # A continuous helmet liner covers Steve/Alex skin and outer hat/hair
    # layers on the crown, rear and side. Face alone remains intentionally open.
    # The contiguous support is hidden behind convex sculpted plates.
    b("head",4,-4.58,-8.92,3.80,9.16,9.30,1.07)
    b("head",0,-4.38,-8.75,4.68,8.76,9.17,.88)
    b("head",4,-4.66,-8.52,-4.16,1.08,8.65,8.73)
    b("head",4,3.58,-8.52,-4.16,1.08,8.65,8.73)
    b("head",4,-4.56,-8.69,-4.56,9.12,2.04,9.12)
    # Rolled nape skirt extends below rear hair/neck; single swept shell rather than slats.
    plate(p,"head","nape_center_visor",0,0,-.18,4.64,6.35,1.45,1.50,rx=-15)
    for s,side in [(-1,"right"),(1,"left")]:
        plate(p,"head","occipital_bevel_"+side,0,s*3.14,-3.56,4.30,3.53,6.30,1.97,ry=s*27,rz=s*9)
        plate(p,"head","nape_side_guard_"+side,4,s*3.60,-.16,3.80,2.63,2.09,2.36,ry=s*33,rz=s*15)
    # Curved skull-cap with bevelled temple transitions and deep nape.
    b("head",4,-4.27,-9.0,-4.32,8.54,2.64,8.64)
    b("head",0,-3.63,-9.57,-3.53,7.26,1.22,7.06)
    plate(p,"head","vault_top",0,0,-9.64,.28,5.4,.87,6.7,rx=-7)
    for s,side in [(-1,"right"),(1,"left")]:
        plate(p,"head","vault_bevel_"+side,0,s*4.17,-8.37,.15,1.65,2.42,7.60,rz=-s*34)
        plate(p,"head","temple_shell_"+side,4,s*4.10,-5.15,.48,1.50,5.68,7.55,rz=s*6)
        plate(p,"head","temple_facet_"+side,0,s*4.72,-5.81,.95,.92,4.43,5.15,rz=s*10)
        plate(p,"head","nape_curve_"+side,0,s*2.75,-4.35,3.80,3.58,6.08,1.32,ry=s*21,rz=s*7)
        plate(p,"head","nape_tip_"+side,4,s*3.50,-1.82,4.13,2.28,2.08,1.36,rx=-18,ry=s*31,rz=s*22)
        # Owl eyebrow sweeps strongly upward toward the temple. No flat mask.
        curved(p,"head","owl_brow_"+side,0,[(s*.42,-7.55,-5.10),(s*1.55,-8.15,-5.48),(s*3.02,-8.70,-5.36),(s*4.69,-8.51,-4.67)],1.03,1.22)
        curved(p,"head","owl_brow_gold_"+side,1,[(s*.50,-7.80,-5.83),(s*1.48,-8.36,-6.03),(s*3.04,-8.94,-5.86),(s*4.61,-8.64,-5.08)],.25,.34)
        plate(p,"head","owl_socket_"+side,4,s*2.54,-7.78,-4.94,2.14,1.16,1.16,ry=s*13,rz=s*17)
        plate(p,"head","owl_eye_"+side,3,s*2.72,-7.78,-5.60,.90,.50,.48,ry=s*18,rz=s*16)
        cheek=p.group("cheek_"+side,"head",(s*4.1,-5.82,-3.58),(0,0,-s*.09))
        plate(p,cheek,"cheek_root_"+side,0,0,.50,0,1.89,2.22,2.67,ry=s*14)
        plate(p,cheek,"cheek_slope_"+side,4,-s*.17,2.34,-.55,1.47,3.62,2.15,rz=-s*19)
        plate(p,cheek,"cheek_tip_"+side,0,-s*.59,3.93,-.99,1.24,2.00,1.47,rz=-s*23)
        curved(p,cheek,"cheek_edge_"+side,1,[(s*.40,-.26,-1.27),(s*.48,1.23,-1.88),(-s*.16,2.85,-1.72),(-s*.82,4.69,-1.36)],.32,.44)
        plate(p,cheek,"cheek_rivet_"+side,2,0,.09,-1.45,.67,.67,.26,rz=45)
        # Swept sculpted crown horns are thick at temple, narrow at talon tip.
        crown=p.group("temple_"+side,"head",(s*4.15,-7.90,.12),(0,s*.12,0))
        curved(p,crown,"crown_hook_"+side,0,[(0,.35,0),(s*1.12,-.63,.34),(s*2.03,-2.10,.72),(s*2.26,-3.52,1.44),(s*1.66,-4.66,2.26)],1.70,1.60)
        curved(p,crown,"crown_edge_"+side,1,[(s*.25,.05,-.78),(s*1.38,-.75,-.21),(s*2.23,-2.22,.10),(s*2.36,-3.47,.94),(s*1.69,-4.75,1.84)],.36,.48)
        curved(p,crown,"crown_inner_"+side,7,[(0,-.23,.31),(s*.73,-1.91,.66),(s*.98,-3.31,1.24),(s*.38,-4.04,1.74)],.85,.81)
        plate(p,crown,"blue_temporal_crystal_"+side,3,s*1.12,-1.38,-.54,.56,.94,.38,rz=s*27)
    # Rear owl crest: broad raised dart-shaped central plate with protective
    # angled occipital facets and engraved sweeping metallic feather motif.
    plate(p,"head","rear_crest_foundation",4,0,-4.27,5.03,4.50,6.48,.90,rx=-8)
    plate(p,"head","rear_crest_relief",0,0,-4.31,5.42,3.30,4.48,.48,rx=-9)
    plate(p,"head","rear_crest_rhombus",1,0,-4.46,5.70,.87,.87,.18,rz=45)
    plate(p,"head","rear_crest_sapphire",3,0,-4.46,5.82,.58,.58,.14,rz=45)
    # Prominent curved hooked beak and ridge, leaving actual player face open.
    plate(p,"head","beak_root",0,0,-7.36,-5.61,1.27,1.88,1.83,rx=-24)
    plate(p,"head","beak_hook",1,0,-6.36,-6.01,.86,1.69,1.02,rx=22)
    plate(p,"head","beak_tip",2,0,-5.67,-5.84,.48,.89,.67,rx=36)
    plate(p,"head","wisdom_socket",1,0,-9.05,-4.61,1.56,1.56,.89,rz=45)
    plate(p,"head","wisdom_sapphire",3,0,-9.10,-5.09,1.04,1.04,.65,rz=45)
    crest=p.group("crest_base","head",(0,-8.82,.18))
    curved(p,crest,"crown_keel",0,[(0,-.25,-3.73),(0,-1.40,-2.15),(0,-2.10,.06),(0,-1.88,2.31),(0,-.68,4.09)],1.32,1.26)
    curved(p,crest,"crown_ridge",1,[(0,-.53,-4.18),(0,-1.80,-2.61),(0,-2.72,.06),(0,-2.36,2.21),(0,-.71,4.34)],.39,.48)
    tail=p.group("crest_tip",crest,(0,-.56,3.79))
    curved(p,tail,"crest_sweep",4,[(0,0,0),(0,.01,1.24),(0,.55,2.37),(0,1.36,3.05)],.91,1.05)
    return p

def ares():
    p=Piece(1);b=p.box
    p.shell("body",9,-4.55,-.19,-2.78,9.10,12.10,5.56,.85)
    plate(p,"body","rear_gorget",8,0,.46,2.58,7.66,1.55,1.62,rx=-17)
    plate(p,"body","front_gorget",9,0,.33,-2.64,6.11,1.46,1.33,rx=17)
    # Tall curved breastplate: convex overlapping face/chest and lower V.
    for s,side in [(-1,"right"),(1,"left")]:
        convex_face(p,"body","pectoral_"+side,8,s,2.04,2.10,-3.66,3.94,4.08,2.22,17,-10)
        plate(p,"body","collar_"+side,9,s*2.64,.31,-2.86,3.94,1.57,2.34,rx=-18,ry=s*19,rz=-s*13)
        plate(p,"body","lower_pectoral_"+side,9,s*1.94,5.18,-3.62,3.73,3.68,1.68,rx=10,ry=s*13,rz=-s*18)
        plate(p,"body","waist_cup_"+side,8,s*1.78,8.35,-3.13,3.59,2.96,1.60,rx=13,ry=s*11,rz=-s*17)
        curved(p,"body","breastplate_edge_"+side,11,[(s*.60,.57,-4.00),(s*3.30,.40,-4.14),(s*4.44,1.53,-3.34),(s*4.06,4.57,-4.44),(s*2.28,6.0,-4.74),(s*.65,8.85,-3.9)],.31,.44)
        curved(p,"body","chest_ruby_"+side,12,[(s*1.45,3.28,-4.68),(s*2.85,2.87,-4.95),(s*3.73,2.14,-4.24)],.20,.22)
        plate(p,"body","back_cup_"+side,8,s*2.03,2.66,3.49,3.85,5.23,2.04,ry=-s*22,rz=-s*10)
        plate(p,"body","back_lower_"+side,9,s*1.96,7.00,3.13,3.63,4.10,1.94,rx=12,ry=-s*16,rz=s*14)
        arm=side+"_arm"
        # Sculpted upper arm sleeve reduces skin gap.
        # Player arms pivot asymmetrically: right local x=-3..1, left=-1..3.
        # A single flexible opaque underlayer encloses even the standard jacket
        # sleeve; its overlaps stay intact while PAL/vanilla swings arms.
        p.shell(arm,9,s*1.0-2.48,-2.44,-2.57,4.96,12.96,5.14,.65)
        plate(p,arm,"upper_arm_outer_coverage_"+side,8,s*2.35,1.06,-.03,2.55,5.62,5.07,rz=s*7)
        plate(p,arm,"elbow_coupe_"+side,9,s*.93,4.85,-.08,4.80,2.45,5.35,rx=7)
        plate(p,arm,"elbow_outer_cup_"+side,8,s*3.02,4.78,.14,1.36,2.60,4.43,rz=s*12)
        plate(p,arm,"bracer_outer_shell_"+side,8,s*1.60,8.13,-.19,4.50,4.73,5.24,rx=5)
        plate(p,arm,"gauntlet_wrist_"+side,9,s*.98,10.08,-.07,4.84,1.01,5.03,rx=4)
        plate(p,arm,"gauntlet_knuckle_"+side,23,s*1.06,9.89,-2.49,3.61,1.10,.70,rx=7)
        curved(p,arm,"gauntlet_edge_"+side,11,[(s*.1,9.85,-2.77),(s*1.38,10.34,-2.79),(s*2.80,10.01,-2.48)],.22,.34)
        plate(p,arm,"upper_arm_shell_"+side,8,s*.28,2.0,-2.01,4.39,4.55,1.87,rx=6,ry=s*12,rz=s*8)
        plate(p,arm,"upper_arm_back_"+side,8,0,2.20,2.15,3.89,4.33,1.50,rx=-8)
        sh=p.group("pauldron_"+side,arm,(s*.13,-2.22,0),(0,0,s*.06))
        plate(p,sh,"shoulder_armpit_overlap_"+side,9,-s*.15,.57,-.02,4.66,3.24,5.09,rz=s*4)
        plate(p,sh,"shoulder_neck_gorget_"+side,8,-s*1.76,-.98,.0,2.01,2.64,4.73,rz=-s*18)
        # Single broad curved shell with flared lip. Top, swept outer wing,
        # sloping front back bevels, pointed underside.
        plate(p,sh,"shoulder_dome_"+side,8,s*.69,-.76,0,5.53,2.88,5.38,rz=s*19)
        plate(p,sh,"shoulder_cap_"+side,9,s*.62,-1.55,.02,4.17,1.71,4.36,rz=s*24)
        plate(p,sh,"shoulder_flare_"+side,8,s*3.03,-.76,.03,2.03,3.93,5.09,rz=s*38)
        plate(p,sh,"shoulder_tip_"+side,9,s*4.09,-1.41,.10,1.58,2.36,3.62,rz=s*58)
        plate(p,sh,"shoulder_front_"+side,8,s*.89,.01,-2.81,5.10,2.50,1.67,rx=-22,ry=s*13,rz=s*18)
        plate(p,sh,"shoulder_back_"+side,8,s*.89,.01,2.81,5.10,2.50,1.67,rx=22,ry=-s*13,rz=s*18)
        curved(p,sh,"shoulder_gold_"+side,11,[(s*-1.8,-.81,-2.61),(s*.15,-1.81,-3.08),(s*2.88,-1.09,-3.10),(s*4.71,-2.14,-1.84)],.33,.50)
        curved(p,sh,"shoulder_back_rim_"+side,11,[(s*-1.8,-.81,2.61),(s*.15,-1.81,3.08),(s*2.88,-1.09,3.10),(s*4.71,-2.14,1.84)],.31,.48)
        plate(p,sh,"shoulder_rivet_"+side,2,s*1.56,-1.63,-3.07,.36,.36,.24,rz=45)
        plate(p,sh,"shoulder_rivet_tip_"+side,11,s*1.56,-1.63,-3.23,.17,.17,.13,rz=45)
        plate(p,sh,"shoulder_ember_"+side,12,s*2.17,-.99,-3.32,.76,.51,.30,rz=s*24)
        # Bulky curved vambrace with forearm taper, one raised ridge.
        plate(p,arm,"bracer_main_"+side,8,0,7.99,-2.18,4.53,3.94,2.04,rx=9)
        plate(p,arm,"bracer_tip_"+side,9,0,9.61,-2.00,3.78,1.45,1.48,rx=15)
        plate(p,arm,"bracer_out_"+side,8,s*2.11,8.03,0,1.57,3.91,4.23,rz=s*8)
        curved(p,arm,"bracer_keel_"+side,11,[(0,6.00,-2.94),(s*.30,7.05,-3.30),(s*.19,8.62,-3.43),(0,10.1,-2.71)],.27,.38)
        cloth=p.group("cloth_"+side,arm,(0,.94,2.43))
        plate(p,cloth,"shoulder_lining_"+side,14,0,1.00,.11,3.54,2.67,.59,rx=17)
        t=p.group("tasset_"+side,"body",(s*2.36,10.16,-2.45),(0,0,s*.08))
        plate(p,t,"hip_guard_"+side,8,0,.45,-.23,2.96,2.11,1.75,rx=16,rz=s*7)
        plate(p,t,"hip_tip_"+side,9,s*.20,1.93,-.25,2.28,1.62,1.26,rx=19,rz=s*15)
        plate(p,t,"hip_gold_"+side,11,s*.56,1.20,-1.11,.29,2.27,.37,rz=-s*16)
    plate(p,"body","collar_center",9,0,.20,-3.20,1.40,1.60,1.62,rz=45)
    plate(p,"body","belt",9,0,10.51,-.02,9.17,1.68,6.09)
    plate(p,"body","belt_clasp",11,0,10.53,-3.43,1.85,1.40,.57,rz=45)
    # Back cuirass: sculpted shield-shaped relief with strong shoulder blade
    # shading, a central keystone, recessed ruby, and tapered hip ridge.
    plate(p,"body","back_spine",4,0,4.89,4.04,1.29,8.44,.88,rx=4)
    plate(p,"body","spine_keel_upper",8,0,2.97,4.31,2.15,3.86,.94,rx=-7)
    plate(p,"body","spine_keel_lower",8,0,7.01,4.08,1.73,4.49,.97,rx=10)
    plate(p,"body","back_war_sigil_socket",11,0,3.40,4.93,1.02,1.02,.22,rz=45)
    plate(p,"body","back_war_sigil",12,0,3.40,5.07,.60,.60,.16,rz=45)
    plate(p,"body","back_hip_keystone",8,0,9.40,3.92,1.26,1.32,.40)
    for s,side in [(-1,"right"),(1,"left")]:
        plate(p,"body","scapula_raised_shell_"+side,8,s*2.57,2.45,4.16,2.75,3.67,1.54,ry=-s*24,rz=-s*18)
        plate(p,"body","scapula_raised_edge_"+side,8,s*2.77,3.15,4.36,1.74,2.91,.66,ry=-s*15,rz=-s*10)
        plate(p,"body","rear_waist_cup_"+side,8,s*2.33,8.35,3.85,3.14,2.73,1.46,ry=-s*22,rz=s*13)
    # Sculpted war boar relief, not flat medallion.
    boar=p.group("war_emblem","body",(0,2.33,-4.78))
    plate(p,boar,"boar_forehead",8,0,.35,-.47,2.14,2.40,1.77,rx=-25)
    plate(p,boar,"boar_muzzle",9,0,1.10,-1.62,1.40,1.17,1.52,rx=17)
    plate(p,boar,"boar_nose",11,0,1.24,-2.39,1.24,.69,.41,rx=13)
    for s,side in [(-1,"right"),(1,"left")]:
        plate(p,boar,"boar_jaw_"+side,8,s*.88,.58,-.67,1.12,1.5,1.64,ry=s*26,rz=s*14)
        plate(p,boar,"boar_ear_"+side,8,s*.89,-.72,-.24,.79,1.38,.92,rz=-s*32)
        plate(p,boar,"boar_eye_"+side,12,s*.69,.25,-1.50,.48,.29,.35,rz=s*14)
        curved(p,boar,"boar_tusk_"+side,11,[(s*.47,1.33,-1.71),(s*.88,1.92,-1.91),(s*1.36,1.75,-2.47),(s*1.43,1.03,-2.64)],.43,.49)
    return p

def forge():
    p=Piece(2);b=p.box
    p.shell("body",16,-4.24,9.45,-2.65,8.48,2.45,5.30,.59)
    plate(p,"body","forge_belt",17,0,10.75,-2.91,2.86,1.37,.76)
    plate(p,"body","forge_belt_amber",20,0,10.67,-3.46,.75,.75,.50,rz=45)
    for s,side in [(-1,"right"),(1,"left")]:
        leg=side+"_leg"
        p.shell(leg,16,-2.44,-.34,-2.51,4.88,9.44,5.02,.70)
        plate(p,leg,"inner_thigh_overlap_"+side,4,-s*1.68,1.75,.0,1.89,4.07,4.84,rz=s*3)
        plate(p,leg,"shin_joint_overlap_"+side,16,0,8.27,.02,4.8,1.37,5.01,rx=5)
        plate(p,leg,"shin_cuff_bevel_"+side,23,0,8.57,-2.28,3.77,.65,.77,rx=10)
        # Broad flared thigh cup, bevelled sides and tapered lower crest.
        plate(p,leg,"thigh_cup_"+side,16,s*.05,1.77,-2.69,4.26,4.25,1.79,rx=-9,rz=s*9)
        plate(p,leg,"thigh_bulge_"+side,23,s*.04,1.66,-3.49,3.50,3.03,1.44,rx=-7,rz=s*9)
        plate(p,leg,"thigh_outer_"+side,16,s*2.12,1.40,-.94,1.52,3.91,3.92,ry=s*18,rz=s*13)
        plate(p,leg,"thigh_hip_flare_"+side,16,s*2.38,.24,-.43,1.49,1.93,3.61,rz=s*28)
        plate(p,leg,"thigh_inward_"+side,4,-s*1.50,2.10,-2.41,1.14,3.82,1.87,ry=-s*18,rz=s*11)
        plate(p,leg,"thigh_back_"+side,16,0,2.20,2.20,4.11,4.23,1.44,rx=12)
        curved(p,leg,"thigh_gold_rim_"+side,17,[(-s*1.55,-.03,-3.04),(s*.19,-.22,-3.62),(s*2.51,.21,-3.01),(s*2.73,1.79,-2.32),(s*1.40,3.96,-3.42)],.28,.39)
        curved(p,leg,"thigh_forge_seam_"+side,18,[(-s*.29,.35,-4.15),(s*.68,1.43,-4.31),(s*.10,2.59,-4.43),(-s*.60,3.57,-3.94)],.25,.27)
        plate(p,leg,"forge_engraving_rivet_"+side,17,s*1.49,.80,-4.06,.45,.45,.30,rz=45)
        plate(p,leg,"forge_engraving_rivet_glint_"+side,2,s*1.49,.80,-4.25,.17,.17,.09,rz=45)
        plate(p,leg,"thigh_amber_"+side,20,s*.68,1.48,-4.38,.63,.78,.25,rz=36)
        # Kneecap is a distinct thick diamond socket connected into shell.
        knee=p.group("knee_"+side,leg,(0,4.36,-2.64))
        plate(p,knee,"knee_foundation_"+side,16,0,.27,-.45,4.43,2.55,1.67,rx=-8)
        plate(p,knee,"knee_point_"+side,23,0,.37,-1.30,3.03,2.47,1.36,rz=45)
        plate(p,knee,"knee_crest_"+side,17,0,.39,-1.98,1.88,1.88,.91,rz=45)
        plate(p,knee,"knee_ember_"+side,20,0,.39,-2.48,.88,.88,.50,rz=45)
        # Pointed forged shin with convex ridge; terminates above Talaria.
        plate(p,leg,"shin_shell_"+side,16,0,6.91,-2.55,4.33,2.90,2.11,rx=10)
        plate(p,leg,"shin_outer_"+side,23,s*1.24,6.84,-3.12,2.39,2.91,1.29,ry=s*27,rz=-s*11)
        plate(p,leg,"shin_inner_"+side,16,-s*1.13,6.84,-3.10,2.34,2.91,1.29,ry=-s*25,rz=s*11)
        plate(p,leg,"shin_beak_"+side,17,0,7.95,-3.44,1.14,1.53,.91,rx=24,rz=45)
        curved(p,leg,"shin_channel_"+side,19,[(0,5.77,-3.86),(s*.19,6.64,-4.03),(0,7.54,-3.81)],.24,.34)
        plate(p,leg,"calf_shell_"+side,16,0,6.49,2.35,3.99,3.92,1.65,rx=10)
        plate(p,leg,"calf_ridge_"+side,23,0,6.85,3.25,1.35,3.1,.79,rx=15)
        plate(p,leg,"rear_forge_plate_"+side,23,0,2.16,2.79,3.31,3.2,.86,rx=-9)
        plate(p,leg,"rear_forge_core_"+side,20,0,2.22,3.31,.82,.82,.37,rz=45)
        vent=p.group("heat_vent_"+side,leg,(s*2.19,2.44,.31))
        plate(p,vent,"vent_canister_"+side,16,s*.18,0,0,1.18,2.99,2.63,rz=s*12)
        plate(p,vent,"vent_lid_"+side,23,s*.67,-.11,.19,.75,2.58,2.13,rz=s*11)
        plate(p,vent,"vent_core_"+side,18,s*.94,.16,.19,.38,1.21,1.30,rz=s*11)
        curved(p,vent,"vent_pipe_"+side,17,[(s*.12,-1.46,-.78),(s*.63,-1.12,-.96),(s*1.02,.51,-.79),(s*.45,1.50,-.52)],.27,.44)
    return p

def hermes():
    p=Piece(3);b=p.box
    for s,side in [(-1,"right"),(1,"left")]:
        leg=side+"_leg"
        # Sleek dark curved boot with elevated toe, heel pillar and white edge.
        p.shell(leg,28,-2.46,7.99,-2.53,4.92,4.40,5.06,.73)
        plate(p,leg,"ankle_inner_overlap_"+side,28,-s*1.51,8.45,.09,1.84,1.57,4.72,rz=s*4)
        plate(p,leg,"ankle_back_overlap_"+side,28,0,8.39,2.41,4.20,1.63,1.13,rx=-8)
        plate(p,leg,"ankle_rear_bevel_"+side,25,0,8.78,2.95,3.30,.50,.38,rx=-10)
        plate(p,leg,"ankle_inner_cuff_"+side,26,-s*1.93,8.42,-.17,.30,.40,3.72,rz=s*3)
        plate(p,leg,"sole_"+side,31,0,11.55,-.47,4.73,.87,6.66,rx=2)
        plate(p,leg,"toe_"+side,28,0,10.74,-2.73,4.39,1.90,2.83,rx=-17)
        plate(p,leg,"toe_bevel_"+side,25,0,10.60,-3.66,3.49,1.01,1.12,rx=-16)
        plate(p,leg,"heel_"+side,28,0,10.38,2.09,4.32,2.73,1.74,rx=9)
        plate(p,leg,"ankle_cuff_"+side,28,0,8.80,-2.10,4.26,1.99,1.40,rx=14)
        plate(p,leg,"ankle_cheek_"+side,28,s*2.04,9.10,.04,1.43,2.53,3.79,ry=s*12,rz=s*12)
        curved(p,leg,"sole_rim_"+side,26,[(-1.90,11.40,-3.45),(0,11.55,-3.99),(1.90,11.40,-3.45)],.27,.40)
        curved(p,leg,"travel_ankle_edge_"+side,26,[(-s*1.61,8.34,-2.58),(0,8.19,-2.96),(s*1.77,8.50,-2.58),(s*2.68,9.48,-1.58)],.29,.39)
        plate(p,leg,"travel_buckle_"+side,26,0,9.61,-3.01,1.06,1.06,.51,rz=45)
        plate(p,leg,"travel_gem_"+side,27,0,9.61,-3.36,.65,.65,.36,rz=45)
        mount=p.group("ankle_wing_"+side,leg,(s*2.2,9.15,.28),(0,s*.12,0))
        plate(p,mount,"wing_mount_"+side,28,s*.12,0,0,1.44,2.27,2.15,rx=-14,rz=s*14)
        plate(p,mount,"wing_mount_gold_"+side,26,s*.54,-.12,-.13,.77,1.04,1.35,rz=s*17)
        plate(p,mount,"wing_mount_gem_"+side,27,s*.80,-.14,-.14,.38,.64,.74,rz=s*17)
        # Six tapered wing feathers; each sweeps aft and upwards with a curved
        # sectional arc and overlapping 3D vanes, not six rigid parallel blades.
        for j in range(6):
            at=(s*(.29+j*.16),-.20-j*.29,.49+j*.19)
            feather=p.group("feather_"+side+"_"+str(j),mount,at,(0,math.radians(s*(18+j*5)),0))
            ln=2.17+j*.48
            pts=[(0,0,0),(s*.18,-.24,ln*.31),(s*.29,-.50-j*.08,ln*.67),(s*.08,-.94-j*.11,ln)]
            curved(p,feather,"wing_feather_body_"+side+str(j),29,pts,.86,.77)
            curved(p,feather,"wing_feather_back_"+side+str(j),28,[(x-s*.22,y+.13,z) for x,y,z in pts],.58,.55)
            curved(p,feather,"wing_feather_highlight_"+side+str(j),24,[(x+s*.26,y-.20,z) for x,y,z in pts],.32,.36)
            if j%2==0:curved(p,feather,"wing_feather_gild_"+side+str(j),26,[(x+s*.25,y-.30,z) for x,y,z in pts[:3]],.14,.16)
    return p
def f(v):return f"{v:.5f}f" if abs(v)>1e-8 else "0f"
def write_java(pieces):
 lines=['''package com.everterra.next.client;
import com.everterra.next.mining.OlympianArmor96;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import java.util.HashMap;
import java.util.Map;

/** Generated original Olympian wearer geometry. Fabric copies the actual
 * vanilla/PAL player transforms, then applies our separate armor joints. */
public final class OlympianArmor96Client {
 private static final Identifier ATLAS=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/equipment/olympian_armor_atlas.png");
 private static final Identifier GLOW=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/equipment/olympian_armor_emissive.png");
 private static final int[] CAP={5,10,5,100};
 private static final long[] FRAMES=new long[4];
 private OlympianArmor96Client(){}
 public static long frames(int piece){return FRAMES[Math.clamp(piece,0,3)];}
 public static void register(){
  ArmorRenderer.register(new Renderer(0),OlympianArmor96.OWLCREST_HELM);
  ArmorRenderer.register(new Renderer(1),OlympianArmor96.WARBORN_PLATE);
  ArmorRenderer.register(new Renderer(2),OlympianArmor96.DIVINE_FORGED_GREAVES);
  ArmorRenderer.register(new Renderer(3),OlympianArmor96.TALARIA);
 }
 private static int id(HumanoidRenderState s){return s instanceof AvatarRenderState a?a.id:-1;}
 private static float resource(HumanoidRenderState s,int k){
  return id(s)<0?0:(float)Math.clamp((double)OlympianArmor98Status.resource(id(s),k)/CAP[k],0,1);
 }
 private static boolean ascended(HumanoidRenderState s){return id(s)>=0&&OlympianArmor98Status.ascended(id(s));}
 private static final class Renderer implements ArmorRenderer{
  private final int kind;
  private final WearModel model,glowModel;
  Renderer(int k){kind=k;model=new WearModel(k);glowModel=new WearModel(k);}
  @Override public void render(PoseStack pose,SubmitNodeCollector collector,ItemStack stack,HumanoidRenderState state,EquipmentSlot slot,int light,HumanoidModel<HumanoidRenderState> context){
   FRAMES[kind]++;
   var render=stack.hasFoil()?RenderTypes.armorCutoutNoCullGlint(ATLAS):RenderTypes.armorCutoutNoCull(ATLAS);
   ArmorRenderer.submitTransformCopyingModel(context,state,model,state,true,collector.order(0),pose,render,light,OverlayTexture.NO_OVERLAY,-1,null,state.outlineColor);
   float q=resource(state,kind);boolean asc=ascended(state);
   if((q>0||asc)&&state.distanceToCameraSq<52*52){
    // Only the tiny gem/engraving/heat-channel/feather mask emits light.
    int alpha=(int)Math.clamp(50+q*150+(asc?45:0),0,240);
    ArmorRenderer.submitTransformCopyingModel(context,state,glowModel,state,true,collector.order(1),pose,RenderTypes.entityTranslucentEmissive(GLOW),LightCoordsUtil.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,(alpha<<24)|0xffffff,null,state.outlineColor);
   }
  }
 }
 private static final class WearModel extends HumanoidModel<HumanoidRenderState>{
  private final int kind;private final Map<String,ModelPart> joints=new HashMap<>();
  WearModel(int k){super(geometry(k).bakeRoot());kind=k;
   if(k==0){remember(head,"crest_base");remember(head,"cheek_right");remember(head,"cheek_left");remember(head,"temple_right");remember(head,"temple_left");remember(joints.get("crest_base"),"crest_tip");}
   if(k==1){remember(rightArm,"pauldron_right");remember(leftArm,"pauldron_left");remember(rightArm,"cloth_right");remember(leftArm,"cloth_left");remember(body,"war_emblem");remember(body,"tasset_right");remember(body,"tasset_left");}
   if(k==2){remember(rightLeg,"heat_vent_right");remember(leftLeg,"heat_vent_left");remember(rightLeg,"knee_right");remember(leftLeg,"knee_left");}
   if(k==3){remember(rightLeg,"ankle_wing_right");remember(leftLeg,"ankle_wing_left");for(String side:new String[]{"right","left"})for(int j=0;j<6;j++)remember(joints.get("ankle_wing_"+side),"feather_"+side+"_"+j);}
  }
  private void remember(ModelPart parent,String name){joints.put(name,parent.getChild(name));}
  private void rotate(String key,float x,float y,float z){var p=joints.get(key);var rest=p.getInitialPose();p.xRot=rest.xRot()+x;p.yRot=rest.yRot()+y;p.zRot=rest.zRot()+z;}
  // TransformCopyingModel already resetPose/copied the player transforms.
  // Deliberately omit super.setupAnim: vanilla would undo the real combat pose.
  @Override public void setupAnim(HumanoidRenderState state){
   float age=state.ageInTicks,walk=state.walkAnimationPos,speed=Math.clamp(state.walkAnimationSpeed,0,1);
   float q=resource(state,kind),amp=ascended(state)?1:q;
   float sin=(float)Math.sin(age*.13),limb=(float)Math.sin(walk*.66);
   if(kind==0){
    rotate("crest_base",.018f*sin+.045f*limb*speed,0,0);rotate("crest_tip",.035f*sin+.070f*limb*speed,0,0);
    rotate("cheek_right",0,.075f*amp,.06f*amp);rotate("cheek_left",0,-.075f*amp,-.06f*amp);
    rotate("temple_right",0,-.12f*amp,0);rotate("temple_left",0,.12f*amp,0);
   }
   if(kind==1){
    float open=.16f*amp;rotate("pauldron_right",0,0,-open);rotate("pauldron_left",0,0,open);
    float cloth=.06f*sin+.14f*limb*speed;rotate("cloth_right",cloth,0,-.04f*limb*speed);rotate("cloth_left",-cloth,0,.04f*limb*speed);
    rotate("tasset_right",-.07f*limb*speed,0,-.04f*amp);rotate("tasset_left",.07f*limb*speed,0,.04f*amp);rotate("war_emblem",0,0,.012f*sin*amp);
   }
   if(kind==2){
    rotate("heat_vent_right",0,0,-.29f*amp);rotate("heat_vent_left",0,0,.29f*amp);rotate("knee_right",.07f*limb*speed,0,0);rotate("knee_left",-.07f*limb*speed,0,0);
   }
   if(kind==3){
    float drive=Math.clamp(.62f*speed+.7f*amp,0,1);
    if(state.isFallFlying||state.isVisuallySwimming)drive*=.20f;
    if(state.isCrouching)drive*=.45f;
    if(state.isPassenger)drive*=.32f;
    float flutter=state.distanceToCameraSq<56*56?(.023f+.055f*drive)*sin:0;
    for(int side:new int[]{-1,1}){
     String name=side<0?"right":"left";
     rotate("ankle_wing_"+name,-.12f*drive+.042f*speed*limb,side*(.64f*drive+flutter),side*(.18f*drive+flutter));
     for(int j=0;j<6;j++){
      float feather=(float)Math.sin(age*.24+j*.43);
      rotate("feather_"+name+"_"+j,-.07f*drive+flutter*feather,side*(drive*(.018f+.028f*j)+flutter*.55f*feather),side*.023f*drive*j);
     }
    }
   }
  }
 }
 private static CubeListBuilder box(CubeListBuilder b,int m,float x,float y,float z,float w,float h,float d){
  return b.texOffs((m%8)*64+3,(m/8)*64+3).addBox(x,y,z,w,h,d);
 }
 private static PartDefinition part(PartDefinition parent,String name,CubeListBuilder b,float x,float y,float z,float rx,float ry,float rz){
  return parent.addOrReplaceChild(name,b,PartPose.offsetAndRotation(x,y,z,rx,ry,rz));
 }
 public static LayerDefinition geometry(int kind){return switch(kind){case 0->make0();case 1->make1();case 2->make2();case 3->make3();default->throw new IllegalArgumentException("armor kind");};}
''']
 for p in pieces:
  lines.append(f" private static LayerDefinition make{p.k}(){{\n  var mesh=new MeshDefinition();var r=mesh.getRoot();")
  vars={"root":"r"}
  for i,(name,g) in enumerate(p.groups.items()):
   b=f"b{i}";v=f"p{i}";par=vars[g["parent"]]
   lines.append(f"  var {b}=CubeListBuilder.create(); // {name}")
   for m,*coords in g["boxes"]:lines.append(f"  box({b},{m},"+",".join(f(vv)for vv in coords)+");")
   lines.append(f'  var {v}=part({par},"{name}",{b},'+",".join(f(vv)for vv in (*g["origin"],*g["rot"]))+");")
   vars[name]=v
  lines.append("  return LayerDefinition.create(mesh,512,512);\n }")
 lines.append("}")
 JAVA.write_text("\n".join(lines)+"\n",encoding="utf-8")

# Flatten rest pose for inventory and preserve exact local rigs for runtime.
def mul(a,b):return tuple(tuple(sum(a[i][k]*b[k][j]for k in range(3))for j in range(3))for i in range(3))
def mv(a,v):return tuple(sum(a[i][j]*v[j]for j in range(3))for i in range(3))
def va(a,b):return tuple(x+y for x,y in zip(a,b))
def rot(a):
 x,y,z=a;cx,sx=math.cos(x),math.sin(x);cy,sy=math.cos(y),math.sin(y);cz,sz=math.cos(z),math.sin(z)
 return mul(((cz,-sz,0),(sz,cz,0),(0,0,1)),mul(((cy,0,sy),(0,1,0),(-sy,0,cy)),((1,0,0),(0,cx,-sx),(0,sx,cx))))
I=((1,0,0),(0,1,0),(0,0,1));S=((1,0,0),(0,-1,0),(0,0,1))
def group_world(p):
 result={"root":(I,(0,0,0))}
 for n,g in p.groups.items():
  pr,pt=result[g["parent"]];result[n]=(mul(pr,rot(g["rot"])),va(pt,mv(pr,g["origin"])))
 return result
def euler(M):return (math.atan2(M[2][1],M[2][2]),math.asin(max(-1,min(1,-M[2][0]))),math.atan2(M[1][0],M[0][0]))
def item_assets(p,atlas):
 W=group_world(p);cuboids=[];corners=[]
 for g,n in p.groups.items():
  a,t=W[g];A=mul(S,mul(a,S));rotation=euler(A)
  for k,box in enumerate(n["boxes"]):
   m,x,y,z,w,h,d=box;mid=(x+w/2,y+h/2,z+d/2);c=mv(S,va(mv(a,mid),t));dims=(w,h,d)
   for i in range(8):
    corner=tuple((dims[j]/2)*(1 if i>>j&1 else -1)for j in range(3));corners.append(va(c,mv(A,corner)))
   cuboids.append(dict(group=g,index=k,material=m,pre=c,raw=dims,angle=rotation))
 lo=[min(v[i]for v in corners)for i in range(3)];hi=[max(v[i]for v in corners)for i in range(3)]
 mid=tuple((lo[i]+hi[i])/2 for i in range(3));scale=13.4/max(hi[i]-lo[i]for i in range(3))
 elements=[];bb=[];uid=lambda q:str(uuid.uuid5(uuid.NAMESPACE_URL,"everterra:preview98:"+NAMES[p.k]+":"+q))
 faces=("north","south","east","west","up","down")
 def coords(c):return tuple(8+(c[i]-mid[i])*scale for i in range(3))
 for q in cuboids:
  c=coords(q["pre"]);w,h,d=[a*scale for a in q["raw"]];m=q["material"]
  f0=[round(c[i]-[w,h,d][i]/2,4)for i in range(3)];f1=[round(c[i]+[w,h,d][i]/2,4)for i in range(3)]
  uv=[(m%8)*2+.06,(m//8)*2+.06,(m%8)*2+1.94,(m//8)*2+1.94]
  ih=1<<(((len(MAT)+7)//8)*256-1).bit_length();item_uv=[uv[0],uv[1]*2048/ih,uv[2],uv[3]*2048/ih]
  el={"from":f0,"to":f1,"faces":{n:{"uv":item_uv,"texture":"#material"}for n in faces}}
  ang=[math.degrees(v)for v in q["angle"]];axis=max(range(3),key=lambda i:abs(ang[i]))
  if abs(ang[axis])>.02:el["rotation"]={"origin":[round(v,4)for v in c],"axis":"xyz"[axis],"angle":round(ang[axis],3),"rescale":False}
  if MAT[m][4]:el["light_emission"]=7
  elements.append(el)
  bb.append({"name":q["group"]+"_"+str(q["index"]),"box_uv":False,"rescale":False,"locked":False,"from":f0,"to":f1,"origin":list(c),"rotation":ang,"uuid":uid(q["group"]+str(q["index"])),"color":m%8,"faces":{n:{"uv":[v*128 for v in uv],"texture":0}for n in faces},"type":"cube"})
 name=NAMES[p.k]
 disp={"gui":{"rotation":[16,32,0],"translation":[0,0,0],"scale":[.90,.90,.90]},
       "ground":{"rotation":[0,0,0],"translation":[0,3,0],"scale":[.38,.38,.38]},
       "fixed":{"rotation":[0,180,0],"scale":[.9,.9,.9]},
       "firstperson_righthand":{"rotation":[15,-22,0],"translation":[1,3,1],"scale":[.54,.54,.54]},
       "firstperson_lefthand":{"rotation":[15,22,0],"translation":[1,3,1],"scale":[.54,.54,.54]},
       "thirdperson_righthand":{"rotation":[0,-45,0],"translation":[0,3,1],"scale":[.46,.46,.46]},
       "thirdperson_lefthand":{"rotation":[0,45,0],"translation":[0,3,1],"scale":[.46,.46,.46]}}
 (R/f"models/item/{name}_3d.json").write_text(json.dumps({"ambientocclusion":False,"textures":{"material":"everterra_next:item/olympian_armor_material","particle":"everterra_next:item/olympian_armor_material"},"gui_light":"side","elements":elements,"display":disp},separators=(",",":")),encoding="utf-8")
 (R/f"items/{name}.json").write_text(json.dumps({"model":{"type":"minecraft:model","model":"everterra_next:item/"+name+"_3d"}},indent=2)+"\n",encoding="utf-8")
 out={}
 for nm,grp in p.groups.items():
  rr,tt=W[nm];out[nm]={"name":nm,"origin":list(coords(mv(S,tt))),"uuid":uid("bone/"+nm),"isOpen":False,"children":[e["uuid"]for e in bb if e["name"].rsplit("_",1)[0]==nm]}
 for nm,grp in reversed(list(p.groups.items())):
  if grp["parent"]!="root":out[grp["parent"]]["children"].append(out[nm])
 # Embed a 256px atlas copy for easy Blockbench portability, while the native asset
 # keeps the full 2048px. Use full atlas source for exact UV and material.
 model={"meta":{"format_version":"4.10","model_format":"free","box_uv":False},"name":name,"resolution":{"width":2048,"height":2048},"elements":bb,"outliner":[v for n,v in out.items()if p.groups[n]["parent"]=="root"],"textures":[{"name":"olympian_armor_material.png","id":"0","uuid":uid("texture"),"width":2048,"height":2048,"source":"data:image/png;base64,"+base64.b64encode(atlas).decode()}]}
 (OUT/(name+".bbmodel")).write_text(json.dumps(model,separators=(",",":")),encoding="utf-8")
 (OUT/(name+".rig.json")).write_text(json.dumps({"name":name,"units":"minecraft_player_pixels","groups":list(p.groups.values())},indent=2)+"\n",encoding="utf-8")
 print(name,len(elements),"cubes",len(p.groups),"bones; raw bounds",tuple(round(hi[i]-lo[i],2)for i in range(3)))
def fallback(k):
 w,h=256,128;buf=bytearray(w*h*4)
 def rect(x,y,x2,y2,m):
  col=rgb(MAT[m][0]);rng=random.Random(k*971+x*59+y*367+m)
  for Y in range(y*4,y2*4):
   for X in range(x*4,x2*4):
    v=.87+.14*rng.random()+.04*math.cos(Y*.91);i=(Y*w+X)*4
    buf[i:i+4]=bytes((*[max(0,min(255,round(c*v)))for c in col],255))
 if k==0:
  rect(0,0,32,8,0);rect(0,8,32,13,0)
  for x in [0,8,16,24]:rect(x,8,x+8,9,1)
  rect(8,11,16,12,1);rect(8,12,10,16,0);rect(14,12,16,16,0);rect(10,9,12,10,3);rect(12,9,14,10,3)
 elif k==1:
  rect(16,16,40,32,9);rect(40,16,56,28,8);rect(20,20,28,25,8);rect(20,20,28,21,11)
  for y in [25,27,29]:rect(20,y,28,y+1,13)
  rect(20,30,28,32,14);rect(24,22,26,24,12);rect(24,30,26,31,11)
 elif k==2:
  rect(16,16,40,32,16);rect(20,29,28,32,17);rect(0,16,16,32,16)
  for x in [0,4,8,12]:rect(x,20,x+4,23,23);rect(x,24,x+4,26,17);rect(x,26,x+4,29,23)
  rect(5,20,7,23,18);rect(5,24,7,25,20)
 else:
  rect(0,26,16,32,28)
  for x in [0,4,8,12]:rect(x,26,x+4,27,26);rect(x,28,x+4,31,24);rect(x,31,x+4,32,25)
  rect(5,27,7,29,27)
 return png(w,h,buf)
def run():
 atlas=materials();pieces=[athena(),ares(),forge(),hermes()];write_java(pieces)
 for p in pieces:
  item_assets(p,atlas)
  a=fallback(p.k);name=NAMES[p.k];layer="humanoid_leggings" if p.k==2 else "humanoid"
  (R/f"textures/entity/equipment/{layer}/{name}.png").write_bytes(a)
  if p.k!=2:(R/f"textures/entity/equipment/humanoid_baby/{name}.png").write_bytes(a)
 (OUT/"README.md").write_text("# Olympian Armory original Preview98\n\nFour editable Blockbench files include original textures and groups. The four .rig.json files preserve exact local runtime transforms; preview98_armor_assets.py is the canonical generator. Edit its geometry functions and rerun to regenerate Java, item assets and exports. Runtime native Fabric armor transforms do not require Blockbench.\n",encoding="utf-8")
if __name__=="__main__":run()
