package everterra.alpha;
import myth.explore.ExploreSites;
import myth.explore.OlympusTemples;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import java.util.*;
public final class ExploreCheck implements FabricClientGameTest{
 static void ck(boolean v,String m){if(!v)throw new IllegalStateException(m);}
 static final ResourceKey<Level> EX=ResourceKey.create(Registries.DIMENSION,Identifier.parse("everterra_structures:grounds"));
 static final ResourceKey<Level> BOSS=ResourceKey.create(Registries.DIMENSION,Identifier.parse("everterra_bosses:grounds"));
 static final int[][] CHESTS={{-3,2,7},{2,2,2},{-3,2,3},{0,2,0},{0,1,2},{1,1,2},{0,1,2},{0,1,2},{0,1,-3},{0,1,0},{0,1,5},{0,1,2},{0,2,0},{0,1,4},{0,1,5},{3,1,2},{1,1,-1},{-2,1,1},{1,1,1},{0,2,1}};
 public void runTest(ClientGameTestContext c){
   boolean both=FabricLoader.getInstance().isModLoaded("everterra_bosses");
   var normal=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:normal"));
   c.runOnClient(mc->{mc.options.renderDistance().set(4);mc.options.simulationDistance().set(4);mc.options.framerateLimit().set(30);mc.options.enableVsync().set(false);});
   try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Exploration edition QA");s.setSeed(both?"-91234567":"42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(normal)).findFirst().orElseThrow());}).create()){
    var server=world.getServer();
    c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);
    server.runCommand("difficulty peaceful");
    server.runCommand("setblock 0 159 0 stone");server.runCommand("tp @a 0.5 160 0.5");
    c.waitTicks(20);
    ck(server.computeOnServer(s->s.getLevel(EX)!=null),"Structure dimension missing");
    ck(server.computeOnServer(s->(s.getLevel(BOSS)!=null)==both),"Wrong edition dependency");
    for(int i=0;i<ExploreSites.IDS.length;i++){
      final int k=i;
      String result=server.computeOnServer(s->{
        var l=s.getLevel(EX);
        var site=ExploreSites.site(l,k);
        BlockPos pos;
        if(k<5)pos=OlympusTemples.chestPositions(site).getFirst();
        else {int[] xyz=CHESTS[k-5];pos=new BlockPos(site.x()+xyz[0],site.y()+xyz[1],site.z()+xyz[2]);}
        l.getChunkAt(pos);
        ck(l.getBlockState(pos).is(Blocks.CHEST),"Missing chest in "+ExploreSites.IDS[k]+" "+pos+" "+l.getBlockState(pos));
        var be=l.getBlockEntity(pos);
        ck(be instanceof RandomizableContainerBlockEntity,"Missing chest block entity "+pos);
        var chest=(RandomizableContainerBlockEntity)be;
        ck(chest.getLootTable()!=null,"Missing loot "+pos);
        String id=chest.getLootTable().identifier().toString();
        ck(id.startsWith(both?"everterra_next:":"everterra_structures:"),"Wrong loot namespace "+id);
        ck(l.getBlockState(pos.below()).isAir()==false,"Floating chest "+pos);
        chest.unpackLootTable(null);
        int items=0;for(int slot=0;slot<chest.getContainerSize();slot++)items+=chest.getItem(slot).getCount();
        ck(items>0,"Loot did not populate "+id);
        ck(chest.getLootTable()==null,"Loot table did not unpack");

        return "EXPLORE GENERATED "+ExploreSites.IDS[k]+" site="+site+" loot="+id+" items="+items;
      });
      System.out.println(result);
      c.waitTicks(3);
    }
    server.runCommand("execute as @a at @s run structures athena");
    c.waitFor(mc->mc.level!=null&&mc.level.dimension()==EX,3600);c.waitTicks(35);
    ck(server.computeOnServer(s->s.getLevel(EX).players().size()==1),"No player in exploration dimension");
    server.runCommand("execute as @a at @s run structures leave");
    c.waitFor(mc->mc.level!=null&&mc.level.dimension()==Level.OVERWORLD&&mc.player.getBlockY()==160,3600);
    if(both){
     server.runCommand("execute as @a at @s run bosses zeus");
     c.waitFor(mc->mc.level!=null&&mc.level.dimension()==BOSS,3600);c.waitTicks(35);
     server.runCommand("execute as @a at @s run bosses leave");
     c.waitFor(mc->mc.level!=null&&mc.level.dimension()==Level.OVERWORLD&&mc.player.getBlockY()==160,3600);
    }
    System.out.println("DUEL CLIENT PASS EXPLORE count="+ExploreSites.IDS.length+" both="+both);
   }
 }
}
