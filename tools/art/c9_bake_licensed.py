"""Bake selected CC BY 4.0 Minecraft blocks into compact, native C9 columns.
No executable content, entities, custom NBT or world terrain is imported."""
from pathlib import Path
from collections import Counter,deque,defaultdict
import sys,gzip,zipfile,struct,json
sys.dont_write_bytecode=True
root=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(root/'tools/olympian'))
from schematic_import import NBT,varints,air,material
# Crops retain the main roof/room, excluding the huge rectangular terrain and most satellite decor.
# Each tuple: realm, source slug, x range, y range, z range, local center, reverse orientation.
cfg=[
 (2,'viking-longhouse-survival-hall',(14,83),(5,33),(14,67),(49,42),False),
 (4,'ultimate-cherry-dragon-pagoda-survival-base',(24,104),(5,75),(18,101),(64,60),True),
 (6,'ultimate-greek-temple-survival-base',(26,101),(9,53),(28,99),(64,64),False),
]
out=root/'src/c9/resources/c9/blueprints';out.mkdir(parents=True,exist_ok=True)
sources=root/'tools/art/c9-reference-buildschem'
manifest=[]
# Deliberately omit arbitrary block entity data and source entities; no imported loot or commands.
unsafe=('command_block','structure_block','jigsaw','spawner','trial_spawner','vault','tnt','nether_portal','end_portal','end_gateway','structure_void','barrier')
for realm,slug,xr,yr,zr,center,reverse in cfg:
    with zipfile.ZipFile(sources/(slug+'.download')) as z:
        content=z.read(next(n for n in z.namelist() if n.endswith('.schem')))
        assert len(content)<1000000
        raw=gzip.decompress(content);assert len(raw)<16000000
        p=NBT(raw).root();p=p.get('Schematic',p)
        w,h,l=p['Width'],p['Height'],p['Length'];pal={v:k for k,v in p['Palette'].items()};ids=list(varints(p['BlockData']))
        assert len(ids)==w*h*l
    cells={}
    for y in range(yr[0],yr[1]+1):
      for z in range(zr[0],zr[1]+1):
       for x in range(xr[0],xr[1]+1):
        state=pal[ids[y*w*l+z*w+x]];name=material(state)
        if air(state) or name in unsafe or name in ('lava','fire','soul_fire','water','bubble_column'):continue
        u,v=x-center[0],z-center[1];u,v=(-u,-v) if reverse else (u,v)
        if max(abs(u),abs(v))>42:continue
        # Replace out-of-theme concrete/ground and valuable blocks while preserving walls and trim.
        if realm==4 and name=='white_concrete':state='minecraft:calcite'
        if realm==4 and name=='pink_wool':state='minecraft:cherry_leaves[persistent=true,distance=7]'
        if realm==4 and name=='magenta_wool':state='minecraft:flowering_azalea_leaves[persistent=true,distance=7]'
        if realm==6 and name=='diamond_block':state='minecraft:chiseled_quartz_block'
        if name=='chain':state='minecraft:iron_bars'
        if name=='gold_block' and realm==6:state='minecraft:yellow_terracotta'
        # Map beds, banners or heads that require source NBT to safe decorative blocks.
        if name.endswith('_banner') or name.endswith('_wall_banner'):state='minecraft:chiseled_stone_bricks'
        if name.endswith('_head') or name.endswith('_skull'):state='minecraft:chiseled_quartz_block'
        cells[(u,y-yr[0],v)]=state
    # Retain only components tied to the foundation or a sizeable adjacent building part.
    # 26-connectivity preserves diagonal roof slopes, hanging foliage and stairs.
    pending=set(cells);keep=set();removed=0
    neighbors=[(a,b,c) for a in (-1,0,1) for b in (-1,0,1) for c in (-1,0,1) if a or b or c]
    while pending:
        seed=pending.pop();q=[seed];comp=[seed]
        while q:
            x,y,z=q.pop()
            for a,b,c in neighbors:
                n=(x+a,y+b,z+c)
                if n in pending:pending.remove(n);q.append(n);comp.append(n)
        if min(p[1] for p in comp)<=1 or len(comp)>80:keep.update(comp)
        else:removed+=len(comp)
    cells={k:cells[k] for k in keep}
    # Repair roof fragments in the Viking import. The original ridge had disconnected
    # dragon-horn fragments and a long separated horizontal slab line.
    if realm==2:
        for k in list(cells):
            if k[1]>=26:cells.pop(k)
        for u in range(-27,27):
            if (u,25,0) in cells:
                cells[u,25,0]='minecraft:dark_oak_planks'
                cells[u,26,0]='minecraft:dark_oak_slab[type=top,waterlogged=false]'
        # Connected finials and a real short masonry chimney enclosing the hearth vent.
        for u in (-27,26):
            cells[u,26,0]='minecraft:stripped_dark_oak_log[axis=y]'
            cells[u,27,0]='minecraft:dark_oak_stairs[facing='+('east' if u<0 else 'west')+',half=bottom,shape=straight,waterlogged=false]'
        for u in range(-1,2):
            for v in range(-1,2):
                if max(abs(u),abs(v))==1:
                    for y in range(25,29):cells[u,y,v]='minecraft:stone_bricks'
                    cells[u,29,v]='minecraft:stone_brick_slab[type=top,waterlogged=false]'
                else:
                    cells[u,25,v]='minecraft:stone_bricks'
                    cells[u,26,v]='minecraft:campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]'
                    for y in (27,28,29):cells.pop((u,y,v),None)
    if realm==4:
        # Sculpt upturned eaves from the five flat imported roof bands.
        # Preserve the native roof deck; add supported raised corner profiles,
        # fascia trim and stair-capped curved eaves instead of detached finials.
        for base,r in [(10,35),(22,29),(33,23),(43,18),(53,13)]:
            for u in range(-r,r+1):
                for v in range(-r,r+1):
                    a,b=abs(u),abs(v);m=max(a,b)
                    if m<r-3 or (u,base,v) not in cells:continue
                    if 'prismarine' not in cells[u,base,v]:continue
                    face='west' if a>=b and u>0 else 'east' if a>=b else 'north' if v>0 else 'south'
                    # Source is rotated 180 degrees in the importer; reverse the state before Java rotates it.
                    face={'north':'south','south':'north','east':'west','west':'east'}[face]
                    if m==r:
                        cells[u,base,v]='minecraft:dark_prismarine'
                        cells[u,base+1,v]=f'minecraft:dark_prismarine_stairs[facing={face},half=bottom,shape=straight,waterlogged=false]'
                    if min(a,b)>=r-4:
                        height=1+max(0,min(a,b)-(r-3))
                        for y in range(base+1,base+height+1):cells[u,y,v]='minecraft:dark_prismarine'
                        cells[u,base+height+1,v]=f'minecraft:dark_prismarine_stairs[facing={face},half=bottom,shape=straight,waterlogged=false]'
                        if a==r and b==r:cells[u,base+height+2,v]='minecraft:gold_block'
                    if m==r-1 and (a+b)%7==0 and min(a,b)<r-4:
                        cells[u,base+1,v]='minecraft:dark_oak_slab[type=top,waterlogged=false]'
    if realm==6:
        # Approach the existing north doors, which are three blocks above the platform.
        for u in range(-2,3):
            for v in range(-38,-21):
                step=1 if v<-32 else 2 if v<-27 else 3
                for y in range(step):cells[u,y,v]='minecraft:smooth_quartz'
                cells[u,step,v]='minecraft:smooth_quartz_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]' if v in (-38,-32,-27) else 'minecraft:smooth_quartz'
    # Repair incomplete door halves and recalculate connections from neighboring cells.
    def family(name):
        if name.endswith('_fence') or name=='nether_brick_fence':return 'fence'
        if name.endswith('_pane') or name=='iron_bars':return 'pane'
        if name.endswith('_wall'):return 'wall'
        return ''
    def solid_for_join(state):
        if not state:return False
        n=material(state)
        return not(any(tag in n for tag in ('_stairs','_slab','_door','_trapdoor','_leaves','_pane','_fence','_wall','chain','carpet','lantern','torch','flower','grass','sapling','vine','bed','water','air','glass','rod','rail')) or n in ('iron_bars','ladder','end_rod','campfire'))
    for (u,y,v),state in list(cells.items()):
        name=material(state)
        if name.endswith('_door') and not name.endswith('trapdoor'):
            delta=1 if 'half=lower' in state else -1
            other=cells.get((u,y+delta,v))
            if not other or material(other)!=name:cells.pop((u,y,v),None)
    for (u,y,v),state in list(cells.items()):
        fam=family(material(state))
        if not fam:continue
        name=state.split('[')[0];props={}
        if '[' in state:
            props=dict(pair.split('=',1) for pair in state.split('[',1)[1][:-1].split(',') if '=' in pair)
        for key,dx,dz in [('north',0,-1),('south',0,1),('west',-1,0),('east',1,0)]:
            mult=-1 if reverse else 1
            near=cells.get((u+dx*mult,y,v+dz*mult))
            conn=near and (family(material(near))==fam or solid_for_join(near))
            props[key]=('low' if conn else 'none') if fam=='wall' else ('true' if conn else 'false')
        if fam=='wall':props['up']='true'
        props['waterlogged']='false'
        cells[u,y,v]=name+'['+','.join(k+'='+v for k,v in sorted(props.items()))+']'
    # Core landing must remain accessible; preserve each imported floor and keep skywalk entry open.
    for y in range(1,4):cells.pop((0,y,0),None)
    # Standardize main corridor, retain detailed walls/roofs and most furniture.
    states=sorted(set(cells.values()));lookup={s:i for i,s in enumerate(states)}
    by=defaultdict(list)
    for (u,y,v),state in cells.items():by[u,v].append((y,lookup[state]))
    with gzip.open(out/f'realm-{realm}.bin.gz','wb',compresslevel=9) as f:
        f.write(struct.pack('>I?H',0x43394250,reverse,len(states)))
        for state in states:
            b=state.encode('utf8');f.write(struct.pack('>H',len(b)));f.write(b)
        f.write(struct.pack('>H',len(by)))
        for (u,v),ys in sorted(by.items()):
            runs=[]
            for y,k in sorted(ys):
                if runs and runs[-1][2]==k and runs[-1][0]+runs[-1][1]==y:runs[-1][1]+=1
                else:runs.append([y,1,k])
            f.write(struct.pack('>hhH',u,v,len(runs)))
            for y,n,k in runs:f.write(struct.pack('>HHH',y,n,k))
    manifest.append({'realm':realm,'title':slug,'author':'BuildSchem','license':'CC BY 4.0','source':f'https://www.schemcraft.com/schematics/{slug}','license_url':'https://creativecommons.org/licenses/by/4.0/','changes':'Cropped principal structure; adapted palette; stripped all entities/unsafe blocks/source NBT/fluids and detached pieces; repaired Viking ridge, joined fences/panes, fixed door halves and Greek approach; safe center and terrain-fitted placement.','voxels':len(cells),'detached_removed':removed,'palette':len(states),'columns':len(by),'bounds':[(min(p[k] for p in cells),max(p[k] for p in cells)) for k in range(3)]})
    print(realm,len(cells),len(states),len(by),removed,manifest[-1]['bounds'])
(out/'credits.json').write_text(json.dumps(manifest,indent=2)+'\n',encoding='utf8')
