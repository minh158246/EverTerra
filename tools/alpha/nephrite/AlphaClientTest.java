package everterra.alpha;
import com.everterra.next.mining.NephriteOreWorld;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.GenerationStep;
import java.nio.file.Path;

public final class AlphaClientTest implements FabricClientGameTest {
    public void runTest(ClientGameTestContext client){
        var root=client.computeOnClient(mc->mc.gameDirectory.toPath());
        var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:terrain_survey"));
        client.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);
            mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
        try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{
            settings.setName("EverTerra Nephrite prototype");settings.setSeed("2840588629480085028");
            settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());
        }).create()){
            var server=world.getServer();
            client.waitFor(mc->mc.player!=null&&mc.level!=null,1200);
            client.waitTicks(100);
            var pos=server.computeOnServer(mc->{var p=mc.overworld().players().getFirst();return new int[]{p.getBlockX(),Math.min(290,p.getBlockY()+12),p.getBlockZ()};});
            int x=pos[0],y=pos[1],z=pos[2];
            server.runCommand("weather clear 100000");
            server.runCommand("time set 6000");
            // Show the actual registered blocks in daylight, from a common angle.
            server.runCommand("fill "+(x-6)+" "+(y-1)+" "+(z-5)+" "+(x+6)+" "+(y-1)+" "+(z+8)+" minecraft:smooth_stone");
            server.runCommand("fill "+(x-4)+" "+y+" "+(z+2)+" "+(x-1)+" "+y+" "+(z+5)+" minecraft:stone");
            server.runCommand("fill "+(x+1)+" "+y+" "+(z+2)+" "+(x+4)+" "+y+" "+(z+5)+" minecraft:deepslate");
            server.runCommand("setblock "+(x-2)+" "+(y+1)+" "+(z+3)+" everterra_next:nephrite_ore");
            server.runCommand("setblock "+(x+2)+" "+(y+1)+" "+(z+3)+" everterra_next:deepslate_nephrite_ore");
            server.runCommand("setblock "+(x-3)+" "+(y+1)+" "+(z+4)+" everterra_next:nephrite_ore");
            server.runCommand("setblock "+(x+3)+" "+(y+1)+" "+(z+4)+" everterra_next:deepslate_nephrite_ore");
            server.runCommand("give @p everterra_next:raw_nephrite 1");
            server.runCommand("item replace entity @p weapon.mainhand with everterra_next:raw_nephrite");
            server.runCommand("tp @p "+(x+.5)+" "+y+" "+(z-2.5)+" 0 4");
            client.waitTicks(90);
            shot(client,root,"nephrite-ore-and-raw");
            server.runCommand("tp @p "+(x-1.5)+" "+y+" "+(z+.2)+" 4 0");
            client.waitTicks(24);shot(client,root,"nephrite-close");
            server.runCommand("tp @p "+(x+2.5)+" "+y+" "+(z+.2)+" -4 0");
            client.waitTicks(24);shot(client,root,"nephrite-deepslate-close");
            // Actual data-driven ore generation with the registered configured feature.
            int gx=x,gy=y+10,gz=z;
            server.runCommand("fill "+(gx-5)+" "+(gy-4)+" "+(gz-5)+" "+(gx+5)+" "+(gy+4)+" "+(gz+5)+" minecraft:stone");
            server.runCommand("place feature everterra_next:ore_nephrite "+gx+" "+gy+" "+gz);
            var found=server.computeOnServer(mc->{var l=mc.overworld();int cnt=0;BlockPos p=null;
                for(int dz=-5;dz<=5;dz++)for(int dx=-5;dx<=5;dx++)for(int dy=-4;dy<=4;dy++){
                    var a=new BlockPos(gx+dx,gy+dy,gz+dz);
                    if(l.getBlockState(a).is(NephriteOreWorld.ORE)){cnt++;p=a;}
                }
                var biome=l.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.STONY_PEAKS).value();
                var features=biome.getGenerationSettings().features().get(GenerationStep.Decoration.UNDERGROUND_ORES.ordinal());
                var featureKey=ResourceKey.create(Registries.PLACED_FEATURE,Identifier.parse("everterra_next:ore_nephrite_mountain"));
                boolean mountain=features.stream().anyMatch(h->h.is(featureKey));
                System.out.println("NEPHRITE placed feature count="+cnt+" mountain registration="+mountain);
                return p==null?new int[0]:new int[]{cnt,p.getX(),p.getY(),p.getZ(),mountain?1:0};});
            if(found.length==0||found[4]!=1)throw new IllegalStateException("Nephrite feature or mountain registration missing");
            // Test real ore loot with iron pick, Silk Touch-compatible table, and correct tool tags.
            int before=server.computeOnServer(mc->{var inv=mc.overworld().players().getFirst().getInventory();int n=0;
                for(int i=0;i<inv.getContainerSize();i++){var s=inv.getItem(i);if(s.is(NephriteOreWorld.RAW))n+=s.getCount();}return n;});
            server.runCommand("loot give @p mine "+found[1]+" "+found[2]+" "+found[3]+" minecraft:iron_pickaxe");
            int after=server.computeOnServer(mc->{var inv=mc.overworld().players().getFirst().getInventory();int n=0;
                for(int i=0;i<inv.getContainerSize();i++){var s=inv.getItem(i);if(s.is(NephriteOreWorld.RAW))n+=s.getCount();}return n;});
            System.out.println("NEPHRITE loot raw item before="+before+" after="+after);
            if(after<=before)throw new IllegalStateException("Iron pick ore loot failed");
            System.out.println("ALPHA PASS nephrite");
        }
    }
    static void shot(ClientGameTestContext client,Path root,String name){
        client.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{
            try(img){img.writeToFile(root.resolve(name+".png"));}catch(Exception e){throw new RuntimeException(e);}
        }));
    }
}
