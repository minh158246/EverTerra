package everterra.alpha;

import com.everterra.next.mining.Artemis100ArrowHoming;
import com.everterra.next.mining.Moonhunter96;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.nio.file.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Screenshot;

/** Real client right-click draw/release, native entity collision and ammo audit. */
public final class AlphaClientTest implements FabricClientGameTest {
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    static void equipment(TestServerContext s,boolean artemis){
        s.computeOnServer(sv->{
            var l=sv.overworld();var p=l.players().getFirst();
            p.teleportTo(l,.5,280,-12.5,Set.of(),0,0,false);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(artemis?Moonhunter96.BOW:Items.BOW));
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.ARROW,16));return true;
        });
    }
    static UUID enemy(TestServerContext s,double x,double z){
        return s.computeOnServer(sv->{
            var l=sv.overworld();var e=EntityTypes.HUSK.create(l,EntitySpawnReason.TRIGGERED);
            e.setNoAi(true);e.setPos(x,280,z);e.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);e.setHealth(300);l.addFreshEntity(e);return e.getUUID();
        });
    }
    static void discard(TestServerContext s,UUID id){s.computeOnServer(sv->{var e=sv.overworld().getEntity(id);if(e!=null)e.discard();return true;});}
    static float hp(TestServerContext s,UUID id){return s.computeOnServer(sv->{var e=sv.overworld().getEntity(id);return e instanceof LivingEntity a?a.getHealth():0f;});}
    static int ammo(TestServerContext s){return s.computeOnServer(sv->sv.overworld().players().getFirst().getOffhandItem().getCount());}
    static void draw(ClientGameTestContext c){c.runOnClient(mc->{mc.player.setYRot(0);mc.player.setXRot(0);});c.waitTicks(3);c.getInput().holdKeyFor(o->o.keyUse,22);}
    static void screenshot(ClientGameTestContext c,Path file){
        try{Files.createDirectories(file.getParent());}catch(Exception e){throw new RuntimeException(e);}
        var done=new CompletableFuture<Void>();
        c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(file);done.complete(null);}catch(Exception e){done.completeExceptionally(e);}}));
        c.waitFor(mc->done.isDone(),240);done.join();
    }
    static void filmShot(ClientGameTestContext c,TestServerContext s,UUID target,Path dir){
        c.runOnClient(mc->{mc.player.setYRot(0);mc.player.setXRot(0);});
        c.waitTicks(3);
        c.getInput().holdKey(o->o.keyUse);
        try{c.waitTicks(22);screenshot(c,dir.resolve("frame-0000-draw.png"));s.computeOnServer(sv->{var e=sv.overworld().getEntity(target);if(e!=null)e.setDeltaMovement(new Vec3(.16,0,0));return true;});}
        finally{c.getInput().releaseKey(o->o.keyUse);}
        screenshot(c,dir.resolve("frame-0001-release.png"));
    }
    public void runTest(ClientGameTestContext c){
        Path film=c.computeOnClient(mc->mc.gameDirectory.toPath()).resolve("artemis100-homing-film");
        var flat=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
        c.runOnClient(mc->{mc.options.renderDistance().set(6);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);mc.options.fov().set(68);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
        try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(w->{w.setName("Artemis100 Homing Test");w.setSeed("42");w.setGameMode(SelectedGameMode.CREATIVE);w.setAllowCommands(true);w.setWorldType(w.getNormalPresetList().stream().filter(e->e.preset().is(flat)).findFirst().orElseThrow());}).create()){
            var s=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);
            s.runCommand("gamerule minecraft:spawn_mobs false");s.runCommand("time set 1000");s.runCommand("gamerule minecraft:advance_time false");
            s.runCommand("tp @p 0.5 280 -12.5 0 0");c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getY()-280)<2&&mc.level.hasChunk(0,-1),1200);
            c.waitTicks(15);s.runCommand("fill -20 279 -25 20 279 40 minecraft:polished_deepslate");c.waitTicks(15);
            s.runCommand("gamemode survival @p");equipment(s,true);c.waitTicks(8);
            UUID moving=enemy(s,6.5,13.5);c.waitTicks(5);
            long releases=Artemis100ArrowHoming.eventCount(0),locks=Artemis100ArrowHoming.eventCount(1),steers=Artemis100ArrowHoming.eventCount(2);
            filmShot(c,s,moving,film.resolve("first-person"));
            for(int i=0;i<14;i++){
                s.computeOnServer(sv->{var e=sv.overworld().getEntity(moving);if(e!=null&&hpSafe(e)>280)e.setDeltaMovement(new Vec3(.13,0,0));return true;});
                c.waitTicks(1);if(i<6)screenshot(c,film.resolve("first-person").resolve(String.format("frame-%04d-flight.png",i+2)));
            }
            c.waitTicks(10);
            check(Artemis100ArrowHoming.eventCount(0)==releases+1,"Actual Artemis native release must initiate tracking once");
            check(Artemis100ArrowHoming.eventCount(1)>locks,"Off-axis enemy not acquired");
            check(Artemis100ArrowHoming.eventCount(2)>steers+1,"Arrow did not turn across multiple real ticks");
            check(hp(s,moving)<300,"Off-axis moving enemy did not take native arrow impact");
            check(ammo(s)==15,"Actual shot did not consume exactly one ammunition");
            System.out.println("ARTEMIS100 OFF-AXIS MOVING NATIVE PASS damage="+(300-hp(s,moving))+" turns="+(Artemis100ArrowHoming.eventCount(2)-steers));
            discard(s,moving);c.waitTicks(5);
            // Second actual shot for a broadside, real-world view of the curved trace.
            equipment(s,true);UUID side=enemy(s,8.5,14.5);c.waitTicks(6);
            c.runOnClient(mc->{
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                mc.options.fov().set(65);
            });c.waitTicks(5);
            filmShot(c,s,side,film.resolve("side"));
            for(int i=0;i<10;i++){
                s.computeOnServer(sv->{var e=sv.overworld().getEntity(side);if(e!=null&&hpSafe(e)>280)e.setDeltaMovement(new Vec3(.10,0,0));return true;});
                c.waitTicks(1);if(i<8)screenshot(c,film.resolve("side").resolve(String.format("frame-%04d-flight.png",i+2)));
            }
            c.runOnClient(mc->{mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);mc.options.fov().set(68);});c.waitTicks(10);
            check(hp(s,side)<300,"Side capture native arrow missed off-axis enemy");
            discard(s,side);c.waitTicks(5);
            // Target is blocked by an actual solid wall spanning the entire aim cone.
            equipment(s,true);s.runCommand("fill -15 280 0 15 286 0 minecraft:stone");UUID blocked=enemy(s,6.5,13.5);c.waitTicks(6);
            locks=Artemis100ArrowHoming.eventCount(1);steers=Artemis100ArrowHoming.eventCount(2);draw(c);c.waitTicks(22);
            check(Artemis100ArrowHoming.eventCount(1)==locks,"Through-wall target acquired");
            check(Artemis100ArrowHoming.eventCount(2)==steers,"Through-wall target redirected arrow");
            check(hp(s,blocked)==300,"Through-wall target damaged");
            check(ammo(s)==15,"Wall shot ammunition changed");
            System.out.println("ARTEMIS100 WALL NO-LOCK NATIVE PASS");
            discard(s,blocked);s.runCommand("fill -15 280 0 15 286 0 minecraft:air");
            // Passive creature within forward cone must not attract a native arrow.
            equipment(s,true);UUID animal=s.computeOnServer(sv->{var l=sv.overworld();var a=EntityTypes.COW.create(l,EntitySpawnReason.TRIGGERED);a.setNoAi(true);a.setPos(5.5,280,12.5);l.addFreshEntity(a);return a.getUUID();});c.waitTicks(6);
            locks=Artemis100ArrowHoming.eventCount(1);float h=hp(s,animal);draw(c);c.waitTicks(22);
            check(Artemis100ArrowHoming.eventCount(1)==locks&&hp(s,animal)==h,"Passive creature attracted arrow");
            System.out.println("ARTEMIS100 PASSIVE EXCLUSION NATIVE PASS");discard(s,animal);
            // Native vanilla BowItem should not call normal Artemis entry point.
            equipment(s,false);UUID vanilla=enemy(s,6.5,13.5);c.waitTicks(6);
            releases=Artemis100ArrowHoming.eventCount(0);locks=Artemis100ArrowHoming.eventCount(1);
            draw(c);c.waitTicks(22);
            check(Artemis100ArrowHoming.eventCount(0)==releases&&Artemis100ArrowHoming.eventCount(1)==locks,"Vanilla bow incorrectly enabled homing");
            check(hp(s,vanilla)==300&&ammo(s)==15,"Vanilla shot unexpectedly curved or used wrong ammo");
            System.out.println("ARTEMIS100 VANILLA UNCHANGED NATIVE PASS");discard(s,vanilla);
            System.out.println("ALPHA PASS");
        }
    }
    static float hpSafe(Entity e){return e instanceof LivingEntity a?a.getHealth():0;}
}


