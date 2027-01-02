"""Athena enclosed Attic helmet revision: continuous shaped cheek-to-nape shell.
Preserves the approved olive crown and wing arrays, face aperture remains open."""
import numpy as np
from refined_athena import *
from refined_athena import _forged
import refined_athena as old

def shell(m,s):
    # All sections run from aperture edge, around the outer cheek and ear, to
    # the rear upper nape. They are connected geometry, not isolated patches.
    # Each section conforms to the eight-unit head, without entering the eyes.
    rows=[
       [(3.78,6.03,-4.63),(4.27,6.03,-4.43),(4.56,6.04,-3.75),(4.55,6.03,-2.16),(4.54,6.02,.04),(4.48,6,2.19),(4.24,5.96,4.23)],
       [(3.51,4.94,-4.74),(4.19,4.95,-4.65),(4.68,4.97,-3.91),(4.76,4.94,-2.14),(4.69,4.93,.04),(4.59,4.90,2.20),(4.31,4.83,4.27)],
       [(3.44,3.60,-4.77),(4.11,3.67,-4.71),(4.68,3.69,-4.06),(4.76,3.67,-2.28),(4.74,3.64,.04),(4.66,3.59,2.20),(4.36,3.55,4.29)],
       [(3.02,2.24,-4.79),(3.92,2.31,-4.75),(4.62,2.38,-4.18),(4.72,2.42,-2.35),(4.71,2.34,.04),(4.65,2.27,2.28),(4.37,2.19,4.34)],
       [(2.52,.29,-4.65),(3.62,.20,-4.62),(4.41,.15,-4.18),(4.53,.12,-2.37),(4.53,.12,.04),(4.49,.12,2.30),(4.24,.16,4.31)]
    ]
    r=np.array(rows,float);r[:,:,0]*=s
    # Satin alternating broad planar facets, subtle curvature from the sectional vertices.
    for i in range(len(r)-1):
        for k in range(len(r[i])-1):
            a,b,c,d=r[i,k],r[i,k+1],r[i+1,k+1],r[i+1,k]
            n=np.array([s*(.38 if k==0 else .95),.035,-.94 if k==0 else -.35 if k==1 else 0 if k<5 else .40])
            mat=[PEARL,SILVER,PEARL,PEARL,SILVER,PEARL][k]
            face(m,'Continuous fitted forged cheek and side shell',[a,b,c,d],mat,n)
    # Formed edging and inner face, continuous rim from temple down to jaw.
    def inset(p,z=.18):return np.array([p[0]-s*.04,p[1],p[2]+z])
    for i in range(len(r)-1):
        a,b=r[i,0],r[i+1,0]
        A=a+np.array([s*.22,.035,-.06]);B=b+np.array([s*.22,.015,-.06])
        aa=a+np.array([0,0,-.065]);bb=b+np.array([0,0,-.065])
        face(m,'Raised gold facial aperture edge',[aa,A,B,bb],GOLD,(s*.25,0,-1))
        face(m,'Aperture metal thickness',[aa,bb,inset(b),inset(a)],SHADOW,(-s,0,0))
        face(m,'Aperture inside dark lining',[inset(a),inset(b),inset(b)+[s*.16,0,0],inset(a)+[s*.16,0,0]],DARK,(0,0,1))
    # Gold edging follows the bottom jaw, then wraps smoothly around the ear and nape.
    for k in range(len(r[-1])-1):
        a,b=r[-1,k],r[-1,k+1]
        out=np.array([s*(.02 if k==0 else .045),0,-.065 if k<2 else 0])
        face(m,'Wrapped antique gold rolled lower rim',[a+out,b+out,b+out+[0,.23,0],a+out+[0,.23,0]],GOLD,(s*.5,0,-1 if k<2 else 0))
        face(m,'Bottom rim thickness',[a+out,b+out,b-[s*.15,0,0],a-[s*.15,0,0]],SHADOW,(0,-1,0))
    # Narrow embossed cheek feather flowing down the new taller outer cheek.
    p=[(3.71,4.64,-4.78),(4.13,4.69,-4.69),(4.28,4.11,-4.78),(4.05,3.15,-4.83),(3.59,1.16,-4.79),(3.29,.59,-4.68),(3.20,1.14,-4.77),(3.49,2.89,-4.81)]
    _forged(m,'Embossed long cheek feather',[(s*x,y,z)for x,y,z in p],PEARL,GOLD,.11,(s*.3,.01,-1),bevel=.10)
    # Side feather motif, raised only slightly, connects upper existing ear pieces to lower rim.
    p=[(4.79,3.37,-2.89),(4.80,3.43,-1.86),(4.8,2.96,-.78),(4.77,1.00,.40),(4.74,.61,-.56),(4.80,1.23,-1.87)]
    # Side ornament is composed of the two integral swept protective lamellae below.
    # Integrated sweeps over the enclosing base: narrow layered armor follows wing direction.
    for j,p in enumerate([
        [(4.82,4.70,-2.85),(4.90,4.85,-1.80),(4.84,4.22,-.55),(4.76,3.46,1.32),(4.77,2.92,2.46),(4.81,3.23,.45),(4.88,3.76,-1.48)],
        [(4.86,3.72,-2.60),(4.91,3.86,-1.62),(4.86,3.26,-.43),(4.80,2.48,1.28),(4.78,1.51,2.45),(4.81,1.85,.35),(4.88,2.72,-1.38)]
    ]):
        _forged(m,'Long swept temple protective lamella '+str(j),[(s*x,y,z)for x,y,z in p],SILVER if j==0 else PEARL,GOLD,.13,(s,.015,.02),bevel=.12)
    m.parts.append(('enclosing helmet shell '+str(s),'head'))

def build():
    m=old.build()
    m.name='Athena / Enclosing Attic Helm'
    m.faces=[f for f in m.faces if not any(x in f.name for x in ('curved articulated forged cheek shield','sculpted cheek hinge','cheek feather engraved path','fitted lower temple curved ear guard','lower temple inset satin feather crest','side sweeping protective scale','side lower pointed overlapping guard'))]
    for s in (-1,1):shell(m,s)
    return m

def paint(path):
    old.paint(path)
    c=Canvas(cy=4.8);c.im=Image.open(path).convert('RGB');c.d=ImageDraw.Draw(c.im)
    for s in (-1,1):
        p=lambda x:[(s*a,b) for a,b in x]
        c.line('front',p([(3.90,4.34),(3.70,3.27),(3.42,2.04),(3.30,1.22)]),(112,123,134),1)
        c.line('front',p([(4.17,4.25),(4.03,3.41),(3.79,2.45),(3.59,1.40)]),(151,154,149),1)
        for x,y in [(3.76,3.71),(3.60,3.05),(3.47,2.42)]:
            c.line('front',p([(x,y),(x+.25,y-.20),(x+.14,y-.47)]),(105,117,130),1)
    for d in ('left','right'):
        c.line(d,[(-3.62,.38),(-2.31,.38),(.04,.38),(2.30,.38)],(106,117,126),2)
        c.line(d,[(-3.28,2.98),(-2.27,2.93),(-1.35,2.35),(-.44,1.62)],(151,153,146),1)
    c.save(path)

