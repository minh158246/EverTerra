package everterra.modules.audit;

import com.everterra.next.ModuleRuntime;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterWorldFeature;
import com.everterra.next.worldgen.geography.ocean.OceanCurrentWorld;
import com.everterra.next.worldgen.geography.water.MarineCoast;
import com.everterra.next.worldgen.geography.water.MarineWorld;
import com.everterra.next.worldgen.geography.water.OceanSwellWorld;
import com.everterra.next.worldgen.geography.water.WindWaveWorld;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Native vanilla-world Ocean module audit. Only this isolated test forces chunks. */
public final class StandaloneOceanAudit implements DedicatedServerModInitializer {
    private static void check(boolean ok,String what) {if(!ok)throw new IllegalStateException(what);}
    @Override public void onInitializeServer() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> server.execute(()->run(server)));
    }
    private static void load(ServerLevel l,BlockPos p,int radius,List<BlockPos> forced) {
        for(int z=-radius;z<=radius;z++)for(int x=-radius;x<=radius;x++) {
            int cx=(p.getX()>>4)+x,cz=(p.getZ()>>4)+z;
            if(l.setChunkForced(cx,cz,true))forced.add(new BlockPos(cx,0,cz));
            l.getChunk(cx,cz);
        }
    }
    private static void run(MinecraftServer server) {
        var l=server.overworld();var forced=new ArrayList<BlockPos>();
        try {
            check(ModuleRuntime.modular()&&!ModuleRuntime.world()&&ModuleRuntime.ocean()&&!ModuleRuntime.mythology(),"expected Core + Ocean only");
            check(OceanCurrentWorld.enabled(l)&&OceanCurrentWorld.standalone(l),"standalone vanilla sea disabled");
            check(MarineWorld.salt(l)!=0,"marine salt absent");
            var packs=l.getServer().getPackRepository().getSelectedIds();
            check(packs.contains("everterra_next:marine"),"marine default pack not enabled: "+packs);
            check(!packs.contains("everterra_next:freshwater")&&FreshwaterWorldFeature.enabledFeature(l)==null,"Ocean-only must not enable terrain carving");
            int y=l.getSeaLevel()-1;
            var deep=l.findClosestBiome3d(h->h.is(BiomeTags.IS_OCEAN)&&h.unwrapKey().map(k->k.identifier().getPath().contains("deep")).orElse(false),new BlockPos(0,y,0),8192,32,24);
            check(deep!=null,"no nearby vanilla deep ocean biome");var origin=deep.getFirst().atY(y);
            load(l,origin,1,forced);
            BlockPos sea=null;
            for(int dz=-12;dz<=12&&sea==null;dz+=3)for(int dx=-12;dx<=12;dx+=3){
                var p=origin.offset(dx,0,dz);
                if(!l.isLoaded(p)||!l.getBiome(p).is(BiomeTags.IS_OCEAN)||!MarineCoast.open(l,p)||MarineCoast.columnDepth(l,p)<10)continue;
                sea=p;break;
            }
            check(sea!=null,"deep biome lacked loaded exposed sea water");
            var flow=OceanCurrentWorld.sampleWater(l,sea,false);
            var layer=OceanCurrentWorld.sampleWater(l,sea.below(3),false);
            check(flow!=null&&flow.speed()>.002&&layer!=null&&layer.speed()>.001,"physical open-sea surface/depth current missing");
            var wave=WindWaveWorld.sample(l,sea.getX(),sea.getZ());
            check(wave!=null&&wave.water().equals(sea)&&wave.wave().amplitude()>0,"actual open sea wave sample absent");
            double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
            for(int t=0;t<=160;t+=4){double h=OceanSwellWorld.serverRawHeight(l,sea.getX()+.5,sea.getZ()+.5,l.getGameTime()+t);check(Double.isFinite(h),"nonfinite wave");min=Math.min(min,h);max=Math.max(max,h);}
            check(max-min>.005,"surface oscillation missing");
            var eddy=OceanCurrentWorld.findLoadedWhirlpool(l,sea.getX(),sea.getZ(),160,false);
            if(eddy!=null)check(eddy.radius()>=8&&eddy.columnDepth()>=5,"invalid loaded whirlpool fit");
            System.out.printf(Locale.ROOT,"OCEAN100 NATIVE WATER: sea=%s current=%.4f deep=%.4f wave=%.4f range=%.4f..%.4f column=%d eddy=%s%n",sea,flow.speed(),layer.speed(),wave.wave().amplitude(),min,max,MarineCoast.columnDepth(l,sea),eddy==null?"none naturally in loaded fixture":eddy.x()+","+eddy.z()+" radius="+eddy.radius());
            var landFound=l.findClosestBiome3d(h->!h.is(BiomeTags.IS_OCEAN)&&!h.is(BiomeTags.IS_BEACH)&&h.unwrapKey().map(k->k.identifier().getPath().equals("plains")).orElse(false),new BlockPos(0,y,0),8192,32,24);
            check(landFound!=null,"no plains witness");var inland=landFound.getFirst().atY(y);load(l,inland,0,forced);
            check(OceanCurrentWorld.sampleWater(l,inland,false)==null,"inland terrain falsely treated as ocean");
            // A sealed one-block cave pool in the isolated test is rejected even though its fluid is real.
            var cave=inland.below(12);var roof=cave.above();var oldWater=l.getBlockState(cave);var oldRoof=l.getBlockState(roof);
            try{l.setBlockAndUpdate(cave,Blocks.WATER.defaultBlockState());l.setBlockAndUpdate(roof,Blocks.STONE.defaultBlockState());
                check(l.getFluidState(cave).is(FluidTags.WATER),"cave witness not water");
                check(OceanCurrentWorld.sampleWater(l,cave,false)==null,"isolated cave pool falsely treated as ocean");
            }finally{l.setBlockAndUpdate(cave,oldWater);l.setBlockAndUpdate(roof,oldRoof);}
            System.out.println("OCEAN STANDALONE NATIVE PASS: real vanilla sea, current, wave, land/cave exclusion, default marine pack, no freshwater carving");
        }catch(Throwable error){System.err.println("OCEAN STANDALONE NATIVE FAIL: "+error);error.printStackTrace();}
        finally{for(var p:forced)l.setChunkForced(p.getX(),p.getZ(),false);server.halt(false);}
    }
}
