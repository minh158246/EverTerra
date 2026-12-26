package com.everterra.next.worldgen.geography.ocean;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record OceanSurfacePayload(BlockPos water, float vx, float vz, float thermal) implements CustomPacketPayload {
    public static final Type<OceanSurfacePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "ocean_surface"));
    private static final StreamCodec<FriendlyByteBuf, OceanSurfacePayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OceanSurfacePayload::water, ByteBufCodecs.FLOAT, OceanSurfacePayload::vx,
            ByteBufCodecs.FLOAT, OceanSurfacePayload::vz, ByteBufCodecs.FLOAT, OceanSurfacePayload::thermal,
            OceanSurfacePayload::new);

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    @Override
    public Type<OceanSurfacePayload> type() {
        return TYPE;
    }
}
