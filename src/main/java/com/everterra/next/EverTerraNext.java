package com.everterra.next;

import com.everterra.next.agriculture.AgricultureWorld;
import com.everterra.next.construction.ConstructionWorld;
import com.everterra.next.ecology.coastal.CoastalWorld;
import com.everterra.next.ecology.marine.MarineWorld;
import com.everterra.next.ecology.simulation.AquaticSimulation;
import com.everterra.next.forestry.ForestWorld;
import com.everterra.next.history.WorldHistory;
import com.everterra.next.impact.SedimentWorld;
import com.everterra.next.integration.MinecraftIntegration;
import com.everterra.next.integration.WorldSystem;
import com.everterra.next.mining.MiningWorld;
import com.everterra.next.settlement.SettlementWorld;
import com.everterra.next.simulation.SimulationScheduler;
import com.everterra.next.simulation.PopulationScale;
import com.everterra.next.husbandry.HusbandryWorld;
import com.everterra.next.survival.SurvivalWorld;
import com.everterra.next.worlddata.WorldDataCommand;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.geography.hydrology.AquaticCurrentPayload;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterSurveyCommand;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterWorldFeature;
import com.everterra.next.worldgen.geography.hydrology.RiverCascadePayload;
import com.everterra.next.worldgen.geography.hydrology.RiverRapidPayload;
import com.everterra.next.worldgen.geography.hydrology.RiverScenePayload;
import com.everterra.next.worldgen.geography.hydrology.RiverSurfacePayload;
import com.everterra.next.worldgen.geography.hydrology.RiverWeatherWorld;
import com.everterra.next.worldgen.geography.ocean.OceanCurrentCommand;
import com.everterra.next.worldgen.geography.ocean.OceanSurfacePayload;
import com.everterra.next.worldgen.geography.ocean.OceanWhirlpoolPayload;
import com.everterra.next.worldgen.geography.water.LakeWaterWorld;
import com.everterra.next.worldgen.geography.water.WaterSurfacePayload;
import com.everterra.next.worldgen.geography.water.WindWaveWorld;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EverTerraNext implements ModInitializer {
    public static final String MOD_ID = "everterra_next";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        com.everterra.next.worldgen.WorldSounds.register();
        if (ModuleRuntime.mythology()) com.everterra.next.mining.LegendarySounds.register();
        MinecraftIntegration.register();
        if (ModuleRuntime.world() || ModuleRuntime.ocean()) PlanetTerrainDensity.register();
        if (ModuleRuntime.world()) {
            com.everterra.next.worldgen.KunlunBiomeSource.register();
            com.everterra.next.worldgen.KunlunWorld.register();
            com.everterra.next.worldgen.PenglaiWorld.register();
            com.everterra.next.worldgen.MythicFrontierWorld.register();
        }
        if (ModuleRuntime.mythology()) {
            StandaloneMythology.register();
            if (ModuleRuntime.world()) {
                com.everterra.next.worldgen.OlympusTemples.register();
                com.everterra.next.worldgen.MythicStructureLocate.register();
            }
            com.everterra.next.mining.OlympianStatues.register();
            com.everterra.next.mining.OlympianMaterials.register();
            com.everterra.next.mining.OlympianWeapons.register();
            com.everterra.next.worldgen.KunlunNephriteFilter.register();
            com.everterra.next.boss.OlympusBosses.register();
            com.everterra.next.boss.OlympianMiniBosses.register();
            com.everterra.next.boss.MiniBossEncounters.register();
            com.everterra.next.mining.OlympianAuxiliaryMaterials96.register();
            com.everterra.next.mining.Moonhunter96.register();
            com.everterra.next.mining.Artemis98Skills.register();
            com.everterra.next.mining.Artemis98CrescentHunt.register();
            com.everterra.next.mining.Artemis98CrescentHunt.setMarked(com.everterra.next.mining.Artemis98Passive::marked);
            com.everterra.next.mining.Artemis98PhantomHunt.register();
            com.everterra.next.mining.Artemis98PhantomHunt.setMarkedPredicate(com.everterra.next.mining.Artemis98Passive::marked);
            com.everterra.next.mining.Artemis98Moonfall.register();
            com.everterra.next.mining.Artemis98Moonfall.bindMarks(com.everterra.next.mining.Artemis98Passive::marked,com.everterra.next.mining.Artemis98Passive::mark);
            com.everterra.next.mining.Artemis98Skills.bind(0,com.everterra.next.mining.Artemis98CrescentHunt::cast);
            com.everterra.next.mining.Artemis98Skills.bind(1,com.everterra.next.mining.Artemis98PhantomHunt::cast);
            com.everterra.next.mining.Artemis98Skills.bind(2,com.everterra.next.mining.Artemis98Moonfall::cast);
            com.everterra.next.mining.OlympianArmor96.register();
            com.everterra.next.mining.OlympianAccessories96.register();
            com.everterra.next.mining.OlympianActive96.register();
        }
        // The freshwater data pack describes terrain carving; dynamic water runs only with Ocean & Weather.
        if (ModuleRuntime.freshwater()) FreshwaterWorldFeature.register();
        if (ModuleRuntime.ocean()) {
            FreshwaterSurveyCommand.register();
            AquaticCurrentPayload.register();
            RiverSurfacePayload.register();
            RiverWeatherWorld.register();
            RiverCascadePayload.register();
            RiverRapidPayload.register();
            RiverScenePayload.register();
            OceanSurfacePayload.register();
            OceanWhirlpoolPayload.register();
            OceanCurrentCommand.register();
            WindWaveWorld.register();
            WaterSurfacePayload.register();
            com.everterra.next.worldgen.geography.water.MarineWorld.register();
            LakeWaterWorld.register();
            MarineWorld.register();
            CoastalWorld.register();
            AquaticSimulation.register();
        }
        if (ModuleRuntime.world()) {
            SurvivalWorld.register();
            AgricultureWorld.register();
            HusbandryWorld.register();
            ForestWorld.register();
        }
        if (ModuleRuntime.mythology()) {
            com.everterra.next.mining.NephriteOreWorld.register();
            com.everterra.next.mining.NephriteCraftingWorld.register();
            com.everterra.next.mining.KunlunRelicVisualPayload.register();
            com.everterra.next.mining.PenglaiSpiritPayload.register();
            com.everterra.next.mining.StormveinWorld.register();
            com.everterra.next.mining.PenglaiRelicsWorld.register();
            if (ModuleRuntime.world()) com.everterra.next.worldgen.PenglaiStructureWorld.register();
            com.everterra.next.mining.HeavenstormWorld.register();
            com.everterra.next.mining.FrostRelicWorld.register();
            com.everterra.next.mining.JadeAccessoryWorld.register();
            MiningWorld.register();
        }
        if (ModuleRuntime.world()) {
            ConstructionWorld.register();
            SettlementWorld.register();
            WorldHistory.register();
        }
        if (ModuleRuntime.world() || ModuleRuntime.ocean()) SedimentWorld.register();
        WorldDataCommand.register();
        PopulationScale.register();
        SimulationScheduler.register();
        WorldSystem.register();
        EverTerraCreativeTabs.register();
        LOGGER.info("Modules: world={}, ocean_weather={}, mythology={}", ModuleRuntime.world(), ModuleRuntime.ocean(), ModuleRuntime.mythology());
        LOGGER.info("EverTerra Next initialized.");
    }
}


