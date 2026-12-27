package everterra.alpha;

import com.everterra.next.mining.OlympianArmor98AthenaAres;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import java.nio.file.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;

import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import java.util.Set;
import java.util.UUID;

/** Real physical slot equipment and native hurtServer/kill path acceptance.
 * No direct injection of resource state, invented damage or test-only grants. */
public final class AlphaClientTest implements FabricClientGameTest {
    static void check(boolean ok,String what){if(!ok)throw new IllegalStateException(what);}
    static boolean close(double actual,double expected,double eps){return Math.abs(actual-expected)<eps;}
    static UUID zombie(TestServerContext server,double x,double z,float health){
        return server.computeOnServer(s->{
            var l=s.overworld();
            var mob=EntityTypes.ZOMBIE.create(l,EntitySpawnReason.TRIGGERED);
            check(mob!=null,"Zombie create failed");mob.setNoAi(true);mob.setPos(x,280,z);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);mob.setHealth(health);
            check(l.addFreshEntity(mob),"Spawn failed");return mob.getUUID();
        });
    }
    static double incoming(TestServerContext server,UUID mob,float damage,float health){
        return server.computeOnServer(s->{
            var l=s.overworld();var p=l.players().getFirst();var z=(LivingEntity)l.getEntity(mob);
            p.setHealth(health);float before=p.getHealth();
            check(p.hurtServer(l,l.damageSources().mobAttack(z),damage),"Native incoming attack refused");
            return (double)(before-p.getHealth());
        });
    }
    static double outgoing(TestServerContext server,UUID mob,float damage,boolean restoreTarget){
        return server.computeOnServer(s->{
            var l=s.overworld();var p=l.players().getFirst();var z=(LivingEntity)l.getEntity(mob);
            if(restoreTarget)z.setHealth(z.getMaxHealth());float before=z.getHealth();
            check(z.hurtServer(l,l.damageSources().playerAttack(p),damage),"Native outgoing attack refused");
            return (double)(before-z.getHealth());
        });
    }
    static double attr(TestServerContext server,net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a){
        return server.computeOnServer(s->s.overworld().players().getFirst().getAttributeValue(a));
    }
    static void view(ClientGameTestContext c,CameraType cam,boolean hudHidden,int fov,float pitch){
        c.runOnClient(mc->{mc.options.setCameraType(cam);mc.options.fov().set(fov);mc.player.setXRot(pitch);
            if(mc.gui.hud.isHidden()!=hudHidden)mc.gui.hud.toggle();});c.waitTicks(5);
    }
    static int film(ClientGameTestContext c,Path root,String stage,int start,int count,int interval){
        Path dir=root.resolve(stage);try{Files.createDirectories(dir);}catch(Exception ex){throw new RuntimeException(ex);}
        for(int i=0;i<count;i++){
            c.waitTicks(interval);Path dest=dir.resolve(String.format("frame-%04d.png",start+i));
            var f=new CompletableFuture<Void>();
            c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(dest);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));
            c.waitFor(mc->f.isDone(),200);f.join();
        }
        return start+count;
    }
    public void runTest(ClientGameTestContext c){
        Path filmRoot=c.computeOnClient(mc->mc.gameDirectory.toPath()).resolve("armor98-athena-ares-film");
        var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
        c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(35);});
        try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{
            settings.setName("Athena and Ares 98 passive audit");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);
            settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());
        }).create()){
            var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);c.waitTicks(15);
            server.runCommand("time set 18000");server.runCommand("weather clear");server.runCommand("gamerule minecraft:spawn_mobs false");
            server.runCommand("gamerule minecraft:advance_time false");
            server.runCommand("tp @p 0.5 280 -12.5 0 0");c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getY()-280)<2&&mc.level.hasChunk(0,-1),1200);
            server.runCommand("fill -32 279 -40 32 279 40 minecraft:polished_deepslate");c.waitTicks(16);
            server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.teleportTo(l,.5,280,-12.5,Set.of(),0,0,false);p.setDeltaMovement(Vec3.ZERO);return true;});c.waitTicks(8);
            server.runCommand("gamemode survival @p");
            server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setHealth(20);p.getFoodData().setFoodLevel(6);
                p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(OlympianArmor96Bridge.helm()));return true;});
            c.waitTicks(12);
            view(c,CameraType.THIRD_PERSON_FRONT,true,56,-8);film(c,filmRoot,"01-athena-front",0,8,4);
            view(c,CameraType.THIRD_PERSON_BACK,true,56,8);film(c,filmRoot,"02-athena-back",0,8,4);
            view(c,CameraType.THIRD_PERSON_FRONT,false,56,-8);
            UUID foe=zombie(server,.5,-8.5,100);
            // Native repeated hostile damage earns one adaptation stack per event.
            double first=0,last=0;int af=0;
            for(int i=1;i<=5;i++){
                double actual=incoming(server,foe,4,20);
                check(actual>.1,"No actual incoming damage "+i);if(i==1)first=actual;if(i==5)last=actual;
                int n=server.computeOnServer(s->OlympianArmor98AthenaAres.adaptation(s.overworld().players().getFirst()));
                check(n==i,"Athena adaptation stack after hit "+i+" = "+n);
                af=film(c,filmRoot,"03-athena-adaptation",af,5,4);c.waitTicks(5);
            }
            check(last<first*.88,"Actual matching damage did not decrease: "+first+" -> "+last);
            server.computeOnServer(s->{
                var l=s.overworld();var p=l.players().getFirst();var z=(LivingEntity)l.getEntity(foe);
                check(OlympianArmor98AthenaAres.adaptation(p,l.damageSources().mobAttack(z))==5,"Matching category maximum missing");
                check(OlympianArmor98AthenaAres.adaptation(p,l.damageSources().inFire())==0,"Adaptation leaked to unrelated source");
                check(close(OlympianArmor98AthenaAres.incomingFactor(p,l.damageSources().mobAttack(z),4),.80,.002),"Unexpected adaptation multiplier");
                check(close(OlympianArmor98AthenaAres.incomingFactor(p,l.damageSources().genericKill(),4),1,.002),"Administrative damage modified");
                return true;
            });
            System.out.println("ATHENA DIVINE ANALYSIS PASS: actual repeated damage "+first+" -> "+last+"; categories isolated; max 5/5");
            // Real combat and continuous observation of a visible hostile enemy.
            view(c,CameraType.FIRST_PERSON,false,70,0);c.runOnClient(mc->{mc.player.setYRot(0);mc.player.setXRot(0);});c.waitTicks(60);film(c,filmRoot,"04-athena-analysis",0,7,4);
            server.computeOnServer(s->{
                var l=s.overworld();var p=l.players().getFirst();var z=(LivingEntity)l.getEntity(foe);
                check(OlympianArmor98AthenaAres.analyzed(p,z),"Visible hostile failed native analysis");
                check(close(OlympianArmor98AthenaAres.outgoingFactor(p,z,l.damageSources().playerAttack(p),4),1.12,.002),"Analyzed target damage multiplier missing");
                return true;
            });
            double analyzedActual=outgoing(server,foe,4,true);check(analyzedActual>0,"Native analyzed hit failed");film(c,filmRoot,"04-athena-analysis",7,6,4);
            System.out.println("ATHENA WISDOM OF THE OWL PASS: analyzed victim, 12% outgoing multiplier, real native hit="+analyzedActual);
            // Optional projectile audit, kept separate so remote display/timing
            // peculiarities don't obscure all the deterministic passive checks.
            if(Boolean.getBoolean("everterra.armor98.foresightAudit")){
                server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setHealth(20);
                    p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));return true;});
                c.waitTicks(7);c.getInput().holdKey(o->o.keyUse);
                try{
                    c.waitTicks(8);
                    server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var owner=(LivingEntity)l.getEntity(foe);
                        check(p.isBlocking(),"Shield not blocking before arrow");
                        var a=new Arrow(l,p.getX(),p.getY()+1.28,p.getZ()+4.5,new ItemStack(Items.ARROW),null);
                        a.setOwner(owner);a.shoot(0,0,-1,.7f,0);check(l.addFreshEntity(a),"Foresight arrow spawn failed");return true;});
                    c.waitTicks(2);film(c,filmRoot,"05-athena-foresight",0,1,1);
                    boolean tracked=server.computeOnServer(s->OlympianArmor98AthenaAres.foresightTracking(s.overworld().players().getFirst()));
                    c.waitTicks(6);film(c,filmRoot,"05-athena-foresight",1,3,1);
                    boolean blessed=server.computeOnServer(s->OlympianArmor98AthenaAres.foresightActive(s.overworld().players().getFirst()));
                    check(tracked||blessed,"Approaching actual hostile projectile never tracked");
                    check(blessed,"Actual predicted shield block did not trigger Foresight");
                    System.out.println("ATHENA DIVINE FORESIGHT PASS: native hostile arrow detected and shield-block blessing active");
                }finally{c.getInput().releaseKey(o->o.keyUse);}
            }
            server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
                p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(OlympianArmor96Bridge.plate()));p.setHealth(20);return true;});
            c.waitTicks(12);
            check(server.computeOnServer(s->OlympianArmor98AthenaAres.adaptation(s.overworld().players().getFirst()))==0,"Athena resource leaked after removing helm");
            view(c,CameraType.THIRD_PERSON_FRONT,true,56,-8);film(c,filmRoot,"06-ares-front",0,8,4);
            view(c,CameraType.THIRD_PERSON_BACK,true,56,8);film(c,filmRoot,"07-ares-back",0,8,4);
            view(c,CameraType.THIRD_PERSON_FRONT,false,56,-8);
            double baseAttack=attr(server,Attributes.ATTACK_DAMAGE),baseSpeed=attr(server,Attributes.ATTACK_SPEED),baseKB=attr(server,Attributes.KNOCKBACK_RESISTANCE);
            // Alternate real player attack and real incoming mob attack; enough
            // ticks that each entity's ordinary i-frame window completes.
            int wf=0;for(int i=1;i<=10;i++){
                if((i&1)==1)outgoing(server,foe,4,true);else incoming(server,foe,4,20);
                int n=server.computeOnServer(s->OlympianArmor98AthenaAres.fury(s.overworld().players().getFirst()));
                check(n==i,"Ares Fury actual damage hit "+i+" -> "+n);
                wf=film(c,filmRoot,"08-ares-fury",wf,3,4);
            }
            check(attr(server,Attributes.ATTACK_DAMAGE)>=baseAttack*1.19,"Fury 20% attack modifier missing");
            check(attr(server,Attributes.ATTACK_SPEED)>=baseSpeed*1.09,"Fury 10% attack speed missing");
            check(attr(server,Attributes.KNOCKBACK_RESISTANCE)>baseKB+.29,"Fury 30% KB resistance missing");
            System.out.println("ARES ENDLESS WAR PASS: 10/10 from actual outgoing and incoming events; native attributes verified");
            // Record critical thresholds with no Athena, preserving real resource.
            server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var z=(LivingEntity)l.getEntity(foe);
                p.setHealth(9);check(close(OlympianArmor98AthenaAres.outgoingFactor(p,z,l.damageSources().playerAttack(p),4),1.10,.002),"Wounded +10% missing");
                p.setHealth(4);check(close(OlympianArmor98AthenaAres.outgoingFactor(p,z,l.damageSources().playerAttack(p),4),1.20,.002),"Critical +20% missing");
                check(close(OlympianArmor98AthenaAres.incomingFactor(p,l.damageSources().mobAttack(z),4),.85,.002),"Critical 15% reduction missing");
                return true;});
            film(c,filmRoot,"09-ares-critical",0,4,4);double healthy=incoming(server,foe,3,20);c.waitTicks(22);
            double low=incoming(server,foe,3,4);film(c,filmRoot,"09-ares-critical",4,4,3);check(low>0&&low<healthy*.93,"Actual critical health reduction failed: "+healthy+" vs "+low);
            System.out.println("ARES BLOOD OF BATTLE PASS: real critical mitigation "+healthy+" -> "+low+", exclusive outgoing thresholds");
            // Native kill event, 3% max-health restorative proc and max Fury blessing.
            c.waitTicks(4);UUID weak=zombie(server,1.5,-8.5,20);
            server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var z=(LivingEntity)l.getEntity(weak);p.setHealth(10);z.setHealth(1);
                check(z.hurtServer(l,l.damageSources().playerAttack(p),12),"Native kill refused");check(!z.isAlive(),"Target did not die");return true;});
            double healed=server.computeOnServer(s->(double)s.overworld().players().getFirst().getHealth());
            check(healed>10.50,"Kill heal missing: "+healed);
            check(server.computeOnServer(s->OlympianArmor98AthenaAres.warBlessingActive(s.overworld().players().getFirst())),"Fury 10 kill blessing missing");
            check(attr(server,Attributes.ATTACK_SPEED)>baseSpeed*1.19,"Triumph attack speed missing");
            film(c,filmRoot,"10-ares-triumph",0,5,3);UUID weak2=zombie(server,1.5,-9.5,20);
            server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var z=(LivingEntity)l.getEntity(weak2);z.setHealth(1);z.hurtServer(l,l.damageSources().playerAttack(p),12);return true;});
            check(close(server.computeOnServer(s->(double)s.overworld().players().getFirst().getHealth()),healed,.04),"Kill heal bypassed cooldown");
            System.out.println("ARES CONQUEROR'S TRIUMPH PASS: "+healed+" health, blessing, actual kill cooldown");
            server.computeOnServer(s->{s.overworld().players().getFirst().setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);return true;});c.waitTicks(5);
            check(server.computeOnServer(s->OlympianArmor98AthenaAres.fury(s.overworld().players().getFirst()))==0,"Fury leaked on removal");
            check(close(attr(server,Attributes.ATTACK_DAMAGE),baseAttack,.03),"Fury attack attribute leaked");
            check(close(attr(server,Attributes.ATTACK_SPEED),baseSpeed,.03),"Fury speed attribute leaked");
            server.computeOnServer(s->{s.overworld().players().getFirst().setItemSlot(EquipmentSlot.CHEST,new ItemStack(OlympianArmor96Bridge.plate()));return true;});c.waitTicks(4);
            UUID weak3=zombie(server,1.5,-10.5,20);
            server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var z=(LivingEntity)l.getEntity(weak3);z.setHealth(1);z.hurtServer(l,l.damageSources().playerAttack(p),12);return true;});
            check(close(server.computeOnServer(s->(double)s.overworld().players().getFirst().getHealth()),healed,.05),"Equip cycling bypassed heal cooldown");
            server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setHealth(20);
                p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(com.everterra.next.mining.OlympianArmor96.OWLCREST_HELM));
                p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(com.everterra.next.mining.OlympianArmor96.WARBORN_PLATE));
                p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(com.everterra.next.mining.OlympianArmor96.DIVINE_FORGED_GREAVES));
                p.setItemSlot(EquipmentSlot.FEET,new ItemStack(com.everterra.next.mining.OlympianArmor96.TALARIA));return true;});
            c.waitTicks(10);view(c,CameraType.THIRD_PERSON_FRONT,true,56,-8);film(c,filmRoot,"11-full-set-front",0,12,4);
            view(c,CameraType.THIRD_PERSON_BACK,true,56,8);film(c,filmRoot,"12-full-set-back",0,12,4);
            System.out.println("ALPHA PASS ATHENA ARES native slot, actual damage, stacks, analysis, thresholds, kill, cooldown, removal");
        }
    }
    /** Physical ItemStack uses existing registered IDs on the integrated candidate. */
    private static final class OlympianArmor96Bridge {
        static Item helm(){return com.everterra.next.mining.OlympianArmor96.OWLCREST_HELM;}
        static Item plate(){return com.everterra.next.mining.OlympianArmor96.WARBORN_PLATE;}
    }
}