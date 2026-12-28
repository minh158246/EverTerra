package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Camera-relative, native-item-only archer pose. The real BowItem owns use,
 * charge, ammo, release and camera bob; we compensate only the vanilla local
 * bow matrix and the matching baked display transform. No synthetic hands.
 */
public final class Artemis105AimPose {
    public static final float DEG=(float)(Math.PI/180), SCALE=.58f;
    private static final double H=Math.sqrt(.5);
    private Artemis105AimPose(){}
    public record Aim(Vec3 grip,Vec3 arrow,Vec3 limb,Quaternionf rotation){}
    private static float smooth(float t){t=Math.clamp(t,0f,1f);return t*t*(3-2*t);}
    private static float lerp(float a,float b,float t){return a+(b-a)*t;}
    public static int drawStage(float value){return Artemis100PursuitVisual.drawStage(value);}
    public static int modelStage(LivingEntity p,ItemStack stack){
        float t=Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        return drawStage((float)Artemis98Client.progress(p,stack,t));
    }
    private static float bakedMix(int stage){return smooth(stage/5f);}
    /** Exact generated P105 display pose. Left engine flips Y/Z and X translation. */
    public static Vec3 bakedGrip(int stage,boolean right){
        float t=bakedMix(stage),sign=right?1:-1;
        return new Vec3(sign*lerp(-1.92f,.4183f,t)/16,lerp(7.76f,5.9306f,t)/16,lerp(-1.92f,-1.297f,t)/16);
    }
    public static Quaternionf bakedRotation(int stage,boolean right){
        float t=bakedMix(stage);
        float x=right?lerp(153.8207f,191.5165f,t):lerp(-26.1793f,11.5165f,t);
        float y=lerp(15.7859f,3.6385f,t);
        float z=right?lerp(-122.6453f,-134.6838f,t):lerp(57.3547f,45.3162f,t);
        return new Quaternionf().rotationXYZ(x*DEG,y*DEG,z*DEG);
    }
    /** True nock/arrow unit axis and upright limb axis in view coordinates.
     * x/y projection of the shaft passes the optical center at every depth.
     * The two bent primary tips share one projected screen X exactly.
     */
    public static Aim aimed(Vec3 grip,boolean right,int stage){
        double sign=right?1:-1,dx=-sign*.94,dy=dx*grip.y/grip.x;
        dy=Math.clamp(dy,-.26,.26);
        Vec3 d=new Vec3(dx,dy,-Math.sqrt(Math.max(.001,1-dx*dx-dy*dy))).normalize();
        double pull=5.7*smooth(stage/20f);
        Vec3 l=grip.add(d.scale((-.41-pull*.28)*SCALE/16));
        Vec3 u=d.cross(new Vec3(l.z,0,-l.x)).normalize();
        if(u.y<0)u=u.scale(-1);
        if(u.lengthSqr()<.01)u=new Vec3(0,1,0);
        Vec3 xx=d.add(u).scale(H),yy=u.subtract(d).scale(H),zz=d.cross(u);
        Matrix3f m=new Matrix3f().setColumn(0,v(xx)).setColumn(1,v(yy)).setColumn(2,v(zz));
        return new Aim(grip,d,u,new Quaternionf().setFromNormalized(m));
    }
    private static Vector3f v(Vec3 p){return new Vector3f((float)p.x,(float)p.y,(float)p.z);}
    public static Vec3 idleGrip(boolean right){return new Vec3((right?1:-1)*.44,-.035,-.84);}
    public static Vec3 fullGrip(boolean right){return new Vec3((right?1:-1)*.39,-.015,-.73);}
    private static Vec3 base(boolean right){return new Vec3((right?1:-1)*.56,-.52,-.72);}
    private static void submitCorrection(PoseStack pose,Aim aim,Quaternionf orientation,int stage,boolean right){
        Vec3 target=aim.grip().subtract(base(right)),baked=bakedGrip(stage,right);
        Quaternionf correction=new Quaternionf(orientation).mul(bakedRotation(stage,right).invert());
        pose.translate(target.x,target.y,target.z);
        pose.rotate(correction);
        pose.translate(-baked.x,-baked.y,-baked.z);
    }
    private static boolean actualUse(LivingEntity p,ItemStack stack,InteractionHand hand){
        return p.isUsingItem()&&p.getUsedItemHand()==hand&&p.getUseItem().is(com.everterra.next.mining.Moonhunter96.BOW);
    }
    /** Exact local transform constants from Minecraft 26.3 BowItem branch.
     * The initial native arm transform/camera sway remains in place.
     */
    private static Matrix4f nativeBow(float age,boolean right){
        float sign=right?1:-1,raw=age/20f,charge=Math.min(1f,(raw*raw+2*raw)/3f);
        float tremor=charge>.1f?(float)Math.sin((age-.1f)*1.3f)*(charge-.1f)*.004f:0;
        return new Matrix4f().translation(-sign*.2785682f,.18344387f,.15731531f)
            .rotateX(-13.935f*DEG).rotateY(sign*35.3f*DEG).rotateZ(-sign*9.785f*DEG)
            .translate(0,tremor,.04f*charge).scale(1,1,1+.2f*charge)
            .rotateY(-sign*45*DEG);
    }
    /** Called only at real ordinary bow use, after original native BOW pose. */
    public static boolean applyOrdinary(PoseStack pose,LivingEntity p,ItemStack stack,InteractionHand hand,float partial){
        if(!actualUse(p,stack,hand))return false;
        boolean right=hand.asArm(p.getMainArm())==HumanoidArm.RIGHT;
        float age=stack.getUseDuration(p)-(p.getUseItemRemainingTicks()-partial+1f);
        int stage=modelStage(p,stack);
        float lift=smooth(Math.max(0,age)/5f),pull=smooth(stage/20f);
        Vec3 grip=idleGrip(right).lerp(fullGrip(right),lift).add(0,0,-.025f*(1-pull)*lift);
        Aim aim=aimed(grip,right,stage);
        pose.mulPose(nativeBow(age,right).invert());
        submitCorrection(pose,aim,aim.rotation(),stage,right);
        return true;
    }
    /** Actual normal release cue; no use-item state synthesized and no fake hand. */
    public static boolean applyRelease(PoseStack pose,LivingEntity p,ItemStack stack,InteractionHand hand,float kick){
        if(p.isUsingItem()||kick<=.015f)return false;
        boolean right=hand.asArm(p.getMainArm())==HumanoidArm.RIGHT;
        int stage=modelStage(p,stack);
        Vec3 grip=idleGrip(right).lerp(fullGrip(right),kick).add(0,.012*kick,.03*kick);
        Aim aim=aimed(grip,right,stage);
        submitCorrection(pose,aim,aim.rotation(),stage,right);
        return true;
    }
    /**
     * Z/R use the same calibrated item geometry but different authored
     * timing, elevation and draw. No vanilla BOW matrix exists for skills,
     * because packets never pretend that the player is using the item.
     */
    public static void applySkillAim(PoseStack pose,LivingEntity p,ItemStack stack,InteractionHand hand,
            float weight,float draw,float recoil,float elevation,float yaw,float roll,boolean raised){
        boolean right=hand.asArm(p.getMainArm())==HumanoidArm.RIGHT;float sign=right?1:-1;
        int stage=modelStage(p,stack);
        Vec3 grip=idleGrip(right).lerp(fullGrip(right),weight)
            .add(raised?-sign*.055*weight:0,raised?.055*weight:-.015*draw,raised?-.115*weight+.028*recoil:.035*draw+.028*recoil);
        Aim aim=aimed(grip,right,stage);
        Quaternionf desired=new Quaternionf().rotationXYZ((elevation+4*recoil)*DEG,-yaw*DEG,roll*DEG).mul(aim.rotation());
        submitCorrection(pose,aim,desired,stage,right);
    }
    // P107: original Minecraft first-person renderer owns arms, items,
    // equip, camera bob and offhand selection. Only the item pose changes.
    private static final long[] NATIVE_FRAMES=new long[8];
    public static long nativeFrames(int mode){return mode>=0&&mode<NATIVE_FRAMES.length?NATIVE_FRAMES[mode]:0;}
    public static void noteNativeFrame(Artemis106FirstPersonPose.Frame f){
        if(f==null)return;int mode=f.mode();if(mode>=0&&mode<NATIVE_FRAMES.length)NATIVE_FRAMES[mode]++;
        if(mode==Artemis106FirstPersonPose.X||mode==Artemis106FirstPersonPose.Z)Artemis100PursuitVisual.noteFirstPerson();
        else if(mode==Artemis106FirstPersonPose.R&&(f.stance()>.015f||f.recoil()>.015f))Artemis102MoonInvocationPose.noteFirstPerson();
    }
    /** Keyframed camera-relative bow item, applied after vanilla's own
     * arm/item placement but before item model submit. No skin/arm geometry is
     * redrawn, scaled, hidden or synthesized by this path. */
    public static boolean applyNativeFrame(PoseStack pose,LivingEntity p,ItemStack stack,InteractionHand hand,float partial){
        var f=Artemis106FirstPersonPose.frame(p,stack,hand,partial);if(f==null)return false;
        boolean right=f.right();
        if(f.mode()==Artemis106FirstPersonPose.NORMAL&&actualUse(p,stack,hand)){
            float age=stack.getUseDuration(p)-(p.getUseItemRemainingTicks()-partial+1f);
            pose.mulPose(nativeBow(age,right).invert());
        }
        Vec3 target=f.grip().subtract(base(right)),baked=bakedGrip(f.stage(),right);
        pose.translate(target.x,target.y,target.z);pose.rotate(f.rotation());
        float ratio=f.scale()/SCALE;pose.scale(ratio,ratio,ratio);
        pose.rotate(bakedRotation(f.stage(),right).invert());pose.translate(-baked.x,-baked.y,-baked.z);
        return true;
    }

}
