package com.everterra.next.mining;

import com.everterra.next.worlddata.WorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Poseidon's real-water authority. No fluid blocks are created, removed or scheduled.
 * A bounded, connected mask of existing water columns drives transient free-surface
 * displacement and motion over the same volume. Dry terrain is left entirely alone.
 */
public final class OlympianOceanDominion {
    private OlympianOceanDominion(){}
    private static final int POSEIDON=3,MAX_FIELDS=6,MAX_ENTITIES=64,STEP=4;
    private static final Vec3 UP=new Vec3(0,1,0);
    public enum Waters { LAKE, RIVER, SEA }
    private record Column(int x,int y,int z) { Vec3 center(){return new Vec3(x+.5,y+.90,z+.5);} }
    public record Profile(Waters waters,int radius,int duration,int connectedColumns,int depth,boolean charged){}
    public record Motion(Vec3 velocity,double height,boolean vortex){}
    private static final Motion STILL=new Motion(Vec3.ZERO,0,false);
    private static final Map<ServerLevel,LinkedHashMap<UUID,Field>> FIELDS=new WeakHashMap<>();
    private static final class Field {
        final UUID owner;
        final long start;
        final int duration, radius, charge, depth;
        final Waters waters;
        final boolean charged;
        final Column source;
        final Map<Long,Column> mask;
        final Set<UUID> crested=new HashSet<>(),judged=new HashSet<>();
        Vec3 heading;
        Field(UUID owner,long start,Waters waters,boolean charged,int radius,int duration,int charge,int depth,
              Column source,Map<Long,Column> mask,Vec3 heading){
            this.owner=owner;this.start=start;this.waters=waters;this.charged=charged;this.radius=radius;
            this.duration=duration;this.charge=charge;this.depth=depth;this.source=source;
            this.mask=mask;this.heading=heading;
        }
        Vec3 center(){return source.center();}
        boolean active(double tick){return tick>=start&&tick<start+duration;}
        Profile profile(){return new Profile(waters,radius,duration,mask.size(),depth,charged);}
    }
    /**
     * True means the water-specific action owned this cast. False means no nearby reachable water: caller may do land skill.
     */
    public static boolean cast(ServerLevel level,ServerPlayer p,ItemStack stack,boolean alternate,int charge){
        Column source=findSource(level,p);
        if(source==null)return false;
        Waters waters=classify(level,source);
        int strength=alternate?Math.clamp(charge,2,5):0;
        int radius=waters==Waters.SEA?(alternate?24+strength*3:24):(alternate?12+strength*2:10);
        int duration=alternate?240:160;
        int depth=depth(level,source,48);
        Map<Long,Column> mask=connected(level,source,radius);
        if(mask.isEmpty())return false;
        // A lake named as ocean by a mod still must have an expansive connected surface.
        if(waters==Waters.SEA&&mask.size()<300){
            waters=Waters.LAKE;radius=alternate?12+strength*2:10;
            mask=connected(level,source,radius);
        }
        var fields=FIELDS.computeIfAbsent(level,l->new LinkedHashMap<>());
        prune(fields,level.getGameTime());
        Field previous=fields.remove(p.getUUID());if(previous!=null)sync(level,previous,true);
        if(fields.size()>=MAX_FIELDS){
            p.sendOverlayMessage(Component.literal("Too many active water domains nearby."));
            return true;
        }
        Field f=new Field(p.getUUID(),level.getGameTime(),waters,alternate,radius,duration,strength,depth,source,mask,flat(p.getLookAngle()));
        fields.put(p.getUUID(),f);
        p.sendOverlayMessage(Component.literal((alternate?"Ocean Dominion":"Tide Command")+" â€” "+
            switch(waters){case SEA->"open sea";case RIVER->"river";case LAKE->"lake";}+
            " â€¢ "+radius+" blocks â€¢ "+(duration/20)+"s"+(alternate?" â€¢ surge, then whirlpool":" â€¢ look to steer")));
        LegendarySounds.play(level,f.center(),"poseidon."+soundName(f)+".cast",alternate?1.18f:1.03f);
        pulse(level,p,f);
        return true;
    }
    public static Profile profile(ServerLevel l,ServerPlayer p){
        var fields=FIELDS.get(l);if(fields==null)return null;
        Field f=fields.get(p.getUUID());return f!=null&&f.active(l.getGameTime())?f.profile():null;
    }
    /** Safe additive analytic surface term for existing OceanSwellWorld, if wired.
     * Server gameplay and the optional native ocean sampler use this same field.
     * The mask gates true, connected open-sea columns; no land or cave leakage.
     */
    public static double seaHeightOffset(ServerLevel level,double x,double z,double tick){
        var fields=FIELDS.get(level);if(fields==null||fields.isEmpty())return 0;
        double h=0;
        long key=key((int)Math.floor(x),(int)Math.floor(z));
        for(Field f:fields.values())if(f.waters==Waters.SEA&&f.active(tick)&&f.mask.containsKey(key))
            h+=sample(f,x,z,tick).height();
        return Math.clamp(h,-3.0,4.5);
    }
    /** Diagnostic/optional integration API: velocity target and signed surface
     * displacement inside an active connected wet column, zero elsewhere.
     */
    public static Motion currentAt(ServerLevel level,double x,double z,double tick){
        var fields=FIELDS.get(level);if(fields==null)return STILL;
        Vec3 v=Vec3.ZERO;double h=0;boolean vortex=false;
        long key=key((int)Math.floor(x),(int)Math.floor(z));
        for(Field f:fields.values())if(f.active(tick)&&f.mask.containsKey(key)){
            Motion m=sample(f,x,z,tick);v=v.add(m.velocity());h+=m.height();vortex|=m.vortex();
        }
        return new Motion(v,Math.clamp(h,-3,4.5),vortex);
    }
    private static void prune(Map<UUID,Field> fields,long tick){fields.entrySet().removeIf(e->!e.getValue().active(tick));}
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private static Vec3 flat(Vec3 d){Vec3 v=new Vec3(d.x,0,d.z);return v.lengthSqr()<.0001?new Vec3(0,0,1):v.normalize();}
    private static boolean wet(LevelChunk chunk,BlockPos p){return chunk!=null&&chunk.getFluidState(p).is(FluidTags.WATER);}
    private static Column surfaceNear(ServerLevel l,int x,int z,int reference,int reach){
        LevelChunk chunk=WorldData.loadedChunk(l,x,z);if(chunk==null)return null;
        for(int off=0;off<=reach;off++){
            int y=reference+off;
            BlockPos p=new BlockPos(x,y,z);
            if(l.isInWorldBounds(p)&&wet(chunk,p)&&!wet(chunk,p.above()))return new Column(x,y,z);
            if(off==0)continue;
            y=reference-off;p=new BlockPos(x,y,z);
            if(l.isInWorldBounds(p)&&wet(chunk,p)&&!wet(chunk,p.above()))return new Column(x,y,z);
        }
        return null;
    }
    private static Column findSource(ServerLevel l,ServerPlayer p){
        // First prefer the actual water the player/boat occupies; surface height
        // uses loaded WORLD_SURFACE (fast on deep ocean) rather than scanning every block.
        BlockPos feet=p.getVehicle() instanceof AbstractBoat boat?boat.blockPosition():p.blockPosition();
        LevelChunk chunk=WorldData.loadedChunk(l,feet);
        if(chunk!=null){
            for(int dy=-2;dy<=1;dy++)if(wet(chunk,feet.offset(0,dy,0))){
                int top=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,feet.getX()&15,feet.getZ()&15)-1;
                Column c=surfaceNear(l,feet.getX(),feet.getZ(),Math.max(feet.getY(),top),5);
                if(c!=null&&c.y-feet.getY()<=96)return c;
                c=surfaceNear(l,feet.getX(),feet.getZ(),feet.getY(),24);if(c!=null)return c;
            }
        }
        // A shore caster may aim at real fluid, up to 24 blocks away.
        HitResult aimed=p.pick(24,1,true);
        if(aimed.getType()==HitResult.Type.BLOCK){
            BlockPos q=BlockPos.containing(aimed.getLocation());
            Column c=surfaceNear(l,q.getX(),q.getZ(),q.getY(),2);
            if(c==null)c=surfaceNear(l,q.getX(),q.getZ(),q.getY()-1,2);
            if(c!=null)return c;
        }
        // If standing beside a bank, nearest loaded water column in an 8 block radius.
        for(int r=0;r<=8;r++){
            for(int dz=-r;dz<=r;dz++)for(int dx=-r;dx<=r;dx++){
                if(Math.max(Math.abs(dx),Math.abs(dz))!=r||dx*dx+dz*dz>64)continue;
                Column c=surfaceNear(l,feet.getX()+dx,feet.getZ()+dz,feet.getY(),4);
                if(c!=null)return c;
            }
        }
        return null;
    }
    public record LiftSource(Vec3 center,Waters waters,double radius,int connectedColumns,int depth){}
    public static LiftSource liftSource(ServerLevel level,ServerPlayer player){
        Column c=findSource(level,player);
        if(c==null)return null;
        int d=depth(level,c,24);
        Waters type=classify(level,c);
        var mask=connected(level,c,type==Waters.SEA?10:8);
        if(type==Waters.LAKE&&mask.size()>=8){int minX=Integer.MAX_VALUE,maxX=Integer.MIN_VALUE,minZ=Integer.MAX_VALUE,maxZ=Integer.MIN_VALUE;for(Column q:mask.values()){minX=Math.min(minX,q.x);maxX=Math.max(maxX,q.x);minZ=Math.min(minZ,q.z);maxZ=Math.max(maxZ,q.z);}int sx=maxX-minX+1,sz=maxZ-minZ+1;if(Math.max(sx,sz)>=Math.min(sx,sz)*2.1)type=Waters.RIVER;}
        // Surface availability and depth limit the amount that can be raised.
        if(mask.isEmpty()||d<1)return null;
        double radius=Math.clamp(Math.cbrt(mask.size()*Math.min(d,8)*.18),.55,type==Waters.SEA?7.5:type==Waters.RIVER?3.6:4.8);
        return new LiftSource(c.center(),type,radius,mask.size(),d);
    }
    private static Waters classify(ServerLevel l,Column c){
        BlockPos p=new BlockPos(c.x,c.y,c.z);
        var biome=l.getBiome(p);
        if((biome.is(BiomeTags.IS_OCEAN)||biome.is(BiomeTags.IS_BEACH))&&Math.abs(c.y-(l.getSeaLevel()-1))<=1){
            int open=0;
            for(int[] d:new int[][]{{14,0},{-14,0},{0,14},{0,-14},{10,10},{10,-10},{-10,10},{-10,-10}}){
                Column q=surfaceNear(l,c.x+d[0],c.z+d[1],c.y,1);if(q!=null)open++;
            }
            if(open>=4&&depth(l,c,16)>=5)return Waters.SEA;
        }
        return biome.is(BiomeTags.IS_RIVER)?Waters.RIVER:Waters.LAKE;
    }
    private static int depth(ServerLevel l,Column c,int limit){
        LevelChunk chunk=WorldData.loadedChunk(l,c.x,c.z);int n=0;
        while(n<limit&&wet(chunk,new BlockPos(c.x,c.y-n,c.z)))n++;
        return n;
    }
    // Flood-fill adjacent water columns, not an arbitrary sphere. Stops at dry
    // banks, unloaded chunks and height drops. 40-block radius <= 5,025 columns.
    private static Map<Long,Column> connected(ServerLevel l,Column source,int radius){
        Map<Long,Column> mask=new HashMap<>();
        ArrayDeque<Column> queue=new ArrayDeque<>();
        mask.put(key(source.x,source.z),source);queue.add(source);
        Set<Long> missed=new HashSet<>();
        while(!queue.isEmpty()){
            Column c=queue.removeFirst();
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                int x=c.x+d[0],z=c.z+d[1],dx=x-source.x,dz=z-source.z;
                if(dx*dx+dz*dz>radius*radius)continue;
                long key=key(x,z);if(mask.containsKey(key)||missed.contains(key))continue;
                Column n=surfaceNear(l,x,z,c.y,1);
                if(n==null||Math.abs(n.y-source.y)>5){missed.add(key);continue;}
                // Must have actual touching water at the common elevation:
                // no motion across one-block walls or disconnected elevated ponds.
                int shared=Math.min(c.y,n.y);LevelChunk a=WorldData.loadedChunk(l,c.x,c.z),b=WorldData.loadedChunk(l,x,z);
                if(!wet(a,new BlockPos(c.x,shared,c.z))||!wet(b,new BlockPos(x,shared,z))){missed.add(key);continue;}
                mask.put(key,n);queue.addLast(n);
            }
        }
        return mask;
    }
    private static Motion sample(Field f,double x,double z,double tick){
        double age=tick-f.start,life=age/f.duration;
        if(life<0||life>=1)return STILL;
        double dx=x-f.center().x,dz=z-f.center().z,r=Math.hypot(dx,dz);
        if(r>f.radius)return STILL;
        double edge=Math.clamp((1-r/f.radius)*3.0,0,1);
        double envelope=Math.clamp(Math.min(age/10.0,(f.duration-age)/22.0),0,1)*edge;
        double along=dx*f.heading.x+dz*f.heading.z;
        boolean vortex=f.charged&&life>.28&&life<.83;
        if(vortex){
            // Deep, coherent vortex: rotating inflow, stronger throat depression
            // and down-current; taper at outer edge and in the recovery phase.
            double rr=Math.max(.6,r),throat=1-Math.clamp(r/(f.radius*.38),0,1);
            double strength=(f.waters==Waters.SEA?.88:.67)+f.charge*.08;
            double swirl=strength*Math.clamp(r/(f.radius*.22),.42,1);
            Vec3 tangent=new Vec3(-dz/rr,0,dx/rr);
            Vec3 inward=new Vec3(-dx/rr,0,-dz/rr);
            double down=(f.waters==Waters.SEA?.40:.24)*(.3+.7*throat);
            double drop=(f.waters==Waters.SEA?2.2+f.charge*.18:.65+f.charge*.09)*Math.pow(Math.max(0,1-r/f.radius),2);
            double crest=.5*Math.sin(r*.68-age*.22);
            return new Motion(tangent.scale(swirl).add(inward.scale(strength*.42)).add(0,-down,0).scale(envelope),
                OlympianSeaControlPayload.height(dx,dz,f.heading,f.radius,f.charge,f.charged,age,f.duration,f.waters==Waters.SEA),true);
        }
        // Directional advancing trains. Normal cast follows the player's aim;
        // late charged phase reverses direction into a receding backwash.
        boolean back=f.charged&&life>=.83;
        double speed=f.charged?(f.waters==Waters.SEA?1.08:.82):(f.waters==Waters.SEA?.60:.48);
        double amp=f.charged?(f.waters==Waters.SEA?2.8+f.charge*.16:1.2+.12*f.charge):(f.waters==Waters.SEA?2.6:.73);
        double phase=along*(f.waters==Waters.SEA?.29:.55)-age*.19;
        double wave=Math.sin(phase),crest=Math.max(0,wave);
        Vec3 forward=f.heading.scale((back?-1:1)*speed*(.55+.45*crest));
        return new Motion(forward.add(0,Math.cos(phase)*.25*amp,0).scale(envelope),
            OlympianSeaControlPayload.height(dx,dz,f.heading,f.radius,f.charge,f.charged,age,f.duration,f.waters==Waters.SEA),false);
    }
    /** Pure field diagnostics independent of entities: sample a circular test
     * domain with a specified heading, charge and age (no world mutation).
     */
    public static Motion diagnostic(boolean sea,boolean charged,int charge,int radius,int duration,double x,double z,double tick){
        Field f=new Field(new UUID(0,0),0,sea?Waters.SEA:Waters.LAKE,charged,radius,duration,charge,20,
            new Column(0,63,0),Map.of(),new Vec3(1,0,0));
        return sample(f,x+.5,z+.5,tick);
    }
    private static String soundName(Field f){
        if(f.charged)return "ocean_dominion";
        return switch(f.waters){case SEA->"call_the_waves";case RIVER->"river_current";case LAKE->"lake_current";};
    }
    private static void pulse(ServerLevel l,ServerPlayer p,Field f){
        var fields=FIELDS.get(l);
        long now=l.getGameTime();
        if(fields==null||fields.get(f.owner)!=f)return;
        if(!f.active(now)||!p.isAlive()||p.isRemoved()||p.level()!=l||p.position().distanceToSqr(f.center())>112*112){
            fields.remove(f.owner,f);sync(l,f,true);
            if(now>=f.start+f.duration)LegendarySounds.play(l,f.center(),"poseidon."+soundName(f)+".tail",.9f);
            return;
        }
        if(!f.charged){
            Vec3 desired=flat(p.getLookAngle());
            f.heading=flat(f.heading.scale(.62).add(desired.scale(.38)));
        }
        int age=(int)(now-f.start);
        if(age>=24&&age<24+STEP)LegendarySounds.play(l,f.center(),"poseidon."+soundName(f)+".crest",1.04f);
        int vortexStart=(int)Math.ceil(f.duration*.28);
        if(f.charged&&age>=vortexStart&&age<vortexStart+STEP)
            LegendarySounds.play(l,f.center(),"poseidon.ocean_dominion.vortex",1.12f);
        if(age%8<STEP)sync(l,f,false);
        if(age%40<STEP)show(l,p,f,age);
        AABB box=new AABB(f.center(),f.center()).inflate(f.radius+1,Math.min(48,Math.max(8,f.depth+3)),f.radius+1);
        for(Entity e:l.getEntities((Entity)null,box,e->eligible(p,e)).stream()
                .sorted(Comparator.comparingDouble(e->e.position().distanceToSqr(f.center()))).limit(MAX_ENTITIES).toList()){
            Column col=f.mask.get(key(e.getBlockX(),e.getBlockZ()));
            if(col==null||!l.hasChunkAt(e.blockPosition()))continue;
            if(!wetEntity(l,e,col))continue;
            Motion m=sample(f,e.getX(),e.getZ(),now);
            double below=Math.max(0,col.y+.90-e.getY());
            // Natural wave trains attenuate with depth; strong vortices reach much deeper.
            double attenuation=m.vortex()?Math.max(.12,1-below/Math.max(8,Math.min(44,f.depth))):Math.exp(-below/8.0);
            boolean protectedCaster=e==p||e.getControllingPassenger()==p;
            Vec3 desired=m.velocity().scale(attenuation);
            if(protectedCaster&&m.vortex())desired=new Vec3(desired.x*.35,.05,desired.z*.35);
            if(e instanceof AbstractBoat){
                // Hulls surf, never force a boat into the seabed: lift and recover.
                double surface=col.y+.90+Math.max(0,m.height());
                desired=new Vec3(desired.x,Math.clamp((surface-.30-e.getY())*.18,-.10,.35),desired.z);
            }
            Vec3 old=e.getDeltaMovement();
            double couple=e instanceof ItemEntity||e instanceof ExperienceOrb?.62:.48;
            Vec3 next=old.add(desired.subtract(old).scale(couple));
            next=new Vec3(Math.clamp(next.x,-1.5,1.5),Math.clamp(next.y,-.62,.68),Math.clamp(next.z,-1.5,1.5));
            e.setDeltaMovement(next);e.push(0,0,0);
            // Players and occupied boats have a client-side movement owner;
            // explicitly synchronize the transient current velocity.
            if(e instanceof ServerPlayer swimmer)swimmer.connection.send(new ClientboundSetEntityMotionPacket(e));
            else if(e instanceof AbstractBoat&&e.getControllingPassenger() instanceof ServerPlayer driver)
                driver.connection.send(new ClientboundSetEntityMotionPacket(e));
            if(e instanceof LivingEntity target&&target!=p&&OlympianAbilities.valid(p,target)){
                if(!m.vortex()&&m.height()>1.1&&f.crested.size()<MAX_ENTITIES&&f.crested.add(e.getUUID()))
                    OlympianAbilities.damage(l,p,target,f.charged?18:10);
                if(m.vortex()&&e.position().distanceToSqr(f.center())<Math.pow(f.radius*.36,2)&&f.judged.size()<MAX_ENTITIES&&f.judged.add(e.getUUID()))
                    OlympianAbilities.damage(l,p,target,16+f.charge*2);
            }
        }
        OlympianAbilities.schedule(l,STEP,()->pulse(l,p,f));
    }
    private static boolean eligible(ServerPlayer p,Entity e){
        if(!e.isAlive()||e.isRemoved()||e.isSpectator()||e.isPassenger())return false;
        if(e instanceof Player player&&player.getAbilities().flying)return false;
        if(e instanceof AbstractBoat||e instanceof ItemEntity||e instanceof ExperienceOrb)return true;
        if(e==p)return true;
        if(!(e instanceof LivingEntity le))return false;
        return !OlympianLegendarySkills.isBoundWraith(le)&&OlympianAbilities.valid(p,le);
    }
    private static boolean wetEntity(ServerLevel l,Entity e,Column col){
        if(e.getY()>col.y+2.9)return false;
        if(e.isInWater())return true;
        LevelChunk chunk=WorldData.loadedChunk(l,e.blockPosition());
        for(int dy=-2;dy<=0;dy++)if(wet(chunk,e.blockPosition().offset(0,dy,0)))return true;
        return false;
    }
    private static void sync(ServerLevel l,Field f,boolean clear){
        if(f.waters!=Waters.SEA)return;
        BitSet bits=new BitSet((2*f.radius+1)*(2*f.radius+1));
        if(!clear)for(Column c:f.mask.values()){
            int dx=c.x-f.source.x,dz=c.z-f.source.z;
            bits.set((dz+f.radius)*(2*f.radius+1)+dx+f.radius);
        }
        OlympianSeaControlPayload.send(l,new OlympianSeaControlPayload(l.dimension().identifier().toString(),f.owner,f.center(),
            f.heading,f.radius,f.charge,Math.clamp((int)(l.getGameTime()-f.start),0,f.duration),f.duration,
            f.charged,clear,bits.toByteArray()));
    }
    private static void show(ServerLevel l,ServerPlayer p,Field f,int age){
        if(f.waters==Waters.SEA)return; // the native water surface is the visual, not overlay rings
        Vec3 center=f.center();
        boolean vortex=f.charged&&age>f.duration*.28&&age<f.duration*.83;
        if(vortex){
            // Multiple overlapping mesh clips at large ocean scale. The one true
            // physics field remains continuous over the connected-water mask.
            int n=f.waters==Waters.SEA?4:1;
            visual(l,p,1,center,UP,Math.min(16,f.radius),48);
            for(int i=0;i<n&&n>1;i++){
                double a=i*Math.PI/2+age*.075;
                double r=f.radius*.48;
                Column c=f.mask.get(key((int)Math.floor(center.x+Math.cos(a)*r),(int)Math.floor(center.z+Math.sin(a)*r)));
                if(c!=null){
                    Vec3 tangent=new Vec3(-Math.sin(a),0,Math.cos(a));
                    visual(l,p,2,c.center(),tangent,Math.min(16,f.radius*.43f),28);
                }
            }

        }else{
            Vec3 d=f.charged&&age>=f.duration*.83?f.heading.scale(-1):f.heading;
            Vec3 side=new Vec3(-d.z,0,d.x);
            int n=f.waters==Waters.SEA?3:1;
            for(int i=0;i<n;i++){
                Vec3 q=center.add(side.scale((i-(n-1)*.5)*f.radius*.38));
                Column c=f.mask.get(key((int)Math.floor(q.x),(int)Math.floor(q.z)));
                if(c!=null)visual(l,p,2,c.center(),d,Math.min(40,f.radius),34);
            }
            if(age==0)visual(l,p,0,center,d,Math.min(16,f.radius),23);

        }
    }
    private static void visual(ServerLevel l,ServerPlayer p,int style,Vec3 at,Vec3 direction,float radius,int duration){
        OlympianSpellVisualPayload.send(l,p,POSEIDON,style,at,direction,radius,duration);
    }
    private static void cue(ServerLevel l,Vec3 at,SoundEvent sound,float volume,float pitch){
        if(l.hasChunkAt(BlockPos.containing(at)))l.playSound(null,BlockPos.containing(at),sound,SoundSource.PLAYERS,volume,pitch);
    }
}

