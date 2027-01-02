"""Concept-only art studio. Exact authored mesh geometry, no writes to src or mod JARs."""
from pathlib import Path
import sys, math, json, struct
HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(HERE.parent/'pydeps'))
import numpy as np
from PIL import Image,ImageDraw,ImageFont,ImageFilter
from dataclasses import dataclass
MATERIAL={
'gold':'C7A45C','gold_edge':'E5CB89','gold_shadow':'785B36',
'ivory':'E8E2D2','ivory_shadow':'A8ADA9','silver':'AAB4C0','silver_edge':'E3E9E7','silver_shadow':'778493',
'navy':'263C55','navy_shadow':'172737','blackbronze':'29262B','bronze':'644831','bronze_edge':'AB8351','bronze_shadow':'42312B',
'crimson':'8C2434','crimson_shadow':'5C101C','crimson_edge':'A52A38','fabric':'39343B','forge':'242328','copper':'AA773E',
'amber':'EF9C37','amber_shadow':'A9612E','blue':'A6DFFF','cyan':'C6F3FF','war_energy':'FF553D',
'leather':'3E302D','dark':'1B2229','linen':'C9C4B2',
'skin':'B89B7D','hair':'473C36','undersuit':'343C43','bootshadow':'4C5A64',
'wind_blue':'729FB6','light_forge':'FFCF79','gold_light':'F1D89B',
}
def color(m):
 if isinstance(m,(tuple,list,np.ndarray)):
  return np.asarray(m[:3],dtype=np.float32)
 return np.asarray(list(bytes.fromhex(MATERIAL.get(m,m.lstrip('#')))),np.float32)
def normalize(v):
 n=np.linalg.norm(v)
 return v/n if n>1e-9 else v
def rotation(deg):
 x,y,z=(math.radians(d)for d in deg)
 X=np.array(((1,0,0),(0,math.cos(x),-math.sin(x)),(0,math.sin(x),math.cos(x))))
 Y=np.array(((math.cos(y),0,math.sin(y)),(0,1,0),(-math.sin(y),0,math.cos(y))))
 Z=np.array(((math.cos(z),-math.sin(z),0),(math.sin(z),math.cos(z),0),(0,0,1)))
 return Z@Y@X
def area(p):
 return sum(p[i][0]*p[(i+1)%len(p)][1]-p[(i+1)%len(p)][0]*p[i][1] for i in range(len(p)))/2
def triangulate(points):
 # Ear clipping for simple ordered polygon; no external geometry dependency.
 p=np.asarray(points,float)
 ids=list(range(len(p)))
 if area(p)<0:ids.reverse()
 result=[]
 def cr(a,b,c):
  ab=b-a;ac=c-a
  return ab[0]*ac[1]-ab[1]*ac[0]
 def inside(x,a,b,c):
  return min(cr(a,b,x),cr(b,c,x),cr(c,a,x))>=-1e-8
 while len(ids)>3:
  ear=False
  for i,b in enumerate(ids):
   a,c=ids[i-1],ids[(i+1)%len(ids)]
   if cr(p[a],p[b],p[c])<=1e-8:continue
   if any(inside(p[k],p[a],p[b],p[c])for k in ids if k not in (a,b,c)):continue
   result.append((a,b,c));ids.pop(i);ear=True;break
  if not ear:
   # Duplicated/collinear boundary points may be skipped without altering silhouette.
   for i,b in enumerate(ids):
    if abs(cr(p[ids[i-1]],p[b],p[ids[(i+1)%len(ids)]]))<1e-8:ids.pop(i);ear=True;break
   if not ear:break
 if len(ids)==3:result.append(tuple(ids))
 return result
@dataclass
class Face:
 name:str
 v:np.ndarray
 n:np.ndarray
 mat:str
 rgb:np.ndarray
 joint:str
 alpha:float=1.0
class Model:
 def __init__(self,name):self.name=name;self.faces=[];self.parts=[]
 def _tri(self,name,p,mat,joint='body',normal=None,alpha=1.0):
  v=np.array(p,dtype=float);n=normalize(np.cross(v[1]-v[0],v[2]-v[0]))
  if np.linalg.norm(n)<1e-8:return
  if normal is not None and np.dot(n,normal)<0:v=v[[0,2,1]];n=-n
  self.faces.append(Face(name,v,n,mat,color(mat),joint,alpha))
 def _poly3(self,name,p,mat,joint,normal=None,alpha=1.0):
  # Convex face (bevel face, quad, triangle).
  for i in range(1,len(p)-1):self._tri(name,[p[0],p[i],p[i+1]],mat,joint,normal,alpha)
 def box(self,name,center,size,material,bevel=.1,rotation=(0,0,0),joint='body',alpha=1.0):
  c=np.array(center,float);d=np.array(size,float)/2;R=globals()['rotation'](rotation)
  b=max(0,min(float(bevel),min(d)*.47))
  # Six large faces + 12 chamfer edge faces + 8 triangular corner facets.
  def trans(p):return c+R@np.array(p,float)
  def face(ps,n):self._poly3(name,[trans(p)for p in ps],material,joint,R@np.array(n),alpha)
  for i in range(3):
   j,k=[a for a in range(3)if a!=i]
   for s in [-1,1]:
    ps=[]
    for sj,sk in [(-1,-1),(1,-1),(1,1),(-1,1)]:
     p=[0.,0.,0.];p[i]=s*d[i];p[j]=sj*(d[j]-b);p[k]=sk*(d[k]-b);ps.append(p)
    n=[0.,0.,0.];n[i]=s;face(ps,n)
  if b>1e-6:
   for k in range(3):
    i,j=[a for a in range(3)if a!=k]
    for si in [-1,1]:
     for sj in [-1,1]:
      ps=[]
      for a,sk in [(0,-1),(0,1),(1,1),(1,-1)]:
       p=[0.,0.,0.];p[k]=sk*(d[k]-b);p[i]=si*(d[i]-(b if a else 0));p[j]=sj*(d[j]-(0 if a else b));ps.append(p)
      n=[0.,0.,0.];n[i]=si;n[j]=sj;face(ps,n)
   for sx in [-1,1]:
    for sy in [-1,1]:
     for sz in [-1,1]:
      signs=(sx,sy,sz);ps=[[signs[j]*(d[j]-(0 if i==j else b))for j in range(3)]for i in range(3)]
      face(ps,signs)
  self.parts.append((name,joint));return self
 @staticmethod
 def plane(plane,pos):
  # maps 2D points absolute, normal outward.
  if plane=='front':return lambda a:np.array((a[0],a[1],pos)),np.array((0.,0.,-1.))
  if plane=='back':return lambda a:np.array((a[0],a[1],pos)),np.array((0.,0.,1.))
  if plane=='left':return lambda a:np.array((pos,a[1],a[0])),np.array((-1.,0.,0.))
  if plane=='right':return lambda a:np.array((pos,a[1],a[0])),np.array((1.,0.,0.))
  if plane=='top':return lambda a:np.array((a[0],pos,a[1])),np.array((0.,1.,0.))
  if plane=='bottom':return lambda a:np.array((a[0],pos,a[1])),np.array((0.,-1.,0.))
  raise ValueError(plane)
 def panel(self,name,points,plane='front',pos=-2.5,depth=.3,material='gold',edge=None,bevel=.05,joint='body',alpha=1.,**kwargs):
  ps=np.array(points,dtype=float); 
  if len(ps)<3:return self
  if np.linalg.norm(ps[0]-ps[-1])<1e-7:ps=ps[:-1]
  mp,n=self.plane(plane,pos);edge=edge or material
  center=ps.mean(axis=0);rad=np.linalg.norm(ps-center,axis=1)
  b=max(0,min(float(bevel),float(depth)*.48,np.min(rad)*.28))
  # Facet bevel stays on the existing authored contour, not arbitrary decorative cuboids.
  shrink=ps.copy()
  if b>0:
   shrink=ps+(center-ps)*np.minimum(.35,b/np.maximum(rad,1e-5))[:,None]
  front=[mp(p)for p in shrink];rim=[mp(p)-n*b for p in ps];back=[mp(p)-n*depth for p in ps]
  for i,j,k in triangulate(shrink):self._tri(name,(front[i],front[j],front[k]),material,joint,n,alpha)
  for i,j,k in triangulate(ps):self._tri(name,(back[i],back[j],back[k]),edge,joint,-n,alpha)
  for i in range(len(ps)):
   j=(i+1)%len(ps);mid=(rim[i]+rim[j])/2-mp(center);side=normalize(mid-n*np.dot(mid,n))
   if b>1e-6:self._poly3(name,(front[i],front[j],rim[j],rim[i]),edge,joint,side+n*.7,alpha)
   self._poly3(name,(rim[i],rim[j],back[j],back[i]),edge,joint,side,alpha)
  self.parts.append((name,joint));return self
 def line(self,name,points,plane='front',pos=-2.7,width=.12,material='gold_edge',depth=.03,joint='body',alpha=1.,**kwargs):
  for k,(a,b) in enumerate(zip(points,points[1:])):
   a,b=np.asarray(a,float),np.asarray(b,float);dif=b-a;d=np.linalg.norm(dif)
   if d<1e-6:continue
   perp=np.array((-dif[1],dif[0]))/d*width/2
   ext=dif/d*width*.18
   poly=[a-ext-perp,b+ext-perp,b+ext+perp,a-ext+perp]
   self.panel(name+'_'+str(k),poly,plane,pos,depth,material,material,0,joint,alpha)
  return self
 def triangle(self,name,p,material,joint='body',alpha=1.):
  self._tri(name,p,material,joint,None,alpha);return self
 def add(self,other):
  self.faces+=other.faces;self.parts+=other.parts;return self
 def transformed(self,name,poses):
  result=Model(name)
  for f in self.faces:
   if f.joint not in poses:result.faces.append(f);continue
   R,pivot=poses[f.joint];v=(f.v-pivot)@R.T+pivot;n=R@f.n
   result.faces.append(Face(f.name,v,n,f.mat,f.rgb,f.joint,f.alpha))
  result.parts=self.parts.copy();return result
 def bounds(self):
  vs=np.concatenate([f.v for f in self.faces]);return vs.min(0),vs.max(0)
def avatar(stance=True):
 m=Model('Steve-scale mannequin')
 m.box('head',(0,4,0),(8,8,8),'skin',0,joint='head')
 m.box('hair_cap',(0,7.25,0),(8.05,1.57,8.05),'hair',0,joint='head')
 m.box('nape_hair',(0,5.7,3.88),(8.05,3.12,.28),'hair',0,joint='head')
 for s in (-1,1):
  m.box('eyes',(s*2.25,3.65,-4.02),(1.95,.95,.05),'#DDDEC6',0,joint='head')
  m.box('iris',(s*2.02,3.66,-4.055),(.80,.85,.035),'#426262',0,joint='head')
 m.box('mouth',(0,1.45,-4.024),(1.8,.30,.05),'#89634E',0,joint='head')
 m.box('neckbody',(0,-6,0),(8,12,4),'undersuit',0)
 for s,side in [(-1,'r'),(1,'l')]:
  m.box('arm_'+side,(s*6,-3.0,0),(4,10,4),'undersuit',0,joint='arm_'+side)
  m.box('hand_'+side,(s*6,-9.,0),(3.98,2,3.98),'skin',0,joint='arm_'+side)
  m.box('leg_'+side,(s*2,-18,0),(4,12,4),'undersuit',0,joint='leg_'+side)
 return m
def pose_stance(models,armed=False):
 poses={'arm_l':(rotation((0,0,5 if not armed else 30)),np.array((5.,-2,0))),
        'arm_r':(rotation((0,0,-5 if not armed else -6)),np.array((-5.,-2,0))),
        'leg_l':(rotation((0,0,2.1)),np.array((2.,-12,0))),
        'leg_r':(rotation((0,0,-2.1)),np.array((-2.,-12,0)))}
 return [m.transformed(m.name,poses)for m in models]
def render(models,w,h,yaw=25,elev=8,bounds=None,padding=.83,background=(24,29,38),transparent=False,ss=1.25,scale_override=None):
 W,H=round(w*ss),round(h*ss);ya,el=math.radians(yaw),math.radians(elev)
 eye=np.array([math.sin(ya)*math.cos(el),math.sin(el),-math.cos(ya)*math.cos(el)])
 right=normalize(np.cross(eye,[0,1,0]));up=normalize(np.cross(right,eye))
 faces=[f for m in models for f in m.faces]
 if not faces:raise ValueError('no mesh geometry')
 V=np.concatenate([f.v for f in faces])
 if bounds is not None:
  lo,hi=bounds;V=np.array([(x,y,z)for x in (lo[0],hi[0])for y in (lo[1],hi[1])for z in (lo[2],hi[2])])
 xs,ys=V@right,V@up;xc=(xs.max()+xs.min())/2;yc=(ys.max()+ys.min())/2;scale=min(W/max(1e-4,xs.ptp()) if hasattr(xs,'ptp') else W/max(1e-4,np.ptp(xs)),H/max(1e-4,np.ptp(ys)))*padding
 if scale_override is not None:scale=scale_override*(W/w)
 # Studio gradient is background only. Material surface lighting is based on actual normals.
 yy,xx=np.mgrid[0:H,0:W];vv=((xx-W*.5)/(W*.8))**2+((yy-H*.43)/(H*.93))**2
 base=np.array(background,float);bg=np.clip(base[None,None,:]+11*np.maximum(0,1-vv[:,:,None]),0,255).astype(np.float32)
 im=bg.copy();alpha=np.zeros((H,W),float);zbuf=np.full((H,W),-1e9,np.float32);glow=np.zeros((H,W,3),np.float32)
 # fixed world lighting with gentle side fill and rim. No arbitrary texture noise.
 key=normalize(np.array((-.66,.84,-.82)));fill=normalize(np.array((.75,.25,-.30)));rim=normalize(np.array((-.2,.75,1.0)))
 for f in sorted(faces,key=lambda t:(t.alpha<.999,float(t.v.mean(0)@eye) if t.alpha<.999 else 0)):
  front=float(f.n@eye)
  if front<=0 and f.alpha>=.999:continue
  n=f.n if front>=0 else -f.n
  verts=f.v
  px=W/2+(verts@right-xc)*scale;py=H/2-(verts@up-yc)*scale;z=verts@eye
  loX=max(0,int(np.floor(px.min())));hiX=min(W-1,int(np.ceil(px.max())));loY=max(0,int(np.floor(py.min())));hiY=min(H-1,int(np.ceil(py.max())))
  if hiX<loX or hiY<loY:continue
  X=xx[loY:hiY+1,loX:hiX+1]+.5;Y=yy[loY:hiY+1,loX:hiX+1]+.5
  den=(py[1]-py[2])*(px[0]-px[2])+(px[2]-px[1])*(py[0]-py[2])
  if abs(den)<1e-8:continue
  a=((py[1]-py[2])*(X-px[2])+(px[2]-px[1])*(Y-py[2]))/den;b=((py[2]-py[0])*(X-px[2])+(px[0]-px[2])*(Y-py[2]))/den;c=1-a-b
  depth=a*z[0]+b*z[1]+c*z[2]
  sl=np.s_[loY:hiY+1,loX:hiX+1]
  mask=(a>=-1e-6)&(b>=-1e-6)&(c>=-1e-6)&(depth>=zbuf[sl]-1e-5)
  if not np.any(mask):continue
  d=.52+.52*max(0,n@key)+.17*max(0,n@fill)+.16*max(0,n@rim)
  half=normalize(key+eye);rough=18 if isinstance(f.mat,str) and any(k in f.mat for k in ['gold','silver','bronze','copper'])else 42
  spec=max(0,n@half)**rough*(.18 if rough==18 else .045)
  rgb=np.clip(f.rgb*d+(255-f.rgb)*spec,0,255)
  # Broad metal planes receive a faint physically lit softbox tonal transition in concept renders.
  # No noise/photoreal texture is added, and this preview treatment is not a final game texture.
  if isinstance(f.mat,str) and any(k in f.mat for k in ('gold','silver','bronze','copper','ivory','forge','crimson')):
   height=a*verts[0,1]+b*verts[1,1]+c*verts[2,1]
   xworld=a*verts[0,0]+b*verts[1,0]+c*verts[2,0]
   grad=.985+.035*np.tanh((height+.3*xworld)/5)
   rgb=np.clip(grad[:,:,None]*rgb,0,255)
  if f.alpha<.999:
   sub=im[sl];energy=np.clip(f.rgb*.85+(rgb[mask] if rgb.ndim==3 else rgb)*.15,0,255)
   sub[mask]=sub[mask]*(1-f.alpha)+energy*f.alpha;alpha[sl][mask]=np.maximum(alpha[sl][mask],f.alpha)
   glow[sl][mask]=np.maximum(glow[sl][mask],f.rgb*f.alpha*.62)
  else:
   zbuf[sl][mask]=depth[mask];im[sl][mask]=rgb[mask] if rgb.ndim==3 else rgb;alpha[sl][mask]=1
 # subtle screen-space contact occlusion near deep silhouette/overlap edges, only real model pixels.
 occ=np.zeros((H,W),float);inside=alpha>.99
 for oy,ox in [(2,0),(0,2),(-2,0),(0,-2),(3,3),(-3,-3),(3,-3),(-3,3)]:
  zz=np.roll(np.roll(zbuf,oy,0),ox,1);occ+=np.clip((zz-zbuf)*.3,0,.18)*inside
 im=im*(1-.32*np.minimum(1,occ[:,:,None]))
 if np.max(glow)>0 and not transparent:
  g=Image.fromarray(np.clip(glow,0,255).astype(np.uint8),'RGB').filter(ImageFilter.GaussianBlur(max(1,1.8*ss)))
  im+=np.asarray(g,dtype=float)*.28
 if transparent:
  a=np.clip(alpha*255,0,255).astype(np.uint8);arr=np.dstack([np.clip(im,0,255).astype(np.uint8),a]);image=Image.fromarray(arr,'RGBA')
 else:image=Image.fromarray(np.clip(im,0,255).astype(np.uint8),'RGB')
 return image.resize((w,h),Image.Resampling.LANCZOS) if (W,H)!=(w,h) else image
FONT_PATH=Path('C:/Windows/Fonts/segoeui.ttf')
FONT_BOLD=Path('C:/Windows/Fonts/segoeuib.ttf')
def font(size,bold=False):
 return ImageFont.truetype(str(FONT_BOLD if bold else FONT_PATH),size) if FONT_PATH.exists() else ImageFont.load_default(size=size)
def load_concepts():
 import importlib
 return {key:{v:importlib.import_module(key).build(v)for v in 'AB'}for key in ('athena','ares','hephaestus','hermes')}
