"""Native 3D models and animated pixel textures for the two Mythic Olympian relics.
No third party assets; geometry and art are authored here. Coordinates are in vanilla model pixels.
Optional preview is an orthographic renderer of actual cuboid geometry, not an in-game screenshot.
"""
import math, json, random, struct, zlib
from pathlib import Path
from collections import Counter
ROOT=Path(__file__).resolve().parents[2]
ASSETS=ROOT/'src/main/resources/assets/everterra_next'
OUT=ROOT/'Output/alpha/Olympian-Weapon-Concepts'
OUT.mkdir(parents=True,exist_ok=True)
R=random.Random(4725)
SIDES=('north','south','east','west','up','down')
def png(path,w,h,pixels):
    def chunk(k,b):return struct.pack('>I',len(b))+k+b+struct.pack('>I',zlib.crc32(k+b)&0xffffffff)
    raw=b''.join(b'\x00'+bytes(pixels[y*w*4:(y+1)*w*4]) for y in range(h))
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,8))+chunk(b'IEND',b''))
def color(c):return tuple(int(c[i:i+2],16) for i in (0,2,4))
def rgb(a,b,t):return tuple(round(x+(y-x)*max(0,min(1,t))) for x,y in zip(a,b))
def rnd(c,delta):return tuple(max(0,min(255,v+delta)) for v in c)
def q(n):return round(n,4)
class Atlas:
    SZ=128; TILE=8; FRAMES=16
    def __init__(self,kind):
        self.kind=kind; self.entries={}; self.palette={};self.mode={}
    def tile(self,name,base,highlight=None,pattern='metal',phase=None):
        if name in self.entries:return name
        i=len(self.entries); assert i<256
        self.entries[name]=i;self.palette[name]=(color(base), color(highlight or base));self.mode[name]=(pattern,phase)
        return name
    def uv(self,name):
        i=self.entries[name];j=i%16;k=i//16
        return [j+.06,k+.06,j+.94,k+.94]
    def frame(self,t):
        w=self.SZ; px=bytearray(w*w*4)
        for name,i in self.entries.items():
            x0=i%16*8;y0=i//16*8
            base,hot=self.palette[name];mode,phase=self.mode[name]
            pulse=.5+.5*math.sin((t-(phase or 0))*math.tau/self.FRAMES)
            for y in range(8):
                for x in range(8):
                    c=base
                    if mode=='metal':
                        c=rgb(base,hot,.65 if x<2 and y<5 else .25 if x<5 and y<3 else 0)
                        if x>=6 or y>=7:c=rgb(c,(0,0,0),.25)
                    elif mode=='grip':
                        k=(y+x//2)%5
                        c=rgb(base,hot,.7 if k<2 else .2 if k==2 else 0)
                    elif mode=='trim':
                        c=rgb(base,hot,.8 if y<2 or x==1 else .35 if y<5 else 0)
                        if x==7 or y==7:c=rgb(base,(0,0,0),.22)
                    elif mode=='meander':
                        mark=(y==1 and 1<=x<=6) or (x==6 and 1<=y<=6) or (y==6 and 2<=x<=6) or (x==2 and 3<=y<=6) or (y==3 and 2<=x<=4)
                        c=hot if mark else base
                    elif mode=='cosmos':
                        c=rgb(base,hot,.65 if x+y<5 else .28 if x+y<9 else .05)
                        if x==7 or y==7:c=rgb(base,(0,0,0),.3)
                    elif mode=='fissure':
                        center=3+(1 if 2<=y<=4 else -1 if y>=6 else 0)
                        d=abs(x-center)
                        core=rgb(color('bb66ff'),hot,.6+.4*pulse)
                        c=core if d==0 else color('9b4fe0') if d==1 else base
                    elif mode=='glow':
                        c=rgb(base,hot,.55+.4*pulse if 2<=x<=5 else .08+.25*pulse)
                        if 3<=x<=4 and 1<=y<=6:c=hot
                    idx=((y0+y)*w+x0+x)*4;px[idx:idx+4]=bytes((*c,255))
        return px
    def save(self):
        path=ASSETS/'textures/item'/f'{self.kind}_atlas.png'
        png(path,self.SZ,self.SZ*self.FRAMES,b''.join(self.frame(t) for t in range(self.FRAMES)))
        path.with_suffix('.png.mcmeta').write_text(json.dumps({'animation':{'frametime':2,'width':self.SZ,'height':self.SZ,'interpolate':False}}),encoding='utf-8')
class Model:
    def __init__(self,kind):
        self.kind=kind;self.atlas=Atlas(kind);self.elements=[]
    def box(self,lo,hi,mat,emit=0,faces=None,shade=True,rotation=None):
        lo=list(map(q,lo));hi=list(map(q,hi));assert all(-16<=v<=32 for v in lo+hi);assert all(a<b for a,b in zip(lo,hi)); fs={}
        for side in SIDES if faces is None else faces:
            m=mat.get(side,mat.get('*')) if isinstance(mat,dict) else mat
            if m is not None:fs[side]={'texture':'#atlas','uv':self.atlas.uv(m)}
        e={'from':lo,'to':hi,'faces':fs}
        if emit:e['light_emission']=emit
        if not shade:e['shade']=False
        if rotation:e['rotation']=rotation
        self.elements.append(e)
    def save(self,display):
        p=ASSETS/'models/item'/f'{self.kind}_3d.json'
        p.parent.mkdir(parents=True,exist_ok=True)
        data={'gui_light':'side','ambientocclusion':False,'textures':{'atlas':f'everterra_next:item/{self.kind}_atlas','particle':f'everterra_next:item/{self.kind}_atlas'},'elements':self.elements,'display':display}
        p.write_text(json.dumps(data,separators=(',',':')),encoding='utf-8')
        item=ASSETS/'items'/f'{self.kind}.json'
        item.write_text(json.dumps({'model':{'type':'minecraft:model','model':f'everterra_next:item/{self.kind}_3d'}},separators=(',',':')),encoding='utf-8')
        self.atlas.save()
        # simple validation of model JSON schema and coordinate extents
        assert set(display)=={'gui','firstperson_righthand','firstperson_lefthand','thirdperson_righthand','thirdperson_lefthand','ground','fixed'}
        n=sum(len(e['faces']) for e in self.elements)
        assert n and len(self.elements)<1500
        for e in self.elements:
            assert all(-16<=v<=32 for v in e['from']+e['to'])
            for f in e['faces'].values():assert f['texture']=='#atlas' and all(0<=v<=16 for v in f['uv'])
        print(f'{self.kind}: {len(self.elements)} elements / {n} visible face definitions / {len(self.atlas.entries)} material tiles, {self.atlas.FRAMES} frames')
        print('bounds:', [min(e['from'][j] for e in self.elements) for j in range(3)], [max(e['to'][j] for e in self.elements) for j in range(3)])
def disp(r,t,s):
    return {'rotation':r,'translation':t,'scale':[s]*3}
def d2(p,a,b):
    vx=b[0]-a[0];vy=b[1]-a[1];wx=p[0]-a[0];wy=p[1]-a[1]
    t=max(0,min(1,(wx*vx+wy*vy)/(vx*vx+vy*vy or 1)))
    return math.hypot(wx-t*vx,wy-t*vy)
def inside(p,poly):
    x,y=p; test=False
    for a,b in zip(poly,poly[1:]+poly[:1]):
        if (a[1]>y)!=(b[1]>y) and x<(b[0]-a[0])*(y-a[1])/(b[1]-a[1])+a[0]:test=not test
    return test
def xy(m,x,y,length,angle,width,depth,mat,em=0,offset=0,overlap=.06):
    # Rotated, solid beams rather than a stack of narrow slices.
    r=math.radians(angle); cx=x+math.cos(r)*length/2-math.sin(r)*offset;cy=y+math.sin(r)*length/2+math.cos(r)*offset
    if angle>45: dx,dy=width/2,length/2+overlap; rot=angle-90
    else: dx,dy=length/2+overlap,width/2;rot=angle
    m.box((cx-dx,cy-dy,8-depth/2),(cx+dx,cy+dy,8+depth/2),mat,em,shade=not em,rotation={'origin':[q(cx),q(cy),8],'axis':'z','angle':rot})
def xz(m,A,B,y,width,height,mat,em=0):
    dx=B[0]-A[0];dz=B[1]-A[1];ln=math.hypot(dx,dz)
    cx=(A[0]+B[0])/2;cz=(A[1]+B[1])/2
    ang=(math.degrees(math.atan2(dz,dx))+90)%180-90
    if abs(ang)>45.01: rx,rz=width/2,ln/2+.055;rot=90-ang if ang>0 else -90-ang
    else: rx,rz=ln/2+.055,width/2;rot=-ang
    rot=round(rot/22.5)*22.5
    m.box((cx-rx,y-height/2,cz-rz),(cx+rx,y+height/2,cz+rz),mat,em,shade=not em,rotation={'origin':[q(cx),q(y),q(cz)],'axis':'y','angle':rot})
def cronus():
    m=Model('cronus_scythe');a=m.atlas
    for n,b,h,p in [('adamant','51465f','a99bb6','metal'),('back','292434','554763','metal'),('silver','8e8fa5','e3dded','metal'),('gold','b27b29','ffe49a','trim'),('darkgold','82521e','dcb35b','trim'),('engrave','493e58','f1c86b','meander'),('grip','30273e','74617f','grip'),('shaft','53445f','a497b3','metal')]:a.tile(n,b,h,p)
    for i in range(8):a.tile(f'fire{i}','ffb82c','fffbd1','glow',i*2)
    # Slender silhouette with a broad, clean planar crescent. Segments share deliberate bevels.
    x,y=-5.7,11.65
    for i,(ln,ang,w) in enumerate([(1.8,67.5,.28),(2.1,67.5,.55),(3.0,45,1.0),(3.2,45,1.18),(3.5,22.5,1.65),(4.2,22.5,2.0),(5.8,0,2.35)]):
        dep=.68+i*.095
        xy(m,x,y,ln,ang,w,dep,{'*':'adamant','up':'gold'},overlap=.17)
        xy(m,x,y,ln,ang,max(.16,w*.20),dep+.07,'silver',offset=-w*.42,overlap=.12)
        if i>0:xy(m,x,y,ln,ang,max(.10,w*.10),dep+.15,f'fire{i}',15,-w*.30,.06)
        if i>=3:xy(m,x,y,ln,ang,.14,dep+.08,'gold',offset=w*.40,overlap=.08)
        if i in (4,5,6):
            r=math.radians(ang);cx=x+ln*.52*math.cos(r);cy=y+ln*.52*math.sin(r)
            xy(m,cx-.45,cy,1.05,ang,.54,dep+.08,'engrave',offset=.12)
        x+=ln*math.cos(math.radians(ang));y+=ln*math.sin(math.radians(ang))
    cx=x-.85
    m.box((cx-.52,-6.0,7.52),(cx+.52,y-.30,8.48),{'*':'shaft','west':'back','east':'back'})
    m.box((cx-.32,.4,7.44),(cx+.32,y-.5,8.56),'back')
    for off in (-.24,.16):
        m.box((cx+off,-.2,7.40),(cx+off+.11,y-.73,7.45),'gold')
        m.box((cx+off,-.2,8.55),(cx+off+.11,y-.73,8.60),'gold')
    m.box((cx-.56,-5.65,7.40),(cx+.56,.15,8.60),'grip')
    for j,yy in enumerate((-5.8,.0,6.5,13.0,y-1.3)):
        m.box((cx-.65,yy,7.29),(cx+.65,yy+.36,8.71),'darkgold')
        m.box((cx-.55,yy+.09,7.24),(cx+.55,yy+.28,8.76),'gold')
        if j in (1,2,3):m.box((cx-.35,yy+.13,7.21),(cx+.35,yy+.23,8.79),f'fire{j}',15,shade=False)
    m.box((cx-.54,y-.75,7.29),(cx+.72,y+.48,8.71),'gold')
    m.box((cx-.30,y-.49,7.22),(cx+.48,y+.24,8.78),'engrave')
    for yy,h,w in [(-6.9,.36,.16),(-6.54,.37,.30),(-6.17,.33,.49)]:
        m.box((cx-w,yy,8-w),(cx+w,yy+h,8+w),'gold')
    m.save({'gui':disp([6,-18,-12],[1.5,-.5,0],.43),
            'firstperson_righthand':disp([3,-20,-12],[-1.4,3.9,1],.39),
            'firstperson_lefthand':disp([3,20,12],[1.4,3.9,1],.39),
            'thirdperson_righthand':disp([0,40,-10],[-.2,8.0,.9],.79),
            'thirdperson_lefthand':disp([0,-40,10],[.2,8.0,.9],.79),
            'ground':disp([0,0,0],[1.1,3.1,0],.33),'fixed':disp([0,12,0],[1.8,-.1,0],.45)})
    return m
def chaos():
    m=Model('chaos_orb');a=m.atlas
    for n,b,h in [('void','302043','7966a2'),('dark','3e2a58','9a74bc'),('violet','60417e','a37bc6'),('plate','775394','cba7f4'),('shard','462a65','986dc5')]:a.tile(n,b,h,'cosmos')
    for i in range(8):
        a.tile(f'crack{i}','3e2a58','ffd9ff','fissure',i*2)
        a.tile(f'halo{i}','9145d7','f2b8ff','glow',i*2)
        a.tile(f'thunder{i}','ffb52a','fff8c7','glow',i*2)
        a.tile(f'tide{i}','23b8d4','c5ffff','glow',i*2)
        a.tile(f'inferno{i}','f7503e','ffe39c','glow',i*2)
    # Broad octagonal bands: crystal, not a heap of pebbles. Use three disjoint blocks each.
    cx,cy,cz=8,8.25,8
    for j,(lo,hi,r) in enumerate([(-4.15,-3.12,2.05),(-3.12,-1.76,3.40),(-1.76,1.76,4.18),(1.76,3.12,3.40),(3.12,4.15,2.05)]):
        n=r*.62
        main='dark' if j in (1,2,3) else 'violet'
        m.box((cx-r,cy+lo,cz-n),(cx+r,cy+hi,cz+n),{'*':main,'up':'plate','down':'void'})
        for sign in (-1,1):
            z0,z1=sorted((cz+sign*n,cz+sign*r))
            m.box((cx-n,cy+lo+.002, z0),(cx+n,cy+hi-.002,z1),{'*':main,'up':'plate','down':'void'})
        # Flat diagonal corner panels hide the cross-shaped shoulders.
        for sx in (-1,1):
            for sz in (-1,1):
                xx=cx+sx*(r+n)/2;zz=cz+sz*(r+n)/2
                m.box((xx-(r-n)*.72,cy+lo+.016,zz-.16),(xx+(r-n)*.72,cy+hi-.016,zz+.16),'violet',rotation={'origin':[q(xx),q(cy),q(zz)],'axis':'y','angle':45*sx*sz})
        # A fullbright tear crosses the faces; broad violet-white pixels remain legible.
        for sign in (-1,1):
            z=cz+sign*(r+.03)
            m.box((cx-n,cy+lo+.04,z-.011),(cx+n,cy+hi-.04,z+.011),f'crack{j}',15,faces=('south',) if sign>0 else ('north',),shade=False)
            x=cx+sign*(r+.03)
            m.box((x-.011,cy+lo+.04,cz-n),(x+.011,cy+hi-.04,cz+n),f'crack{j}',15,faces=('east',) if sign>0 else ('west',),shade=False)
    def points(rad,phase=22.5):
        return [(8+rad*math.cos(math.radians(phase+45*i)),8+rad*math.sin(math.radians(phase+45*i))) for i in range(8)]
    ring=points(5.76)
    for j in range(8):xz(m,ring[j],ring[(j+1)%8],cy,.24,.20,f'halo{j}',15)
    arc=points(6.12)
    for kind,jj,h in [('thunder',(0,1),1.0),('tide',(3,4),.65),('inferno',(5,6),-.85)]:
        for j in jj:
            xz(m,arc[j],arc[(j+1)%8],cy+h,.40,.31,f'{kind}{j}',15)
        x,z=arc[jj[0]+1]
        m.box((x-.22,cy+h-.22,z-.22),(x+.22,cy+h+.62,z+.22),f'{kind}{jj[0]}',15,shade=False)
    for j,(x,y,z) in enumerate([(3.55,12.8,7.25),(11.9,12.8,10.6),(7.2,3.2,12.4)]):
        rot={'origin':[x,y,z],'axis':'z','angle':22.5 if j%2 else -22.5}
        m.box((x-.42,y-.68,z-.38),(x+.42,y+.68,z+.38),'shard',rotation=rot)
        m.box((x-.28,y+.68,z-.29),(x+.28,y+.93,z+.29),f'halo{j}',15,shade=False,rotation=rot)
    m.save({'gui':disp([18,-24,5],[0,0,0],.91),
           'firstperson_righthand':disp([11,-21,0],[-1.1,3.6,1],.55),
           'firstperson_lefthand':disp([11,21,0],[1.1,3.6,1],.55),
           'thirdperson_righthand':disp([18,-26,0],[0,3.75,1],.68),
           'thirdperson_lefthand':disp([18,26,0],[0,3.75,1],.68),
           'ground':disp([0,0,0],[0,2.3,0],.44),'fixed':disp([16,-18,0],[0,0,0],.86)})
    return m
# Orthographic rasterizer: only for local visual QA of the authored cuboids; real game renders are separate.
def preview(m):
    W,H=640,720;buf=bytearray([24,21,34,255]*(W*H))
    rot=math.radians(-22); pitch=math.radians(10)
    def proj(p):
        x,y,z=p
        xx=math.cos(rot)*x+math.sin(rot)*z;zz=-math.sin(rot)*x+math.cos(rot)*z
        yy=math.cos(pitch)*y-math.sin(pitch)*zz;depth=math.sin(pitch)*y+math.cos(pitch)*zz
        return xx,yy,depth
    def rotated(p,e,normal=False):
        rr=e.get('rotation')
        if not rr:return p
        o=(0,0,0) if normal else rr['origin']; x,y,z=(p[i]-o[i] for i in range(3))
        a=math.radians(rr['angle']); c=math.cos(a); s=math.sin(a)
        xyz=(x*c-y*s,x*s+y*c,z) if rr['axis']=='z' else (x*c+z*s,y,-x*s+z*c)
        return tuple(xyz[i]+o[i] for i in range(3))
    tex=m.atlas.frame(4)
    faces=[]; dirs={'north':(0,0,-1),'south':(0,0,1),'east':(1,0,0),'west':(-1,0,0),'up':(0,1,0),'down':(0,-1,0)}
    for e in m.elements:
        a,b=e['from'],e['to']; x,y,z=a;X,Y,Z=b
        vs={'north':[(x,y,z),(X,y,z),(X,Y,z),(x,Y,z)],'south':[(X,y,Z),(x,y,Z),(x,Y,Z),(X,Y,Z)],'west':[(x,y,Z),(x,y,z),(x,Y,z),(x,Y,Z)],'east':[(X,y,z),(X,y,Z),(X,Y,Z),(X,Y,z)],'up':[(x,Y,z),(X,Y,z),(X,Y,Z),(x,Y,Z)],'down':[(x,y,Z),(X,y,Z),(X,y,z),(x,y,z)]}
        for side,f in e['faces'].items():
            if proj(rotated(dirs[side],e,True))[2]<=0:continue
            p=[proj(rotated(v,e)) for v in vs[side]]; index=int(f['uv'][0])+16*int(f['uv'][1]);name=next(n for n,i in m.atlas.entries.items() if i==index);base,hot=m.atlas.palette[name]
            mult=1 if e.get('light_emission') else {'south':.96,'east':.66,'west':.73,'up':1.18,'down':.46,'north':.9}[side]
            colors=[]
            for py in range(8):
                row=[]
                for px in range(8):
                    u=(index%16)*8+px;v=(index//16)*8+py
                    off=(v*m.atlas.SZ+u)*4
                    row.append(tuple(max(0,min(255,int(k*mult))) for k in tex[off:off+3]))
                colors.append(row)
            faces.append((sum(v[2] for v in p)/4,p,colors))
    ps=[p for f in faces for p in f[1]];xmin=min(p[0] for p in ps);xmax=max(p[0] for p in ps);ymin=min(p[1] for p in ps);ymax=max(p[1] for p in ps)
    scale=min((W-85)/(xmax-xmin),(H-85)/(ymax-ymin));xc=(xmin+xmax)/2;yc=(ymin+ymax)/2
    def paint(poly,c):
        poly=[((x-xc)*scale+W/2,H/2-(y-yc)*scale) for x,y,_ in poly]
        for Y in range(max(0,int(min(y for x,y in poly))),min(H,int(max(y for x,y in poly))+2)):
            xs=[]
            for a,b in zip(poly,poly[1:]+poly[:1]):
                if (a[1]>Y+.5)!=(b[1]>Y+.5):xs.append(a[0]+(b[0]-a[0])*(Y+.5-a[1])/(b[1]-a[1]))
            if len(xs)<2:continue
            x0=max(0,int(min(xs)));x1=min(W,int(max(xs))+1)
            if x1>x0:buf[(Y*W+x0)*4:(Y*W+x1)*4]=bytes((*c,255))*(x1-x0)
    def point(p,u,v):
        return tuple((1-u)*(1-v)*p[0][j]+u*(1-v)*p[1][j]+u*v*p[2][j]+(1-u)*v*p[3][j] for j in range(3))
    for _,p,colors in sorted(faces,key=lambda f:f[0]):
        for y in range(8):
            for x in range(8):
                u=x/8;v=y/8;U=(x+1)/8;V=(y+1)/8
                paint([point(p,u,v),point(p,U,v),point(p,U,V),point(p,u,V)],colors[7-y][x])
    png(OUT/f'{m.kind}-native.png',W,H,buf)
if __name__=='__main__':
    for model in (cronus(),chaos()):preview(model)


