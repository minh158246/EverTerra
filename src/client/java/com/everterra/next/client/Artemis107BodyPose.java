package com.everterra.next.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;

/** Small whole-avatar archer stance layered over the genuine native arm
 * orientation. Item direction remains locked to the corrected arm +Y:
 * this only shifts shoulder pivots, torso and stationary feet. */
public final class Artemis107BodyPose {
    private Artemis107BodyPose(){}
    public static void apply(HumanoidModel<?> model,HumanoidRenderState s,HumanoidArm leadArm,
            int mode,float stance,float pull,float recoil,float follow,boolean supportFree){
        if(s.isFallFlying||s.isVisuallySwimming||s.isPassenger)return;
        float w=Math.clamp(stance,0,1),q=Math.clamp(pull,0,1),k=Math.clamp(recoil,0,1),f=Math.clamp(follow,0,1);
        if(w<.01f&&k<.01f)return;
        float sign=leadArm==HumanoidArm.RIGHT?1:-1;
        var lead=model.getArm(leadArm);var support=model.getArm(leadArm.getOpposite());
        // Pivot offsets (native model pixels) follow the raised shoulder
        // and drawing-side scapula. No wrist/arm rotation is overwritten.
        lead.y-=(mode==Artemis106FirstPersonPose.R?.48f:.30f)*w;
        lead.z-=.62f*q*w-.28f*k;
        lead.x-=sign*.12f*w;
        if(supportFree){
            support.y-=.18f*w;
            support.z+=.54f*q*w+.34f*f;
            support.x+=sign*.10f*w;
        }
        // Subtle bracing and weight transfer, not a mannequin frozen at
        // head height. Preserve the original aimed head and arm rotations.
        model.body.yRot+=sign*(.085f*q*w-.055f*k+.037f*f);
        model.body.xRot+=(mode==Artemis106FirstPersonPose.R?-.032f:.028f)*w+.048f*q*w-.075f*k;
        // Walking, sprinting, crouching and riding remain completely native.
        if(!s.isCrouching&&s.walkAnimationSpeed<.055f){
            var front=leadArm==HumanoidArm.RIGHT?model.rightLeg:model.leftLeg;
            var rear=leadArm==HumanoidArm.RIGHT?model.leftLeg:model.rightLeg;
            front.xRot-=.12f*w+.065f*q*w;
            rear.xRot+=.105f*w-.04f*k;
            model.rightLeg.zRot+=.032f*w;
            model.leftLeg.zRot-=.032f*w;
        }
    }
}
