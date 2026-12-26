package com.everterra.next.client;

import com.everterra.next.worldgen.geography.hydrology.RiverScenePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

final class RiverSceneAnimation {
    private RiverSceneAnimation() {}

    static void register() {
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> RiverRapidsAnimation.unload(chunk.getPos()));
        ClientPlayNetworking.registerGlobalReceiver(RiverScenePayload.TYPE,
                (scene, context) -> sync(context.client(), scene));
    }

    private static void sync(Minecraft client, RiverScenePayload scene) {
        if (client.level == null || client.particleEngine == null) return;
        for (var fall : scene.falls()) {
            var edge = fall.edge();
            if (Math.abs((edge.getX() >> 4) - scene.chunk().x()) <= 1
                    && Math.abs((edge.getZ() >> 4) - scene.chunk().z()) <= 1) {
                RiverCascadeAnimation.add(client, fall, true);
            }
        }
        RiverRapidsAnimation.updateChunk(client, scene.chunk(), scene.rapids());
    }
}