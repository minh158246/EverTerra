"""Independent staged 3-D regional relic models. Original ID/behavior untouched."""
import json,math,random,zlib,struct,hashlib
from pathlib import Path
stage=Path(__file__).resolve().parents[3]/"build/preview97-stage-regional"
root=stage/"src/main/resources/assets/everterra_next"
models=root/"models/item"; tex=root/"textures/item"; items=root/"items"
for p in [models,tex,items]:p.mkdir(parents=True,exist_ok=True)
TAU=math.tau
# Rich individual tile atlases: each physical material has engraved/noisy microstructure.
C={
 "jade":("0b392b","70c9a2","stone"),"jade_dark":("092a24","30765f","stone"),"jade_lite":("367d54","c2e8aa","stone"),
 "gold":("71471a","ffe1a1","metal"),"bronze":("462c1d","be8b50","metal"),"goldline":("aa7e32","fff1b0","rune"),
 "silver":("49727e","e7f7ff","metal"),"steel":("243640","8ba7bc","metal"),
 "ice":("1f649b","bceaff","crystal"),"whiteice":("91bbd0","f0ffff","crystal"),"cold":("162848","72a7f1","crystal"),
 "storm":("32234d","bd90ff","crystal"),"stormwire":("9c75ef","fff6dc","rune"),"lightning":("d69828","fff7a0","crystal"),
 "ash":("282f2c","879184","stone"),"cloud":("427787","e5faff","crystal"),"cloudrose":("786d91","f4dbfd","stone"),
 "pearl":("9cb7b6","fffbef","stone"),"shell":("365b6d","a6d7d7","shell"),"shellpink":("77536d","ecc9d3","shell"),
 "porcelain":("547b91","f9faff","shell"),"indigo":("243c6b","79adbf","rune"),"silk":("7c271d","dc6d4b","cloth"),
 "wood":("3b2d20","b28654","wood"),"coral":("874d48","f5bbb0","shell"),"dark":("1e2223","56625c","metal"),
 "copper":("683926","f0a86c","metal"),"oxide":("236c5c","7fc79a","stone")}
def rgb(x):return bytes.fromhex(x)
def mix(a,b,t):
 t=max(0,min(1,t));return tuple(round(x+(y-x)*t) for x,y in zip(a,b))
def png(path,w,h,px):
 def ch(t,d):return struct.pack(">I",len(d))+t+d+struct.pack(">I",zlib.crc32(t+d)&0xffffffff)
 raw=b"".join(b"\0"+px[y*w*4:(y+1)*w*4] for y in range(h))
 path.write_bytes(b"\x89PNG\r\n\x1a\n"+ch(b"IHDR",struct.pack(">2I5B",w,h,8,6,0,0,0))+ch(b"IDAT",zlib.compress(raw,9))+ch(b"IEND",b""))
class Model:
 def __init__(self,name,gui=(25,28,0),scale=.94):
  self.name=name;self.es=[];self.mats=[];self.gui=gui;self.scale=scale
 def uv(self,mat):
  if mat not in self.mats:self.mats.append(mat)
  i=self.mats.index(mat);x=(i%8)*2;y=(i//8)*2
  return [x+.02,y+.02,x+1.98,y+1.98]
 def box(self,a,b,mat,light=0,rotation=None,facets=None):
  assert all(-16<=x<=32 for x in (*a,*b)),(self.name,a,b)
  assert all(x<y for x,y in zip(a,b)),(self.name,a,b)
  o={"from":[round(x,5) for x in a],"to":[round(x,5) for x in b],"faces":{f:{"texture":"#atlas","uv":self.uv((facets or {}).get(f,mat))} for f in ["north","south","east","west","up","down"]}}
  if rotation:o["rotation"]=rotation
  if light:o.update(light_emission=light,shade=False)
  self.es.append(o)
 def cube(self,c,x,y,z,mat,light=0,rot=None):
  a=(c[0]-x/2,c[1]-y/2,c[2]-z/2);b=(c[0]+x/2,c[1]+y/2,c[2]+z/2)
  self.box(a,b,mat,light,rot)
 def rod(self,a,b,w,dep,mat,plane="xy",light=0):
  # All rods have a solid volumetric cross-section and arbitrary native rotation.
  c=tuple((x+y)/2 for x,y in zip(a,b));dx=b[0]-a[0];dy=b[1]-a[1];dz=b[2]-a[2]
  if plane=="xy": L=math.hypot(dx,dy);sz=(w,L+.025,dep);axis="z";ang=math.degrees(math.atan2(-dx,dy))
  elif plane=="xz": L=math.hypot(dx,dz);sz=(w,dep,L+.025);axis="y";ang=math.degrees(math.atan2(dx,dz))
  else: L=math.hypot(dy,dz);sz=(dep,L+.025,w);axis="x";ang=math.degrees(math.atan2(dz,dy))
  if L<.01:return
  self.cube(c,*sz,mat,light,{"origin":[round(x,5) for x in c],"axis":axis,"angle":round(ang,5),"rescale":False})
 def ring(self,c,r1,r2,w,depth,mat,plane="xy",n=24,light=0,start=0,end=TAU):
  def point(a):
   x,y,z=c
   if plane=="xy":return (x+r1*math.cos(a),y+r2*math.sin(a),z)
   if plane=="xz":return (x+r1*math.cos(a),y,z+r2*math.sin(a))
   return (x,y+r1*math.cos(a),z+r2*math.sin(a))
  for i in range(n):
   a=start+(end-start)*i/n;b=start+(end-start)*(i+1)/n
   self.rod(point(a),point(b),w,depth,mat,plane,light)
 def chain(self,points,w,dep,mat,plane="xy",light=0):
  for a,b in zip(points,points[1:]):self.rod(a,b,w,dep,mat,plane,light)
 def cabochon(self,c,rx,ry,rz,mat,shade,lite,light=0):
  # Tapered multi-layer oval with stepped beveled perimeter and curved surface.
  for i,(f,t) in enumerate([(.68,-.82),(.87,-.55),(1,-.20),(1,.20),(.87,.55),(.63,.82)]):
   z=c[2]+rz*t; d=rz*.42
   self.ring((c[0],c[1],z),rx*f,ry*f,.56,d,shade if i<2 else lite if i>3 else mat,n=24,light=light)
   self.cube((c[0],c[1],z),rx*f*1.88,ry*f*.92,d,mat,light)
   self.cube((c[0],c[1],z),rx*f*.94,ry*f*1.85,d,mat,light)
  self.cube((c[0],c[1],c[2]+rz*.97),rx*.65,ry*.6,.13,lite,light)
 def finish(self):
  # 512² per-object atlas, high detail 64² material tiles. Unique non-weapon asset.
  S=512;tile=64; pixels=bytearray(S*S*4);seed=int(hashlib.sha256(self.name.encode()).hexdigest()[:8],16)
  for i,mat in enumerate(self.mats):
   lo,hi,kind=C[mat];lo=rgb(lo);hi=rgb(hi)
   for y in range(tile):
    for x in range(tile):
     u=x/(tile-1);v=y/(tile-1);rng=random.Random(seed+i*999+x*17+y*113)
     vein=math.sin(u*18+math.sin(v*10+seed)*2.2+math.sin(v*31)*.4)
     if kind=="stone":t=.48+.20*vein+.10*math.sin(v*20+u*9)+.12*rng.random()
     elif kind=="metal":t=.37+.26*math.sin((u*.65+v*.35)*math.pi)+.16*rng.random()+.22*(x<3 or y<3)
     elif kind=="rune":
      line=(x%16 in (2,3) and y%16<13) or (y%16 in (2,3) and x%16>4) or abs((x%16)-(y%16))<1
      t=.2+.12*rng.random()+.68*line
     elif kind=="crystal":t=.35+.25*math.sin(u*25+v*5)+.20*math.sin(v*math.pi)+.22*(x%16 in (2,3))
     elif kind=="shell":t=.40+.26*math.sin(v*13+u*5)+.16*math.sin(u*math.pi)+.08*rng.random()
     elif kind=="cloth":t=.30+.30*(x%4==0)+.20*(y%5==0)+.09*rng.random()
     else:t=.30+.26*math.sin(u*30+math.sin(v*6))+ .20*rng.random()
     a=((i//8)*tile+y)*S+(i%8)*tile+x;pixels[4*a:4*a+4]=bytes((*mix(lo,hi,t),255))
  atlas=self.name+"_regional97";png(tex/(atlas+".png"),S,S,pixels)
  sc=self.scale
  def disp(rot,trans,scale):return {"rotation":list(rot),"translation":list(trans),"scale":[scale]*3}
  display={"gui":disp(self.gui,(0,0,0),sc),"firstperson_righthand":disp((20,-23,0),(0,2.3,1.1),.68),"firstperson_lefthand":disp((20,23,0),(0,2.3,1.1),.68),"thirdperson_righthand":disp((15,-35,0),(0,2.5,1),.60),"thirdperson_lefthand":disp((15,35,0),(0,2.5,1),.60),"ground":disp((0,0,0),(0,2.5,0),.42),"fixed":disp((4,15,0),(0,0,0),.80)}
  modelname=self.name+"_regional97"
  (models/(modelname+".json")).write_text(json.dumps({"ambientocclusion":True,"gui_light":"front","textures":{"atlas":"everterra_next:item/"+atlas,"particle":"everterra_next:item/"+atlas},"elements":self.es,"display":display},separators=(",",":")),encoding="utf-8")
  (items/(self.name+".json")).write_text(json.dumps({"model":{"type":"minecraft:model","model":"everterra_next:item/"+modelname}},separators=(",",":")),encoding="utf-8")
  return self.name,len(self.es),len(self.mats),len(pixels)
def pendant(name,thunder=False):
 m=Model(name,(12,18,0),.90)
 body="storm" if thunder else "jade";dark="dark" if thunder else "jade_dark";lite="lightning" if thunder else "jade_lite"
 # Thick amulet and open metal suspension, detailed front/back.
 m.cabochon((8,7.2,8),4.0,4.8,1.12,body,dark,lite,6 if thunder else 0)
 for z in (6.85,9.15):m.ring((8,7.2,z),4.16,4.96,.42,.36,"gold",n=28)
 m.ring((8,12.7,8),1.35,1.35,.44,.60,"bronze",n=14)
 for sign in [-1,1]:
  pts=[(8+sign*1.0,12.2,8),(8+sign*2.7,11.7,8),(8+sign*3.9,10.2,8),(8+sign*4.6,8.2,8),(8+sign*4.0,6.1,8),(8+sign*3,5,8)]
  m.chain(pts,.52,.65,"gold")
  for x,y,z in pts[2:]:
   m.cube((x,y,z),.48,.48,.9,"goldline")
  for z in (9.4,6.6):
   if thunder:
    path=[(8+sign*1.4,10.4,z),(8+sign*.35,8.6,z),(8+sign*1.45,8.3,z),(8-sign*.6,5.0,z)]
   else:
    path=[(8+sign*.6,10.3,z),(8+sign*1.7,9.5,z),(8+sign*2.0,8.0,z),(8+sign*.5,7.1,z),(8+sign*1.2,5,z)]
   m.chain(path,.32,.24,"lightning" if thunder else "goldline",light=12 if thunder else 0)
 for j in range(3):m.cube((8+(j-1)*1.15,1.8,8),.58,1.25,.6,"silk" if not thunder else "bronze")
 return m.finish()
def ring(name,frost=False):
 m=Model(name,(48,21,0),.95)
 r=4.4
 for y in (6.5,7.4,8.3):
  m.ring((8,y,8),r,r,.88,.88,"silver" if frost else "jade_dark",plane="xz",n=24)
 for y in (6.1,8.7):
  m.ring((8,y,8),r+.31,r+.31,.25,.34,"steel" if frost else "gold",plane="xz",n=24)
 # Raised crown stone and triangular/radiating prongs (distinct frost vs nephrite).
 m.cabochon((8,11.2,8),2.6,2.4,1.55,"ice" if frost else "jade","cold" if frost else "jade_dark","whiteice" if frost else "jade_lite",7 if frost else 0)
 for k in range(6 if frost else 4):
  a=k*TAU/(6 if frost else 4)
  p=(8+2.7*math.cos(a),11.2+1.9*math.sin(a),8)
  m.rod((p[0],p[1]-1.1,8),(p[0],p[1]+.8,8),.46,.75,"silver" if frost else "gold")
  if frost:m.rod((p[0],p[1],8),(p[0]+.55*math.cos(a),p[1]+.55*math.sin(a),8),.23,.72,"whiteice",light=9)
 return m.finish()
def bracelet():
 m=Model("jade_bracelet",(42,26,0))
 for y in (5.4,6.3,7.2,8.1,9.0,9.9,10.8):
  m.ring((8,y,8),5.35,5.35,.95,.78,"jade" if 6.3<y<9.9 else "gold",plane="xz",n=24)
 for i in range(12):
  a=i*TAU/12;cx=8+5.45*math.cos(a);cz=8+5.45*math.sin(a)
  m.cube((cx,8.1,cz),1.43,3.2,1.43,"jade_lite" if i%2 else "jade_dark")
  m.cube((cx,8.1,cz),.86,2.05,.86,"goldline")
 return m.finish()
def bowl():
 m=Model("jade_bowl",(37,28,0),.93)
 # Hollow tapered jade bowl with 7 thick, actual wall courses.
 m.cube((8,3.15,8),6.2,.85,6.2,"jade_dark")
 for j,r in enumerate([3.3,3.65,4.15,4.9,5.6,6.05,6.42]):
  y=3.55+j*.78;m.ring((8,y,8),r,r,.80,.83,"jade_dark" if j<2 else "jade",plane="xz",n=28)
 m.ring((8,8.67,8),6.47,6.47,.50,.40,"gold",plane="xz",n=32)
 m.ring((8,8.38,8),5.82,5.82,.28,.30,"jade_lite",plane="xz",n=32)
 for i in range(12):
  a=i*TAU/12;cx=8+5.37*math.cos(a);cz=8+5.37*math.sin(a)
  m.cube((cx,7.1,cz),.48,.76,.48,"goldline")
 return m.finish()
def stamp(name,variant):
 m=Model(name,(26,22,0),.93)
 mats=["jade","cloud","pearl","jade_dark"];core=mats[variant];trim=["gold","silver","gold","bronze"][variant]
 # Heavy engraved square stamp, pagoda/turtle/mountain/wave-shaped handles differentiate.
 for y,w,h in [(2.4,10.8,1),(3.3,12,1),(4.2,11.4,1),(5.1,9.7,.9)]:m.cube((8,y,8),w,h,w,core)
 m.cube((8,3.45,8),11.9,.42,11.9,trim)
 for s in [-1,1]:
  for z in [2.35,13.65]:
   m.chain([(3,3.7,z),(3,4.4,z),(6,4.4,z),(6,3.8,z),(8,3.8,z),(8,4.4,z),(11,4.4,z),(11,3.7,z)],.17,.20,"goldline")
  for x in [2.35,13.65]:
   m.chain([(x,3.7,3),(x,4.4,3),(x,4.4,6),(x,3.8,6),(x,3.8,8),(x,4.4,8),(x,4.4,11),(x,3.7,11)],.17,.20,"goldline","yz")
 if variant==0:
  # Penglai turtle/island: scalloped shell, four legs, head and miniature island peaks.
  for y,w,d in [(6.0,7,8),(6.9,8.5,9),(7.7,7.5,8),(8.4,5.8,6.5),(9.0,3.7,4.2)]:m.cube((8,y,8),w,.94,d,"jade_lite" if y>8 else core)
  m.cube((8,6.5,13),2.5,1.8,2.5,"jade_lite")
  for x in [-1,1]:
   for z in [-1,1]:m.cube((8+x*4.0,6.05,8+z*3.4),2.1,1.3,2.1,core)
  for x,z,h in [(7,8,3.7),(9.5,7,2.5),(8,10,2.0)]:
   for j in range(4):m.cube((x,9+j*h/4,z),2.8-j*.55,h/4+.1,2.7-j*.48,"jade_dark" if j<2 else "jade_lite")
 elif variant==1:
  # Fangzhang: stepped mountain and three-roofed gold pavilion.
  for x,z,h in [(5.5,7.5,6),(10.7,8.4,4),(8,10.3,3)]:
   for j in range(6):m.cube((x,5.6+j*h/6,z),4.2-j*.58,h/6+.13,3.8-j*.48,"cloud" if j<4 else "whiteice")
  for y,w in [(11.7,4.5),(12.5,3.3),(13.3,2.4)]:
   m.cube((5.5,y,7.5),w,.43,w,trim)
  m.cube((5.5,13.8,7.5),.9,.7,.9,"goldline")
 elif variant==2:
  # Yingzhou: cloud waves hugging a sunrise disk.
  for j in range(6):
   x=4.4+j*1.35;y=6.3+math.sin(j*.7)*1.4
   m.cube((x,y,8),1.55,2.0,4,"shell")
   m.ring((x,y+.5,8),1.3,1.4,.34,2,"cloud",n=10,start=0,end=math.pi*1.45)
  m.cabochon((8.6,10.5,8),2.7,2.7,.72,"gold","bronze","pearl")
 elif variant==3:
  # Kunlun: upright sculpted mythic beast/dragon handle rather than generic pillar.
  for j,(x,y,z,w) in enumerate([(8,6.3,8,5),(8.3,7.4,8,4.5),(7.7,8.5,8,3.8),(8.1,9.6,8,3.1),(8,10.6,8,2.8)]):m.cube((x,y,z),w,1.2,w,core)
  m.cube((8,11.7,8.6),3.4,2.0,3.8,"jade")
  m.cube((8,11.3,10.7),2.2,1,1.9,"jade_lite")
  for s in [-1,1]:
   m.chain([(8+s*.8,12.0,8),(8+s*1.4,13.1,8),(8+s*2.1,13.9,8)],.38,.65,"gold",light=0)
   m.cube((8+s*.85,11.9,10.1),.46,.48,.4,"goldline")
 return m.finish()
def rock(name,variant):
 m=Model(name,(23,26,0),.91)
 rnd=random.Random(97+variant)
 if variant==0:
  # Nephrite rough matrix with multiple green veined exposed faces.
  for x,y,z,w,h,d in [(8,6,8,8.8,4,7.2),(7.3,8.5,7.8,7.4,2.5,6.8),(9.1,10.1,8.5,5.8,1.7,5),(6.3,11.0,7.2,3.1,1.5,3.8)]:
   m.cube((x,y,z),w,h,d,"ash")
   m.cube((x+.35,y+.22,z-d*.45),w*.72,h*.72,.66,"jade")
  for i in range(12):
   x=4.4+rnd.random()*7.5;y=5.2+rnd.random()*5.9;z=4.05+rnd.random()
   m.cube((x,y,z),.35+rnd.random()*.7,.48+rnd.random()*.9,.43,"jade_lite")
 elif variant==1:
  m.cabochon((8,8,8),5.2,4.4,2.45,"jade","jade_dark","jade_lite")
  for s in [-1,1]:m.chain([(4.4,10.3,8+s*2.2),(6,11.0,8+s*2.3),(8.3,11.3,8+s*2.3)],.16,.16,"jade_lite")
 else:
  core="storm" if variant==2 else "cloud";edge="cold" if variant==2 else "cloudrose";lite="stormwire" if variant==2 else "pearl"
  # Faceted asymmetrical crystal cluster with taller stem and smaller side crystals.
  for x,z,h,rx in [(8,8,10.9,2.7),(4.7,7.4,6.9,1.7),(11.1,8.9,5.9,1.6),(7.8,11,4.5,1.5)]:
   for j in range(7):
    f=1 if j<4 else max(.20,1-(j-3)*.26);y=3.0+j*h/7
    m.cube((x+.11*j,y,z),rx*f*2,h/7+.11,rx*f*1.65,core,5 if variant==2 else 0)
    m.cube((x+.11*j,y,z-rx*f*.73),rx*f*.60,h/7+.03,.22,lite,11 if variant==2 else 0)
    if j<5:m.cube((x-rx*f*.84,y,z),.24,h/7+.03,rx*f*.9,edge)
  if variant==2:
   for p in [[(3,7,6),(4,9.2,6),(3.6,10.0,6),(5.4,12,6)],[(11,4.9,8),(12.9,6.5,8),(12.3,7.9,8),(13.5,10.0,8)]]:m.chain(p,.17,.37,"lightning",light=14)
 return m.finish()
def pearl():
 m=Model("tideward_pearl",(19,25,0),.93)
 m.cabochon((8,8.3,8),3.5,3.5,2.8,"pearl","shellpink","cloud",4)
 # Open clam shell cradles the huge iridescent pearl from below and behind.
 for j in range(6):
  y=3.2+j*.68;r=2.1+j*.77
  m.ring((8,y,8),r,r*.78,.72,.78,"shell" if j<4 else "shellpink",plane="xz",n=24,start=.10,end=TAU-.10)
 for i in range(9):
  a=math.pi*(i+.5)/9
  m.chain([(8+2.5*math.cos(a),4,8+2.1*math.sin(a)),(8+4.8*math.cos(a),6,8+3.6*math.sin(a))],.22,.34,"gold",plane="xy")
 m.ring((8,7.0,8),5.3,4.8,.38,.42,"gold",plane="xz",n=25)
 return m.finish()
def elixir():
 m=Model("longevity_elixir",(15,24,0),.95)
 # Broad porcelain-gourd vessel with jade upper shoulder and cinnabar silk ties.
 for j,(y,r,h) in enumerate([(2,2.6,.6),(2.65,3.4,.75),(3.45,4.1,.9),(4.4,4.5,1.1),(5.6,4.45,1.2),(6.8,3.7,1.2),(7.9,2.75,1.05),(8.9,2.15,.9),(9.8,2.7,.9),(10.65,3.1,.85),(11.45,2.55,.85),(12.3,1.6,.88),(13.1,1.2,.8)]):
  m.cube((8,y,8),r*1.52,h,r*1.52,"porcelain" if j<8 else "jade")
  m.ring((8,y,8),r,r,.6,h,"porcelain" if j<8 else "jade",plane="xz",n=24)
 for y,r in [(2.2,2.8),(8.3,2.48),(12.6,1.45),(13.5,1.4)]:m.ring((8,y,8),r,r,.35,.35,"gold",plane="xz",n=20)
 m.cube((8,14.0,8),2.5,.75,2.5,"wood")
 for z in (3.55,12.45):
  m.cube((8,5.6,z),3.1,3.1,.21,"indigo");m.ring((8,5.6,z+.03),1.85,1.85,.23,.25,"gold",n=16)
 for s in [-1,1]:
  m.chain([(8,12.6,8+s*1.5),(9.7,11.6,8+s*1.5),(10.5,10.7,8+s*1.5)],.38,.45,"silk")
 return m.finish()
def copper():
 m=Model("copper_concentrate",(23,24,0))
 rng=random.Random(937)
 for i in range(17):
  a=i*2.399963;r=1.0+3.1*rng.random();x=8+math.cos(a)*r;z=8+math.sin(a)*r;y=5.4+rng.random()*4.1
  m.cube((x,y,z),1.7+rng.random()*1.4,1.6+rng.random(),1.3+rng.random()*1.5,"copper" if i%3 else "oxide")
 return m.finish()
result=[pendant("jade_pendant"),pendant("thunder_pendant",True),ring("jade_ring"),ring("frostcore_ring",True),bracelet(),bowl(),stamp("jade_seal",3),rock("raw_nephrite",0),rock("polished_nephrite",1),rock("stormshard",2),rock("cloudjade_shard",3),pearl(),elixir(),stamp("penglai_seal",0),stamp("fangzhang_seal",1),stamp("yingzhou_seal",2),copper()]
# Validate all independently staged references, UV bounds, dimensions, uniqueness.
for name,n,mat,raw in result:
 item=json.loads((items/(name+".json")).read_text());model=item["model"]["model"].split(":")[1]
 d=json.loads((root/"models"/(model+".json")).read_text());assert len(d["elements"])==n and n>16
 for t in set(d["textures"].values()):
  path=root/"textures"/(t.split(":")[1]+".png");assert path.exists() and struct.unpack(">II",path.read_bytes()[16:24])==(512,512)
 for e in d["elements"]:
  assert all(-16<=i<=32 for i in e["from"]+e["to"])
  assert all(0<=i<=16 for f in e["faces"].values() for i in f["uv"])
assert len({hashlib.sha256(p.read_bytes()).hexdigest() for p in tex.glob("*.png")})==len(result)
(stage/"regional97-audit.json").write_text(json.dumps(result,indent=2),encoding="utf-8")
print("REGIONAL97 PASS",len(result),"distinct native 3D models and 512² atlases",sum(r[1] for r in result),"elements")
print(result)
