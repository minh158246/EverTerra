package everterra.alpha;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.Vec3;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

public final class AlphaClientTest implements FabricClientGameTest {
    private static final Pattern POS = Pattern.compile("\\[(-?\\d+),? (~|-?\\d+),? (-?\\d+)\\]");
    public void runTest(ClientGameTestContext client) {
        String profile = System.getProperty("everterra.alpha.profile");
        boolean baseline = profile.equals("basin-baseline");
        String name = profile.equals("basin") ? "everterra" : "terrain_survey";
        String seed = System.getProperty("everterra.basin.seed", "-4248324556238751128");
        int originX = Integer.getInteger("everterra.basin.originX", -203);
        int originZ = Integer.getInteger("everterra.basin.originZ", -6803);
        var preset = ResourceKey.create(Registries.WORLD_PRESET, Identifier.parse("everterra_next:"+name));
        var root = client.computeOnClient(mc -> mc.gameDirectory.toPath());
        client.runOnClient(mc -> {
            mc.options.renderDistance().set(5);
            mc.options.simulationDistance().set(5);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(45);
        });
        try (var world = client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
            settings.setName("EverTerra Basin Test");
            settings.setSeed(seed);
            settings.setGameMode(SelectedGameMode.CREATIVE);
            settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream()
                    .filter(entry -> entry.preset().is(preset)).findFirst().orElseThrow());
        }).create()) {
            var server = world.getServer();
            server.runCommand("gamemode spectator @a");
            server.runCommand("weather clear 100000");
            server.runCommand("time set 6000");
            server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            boolean pass = true;
            System.out.println("BASIN profile="+profile+" seed="+seed+" origin="+originX+","+originZ);
            for (String kind : new String[]{"ocean","beach","deep_ocean"}) {
                String msg = command(server, new Vec3(originX,91,originZ), "locate biome minecraft:"+kind);
                var match = POS.matcher(msg);
                if (!match.find()) { pass = false; continue; }
                int x=Integer.parseInt(match.group(1)), z=Integer.parseInt(match.group(3));
                int targetY=match.group(2).equals("~") ? 91 : Integer.parseInt(match.group(2));
                server.runCommand("tp @a "+x+" "+targetY+" "+z+" 0 30");
                client.waitFor(mc -> mc.level != null && mc.player != null && Math.abs(mc.player.getX()-x)<2
                        && Math.abs(mc.player.getZ()-z)<2 && mc.level.hasChunk(x>>4,z>>4), 1500);
                client.waitTicks(170);
                pass &= server.computeOnServer(mc -> check(mc.overworld(), x,targetY,z,kind));
                shot(client,root,kind);
                if ("deep_ocean".equals(kind)) {
                    int floor = server.computeOnServer(mc -> mc.overworld().getSeaLevel() - depth(mc.overworld(),x,z));
                    server.runCommand("tp @a "+x+" "+(floor+13)+" "+z+" 15 26");
                    client.waitTicks(25);
                    shot(client,root,"seabed");
                }
            }
            if (!pass && !baseline) throw new IllegalStateException("BASIN wrong water columns");
            System.out.println("ALPHA PASS "+profile+" matches="+pass);
        }
    }

    private static String command(TestServerContext server, Vec3 origin, String input) {
        return server.computeOnServer(mc -> {
            var output = new StringBuilder();
            var feedback = new CommandSource() {
                public void sendSystemMessage(Component message) { output.append(message.getString()); }
                public boolean acceptsSuccess() { return true; }
                public boolean acceptsFailure() { return true; }
                public boolean shouldInformAdmins() { return false; }
            };
            long start = System.nanoTime();
            mc.getCommands().performPrefixedCommand(mc.createCommandSourceStack().withSource(feedback).withPosition(origin),input);
            System.out.println("BASIN "+input+" => "+output+" ms="+(System.nanoTime()-start)/1_000_000);
            return output.toString();
        });
    }

    private static boolean check(ServerLevel level,int x,int targetY,int z,String kind) {
        int sea = level.getSeaLevel();
        int depth = depth(level, x,z);
        int water=0, land=0, min=999, max=-999, samples=0;
        for(int dz=-48;dz<=48;dz+=4) for(int dx=-48;dx<=48;dx+=4) {
            if (!level.hasChunk((x+dx)>>4,(z+dz)>>4)) continue;
            int d=depth(level,x+dx,z+dz);
            min=Math.min(min,d); max=Math.max(max,d);
            if (d>=2) water++;
            if (d<=0) land++;
            samples++;
        }
        var pos=new BlockPos(x,sea-1,z);
        var biome=level.getBiome(pos).unwrapKey().orElseThrow().identifier();
        var destination = new BlockPos(x,targetY,z);
        var clickedBiome = level.getBiome(destination).unwrapKey().orElseThrow().identifier();
        boolean headroom = level.getBlockState(destination).isAir() && level.getBlockState(destination.above()).isAir();
        System.out.println("BASIN "+kind+" x="+x+" y="+targetY+" z="+z+" actualBiome="+biome
                +" clickedBiome="+clickedBiome+" headroom="+headroom+" waterDepth="+depth
                +" depthRange="+min+".."+max+" wet="+water+" land="+land+" samples="+samples);
        return biome.equals(Identifier.withDefaultNamespace(kind)) && clickedBiome.equals(biome) && headroom && samples>=600 && switch(kind) {
            case "beach" -> depth<=3 && water>=5 && land>=5;
            case "deep_ocean" -> depth>=50 && water>=samples*0.85;
            default -> depth>=10 && water>=samples*0.60;
        };
    }
    private static int depth(ServerLevel level,int x,int z) {
        int sea=level.getSeaLevel(), count=0;
        var p=new BlockPos.MutableBlockPos(x,sea-1,z);
        for(int y=sea-1;y>level.getMinY() && level.getFluidState(p.setY(y)).is(FluidTags.WATER);y--) count++;
        return count;
    }
    private static void shot(ClientGameTestContext client,Path root,String name) {
        var written=new CompletableFuture<Void>();
        client.runOnClient(mc -> Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(root.resolve(name+".png"));
                written.complete(null);
            } catch(Exception e) { written.completeExceptionally(e); }
        }));
        client.waitFor(mc -> written.isDone(), 120);
        written.join();
    }
}
