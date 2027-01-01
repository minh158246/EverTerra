package com.everterra.next.c9;

import com.everterra.next.boss.OlympusBosses;
import com.everterra.next.c9.mixin.*;
import com.everterra.next.mining.OlympianStatues;
import com.everterra.next.worldgen.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.Mth;
import static net.minecraft.world.level.block.Blocks.*;

/** Fresh-world-only relocations. Original attack logic, models, rituals and loot stay in Core/Mythology. */
public final class C9MythicLayout {
    public static final String FORMAT="mythicRealmLayoutV1";
    public static final int CHAOS_X=2600, CHAOS_Z=0, CHAOS_R=150;
    private static final int CORE=TreeScale.COURT;
    public record Site(String name,int realm,int x,int y,int z,int rx,int rz,int family,int kind,int variant){
        int brim(){return family==3?CHAOS_R:Math.max(rx,rz)+8;}
        boolean covers(int px,int pz){return family==3?Math.hypot(px-x,pz-z)<=CHAOS_R:
            Math.abs(px-x)<=rx+8&&Math.abs(pz-z)<=rz+8;}
    }
    // family: 0 Olympus temple, 1 Penglai sanctuary, 2 Frontier monument, 3 Chaos,
    // 4 mini court, 5 Penglai minor. Chronos is an Olympus temple (kind 6).
    public final boolean enabled;
    public final List<Site> sites;
    private final C9World w;
    public static int chaosFloor(int offset){int y=Math.max(14160,9*NineHeavens.STEP+191+offset+48);return y+112<=NineHeavens.MAX?y:Integer.MIN_VALUE;}
    public static boolean centralReserved(int realm,int x,int z,int pad){
        return realm==6&&(Math.abs(x+CORE)<=59+pad&&Math.abs(z)<=53+pad
            ||Math.abs(x)<=73+pad&&Math.abs(z+CORE)<=50+pad);
    }
    public C9MythicLayout(C9World world){
        w=world;enabled=w.state.get(FORMAT,0)==1;
        if(!enabled){sites=List.of();return;}
        var a=new ArrayList<Site>();
        a.add(new Site("poseidon",6,-CORE,w.floor(6),0,51,45,4,5,0));
        a.add(new Site("chronos",6,0,w.floor(6),-CORE,65,42,0,6,0));
        int chaosY=chaosFloor(w.layout.settings.c9_y_origin_offset());
        if(chaosY!=Integer.MIN_VALUE)a.add(new Site("chaos",9,CHAOS_X,chaosY,CHAOS_Z,75,50,3,5,0));
        String[] olympus={"pantheon","athena","poseidon_oracle","apollo","hera"};
        for(int i=0;i<olympus.length;i++)a.add(outer(olympus[i],6,i,5,0,i,i==0?57:i==2?53:39,i==0?114:i==2?106:24));
        String[] penglai={"penglai_palace","fangzhang_skywatch","yingzhou_moon_pavilion"};
        for(int i=0;i<penglai.length;i++)a.add(outer(penglai[i],5,i,8,1,i,22,22));
        for(int i=0;i<5;i++)a.add(outer("penglai_"+new String[]{"waygate","watchtower","way_shrine","hermitage","sunken_reliquary"}[i],5,3+i,8,5,i,13,13));
        int[] levels={1,1,1,1,1,1,2,2,2,9,2,0};
        int[] slot={0,1,2,3,4,5,0,1,2,0,3,0};
        int[] total={6,6,6,6,6,6,4,4,4,1,4,1};
        var zones=MythicFrontier.Zone.values();
        for(int i=0;i<zones.length;i++){
            a.add(outer(MythicFrontierWorld.structureId(zones[i]),levels[i],slot[i],total[i],2,i,13,13));
        }
        sites=List.copyOf(a);
    }
    private Site outer(String name,int realm,int slot,int total,int family,int kind,int rx,int rz){
        int radius=Math.max(2350,w.layout.settings.realmRadius()+700);
        double phase=((C9Land.hash(w.seed,realm,417)&65535)/65536.0)*Math.TAU;
        double angle=phase+Math.TAU*(slot+.23)/total;
        int gx=(int)Math.round(radius*Math.cos(angle)),gz=(int)Math.round(radius*Math.sin(angle));
        int x=gx,z=gz,h=0;double best=Double.POSITIVE_INFINITY;
        boolean underwater=family==5&&kind==4;
        // No chunk reads, deterministic noise sampling. Keep native sites far apart;
        // platforms blend to local terrain where available and float where the sky island breaks away.
        for(int dx:new int[]{0,-96,96,-192,192})for(int dz:new int[]{0,-96,96,-192,192}){
            int a=gx+dx,b=gz+dz,v=C9OuterTerrain.elevation(w.seed,w.layout.settings.realmRadius(),realm,a,b);
            if(v==C9Land.VOID)continue;
            int lo=v,hi=v;boolean all=true;
            for(int i:new int[]{-rx,rx})for(int j:new int[]{-rz,rz}){
                int q=C9OuterTerrain.elevation(w.seed,w.layout.settings.realmRadius(),realm,a+i,b+j);
                if(q==C9Land.VOID){all=false;break;}
                lo=Math.min(lo,q);hi=Math.max(hi,q);
            }
            if(!all)continue;
            double score=3*(hi-lo)+Math.hypot(dx,dz)*.018;
            if(realm==5)score+=underwater?Math.max(0,v+8)*8:Math.max(0,2-v)*8;
            if(score<best){best=score;x=a;z=b;h=v;}
        }
        if(realm==5)h=underwater?Math.min(-9,h):Math.max(3,h);
        if(realm==0)h=Math.max(4,h);
        h=Math.clamp(h,-52,83);
        return new Site(name,realm,x,w.floor(realm)+h,z,rx,rz,family,kind,Math.floorMod((int)(w.seed^kind),3));
    }
    public Site named(String name){for(var s:sites)if(s.name.equals(name))return s;return null;}
    public boolean conflicts(C9FrontierSites.Site q){
        if(q==null)return false;
        for(var s:sites)if(s.family!=3&&s.realm==q.id()&&Math.abs(q.x()-s.x)<s.rx+q.radius()+20&&Math.abs(q.z()-s.z)<s.rz+q.radius()+20)return true;
        return false;
    }
    public boolean reserved(int realm,int x,int z){for(var s:sites)if(s.family!=3&&s.realm==realm&&s.covers(x,z))return true;return false;}
    public List<Site> nearby(int x0,int z0){
        var near=new ArrayList<Site>();
        for(var s:sites){int r=s.brim();if(Math.abs(x0+8-s.x)<=r+12&&Math.abs(z0+8-s.z)<=r+12)near.add(s);}
        return near;
    }
    public BlockPos worldPos(Site s){return new BlockPos(w.tree.x()+s.x,s.y,w.tree.z()+s.z);}
    public OlympusRegion.Site temple(String name){
        var s=named(name);if(s==null)return null;
        var b=worldPos(s);return new OlympusRegion.Site(s.kind,b.getX(),b.getY(),b.getZ(),s.rx,s.rz,0);
    }
    public OlympusRegion.Site majorAt(BlockPos b,boolean chaos,boolean exact){
        var s=named(chaos?"chaos":"chronos");if(s==null)return null;
        var t=temple(s.name);
        int dx=b.getX()-t.x(),dz=b.getZ()-t.z(),dy=b.getY()-t.y();
        if(exact)return dx==0&&dz==0&&dy==1?t:null;
        if(chaos)return Math.abs(dx)<=90&&Math.abs(dz)<=64&&Math.abs(dy)<=55?t:null;
        return Math.abs(dx)<=66&&Math.abs(dz)<=43&&Math.abs(dy)<=8?t:null;
    }
    public boolean inChaos(double x,double y,double z){
        var s=named("chaos");
        return s!=null&&y>=s.y-26&&y<=NineHeavens.MAX&&Math.hypot(x-w.tree.x()-s.x,z-w.tree.z()-s.z)<CHAOS_R+18;
    }
    public BlockPos bossPos(String id){
        if(id.equals("zeus"))return w.node(6).offset(CORE,1,0);
        if(id.equals("hades"))return w.node(1).offset(CORE,1,0);
        var s=named(id);return s==null?null:worldPos(s).above();
    }
    public OlympianMiniBossSites.Site poseidon(){
        var s=named("poseidon");return s==null?null:new OlympianMiniBossSites.Site("poseidon",worldPos(s),47,35);
    }

    private record ColumnPart(int y,BlockState state){}
    private record ChestAt(int y,String key){}
    private static long column(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    private record TempleBlueprint(OlympusRegion.Site model,List<?> halls,List<OlympusTemples.Statue> statues,
                Map<Long,List<ColumnPart>> statueParts,Map<Long,List<ChestAt>> chests){}
    private final Map<String,TempleBlueprint> temples=new java.util.concurrent.ConcurrentHashMap<>();
    private TempleBlueprint blueprint(Site s){
        return temples.computeIfAbsent(s.name,key->{
            var model=new OlympusRegion.Site(s.kind,0,0,0,s.rx,s.rz,0);
            var halls=C9TempleAccess.plans(model);
            var statues=OlympusTemples.statues(model);
            Map<Long,List<ColumnPart>> parts=new HashMap<>();
            for(var st:statues){
                var block=OlympianStatues.block(st.god());
                var anchor=new BlockPos(st.x(),st.y(),st.z());
                for(int part:((C9StatueParts)(Object)block).c9$parts()){
                    var pos=OlympianStatues.partPosition(anchor,part,st.facing(),st.god());
                    parts.computeIfAbsent(column(pos.getX(),pos.getZ()),k->new ArrayList<>()).add(new ColumnPart(pos.getY(),OlympianStatues.partState(st.god(),part,st.facing())));
                }
            }
            Map<Long,List<ChestAt>> chests=new HashMap<>();
            var pos=OlympusTemples.chestPositions(model);var loot=OlympusTemples.chestLoot(model);
            for(int i=0;i<pos.size();i++){var p=pos.get(i);chests.computeIfAbsent(column(p.getX(),p.getZ()),k->new ArrayList<>()).add(new ChestAt(p.getY(),loot.get(i)));}
            return new TempleBlueprint(model,halls,statues,parts,chests);
        });
    }
    private void loot(C9Terrain.Writer out,Site s,int x,int yy,int z,String path){
        var pos=new BlockPos(w.tree.x()+x,yy,w.tree.z()+z);
        if(out.c.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest){
            chest.setLootTable(PenglaiLoot.key(path));chest.setLootTableSeed(w.seed^Mth.getSeed(pos.getX(),pos.getY(),pos.getZ())^path.hashCode());chest.setChanged();
        }
    }
    private void templeColumn(C9Terrain.Writer out,Site s,int x,int z,int dx,int dz){
        if(Math.abs(dx)>s.rx||Math.abs(dz)>s.rz)return;
        var t=blueprint(s);
        boolean major=s.kind>=5,arena=major&&OlympusTemples.bossArenaInterior(s.kind,dx,dz);
        int top=s.kind==5?55:s.kind==6?51:44;
        var chests=t.chests.getOrDefault(column(dx,dz),List.of());
        for(int dy=0;dy<=top;dy++){
            // Preserve the original clear duel space, only ritual floor/altar and votives inside.
            if(arena&&dy>1)continue;
            BlockState b=C9TempleAccess.block(t.model,t.halls,dx,dy,dz);
            if(!arena)for(var st:t.statues){
                int sx=Math.abs(dx-st.x()),sz=Math.abs(dz-st.z());
                boolean monument=st.god()==OlympianStatues.God.HADES||st.god()==OlympianStatues.God.CHRONOS,cosmic=st.god()==OlympianStatues.God.CHAOS;
                int px=monument?6:cosmic?4:2,pz=monument||cosmic?3:2,stanchion=monument?6:cosmic?4:3;
                if(dy==st.y()-1&&sx<=px&&sz<=pz)b=(sx==px&&sz==pz?SEA_LANTERN:s.kind==5?OBSIDIAN:s.kind==6?TUFF:CHISELED_QUARTZ_BLOCK).defaultBlockState();
                if(dy>=st.y()&&dy<=st.y()+4){boolean side=st.facing().getAxis()==Direction.Axis.Z?sx==stanchion&&sz==0:sz==stanchion&&sx==0;
                    if(side)b=(dy==st.y()+3?SEA_LANTERN:dy==st.y()+4?net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse("minecraft:yellow_terracotta")):s.kind>=5?DEEPSLATE_BRICKS:CHISELED_QUARTZ_BLOCK).defaultBlockState();}
            }
            String table=null;
            for(var chest:chests){if(chest.y==dy){b=CHEST.defaultBlockState();table=chest.key;}else if(dy<chest.y&&(b==null||dy==chest.y-1))b=(major?DEEPSLATE_BRICKS:SMOOTH_QUARTZ).defaultBlockState();else if(dy==chest.y+1)b=AIR.defaultBlockState();}
            if(major){var ritual=OlympusBosses.altarAt(s.kind,dx,dy,dz);if(ritual!=null)b=ritual;}
            if(arena&&dy==1&&OlympusBosses.altarAt(s.kind,dx,dy,dz)==null)continue;
            if(b!=null){out.set(x,s.y+dy,z,b);if(table!=null&&b.is(CHEST))loot(out,s,x,s.y+dy,z,table);}
        }
        for(var p:t.statueParts.getOrDefault(column(dx,dz),List.of()))out.set(x,s.y+p.y,z,p.state);
    }
    void draw(C9Terrain.Writer out,List<Site> near,int x,int z){
        for(var s:near){
            if(!s.covers(x,z))continue;
            int dx=x-s.x,dz=z-s.z;
            int edge=Math.max(Math.abs(dx)-s.rx,Math.abs(dz)-s.rz);
            int floor=s.y;
            if(s.family==3){
                // Massive obsidian platform around the actual original Sanctum, with sculpted underside.
                double r=Math.hypot(dx,dz);
                int base=floor-4-(int)(22*Math.sqrt(Math.max(0,1-r*r/(CHAOS_R*CHAOS_R))));
                out.span(x,base,floor-1,z,(C9Land.hash(w.seed,x,z)&7)==0?CRYING_OBSIDIAN:OBSIDIAN);
                out.set(x,floor,z,r>CHAOS_R-3?CRYING_OBSIDIAN:POLISHED_BLACKSTONE_BRICKS);
                if(dx==0&&dz==72)out.set(x,floor,z,C9.HEART);
                else if(Math.abs(dx)<=2&&Math.abs(dz-72)<=2)out.set(x,floor,z,C9.APERTURE);
                if(r>CHAOS_R-3&&r<CHAOS_R-1)out.set(x,floor+1,z,C9.SEAL);
                if(edge<=0){
                    out.span(x,floor+1,floor+58,z,AIR);
                    templeColumn(out,s,x,z,dx,dz);
                }
                continue;
            }
            // The old central courts and new outer structure terraces own just their reserved columns.
            if(edge>0&&edge>=8)continue;
            boolean wet=s.realm==5&&(s.family==5&&s.kind==4);
            int depth=edge>0?Math.max(2,12-edge):18;
            int y=floor;
            if(edge>0&&s.family!=4&&!(s.family==0&&s.kind==6)){
                int terrain=C9OuterTerrain.elevation(w.seed,w.layout.settings.realmRadius(),s.realm,x,z);
                if(terrain!=C9Land.VOID)y=(int)Math.round(floor+(w.floor(s.realm)+terrain-floor)*C9Land.smooth(edge/8.0));
            }
            var band=w.layout.layer(s.realm);y=Math.clamp(y,band.lowerBoundaryY()+30,band.upperBoundaryY()-60);
            out.set(x,band.lowerBoundaryY(),z,C9.SEAL);
            Block rock=C9Materials.STRATA[s.realm];
            out.span(x,y-depth,y-1,z,rock);
            out.set(x,y,z,wet?PRISMARINE:C9Materials.GROUND[s.realm]);
            if(edge>0)continue;
            int clearance=s.family==0?56:s.family==4?52:s.family==1?46:s.family==5?17:14;
            out.span(x,floor+1,floor+clearance,z,AIR);
            if(s.family==0){templeColumn(out,s,x,z,dx,dz);continue;}
            if(s.family==4){
                for(int dy=0;dy<=52;dy++){var b=C9Courts.at(5,dx,dy,dz);if(b!=null)out.set(x,floor+dy,z,b);}
                continue;
            }
            if(wet&&floor<w.floor(5))out.span(x,floor+1,Math.min(floor+8,w.floor(5)),z,WATER);
            for(int dy=0;dy<=clearance;dy++){
                BlockState b=s.family==1?C9PenglaiBlueprint.at(s.kind,dx,dy,dz):
                    s.family==5?C9PenglaiDiscoveryBlueprint.at(s.kind,s.variant,dx,dy,dz):
                    C9MonumentAccess.block(new MythicFrontierWorld.Site(MythicFrontier.Zone.values()[s.kind],0,0,0,13),dx,dy,dz);
                if(b==null)continue;out.set(x,floor+dy,z,b);
                if(b.is(CHEST))loot(out,s,x,floor+dy,z,s.name);
            }
        }
    }
}

