package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record AquaticCurrentPayload(int entityId, BlockPos water, float dx, float dz, float speed)
        implements CustomPacketPayload {
    public static final Type<AquaticCurrentPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "boat_current"));
    private static final StreamCodec<FriendlyByteBuf, AquaticCurrentPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AquaticCurrentPayload::entityId, BlockPos.STREAM_CODEC, AquaticCurrentPayload::water,
            ByteBufCodecs.FLOAT, AquaticCurrentPayload::dx, ByteBufCodecs.FLOAT, AquaticCurrentPayload::dz,
            ByteBufCodecs.FLOAT, AquaticCurrentPayload::speed, AquaticCurrentPayload::new);

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    @Override
    public Type<AquaticCurrentPayload> type() {
        return TYPE;
    }
}
