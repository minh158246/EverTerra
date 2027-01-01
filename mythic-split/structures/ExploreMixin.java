package myth.explore.mixin;
import myth.explore.ExploreSites;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.*;
import net.minecraft.server.level.WorldGenRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ChunkGenerator.class)
abstract class ExploreMixin {
    @Inject(method="applyBiomeDecoration",at=@At("TAIL"))
    private void explore$place(WorldGenLevel level,ChunkAccess chunk,StructureManager manager,CallbackInfo ci){
        if(level instanceof WorldGenRegion world&&ExploreSites.here(world.getLevel()))ExploreSites.place(world);
    }
}
