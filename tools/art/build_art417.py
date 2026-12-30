
"""Art417: Minecraft-native material clusters and stepped relief.
Original Art416 pixel silhouettes as source; no AI textures, diffusion, blur or noise.
Major surfaces use discrete 2px clusters, metal etch marks, stone chips, cloth stitches
and a separate highlight budget for magical objects; GUI meshes have two actual depths.
Can stage or apply; exact previous asset bytes verified and backed up.
"""
from pathlib import Path
import ast, json, math, colorsys, hashlib, zipfile, shutil, struct, sys, collections
ROOT=Path(__file__).resolve().parents[2]
BASE=ROOT/'build/art416-final'
OUT=ROOT/'build/art417-final'; OUT.mkdir(parents=True,exist_ok=True)
src=(ROOT/'tools/art/art415_access64.py').read_text(encoding='utf8')
# Reuse repository's native RGBA bitmap codec only.
ns={'Path':Path,'struct':struct,'zlib':__import__('zlib')}
tree=ast.parse(src)
exec(compile(ast.Module(body=[n for n in tree.body if isinstance(n,(ast.ClassDef,ast.FunctionDef)) and n.name in ['_color','Bitmap','Image']],type_ignores=[]),'<codec>','exec'),ns)
Bitmap=ns['Bitmap'];Image=ns['Image']
sha=lambda a:hashlib.sha256(a).hexdigest()
old=json.loads((BASE/'manifest.json').read_text())
entry={}; records=[]; previews=[]
def rgb(h):return tuple(bytes.fromhex(h))+(255,)
def clamp(x):return max(0,min(255,round(x)))
def value(p):return .299*p[0]+.587*p[1]+.114*p[2]
def hsv(p):return colorsys.rgb_to_hsv(*[v/255 for v in p[:3]])
def tint(p,m,d=0):return tuple(clamp(v*m+d) for v in p[:3])+(255,)
# Surface forms, selected by object identity (not a uniform texture overlay).
stone=set('raw_nephrite polished_nephrite stormshard cloudjade_shard aether_crystal copper_concentrate clockwork_shard origin_glass titan_heart thunderheart world_root_fragment'.split())
cosmic=set('chaos_core collapsed_star stygian_soul void_germ origin_sigil'.split())
glass=set('abyssal_pearl tideward_pearl divine_ichor longevity_elixir frostcore_ring'.split())
cloth=set('aegis_mantle fatebound_spindle titan_writ'.split())
wood=set('lyre_of_the_sun demeter_emblem dionysus_emblem world_root_fragment'.split())
ceramic=set('pandoras_pithos jade_bowl thyrsian_chalice hestia_emblem'.split())
def kind(id):
    if id in cosmic:return 'cosmic'
    if id in cloth:return 'cloth'
    if id in wood:return 'wood'
    if id in stone:return 'stone'
    if id in glass:return 'glass'
    if id in ceramic:return 'ceramic'
    if id.endswith('_seal') or id in {'jade_pendant','jade_ring','jade_bracelet','norn_compass'}:return 'carved'
    return 'metal'

# Palette keeps original deity hue, uses warm daylight/cool shadow and a lower
# specular ceiling. High energy pixels keep a distinct local hot core.
def palette(p,mat):
    if not p[3]:return (0,0,0,0)
    h,s,v=hsv(p)
    # avoid high-value pastels washing out the outline
    top={'metal':.87,'carved':.86,'stone':.87,'ceramic':.86,'wood':.86,'cloth':.87,'glass':.94,'cosmic':.98}[mat]
    if v>.80:
        vv=.80+(v-.80)*(top-.80)/.20
        ss=min(.85,s+.04 if mat not in ('glass','cosmic') else s)
    else:
        vv=v*(.92 if v>.32 else .84)
        ss=min(.94,s*1.03+.015)
    # color shifts are small and material-dependent; no generic grey filter.
    if v<.40 and mat in ('metal','stone','carved','ceramic'):
        h=(h-.018 if .06<h<.20 else h+.012)%1
    c=colorsys.hsv_to_rgb(h,ss,vv)
    return tuple(clamp(x*255) for x in c)+(255,)

def paint(im,id):
    mat=kind(id);N=64
    original=im.p[:];p=[palette(c,mat) for c in original]
    # 32 logical cells at 64 genuine pixels. Choose a single face shade within
    # similar regions, while deliberate engravings and fine silhouette survive.
    out=p[:]
    for y in range(0,N,4):
      for x in range(0,N,4):
        idx=[(y+j)*N+x+i for j in range(4) for i in range(4)]
        q=[p[k] for k in idx]
        if not all(c[3] for c in q):continue
        
        if max(value(t) for t in q)-min(value(t) for t in q)<46 and max(max(t[i] for t in q)-min(t[i] for t in q) for i in range(3))<64:
            mode=collections.Counter(q).most_common(1)[0][0]
            for i in idx:out[i]=mode
    # Deliberate region-specific surface marks, constrained to large solid
    # patches, not random freckles or noise. Use staggered 2-5px stepped shapes.
    whole=out[:]
    templates={
      'stone':[(0,0),(1,0),(2,0),(2,1),(3,1),(3,2)],
      'metal':[(0,0),(1,0),(2,0),(3,0),(4,0),(0,1),(1,1)],
      'carved':[(0,0),(1,0),(2,0),(0,1),(0,2),(1,2),(2,2)],
      'ceramic':[(0,0),(1,0),(2,0),(3,0),(1,1),(2,1)],
      'glass':[(0,0),(0,1),(0,2),(1,2),(1,3)],
      'cloth':[(0,0),(1,0),(0,1),(1,1),(0,2),(1,2)],
      'wood':[(0,0),(0,1),(1,1),(1,2),(1,3),(2,3),(2,4)],
      'cosmic':[(0,0),(1,0),(1,1),(2,1),(2,2)],
    }
    # Space placements across object. Phase by distinct ID to avoid identical
    # repetition, but always use the relevant material geometry.
    phase=sum(ord(c) for c in id)%7
    gap={'stone':10,'metal':11,'carved':10,'ceramic':10,'glass':15,'cloth':8,'wood':9,'cosmic':14}[mat]
    for yy in range(7,57,gap):
      for xx in range(6+(yy//gap%2)*3,57,gap):
        x=xx+(phase%3);y=yy+((phase+xx//gap)%3)
        c=whole[y*N+x]
        if not c[3] or not 68<value(c)<195:continue
        h,s,v=hsv(c)
        if mat=='glass' and s<.18:continue
        # Only place marks on a genuine continuous surface; never on glyphs or thin outlines.
        near=[whole[(y+j)*N+x+i] for j in range(-2,5) for i in range(-2,6) if 0<=y+j<N and 0<=x+i<N]
        if sum(v[3]>0 and sum(abs(v[i]-c[i]) for i in range(3))<64 for v in near)<len(near)*.66:continue
        contrast={'stone':.68,'metal':.72,'carved':.70,'ceramic':.80,'glass':.87,'cloth':.73,'wood':.70,'cosmic':.80}[mat]
        dark=tint(c,contrast)
        bright=tint(c,1.09,3)
        shape={(dx*2+u,dy*2+v) for dx,dy in templates[mat] for u in range(2) for v in range(2)}
        for dx,dy in shape:
            if not (0<=x+dx<N and 0<=y+dy<N):continue
            k=(y+dy)*N+x+dx
            if not whole[k][3] or sum(abs(whole[k][i]-c[i]) for i in range(3))>65:continue
            out[k]=dark
            if mat in ('stone','metal','carved','ceramic','wood') and y+dy+1<N:
                j=(y+dy+1)*N+x+dx
                if (dx,dy+1) not in shape and whole[j][3] and sum(abs(whole[j][i]-c[i]) for i in range(3))<45:out[j]=bright
    # Matte angular border on lower-right; upper-left border only on interior
    # material, not a continuous white sticker rim.
    q=out[:]
    for y in range(1,N-1):
      for x in range(1,N-1):
        i=y*N+x;c=q[i]
        if not c[3]:continue
        nw=not(q[i-1][3] and q[i-N][3])
        se=not(q[i+1][3] and q[i+N][3])
        if se and value(c)>56:out[i]=tint(c,.75)
        elif nw and value(c)>155 and mat not in ('cosmic','glass'):out[i]=tint(c,.88)
    im.p=out
    return im

def depthmap(im):
    # Extrude the body (one level) and add a recessed rim with broad
    # center relief. 2px cells prevent overfine micro-cuboids.
    p=im.p;N=64
    a=[0 if not x[3] else 1 for x in p]
    for y in range(2,62,2):
      for x in range(2,62,2):
        # two-pixel margin: step rises from base, holes stay open
        if all(p[j*N+i][3] for j in range(y-2,y+4) for i in range(x-2,x+4)):
            for dy in range(2):
              for dx in range(2):a[(y+dy)*N+x+dx]=2
    return a
def rects(a):
    active={};out=[]
    for y in range(64):
        st=0;runs=[];v=a[y*64]
        for x in range(1,65):
            cur=a[y*64+x] if x<64 else -1
            if cur!=v:
                if v:runs.append((st,x,v))
                st=x;v=cur
        for k in list(active):
            if k not in runs:out.append((k[0],active.pop(k),k[1],y,k[2]))
        for k in runs:active.setdefault(k,y)
    for k,y in active.items():out.append((k[0],y,k[1],64,k[2]))
    return out

def stage(r,data):
    q=OUT/'stage'/r['path'];q.parent.mkdir(parents=True,exist_ok=True);q.write_bytes(data)
    e=r.copy();e['sha256Before']=r['sha256After'];e['sha256After']=sha(data);records.append(e);entry[r['path'].split('/resources/')[1]]=data
    return q
def pngbytes(im,p):
    im.save(p);return p.read_bytes()
rmap={r['path']:r for r in old};images={}
for r in old:
    p=ROOT/r['path'];assert sha(p.read_bytes())==r['sha256After'],p
    if p.suffix=='.png' and not p.stem.endswith('_side'):
        im=Image.open(p);assert im.size==(64,64);prev=im.copy();paint(im,p.stem);images[p.stem]=im
        temp=OUT/'temporary.png';stage(r,pngbytes(im,temp));previews.append((p.stem,prev,im))
for r in old:
    p=ROOT/r['path']
    if p.stem.endswith('_side'):
        id=p.stem[:-5];pals=[c for c in images[id].p if c[3] and 60<value(c)<185]
        base=sorted(pals,key=value)[len(pals)//2];im=Bitmap((8,8))
        for y in range(8):
          for x in range(8):
            # Thick bevel and chipped step on edge, not smooth side strip.
            c=tint(base,1.02 if y<2 else .78 if y<6 else .52)
            if y in (3,4) and x in (1,2,6):c=tint(base,.62)
            im[x,y]=c
        stage(r,pngbytes(im,OUT/'temporary.png'))
    elif p.suffix=='.json':
        id=p.stem.replace('_relief','');m=json.loads(p.read_text());old_e=m['elements'][0];dep=old_e['to'][2]-old_e['from'][2]
        a=depthmap(images[id]);rs=rects(a)
        if len(rs)>190:
            a=[int(v>0) for v in a];rs=rects(a)
        els=[]
        for x0,y0,x1,y1,lvl in rs:
            uv=[x0/4,y0/4,x1/4,y1/4];side={'texture':'#side','uv':[0,0,16,16]}
            z=dep/2*(.72 if lvl==1 else 1.35)
            els.append({'from':[x0/4,(64-y1)/4,8-z],'to':[x1/4,(64-y0)/4,8+z],
                        'faces':{'north':{'texture':'#front','uv':uv},'south':{'texture':'#front','uv':uv},
                                 'up':side,'down':side,'east':side,'west':side}})
        m['elements']=els
        # retain manually painted front luminance, more oblique to show side faces.
        m['display']['gui']['rotation']=[12,-23,0]
        m['display']['gui']['scale']=[.98,.98,.98]
        stage(r,(json.dumps(m,indent=2)+'\n').encode())
assert len(entry)==129 and len(images)==65
# Compare sample sheet at 64px and 32px on inventory gray.
for grp,subset in [('materials',[row for row in previews if not row[0].endswith('_emblem') and kind(row[0]) in ('stone','cosmic','glass')]),('accessories',previews[:17]),('all',previews)]:
    n=len(subset);w=8*146;h=math.ceil(n/8)*102
    sheet=Bitmap((w,h),'#43454b')
    for j,(id,prev,im) in enumerate(subset):
        x=j%8*146;y=j//8*102
        for k,src in enumerate([prev,im]):
            sheet.alpha_composite(src,(x+4+k*70,y+4)); sheet.alpha_composite(src.resize((28,28)),(x+19+k*70,y+70))
            for i in range(60):sheet[x+5+k*70+i,y+68]='#bb8270' if k==0 else '#97c3a1'
    sheet.save(OUT/(grp+'-compare.png'))
with zipfile.ZipFile(OUT/'EverTerra-Art417-Minecraft-Material.zip','w',zipfile.ZIP_DEFLATED) as z:
    z.writestr('pack.mcmeta',json.dumps({'pack':{'description':'EverTerra Art417 - Minecraft material clusters & layered GUI relief','min_format':[97,1],'max_format':[97,1]}}))
    for k,v in sorted(entry.items()):z.writestr(k,v)
with zipfile.ZipFile(OUT/'EverTerra-Art417-Minecraft-Material.zip') as z:
    assert z.testzip() is None and all(z.read(k)==v for k,v in entry.items())
(OUT/'manifest.json').write_text(json.dumps(records,indent=2));shutil.copy2(BASE/'item-ids.json',OUT/'item-ids.json')
if '--apply' in sys.argv:
    for r in records:
        p=ROOT/r['path'];q=OUT/'stage'/r['path']
        assert sha(p.read_bytes())==r['sha256Before'],p
        backup=OUT/'backup'/r['path'];backup.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(p,backup);shutil.copy2(q,p)
print('Art417:',len(images),'native icons,',len(entry),'asset paths,',sum(r['sha256Before']!=r['sha256After'] for r in records),'changed. Applied:','--apply' in sys.argv)


