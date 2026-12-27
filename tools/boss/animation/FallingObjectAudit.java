package com.everterra.next.client;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.world.phys.Vec3;
import java.lang.reflect.*;
public final class FallingObjectAudit {
 static final class V implements VertexConsumer {
  int count=0;float minX=Float.POSITIVE_INFINITY,minY=Float.POSITIVE_INFINITY,minZ=Float.POSITIVE_INFINITY,maxX=Float.NEGATIVE_INFINITY,maxY=Float.NEGATIVE_INFINITY,maxZ=Float.NEGATIVE_INFINITY;
  void finite(float... q){for(float f:q)if(!Float.isFinite(f))throw new IllegalStateException("nonfinite falling mesh");}
  public VertexConsumer addVertex(float x,float y,float z){finite(x,y,z);count++;minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);minZ=Math.min(minZ,z);maxZ=Math.max(maxZ,z);return this;}
  public VertexConsumer setColor(int c){return this;}public VertexConsumer setColor(int a,int b,int c,int d){return this;}
  public VertexConsumer setUv(float u,float v){finite(u,v);if(u<0||v<0||u>1||v>1)throw new IllegalStateException("bad UV");return this;}
  public VertexConsumer setUv1(int a,int b){return this;}public VertexConsumer setUv2(int a,int b){return this;}public VertexConsumer setUv3(float a,float b){finite(a,b);return this;}
  public VertexConsumer setNormal(float a,float b,float c){finite(a,b,c);return this;}public VertexConsumer setLineWidth(float a){finite(a);return this;}
 }
 static void check(boolean p,String m){if(!p)throw new IllegalStateException(m);}
 public static void main(String[] args)throws Exception{
  var cls=Class.forName("com.everterra.next.client.OlympusAscendantVfx$M");
  Constructor<?> ctor=cls.getDeclaredConstructor(PoseStack.Pose.class,VertexConsumer.class,Vec3.class,double.class,int.class);ctor.setAccessible(true);
  Method object=cls.getDeclaredMethod("targetedObject",int.class,Vec3.class,Vec3.class,double.class,double.class,int[].class,int.class);object.setAccessible(true);
  Method gear=cls.getDeclaredMethod("gear",Vec3.class,Vec3.class,double.class,double.class,double.class,double.class);gear.setAccessible(true);
  int[] colors={0x9e53ff,0x67dcff,0xff42cc,0xfff3da};
  for(int id:new int[]{0,1,5,17,23})for(double dist:new double[]{20,60}){
   float last=Float.POSITIVE_INFINITY;for(double progress:new double[]{.12,.51,.92}){
    var v=new V();Object m=ctor.newInstance(new PoseStack().last(),v,new Vec3(0,7,dist),40+progress*20,-1);
    object.invoke(m,id,Vec3.ZERO,new Vec3(0,0,1),progress,1.,colors,17);
    check(v.count>100&&v.count%4==0&&v.count<100000,"bad falling geometry "+id+" "+v.count);
    check(v.maxX-v.minX>.4&&v.maxY-v.minY>.4&&v.maxZ-v.minZ>.4,"flat falling shape "+id);
    check(v.minY<last,"falling object fails monotone descent "+id);last=v.minY;
    System.out.printf("FALLING OBJECT PASS skill=%d dist=%.0f progress=%.2f vertices=%d y=%.2f..%.2f%n",id,dist,progress,v.count,v.minY,v.maxY);
   }
  }
  for(double dist:new double[]{20,60}){var v=new V();Object m=ctor.newInstance(new PoseStack().last(),v,new Vec3(0,7,dist),40.,1);gear.invoke(m,Vec3.ZERO,new Vec3(0,0,1),5.15,1.5,1.,.85);
   check(v.count>500&&v.count<90000&&v.count%4==0&&v.maxY-v.minY>1.0,"flat gear");System.out.printf("CLOCKWORK SOLID GEAR PASS dist=%.0f verts=%d thickness=%.2f%n",dist,v.count,v.maxY-v.minY);
  }
  System.out.println("ALPHA PASS 30 falling object poses plus thick near/far gear geometry; finite UV, actual 3D extents, monotone descent");
 }
}
