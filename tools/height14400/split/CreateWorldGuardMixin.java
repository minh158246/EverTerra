package com.everterra.height14400.mixin;
import com.everterra.height14400.HeightProfileGuard;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldGuardMixin {
    @Unique private static final SystemToast.SystemToastId height14400$saveError=new SystemToast.SystemToastId(10000L);
    @Redirect(method="createNewWorldDirectory",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/storage/LevelStorageSource;createAccess(Ljava/lang/String;)Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;"))
    private static LevelStorageSource.LevelStorageAccess height14400$open(LevelStorageSource storage,String id) throws IOException {
        try { return storage.createAccess(id); }
        catch(HeightProfileGuard.SaveRejected e){
            SystemToast.addOrUpdate(Minecraft.getInstance().gui.toastManager(),height14400$saveError,
                Component.literal("EverTerra Height Engine"),Component.literal(e.getMessage()));
            throw e;
        }
    }
}
