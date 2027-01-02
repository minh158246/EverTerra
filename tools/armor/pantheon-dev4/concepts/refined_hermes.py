"""Hermes / Sculpted Celestial Talaria — refined artistic finish.

Retains the user's strongest structural concept. Modest fit/surface adjustments,
small formed join details, and shared Olympian material language only.
"""
import studio
import numpy as np
from PIL import Image,ImageDraw
import structural_hermes as prior
from mastercraft_paint import Canvas

def build():
    m=prior.build();m.name='Hermes / Sculpted Celestial Talaria — refined'
    # Physical narrow forged transition from ankle clamshell to feather root.
    # It is anchored within the actual clamshell surface (0.23 thickness),
    # broad at the ankle, narrow where it enters the leafy hinge.
    for s in (-1,1):
        b=prior.SculptedBoot(m,s)
        b.side_dome('refined_flowing_root_fillet',[
          (-1.62,-21.88),(-1.50,-21.43),(-.94,-21.24),(-.36,-21.36),
          (.07,-21.76),(.25,-22.14),(.04,-22.42),(-.35,-22.16),
          (-.99,-21.90)],2.44,2.50,(-.67,-21.66),
          ['gold_shadow','gold_edge','gold','gold','gold_shadow','gold','gold_shadow','gold_shadow','gold'])
        # One asymmetric wind-hook embossed on each half of the rear heel,
        # physically formed as narrow metal strips rather than generic lines.
        for side in (-1,1):
            b.panel(f'refined_heel_wind_hook_{side}',[
                (side*.67,-22.30),(side*1.11,-22.03),(side*1.31,-21.72),
                (side*1.43,-21.78),(side*1.25,-22.15),(side*.81,-22.48),
                (side*.97,-22.78),(side*.85,-22.85),(side*.60,-22.47)],
                'back',2.45,'gold',.09,'gold_shadow',.026)
    for f in m.faces:
        p=f.v.copy();name=f.name;s=1 if f.joint=='leg_l' else -1
        cx=2.075*s
        # Gently refine forward taper, including existing sole and toe cap,
        # never shrinking the dark coverage shell over the vanilla toe.
        if not any(k in name for k in ('wing_','root_fillet','wind_hook','underboot')):
            w=np.clip((-p[:,2]-2.35)/.82,0,1)
            p[:,2]+=w*.12
            p[:,0]=cx+(p[:,0]-cx)*(1-.040*w)
        # Slight heel rounding only on formed exterior heel parts, keeping
        # underboot unchanged. Taper where rear face exceeds vanilla depth.
        if any(k in name for k in ('rear_heel_','heel_wind_hook','sole_shell','thin_sole_welt')):
            w=np.clip((p[:,2]-2.03)/.5,0,1)
            p[:,2]-=w*.06
            p[:,0]=cx+(p[:,0]-cx)*(1-.036*w)
        # The crest remains the same form, but its relief is less proud.
        # Narrow, shaped centre with reduced badge-like slab impression.
        if 'crest_' in name or 'shin_sapphire_crest' in name:
            front=p[:,2]<-2.42;p[front,2]=-2.42+(p[front,2]+2.42)*.82
        # Feather fan preserving upward/backward extents. Slight depth
        # blending of gold roots only, to flow into adjacent clamshell.
        if any(k in name for k in ('wing_integrated_gold_root','wing_gold_hinge_leaf')):
            x=np.abs(p[:,0]);p[:,0]=s*(4.83+(x-4.83)*.92)
            p[:,2]+=.08*np.clip((p[:,1]+22.20),-.6,.7)
        f.v=p
        nn=np.cross(p[1]-p[0],p[2]-p[0]);l=np.linalg.norm(nn)
        if l>1e-8:
            nn/=l
            if np.dot(nn,f.n)<0:nn=-nn
            f.n=nn
        palette={'gold':'#C7A45C','gold_edge':'#D3B684','gold_shadow':'#806747',
                 'ivory':'#E4E3DC','silver':'#BFC9CD','silver_edge':'#E4E9E9',
                 'silver_shadow':'#697B8D','navy':'#293D53','navy_shadow':'#1C2B3C',
                 'wind_blue':'#83ADC0'}
        if f.mat in palette:f.rgb=studio.color(palette[f.mat])
    return m

def paint(path):
    prior.paint(path)
    c=Canvas(cy=-21.5)
    with Image.open(path) as im:c.im=im.convert('RGB')
    c.d=ImageDraw.Draw(c.im)
    # Metal tone is intentionally broad, using pearl-silver highlights and
    # cool, low-frequency edge recess clusters rather than noisy shine.
    for plane in('front','back'):
        for cx in(-2.075,2.075):
            def p(ps):return[(cx+x,y)for x,y in ps]
            if plane=='front':
                c.poly(plane,p([(-.98,-20.62),(-.42,-20.46),(-.25,-20.84),(-.72,-21.21),(-1.10,-21.29)]),(144,148,150))
                c.poly(plane,p([(.19,-21.43),(.85,-21.38),(1.06,-21.58),(.59,-22.06),(.24,-22.25)]),(116,123,132))
                c.line(plane,p([(-1.13,-20.71),(-1.17,-21.26),(-.74,-22.05)]),(149,152,153),1)
                c.line(plane,p([(-.58,-22.23),(0,-22.43),(.58,-22.23)]),(151,142,123),1)
                c.poly(plane,p([(-1.49,-23.45),(-.97,-23.29),(-.62,-23.48),(-1.18,-23.64)]),(147,151,153))
            else:
                c.poly(plane,p([(-1.32,-20.79),(-.68,-20.79),(-.59,-21.24),(-.98,-21.61),(-1.40,-21.49)]),(142,147,152))
                c.poly(plane,p([(.66,-22.18),(1.40,-21.98),(1.32,-22.57),(.87,-23.02),(.57,-23.2)]),(111,120,133))
                for s in(-1,1):
                    c.line(plane,p([(s*.74,-22.34),(s*1.11,-22.12),(s*1.30,-21.85)]),(155,145,124),1)
            c.line(plane,p([(-1.47,-24.03),(-.60,-24.03),(.25,-24.03)]),(151,143,127),1)
    for plane in('left','right'):
        # Hand-painted highlight follows the *new* curved root joining piece.
        c.poly(plane,[(-1.48,-21.85),(-1.31,-21.46),(-.95,-21.32),(-.40,-21.43),(-.16,-21.73),
                      (-.60,-21.65),(-1.03,-21.65)],(153,145,127))
        c.poly(plane,[(-.60,-22.16),(-.24,-21.92),(.08,-21.96),(.15,-22.17),(-.03,-22.37)],(113,110,104))
        c.line(plane,[(-1.38,-21.52),(-.98,-21.37),(-.49,-21.48)],(158,149,129),1)
        c.line(plane,[(-.16,-22.07),(.10,-22.17)],(113,108,100),1)
        # Complement pearl tone along outer heel and sole, not a new emblem.
        c.poly(plane,[(-1.63,-22.92),(-.83,-22.67),(-.15,-22.88),(.52,-23.26),(-.47,-23.42)],(114,123,133))
        c.line(plane,[(-1.67,-24.03),(-.62,-24.03),(.33,-24.03)],(153,142,124),1)
    c.save(path)
