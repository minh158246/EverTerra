"""User-provided Hades schematic preview: full proportion and optional wing-only compression.
No source geometry discarded. Low occupancy threshold protects thin feather surfaces.
"""
from schematic_import import *
import importlib.util
P=pathlib.Path(__file__).resolve().parents[2]/'Output/alpha/OlympianSchematicImports/Hades'
PALETTE.update({'polished_basalt':(102,103,106),'polished_deepslate':(79,81,84),'basalt':(80,81,87),'white_terracotta':(209,185,165),'light_gray_terracotta':(132,105,93)})
def source():return read_schematic(P/'Hades-Statue.schem')
def warped(occ,res=16,option='uniform'):
 # canonical front: face and gold sword visible after 180-degree turn.
 occ=rotate(occ,2);b=bbox(occ);dims=[hi-lo+1 for lo,hi in b];limits=(5*res,10*res,5*res)
 mul=res/16;scale=min(80/dims[0],156/dims[1],80/dims[2]);base=4*mul
 if option=='monument':
  limits=(11*res,10*res,7*res);scale=min(172/dims[0],124/dims[1],108/dims[2]);base=4*mul
  def fx(v):return (v-dims[0]/2)*scale*mul
  def fy(v):return v*scale*mul+base
  def fz(v):return (v-dims[2]/2)*scale*mul
  threshold=.12 if res==16 else .06
 elif option=='uniform':
  def fx(v):return (v-dims[0]/2)*scale*mul
  def fy(v):return v*scale*mul+base
  def fz(v):return (v-dims[2]/2)*scale*mul
  threshold=.072 if res==16 else .026
 else:
  # Core body stays near uniform 0.85 scale; only wings beyond x=±24 compress to fit 5×5.
  core=24;k=.85;outer=(40-k*core)/(dims[0]/2-core)
  def fx(v):
   x=v-dims[0]/2;return math.copysign(k*min(abs(x),core)+outer*max(0,abs(x)-core),x)*mul
  def fy(v):return v*.85*mul+base
  def fz(v):return (v-dims[2]/2)*(76/dims[2])*mul
  threshold=.10 if res==16 else .05
 funcs=(fx,fy,fz);votes={};total={}
 for p,state in occ.items():
  intervals=[(funcs[i](p[i]-b[i][0]),funcs[i](p[i]-b[i][0]+1)) for i in range(3)]
  spans=[[(k,min(hi,k+1)-max(lo,k)) for k in range(math.floor(lo+1e-7),math.ceil(hi-1e-7)) if min(hi,k+1)-max(lo,k)>1e-8] for lo,hi in intervals];m=material(state)
  for x,dx in spans[0]:
   for y,dy in spans[1]:
    for z,dz in spans[2]:
     key=(x,y,z);w=dx*dy*dz
     if not(-limits[0]//2<=x<limits[0]//2 and 0<=y<limits[1] and -limits[2]//2<=z<limits[2]//2):continue
     votes.setdefault(key,collections.Counter())[m]+=w;total[key]=total.get(key,0)+w
 result={p:v.most_common(1)[0][0] for p,v in votes.items() if total[p]>=threshold}
 # Low original dark-stone mounting plate: supplies a real anchor across the two separated feet.
 feet={p for p in result if p[1]<=base+1};f=bbox(feet);cx=(f[0][0]+f[0][1]+1)/2;cz=(f[2][0]+f[2][1]+1)/2
 # Include central anchor and both feet. 4 subvoxels tall (0.25 block) at r=16.
 rx=max(10*mul,(f[0][1]-f[0][0]+1)/2+3*mul,abs(cx)+3*mul);rz=max(8*mul,(f[2][1]-f[2][0]+1)/2+3*mul,abs(cz)+3*mul)
 for y in range(round(base)):
  for z in range(max(-limits[2]//2,math.floor(cz-rz)),min(limits[2]//2,math.ceil(cz+rz))):
   for x in range(max(-limits[0]//2,math.floor(cx-rx)),min(limits[0]//2,math.ceil(cx+rx))):
    if ((x+.5-cx)/rx)**2+((z+.5-cz)/rz)**2<=1:result[x,y,z]='polished_blackstone' if y<base-1 else 'polished_deepslate'
 print(option,res,'voxels',len(result),'native dims',bbox(result),'anchor',sum(-res//2<=x<res//2 and 0<=y<res and -res//2<=z<res//2 for x,y,z in result),flush=True)
 return result,scale
if __name__=='__main__':
 q=pathlib.Path(__file__).with_name('schematic-preview.py');spec=importlib.util.spec_from_file_location('preview',q);r=importlib.util.module_from_spec(spec);spec.loader.exec_module(r)
 _,o=source()
 for option in ['monument']:
  occ,_=warped(o,16,option)
  for a,tag in [(12,'front'),(65,'quarter'),(180,'rear')]:r.render(occ,a,P/f'{option}-{tag}.png')
