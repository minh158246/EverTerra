"""Hand-constructed pixel sprites and low-poly Minecraft-native Legendary Fenrir gear.
The boss mesh, animations, combat, sounds, and loot recipes are deliberately untouched."""
from pathlib import Path
from math import sin,cos,pi,hypot
import struct,zlib,json,sys
root=Path(sys.argv[1])/'assets/fenrir'
def target(n):
 p=root/n;p.parent.mkdir(parents=True,exist_ok=True);return p
def write(n,d):target(n).write_text(json.dumps(d,ensure_ascii=False,separators=(',',':')),encoding='utf8')
def rgba(c):
 if c is None:return (0,0,0,0)
 return tuple(bytes.fromhex(c.lstrip('#')))+(255,)
def png(n,w,h,pix):
 def ch(k,b):return struct.pack('>I',len(b))+k+b+struct.pack('>I',zlib.crc32(k+b))
 raw=b''.join(b'\0'+b''.join(bytes(pix(x,y)) for x in range(w)) for y in range(h))
 target(n).write_bytes(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',w,h,8,6,0,0,0))+ch(b'IDAT',zlib.compress(raw))+ch(b'IEND',b''))
class Art:
 def __init__(self):self.p=[[rgba(None) for _ in range(64)] for _ in range(64)]
 def polygon(self,pts,c):
  r=rgba(c)
  for y in range(max(0,int(min(p[1] for p in pts))),min(64,int(max(p[1] for p in pts))+1)):
   for x in range(max(0,int(min(p[0] for p in pts))),min(64,int(max(p[0] for p in pts))+1)):
    inside=False
    for a,b in zip(pts,pts[1:]+pts[:1]):
     if (a[1]>y+.5)!=(b[1]>y+.5) and x+.5<(b[0]-a[0])*(y+.5-a[1])/(b[1]-a[1])+a[0]:inside=not inside
    if inside:self.p[y][x]=r
 def line(self,pts,c,width=1):
  r=rgba(c)
  for a,b in zip(pts,pts[1:]):
   dx,dy=b[0]-a[0],b[1]-a[1];n=max(1,int(max(abs(dx),abs(dy))*2))
   for i in range(n+1):
    x=round(a[0]+dx*i/n);y=round(a[1]+dy*i/n)
    for xx in range(x-width//2,x+(width+1)//2):
     for yy in range(y-width//2,y+(width+1)//2):
      if 0<=xx<64 and 0<=yy<64:self.p[yy][xx]=r
 def ellipse(self,x,y,rx,ry,c):
  self.polygon([(x+rx*cos(i*pi/8),y+ry*sin(i*pi/8)) for i in range(16)],c)
 def save(self,n):png('textures/item/'+n+'.png',64,64,lambda x,y:self.p[y][x])
O='15151d';D='28252e';M='474653';S='7b7d86';H='bbc0bd';I='f1ead1';B='b78a4c';G='d9b773';L='f2d9a0';R='8b242e';E='df4341';F='ff9871'
def poly(a,c,*pts):a.polygon(list(pts),c)
def line(a,c,width,*pts):a.line(list(pts),c,width)
def fang():
 a=Art()
 poly(a,O,(12,7),(35,7),(43,15),(45,28),(40,43),(29,55),(12,60),(18,47),(20,35),(17,23),(10,16))
 poly(a,'6e675e',(15,10),(33,10),(40,17),(42,29),(37,42),(27,53),(16,56),(23,46),(25,35),(21,21),(14,15))
 poly(a,'c7b996',(17,10),(32,11),(38,18),(39,29),(34,41),(24,51),(20,53),(28,40),(30,28),(25,16))
 poly(a,I,(18,12),(29,13),(34,20),(35,29),(31,39),(24,47),(29,32),(27,22))
 line(a,'fff8e7',2,(19,12),(28,14),(33,22),(33,30))
 poly(a,B,(12,10),(17,8),(23,12),(25,21),(20,25),(14,22),(10,16))
 poly(a,G,(13,11),(17,10),(20,13),(22,20),(18,22),(14,18))
 line(a,L,1,(14,12),(17,12),(20,18))
 line(a,'8c7660',1,(30,33),(35,36),(32,42))
 return a
def claw():
 a=Art()
 for x,y in [(15,9),(27,6),(40,13)]:
  pts=[(x-4,y),(x+4,y-1),(x+9,y+8),(x+8,y+23),(x+1,y+36),(x-10,y+44),(x-15,y+44),(x-8,y+32),(x-5,y+19),(x-7,y+7)]
  a.polygon(pts,O)
  poly(a,M,(x-3,y+2),(x+4,y+2),(x+6,y+9),(x+5,y+22),(x-1,y+34),(x-11,y+41),(x-6,y+31),(x-2,y+18),(x-4,y+7))
  poly(a,S,(x+1,y+3),(x+4,y+8),(x+3,y+21),(x-4,y+34),(x-9,y+39),(x-4,y+26),(x+0,y+15))
  line(a,H,2,(x+3,y+7),(x+3,y+17),(x-2,y+27),(x-7,y+36))
  line(a,B,3,(x-4,y+7),(x+4,y+7))
 return a
def broken():
 a=Art()
 poly(a,O,(5,18),(13,8),(29,5),(38,10),(41,22),(31,32),(24,27),(29,18),(25,15),(18,17),(15,24),(20,30),(16,37),(7,31))
 poly(a,B,(8,19),(15,11),(28,8),(35,12),(37,21),(31,28),(28,25),(33,18),(27,11),(16,13),(11,22),(13,28),(17,31),(15,33),(9,28))
 line(a,L,2,(15,12),(26,9),(32,12),(35,20))
 poly(a,O,(29,38),(36,30),(48,28),(58,35),(60,47),(50,59),(33,60),(23,53),(22,46),(30,39),(34,46),(30,51),(36,53),(46,51),(51,44),(47,38),(40,39),(35,45))
 poly(a,'8f6837',(26,46),(30,42),(32,46),(27,51),(34,56),(48,55),(56,46),(54,36),(47,31),(38,33),(32,39),(36,41),(40,36),(48,35),(53,41),(52,49),(45,54),(35,55))
 line(a,G,3,(38,33),(47,33),(54,38),(56,45),(50,51))
 line(a,E,2,(35,23),(40,19),(43,23))
 return a
def heart(raw):
 a=Art()
 outline=[(31,9),(23,5),(11,10),(6,20),(10,35),(17,43),(31,59),(47,44),(56,31),(59,20),(52,10),(40,7)]
 a.polygon(outline,O)
 poly(a,'4d1c27',(31,14),(22,9),(13,13),(10,21),(14,34),(21,44),(31,54),(43,42),(52,29),(55,21),(50,13),(40,11))
 poly(a,R,(31,17),(22,12),(15,16),(14,23),(21,36),(31,51),(42,38),(50,23),(47,16),(40,14))
 poly(a,'b63539',(31,17),(22,14),(16,18),(18,29),(30,43),(32,34),(27,25))
 poly(a,E,(32,17),(40,14),(47,18),(47,25),(38,35),(31,46),(28,36),(31,27))
 poly(a,F,(36,19),(42,18),(46,21),(42,28),(35,33),(34,26))
 line(a,'ffd1a1',2,(38,19),(42,20),(41,25))
 line(a,R,2,(19,20),(25,27),(23,34),(32,44),(38,37),(43,40))
 if not raw:
  # Steel-and-gold claw cage, negative space reveals the core.
  for s in [-1,1]:
   X=lambda x:32+s*x
   poly(a,O,(X(22),14),(X(27),22),(X(25),37),(X(16),49),(X(4),59),(X(1),54),(X(13),44),(X(20),34),(X(19),24))
   poly(a,M,(X(22),17),(X(24),23),(X(22),37),(X(14),47),(X(4),55),(X(10),43),(X(19),32))
   line(a,G,2,(X(22),21),(X(21),32),(X(15),43),(X(7),52))
  poly(a,B,(27,5),(37,5),(41,11),(32,17),(23,11))
  poly(a,L,(27,7),(36,7),(38,10),(32,13),(25,10))
 else:
  poly(a,D,(28,8),(35,4),(41,8),(37,15),(31,17),(27,12))
  line(a,E,2,(31,8),(35,7),(37,10))
 return a
def rune():
 a=Art()
 poly(a,O,(18,5),(42,5),(53,15),(56,40),(45,59),(18,59),(7,47),(7,23))
 poly(a,M,(19,8),(40,8),(49,17),(52,39),(43,55),(20,55),(11,45),(10,25))
 poly(a,D,(20,12),(40,12),(46,20),(48,39),(40,50),(22,50),(15,42),(15,25))
 line(a,H,2,(19,9),(39,9),(48,18))
 line(a,B,2,(17,53),(42,53),(50,39))
 line(a,'5e1f2f',7,(32,13),(32,51));line(a,'5e1f2f',7,(31,18),(16,32),(31,46),(46,32),(31,18))
 line(a,E,4,(32,13),(32,51));line(a,E,4,(31,18),(16,32),(31,46),(46,32),(31,18))
 line(a,F,1,(32,14),(32,46));line(a,F,1,(18,32),(31,20),(43,32))
 return a
def hide():
 a=Art()
 poly(a,O,(7,10),(17,9),(22,4),(35,8),(44,4),(56,12),(50,21),(58,29),(50,38),(57,48),(45,54),(39,60),(30,55),(19,60),(12,51),(6,48),(11,37),(5,28),(12,21))
 poly(a,D,(9,12),(19,12),(24,8),(35,11),(44,8),(52,14),(47,23),(54,29),(47,37),(53,46),(43,51),(38,56),(30,52),(19,56),(15,48),(10,46),(15,36),(9,28),(15,20))
 for r in range(6):
  for col in range(5):
   x=10+col*8+(r%2)*3;y=11+r*7
   if x>49 or (r==5 and col in (0,4)):continue
   c=[M,'53535d','676a73',D][(r*3+col)%4]
   poly(a,c,(x,y+2),(x+5,y-3),(x+9,y),(x+7,y+9),(x+5,y+6),(x+3,y+11),(x+2,y+4))
   line(a,S,1,(x+5,y),(x+4,y+5),(x+3,y+8))
   if (col+r)%3==0:line(a,H,1,(x+6,y-1),(x+5,y+4))
 line(a,H,2,(20,10),(24,8),(33,11))
 line(a,S,2,(44,9),(51,14),(47,19))
 return a
def sword():
 a=Art()
 # Diagonal sword, shaped long point and broad hollow-forged heel.
 poly(a,O,(4,54),(7,47),(14,43),(17,39),(10,35),(10,31),(19,31),(25,35),(35,24),(50,9),(60,3),(57,15),(50,26),(34,43),(29,48),(32,55),(28,58),(22,50),(17,48),(10,58),(6,59))
 poly(a,M,(23,38),(48,13),(56,7),(54,15),(47,25),(30,43),(25,45))
 poly(a,H,(25,37),(50,12),(56,7),(52,16),(29,42),(27,43))
 poly(a,D,(28,37),(53,13),(48,23),(31,42),(28,43))
 line(a,R,5,(28,39),(39,29),(51,16))
 line(a,E,2,(29,39),(40,28),(51,17))
 line(a,F,1,(34,34),(43,25),(50,18))
 poly(a,B,(13,32),(19,33),(26,38),(30,45),(29,52),(27,55),(22,46),(16,41))
 poly(a,I,(14,33),(18,34),(23,38),(21,40),(15,37))
 poly(a,I,(26,45),(29,49),(28,53),(24,47))
 poly(a,'46434b',(20,42),(24,46),(10,57),(7,54))
 for i in range(4):line(a,B,1,(10+i*3,53-i*3),(13+i*3,55-i*3))
 poly(a,G,(5,53),(9,52),(13,56),(9,60),(4,58))
 line(a,L,1,(5,55),(8,54),(10,56))
 return a
def chain():
 a=Art()
 def link(cx,cy,rx,ry,ang,shade):
  def pts(rX,rY):
   return [(cx+(rX*cos(i*pi/4))*cos(ang)-(rY*sin(i*pi/4))*sin(ang),cy+(rX*cos(i*pi/4))*sin(ang)+(rY*sin(i*pi/4))*cos(ang)) for i in range(8)]
  a.polygon(pts(rx+2,ry+2),O);a.polygon(pts(rx,ry),shade);a.polygon(pts(rx-4,ry-4),None)
  q=pts(rx-1,ry-1);a.line([q[i] for i in range(4)],L,2)
  q=pts(rx-2,ry-2);a.line([q[i] for i in range(4,8)],B,2)
 link(17,45,11,14,-.68,G)
 link(32,31,11,14,-.68,'ab804c')
 link(47,17,11,14,-.68,G)
 line(a,E,2,(29,19),(32,17),(34,20));line(a,'76532f',2,(14,52),(17,55))
 return a
def mantle():
 a=Art()
 poly(a,O,(7,11),(18,6),(26,12),(38,12),(46,6),(58,13),(63,29),(52,35),(49,56),(39,60),(25,60),(14,56),(11,35),(2,29))
 poly(a,D,(10,13),(20,9),(28,15),(37,15),(45,10),(55,15),(60,27),(49,32),(46,53),(38,57),(26,57),(17,53),(14,32),(5,27))
 for side in [-1,1]:
  X=lambda x:32+side*x
  poly(a,'2d2d33',(X(4),14),(X(10),5),(X(23),7),(X(31),20),(X(25),31),(X(16),35),(X(7),27))
  for j in range(5):
   line(a,M,3,(X(7+j*4),10+j%2),(X(9+j*4),20),(X(8+j*4),26+j%3))
   poly(a,[S,H,M,S,H][j],(X(7+j*4),8+j%3),(X(12+j*4),12+j%2),(X(13+j*4),19+j%3),(X(10+j*4),29+j%2),(X(7+j*4),22))
   line(a,'474953',1,(X(10+j*4),14),(X(9+j*4),23))
  poly(a,M,(X(5),26),(X(14),24),(X(18),32),(X(14),43),(X(4),43))
  line(a,B,2,(X(6),27),(X(15),24),(X(17),31))
 poly(a,M,(21,40),(32,36),(43,40),(42,52),(32,57),(22,52))
 line(a,G,2,(21,41),(32,38),(43,41),(42,51),(32,55),(22,51))
 poly(a,B,(29,24),(35,24),(39,31),(32,39),(25,31))
 poly(a,E,(32,27),(35,31),(32,35),(29,31))
 line(a,'5f5c64',2,(24,45),(32,50),(40,45))
 return a
def compass():
 a=Art()
 poly(a,O,(20,4),(44,4),(58,18),(61,38),(47,57),(18,59),(4,44),(3,21))
 poly(a,B,(21,8),(43,8),(54,20),(58,37),(45,53),(19,55),(8,43),(7,22))
 poly(a,G,(21,10),(43,10),(52,20),(54,35),(43,48),(20,50),(11,40),(11,23))
 poly(a,D,(23,14),(41,14),(48,22),(50,35),(40,46),(22,47),(15,39),(15,24))
 line(a,L,2,(20,10),(43,10),(53,22));line(a,'785836',2,(13,45),(20,52),(43,51))
 for x,y in [(32,17),(46,32),(32,43),(18,32)]:a.ellipse(x,y,2,2,L)
 poly(a,S,(18,45),(29,32),(43,17),(39,34),(33,39))
 poly(a,E,(43,17),(39,34),(32,32),(29,28))
 poly(a,I,(32,32),(33,39),(18,45),(27,35))
 a.ellipse(32,32,3,3,G)
 return a
for n,a in [('divine_fang',fang()),('god_eaters_claw',claw()),('gleipnir_remnant',broken()),('heart_of_vanargandr',heart(True)),('rune_of_ragnarok',rune()),('primordial_wolf_hide',hide()),('vanargandr',sword()),('gleipnir',chain()),('heart_of_ragnarok',heart(False)),('mantle',mantle()),('fetter_compass',compass())]:a.save(n)

# Shared material library, each tile is a deliberate stepped material ramp.
colors=['20232b','3b3d49','727581','c6c5b7','e3d5ac','7f5b35','b89152','ead399','401923','9b2a35','ed5146','ffb27d','302627','54505a','aba994','18171c']
def material(i,u,v,sz):
 rgb=bytes.fromhex(colors[i]);a=u*32//sz;b=v*32//sz
 if i in (0,12,15):delta=[-6,0,3,-3][(a//5+b//4)%4]+(5 if b%9==0 else 0)
 elif i in (1,2,3,4,13,14):delta=(6 if a<=2 or b<=2 else -7 if a>=29 or b>=29 else 0)+[0,-3,3,0][(a//7+b//6)%4]
 elif i in (5,6,7):delta=(9 if a<4 or b<4 else -9 if a>27 or b>27 else 0)+[0,2,-4,4][(a//8+b//5)%4]
 else:delta=(7 if a<5 or b<4 else -8 if a>28 or b>28 else 0)+[0,3,-3,0][(a//7+b//5)%4]
 return tuple(max(0,min(255,c+delta)) for c in rgb)+(255,)
png('textures/item/fenrir_gear_atlas.png',128,128,lambda x,y:material(x//32+4*(y//32),x%32,y%32,32))
def armor_pixel(x,y):
 i=x//64+8*(y//64);u=x%64;v=y%64
 if i==13 or i==14 or i==0:
  # Angular fur tufts and fine guard hairs, not camouflage noise.
  band=v//3;lane=(u+(band//3%2)*3)%7;z=(band+u//7*2)%5
  delta=32 if abs(lane-3)<1.2 and z<4 else -21 if z==4 else 11 if abs(lane-3)<3-z//2 else -12
  rgb=bytes.fromhex({0:'272831',13:'4f515a',14:'90959b'}.get(i,colors[i]));return tuple(max(0,min(255,c+delta)) for c in rgb)+(255,)
 return material(i,u,v,64)
png('textures/entity/equipment/fenrir_mantle_atlas.png',512,128,armor_pixel)
# Vanilla item models: physical cuboids with independent layers, hand fit.
def box(fr,to,tile,rot=None):
 u=(tile%4)*4+.08;v=(tile//4)*4+.08
 e={'from':fr,'to':to,'faces':{n:{'texture':'#atlas','uv':[u,v,u+3.84,v+3.84]} for n in ['north','south','east','west','up','down']}}
 if rot:e['rotation']={'origin':rot[0],'axis':rot[1],'angle':rot[2],'rescale':False}
 return e
def B(x,y,z,w,h,d,k,rot=None):return box([x,y,z],[x+w,y+h,z+d],k,rot)
def transform(rot,trans,scale):return dict(rotation=rot,translation=trans,scale=[scale]*3)
def model(n,e,kind):
 if kind=='sword':
  disp={'firstperson_righthand':transform([0,-45,-24],[-4.7,1.15,.8],.42),'firstperson_lefthand':transform([0,-45,-24],[-4.7,1.15,.8],.42),'thirdperson_righthand':transform([0,-90,-13],[0,-1,1.2],.90),'thirdperson_lefthand':transform([0,-90,-13],[0,-1,1.2],.90),'ground':transform([0,0,0],[0,3,0],.43),'fixed':transform([0,0,-38],[-2.7,-3.5,0],.62)}
 else:
  disp={'firstperson_righthand':transform([10,-24,-17],[-.5,1.4,1.0],.53),'firstperson_lefthand':transform([10,24,17],[.5,1.4,1.0],.46),'thirdperson_righthand':transform([10,0,-18],[0,2,1],.57),'thirdperson_lefthand':transform([10,0,18],[0,2,1],.57),'ground':transform([0,0,0],[0,3,0],.43),'fixed':transform([0,0,0],[0,0,0],.75)}
 write('models/item/'+n+'.json',{'parent':'minecraft:item/generated','gui_light':'front','textures':{'layer0':'fenrir:item/'+n}})
 write('models/item/'+n+'_3d.json',{'gui_light':'side','ambientocclusion':False,'textures':{'atlas':'fenrir:item/fenrir_gear_atlas','particle':'fenrir:item/'+n},'elements':e,'display':disp})
 write('items/'+n+'.json',{'model':{'type':'minecraft:select','property':'minecraft:display_context','cases':[{'when':'gui','model':{'type':'minecraft:model','model':'fenrir:item/'+n}}],'fallback':{'type':'minecraft:model','model':'fenrir:item/'+n+'_3d'}}})
from vanargandr_art import design as vanargandr_design
vanargandr_design(globals())
png("textures/item/vanargandr_fx.png",4,4,lambda x,y:(255,255,255,255))
# Gleipnir: three interlocked hollow octagonal oath-metal links, alternating axis.
e=[]
def loop(cx,cy,cz,w,h,plane,mat):
 cut=1.25;thick=.96
 pts=[(-w/2+cut,-h/2),(w/2-cut,-h/2),(w/2,-h/2+cut),(w/2,h/2-cut),(w/2-cut,h/2),(-w/2+cut,h/2),(-w/2,h/2-cut),(-w/2,-h/2+cut)]
 for i,(a,b) in enumerate(zip(pts,pts[1:]+pts[:1])):
  x=(a[0]+b[0])/2;y=(a[1]+b[1])/2;dx=b[0]-a[0];dy=b[1]-a[1];le=hypot(dx,dy)+.58
  # Choose the long axis matching an integer diagonal, then rotate 45 degrees.
  col=mat if i%3 else min(7,mat+1)
  if abs(dx)<.01:
   if plane==0:e.append(B(cx+x-thick/2,cy+y-le/2,cz-.50,thick,le,1.0,col))
   else:e.append(B(cx-.50,cy+y-le/2,cz+x-thick/2,1.0,le,thick,col))
  elif abs(dy)<.01:
   if plane==0:e.append(B(cx+x-le/2,cy+y-thick/2,cz-.50,le,thick,1.0,col))
   else:e.append(B(cx-.50,cy+y-thick/2,cz+x-le/2,1.0,thick,le,col))
  else:
   angle=-45 if dx*dy>0 else 45
   if plane==0:e.append(B(cx+x-thick/2,cy+y-le/2,cz-.50,thick,le,1.0,col,([cx+x,cy+y,cz],'z',angle)))
   else:e.append(B(cx-.50,cy+y-le/2,cz+x-thick/2,1.0,le,thick,col,([cx,cy+y,cz+x],'x',-angle)))
loop(7.9,3.5,8,6.3,7,0,6);loop(8,8.3,8,5.9,7,1,5);loop(8,13.1,8,6.1,7,0,6)
e += [B(7.15,15.25,7.18,1.7,1.0,1.6,7),B(7.65,15.52,7.08,.66,.54,.31,10),B(7.4,1.2,6.79,1.2,.65,.25,7)]
model('gleipnir',e,'relic')
# Heart of Ragnarok: stepped heart crystal and iron rib casing.
e=[]
for y,ww,h,depth,k in [(1.8,1.5,1.2,1.45,8),(3,2.8,1.3,2.05,8),(4.3,4.5,1.65,2.85,9),(5.95,6.15,1.7,3.55,9),(7.65,7.0,2.0,4.05,9),(9.65,6.8,1.35,3.45,10)]:
 e.append(B(8-ww/2,y,8-depth/2,ww,h,depth,k))
 for z in [8-depth/2-.18,8+depth/2-.02]:
  e.append(B(8-ww*.28,y+.2,z,ww*.56,h-.35,.20,10 if k==9 else 9))
for s in [-1,1]:
 x=8+s*2.05
 e += [B(x-1.43,10.45,6.45,2.86,2.30,3.10,9,([x,11.60,8],'z',s*22.5)),
       B(x-.98,11.77,6.75,1.96,1.02,2.5,10,([x,12.2,8],'z',s*22.5)),
       B(x-.55,10.8,6.25,1.1,1.65,.32,11,([x,11.65,8],'z',s*22.5))]
 # Four angled casing ribs leave the glowing broad crystalline surfaces visible.
 for z in [6.15,9.55]:
  e += [B(8+s*3.65-.47,6.8,z,.94,4.8,.45,1,([8+s*3.65,9.2,z],'z',s*22.5)),
        B(8+s*2.28-.42,3.5,z+.18,.84,4.2,.40,2,([8+s*2.28,5.6,z],'z',s*22.5)),
        B(8+s*1.2-.36,2.5,z+.35,.72,2.7,.39,6,([8+s*1.2,3.82,z],'z',s*45))]
 e += [B(8+s*3.45-.52,9.0,6.12,1.04,.78,3.76,6)]
e += [B(7.3,2.5,6.9,1.4,1.1,2.2,5),B(7.6,2.7,6.66,.8,.6,.32,7)]
model('heart_of_ragnarok',e,'relic')
# Compass hexagonal/stepped dial, visible needle & ring.
e=[B(3,3,7,10,10,2.0,5),B(2,4.3,7,12,7.4,2,6),B(4.3,2,7,7.4,12,2,6),B(3.7,3.7,6.6,8.6,8.6,.5,0),B(3.7,3.7,9,8.6,8.6,.5,0)]
for z in [6.37,9.45]:
 e += [B(7.65,4.5,z,.7,7.0,.2,7,([8,8,z],'z',-45)),B(7.65,8,z-.02,.7,3.7,.24,10,([8,8,z],'z',-45)),B(7.45,7.45,z-.1,1.1,1.1,.32,7)]
model('fetter_compass',e,'relic')
print('Legendary sprites: 11; 3D models: 4, independent armor material atlas')


# Retired finished items. Keep original artwork functions for rollback, but
# explicitly remove their resources only within the newly staged build tree.
# The boss's Gleipnir animation, bones and sound effects are not item paths.
retired=("gleipnir","heart_of_ragnarok")
for n in retired:
    paths=[root/'items'/f'{n}.json',root/'models/item'/f'{n}.json',root/'models/item'/f'{n}_3d.json',root/'textures/item'/f'{n}.png',root.parents[1]/'data/fenrir/recipe'/f'{n}.json']
    for f in paths:
        assert f.resolve().is_relative_to(root.parents[1].resolve())
        if f.is_file():f.unlink()
lang=target('lang/en_us.json')
entries=json.loads(lang.read_text(encoding='utf8'))
for n in retired:entries.pop('item.fenrir.'+n,None)
lang.write_text(json.dumps(entries,ensure_ascii=False,separators=(',',':')),encoding='utf8')
print('Retired 2 crafted relics; 6 boss drops and 3 equipment/utility items retained')

# Optional Better Combat interoperability: external animation engine is not bundled.
compat=root.parents[1]/"data/fenrir/weapon_attributes/vanargandr.json"
compat.parent.mkdir(parents=True,exist_ok=True)
compat.write_text(json.dumps({"parent":"bettercombat:claymore"}),encoding="utf8")

from vanargandr_animation import animation
write("player_animations/fetterbreaker.json",animation())
