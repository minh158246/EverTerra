package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;

/** Five original visual-only attack motions. Normalized to the vanilla swing progress;
 * does not alter hitboxes, damage, attack timing, special skills or networking. */
public final class OlympianCombatMotion {
    private OlympianCombatMotion(){}
    // Local first-person offsets/rotations (degrees), avatar body/arm offsets (radians).
    public record Frame(float x,float y,float z,float pitch,float yaw,float roll,
                        float bodyYaw,float armPitch,float armYaw,float armRoll,float bracePitch){}
    private static final Frame REST=new Frame(0,0,0,0,0,0,0,0,0,0,0);
    private static final float[] TIMES={0,.23f,.55f,.76f,1};
    private static Frame f(float x,float y,float z,float pitch,float yaw,float roll,
                           float body,float ax,float ay,float az,float brace){
        return new Frame(x,y,z,pitch,yaw,roll,body,ax,ay,az,brace);
    }
    private static final Frame[][] TRACKS={
        {REST, f(.13f,.12f,.11f,-22,30,19,.30f,-.65f,.42f,.20f,-.18f),
        f(-.33f,-.12f,-.22f,12,-47,-31,-.58f,-1.04f,-.65f,-.13f,-.42f),
        f(-.22f,-.10f,-.06f,18,-26,-21,-.34f,-.78f,-.38f,-.04f,-.20f),REST}, // Cronus lateral crescent reap
        {REST, f(.07f,.015f,.15f,-10,24,8,.08f,-.40f,.18f,.05f,0),
        f(-.07f,.035f,-.38f,7,-28,-6,-.13f,-1.34f,-.17f,-.04f,0),
        f(-.03f,.018f,-.21f,-3,-9,4,-.08f,-.65f,-.10f,0,0),REST}, // Chaos palm thrust
        {REST, f(.10f,.22f,.10f,-41,15,7,.14f,-1.48f,.20f,.11f,-.18f),
        f(-.14f,-.17f,-.19f,49,-16,-24,-.20f,-.70f,-.23f,-.06f,-.30f),
        f(-.07f,-.11f,-.09f,27,-16,-9,-.15f,-.35f,-.17f,-.04f,-.13f),REST}, // Zeus overhead lightning snap
        {REST, f(.04f,.015f,.20f,-6,7,2,.21f,-.34f,.10f,.04f,-.36f),
        f(-.07f,-.02f,-.44f,2,-7,-2,-.16f,-1.40f,-.10f,-.04f,-.85f),
        f(-.04f,0,-.20f,4,-4,0,-.10f,-.75f,-.05f,0,-.41f),REST}, // Poseidon direct thrust and bracing arm
        {REST, f(.13f,.15f,.14f,-34,25,29,.28f,-1.10f,.33f,.20f,-.30f),
        f(-.22f,-.20f,-.30f,38,-29,-23,-.40f,-1.12f,-.38f,-.15f,-.65f),
        f(-.10f,-.10f,-.09f,14,-17,-13,-.22f,-.64f,-.26f,-.06f,-.32f),REST} // Hades diagonal cleave
    };
    private static float blend(float a,float b,float t){return a+(b-a)*t;}
    public static Frame sample(int kind,float progress){
        if(kind<0||kind>=TRACKS.length||!Float.isFinite(progress)||progress<=0||progress>=1)return REST;
        int i=0;while(i<TIMES.length-2&&progress>TIMES[i+1])i++;
        float t=(progress-TIMES[i])/(TIMES[i+1]-TIMES[i]);t=t*t*(3-2*t);Frame a=TRACKS[kind][i],b=TRACKS[kind][i+1];
        return f(blend(a.x,b.x,t),blend(a.y,b.y,t),blend(a.z,b.z,t),blend(a.pitch,b.pitch,t),blend(a.yaw,b.yaw,t),blend(a.roll,b.roll,t),
          blend(a.bodyYaw,b.bodyYaw,t),blend(a.armPitch,b.armPitch,t),blend(a.armYaw,b.armYaw,t),blend(a.armRoll,b.armRoll,t),blend(a.bracePitch,b.bracePitch,t));
    }
    public static void firstPerson(PoseStack pose,int kind,HumanoidArm arm,float progress){
        Frame k=sample(kind,progress);float side=arm==HumanoidArm.RIGHT?1:-1;
        pose.translate(k.x*side,k.y,k.z);
        pose.rotateDegrees(Axis.YP,k.yaw*side);
        pose.rotateDegrees(Axis.XP,k.pitch);
        pose.rotateDegrees(Axis.ZP,k.roll*side);
    }
    public static void thirdPerson(HumanoidModel<?> model,HumanoidRenderState state,int kind,HumanoidArm arm){
        Frame k=sample(kind,state.swingAnimation);float side=arm==HumanoidArm.RIGHT?1:-1;
        var main=model.getArm(arm);var brace=model.getArm(arm==HumanoidArm.RIGHT?HumanoidArm.LEFT:HumanoidArm.RIGHT);
        model.body.yRot=k.bodyYaw*side;
        main.xRot+=k.armPitch;main.yRot+=k.armYaw*side;main.zRot+=k.armRoll*side;
        // Don't hijack the other hand if an object is equipped in it.
        var off=arm==HumanoidArm.RIGHT?state.leftHandItemStack:state.rightHandItemStack;
        if(off==null||off.isEmpty())brace.xRot+=k.bracePitch;
    }
}