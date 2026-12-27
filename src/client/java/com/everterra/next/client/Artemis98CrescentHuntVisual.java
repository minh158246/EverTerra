package com.everterra.next.client;

import com.everterra.next.mining.Artemis98CrescentPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** An independent three-dimensional lunar-arrow renderer. Geometry follows only real
 * observed projectiles. The parent bow owns its item model, recoil and hand transforms. */
public final class Artemis98CrescentHuntVisual {
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/moonhunter98_material.png");
    private static final int MOON=0xf4faff,IVORY=0xdce6f2,BLADE=0x8bbfe8,VIOLET=0xc1afeb,NAVY=0x26354f;
    private static ClientLevel world;
    private static final ArrayList<Effect> effects=new ArrayList<>();
    private static final Map<Integer,Effect> charge=new HashMap<>();
    private static final Map<Integer,Long> release=new HashMap<>();
    private static final long[] FRAMES=new long[4];
    private static java.util.function.IntSupplier quality=()->2;
    public static void setQuality(java.util.function.IntSupplier supplier){quality=Objects.requireNonNull(supplier);}
    private static int quality(){return Math.clamp(quality.getAsInt(),0,3);}
    private static int steps(int low,int medium,int high,int ultra){return switch(quality()){case 0->low;case 1->medium;case 2->high;default->ultra;};}
    private static final class Effect{
        final Artemis98CrescentPayload msg;final long born;
        final ArrayDeque<Vec3> trail=new ArrayDeque<>();
        long seen=-1;Vec3 lastDirection;
        Effect(Artemis98CrescentPayload msg,long tick){this.msg=msg;born=tick;lastDirection=msg.direction();}
    }
    private Artemis98CrescentHuntVisual(){}
    public static long frames(int mode){return mode>=0&&mode<FRAMES.length?FRAMES[mode]:0;}
    private static void touch(ClientLevel l){if(world!=l){world=l;effects.clear();charge.clear();release.clear();}}
    public static float chargeProgress(int entityId,float partial){
        Effect e=charge.get(entityId);
        return e==null||world==null?0:(float)sat((world.getGameTime()+partial-e.born)/9.);
    }
    public static float releaseProgress(int id,float partial){Long t=release.get(id);return t==null||world==null?0:(float)(1-ease((world.getGameTime()+partial-t)/7.));}
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(Artemis98CrescentPayload.TYPE,(m,ctx)->{
            ClientLevel l=ctx.client().level;if(l==null||!m.valid()||!m.dimension().equals(l.dimension().identifier().toString()))return;
            touch(l);
            if(m.phase()==4||m.phase()==1&&m.variant()==0){Effect prior=charge.remove(m.caster());if(prior!=null)effects.remove(prior);}
            if(m.phase()==4)return;
            if(m.phase()==1&&m.variant()==0)release.put(m.caster(),l.getGameTime());
            if(effects.size()>=96){Effect old=effects.remove(0);charge.values().removeIf(v->v==old);}
            Effect e=new Effect(m,l.getGameTime());effects.add(e);
            if(m.phase()==0)charge.put(m.caster(),e);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            touch(mc.level);if(world==null)return;long now=world.getGameTime();
            release.entrySet().removeIf(v->now-v.getValue()>9);
            effects.removeIf(e->{
                boolean expired=now-e.born>e.msg.ticks()||e.msg.phase()==1&&e.seen>=0&&now-e.seen>8;
                if(expired)charge.values().removeIf(v->v==e);
                return expired;
            });
            for(Effect e:effects)if(e.msg.phase()==1){
                if(world.getEntity(e.msg.arrow()) instanceof AbstractArrow a&&!a.isRemoved()&&a.getDeltaMovement().lengthSqr()>.06){
                    e.lastDirection=unit(a.getDeltaMovement());e.seen=now;Vec3 p=a.position();
                    if(e.trail.isEmpty()||p.distanceToSqr(e.trail.peekLast())>.02){e.trail.addLast(p);while(e.trail.size()>6)e.trail.removeFirst();}
                }else if(!e.trail.isEmpty())e.trail.removeFirst();
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            if(world==null||world!=Minecraft.getInstance().level||effects.isEmpty())return;
            var state=ctx.levelState().cameraRenderState;Vec3 camera=state.pos;float partial=state.cameraEntityPartialTicks;double now=world.getGameTime()+partial;
            int distance=steps(64,80,96,112);
            var active=effects.stream().filter(e->now-e.born<=e.msg.ticks()&&origin(e,partial).distanceToSqr(camera)<distance*distance).limit(steps(18,26,34,48)).toList();
            if(active.isEmpty())return;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(MATERIAL),
                (pose,v)->{for(Effect e:active)draw(pose,v,e,camera,now,partial);});
        });
    }
    private static Vec3 origin(Effect e,float partial){
        if(e.msg.phase()==1&&world.getEntity(e.msg.arrow()) instanceof AbstractArrow a)return a.getPosition(partial);
        if(e.msg.phase()==0&&world.getEntity(e.msg.caster()) instanceof LivingEntity a)return a.getEyePosition(partial);
        if(!e.trail.isEmpty())return e.trail.peekLast();
        return e.msg.center();
    }
    private static void draw(PoseStack.Pose pose,VertexConsumer v,Effect e,Vec3 camera,double now,float partial){
        double age=Math.max(0,now-e.born);drawPhase(pose,v,e,camera,age,partial);
    }
    // Render each visual phase with distinct forms; no flat sprites or generic circular seals.
    private static void drawPhase(PoseStack.Pose pose,VertexConsumer v,Effect e,Vec3 cam,double age,float partial){
        final var m=e.msg;Mesh g=new Mesh(pose,v,1);Vec3 d=unit(m.direction());
        double f=sat(age/m.ticks());float alpha=(float)(1-ease((f-.72)/.28));
        if(m.phase()==0){
            if(!(world.getEntity(m.caster()) instanceof LivingEntity player))return;
            double q=ease(age/9.0);if(q<=.01)return;var mc=Minecraft.getInstance();boolean local=mc.player!=null&&mc.player.getId()==m.caster()&&mc.options.getCameraType().isFirstPerson();if(local)return;FRAMES[0]++;
            d=unit(player.getLookAngle());Plane b=basis(d);
            Vec3 c=player.getEyePosition(partial).subtract(cam).add(d.scale(.95)).add(b.u().scale(.25));
            // Two separate lunar blades unfurl toward the point while a shaft forms between.
            for(int sign:new int[]{-1,1}){
                Vec3[] path=new Vec3[steps(11,17,23,29)];double[] w=new double[path.length];
                for(int i=0;i<path.length;i++){
                    double t=i/(double)(path.length-1),a=.2+t*1.45*q;
                    path[i]=c.add(b.v().scale(sign*(.14+.68*Math.sin(a)))).add(b.u().scale(.14*Math.cos(a))).add(d.scale(.33*t*q));
                    w[i]=.012+.065*q*envelope(t);
                }
                g.sweep(path,b,w,VIOLET,(float)(q*.85));for(int j=1;j<path.length;j++)g.beam(path[j-1],path[j],.012,MOON,(float)q,4);
            }
            arrow(g,c.add(d.scale(.31)),d,.26+.58*q,m.full(),0,(float)q,age);
            return;
        }
        if(m.phase()==1){
            // Actual arrow exists or the already observed trail is decaying. Never animate a fictitious trajectory.
            var entity=world.getEntity(m.arrow());Vec3 head;
            if(entity instanceof AbstractArrow a&&!a.isRemoved()&&a.getDeltaMovement().lengthSqr()>.06){head=a.getPosition(partial).subtract(cam);d=unit(a.getDeltaMovement());}
            else if(!e.trail.isEmpty()){head=e.trail.peekLast().subtract(cam);d=e.lastDirection;}
            else return;
            FRAMES[1]++;
            Plane b=basis(d);double scale=m.variant()==0?1.12:.79;scale*=m.full()?1.20:1;
            List<Vec3> observed=new ArrayList<>(e.trail);if(entity instanceof AbstractArrow a&&!a.isRemoved()&&a.getDeltaMovement().lengthSqr()>.06)observed.add(a.getPosition(partial));
            double fade=e.seen<0?1:1-ease((world.getGameTime()-e.seen)/8.);
            for(int i=1;i<observed.size();i++){
                double t=i/(double)observed.size();Vec3 a=observed.get(i-1).subtract(cam),z=observed.get(i).subtract(cam);
                if(a.distanceToSqr(z)>36||a.lengthSqr()<9||z.lengthSqr()<9)continue;
                // Narrow continuous white-blue shaft plus gently sweeping companion strand.
                float a0=(float)(t*fade*.82);g.beam(a,z,.008+.046*t,MOON,a0,5);
                if(quality()>0)for(int sign:new int[]{-1,1}){
                    Vec3 shift=b.u().scale(sign*(.045+.11*(1-t))).add(b.v().scale(Math.sin(i*.75+age*.25)*.045));
                    g.beam(a.add(shift),z.add(shift.scale(.55)),.008+.021*t,m.full()?VIOLET:BLADE,a0*.72f,4);
                }
            }
            if(entity instanceof AbstractArrow a&&!a.isRemoved()&&a.getDeltaMovement().lengthSqr()>.06&&head.lengthSqr()>=9)arrow(g,head,d,scale,m.full(),m.variant(),(float)fade,age);
            return;
        }
        Vec3 c=m.center().subtract(cam);Plane b=basis(d);
        if(m.phase()==2){
            FRAMES[2]++;double q=ease(age/7),open=.12+1.16*q;
            for(int i=m.full()?-2:-1;i<=(m.full()?2:1);i++){
                if(i==0)continue;double angle=i*.41;
                Vec3 axis=d.scale(Math.cos(angle)).add(b.u().scale(Math.sin(angle))).normalize();
                Vec3 tip=c.add(axis.scale(.25+q*.85));
                Vec3[] path=new Vec3[steps(9,13,19,25)];double[] w=new double[path.length];
                for(int k=0;k<path.length;k++){double t=k/(double)(path.length-1);path[k]=c.add(axis.scale(.15+open*t)).add(b.v().scale(.28*envelope(t))).add(b.u().scale(i*.12*envelope(t)));w[k]=.016+.06*envelope(t);}
                g.sweep(path,b,w,i%2==0?VIOLET:BLADE,alpha);
                for(int k=1;k<path.length;k++)g.beam(path[k-1],path[k],.011,MOON,alpha,4);
                g.crystal(tip,axis,.043,.19,age*.22,i,NAVY,MOON,alpha);
            }
            return;
        }
        if(m.phase()==3){
            FRAMES[3]++;double q=ease(age/7),rad=(.26+1.03*q)*(m.full()?1.3:1);
            // A directional scything crescent cuts across the exact native hit point.
            for(int layer=0;layer<steps(1,2,2,3);layer++){
                Vec3[] path=new Vec3[steps(13,19,29,35)];double[] widths=new double[path.length];
                double r=rad*(1-layer*.17);
                for(int k=0;k<path.length;k++){double t=k/(double)(path.length-1),angle=-1.38+2.76*t;
                    path[k]=c.add(b.u().scale(r*Math.sin(angle))).add(b.v().scale(r*(Math.cos(angle)-.47))).add(d.scale(.25*q+layer*.13));
                    widths[k]=.012+(.08+q*.08)*envelope(t);}
                g.sweep(path,b,widths,layer==0?BLADE:VIOLET,alpha);
                for(int k=1;k<path.length;k++)g.beam(path[k-1],path[k],.013,MOON,alpha,4);
            }
            int count=steps(3,4,6,9);for(int i=0;i<count;i++){double a=i*TAU/count+age*.069;Vec3 v0=b.point(a,rad*.72,0);Vec3 at=c.add(v0).add(d.scale(.32*q));g.crystal(at,unit(v0.add(d.scale(.3))),.035,.19,age*.17,i,NAVY,MOON,alpha);}
        }
    }
    /** Genuine custom 3D crescent arrowhead, tapered solid shaft and 3 spectral feather fins. */
    private static void arrow(Mesh g,Vec3 tip,Vec3 d,double scale,boolean full,int variant,float alpha,double age){
        Plane b=basis(d);
        Vec3 tail=tip.subtract(d.scale(1.24*scale));
        g.beam(tail,tip.subtract(d.scale(.15*scale)),.043*scale,NAVY,alpha,6);
        g.beam(tail.add(d.scale(.03*scale)),tip,.019*scale,MOON,alpha,6);
        g.crystal(tip,d,.105*scale,.36*scale,0,3,NAVY,MOON,alpha);
        for(int s:new int[]{-1,1}){
            Vec3[] path=new Vec3[steps(10,15,21,27)];double[] widths=new double[path.length];
            for(int i=0;i<path.length;i++){double t=i/(double)(path.length-1);path[i]=tip.subtract(d.scale(scale*(.10+.30*t))).add(b.u().scale(s*scale*.28*Math.sin(Math.PI*t*.77)));widths[i]=scale*(.008+.055*envelope(t));}
            g.sweep(path,b,widths,full?VIOLET:BLADE,alpha);for(int i=1;i<path.length;i++)g.beam(path[i-1],path[i],.009*scale,MOON,alpha,4);
        }
        for(int n=0;n<3;n++){
            double angle=n*TAU/3+age*.025;Vec3 radial=b.point(angle,1,0);
            Vec3[] path=new Vec3[steps(4,7,10,12)];double[] widths=new double[path.length];
            for(int j=0;j<path.length;j++){double t=j/(double)(path.length-1);path[j]=tail.add(d.scale(scale*(.32-.30*t))).add(radial.scale(scale*(.04+.21*t)));widths[j]=scale*(.01+.065*envelope(t));}
            g.sweep(path,b,widths,IVORY,alpha*.85f);
        }
    }
}