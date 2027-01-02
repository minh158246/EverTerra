"""Ares, structural redesign – one original volumetric sculpt.
All armor geometry is constructed as multi-axis faceted sections. No existing
Ares design assets or models are imported. Offline approval concept only.
"""
from studio import Model
from mastercraft_paint import Canvas
import numpy as np
from math import sin,cos,pi

STEEL='#292D35'; STEEL_M='#383D46'; STEEL_H='#4F535A'
SHADOW='#1A1E27'; BLACK='#171B23'; DARK='#12141B'; BRONZE='#66533D'
GOLD='#C7A45C'; GOLD_H='#D3B684'; GOLD_M='#AD8A50'; GOLD_SH='#5D4937'
EMBER='#8B3334'; RED='#712B39'; RED_D='#3B1A25'; FAB='#2B2530'
SILVER='#999D9F'; AMBER='#B37437'

def poly(m,name,p,mat,j='body',n=None):
    m._poly3(name,p,mat,j,n)

def mirror(pts,s):
    return [(s*x,y)for x,y in pts]

def front(m,name,pts,mat,z=-2.75,depth=.10,j='body',edge=None):
    m.panel(name,pts,'front',z,depth,mat,edge or mat,.035,j)

def back(m,name,pts,mat,z=2.75,depth=.10,j='body',edge=None):
    m.panel(name,pts,'back',z,depth,mat,edge or mat,.035,j)

def meshstrip(m,name,rings,colors,j='body',axis='y',caps=True):
    """Closed authored sectioned volumes; each section has independent
    coordinates and each face set different material if appropriate."""
    N=len(rings[0])
    ax={'x':0,'y':1,'z':2}[axis]
    for k,(a,b) in enumerate(zip(rings[:-1],rings[1:])):
        center=np.array(a+b).mean(0)
        for i in range(N):
            p=np.array([a[i],a[(i+1)%N],b[(i+1)%N],b[i]])
            n=p.mean(0)-center
            n[ax]*=.12
            c=colors[k] if isinstance(colors[k],str) else colors[k][i]
            poly(m,name,p,c,j,n)
    if caps:
        for i,ra in enumerate([rings[0],rings[-1]]):
            v=np.zeros(3);v[ax]=(-1 if (ra[0][ax]<rings[len(rings)-1-i][0][ax]) else 1)
            c=colors[0 if i==0 else -1]
            poly(m,name,ra,c if isinstance(c,str) else c[0],j,v)
    m.parts.append((name,j))

def ysection(y,w,frontz,p,zback,bump=0,drop=0):
    """16-point chest cross section; pairs of pectoral ridges, narrow sternum,
    oblique rib faces, and scapular/spine depth. Front is negative z."""
    return [(w,y,-1.28),(w*.82,y,frontz*.79),(w*.52,y-drop*.40,frontz),
            (w*.23,y-drop*.82,frontz+.20),(0,y-drop,frontz+.12),
            (-w*.23,y-drop*.82,frontz+.20),(-w*.52,y-drop*.40,frontz),
            (-w*.82,y,frontz*.79),(-w,y,-1.28),(-w,y,1.35),
            (-w*.70,y,zback*.91),(-w*.33,y,zback),(0,y,zback+bump),
            (w*.33,y,zback),(w*.70,y,zback*.91),(w,y,1.35)]

def facet(m,name,outline,backdepth,apex,mat,j='body'):
    """Raised angular convex relief, attached base rim; material facets are hand chosen."""
    for i,p in enumerate(outline):
        q=outline[(i+1)%len(outline)]
        m._tri(name,[(p[0],p[1],backdepth),(q[0],q[1],backdepth),apex],mat[i%len(mat)]if isinstance(mat,(tuple,list))else mat,j,[0,0,-1])
    m.parts.append((name,j))

def shoulder_profile(s,x,y0,y1,zf,zb,cham=.2,crease=0):
    """12-profile along X, not stacked Y rings. The profile envelopes
    and physically bends a broad blade around shoulder from front to back."""
    d=y1-y0;c=min(d*.22,cham);mid=(zf+zb)*.5;inset=min(.45,(zb-zf)*.28);bead=min(.035,(zb-zf)*.06)
    points=[(y1-c*.7,zf),(y1,zf+inset),(y1+crease,mid),(y1,zb-inset),
        (y1-c*.7,zb),(y0+c*.8,zb),(y0,zb-inset),(y0-.06,mid),
        (y0,zf+inset),(y0+c*.8,zf),(y0+c,zf-bead),(y1-c,zf-bead)]
    return [(s*x,y,z)for y,z in points]

def blade(m,name,s,j,profiles,materials):
    rings=[shoulder_profile(s,*p) for p in profiles]
    meshstrip(m,name,rings,materials,j,'x')
    return rings

def shoulder_armor(m):
    for s,j,side in ((-1,'arm_r','left'),(1,'arm_l','right')):
        # Hidden dark arm top liner is necessary to cover vanilla rectangle,
        # but geometry silhouette comes entirely from x-axial blade volumes.
        m.box('flex_dark_arm_sleeve',(s*6,-4.05,0),(4.14,12.10,4.14),FAB,.055,joint=j)
        m.box('woven_wrist_underwrap',(s*6,-9.56,0),(4.19,1.03,4.19),RED_D,.055,joint=j)
        m.box('dark_under_cap',(s*6,1.16,0),(4.17,1.89,4.16),BLACK,.10,joint=j)
        # Three curved profile sets; each forms a broad beveled outer tip,
        # one gently upturned high blade, second outward sweep, third pointed low.
        upper=[(4.10,.34,1.98,-2.17,2.17,.26,.035),
               (5.12,-.38,2.35,-2.43,2.45,.42,.12),
               (6.49,-.77,2.57,-2.76,2.75,.56,.19),
               (7.88,-.66,2.33,-2.96,2.82,.58,.16),
               (9.06,.19,2.55,-2.26,2.12,.49,.12),
               (10.48,2.20,3.12,-.27,.22,.18,.035)]
        # Steel surfaces organized by curvature, not by horizontal rectangles.
        upper_rings=blade(m,'primary_swept_war_blade',s,j,upper,
              [[STEEL,STEEL_M,STEEL_M,STEEL,STEEL,SHADOW,BLACK,BLACK,SHADOW,STEEL,STEEL,STEEL_M],
               [STEEL,STEEL_M,STEEL_H,STEEL_M,STEEL,SHADOW,BLACK,BLACK,SHADOW,STEEL,STEEL_M,STEEL],
               [STEEL_M,STEEL_H,STEEL_M,STEEL,STEEL,SHADOW,BLACK,BLACK,BLACK,STEEL,STEEL_M,STEEL],
               [STEEL,STEEL_M,STEEL,STEEL,SHADOW,BLACK,BLACK,BLACK,SHADOW,STEEL_M,STEEL,STEEL],
               [STEEL,STEEL_M,STEEL_M,STEEL,SHADOW,BLACK,BLACK,BLACK,SHADOW,STEEL_M,STEEL,STEEL]])
        # Actual thick edge reinforcement follows the swept tip (local profile).
        # Warm bevel on front face only, no gold outlining whole shoulder.
        poly(m,'upper_cast_edge',
             [(s*4.23,.46,-2.19),(s*5.13,-.23,-2.47),(s*6.49,-.61,-2.81),
              (s*7.88,-.45,-3.00),(s*9.06,.37,-2.29),(s*10.48,2.25,-.29),
              (s*9.06,.21,-2.29),(s*7.88,-.62,-3.01),(s*6.49,-.76,-2.80),
              (s*5.14,-.40,-2.46),(s*4.23,.31,-2.19)],
              GOLD_M,j,[0,0,-1])
        middle=[(4.09,-1.55,.64,-2.10,2.10,.25,.01),
                (5.22,-2.35,.30,-2.37,2.39,.43,.06),
                (6.60,-2.70,-.14,-2.64,2.66,.48,.12),
                (7.91,-2.47,-.18,-2.81,2.80,.50,.11),
                (8.92,-1.46,.48,-2.17,2.06,.38,.08),
                (9.85,-.32,1.29,-.24,.20,.18,.02)]
        middle_rings=blade(m,'middle_sweeping_crimson_underblade',s,j,middle,
            [[SHADOW,STEEL,STEEL,STEEL,SHADOW,BLACK,BLACK,SHADOW,BLACK,SHADOW,STEEL,STEEL],
             [STEEL,STEEL,STEEL_M,STEEL,SHADOW,BLACK,BLACK,BLACK,BLACK,RED_D,RED,RED_D],
             [STEEL,STEEL_M,STEEL,STEEL,SHADOW,BLACK,BLACK,BLACK,SHADOW,RED_D,RED,RED_D],
             [STEEL,STEEL,STEEL,STEEL,SHADOW,BLACK,BLACK,BLACK,RED_D,RED_D,RED_D,STEEL],
             [STEEL_M,STEEL,STEEL,STEEL,SHADOW,BLACK,BLACK,BLACK,SHADOW,STEEL,STEEL,STEEL]])
        poly(m,'mid_blade_hardened_bevel',
             [(s*4.16,-1.38,-2.14),(s*5.22,-2.12,-2.40),(s*6.60,-2.46,-2.69),
              (s*7.91,-2.23,-2.85),(s*8.92,-1.28,-2.20),(s*9.85,-.27,-.25),
              (s*8.92,-1.42,-2.20),(s*7.91,-2.42,-2.85),(s*6.60,-2.65,-2.69),
              (s*5.22,-2.31,-2.40),(s*4.16,-1.53,-2.14)],
              BRONZE,j,[0,0,-1])
        lower=[(4.18,-3.67,-1.05,-2.13,2.13,.24,.02),
               (5.24,-4.18,-1.51,-2.35,2.38,.40,.06),
               (6.55,-4.29,-1.78,-2.53,2.55,.42,.12),
               (7.76,-3.87,-1.64,-2.60,2.58,.39,.10),
               (8.55,-2.93,-1.12,-1.72,1.74,.32,.055),
               (9.14,-2.03,-.74,-.22,.20,.16,.02)]
        lower_rings=blade(m,'third_short_swept_steel_guard',s,j,lower,
             [STEEL,STEEL_M,STEEL,STEEL,SHADOW],)
        # Short darkened gold corner on lower guard. Only 2 relief markings on
        # shoulder; no badges or overoutlined decorations.
        poly(m,'lower_corner_bevel',[(s*6.54,-4.09,-2.58),(s*7.76,-3.70,-2.65),
            (s*8.55,-2.77,-1.76),(s*9.14,-1.99,-.23),(s*8.55,-2.89,-1.76),
            (s*7.76,-3.83,-2.65),(s*6.54,-4.25,-2.58)],GOLD_SH,j,[0,0,-1])
        # Actual conforming warm-gold and crimson inlay, sampled from the
        # blade quad and offset a tiny amount to prevent intersecting/flicker.
        def conform(k,u,v):
            q=upper_rings[k];r=upper_rings[k+1]
            l=np.array(q[10])*(1-v)+np.array(q[11])*v
            h=np.array(r[10])*(1-v)+np.array(r[11])*v
            p=l*(1-u)+h*u;p[2]-=.032
            return tuple(p)
        for k in (1,2,3):
            poly(m,'blade_conforming_crimson_inset',[conform(k,.12,.40),conform(k,.84,.43),conform(k,.86,.53),conform(k,.15,.51)],RED,j,[0,0,-1])
            poly(m,'blade_conforming_champagne_lip',[conform(k,.14,.52),conform(k,.86,.54),conform(k,.86,.58),conform(k,.14,.57)],GOLD_M,j,[0,0,-1])
        # Rear surfaces are true X-section facets. Conforming material insets
        # follow cambered blades with narrow relief, not arbitrary stripes.
        def backconform(rings,k,u,v):
            q=rings[k];r=rings[k+1];l=np.array(q[4])*(1-v)+np.array(q[5])*v
            h=np.array(r[4])*(1-v)+np.array(r[5])*v;p=l*(1-u)+h*u;p[2]+=.035
            return tuple(p)
        for k in (1,2,3,4):
            poly(m,'rear_crown_burnished_structural_bevel',
                [backconform(upper_rings,k,.04,.79),backconform(upper_rings,k,.98,.79),
                 backconform(upper_rings,k,.98,.88),backconform(upper_rings,k,.04,.88)],
                 GOLD_M if k in (2,3) else BRONZE,j,[0,0,1])
        for k in (1,2,3):
            poly(m,'rear_middle_crimson_inlaid_facet',
                 [backconform(middle_rings,k,.09,.32),backconform(middle_rings,k,.96,.32),
                  backconform(middle_rings,k,.96,.60),backconform(middle_rings,k,.09,.61)],
                  RED if k<3 else RED_D,j,[0,0,1])
            poly(m,'rear_middle_cast_lip',
                 [backconform(middle_rings,k,.03,.80),backconform(middle_rings,k,.99,.80),
                  backconform(middle_rings,k,.99,.88),backconform(middle_rings,k,.03,.88)],
                  BRONZE,j,[0,0,1])
        for k in (2,3):
            poly(m,'rear_low_guard_warm_corner',
                 [backconform(lower_rings,k,.12,.72),backconform(lower_rings,k,.97,.75),
                  backconform(lower_rings,k,.97,.84),backconform(lower_rings,k,.12,.82)],
                  GOLD_SH,j,[0,0,1])
        # Genuine war gauntlet tapered toward wrist; four y-axis sections wrap
        # the forearm. Reinforced dorsal blade surface projects from full volume.
        def gaunt(y,cx,w,d,front_projection=.1):
            h=w/2;q=d/2;cut=.28
            pts=[(h-cut,-q),(0,-q-front_projection),(-h+cut,-q),(-h,-q+cut),
                 (-h,q-cut),(-h+cut,q),(0,q),(h-cut,q),(h,q-cut),(h,-q+cut)]
            return [(s*(cx+x),y,z)for x,z in pts]
        g=[gaunt(-4.46,6.04,4.28,4.20,.18),
           gaunt(-5.12,6.08,4.73,4.76,.32),
           gaunt(-6.37,6.09,4.64,4.60,.31),
           gaunt(-7.78,6.03,4.10,4.10,.17),
           gaunt(-8.06,6.03,4.02,4.06,.12)]
        meshstrip(m,'forged_projecting_war_gauntlet',g,
                  [STEEL_M,[STEEL,STEEL_M,STEEL,SHADOW,BLACK,BLACK,STEEL,BLACK,BLACK,STEEL],
                   [STEEL,STEEL_M,STEEL,SHADOW,BLACK,BLACK,STEEL,BLACK,BLACK,STEEL],
                   [BRONZE,GOLD_M,STEEL,SHADOW,BLACK,BLACK,STEEL,BLACK,BLACK,STEEL]],j)
        # integrated dorsal reinforcement loft, not mounted shield-shaped emblem
        q=[(4.30,-5.35),(5.54,-4.71),(6.98,-4.90),(7.90,-5.35),(7.51,-6.62),(6.54,-7.55),(5.40,-7.65),(4.63,-7.07)]
        p=mirror(q,s)
        for i,pp in enumerate(p):
            n=p[(i+1)%len(p)]
            m._tri('sculpted_gauntlet_dorsal',[(*pp,-2.58),(*n,-2.58),(s*6.05,-5.92,-3.03)],
                  [STEEL_M,STEEL,STEEL,STEEL_M,STEEL,STEEL_M,STEEL,STEEL][i],j,[0,0,-1])
        front(m,'gauntlet_indented_red_keel',mirror([(5.25,-7.27),(5.75,-5.93),(6.52,-5.18),(6.93,-5.57),(6.38,-6.31),(5.91,-7.51)],s),RED,-3.05,.13,j,GOLD_SH)
        m.line('gauntlet_keel_warm_edge',mirror([(5.79,-7.15),(6.13,-6.04),(6.54,-5.54)],s),'front',-3.12,.12,GOLD_M,joint=j)
        back(m,'gauntlet_quarter_lock',mirror([(5.22,-6.05),(6.74,-5.90),(6.89,-6.42),(5.37,-6.60)],s),BRONZE,2.43,.15,j,GOLD_SH)
        p=mirror([(4.39,-5.30),(5.55,-4.89),(6.92,-5.02),(7.68,-5.43),(7.40,-6.67),(6.47,-7.58),(5.47,-7.45),(4.70,-6.93)],s)
        for k,q in enumerate(p):
            n=p[(k+1)%len(p)]
            m._tri('rear_gauntlet_sculpted_protection',[(*q,2.45),(*n,2.45),(s*6.03,-6.01,2.77)],
                 [STEEL_M,STEEL,SHADOW,STEEL_M,STEEL,STEEL_M,STEEL,STEEL][k],j,[0,0,1])
        p=mirror([(5.46,-7.14),(5.86,-6.10),(6.54,-5.25),(6.83,-5.54),(6.33,-6.43),(5.99,-7.33)],s)
        for k,q in enumerate(p):
            n=p[(k+1)%len(p)]
            m._tri('rear_gauntlet_spear_structural_ridge',[(*q,2.71),(*n,2.71),(s*6.13,-6.08,2.86)],
                 [GOLD_SH,GOLD_M,BRONZE,GOLD_M,GOLD_SH,BRONZE][k],j,[0,0,1])
        m.line('rear_gauntlet_wrist_bronze_bevel',mirror([(4.88,-7.08),(5.76,-7.52),(6.50,-7.42),(7.09,-6.86)],s),'back',2.55,.12,BRONZE,joint=j)

def body(m):
    # Full standard 8x4 native body is clothed by fitted dark divine textile.
    # It is underarmor only; all load-bearing plates remain genuinely sculpted.
    m.box('full_fitted_divine_underarmor',(0,-5.35,0),(8.18,10.50,4.18),FAB,.025)
    for s,side in ((-1,'left'),(1,'right')):
        m.panel('underarmor_rib_seam',[(-1.85,-.35),(-1.85,-7.7),(-1.49,-10.45),(1.55,-10.45),(1.91,-7.67),(1.91,-.35)],side,s*4.10,.06,RED_D,RED_D,.012)

    # Entire torso volume is authored 3D. Strong breastbone projects in front,
    # shoulder bridge sweeps into narrower waist. No broad flat plaque panels.
    r=[ysection(.20,4.02,-2.45,0,2.35,.10,.02),
       ysection(-.82,4.32,-2.92,0,2.55,.18,.12),
       ysection(-2.32,4.38,-3.56,0,2.78,.25,.22),
       ysection(-3.68,4.23,-3.55,0,2.76,.32,.33),
       ysection(-5.24,3.98,-3.24,0,2.70,.32,.48),
       ysection(-6.48,3.52,-2.92,0,2.39,.28,.54),
       ysection(-7.23,3.43,-2.53,0,2.29,.22,.30)]
    upper=[STEEL,STEEL,STEEL_M,STEEL,STEEL,STEEL_M,STEEL,STEEL,SHADOW,BLACK,STEEL,STEEL_M,STEEL_M,STEEL,BLACK,SHADOW]
    mid=[SHADOW,STEEL,STEEL_M,STEEL,STEEL,STEEL_M,STEEL,SHADOW,BLACK,BLACK,STEEL,STEEL_M,STEEL_M,STEEL,BLACK,BLACK]
    meshstrip(m,'continuous_multi_axis_sculpted_cuirass',r,[upper,upper,mid,mid,upper,BLACK],axis='y')
    # Upper chest neckline and forged broad angular pectoral contours;
    # following true underlying breast ridges rather than painting on stickers.
    for s in (-1,1):
        poly(m,'raised_pectoral_faceted_ridge',[(s*.46,-.82,-2.60),(s*2.10,-.50,-2.73),
             (s*3.56,-1.15,-2.92),(s*3.63,-2.25,-3.18),(s*2.22,-2.36,-3.57),
             (s*.63,-1.87,-3.33)],STEEL_M,'body',[0,0,-1])
        poly(m,'upper_pectoral_metal_lip',[(s*.68,-1.75,-3.34),(s*2.23,-2.24,-3.59),
            (s*3.55,-2.15,-3.22),(s*3.61,-2.34,-3.23),(s*2.21,-2.48,-3.60),
            (s*.61,-1.92,-3.34)],STEEL_H,'body',[0,0,-1])
        poly(m,'gold_neck_strut',[(s*.12,-.33,-2.51),(s*1.58,-.09,-2.41),
              (s*3.30,-.30,-2.53),(s*3.70,-.83,-2.62),(s*3.44,-.94,-2.67),
              (s*3.15,-.59,-2.64),(s*1.61,-.39,-2.56),(s*.12,-.64,-2.67)],
              GOLD_M,'body',[0,0,-1])
        # Sculpted sides of V: dark burgundy narrow recessed channel following
        # rib contours and three-dimensional diagonal crest.
        poly(m,'blood_channel_inside_rib',[(s*3.52,-2.72,-3.17),(s*3.64,-3.22,-3.02),
             (s*3.12,-4.22,-3.12),(s*2.40,-4.93,-3.26),(s*.71,-5.58,-3.12),
             (s*.69,-5.89,-3.16),(s*2.55,-5.24,-3.27),(s*3.37,-4.39,-3.04),(s*3.90,-3.24,-2.83)],
             RED,'body',[0,0,-1])
        poly(m,'deep_rib_sculpted_keel',[(s*3.88,-3.26,-2.91),(s*3.23,-4.58,-3.17),
             (s*2.37,-5.42,-3.27),(s*.78,-6.12,-3.07),(s*.32,-6.10,-3.22),
             (s*2.28,-5.15,-3.42),(s*3.11,-4.39,-3.42),(s*3.68,-3.31,-3.04)],
             STEEL_M,'body',[0,0,-1])
        poly(m,'subtle_rib_warm_cast_edge',[(s*.75,-6.08,-3.15),(s*2.36,-5.39,-3.30),(s*3.23,-4.56,-3.20),
             (s*3.08,-4.48,-3.32),(s*2.24,-5.28,-3.40),(s*.64,-5.95,-3.22)],BRONZE,'body',[0,0,-1])
    # Three entire ring volumes have downward pointed front V and broad center
    # projections. They overlap depth-wise and physically extend into side/back.
    def fauld(y,w,z,drop):
        return ysection(y,w,z,0,2.33,.12,drop)
    sets=[
        ([fauld(-5.99,3.60,-3.05,.48),fauld(-6.53,3.63,-3.36,.62),fauld(-7.35,3.42,-2.92,.75)],STEEL_M),
        ([fauld(-7.07,3.45,-2.90,.51),fauld(-7.65,3.46,-3.16,.65),fauld(-8.43,3.28,-2.80,.69)],STEEL),
        ([fauld(-8.37,3.29,-2.79,.45),fauld(-8.96,3.25,-3.00,.52),fauld(-9.83,3.14,-2.62,.65)],RED_D)]
    for i,(r,mat) in enumerate(sets):
        colors=[mat,mat,mat,STEEL_M,STEEL_M,STEEL_M,mat,mat,SHADOW,BLACK,BLACK,STEEL,STEEL,BLACK,BLACK,SHADOW]
        meshstrip(m,'volumetric_interlocking_v_fauld',r,[colors,colors],axis='y')
        # Coherent conformal V lip. Each facet quad is derived directly from
        # the real last two torso sections, so the continuous cast edge cannot
        # fragment as a floating flat line. Thin-to-medium warm metal only.
        a0,b0=r[-2],r[-1]
        def at(idx,v):
            q=np.array(a0[idx])*(1-v)+np.array(b0[idx])*v
            q[2]-=.038
            return tuple(q)
        for k in range(1,7):
            poly(m,'real_curved_v_belly_lip',[at(k,.79),at(k+1,.79),at(k+1,.96),at(k,.96)],
                 GOLD_M if i<2 else BRONZE,'body',[0,0,-1])
            if k in (2,3,4,5):
                poly(m,'warm_belly_lip_upper_facet',[at(k,.79),at(k+1,.79),at(k+1,.83),at(k,.83)],
                     GOLD_H if i==0 else GOLD,'body',[0,0,-1])
    # Rigid center back/spine: original sculpted, protruding vertebral ribs.
    for s in (-1,1):
        # Raised scapular volume with triangular sweep down, not rectangular plate.
        p=mirror([(.45,-.61),(2.07,-.28),(3.72,-.83),(3.48,-2.95),(2.55,-4.06),(1.14,-3.44)],s)
        for k,pt in enumerate(p):
            q=p[(k+1)%len(p)]
            m._tri('scapula_pointed_volume',[(*pt,2.65),(*q,2.65),(s*2.02,-1.82,3.20)],
                [STEEL_M,STEEL,STEEL_M,STEEL,SHADOW,STEEL][k], 'body',[0,0,1])
        m.line('back_sculpted_spear_engraving',mirror([(.67,-4.13),(2.92,-1.17)],s),'back',3.20,.12,BRONZE)
        back(m,'rear_spear_tip',mirror([(2.65,-1.65),(3.14,-.75),(3.16,-1.75),(2.92,-1.55)],s),GOLD_M,3.10,.12,edge=GOLD_SH)
    for i,(y,w) in enumerate([(-.40,.52),(-1.18,.61),(-2.02,.64),(-2.88,.66),(-3.82,.64),(-4.78,.61),(-5.68,.58),(-6.62,.55),(-7.59,.49),(-8.53,.45),(-9.49,.43)]):
        p=[(-w,y+.26),(0,y+.42),(w,y+.26),(w*.85,y-.25),(0,y-.46),(-w*.85,y-.25)]
        back(m,'vertebral_forged_lock',p,STEEL_M,3.05 if i<7 else 2.64,.28,edge=SHADOW)
        back(m,'vertebral_warm_key',[( -.09,y+.12),(.09,y+.12),(.15,y-.04),(0,y-.16),(-.15,y-.04)],GOLD_SH,3.18 if i<7 else 2.76,.08)
        
def lion(m):
    """Massive original sculpted leonine face merged with breast crest.
    It has actual curved angular skull depth, broad nose, double muzzle, chin,
    recessed sockets, brow overhang, ears and layered diagonal mane wedges."""
    cy=-3.27
    def xy(p):return [(x*1.045,cy+y) for x,y in p]
    def fp(n,p,mat,z,d=.10,edge=GOLD_SH):front(m,n,xy(p),mat,z,d,edge=edge)
    # Mane is cast directly into the breast ridge; broad rays angle toward ribs.
    outline=[(-2.12,.72),(-1.74,1.32),(-1.12,1.64),(-.56,1.75),(0,1.57),(.56,1.75),
      (1.12,1.64),(1.74,1.32),(2.12,.72),(1.90,.31),(2.18,-.06),(1.94,-.47),(1.58,-.62),
      (1.47,-1.13),(1.06,-1.03),(.71,-1.59),(0,-1.81),(-.71,-1.59),(-1.06,-1.03),
      (-1.47,-1.13),(-1.58,-.62),(-1.94,-.47),(-2.18,-.06),(-1.90,.31)]
    fp('mane_embedded_bronze_cast',outline,GOLD_SH,-3.69,.38,BRONZE)
    # New generous heavy mane tufts are branching sculpted wedge shapes, not stripes.
    for s in (-1,1):
        shapes=[
          ([(s*.48,1.42),(s*.56,1.75),(s*1.19,1.59),(s*1.55,1.22),(s*.90,.98)],(s*1.03,cy+1.31,-3.99)),
          ([(s*1.0,1.18),(s*1.70,1.25),(s*2.02,.68),(s*1.82,.45),(s*1.17,.39)],(s*1.47,cy+.84,-3.96)),
          ([(s*1.20,.48),(s*1.85,.60),(s*2.13,-.05),(s*1.75,-.54),(s*1.08,-.41)],(s*1.52,cy+.12,-4.08)),
          ([(s*1.06,-.25),(s*1.74,-.49),(s*1.42,-1.04),(s*.93,-.98),(s*.68,-.78)],(s*1.22,cy-.66,-3.98)),
          ([(s*.73,-.80),(s*1.03,-.95),(s*.62,-1.51),(s*.08,-1.69),(s*.24,-1.19)],(s*.57,cy-1.17,-4.02))]
        for p,apex in shapes:
            facet(m,'sculpted_mane_crest',xy(p),-3.73,apex,[GOLD_M,GOLD_SH,GOLD_M,BRONZE,GOLD])
        # Ears and dark wells are recognizable cat shapes rather than crown horns.
        fp('lion_rounded_outer_ear',[(s*.59,1.04),(s*.78,1.37),(s*1.12,1.29),(s*1.26,.98),(s*.97,.72)],GOLD_M,-4.05,.18)
        fp('lion_dark_ear_well',[(s*.79,1.17),(s*1.00,1.14),(s*1.03,.92),(s*.85,.89)],GOLD_SH,-4.17,.06)
    # Skull as a z-axis loft: contour from broad recessed plane to dominant
    # brow and muzzle. Frontmost high facets naturally cast contrasting depth.
    ring=[(-.90,.91),(-1.06,.60),(-1.17,.23),(-1.02,-.18),(-.72,-.54),(-.52,-.74),
          (.52,-.74),(.72,-.54),(1.02,-.18),(1.17,.23),(1.06,.60),(.90,.91),(0,1.18)]
    rs=[]
    for scale,z,dy in [(1.04,-3.96,0),(.95,-4.18,-.02),(.73,-4.40,-.08)]:
        rs.append([(x*scale,cy+y*scale+dy,z)for x,y in ring])
    meshstrip(m,'lion_three_dimensional_skull',rs,
          [[GOLD_SH,GOLD_M,GOLD_M,GOLD,BRONZE,GOLD_M,GOLD,GOLD_M,BRONZE,GOLD_M,GOLD,GOLD_M,GOLD],
           [GOLD_M,GOLD,GOLD_H,GOLD_M,GOLD,GOLD_M,GOLD,GOLD_M,GOLD,GOLD,GOLD_H,GOLD,GOLD]],axis='z')
    for s in (-1,1):
        # Deep eye socket is physically recessed from eyebrow and cheeks.
        fp('lion_deep_eye_socket',[(s*.12,.46),(s*.45,.62),(s*.86,.43),(s*.68,.10),(s*.35,.11),(s*.29,.25)],DARK,-4.45,.09)
        p=xy([(s*.08,.57),(s*.39,.87),(s*.77,.69),(s*.95,.49),(s*.66,.40),(s*.39,.43),(s*.24,.32)])
        facet(m,'lion_overhanging_brow',p,-4.47,(s*.43,cy+.62,-4.64),[GOLD,GOLD_H,GOLD_M,GOLD_M,GOLD_H,GOLD,GOLD_M])
        fp('lion_eye_amber',[(s*.30,.34),(s*.60,.38),(s*.70,.30),(s*.54,.21),(s*.34,.24)],AMBER,-4.54,.06,BLACK)
        fp('lion_eye_fine_catchlight',[(s*.37,.33),(s*.49,.35),(s*.49,.31),(s*.37,.28)],GOLD_H,-4.60,.025,BLACK)
        # distinct cheek/muzzle volume with angular sidewalls and broad muzzle front.
        p=xy([(s*.08,.05),(s*.46,.12),(s*.78,-.09),(s*.82,-.35),(s*.52,-.63),(s*.12,-.57)])
        facet(m,'lion_full_whisker_pad',p,-4.42,(s*.45,cy-.24,-4.80),[GOLD,GOLD_H,GOLD,GOLD_M,GOLD_H,GOLD])
        for x,y in [(s*.47,-.18),(s*.58,-.29)]:
            fp('whisker_cast_pit',[(x-.04,y+.04),(x+.06,y+.04),(x+.07,y-.03),(x-.04,y-.035)],GOLD_SH,-4.77,.026)
    # Wide dark triangular nose and lower jaw; actual cat snout visible in 3/4.
    p=xy([(-.33,.17),(.33,.17),(.27,-.08),(0,-.28),(-.27,-.08)])
    facet(m,'lion_nose_black_volumetric',p,-4.72,(0,cy+.02,-4.91),[BLACK,DARK,BLACK,DARK,BLACK])
    fp('lion_cast_lower_jaw',[(-.55,-.54),(0,-.62),(.55,-.54),(.42,-.96),(0,-1.09),(-.42,-.96)],GOLD_M,-4.48,.24)
    fp('lion_deep_mouth',[(-.47,-.54),(0,-.68),(.47,-.54),(.36,-.77),(0,-.86),(-.36,-.77)],DARK,-4.76,.09)
    for s in (-1,1):
        fp('lion_cast_fang',[(s*.25,-.57),(s*.40,-.56),(s*.30,-.78)],GOLD_H,-4.80,.05)

def refinement(m):
    """Selective metalwork integrated onto existing sculpted metal surfaces.
    Geometric silhouette, volumes and fabric liner remain unchanged."""
    for s,j in ((-1,'arm_r'),(1,'arm_l')):
        # Integrated tapered spear relief, sculpted in two faces rather than
        # a decorative sticker. The full existing gauntlet is retained.
        p=mirror([(5.23,-7.26),(5.76,-5.93),(6.52,-5.16),(6.98,-5.54),(6.37,-6.26),(5.92,-7.53)],s)
        for k,q in enumerate(p):
            n=p[(k+1)%len(p)]
            m._tri('gauntlet_spear_raised_champagne_keel',[(*q,-3.10),(*n,-3.10),(s*6.12,-5.96,-3.18)],
                [GOLD_M,GOLD_H,GOLD,GOLD_M,GOLD_SH,GOLD][k],j,[0,0,-1])
        # Meaningful small bronze clamps at elbow and wrist protect articulation.
        front(m,'gauntlet_upper_lock',mirror([(4.48,-5.39),(5.45,-4.89),(5.63,-5.03),(4.63,-5.56)],s),GOLD_M,-2.78,.085,j,GOLD_SH)
        front(m,'gauntlet_wrist_lock',mirror([(6.02,-7.57),(6.70,-7.31),(7.16,-7.03),(7.19,-7.19),(6.71,-7.50),(6.04,-7.73)],s),GOLD_M,-2.54,.075,j,GOLD_SH)
        # A warm gold collar edge arcs along raised breastplate shoulder seam.
        poly(m,'refined_champagne_collar_edge',[(s*.21,-.51,-2.67),(s*1.31,-.49,-2.71),
             (s*2.54,-.24,-2.65),(s*3.32,-.57,-2.73),(s*3.65,-.93,-2.80),
             (s*3.37,-1.00,-2.84),(s*3.10,-.76,-2.76),(s*2.53,-.50,-2.71),
             (s*1.36,-.72,-2.83),(s*.18,-.75,-2.83)],GOLD,'body',[0,0,-1])
        # Red inlay underneath upper pectoral ridge, tapering toward lion mane.
        poly(m,'pectoral_recessed_enamel',[(s*.76,-1.15,-2.89),(s*2.20,-.84,-3.06),
             (s*3.24,-1.36,-3.13),(s*3.22,-1.72,-3.29),(s*2.16,-1.20,-3.22),
             (s*.83,-1.48,-3.07)],RED,'body',[0,0,-1])
        # Mane-to-rib integral ornament: casting flows outwards into ridges.
        poly(m,'lion_mane_rib_continuation',[(s*1.63,-3.69,-3.79),(s*2.24,-3.98,-3.73),
             (s*2.80,-3.82,-3.52),(s*2.56,-4.31,-3.56),(s*1.95,-4.54,-3.75),
             (s*1.54,-4.37,-3.85)],GOLD_SH,'body',[0,0,-1])
        poly(m,'lion_mane_rib_warm_facet',[(s*1.71,-3.78,-3.83),(s*2.22,-4.09,-3.78),
             (s*2.61,-3.98,-3.63),(s*2.35,-4.17,-3.72),(s*1.96,-4.40,-3.80)],
             GOLD_M,'body',[0,0,-1])
        # Back: genuine symmetrical raised scapula/lumbar surfaces in burgundy,
        # framed by warm bronze structural ridges.
        p=mirror([(.66,-.71),(2.08,-.48),(3.57,-.94),(3.28,-2.80),(2.44,-3.67),(1.11,-3.03)],s)
        for k,q in enumerate(p):
            n=p[(k+1)%len(p)]
            m._tri('rear_sculpted_enamel_scapula',[(*q,2.95),(*n,2.95),(s*2.04,-1.85,3.28)],
                [RED_D,RED,RED_D,STEEL_M,RED_D,RED][k],'body',[0,0,1])
        # Bold but partial structural gold edge; no whole silhouette outlining.
        m.line('rear_scapula_raised_champagne_ridge',mirror([(.77,-.96),(2.06,-.71),(3.35,-1.11)],s),'back',3.16,.15,GOLD)
        m.line('rear_scapula_lower_bevel',mirror([(3.25,-2.55),(2.41,-3.48),(1.28,-2.91)],s),'back',3.14,.13,GOLD_M)
        # Spear relief remains the existing motif, made more readable.
        m.line('rear_spear_bronze_spine',mirror([(.77,-4.05),(2.94,-1.17)],s),'back',3.30,.15,BRONZE)
        back(m,'rear_spear_gold_head',mirror([(2.54,-1.75),(3.08,-.83),(3.16,-1.78),(2.90,-1.61)],s),GOLD,3.33,.12,edge=GOLD_SH)
        # Deep sculpted lower back ribs close the silhouette over actual dark textile.
        p=mirror([(.60,-4.25),(2.22,-4.09),(3.43,-3.76),(3.48,-5.31),(2.83,-6.35),(1.22,-6.28)],s)
        for k,q in enumerate(p):
            n=p[(k+1)%len(p)]
            m._tri('rear_lower_cast_volume',[(*q,2.66),(*n,2.66),(s*2.04,-5.12,3.17)],
                [STEEL_M,STEEL,STEEL_M,STEEL,STEEL_M,RED_D][k],'body',[0,0,1])
        m.line('rear_lumbar_warm_ridge',mirror([(3.18,-4.49),(2.54,-5.50),(1.22,-5.84)],s),'back',3.10,.15,GOLD_M)
        # Lower protective leaves at the waist transition; matte burgundy inserts,
        # no excessive parallel outlines. Small Greek-key motifs on broad face.
        p=mirror([(.57,-7.24),(2.70,-7.05),(3.18,-7.52),(3.11,-8.95),(2.50,-9.57),(.52,-9.98)],s)
        back(m,'rear_reinforced_lumbar_leaf',p,RED_D,2.60,.35,edge=BRONZE)
        back(m,'rear_lumbar_black_inset',mirror([(.80,-7.54),(2.56,-7.35),(2.91,-7.70),(2.82,-8.82),(2.36,-9.29),(.78,-9.70)],s),STEEL,2.75,.22,edge=GOLD_SH)
        m.line('rear_lower_lumbar_ridge',mirror([(.82,-9.43),(2.33,-9.03),(2.78,-8.65)],s),'back',2.79,.11,BRONZE)
        for x,y in [(1.18,-7.88),(1.67,-7.79),(2.16,-7.70)]:
            m.line('rear_small_greek_key',mirror([(x-.14,y-.04),(x-.14,y+.18),(x+.13,y+.18),(x+.13,y-.06),(x+.27,y-.06)],s),'back',2.80,.085,GOLD_M)
    # Spine gold keys are tiny structural clasps, not a single yellow stripe.
    for i,y in enumerate([-.40,-1.18,-2.02,-2.88,-3.82,-4.78,-5.68,-6.62,-7.59,-8.53,-9.49]):
        depth=3.21 if i<7 else 2.80
        back(m,'bronze_spinal_key',[( -.20,y+.10),(.20,y+.10),(.27,y-.03),(0,y-.20),(-.27,y-.03)],GOLD_M,depth,.07,edge=GOLD_SH)
        back(m,'tiny_spinal_warm_highlight',[(-.13,y+.08),(.13,y+.08),(.10,y+.035),(-.10,y+.035)],GOLD_H,depth+.035,.035,edge=GOLD_M)


def build():
    m=Model('Ares | Sovereign of War – Structural Sculpt')
    body(m);lion(m);shoulder_armor(m);refinement(m)
    return m

def paint(path):
    """Hand-authored directional 256px texture modulation. Slate/steel facets
    have broad material clusters and localized highlights, not random grain."""
    a=Canvas(-4.0)
    for s in (-1,1):
        P=lambda pts:[(s*x,y)for x,y in pts]
        # Broad breast highlights and dark recesses follow real sculpture.
        a.poly('front',P([(.63,-1.35),(1.44,-.96),(2.66,-.75),(3.47,-1.25),(3.42,-1.70),(2.56,-1.18),(1.45,-1.30),(.63,-1.75)]),(154,155,151))
        a.poly('front',P([(.61,-2.20),(1.78,-2.64),(2.62,-2.41),(3.54,-1.95),(3.51,-2.25),(2.71,-2.68),(1.72,-2.92),(.59,-2.45)]),(103,108,113))
        # stepped marks suggest worn hammered steel, not random texture noise.
        for x,y in [(1.78,-1.40),(2.19,-1.31),(2.64,-1.22),(2.95,-1.41)]:
            a.line('front',P([(x-.12,y+.03),(x+.06,y+.03),(x+.06,y+.17),(x+.20,y+.17)]),(163,159,147),1)
        a.line('front',P([(3.50,-2.97),(3.12,-4.03),(2.37,-4.91),(1.23,-5.47)]),(165,154,138),1)
        a.poly('front',P([(2.62,-3.9),(3.09,-3.45),(3.28,-3.34),(3.01,-4.14),(2.38,-4.74),(1.92,-4.9)]),(116,108,108))
        # Blade curvature and angular reflected-light clusters.
        a.poly('front',P([(4.66,1.80),(5.42,2.09),(6.43,2.21),(7.67,2.09),(8.84,2.30),(9.76,2.53),(9.55,2.23),(8.52,1.91),(7.52,1.66),(6.42,1.77),(5.38,1.76),(4.66,1.45)]),(151,154,156))
        a.line('front',P([(4.45,.54),(5.44,.03),(6.55,-.40),(7.79,-.39),(8.90,.11),(9.79,.89)]),(105,108,114),2)
        a.line('front',P([(4.68,-1.55),(5.42,-2.05),(6.55,-2.39),(7.91,-2.13),(8.73,-1.53)]),(147,138,127),1)
        a.poly('front',P([(4.78,-2.96),(5.35,-3.44),(6.47,-3.70),(7.60,-3.38),(8.37,-2.85),(8.17,-3.13),(7.55,-3.67),(6.44,-3.98),(5.32,-3.70)]),(112,118,126))
        # Gauntlet is steel: fractured diagonal bands, modest warm inset.
        a.poly('front',P([(4.56,-5.27),(5.55,-4.92),(6.70,-5.04),(7.64,-5.44),(7.46,-5.83),(6.68,-5.45),(5.54,-5.36),(4.60,-5.66)]),(158,158,154))
        a.line('front',P([(4.65,-6.99),(5.31,-7.47),(6.54,-7.44),(7.43,-6.82)]),(104,107,111),2)
        a.line('front',P([(5.57,-7.13),(6.05,-6.01),(6.57,-5.54)]),(157,141,119),1)
        # Rear scapular facets: shoulder-blade ridges and dark compression seams.
        a.poly('back',P([(.66,-1.03),(1.80,-.64),(2.64,-.63),(3.48,-1.18),(3.31,-1.65),(2.61,-1.22),(1.76,-1.24),(.70,-1.53)]),(155,157,151))
        a.poly('back',P([(1.11,-2.55),(2.12,-2.46),(3.29,-2.40),(3.12,-2.94),(2.48,-3.45),(1.12,-3.13)]),103)
        for x,y in [(2.40,-1.82),(2.62,-2.08),(2.83,-2.32)]:a.line('back',P([(x-.13,y+.11),(x+.04,y+.11),(x+.13,y-.10)]),(148,142,130),1)
    # V seam shading emphasises deep stacked physical plates, no metallic candy bars.
    for t,b,w in [(-6.18,-7.99,3.42),(-7.4,-9.04,3.28),(-8.72,-10.30,3.14)]:
        a.poly('front',[(-w+.2,t+.12),(0,t-.42),(w-.2,t+.12),(w-.25,t-.12),(0,t-.69),(-w+.25,t-.12)],103)
        a.line('front',[(-w+.34,b+.45),(0,b+.16),(w-.34,b+.45)],(151,150,141),1)
    for d in ('left','right'):
        a.poly(d,[(-2.48,1.69),(-1.45,2.15),(.80,2.12),(2.39,1.53),(2.15,1.15),(.80,1.58),(-1.43,1.72),(-2.27,1.23)],(154,155,150))
        a.line(d,[(-2.36,-.68),(-.65,-.96),(.89,-.96),(2.39,-.58)],97,2)
        a.line(d,[(-2.08,-2.36),(-1.03,-2.69),(.65,-2.68),(2.04,-2.22)],(144,139,129),1)
        a.poly(d,[(-1.95,-5.25),(-.85,-4.92),(.90,-5.03),(1.92,-5.45),(1.79,-5.70),(.79,-5.40),(-.85,-5.36),(-1.81,-5.57)],(153,155,150))
        for z,y in [(-.87,-6.09),(-.41,-6.28),(.09,-6.18),(.62,-6.29),(.99,-6.47)]:
            a.line(d,[(z,y),(z,y-.18)],102,1)
    a.save(path)








