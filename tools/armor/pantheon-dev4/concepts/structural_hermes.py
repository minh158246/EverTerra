"""Hermes Structural Redesign: original faceted shell and swept 3D feathers.

Dark inner armored boot supports a continuous sculpted bronze/silver exoshell.
Concept-review mesh and 256px atlas only, no game integration.
"""
import math
import studio
import numpy as np
from mastercraft_paint import Canvas

GOLD='gold'; EDGE='gold_edge'; SHADOW='gold_shadow'
IVORY='ivory'; SILVER='silver'; DARK='silver_shadow'
NAVY='navy'; BLUE='wind_blue'

class SculptedBoot:
    def __init__(self,m,side):
        self.m=m;self.s=side;self.cx=side*2.075
        self.j='leg_l' if side>0 else 'leg_r'
        self.n=f'hermes_structural_{self.j}_'
    def transform(self,p):
        return np.array((self.cx+self.s*p[0],p[1],p[2]),float)
    def tri(self,n,pts,material,normal=None):
        nn=None if normal is None else np.array((normal[0]*self.s,normal[1],normal[2]))
        self.m._tri(self.n+n,[self.transform(p) for p in pts],material,self.j,nn)
    def mesh_loft(self,n,sections,materials,axis,cap_start=True,cap_end=True):
        """Cross sections connected along chosen axis. Real continuous
        3D volume; face colours authored by structural surface."""
        rs=[np.asarray(sec,float) for sec in sections]
        for i,(a,b) in enumerate(zip(rs,rs[1:])):
            col=materials[min(i,len(materials)-1)]
            if isinstance(col,str): col=[col]*len(a)
            mid=(a.mean(0)+b.mean(0))*.5
            for k in range(len(a)):
                t=(k+1)%len(a);q=[a[k],a[t],b[t],b[k]]
                nor=np.mean(q,axis=0)-mid
                self.tri(n,[q[0],q[1],q[2]],col[k],nor)
                self.tri(n,[q[0],q[2],q[3]],col[k],nor)
        for end,cap in ((0,cap_start),(-1,cap_end)):
            if not cap:continue
            a=rs[end];nrm=np.zeros(3);nrm[axis]=(-1 if end==0 else 1)*np.sign(rs[-1][0,axis]-rs[0][0,axis])
            mat=materials[0 if end==0 else -1]
            if not isinstance(mat,str):mat=mat[0]
            for k in range(1,len(a)-1):self.tri(n,[a[0],a[k],a[k+1]],mat,nrm)
        self.m.parts.append((self.n+n,self.j))
    def ring(self,y,w,zf,zb,c):
        # Shaped toe planform: narrower front tip, broader forefoot near the
        # vanilla foot, swept sides and narrowed rounded-looking heel.
        return [(-w*.77,y,zf),(w*.77,y,zf),(w*.98,y,zf+c),
                (w,y,-1.39),(w,y,.94),(w*.90,y,zb-.29),
                (w*.64,y,zb),(-w*.64,y,zb),(-w*.9,y,zb-.29),
                (-w,y,.94),(-w,y,-1.39),(-w*.98,y,zf+c)]
    def toe_section(self,z,y0,y1,w,cut):
        # Convex cross section from side to elevated instep ridge. An actual
        # sculpture rather than a rectangular box with a gold sticker.
        return [(-w*.77,y0,z),(w*.77,y0,z),(w,y0+.18,z),(w,y1-cut,z),
                (w*.61,y1,z),(0,y1+.045,z),(-w*.61,y1,z),(-w,y1-cut,z),(-w,y0+.18,z)]
    def panel(self,n,pts,plane,pos,mat,depth=.12,edge='silver_shadow',bevel=.05):
        if plane in ('front','back','top','bottom'):
            pts=[(self.cx+self.s*x,y) for x,y in pts]
        if plane=='outer':plane='right' if self.s>0 else 'left';pos*=self.s
        self.m.panel(self.n+n,pts,plane,pos,depth,mat,edge,bevel,self.j)
    def line(self,n,pts,plane,pos,mat,width=.08,depth=.022):
        if plane in('front','back','top','bottom'):pts=[(self.cx+self.s*x,y) for x,y in pts]
        if plane=='outer':plane='right' if self.s>0 else 'left';pos*=self.s
        self.m.line(self.n+n,pts,plane,pos,width,mat,depth,self.j)
    def side_dome(self,n,outline,rim_x,crest_x,crest,facets):
        """Swept clamshell side protection with physically raised center ridge.
        x values are local outward distances. No flat circular hinge badge."""
        ring=[np.array((rim_x,y,z)) for z,y in outline]
        mid=np.array((crest_x,crest[1],crest[0]))
        # Front dome triangulated as deliberate radial elongated facets.
        for i,p in enumerate(ring):
            q=ring[(i+1)%len(ring)]
            self.tri(n,[p,q,mid],facets[i%len(facets)],(1,0,0))
        back=[p-np.array((.23,0,0)) for p in ring]
        for i,p in enumerate(ring):
            k=(i+1)%len(ring)
            outward=(p+ring[k])*.5-mid
            self.tri(n,[p,back[i],back[k]],'gold_shadow',outward)
            self.tri(n,[p,back[k],ring[k]],'gold_shadow',outward)
        self.m.parts.append((self.n+n,self.j))
    def greave(self):
        # A fitted midnight-blue armoured sock reaches through the opening;
        # no blocky exposed corners at the instep or rear. Decorative outer
        # armour narrows while this subtle dark substrate retains coverage.
        def ankle_ring(y,w,zf,zb,c):
            return [(-w+c,y,zf),(w-c,y,zf),(w,y,zf+c),(w,y,zb-c),(w-c,y,zb),
                    (-w+c,y,zb),(-w,y,zb-c),(-w,y,zf+c)]
        self.mesh_loft('underboot',[
            ankle_ring(-24.09,2.08,-2.10,2.09,.14),
            ankle_ring(-22.48,2.09,-2.10,2.10,.16),
            ankle_ring(-20.11,2.10,-2.11,2.11,.16)],
            ['navy_shadow','navy'],1)
        # Low sculpted outsole / antique thin gold welt. True front taper
        # and heel spring rather than layered straight rectangular sole.
        self.mesh_loft('sole_shell',[
            self.ring(-24.45,2.01,-2.98,2.03,.35),
            self.ring(-24.36,2.11,-3.08,2.16,.34),
            self.ring(-24.16,2.14,-3.12,2.20,.36),
            self.ring(-24.06,2.11,-3.07,2.18,.36)],
            ['navy_shadow','silver_shadow','gold_shadow'],1)
        self.mesh_loft('thin_sole_welt',[
            self.ring(-24.065,2.10,-3.07,2.18,.36),
            self.ring(-23.98,2.12,-3.07,2.18,.35),
            self.ring(-23.92,2.08,-3.02,2.16,.35)],
            ['gold','silver_shadow'],1)
        # Toe constructed longitudinally, narrowing front in plan and rising
        # as an elegant shell ramp to the ankle. Rounded-looking stepped
        # bevels remain Minecraft-native and broad enough to cover the foot.
        self.mesh_loft('faceted_toe_cap',[
            self.toe_section(-3.04,-24.00,-23.40,1.62,.17),
            self.toe_section(-2.86,-23.99,-23.10,1.86,.20),
            self.toe_section(-2.51,-23.98,-22.89,2.07,.23),
            self.toe_section(-2.07,-23.98,-22.62,2.11,.22),
            self.toe_section(-1.63,-23.98,-22.36,2.08,.19)],
            [['silver_shadow','gold_shadow','silver_shadow','silver','ivory','ivory','silver','silver_shadow','silver_shadow'],
             ['silver_shadow','gold_shadow','silver_shadow','silver_edge','ivory','ivory','silver_edge','silver_shadow','silver_shadow'],
             ['silver_shadow','silver_shadow','silver','silver_edge','ivory','ivory','silver_edge','silver','silver_shadow'],
             ['silver_shadow','silver_shadow','silver','ivory','ivory','ivory','ivory','silver','silver_shadow']],2)
        # A taller tapered Greek greave plate is forged as one bent shell.
        # The actual underlying sections shape the instep and front, so the
        # front finish is a continuous polished plane rather than a badge.
        self.mesh_loft('greave_outer_shell',[
            ankle_ring(-22.71,2.12,-2.26,2.17,.31),
            ankle_ring(-22.29,2.15,-2.40,2.24,.34),
            ankle_ring(-21.46,2.15,-2.28,2.22,.28),
            ankle_ring(-20.47,2.12,-2.15,2.16,.25),
            ankle_ring(-20.19,2.15,-2.18,2.18,.26)],
            [['ivory','silver_edge','silver_shadow','silver_shadow','silver','silver_shadow','silver_shadow','silver_edge'],
             ['ivory','silver_edge','silver','silver_shadow','silver','silver_shadow','silver','silver_edge'],
             ['ivory','silver','navy','silver_shadow','silver','silver_shadow','navy','silver'],
             ['gold_shadow','gold','silver_shadow','gold_shadow','silver','gold_shadow','silver_shadow','gold']],1)
        # Raised front ankle crest with an integrated bevel. Midnight blue
        # side inset is BRACKETED by forged metal, not painted over a box.
        for s in(-1,1):
            self.panel(f'ankle_side_cut_in_{s}',[(s*1.80,-20.38),(s*1.39,-20.34),
                 (s*.94,-20.90),(s*1.13,-21.45),(s*1.68,-21.93),(s*1.81,-21.37)],
                 'front',-2.41,'navy',.21,'silver_shadow',.047)
            # Lower bevel panel supports the central crest and tapers toward
            # toe. The shadowed recess remains visible between these plates.
            self.panel(f'ankle_lower_gold_lip_{s}',[(s*1.84,-21.48),(s*1.55,-21.49),
                 (s*.89,-22.02),(s*.36,-22.45),(s*.54,-22.62),(s*1.29,-22.24),
                 (s*1.78,-21.88)],'front',-2.51,'gold_shadow',.23,'gold_shadow',.05)
            self.panel(f'ankle_lower_silver_lip_{s}',[(s*1.70,-21.57),(s*1.52,-21.58),
                 (s*.99,-22.05),(s*.52,-22.44),(s*.62,-22.49),(s*1.23,-22.15),
                 (s*1.67,-21.84)],'front',-2.58,'silver',.14,'gold_edge',.038)
        # True faceted crest faces: paired slope planes meet along a narrow
        # central ridge, and a gold bevel follows the whole raised shape.
        rim=np.asarray([(-1.20,-20.41,-2.34),(-.65,-20.29,-2.31),(0,-20.12,-2.40),
                 (.65,-20.29,-2.31),(1.20,-20.41,-2.34),(1.29,-21.32,-2.46),
                 (.86,-21.99,-2.52),(0,-22.51,-2.48),(-.86,-21.99,-2.52),(-1.29,-21.32,-2.46)])
        inner=rim.copy()
        inner[:,0]*=.85; inner[:,1]=-21.25+(inner[:,1]+21.25)*.88
        inner[:,2]-=.13
        for i in range(len(rim)):
            j=(i+1)%len(rim)
            self.tri('crest_gold_bevel',[rim[i],rim[j],inner[j]],'gold_shadow',(0,0,-1))
            self.tri('crest_gold_bevel',[rim[i],inner[j],inner[i]],'gold',(0,0,-1))
        # Front shell's centre ridge is physically proud; seven panels create
        # an elongated sculpted Greek greave instead of a flat insignia.
        keel=np.asarray([(0,-20.32,-2.60),(0,-21.32,-2.76),(0,-22.30,-2.58)])
        for i in range(len(inner)):
            j=(i+1)%len(inner)
            a,b=inner[i],inner[j]
            y=(a[1]+b[1])*.5;k=keel[0] if y>-20.83 else (keel[1] if y>-21.83 else keel[2])
            # Split surfaces at the actual centreline, rich but restrained silver.
            col='ivory' if (a[0]+b[0])<=0 else 'silver'
            self.tri('crest_sculpted_face',[a,b,k],col,(0,0,-1))
        self.tri('crest_ridge_l',[keel[0],keel[1],inner[0]],'ivory',(0,0,-1))
        self.tri('crest_ridge_r',[keel[0],inner[4],keel[1]],'silver_edge',(0,0,-1))
        self.tri('crest_ridge_l',[keel[1],keel[2],inner[8]],'ivory',(0,0,-1))
        self.tri('crest_ridge_r',[keel[1],inner[6],keel[2]],'silver',(0,0,-1))
        self.panel('shin_sapphire_crest',[(0,-20.82),(.085,-21.04),(0,-21.25),(-.085,-21.04)],
             'front',-2.785,'wind_blue',.18,'gold_shadow',.022)
        # Heel is shaped protection, strongly visible from the back.
        self.side_dome('ankle_clamshell',
             [(-1.91,-22.94),(-1.83,-21.59),(-1.23,-20.48),(-.36,-20.28),
              (.39,-20.49),(1.36,-20.89),(1.89,-21.60),(1.72,-22.72),
              (.91,-23.48),(-.61,-23.57)],2.24,2.53,(-.10,-21.83),
             ['silver_shadow','silver','ivory','ivory','silver','silver','silver_shadow','silver_shadow','gold_shadow','silver'])
        self.panel('rear_heel_shell',[(-1.66,-20.48),(1.66,-20.48),(1.82,-21.72),(1.51,-22.57),
             (.98,-23.42),(-.98,-23.42),(-1.51,-22.57),(-1.82,-21.72)],
             'back',2.31,'silver',.23,'gold_shadow',.072)
        self.panel('rear_heel_navy_inset',[(-1.39,-20.70),(1.39,-20.70),(1.48,-21.44),(.98,-22.32),
             (-.98,-22.32),(-1.48,-21.44)],'back',2.42,'navy',.14,'silver_shadow',.055)
        self.panel('rear_heel_ridge',[(-.50,-20.77),(.50,-20.77),(.54,-22.18),(0,-23.30),(-.54,-22.18)],
             'back',2.50,'ivory',.15,'gold_shadow',.05)
        self.line('rear_wind_etch',[(0,-21.55),(0,-22.58)],'back',2.54,'wind_blue',.09,.025)
        # Small carved underside marks, only visible when lifted.
        for i,z in enumerate((-1.83,-.68,.47,1.41)):
            self.panel(f'sole_carved_tread_{i}',[(-1.43,z-.13),(0,z+.03),(1.43,z-.13),
                 (1.36,z+.06),(0,z+.24),(-1.36,z+.06)],'bottom',-24.46,'silver_shadow',.06,'navy_shadow',.02)

    def sculpted_feather(self,n,root,tip,width,depth,material,bend):
        """A real 3D curved feather volume with variable kite cross sections;
        broad blade root, ridge, narrowed rounded stepped tip, no blade spike.
        root/tip = local outward X,Y,Z; separate feathers can articulate later."""
        r=np.asarray(root,float);t=np.asarray(tip,float);v=t-r
        vv=v.copy();vv[0]=0;vv/=np.linalg.norm(vv)
        # Width direction lies in Y/Z but rotates gently along feather.
        lat=np.array((0.,-vv[2],vv[1]))
        xvec=np.array((1.,0.,0.))
        secs=[]
        shapes=[(0,.32,.62),(.13,.76,1.0),(.34,1.0,1.0),(.58,.97,.82),
                (.80,.61,.57),(.94,.33,.34),(1,.12,.18)]
        for u,w,th in shapes:
            ctr=r+v*u+xvec*(bend*math.sin(math.pi*u))+lat*(.12*math.sin(math.pi*u))
            # Rotating plane raises the leading edge and visibly introduces
            # curved depth. Wide face is defined by quill, not flat polygon.
            angle=math.radians(8+18*u)
            a=lat*math.cos(angle)+xvec*math.sin(angle)
            b=xvec*math.cos(angle)-lat*math.sin(angle)
            hw=width*.5*w;hd=depth*th
            secs.append([ctr-a*hw,ctr-b*hd*.5-a*hw*.44,ctr-b*hd*.42+a*hw*.39,
                 ctr+a*hw,ctr+b*hd*.64+a*hw*.48,ctr+b*hd,ctr+b*hd*.77-a*hw*.52])
        cols=['silver_shadow','silver_shadow','silver_shadow','silver','ivory','silver_edge','silver_shadow']
        if material=='gold':cols=['gold_shadow','gold_shadow','gold_shadow','gold','gold_edge','gold','gold_shadow']
        elif material=='silver':cols=['silver_shadow','silver_shadow','silver_shadow','silver','silver_edge','ivory','silver_shadow']
        self.mesh_loft(n,secs,[cols]*6,2)
        # Raised spine is already modeled as the diamond center; material
        # strip near ridge makes a quiet highlight rather than extra sticks.

    def wing(self):
        # Upward/backward primary feathers curve in depth and also fan out
        # outward by about 0.72 units; tips read in three-quarter/front view.
        # Shape and dimensions differ deliberately from the previous flat fan.
        prim=[
           ((2.30,-22.78,.16),(2.94,-22.69,4.48),.79,.19,'silver',.15),
           ((2.34,-22.51,.08),(3.14,-21.68,5.45),.94,.22,'ivory',.20),
           ((2.38,-22.24,-.02),(3.19,-20.46,5.62),1.01,.24,'ivory',.22),
           ((2.42,-21.99,-.13),(3.27,-19.18,4.98),.97,.22,'silver',.20),
           ((2.46,-21.77,-.25),(3.26,-17.98,3.90),.90,.22,'ivory',.16)]
        cover=[
           ((2.47,-22.55,-.37),(3.29,-22.09,2.58),.80,.22,'silver',.16),
           ((2.48,-22.24,-.45),(3.34,-20.89,2.84),.84,.23,'silver',.16),
           ((2.49,-21.90,-.43),(3.28,-19.65,2.07),.76,.21,'ivory',.15)]
        for i,(r,t,w,d,mat,b) in enumerate(prim):
            self.sculpted_feather(f'wing_primary_{i+1}',r,t,w,d,mat,b)
        for i,(r,t,w,d,mat,b) in enumerate(cover):
            self.sculpted_feather(f'wing_secondary_{i+1}',r,t,w,d,mat,b)
        # Three sculpted golden miniature cover feathers are actual hinge
        # leaves emerging from the clamshell shape, exposing no round gear.
        self.side_dome('wing_integrated_gold_root',
            [(-1.18,-22.70),(-1.06,-22.04),(-.61,-21.41),(-.10,-20.98),
             (.46,-21.06),(.94,-21.49),(1.18,-21.99),(.76,-22.42),
             (.12,-22.87),(-.52,-23.04)],2.38,2.90,(-.22,-21.93),
             ['gold_shadow','gold','gold_edge','gold','gold_edge','gold','gold_shadow','gold_shadow','gold','gold_shadow'])
        for i,(r,t,w,d,mat,b) in enumerate([
           ((2.67,-22.58,-.72),(3.29,-22.02,.92),.73,.22,'gold',.10),
           ((2.69,-22.27,-.78),(3.26,-21.11,.73),.69,.21,'gold',.09),
           ((2.68,-21.94,-.78),(3.15,-20.78,.08),.61,.19,'gold',.08)]):
            self.sculpted_feather(f'wing_gold_hinge_leaf_{i+1}',r,t,w,d,mat,b)
        # A tiny cyan-blue inlay in the formed ankle shell near the leaf root.
        self.panel('clamshell_wind_inlay',[(-.96,-21.68),(-.65,-21.43),(-.43,-21.36),(-.52,-21.64),(-.79,-21.84)],
             'outer',4.68,'wind_blue',.11,'gold_shadow',.026)

def build():
    m=studio.Model('Hermes / Sculpted Celestial Talaria')
    for s in(-1,1):
        b=SculptedBoot(m,s);b.greave();b.wing()
    # Controlled pearlescent metal with champagne gold and deep blue.
    palette={'gold':'#BE9C63','gold_edge':'#E4CEA0','gold_shadow':'#82674B',
             'ivory':'#E4E3DC','silver':'#B6C1CD','silver_edge':'#E3E9E8',
             'silver_shadow':'#637383','navy':'#293D53','navy_shadow':'#1D2B3C',
             'wind_blue':'#83ADC0'}
    for f in m.faces:
        if f.mat in palette:f.rgb=studio.color(palette[f.mat])
    return m

def paint(path):
    c=Canvas(cy=-21.5)
    # Shaped silver fields with painted chamfer creases and warm gold
    # highlights. Only a handful of purposeful pixel clusters.
    for plane in ('front','back'):
        for cx in(-2.075,2.075):
            def p(ps):return [(cx+x,y) for x,y in ps]
            if plane=='front':
                c.poly(plane,p([(-1.62,-20.53),(-.85,-20.47),(-.62,-20.91),(-1.08,-21.24),(-1.56,-21.59)]),(148,152,155))
                c.poly(plane,p([(.62,-21.56),(1.47,-21.37),(1.59,-21.57),(1.03,-22.12),(.45,-22.27)]),(110,120,133))
                c.line(plane,p([(-1.56,-20.62),(-1.43,-21.47),(-1.00,-22.04)]),(155,158,156),1)
                c.line(plane,p([(-.55,-22.30),(0,-22.46),(.55,-22.30)]),(149,140,124),1)
                c.poly(plane,p([(-1.49,-23.39),(-1.03,-23.23),(-.67,-23.51),(-1.23,-23.70)]),(150,153,156))
                c.poly(plane,p([(.39,-23.51),(1.58,-23.49),(1.64,-23.71),(.83,-23.80)]),(114,123,133))
            else:
                c.poly(plane,p([(-1.30,-20.70),(-.67,-20.76),(-.56,-21.48),(-1.16,-21.79),(-1.41,-21.61)]),(145,149,153))
                c.poly(plane,p([(.78,-22.09),(1.44,-21.89),(1.32,-22.63),(.93,-23.08),(.59,-23.2)]),(111,121,132))
                c.line(plane,p([(-1.48,-21.07),(-1.47,-22.13),(-.89,-23.12)]),(152,155,153),1)
                c.line(plane,p([(-.79,-23.30),(0,-23.44),(.79,-23.30)]),(151,142,126),1)
            c.line(plane,p([(-1.52,-24.02),(-.75,-24.02),(.29,-24.02)]),(155,144,124),1)
    for plane in ('left','right'):
        # The sloping clamshell and its champagne leaf ridge are painted
        # in broad tonal groups, not noisy repeated texture.
        c.poly(plane,[(-1.81,-21.51),(-1.25,-20.65),(-.71,-20.46),(-.48,-20.83),(-.90,-21.28),(-1.52,-21.72)],(144,149,151))
        c.poly(plane,[(-1.55,-22.86),(-.71,-22.46),(.12,-22.81),(.83,-23.30),(-.54,-23.49)],(112,120,130))
        c.poly(plane,[(-.88,-22.41),(-.58,-21.82),(-.08,-21.26),(.18,-21.35),(-.18,-21.96),(-.57,-22.54)],(153,144,126))
        c.poly(plane,[(-.25,-22.61),(.04,-22.18),(.62,-21.72),(.85,-21.91),(.54,-22.37),(.08,-22.74)],(116,109,101))
        c.line(plane,[(-.80,-22.22),(-.50,-21.78),(-.13,-21.34)],(156,147,128),1)
        c.line(plane,[(-1.84,-24.02),(-.73,-24.02),(.24,-24.02)],(151,142,125),1)
        # Distal vane barbs: silver ridges and two tiny diagonal etches per
        # primary, projected from the authored feather's actual centerline.
        paths=[((.16,-22.78),(4.48,-22.69),.79),
               ((.08,-22.51),(5.45,-21.68),.94),
               ((-.02,-22.24),(5.62,-20.46),1.01),
               ((-.13,-21.99),(4.98,-19.18),.97),
               ((-.25,-21.77),(3.90,-17.98),.90)]
        for r,t,w in paths:
            dz,dy=t[0]-r[0],t[1]-r[1];L=math.hypot(dz,dy);uz,uy=-dy/L,dz/L
            def f(u,off):return(r[0]+u*dz+off*uz,r[1]+u*dy+off*uy)
            c.poly(plane,[f(.48,-w*.04),f(.68,-w*.04),f(.91,-w*.03),f(.78,-w*.26),f(.53,-w*.32)],(116,125,133))
            c.poly(plane,[f(.46,w*.09),f(.70,w*.07),f(.89,w*.03),f(.76,w*.23),f(.50,w*.29)],(143,150,154))
            c.line(plane,[f(.45,w*.02),f(.68,w*.03),f(.91,w*.01)],(148,154,156),1)
            for tt,dd in ((.53,.11),(.73,.09)):
                c.line(plane,[f(tt,w*.10),f(tt+dd,w*.25)],(117,126,134),1)
                c.line(plane,[f(tt,-w*.11),f(tt+dd,-w*.24)],(118,127,135),1)
    c.save(path)
