package everterra.alpha;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.level.material.FogType;
import com.everterra.next.client.OceanWhirlpoolAnimation;
import com.everterra.next.worldgen.geography.water.WaterClock;
import com.everterra.next.worldgen.geography.water.WaterClockWorld;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

public final class AlphaClientTest implements FabricClientGameTest {
    private static final Pattern SITE = Pattern.compile("Whirlpool at \\[(-?\\d+) (-?\\d+) (-?\\d+)\\]");
    public void runTest(ClientGameTestContext client) {
        try {
            var root = client.computeOnClient(mc -> mc.gameDirectory.toPath());
            var preset = ResourceKey.create(Registries.WORLD_PRESET, Identifier.parse("everterra_next:terrain_survey"));
            String seed = "-4248324556238751128";
            boolean film = Boolean.getBoolean("everterra.whirlpool.film");
            client.runOnClient(mc -> {
                mc.options.renderDistance().set(7);
                mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
                mc.options.particles().set(ParticleStatus.MINIMAL);
                mc.options.simulationDistance().set(5);
                mc.options.enableVsync().set(false);
                mc.options.framerateLimit().set(60);
            });
            TestWorldSave save;
            WaterClock beforeClose;
            try (var world = client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
                settings.setName("EverTerra Whirlpool Locate Test");
                settings.setSeed(seed);
                settings.setGameMode(SelectedGameMode.CREATIVE);
                settings.setAllowCommands(true);
                settings.setWorldType(settings.getNormalPresetList().stream()
                        .filter(entry -> entry.preset().is(preset)).findFirst().orElseThrow());
            }).create()) {
                var server = world.getServer();
                var result = new AtomicReference<String>();
                server.computeOnServer(mc -> {
                    if (mc.overworld().getSeed() != Long.parseLong(seed))
                        throw new IllegalStateException("wrong seed");
                    System.out.println("WHIRLPOOL_TEST seed="+seed+" origin=(0,0)");
                    var feedback = new CommandSource() {
                        @Override public void sendSystemMessage(Component message) {
                            String text = message.getString();
                            System.out.println("WHIRLPOOL_TEST command: "+text);
                            if (!text.startsWith("Searching for")) result.set(text);
                        }
                        @Override public boolean acceptsSuccess() { return true; }
                        @Override public boolean acceptsFailure() { return true; }
                        @Override public boolean shouldInformAdmins() { return false; }
                    };
                    mc.getCommands().performPrefixedCommand(mc.createCommandSourceStack().withSource(feedback)
                            .withPosition(new Vec3(0,100,0)), "everterra currents locate whirlpool");
                    return true;
                });
                client.waitFor(mc -> result.get() != null, 24000);
                Files.writeString(root.resolve("whirlpool-result.txt"), "seed="+seed+"\norigin=(0,0)\n"+result.get()+"\n");
                var match = SITE.matcher(result.get());
                if (!match.find()) {
                    throw new IllegalStateException("WHIRLPOOL_TEST result: "+result.get());
                }
                int x=Integer.parseInt(match.group(1)), y=Integer.parseInt(match.group(2)), z=Integer.parseInt(match.group(3));
                System.out.println("WHIRLPOOL_TEST PASS verified command and live columns at "+x+" "+y+" "+z);
                server.runCommand("gamemode spectator @a");
                server.runCommand("weather clear 1000000");
                server.runCommand("time set 4500");
                server.runCommand("tp @a "+(x+0.5)+" "+(y+36)+" "+(z+0.5)+" 0 90");
                client.waitFor(mc -> mc.player != null && Math.abs(mc.player.getX()-x)<2
                        && Math.abs(mc.player.getZ()-z)<2 && mc.level.hasChunk(x>>4,z>>4), 2400);
                long loaded = client.computeOnClient(mc -> mc.level.getGameTime());
                client.waitFor(mc -> OceanWhirlpoolAnimation.at(x+0.5,z+0.5,0) != null, 900);
                System.out.println("VORTEX first delivery ticks after center chunk="+
                        (client.computeOnClient(mc -> mc.level.getGameTime())-loaded));
                client.waitTicks(125);
                var front = client.computeOnClient(mc -> OceanWhirlpoolAnimation.at(x+0.5,z+0.5,0));
                System.out.println("VORTEX SITE "+front);
                shot(client,root,"top");
                if(front==null || front.depth() < 7 || x!=2816 || z!=-2351)
                    throw new IllegalStateException("Strong vortex missing with minimal particles");
                server.runCommand("execute as @a at @s run everterra currents whirlpool power 95");
                client.waitFor(mc -> {
                    var a=OceanWhirlpoolAnimation.at(x+0.5,z+0.5,0);
                    return a!=null && Math.abs(a.strength()-0.95)<0.001;
                }, 240);
                System.out.println("VORTEX POWER early set 95% synced");
                server.runCommand("execute as @a at @s run everterra currents whirlpool power reset");
                client.waitFor(mc -> front.equals(OceanWhirlpoolAnimation.at(x+0.5,z+0.5,0)), 240);
                System.out.println("VORTEX POWER early reset matched original profile");
                client.runOnClient(mc -> mc.options.particles().set(ParticleStatus.ALL));
                client.waitTicks(125);
                int r=front.radius();
                server.runCommand("tp @a "+(x+0.5)+" "+(y+0.75*r)+" "+(z+0.5-r*1.24)+" 0 34");
                client.waitTicks(28);
                shot(client,root,"overlook");
                server.runCommand("tp @a "+(x+0.5)+" "+(y+0.28*r)+" "+(z+0.5-r*0.72)+" 0 36");
                client.waitTicks(25);
                shot(client,root,"low");
                double underY = y + 8.0/9 - front.depth() - front.reach()*0.45;
                server.runCommand("tp @a "+(x+0.5)+" "+underY+" "+(z+0.5-r*0.47)+" 0 -8");
                client.waitTicks(55);
                shot(client,root,"deep-natural");
                server.runCommand("effect give @a minecraft:night_vision 20 0 true");
                client.waitTicks(25);
                shot(client,root,"deep-clear");
                server.runCommand("effect clear @a minecraft:night_vision");
                server.runCommand("tp @a "+(x+0.5)+" "+(y+0.28*r)+" "+(z+0.5-r*0.72)+" 0 36");
                client.waitTicks(12);
                server.runCommand("execute as @a at @s run everterra currents");
                var data = trackPair(client,server,root,x,z,r,film,false);
                server.runCommand("tp @a "+(x+0.5)+" "+(y-1.0)+" "+(z+0.5)+" 0 -13");
                client.waitTicks(15);
                shot(client,root,"eye");
                if(client.computeOnClient(mc -> mc.gameRenderer.mainCamera().getFluidInCamera()) != FogType.NONE)
                    throw new IllegalStateException("Water fog above funnel");
                server.runCommand("tp @a "+(x+0.5)+" 51 "+(z+0.5)+" 0 -13");
                client.waitTicks(15);
                if(client.computeOnClient(mc -> mc.gameRenderer.mainCamera().getFluidInCamera()) != FogType.WATER)
                    throw new IllegalStateException("Missing water below funnel");
                server.runCommand("effect give @a minecraft:water_breathing 90");
                server.runCommand("gamemode survival @a");
                server.runCommand("tp @a "+(x+0.5+r*0.25)+" 60 "+(z+0.5)+" 0 0");
                var swim = new StringBuilder("tick,x,y,z,wet\n");
                for(int i=0;i<48;i++){
                    client.waitTicks(4);
                    swim.append(client.computeOnClient(mc -> {
                        var e=mc.player;
                        return mc.level.getGameTime()+","+e.getX()+","+e.getY()+","+e.getZ()+","+e.isInWater()+"\n";
                    }).toString());
                }
                Files.writeString(root.resolve("swimmer.csv"),swim);
                verify(data, "Boat", x + 0.5, z + 0.5);
                verify(data, "ItemEntity", x + 0.5, z + 0.5);
                verify(swim, "Player", x + 0.5, z + 0.5);
                server.runCommand("gamemode spectator @a");
                server.runCommand("effect clear @a");
                server.runCommand("tp @a 3744.5 82 3722.5 0 44");
                client.waitTicks(290);
                client.waitFor(mc -> OceanWhirlpoolAnimation.at(3744.5,3744.5,0) != null, 900);
                var weak = client.computeOnClient(mc -> OceanWhirlpoolAnimation.at(3744.5,3744.5,0));
                System.out.println("VORTEX WEAK "+weak);
                if(weak.depth() >= 2 || weak.spin()==front.spin() || weak.strength() >= front.strength()
                        || client.computeOnClient(mc -> OceanWhirlpoolAnimation.at(x+0.5,z+0.5,0)!=null))
                    throw new IllegalStateException("Weak profile or unloading failed");
                client.waitTicks(60);
                shot(client,root,"weak");
                server.runCommand("summon minecraft:item "+(3744.5-weak.radius()*0.38)
                        +" 63 3744.5 {Tags:[\"weaktest\"],Item:{id:\"minecraft:diamond\",count:1}}");
                var weakTrack = new StringBuilder("tick,x,y,z,wet\n");
                for (int i = 0; i < 83; i++) {
                    client.waitTicks(4);
                    weakTrack.append(server.computeOnServer(mc -> {
                        for (var e : mc.overworld().getAllEntities()) {
                            if (e.entityTags().contains("weaktest")) {
                                return mc.overworld().getGameTime()+","+e.getX()+","+e.getY()+","+e.getZ()+","+e.isInWater()+"\n";
                            }
                        }
                        throw new IllegalStateException("Missing weak-site diamond");
                    }).toString());
                    if (i == 26) shot(client,root,"weak-motion");
                }
                Files.writeString(root.resolve("weak-track.csv"),weakTrack);
                double floor = weakTrack.toString().lines().skip(1)
                        .mapToDouble(line -> Double.parseDouble(line.split(",")[2])).min().orElseThrow();
                System.out.println("VORTEX weak diamond minY="+floor);
                if (floor < 57 || floor > 62.6) throw new IllegalStateException("Weak vortex descent out of range");
                var clear = server.computeOnServer(mc -> WaterClockWorld.sample(mc.overworld()));
                server.runCommand("weather rain 100000");
                client.waitTicks(240);
                var rain = server.computeOnServer(mc -> WaterClockWorld.sample(mc.overworld()));
                server.runCommand("weather thunder 100000");
                client.waitTicks(260);
                var thunder = server.computeOnServer(mc -> WaterClockWorld.sample(mc.overworld()));
                var remote = client.computeOnClient(mc -> WaterClockWorld.sample(mc.level));
                boolean away = server.computeOnServer(mc -> !mc.overworld().hasChunk(x >> 4, z >> 4));
                System.out.println("VORTEX away="+away+" clear="+clear+" rain="+rain+" thunder="+thunder+" client="+remote);
                if (!away || clear.energy()>0.01 || rain.energy()<0.25 || rain.energy()>0.40 || thunder.energy()<0.86
                        || Math.abs(thunder.energy()-remote.energy())>0.04 || remote.integral()<100)
                    throw new IllegalStateException("Wrong storm response or clock sync away from the vortex");
                server.runCommand("tp @a 2816.5 70.68 -2372.82 0 36");
                client.waitFor(mc -> OceanWhirlpoolAnimation.at(2816.5,-2350.5,0) != null, 900);
                var arrival = client.computeOnClient(mc -> WaterClockWorld.sample(mc.level));
                System.out.println("VORTEX storm on arrival "+arrival);
                if (arrival.energy()<0.86 || arrival.spinTicks()<thunder.spinTicks()-20)
                    throw new IllegalStateException("Clock reset on arrival");
                client.waitTicks(100);
                if (!front.equals(client.computeOnClient(mc -> OceanWhirlpoolAnimation.at(2816.5,-2350.5,0))))
                    throw new IllegalStateException("Profile changed on chunk reload");
                shot(client,root,"revisit");
                if (film) {
                    server.runCommand("effect give @a minecraft:night_vision 90 0 true");
                    client.waitTicks(8);
                    shot(client,root,"storm-lit");
                }
                server.runCommand("execute as @a at @s run everterra currents");
                var stormTrack = trackPair(client,server,root,x,z,r,film,true);
                System.out.println("VORTEX storm motion");
                verify(stormTrack, "Boat", x+0.5,z+0.5);
                verify(stormTrack, "ItemEntity", x+0.5,z+0.5);
                server.runCommand("execute as @a at @s run everterra currents whirlpool power 95");
                client.waitFor(mc -> {
                    var a=OceanWhirlpoolAnimation.at(2816.5,-2350.5,0);
                    return a!=null && Math.abs(a.strength()-0.95)<0.001;
                }, 240);
                System.out.println("VORTEX POWER command synced 95%");
                beforeClose = server.computeOnServer(mc -> WaterClockWorld.sample(mc.overworld()));
                save = world.getWorldSave();
                System.out.println("VORTEX before close "+beforeClose);
            }
            try (var reopened = save.open()) {
                var server = reopened.getServer();
                var afterOpen = server.computeOnServer(mc -> WaterClockWorld.sample(mc.overworld()));
                System.out.println("VORTEX after reopen "+afterOpen);
                if (afterOpen.integral()<beforeClose.integral()-1 || afterOpen.energy()<0.80)
                    throw new IllegalStateException("Lost water clock after save");
                client.waitFor(mc -> {
                    var a=OceanWhirlpoolAnimation.at(2816.5,-2350.5,0);
                    return a!=null && Math.abs(a.strength()-0.95)<0.001;
                }, 900);
                System.out.println("VORTEX POWER persisted 95% after reopen");
                server.runCommand("execute as @a at @s run everterra currents whirlpool power reset");
                client.waitFor(mc -> {
                    var a=OceanWhirlpoolAnimation.at(2816.5,-2350.5,0);
                    return a!=null && Math.abs(a.strength()-0.75553137)<0.001;
                }, 240);
                System.out.println("VORTEX POWER reset to seed");
                server.runCommand("weather clear 100000");
                client.waitTicks(140);
                var easing = server.computeOnServer(mc -> WaterClockWorld.sample(mc.overworld()));
                client.waitTicks(500);
                var calm = server.computeOnServer(mc -> WaterClockWorld.sample(mc.overworld()));
                System.out.println("VORTEX easing="+easing+" calm="+calm);
                if (easing.energy()<0.10 || easing.energy()>0.90 || calm.energy()>0.06)
                    throw new IllegalStateException("Storm failed to recede gradually");
                System.out.println("ALPHA PASS whirlpool");
            }
        } catch(Exception e) { throw new IllegalStateException("WHIRLPOOL_TEST failure", e); }
    }
    private static StringBuilder trackPair(ClientGameTestContext client, TestServerContext server, Path root,
                                           int x, int z, int r, boolean film, boolean storm) throws Exception {
        var tag = storm ? "stormtest" : "vtest";
        var path = storm ? root.resolve("storm") : root;
        if (film) Files.createDirectories(path.resolve("frames"));
        server.runCommand("summon minecraft:oak_boat "+(x+0.5+r*0.38)+" 63 "+(z+0.5)+" {Tags:[\""+tag+"\"]}");
        server.runCommand("summon minecraft:item "+(x+0.5-r*0.38)+" 63 "+(z+0.5)+" {Tags:[\""+tag+"\"],Item:{id:\"minecraft:diamond\",count:1}}");
        var data = new StringBuilder("tick,type,x,y,z,water\n");
        var timeline = new StringBuilder("frame,tick\n");
        long start = server.computeOnServer(mc -> mc.overworld().getGameTime());
        for (int i=0; i<400; i++) {
            if (film) shot(client,path,"frames/%04d".formatted(i));
            else client.waitTicks(3);
            long elapsed = server.computeOnServer(mc -> {
                var level = mc.overworld();
                long tick = level.getGameTime();
                for (var entity : level.getAllEntities()) if (entity.entityTags().contains(tag)) {
                    data.append(tick+","+entity.getClass().getSimpleName()+","+entity.getX()+","+entity.getY()
                            +","+entity.getZ()+","+entity.isInWater()+"\n");
                }
                return tick - start;
            });
            timeline.append(i+","+elapsed+"\n");
            if (!film && (i==17 || i==34)) shot(client,root,(storm ? "storm-motion" : "motion")+i);
            if (elapsed>=330) break;
        }
        if (film || !storm) Files.writeString(path.resolve("timeline.csv"),timeline);
        Files.writeString(root.resolve(storm ? "storm-track.csv" : "tracks.csv"),data);
        return data;
    }

    private static void verify(StringBuilder csv, String type, double cx, double cz) {
        double previous = Double.NaN, angle = 0, minY = 99, start = -1, nearest = 100;
        int wet = 0;
        for (String row : csv.toString().split("\n")) {
            if (row.startsWith("tick")) continue;
            String[] fields = row.split(",");
            int n = fields.length - 4;
            if (n == 2 && !fields[1].equals(type)) continue;
            double x = Double.parseDouble(fields[n]) - cx;
            double z = Double.parseDouble(fields[n+2]) - cz;
            minY = Math.min(minY, Double.parseDouble(fields[n+1]));
            double r = Math.hypot(x,z);
            if (start < 0) start = r;
            nearest = Math.min(nearest, r);
            double a = Math.atan2(z,x);
            if (Double.isFinite(previous)) angle += Math.IEEEremainder(a - previous, Math.TAU);
            previous = a;
            if (Boolean.parseBoolean(fields[n+3])) wet++;
        }
        System.out.printf(java.util.Locale.ROOT, "VORTEX %s start=%.2f nearest=%.2f minY=%.2f degrees=%.1f wet=%d%n",
                type, start, nearest, minY, Math.toDegrees(angle), wet);
        if (wet < 8 || nearest > start * 0.84 || angle > -0.55 || minY > 55 || minY < 43)
            throw new IllegalStateException(type + " failed immersion, descent, rotation or inward drift");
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


