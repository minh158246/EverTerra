"""Eternal Godforge — completely new sculpted wraparound forged armor concept.
Only approval-stage model and painted visual atlas; no runtime changes."""
from studio import Model
import math
from revision_hephaestus import _loft
from mastercraft_paint import Canvas
D='#222931'; SH='#27272C'; F='#3D4852'; M='#59636B'
EDGE='#7B8587'; B='#674B36'; COP='#A97A4B'; G='#C7A45C'
EMBER='#BA7C3D'; HOT='#C48848'; CLOTH='#292C33'; SIL='#ADB7B9'

def build():
    m=Model('Eternal Godforge - Olympian Artificer')
    # Broken-in forged cuirass closure, with real taper and bevel, not a
    # straight box belt and not an extraneous anvil badge.
    m.box('waist charcoal articulated liner',(0,-11.22,0),(8.20,1.48,4.50),CLOTH,.20)
    m.box('upper waist narrow flange',(0,-10.63,0),(8.48,.17,5.66),D,.055)
    for s in (-1,1):
        def q(pts):return [(s*x,y) for x,y in pts]
        m.panel('outer forged waist bevel '+str(s),q([(.32,-10.78),(2.33,-10.78),(3.81,-11.05),(4.16,-11.36),(3.64,-11.83),(.98,-11.83),(.57,-11.58)]),
          pos=-2.57,depth=.47,material=F,edge=B,bevel=.15)
        m.panel('rear belt bevel '+str(s),q([(.44,-10.82),(2.30,-10.82),(4.10,-11.12),(3.64,-11.82),(.82,-11.82)]),
          plane='back',pos=2.47,depth=.37,material=F,edge=B,bevel=.12)
        m.line('waist hammered edge '+str(s),q([(1.37,-11.65),(2.88,-11.65),(3.56,-11.38)]),pos=-2.61,width=.085,material=COP,depth=.035)
    m.panel('anvil-integrated waist clasp',[(-1.19,-10.75),(1.19,-10.75),(1.07,-11.02),(.50,-11.13),(.32,-11.38),
       (.72,-11.65),(.66,-11.81),(-.66,-11.81),(-.72,-11.65),(-.32,-11.38),(-.50,-11.13),(-1.07,-11.02)],
       pos=-2.81,depth=.37,material=COP,edge=SH,bevel=.12)
    m.panel('anvil central raised metal shoulder',[(-.92,-10.83),(.92,-10.83),(.72,-10.98),(.36,-11.13),(-.36,-11.13),(-.72,-10.98)],pos=-2.90,depth=.20,material=G,edge=B,bevel=.075)
    m.panel('anvil carved forged foot',[(-.52,-11.58),(.52,-11.58),(.57,-11.73),(-.57,-11.73)],pos=-2.88,depth=.13,material=G,edge=SH,bevel=.05)
    m.line('anvil waist recessed seam',[(-.18,-11.24),(.18,-11.24)],pos=-2.85,width=.085,material=SH,depth=.025)
    m.line('anvil striking face',[(-.95,-10.86),(.95,-10.86)],pos=-2.84,width=.078,material=G)
    for s,j in [(-1,'leg_r'),(1,'leg_l')]:
        m.box(j+' charcoal joint liner',(s*2,-16.08,0),(4.08,8.28,4.08),CLOTH,.025,joint=j)
        _thigh(m,s,j)
        _knee(m,s,j)
        _shin(m,s,j)
        _raised_secondary(m,s,j)
        _ornament(m,s,j)
    return m

def _section(w=2.20,inside=1.94,front=2.55,rear=2.18,ridge=.31):
    # Entire shell is held in 12 deep faceted surfaces. Front ridge projects
    # past the plate planes, then falls away into forged bevels and corners.
    # Every point is part of the same coherent part of protective metal.
    return [(-inside,-1.52),(-1.36,-front+.29),(-.56,-front+.06),(0.17,-front-ridge),
            (1.24,-front+.11),(w,-1.43),(w,.26),(w-.11,1.49),
            (1.26,rear),(.16,rear+.12),(-1.25,rear),(-inside,1.55)]

def _variation(y,offset):return [y+n for n in offset]
# Perimeter materials follow forged planes, not bright borders. Angled dark
# planes are separated by slate ridge material and warmer structural bevel.
CROSS=[D,F,M,F,B,SH,F,B,F,M,F,SH]
SECOND=[SH,F,M,D,B,F,SH,B,F,M,D,SH]

def _thigh(m,s,j):
    # Two large asymmetric, angular, overlapping swaged shells, with
    # varied cross sections and alternating diagonal seam elevation.
    # Bulky upper tasset wraps around the rear and sides and genuinely tapers.
    offsets=[-.08,-.14,.08,.34,.19,.15,-.08,-.31,-.04,.05,.14,.14]
    upperend=[-.03,-.12,-.22,-.44,-.32,.20,.40,.31,.13,-.03,-.09,-.12]
    _loft(m,j+' massive upper forged tasset',s,j,[
       (_variation(-12.11,offsets),_section(2.35,1.96,2.40,2.24,.20)),
       (_variation(-12.61,offsets),_section(2.88,1.97,2.57,2.29,.33)),
       (_variation(-14.88,upperend),_section(2.21,1.96,2.34,2.18,.15))],
       CROSS,SH)
    # Thin forged edge follows the lower diagonal tasset contours. It's a
    # solid metal rim on a physically separate strip, with width taper.
    low=_section(2.21,1.96,2.34,2.18,.15)
    edge=[(x*1.005,z*1.013) for x,z in low]
    _loft(m,j+' upper bevel termination',s,j,[
       (_variation(-14.71,upperend),edge),(_variation(-14.88,upperend),edge)],
       [SH,B,COP,SH,COP,EMBER,B,SH,B,COP,B,SH],SH)
    lowerstart=[.14,.10,.11,.39,.14,-.08,-.19,-.16,-.11,.03,.13,.20]
    lowerend=[.03,.06,-.12,-.25,-.16,.07,.1,.04,.0,-.08,.05,.06]
    _loft(m,j+' lower counter-sloping forged thigh',s,j,[
       (_variation(-14.82,lowerstart),_section(2.23,1.95,2.36,2.19,.22)),
       (_variation(-15.26,lowerstart),_section(2.26,1.96,2.47,2.18,.33)),
       (_variation(-16.75,lowerend),_section(2.08,1.95,2.16,2.07,.11))],
       SECOND,SH)
    # Top seam of the second forging is an actual recessed collar, hugging
    # the sloped section. It creates a visible continuous separation even
    # without the optional glow, rather than pasted surface lines.
    top=_section(2.23,1.95,2.36,2.19,.22)
    seam=[(x*1.010,z*1.014) for x,z in top]
    _loft(m,j+' recessed upper seam collar',s,j,[(_variation(-14.81,lowerstart),seam),(_variation(-15.05,lowerstart),seam)],
      [SH,COP,EMBER,COP,B,SH,EMBER,B,B,SH,B,SH],SH)
    # Warm seam on the lateral interior of the actual overlapping plate,
    # a recessed non-emissive material between two thick edges. No tubes.
    plane='right' if s>0 else 'left'
    m.panel(j+' recessed heat-treated seam _emissive_optional',[
       (-1.34,-14.64),(-.31,-14.90),(.38,-14.89),(1.40,-14.68),(1.24,-14.89),(.30,-15.09),(-.36,-15.08),(-1.23,-14.84)],
       plane=plane,pos=s*4.19,depth=.20,material=EMBER,edge=SH,bevel=.04,joint=j)
    # Complete forging marks and taper cuts are painted instead of
    # overloading each shell with a decorative attached plaque.

def _knee(m,s,j):
    # Broad flat striking face and sharp central crest, tapering downward.
    # Not a round shield or literal anvil, integrated into the shin overlap.
    rows=[(-16.42,1.45,-2.30,.10),(-16.70,1.69,-2.60,.18),
          (-17.06,1.48,-2.63,.33),(-17.64,1.11,-2.49,.31),(-18.23,.71,-2.33,.14)]
    rings=[]
    for y,w,z,r in rows:
        rings.append((y,[(-w,-1.94),(-w,z+.20),(-w*.48,z),(.05,z-r),(w*.48,z),(w,z+.20),(w,-1.94)]))
    _loft(m,j+' forged anvil crest knee',s,j,rings,[SH,F,M,F,B,SH,D],SH)
    # Upper load-bearing edge formed as a broad angled lip, matching
    # the knee section's taper; restrained champagne highlights.
    m.panel(j+' knee load edge',[(s*(2+x),y) for x,y in [
       (-1.30,-16.63),(1.31,-16.63),(1.19,-16.89),(.45,-17.00),
       (.05,-17.19),(-.43,-17.00),(-1.19,-16.89)]],
       pos=-2.77,depth=.17,material=COP,edge=SH,bevel=.055,joint=j)
    # Outer knee joint is a distinct forged shoulder, but joins smoothly
    # with main shell and leaves rear crease unblocked.
    m.panel(j+' folded lateral knee surround',[(-1.40,-16.64),(.78,-16.64),(1.20,-17.12),(.67,-17.75),(-.98,-17.90),(-1.41,-17.40)],
       plane='right' if s>0 else 'left',pos=s*4.13,depth=.27,material=F,edge=B,bevel=.11,joint=j)

def _shin(m,s,j):
    # Two tapered collars, each with a directional ridge. The lower
    # layer runs directly into the Hermes boot transition.
    offs=[.08,.05,-.06,.25,.02,-.11,-.16,-.04,.05,.11,.06,.04]
    _loft(m,j+' angular shin primary forged shell',s,j,[
       (_variation(-18.06,offs),_section(2.17,1.95,2.25,2.11,.18)),
       (_variation(-18.46,offs),_section(2.20,1.96,2.38,2.15,.26)),
       (_variation(-19.36,offs),_section(2.11,1.95,2.19,2.10,.08))],
       [SH,F,M,F,B,SH,F,B,F,M,F,SH],D)
    _loft(m,j+' tapered lower ankle shell',s,j,[
       (-19.31,_section(2.12,1.95,2.23,2.11,.13)),
       (-20.11,_section(2.06,1.95,2.15,2.06,.04))],
       [SH,F,M,D,B,SH,F,B,F,M,F,SH],D)
    m.box(j+' cool silver boot transition',(s*2,-20.16,0),(4.18,.21,4.30),'ivory_shadow',.045,joint=j)
    m.box(j+' bronze lower seam',(s*2,-20.25,0),(4.22,.09,4.34),COP,.025,joint=j)

def _surface_ribbon(m,j,name,pts,plane,mat,width=.11,depth=.065):
    """Fit a physically sculpted low-profile metal strip to existing shell planes."""
    axes={'front':(0,1,2,-1),'back':(0,1,2,1),'left':(2,1,0,-1),'right':(2,1,0,1)}
    u,v,n,sg=axes[plane]
    faces=[f.v for f in m.faces if f.joint==j and 'liner' not in f.name]
    def hit(p):
        x,y=p; candidates=[]
        for t in faces:
            a,b,c=t; ax,ay=float(a[u]),float(a[v]); bx,by=float(b[u]),float(b[v]);cx,cy=float(c[u]),float(c[v])
            den=(by-cy)*(ax-cx)+(cx-bx)*(ay-cy)
            if abs(den)<1e-8: continue
            w0=((by-cy)*(x-cx)+(cx-bx)*(y-cy))/den
            w1=((cy-ay)*(x-cx)+(ax-cx)*(y-cy))/den
            w2=1-w0-w1
            if min(w0,w1,w2)>=-1e-5:
                candidates.append(w0*float(a[n])+w1*float(b[n])+w2*float(c[n]))
        if not candidates:return None
        z=(max(candidates) if sg>0 else min(candidates))
        out=[0.,0.,0.];out[u]=x;out[v]=y;out[n]=z
        return out
    for a,b in zip(pts,pts[1:]):
        dx,dy=b[0]-a[0],b[1]-a[1]; lens=math.hypot(dx,dy)
        if lens<1e-6:continue
        perp=(-dy/lens*width*.5,dx/lens*width*.5)
        steps=max(1,int(math.ceil(lens/.30)))
        for i in range(steps):
            rows=[]
            for t in (i/steps,(i+1)/steps):
                x,y=a[0]+dx*t,a[1]+dy*t
                row=[hit((x+q*perp[0],y+q*perp[1])) for q in (-1,1)]
                if any(r is None for r in row):break
                rows.append(row)
            if len(rows)!=2:continue
            base=[rows[0][0],rows[0][1],rows[1][1],rows[1][0]]
            top=[r.copy() for r in base]
            for r in top:r[n]+=sg*depth
            norm=[0.,0.,0.];norm[n]=sg
            m._poly3(j+' '+name,top,mat,j,norm)
            for i in range(4):
                ii=(i+1)%4
                m._poly3(j+' '+name,(base[i],base[ii],top[ii],top[i]),B,j)

def _raised_secondary(m,s,j):
    # Full double-sided sculpted tapered metal overlays follow existing
    # shell geometry, but have a separate shaped crown and bevel: they
    # read as an actual second forging, not mere gold decoration.
    def sculpt(name,rows,plane,mats):
        u,v,n,sg={'front':(0,1,2,-1),'back':(0,1,2,1),'left':(2,1,0,-1),'right':(2,1,0,1)}[plane]
        source=[f.v for f in m.faces if f.joint==j and 'liner' not in f.name]
        def hit(x,y):
            found=[]
            for a,b,c in source:
                ax,ay=a[u],a[v];bx,by=b[u],b[v];cx,cy=c[u],c[v]
                den=(by-cy)*(ax-cx)+(cx-bx)*(ay-cy)
                if abs(den)<1e-9:continue
                wa=((by-cy)*(x-cx)+(cx-bx)*(y-cy))/den
                wb=((cy-ay)*(x-cx)+(ax-cx)*(y-cy))/den
                wc=1-wa-wb
                if min(wa,wb,wc)>=-1e-6:found.append(wa*a[n]+wb*b[n]+wc*c[n])
            if not found:return None
            q=[0.,0.,0.];q[u]=x;q[v]=y;q[n]=max(found) if sg>0 else min(found)
            return q
        rr=[];bb=[]
        for idx,(center,y,w,ridge) in enumerate(rows):
            row=[];base=[]
            for frac,h in [(-1,.045),(-.72,.16),(-.12,ridge),(.55,ridge*.72),(1,.045)]:
                pt=hit(center+frac*w,y)
                if pt is None:return
                base.append(pt.copy())
                pt[n]+=sg*h
                row.append(pt)
            rr.append(row);bb.append(base)
        norm=[0.,0.,0.];norm[n]=sg
        for k in range(len(rr)-1):
            for i in range(4):
                m._poly3(j+' '+name,[rr[k][i],rr[k][i+1],rr[k+1][i+1],rr[k+1][i]],mats[i],j,norm)
        # Metal edges visibly merge into the parent surface; shell is not
        # a detached board. Reverse cap normals inferred by the renderer.
        for k in (0,len(rr)-1):
            for i in range(4):
                m._poly3(j+' '+name,[rr[k][i],rr[k][i+1],bb[k][i+1],bb[k][i]],B,j)
        for k in range(len(rr)-1):
            for i in (0,4):
                m._poly3(j+' '+name,[rr[k][i],rr[k+1][i],bb[k+1][i],bb[k][i]],B,j)
    # The frontal outer thigh is capped by elongated chiselled bronze-
    # steel armour. A broad warm-bevel side face rolls into a second,
    # shorter raised flank forging. No plane-shaped decorative plaques.
    sculpt('upper outer thigh raised forged blade',[
        (s*(2+.98),-12.32,.55,.14),
        (s*(2+1.16),-12.74,.63,.24),
        (s*(2+1.04),-13.43,.48,.24),
        (s*(2+.80),-13.96,.32,.20),
        (s*(2+.53),-14.35,.11,.10)],
        'front',[COP,M,F,B] if s>0 else [B,F,M,COP])
    side='right' if s>0 else 'left'
    sculpt('outer hip raised secondary forging',[
        (-.75,-12.49,.58,.12),(-.58,-12.93,.79,.20),(-.37,-13.53,.69,.21),(-.10,-14.02,.38,.12),(.06,-14.30,.16,.09)],
        side,[COP,F,M,B])
    # Smaller counter-sloping lower forging has less ornament and rests
    # directly over the actual lower plate. It gives the knee continuity.
    sculpt('lower secondary tapered steel forging',[
        (s*(2+.83),-15.14,.43,.11),(s*(2+.82),-15.54,.43,.19),
        (s*(2+.61),-16.04,.32,.16),(s*(2+.32),-16.45,.12,.07)],
        'front',[B,M,F,COP] if s>0 else [COP,F,M,B])
    sculpt('knee raised forged central rib',[
        (s*2,-16.93,.41,.11),(s*2,-17.19,.36,.17),(s*2,-17.58,.24,.13),(s*2,-17.96,.10,.08)],
        'front',[COP,M,F,B] if s>0 else [B,F,M,COP])

def _ornament(m,s,j):
    p=lambda pts:[(s*(2+x),y) for x,y in pts]
    _surface_ribbon(m,j,'outer tasset gilded load rib',p([(1.30,-12.42),(1.43,-12.99),(1.29,-13.58),(.98,-14.17),(.77,-14.43)]),
        'front',COP,.115,.047)
    _surface_ribbon(m,j,'inner tasset champagne rib',p([(-1.28,-12.44),(-1.16,-13.08),(-1.03,-13.59),(-.66,-14.30)]),
        'front',G,.115,.052)
    _surface_ribbon(m,j,'counter-forged lower seam rib',p([(1.10,-15.10),(1.05,-15.54),(.78,-16.10),(.57,-16.48)]),
        'front',COP,.095,.046)
    _surface_ribbon(m,j,'lower inside subtle ridge',p([(-1.07,-15.18),(-.94,-15.77),(-.67,-16.38)]),
        'front',B,.13,.052)
    _surface_ribbon(m,j,'chased hammer mark sombre metal',p([(-.81,-13.03),(-.29,-13.03),(-.29,-13.30),(-.53,-13.30),(-.53,-13.84)]),
        'front',SH,.13,.042)
    _surface_ribbon(m,j,'chased hammer lower amber recessed edge _emissive_optional',p([(-.77,-13.12),(-.34,-13.12),(-.34,-13.26),(-.49,-13.26),(-.49,-13.75)]),
        'front',EMBER,.061,.055)
    side='right' if s>0 else 'left'
    _surface_ribbon(m,j,'flared hip chamfer',[(-1.16,-12.48),(-.60,-12.58),(.27,-12.64),(1.12,-12.86),(1.43,-13.21)],
        side,COP,.14,.055)
    _surface_ribbon(m,j,'outer hip chased Greek meander',[(-.99,-13.18),(-.29,-13.18),(-.29,-13.54),(.33,-13.54),(.33,-13.18),(.85,-13.18)],
        side,SH,.12,.04)
    _surface_ribbon(m,j,'outer hip dark amber inlay _emissive_optional',[(-.93,-13.25),(-.35,-13.25),(-.35,-13.48),(.40,-13.48),(.40,-13.25),(.78,-13.25)],
        side,EMBER,.06,.052)
    _surface_ribbon(m,j,'rear tapered tendon rib',p([(-.94,-12.67),(-.73,-13.34),(-.21,-14.18)]),
        'back',COP,.125,.055)
    _surface_ribbon(m,j,'rear forged ridge',p([(.78,-12.68),(.96,-13.30),(.91,-13.80),(.62,-14.10)]),
        'back',B,.14,.052)
    _surface_ribbon(m,j,'rear lower copper seam rib',p([(-.79,-15.12),(-.55,-15.81),(-.26,-16.22)]),
        'back',COP,.115,.05)
    _surface_ribbon(m,j,'knee anvil ridge bright facet',p([(-.30,-16.99),(-.06,-17.26),(-.12,-17.65)]),
        'front',G,.10,.055)
    _surface_ribbon(m,j,'shin tapered forged highlight',p([(.91,-18.55),(.72,-18.92),(.58,-19.23),(.30,-19.86)]),
        'front',COP,.095,.045)
    _surface_ribbon(m,j,'rear lower heel seam',p([(-.91,-18.55),(-.62,-18.84),(.61,-18.92)]),
        'back',B,.095,.042)

def paint(path):
    c=Canvas(cy=-15.3)
    for side in ('front','back'):
        c.rect(side,(-4.10,-10.57),(4.10,-10.76),145)
        for s in (-1,1):
            def p(ps):return [(s*(2+x),y) for x,y in ps]
            def poly(ps,v):c.poly(side,p(ps),v)
            def line(ps,v,w=1):c.line(side,p(ps),v,w)
            # Individually painted swaged planes and metal shoulder ridge,
            # carefully stepping at pixel scale rather than smooth gradient.
            poly([(-1.49,-12.38),(-.80,-12.31),(-.44,-12.62),(-.50,-13.14),(-1.06,-13.43),(-1.44,-13.14)],(151,157,164))
            poly([(-.25,-12.51),(.30,-12.24),(.55,-12.53),(.39,-13.43),(.23,-14.42),(-.05,-14.28),(-.16,-13.64)],(160,164,169))
            poly([(.58,-12.79),(1.29,-12.63),(1.49,-13.22),(1.23,-13.96),(.79,-14.24),(.63,-13.85)],(105,111,117))
            line([(-1.37,-14.49),(-.53,-14.87),(.12,-15.03),(.82,-14.85),(1.42,-14.28)],(150,135,111))
            line([(-1.39,-14.66),(-.55,-15.03),(.12,-15.19),(.81,-15.01),(1.40,-14.48)],98)
            poly([(-1.31,-15.07),(-.57,-15.19),(-.36,-15.56),(-.64,-16.18),(-1.15,-16.05)],145)
            poly([(-.26,-15.36),(.29,-15.12),(.49,-15.36),(.26,-16.28),(.07,-16.56),(-.08,-16.02)],159)
            poly([(.53,-15.23),(1.18,-15.08),(1.28,-15.65),(.74,-16.28),(.52,-16.32)],104)
            for px,py in [(-.91,-12.77),(.91,-13.17),(-.79,-15.54)]:
                poly([(px-.18,py),(px+.17,py),(px+.17,py-.13),(px-.09,py-.13)],(156,150,139))
                line([(px-.15,py-.20),(px+.16,py-.20)],106)
            # Restrained recessed forge sign, deliberately offset at
            # either upper front or rear metal crest. No added geometry.
            if side=='front':
                line([(-1.13,-13.06),(-.67,-13.06),(-.67,-13.32),(-.85,-13.32),(-.85,-13.80)],93)
                line([(-1.10,-12.98),(-.69,-12.98)],157)
            else:
                line([(-1.04,-12.93),(-.66,-12.93),(-.66,-13.44),(-.18,-13.44),(-.18,-14.19)],99)
                line([(-1.04,-12.83),(-.60,-12.83),(-.60,-13.35)],157)
            poly([(-1.05,-16.88),(-.33,-16.70),(.03,-17.10),(-.21,-17.71),(-.67,-17.47),(-.98,-17.13)],155)
            poly([(.28,-17.11),(1.22,-16.90),(.99,-17.39),(.46,-17.92),(.19,-17.66)],101)
            poly([(-1.28,-18.36),(-.62,-18.39),(-.43,-18.66),(-.77,-19.14),(-1.14,-19.02)],147)
            poly([(-.20,-18.45),(.36,-18.34),(.48,-18.66),(.20,-19.22),(-.04,-19.12)],159)
            line([(-1.10,-19.21),(-.40,-19.41),(.34,-19.30),(1.17,-19.13)],108)
            line([(-1.22,-19.42),(-.62,-19.60),(-.25,-19.52)],154)
    for side in ('right','left'):
        c.poly(side,[(-1.53,-12.50),(-.64,-12.36),(.56,-12.60),(.33,-12.86),(-.53,-12.69),(-1.50,-12.88)],153)
        c.poly(side,[(.53,-13.03),(1.47,-13.06),(1.56,-13.58),(.99,-14.01),(.63,-13.71)],109)
        c.line(side,[(-1.34,-14.57),(-.31,-14.83),(.38,-14.82),(1.40,-14.61)],158)
        c.line(side,[(-1.23,-14.84),(-.36,-15.08),(.30,-15.09),(1.24,-14.89)],104)
        c.poly(side,[(-1.42,-15.27),(-.61,-15.18),(-.34,-15.43),(-.72,-16.14),(-1.17,-15.89)],145)
        c.line(side,[(-1.14,-16.93),(.47,-16.85),(1.02,-17.25)],157)
        c.line(side,[(-1.20,-18.52),(.45,-18.52),(1.19,-18.82)],151)
    c.save(path)





