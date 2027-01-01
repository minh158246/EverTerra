package abyss.mixin;

import com.everterra.next.c9.*;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=C9Terrain.class,remap=false)
abstract class ArenaGeneration {
    @Shadow @Final private C9World w;

    // During the owning chunk's initial fill, before C9's normal height and light pass.
    @Inject(method="generate",at=@At(value="INVOKE",target="Lcom/everterra/next/c9/C9Terrain$Writer;finishCover(Lcom/everterra/next/c9/C9World;)V"))
    private void abyss$build(ChunkAccess chunk,CallbackInfo ci) {
        NiflheimChamber.generate(w,chunk);
    }
}
