from PIL import Image,ImageDraw
class Canvas:
 """256x256 orthographic modulation atlas, four 128x128 quadrants.
World-space authored pixel shading: 6 texels per model unit; 128 is neutral.
direction = front/back/left/right. Coordinates (x,y) for front/back and (z,y) for sides.
Each mark is explicitly drafted. No procedural noise. RGB multipliers allowed.
"""
 def __init__(self,cy):
  self.cy=cy;self.im=Image.new('RGB',(256,256),(128,128,128));self.d=ImageDraw.Draw(self.im)
 def pt(self,dir,p):
  ox,oy={'front':(0,0),'back':(128,0),'left':(0,128),'right':(128,128)}[dir]
  return (round(ox+64+p[0]*6),round(oy+64+(self.cy-p[1])*6))
 def col(self,c):
  return (c,c,c)if isinstance(c,int) else tuple(c)
 def poly(self,dir,ps,c):self.d.polygon([self.pt(dir,p)for p in ps],fill=self.col(c))
 def line(self,dir,ps,c,w=1):self.d.line([self.pt(dir,p)for p in ps],fill=self.col(c),width=w)
 def rect(self,dir,p0,p1,c):
  a,b=self.pt(dir,p0),self.pt(dir,p1);self.d.rectangle((min(a[0],b[0]),min(a[1],b[1]),max(a[0],b[0]),max(a[1],b[1])),fill=self.col(c))
 def dot(self,dir,p,c):self.d.point(self.pt(dir,p),fill=self.col(c))
 def save(self,path):self.im.save(path)
