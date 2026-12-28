package com.everterra.next.client;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.world.phys.Vec3;
import java.lang.reflect.Proxy;
import java.util.*;
/** Uses the actual Minecraft 26.3 VertexConsumer API, tests the geometry only. */
public final class Artemis107FlightAudit {
    static long count;static int alpha;static double nearest;
    static VertexConsumer sink(){return (VertexConsumer)Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),new Class[]{VertexConsumer.class},(self,m,args)->{
        if(args!=null)for(Object x:args){if(x instanceof Float f&&!Float.isFinite(f)||x instanceof Double d&&!Double.isFinite(d))throw new AssertionError("nonfinite "+m.getName());}
        if(m.getName().equals("addVertex")){count++;if(args!=null&&args.length>=3&&args[args.length-3] instanceof Float x&&args[args.length-2] instanceof Float y&&args[args.length-1] instanceof Float z)nearest=Math.min(nearest,new Vec3(x,y,z).length());}
        if(m.getName().equals("setColor")&&args!=null&&args.length==1&&args[0] instanceof Integer col)alpha=Math.max(alpha,col>>>24);
        return m.getReturnType()==VertexConsumer.class?self:null;
    });}
    static void reset(){count=0;alpha=0;nearest=999;}
    public static void main(String[]args){
        long peak=0;int cases=0;
        for(int quality=0;quality<=3;quality++)for(boolean full:new boolean[]{false,true})for(boolean comet:new boolean[]{false,true})for(Vec3 d:List.of(new Vec3(0,0,1),new Vec3(.7,.5,.6).normalize(),new Vec3(0,1,0)))for(double age:new double[]{0,1.5,5,10,16}){
            List<Vec3> p=new ArrayList<>();for(int i=0;i<12;i++)p.add(d.scale(4+i*.8).add(Math.sin(i*.4)*.2,.4,0));
            reset();boolean drawn=Artemis107FlightVisual.flight(new PoseStack().last(),sink(),p,Vec3.ZERO,d,age,1,full,quality,comet);
            if(!drawn||alpha<100||count>3500||nearest<1.15)throw new AssertionError("bad flight "+count+" "+alpha+" "+nearest);
            peak=Math.max(peak,count);reset();Artemis107FlightVisual.burst(new PoseStack().last(),sink(),new Vec3(0,0,12),Vec3.ZERO,d,age,18,full,quality,comet);if(count>3500)throw new AssertionError("burst budget");
            reset();Artemis107FlightVisual.flight(new PoseStack().last(),sink(),List.of(new Vec3(0,0,.15),new Vec3(0,0,.55)),Vec3.ZERO,d,age,1,full,quality,comet);if(alpha!=0||count!=0)throw new AssertionError("near viewer masks aim");
            cases++;
        }
        System.out.println("Artemis107 Flight geometry PASS "+cases+" cases, peak vertices "+peak+", near-camera invisible");
    }
}
