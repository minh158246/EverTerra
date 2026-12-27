package com.everterra.next.client;

import com.everterra.next.mining.Artemis99Comet;
import com.everterra.next.mining.Artemis98PhantomHunt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** Sculpted moonlight comets and curved luminous seals. The wake follows
 * real networked projectile positions, not a fake animal or billboard. */
public final class Artemis98PhantomRenderer extends EntityRenderer<Artemis99Comet,Artemis98PhantomRenderer.State>{
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/artemis_lunar_material.png");
    private static final int CORE=0xf6feff,DEEP=0x335da3,MID=0x74b3ea,PEARL=0xd0e9ff,LILAC=0xbab2f9,CHAMPAGNE=0xffecba;
    private static volatile long geometryFrames,flightFrames,impactFrames;
    public Artemis98PhantomRenderer(EntityRendererProvider.Context c){super(c);shadowRadius=0;}
    public static void register(){EntityRenderers.register(Artemis98PhantomHunt.COMET,Artemis98PhantomRenderer::new);}
    public static long geometryFrames(){return geometryFrames;}
    public static long runFrames(){return flightFrames;}
    public static long attackFrames(){return impactFrames;}
    public static final class State extends EntityRenderState{
        double age,burst,distance;boolean full;Vec3 lock;Vec3 direction=Z;List<Vec3> history=List.of();
    }
    @Override public State createRenderState(){return new State();}
    @Override public void extractRenderState(Artemis99Comet e,State s,float partial){
        super.extractRenderState(e,s,partial);s.age=e.age()+partial;s.burst=e.burst()==0?0:e.burst()+partial;s.full=e.enhanced();
        s.history=e.trail();Vec3 d=e.getDeltaMovement();
        if(d.lengthSqr()<.01&&s.history.size()>1)d=s.history.get(0).subtract(s.history.get(1));
        s.direction=unit(d);
        var target=e.lockId()<0?null:e.level().getEntity(e.lockId());s.lock=target!=null&&target.isAlive()?target.getBoundingBox().getCenter():null;
    }
    @Override public void submit(State s,PoseStack pose,SubmitNodeCollector collector,CameraRenderState camera){
        double d=camera.pos==null?20:camera.pos.distanceToSqr(new Vec3(s.x,s.y,s.z));
        int quality=Artemis98Quality.get();
        if(d<72*72&&!s.isInvisible){
            s.distance=Math.sqrt(d);float alpha=(float)(.10+.90*ease((s.distance-.45)/2.2));
            int detail=d>40*40?Math.min(quality,1):quality;
            collector.submitCustomGeometry(pose,RenderTypes.entityTranslucent(MATERIAL),(p,v)->{
                draw(p,v,s,detail,alpha,false);geometryFrames++;if(s.burst>0)impactFrames++;else flightFrames++;
            });
            collector.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(MATERIAL),(p,v)->draw(p,v,s,detail,alpha,true));
        }
        super.submit(s,pose,collector,camera);
    }
    private static Vec3 position(State s){return new Vec3(s.x,s.y,s.z);}
    private static void crescent(Mesh g,Vec3 c,Plane b,double r,double span,double rotation,double w,double depth,int n,int color,float alpha){
        for(int i=0;i<n;i++){
            double f=i/(double)n,j=(i+1)/(double)n,a=rotation+span*(f-.5),z=rotation+span*(j-.5);
            double thick=Math.sin(Math.PI*f),thick2=Math.sin(Math.PI*j);
            Vec3 a0=c.add(b.point(a,r+w*thick,0)),a1=c.add(b.point(a,r-w*thick,0)),a2=c.add(b.point(a,r,depth*thick));
            Vec3 b0=c.add(b.point(z,r+w*thick2,0)),b1=c.add(b.point(z,r-w*thick2,0)),b2=c.add(b.point(z,r,depth*thick2));
            Vec3 a3=c.add(b.point(a,r,-depth*thick)),b3=c.add(b.point(z,r,-depth*thick2));
            g.q(a0,b0,b2,a2,mix(color,CORE,.42),alpha);g.q(a2,b2,b1,a1,color,alpha);
            g.q(a1,b1,b3,a3,mix(color,DEEP,.30),alpha);g.q(a3,b3,b0,a0,color,alpha);
        }
    }
    /** Twisted ribbons run through real historical points with an emissive central spine.
     * A local tapered fallback provides immediate read while the history fills. */
    private static void wake(Mesh g,State s,Vec3 axis,Plane b,double scale,int q,boolean glow,double fade){
        int count=Math.min(s.history.size(),q==0?5:q==1?7:q==2?9:11);
        Vec3 origin=position(s),last=Vec3.ZERO,prevOffset=b.u().scale(.27*scale);
        if(count<2&&s.burst==0){g.beam(axis.scale(-1.1*scale),axis.scale(-.22),.13*scale,glow?CORE:MID,(float)(fade*.80),8);}
        for(int i=0;i<count;i++){
            Vec3 p=s.history.get(i).subtract(origin);
            if(p.lengthSqr()>145||p.distanceToSqr(last)>16)break;
            double f=i/(double)count,w=(.16*(1-f)+.024)*scale;
            float opacity=(float)((1-f)*(1-f)*fade);
            Vec3 step=unit(last.subtract(p)),orth=basis(step).u(),nrm=basis(step).v();
            Vec3 off=orth.scale(Math.cos(i*.82+s.age*.25)*w*2.65).add(nrm.scale(Math.sin(i*.82+s.age*.25)*w*2.65));
            if(last.distanceToSqr(p)>.006){
                g.beam(last,p,glow?w*.47:w,glow?CORE:MID,opacity*(glow?.94f:.63f),glow?6:9);
                if(!glow){
                    Vec3 a=last.add(prevOffset),aa=last.subtract(prevOffset),bb=p.subtract(off),c=p.add(off);
                    g.q(a,c,bb,aa,LILAC,opacity*.35f);
                    g.beam(a,c,w*.38,PEARL,opacity*.94f,6);
                    g.beam(aa,bb,w*.30,0x90cfff,opacity*.84f,6);
                    if(q>=2){
                        Vec3 outer=off.scale(1.52),old=prevOffset.scale(1.52);
                        g.beam(last.add(old),p.add(outer),w*.13,CHAMPAGNE,opacity*.76f,4);
                        g.beam(last.subtract(old),p.subtract(outer),w*.13,PEARL,opacity*.70f,4);
                    }
                }
            }
            prevOffset=off;last=p;
        }
    }
    private static void targetHalo(Mesh g,State s,int n,boolean glow,double scale){
        if(s.lock==null||s.burst>0)return;
        Vec3 c=s.lock.subtract(position(s));double d=c.length();
        if(d<1.05||d>16)return;
        // Offset angular lobes, open center, no full flat disk. Readable through
        // the projectile wake without a large opaque target overlay.
        double a=s.age*.17,r=.85+Math.min(.25,s.full?.22:.10);
        float opacity=(float)(.48+.30*Math.sin(s.age*.18)*Math.sin(s.age*.18));
        Plane p=basis(s.direction);
        for(int k=0;k<2;k++){
            crescent(g,c,p,r,Math.PI*.59,a+k*Math.PI,.075,.08,n,glow?CORE:PEARL,opacity*(glow?.82f:1f));
        }
        if(!glow){
            Plane h=tilt(a,.78);
            crescent(g,c,h,r*1.20,Math.PI*.43,-a,.052,.048,n,LILAC,opacity*.72f);
            for(int k=0;k<4;k++){
                Vec3 x=c.add(p.point(a+k*Math.PI*.5,r*1.07,0));
                g.beam(x,x.add(p.point(a+k*Math.PI*.5,.19,0)),.036,MID,opacity,5);
            }
        }
    }
    private static void draw(PoseStack.Pose pose,VertexConsumer v,State s,int q,float camera,boolean glow){
        double distanceScale=1.05+1.24*ease((s.distance-2.0)/7.5),scale=distanceScale*(s.full?1.15:1);
        Mesh g=new Mesh(pose,v,camera);Vec3 axis=s.direction;Plane b=basis(axis);
        int n=glow?(q>=2?20:12):(q==3?52:q==2?40:q==1?24:16);
        if(s.burst>0){
            double u=sat((s.burst-1)/19),r=(.58+2.22*ease(u))*(s.full?1.15:1);
            // Strong impact remains legible at a distance: quick bloom, then
            // persistent silver/lilac sculpted petals, radial shards and airy decay.
            double fade=(1-ease((u-.28)/.72));
            float alpha=(float)(.95*fade);
            double close=.46+.54*ease((s.distance-1.0)/3.2);
            r*=close;
            for(int k=0;k<(glow?3:4);k++){
                Plane plane=tilt(s.age*.05+k*1.55,.38+k*.48);
                crescent(g,Vec3.ZERO,plane,r*(1-k*.11),Math.PI*1.28,s.burst*.10+k*1.57,
                    (.22*(1-u)+.11)*close,(.23*(1-u)+.055)*close,n,
                    glow?CORE:k==0?MID:k==1?PEARL:k==2?0x8fbbff:LILAC,alpha*(glow?.76f:.93f));
            }
            // Crossed target-sized halo remains at the actual collision point.
            Plane target=basis(axis);
            for(int k=0;k<2;k++){
                crescent(g,Vec3.ZERO,target,(.84+.36*ease(u))*close,Math.PI*.72,
                    s.burst*.10+k*Math.PI,.14*close,.13*close,n,glow?CORE:PEARL,alpha*.91f);
            }
            int fragments=q==3?32:q==2?24:q==1?16:10;
            if(!glow)for(int k=0;k<fragments;k++){
                Vec3 d=dir(k*GOLDEN,2*hash(k,8)-1),a=d.scale(r*(.65+.35*hash(k,9)));
                g.beam(a,a.add(d.scale(.14+.52*(1-u))),.038*close,k%4==0?CHAMPAGNE:PEARL,alpha*.92f,5);
            }
            if(glow&&u<.46){
                g.sphere(Vec3.ZERO,.31*(1-u)*close,CORE,alpha*.86f,14,8,0);
                g.sphere(Vec3.ZERO,.55*close,0x8bcaff,alpha*.20f,12,7,s.age*.04);
            }
            wake(g,s,axis,b,scale,q,glow,fade*Math.max(0,1-u*2));
            return;
        }
        // A deep crystalline comet, triple corona fins, and interlocking
        // crescent blades. Its substantial width is still only visual.
        double r=.20*scale;
        Vec3 head=axis.scale(.56*scale),tail=axis.scale(-.70*scale);
        if(glow){
            g.beam(tail,head,.099*scale,CORE,.96f,10);
            g.sphere(head,.137*scale,CORE,.88f,14,8,s.age*.18);
            g.sphere(axis.scale(.15),.26*scale,0x91c7ff,.30f,12,8,s.age*.07);
        }else{
            g.beam(tail,axis.scale(.21*scale),.128*scale,DEEP,.96f,10);
            for(int i=0;i<8;i++){
                double a=i*TAU/8,z=(i+1)*TAU/8;Vec3 p0=b.point(a,r,0),p1=b.point(z,r,0);
                g.q(head,p0,tail,p1,i%2==0?PEARL:MID,.94f);
            }
            for(int i=0;i<3;i++){
                double a=i*TAU/3+s.age*.14;
                Vec3 p=b.point(a,.39*scale,-.38*scale),edge=b.point(a,.12*scale,-.05);
                g.q(tail,p,edge,b.point(a+.18,.28*scale,-.55*scale),i%2==0?PEARL:LILAC,.94f);
            }
        }
        double cr=.43*scale,rot=s.age*.25;
        crescent(g,axis.scale(-.08*scale),b,cr,Math.PI*1.43,rot,.12*scale,.08*scale,n,glow?CORE:PEARL,glow?.78f:.94f);
        if(q>0||glow)crescent(g,axis.scale(-.29*scale),basis(axis.add(b.u().scale(.52))),cr*.85,Math.PI*1.22,-rot,.076*scale,.065*scale,n,glow?MID:LILAC,glow?.52f:.87f);
        if(q>=2&&!glow)crescent(g,axis.scale(-.52*scale),basis(axis.add(b.v().scale(.35))),cr*.72,Math.PI*.93,rot+.9,.05*scale,.06*scale,n,CHAMPAGNE,.83f);
        wake(g,s,axis,b,scale,q,glow,1);
        targetHalo(g,s,Math.max(12,n/2),glow,scale);
    }
}
