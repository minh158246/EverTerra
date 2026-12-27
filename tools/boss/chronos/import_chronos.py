"""Convert Minh's rigid-skinned Chronos GLB into compact native Minecraft quads.
All 760 boxes, 64 joints, exact UVs, surface material split and authored keyframes.
No mesh reconstruction, simplification or vertex reordering beyond triangle->quad.
"""
import struct,json,pathlib,io,zlib
P=pathlib.Path(__file__).resolve().parents[3]; S=pathlib.Path(__file__).resolve().parent
A=P/'src/client/resources/assets/everterra_next'
f=open(S/'Chronos_Game.glb','rb')
magic,version,total=struct.unpack('<4sII',f.read(12)); assert magic==b'glTF' and version==2
n,t=struct.unpack('<II',f.read(8));d=json.loads(f.read(n));n,t=struct.unpack('<II',f.read(8));buf=f.read(n)
def view(i):
 v=d['bufferViews'][i];o=v.get('byteOffset',0);return buf[o:o+v['byteLength']]
def acc(i):
 a=d['accessors'][i];v=d['bufferViews'][a['bufferView']];o=v.get('byteOffset',0)+a.get('byteOffset',0)
 n={'SCALAR':1,'VEC2':2,'VEC3':3,'VEC4':4,'MAT4':16}[a['type']];fmt={5126:'f',5123:'H',5125:'I',5121:'B'}[a['componentType']]
 size=struct.calcsize('<'+fmt*n); stride=v.get('byteStride',size)
 return [struct.unpack_from('<'+fmt*n,buf,o+j*stride) for j in range(a['count'])]
def put(fmt,*vs):out.write(struct.pack('>'+fmt,*vs))
def name(s):v=s.encode();put('H',len(v));out.write(v)
joints=d['skins'][0]['joints'];assert len(joints)==64
nodes=d['nodes'];idx={n:i for i,n in enumerate(joints)}
parents={}
for par,node in enumerate(nodes):
 for child in node.get('children',[]):parents[child]=par
bind=acc(d['skins'][0]['inverseBindMatrices'])
out=io.BytesIO();put('IHH',0x4348524f,1,len(joints))
for i,n in enumerate(joints):
 node=nodes[n];name(node['name']); parent=idx.get(parents.get(n),-1);assert parent<i
 put('h3f',parent,*node.get('translation',[0,0,0]))
faces=[]
for pr in d['meshes'][0]['primitives']:
 material=pr['material'];a=pr['attributes']; ps,ns,uv,js,ws=[acc(a[k]) for k in ['POSITION','NORMAL','TEXCOORD_0','JOINTS_0','WEIGHTS_0']]
 ix=[x[0] for x in acc(pr['indices'])]
 assert len(ix)%6==0
 for k in range(0,len(ix),6):
  q=ix[k:k+6];assert q[0]==q[3] and q[2]==q[4]
  q=[q[0],q[1],q[2],q[5]]
  bone=js[q[0]][0];assert all(js[i][0]==bone and ws[i][0]>.999 for i in q)
  inv=bind[bone];assert all(abs(inv[k]-v)<1e-4 for k,v in [(0,1),(5,1),(10,1),(15,1)])
  verts=[(*[ps[i][a]+inv[12+a] for a in range(3)],*ns[i],*uv[i]) for i in q]
  faces.append((bone,material,verts))
put('I',len(faces));face_offsets=[]
for bone,mat,vs in faces:
 face_offsets.append(out.tell());put('HB',bone,mat)
 for v in vs:put('8f',*v)
a=d['animations'][0];put('H',len(a['channels']))
for channel in a['channels']:
 target=channel['target'];path=target['path']; sam=a['samplers'][channel['sampler']]
 times=acc(sam['input']); vals=acc(sam['output'])
 put('HBH',idx[target['node']],{'translation':0,'rotation':1,'scale':2}[path],len(times))
 for t,v in zip(times,vals):put('f',*t);put('f'*len(v),*v)
dest=A/'models/entity/chronos_mesh.bin';dest.parent.mkdir(parents=True,exist_ok=True);dest.write_bytes(out.getvalue())
def png_rgba(b):
 assert b[:8]==b'\x89PNG\r\n\x1a\n';pos=8;parts=[]
 while pos<len(b):
  l=struct.unpack_from('>I',b,pos)[0];key=b[pos+4:pos+8];v=b[pos+8:pos+8+l];pos+=12+l
  if key==b'IHDR':w,h,depth,kind,*_=struct.unpack('>2I5B',v);assert depth==8 and kind==6
  if key==b'IDAT':parts.append(v)
 raw=zlib.decompress(b''.join(parts));old=[0]*(w*4);rows=[];i=0
 for _ in range(h):
  typ=raw[i];i+=1;row=list(raw[i:i+w*4]);i+=w*4
  for j in range(w*4):
   a=row[j-4] if j>=4 else 0;c=old[j-4] if j>=4 else 0;b=old[j]
   if typ==1:pred=a
   elif typ==2:pred=b
   elif typ==3:pred=(a+b)//2
   elif typ==4:
    p=a+b-c;pa,pb,pc=abs(p-a),abs(p-b),abs(p-c);pred=a if pa<=pb and pa<=pc else b if pb<=pc else c
   else:pred=0;assert typ==0
   row[j]=(row[j]+pred)&255
  old=row;rows.append(row)
 return w,h,rows
def write_png(w,h,rows):
 def chunk(k,b):return struct.pack('>I',len(b))+k+b+struct.pack('>I',zlib.crc32(k+b)&0xffffffff)
 return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(b'\x00'+bytes(x) for x in rows),9))+chunk(b'IEND',b'')
tex=A/'textures/entity';tex.mkdir(parents=True,exist_ok=True)
base=view(d['images'][d['textures'][0]['source']]['bufferView']);em=view(d['images'][d['textures'][1]['source']]['bufferView'])
(tex/'chronos_atlas.png').write_bytes(base)
w,h,rows=png_rgba(em)
for row in rows:
 for k in range(0,len(row),4):
  r,g,b,a=row[k:k+4];row[k+3]=min(a,max(r,g,b))
(tex/'chronos_emissive.png').write_bytes(write_png(w,h,rows))
mesh=bytearray(out.getvalue());glow_count=0
for off,(_,_,vertices) in zip(face_offsets,faces):
 us=[v[6] for v in vertices];vs=[v[7] for v in vertices];x0=max(0,int(min(us)*w));x1=min(w,int(max(us)*w)+1);y0=max(0,int(min(vs)*h));y1=min(h,int(max(vs)*h)+1)
 if any(rows[y][x*4+3]>10 for y in range(y0,y1) for x in range(x0,x1)):
  mesh[off+2]|=4;glow_count+=1
dest.write_bytes(mesh);print('emissive faces',glow_count)
print('Chronos import:',len(joints),'bones',len(faces),'quads',len(d['animations'][0]['channels']),'animation channels',dest.stat().st_size,'bytes')
