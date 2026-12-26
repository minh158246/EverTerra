package com.everterra.next.mixin;

import com.everterra.next.husbandry.HusbandryWorld;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Animal.class)
abstract class LivestockFeedingMixin {
    @Inject(method = "setInLove", at = @At("TAIL"))
    private void everterra$recordFeeding(Player player, CallbackInfo callback) {
        if (player instanceof ServerPlayer keeper) {
            HusbandryWorld.fed((Animal) (Object) this, keeper);
        }
    }
}
