package com.everterra.next.client;
import com.mojang.blaze3d.vertex.*;
import com.everterra.next.mining.ApeironSpatialGate;
import net.minecraft.world.phys.Vec3;
/** Deterministic geometry, opening and closure audit (no graphics context). */
public final class SpatialGateMeshAudit {
 static final class V implements VertexConsumer {
  long count; void check(float... a){for(float n:a)if(!Float.isFinite(n))throw new AssertionError("Nonfinite vertex");}
  public VertexConsumer addVertex(float x,float y,float z){check(x,y,z);count++;return this;}
  public VertexConsumer setColor(int a,int b,int c,int d){return this;}public VertexConsumer setColor(int a){return this;}
  public VertexConsumer setUv(float a,float b){check(a,b);if(a<0||a>1||b<0||b>1)throw new AssertionError("UV");return this;}
  public VertexConsumer setUv1(int a,int b){return this;}public VertexConsumer setUv2(int a,int b){return this;}
  public VertexConsumer setUv3(float a,float b){check(a,b);return this;}
  public VertexConsumer setNormal(float a,float b,float c){check(a,b,c);return this;}
  public VertexConsumer setLineWidth(float a){check(a);return this;}
 }
 public static void main(String[] args){
  // Offline launcher supplies a payload-only fixture with the same record shape; Fabric attachment registration is not exercised here.
  double last=0;for(int t=0;t<=12;t++){double f=ApeironSpatialGateClient.opening(false,t,200);if(f<last)throw new AssertionError("Opening reversal");last=f;}
  if(last!=1||ApeironSpatialGateClient.opening(true,18,18)!=0)throw new AssertionError("Envelope endpoints");
  if(ApeironSpatialGateClient.opening(true,9,30)!=1||ApeironSpatialGateClient.opening(true,30,30)!=0)throw new AssertionError("Arrival envelope");
  long peak=0,samples=0;
  for(int d=10;d<=48;d+=2)for(int t=1;t<22;t++)for(Vec3 cam:new Vec3[]{new Vec3(0,1.6,0),new Vec3(d,1.6,0),new Vec3(d/2,3,-6)}){
      V v=new V();var p=new ApeironSpatialGate.Transit("minecraft:overworld",17,Vec3.ZERO,new Vec3(d,0,0),new Vec3(1,0,0));
      ApeironSpatialGateClient.drawPassage(new PoseStack().last(),v,p,t,cam);
      if(v.count%4!=0||v.count>12000)throw new AssertionError("Passage vertex budget "+v.count);
  }
  for(String target:new String[]{"minecraft:overworld","minecraft:the_nether","minecraft:the_end"})for(int duration:new int[]{18,30,200})for(int side:new int[]{0,1})for(boolean realm:new boolean[]{false,true})
   for(int t:new int[]{2,4,6,8,10,12,14,16})for(Vec3 n:new Vec3[]{new Vec3(0,0,1),new Vec3(1,0,0),new Vec3(.6,0,.8)})
    for(Vec3 cam:new Vec3[]{new Vec3(0,1.6,-10),new Vec3(0,1.6,10),new Vec3(2,2,0),new Vec3(0,1.6,0)}) {
     V v=new V();var p=new ApeironSpatialGate.Visual("minecraft:overworld",target,1,17,side,realm,duration!=200,t,duration,Vec3.ZERO,n);
     ApeironSpatialGateClient.draw(new PoseStack().last(),v,p,t,cam,1);
     ApeironSpatialGateClient.drawRim(new PoseStack().last(),v,p,t,cam,1);
     if(v.count==0||v.count%4!=0||v.count>40000)throw new AssertionError("Gate geometry count "+v.count+" t="+t);
     peak=Math.max(peak,v.count);samples++;
    }
  System.out.println("SPATIAL GATE MESH PASS "+samples+" finite/opening/closing/orientation samples; peak vertices="+peak);
 }
}
