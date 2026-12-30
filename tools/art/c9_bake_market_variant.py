"""Adapt BuildSchem CC BY 4.0 market hall as a second GREAT Midgard building.
Source package kept intact; no block-entity NBT / entities, no source terrain.
"""
from pathlib import Path
from collections import defaultdict,Counter
import sys,gzip,zipfile,struct,json,hashlib
sys.dont_write_bytecode=True
root=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(root/'tools/olympian'))
from schematic_import import NBT,varints,air,material
slug='ultimate-medieval-market-hall-survival-base'
source=root/'tools/art/c9-reference-buildschem'/(slug+'.download')
with zipfile.ZipFile(source) as z:
    assert 'Creative Commons Attribution 4.0' in z.read('README.txt').decode()
    raw=gzip.decompress(z.read(next(n for n in z.namelist() if n.endswith('.schem'))))
assert len(raw)<16000000
p=NBT(raw).root();p=p.get('Schematic',p)
w,h,l=p['Width'],p['Height'],p['Length'];pal={v:k for k,v in p['Palette'].items()};ids=list(varints(p['BlockData']))
assert (w,h,l)==(120,72,112) and len(ids)==w*h*l
cells={}
unsafe={'command_block','structure_block','jigsaw','spawner','trial_spawner','vault','tnt','nether_portal','end_portal','end_gateway','structure_void','barrier','lava','fire','soul_fire','water','bubble_column'}
for y in range(5,61):
    for z in range(14,99):
        for x in range(18,103):
            s=pal[ids[y*w*l+z*w+x]];n=material(s)
            if air(s) or n in unsafe or n.endswith(('_sign','_hanging_sign','_banner','_head','_skull')):continue
            u,v=x-60,z-56
            # Filter crop periphery: entrance and main hall only, not cut-off garden trees or arbitrary source pavement.
            if y<=7 and abs(u)>36 and abs(v)>32:continue
            if n in ('grass_block','coarse_dirt','gravel') and (abs(u)>33 or abs(v)>31):continue
            if n=='chain':s='minecraft:iron_bars'
            if n=='yellow_tulip':s='minecraft:dandelion'
            if n=='gold_block':s='minecraft:yellow_terracotta'
            cells[u,y-5,v]=s
# The roof is volumetric on the outside but its huge solid interior is needless.
# Keep a two-block shell of dark prismarine and any neighboring feature.
roof={p for p,s in cells.items() if s=='minecraft:dark_prismarine' and p[1]>=20}
dirs=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
inside={p for p in roof if all((p[0]+dx,p[1]+dy,p[2]+dz) in roof for dx,dy,dz in dirs)}
deep={p for p in inside if all((p[0]+dx,p[1]+dy,p[2]+dz) in inside for dx,dy,dz in dirs)}
for t in deep:cells.pop(t)
# Retain the original hall and supported additions, disconnect stray crop fragments.
pending=set(cells);keep=set();removed=0
neighbors=[(a,b,c) for a in (-1,0,1) for b in (-1,0,1) for c in (-1,0,1) if a or b or c]
while pending:
    s=pending.pop();q=[s];comp=[s]
    while q:
        x,y,z=q.pop()
        for a,b,c in neighbors:
            t=x+a,y+b,z+c
            if t in pending:pending.remove(t);q.append(t);comp.append(t)
    if min(p[1] for p in comp)<=2 or len(comp)>80:keep.update(comp)
    else:removed+=len(comp)
cells={k:cells[k] for k in keep}
# Rebuild the approach: shallow stone stairs to the existing north double doors.
# The original repeated stacked stair strip is replaced, not superimposed.
for u in range(-3,4):
    for v in range(-42,-27):
        for y in range(0,5):cells.pop((u,y,v),None)
        step=0 if v<-38 else 1 if v<-34 else 2 if v<-30 else 3
        for y in range(step):cells[u,y,v]='minecraft:stone_bricks'
        cells[u,step,v]='minecraft:stone_brick_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]' if v in (-38,-34,-30) else 'minecraft:stone_bricks'
# Preserve an uninterrupted playable aisle from the entry to the safe landing.
# The source contains solid masonry shelving through the centreline; trim only this aisle.
for u in range(-1,2):
    for v in range(-27,1):
        cells[u,2,v]='minecraft:spruce_planks'
        for y in (3,4,5):cells.pop((u,y,v),None)
for u,v in ((-1,0),(1,0),(0,-1),(0,1)):
    cells[u,1,v]='minecraft:stone_bricks'
    for y in (2,3,4):cells.pop((u,y,v),None)
# Redesign the interior into real market bays. The downloaded model's tall brick
# partitions hid its own furniture; keep the outer timber shell, remove the
# internal barriers, and build low counters with clear routes and hanging awnings.
for u in range(-26,27):
    for v in range(-24,25):
        for y in range(3,8):
            pos=u,y,v
            if material(cells.get(pos,'minecraft:air'))=='bricks':cells.pop(pos,None)
# Open the grand north entry. Keep the original beam above the arch.
for u in range(-3,4):
    for v in (-28,-27,-26):
        for y in range(4,9):cells.pop((u,y,v),None)
for u in range(-2,3):
    for v in range(-26,28):
        cells[u,2,v]='minecraft:polished_andesite'
        for y in range(3,6):cells.pop((u,y,v),None)
colors=('red','yellow','blue','green')
goods=('barrel','crafting_table','fletching_table','cartography_table','loom','smithing_table','bookshelf','hay_block')
for side in (-1,1):
    for row,center_u in enumerate((10,21)):
        for k,center_v in enumerate((-18,-6,6,18)):
            U=side*center_u
            tone=colors[(k+row+(side>0))%4]
            for du in range(-3,4):
                for dv in range(-3,4):
                    u,v=U+du,center_v+dv
                    # Clear only the stall's interior, without touching structural posts above.
                    for y in range(3,10):cells.pop((u,y,v),None)
                    cells[u,2,v]='minecraft:spruce_planks'
                    if abs(du)==3 and abs(dv)==3:
                        for y in range(3,9):cells[u,y,v]='minecraft:stripped_spruce_log[axis=y]'
                    # A canopy with a raised ridge and staggered coloured fabric.
                    h=8+(1 if abs(du)<=1 else 0)
                    cells[u,h,v]=f'minecraft:{tone if (dv+k)%2==0 else "white"}_wool'
                    if abs(dv)==3:cells[u,h-1,v]='minecraft:dark_oak_slab[type=top,waterlogged=false]'
                    if du==-side*2 and abs(dv)<=2:
                        cells[u,3,v]='minecraft:barrel[facing=up,open=false]' if dv%2==0 else 'minecraft:dark_oak_planks'
                        cells[u,4,v]='minecraft:spruce_slab[type=bottom,waterlogged=false]'
                    if du==side*2 and abs(dv)==1:
                        cells[u,3,v]='minecraft:'+goods[(k+row*4)%len(goods)]
                    if du==0 and dv==0:
                        cells[u,8,v]='minecraft:lantern[hanging=true,waterlogged=false]'
# Articulate the roof with shallow raised tile ribs and four timber dormers.
# Leave the underlying source roof in place, including its two-block hollow shell.
top={}
for (u,y,v),state in cells.items():
    if y>=20 and material(state) in ('dark_prismarine','dark_prismarine_stairs','dark_prismarine_slab'):
        top[u,v]=max(y,top.get((u,v),-1))
for (u,v),y in top.items():
    if abs(u)>9 and abs(v)<32 and (v+4)%9==0:
        cells[u,y+1,v]='minecraft:dark_prismarine_slab[type=bottom,waterlogged=false]'
for U in (-20,20):
    for V in (-16,16):
        heights=[top.get((U+du,V+dv),-1) for du in range(-3,4) for dv in range(-3,4)]
        if min(heights)<20:continue
        base=max(heights)+1
        for du in range(-3,4):
            for dv in range(-3,4):
                u,v=U+du,V+dv
                roof_y=top[u,v]
                if abs(du)==3 or abs(dv)==3:
                    for y in range(roof_y+1,base+1):cells[u,y,v]='minecraft:dark_oak_planks'
                    for y in range(base+1,base+5):
                        cells[u,y,v]='minecraft:stripped_dark_oak_log[axis=y]' if abs(du)==3 and abs(dv)==3 else 'minecraft:smooth_sandstone'
                    if du==(3 if U>0 else -3) and abs(dv)<=1:
                        for y in range(base+2,base+4):cells[u,y,v]='minecraft:light_gray_stained_glass'
                y=base+5+(3-abs(dv))//2
                cells[u,y,v]='minecraft:dark_oak_planks'
                cells[u,y+1,v]='minecraft:dark_prismarine_slab[type=bottom,waterlogged=false]'
# The original roof cupola becomes a recognizable town clock.
for V in (-8,7):
    for u in range(-4,5):
        for y in range(38,47):
            r=u*u+(y-42)*(y-42)
            if r<=18:
                cells[u,y,V]='minecraft:polished_andesite' if r<13 else 'minecraft:stone_bricks'
                if (u==0 and 42<=y<=45) or (y==42 and -3<=u<=0):cells[u,y,V]='minecraft:dark_oak_log[axis=y]'
                if (u==0 or y==42) and r>=9:cells[u,y,V]='minecraft:yellow_terracotta'
# Restore the four intermediate stairs after the aisle was repaved.
for u,v in ((-1,0),(1,0),(0,-1),(0,1)):
    cells[u,1,v]='minecraft:stone_bricks'
    for y in (2,3,4):cells.pop((u,y,v),None)
# Safe central arrival and usable interior corridor; do not remove the floor.
for y in range(1,4):cells.pop((0,y,0),None)
# Remove unmatched doors at crop boundary.
for (u,y,v),s in list(cells.items()):
    n=material(s)
    if n.endswith('_door') and not n.endswith('trapdoor'):
        dy=1 if 'half=lower' in s else -1
        other=cells.get((u,y+dy,v))
        if not other or material(other)!=n:cells.pop((u,y,v),None)
states=sorted(set(cells.values()));lookup={s:i for i,s in enumerate(states)};by=defaultdict(list)
for (u,y,v),s in cells.items():by[u,v].append((y,lookup[s]))
out=root/'src/c9/resources/c9/blueprints';path=out/'realm-2-market.bin.gz'
with path.open('wb') as raw_file,gzip.GzipFile(fileobj=raw_file,mode='wb',mtime=0,filename='') as f:
    f.write(struct.pack('>I?H',0x43394250,False,len(states)))
    for s in states:
        b=s.encode('utf8');f.write(struct.pack('>H',len(b)));f.write(b)
    f.write(struct.pack('>H',len(by)))
    for (u,v),ys in sorted(by.items()):
        runs=[]
        for y,k in sorted(ys):
            if runs and runs[-1][2]==k and runs[-1][0]+runs[-1][1]==y:runs[-1][1]+=1
            else:runs.append([y,1,k])
        f.write(struct.pack('>hhH',u,v,len(runs)))
        for y,n,k in runs:f.write(struct.pack('>HHH',y,n,k))
credit={'realm':2,'variant':'market','title':slug,'author':'BuildSchem','license':'CC BY 4.0',
        'source':f'https://www.schemcraft.com/schematics/{slug}','license_url':'https://creativecommons.org/licenses/by/4.0/',
        'changes':'Cropped market hall to 85x85, retained original timber facade, market counters and loft, removed unsafe blocks, original entities, all block-entity data and peripheral terrain; rebuilt north entrance and market stalls, removed internal walls, added four dormers, clock and tile ribs, made thick roof hollow, removed detached pieces.',
        'source_sha256':hashlib.sha256(source.read_bytes()).hexdigest(),'voxels':len(cells),'hollow_roof_removed':len(deep),'detached_removed':removed,
        'palette':len(states),'columns':len(by),'bounds':[(min(p[k] for p in cells),max(p[k] for p in cells)) for k in range(3)]}
(out/'market-credits.json').write_text(json.dumps(credit,indent=2)+'\n',encoding='utf8')
print(json.dumps(credit,indent=2))
