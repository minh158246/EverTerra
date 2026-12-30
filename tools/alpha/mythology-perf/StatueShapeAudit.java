
package com.everterra.next.mining;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.world.level.block.Block;
import java.util.*;
/** Diagnostic prototype only. No production registration or collision changes. */
public final class StatueShapeAudit {
 static int[] rotate(int[] b,int t){int x1=b[0],y1=b[1],z1=b[2],x2=b[3],y2=b[4],z2=b[5];return switch(t){case 1->new int[]{16-z2,y1,x1,16-z1,y2,x2};case 2->new int[]{16-x2,y1,16-z2,16-x1,y2,16-z1};case 3->new int[]{z1,y1,16-x2,z2,y2,16-x1};default->b;};}
 static VoxelShape direct(int[][] raw,int t){if(raw.length==0)return Shapes.empty();var bits=new BitSetDiscreteVoxelShape(16,16,16);for(var b:raw){var r=rotate(b,t);for(int x=r[0];x<r[3];x++)for(int y=r[1];y<r[4];y++)for(int z=r[2];z<r[5];z++)bits.fill(x,y,z);}return new CubeVoxelShape(bits);}
 static VoxelShape original(int[][] raw,int t){VoxelShape shape=Shapes.empty();for(var b:raw){var r=rotate(b,t);shape=Shapes.or(shape,Block.box(r[0],r[1],r[2],r[3],r[4],r[5]));}return shape.optimize();}
 static void demand(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
 static BitSet boxes(VoxelShape sh){BitSet b=new BitSet(4096);sh.forAllBoxes((x1,y1,z1,x2,y2,z2)->{for(int x=(int)Math.round(x1*16);x<(int)Math.round(x2*16);x++)for(int y=(int)Math.round(y1*16);y<(int)Math.round(y2*16);y++)for(int z=(int)Math.round(z1*16);z<(int)Math.round(z2*16);z++)b.set(x*256+y*16+z);});return b;}
 static BitSet reference(int[][] raw,int t){BitSet b=new BitSet(4096);for(int x=0;x<16;x++)for(int y=0;y<16;y++)for(int z=0;z<16;z++){for(var src:raw){int[] r=rotate(src,t);if(x>=r[0]&&x<r[3]&&y>=r[1]&&y<r[4]&&z>=r[2]&&z<r[5]){b.set(x*256+y*16+z);break;}}}return b;}
 public static void main(String[] args){
   long elapsed=0,oldNanos=0,newNanos=0;int total=0,nonempty=0,boxes=0,sampled=0,max=0;List<int[][]> samples=new ArrayList<>();
   for(var god:OlympianStatues.God.values()){
      int[][][] g=OlympianStatueGeometry.boxes(god);
      int[][] medium=null,heavy=null;
      for(var part:g){if(part.length==0)continue;nonempty++;boxes+=part.length;max=Math.max(max,part.length);if(part.length>5&&part.length<35&&(medium==null||part.length>medium.length))medium=part;if(part.length>0&&(heavy==null||part.length>heavy.length))heavy=part;
         for(var b:part){demand(b.length==6&&b[0]>=0&&b[1]>=0&&b[2]>=0&&b[3]<=16&&b[4]<=16&&b[5]<=16&&b[0]<b[3]&&b[1]<b[4]&&b[2]<b[5],"bad source box "+god);}
      }
      if(medium!=null)samples.add(medium);
      if(god==OlympianStatues.God.CHAOS||god==OlympianStatues.God.CHRONOS||god==OlympianStatues.God.HADES)if(heavy!=null)samples.add(heavy);
      long now=System.nanoTime();for(var raw:g)for(int t=0;t<4;t++)direct(raw,t);elapsed+=System.nanoTime()-now;
      for(var raw:g)for(int t=0;t<4;t++){var fast=direct(raw,t);var occupied=new BitSet(4096);for(var b:raw){var r=rotate(b,t);for(int x=r[0];x<r[3];x++)for(int y=r[1];y<r[4];y++)for(int z=r[2];z<r[5];z++)occupied.set(x*256+y*16+z);}demand(boxes(fast).equals(occupied),"full occupancy diff "+god);total++;}
      System.out.println("STATUE GRID EXACT "+god+" parts="+g.length);
   }
   for(var raw:samples)for(int t=0;t<4;t++){long n=System.nanoTime();var a=original(raw,t);oldNanos+=System.nanoTime()-n;n=System.nanoTime();var b=direct(raw,t);newNanos+=System.nanoTime()-n;demand(!Shapes.joinIsNotEmpty(a,b,BooleanOp.NOT_SAME),"old new collision diff");sampled++;}
   System.out.printf(Locale.ROOT,"STATUE AUDIT PASS totalRotatedParts=%d nonemptyParts=%d sourceBoxes=%d maxBoxesInPart=%d oldCompared=%d fullGridBuildMs=%.2f oldSampleMs=%.2f directSampleMs=%.2f%n",total,nonempty,boxes,max,sampled,elapsed/1e6,oldNanos/1e6,newNanos/1e6);
 }
}

