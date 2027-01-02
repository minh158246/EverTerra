"""Vanargandr, the Fetterbreaker: hand-authored native item mesh, icon and materials.
The model origin is the center of the leather handgrip, not the center of its blade."""
from math import sin,cos,pi

def design(api):
    B,model,write,png,Art,poly,line = (api[n] for n in ('B','model','write','png','Art','poly','line'))
    e=[]
    # Model coordinates normalized around grip (8,4,8) -> engine origin (8,8,8).
    scale=.86
    def pt(p):return [round(8+(p[0]-8)*scale,5),round(8+(p[1]-4)*scale,5),round(8+(p[2]-8)*scale,5)]
    def S(x,y,z,w,h,d,k,angle=0,axis='z',pivot=None):
        p=pt([x,y,z]);q=pt([x+w,y+h,z+d])
        rot=([*pt(pivot or [x+w/2,y+h/2,z+d/2])],axis,angle) if angle else None
        el=B(*p,*(round(q[i]-p[i],5) for i in range(3)),k,rot);e.append(el)
    # Supple oxblood-black wrap; real length of grip fits inside a player fist.
    S(6.78,.2,6.78,2.44,6.85,2.44,12)
    for i,y in enumerate([.8,2.0,3.2,4.4,5.6]):
        S(6.60,y,6.60,2.80,.32,2.80,5 if i in (0,4) else 13,22.5,'z',[8,y+.16,8])
    # Wolf tooth pommel with high-low bronze relief, not a large flat square.
    S(6.38,-.8,6.38,3.24,1.15,3.24,1)
    S(6.62,-1.28,6.62,2.76,.58,2.76,6)
    S(7.05,-1.65,7.05,1.9,.45,1.9,4)
    # Fetter collar, and a wolf's cheek-shaped caged crossguard.
    S(6.1,6.2,6.05,3.8,1.22,3.9,5)
    S(5.75,7.05,6.15,4.5,2.9,3.7,0)
    S(6.20,7.6,5.65,3.6,2.6,4.7,1)
    for side in (-1,1):
        x=lambda a:8+side*a
        # Swept gunmetal jaw to outward ivory hooked fang.
        S(x(3.5)-2.0,7.5,6.35,4.0,1.5,3.3,1,-side*22.5,'z',[x(2.2),8.15,8])
        S(x(4.85)-.83,6.65,6.65,1.66,2.7,2.7,3,-side*45,'z',[x(4.85),7.85,8])
        S(x(5.45)-.52,5.5,7.05,1.04,2.4,1.9,4,side*22.5,'z',[x(5.45),6.45,8])
        S(x(5.28)-.27,4.85,7.24,.54,1.3,1.52,4,side*22.5,'z',[x(5.28),5.6,8])
        # Raised gold tracing and cheek/mane blades.
        S(x(2.45)-.55,7.85,5.87,1.1,2.3,.45,6,side*45)
        S(x(2.45)-.55,7.85,9.68,1.1,2.3,.45,6,side*45)
        S(x(1.68)-.42,9.45,6.31,.84,2.55,3.38,2,-side*22.5)
        S(x(1.8)-.35,9.75,6.15,.70,1.2,.38,4,-side*22.5)
        S(x(1.8)-.35,9.75,9.47,.70,1.2,.38,4,-side*22.5)
        # Front and rear inset eyes; angular brow above each.
        for z in [5.42,10.29]:
            S(x(.92)-.51,8.68,z-.11,1.02,.34,.22,10,side*22.5)
            S(x(.92)-.64,9.02,z-.17,1.28,.43,.34,2,side*22.5)
    for z in [5.24,10.38]:
        S(7.48,7.98,z-.23,1.04,.75,.46,0)
        S(7.30,7.17,z-.16,1.4,.68,.32,2)
        S(7.82,7.08,z-.22,.36,.52,.44,4)
    # Continuous broad wolf-fang blade. One shoulder bite, tapering asymmetrical tip.
    # No stacked transverse plates: narrow stepped edges form a single forged surface.
    knots=[(9.1,3.1,3.1),(10.6,3.65,3.55),(12.2,4.25,4.0),(14.0,3.85,4.05),(18.5,3.75,3.8),
           (21.8,3.6,3.6),(23.6,3.2,3.4),(25.1,2.8,2.95),(27.3,2.1,2.3),(29.3,1.35,1.35),(31.0,.38,.40),(31.6,.14,.14)]
    def profile(y):
        for a,b in zip(knots,knots[1:]):
            if a[0]<=y<=b[0]:
                f=(y-a[0])/(b[0]-a[0]);return a[1]+f*(b[1]-a[1]),a[2]+f*(b[2]-a[2])
        return knots[-1][1:]
    y=knots[0][0]
    while y<31.6-.001:
        h=min(.82,31.6-y);l,r=profile(y+h*.5);cx=8+max(0,y-23)*.065
        w=l+r;bevel=min(.84,w*.34);rib=min(1.85,w*.49)
        # dark edge body and bevels, convex center spine
        S(cx-l,y,7.5,w,h,1.0,2)
        if w>1:
            S(cx-l+bevel*.62,y,7.24,w-bevel*1.24,h,1.52,1)
            S(cx-l+bevel*1.05,y,6.99,w-bevel*2.10,h,2.02,0)
            S(cx-rib/2,y,6.73,rib,h,2.54,13)
            # thin ivory edge is visible as a bevel rather than an extra rectangle
            S(cx-l,y,7.38,min(.28,w*.20),h,1.24,3)
            S(cx+r-min(.28,w*.20),y,7.38,min(.28,w*.20),h,1.24,4)
        y+=h
    # Oblique channels radiate away from an inset ember; broken blood-red forge vein.
    for z in [6.60,9.29]:
        for i,(x,y,h,ang) in enumerate([(8,10.2,3.0,0),(8.37,13.4,2.2,-22.5),(8.05,15.6,3.0,22.5),(8.17,19.1,2.5,-22.5),(8.25,22.0,2.5,0),(8.50,24.9,2.3,-22.5),(8.48,27.1,1.30,0)]):
            S(x-.25,y,z,.50,h,.14,8,ang)
            S(x-.105,y+.17,z-.035 if z<8 else z+.09,.21,max(.3,h-.35),.10,10,ang)
        # Engraved oath-runes appear as isolated angular inlays (not a literal alphabet).
        for sign in [-1,1]:
            for j,y in enumerate([12.7,16.6,20.35]):
                x=8+sign*(2.05-j*.10)
                S(x-.13,y,z+.20 if z<8 else z-.13,.26,1.18,.22,6,sign*45)
                S(x-.13,y-.75,z+.20 if z<8 else z-.13,.26,1.18,.22,5,-sign*45)
    # Icon follows the enlarged fang guard and asymmetrical taper.
    a=Art()
    def T(x,y):return (31+(x-8)*1.24+(y-15)*1.04,33-(y-15)*1.04+(x-8)*1.24)
    def P(c,*p):poly(a,c,*(T(*v) for v in p))
    P('13151c',(6.35,-1.8),(9.65,-1.8),(9.65,6),(13.7,5),(14.5,7),(12.7,9),(12.3,10.7),(11.4,12.5),(11.8,21.5),(10.6,26.7),(8.7,31.9),(6.8,29.5),(4.6,23.0),(3.75,12.0),(4.5,9.4),(1.6,7.5),(2.4,4.4),(6.35,6))
    P('d1c9ae',(3.85,12.0),(4.8,11),(6.5,25.6),(8.7,31.2),(7.2,29.8),(4.9,23.5))
    P('727681',(4.8,10),(11.7,12),(11.55,21.8),(10.3,26.8),(8.7,31.2),(5.3,23.3))
    P('30343e',(5.25,11),(10.9,12),(10.8,21.6),(8.6,30),(6.1,23.2))
    P('191d25',(6.4,11),(9.7,12),(9.5,22),(8.8,29.3),(7.0,21))
    line(a,'b12d3e',2,*(T(*q) for q in [(8,10.3),(8.5,14),(7.8,17),(8.4,21),(8.7,26.4)]))
    line(a,'ff8c64',1,*(T(*q) for q in [(8,10.6),(8.4,14),(7.95,17),(8.45,21),(8.7,25.6)]))
    P('545862',(5.3,9),(7,11.3),(8,9.7),(9,11.5),(10.7,9),(13,8),(11.5,6.7),(8,7.7),(4.4,6.7),(2.9,8))
    P('ede0bc',(1.9,7.1),(3.6,7.9),(4.8,6.6),(2.8,4.8),(2.5,6.1))
    P('ede0bc',(12.2,7.9),(14.1,7.1),(13.5,4.8),(11.9,6.4))
    P('6f4b31',(6.6,-.6),(9.4,-.6),(9.4,6.45),(6.6,6.45))
    P('27252c',(6.9,.2),(9.1,.2),(9.1,5.9),(6.9,5.9))
    for y in [1.1,2.3,3.5,4.7,5.8]:line(a,'be9155',1,T(6.8,y),T(9.15,y+.4))
    line(a,'e84a42',1,T(7.0,8.7),T(7.6,8.42))
    line(a,'e84a42',1,T(8.4,8.42),T(9.0,8.7))
    a.save('vanargandr')
    model('vanargandr',e,'sword')
    print('Vanargandr: %d fitted native elements; grip at origin' % len(e))
