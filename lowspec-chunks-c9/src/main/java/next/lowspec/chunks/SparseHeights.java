package next.lowspec.chunks;

import java.util.Set;
import java.util.concurrent.atomic.LongAdder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import next.lowspec.chunks.mixin.HeightSetter;

/** Single-owner generation only. No global block data, locks or async chunk mutations. */
public final class SparseHeights {
    private SparseHeights() {}
    private static final FabricLoader LOADER=FabricLoader.getInstance();
    public static final boolean ENABLED=!Boolean.getBoolean("lowspecchunks.vanillaHeights")
            && !LOADER.isModLoaded("zfastnoise") && !LOADER.isModLoaded("c2me");
    public static final LongAdder calls=new LongAdder(), skipped=new LongAdder();

    public static void prime(ProtoChunk chunk, Set<Heightmap.Types> requested) {
        var types=requested.toArray(Heightmap.Types[]::new);
        var output=new HeightSetter[types.length];
        for(int t=0;t<types.length;t++)
            output[t]=(HeightSetter)(Object)chunk.getOrCreateHeightmapUnprimed(types[t]);
        var sections=chunk.getSections();
        // One top-down pass builds the list of nonempty sections for all 256 columns.
        // Vanilla ProtoChunk.getBlockState returns AIR for every hasOnlyAir section.
        int top=chunk.getHighestFilledSectionIndex(), n=0;
        int[] active=new int[top+1];
        for(int i=top;i>=0;i--) if(!sections[i].hasOnlyAir()) active[n++]=i;
        calls.increment();
        skipped.add(top+1-n);
        int base=chunk.getMinY();
        for(int x=0;x<16;x++) for(int z=0;z<16;z++) {
            int unresolved=(1<<types.length)-1;
            for(int i=0;i<n && unresolved!=0;i++) {
                int index=active[i];
                var section=sections[index];
                for(int y=15;y>=0 && unresolved!=0;y--) {
                    var state=section.getBlockState(x,y,z);
                    if(state.is(Blocks.AIR)) continue;
                    for(int bits=unresolved;bits!=0;bits&=bits-1) {
                        int k=Integer.numberOfTrailingZeros(bits);
                        if(types[k].isOpaque().test(state)) {
                            output[k].lsChunks$set(x,z,base+(index<<4)+y+1);
                            unresolved&=~(1<<k);
                        }
                    }
                }
            }
            // As in native priming, a predicate that matched nothing leaves its entry alone.
        }
    }
}
