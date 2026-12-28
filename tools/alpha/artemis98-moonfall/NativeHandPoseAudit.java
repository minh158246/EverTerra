package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;

/** Verifies native palm alignment and near-camera bounds across skin types,
 * handedness and all skill pose modes. Does not replace actual game filming. */
public final class NativeHandPoseAudit {
    private static double worstError,minDepth=Double.POSITIVE_INFINITY,minAim=Double.POSITIVE_INFINITY;
    private static double maxPrimaryWidth,maxSupportWidth;
    private static int n;
    private static Vec3 map(PoseStack stack,Vec3 p){
        var out=stack.last().pose().transform(new Vector4f((float)p.x,(float)p.y,(float)p.z,1));
        return new Vec3(out.x,out.y,out.z);
    }
    private static void test(Vec3 anchor,HumanoidArm arm,boolean slim,boolean support){
        var f=Artemis106NativeHands.sample(anchor,arm,slim,support);if(f==null)throw new AssertionError("Rejected valid hand anchor");
        if(f.lengthScale()/f.widthScale()>1.301)throw new AssertionError("Native limb stretched");
        var pose=new PoseStack();
        if(!Artemis106NativeHands.apply(pose,anchor,arm,slim,support))throw new AssertionError("Hand apply rejected");
        worstError=Math.max(worstError,map(pose,f.nativePalm()).distanceTo(anchor));
        if(worstError>1e-5)throw new AssertionError("Palm anchor error "+worstError);
        double sign=arm==HumanoidArm.RIGHT?1:-1,roll=sign*.1,cs=Math.cos(roll),sn=Math.sin(roll);
        double xmin=arm==HumanoidArm.RIGHT?(slim?-2:-3):-1,xmax=arm==HumanoidArm.RIGHT?1:(slim?2:3);
        // Native skin cuboid + sleeve margin (actual model uses 0.25 px).
        for(double x:new double[]{xmin-.25,xmax+.25})for(double y:new double[]{-2.25,10.25})for(double z:new double[]{-2.25,2.25}){
            Vec3 p=new Vec3((-sign*5+x*cs-y*sn)/16,(2+x*sn+y*cs)/16,z/16),q=map(pose,p);
            if(!Double.isFinite(q.x)||!Double.isFinite(q.y)||!Double.isFinite(q.z))throw new AssertionError("Invalid geometry");
            minDepth=Math.min(minDepth,-q.z);
            if(-q.z<.16)throw new AssertionError("Hand enters near-camera plane "+q);
            minAim=Math.min(minAim,Math.hypot(q.x,q.y)/(-q.z));
        }
        // Screen-space transverse diameter at every arm section, including
        // sleeve inflation. This catches near-lens enlargement even if the
        // centreline itself remains outside the crosshair.
        for(double y:new double[]{-2.25,0,4,8,10.25}){
            Vec3[] corners=new Vec3[4];int at=0;
            for(double x:new double[]{xmin-.25,xmax+.25})for(double z:new double[]{-2.25,2.25}){
                Vec3 q=map(pose,new Vec3((-sign*5+x*cs-y*sn)/16,(2+x*sn+y*cs)/16,z/16));
                corners[at++]=new Vec3(q.x/(-q.z),q.y/(-q.z),0);
            }
            for(var a:corners)for(var b:corners){
                double dia=a.distanceTo(b);
                if(support)maxSupportWidth=Math.max(maxSupportWidth,dia);else maxPrimaryWidth=Math.max(maxPrimaryWidth,dia);
                if(dia>(support?.32:.34))throw new AssertionError("Projected skin diameter excessive "+dia);
            }
        }
        // Test the whole centreline, not only endpoints, against the optical axis.
        for(int k=0;k<=20;k++){
            double y=-2+12.0*k/20,x=-sign*(slim?.5:1);
            Vec3 q=map(pose,new Vec3((-sign*5+x*cs-y*sn)/16,(2+x*sn+y*cs)/16,0));
            // Half native width/depth angular projection conservative.
            double clearance=(Math.hypot(q.x,q.y)-.11*f.widthScale())/(-q.z);
            minAim=Math.min(minAim,clearance);
            if(clearance<.055)throw new AssertionError("Hand centreline masks aiming corridor "+q+" "+clearance);
        }
        n++;
    }
    public static void main(String[]args){
        for(boolean right:new boolean[]{true,false})for(boolean slim:new boolean[]{true,false})for(int mode=0;mode<=5;mode++)
            for(int stage=0;stage<=20;stage++){
                float t=stage/20f,w=mode==0?0:t,draw=mode==2?0:t,kick=mode==2?t:0;
                var frame=Artemis106FirstPersonPose.sample(mode,right,stage,draw,kick,w,kick,true,mode==5?37:0,mode==5?8:0,mode==3?45:0);
                var arm=right?HumanoidArm.RIGHT:HumanoidArm.LEFT;
                test(frame.gripHand(),arm,slim,false);
                if(frame.supportVisible())test(frame.supportHand(),arm.getOpposite(),slim,true);
            }
        System.out.println("Native hand anchor matrix PASS samples="+n+" worstError="+worstError+" minDepth="+minDepth+" minAim="+minAim+" maxPrimaryWidth="+maxPrimaryWidth+" maxSupportWidth="+maxSupportWidth);
    }
}

