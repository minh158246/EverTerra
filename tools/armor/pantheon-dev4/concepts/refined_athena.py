"""Refined structural Athena: gold open olive coronet, sapphire, full fitted vault,
radially swept nape protections. Static approval only; no game integration."""
from structural_athena import (_wings,_cheek,_ear_guard,ring,loft,face,panel,line,mir,feather)
import structural_athena as S
from studio import Model,color,normalize
from mastercraft_paint import Canvas
from PIL import Image,ImageDraw
import numpy as np
from math import radians,sin,cos

GOLD='#C7A45C'
LIGHT='#D3B684'
SHADOW='#8B7048'
SILVER='#B9C5CF'
PEARL='#DBDFDD'
DARK='#263A51'
BLUEGRAY='#8293A5'

def _forged(m,name,verts,mat,edge,depth,n,joint='head',bevel=.1):
    v=np.asarray(verts,float);n=normalize(np.asarray(n,float));c=v.mean(0)
    top=v*(1-bevel)+c*bevel+n*.055;back=v-n*depth
    crest=c+n*.13
    for i in range(len(v)):
        j=(i+1)%len(v)
        face(m,name+' formed face',[crest,top[i],top[j]],mat,n,joint)
        face(m,name+' soft bevel',[top[i],top[j],v[j],v[i]],edge,n,joint)
        face(m,name+' physical thickness',[v[i],v[j],back[j],back[i]],edge,(v[i]+v[j])/2-c,joint)
        face(m,name+' rear surface',[c-n*depth,back[j],back[i]],mat,-n,joint)
    m.parts.append((name,joint))

def _vault(m):
    # Full skull vault, tighter transition of width and curvature, reduced visible square edge.
    lower_y=[5.55,5.57,5.48,5.15,4.64,3.84,2.06,.70,.53,.45,.53,.70,2.06,3.84,4.64,5.15,5.48,5.57]
    lower=ring(.972,0,ys=lower_y,front=.04)
    girdle=ring(1.0,6.92,ys=[6.71,6.88,7.04,7.12,7.22,7.31,7.17,7.06,6.98,6.98,6.98,7.06,7.17,7.31,7.22,7.12,7.04,6.88],front=.07)
    shoulder=ring(.995,8.08)
    arc1=ring(.92,8.39,.06)
    arc2=ring(.76,8.83,.18)
    arc3=ring(.53,9.20,.31)
    arc4=ring(.28,9.53,.39)
    loft(m,'rounded crown actual forged vault',[lower,girdle,shoulder,arc1,arc2,arc3,arc4],[PEARL,SILVER,PEARL,SILVER,PEARL,SILVER])
    apex=(0,9.70,.42)
    for i in range(len(arc4)):
        j=(i+1)%len(arc4)
        face(m,'rounded apex cap',[arc4[i],arc4[j],apex],PEARL,(0,1,0))
    # Low arched crown keystone with subtly engraved trim, physically follows the vault.
    sections=[]
    for z,y,w,h in [(-2.98,8.95,.24,.09),(-2.00,9.31,.39,.14),(-.84,9.59,.49,.18),(.45,9.69,.52,.15),(1.62,9.45,.40,.12),(2.94,9.02,.23,.09)]:
        sections.append([(-w,y,z),(-w*.50,y+h,z),(w*.50,y+h,z),(w,y,z)])
    for a,b in zip(sections,sections[1:]):
        for k in range(3):
            face(m,'forged crown central seam',[a[k],a[k+1],b[k+1],b[k]],[GOLD,SILVER,GOLD][k],(-1 if k==0 else 1 if k==2 else 0,.8,0))
    face(m,'central seam forward fitting',sections[0],GOLD,(0,0,-1))
    face(m,'central seam rear fitting',sections[-1],SHADOW,(0,0,1))
    panel(m,'fitted full back protective liner',[(-4.24,.05),(-4.28,3.90),(4.28,3.90),(4.24,.05)],'back',4.42,DARK,.23,DARK,.04)
    for s in (-1,1):
        side='left' if s<0 else 'right'
        panel(m,'side lower nape lining '+str(s),[(.56,.05),(.56,4.1),(4.20,4.1),(4.20,.05)],side,4.38*s,DARK,.22,DARK,.045)
        # Curved narrow crown structural shoulder, branches are integral to this ridge.
        p=[(.22,7.10,-4.74),(1.42,7.35,-4.74),(2.71,7.77,-4.46),(3.86,8.02,-4.01),(4.35,7.96,-3.43),
           (4.39,7.54,-3.46),(3.63,7.49,-4.06),(2.55,7.17,-4.50),(1.42,6.94,-4.72),(.22,6.83,-4.77)]
        _forged(m,'sculpted crown supporting rim '+str(s),[(s*x,y,z)for x,y,z in p],PEARL,GOLD,.22,(s*.31,.10,-1),bevel=.12)

def _olive_leaf(m,s,x,y,z,L,angle):
    # Olive leaves are actual narrow forged convex volumes with midridge.
    a=radians(angle)
    def at(u,v):
        xx=x+u*cos(a)-v*sin(a); yy=y+u*sin(a)+v*cos(a)
        return (s*xx,yy,z+.15*(u/L))
    pts=[at(0,0),at(.24*L,.19),at(.60*L,.19),at(L,0),at(.61*L,-.17),at(.24*L,-.15)]
    _forged(m,'sculpted golden olive leaf '+str(s),pts,LIGHT,GOLD,.11,(s*.18,.06,-1),bevel=.13)
    a0=at(.16*L,0);b0=at(.72*L,0);n=np.array((s*.16,.07,-1));q0=np.array(a0)+n*.08;q1=np.array(b0)+n*.08
    # Fine central leaf ridge, kept flush with the plump forged leaf volume.
    side=np.array((0,.032,0))
    face(m,'olive leaf subtle raised central vein',[q0-side,q0+side,q1+side,q1-side],GOLD,n)

def _crown(m):
    # Open sculptural gold olive diadem. No dark eye holes or paired enclosed ovals:
    # individual leaves follow an open, asymmetric-curved branch that joins the temple.
    for s in (-1,1):
        pts=[(.40,6.42,-4.96),(1.12,6.48,-4.95),(1.79,6.72,-4.91),(2.48,7.10,-4.76),(3.18,7.61,-4.47),(4.16,8.02,-3.82),
             (4.30,7.62,-3.74),(3.44,7.34,-4.28),(2.64,6.85,-4.63),(1.86,6.48,-4.85),(1.11,6.20,-4.92),(.40,6.18,-4.96)]
        _forged(m,'interconnected solid olive branch crown '+str(s),[(s*x,y,z)for x,y,z in pts],GOLD,SHADOW,.26,(s*.25,.08,-1),bevel=.14)
        for x,y,z,L,a in [(1.01,6.53,-5.05,.81,63),(1.69,6.73,-5.00,.89,64),
                           (2.36,7.06,-4.88,.90,57),(3.02,7.54,-4.61,.88,50)]:
            _olive_leaf(m,s,x,y,z,L,a)
            # Lower branch leaves remain shorter, alternating and spaced instead of forming a solid band.
            if x<3.0:_olive_leaf(m,s,x+.18,y-.09,z,.58,-22)
        _olive_leaf(m,s,3.63,7.81,-4.27,.64,34)
        # Fine navy inner ribbon follows the central branch, a recess shadow not an eye socket.
        p=[(.73,6.21,-5.0),(1.45,6.32,-4.99),(2.10,6.57,-4.91),(2.82,6.95,-4.73),(3.60,7.43,-4.40),
           (3.42,7.31,-4.46),(2.73,6.81,-4.78),(2.08,6.43,-4.94),(1.43,6.16,-4.98),(.73,6.08,-5.0)]
        _forged(m,'branch channel inlay '+str(s),[(s*x,y,z)for x,y,z in p],DARK,GOLD,.08,(s*.25,.06,-1),bevel=.11)
    # Same iconic sapphire as structural Athena, now seated in a leaf-shaped solid crown.
    pts=[(-.76,6.51,-5.02),(-.45,7.11,-4.91),(0,7.59,-4.82),(.45,7.11,-4.91),(.76,6.51,-5.02),(0,5.96,-5.04)]
    _forged(m,'sapphire wisdom crown leaf support',pts,PEARL,GOLD,.24,(0,0,-1),bevel=.12)
    r=[(-.52,6.61,-5.27),(-.29,6.94,-5.25),(0,7.10,-5.24),(.29,6.94,-5.25),(.52,6.61,-5.27),(.29,6.31,-5.25),(0,6.18,-5.24),(-.29,6.31,-5.25)]
    c=(0,6.64,-5.56)
    cols=['#86C4F3','#A5DFFF','#4589D2','#2C65AE','#24528E','#3277BC','#4C9BDB','#77C3F3']
    for i in range(8):
        k=(i+1)%8;face(m,'sapphire faceted Eye',[c,r[i],r[k]],cols[i],(0,0,-1))
        a,b=r[i],r[k];aa=(a[0]*1.16,6.64+(a[1]-6.64)*1.16,a[2]+.10);bb=(b[0]*1.16,6.64+(b[1]-6.64)*1.16,b[2]+.10)
        face(m,'champagne gold narrow sapphire bezel',[a,b,bb,aa],GOLD,(0,0,-1))

def _nape(m):
    # Single curved central shield plus overlapping radiating protective scales.
    # Every shell segment changes angle and depth, avoiding old horizontal shutter lames.
    cpts=[(-.72,4.42,4.60),(.72,4.42,4.60),(1.06,3.30,4.73),(.88,2.29,4.85),
          (0,1.91,4.92),(-.88,2.29,4.85),(-1.06,3.30,4.73)]
    _forged(m,'formed central rear owl feather guard',cpts,PEARL,GOLD,.28,(0,.05,1),bevel=.10)
    for s in (-1,1):
        # upper and lower offset curved panels spread around the neck toward adjacent temple.
        p1=[(.72,4.14,4.62),(1.91,4.00,4.63),(3.20,3.72,4.45),(4.31,3.43,3.97),(4.56,3.18,2.87),
            (4.48,2.44,2.70),(3.79,2.16,4.03),(2.47,2.37,4.64),(1.39,2.91,4.90)]
        p2=[(.95,2.79,4.93),(2.12,2.52,4.85),(3.32,2.19,4.63),(4.30,1.83,4.16),(4.54,1.52,2.92),
            (4.43,.91,2.72),(3.77,.65,4.05),(2.43,.88,4.65),(1.08,1.26,4.97)]
        p3=[(.58,1.97,4.95),(.94,1.56,4.97),(1.41,.93,4.83),(1.14,.35,4.86),
            (0,.18,4.98),(-.28,.55,4.96),(-.35,1.27,4.96)]
        _forged(m,'radiating upper neck lamella '+str(s),[(s*x,y,z)for x,y,z in p1],SILVER,BLUEGRAY,.29,(s*.53,.03,1),bevel=.095)
        _forged(m,'radiating lower neck lamella '+str(s),[(s*x,y,z)for x,y,z in p2],PEARL,GOLD,.27,(s*.50,.03,1),bevel=.10)
        _forged(m,'central tapered neck feather tail '+str(s),[(s*x,y,z)for x,y,z in p3],SILVER,BLUEGRAY,.24,(s*.24,.04,1),bevel=.085)
        # Deeply curved side guard overlaps rear scales instead of leaving exposed square liner.
        p4=[(4.53,3.77,.80),(4.68,3.66,2.06),(4.63,3.43,3.49),(4.52,2.77,4.16),(4.61,2.05,3.83),(4.73,2.28,2.58),(4.62,2.72,1.26)]
        p5=[(4.57,2.51,1.05),(4.69,2.30,2.42),(4.64,1.99,3.66),(4.49,1.30,4.17),(4.56,.60,3.80),(4.66,.83,2.54),(4.60,1.32,1.68)]
        _forged(m,'side sweeping protective scale '+str(s),[(s*x,y,z)for x,y,z in p4],SILVER,GOLD,.24,(s,0,.18),bevel=.095)
        _forged(m,'side lower pointed overlapping guard '+str(s),[(s*x,y,z)for x,y,z in p5],PEARL,BLUEGRAY,.24,(s,0,.18),bevel=.11)
        # Slender vertical outer guard covers each outer nape corner, following curved shell.
        p6=[(3.39,3.90,4.57),(4.11,3.74,4.53),(4.43,3.13,4.24),(4.39,1.48,4.36),(4.08,.60,4.54),(3.48,.91,4.73),(3.27,2.07,4.75)]
        _forged(m,'curved outer rear neck guard '+str(s),[(s*x,y,z)for x,y,z in p6],SILVER,BLUEGRAY,.21,(s*.35,0,1),bevel=.095)
        # True feather relief on occiput, flowing toward neck rather than two badges.
        paths=[[(.26,7.25,4.48),(.74,6.93,4.55),(1.54,6.29,4.54),(2.66,5.37,4.47)],
               [(.24,6.58,4.51),(.81,6.26,4.58),(1.51,5.72,4.56),(2.42,4.91,4.50)],
               [(.19,5.87,4.54),(.67,5.57,4.60),(1.27,5.15,4.56),(2.00,4.55,4.51)]]
        for i,p in enumerate(paths):
            feather(m,'forged occipital rounded owl feather '+str(s)+str(i),[(s*x,y,z)for x,y,z in p],.24,.13,(s*.18,0,1),PEARL if i%2==0 else SILVER,'head')
        # Fine central vein on the nape segments, selective Greek border.
        line(m,'rear feather seam '+str(s),mir([(.87,3.57),(1.61,3.37),(2.38,3.06),(3.03,2.79)],s),'back',4.99,GOLD,.09)
        line(m,'rear lower feather seam '+str(s),mir([(1.18,2.14),(1.95,1.86),(2.54,1.55)],s),'back',5.03,SHADOW,.08)
    line(m,'central narrow occipital quill spine',[(0,7.63),(0,6.05),(0,4.53)],'back',4.73,GOLD,.12)
    line(m,'central leaf engraved spine',[(0,4.15),(0,3.33),(0,2.48)],'back',5.07,SHADOW,.095)

def build():
    m=Model('Athena / Refined Celestial Olive Crown')
    _vault(m);_crown(m)
    for s in (-1,1):_ear_guard(m,s);_wings(m,s);_cheek(m,s)
    _nape(m)
    # Harmonize inherited feather/cheek gold tones to the shared collection champagne gold.
    remap={'#CDB17C':GOLD,'#E5CFA1':LIGHT,'#8E7048':SHADOW}
    for f in m.faces:
        if str(f.mat).upper() in remap:
            f.mat=remap[str(f.mat).upper()];f.rgb=color(f.mat)
    return m

def paint(path):
    # Start with the proven feather atlas, repaint the new crown and nape areas only.
    S.paint(path)
    c=Canvas(cy=4.8);c.im=Image.open(path).convert('RGB');c.d=ImageDraw.Draw(c.im)
    c.rect('front',(-4.41,8.54),(4.41,5.50),128)
    c.poly('front',[(-4.39,8.40),(-2.72,8.83),(0,9.13),(2.72,8.83),(4.39,8.40),(4.35,8.02),(2.72,8.42),(0,8.72),(-2.72,8.42),(-4.35,8.02)],(111,121,131))
    c.line('front',[(-3.94,8.13),(-2.82,8.46),(0,8.89),(2.82,8.46),(3.94,8.13)],(150,153,149),1)
    for s in (-1,1):
        p=lambda x:[(s*a,b)for a,b in x]
        c.line('front',p([(.52,6.30),(1.16,6.41),(1.93,6.65),(2.57,7.00),(3.22,7.50),(4.06,7.87)]),(112,116,118),1)
        c.line('front',p([(1.00,6.57),(1.19,6.98),(1.78,6.79),(1.97,7.28),(2.43,7.11),(2.73,7.57),(3.11,7.64),(3.41,8.10)]),(151,151,139),1)
        c.line('front',p([(.83,5.94),(1.4,5.93),(2.21,6.15),(3.04,6.45)]),(117,126,134),1)
    c.rect('back',(-4.5,4.38),(4.5,.02),128)
    for s in (-1,1):
        p=lambda x:[(s*a,b)for a,b in x]
        c.poly('back',p([(.82,4.09),(1.96,3.90),(3.52,3.48),(4.24,3.20),(3.94,2.96),(2.61,3.26),(1.14,3.86)]),(111,120,130))
        c.line('back',p([(1.12,3.81),(1.87,3.60),(2.60,3.34),(3.57,3.02),(4.09,2.82)]),(148,150,141),1)
        c.poly('back',p([(.95,2.74),(2.13,2.48),(3.34,2.16),(4.28,1.80),(4.08,1.63),(3.3,1.86),(2.05,2.19),(1.12,2.46)]),(111,119,128))
        c.line('back',p([(1.17,2.33),(1.96,2.10),(2.75,1.87),(3.45,1.6)]),(150,151,141),1)
        for y,x in [(1.70,1.47),(1.42,1.86),(1.17,2.23)]:
            c.line('back',p([(x,y),(x+.22,y+.05),(x+.24,y-.19),(x+.11,y-.22)]),105,1)
    c.line('back',[(0,4.19),(-.10,3.71),(0,3.31),(.10,2.95),(0,2.46)],(106,116,127),1)
    for d in ('left','right'):
        # remove old horizontal shutter shadows on low nape, replace with curved scale seams
        c.rect(d,(.42,3.70),(4.46,.02),128)
        c.line(d,[(1.14,3.68),(2.44,3.29),(3.51,2.85),(4.31,2.69)],(109,117,125),2)
        c.line(d,[(1.49,3.52),(2.54,3.16),(3.52,2.73),(4.22,2.55)],(151,151,143),1)
        c.line(d,[(1.31,2.52),(2.48,2.14),(3.58,1.64),(4.31,1.55)],(109,117,125),2)
        c.line(d,[(1.52,2.34),(2.52,1.98),(3.63,1.5),(4.23,1.36)],(150,150,142),1)
    c.save(path)
