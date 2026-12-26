package com.everterra.next.worldgen.geography.ocean;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record OceanWhirlpoolPayload(BlockPos center, int radius, int spin, float strength, int columnDepth, float surfaceCap) implements CustomPacketPayload {
    public static final Type<OceanWhirlpoolPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "ocean_whirlpool_v2"));
    private static final StreamCodec<FriendlyByteBuf, OceanWhirlpoolPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OceanWhirlpoolPayload::center, ByteBufCodecs.VAR_INT, OceanWhirlpoolPayload::radius,
            ByteBufCodecs.VAR_INT, OceanWhirlpoolPayload::spin, ByteBufCodecs.FLOAT, OceanWhirlpoolPayload::strength,
            ByteBufCodecs.VAR_INT, OceanWhirlpoolPayload::columnDepth,
            ByteBufCodecs.FLOAT, OceanWhirlpoolPayload::surfaceCap, OceanWhirlpoolPayload::new);

    public OceanWhirlpoolPayload(BlockPos center, int radius, int spin, float strength) {
        this(center, radius, spin, strength, 0, 0);
    }

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    @Override
    public Type<OceanWhirlpoolPayload> type() {
        return TYPE;
    }
}
