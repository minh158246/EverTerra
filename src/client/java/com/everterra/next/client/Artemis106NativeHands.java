package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Camera-local anchor for the genuine native PlayerModel arm+sleeve.
 * AvatarRenderer resets its arm to its normal model-part pivot and +/-0.1
 * Z tilt. Invert that exact native palm position, then direct the forearm
 * toward the nock from below the screen, rather than rendering detached
 * synthetic meshes or a gigantic arm against the camera.
 */
public final class Artemis106NativeHands {
    private static final double PIXELS=16.0, PALM_Y=8.1, PINCH_Y=8.9;
    private static final long[] primary=new long[8],support=new long[8];
    private Artemis106NativeHands(){}
    public static long primaryFrames(){long n=0;for(long x:primary)n+=x;return n;}
    public static long supportFrames(){long n=0;for(long x:support)n+=x;return n;}
    public static long primaryFrames(int mode){return mode>=0&&mode<primary.length?primary[mode]:0;}
    public static long supportFrames(int mode){return mode>=0&&mode<support.length?support[mode]:0;}
    public static void notePrimary(int mode){if(mode>=0&&mode<primary.length)primary[mode]++;}
    public static void noteSupport(int mode){if(mode>=0&&mode<support.length)support[mode]++;}
    public record HandPose(Vec3 palm, Vec3 direction, Quaternionf orientation, Vec3 nativePalm,
                           float nativeRoll,float widthScale,float lengthScale){}
    /** Exact palm centre in native ModelPart coordinates after the renderer's fixed roll. */
    public static Vec3 nativePalm(HumanoidArm arm,boolean slim){
        return nativePalm(arm,slim,false);
    }
    private static Vec3 nativePalm(HumanoidArm arm,boolean slim,boolean pulling){
        double sign=arm==HumanoidArm.RIGHT?1:-1,cx=-sign*(slim?.5:1.0),roll=sign*.1,cs=Math.cos(roll),sn=Math.sin(roll);
        double y=pulling?PINCH_Y:PALM_Y;
        return new Vec3((-sign*5+cx*cs-y*sn)/PIXELS,(2+cx*sn+y*cs)/PIXELS,0);
    }
    public static HandPose sample(Vec3 anchor,HumanoidArm arm,boolean slim,boolean pulling){
        if(anchor==null||!Double.isFinite(anchor.x)||!Double.isFinite(anchor.y)||!Double.isFinite(anchor.z)||anchor.z>=-.24)
            return null;
        double sign=arm==HumanoidArm.RIGHT?1:-1,depth=-anchor.z;
        // Native nock projects farther out than the grip: route the two
        // forearms from separate points along the same lower screen side.
        // The grip arm comes from the centre-side edge of its own fist,
        // the string hand from the outer edge of its nock. They do not cross.
        double visualSide=Math.abs(anchor.x)>.03?Math.signum(anchor.x):sign;
        double shoulderX=anchor.x+visualSide*(pulling?.45:-.48);
        double shoulderY=-.98;
        // The previous -0.19 shoulder guide produced excessive perspective
        // enlargement. Keep the native sleeves comfortably away from lens.
        Vec3 shoulder=new Vec3(shoulderX,shoulderY,pulling?-.33:-.29);
        Vec3 direction=anchor.subtract(shoulder);
        if(direction.lengthSqr()<.0001)direction=new Vec3(-visualSide*.2,.8,-.3);
        direction=direction.normalize();
        // Genuine avatar proportions: one uniform scale for all axes.
        // The arm comes from below the frame, not a detached shortened sleeve.
        float width=.51f;
        float length=width;
        Quaternionf orientation=new Quaternionf().rotationTo(0f,1f,0f,(float)direction.x,(float)direction.y,(float)direction.z);
        return new HandPose(anchor,direction,orientation,nativePalm(arm,slim,pulling),(float)(sign*.1),width,length);
    }
    /** Post-condition: native palm centre maps exactly to requested grip/nock. */
    public static boolean apply(PoseStack pose,Vec3 anchor,HumanoidArm arm,boolean slim,boolean pulling){
        HandPose f=sample(anchor,arm,slim,pulling);if(f==null)return false;
        pose.translate(f.palm.x,f.palm.y,f.palm.z);
        pose.rotate(f.orientation);
        pose.scale(f.widthScale,f.lengthScale,f.widthScale);
        pose.rotateDegrees(Axis.ZP,(float)Math.toDegrees(-f.nativeRoll));
        pose.translate(-f.nativePalm.x,-f.nativePalm.y,-f.nativePalm.z);
        return true;
    }
}

