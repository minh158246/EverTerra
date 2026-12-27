"""Preview97: native fitted Trinkets wearable meshes and client resource descriptors.
Only writes under this stage root. Original mesh design/material synthesis.
Units are Minecraft model pixels around the attachment's (8,8,8) origin.
Trinkets flips model Y and Z after attaching, so +Y=up, +Z=front.
Wrist sleeves use native xz_stretch; their 16-unit aperture is multiplied by
the actual regular/slim arm cross-section. Static cape has outward pleats.
"""
from pathlib import Path
import json,math,random,struct,zlib,hashlib
STAGE=Path(__file__).resolve().parents[3]/"build/preview97-stage-wear"
assert STAGE.name=="preview97-stage-wear",STAGE
ROOT=STAGE/"src/main/resources/assets/everterra_next"
IDS=("jade_pendant","thunder_pendant","jade_bracelet","jade_ring","frostcore_ring","sovereign_signet","harvest_ring","aegis_mantle","forgeheart_gauntlet","cestus_of_desire","hearthbound_charm")
# Same visual motifs as inventoried relics, refined specifically for body-scale silhouettes.
PALETTES={
 "jade_pendant":["C8A14D","795627","F6E6A2","18362D","70A65E","28624D","48C698","1E6D58","B0FFD4","9EAC6C","4C442B","9DBF83","D1E4C1","927A40","5CDD98","19382E"],
 "thunder_pendant":["D6AE57","826333","FFF0B2","1D2A46","627A9C","354D72","50AFFF","2254A5","E0FAFF","A6BFDA","38435F","79A4CF","B4CDE3","A07A46","8EEFFF","242D4C"],
 "jade_bracelet":["C9AB55","795D32","FFF1B2","26463A","7DAA5C","32674F","4FC490","176B4A","B9FFD2","9AB170","4F563A","A7C397","D3E0B6","89753F","64DAAC","264438"],
 "jade_ring":["CFAC53","796235","FFF0B0","294638","90B877","3F7754","64CB9C","1D7659","B5FBD2","ACB972","4F5B3C","9FC79B","D7ECCB","9B8549","81E4CB","254A3E"],
 "frostcore_ring":["B6CBDF","5C728F","F2F9FF","283B5C","6598BD","3B698D","71D3FF","277DB6","D7FFFF","91B2CE","4B637A","9CC9E5","D9EBF5","7795B9","A5F4FF","304A68"],
 "sovereign_signet":["DBB454","886032","FFF2B3","40293C","C9C1D7","716181","A26DDD","663A93","DDADFF","B78D57","694052","DEC9EC","E9DFE9","977145","D48CD0","4B365F"],
 "harvest_ring":["D0AF4A","75642C","FFF0A1","394622","7E9C3A","456C2E","6CB64E","26623B","C9F88B","B79241","776035","C0D16C","E3DFAB","947238","C78A36","3C4C27"],
 "aegis_mantle":["C99A47","78562D","FFF1B1","24304A","D5DDEE","7F91B1","2E77CA","19437E","8CEEFF","B89458","4C526B","9AB6D0","C7D8EA","967042","293D63","30364E"],
 "forgeheart_gauntlet":["C98A4C","683B23","FFD089","232328","55525A","303138","D4531F","772A18","FFE173","C67B39","504035","7D614D","A0A1B2","A96136","FC7535","2A2226"],
 "cestus_of_desire":["D9A473","8F5848","FFE9CC","4C2639","D27F9D","843D65","E95B87","9B325A","FFA8CC","D0957E","6D3E54","F6B4C7","E9CFD2","AA6959","F1B4A3","603047"],
 "hearthbound_charm":["D7AD58","84512C","FFF2A7","492B22","7C4232","502C25","F38322","AC3A16","FFE37E","C19552","6F4932","E5A76D","F6D7A1","A86E3F","FFB347","522920"]
}
MAT=("gold","bronze","rim","dark","body","sub","gem","facet","core","engrave","leather","soft","silver","warm","accent","shadow")
INDEX={k:i for i,k in enumerate(MAT)}
def rgb(h):return tuple(int(h[i:i+2],16) for i in (0,2,4))
def png(path,w,h,pixels):
    def chunk(tag,data):return struct.pack(">I",len(data))+tag+data+struct.pack(">I",zlib.crc32(tag+data)&0xffffffff)
    raw=b"".join(b"\0"+bytes(pixels[y*w*4:(y+1)*w*4]) for y in range(h))
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
def atlas(id):
    pal=[rgb(h) for h in PALETTES[id]];rng=random.Random(id+"-wear97");out=bytearray()
    for y in range(256):
        for x in range(256):
            cell=y//64*4+x//64;u=x%64;v=y%64;base=pal[cell]
            if cell in (0,1,2,9,12,13):
                spec=.19*math.exp(-((u/64-.28)*5)**2)-.13*math.exp(-((u/64-.88)*7)**2)
                edge=.05 if u in (2,3,60,61) or v in (2,3,60,61) else 0
                k=.96+spec+.013*math.sin(v*.87+u*.2)+edge-.04*v/64+rng.uniform(-.018,.018)
            elif cell in (6,7,8,14):
                facet=((u//16+v//16)%3-1)*.095
                vein=.12 if abs((u*.84-v+24)%28-14)<1.1 else 0
                k=.85+facet+vein+.22*math.exp(-((u-27)**2+(v-19)**2)/875)+rng.uniform(-.02,.02)
            elif cell in (4,5,10,11):
                k=1+.022*math.cos(u*1.5)*math.sin(v*1.5)+.1*math.cos(u/64*math.pi)-.08*v/64+rng.uniform(-.013,.013)
            else:k=.95+.065*math.cos(u/64*math.pi)+rng.uniform(-.02,.02)
            out.extend([max(0,min(255,round(c*k))) for c in base]+[255])
    png(ROOT/"textures/item"/(id+"_worn_atlas.png"),256,256,out)
def uv(mat):
    i=INDEX[mat];x=(i%4)*4;y=(i//4)*4;return [round(x+.09,3),round(y+.09,3),round(x+3.91,3),round(y+3.91,3)]
def n(x):return round(x,4)
class Mesh:
    def __init__(self,id,suffix="worn"):self.id=id;self.name=id+"_"+suffix;self.elements=[]
    def box(self,x1,y1,z1,x2,y2,z2,mat,*,rot=None,origin=None,em=0,side=None,top=None,front=None,back=None):
        assert x2>x1 and y2>y1 and z2>z1,(self.name,(x1,y1,z1,x2,y2,z2))
        assert all(-16<=x+8<=32 for x in (x1,y1,z1,x2,y2,z2)),(self.name,(x1,y1,z1,x2,y2,z2))
        # Front of worn model is positive Z, unlike front-facing inventory artwork.
        faces={f:{"uv":uv(m),"texture":"#atlas"} for f,m in (("south",front or mat),("north",back or mat),("up",top or mat),("down",side or mat),("west",side or mat),("east",side or mat))}
        d={"from":[n(x+8) for x in (x1,y1,z1)],"to":[n(x+8) for x in (x2,y2,z2)],"faces":faces}
        if rot:
            axis,angle=rot;assert angle in (-45,-22.5,0,22.5,45),rot
            d["rotation"]={"origin":[n(x+8) for x in (origin or ((x1+x2)/2,(y1+y2)/2,(z1+z2)/2))],"axis":axis,"angle":angle,"rescale":False}
        if em:d["light_emission"]=em;d["shade"]=False
        self.elements.append(d)
    def c(self,x,y,z,w,h,d,mat,**kw):self.box(x-w/2,y-h/2,z-d/2,x+w/2,y+h/2,z+d/2,mat,**kw)
    def gem(self,x,y,z,size,depth,metal="gold",gem="gem",em=0,back=False):
        sign=-1 if back else 1
        self.c(x,y,z,size,size,depth,metal,rot=("z",45),side="bronze",top="rim")
        self.c(x,y,z+sign*depth*.54,size*.72,size*.72,depth*.62,gem,rot=("z",45),side="facet",top="core",em=em)
    def ring_xz(self,x,y,z,rx,rz,height,band,mat,*,count=16):
        for i in range(count):
            a=i*2*math.pi/count
            d=math.hypot(rx*math.sin(a),rz*math.cos(a));length=max(.11,2*d*math.sin(math.pi/count)*1.18)
            deg=math.degrees(math.atan2(-rz*math.cos(a),-rx*math.sin(a)))
            turn=round(deg/22.5)*22.5;w,dep=length,band
            while turn>45:turn-=90;w,dep=dep,w
            while turn<-45:turn+=90;w,dep=dep,w
            self.c(x+rx*math.cos(a),y,z+rz*math.sin(a),w,height,dep,mat,rot=("y",turn),side="bronze",top="rim")
    def frame(self,y,innerx,innerz,t,height,mat):
        # True hollow rectangular cuff; 8 chamfered faces conform to blocky shoulders/arms/waist.
        d=.65 if innerx>6 else .24
        ox=innerx+t;oz=innerz+t
        self.c(0,y,innerz+t*.5,2*(innerx-d),height,t,mat,side="bronze",top="rim")
        self.c(0,y,-innerz-t*.5,2*(innerx-d),height,t,mat,side="bronze",top="rim")
        for s in (-1,1):
            self.c(s*(innerx+t*.5),y,0,t,height,2*(innerz-d),mat,side="bronze",top="rim")
            for sz in (-1,1):
                self.c(s*(innerx-d*.4+t*.25),y,sz*(innerz-d*.4+t*.25),t,height,d*2+t*.65,mat,rot=("y",s*sz*45),side="bronze",top="rim")
    def save(self):
        path=ROOT/"models/item"/(self.name+".json");path.parent.mkdir(parents=True,exist_ok=True)
        tex="everterra_next:item/"+self.id+"_worn_atlas"
        model={"ambientocclusion":False,"gui_light":"side","textures":{"atlas":tex,"particle":tex},"elements":self.elements}
        path.write_text(json.dumps(model,separators=(",",":")),encoding="utf-8")
        print(self.name, len(self.elements),"body-fitted mesh elements")
        return self.name

QUAT=[0,0,0,1]
def attach(model,part,offset,translation=(0,0,0),scale=(1,1,1),target="none",rotate=QUAT):
    return {"type":"model","model_part":part,"model":"everterra_next:item/"+model,"offset":list(offset),
            "scale_target":target,"centered":True,"transformation":{"translation":list(translation),"left_rotation":list(rotate),"scale":list(scale),"right_rotation":QUAT}}
def conditional(slot,element):
    # Exact shape shipped by Trinkets' native lantern example.
    return {"type":"minecraft:if_slot","slot":slot,"then":element}
def descriptor(id,elements):
    p=ROOT/"trinkets"/(id+".json");p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps({"priority":100,"target":["everterra_next:"+id],"render":elements},indent=2),encoding="utf-8")

def necklace(id,thunder=False):
    m=Mesh(id)
    # A small wrapped chain across the shoulders with a raised front V. The model is anchored at the
    # top center of the body. Broad chain links bridge from naked torso to armor rather than float.
    for j in range(13):
        a=math.pi+j*math.pi/12  # rear semicircle
        x=3.13*math.cos(a);z=2.55*math.sin(a)
        m.c(x,-.32,z,.57,.34,.66,"gold",rot=("y",22.5 if j%2 else -22.5),side="bronze",top="rim")
    for s in (-1,1):
        for j in range(11):
            t=j/10;x=s*(3.08-2.66*t);y=-.35-3.37*t;z=1.44+2.12*t
            m.c(x,y,z,.61,.48,.78,"gold",rot=("z",s*-45 if j%2 else s*-22.5),side="bronze",top="rim")
            if j in (2,5,8):m.c(x,y,z+.35,.43,.29,.24,"silver" if thunder else "rim",side="bronze")
        m.gem(s*1.68,-2.12,3.10,.55,.26,"gold","gem",3)
    m.c(0,-3.72,3.46,.60,.58,.64,"gold",top="rim",side="bronze")
    if thunder:
        # Heavenstorm talisman: midnight-blue crystal, bolts and pale lightning vein.
        m.c(0,-4.83,3.51,1.84,2.04,.92,"gold",side="bronze",top="rim")
        m.c(0,-4.84,4.0,1.51,1.72,.52,"dark",side="bronze")
        m.gem(0,-4.80,4.22,1.15,.42,"gold","gem",4)
        for x,y,w,h in [(-.16,-4.39,.30,.55),(.12,-4.75,.28,.56),(-.05,-5.09,.22,.45)]:
            m.c(x,y,4.55,w,h,.13,"core",rot=("z",22.5),em=8)
        for s in (-1,1):
            m.c(s*.89,-4.78,3.96,.28,1.04,.48,"rim",rot=("z",s*22.5),side="bronze")
    else:
        # Wyrmheart jade: open golden claw with luminous engraved green stone.
        m.gem(0,-4.78,3.62,1.63,.78,"gold","gem",3)
        for s in (-1,1):
            for j in range(3):
                m.c(s*(.83-.16*j),-4.43-j*.38,3.91,.41,.48,.55,"gold",rot=("z",s*-22.5),side="bronze",top="rim")
            m.c(s*.47,-4.93,4.25,.30,.27,.17,"core",em=2)
        m.c(0,-5.92,3.79,.63,.37,.53,"rim",side="bronze")
    return m.save()
for id,thunder in [("jade_pendant",False),("thunder_pendant",True)]:
    descriptor(id,[attach(necklace(id,thunder),"body",(0,1,0))])

# Jade bracelet: hollow adaptive wristband, shaped around the actual Steve/Alex forearm.
m=Mesh("jade_bracelet")
m.frame(0,10.7,10.7,1.95,1.3,"gold")
m.frame(.61,11.1,11.1,1.65,.26,"rim")
m.frame(-.61,11.1,11.1,1.65,.26,"bronze")
# Dragon links run round the outer cuff; twin green faces sit on top.
for x in (-7.6,-3.1,3.1,7.6):
    m.c(x,0,12.72,2.35,.83,1.13,"gem",side="facet",top="core",em=2)
    m.c(x,.46,12.78,2.05,.15,.95,"rim")
for s in (-1,1):
    m.c(s*12.72,0,0,1.16,.95,5.4,"gem",side="facet",top="core",em=2)
    m.c(s*12.88,.30,4.6,1.02,.55,2.05,"gold",side="bronze")
m.gem(0,0,13.22,3.8,1.6,"rim","gem",3)
descriptor("jade_bracelet",[attach(m.save(),":hand",(0,-.16,0),target="xz_stretch")])

# Four rings fit the hand tip, not a block-wide cuff or oversized inventory ring.
# Symmetrical signet front means the same worn mesh follows either actual arm;
# if_slot selects native :hand or :offhand, respecting left-handed players.
for id in ("jade_ring","frostcore_ring","sovereign_signet","harvest_ring"):
    m=Mesh(id)
    # Finger shank is a tiny physical loop at the implied knuckle on the flat arm model.
    # Its back is partially inset into the hand/gauntlet; front crown sits outside it.
    band="silver" if id=="frostcore_ring" else "gold"
    m.ring_xz(0,0,.18,.68,.59,.30,.23,band)
    m.ring_xz(0,.15,.18,.68,.59,.10,.13,"rim")
    m.c(0,.02,.73,1.20,.72,.47,band,side="bronze",top="rim")
    if id=="jade_ring":
        m.gem(0,.02,.93,.81,.32,"rim","gem",3)
        for s in (-1,1):m.c(s*.42,.16,.89,.26,.43,.22,"gold",rot=("z",s*-22.5),side="bronze")
    elif id=="frostcore_ring":
        m.gem(0,.03,.95,.86,.38,"silver","gem",6)
        m.c(0,.36,1.1,.27,.58,.24,"core",rot=("z",22.5),em=6)
        for s in (-1,1):m.c(s*.40,-.11,.99,.22,.58,.22,"gem",rot=("z",s*-45),side="facet",em=3)
    elif id=="sovereign_signet":
        m.c(0,.01,.91,1.22,.88,.39,"gold",side="bronze",top="rim")
        m.gem(0,.05,1.15,.78,.32,"rim","gem",3)
        for s in (-1,1):
            m.c(s*.36,.54,.99,.19,.37,.24,"rim",rot=("z",s*22.5))
        m.c(0,.68,1.0,.20,.34,.22,"rim",top="core")
    else:
        m.gem(0,.03,.94,.75,.31,"gold","gem",3)
        for s in (-1,1):
            for j in range(3):m.c(s*.41,.14+j*.15,.94,.18,.28,.19,"warm" if j%2==0 else "rim",rot=("z",s*-45))
        m.c(0,.54,.98,.12,.39,.16,"gold")
    name=m.save()
    # Front +/- side selection is by actual equipped slot, not player model type or a guessed left/right.
    # Positive translation gives enough clearance for both skin and Forgeheart's plate at lower wrist.
    descriptor(id,[conditional("hand/ring",attach(name,":hand",(0,-.91,1),(.0,.0,.064))),
                   conditional("offhand/ring",attach(name,":offhand",(0,-.91,1),(.0,.0,.064)))])

# Athena's wearable cape: physically draped fabric with raised owl emblem, gold edging,
# back stand-off and shallow outward pleats below waist; not a held shield enlarged on back.
m=Mesh("aegis_mantle")
for j in range(15):
    # Whole garment local bounds ~8.1px by 14.5px, ends upper thigh.
    y=5.60-j*.91;w=7.65+.66*math.sin(j/14*math.pi)-.45*(j/14)**4
    back=-1.42-.12*j-.42*(j/14)**2
    depth=.44
    m.c(0,y,back,w,.94,depth,"body",side="sub",top="soft")
    for k,f in enumerate((-.36,-.16,.08,.29)):
        z=back-.17-.18*math.sin(k*1.5+j*.14)**2
        m.c(w*f,y,z,w*.13,.94,.32,"accent" if k in (0,3) else "sub",side="shadow")
    for s in (-1,1):
        m.c(s*(w*.5-.11),y,back-.31,.28,.96,.46,"gold",side="bronze",top="rim")
# Raised top shoulder bar, lower split hem with metallic stitching.
m.c(0,6.02,-1.64,7.8,.55,.57,"gold",side="bronze",top="rim")
for j in range(8):
    x=(j-3.5)*.92;m.c(x,-7.49-.11*abs(x),-3.75,.80,.31,.58,"rim",side="bronze")
# Owl faces outward on rear (-Z) face, with layered wing feathers and sapphire eyes.
m.c(0,2.58,-2.44,2.7,1.4,.43,"gold",side="bronze")
m.c(0,1.44,-2.62,1.93,1.66,.52,"gold",side="bronze")
for s in (-1,1):
    m.gem(s*.65,2.80,-2.75,.67,.29,"rim","gem",4,back=True)
    for k in range(5):
        m.c(s*(1.10+k*.25),2.1-k*.37,-2.52-.075*k,1.12,.31,.31,"rim" if k%2==0 else "gold",rot=("z",s*-22.5),side="bronze")
m.gem(0,2.06,-2.83,.40,.24,"bronze","core",2,back=True)
cape=m.save()
# Separate tiny pair of frontal mantle clasps at outer shoulders, clear of necklace/charm.
m=Mesh("aegis_mantle","clasps_worn")
for s in (-1,1):
    m.c(s*3.05,-.60,1.02,1.19,.52,.80,"gold",side="bronze",top="rim")
    m.gem(s*3.05,-1.01,1.51,.76,.29,"rim","gem",3)
    m.c(s*3.05,-1.50,1.42,.32,.29,.37,"rim",side="bronze")
clasps=m.save()
descriptor("aegis_mantle",[attach(cape,"body",(0,0,-1)),attach(clasps,"body",(0,1,1))])

# Forgeheart: fitted hollow armor cuff and low-profile knuckle layers on main arm.
m=Mesh("forgeheart_gauntlet")
# Model normalized cross-section 16 px per actual arm width; inner aperture ~22px keeps
# skin/sleeves and current Warborn plate clear. Y remains actual body pixels.
m.frame(1.66,11.4,11.4,1.62,.74,"dark")
m.frame(1.78,11.5,11.5,1.78,.25,"gold")
m.frame(1.26,11.7,11.7,1.16,.24,"rim")
# leave inner palm side open below the cuff for held-item animations.
for j,y in enumerate((.65,-.18,-.97)):
    m.c(0,y,12.72,21.4,.78,1.45,"warm",side="bronze",top="rim")
    m.c(0,y+.30,13.53,18.6,.18,.72,"gold",side="bronze")
    for s in (-1,1):
        m.c(s*12.32,y,4.6,1.48,.70,14.2,"dark",side="warm",top="rim")
        m.c(s*13.1,y,7.9,.64,.37,3.6,"gold",side="bronze")
# ember core and narrow seams stay visibly separate from ring at distal tip
m.c(0,.51,14.0,9.8,.99,.72,"bronze",side="dark")
m.c(0,.51,14.50,6.6,.69,.63,"core",side="accent",em=7)
for s in (-1,1):m.c(s*5.25,.51,14.25,1.28,.85,.78,"gold",side="bronze")
# actual knuckle plates, not long fingers that clip through held weapons.
for x in (-7.1,-2.36,2.36,7.1):
    m.c(x,-1.25,13.08,3.6,.52,1.19,"warm",side="bronze",top="rim")
    m.c(x,-1.15,13.74,2.75,.16,.42,"gold",side="bronze")
descriptor("forgeheart_gauntlet",[attach(m.save(),":hand",(0,-.72,0),target="xz_stretch")])

# Aphrodite's real fitted sash around the waist; front heart clasp faces out over armor.
m=Mesh("cestus_of_desire")
m.frame(0,4.58,3.18,.62,1.32,"body")
m.frame(.61,4.67,3.24,.52,.22,"gold")
m.frame(-.61,4.67,3.24,.52,.22,"gold")
for x in (-3.55,-2.28,2.28,3.55):
    m.c(x,0,3.82,.45,1.04,.34,"gold",side="bronze",top="rim")
for s in (-1,1):
    m.c(s*5.03,0,0,.27,.95,.82,"rim",top="gold")
m.c(0,0,3.93,2.63,1.88,.79,"gold",side="bronze",top="rim")
for s in (-1,1):
    m.c(s*.48,.34,4.43,.88,.83,.38,"rim",rot=("z",s*22.5),side="bronze")
    m.c(s*.46,.35,4.65,.68,.61,.27,"gem",rot=("z",s*22.5),side="facet",top="core")
m.gem(0,-.20,4.46,.98,.33,"rim","gem",3)
# light drape ends at hips, short enough not to snag walking legs.
for s in (-1,1):
    for j in range(4):
        m.c(s*(3.45+.19*j),-.83-.41*j,3.70+.09*j,.56,.46,.35,"body",rot=("z",s*22.5),side="sub")
        if j==3:m.c(s*(3.45+.19*j),-.98-.41*j,3.91+.09*j,.55,.16,.12,"rim")
descriptor("cestus_of_desire",[attach(m.save(),"body",(0,-.87,0))])

# Hestia: hearth medallion pinned to side of chest, offset from central necklace.
m=Mesh("hearthbound_charm")
# little raised flame inside ring frame, true geometry, on bronze mounting plate.
m.c(0,.21,.73,1.49,1.58,.67,"gold",side="bronze",top="rim")
m.c(0,.21,1.08,1.25,1.33,.28,"dark",side="bronze")
for x,y,z,w,h,d,mat in [(0,-.12,1.29,.85,.64,.39,"facet"),(-.20,.23,1.34,.53,.76,.38,"gem"),(.29,.27,1.39,.57,.98,.36,"gem"),(.37,.71,1.37,.28,.54,.31,"accent"),(.29,.98,1.34,.17,.25,.18,"accent")]:
    m.c(x,y,z,w,h,d,mat,side="facet",top="core",rot=("z",-22.5) if y>.6 else None,em=3 if mat=="gem" else 0)
m.c(.15,.10,1.69,.29,.78,.19,"core",side="accent",em=8)
m.c(0,-.58,1.35,.68,.21,.23,"rim",side="bronze")
m.gem(0,1.12,.87,.41,.18,"gold","core",2)
descriptor("hearthbound_charm",[attach(m.save(),"body",(.59,-.27,1))])

for id in IDS:atlas(id)
# The exact shipped renderer codec shape is independently validated by the Java checker.
# Validate local resource references and numerical geometry in any case.
expected=set(IDS);defs=list((ROOT/"trinkets").glob("*.json"))
assert {p.stem for p in defs}==expected
model_references=set()
def validate_render(el):
    if el["type"]=="minecraft:if_slot":
        assert el["slot"] in ("hand/ring","offhand/ring")
        validate_render(el["then"])
    else:
        assert el["type"]=="model" and el["model_part"] in ("body",":hand",":offhand")
        assert el["scale_target"] in ("none","xz_stretch") and el["centered"] is True
        assert len(el["offset"])==3 and all(-1<=x<=1 for x in el["offset"])
        transform=el["transformation"];assert len(transform["left_rotation"])==len(transform["right_rotation"])==4
        assert abs(sum(x*x for x in transform["left_rotation"])-1)<1e-4
        assert all(x>0 for x in transform["scale"])
        name=el["model"].split(":",1)[1];model_references.add(name)
        p=ROOT/"models"/(name+".json");assert p.exists(),p
        model=json.loads(p.read_text());assert model["elements"]
        for box in model["elements"]:
            assert all(-16<=lo<hi<=32 for lo,hi in zip(box["from"],box["to"]))
            assert len(box["faces"])==6
            if "rotation" in box:assert box["rotation"]["angle"] in (-45,-22.5,0,22.5,45)
            for face in box["faces"].values():assert all(0<=q<=16 for q in face["uv"])
        tex=ROOT/"textures"/(model["textures"]["atlas"].split(":",1)[1]+".png")
        assert tex.exists() and struct.unpack(">II",tex.read_bytes()[16:24])==(256,256)
for p in defs:
    d=json.loads(p.read_text());assert d["target"]==["everterra_next:"+p.stem]
    for el in d["render"]:validate_render(el)
assert len(model_references)==12
hashes={hashlib.sha256(p.read_bytes()).hexdigest() for p in (ROOT/"textures/item").glob("*_worn_atlas.png")}
assert len(hashes)==11
print("STAGE PASS",len(defs),"Trinkets renderer descriptors;",len(model_references),"wear meshes;",len(hashes),"unique 256px atlases",
      sum(len(json.loads((ROOT/"models"/(name+".json")).read_text())["elements"]) for name in model_references),"3D elements")
