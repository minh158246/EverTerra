package com.everterra.next.mining;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;

/** First Kunlun geological resource prototype. Mountain placement will later
 * be narrowed by the custom regional biome's igneous/carbonate contact zones. */
public final class NephriteOreWorld {
    private NephriteOreWorld(){}
    public static Block ORE,DEEP_ORE;
    public static Item RAW;
    private static Identifier id(String path){return Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,path);}
    private static Block ore(String path,boolean deep){
        var key=ResourceKey.create(Registries.BLOCK,id(path));
        var itemKey=ResourceKey.create(Registries.ITEM,id(path));
        var props=BlockBehaviour.Properties.of().strength(deep?4.5f:3.2f,6.0f)
                .requiresCorrectToolForDrops().sound(deep?SoundType.DEEPSLATE:SoundType.STONE).setId(key);
        var block=Registry.register(BuiltInRegistries.BLOCK,key,new DropExperienceBlock(UniformInt.of(1,3),props));
        Registry.register(BuiltInRegistries.ITEM,itemKey,new BlockItem(block,new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        return block;
    }
    public static void register(){
        ORE=ore("nephrite_ore",false);
        DEEP_ORE=ore("deepslate_nephrite_ore",true);
        var key=ResourceKey.create(Registries.ITEM,id("raw_nephrite"));
        RAW=Registry.register(BuiltInRegistries.ITEM,key,new Item(new Item.Properties().setId(key)));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(out->{out.accept(ORE);out.accept(DEEP_ORE);});
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out->out.accept(RAW));
        // Experimental foothill/mountain distribution until the Kunlun biome system exists.
        var mountain=BiomeSelectors.includeByKey(ResourceKey.create(Registries.BIOME,id("kunlun_jade_gorge")));
        BiomeModifications.addFeature(mountain,GenerationStep.Decoration.UNDERGROUND_ORES,
                ResourceKey.create(Registries.PLACED_FEATURE,id("ore_nephrite_mountain")));
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_OVERWORLD),GenerationStep.Decoration.UNDERGROUND_ORES,
                ResourceKey.create(Registries.PLACED_FEATURE,id("ore_nephrite_deep")));
    }
}
