package com.everterra.next;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import java.util.*;

/** One ordered home for every obtainable EverTerra item, in addition to its vanilla tab.
 * Scan the real registry after feature-module initialization so absent modules never leave air icons
 * or unavailable items in a tab. Legacy Cronus aliases are kept registered for old saves only. */
public final class EverTerraCreativeTabs {
    private EverTerraCreativeTabs(){}
    public enum Category {
        WEAPONS("weapons","zeus_thunderbolt","chronos_scythe","chaos_orb","zeus_thunderbolt","poseidon_trident","hades_bident","moonhunter","thunder_decree"),
        ARMOR("armor","warborn_plate","owlcrest_helm","warborn_plate","divine_forged_greaves","talaria"),
        ACCESSORIES("accessories","aegis_mantle",
            "aegis_mantle","sovereign_signet","forgeheart_gauntlet","cestus_of_desire","harvest_ring","hearthbound_charm",
            "jade_pendant","jade_ring","jade_bracelet","thunder_pendant","frostcore_ring",
            "lyre_of_the_sun","thyrsian_chalice","pandoras_pithos","fatebound_spindle","tideward_pearl","longevity_elixir"),
        MATERIALS("materials","adamant_ingot",
            "nephrite_ore","deepslate_nephrite_ore","stormvein_ore","cloudjade_ore","aether_crystal_ore",
            "raw_nephrite","polished_nephrite","cloudjade_shard","stormshard","aether_crystal","copper_concentrate","adamant_ingot","divine_ichor",
            "titan_alloy","clockwork_shard","origin_glass","collapsed_star",
            "athena_emblem","ares_emblem","hephaestus_emblem","hermes_emblem","artemis_emblem","hera_emblem","aphrodite_emblem",
            "demeter_emblem","hestia_emblem","apollo_emblem","dionysus_emblem","pandora_emblem","ananke_emblem"),
        BLOCKS("blocks","nephrite_block",
            "engineered_span","nephrite_block","cloudjade_block",
            "statue_zeus","statue_poseidon","statue_hades","statue_athena","statue_apollo","statue_hermes","statue_hera","statue_hestia",
            "statue_ares","statue_artemis","statue_hephaestus","statue_aphrodite","statue_demeter","statue_dionysus","statue_chaos","statue_chronos","statue_ananke"),
        RITUALS("boss_rituals","crown_of_eternity",
            "thunderheart","abyssal_pearl","stygian_soul","crown_of_eternity",
            "titan_heart","chaos_core",
            "zeus_seal","poseidon_seal","hades_seal","oath_seal","tide_seal","dawn_seal","titan_writ","titans_witness",
            "void_germ","origin_sigil",
            "jade_seal","jade_bowl","penglai_seal","fangzhang_seal","yingzhou_seal",
            "altar_of_succession","altar_of_the_first_gap","sanctuary_altar",
            // Generated mechanisms currently do not expose inventory items. If made obtainable in
            // a future build they already have a category, without adding any bypass now.
            "zeus_votive","poseidon_votive","hades_votive","chronos_votive","chronal_clock_past","chronal_clock_present","chronal_clock_future");
        final String path,icon;
        final List<String> order;
        Category(String path,String icon,String... order){this.path=path;this.icon=icon;this.order=List.of(order);}
    }
    private static final Set<String> HIDDEN=Set.of("cronus_scythe","statue_cronus");
    private static final Map<String,Category> CLASSIFICATION=classifications();
    private static Map<String,Category> classifications(){
        Map<String,Category> map=new LinkedHashMap<>();
        for(Category category:Category.values())for(String id:category.order)
            if(map.putIfAbsent(id,category)!=null)throw new IllegalStateException("Duplicate EverTerra creative item grouping: "+id);
        return Map.copyOf(map);
    }
    public static Category category(String path,Item item){
        if(HIDDEN.contains(path)||path.startsWith("statue_part_")||path.startsWith("technical_"))return null;
        Category exact=CLASSIFICATION.get(path);
        if(exact!=null)return exact;
        // All currently registered items have explicit classifications. This fallback guards future
        // legitimate additions while logging that their semantic category should be reviewed.
        return path.endsWith("_ore")?Category.MATERIALS:item instanceof BlockItem?Category.BLOCKS:Category.MATERIALS;
    }
    private static Identifier id(String s){return Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,s);}
    private static final EnumMap<Category,List<Item>> GROUPS=new EnumMap<>(Category.class);
    private static boolean registered;
    public static void register(){
        if(registered)return;registered=true;
        Map<String,Item> actual=new HashMap<>();
        for(Item item:BuiltInRegistries.ITEM){
            Identifier key=BuiltInRegistries.ITEM.getKey(item);
            if(!EverTerraNext.MOD_ID.equals(key.getNamespace()))continue;
            String path=key.getPath();
            Category category=category(path,item);if(category==null)continue;
            actual.put(path,item);
            if(!CLASSIFICATION.containsKey(path))EverTerraNext.LOGGER.warn("EverTerra creative item {} uses fallback category {}",path,category);
        }
        for(Category c:Category.values()){
            List<Item> list=new ArrayList<>();
            for(String name:c.order){Item item=actual.get(name);if(item!=null)list.add(item);}
            actual.entrySet().stream().filter(e->!CLASSIFICATION.containsKey(e.getKey())&&category(e.getKey(),e.getValue())==c)
                .sorted(Map.Entry.comparingByKey()).forEach(e->list.add(e.getValue()));
            if(list.isEmpty())continue; // World-only load gets just its construction tab.
            final List<Item> frozen=List.copyOf(list);
            GROUPS.put(c,frozen);
            Item icon=actual.getOrDefault(c.icon,frozen.getFirst());
            CreativeModeTab tab=FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup."+EverTerraNext.MOD_ID+"."+c.path))
                .icon(()->icon.getDefaultInstance())
                .displayItems((parameters,output)->frozen.forEach(output::accept))
                .build();
            Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,id(c.path),tab);
            EverTerraNext.LOGGER.info("EverTerra creative tab {}: {} items",c.path,frozen.size());
        }
        if(GROUPS.values().stream().mapToInt(List::size).sum()!=actual.size())
            throw new IllegalStateException("EverTerra creative registry coverage mismatch");
    }
    /** Read-only coverage summary; available to native QA without a client render. */
    public static Map<Category,List<Item>> groups(){return Collections.unmodifiableMap(GROUPS);}
}
