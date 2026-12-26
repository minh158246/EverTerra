"""Original organic sculptural reinterpretations at 1/8-block voxel resolution.
The volumetric lofts, musculoskeletal forms and curved fabric folds are original.
Classical iconography and the seated Zeus temple sculpture are the references.
"""
import math,random

def lerp(a,b,t):return a+(b-a)*t
def profile(points,y):
 for a,b in zip(points,points[1:]):
  if a[0]<=y<=b[0]:
   t=(y-a[0])/(b[0]-a[0]);t=t*t*(3-2*t)
   return tuple(lerp(a[i],b[i],t) for i in range(1,len(a)))
 return points[0][1:] if y<points[0][0] else points[-1][1:]

def loft(s,points,mat,folds=0,twist=0,amplitude=.9,shadow=None):
 # points are (height, centerX, centerZ, radialX, radialZ)
 # radii ripple tangentially, yielding sculpted fabric relief at every angle, not flat stripes.
 for y in range(math.floor(points[0][0]),math.ceil(points[-1][0])):
  cx,cz,rx,rz=profile(points,y+.5)
  if min(rx,rz)<=0:continue
  for z in range(max(-20,int(math.floor(cz-rz-amplitude-1))),min(20,int(math.ceil(cz+rz+amplitude+1)))):
   for x in range(max(-20,int(math.floor(cx-rx-amplitude-1))),min(20,int(math.ceil(cx+rx+amplitude+1)))):
    a=(x+.5-cx)/rx;b=(z+.5-cz)/rz;rr=math.hypot(a,b);theta=math.atan2(b,a)
    ripple=0
    if folds:
     phase=theta*folds+(y*.075+twist)*math.sin(theta*2+.3)+.42*math.sin(y*.17+theta*3)
     ripple=(.74*math.sin(phase)+.26*math.sin(phase*2+.8))*amplitude/min(rx,rz)
    if rr<=1+ripple:
     use=mat
     if shadow and folds and rr>.82 and ripple<-.06 and (x+y+z)%4!=0:use=shadow
     s.set(x,y,z,use)

def tapered(s,a,b,r0,r1,mat):
 n=max(1,math.ceil(math.dist(a,b)*1.4))
 if isinstance(r0,(int,float)):r0=(r0,r0,r0)
 if isinstance(r1,(int,float)):r1=(r1,r1,r1)
 for i in range(n+1):
  t=i/n;xyz=[lerp(a[j],b[j],t) for j in range(3)]
  radii=[lerp(r0[j],r1[j],t) for j in range(3)]
  s.ell(*xyz,*radii,mat)

def plinth(s,kind='round'):
 if kind=='throne':
  s.box(-18,0,-18,18,2,18,'stone_dark')
  s.box(-17,2,-17,17,4,17,'stone')
  s.box(-16,4,-16,16,6,16,'marble')
  for x in range(-12,13,6):s.ell(x,4,-17.2,1.7,1.25,.7,'gold')
 else:
  s.ell(0,1,0,18,2,17.8,'stone_dark')
  s.ell(0,2.8,0,17,1.9,16.6,'stone')
  s.ell(0,4.3,0,15.8,1.9,15.4,'marble')

def foot(s,ankle,side,stone='marble'):
 x,y,z=ankle
 s.ell(x,y-.8,z-1.9,3.5,2.4,5.8,stone)
 s.ell(x,y-1.3,z-5.15,3.2,1.8,2.4,stone)
 # slight toe definition and heel; soles rest on plinth.
 for i in range(4):
  s.ell(x+side*(i-1.5)*1.35,y-1.9,z-6+.15*i,.86,1.1,1.45,'marble_high')
 s.ell(x,y+.55,z+1.6,2.4,2.6,2.6,stone)

def leg(s,hip,knee,ankle,stone='marble'):
 tapered(s,hip,knee,(4.3,4.9,4.2),(3.05,3.2,3.25),stone)
 # thigh front, patella, calf (sculpted asymmetrically on the outside/back).
 x,y,z=knee;s.ell(x,y,z-1.0,3.0,3.3,2.7,'marble_high')
 tapered(s,knee,ankle,(3.0,3.4,3.2),(1.95,2.4,2.2),stone)
 t=.48;s.ell(lerp(knee[0],ankle[0],t),lerp(knee[1],ankle[1],t),lerp(knee[2],ankle[2],t)+.85,2.7,4.8,3.1,stone)
 foot(s,ankle,-1 if hip[0]<0 else 1,stone)

def hand(s,pos,grip=False,stone='marble'):
 x,y,z=pos;s.ell(x,y,z,2.15,2.65,2.25,stone)
 # knuckles carved as short rounded prominences
 for j in range(3):
  s.ell(x-1.05+j*1.05,y-1.5,z-1.2,.76,1.15,1.05,stone)
 if grip:s.ell(x+1.0,y+.2,z-1.7,.95,1.7,1.0,'marble_high')

def arm(s,shoulder,elbow,wrist,stone='marble',cloth=None,grip=False):
 x,y,z=shoulder;s.ell(x,y,z,3.7,4.2,3.8,cloth or stone)
 tapered(s,shoulder,elbow,(3.05,3.6,3.25),(2.2,2.5,2.35),cloth or stone)
 # front biceps and rear triceps
 t=.5
 mx,my,mz=(lerp(shoulder[i],elbow[i],t) for i in range(3))
 s.ell(mx,my,mz-1,2.6,3.7,2.25,cloth or stone)
 s.ell(mx,my+.3,mz+1,2.4,3.2,2.4,cloth or stone)
 x,y,z=elbow;s.ell(x,y,z,2.4,2.35,2.5,stone)
 tapered(s,elbow,wrist,(2.4,2.9,2.6),(1.55,1.8,1.8),stone)
 hand(s,wrist,grip,stone)

def torso(s,hip,shoulder,stone='marble',feminine=False,clothed=False,cloth='marble'):
 hx,hy,hz=hip;sx,sy,sz=shoulder
 d=4.4 if feminine else 5.7
 w=7.7 if feminine else 9.4
 pts=[(hy-5,hx,hz,7.6,4.7),(hy+1,hx,hz,7.8,5.0),(hy+7,lerp(hx,sx,.30),lerp(hz,sz,.30),6.4,4.7),
      (sy-11,lerp(hx,sx,.65),lerp(hz,sz,.65),7.5,d),(sy-4,sx,sz,w,d+.2),(sy,sx,sz,w-1.2,d-.1),
      (sy+3,sx+.3,sz,5.1,3.8),(sy+5,sx+.5,sz,3.0,3.2)]
 pts=sorted(pts,key=lambda p:p[0])
 loft(s,pts,cloth if clothed else stone,folds=6 if clothed else 0,twist=1.1,amplitude=.5,shadow='marble_shadow' if clothed else None)
 if not clothed:
  # pectoral and abdominal forms broadly modelled; shoulder blades and spine behind.
  for sign in (-1,1):
   s.ell(sx+sign*3.5,sy-4.2,sz-4.0,3.9,3.0,2.5,stone)
   s.ell(sx+sign*3.6,sy-4.7,sz+4.0,3.5,4.0,2.3,stone)
   s.ell(lerp(hx,sx,.6)+sign*2.1,sy-10.5,lerp(hz,sz,.65)-4.2,2.7,4.8,1.65,stone)
  s.ell(sx,sy-6,sz+5.0,1.55,7.0,1.2,'marble_high')
  # subtle oblique muscle, not rectangular abs
  for i in range(3):
   yy=sy-8-i*3.1
   for sign in (-1,1):s.ell(lerp(hx,sx,.6)+sign*1.8,yy,lerp(hz,sz,.65)-4.5,1.8,1.55,1.2,stone)

def drape(s,y1,y2,hx,hz,cloth='marble',full=True,lean=0,twist=0):
 if full:
  pts=[(y1,hx+lean*.8,hz,12.2,7.7),(y1+5,hx+lean*.68,hz+1.2,11.4,7.0),(y1+12,hx+lean*.4,hz,10.2,6.5),
    (y2-3,hx,hz,7.7,5.6),(y2,hx,hz,7.1,5.2)]
 else:
  pts=[(y1,hx+lean*.7,hz+.5,9.9,6.8),(y1+4,hx+lean*.5,hz+.3,9.5,6.5),(y2-3,hx,hz,7.7,5.6),(y2,hx,hz,7.2,5.4)]
 loft(s,sorted(pts,key=lambda p:p[0]),cloth,folds=9,twist=twist,amplitude=1.2,shadow='marble_shadow' if cloth=='marble' else 'stone_dark')
 # Vertical overfolds flare to one side, creating differing silhouettes front/rear.
 for side in (-1,1):
  if not full and side!=1:continue
  tapered(s,(hx+side*5,y2-1,hz-4),(hx+side*8+lean*.5,y1+2,hz-4.5),(1.25,2.7,1.45),(1.65,2.2,1.55),cloth)

def cloak(s,shoulder,hip,mat='marble',side=-1,long=True):
 sx,sy,sz=shoulder;hx,hy,hz=hip
 bottom=9 if long else 28
 # The cape runs behind the figure, with an irregular hem, curvature and vertical fabric waves.
 for y in range(bottom,sy+2):
  t=(y-bottom)/(sy+2-bottom)
  cx=lerp(hx+side*4,sx+side*3,t)
  width=lerp(11.5,6.5,t)
  cz=lerp(hz+10.0,sz+4.5,t)
  for x in range(max(-19,int(cx-width)),min(19,int(cx+width)+1)):
   u=(x-cx)/width
   if abs(u)>1:continue
   if y<bottom+4 and abs(u)>.78+((y-bottom)*.04):continue
   # waves sculpt all over the cape and curved around the shoulders.
   z=cz+2.3*(1-u*u)+1.1*math.sin(x*.67+y*.09)+.48*math.sin(x*1.27-y*.1)
   z=min(17.0,z)
   s.ell(x+.5,y+.5,z,1.45,1.0,1.7+(.5*(1-t)),mat)
 # Gathered mantle around one shoulder, draped diagonally across visible chest and back.
 tapered(s,(sx+side*5,sy+1,sz),(sx+side*8,sy-6,sz+3),(3,2.1,3),(2.1,2.5,2.4),mat)
 # The rolled fold sweeps diagonally down the front.
 p=(sx+side*6,sy-.3,sz-3.0);mid=(sx+side*1.5,sy-9,sz-5.6);end=(hx-side*5,hy+2,hz-4)
 tapered(s,p,mid,(1.8,2.2,1.7),(1.5,2,1.6),mat)
 tapered(s,mid,end,(1.5,2,1.6),(1.55,2,1.6),mat)

def head(s,center,stone='marble',hair='stone_shadow',beard=False,female=False,tilt=0,turn=0,veil=False):
 cx,cy,cz=center
 # Sloping neck, trapezius attaches head to shoulders, full back skull.
 tapered(s,(cx-.4,cy-10,cz+.4),(cx,cy-4,cz),(3.0,2.7,3.2),(2.8,3.5,3.1),stone)
 s.ell(cx,cy+1.2,cz+1.6,5.55,6.5,5.9,stone)
 s.ell(cx+tilt*.3,cy-2.9,cz-1.15,4.7 if not female else 4.1,4.65,4.5,stone)
 # strong cheekbones and tapered jaw, ear relief and chin.
 for side in (-1,1):
  s.ell(cx+side*3.0,cy-.5+tilt*side*.35,cz-3.1,2.3,2.6,2.6,stone)
  s.ell(cx+side*5.05,cy-.5,cz+.65,1.25,2.35,1.75,stone)
  s.ell(cx+side*4.7,cy-.65,cz-.3,.75,1.2,.85,'marble_shadow')
 s.ell(cx+turn*.45,cy-4.75,cz-2.15,2.7,2,2.75,stone)
 # pronounced nose with rounded bridge, recessed eye ridges. Eyes kept stone-toned.
 s.ell(cx+turn*.75,cy+.4,cz-4.62,1.25,2.85,1.65,stone)
 s.ell(cx+turn*.9,cy-1.5,cz-5.3,1.4,1.3,1.8,'marble_high')
 for side in (-1,1):
  x=cx+side*2.65+turn*.36;y=cy+1.25+tilt*side*.35
  s.ell(x,y+.8,cz-4.3,2.05,1.1,1.4,stone)
  s.ell(x,y-.2,cz-4.95,1.65,.78,.75,'marble_shadow')
  s.ell(x+.12,y-.12,cz-5.31,.77,.45,.38,'marble_high')
 s.ell(cx+turn*.4,cy-3.5,cz-4.3,2.2,.75,1.45,'stone_shadow')
 s.ell(cx+turn*.4,cy-4.05,cz-4.38,2.0,.58,1.05,stone)
 # Hair wraps across the rear skull, not merely a front decal.
 s.ell(cx,cy+4.2,cz+1.8,5.8,3.6,5.8,hair)
 s.ell(cx,cy+1.1,cz+4.4,5.5,5.3,3.3,hair)
 rng=random.Random(int((cx+cy+cz)*100+52))
 for side in (-1,1):
  for i in range(6):
   a=-.2+i*.48;x=cx+side*(3.7+.75*math.sin(a));yy=cy+4.5-i*.35;zz=cz-2.5+i*1.3
   s.ell(x,yy,zz,1.75+rng.random()*.45,1.8,1.7+rng.random()*.4,hair)
  for j in range(3):
   x=cx+side*(3.8-j*.2);y=cy-1.5-j*1.7;z=cz+3.2+j*.8
   s.ell(x,y,z,1.7,2.0,2.25,hair)
 if beard:
  s.ell(cx,cy-3.5,cz-2.1,4.5,4.9,3.2,hair)
  for i in range(7):
   x=cx+(i-3)*1.15;y=cy-4.7+abs(i-3)*.4;z=cz-4.0+abs(i-3)*.15
   s.ell(x,y,z,1.2,2.25,1.75,hair)
  s.ell(cx-1.6,cy-2.8,cz-5.4,2,1.0,.95,hair)
  s.ell(cx+1.6,cy-2.8,cz-5.4,2,1.0,.95,hair)
 if veil:
  s.ell(cx,cy+4.4,cz+2.2,6.3,3.2,6.1,'marble_high')
  for side in(-1,1):
   tapered(s,(cx+side*5,cy+4,cz+2),(cx+side*6.2,cy-10,cz+4),(1.5,2.3,2.4),(2,3,2.8),'marble_high')

def diadem(s,c):
 x,y,z=c
 for i in range(18):
  a=i*math.tau/18;xx=x+5.6*math.sin(a);zz=z+5.1*math.cos(a);s.ell(xx,y+3.3,zz,1.05,.9,1.03,'gold_muted')
 for xx,h in [(-4,1),(-2,2),(0,2.8),(2,2),(4,1)]:s.ell(x+xx,y+4.4+h*.35,z-4.1,1.05,1.25+h*.22,.8,'gold_muted')

def helmet(s,c,crest=True):
 x,y,z=c;s.ell(x,y+4.1,z+1.2,6.1,4.1,5.7,'stone_dark')
 s.ell(x,y+3.7,z-2.2,5.5,1.1,3.5,'bronze')
 for side in (-1,1):
  tapered(s,(x+side*5,y+2,z),(x+side*5,y-5,z+.2),(1.2,2.0,2.1),(1.1,1.7,1.7),'stone_dark')
 if crest:
  for dz in range(-4,7):
   t=(dz+4)/10;s.ell(x,y+6.5+1.4*math.sin(t*math.pi),z+dz,1.8,2.1,1.35,'marble_shadow')
  s.ell(x,y+6.8,z,1.2,1.8,5,'gold_muted')

def rod(s,a,b,mat='gold_muted',radius=1.1):
 tapered(s,a,b,radius,radius,mat)

def shield(s,x,y,z,gorgon=False):
 s.ell(x,y,z,7.4,9.1,3.0,'stone_dark')
 s.ell(x,y,z-1.55,6.9,8.5,2.0,'gold_muted')
 s.ell(x,y,z-2.6,5.8,7.3,1.55,'stone')
 s.ell(x,y,z-3.5,2.4,2.7,1.3,'marble_high')
 if gorgon:
  for side in(-1,1):
   for j in range(3):
    yy=y+(j-1)*2.0
    tapered(s,(x+side*1.4,yy,z-4),(x+side*3.5,yy+1.0,z-3.4),.7,.7,'bronze')
  s.ell(x,y-1,z-4.2,1.4,1.5,1.05,'marble')
 # carved concentric ring fragment
 for i in range(14):
  a=i*math.tau/14;s.ell(x+5.3*math.cos(a),y+6.6*math.sin(a),z-2.7,.65,.85,.7,'marble_high')

def throne(s,mat='stone',dark='stone_dark',trim='gold_muted',hades=False):
 # true deep chair: visible sides, rear, seat, forward projecting knees.
 s.box(-15,7,1,15,12,17,dark)
 s.box(-15,12,2,15,26,17,mat)
 s.box(-16,25,-1,16,29,17,'marble_shadow' if hades else 'marble_high')
 # tall rear back as stepped arch, with rear sculpted panel and inset relief
 for y in range(29,72):
  t=(y-29)/43;rx=14.7-2.4*t
  s.ell(0,y+.5,15.4,rx,1.1,3.6,mat)
 for side in(-1,1):
  s.box(side*14-2,7,8,side*14+2,32,16,dark)
  s.ell(side*14,36,7,3.1,2.8,9.1,mat)
  tapered(s,(side*13,28,15),(side*13,69,15),(3,2,3),(2.75,2.5,2.9),dark)
  s.ell(side*13,70,15,3.5,3.3,3.4,trim)
  # rear carved fluted columns.
  for j in (-1,0,1):tapered(s,(side*8+j*1.65,31,18),(side*7+j*1.4,66,18),(.5,2,.65),(.65,2,.7),mat)
 s.ell(0,71,15.7,11.5,3.7,3.6,mat)
 s.ell(0,60,18.6,5.2,7.2,1.15,trim)
 s.ell(0,60,19.1,3.5,5.2,.8,dark)
 # low step in front and carved front-panel relief
 s.box(-11,6,-11,11,8,-3,mat)
 for x in (-10,-5,0,5,10):s.ell(x,15,.9,1.05,6,.75,dark)

def seated(s,g):
 dark=g=='hades';stone='stone' if dark else 'marble';fabric='stone_dark' if dark else 'marble'
 plinth(s,'throne')
 throne(s,'stone_dark' if dark else 'stone','void' if dark else 'stone_dark','silver' if dark else 'gold_muted',dark)
 hip=(0,32,4);shoulder=(-1.4 if not dark else 1.2,56,7.2);hc=(shoulder[0]-.6,68,6.3)
 # Massive forward knees in true 5-block-depth space, rather than a flat standing sprite.
 leg(s,(-5.4,33,5),(-7.4,29,-10.3),(-8.1,10,-12.6),stone)
 leg(s,(5.5,33,5),(7.4,30,-10.8),(8.3,10,-11.8),stone)
 torso(s,hip,shoulder,stone,False,dark,fabric)
 # lap drapery follows both thigh contours, hangs over bends, and gathers behind the seat.
 for side in (-1,1):
  x=side*6.8
  tapered(s,(side*4.8,34,3.9),(x,29,-10.9),(6.1,4.5,5.9),(5.3,4.9,5.9),fabric)
  s.ell(x,27.9,-11.0,5.6,6.2,5.1,fabric)
  for i in range(4):
   dx=(i-1.5)*2
   tapered(s,(side*5+dx,37,2),(x+dx,31,-10),(1.3,1.15,1.65),(1.15,1.6,1.3),fabric)
   tapered(s,(x+dx,30,-13),(x+dx*.85,18,-13.2),(1.1,1.65,1.3),(.9,1.65,1.1),fabric)
 cloak(s,shoulder,hip,fabric,-1,False)
 head(s,hc,stone,'stone_shadow' if not dark else 'void',True,False,-.5,-.6,dark)
 if dark:
  s.ell(hc[0],hc[1]+3,hc[2]+2,6.8,4.0,6.2,'stone_dark')
  for side in(-1,1):tapered(s,(hc[0]+side*5,72,7),(hc[0]+side*7,55,10),(1.9,2,2.2),(2.1,3,2.8),'stone_dark')
  arm(s,(-10,55,7),(-14,44,4),(-15,37,-4),stone,'stone_dark',True)
  arm(s,(10,55,7),(14,43,5),(14,41,-5),stone,'stone_dark',False)
  rod(s,(-16.5,8,-6),(-16.5,71,-6),'stone_dark',1.1)
  rod(s,(-19,69,-6),(-14,69,-6),'silver',.85)
  for x in(-18.3,-14.4):rod(s,(x,69,-6),(x,76.8,-6),'silver',.75)
 else:
  # Zeus holds the gleaming thunderbolt upright, with bent arm extended forward.
  arm(s,(-10.6,55,6),(-15,44,0),(-15.6,51,-8),stone,None,True)
  arm(s,(8,55,7),(13,43,5),(14,38,-6),stone,None,False)
  rod(s,(-15.5,29,-8.5),(-16.1,72,-8.5),'gold_muted',.85)
  for a,b in [((-16,56,-8.5),(-12.7,62,-8.5)),((-12.7,62,-8.5),(-16,62,-8.5)),((-16,62,-8.5),(-14.7,72,-8.5)),((-14.7,72,-8.5),(-19,65.3,-8.5)),((-19,65.3,-8.5),(-16,65.3,-8.5))]:
   rod(s,a,b,'gold_light',1.25)
  diadem(s,hc)
 return s

def standing(s,g):
 female=g in ('athena','hera','hestia','artemis','aphrodite','demeter')
 long=female
 mighty=g in ('poseidon','cronus','ares')
 armored=g in ('athena','ares','hephaestus','hera','hestia','demeter','artemis')
 stone='stone' if g=='cronus' else 'marble'
 cloth='stone' if g in ('cronus','ares','hephaestus') else 'marble_high' if g in ('hera','hestia','athena') else 'marble'
 beard=g in ('poseidon','hephaestus','cronus','dionysus')
 configs={
 'poseidon':((1,35,1),(-1,55,-2),(0,68,-2),(-8,10,-11),(9,10,6)),
 'athena':((-1,35,1),(1,56,0),(1,68,-1),(-6,10,-4),(6,10,3)),
 'apollo':((2,35,0),(-1,55,-1),(0,67,-2),(-7,10,-8),(6,10,5)),
 'hermes':((-1,35,-1),(2,55,0),(3,67,-1),(-6,10,2),(6,10,-9)),
 'hera':((0,35,1),(-2,56,2),(-2,68,2),(-5,10,-7),(6,10,2)),
 'hestia':((0,35,1),(0,55,2),(0,67,0),(-5,10,-4),(5,10,-4)),
 'ares':((1,35,1),(0,56,-1),(-1,68,-2),(-7,10,-7),(6,10,5)),
 'artemis':((-1,35,1),(1,55,0),(1,67,-1),(-7,10,4),(6,10,-8)),
 'hephaestus':((2,34,2),(-1,54,-1),(0,66,-2),(-6,10,-6),(7,10,3)),
 'aphrodite':((-1,35,1),(2,55,0),(3,67,-1),(-6,10,-1),(6,10,-7)),
 'demeter':((0,35,1),(-1,56,1),(-2,68,0),(-6,10,-5),(5,10,4)),
 'dionysus':((2,35,0),(-1,55,2),(-2,67,2),(-6,10,-8),(7,10,4)),
 'cronus':((2,35,2),(0,55,-1),(-1,68,-2),(-9,10,-10),(8,10,5)),
 }
 hip,shoulder,hc,left,right=configs[g]
 # Feet meet the actual upper plinth at y=6; do not leave a floating air seam.
 left=(left[0],8,left[2]);right=(right[0],8,right[2])
 plinth(s)
 for side,ank in [(-1,left),(1,right)]:
  hip0=(hip[0]+side*4.75,hip[1],hip[2])
  knee=(lerp(hip0[0],ank[0],.54)+side*.65,22,lerp(hip0[2],ank[2],.53)-1.2)
  leg(s,hip0,knee,ank,stone)
 torso(s,hip,shoulder,stone,female,armored,cloth)
 drape(s,9 if long else 24,hip[1]+4,hip[0],hip[2],cloth,long,lean=-2 if hip[0]>0 else 2,twist=hip[0]*.45)
 if g not in ('hestia','apollo','dionysus'):cloak(s,shoulder,hip,cloth,-1 if shoulder[0]<0 else 1,g in ('hera','artemis'))
 head(s,hc,stone,'stone_shadow',beard,female,.45*shoulder[0],.25*shoulder[0],g in ('hera','hestia','demeter'))
 sx,sy,sz=shoulder
 L=(sx-8.6,sy-1,sz);R=(sx+8.6,sy-1,sz)
 if mighty:
  # Broad heroic shoulders, deep pectorals, lats, trapezius and a thick neck.
  L=(sx-10.4,sy-1,sz);R=(sx+10.4,sy-1,sz)
  for side in (-1,1):
   s.ell(sx+side*7.9,sy-3.5,sz,5.2,6.0,6.0,stone)
   s.ell(sx+side*4.6,sy-4.0,sz-4.8,5.1,3.9,3.3,stone)
   s.ell(sx+side*6.4,sy-8.0,sz+2.7,4.0,6.4,4.7,stone)
   s.ell(sx+side*3.9,sy+1.2,sz+.8,4.0,3.2,4.4,stone)
  s.ell(hc[0],hc[1]-7.3,hc[2]+.3,4.1,4.6,4.3,stone)
 if g=='poseidon':
  arm(s,L,(-15,46,-5),(-17,51,-12),stone,None,True)
  arm(s,R,(13,45,0),(14,35,-6),stone)
  s.ell(-13,48,-4,3.8,4.6,3.8,stone);s.ell(-16,49,-9,2.8,3.8,2.9,stone)
  s.ell(12,49,-2,4.0,4.9,4.1,stone);s.ell(13,40,-3,3.2,4.6,3.15,stone)
  rod(s,(-16.5,7,-11),(-16.5,71,-11),'bronze',1.38)
  rod(s,(-19,69,-11),(-13,69,-11),'gold_muted',1.05)
  for x,y in [(-19,77),(-16,79),(-13,77)]:
   rod(s,(x,69,-11),(x,y,-11),'gold_muted',.75)
  diadem(s,hc)
 elif g in ('athena','ares'):
  arm(s,L,(-12,47,-5),(-16.5,46,-9),stone,cloth,True)
  arm(s,R,(12,48,-4),(10,42,-11),stone,cloth,True)
  rod(s,(-17,6,-10),(-17,74,-10),'bronze',.85)
  s.ell(-17,75,-10,1.8,4.0,1.5,'silver')
  shield(s,10,39,-13,g=='athena')
  helmet(s,hc)
  s.ell(sx,sy-4,sz-4.5,5.4,4.4,2.1,'stone_dark')
  s.ell(sx,sy-4,sz-6.2,2.4,2.5,1.2,'gold_muted')
 elif g=='apollo':
  arm(s,L,(-12,45,-6),(-6,43,-13),stone)
  arm(s,R,(12,47,-7),(6,49,-13),stone)
  # Lyre as curved open frame in front of torso.
  s.ell(0,42,-12,5.5,4,2.4,'marble')
  for side in(-1,1):
   tapered(s,(side*4,44,-12),(side*6,50,-12),1.05,1.15,'gold_muted')
   tapered(s,(side*6,50,-12),(side*4,56,-12),1.15,.9,'gold_muted')
  rod(s,(-4,55,-12),(4,55,-12),'gold_muted',.8)
  for x in(-3,-1,1,3):rod(s,(x,43,-14),(x,55,-14),'silver',.45)
  diadem(s,hc)
  for i in range(20):
   a=i*math.tau/20;x=hc[0]+6.6*math.sin(a);y=hc[1]+6.6*math.cos(a)
   s.ell(x,y,hc[2]+3.5,.8,1,.85,'gold_muted')
 elif g=='hermes':
  arm(s,L,(-12,47,-4),(-15,48,-9),stone,None,True)
  arm(s,R,(13,43,1),(9,37,-5),stone)
  rod(s,(-16,7,-10),(-16,74,-10),'gold_muted',1.0)
  for off in (0,math.pi):
   for i in range(20):
    y=50+i*1.1;x=-16+2.5*math.sin(i*.54+off);z=-10+2.3*math.cos(i*.54+off);s.ell(x,y,z,.8,1.15,.8,'silver')
  for side in(-1,1):
   tapered(s,(-16,73,-10),(-16+side*3,76,-10),(1,1,1),(1.3,1,.7),'marble_high')
   for i in range(3):tapered(s,(hc[0]+side*4.5,hc[1]+4.7,hc[2]+2),(hc[0]+side*(8+i),hc[1]+7-i,hc[2]+4+i),(.9,1.3,1),(.65,1.15,.7),'marble_high')
   a=left if side<0 else right
   for i in range(2):tapered(s,(a[0]+side*2,a[1]+1,a[2]+2),(a[0]+side*(5+i),a[1]+5-i,a[2]+6),(.8,1,1),(.65,.9,.6),'marble_high')
 elif g in ('hera','demeter'):
  arm(s,L,(-13,47,-3),(-16,44,-8),stone,cloth,True)
  arm(s,R,(13,46,-3),(8,40,-8),stone,cloth)
  diadem(s,hc)
  if g=='hera':
   rod(s,(-16.5,7,-9),(-16.5,74,-9),'bronze',1)
   s.ell(-16.5,75,-9,2.7,3.5,2.7,'gold_muted')
   for i in range(7):
    a=-1.3+i*.42;x=12+5*math.sin(a);y=11+12*math.cos(a)
    tapered(s,(12,10,5),(x,y,11),(1.3,1.3,1.3),(1.4,1.8,1.2),'marble')
    s.ell(x,y,10,1.5,1.9,1.1,'bronze')
  else:
   for j in range(3):
    x=-17+j*1.7;rod(s,(x,7,-9),(x,71-j*2,-9),'bronze',.45)
    for i in range(5):
     yy=62+i*1.6-j*2;s.ell(x-.7,yy,-9,.9,1.35,.75,'gold_muted');s.ell(x+.7,yy+.8,-9,.9,1.35,.75,'gold_muted')
 elif g=='hestia':
  arm(s,L,(-12,46,-4),(-6,43,-13),stone,cloth)
  arm(s,R,(12,46,-5),(6,43,-13),stone,cloth)
  s.ell(0,43,-13,6.7,2.9,3.9,'stone_dark');s.ell(0,44.8,-13,6.1,1.1,3.55,'gold_muted')
  for x,y,z,rx,ry,rz in [(0,49,-13,2.4,5.0,2.8),(-2.6,47,-13,2,3.4,1.8),(2.5,47.5,-13,1.7,3.8,2.1),(1,52,-13,1.25,3.2,1.5)]:s.ell(x,y,z,rx,ry,rz,'flame')
  s.ell(0,48,-14,1.4,3.3,1.5,'firelight')
  diadem(s,hc)
 elif g=='artemis':
  arm(s,L,(-13,48,-6),(-15,50,-11),stone,cloth,True)
  arm(s,R,(13,47,0),(9,39,-5),stone,cloth)
  for i in range(26):
   a=-math.pi/2+i*math.pi/25;x=-15+5*math.cos(a);y=49+15*math.sin(a);s.ell(x,y,-12,.95,1.6,1.05,'gold_muted')
  rod(s,(-15,34,-12),(-15,64,-12),'silver',.45)
  tapered(s,(8,46,7),(7,64,9),(2.4,2.1,2.5),(2,2.1,2.2),'stone_dark')
  s.ell(hc[0],hc[1]+6,hc[2]+3,3.4,1.8,1.2,'silver')
 elif g=='hephaestus':
  arm(s,L,(-12,44,-4),(-12,37,-8),stone,cloth)
  arm(s,R,(13,48,0),(15,58,-7),stone,cloth,True)
  rod(s,(15,50,-7),(15,72,-7),'bronze',1.15)
  s.box(9,67,-10,19,74,-4,'stone_dark')
  s.ell(14,70,-7,5.6,3.2,3.2,'silver')
  s.box(-18,6,-12,-10,9,-4,'stone_dark');s.box(-16,9,-10,-12,13,-6,'stone');s.box(-19,13,-12,-8,16,-4,'silver')
 elif g=='aphrodite':
  arm(s,L,(-11,46,-6),(-7,42,-12),stone)
  arm(s,R,(12,46,-3),(10,36,-6),stone)
  for i in range(12):
   a=-1.35+i*.245;x=16*math.sin(a);y=11+20*math.cos(a)
   tapered(s,(0,9,9),(x,y,13),(1.6,1.8,1.6),(1.7,1.6,1.3),'marble_high')
   tapered(s,(0,9,8),(x,y,11.9),(.6,1.0,1.2),(.7,1.1,1),'stone')
  diadem(s,hc)
 elif g=='dionysus':
  arm(s,L,(-13,47,-2),(-16,44,-9),stone,None,True)
  arm(s,R,(13,46,-3),(12,42,-11),stone)
  rod(s,(-16.5,7,-10),(-16.5,72,-10),'bronze',.95)
  s.ell(-16.5,74,-10,3.1,4.0,3.1,'stone_dark')
  s.ell(12,43,-11,3.9,3.0,3.2,'gold_muted');s.ell(12,45,-11,4.2,1.2,3.6,'stone_dark')
  for i in range(16):
   a=i*math.tau/16;s.ell(hc[0]+5.3*math.sin(a),hc[1]+4,hc[2]+5.3*math.cos(a),1.15,1.2,1.15,'bronze')
 elif g=='cronus':
  arm(s,L,(-15,46,-5),(-17,52,-11),stone,None,True)
  arm(s,R,(14,44,2),(11,35,-8),stone)
  s.ell(-13,49,-4,3.9,4.8,4.0,stone);s.ell(-16,50,-8,2.9,3.8,2.9,stone)
  s.ell(12,49,0,3.9,5.1,4.1,stone);s.ell(13,39,-3,3.2,4.5,3.2,stone)
  rod(s,(-16,7,-10),(-16,70,-10),'bronze',1.4)
  for i in range(32):
   a=-.25+i*math.pi*1.16/31
   x=-11.3-5.2*math.cos(a);y=70+8.1*math.sin(a)
   s.ell(x,y,-10,1.55-.62*i/31,1.45-.45*i/31,1.2,'silver')
  diadem(s,hc)
 return s

def cosmic(s):
 # Primordial Titan: fully sculpted figure with massive armor/hood and an orb between both fists.
 plinth(s,'throne')
 # Broken rocky altar rising from the plinth, behind one advanced foot.
 for x,z,h in [(-13,5,9),(13,8,12),(-14,-10,7),(13,-10,7)]:s.ell(x,5,z,5,h*.5,5,'void')
 hip=(0,32,2);shoulder=(0,57,1);hc=(0,69,-1)
 leg(s,(-5.8,32,3),(-8,20,-6),(-8.4,8,-9),'void')
 leg(s,(5.8,32,3),(9,20,5),(9,8,5),'stone_dark')
 # Wide muscular cuirass: chest, latissimus, massive trapezius and armor layered on both faces.
 torso(s,hip,shoulder,'void',False,True,'stone_dark')
 for side in (-1,1):
  s.ell(side*7,53,0,6.2,7.3,6.8,'stone_dark')
  s.ell(side*5,52,-5.5,5.1,4.2,2.9,'cosmic')
  s.ell(side*6.4,48,4.2,4.2,7.2,5.0,'void')
  s.ell(side*4,59,1,5,4.1,4.8,'void')
  for j in range(3):
   s.ell(side*(10+j*1.4),57-j*2.0,1,4.2-j*.55,2.0,5.9-j*.5,'cosmic')
 # Splintered robe/cloak over a true leg gap, sweeping behind body.
 drape(s,25,37,0,2,'void',False,lean=3,twist=.4)
 cloak(s,shoulder,hip,'void',1,True)
 for side in (-1,1):
  for x in range(3):tapered(s,(side*(5+x*1.4),34,3),(side*(10+x*1.3),11+x*2,7),(1.7,1.8,2),(1.0,1.1,1.5),'stone_dark')
 # Immense raised arms around a single celestial orb; palms reach and support its rim.
 arm(s,(-11,56,1),(-15.5,47,-5),(-8.3,43,-12),'stone_dark','void',False)
 arm(s,(11,56,1),(15.5,47,-5),(8.3,43,-12),'stone_dark','void',False)
 for side in(-1,1):
  s.ell(side*14,50,-4,3.7,4.6,3.9,'void')
  s.ell(side*12,45,-9,3.1,3.2,3.3,'cosmic')
  s.ell(side*8.4,43,-12,2.6,2.5,2.7,'stone_dark')
 # Distinct sphere, layered, strong recognizable globe silhouette; carved star fissure.
 s.ell(0,43.5,-12.1,7.6,7.6,7.6,'cosmic')
 s.ell(0,43.5,-14.3,6.5,6.65,5.3,'void')
 for i in range(38):
  a=i*math.tau/38;s.ell(7.15*math.sin(a),43.5+7.15*math.cos(a),-12.4+.75*math.sin(a*2),.87,.92,.98,'nebula')
 for i in range(18):
  a=i*.40;r=5.0-i*.18;s.ell(math.sin(a)*r,43.5+math.cos(a)*r,-18.2,.8,.8,.62,'stellar')
 s.ell(0,43.5,-18.6,1.45,1.45,.8,'marble_high')
 # Thick hood and faceless aperture, with a solid rounded rear skull and deep cowl.
 tapered(s,(0,59,1),(0,65,0),(4.3,3.1,4.2),(3.4,3.8,3.5),'void')
 s.ell(0,69,1.2,7.5,9.7,7.4,'black')
 s.ell(0,69,2.5,6.8,9.4,6.7,'void')
 s.ell(0,69,-4.4,4.7,6.2,3.2,'black')
 for side in(-1,1):
  tapered(s,(side*4.3,75,-3),(side*5.6,64,-3.8),(2.7,2,2.9),(2.0,2.5,2.3),'stone_dark')
  tapered(s,(side*5.6,65,-2),(side*8,60,1),(2.1,2.1,2.6),(2.8,2.6,2.7),'void')
 s.ell(0,76,0,5.9,3.5,5.7,'stone_dark')
 s.ell(0,70.5,-7,1.3,.8,.8,'nebula')
 return s

def titan_king(s):
 # Cronus: massive elderly Titan seated, forward knees and a harsh monolithic high-backed throne.
 plinth(s,'throne')
 s.box(-16,6,0,16,11,18,'void');s.box(-15,11,2,15,25,18,'stone_dark');s.box(-17,25,-2,17,30,18,'stone')
 # Throne of weathered split basalt piers, a jagged pediment, carved time-disc at the back.
 for side in (-1,1):
  s.box(side*14-3,7,7,side*14+3,32,18,'stone_dark')
  s.ell(side*14,36,5,3.8,3.9,11.8,'stone')
  tapered(s,(side*13,28,15),(side*14,70,15),(4.5,2.3,4.5),(3.8,3.2,3.8),'stone_dark')
  tapered(s,(side*14,70,15),(side*11,78,15),(4.0,3.4,4.0),(2.0,1.5,2.0),'stone')
  for dx in (-1.75,1.75):rod(s,(side*13+dx,31,18),(side*14+dx,70,18),'void',.85)
 for y in range(29,74):
  s.ell(0,y+.5,16.0,12.3+.5*math.sin(y*.14),1.1,3.5,'stone_dark')
 s.ell(0,72,16,11.3,4.1,3.9,'stone')
 s.ell(0,56,19,8.8,12,1,'stone')
 s.ell(0,56,19.4,6.7,9.7,.6,'void')
 for i in range(12):
  a=i*math.tau/12;s.ell(5.7*math.sin(a),56+8.5*math.cos(a),19.6,.8,1.2,.6,'bronze')
 rod(s,(0,56,19.6),(0,63,19.6),'silver',.65);rod(s,(0,56,19.6),(3,52,19.6),'silver',.65)
 s.box(-12,5,-14,12,8,-3,'stone')
 hip=(0,33,4);shoulder=(0,55,5.5);hc=(1,68,4.5)
 # Seated pose distinct from Zeus, one powerful knee thrust out while another twists.
 leg(s,(-6,33,5),(-9,29,-11.5),(-10,10,-12.5),'stone')
 leg(s,(6,33,5),(8,30,-8),(9,10,-8.8),'stone')
 torso(s,hip,shoulder,'stone',False,False,'stone')
 for side in (-1,1):
  s.ell(side*8.0,53,5,6.2,6.5,6.1,'stone')
  s.ell(side*4.4,51,0.5,5.2,4.5,3.4,'stone')
  s.ell(side*5.6,47,9,4.5,6.5,5.0,'stone')
  s.ell(side*3.5,57,5.5,4.9,4.2,4.3,'stone')
  s.ell(side*6.5,30,-6,6.0,5.2,8.8,'stone_dark')
  for j in range(3):
   dx=(j-1)*2.7;tapered(s,(side*5+dx,35,2),(side*7+dx,30,-11),(1.4,1.7,2.0),(1.2,2.1,1.6),'stone')
 cloak(s,shoulder,hip,'stone_dark',1,False)
 head(s,hc,'stone','stone_dark',True,False,-.4,-.6,False)
 s.ell(hc[0],hc[1]-7,hc[2],4.5,4.5,4.8,'stone')
 # Long flowing grey beard, age-worn cheeks, spiked crown carved from dark bronze.
 for j in range(5):
  x=hc[0]-3.5+j*1.75;tapered(s,(x,65,0),(x*.75,57,-2),(1.6,2,2.3),(1.1,1.5,1.65),'marble_shadow')
 for j in range(5):s.ell(-4+j*2.2,74,1,1.1,3.0 if j%2==0 else 1.7,1.35,'stone_dark')
 # Sickled arm extends in front and overhead; other heavy arm on the throne side.
 arm(s,(-11,55,5),(-15.5,44,0),(-16.5,51,-8),'stone',None,True)
 arm(s,(11,54,5),(14.5,43,3),(14,39,-8),'stone',None,False)
 s.ell(-13,49,1.5,4.2,4.9,4.3,'stone');s.ell(13,49,3,4.5,5.1,4.2,'stone')
 # Titan's long massive hooked sickle, sweeping visibly inward over head.
 rod(s,(-17,8,-8),(-17,68,-8),'stone_dark',1.4)
 for i in range(38):
  a=i*math.pi*.91/37;x=-7.2-9.8*math.cos(a);y=67+10.0*math.sin(a)
  s.ell(x,y,-8,1.9-1.04*i/37,2.1-.94*i/37,1.85,'silver')
 return s

def build(Sculpt,g):
 s=Sculpt()
 if g in ('zeus','hades'):return seated(s,g)
 if g=='chaos':return cosmic(s)
 if g=='cronus':return titan_king(s)
 return standing(s,g)
