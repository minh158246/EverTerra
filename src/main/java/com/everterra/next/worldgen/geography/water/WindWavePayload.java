package com.everterra.next.worldgen.geography.water;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record WindWavePayload(BlockPos water, float direction, float amplitude, float wavelength,
                              float speed, boolean breaking) implements CustomPacketPayload {
    public static final Type<WindWavePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "wind_wave"));
    private static final StreamCodec<FriendlyByteBuf, WindWavePayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, WindWavePayload::water, ByteBufCodecs.FLOAT, WindWavePayload::direction,
            ByteBufCodecs.FLOAT, WindWavePayload::amplitude, ByteBufCodecs.FLOAT, WindWavePayload::wavelength,
            ByteBufCodecs.FLOAT, WindWavePayload::speed, ByteBufCodecs.BOOL, WindWavePayload::breaking,
            WindWavePayload::new);

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SurfaceLevel.TYPE, SurfaceLevel.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Murky.TYPE, Murky.CODEC);
    }

    @Override
    public Type<WindWavePayload> type() {
        return TYPE;
    }

    public record Murky(WindWavePayload wave, float height, float turbidity) implements CustomPacketPayload {
        public static final Type<Murky> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "sediment_plume"));
        static final StreamCodec<FriendlyByteBuf, Murky> CODEC = StreamCodec.composite(
                WindWavePayload.CODEC, Murky::wave, ByteBufCodecs.FLOAT, Murky::height,
                ByteBufCodecs.FLOAT, Murky::turbidity, Murky::new);

        @Override
        public Type<Murky> type() {
            return TYPE;
        }
    }

    public record SurfaceLevel(WindWavePayload wave, float height) implements CustomPacketPayload {
        // Keep the payload identifier used by the first lake seiche preview.
        public static final Type<SurfaceLevel> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "lake_wave"));
        private static final StreamCodec<FriendlyByteBuf, SurfaceLevel> CODEC = StreamCodec.composite(
                WindWavePayload.CODEC, SurfaceLevel::wave, ByteBufCodecs.FLOAT, SurfaceLevel::height, SurfaceLevel::new);

        @Override
        public Type<SurfaceLevel> type() {
            return TYPE;
        }
    }
}
