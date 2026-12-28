package everterra.alpha;

import com.everterra.next.mining.*;
import com.everterra.next.client.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Native 26.3 gameplay and capture; one camera in actual client. */
public final class AlphaClientTest implements FabricClientGameTest {
    static void check(boolean b,String s){if(!b)throw new IllegalStateException(s);}
    static void shot(ClientGameTestContext c,Path path){
        try{Files.createDirectories(path.getParent());}catch(Exception e){throw new RuntimeException(e);}
        var f=new CompletableFuture<Void>();
        c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(path);f.complete(null);}catch(Exception ex){f.completeExceptionally(ex);}}));c.waitFor(mc->f.isDone(),240);f.join();
    }
    static void pos(TestServerContext s,double x,double y,double z,float yaw,float pitch){
        s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.teleportTo(l,x,y,z,Set.of(),yaw,pitch,false);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();return true;});
    }
    static void view(ClientGameTestContext c,CameraType camera,int fov,float pitch){c.runOnClient(mc->{mc.options.setCameraType(camera);mc.options.fov().set(fov);mc.player.setYRot(0);mc.player.setXRot(pitch);});c.waitTicks(6);}
    static int cameraStand(TestServerContext s,double x,double y,double z){
        return s.computeOnServer(sv->{var l=sv.overworld();var e=EntityTypes.ARMOR_STAND.create(l,EntitySpawnReason.TRIGGERED);e.setNoGravity(true);e.setInvisible(true);e.setPos(x,y,z);l.addFreshEntity(e);return e.getId();});
    }
    static void observer(ClientGameTestContext c,int id,float yaw,float pitch,int fov){
        c.waitFor(mc->mc.level.getEntity(id)!=null,240);
        c.runOnClient(mc->{var e=mc.level.getEntity(id);e.setYRot(yaw);e.setXRot(pitch);e.yRotO=yaw;e.xRotO=pitch;mc.setCameraEntity(e);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(fov);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});
        c.waitTicks(1);
    }
    static void restoreActor(ClientGameTestContext c){c.runOnClient(mc->{mc.setCameraEntity(mc.player);if(mc.gui.hud.isHidden())mc.gui.hud.toggle();});c.waitTicks(1);}
    static UUID husk(TestServerContext s,double x,double z){return s.computeOnServer(sv->{var l=sv.overworld();var zed=EntityTypes.HUSK.create(l,EntitySpawnReason.TRIGGERED);zed.setNoAi(true);zed.setPos(x,280,z);zed.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);zed.setHealth(300);l.addFreshEntity(zed);return zed.getUUID();});}
    static void discard(TestServerContext s,List<UUID> ids){s.computeOnServer(sv->{var l=sv.overworld();for(var id:ids){var e=l.getEntity(id);if(e!=null)e.discard();}return true;});}
    static int focus(TestServerContext s){return s.computeOnServer(sv->Artemis98Passive.focus(sv.overworld().players().getFirst()));}
    static long tick(TestServerContext s){return s.computeOnServer(sv->sv.overworld().getGameTime());}
    static void film(ClientGameTestContext c,TestServerContext s,Path root,String stage,int ticks,int step){
        long born=tick(s);int idx=0;
        for(int i=0;i<=ticks;i+=step){
            for(int n=0;n<150&&tick(s)<born+i;n++)c.waitTicks(1);
            shot(c,root.resolve(stage).resolve(String.format("frame-%04d.png",idx++)));
        }
    }
    static void draw(ClientGameTestContext c,TestServerContext s,Path root,String stage,boolean film){
        int th=s.computeOnServer(sv->(int)Math.ceil(20/Artemis98Passive.drawFactor(sv.overworld().players().getFirst())));
        if(film){c.getInput().holdKey(o->o.keyUse);try{film(c,s,root,stage+"-draw",th+2,2);}finally{c.getInput().releaseKey(o->o.keyUse);}film(c,s,root,stage+"-impact",18,3);}
        else{c.getInput().holdKeyFor(o->o.keyUse,th+1);c.waitTicks(24);}
    }
    static void castZ(ClientGameTestContext c,TestServerContext s,Path root,boolean full,boolean input){
        castZ(c,s,root,full,input,full?"z-full":"z-normal",false);
    }
    static void castZ(ClientGameTestContext c,TestServerContext s,Path root,boolean full,boolean input,String stage,boolean third){
        var victims=List.of(husk(s,.5,13.5),husk(s,-1.25,14.25),husk(s,2.35,14.65));c.waitTicks(5);
        long burst=Artemis98CrescentHunt.eventCount(2),shot=Artemis98CrescentHunt.eventCount(3),hit=Artemis98CrescentHunt.eventCount(4);
        long poseFrames=Artemis100PursuitVisual.frames(2),impactFrames=Artemis98CrescentHuntVisual.frames(3),tp=Moonhunter98Visual.zThirdPersonFrames();
        long nativePrimary=Artemis105AimPose.nativeFrames(4);
        if(input){int focusBefore=focus(s);c.runOnClient(mc->ClientPlayNetworking.send(new Artemis98Skills.Input(0)));c.waitTicks(5);if(focusBefore>=5)check(focus(s)==0,"Full Moon Focus not consumed");check(s.computeOnServer(sv->Artemis98Skills.cooldown(sv.overworld().players().getFirst(),0))>0,"No root cooldown");}
        else check(s.computeOnServer(sv->Artemis98CrescentHunt.cast(sv.overworld().players().getFirst(),full)),"Z rejected");
        check(Artemis98CrescentHunt.eventCount(3)==shot,"Z launched before nock and draw");
        film(c,s,root,stage,62,2);
        check(Artemis98CrescentHunt.eventCount(2)-burst==1,"Z must make exactly one collision bloom");
        check(Artemis98CrescentHunt.eventCount(3)-shot==1,"Z must launch one native arrow, never branches");
        check(Artemis98CrescentHunt.eventCount(4)-hit>=2,"Z direct and nearby impact did not damage at least two hostiles");
        double[] health=s.computeOnServer(sv->{double[] result=new double[victims.size()];for(int i=0;i<victims.size();i++){
            var e=sv.overworld().getEntity(victims.get(i));result[i]=e instanceof LivingEntity t?t.getHealth():0;
        }return result;});
        double sum=0;for(double hp:health)sum+=300-hp;
        check(health[0]<285,"Z direct hit did not deliver concentrated energy");
        check(sum<=7*3.6*(full?1.35:1)*1.12+.10,"Z exceeded aggregate damage cap: "+sum);
        check(Artemis98CrescentHuntVisual.frames(3)>impactFrames,"Z collision bloom not rendered");
        if(Boolean.getBoolean("everterra.artemis102")){check(third?Moonhunter98Visual.zThirdPersonFrames()>tp:Artemis100PursuitVisual.frames(2)>poseFrames,"Z unique item/arm animation missing");if(!third)check(Artemis105AimPose.nativeFrames(4)>nativePrimary,"Z native item submission missing");}
        discard(s,victims);c.waitTicks(12);System.out.println("ALPHA ARTEMIS Z "+full+" PASS ONE_SHOT one_bloom damage="+sum);
    }
    static void castX(ClientGameTestContext c,TestServerContext s,Path root,boolean full){
        castX(c,s,root,full,full?"x-full":"x-normal",false,-1);
    }
    static void castX(ClientGameTestContext c,TestServerContext s,Path root,boolean full,String stage,boolean input,int viewMode){
        var victims=List.of(husk(s,8.5,5.5),husk(s,9.5,8.5),husk(s,10.5,7.5));c.waitTicks(5);
        long launch=Artemis98PhantomHunt.count(1),turn=Artemis98PhantomHunt.count(2),hit=Artemis98PhantomHunt.count(3),cast=Artemis98PhantomHunt.count(0);
        long drawFrames=Artemis100PursuitVisual.frames(0),releaseFrames=Artemis100PursuitVisual.frames(1),fp=Artemis100PursuitVisual.frames(2),tp=Artemis100PursuitVisual.frames(3),modelBefore=Moonhunter98Visual.frames(3);
        long nativePrimary=Artemis105AimPose.nativeFrames(3);
        long born=tick(s);
        if(input){
            // Exact native client keybind packet pathway, with no test-only damage injection.
            c.runOnClient(mc->ClientPlayNetworking.send(new Artemis98Skills.Input(1)));
            c.waitFor(mc->Artemis98PhantomHunt.count(0)>cast,50);
            check(s.computeOnServer(sv->Artemis98Skills.cooldown(sv.overworld().players().getFirst(),1))>0,"X input did not apply cooldown");
        }else check(s.computeOnServer(sv->Artemis98PhantomHunt.cast(sv.overworld().players().getFirst(),full)),"X rejected");
        check(Artemis98PhantomHunt.count(1)==launch,"X fired before the draw phase");
        int idx=0,interval=full?20:26,total=full?7:5;
        boolean liveSeen=false;
        // Dense native frame sampling spans every repeated bow draw and release.
        // Outside that 0-17-tick beat, 4-tick sampling limits capture overhead.
        for(int wanted=0;wanted<=175;){
            for(int n=0;n<150&&tick(s)<born+wanted;n++)c.waitTicks(1);
            long age=tick(s)-born;
            if(age>180)break;
            if(s.computeOnServer(sv->Artemis98PhantomHunt.activeComets(sv.overworld().players().getFirst()))>0)liveSeen=true;
            shot(c,root.resolve(stage).resolve(String.format("frame-%04d.png",idx++)));
            wanted=(int)Math.max(wanted+1,age+(age<interval*total&&age%interval<=17?2:4));
        }
        for(int n=0;n<150&&tick(s)<born+175;n++)c.waitTicks(1);
        check(liveSeen,"No real comet observed after draw");
        check(Artemis98PhantomHunt.count(1)-launch==total,"Incorrect Lunar Pursuit projectile count");
        check(Artemis98PhantomHunt.count(2)>turn,"No guided comet turn");
        check(Artemis98PhantomHunt.count(3)>hit,"No confirmed comet hit");
        check(s.computeOnServer(sv->Artemis98PhantomHunt.activeComets(sv.overworld().players().getFirst()))==0,"Comets did not expire");
        check(viewMode==0?Moonhunter98Visual.frames(3)>modelBefore:Artemis100PursuitVisual.frames(0)>drawFrames,"X nocked bow draw model not rendered");
        check(Artemis100PursuitVisual.frames(1)>releaseFrames,"X actual release VFX not rendered");
        if(viewMode==0){check(Artemis100PursuitVisual.frames(2)>fp,"X first-person bow draw/release animation not rendered");check(Artemis105AimPose.nativeFrames(3)>nativePrimary,"X native item submission missing");}
        if(viewMode==1)check(Artemis100PursuitVisual.frames(3)>tp,"X third-person bow arm pose not rendered");
        discard(s,victims);c.waitTicks(10);
        System.out.println("ALPHA ARTEMIS X "+full+" PASS, "+stage+", frames="+idx+", draw="+(Artemis100PursuitVisual.frames(0)-drawFrames)+", release="+(Artemis100PursuitVisual.frames(1)-releaseFrames)+", fp="+(Artemis100PursuitVisual.frames(2)-fp)+", tp="+(Artemis100PursuitVisual.frames(3)-tp));
    }
    static void xSideView(ClientGameTestContext c){
        // Genuine native avatar camera. An unattached ArmorStand camera can
        // render a misplaced first-person view and is not evidence of TP pose.
        view(c,CameraType.THIRD_PERSON_BACK,70,0);
    }
    static void castR(ClientGameTestContext c,TestServerContext s,Path root,boolean full){
        castR(c,s,root,full,full?"r-full":"r-normal",false);
    }
    static void castR(ClientGameTestContext c,TestServerContext s,Path root,boolean full,String stage,boolean third){
        long fpPose=Artemis102MoonInvocationPose.firstPersonFrames(),tpPose=Artemis102MoonInvocationPose.thirdPersonFrames();
        long nativePrimary=Artemis105AimPose.nativeFrames(5);
        long anchored=Artemis98MoonfallVisual.anchoredLaunches(),flight=Artemis98MoonfallVisual.invocationFlightFrames(),response=Artemis98MoonfallVisual.responseFrames();
        var victims=List.of(husk(s,.5,7.5),husk(s,-2.5,8.5),husk(s,3.5,8.5));c.waitTicks(5);
        long v=Artemis98Moonfall.count("volley"),ar=Artemis98Moonfall.count("arrow"),fin=Artemis98Moonfall.count("final.hit"),clean=Artemis98Moonfall.count("cleanup");
        check(s.computeOnServer(sv->Artemis98Moonfall.cast(sv.overworld().players().getFirst(),full)),"R rejected");
        // After aim is server-authoritative, pitch up to film the actual moon and final descent.
        if(third){long begin=tick(s);film(c,s,root,stage,44,2);for(int n=0;n<360&&tick(s)<begin+174;n++)c.waitTicks(1);}
        else if(Boolean.getBoolean("everterra.artemis100.moonAfter")){film(c,s,root,stage,174,3);}else{c.runOnClient(mc->mc.player.setXRot(-22));film(c,s,root,stage,172,5);}
        if(Boolean.getBoolean("everterra.artemis102")){
            check(third?Artemis102MoonInvocationPose.thirdPersonFrames()>tpPose:Artemis102MoonInvocationPose.firstPersonFrames()>fpPose,"R unique invocation pose did not render");
            if(!third){
                check(Artemis105AimPose.nativeFrames(5)>nativePrimary,"R native item submission missing");
                check(Artemis98MoonfallVisual.anchoredLaunches()>anchored,"R launch did not use actual rendered bow tip: "+Artemis98MoonfallVisual.invocationCaptureDiagnostics());
                check(Artemis98MoonfallVisual.invocationFlightFrames()>flight&&Artemis98MoonfallVisual.responseFrames()>response,"R upward flight/moon surface response not submitted");
            }
        }
        check(Artemis98Moonfall.count("volley")-v==(full?4:3),"R volley count");
        check(Artemis98Moonfall.count("arrow")-ar==(full?24:21),"R arrow count");
        check(Artemis98Moonfall.count("final.hit")>fin,"R final no damage");
        check(Artemis98Moonfall.count("cleanup")>clean,"R cleanup");
        discard(s,victims);c.runOnClient(mc->mc.player.setXRot(0));c.waitTicks(10);System.out.println("ALPHA ARTEMIS R "+full+" PASS");
    }
    // Independent frame intervals: same callback, whether LowSpec is absent or present.
    static volatile boolean benchmarkActive; static long benchmarkLast; static volatile long benchTickStart;static final List<Long> benchTicks=Collections.synchronizedList(new ArrayList<>()); static final java.util.ArrayList<Long> benchmarkFrames=new java.util.ArrayList<>();
    static void benchStart(ClientGameTestContext c){c.runOnClient(mc->{benchmarkFrames.clear();benchTicks.clear();benchmarkLast=0;benchmarkActive=true;});}
    static void benchEnd(ClientGameTestContext c,String phase){
        c.runOnClient(mc->{benchmarkActive=false;long[] v=benchmarkFrames.stream().mapToLong(Long::longValue).sorted().toArray();
            if(v.length<4){System.out.println("ALPHA BENCH "+phase+" insufficient frames "+v.length);return;}
            double sum=0;long spikes=0;for(long x:v){sum+=x;if(x>50000000L)spikes++;}
            double slow=0;int slowN=Math.max(1,(int)Math.ceil(v.length*.01));for(int i=v.length-slowN;i<v.length;i++)slow+=v[i];
            long[] ts;synchronized(benchTicks){ts=benchTicks.stream().mapToLong(Long::longValue).sorted().toArray();}
            double tick95=ts.length==0?0:ts[(int)Math.ceil(ts.length*.95)-1]/1e6;long heap=(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576;
            System.out.println(String.format(Locale.ROOT,"ALPHA BENCH %s frames=%d fps=%.2f low1=%.2f p99=%.2fms spikes50=%d tickP95=%.2fms heapMiB=%d",phase,v.length,1e9*v.length/sum,slowN*1e9/slow,v[(int)Math.ceil(.99*v.length)-1]/1e6,spikes,tick95,heap));
            try{var d=mc.gameDirectory.toPath().resolve("bench");java.nio.file.Files.createDirectories(d);var out=new StringBuilder("frame_ms\n");for(long x:v)out.append(x/1e6).append('\n');java.nio.file.Files.writeString(d.resolve(phase+".csv"),out.toString());}catch(Exception ex){throw new RuntimeException(ex);}
        });
    }
    static net.minecraft.client.KeyMapping abilityKey(String name){try{var f=OlympianChronoInput.class.getDeclaredField(name);f.setAccessible(true);return (net.minecraft.client.KeyMapping)f.get(null);}catch(Exception ex){throw new IllegalStateException(ex);}}
    static void benchmark(ClientGameTestContext c,TestServerContext s){
        c.runOnClient(mc->{mc.options.framerateLimit().set(144);mc.options.enableVsync().set(false);
            try{Class<?> o=Class.forName("dev.asura.lowspec.Options");System.out.println("ALPHA BENCH mod status "+o.getMethod("status").invoke(null));}catch(ClassNotFoundException ex){System.out.println("ALPHA BENCH LOWSPEC ABSENT");}catch(Exception ex){throw new RuntimeException(ex);}
        });
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{if(!benchmarkActive)return;long ts=System.nanoTime();if(benchmarkLast!=0&&ts>benchmarkLast&&benchmarkFrames.size()<30000)benchmarkFrames.add(ts-benchmarkLast);benchmarkLast=ts;});
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(server->{if(benchmarkActive)benchTickStart=System.nanoTime();});
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server->{if(benchmarkActive&&benchTickStart>0){benchTicks.add(System.nanoTime()-benchTickStart);benchTickStart=0;}});
        s.runCommand("time set 6000");s.runCommand("weather rain 10000");c.waitTicks(110);
        for(int i=0;i<2;i++){benchStart(c);c.waitTicks(100);benchEnd(c,"rain-"+i);c.waitTicks(25);}
        s.runCommand("weather clear");s.runCommand("time set 13000");view(c,CameraType.THIRD_PERSON_FRONT,90,9);c.waitTicks(70);
        var b=abilityKey("alternateKey");var v=abilityKey("primaryKey");
        s.computeOnServer(sv->{try{var m=Artemis98Passive.class.getDeclaredMethod("addFocus",net.minecraft.server.level.ServerPlayer.class);m.setAccessible(true);var player=sv.overworld().players().getFirst();for(int i=0;i<5;i++)m.invoke(null,player);return true;}catch(Exception ex){throw new RuntimeException(ex);}});
        var targets=List.of(husk(s,.5,13.5),husk(s,5,14.5),husk(s,-6,12));
        long bBefore=Artemis112Syzygy.count(0),lBefore=Artemis112Syzygy.count(1),iBefore=Artemis112Syzygy.count(2);benchStart(c);c.getInput().holdKeyFor(o->b,1);c.waitTicks(112);benchEnd(c,"B-charge");check(Artemis112Syzygy.count(0)==bBefore+1,"Benchmark B cast did not start");
        view(c,CameraType.FIRST_PERSON,75,9);benchStart(c);c.waitTicks(140);benchEnd(c,"B-release-impact");check(Artemis112Syzygy.count(1)==lBefore+1&&Artemis112Syzygy.count(2)==iBefore+1,"Benchmark B flight/impact missing");benchStart(c);c.waitTicks(50);benchEnd(c,"B-aftermath-tail");
        c.waitTicks(50);discard(s,targets);pos(s,.5,280,-12.5,0,0);view(c,CameraType.FIRST_PERSON,75,0);c.waitTicks(30);
        long vBefore=Artemis110LunarSkill.count(2);benchStart(c);c.getInput().holdKeyFor(o->v,60);c.waitTicks(50);benchEnd(c,"V-hold-release");check(Artemis110LunarSkill.count(2)>vBefore,"Benchmark V charged cast missing");
        System.out.println("ALPHA PASS BENCH COMPLETE");
    }
    static void natural114(ClientGameTestContext c,TestServerContext s,Path root){
        s.runCommand("time set 6000");s.runCommand("weather clear");s.runCommand("gamerule minecraft:spawn_mobs false");s.runCommand("gamerule minecraft:advance_time false");
        c.waitTicks(55);
        double[] p=s.computeOnServer(sv->{var l=sv.overworld();var player=l.players().getFirst();int x=player.getBlockX(),z=player.getBlockZ();int y=l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            for(int radius=0;radius<=32;radius+=4)for(int dx=-radius;dx<=radius;dx+=4)for(int dz=-radius;dz<=radius;dz+=4){
                int cx=x+dx,cz=z+dz;var test=new net.minecraft.core.BlockPos(cx,y,cz);if(!l.hasChunkAt(test))continue;
                int cy=l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,cx,cz);
                var floor=l.getBlockState(new net.minecraft.core.BlockPos(cx,cy-1,cz));
                if(!floor.isAir()&&floor.getFluidState().isEmpty())return new double[]{cx+.5,cy+.1,cz+.5};
            }return new double[]{x+.5,y+.1,z+.5};});
        pos(s,p[0],p[1],p[2],0,12);c.waitTicks(20);
        s.runCommand("effect give @p minecraft:resistance 600 4 true");s.runCommand("gamemode survival @p");
        s.computeOnServer(sv->{try{var player=sv.overworld().players().getFirst();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Moonhunter96.BOW));var m=Artemis98Passive.class.getDeclaredMethod("addFocus",net.minecraft.server.level.ServerPlayer.class);m.setAccessible(true);for(int i=0;i<5;i++)m.invoke(null,player);return true;}catch(Exception e){throw new RuntimeException(e);}});
        c.waitFor(mc->mc.player.getMainHandItem().is(Moonhunter96.BOW),200);c.waitTicks(12);
        var b=abilityKey("alternateKey");view(c,CameraType.THIRD_PERSON_BACK,80,12);
        long launch=Artemis112Syzygy.count(1),impact=Artemis112Syzygy.count(2);
        c.getInput().holdKeyFor(o->b,1);film(c,s,root,"natural-day-cast",112,4);
        view(c,CameraType.FIRST_PERSON,75,12);film(c,s,root,"natural-day-release",36,2);
        int cam=cameraStand(s,p[0],p[1]+81,p[2]+24);observer(c,cam,0,77,90);
        film(c,s,root,"natural-day-impact",118,4);restoreActor(c);c.waitTicks(70);
        check(Artemis112Syzygy.count(1)==launch+1&&Artemis112Syzygy.count(2)==impact+1,"Natural terrain real launch/impact missing");
        check(!s.computeOnServer(sv->Artemis112Syzygy.active(sv.overworld().players().getFirst())),"Natural terrain cleanup failed");
        s.computeOnServer(sv->{var e=sv.overworld().getEntity(cam);if(e!=null)e.discard();return true;});
        System.out.println("ALPHA PASS ARTEMIS114 natural daylight real cast/impact/cleanup");
    }
    public void runTest(ClientGameTestContext c){
        var root=c.computeOnClient(mc->mc.gameDirectory.toPath()).resolve("artemis98-film");
        var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse(Boolean.getBoolean("everterra.artemis114.natural")?"minecraft:normal":"minecraft:flat"));
        c.runOnClient(mc->{mc.options.renderDistance().set(8);mc.options.simulationDistance().set(7);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(35);mc.options.fov().set(70);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
        try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Artemis98 acceptance");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
            var s=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);c.waitTicks(15);if(Boolean.getBoolean("everterra.artemis114.natural")){natural114(c,s,root);return;}
            s.runCommand("time set 13000");s.runCommand("weather clear");s.runCommand("gamerule minecraft:spawn_mobs false");s.runCommand("gamerule minecraft:advance_time false");
            s.runCommand("tp @p 0.5 280 -12.5 0 0");c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getY()-280)<2&&mc.level.hasChunk(0,-1),1200);c.waitTicks(15);
            s.runCommand(Boolean.getBoolean("everterra.artemis113.bench")?"fill -32 279 -40 32 279 40 minecraft:polished_deepslate":"fill -84 279 -68 84 279 96 minecraft:polished_deepslate");c.waitTicks(16);pos(s,.5,280,-12.5,0,0);c.waitTicks(25);
            s.runCommand("effect give @p minecraft:resistance 600 4 true");s.runCommand("gamemode survival @p");c.waitTicks(8);
            if(Boolean.getBoolean("everterra.artemis99.pursuitOnly")){
                s.runCommand("time set 6000");
                s.computeOnServer(sv->{var p=sv.overworld().players().getFirst();
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(OlympianArmor96.OWLCREST_HELM));
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new ItemStack(OlympianArmor96.WARBORN_PLATE));
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS,new ItemStack(OlympianArmor96.DIVINE_FORGED_GREAVES));
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,new ItemStack(OlympianArmor96.TALARIA));p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);return true;});
                c.waitTicks(12);c.runOnClient(mc->{if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});
                view(c,CameraType.THIRD_PERSON_FRONT,32,-5);film(c,s,root,"armor-hd-front",20,3);
                view(c,CameraType.THIRD_PERSON_BACK,32,6);film(c,s,root,"armor-hd-back",20,3);
                view(c,CameraType.THIRD_PERSON_FRONT,38,-5);c.getInput().holdKey(o->o.keyUp);c.getInput().holdKey(o->o.keySprint);
                try{film(c,s,root,"armor-hd-running",24,3);}finally{c.getInput().releaseKey(o->o.keyUp);c.getInput().releaseKey(o->o.keySprint);}
                s.computeOnServer(sv->{var p=sv.overworld().players().getFirst();for(var slot:java.util.List.of(net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET))p.setItemSlot(slot,ItemStack.EMPTY);return true;});
                pos(s,.5,280,-12.5,0,0);s.runCommand("time set 13000");c.waitTicks(10);c.runOnClient(mc->{if(mc.gui.hud.isHidden())mc.gui.hud.toggle();});
                System.out.println("ALPHA ARMOR HD restored silhouette captured");
            }
            s.computeOnServer(sv->{var p=sv.overworld().players().getFirst();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Moonhunter96.BOW));p.getInventory().add(new ItemStack(Items.ARROW,64));return true;});
            c.waitFor(mc->mc.player.getMainHandItem().is(Moonhunter96.BOW),200);c.waitTicks(12);
            if(Boolean.getBoolean("everterra.artemis113.bench")){
                benchmark(c,s);if(!Boolean.getBoolean("everterra.artemis113.benchCapture"))return;
                c.waitTicks(40);s.computeOnServer(sv->{try{
                    var player=sv.overworld().players().getFirst();
                    for(var pair:List.of(new Object[]{Artemis112Syzygy.class,"READY"},new Object[]{Artemis98Passive.class,"STATES"})){
                        var f=((Class<?>)pair[0]).getDeclaredField((String)pair[1]);f.setAccessible(true);((Map<?,?>)f.get(null)).remove(player);
                    }return true;
                }catch(Exception ex){throw new RuntimeException(ex);}});
                c.runOnClient(mc->mc.options.framerateLimit().set(35));s.runCommand("fill -84 279 -68 84 279 96 minecraft:polished_deepslate");pos(s,.5,280,-12.5,0,0);c.waitTicks(12);
            }
            if(Boolean.getBoolean("everterra.artemis112")){
                net.minecraft.client.KeyMapping bkey;
                try{var f=OlympianChronoInput.class.getDeclaredField("alternateKey");f.setAccessible(true);bkey=(net.minecraft.client.KeyMapping)f.get(null);}
                catch(Exception ex){throw new IllegalStateException("B key unavailable",ex);}
                s.runCommand("time set 13000");pos(s,.5,280,-12.5,0,9);view(c,CameraType.THIRD_PERSON_FRONT,90,9);
                long starts=Artemis112Syzygy.count(0),launch=Artemis112Syzygy.count(1),impact=Artemis112Syzygy.count(2),hits=Artemis112Syzygy.count(4),pulls=Artemis112Syzygy.count(8);
                c.getInput().holdKeyFor(o->bkey,1);c.waitTicks(6);
                check(Artemis112Syzygy.count(0)==starts,"Ultimate accepted without Lunar Focus");
                s.computeOnServer(sv->{try{var m=Artemis98Passive.class.getDeclaredMethod("addFocus",net.minecraft.server.level.ServerPlayer.class);m.setAccessible(true);var player=sv.overworld().players().getFirst();for(int i=0;i<5;i++)m.invoke(null,player);return true;}catch(Exception ex){throw new RuntimeException(ex);}});
                check(focus(s)==5,"Test prerequisite focus setup failed");
                s.runCommand("fill 0 279 12 110 279 16 minecraft:polished_deepslate");
                c.waitTicks(10);
                var ids=List.of(husk(s,.5,13.5),husk(s,5.5,13.5),husk(s,12.5,13.5),husk(s,25.5,13.5),husk(s,40.5,13.5),husk(s,52.5,13.5),husk(s,65.5,13.5),husk(s,79.5,13.5),husk(s,81.5,13.5),husk(s,100.5,13.5));c.waitTicks(5);
                long planets=Artemis112SyzygyVisual.planetFrames(),eclipse=Artemis112SyzygyVisual.overlapFrames(),arrow=Artemis112SyzygyVisual.arrowFrames(),fx=Artemis112SyzygyVisual.impactFrames(),fp=Artemis105AimPose.nativeFrames(7);
                c.getInput().holdKeyFor(o->bkey,1);c.waitTicks(4);
                check(Artemis112Syzygy.count(0)==starts+1&&focus(s)==0,"B real key or focus consumption failed");
                c.getInput().holdKeyFor(o->bkey,1);c.waitTicks(4);
                check(Artemis112Syzygy.count(0)==starts+1,"Ultimate duplicate accepted");
                film(c,s,root,"b-conjunction-front",105,3);
                double asc=s.computeOnServer(sv->sv.overworld().players().getFirst().getY()-280);
                System.out.println("ALPHA ARTEMIS112 ascent blocks="+asc);
                view(c,CameraType.FIRST_PERSON,75,9);
                film(c,s,root,"b-eclipse-release",47,1);
                double[] hitRoot=s.computeOnServer(sv->{try{
                    var player=sv.overworld().players().getFirst();var f=Artemis112Syzygy.class.getDeclaredField("ACTIVE");f.setAccessible(true);
                    var worlds=(java.util.Map<?,?>)f.get(null);var active=(java.util.Map<?,?>)worlds.get(sv.overworld());
                    var cast=active.get(player.getUUID());var h=cast.getClass().getDeclaredField("contact");h.setAccessible(true);
                    var a=cast.getClass().getDeclaredField("impact");a.setAccessible(true);
                    var hit=(net.minecraft.world.phys.Vec3)h.get(cast);var rootPos=(net.minecraft.world.phys.Vec3)a.get(cast);
                    return new double[]{hit.x,hit.y,hit.z,rootPos.x,rootPos.y,rootPos.z};
                }catch(Exception ex){throw new RuntimeException(ex);}});
                System.out.println("ALPHA ARTEMIS114 actual contact and grounded blast root "+java.util.Arrays.toString(hitRoot));
                check(Math.hypot(hitRoot[0]-hitRoot[3],hitRoot[2]-hitRoot[5])<.08&&Math.abs(hitRoot[4]-280)<.20&&hitRoot[1]-hitRoot[4]<2.6,"Lotus ground root did not match actual arrow contact");
                int overhead=cameraStand(s,.5,373,13.5);observer(c,overhead,0,89,90);
                film(c,s,root,"b-judgment-wide",115,3);
                restoreActor(c);view(c,CameraType.THIRD_PERSON_BACK,80,6);
                film(c,s,root,"b-judgment-rear",74,4);
                s.computeOnServer(sv->{var e=sv.overworld().getEntity(overhead);if(e!=null)e.discard();return true;});
                check(Artemis112Syzygy.zone(10,80)==2f&&Artemis112Syzygy.zone(25,80)==1f&&Artemis112Syzygy.zone(50,80)==.65f&&Artemis112Syzygy.zone(80,80)==.25f&&Artemis112Syzygy.zone(80.01,80)==0f,"B zone boundaries failed");
                check(Artemis112Syzygy.count(1)==launch+1&&Artemis112Syzygy.count(2)==impact+1,"Ultimate actual one launch/impact missing");
                check(Artemis112Syzygy.count(4)>hits,"Ultimate real AOE damage missing");
                check(Artemis112SyzygyVisual.planetFrames()>planets&&Artemis112SyzygyVisual.overlapFrames()>eclipse,"Three-body eclipse not rendered");
                check(Artemis112SyzygyVisual.arrowFrames()>arrow&&Artemis112SyzygyVisual.impactFrames()>fx&&Artemis105AimPose.nativeFrames(7)>fp,"Ultimate flight, impact or original hands missing");
                check(s.computeOnServer(sv->Artemis112Syzygy.cooldown(sv.overworld().players().getFirst()))>0,"Ultimate cooldown missing");
                check(!s.computeOnServer(sv->Artemis112Syzygy.active(sv.overworld().players().getFirst())),"Ultimate failed cleanup");
                double[] damage=s.computeOnServer(sv->{double[] d=new double[ids.size()];for(int i=0;i<ids.size();i++){var e=sv.overworld().getEntity(ids.get(i));d[i]=e instanceof LivingEntity live?300-live.getHealth():300;}return d;});
                System.out.println("ALPHA ARTEMIS112 actual health lost "+java.util.Arrays.toString(damage));
                double[] pulledX=s.computeOnServer(sv->{double[] moved=new double[ids.size()];for(int i=0;i<ids.size();i++){var e=sv.overworld().getEntity(ids.get(i));moved[i]=e==null?Double.NaN:e.getX();}return moved;});
                System.out.println("ALPHA ARTEMIS114 pull impulses="+(Artemis112Syzygy.count(8)-pulls)+" target final x="+java.util.Arrays.toString(pulledX));
                check(Artemis112Syzygy.count(8)>pulls&&pulledX[4]<39.5&&pulledX[8]>80.5,"Lunar attraction did not physically move inside target or boundary failed");
                check(asc>=2&&Artemis112Syzygy.count(7)>0,"Ultimate physical ascent too small");
                check(damage[0]+damage[1]+damage[2]>70,"Ultimate damage too weak");
                check(damage[1]>damage[4]&&damage[4]>damage[7]&&damage[7]>0&&damage[8]==0&&damage[9]==0,"B actual impact falloff/boundary: "+java.util.Arrays.toString(damage));
                discard(s,ids);System.out.println("ALPHA PASS ARTEMIS112 physical ascent, celestial conjunction, real B, eclipse, launch, three-dimensional impact, damage and cleanup");if(Boolean.getBoolean("everterra.artemis114.side")||Boolean.getBoolean("everterra.artemis114.lotusClose")){
                    s.computeOnServer(sv->{try{var player=sv.overworld().players().getFirst();var f=Artemis112Syzygy.class.getDeclaredField("READY");f.setAccessible(true);((Map<?,?>)f.get(null)).remove(player);var m=Artemis98Passive.class.getDeclaredMethod("addFocus",net.minecraft.server.level.ServerPlayer.class);m.setAccessible(true);for(int i=0;i<5;i++)m.invoke(null,player);return true;}catch(Exception ex){throw new RuntimeException(ex);}});
                    boolean lotusClose=Boolean.getBoolean("everterra.artemis114.lotusClose");
                    s.runCommand("fill -3 279 38 3 279 73 minecraft:polished_deepslate");pos(s,.5,280,-12.5,0,lotusClose?9:4.8f);view(c,CameraType.THIRD_PERSON_BACK,84,lotusClose?9:4.8f);
                    var longTargets=lotusClose?List.of(husk(s,.5,13.5),husk(s,4.5,15),husk(s,8.5,20)):List.of(husk(s,.5,55.5),husk(s,4.5,15),husk(s,8.5,20));int sideCam=lotusClose?cameraStand(s,.5,301,-22):cameraStand(s,25,286,15);
                    long before=Artemis112Syzygy.count(1);c.getInput().holdKeyFor(o->bkey,1);c.waitTicks(112);
                    observer(c,sideCam,lotusClose?0:90,lotusClose?27:2,lotusClose?80:90);film(c,s,root,lotusClose?"b-lotus-oblique":"b-flight-side",64,1);
                    restoreActor(c);c.waitTicks(150);check(Artemis112Syzygy.count(1)==before+1,"Side cast launch missing");
                    discard(s,longTargets);s.computeOnServer(sv->{var e=sv.overworld().getEntity(sideCam);if(e!=null)e.discard();return true;});
                }
                if(Boolean.getBoolean("everterra.artemis114.lotusClose")&&Boolean.getBoolean("everterra.artemis114.side")){
                    s.computeOnServer(sv->{try{var player=sv.overworld().players().getFirst();var f=Artemis112Syzygy.class.getDeclaredField("READY");f.setAccessible(true);((Map<?,?>)f.get(null)).remove(player);var m=Artemis98Passive.class.getDeclaredMethod("addFocus",net.minecraft.server.level.ServerPlayer.class);m.setAccessible(true);for(int i=0;i<5;i++)m.invoke(null,player);return true;}catch(Exception ex){throw new RuntimeException(ex);}});
                    pos(s,.5,280,-12.5,0,4.8f);view(c,CameraType.THIRD_PERSON_BACK,84,4.8f);
                    var longTargets=List.of(husk(s,.5,55.5),husk(s,4.5,15),husk(s,8.5,20));int sideCam=cameraStand(s,25,286,15);
                    long before=Artemis112Syzygy.count(1);c.getInput().holdKeyFor(o->bkey,1);c.waitTicks(118);
                    observer(c,sideCam,90,2,90);film(c,s,root,"b-flight-side",42,1);
                    restoreActor(c);c.waitTicks(170);check(Artemis112Syzygy.count(1)==before+1,"Latest arrow side cast launch missing");
                    discard(s,longTargets);s.computeOnServer(sv->{var e=sv.overworld().getEntity(sideCam);if(e!=null)e.discard();return true;});
                }
                if(!Boolean.getBoolean("everterra.artemis110"))return;pos(s,.5,280,-12.5,0,0);c.waitTicks(15);
            }
            if(Boolean.getBoolean("everterra.artemis110")){
                net.minecraft.client.KeyMapping vkey;
                try{var f=OlympianChronoInput.class.getDeclaredField("primaryKey");f.setAccessible(true);vkey=(net.minecraft.client.KeyMapping)f.get(null);}
                catch(Exception ex){throw new IllegalStateException("V key unavailable",ex);}
                view(c,CameraType.FIRST_PERSON,75,0);s.runCommand("time set 13000");
                long startBefore=Artemis110LunarSkill.count(0),cancelBefore=Artemis110LunarSkill.count(5),cancelShots=Artemis110LunarSkill.count(3);
                c.getInput().holdKey(o->vkey);c.waitTicks(7);
                check(Artemis110LunarSkill.count(0)==startBefore+1,"Charge start not accepted");
                s.computeOnServer(sv->{sv.overworld().players().getFirst().setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);return true;});c.waitTicks(8);c.getInput().releaseKey(o->vkey);c.waitTicks(5);
                check(Artemis110LunarSkill.count(5)>cancelBefore&&Artemis110LunarSkill.count(3)==cancelShots,"Changing items failed to cancel V");
                s.computeOnServer(sv->{sv.overworld().players().getFirst().setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Moonhunter96.BOW));return true;});c.waitTicks(10);
                UUID victim=husk(s,.5,3.5);c.waitTicks(6);
                long quick=Artemis110LunarSkill.count(1),shots=Artemis110LunarSkill.count(3),hits=Artemis110LunarSkill.count(4),vis=Artemis110LunarVisual.shotFrames();
                c.getInput().holdKeyFor(o->vkey,1);
                film(c,s,root,"v-quick-fp",36,2);view(c,CameraType.THIRD_PERSON_BACK,62,0);film(c,s,root,"v-quick-rear",60,2);view(c,CameraType.FIRST_PERSON,75,0);
                check(Artemis110LunarSkill.count(1)==quick+1,"Quick V real key release missing");
                check(Artemis110LunarSkill.count(3)==shots+Artemis110LunarSkill.RAPID_SHOTS,"Quick V must fire configured rapid volley");
                check(Artemis110LunarSkill.count(4)>hits,"Quick V no real damage");
                check(Artemis110LunarVisual.shotFrames()>vis,"Quick V trail not rendered");
                UUID quickId=victim;double quickDamage=s.computeOnServer(sv->{var e=sv.overworld().getEntity(quickId);return e instanceof LivingEntity live?300.-live.getHealth():300.;});
                System.out.println("ALPHA ARTEMIS111 rapid health lost="+quickDamage);
                check(s.computeOnServer(sv->Artemis110LunarSkill.cooldown(sv.overworld().players().getFirst()))>0,"Quick cooldown missing");
                discard(s,List.of(victim));
                for(int i=0;i<340&&s.computeOnServer(sv->Artemis110LunarSkill.cooldown(sv.overworld().players().getFirst()))>0;i++)c.waitTicks(1);
                victim=husk(s,.5,3.5);UUID side=husk(s,2.5,3.5);c.waitTicks(6);
                long charge=Artemis110LunarSkill.count(2),moon=Artemis110LunarVisual.moonFrames(),reticle=Artemis110LunarVisual.reticleFrames(),fp=Artemis105AimPose.nativeFrames(6),imp=Artemis110LunarVisual.impactFrames();
                shots=Artemis110LunarSkill.count(3);hits=Artemis110LunarSkill.count(4);
                c.getInput().holdKey(o->vkey);
                try{
                    film(c,s,root,"v-charge-fp",60,2);
                    view(c,CameraType.THIRD_PERSON_FRONT,63,0);
                    film(c,s,root,"v-charge-front",12,2);
                    view(c,CameraType.FIRST_PERSON,75,0);
                    film(c,s,root,"v-charge-ready",4,2);
                    check(Artemis110LunarSkill.count(3)==shots,"V fired while charging");
                } finally {c.getInput().releaseKey(o->vkey);}
                film(c,s,root,"v-charge-release",42,2);
                check(Artemis110LunarSkill.count(2)==charge+1,"Charged V real key release missing");
                check(Artemis110LunarSkill.count(3)==shots+1,"Charged V must fire a single magical bolt");
                check(Artemis110LunarSkill.count(4)>hits,"Charged V no real damage");
                check(Artemis110LunarVisual.moonFrames()>moon&&Artemis110LunarVisual.reticleFrames()>reticle,"Moon / reticle not rendered");
                check(Artemis105AimPose.nativeFrames(6)>fp&&Artemis106NativeHands.primaryFrames(6)>0,"V hand/item animation missing");
                check(Artemis110LunarVisual.impactFrames()>imp,"V impact not rendered");
                UUID directId=victim;double[] chargedDamage=s.computeOnServer(sv->{var a=sv.overworld().getEntity(directId);var b=sv.overworld().getEntity(side);return new double[]{a instanceof LivingEntity live?300.-live.getHealth():300.,b instanceof LivingEntity live?300.-live.getHealth():300.};});
                check(chargedDamage[0]>=40&&chargedDamage[1]>=10,"Charged V direct/area damage too low");
                System.out.println("ALPHA ARTEMIS111 charged health lost direct="+chargedDamage[0]+" nearby="+chargedDamage[1]);
                discard(s,List.of(victim,side));
                System.out.println("ALPHA PASS ARTEMIS111 rapid V twenty, charged V single, lunar sphere, reticle, hand pose, real damage, cooldown");
                if(!Boolean.getBoolean("everterra.artemis101"))return;
            }
            if(Boolean.getBoolean("everterra.artemis101")){
                s.runCommand("time set 1000");
                // Better Combat remains optional and owns melee only. If the
                // actual installed version tries to register this bow as a
                // melee/two-handed item, catch it before testing use/shield.
                if(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("bettercombat")){
                    c.runOnClient(mc->{try{
                        Object attrs=Class.forName("net.bettercombat.logic.WeaponRegistry").getMethod("getAttributes",ItemStack.class).invoke(null,new ItemStack(Moonhunter96.BOW));
                        check(attrs==null,"Better Combat incorrectly registered Artemis as a melee/two-handed weapon");
                    }catch(ReflectiveOperationException e){throw new IllegalStateException("Better Combat compatibility probe failed",e);}});
                    System.out.println("ALPHA ARTEMIS105 Better Combat leaves genuine ranged bow unclaimed PASS");
                }
                view(c,CameraType.THIRD_PERSON_FRONT,52,0);
                film(c,s,root,"bow101-idle",12,3);
                view(c,CameraType.THIRD_PERSON_BACK,58,0);
                long normalTp=Moonhunter98Visual.normalThirdPersonFrames();
                draw(c,s,root,"bow101-rear",true);
                check(Moonhunter98Visual.normalThirdPersonFrames()>normalTp,"P105 normal body draw/recovery not submitted");
                view(c,CameraType.FIRST_PERSON,75,0);
                long idleHand=Artemis105AimPose.nativeFrames(0);
                film(c,s,root,"bow101-fp-idle",12,3);
                check(Artemis105AimPose.nativeFrames(0)>idleHand,"Native idle submission missing");
                long mainHand=Artemis105AimPose.nativeFrames(1),releaseHand=Artemis105AimPose.nativeFrames(2),glowBefore=Artemis107FlightVisual.heldGlowFrames();
                long heldBefore=Moonhunter98Visual.frames(3);
                draw(c,s,root,"bow101-first",true);
                check(Moonhunter98Visual.frames(3)>heldBefore,"model-anchored draw stage not selected");
                check(Artemis105AimPose.nativeFrames(1)>mainHand&&Artemis105AimPose.nativeFrames(2)>releaseHand&&Artemis107FlightVisual.heldGlowFrames()>glowBefore,"Native draw/release or held glow missing");
                s.computeOnServer(sv->{sv.overworld().players().getFirst().setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.ARROW,8));return true;});
                UUID offAxis=husk(s,6.5,13.5);c.waitTicks(8);
                long releaseBefore=Artemis100ArrowHoming.eventCount(0),turnBefore=Artemis100ArrowHoming.eventCount(2);
                long smoothTrailBefore=Moonhunter98Visual.frames(4);
                draw(c,s,root,"bow101-offhand",true);c.waitTicks(30);
                check(s.computeOnServer(sv->sv.overworld().players().getFirst().getOffhandItem().getCount())==7,"Normal real offhand ammo usage");
                check(Artemis100ArrowHoming.eventCount(0)==releaseBefore+1,"Normal actual native release missing");
                check(Artemis100ArrowHoming.eventCount(2)>turnBefore,"Normal homing turn missing");
                check(Moonhunter98Visual.frames(4)>smoothTrailBefore,"P107 smooth tracer not actually rendered");
                check(s.computeOnServer(sv->{var e=sv.overworld().getEntity(offAxis);return e instanceof LivingEntity live && live.getHealth()<300;}),"Normal homing arrow missed off-axis enemy");
                discard(s,List.of(offAxis));
                s.computeOnServer(sv->{sv.overworld().players().getFirst().setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));return true;});
                c.waitTicks(10);check(c.computeOnClient(mc->mc.player.getOffhandItem().is(Items.SHIELD)),"Client shield hidden by bow compatibility");film(c,s,root,"bow101-shield",9,3);
                long shieldSupport=Artemis106NativeHands.supportFrames(1);
                draw(c,s,root,"bow101-shield",true);
                check(Artemis106NativeHands.supportFrames(1)==shieldSupport,"Support arm duplicated occupied shield");
                check(s.computeOnServer(sv->sv.overworld().players().getFirst().getOffhandItem().is(Items.SHIELD)),"Other offhand changed");
                s.computeOnServer(sv->{sv.overworld().players().getFirst().setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);return true;});
                c.waitTicks(12);
                System.out.println("ALPHA ARTEMIS101 native normal offhand ammo, homing, and shield preservation PASS");
                // Native mirrored first-person profile, use actual option sync
                // and a real arrow release instead of overriding model side.
                c.runOnClient(mc->{mc.options.mainHand().set(HumanoidArm.LEFT);mc.options.broadcastOptions();});
                c.waitTicks(10);
                check(s.computeOnServer(sv->sv.overworld().players().getFirst().getMainArm()==HumanoidArm.LEFT),"Left-main-hand option did not sync");
                long leftRelease=Artemis100ArrowHoming.eventCount(0);
                film(c,s,root,"bow103-left-idle",8,2);
                draw(c,s,root,"bow103-left",true);
                check(Artemis100ArrowHoming.eventCount(0)==leftRelease+1,"Mirrored left-hand native release missing");
                c.runOnClient(mc->{mc.options.mainHand().set(HumanoidArm.RIGHT);mc.options.broadcastOptions();});
                c.waitTicks(10);
                check(s.computeOnServer(sv->sv.overworld().players().getFirst().getMainArm()==HumanoidArm.RIGHT),"Restore right-main-hand option failed");
                System.out.println("ALPHA ARTEMIS103 mirrored vanilla pose plus model charge selection PASS");
                castZ(c,s,root,false,true);
                castZ(c,s,root,true,false);
                view(c,CameraType.THIRD_PERSON_FRONT,62,0);
                castZ(c,s,root,false,false,"z-third-person",true);
                view(c,CameraType.FIRST_PERSON,75,0);
                castX(c,s,root,false,"x-normal",true,0);
                xSideView(c);
                castX(c,s,root,true,"x-full-side",false,1);
                view(c,CameraType.FIRST_PERSON,78,0);
                s.runCommand("time set 12500");
                castR(c,s,root,false);castR(c,s,root,true);
                if(Boolean.getBoolean("everterra.artemis102")){view(c,CameraType.THIRD_PERSON_BACK,68,0);castR(c,s,root,false,"r-third-person",true);}
                check(Artemis98MoonfallVisual.frames(0)>0&&Artemis98MoonfallVisual.frames(1)>0&&Artemis98MoonfallVisual.frames(2)>0,"Moonfall render missing");
                check(Artemis98PhantomRenderer.geometryFrames()>0&&Artemis98PhantomRenderer.runFrames()>0&&Artemis98PhantomRenderer.attackFrames()>0,"Pursuit render missing");
                check(Artemis106NativeHands.primaryFrames(0)>0&&Artemis106NativeHands.primaryFrames(1)>0&&Artemis106NativeHands.supportFrames(1)>0&&Artemis106NativeHands.primaryFrames(2)>0,"Original skin hands not rendered on draw/release");
                System.out.println(Boolean.getBoolean("everterra.artemis102")?"ALPHA PASS ARTEMIS107 organic bow charge, real arrow trail, original skin arms, uniform proportions, Z/X/R and anchored R moon response":"ALPHA PASS ARTEMIS101 bow, Z, X, R actual native gameplay and visuals");
                return;
            }
            if(Boolean.getBoolean("everterra.artemis100.moonOnly")){
                s.runCommand("time set 12500");view(c,CameraType.FIRST_PERSON,78,0);castR(c,s,root,false);castR(c,s,root,true);
                check(Artemis98MoonfallVisual.frames(0)>0&&Artemis98MoonfallVisual.frames(1)>0&&Artemis98MoonfallVisual.frames(2)>0,"Moonfall render missing");
                System.out.println("ALPHA PASS ARTEMIS100 Moonfall native gameplay plus cast-level framing");return;
            }
            if(Boolean.getBoolean("everterra.artemis100.pursuitBowOnly")){
                s.runCommand("time set 1000");view(c,CameraType.FIRST_PERSON,74,0);
                castX(c,s,root,false,"x-normal",true,0);
                xSideView(c);
                try{castX(c,s,root,true,"x-full-side",false,1);}
                finally{c.runOnClient(mc->mc.setCameraEntity(mc.player));c.waitTicks(5);}
                view(c,CameraType.FIRST_PERSON,74,0);
                if(!Boolean.getBoolean("everterra.artemis100.moonAfter"))castX(c,s,root,true,"x-full",false,0);
                check(Artemis98PhantomRenderer.geometryFrames()>0&&Artemis98PhantomRenderer.runFrames()>0&&Artemis98PhantomRenderer.attackFrames()>0,"Actual comet model/flight/impact render missing");
                System.out.println("ALPHA PASS ARTEMIS100 Lunar Pursuit actual input, five/seven muzzle launches, draw/release first and third person, guided hits and expiry");
                if(Boolean.getBoolean("everterra.artemis100.moonAfter")){
                    s.runCommand("time set 12500");view(c,CameraType.FIRST_PERSON,78,0);castR(c,s,root,false);castR(c,s,root,true);
                    check(Artemis98MoonfallVisual.frames(0)>0&&Artemis98MoonfallVisual.frames(1)>0&&Artemis98MoonfallVisual.frames(2)>0,"Moonfall render missing");
                    System.out.println("ALPHA PASS ARTEMIS100 Moonfall native gameplay plus cast-level framing");
                }
                return;
              }
              if(Boolean.getBoolean("everterra.artemis99.pursuitFast")){
                s.runCommand("time set 1000");view(c,CameraType.FIRST_PERSON,74,0);castX(c,s,root,false);
                view(c,CameraType.FIRST_PERSON,74,0);castX(c,s,root,true);
                check(Artemis98PhantomRenderer.geometryFrames()>0&&Artemis98PhantomRenderer.runFrames()>0&&Artemis98PhantomRenderer.attackFrames()>0,"Actual comet geometry or impact render missing");
                System.out.println("ALPHA PASS ARTEMIS99 final Lunar Pursuit, native guided hits, rendered impact, cleanup");return;
            }
            UUID target=husk(s,.5,13.5);c.waitTicks(8);view(c,CameraType.FIRST_PERSON,72,0);
            // First quick input verifies timing and actual projectile damage. Long range also awards one stack.
            long perfect=Artemis98Passive.perfectHitCount();
            for(int i=0;i<8&&focus(s)<5;i++){
                draw(c,s,root,"focus-"+i,i==1);
                shot(c,root.resolve("focus-states").resolve(String.format("frame-%04d.png",i)));
            }
            check(focus(s)==5,"Lunar Focus failed to reach five");
            check(Artemis98Passive.perfectHitCount()>perfect,"No perfect release hit");
            check(Artemis98Passive.longHitCount()>0,"No long-range focus");
            check(s.computeOnServer(sv->Artemis98Passive.markCount(sv.overworld().players().getFirst()))>0,"No mark");
            System.out.println("ALPHA ARTEMIS PASSIVE: five focus, perfect shot, long range and real mark");
            discard(s,List.of(target));c.waitTicks(5);
            if(Boolean.getBoolean("everterra.artemis98.auraOnly")){
                s.runCommand("time set 6000");
                UUID daylight=husk(s,.5,28.5);c.waitTicks(8);
                view(c,CameraType.FIRST_PERSON,72,0);draw(c,s,root,"daylight",true);
                view(c,CameraType.THIRD_PERSON_BACK,68,0);draw(c,s,root,"third",true);
                view(c,CameraType.FIRST_PERSON,75,0);
                c.runOnClient(mc->{
                    var camera=new net.minecraft.world.entity.decoration.ArmorStand(EntityTypes.ARMOR_STAND,mc.level);
                    camera.absSnapTo(-13,281,5,-90,0);camera.setOldPosAndRot();
                    mc.setCameraEntity(camera);
                });
                c.waitTicks(5);draw(c,s,root,"flight-side",true);
                c.runOnClient(mc->mc.setCameraEntity(mc.player));c.waitTicks(5);
                check(Moonhunter98Visual.frames(4)>0,"No tracked arrow trail rendered");
                discard(s,List.of(daylight));
                s.computeOnServer(sv->{var p=sv.overworld().players().getFirst();
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(OlympianArmor96.OWLCREST_HELM));
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new ItemStack(OlympianArmor96.WARBORN_PLATE));
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS,new ItemStack(OlympianArmor96.DIVINE_FORGED_GREAVES));
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,new ItemStack(OlympianArmor96.TALARIA));
                    p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);return true;});
                c.waitTicks(12);c.runOnClient(mc->{if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});
                view(c,CameraType.THIRD_PERSON_FRONT,52,-6);film(c,s,root,"armor-front",24,3);
                view(c,CameraType.THIRD_PERSON_BACK,52,8);film(c,s,root,"armor-back",24,3);
                view(c,CameraType.THIRD_PERSON_BACK,58,6);
                c.getInput().holdKey(o->o.keyUp);c.getInput().holdKey(o->o.keySprint);
                try{film(c,s,root,"armor-running-back",24,2);}finally{c.getInput().releaseKey(o->o.keyUp);c.getInput().releaseKey(o->o.keySprint);}
                view(c,CameraType.THIRD_PERSON_FRONT,56,-5);
                c.getInput().holdKey(o->o.keyUp);c.getInput().holdKey(o->o.keySprint);
                try{film(c,s,root,"armor-running-front",24,2);}finally{c.getInput().releaseKey(o->o.keyUp);c.getInput().releaseKey(o->o.keySprint);}
                c.getInput().holdKey(o->o.keyShift);try{film(c,s,root,"armor-crouch",12,2);}finally{c.getInput().releaseKey(o->o.keyShift);}
                c.getInput().holdKeyFor(o->o.keyAttack,2);
                film(c,s,root,"armor-swing",12,1);
                System.out.println("ALPHA PASS ARTEMIS98 AURA AND ARMOR VISUAL RECHECK");return;
            }
            if(Boolean.getBoolean("everterra.artemis99.pursuitOnly")){
                s.runCommand("time set 1000");view(c,CameraType.FIRST_PERSON,74,0);castX(c,s,root,false);
                view(c,CameraType.FIRST_PERSON,74,0);castX(c,s,root,true);
                check(Artemis98PhantomRenderer.geometryFrames()>0&&Artemis98PhantomRenderer.runFrames()>0&&Artemis98PhantomRenderer.attackFrames()>0,"Actual comet geometry or impact render missing");
                System.out.println("ALPHA PASS ARTEMIS99 Lunar Pursuit actual launch, guided hits, impact render and cleanup");
                view(c,CameraType.FIRST_PERSON,78,0);castR(c,s,root,false);castR(c,s,root,true);
                check(Artemis98MoonfallVisual.frames(0)>0&&Artemis98MoonfallVisual.frames(1)>0&&Artemis98MoonfallVisual.frames(2)>0,"Moonfall render missing");
                System.out.println("ALPHA PASS ARTEMIS99 remaining HD X/R plus restored armor");return;
            }
            castZ(c,s,root,true,true);
            view(c,CameraType.THIRD_PERSON_BACK,72,0);castZ(c,s,root,false,false);
            view(c,CameraType.FIRST_PERSON,74,0);castX(c,s,root,false);castX(c,s,root,true);
            view(c,CameraType.FIRST_PERSON,78,0);castR(c,s,root,false);castR(c,s,root,true);
            check(Artemis98MoonfallVisual.frames(0)>0&&Artemis98MoonfallVisual.frames(1)>0&&Artemis98MoonfallVisual.frames(2)>0,"Moonfall render missing");
            check(Artemis98CrescentHuntVisual.frames(0)>0&&Artemis98CrescentHuntVisual.frames(1)>0,"Z rendering missing");
            check(Artemis98PhantomRenderer.geometryFrames()>0&&Artemis98PhantomRenderer.runFrames()>0&&Artemis98PhantomRenderer.attackFrames()>0,"Actual comet geometry or impact render missing");
            // Final candidate full armor inspection after all six weapon variants.
            s.runCommand("time set 6000");pos(s,.5,280,-12.5,0,0);
            s.computeOnServer(sv->{var p=sv.overworld().players().getFirst();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(OlympianArmor96.OWLCREST_HELM));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new ItemStack(OlympianArmor96.WARBORN_PLATE));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS,new ItemStack(OlympianArmor96.DIVINE_FORGED_GREAVES));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,new ItemStack(OlympianArmor96.TALARIA));p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);return true;});
            c.waitTicks(12);c.runOnClient(mc->{if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});
            view(c,CameraType.THIRD_PERSON_FRONT,32,-5);film(c,s,root,"armor-final-front",20,2);
            view(c,CameraType.THIRD_PERSON_BACK,32,6);film(c,s,root,"armor-final-back",20,2);
            view(c,CameraType.THIRD_PERSON_FRONT,38,-5);c.getInput().holdKey(o->o.keyUp);c.getInput().holdKey(o->o.keySprint);
            try{film(c,s,root,"armor-final-run",24,2);}finally{c.getInput().releaseKey(o->o.keyUp);c.getInput().releaseKey(o->o.keySprint);}
            System.out.println("ALPHA PASS ARTEMIS99 full gameplay and render acceptance plus simplified armor");
        }
    }
}
