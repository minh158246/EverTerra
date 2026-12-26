package com.everterra.next.mixin;

import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.PlanetTerrainDensity.Terrain;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "net.minecraft.world.level.levelgen.RandomState$1")
abstract class PlanetTerrainCompileContextMixin implements PlanetTerrainDensity.SeededContext {
    @Shadow(remap = false) @Final private long val$seed;
    @Unique private Terrain everterra$terrain;

    @Override
    public synchronized Terrain everterraTerrain() {
        if (everterra$terrain == null) {
            everterra$terrain = new Terrain(val$seed);
        }
        return everterra$terrain;
    }
}
