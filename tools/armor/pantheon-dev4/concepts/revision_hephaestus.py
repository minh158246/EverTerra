"""Divine Pantheon revision: original sculpted Forge Greaves concept meshes.
No runtime assets, registry, renderer, or gameplay modifications."""
from studio import Model

# Warm forged bronze, restrained Olympian antique gold; matte material values.
D='forge'; F='#39363A'; M='#4C4140'; B='bronze'; E='bronze_edge'
DEEP='bronze_shadow'; GOLD='gold'; SH='gold_shadow'; COP='copper'
L='#D9AA68'; EMB='amber'; HOT='light_forge'; CLOTH='#302D32'

def build(variant='A'):
    if variant not in ('A','B'): raise ValueError(variant)
    m=Model('Hephaestus - '+('Crucible Aegis' if variant=='A' else 'Tempered Bastion'))
    _waist(m,variant)
    for s,j in [(-1,'leg_r'),(1,'leg_l')]:
        m.box(j+' cloth underlay',(s*2,-16.04,0),(4.0,8.27,4.0),CLOTH,.035,joint=j)
        if variant=='A': _a(m,s,j)
        else: _b(m,s,j)
        _knee(m,s,j,variant)
        _shin(m,s,j,variant)
    return m

def _loft(m,name,s,j,rings,mats,cap=D):
    """Cross sections define a genuine continuous angular metal shell.
    Each ring uses local x,z coordinates and one y or per-point y values."""
    rr=[]
    for yy,points in rings:
        ys=[yy]*len(points) if isinstance(yy,(float,int)) else yy
        rr.append([(s*(2+x),y,z) for y,(x,z) in zip(ys,points)])
    n=len(rr[0])
    for k in range(len(rr)-1):
        for i in range(n):
            ni=(i+1)%n
            mat=mats[i%len(mats)]
            a,b,c,d=rr[k][i],rr[k][ni],rr[k+1][ni],rr[k+1][i]
            # Winding reversed on mirrored leg.
            ps=(a,b,c,d) if s>0 else (d,c,b,a)
            m.triangle(name,ps[:3],mat,j)
            m.triangle(name,(ps[0],ps[2],ps[3]),mat,j)
    for k in (0,len(rr)-1):
        center=tuple(sum(v[a] for v in rr[k])/n for a in range(3))
        for i in range(n):
            p,q=rr[k][i],rr[k][(i+1)%n]
            m.triangle(name,(center,p,q) if (k==0)==(s<0) else (center,q,p),cap,j)

def _ring(front=2.35, flank=2.25, rear=2.18, inner=1.93, crown=.13):
    # Clockwise when seen from above: reinforced front ridge, folded corners,
    # narrow groove on lateral face, then distinct rear facets.
    return [(-inner,-1.83),(-1.32,-front),(-.05,-front-crown),
            (1.15,-front),(flank,-1.34),(flank,-.35),
            (flank-.11,0.02),(flank,.39),(flank,1.35),
            (1.12,rear),(-.12,rear+.055),(-1.28,rear),(-inner,1.68)]

def _waist(m,v):
    # Actual flange bridges Ares' lower edge at -10.6, while the centre
    # buckle is integrated metal; not a badge on a bulky box.
    m.box('belt graphite core',(0,-11.22,0),(8.34,1.48,4.58),D,.14)
    m.box('forged saddle belt',(0,-11.24,0),(8.43,1.23,4.96),B,.12)
    m.box('upper gold lamina',(0,-10.61,0),(8.56,.18,5.66),GOLD,.05)
    m.box('lower bronze lip',(0,-11.89,0),(8.48,.19,4.91),COP,.05)
    # The complete anvil outline is a load bearing clasp, built from formed
    # metal geometry rather than an icon or flat sticker.
    if v=='A':
        outline=[(-1.21,-10.72),(1.24,-10.72),(1.12,-10.96),(.52,-11.17),
         (.32,-11.43),(.69,-11.69),(.68,-11.81),(-.68,-11.81),
         (-.68,-11.69),(-.32,-11.43),(-.48,-11.19),(-1.06,-10.98)]
    else:
        outline=[(-1.28,-10.78),(1.28,-10.78),(1.02,-11.04),(.48,-11.16),
         (.44,-11.48),(.93,-11.69),(.77,-11.83),(-.77,-11.83),(-.93,-11.69),
         (-.44,-11.48),(-.48,-11.16),(-1.02,-11.04)]
    m.panel('anvil clasp forged solid',outline,pos=-2.83,depth=.40,material=E,edge=DEEP,bevel=.13)
    m.line('anvil polished striking edge',[(-.95,-10.83),(.95,-10.83)],pos=-2.85,width=.10,material=L,depth=.04)
    m.line('anvil heel polished edge',[(-.52,-11.70),(.52,-11.70)],pos=-2.85,width=.07,material=GOLD,depth=.035)
    for s in (-1,1):
        p=lambda xs:[(s*x,y) for x,y in xs]
        # Belt surface has a single chased rectangular hook on each side.
        m.line('belt chasing '+str(s),p([(1.70,-11.56),(1.70,-10.97),(2.39,-10.97),(2.39,-11.37),(3.17,-11.37)]),
               pos=-2.50,width=.105,material=SH,depth=.04)
        m.box('belt fastening '+str(s),(s*3.48,-11.25,-2.52),(.31,.36,.15),COP,.04)
        m.line('rear belt seam '+str(s),p([(.52,-11.36),(1.23,-11.36),(1.23,-11.00),(3.30,-11.00)]),
               plane='back',pos=2.52,width=.085,material=SH,depth=.04)
    m.panel('rear functional belt joint',[(-.66,-10.79),(.66,-10.79),(.54,-11.70),(-.54,-11.70)],
            plane='back',pos=2.72,depth=.24,material=F,edge=E,bevel=.07)
    m.line('rear clasp seam',[(-.41,-11.24),(.41,-11.24)],plane='back',pos=2.75,width=.09,material=COP,depth=.035)

def _face(m,s,j,n,coords,z,material,edge=DEEP,depth=.20,bevel=.07,back=False):
    m.panel(j+' '+n,[(s*(2+x),y) for x,y in coords],plane='back' if back else 'front',
            pos=z,depth=depth,material=material,edge=edge,bevel=bevel,joint=j)
def _line(m,s,j,n,coords,z,material,w=.08,back=False):
    m.line(j+' '+n,[(s*(2+x),y) for x,y in coords],plane='back' if back else 'front',
           pos=z,width=w,material=material,depth=.025,joint=j)
def _lat(m,s,j,n,coords,x,mat,edge=DEEP,depth=.15,bevel=.045):
    m.panel(j+' '+n,coords,plane='right' if s>0 else 'left',pos=s*(2+x),depth=depth,material=mat,edge=edge,bevel=bevel,joint=j)
def _hip(m,s,j,count,variant):
    # Overlapping angled hip shells extend from outer frontal edge around
    # flank to rear, leaving inner thigh free. Slant changes with each tier.
    for k in range(count):
        y=-12.08-k*.76
        ext=2.38-k*.095
        # Curved-looking bend manufactured as three angular faces; no floating parts.
        front=[(.91,y+.15),(1.92,y+.25),(2.20,y-.04),(2.16,y-.66),(1.23,y-.96),(.88,y-.67)]
        _face(m,s,j,'tasset forward flange '+str(k),front,-2.60+k*.055,
              B if k==0 else M,DEEP,.35,.12)
        _lat(m,s,j,'tasset folded flank '+str(k),
             [(-1.83,y+.14),(-.95,y+.30),(1.26,y+.13),(1.82,y-.08),(1.48,y-.78),(-1.61,y-.85)],
             ext,B if k==0 else M,DEEP,.32,.12)
        _lat(m,s,j,'tasset gold upper chamfer '+str(k),
             [(-1.62,y+.02),(-.88,y+.17),(1.24,y+.05),(1.51,y-.09),(-.89,y+.06),(-1.59,y-.12)],
             ext+.025,E,SH,.045,.02)

def _channel(m,s,j,banded=False):
    # The rectangular side recess lies just inside the flank silhouette.
    # Two separate amber pools emerge under an overhanging forged lip.
    side='right' if s>0 else 'left'
    x=s*4.18
    for i,(top,btm) in enumerate([(-14.04,-15.08),(-15.32,-16.28)] if banded else [(-13.90,-16.38)]):
        recess=[(-.31,top),(.31,top),(.32,btm+.21),(0,btm),(-.32,btm+.21)]
        m.panel(j+' heat recess '+str(i),recess,plane=side,pos=x,depth=.12,material='#201D20',edge=DEEP,bevel=.035,joint=j)
        m.line(j+' interior forge energy '+str(i),[(0,top-.16),(0,btm+.27)],plane=side,pos=x+s*.026,
               width=.135,material=EMB,depth=.025,joint=j)
        m.line(j+' small inner glint '+str(i),[(0,top-.19),(0,top-.39)],plane=side,pos=x+s*.043,
               width=.065,material=HOT,depth=.018,joint=j)

def _a(m,s,j):
    # One continuous tall tapered carapace. Long clean metal surfaces,
    # strong front bevel, structure visibly narrows and changes depth.
    _loft(m,j+' long swaged steel shell',s,j,[
      (-12.03,_ring(2.30,2.23,2.20,1.99,.12)),
      (-12.56,_ring(2.48,2.28,2.19,1.99,.18)),
      (-15.78,_ring(2.40,2.23,2.13,1.94,.18)),
      (-16.96,_ring(2.17,2.05,2.05,1.94,.08))],
      [DEEP,M,F,B,DEEP,D,DEEP,M,B,F,M,DEEP,D])
    _hip(m,s,j,2,'A'); _channel(m,s,j)
    # Raised edge deliberately interrupted, approximating a hand-inlaid
    # gold bevel rather than tracing every edge with bright lines.
    _face(m,s,j,'split lower thigh chamfer',[(-1.44,-15.40),(-1.16,-15.40),(-.80,-16.57),(-.57,-16.73),(-1.02,-16.73)],
            -2.43,E,DEEP,.11,.04)
    _line(m,s,j,'quiet chasing',[(-1.0,-13.36),(-.50,-13.36),(-.50,-13.62),(-.85,-13.62),(-.85,-14.25)],
          -2.59,SH,.10)
    # Rear armor has protected tendons and two long plates, not a copy of
    # front. Dark seam between forged sections and a light edge at split.
    _face(m,s,j,'rear tendon reinforcement',[(-1.16,-12.56),(.70,-12.56),(1.18,-13.27),(.82,-15.72),(.04,-16.43),(-.81,-15.80)],
            2.30,M,DEEP,.25,.09,True)
    _line(m,s,j,'rear tapered ridge',[(-.08,-13.01),(-.08,-15.79),(.10,-16.06)],2.36,SH,.13,True)

def _b(m,s,j):
    # A fundamentally different thigh: three angled circumferential
    # forged laminae. Their cut ends are diagonal and fit together.
    for k in range(3):
        y=-12.04-k*1.62
        ring=_ring(2.60-k*.06,2.30-k*.075,2.20-k*.026,1.96,.08)
        end=_ring(2.24-k*.05,2.17-k*.06,2.10,1.94,.055)
        offsets=[-.21,-.16,-.07,.07,.22,.18,.16,.14,.08,-.05,-.19,-.25,-.24]
        top=[y+v for v in offsets]; lower=[y-1.58+v for v in offsets]
        _loft(m,j+' angled forged lamina '+str(k),s,j,[(top,ring),(lower,end)],
              [DEEP,M,F,B,DEEP,D,DEEP,F,B,M,F,DEEP,D],DEEP)
    _hip(m,s,j,3,'B'); _channel(m,s,j,True)
    # Rear separate staggered bronze strap clasp and broad dark plates
    # with horizontal slant instead of A's central longitudinal tendon.
    for k in range(2):
        y=-12.8-k*1.92
        _face(m,s,j,'rear diagonal yielding seam '+str(k),
              [(-1.3,y+.08),(1.28,y-.27),(1.32,y-.55),(-1.25,y-.39)],
              2.25,E,DEEP,.13,.05,True)

def _knee(m,s,j,v):
    # Real forged anvil: broad load face, inward-sloped waist, heel and
    # flared lower foot. Each row has different width and Z profile.
    # This is a solid sculpted knee component, not an emblem/decal.
    if v=='A':
        rows=[(-16.83,1.53,-2.34),(-17.07,1.84,-2.78),(-17.34,1.72,-2.91),
              (-17.64,.92,-2.79),(-18.05,.86,-2.66),(-18.38,1.36,-2.69),(-18.67,1.12,-2.42)]
    else:
        rows=[(-16.72,1.39,-2.29),(-16.98,1.80,-2.79),(-17.39,1.82,-2.94),
              (-17.68,1.13,-2.78),(-18.11,1.04,-2.72),(-18.31,1.53,-2.68),(-18.62,1.30,-2.42)]
    rr=[]
    for y,w,zz in rows:
        rr.append((y,[(-w,-2.04),(-w,zz+.22),(-w*.57,zz),(.0,zz-.055),
                      (w*.57,zz),(w,zz+.22),(w,-2.04)]))
    _loft(m,j+' solid sculpted anvil knee',s,j,rr,[DEEP,B,M,F,B,E,DEEP],D)
    # Single bright hitting surface and a small deep cut, with no orange
    # icon moulded on top. Rear bend exposed as woven charcoal.
    _line(m,s,j,'anvil top striking bevel',[(-1.27,rows[1][0]-.07),(1.27,rows[1][0]-.07)],
          rows[1][2]-.025,L,.10)
    _line(m,s,j,'anvil neck recessed cut',[(-.46,-17.92),(.46,-17.92)],-2.72,DEEP,.12)
    _lat(m,s,j,'knee lateral axle',[(.50,-16.95),(1.24,-17.34),(.98,-17.92),(.42,-18.13),(-.34,-17.79),(-.39,-17.18)],
         2.10,B,DEEP,.15,.09)

def _shin(m,s,j,v):
    # Keep boot upper assembly clear at -20.3. Rear ankle/crease use
    # different metal and cloth placement from frontal knee.
    if v=='A':
        _loft(m,j+' swaged lower greave',s,j,[
          (-18.43,_ring(2.24,2.11,2.10,1.96,.06)),
          (-19.55,_ring(2.36,2.12,2.17,1.96,.10)),
          (-20.18,_ring(2.15,2.07,2.08,1.96,.04))],
          [DEEP,B,F,B,DEEP,D,DEEP,F,B,F,F,DEEP,D])
    else:
        for k in range(2):
            y=-18.43-k*.84
            _loft(m,j+' split telescoping calf '+str(k),s,j,[
              (y,_ring(2.30-k*.06,2.15,2.13,1.96,.06)),
              (y-.92,_ring(2.18,2.05,2.06,1.96,.05))],
              [DEEP,B,F,E,DEEP,D,DEEP,F,B,M,F,DEEP,D])
    m.box(j+' final gold collar',(s*2,-20.19,0),(4.17,.19,4.28),COP,.045,joint=j)


