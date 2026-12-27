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
            case 3->styx(g,stage,c,d,r,age,f,seed);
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
    /** Weighted gothic pillars and two nested pointed arches, with a recessed
     * violet-green underworld aperture and chiseled metal collars. */
    private static void portal(Mesh g,Vec3 c,Vec3 d,double open,double age,int seed,float a){
        if(open<.01)return;Vec3 n=perp(d);double half=2.8*open,height=6.6*open,pillar=.44*open;
        for(int sign:new int[]{-1,1}){
            Vec3 foot=gatewayPoint(c,n,d,sign*half,.1,0),top=gatewayPoint(c,n,d,sign*half,height*.72,0);
            g.beam(foot,top,pillar,DARK,a,8);
            g.beam(foot.add(d.scale(pillar*.45)),top.add(d.scale(pillar*.45)),pillar*.57,IRON,a*.96f,6);
            g.beam(foot.add(n.scale(sign*-pillar*.52)).add(d.scale(pillar*.58)),top.add(n.scale(sign*-pillar*.52)).add(d.scale(pillar*.58)),pillar*.15,SOUL,a*.93f,5);
            for(int i=0;i<3;i++){
                Vec3 at=foot.lerp(top,(i+1)/4.0);
                g.orbit(at,basis(Y),pillar*1.13,pillar*.21,age*.014,TAU,age,i==1?ROYAL:SILVERED,a*.92f,18);
                g.crystal(at.add(n.scale(sign*pillar*.85)),Y,pillar*.36,pillar*.90,age*.04,seed+i+sign,IRON,VIO,a*.95f);
            }
            g.crystal(foot.add(0,pillar*.35,0),Y,pillar*1.40,pillar*.77,age*.015,seed+sign,IRON,JADE,a*.94f);
        }
        for(int layer=0;layer<2;layer++)for(int sign:new int[]{-1,1}){
            Vec3[] path=new Vec3[23];double[] widths=new double[23];
            for(int i=0;i<path.length;i++){
                double f=i/(double)(path.length-1),x=sign*half*(1-ease(f));
                double y=height*(.71+.33*f+.065*Math.sin(f*Math.PI));
                path[i]=gatewayPoint(c,n,d,x,y,layer==0?0:-pillar*.53);widths[i]=pillar*(layer==0?.73:.35)*(1-.35*f);
            }
            g.sweep(path,new Plane(n,Y,d),widths,layer==0?IRON:SILVERED,a*.98f);
            for(int i=1;i<path.length;i++)g.beam(path[i-1].add(d.scale(pillar*.33)),path[i].add(d.scale(pillar*.33)),pillar*.15,layer==0?SOUL:VIO,a*.93f,4);
        }
        Vec3 center=c.add(0,height*.48,0);
        Plane aperture=new Plane(Y,n,d);
        g.rift(center,aperture,height*.49,half*.72,open,age,SOUL,JADE,a*.94f,seed);
        Vec3 crown=c.add(0,height*1.025,0);
        g.crystal(crown,Y,pillar*.52,pillar*1.65,age*.055,seed,MAROON,RED,a*.99f);
        g.orbit(crown,aperture,pillar*1.05,pillar*.13,age*.09,TAU,age,VIO,a*.91f,22);
    }
    private static void gate(Mesh g,int stage,Vec3 c,Vec3 d,double r,double age,double f,int seed){
        if(stage==0){
            double open=ease(age/20)*(1-ease((age-92)/24));portal(g,c,d,open,age,seed,.98f);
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
                g.sweep(path,basis(Y),widths,i%2==0?GREEN:VIO,.83f);
            }
            for(int i=0;i<18;i++){double q=(f+i*.054)%1,ang=i*GOLDEN-age*.045;Vec3 p=around(mouth,ang,r*(1-q)*open,Math.sin(q*Math.PI)*2.1);soul(g,p,unit(mouth.subtract(p)),.54*(1-q)+.15,age,seed+i,.84f);}
        }else if(stage==1){
            double rr=r*ease(f);g.shock(c,rr,r*.27*(1-f),age*.06,f,SOUL,VIO,alpha(1-f),56);
            for(int sign:new int[]{-1,1}){
                Vec3 p=c.add(d.scale(sign*rr*.54));g.spiral(p.add(0,.3,0),tilt(sign*.8,1.12),rr*.48,2.5*(1-f),age*.12,1.1,.14,sign<0?VIO:SOUL,alpha(1-f),40,false);
            }
            splinters(g,c,r,f,20,seed,VIO);
        }else{
            portal(g,c,d,(1-f)*.68,age,seed,alpha(1-f));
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
    /** Volumetric irregular spectral water fountain: dark curved liquid surface
     * with bright thin runnels and real tapered droplets, not solid laser rods. */
    private static void fountain(Mesh g,Vec3 c,double r,double h,double age,int seed,float a){
        if(h<.02||r<.01)return;
        int N=Math.max(10,(int)(18*g.detail)),M=8;Vec3[][] ring=new Vec3[M+1][N+1];
        for(int j=0;j<=M;j++){
            double u=j/(double)M,rr=r*(.64+.41*envelope(u))*(1-Math.pow(u,3)*.95),lean=h*.16*u*u;
            Vec3 axis=c.add(Math.cos(seed)*lean,u*h,Math.sin(seed)*lean);
            for(int i=0;i<=N;i++){double ang=i*TAU/N;double k=1+.18*Math.sin(ang*4+age*.18+u*7)+.13*Math.sin(ang*9-seed+u*9);
                ring[j][i]=around(axis,ang,rr*k,.12*r*Math.sin(ang*5+age*.07+u*3));}
        }
        for(int j=0;j<M;j++)for(int i=0;i<N;i++){
            Vec3 A=ring[j][i],B=ring[j][i+1],C=ring[j+1][i+1],D=ring[j+1][i];
            double u=j/(double)M,sh=.5+.5*Math.sin(i*1.42+j*.67+age*.15+seed);
            int col=mix(JADE,DARK,.42+.24*sh),lit=mix(GREEN,VIO,sh);
            g.grad(A,B,C,D,col,lit,a*(float)(.72-.15*u),a*(float)(.36+.43*sh));
            if(i%6==Math.floorMod(seed,6))g.beam(A,D,Math.max(.012,r*.046*(1-u)),mix(SOUL,VIO,sh*.5),a*.92f,4);
        }
        for(int i=0;i<8;i++){
            double t=(.13*i+age*.065)%1,ang=i*GOLDEN+seed;
            Vec3 at=around(c,ang,r*(.28+.74*t),h*(.78+Math.sin(t*Math.PI)*.27));
            g.crystal(at,dir(ang,.65),r*.08*(1-t)+.02,r*.24*(1-t)+.05,age*.14,seed+i,JADE,SOUL,a*.79f);
        }
    }
    private static void styx(Mesh g,int stage,Vec3 c,Vec3 d,double r,double age,double f,int seed){
        if(stage==0){
            double open=ease(age/14),a=1-ease((age-92)/18);
            for(int i=0;i<3;i++)g.spiral(c.add(0,.12+i*.04,0),basis(Y),r*open*(.47+i*.20),.29+i*.11,age*.033+i*2,1.3,.055,i==1?VIO:GREEN,alpha(a*.42),42,true);
        }else if(stage==2){
            double open=ease(f/.24);pool(g,c,r*open,age,f,seed,alpha(.92));
            for(int i=0;i<3;i++){Vec3 p=around(c,i*TAU/3+seed*.01,r*.45,.1);fountain(g,p,.29*open,.68*open*ease(f),age,seed+i,.53f);}
        }else if(stage==1){
            double erupt=ease(f/.23)*(1-ease((f-.48)/.52));pool(g,c,r,age,f,seed,alpha(1-f));
            for(int i=0;i<5;i++){double x=i==0?0:r*.42,angle=i*TAU/4+seed*.003;Vec3 p=around(c,angle,x,.07);
                fountain(g,p,(.53+.29*hash(i,seed))*(.7+.3*erupt),(i==0?5.4:3.0+2.1*hash(i,seed))*erupt,age+i*1.4,seed+i,alpha(1-f*.55));}
            g.shock(c,r*ease(f),1.1*(1-f),age*.05,f,SOUL,JADE,alpha(.70*(1-f)),36);
        }else{
            for(int i=0;i<5;i++){Vec3 p=around(c,seed*.003+i*TAU/5,r*.42,.12);g.filamentArc(p,basis(Y),.75*(1-f),.035,age*.1,TAU*.85,age,SOUL,alpha(.56*(1-f)),20);}
        }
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
