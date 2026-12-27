package com.everterra.next.client;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.everterra.next.mining.OlympianSpellVisualPayload;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
public final class ZeusMeshAudit{
 static final class V implements VertexConsumer {
  long count;double minY=Double.POSITIVE_INFINITY,maxY=Double.NEGATIVE_INFINITY;
  void check(float... a){for(float x:a)if(!Float.isFinite(x)||Math.abs(x)>200)throw new AssertionError("nonfinite or oversized vertex "+x);}
  public VertexConsumer addVertex(float x,float y,float z){check(x,y,z);count++;minY=Math.min(minY,y);maxY=Math.max(maxY,y);return this;}
  public VertexConsumer setColor(int a,int b,int c,int d){return this;}public VertexConsumer setColor(int a){return this;}
  public VertexConsumer setUv(float a,float b){return this;}public VertexConsumer setUv1(int a,int b){return this;}public VertexConsumer setUv2(int a,int b){return this;}
  public VertexConsumer setUv3(float a,float b){return this;}public VertexConsumer setNormal(float a,float b,float c){return this;}public VertexConsumer setLineWidth(float a){return this;}
 }
 public static void main(String[] args){
  float[] radius={5.7f,19,5.7f,7,3.1f,12,5.4f,3.8f,4.3f,18,1.8f,4.8f,16,19,4.5f,16,22,29,18,22};
  int[] life={18,9,22,14,8,12,16,6,20,7,10,4,130,9,22,10,160,24,36,112};
  long peak=0,samples=0;for(int i=0;i<20;i++)for(double f:new double[]{.18,.40,.70,.85})for(Vec3 axis:new Vec3[]{new Vec3(0,0,1),new Vec3(.6,0,.8),new Vec3(0,-1,0)}){
   var p=new OlympianSpellVisualPayload("minecraft:overworld",2,i+40,Vec3.ZERO,axis,radius[i],life[i],1);
   V v=new V();ZeusReforged94Visual.draw(new Matrix4f(),v,p,life[i]*f,Vec3.ZERO,1);
   if(v.count==0||v.count%4!=0||v.count>60000)throw new AssertionError("style "+(i+40)+" vertex count "+v.count);
   if((i==12||i==16||i==17)&&v.maxY-v.minY<.3)throw new AssertionError("flat geometry style "+(i+40));
   peak=Math.max(peak,v.count);samples++;
  }
  System.out.println("ZEUS MESH PASS "+samples+" samples all 20 styles, peak "+peak+" vertices");
 }
}