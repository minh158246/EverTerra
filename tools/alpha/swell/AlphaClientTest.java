package everterra.alpha;

import com.everterra.next.client.OceanSwellAnimation;
import com.everterra.next.worldgen.geography.water.OceanSwellWorld;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.Locale;

public final class AlphaClientTest implements FabricClientGameTest {
    public void runTest(ClientGameTestContext client){
        var root=client.computeOnClient(mc->mc.gameDirectory.toPath());
        var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:terrain_survey"));
        client.runOnClient(mc->{mc.options.renderDistance().set(6);mc.options.simulationDistance().set(5);
            mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
        try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{
            settings.setName("Swell Alpha");settings.setSeed("-4248324556238751128");
            settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());
        }).create()){
            var server=world.getServer();
            int x=-1675,z=-5331;
            server.runCommand("gamemode spectator @a");server.runCommand("weather clear 100000");
            server.runCommand("time set 4500");server.runCommand("tp @a "+x+" 66 "+z+" 0 12");
            client.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getX()-x)<2&&mc.level.hasChunk(x>>4,z>>4),2400);
            client.waitFor(mc->OceanSwellAnimation.renderedQuads()>200&&OceanSwellAnimation.replaces(new BlockPos(x,62,z)),1800);
            client.waitTicks(45);
            double calm=client.computeOnClient(mc->maximum(x,z,mc.level.getGameTime()));
            System.out.println("SWELL calm peak="+calm+" renderedQuads="+OceanSwellAnimation.renderedQuads());
            shot(client,root,"calm");
            server.runCommand("weather rain 100000");client.waitTicks(220);
            double rain=client.computeOnClient(mc->maximum(x,z,mc.level.getGameTime()));
            System.out.println("SWELL rain peak="+rain+" replaced="+OceanSwellAnimation.renderedQuads());
            if(rain<0.4||rain>1.1)throw new IllegalStateException("rain peak out of range");
            shot(client,root,"rain");
            server.runCommand("weather thunder 100000"); client.waitTicks(270);
            double storm=client.computeOnClient(mc->maximum(x,z,mc.level.getGameTime()));
            System.out.println("SWELL storm peak="+storm+" renderedQuads="+OceanSwellAnimation.renderedQuads());
            if(storm<1.5||storm>3.001||storm<rain*1.15)throw new IllegalStateException("storm did not strengthen packets");
            shot(client,root,"storm");
            server.runCommand("tp @a "+x+" 76 "+z+" 0 47");client.waitTicks(30);shot(client,root,"storm-overhead");
            server.runCommand("summon minecraft:oak_boat "+(x+4.5)+" 63 "+(z+3.5)+" {Tags:[\"swell-test\"]}");
            double min=100,max=-100,peak=0;
            var samples=new StringBuilder("tick,x,y,z,wave\n");
            for(int i=0;i<90;i++){
                client.waitTicks(4);
                var a=server.computeOnServer(mc->{
                    for(var e:mc.overworld().getAllEntities())if(e instanceof AbstractBoat&&e.entityTags().contains("swell-test"))
                        return new double[]{mc.overworld().getGameTime(),e.getX(),e.getY(),e.getZ(),
                                OceanSwellWorld.serverHeight(mc.overworld(),e.getX(),e.getZ(),mc.overworld().getGameTime())};
                    return new double[0];
                });
                if(a.length>0){min=Math.min(min,a[2]);max=Math.max(max,a[2]);peak=Math.max(peak,a[4]);
                    samples.append(String.format(Locale.ROOT,"%.0f,%.4f,%.4f,%.4f,%.4f%n",a[0],a[1],a[2],a[3],a[4]));}
            }
            try{Files.writeString(root.resolve("boat.csv"),samples);}catch(Exception e){throw new RuntimeException(e);}
            System.out.println("SWELL boat min="+min+" max="+max+" wavePeak="+peak);
            if(max-min<0.12||max>66.2||min<61.8)throw new IllegalStateException("boat heave outside range");
            int before=OceanSwellAnimation.shoreSplashes();
            int bx=1493,bz=-7059;
            server.runCommand("tp @a "+bx+" 78 "+bz+" 0 55");
            client.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getX()-bx)<2&&mc.level.hasChunk(bx>>4,bz>>4),2200);
            client.waitTicks(220);
            System.out.println("SWELL coast renderedQuads="+OceanSwellAnimation.renderedQuads()+" new shore splashes="+(OceanSwellAnimation.shoreSplashes()-before));
            if(OceanSwellAnimation.shoreSplashes()<=before) throw new IllegalStateException("No crest hit a bank");
            shot(client,root,"coast");
            System.out.println("ALPHA PASS swell");
        }
    }
    static double maximum(int x,int z,long time){
        double max=0;
        for(int i=-20;i<=20;i+=2)for(int j=-20;j<=20;j+=2)for(int t=0;t<120;t+=8)
            max=Math.max(max,OceanSwellAnimation.height(x+i,z+j,time+t));
        return max;
    }
    static void shot(ClientGameTestContext client,Path root,String name){
        client.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{
            try(image){image.writeToFile(root.resolve(name+".png"));}catch(Exception e){throw new RuntimeException(e);}
        }));
        client.waitTicks(15);
    }
}