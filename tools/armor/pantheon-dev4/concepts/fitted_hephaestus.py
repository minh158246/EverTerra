"""Pantheon interlocking fit refinement, pelvis/leg/boot join; visual approval only."""
import numpy as np
import refined_hephaestus as O
from refined_hephaestus import G,COP,SH,B,D,F,M,CLOTH,SIL,_loft,_section
from refined_ares import meshstrip,ysection
from studio import color
from mastercraft_paint import Canvas
from PIL import Image,ImageDraw

BLACK='#25282F'; STEEL='#373C46'; SLATE='#4D5660'; BRONZE='#94714D'; GOLD='#C7A45C'; GOLD_SH='#836747'; NAVY='#293D53'; SILVER='#9DADB9'; WARM='#4B3033'

def build():
    m=O.build();m.name='Hephaestus / Interlocking Pantheon Forging'
    # Replace independent belt and slab-shaped ankle cuffs, preserve the authored thigh/knee geometry.
    m.faces=[f for f in m.faces if f.joint!='body' and 'cool silver boot transition' not in f.name and 'bronze lower seam' not in f.name]
    for f in m.faces:
        if 'liner' in f.name:continue
        p=f.v.copy();s=1 if f.joint=='leg_l' else -1
        # The hip starts just under the overlapping belt; narrow the outward bulge.
        blend=np.clip((p[:,1]+15.0)/2.80,0,1)
        local=s*p[:,0]-2.
        outer=np.maximum(local-1.85,0)
        p[:,0]-=s*outer*blend*.58
        p[:,1]+=blend*.32
        f.v=p
        n=np.cross(p[1]-p[0],p[2]-p[0]);l=np.linalg.norm(n)
        if l>1e-8:
            n/=l
            if np.dot(n,f.n)<0:n=-n
            f.n=n
    # Continuous, physically shaped band connects the bottom of Ares' abdominal lames
    # to pelvis in all directions. No open skin/cloth slot, no floating buckle.
    m.box('fitted pelvis textile substrate',(0,-11.04,0),(8.22,2.14,4.22),BLACK,.08)
    rings=[
      ysection(-10.02,4.08,-2.36,0,2.33,.03,.22),
      ysection(-10.48,4.22,-2.68,0,2.49,.06,.34),
      ysection(-10.76,4.25,-2.77,0,2.53,.06,.36),
      ysection(-11.28,4.27,-2.73,0,2.57,.06,.31),
      ysection(-11.88,4.17,-2.49,0,2.42,.04,.16)]
    mids=[STEEL,SLATE,STEEL,BLACK,BLACK,STEEL,SLATE,STEEL,BLACK,STEEL,SLATE,STEEL,STEEL,SLATE,STEEL,BLACK]
    meshstrip(m,'Interlocking full pelvis forging',rings,[BLACK,mids,mids,mids])
    # Cast narrow gold bevel follows the V shape and runs around the sides/back.
    r1,r2=np.array(rings[1]),np.array(rings[2])
    r1[:,[0,2]]*=1.007;r2[:,[0,2]]*=1.010
    meshstrip(m,'Continuous Olympian waist bevel',[r1.tolist(),r2.tolist()],[BRONZE],caps=False)
    r2,r3=np.array(rings[2]),np.array(rings[3])
    ra=r2*.86+r3*.14;ra[:,[0,2]]*=1.012
    rb=r2*.60+r3*.40;rb[:,[0,2]]*=1.012
    meshstrip(m,'Narrow bright edge of forged waist',[ra.tolist(),rb.tolist()],[GOLD_SH],caps=False)
    # Solid-shaped central anvil crest and small integrated hip wings that merge into thigh.
    m.panel('integral shield shaped forge clasp',[(-1.15,-10.57),(-.60,-10.71),(0,-10.91),(.60,-10.71),(1.15,-10.57),(1.04,-11.28),(.55,-11.68),(0,-12.08),(-.55,-11.68),(-1.04,-11.28)],
        pos=-2.87,depth=.24,material=BLACK,edge=GOLD_SH,bevel=.09)
    m.panel('raised anvil clasp',[(-.80,-10.93),(.80,-10.93),(.57,-11.13),(.22,-11.19),(.18,-11.44),(.56,-11.62),(.56,-11.72),(-.56,-11.72),(-.56,-11.62),(-.18,-11.44),(-.22,-11.19),(-.57,-11.13)],
        pos=-3.04,depth=.25,material=GOLD,edge=BRONZE,bevel=.055)
    for s,j in ((-1,'leg_r'),(1,'leg_l')):
        p=lambda pts:[(s*(2+x),y) for x,y in pts]
        # Separate leg-bound upper tassets tuck under the forged girdle:
        # outer bevel tapers in y and joins the existing thigh rather than gapping.
        _loft(m,j+' interlocking upper tasset transition',s,j,[
             (-11.74,_section(2.08,1.95,2.43,2.19,.10)),
             (-12.09,_section(2.30,1.95,2.60,2.27,.18)),
             (-12.66,_section(2.39,1.96,2.56,2.27,.20))],
              [BLACK,STEEL,SLATE,STEEL,BRONZE,BLACK,STEEL,BRONZE,STEEL,SLATE,STEEL,BLACK],SH)
        # Swept overlapping hip V-plate, shaped in three actual depths.
        pts=p([(-1.27,-11.83),(1.64,-11.71),(2.04,-12.06),(1.71,-12.65),(.72,-13.08),(-.42,-12.85)])
        m.panel(j+' contoured hip closure',pts,pos=-2.68,depth=.30,material=STEEL,edge=GOLD_SH,bevel=.12,joint=j)
        m.line(j+' hip cast metal edge',p([(-1.01,-12.23),(.19,-12.65),(.72,-12.83),(1.46,-12.48)]),pos=-2.75,width=.09,material=BRONZE,joint=j)
        # Tapered two-stage ankle coupling. Dark wind-blue recess and silver-gold
        # forged lip harmonize with Hermes without repainting the whole greave.
        _loft(m,j+' interlocking tapered ankle sleeve',s,j,[
             (-19.36,_section(2.13,1.95,2.25,2.12,.09)),
             (-19.68,_section(2.16,1.96,2.26,2.14,.08)),
             (-20.05,_section(2.11,1.96,2.18,2.13,.04)),
             (-20.23,_section(2.075,1.96,2.14,2.11,.02))],
             [NAVY,STEEL,SLATE,STEEL,BRONZE,NAVY,STEEL,BRONZE,STEEL,SLATE,STEEL,NAVY],SH)
        _loft(m,j+' slim silver cast ankle bevel',s,j,[
             (-19.89,_section(2.125,1.965,2.23,2.16,.055)),
             (-20.02,_section(2.13,1.965,2.23,2.16,.04)),
             (-20.12,_section(2.12,1.965,2.21,2.145,.03))],
             [GOLD_SH,SILVER,SILVER,SILVER,GOLD_SH,NAVY,SILVER,GOLD_SH,SILVER,SILVER,SILVER,NAVY],SH)
    return m

def paint(path):
    O.paint(path)
    c=Canvas(cy=-15.3);c.im=Image.open(path).convert('RGB');c.d=ImageDraw.Draw(c.im)
    for d in ('front','back'):
        c.rect(d,(-4.45,-9.95),(4.45,-12.87),128)
        for s in (-1,1):
            p=lambda pts:[(s*x,y) for x,y in pts]
            c.line(d,p([(.6,-11.02),(1.58,-10.82),(3.44,-10.59),(4.12,-10.58)]),(151,146,132),1)
            c.line(d,p([(.52,-11.51),(1.78,-11.48),(3.62,-11.18)]),(108,118,127),1)
            c.line(d,p([(1.27,-12.23),(2.13,-12.60),(3.46,-12.45)]),(150,145,128),1)
    for d in ('left','right'):
        c.rect(d,(-2.7,-10.00),(2.65,-12.78),128)
        c.line(d,[(-2.2,-10.72),(-.6,-10.71),(.75,-10.66),(2.35,-10.67)],(150,146,134),1)
    c.save(path)

