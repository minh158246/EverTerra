"""Final north-oriented mount for the local Chaos import; no source model scalings changed."""
from chaos_meshy_import import *
PRE='chaos-meshy-diagonal';p=OUT/(PRE+'.vox.json.gz');pal=json.loads((OUT/(PRE+'-palette.json')).read_text());stats=json.loads((OUT/(PRE+'-stats.json')).read_text())
raw={(x,y,z):m for x,y,z,m in json.load(gzip.open(p,'rt'))};rot={(-x-1,y,-z-1):m for (x,y,z),m in raw.items()}
# A new 3-voxel dark mounting pad makes otherwise disconnected feet placeable by native central anchor.
# Keep original shape and texture untouched, only translate up by 3/16 of a block. No distortion.
feet={(x,z) for x,y,z in rot if y<4};pts=sorted(feet|{(-4,-4),(-4,4),(4,-4),(4,4)})
def cross(a,b,c):return (b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0])
low=[];up=[]
for p in pts:
 while len(low)>=2 and cross(low[-2],low[-1],p)<=0:low.pop()
 low.append(p)
for p in reversed(pts):
 while len(up)>=2 and cross(up[-2],up[-1],p)<=0:up.pop()
 up.append(p)
hull=low[:-1]+up[:-1]
def distance(p,a,b):
 dx=b[0]-a[0];dz=b[1]-a[1];k=max(0,min(1,((p[0]-a[0])*dx+(p[1]-a[1])*dz)/(dx*dx+dz*dz)));return math.hypot(p[0]-a[0]-k*dx,p[1]-a[1]-k*dz)
def d(p):
 if all(cross(hull[i],hull[(i+1)%len(hull)],p)>=0 for i in range(len(hull))):return -1
 return min(distance(p,hull[i],hull[(i+1)%len(hull)]) for i in range(len(hull)))
occ={(x,y+3,z):m for (x,y,z),m in rot.items()};pal['chaos_mount_shadow']=[24,19,34];pal['chaos_mount_edge']=[49,35,64]
for y in range(3):
 for x in range(-40,40):
  for z in range(-40,40):
   dist=d((x,z));r=2.5 if y<2 else 1.5
   if dist<=r:occ[x,y,z]='chaos_mount_edge' if y==1 and dist>0 else 'chaos_mount_shadow'
# Exact translated/rotated mesh plus independently added mount; no shape losses.
assert all(-40<=x<40 and 0<=y<160 and -40<=z<40 for x,y,z in occ)
assert len(rot)==len(raw) and all(occ[x,y+3,z]==m for (x,y,z),m in rot.items())
anchor=sum(-8<=x<8 and 0<=y<16 and -8<=z<8 for x,y,z in occ);assert anchor>0
stats.update({'angle_deg':220.,'actual_source_front_camera_deg':310,'mount_voxels':len(occ)-len(raw),'anchor_voxels':anchor,'source_voxels':len(raw),'note':'180-degree exact rotation from diagonal, translated up 3/16 block, small dark base; no scale changes; source proportions preserved'})
export(occ,pal,stats,'chaos-meshy-north')
# neutral lighter gallery background helps expose intentionally near-black UV colors; no recolor of geometry.
src=(P/'tools/olympian/schematic-preview.py').read_text().split("if __name__")[0].replace('W,H=340,420','W,H=540,620').replace('310/height,260/','520/height,440/').replace('(31-v,39-v,51-v)','(110-v,116-v,132-v)')
ns={'__file__':str(P/'tools/olympian/schematic-preview.py'),'__name__':'preview'};exec(compile(src,'preview','exec'),ns);ns['PALETTE'].update(pal)
for a,tag in [(310,'front'),(355,'quarter'),(40,'side'),(130,'back')]:ns['render'](occ,a,OUT/f'chaos-meshy-north-{tag}.png',8)
