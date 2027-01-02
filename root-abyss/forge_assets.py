"""Build the original cuboid rig, tiled materials, inventory sprites and non-musical foley."""
import random,struct,math,json,sys,zlib,subprocess,os,array
from pathlib import Path
from math import sin,cos,pi
root=Path(sys.argv[1])/'assets/everterra_abyss'
rng=random.Random(90713)
def file(path):
    p=root/path;p.parent.mkdir(parents=True,exist_ok=True);return p
def write(path,data):
    file(path).write_text(json.dumps(data,ensure_ascii=False,separators=(',',':')),encoding='utf8')
def png(path,w,h,pixel):
    def chunk(name,b):
        return struct.pack('>I',len(b))+name+b+struct.pack('>I',zlib.crc32(name+b))
    raw=b''.join(b'\0'+b''.join(bytes(pixel(x,y)) for x in range(w)) for y in range(h))
    file(path).write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,6,0,0,0))+
                           chunk(b'IDAT',zlib.compress(raw))+chunk(b'IEND',b''))
colors=['24202c','413745','5e5866','796046','cdba96','281e22','872d40','f64944',
        'ffdb86','68254f','9d60bc','345049','7dbb9d','aaecf9','11101b','a08361']
def shade(i,v,alpha=255):
    return tuple(max(0,min(255,int(c*v))) for c in bytes.fromhex(colors[i]))+(alpha,)
def pixel(x,y):
    k=x//16+4*(y//16);x%=16;y%=16
    v=1+rng.uniform(-.12,.12)+.082*sin(x*.86+y*.31)
    if x==0 or y==0:v+=.25
    if x==15 or y==15:v-=.28
    if k in (1,2,3,4,5,15) and ((x+y//3+k)%9==0 and y<8 or (x-y//4)%9==1 and y>7):v-=.19
    return shade(k,v)
png('textures/entity/nidhogg.png',64,64,pixel)
bones={}
def bone(name,parent='root',offset=(0,0,0)):
    b={'name':name,'pivot':[round(x*16,3) for x in offset],'cubes':[]}
    if parent:b['parent']=parent
    bones[name]=b
def box(name,k,x,y,z,w,h,d,rx=0,ry=0,rz=0):
    b=bones[name];sz=[round(n*16,3) for n in (w,h,d)]
    p=[round(u+v*16,3) for u,v in zip(b['pivot'],(x,y,z))]
    cube={'origin':[round(i-j/2,4) for i,j in zip(p,sz)],'size':sz,'pivot':p,'rotation':[rx,ry,rz],
          'uv':{f:{'uv':[16*(k%4),16*(k//4)],'uv_size':[16,16]} for f in ('north','east','south','west','up','down')}}
    b['cubes'].append(cube)
bone('root',None)
bone('skull','root',(0,4,0))
for sub in ['jaw','tongue','throat','pupils','rage']:
    bone(sub,'skull',(0,4,0))
box('skull',1,0,.22,0,3.82,2.55,3.48)
box('skull',0,0,.24,2.17,2.68,1.4,3.05,-5)
box('skull',2,0,.98,2.0,1.65,.39,3.04,-7)
box('skull',1,0,.15,3.55,2.43,.96,1.22,-9)
box('skull',3,0,.86,3.29,.63,.38,1.45,14)
box('skull',2,0,1.27,2.98,.31,.36,.99,38)
box('skull',1,0,-.08,4.15,1.1,.79,.48)
box('skull',5,0,-.32,2.39,2.36,.23,2.95)
box('throat',6,0,-.58,1.72,2.07,1.28,.45)
box('throat',7,0,-.61,1.98,1.06,1.06,.27,0,0,28)
box('throat',10,0,-.61,2.15,.67,.67,.16,0,0,-20)
box('jaw',1,0,-1.17,1.87,2.28,.62,4.05)
box('jaw',6,0,-.84,2.1,1.62,.09,3.3)
box('jaw',3,0,-1.52,2.7,1.34,.32,1.95)
for side in (-1,1):
    s=side
    box('skull',14,1.12*s,.36,3.84,.35,.19,.67,0,20*s,21*s)
    box('skull',3,1.16*s,.51,3.51,.34,.22,1.1,0,15*s,21*s)
    box('skull',4,1.08*s,-.46,3.87,.3,1.48,.37,-9,0,-8*s)
    box('skull',0,1.65*s,.59,1.32,.84,.94,1.36,0,22*s)
    box('skull',14,1.64*s,.55,1.94,.91,.58,.2,0,27*s)
    box('pupils',7,1.77*s,.52,2.16,.84,.43,.17,0,24*s,17*s)
    box('pupils',8,1.72*s,.525,2.29,.169,.51,.11,0,24*s)
    box('rage',10,2.1*s,.48,1.92,.19,.53,.23,0,21*s)
    box('skull',3,1.72*s,1.05,1.92,1.4,.21,.46,0,23*s,22*s)
    box('skull',2,1.63*s,1.16,1.38,1.07,.6,1.9,7,15*s,27*s)
    for j in range(3):
        box('skull',1+j%2,(1.86+.18*j)*s,.14-j*.33,.54-j*.72,.68,1.24,1.95,22,-21*s,-21*s)
        box('skull',15,2.15*s,.25-j*.33,.62-j*.72,.13,.13,1.75,22,-21*s,-21*s)
        box('skull',3,(2.16+.3*j)*s,-.87-j*.44,-.75-j*.52,.26,.26,1.89,-16,-29*s,0)
        box('skull',0,(2.16+.27*j)*s,-1.48-j*.26,-.2-j*.65,.24,1.45,.21,-15,-17*s,14*s)
        box('skull',11,(2.29+.27*j)*s,-2.33-j*.26,-.05-j*.65,.14,.49,.11,-23,0,-9*s)
    for j in range(5 if s<0 else 4):
        box('skull',[3,1,2,3,4][j],(1.28+.35*j)*s,1.82+j*.65,.13-j*.99,1.18-.21*j,1.10-.18*j,1.66,42-6*j,-21*s,-12*s)
    for j in range(7):
        h=.43+rng.random()*.44+(.58 if j==5 else 0)
        box('skull',4 if j%3 else 15,(1.13 if j<6 else .81)*s,-.36-h*.43,1.42+j*.416,.22,h,.25,14,-4*s,-6*s)
        box('jaw',15,.93*s,-.76,1.6+j*.34,.16,.41+rng.random()*.24,.15,-9)
    box('tongue',6,.27*s,-.79,4.16,.204,.16,1.75,8,13*s)
for j in range(4):box('skull',3,0,1.42+j*.34,.44-j*.68,.55,.47,1.08,26)
for i in range(1,16):
    b='spine_'+str(i)
    bone(b,'root',(0,2.25,-i*2.62))
    r=(1.47+.66*math.exp(-((i-3)/2.5)**2)) if i<8 else 1.49-.144*(i-8)
    box(b,0,0,0,0,r*1.82,r*1.67,3.62)
    box(b,5,0,-r*.68,0,r*1.23,r*.55,3.36)
    box(b,1,0,r*.81,.13,r*1.45,r*.49,3.47,-8)
    box(b,2,0,r*1.02,.39,r*.84,.22,2.73,-9)
    box(b,3 if i%3 else 4,0,r*1.27,-.41,.53,r*(1.14 if i%2 else .64),.76,-34)
    if i%2:box(b,1,0,r*1.77,-.94,.27,r*.72,.37,-47)
    for s in (-1,1):
        for j in range(2):
            box(b,1+(i+j)%2,s*r*.88,.37*r-.27*j,.92-j*1.55,.25*r,.97*r,1.82,-12,-8*s,-19*s)
        box(b,9 if i%2 else 6,s*r*.96,-.22*r,.4,.11,.2,2.67,8,0,-18*s)
        for j in range(2):
            box(b,2 if j==1 else 1,s*r*.58,r*.9-j*.23,-.18-j*.81,.48*r,.22,1.97,-21,-22*s,-28*s)
        if i<=5:
            for j in range(2):
                box(b,15 if i%2 else 4,s*r*.92,-.36*r,.6-1.1*j,.27,r*.98,.31,-23,0,18*s)
        if i>8:box(b,15,s*r,0,-.41,.25,.5,1.85,0,-24*s)
        if i<=8 and i%2==1:box(b,3,s*r*.81,.73*r,-1.1,.23,.24,2.6,32,-19*s)
box('spine_15',2,0,.12,-2.14,.66,.93,3.25,15)
box('spine_15',4,0,.27,-3.47,.39,.55,2.16,-11)
bone('rootheart','spine_3',(0,2.25,-7.86))
box('rootheart',7,0,-1.51,0,1.74,1.64,1.63,23,17,36)
for s in (-1,1):
    box('rootheart',6,2.08*s,0,0,.6,1.23,1.26,45,0,0)
    box('rootheart',7,2.39*s,0,0,.18,.73,.7,45)
    for i in (3,7):
        b='leg_'+str(i)+'_'+('left' if s<0 else 'right')
        bone(b,'spine_'+str(i),(0,2.25,-i*2.62))
        k=1 if i==3 else .77
        box(b,1,s*2.05*k,-.31,0,1.26*k,2.25*k,1.33,28,0,s*28)
        box(b,2,s*2.54*k,-1.44,-.11,.91*k,1.67*k,1.12,-29,0,s*13)
        box(b,0,s*2.79*k,-2.03,.47,1.42*k,.64,1.65)
        for j in range(3):box(b,15 if j!=1 else 4,s*(2.25+.5*j)*k,-2.23,1.52,.24,.29,1.32,16,s*(j-1)*13)
    b='wing_'+('left' if s<0 else 'right')
    bone(b,'spine_3',(0,2.25,-7.86))
    box(b,2,s*4,2.65,-.66,5.6,1.12,1.14,0,11*s,31*s)
    box(b,15,s*8.7,5.64,-1.1,7.25,.87,1.02,0,0,29*s)
    box(b,3,s*13.64,6.56,-1.72,5.84,.66,.72,0,14*s,-13*s)
    box(b,4,s*16.97,5.64,-2.68,3.42,.36,.51,0,20*s,-13*s)
    for j in range(11):
        x=5.5+j
        y=min(6.55,3.33+j*.52)-max(0,j-7)*.23
        dz=8.8-j*.46+rng.uniform(-1.85,.68)
        box(b,14,s*x,y-dz*.33,-1.42-dz*.36,1.09,.19,dz,-39,0,0)
        if j%2==0:
            box(b,4 if j%4 else 15,s*x,y-dz*.30,-1.5-dz*.37,.24,.36,dz+1.65,-39)
            box(b,3,s*x,y-dz*.65,-1.8-dz*.76,.41,.25,1.72,-53)
            box(b,4,s*(x+.3),y-dz*.56,-1.95-dz*.73,.19,.25,2.25,-52,-18*s)
        else:box(b,9,s*x,y-dz*.29,-1.7-dz*.39,.13,.24,dz*.86,-39)
    for j in range(3):
        x=s*(7.3+j*3);y=3.35+.45*j;z=-4.06
        box(b,11,x,y,z,.49,.55,.48)
        box(b,11,x,y-.75,z-.49,.62,1.21,.37,39)
        for h in (-1,1):box(b,11,x+h*.38,y-1.33,z-1.06,.2,1.75,.18,43,0,h*14)
geo={'description':dict(identifier='geometry.everterra_abyss.nidhogg',texture_width=64,texture_height=64,
        visible_bounds_width=68,visible_bounds_height=35,visible_bounds_offset=[0,10,0]),'bones':list(bones.values())}
write('geckolib/models/nidhogg.geo.json',{'format_version':'1.12.0','minecraft:geometry':[geo]})
print('Rig',len(bones),'bones',sum(len(b['cubes']) for b in bones.values()),'cuboids')
# Author interchangeable animation tracks in seconds. The native path also solves the curved spine.
names='spawn idle_breathe idle_watch idle_gnaw idle_coil walk crawl turn_left turn_right bite claw_slam tail_sweep burrow emerge wing_unfold wing_flap fly dive roar stagger phase_transition death rootbreaker_bite gravewind_breath hvergelmir_flood corpse_wing_spiral nidafjoll_emergence ratatoskr_malice root_collapse blood_of_the_dead worldroot_coil ragnarok_descent the_last_root roar_low'.split()
lengths=[10,4.5,4,3,6,2,2.5,1.5,1.5,3.1,2.8,2.95,1.9,1.65,3,1.3,2.7,2.6,3,3.9,3.5,7,3.6,4.1,6.6,6.5,3.7,4.2,6.8,5.9,7,6.2,10.6,2.9]
animations={}
for name,l in zip(names,lengths):
    tracks={}
    def keys(b,op,*values):
        tracks.setdefault(b,{})[op]={str(round(l*i/(len(values)-1),3)):n for i,n in enumerate(values)}
    zero=[0,0,0]
    loop=name.startswith('idle') or name in ['walk','crawl','fly','wing_flap']
    if 'turn' in name or 'watch' in name or 'malice' in name:
        angle=-43 if 'left' in name else 36
        keys('skull','rotation',zero,[4,angle*.36,0],[0,angle,9],zero)
        keys('tongue','position',zero,[0,0,13],zero)
    elif name in ('bite','rootbreaker_bite','idle_gnaw','roar','roar_low','gravewind_breath','the_last_root'):
        keys('jaw','rotation',zero,[31 if 'bite' in name else 44,0,0],[28,0,0],zero)
        keys('skull','rotation',zero,[-19,0,0],[12,0,0],zero)
        keys('throat','rotation',zero,[0,0,3.2],[0,0,-2.2],zero)
    elif name in ('stagger','death','burrow','emerge','nidafjoll_emergence','spawn','dive','ragnarok_descent'):
        low=[0,-104,0]
        seq={'spawn':[low,low,zero,[0,27,0],zero],'death':[zero,[0,-10,0],low],
             'burrow':[zero,low],'emerge':[low,zero],'stagger':[zero,[0,-24,0],zero]}
        keys('root','position',*seq.get(name,[zero,[0,195 if 'd' in name else -98,0],zero]))
    if name in ('wing_unfold','wing_flap','fly','corpse_wing_spiral','phase_transition','the_last_root','ragnarok_descent'):
        for s,label in [(-1,'left'),(1,'right')]:
            keys('wing_'+label,'rotation',zero,[0,0,s*23],[0,0,-s*22],zero)
    if name in ('claw_slam','root_collapse','walk','crawl'):
        for i in [3,7]:
            for label,s in [('left',1),('right',-1)]:
                keys('leg_'+str(i)+'_'+label,'rotation',zero,[s*37,0,0],[-s*17,0,0],zero)
    if name in ('idle_breathe','blood_of_the_dead','hvergelmir_flood','the_last_root'):
        keys('rootheart','scale',[1,1,1],[1.4,1.4,1.4],[.95,.95,.95],[1,1,1])
    for i in range(1,16):
        amplitude=23 if name=='tail_sweep' else 14 if 'coil' in name else 2.8
        keys('spine_'+str(i),'rotation',*[[0,round(amplitude*sin(j*pi/2-i*.52),2),0] for j in range(5)])
    animations['animation.nidhogg_'+name]=dict(loop=loop,animation_length=l,bones=tracks)
write('geckolib/animations/nidhogg.animation.json',{'format_version':'1.8.0','animations':animations})
lang={'entity.everterra_abyss.nidhogg':'Níðhöggr, The Root-Devouring Dragon',
      'entity.everterra_abyss.nidhogg_plate':'Níðhöggr • Scale','entity.everterra_abyss.nidhogg_joint':'Níðhöggr • Joint'}
for name,k,edge in [('root_crust',1,3),('root_anchor',5,7),('scarred_root',3,12),('corrupt_sap',14,11),('root_vein',5,10)]:
    tex='everterra_abyss:block/'+name
    write('blockstates/'+name+'.json',{'variants':{'':{'model':tex}}})
    write('models/block/'+name+'.json',{'parent':'minecraft:block/cube_all','textures':{'all':tex}})
    png('textures/block/'+name+'.png',16,16,lambda x,y:shade(edge if (x+int(1.7*sin(y*.57))+y//4)%9==0 else k,rng.uniform(.71,1.33)))
    lang['block.everterra_abyss.'+name]=name.replace('_',' ').title()
for i,name in enumerate('nidhogg_fang rootheart_shard corpse_wing_fragment nidhogg_scale root_devourer_core'.split()):
    tex='everterra_abyss:item/'+name
    write('items/'+name+'.json',{'model':{'type':'minecraft:model','model':tex}})
    write('models/item/'+name+'.json',{'parent':'minecraft:item/generated','textures':{'layer0':tex}})
    def icon(x,y):
        u=x-8;v=y-8
        inside=[abs(u+v*.55-1+.037*v*v)<(8-v)*.28,abs(u-.3*v)+abs(v)*.52<4.1,
                abs(u-.38*v)<3.3 and (u<.38*v or y%3!=1),abs(u)+abs(v*.52)<6 and v<5,
                u*u+v*v<36][i]
        if not inside or y<1 or y>14:return (0,0,0,0)
        return shade([4,7,10,2,6][i] if abs(u+v*.43)>1 else [15,8,4,3,10][i],1-.043*u-.033*v)
    png('textures/item/'+name+'.png',16,16,icon)
    lang['item.everterra_abyss.'+name]=name.replace('_',' ').title()
events={}
# Original aperiodic foley. Filtered brown noise, impact transients, descending resonances.
for i,name in enumerate('ambient heartbeat roar bite root_break wing_flap burrow emerge gravewind hvergelmir ragnarok stagger death'.split()):
    seconds=[3.7,1.05,3.3,.77,1.53,1.33,1.88,1.45,2.4,2.1,3.4,1.42,4][i]
    buf=array.array('h');rate=24000;lp=mid=phase=0.
    for k in range(int(seconds*rate)):
        t=k/rate;q=t/seconds;white=rng.uniform(-1,1)
        lp=.984*lp+.016*white;mid=.835*mid+.165*white
        phase+=2*pi*(46+2*i+52*(1-q)**3+7*sin(t*15)+lp*88)/rate
        env=min(1,t*19)*(1-q)**.94
        if i==1:env=sum(math.exp(-((t-a)/.069)**2) for a in (.16,.41))
        if i in (3,4,7,11):env*=.3+.7*abs(cos(39*t+i*sin(9*t)))**7
        if i in (2,10,12):env*=min(1,t*2)*(.79+.21*sin(18*t))
        grit=sin(phase+.58*sin(phase*2.14)+mid*.61)
        sample=(.23*grit+.13*sin(phase*.51)+lp*2.1+mid*(.96 if i in (3,4,8) else .5))
        if i in (5,8,9,0):sample=(mid*.8+lp*2.5)*(.6+.4*sin(q*pi))
        buf.append(int(math.tanh(sample*env*1.65)*26100))
    key='nidhogg_'+name
    subprocess.run(['ffmpeg','-loglevel','error','-f','s16le','-ar',str(rate),'-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','4',str(file('sounds/'+key+'.ogg'))],input=buf.tobytes(),check=True)
    events[key]={'sounds':['everterra_abyss:'+key],'subtitle':'subtitles.everterra_abyss.'+key}
    lang['subtitles.everterra_abyss.'+key]='Níðhöggr • '+name.replace('_',' ')
write('sounds.json',events)
write('lang/en_us.json',lang)

# Dedicated VFX palette: brighter corrupted sap, bone, corpse-light and root embers.
fx_colors=['21162d','4b315f','824db1','bd91e4','e8d6ff','17392f','246a60','63d9be','baffdf','858478','62303a','b84a48','f98b52','ffdf9b','e9f6ed','0f1724']
fx_rng=random.Random(384631)
def fx_pixel(x,y):
    k=x//32+4*(y//32);u=x%32;v=y%32
    color=bytes.fromhex(fx_colors[k]);noise=fx_rng.uniform(-.065,.065)
    gain=.84+.16*math.sin((u+v*.25)*math.pi/32)+noise
    if (u+v*2)%17==0:gain+=.1
    return tuple(max(0,min(255,int(c*gain))) for c in color)+(255,)
png('textures/effect/abyss_vfx.png',128,128,fx_pixel)

# Niflheim-specific foley: low root crack/stone stresses, wet corrosive pressure,
# airy corpse winds, and layered Ragnarök impacts. No melodic material.
fx_sfx=[
    ('tail_rend',1.12,62,0),('root_slam',1.54,36,1),('malice_whisper',2.18,96,2),
    ('root_collapse',1.82,42,3),('blood_siphon',3.20,74,4),('coil_grind',2.55,48,5),
    ('descent_dive',2.40,54,6),('lastroot_charge',5.30,29,7),('lastroot_impact',3.16,25,8),
    ('flood_impact',1.95,51,9),('breath_release',2.74,67,10),('spiral_gust',2.05,80,11)]
sr=24000
for name,seconds,hz,mode in fx_sfx:
    rr=random.Random(83017+mode*919);buf=array.array('h');low=middle=0.;ph=0.
    for k in range(int(seconds*sr)):
        t=k/sr;q=t/seconds
        white=rr.uniform(-1,1);low=.982*low+.018*white;middle=.82*middle+.18*white
        high=white-middle
        rise=mode in (2,4,6,7)
        freq=hz*(.65+1.4*q if rise else .57+1.3*(1-q)**3)+7*sin(11*t+mode)
        ph+=2*pi*max(12,freq)/sr
        hit=sum(math.exp(-((t-v)/(.035+.025*i))**2)*(.8**i) for i,v in enumerate((.04,.23,.49,.78)))
        rumble=sin(ph)*.17+sin(ph*.46+low*3)*.13+low*1.8
        crack=middle*1.4+high*.20
        air=middle*.93+low*1.4
        env=min(1,t*28)*(1-q)**1.3
        if mode in (1,3,8):sample=(rumble*1.6+crack*hit)*env+hit*middle*.32
        elif mode in (0,6,11):sample=(air*(.35+.65*sin(pi*q)**2)+.10*sin(ph+.4*sin(ph*2.7)))*env
        elif mode==2:sample=(air*.75+.13*sin(ph*2.36)*sin(t*21)**2)*sin(pi*q)**1.6
        elif mode==4:sample=(rumble+.13*sin(ph*1.51)+middle*.53)*sin(pi*q)**1.6*(.65+.35*sin(t*14)**4)
        elif mode==5:sample=(rumble+crack*(.22+.66*abs(sin(t*31+.45*sin(t*3)))**8))*env
        elif mode==7:sample=(rumble*1.5+.08*sin(ph*3.23)+air*.6)*sin(pi*q*.85)**2*(.55+.45*sin(t*11)**2)
        elif mode==9:sample=(low*2+middle*.73+high*.05)*(env*.8+.15*sin(t*23)**2*(1-q))*sin(pi*q)**.4
        else:sample=(air*1.6+sin(ph)*.08)*(sin(pi*q)**.65)*(.78+.22*sin(t*19))
        if mode==7:sample*=min(1,(1-q)*16)
        buf.append(int(math.tanh(sample*1.45)*22400))
    key='nidhogg_'+name
    subprocess.run(['ffmpeg','-loglevel','error','-f','s16le','-ar',str(sr),'-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','4',str(file('sounds/'+key+'.ogg'))],input=buf.tobytes(),check=True)
    events[key]={'sounds':['everterra_abyss:'+key],'subtitle':'subtitles.everterra_abyss.'+key}
    lang['subtitles.everterra_abyss.'+key]='Nidhogg: '+name.replace('_',' ')
write('sounds.json',events)
write('lang/en_us.json',lang)
