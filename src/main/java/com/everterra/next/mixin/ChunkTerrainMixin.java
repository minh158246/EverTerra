package com.everterra.next.mixin;

import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.ModuleRuntime;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterWorldFeature;
import net.minecraft.SharedConstants;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;
import java.util.EnumSet;

@Mixin(ChunkStatusTasks.class)
abstract class ChunkTerrainMixin {
    @Inject(method = "buildTerrain", at = @At("RETURN"), cancellable = true)
    private static void everterra$addFreshwater(WorldGenContext context, ChunkStep step,
                                                StaticCache2D<GenerationChunkHolder> neighbors, ChunkAccess chunk,
                                                CallbackInfoReturnable<CompletableFuture<ChunkAccess>> callback) {
        if (SharedConstants.DEBUG_DISABLE_FEATURES || !(context.generator() instanceof NoiseBasedChunkGenerator)
                || !(chunk instanceof ProtoChunk proto) || proto.getBelowZeroRetrogen() != null) {
            return;
        }
        if (!ModuleRuntime.freshwater()) return;
        var freshwater = FreshwaterWorldFeature.enabledFeature(context.level());
        if (freshwater == null && !ModuleRuntime.world()) {
            return;
        }
        // Complete the writes before neighboring decoration steps can touch this chunk.
        callback.setReturnValue(callback.getReturnValue().thenApply(built -> {
            var world = new WorldGenRegion(context.level(), neighbors, step, built);
            var pos = built.getPos();
            long seed = world.getSeed() ^ Mth.getSeed(pos.x(), 35, pos.z());
            boolean carved = freshwater != null && freshwater.place(world, context.generator(), RandomSource.create(seed), pos.getWorldPosition());
            if (ModuleRuntime.world()) {
            carved |= com.everterra.next.worldgen.KunlunWorld.fillPools(world);
            carved |= com.everterra.next.worldgen.KunlunWorld.detailSurface(world); carved |= com.everterra.next.worldgen.PenglaiWorld.fill(world);
            if (ModuleRuntime.mythology()) {
                carved |= com.everterra.next.worldgen.MythicFrontierWorld.place(world);
                carved |= com.everterra.next.worldgen.OlympusTemples.place(world);
            }
            }
            if (carved && (PlanetTerrainDensity.usesTerrainSurvey(context.generator())
                    || PlanetTerrainDensity.usesScatteredRanges(context.generator()))) {
                var maps = EnumSet.copyOf(ChunkStatus.FINAL_HEIGHTMAPS);
                maps.add(Heightmap.Types.WORLD_SURFACE_WG);
                maps.add(Heightmap.Types.OCEAN_FLOOR_WG);
                Heightmap.primeHeightmaps(built, maps);
            }
            return built;
        }));
    }
}

