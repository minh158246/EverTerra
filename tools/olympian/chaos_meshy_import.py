"""Offline local import of the owner's Meshy OBJ+UV PNG ZIP. Uniform, texture-aware 1/16 voxelization.
No production assets modified. Uses only Python stdlib. Mesh and PNG remain untouched in original ZIP.
"""
from pathlib import Path
import zipfile,math,struct,zlib,gzip,json,collections,hashlib,importlib.util,sys
P=Path(__file__).resolve().parents[2]
OUT=P/'Output/alpha/ChaosMeshyImport'
SOURCE=Path(r'C:\Users\BINH\Downloads\Meshy_AI_Chaos_Voxel_Statue_Lite_20261225_image-to-3d-texture.zip')

def read_png(data):
 assert data[:8]==b'\x89PNG\r\n\x1a\n'
 p=8;parts=[]
 while p<len(data):
  n=struct.unpack_from('>I',data,p)[0];tag=data[p+4:p+8];content=data[p+8:p+8+n]
  if tag==b'IHDR':w,h,depth,col,*rest=struct.unpack('>IIBBBBB',content);assert depth==8 and col in (2,6) and rest==[0,0,0]
  if tag==b'IDAT':parts.append(content)
  p+=12+n
 raw=zlib.decompress(b''.join(parts));B=3 if col==2 else 4;stride=w*B;prev=bytearray(stride);pixels=[]
 for y in range(h):
  f=raw[y*(stride+1)];row=bytearray(raw[y*(stride+1)+1:(y+1)*(stride+1)])
  if f:
   for i in range(stride):
    a=row[i-B] if i>=B else 0;b=prev[i];c=prev[i-B] if i>=B else 0
    if f==1:v=a
    elif f==2:v=b
    elif f==3:v=(a+b)//2
    elif f==4:
     q=a+b-c;pa=abs(q-a);pb=abs(q-b);pc=abs(q-c);v=a if pa<=pb and pa<=pc else b if pb<=pc else c
    else:raise ValueError(f)
    row[i]=(row[i]+v)&255
  pixels.append(row);prev=row
 def sample(u,v):
  # OBJ's V points up; PNG row zero points down. Bilinear texture sample.
  x=max(0,min(w-1,u*(w-1)));y=max(0,min(h-1,(1-v)*(h-1)));a=int(x);b=int(y);c=min(w-1,a+1);d=min(h-1,b+1);tx=x-a;ty=y-b
  return tuple(round((pixels[b][a*B+j]*(1-tx)+pixels[b][c*B+j]*tx)*(1-ty)+(pixels[d][a*B+j]*(1-tx)+pixels[d][c*B+j]*tx)*ty) for j in range(3))
 return sample,(w,h)

def read_source():
 with zipfile.ZipFile(SOURCE) as f:
  entries=f.infolist();assert len(entries)==3 and sum(q.file_size for q in entries)<50_000_000
  obj=next(q for q in entries if q.filename.endswith('.obj'));png=next(q for q in entries if q.filename.endswith('.png'));mtl=next(q for q in entries if q.filename.endswith('.mtl'));assert b'map_Kd' in f.read(mtl)
  vertices=[];uv=[];tri=[]
  for line in f.open(obj):
   a=line.split()
   if not a:continue
   if a[0]==b'v':vertices.append(tuple(map(float,a[1:4])))
   elif a[0]==b'vt':uv.append(tuple(map(float,a[1:3])))
   elif a[0]==b'f':
    p=[tuple(int(i)-1 for i in b.split(b'/')[:2]) for b in a[1:]]
    for k in range(1,len(p)-1):tri.append((p[0],p[k],p[k+1]))
  assert all(math.isfinite(c) for v in vertices for c in v);sample,texdims=read_png(f.read(png))
  assert all(0<=v<len(vertices) and 0<=t<len(uv) for p in tri for v,t in p)
  print('source vertices',len(vertices),'triangles',len(tri),'UVs',len(uv),'texture',texdims,flush=True)
  return vertices,uv,tri,sample

def transform(vertices,angle,width=80,height=160):
 c,s=math.cos(math.radians(angle)),math.sin(math.radians(angle));v=[(x*c+z*s,y,-x*s+z*c) for x,y,z in vertices];lo=[min(p[i] for p in v) for i in range(3)];hi=[max(p[i] for p in v) for i in range(3)];d=[hi[i]-lo[i] for i in range(3)]
 scale=min((width-.1)/d[0],(height-.1)/d[1],79.9/d[2]);offset=[-(lo[0]+hi[0])*scale/2,-lo[1]*scale,-(lo[2]+hi[2])*scale/2]
 return [tuple(p[i]*scale+offset[i] for i in range(3)) for p in v],scale,d

def raster(vertices,uv,tri,sample,angle,width=80,height=160):
 v,scale,d=transform(vertices,angle,width,height);limits=[(-width//2,width//2),(0,height),(-40,40)];sur=collections.defaultdict(list);in_count=collections.Counter();odd=[]
 for a in range(3):
  b=(a+1)%3;c=(a+2)%3;cols=collections.defaultdict(list)
  for t in tri:
   (vi,ti),(vj,tj),(vk,tk)=t;p,q,r=v[vi],v[vj],v[vk];x0,y0=p[b],p[c];vb=q[b]-x0;vc=q[c]-y0;wb=r[b]-x0;wc=r[c]-y0;den=vb*wc-vc*wb
   if abs(den)<1e-10:continue
   xlo=max(limits[b][0],math.ceil(min(p[b],q[b],r[b])-.5000001));xhi=min(limits[b][1],math.floor(max(p[b],q[b],r[b])-.4999999)+1)
   ylo=max(limits[c][0],math.ceil(min(p[c],q[c],r[c])-.5000001));yhi=min(limits[c][1],math.floor(max(p[c],q[c],r[c])-.4999999)+1)
   if xlo>=xhi or ylo>=yhi:continue
   u0,v0=uv[ti];du,dv=uv[tj][0]-u0,uv[tj][1]-v0;eu,ev=uv[tk][0]-u0,uv[tk][1]-v0
   for i in range(xlo,xhi):
    xx=i+.5-x0
    for j in range(ylo,yhi):
     yy=j+.5-y0;u=(xx*wc-yy*wb)/den;w=(vb*yy-vc*xx)/den
     if u>=-1e-8 and w>=-1e-8 and u+w<=1+1e-8:
      k=p[a]+u*(q[a]-p[a])+w*(r[a]-p[a]);col=sample(u0+u*du+w*eu,v0+u*dv+w*ev);cols[i,j].append((k,col,abs(den)))
  bad=0
  for (i,j),arr in cols.items():
   arr.sort();uniq=[]
   for hit in arr:
    if not uniq or hit[0]-uniq[-1][0]>.00005:uniq.append(hit)
    elif hit[2]>uniq[-1][2]:uniq[-1]=hit
   if len(uniq)%2:bad+=1
   # Exterior ray samples, direct UV color. Keep thin surface components including discontinuous features.
   def pos(k):
    q=[0,0,0];q[a]=k;q[b]=i;q[c]=j;return tuple(q)
   for k,col,_ in uniq:
    kk=max(limits[a][0],min(limits[a][1]-1,math.floor(k)))
    sur[pos(kk)].append(col)
   for l,r in zip(uniq[::2],uniq[1::2]):
    kl=max(limits[a][0],math.ceil(l[0]-.5));kr=min(limits[a][1]-1,math.floor(r[0]-.5))
    for k in range(kl,kr+1):in_count[pos(k)]+=1
  odd.append((a,len(cols),bad));print('axis',a,'columns',len(cols),'odd',bad,'surface so far',len(sur),flush=True)
 occ=set(sur)|{p for p,n in in_count.items() if n>=2}
 print('uniform angle',angle,'scale',scale,'mesh height',d[1]*scale/16,'surface',len(sur),'solid',len(occ),flush=True)
 # Propagate nearest surface color into solid interior using BFS, no texture substitution.
 color={p:tuple(round(sum(c[j] for c in vals)/len(vals)) for j in range(3)) for p,vals in sur.items()};queue=collections.deque(sur)
 while queue:
  p=queue.popleft();x,y,z=p
  for q in ((x+1,y,z),(x-1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z+1),(x,y,z-1)):
   if q in occ and q not in color:color[q]=color[p];queue.append(q)
 # Only remove isolated single-voxel noise, keep meaningful mesh fragments and orb.
 keys=set(color);comps=[]
 while keys:
  q=keys.pop();stack=[q];part=[q]
  while stack:
   x,y,z=stack.pop()
   for v in ((x+1,y,z),(x-1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z+1),(x,y,z-1)):
    if v in keys:keys.remove(v);stack.append(v);part.append(v)
  comps.append(part)
 for part in comps:
  if len(part)==1:color.pop(part[0],None)
 print('components retained',sorted([len(c) for c in comps if len(c)>1],reverse=True)[:20], 'removed singletons',sum(len(c)==1 for c in comps),flush=True)
 # Quantize colors in a weighted median cut, preserving texture distribution; no artistic recolor.
 hist=collections.Counter(tuple((k//4)*4+2 for k in c) for p,c in color.items() if p in sur)
 bins=[list(hist)];goal=56
 while len(bins)<goal:
  def score(bin):
   if len(bin)<2:return -1
   return max(max(c[i] for c in bin)-min(c[i] for c in bin) for i in range(3))*(sum(hist[c] for c in bin)**.45)
  j=max(range(len(bins)),key=lambda i:score(bins[i]));bin=bins.pop(j)
  if len(bin)<2:bins.append(bin);break
  dim=max(range(3),key=lambda k:max(c[k] for c in bin)-min(c[k] for c in bin));bin.sort(key=lambda c:c[dim]);total=sum(hist[c] for c in bin);running=0;cut=1
  for i,c in enumerate(bin[:-1]):
   running+=hist[c];cut=i+1
   if running*2>=total:break
  bins.extend([bin[:cut],bin[cut:]])
 palette={f'chaos_tex_{i:02}':tuple(round(sum(hist[c]*c[j] for c in b)/sum(hist[c] for c in b)) for j in range(3)) for i,b in enumerate(bins)}
 memo={}
 def mat(c):
  q=tuple((k//4)*4+2 for k in c)
  if q not in memo:memo[q]=min(palette,key=lambda m:sum((q[i]-palette[m][i])**2 for i in range(3)))
  return memo[q]
 occ={p:mat(c) for p,c in color.items()}
 return occ,palette,{'angle_deg':angle,'uniform_scale':scale,'transformed_mesh_dims':d,'surface_samples':len(sur),'odd_columns':odd,'components':sorted([len(c) for c in comps if len(c)>1],reverse=True),'mesh_height_blocks':d[1]*scale/16,'color_count':len(palette)}

def write_preview(occ,pal,angles,prefix):
 spec=importlib.util.spec_from_file_location('preview_local',P/'tools/olympian/schematic-preview.py');mod=importlib.util.module_from_spec(spec);spec.loader.exec_module(mod);mod.PALETTE.update(pal);mod.W=520;mod.H=620
 # Existing renderer fits figure to 310px; upscale exact render by scaling projection through monkeypatch-free local code variant.
 src=(P/'tools/olympian/schematic-preview.py').read_text().split("if __name__")[0].replace('W,H=340,420','W,H=540,620').replace('310/height,260/','520/height,440/')
 ns={'__file__':str(P/'tools/olympian/schematic-preview.py'),'__name__':'preview'};exec(compile(src,'preview','exec'),ns);ns['PALETTE'].update(pal)
 for a,tag in angles:ns['render'](occ,a,OUT/f'{prefix}-{tag}.png',8)

def export(occ,pal,stats,prefix):
 with gzip.open(OUT/(prefix+'.vox.json.gz'),'wt',encoding='utf8') as f:json.dump([[*p,m] for p,m in sorted(occ.items())],f,separators=(',',':'))
 (OUT/(prefix+'-palette.json')).write_text(json.dumps(pal,indent=2));stats.update({'bounds':[(min(p[i] for p in occ),max(p[i] for p in occ)) for i in range(3)],'voxels':len(occ),'source_sha256':hashlib.sha256(SOURCE.read_bytes()).hexdigest()});(OUT/(prefix+'-stats.json')).write_text(json.dumps(stats,indent=2));print(prefix,stats,flush=True)

if __name__=='__main__':
 OUT.mkdir(parents=True,exist_ok=True);verts,uv,tri,sample=read_source()
 angle=float(sys.argv[1]) if len(sys.argv)>1 else 40
 occ,pal,stats=raster(verts,uv,tri,sample,angle);prefix='chaos-meshy-diagonal' if angle else 'chaos-meshy-upright';export(occ,pal,stats,prefix)
 write_preview(occ,pal,[(angle,'a-front'),(angle+45,'b-quarter'),(angle+90,'c-side'),(angle+180,'d-back')],prefix)
