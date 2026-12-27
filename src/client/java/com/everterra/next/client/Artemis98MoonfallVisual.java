package com.everterra.next.client;

import com.everterra.next.mining.Artemis98MoonfallPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.function.IntSupplier;
import static com.everterra.next.client.ApeironGeometry.*;

/** Original lunar sphere, terrain-colliding shot presentation and spatial
 * crescent blades. Server packets establish history, not damage authority. */
public final class Artemis98MoonfallVisual {
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis98_moonfall_material.png");
    private static final Identifier SURFACE=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis99_moon_surface.png");
    private static final int MOON=0xeaf4ff, IVORY=0xf4faff, BLUE=0x8bbfe8, SLATE=0x435573, LILAC=0xc1afeb, MIST=0xc7dbee;
    private static ClientLevel world;
    private static IntSupplier visualQuality=()->2;
    public static void bindQuality(IntSupplier quality){visualQuality=Objects.requireNonNull(quality);}
    private static int quality(){return Math.clamp(visualQuality.getAsInt(),0,3);}
    private record Effect(Artemis98MoonfallPayload p,long born){}
    private static final ArrayList<Effect> effects=new ArrayList<>();
    private static final long[] counts=new long[7];
    private Artemis98MoonfallVisual(){}
    public static long frames(int mode){return counts[Math.clamp(mode,0,6)];}
    public static int invocationTicks(int entityId){
        if(world==null)return -1;
        for(var e:effects)if(e.p.mode()==0&&e.p.caster()==entityId){int a=(int)(world.getGameTime()-e.born);if(a>=0&&a<24)return a;}
        return -1;
    }
    public static boolean casting(int entityId){return invocationTicks(entityId)>=0;}
    /** One restrained render-only camera impulse; never changes server aim. */
    public static void camera(net.minecraft.client.renderer.state.level.CameraRenderState camera){
        if(world==null||camera==null||camera.pos==null||camera.viewRotationMatrix==null)return;
        double now=world.getGameTime()+camera.cameraEntityPartialTicks,pitch=0,roll=0;
        var local=Minecraft.getInstance().player;
        for(var effect:effects){
            double age=now-effect.born;
            if(effect.p.mode()==2&&age>=0&&age<8){
                double dist=camera.pos.distanceTo(effect.p.start()),fall=Math.max(0,1-dist/18),a=(1-age/8)*fall*(quality()==0?.5:1);
                pitch+=Math.sin(age*1.6)*1.25*a;
                roll+=Math.sin(age*1.17+.5)*.42*a;
            }
            if(effect.p.mode()==0&&local!=null&&effect.p.caster()==local.getId()&&age>=20&&age<=27&&Minecraft.getInstance().options.getCameraType().isFirstPerson())pitch-=Math.sin((age-20)/7*Math.PI)*.7;
        }
        camera.viewRotationMatrix.rotateLocalX((float)Math.toRadians(Math.clamp(pitch,-1.8,1.8))).rotateLocalZ((float)Math.toRadians(Math.clamp(roll,-.8,.8)));
    }
    private static void touch(ClientLevel l){if(world!=l){world=l;effects.clear();}}
    private static boolean same(Effect e,Artemis98MoonfallPayload p){return e.p.serial()==p.serial()&&e.p.caster()==p.caster();}
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(Artemis98MoonfallPayload.TYPE,(p,ctx)->{
            ClientLevel l=ctx.client().level;if(l==null||!p.valid()||!p.dimension().equals(l.dimension().identifier().toString()))return;
            touch(l);
            if(p.mode()==3){effects.removeIf(e->same(e,p));return;}
            if(p.mode()==5)effects.removeIf(e->same(e,p)&&e.p.shot()==p.shot()&&(e.p.mode()==1||e.p.mode()==6));
            if(effects.size()>=112)effects.remove(0);
            effects.add(new Effect(p,l.getGameTime()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{touch(mc.level);if(world!=null)effects.removeIf(e->world.getGameTime()-e.born>e.p.delay()+e.p.duration());});
        LevelRenderEvents.COLLECT_SUBMITS.register(context->{
            if(world==null||world!=Minecraft.getInstance().level||effects.isEmpty())return;
            var camera=context.levelState().cameraRenderState;Vec3 cam=camera.pos;double now=world.getGameTime()+camera.cameraEntityPartialTicks;
            var active=effects.stream().filter(e->now-e.born<=e.p.delay()+e.p.duration()&&Math.min(cam.distanceToSqr(e.p.start()),cam.distanceToSqr(e.p.end()))<110*110)
                .sorted(Comparator.comparingDouble(e->Math.min(cam.distanceToSqr(e.p.start()),cam.distanceToSqr(e.p.end())))).limit(44).toList();
            if(active.isEmpty())return;
            var moons=active.stream().filter(e->e.p.mode()==0).limit(2).toList();
            if(!moons.isEmpty())context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(SURFACE),(pose,v)->{
                for(var e:moons)moonSurface(pose,v,e.p,cam,now-e.born);
            });
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(MATERIAL),(pose,v)->{
                for(var e:active)if(e.p.mode()!=0||moons.contains(e))draw(pose,v,e,cam,now,camera.cameraEntityPartialTicks);
            });
        });
    }
    private static void draw(PoseStack.Pose pose,VertexConsumer v,Effect e,Vec3 cam,double now,float partial){
        var p=e.p;double age=Math.max(0,now-e.born);
        if(!p.valid()||age>p.delay()+p.duration())return;
        counts[p.mode()]++;Mesh g=new Mesh(pose,v,1);
        switch(p.mode()){
            case 0->timeline(g,p,cam,age,partial);
            case 1,6->flight(g,p,cam,age);
            case 2->judgment(g,p,cam,age);
            case 4->warning(g,p.start().subtract(cam),age,p.full());
            case 5->impact(g,p,cam,age);
        }
    }
    private static void timeline(Mesh g,Artemis98MoonfallPayload p,Vec3 cam,double age,float partial){
        Vec3 c=p.start().subtract(cam),moon=p.control().subtract(cam),eye=p.end().subtract(cam);
        if(age<24){
            Vec3 anchor=eye.add(0,-.25,0);
            Vec3 axis=unit(moon.subtract(anchor));
            if(world.getEntity(p.caster()) instanceof LivingEntity le){
                anchor=le.getEyePosition(partial).subtract(cam).add(0,-.35,0);
                axis=unit(moon.subtract(anchor));
            }
            // The invocation arrow forms from bowstring light, then lifts
            // toward heaven at the chosen world-space position.
            double f=ease(age/19),fly=ease((age-20)/4);
            Vec3 at=anchor.add(axis.scale(.78+fly*2.3));
            if(f>.02)arrow(g,at,axis,1.6+1.25*f,.085+.045*f,(float)f,p.full(),true);
            for(int sign:new int[]{-1,1}){
                var b=basis(axis);Vec3 dir=b.u().scale(sign);
                crescent(g,at.add(dir.scale(.28)),dir,b.v(),axis,.55*f,.035,.9f*(float)f,BLUE);
            }
        }
        if(age>=24&&age<50){
            // A visible luminous arrow carries the invocation from the
            // caster to the astronomical globe. No damaging upward ray.
            double q=ease((age-24)/17);
            if(q<1){Vec3 at=eye.lerp(moon,q);Vec3 axis=unit(moon.subtract(eye));arrow(g,at,axis,1.8,.08,(float)(1-q*.8),p.full(),true);}
        }
        if(age>=25){
            double rise=ease((age-25)/22),end=ease((age-128)/32);
            double radius=p.compact()?Math.max(.12,Math.min(1.2,p.control().y-p.start().y)*.43):p.full()?7.5:6.5;
            double r=radius*rise*(1-.50*end);
            if(r>.03&&end<.995){
                float opacity=(float)(rise*(1-end)*.98);
                if(!p.compact())corona(g,moon,r,age,opacity,p.full());
                if(age>42&&age<120){
                    int ribbons=quality()==0?2:quality()==1?3:p.full()?7:5;
                    for(int i=0;i<ribbons;i++){
                        double angle=i*TAU/ribbons+age*.013,span=(p.full()?22:18)*(.47+.12*(i%3));
                        Vec3 down=c.add(Math.cos(angle)*span,1.0,Math.sin(angle)*span);
                        Vec3 top=moon.add(Math.cos(angle)*r*.72,-r*.55,Math.sin(angle)*r*.72);
                        // Sparse tapered silver shafts, restrained and translucent.
                        g.beam(top,down,.025+.012*rise,MIST,(float)(rise*.14*(1-end)),4);
                    }
                }
            }
            if(age>=128&&age<=153){
                double f=sat((age-128)/25);float a=(float)(1-f);
                for(int i=0;i<(p.full()?15:11);i++){
                    double ang=i*2.399963+age*.03,y=-.55+.95*hash(i,12);
                    Vec3 d=dir(ang,y),pos=moon.add(d.scale(radius*(.6+f*1.6)));
                    crescent(g,pos,basis(d).u(),basis(d).v(),d,.16+.40*(1-f),.03,a*.7f,i%3==0?LILAC:MOON);
                }
            }
        }
        if(p.full()&&age>=109&&age<134){
            double t=sat((age-109)/24),show=ease(t*6)*ease((1-t)*5);
            // Full moon manifests purely astronomical filigree; no animal silhouettes.
            if(!p.compact())constellation(g,c,t,age,(float)show);
        }
    }
    private static Vec3 surface(Vec3 c,double r,double theta,double lat){double cos=Math.cos(lat);return c.add(Math.cos(theta)*cos*r,Math.sin(lat)*r,Math.sin(theta)*cos*r);}
    /** Seam-free equirectangular lunar albedo, 2048x1024, with continuous UVs and smooth directional shading. */
    private static void moonSurface(PoseStack.Pose pose,VertexConsumer v,Artemis98MoonfallPayload p,Vec3 cam,double age){
        if(age<25)return;
        double rise=ease((age-25)/22),end=ease((age-128)/32),radius=p.compact()?Math.max(.12,Math.min(1.2,p.control().y-p.start().y)*.43):p.full()?7.5:6.5;
        double r=radius*rise*(1-.50*end);Vec3 c=p.control().subtract(cam);
        float alpha=(float)(rise*(1-end)*.99*ease((c.length()-r*.55)/2.0));
        if(r<.03||alpha<.01)return;
        int q=quality(),n=q==0?24:q==1?40:q==2?64:96,m=n/2;
        if(c.length()>70||p.compact()){n=Math.min(n,40);m=n/2;}
        double spin=age*.006;
        Vec3[][] points=new Vec3[n+1][m+1];
        for(int i=0;i<=n;i++)for(int j=0;j<=m;j++)points[i][j]=surface(c,r,i*TAU/n+spin,-Math.PI/2+j*Math.PI/m);
        for(int i=0;i<n;i++)for(int j=0;j<m;j++){
            lunarVertex(pose,v,c,points[i][j],i/(double)n,1-j/(double)m,alpha);
            lunarVertex(pose,v,c,points[i][j+1],i/(double)n,1-(j+1)/(double)m,alpha);
            lunarVertex(pose,v,c,points[i+1][j+1],(i+1)/(double)n,1-(j+1)/(double)m,alpha);
            lunarVertex(pose,v,c,points[i+1][j],(i+1)/(double)n,1-j/(double)m,alpha);
        }
    }
    private static void lunarVertex(PoseStack.Pose pose,VertexConsumer v,Vec3 c,Vec3 p,double u,double w,float a){
        Vec3 n=unit(p.subtract(c));double light=.67+.33*Math.max(0,n.dot(unit(new Vec3(-.4,.78,.45))));
        int k=(int)(255*light);int col=(Math.round(255*a)<<24)|(k<<16)|(k<<8)|255;
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(col).setUv((float)u,(float)w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
    private static void flight(Mesh g,Artemis98MoonfallPayload p,Vec3 cam,double age){
        boolean finalArrow=p.mode()==6;
        double q=sat((age-p.delay())/p.duration()),form=ease(age/Math.max(1,p.delay()));
        Vec3 a=p.start(),b=p.control(),c=p.end(),at=Artemis98MoonfallPayload.path(a,b,c,q);
        Vec3 axis=unit(Artemis98MoonfallPayload.path(a,b,c,Math.min(1,q+.025)).subtract(Artemis98MoonfallPayload.path(a,b,c,Math.max(0,q-.025))));
        double length=finalArrow?(p.full()?5.0:4.5):1.15+(.16*hash(p.shot(),4));
        double close=ease((at.distanceTo(cam)-.55)/1.5);
        arrow(g,at.subtract(cam),axis,length*(.20+.80*form),finalArrow?.19:.055,(float)(form*close),p.full(),finalArrow);
        if(age>=p.delay()){
            double distance=at.distanceTo(cam),near=ease((distance-.8)/2.4);
            int n=quality()==0?(finalArrow?6:3):quality()==1?(finalArrow?10:5):quality()==2?(finalArrow?18:12):(finalArrow?24:16);
            if(distance>60)n=Math.min(n,7);
            Vec3 prev=at.subtract(cam);double dt=finalArrow?.025:.032;
            for(int i=1;i<=n;i++){
                double t=q-i*dt;if(t<0)t=0;
                Vec3 pos=Artemis98MoonfallPayload.path(a,b,c,t).subtract(cam);
                float fade=(float)((1-i/(double)(n+1))*near);
                g.beam(prev,pos,(finalArrow?.15:.045)*fade,BLUE,fade*.64f,5);
                g.beam(prev,pos,(finalArrow?.055:.018)*fade,MOON,fade*.94f,4);
                if(quality()>=2&&i<n-2&&distance<60){
                    var plane=basis(axis);double turn=q*TAU*1.7-i*.37;
                    for(int side:new int[]{-1,1}){
                        double radius=(finalArrow?.36:.11)*fade*side;
                        Vec3 aa=prev.add(plane.point(turn,radius,0)),bb=pos.add(plane.point(turn-.37,radius*.95,0));
                        g.beam(aa,bb,(finalArrow?.025:.011)*fade,LILAC,fade*.66f,4);
                    }
                }
                if(i%3==0&&prev.distanceToSqr(pos)>.0001){
                    var basis=basis(axis);Vec3 s=basis.u().scale((i%2==0?1:-1)*.08*length),e=pos.add(s).subtract(axis.scale(.10*length));
                    g.beam(pos,e,.022,MOON,fade*.75f,4);
                }
                prev=pos;
            }
        }
    }
    /** Three-dimensional spearhead, shaft and individually swept fletching. */
    private static void arrow(Mesh g,Vec3 tip,Vec3 axis,double l,double w,float a,boolean full,boolean large){
        var p=basis(axis);Vec3 rear=tip.subtract(axis.scale(l)),base=tip.subtract(axis.scale(.28*l));
        g.beam(rear,base,w*.38,BLUE,a*.90f,6);
        g.beam(rear,tip,w*.15,IVORY,a,5);
        g.crystal(tip.subtract(axis.scale(l*.10)),axis,w*1.20,l*.24,0,17,SLATE,IVORY,a);
        int blades=large?(full?4:3):2;
        for(int k=0;k<blades;k++){
            double angle=k*TAU/blades;Vec3 radial=p.point(angle,1,0),n=unit(axis.cross(radial));
            Vec3 p0=tip.subtract(axis.scale(.07*l)),p1=p0.add(radial.scale(w*2.5)).subtract(axis.scale(.17*l));
            Vec3 p2=tip.subtract(axis.scale(.33*l)).add(radial.scale(w*.55)),p3=base;
            g.q(p0,p1,p2,p3,mix(BLUE,IVORY,.45),a*.89f);
            g.beam(p0,p1,w*.11,IVORY,a,4);g.beam(p1,p2,w*.095,LILAC,a,4);
            if(quality()>=2){
                // Layered bevels catch silver light while the central blade stays deep blue.
                Vec3 ridge=p0.lerp(p2,.58).add(radial.scale(w*.30)).add(n.scale(w*.18));
                g.q(p0,p1,ridge,p0,mix(SLATE,BLUE,.42),a*.94f);
                g.q(p1,p2,ridge,p1,mix(BLUE,IVORY,.62),a*.90f);
                g.beam(p0,ridge,w*.042,MOON,a*.85f,4);g.beam(ridge,p2,w*.045,IVORY,a*.80f,4);
            }
            if(large){Vec3 cn=tip.subtract(axis.scale(.17*l));crescent(g,cn,radial,axis,n,w*1.65,w*.15,a*.9f,BLUE);}
        }
        for(int k=0;k<3;k++){
            Vec3 side=p.point(k*TAU/3+.15,1,0);
            for(int i=0;i<4;i++){
                double d=i*.035*l;Vec3 b=rear.add(axis.scale(.28*l-d)),f=rear.add(axis.scale(.06*l-d*.2)).add(side.scale(w*(2.0-i*.31)));
                g.q(b,b.add(side.scale(w*.15)),f, f.subtract(axis.scale(.045*l)),i%2==0?MOON:BLUE,a*.73f);
                g.beam(b,f,w*.065,IVORY,a*.90f,4);
            }
        }
    }
    private static void crescent(Mesh g,Vec3 c,Vec3 u,Vec3 up,Vec3 normal,double r,double thickness,float alpha,int color){
        if(r<.025||alpha<.02)return;Vec3[] pts=new Vec3[19];double[] w=new double[19];
        for(int i=0;i<19;i++){double t=i/18.,a=-1.40+2.8*t;pts[i]=c.add(u.scale(r*Math.cos(a)-r*.43)).add(up.scale(r*Math.sin(a))).add(normal.scale(.09*r*Math.sin(Math.PI*t)));w[i]=.006+thickness*envelope(t);}
        g.sweep(pts,basis(normal),w,color,alpha);
        for(int i=1;i<19;i++)g.beam(pts[i-1],pts[i],Math.max(.004,thickness*.22),IVORY,alpha*.9f,4);
    }
    private static void warning(Mesh g,Vec3 c,double age,boolean full){
        float a=(float)(.46+.43*Math.sin(age*.31)*Math.sin(age*.31));double r=6;
        // Six slim silver arrowheads on the safe boundary. No full magical disc.
        for(int i=0;i<8;i++){
            double th=i*TAU/8;Vec3 d=dir(th,0),x=c.add(d.scale(r)),inner=x.subtract(d.scale(.60));
            Vec3 tangent=unit(Y.cross(d));
            g.beam(x.add(tangent.scale(.35)),inner,.055,MOON,a,4);g.beam(x.subtract(tangent.scale(.35)),inner,.055,MOON,a,4);
            g.beam(x.add(0,.08,0),x.add(0,.7,0),.026,BLUE,a*.85f,4);
        }
        // Narrow short beacon at the fixed impact point, readable underground.
        g.beam(c.add(0,.14,0),c.add(0,2.8,0),.029,LILAC,a*.65f,4);
    }
    private static void impact(Mesh g,Artemis98MoonfallPayload p,Vec3 cam,double age){
        if(p.duration()<4)return;
        Vec3 pos=p.start().subtract(cam),axis=unit(p.start().subtract(p.control())),side=basis(axis).u();
        double f=sat(age/p.duration());float a=(float)(1-f);
        int petals=quality()>=2?5:3;
        if(age<10)for(int k=0;k<petals;k++){
            Vec3 d=side.scale(Math.cos(k*TAU/petals)).add(basis(axis).v().scale(Math.sin(k*TAU/petals)));
            crescent(g,pos.add(d.scale(.14+.45*f)),d,axis,unit(d.cross(axis)),.18+.30*ease(age/10),.035,a*.8f,k%2==0?MOON:BLUE);
        }
        // A fading suspended/embedded shaft at the collision, not a sphere.
        arrow(g,pos,axis,.45,.025,a*.55f,p.full(),false);
        for(int k=0;k<3;k++){Vec3 d=basis(axis).point(k*TAU/3,1,0),tip=pos.add(d.scale(.2+.4*f)).add(0,.14+.3*f,0);g.beam(pos,tip,.015,IVORY,a*.7f,4);}
    }
    private static void judgment(Mesh g,Artemis98MoonfallPayload p,Vec3 cam,double age){
        Vec3 c=p.start().subtract(cam);double f=sat(age/p.duration()),open=ease(age/8);float a=(float)(.96*(1-f));
        double radius=(p.full()?6.7:5.8)*open;
        // Powerful vertical lunar plume with a tapered rather than cylindrical core.
        int spokes=quality()==3?16:quality()==2?12:8;
        float near=(float)ease((c.length()-.9)/2.5);a*=near;
        for(int i=0;i<spokes;i++){
            double th=i*TAU/spokes+age*.045;Vec3 d=dir(th,0);
            Vec3 start=c.add(d.scale(.24+f*.6)),end=c.add(d.scale(.5+f*2.0)).add(0,(p.compact()?2.1:7.8)*open*(1-.62*f),0);
            if(start.distanceToSqr(end)>.0001)g.beam(start,end,.07+.11*(1-f),i%3==0?MOON:BLUE,a*.78f,5);
        }
        if(radius>.05){
            int petals=quality()==3?12:quality()==2?9:5;
            for(int k=0;k<petals;k++){
                double th=k*TAU/petals+f*.2;
                Vec3 d=dir(th,0),s=unit(d.cross(Y)),mid=c.add(d.scale(radius*.42)).add(0,radius*.11,0);
                crescent(g,mid,d,Y,s,radius*.55,.055+.11*(1-f),a*.94f,k%2==0?MOON:LILAC);
                // A localized curved spatial air displacement, not a flat seal.
                Vec3[] pts=new Vec3[15];double[] w=new double[15];
                for(int j=0;j<15;j++){double u=j/14.,angle=u*1.5;pts[j]=c.add(d.scale(radius*Math.sin(angle))).add(0,radius*.58*Math.cos(angle),0);w[j]=.015+.045*envelope(u);}
                g.sweep(pts,basis(s),w,MIST,a*.45f);
                if(quality()>=2){
                    Vec3 tip=c.add(d.scale(radius*.97)).add(0,radius*.14,0),stem=c.add(d.scale(radius*.28)).add(0,radius*.03,0);
                    g.crystal(tip,Y,.075+.04*(1-f),.55*(1-f)+.1,th,5,SLATE,MOON,a*.76f);
                    g.beam(stem,tip,.022,BLUE,a*.48f,4);
                }
            }
        }
        for(int j=0;j<13;j++){
            double th=j*2.399963,rr=radius*(.2+.65*hash(j,14));Vec3 d=dir(th,0),tip=c.add(d.scale(rr)).add(0,.25+f*(1.2+hash(j,2)),0);
            Vec3 tail=c.add(d.scale(rr*.55)).add(0,.1,0);
            g.beam(tail,tip,.023,MOON,a*.70f,4);
            g.q(tip,tip.add(d.scale(.24)),tip.add(d.scale(.11)).add(0,.32,0),tip.add(0,.12,0),IVORY,a*.65f);
        }
    }
    /** Crescent-shaped radial corona petals, bevels and star crystals orbit with the actual moon.
     * Only the celestial sculpture is large: no full-screen alpha overlay. */
    private static void corona(Mesh g,Vec3 c,double r,double age,float a,boolean full){
        double distance=c.length();double near=ease((distance-r*.9)/3.0);a*=near;
        if(a<.015)return;
        int q=quality(),petals=q==0?5:q==1?8:q==2?12:16;
        if(distance>68)petals=Math.min(petals,8);
        // Closely fitted smooth shells produce a bounded soft atmospheric rim; fade away near camera.
        int shell=q>=2?3:1;
        for(int i=0;i<shell;i++)g.sphere(c,r*(1.015+.035*i),i==0?0xc8e6ff:i==1?0x8d98dd:0x6b98cf,a*(i==0?.095f:i==1?.045f:.022f),q>=2?24:18,q>=2?12:9,age*.004);
        Plane orbital=tilt(age*.009,1.2+.12*Math.sin(age*.03));
        for(int k=0;k<petals;k++){
            double turn=k*TAU/petals+age*.012,shape=1+.05*Math.sin(k*2.7+age*.08),size=r*(full?.64:.51)*shape;
            Vec3 radial=orbital.point(turn,1,0),tangent=unit(orbital.n().cross(radial));
            Vec3 origin=c.add(radial.scale(r*1.12));int steps=q>=2?22:12;
            Vec3[] points=new Vec3[steps+1];double[] widths=new double[steps+1];
            for(int j=0;j<=steps;j++){
                double t=j/(double)steps,curve=Math.sin(Math.PI*t);
                points[j]=origin.add(tangent.scale((t-.5)*size*1.20)).add(radial.scale(curve*size*.43)).add(orbital.n().scale(Math.sin(t*TAU)*size*.23));
                widths[j]=r*(.002+.024*curve*curve);
            }
            g.sweep(points,orbital,widths,k%3==0?LILAC:BLUE,a*.58f);
            for(int j=2;j<=steps;j+=2)g.beam(points[j-2],points[j],r*.003,IVORY,a*.82f,4);
            if(q>=2){
                Vec3 tip=points[steps/2].add(radial.scale(r*.045));g.crystal(tip,radial,r*.019,r*.11,turn,6,SLATE,MOON,a*.83f);
            }
        }
        if(q>=1){
            // Unequal lifted orbital segments, with twelve articulated lunar phase points.
            Plane second=tilt(-age*.007+1.1,.62);int arcs=q>=2?6:3;
            for(int k=0;k<arcs;k++){
                int steps=q>=2?15:9;Vec3[] points=new Vec3[steps+1];double[] widths=new double[steps+1];
                for(int i=0;i<=steps;i++){
                    double t=i/(double)steps,th=k*TAU/arcs+t*(TAU/arcs*.76)+age*.009;
                    points[i]=c.add(second.point(th,r*(1.25+.09*Math.sin(t*Math.PI)),r*.08*Math.sin(t*TAU)));widths[i]=r*(.002+.007*envelope(t));
                }
                g.sweep(points,second,widths,MOON,a*.48f);
                Vec3 middle=points[steps/2];g.crystal(middle,unit(middle.subtract(c)),r*.012,r*.075,k,5,BLUE,IVORY,a*.66f);
            }
        }
    }
    /** Two intersecting three-dimensional constellations fold in toward Moonfall Judgment.
     * Astronomical, abstract petals, orbital arcs and stars only; never creature silhouettes. */
    private static void constellation(Mesh g,Vec3 c,double t,double age,float alpha){
        if(alpha<.015)return;
        double near=ease((c.length()-2.0)/3.0);alpha*=near;
        int q=quality(),layers=q>=2?3:2,petals=q>=2?7:5,steps=q>=2?18:12;
        for(int layer=0;layer<layers;layer++){
            double r=(12.4-layer*2.0)*(1-.67*ease(t)),h=2.2+layer*1.45;
            for(int k=0;k<petals;k++){
                Vec3[] points=new Vec3[steps+1];double[] width=new double[steps+1];
                for(int i=0;i<=steps;i++){
                    double u=i/(double)steps,th=k*TAU/petals+u*TAU/petals*.81+age*(layer%2==0?.015:-.019),wave=Math.sin(Math.PI*u);
                    double rr=r*(.7+.30*wave);points[i]=c.add(Math.cos(th)*rr,h*wave+.15,Math.sin(th)*rr);
                    width[i]=.015+.065*wave;
                }
                g.sweep(points,basis(Y),width,layer==1?LILAC:BLUE,alpha*.72f);
                for(int i=2;i<=steps;i+=2)g.beam(points[i-2],points[i],.013,IVORY,alpha*.76f,4);
                Vec3 peak=points[steps/2];g.crystal(peak,Y,.10,.35+layer*.13,k,6,SLATE,MOON,alpha*.92f);
                if(layer==layers-1&&q>=2){Vec3 above=peak.add(0,.55,0);g.beam(peak,above,.018,IVORY,alpha*.66f,4);}
            }
        }
    }
}
