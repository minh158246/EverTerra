package com.everterra.next.worldgen.geography.water;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.List;

public record WaterSurfacePayload(ChunkPos chunk, List<Current> currents, List<WindWavePayload.Murky> waves, long marineSalt)
        implements CustomPacketPayload {
    public static final Type<WaterSurfacePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "water_surface_chunk_v2"));
    private static final StreamCodec<FriendlyByteBuf, WaterSurfacePayload> CODEC = StreamCodec.composite(
            ChunkPos.STREAM_CODEC, WaterSurfacePayload::chunk,
            Current.CODEC.apply(ByteBufCodecs.list(64)), WaterSurfacePayload::currents,
            WindWavePayload.Murky.CODEC.apply(ByteBufCodecs.list(4)), WaterSurfacePayload::waves,
            ByteBufCodecs.LONG, WaterSurfacePayload::marineSalt,
            WaterSurfacePayload::new);

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    @Override
    public Type<WaterSurfacePayload> type() {
        return TYPE;
    }

    public record Current(BlockPos water, float vx, float vz, float hue, boolean ocean) {
        private static final StreamCodec<FriendlyByteBuf, Current> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Current::water, ByteBufCodecs.FLOAT, Current::vx,
                ByteBufCodecs.FLOAT, Current::vz, ByteBufCodecs.FLOAT, Current::hue,
                ByteBufCodecs.BOOL, Current::ocean, Current::new);
    }
}