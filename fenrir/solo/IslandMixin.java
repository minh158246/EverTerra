package wolf.mixin;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.*;
import net.minecraft.server.level.WorldGenRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wolf.*;
@Mixin(ChunkGenerator.class)
abstract class IslandMixin {
    @Inject(method="applyBiomeDecoration",at=@At("TAIL"))
    private void wolf$place(WorldGenLevel l,ChunkAccess c,StructureManager m,CallbackInfo ci){
        if(l instanceof WorldGenRegion w && Midgard.center(w.getLevel())!=null){
            var p=c.getPos();
            Lyngvi.generate(w.getSeed(),p.getMinBlockX(),p.getMinBlockZ(),(x,y,z,b)->
                w.setBlock(new net.minecraft.core.BlockPos(x,y+76,z),b.defaultBlockState(),2,0));
        }
    }
}
