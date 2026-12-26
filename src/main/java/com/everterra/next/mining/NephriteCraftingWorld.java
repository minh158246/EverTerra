package com.everterra.next.mining;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Jade crafting and wearable item prototypes. No equipment effects until the balance design is approved.
 * Slot membership is data-driven so neither Trinkets nor Curios is a required dependency. */
public final class NephriteCraftingWorld {
    public static Item POLISHED, PENDANT, RING, BRACELET, SEAL, BOWL, THUNDER_PENDANT, FROSTCORE_RING;
    public static Block STORAGE_BLOCK;
    private NephriteCraftingWorld() {}
    private static Identifier id(String path){return Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,path);}
    private static Item item(String path, int maxCount, Rarity rarity){
        var key=ResourceKey.create(Registries.ITEM,id(path));
        return Registry.register(BuiltInRegistries.ITEM,key,new Item(new Item.Properties().setId(key).stacksTo(maxCount).rarity(rarity)));
    }
    private static Item trinket(String path){var key=ResourceKey.create(Registries.ITEM,id(path));return Registry.register(BuiltInRegistries.ITEM,key,new JadeAccessoryWorld.JadeTrinket(new Item.Properties().setId(key).stacksTo(1).rarity(Rarity.COMMON),path));}
    public static void register(){
        POLISHED=item("polished_nephrite",64,Rarity.COMMON);
        PENDANT=trinket("jade_pendant");
        RING=trinket("jade_ring");
        BRACELET=trinket("jade_bracelet");
        SEAL=item("jade_seal",16,Rarity.COMMON);
        BOWL=item("jade_bowl",16,Rarity.COMMON);
        var thunderKey=ResourceKey.create(Registries.ITEM,id("thunder_pendant")); THUNDER_PENDANT=Registry.register(BuiltInRegistries.ITEM,thunderKey,new HeavenstormWorld.Talisman(new Item.Properties().setId(thunderKey).stacksTo(1).rarity(Rarity.RARE)));
        var frostKey=ResourceKey.create(Registries.ITEM,id("frostcore_ring")); FROSTCORE_RING=Registry.register(BuiltInRegistries.ITEM,frostKey,new FrostRelicWorld.Ring(new Item.Properties().setId(frostKey).stacksTo(1).rarity(Rarity.RARE)));
        var key=ResourceKey.create(Registries.BLOCK,id("nephrite_block"));
        STORAGE_BLOCK=Registry.register(BuiltInRegistries.BLOCK,key,new Block(BlockBehaviour.Properties.of()
          .strength(4f,6f).requiresCorrectToolForDrops().sound(SoundType.STONE).setId(key)));
        var itemKey=ResourceKey.create(Registries.ITEM,id("nephrite_block"));
        Registry.register(BuiltInRegistries.ITEM,itemKey,new BlockItem(STORAGE_BLOCK,new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out->{
            out.accept(POLISHED);out.accept(PENDANT);out.accept(RING);out.accept(BRACELET);
            out.accept(SEAL);out.accept(BOWL);out.accept(THUNDER_PENDANT);out.accept(FROSTCORE_RING);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(out->out.accept(STORAGE_BLOCK));
    }
}
