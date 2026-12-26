"""Bake author-authorized local schematics into native sectional Minecraft models.
Only Athena and Poseidon are imported. Source credits: MazaVili, free server/map/video use.
Source archives stay outside resources/JAR. No redistribution permission asserted.
"""
from schematic_import import *
import json,hashlib
P=pathlib.Path(__file__).resolve().parents[2]
SOURCE=P/'Output/alpha/OlympianSchematicImports'
CONFIG={'poseidon':('Poseidon','PoseidonSt127.schem',2,'https://www.planetminecraft.com/project/minecraft-poseidon-greek-god-of-the-sea-statue-free/'),
        'athena':('Athena','AthenaSt126.schem',1,'https://www.planetminecraft.com/project/minecraft-athena-greek-goddess-statue-free-schematic/')}
# Athena faces -X in original schematic; rotate one quarter to canonical north.
# Poseidon is turned 180 degrees so face/pectorals, not rear, face north.
FACES=(('west',(-1,0,0)),('east',(1,0,0)),('down',(0,-1,0)),('up',(0,1,0)),('north',(0,0,-1)),('south',(0,0,1)))
# Low-frequency source-color palette: preserve material identity without retaining full-size
# pixel texture noise at the 1/16 miniature scale. Helm, trim and ice stay distinct.
SMOOTH={'polished_diorite':(198,197,190),'smooth_stone':(190,189,183),'polished_andesite':(181,180,174),'polished_blackstone':(69,65,72),'polished_blackstone_bricks':(65,61,68),'stone_bricks':(180,179,173),'cracked_polished_blackstone_bricks':(66,63,70),'dark_oak_leaves':(57,76,43),'cracked_stone_bricks':(177,175,169),'ochre_froglight':(223,183,93),'blue_ice':(113,161,206),'packed_ice':(137,174,216),'andesite':(178,177,172),'diorite':(196,194,187),'pearlescent_froglight':(219,195,210),'cobblestone':(177,176,169),'mossy_stone_bricks':(157,164,147)}
def texture(m):return 'everterra_next:block/olympian/'+m if m.startswith(('ananke_','chaos_')) else 'everterra_next:block/olympian/schem_'+m
MUSEUM_SOURCE=P/'Output/alpha/OlympianOpenMesh'
# Direct authorized museum mesh derivatives, local/noncommercial where specified.
# (source file, prepared voxel file, yaw turns, author/institution, URL, license, source triangle count)
MUSEUM={
 'apollo':('apollo.stl','apollo-draped.vox.json.gz',0,'SMK National Gallery of Denmark, Royal Cast Collection KAS353','https://commons.wikimedia.org/wiki/File:Ubekendt,_Apollon_Belvedere,_,_KAS353,_Statens_Museum_for_Kunst,_3D_model.stl','CC0 1.0',290254),
 'aphrodite':('aphrodite.stl','aphrodite-draped.vox.json.gz',0,'SMK National Gallery of Denmark, Royal Cast Collection KAS434','https://commons.wikimedia.org/wiki/File:Ubekendt,_St%C3%A5ende_kvinde,_Afrodite_fra_Melos_Venus_fra_Milo,_,_KAS434,_Statens_Museum_for_Kunst,_3D_model.stl','CC0 1.0',274272),
 'artemis':('artemis.glb','artemis-cropped.vox.json.gz',2,'Scan-the-World, Hunting Diana, Zenodo 21173780','https://zenodo.org/records/21173780','CC BY-NC-SA 4.0',455833),
 'demeter':('demeter.glb','demeter.vox.json.gz',2,'Scan-the-World, Statue of a woman as Ceres, Zenodo 21247857','https://zenodo.org/records/21247857','CC BY-NC-SA 4.0',349998),
 'hermes':('hermes-farnese.glb','hermes-farnese.vox.json.gz',0,'Scan-the-World, Hermes Farnese at the British Museum, Zenodo 21679952','https://zenodo.org/records/21679952','CC BY-NC-SA 4.0',272469),
 'dionysus':('dionysus.glb','dionysus.vox.json.gz',0,'Scan-the-World, Dionysus and satyr, Zenodo 21162273','https://zenodo.org/records/21162273','CC BY-NC-SA 4.0',338414),
}
SMOOTH.update({'museum_marble':(201,199,192),'museum_cloth':(186,183,175),'museum_fold':(194,191,183),'museum_marble_cloth':(186,183,175),'museum_marble_fold':(194,191,183)})
BAKED_GODS=set(CONFIG)|{'ananke','hades','chaos'}|set(MUSEUM)
SMOOTH.update({'polished_basalt':(102,103,106),'polished_deepslate':(79,81,84),'basalt':(80,81,87),'white_terracotta':(209,185,165),'light_gray_terracotta':(132,105,93)})
_museum_cache={}
def museum_voxels(g,res):
 import gzip
 if g not in _museum_cache:
  file,voxfile,turn,author,url,license,tri=MUSEUM[g]
  with gzip.open(MUSEUM_SOURCE/voxfile,'rt',encoding='utf8') as f:raw={(x,y,z):'museum_'+m for x,y,z,m in json.load(f)}
  # Rotate around the native center, preserving [-40,39] cell extents.
  for _ in range(turn):raw={(-z-1,y,x):m for (x,y,z),m in raw.items()}
  _museum_cache[g]=raw
 if res==16:return _museum_cache[g]
 votes={}
 for (x,y,z),m in _museum_cache[g].items():votes.setdefault((x//2,y//2,z//2),collections.Counter())[m]+=1
 return {p:c.most_common(1)[0][0] for p,c in votes.items() if sum(c.values())>=2}
_ananke_cache=None
def ananke_voxels(res):
 global _ananke_cache
 if _ananke_cache is None:
  from ananke_color_prototype import make_ananke
  _ananke_cache={p:'ananke_'+m for p,m in make_ananke().v.items()}
 if res==16:return _ananke_cache
 votes={}
 for (x,y,z),m in _ananke_cache.items():votes.setdefault((x//2,y//2,z//2),collections.Counter())[m]+=1
 return {p:c.most_common(1)[0][0] for p,c in votes.items() if sum(c.values())>=2}
CHAOS_SOURCE=P/'Output/alpha/ChaosMeshyImport'
CHAOS_MODEL='chaos-meshy-canonical'
_chaos_cache=None
def chaos_voxels(res):
 import gzip
 global _chaos_cache
 if _chaos_cache is None:
  with gzip.open(CHAOS_SOURCE/(CHAOS_MODEL+'.vox.json.gz'),'rt',encoding='utf8') as f:_chaos_cache={(x,y,z):m for x,y,z,m in json.load(f)}
 if res==16:return _chaos_cache
 votes={}
 for (x,y,z),m in _chaos_cache.items():votes.setdefault((x//2,y//2,z//2),collections.Counter())[m]+=1
 return {p:max(c,key=c.get) for p,c in votes.items() if sum(c.values())>=2}

def load(g,res):
 if g=='chaos':
  native=chaos_voxels(16);dims=tuple(b-a+1 for a,b in bbox(native));o=chaos_voxels(res)
  return o,dims,[1,1,1],CHAOS_SOURCE/(CHAOS_MODEL+'.vox.json.gz'),'User-supplied Meshy textured Chaos model archive',len(native)
 if g=='hades':
  from hades_schematic import source,warped
  dims,original=source();o,fac=warped(original,res,'monument' if res==16 else 'uniform')
  return o,dims,[fac]*3,SOURCE/'Hades/Hades-Statue.schem','User-supplied local Hades-Statue.schem; original author unspecified',len(original)
 if g in MUSEUM:
  file,voxfile,turn,author,url,license,tri=MUSEUM[g];o=museum_voxels(g,res);native=museum_voxels(g,16);dims=tuple(b-a+1 for a,b in bbox(native))
  return o,dims,[1,1,1],MUSEUM_SOURCE/file,url,len(native)
 if g=='ananke':
  o=ananke_voxels(res);return o,(80,160,80),[1,1,1],P/'tools/olympian/ananke_color_prototype.py','user-provided Ananke reference / original voxel sculpt',len(ananke_voxels(16))
 folder,f,turn,url=CONFIG[g];path=SOURCE/folder/f;dims,original=read_schematic(path)
 src=rotate(original,turn);vox,fac=resample(src,res,True)
 return vox,dims,fac,path,url,len(original)
def greedy(occ,x0,y0,z0,w,h,d,by_material=True):
 """Partition all occupied subvoxels into disjoint cuboids, relative to the supplied cell."""
 a={}
 for y in range(h):
  for z in range(d):
   for x in range(w):
    m=occ.get((x+x0,y+y0,z+z0))
    if m:a[(x,y,z)]=m if by_material else 'collision'
 res=[]
 for y in range(h):
  for z in range(d):
   for x in range(w):
    m=a.get((x,y,z));
    if not m:continue
    xe=x+1;ye=y+1;ze=z+1
    while xe<w and a.get((xe,y,z))==m:xe+=1
    while ze<d and all(a.get((xx,y,ze))==m for xx in range(x,xe)):ze+=1
    while ye<h and all(a.get((xx,ye,zz))==m for zz in range(z,ze) for xx in range(x,xe)):ye+=1
    for yy in range(y,ye):
     for zz in range(z,ze):
      for xx in range(x,xe):del a[(xx,yy,zz)]
    res.append((x,y,z,xe,ye,ze,m))
 return res
def face_exposed(occ,b,x0,y0,z0,normal):
 x,y,z,xe,ye,ze,_=b;dx,dy,dz=normal
 if dx:
  xx=(x-1 if dx<0 else xe)+x0
  return any((xx,yy+y0,zz+z0) not in occ for yy in range(y,ye) for zz in range(z,ze))
 if dy:
  yy=(y-1 if dy<0 else ye)+y0
  return any((xx+x0,yy,zz+z0) not in occ for xx in range(x,xe) for zz in range(z,ze))
 zz=(z-1 if dz<0 else ze)+z0
 return any((xx+x0,yy+y0,zz) not in occ for xx in range(x,xe) for yy in range(y,ye))
def surface_rectangles(occ,x0,y0,z0,w,h,d):
 # Each outward occupied-voxel face is represented exactly once. Never emit an interior
 # surface or coplanar opposing face. Plane groups permit independent 2D greedy merging.
 groups=collections.defaultdict(set)
 for y in range(h):
  for z in range(d):
   for x in range(w):
    p=(x+x0,y+y0,z+z0);m=occ.get(p)
    if not m:continue
    for name,(dx,dy,dz) in FACES:
     if (p[0]+dx,p[1]+dy,p[2]+dz) in occ:continue
     if dx:plane=x+(dx>0);uv=(z,y)
     elif dy:plane=y+(dy>0);uv=(x,z)
     else:plane=z+(dz>0);uv=(x,y)
     groups[name,plane,m].add(uv)
 for (name,plane,m),cells in sorted(groups.items()):
  for u,v in sorted(cells,key=lambda p:(p[1],p[0])):
   if (u,v) not in cells:continue
   ue=u+1;ve=v+1
   while (ue,v) in cells:ue+=1
   while all((uu,ve) in cells for uu in range(u,ue)):ve+=1
   for vv in range(v,ve):
    for uu in range(u,ue):cells.remove((uu,vv))
   # Positive 1-voxel element depth sits inward from exposed plane. Only the outward face is rendered.
   if name=='west':b=(plane,v,u,plane+1,ve,ue)
   elif name=='east':b=(plane-1,v,u,plane,ve,ue)
   elif name=='down':b=(u,plane,v,ue,plane+1,ve)
   elif name=='up':b=(u,plane-1,v,ue,plane,ve)
   elif name=='north':b=(u,v,plane,ue,ve,plane+1)
   else:b=(u,v,plane-1,ue,ve,plane)
   assert all(0<=q<=lim for q,lim in zip(b,(w,h,d,w,h,d))) and all(b[i]<b[i+3] for i in range(3))
   yield b,name,m

def model(occ,boxes,x0,y0,z0,item_scale=None,item_width=40):
 textures={'particle':'everterra_next:block/olympian/schem_polished_diorite'};elements=[]
 w,h,d=(16,16,16) if item_scale is None else (item_width,80,40)
 for b,name,m in surface_rectangles(occ,x0,y0,z0,w,h,d):
  textures[m]=texture(m)
  if item_scale is None:lo=list(b[:3]);hi=list(b[3:6])
  else:
   sc=item_scale;lo=[round(8+(b[0]+x0)*sc,4),round(1+(b[1]+y0)*sc,4),round(8+(b[2]+z0)*sc,4)]
   hi=[round(8+(b[3]+x0)*sc,4),round(1+(b[4]+y0)*sc,4),round(8+(b[5]+z0)*sc,4)]
  elements.append({'from':lo,'to':hi,'faces':{name:{'texture':'#'+m}}})
 return {'ambientocclusion':False,'textures':textures,'elements':elements},len(elements)
def dump(path,obj):path.parent.mkdir(parents=True,exist_ok=True);path.write_text(json.dumps(obj,separators=(',',':'))+'\n',encoding='utf8')
def palette_png(path,color):
 import zlib
 # Solid material removes source block texture patterns at miniature scale. 16x16 for normal atlas/mipmaps.
 rows=[b'\x00'+bytes(color)*16 for _ in range(16)]
 def chunk(k,b):return struct.pack('>I',len(b))+k+b+struct.pack('>I',zlib.crc32(k+b)&0xffffffff)
 path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',16,16,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(rows),9))+chunk(b'IEND',b''))
def volume(b):return (b[3]-b[0])*(b[4]-b[1])*(b[5]-b[2])
def part_cells(g):
 # Existing 250 IDs stay fixed. Additional ring is exclusive to enlarged Hades.
 for y in range(10):
  for z in range(-2,3):
   for x in range(-2,3):
    i=y*15+(z+1)*5+x+2 if -1<=z<=1 else 150+y*10+(5 if z==2 else 0)+x+2
    yield i,x*16-8,y*16,z*16-8
 if g=='chaos':
  for y in range(10):
   for i,z in enumerate(range(-2,3)):
    for j,x in enumerate((-3,3)):
     yield 250+y*10+i*2+j,x*16-8,y*16,z*16-8
 if g=='hades':
  ring=[(x,z) for z in range(-3,4) for x in range(-5,6) if abs(x)>2 or abs(z)>2]
  assert len(ring)==52
  for y in range(10):
   for i,(x,z) in enumerate(ring):
    yield 250+y*52+i,x*16-8,y*16,z*16-8

def bake(g,A):
 # 1/16 block step for exact sculpt; 0..16 integral cell-local model and collision coordinates.
 vox,dims,fac,path,url,source_count=load(g,16)
 parts=[[] for _ in range(770 if g=='hades' else 350 if g=='chaos' else 250)];variants={};used=mesh_boxes=collision_boxes=quads=render_partition_volume=collision_volume=0;render_models=0
 for m,c in SMOOTH.items():palette_png(A/'textures/block/olympian'/('schem_'+m+'.png'),c)
 if g=='chaos':
  palette=json.loads((CHAOS_SOURCE/(CHAOS_MODEL+'-palette.json')).read_text(encoding='utf8'))
  assert set(vox.values())<=set(palette)
  for m,c in palette.items():palette_png(A/'textures/block/olympian'/(m+'.png'),c)
 if g=='ananke':
  from ananke_color_prototype import PAL
  import shutil
  tex=P/'Output/alpha/AnankeColorPrototype/textures_ananke_prototype'
  for m in PAL:shutil.copyfile(tex/(m+'.png'),A/'textures/block/olympian'/('ananke_'+m+'.png'))
 for part,x0,y0,z0 in part_cells(g):
    shapes=greedy(vox,x0,y0,z0,16,16,16,False);parts[part]=[b[:6] for b in shapes]
    if shapes:
     used+=1;collision_boxes+=len(shapes);collision_volume+=sum(volume(b) for b in shapes)
     colored=greedy(vox,x0,y0,z0,16,16,16,True);render_partition_volume+=sum(volume(b) for b in colored)
     obj,nfaces=model(vox,colored,x0,y0,z0);quads+=nfaces;mesh_boxes+=len(obj['elements'])
     name=f'block/olympian/{g}_{part:03d}'
     if obj['elements']:render_models+=1;dump(A/'models'/f'{name}.json',obj)
     else:name='block/olympian/empty'
    else:name='block/olympian/empty'
    for k,d in enumerate(('north','east','south','west')):variants[f'facing={d},part={part}']={'model':'everterra_next:'+name,**({'y':k*90} if k else {})}
 assert collision_volume==render_partition_volume==len(vox),(g,collision_volume,render_partition_volume,len(vox))
 assert parts[7] and bbox(vox)[1][1]>=(7*16 if g=='hades' else 7*16),(g,'anchor/min-height')
 assert all(all(0<=v<=16 for v in b) for p in parts for b in p)
 dump(A/'blockstates'/f'statue_{g}.json',{'variants':variants})
 # Same official source, 1/8 detail for tiny inventory icon to limit GPU and loading cost.
 mini,*_=load(g,8);bb=bbox(mini);scale=14/(max(bb[1][1]+1,bb[0][1]-bb[0][0]+1,bb[2][1]-bb[2][0]+1) if g=='hades' else bb[1][1]+1)
 iw=56 if g=='chaos' else 40
 boxes=greedy(mini,-iw//2,0,-20,iw,80,40,True);obj,iq=model(mini,boxes,-iw//2,0,-20,scale,iw)
 obj['display']={'gui':{'rotation':[14,32,0],'translation':[0,0,0],'scale':[.95,.95,.95]},'ground':{'translation':[0,2,0],'scale':[.5,.5,.5]},'fixed':{'rotation':[0,180,0],'scale':[.9,.9,.9]},'thirdperson_righthand':{'rotation':[0,0,0],'translation':[0,2.5,0],'scale':[.65,.65,.65]},'firstperson_righthand':{'rotation':[0,25,0],'translation':[1,1,1],'scale':[.68,.68,.68]}}
 dump(A/'models/item'/f'statue_{g}.json',obj);dump(A/'items'/f'statue_{g}.json',{'model':{'type':'minecraft:model','model':f'everterra_next:item/statue_{g}'}})
 manifest={'occupied_cells':used,'rendered_cells':render_models,'model_cuboids':mesh_boxes,'model_quads':quads,'render_strategy':'exact exposed-only greedy rectangles, positive-depth one-sided elements','source_palette':'solid compressed low-frequency material tones','collision_cuboids':collision_boxes,'item_cuboids':len(obj['elements']),'item_quads':iq,'filled_voxels':len(vox),'subvoxels_per_block':16,'source_dims':dims,'source_blocks':source_count,'source_sha256':hashlib.sha256(path.read_bytes()).hexdigest(),'source_author':'Original EverTerra voxel sculpt' if g=='ananke' else 'MazaVili','source_url':url,'source_usage':'Original Ananke sculpture inspired by the user image.' if g=='ananke' else 'Local private mod; author permits free server/map/video use. Public redistribution rights not established.','uniform_scale':fac[0],'native_bounds':bbox(vox),'native_height_blocks':(bbox(vox)[1][1]+1)/16}
 if g=='hades':
  manifest.update({'source_author':'User-supplied schematic; original artist unspecified','source_license':'User-provided locally; redistribution permission not established','source_usage':'Local private mod, direct user-provided source geometry. No external downloads or reproduction of missing source material.','source_geometry':'Uniform monument scale to approximately 10.5 block wingspan, full six wings and sword retained. Original 198x148x109 source, plus 0.25 block mounting plate; original height proportion retained.','north_rotation_quarter_turns':2})
 if g=='chaos':
  source_stats=json.loads((CHAOS_SOURCE/(CHAOS_MODEL+'-stats.json')).read_text(encoding='utf8'))
  manifest.update({'source_author':'User-provided Meshy generation','source_license':'User-supplied local artwork; no redistribution assertion','source_usage':'Direct user supplied textured source mesh for local mod; source archive excluded from packaged JAR.','source_geometry':'Native surface color sampled from the textured mesh; uniform scale, complete cosmic orb retained, canonical front north.','source_mesh_sha256':source_stats.get('source_sha256'),'source_palette':'56 texture-derived RGB materials + 2 mounting tones','north_rotation_degrees':source_stats.get('angle_deg'),'source_mesh_height_blocks':source_stats.get('mesh_height_blocks')})
 if g in MUSEUM:
  file,voxfile,turn,author,url,license,tri=MUSEUM[g]
  manifest.update({'source_author':author,'source_license':license,'source_usage':'CC0 dedication: unrestricted use.' if license.startswith('CC0') else 'CC BY-NC-SA 4.0: local noncommercial derivative, credit and share-alike required on sharing; no commercial distribution permitted.','source_triangles':tri,'derivative_sha256':hashlib.sha256((MUSEUM_SOURCE/voxfile).read_bytes()).hexdigest(),'source_geometry':'Direct voxelized source mesh; original retained; optional cloth for Apollo/Aphrodite, reduced pedestal for Artemis.','north_rotation_quarter_turns':turn})
 return parts,manifest

def java_methods(g,parts):
 # One small helper per 25 cell group; each imported collision part has compact material-independent boxes.
 group_size=5 if g in ('hades','chaos','athena') else 25
 lines=[f' private static int[][][] {g}(){{var a=new int[{len(parts)}][][];'+''.join(f'{g}_{i}(a);' for i in range((len(parts)+group_size-1)//group_size))+'return a;}']
 for group in range((len(parts)+group_size-1)//group_size):
  lines.append(f' private static void {g}_{group}(int[][][] a){{')
  for i in range(group*group_size,min(len(parts),(group+1)*group_size)):lines.append('  a['+str(i)+']=new int[][]{'+','.join('{'+','.join(map(str,b))+'}' for b in parts[i])+'};')
  lines.append(' }')
 return lines
