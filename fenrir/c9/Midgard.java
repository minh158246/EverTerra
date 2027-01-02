package wolf;
import com.everterra.next.c9.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import java.util.Set;
public final class Midgard{
    public static BlockPos center(ServerLevel l){var w=C9World.of(l);return w==null?null:WolfIsland.center(w);}
    public static int go(ServerPlayer p,boolean leave){
        var l=p.level();var w=C9World.of(l);
        if(w==null||(!p.isCreative()&&(w.state.last(p.getUUID())!=2||(w.state.unlocked(p.getUUID())&4)==0)))return 0;
        if(!leave&&!p.isCreative()&&w.nodeAt(p.blockPosition())!=2)return 0;
        if(leave&&p.blockPosition().distSqr(center(l))>210*210)return 0;
        var target=leave?w.node(2):center(l).offset(0,1,73);
        l.getChunkAt(target);
        if(leave)target=C9Travel.landing(w,l,2);
        if(target==null||!l.getBlockState(target.below()).isSolid()||!l.getBlockState(target).isAir()||!l.getBlockState(target.above()).isAir())return 0;
        p.resetFallDistance();p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        return p.teleportTo(l,target.getX()+.5,target.getY(),target.getZ()+.5,Set.of(),180,0,false)?1:0;
    }
}
