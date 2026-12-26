package com.everterra.next.worldgen.geography.water;

import com.everterra.next.EverTerraNext;
import com.everterra.next.simulation.SimulationScheduler;
import com.everterra.next.worldgen.geography.ocean.OceanCurrentWorld;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.function.Function;

/** A single dimension clock, including storm memory during times with no active sea chunks. */
public final class WaterClockWorld {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "water_clock");
    private static final Codec<WaterClock> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("tick").forGetter(WaterClock::tick),
            Codec.doubleRange(0, 1).fieldOf("energy").forGetter(WaterClock::energy),
            Codec.DOUBLE.fieldOf("integral").forGetter(WaterClock::integral),
            Codec.doubleRange(0, 1).fieldOf("forcing").forGetter(WaterClock::forcing)
    ).apply(instance, WaterClock::new));
    private static final AttachmentType<WaterClock> CLOCK = AttachmentRegistry.createPersistent(ID, CODEC);
    private static Function<Level, WaterClock> client = level -> WaterClock.calm(level.getGameTime());

    private WaterClockWorld() {}

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(Sync.TYPE, Sync.CODEC);
        SimulationScheduler.add("water_clock", 10, SimulationScheduler.Scope.OVERWORLD, WaterClockWorld::tick);
    }

    public static void setClient(Function<Level, WaterClock> source) {
        client = source;
    }

    public static WaterClock sample(Level level) {
        if (!(level instanceof ServerLevel server)) return client.apply(level);
        var saved = server.getAttached(CLOCK);
        return saved == null ? WaterClock.calm(level.getGameTime()) : saved.advance(level.getGameTime(), saved.forcing());
    }

    private static void tick(ServerLevel level, long tick) {
        if (!OceanCurrentWorld.enabled(level)) return;
        double forcing = WaterClock.forcing(level.getRainLevel(1), level.getThunderLevel(1));
        var last = level.getAttached(CLOCK);
        if (last == null) last = WaterClock.calm(tick - 10);
        // Never replay a paused interval using today's weather.
        if (tick - last.tick() > 10 || tick < last.tick()) {
            last = new WaterClock(tick - 10, last.energy(), last.integral(), last.forcing());
        }
        var clock = last.advance(tick, forcing);
        if (forcing > 0 || last.energy() > 0) level.setAttached(CLOCK, clock);
        if (tick % 20 == 0 || forcing != last.forcing()) {
            var packet = new Sync(clock.tick(), clock.energy(), clock.integral(), clock.forcing());
            for (var player : level.players()) {
                if (ServerPlayNetworking.canSend(player, Sync.TYPE)) ServerPlayNetworking.send(player, packet);
            }
        }
    }

    public record Sync(long tick, double energy, double integral, double forcing) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ID);
        private static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Sync::tick, ByteBufCodecs.DOUBLE, Sync::energy,
                ByteBufCodecs.DOUBLE, Sync::integral, ByteBufCodecs.DOUBLE, Sync::forcing, Sync::new);

        @Override
        public Type<Sync> type() { return TYPE; }
    }
}
