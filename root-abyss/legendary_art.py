"""Original Legendary gear, Minecraft-native (not generated meshes).
Build only two finished items; raw boss loot stays unchanged."""
import json,sys,struct,zlib,math
from pathlib import Path
root=Path(sys.argv[1])/'assets/everterra_abyss'
def file(p):p=root/p;p.parent.mkdir(parents=True,exist_ok=True);return p
def put(p,d):file(p).write_text(json.dumps(d,ensure_ascii=False,separators=(',',':')),encoding='utf8')
def rgba(c):return tuple(bytes.fromhex(c))+(255,) if c else (0,0,0,0)
def png(p,w,h,pixel):
 def chunk(k,b):return struct.pack('>I',len(b))+k+b+struct.pack('>I',zlib.crc32(k+b))
 raw=b''.join(b'\0'+b''.join(bytes(pixel(x,y)) for x in range(w)) for y in range(h))
 file(p).write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw))+chunk(b'IEND',b''))
class Art:
 def __init__(self):self.p=[[rgba(None) for _ in range(64)] for _ in range(64)]
 def poly(self,c,*pts):
  r=rgba(c)
  for y in range(max(0,int(min(v[1] for v in pts))),min(64,int(max(v[1] for v in pts))+1)):
   for x in range(max(0,int(min(v[0] for v in pts))),min(64,int(max(v[0] for v in pts))+1)):
    inside=False
    for a,b in zip(pts,pts[1:]+pts[:1]):
     if (a[1]>y+.5)!=(b[1]>y+.5) and x+.5<(b[0]-a[0])*(y+.5-a[1])/(b[1]-a[1])+a[0]:inside=not inside
    if inside:self.p[y][x]=r
 def line(self,c,w,*pts):
  for a,b in zip(pts,pts[1:]):
   dx,dy=b[0]-a[0],b[1]-a[1]
   for i in range(max(1,int(max(abs(dx),abs(dy))*2))+1):
    n=max(1,int(max(abs(dx),abs(dy))*2));x=round(a[0]+dx*i/n);y=round(a[1]+dy*i/n)
    for xx in range(x-w//2,x+(w+1)//2):
     for yy in range(y-w//2,y+(w+1)//2):
      if 0<=xx<64 and 0<=yy<64:self.p[yy][xx]=rgba(c)
 def save(self,n):png('textures/item/'+n+'.png',64,64,lambda x,y:self.p[y][x])
O='17141f';D='28232f';S='4d4659';H='85808c';B='84694f';I='d8c6a1';W='f2e1bf';V='69384d';P='a65b9b';L='e7aedf';G='45675b';M='80ba9e'
# Icon: three overlapping hooked dragon talons attached to distinct knuckle facets.
a=Art()
for x,y,n in [(14,12,0),(27,5,1),(40,11,2)]:
 a.poly(O,(x-4,y+5),(x+2,y),(x+8,y+2),(x+12,y+14),(x+9,y+29),(x+1,y+40),(x-5,y+35),(x+1,y+24),(x+2,y+12))
 a.poly(B,(x-1,y+5),(x+4,y+3),(x+9,y+12),(x+8,y+27),(x+1,y+37),(x-1,y+33),(x+4,y+24),(x+4,y+12))
 a.poly(I,(x+1,y+4),(x+5,y+5),(x+9,y+14),(x+7,y+27),(x+1,y+35),(x+5,y+22),(x+5,y+12))
 a.line(W,2,(x+4,y+5),(x+7,y+13),(x+6,y+24))
a.poly(O,(9,34),(20,25),(37,26),(50,35),(49,49),(40,56),(20,59),(8,50))
a.poly(D,(12,35),(21,29),(35,29),(47,37),(45,49),(38,54),(21,56),(11,48))
for x,y in [(16,36),(28,33),(40,36)]:
 a.poly(S,(x-5,y),(x,y-4),(x+5,y),(x+4,y+11),(x,y+13),(x-4,y+10))
 a.line(H,2,(x-3,y),(x,y-2),(x+4,y))
 a.line(P,2,(x,y+1),(x+1,y+5),(x-1,y+9))
a.poly(B,(15,47),(22,49),(39,47),(43,51),(39,55),(21,56),(15,51))
a.line(I,2,(18,50),(38,51));a.line(V,2,(25,52),(31,50),(35,52))
a.save('rootgnawer')
# Icon: ragged bat-dragon silhouette with physical bone ribs and a central root harness.
a=Art()
for s in (-1,1):
 X=lambda x:32+s*x
 a.poly(O,(X(2),20),(X(9),8),(X(17),5),(X(29),12),(X(26),20),(X(29),34),(X(21),30),(X(19),47),(X(13),40),(X(9),53),(X(3),45))
 a.poly(V,(X(3),22),(X(9),11),(X(17),8),(X(26),14),(X(23),22),(X(26),31),(X(20),26),(X(18),42),(X(13),36),(X(9),48),(X(5),43))
 a.poly(D,(X(5),24),(X(10),14),(X(16),12),(X(22),15),(X(19),24),(X(23),29),(X(17),27),(X(15),39),(X(12),33),(X(8),45))
 for x,y in [(26,14),(25,31),(18,42),(9,48)]:
  a.line(B,3,(X(3),22),(X(11),11),(X(17),12),(X(x),y))
  a.line(I,1,(X(4),21),(X(12),12),(X(17),13),(X(x),y))
 a.line(P,1,(X(17),18),(X(14),26),(X(17),32))
a.poly(O,(25,18),(39,18),(42,27),(39,43),(32,54),(25,43),(22,27))
a.poly(S,(27,21),(37,21),(39,28),(36,42),(32,49),(28,42),(25,28))
a.line(B,3,(27,26),(37,26));a.line(P,3,(32,26),(32,40));a.line(L,1,(32,27),(32,38))
a.save('corpsewing')
palette=[D,S,H,B,I,'39303d',V,P,L,'432746','836280',G,M,'d0e9c2',O,'ac9368']
def pixel(x,y):
 i=x//32+4*(y//32);u=x%32;v=y%32
 if i in (1,2,4,15):d=12 if u<3 or v<3 else -10 if u>28 or v>28 else (4 if (u//6+v//5)%2 else -2)
 elif i in (6,9,10,11):d=4 if (u//4-v//7)%3==0 else -5
 else:d=5 if (u//7+v//4)%3==0 else -3
 return tuple(max(0,min(255,b+d)) for b in bytes.fromhex(palette[i]))+(255,)
png('textures/item/legendary_atlas.png',128,128,pixel)
png('textures/entity/equipment/corpsewing_atlas.png',128,128,pixel)
def box(x,y,z,w,h,d,k,rot=None):
 u=k%4*4+.04;v=k//4*4+.04
 e={'from':[round(x,4),round(y,4),round(z,4)],'to':[round(x+w,4),round(y+h,4),round(z+d,4)],'faces':{n:{'texture':'#atlas','uv':[u,v,u+3.92,v+3.92]} for n in ['north','south','east','west','up','down']}}
 if rot:e['rotation']={'origin':rot[0],'axis':rot[1],'angle':rot[2],'rescale':False}
 return e
def t(rot,trans,s):return dict(rotation=rot,translation=trans,scale=[s]*3)
def model(name,e,display):
 put('models/item/'+name+'.json',{'parent':'minecraft:item/generated','gui_light':'front','textures':{'layer0':'everterra_abyss:item/'+name}})
 put('models/item/'+name+'_3d.json',{'ambientocclusion':False,'gui_light':'side','textures':{'atlas':'everterra_abyss:item/legendary_atlas','particle':'everterra_abyss:item/'+name},'elements':e,'display':display})
 put('items/'+name+'.json',{'model':{'type':'minecraft:select','property':'minecraft:display_context','cases':[{'when':'gui','model':{'type':'minecraft:model','model':'everterra_abyss:item/'+name}}],'fallback':{'type':'minecraft:model','model':'everterra_abyss:item/'+name+'_3d'}}})
e=[]
def B(*args):e.append(box(*args))
# Rootgnawer: the inventory/first-person model is a fitted dorsal gauntlet,
# not three straight sword blades. Dark overlapping scales surround the fist;
# the middle fang is longer and all three sweep outward then hook inwards.
B(5.30,3.70,5.25,5.40,1.65,5.50,0)
B(5.12,4.15,5.05,5.76,.60,5.90,15)
B(5.34,5.25,5.02,5.32,4.85,1.28,1)
B(5.65,5.48,4.56,4.70,4.46,.55,2)
B(5.22,5.55,6.04,.72,4.28,4.02,1)
B(10.06,5.55,6.04,.72,4.28,4.02,1)
B(5.68,8.08,9.83,4.64,1.65,.54,0)
# irregular transverse plates with an aged edge
for i in range(3):
 y=5.72+1.36*i
 B(5.52+.14*i,y,4.32,4.96-.28*i,.64,.67,1,([8,y+.32,4.65],'z',(-1)**i*8))
 B(5.67+.14*i,y+.08,4.24,4.66-.28*i,.20,.21,15)
 B(7.65,y+.18,4.10,.69,.26,.18,9)
# draw a cuboid segment along a curved centerline in the Y/Z plane.
def talon_segment(x,ya,za,yb,zb,w,d,tile):
 a=math.degrees(math.atan2(zb-za,yb-ya));angle=max(-45,min(45,round(a/22.5)*22.5))
 length=math.hypot(yb-ya,zb-za)+.16
 y=(ya+yb)/2;z=(za+zb)/2
 B(x-w/2,y-length/2,z-d/2,w,length,d,tile,([x,y,z],'x',angle))
for i,x in enumerate([6.30,8.00,9.70]):
 h=[5.25,6.30,5.45][i]
 B(x-.75,8.64,4.17,1.50,1.80,2.19,1)
 B(x-.53,9.02,3.96,1.06,1.28,.48,15)
 B(x-.47,9.11,3.76,.94,.94,.23,9)
 y0=10.03;z0=4.90
 y1=y0+h*.38;z1=3.90
 y2=y0+h*.72;z2=4.36
 y3=y0+h*.91;z3=5.13
 y4=y0+h;z4=5.77
 talon_segment(x,y0,z0,y1,z1,1.35,1.36,3)
 talon_segment(x,y0+.1,z0-.35,y1,z1-.30,.83,.57,4)
 talon_segment(x,y1,z1,y2,z2,1.12,.98,4)
 talon_segment(x,y2,z2,y3,z3,.76,.73,4)
 talon_segment(x,y3,z3,y4,z4,.36,.40,4)
 # a dark fossil root vein, never a bright pink tip
 B(x-.17,9.3,3.61,.34,.65,.13,7)
# barbed side scales hugging wrist
for side in (-1,1):
 x=8+side*2.46
 B(x-.24,6.10,4.92,.48,2.50,.47,15,([x,7.5,5.15],'z',side*22.5))
 B(x-.39,8.25,5.27,.78,1.52,.73,3,([x,9.1,5.66],'z',side*22.5))
 B(x-.20,9.02,4.88,.40,.78,.50,4,([x,9.4,5.13],'z',side*22.5))
B(7.25,6.72,4.01,1.50,1.75,.30,9,([8,7.57,4.15],'z',45))
B(7.71,7.11,3.94,.58,.87,.13,10)
model('rootgnawer',e,{'thirdperson_righthand':t([0,0,0],[0,0,0],.8),'thirdperson_lefthand':t([0,0,0],[0,0,0],.8),'firstperson_righthand':t([22.5,-52,-20],[-3.8,1.2,.65],.56),'firstperson_lefthand':t([22.5,-52,-20],[-3.8,1.2,.65],.56),'fixed':t([0,-20,-17],[0,0,0],.80),'ground':t([0,-15,0],[0,2,0],.55)})
# Third person is an actual arm-mounted native mesh. The held item is only
# hidden for player third-person contexts; GUI/ground/frame/first person remain.
p=file('items/rootgnawer.json');d=json.loads(p.read_text())
d['model']['cases'] += [{'when':ctx,'model':{'type':'minecraft:empty'}} for ctx in ['thirdperson_righthand','thirdperson_lefthand','firstperson_righthand','firstperson_lefthand']]
p.write_text(json.dumps(d,separators=(',',':')))
# Held item display of folded wings. The equipped animated model is separately drawn.
e=[]
B(5.8,3.2,6.8,4.4,10,2.4,0);B(6.2,5,6.02,3.6,6.9,.9,1)
for s in [-1,1]:
 x=8+s*3.15
 B(x-.85,10.6,6.7,1.7,4.5,2.2,2,([x,11.5,8],'z',s*-22.5))
 B(x-.6,6.0,6.9,1.2,6.9,1.6,3,([x,10.3,8],'z',s*22.5))
 for j in range(3):
  X=8+s*(2.3+j*.92);Y=9.4-j*.6
  B(X-.67,Y-5.2-j*.6,7.3,1.34,5.8+j*.25,.55,9,([X,Y,7.5],'z',s*22.5))
  B(X-.19,Y-5.4-j*.6,6.97,.38,6.0+j*.25,.72,3,([X,Y,7.4],'z',s*22.5))
 B(x-.27,14.0,7.1,.54,1.6,1.2,4,([x,14.7,7.7],'z',s*-22.5))
B(7.4,8,5.7,1.2,2.0,.37,7,([8,9,6],'z',45))
model('corpsewing',e,{'thirdperson_righthand':t([10,-25,0],[0,2,0],.58),'thirdperson_lefthand':t([10,-25,0],[0,2,0],.58),'firstperson_righthand':t([10,-25,0],[-.5,1,0],.48),'firstperson_lefthand':t([10,-25,0],[-.5,1,0],.48),'fixed':t([0,0,0],[0,0,0],.82),'ground':t([0,0,0],[0,3,0],.49)})
# Two separate guaranteed boss pieces each craft ONE claw (unstackable).
recipes=root.parents[1]/'data/everterra_abyss/recipe';recipes.mkdir(parents=True,exist_ok=True)
for ingredient in ['nidhogg_fang','nidhogg_scale']:
 (recipes/f'rootgnawer_from_{ingredient}.json').write_text(json.dumps(dict(type='minecraft:crafting_shapeless',ingredients=['everterra_abyss:'+ingredient,'minecraft:netherite_ingot'],result=dict(id='everterra_abyss:rootgnawer',count=1))),encoding='utf8')
(recipes/'corpsewing.json').write_text(json.dumps(dict(type='minecraft:crafting_shapeless',ingredients=['everterra_abyss:corpse_wing_fragment','everterra_abyss:rootheart_shard','minecraft:elytra'],result=dict(id='everterra_abyss:corpsewing',count=1))),encoding='utf8')
compat=root.parents[1]/'data/everterra_abyss/weapon_attributes';compat.mkdir(exist_ok=True)
(compat/'rootgnawer.json').write_text(json.dumps({'attributes':{'range_bonus':-.5,'category':'claw','attacks':[
 {'hitbox':'FORWARD_BOX','upswing':.42,'animation':'everterra_abyss:rake_down','swing_sound':{'id':'bettercombat:sword_slash'}},
 {'hitbox':'HORIZONTAL_PLANE','angle':115,'upswing':.46,'animation':'everterra_abyss:rake_cross','swing_sound':{'id':'bettercombat:sword_slash'}},
 {'hitbox':'FORWARD_BOX','upswing':.50,'animation':'everterra_abyss:rake_up','swing_sound':{'id':'bettercombat:sword_slash'}}
]}}),encoding='utf8')
# Original third-person claw rakes. Each pose is authored for a single
# right arm and BC mirrors the animation for the offhand. No borrowed curves.
# Time 8: raised windup; 11: contact; 14: dragged through; 18: recover.
rake_poses={
 'rake_down':[
  (8,[-1.94,-.22,.80],[-.36,-.21,.13],[.30,-.32,.09]),
  (11,[-1.43,-.43,.16],[-.54,.10,-.10],[-.14,.25,-.07]),
  (14,[-.57,-.92,-.56],[.37,-.18,-.22],[-.44,.57,-.17]),
  (18,[-.18,-.20,.07],[-.17,0,-.10],[0,.06,0])],
 'rake_cross':[
  (8,[-1.12,.44,1.05],[-.35,-.25,.12],[.10,-.52,.05]),
  (11,[-1.52,-.28,.30],[-.58,-.09,-.13],[-.03,.25,-.10]),
  (14,[-1.31,-1.05,-.57],[.36,-.20,-.27],[.16,.68,-.16]),
  (18,[-.25,-.18,.10],[-.15,0,-.10],[0,.04,0])],
 'rake_up':[
  (8,[.42,.10,.49],[-.60,-.29,.10],[.29,-.31,.10]),
  (11,[-1.20,-.38,.17],[-.48,-.12,-.15],[.09,.21,-.08]),
  (14,[-2.12,-.72,-.42],[.28,-.29,-.24],[-.30,.50,-.15]),
  (18,[-.28,-.14,.07],[-.18,0,-.10],[0,.06,0])]
}
for name,poses in rake_poses.items():
 moves=[]
 for tick,arm,guard,body in poses:
  curves={'rightArm':[*arm,-5,2,0],'leftArm':[*guard,5,2,0],'torso':[*body,0,0,0],'head':[-body[0]*.5,-body[1]*.65,-body[2]*.4,0,0,0]}
  for bone,values in curves.items():
   moves.append({'tick':tick,'easing':'EASEINOUTQUAD' if tick in (8,11) else 'EASEOUTQUAD','turn':0,bone:dict(zip(['pitch','yaw','roll','x','y','z'],values))})
 put('player_animations/'+name+'.json',{'name':name,'author':'EverTerra','description':'Rootgnawer original claw rake','emote':{'isLoop':'false','returnTick':2,'beginTick':8,'endTick':20,'stopTick':28,'degrees':False,'moves':moves}})
lang=file('lang/en_us.json');d=json.loads(lang.read_text(encoding='utf8'));d.update({'item.everterra_abyss.rootgnawer':'Rootgnawer - Dragon Talon','item.everterra_abyss.corpsewing':'Corpsewing - Abyssal Pinions','entity.everterra_abyss.gear_roots':'Rootgnawer Roots'});lang.write_text(json.dumps(d,ensure_ascii=False,separators=(',',':')),encoding='utf8')
print('Legendary Nidhogg: 2 item models, 2 icons, 3 recipes, optional BC claw.')

# Humanoid asset ensures the chest equipment layer invokes Fabric armor renderer. No vanilla wings layer.
put("equipment/corpsewing.json",{"layers":{"humanoid":[{"texture":"everterra_abyss:corpsewing"}]}})
png("textures/entity/equipment/humanoid/corpsewing.png",64,32,lambda x,y:(0,0,0,0))


