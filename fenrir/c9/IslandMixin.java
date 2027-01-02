package wolf.mixin;
import com.everterra.next.c9.*;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=C9Terrain.class,remap=false)
abstract class IslandMixin{
    @Shadow @Final private C9World w;
    @Inject(method="generate",at=@At(value="INVOKE",target="Lcom/everterra/next/c9/C9Terrain$Writer;finishCover(Lcom/everterra/next/c9/C9World;)V"))
    private void wolf$place(ChunkAccess c,CallbackInfo ci){WolfIsland.place(w,c);}
}
