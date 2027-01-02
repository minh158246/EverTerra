package bell.mixin;
import com.everterra.next.c9.*;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(value=C9Terrain.class,remap=false)
abstract class MountainMixin{
    @Shadow @Final private C9World w;
    @Inject(method="generate",at=@At(value="INVOKE",target="Lcom/everterra/next/c9/C9Terrain$Writer;finishCover(Lcom/everterra/next/c9/C9World;)V"))
    private void zhu$mountain(ChunkAccess c,CallbackInfo ci){BellMountain.place(w,c);}
}
@Mixin(value=C9MythicLayout.class,remap=false)
abstract class ReserveMixin{
    @Inject(method="reserved",at=@At("HEAD"),cancellable=true)
    private void zhu$sanctum(int id,int x,int z,CallbackInfoReturnable<Boolean> ci){
        if(BellMountain.reserved(id,x,z))ci.setReturnValue(true);
    }
}
