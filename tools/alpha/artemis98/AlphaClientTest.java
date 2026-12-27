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
        var victims=List.of(husk(s,.5,13.5),husk(s,-3.0,15.5),husk(s,4.0,15.5));c.waitTicks(5);
        long split=Artemis98CrescentHunt.eventCount(2),shot=Artemis98CrescentHunt.eventCount(3),hit=Artemis98CrescentHunt.eventCount(4);
        if(input){c.runOnClient(mc->ClientPlayNetworking.send(new Artemis98Skills.Input(0)));c.waitTicks(5);check(focus(s)==0,"Full Moon Focus not consumed");check(s.computeOnServer(sv->Artemis98Skills.cooldown(sv.overworld().players().getFirst(),0))>0,"No root cooldown");}
        else check(s.computeOnServer(sv->Artemis98CrescentHunt.cast(sv.overworld().players().getFirst(),full)),"Z rejected");
        film(c,s,root,full?"z-full":"z-normal",55,3);
        check(Artemis98CrescentHunt.eventCount(2)>split,"Z did not split");
        check(Artemis98CrescentHunt.eventCount(3)-shot>=(full?5:3),"Z projectile count");
        check(Artemis98CrescentHunt.eventCount(4)>hit,"Z no actual hostile hits");
        discard(s,victims);c.waitTicks(12);System.out.println("ALPHA ARTEMIS Z "+full+" PASS");
    }
    static void castX(ClientGameTestContext c,TestServerContext s,Path root,boolean full){
        var victims=List.of(husk(s,8.5,5.5),husk(s,9.5,8.5),husk(s,10.5,7.5));c.waitTicks(5);
        long launch=Artemis98PhantomHunt.count(1),turn=Artemis98PhantomHunt.count(2),hit=Artemis98PhantomHunt.count(3);
        check(s.computeOnServer(sv->Artemis98PhantomHunt.cast(sv.overworld().players().getFirst(),full)),"X rejected");
        check(s.computeOnServer(sv->Artemis98PhantomHunt.activeComets(sv.overworld().players().getFirst()))>=1,"No real comet after cast");
        film(c,s,root,full?"x-full":"x-normal",175,5);
        check(Artemis98PhantomHunt.count(1)-launch==(full?7:5),"Incorrect Lunar Pursuit projectile count");
        check(Artemis98PhantomHunt.count(2)>turn,"No guided comet turn");
        check(Artemis98PhantomHunt.count(3)>hit,"No confirmed comet hit");
        check(s.computeOnServer(sv->Artemis98PhantomHunt.activeComets(sv.overworld().players().getFirst()))==0,"Comets did not expire");
        discard(s,victims);c.waitTicks(10);System.out.println("ALPHA ARTEMIS X "+full+" PASS");
    }
    static void castR(ClientGameTestContext c,TestServerContext s,Path root,boolean full){
        var victims=List.of(husk(s,.5,7.5),husk(s,-2.5,8.5),husk(s,3.5,8.5));c.waitTicks(5);
        long v=Artemis98Moonfall.count("volley"),ar=Artemis98Moonfall.count("arrow"),fin=Artemis98Moonfall.count("final.hit"),clean=Artemis98Moonfall.count("cleanup");
        check(s.computeOnServer(sv->Artemis98Moonfall.cast(sv.overworld().players().getFirst(),full)),"R rejected");
        // After aim is server-authoritative, pitch up to film the actual moon and final descent.
        c.runOnClient(mc->mc.player.setXRot(-22));film(c,s,root,full?"r-full":"r-normal",172,5);
        check(Artemis98Moonfall.count("volley")-v==(full?4:3),"R volley count");
        check(Artemis98Moonfall.count("arrow")-ar==(full?24:21),"R arrow count");
        check(Artemis98Moonfall.count("final.hit")>fin,"R final no damage");
        check(Artemis98Moonfall.count("cleanup")>clean,"R cleanup");
        discard(s,victims);c.runOnClient(mc->mc.player.setXRot(0));c.waitTicks(10);System.out.println("ALPHA ARTEMIS R "+full+" PASS");
    }
    public void runTest(ClientGameTestContext c){
        var root=c.computeOnClient(mc->mc.gameDirectory.toPath()).resolve("artemis98-film");
        var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
        c.runOnClient(mc->{mc.options.renderDistance().set(6);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(35);mc.options.fov().set(70);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
        try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Artemis98 acceptance");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
            var s=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);c.waitTicks(15);
            s.runCommand("time set 13000");s.runCommand("weather clear");s.runCommand("gamerule minecraft:spawn_mobs false");s.runCommand("gamerule minecraft:advance_time false");
            s.runCommand("tp @p 0.5 280 -12.5 0 0");c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getY()-280)<2&&mc.level.hasChunk(0,-1),1200);c.waitTicks(15);
            s.runCommand("fill -32 279 -40 32 279 40 minecraft:polished_deepslate");c.waitTicks(16);pos(s,.5,280,-12.5,0,0);c.waitTicks(25);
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