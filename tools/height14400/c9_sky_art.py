"""Original hand-directed pixel skies for C9. Pure stdlib, deterministic, transparent PNGs."""
from pathlib import Path
import math, random, struct, zlib
N=160
OUT=Path('src/c9/resources/assets/everterra_c9/textures/environment/celestial')
OUT.mkdir(parents=True,exist_ok=True)
PALETTES=[((29,10,14),(103,29,18),(231,93,34),(255,198,88)),((10,36,43),(26,83,89),(86,164,153),(191,245,216)),((45,91,149),(108,170,212),(241,207,112),(255,249,207)),((20,13,45),(76,32,123),(154,91,231),(211,199,255)),((35,83,128),(91,154,183),(171,225,238),(244,253,255)),((23,67,95),(48,136,145),(130,218,209),(244,252,220)),((110,54,13),(216,121,23),(255,201,72),(255,248,199)),((78,24,22),(163,55,30),(236,110,49),(255,196,99)),((60,28,71),(137,62,115),(225,133,183),(255,233,220)),((10,15,48),(48,57,123),(124,128,233),(249,220,156))]
def png(path, rows):
    def chunk(k,d):return struct.pack('>I',len(d))+k+d+struct.pack('>I',zlib.crc32(k+d)&0xffffffff)
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',N,N,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(b'\0'+bytes(row) for row in rows),9))+chunk(b'IEND',b''))
def clamp(v):return max(0,min(1,v))
def quant(v):return int(clamp(v)*255)
def tint(p,i):return p[min(3,max(0,int(i)))]
def sample(x,y,realm,atmos):
    p=PALETTES[realm]; r=math.hypot(x,y); a=math.atan2(y,x); z=math.sin(x*13+math.sin(y*9)*3)+math.sin(y*17-x*6)+.5*math.cos(x*31+y*21)
    if atmos:
        # Ten separate compositions. This is NOT a generic ribbon tinted ten ways.
        fade=clamp((1-abs(x))*5)*clamp((1-abs(y))*5)
        strength=0.;color=p[2]
        if realm==0:
            # Scattered volcanic fissures, scorched embers and drifting ash bands.
            for k in range(5):
                t=(x+.8)*(1.8+k*.4)+k*1.1
                yy=-.65+k*.29+.10*math.sin(t*4)+.04*math.sin(t*13)
                q=abs(y-yy); strength=max(strength,clamp((.09-q)*10)*clamp(.55+.45*math.sin(t*1.6+k)))
            color=p[1 if z<.1 else 2]
        elif realm==1:
            # Spirit-lantern constellations: independent tapering souls, not a celestial ring.
            for k,(cx,cy) in enumerate([(-.60,-.34),(.03,-.12),(.58,.25),(-.32,.52),(.40,-.61)]):
                u=x-cx;v=y-cy;head=math.hypot(u,v*1.25)
                tail=abs(u+.13*math.sin(v*8+k))*1.8
                a1=clamp((.105-head)*13);a2=clamp((.11-tail)*11)*clamp((.45-v)*3)*clamp(v*8) if v>0 else 0
                strength=max(strength,a1*.95,a2*.72)
            color=p[3] if strength>.7 else p[2]
        elif realm==2:
            # Ordinary mortal sky; barely visible upper atmospheric iridescence, no magic wheel.
            strength=clamp((.065-abs(r-.76))*10)*clamp((-.15-y)*1.1)*.12;color=p[3]
        elif realm==3:
            # End Taixu: fractured starfield and diagonal space tears, no spiral galaxy.
            v=y-.50*x
            for k,t in enumerate([-.43,-.05,.38]):
                seam=abs(v-t-.045*math.sin(x*15+k*3)-.025*math.sin(x*33))
                cut=clamp((.032-seam)*32)*clamp((.9-abs(x+.13*k))*4)
                haze=clamp((.14-seam)*6)*clamp((.85-abs(x))*3)*.35
                strength=max(strength,cut*.86,haze)
            color=p[3] if strength>.6 else p[2]
        elif realm==4:
            # Kunlun: long continuous folded aurora curtains, with vertical green/ice columns.
            front=-.1+.19*math.sin(x*2.9+.8)+.04*math.sin(x*11)
            h=front-y; folds=.55+.45*math.sin(x*28+math.sin(x*7)*2)**2
            if -.05<h<.51:
                strength=clamp((h+.05)*16)*clamp((.51-h)*2.4)*folds
                color=(110,228,181) if h>.26 else (183,241,252)
            edge=clamp((.034-abs(h))*26)*.57
            if edge>strength:strength=edge;color=(182,252,231)
        elif realm==5:
            # Penglai: carved eastern sea-cloud scrolls, scalloped billows spaced along broad bands.
            for k,cy in enumerate([-.43,.19,.62]):
                edge=cy+.055*math.sin(x*5+k)+.075*abs(math.sin((x+.20*k)*13))
                depth=edge-y
                if 0<depth<.20:
                    crest=clamp((.04-depth)*23);body=clamp((.20-depth)*4.8)*.35
                    strength=max(strength,crest*.76,body)
            color=(217,249,238) if strength>.45 else (116,191,191)
        elif realm==6:
            # Olympus: a radiant gilded crown of narrow sunbeams, distinct from all others.
            strength=clamp((.91-r)*2)*clamp((.18-abs(math.sin(a*12)))*5)*.62
            color=p[3]
        elif realm==7:
            # Shanhai wilderness: amber meteors and dry wind filaments, not another aurora.
            for cx,cy,l in [(-.62,-.38,.36),(.13,-.51,.43),(.47,.20,.31),(-.12,.36,.30)]:
                u=x-cx;v=y-cy;t=(u+v)*.707;d=abs(u-v)*.707
                if -l<t<.03:
                    strength=max(strength,clamp((.030-d)*33)*clamp((t+l)/l)*.82)
                strength=max(strength,clamp((.042-math.hypot(u,v))*24))
            color=p[3] if strength>.66 else p[2]
        elif realm==8:
            # Spirit Forest: isolated five-petal celestial blossoms and drifting petals, no ribbon.
            for k,(cx,cy,rp) in enumerate([(-.56,-.30,.13),(.02,-.48,.105),(.51,-.16,.17),(-.24,.31,.10),(.43,.50,.12)]):
                u=x-cx;v=y-cy;rr=math.hypot(u,v);ang=math.atan2(v,u)+k*.46
                flower=rp*(.64+.36*math.cos(ang*5))
                bloom=clamp((flower-rr)*30)*.72
                if rr<rp*.24:bloom=.9
                strength=max(strength,bloom)
            color=p[3] if strength>.8 else p[2]
        else:
            # Crown alone owns a deep three-arm galaxy, layered blue and lavender dust/starlight.
            arms=abs(math.sin(a*3+r*8.9));cloud=clamp((.94-r)*2.3)*clamp((.38-arms)*3.2)
            core=clamp((.20-r)*5)*.62
            strength=max(cloud*(.45+.55*clamp((z+3)/5)),core)
            color=(245,223,184) if r<.14 else ((156,158,243) if z>.1 else (84,112,218))
        strength*=fade
        if strength<.025:return (0,0,0,0)
        return (*color,quant(strength*(.48 if realm==2 else .76)))
    # Main world-specific heavenly body. Pixel clustered craters/relief, hard rim, custom rings and emission.
    R=[.53,.58,.61,.47,.54,.55,.57,.58,.56,.47][realm]
    face=r<R; v=0; alpha=0; rgb=p[0]; rim=abs(r-R)
    if face:
        lx=-.55*x-.35*y; n=clamp(.43+lx*.60+z*.09)
        crater=math.sin(x*18+y*11)*math.cos(y*19-x*7)
        if realm==0:
            cracks=abs(math.sin(10*x+4*math.sin(y*7)+2*math.sin(y*17)))
            idx=3 if cracks<.12 else (2 if cracks<.30 else int(n*2))
        elif realm==1:
            idx=min(3,int(n*3.2)+(1 if abs(math.sin(r*24+a*5))<.10 else 0))
        elif realm==2:idx=2+int(n>.53)
        elif realm==3:
            crack=abs(math.sin(x*10+3*math.sin(y*8)+2*math.sin(x*17)))
            idx=3 if crack<.09 else 1 if crater<.35 else 0
        elif realm==9:
            bands=math.sin(y*21+3*math.sin(x*6)+.8*z);idx=max(0,min(3,int(n*3+bands*.75)))
        elif realm==4:idx=2+int(n>.48 and crater>-.3)
        elif realm==5:idx=3 if n>.52 else 2 if n>.23 else 1
        elif realm==6:idx=2+int(n>.33)
        elif realm==7:idx=max(0,min(3,int(n*3+crater*.55)))
        else:idx=max(1,min(3,int(n*3+math.sin(x*12-y*13)*.45)))
        rgb=p[idx];alpha=255
        if rim<.025:rgb=p[3];alpha=255
    # Distinct outer halo geometry. No opaque background.
    if realm==9:
        u=x*.93+y*.37;w=-x*.37+y*.93;rr=math.sqrt(u*u+(w/0.32)**2)
        if .57<rr<.91 and (not face or w>0):
            f=(rr-.57)/.34;rgb=p[1+int((math.sin(f*32)>-.2))+int(f>.6)];alpha=205 if int(f*25)%4 else 100
    if realm in (0,6,7):
        rays=(.5+.5*math.cos(a*(11 if realm==0 else 16 if realm==6 else 7)))**5
        if r>=R and r<R+.06+.24*rays:
            rgb=p[2 if r-R>.035 else 3];alpha=quant(clamp((R+.06+.24*rays-r)*8)*.82)
    if realm==4:
        # Hexagonal glacial prism spokes rather than a circle.
        hexr=max(abs(x),abs(.5*x+.866*y),abs(.5*x-.866*y))
        if abs(hexr-.65)<.014:rgb=p[3];alpha=160
        if R<r<.83 and abs(math.sin(a*3))<.055:rgb=p[2];alpha=180
    if realm==8 and face:
        # Crescent blossom-moon: dark inner cutaway, no ring around it.
        if math.hypot(x-.19,y+.04)<R*.91:rgb=p[0];alpha=55
    if realm==1 and face:
        # Soul moon: deep faceted inner hollow and pale left crescent.
        if math.hypot(x+.15,y-.03)<R*.72:rgb=p[0];alpha=130
    if realm==5 and R<r<R+.06:
        rgb=p[3];alpha=quant(clamp((R+.06-r)*13)*.35)
    if alpha==0 and R<r<R+.10:rgb=p[2];alpha=quant((1-(r-R)/.10)*.23)
    return (*rgb,alpha)
for i in range(10):
    for atmos in (False,True):
        rows=[]
        for y in range(N):
            row=[]
            for x in range(N):row.extend(sample((x+.5-N/2)/(N/2),(y+.5-N/2)/(N/2),i,atmos))
            rows.append(row)
        png(OUT/f'c9_{"atmos" if atmos else "body"}_{i}.png',rows)
print('20 distinct original pixel celestial sprites')

# Taixu: animated, branching tears through a dark stellar interior, plus a distinct distant star-dust layer.
# Atlas animation updates pixels on GPU; no per-frame texture creation.
import json
T=192
FRAMES=16
RNG=random.Random(731108)
# Long asymmetric forks, each anchored in 2D, not a repetitive sine wave.
paths=[([(-.94,-.49),(-.73,-.39),(-.56,-.23),(-.37,-.28),(-.15,-.06),(.09,-.15),(.25,.03),(.51,.08),(.74,.26),(.96,.20)],.100),([(-.15,-.06),(-.22,.13),(-.10,.28),(-.16,.45),(.06,.58),(.09,.78)],.049),([(.51,.08),(.57,-.12),(.76,-.30),(.70,-.50),(.93,-.69)],.045),([(-.56,-.23),(-.66,-.02),(-.85,.12),(-.91,.37)],.038),([(.25,.03),(.39,.29),(.29,.42),(.45,.66)],.038)]
# 2D nearest segment field, generated once per pixel, with separate interior/rim and fork index.
def seg_dist(x,y,a,b):
    vx=b[0]-a[0];vy=b[1]-a[1];u=clamp(((x-a[0])*vx+(y-a[1])*vy)/(vx*vx+vy*vy));return math.hypot(x-a[0]-u*vx,y-a[1]-u*vy),u
field=[]
for j in range(T):
    for i in range(T):
        x=(i+.5-T/2)/(T/2);y=(j+.5-T/2)/(T/2)
        score=100.;dist=1.;width=0.;branch=0;along=0
        for k,(pts,w) in enumerate(paths):
            for n,(a,b) in enumerate(zip(pts,pts[1:])):
                d,u=seg_dist(x,y,a,b);ww=w*(.60+.40*math.sin(math.pi*(n+u)/(len(pts)-1)))*(.84+.16*math.sin(n*7+u*5+k));q=d/ww
                if q<score:score=q;dist=d;width=ww;branch=k;along=n+u
        field.append((x,y,score,branch,along))
dust=[]
for k in range(95):dust.append((RNG.uniform(-.90,.90),RNG.uniform(-.9,.9),RNG.uniform(.003,.017),RNG.uniform(.2,1)))
def pack(path,w,h,rows):
    def chunk(k,d):return struct.pack('>I',len(d))+k+d+struct.pack('>I',zlib.crc32(k+d)&0xffffffff)
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(b'\0'+bytes(row) for row in rows),9))+chunk(b'IEND',b''))
rows=[]
for f in range(FRAMES):
    phase=2*math.pi*f/FRAMES
    for j in range(T):
        row=[]
        for i in range(T):
            x,y,q,branch,along=field[j*T+i];fade=clamp((1-abs(x))*8)*clamp((1-abs(y))*8)
            widthpulse=1+.12*math.sin(phase+along*1.17+branch*.8)+.05*math.sin(phase*2-along*3)
            d=q/widthpulse;rgb=(0,0,0);alpha=0
            if d<.70:
                # Deep indigo, moving inner dust and small blue light-clusters.
                grain=.5+.5*math.sin(x*35+y*21-phase*2+2*math.sin(y*17+phase))
                blue=.5+.5*math.cos(x*18-y*28+phase+along*.9)
                star=(math.sin((x+.07*math.sin(phase))*137)+math.sin((y+.08*math.cos(phase))*113))>1.91
                rgb=(8+int(grain*26),5+int(blue*19),24+int(blue*58));alpha=quant(.84*fade)
                if star:rgb=(183,211,255);alpha=quant(.90*fade)
                elif d>.49:rgb=(45+int(grain*30),21+int(blue*27),100+int(grain*60));alpha=quant(.89*fade)
            elif d<1.08:
                h=.5+.5*math.sin(phase*2-along*3+branch);rim=clamp((1.08-d)*4.8)
                rgb=(110+int(90*h),83+int(124*h),220+int(35*h));alpha=quant((.5+.47*rim)*fade)
            elif d<1.85:
                rgb=(75,35,165);alpha=quant(clamp((1.85-d)*.44)*fade)
            # independent detached splinters drifting outside the tear, few pixels each
            if 1.22<d<3.5 and (math.sin(x*57-y*33+phase*2)+math.cos(x*33+y*63-phase))>1.80:
                rgb=(162,153,248);alpha=max(alpha,quant(.46*fade))
            row.extend((*rgb,alpha))
        rows.append(row)
pack(OUT/'c9_atmos_3.png',T,T*FRAMES,rows)
(OUT/'c9_atmos_3.png.mcmeta').write_text(json.dumps({'animation':{'frametime':3,'width':T,'height':T,'interpolate':True,'frames':list(range(FRAMES))}},separators=(',',':')),encoding='utf8')
rows=[]
for j in range(T):
    row=[]
    for i in range(T):
        x=(i+.5-T/2)/(T/2);y=(j+.5-T/2)/(T/2);fade=clamp((1-abs(x))*5)*clamp((1-abs(y))*5)
        cloud=clamp((.17-abs(y+.34*x+.08*math.sin(x*8)))*4)*(.35+.65*clamp((math.sin(x*18+y*9)+math.cos(y*26))/2+.5))
        rgb=(81,48,132);alpha=quant(cloud*.32*fade)
        for cx,cy,r0,b in dust:
            d=math.hypot(x-cx,y-cy)
            if d<r0:rgb=(155+int(b*80),147+int(b*83),250);alpha=max(alpha,quant(b*fade))
        row.extend((*rgb,alpha))
    rows.append(row)
pack(OUT/'c9_taixu_dust.png',T,T,rows)
print('Taixu: 16 native animated frames and independent drifting dust')
