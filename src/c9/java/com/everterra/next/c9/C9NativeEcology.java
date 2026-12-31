package com.everterra.next.c9;

import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import java.util.*;
import static com.everterra.next.c9.C9EcologyPlan.Habitat;

/** A modest ecological spawn budget. Caller retains original cadence, protection and gamerule checks.
 * Native spawn placement/rules, local collision and loaded columns remain authoritative. */
final class C9NativeEcology {
    private static Habitat habitat(ServerLevel l,BlockPos p,int id){
        var fluid=l.getFluidState(p);if(fluid.is(FluidTags.WATER)&&l.getFluidState(p.above()).is(FluidTags.WATER))return Habitat.WATER;
        if(fluid.is(FluidTags.LAVA)&&l.getFluidState(p.above()).is(FluidTags.LAVA))return Habitat.LAVA;
        if(!fluid.isEmpty()||!l.getFluidState(p.above()).isEmpty())return null;
        var here=l.getBlockState(p);var below=l.getBlockState(p.below());
        if(here.is(BlockTags.FLOWERS)&&below.isFaceSturdy(l,p.below(),Direction.UP))return Habitat.FLOWER;
        if(!here.isAir()||!l.getBlockState(p.above()).isAir())return null;
        if(below.is(BlockTags.LEAVES))return Habitat.CANOPY;
        if(!below.isFaceSturdy(l,p.below(),Direction.UP))return null;
        if(below.is(BlockTags.SNOW)||below.is(Blocks.POWDER_SNOW)||below.is(Blocks.PACKED_ICE))return Habitat.SNOW;
        // Other realms are overhead at large Y: never use global canSeeSky to detect a local cave.
        for(int dy=3;dy<=10;dy++)if(l.getBlockState(p.above(dy)).isSolidRender())return Habitat.CAVE;
        if(below.is(BlockTags.BASE_STONE_OVERWORLD)||below.is(BlockTags.BASE_STONE_NETHER)||below.is(C9Materials.STRATA[id])||below.is(Blocks.END_STONE))return Habitat.STONE;
        return Habitat.GROUND;
    }
    /** Do not let a wildlife candidate cross into a ritual/settlement or another Y band.
     * J+ also needs its outer frontier site's safe test at this same boundary. */
    private static boolean safe(ServerLevel l,C9World w,BlockPos p,int id){
        if(w.layout.realm(p.getY())!=id)return true;
        int x=p.getX()-w.tree.x(),z=p.getZ()-w.tree.z();
        long d2=(long)x*x+(long)z*z;int radius=w.layout.settings.realmRadius();
        if(d2<20L*20L||d2>(long)radius*radius&&!Frontier.naturalGround(w,l,id,p))return true;
        double d=Math.sqrt(d2);
        for(int site=0;site<2;site++){
            int at=C9BranchDistricts.siteRadius(id,site);
            if(Math.abs(d-at)<40&&Math.abs(p.getY()-w.floor(id)-C9BranchDistricts.sectionY(id,at))<22
                &&TreeScale.branch(id,x,z,d)<35)return true;
        }
        if(w.sites.at(id,x,z)!=null||w.fields.at(id,x,z)!=null)return true;
        if((id==1||id==5||id==6)&&Math.abs(x-TreeScale.COURT)<64&&Math.abs(z)<58)return true;
        for(var e:w.expeditions)if(e.realm()==id&&(e.footprint(x,z)||e.bridge(x,z))&&Math.abs(p.getY()-e.top())<=24)return true;
        return false;
    }
    private static boolean loadedNeighborhood(ServerLevel l,BlockPos p){
        // Native spawn/collision checks for larger animals can reach an adjacent column.
        return l.hasChunkAt(p.offset(-3,0,-3))&&l.hasChunkAt(p.offset(3,0,-3))
            &&l.hasChunkAt(p.offset(-3,0,3))&&l.hasChunkAt(p.offset(3,0,3));
    }
    /** The custom high realms have their own local sunlight and sea level.
     * Vanilla passive spawn predicates use global vanilla Y/skylight and exclude
     * legitimate habitat here. Adapt only named passive species in real habitat;
     * retain native position where possible, collision/obstruction, group cap,
     * gamerule, and all hostile vanilla spawn rules. No change to vanilla world. */
    private static boolean realmPassive(ServerLevel l,C9World w,BlockPos p,int id,
                                        C9EcologyPlan.Choice picked,C9RealmCycle cycle){
        if(picked.hostile())return false;
        String key=picked.id();Habitat h=picked.habitat();
        if(h==Habitat.WATER){
            if(!l.getFluidState(p).is(FluidTags.WATER)||!l.getFluidState(p.above()).is(FluidTags.WATER))return false;
            int depth=w.floor(id)-p.getY();
            if(id==5&&depth>=0&&depth<=40&&Set.of("minecraft:cod","minecraft:tropical_fish","minecraft:squid").contains(key))return true;
            return (id==8||id==9)&&depth>=-8&&depth<=32&&Set.of("minecraft:axolotl","minecraft:glow_squid").contains(key);
        }
        if(h==Habitat.FLOWER)return key.equals("minecraft:bee")&&cycle.daylight()>=.15f
            &&l.getBlockState(p).is(BlockTags.FLOWERS);
        if(h==Habitat.CANOPY)return key.equals("minecraft:allay")||key.equals("minecraft:fox")&&id==4;
        if(h!=Habitat.GROUND&&h!=Habitat.SNOW&&h!=Habitat.STONE)return false;
        var below=l.getBlockState(p.below());if(!below.isFaceSturdy(l,p.below(),Direction.UP))return false;
        boolean soil=below.is(C9Materials.GROUND[id])||below.is(Blocks.GRASS_BLOCK)||below.is(Blocks.PODZOL)||below.is(Blocks.COARSE_DIRT)
            ||below.is(Blocks.MOSS_BLOCK)||below.is(Blocks.ROOTED_DIRT)||below.is(Blocks.DIRT);
        boolean stone=below.is(C9Materials.STRATA[id])||below.is(BlockTags.BASE_STONE_OVERWORLD);
        boolean snowy=below.is(BlockTags.SNOW)||below.is(Blocks.PACKED_ICE);
        return switch(id){
            case 2->soil&&cycle.daylight()>=.12f&&Set.of("minecraft:sheep","minecraft:cow","minecraft:rabbit").contains(key);
            case 4->(soil||stone||snowy)&&Set.of("minecraft:goat","minecraft:rabbit","minecraft:polar_bear").contains(key);
            case 5->key.equals("minecraft:turtle")&&below.is(Blocks.SAND)&&Math.abs(w.floor(id)-p.getY())<=5
                &&(l.getFluidState(p.east(2)).is(FluidTags.WATER)||l.getFluidState(p.west(2)).is(FluidTags.WATER)
                    ||l.getFluidState(p.north(2)).is(FluidTags.WATER)||l.getFluidState(p.south(2)).is(FluidTags.WATER));
            case 6->(soil||stone)&&cycle.daylight()>=.12f&&Set.of("minecraft:horse","minecraft:sheep","minecraft:chicken").contains(key);
            case 7->(soil||stone)&&Set.of("minecraft:wolf","minecraft:pig","minecraft:armadillo").contains(key);
            case 8->soil&&key.equals("minecraft:fox");
            case 9->(soil||stone)&&key.equals("minecraft:goat");
            default->false;
        };
    }
    static boolean huntingGround(int id,Habitat h,float light){
        return switch(id){
            case 0 -> h==Habitat.LAVA||h==Habitat.STONE;
            case 5 -> h==Habitat.WATER;
            // Midgard's solar clock oscillates between morning and late afternoon.
            case 2 -> h==Habitat.CAVE||light<.75f&&h==Habitat.GROUND;
            case 4 -> h==Habitat.STONE||h==Habitat.SNOW||h==Habitat.GROUND;
            default -> h==Habitat.STONE||h==Habitat.GROUND||h==Habitat.CAVE;
        };
    }
    static int tick(ServerLevel l,C9World w,ServerPlayer p,int id,long tick){
        if(p.isSpectator()||!l.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS))return 0;
        var center=p.blockPosition();var near=l.getEntitiesOfClass(Mob.class,new AABB(center).inflate(32),Mob::isAlive);int cap=5;
        if(near.size()>=cap)return 0;
        Map<String,Integer> counts=new HashMap<>();for(Mob m:near)counts.merge(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString(),1,Integer::sum);
        long seed=C9Land.hash(w.seed^tick/320L,p.getBlockX(),p.getBlockZ());var rng=new SplittableRandom(seed);
        boolean peaceful=l.getDifficulty()==Difficulty.PEACEFUL;
        var cycle=C9RealmCycle.sample(w.layout.layer(id),w.tree.x(),w.tree.z(),tick);
        boolean day=cycle.daylight()>=.5f;float weather=cycle.intensity();
        boolean hunt=w.expeditions.length>0&&!peaceful&&near.stream().noneMatch(C9Wildling.class::isInstance)
            &&Math.floorMod(seed,5)==0;
        for(int k=0;k<4;k++){
            double angle=rng.nextDouble(Math.TAU);int distance=rng.nextInt(14,23);
            BlockPos q=center.offset((int)Math.round(Math.cos(angle)*distance),5,(int)Math.round(Math.sin(angle)*distance));
            if(!l.hasChunkAt(q))continue;
            for(int dy=0;dy<13;dy++,q=q.below()){
                if(w.layout.realm(q.getY())!=id)break;
                if(safe(l,w,q,id))continue;
                Habitat h=habitat(l,q,id);if(h==null)continue;
                if(hunt&&huntingGround(id,h,cycle.daylight())&&loadedNeighborhood(l,q)){
                    var spot=Vec3.atBottomCenterOf(q);
                    if(l.players().stream().noneMatch(other->other.distanceToSqr(spot)<144)){
                        var wild=C9Wildling.TYPES.get(id).create(l,EntitySpawnReason.NATURAL);
                        if(wild!=null){
                            wild.snapTo(spot);
                            var bounds=wild.getBoundingBox();
                            if(l.noCollision(wild,bounds)&&l.getEntities(wild,bounds).isEmpty()){
                                wild.finalizeSpawn(l,l.getCurrentDifficultyAt(q),EntitySpawnReason.NATURAL,null);
                                if(l.addFreshEntity(wild))return 1;
                            }
                        }
                    }
                }
                var choice=C9EcologyPlan.choose(new C9EcologyPlan.Sample(id,h,false,peaceful,day,weather,rng.nextLong(),near.size(),cap),key->counts.getOrDefault(key,0));
                if(choice.isEmpty())continue;
                var picked=choice.get();var type=BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(picked.id()));if(type==null)continue;
                int made=0;for(BlockPos candidate:List.of(q,q.east(2),q.west(2),q.north(2),q.south(2))){
                    if(made>=picked.count())break;
                    if(!loadedNeighborhood(l,candidate)||safe(l,w,candidate,id)||habitat(l,candidate,id)!=h)continue;
                    // Never spawn on another player, including co-op players far from this caller.
                    if(l.players().stream().anyMatch(player->player.distanceToSqr(Vec3.atCenterOf(candidate))<12*12))continue;
                    boolean adapted=realmPassive(l,w,candidate,id,picked,cycle);
                    if(!adapted&&(!SpawnPlacements.isSpawnPositionOk(type,l,candidate)||!SpawnPlacements.checkSpawnRules(type,l,EntitySpawnReason.NATURAL,candidate,l.getRandom())))continue;
                    var e=type.create(l,EntitySpawnReason.NATURAL);if(!(e instanceof Mob m))continue;
                    m.snapTo(Vec3.atBottomCenterOf(candidate));
                    if(!l.noCollision(m,m.getBoundingBox())||!m.checkSpawnObstruction(l)||!adapted&&!m.checkSpawnRules(l,EntitySpawnReason.NATURAL))continue;
                    m.finalizeSpawn(l,l.getCurrentDifficultyAt(candidate),EntitySpawnReason.NATURAL,null);
                    if(l.addFreshEntity(m))made++;
                }
                if(made>0)return made;
            }
        }return 0;
    }
}
