"""Original 1/8-block voxel sculpting: 5x5x10, NORTH front.
Inspired by Met/NAM classical deity attributes, not copied schematics.
Generates local cell-baked models, matching collision geometry, and miniature item models.
"""
import pathlib, json, math, random, zlib, struct
P=pathlib.Path(__file__).resolve().parents[2]
A=P/'src/main/resources/assets/everterra_next'
JAVA=P/'src/main/java/com/everterra/next/mining/OlympianStatueGeometry.java'
W,H,D=40,80,40
import reference_shapes as organic_shapes
import schematic_bake
MATS={
 'marble':(197,197,191),'white':(222,220,211),'ivory':(209,207,197),'fold':(162,161,154),'stone':(154,155,151),'stone_dark':(90,92,92),'stone_shadow':(122,123,120),'marble_high':(219,218,210),'marble_shadow':(175,175,168),'gold_muted':(178,152,85),
 'gold':(217,175,70),'gold_light':(224,204,143),'brass':(156,113,51),'dark':(56,53,56),
 'bronze':(137,129,110),'blue':(75,119,157),'teal':(67,133,131),'red':(145,55,47),
 'purple':(108,70,132),'green':(104,134,74),'flame':(242,123,35),'firelight':(255,209,84),
 'silver':(163,174,178),'black':(32,28,35),'pink':(190,135,143),'oak':(110,78,50),'void':(33,33,40),'stellar':(192,194,208),'cosmic':(64,64,79),'nebula':(94,93,112),'violet_glow':(147,91,229),
}
MAT=list(MATS)
IDS={v:i+1 for i,v in enumerate(MAT)}
def dump(p,v):
 p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(v,separators=(',',':'))+'\n',encoding='utf8')
def png(p,c,seed):
 rng=random.Random(seed); px=[]
 for y in range(16):
  row=[]
  for x in range(16):
   variation=rng.randint(-5,5)+int(3*math.sin(x*.71+y*.4))
   if seed in (0,1,2,3) and abs(math.sin(x*.42+y*.67+seed))<.105:variation-=10
   row.extend(max(0,min(255,v+variation)) for v in c)
  px.append(b'\x00'+bytes(row))
 def chunk(name,payload):
  return struct.pack('>I',len(payload))+name+payload+struct.pack('>I',zlib.crc32(name+payload)&0xffffffff)
 p.parent.mkdir(parents=True,exist_ok=True)
 p.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',16,16,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(px),9))+chunk(b'IEND',b''))
for i,(k,c) in enumerate(MATS.items()):png(A/'textures/block/olympian'/f'{k}.png',c,i)

class Sculpt:
 def __init__(self):self.a=bytearray(W*H*D)
 def set(self,x,y,z,mat):
  if not(-20<=x<20 and 0<=y<80 and -20<=z<20):raise ValueError((x,y,z,mat))
  self.a[(y*D+z+20)*W+x+20]=IDS[mat]
 def get(self,x,y,z):
  if -20<=x<20 and 0<=y<80 and -20<=z<20:return self.a[(y*D+z+20)*W+x+20]
  return 0
 def box(self,x1,y1,z1,x2,y2,z2,mat):
  assert all(isinstance(v,int) for v in (x1,y1,z1,x2,y2,z2))
  for y in range(y1,y2):
   for z in range(z1,z2):
    for x in range(x1,x2):self.set(x,y,z,mat)
 def ell(self,x,y,z,rx,ry,rz,mat):
  for yy in range(max(0,math.floor(y-ry)),min(80,math.ceil(y+ry))):
   for zz in range(max(-20,math.floor(z-rz)),min(20,math.ceil(z+rz))):
    for xx in range(max(-20,math.floor(x-rx)),min(20,math.ceil(x+rx))):
     if ((xx+.5-x)/rx)**2+((yy+.5-y)/ry)**2+((zz+.5-z)/rz)**2<=1:self.set(xx,yy,zz,mat)
 def limb(self,a,b,r,mat):
  n=max(1,math.ceil(math.dist(a,b)))
  for i in range(n+1):
   t=i/n;xyz=tuple(a[j]*(1-t)+b[j]*t for j in range(3))
   rx,ry,rz=r if isinstance(r,tuple) else (r,r,r)
   self.ell(*xyz,rx,ry,rz,mat)
 def rod(self,a,b,width,mat):self.limb(a,b,width,mat)
 def disk(self,c,rx,ry,rz,mat):self.ell(*c,rx,ry,rz,mat)
 def robe(self,y1,y2,lower,upper,depth,cloth,trim):
  for y in range(y1,y2):
   t=(y-y1)/(y2-y1);width=lower*(1-t)+upper*t
   self.ell(0,y+.5,.6,width,.65,depth,cloth)
  # staggered folded ridges appear as actual relief on the front and sides
  for x in range(-int(lower)+2,int(lower)-1,3):
   a=x*.9;b=x*.55
   self.limb((a,y1+2,-depth+1),(b,y2-2,-depth+2),(.9,1.5,.8),trim)
  self.ell(0,y1+1,.6,lower,1.2,depth,trim)
 def face(self,skin='ivory',hair='marble',beard=False,veil=None):
  self.ell(0,60,0,3.3,3.7,3.3,skin)
  self.ell(0,68,-.5,5.3,7.2,4.8,skin)
  self.ell(-5,67,0,1.1,2.3,1.6,skin);self.ell(5,67,0,1.1,2.3,1.6,skin)
  self.ell(0,68,-4.4,4.8,1.5,1.2,skin)
  self.box(-4,69,-6,-1,70,-4,'fold');self.box(1,69,-6,4,70,-4,'fold')
  self.box(-3,68,-6,-1,69,-5,'dark');self.box(1,68,-6,3,69,-5,'dark')
  self.ell(0,66.7,-5.3,1.05,2.0,1.6,skin)
  self.box(-2,64,-6,2,65,-5,'fold')
  self.ell(0,72,1,5.8,4.0,4.7,hair)
  for x in (-4,-2,0,2,4):
   self.ell(x,73.5,-2.6,1.7,2.0,1.8,hair)
  if beard:
   self.ell(0,63,-3.2,4.7,4.5,2.9,hair)
   for x in (-3,-1,1,3):
    self.limb((x,65,-5),(x*.58,60+abs(x)*.35,-4.3),(.9,1.2,.7),'fold')
   self.ell(-2,65.6,-5.5,2,1.0,1.1,hair);self.ell(2,65.6,-5.5,2,1.0,1.1,hair)
  if veil:
   self.ell(0,73,1,6.1,3.7,5.3,veil)
   self.limb((-5,71,0),(-6,57,2),(1.4,2.0,2.3),veil);self.limb((5,71,0),(6,57,2),(1.4,2,2.3),veil)
 def arm(self,a,b,c,mat,wrap=None):
  self.limb(a,b,(2.6,3,2.5),wrap or mat)
  self.limb(b,c,(2,2.7,1.9),mat)
  self.ell(*c,2.0,2.2,2.1,mat)
 def torso(self,skin,cloth,style='tunic',trim='gold'):
  self.ell(0,39,0,7.5,6,4.8,cloth)
  self.ell(0,49,0,8.5,11.2,4.8,skin if style=='nude' else cloth)
  self.ell(0,56,0,10.0,4.8,4.6,skin if style in ('nude','half') else cloth)
  if style=='half':
   self.ell(-4,49,-1,6,10,5,cloth);self.limb((-8,57,-3),(6,40,-3),(1.5,2.0,1.3),trim)
  elif style=='nude':
   for x in (-4,4):self.ell(x,52,-3,4,3.7,2.1,skin)
   self.ell(0,46,-4,3.3,6,1.3,skin)
   self.limb((-8,58,-3),(5,36,-3),(1.3,2,1.0),cloth)
  else:
   self.limb((-6,55,-4),(6,39,-4),(1.05,2.0,.8),trim)
   self.limb((6,55,-4),(2,43,-4),(1,2,.6),cloth)
  self.ell(0,39,-.5,7.9,1.6,5.0,trim)
  self.ell(0,39,-5.4,2,2,.8,'gold_light')
 def base(self,trim):
  self.box(-16,0,-10,16,2,10,'fold')
  self.box(-15,2,-9,15,3,9,'marble')
  self.box(-14,3,-8,14,5,8,'white')
  self.box(-13,5,-7,13,6,7,trim)
  self.box(-11,3,-11,11,5,-8,'marble')
  for x in (-10,-5,0,5,10):self.box(x-1,3,-11,x+1,4,-10,'gold')
 def legs(self,skin,cloth,long=False,trim='fold'):
  if long:self.robe(9,40,10.8,6.8,4.8,cloth,trim)
  else:
   self.robe(27,40,8.4,7.0,4.5,cloth,trim)
   self.limb((-4.5,11,0),(-4.5,29,1),(2.6,3.3,2.7),skin)
   self.limb((4.5,11,-1),(5,29,-.4),(2.5,3.8,2.5),skin)
   self.ell(-4.5,20,-1,2.7,4.4,2.6,skin);self.ell(5,20,-1,2.7,4.2,2.6,skin)
  self.ell(-5,8,-2,4,2.3,5,'marble');self.ell(5,8,-3,4,2.4,5,'marble')
 def wreath(self,mat='gold'):
  for i in range(16):
   a=i*math.tau/16;x=5.3*math.sin(a);z=5.1*math.cos(a)
   self.ell(x,72.8,z,1.25,1.2,1.05,mat)
 def crown(self):
  self.ell(0,73.5,0,6.0,1.3,5.2,'gold')
  for x,y in [(-4,75),(-2,76),(0,77),(2,76),(4,75)]:
   self.ell(x,y,-3.6,1.5,1.7,1.3,'gold_light')
  self.ell(0,75,-5,1.2,1.2,.8,'blue')
 def helmet(self,crest='red'):
  self.ell(0,72.5,0,5.9,4.1,5.2,'bronze')
  self.ell(0,74.6,0,5.4,2.5,4.8,'gold')
  self.limb((-5,72,0),(-5,64,-1),(1.2,1.8,2.0),'gold')
  self.limb((5,72,0),(5,64,-1),(1.2,1.8,2.0),'gold')
  self.ell(0,77.3,1,2.0,2.7,5.4,crest)
  self.ell(0,76.7,4,1.6,2.4,3.0,crest)
 def spear(self,x=16,z=-2,mat='gold'):
  self.box(x-1,8,z-1,x+1,75,z+1,'oak')
  self.ell(x,75,z,2.5,3.8,1.6,mat)
  self.ell(x,72,z,1.6,1,1.6,'gold_light')
 def shield(self,x=12,y=39,mat='bronze',medusa=False):
  self.disk((x,y,-7.6),7.3,9.7,2.0,'gold')
  self.disk((x,y,-9),6.3,8.5,1.8,mat)
  self.disk((x,y,-10.1),2.5,3,1.1,'gold_light')
  if medusa:
   self.ell(x,y,-10.8,1.5,1.9,.9,'marble')
   for sign in (-1,1):
    self.limb((x+sign*1,y+1,-10.9),(x+sign*3,y+3,-10.4),.8,'gold_light')
    self.limb((x+sign*1,y-1,-10.9),(x+sign*3,y-2,-10.4),.8,'gold_light')

def build(g):
 s=Sculpt()
 if g=='cronus':
  # Titan king before the Olympians: heavy weathered stone, bronze drapery,
  # a long crooked ceremonial sickle, older beard and brow.
  s.base('bronze');s.legs('marble','bronze',True,'brass')
  s.torso('marble','bronze','half','brass')
  s.face('marble','fold',True)
  s.ell(0,74,1,6,3.7,4.8,'bronze');s.wreath('brass')
  s.arm((-9,56,0),(-14,49,-2),(-16,44,-3),'marble','bronze')
  s.arm((9,56,0),(14,45,-1),(11,36,-3),'marble','bronze')
  s.box(-17,8,-4,-15,70,-2,'oak')
  for i in range(25):
   a=-.25+i*(math.pi*1.12)/24
   # crook arches over the head, curving toward the body.
   x=-12-4.8*math.cos(a);y=70+7.7*math.sin(a)
   s.ell(x,y,-3,1.45-0.55*i/25,1.35,1.15,'silver')
  s.box(-16,69,-4,-14,72,-2,'gold')
  s.ell(0,53,-4,5.6,4.5,1.6,'brass');s.ell(0,53,-5.5,2.5,2.6,1,'bronze')
  return s
 if g=='chaos':
  # Primordial void, not another human Olympian. Carved faceless monumental
  # core within a twisting astral mantle, star flecks, concentric broken rings.
  s.box(-16,0,-10,16,2,10,'void');s.box(-15,2,-9,15,4,9,'cosmic')
  s.box(-13,4,-7,13,6,7,'void')
  for y in range(6,67):
   t=(y-6)/61;radius=8+3*math.sin(t*math.pi)+2*math.sin(t*math.tau)
   s.ell(0,y+.5,1,radius,.64,4.6+1.4*math.sin(t*math.pi),'void')
  for j in range(4):
   phase=j*math.tau/4
   for y in range(8,72):
    a=phase+y*.10;x=(10+1.2*math.sin(y*.17))*math.sin(a);z=6.8*math.cos(a)
    s.ell(x,y,z,1.7,2,1.3,'cosmic' if j%2 else 'nebula')
  # Raised dark hood around an empty-looking midnight face.
  s.ell(0,68,.6,8.3,8,5.8,'black');s.ell(0,67,-3.8,5.8,6,2.4,'void')
  # Cosmic aperture with spiral, no ordinary eyes or face.
  for i in range(40):
   a=i*.34;r=5.0-i*.099;s.ell(r*math.cos(a),67+r*math.sin(a),-6.0,1.0,1.0,.9,'nebula')
  s.ell(0,67,-7,1.5,1.5,.8,'stellar')
  for j in range(2):
   for i in range(28):
    a=i*math.tau/28+j*.12;x=(14-j*3)*math.sin(a);y=68+(10-j*2)*math.cos(a);z=1+j*.5
    if a<.24 or 1.8<a<2.2:continue
    s.ell(x,y,z,1.2,1.1,1.1,'silver' if j else 'cosmic')
  for x,y,z in [(-7,24,-3),(-3,38,-5),(6,45,-4),(4,54,-5),(-5,61,-4),(-2,18,-4),(3,31,-5)]:
   s.ell(x,y,z,.8,.8,.6,'stellar')
  return s
 skin='ivory';cloth={'zeus':'white','poseidon':'teal','hades':'dark','athena':'marble','apollo':'ivory','hermes':'blue','hera':'purple','hestia':'white','ares':'red','artemis':'green','hephaestus':'bronze','aphrodite':'pink','demeter':'green','dionysus':'purple'}[g]
 female=g in ('athena','hera','hestia','artemis','aphrodite','demeter')
 long=female or g in ('hades','zeus')
 trim={'poseidon':'blue','hades':'black','hera':'gold_light','hestia':'brass','demeter':'gold','athena':'gold','ares':'gold','hephaestus':'dark','aphrodite':'marble','dionysus':'gold','artemis':'silver'}.get(g,'fold')
 s.base('gold' if g in ('zeus','hera','athena','apollo') else 'bronze' if g=='hades' else 'marble')
 s.legs(skin,cloth,long,trim)
 s.torso(skin,cloth,'tunic' if female or g in ('hades','ares','hephaestus') else 'half' if g in ('zeus','poseidon','hermes') else 'nude',trim)
 s.face(skin,'marble' if g in ('zeus','poseidon','hades','hephaestus','dionysus') else 'gold_light' if g in ('apollo','aphrodite') else 'marble',g in ('zeus','poseidon','hades','hephaestus','dionysus'),cloth if g in ('hera','hestia','demeter') else None)
 if g=='zeus':
  s.arm((-9,56,0),(-13,47,-1),(-10,39,-3),skin,cloth)
  s.arm((9,56,0),(12,52,-2),(14,62,-3),skin)
  # jagged lightning: broad zigzag, distinct from a rod
  for a,b in [((13,60,-3),(17,67,-3)),((17,67,-3),(12,67,-3)),((12,67,-3),(18,78,-3)),((18,78,-3),(15,70,-3))]:s.limb(a,b,1.4,'gold_light')
  s.wreath()
 elif g=='poseidon':
  s.arm((-9,56,0),(-13,46,-2),(-16,43,-3),skin)
  s.arm((9,56,0),(13,47,1),(11,37,-2),skin)
  s.box(-17,9,-3,-15,73,-1,'gold')
  s.box(-20,69,-3,-12,71,-1,'gold')
  for x in (-19,-16,-13):
   s.box(x,70,-3,x+1,77,-1,'gold_light')
   s.ell(x+.5,77,-2,.9,1.8,.9,'gold_light')
  s.wreath('teal')
 elif g=='hades':
  s.ell(0,46,4,9.8,17,3.6,'black')
  s.arm((-9,56,0),(-13,46,-1),(-12,39,-3),skin,'dark')
  s.arm((9,56,0),(12,49,-1),(16,46,-2),skin,'dark')
  s.box(15,8,-3,17,73,-1,'black')
  s.box(13,69,-3,19,71,-1,'silver')
  for x in (13,18):s.box(x,70,-3,x+1,77,-1,'silver')
  s.ell(0,73,1,6.3,4.3,5.4,'black')
  s.box(-6,67,-3,-4,73,2,'silver');s.box(4,67,-3,6,73,2,'silver')
 elif g=='athena':
  s.arm((-9,56,0),(-13,48,-1),(-16,44,-2),skin,cloth)
  s.arm((9,56,0),(13,48,-3),(12,42,-6),skin,cloth)
  s.helmet();s.spear(-17);s.shield(11,39,'bronze',True)
  s.ell(0,53,-4,4,3.3,2.0,'gold');s.ell(0,53,-5.6,2.3,2.3,.9,'marble')
 elif g=='apollo':
  s.arm((-9,56,0),(-12,48,-3),(-7,42,-6),skin)
  s.arm((9,56,0),(13,49,-3),(7,48,-7),skin)
  # golden lyre between two curved horns; silver strings
  s.ell(1,41,-7,5.0,4.0,2,'gold')
  for sign in (-1,1):
   s.limb((1+sign*4,43,-7),(1+sign*6,49,-7),1.1,'gold')
   s.limb((1+sign*6,49,-7),(1+sign*4,55,-7),1.1,'gold')
  s.box(-4,54,-8,7,56,-6,'gold')
  for x in range(-3,6,2):s.box(x,42,-9,x+1,54,-8,'silver')
  s.wreath('gold_light')
  for i in range(8):
   a=i*math.tau/8;x=math.sin(a);y=math.cos(a)
   s.limb((x*5.7,69+y*5.7,4),(x*8.7,69+y*8.7,4),.9,'gold')
 elif g=='hermes':
  s.arm((-9,56,0),(-13,48,-1),(-16,45,-2),skin)
  s.arm((9,56,0),(13,47,-2),(9,39,-3),skin)
  s.ell(0,73,1,7,2,5.3,'gold')
  for sign in (-1,1):
   for i in range(3):s.limb((sign*5,73+i,2),(sign*(8+i),77-i,3),(1.0,1.0,1.2),'white')
   s.limb((sign*7,10,1),(sign*11,14,4),(1.1,1,1),'white')
   s.limb((sign*7,11,2),(sign*12,12,4),(1.1,1,1),'white')
  s.box(-17,10,-3,-15,75,-1,'gold')
  for off in (0,math.pi):
   for i in range(18):
    y=52+i*1.17;x=-16+2.4*math.sin(i*.55+off);z=-2+1.8*math.cos(i*.55+off);s.ell(x,y,z,.9,1.3,.9,'silver')
  s.limb((-16,73,-2),(-19,77,-3),1.0,'white');s.limb((-16,73,-2),(-13,77,-3),1.0,'white')
 elif g=='hera':
  s.arm((-9,55,0),(-13,47,-1),(-16,44,-2),skin,cloth)
  s.arm((9,55,0),(12,47,-3),(8,42,-5),skin,cloth)
  s.crown();s.box(-17,8,-3,-15,74,-1,'gold');s.ell(-16,75,-2,2.8,3.5,2.5,'gold_light')
  for i in range(7):
   a=-1.0+i*.33;x=12+5*math.sin(a);y=14+8*math.cos(a)
   s.limb((12,14,2),(x,y,3),1.3,'teal');s.ell(x,y,2,1.4,1.5,.8,'green')
   s.ell(x,y,1.2,.8,.8,.5,'blue')
 elif g=='hestia':
  s.arm((-9,55,0),(-12,46,-3),(-5,43,-7),skin,cloth)
  s.arm((9,55,0),(12,46,-3),(5,43,-7),skin,cloth)
  s.ell(0,42,-7,6.4,2.8,3.5,'bronze')
  s.ell(0,44,-7,6.1,1.5,3.5,'gold')
  for x,y,z,rx,ry,rz in [(0,48,-7,2,5,2.5),(-2,46,-7,2,3,1.9),(2,47,-7,1.7,4,2),(0,52,-7,1,3,1.3)]:s.ell(x,y,z,rx,ry,rz,'flame')
  s.ell(0,47,-8,1.3,3.0,1.2,'firelight')
  s.wreath('gold')
 elif g=='ares':
  s.arm((-9,56,0),(-13,49,-1),(-16,46,-2),skin,cloth)
  s.arm((9,56,0),(13,48,-3),(12,40,-6),skin,cloth)
  s.helmet('red');s.spear(-17,-2,'silver');s.shield(11,39,'red')
  s.ell(0,51,-4,6,6,1.7,'bronze')
 elif g=='artemis':
  s.arm((-9,56,0),(-14,50,-3),(-15,49,-6),skin)
  s.arm((9,56,0),(13,46,-1),(10,39,-3),skin)
  for i in range(25):
   a=-math.pi/2+i*math.pi/24;x=-14+5*math.cos(a);y=48+14*math.sin(a);s.ell(x,y,-7,.9,1.5,1.0,'gold')
  s.box(-15,34,-8,-14,63,-7,'silver')
  for x,y in [(-2,77),(0,75),(2,77)]:s.ell(x,y,-4,1.3,2,1,'silver')
  s.ell(5,52,4,2.5,9,2.7,'oak')
 elif g=='hephaestus':
  s.arm((-9,56,0),(-13,46,-2),(-15,41,-3),skin,cloth)
  s.arm((9,56,0),(12,52,-2),(15,60,-4),skin)
  s.limb((15,53,-4),(15,73,-4),1.0,'oak')
  s.box(9,70,-7,19,76,-1,'silver')
  s.ell(0,72,1,5.9,3,5,'bronze')
  s.box(-18,6,-7,-9,8,4,'dark');s.box(-16,8,-5,-11,13,2,'silver');s.box(-19,13,-7,-8,16,4,'silver')
 elif g=='aphrodite':
  s.arm((-9,56,0),(-13,50,-2),(-10,44,-5),skin)
  s.arm((9,55,0),(13,45,-2),(9,39,-4),skin)
  s.wreath('gold_light')
  # fan-shaped scallop shell behind pedestal, pale stone relief
  for i in range(11):
   a=-1.3+i*.26;x=17*math.sin(a);y=10+18*math.cos(a)
   s.limb((0,8,6),(x,y,7),(1.5,1.5,1.3),'pink')
   s.limb((0,9,5),(x,y,5.8),(.7,1,.7),'ivory')
 elif g=='demeter':
  s.arm((-9,55,0),(-13,45,-1),(-16,42,-2),skin,cloth)
  s.arm((9,55,0),(12,44,-3),(8,40,-5),skin,cloth)
  for j in range(3):
   x=-17+j*2;s.box(x,8,-3,x+1,69-j*2,-2,'oak')
   for i in range(5):
    y=60+i*2-j*2;s.ell(x-1,y,-2,.9,1.5,1.0,'gold_light');s.ell(x+1,y+1,-2,.9,1.5,1.0,'gold')
  s.wreath('gold')
 elif g=='dionysus':
  s.arm((-9,56,0),(-13,48,-1),(-16,44,-2),skin)
  s.arm((9,56,0),(13,47,-3),(12,43,-6),skin)
  s.box(-17,8,-3,-15,73,-1,'oak');s.ell(-16,75,-2,3,4,3,'green')
  s.ell(12,43,-6,4,3.5,3,'gold');s.ell(12,46,-6,4.5,1.5,3.6,'purple')
  for i in range(8):
   a=i*math.tau/8;s.ell(5.3*math.sin(a),73,5.3*math.cos(a),1.5,1.7,1.5,'green')
   s.ell(5.2*math.sin(a),71.3,5.2*math.cos(a),.85,1.15,.85,'purple')
 return s

# Greedy, non-overlapping cuboids per cell. Coordinates in native model units (2/model voxel).
def merge(s,x0,y0,z0,w,h,d):
 a=bytearray(s.get(x+x0,y+y0,z+z0) for y in range(h) for z in range(d) for x in range(w));res=[]
 def i(x,y,z):return (y*d+z)*w+x
 for y in range(h):
  for z in range(d):
   for x in range(w):
    mat=a[i(x,y,z)]
    if not mat:continue
    xe=x+1;ze=z+1;ye=y+1
    while xe<w and a[i(xe,y,z)]==mat:xe+=1
    while ze<d and all(a[i(xx,y,ze)]==mat for xx in range(x,xe)):ze+=1
    while ye<h and all(a[i(xx,ye,zz)]==mat for zz in range(z,ze) for xx in range(x,xe)):ye+=1
    for yy in range(y,ye):
     for zz in range(z,ze):
      for xx in range(x,xe):a[i(xx,yy,zz)]=0
    res.append((x,y,z,xe,ye,ze,mat))
 return res
def model(boxes,f=lambda v:v*2):
 faces=('north','east','south','west','up','down')
 return {'ambientocclusion':False,'textures':{'particle':'everterra_next:block/olympian/marble',**{m:'everterra_next:block/olympian/'+m for m in MAT}},'elements':[{'from':[f(b[0]),f(b[1]),f(b[2])],'to':[f(b[3]),f(b[4]),f(b[5])],'faces':{side:{'texture':'#'+MAT[b[6]-1]} for side in faces}} for b in boxes]}
gods=['zeus','poseidon','hades','athena','apollo','hermes','hera','hestia','ares','artemis','hephaestus','aphrodite','demeter','dionysus','chaos','cronus','ananke']
java=['package com.everterra.next.mining;','','/** Generated with tools/olympian/generate-statues.py. Coordinates in 1/16 block units. */','final class OlympianStatueGeometry {',' static int[][][] boxes(OlympianStatues.God god){return switch(god){']
java.extend('  case '+g.upper()+' -> '+g+'();' for g in gods)
java.append(' };}')
refs={}
dump(A/'models/block/olympian/empty.json',model([]))
for g in gods:
 if g in schematic_bake.BAKED_GODS:
  parts,manifest=schematic_bake.bake(g,A);java.extend(schematic_bake.java_methods(g,parts));refs[g]=manifest;print(g,manifest,flush=True);continue
 s=organic_shapes.build(Sculpt,g);parts=[None]*250;variants={};used=0;total=0
 # Verify occupied voxels are inside the promised dimensions.
 nonzero=sum(v!=0 for v in s.a);recovered=0
 for y in range(10):
  for z in range(5):
   for x in range(5):
    part=y*15+(z-1)*5+x if 1<=z<=3 else 150+y*10+(5 if z==4 else 0)+x
    boxes=merge(s,x*8-20,y*8,z*8-20,8,8,8)
    if boxes:
     used+=1;total+=len(boxes)
     recovered+=sum((b[3]-b[0])*(b[4]-b[1])*(b[5]-b[2]) for b in boxes)
     name=f'block/olympian/{g}_{part:03d}'
     dump(A/'models'/f'{name}.json',model(boxes))
    else:name='block/olympian/empty'
    parts[part]=boxes
    for k,d in enumerate(('north','east','south','west')):
     variants[f'facing={d},part={part}']={'model':'everterra_next:'+name,**({'y':k*90} if k else {})}
 assert recovered==nonzero,(g,recovered,nonzero)
 assert parts[7] and any(parts[135:150]+parts[240:]),(g,'anchor/top')
 dump(A/'blockstates'/f'statue_{g}.json',{'variants':variants})
 # Miniature true 3D model, using the same original sculpture mesh with global merge.
 boxes=merge(s,-20,0,-20,W,H,D)
 miniature=model([])
 for b in boxes:
  # 80 voxels -> 14 model units; centered on X and Z, bottom at 1.
  scale=.175
  start=[round(8+(b[0]-20)*scale,3),round(1+b[1]*scale,3),round(8+(b[2]-20)*scale,3)]
  end=[round(8+(b[3]-20)*scale,3),round(1+b[4]*scale,3),round(8+(b[5]-20)*scale,3)]
  miniature['elements'].append({'from':start,'to':end,'faces':{face:{'texture':'#'+MAT[b[6]-1]} for face in ('north','east','south','west','up','down')}})
 miniature['display']={'gui':{'rotation':[14,32,0],'translation':[0,0,0],'scale':[.95,.95,.95]},'ground':{'translation':[0,2,0],'scale':[.5,.5,.5]},'fixed':{'rotation':[0,180,0],'scale':[.9,.9,.9]},'thirdperson_righthand':{'rotation':[0,0,0],'translation':[0,2.5,0],'scale':[.65,.65,.65]},'firstperson_righthand':{'rotation':[0,25,0],'translation':[1,1,1],'scale':[.68,.68,.68]}}
 dump(A/'models/item'/f'statue_{g}.json',miniature)
 dump(A/'items'/f'statue_{g}.json',{'model':{'type':'minecraft:model','model':f'everterra_next:item/statue_{g}'}})
 # Keep methods small: Java 150 cells per god, each cell one cuboid array.
 java.append(f' private static int[][][] {g}(){{var a=new int[250][][];'+''.join(f'{g}_{i}(a);' for i in range(10))+'return a;}')
 for group in range(10):
  java.append(f' private static void {g}_{group}(int[][][] a){{')
  for i in range(group*25,(group+1)*25):
   boxes=parts[i];java.append('  a['+str(i)+']=new int[][]{'+','.join('{'+','.join(str(v*2) for v in b[:6])+'}' for b in boxes)+'};')
  java.append(' }')
 refs[g]={'occupied_cells':used,'model_cuboids':total,'item_cuboids':len(miniature['elements']),'filled_voxels':nonzero}
 print(g,'cells',used,'boxes',total,'voxel volume',nonzero)
java.append('}')
JAVA.write_text('\n'.join(java)+'\n',encoding='utf8')
dump(P/'tools/olympian/statue-manifest.json',refs)
