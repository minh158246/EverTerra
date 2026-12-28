package com.everterra.next.worldgen;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
public class ArenaDesignAudit {
 public static void main(String[] args) {
   SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
   for(int k:new int[]{0,2,8}){
     int hw=k==0?43:k==2?47:43,hd=k==0?34:35;
     int water=0,solidFloor=0,clear=0;
     for(int x=-hw;x<=hw;x++)for(int z=-hd;z<=hd;z++){
       BlockState b=block(k,x,0,z);
       if(b==null||b.isAir())throw new AssertionError("Missing floor "+k+" "+x+" "+z);
       solidFloor++;
       if(Math.hypot(x,z)<=20){
         for(int y=1;y<=5;y++)if(block(k,x,y,z)!=null)throw new AssertionError("Obstructed center "+k+" "+x+" "+y+" "+z);
         clear++;
       }
     }
     for(int x=-55;x<=55;x++)for(int z=-50;z<=50;z++){
       BlockState b=block(k,x,1,z);
       if(b!=null&&b.is(Blocks.WATER)){
         water++;
         for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
           BlockState n=block(k,x+d[0],1,z+d[1]);
           if(n==null||n.isAir())throw new AssertionError("Leaking reservoir "+k+" "+x+" "+z);
         }
       }
     }
     var center=block(k,0,0,0); var east=block(k,1,0,0);
     if(k==0&&(!center.is(Blocks.GOLD_BLOCK)||!east.is(Blocks.CHISELED_QUARTZ_BLOCK)))throw new AssertionError("Zeus mark");
     if(k==2&&(!center.is(Blocks.DARK_PRISMARINE)||!east.is(Blocks.SEA_LANTERN)))throw new AssertionError("Poseidon mark");
     if(k==8&&(!center.is(Blocks.CHISELED_POLISHED_BLACKSTONE)||!east.is(Blocks.CRYING_OBSIDIAN)))throw new AssertionError("Hades mark");
     if(k!=0&&water<500)throw new AssertionError("Missing source reservoir");
     System.out.println("PASS kind="+k+" floor="+solidFloor+" central_clear_cols="+clear+" contained_water_sources="+water);
   }
 }
 static BlockState block(int k,int x,int y,int z){
   return k==8?OlympianMiniBossSites.hadesBlock(x,y,z):OlympianMiniBossSites.courtBlock(k,x,y,z+(k==0?72:65));
 }
}
