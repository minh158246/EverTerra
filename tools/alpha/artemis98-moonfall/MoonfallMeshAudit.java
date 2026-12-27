package com.everterra.next.client;

import com.everterra.next.mining.Artemis98MoonfallPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import java.lang.reflect.*;

/** Headless geometry audit compiled/run against actual Minecraft 26.3 classes. */
public final class MoonfallMeshAudit {
    private static final int[] count={0};
    private static VertexConsumer sink(){return (VertexConsumer)Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),new Class[]{VertexConsumer.class},(self,m,args)->{
        if(args!=null)for(Object a:args){if(a instanceof Float f&&!Float.isFinite(f)||a instanceof Double d&&!Double.isFinite(d))throw new AssertionError("Nonfinite geometry "+m.getName());}
        if(m.getName().equals("addVertex"))count[0]++;
        return m.getReturnType()==VertexConsumer.class?self:null;
    });}
    private static Method method(String n,Class<?>...args)throws Exception{var m=Artemis98MoonfallVisual.class.getDeclaredMethod(n,args);m.setAccessible(true);return m;}
    private static void report(String name,long max){if(count[0]<=0||count[0]>max)throw new AssertionError(name+" invalid vertex count "+count[0]);System.out.println(name+" vertices="+count[0]);count[0]=0;}
    public static void main(String[] args)throws Exception{
        var pose=new PoseStack().last();var v=sink();var g=new ApeironGeometry.Mesh(pose,v,1);var centre=new Vec3(0,64,0);var moon=centre.add(0,26,0);var eye=centre.add(0,1.6,-24);var cam=centre.add(0,10,-32);
        var payload=new Artemis98MoonfallPayload("minecraft:overworld",0,1,1,0,true,false,centre,moon,eye,0,160);
        Artemis98MoonfallVisual.bindQuality(()->3);
        var surface=method("moonSurface",PoseStack.Pose.class,VertexConsumer.class,Artemis98MoonfallPayload.class,Vec3.class,double.class);
        surface.invoke(null,pose,v,payload,cam,80.0);report("ULTRA spherical lunar albedo",20000);
        var timeline=method("timeline",ApeironGeometry.Mesh.class,Artemis98MoonfallPayload.class,Vec3.class,double.class,float.class);
        timeline.invoke(null,g,payload,cam,120.0,0f);report("ULTRA full lunar corona and constellation",85000);
        var projectile=new Artemis98MoonfallPayload("minecraft:overworld",6,1,1,1,true,false,moon,moon.add(1,-9,5),centre,2,19);
        method("flight",ApeironGeometry.Mesh.class,Artemis98MoonfallPayload.class,Vec3.class,double.class).invoke(null,g,projectile,cam,18.0);report("ULTRA arcing final arrow",10000);
        var hit=new Artemis98MoonfallPayload("minecraft:overworld",2,1,1,1,true,false,centre,moon,eye,0,25);
        method("judgment",ApeironGeometry.Mesh.class,Artemis98MoonfallPayload.class,Vec3.class,double.class).invoke(null,g,hit,cam,8.0);report("ULTRA radial impact",45000);
        System.out.println("Moonfall mesh finite PASS");
    }
}
