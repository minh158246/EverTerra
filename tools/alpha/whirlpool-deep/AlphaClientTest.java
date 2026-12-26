package everterra.alpha;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.level.material.FogType;
import com.everterra.next.client.OceanWhirlpoolAnimation;
import java.nio.file.Path;

public final class AlphaClientTest implements FabricClientGameTest {
    public void runTest(ClientGameTestContext client) {
        int x=-10319,z=-5376;
        var root = client.computeOnClient(mc -> mc.gameDirectory.toPath());
        var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:terrain_survey"));
        client.runOnClient(mc-> {
            mc.options.renderDistance().set(6);mc.options.simulationDistance().set(5);
            mc.options.particles().set(ParticleStatus.ALL);mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(45);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
        });
        try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings-> {
            settings.setName("Whirlpool deep regression");settings.setSeed("-8021993062983591624");
            settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream().filter(entry->entry.preset().is(preset)).findFirst().orElseThrow());
        }).create()) {
            var server=world.getServer();
            server.runCommand("gamemode spectator @a");
            server.runCommand("weather clear 100000");
            server.runCommand("time set 4500");
            server.runCommand("tp @a "+(x+0.5)+" 90 "+(z+0.5)+" 0 82");
            client.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getX()-x)<2&&mc.level.hasChunk(x>>4,z>>4),2200);
            client.waitFor(mc->OceanWhirlpoolAnimation.at(x+0.5,z+0.5,0)!=null,1500);
            server.runCommand("execute as @a at @s run everterra currents whirlpool power 100");
            client.waitFor(mc->{var f=OceanWhirlpoolAnimation.at(x+0.5,z+0.5,0);return f!=null&&f.strength()==1;},800);
            var front=client.computeOnClient(mc->OceanWhirlpoolAnimation.at(x+0.5,z+0.5,0));
            System.out.println("DEEP VORTEX "+front+" depth="+front.depth()+" reach="+front.columnReach());
            if (front.depth()<front.columnDepth()*0.66) throw new IllegalStateException("Deep target constrained: "+front);
            client.waitTicks(220);shot(client,root,"top-100");
            server.runCommand("tp @a "+(x+0.5)+" 82 "+(z+0.5-front.radius()*1.2)+" 0 30");client.waitTicks(100);shot(client,root,"overlook-100");
            // View below the tip with a side-on angle and night vision.
            server.runCommand("effect give @a minecraft:night_vision 60 0 true");
            double y=62.888-front.depth()-3;
            server.runCommand("tp @a "+(x+0.5)+" "+y+" "+(z+0.5-front.radius()*1.5)+" 0 -13");
            client.waitTicks(80);shot(client,root,"under-100");
            server.runCommand("tp @a "+(x+0.5)+" "+(62.888-front.depth()+2)+" "+(z+0.5)+" 0 5");
            client.waitTicks(25);
            if(client.computeOnClient(mc->mc.gameRenderer.mainCamera().getFluidInCamera())!=FogType.NONE)
                throw new IllegalStateException("Expected air inside deep funnel");
            server.runCommand("tp @a "+(x+0.5)+" "+(62.888-front.depth()-2)+" "+(z+0.5)+" 0 -8");
            client.waitTicks(25);
            if(client.computeOnClient(mc->mc.gameRenderer.mainCamera().getFluidInCamera())!=FogType.WATER)
                throw new IllegalStateException("Expected water below deep funnel");
            server.runCommand("execute as @a at @s run everterra currents whirlpool power reset");
            client.waitFor(mc->{var f=OceanWhirlpoolAnimation.at(x+0.5,z+0.5,0);return f!=null&&f.strength()<0.99;},400);
            client.waitTicks(60);
            server.runCommand("tp @a "+(x+0.5)+" 35 "+(z+0.5-front.radius()*1.5)+" 0 -13");
            client.waitTicks(40);shot(client,root,"reset");
            System.out.println("ALPHA PASS whirlpool-deep");
        }
    }
    private static void shot(ClientGameTestContext client,Path root,String name) {
        client.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image-> {
            try(image){image.writeToFile(root.resolve(name+".png"));}catch(Exception e){throw new RuntimeException(e);}
        }));
        client.waitTicks(20);
    }
}