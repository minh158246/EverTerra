package com.everterra.next.worldgen.geography.water;

import com.everterra.next.impact.SedimentWorld;
import com.everterra.next.worlddata.WorldData;
import com.everterra.next.worldgen.geography.hydrology.RiverWeatherWorld;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Locale;

/** Samples a loaded lake column for survival and aquatic recruitment. */
public final class LakeWaterWorld {
    private static final int MAX_DEPTH = 48;
    private static final int MIN_WIDTH = 9;

    private LakeWaterWorld() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("lake")
                                .then(Commands.literal("seiche").executes(call -> {
                                    var source = call.getSource();
                                    var flow = LakeSeicheWorld.sample(source.getLevel(), BlockPos.containing(source.getPosition()));
                                    if (flow.period() == 0) {
                                        source.sendSuccess(() -> Component.literal("No active lake seiche here."), false);
                                    } else {
                                        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                                "Lake seiche · water level %+.2f blocks · current %+.2f X / %+.2f Z blocks/s · period %.1f s.",
                                                flow.height(), flow.vx() * 20, flow.vz() * 20, flow.period() / 20.0)), false);
                                    }
                                    return 1;
                                }))
                                .executes(call -> {
                            var source = call.getSource();
                            var pos = BlockPos.containing(source.getPosition());
                            var lake = sample(source.getLevel(), pos, false);
                            if (lake == null) {
                                source.sendFailure(Component.literal("Lake survey requires a loaded inland water column."));
                                return 0;
                            }
                            var column = lake.column();
                            var local = lake.atY(pos.getY());
                            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                    "Lake %s · depth %d blocks · surface %.1f°C · bottom %.1f°C · here %.1f°C / %.1f mg/L O₂.",
                                    column.regime(), column.depth(), column.surfaceTemperature(), column.bottomTemperature(),
                                    local.temperatureCelsius(), local.oxygenMgPerL())), false);
                            return 1;
                        }))));
    }

    public static Lake sample(ServerLevel level, BlockPos pos, boolean knownLake) {
        if (!level.dimension().equals(Level.OVERWORLD)) return null;
        var chunk = WorldData.loadedChunk(level, pos);
        if (chunk == null) return null;
        int x = pos.getX();
        int z = pos.getZ();
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        var cap = new BlockPos(x, top, z);
        boolean ice = chunk.getBlockState(cap).is(Blocks.ICE) || chunk.getBlockState(cap).is(Blocks.FROSTED_ICE);
        int surface = ice ? top - 1 : top;
        var water = pos.atY(surface);
        var biome = level.getBiome(water);
        if (biome.is(BiomeTags.IS_OCEAN) && Math.abs(surface - (level.getSeaLevel() - 1)) <= 2
                || !chunk.getFluidState(water).isSource() || !chunk.getFluidState(water).is(FluidTags.WATER)) {
            return null;
        }
        int depth = 0;
        var probe = water.mutable();
        while (depth < MAX_DEPTH && surface - depth >= level.getMinY()
                && chunk.getFluidState(probe.setY(surface - depth)).is(FluidTags.WATER)) {
            depth++;
        }
        if (depth < (knownLake ? 2 : 4) || !knownLake && !broadWater(level, water)) {
            return null;
        }
        long time = level.getGameTime();
        var wind = SurfaceWaves.wind(level.getSeed(), x, z, time, level.getRainLevel(1), level.getThunderLevel(1));
        var runoff = RiverWeatherWorld.sample(level, water);
        double organic = 0.36 + 0.35 * SedimentWorld.turbidity(level, pos) + 0.28 * runoff.sediment();
        var column = LakeLayers.column(biome.value().getBaseTemperature(), LakeLayers.season(time, z),
                wind.strength(), organic, depth, ice);
        if(com.everterra.next.worldgen.KunlunWorld.thermal(level,water))column=new LakeLayers.Column(36.5,42.5,5.1,4.2,depth,Math.min(1.5,depth),LakeLayers.Regime.STRATIFIED);
        return new Lake(surface, column);
    }

    private static boolean broadWater(ServerLevel level, BlockPos pos) {
        for (var direction : Direction.Plane.HORIZONTAL) {
            for (int distance = 3; distance <= MIN_WIDTH; distance += 3) {
                var point = pos.relative(direction, distance);
                var chunk = WorldData.loadedChunk(level, point);
                if (chunk == null || !chunk.getFluidState(point).isSource() || !chunk.getFluidState(point).is(FluidTags.WATER)) {
                    return false;
                }
            }
        }
        return true;
    }

    public record Lake(int surfaceY, LakeLayers.Column column) {
        public LakeLayers.Sample atY(int y) {
            return column.at(Math.max(0, surfaceY - y));
        }
    }
}
