package com.everterra.next.c9;

import net.minecraft.server.level.*;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.*;
import com.everterra.next.mining.StormveinWorld;

final class C9Environment {
    static void apply(ServerLevel l,C9World w,ServerPlayer p,int id,long tick){
        var rule=w.layout.layer(id).rule();long age=tick+p.getId()*19L;
        var pos=p.blockPosition();int x=pos.getX()-w.tree.x(),z=pos.getZ()-w.tree.z();
        long distance=(long)x*x+(long)z*z;
        int radius=w.layout.settings.realmRadius();
        // Branch districts receive ambience, gravity and inhabitants, without
        // extending island damage, hostile spawns or lightning into the void.
        boolean safe=distance<400||distance>(long)radius*radius&&!Frontier.naturalGround(w,l,id,pos);
        if(!p.onGround()&&p.getDeltaMovement().y<0&&!p.isFallFlying()&&!p.isInWater()&&rule.gravityProfile()<1){
            p.push(0,.08*(1-rule.gravityProfile()),0);p.syncVelocity=true;
            if(rule.gravityProfile()<.8)p.resetFallDistance();
        }
        if(id==5)C9OceanBridge.tick(l,w,p,tick);
        C9DistrictPopulation.tick(l,w,p,id,tick);
        if(age%16==0){
            var particle=switch(rule.weatherProfile()){
                case "ash"->ParticleTypes.ASH;case "soul"->ParticleTypes.SOUL;
                case "rift"->ParticleTypes.REVERSE_PORTAL;case "thunder"->ParticleTypes.SNOWFLAKE;
                case "tide"->ParticleTypes.FALLING_WATER;case "storm"->ParticleTypes.ELECTRIC_SPARK;
                case "spores"->ParticleTypes.CRIMSON_SPORE;case "pollen"->ParticleTypes.CHERRY_LEAVES;
                case "stars"->ParticleTypes.END_ROD;default->ParticleTypes.HAPPY_VILLAGER;};
            var cycle=C9RealmCycle.sample(w.layout.layer(id),w.tree.x(),w.tree.z(),tick);
            float strength=cycle.intensity();
            l.sendParticles(particle,p.getX(),p.getY()+2,p.getZ(),1+Math.round(5*strength),
                2+3*strength,1+strength,2+3*strength,.005+.02*strength);
        }
        if(age%360==0){
            var cue=C9Sounds.cue("realm_"+id);
            float strength=C9RealmCycle.sample(w.layout.layer(id),w.tree.x(),w.tree.z(),tick).intensity();
            if(cue!=null)l.playSound(null,pos,cue,SoundSource.AMBIENT,.32f+.26f*strength,1);
        }
        // Persistent realm sap reserve is restored by sigils and guardian victories.
        // Its healing/particles only occur near real sapwood, not globally.
        int sap=w.state.get("sap:"+id,35);
        if(age%100==0&&l.getBlockState(pos.below()).is(C9.SAPWOOD)&&sap>=50&&!p.isCreative()){
            p.heal(sap>=75?2:1);
            l.sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+.3,p.getZ(),4,.35,.2,.35,.01);
        }
        if(age%400==0){
            var sound=BuiltInRegistries.SOUND_EVENT.getValue(Identifier.parse(rule.musicProfile()));
            if(sound!=null)l.playSound(null,pos,sound,SoundSource.AMBIENT,.32f,.82f);
        }
        if(safe||p.isCreative())return;
        if(age%80==0){
            if((id==0||id==1&&l.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.SOUL_SAND))
                && !p.fireImmune())p.hurtServer(l,id==0?l.damageSources().onFire():l.damageSources().magic(),(float)rule.damage());
            if(id==8&&p.isInWater())p.heal(w.state.get("vitality",60)>50?2:1);
        }
        if((id==4||id==6)&&age%360==0&&l.hasChunkAt(pos.east(8))
           &&C9RealmCycle.sample(w.layout.layer(id),w.tree.x(),w.tree.z(),tick).intensity()>=.6f)
            StormveinWorld.summon(l,null,p.position().add(8,0,0));
        if(age%320==0&&l.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS)&&l.getDifficulty()!=net.minecraft.world.Difficulty.PEACEFUL){
            var type=BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(rule.mobSet()));
            if(type==null||l.getEntitiesOfClass(Mob.class,new AABB(pos).inflate(32),mob->true).size()>=5)return;
            var test=pos.offset((age/320%2==0?12:-12),5,5);
            if(!l.hasChunkAt(test))return;
            for(int k=0;k<13;k++,test=test.below()){
                if(id==5?!l.getFluidState(test).isEmpty():l.getBlockState(test.below()).isSolidRender()&&l.getBlockState(test).isAir()){
                    var e=type.create(l,EntitySpawnReason.NATURAL);
                    if(e instanceof Mob m){
                        m.snapTo(Vec3.atBottomCenterOf(test));
                        if(l.noCollision(m,m.getBoundingBox()))l.addFreshEntity(m);
                    }
                    break;
                }
            }
        }
    }
}
