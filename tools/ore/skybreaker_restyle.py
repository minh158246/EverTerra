"""Native Minecraft 3D lightning relic models; new procedural materials, no downloaded art."""
import math,json,random,struct,zlib,zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
AS=ROOT/'src/main/resources/assets/everterra_next'
MD=AS/'models/item'
TX=AS/'textures/item'
SIDES=('north','south','east','west','up','down')
SIZE=128
NFRAMES=12
BASELINE=ROOT/"playable/everterra-next-1.0.0-preview-78-regional-relics-local.jar"
def baseline(name):
    with zipfile.ZipFile(BASELINE) as z:return json.loads(z.read("assets/everterra_next/models/item/"+name+".json"))
def rgb(s):
    return tuple(bytes.fromhex(s))
def mix(a,b,f):
    return tuple(round(x+(y-x)*max(0,min(1,f))) for x,y in zip(a,b))
def png(path,w,h,data):
    def c(t,b):return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b)&0xffffffff)
    raw=b''.join(b'\0'+bytes(data[i*w*4:(i+1)*w*4]) for i in range(h))
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+c(b'IHDR',struct.pack('>2I5B',w,h,8,6,0,0,0))+c(b'IDAT',zlib.compress(raw,9))+c(b'IEND',b''))
def q(x):return round(x,3)
class Atlas:
    def __init__(self,name):
        self.name=name;self.tiles={}
    def add(self,name,base,high,mode='stone',phase=0):
        if name not in self.tiles:self.tiles[name]=(len(self.tiles),rgb(base),rgb(high),mode,phase)
        return name
    def uv(self,name):
        i=self.tiles[name][0];x=i%16;y=i//16
        return [x+.05,y+.05,x+.95,y+.95]
    def frame(self,t):
        d=bytearray(SIZE*SIZE*4)
        for name,(i,b,h,m,p) in self.tiles.items():
            for y in range(8):
                for x in range(8):
                    r=random.Random(411*i+73*y+17*x)
                    pulse=.5+.5*math.sin((t-p)*math.tau/NFRAMES)
                    if m=='stone':
                        g=.06+.12*r.random()+(.22 if x<2 and y<4 else .0)
                        c=mix(b,h,g)
                    elif m=='metal':
                        c=mix(b,h,.7 if x in (0,1) or y==0 else .27 if x<5 else .10)
                    elif m=='crack':
                        bend=2+int(y in (2,3,5))+int(y in (6,7))
                        k=abs(x-bend)
                        c=mix(b,h,(.65+.35*pulse) if k<=0 else (.38+.25*pulse) if k==1 else (.12+.08*pulse))
                    else:
                        # arc segments switch between violet and warm-white, with occasional dim phase;
                        # the full joined rod stays visible rather than strobing discontinuous dots.
                        c=mix(b,h,.3+.7*pulse)
                        if x in (3,4):c=mix(c,h,.45)
                    off=((i//16*8+y)*SIZE+i%16*8+x)*4
                    d[off:off+4]=bytes((*c,255))
        return d
    def save(self):
        p=TX/(self.name+'.png')
        png(p,SIZE,SIZE*NFRAMES,b''.join(self.frame(i) for i in range(NFRAMES)))
        p.with_suffix('.png.mcmeta').write_text(json.dumps({'animation':{'frametime':2,'width':SIZE,'height':SIZE,'interpolate':True}},separators=(',',':')),encoding='utf-8')
a=Atlas('skybreaker_lightning_atlas')
for key,lo,hi in [('deep','100b1c','412650'),('dark','1e102c','58376c'),('edge','352044','78508f'),('charcoal','181420','514350')]:
    a.add(key,lo,hi)
a.add('metal','30233b','755f90','metal')
a.add('gold','59412e','ba8957','metal')
a.add('gold_edge','9a7043','f1d397','metal')
for i in range(4):
    a.add('crack'+str(i),'6b229b','fff4ff','crack',i*3)
    a.add('arc'+str(i),'b46bff','fffaff','glow',i*3)
    a.add('arc_dim'+str(i),'8050e2','e5c5ff','glow',i*3+1)
a.save()
def box(lo,hi,mat,emit=0,rotation=None):
    e={'from':list(map(q,lo)),'to':list(map(q,hi)),'faces':{d:{'texture':'#atlas','uv':a.uv(mat)} for d in SIDES}}
    if emit:e['light_emission']=emit;e['shade']=False
    if rotation:e['rotation']=rotation
    assert all(-16<=p<=32 for p in e['from']+e['to']) and all(x<y for x,y in zip(e['from'],e['to']))
    return e
def face_voxels():
    vox=set()
    for x in range(-5,6):
        for y in range(-5,6):
            for z in range(-5,6):
                if x*x+y*y+z*z<=23.2+0.65*math.sin(1.4*x+2*y-2.3*z):
                    vox.add((x,y,z))
    shell=[p for p in sorted(vox) if any(tuple(p[j]+d[j] for j in range(3)) not in vox for d in [(1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)])]
    elements=[]
    for x,y,z in shell:
        # Twin skewed faults intersect and branch across the dark irregular core.
        f=abs(x+.68*y-.43*z+.7*math.sin(y*1.1+z*.7))
        g=abs(z-.78*y-.35*x+.6*math.cos(x*1.25+y*.6))
        n=abs(x-.74*z+.56*y-2+.4*math.sin(z*1.3))
        rand=random.Random((x+6)*10000+(y+6)*100+z+6)
        bright=f<.48 or g<.40 or (n<.30 and y>0)
        border=f<1.22 or g<1.05 or (n<.75 and y>0)
        mat='crack'+str((x+z-y)%4) if bright else 'edge' if border else rand.choice(['deep','dark','dark','charcoal'])
        radius=math.sqrt(x*x+y*y+z*z)
        off=-.10 if bright else .05 if border else rand.uniform(-.03,.12)
        cent=[8+.83*c+(off*c/radius if radius else 0) for c in (x,y,z)]
        half=.433 if not bright else .425
        elements.append(box([c-half for c in cent],[c+half for c in cent],mat,12 if bright else 0))
    return elements
def axis_chain(elements,points,phase,width=.20):
    # Axis-aligned lightning path is a connected voxel rod, not sprite grains.
    # Add a dark-purple sheath and bright inner core at each authored bend.
    for j,(p,k) in enumerate(zip(points,points[1:])):
        cur=list(p); order=sorted(range(3),key=lambda d:abs(k[d]-cur[d]),reverse=True)
        for dim in order:
            span=k[dim]-cur[dim]
            if abs(span)<.065:continue
            new=cur.copy();new[dim]=k[dim]
            for r,mat,emit in [(width,'arc'+str(phase%4),15)]:
                lo=[min(x,y)-r for x,y in zip(cur,new)]
                hi=[max(x,y)+r for x,y in zip(cur,new)]
                elements.append(box(lo,hi,mat,emit))
            cur=new
def rot(p,k):
    x,y,z=p;x-=8;z-=8
    for _ in range(k):x,z=-z,x
    return (8+x,y,8+z)
# A compact brilliant nucleus inside mostly empty space: no skin, no fruit, no metal crown.
E=[]
a.add("nucleus","d189ff","ffffff","glow",0)
a.add("plasma","6a37d7","dabbff","glow",3)
for x in range(-2,3):
    for y in range(-2,3):
        for z in range(-2,3):
            square=x*x+y*y+z*z
            if square>4.2:continue
            center=(8+.62*x,8+.62*y,8+.62*z)
            E.append(box([c-.32 for c in center],[c+.32 for c in center],"nucleus" if square<=2 else "plasma",15))
def unit(p):
    l=math.sqrt(sum(x*x for x in p));return tuple(x/l for x in p)
def cross(u,v):return (u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0])
# The inventory model has sparse, connected, irregular 3D lightning curves.
# More rapidly changing native render-layer arcs supplement it when held.
for k,normal in enumerate(((0.4,1,.3),(.8,.1,1),(1,-.8,.5),(-.4,.3,1))):
    n=unit(normal);u=unit(cross(n,(0,1,0)));v=unit(cross(n,u))
    pts=[]
    for j in range(10):
        A=.8*k+j*(1.28*math.pi/9)
        r=4.2+.56*math.sin(j*2.7+k*1.8)
        tilt=.18*math.sin(j*2.1+k)
        pts.append(tuple(8+r*(u[i]*math.cos(A)+v[i]*math.sin(A))+tilt*n[i] for i in range(3)))
    axis_chain(E,pts,k,.062)
    first=pts[3];end=pts[5]
    p=tuple(8+(first[i]-8)*.55 for i in range(3))
    m=tuple((first[i]+p[i])*.5 + (.22 if i==(k%3) else 0) for i in range(3))
    axis_chain(E,[first,m,p],(k+1)%4,.045)
a.save()
old=baseline("thunder_decree_3d")
display=old['display']
for k in ['firstperson_lefthand','firstperson_righthand']:
    display[k]['scale']=[.82]*3
    display[k]['translation']=[0,3.2,1.7]
for k in ['thirdperson_lefthand','thirdperson_righthand']:
    display[k]['scale']=[.86]*3
display['gui']={'rotation':[24,35,-7],'translation':[0,0,0],'scale':[1.18]*3}
display['fixed']={'rotation':[15,30,0],'translation':[0,0,0],'scale':[1.1]*3}
model={'ambientocclusion':False,'gui_light':'side','textures':{'atlas':'everterra_next:item/skybreaker_lightning_atlas','particle':'everterra_next:item/skybreaker_lightning_atlas'},'elements':E,'display':display}
(MD/'thunder_decree_3d.json').write_text(json.dumps(model,separators=(',',':')),encoding='utf-8')
# Heavenstorm pendant: retain the established jewellery geometry and clearly identify it with the same electric palette.
p=MD/'thunder_pendant_3d.json';j=baseline("thunder_pendant_3d")
palette={ (4,12):'metal',(0,4):'gold',(12,4):'crack1',(8,4):'dark',(4,0):'gold_edge' }
new=[]
for e in j['elements']:
    fs=e['faces'];first=next(iter(fs.values()))
    if first['texture']=='#aura':continue  # replace flat lightning cards with native electric edges
    for face in fs.values():
        u,v=face['uv'][:2];name=palette.get((int(u),int(v)),'edge')
        face['texture']='#atlas';face['uv']=a.uv(name)
    if palette.get((int(first['uv'][0]),int(first['uv'][1])))=='crack1':e['light_emission']=12
    # emission on converted faces with luminous fissures.
    if any(face['uv']==a.uv('crack1') for face in fs.values()):e['light_emission']=12;e['shade']=False
    new.append(e)
j['textures']={'atlas':'everterra_next:item/skybreaker_lightning_atlas','particle':'everterra_next:item/skybreaker_lightning_atlas'}
# Tiny lightning scribes at the face of the pendant, away from the necklace chain.
for z in [6.5,9.5]:
    axis_chain(new,[(7.0,7.1,z),(8.3,8.4,z),(7.70,9.1,z),(9.0,10.4,z)],1,.055)
j['elements']=new
p.write_text(json.dumps(j,separators=(',',':')),encoding='utf-8')
# Frostcore retains its icy crystal ornament, but drops old flat particle planes.
p=MD/'frostcore_ring_3d.json';j=baseline("frostcore_ring_3d")
j['elements']=[e for e in j['elements'] if next(iter(e['faces'].values()))['texture']!='#aura']
j['textures'].pop('aura',None)
for e in j['elements']:
    # Crystal tips use bright existing palette instead of static dot overlays.
    if any(f['uv'][0]>12 and f['uv'][1]>12 for f in e['faces'].values()):
        e['light_emission']=5
p.write_text(json.dumps(j,separators=(',',':')),encoding='utf-8')
print(f'Skybreaker: {len(E)} model elements, {len(a.tiles)} material tiles, {NFRAMES} animated frames')
print('Skybreaker bounds:',[min(e['from'][i] for e in E) for i in range(3)],[max(e['to'][i] for e in E) for i in range(3)])
print('Heavenstorm:', len(new),'elements; Frostcore:',len(j['elements']))
