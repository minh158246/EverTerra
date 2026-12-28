package com.everterra.next.worldgen.geography.ocean;

import com.everterra.next.EverTerraNext;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.geography.water.WaterClockWorld;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Util;
import net.minecraft.world.level.LevelHeightAccessor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;

public final class OceanCurrentCommand {
    private static final Set<ServerLevel> EXPORTING = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<ServerLevel> LOCATING = Collections.newSetFromMap(new WeakHashMap<>());
    private static TicketType oceanSurveyTicket;

    private OceanCurrentCommand() {}

    public static void register() {
        OceanCurrentWorld.registerPowerOverrides();
        oceanSurveyTicket = Registry.register(BuiltInRegistries.TICKET_TYPE,
                Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "ocean_survey"),
                new TicketType(600, TicketType.FLAG_LOADING));
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("currents").executes(command -> inspect(command.getSource()))
                                .then(Commands.literal("locate").executes(command -> locate(command.getSource()))
                                        .then(Commands.literal("whirlpool").executes(command -> locateWhirlpool(command.getSource()))))
                                .then(Commands.literal("whirlpool")
                                        .then(Commands.literal("power").executes(command -> whirlpoolPower(command.getSource(), null, false))
                                                .then(Commands.argument("percent", IntegerArgumentType.integer(21, 100))
                                                        .executes(command -> whirlpoolPower(command.getSource(),
                                                                IntegerArgumentType.getInteger(command, "percent"), true)))
                                                .then(Commands.literal("reset").executes(command -> whirlpoolPower(command.getSource(), null, true)))))
                                .then(Commands.literal("map").executes(command -> export(command.getSource(), 192))
                                        .then(Commands.literal("regional")
                                                .executes(command -> export(command.getSource(), 40)))))));
    }

    private static int whirlpoolPower(CommandSourceStack source, Integer value, boolean change) {
        var level = source.getLevel();
        if (!OceanCurrentWorld.enabled(level)) {
            source.sendFailure(Component.literal("Whirlpool power requires an EverTerra Overworld preset."));
            return 0;
        }
        var pos = source.getPosition();
        var base = OceanCurrentWorld.nearbyWhirlpool(level, pos.x(), pos.z());
        if (base == null) {
            source.sendFailure(Component.literal("No loaded whirlpool nearby. Use /everterra currents locate whirlpool and move within 24 blocks of its edge."));
            return 0;
        }
        var active = change ? OceanCurrentWorld.setWhirlpoolPower(level, base, value)
                : OceanCurrentWorld.verifyWhirlpool(level, base);
        if (active == null) {
            source.sendFailure(Component.literal("Cannot fit this power to the water column; the previous value remains."));
            return 0;
        }
        String action = !change ? "Current" : value == null ? "Reset" : "Set";
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "%s whirlpool [%d %d] power %.0f%% (seed %.0f%%), surface depth %.1f, column %d, reach %.1f",
                action, active.x(), active.z(), active.strength()*100, base.strength()*100,
                active.depth(), active.columnDepth(), active.columnReach())), false);
        return 1;
    }

    private static int inspect(CommandSourceStack source) {
        var level = source.getLevel();
        if (!OceanCurrentWorld.enabled(level)) {
            source.sendFailure(Component.literal("Ocean currents require an EverTerra Overworld preset."));
            return 0;
        }
        if(OceanCurrentWorld.standalone(level)) {
            var at=net.minecraft.core.BlockPos.containing(source.getPosition()).atY(level.getSeaLevel()-1);
            if(!level.isLoaded(at)){source.sendFailure(Component.literal("Stand near loaded open sea."));return 0;}
            var flow=OceanCurrentWorld.visibleFlow(level,at);
            if(flow==null){source.sendFailure(Component.literal("Stand near loaded open sea."));return 0;}
            source.sendSuccess(()->Component.literal(String.format(Locale.ROOT,
                    "Local sea current X %+.3f Z %+.3f, %.2f blocks/s; standalone Ocean",flow.vx(),flow.vz(),flow.speed()*20)),false);
            return 1;
        }
        var model = OceanCurrentWorld.model(level);
        double x = source.getPosition().x();
        double z = source.getPosition().z();
        var whirlpools = OceanCurrentWorld.whirlpools(level);
        CompletableFuture.supplyAsync(() -> new Survey(model.sample(x, z),
                        whirlpools.prepare((int) Math.floor(x), (int) Math.floor(z)).orElse(null)),
                Util.backgroundExecutor()).whenComplete((sample, failure) -> source.getServer().execute(() -> {
                    if (failure != null) {
                        EverTerraNext.LOGGER.warn("Could not survey ocean current", failure);
                        source.sendFailure(Component.literal("Could not sample ocean current."));
                    } else {
                        var flow = sample.flow();
                        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                "%s surface current X %+.3f Z %+.3f, speed %.2f blocks/s, thermal anomaly %+.3f",
                                flow.band(), flow.vx(), flow.vz(), flow.speed() * 20, flow.thermalAnomaly())), false);
                        var sampled = sample.whirlpool();
                        var fitted = sampled == null ? null : OceanCurrentWorld.verifyWhirlpool(level, sampled);
                        var whirlpool = sampled == null ? null : fitted != null ? fitted : OceanCurrentWorld.profileWithPower(level, sampled);
                        if (whirlpool != null) {
                            var clock = WaterClockWorld.sample(level);
                            var v = whirlpool.velocity(whirlpool.x() + 0.5 + whirlpool.radius() * 0.38,
                                    whirlpool.z() + 0.5, 0, clock.energy());
                            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                    "Whirlpool front at X %d Z %d, radius %d blocks, storm %.0f%%, spin %.2f blocks/s at 38%% radius",
                                    whirlpool.x(), whirlpool.z(), whirlpool.radius(), clock.energy() * 100,
                                    Math.abs(v.z()) * 20)), false);
                        }
                    }
                }));
        return 1;
    }

    private record Survey(OceanCirculation.Flow flow, OceanWhirlpools.Whirlpool whirlpool) {}

    private static int locate(CommandSourceStack source) {
        var level = source.getLevel();
        if(OceanCurrentWorld.standalone(level)) return locateLoadedOcean(source);
        if (!OceanCurrentWorld.enabled(level)) {
            source.sendFailure(Component.literal("Ocean locating requires an EverTerra Overworld preset."));
            return 0;
        }
        if (!LOCATING.add(level)) {
            source.sendFailure(Component.literal("An ocean search is already running in this world."));
            return 0;
        }

        var chunks = level.getChunkSource();
        var generator = chunks.getGenerator();
        var state = chunks.randomState();
        var height = LevelHeightAccessor.create(level.getMinY(), level.getHeight());
        var border = level.getWorldBorder();
        var bounds = new OceanLocator.Bounds(border.getMinX(), border.getMinZ(), border.getMaxX(), border.getMaxZ());
        long seed = level.getSeed();
        var surface = PlanetTerrainDensity.surfaceField(generator);
        int x = (int) Math.floor(source.getPosition().x());
        int z = (int) Math.floor(source.getPosition().z());
        source.sendSuccess(() -> Component.literal("Checking terrain for open ocean…"), false);
        CompletableFuture.supplyAsync(() -> {
            var model = OceanCurrentWorld.createModel(seed, surface);
            return new OceanLocator(model, generator, state, height, bounds).find(x, z);
        }, Util.backgroundExecutor()).thenComposeAsync(sites ->
                OceanLocator.verify(level, oceanSurveyTicket, sites.iterator()), source.getServer())
                .whenComplete((site, failure) -> source.getServer().execute(() -> {
            LOCATING.remove(level);
            if (failure != null) {
                EverTerraNext.LOGGER.warn("Could not locate open ocean", failure);
                source.sendFailure(Component.literal("Could not search for open ocean."));
            } else if (site == null) {
                source.sendFailure(Component.literal("Could not verify a nearby open-ocean site."));
            } else {
                var pos = site.position();
                String coordinates = pos.getX() + " " + pos.getY() + " " + pos.getZ();
                var jump = Component.literal("[" + coordinates + "]").withStyle(style ->
                        style.withClickEvent(new ClickEvent.SuggestCommand("/tp @s " + coordinates)));
                source.sendSuccess(() -> Component.literal("Open ocean at ").append(jump)
                        .append(" (" + Math.round(Math.sqrt(site.distanceSquared())) + " blocks away)"), false);
            }
        }));
        return 1;
    }

    private static int locateWhirlpool(CommandSourceStack source) {
        var level = source.getLevel();
        if(OceanCurrentWorld.standalone(level)) return locateLoadedEddy(source);
        if (!OceanCurrentWorld.enabled(level)) {
            source.sendFailure(Component.literal("Whirlpool locating requires an EverTerra Overworld preset."));
            return 0;
        }
        if (!LOCATING.add(level)) {
            source.sendFailure(Component.literal("An ocean search is already running in this world."));
            return 0;
        }
        var border = level.getWorldBorder();
        var bounds = new OceanLocator.Bounds(border.getMinX(), border.getMinZ(), border.getMaxX(), border.getMaxZ());
        var position = source.getPosition();
        var model = OceanCurrentWorld.createModel(level.getSeed(),
                PlanetTerrainDensity.surfaceField(level.getChunkSource().getGenerator()));
        var locator = new WhirlpoolLocator(new OceanWhirlpools(model), position.x(), position.z(), bounds);
        source.sendSuccess(() -> Component.literal("Searching for the nearest whirlpool within "
                + WhirlpoolLocator.MAX_DISTANCE + " blocks..."), false);
        locator.findVerified(level, oceanSurveyTicket).whenComplete((front, failure) ->
                source.getServer().execute(() -> {
                    LOCATING.remove(level);
                    if (failure != null) {
                        EverTerraNext.LOGGER.warn("Could not locate whirlpool", failure);
                        source.sendFailure(Component.literal("Whirlpool search could not be verified."));
                    } else if (front == null) {
                        source.sendFailure(Component.literal("No verified whirlpool within "
                                + WhirlpoolLocator.MAX_DISTANCE + " blocks."));
                    } else {
                        OceanCurrentWorld.prepareFront(level, front.x(), front.z());
                        int y = level.getSeaLevel() - 1;
                        String coords = front.x() + " " + y + " " + front.z();
                        String teleport = front.x() + " " + (y + 2) + " " + (front.z() - front.radius() - 3) + " 0 12";
                        var jump = Component.literal("[" + coords + "]").withStyle(style ->
                                style.withClickEvent(new ClickEvent.SuggestCommand("/tp @s " + teleport)));
                        source.sendSuccess(() -> Component.literal("Whirlpool at ").append(jump).append(
                                String.format(Locale.ROOT, " (%d blocks away, radius %d, depth %.1f, column %d, reach %.1f, power %.0f%%, %s)",
                                        Math.round(Math.sqrt(front.distanceSquared(position.x(), position.z()))),
                                        front.radius(), front.depth(), front.columnDepth(), front.columnReach(), front.strength() * 100,
                                        front.spin() > 0 ? "clockwise" : "counterclockwise")), false);
                    }
                }));
        return 1;
    }
    /** No ticket forcing for vanilla realms: only nearby, loaded, real open ocean. */
    private static int locateLoadedOcean(CommandSourceStack source) {
        var l=source.getLevel(); var origin=net.minecraft.core.BlockPos.containing(source.getPosition());
        net.minecraft.core.BlockPos best=null; long bestDistance=Long.MAX_VALUE;
        for(int dz=-144;dz<=144;dz+=16)for(int dx=-144;dx<=144;dx+=16){
            long d=dx*dx+dz*dz;if(d>=bestDistance)continue;
            var p=new net.minecraft.core.BlockPos(origin.getX()+dx,l.getSeaLevel()-1,origin.getZ()+dz);
            if(!l.isLoaded(p)||!l.getWorldBorder().isWithinBounds(p)||!l.getBiome(p).is(net.minecraft.tags.BiomeTags.IS_OCEAN)
                    ||!com.everterra.next.worldgen.geography.water.MarineCoast.open(l,p))continue;
            best=p;bestDistance=d;
        }
        if(best==null){source.sendFailure(Component.literal("No loaded open ocean nearby. Explore more sea, or use /locate biome minecraft:ocean."));return 0;}
        String coordinates=best.getX()+" "+best.getY()+" "+best.getZ();
        source.sendSuccess(()->Component.literal("Loaded open ocean at ["+coordinates+"]"),false);return 1;
    }
    private static int locateLoadedEddy(CommandSourceStack source) {
        var l=source.getLevel();var p=source.getPosition();
        var front=OceanCurrentWorld.findLoadedWhirlpool(l,p.x,p.z,320,false);
        if(front==null){source.sendFailure(Component.literal("No verified eddy in nearby loaded ocean. Sail farther to survey more water."));return 0;}
        source.sendSuccess(()->Component.literal(String.format(Locale.ROOT,
                "Local whirlpool at [%d %d %d], radius %d, column %d, power %.0f%%",front.x(),l.getSeaLevel()-1,front.z(),front.radius(),front.columnDepth(),front.strength()*100)),false);return 1;
    }

    private static int export(CommandSourceStack source, int scale) {
        var level = source.getLevel();
        if(OceanCurrentWorld.standalone(level)){source.sendFailure(Component.literal("Planetary survey maps require EverTerra World. Standalone Ocean surveys loaded seawater only."));return 0;}
        if (!OceanCurrentWorld.enabled(level)) {
            source.sendFailure(Component.literal("Ocean maps require an EverTerra Overworld preset."));
            return 0;
        }
        if (!EXPORTING.add(level)) {
            source.sendFailure(Component.literal("An ocean map is already being rendered for this world."));
            return 0;
        }
        long seed = level.getSeed();
        var model = OceanCurrentWorld.createModel(seed,
                PlanetTerrainDensity.surfaceField(level.getChunkSource().getGenerator()));
        int x = (int) Math.floor(source.getPosition().x());
        int z = (int) Math.floor(source.getPosition().z());
        var file = Path.of("everterra-surveys", "ocean-" + seed + "-" + x + "-" + z + "-" + scale + ".png");
        source.sendSuccess(() -> Component.literal("Rendering EverTerra ocean current map…"), false);
        CompletableFuture.runAsync(() -> {
            try {
                OceanCurrentMap.write(file, model, seed, x, z, scale);
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }, Util.backgroundExecutor()).whenComplete((none, failure) -> source.getServer().execute(() -> {
            EXPORTING.remove(level);
            if (failure != null) {
                EverTerraNext.LOGGER.warn("Could not export ocean current map", failure);
                source.sendFailure(Component.literal("Could not export ocean current map."));
            } else {
                source.sendSuccess(() -> Component.literal("Ocean map saved to " + file.toAbsolutePath()), false);
            }
        }));
        return 1;
    }
}

