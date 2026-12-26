package com.everterra.next.history;

import com.everterra.next.EverTerraNext;
import com.everterra.next.worlddata.WorldData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/** A recent event journal. Simulation owners persist their own current state. */
public final class WorldHistory {
    private static final int CAPACITY = 128;
    private static final int DISPLAY_LIMIT = 8;
    private static final int VERSION = 1;
    private static final AttachmentType<Journal> JOURNAL = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "history"), Journal.CODEC);

    private WorldHistory() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("history").executes(command -> show(command.getSource(), false))
                                .then(Commands.literal("regional").executes(command -> show(command.getSource(), true))))));
    }

    public static void record(ServerLevel level, BlockPos position, String event, int value) {
        var entries = entries(level);
        int start = Math.max(0, entries.size() - CAPACITY + 1);
        var updated = new ArrayList<>(entries.subList(start, entries.size()));
        updated.add(new Event(level.getGameTime(), position.immutable(), event, value));
        level.setAttached(JOURNAL, new Journal(VERSION, List.copyOf(updated)));
    }

    private static List<Event> entries(ServerLevel level) {
        var journal = level.getAttached(JOURNAL);
        return journal == null ? List.of() : journal.events();
    }

    private static int show(CommandSourceStack source, boolean regional) {
        var level = source.getLevel();
        var address = WorldData.address(level.dimension(), BlockPos.containing(source.getPosition()));
        var events = entries(level).reversed().stream()
                .filter(event -> !regional || sameRegion(address, event.position()))
                .limit(DISPLAY_LIMIT).toList();
        source.sendSuccess(() -> Component.literal("EverTerra history "
                + (regional ? "region (" + address.regionX() + ", " + address.regionZ() + ")" : "dimension")
                + ", showing " + events.size() + " recent events."), false);
        for (var event : events) {
            source.sendSuccess(() -> Component.literal("Tick " + event.tick() + " " + event.type() + " at "
                    + event.position().toShortString() + ", value " + event.value()), false);
        }
        return events.size();
    }

    private static boolean sameRegion(WorldData.Address origin, BlockPos event) {
        var address = WorldData.address(origin.dimension(), event);
        return origin.regionX() == address.regionX() && origin.regionZ() == address.regionZ();
    }

    private record Journal(int version, List<Event> events) {
        static final Codec<Journal> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(VERSION, VERSION).fieldOf("version").forGetter(Journal::version),
                Event.CODEC.listOf(0, CAPACITY).fieldOf("events").forGetter(Journal::events)
        ).apply(instance, Journal::new));
    }

    private record Event(long tick, BlockPos position, String type, int value) {
        static final Codec<Event> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("tick").forGetter(Event::tick),
                BlockPos.CODEC.fieldOf("position").forGetter(Event::position),
                Codec.STRING.fieldOf("type").forGetter(Event::type),
                Codec.INT.fieldOf("value").forGetter(Event::value)
        ).apply(instance, Event::new));
    }
}
