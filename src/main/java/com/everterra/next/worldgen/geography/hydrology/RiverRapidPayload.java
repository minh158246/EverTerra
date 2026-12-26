package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record RiverRapidPayload(BlockPos water, float heading, float strength) implements CustomPacketPayload {
    public static final Type<RiverRapidPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "river_rapid"));
    static final StreamCodec<FriendlyByteBuf, RiverRapidPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RiverRapidPayload::water, ByteBufCodecs.FLOAT, RiverRapidPayload::heading,
            ByteBufCodecs.FLOAT, RiverRapidPayload::strength, RiverRapidPayload::new);

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    @Override
    public Type<RiverRapidPayload> type() {
        return TYPE;
    }
}