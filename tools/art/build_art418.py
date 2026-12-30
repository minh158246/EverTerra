
"""Art418: tiered native texture scale, 11 32px standard materials/utilities,
54 premium icons unchanged at 64px. Draw standard icons natively at 32,
not resize/blur Art417 sprites. Preserve all item IDs, equipment, code and recipes."""
from pathlib import Path
import ast, json, hashlib, math, struct, zlib, colorsys, zipfile, shutil, sys, random, subprocess
ROOT=Path(__file__).resolve().parents[2]
BASE=ROOT/'build/art417-final'
OUT=ROOT/'build/art418-final';OUT.mkdir(parents=True,exist_ok=True)
sha=lambda b:hashlib.sha256(b).hexdigest()
manifest=json.loads((BASE/'manifest.json').read_text())
LOW={'raw_nephrite','polished_nephrite','cloudjade_shard','stormshard','aether_crystal','copper_concentrate','adamant_ingot','divine_ichor','jade_seal','jade_bowl','world_root_fragment'}
# Use source-native geometry and palette definitions, not previous 64px PNGs.
ns={'math':math,'struct':struct,'zlib':zlib,'Path':Path,'random':random,'N':32,'S':1}
tree=ast.parse((ROOT/'tools/art/art415_material.py').read_text(encoding='utf8'))
body=[]
for n in tree.body:
    if isinstance(n,(ast.ClassDef,ast.FunctionDef)) and getattr(n,'name','') not in ['stage','put_png','decode','blit','digest']:
        body.append(n)
    elif isinstance(n,ast.Assign) and any(isinstance(t,ast.Name) and t.id in ('R','SPECS') for t in n.targets):
        body.append(n)
exec(compile(ast.Module(body=body,type_ignores=[]),'<original geometry>','exec'),ns)
Art=ns['Art'];C=ns['C'];png=ns['png'];SPECS=dict(ns['SPECS'])
# Material palettes with deliberate lower specular ceilings, rich shadows.
for mat,v in list(ns['R'].items()):
    shades=[]
    for i,c in enumerate(v):
        h,s,x=colorsys.rgb_to_hsv(*(p/255 for p in c[:3]))
        x=x*(.91 if i<=3 else .88)
        if i==0:x*=.87
        s=min(1,s*1.04+.015)
        shades.append(tuple(round(p*255) for p in colorsys.hsv_to_rgb(h,s,x))+(255,))
    ns['R'][mat]=tuple(shades)
# Planar light for stone and metal. Retain simple discrete graduated planes
# for glass only; gradients never spread across broad opaque faces.
origpoly=Art.poly
def planar(self,pts,c,gradient=0):
    origpoly(self,pts,c,0)
origell=Art.ell
def matteell(self,cx,cy,rx,ry,c,light=False):
    origell(self,cx,cy,rx,ry,c,False)
Art.poly=planar;Art.ell=matteell
def seal():
    a=Art()
    a.poly([(9,10),(12,7),(15,7),(15,2),(20,2),(22,6),(20,9),(26,12),(28,23),(20,29),(5,24),(4,15)],'jade:0')
    a.poly([(5,15),(11,11),(21,10),(26,14),(20,18),(5,18)],'jade:3')
    a.poly([(6,18),(20,18),(20,27),(6,23)],'jade:1')
    a.poly([(20,18),(26,14),(27,22),(20,27)],'jade:2')
    a.path([(6,15),(12,11),(20,11),(25,14)],'jade:4')
    a.rect(14,4,5,4,'jade:3');a.line(15,3,19,3,'jade:4')
    a.path([(9,19),(13,19),(13,21),(16,21),(16,24)],'jade:0');a.path([(10,20),(12,20),(12,22),(15,22),(15,24)],'gold:2');a.dot(23,20,'gold:3')
    a.path([(21,19),(25,17),(25,20)],'jade:3')
    return a,'jade:0'
def bowl():
    a=Art()
    a.poly([(2,10),(7,7),(19,6),(29,10),(30,13),(27,22),(21,27),(10,27),(5,22)],'jade:0')
    a.poly([(4,13),(9,18),(19,19),(28,14),(25,22),(20,25),(11,25),(6,21)],'jade:2')
    a.poly([(5,13),(12,10),(22,10),(27,13),(20,17),(11,17)],'jade:0')
    a.poly([(5,10),(10,8),(21,8),(27,11),(26,13),(21,11),(10,11),(6,13)],'jade:4')
    a.path([(7,18),(11,22),(18,23)],'jade:3');a.path([(5,10),(10,8),(17,8)],'jade:5');a.path([(9,15),(14,16),(19,16),(24,14)],'jade:3');a.line(11,19,15,20,'jade:4')
    a.path([(11,25),(20,25),(25,22)],'jade:1')
    a.rect(21,17,2,3,'jade:1');a.line(13,20,15,20,'jade:4')
    return a,'jade:0'
def rootfrag():
    a=Art()
    a.poly([(3,26),(7,17),(12,15),(10,9),(14,3),(19,5),(22,11),(28,9),(29,16),(24,22),(19,28),(11,29)],'wood:0')
    a.poly([(5,25),(9,18),(15,16),(14,10),(16,5),(19,8),(20,14),(26,12),(27,16),(22,22),(18,27),(11,27)],'wood:2')
    a.poly([(8,21),(13,16),(15,9),(17,5),(19,8),(19,16),(14,23),(10,26)],'jade:2')
    a.path([(8,24),(13,18),(16,15),(17,8)],'jade:4',1)
    a.path([(16,17),(22,16),(25,13)],'jade:3',1)
    a.path([(20,21),(17,24),(14,25)],'wood:1',1)
    a.path([(6,24),(9,22),(9,19)],'wood:3',1)
    a.rect(16,4,2,2,'jade:3')
    return a,'wood:0'
SPECS.update(jade_seal=seal,jade_bowl=bowl,world_root_fragment=rootfrag)
# Hand-set texture strokes at the actual 32px grid, each following a surface;
# only draw onto already filled pixels to avoid stray dots.
MARKS={
'raw_nephrite':[('stone:1',[(8,20),(10,21),(12,21)]),('stone:4',[(7,12),(8,11),(10,11)]),('jade:1',[(20,20),(21,22),(23,22)])],
'polished_nephrite':[('jade:2',[(10,11),(13,10),(15,10)]),('jade:1',[(8,21),(10,23),(13,23)]),('jade:3',[(20,20),(22,19)])],
'stormshard':[('violet:1',[(21,9),(23,9),(24,8)]),('violet:0',[(16,19),(17,20),(19,20)]),('storm:4',[(20,10),(18,12)])],
'cloudjade_shard':[('sky:1',[(18,18),(18,21)]),('sky:3',[(8,12),(10,15)]),('sky:2',[(22,19),(23,20)])],
'aether_crystal':[('violet:1',[(13,18),(13,21)]),('violet:2',[(21,21),(23,19)]),('violet:4',[(6,15),(8,18)])],
'copper_concentrate':[('copper:1',[(8,10),(10,11)]),('copper:2',[(20,20),(23,20)]),('copper:4',[(16,21),(19,21)]),('copper:1',[(23,15),(24,17)])],
'adamant_ingot':[('silver:2',[(11,16),(14,15),(17,15)]),('silver:1',[(8,24),(11,24)]),('silver:3',[(19,22),(22,21)]),('silver:5',[(7,14),(9,13)])],
'divine_ichor':[('gold:1',[(12,24),(16,25),(20,24)]),('silver:3',[(10,15),(10,17)]),('gold:4',[(15,19),(17,19)])],
'jade_bowl':[('jade:1',[(18,21),(20,22)]),('jade:3',[(9,20),(10,21)])],
'jade_seal':[('jade:1',[(23,21),(23,23)]),('jade:4',[(10,14),(13,13)])],
'world_root_fragment':[('wood:1',[(22,18),(21,20)]),('wood:3',[(12,23),(14,21)])]
}
textures={};images={};prevs={}
for id in LOW:
    a,edge=SPECS[id]();a.fringe(edge)
    old=a.a[:]
    for col,pts in MARKS.get(id,[]):a.path(pts,col,1)
    for k,p in enumerate(old):
        if not p[3]:a.a[k]=(0,0,0,0)
    assert len(a.a)==1024 and sum(1 for p in a.a if p[3])>100
    images[id]=a.a
def rects(p):
    a=[int(bool(x[3])) for x in p]
    for y in range(1,31):
      for x in range(1,31):
        if all(p[(y+j)*32+x+i][3] for j in range(-1,2) for i in range(-1,2)):a[y*32+x]=2
    active={};out=[]
    for y in range(32):
        st=0;v=a[y*32];runs=[]
        for x in range(1,33):
            cur=a[y*32+x] if x<32 else -1
            if cur!=v:
                if v:runs.append((st,x,v))
                st=x;v=cur
        for k in list(active):
            if k not in runs:out.append((k[0],active.pop(k),k[1],y,k[2]))
        for k in runs:active.setdefault(k,y)
    for k,y in active.items():out.append((k[0],y,k[1],32,k[2]))
    return out
entry={};result=[];changed=[]
def baseid(p):
    return p.stem.replace('_relief','').replace('_side','')
for r in manifest:
    p=ROOT/r['path'];data=p.read_bytes()
    assert sha(data)==r['sha256After'],p
    id=baseid(p)
    if id in LOW:
        if p.suffix=='.png' and not p.stem.endswith('_side'):
            t=OUT/'stage'/r['path'];png(t,32,32,images[id]);data=t.read_bytes()
        elif p.suffix=='.json' and p.stem.endswith('_relief'):
            m=json.loads(data);dep=max(el['to'][2]-el['from'][2] for el in m['elements']);els=[]
            for x0,y0,x1,y1,lvl in rects(images[id]):
                uv=[x0/2,y0/2,x1/2,y1/2];z=dep/2*(.55 if lvl==1 else 1)
                side={'texture':'#side','uv':[0,0,16,16]}
                els.append({'from':[x0/2,(32-y1)/2,8-z],'to':[x1/2,(32-y0)/2,8+z],'faces':{'north':{'texture':'#front','uv':uv},'south':{'texture':'#front','uv':uv},'up':side,'down':side,'east':side,'west':side}})
            m['elements']=els;assert len(els)<150
            data=(json.dumps(m,indent=2)+'\n').encode()
        # side texture remains the existing 8px native bevel; no need to change it.
    q=OUT/'stage'/r['path'];q.parent.mkdir(parents=True,exist_ok=True);q.write_bytes(data)
    e=r.copy();e['sha256Before']=r['sha256After'];e['sha256After']=sha(data);result.append(e)
    entry[r['path'].split('/resources/')[1]]=data
    if e['sha256After']!=e['sha256Before']:changed.append(e)
icons={Path(k).stem:struct.unpack('>II',v[16:24]) for k,v in entry.items() if '/textures/item/' in k and k.endswith('.png') and not k.endswith('_side.png')}
assert len(icons)==65 and {k for k,v in icons.items() if v==(32,32)}==LOW and all(v in [(32,32),(64,64)] for v in icons.values())
assert all(icons[k]==(64,64) for k in icons if k not in LOW)
pack=OUT/'EverTerra-Art418-Tiered-Textures.zip'
with zipfile.ZipFile(pack,'w',zipfile.ZIP_DEFLATED) as z:
    z.writestr('pack.mcmeta',json.dumps({'pack':{'description':'EverTerra Art418: native 32px materials, premium 64px relics','min_format':[97,1],'max_format':[97,1]}}))
    for k,v in sorted(entry.items()):z.writestr(k,v)
with zipfile.ZipFile(pack) as z:assert z.testzip() is None and all(z.read(k)==v for k,v in entry.items())
(OUT/'manifest.json').write_text(json.dumps(result,indent=2));(OUT/'changed.json').write_text(json.dumps(changed,indent=2));(OUT/'texture-tiers.json').write_text(json.dumps({k:v[0] for k,v in sorted(icons.items())},indent=2))
shutil.copy2(BASE/'item-ids.json',OUT/'item-ids.json')
# view both variants at common real display scales. Source-native 32px layouts.
w=6*148;h=math.ceil(len(LOW)/6)*101;sheet=[(76,78,83,255)]*(w*h)
for j,id in enumerate(sorted(LOW)):
    r=next(r for r in manifest if Path(r['path']).stem==id and r['path'].endswith('.png'))
    for k,p in enumerate([ROOT/r['path'],OUT/'stage'/r['path']]):
        data=subprocess.check_output(['ffmpeg','-v','error','-i',str(p),'-vf','scale=64:64:flags=neighbor','-frames:v','1','-threads','1','-pix_fmt','rgba','-f','rawvideo','-'])
        x=j%6*148+5+k*70;y=j//6*101+4
        for yy in range(64):
          for xx in range(64):
            c=tuple(data[(yy*64+xx)*4:(yy*64+xx)*4+4])
            if c[3]:sheet[(y+yy)*w+x+xx]=c
        for yy in range(24):
          for xx in range(24):
            pos=(int(yy*64/24)*64+int(xx*64/24))*4;c=tuple(data[pos:pos+4])
            if c[3]:sheet[(y+71+yy)*w+x+20+xx]=c
        for i in range(60):sheet[(y+66)*w+x+i]=(173,116,102,255) if k==0 else (118,194,152,255)
png(OUT/'Art418-materials-64-vs-32.png',w,h,sheet)
print('Art418',len(icons),'icons;',len(LOW),'native 32px;',len(icons)-len(LOW),'unchanged 64px;',len(changed),'changed paths;',sha(pack.read_bytes()))


