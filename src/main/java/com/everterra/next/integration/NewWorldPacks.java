package com.everterra.next.integration;

import com.everterra.next.EverTerraNext;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.WorldDataConfiguration;

import java.util.LinkedHashSet;
import java.util.List;

/** Defaults for new worlds. Existing world data and explicit pack choices go through Minecraft. */
public final class NewWorldPacks {
    private static final List<String> PACKS = List.of("freshwater", "marine", "survival", "agriculture", "husbandry",
            "forestry", "mining", "construction", "settlements", "human_impact").stream()
            .map(name -> EverTerraNext.MOD_ID + ":" + name)
            .toList();

    private NewWorldPacks() {}

    public static WorldDataConfiguration withDefaults(WorldDataConfiguration initial) {
        return new WorldDataConfiguration(new DataPackConfig(withDefaults(initial.dataPacks().getEnabled()),
                initial.dataPacks().getDisabled()), initial.enabledFeatures());
    }

    public static String withDefaults(String initial) {
        return String.join(",", withDefaults(List.of(initial.split(","))));
    }

    private static List<String> withDefaults(List<String> initial) {
        var enabled = new LinkedHashSet<>(initial);
        enabled.addAll(PACKS);
        return List.copyOf(enabled);
    }
}
