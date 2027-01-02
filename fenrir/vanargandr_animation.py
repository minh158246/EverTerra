"""Original two-hand Fetterbreaker keyframes generated from hand targets, not
from another weapon's animation. Better Combat/PAL may play this optional clip."""
from math import sqrt,atan2,asin
def add(a,b):return tuple(x+y for x,y in zip(a,b))
def sub(a,b):return tuple(x-y for x,y in zip(a,b))
def scale(a,s):return tuple(x*s for x in a)
def dot(a,b):return sum(x*y for x,y in zip(a,b))
def norm(a):
 d=sqrt(dot(a,a));return scale(a,1/d)
def cross(a,b):return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def arm(shoulder,hand,blade=None):
 y=norm(sub(hand,shoulder))
 if blade:
  # Right fist: grip-normal/weapon axis are orthogonalized, a rotating wrist
  # frame with the given arm direction. From the native grip model.
  b=norm(sub(blade,scale(y,dot(blade,y))))
  z=scale(b,-1)
 else:
  z=norm(sub((0,0,1),scale(y,y[2])))
 x=norm(cross(y,z));z=norm(cross(x,y))
 # Rz(roll)*Ry(yaw)*Rx(pitch), Minecraft arm local model coordinates.
 R=list(zip(x,y,z))
 yaw=asin(max(-1,min(1,-R[2][0])))
 pitch=atan2(R[2][1],R[2][2]);roll=atan2(R[1][0],R[0][0])
 return dict(pitch=round(pitch,5),yaw=round(yaw,5),roll=round(roll,5),x=shoulder[0],y=shoulder[1],z=shoulder[2])
def animation():
 # Matched to server cast: load for four ticks, slash through tick eight,
 # follow through and return to stance by tick nineteen.
 plan=[
 (2,(-1.1,6.0,-8.4),(-.24,-.9,-.35),-.03,0),
 (4,(-3.4,3.0,-7.2),(-.36,-.65,-.67),-.36,.10),
 (8,(.7,5.2,-9.0),(.86,-.35,-.37),.44,-.15),
 (11,(2.7,7.1,-7.4),(.75,.10,-.65),.60,-.10),
 (15,(.6,7.1,-8.0),(.30,-.82,-.48),.22,.02),
 (19,(-1.1,6.0,-8.4),(-.24,-.9,-.35),-.03,0),
 ]
 moves=[]
 for tick,g,b,yaw,pitch in plan:
  b=norm(b)
  rh=add(g,scale(b,1.35));lh=add(g,scale(b,-1.35))
  for part,values in [('rightArm',arm((-5,2,0),rh,b)),('leftArm',arm((5,2,0),lh)),('torso',dict(yaw=yaw,pitch=pitch,roll=0,x=0,y=0,z=0))]:
   for channel,value in values.items():
    moves.append(dict(tick=tick,easing='EASEINOUTQUAD',turn=0,**{part:{channel:value}}))
 return dict(name='fetterbreaker',author='EverTerra',description='Vanargandr original two-handed hunting slash',emote=dict(isLoop='false',returnTick=1,beginTick=2,endTick=19,stopTick=24,degrees=False,moves=moves))
