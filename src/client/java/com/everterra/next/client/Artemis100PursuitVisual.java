package com.everterra.next.client;

import com.everterra.next.mining.Artemis98PhantomHunt;
import com.everterra.next.mining.Artemis100PursuitPayload;
import com.everterra.next.mining.Moonhunter96;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** Local and remote synthetic X draw, based exclusively on actual server volley events.
 * No normal use-item/arrow synthesis or client authority; real item model bends through
 * its 20 existing draw states, while a dedicated grip/release animation drives both arms. */
public final class Artemis100PursuitVisual{
    private static final Identifier M=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/artemis_lunar_material.png");
    private static final int MOON=0xeafaff,ICEBLUE=0x85d7ff,LAVENDER=0xbdb1fc;
    private static final Map<Integer,Entry> states=new HashMap<>();
    private static ClientLevel world;
    private static long drawFrames,releaseFrames,firstPersonFrames,thirdPersonFrames;
    private record Entry(Artemis100PursuitPayload event,long birth){}
    /** Model tension, recoil, whole-arm stance, draw-hand travel and follow-through
     * are separate channels so the next shot can begin from a stable ready pose. */
    public record Frame(float draw,float release,boolean right,boolean full,float stance,float pull,float follow){
        public Frame(float draw,float release,boolean right,boolean full){
            this(draw,release,right,full,(float)Math.max(ease(draw),release),draw,release);
        }
        public float weight(){return stance;}
    }
    private static float smooth(double t){return (float)ease(sat(t));}
    /** Pure timing curve, also used by the lightweight animation audit. */
    public static Frame sample(int phase,int shot,int ticks,boolean right,boolean full,float t){
        if(!Float.isFinite(t)||ticks<1||t<0||phase<0||phase>1)return null;
        int total=full?7:5,interval=full?20:26;
        if(phase==0){
            if(t>ticks+1)return null;
            float raise=smooth(t/2.7),stance=shot==0?raise:.64f+.36f*raise;
            float draw=smooth((t-1.15)/(ticks-1.55));
            return new Frame(draw,0,right,full,stance,draw,0);
        }
        boolean last=shot>=total-1;
        float hold=last?11:interval-Artemis98PhantomHunt.WINDUP+1;
        if(t>hold)return null;
        float tension=1-smooth(t/1.25);
        float recoil=(.75f+.25f*smooth(t/.55))*(1-smooth(t/4.0));
        float follow=smooth(t/1.15)*(1-smooth((t-1.15)/5.2));
        float stance=last?1-smooth((t-3)/7.8):1-.36f*smooth((t-3)/4.0);
        return new Frame(tension,recoil,right,full,stance,tension,follow);
    }
    /**
     * P103 alternate low cross-bow flourish. Additive camera/item channels
     * only, computed from the same draw/launch packets as the native model.
     * A slight alternating roll is present at full tension but the next shot
     * always starts from the identical, stable ready angle.
     */
    public record Gesture(float roll,float pitch,float yaw,float lateral,float lift,float depth){}
    public static Gesture gesture(int phase,int shot,int ticks,boolean right,boolean full,float t){
        Frame f=sample(phase,shot,ticks,right,full,t);
        if(f==null)return null;
        float sign=right?1:-1,w=f.stance(),q=f.draw(),kick=f.release(),follow=f.follow();
        float alternation=(shot%2==0?1:-1);
        // The bow stays in a low angled ready stance between arrows;
        // a small deliberate nock roll replaces the former large wrist twitch.
        float angle=60*smooth(w/.64f)+(17+2*alternation)*q+1.5f*kick-2*follow;
        // Upper limb travels outward; the inner tip stays below the aim line.
        return new Gesture(-sign*angle,-3*w-2.5f*q+5*kick,
            sign*(4*w+3*alternation*q),
            -sign*(.155f*w+.025f*q),-.060f*w-.015f*q+.012f*kick,
            -.23f*w+.035f*q+.025f*kick);
    }
    public static Gesture xGesture(int id,float partial){
        Entry e=states.get(id);if(e==null||world==null)return null;
        var p=e.event;
        return gesture(p.phase(),p.shot(),p.ticks(),p.right(),p.full(),world.getGameTime()+partial-e.birth);
    }
    private static final float ROOT_HALF=.7071067812f;
    private static final float DEG=(float)(Math.PI/180.0);
    /** Matches the native range_select thresholds in moonhunter.json. */
    public static int drawStage(float draw){
        if(draw<.001f)return 0;
        int stage=1;for(int n=2;n<=20;n++)if(draw>=n/20f)stage=n;return stage;
    }
    private static Quaternionf bakedRotation(int stage,boolean right){return Artemis105AimPose.bakedRotation(stage,right);}
    private static Vec3 bakedGrip(int stage,boolean right){return Artemis105AimPose.bakedGrip(stage,right);}
    /** Item-only, native first-person rendering; no hand renderer cancellation. */
    public static boolean applyFirstPerson(PoseStack pose,int id,float partial){
        Frame f=xFrame(id,partial);Gesture g=xGesture(id,partial);
        var local=Minecraft.getInstance().player;
        if(f==null||g==null||local==null||local.getId()!=id||f.stance()<.02f)return false;
        float modelPartial=Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        int stage=drawStage((float)Artemis98Client.progress(local,local.getMainHandItem(),modelPartial));
        float w=f.stance();
        Vec3 baked=bakedGrip(stage,f.right());
        float sign=f.right()?1:-1;
        Vec3 priorIdle=new Vec3(-sign*1.4/16,5.4/16,-.30/16),priorAim=new Vec3(sign*.03/16,4.89/16,-.27/16);
        // Preserve the previously tested low-horizontal X anchor rather than
        // accidentally lifting it with the independently recalibrated upright bow.
        Vec3 target=Artemis105AimPose.bakedGrip(0,f.right()).lerp(priorIdle.lerp(priorAim,w),w).add(g.lateral(),g.lift(),g.depth());
        // The bow's actual model-axis is (sqrt(.5),-sqrt(.5),0).
        // Rolling around that axis preserves arrow aim while the real limbs
        // rotate into a low horizontal pose. Compensate the baked idle/
        // draw-stage camera transforms exactly to avoid stage-switch jumps.
        Quaternionf aimed=new Quaternionf().rotationXYZ((g.pitch()+5)*DEG,
            ((f.right()?110:70)+g.yaw())*DEG,45*DEG)
            .rotateAxis(-g.roll()*DEG,ROOT_HALF,-ROOT_HALF,0);
        Quaternionf desired=bakedRotation(0,f.right()).slerp(aimed,w);
        Quaternionf correction=desired.mul(bakedRotation(stage,f.right()).invert());
        pose.translate(target.x,target.y,target.z);
        pose.rotate(correction);
        pose.translate(-baked.x,-baked.y,-baked.z);
        // Actual native held draw model is selected and submitted on this path.
        if(stage>0&&f.draw()>.03f)drawFrames++;
        noteFirstPerson();return true;
    }
    private static float shortest(float from,float to,float weight){
        float delta=(float)Math.atan2(Math.sin(to-from),Math.cos(to-from));
        return from+delta*weight;
    }
    private static int lifetime(Artemis100PursuitPayload p){
        if(p.phase()!=1)return p.ticks()+1;
        return p.shot()>=(p.full()?6:4)?11:(p.full()?20:26)-Artemis98PhantomHunt.WINDUP+1;
    }
    private Artemis100PursuitVisual(){}
    private static void touch(ClientLevel l){if(l!=world){world=l;states.clear();}}
    public static long frames(int mode){return switch(mode){case 0->drawFrames;case 1->releaseFrames;case 2->firstPersonFrames;default->thirdPersonFrames;};}
    public static void noteFirstPerson(){firstPersonFrames++;}
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(Artemis100PursuitPayload.TYPE,(m,ctx)->{
            ClientLevel l=ctx.client().level;
            if(l==null||!m.valid()||!m.dimension().equals(l.dimension().identifier().toString()))return;touch(l);
            if(m.phase()==2){states.remove(m.caster());return;}
            if(states.size()>96&&!states.containsKey(m.caster()))states.entrySet().stream().min(Comparator.comparingLong(e->e.getValue().birth)).ifPresent(e->states.remove(e.getKey()));
            states.put(m.caster(),new Entry(m,l.getGameTime()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{touch(mc.level);if(world!=null)states.entrySet().removeIf(e->world.getGameTime()-e.getValue().birth>lifetime(e.getValue().event));});
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            if(world==null||world!=Minecraft.getInstance().level)return;
            Vec3 cam=ctx.levelState().cameraRenderState.pos;float partial=ctx.levelState().cameraRenderState.cameraEntityPartialTicks;
            var entries=states.values().stream().filter(e->e.event.muzzle().distanceToSqr(cam)<56*56).limit(12).toList();
            if(entries.isEmpty())return;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(M),(pose,v)->{
                for(var entry:entries)draw(pose,v,entry,cam,partial);
            });
        });
    }
    private static Frame pursuitFrame(int id,float partial){
        Entry e=states.get(id);if(world==null||e==null)return null;
        var p=e.event;float t=world.getGameTime()+partial-e.birth;
        return sample(p.phase(),p.shot(),p.ticks(),p.right(),p.full(),t);
    }
    public static Frame xFrame(int id,float partial){return pursuitFrame(id,partial);}
    public static Frame frame(int id,float partial){
        Frame f=pursuitFrame(id,partial);
        return f!=null?f:Artemis98CrescentHuntVisual.poseFrame(id,partial);
    }
    public static float chargeProgress(int id,float partial){
        Entry e=states.get(id);
        // Every confirmed volley launch sends the actual projectile. The
        // held stage returns at that instant; the separate draw/recoil
        // channels keep the hand's release motion natural.
        if(e!=null&&e.event.phase()==1)return 0;
        var f=frame(id,partial);return f==null?0:f.draw;
    }
    public static float releaseProgress(int id,float partial){var f=frame(id,partial);return f==null?0:f.release;}
    public static Frame firstPersonFrame(ItemStack main,ItemStack off,float partial){
        var p=Minecraft.getInstance().player;
        return p==null||Minecraft.getInstance().getCameraEntity()!=p||p.isUsingItem()||!main.is(Moonhunter96.BOW)||!off.isEmpty()?null:frame(p.getId(),partial);
    }
    public static boolean thirdPerson(HumanoidModel<?> model,HumanoidRenderState s,int id){
        float partial=s.ageInTicks-(float)Math.floor(s.ageInTicks);
        Frame f=pursuitFrame(id,partial);
        if(f==null||f.stance<.02f||s.isUsingItem||s.isVisuallySwimming||s.isFallFlying)return false;
        HumanoidArm a=f.right?HumanoidArm.RIGHT:HumanoidArm.LEFT;
        ItemStack bow=a==HumanoidArm.RIGHT?s.rightHandItemStack:s.leftHandItemStack;
        ItemStack off=a==HumanoidArm.RIGHT?s.leftHandItemStack:s.rightHandItemStack;
        if(!bow.is(Moonhunter96.BOW)||(!off.isEmpty()&&!off.is(ItemTags.ARROWS)))return false;
        double q=f.pull,kick=f.release,follow=f.follow;float weight=f.stance;
        var h=model.getArm(a);var support=model.getArm(a.getOpposite());float sign=f.right?1:-1;
        float hx=model.head.xRot,hy=model.head.yRot;
        // Real native humanoid bow pose: the gripping arm extends while the
        // opposite arm pulls across the chest, then snaps back on actual shot.
        // Low braced forearm; twist the actual native main arm
        // around its long axis to roll its attached bow without
        // wrenching the shoulder or detaching the hand/item.
        Gesture gesture=xGesture(id,partial);
        float gx=(float)(-Math.PI*.455+hx-.06*q+.18*kick),gy=hy-sign*.11f;
        float sx=(float)(-Math.PI*.44+hx+.08*q-.14*follow);
        float sy=(float)(hy+sign*(.34+.76*q+.75*follow));
        float gz=(float)(sign*(.045+.045*kick));
        float sz=(float)(-sign*(.08+.16*q+.14*follow));
        if(gesture!=null){
            float roll=(float)Math.toRadians(gesture.roll());
            var gripEuler=new Quaternionf().rotationZYX(gz,gy,gx).rotateY(-roll).getEulerAnglesZYX(new Vector3f());
            gx=gripEuler.x;gy=gripEuler.y;gz=gripEuler.z;
            // Draw hand follows the nock with a smaller axial turn.
            var nockEuler=new Quaternionf().rotationZYX(sz,sy,sx).rotateY(-roll*.36f).getEulerAnglesZYX(new Vector3f());
            sx=nockEuler.x;sy=nockEuler.y;sz=nockEuler.z;
        }
        h.xRot=shortest(h.xRot,gx,weight);h.yRot=shortest(h.yRot,gy,weight);h.zRot=shortest(h.zRot,gz,weight);
        support.xRot=shortest(support.xRot,sx,weight);support.yRot=shortest(support.yRot,sy,weight);
        support.zRot=shortest(support.zRot,sz,weight);
        float twist=(float)(sign*(.12+.16*q+.13*follow)*weight);
        model.body.xRot+=(float)(.035*(q+.30)*weight);
        model.body.yRot+=twist;
        // Shoulder girdle turns with the draw; legs/locomotion and aim stay native.
        h.yRot-=twist*.45f;support.yRot-=twist*.45f;
        Artemis107BodyPose.apply(model,s,a,Artemis106FirstPersonPose.X,weight,(float)q,(float)kick,(float)follow,true);
        thirdPersonFrames++;return true;
    }
    private static void draw(PoseStack.Pose pose,VertexConsumer v,Entry e,Vec3 cam,float partial){
        var msg=e.event;Frame frame=pursuitFrame(msg.caster(),partial);if(frame==null||(msg.phase()==0?frame.draw<.03f:frame.release<.03f))return;
        double q=frame.draw,kick=frame.release;
        var entity=world.getEntity(msg.caster());
        if(!(entity instanceof LivingEntity p)||!p.isAlive()||!p.getMainHandItem().is(Moonhunter96.BOW))return;
        Vec3 forward=unit(msg.phase()==0?p.getLookAngle():msg.direction());
        Vec3 side=unit(forward.cross(Y)),up=unit(side.cross(forward));
        Vec3 center=(msg.phase()==0?Artemis98PhantomHunt.muzzle(p,partial):msg.muzzle()).subtract(cam);
        float near=(float)(.22+.78*ease((center.length()-.55)/2.1));
        Mesh g=new Mesh(pose,v,near);
        if(msg.phase()==0){
            if(q<.03)return;
            boolean local=p==Minecraft.getInstance().player&&Minecraft.getInstance().options.getCameraType().isFirstPerson();
            // The native first-person draw-stage model owns its real
            // energy arrow and moving string. Do not overlay a second world
            // shaft at a different screen position; keep remote geometry.
            if(local)return;
            drawFrames++;
            Vec3 nock=center.subtract(forward.scale(.32+.28*q)),tip=center.add(forward.scale(.20));
            float op=(float)(.65+.35*q);
            g.beam(nock,tip,.009+.008*q,MOON,op,8);
            g.crystal(tip,forward,.018+.013*q,.085+.06*q,q*3,0,ICEBLUE,MOON,.94f);
            for(int k=0;k<3;k++){
                double a=k*TAU/3;Vec3 feather=up.scale(Math.cos(a)).add(side.scale(Math.sin(a)));
                Vec3 base=nock.add(forward.scale(.06)),end=base.add(forward.scale(.115)).add(feather.scale(.055));
                g.beam(base,end,.009,ICEBLUE,op,5);
            }
            if(!local&&q>.60){
                int n=Artemis98Quality.get()>=2?12:8;
                for(int k=0;k<2;k++){Vec3 last=nock;for(int j=1;j<=n;j++){
                    double u=j/(double)n,a=u*TAU+k*Math.PI+q*3;
                    Vec3 next=nock.lerp(tip,u).add(up.scale(Math.sin(a)*.035)).add(side.scale(Math.cos(a)*.035));
                    g.beam(last,next,.004,MOON,(float)(.62*q),4);last=next;
                }}
            }
        }else{
            if(kick<.03)return;
            releaseFrames++;
            double f=1-kick;float alpha=(float)(kick*.90);
            // Small muzzle corona stays at the real launch location. Forward
            // release streak points into the live comet and quickly decays.
            Vec3 tip=center.add(forward.scale(.45+f*.84));
            g.beam(center,tip,.027*kick+.008,MOON,alpha,8);
            for(int sign:new int[]{-1,1}){
                Vec3 start=center.add(up.scale(sign*.08)),end=center.add(up.scale(sign*(.08+.16*f))).add(forward.scale(.18+.40*f));
                g.beam(start,end,.024*kick+.006,sign>0?ICEBLUE:LAVENDER,alpha,7);
            }
        }
    }
}

