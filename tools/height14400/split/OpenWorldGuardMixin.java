package com.everterra.height14400.mixin;
import com.everterra.height14400.HeightProfileGuard;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
@Mixin(WorldOpenFlows.class)
public abstract class OpenWorldGuardMixin {
    @Unique private static final SystemToast.SystemToastId height14400$saveError=new SystemToast.SystemToastId(10000L);
    @Redirect(method="createWorldAccess",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/storage/LevelStorageSource;validateAndCreateAccess(Ljava/lang/String;)Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;"))
    private LevelStorageSource.LevelStorageAccess height14400$open(LevelStorageSource storage,String id) throws IOException, net.minecraft.world.level.validation.ContentValidationException {
        try { return storage.validateAndCreateAccess(id); }
        catch(HeightProfileGuard.SaveRejected e){
            SystemToast.addOrUpdate(Minecraft.getInstance().gui.toastManager(),height14400$saveError,
                Component.literal("EverTerra Height Engine"),Component.literal(e.getMessage()));
            throw e;
        }
    }
}
