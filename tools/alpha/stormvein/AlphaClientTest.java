package everterra.alpha;
import com.everterra.next.mining.*;
import eu.pb4.trinkets.api.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import java.nio.file.Path;
import java.util.Arrays;

public final class AlphaClientTest implements FabricClientGameTest {
    static void require(boolean check,String label){if(!check)throw new IllegalStateException(label);}
    static ItemStack st(Item i){return i==null?ItemStack.EMPTY:new ItemStack(i);}
    public void runTest(ClientGameTestContext client){
        var root=client.computeOnClient(mc->mc.gameDirectory.toPath());
        var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
        client.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
        try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{
            settings.setName("EverTerra Stormvein test");settings.setSeed("2840588629480085028");
            settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());
        }).create()){
            var server=world.getServer();client.waitFor(mc->mc.player!=null&&mc.level!=null,1200);client.waitTicks(50);
            server.runCommand("fill -9 109 -9 9 109 9 minecraft:stone");
            server.runCommand("tp @p 0.5 110 0.5 0 0");
            server.runCommand("weather clear 100000");
            server.runCommand("time set 6000");
            server.runCommand("gamerule minecraft:fire_spread false");
            server.runCommand("setblock 3 110 2 everterra_next:stormvein_ore");
            server.runCommand("setblock 3 111 2 everterra_next:stormvein_ore");
            server.runCommand("setblock 4 110 2 everterra_next:stormvein_ore");
            server.runCommand("give @p everterra_next:stormshard 2");
            server.runCommand("item replace entity @p hotbar.0 with everterra_next:thunder_decree");
            server.runCommand("item replace entity @p hotbar.1 with everterra_next:stormshard");
            server.runCommand("item replace entity @p hotbar.2 with everterra_next:stormvein_ore");
            server.runCommand("item replace entity @p hotbar.3 with everterra_next:thunder_pendant");
            server.runCommand("tp @p 0.5 110 0.5 -55 6");
            client.waitTicks(25);shot(client,root,"stormvein-ore-and-items"); try{java.nio.file.Files.createDirectories(root.resolve("aura-frames"));}catch(Exception e){throw new RuntimeException(e);} for(int frame=0;frame<32;frame++){shot(client,root.resolve("aura-frames"),String.format("frame-%04d",frame));client.waitTicks(2);}
            server.computeOnServer(s->{
                var l=s.overworld();
                var key=ResourceKey.create(Registries.RECIPE,Identifier.parse("everterra_next:thunder_decree"));
                var rec=(CraftingRecipe)s.getRecipeManager().byKey(key).orElseThrow().value();
                var sh=StormveinWorld.SHARD;var n=NephriteCraftingWorld.POLISHED;
                var grid=CraftingInput.of(3,3,Arrays.stream(new Item[]{sh,Items.AMETHYST_SHARD,sh,n,Items.BLAZE_ROD,n,sh,Items.GOLD_INGOT,sh}).map(AlphaClientTest::st).toList());
                require(rec.matches(grid,l)&&rec.assemble(grid).is(StormveinWorld.DECREE),"thunder decree recipe");
                require(!l.getBlockState(new BlockPos(3,110,2)).getValue(StormveinWorld.NATURAL),"placed ore natural");
                require(StormveinWorld.findExposedNatural(l,new BlockPos(0,110,0))==null,"placed ore should not trigger");
                var oldGrid=CraftingInput.of(3,3,Arrays.stream(new Item[]{null,sh,null,Items.COPPER_INGOT,n,Items.COPPER_INGOT,null,sh,null}).map(AlphaClientTest::st).toList());require(!rec.matches(oldGrid,l),"early-game recipe still accepted");System.out.println("STORM PASS mid-game recipe and placed ore inert");
                var player=l.players().getFirst();var acc=TrinketsApi.getAttachment(player);
                var slot=acc.getSlotAccess("chest/necklace",0);var talisman=st(NephriteCraftingWorld.THUNDER_PENDANT);
                require(TrinketSlotUtils.mayPlace(slot,talisman)&&slot.set(talisman),"equipment");
                player.setItemInHand(InteractionHand.MAIN_HAND,st(StormveinWorld.DECREE));
                require(HeavenstormWorld.equipped(player).is(NephriteCraftingWorld.THUNDER_PENDANT),"reflection slot access");
                return true;
            });
            // Verify registered configured feature actually makes natural-state ore, located in a separate test pocket.
            server.runCommand("fill 16 106 -5 26 114 5 minecraft:stone");
            for(int xx=18;xx<=24;xx+=2){for(int zz=-2;zz<=2;zz+=2){server.runCommand("place feature everterra_next:ore_stormvein "+xx+" 110 "+zz);}}
            var ore=server.computeOnServer(s->{
                var l=s.overworld();BlockPos hit=null;int natural=0;
                for(BlockPos b:BlockPos.betweenClosed(new BlockPos(16,106,-5),new BlockPos(26,114,5))){
                    var state=l.getBlockState(b);
                    if(state.is(StormveinWorld.ORE)&&state.getValue(StormveinWorld.NATURAL)){natural++;hit=b.immutable();}
                }
                require(natural>0,"configured feature produced no natural ore");
                System.out.println("STORM PASS actual configured feature natural ore="+natural);
                return new int[]{hit.getX(),hit.getY(),hit.getZ()};
            });
            int countBefore=server.computeOnServer(s->{var inv=s.overworld().players().getFirst().getInventory();int total=0;for(int i=0;i<inv.getContainerSize();i++){var st=inv.getItem(i);if(st.is(StormveinWorld.SHARD))total+=st.getCount();}return total;});
            server.runCommand("loot give @p mine "+ore[0]+" "+ore[1]+" "+ore[2]+" minecraft:iron_pickaxe");
            int countAfter=server.computeOnServer(s->{var inv=s.overworld().players().getFirst().getInventory();int total=0;for(int i=0;i<inv.getContainerSize();i++){var st=inv.getItem(i);if(st.is(StormveinWorld.SHARD))total+=st.getCount();}return total;});
            require(countAfter>countBefore,"Stormshard mining loot not given");
            System.out.println("STORM PASS iron pick Stormshard loot "+countBefore+" -> "+countAfter);
            server.runCommand("gamemode survival @p");client.waitTicks(10);
            server.computeOnServer(s->{
                var player=s.overworld().players().getFirst();player.setShiftKeyDown(false); player.snapTo(0.5,110,0.5,0,45);
                var target=player.pick(24,1,false);require(target instanceof net.minecraft.world.phys.BlockHitResult && target.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK,"aimed block"); var targetBlock=((net.minecraft.world.phys.BlockHitResult)target).getBlockPos().above(); var held=player.getItemInHand(InteractionHand.MAIN_HAND);
                var result=held.getItem().use(s.overworld(),player,InteractionHand.MAIN_HAND);
                require(result==InteractionResult.SUCCESS_SERVER,"self invocation failed "+result);
                require(held.getDamageValue()==1&&player.getCooldowns().isOnCooldown(held),"decree durability/cooldown"); require(player.hasEffect(net.minecraft.world.effect.MobEffects.SPEED),"speed buff missing"); require(HeavenstormWorld.active(HeavenstormWorld.equipped(player),s.overworld().getGameTime()).length==0,"cast immediately charged");
                require(held.getItem().use(s.overworld(),player,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"cooldown ignored");
                player.setShiftKeyDown(false); player.setPos(targetBlock.getX()+.5,targetBlock.getY(),targetBlock.getZ()+.5); System.out.println("STORM PASS aimed Thunder Decree invocation and cooldown");
                return true;
            });
            client.waitTicks(15);shot(client,root,"thunder-decree-marker"); client.waitTicks(17);shot(client,root,"thunder-decree-cast");client.waitTicks(20);
            server.computeOnServer(s->{
                var l=s.overworld();var player=l.players().getFirst();var talisman=HeavenstormWorld.equipped(player);
                long now=l.getGameTime();int before=HeavenstormWorld.active(talisman,now).length;
                require(before==1,"real lightning layer expected 1 got "+before);
                require(player.getHealth()>19,"lightning damaged wearer health="+player.getHealth());
                var bolt=EntityTypes.LIGHTNING_BOLT.create(l,EntitySpawnReason.TRIGGERED);
                player.thunderHit(l,bolt);player.thunderHit(l,bolt);
                require(HeavenstormWorld.active(talisman,now).length==2,"unique bolt guard");
                for(int i=0;i<8;i++)player.thunderHit(l,EntityTypes.LIGHTNING_BOLT.create(l,EntitySpawnReason.TRIGGERED));
                require(HeavenstormWorld.active(talisman,now).length==10,"10 layer cap");
                player.thunderHit(l,EntityTypes.LIGHTNING_BOLT.create(l,EntitySpawnReason.TRIGGERED));
                require(HeavenstormWorld.active(talisman,now).length==10,"cap overflow");
                var damage=player.getAttribute(Attributes.ATTACK_DAMAGE);
                require(damage.hasModifier(Identifier.parse("everterra_next:heavenstorm_burst")),"full charge burst");
                var pig=EntityTypes.PIG.create(l,EntitySpawnReason.TRIGGERED);
                pig.setPos(player.getX()+2,player.getY(),player.getZ());l.addFreshEntity(pig);
                pig.hurtServer(l,l.damageSources().playerAttack(player),5);
                require(HeavenstormWorld.active(talisman,now).length==9,"burst did not consume layer");
                require(HeavenstormWorld.active(talisman,now+HeavenstormWorld.MAX_DECAY_TICKS+1).length==0,"expiry failed");
                System.out.println("STORM PASS absorption, duplicate bolt guard, cap, charged strike, expiry");
                return true;
            });
            var taggedPig=server.computeOnServer(s->{
                var l=s.overworld();var p=l.players().getFirst();var pig=EntityTypes.COW.create(l,EntitySpawnReason.TRIGGERED);
                pig.setPos(p.getX()+3,p.getY(),p.getZ());l.addFreshEntity(pig);
                require(p.getMainHandItem().is(StormveinWorld.DECREE),"orb not held");
                require(pig.hurtServer(l,l.damageSources().playerAttack(p),1),"mark damage failed");
                return pig.getUUID();
            });
            client.waitTicks(24);
            server.computeOnServer(s->{
                var l=s.overworld();var pig=(net.minecraft.world.entity.LivingEntity)l.getEntity(taggedPig);
                float before=pig.getHealth();pig.thunderHit(l,EntityTypes.LIGHTNING_BOLT.create(l,EntitySpawnReason.TRIGGERED));
                require(before-pig.getHealth()>=7.9f,"Storm Mark bonus missing before="+before+" after="+pig.getHealth());
                System.out.println("STORM PASS real lightning marked target damage="+(before-pig.getHealth()));
                return true;
            });
            server.runCommand("setblock 2 110 0 everterra_next:stormvein_ore[natural=true]");
            server.computeOnServer(s->{
                var l=s.overworld();var player=l.players().getFirst();
                var slot=TrinketsApi.getAttachment(player).getSlotAccess("chest/necklace",0);
                slot.set(st(NephriteCraftingWorld.THUNDER_PENDANT));
                require(StormveinWorld.findExposedNatural(l,player.blockPosition())!=null,"natural vein not found");
                return true;
            });
            client.waitTicks(85);
            server.computeOnServer(s->{
                var p=s.overworld().players().getFirst();
                int charge=HeavenstormWorld.active(HeavenstormWorld.equipped(p),s.overworld().getGameTime()).length;
                require(charge>=1,"natural hazard did not strike nearby player");
                System.out.println("STORM PASS automatic natural vein lightning layers="+charge);
                return true;
            });
            shot(client,root,"stormvein-hazard-zone");client.waitTicks(10);
            System.out.println("ALPHA PASS stormvein");
        }
    }
    static void shot(ClientGameTestContext client,Path root,String name){
        client.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{
            try(img){img.writeToFile(root.resolve(name+".png"));}catch(Exception e){throw new RuntimeException(e);}
        }));
    }
}
