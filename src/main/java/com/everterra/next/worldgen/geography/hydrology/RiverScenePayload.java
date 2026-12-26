package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.List;

public record RiverScenePayload(ChunkPos chunk, List<RiverCascadePayload> falls, List<RiverRapidPayload> rapids)
        implements CustomPacketPayload {
    public static final Type<RiverScenePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "river_scene_chunk"));
    private static final StreamCodec<FriendlyByteBuf, RiverScenePayload> CODEC = StreamCodec.composite(
            ChunkPos.STREAM_CODEC, RiverScenePayload::chunk,
            RiverCascadePayload.CODEC.apply(ByteBufCodecs.list(256)), RiverScenePayload::falls,
            RiverRapidPayload.CODEC.apply(ByteBufCodecs.list(256)), RiverScenePayload::rapids, RiverScenePayload::new);

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    @Override
    public Type<RiverScenePayload> type() {
        return TYPE;
    }
}