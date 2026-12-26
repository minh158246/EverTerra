package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

public record RiverSurfacePayload(Vec3 position, float heading, float turn, float speed)
        implements CustomPacketPayload {
    public static final Type<RiverSurfacePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "river_surface"));
    private static final StreamCodec<FriendlyByteBuf, RiverSurfacePayload> CODEC = StreamCodec.composite(
            Vec3.STREAM_CODEC, RiverSurfacePayload::position, ByteBufCodecs.FLOAT, RiverSurfacePayload::heading,
            ByteBufCodecs.FLOAT, RiverSurfacePayload::turn, ByteBufCodecs.FLOAT, RiverSurfacePayload::speed,
            RiverSurfacePayload::new);

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Tinted.TYPE, Tinted.CODEC);
    }

    @Override
    public Type<RiverSurfacePayload> type() {
        return TYPE;
    }

    public record Tinted(RiverSurfacePayload ripple, float turbidity) implements CustomPacketPayload {
        public static final Type<Tinted> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "river_surface_tinted"));
        private static final StreamCodec<FriendlyByteBuf, Tinted> CODEC = StreamCodec.composite(
                RiverSurfacePayload.CODEC, Tinted::ripple, ByteBufCodecs.FLOAT, Tinted::turbidity, Tinted::new);

        @Override
        public Type<Tinted> type() {
            return TYPE;
        }
    }
}
