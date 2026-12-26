package everterra.alpha;
import com.everterra.next.mining.NephriteCraftingWorld;
import com.everterra.next.mining.NephriteOreWorld;
import eu.pb4.trinkets.api.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import java.nio.file.Path;
import java.util.List;
import java.util.Arrays;

public final class AlphaClientTest implements FabricClientGameTest {
    static Item n=NephriteCraftingWorld.POLISHED, p=NephriteCraftingWorld.PENDANT,r=NephriteCraftingWorld.RING,b=NephriteCraftingWorld.BRACELET;
    static ItemStack stack(Item i){return i==null?ItemStack.EMPTY:new ItemStack(i);}
    static CraftingInput grid(int w,int h, Item... slots){return CraftingInput.of(w,h,Arrays.stream(slots).map(AlphaClientTest::stack).toList());}
    static void require(boolean v,String s){if(!v) throw new IllegalStateException(s);}
    static void craft(MinecraftServer s,String name,CraftingInput input,Item output,int count){
        var key=ResourceKey.create(Registries.RECIPE,Identifier.parse("everterra_next:"+name));
        var recipe=(CraftingRecipe)s.getRecipeManager().byKey(key).orElseThrow(()->new IllegalStateException("Missing recipe "+name)).value();
        require(recipe.matches(input,s.overworld()),"Input pattern failed "+name);
        var result=recipe.assemble(input);
        require(result.is(output)&&result.getCount()==count,"Output failed "+name);
        System.out.println("JADE RECIPE PASS "+name+" count="+count);
    }
    public void runTest(ClientGameTestContext client){
        var root=client.computeOnClient(mc->mc.gameDirectory.toPath());
        var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
        client.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);});
        try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{
            settings.setName("EverTerra Jade crafting");settings.setSeed("2840588629480085028");
            settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());
        }).create()){
            var server=world.getServer();client.waitFor(mc->mc.player!=null&&mc.level!=null,1200);client.waitTicks(70);
            server.computeOnServer(s->{
                var level=s.overworld();
                var key=ResourceKey.create(Registries.RECIPE,Identifier.parse("everterra_next:polished_nephrite"));
                var rec=(StonecutterRecipe)s.getRecipeManager().byKey(key).orElseThrow().value();
                var in=new SingleRecipeInput(stack(NephriteOreWorld.RAW));
                require(rec.matches(in,level)&&rec.assemble(in).is(n),"stonecutting failed");
                System.out.println("JADE RECIPE PASS polished_nephrite");
                var storage=NephriteCraftingWorld.STORAGE_BLOCK.asItem();
                craft(s,"nephrite_block",grid(2,2,n,n,n,n),storage,1);
                craft(s,"nephrite_block_unpack",grid(1,1,storage),n,4);
                craft(s,"jade_pendant",grid(2,1,n,Items.STRING),p,1);
                craft(s,"jade_ring",grid(3,3,null,Items.GOLD_NUGGET,null,Items.GOLD_NUGGET,n,Items.GOLD_NUGGET,null,Items.GOLD_NUGGET,null),r,1);
                craft(s,"jade_bracelet",grid(3,3,null,n,null,n,null,n,null,n,null),b,1);
                craft(s,"jade_seal",grid(1,3,n,n,Items.GOLD_INGOT),NephriteCraftingWorld.SEAL,1);
                craft(s,"jade_bowl",grid(3,2,n,null,n,null,n,null),NephriteCraftingWorld.BOWL,1);
                craft(s,"thunder_pendant",grid(3,3,null,net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.parse("minecraft:lightning_rod")),null,n,Items.NETHER_STAR,n,null,p,null),NephriteCraftingWorld.THUNDER_PENDANT,1);
                craft(s,"frostcore_ring",grid(3,3,null,Items.NETHERITE_INGOT,null,Items.BLUE_ICE,r,Items.BLUE_ICE,null,Items.DRAGON_BREATH,null),NephriteCraftingWorld.FROSTCORE_RING,1);
                return true;
            });
            String[] items={"polished_nephrite","jade_pendant","jade_ring","jade_bracelet","jade_seal","jade_bowl","thunder_pendant","frostcore_ring","nephrite_block"};
            for(int i=0;i<items.length;i++) server.runCommand("item replace entity @p hotbar."+i+" with everterra_next:"+items[i]);
            server.runCommand("gamemode survival @p");
            client.waitTicks(20);
            // isolated API slot validation before rendering the UI
            
            if(FabricLoader.getInstance().isModLoaded("trinkets_updated")){
                server.computeOnServer(s->{
                    var player=s.overworld().players().getFirst();
                    var a=TrinketsApi.getAttachment(player);
                    System.out.println("JADE SLOTS available="+a.getInventories().keySet());
                    equip(a,"chest/necklace",p);
                    equip(a,"hand/ring",r);
                    equip(a,"hand/bracelet",b);
                    equip(a,"chest/necklace",NephriteCraftingWorld.THUNDER_PENDANT);
                    equip(a,"offhand/ring",NephriteCraftingWorld.FROSTCORE_RING);
                    require(!TrinketSlotUtils.isSlotCompatible(a.getSlotAccess("chest/necklace",0),stack(r)),"ring accepted in necklace");
                    require(a.isEquipped(NephriteCraftingWorld.THUNDER_PENDANT)&&a.isEquipped(NephriteCraftingWorld.FROSTCORE_RING),"advanced not equipped");
                    System.out.println("JADE SLOTS PASS five items, wrong slot rejected");
                    return true;
                });
                
            }
            client.waitTicks(10); System.out.println("ALPHA PASS jade-crafting"); shot(client,root,"jade-hotbar"); client.waitTicks(10);
        }
    }
    static void equip(TrinketAttachment a,String name,Item item){
        var slot=a.getSlotAccess(name,0);
        require(slot!=null&&slot.isValid(),"Missing slot "+name);
        var stack=stack(item);
        require(TrinketSlotUtils.isSlotCompatible(slot,stack),"Slot compatibility "+name+" "+item);
        require(TrinketSlotUtils.mayPlace(slot,stack),"Slot rejected "+name+" "+item);
        require(slot.set(stack)&&slot.get().is(item)&&a.isEquipped(item),"Equip failed "+name+" "+item);
        System.out.println("JADE EQUIP PASS "+name+" "+item);
    }
    static void shot(ClientGameTestContext client,Path root,String name){
        client.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{
            try(img){img.writeToFile(root.resolve(name+".png"));}catch(Exception e){throw new RuntimeException(e);}
        }));
    }
}
