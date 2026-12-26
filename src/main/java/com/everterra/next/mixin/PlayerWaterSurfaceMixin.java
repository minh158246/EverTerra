package com.everterra.next.mixin;

import com.everterra.next.worldgen.geography.water.WaterSurfaceWorld;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerChunkSender.class)
abstract class PlayerWaterSurfaceMixin {
    @Inject(method = "sendChunk", at = @At("RETURN"))
    private static void everterra$watchWaterSurface(ServerGamePacketListenerImpl listener, ServerLevel level,
                                                  LevelChunk chunk, CallbackInfo ci) {
        WaterSurfaceWorld.watch(level, listener.player, chunk);
    }
}