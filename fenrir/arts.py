"""Editable Fenrir mesh, Blockbench skeleton, texture atlas, item icons and synthesized Foley."""
import random,struct,math,json,sys,zlib,subprocess,array,re,base64,uuid,concurrent.futures
from pathlib import Path
from math import sin,cos,pi
here=Path(__file__).parent
root=Path(sys.argv[1])
assets=root/'assets/fenrir'
edit=root.parent/'editable'
edit.mkdir(exist_ok=True,parents=True)
def file(path):
    p=assets/path;p.parent.mkdir(parents=True,exist_ok=True);return p
def write(path,d):file(path).write_text(json.dumps(d,ensure_ascii=False,separators=(',',':')),encoding='utf8')
def png(path,w,h,pixel):
    def chunk(name,b):
        return struct.pack('>I',len(b))+name+b+struct.pack('>I',zlib.crc32(name+b))
    raw=b''.join(b'\0'+b''.join(bytes(pixel(x,y)) for x in range(w)) for y in range(h))
    file(path).write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw))+chunk(b'IEND',b''))
rng=random.Random(243)
colors=['1e1e25','30323a','4b4e55','74777f','b1b6b6','11111a','fff2cb','ffb41e','993426','da3820','654f39','a18359','ffea98','ccccff','ff6331','98ddff']
def tint(i,v,a=255):
    return tuple(max(0,min(255,k+int(v))) for k in bytes.fromhex(colors[i]))+(a,)
def tex(x,y):
    i=x//128+y//128*4;u=x%128;v=y%128
    if i<5:
        # Stepped tufts in two sizes, with a dark edge and pale guard hairs.
        # Pixel-painted looking directional fur clusters instead of uniform noise/vertical bands.
        yy=v//6; xx=(u+((yy//4)%2)*7)%128
        cluster=xx//14; lane=xx%14
        depth=(yy+(cluster*3)%5)%7
        center=6+(cluster%3-1)
        breadth=max(2,7-depth)
        tuft=abs(lane-center)
        shade=((cluster*41+(yy//7)*23)%9)-4
        fiber=(18 if tuft<=1 and depth<5 else 8 if tuft<breadth else -13 if depth>=5 else -5)
        return tint(i,shade+fiber+4-v*.025)
    return tint(i,rng.randrange(-5,6)+9-v*.14+(17 if i in [10,11,12] and (v%31==0 or u%37==1) else 0))
png('textures/entity/fenrir.png',512,512,tex)
png('textures/entity/fenrir_glow.png',512,512,lambda x,y:tex(x,y) if (x//128+y//128*4) in (7,9,12,14,15) else (0,0,0,0))
# Independent material library for the VFX pass: deep warm obsidian,
# blood-crimson, white-hot amber and cold ivory. No baked pale wolf fur.
vfx_colors=['120f15','272027','30232a','68525b','fb1237','07060b','f8e4ca','ffad21','710c23','ff3457','4c2618','c47d2c','fff0b0','4a80cc','f41238','d4f4ff']
def vfx_tex(x,y):
    i=x//128+y//128*4;u=x%128;v=y%128
    rgb=list(bytes.fromhex(vfx_colors[i]));a=255
    # Tile 4 is a soft chromatic halo, not a solid-colored panel.
    if i==4:
        q=abs((v-63.5)/63.5)
        a=round(180*max(0,1-q*q)**1.8)
        bright=round(35*max(0,1-q)**2)
    elif i in (0,1,2,3,5):
        cell=((u//8)*53+(v//8)*97+i*31)%23-11
        edge=-20 if u%23 in (0,1) or (v+u//5)%31==0 else 0
        bright=cell+edge
    elif i in (10,11):
        # Dark metal trough and warm polished bevel bands.
        bright=round(35*sin(pi*u/127)-14+22*cos((v//14)*pi*.75))
    elif i in (7,9,12,14,15):
        # High-contrast luminous material with a gentle hot core.
        bright=round(19*sin(pi*v/127)-9+7*sin(pi*u/127))
    else:
        bright=round(10*sin(pi*v/127)-4)
    return tuple(max(0,min(255,c+bright)) for c in rgb)+(a,)
png('textures/entity/fenrir_effects.png',512,512,vfx_tex)

bones={};mesh=[];groups={}
uid=lambda s:str(uuid.uuid5(uuid.NAMESPACE_URL,'fenrir:'+s))
def xyz(p):return [round(k*16,3) for k in p]
def bone(n,p,parent='root'):
    b={'name':n,'pivot':xyz(p),'cubes':[]}
    if n!='root':b['parent']=parent
    bones[n]=b
    g={'name':n,'origin':xyz(p),'uuid':uid(n),'children':[],'export':True,'isOpen':False}
    if n!='root':groups[parent]['children'].append(g)
    groups[n]=g
def box(b,c,d,k,rx=0,ry=0,rz=0):
    p=bones[b]['pivot'];pivot=[round(a+i,3) for a,i in zip(p,xyz(c))]
    size=xyz(d);lo=[a-i/2 for a,i in zip(pivot,size)];hi=[a+i/2 for a,i in zip(pivot,size)]
    uv=[k%4*128+1,k//4*128+1];faces='north south up down west east'.split()
    rot=[rx,ry,rz]
    bones[b]['cubes'].append(dict(origin=lo,size=size,pivot=pivot,rotation=rot,uv={s:dict(uv=uv,uv_size=[126,126]) for s in faces}))
    id=uid(str(len(mesh)));groups[b]['children'].append(id)
    mesh.append({'name':b,'type':'cube','uuid':id,'from':lo,'to':hi,'origin':pivot,'rotation':rot,'box_uv':False,'faces':{s:dict(uv=uv+[uv[0]+126,uv[1]+126],texture=0) for s in faces}})
bone('root',(0,0,0))
for b,p,d,parent in [('pelvis',(0,6.55,-4.75),(4,4.2,4),'root'),('spine_1',(0,6.7,-2.1),(3.6,3.7,4),'pelvis'),('spine_2',(0,7,1),(4.4,4.55,4.6),'spine_1'),('chest',(0,7.1,3.9),(5.1,5.5,4.75),'spine_2'),('neck_1',(0,8.1,5.2),(4.45,4.5,3.8),'chest'),('neck_2',(0,9.1,6.5),(3.95,3.7,3.1),'neck_1')]:
    bone(b,p,parent);box(b,(0,0,0),(d[0]*.77,d[1]*.72,d[2]*.85),1,-12 if b.startswith('neck') else 0)
    box(b,(0,d[1]*.22,-.38),(d[0]*.54,d[1]*.26,d[2]*.74),2)
    for s in (-1,1):
        for j in range(3):
            box(b,(s*d[0]*.38,.82-j*.73,-.73+j*.26),(.54,1.14,1.61),[1,2,1][j],-20,15*s,9*s)
        if not b.startswith('neck'):
            for i in range(3):
                box(b,(s*(d[0]*.5+.19),.8-i*.43,.53-i*.24),(.16,.64,.10),9,(-35,15,-39)[i],0,-5*s)
# Restore the strong alpha4 ruff silhouette from the actual original authored geometry.
# Split the layered mantle into three neck-following bones; the ventral core remains a continuous shell.
bone('mane',(0,8,4.4),'chest')
bone('mane_upper',(0,8,4.4),'mane')
bone('mane_lower',(0,8,4.4),'mane')
box('mane_upper',(-2.250,2.180,1.680),(0.900,2.100,2.750),3,-28,-14,-16)
box('mane_upper',(-2.070,2.180,0.470),(0.900,2.100,2.750),2,-28,-14,-16)
box('mane_upper',(-1.890,2.180,-0.740),(0.900,2.100,2.750),1,-28,-14,-16)
box('mane',(-2.250,1.200,1.680),(0.900,2.100,2.750),2,-31,-14,-16)
box('mane',(-2.070,1.200,0.470),(0.900,2.100,2.750),1,-31,-14,-16)
box('mane',(-1.890,1.200,-0.740),(0.900,2.100,2.750),0,-31,-14,-16)
box('mane',(-2.250,0.220,1.680),(0.900,2.100,2.750),1,-34,-14,-16)
box('mane',(-2.070,0.220,0.470),(0.900,2.100,2.750),0,-34,-14,-16)
box('mane',(-1.890,0.220,-0.740),(0.900,2.100,2.750),2,-34,-14,-16)
box('mane_lower',(-2.250,-0.760,1.680),(0.900,1.995,2.667),0,-37,-14,-16)
box('mane_lower',(-2.070,-0.760,0.470),(0.900,1.995,2.667),2,-37,-14,-16)
box('mane_lower',(-1.890,-0.760,-0.740),(0.900,1.995,2.667),3,-37,-14,-16)
box('mane_lower',(-2.250,-1.740,1.680),(0.900,1.995,2.667),2,-40,-14,-16)
box('mane_lower',(-2.070,-1.740,0.470),(0.900,1.995,2.667),3,-40,-14,-16)
box('mane_lower',(-1.890,-1.740,-0.740),(0.900,1.995,2.667),2,-40,-14,-16)
box('mane',(-0.630,1.000,1.950),(1.422,1.748,1.296),1,-26,0,14)
box('mane',(-0.630,-0.180,1.640),(1.422,1.748,1.296),3,-26,0,14)
box('mane_upper',(2.250,2.180,1.680),(0.900,2.100,2.750),3,-28,14,16)
box('mane_upper',(2.070,2.180,0.470),(0.900,2.100,2.750),2,-28,14,16)
box('mane_upper',(1.890,2.180,-0.740),(0.900,2.100,2.750),1,-28,14,16)
box('mane',(2.250,1.200,1.680),(0.900,2.100,2.750),2,-31,14,16)
box('mane',(2.070,1.200,0.470),(0.900,2.100,2.750),1,-31,14,16)
box('mane',(1.890,1.200,-0.740),(0.900,2.100,2.750),0,-31,14,16)
box('mane',(2.250,0.220,1.680),(0.900,2.100,2.750),1,-34,14,16)
box('mane',(2.070,0.220,0.470),(0.900,2.100,2.750),0,-34,14,16)
box('mane',(1.890,0.220,-0.740),(0.900,2.100,2.750),2,-34,14,16)
box('mane_lower',(2.250,-0.760,1.680),(0.900,1.995,2.667),0,-37,14,16)
box('mane_lower',(2.070,-0.760,0.470),(0.900,1.995,2.667),2,-37,14,16)
box('mane_lower',(1.890,-0.760,-0.740),(0.900,1.995,2.667),3,-37,14,16)
box('mane_lower',(2.250,-1.740,1.680),(0.900,1.995,2.667),2,-40,14,16)
box('mane_lower',(2.070,-1.740,0.470),(0.900,1.995,2.667),3,-40,14,16)
box('mane_lower',(1.890,-1.740,-0.740),(0.900,1.995,2.667),2,-40,14,16)
box('mane',(0.630,1.000,1.950),(1.422,1.748,1.296),1,-26,0,-14)
box('mane',(0.630,-0.180,1.640),(1.422,1.748,1.296),3,-26,0,-14)
box('mane_upper',(0.000,2.850,1.750),(1.100,1.260,1.800),0,-34,0,0)
box('mane_upper',(0.000,2.750,1.110),(1.100,1.260,1.800),1,-34,0,0)
box('mane_upper',(0.000,2.650,0.470),(1.100,1.260,1.800),2,-34,0,0)
box('mane_upper',(0.000,2.550,-0.170),(1.100,1.260,1.800),0,-34,0,0)
box('mane_upper',(0.000,2.450,-0.810),(1.100,1.260,1.800),1,-34,0,0)
box('mane_upper',(0.000,2.350,-1.450),(1.100,1.260,1.800),2,-34,0,0)
bone('head',(0,9.7,7.8),'neck_2')
box('head',(0,.04,.09),(3.56,2.76,3.54),1)
box('head',(0,.49,.42),(3.74,1.65,3.04),1)
box('head',(0,1.05,.30),(3.18,1.11,2.83),2)
box('head',(0,-.75,.35),(3.03,1.14,2.74),1)
box('head',(0,1.38,-.29),(2.75,.77,2.53),2,-7)
box('head',(0,-.84,1.04),(2.90,.98,2.57),2)
bone('upper_jaw',(0,9.7,7.8),'head');bone('lower_jaw',(0,9.0,8.8),'head')
box('upper_jaw',(0,.09,2.30),(2.73,1.42,1.83),2,11)
box('upper_jaw',(0,.06,3.35),(2.24,1.10,1.55),2,7)
box('upper_jaw',(0,.33,3.02),(1.58,.66,2.10),1,10)
box('upper_jaw',(0,-.32,2.67),(2.48,.58,2.43),3)
box('upper_jaw',(0,-.28,3.69),(2.04,.45,.98),3)
box('upper_jaw',(0,.10,4.09),(1.84,.77,.73),5,12)
box('lower_jaw',(0,-.50,1.01),(2.43,.71,2.31),2)
box('lower_jaw',(0,-.52,2.24),(1.98,.53,1.64),2)
box('lower_jaw',(0,-.15,1.42),(2.13,.26,3.43),5)
box('lower_jaw',(0,-.03,1.88),(1.43,.14,2.15),8)
for s in [-1,1]:
    box('upper_jaw',(.59*s,.08,4.52),(.43,.32,.09),0)
    for j in range(7):
        box('upper_jaw',(s*(1.13-.035*j),-.73,1.71+j*.34),(.21,.38,.23),6,8)
        box('lower_jaw',(s*(.96-.023*j),.12,.55+j*.37),(.19,.32,.22),6,-8)
    box('upper_jaw',(s*1.07,-.82,3.58),(.40,1.02,.47),6,15)
    box('upper_jaw',(s*1.05,-1.34,3.34),(.22,.48,.27),6,30)
    box('head',(s*1.43,.50,1.81),(1.10,.68,.43),5,0,0,s*22)
    box('head',(s*1.43,.53,2.06),(.85,.29,.17),7,0,0,s*22)
    box('head',(s*1.93,.52,1.64),(.24,.26,.61),7,13,0,0)
    box('head',(s*1.43,.53,2.166),(.12,.29,.056),5)
    box('head',(s*1.35,.93,1.79),(1.23,.50,.57),2,0,0,s*23)
    for j in range(5):box('head',(s*(1.66+.09*sin(j)),.54-j*.38,.38-j*.24),(.74,.91,1.52),[1,2,2,3,2][j],-24,20*s,12*s)
    b='ear_'+('left' if s<0 else 'right')
    bone(b,(1.24*s,10.95,7.05),'head')
    for j in range(4):
        # A broad triangular wolf ear, compact and pointed, rather than a tall rod.
        box(b,(s*.08*j,.28+.43*j,-.11*j),(1.60-.43*j,.64,.97-j*.17),1 if j<3 else 0,0,0,-s*10)
        if j<3:box(b,(s*.08*j,.37+.40*j,.45-.12*j),(.94-.30*j,.51,.19),8 if not j else 2)
for j in range(3):box('head',(-1.54+.34*j,1.52-.19*j,2.29),(.1,.86,.13),8,0,0,32)
for i in range(4):
    s=-1 if i%2==0 else 1;front=i<2;z=4.4 if front else -4.8;x=(1.86 if front else 1.53)*s
    parent='chest' if front else 'pelvis'
    for j,(name,y,length,w) in enumerate([('shoulder',7.35,3.45,1.89),('shin',4.33,2.76,1.17),('hock',2.11,1.82,.85),('paw',.48,.8,1.62)]):
        b=name+str(i);bone(b,(x,y,z),parent);parent=b
        if j<3:
            box(b,(0,-length*.48,0),(w,length,w*1.14),1 if j==0 else 2)
            box(b,(s*w*.33,-length*.48,-.52*w),(.5*w,length*.76,.75*w),j+1,21)
            if j==2:
                cuff='cuff'+str(i);bone(cuff,(x,1.15,z),b)
                box(cuff,(0,0,0),(1.26,.26,1.41),11)
                box(cuff,(0,0,0),(1.3,.11,1.46),12)
        else:
            # Digitigrade paw: stepped, chamfered metacarpal pad and four
            # individually tapered, slightly splayed toes. The outer digits
            # end earlier and the claws emerge from their curved tips.
            box(b,(0,-.02,.10),(1.29,.64,1.39),1)
            box(b,(0,.24,.12),(1.42,.53,1.31),1,-8)
            for side in [-1,1]:
                box(b,(side*.58,.05,.21),(.44,.55,1.24),2,0,-side*11,-side*13)
                box(b,(side*.41,.30,-.15),(.50,.50,.75),1,-20,0,side*8)
            for k in range(4):
                x=(k-1.5)*.421; outer=k in (0,3); z=.78-(.13 if outer else 0)
                toeangle=-(k-1.5)*8
                box(b,(x,-.025,z),(.38,.59,.95 if outer else 1.05),2,7,toeangle)
                box(b,(x*1.065,-.06,z+.36),(.32,.48,.52),1,12,toeangle)
                box(b,(x*1.08,-.17,z+.62),(.185,.30,.58),5,24,toeangle)
                box(b,(x*1.09,-.245,z+.84),(.105,.19,.22),4,31,toeangle)
for j in range(6):
    b='tail'+str(j);bone(b,(0,6.81-j*.71,-6-j*1.17),'pelvis' if j==0 else 'tail'+str(j-1))
    w=[1.4,1.7,2,2.18,1.59,1.05][j]
    box(b,(0,0,-.55),(w*.78,w*.74,1.62),1 if j<4 else j-2)
    for s in [-1,1]:box(b,(s*w*.36,-.28,-.69),(.53,w*.7,1.68),2 if j<4 else 3,-14,s*7)
for idx,b in enumerate(['leyding','dromi','gleipnir']):
    bone(b,(0,7.1,3.9),'chest');k=[5,10,12][idx]
    # Conform each binding to the actual anatomical section rather than
    # a common oversized circular cage. Elliptical collar, finite links.
    radius_x=[2.49,2.66,2.25][idx]
    radius_y=[2.64,2.83,2.34][idx]
    center_z=[.98,-.76,-2.57][idx]
    for j in range(18):
        a=2*pi*j/18
        x=radius_x*cos(a); y=radius_y*sin(a)
        z=center_z+.37*sin(a)
        box(b,(x,y,z),(.36 if idx<2 else .13,1.02,.65 if idx<2 else .29),k,0,0,round(a*180/pi))
        if idx:box(b,((radius_x+.13)*cos(a),(radius_y+.13)*sin(a),z),(.12,.33,.14),12,0,0,round(a*180/pi))
    if idx<2:
        # Short, slack, articulated shackle links: alternating orientation and
        # curvature prevent the chain appearing as a straight post.
        for j in range(4):
            side=-1 if idx else 1
            x=side*(radius_x+.08+.18*sin(j*.95))
            y=-.72-j*.84
            z=center_z-.16-.32*j
            for a in [-1,1]:
                if j%2==0:
                    box(b,(x+a*.32,y,z),(.18,.86,.22),k,0,0,side*(8+j*4))
                    box(b,(x,y+a*.39,z),(.66,.17,.22),k if not idx else 11,0,0,side*8)
                else:
                    box(b,(x,y,z+a*.31),(.22,.84,.18),k,side*10,0,0)
                    box(b,(x,y+a*.39,z),(.22,.17,.64),k if not idx else 11,side*10,0,0)
geo={'format_version':'1.12.0','minecraft:geometry':[{'description':dict(identifier='geometry.fenrir',texture_width=512,texture_height=512,visible_bounds_width=50,visible_bounds_height=32,visible_bounds_offset=[0,6,0]),'bones':list(bones.values())}]}
write('geckolib/models/fenrir.geo.json',geo)
skills=re.findall(r'^    ([A-Z_]+)\(', (here/'java/Move.java').read_text(),re.M)[1:16]
states='idle alert rest walk stalk trot run gallop strafe_left strafe_right backstep turn_45 turn_90 turn_180 crouch spring leap land skid dodge snarl roar bite double_bite swipe combo tail_sweep slam grab chains shatter unbind stagger recovery fall'.split()
animations={}
for i,n in enumerate(states+[s.lower() for s in skills]):
    run=i<14;length=(1.62-i*.12 if i<8 else 1.5) if run else 2
    a={'chest':{'position':{'0':[0,0,0],str(length/2):[0,3 if run else -10,0],str(length):[0,0,0]}},'lower_jaw':{'rotation':{'0':[0,0,0],str(length*.45):[4 if run else 28+i%12,0,0],str(length):[0,0,0]}}}
    if i>=3:
        for j in range(4):
            d=(1 if j in (0,3) else -1)*(14+i%10)
            a['shoulder'+str(j)]={'rotation':{'0':[d,0,0],str(length/2):[-d,0,0],str(length):[d,0,0]}}
    animations['animation.fenrir.'+n]=dict(loop=run,animation_length=length,bones=a)
write('geckolib/animations/fenrir.animation.json',dict(format_version='1.8.0',animations=animations))
art=base64.b64encode(file('textures/entity/fenrir.png').read_bytes()).decode()
bb={'meta':{'format_version':'4.10','model_format':'free','box_uv':False},'name':'Fenrir','resolution':{'width':512,'height':512},'elements':mesh,'outliner':[groups['root']],'textures':[dict(name='fenrir.png',id='0',uuid=uid('skin'),width=512,height=512,source='data:image/png;base64,'+art)]}
(edit/'fenrir.bbmodel').write_text(json.dumps(bb,separators=(',',':')))
print('Rig',len(bones),'bones',len(mesh),'cubes',len(animations),'clips',flush=True)

lang={'entity.fenrir.fenrir':'Fenrir • The God-Devouring Wolf','entity.fenrir.contact':'Fenrir'}
for i,n in enumerate('stone lit_stone prison'.split()):
    key='fenrir:block/'+n
    write('blockstates/'+n+'.json',{'variants':{'':{'model':key}}})
    write('models/block/'+n+'.json',{'parent':'minecraft:block/cube_all','textures':{'all':key}})
    png('textures/block/'+n+'.png',32,32,lambda x,y:tint((11 if i==0 else 12 if i==1 else 14) if (abs(x-15)<2 or abs(abs(x-15)+abs(y-15)-10)<1.4 or min(x,y,31-x,31-y)==1) else 1,rng.randrange(-11,12)))
    lang['block.fenrir.'+n]=['Binding Stone','Bound Oath','Prison of Lyngvi'][i]
names='divine_fang heart_of_vanargandr gleipnir_remnant rune_of_ragnarok god_eaters_claw primordial_wolf_hide vanargandr fetter_compass gleipnir heart_of_ragnarok mantle'.split()
write('equipment/mantle.json',{'layers':{'humanoid':[{'texture':'fenrir:mantle'}]}})
def mantle(x,y):
    # Chestplate shoulders, notched silver guard hairs and two gold clasps.
    u=x%16
    return tint(11 if y in (23,24) and x in (21,26) else
                4 if y==20+u%3 or y==29+u%3 else 3 if y<=21+u%3 else 0 if y%4 else 1,
                rng.randrange(-8,9))
png('textures/entity/equipment/humanoid/mantle.png',64,32,mantle)
for i,n in enumerate(names):
    key='fenrir:item/'+n
    write('items/'+n+'.json',{'model':{'type':'minecraft:model','model':key}})
    write('models/item/'+n+'.json',{'parent':'minecraft:item/'+('handheld' if i==6 else 'generated'),'textures':{'layer0':key}})
    lang['item.fenrir.'+n]=['Divine Fang','Heart of Vanargandr','Gleipnir Remnant','Rune of Ragnarök',"God-Eater’s Claw",'Primordial Wolf Hide','Vanargandr • God-Eater’s Greatblade','Fetter Compass','Gleipnir • Chains of Broken Fate','Heart of Ragnarök','Fenrir’s Mantle'][i]
    def icon(x,y):
        u=x-15;v=y-15;d=math.hypot(u,v)
        k=[6,9,12,14,3,2,4,11,12,14 if abs(u)+abs(v)<7 else 8,4 if v<-6+u%4 or v>6+u%4 else 1][i]
        show=[abs(u-8+(.034*(v-12)**2))<max(1,(15-v)*.25) and abs(v)<13,d<10+3*cos(5*math.atan2(v,u)),
            abs(u-8*sin(v*.31))<3 and abs(v)<14,abs(u)<1.6 or abs(abs(v)+abs(u)-10)<1.7,
            min(abs(u-a+.037*(v+6)**2) for a in [-4,3,10])<1.7 and abs(v)<11,
            abs(u)<10+2*sin(v*1.3) and abs(v)<10+2*sin(u*.7),
            abs(u+v)<(1.8 if v>6 else 5-.15*abs(v)) or abs(v-u-11)<2 and abs(v)<11 and abs(u)<12,
            9<d<13 or abs(u+v*.56)<2 and d<=9,
            min(abs(math.hypot(u-a,v+a)-5) for a in [-8,0,8])<1.5,
            abs(u)*1.4+v<14 and math.hypot(abs(u)-5,v+3)<8 or abs(u)*1.3+abs(v)<13,
            abs(u)<12 and -12+abs(u)*.36<v<9+u%4 and (abs(u)>5 or v>-5)][i]
        return tint(14 if i==6 and abs(u+v)<1.3 else k,int(19*sin(u+v)+rng.randrange(-7,7)-v)) if show else (0,0,0,0)
    png('textures/item/'+n+'.png',32,32,icon)
write('lang/en_us.json',lang)
for n,parts in [('fetter_compass',['minecraft:compass','minecraft:bone','minecraft:iron_ingot']),
                ('vanargandr',['fenrir:'+names[k] for k in [0,4]]+['minecraft:netherite_sword']),
                ('gleipnir',['fenrir:'+names[2],'minecraft:string','minecraft:gold_ingot']),
                ('heart_of_ragnarok',['fenrir:'+names[k] for k in [1,3]]+['minecraft:blaze_powder']),
                ('mantle',['fenrir:'+names[5],'minecraft:netherite_chestplate'])]:
    write('../../data/fenrir/recipe/'+n+'.json',dict(type='minecraft:crafting_shapeless',ingredients=parts,result={'id':'fenrir:'+n,'count':1}))
cues=[s.lower()+'_'+v for s in skills for v in ['wind','strike','impact','echo']]
cues+='breathe growl alert snarl hunt walk run gallop snow rock landing open close bite claw tail drag tension crack stretch shatter howl winter phase_two phase_three fetter_snap trench_grind eclipse odin end death heart'.split()
def synth(arg):
    j,n=arg
    rand=random.Random(j+324);rate=22050
    stage=j%4;v=j//4
    dur=([.75,.48,.73,1.07][stage]+.07*(v%4)) if j<60 else (2.6 if j>=81 else .34+.06*(j%6))
    f0=42+v*3.71+stage*8.8;buf=array.array('h')
    phase=0;low=0;prev=0
    for a in range(int(rate*dur)):
        t=a/rate;u=t/dur
        phase+=2*pi*f0/rate*(1+.18*sin(3.7*u+v)+(.5 if stage==0 else -.28)*u+.044*sin(23*t))
        noise=rand.uniform(-1,1);low=.9*low+.1*noise
        voice=(sin(phase)+.54*sin(phase*2.03)+.35*sin(phase*3.93))*(.59+.26*sin(t*33+v))
        metal=.27*sin(phase*7.33)+.15*sin(phase*13.28)
        rumble=sin(phase*.52)*.52+low*2.3
        if j>=60 and j<81:
            sound=(rumble*.8+noise*.16+(.34*voice if j<65 else metal if j>74 else .0))
        else:
            sound=voice*(.94 if j>=81 else [.61,.28,.2,.65][stage])+rumble*.58+metal*(.86 if v in [3,7,13,14] else .1)+.08*noise
        # Bespoke timbres for the replaced and reworked skills. Oath metal
        # rings inharmonically; stone grates, eclipse removes high-end air;
        # inward compression culminates in a low, dry rupture.
        if n.startswith(('fetterstorm_','gleipnirs_wrath_')) or n=='fetter_snap':
            click=0.0
            for k in range(5):
                hit=t-(k*.103+.026*(v%3))
                if hit>=0:
                    click+=math.exp(-hit*(21+k*3))*(sin(2*pi*(682+k*91)*hit)+.45*sin(2*pi*(1547+k*146)*hit)+.26*noise)
            sound=.73*click+.28*rumble+.10*voice
        elif n.startswith(('ravenous_trench_','earthshatter_rampage_')) or n=='trench_grind':
            scrape=(noise-low)*(.45+.45*abs(sin(t*39+v)))*(.48+u*.38)
            sound=.90*rumble+.72*scrape+.29*metal*math.exp(-6*t)
        elif n.startswith('eclipse_hunger_') or n=='eclipse':
            pressure=sin(phase*.71+2.7*sin(t*4.3))*.70+sin(phase*.43)*.52
            sound=pressure*(.5+.5*u)+low*.95+noise*.18*(1-u)
        elif n.startswith('devour_the_nine_realms_'):
            draw=sin(2*pi*(56*t+38*t*t))*max(.2,u)**.6
            sound=draw*.6+low*1.8+noise*(.12+.5*u)+rumble*.30
        elif n.startswith('ragnarok_end_of_the_gods_'):
            crack=noise*math.exp(-t*13)+sin(phase*.31)*1.24
            sound=crack+rumble*.85+metal*.32+noise*.28*(1-u)
        env=min(1,t*(9 if stage in (0,3) else 135))*max(0,1-u)**(.64 if stage==0 or j>=81 else 2.1)
        sample=math.tanh(sound*env*.78)
        buf.append(int((sample*.85+prev*.15)*25000));prev=sample
    subprocess.run(['ffmpeg','-loglevel','error','-f','s16le','-ar',str(rate),'-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','4',str(file('sounds/'+n+'.ogg'))],input=buf.tobytes(),check=True)
with concurrent.futures.ThreadPoolExecutor(3) as pool:list(pool.map(synth,enumerate(cues)))
write('sounds.json',{n:dict(sounds=[dict(name='fenrir:'+n,attenuation_distance=110)]) for n in cues})
for p in ['geckolib/models/fenrir.geo.json','geckolib/animations/fenrir.animation.json','textures/entity/fenrir.png','textures/entity/fenrir_glow.png']:
    (edit/Path(p).name).write_bytes(file(p).read_bytes())
print('Sound cues',len(cues))
