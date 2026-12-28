package com.everterra.next.client;

import com.everterra.next.mining.Moonhunter96;
import com.everterra.next.mining.Moonhunter98Payload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** Independent lunar archer visuals. All impacts come from confirmed server events.
 * The actual arrow remains a vanilla projectile and trajectory is sampled from it. */
public final class Moonhunter98Visual {
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/moonhunter98_material.png");
    private static final int MOON=0xe5f5ff,LILAC=0xb48df4,PLUM=0x6946ba,TEAL=0x6fdfdd,PALE=0xd1e6ff;
    private static ClientLevel world;
    private static final ArrayList<Effect> effects=new ArrayList<>();
    private static final Map<Integer,Long> releases=new HashMap<>();
    private static final long[] frames=new long[5];
    private static long zThirdPersonFrames,normalThirdPersonFrames;
    public static long normalThirdPersonFrames(){return normalThirdPersonFrames;}
    public static long zThirdPersonFrames(){return zThirdPersonFrames;}
    private static final class Effect {
        final Moonhunter98Payload p;final long born;final ArrayDeque<Vec3> trail=new ArrayDeque<>();long lastMotion;
        Effect(Moonhunter98Payload p,long born){this.p=p;this.born=born;this.lastMotion=born;}
    }
    private Moonhunter98Visual(){}
    public static long frames(int mode){return frames[Math.clamp(mode,0,4)];}
    private static void touch(ClientLevel l){if(l!=world){world=l;effects.clear();releases.clear();}}
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(Moonhunter98Payload.TYPE,(p,ctx)->{
            ClientLevel l=ctx.client().level;
            if(l==null||!p.valid()||!p.dimension().equals(l.dimension().identifier().toString()))return;
            touch(l);
            if(p.mode()==1){effects.removeIf(e->e.p.mode()==1&&e.p.caster()==p.caster()&&e.p.entity()==p.entity());while(effects.stream().filter(e->e.p.mode()==1&&e.p.caster()==p.caster()).count()>=6){for(int i=0;i<effects.size();i++){Effect e=effects.get(i);if(e.p.mode()==1&&e.p.caster()==p.caster()){effects.remove(i);break;}}}}
            if(p.mode()==0)releases.put(p.caster(),l.getGameTime());
            if(effects.size()>=64)effects.remove(0);
            effects.add(new Effect(p,l.getGameTime()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            touch(mc.level);if(world==null)return;
            long t=world.getGameTime();
            releases.entrySet().removeIf(x->t-x.getValue()>12);
            effects.removeIf(e->t-e.born>e.p.duration()||(e.p.mode()==1&&t-e.born>6&&!(world.getEntity(e.p.entity()) instanceof LivingEntity le&&le.isAlive())));
            for(Effect e:effects)if(e.p.mode()==0){
                if(world.getEntity(e.p.entity()) instanceof AbstractArrow arrow&&arrow.getDeltaMovement().lengthSqr()>.08){
                    e.lastMotion=t;Vec3 pos=arrow.position();if(e.trail.isEmpty()||pos.distanceToSqr(e.trail.peekLast())>.015){e.trail.addLast(pos);while(e.trail.size()>7)e.trail.removeFirst();}
                }else if(!e.trail.isEmpty())e.trail.removeFirst();
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(context->{
            if(world==null||world!=Minecraft.getInstance().level)return;
            var camState=context.levelState().cameraRenderState;Vec3 cam=camState.pos;
            float partial=camState.cameraEntityPartialTicks;double now=world.getGameTime()+partial;
            var active=effects.stream().filter(e->now-e.born<=e.p.duration()&&cam.distanceToSqr(e.p.center())<100*100).limit(Artemis98Quality.get()==0?12:Artemis98Quality.get()==1?18:24).toList();
            // P103: string tension, held arrow and charge halo belong to the
            // selected item model, not a guessed eye-relative world position.
            // Only confirmed projectile and impact effects are world geometry.
            if(active.isEmpty())return;
            if(active.stream().anyMatch(e->e.p.mode()==1))context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(MATERIAL),(pose,v)->{
                for(var e:active)if(e.p.mode()==1)drawEffect(pose,v,e,cam,now,partial);
            });
            if(active.stream().anyMatch(e->e.p.mode()==0||e.p.mode()==2))context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(Artemis107FlightVisual.MATERIAL),(pose,v)->{
                for(var e:active)if(e.p.mode()==0||e.p.mode()==2)drawFlight(pose,v,e,cam,now,partial);
            });
        });
    }
    public static void noteHeldDrawModel(float progress){if(progress>=.05f)frames[3]++;}
    private static void drawFlight(PoseStack.Pose pose,VertexConsumer v,Effect e,Vec3 cam,double now,float partial){
        var p=e.p;double age=Math.max(0,now-e.born);int quality=Artemis98Quality.get();
        if(p.mode()==2){
            frames[2]++;
            Artemis107FlightVisual.burst(pose,v,p.center().subtract(cam),Vec3.ZERO,p.direction(),age,p.duration(),true,quality,false);
            return;
        }
        boolean local=mLocal(p.caster());
        if(age<5&&!local&&Artemis107FlightVisual.release(pose,v,p.center().subtract(cam),Vec3.ZERO,p.direction(),age,p.marks()==3))frames[0]++;
        List<Vec3> points=new ArrayList<>(e.trail);
        Vec3 heading=p.direction();boolean moving=false;
        if(world.getEntity(p.entity()) instanceof AbstractArrow arrow&&arrow.getDeltaMovement().lengthSqr()>.08){
            moving=true;heading=arrow.getDeltaMovement().normalize();
            // Last cached endpoint is this tick's position; replace it with
            // the actually interpolated head instead of drawing a backwards
            // segment from the later position to the current sub-tick.
            if(!points.isEmpty()&&points.getLast().distanceToSqr(arrow.position())<.02)points.removeLast();
            if(points.isEmpty()&&p.center().distanceToSqr(arrow.getPosition(partial))<64)points.add(p.center());
            points.add(arrow.getPosition(partial));
        }
        if(points.isEmpty())return;
        List<Vec3> relative=points.stream().map(x->x.subtract(cam)).toList();
        float fade=moving?1:(float)(1-ease((now-e.lastMotion)/5));
        if(fade>.02f&&Artemis107FlightVisual.flight(pose,v,relative,Vec3.ZERO,heading,age,fade,p.marks()==3,quality,false))frames[4]++;
    }
    private static void drawEffect(PoseStack.Pose pose,VertexConsumer v,Effect e,Vec3 cam,double now,float partial){
        var p=e.p;double age=Math.max(0,now-e.born);Mesh g=new Mesh(pose,v,1);
        Vec3 center=p.center();double width=.70;
        if(world.getEntity(p.entity()) instanceof LivingEntity t&&t.isAlive()){center=t.getPosition(partial).add(0,p.mode()==1?t.getBbHeight()+.26:t.getBbHeight()*.64,0);width=p.mode()==1?.28:Math.clamp(t.getBbWidth()*.72,.42,1.5);}
        Vec3 c=center.subtract(cam);Vec3 forward=unit(p.direction()),side=unit(forward.cross(Y)),up=unit(side.cross(forward));
        if(p.mode()==1){
            frames[1]++;float a=(float)(.78*ease(age/4)*ease((p.duration()-age)/14));double r=width+.17*p.marks();
            // A suspended heraldic crescent around the marked prey, with one jewel per stack.
            crescent(g,c,side,up,forward,r,-1.45,1.45,.075,LILAC,a,age*.06);
            var plane=basis(forward);for(int j=0;j<4;j++)g.orbit(c,plane,r*1.36,.018,age*.035+j*TAU/4,TAU/4*.60,age,0x9ce7ff,a*.75f,10);
            for(int k=0;k<p.marks();k++){
                double x=(k-(p.marks()-1)/2.)*.31;
                Vec3 at=c.add(up.scale(r+.23+.05*Math.sin(age*.24+k))).add(side.scale(x));g.crystal(at,up,.065,.22,age*.04,k,PLUM,MOON,a);
            }
            return;
        }
    }
    private static void crescent(Mesh g,Vec3 c,Vec3 u,Vec3 up,Vec3 normal,double r,double start,double end,double thickness,int color,float alpha,double phase){
        int n=Artemis98Quality.get()>=3?64:Artemis98Quality.get()>=2?44:32;Vec3[] pts=new Vec3[n+1];double[] w=new double[n+1];
        for(int i=0;i<=n;i++){double s=i/(double)n,ang=start+(end-start)*s;pts[i]=c.add(u.scale(r*Math.cos(ang)-r*.36)).add(up.scale(r*Math.sin(ang))).add(normal.scale(.08*r*Math.sin(s*Math.PI+phase)));w[i]=.01+thickness*envelope(s);}
        g.sweep(pts,basis(normal),w,color,alpha);
        for(int i=1;i<=n;i++)g.beam(pts[i-1],pts[i],.012,MOON,alpha,6);
    }
    public static boolean trackedArrow(int id){return effects.stream().anyMatch(e->e.p.mode()==0&&e.p.entity()==id);}
    public static boolean localArrow(int id){var mc=Minecraft.getInstance();return mc.player!=null&&effects.stream().anyMatch(e->e.p.mode()==0&&e.p.entity()==id&&e.p.caster()==mc.player.getId());}
    private static boolean mLocal(int caster){var mc=Minecraft.getInstance();return mc.player!=null&&mc.player.getId()==caster&&mc.options.getCameraType().isFirstPerson();}
    public static boolean transforms(ItemStack stack){return stack!=null&&stack.is(Moonhunter96.BOW);}
    public static float normalReleaseProgress(int id,float partial){return (float)recoil(id,partial);}
    private static double recoil(int id,float partial){Long tick=releases.get(id);return tick==null||world==null?0:1-ease((world.getGameTime()+partial-tick)/7);}
    public static void firstPerson(PoseStack pose,ItemStack stack,InteractionHand hand,float partial){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||mc.getCameraEntity()!=p||!transforms(stack))return;
        // The avatar stays entirely in vanilla's normal hand path. Original
        // draw/hold/release item transforms are authored from the real use or
        // skill state, rather than replacing the player's hands.
        Artemis105AimPose.applyNativeFrame(pose,p,stack,hand,partial);
    }
    public static void thirdPerson(HumanoidModel<?> model,HumanoidRenderState state,int id){
        if(state.isFallFlying||state.isVisuallySwimming)return;
        if(!state.isUsingItem&&Artemis102MoonInvocationPose.thirdPerson(model,state,id))return;
        if(Artemis100PursuitVisual.thirdPerson(model,state,id))return;
        HumanoidArm arm=state.useItemHand==null?state.mainArm:state.useItemHand.asArm(state.mainArm);
        ItemStack stack=arm==HumanoidArm.RIGHT?state.rightHandItemStack:state.leftHandItemStack;
        if(!transforms(stack)){arm=state.mainArm;stack=arm==HumanoidArm.RIGHT?state.rightHandItemStack:state.leftHandItemStack;if(!transforms(stack))return;}
        float sign=arm==HumanoidArm.RIGHT?1:-1;
        var hand=model.getArm(arm);var support=model.getArm(arm.getOpposite());
        if(!state.isUsingItem){
            var ult=Artemis112SyzygyVisual.pose(id,state.ageInTicks-(float)Math.floor(state.ageInTicks));
            if(ult!=null&&ult.stance()>.015f){float w=ult.stance(),q=ult.draw(),kick=ult.recoil(),pitch=model.head.xRot,yaw=model.head.yRot,lift=ult.lift();
                hand.xRot+=((float)(-Math.PI/2+pitch-.53*(1-q)*lift+.33*kick)-hand.xRot)*w;hand.yRot+=(yaw-sign*.13f-hand.yRot)*w;hand.zRot+=(sign*.10f-hand.zRot)*w;
                ItemStack off=arm==HumanoidArm.RIGHT?state.leftHandItemStack:state.rightHandItemStack;boolean free=off.isEmpty()||off.is(net.minecraft.tags.ItemTags.ARROWS);
                if(free){support.xRot+=((float)(-Math.PI/2+pitch+.40*(1-q)-.30*kick)-support.xRot)*w;support.yRot+=(yaw+sign*(.18f+.91f*q)-support.yRot)*w;support.zRot+=(-sign*.18f-support.zRot)*w;}
                model.body.yRot+=sign*.23f*q*w;model.body.xRot-=.10f*lift-.18f*kick;
                if(!state.isPassenger){model.leftLeg.xRot-=.16f*lift;model.rightLeg.xRot+=.11f*lift;model.leftLeg.zRot-=.10f*lift;model.rightLeg.zRot+=.10f*lift;}
                Artemis107BodyPose.apply(model,state,arm,Artemis106FirstPersonPose.ULT,w,q,kick,ult.follow(),free);return;
            }
            var lunar=Artemis110LunarVisual.pose(id,state.ageInTicks-(float)Math.floor(state.ageInTicks));
            if(lunar!=null&&lunar.stance()>.015f){
                float w=lunar.stance(),q=lunar.draw(),kick=lunar.recoil(),pitch=model.head.xRot,yaw=model.head.yRot;
                hand.xRot+=((float)(-Math.PI/2+pitch-.05*q+.23*kick)-hand.xRot)*w;
                hand.yRot+=(yaw-sign*.10f-hand.yRot)*w;hand.zRot+=(sign*.06f-hand.zRot)*w;
                ItemStack off=arm==HumanoidArm.RIGHT?state.leftHandItemStack:state.rightHandItemStack;
                boolean free=off.isEmpty()||off.is(net.minecraft.tags.ItemTags.ARROWS);
                if(free){support.xRot+=((float)(-Math.PI/2+pitch+.22*(1-q)-.12*kick)-support.xRot)*w;
                support.yRot+=(yaw+sign*(.28f+.82f*q+.34f*kick)-support.yRot)*w;support.zRot+=(-sign*.15f-support.zRot)*w;}
                model.body.yRot+=sign*.23f*q*w;model.body.xRot-=.09f*kick;Artemis107BodyPose.apply(model,state,arm,Artemis106FirstPersonPose.V,w,q,kick,lunar.follow(),free);
                return;
            }
            var z=Artemis98CrescentHuntVisual.poseFrame(id,state.ageInTicks-(float)Math.floor(state.ageInTicks));
            if(z!=null&&z.stance()>.015f){
                float w=z.stance(),q=(float)ease(z.draw()),kick=z.release();
                // Vertical full draw: lead shoulder extends, string hand
                // anchors beside cheek, snaps back once at actual launch.
                float pitch=model.head.xRot,yaw=model.head.yRot;
                float leadPitch=(float)(-Math.PI/2+pitch-.08*q+.16*kick);
                float leadYaw=yaw-sign*.11f;
                hand.xRot+=(leadPitch-hand.xRot)*w;
                hand.yRot+=(leadYaw-hand.yRot)*w;
                hand.zRot+=(sign*(.045f+.06f*q)-hand.zRot)*w;
                ItemStack off=arm==HumanoidArm.RIGHT?state.leftHandItemStack:state.rightHandItemStack;
                if(off.isEmpty()||off.is(net.minecraft.tags.ItemTags.ARROWS)){
                    float supportPitch=(float)(-Math.PI/2+pitch+.12*(1-q)-.14*kick);
                    float supportYaw=yaw+sign*(.32f+.71f*q+.36f*kick);
                    support.xRot+=(supportPitch-support.xRot)*w;
                    support.yRot+=(supportYaw-support.yRot)*w;
                    support.zRot+=(-sign*(.09f+.18f*q+.12f*kick)-support.zRot)*w;
                }
                model.body.yRot+=sign*(.12f+.16f*q)*w;
                model.body.xRot+=(.06f*q-.09f*kick)*w;
                Artemis107BodyPose.apply(model,state,arm,Artemis106FirstPersonPose.Z,w,q,kick,z.follow(),off.isEmpty()||off.is(net.minecraft.tags.ItemTags.ARROWS));
                zThirdPersonFrames++;
                return;
            }
        }
        // P105: native avatar draw cycle, inspired by a phased player
        // animation rather than a single frozen bow pose. Use actual use
        // ticks, head look and confirmed release. Never animate an unrelated
        // offhand item through the string hand.
        boolean aiming=state.isUsingItem&&state.useItemHand!=null&&state.useItemHand.asArm(state.mainArm)==arm;
        float partial=state.ageInTicks-(float)Math.floor(state.ageInTicks);
        double raw=aiming?sat(state.ticksUsingItem(arm)*Artemis98Client.drawFactor(id)/20.):0;
        float q=(float)ease(raw),kick=(float)recoil(id,partial);
        if(!aiming&&(state.isUsingItem||kick<=.005f))return;
        ItemStack off=arm==HumanoidArm.RIGHT?state.leftHandItemStack:state.rightHandItemStack;
        boolean free=off.isEmpty()||off.is(net.minecraft.tags.ItemTags.ARROWS);
        float pitch=model.head.xRot,yaw=model.head.yRot;
        if(aiming){
            // Lift first, then draw the string toward the cheek. The lead
            // arm remains coupled to the actual held item; body and support
            // arm gradually settle into tension while the head tracks aim.
            float lift=(float)ease(raw/.22),pull=(float)ease((raw-.13)/.87);
            hand.xRot+=.30f*(1-lift)-.045f*pull;
            hand.yRot+=sign*.13f*(1-lift);
            hand.zRot+=sign*(.025f+.025f*pull);
            if(free){support.xRot+=.40f*(1-lift)+.11f*(1-pull);support.yRot+=sign*(-.32f*(1-pull)+.07f*pull);support.zRot-=sign*.09f*pull;}
            model.body.yRot+=sign*.14f*pull;
            model.body.xRot+=.035f*pull;
            Artemis107BodyPose.apply(model,state,arm,Artemis106FirstPersonPose.NORMAL,lift,pull,0,0,free);
        }else if(!state.isUsingItem){
            // One natural recovery driven by server-confirmed release, then
            // return smoothly to the vanilla idle/walking pose. No camera
            // transform or gameplay delay is introduced.
            float weight=kick*.86f;
            float lead=(float)(-Math.PI/2+pitch+.12f*kick);
            hand.xRot+=(lead-hand.xRot)*weight;
            hand.yRot+=(yaw-sign*.10f-hand.yRot)*weight;
            hand.zRot+=(sign*.04f-hand.zRot)*weight;
            if(free){float back=(float)(-Math.PI/2+pitch-.16f*kick);support.xRot+=(back-support.xRot)*weight;support.yRot+=(yaw+sign*(.55f+.35f*kick)-support.yRot)*weight;support.zRot+=(-sign*.13f-support.zRot)*weight;}
            model.body.yRot+=sign*.12f*weight;
            model.body.xRot-=.05f*weight;
            Artemis107BodyPose.apply(model,state,arm,Artemis106FirstPersonPose.NORMAL_RELEASE,weight,0,kick,kick,free);
        }
        normalThirdPersonFrames++;
    }
}
