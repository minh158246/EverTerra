package com.everterra.next.client;

import com.everterra.next.mining.Artemis98MoonfallPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import java.lang.reflect.*;

/** Headless geometry audit compiled/run against actual Minecraft 26.3 classes. */
public final class MoonfallMeshAudit {
    private static final int[] count={0};
    private static double nearest=Double.POSITIVE_INFINITY,minimumAimOffset=Double.POSITIVE_INFINITY;
    private static VertexConsumer sink(){return (VertexConsumer)Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),new Class[]{VertexConsumer.class},(self,m,args)->{
        if(args!=null)for(Object a:args){if(a instanceof Float f&&!Float.isFinite(f)||a instanceof Double d&&!Double.isFinite(d))throw new AssertionError("Nonfinite geometry "+m.getName());}
        if(m.getName().equals("addVertex")){
            count[0]++;
            if(args!=null&&args.length>=3&&args[args.length-3] instanceof Float x&&args[args.length-2] instanceof Float y&&args[args.length-1] instanceof Float z){
                nearest=Math.min(nearest,Math.sqrt(x*x+y*y+z*z));minimumAimOffset=Math.min(minimumAimOffset,Math.abs(x)/Math.max(.01,Math.abs(z)));
            }
        }
        return m.getReturnType()==VertexConsumer.class?self:null;
    });}
    private static Method method(String n,Class<?>...args)throws Exception{var m=Artemis98MoonfallVisual.class.getDeclaredMethod(n,args);m.setAccessible(true);return m;}
    private static void report(String name,long max){if(count[0]<=0||count[0]>max)throw new AssertionError(name+" invalid vertex count "+count[0]);System.out.println(name+" vertices="+count[0]);count[0]=0;}
    public static void main(String[] args)throws Exception{
        var pose=new PoseStack().last();var v=sink();var g=new ApeironGeometry.Mesh(pose,v,1);var centre=new Vec3(0,64,0);var moon=centre.add(0,26,0);var eye=centre.add(0,1.6,-24);var cam=centre.add(0,10,-32);
        var payload=new Artemis98MoonfallPayload("minecraft:overworld",0,1,1,0,true,false,centre,moon,eye,0,160);
        Artemis98MoonfallVisual.bindQuality(()->3);
        var timeline=method("timeline",ApeironGeometry.Mesh.class,Artemis98MoonfallPayload.class,Vec3.class,double.class,float.class);
        long pre=Artemis98MoonfallVisual.invocationFlightFrames();
        timeline.invoke(null,g,payload,eye,16.0,0f);report("Pre-release lunar corona only",85000);
        if(Artemis98MoonfallVisual.invocationFlightFrames()!=pre)throw new AssertionError("Detached pre-release invocation arrow");
        var plan=method("planFlight",Vec3.class,Vec3.class,double.class,Vec3.class,double.class);
        Vec3 tip=eye.add(.38,-.14,1.15),dir=moon.subtract(tip).normalize();
        // Slightly angled initial model shaft, to verify the curved transition
        // preserves its real initial tangent, not an arbitrary distant origin.
        dir=dir.add(.10,.03,0).normalize();
        Object invocation=plan.invoke(null,tip,dir,.47,moon,7.5);
        var path=method("path",invocation.getClass(),double.class);
        Vec3 p0=(Vec3)path.invoke(null,invocation,0.),p1=(Vec3)path.invoke(null,invocation,.00001),pEnd=(Vec3)path.invoke(null,invocation,1.);
        if(p0.distanceToSqr(tip)>1e-14||p1.subtract(p0).normalize().dot(dir)<.999||Math.abs(pEnd.distanceTo(moon)-7.5*.995)>1e-8)
            throw new AssertionError("Bow tip/initial tangent/lunar surface alignment");
        double lastDist=p0.distanceTo(pEnd);
        for(int k=1;k<=100;k++){
            Vec3 now=(Vec3)path.invoke(null,invocation,k/100.0);
            double remaining=now.distanceTo(pEnd);if(remaining>lastDist+1e-7)throw new AssertionError("Backwards invocation trajectory");lastDist=remaining;
        }
        var ascending=method("ascendingInvocation",ApeironGeometry.Mesh.class,invocation.getClass(),Vec3.class,double.class,boolean.class);
        nearest=Double.POSITIVE_INFINITY;minimumAimOffset=Double.POSITIVE_INFINITY;
        ascending.invoke(null,g,invocation,eye,24.0,true);report("Invocation arrow actual release tip",15000);
        if(nearest<.34)throw new AssertionError("Near plane during release: "+nearest);
        ascending.invoke(null,g,invocation,eye,31.0,true);report("Invocation comet ribbon",35000);
        var arrival=method("lunarArrival",ApeironGeometry.Mesh.class,Artemis98MoonfallPayload.class,invocation.getClass(),Vec3.class,double.class);
        arrival.invoke(null,g,payload,invocation,cam,45.0);report("Lunar surface curved energy/ejecta",35000);
        System.out.println("Bow invocation start/tangent, 100 path samples and real moon surface PASS");
        var surface=method("moonSurface",PoseStack.Pose.class,VertexConsumer.class,Artemis98MoonfallPayload.class,Vec3.class,double.class);
        surface.invoke(null,pose,v,payload,cam,16.0);report("Invocation lunar albedo before release",20000);
        surface.invoke(null,pose,v,payload,cam,80.0);report("ULTRA spherical lunar albedo",20000);
        // The recognizable near-side is anchored to the caster in world space,
        // regardless of cast heading or spectators' cameras.
        var frameMethod=method("lunarFrame",Artemis98MoonfallPayload.class);
        for(var off:new Vec3[]{new Vec3(0,-20,-30),new Vec3(28,-11,12),new Vec3(-24,-30,0),new Vec3(0,-30,0)}){
            var testPayload=new Artemis98MoonfallPayload("minecraft:overworld",0,1,1,0,true,false,centre,moon,moon.add(off),0,160);
            Object frame=frameMethod.invoke(null,testPayload);
            var point=frame.getClass().getDeclaredMethod("point",Vec3.class,double.class,double.class,double.class);point.setAccessible(true);
            Vec3 nearSide=(Vec3)point.invoke(frame,moon,7.5,Math.PI,0.0);
            double alignment=nearSide.subtract(moon).normalize().dot(off.normalize());
            if(alignment<.999)throw new AssertionError("Near-side orientation "+alignment);
            Vec3 seam0=(Vec3)point.invoke(frame,moon,7.5,0.0,.4),seam1=(Vec3)point.invoke(frame,moon,7.5,2*Math.PI,.4);
            if(seam0.distanceToSqr(seam1)>1e-12)throw new AssertionError("Lunar UV seam");
        }
        Artemis98MoonfallVisual.bindQuality(()->0);
        surface.invoke(null,pose,v,payload,cam,80.0);report("LOW lunar geometry",1500);
        Artemis98MoonfallVisual.bindQuality(()->1);
        surface.invoke(null,pose,v,payload,cam,80.0);report("MID lunar geometry",3500);
        Artemis98MoonfallVisual.bindQuality(()->3);

        timeline.invoke(null,g,payload,cam,120.0,0f);report("ULTRA full lunar corona and constellation",85000);
        timeline.invoke(null,g,payload,cam,54.0,0f);report("ULTRA eclipse crescent and volley launch",85000);
        var projectile=new Artemis98MoonfallPayload("minecraft:overworld",6,1,1,1,true,false,moon,moon.add(1,-9,5),centre,2,19);
        var flight=method("flight",ApeironGeometry.Mesh.class,Artemis98MoonfallPayload.class,Vec3.class,double.class);
        flight.invoke(null,g,projectile,cam,18.0);report("ULTRA arcing final arrow",15000);
        var normal=new Artemis98MoonfallPayload("minecraft:overworld",1,1,1,1,false,false,moon,moon.add(1,-9,5),centre,2,14);
        flight.invoke(null,g,normal,cam,12.0);report("ULTRA ordinary luminous curved arrow",10000);
        var impact=new Artemis98MoonfallPayload("minecraft:overworld",5,1,1,1,true,false,centre,moon,eye,0,20);
        method("impact",ApeironGeometry.Mesh.class,Artemis98MoonfallPayload.class,Vec3.class,double.class).invoke(null,g,impact,cam,4.0);report("ULTRA individual arrow splash",15000);
        var hit=new Artemis98MoonfallPayload("minecraft:overworld",2,1,1,1,true,false,centre,moon,eye,0,25);
        method("judgment",ApeironGeometry.Mesh.class,Artemis98MoonfallPayload.class,Vec3.class,double.class).invoke(null,g,hit,cam,8.0);report("ULTRA radial impact",65000);
        System.out.println("Moonfall mesh finite PASS");
    }
}
