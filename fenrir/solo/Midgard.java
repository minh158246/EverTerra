package wolf;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
public final class Midgard {
    public static BlockPos center(ServerLevel l){return l.dimension()==Passage.LAND?new BlockPos(0,76,0):null;}
    public static int go(ServerPlayer p,boolean leave){return Passage.visit(p,leave?null:new BlockPos(0,77,73));}
}
