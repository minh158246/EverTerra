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
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;

/** Olympus' own late-game mineral and temple-sealed forging progression.
 * Relics are not direct chest drops: the distinctive seals are temple loot and
 * the player still gathers and forges all the component materials.
 */
public final class OlympianMaterials {
    public static Block AETHER_ORE;
    public static Item AETHER_CRYSTAL, ADAMANT, DIVINE_ICHOR, ZEUS_SEAL, POSEIDON_SEAL, HADES_SEAL, TITAN_HEART, CHAOS_CORE;
    private OlympianMaterials(){}
    private static Identifier id(String path){return Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,path);}
    private static Item item(String path,Rarity rarity){
        var key=ResourceKey.create(Registries.ITEM,id(path));
        return Registry.register(BuiltInRegistries.ITEM,key,new Item(new Item.Properties().setId(key).rarity(rarity)));
    }
    public static void register(){
        var oreKey=ResourceKey.create(Registries.BLOCK,id("aether_crystal_ore"));
        var oreItemKey=ResourceKey.create(Registries.ITEM,id("aether_crystal_ore"));
        AETHER_ORE=Registry.register(BuiltInRegistries.BLOCK,oreKey,new DropExperienceBlock(UniformInt.of(2,5),
                BlockBehaviour.Properties.of().strength(4.4f,6f).requiresCorrectToolForDrops()
                .sound(SoundType.STONE).lightLevel(state->3).setId(oreKey)));
        Registry.register(BuiltInRegistries.ITEM,oreItemKey,new BlockItem(AETHER_ORE,new Item.Properties().setId(oreItemKey).useBlockDescriptionPrefix()));
        AETHER_CRYSTAL=item("aether_crystal",Rarity.UNCOMMON);
        ADAMANT=item("adamant_ingot",Rarity.RARE);
        DIVINE_ICHOR=item("divine_ichor",Rarity.RARE);
        ZEUS_SEAL=item("zeus_seal",Rarity.RARE); POSEIDON_SEAL=item("poseidon_seal",Rarity.RARE);
        HADES_SEAL=item("hades_seal",Rarity.RARE);
        TITAN_HEART=item("titan_heart",Rarity.EPIC); CHAOS_CORE=item("chaos_core",Rarity.EPIC);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(out->out.accept(AETHER_ORE));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out->{
            out.accept(AETHER_CRYSTAL);out.accept(ADAMANT);out.accept(DIVINE_ICHOR);
            out.accept(ZEUS_SEAL);out.accept(POSEIDON_SEAL);out.accept(HADES_SEAL);
            out.accept(TITAN_HEART);out.accept(CHAOS_CORE);
        });
        var eligible=BiomeSelectors.includeByKey(
                ResourceKey.create(Registries.BIOME,id("olympus_dion_foothills")),
                ResourceKey.create(Registries.BIOME,id("olympus_muses_plateau")),
                ResourceKey.create(Registries.BIOME,id("olympus_mytikas_crown")),
                ResourceKey.create(Registries.BIOME,id("olympus_stefani_throne")),
                ResourceKey.create(Registries.BIOME,id("olympus_chronos_citadel")),
                ResourceKey.create(Registries.BIOME,id("olympus_chaos_sanctum")));
        if(!com.everterra.next.ModuleRuntime.world())eligible=BiomeSelectors.tag(net.minecraft.tags.TagKey.create(Registries.BIOME,Identifier.parse("minecraft:is_mountain")));
        BiomeModifications.addFeature(eligible,GenerationStep.Decoration.UNDERGROUND_ORES,
                ResourceKey.create(Registries.PLACED_FEATURE,id("ore_aether_crystal")));
    }
}
