"""Original structural Crown of Divine Wisdom. Static visual concepts only.
Forged 3D lofts, not the previous planar helmet or spear-blade wing geometry."""
from studio import Model,color,normalize
from mastercraft_paint import Canvas
from math import sin,cos,pi
import numpy as np

GOLD='#CDB17C'
GLINT='#E5CFA1'
GOLDSH='#8E7048'
PEARL='#DCE0DB'
SILVER='#AEBBC7'
SHADOW='#74889D'
NAVY='#24374F'

def face(m,name,p,mat,n,j='head'):
    m._poly3(name,[np.asarray(a,float) for a in p],mat,j,np.asarray(n,float))
def panel(m,name,pts,plane,pos,mat,depth=.19,edge=SHADOW,bevel=.06,j='head'):
    m.panel(name,pts,plane=plane,pos=pos,material=mat,depth=depth,edge=edge,bevel=bevel,joint=j)
def line(m,name,pts,plane,pos,mat=GOLD,width=.10,j='head'):
    m.line(name,pts,plane=plane,pos=pos,material=mat,width=width,depth=.04,joint=j)
def mir(p,s):return [(s*x,y)for x,y in p] if s>0 else [(s*x,y)for x,y in p[::-1]]

def loft(m,name,rings,materials,j='head'):
    """Loft full 3-D perimeter rings. Shaped silhouette, not square overlay."""
    n=len(rings[0])
    for q,(a,b) in enumerate(zip(rings,rings[1:])):
        mat=materials[q]
        for i in range(n):
            k=(i+1)%n
            # radial normal from the section plane
            norm=np.mean([a[i],a[k],b[i],b[k]],axis=0)
            norm[1]=max(.07,(b[i][1]-a[i][1])*.13)
            face(m,name+' band '+str(q)+' facet '+str(i),[a[i],a[k],b[k],b[i]],mat,norm,j)
    m.parts.append((name,j))

def ring(scale,y,offset=0,ys=None,front=0):
    # Full square-head corner coverage below Y8.1, then rapidly taper into curving crown vault.
    pts=[(0,-4.53-front),(1.88,-4.53-front),(3.45,-4.38),(4.22,-4.18),
         (4.49,-2.67),(4.53,0),(4.43,2.62),(4.22,4.18),(2.50,4.49),(0,4.53),
         (-2.50,4.49),(-4.22,4.18),(-4.43,2.62),(-4.53,0),(-4.49,-2.67),(-4.22,-4.18),(-3.45,-4.38),(-1.88,-4.53-front)]
    return [(x*scale,y if ys is None else ys[i],z*scale+offset) for i,(x,z) in enumerate(pts)]

def _vault(m):
    lower_y=[5.55,5.57,5.48,5.15,4.64,3.84,2.06,.70,.53,.45,.53,.70,2.06,3.84,4.64,5.15,5.48,5.57]
    lower=ring(.972,0,ys=lower_y,front=.04)
    # Physical ridge below the brow widens into side temple shell; crown starts behind open face.
    girdle=ring(1.0,6.92,ys=[6.71,6.88,7.04,7.12,7.22,7.31,7.17,7.06,6.98,6.98,6.98,7.06,7.17,7.31,7.22,7.12,7.04,6.88],front=.07)
    shoulder=ring(.995,8.1)
    arc1=ring(.88,8.49,.08)
    arc2=ring(.67,9.00,.22)
    arc3=ring(.39,9.36,.32)
    loft(m,'crown fitted vaulted protective shell',[lower,girdle,shoulder,arc1,arc2,arc3],[PEARL,SILVER,PEARL,SILVER,PEARL])
    apex=(0,9.56,.35)
    for i in range(len(arc3)):
        j=(i+1)%len(arc3)
        face(m,'central raised sculpted dome',[arc3[i],arc3[j],apex],PEARL,(0,1,0))
    # Low cast center keystone follows the vault, not a brush or mohawk.
    # Six sculpted stations create a fitted, broad relief with a raised silver core.
    ks=[(-3.05,8.82,.35,.13),(-2.0,9.16,.50,.24),(-.86,9.40,.63,.28),(.44,9.51,.65,.25),(1.65,9.30,.51,.22),(2.98,8.92,.30,.12)]
    secs=[]
    for z,y,w,h in ks:
        secs.append([(-w,y,z),(-w*.72,y+h*.66,z),(-w*.37,y+h,z),(w*.37,y+h,z),(w*.72,y+h*.66,z),(w,y,z)])
    for i,(a,b) in enumerate(zip(secs,secs[1:])):
        for k in range(5):
            face(m,'low sculpted vault keystone',[a[k],a[k+1],b[k+1],b[k]], [GOLD,SILVER,PEARL,SILVER,GOLD][k],(-1 if k<2 else 1 if k>2 else 0,.65,0))
    face(m,'keystone front fitting',secs[0],GOLD,(0,0,-1));face(m,'keystone rear fitting',secs[-1],GOLDSH,(0,0,1))
    # Raised physical satin-metal line at the roof shoulder, slim and fitted.
    # Narrow rear liner: the upper shell already covers the complete back.
    panel(m,'articulated nape midnight liner',[(-4.22,.06),(-4.28,3.83),(4.28,3.83),(4.22,.06)],'back',4.42,NAVY,.23,NAVY,.04)
    for s in (-1,1):
        side='left' if s<0 else 'right'
        panel(m,'side nape fitted liner '+str(s),[(.56,.05),(.56,4.1),(4.20,4.1),(4.20,.05)],side,4.38*s,NAVY,.22,NAVY,.05)
    # Physical gold forehead-arch ridge, connects owl brow to temple root.
    for s in (-1,1):
        pts=[(.28,7.31,-4.76),(1.55,7.55,-4.68),(2.94,7.75,-4.43),(4.17,7.79,-3.91),(4.39,7.39,-3.71),
             (3.13,7.16,-4.40),(1.63,7.06,-4.74),(.28,6.95,-4.79)]
        _solid(m,'cast forehead crown bronze ridge '+str(s),[(s*x,y,z) for x,y,z in pts],GOLD,GOLDSH,.22,(s*.3,.02,-1))

def _solid(m,name,verts,mat,edge,depth,n,j='head'):
    """Rounded physical relief. Convex fan top rises off ring with broad bevel planes."""
    v=np.asarray(verts,float);n=normalize(np.asarray(n,float));c=v.mean(0)
    inner=v*.79+c*.21+n*.10;back=v-n*depth
    center=c+n*.19
    for i in range(len(v)):
        k=(i+1)%len(v)
        face(m,name+' curved face',[center,inner[i],inner[k]],mat,n,j)
        face(m,name+' bevel',[inner[i],inner[k],v[k],v[i]],edge,n,j)
        out=(v[i]+v[k])/2-c
        face(m,name+' depth',[v[i],v[k],back[k],back[i]],edge,out,j)
        face(m,name+' rear',[c-n*depth,back[k],back[i]],mat,-n,j)
    m.parts.append((name,j))

def _brow(m):
    # Sculpted continuous brow resembling an owl wing folding over the forehead.
    # Sapphire and ivory relief visibly projects forward; whole face remains open.
    for s in (-1,1):
        pts=[(.30,6.32,-4.81),(.94,7.03,-4.89),(1.88,7.58,-4.73),(3.01,7.85,-4.45),(4.3,8.02,-3.68),
             (4.52,7.35,-3.63),(3.80,6.39,-4.13),(2.58,5.92,-4.57),(1.29,5.93,-4.80)]
        _solid(m,'forged owl brow structure '+str(s),[(s*x,y,z)for x,y,z in pts],GOLD,GOLDSH,.33,(s*.23,.04,-1))
        q=[(.57,6.43,-5.00),(1.25,6.99,-5.03),(2.22,7.40,-4.84),(3.43,7.56,-4.56),(3.88,7.34,-4.32),
           (3.27,6.79,-4.64),(2.26,6.39,-4.88),(1.30,6.24,-5.0)]
        _solid(m,'carved midnight owl eye recess '+str(s),[(s*x,y,z)for x,y,z in q],NAVY,GOLDSH,.12,(s*.23,.04,-1))
        q2=[(.78,6.57,-5.12),(1.45,6.93,-5.07),(2.28,7.22,-4.95),(3.31,7.38,-4.65),
            (3.17,7.03,-4.77),(2.18,6.80,-5.0),(1.29,6.50,-5.1)]
        _solid(m,'rounded ivory owlish brow feather '+str(s),[(s*x,y,z)for x,y,z in q2],PEARL,GOLD,.12,(s*.26,.09,-1))
    # Compact sapphire eye in gem-cut casing. Big enough to read, but no cheap gem cluster.
    pts=[(-.76,6.51,-5.02),(-.45,7.11,-4.91),(0,7.59,-4.82),(.45,7.11,-4.91),(.76,6.51,-5.02),(0,5.96,-5.04)]
    _solid(m,'central forged wisdom crown setting',pts,PEARL,GOLD,.24,(0,0,-1))
    ring=[(-.52,6.61,-5.27),(-.29,6.94,-5.25),(0,7.10,-5.24),(.29,6.94,-5.25),(.52,6.61,-5.27),(.29,6.31,-5.25),(0,6.18,-5.24),(-.29,6.31,-5.25)]
    c=(0,6.64,-5.56)
    colors=['#86C4F3','#A5DFFF','#4589D2','#2C65AE','#24528E','#3277BC','#4C9BDB','#77C3F3']
    for i in range(8):face(m,'sapphire faceted wisdom eye',[c,ring[i],ring[(i+1)%8]],colors[i],(0,0,-1))
    for i in range(8):
        r=ring[i];r2=ring[(i+1)%8]
        rr=(r[0]*1.16,6.64+(r[1]-6.64)*1.16,r[2]+.10);rr2=(r2[0]*1.16,6.64+(r2[1]-6.64)*1.16,r2[2]+.10)
        face(m,'sapphire champagne gold bezel',[r,r2,rr2,rr],GOLD,(0,0,-1))

def feather(m,name,points,width,thickness,normal,mat,j):
    """Curved plump metal feather, 4 true transverse lofts with 8-facet section.
    Each overlaps the following pinion as a solid; not a thin pointy plate."""
    p=[np.asarray(x,float) for x in points];n=normalize(np.asarray(normal,float))
    widths=[.65,1.0,.92,.31];depths=[.75,1.0,.83,.20]
    rings=[]
    for i,c in enumerate(p):
        axis=normalize(p[min(i+1,3)]-p[max(i-1,0)])
        across=normalize(np.cross(n,axis));norm=normalize(np.cross(axis,across))
        ring=[]
        for a in range(8):
            th=a*pi/4
            ring.append(c+across*width*widths[i]*cos(th)+norm*thickness*depths[i]*sin(th))
        rings.append(ring)
    for i,(a,b) in enumerate(zip(rings,rings[1:])):
        for k in range(8):
            q=(k+1)%8;nu=np.mean([a[k],a[q]],axis=0)-p[i]
            # Top faces satin silver, gold side edges and broad darker undersides.
            material=mat if k in (0,1,2,3,5,6) else GOLD if k in (4,7) else GOLDSH
            face(m,name+' sculpted feather loft',[a[k],a[q],b[q],b[k]],material,nu,j)
    face(m,name+' feather root',rings[0],GOLDSH,p[0]-p[1],j)
    tipcenter=p[-1]+normalize(p[-1]-p[-2])*.10
    for k in range(8):face(m,name+' rounded tapered feather tip',[rings[-1][k],rings[-1][(k+1)%8],tipcenter],mat,p[-1]-p[-2],j)
    # Recessed seam following curved spine implemented as actual narrow facet on crown-side upper surface.
    p2=[x+n*thickness*.92 for x in p]
    for i in range(2):
        ax=normalize(p2[i+1]-p2[i]);side=normalize(np.cross(n,ax))*.028
        face(m,name+' etched quill',[p2[i]-side,p2[i]+side,p2[i+1]+side,p2[i+1]-side],GOLDSH,n,j)
    m.parts.append((name,j))

def _wings(m,s):
    j='wing_'+str(s)
    # Curved root connects the shell-to-wing into one cast anatomical owl temple mass.
    boss=[(3.59,6.20,-4.24),(4.21,7.45,-3.76),(4.69,8.45,-2.57),(5.05,8.53,-1.12),
          (4.91,7.12,-.53),(4.37,6.32,-1.56),(4.08,5.87,-3.08)]
    _solid(m,'solid shaped owl temple wing root '+str(s),[(s*x,y,z) for x,y,z in boss],GOLD,GOLDSH,.49,(s*.70,.10,-.7))
    n=(s*.67,.06,-.73)
    def f(name,a,b,c,d,w,h,mat):
        feather(m,name+' '+str(s),[(s*(x+.26*max(0,(y-7.25)/4)),y,z)for x,y,z in (a,b,c,d)],w,h,n,mat,j)
    # Long outer primaries, each with its own curved cross-sections. Tips are staggered
    # back/outward and curve down gently; not three giant spear blades.
    prim=[
      ((4.10,7.25,-3.48),(4.44,8.46,-3.08),(4.79,9.61,-2.40),(5.05,10.73,-1.63),.43,.15),
      ((4.31,7.42,-3.12),(4.74,8.71,-2.50),(5.22,9.89,-1.55),(5.55,11.15,-.65),.47,.18),
      ((4.51,7.57,-2.69),(5.07,8.91,-1.75),(5.65,10.04,-.61),(5.98,11.39,.39),.48,.18),
      ((4.65,7.52,-2.18),(5.24,8.71,-1.02),(5.87,9.73,.35),(6.20,10.97,1.19),.47,.17),
      ((4.77,7.40,-1.64),(5.36,8.48,-.22),(5.86,9.41,1.07),(6.12,10.28,2.05),.45,.16),
      ((4.82,7.23,-1.05),(5.35,8.12,.40),(5.79,8.91,1.76),(5.92,9.53,2.92),.42,.15),
      ((4.74,7.07,-.51),(5.17,7.70,.84),(5.50,8.31,2.19),(5.55,8.82,3.30),.39,.145)]
    for i,(a,b,c,d,w,h) in enumerate(prim):
        f('outer individually forged primary feather '+str(i),a,b,c,d,w*1.24,h*1.30,PEARL if i in (0,2,4,6) else SILVER)
    # Shorter individually rounded secondary row overlapping the roots of the primaries.
    sec=[
      ((4.05,6.48,-3.88),(4.42,7.23,-3.58),(4.76,8.15,-3.08),(4.91,9.02,-2.56)),
      ((4.31,6.60,-3.39),(4.77,7.31,-2.97),(5.12,8.26,-2.23),(5.24,9.04,-1.52)),
      ((4.53,6.64,-2.91),(4.94,7.41,-2.39),(5.37,8.22,-1.50),(5.52,8.92,-.52)),
      ((4.65,6.57,-2.40),(5.12,7.32,-1.76),(5.51,8.04,-.72),(5.62,8.61,.27)),
      ((4.72,6.42,-1.91),(5.10,7.06,-1.02),(5.48,7.67,.05),(5.52,8.10,1.07)),
      ((4.68,6.24,-1.36),(5.00,6.83,-.46),(5.25,7.36,.64),(5.31,7.76,1.69))]
    for i,p in enumerate(sec):f('overlap secondary pinion '+str(i),*p,.43,.19,GOLD if i%2==0 else PEARL)
    # Three compact covert feathers hugging the hinge, create a layered feather wing
    # root without bolted-on crests or large plates.
    cov=[((4.06,6.20,-3.77),(4.37,6.77,-3.54),(4.58,7.26,-3.17),(4.63,7.70,-2.79)),
         ((4.26,6.07,-3.12),(4.60,6.61,-2.72),(4.83,7.09,-2.26),(4.91,7.43,-1.77)),
         ((4.45,5.95,-2.53),(4.71,6.42,-2.04),(4.95,6.90,-1.46),(5.02,7.18,-.95))]
    for i,p in enumerate(cov):f('compact owl wing covert '+str(i),*p,.35,.18,PEARL if i%2==0 else GOLD)
    # Short curved contour feathers descend onto the actual temple shell, completing the owl wing root.
    tails=[((4.38,6.16,-1.46),(4.63,6.10,-.55),(4.66,5.86,.59),(4.54,5.45,1.57)),
           ((4.38,5.84,-.80),(4.53,5.67,.15),(4.58,5.45,1.22),(4.48,5.05,2.33)),
           ((4.35,5.43,.04),(4.54,5.22,.94),(4.54,4.99,1.86),(4.43,4.56,2.89))]
    for i,p in enumerate(tails):f('fitted lower temple contour feather '+str(i),*p,.30,.125,SILVER if i%2==0 else PEARL)

def _ear_guard(m,s):
    # Integrated lower temple protection bridges the sculpted wing root and cheek hinge.
    q=[(4.34,5.43,-3.27),(4.55,5.65,-2.0),(4.66,5.13,-.53),(4.59,4.42,.62),(4.53,3.23,1.50),
       (4.44,2.39,.60),(4.47,2.68,-.38),(4.56,3.48,-1.27),(4.54,4.06,-2.41)]
    _solid(m,'fitted lower temple curved ear guard '+str(s),[(s*x,y,z)for x,y,z in q],SILVER,SILVER,.25,(s*.88,.02,-.3))
    p=[(4.59,5.12,-2.03),(4.67,4.89,-.83),(4.62,4.18,.14),(4.54,3.58,.70),(4.57,3.83,-.25),(4.64,4.50,-1.24)]
    _solid(m,'lower temple inset satin feather crest '+str(s),[(s*x,y,z)for x,y,z in p],PEARL,GOLD,.11,(s*.95,.06,-.2))
    # Short gold metallic crown band connecting shoulder brow to ear plate.
    p=[(4.44,6.86,-3.20),(4.61,7.08,-1.96),(4.61,7.19,-.82),(4.50,7.20,.36),
       (4.49,6.94,.27),(4.57,6.94,-.87),(4.59,6.86,-1.96),(4.45,6.65,-3.14)]
    _solid(m,'warm anatomical temple crown band '+str(s),[(s*x,y,z)for x,y,z in p],GOLD,GOLDSH,.12,(s,.04,0))

def _cheek(m,s):
    # True swept cheek shell: interior stays away from regular eye rectangle and curves inward beneath eyes.
    pts=[(3.70,5.70,-4.68),(4.11,5.50,-4.53),(4.60,4.71,-3.81),(4.54,3.40,-3.70),
         (4.22,2.23,-4.11),(3.49,1.20,-4.47),(2.99,1.53,-4.53),
         (3.16,2.44,-4.66),(3.58,3.17,-4.70),(3.86,4.47,-4.68)]
    _solid(m,'curved articulated forged cheek shield '+str(s),[(s*x,y,z)for x,y,z in pts],PEARL,GOLD,.27,(s*.45,0,-1),'cheek_'+str(s))
    # Connecting small rounded hinge volume, mechanically attached to temple.
    q=[(3.76,5.52,-4.61),(4.49,5.85,-4.17),(4.72,5.47,-3.65),(4.44,4.96,-3.88),(4.03,5.01,-4.52)]
    _solid(m,'sculpted cheek hinge '+str(s),[(s*x,y,z)for x,y,z in q],SILVER,GOLDSH,.19,(s*.58,0,-1),'cheek_'+str(s))
    for i,(x,y) in enumerate([(4.00,4.54),(3.91,3.95),(3.74,3.36),(3.45,2.58)]):
        line(m,'cheek feather engraved path '+str(s)+str(i),mir([(x-.08,y),(x+.12,y-.13),(x-.02,y-.30)],s),'front',-4.87,GOLDSH,.065,'cheek_'+str(s))

def _nape(m):
    # Curved segmented rear lames as actual half-shell bands around the back and sides.
    for i,(y,scale) in enumerate([(3.08,1.0),(1.94,.96),(.81,.92)]):
        pts1=[(-4.53,y+.63,.67),(-4.53,y+.54,2.43),(-4.34,y+.52,4.26),
              (-2.45*scale,y+.56,4.61),(0,y+.57,4.72),(2.45*scale,y+.56,4.61),(4.34,y+.52,4.26),
              (4.53,y+.54,2.43),(4.53,y+.63,.67)]
        pts2=[(x*.995,yy-.90,z+.14) for x,yy,z in pts1]
        # Fill with true curved facets and beveled lower rim.
        for k in range(len(pts1)-1):
            a,b=pts1[k],pts1[k+1];c,d=pts2[k+1],pts2[k]
            n=(a[0]+b[0],0,a[2]+b[2])
            face(m,'curved rear nape lame '+str(i),[a,b,c,d],SILVER if i%2 else PEARL,n)
            a2=(d[0]*.99,d[1]+.12,d[2]-.025);b2=(c[0]*.99,c[1]+.12,c[2]-.025)
            face(m,'nape curved rolled gold rim',[a2,b2,c,d],GOLD,n)
    for s in (-1,1):
        # Occipital feather carving is a flowing linked relief rather than a pair of shields.
        p1=[(.30,7.25,4.51),(.82,6.95,4.55),(1.56,6.25,4.53),(2.68,5.30,4.46)]
        p2=[(.28,6.62,4.53),(.82,6.32,4.57),(1.53,5.72,4.55),(2.50,4.90,4.48)]
        p3=[(.19,5.89,4.55),(.66,5.61,4.59),(1.28,5.14,4.56),(2.02,4.54,4.50)]
        for j,p in enumerate([p1,p2,p3]):
            feather(m,'occipital curved feather relief '+str(s)+str(j),[(s*x,y,z)for x,y,z in p],.23,.095,(s*.18,0,1),SILVER if j%2 else PEARL,'head')
    line(m,'central rear peened curved spine',[(0,7.62),(0,6.14),(0,4.20)],'back',4.73,GOLD,.118)

def build():
    m=Model('Crown of Divine Wisdom / Celestial Owl Vault')
    _vault(m);_brow(m)
    for s in (-1,1):_ear_guard(m,s);_wings(m,s);_cheek(m,s)
    _nape(m)
    return m

def paint(path):
    c=Canvas(cy=4.8)
    # Face brow and dome: subdued satin metal pixels following forged contours.
    c.poly('front',[(-4.35,8.14),(-2.72,8.57),(0,8.95),(2.72,8.57),(4.35,8.14),(4.35,7.78),(2.72,8.12),(0,8.45),(-2.72,8.12),(-4.35,7.78)],(108,119,130))
    c.line('front',[(-4.1,8.2),(-2.63,8.5),(0,8.83),(2.63,8.5),(4.1,8.2)],(150,153,149),1)
    for s in (-1,1):
        p=lambda x:[(s*a,b) for a,b in x]
        c.line('front',p([(.82,6.56),(1.45,6.96),(2.32,7.22),(3.21,7.37)]),(156,153,137),2)
        c.line('front',p([(.66,6.32),(1.50,6.24),(2.62,6.55),(3.48,6.96),(3.93,7.37)]),(104,111,122),1)
        c.poly('front',p([(4.15,5.42),(3.84,4.65),(3.65,3.45),(3.37,2.74),(3.11,1.62),(3.39,1.50),(3.74,2.54),(4.04,3.56),(4.29,4.72)]),(111,120,129))
        c.line('front',p([(4.06,5.28),(3.93,4.56),(3.75,3.51),(3.44,2.73),(3.24,1.77)]),(151,153,145),1)
        for x,y in [(4.00,4.54),(3.91,3.95),(3.74,3.36),(3.45,2.58)]:
            c.line('front',p([(x-.08,y),(x+.10,y-.13),(x-.02,y-.30)]),99,1)
        # Directional feather strand shading in front projection, aligned with layered real feather lofts.
        for x,y,tx,ty in [(4.24,7.54,5.04,10.73),(4.48,7.71,5.55,11.16),(4.67,7.83,5.98,11.39),(4.88,7.64,6.2,10.97),(5.03,7.57,6.12,10.28)]:
            c.line('front',p([(x,y),((x+tx)/2,(y+ty)/2),(tx,ty-.12)]),(108,117,123),1)
            c.line('front',p([(x+.13,y+.1),((x+tx)/2+.14,(y+ty)/2),(tx+.10,ty-.18)]),(150,151,143),1)
    for d in ('left','right'):
        c.poly(d,[(-4.22,8.2),(-2.71,8.59),(0,8.95),(2.71,8.59),(4.22,8.2),(4.22,7.82),(2.71,8.17),(0,8.52),(-2.71,8.17),(-4.22,7.82)],(110,119,130))
        c.line(d,[(-4.1,8.08),(-2.78,8.39),(0,8.69),(2.78,8.39),(4.1,8.08)],(150,152,148),1)
        for z,y,tz,ty in [(-3.48,7.25,-1.63,10.73),(-3.12,7.42,-.65,11.15),(-2.69,7.57,.39,11.39),(-2.18,7.52,1.19,10.97),(-1.64,7.4,2.05,10.28),(-1.05,7.23,2.92,9.53),(-.51,7.07,3.30,8.82)]:
            c.line(d,[(z,y),((z+tz)/2,(y+ty)/2),(tz,ty-.10)],(113,121,128),1)
            c.line(d,[(z+.13,y+.12),((z+tz)/2+.13,(y+ty)/2+.1),(tz+.12,ty-.17)],(143,146,141),1)
        for y in [3.08,1.94,.81]:
            c.poly(d,[(.75,y+.50),(4.14,y+.48),(4.14,y+.22),(.75,y+.22)],(109,117,126))
            c.line(d,[(.83,y-.26),(3.98,y-.24)],(151,148,134),1)
    c.poly('back',[(-4.18,8.15),(-2.71,8.57),(0,8.91),(2.71,8.57),(4.18,8.15),(4.18,7.80),(2.71,8.11),(0,8.42),(-2.71,8.11),(-4.18,7.80)],(113,120,128))
    for s in (-1,1):
        p=lambda x:[(s*a,b)for a,b in x]
        c.line('back',p([(.51,6.87),(1.27,6.47),(1.84,5.77),(2.71,5.04)]),(151,149,136),1)
        c.line('back',p([(.44,6.64),(1.15,6.25),(1.70,5.61),(2.52,4.99)]),(106,115,124),1)
        for y in (3.08,1.94,.81):c.line('back',p([(.42,y+.48),(2.55,y+.47),(3.93,y+.42)]),(106,114,125),2)
    for i in range(7):
        x=-2.57+i*.83;y=2.15
        c.line('back',[(x,y+.16),(x+.48,y+.16),(x+.48,y-.13),(x+.13,y-.13),(x+.13,y+.015),(x+.31,y+.015)],101,1)
    c.save(path)
