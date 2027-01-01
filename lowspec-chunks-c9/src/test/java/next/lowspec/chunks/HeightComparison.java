package next.lowspec.chunks;

import java.util.Arrays;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.ticks.ProtoChunkTicks;

/** Shared by the two isolated test launchers, never packaged into the mod. */
public final class HeightComparison {
    private HeightComparison() {}
    // Both maps see the same 4096 states per section. The anonymous subclass
    // falls through PrimeMixin to the unmodified Minecraft implementation.
    // Section references are used read-only and neither proxy enters the world.
    private static long measure(ProtoChunk c,EnumSet<Heightmap.Types> types){
        long t=System.nanoTime();
        Heightmap.primeHeightmaps(c,types);
        return System.nanoTime()-t;
    }
    public static void compareStored(ServerLevel level,LevelChunk original,long[] results){
        var factory=PalettedContainerFactory.create(level.registryAccess());
        var fast=new ProtoChunk(original.getPos(),UpgradeData.EMPTY,original.getSections().clone(),
                new ProtoChunkTicks<>(),new ProtoChunkTicks<>(),level,factory,null);
        var nativeView=new ProtoChunk(original.getPos(),UpgradeData.EMPTY,original.getSections().clone(),
                new ProtoChunkTicks<>(),new ProtoChunkTicks<>(),level,factory,null){};
        var types=EnumSet.allOf(Heightmap.Types.class);
        Heightmap.primeHeightmaps(nativeView,types);
        Heightmap.primeHeightmaps(fast,types);
        // Alternate native-first and addon-first against the same sections.
        for(int i=0;i<4;i++){
            results[0]+=measure(nativeView,types);
            results[1]+=measure(fast,types);
            results[1]+=measure(fast,types);
            results[0]+=measure(nativeView,types);
        }
        for(var t:types){
            var expected=nativeView.getOrCreateHeightmapUnprimed(t).getRawData();
            var actual=fast.getOrCreateHeightmapUnprimed(t).getRawData();
            if (!Arrays.equals(expected,actual))
                throw new AssertionError("generated map mismatch "+original.getPos()+" "+t);
        }
    }

}
