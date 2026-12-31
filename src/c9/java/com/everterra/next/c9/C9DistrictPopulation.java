package com.everterra.next.c9;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.network.chat.Component;

/** Small persistent local settlement populations, spawned only when a player discovers an outer district. */
public final class C9DistrictPopulation {
    public static Mob tick(ServerLevel l,C9World w,ServerPlayer p,int id,long tick){
        if((tick+p.getId())%180!=0||!l.getGameRules().get(GameRules.SPAWN_MOBS)||p.isCreative())return null;
        double x=p.getX()-w.tree.x(),z=p.getZ()-w.tree.z(),r=Math.hypot(x,z);int d=C9BranchDistricts.siteRadius(id,1);
        if(Math.abs(r-d)>38)return null;
        double step=Math.TAU/C9BranchDistricts.arms(id);
        int arm=Math.floorMod((int)Math.round((Math.atan2(z,x)-TreeScale.bend(id,d))/step),C9BranchDistricts.arms(id));
        int sx=C9BranchDistricts.siteX(id,arm,1),sz=C9BranchDistricts.siteZ(id,arm,1);
        if(Math.hypot(x-sx,z-sz)>35)return null;
        int y=w.floor(id)+C9BranchDistricts.sectionY(id,d)+5;
        if(Math.abs(p.getY()-y)>12)return null;
        String key="districtNPC:"+id+":"+arm;
        var at=new BlockPos(w.tree.x()+sx,y,w.tree.z()+sz);
        if(!l.hasChunkAt(at))return null;
        String typeId=switch(id){case 0->"strider";case 1->"skeleton";case 2,4,5->"villager";case 3->"enderman";case 6->"iron_golem";case 7->"wolf";case 8,9->"allay";default->"villager";};
        // Preserve the original resident slot and claim. A new village with a companion
        // gets a separate artisan slot. Pre-expedition worlds keep their original roster.
        if(w.expeditions.length>0&&!typeId.equals("villager")){
            String artisan="districtArtisan:"+id+":"+arm;
            if(w.state.get(artisan,0)==0){key=artisan;typeId="villager";}
        }
        if(w.state.get(key,0)>0)return null;
        var type=BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:"+typeId));
        if(type==null)return null;
        var e=type.create(l,EntitySpawnReason.NATURAL);if(!(e instanceof Mob mob))return null;
        for(var q:java.util.List.of(at.east(3),at.west(3),at.north(3),at.south(3),at.north(5),at.south(5),at.east(5),at.west(5))){
            if(!l.hasChunkAt(q)||!l.getBlockState(q.below()).isSolidRender()||!l.getBlockState(q).isAir()||!l.getBlockState(q.above()).isAir())continue;
            mob.snapTo(Vec3.atBottomCenterOf(q));
            if(!l.noCollision(mob,mob.getBoundingBox())||!l.getEntities(mob,mob.getBoundingBox()).isEmpty())continue;
            if(mob instanceof net.minecraft.world.entity.npc.villager.Villager v&&w.expeditions.length>0){
                if(!C9Residents.prepare(v,id)||!l.addFreshEntity(v))return null;
                w.state.put(key,1);
                return v;
            }
            mob.setPersistenceRequired();mob.setCustomName(Component.literal(id==1||id==3?"Wandering Root Spirit":"World Tree Resident"));
            if(mob instanceof net.minecraft.world.entity.npc.villager.Villager villager){
                var profession=switch(id){
                    case 2->net.minecraft.world.entity.npc.villager.VillagerProfession.FARMER;
                    case 4->net.minecraft.world.entity.npc.villager.VillagerProfession.TOOLSMITH;
                    default->net.minecraft.world.entity.npc.villager.VillagerProfession.CARTOGRAPHER;
                };
                villager.setVillagerData(villager.getVillagerData().withProfession(l.registryAccess(),profession));
                villager.setVillagerDataFinalized(true);
            }
            if(l.addFreshEntity(mob)){w.state.put(key,1);return mob;}
        }
        return null;
    }
}
