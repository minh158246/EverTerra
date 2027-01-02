package wolf.mixin;
import com.everterra.next.c9.Frontier;
import com.everterra.next.c9.C9FrontierSites;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import com.everterra.next.c9.WolfIsland;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

// The lazy Frontier pass runs after C9Terrain. Respect Lyngvi in that pass too.
@Mixin(value=Frontier.class,remap=false)
abstract class LyngviReserveMixin {
    @Redirect(method="ensure",at=@At(value="INVOKE",target="Lcom/everterra/next/c9/C9FrontierSites;terrace(Lcom/everterra/next/c9/C9FrontierSites$Site;III)I"))
    private static int wolf$reserve(C9FrontierSites.Site site,int x,int z,int h,ServerLevel level,LevelChunk chunk,int layer){
        return WolfIsland.frontierHeight(site,x,z,h,layer);
    }
}
