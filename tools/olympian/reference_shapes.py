"""Original pose-specific Minecraft monumental miniatures, inspired by user-selected reference silhouettes.
All positions in 1/8 block units; native 5x5x10 footprint, north front. No reference mesh copied.
"""
from organic_shapes import *

M='marble'; LIGHT='marble_high'; MID='marble_shadow'; DARK='stone_shadow'; STONE='stone'; GOLD='gold_muted'

def ribbons(s,path,mat=M,width=4.0,thickness=1.2,folds=5):
 # Curved fabric ribbons with sculpted hems; multiple parallel fibers make this actual thickness.
 for j in range(folds):
  u=(j-(folds-1)/2)/((folds-1)/2)
  for i,(a,b) in enumerate(zip(path,path[1:])):
   def p(v,t):return (max(-19,min(19,v[0]+u*width*(.6+t*.4))),v[1]+.5*math.sin(j*1.6+t*5),v[2]+.9*math.cos(j*1.35+t*2))
   aa=p(a,i/(len(path)-1));bb=p(b,(i+1)/(len(path)-1));tapered(s,aa,bb,(width/folds*1.9,1.25,thickness),(width/folds*1.9,1.25,thickness),mat if j%3!=0 else MID)

def hairflow(s,c,mat=M,direction=-1,long=True,beard=False):
 x,y,z=c
 # Individual swept curls from curved scalp toward the wind, three-dimensional rear locks.
 for j in range(7):
  a=(j-3)*.32;xx=x+math.sin(a)*4.5;zz=z+math.cos(a)*4.7
  end=(x+direction*(10+abs(j-3)*.65),y-(6 if long else 2)+math.sin(j*1.3)*3,z+3+(j%3)*1.7)
  mid=(xx+direction*4.8,y+1.9-math.cos(j*.9)*2,zz+1.4)
  tapered(s,(xx,y+4.5-j*.2,zz),mid,(1.25,1.6,1.6),(1.5,1.2,1.45),mat)
  tapered(s,mid,end,(1.5,1.2,1.45),(.5,.7,.8),mat)
 if beard:
  for j in range(5):
   xx=x-3+j*1.5;aa=(xx,y-4.25,z-3.4);bb=(xx-direction*1.3,y-9+abs(j-2)*.42,z-4.7);cc=(x-direction*(3+abs(j-2)*.8),y-12+1.05*abs(j-2),z-3.1)
   tapered(s,aa,bb,(1.6,1.7,1.65),(1.35,1.9,1.25),mat);tapered(s,bb,cc,(1.35,1.9,1.25),(.45,.65,.75),mat)

def body(s,hip,sh,hc,l,r,stone=M,cloth=M,female=False,armored=False,big=False,beard=False,hair=True):
 for side,(k,a) in zip((-1,1),(l,r)):
  leg(s,(hip[0]+side*4.6,hip[1],hip[2]),k,a,stone)
 torso(s,hip,sh,stone,female,armored,cloth)
 if big:
  x,y,z=sh
  for side in (-1,1):
   s.ell(x+side*8.1,y-2.8,z,5.1,5.7,5.65,stone)
   s.ell(x+side*4.6,y-4.3,z-4.5,4.65,3.45,3.15,stone)
   s.ell(x+side*6.5,y-8.8,z+2.9,4.1,5.4,4.25,stone)
   s.ell(x+side*3.75,y+1,z+.7,4.2,3.5,4.3,stone)
  s.ell(hc[0],hc[1]-7.6,hc[2],3.8,4.7,3.8,stone)
 # Stone-toned facial anatomy; avoid colored hair that looked like a helmet in prior designs.
 head(s,hc,stone,MID if stone==M else DARK,beard,female,.55*(sh[0]-hip[0]),.35*(hc[0]-sh[0]))
 if hair:hairflow(s,hc,stone,-1 if hc[0]<1 else 1,long=True,beard=beard)

def rock(s,x,y,z,rx,ry,rz,mat=STONE):
 s.ell(x,y,z,rx,ry,rz,mat)
 for side in (-1,1):s.ell(x+side*rx*.5,y-ry*.3,z+rz*.15,rx*.64,ry*.6,rz*.68,DARK if mat!=M else MID)

def lightning(s,x,y,z):
 pts=[(x-1,y+27,z),(x-1,y+18,z),(x+2.4,y+12,z),(x-.3,y+11,z),(x+1.3,y+5,z),(x-1.1,y-2,z),(x+2.5,y-7,z),(x+.4,y-8,z),(x+4,y-19,z)]
 for a,b in zip(pts,pts[1:]):rod(s,a,b,'gold_light',1.0)
 for a,b in [(pts[2],(x+4.4,y+15,z)),(pts[5],(x-4,y+1,z))]:rod(s,a,b,'gold_light',.75)

def hero(s,g):
 # Standing Zeus/Poseidon/Hades: dynamic drapery and real contrapposto, their silhouettes differentiated.
 plinth(s)
 if g=='poseidon':
  # Low breaking surf at the pedestal, slender curling spray with stone relief rather than colored terrain.
  for j in range(22):
   a=j*math.tau/22;s.ell(14.1*math.sin(a),5.8+1.5*math.sin(a*3),13.2*math.cos(a),2.8,2.5,2.5,MID)
  for j in range(12):
   a=j*.22;x=12.5+2.8*math.sin(a);y=8+6*math.sin(a*.75);z=6+5*math.cos(a);s.ell(x,y,z,2.5,2.1,2.7,M)
 hip=(2,36,1);sh=(-1,56,-1);hc=(0,68,-1)
 if g=='hades':hip=(-1,35,2);sh=(1,55,0);hc=(1,67,-2)
 if g=='poseidon':hip=(2,35,1);sh=(0,55,-1);hc=(1,67,-1)
 st=STONE if g=='hades' else M
 body(s,hip,sh,hc,((-7,22,-6),(-8.5,8,-9)),((7,23,4),(8,8,6)),st,st,False,False,True,True)
 # Classical short wrap on one thigh, wind-torn hem sweeping into the surrounding air.
 drape(s,24,37,hip[0],hip[2],st,False,lean=2.0,twist=1.6)
 ribbons(s,[(hip[0]+3,37,-3),(8,31,-5),(13,25,-2),(15,21,3),(14,15,8)],st,3.2,1.8,7)
 if g=='zeus':
  ribbons(s,[(7,55,5),(9,46,9),(12,33,12),(13,20,13),(9,9,8)],M,5.0,1.6,9)
  arm(s,(-11,55,-1),(-15,45,-4),(-16,50,-9),st,None,True);arm(s,(8,55,-1),(12,44,0),(12,35,-5),st)
  lightning(s,-16,50,-10)
 elif g=='poseidon':
  ribbons(s,[(7,36,0),(9,29,5),(13,26,8),(16,25,11),(13,22,14)],M,3.6,1.7,7)
  ribbons(s,[(5,37,1),(10,26,8),(14,24,12),(15,22,15)],MID,3.8,1.6,7)
  arm(s,(-10,54,-1),(-14,45,-4),(-16.4,49,-9),st,None,True);arm(s,(10,54,-1),(13,45,1),(14,35,-5),st)
  rod(s,(-16.4,7,-9),(-16.4,69,-9),MID,1.15)
  for side in (-1,1):
   tapered(s,(-16.4,67,-9),(-16.4+side*2.7,70,-9),1.35,1.3,GOLD);tapered(s,(-16.4+side*2.7,70,-9),(-16.4+side*2.8,77.7,-9),1.3,.65,GOLD)
  tapered(s,(-16.4,66,-9),(-16.4,79,-9),1.35,.7,'gold_light')
 elif g=='hades':
  # Crown of onyx, heavy asymmetric floor drape and three-headed Cerberus relief by left leg.
  ribbons(s,[(6,55,4),(10,44,7),(11,33,11),(8,20,13),(5,8,11)],'stone_dark',5,2,7)
  arm(s,(-10,54,0),(-14,42,-4),(-16,47,-9),st,None,True);arm(s,(11,54,0),(13,42,2),(10,35,-6),st)
  rod(s,(-16,6,-10),(-16,70,-10),'stone_dark',1.25)
  for side in (-1,1):tapered(s,(-16,68,-10),(-16+side*2.9,72,-10),1.15,1.1,'silver');tapered(s,(-16+side*2.9,72,-10),(-16+side*2.8,78,-10),1.1,.7,'silver')
  for j in range(5):s.ell(-3+j*1.8,74,0,1.0,2.9 if j%2==0 else 1.8,1.2,DARK)
  s.ell(-11,14,7,6.0,5,6,'stone_dark')
  for j in range(3):
   x=-15+j*4.2;s.ell(x,20,4.0,2.8,3.3,3.1,DARK);s.ell(x,19,1.5,2.3,1.9,2.7,'stone_dark');s.ell(x-1.5,23,4.6,1.0,2.0,1.2,'stone_dark');s.ell(x+1.5,23,4.6,1.0,2.0,1.2,'stone_dark')
  for x in (-14,-8):tapered(s,(x,13,5),(x,7,4),(2.0,2,2),(1.7,1.5,2),'stone_dark')
 return s

def athena(s):
 plinth(s);hip=(-1,36,1);sh=(2,55,0);hc=(1,65,-1)
 body(s,hip,sh,hc,((-7,23,-2),(-7,8,-6)),((6,23,4),(7,8,4)),M,M,True,True,False,False,False)
 arm(s,(-7,54,0),(-12,46,-3),(-16,47,-8),M,M,True);arm(s,(10,54,0),(12,46,2),(11,39,-5),M,M)
 # Towering swept Corinthian helmet crest, face exposed through facial cheekguards.
 helmet(s,hc,False)
 for j in range(16):
  t=j/15;z=-5+17*t;y=74+4*math.sin(t*math.pi)-15*t*t
  s.ell(hc[0],y,z,2.9,2.8,2.3,LIGHT);s.ell(hc[0],y-1.3,z,2.1,2.3,2.0,MID)
 for side in (-1,1):tapered(s,(hc[0]+side*4,69,0),(hc[0]+side*4.6,61,-1),(1.8,2.1,2.05),(1.25,1.7,1.7),MID)
 drape(s,23,39,-1,1,M,False,lean=1.8,twist=.85)
 # Swirling open ribbons specifically evoke the reference's hovering raw silk and expose legs.
 ribbons(s,[(1,36,-1),(-7,30,-4),(-13,26,1),(-15,29,4),(-14,34,5)],M,3.1,1.45,6)
 ribbons(s,[(3,37,-1),(10,29,-3),(15,22,2),(12,17,9),(6,19,13)],M,3.6,1.45,7)
 ribbons(s,[(3,52,4),(9,47,9),(14,48,14),(13,53,15)],M,2.7,1.4,6)
 shield(s,12,42,-3,True)
 rod(s,(-16.6,7,-8.5),(-16.6,73,-8.5),STONE,1.25)
 tapered(s,(-16.6,72,-8.5),(-16.6,79,-8.5),(1.8,1.8,.9),(.15,.4,.4),'silver')
 return s

def wings(s,cx,cy,cz,mat=M):
 # Both wings curve into the back plane. Shoulder root, arch, large overlapping pointed feathers.
 for side in (-1,1):
  root=(cx+side*5,cy,cz)
  tapered(s,root,(cx+side*10,cy+13,cz+2),(3.0,3.3,2.6),(3.9,3.0,3.2),mat)
  tapered(s,(cx+side*10,cy+13,cz+2),(cx+side*15,cy+15,cz+5),(3.9,3.0,3.2),(2.8,2.1,2.3),mat)
  for i in range(8):
   x=cx+side*(7+i*1.27);y=cy+10+3.5*math.sin(i*.44);z=cz+(i*.45)
   end=(cx+side*min(19,8+i*1.4),cy-32+i*1.7,cz+7+i*.40)
   tapered(s,(x,y,z),((x+end[0])/2+side*.8,y-18, (z+end[2])/2),(2.1,2.4,2.25),(1.8,2.3,1.6),MID if i%3==0 else mat)
   tapered(s,((x+end[0])/2+side*.8,y-18,(z+end[2])/2),end,(1.8,2.3,1.6),(.6,1,.7),mat)
  for i in range(6):s.ell(cx+side*(8+i*1.45),cy+7+i*.8,cz-1+i*.35,2.3,2.6,1.6,mat)

def hera(s):
 plinth(s);hip=(0,29,2);sh=(0,48,1);hc=(0,60,0)
 # Kneeling angel queen: left knee touches dais, right knee rises, no throne backing.
 body(s,hip,sh,hc,((-6.5,14,6),(-7,8,11)),((7,28,-10),(7.4,8,-9)),M,M,True,True,False,False,True)
 # Full drape over bent knees, cross-body gathered fabric.
 loft(s,[(8,0,2,11,12),(14,-1,2,10,11),(21,0,1,8.8,8.5),(30,0,2,7.4,5.9)],M,folds=10,twist=1.5,amplitude=1.4,shadow=MID)
 s.ell(7.2,25,-9,5.1,7,5.1,M)
 ribbons(s,[(3,32,-4),(7,27,-7),(9,19,-8),(7,11,-4)],M,3.8,1.65,7)
 wings(s,0,58,5,M)
 arm(s,(-8,48,1),(-11,38,-4),(-5,34,-8),M,M);arm(s,(8,48,1),(11,39,-4),(5,35,-8),M,M)
 # Hands gently clasped on knee, crown as restrained stone relief.
 s.ell(0,34,-8,5.4,2.5,2.8,M);diadem(s,hc)
 return s

def ares(s):
 plinth(s);hip=(1,35,1);sh=(0,55,-1);hc=(0,67,-1)
 body(s,hip,sh,hc,((-8,22,-4),(-9,8,-6)),((8,22,4),(8,8,5)),STONE,'stone_dark',False,True,True,False,False)
 # Heavy armor plates carved on the chest and around each thigh/greave.
 for side in (-1,1):
  s.ell(side*5.3,51,-5,5.7,6.4,3.05,'stone_dark')
  s.ell(side*8.5,55,0,5.0,4.4,5.0,STONE)
  tapered(s,(side*5.8,35,1),(side*9.0,24,0),(3.2,2.8,3.4),(2.6,1.5,2.8),'stone_dark')
  tapered(s,(side*8.5,21,0),(side*8.5,10,0),(3.35,3.0,3.2),(2.5,2.6,2.8),STONE)
 drape(s,25,35,1,1,'stone_dark',False,lean=0,twist=.1)
 helmet(s,hc,False)
 # Distinct horned mask; four asymmetric rising horns, pointed rather than generic crest.
 for side in (-1,1):
  tapered(s,(side*4.7,71,0),(side*7,74,0),(2.0,2,2.1),(1.45,1.8,1.4),DARK)
  tapered(s,(side*7,74,0),(side*9.1,79,1),(1.35,1.65,1.4),(.38,.43,.5),STONE)
  tapered(s,(side*4.6,67,0),(side*9.5,69,2),(1.5,1.9,1.7),(.6,.7,.8),DARK)
  s.ell(side*2.5,67,-5.6,1.65,.65,.8,'black')
  s.ell(side*2.6,64.5,-4.65,2.25,3.0,2.1,'stone_dark')
 s.ell(0,65.7,-5.3,3.35,3.8,1.6,'stone_dark')
 for side in (-1,1):s.ell(side*2.45,67.0,-6.2,1.3,.55,.65,'black')
 s.ell(0,67,-6.0,.9,2.4,.9,STONE)
 arm(s,(-11,54,-1),(-13,45,-4),(-15,34,-9),STONE,'stone_dark',True)
 arm(s,(11,54,-1),(15,46,-4),(14,58,-8),STONE,'stone_dark',True)
 # Raised closed fist opposite massive pointed blade sweeping downward.
 s.ell(14,59,-8,3.2,3.7,3.0,STONE)
 rod(s,(-14,36,-9),(-15.5,31,-10),'stone_dark',1.2);rod(s,(-12,30,-10),(-18,33,-10),'bronze',1.0)
 tapered(s,(-15,29,-10),(-17,19,-15),(2.4,2.4,1.3),(2.3,2.1,1.2),'silver');tapered(s,(-17,19,-15),(-19,9,-19),(2.3,2.1,1.2),(.35,.45,.35),'silver')
 return s

def artisan(s):
 plinth(s);hip=(1,35,3);sh=(-2,53,-1);hc=(-2,65,-2)
 body(s,hip,sh,hc,((-8,22,-2),(-8,8,-6)),((9,21,6),(10,8,6)),M,M,False,False,True,True,True)
 drape(s,24,38,hip[0],hip[2],M,False,lean=-1.8,twist=1.1)
 # Bent smith leaning against anvil, one arm hoisting the heavy forging hammer.
 arm(s,(-11,52,-1),(-14,42,-4),(-10,29,-11),M,None,False);arm(s,(9,52,-1),(13,58,-5),(14,68,-5),M,None,True)
 rod(s,(14,60,-6),(13,74,-6),DARK,1.55)
 s.box(7,73,-11,19,78,-2,'stone_dark');s.ell(13,75,-6,6.4,3.1,4.5,STONE)
 s.box(-17,6,-15,-4,10,-5,STONE);s.box(-14,10,-12,-7,15,-8,'stone_dark');s.box(-18,15,-15,-2,19,-5,STONE)
 tapered(s,(-7,17,-10),(-1,17,-10),(3,2.0,3),(.5,.6,.5),'silver')
 return s

def hermes(s):
 plinth(s);rock(s,7,11,7,10,5,10,MID)
 # Leaning, airborne-looking messenger balanced on one raised rocky leg; bent other leg.
 hip=(1,38,1);sh=(-3,56,-1);hc=(-3,68,-2)
 body(s,hip,sh,hc,((-7,24,-9),(-9,8,-10)),((9,27,4),(10,16,10)),M,M,False,False,False,False,False)
 drape(s,26,39,hip[0],hip[2],M,False,lean=4,twist=1.2)
 ribbons(s,[(3,54,4),(8,46,8),(13,40,12),(15,36,16)],M,4,1.35,7)
 arm(s,(-12,55,-1),(-15,46,-6),(-16,45,-10),M,None,True);arm(s,(5,55,-1),(11,51,-5),(12,56,-8),M)
 # Winged helmet and sandals; Caduceus with substantial attached sculpted serpents.
 helmet(s,hc,False)
 for side in (-1,1):
  for i in range(4):tapered(s,(hc[0]+side*4.2,71,hc[2]+1),(hc[0]+side*(8+i),74-i*.9,hc[2]+3+i*.65),(1.05,1.35,1.15),(.5,.7,.7),LIGHT)
  a=(-9,8,-10) if side<0 else (10,16,10)
  for j in range(3):tapered(s,(a[0]+side*2,a[1]+1,a[2]),(a[0]+side*(4+j),a[1]+5-j,a[2]+4),(1.1,1.1,1.15),(.5,.7,.6),M)
 rod(s,(-16,7,-10),(-16,75,-10),MID,1.15)
 for off in (0,math.pi):
  for i in range(26):
   y=49+i*.92;x=-16+1.8*math.sin(i*.48+off);z=-10+1.75*math.cos(i*.48+off);s.ell(x,y,z,1.18,1.2,1.18,STONE)
 for side in (-1,1):tapered(s,(-16,73,-10),(-16+side*3,76,-10),(1.2,1.2,1.4),(.8,.85,.9),LIGHT)
 return s

def apollo(s):
 plinth(s);hip=(2,35,1);sh=(-1,55,-1);hc=(-1,68,-2)
 body(s,hip,sh,hc,((-6,23,-8),(-8,8,-9)),((7,22,4),(7,8,3)),M,M,False,False,False,False,True)
 drape(s,24,39,2,1,M,False,lean=1.5,twist=.75)
 ribbons(s,[(7,54,4),(10,44,7),(12,30,11),(10,12,10)],M,4.2,1.4,8)
 arm(s,(-9,54,-1),(-13,43,-5),(-8,43,-12),M);arm(s,(8,54,-1),(13,50,-5),(10,57,-10),M)
 # Lyre held high, open crescent shape and strings as thin stone relief; sun behind shoulder.
 s.ell(8,51,-11,6.0,3.5,2.4,STONE)
 for side in (-1,1):
  tapered(s,(8+side*4,52,-11),(8+side*6,59,-11),1.15,1.15,STONE);tapered(s,(8+side*6,59,-11),(8+side*4,65,-11),1.15,.8,STONE)
 rod(s,(4,64,-11),(12,64,-11),STONE,.9)
 for x in (5,7,9,11):rod(s,(x,52,-12),(x,64,-12),'silver',.52)
 for j in range(18):
  a=j*math.tau/18;s.ell(hc[0]+6*math.sin(a),hc[1]+5.7*math.cos(a),hc[2]+3,.85,.95,.85,GOLD)
 return s

def artemis(s):
 plinth(s);hip=(0,36,1);sh=(2,56,-1);hc=(3,68,-2)
 body(s,hip,sh,hc,((-7,24,5),(-8,8,4)),((8,24,-8),(8,8,-10)),M,M,True,True,False,False,True)
 drape(s,22,39,0,1,M,False,lean=-2,twist=2)
 ribbons(s,[(6,54,3),(10,45,9),(13,35,12),(15,29,12)],M,3.3,1.3,6)
 # Archer in the act of drawing, shoulders twist and hands are visibly separated.
 arm(s,(-6,55,-1),(-12,52,-6),(-16,55,-10),M,M,True);arm(s,(10,55,-1),(13,47,-6),(2,54,-12),M,M,True)
 for i in range(30):
  a=-math.pi/2+i*math.pi/29;s.ell(-16+5*math.cos(a),55+17.5*math.sin(a),-10,1.05,1.6,1.25,STONE)
 rod(s,(-16,37.5,-10),(2,54,-12),'silver',.55);rod(s,(2,54,-12),(-16,72.5,-10),'silver',.55)
 rod(s,(2,54,-12),(-18,55,-10),'silver',.75)
 # Small companion deer with raised head and branching antlers; separate recognisable silhouette.
 s.ell(13,15,7,4.35,4.0,6.0,MID);tapered(s,(13,16,3),(13,24,1),(2.2,2.7,2.2),(1.9,2.2,2.0),MID);s.ell(13,25,0,2.5,2.5,3.1,M)
 for x in (11,15):
  for z in (3,10):tapered(s,(x,14,z),(x,7,z),(1.35,1.7,1.35),(.8,1.2,1.0),MID)
 for side in (-1,1):
  tapered(s,(13+side*1.4,27,1),(13+side*2.4,31,1),(1,1.2,1.0),(.55,.6,.6),M)
  tapered(s,(13+side*2.4,29,1),(13+side*3.5,32,2),(.7,.7,.7),(.45,.55,.5),M)
 return s

def aphrodite(s):
 plinth(s);hip=(-1,35,1);sh=(2,55,0);hc=(3,67,-1)
 body(s,hip,sh,hc,((-6,24,0),(-6,8,2)),((7,22,-6),(7,8,-8)),M,M,True,True,False,False,True)
 # Shell rises behind figure with radial ribs; asymmetrical long draped robe modestly sculpted.
 for i in range(14):
  a=-1.5+i*3/13;x=16*math.sin(a);y=11+26*math.cos(a)
  tapered(s,(0,8,8),(x*.65,y*.75,12),(2.1,2.5,2.2),(2.25,2.7,1.8),M)
  tapered(s,(x*.65,y*.75,12),(x,y,11),(2.25,2.7,1.8),(1.6,2.0,1.45),LIGHT)
 drape(s,10,39,-1,1,M,True,lean=3.2,twist=1.5)
 ribbons(s,[(2,55,2),(7,45,5),(10,32,9),(12,20,11),(7,11,11)],M,4.5,1.45,8)
 arm(s,(-6,54,0),(-10,45,-7),(-5,46,-11),M,M);arm(s,(10,54,0),(13,55,-5),(7,64,-7),M,M)
 return s

def demeter(s):
 plinth(s);hip=(0,35,2);sh=(-1,56,1);hc=(-2,68,0)
 body(s,hip,sh,hc,((-7,24,-5),(-7,8,-6)),((5,23,5),(6,8,5)),M,M,True,True,False,False,True)
 drape(s,10,39,0,2,M,True,lean=-2.5,twist=1.5)
 ribbons(s,[(2,55,3),(6,46,7),(11,34,11),(15,24,10),(8,12,7)],M,4.2,1.6,8)
 arm(s,(-9,55,1),(-13,43,-5),(-12,37,-11),M,M,True);arm(s,(7,55,1),(11,45,-6),(6,44,-12),M,M)
 # Bundle of sculpted wheat, larger than tiny previous grains and fused to her arms.
 for j in range(5):
  x=-13+j*2.2;top=63+math.cos(j*.85)*5;rod(s,(x+2,30,-11),(x,top,-12),STONE,.8)
  for i in range(5):
   yy=top-1.7*i;s.ell(x-1,yy,-12,1.15,1.6,1.1,GOLD);s.ell(x+1,yy-.9,-12,1.15,1.6,1.1,GOLD)
 s.ell(-9,37,-11,5.5,2.8,2,'stone_dark')
 return s

def hestia(s):
 plinth(s);hip=(0,35,1);sh=(0,54,2);hc=(0,66,-1)
 body(s,hip,sh,hc,((-5,23,-4),(-5,8,-4)),((5,23,4),(5,8,3)),M,M,True,True,False,False,False)
 # Cloaked hearth keeper, face under shawl, broad low crescent of drapery.
 drape(s,9,39,0,1,M,True,lean=1.5,twist=1.1)
 ribbons(s,[(-4,62,3),(-6,53,5),(-9,42,7),(-12,24,11),(-9,11,10)],M,3.2,1.65,7)
 ribbons(s,[(4,62,3),(6,53,5),(9,42,7),(12,24,11),(9,11,10)],M,3.2,1.65,7)
 s.ell(0,71,1,6.0,3.7,6.1,M)
 for side in (-1,1):tapered(s,(side*5,68,0),(side*6,56,4),(2.1,2.4,2.35),(2.1,2.7,2.8),M)
 arm(s,(-8,53,2),(-12,45,-5),(-6,40,-13),M,M);arm(s,(8,53,2),(12,45,-5),(6,40,-13),M,M)
 # Wide bowl and stylized monochrome carved rising fire.
 s.ell(0,41,-12,7.5,3.7,4.7,STONE);s.ell(0,43,-12,7.1,1.2,4.1,GOLD)
 for x,y,z,rx,ry,rz in [(0,50,-12,2.9,7.5,2.9),(-3.1,47,-12,2.4,5.0,2.5),(3.2,47,-12,2.5,4.7,2.4),(1,55,-11,1.7,4.0,1.5)]:s.ell(x,y,z,rx,ry,rz,LIGHT)
 return s

def dionysus(s):
 plinth(s);hip=(1,35,1);sh=(-1,55,1);hc=(-2,67,-1)
 body(s,hip,sh,hc,((-7,22,-7),(-8,8,-8)),((8,23,4),(8,8,5)),M,M,False,False,False,True,True)
 drape(s,17,39,1,1,M,False,lean=3.5,twist=1.7)
 ribbons(s,[(7,55,4),(12,47,7),(13,33,11),(9,16,10)],M,4.6,1.6,8)
 arm(s,(-10,54,1),(-14,44,-4),(-16,46,-8),M,None,True);arm(s,(8,54,1),(13,47,-3),(12,59,-10),M,None,True)
 # Thyrsus and raised drinking cup, crown of ivy relief and grape cluster on vine.
 rod(s,(-16,7,-9),(-16,69,-9),STONE,1.1);s.ell(-16,72,-9,3.4,4.8,3.8,DARK)
 s.ell(12,62,-10,4.6,3.2,3.4,STONE);s.ell(12,63.6,-10,4.8,1.1,3.6,GOLD);rod(s,(12,59,-10),(12,61,-10),MID,1.1)
 for j in range(18):
  a=j*math.tau/18;s.ell(hc[0]+5.3*math.sin(a),hc[1]+4.7,hc[2]+5.3*math.cos(a),1.5,1.0,1.35,STONE)
 for j in range(9):
  x=-15+1.4*(j%3);y=20-j*.9;s.ell(x,y,-8,1.25,1.45,1.35,DARK)
 return s

def chaos(s):
 # No orb or mask: starfield humanoid with faceless eyes, reference's torn void aura and broad frame.
 plinth(s)
 hip=(0,35,2);sh=(0,55,0);hc=(0,68,-1)
 leg(s,(-5,35,3),(-8,23,-5),(-8,8,-9),'void');leg(s,(5,35,3),(8,23,4),(8,8,5),'void')
 torso(s,hip,sh,'black',False,False,'void')
 for side in (-1,1):
  s.ell(side*7,52,0,6.2,7.8,6.4,'void');s.ell(side*4.5,51,-4.5,5,4.2,3.2,'void');s.ell(side*6,47,4,4.5,6.0,4.9,'void')
  s.ell(side*3,57,1,5.4,4.2,5.1,'black')
 arm(s,(-11,54,0),(-15,44,-3),(-14,33,-6),'void');arm(s,(11,54,0),(15,45,-4),(11,51,-12),'void')
 # A single dark cosmic energy orb held in the raised palm, per the user's correction.
 s.ell(11,56,-12.0,5.9,5.9,5.9,'cosmic')
 s.ell(11,56,-14.1,5.0,5.1,4.0,'void')
 for j in range(35):
  a=j*math.tau/35;s.ell(11+5.35*math.sin(a),56+5.35*math.cos(a),-12.6,.78,.8,.82,'purple')
 for j in range(24):
  a=j*.49;r=4.6-j*.15;s.ell(11+r*math.cos(a),56+r*math.sin(a),-17.3,.63,.7,.62,'violet_glow')
 s.ell(11,56,-17.9,1.2,1.2,.58,'stellar')
 tapered(s,(0,58,0),(0,66,-1),(4.2,4.0,4.2),(3.7,4.4,4.1),'black')
 s.ell(0,68,0,6.2,8.6,6.5,'black');s.ell(0,66,-2,4.9,6.0,4.5,'void')
 # Purple eye glow in otherwise featureless black face, no hood rim.
 for side in (-1,1):
  s.ell(side*2.7,69,-5.8,1.85,.77,1.0,'violet_glow');s.ell(side*2.7,69,-6.5,.9,.52,.55,'stellar')
 # Ragged cosmic tendrils grow from outline and taper, leaving sculptured body readable.
 for side in (-1,1):
  for j in range(6):
   y=40+j*5;x=side*(6+2.6*math.sin(j*.67));end=(side*min(19,12+j*.9),y+4+2.6*math.sin(j*2),3+j*.37)
   tapered(s,(x,y,3),end,(1.8,2.3,2.1),(.45,.9,.55),'void' if j%2 else 'cosmic')
  for j in range(4):
   x=side*(3+j*1.0);tapered(s,(x,71+j*.25,2),(side*(5+j*1.35),77+j*.55,3+j),(1.7,2.0,2.1),(.45,.65,.65),'cosmic' if j%2 else 'black')
 # Scattered star points on the actual sculpted surface (not a floating particle mesh).
 # Dark patella and toe surfaces, no pale highlights on Chaos.
 for x,y,z in [(-8,23,-6),(8,23,3),(-8,6,-15),(8,6,-1)]:s.ell(x,y,z,3.65,3.5,3.5,'void')
 rng=random.Random(772)
 for _ in range(12000):
  x=rng.randrange(-18,18);y=rng.randrange(13,78);z=rng.randrange(-18,18)
  if s.get(x,y,z) and any(not s.get(x+dx,y+dy,z+dz) for dx,dy,dz in ((1,0,0),(-1,0,0),(0,0,1),(0,0,-1))):s.set(x,y,z,'stellar' if rng.random()<.14 else 'violet_glow' if rng.random()<.22 else 'nebula')
 return s

def cronus(s):
 # Reference image: one knee thrust forward, older Titan with long windswept hair/beard,
 # raised open hand beneath a cosmic disc and lowered arm gripping curved blade. No throne.
 plinth(s);rock(s,-3,11,9,14,8.0,9,STONE);rock(s,8,9,8,9,4.8,7,DARK)
 hip=(0,33,3);sh=(-2,54,0);hc=(-1,65,-2)
 body(s,hip,sh,hc,((-7,20,4),(-8,8,4)),((9,39,-12),(9,12,-12)),M,M,False,False,True,True,True)
 # Giant Titan torso: sculpted shoulder/deltoid relief, prominent split pectorals and defined abdominal blocks.
 for side in (-1,1):
  s.ell(-2+side*9.0,52.7,-.5,5.7,6.3,6.1,M)
  s.ell(-2+side*4.6,50.3,-4.7,5.0,4.1,3.3,MID)
  s.ell(-2+side*4.6,51.2,-5.35,4.65,3.05,2.8,LIGHT)
  s.ell(-1.5+side*6.2,44.5,-2.9,3.55,6.2,3.5,MID)
  for j in range(3):
   yy=46-j*3.55; xx=-1.0+side*(2.65-.28*j)
   s.ell(xx,yy,-4.5,2.45,1.95,2.05,MID)
   s.ell(xx,yy+.30,-5.2,2.1,1.48,1.7,M)
  s.ell(-1.5+side*6.0,37.8,-2.3,2.9,4.6,2.6,M)
 s.ell(-13.2,49,-1.7,4.4,5.7,4.3,M);s.ell(10,58,0,4.5,5.1,4.2,M)
 # Large visible raised thigh and patella, hip wrap and windswept mantle behind.
 s.ell(7.6,35,-5.6,5.8,6.6,8.8,M);s.ell(9,38,-11.5,5.2,5.3,4.8,LIGHT);s.ell(8.5,28,-11,4.1,7.4,3.9,MID);s.ell(8.4,29,-12.4,3.5,6.4,2.8,M)
 drape(s,25,36,0,3,STONE,False,lean=-1,twist=1.7)
 ribbons(s,[(0,36,2),(-5,31,6),(-10,24,10),(-13,15,13)],STONE,4,1.5,7)
 # Older figure's particularly long, separately carved flowing locks and beard.
 hairflow(s,hc,LIGHT,-1,long=True,beard=True)
 for j in range(6):
  xx=hc[0]-3+j*1.3; yy=61-j*.25;tapered(s,(xx,yy,-5),(xx+5,58-j*.2,-8),(1.55,1.7,1.6),(1.5,1.55,1.5),LIGHT);tapered(s,(xx+5,58-j*.2,-8),(xx+10,56.5+j*.65,-8),(1.5,1.55,1.5),(.5,.75,.75),LIGHT)
 for j in range(4):tapered(s,(-5,69-j*1.2,2),(-15+j*.3,63-j*.7,6+j*.7),(1.25,1.5,1.4),(.5,.65,.7),LIGHT)
 # Raised arm bends overhead like the artwork: open palm upwards, other fist grips scythe.
 arm(s,(-11,53,0),(-15,44,-5),(-14,34,-10),M,None,True)
 arm(s,(8,54,0),(13,63,0),(10,72,-2),M,None,False)
 s.ell(10,73,-2,2.8,2.3,3.25,M)
 for i in range(4):tapered(s,(8+i*1.4,73,-3),(8+i*1.4,76,-5),(1,1.2,1.2),(.65,.88,.8),M)
 for x,y,z in [(-14,35,-10),(11,66,-1)]:s.ell(x,y,z,3.25,2.3,3.2,STONE)
 # Massive curved scythe crosses in front of body and projects downward to one side.
 rod(s,(-19,41,-12),(-11,30,-13),STONE,1.4);rod(s,(-11,30,-13),(-4,20,-15),STONE,1.5)
 for j in range(34):
  t=j/33;x=-4-14*t;y=20-13*t+5*math.sin(t*math.pi);z=-15-2*t
  s.ell(x,y,z,3.2*(1-t)+.35,3.0*(1-t)+.35,1.6*(1-t)+.3,'silver')
  if t<.86:s.ell(x+.4,y+1.7,z+.5,2.1*(1-t)+.3,1.4*(1-t)+.3,1.3*(1-t)+.3,'stone_dark')
 for j in range(16):
  a=j*math.pi/15;s.ell(-4-5*math.sin(a),20+5*math.cos(a),-15,1.35-.55*j/15,1.6-.65*j/15,1.2,'silver')
 # Small galaxy-disc carved above the open palm; solid connection at palm, not a handheld orb.
 s.ell(10,77,-1,8.0,1.25,6.6,'cosmic');s.ell(10,77.5,-1,6.6,.8,5.25,'void')
 for j in range(19):
  a=j*.65;r=6.3*(1-j/22);s.ell(10+r*math.cos(a),78,-1+r*.8*math.sin(a),.95,.65,.85,'stellar')
 return s

def ananke(s):
 # Ananke is the primordial embodiment of necessity and fate. This is the user's cosmic-goddess visual reference, not Gaia.
 from gaia_prototype import build_gaia as prototype_cosmic_goddess
 prototype_cosmic_goddess(s)
 # Fate threads: fine concentric arcs around the globe, anchored in her garment and hands.
 for side in (-1,1):
  for i in range(19):
   t=i/18;a=t*math.pi;x=side*(14-8*math.sin(a));y=44+2.8*math.sin(a);z=-6-7*t
   s.ell(x,y,z,.8,.72,.95,'silver')
 return s

def build(Sculpt,g):
 s=Sculpt()
 if g=='ananke':return ananke(s)
 if g in ('zeus','poseidon','hades'):return hero(s,g)
 return {'athena':athena,'hera':hera,'ares':ares,'hephaestus':artisan,'hermes':hermes,'apollo':apollo,'artemis':artemis,'aphrodite':aphrodite,'demeter':demeter,'hestia':hestia,'dionysus':dionysus,'chaos':chaos,'cronus':cronus}[g](s)
