package com.everterra.next.mining;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.CreativeModeTabs;
import java.util.*;

/** New, independent temple forging emblems. Not used by the already-approved
 * divine weapons or boss keys. Treasure is assigned in existing temple loot
 * tables and new recipes consume the appropriate emblem. */
public final class OlympianAuxiliaryMaterials96 {
    private OlympianAuxiliaryMaterials96(){}
    public static final String[] GODS={"athena","ares","hephaestus","hermes","artemis","hera","aphrodite","demeter","hestia","apollo","dionysus","pandora","ananke"};
    public static final Map<String,Item> EMBLEMS=new LinkedHashMap<>();
    public static void register(){
        for(String god:GODS){
            var id=Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,god+"_emblem");
            var key=ResourceKey.create(Registries.ITEM,id);
            EMBLEMS.put(god,Registry.register(BuiltInRegistries.ITEM,key,new Item(new Item.Properties().setId(key).rarity(Rarity.UNCOMMON).stacksTo(16))));
        }
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out->EMBLEMS.values().forEach(out::accept));
    }
}
