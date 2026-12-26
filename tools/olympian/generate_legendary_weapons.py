"""Low-poly, broad-pixel Legendary Greek relics, native 26.3 cuboid models."""
import math as m, json, pathlib, struct, zlib
ROOT=pathlib.Path(__file__).resolve().parents[2]
AS=ROOT/'src/main/resources/assets/everterra_next'
F=12
DIRS=('north','south','west','east','up','down')
PAL={
'gold':((145,88,31),(230,169,56),(255,229,130),0),
'darkgold':((93,55,28),(157,98,38),(221,167,74),0),
'navy':((19,44,65),(42,82,103),(70,115,137),0),
'teal':((25,89,104),(47,157,171),(114,214,221),0),
'steel':((71,108,116),(132,188,194),(212,240,238),0),
'black':((25,21,35),(51,47,65),(85,78,92),0),
'red':((89,29,47),(163,48,56),(235,80,80),0),
'cyan':((19,114,165),(57,217,250),(217,255,255),12),
'ice':((49,158,205),(153,242,255),(255,255,255),15),
'flare':((195,87,12),(255,166,24),(255,231,100),12),
'solar':((255,185,32),(255,230,83),(255,255,213),15),
'white':((255,216,95),(255,252,195),(255,255,255),15),
'ember':((188,20,51),(255,63,72),(255,161,54),12),
'magma':((255,73,48),(255,163,39),(255,231,107),15)}
KEYS=list(PAL)
def mix(a,b,t):return tuple(round(x+(y-x)*max(0,min(1,t))) for x,y in zip(a,b))
def shade(c,t):return tuple(round(min(255,max(0,x*t))) for x in c)
def png(p,w,h,data):
    def chunk(t,b):return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b)&0xffffffff)
    raw=b''.join(b'\0'+data[y*w*4:(y+1)*w*4] for y in range(h))
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))
def write(p,d):p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(d,separators=(',',':'))+'\n',encoding='utf-8')
def rn(v):return round(v,4)
def uv(mat):
    j=KEYS.index(mat)
    x=(j%4)*4;y=(j//4)*4
    return [x+.063,y+.063,x+3.937,y+3.937]
def make_atlas(id):
    frames=[]
    for frame in range(F):
        out=bytearray()
        for y in range(64):
            for x in range(64):
                j=(y//16)*4+x//16
                mat=KEYS[j] if j<len(KEYS) else 'black'
                dark,mid,bright,light=PAL[mat]
                # deliberately broad texels, clean highlights and discrete facet blocks.
                u,v=x%16//4,y%16//4
                tone=[[2,2,1,0],[2,1,1,0],[1,1,0,0],[1,0,0,1]][v][u]
                if light:
                    pulse=(m.sin(frame*m.tau/F+v*.9+u*.5)+1)*.5
                    c=mix((dark,mid,bright)[tone],bright,.16+pulse*.40)
                else:c=(dark,mid,bright)[tone]
                out.extend((*c,255))
        frames.append(bytes(out))
    p=AS/'textures/item'/f'{id}_light.png';png(p,64,64*F,b''.join(frames))
    write(p.with_suffix('.png.mcmeta'),{'animation':{'width':64,'height':64,'frametime':2,'interpolate':True}})
    png(AS/'textures/item'/f'{id}_side.png',64,64,frames[0])
    assert len(set(frames))==F

class Mesh:
    def __init__(self):self.elements=[];self.material=[]
    def box(self,center,size,mat,angle=0,axis='z',other=None):
        a=[rn(c-s/2) for c,s in zip(center,size)];b=[rn(c+s/2) for c,s in zip(center,size)]
        faces={d:{'uv':uv(mat if d in ('north','south') or other is None else other),'texture':'#light'} for d in DIRS}
        e={'from':a,'to':b,'faces':faces}
        if abs(angle)>.0001:e['rotation']={'origin':[rn(c) for c in center],'axis':axis,'angle':rn(angle),'rescale':False}
        if PAL[mat][3]:e.update(light_emission=PAL[mat][3],shade=False)
        self.elements.append(e);self.material.append(mat)
    def rod(self,a,b,w,depth,mat,z=8,extend=.025,side=None):
        dx=b[0]-a[0];dy=b[1]-a[1];l=m.hypot(dx,dy)
        center=((a[0]+b[0])/2,(a[1]+b[1])/2,z)
        self.box(center,(w,l+extend,depth),mat,-m.degrees(m.atan2(dx,dy)),other=side)
    def path(self,points,width,depth,mat,z=8):
        for i,(a,b) in enumerate(zip(points,points[1:])):
            self.rod(a,b,width,depth+i*.009,mat,z,extend=.09)
    def beveled_rod(self,a,b,w,d,base,core,gold=None):
        self.rod(a,b,w,d,base)
        if gold:
            self.rod(a,b,w*.79,d*1.07,gold)
        self.rod(a,b,w*.56,d*1.35,core)
    def taper(self,a,b,w,mat,core,d=1.3):
        for i,(lenfrac,wide) in enumerate(((.52,1),(.77,.62),(1,.28))):
            p=(a[0]+(b[0]-a[0])*lenfrac,a[1]+(b[1]-a[1])*lenfrac)
            self.rod(a,p,w*wide,d*(.78+i*.115),mat if i<1 else core,extend=-.015)
    def diamond(self,x,y,w,d,mat,depth=1.6):
        self.box((x,y,8),(w,w,depth),mat,45)
        self.box((x,y,8),(w*.57,w*.57,depth+.32),d,45)
def zeus():
    q=Mesh()
    # Angular energy body, fractured into an irregular three-turn lightning strike.
    pts=[(12.5,15.55),(6.0,10.85),(10.0,10.90),(5.15,6.45),(8.55,6.15),(2.3,.6)]
    widths=[1.65,1.45,1.82,1.35,1.75]
    for i,(a,b) in enumerate(zip(pts,pts[1:])):
        w=widths[i]
        # solid outer orange fire is itself emissive, not gilded metal.
        depth=1.24+i*.09
        if i in (0,4):
            p=(a[0]+(b[0]-a[0])*.55,a[1]+(b[1]-a[1])*.55)
            if i==0:
                q.taper(b,a,w,'flare','solar',depth)
                q.rod(b,p,w*.6,depth+1.0,'white')
            else:
                q.taper(a,b,w,'flare','solar',depth)
                q.rod(a,p,w*.6,depth+1.0,'white')
        else:
            q.rod(a,b,w,depth,'flare',extend=.16)
            q.rod(a,b,w*.67,depth+.42,'solar',extend=.1)
            q.rod(a,b,w*.39,depth+.78,'white',extend=.06)
    # Branches are thin distinct charged arcs, offset around the core.
    for i,p in enumerate([[(10.0,13.9),(9.1,13.0),(7.95,13.2),(7.25,12.1)],[(5.5,10.5),(4.45,10.1),(4.65,9.35),(3.45,8.55)],[(10.2,10.3),(11.6,9.45),(11.1,8.8),(12.85,7.85)],[(7.45,5.65),(9.25,4.85),(9.4,4.10),(10.7,3.6)]]):
        q.path(p,.24,.35,'cyan',7.25 if i%2 else 8.85);q.path(p,.10,.47,'ice',7.25 if i%2 else 8.85)
    return q
def shaft(q,hell):
    base='black' if hell else 'navy'; mid='red' if hell else 'teal'; glow='ember' if hell else 'cyan'
    q.box((8,5.65,8),(.77,9.3,1.02),base)
    q.box((8,5.65,8),(.67,9.1,.93),mid,45,'y')
    # broad illuminated recessed stave spine, visible on each face; grip remains dark.
    for z in (7.4,8.6):
        q.box((8,6.8,z),(.28,6.1,.19),glow)
    for y,h in [(1.4,.4),(3.05,.3),(9.0,.42),(10.03,.6)]:
        q.box((8,y,8),(1.15,h,1.29),'darkgold',45,'y')
        q.box((8,y-.1,8),(1.20,.13,1.34),'gold',45,'y')
    q.diamond(8,.77,.62,glow,'gold',1.25)
def poseidon():
    q=Mesh();shaft(q,False)
    # central blade with three-dimensional stepped sharpened point.
    q.beveled_rod((8,10.7),(8,13.8),1.11,1.24,'navy','cyan','teal')
    q.taper((8,13.25),(8,15.88),1.6,'steel','ice',1.35)
    q.diamond(8,10.7,1.45,'ice','gold',1.72)
    for sign in (-1,1):
        f=lambda x,y:(8+sign*x,y)
        p=[f(.6,10.63),f(2.25,10.96),f(3.65,11.94),f(3.92,12.95),f(3.58,13.68)]
        for i,(a,b) in enumerate(zip(p,p[1:])):
            q.rod(a,b,1.03-i*.095,1.29+i*.06,'navy',extend=.09)
            q.rod(a,b,.81-i*.07,1.5+i*.06,'gold',extend=.055)
            q.rod(a,b,.53-i*.055,1.76+i*.055,'teal',extend=.025)
            q.rod(a,b,.24,1.93+i*.055,'cyan',extend=-.05)
        q.taper(f(3.7,13.1),f(2.9,15.05),.91,'steel','ice',1.36)
    return q
def hades():
    q=Mesh();shaft(q,True)
    q.diamond(8,10.56,1.3,'magma','black',1.83)
    # Two infernal blades only, tall sharp inward tips with branching fire seams.
    for sign in (-1,1):
        f=lambda x,y:(8+sign*x,y)
        p=[f(.48,10.56),f(1.78,11.02),f(2.85,11.95),f(3.0,13.38),f(2.79,14.25)]
        for i,(a,b) in enumerate(zip(p,p[1:])):
            q.rod(a,b,1.19-i*.095,1.28+i*.09,'black',extend=.1)
            q.rod(a,b,.87-i*.065,1.49+i*.08,'darkgold',extend=.06)
            q.rod(a,b,.67-i*.065,1.66+i*.07,'red',extend=.03)
            q.rod(a,b,.33-i*.035,1.87+i*.073,'ember',extend=-.04)
        q.taper(f(2.86,13.88),f(2.19,15.77),.95,'black','magma',1.25)
        # Side flame spur, deliberately below the prong so silhouette remains bident.
        q.path([f(3.45,12.3),f(3.78,12.93),f(3.64,13.46)],.18,.31,'ember',8.82)
    return q

def disp(rot,trans,sc):return {'rotation':rot,'translation':trans,'scale':[sc]*3}
def save(id,q):
    make_atlas(id)
    old=AS/'models/item'/f'{id}.json'
    d=json.loads(old.read_text(encoding='utf-8'))
    # slightly smaller and moved right so the heavy sculpted head won't block central view.
    z=id=='zeus_thunderbolt'
    display=d['display']
    display['firstperson_righthand']=disp([10,-22,15],[-1.0,2.8,1],.66 if z else .75)
    display['firstperson_lefthand']=disp([10,22,-15],[1.0,2.8,1],.66 if z else .75)
    display['thirdperson_righthand']=disp([2,0,12],[0,5.8,.7],1.04 if z else 1.25)
    display['thirdperson_lefthand']=disp([2,0,-12],[0,5.8,.7],1.04 if z else 1.25)
    display['gui']=disp([15,-24,9 if z else -12],[0,0,0],.83)
    write(old,{'ambientocclusion':False,'gui_light':'side','textures':{'light':f'everterra_next:item/{id}_light','particle':f'everterra_next:item/{id}_side'},'elements':q.elements,'display':display})
    write(AS/'items'/f'{id}.json',{'model':{'type':'minecraft:model','model':f'everterra_next:item/{id}'}})
    assert len(q.elements)<100
    assert all(all(-16<=a<b<=32 for a,b in zip(e['from'],e['to'])) and set(e['faces'])==set(DIRS) for e in q.elements)
    assert all(0<=v<=16 for e in q.elements for face in e['faces'].values() for v in face['uv'])
    print(id,len(q.elements),'cuboids',sum('light_emission'in e for e in q.elements),'emissive',F,'animation frames')

# Orthographic model diagnostic. Renders actual cuboid geometry and animated palette midpoints,
# not an in-game screenshot. A front and 3/4 view for every asset.
def rotate(p,org,axis,deg):
    p=[p[i]-org[i] for i in range(3)];t=m.radians(deg);c,s=m.cos(t),m.sin(t)
    ix={'x':(1,2),'y':(2,0),'z':(0,1)}[axis];a,b=ix
    p[a],p[b]=c*p[a]-s*p[b],s*p[a]+c*p[b]
    return [p[i]+org[i] for i in range(3)]
def faces(q,yaw,pitch,ox,oy,sc):
    quads=[(0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3)]
    sh=[.73,1,.63,.85,.57,.93]
    for e,mat in zip(q.elements,q.material):
        vs=[[x,y,z] for z in (e['from'][2],e['to'][2]) for y in (e['from'][1],e['to'][1]) for x in (e['from'][0],e['to'][0])]
        if 'rotation'in e:
            r=e['rotation'];vs=[rotate(v,r['origin'],r['axis'],r['angle']) for v in vs]
        vs=[rotate(rotate(v,[8,8,8],'y',yaw),[8,8,8],'x',pitch) for v in vs]
        for i,quad in enumerate(quads):
            pts=[vs[k] for k in quad];color=PAL[mat][1]
            yield sum(p[2] for p in pts)/4, [(ox+(p[0]-8)*sc,oy-(p[1]-8)*sc) for p in pts],shade(color,1 if PAL[mat][3] else sh[i])
def render(models):
    W,H=960,680;im=bytearray((27,30,41,255)*(W*H))
    for row,(yaw,pitch) in enumerate(((0,0),(35,-12))):
        for i,q in enumerate(models):
            for _,poly,col in sorted(faces(q,yaw,pitch,160+i*320,170+row*340,19.0),key=lambda t:t[0]):
                ymin=max(0,int(min(p[1] for p in poly)));ymax=min(H-1,int(max(p[1] for p in poly))+1)
                for y in range(ymin,ymax+1):
                    xx=[]
                    for (a,b),(c,d) in zip(poly,poly[1:]+poly[:1]):
                        if (b>y+.5)!=(d>y+.5):xx.append(a+(c-a)*(y+.5-b)/(d-b))
                    xx.sort()
                    for u,v in zip(xx[::2],xx[1::2]):
                        x0=max(0,round(u));x1=min(W,round(v))
                        if x1>x0:im[(y*W+x0)*4:(y*W+x1)*4]=bytes((*col,255))*(x1-x0)
    png(ROOT/'Output/alpha/OlympianLegendaryWeaponAssetPreview.png',W,H,bytes(im))
def main():
    models=[zeus(),poseidon(),hades()]
    for id,q in zip(('zeus_thunderbolt','poseidon_trident','hades_bident'),models):save(id,q)
    render(models)
if __name__=='__main__':main()
