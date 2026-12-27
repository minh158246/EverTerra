package com.everterra.next.client;

import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import static com.everterra.next.client.ApeironGeometry.*;

/** Stygian material palette, five individually staged effects. Positions and
 * direction come from server locks. No flat sprite/skull or camera billboard. */
public final class HadesReforged94Visual {
    public static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/hades94_material.png");
    private static final int DARK=0x15101b,IRON=0x484356,SILVERED=0x8a8b9f,ROYAL=0x966043,
        GREEN=0x34be8c,SOUL=0x86ffd4,JADE=0x126d59,VIO=0xa56bf5,RED=0xb63b56,MAROON=0x491b2b;
    private static final long[][] frames=new long[4][5];
    private HadesReforged94Visual(){}
    public static long frames(int mode,int stage){return frames[Math.clamp(stage,0,3)][Math.clamp(mode,0,4)];}
    public static void draw(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float a){drawImpl(m,null,v,p,age,c,a);}
    public static void drawMaterial(PoseStack.Pose pose,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float a){drawImpl(pose.pose(),pose,v,p,age,c,a);}
    private static void drawImpl(Matrix4fc m,PoseStack.Pose pose,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float a){
        int style=p.style()-40,mode=style%5,stage=style/5;
        if(style<0||style>=20||age<0||age>p.duration()+1||a<.009)return;
        double f=sat(age/p.duration()),r=p.radius(),fade=1-ease((f-.88)/.12),distance=c.length();
        float opacity=a*(float)fade;Vec3 d=flat(p.direction());
        Mesh g=pose==null?new Mesh(m,v,opacity):new Mesh(pose,v,opacity,age,p.center().subtract(c),distance);
        frames[stage][mode]++;int seed=(int)(Math.round(p.center().x*47)^Math.round(p.center().z*61)^style*127);
        switch(mode){
            case 0->cleave(g,stage,c,d,r,age,f,seed);
            case 1->chain(g,stage,c,p.direction(),r,age,f,seed);
            case 2->gate(g,stage,c,d,r,age,f,seed);
            case 3->styx(g,stage,c,unit(p.direction()),r,age,f,seed);
            case 4->sentence(g,stage,c,d,r,age,f,seed);
        }
    }
    private static Vec3 perp(Vec3 d){return new Vec3(-d.z,0,d.x);}
    private static Vec3 around(Vec3 c,double a,double r,double y){return c.add(Math.cos(a)*r,y,Math.sin(a)*r);}
    private static float alpha(double x){return (float)sat(x);}
    private static void splinters(Mesh g,Vec3 c,double r,double f,int n,int seed,int col){
        for(int i=0;i<n;i++){
            double a=i*GOLDEN+seed*.009,dist=r*(.18+.77*f)*(.64+.36*hash(i,seed));
            Vec3 p=around(c,a,dist,.22+Math.sin(f*Math.PI)*(1+2*hash(i+3,seed)));
            g.crystal(p,dir(a,.4),(.17+.18*hash(seed,i))*(1-.64*f),(.46+.42*hash(i,seed))*(1-.62*f),i+f*3,seed+i,IRON,col,alpha(1-f*.7));
        }
    }
    /** Forged 3D bident used for the planted judgment totem. Soul crystal and
     * two genuine distinct inward tapering prongs. */
    private static void bident(Mesh g,Vec3 c,Vec3 d,double h,double age,double alpha,int seed){
        if(h<.05)return;Vec3 n=perp(d),base=c.add(0,.05,0),neck=c.add(0,h*.64,0);
        g.beam(base,neck,h*.052,DARK,alpha(alpha),8);
        g.beam(base.add(n.scale(h*.019)),neck.add(n.scale(h*.019)),h*.013,SILVERED,alpha(alpha*.9),5);
        for(int j=0;j<5;j++){
            double y=h*(.12+j*.095);Vec3 k=c.add(0,y,0);
            g.orbit(k,basis(Y),h*.065,h*.018,age*.013+j,TAU,age,ROYAL,alpha(alpha*.94),16);
        }
        g.crystal(neck,Y,h*.082,h*.17,age*.035,seed,MAROON,RED,alpha(alpha));
        g.crystal(neck,Y,h*.049,h*.112,-age*.057,seed+9,VIO,SOUL,alpha(alpha*.98));
        for(int sign:new int[]{-1,1}){
            int count=17;Vec3[] pts=new Vec3[count];double[] w=new double[count];
            for(int i=0;i<count;i++){
                double f=i/(double)(count-1);
                // Separate prong flex phases during the spectral cast apparition.
                double flex=.052*f*f*Math.sin(age*.19+sign*1.17),x=sign*h*(.035+.204*Math.sin(f*Math.PI*.90)+.025*Math.sin(f*Math.PI*1.8)+flex);
                pts[i]=c.add(n.scale(x)).add(0,h*(.64+.37*f),0);
                w[i]=h*(.040*(1-f)+.006);
            }
            g.sweep(pts,new Plane(n,Y,d),w,IRON,alpha(alpha));
            for(int i=1;i<count;i++){Vec3 a=pts[i-1].add(d.scale(w[i-1]*.18)),b=pts[i].add(d.scale(w[i]*.18));g.beam(a,b,Math.max(.009,w[i]*.27),i%5==0?VIO:SOUL,alpha(alpha*.91),4);}
            Vec3 tip=pts[count-1];
            g.crystal(tip,Y,h*.027,h*.078,age*.05,seed+sign,IRON,SOUL,alpha(alpha));
        }
    }
    /** Twin sinuous paths that actually converge at server's ground point. */
    private static void fissures(Mesh g,Vec3 c,Vec3 d,double length,double grow,double th,double age,int seed,float a){
        if(grow<.01)return;Vec3 n=perp(d);int N=26;
        for(int sign:new int[]{-1,1}){
            Vec3 prevL=null,prevR=null,prev=null;
            for(int i=0;i<=N;i++){
                double f=i/(double)N*grow,z=length*f,curve=sign*(length<.4?0:2.35)*Math.sin(Math.PI*f);
                Vec3 mid=c.add(d.scale(z)).add(n.scale(curve+.12*Math.sin(f*29+seed))).add(0,.12,0);
                double w=(.09+.26*Math.sin(f*Math.PI)*th)*(1+.18*Math.sin(f*31));
                Vec3 left=mid.subtract(n.scale(w)),right=mid.add(n.scale(w));
                if(i>0){
                    g.q(prevL,left,right,prevR,DARK,a*.93f);
                    g.grad(prevL,left,left.add(0,.16*th,0),prevL.add(0,.16*th,0),GREEN,JADE,a*.85f,a*.15f);
                    g.grad(prevR,right,right.add(0,.13*th,0),prevR.add(0,.13*th,0),VIO,DARK,a*.83f,a*.16f);
                    g.beam(prev,mid,.042+.022*th,SOUL,a*.96f,5);
                    if(i%5==1&&th>.15){
                        Vec3 tip=mid.add(n.scale(sign*(.40+.56*hash(i,seed)))).add(d.scale(.20)).add(0,.10,0);
                        g.beam(mid,tip,.045,VIO,a*.88f,4);
                        g.crystal(tip,dir(sign*.4,.80),.12*th,.48*th,age*.07,seed+i,IRON,SOUL,a*.88f);
                    }
                }
                prevL=left;prevR=right;prev=mid;
            }
        }
    }
    private static void cleave(Mesh g,int stage,Vec3 c,Vec3 d,double r,double age,double f,int seed){
        if(stage==0){
            double grow=ease(age/12),th=.72+ease((age-8)/13);
            fissures(g,c,d,r,grow,th,age,seed,alpha(1-ease((age-27)/22)));
            if(age<18)bident(g,c.add(d.scale(.45)),d,2.65*grow,age,1-ease((age-12)/6),seed);
        }else if(stage==2){
            fissures(g,c,d,r,1,1.6*(1-f),age,seed,alpha(1-f*.55));
            for(int j=0;j<2;j++){Vec3 at=c.add(perp(d).scale(j==0?-1.0:1.0)).add(d.scale(Math.max(.3,r*.53)));
                spectralHand(g,at,d,1.2+1.0*(1-f),age,seed+j,alpha(1-f));}
            g.shock(c,Math.max(.02,3.4*ease(f)),1.2*(1-f),age*.04,f,SOUL,DARK,alpha(1-f),34);
        }else if(stage==1){
            double radius=r*Math.pow(f,.66),h=r*.29*(1-f);g.shock(c,radius,h,seed*.01,f,SOUL,JADE,alpha(1-f),56);
            for(int j=0;j<2;j++)g.shock(c.add(0,.12+j*.16,0),radius*(.69+j*.15),h*(.65+j*.14),age*.07+j,f,j==0?VIO:GREEN,DARK,alpha((1-f)*.65),40);
            for(int i=0;i<14;i++){
                double a=i*TAU/14+seed*.01;Vec3 p=around(c,a,radius*.8,.4*h);
                g.crystal(p,dir(a,.84),(.34+.15*hash(i,seed))*(1-f),h*.73+.10,age*.14,i+seed,IRON,i%3==0?VIO:SOUL,alpha(1-f));
            }
            splinters(g,c,r,f,18,seed,SOUL);
        }else{
            g.spiral(c,basis(Y),r*(.9-.65*f),.5*(1-f),age*.08,1.6,.075,VIO,alpha(.57*(1-f)),42,true);
            splinters(g,c,r,.8+.18*f,9,seed,GREEN);
        }
    }
    /** Connected chain links alternate planes and are never flat textures.
     * The server packet supplies measured link endpoint separation. */
    private static void chainLink(Mesh g,Vec3 c,Vec3 axis,Vec3 cross,double half,double width,double age,int seed,float a){
        Vec3 x=unit(axis),y=unit(cross.subtract(x.scale(cross.dot(x))));
        if(y.lengthSqr()<.01)y=basis(x).u();
        Plane plane=new Plane(x,y,unit(x.cross(y)));int N=12;
        Vec3[] path=new Vec3[N+1];double[] widths=new double[N+1];
        for(int j=0;j<=N;j++){
            double angle=j*TAU/N;path[j]=c.add(x.scale(half*Math.cos(angle))).add(y.scale(half*.56*Math.sin(angle)));
            widths[j]=width;
        }
        g.filament(path,plane,widths,seed%2==0?SILVERED:JADE,a*.92f);
        if(seed%2==0){
            Vec3 q=c.add(y.scale(half*.52)).add(plane.n().scale(width*.48));
            g.beam(q.subtract(x.scale(half*.34)),q.add(x.scale(half*.34)),width*.32,SOUL,a*.95f,4);
        }
    }
    private static void twoChains(Mesh g,Vec3 a,Vec3 b,double age,int seed,float alpha){
        Vec3 delta=b.subtract(a);double len=delta.length();if(len<.25)return;
        Vec3 axis=unit(delta);Plane p=basis(axis);int count=Math.max(4,Math.min(25,(int)(len/.64)));
        for(int sign:new int[]{-1,1})for(int i=0;i<count;i++){
            double t=(i+.5)/count;Vec3 wave=p.u().scale(sign*.13+.10*Math.sin(t*6+age*.08)).add(p.v().scale(-.31*envelope(t)+.07*Math.cos(age*.08+t*8)));
            Vec3 at=a.lerp(b,t).add(wave),cross=(i&1)==0?p.u():p.v();
            chainLink(g,at,axis,cross,len/count*.57,.041+.017*envelope(t),age,seed+i+sign,alpha);
        }
        for(int i=0;i<2;i++)g.filamentArc(b,p,.35+i*.11,.052,age*.11+i,TAU,age,i==0?VIO:SOUL,alpha,22);
    }
    private static void soul(Mesh g,Vec3 at,Vec3 heading,double sz,double age,int seed,float a){
        g.crystal(at,heading,sz*.21,sz*.63,age*.16,seed,DARK,SOUL,a*.96f);
        if(sz<.01)return;Plane p=basis(heading);
        Vec3[] path=new Vec3[13];double[] w=new double[13];
        for(int i=0;i<path.length;i++){double f=i/(double)(path.length-1);path[i]=at.subtract(unit(heading).scale(sz*1.55*f)).add(p.point(age*.12+f*3,sz*.19*envelope(f),0));w[i]=sz*(.13-.12*f);}
        g.filament(path,p,w,seed%2==0?SOUL:VIO,a*.86f);
    }
    private static void chain(Mesh g,int stage,Vec3 c,Vec3 dir,double r,double age,double f,int seed){
        Vec3 d=unit(dir);
        if(stage==2){twoChains(g,c,c.add(d.scale(r)),age,seed,alpha(1-ease((f-.76)/.24)*.42));return;}
        if(stage==1){Vec3 end=c.add(d.scale(r));for(int i=0;i<3;i++){double u=sat(f-i*.12);Vec3 at=c.lerp(end,ease(u)).add(basis(d).point(age*.20+i*2.2,.21*envelope(u),0));soul(g,at,d,.75,age+i,seed+i,alpha((1-u)*.96));}return;}
        if(stage==0){
            double life=1-ease((age-18)/14),open=ease(age/14);
            if(life<.02)return;
            bident(g,c,d,2.7*open,age,life,seed);
            for(int sign:new int[]{-1,1}){
                Plane p=tilt(sign*.78,1.37);g.spiral(c.add(0,1.1,0),p,2.2*open,.7,age*.1*sign,1.12,.09,sign<0?VIO:SOUL,alpha(life*.8),35,true);
            }
        }else{
            for(int i=0;i<5;i++){Vec3 at=around(c,i*GOLDEN+age*.08,r*f*.72,.45+hash(i,seed));g.crystal(at,Y,.11*(1-f),.31*(1-f),age*.15,seed+i,IRON,SOUL,alpha(1-f));}
            g.shock(c,r*.72*ease(f),.36*(1-f),age*.05,f,SOUL,VIO,alpha(.48*(1-f)),28);
        }
    }
    private static Vec3 gatewayPoint(Vec3 c,Vec3 n,Vec3 d,double x,double y,double z){return c.add(n.scale(x)).add(0,y,0).add(d.scale(z));}
    private static final int BASALT=0x38251c,ASH=0x75615b,EMBER=0xffa02d,FIRE=0xe43914,HELL=0x5a1510;
    /** Closed masonry volumes. Pure geometry, with individual face tint. */
    private static void block(Mesh g,Vec3 c,Vec3 n,Vec3 d,double w,double h,double depth,int col,float a){
        Vec3 A=gatewayPoint(c,n,d,-w,-h,-depth),B=gatewayPoint(c,n,d,w,-h,-depth),C=gatewayPoint(c,n,d,w,h,-depth),D=gatewayPoint(c,n,d,-w,h,-depth);
        Vec3 E=A.add(d.scale(depth*2)),F=B.add(d.scale(depth*2)),G=C.add(d.scale(depth*2)),H=D.add(d.scale(depth*2));
        g.q(A,B,C,D,mix(col,0x1c1519,.28),a);g.q(E,H,G,F,col,a);g.q(A,D,H,E,mix(col,0x180b11,.24),a);
        g.q(B,F,G,C,mix(col,ASH,.14),a);g.q(D,C,G,H,mix(col,ASH,.30),a);g.q(A,E,F,B,col,a);
    }
    private static void infernalLeaf(Mesh g,Vec3 hinge,Vec3 n,Vec3 d,int sign,double open,double scale,double age,float a){
        // Two independent solid doors rotate on vertical hinges. Banded basalt,
        // red luminous seams and a forged gate handle.
        double turn=open*1.35;Vec3 inward=n.scale(-sign*Math.cos(turn)).add(d.scale(-Math.sin(turn)));
        Vec3 front=unit(inward.cross(Y));double width=2.05*scale;
        for(int i=0;i<6;i++){
            Vec3 at=hinge.add(inward.scale(width*(i+.5)/6)).add(0,2.28*scale,0);
            block(g,at,inward,front,width/12*.96,2.14*scale,.125*scale,BASALT,a);
            g.beam(at.add(0,-1.91*scale,0).add(front.scale(.14*scale)),at.add(0,1.84*scale,0).add(front.scale(.14*scale)),.035*scale,FIRE,a*.87f,4);
        }
        for(double y:new double[]{.55,2.55,4.16}){
            Vec3 at=hinge.add(inward.scale(width*.5)).add(0,y*scale,0);
            block(g,at,inward,front,width*.55,.12*scale,.20*scale,ASH,a);
        }
        Vec3 handle=hinge.add(inward.scale(width*.84)).add(0,2.35*scale,0).add(front.scale(.24*scale));
        g.orbit(handle,new Plane(inward,Y,front),.18*scale,.045*scale,0,TAU,age,EMBER,a,12);
    }
    /** A physical Tartarus gateway: staircase, cracked basalt courses,
     * paired hinged door leaves, recessed infernal landscape and chains. */
    private static void portal(Mesh g,Vec3 c,Vec3 d,double open,double scale,double age,int seed,float a){
        if(scale<.01||a<.01)return;Vec3 n=perp(d);double s=scale;
        // Portal faces the caster. The landscape is recessed BEHIND the arch;
        // the foreground frame and steps have independent physical depth.
        Vec3 back=c.add(d.scale(1.1*s));double w=2.15*s,h=5.45*s;
        Vec3 A=gatewayPoint(back,n,d,-w,.22*s,0),B=gatewayPoint(back,n,d,w,.22*s,0),C=gatewayPoint(back,n,d,w,h,0),D=gatewayPoint(back,n,d,-w,h,0);
        g.grad(A,B,C,D,HELL,0x12070b,a,a);
        for(int i=0;i<13;i++){
            double x=-w+(i+.5)*2*w/13;double peak=(.65+1.7*hash(i,seed))*s;
            Vec3 foot=gatewayPoint(back,n,d,x,.32*s,-.03*s),tip=foot.add(n.scale((hash(seed,i)-.5)*.35*s)).add(0,peak,0);
            g.crystal(foot.lerp(tip,.5),Y,.37*s,peak,0,seed+i,0x1a1116,0x5a241c,a*.95f);
        }
        // Glowing lava descending through the distant mountains.
        for(int i=0;i<5;i++){
            double x=(i-2)*.78*s;Vec3 top=gatewayPoint(back,n,d,x,(2.0+hash(i,seed)*2)*s,-.04*s);
            Vec3 bottom=top.add(n.scale((hash(seed,i)-.5)*.5*s)).add(0,-top.y+back.y+.30*s,0);
            g.beam(top,bottom,.07*s,FIRE,a*.86f,4);g.beam(top,bottom,.026*s,EMBER,a*.91f,4);
        }
        // Monumental basalt columns, varied courses with chipped corners.
        for(int sign:new int[]{-1,1}){
            for(int i=0;i<8;i++){
                Vec3 at=gatewayPoint(c,n,d,sign*2.73*s,(.35+i*.62)*s,0);
                double ww=(.54+.10*hash(i,seed+sign))*s;
                block(g,at,n,d,ww,.295*s,.60*s,mix(BASALT,ASH,.08+.20*hash(seed,i)),a);
                Vec3 seam=at.add(d.scale(-.608*s)).add(n.scale(sign*(.28+.13*hash(i,seed))*s));
                Vec3 mid=seam.add(n.scale(-sign*.13*s)).add(0,.11*s,0);
                g.beam(seam.add(0,-.23*s,0),mid,.022*s,FIRE,a*.92f,4);
                g.beam(mid,seam.add(0,.28*s,0),.019*s,EMBER,a*.86f,4);
            }
            for(double y:new double[]{.19,4.94})block(g,gatewayPoint(c,n,d,sign*2.73*s,y*s,0),n,d,.77*s,.23*s,.80*s,ASH,a);
            // Hanging black iron chain and a molten braziers at either side.
            Vec3 chainTop=gatewayPoint(c,n,d,sign*2.86*s,4.62*s,-.71*s);
            for(int i=0;i<7;i++)chainLink(g,chainTop.add(0,-i*.26*s,0),Y,(i&1)==0?n:d,.17*s,.035*s,age,seed+i,a);
            Vec3 brazier=gatewayPoint(c,n,d,sign*3.12*s,1.55*s,-.98*s);
            block(g,brazier,n,d,.34*s,.16*s,.34*s,BASALT,a);
            for(int i=0;i<4;i++){
                double phase=(age*.07+i*.27)%1;Vec3 flame=brazier.add(n.scale((hash(i,seed)-.5)*.38*s)).add(0,(.16+.55*phase)*s,0);
                g.crystal(flame,Y,.13*s*(1-phase)+.02,.44*s*(1-phase)+.05,age*.15,seed+i,HELL,i%2==0?EMBER:FIRE,a*(float)(1-phase*.65));
            }
            infernalLeaf(g,gatewayPoint(c,n,d,sign*2.13*s,.23*s,-.23*s),n,d,sign,open,s,age,a);
        }
        // Heavy voussoirs, not a glowing tech ring.
        Vec3 prior=null;
        for(int i=0;i<=14;i++){
            double t=i*Math.PI/14;Vec3 at=gatewayPoint(c,n,d,2.73*s*Math.cos(t),(4.72+1.65*Math.sin(t))*s,0);
            if(prior!=null){
                g.beam(prior,at,.51*s,BASALT,a,4);g.beam(prior.add(d.scale(-.42*s)),at.add(d.scale(-.42*s)),.10*s,ASH,a*.98f,4);
                if(i%2==0)g.beam(prior.add(d.scale(-.52*s)),at.add(d.scale(-.52*s)),.027*s,FIRE,a*.95f,4);
            }prior=at;
        }
        Vec3 crown=gatewayPoint(c,n,d,0,6.48*s,-.30*s);block(g,crown,n,d,.58*s,.35*s,.52*s,BASALT,a);
        // Double-pronged underworld seal carved above the lintel.
        for(int sign:new int[]{-1,1})g.beam(crown.add(n.scale(sign*.14*s)).add(d.scale(-.54*s)).add(0,-.16*s,0),crown.add(n.scale(sign*.33*s)).add(d.scale(-.54*s)).add(0,.20*s,0),.047*s,EMBER,a,4);
        for(int j=0;j<4;j++)block(g,gatewayPoint(c,n,d,0,(.084+j*.07)*s,(-2.0+j*.43)*s),n,d,(2.65-j*.08)*s,(.09+j*.07)*s,.24*s,BASALT,a);
        for(int i=0;i<14;i++){double phase=(age*.038+i*.113)%1;Vec3 p=gatewayPoint(c,n,d,(hash(i,seed)-.5)*5.5*s,(.6+phase*5.8)*s,-.88*s);
            g.crystal(p,Y,.035*s,.105*s,age*.1,seed+i,FIRE,EMBER,a*(float)(1-phase));}
    }
    /** Existing realm-trip gesture: same physical hell gate in smaller scale. */
    public static void drawRealmGateMaterial(PoseStack.Pose pose,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float a){
        double f=sat(age/p.duration());Mesh g=new Mesh(pose,v,a,age,p.center().subtract(c),c.length());
        portal(g,c,flat(p.direction()),ease(age/8),.47*ease(age/4),age,p.center().hashCode(),1f);
    }
    private static void gate(Mesh g,int stage,Vec3 c,Vec3 d,double r,double age,double f,int seed){
        if(stage==0){
            double open=ease(age/20)*(1-ease((age-92)/24));portal(g,c,d,ease((age-5)/15)*(1-ease((age-92)/24)),open,age,seed,.98f);
            if(age<20)g.filamentArc(c.add(0,.1,0),basis(Y),r*.40*open,.07,age*.045,TAU,age,VIO,alpha(open),46);
        }else if(stage==2){
            double open=ease(age/8),phase=age*.085;Vec3 mouth=c.add(0,1.45,0);
            for(int i=0;i<6;i++){
                Vec3[] path=new Vec3[31];double[] widths=new double[31];
                for(int j=0;j<path.length;j++){
                    double u=j/(double)(path.length-1),a=i*TAU/6+phase-u*1.86;
                    path[j]=around(c,a,r*(1-u)*open,.22+2.3*Math.sin(u*Math.PI)).lerp(mouth,u*.55);
                    widths[j]=.06+.17*envelope(u)*open;
                }
                g.sweep(path,basis(Y),widths,i%2==0?FIRE:EMBER,.83f);
            }
            for(int i=0;i<18;i++){double q=(f+i*.054)%1,ang=i*GOLDEN-age*.045;Vec3 p=around(mouth,ang,r*(1-q)*open,Math.sin(q*Math.PI)*2.1);soul(g,p,unit(mouth.subtract(p)),.54*(1-q)+.15,age,seed+i,.84f);}
        }else if(stage==1){
            double rr=r*ease(f);g.shock(c,rr,r*.27*(1-f),age*.06,f,SOUL,VIO,alpha(1-f),56);
            for(int sign:new int[]{-1,1}){
                Vec3 p=c.add(d.scale(sign*rr*.54));g.spiral(p.add(0,.3,0),tilt(sign*.8,1.12),rr*.48,2.5*(1-f),age*.12,1.1,.14,sign<0?VIO:SOUL,alpha(1-f),40,false);
            }
            splinters(g,c,r,f,20,seed,VIO);
        }else{
            portal(g,c,d,1-f,(1-f)*.68,age,seed,alpha(1-f));
            g.shock(c,r*.75*f,.8*(1-f),age*.06,f,VIO,DARK,alpha(.65*(1-f)),34);
        }
    }
    /** Ground pool with irregular edge and tiny physical rising droplets. */
    private static void pool(Mesh g,Vec3 c,double r,double age,double f,int seed,float a){
        int N=40;
        for(int i=0;i<N;i++){
            double x=i*TAU/N,z=(i+1)*TAU/N,ra=r*(.90+.10*Math.sin(x*5+seed)),rb=r*(.90+.10*Math.sin(z*5+seed));
            Vec3 A=around(c,x,ra,.08),B=around(c,z,rb,.08),C=around(c,z,rb*.78,.13),D=around(c,x,ra*.78,.13);
            g.grad(A,B,C,D,SOUL,JADE,a*.82f,a*.10f);
            if(i%4==1)g.beam(A,B,.035,VIO,a*.89f,4);
        }
        for(int i=0;i<7;i++){Vec3 p=around(c,i*GOLDEN+age*.018,r*.56,.3+hash(i,seed)*.45*f);g.crystal(p,Y,.09,.26+.16*f,age*.11,seed+i,IRON,SOUL,a*.81f);}
    }
    // River surface varies across width and along actual segment direction.
    // Server sends each validated start/end as packet direction + measured length.
    private static Vec3 riverPoint(Vec3 c,Vec3 d,double length,double t,double x,double y){
        return c.add(d.scale(length*t)).add(perp(flat(d)).scale(x)).add(0,y,0);
    }
    private static void river(Mesh g,Vec3 c,Vec3 d,double r,double age,double f,int seed,float a,boolean warn){
        double width=2.08,depth=warn?.085:.37,open=warn?ease(f/.42):ease(age/5);
        int rows=8,cols=6;
        Vec3[][] pts=new Vec3[rows+1][cols+1];
        for(int i=0;i<=rows;i++)for(int j=0;j<=cols;j++){
            double t=i/(double)rows,x=(j/(double)cols*2-1)*width*open;
            double ripple=depth*(.29+.30*Math.sin(t*8+x*3-age*.18)+.14*Math.sin(t*17-x*5-age*.12));
            pts[i][j]=riverPoint(c,d,r,t,x,.09+ripple*Math.sin(j*Math.PI/cols));
        }
        for(int i=0;i<rows;i++)for(int j=0;j<cols;j++){
            int col=mix(0x0c1b19,JADE,.14+.31*hash(i*9+j,seed));
            g.grad(pts[i][j],pts[i+1][j],pts[i+1][j+1],pts[i][j+1],col,mix(col,0x22483b,.22),a*(warn?.42f:.91f),a*(warn?.38f:.88f));
        }
        // Thick side walls, stacked basalt banks and bright wet crests.
        for(int sign:new int[]{-1,1}){
            int j=sign<0?0:cols;
            for(int i=0;i<rows;i++){
                Vec3 A=pts[i][j],B=pts[i+1][j];
                g.grad(A,B,B.add(0,depth*.65,0),A.add(0,depth*.65,0),JADE,SOUL,a*.85f,a*.22f);
                g.beam(A,B,.038+.018*open,SOUL,a*.84f,4);
                if(!warn&&i%3==0){
                    Vec3 at=A.lerp(B,.5).add(perp(flat(d)).scale(sign*.055)).add(0,.17,0);
                    block(g,at,perp(flat(d)),flat(d),.16,.14+hash(i,seed)*.18,.24,BASALT,a*.94f);
                }
            }
        }
        if(warn)return;
        // A flowing stream of individual soul shapes, fins/trails and raised
        // hands breaking the surface, all advancing downstream.
        for(int i=0;i<4;i++){
            double t=(age*.035+i*.26)%1,x=(hash(i,seed)-.5)*3.1;
            Vec3 at=riverPoint(c,d,r,t,x,.27+.19*Math.sin(t*Math.PI));
            soul(g,at,flat(d),.40+.15*hash(seed,i),age,seed+i,a*.92f);
            Vec3 wake=riverPoint(c,d,r,Math.max(0,t-.26),x,.14);
            g.beam(wake,at,.027,SOUL,a*.66f,4);
        }
        if((seed&1)==0&&r>1.25){Vec3 at=riverPoint(c,d,r,.53,-1.02,.14);spectralHand(g,at,flat(d),.64+.12*Math.sin(age*.13),age,seed,a*.74f);}
    }
    /** Charon-like ferry procession: sculpted curved hull, a hooded ferryman
     * silhouette and moving oar. A recognizable physical ritual rather than
     * another impact ring. */
    private static void ferry(Mesh g,Vec3 c,Vec3 d,double age,double f,int seed,float a){
        Vec3 n=perp(d);double advance=(f-.5)*2.1;Vec3 at=c.add(d.scale(advance)).add(0,.24,0);
        Vec3[] port=new Vec3[9],starboard=new Vec3[9],keel=new Vec3[9];
        for(int i=0;i<=8;i++){
            double t=i/8.,z=(t-.5)*2.8,w=.61*Math.pow(Math.sin(t*Math.PI),.6)+.025,y=.13+.48*Math.pow(Math.abs(t-.5)*2,3);
            port[i]=gatewayPoint(at,n,d,-w,y,z);starboard[i]=gatewayPoint(at,n,d,w,y,z);keel[i]=gatewayPoint(at,n,d,0,-.18+.19*y,z);
            if(i>0){
                g.q(port[i-1],port[i],keel[i],keel[i-1],BASALT,a);g.q(keel[i-1],keel[i],starboard[i],starboard[i-1],ASH,a);
                g.q(port[i-1],port[i],starboard[i],starboard[i-1],0x2b242b,a);
                g.beam(port[i-1],port[i],.055,ROYAL,a,4);g.beam(starboard[i-1],starboard[i],.055,ROYAL,a,4);
            }
        }
        Vec3 body=at.add(0,.77,0),head=body.add(0,.65,0);
        g.beam(at.add(0,.30,0),body,.31,DARK,a,7);g.crystal(body,Y,.39,.79,0,seed,BASALT,JADE,a);
        g.crystal(head,Y,.30,.52,0,seed+1,DARK,JADE,a);
        g.beam(head.add(d.scale(.23)).add(n.scale(-.10)),head.add(d.scale(.23)).add(n.scale(.10)),.023,SOUL,a,4);
        Vec3 grip=body.add(n.scale(.29)).add(0,.21,0),tip=grip.add(n.scale(.83)).add(d.scale(.67*Math.sin(age*.15))).add(0,-.89,0);
        g.beam(grip,tip,.049,ASH,a,6);g.crystal(tip,unit(tip.subtract(grip)),.13,.47,0,seed+2,ROYAL,JADE,a);
        for(int i=0;i<6;i++){double phase=(f+i*.17)%1;Vec3 p=at.add(d.scale(-1.1-phase*1.8)).add(n.scale((i%2==0?-1:1)*(.2+phase*.54))).add(0,.2,0);soul(g,p,d,.29,age,seed+i,a*.76f);}
    }
    private static void styx(Mesh g,int stage,Vec3 c,Vec3 d,double r,double age,double f,int seed){
        if(stage==0)river(g,c,d,r,age,f,seed,alpha(.92),true);
        else if(stage==2)river(g,c,d,r,age,f,seed,alpha(1-ease((f-.92)/.08)),false);
        else if(stage==1)ferry(g,c,flat(d),age,f,seed,alpha(1-ease((f-.77)/.23)));
        else river(g,c,d,r,age,f,seed,alpha((1-f)*.65),false);
    }
    /** Thick hand with palm and five articulated tapered ghost fingers. */
    private static void spectralHand(Mesh g,Vec3 c,Vec3 d,double size,double age,int seed,float a){
        if(size<.02)return;Vec3 n=perp(flat(d)),front=flat(d),wrist=c.add(0,.14*size,0),palm=c.add(0,.92*size,0).add(front.scale(size*.20));
        g.beam(wrist,palm,size*.28,JADE,a*.75f,7);g.beam(wrist,palm,size*.18,VIO,a*.48f,6);
        g.crystal(palm,Y,size*.38,size*.66,age*.045,seed,DARK,SOUL,a*.85f);
        for(int k=0;k<5;k++){
            double off=(k-2)*size*.22,len=size*(k==0?.67:k==4?.73:1.0+.11*(k==2?1:0));
            Vec3 root=palm.add(n.scale(off)).add(0,size*.23,0);
            Vec3 knuckle=root.add(front.scale(len*.24)).add(0,len*.44,0);
            Vec3 bend=knuckle.add(front.scale(len*.38)).add(0,len*.22,0);
            Vec3 tip=bend.add(front.scale(len*.24)).add(0,-len*.19,0);
            g.beam(root,knuckle,size*.102,GREEN,a*.84f,6);g.beam(knuckle,bend,size*.080,JADE,a*.81f,6);g.beam(bend,tip,size*.051,SOUL,a*.90f,5);
            g.crystal(knuckle,Y,size*.083,size*.15,age*.06,seed+k,IRON,VIO,a*.84f);
        }
    }
    private static void sentence(Mesh g,int stage,Vec3 c,Vec3 d,double r,double age,double f,int seed){
        if(stage==0){
            double open=ease(age/24),close=1-ease((age-116)/44);
            bident(g,c,d,4.3*open,age,close,seed);
            for(int j=0;j<3;j++){
                double radius=r*(.35+.30*j)*open;Plane p=basis(Y);
                for(int i=0;i<4;i++)g.filamentArc(c.add(0,.18+j*.48,0),p,radius,.105+.025*j,i*TAU/4+age*.018*(j%2==0?1:-1),TAU*.206,age,j==1?VIO:SOUL,alpha(close*.90),40);
                for(int i=0;i<8;i++){Vec3 p0=around(c,i*TAU/8+age*.015*(j+1),radius,.4+j*.29);soul(g,p0,dir(i*TAU/8,.3),.62+.06*j,age,seed+i+j*9,alpha(close*.83));}
            }
        }else if(stage==2){
            double open=ease(age/10),decay=1-ease((f-.89)/.11);
            for(int j=0;j<5;j++){
                double ang=j*TAU/5+age*.015;Vec3 at=around(c,ang,r*.56*open,.14);Vec3 inward=flat(c.subtract(at));
                double size=(1.15+.19*Math.sin(age*.12+j))*open;
                spectralHand(g,at,inward,size,age,seed+j,alpha(decay*.92));
                // Thick chained paths from unbound spectral hand to planted bident.
                if(j%2==0)twoChains(g,at.add(0,size*.95,0),c.add(0,2.1,0),age,seed+j,alpha(decay*.65));
            }
        }else if(stage==1){
            double rr=r*Math.pow(f,.62),h=r*.25*(1-f);g.shock(c,rr,h,age*.045,f,SOUL,JADE,alpha(1-f),66);
            g.shock(c.add(0,.24,0),rr*.82,h*.76,age*.045+.8,f,VIO,DARK,alpha(.85*(1-f)),52);
            // Two giant inward curved prongs flare and then disintegrate into the
            // radial damage volume, rather than generic crossed sword waves.
            bident(g,c,d,(4.4+5.1*ease(f))*(1-f),age,1-f,seed);
            for(int sign:new int[]{-1,1}){
                Vec3[] path=new Vec3[35];double[] w=new double[35];Vec3 n=perp(d);
                for(int i=0;i<path.length;i++){
                    double u=i/(double)(path.length-1),a=sign*(.4+u*1.72);
                    path[i]=c.add(d.scale(Math.cos(a)*rr*.81)).add(n.scale(Math.sin(a)*rr*.81)).add(0,h*(.25+.9*envelope(u)),0);
                    w[i]=(.13+.81*envelope(u))*(1-f);
                }
                g.sweep(path,basis(Y),w,sign<0?SOUL:VIO,alpha(1-f));
            }
            splinters(g,c,r,f,26,seed,SOUL);
        }else{
            pool(g,c,r,age,f,seed,alpha(.52*(1-f)));
            for(int i=0;i<8;i++){double ang=i*GOLDEN+age*.08;Vec3 p=around(c,ang,r*(.21+.59*hash(seed,i)),.35+.48*Math.sin(f*Math.PI));soul(g,p,dir(ang,.75),.42,age,seed+i,alpha(.66*(1-f)));}
        }
    }
}
