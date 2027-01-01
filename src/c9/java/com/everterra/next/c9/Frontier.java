package com.everterra.next.c9;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.block.state.BlockState;
import com.everterra.next.mining.StormveinWorld;
import static net.minecraft.world.level.block.Blocks.*;
import java.util.*;

/** Lazy outer realm generation, integrated into C9. Main server thread only. No forced chunk tickets. */
public final class Frontier {
    private static final AttachmentType<Integer> MASK=AttachmentRegistry.createPersistent(
        Identifier.parse("everterra_c9_frontier:generated_v1"),Codec.INT);
    private static final String KEY="outerRealmsV1";
    private static final int RANGE=3;
    private static boolean fresh;
    private static ServerLevel active;
    private static C9World world;
    private static int occupied;
    private static long nextGenerationTick;
    private static final List<Holder<Biome>> biomes=new ArrayList<>();
    private record SiteKey(int id,int gx,int gz){}
    private static final Map<SiteKey,Optional<C9FrontierSites.Site>> plans=new LinkedHashMap<>(256,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<SiteKey,Optional<C9FrontierSites.Site>> e){return size()>2048;}
    };
    public static int built;
    public static long writes,work;
    static void register(){
        ServerTickEvents.START_LEVEL_TICK.register(Frontier::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s->reset());
    }
    static void reset(){
        active=null;world=null;occupied=0;nextGenerationTick=0;fresh=false;biomes.clear();plans.clear();built=0;writes=work=0;
    }
    static void open(ServerLevel l,C9World w,boolean newWorld){
        reset();
        fresh=newWorld;
        if(fresh)w.state.put(KEY,1);
        if(w.state.get(KEY,0)!=1){
            System.out.println("C9 FRONTIER inactive for pre-existing world");
            return;
        }
        active=l;world=w;
        for(int i=0;i<=9;i++){
            var key=ResourceKey.create(Registries.BIOME,Identifier.parse(w.layout.layer(i).rule().biomeSet()));
            biomes.add(l.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key));
        }
        System.out.println("C9 FRONTIER active fresh="+fresh);
    }
    public static boolean enabled(C9World w){return w!=null&&world==w&&active!=null;}
    public static boolean asleep(ServerLevel l,int y){
        if(l!=active||y<world.layout.layer(1).lowerBoundaryY())return false;
        int id=world.layout.realm(y);
        return id>0&&(occupied&(1<<id))==0;
    }
    public static int mask(LevelChunk chunk){return chunk.getAttachedOrElse(MASK,0);}
    static void tick(ServerLevel l){
        if(l!=active)return;
        occupied=0;
        var people=l.players();
        for(var p:people)if(p.isAlive()&&!p.isRemoved()){
            int id=world.layout.realm(p.getBlockY());
            if(id>0)occupied|=1<<id;
        }
        if(occupied==0)return;
        long t=l.getGameTime();
        boolean spent=false;
        for(int n=0;n<people.size();n++){
            var p=people.get(Math.floorMod(t+n,people.size()));
            if(!p.isAlive()||p.isRemoved())continue;
            int id=world.layout.realm(p.getBlockY());
            if(id<=0)continue;
            long dist=world.tree.squared(p.getBlockX(),p.getBlockZ());
            if(dist>4608L*4608&&t%20==0)C9View.send(world,p,0);
            int inner=(int)(world.layout.settings.realmRadius()*.85)-(RANGE+2)*16;
            if(!spent&&t>=nextGenerationTick&&dist>(long)inner*inner){
                long before=work;
                spent=near(l,id,p.getBlockX()>>4,p.getBlockZ()>>4);
                if(spent){
                    // Limit average asynchronous-looking exploration pressure on the server
                    // without partial chunk writes (which would regenerate mined air on reload).
                    long ns=work-before;
                    nextGenerationTick=t+Math.clamp((ns+19_999_999L)/20_000_000L,1,4);
                }
            }
            if(!p.isSpectator()&&!C9RealmCycle.active(world.layout.settings.realmRadius(),id,dist))
                C9Environment.apply(l,world,p,id,t);
        }
    }
    // Visit only loaded columns. A shared one-column budget bounds work across players.
    static boolean near(ServerLevel l,int id,int cx,int cz){
        int limit=Math.min(RANGE,l.getServer().getPlayerList().getViewDistance());
        for(int r=0;r<=limit;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            var chunk=l.getChunkSource().getChunkNow(cx+x,cz+z);
            if(chunk!=null&&ensure(l,chunk,id))return true;
        }
        return false;
    }
    public static C9FrontierSites.Site siteAt(int id,int x,int z){
        if(world==null)return null;
        int gx=Math.floorDiv(x,C9FrontierSites.GRID),gz=Math.floorDiv(z,C9FrontierSites.GRID);
        return plans.computeIfAbsent(new SiteKey(id,gx,gz),k->{
            var candidate=C9FrontierSites.plan(world.seed,world.layout.settings.realmRadius(),id,gx,gz);
            return Optional.ofNullable(C9ExpeditionSupport.conflicts(world,candidate)||world.mythic.conflicts(candidate)?null:candidate);
        }).orElse(null);
    }
    public static C9FrontierSites.Site findSite(C9World w,int id,int x,int z){
        if(!enabled(w)||id<1||id>9)return null;
        int radius=w.layout.settings.realmRadius();
        if(Math.hypot(x,z)<radius+130){x=radius+320;z=0;}
        int gx=Math.floorDiv(x,C9FrontierSites.GRID),gz=Math.floorDiv(z,C9FrontierSites.GRID);
        for(int ring=0;ring<=4;ring++){
            C9FrontierSites.Site best=null;long distance=Long.MAX_VALUE;
            for(int dx=-ring;dx<=ring;dx++)for(int dz=-ring;dz<=ring;dz++){
                if(Math.max(Math.abs(dx),Math.abs(dz))!=ring)continue;
                var site=siteAt(id,(gx+dx)*C9FrontierSites.GRID,(gz+dz)*C9FrontierSites.GRID);
                if(site==null)continue;
                long a=(long)x-site.x(),b=(long)z-site.z(),d=a*a+b*b;
                if(d<distance){distance=d;best=site;}
            }
            if(best!=null)return best;
        }
        return null;
    }
    private static int naturalHeight(C9World w,int id,int x,int z,C9FrontierSites.Site site){
        int radius=w.layout.settings.realmRadius();
        int h=C9OuterTerrain.elevation(w.seed,radius,id,x,z);
        if(!w.realmBearer)return h;
        int raised=RealmBearer.height(w.seed,id,x,z,radius,h);
        if(site==null||h==raised)return raised;
        double fade=C9Land.smooth((site.distance(x,z)-site.radius()-5)/30.);
        if(h==C9Land.VOID)return fade<.8?h:raised;
        return (int)Math.round(h+(raised-h)*fade);
    }
    public static int relativeHeight(C9World w,int id,int x,int z){
        var site=siteAt(id,x,z);
        return C9FrontierSites.terrace(site,x,z,naturalHeight(w,id,x,z,site));
    }
    // Natural realm mechanics are allowed on generated outer terrain, never the void
    // or protected compound terraces. This is just a loaded-chunk lookup.
    static boolean naturalGround(C9World w,ServerLevel l,int id,BlockPos p){
        if(!enabled(w)||id<1||id>9)return false;
        var chunk=l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        if(chunk==null||(mask(chunk)&(1<<id))==0)return false;
        int x=p.getX()-w.tree.x(),z=p.getZ()-w.tree.z();
        var site=siteAt(id,x,z);
        if(site!=null&&site.distance(x,z)<=site.radius()+6)return false;
        int h=relativeHeight(w,id,x,z);
        if(h==C9Land.VOID)return false;
        int delta=p.getY()-w.floor(id);
        return id==5?delta>=h-5&&delta<=Math.max(h,0)+12:Math.abs(delta-h)<=16;
    }
    static boolean ensure(ServerLevel l,LevelChunk c,int id){
        if(l!=active||id<1||id>9||c.getLevel()!=l||!l.getServer().isSameThread())return false;
        int mask=mask(c);
        if((mask&(1<<id))!=0)return false;
        int ax=c.getPos().getMinBlockX(),az=c.getPos().getMinBlockZ();
        int x0=ax-world.tree.x(),z0=az-world.tree.z(),radius=world.layout.settings.realmRadius();
        if(Math.hypot(x0+8,z0+8)<radius*.85-12)return false;
        long start=System.nanoTime();
        long seed=world.seed+id*1999L;
        int y=world.floor(id);
        var biome=biomes.get(id);
        var band=world.layout.layer(id);
        var out=new Painter(l,c,band.lowerBoundaryY(),band.upperBoundaryY());
        var veins=C9Progression.plan(world.seed,id,x0,z0);
        var host=BuiltInRegistries.BLOCK.getValue(Identifier.parse(band.rule().rock()));
        if(host==null||host==AIR)host=C9Materials.STRATA[id];
        for(int i=0;i<16;i++)for(int j=0;j<16;j++){
            int x=x0+i,z=z0+j;
            if(Math.hypot(x,z)<=radius*(.92+.07*C9Land.noise(seed,x,z,120))||world.mythic.reserved(id,x,z))continue;
            var site=siteAt(id,x,z);
            int natural=naturalHeight(world,id,x,z,site);
            int h=C9FrontierSites.terrace(site,x,z,natural);
            if(h==C9Land.VOID)continue;
            int top=y+h;
            double fine=C9Land.noise(seed+1,x,z,28);
            double g=1-Math.abs(C9Land.noise(seed+76,x+fine*17,z,82)),ridge=g*g*g;
            int depth=C9OuterTerrain.depth(id,ridge,fine);
            int base=Math.max(band.lowerBoundaryY()+2,top-depth);
            out.begin(x,z,ax+i,az+j);
            out.protectedTop=C9ExpeditionSupport.protectedTop(world,id,x,z);
            out.set(x,band.lowerBoundaryY(),z,C9.SEAL);
            if(world.realmBearer){
                int keel=y+RealmBearer.underbelly(world.seed,id,x,z,base-y);
                if(keel<base){
                    // A sparse stone vault tied into the upper crust by ribs.
                    out.span(x,keel,Math.min(base-1,keel+3),z,host);
                    if(Math.abs(C9Land.noise(seed+113,x,z,48))<.045)out.span(x,keel,base-1,z,C9.BARK);
                }
            }
            var floor=C9Landscape.surface(id,h,fine,ridge,C9Materials.GROUND[id]);
            out.set(x,top,z,floor);
            out.span(x,base,top-3,z,host);
            out.span(x,top-2,top-1,z,C9Materials.STRATA[id]);
            boolean builtSite=site!=null&&site.contains(x,z);
            if(builtSite){
                C9FrontierArchitecture.draw(out,site,x,top,z,floor);
            }else{
                minerals(out,veins,x,z,base,top);
                if(id==5&&h<0){
                    out.span(x,top+1,y,z,WATER);
                    if(world.expeditions.length!=0&&C9GroundCover.selected(world,id,x,z,true)
                        &&out.canAddGroundCover(top,floor,true))C9GroundCover.water(out,world,id,x,top,z);
                }else if(site==null||site.distance(x,z)>site.radius()+4){
                    C9Landscape.grow(out,world,id,x,top,z,true);
                    if(world.expeditions.length!=0&&C9GroundCover.selected(world,id,x,z,false)
                        &&out.canAddGroundCover(top,floor,false))C9GroundCover.dry(out,world,id,x,top,z,floor);
                }
            }
            out.commit();
        }
        int first=c.getSectionIndex(band.lowerBoundaryY());
        var section=c.getSection(first);
        section.fillBiomesFromNoise((x,k,z)->biome,ax>>2,band.lowerBoundaryY()>>2,az>>2);
        for(int i=first+1;i<=c.getSectionIndex(band.upperBoundaryY());i++)
            ((com.everterra.next.c9.mixin.C9BiomeSection)(Object)c.getSection(i)).c9$setBiomes(section.getBiomes().copy());
        c.setAttached(MASK,mask|(1<<id));
        c.markUnsaved();
        if(!l.getChunkSource().chunkMap.getPlayers(c.getPos(),false).isEmpty())
            l.getChunkSource().chunkMap.resendBiomesForChunks(List.of(c));
        work+=System.nanoTime()-start;built++;
        return true;
    }
    private static void minerals(Painter out,List<C9Progression.Vein> veins,int x,int z,int base,int top){
        for(var q:veins){
            int dx=x-q.x(),dz=z-q.z(),r=q.radius();
            if(dx*dx+dz*dz>r*r)continue;
            int at=top-q.depth()+(dx==0&&dz==0?0:dx+dz>0?1:-1);
            if(at<base+2||at>top-4)continue;
            var b=C9Progression.block(q.id());
            if(b==null||b==AIR)continue;
            var state=b.defaultBlockState();
            if(b==StormveinWorld.ORE)state=state.setValue(StormveinWorld.NATURAL,true);
            out.set(x,at,z,state);
            if(r>=2&&dx*dx+dz*dz<=1&&at-1>=base+2)out.set(x,at-1,z,state);
        }
    }
    // Stage the final state of a single column before touching the live chunk.
    // This permits native templates to overwrite their own temporary planning
    // states but never overwrites any pre-existing non-air world block.
    private static final class Painter implements C9ColumnSink {
        final ServerLevel level;final LevelChunk chunk;final int lower,upper;final boolean tracked;
        final BlockState[] states;
        int x,z,lx,lz,lo,hi,protectedTop=Integer.MIN_VALUE;
        Painter(ServerLevel level,LevelChunk chunk,int lower,int upper){
            this.level=level;this.chunk=chunk;this.lower=lower;this.upper=upper;
            states=new BlockState[upper-lower+1];
            tracked=!level.getChunkSource().chunkMap.getPlayers(chunk.getPos(),false).isEmpty();
        }
        void begin(int lx,int lz,int x,int z){
            this.lx=lx;this.lz=lz;this.x=x;this.z=z;lo=states.length;hi=-1;
        }
        @Override public void set(int x,int y,int z,BlockState state){
            if(x!=lx||z!=lz)throw new IllegalArgumentException("Frontier neighbor write");
            if(y<lower||y>upper)return;
            int i=y-lower;states[i]=state;lo=Math.min(lo,i);hi=Math.max(hi,i);
        }
        boolean canAddGroundCover(int y,Block expected,boolean water){
            if(y<lower||y+1>upper)return false;
            if(protectedTop!=Integer.MIN_VALUE&&y>=protectedTop-20&&y<=protectedTop+24)return false;
            // Existing player/branch blocks must not be replaced by staged cover.
            if(!chunk.getBlockState(new BlockPos(x,y,z)).isAir()||!chunk.getBlockState(new BlockPos(x,y+1,z)).isAir())return false;
            var base=states[y-lower];var above=states[y+1-lower];
            return base!=null&&base.is(expected)&&(water?above!=null&&above.getFluidState().is(net.minecraft.tags.FluidTags.WATER):above==null||above.isAir());
        }
        void commit(){
            var pos=new BlockPos.MutableBlockPos();
            for(int i=lo;i<=hi;i++){
                var state=states[i];states[i]=null;
                if(state==null||state.isAir())continue;
                if(protectedTop!=Integer.MIN_VALUE&&lower+i>=protectedTop-20&&lower+i<=protectedTop+24)continue;
                pos.set(x,lower+i,z);
                if(!chunk.getBlockState(pos).isAir())continue;
                chunk.setBlockState(pos.immutable(),state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS);
                if(tracked)level.getChunkSource().blockChanged(pos);
                writes++;
            }
        }
    }
}
