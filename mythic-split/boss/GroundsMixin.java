package myth.duel.mixin;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.*;
import net.minecraft.server.level.WorldGenRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkGenerator.class)
abstract class GroundsMixin {
    @Inject(method="applyBiomeDecoration",at=@At("TAIL"))
    private void duel$place(WorldGenLevel level, ChunkAccess chunk, StructureManager manager, CallbackInfo ci){
        if(level instanceof WorldGenRegion world && world.getLevel().dimension()==myth.travel.Passage.LAND)
            com.everterra.next.worldgen.Battlefields.place(world);
    }
}
