"""Progression art polish. Original deterministic pixel/voxel texture assets.
Scope: inventory art, ore/storage blocks and C9 interactables, not weapons, worn meshes, or mechanics.
Use --apply only after inspecting build/progression-visual/changes-before-after.png.
"""
from pathlib import Path
import ast, math, random, struct, zlib, json, hashlib, shutil, subprocess, argparse
ROOT=Path(__file__).resolve().parents[2]; OUT=ROOT/'build/progression-visual'; STAGE=OUT/'stage'; MAIN=ROOT/'src/main/resources/assets/everterra_next'; C9=ROOT/'src/c9/resources/assets/everterra_next'
parser=argparse.ArgumentParser();parser.add_argument('--apply',action='store_true');args=parser.parse_args()
# Reuse proven P132 rasterizer / silhouette box packing, never run its old build/apply workflow.
S=ast.parse((ROOT/'tools/art/preview132_items.py').read_text(encoding='utf8'))
keep={'co','pal','png','Art','rects'}
ns={'N':32,'math':math,'struct':struct,'zlib':zlib};exec(compile(ast.Module(body=[x for x in S.body if isinstance(x,(ast.FunctionDef,ast.ClassDef)) and x.name in keep],type_ignores=[]),'<pixel-primitives>','exec'),ns)
A=ns['Art'];pal=ns['pal'];png=ns['png'];rects=ns['rects'];co=ns['co']; written=[]; previews=[]

def art(colors,n=32):
    ns['N']=n; a=A(pal(colors));return a

def stage(path,pix,n,baseline=None):
    dest=STAGE/path.relative_to(ROOT);png(dest,n,n,pix);written.append((path,dest));before=baseline or path;backup=OUT/'backup'/before.relative_to(ROOT);previews.append((path.name,backup if backup.exists() else before,dest))

def put_json(path,value):
    dest=STAGE/path.relative_to(ROOT);dest.parent.mkdir(parents=True,exist_ok=True);dest.write_text(json.dumps(value,indent=2)+'\n',encoding='utf8');written.append((path,dest))

def icon(name,a,r=MAIN):
    a.outline(); ns['N']=32
    if r==C9:
        ref=r/'textures/item'/f'{name}.png';old=r/'models/item'/f'{name}.json'
        stage(ref,a.pix,32,baseline=old)
        put_json(old,{'parent':'minecraft:item/generated','textures':{'layer0':f'everterra_next:item/{name}'}})
        return
    tex=r/'textures/item/p132'/f'{name}.png';stage(tex,a.pix,32)
    model=r/'models/item/p132'/f'{name}_relief.json'
    if model.exists():
        old=json.loads(model.read_text());old_e=old['elements'][0];depth=old_e['to'][2]-old_e['from'][2]
        elems=[]
        for x0,y0,x1,y1 in rects(a.pix):
            uv=[x0/2,y0/2,x1/2,y1/2];side={'texture':'#side','uv':[0,0,16,16]}
            elems.append({'from':[x0/2,(32-y1)/2,8-depth/2],'to':[x1/2,(32-y0)/2,8+depth/2],'faces':{'north':{'texture':'#front','uv':uv},'south':{'texture':'#front','uv':uv},'up':side,'down':side,'east':side,'west':side}})
        assert len(elems)<=100,(name,len(elems));old['elements']=elems;put_json(model,old)
        p=r/'textures/item/p132'/f'{name}_side.png'; d=STAGE/p.relative_to(ROOT)
        side=[a.p[1] if y>=2 else a.p[2] for y in range(4) for x in range(4)];png(d,4,4,side);written.append((p,d))

def stone(a,seed,n=32):
    rng=random.Random(seed);m=6
    # Angular rock mosaics, asymmetric coarse grains with tiny mineral specks. No blur/no random white noise.
    nodes=[(rng.randrange(n),rng.randrange(n),rng.randrange(0,m)) for _ in range(40)]
    for y in range(n):
        for x in range(n):
            values=sorted(((min(abs(x-u),n-abs(x-u))**2+min(abs(y-v),n-abs(y-v))**2,k) for u,v,k in nodes))
            d,k=values[0];edge=values[1][0]-d<3
            i=max(0,min(5,k+(1 if (x+2*y)%13==0 else 0)-(1 if edge and k>0 else 0)))
            a.dot(x,y,a.p[i])

def crystal(a,cx,cy,w,h,tint,style='gem'):
    # Separate dark pocket + shape (six facets); no glow outside the silhouette.
    c=lambda i:a.p[tint+i]
    if style=='jade':
        pts=[(cx-w//2,cy-h//3),(cx-w//3,cy-h//2),(cx+w//4,cy-h//2),(cx+w//2,cy-h//5),(cx+w//2-1,cy+h//3),(cx+w//6,cy+h//2),(cx-w//3,cy+h//2),(cx-w//2,cy+h//4)]
    else:pts=[(cx,cy-h//2),(cx+w//2,cy-h//5),(cx+w//3,cy+h//3),(cx,cy+h//2),(cx-w//2,cy+h//4),(cx-w//3,cy-h//6)]
    a.poly([(x+(1 if x>=cx else -1),y+(1 if y>=cy else -1)) for x,y in pts],c(0))
    a.poly(pts,c(1)); a.poly([pts[0],pts[1],pts[2],(cx,cy)],c(3));a.poly([pts[0],(cx,cy),pts[-2],pts[-1]],c(4));a.poly([(cx,cy),pts[2],pts[3],pts[4],pts[-2]],c(2))
    a.path([pts[-1],pts[0],(cx,cy)],c(5));a.line(cx-1,cy+1,cx,cy+h//3,c(3));a.dot(cx+1,cy-2,c(5))

STONE='303237 42454a 4d5056 575a60 62656a 6d7175'; SLATE='1f2227 272a31 343942 3d424b 4a4f57 535862'
JADE='123b27 286644 3f8a60 57b27a 87d9a0 bdeac6'; CLOUD='153c4b 347080 478f9a 75c5c7 b3e4df e7fff0'; AETHER='2b244d 6554a1 8578c8 b0a9e7 d4e7ff ecf7ff'; BOLT='3d2c52 6b4c85 967ac4 c7aaf0 f8da73 fff5be'
for name,base,pal_,style,seed,clusters in [
 ('nephrite_ore',STONE,JADE,'jade',109,[(9,9,8,7),(23,13,10,9),(15,25,8,6)]),
 ('nephrite_ore_2',STONE,JADE,'jade',110,[(12,20,10,8),(24,8,8,6),(21,26,6,6)]),
 ('deepslate_nephrite_ore',SLATE,JADE,'jade',111,[(9,9,8,7),(23,13,10,9),(15,25,8,6)]),
 ('deepslate_nephrite_ore_2',SLATE,JADE,'jade',112,[(12,20,10,8),(24,8,8,6),(21,26,6,6)]),
 ('cloudjade_ore',STONE,CLOUD,'gem',192,[(9,8,7,12),(22,18,8,15),(12,25,6,9)]),
 ('aether_crystal_ore',SLATE,AETHER,'gem',231,[(9,9,8,11),(22,19,10,15),(13,25,6,10)]),
 ('stormvein_ore',SLATE,BOLT,'gem',881,[(8,8,8,11),(23,21,10,13),(14,20,6,8)]),
]:
    a=art(base+' '+pal_);stone(a,seed)
    for cx,cy,w,h in clusters:crystal(a,cx,cy,w,h,6,style)
    if name=='stormvein_ore':
        path=[(7,3),(10,8),(8,12),(14,14),(11,19),(20,19),(18,23),(24,27)]
        a.path(path,6,3);a.path(path,9,2);a.path(path,10,1);a.path([(14,14),(20,11),(23,11)],9,1);a.dot(10,6,11);a.dot(16,18,11)
    stage(MAIN/'textures/block'/f'{name}.png',a.pix,32)

# Carved polished storage blocks: visible from every side, not ore-in-stone.
for name,palette,seed in [('nephrite_block',JADE,22),('cloudjade_block',CLOUD,23)]:
    a=art(palette);rng=random.Random(seed)
    for y in range(32):
        for x in range(32):
            cloud=math.sin((x+y)/6.1)+.7*math.cos((x-y)/8.4)+.25*math.sin(y/2.4)
            a.dot(x,y,2 if cloud<-.25 else 3 if cloud<1.1 else 4)
    a.path([(1,30),(1,1),(30,1)],4,2);a.path([(1,30),(30,30),(30,1)],1,2)
    a.path([(4,26),(4,4),(26,4)],1,1);a.path([(4,26),(26,26),(26,4)],4,1)
    if name=='nephrite_block':
        a.poly([(16,7),(25,16),(16,25),(7,16)],1);a.poly([(16,9),(23,16),(16,23),(9,16)],3);a.path([(9,16),(16,9),(23,16)],4,1);a.path([(13,17),(17,12),(20,17),(16,20),(12,18)],5,1)
    else:
        a.path([(8,19),(8,16),(13,16),(13,12),(20,12),(20,16),(24,16),(24,20),(19,23),(10,23)],1,3)
        a.path([(8,18),(8,15),(13,15),(13,11),(20,11),(20,15),(24,15),(24,19),(19,22),(10,22)],4,1);a.dot(15,14,5)
    stage(MAIN/'textures/block'/f'{name}.png',a.pix,32)

# C9 ritual blocks keep the existing full cube models and collision. Distinct, readable ritual heraldry.
DARK='151e25 263039 3d4e53 63787c 9caeb2 d2e2e1'; GOLD='3c3928 706047 b28b51 d4b478 f4dca1 f8eed0'; TEAL='154a47 286b65 3c8b80 69c2ac a4efd0 dbffe9'
def ritual_tile(name,label,seed):
    a=art(DARK+' '+GOLD+' '+TEAL,64);rng=random.Random(seed)
    for y in range(64):
        for x in range(64):
            d=min(x,y,63-x,63-y);i=(1 if math.sin(x*.19+y*.1)+math.cos(x*.1-y*.23)>.6 else 0);a.dot(x,y,1+i)
            if d==0:a.dot(x,y,0)
            elif d==1:a.dot(x,y,3 if x==1 or y==1 else 0)
            elif d==3:a.dot(x,y,2)
            if rng.random()<.035 and d>5:a.dot(x,y,2)
    a.path([(5,58),(5,5),(58,5)],8,2);a.path([(5,58),(58,58),(58,5)],6,2)
    for x,y,sx,sy in [(8,8,1,1),(55,8,-1,1),(8,55,1,-1),(55,55,-1,-1)]:
        a.path([(x,y+sy*9),(x,y),(x+sx*9,y)],10,1);a.dot(x+sx*2,y+sy*2,17)
    if label=='key':
        a.poly([(11,19),(17,13),(46,13),(53,19),(53,49),(46,54),(17,54),(11,49)],0);a.poly([(13,21),(19,16),(44,16),(50,21),(50,47),(44,51),(19,51),(13,47)],6)
        a.path([(15,28),(15,21),(21,18),(43,18),(48,21)],9,2);a.path([(16,44),(20,48),(44,48),(48,44)],7,2)
        a.ellipse(32,31,12,12,0);a.ellipse(32,31,10,10,13);a.ellipse(32,31,7,7,14);a.ellipse(32,28,3,3,17);a.poly([(30,30),(34,30),(37,40),(27,40)],0);a.dot(30,27,17)
        for x in [18,46]:a.path([(x,23),(x+(-2 if x>32 else 2),30),(x,44)],8,1)
    if label=='heart':
        # The heart motif is a seed gemstone grown in four braided roots, not another aperture.
        for path in [[(12,49),(18,42),(18,34),(25,24)],[(51,49),(44,40),(44,31),(39,24)],[(32,56),(32,48),(22,38)],[(31,9),(29,16),(34,23)]]:
            a.path(path,6,5);a.path(path,8,3);a.path(path,10,1)
        a.poly([(31,13),(45,25),(41,42),(32,50),(20,40),(18,25)],12);a.poly([(31,16),(43,26),(32,31),(20,26)],16);a.poly([(20,26),(32,31),(32,47),(22,39)],14);a.poly([(43,26),(40,39),(32,47),(32,31)],13);a.path([(19,26),(31,16),(32,31),(32,47)],17,2);a.dot(29,23,17)
    if label=='aperture':
        # Concentric void-ring with square-corner fasteners; visible channel inside, not a flat seal.
        for r,col in [(22,0),(20,13),(17,15),(15,8),(13,12),(10,0)]:a.ellipse(32,32,r,r,col)
        for k in range(6):
            a0=k*math.tau/6; a1=a0+.3;u=(round(32+20*math.cos(a0)),round(32+20*math.sin(a0)));v=(round(32+15*math.cos(a1)),round(32+15*math.sin(a1)));a.line(*u,*v,16,3)
        a.poly([(32,20),(44,32),(32,44),(20,32)],12);a.path([(20,32),(32,20),(44,32)],15,1);a.ellipse(32,32,4,4,0);a.dot(30,29,16)
    if label=='sigil':
        a.ellipse(32,32,24,24,0);a.ellipse(32,32,22,22,7);a.ellipse(32,32,20,20,2)
        # Nine markers along the Norn circle: path / guidance glyph.
        for k in range(9):
            t=k*math.tau/9-math.pi/2;v=(round(32+19*math.cos(t)),round(32+19*math.sin(t)));a.ellipse(*v,2.3,2.3,10)
        for pts in [[(32,11),(38,24),(32,31),(26,24),(32,11)],[(19,41),(32,31),(45,41)],[(26,36),(22,27),(15,24)],[(38,36),(42,27),(49,24)],[(32,31),(32,50)]]:a.path(pts,8,3);a.path(pts,10,1)
        a.ellipse(32,32,4,4,14);a.ellipse(31,31,2,2,17)
    if label=='echo':
        # Root medallion: aged outer stone and organic gold/cyan rune. A unique discovery object, not the Norn progression sign.
        a.ellipse(32,32,22,22,0);a.ellipse(32,32,19,19,7);a.ellipse(32,32,17,17,12)
        a.poly([(28,15),(35,14),(37,26),(44,25),(43,34),(37,38),(36,48),(27,48),(25,40),(18,35),(21,27),(28,28)],13)
        paths=[[(32,46),(32,38),(25,33),(19,28)],[(33,38),(39,32),(46,27)],[(30,36),(30,28),(33,23),(31,16)],[(30,28),(24,22),(23,18)],[(34,33),(39,26),(42,20)]]
        for pts in paths:a.path(pts,6,4);a.path(pts,9,2);a.path(pts,10,1)
        a.ellipse(32,31,5,5,12);a.poly([(32,25),(37,31),(32,37),(27,31)],16);a.path([(27,31),(32,25),(37,31)],17,1)
        for x,y in [(32,11),(32,53),(11,32),(53,32)]:a.ellipse(x,y,1.8,1.8,9)
    stage(C9/'textures/block'/f'{name}.png',a.pix,64,baseline=(C9/'textures/block/norn_sigil.png') if name=='world_root_echo' else None)
for name,label,seed in [('root_vault','key',123),('yggdrasil_heart','heart',124),('yggdrasil_aperture','aperture',125),('norn_sigil','sigil',126),('world_root_echo','echo',127)]:ritual_tile(name,label,seed)
put_json(C9/'models/block/world_root_echo.json',{'parent':'minecraft:block/cube_all','textures':{'all':'everterra_next:block/world_root_echo'}})
put_json(C9/'blockstates/world_root_echo.json',{'variants':{'':{'model':'everterra_next:block/world_root_echo'}}})

# C9 icons: original silhouettes rather than vanilla texture aliases.
for name in ['norn_compass','world_root_fragment']:
    a=art('11282e 275755 488e7e 8cd4b3 e6fbd6 b8a05d')
    if name=='norn_compass':
        a.ellipse(16,16,12,12,0);a.ellipse(16,16,11,11,5);a.ellipse(16,16,9,9,1);a.ellipse(16,16,7,7,2)
        for u,v in [(16,6),(16,25),(6,16),(25,16)]:a.dot(u,v,4)
        a.poly([(16,5),(20,15),(16,26),(12,16)],0);a.poly([(16,7),(19,15),(16,16),(13,15)],4);a.poly([(16,16),(19,17),(16,24),(13,17)],3);a.ellipse(16,16,2.1,2.1,5);a.dot(15,15,4);a.path([(7,9),(10,6),(15,5)],4,1)
    else:
        a.poly([(4,25),(6,17),(12,15),(11,9),(16,4),(20,6),(22,12),(28,12),(26,20),(20,24),(18,29),(11,27)],0)
        a.poly([(6,24),(8,18),(14,16),(13,10),(16,6),(19,8),(20,14),(26,14),(24,19),(19,23),(17,27),(12,25)],1);a.poly([(8,18),(14,16),(12,23),(6,24)],5);a.poly([(16,6),(19,8),(18,16),(13,19),(13,10)],3);a.poly([(20,14),(26,14),(24,19),(18,20)],2);a.path([(8,21),(13,19),(15,13),(18,10)],4,2);a.path([(18,18),(21,15),(25,15)],4,1);a.dot(16,8,4);a.dot(15,24,3)
    icon(name,a,C9)

# Legendary trophies: should read as different objects at 16 GUI pixels, not palette swaps.
for name in ['thunderheart','abyssal_pearl','stygian_soul','crown_of_eternity','titan_heart','chaos_core']:
    if name=='thunderheart':
        a=art('292140 544579 988ad0 c7dff1 ffd76d fff6d9')
        a.poly([(4,9),(10,5),(16,9),(22,4),(28,8),(29,16),(24,22),(16,29),(6,22),(3,15)],0);a.poly([(5,10),(10,7),(16,11),(22,6),(26,9),(27,15),(23,21),(16,26),(8,21),(5,15)],2)
        a.poly([(10,7),(16,11),(14,17),(7,16),(5,10)],3);a.poly([(24,8),(27,15),(23,21),(16,26),(17,17)],1);a.poly([(18,7),(11,16),(15,16),(11,26),(24,14),(19,14)],4);a.path([(18,8),(13,15),(17,15),(15,20),(22,15)],5,1);a.dot(10,10,5)
    elif name=='abyssal_pearl':
        a=art('0a202c 254258 38717e 69b5c1 c0f4e3 b9d0e8');a.ellipse(16,16,12,12,0);a.ellipse(16,16,11,11,1);a.ellipse(14.5,14,9,8,2);a.ellipse(11,10,3,3,3);a.ellipse(10,9,1.4,1.4,4);a.path([(5,19),(9,22),(17,23),(25,18),(26,12)],3,2);a.path([(5,18),(9,21),(17,22),(25,17)],4,1);a.path([(8,8),(16,5),(23,8)],5,1);a.ellipse(17,15,3,3,0);a.path([(16,12),(19,13),(20,16),(18,18),(15,17)],3,1)
    elif name=='stygian_soul':
        a=art('1b182b 362a55 6b4d98 b09dd7 e8def6 79e3be');a.poly([(5,22),(5,15),(9,9),(11,15),(14,3),(18,9),(23,5),(22,13),(27,11),(28,21),(23,28),(12,29)],1);a.poly([(8,22),(10,17),(13,19),(16,6),(19,13),(21,10),(20,18),(25,15),(25,22),(21,26),(13,27)],2);a.poly([(12,19),(16,12),(20,18),(22,23),(18,26),(14,25)],3);a.glyph('soul',16,20,5,1);a.path([(6,20),(6,16),(9,12)],4);a.dot(15,8,4)
    elif name=='crown_of_eternity':
        a=art('30232a 725135 c08c4b e0b66d fff0b4 78d6d0');a.poly([(4,9),(9,15),(12,4),(16,12),(20,3),(23,15),(28,9),(26,25),(23,28),(9,28),(6,25)],0);a.poly([(6,12),(10,16),(12,6),(16,14),(20,6),(22,16),(26,12),(24,23),(8,23)],2);a.path([(6,12),(10,16),(12,6),(16,14),(20,6),(22,16),(26,12)],4);a.rect(8,23,24,26,3);a.ellipse(16,19,5,5,1);a.ellipse(16,19,4,4,5);a.path([(16,16),(16,19),(18,20)],0,1);a.line(9,23,23,23,4)
    elif name=='titan_heart':
        a=art('272734 4b4555 7a6d8d b6aec4 f3e7db b89661');a.poly([(9,6),(16,3),(23,6),(28,13),(24,24),(16,29),(8,23),(4,13)],0);a.poly([(9,8),(16,5),(22,8),(26,13),(22,23),(16,27),(10,22),(6,13)],2);a.ellipse(16,16,9,9,1);a.ellipse(16,16,7,7,5);a.ellipse(16,16,5,5,0);a.path([(16,12),(16,16),(20,19)],4,2);a.path([(7,13),(10,7),(16,5),(21,8)],3,2);a.path([(24,18),(22,23),(16,27)],1,2)
    else:
        a=art('100c23 302450 66509b a18cde e0d4ff 75c9ec');a.poly([(16,2),(20,10),(28,5),(24,14),(30,21),(21,21),(16,30),(11,22),(3,25),(9,16),(4,7),(12,11)],1);a.poly([(16,5),(20,13),(25,9),(21,17),(25,20),(19,20),(16,27),(13,20),(7,22),(11,16),(8,10),(13,14)],2);a.ellipse(16,16,8,8,0);a.ellipse(16,16,7,7,3);a.ellipse(16,16,5,5,0);a.path([(9,12),(11,9),(15,9),(18,11),(21,14)],5,2);a.path([(22,17),(20,21),(16,23),(12,21)],2,2);a.dot(11,10,4);a.dot(21,13,4)
    icon(name,a)

# Refine the tokens that were visually easiest to confuse in the original item sheet.
for name in ['thunder_pendant','aegis_mantle','frostcore_ring','harvest_ring','forgeheart_gauntlet','cestus_of_desire']:
    if name=='thunder_pendant':
        a=art('2b2445 6d598b 9e93cf bce8f1 ffda79 fff5d7');a.path([(4,3),(5,9),(10,14),(16,16),(22,14),(27,9),(28,3)],0,3);a.path([(4,3),(5,9),(10,14),(16,16),(22,14),(27,9),(28,3)],3,1);a.poly([(16,13),(25,20),(22,28),(16,30),(9,28),(6,20)],0);a.poly([(16,15),(23,21),(21,27),(16,28),(11,27),(8,21)],2);a.path([(8,21),(16,15),(23,21)],3);a.poly([(17,15),(11,22),(15,22),(12,28),(22,20),(17,20)],4);a.dot(17,18,5)
    elif name=='aegis_mantle':
        a=art('1d263c 43536b 829bb4 b7cdd7 e7f0e9 d8ab62');a.poly([(6,5),(13,3),(19,3),(26,5),(27,15),(30,26),(24,29),(16,26),(7,29),(2,26),(5,15)],0);a.poly([(7,6),(13,5),(19,5),(24,6),(25,15),(28,25),(24,27),(16,23),(8,27),(4,25),(7,15)],1);a.poly([(7,6),(13,5),(14,12),(11,23),(8,27),(4,25),(7,15)],2);a.poly([(15,7),(20,5),(18,24),(16,23),(14,24)],3);a.path([(8,7),(8,15),(5,25)],5,1);a.path([(24,7),(24,15),(27,25)],5,1);a.ellipse(16,8,3,3,5);a.dot(15,7,4);a.path([(10,10),(14,15),(16,16),(19,13),(22,10)],4,1)
    elif name=='frostcore_ring':
        a=art('19233c 3e5784 728eb5 b7d7e2 edf7f9 66c9ee');a.ellipse(16,19,12,9,0);a.ellipse(16,19,10,7,2);a.ellipse(16,19,7,4.8,(0,0,0,0));a.path([(7,20),(8,24),(16,26),(24,24),(26,20)],3,1)
        a.poly([(12,13),(9,10),(10,5),(14,7),(16,2),(19,7),(23,5),(24,10),(20,14)],0);a.poly([(12,12),(11,7),(15,9),(16,4),(18,9),(22,7),(22,11),(19,13)],4);a.path([(16,4),(16,13),(20,10)],5,2);a.dot(13,8,4)
    elif name=='harvest_ring':
        a=art('173027 356148 629b60 98c28b cef1a4 d5ad59');a.ellipse(16,19,12,9,0);a.ellipse(16,19,10,7,5);a.ellipse(16,19,7,4.9,(0,0,0,0));a.path([(7,20),(8,24),(16,25),(24,24),(25,20)],4,1);a.poly([(13,15),(10,9),(8,5),(14,5),(19,9),(22,3),(24,11),(21,15)],0);a.poly([(14,13),(11,8),(11,6),(15,7),(19,11),(22,6),(22,11),(20,13)],3);a.path([(12,7),(17,12),(21,11),(22,6)],4,1)
    elif name=='forgeheart_gauntlet':
        a=art('372923 755231 af793d e1ae69 fff0c4 f99b49');a.poly([(5,22),(6,13),(9,8),(12,8),(14,5),(18,5),(20,8),(23,7),(26,11),(27,19),(24,27),(8,28)],0);a.poly([(7,22),(8,14),(11,10),(14,10),(15,7),(17,7),(19,10),(23,9),(24,12),(25,19),(22,25),(10,25)],2);a.rect(8,23,23,26,1);a.path([(8,23),(23,23)],4,1);a.rect(10,15,22,21,1);a.poly([(11,16),(18,12),(21,17),(18,22),(12,20)],5);a.path([(12,16),(18,13),(21,17)],4,1);a.path([(9,13),(12,11),(15,11),(16,7)],3,1);a.path([(17,10),(19,12),(23,11)],3,1)
    else:
        a=art('3d2639 78526d b37592 e0a6b4 fbe1db e3c18b');a.poly([(9,24),(7,17),(9,12),(13,11),(14,7),(17,8),(20,7),(24,10),(25,18),(22,23),(22,27),(12,27)],0);a.poly([(11,24),(9,17),(11,13),(14,13),(15,9),(17,10),(20,9),(22,12),(23,18),(20,22),(20,25),(13,25)],2);a.path([(12,24),(19,24)],5,2);a.glyph('heart',16,17,4,1);a.path([(11,12),(9,16),(11,20)],3);a.dot(21,12,5)
    icon(name,a)

# Check using actual rendered texture bytes. A PNG contact sheet is explicitly an asset preview, not a screenshot.
OUT.mkdir(parents=True,exist_ok=True)
def decode(p,n=64):
    if not p.exists() or p.suffix.lower()!='.png':return bytes([44,48,54,255])*(n*n)
    d=subprocess.check_output(['ffmpeg','-v','error','-i',str(p),'-vf',f'scale={n}:{n}:flags=neighbor','-frames:v','1','-threads','1','-pix_fmt','rgba','-f','rawvideo','-']);assert len(d)==n*n*4;return d
rows=(len(previews)+5)//6;w=6*144;h=rows*84;bg=bytearray([44,48,54,255])*(w*h)
for i,(name,old,new) in enumerate(previews):
 for side,src in enumerate((old,new)):
  d=decode(src);x=(i%6)*144+3+68*side;y=i//6*84+6
  for j in range(64):
   for k in range(64):
    a=d[(j*64+k)*4+3];p=((y+j)*w+x+k)*4
    if a:bg[p:p+3]=bytes((d[(j*64+k)*4+v]*a+bg[p+v]*(255-a))//255 for v in range(3))
   for k in range(64):bg[((y+65)*w+x+k)*4:((y+65)*w+x+k)*4+4]=bytes([155,105,88,255] if side==0 else [107,172,162,255])
png(OUT/'changes-before-after.png',w,h,[tuple(bg[i:i+4]) for i in range(0,len(bg),4)])
def original_digest(p):
    b=OUT/'backup'/p.relative_to(ROOT)
    newly_created={C9/'textures/item/norn_compass.png', C9/'textures/item/world_root_fragment.png', C9/'textures/block/world_root_echo.png', C9/'models/block/world_root_echo.json'}
    if p in newly_created and not b.exists():return None
    return hashlib.sha256((b if b.exists() else p).read_bytes()).hexdigest() if b.exists() or p.exists() else None
manifest=[{'path':str(p.relative_to(ROOT)).replace('\\','/'),'sha256Before':original_digest(p),'sha256After':hashlib.sha256(d.read_bytes()).hexdigest()} for p,d in written]
(OUT/'manifest.json').write_text(json.dumps(manifest,indent=2)+'\n',encoding='utf8');(OUT/'previews.json').write_text(json.dumps([n for n,_,_ in previews],indent=2)+'\n',encoding='utf8')
assert len({r['path'] for r in manifest})==len(manifest)
if args.apply:
 for p,d in written:
    if p.exists():
        b=OUT/'backup'/p.relative_to(ROOT);b.parent.mkdir(parents=True,exist_ok=True)
        if not b.exists():shutil.copy2(p,b)
    p.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(d,p)
print('Progression art stage:',len(manifest),'files;',len(previews),'texture pairs; applied=',args.apply)
