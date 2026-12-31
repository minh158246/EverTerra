package com.everterra.next.c9;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Local predators. All persistent identity is in the registered type. No ticket, world scan or boss state. */
public final class C9Wildling extends Monster {
    enum Kind {
        CINDER_NEWT(1.05f,.72f,18,.24,3,3),
        FERRY_WARDEN(.7f,1.86f,24,.21,4,4),
        THORN_HOUND(.8f,.95f,14,.30,3,0),
        RIFT_MITE(.86f,.62f,12,.28,3,1),
        RIME_RAM(1.12f,1.31f,23,.24,4,3),
        TIDE_SKATE(1.32f,.58f,16,.24,3,1),
        SUN_HOPLITE(.79f,1.92f,26,.20,4,6),
        TUSK_BOAR(1.16f,1.15f,28,.24,5,3),
        BRIAR_MANTIS(.8f,1.44f,16,.26,3,1),
        STAR_JACKAL(.89f,1.25f,24,.29,5,2);

        final float width,height;
        final double health,speed,damage,armor;
        Kind(float w,float h,double hp,double speed,double damage,double armor){
            width=w;height=h;health=hp;this.speed=speed;this.damage=damage;this.armor=armor;
        }
        String key(){return name().toLowerCase(java.util.Locale.ROOT);}
    }

    static final List<EntityType<C9Wildling>> TYPES=new ArrayList<>();
    static void register(){
        for(var k:Kind.values()){
            var id=ResourceKey.create(Registries.ENTITY_TYPE,Identifier.parse("everterra_c9:"+k.key()));
            var factory=EntityType.Builder.<C9Wildling>of((t,l)->new C9Wildling(t,l,k),MobCategory.MONSTER)
                .sized(k.width,k.height).clientTrackingRange(7);
            if(k==Kind.CINDER_NEWT)factory.fireImmune();
            var type=Registry.register(BuiltInRegistries.ENTITY_TYPE,id,factory.build(id));
            FabricDefaultAttributeRegistry.register(type,Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH,k.health).add(Attributes.MOVEMENT_SPEED,k.speed)
                .add(Attributes.ATTACK_DAMAGE,k.damage).add(Attributes.ARMOR,k.armor)
                .add(Attributes.FOLLOW_RANGE,20));
            TYPES.add(type);
        }
    }

    final Kind kind;
    private int recovery;
    private C9Wildling(EntityType<C9Wildling> t,Level l,Kind k){
        super(t,l);
        kind=k;
        if(!swimmer())goalSelector.addGoal(0,new FloatGoal(this));
        if(k==Kind.THORN_HOUND||k==Kind.RIFT_MITE||k==Kind.STAR_JACKAL)
            goalSelector.addGoal(1,new LeapAtTargetGoal(this,k==Kind.RIFT_MITE?.48f:.35f));
        goalSelector.addGoal(2,new MeleeAttackGoal(this,1.08,false));
        goalSelector.addGoal(5,new WaterAvoidingRandomStrollGoal(this,.8));
        goalSelector.addGoal(6,new LookAtPlayerGoal(this,Player.class,8));
        goalSelector.addGoal(7,new RandomLookAroundGoal(this));
        targetSelector.addGoal(1,new NearestAttackableTargetGoal<>(this,Player.class,true));
    }
    private boolean swimmer(){return kind==Kind.TIDE_SKATE||kind==Kind.CINDER_NEWT;}
    @Override public boolean canBreatheUnderwater(){return kind==Kind.TIDE_SKATE||super.canBreatheUnderwater();}

    @Override protected void customServerAiStep(ServerLevel level){
        super.customServerAiStep(level);
        if(recovery>0)recovery--;
        var prey=getTarget();
        boolean swimming=(kind==Kind.TIDE_SKATE&&isInWater())||(kind==Kind.CINDER_NEWT&&isInLava());
        if(swimming){
            // Three-dimensional pursuit only in the creature's own fluid. MeleeAttackGoal owns hits.
            var dir=prey!=null&&getSensing().hasLineOfSight(prey)
                ?prey.position().subtract(position()).normalize().scale(.17)
                :new Vec3(.04*Math.cos(tickCount*.04),.028*Math.sin(tickCount*.07),.04*Math.sin(tickCount*.04));
            setDeltaMovement(getDeltaMovement().scale(.64).add(dir).add(0,.035,0));
        }
        if(prey==null||recovery!=0||!onGround()||!getSensing().hasLineOfSight(prey))return;
        double d=distanceToSqr(prey);
        if(d>=12&&d<49&&(kind==Kind.RIME_RAM||kind==Kind.TUSK_BOAR)){
            var heading=prey.position().subtract(position()).multiply(1,0,1).normalize();
            push(heading.scale(kind==Kind.TUSK_BOAR?.68:.51).add(0,.14,0));
            recovery=70;
        }else if(kind==Kind.RIFT_MITE&&d<9){
            var side=prey.position().subtract(position()).cross(new Vec3(0,1,0)).normalize();
            push(side.scale(random.nextBoolean()?.38:-.38).add(0,.17,0));recovery=42;
        }
    }
    @Override public boolean doHurtTarget(ServerLevel level,Entity target){
        if(!(target instanceof Player player)||!super.doHurtTarget(level,target))return false;
        switch(kind){
            case CINDER_NEWT -> player.igniteForSeconds(1);
            case FERRY_WARDEN -> player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,50));
            case THORN_HOUND -> {if(player.isSprinting())player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,24));}
            case RIME_RAM -> player.setTicksFrozen(Math.min(player.getTicksRequiredToFreeze(),player.getTicksFrozen()+65));
            case TIDE_SKATE -> {if(player.isInWater())player.push(0,-.14,0);}
            case TUSK_BOAR,SUN_HOPLITE -> player.push(player.position().subtract(position()).normalize().scale(kind==Kind.SUN_HOPLITE?.36:.54).add(0,.12,0));
            case BRIAR_MANTIS -> player.addEffect(new MobEffectInstance(MobEffects.POISON,35));
            case STAR_JACKAL -> {player.addEffect(new MobEffectInstance(MobEffects.GLOWING,90));heal(1);}
            default -> { }
        }
        return true;
    }
}
