package com.everterra.height14400.mixin;
import com.everterra.height14400.HeightProfileGuard;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(LevelStorageSource.class)
public abstract class SaveGuardMixin {
    @Shadow public abstract Path getLevelPath(String id);
    @Shadow public abstract Path getBaseDir();
    @Inject(method={"createAccess","validateAndCreateAccess"},at=@At("HEAD"))
    private void height14400$guard(String id,CallbackInfoReturnable<LevelStorageSource.LevelStorageAccess> cir) throws IOException {
        HeightProfileGuard.prepareWorld(getLevelPath(id),getBaseDir());
    }
}
