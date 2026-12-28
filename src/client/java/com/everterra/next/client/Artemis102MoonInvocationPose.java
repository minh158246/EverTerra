package com.everterra.next.client;

import com.everterra.next.mining.Moonhunter96;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * R-only Moonfall invocation. The server timeline owns release at tick 24.
 * A rising grip, deliberate draw/hold, snap and gentle return keep this move
 * distinct from the quick sweeping Z and rhythmic forward X. No player
 * camera, use-item state, projectile, or damage is changed by this class.
 */
public final class Artemis102MoonInvocationPose {
    public static final float RELEASE=24f, END=34f;
    public record Frame(float lift,float draw,float recoil,float recover,float elevationDegrees,
                        float yawDegrees,boolean right,boolean full,float follow) {
        public Frame(float lift,float draw,float recoil,float recover,float elevationDegrees,float yawDegrees,boolean right,boolean full){
            this(lift,draw,recoil,recover,elevationDegrees,yawDegrees,right,full,recoil);
        }
    }
    private static long firstPersonFrames,thirdPersonFrames;
    public static void noteFirstPerson(){firstPersonFrames++;}
    public static long firstPersonFrames(){return firstPersonFrames;}
    public static long thirdPersonFrames(){return thirdPersonFrames;}
    private Artemis102MoonInvocationPose(){}
    private static float smooth(double q){q=Math.clamp(q,0,1);return (float)(q*q*(3-2*q));}

    /** Deterministic channels for both native first-person item model and third-person arms. */
    public static Frame sample(float t,float elevation,float yaw,boolean right,boolean full){
        if(!Float.isFinite(t)||!Float.isFinite(elevation)||!Float.isFinite(yaw)||t<0||t>=END)return null;
        float recover=smooth((t-26.8)/7.2);
        // The bow rises first; the deliberate pull starts only after
        // that motion is established, then holds full tension to tick 24.
        float lift=smooth(t/8.0)*(1-recover);
        float draw=t<RELEASE?smooth((t-5.5)/12.5):1-smooth((t-RELEASE)/1.6);
        // One genuine release at tick 24. Follow-through peaks slightly
        // later, independently from recoil, before the bow lowers.
        float recoil=t<RELEASE?0:(.73f+.27f*smooth((t-RELEASE)/.8))*(1-smooth((t-RELEASE)/5.3));
        float follow=t<RELEASE?0:smooth((t-RELEASE)/1.7)*(1-smooth((t-27)/6.0));
        return new Frame(lift,draw,recoil,recover,Math.clamp(elevation,-8,42),Math.clamp(yaw,-18,18),right,full,follow);
    }
    /** Direction of the actual summoned moon, relative to caster's look. */
    public static Frame pose(int id,float partial){
        var context=Artemis98MoonfallVisual.invocationContext(id,partial);
        var client=Minecraft.getInstance();
        if(context==null||client.level==null||!(client.level.getEntity(id) instanceof LivingEntity e))return null;
        Vec3 target=context.moon().subtract(e.getEyePosition(partial));
        if(target.lengthSqr()<.0001)return null;
        Vec3 direction=target.normalize(),forward=e.getLookAngle().normalize();
        Vec3 right=forward.cross(new Vec3(0,1,0));
        if(right.lengthSqr()<.0001)right=new Vec3(1,0,0);else right=right.normalize();
        Vec3 up=right.cross(forward).normalize();
        float elevation=(float)Math.toDegrees(Math.atan2(direction.dot(up),direction.dot(forward)));
        float yaw=(float)Math.toDegrees(Math.atan2(direction.dot(right),direction.dot(forward)));
        return sample(context.age(),elevation,yaw,e.getMainArm()==HumanoidArm.RIGHT,context.full());
    }
    public static float drawProgress(int id,float partial){
        var context=Artemis98MoonfallVisual.invocationContext(id,partial);
        // The actual lunar arrow is released at tick 24. The model must
        // not keep a second nocked arrow while the real projectile rises.
        if(context==null||context.age()>=RELEASE)return 0;
        var f=pose(id,partial);return f==null?0:f.draw;
    }
    /** Native player bones only; the ordinary renderer supplies skin/sleeves. */
    public static boolean thirdPerson(HumanoidModel<?> model,HumanoidRenderState state,int id){
        Frame f=pose(id,state.ageInTicks-(float)Math.floor(state.ageInTicks));
        if(f==null||f.lift<.015f||state.isUsingItem||state.isFallFlying||state.isVisuallySwimming)return false;
        HumanoidArm a=f.right?HumanoidArm.RIGHT:HumanoidArm.LEFT;
        ItemStack bow=a==HumanoidArm.RIGHT?state.rightHandItemStack:state.leftHandItemStack;
        if(!bow.is(Moonhunter96.BOW))return false;
        ItemStack off=a==HumanoidArm.RIGHT?state.leftHandItemStack:state.rightHandItemStack;
        float sign=f.right?1:-1,w=f.lift,draw=f.draw,kick=f.recoil,follow=f.follow,headPitch=model.head.xRot,headYaw=model.head.yRot;
        float up=(float)Math.toRadians(f.elevationDegrees),side=(float)Math.toRadians(f.yawDegrees);
        // Elevation and torso lift are the distinguishing silhouette, not
        // another copy of the horizontal volley pose.
        float gripPitch=(float)(-Math.PI/2+headPitch-up-.055*draw+.085*kick);
        float gripYaw=headYaw+side-sign*.13f;
        var grip=model.getArm(a);var support=model.getArm(a.getOpposite());
        grip.xRot+=(gripPitch-grip.xRot)*w;
        grip.yRot+=(gripYaw-grip.yRot)*w;
        grip.zRot+=(sign*(.08f+.05f*kick)-grip.zRot)*w;
        // A genuine string hand reaches the nock, anchors alongside the cheek,
        // then withdraws just after release; an occupied unrelated offhand is
        // not forcibly animated through the held item.
        if(off.isEmpty()||off.is(ItemTags.ARROWS)){
            float supportPitch=(float)(-Math.PI/2+headPitch-up*.77+.11*(1-draw)-.12*kick+.11*follow);
            float supportYaw=headYaw+side+sign*(.35f+.63f*draw+.35f*kick+.23f*follow);
            support.xRot+=(supportPitch-support.xRot)*w;
            support.yRot+=(supportYaw-support.yRot)*w;
            support.zRot+=(-sign*(.06f+.16f*draw+.10f*kick+.12f*follow)-support.zRot)*w;
        }
        float twist=sign*(.07f+.13f*draw)*w;
        model.body.yRot+=twist;
        model.body.xRot-=(.075f+.028f*draw-.025f*follow)*w;
        // Remote avatar visibly looks toward its summoned moon: not a camera edit.
        model.head.xRot-=up*.33f*w;
        model.head.yRot+=side*.26f*w;
        grip.yRot-=twist*.45f;
        if(off.isEmpty()||off.is(ItemTags.ARROWS))support.yRot-=twist*.45f;
        Artemis107BodyPose.apply(model,state,a,Artemis106FirstPersonPose.R,w,draw,kick,follow,off.isEmpty()||off.is(ItemTags.ARROWS));
        thirdPersonFrames++;return true;
    }
}

