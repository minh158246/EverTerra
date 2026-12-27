package com.everterra.next.client;
import com.mojang.blaze3d.vertex.*;
import com.everterra.next.mining.OlympianSpellVisualPayload;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
public final class AionMeshAudit {
    static class V implements VertexConsumer {
        long count; void check(float... a){for(float n:a)if(!Float.isFinite(n))throw new AssertionError("Nonfinite mesh value");}
        public VertexConsumer addVertex(float x,float y,float z){check(x,y,z);count++;return this;}
        public VertexConsumer setColor(int a,int b,int c,int d){return this;}public VertexConsumer setColor(int n){return this;}
        public VertexConsumer setUv(float u,float v){check(u,v);if(u<0||u>1||v<0||v>1)throw new AssertionError("UV range");return this;}
        public VertexConsumer setUv1(int a,int b){return this;}public VertexConsumer setUv2(int a,int b){return this;}
        public VertexConsumer setUv3(float a,float b){check(a,b);return this;}public VertexConsumer setNormal(float a,float b,float c){check(a,b,c);return this;}
        public VertexConsumer setLineWidth(float w){check(w);return this;}
    }
    public static void main(String[] a){int[] radius={8,12,10,7,24,5,4,10,12,28};int[] duration={110,120,125,160,200,90,60,100,140,240};
        for(int mode=0;mode<10;mode++){long max=0,total=0;for(int phase=1;phase<20;phase++)for(int impact=0;impact<2;impact++){
            V v=new V();PoseStack pose=new PoseStack();var p=new OlympianSpellVisualPayload("minecraft:overworld",0,40+mode+impact*10,Vec3.ZERO,new Vec3(0,0,1),radius[mode],duration[mode]);double age=duration[mode]*phase/20.;
            for(boolean em:new boolean[]{false,true})AionMaterialPass.with(pose.last(),em,()->AionSpellVisual.draw(new Matrix4f(),v,p,age,Vec3.ZERO,1));
            if(v.count%4!=0||v.count==0||v.count>100000)throw new AssertionError("vertex budget mode "+mode+" "+v.count);max=Math.max(max,v.count);total+=v.count;}
            System.out.println("AION GEOMETRY PASS mode "+mode+" max emitted vertices "+max+" mean "+(total/38));}
    }
}
