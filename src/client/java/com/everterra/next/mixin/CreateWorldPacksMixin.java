package com.everterra.next.mixin;

import com.everterra.next.integration.NewWorldPacks;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.WorldDataConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(CreateWorldScreen.class)
abstract class CreateWorldPacksMixin {
    @ModifyArg(method = "openCreateWorldScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/worldselection/CreateWorldScreen;createDefaultLoadConfig(Lnet/minecraft/server/packs/repository/PackRepository;Lnet/minecraft/world/level/WorldDataConfiguration;)Lnet/minecraft/server/WorldLoader$InitConfig;"),
            index = 1)
    private static WorldDataConfiguration everterra$selectNewWorldPacks(WorldDataConfiguration configuration) {
        return NewWorldPacks.withDefaults(configuration);
    }
}
