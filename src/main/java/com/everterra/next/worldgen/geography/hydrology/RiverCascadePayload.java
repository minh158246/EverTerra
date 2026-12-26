package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record RiverCascadePayload(BlockPos edge, Direction downstream) implements CustomPacketPayload {
    public static final Type<RiverCascadePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "river_cascade"));
    static final StreamCodec<FriendlyByteBuf, RiverCascadePayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RiverCascadePayload::edge,
            Direction.STREAM_CODEC, RiverCascadePayload::downstream, RiverCascadePayload::new);

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    @Override
    public Type<RiverCascadePayload> type() {
        return TYPE;
    }
}
