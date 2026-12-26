package everterra.alpha;
import com.everterra.next.mining.*;
import eu.pb4.trinkets.api.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import java.nio.file.Path;
import java.nio.file.Files;

public final class AlphaClientTest implements FabricClientGameTest {
    static final String[] IDS={"nephrite_ore","deepslate_nephrite_ore","raw_nephrite","polished_nephrite","nephrite_block",
        "jade_pendant","jade_ring","jade_bracelet","jade_seal","jade_bowl","thunder_pendant","frostcore_ring","stormvein_ore","stormshard","thunder_decree"};
    public void runTest(ClientGameTestContext client){
        var root=client.computeOnClient(mc->mc.gameDirectory.toPath());
        try{Files.createDirectories(root.resolve("showcase-frames"));}catch(Exception e){throw new RuntimeException(e);}
        var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
        client.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
        try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{
            settings.setName("EverTerra Item Gallery");settings.setSeed("2840588629480085028");
            settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());
        }).create()){
            var server=world.getServer();client.waitFor(mc->mc.player!=null&&mc.level!=null,1200);client.waitTicks(50);
            server.runCommand("fill -10 109 -10 10 109 10 minecraft:polished_deepslate");
            server.runCommand("fill -6 110 6 6 115 6 minecraft:deepslate_bricks");
            server.runCommand("fill -6 110 5 -6 115 5 minecraft:polished_blackstone_bricks");
            server.runCommand("fill 6 110 5 6 115 5 minecraft:polished_blackstone_bricks");
            server.runCommand("fill -5 110 4 5 110 4 minecraft:smooth_stone");
            server.runCommand("setblock -4 111 4 everterra_next:nephrite_ore");
            server.runCommand("setblock -2 111 4 everterra_next:deepslate_nephrite_ore");
            server.runCommand("setblock 0 111 4 everterra_next:nephrite_block");
            server.runCommand("setblock 2 111 4 everterra_next:stormvein_ore");
            server.runCommand("setblock 4 111 4 everterra_next:stormvein_ore");
            server.runCommand("weather clear 100000");server.runCommand("time set 6000");
            server.runCommand("tp @p 0.5 110 -3.5 0 3");client.waitTicks(25);
            for(int i=0;i<0;i++){
                server.runCommand("item replace entity @p hotbar.0 with everterra_next:"+IDS[i]);
                client.waitTicks(10);
                shot(client,root.resolve(String.format("item-%02d-%s.png",i,IDS[i])));
            }
            // Actual selected-point cast, then walk forward into the marked zone.
            server.runCommand("tp @p 0.5 110 -4.5 0 24");
            server.runCommand("item replace entity @p hotbar.0 with everterra_next:thunder_decree");
            server.computeOnServer(s->{var p=s.overworld().players().getFirst();var a=TrinketsApi.getAttachment(p);a.getSlotAccess("chest/necklace",0).set(new ItemStack(NephriteCraftingWorld.THUNDER_PENDANT));return true;});
            server.runCommand("gamemode survival @p");client.waitTicks(15);
            var frames=root.resolve("showcase-frames");
            int frame=0;
            for(int i=0;i<8;i++){shot(client,frames.resolve(String.format("frame-%04d.png",frame++)));client.waitTicks(2);}
            server.computeOnServer(s->{var player=s.overworld().players().getFirst();var item=player.getItemInHand(InteractionHand.MAIN_HAND);var result=item.getItem().use(s.overworld(),player,InteractionHand.MAIN_HAND);if(result!=InteractionResult.SUCCESS_SERVER)throw new IllegalStateException("cast failed "+result);return true;});
            for(int i=0;i<3;i++){shot(client,frames.resolve(String.format("frame-%04d.png",frame++)));client.waitTicks(2);}
            client.getInput().holdKey(o->o.keyUp);client.getInput().holdKey(o->o.keySprint);
            for(int i=0;i<5;i++){shot(client,frames.resolve(String.format("frame-%04d.png",frame++)));client.waitTicks(2);}
            client.getInput().releaseKey(o->o.keyUp);client.getInput().releaseKey(o->o.keySprint);
            for(int i=0;i<35;i++){shot(client,frames.resolve(String.format("frame-%04d.png",frame++)));client.waitTicks(2);}
            int charge=server.computeOnServer(s->{var p=s.overworld().players().getFirst();return HeavenstormWorld.active(HeavenstormWorld.equipped(p),s.overworld().getGameTime()).length;});
            System.out.println("SHOWCASE capture frames="+frame+" charge="+charge);
            System.out.println("ALPHA PASS showcase-items");
        }
    }
    static void shot(ClientGameTestContext client,Path path){
        client.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{
            try(img){img.writeToFile(path);}catch(Exception e){throw new RuntimeException(e);}
        }));
    }
}
