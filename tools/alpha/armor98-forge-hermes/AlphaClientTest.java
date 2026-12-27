package everterra.alpha;

import com.everterra.next.mining.OlympianArmor96;
import com.everterra.next.mining.OlympianArmor98ForgeHermes;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Real server damage, durability consumption, keyboard-driven sprint and
 * sprint-jump. No direct state writes to the passive module. */
public final class AlphaClientTest implements FabricClientGameTest {
    private record Hit(boolean accepted,float loss,int heat){}
    private record Thermal(int heat,int cd,float primaryLoss,float secondaryLoss,int secondaryFire){}
    private record Guard(boolean accepted,int before,int after,int cooldown,float loss){}

    static void check(boolean ok,String reason){if(!ok)throw new IllegalStateException(reason);}
    static long gameTime(TestServerContext s){return s.computeOnServer(sv->sv.overworld().getGameTime());}
    static void waitServer(ClientGameTestContext c,TestServerContext s,int ticks){
        long start=gameTime(s);
        for(int i=0;i<Math.max(80,ticks*4);i++){if(gameTime(s)-start>=ticks)return;c.waitTicks(3);}
        throw new IllegalStateException("Server tick timeout "+ticks);
    }
    static void shot(ClientGameTestContext c,Path path){
        var f=new CompletableFuture<Void>();
        c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(path);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));
        c.waitFor(mc->f.isDone(),300);f.join();
    }
    static void playerPos(TestServerContext server,double x,double y,double z){
        server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.teleportTo(l,x,y,z,Set.of(),0f,0f,false);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();p.getAbilities().flying=false;p.onUpdateAbilities();return true;});
    }
    static void view(ClientGameTestContext c,CameraType camera){c.runOnClient(mc->{mc.options.setCameraType(camera);mc.options.fov().set(55);mc.player.setYRot(0);mc.player.setXRot(camera==CameraType.THIRD_PERSON_FRONT?-9:camera==CameraType.THIRD_PERSON_BACK?9:1);});c.waitTicks(6);}
    static void film(ClientGameTestContext c,Path root,String stage,int first,int count,int spacing){
        Path d=root.resolve(stage);
        try{Files.createDirectories(d);}catch(Exception e){throw new RuntimeException(e);}
        for(int n=0;n<count;n++){c.waitTicks(spacing);shot(c,d.resolve(String.format("frame-%04d.png",first+n)));}
    }
    static void extendRunway(TestServerContext server){
        // Relative bounds stay inside the currently loaded player chunks.
        server.runCommand("execute as @p at @s run fill ~-12 279 ~-20 ~12 279 ~60 minecraft:polished_deepslate");
    }
    static void waitMomentum(ClientGameTestContext c,TestServerContext s,int target){
        int last=-1;
        for(int i=0;i<48;i++){
            last=s.computeOnServer(sv->OlympianArmor98ForgeHermes.momentum(sv.overworld().players().getFirst()));
            if(last>=target)return;
            c.waitTicks(5);
        }
        throw new IllegalStateException("Real sprint did not reach "+target+" momentum, last="+last+" player="+s.computeOnServer(sv->{var p=sv.overworld().players().getFirst();return p.position()+" input="+p.getLastClientInput()+" sprint="+p.isSprinting()+" ground="+p.onGround();}));
    }
    public void runTest(ClientGameTestContext c){
        Path dir=c.computeOnClient(mc->mc.gameDirectory.toPath()).resolve("armor98-forge-hermes-film");
        try{Files.createDirectories(dir);}catch(Exception e){throw new RuntimeException(e);}
        var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
        c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(35);mc.options.fov().set(55);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
        try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Forge and Hermes passives native test");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
            var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);c.waitTicks(20);
            // Flat night runway, no random spawning or burning of the fixture mobs.
            server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("gamerule minecraft:spawn_mobs false");server.runCommand("gamerule minecraft:advance_time false");
            server.runCommand("tp @p 0.5 280 -22.5 0 0");
            c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getY()-280)<3&&mc.level.hasChunk(0,-2),1200);
            c.waitTicks(10);
            c.waitFor(mc->mc.level.hasChunk(0,2),400);
            server.runCommand("fill -12 279 -42 12 279 40 minecraft:polished_deepslate");
            check(server.computeOnServer(s->{var l=s.overworld();return l.getBlockState(new BlockPos(0,279,-23)).is(Blocks.POLISHED_DEEPSLATE)&&l.getBlockState(new BlockPos(0,279,39)).is(Blocks.POLISHED_DEEPSLATE);}),"Test runway was not placed");
            playerPos(server,.5,280,-22.5);c.waitTicks(15);
            // A clear full body daylight view in addition to passive testing footage.
            server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(OlympianArmor96.OWLCREST_HELM));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(OlympianArmor96.WARBORN_PLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(OlympianArmor96.DIVINE_FORGED_GREAVES));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(OlympianArmor96.TALARIA));return true;});
            c.waitTicks(14);c.runOnClient(mc->{if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});
            view(c,CameraType.THIRD_PERSON_FRONT);film(c,dir,"00-full-armor-day-front",0,12,2);
            view(c,CameraType.THIRD_PERSON_BACK);film(c,dir,"00-full-armor-day-back",0,12,2);
            c.runOnClient(mc->{if(mc.gui.hud.isHidden())mc.gui.hud.toggle();});
            server.computeOnServer(s->{var p=s.overworld().players().getFirst();for(EquipmentSlot slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))p.setItemSlot(slot,ItemStack.EMPTY);return true;});
            waitServer(c,server,10);
            server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(OlympianArmor96.DIVINE_FORGED_GREAVES));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.NETHERITE_CHESTPLATE));p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.NETHERITE_AXE));p.setGameMode(GameType.SURVIVAL);p.setHealth(p.getMaxHealth());p.getFoodData().setFoodLevel(20);return true;});
            waitServer(c,server,8);
            // Fire events are true incoming engine damage, with normal invulnerability frames.
            float firstFire=0,lastFire=0;
            view(c,CameraType.THIRD_PERSON_FRONT);
            for(int n=1;n<=5;n++){
                Hit hit=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.setHealth(p.getMaxHealth());float before=p.getHealth();boolean ok=p.hurtServer(l,l.damageSources().inFire(),4f);return new Hit(ok,before-p.getHealth(),OlympianArmor98ForgeHermes.heat(p));});
                check(hit.accepted&&hit.loss>0,"Real fire damage not accepted "+n+" "+hit);
                check(hit.heat==n,"Forge Heat incorrect at "+n+" "+hit);
                if(n==1)firstFire=hit.loss;if(n==5)lastFire=hit.loss;
                System.out.println("FORGE98 FIRE HIT "+n+" actualHealthLoss="+hit.loss+" heat="+hit.heat);
                if(n==4)view(c,CameraType.THIRD_PERSON_BACK);
                film(c,dir,"forge-heat-progression",(n-1)*3,3,2);
                waitServer(c,server,22);
            }
            check(lastFire<firstFire,"Fire resistance did not reduce actual incoming health damage");
            view(c,CameraType.THIRD_PERSON_FRONT);shot(c,dir.resolve("forge-heat-five.png"));
            // Real durability pipeline after vanilla Unbreaking; none of these stacks are enchanted.
            var uses=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();
                var chest=p.getItemBySlot(EquipmentSlot.CHEST);var axe=p.getMainHandItem();
                int chest0=chest.getDamageValue(),axe0=axe.getDamageValue();
                for(int k=0;k<180;k++){chest.hurtAndBreak(1,p,EquipmentSlot.CHEST);axe.hurtAndBreak(1,p,EquipmentSlot.MAINHAND);}
                var detached=new ItemStack(Items.NETHERITE_PICKAXE);for(int k=0;k<40;k++)detached.hurtAndBreak(1,l,p,x->{});
                return new int[]{chest.getDamageValue()-chest0,axe.getDamageValue()-axe0,detached.getDamageValue()};
            });
            check(uses[0]>=105&&uses[0]<=170&&uses[1]>=105&&uses[1]<=170,"Durability 20% skip not observed "+Arrays.toString(uses));
            check(uses[2]==40,"Forge metallurgy affected unrelated inventory stack");
            System.out.println("FORGE98 DURABILITY PASS chest="+uses[0]+"/180 tool="+uses[1]+"/180 unrelated="+uses[2]+"/40");
            // Confirmed heavy melee hit consumes two heat and affects a second nearby valid enemy.
            server.runCommand("time set 18000");
            waitServer(c,server,25);
            var mobs=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();
                var z=EntityTypes.ZOMBIE.create(l,EntitySpawnReason.TRIGGERED);var side=EntityTypes.ZOMBIE.create(l,EntitySpawnReason.TRIGGERED);
                check(z!=null&&side!=null,"Zombie fixture creation");z.setNoAi(true);side.setNoAi(true);
                z.setPos(p.getX(),p.getY(),p.getZ()+2.1);side.setPos(p.getX()+1.15,p.getY(),p.getZ()+2.2);
                z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(80);z.setHealth(80);l.addFreshEntity(z);l.addFreshEntity(side);
                p.setHealth(p.getMaxHealth());return List.of(z.getUUID(),side.getUUID());
            });
            waitServer(c,server,5);
            var thermalBefore=server.computeOnServer(s->{var l=s.overworld();return new float[]{((LivingEntity)l.getEntity(mobs.getFirst())).getHealth(),((LivingEntity)l.getEntity(mobs.getLast())).getHealth()};});
            server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.attack((LivingEntity)l.getEntity(mobs.getFirst()));return true;});
            waitServer(c,server,4);
            Thermal thermal=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();LivingEntity z=(LivingEntity)l.getEntity(mobs.getFirst()),side=(LivingEntity)l.getEntity(mobs.getLast());return new Thermal(OlympianArmor98ForgeHermes.heat(p),OlympianArmor98ForgeHermes.thermalCooldownRemaining(p),thermalBefore[0]-z.getHealth(),thermalBefore[1]-side.getHealth(),side.getRemainingFireTicks());});
            check(thermal.primaryLoss>0&&thermal.heat==3&&thermal.cd>150,"Primary heavy hit did not trigger Forge thermal "+thermal);
            check(thermal.secondaryLoss>0&&thermal.secondaryFire>0,"Thermal secondary hostile was not struck/ignited "+thermal);
            System.out.println("FORGE98 THERMAL PASS "+thermal);
            film(c,dir,"forge-thermal",0,12,1);
            server.computeOnServer(s->{var l=s.overworld();for(var id:mobs){var e=l.getEntity(id);if(e!=null)e.discard();}return true;});
            // Wounded but naturally powerful hostile ravager; actual player lethal attack.
            waitServer(c,server,26);
            var repair=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();
                var chest=p.getItemBySlot(EquipmentSlot.CHEST);int before=chest.getDamageValue();
                var ravager=EntityTypes.RAVAGER.create(l,EntitySpawnReason.TRIGGERED);
                check(ravager!=null,"Ravager fixture");ravager.setNoAi(true);ravager.setPos(p.getX(),p.getY(),p.getZ()+2);ravager.setHealth(3);l.addFreshEntity(ravager);
                p.attack(ravager);check(!ravager.isAlive(),"Actual powerful hostile lethal attack did not kill");
                return new int[]{before,chest.getDamageValue(),chest.getMaxDamage()};
            });
            check(repair[1]<repair[0]&&repair[0]-repair[1]<=Math.floor(repair[2]*.02),"Powerful hostile kill did not restore bounded durability "+Arrays.toString(repair));
            System.out.println("FORGE98 REPAIR PASS before="+repair[0]+" after="+repair[1]);
            // Unequip actual greaves; baseline fall damage without Hermes.
            server.runCommand("time set 6000");
            server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setItemSlot(EquipmentSlot.LEGS,ItemStack.EMPTY);p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);p.removeAllEffects();p.setHealth(p.getMaxHealth());p.getFoodData().setFoodLevel(20);return true;});
            waitServer(c,server,22);
            check(server.computeOnServer(s->OlympianArmor98ForgeHermes.heat(s.overworld().players().getFirst()))==0,"Heat remained on unequip");
            double baseline=server.computeOnServer(s->s.overworld().players().getFirst().getAttributeValue(Attributes.MOVEMENT_SPEED));
            float bareFall=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.setHealth(p.getMaxHealth());float before=p.getHealth();check(p.hurtServer(l,l.damageSources().fall(),8f),"Baseline fall not accepted");return before-p.getHealth();});
            waitServer(c,server,22);
            server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setItemSlot(EquipmentSlot.FEET,new ItemStack(OlympianArmor96.TALARIA));p.setHealth(p.getMaxHealth());return true;});
            waitServer(c,server,10);
            float bootFall=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.setHealth(p.getMaxHealth());float before=p.getHealth();check(!p.hurtServer(l,l.damageSources().fall(),8f),"Boot fall was not canceled");return before-p.getHealth();});
            check(bareFall>0&&Math.abs(bootFall)<.0001,"Full Hermes fall immunity failed bare="+bareFall+" boot="+bootFall);
            System.out.println("HERMES98 FALL PASS bare="+bareFall+" boots="+bootFall);
            playerPos(server,.5,280,-22.5);
            c.waitTicks(12);
            server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setHealth(p.getMaxHealth());p.getFoodData().setFoodLevel(20);return true;});
            view(c,CameraType.THIRD_PERSON_BACK);
            // User-path input, not teleporting or server-side momentum injection.
            c.getInput().holdKey(o->o.keyUp);c.getInput().holdKey(o->o.keySprint);
            try{
                waitMomentum(c,server,50);
                // Player has moved northward; extend only now-loaded contiguous chunks.
                extendRunway(server);
                film(c,dir,"hermes-sprint-rise",0,12,2);
                int shortened=server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,100,0));var effect=p.getEffect(MobEffects.SLOWNESS);return effect==null?-1:effect.getDuration();});
                check(shortened>=65&&shortened<=70,"New ordinary Slowness duration not shortened "+shortened);
                server.computeOnServer(s->{s.overworld().players().getFirst().removeEffect(MobEffects.SLOWNESS);return true;});
                waitMomentum(c,server,100);
                waitServer(c,server,8);
                double high=server.computeOnServer(s->s.overworld().players().getFirst().getAttributeValue(Attributes.MOVEMENT_SPEED));
                check(high>=baseline*1.43,"Momentum movement speed too low baseline="+baseline+" high="+high);
                shot(c,dir.resolve("hermes-momentum100.png"));
                extendRunway(server);
                film(c,dir,"hermes-sprint-max",0,12,1);
                // An accepted hostile attack must consume exactly the next defense proc (not fall or self damage).
                Guard guard=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var z=EntityTypes.ZOMBIE.create(l,EntitySpawnReason.TRIGGERED);check(z!=null,"Guard attacker");z.setNoAi(true);z.setPos(p.getX()+1.7,p.getY(),p.getZ());l.addFreshEntity(z);
                    p.setHealth(p.getMaxHealth());int before=OlympianArmor98ForgeHermes.momentum(p);float hp=p.getHealth();
                    boolean ok=p.hurtServer(l,l.damageSources().mobAttack(z),6f);
                    Guard g=new Guard(ok,before,OlympianArmor98ForgeHermes.momentum(p),OlympianArmor98ForgeHermes.travelerCooldownRemaining(p),hp-p.getHealth());z.discard();return g;
                });
                check(guard.accepted&&guard.before==100&&guard.after==65&&guard.cooldown>=295&&guard.loss>0,"Untouchable Traveler guard failed "+guard);
                System.out.println("HERMES98 GUARD PASS "+guard+" maxSpeed="+high+" slowdown="+shortened);
                waitMomentum(c,server,100);
            }finally{c.getInput().releaseKey(o->o.keyJump);c.getInput().releaseKey(o->o.keyUp);c.getInput().releaseKey(o->o.keySprint);}
            playerPos(server,.5,280,-22.5);c.waitTicks(10);
            check(server.computeOnServer(s->OlympianArmor98ForgeHermes.hasTalariaFlight(s.overworld().players().getFirst())),"Talaria did not grant mayfly");
            c.waitFor(mc->mc.player!=null&&mc.player.getAbilities().mayfly,150);
            c.getInput().holdKeyFor(o->o.keyJump,1);c.waitTicks(2);c.getInput().holdKeyFor(o->o.keyJump,1);
            c.waitFor(mc->mc.player!=null&&mc.player.getAbilities().flying,160);
            waitServer(c,server,6);
            check(server.computeOnServer(sv->OlympianArmor98ForgeHermes.isTalariaFlying(sv.overworld().players().getFirst())),"Server did not accept native Skywalk");
            c.getInput().holdKeyFor(o->o.keyJump,25);c.waitTicks(5);
            double y0=server.computeOnServer(sv->sv.overworld().players().getFirst().getY());
            check(y0>282,"Skywalk ascent failed");
            var start=server.computeOnServer(sv->sv.overworld().players().getFirst().position());
            view(c,CameraType.THIRD_PERSON_BACK);c.getInput().holdKey(o->o.keyUp);c.getInput().holdKey(o->o.keySprint);
            try{film(c,dir,"hermes-skywalk-back",0,16,2);}finally{c.getInput().releaseKey(o->o.keyUp);c.getInput().releaseKey(o->o.keySprint);}
            var end=server.computeOnServer(sv->sv.overworld().players().getFirst().position());
            check(end.horizontalDistanceSqr()>0&&end.distanceToSqr(start)>4&&Math.abs(end.y-y0)<2,"Skywalk failed sustained horizontal movement");
            view(c,CameraType.THIRD_PERSON_FRONT);c.getInput().holdKey(o->o.keyUp);c.getInput().holdKey(o->o.keySprint);try{film(c,dir,"hermes-skywalk-front",0,12,2);}finally{c.getInput().releaseKey(o->o.keyUp);c.getInput().releaseKey(o->o.keySprint);}
            check(c.computeOnClient(mc->com.everterra.next.client.OlympianSkywalkClient.frames())>0,"Live foot aura missing");
            check(c.computeOnClient(mc->com.everterra.next.client.OlympianSkywalkClient.poseFrames())>0,"Walking pose missing");
            c.getInput().holdKeyFor(o->o.keyShift,12);c.waitTicks(5);
            check(server.computeOnServer(sv->sv.overworld().players().getFirst().getY())<y0-.5,"Skywalk descent failed");
            shot(c,dir.resolve("hermes-skywalk.png"));
            System.out.println("HERMES99 SKYWALK PASS native flight, fall immunity, horizontal run, ascension/descent, aura and walking pose");
            server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setItemSlot(EquipmentSlot.FEET,ItemStack.EMPTY);return true;});
            waitServer(c,server,8);
            check(server.computeOnServer(s->{var p=s.overworld().players().getFirst();return OlympianArmor98ForgeHermes.momentum(p)==0&&!p.getAbilities().mayfly&&!p.getAbilities().flying&&Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED)-baseline)<.003;}),"Hermes passive state or speed persisted on unequip");
            // Existing external flight permission belongs to the other source, not our boots.
            server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();p.getAbilities().mayfly=true;p.onUpdateAbilities();p.setItemSlot(EquipmentSlot.FEET,new ItemStack(OlympianArmor96.TALARIA));return true;});
            waitServer(c,server,8);
            server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();p.setItemSlot(EquipmentSlot.FEET,ItemStack.EMPTY);return true;});
            waitServer(c,server,8);
            check(server.computeOnServer(sv->sv.overworld().players().getFirst().getAbilities().mayfly),"Pre-existing flight permission incorrectly revoked");
            server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();p.getAbilities().mayfly=false;p.getAbilities().flying=false;p.onUpdateAbilities();return true;});
            System.out.println("ALPHA PASS FORGE98 HERMES99 actual heat, durability, thermal, repair, full fall immunity, sprint, slowness, guard, Skywalk, flight lease cleanup");
        }
    }
}
