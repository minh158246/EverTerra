package com.everterra.next;

import net.fabricmc.loader.api.FabricLoader;

/** Install-time feature switches. Registry and pack namespaces stay everterra_next. */
public final class ModuleRuntime {
    public static final String WORLD_ID = "everterra_world";
    public static final String OCEAN_ID = "everterra_ocean_weather";
    public static final String MYTHOLOGY_ID = "everterra_mythology";
    private ModuleRuntime() {}
    public static boolean modular() { return State.MODULAR; }
    public static boolean world() { return State.WORLD; }
    public static boolean ocean() { return State.OCEAN; }
    public static boolean mythology() { return State.MYTHOLOGY; }
    public static boolean freshwater() { return world(); }
    private static final class State {
        static final FabricLoader LOADER = FabricLoader.getInstance();
        static final boolean MODULAR = LOADER.getModContainer("everterra_next").map(c -> {
            var val = c.getMetadata().getCustomValue("everterra:modular");
            return val != null && val.getType() == net.fabricmc.loader.api.metadata.CustomValue.CvType.BOOLEAN && val.getAsBoolean();
        }).orElse(false);
        static final boolean WORLD = !MODULAR || LOADER.isModLoaded(WORLD_ID);
        static final boolean OCEAN = !MODULAR || LOADER.isModLoaded(OCEAN_ID);
        static final boolean MYTHOLOGY = !MODULAR || LOADER.isModLoaded(MYTHOLOGY_ID);
    }
}

