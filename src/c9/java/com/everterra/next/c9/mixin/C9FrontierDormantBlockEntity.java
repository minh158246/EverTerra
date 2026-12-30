package com.everterra.next.c9.mixin;

import com.everterra.next.c9.Frontier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
abstract class C9FrontierDormantBlockEntity {
    @Shadow @Final private BlockEntity blockEntity;
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void frontier$sleep(CallbackInfo ci){
        if(blockEntity.getLevel() instanceof ServerLevel l && Frontier.asleep(l,blockEntity.getBlockPos().getY()))ci.cancel();
    }
}
