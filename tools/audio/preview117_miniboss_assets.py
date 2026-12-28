import json, math, hashlib, wave, subprocess, tempfile, concurrent.futures, sys, importlib.util
from pathlib import Path
# Small dependency-free rasterizer for mod-native generated texture assets.
import struct,zlib
class Canvas:
    def __init__(self,mode,size):
        self.mode=mode; self.size=size; self.w,self.h=size;self.buf=bytearray(self.w*self.h*4)
    def put(self,x,y,c):
        if 0<=x<self.w and 0<=y<self.h:
            x=int(x);y=int(y);i=(y*self.w+x)*4;self.buf[i:i+4]=bytes(tuple(c)+(255,)*(4-len(c)))
    def __setitem__(self,pos,c):self.put(*pos,c)
    def load(self):return self
    def filter(self,b):return self
    def save(self,p):
        def chunk(k,x):return struct.pack('>I',len(x))+k+x+struct.pack('>I',zlib.crc32(k+x)&0xffffffff)
        rows=b''.join(b'\0'+self.buf[y*self.w*4:(y+1)*self.w*4] for y in range(self.h))
        Path(p).write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',self.w,self.h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(rows,9))+chunk(b'IEND',b''))
class Image:
    new=Canvas
    @staticmethod
    def alpha_composite(a,b):
        for y in range(a.h):
            for x in range(a.w):
                i=(y*a.w+x)*4
                if b.buf[i+3]:a.put(x,y,tuple(b.buf[i:i+4]))
        return a
class ImageFilter:
    GaussianBlur=lambda x:x
class Draw:
    def __init__(self,im):self.im=im
    def line(self,pts,fill,width=1,**kw):
        for a,b in zip(pts,pts[1:]):
            n=max(1,int(math.hypot(b[0]-a[0],b[1]-a[1])*1.6))
            for j in range(n+1):
                x=round(a[0]+(b[0]-a[0])*j/n);y=round(a[1]+(b[1]-a[1])*j/n)
                for dy in range(-width//2+1,width//2+1):
                    for dx in range(-width//2+1,width//2+1):self.im.put(x+dx,y+dy,fill)
    def polygon(self,pts,fill):
        for y in range(max(0,int(min(q[1] for q in pts))),min(self.im.h,int(max(q[1] for q in pts))+1)):
            xs=[]
            for a,b in zip(pts,pts[1:]+pts[:1]):
                if (a[1]<=y<b[1]) or (b[1]<=y<a[1]):xs.append(a[0]+(b[0]-a[0])*(y-a[1])/(b[1]-a[1]))
            xs.sort()
            for a,b in zip(xs[::2],xs[1::2]):
                for x in range(round(a),round(b)+1):self.im.put(x,y,fill)
    def ellipse(self,b,fill=None,outline=None,width=1):
        x0,y0,x1,y1=b;cx=(x0+x1)/2;cy=(y0+y1)/2;rx=(x1-x0)/2;ry=(y1-y0)/2
        for y in range(y0,y1+1):
            for x in range(x0,x1+1):
                q=((x-cx)/rx)**2+((y-cy)/ry)**2
                if q<=1 and outline and q>=(1-width/min(rx,ry))**2:self.im.put(x,y,outline)
                elif q<=1 and fill:self.im.put(x,y,fill)
    def arc(self,b,start,end,fill,width=1):
        x0,y0,x1,y1=b;cx=(x0+x1)/2;cy=(y0+y1)/2;rx=(x1-x0)/2;ry=(y1-y0)/2
        self.line([(cx+rx*math.cos(math.radians(a)),cy+ry*math.sin(math.radians(a))) for a in range(start,end+1)],fill,width)
class ImageDraw:
    Draw=Draw

ROOT=Path('src/main/resources/assets/everterra_next')
def writej(path,obj):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(obj,indent=2,ensure_ascii=False)+'\n',encoding='utf-8')
def mix(a,b,k): return tuple(round(a[i]*(1-k)+b[i]*k) for i in range(3))
tokens=['thunderheart','abyssal_pearl','stygian_soul','crown_of_eternity']
blocks=['zeus_votive','poseidon_votive','hades_votive','chronos_votive']
names=['Thunderheart','Abyssal Pearl','Stygian Soul','Crown of Eternity']
gods=['Zeus','Poseidon','Hades','Chronos']
colors=[(255,194,60),(35,210,232),(84,220,163),(242,186,106)]
secondary=[(255,248,202),(175,244,255),(160,89,228),(181,218,255)]
lang=Path('src/client/resources/assets/everterra_next/lang/en_us.json')
ls=json.loads(lang.read_text(encoding='utf-8'))
def elements(parts):
    faces=['north','south','east','west','up','down']
    return [{'from':a,'to':b,'faces':{f:{'texture':'#'+tex} for f in faces}} for a,b,tex in parts]
for i,(token,block,name,god,c,s) in enumerate(zip(tokens,blocks,names,gods,colors,secondary)):
    ls['item.everterra_next.'+token]=name
    ls['block.everterra_next.'+block]=god+' Votive Pedestal'
    # 128px original layered gem motifs; no external textures.
    im=Image.new('RGBA',(128,128))
    d=ImageDraw.Draw(im)
    glow=Image.new('RGBA',im.size);g=ImageDraw.Draw(glow);g.ellipse((22,21,108,107),fill=(*c,95));im=Image.alpha_composite(im,glow.filter(ImageFilter.GaussianBlur(12)))
    d=ImageDraw.Draw(im)
    pts=[(64,9),(100,35),(112,75),(84,112),(43,112),(16,76),(28,35)]
    d.polygon(pts,fill=(25,23,34,255));d.line(pts+[pts[0]],fill=(*mix(c,(213,222,232),.22),255),width=4,joint='curve')
    inner=[(64,17),(91,38),(101,73),(79,102),(48,102),(27,73),(37,38)]
    d.polygon(inner,fill=(*mix(c,(13,23,44),.6),255))
    for j in range(7):
        a=inner[j];b=inner[(j+1)%7]
        shade=mix(c,(10,14,28), .28+.3*(j/7))
        d.polygon([a,b,(64,65)],fill=(*shade,255))
        d.line([a,(64,65)],fill=(*mix(c,s,.4),230),width=1)
    if i==0:
        q=[(70,29),(43,66),(63,66),(51,99),(87,56),(67,56)]
        d.polygon(q,fill=(*s,255));d.line(q+[q[0]],fill=(*c,255),width=2)
    elif i==1:
        for n in range(4):
            d.arc((34+n*5,36+n*5,94-n*5,96-n*5),25+n*35,302+n*35,fill=(*s,255),width=2)
        d.ellipse((57,56,71,71),fill=(*s,255))
    elif i==2:
        d.ellipse((42,37,86,87),fill=(19,29,36,255),outline=(*s,255),width=3)
        d.polygon([(64,26),(79,59),(64,96),(49,60)],fill=(*c,225));d.line([(64,32),(64,90)],fill=(*s,250),width=2)
    else:
        d.ellipse((37,37,91,91),outline=(*s,255),width=3)
        for j in range(12):
            a=j*math.tau/12;d.line([(64+19*math.cos(a),64+19*math.sin(a)),(64+25*math.cos(a),64+25*math.sin(a))],fill=(*s,255),width=2)
        d.line([(64,45),(64,64),(78,70)],fill=(*s,255),width=4)
    d.line([(29,36),(64,13),(91,35)],fill=(255,255,255,220),width=2)
    path=ROOT/'textures/item'/f'{token}.png';path.parent.mkdir(parents=True,exist_ok=True);im.save(path)
    writej(ROOT/'models/item'/f'{token}.json',{'parent':'minecraft:item/generated','textures':{'layer0':'everterra_next:item/'+token}})
    writej(ROOT/'items'/f'{token}.json',{'model':{'type':'minecraft:model','model':'everterra_next:item/'+token}})
    for lit in (False,True):
        state='lit' if lit else 'cold'
        texture=Image.new('RGB',(128,128))
        px=texture.load()
        for y in range(128):
            for x in range(128):
                edge=min(x,y,127-x,127-y)
                ore=(math.sin(x*.31+y*.13)+math.sin(y*.7-x*.24)+2)/4
                if edge<8 or abs(x-y)<2 or abs(x+y-127)<2:
                    v=mix(c,s,.45 if lit else .13)
                else:
                    v=mix((20,20,30),c,(.58 if lit else .17)*ore)
                px[x,y]=v
        path=ROOT/'textures/block'/f'{block}_{state}.png';path.parent.mkdir(parents=True,exist_ok=True);texture.save(path)
        # one-block tall architectural base, waist and inset socket, inlaid colored corners
        parts=[([1,0,1],[15,2,15],'stone'),([2,2,2],[14,3,14],'gem'),([4,3,4],[12,11,12],'stone'),([2,11,2],[14,13,14],'gem'),([1,13,1],[15,14,15],'stone'),([4,14,4],[12,15,12],'gem')]
        for x in (2,12):
            for z in (2,12):parts.append(([x,4,z],[x+2,11,z+2],'gem'))
        if lit:parts.append(([6,15,6],[10,16,10],'gem'))
        writej(ROOT/'models/block'/f'{block}_{state}.json',{'ambientocclusion':True,'textures':{'particle':'everterra_next:block/'+block+'_'+state,'stone':'minecraft:block/polished_blackstone','gem':'everterra_next:block/'+block+'_'+state},'elements':elements(parts)})
    writej(ROOT/'blockstates'/f'{block}.json',{'variants':{'lit=false':{'model':'everterra_next:block/'+block+'_cold'},'lit=true':{'model':'everterra_next:block/'+block+'_lit'}}})
for god in ('zeus','poseidon','hades'):ls['entity.everterra_next.'+god+'_miniboss']=god.title()
writej(lang,ls)
# Original, non-musical sound effects using the project's existing authored noise/chirp/percussion renderer.
spec=importlib.util.spec_from_file_location('bossaudio',Path('tools/audio/preview92_boss_audio.py'))
mod=importlib.util.module_from_spec(spec);spec.loader.exec_module(mod)
profiles={
'zeus':[('spark','meteor',74,2303),('rift','chainsnap',128,3011),('tension','collision',68,1731),('pressure','supernova',47,2713),('absolute','cataclysm',29,3117)],
'poseidon':[('sea','surge',78,519),('vacuum','vortex',57,889),('ratchet','crumble',41,1171),('pressure','surge',52,697),('sea','cataclysm',31,1073)],
'hades':[('tear','crumble',87,1237),('tension','chainsnap',115,1831),('rift','suckpop',47,957),('vacuum','sea',55,1217),('absolute','collision',27,717)]}
jobs=[]
for god,profs in profiles.items():
    for i,(charge,impact,lo,hi) in enumerate(profs):
        for stage,motif,duration,dist in [('charge',charge,0.78+i*.23,60),('impact',impact,.47+i*.19,72)]:
            jobs.append((f'boss.{god}.{i}.{stage}', (motif,duration,lo,hi,(.08,.31,.55,.82)), 'cast' if stage=='charge' else 'impact',dist))
    for i,stage in enumerate(('awaken','phase','death')):
        motif,_,lo,hi=profs[(i+2)%5]
        jobs.append((f'boss.{god}.{stage}',(motif,1.18+i*.42,lo*.84,hi*1.1,(.04,.24,.54,.79)), 'life',72 if stage=='death' else 60))
for i,god in enumerate(('zeus','poseidon','hades','chronos')):
    jobs.append((f'boss.rite.{god}',(('spark','sea','rift','ratchet')[i],.78,65+i*17,1197+i*317,(.08,.35,.71)),'life',100))
jobs.append(('boss.rite.convergence',('converge',2.6,35,2913,(.1,.36,.62,.87)),'impact',150))
def encode(job):
    event,profile,stage,dist=job;asset='miniboss117/'+event.replace('.','_');out=ROOT/'sounds'/f'{asset}.ogg';out.parent.mkdir(parents=True,exist_ok=True)
    if out.exists() and out.stat().st_size>1000:return event,{'sounds':[{'name':'everterra_next:'+asset,'attenuation_distance':dist}]}
    samples=mod.render(profile,stage,int(hashlib.sha256(event.encode()).hexdigest()[:12],16))
    with tempfile.TemporaryDirectory(prefix='eterra-sfx-') as td:
        wav=Path(td)/'clip.wav'
        with wave.open(str(wav),'wb') as w:
            w.setnchannels(1);w.setsampwidth(2);w.setframerate(mod.SR);w.writeframes(samples.tobytes())
        subprocess.run(['ffmpeg','-hide_banner','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','5',str(out)],check=True)
    assert out.stat().st_size>1000
    return event,{'sounds':[{'name':'everterra_next:'+asset,'attenuation_distance':dist}]}
with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
    new=dict(pool.map(encode,jobs))
sounds=ROOT/'sounds.json';original=json.loads(sounds.read_text(encoding='utf-8'));original.update(new);writej(sounds,original)
assert len(new)==44
print('PASS 44 original SFX, 4 trophy textures, 8 votive states')
