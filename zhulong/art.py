from pathlib import Path
from math import *
import struct,random,sys,json,re,subprocess,array,zlib,concurrent.futures
here=Path(__file__).parent
assets=Path(sys.argv[1])/'assets/zhulong'
def path(k):
    f=assets/k; f.parent.mkdir(exist_ok=True,parents=True);return f
def save(k,o):path(k).write_text(json.dumps(o,ensure_ascii=False,separators=(',',':')),encoding='utf8')
def png(k,n,fn):
    def chunk(name,b):return struct.pack('>I',len(b))+name+b+struct.pack('>I',zlib.crc32(name+b))
    raw=b''.join(b'\0'+b''.join(bytes(fn(x,y)) for x in range(n)) for y in range(n))
    path(k).write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',n,n,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw))+chunk(b'IEND',b''))
colors=['181226','40162f','852640','aa3652','cf5770','4b304b','b18b58','f0cf84','fff3bb','e6b66b','d64c83','fff7e8','1d1535','b379df','b5e7ff','c6a673']
rng=random.Random(1931)
def color(k,shade):return [max(0,min(255,int(c+shade))) for c in bytes.fromhex(colors[k])]+[255]
def tex(x,y):
    k=x//128+4*(y//128);u=x%128//5;v=y%128//5
    noise=((u*11+v*23+u*v*7)%13)-6+rng.randrange(-3,4)
    tone=12-v+noise
    if k in [1,2,3,4]:
        edge=v-abs(u-12)*.55
        if edge>17 or u in (0,25):return color(5 if k<4 else 6,noise)
        if 14<edge<=16:tone+=24
        if abs(edge-4)<1:tone-=13
    if k in (5,6,15):
        tone+=6*sin(.6*v)
        if min(u,v,25-u,25-v)<1:tone-=22
    return color(k,tone)
png('textures/entity/zhulong.png',512,tex)
bones={}
def vec(x):return [round(a*16,2) for a in x]
def bone(n,p=(0,0,0),parent='skull'):
    b=dict(name=n,pivot=vec(p),cubes=[])
    if parent:b['parent']=parent
    bones[n]=b
def box(n,c,size,k,rot=(0,0,0)):
    origin=vec([o-s/2 for o,s in zip(c,size)])
    uv=[k%4*128+1,k//4*128+1]
    bones[n]['cubes'].append(dict(origin=origin,size=vec(size),pivot=vec(c),rotation=rot,uv={s:dict(uv=uv,uv_size=[126,126]) for s in 'north south east west up down'.split()}))
# Eastern long. +Z is towards the muzzle. The jaw rotates around the
# condyle below the temple, the antlers and eye sockets ride the cranium.
bone('skull',parent=None)
box('skull',(0,.15,-.55),(4.38,3.92,4.44),1)
box('skull',(0,.72,-.70),(3.94,3.47,4.37),2,(-4,0,0))
box('skull',(0,.65,.27),(4.19,3.75,4.81),2)
box('skull',(0,.38,1.61),(3.44,2.57,3.58),3)
# Long arched bridge, upper lip, black gum line and broad upturned nose.
# A tapering bridge instead of a single rectangular snout.
for z,y,w,h,l,k,tilt in [(2.75,.12,2.70,1.94,2.25,3,-10),(4.12,-.03,2.28,1.53,1.99,3,-5),(5.35,.01,2.09,1.36,1.67,2,8)]:
    box('skull',(0,y,z),(w,h,l),k,(tilt,0,0))
for sgn in (-1,1):
    box('skull',(sgn*1.04,-.20,4.2),(.63,.86,2.78),2,(0,sgn*8,sgn*-14))
    box('skull',(sgn*.87,.44,3.91),(.73,.49,2.45),4,(-9,sgn*8,sgn*17))

box('skull',(0,-.51,4.19),(2.66,.75,4.68),2)
box('skull',(0,-.85,4.17),(2.76,.17,4.82),5)
box('skull',(0,-1.04,4.17),(2.87,.22,4.82),0)
box('skull',(0,.15,6.05),(2.71,1.37,1.65),1)
for sgn in (-1,1):
    box('skull',(sgn*1.14,.18,6.36),(.89,1.16,1.13),1,(0,sgn*16,sgn*-13))
    box('skull',(sgn*.98,.62,6.09),(.77,.48,1.10),3,(-12,sgn*10,sgn*16))

box('skull',(0,-.42,6.62),(2.88,.41,.84),2)
box('skull',(0,-.68,6.59),(2.86,.15,.79),6)
box('skull',(0,.42,6.87),(.43,.91,.52),6)
for j in range(6):
    box('skull',(0,1.91-j*.205,1.69+j*.66),(1.41-.12*j,.58,.93),6 if j%2==0 else 4,(-18,0,0))
bone('jaw',(0,-1.29,1.02))
box('jaw',(0,-1.68,2.75),(2.54,.78,4.12),1)
box('jaw',(0,-1.68,5.18),(2.15,.62,2.08),2,(-4,0,0))
box('jaw',(0,-1.42,3.99),(2.46,.24,4.87),0)
box('jaw',(0,-1.32,4.27),(1.53,.22,3.94),3)
box('jaw',(0,-2.06,3.77),(2.17,.23,4.72),5)
box('jaw',(0,-1.74,6.27),(2.65,.65,.6),3)
for j in range(7):
    box('jaw',(0,-2.5-.36*j,5.81-.17*j),(1.16-.136*j,.77,1.26-.13*j),6 if j<3 else 3,(18,0,0))
def tine(b,points,base,tip,k):
    # Tapered overlapping cross sections along a swept antler.
    for j,(a,z) in enumerate(zip(points,points[1:])):
        count=ceil(dist(a,z)/.34)
        for i in range(count):
            u=i/count;t=(j+u)/(len(points)-1);w=base+(tip-base)*t
            box(b,tuple(p+(q-p)*u for p,q in zip(a,z)),(w,w+.18,w+.24),k if t<.77 else 8)
for s in (-1,1):
    eye='left' if s<0 else 'right'
    # Carved nostrils and whisker collars.
    box('skull',(s*.84,.58,6.79),(.91,.77,.61),5,(0,s*10,s*18))
    box('skull',(s*.86,.59,7.03),(.51,.46,.30),0,(0,s*9,s*18))
    box('skull',(s*1.61,-.11,5.48),(.66,.66,.76),7,(0,0,45))
    for j in range(5):
        z=6.14-j*.77
        box('skull',(s*1.31,-1.23,z),(.34,.57,.4),8)
        if j in (0,4):
            box('skull',(s*1.38,-1.56,z-.06),(.3,1.17,.39),11,(12,0,0))
            box('skull',(s*1.38,-2.09,z-.21),(.19,.49,.25),8,(18,0,0))
        else:box('jaw',(s*1.1,-1.26,z-.3),(.23,.51,.28),8)
    # Narrow burning eyes face both forward and outward beneath swept brows.
    box('skull',(s*1.99,.91,2.47),(1.82,1.23,.88),0,(0,s*7,-s*17))
    bone(eye,(s*2.04,.91,2.85))
    box(eye,(s*2.07,.91,2.94),(1.67,.78,.34),9,(0,s*7,-s*17))
    box(eye,(s*2.07,.91,3.12),(1.39,.59,.26),8,(0,s*7,-s*17))
    box(eye,(s*2.02,.92,3.28),(.15,.60,.09),0,(0,s*7,-s*5))
    box(eye,(s*2.20,1.06,3.25),(.21,.16,.13),11,(0,s*7,-s*17))
    box('skull',(s*2.02,1.63,2.42),(2.47,.64,1.51),2,(0,0,-s*21))
    box('skull',(s*2.18,1.57,3.06),(2.20,.19,.30),6,(0,0,-s*21))
    box('skull',(s*2.01,.15,2.17),(1.59,.41,1.54),6,(0,0,-s*21))
    for j in range(3):
        box('skull',(s*(2.63+.48*j),2.02+.37*j,1.76-.54*j),(1.37-.19*j,.65-.11*j,1.67),[3,4,7][j],(7,22*s,-s*22))
        box('skull',(s*(2.24+.14*j),.24-.75*j,.49),(.92,1.15,3.11),[3,2,1][j],(-18,19*s,7*s))
        box('skull',(s*(2.43+.14*j),-.3-.67*j,1.01),(.79,.22,2.67),6,(-17,19*s,11*s))
    # Layered swept cheek fins and hanging chin ruff.
    for j in range(6):
        box('skull',(s*(2.27+j*.33),.22+j*.31,-.32-j*.68),(1.54-.21*j,1.35-.17*j,1.73-.12*j),[1,2,3,3,4,7][j],(21,23*s,0))
        box('skull',(s*(2.13+j*.19),-1.13-j*.33,.44-j*.43),(1.17-.15*j,1.19-.13*j,1.63-.16*j),[1,2,3,3,4,7][j],(-32,13*s,0))
        box('jaw',(s*(.7+j*.09),-2.31-j*.29,5.48-j*.34),(.67-j*.09,.67,1.13-.11*j),6 if j<2 else 3,(-37,0,0))
    antler='horn'+eye
    bone(antler,(s*1.58,1.94,-.72))
    box(antler,(s*1.58,2.03,-.53),(1.46,.77,1.62),6)
    tine(antler,[(s*1.54,2.16,-.48),(s*2.27,3.42,-1.52),(s*3.03,3.75,-3.29),(s*3.83,4.64,-5.21),(s*4.21,5.96,-6.34)],1.02,.12,15)
    tine(antler,[(s*2.36,3.4,-1.64),(s*2.24,4.47,-1.9),(s*2.58,5.9,-2.6)],.72,.12,15)
    tine(antler,[(s*3.09,3.81,-3.43),(s*4.67,4.12,-3.29),(s*5.83,5.2,-3.91)],.66,.11,6)
    tine(antler,[(s*3.76,4.57,-5.16),(s*3.36,5.43,-5.29),(s*3.36,6.64,-5.48)],.51,.14,15)
for j in range(5):
    box('skull',(0,2.12+.43*j,.54-.9*j),(1.32-.22*j,1.14-.12*j,1.84),[1,2,3,4,7][j],(22,0,0))
box('skull',(0,2.42,2.11),(1.26,1.26,1.16),6,(0,0,45))
box('skull',(0,2.42,2.54),(.85,.85,.55),10,(0,0,45))
save('geckolib/models/zhulong.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':dict(identifier='geometry.zhulong',texture_width=512,texture_height=512,visible_bounds_width=180,visible_bounds_height=120,visible_bounds_offset=[0,0,0]),'bones':list(bones.values())}]})
names='idle_coiled idle_hovering idle_sleeping_with_closed_eyes wake_up_from_mount_zhong head_rise head_turn slow_serpentine_swim coil_around_arena body_sweep tail_sweep vertical_ascension descend_from_sky eye_open_day eye_close_night eclipse_transition summon_wind summon_rain winter_breath summer_breath solar_roar darkness_roar daylight_judgment seasonal_cataclysm torch_of_nine_darkness primordial_sky_change phase_transition stagger enraged death_collapse eclipse_judgment torch_nine_darknesses'.split()
skills=[(re.sub('([a-z])([A-Z])',r'\1_\2',name).lower(),int(h),int(e)) for name,h,e in re.findall(r'([A-Z][a-zA-Z]+)\(\d+,(\d+),(\d+),\d+,\d+\)',(here/'java/Art.java').read_text())]
assert len(skills)==15
clips={}
for k,h,end in skills+[(n,30,75) for n in names]:
    if k in clips:continue
    # Unique, restrained head/jaw articulation. The rigid neck remains
    # anchored to the procedural serpent; no looping generic roar clip.
    poses={
      'daybreak_gaze':(-7,0,2,5, 6,0,0,7),
      'nightfall_nine_darknesses':(6,0,-2,3, -4,0,0,1),
      'scarlet_serpent_sweep':(-5,-8,4,8, 3,7,-4,20),
      'torch_breath':(-6,0,0,16, 5,0,0,32),
      'winter_breath':(-5,-3,-1,10, 4,3,0,25),
      'summer_breath':(-7,3,1,12, 7,-3,0,31),
      'heaven_splitting_wind':(-4,-7,3,10, 6,8,-4,29),
      'red_rain_northern_wilderness':(-8,0,3,4, -3,0,-1,15),
      'eclipse_judgment':(-4,-3,5,6, 4,3,-5,16),
      'torch_of_nine_darknesses':(-5,6,-4,6, 5,-6,2,20),
      'primordial_daybreak':(-8,0,0,8, 7,0,0,31),
      'eternal_night_collapse':(6,0,0,2, -5,0,0,32),
      'phase_transition':(-8,4,4,12, 7,-4,-4,29),
      'death_collapse':(-5,0,3,10, 9,0,-7,15)
    }
    x,y,z,j,xx,yy,zz,jj=poses.get(k,(-2,0,1,3,2,0,-1,6))
    def keys(m):
        return {str(round(t/20,3)):dict(vector=v,easing='easeInOutSine') for t,v in m}
    peak=min(end-8,h+max(8,(end-h)*.22))
    clips[k]=dict(loop=True,animation_length=end/20,bones={
      'skull':dict(rotation=keys([(0,[0,0,0]),(h*.60,[x,y,z]),(h,[xx,yy,zz]),(peak,[xx*.55,yy*.60,zz*.6]),(end,[0,0,0])])) ,
      'jaw':dict(rotation=keys([(0,[0,0,0]),(h*.60,[j,0,0]),(h,[jj,0,0]),(peak,[jj*.75,0,0]),(end,[0,0,0])])) ,
      'hornleft':dict(rotation=keys([(0,[0,0,0]),(h*.70,[1,0,1]),(h,[2,0,2]),(end,[0,0,0])])) ,
      'hornright':dict(rotation=keys([(0,[0,0,0]),(h*.70,[1,0,-1]),(h,[2,0,-2]),(end,[0,0,0])]))})
save('geckolib/animations/zhulong.animation.json',dict(format_version='1.8.0',animations={'animation.zhulong.'+k:v for k,v in clips.items()}))
lang={'entity.zhulong.zhulong_boss':'Zhulong • The Torch Dragon','entity.zhulong.zhulong_scale':'Vermilion Scale'}
effects='solar_mark night_seal deep_winter scorching_season windbound red_rain_brand eclipse_fracture nine_darkness torchburn'.split()
for i,n in enumerate(effects):
    lang['effect.zhulong.'+n]=n.replace('_',' ').title()
    def symbol(x,y):
        a=atan2(y-15,x-15);r=hypot(x-15,y-15)
        if abs(r-12)<1.6 or abs(r-6-3*sin(a*(i+3)))<1.4 or r<2:return color([7,13,14,9,11,10,6,13,8][i],16)
        return color(12,0) if r<12 else (0,0,0,0)
    png('textures/mob_effect/'+n+'.png',32,symbol)
save('lang/en_us.json',lang)
def sound(arg):
    j,n=arg;rate=22050;b=array.array('h');rand=random.Random(427+j)
    duration=2.3+.09*(j%4);strike=j%2;low=0;high=0
    for i in range(int(rate*duration)):
        t=i/rate;u=t/duration
        noise=rand.uniform(-1,1);low=.953*low+.047*noise;high=.68*high+.32*noise
        f=2*pi*(66.5+3.2*(j//2))*t
        bronze=.42*sin(f)+.28*sin(2.73*f)+.19*sin(3.91*f)+.13*sin(6.58*f)
        deep=sin(f*.55-8*u*u)*.41+sin(f*.72+4*sin(11*t))*.23
        gust=low*(1.6+sin(8*t))+.2*high
        a=(deep+bronze*(.84 if j//2 in (0,1,9,11,12) else .35))*exp(-t*(1.44 if strike else .75))
        a+=gust*(1.52 if j//2 in (5,7,8) else .65)*sin(pi*u)
        if strike:a+=exp(-t*7)*(2*low+.68*high+sin(285*t-49*t*t))
        b.append(int(27000*tanh(a)*min(1,120*t if strike else 2*t)*min(1,4*(1-u))))
    subprocess.run(['ffmpeg','-loglevel','error','-f','s16le','-ar',str(rate),'-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','4',str(path('sounds/'+n+'.ogg'))],input=b.tobytes(),check=True)
cues=[n+s for n,_,_ in skills for s in ('','_strike')]
old_sounds=here/'build'/'alpha2'/'resources'/'assets'/'zhulong'/'sounds'
if all((old_sounds/(n+'.ogg')).exists() for n in cues):
    import shutil
    for n in cues:shutil.copyfile(old_sounds/(n+'.ogg'),path('sounds/'+n+'.ogg'))
else:
    with concurrent.futures.ThreadPoolExecutor(3) as pool:list(pool.map(sound,enumerate(cues)))

save('sounds.json',{n:{'sounds':[{'name':'zhulong:'+n,'attenuation_distance':110}]} for n in cues})
print('ZHU',len(clips),'clips',len(cues),'sounds',len(bones),'head bones')
