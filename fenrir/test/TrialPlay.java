package wolf;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import static wolf.WolfMod.*;

public class TrialPlay implements FabricClientGameTest {
    // In this scenario the server chooses every attack. The controller can only
    // look, hold forward/sprint/jump and send vanilla melee attacks within reach.
    static final class Fighter {
        int id,clock,swings;
        volatile boolean go;
        void steer(net.minecraft.client.Minecraft mc){
            if(!go||mc.player==null||mc.level==null)return;
            var p=mc.player;
            if(!(mc.level.getEntity(id) instanceof Fenrir w)||w.move()==Move.FALL||!p.isAlive()){
                mc.options.keyUp.setDown(false);mc.options.keySprint.setDown(false);mc.options.keyJump.setDown(false);return;
            }
            var tgt=mc.level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,p.getBoundingBox().inflate(35),
                e->e==w||e instanceof Contact).stream().min(Comparator.comparingDouble(e->e.getBoundingBox().distanceToSqr(p.getEyePosition()))).orElse(w);
            var d=tgt.getBoundingBox().getCenter().subtract(p.getEyePosition());
            p.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
            mc.options.keyUp.setDown(d.horizontalDistance()>1.8);mc.options.keySprint.setDown(true);
            mc.options.keyJump.setDown(p.horizontalCollision);
            if(++clock>=23&&p.isWithinAttackRange(p.getMainHandItem(),tgt.getBoundingBox(),0)&&p.hasLineOfSight(tgt)){
                mc.gameMode.attack(p,tgt);swings++;clock=0;
            }
        }
    }
    static class Film {
        Process encoder;
        java.io.OutputStream sink;
        volatile boolean running,busy;
        volatile int follow,frames,ticks;
        byte[] bytes;
        String prev="";
        double high,trackAngle=Double.NaN; Vec3 trackSpot;
        void follow(net.minecraft.client.Minecraft mc,Fenrir w){
            var m=w.move();
            boolean up=m.skill()&&w.age()>m.wind+(m==Move.CALAMITY_POUNCE?17:1)&&w.age()<m.end-10;
            double k=w.phase()==3?1.36:1;
            high+=((up?1:0)-high)*.17;
            double wide=switch(m){case FETTERSTORM->45;case RAVENOUS_TRENCH->47;case ECLIPSE_HUNGER->64;
                case DEVOUR_THE_NINE_REALMS->69;case RAGNAROK_END_OF_THE_GODS->72;default->m.ordinal()>9?48:33;};
            double dist=21*k+(wide-21*k)*high;
            double angle=w.getEntityData().get(Fenrir.TURN)+.96+.45*Math.sin(ticks*.018); if(Boolean.getBoolean("wolf.motionfilm")){if(Double.isNaN(trackAngle))trackAngle=angle; else trackAngle+=.17*Math.atan2(Math.sin(angle-trackAngle),Math.cos(angle-trackAngle)); angle=trackAngle;}
            var spot=w.position().add(0,6*k,0).add(Motion.polar(w.pose(0).yaw,2.35));
            if(m.skill()){
                double blend=Motion.patternCount(m)>0?(m==Move.RAVENOUS_TRENCH?.49:.75):.46;
                spot=spot.lerp(w.goal().add(0,m.ordinal()>9?8:2,0),blend*high);
            } if(Boolean.getBoolean("wolf.motionfilm")){if(trackSpot==null||trackSpot.distanceToSqr(spot)>625)trackSpot=spot;else trackSpot=trackSpot.lerp(spot,.34); spot=trackSpot;}
            double cameraLift=switch(m){case ECLIPSE_HUNGER,DEVOUR_THE_NINE_REALMS,RAGNAROK_END_OF_THE_GODS->43;case FETTERSTORM,RAVENOUS_TRENCH->25;default->m.ordinal()>9?31:19;};
            double y=4.85+high*cameraLift;
            var pos=spot.add(Math.sin(angle)*dist,y-6*k,Math.cos(angle)*dist);
            float yaw=180-(float)Math.toDegrees(angle),pitch=(float)Math.toDegrees(Math.atan2(pos.y+1.6-spot.y,dist));
            eye.snapTo(pos.x,pos.y,pos.z,yaw,pitch);eye.setYHeadRot(yaw);eye.yHeadRotO=yaw;
            String name="LYNGVI   /   "+switch(m){case AWAKEN->"The Bound Calamity";case SHATTER->"The Unchained God-Eater";case UNBIND->"Ragnarok Incarnate";case FALL->"Last howl";case CALAMITY_POUNCE->"Pounce / "+(w.age()<Move.CALAMITY_POUNCE.wind?"PRELOAD":w.age()<26?"PUSH OFF":w.age()<39?"TUCK":w.age()<Move.CALAMITY_POUNCE.hit?"REACH":w.age()<57?"LAND":"RECOVER");case PROWL->w.getEntityData().get(Fenrir.FORWARD)<-.05?"Backstep":w.pose(0).speed>.66?"Run / trot":w.pose(0).speed>.10?"Walk / stalk":"Idle / turn";default->m.title();};
            if(!prev.equals(name))try{java.nio.file.Files.writeString(Path.of("label.txt"),name);prev=name;}catch(java.io.IOException e){throw new RuntimeException(e);}
        }
        void tick(net.minecraft.client.Minecraft mc){
            if(!running||eye==null||mc.level==null)return;
            if(mc.level.getEntity(follow) instanceof Fenrir w)follow(mc,w);
            ticks++; if((!Boolean.getBoolean("wolf.motionfilm")&&ticks%2!=0)||busy)return;
            busy=true;
            Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{
                try(img){
                    int width=img.getWidth(),height=img.getHeight();
                    if(sink==null){
                        String filter="drawtext=fontfile=arialbd.ttf:textfile=label.txt:reload=1:fontsize=24:fontcolor=white:box=1:boxcolor=black@0.66:boxborderw=12:x=34:y=h-56";
                        encoder=new ProcessBuilder("C:/ffmpeg/bin/ffmpeg.exe","-v","error","-f","rawvideo","-pix_fmt","rgba","-s",width+"x"+height,
                            "-r",Boolean.getBoolean("wolf.motionfilm")?"20":"10","-i","pipe:0","-vf",filter,"-an","-c:v","libx264","-preset","ultrafast","-crf","20","-threads","2","-pix_fmt","yuv420p","-movflags","+faststart","Lyngvi.mp4")
                            .redirectError(Path.of("film.log").toFile()).start();
                        sink=encoder.getOutputStream();bytes=new byte[width*height*4];
                    }
                    var raw=img.getPixelBytes();raw.rewind();raw.get(bytes);sink.write(bytes);frames++;
                }catch(Exception e){throw new IllegalStateException(e);}finally{busy=false;}
            });
        }
        void finish(ClientGameTestContext c){
            running=false;c.waitFor(mc->!busy,200);
            try{sink.close();check(encoder.waitFor()==0,"ffmpeg");System.out.println("WOLF FILM "+frames+" frames, "+ticks+" client ticks");}
            catch(Exception e){throw new RuntimeException(e);}
        }
    }
    static net.minecraft.world.entity.decoration.ArmorStand eye;
    static void camera(ClientGameTestContext c,BlockPos o,double x,double y,double z,double aimY,double aimZ){
        c.runOnClient(mc->{
            if(eye==null)eye=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,0,0,0);
            double dz=z-aimZ;
            float yaw=(float)Math.toDegrees(Math.atan2(x,-dz)),pitch=(float)Math.toDegrees(Math.atan2(y+1.6-aimY,Math.hypot(x,dz)));
            eye.snapTo(o.getX()+x+.5,o.getY()+y,o.getZ()+z+.5,yaw,pitch);
            eye.setYHeadRot(yaw);eye.yHeadRotO=yaw;
            mc.setCameraEntity(eye);
        });
    }
    static void cameraWolf(ClientGameTestContext c,int id,double distance,double height,double angle,double aimY){
        c.runOnClient(mc->{
            if(eye==null)eye=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,0,0,0);
            var w=(Fenrir)mc.level.getEntity(id);if(w==null)throw new IllegalStateException("boss absent");
            double yaw=w.pose(0).yaw+angle;
            var base=w.position();var pos=base.add(Math.sin(yaw)*distance,height,Math.cos(yaw)*distance);
            float look=180-(float)Math.toDegrees(yaw),pitch=(float)Math.toDegrees(Math.atan2(height+1.6-aimY,distance));
            eye.snapTo(pos.x,pos.y,pos.z,look,pitch);eye.setYHeadRot(look);eye.yHeadRotO=look;mc.setCameraEntity(eye);
        });
    }
    static void check(boolean cond,String s){if(!cond)throw new IllegalStateException(s);}
    static void shot(ClientGameTestContext c,String name){
        var f=new CompletableFuture<Void>();
        c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{
            try(img){img.writeToFile(Path.of(name+".png"));f.complete(null);}catch(Exception e){f.completeExceptionally(e);}
        }));c.waitFor(mc->f.isDone(),240);f.join();
    }
    static void tp(ServerPlayer p,BlockPos pos,float yaw,float pitch){
        var l=p.level();l.getChunkAt(pos);
        check(p.teleportTo(l,pos.getX()+.5,pos.getY(),pos.getZ()+.5,Set.of(),yaw,pitch,false),"teleport to "+pos);
        p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
    }
    static Fenrir find(ServerPlayer p){return p.level().getEntitiesOfClass(Fenrir.class,p.getBoundingBox().inflate(200)).stream().findFirst().orElseThrow();}
    static void touch(ServerPlayer p,BlockPos b,ItemStack item){
        var l=p.level();var s=l.getBlockState(b);var hit=new BlockHitResult(Vec3.atCenterOf(b),Direction.UP,b,false);
        if(item.isEmpty())s.useWithoutItem(l,p,hit);else s.useItemOn(item,l,p,InteractionHand.MAIN_HAND,hit);
    }
    public void runTest(ClientGameTestContext c){
        boolean c9=Boolean.getBoolean("wolf.c9");
        if(Boolean.getBoolean("wolf.embedded")){
            var loader=net.fabricmc.loader.api.FabricLoader.getInstance();
            var mod=loader.getModContainer("fenrir").orElseThrow();
            check(mod.getContainingMod().map(parent->parent.getMetadata().getId().equals("everterra_c9")).orElse(false),"Fenrir must load from the C9 JAR, never a separate runtime JAR");
            System.out.println("WOLF EMBEDDED C9 PARENT PASS");
            if(mod.getMetadata().getVersion().getFriendlyString().equals("0.1.0-alpha26")){
                check(SOUNDS.size()==92&&SOUNDS.containsKey("fetter_snap")&&SOUNDS.containsKey("trench_grind")&&!SOUNDS.containsKey("skoll")&&!SOUNDS.containsKey("hati"),"registered sound manifest");
                System.out.println("WOLF SFX REGISTRY PASS 92");
            }
        }
        boolean duel=Boolean.getBoolean("wolf.duel");
        Fighter fighter=new Fighter();
        if(duel)net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(fighter::steer);
        Film film=new Film();
        if(Boolean.getBoolean("wolf.film"))net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(film::tick);
        var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse(c9?"everterra_next:nine_heavens":"minecraft:normal"));
        c.runOnClient(mc->{mc.options.renderDistance().set(c9?3:7);mc.options.simulationDistance().set(6);
            mc.options.enableVsync().set(false);mc.options.framerateLimit().set(40);});
        try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{
            s.setName("Wolf QA");s.setSeed("42");s.setGameMode(SelectedGameMode.SURVIVAL);s.setAllowCommands(true);
            s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());
        }).create()){
            var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,4800);
            server.runCommand("gamerule minecraft:spawn_mobs false");
            server.runCommand("gamerule minecraft:send_command_feedback false");
            server.runCommand("time set 6000");
            if(c9){
                server.runCommand("execute as @a at @s run c9 layer 2");
                c.waitFor(mc->Math.abs(mc.player.getBlockY()-3073)<=3,3000);
            }
            else{server.runCommand("setblock 0 159 0 stone");server.runCommand("tp @a 0.5 160 0.5");}
            c.waitTicks(15);
            server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();
                var stack=new ItemStack(ITEMS.get("fetter_compass"));p.setItemInHand(InteractionHand.MAIN_HAND,stack);
                stack.getItem().use(p.level(),p,InteractionHand.MAIN_HAND);return 1;});
            var o=server.computeOnServer(s->Midgard.center(s.getPlayerList().getPlayers().getFirst().level()));
            check(o!=null,"Midgard entered");
            c.waitFor(mc->mc.player.getBlockY()==o.getY()+1&&mc.level.getBlockState(o.offset(0,1,66)).is(RUNE),2400);
            c.runOnClient(mc->net.minecraft.client.KeyMapping.click(mc.options.keyToggleGui.getDefaultKey()));
            c.waitTicks(30);shot(c,"binding");
            server.runCommand("gamemode survival @a");
            if(!c9&&!duel)for(var chest:List.of(Items.AIR,Items.IRON_CHESTPLATE,ITEMS.get("mantle"))){
                server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();
                    p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);p.setHealth(1024);
                    p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(chest));return 1;});
                c.waitTicks(25);
                server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();
                    p.hurtServer(p.level(),p.damageSources().mobAttack(new net.minecraft.world.entity.decoration.ArmorStand(p.level(),p.getX(),p.getY(),p.getZ()-2)),30);
                    System.out.println("WOLF chest "+chest+" loss "+(1024-p.getHealth()));return 1;});
            }
            server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();
                if(!duel){p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);p.setHealth(1024);}
                else{
                    p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.NETHERITE_HELMET));
                    p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.NETHERITE_CHESTPLATE));
                    p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.NETHERITE_LEGGINGS));
                    p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.NETHERITE_BOOTS));
                    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.NETHERITE_AXE));
                }
                for(int i=0;i<6;i++){
                    var b=o.offset(Lyngvi.STONES[i][0],1,Lyngvi.STONES[i][1]);
                    tp(p,b.south(2),180,0);check(p.level().getBlockState(b).is(RUNE),"stone "+b);
                    var stack=new ItemStack(OFFER[i]);touch(p,b,stack);
                    check(stack.isEmpty()&&p.level().getBlockState(b).is(LIT),"offering "+i+" at "+b+" from "+p.position());
                }
                tp(p,o.offset(0,1,4),180,0);return 1;});
            c.waitTicks(35);
            if(duel){
                server.runCommand("effect give @a minecraft:strength 500 1 true");
                server.runCommand("effect give @a minecraft:regeneration 500 1 true");
                server.runCommand("effect give @a minecraft:saturation 500 0 true");
                server.runCommand("enchant @a minecraft:sharpness 5");
            }
            int id=server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();touch(p,o,ItemStack.EMPTY);
                var w=find(p);check(w.phase()==1&&w.hp()==Config.HP,"health");
                if(!duel)tp(p,o.offset(12,1,29),156,-11);return w.getId();});
            c.waitFor(mc->mc.level.getEntity(id) instanceof Fenrir,420);
            if(duel){
                c.runOnClient(mc->net.minecraft.client.KeyMapping.click(mc.options.keyToggleGui.getDefaultKey()));
                fighter.id=id;fighter.go=true;
                boolean won=false;int seen=0;
                for(int n=0;n<48;n++){
                    c.waitTicks(100);
                    int stage=server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();
                        check(p.isAlive()&&!p.isCreative()&&p.getMaxHealth()==20,"survival player");
                        if(Trial.of(p.level()).bound.equals("victory"))return 0;
                        var w=find(p);System.out.println("WOLF DUEL phase "+w.phase()+" hp "+w.hp()+" vs "+p.getHealth()+" attacks "+fighter.swings+" "+w.move());
                        return w.phase();});
                    if(stage==0){won=true;break;}
                    if(stage!=seen){shot(c,"duel-"+stage);seen=stage;}
                }
                fighter.go=false;check(won,"survival duration");shot(c,"duel-victory");
                System.out.println("WOLF CLIENT PASS duel, attacks "+fighter.swings);return;
            }
            camera(c,o,22,5,19,7,1);film.follow=id;film.running=Boolean.getBoolean("wolf.film");c.waitTicks(43);
            shot(c,"bound");System.out.println("WOLF RITUAL PASS "+o);
            if(film.running||Boolean.getBoolean("wolf.detailonly")){boolean resume=film.running;film.running=false;c.waitFor(mc->!film.busy,200);camera(c,o,9,1.7,14,2.6,5);c.waitTicks(3);shot(c,"paw-front-detail");camera(c,o,11,1.6,6,2.7,2);c.waitTicks(3);shot(c,"paw-side-detail");film.running=resume;}
            camera(c,o,13,5,28,8,6);c.waitTicks(75);shot(c,"hunt");
            if(Boolean.getBoolean("wolf.motionfilm")){
                // Combat AI steers normally while the harness changes the
                // prey location to demonstrate walk, run, turn, retreat and leap.
                for(int stage=0;stage<6;stage++){
                    final int motion=stage;
                    server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var w=find(p);
                        // Isolate locomotion until the pounce demonstration.
                        java.util.Arrays.fill(w.ready,w.time+5000);
                        w.setPos(Vec3.atBottomCenterOf(o.above()));w.getEntityData().set(Fenrir.TURN,0f);
                        w.start(Move.PROWL,p);
                        var spot=switch(motion){case 0->o.offset(0,1,18);case 1->o.offset(0,1,65);case 2->o.offset(45,1,-38);case 3->o.offset(0,1,6);case 4->o.offset(0,1,66);default->o.offset(0,1,42);};
                        tp(p,spot,180,0);
                        if(motion==4){w.ready[Move.VANARGANDRS_HUNT.ordinal()]=0;w.start(Move.VANARGANDRS_HUNT,p);} if(motion==5){w.ready[Move.CALAMITY_POUNCE.ordinal()]=0;w.start(Move.CALAMITY_POUNCE,p);}
                        return true;});
                    if(motion==0||motion==1){
                        for(int j=0;j<(motion==0?4:3);j++){
                            c.waitTicks(14);
                            server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var w=find(p);
                                var at=w.position().add(Motion.polar(w.pose(0).yaw,motion==0?19:43));
                                if(at.distanceToSqr(Vec3.atCenterOf(o))<75*75)tp(p,BlockPos.containing(at.x,o.getY()+1,at.z),180,0);
                                return true;});
                        }
                    }else if(motion==5){for(int at:new int[]{12,21,28,36,44,51,57,65}){final int mark=at;c.waitFor(mc->mc.level.getEntity(id) instanceof Fenrir w && w.move()==Move.CALAMITY_POUNCE && w.age()>=mark,300);shot(c,"pounce-"+at);}c.waitTicks(7);}else c.waitTicks(motion==4?Move.VANARGANDRS_HUNT.end:48);
                    shot(c,"motion-"+motion);
                }
                film.finish(c);System.out.println("WOLF CLIENT PASS motion film only");return;
            }
            if(Boolean.getBoolean("wolf.detailonly")){
                cameraWolf(c,id,29,5,.05,5.5);c.waitTicks(2);cameraWolf(c,id,29,5,.05,5.5);shot(c,"wide-stance-front");
                cameraWolf(c,id,29,5,1.57,5.5);c.waitTicks(2);cameraWolf(c,id,29,5,1.57,5.5);shot(c,"wide-stance-side");
                cameraWolf(c,id,21,2,.40,4.0);c.waitTicks(2);cameraWolf(c,id,21,2,.40,4.0);shot(c,"chest-leg-front");
                System.out.println("WOLF CLIENT PASS visual detail only");return;
            }
            if(c9){
                server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();int bad=0;
                    for(int dx=-16;dx<=16;dx++)for(int dz=-16;dz<=16;dz++)for(int dy=1;dy<=6;dy++){
                        var at=o.offset(dx,dy,dz);
                        if(!p.level().getBlockState(at).isAir())bad++;
                    }
                    System.out.println("WOLF C9 inner court obstructions "+bad);check(bad==0,"court");return 1;});
                c.runOnClient(mc->mc.setCameraEntity(mc.player));
                server.runCommand("execute as @a at @s run fenrir leave");
                c.waitFor(mc->Math.abs(mc.player.getX()-o.getX()+1840)<8,1000);
            }else{
                long a=System.nanoTime();
                for(int i=1;i<=15;i++){
                    if(i==7||i==12){
                        final int to=i==7?2:3;
                        server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var w=find(p);
                            tp(p,o.offset(0,1,26),180,-10);
                            float dmg=to==2?1430:1520;
                            check(w.hurtServer(p.level(),p.damageSources().playerAttack(p),dmg),"player damage");
                            System.out.println("WOLF transition damage "+dmg+" hp now "+w.hp());return 1;});
                        camera(c,o,25,6,24,8,4);
                        c.waitTicks(6);
                        check(server.computeOnServer(s->find(s.getPlayerList().getPlayers().getFirst()).phase()==to),"phase "+to);
                        c.waitTicks(to==2?55:82);shot(c,"release"+to);c.waitTicks(44);
                    }
                    var m=Move.ALL[i];
                    server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var w=find(p);
                        p.setHealth(p.getMaxHealth());
                        // Controlled reset only in test harness to use the same approach for every attack.
                        w.setPos(Vec3.atBottomCenterOf(o.above()));w.getEntityData().set(Fenrir.TURN,0f);
                        if(m==Move.DEVOUR_THE_NINE_REALMS||m==Move.RAGNAROK_END_OF_THE_GODS)
                            tp(p,o.offset(-8,1,18),180,-10);
                        else tp(p,o.offset(0,1,Math.clamp(m.range-3,13,39)),180,-10);
                        w.start(m,p);
                        check(w.ready[m.ordinal()]>w.time,"cooldown");
                        return 1;});
                    camera(c,o,26,4,30,8,10);
                    c.waitTicks(Math.max(3,m.wind-3));shot(c,m.id()+"-wind");
                    camera(c,o,30,25,27,5,16);
                    c.waitTicks(Math.max(2,m.hit-m.wind+2));shot(c,m.id());
                    if(Motion.patternCount(m)>0){
                        int start=Motion.patternTick(m,0);
                        c.waitFor(mc->mc.level.getEntity(id) instanceof Fenrir w && w.move()==m && w.age()>=start+2,600);
                        // Real server damage test: place prey on the shared
                        // lane ahead of its advancing front, not via direct damage.
                        server.computeOnServer(sv->{
                            var p=sv.getPlayerList().getPlayers().getFirst();var w=find(p);
                            double dt=Math.min(Motion.patternDuration(m)-2,Math.max(3,w.age()-start+2));
                            double along=m==Move.FETTERSTORM?3:Motion.patternFront(m,dt);
                            Vec3 center=m==Move.RAVENOUS_TRENCH?w.position():w.goal();
                            Vec3 point=center.add(Motion.patternPoint(m,0,w.pose(0).yaw,along,dt));
                            p.setHealth(p.getMaxHealth());w.lastHit.remove(p.getUUID());

                            check(p.teleportTo(p.level(),point.x,w.home.getY(),point.z,Set.of(),180,0,false),"pattern target");
                            p.setDeltaMovement(Vec3.ZERO);
                            System.out.println("WOLF PATTERN TARGET "+m+" age="+w.age()+" dt="+dt+" aim="+center+" point="+point+" home="+w.home);
                            return 1;
                        });
                        c.waitTicks(10);
                        shot(c,m.id()+"-peak");
                        server.computeOnServer(sv->{
                            var p=sv.getPlayerList().getPlayers().getFirst();var w=find(p);
                            check(p.getHealth()<p.getMaxHealth()&&w.lastHit.containsKey(p.getUUID()),"pattern did not damage "+m+" at "+w.age()+" player "+p.position()+" health "+p.getHealth());
                            System.out.println("WOLF PATTERN HIT "+m+" lost "+(p.getMaxHealth()-p.getHealth()));return 1;
                        });
                        if(m==Move.DEVOUR_THE_NINE_REALMS||m==Move.RAGNAROK_END_OF_THE_GODS){
                            final int peak=m==Move.DEVOUR_THE_NINE_REALMS?163:235;
                            c.waitFor(mc->mc.level.getEntity(id) instanceof Fenrir w && w.move()==m && w.age()>=peak,600);
                            shot(c,m.id()+"-final");
                        }
                        c.waitFor(mc->mc.level.getEntity(id) instanceof Fenrir w && (w.move()!=m||w.age()>=m.end-3),900);
                    } else {
                        int peak=switch(m){
                            case RENDING_CLAWS->63;case CALAMITY_POUNCE->57;
                            case HOWL_OF_FIMBULWINTER->47;case VANARGANDRS_HUNT->76;
                            case RIVER_OF_VAN->56;case DIVINE_FLESH_REND->37;
                            case EARTHSHATTER_RAMPAGE->39;default->m.hit+4;
                        };
                        c.waitFor(mc->mc.level.getEntity(id) instanceof Fenrir w&&(w.move()!=m||w.age()>=peak),600);
                        shot(c,m.id()+"-peak");
                        c.waitFor(mc->mc.level.getEntity(id) instanceof Fenrir w&&(w.move()!=m||w.age()>=m.end-3),900);
                    }
                    System.out.println("WOLF SKILL "+m+" player HP "+server.computeOnServer(s->s.getPlayerList().getPlayers().getFirst().getHealth())+" frame "+film.frames);
                }
                System.out.println("WOLF skills seconds "+(System.nanoTime()-a)/1e9);
                server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var w=find(p);
                    check(w.stacks.getOrDefault(p.getUUID(),0)>0&&w.stacks.get(p.getUUID())<=5,"predation");
                    check(w.phase()==3&&w.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)>.8,"divine flesh");
                    System.out.println("WOLF Predation "+w.stacks.get(p.getUUID())+" resistance "+w.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));return 1;});
                server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var w=find(p);
                    check(w.hurtServer(p.level(),p.damageSources().playerAttack(p),5000),"final hit");return 1;});
                c.waitTicks(56);shot(c,"last-howl");c.waitTicks(55);
                if(film.running)film.finish(c);
                c.waitTicks(15);
                server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var l=p.level();
                    check(Trial.of(l).bound.equals("victory"),"persisted victory");
                    var area=new AABB(o).inflate(160);
                    check(l.getEntitiesOfClass(Fenrir.class,area).isEmpty()&&l.getEntitiesOfClass(Contact.class,area).isEmpty(),"cleanup");
                    for(var key2:DROPS)check(!l.getEntitiesOfClass(ItemEntity.class,area,e->e.getItem().is(ITEMS.get(key2))).isEmpty()||p.getInventory().contains(new ItemStack(ITEMS.get(key2))),key2);
                    return 1;});
                c.runOnClient(mc->mc.setCameraEntity(mc.player));
                server.runCommand("execute as @a at @s run fenrir leave");c.waitFor(mc->mc.player.getBlockY()==160,1200);
            }
            System.out.println("WOLF CLIENT PASS");
        }
    }
}


