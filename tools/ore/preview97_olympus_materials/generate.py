"""P97 Olympus material remaster. Generates ONLY staged native item geometry
and original procedural texture atlases. Existing item IDs and definitions remain.
Run from checkout root: python build/preview97-stage-olympus-materials/tools/generate.py
"""
from pathlib import Path
import math,json,struct,zlib,random,hashlib
STAGE=Path(__file__).resolve().parents[3]/"build/preview97-stage-olympus-materials"
ROOT=STAGE/"src/main/resources/assets/everterra_next"
MODEL=ROOT/"models/item";TEX=ROOT/"textures/item"
MODEL.mkdir(parents=True,exist_ok=True);TEX.mkdir(parents=True,exist_ok=True)
FACES=("north","south","east","west","up","down")
TAU=math.tau
def clamp(x):return max(0,min(255,round(x)))
def blend(a,b,t):return tuple(clamp(x*(1-t)+y*t) for x,y in zip(a,b))
def rgb(n):return (n>>16&255,n>>8&255,n&255)
def png(p,w,h,rows):
 def chunk(t,d):return struct.pack("!I",len(d))+t+d+struct.pack("!I",zlib.crc32(t+d)&0xffffffff)
 p.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack("!2I5B",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(b"".join(b"\0"+row for row in rows),7))+chunk(b"IEND",b""))
def r(x):return round(x,4)
els=[];summ={};palettes={}
# tile roles: dark base, metal, edge, glyph, luminous, accent, deep inset,
# light engraving, weathered material, faceted crystal, leather/clay,
# polished high metal, dark fabric, secondary glow, black, light core.
def box(x,y,z,w,h,d,tile,angle=0,axis="z",emit=0):
 f=[r(x-w/2),r(y-h/2),r(z-d/2)];t=[r(x+w/2),r(y+h/2),r(z+d/2)]
 assert all(-16<=v<=32 for v in f+t) and all(a<b for a,b in zip(f,t)),(f,t)
 u=tile%4*4;v=tile//4*4
 e={"from":f,"to":t,"faces":{side:{"texture":"#atlas","uv":[u+.08,v+.08,u+3.92,v+3.92]} for side in FACES}}
 if abs(angle)>.001:e["rotation"]={"origin":[r(x),r(y),r(z)],"axis":axis,"angle":r(angle),"rescale":False}
 if emit:e["light_emission"]=emit;e["shade"]=False
 els.append(e)
def seg(a,b,w,d,tile,z=8,emit=0):
 dx=b[0]-a[0];dy=b[1]-a[1]
 if abs(dx)+abs(dy)<1e-5:return
 box((a[0]+b[0])/2,(a[1]+b[1])/2,z,w,math.hypot(dx,dy)+.06,d,tile,math.degrees(math.atan2(-dx,dy)),emit=emit)
def path(points,w,d,tile,z=8,emit=0):
 for a,b in zip(points,points[1:]):seg(a,b,w,d,tile,z,emit)
def arc(cx,cy,rx,ry,start,end,N=13):
 return [(cx+rx*math.cos(start+(end-start)*i/N),cy+ry*math.sin(start+(end-start)*i/N)) for i in range(N+1)]
def ringxy(cx,cy,z,rx,ry,th,d,tile,start=0,end=TAU,N=18,emit=0):
 path(arc(cx,cy,rx,ry,start,end,N),th,d,tile,z,emit)
def ringxz(cx,y,cz,rad,th,h,tile,N=16,emit=0):
 for i in range(N):
  ang=i*TAU/N
  box(cx+rad*math.cos(ang),y,cz+rad*math.sin(ang),th,h,2*rad*math.tan(math.pi/N)+.04,tile,-math.degrees(ang),"y",emit)
def center_slab(cx,cy,z,profile,half_height,depth,tile,scale=1):
 N=len(profile)
 for i,w in enumerate(profile):
  if w<.05:continue
  yy=cy+((i+.5)/N*2-1)*half_height*scale
  box(cx,yy,z,w*2*scale,2*half_height/N*scale,depth,tile)
profiles={
 "oval":[.28,.62,.84,.96,1,1,.96,.84,.62,.28],
 "shield":[.13,.34,.55,.72,.85,.95,1,1,.99,.82],
 "diamond":[.19,.39,.62,.83,1,1,.83,.62,.39,.19],
 "hex":[.49,.67,.86,1,1,1,1,.86,.67,.49],
 "tablet":[.78,.98,1,1,1,1,1,1,.98,.78],
 "shell":[.30,.53,.74,.92,1,1,.95,.88,.70,.42],
 "star":[.38,.62,.99,.73,.85,.85,.73,.99,.62,.38],
 "flame":[.29,.71,1,1,.84,.74,.60,.43,.28,.10],
 "wing":[.50,.75,.87,1,1,.88,.74,.62,.50,.31],
 "urn":[.55,.67,.88,1,1,.98,.89,.72,.57,.73],
 "crown":[.70,.85,.96,1,1,1,.88,.70,.80,.58],
}
def plate(shape="oval",w=5.6,h=5.8,accent=False):
 p=[x*w for x in profiles[shape]]
 # Three progressively smaller physical tiers. No flat item/generated.
 center_slab(8,8,8,p,h,2.0,0)
 center_slab(8,8,8,p,h,1.65,1,.96)
 for s in (-1,1):
  z=8+s*1.02
  center_slab(8,8,z,p,h,.57,2,.89)
  center_slab(8,8,z+s*.31,p,h,.32,6,.79)
  for i in (1,4,5,8):
   y=8+((i+.5)/len(p)*2-1)*h
   for x in (-1,1):
    xx=8+x*p[i]*.80
    box(xx,y,z+s*.47,.31,.62,.27,3,x*22,emit=2 if accent else 0)
 # Cast side bevel lines and metal fastenings.
 for s in (-1,1):
  path([(8+s*p[i]*.95,8+((i+.5)/len(p)*2-1)*h) for i in range(len(p))],.26,1.76,2)
def relief(tile):
 # Layer the glyph physically: enamel base, metal outlines, raised luminous
 # inlays and a dark pupil. Avoid coplanar body/eye and leaf/stem surfaces.
 return {0:1.61,2:1.72,3:1.83,4:2.02,5:1.55,6:1.68,7:1.93,14:2.14}.get(tile,1.79)
def glyph_line(points,w=.40,tile=3,emit=0):
 for s in (-1,1):path(points,w,max(.52,2*(relief(tile)-1.36)),tile,8+s*relief(tile),emit)
def glyph_dot(x,y,w,h=None,tile=3,angle=45,emit=0):
 for s in (-1,1):box(x,y,8+s*(relief(tile)+.06),w,h or w,max(.60,2*(relief(tile)+.06-1.36)),tile,angle,emit=emit)
def glyph_ring(cx,cy,rx,ry,w=.30,tile=3,start=0,end=TAU,N=15,emit=0):
 for s in (-1,1):ringxy(cx,cy,8+s*(relief(tile)+.08),rx,ry,w,max(.55,2*(relief(tile)+.08-1.36)),tile,start,end,N,emit)
def star(cx,cy,n,r,inner,w=.35,tile=3,emit=0):
 pts=[(cx+(r if i%2==0 else inner)*math.cos(math.pi/2+i*math.pi/n),cy+(r if i%2==0 else inner)*math.sin(math.pi/2+i*math.pi/n)) for i in range(n*2)]
 glyph_line(pts+[pts[0]],w,tile,emit)
def leaf(x,y,angle,scale=1,tile=5):
 glyph_dot(x,y,.59*scale,1.46*scale,tile,angle)
 glyph_dot(x,y,.17*scale,1.43*scale,7,angle)
def motif_athena():
 # Owl eyes, raised brow, beak, wings and three feathers.
 glyph_dot(8,8,3.6,4.2,5,0)
 for s in (-1,1):
  glyph_line([(8+s*.52,9.85),(8+s*1.62,10.5),(8+s*2.5,9.5)],.59,2)
  glyph_ring(8+s*1.12,9.28,.80,.80,.45,3)
  glyph_dot(8+s*1.12,9.28,.67,.67,4,45,10)
  glyph_line([(8+s*1.67,8.36),(8+s*2.3,7.1),(8+s*1.58,5.63)],.61,3)
  for j in range(3):glyph_line([(8+s*(.65+j*.35),7.75),(8+s*(.72+j*.28),6.25)],.21,7)
 glyph_dot(8,8.45,.55,.73,2,45)
def motif_artemis():
 glyph_ring(8.4,8.3,2.80,3.36,.74,3,math.pi*.50,math.pi*1.58,22)
 glyph_ring(7.88,8.3,2.23,2.79,.28,4,math.pi*.51,math.pi*1.58,18,8)
 glyph_line([(5.5,5.4),(10.65,10.65)],.34,3,3);glyph_line([(9.52,10.58),(10.65,10.65),(10.60,9.43)],.46,3)
 for i in range(3):glyph_dot(10.8+i*.29,6.2+i*.94,.30,tile=4,emit=9)
def motif_apollo():
 glyph_ring(8,9.0,1.90,1.90,.44,3)
 for i in range(10):
  a=i*TAU/10;glyph_line([(8+2.25*math.cos(a),9+2.25*math.sin(a)),(8+3.0*math.cos(a),9+3.0*math.sin(a))],.39,4,8)
 for s in (-1,1):
  glyph_line([(8+s*.83,5.35),(8+s*1.61,6.10),(8+s*1.97,7.2)],.47,3)
 glyph_line([(6.15,7),(9.85,7)],.32,3)
 for i in range(5):glyph_line([(7.18+.41*i,5.40),(7.18+.41*i,7)],.15,4,6)
def motif_ares():
 glyph_line([(8,4.4),(8,10.22)],.52,3)
 glyph_dot(8,10.30,1.35,1.6,4,45,9)
 glyph_line([(6.97,9.6),(8,11.75),(9.03,9.6)],.37,3)
 for s in (-1,1):
  glyph_line([(8+s*.38,6.6),(8+s*2.55,8.7),(8+s*2.92,10.0)],.56,5)
  glyph_line([(8+s*.55,5.75),(8+s*2.44,7.2)],.32,3)
def motif_aphrodite():
 for i in range(9):
  ang=.2+i*(math.pi-.4)/8
  glyph_line([(8,5.1),(8+2.86*math.cos(ang),5.25+5.4*math.sin(ang))],.39,3)
 glyph_ring(8,5.25,2.86,5.4,.36,4,.2,math.pi-.2,22,6)
 glyph_dot(8,7.7,1.0,1.0,5,45,7)
 glyph_line([(8,5.15),(7.32,4.72),(8,4.4),(8.68,4.72),(8,5.15)],.25,2)
def motif_demeter():
 for s in (-1,0,1):
  x=8+s*1.5;glyph_line([(8+s*.35,4.7),(x,10.72)],.31,3)
  for i in range(4):
   y=7.2+i*.82
   leaf(x-.42,y,-46,1.0,5);leaf(x+.42,y,46,1.0,5)
  glyph_dot(x,11.0,.51,.86,4,0,5)
 glyph_line([(6.75,5.4),(8,5.08),(9.25,5.4)],.44,2)
def motif_dionysus():
 for i,(x,y) in enumerate([(6.6,9.1),(8,9.5),(9.4,9.1),(7.1,7.85),(8.6,7.85),(8,6.55),(8.05,5.3)]):
  glyph_dot(x,y,1.48,1.48,5,45,3);glyph_dot(x-.22,y+.25,.42,.42,4,45,8)
 glyph_line([(8,9.8),(8.35,10.9),(9.8,11.2),(10.6,10.45)],.33,3)
 leaf(6.45,10.8,-53,1.6,3);leaf(9.6,10.8,50,1.3,3)
def motif_hephaestus():
 glyph_line([(5.65,6.5),(10.4,6.5),(9.8,7.25),(6.1,7.25),(5.65,6.5)],.55,3)
 glyph_dot(8,6.0,2.1,.92,2,0);glyph_line([(8,7.0),(7.95,8.26)],.77,3)
 glyph_line([(6.3,10.95),(9.8,8.10)],.52,3)
 glyph_dot(6.25,10.65,1.36,2.45,5,-51)
 glyph_dot(6.25,10.65,.34,2.30,4,-51,9)
 for s in (-1,1):glyph_line([(8+s*.6,7.95),(8+s*1.45,8.86)],.18,4,9)
def motif_hera():
 for i in range(7):
  a=.29+i*(math.pi-.58)/6
  x=8+3.15*math.cos(a);y=6.9+4.0*math.sin(a)
  glyph_line([(8,5.4),(x,y)],.43,3)
  glyph_dot(x,y,.85,1.24,5,-math.degrees(a)+90)
  glyph_dot(x,y,.36,.53,4,-math.degrees(a)+90,8)
 glyph_ring(8,7.0,1.25,1.44,.37,3)
 glyph_dot(8,7,.64,.78,4,45,9)
def motif_hermes():
 glyph_line([(8,4.4),(8,11.18)],.40,3);glyph_dot(8,11.1,.85,.85,4,45,8)
 for s in (-1,1):
  glyph_line([(8+s*.35,10.5),(8+s*1.25,10.91),(8+s*2.93,10.3),(8+s*1.7,9.75),(8+s*.4,9.75)],.42,3)
  for j in range(3):glyph_line([(8+s*(.9+j*.55),10.35-j*.12),(8+s*(1.3+j*.5),9.65-j*.27)],.25,5)
  glyph_line([(8+s*1.18*math.sin(i*.42),5.05+i*.29) for i in range(17)],.29,5,4)
def motif_hestia():
 glyph_line([(5.7,6.9),(6.9,5.6),(9.1,5.6),(10.3,6.9),(5.7,6.9)],.57,3)
 glyph_dot(8,5.04,2.0,.58,2,0)
 for s in (-1,1):
  glyph_line([(8+s*1.3,7.1),(8+s*1.5,8.4),(8+s*.4,9.47),(8+s*.59,10.52),(8,11.45)],.49,5)
 glyph_line([(8,7.3),(7.72,8.7),(8.27,9.34),(8,10.15)],.55,4,11)
def motif_ananke():
 glyph_line([(8,4.55),(8,11.5)],.42,3);glyph_dot(8,8.0,2.0,3.15,5,45)
 for j in range(6):glyph_line([(7.05,6.7+j*.47),(8.95,7.15+j*.47)],.28,4,8)
 for s in (-1,1):glyph_line([(8,7.77),(8+s*2.65,8.60),(8+s*2.75,9.81),(8+s*1.73,10.10),(8,8.70)],.30,3)
def motif_pandora():
 glyph_line([(6.8,10.55),(6.5,9.3),(5.9,8.1),(6.35,6.30),(7.1,5.6),(8.9,5.6),(9.65,6.3),(10.1,8.1),(9.5,9.3),(9.2,10.55)],.63,3)
 glyph_line([(6.3,10.62),(9.7,10.62)],.48,2)
 glyph_line([(6.7,11.15),(9.65,11.78)],.44,5)
 glyph_line([(6.4,7.9),(7.4,8.37),(8.1,7.92),(8.85,8.32),(9.6,7.8)],.35,4,9)
 glyph_dot(8.3,11.84,.46,.55,4,45,6)
def motif_zeus():
 glyph_line([(8.7,11.65),(6.46,8.6),(8.15,8.6),(7.1,4.65),(10.16,9.1),(8.48,9.1),(8.7,11.65)],.65,3,6)
 glyph_line([(8.12,10.55),(7.32,9.22),(8.7,9.22),(7.78,6.73)],.24,4,11)
def motif_poseidon():
 glyph_line([(8,4.55),(8,11.55)],.38,3);glyph_dot(8,11.27,.66,.86,4,45,8)
 for s in (-1,1):
  glyph_line([(8,8.22),(8+s*1.50,8.37),(8+s*2.32,9.52),(8+s*2.2,10.79)],.44,3)
  glyph_dot(8+s*2.21,10.77,.57,.84,4,45,8)
 glyph_line([(5.45,5.5),(6.75,6.0),(8.0,5.4),(9.22,6.04),(10.6,5.5)],.34,5,6)
def motif_hades():
 glyph_line([(8,4.7),(8,8.3)],.51,3)
 for s in (-1,1):
  glyph_line([(8,8.2),(8+s*1.5,8.35),(8+s*2.28,9.31),(8+s*1.93,11.52)],.56,3)
  glyph_line([(8+s*1.91,9.03),(8+s*1.67,10.93)],.19,4,8)
 glyph_dot(8,8.42,.82,.82,5,45,8)
def motif_oath():
 # Bound covenant, crossed clasp.
 glyph_line([(5.6,9.7),(7.2,10.55),(10.55,7.4),(9.0,5.7)],.74,3)
 glyph_line([(10.4,9.7),(8.8,10.55),(5.45,7.4),(7,5.7)],.74,5)
 glyph_dot(8,8.1,1.65,1.65,4,45,8)
 for x in (6.1,9.9):glyph_dot(x,6.0,.48,.64,2,45)
def motif_tide():
 for j in range(3):
  glyph_line([(5.15+i*.31,7.15+j*1.25+.68*math.sin(i*.45+j)) for i in range(19)],.47,3 if j==1 else 5,4)
 glyph_ring(8,8.15,2.8,2.9,.22,4,0,TAU,18,6)
def motif_dawn():
 glyph_ring(8,7.7,2.08,2.08,.56,3,0,math.pi,18)
 for j in range(7):
  a=j*math.pi/6;glyph_line([(8+2.51*math.cos(a),7.7+2.51*math.sin(a)),(8+3.30*math.cos(a),7.7+3.30*math.sin(a))],.34,4,9)
 for j in range(3):glyph_line([(5.45+j*.37,6.9-j*.64),(10.55-j*.37,6.9-j*.64)],.34,5)
# item palettes: structural dark, metal, gemstone/relief, luminous, secondary
EMBLEMS={
"athena_emblem":("shield",5.2,5.8,(0x3f3d2a,0xb4a252,0xe6dba8,0xfff9bf,0x729153),motif_athena),
"artemis_emblem":("diamond",5.4,5.8,(0x202c43,0x8195bd,0xddeafa,0x9deeff,0x5e93b2),motif_artemis),
"apollo_emblem":("oval",5.4,5.7,(0x602f13,0xc08731,0xffdc75,0xfff4bc,0xf6a44b),motif_apollo),
"ares_emblem":("shield",5.45,6.0,(0x351619,0x986053,0xd0a08f,0xff7553,0xa32b31),motif_ares),
"aphrodite_emblem":("shell",5.5,5.95,(0x632c52,0xd895a5,0xffd1e0,0xfff0c2,0xd24c83),motif_aphrodite),
"demeter_emblem":("hex",5.4,5.85,(0x304419,0x87944a,0xe6cb75,0xffffaf,0xd6ad42),motif_demeter),
"dionysus_emblem":("urn",5.4,5.8,(0x35213d,0x9d6d49,0xdcbb75,0xffc6fe,0x913f9f),motif_dionysus),
"hephaestus_emblem":("tablet",5.3,5.6,(0x302727,0x969299,0xd1c4ac,0xffb34f,0x7c3622),motif_hephaestus),
"hera_emblem":("crown",5.65,5.65,(0x1b3451,0x927b42,0xffd997,0x8cfeeb,0x308f8d),motif_hera),
"hermes_emblem":("wing",5.65,5.7,(0x33425a,0xb18e42,0xffdb91,0xe8ffff,0x9fd9e7),motif_hermes),
"hestia_emblem":("flame",5.6,6.0,(0x461c19,0xb37041,0xe8bc6b,0xffe5a4,0xf05232),motif_hestia),
"ananke_emblem":("diamond",5.65,5.85,(0x302248,0x907bb1,0xe5cbb0,0xf1d8ff,0x9a70d9),motif_ananke),
"pandora_emblem":("urn",5.45,5.8,(0x4b2838,0xb27b51,0xe8b27e,0xff73c4,0x8f487a),motif_pandora),
"zeus_seal":("star",5.7,5.8,(0x4b3b1e,0xb38b42,0xffdf7a,0xfff8cf,0x75bfff),motif_zeus),
"poseidon_seal":("hex",5.6,5.9,(0x193f50,0x6396a1,0xa7ebe9,0x9bfcff,0x228bba),motif_poseidon),
"hades_seal":("shield",5.5,5.95,(0x241b26,0x6e6775,0xb5b2b9,0x9bffbf,0xf16a77),motif_hades),
"oath_seal":("tablet",5.6,5.7,(0x5d4528,0xb69b67,0xf7e2b9,0xfff4cd,0x9d7247),motif_oath),
"tide_seal":("oval",5.6,5.7,(0x143941,0x568c92,0x9ae5d9,0xb9ffff,0x288ea2),motif_tide),
"dawn_seal":("shell",5.6,5.75,(0x593323,0xc38943,0xffe5a3,0xfffad1,0xf99f65),motif_dawn),
}
def palette(p):
 dark,metal,glyph,glow,accent=map(rgb,p)
 white=(255,255,255);black=(5,5,9)
 return [(blend(dark,black,.3),dark),(blend(metal,dark,.34),metal),(metal,blend(glyph,white,.2)),(blend(glyph,metal,.22),glyph),(blend(glow,accent,.25),glow),(blend(accent,dark,.3),accent),(blend(dark,black,.35),blend(dark,metal,.18)),(blend(glyph,metal,.3),blend(glyph,white,.24)),(blend(dark,metal,.15),blend(metal,glyph,.15)),(blend(accent,dark,.45),blend(glow,glyph,.32)),(blend(dark,metal,.21),blend(accent,metal,.31)),(blend(metal,glyph,.3),blend(glyph,white,.40)),(blend(dark,black,.42),blend(accent,dark,.6)),(blend(accent,dark,.3),glow),(black,blend(dark,black,.35)),(blend(glow,glyph,.4),white)]
display={
"gui":{"rotation":[12,-23,-8],"translation":[0,0,0],"scale":[1.07]*3},
"firstperson_righthand":{"rotation":[8,-26,12],"translation":[-.7,1,0],"scale":[.66]*3},
"firstperson_lefthand":{"rotation":[8,26,-12],"translation":[.7,1,0],"scale":[.66]*3},
"thirdperson_righthand":{"rotation":[7,-10,8],"translation":[0,2.1,.5],"scale":[.63]*3},
"thirdperson_lefthand":{"rotation":[7,10,-8],"translation":[0,2.1,.5],"scale":[.63]*3},
"ground":{"rotation":[0,0,0],"translation":[0,2.1,0],"scale":[.49]*3},
"fixed":{"rotation":[0,0,0],"translation":[0,0,0],"scale":[.9]*3},
"head":{"rotation":[0,180,0],"translation":[0,7,0],"scale":[.50]*3}}
def write(name,p,animation=False,kind="emblem"):
 assert len(els)>=12 and len(els)<450
 model={"ambientocclusion":False,"gui_light":"side","textures":{"atlas":"everterra_next:item/"+name+"_p97","particle":"everterra_next:item/"+name+"_p97_static"},"elements":els.copy(),"display":display}
 (MODEL/(name+".json")).write_text(json.dumps(model,separators=(",",":"))+"\n")
 summ[name]={"elements":len(els),"kind":kind,"animated":animation}
 palettes[name]=(p,animation);els.clear()
for name,(shape,w,h,p,motif) in EMBLEMS.items():
 plate(shape,w,h,accent=name.endswith("_seal"));motif();write(name,p,name.endswith("_seal"),"emblem" if name.endswith("emblem") else "seal")
# Irregular crystals: actual depth, chipped taper and inset separate luminous ribs.
def crystal(x,y,z,rad,h,tile=9,core=4,tilt=0):
 for i in range(9):
  t=(i+.5)/9
  rr=(.18+.82*math.sin(t*math.pi)**.65)*rad*(.95+.05*math.sin(t*18))
  xx=x+(t-.5)*h*math.sin(math.radians(tilt))
  yy=y+(t-.5)*h*math.cos(math.radians(tilt))
  box(xx,yy,z,rr*1.45,h/9+.04,rr*1.45,tile,45,"y")
  box(xx,yy,z,rr*.65,h/9+.045,rr*1.45+.08,core,0,"z",7)
def ingot(name,p,alloy=False):
 for i,(w,h,d) in enumerate([(8.5,.58,4.5),(9.7,.70,5.3),(10.7,1.1,5.9),(10.6,.82,5.7),(9.8,.58,5.0),(8.7,.48,4.4)]):
  box(8,6.0+i*.67,8,w,h,d,1 if i%2 else 0,0)
 for j in range(5):
  box(8,9.62,6.2+j*.89,8.55,.145,.27,3 if not alloy else 5,0)
 for s in (-1,1):
  box(8,7.87,8+s*2.95,8.2,.23,.17,2)
  box(8,8.32,8+s*2.92,7.9,.20,.16,11)
  for j in range(5):box(4.5+j*1.75,7.62,8+s*3,1.1,.24,.18,4 if alloy else 8,15,emit=5 if alloy else 0)
 box(8,9.78,8,1.17,.2,1.17,6,45,"y")
 box(8,9.92,8,.72,.17,.72,4,45,"y",5 if alloy else 1)
 write(name,p,alloy,"ingot")
ingot("adamant_ingot",(0x2e333d,0x758399,0xe0e6ef,0xd7f8ff,0x6e8db4))
ingot("titan_alloy",(0x33283c,0x958088,0xe1ccad,0xffd78a,0xb07c5b),True)
crystal(8,8.4,8,2.95,10.7,9,4,8)
crystal(4.9,6.2,7,1.52,5.4,5,4,-16);crystal(11.3,6.3,8.9,1.65,6.2,9,15,22)
crystal(8.6,5.1,11.1,1.38,4.7,5,4,10)
for j in range(4):box(5.8+j*1.42,3.35,8,.98,.65,2.9,0,45,"y")
write("aether_crystal",(0x1b3a49,0x4e9baf,0xc2f3ff,0xeaffff,0x66b8df),True,"crystal")
# Glass vial, visible amber liquid between gilded open ribs.
for y,rad in [(3.1,2.0),(3.52,2.35),(4.1,2.54),(4.8,2.7),(5.6,2.79),(6.4,2.76),(7.2,2.61),(8.0,2.37),(8.75,2.04),(9.4,1.72),(10.05,1.37)]:
 ringxz(8,y,8,rad,.29,.69,1,12)
 if y<8.8:box(8,y,8,rad*1.27,.72,rad*1.27,4,45,"y",8)
for y,rad in [(3.13,2.12),(9.8,1.46),(10.6,1.25),(11.25,1.25),(11.90,1.37)]:ringxz(8,y,8,rad,.38,.48,2,12)
box(8,12.65,8,2.15,.97,2.15,10,45,"y")
for i in range(4):
 a=i*TAU/4
 box(8+2.62*math.cos(a),6,8+2.62*math.sin(a),.25,4.6,.35,3,-math.degrees(a),"y")
write("divine_ichor",(0x674318,0xa98036,0xf6d996,0xffc64f,0xdf9530),True,"vial")
# Titan heart: split amber rock, broad dual lobes converging to a rough point.
for i,(y,w,d) in enumerate([(3.2,1.6,1.5),(3.9,2.4,2.1),(4.7,3.3,2.9),(5.6,4.0,3.8),(6.5,4.8,4.8),(7.5,5.6,5.8),(8.5,6.0,6.1),(9.4,5.6,5.8)]):
 box(8,y,8,w,1.0,d,0,45,"y")
 box(8,y,8,w*.5,.94,d+.13,9,0,"z",4)
for s in (-1,1):
 crystal(8+s*1.94,9.7,8,2.7,5.0,1,5,s*8)
 path([(8+s*.2,4.1),(8+s*1.11,6.1),(8+s*.59,7.32),(8+s*1.76,9.83),(8+s*2.3,11.26)],.21,.20,4,11.2,9)
 for j in range(4):box(8+s*(1.4+.55*j),7.2+j*.88,8+s*.63,.55,.73,3.12,2,s*23)
write("titan_heart",(0x3b2722,0x8f624b,0xe5bd84,0xffd087,0xd87043),True,"heart")
# Black cosmic core with a recessed nucleus and irregular orbit fragments.
def orb_layers(x,y,z,rad,tile,core=0):
 for j in range(11):
  t=((j+.5)/11*2-1);rr=rad*math.sqrt(1-t*t)
  box(x,y+t*rad,z,rr*1.5,rad*2/11+.035,rr*1.5,tile,(j%3)*15+30,"y",core)
def openorbit(z,rx,ry,tile,glow,offset=0):
 for j in range(5):
  start=offset+j*TAU/5
  ringxy(8,8,z,rx,ry,.54,.62,tile,start,start+.89,6)
  ringxy(8,8,z-.34,rx+.05,ry+.05,.16,.23,glow,start+.08,start+.82,5,10)
orb_layers(8,8,8,3.65,14)
openorbit(7.8,5.1,5.6,0,4,.3);openorbit(10.4,4.65,3.10,5,13,.75)
for j in range(9):
 a=j*TAU/9+.22;box(8+5.55*math.cos(a),8+5.55*math.sin(a),8+(j%3-1)*.72,.68,1.28,.91,9,math.degrees(a),emit=3)
for j in range(6):
 a=j*TAU/6;seg((8+2.0*math.cos(a),8+2*math.sin(a)),(8+3.24*math.cos(a+.3),8+3.24*math.sin(a+.3)),.20,.23,4,11.62,11)
write("chaos_core",(0x1a1228,0x5c477a,0xb4cbff,0xe6a6ff,0x7145ce),True,"cosmic core")
# Void germ resembles an unopened, dark ancient seed with roots and luminous seam.
orb_layers(8,8.3,8,3.3,0)
crystal(8,8.4,8.2,1.65,7.5,9,4,7)
for s in (-1,1):
 path([(8+s*.45,5.5),(8+s*1.25,4.3),(8+s*2.15,3.1),(8+s*3.42,3.55)],.43,.65,0)
 path([(8+s*2.8,9.8),(8+s*3.65,10.75),(8+s*3.32,12.1)],.44,.68,5)
 path([(8+s*.5,6.10),(8+s*1.35,7.52),(8+s*.41,9.2),(8+s*1.15,10.98)],.15,.25,4,11.5,9)
write("void_germ",(0x17111f,0x65425c,0x9879c6,0xe1b7ff,0xa84f89),True,"ritual seed")
# Origin sigil is an open ceremonial aperture with interwoven triangular seal.
for z in (7.0,9.0):
 ringxy(8,8,z,5.3,5.3,.78,1.0,1,N=22)
 ringxy(8,8,z,4.75,4.75,.22,.25,4,N=22,emit=8)
 for j in range(6):
  a=j*TAU/6;box(8+5.3*math.cos(a),8+5.3*math.sin(a),z,1.06,1.06,1.2,9,45,emit=5)
 for offset in (0,math.pi):
  pts=[(8+3.88*math.cos(offset+i*TAU/3+math.pi/2),8+3.88*math.sin(offset+i*TAU/3+math.pi/2)) for i in range(4)]
  path(pts,.33,.48,3,z)
orb_layers(8,8,8,1.36,14)
write("origin_sigil",(0x302149,0x7968b0,0xd3baeb,0xc5b9ff,0x8a72ee),True,"ritual sigil")
# Clockwork shard: broken gear quadrant with authentic teeth and cracked spokes.
for z in (7.45,8.55):
 ringxy(8,8,z,4.4,4.4,1.15,.88,1,-.15,math.pi*1.48,19)
 ringxy(8,8,z,3.50,3.50,.32,.4,3,-.15,math.pi*1.48,18)
 for j in range(10):
  a=-.12+j*.52
  box(8+5.08*math.cos(a),8+5.08*math.sin(a),z,1.22,1.46,.98,2,math.degrees(a)-90)
  if j%2==0:seg((8+2.2*math.cos(a),8+2.2*math.sin(a)),(8+3.7*math.cos(a),8+3.7*math.sin(a)),.41,.45,4,z,7)
box(8,8,8,2.3,2.3,2.40,9,45)
path([(5.2,6.1),(6.7,8.1),(6.2,10.0),(8,11.6)],.22,.30,4,9.11,9)
write("clockwork_shard",(0x4c3626,0xa78551,0xffd38a,0xa9e4ff,0x687e9b),True,"gear fragment")
# Collapsed star: small gravity-well core, hot accretion filaments from two planes.
orb_layers(8,8,8,2.85,14)
ringxy(8,8,8.3,5.5,2.45,.67,.80,5,N=24)
ringxy(8,8,9.1,5.03,2.18,.24,.28,4,N=24,emit=12)
ringxy(8,8,7.3,4.4,1.74,.32,.45,3,N=21,emit=6)
for y,rad in [(6.7,3.5),(7.5,4.7),(8.5,4.7),(9.3,3.5)]:
 ringxz(8,y,8,rad,.30,.34,4,18,9)
for s in (-1,1):crystal(8,8+s*4.2,8,.62,2.6,9,15,0)
write("collapsed_star",(0x180d23,0x8d4d44,0xffc071,0xffedc9,0xec794e),True,"collapsed star")
# Origin glass: fractured three-dimensional prismatic shards in an open cluster.
crystal(8,8,8,2.25,10.5,9,4,-17)
crystal(5.4,6.9,9.55,1.55,6.45,5,13,26)
crystal(11.2,8.8,7.0,1.55,7.7,9,15,34)
for x,y,z in [(4.65,11.2,8.2),(11.6,4.85,9.3),(8.7,13.2,6.5),(6.5,3.9,6.9)]:box(x,y,z,.85,1.48,1.1,9,45,"z",6)
write("origin_glass",(0x1a2a41,0x637eac,0xbde5ff,0xeae7ff,0x8765d9),True,"glass shards")
# Titan Writ: parchment roll with raised ink-like inscriptions and wax seal.
box(8,8,8,8.0,10.9,.85,7)
box(8,8,8,7.7,10.4,1.1,10)
for y in (2.80,13.20):
 box(8,y,8,8.7,1.75,2.05,7)
 box(8,y,8,9.0,1.25,2.38,10)
 for s in (-1,1):box(8+s*4.45,y,8,.69,1.72,1.72,2,45,"x")
for j in range(7):
 box(7.9+(j%2)*.30,11.4-j*.85,8.62,5.1-(j%3)*.64,.15,.18,6,0)
 box(7.9+(j%2)*.30,11.4-j*.85,7.38,5.1-(j%3)*.64,.15,.18,6,0)
for z in (8.95,7.05):
 ringxy(9.85,5.3,z,1.25,1.25,.57,.51,5,N=16)
 box(9.85,5.3,z,1.54,1.54,.65,5,45)
 box(9.85,5.3,z,0.68,0.68,.90,3,45,emit=2)
write("titan_writ",(0x765539,0xbca46d,0xf7e2a9,0xffeec8,0x9b4138),False,"scroll")
# Titan's Witness: ancient ocular talisman, bronze eyelids around a unique iris.
plate("wing",5.6,5)
glyph_line([(4.25,8),(5.65,9.55),(8,10.47),(10.35,9.55),(11.75,8),(10.35,6.45),(8,5.53),(5.65,6.45),(4.25,8)],.53,3)
glyph_ring(8,8,1.61,1.61,.64,5);glyph_dot(8,8,1.12,1.12,4,45,10);glyph_dot(8,8,.49,.74,14,0)
for s in (-1,1):
 glyph_line([(8+s*1.35,10.1),(8+s*2.1,11.6)],.34,2)
 glyph_line([(8+s*1.35,5.96),(8+s*2.1,4.4)],.34,2)
write("titans_witness",(0x412b24,0xa47b52,0xf4cd91,0xffedb9,0x6d9a99),True,"ocular talisman")
import sys
if '--models-only' in sys.argv:sys.exit(0)
# Original material pixels: grain, diagonal polish, crystalline internal
# fracture ridges and small embossed Greek key pattern. Only glow tiles animate.
for name,(p,animated) in palettes.items():
 pal=palette(p);kind=summ[name]["kind"];T=32 if kind=="emblem" else 48;W=T*4;FR=6 if animated else 1
 seed=int(hashlib.sha256(name.encode()).hexdigest()[:7],16)*.001
 rows=[]
 # Generate per-frame tile rows without external samples. Each tile is
 # actually fitted to a cuboid face, not a pasted generic icon.
 for frame in range(FR):
  for y in range(W):
   row=bytearray();v=(y%T)/(T-1)
   for x in range(W):
    tile=y//T*4+x//T;u=(x%T)/(T-1)
    warp=math.sin(u*13+v*9+seed)*math.cos(v*17-u*11)
    grain=.5+.5*math.sin(u*111+v*135+warp*14)
    polish=.5+.5*math.cos(u*9-v*25+warp)
    vein=(1-abs(math.sin(u*24+v*19+warp*4)))**10
    triangular=abs((u*3+v*2+warp*.14)%1-.5)*2
    pulse=.5+.5*math.sin(frame*TAU/FR+v*3+tile*.9)
    if tile in (4,13,15):t=.42+.23*polish+.10*grain+.19*pulse+.05*vein
    elif tile==9:t=.16+.35*triangular+.17*polish+.16*vein+.12*pulse
    elif tile==10:t=.30+.23*grain+.13*polish+.13*vein
    elif tile==14:t=.08+.13*polish+.12*grain
    elif tile in (0,6,8,12):t=.14+.29*polish+.16*grain+.15*vein
    else:
     edge=max(0,1-min(u,v,1-u,1-v)*16)
     t=.23+.36*polish+.12*grain+.13*vein+.15*edge
    row.extend((*blend(*pal[tile],min(1,t)),255))
   rows.append(bytes(row))
 png(TEX/(name+"_p97.png"),W,W*FR,rows);png(TEX/(name+"_p97_static.png"),W,W,rows[:W])
 if FR>1:(TEX/(name+"_p97.png.mcmeta")).write_text(json.dumps({"animation":{"width":W,"height":W,"frametime":3,"interpolate":True}})+"\n")
 summ[name].update({"atlas_width":W,"frames":FR})
 assert sum(len(x) for x in rows)==W*W*FR*4
 print(name,summ[name],flush=True)
(STAGE/"audit.json").write_text(json.dumps(summ,indent=2)+"\n")
print("PASS",len(summ),"original staged 3D models",sum(x["elements"] for x in summ.values()),"cuboids",flush=True)
