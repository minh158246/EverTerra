package com.everterra.next.ecology.simulation;

import com.everterra.next.ecology.coastal.CoastalWorld;
import com.everterra.next.ecology.marine.MarineWorld;
import com.everterra.next.impact.SedimentWorld;
import com.everterra.next.simulation.SimulationScheduler;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterCurrent;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterPopulation;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterWorldFeature;
import com.everterra.next.worldgen.geography.hydrology.RiverWeatherWorld;
import com.everterra.next.worldgen.geography.ocean.OceanCurrentWorld;
import com.everterra.next.worldgen.geography.ocean.OceanThermalExposure;
import com.everterra.next.worldgen.geography.water.LakeSeicheWorld;
import com.everterra.next.worldgen.geography.water.SurfCurrentWorld;
import com.everterra.next.worldgen.geography.water.WaterSurfaceWorld;
import com.everterra.next.worldgen.geography.water.WaterClockWorld;
import com.everterra.next.worldgen.geography.water.WindWaveWorld;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.Locale;

/** Coordinates loaded aquatic ecosystems and keeps coastal salinity authoritative at their interface. */
public final class AquaticSimulation {
    private AquaticSimulation() {}

    public static void register() {
        WaterClockWorld.register();
        SimulationScheduler.add("river_runoff", RiverWeatherWorld.TICK_INTERVAL, SimulationScheduler.Scope.OVERWORLD,
                RiverWeatherWorld::tick);
        SimulationScheduler.add("lake_seiche", LakeSeicheWorld.TICK_INTERVAL, SimulationScheduler.Scope.OVERWORLD,
                LakeSeicheWorld::tick);
        SimulationScheduler.add("coastal_surge", SurfCurrentWorld.STORM_TICK_INTERVAL, SimulationScheduler.Scope.OVERWORLD,
                SurfCurrentWorld::tickStorm);
        SimulationScheduler.add("freshwater_swimmers", 1, SimulationScheduler.Scope.OVERWORLD,
                FreshwaterCurrent::moveSwimmers);
        SimulationScheduler.add("freshwater_surface", FreshwaterCurrent.SURFACE_TICK_INTERVAL,
                SimulationScheduler.Scope.OVERWORLD, FreshwaterCurrent::showSurface);
        SimulationScheduler.add("ocean_surface", OceanCurrentWorld.SURFACE_TICK_INTERVAL,
                SimulationScheduler.Scope.OVERWORLD, OceanCurrentWorld::showSurface);
        SimulationScheduler.add("ocean_thermal_exposure", OceanThermalExposure.TICK_INTERVAL,
                SimulationScheduler.Scope.OVERWORLD, OceanThermalExposure::tick);
        SimulationScheduler.add("water_surface_chunks", WaterSurfaceWorld.TICK_INTERVAL,
                SimulationScheduler.Scope.OVERWORLD, WaterSurfaceWorld::tick);
        SimulationScheduler.add("wind_waves", WindWaveWorld.TICK_INTERVAL, SimulationScheduler.Scope.OVERWORLD,
                WindWaveWorld::showSurface);
        SimulationScheduler.add("aquatic", 20, SimulationScheduler.Scope.OVERWORLD, (level, tick) -> {
            var activePlayers = level.getPlayers(player -> !player.isSpectator());
            if (!activePlayers.isEmpty()) {
                var player = activePlayers.get(level.getRandom().nextInt(activePlayers.size()));
                MarineWorld.tick(level, player.blockPosition(), tick);
                FreshwaterPopulation.tick(level, player, tick);
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("ecosystem").executes(command -> {
                            var source = command.getSource();
                            var level = source.getLevel();
                            var pos = BlockPos.containing(source.getPosition());
                            var sample = observe(level, pos);
                            source.sendSuccess(() -> Component.literal("Aquatic ecosystem: marine=" + sample.marine()
                                    + ", freshwater=" + sample.freshwater() + ", coastal salinity=" + sample.salinityLabel()
                                    + ", freshwater site=" + (sample.freshwaterEligible() ? "eligible" : "ineligible")), false);
                            return 1;
                        }))));
    }

    public static Observation observe(ServerLevel level, BlockPos pos) {
        var coast = CoastalWorld.sample(level, pos.getX(), pos.getZ());
        double salt = coast == null ? Double.NaN : coast.salinityPpt();
        boolean marine = MarineWorld.active(level);
        boolean freshwater = FreshwaterWorldFeature.enabledFeature(level) != null;
        boolean sedimentAllows = SedimentWorld.permitsRecruitment(level, pos);
        var water = freshwater ? FreshwaterPopulation.waterOverFreshwaterBed(level, pos.getX(), pos.getZ()) : null;
        if(water!=null&&com.everterra.next.worldgen.KunlunWorld.saline(level,water))salt=65;
        return new Observation(marine, freshwater, salt, sedimentAllows,
                water != null && SedimentWorld.permitsRecruitment(level, water)
                        && CoastalWorld.allowsFreshwater(level, water, marine));
    }

    public record Observation(boolean marine, boolean freshwater, double salinity, boolean sedimentAllows,
                              boolean freshwaterEligible) {
        public String salinityLabel() {
            return Double.isFinite(salinity) ? String.format(Locale.ROOT, "%.2f ppt", salinity) : "unknown";
        }
    }
}
