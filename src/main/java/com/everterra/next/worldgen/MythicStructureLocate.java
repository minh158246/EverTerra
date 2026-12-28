package com.everterra.next.worldgen;

import com.mojang.brigadier.tree.CommandNode;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Expose seed-anchored, chunk-owned EverTerra monuments via vanilla /locate structure.
 * Literal children take precedence only for our explicit IDs; vanilla arguments/tags remain untouched. */
public final class MythicStructureLocate {
    private MythicStructureLocate(){}
    @FunctionalInterface private interface Finder { BlockPos find(CommandSourceStack source, BlockPos origin); }
    private static final Map<String,Finder> FINDS = new LinkedHashMap<>();
    private static final Map<String,String> NAMES = new LinkedHashMap<>();
    private static void add(String id,String name,Finder finder){
        String key="everterra_next:"+id;
        if(FINDS.putIfAbsent(key,finder)!=null)throw new IllegalStateException("Duplicate structure "+key);
        NAMES.put(key,name);
    }
    static {
        for(int i=0;i<OlympusTemples.IDS.length;i++){
            final int k=i;
            add("olympus_"+OlympusTemples.IDS[k],OlympusTemples.NAMES[k],(s,o)->{
                var site=OlympusTemples.nearest(s.getLevel(),o,k,131072);
                return site==null?null:new BlockPos(site.x(),site.y()+3,site.z()+Math.max(8,site.rz()-3));
            });
        }
        add("hades_sanctum","Sanctum of the Underworld King",(s,o)->{
            var site=OlympianMiniBossSites.nearestHades(s.getLevel(),o);
            return site==null?null:site.floor().offset(0,1,site.halfDepth()-3);
        });
        // Preserve legacy locate commands without generating a second temple.
        add("olympus_cronus",OlympusTemples.NAMES[6],FINDS.get("everterra_next:olympus_chronos"));
        String[] sanctuary={"penglai_palace","fangzhang_skywatch","yingzhou_moon_pavilion"};
        String[] ao={"penglai_great_ao","fangzhang_great_ao","yingzhou_great_ao"};
        for(int i=0;i<3;i++){
            final int k=i;
            add(sanctuary[k],PenglaiStructureWorld.displayName(k),(s,o)->{
                var site=PenglaiStructureWorld.nearest(s.getLevel(),o,k,65536);
                return site==null?null:new BlockPos(site.x(),site.y()+1,site.z());
            });
            add(ao[k],PenglaiAoWorld.name(k),(s,o)->{
                var l=s.getLevel();var site=PenglaiAoWorld.nearest(l,o,k,65536);if(site==null)return null;
                int x=site.blockX(1.44,0),z=site.blockZ(1.44,0);
                int y=(int)Math.ceil(l.getChunkSource().randomState().sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z))+2;
                return new BlockPos(x,y,z);
            });
        }
        for(int i=0;i<PenglaiDiscoveryWorld.IDS.length;i++){
            final int k=i;
            add("penglai_"+PenglaiDiscoveryWorld.IDS[k],PenglaiDiscoveryWorld.NAMES[k],(s,o)->{
                var l=s.getLevel();var site=PenglaiDiscoveryWorld.nearest(l,o,k,65536);if(site==null)return null;
                int y=PenglaiDiscoveryWorld.floor(l,site);return y==Integer.MIN_VALUE?null:new BlockPos(site.x(),y+1,site.z());
            });
        }
        for(var zone:MythicFrontier.Zone.values()){
            String id=MythicFrontierWorld.structureId(zone);
            add(id,id.replace('_',' '),(s,o)->{
                var site=MythicFrontierWorld.nearest(s.getLevel(),o,zone);
                return site==null?null:new BlockPos(site.x(),site.y()+1,site.z());
            });
        }
    }
    public static List<String> ids(){return FINDS.keySet().stream().filter(k->!k.equals("everterra_next:olympus_cronus")).toList();}
    public static void register(){
        CommandRegistrationCallback.EVENT.register((dispatcher,access,env)->{
            CommandNode<CommandSourceStack> locate=dispatcher.getRoot().getChild("locate");
            if(locate==null||locate.getChild("structure")==null)throw new IllegalStateException("Vanilla locate structure unavailable");
            CommandNode<CommandSourceStack> structure=locate.getChild("structure");
            FINDS.forEach((id,finder)->structure.addChild(Commands.literal(id).executes(ctx->report(ctx.getSource(),id,finder)).build()));
        });
    }
    private static int report(CommandSourceStack source,String id,Finder finder){
        var origin=BlockPos.containing(source.getPosition());var found=finder.find(source,origin);
        if(found==null){source.sendFailure(Component.literal("No accessible "+NAMES.get(id)+" in the search area."));return 0;}
        int distance=(int)Math.floor(Math.hypot((double)found.getX()-origin.getX(),(double)found.getZ()-origin.getZ()));
        source.sendSuccess(()->Component.literal(NAMES.get(id)+" ("+id+") at ["+found.getX()+", "+found.getY()+", "+found.getZ()+"] ("+distance+" blocks away)"),false);
        return Math.max(1,distance);
    }
}
