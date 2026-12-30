package com.everterra.height14400.qa;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
public final class HeightAudit133 implements DedicatedServerModInitializer {
  static final int[] Y={-2032,-2000,-65,320,1536,2031,2048,3072,4608,6144,7680,9216,10000,10752,12288,13824,14399};
  static void ck(boolean v,String m){if(!v)throw new AssertionError(m);}
  static void test(ServerLevel l,boolean load){
    ck(l.getWorldBorder().getAbsoluteMaxSize()==8000000 && l.getWorldBorder().getSize()<=16000000,"world border");
    ck(net.minecraft.world.level.Level.isInSpawnableBounds(new BlockPos(7999999,10000,0)),"inside horizontal");
    ck(!net.minecraft.world.level.Level.isInSpawnableBounds(new BlockPos(8000000,10000,0)),"outside horizontal");
    System.out.printf("HEIGHT133 BOUNDS engine=%d..%d world=%d..%d sections=%d%n",DimensionType.MIN_Y,DimensionType.MAX_Y,l.getMinY(),l.getMaxY(),l.getSectionsCount());
    ck(l.getMinY()==-2032 && l.getMaxY()==14399,"world bounds");
    ck(BlockPos.MAX_HORIZONTAL_COORDINATE==8388607,"packed XZ limit");
    int x=128,z=128; long start=System.nanoTime(); var c=l.getChunk(x>>4,z>>4); System.out.printf("HEIGHT133 chunk %.1f ms heap %.1f MiB%n",(System.nanoTime()-start)/1e6,(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576.0);
    for(int y:Y){var p=new BlockPos(x,y,z);ck(p.equals(BlockPos.of(p.asLong())),"packing "+p);if(!load){ck(l.getBlockState(p).isAir(),"air "+p);ck(l.setBlock(p,Blocks.DIAMOND_BLOCK.defaultBlockState(),3),"place "+p);}ck(l.getBlockState(p).is(Blocks.DIAMOND_BLOCK),"read "+p);ck(!l.noCollision(null,new AABB(x+.1,y+.1,z+.1,x+.9,y+.9,z+.9)),"collision "+p);System.out.println("HEIGHT133 MARKER Y="+y);}
    var chest=new BlockPos(x+1,14390,z);if(!load)ck(l.setBlock(chest,Blocks.CHEST.defaultBlockState(),3),"chest");ck(l.getBlockEntity(chest) instanceof ChestBlockEntity,"chest entity");ck(l.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)==14400,"heightmap");ck(!l.isInsideBuildHeight(new BlockPos(x,14400,z)),"top boundary");ck(!l.isInsideBuildHeight(new BlockPos(x,-2033,z)),"bottom boundary");
    System.out.println("HEIGHT133 PASS "+(load?"RELOAD":"CREATE")+" markers, collision, chest, heightmap, boundaries");
  }
  static void guard(net.minecraft.server.MinecraftServer s) throws Exception{
    var marker=s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("everterra-height14400.world");
    ck(java.nio.file.Files.readString(marker).contains("24/16/24"),"real world marker");
    var root=net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("fixture-saves");
    var existing=root.resolve("unmarked-old");
    java.nio.file.Files.createDirectories(existing);
    var data=existing.resolve("level.dat");
    if(!java.nio.file.Files.exists(data))java.nio.file.Files.writeString(data,"unmodified guard sentinel");
    var storage=net.minecraft.world.level.storage.LevelStorageSource.createDefault(root);
    boolean blocked=false;
    try(var access=storage.createAccess("unmarked-old")){throw new AssertionError("unmarked existing world accepted");}
    catch(IllegalStateException e){blocked=e.getMessage().contains("Refusing existing unmarked");}
    ck(blocked,"old world rejection");
    ck(java.nio.file.Files.readString(data).equals("unmodified guard sentinel")&&!java.nio.file.Files.exists(existing.resolve("everterra-height14400.world")),"old world unchanged");
    System.out.println("HEIGHT133 GUARD PASS old save blocked, data untouched");
  }
  public void onInitializeServer(){ServerLifecycleEvents.SERVER_STARTED.register(s->{try{guard(s);test(s.overworld(),Boolean.getBoolean("everterra.height.audit.reload"));}catch(Throwable e){System.err.println("HEIGHT133 FAIL "+e);e.printStackTrace();}finally{s.halt(false);}});}
}



