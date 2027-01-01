package myth.explore;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.levelgen.Heightmap;

public final class ExploreSites implements ModInitializer {
    public static final String[] IDS={"pantheon","athena","poseidon_oracle","apollo","hera","penglai_palace","fangzhang_skywatch","yingzhou_moon_pavilion",
        "elysium_hero_temple","elysium_wind_colonnade","elysium_memorial","tartarus_bronze_gate","tartarus_titan_vault","tartarus_ash_obelisk",
        "avalon_stone_circle","avalon_chapel","avalon_tor_keep","yggdrasil_urd_shrine","yggdrasil_mimir_well","yggdrasil_hvergelmir_hall","penglai_waygate","penglai_watchtower","penglai_way_shrine","penglai_hermitage","penglai_sunken_reliquary"};
    public record Site(int kind,int x,int y,int z,int rx,int rz,int facing){}
    private static final int SPACING=768;
    private static final Map<ServerLevel,Map<Integer,Site>> CACHE=new WeakHashMap<>();
    public static boolean here(ServerLevel l){return l.dimension()==Passage.LAND;}
    static int gx(int i){return (i%4)*SPACING+8;}
    static int gz(int i){return (i/4)*SPACING+8;}
    private static int height(ServerLevel l,int x,int z){
        var src=l.getChunkSource();
        return src.getGenerator().getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,l,src.randomState())-1;
    }
    private static Site choose(ServerLevel l,int i){
        int rx=i==0?57:i<5?39:i<8?22:13;int rz=i==0?35:i<5?25:i<8?22:13;
        int bx=gx(i),bz=gz(i),by=70;double best=Double.POSITIVE_INFINITY;
        // Pick a stable dry and reasonably flat terrace from the seed's noise heightmap.
        for(int dx:new int[]{0,-112,112})for(int dz:new int[]{0,-112,112}){
            int x=gx(i)+dx,z=gz(i)+dz,h=height(l,x,z),lo=h,hi=h;
            for(int a:new int[]{-rx,rx})for(int b:new int[]{-rz,rz}){int q=height(l,x+a,z+b);lo=Math.min(lo,q);hi=Math.max(hi,q);}
            double score=3*(hi-lo)+Math.max(0,65-lo)*20+Math.max(0,hi-150)*5+Math.hypot(dx,dz)*.014;
            if(score<best){best=score;bx=x;bz=z;by=Math.clamp(h,66,150);}
        }
        return new Site(i,bx,by,bz,rx,rz,0);
    }
    public static Site site(ServerLevel l,int i){
        if(i<0||i>=IDS.length)throw new IllegalArgumentException("Unknown monument");
        Map<Integer,Site> map;
        synchronized(CACHE){map=CACHE.computeIfAbsent(l,k->new ConcurrentHashMap<>());}
        return map.computeIfAbsent(i,k->choose(l,i));
    }
    static List<Site> nearby(ServerLevel l,int x,int z,int start,int end){
        var list=new ArrayList<Site>();
        for(int i=start;i<end;i++){
            if(Math.abs(x-gx(i))>230||Math.abs(z-gz(i))>230)continue;
            var s=site(l,i);
            if(Math.abs(x-s.x())<=s.rx()+24&&Math.abs(z-s.z())<=s.rz()+24)list.add(s);
        }
        return list;
    }
    public static void place(WorldGenRegion world){
        if(!here(world.getLevel()))return;
        OlympusTemples.place(world);PenglaiStructureWorld.place(world);FrontierMonuments.place(world);PenglaiDiscoveryWorld.place(world);
    }
    public static BlockPos landing(ServerLevel l,int i){
        var s=site(l,i);
        // The approach stays outside the build footprint. Load only the chosen column.
        int x=s.x(),z=s.z()+s.rz()+9;
        var pos=new BlockPos(x,s.y(),z);l.getChunkAt(pos);
        int y=l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        return new BlockPos(x,y,z);
    }
    @Override public void onInitialize(){
        OlympianStatues.register();
        CommandRegistrationCallback.EVENT.register((dispatcher,ctx,env)->{
            var root=Commands.literal("structures");
            root.then(Commands.literal("list").executes(c->{c.getSource().sendSuccess(()->Component.literal(String.join(", ",IDS)),false);return IDS.length;}));
            for(int j=0;j<IDS.length;j++){
                final int i=j;
                root.then(Commands.literal(IDS[i]).executes(c->{
                    var p=c.getSource().getPlayerOrException();var level=p.level().getServer().getLevel(Passage.LAND);
                    if(level==null){c.getSource().sendFailure(Component.literal("Exploration grounds unavailable"));return 0;}
                    return Passage.visit(p,landing(level,i));
                }));
            }
            root.then(Commands.literal("leave").executes(c->Passage.visit(c.getSource().getPlayerOrException(),null)));
            dispatcher.register(root);
        });
    }
}
