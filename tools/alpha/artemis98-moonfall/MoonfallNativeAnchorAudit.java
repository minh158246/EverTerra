package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.lang.reflect.*;

/** Simulates actual 26.3 inverse-view seeded native hands across all camera
 * headings and handedness, so positive world-Z is never a rejected HUD point. */
public final class MoonfallNativeAnchorAudit {
    private static Method method(String name,Class<?>...types)throws Exception{
        Method m=Artemis98MoonfallVisual.class.getDeclaredMethod(name,types);m.setAccessible(true);return m;
    }
    private static void close(Vec3 a,Vec3 b,String name){
        if(a.distanceTo(b)>5e-6)throw new AssertionError(name+" got "+a+" expected "+b);
    }
    private static Vec3 transform(Matrix4f m,Vec3 p){
        Vector3f q=m.transformPosition(new Vector3f((float)p.x,(float)p.y,(float)p.z));
        return new Vec3(q.x,q.y,q.z);
    }
    public static void main(String[] args)throws Exception{
        Class<?> viewClass=Class.forName("com.everterra.next.client.Artemis98MoonfallVisual$HandView");
        var ctor=viewClass.getDeclaredConstructor(Vec3.class,Matrix4f.class,Matrix4f.class,double.class,long.class);ctor.setAccessible(true);
        Method bakedPoint=method("bakedPoint",Artemis106FirstPersonPose.Frame.class,double.class);
        Method toHud=method("toHudSpace",viewClass,Vec3.class),toWorld=method("hudToWorld",viewClass,Vec3.class);
        Vec3 camera=new Vec3(23,100,-12);int count=0,positiveWorldZ=0;
        for(boolean right:new boolean[]{true,false})for(int stage:new int[]{10,15,20})
            for(double yaw:new double[]{0,90,180,270})for(double pitch:new double[]{-40,0,37})
                for(double fovRatio:new double[]{.75,1,1.25}){
                    Matrix4f view=new Matrix4f().rotationY((float)Math.toRadians(yaw)).rotateX((float)Math.toRadians(pitch)).rotateZ(.017f);
                    Matrix4f inv=new Matrix4f(view).invert();
                    var cam=ctor.newInstance(camera,view,inv,fovRatio,0L);
                    var frame=Artemis106FirstPersonPose.sample(Artemis106FirstPersonPose.R,right,stage,1,0,1,0,true,26,3,0);
                    var bakedGrip=Artemis105AimPose.bakedGrip(stage,right);
                    // The exact post-correction outer pose, with inverse view
                    // initially applied by GameRenderer.renderItemInHand.
                    Matrix4f outer=new Matrix4f(inv).translate((float)frame.grip().x,(float)frame.grip().y,(float)frame.grip().z)
                        .rotate(frame.rotation()).scale(frame.scale()/Artemis105AimPose.SCALE)
                        .rotate(Artemis105AimPose.bakedRotation(stage,right).invert())
                        .translate((float)-bakedGrip.x,(float)-bakedGrip.y,(float)-bakedGrip.z);
                    double t=stage/20.0,charge=t*t*(3-2*t);
                    for(double shaft:new double[]{3.72+.94*charge,-.41-5.7*charge}){
                        Vec3 part=(Vec3)bakedPoint.invoke(null,frame,shaft),worldRelative=transform(outer,part);
                        if(worldRelative.z>0)positiveWorldZ++;
                        Vec3 hud=(Vec3)toHud.invoke(null,cam,worldRelative);
                        Vec3 expected=frame.grip().add(frame.arrow().scale(shaft*frame.scale()/16));
                        close(hud,expected,"Native corrected item point");
                        if(hud.z>=-.24)throw new AssertionError("Valid native arrow rejected by HUD depth");
                        Vec3 actual=(Vec3)toWorld.invoke(null,cam,hud);
                        close(actual,camera.add(transform(inv,new Vec3(expected.x*fovRatio,expected.y*fovRatio,expected.z))),
                            "Corrected HUD/world position");
                        count++;
                    }
                }
        if(positiveWorldZ==0)throw new AssertionError("No coverage of positive world Z regression");
        System.out.println("Moonfall native SUBMIT inverse-view/FOV anchor PASS points="+count+", positive world Z="+positiveWorldZ);
    }
}

