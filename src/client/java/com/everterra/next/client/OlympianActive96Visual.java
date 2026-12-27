package com.everterra.next.client;
import com.everterra.next.mining.OlympianActive96Payload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** Original independent utility geometry: no shared weapon shader/dispatch. */
public final class OlympianActive96Visual {
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/active96_material.png");
    private static final int GOLD=0xd6a13a,SUN=0xffe6a3,IVORY=0xfff4da,GRAPE=0x9446b3,WINE=0x5e204e,LEAF=0x5fb965,AMBER=0xf2a34f,TEAL=0x59e2c7,THREAD=0xdcc4ff,VIOLET=0xbb69f7,IRON=0x302333;
    private static ClientLevel world;
    private static final List<Effect> EFFECTS=new ArrayList<>();
    private static final long[] COUNTS=new long[10];
    private record Effect(OlympianActive96Payload p,long born){}
    private OlympianActive96Visual(){}
    public static long drawCount(int style){return COUNTS[Math.clamp(style,0,9)];}
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(OlympianActive96Payload.TYPE,(p,context)->{
            ClientLevel l=context.client().level;if(l==null||!p.valid()||!p.dimension().equals(l.dimension().identifier().toString()))return;
            touch(l);
            if(p.style()==9){EFFECTS.removeIf(e->e.p.style()==6&&e.p.caster()==p.caster());return;}
            if(EFFECTS.size()>=64)EFFECTS.remove(0);
            EFFECTS.add(new Effect(p,l.getGameTime()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{touch(mc.level);if(world!=null)EFFECTS.removeIf(e->world.getGameTime()-e.born>e.p.duration());});
        LevelRenderEvents.COLLECT_SUBMITS.register(context->{
            if(world==null||world!=Minecraft.getInstance().level||EFFECTS.isEmpty())return;
            var camera=context.levelState().cameraRenderState;Vec3 cam=camera.pos;double now=world.getGameTime()+camera.cameraEntityPartialTicks;
            var frame=EFFECTS.stream().filter(e->cam.distanceToSqr(e.p.center())<72*72&&now-e.born<=e.p.duration()).sorted(Comparator.comparingDouble(e->e.p.center().distanceToSqr(cam))).limit(16).toList();
            if(!frame.isEmpty())context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(MATERIAL),(pose,v)->{for(var e:frame)draw(pose,v,e.p,Math.max(0,now-e.born),e.p.center().subtract(cam));});
        });
    }
    private static void touch(ClientLevel l){if(l!=world){world=l;EFFECTS.clear();}}
    private static float a(double t){return (float)sat(t);}
    static void draw(PoseStack.Pose pose,VertexConsumer v,OlympianActive96Payload p,double age,Vec3 c){
        if(!p.valid()||age<0||age>p.duration())return;
        int s=p.style();COUNTS[s]++;
        double f=sat(age/p.duration()),r=p.radius(),up=ease(Math.min(1,age/6));float alpha=a(up*(1-ease((f-.83)/.17)));
        Mesh g=new Mesh(pose,v,alpha,age,p.center().subtract(c),c.length());
        switch(s){
            case 0->sun(g,c,r,age,f,alpha);
            case 1->renew(g,c,r,age,f,alpha);
            case 2->vine(g,c,r,age,f,alpha);
            case 3->revel(g,c,r,age,f,alpha);
            case 4,5->pithos(g,c,r,age,f,s==4,alpha);
            case 6->spindle(g,c,r,age,alpha);
            case 7->returnThread(g,c,r,age,f,alpha);
        }
    }
    private static Vec3 arc(Vec3 c,double angle,double r,double h){return c.add(Math.cos(angle)*r,h,Math.sin(angle)*r);}
    /** Apollo's giant luminous carved lyre and five plucked sun strings.
     * Expanding golden petal waves, not a copy of combat magic. */
    private static void sun(Mesh g,Vec3 c,double r,double age,double f,float a){
        double open=ease(age/8),h=3.3*open;Vec3 mid=c.add(0,1.0+Math.sin(f*Math.PI)*.36,0);Plane p=new Plane(X,Y,Z);
        for(int s:new int[]{-1,1}){
            Vec3[] pts=new Vec3[21];double[] w=new double[21];
            for(int i=0;i<21;i++){double t=i/20.;pts[i]=mid.add(s*h*(.10+.32*Math.sin(t*2.6)),h*t,0);w[i]=h*(.04+.035*envelope(t));}
            g.sweep(pts,p,w,GOLD,a);
            g.crystal(pts[20],Y,h*.1,h*.27,age*.03,s,AMBER,SUN,a);
        }
        g.beam(mid.add(-.32*h,.83*h,0),mid.add(.32*h,.83*h,0),.078*h,GOLD,a,6);
        for(int i=0;i<5;i++){
            double x=(i-2)*.105*h;Vec3 low=mid.add(x*.35,.13*h,0),high=mid.add(x,.83*h,0);Vec3 prev=low;
            for(int j=1;j<=20;j++){double q=j/20.;Vec3 next=low.lerp(high,q).add(0,0,.10*h*Math.sin(q*Math.PI)*Math.sin(age*.59+i*1.7+q*7));g.beam(prev,next,.012*h,i%2==0?SUN:IVORY,a,4);prev=next;}
        }
        double radius=r*ease(f/.72);
        for(int i=0;i<12;i++){
            double angle=i*TAU/12+age*.012;Vec3[] path=new Vec3[17];double[] w=new double[17];
            for(int j=0;j<17;j++){double t=j/16.,rr=radius*(.14+.86*t);path[j]=arc(c,angle+.33*Math.sin(Math.PI*t),rr,.1+.35*Math.sin(Math.PI*t));w[j]=.04+.14*envelope(t);}
            g.sweep(path,basis(Y),w,i%3==0?IVORY:GOLD,a*.72f);
            Vec3 tip=path[16];g.crystal(tip,Y,.09,.29,age*.08,i,GOLD,SUN,a*.80f);
        }
    }
    /** Gold feather shapes rise only at ally locations that were truly healed. */
    private static void renew(Mesh g,Vec3 c,double r,double age,double f,float a){
        for(int s:new int[]{-1,1})for(int i=0;i<5;i++){double ang=s*(.5+i*.34)+age*.08;Vec3 start=c.add(0,.22+f*1.8,0);Vec3 end=arc(start,ang,r*(.5+i*.10),.65+.2*i);
            Vec3 m=start.lerp(end,.5).add(0,.24,0);
            g.beam(start,m,.065,SUN,a,4);g.beam(m,end,.035,IVORY,a,4);
            g.crystal(m,unit(end.subtract(start)),.09,.28,age*.1,i,GOLD,SUN,a);}
        g.crystal(c.add(0,1.4+f*.8,0),Y,.11,.36,age*.09,4,SUN,IVORY,a);
    }
    /** Dionysian vine grows over the floor and sprouts leaves, grapes and
     * curling tendrils; true 3D vegetation form, not a generic ring. */
    private static void vine(Mesh g,Vec3 c,double r,double age,double f,float a){
        double grow=ease(f/.72);for(int i=0;i<7;i++){
            double ang=i*TAU/7+age*.009;Vec3[] path=new Vec3[29];double[] widths=new double[29];
            for(int j=0;j<29;j++){double t=j/28.*grow;path[j]=arc(c,ang+.55*Math.sin(t*7),r*t,.11+.48*envelope(t)+.38*Math.sin(t*11)*Math.sin(t*11));widths[j]=.04+.12*envelope(t);}
            g.sweep(path,basis(Y),widths,LEAF,a*.86f);
            for(int j=3;j<29;j+=6){
                Vec3 p=path[j];double t=j/28.;Vec3 side=dir(ang+1.35*(j%2==0?1:-1),.18);
                g.crystal(p.add(side.scale(.24)),side,.16,.64,age*.02,j+i,0x214a27,LEAF,a);
                if(j%2==1)for(int k=0;k<3;k++)g.crystal(p.add(side.scale(.29)).add(.10*k,.15*k,0),Y,.12,.21,age*.04,j+k,WINE,GRAPE,a);
            }
        }
        for(int i=0;i<6;i++){Vec3 p=arc(c,i*TAU/6+f,r*.55*grow,.5);g.spiral(p,basis(Y),.31,.50,age*.07,1.4,.045,GRAPE,a,16,false);}
    }
    /** Two orbiting theatrical masks and curling grape wisps at actually
     * confused hostiles. Mask has shaped brows, cheeks and luminous eyes. */
    private static void revel(Mesh g,Vec3 c,double r,double age,double f,float a){
        for(int i=0;i<2;i++){
            double ang=age*.075+i*Math.PI;Vec3 p=arc(c,ang,r,2.05),front=dir(ang,0),side=unit(front.cross(Y));
            g.crystal(p,Y,.26,.47,ang,i,WINE,GOLD,a*.90f);
            for(int s:new int[]{-1,1}){
                Vec3 eye=p.add(side.scale(s*.105)).add(front.scale(.16)).add(0,.07,0);
                g.beam(eye.add(side.scale(-.065)),eye.add(side.scale(.065)),.027,THREAD,a,4);
                g.crystal(p.add(side.scale(s*.19)).add(0,.1,0),unit(side.scale(s).add(Y)),.11,.26,age*.07,s,WINE,GRAPE,a);
            }
            g.beam(p.add(front.scale(.18)).add(side.scale(-.09)).add(0,-.11,0),p.add(front.scale(.18)).add(side.scale(.09)).add(0,-.13,0),.025,AMBER,a,4);
            g.spiral(p,basis(Y),.38,.52,age*.12+i,1.3,.037,i==0?GRAPE:LEAF,a*.74f,19,true);
        }
    }
    /** Pandora's jar opens in mid-air; different manifestations for a golden
     * blessing or black/violet curse. Both use the same tangible clay vessel. */
    private static void pithos(Mesh g,Vec3 c,double r,double age,double f,boolean good,float a){
        Vec3 center=c.add(0,1.1+f*.45,0);double rise=ease(age/9);
        double[] radial={.38,.57,.75,.72,.48,.41};double[] heights={0,.18,.48,.78,1.05,1.18};int N=24;
        for(int j=0;j<radial.length-1;j++)for(int i=0;i<N;i++){
            double x=i*TAU/N,y=(i+1)*TAU/N;Vec3 A=arc(center,x,radial[j],heights[j]),B=arc(center,y,radial[j],heights[j]),C=arc(center,y,radial[j+1],heights[j+1]),D=arc(center,x,radial[j+1],heights[j+1]);
            g.grad(A,B,C,D,0x945b41,0xc98d64,a,a);
        }
        for(double y:new double[]{.21,.88,1.18})g.orbit(center.add(0,y,0),basis(Y),y<.9?.60:.43,.045,0,TAU,age,GOLD,a,24);
        Vec3 lid=center.add(.44*rise,1.20+rise*.89,0);g.crystal(lid,Y,.48,.23,age*.062,5,0x8f593e,GOLD,a);
        for(int i=0;i<9;i++){double ang=i*TAU/9+age*.025;Vec3[] path=new Vec3[19];double[] w=new double[19];
            for(int j=0;j<19;j++){double t=j/18.,rr=r*.62*rise*t;path[j]=arc(center,ang+(good?.8:-1.4)*t,rr,1.18+rise*(good?2.1:1.6)*Math.sin(t*Math.PI*.85));w[j]=(.04+.11*envelope(t))*rise;}
            int col=good?(i%2==0?SUN:TEAL):(i%2==0?VIOLET:WINE);g.sweep(path,basis(Y),w,col,a);
            g.crystal(path[18],dir(ang,.45),.16,.42,age*.11,i,good?GOLD:IRON,good?IVORY:VIOLET,a);
        }
        g.orbit(center.add(0,1.18,0),basis(Y),.42,.055,age*.1,TAU,age,good?SUN:VIOLET,a,24);
    }
    /** Ananke's stationary knot remains at the real saved anchor, visible
     * as a levitating spindle with fine interwoven fate threads. */
    private static void spindle(Mesh g,Vec3 c,double r,double age,float a){
        Vec3 mid=c.add(0,1.15+.11*Math.sin(age*.06),0);
        g.beam(mid.add(0,-.68,0),mid.add(0,.68,0),.069,GOLD,a,6);
        g.crystal(mid,Y,.38,.78,age*.05,6,GOLD,THREAD,a);
        for(int i=0;i<3;i++){
            Plane p=tilt(i*Math.PI/3,1.04);g.spiral(mid,p,r*(.45+i*.18),.42,age*.04+i*2.1,2.4,.035,i==1?GOLD:THREAD,a,42,false);
        }
        for(int i=0;i<7;i++){double ang=i*TAU/7+age*.014;Vec3 p=arc(c,ang,r*.9,.13);g.beam(p,mid,.019,THREAD,a*.70f,4);g.crystal(p,Y,.05,.18,age*.05,i,VIOLET,THREAD,a);}
    }
    private static void returnThread(Mesh g,Vec3 c,double r,double age,double f,float a){
        for(int i=0;i<4;i++){
            Plane p=tilt(i*Math.PI/4,.72);g.spiral(c.add(0,1.1,0),p,r*(.2+.8*f),1.50*(1-f),age*.12+i,1.8,.049,i%2==0?GOLD:THREAD,a,31,false);
        }
        for(int i=0;i<8;i++){
            Vec3 p=arc(c,i*GOLDEN+age*.1,r*f,.15+Math.sin(Math.PI*f)*1.2);
            g.crystal(p,Y,.11*(1-f),.33*(1-f),age*.08,i,GOLD,THREAD,a);}
    }
}
