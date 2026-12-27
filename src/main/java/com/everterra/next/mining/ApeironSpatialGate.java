package com.everterra.next.mining;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.QuartPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;


import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** The thirteenth Apeiron ability. A deliberate spatial opening, not an attack,
 * dimension changer for other entities, a vanilla portal, or a cooldown timer. */
public final class ApeironSpatialGate {
    public static final int OPEN_TICKS=12, LIFETIME=200, CLOSE_TICKS=18, ARRIVAL_TICKS=30, TRANSIT_TICKS=22;
    public static final double MIN_RANGE=10, MAX_RANGE=48;
    private static final Map<ServerPlayer,Gate> ACTIVE=new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> PACKET_TICK=new WeakHashMap<>();
    private static final Map<ServerPlayer,Arrival> ARRIVALS=new WeakHashMap<>();
    private static int serial;
    private static final AttachmentType<Map<String,GlobalPos>> ANCHORS=AttachmentRegistry.createPersistent(
            id("apeiron_realm_anchors"),Codec.unboundedMap(Codec.STRING,GlobalPos.CODEC));
    private record Gate(int serial,GlobalPos entrance,GlobalPos exit,GlobalPos origin,Vec3 normal,long born,boolean realm){}
    private record Arrival(int serial,GlobalPos foot,Vec3 normal,long born,boolean realm){}
    private ApeironSpatialGate(){}
    private static Identifier id(String path){return Identifier.fromNamespaceAndPath("everterra_next",path);}

    /** Client sends only a server-registered dimension id (empty = aimed same-world gate).
     * All positions, collision and distance come from the authoritative server. */
    public record Input(String dimension) implements CustomPacketPayload {
        public static final Type<Input> TYPE=new Type<>(id("apeiron_gate_input"));
        public static final StreamCodec<FriendlyByteBuf,Input> CODEC=new StreamCodec<>(){
            public Input decode(FriendlyByteBuf b){return new Input(b.readUtf(128));}
            public void encode(FriendlyByteBuf b,Input p){b.writeUtf(p.dimension,128);}
        };
        public Type<Input> type(){return TYPE;}
    }
    /** Paired, world-oriented rift visual; updates preserve the original opening age. */
    public record Visual(String dimension,String target,int owner,int serial,int side,boolean realm,boolean closing,
                         int age,int duration,Vec3 foot,Vec3 normal) implements CustomPacketPayload {
        public static final Type<Visual> TYPE=new Type<>(id("apeiron_gate_visual"));
        public static final StreamCodec<FriendlyByteBuf,Visual> CODEC=new StreamCodec<>(){
            public Visual decode(FriendlyByteBuf b){return new Visual(b.readUtf(128),b.readUtf(128),b.readVarInt(),b.readVarInt(),
                    b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readVarInt(),b.readVarInt(),vec(b),vec(b));}
            public void encode(FriendlyByteBuf b,Visual p){b.writeUtf(p.dimension,128);b.writeUtf(p.target,128);b.writeVarInt(p.owner);b.writeVarInt(p.serial);
                b.writeVarInt(p.side);b.writeBoolean(p.realm);b.writeBoolean(p.closing);b.writeVarInt(p.age);b.writeVarInt(p.duration);
                vec(b,p.foot);vec(b,p.normal);}
        };
        public Type<Visual> type(){return TYPE;}
        public boolean valid(){return dimension!=null&&dimension.length()<=128&&target!=null&&target.length()<=128&&side>=0&&side<=1&&age>=0&&age<=duration
                &&(closing?(duration==CLOSE_TICKS||duration==ARRIVAL_TICKS):duration==LIFETIME)&&finite(foot)&&finite(normal)&&normal.lengthSqr()>.25&&normal.lengthSqr()<2;}
    }
    /** Visual-only, server-confirmed same-world passage. Never accepted from a client. */
    public record Transit(String dimension,int serial,Vec3 from,Vec3 to,Vec3 normal) implements CustomPacketPayload {
        public static final Type<Transit> TYPE=new Type<>(id("apeiron_gate_transit"));
        public static final StreamCodec<FriendlyByteBuf,Transit> CODEC=new StreamCodec<>(){
            public Transit decode(FriendlyByteBuf b){return new Transit(b.readUtf(128),b.readVarInt(),vec(b),vec(b),vec(b));}
            public void encode(FriendlyByteBuf b,Transit p){b.writeUtf(p.dimension,128);b.writeVarInt(p.serial);vec(b,p.from);vec(b,p.to);vec(b,p.normal);}
        };
        public Type<Transit> type(){return TYPE;}
        public boolean valid(){return dimension!=null&&dimension.length()<=128&&finite(from)&&finite(to)&&finite(normal)
                &&normal.lengthSqr()>.25&&normal.lengthSqr()<2&&from.distanceToSqr(to)>=MIN_RANGE*MIN_RANGE&&from.distanceToSqr(to)<=MAX_RANGE*MAX_RANGE;}
    }
    private static Vec3 vec(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void vec(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    public static void register(){
        ApeironGateSounds.register();
        PayloadTypeRegistry.serverboundPlay().register(Input.TYPE,Input.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Visual.TYPE,Visual.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Transit.TYPE,Transit.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Input.TYPE,(msg,ctx)->open(ctx.player(),msg.dimension));
        ServerTickEvents.END_SERVER_TICK.register(ApeironSpatialGate::tick);
    }
    // Audit introspection; no debug-spawn or gameplay bypass.
    public static Optional<GlobalPos> pendingEntrance(ServerPlayer p){return Optional.ofNullable(ACTIVE.get(p)).map(Gate::entrance);}
    public static Optional<GlobalPos> pendingDestination(ServerPlayer p){return Optional.ofNullable(ACTIVE.get(p)).map(Gate::exit);}
    public static int openAge(ServerPlayer p){Gate g=ACTIVE.get(p);return g==null?-1:(int)Math.max(0,now(p.level().getServer())-g.born);}
    private static boolean held(ServerPlayer p){return p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!p.isPassenger()
            &&!p.isChangingDimension()&&OlympianWeapons.kind(p.getMainHandItem())==1;}
    private static long now(MinecraftServer server){return server.overworld().getGameTime();}
    public static boolean open(ServerPlayer p,String requested){
        if(!held(p)||requested==null||requested.length()>128)return false;
        ServerLevel from=p.level();MinecraftServer server=from.getServer();long t=now(server);
        // Same tick network duplicate suppression only; successive ticks are always
        // eligible, including while a previous gate is open. No charge or durability.
        if(Objects.equals(PACKET_TICK.get(p),t))return false;
        PACKET_TICK.put(p,t);
        Vec3 normal=normal(p),eye=p.getEyePosition();
        BlockPos entry=nearEntrance(from,p,normal);
        if(entry==null)return fail(p,"Spatial Gate needs clear ground in front of you.");
        boolean realm=!requested.isEmpty();
        ServerLevel to=from;BlockPos landing;
        if(realm){
            to=null;for(ServerLevel candidate:server.getAllLevels())if(candidate.dimension().identifier().toString().equals(requested)){to=candidate;break;}
            if(to==null||to==from)return fail(p,"Choose a different available realm.");
            landing=realmLanding(from,to,p);
        }else landing=nearLanding(from,p,entry,eye);
        if(landing==null)return fail(p,realm?"No safe landing in that realm. Try another realm or location.":"Aim at a safe landing 10–48 blocks away.");
        Gate old=ACTIVE.remove(p);if(old!=null)close(server,p,old);
        Gate gate=new Gate(++serial,global(from,entry),global(to,landing),global(from,p.blockPosition()),normal,t,realm);
        ACTIVE.put(p,gate);publish(server,p,gate,false,0);
        OlympianCastPosePayload.send(p,1,12,20,10);
        ApeironGateSounds.opening(from,entry,realm,to.dimension());
        p.sendOverlayMessage(Component.literal(realm?"Realm Gate — step through once open.":"Spatial Gate — step through once open."));
        return true;
    }

    private static BlockPos nearEntrance(ServerLevel l,ServerPlayer p,Vec3 n){
        for(double d:new double[]{2.8,2.2,1.7}){
            BlockPos b=BlockPos.containing(p.position().add(n.scale(d)));
            for(int dy:new int[]{0,1,-1}){
                BlockPos q=b.offset(0,dy,0);
                if(Vec3.atBottomCenterOf(q).distanceToSqr(p.position())<1.7*1.7||!safe(l,p,q))continue;
                if(l.clip(new ClipContext(p.getEyePosition(),Vec3.atBottomCenterOf(q).add(0,1.3,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS)return q;
            }
        }return null;
    }
    private static BlockPos nearLanding(ServerLevel l,ServerPlayer p,BlockPos entry,Vec3 eye){
        Vec3 look=p.getLookAngle();if(!finite(look)||look.lengthSqr()<.5)return null;
        double available=42;for(double d=2;d<=42;d+=2){BlockPos q=BlockPos.containing(eye.add(look.scale(d)));if(l.getChunkSource().getChunkNow(q.getX()>>4,q.getZ()>>4)==null){available=d-2;break;}}if(available<MIN_RANGE)return null; Vec3 aim=eye.add(look.scale(available));var hit=l.clip(new ClipContext(eye,aim,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if(hit.getType()!=HitResult.Type.MISS)aim=hit.getLocation().subtract(look.scale(.65));
        double distance=eye.distanceTo(aim);
        for(double d=distance;d>=MIN_RANGE;d-=1.25){
            Vec3 a=eye.add(look.scale(d));BlockPos center=BlockPos.containing(a);
            for(int dy=0;dy<=14;dy++)for(int sign:new int[]{-1,1}){
                if(dy==0&&sign==1)continue;BlockPos q=center.offset(0,dy*sign,0);
                if(!nearRange(p.position(),Vec3.atBottomCenterOf(entry),Vec3.atBottomCenterOf(q)))continue;
                if(safe(l,p,q))return q;
            }
        }
        return null;
    }
    // Extra entry margin guarantees >=10 blocks at actual crossing, not merely
    // from the casting player's original location.
    static boolean nearRange(Vec3 cast,Vec3 entrance,Vec3 exit){
        return cast.distanceToSqr(exit)>=MIN_RANGE*MIN_RANGE&&cast.distanceToSqr(exit)<=MAX_RANGE*MAX_RANGE
                &&entrance.distanceToSqr(exit)>=(MIN_RANGE+1.1)*(MIN_RANGE+1.1);
    }

    private static BlockPos realmLanding(ServerLevel from,ServerLevel to,ServerPlayer p){
        Map<String,GlobalPos> anchors=p.getAttachedOrElse(ANCHORS,Map.of());
        GlobalPos old=anchors.get(to.dimension().identifier().toString());
        // Every opening into the End or Nether draws new biome/place RNG.
        // Retain only the previous landing as an exact-location exclusion;
        // Overworld and other realm anchors remain reliable return points.
        BlockPos avoid=old==null?null:old.pos();
        if(to.dimension().equals(Level.END))return randomEndLanding(to,p,avoid);
        if(to.dimension().equals(Level.NETHER))return randomNetherLanding(from,to,p,avoid);
        BlockPos at;
        if(old!=null&&old.dimension().equals(to.dimension()))at=old.pos();
        else{
            var spawn=to.getWorldBorderAdjustedRespawnData(to.getRespawnData());
            at=spawn.pos();
        }
        if(!load(to,at))return null;
        if(safe(to,p,at)&&realmSite(to,at))return at;
        return searchRealmChunk(to,p,at,null,null);
    }
    /** Draw a random order of all five vanilla End biomes on every
     * arrival, then inspect only a bounded number of genuine terrain candidates.
     * A biome is eligible only when the actual generated chunk provides a safe
     * surface. Resolver/base-height queries do not request chunks. */
    private static BlockPos randomEndLanding(ServerLevel to,ServerPlayer p,BlockPos avoid){
        var choices=new ArrayList<>(List.of(Biomes.THE_END,Biomes.END_HIGHLANDS,Biomes.END_MIDLANDS,
                Biomes.END_BARRENS,Biomes.SMALL_END_ISLANDS));
        Random rng=new Random(p.getRandom().nextLong());Collections.shuffle(choices,rng);
        int loadedCandidates=0;
        for(ResourceKey<Biome> type:choices){
            BlockPos at=findEndCandidate(to,type,rng);
            if(at==null)continue;
            // Exactly one chunk per candidate; cap explicit full chunk requests
            // to three per cast. Vanilla may load the usual generation halo.
            if(loadedCandidates++>=3)break;
            if(!load(to,at))continue;
            BlockPos landing=searchRealmChunk(to,p,at,type,avoid);
            if(landing!=null)return landing;
        }
        return null;
    }
    private static BlockPos findEndCandidate(ServerLevel l,ResourceKey<Biome> type,Random rng){
        var chunks=l.getChunkSource();var generator=chunks.getGenerator();var state=chunks.randomState();
        var resolver=generator.getBiomeSource().createCachingResolver(state);
        boolean central=type.equals(Biomes.THE_END),small=type.equals(Biomes.SMALL_END_ISLANDS);
        int heightProbes=0;
        // Center only 23..34 blocks from origin: away from the reserved fountain
        // and the obsidian pillar ring, yet still within the central biome.
        int rings=central?2:13,samples=central?16:32;
        for(int ring=0;ring<rings;ring++){
            double radius=central?24+ring*7:1088+ring*256;
            double phase=rng.nextDouble()*Math.PI*2;
            for(int i=0;i<samples;i++){
                double theta=phase+(i+rng.nextDouble()*.7)*Math.PI*2/samples;
                int x=(int)Math.floor(radius*Math.cos(theta)),z=(int)Math.floor(radius*Math.sin(theta));
                // Outer candidates centered in a chunk, providing a margin for
                // Voronoi biome jitter and safe search within that chunk.
                if(!central){x=(x>>4)*16+8;z=(z>>4)*16+8;}
                BlockPos q=new BlockPos(x,64,z);
                if(!safeRealmColumn(l,q)||!l.getWorldBorder().isWithinBounds(q))continue;
                if(!resolver.getNoiseBiome(QuartPos.fromBlock(x),QuartPos.fromBlock(64),QuartPos.fromBlock(z)).is(type))continue;
                int top=generator.getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,l,state);
                if(++heightProbes>20)return null;
                if(top>=l.getMinY()+12&&top<=l.getMaxY()-3)return q.atY(top);
                // Small islands may be placed as generation features, not in
                // getBaseHeight. Allow just one real chunk to prove a landing
                // instead of excluding the biome by its noise terrain alone.
                if(small)return q;
            }
        }
        return null;
    }
    /** Every Nether entry randomly prefers one of its five biomes. Noise biome
     * and terrain-column probes find an interior cavity before any chunk load. */
    private static BlockPos randomNetherLanding(ServerLevel from,ServerLevel to,ServerPlayer p,BlockPos avoid){
        var choices=new ArrayList<>(List.of(Biomes.NETHER_WASTES,Biomes.CRIMSON_FOREST,Biomes.WARPED_FOREST,
                Biomes.SOUL_SAND_VALLEY,Biomes.BASALT_DELTAS));
        Random rng=new Random(p.getRandom().nextLong());Collections.shuffle(choices,rng);
        double scale=from.dimensionType().coordinateScale()/to.dimensionType().coordinateScale();
        BlockPos origin=BlockPos.containing(p.getX()*scale,64,p.getZ()*scale);
        int loadedCandidates=0;
        for(ResourceKey<Biome> type:choices){
            BlockPos at=findNetherCandidate(to,type,origin,rng);
            if(at==null)continue;
            if(loadedCandidates++>=3)break;
            if(!load(to,at))continue;
            BlockPos landing=searchRealmChunk(to,p,at,type,avoid);
            if(landing!=null)return landing;
        }
        return null;
    }
    private static BlockPos findNetherCandidate(ServerLevel l,ResourceKey<Biome> type,BlockPos origin,Random rng){
        var chunks=l.getChunkSource();var generator=chunks.getGenerator();var state=chunks.randomState();
        var resolver=generator.getBiomeSource().createCachingResolver(state);
        int min=Math.max(8,l.getMinY()+1),max=Math.min(118,l.getMaxY()-2),columnProbes=0;
        if(min>=max)return null;
        ArrayList<Integer> heights=new ArrayList<>(List.of(40,56,72,88,104,32));Collections.shuffle(heights,rng);
        for(int ring=0;ring<10;ring++){
            double radius=96+ring*112,phase=rng.nextDouble()*Math.PI*2;
            for(int i=0;i<24;i++){
                double theta=phase+(i+rng.nextDouble()*.7)*Math.PI*2/24;
                int x=((origin.getX()+(int)(radius*Math.cos(theta)))>>4)*16+8,
                    z=((origin.getZ()+(int)(radius*Math.sin(theta)))>>4)*16+8;
                if(!l.getWorldBorder().isWithinBounds(x,z))continue;
                int qx=QuartPos.fromBlock(x),qz=QuartPos.fromBlock(z);
                boolean possible=false;
                for(int h:heights)if(h>=min&&h<=max&&resolver.getNoiseBiome(qx,QuartPos.fromBlock(h),qz).is(type)){possible=true;break;}
                if(!possible)continue;
                if(++columnProbes>24)return null;
                var column=generator.getBaseColumn(x,z,l,state);
                for(int h:heights)for(int dy=0;dy<=28;dy++)for(int sign:new int[]{-1,1}){
                    int y=h+dy*sign;if(y<min||y>max||(dy==0&&sign==1))continue;
                    var feet=column.getBlock(y);var head=column.getBlock(y+1);var floor=column.getBlock(y-1);
                    if(!feet.isAir()||!head.isAir()||!floor.isSolid()||!floor.getFluidState().isEmpty()
                        ||floor.is(Blocks.BEDROCK)||floor.is(Blocks.MAGMA_BLOCK))continue;
                    if(resolver.getNoiseBiome(qx,QuartPos.fromBlock(y),qz).is(type))return new BlockPos(x,y,z);
                }
            }
        }return null;
    }
    private static boolean randomRealm(ResourceKey<Level> d){return d.equals(Level.END)||d.equals(Level.NETHER);}
    private static boolean notPrevious(BlockPos site,BlockPos avoid){return avoid==null||!site.equals(avoid);}
    private static BlockPos searchRealmChunk(ServerLevel to,ServerPlayer p,BlockPos at,ResourceKey<Biome> requiredBiome,BlockPos avoid){
        int x0=(at.getX()>>4)<<4,z0=(at.getZ()>>4)<<4;
        int min=to.getMinY()+1,max=to.getMaxY()-2;
        if(to.dimension().equals(Level.NETHER)){min=Math.max(8,min);max=Math.min(118,max);}
        // Only the single canonical destination chunk is loaded/generated.
        // Search columns in nearest-first order; bound the vertical probe to 128.
        int baseY=Math.clamp(at.getY(),min,max);
        ArrayList<BlockPos> cols=new ArrayList<>(256);
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++)cols.add(new BlockPos(x,baseY,z));
        cols.sort(Comparator.comparingDouble(q->q.distSqr(at)));
        for(BlockPos col:cols){
            if(!to.dimension().equals(Level.NETHER)){
                BlockPos top=col.atY(Math.clamp(to.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,col.getX(),col.getZ()),min,max));
                if(safe(to,p,top)&&realmSite(to,top)&&notPrevious(top,avoid)&&(requiredBiome==null||to.getBiome(top).is(requiredBiome)))return top;
            }
            // First End arrival requires real exposed terrain, never an
            // arbitrary underground pocket or a void column.
            if(requiredBiome!=null&&to.dimension().equals(Level.END))continue;
            for(int dy=0;dy<=128;dy++)for(int sign:new int[]{-1,1}){
                int y=baseY+dy*sign;if((dy==0&&sign==1)||y<min||y>max)continue;
                BlockPos q=col.atY(y);if(safe(to,p,q)&&realmSite(to,q)&&notPrevious(q,avoid)&&(requiredBiome==null||to.getBiome(q).is(requiredBiome)))return q;
            }
        }return null;
    }
    private static boolean safeRealmColumn(ServerLevel l,BlockPos q){
        if(!l.dimension().equals(Level.END))return true;
        double x=q.getX()+.5,z=q.getZ()+.5;
        return x*x+z*z>14*14; // conservative exclusion around the generated exit fountain
    }
    private static boolean realmSite(ServerLevel l,BlockPos q){
        if(l.dimension().equals(Level.NETHER))return q.getY()>=8&&q.getY()<=118;
        if(l.dimension().equals(Level.END))return safeRealmColumn(l,q)&&!l.getBlockState(q.below()).is(Blocks.BEDROCK);
        return true;
    }
    private static boolean load(ServerLevel l,BlockPos q){
        if(!l.getWorldBorder().isWithinBounds(q))return false;
        try{return l.getChunkSource().getChunk(q.getX()>>4,q.getZ()>>4,ChunkStatus.FULL,true)!=null;}
        catch(RuntimeException ex){return false;}
    }
    public static boolean safe(ServerLevel l,ServerPlayer p,BlockPos q){
        if(l.getChunkSource().getChunkNow(q.getX()>>4,q.getZ()>>4)==null||!l.isInWorldBounds(q.below())
                ||!l.isInWorldBounds(q.above())||!l.getWorldBorder().isWithinBounds(q))return false;
        var feet=l.getBlockState(q);var head=l.getBlockState(q.above());var floor=l.getBlockState(q.below());
        if(!feet.isAir()||!head.isAir()||!feet.getFluidState().isEmpty()||!head.getFluidState().isEmpty()
                ||!floor.getFluidState().isEmpty()||!floor.isFaceSturdy(l,q.below(),Direction.UP)
                ||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CACTUS)||floor.is(Blocks.CAMPFIRE)
                ||floor.is(Blocks.SOUL_CAMPFIRE)||floor.is(Blocks.POINTED_DRIPSTONE)||floor.is(Blocks.POWDER_SNOW)
                ||floor.is(Blocks.WITHER_ROSE))return false;
        Vec3 v=Vec3.atBottomCenterOf(q);AABB box=new AABB(v.x-.31,v.y,v.z-.31,v.x+.31,v.y+1.86,v.z+.31);
        return l.getWorldBorder().isWithinBounds(box)&&l.noCollision(p,box);
    }
    private static void tick(MinecraftServer server){
        long t=now(server);
        Set<ServerPlayer> players=new HashSet<>(server.getPlayerList().getPlayers());
        ACTIVE.keySet().removeIf(p->!players.contains(p));
        ARRIVALS.keySet().removeIf(p->!players.contains(p));
        for(ServerPlayer p:players){
            Arrival a=ARRIVALS.get(p);
            if(a!=null){
                int age=(int)(t-a.born);
                if(age>=ARRIVAL_TICKS)ARRIVALS.remove(p);
                else if(age==3||age==8){
                    sendArrival(server,p,a,age);
                    // Realm player may not have a loaded client world on teleport tick.
                    if(age==3){
                        if(a.realm)ApeironGateSounds.warp(server.getLevel(a.foot.dimension()),a.foot.pos(),true);
                        else ApeironGateSounds.arrival(server.getLevel(a.foot.dimension()),a.foot.pos(),false);
                    }else if(a.realm)ApeironGateSounds.arrival(server.getLevel(a.foot.dimension()),a.foot.pos(),true);
                }else if(age==9)ApeironGateSounds.close(server.getLevel(a.foot.dimension()),a.foot.pos());
            }
            Gate g=ACTIVE.get(p);if(g==null)continue;
            long age=t-g.born;
            if(age>=LIFETIME){ACTIVE.remove(p);ApeironGateSounds.close(server.getLevel(g.entrance.dimension()),g.entrance.pos());continue;}
            if(!held(p)||!p.level().dimension().equals(g.entrance.dimension())){
                ACTIVE.remove(p);close(server,p,g);continue;
            }
            if(age%20==0&&age!=0)publish(server,p,g,false,(int)age);
            if(age<OPEN_TICKS||!inside(p.position(),Vec3.atBottomCenterOf(g.entrance.pos()),g.normal))continue;
            // Consume the opening BEFORE teleport, preventing bounce/re-entry and
            // retaining instant eligibility for a fresh cast. No cooldown.
            ACTIVE.remove(p);
            ServerLevel destination=server.getLevel(g.exit.dimension());
            if(destination==null||!safe(p.level(),p,g.entrance.pos())
                    ||(g.realm&&!load(destination,g.exit.pos()))||!safe(destination,p,g.exit.pos())
                    ||(g.realm&&!realmSite(destination,g.exit.pos()))){
                close(server,p,g);fail(p,"The gate closed: the landing or entrance is obstructed.");continue;
            }
            Vec3 landing=Vec3.atBottomCenterOf(g.exit.pos());
            if(!g.realm&&(landing.distanceToSqr(p.position())<MIN_RANGE*MIN_RANGE
                    ||landing.distanceToSqr(p.position())>MAX_RANGE*MAX_RANGE)){close(server,p,g);fail(p,"The near gate is outside its safe range.");continue;}
            Vec3 departed=p.position();
            send(server,p,g.entrance,g.exit.dimension(),g.normal,g.serial,0,g.realm,true,0);
            if(p.teleportTo(destination,landing.x,landing.y,landing.z,Set.of(),p.getYRot(),p.getXRot(),false)){
                p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
                if(g.realm){if(!randomRealm(g.origin.dimension()))saveAnchor(p,g.origin);saveAnchor(p,g.exit);}
                Arrival arrival=new Arrival(g.serial,g.exit,g.normal,t,g.realm);ARRIVALS.put(p,arrival);
                sendArrival(server,p,arrival,0);
                if(g.realm)ApeironGateSounds.warp(server.getLevel(g.entrance.dimension()),g.entrance.pos(),true);
                else ApeironGateSounds.nearWarp(destination,g.entrance.pos(),p,g.exit.pos());
                if(!g.realm){
                    Transit packet=new Transit(destination.dimension().identifier().toString(),g.serial,departed,landing,g.normal);
                    if(packet.valid())for(ServerPlayer viewer:destination.players())
                        if((viewer==p||viewer.position().distanceToSqr(departed)<80*80||viewer.position().distanceToSqr(landing)<80*80)
                                &&ServerPlayNetworking.canSend(viewer,Transit.TYPE))ServerPlayNetworking.send(viewer,packet);
                    p.sendOverlayMessage(Component.literal("Spatial Gate - "+Math.round(departed.distanceTo(landing))+" blocks crossed"));
                }
            }else {close(server,p,g);fail(p,"Spatial travel failed safely.");}
        }
    }
    private static void saveAnchor(ServerPlayer p,GlobalPos pos){
        var map=new LinkedHashMap<>(p.getAttachedOrElse(ANCHORS,Map.of()));
        String key=pos.dimension().identifier().toString();map.remove(key);
        while(map.size()>=16)map.remove(map.keySet().iterator().next());
        map.put(key,pos);p.setAttached(ANCHORS,Map.copyOf(map));
    }
    static boolean inside(Vec3 player,Vec3 feet,Vec3 normal){
        Vec3 d=player.subtract(feet);double plane=d.dot(normal);Vec3 side=new Vec3(-normal.z,0,normal.x);
        return Math.abs(plane)<=.64&&Math.abs(d.dot(side))<=.9&&d.y>=-.6&&d.y<=1.15;
    }
    private static Vec3 normal(ServerPlayer p){ Vec3 look=p.getLookAngle();Vec3 v=new Vec3(look.x,0,look.z);
        if(v.lengthSqr()<.01){double yaw=Math.toRadians(p.getYRot());return new Vec3(-Math.sin(yaw),0,Math.cos(yaw));}return v.normalize();}
    private static GlobalPos global(ServerLevel l,BlockPos p){return new GlobalPos(l.dimension(),p.immutable());}
    private static boolean fail(ServerPlayer p,String msg){p.sendOverlayMessage(Component.literal(msg));return false;}
    private static void close(MinecraftServer s,ServerPlayer p,Gate g){
        publish(s,p,g,true,0);
        ApeironGateSounds.close(s.getLevel(g.entrance.dimension()),g.entrance.pos());
    }
    private static void publish(MinecraftServer s,ServerPlayer p,Gate g,boolean close,int age){
        send(s,p,g.entrance,g.exit.dimension(),g.normal,g.serial,0,g.realm,close,age);
        send(s,p,g.exit,g.entrance.dimension(),g.normal,g.serial,1,g.realm,close,age);
    }
    private static void sendArrival(MinecraftServer s,ServerPlayer owner,Arrival a,int age){
        send(s,owner,a.foot,a.foot.dimension(),a.normal,a.serial,1,a.realm,true,age,ARRIVAL_TICKS);
    }
    private static void send(MinecraftServer s,ServerPlayer owner,GlobalPos location,net.minecraft.resources.ResourceKey<Level> target,Vec3 normal,int ser,int side,boolean realm,boolean close,int age){
        send(s,owner,location,target,normal,ser,side,realm,close,age,close?CLOSE_TICKS:LIFETIME);
    }
    private static void send(MinecraftServer s,ServerPlayer owner,GlobalPos location,net.minecraft.resources.ResourceKey<Level> target,Vec3 normal,int ser,int side,boolean realm,boolean close,int age,int duration){
        ServerLevel l=s.getLevel(location.dimension());if(l==null)return;
        Vec3 foot=Vec3.atBottomCenterOf(location.pos());
        Visual packet=new Visual(l.dimension().identifier().toString(),target.identifier().toString(),owner.getId(),ser,side,realm,close,age,duration,foot,normal);
        for(ServerPlayer p:l.players())if((p==owner||p.position().distanceToSqr(foot)<80*80)&&ServerPlayNetworking.canSend(p,Visual.TYPE))
            ServerPlayNetworking.send(p,packet);
    }
}
