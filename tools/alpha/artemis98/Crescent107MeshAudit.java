package com.everterra.next.client;
import com.everterra.next.mining.Artemis98CrescentPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import java.lang.reflect.*;
import java.util.*;
/** P107: real 26.3 VertexConsumer contract, no game or graphics backend. */
public final class Crescent107MeshAudit {
    static long count,visible;static int brightest,mostAlpha;static double far;
    static VertexConsumer sink(Vec3 origin){
        return (VertexConsumer)Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),new Class[]{VertexConsumer.class},(self,m,args)->{
            if(args!=null)for(Object x:args)if(x instanceof Float v&&!Float.isFinite(v)||x instanceof Double d&&!Double.isFinite(d))throw new AssertionError("nonfinite: "+m.getName());
            if(m.getName().equals("addVertex")){count++;if(args!=null&&args.length>=3&&args[args.length-3] instanceof Float x&&args[args.length-2] instanceof Float y&&args[args.length-1] instanceof Float z)far=Math.max(far,new Vec3(x,y,z).distanceTo(origin));}
            if(m.getName().equals("setColor")&&args!=null&&args.length==1&&args[0] instanceof Integer col){
                int a=col>>>24,r=(col>>>16)&255,g=(col>>>8)&255,b=col&255;
                mostAlpha=Math.max(mostAlpha,a);if(a>=64){visible++;brightest=Math.max(brightest,Math.min(r,Math.min(g,b)));}
            }
            return m.getReturnType()==VertexConsumer.class?self:null;
        });
    }
    static void reset(){count=visible=brightest=mostAlpha=0;far=0;}
    static Constructor<?> ctor(Class<?> type,Class<?>... args)throws Exception{var c=type.getDeclaredConstructor(args);c.setAccessible(true);return c;}
    static Method method(String n,Class<?>... args)throws Exception{var m=Artemis98CrescentHuntVisual.class.getDeclaredMethod(n,args);m.setAccessible(true);return m;}
    public static void main(String[] args)throws Exception{
        var mesh=Class.forName(Artemis98CrescentHuntVisual.class.getName()+"$LunarMesh");
        var effect=Class.forName(Artemis98CrescentHuntVisual.class.getName()+"$Effect");
        var meshCtor=ctor(mesh,PoseStack.Pose.class,VertexConsumer.class,int.class);
        var effectCtor=ctor(effect,Artemis98CrescentPayload.class,long.class);
        var draw=method("draw",mesh,effect,Vec3.class,double.class,float.class);
        var arrow=method("moonArrow",mesh,Vec3.class,Vec3.class,double.class,boolean.class,float.class,double.class);
        Vec3 centre=new Vec3(0,0,13);
        for(int quality=0;quality<4;quality++){
            final int level=quality;Artemis98CrescentHuntVisual.setQuality(()->level);
            long peak=0;int minBright=255;double maxExtent=0;
            for(boolean full:new boolean[]{false,true})for(Vec3 d:new Vec3[]{new Vec3(0,0,1),new Vec3(0,1,0),new Vec3(.7,.4,.6).normalize()}){
                var packet=new Artemis98CrescentPayload("minecraft:overworld",3,1,2,centre,d,0,full,25);
                Object e=effectCtor.newInstance(packet,0L);
                for(double age:new double[]{0,2,5,9,13,18,23}){
                    reset();Object g=meshCtor.newInstance(new PoseStack().last(),sink(centre),90000);
                    draw.invoke(null,g,e,Vec3.ZERO,age,0f);
                    if(count>15000)throw new AssertionError("impact vertex excess "+count);
                    if(age>=2&&age<=9&&(count<=0||visible<=0||brightest<180))throw new AssertionError("weak core "+age+" "+brightest+" "+visible);
                    if(far>(full?7:6))throw new AssertionError("impact extent out of bounds: "+far);
                    peak=Math.max(peak,count);if(age>=2&&age<=9)minBright=Math.min(minBright,brightest);maxExtent=Math.max(maxExtent,far);
                }
                reset();Object g=meshCtor.newInstance(new PoseStack().last(),sink(centre),90000);
                arrow.invoke(null,g,centre,d,full?1.22:1,full,1f,4.0);
                if(count<=0||count>5000||brightest<190||far>3.0)throw new AssertionError("arrow geometry budget/brightness "+count+" "+brightest+" "+far);
            }
            System.out.println("QUALITY "+level+" peakImpactVertices="+peak+" brightestCoreRGBMinimum="+minBright+" maxExtent="+maxExtent);
        }
        // Geometry within 1.35 blocks of the view must be transparent to protect aim.
        reset();Object g=meshCtor.newInstance(new PoseStack().last(),sink(Vec3.ZERO),90000);
        arrow.invoke(null,g,new Vec3(.25,0,.9),new Vec3(0,0,1),.22,false,1f,0.0);
        if(mostAlpha!=0)throw new AssertionError("near aim occlusion alpha="+mostAlpha);
        System.out.println("Crescent107 finite, budget, bright core, near fade PASS");
    }
}
