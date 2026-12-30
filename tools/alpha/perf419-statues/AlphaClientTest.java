
package everterra.alpha;
import com.everterra.next.mining.OlympianStatues;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import java.util.*;
public class AlphaClientTest implements FabricClientGameTest {
 static void req(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 @Override public void runTest(ClientGameTestContext c){
    c.runOnClient(mc->{mc.options.renderDistance().set(3);mc.options.simulationDistance().set(5);});
    var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
    try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Perf419 isolated statue QA");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
        var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,1800);
        server.runCommand("tp @p 0.5 95 20.5 180 0");c.waitTicks(50);
        server.runCommand("fill -29 89 -29 29 89 29 minecraft:smooth_stone");c.waitTicks(20);
        var gods=List.of(OlympianStatues.God.ZEUS,OlympianStatues.God.CHAOS,OlympianStatues.God.CHRONOS);
        var at=List.of(new BlockPos(-17,90,0),new BlockPos(0,90,-17),new BlockPos(17,90,0));
        var ds=List.of(Direction.EAST,Direction.SOUTH,Direction.WEST);
        int total=0;
        for(int n=0;n<gods.size();n++){var god=gods.get(n);var anchor=at.get(n);var face=ds.get(n);
            int checked=server.computeOnServer(sv->{var l=sv.overworld();req(OlympianStatues.place(l,anchor,god,face,null),"place "+god);int count=0;
              for(int i=0;i<OlympianStatues.partCapacity(god);i++){
                var q=OlympianStatues.partPosition(anchor,i,face,god);var st=l.getBlockState(q);
                if(st.getBlock()!=OlympianStatues.block(god)||OlympianStatues.partId(st)!=i)continue;
                req(OlympianStatues.anchor(q,st).equals(anchor),"anchor "+god+" "+i);var shape=st.getCollisionShape(l,q,CollisionContext.empty());req(!shape.isEmpty(),"empty placed collision "+god+" "+i);
                var bb=shape.toAabbs().getFirst();var center=bb.getCenter().add(q.getX(),q.getY(),q.getZ());var hit=shape.clip(center.add(-2,0,0),center.add(2,0,0),q);
                req(hit!=null,"ray missed "+god+" "+i);count++;
              }
              req(count==OlympianStatues.parts(god),"placed count "+god+" "+count+"/"+OlympianStatues.parts(god));
              return count;});
            total+=checked;System.out.println("PERF419 STATUE NATIVE PLACE RAY ANCHOR PASS "+god+" cells="+checked);
        }
        c.waitTicks(25);System.out.println("PERF419 STATUE PASS total="+total);
    }
 }
}

