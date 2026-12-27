package com.everterra.next.mining;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Passive-only divine forge greaves and Hermes boots. Server gameplay state is
 * bound to a live, actually equipped wearer. Talaria owns only its own Skywalk lease. */
public final class OlympianArmor98ForgeHermes {
    private static final Logger LOG=LoggerFactory.getLogger("everterra_next/forge_hermes");
    private static final Identifier FORGE_KB=id("forge98_knockback"),HERMES_SPEED=id("hermes98_speed");
    public static final int MAX_HEAT=5,MAX_MOMENTUM=100;
    private static final Map<ServerPlayer,State> STATES=new WeakHashMap<>();
    private static final AttachmentType<Boolean> SKYWALK_LEASE=AttachmentRegistry.createPersistent(id("talaria99_skywalk_lease"),Codec.BOOL);
    private static final EquipmentSlot[] REPAIR_SLOTS={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET,EquipmentSlot.MAINHAND,EquipmentSlot.OFFHAND};
    private static boolean registered;
    private static final class State {
        ServerLevel level;
        float heatProgress,combatHeat,momentum;
        int heat;
        long heatAt=-2000,combatAt=-2000,nextHeat=-2000,nextThermal=-2000,nextRepair=-2000,nextTempered=-2000,temperedUntil=-2000,nextTraveler=-2000,travelerUntil=-2000,lastSprint=-2000;
        Vec3 lastPosition;

        double speedBonus;
        State(ServerLevel level){this.level=level;}
        void clearForge(){heat=0;heatProgress=0;combatHeat=0;heatAt=-2000;combatAt=-2000;temperedUntil=-2000;}
        void clearHermes(){momentum=0;lastPosition=null;speedBonus=0;travelerUntil=-2000;lastSprint=-2000;}
    }
    /** Server-local config. Limits prevent bypassing normal movement, damage or resource caps. */
    public static final class Tuning {
        public int heatGenerationCooldownTicks=20,heatIdleTicks=300,heatDecayTicks=100;
        public double heatCombatThreshold=12,heatFireReductionPerStack=.04,heatPhysicalReductionPerStack=.02,furnaceFireReduction=.15;
        public double thermalHeavyHit=8,thermalBonusDamage=3,thermalRadius=2.5;
        public int thermalCooldownTicks=200,thermalFireTicks=40;
        public double durabilityAvoidance=.20,repairFraction=.02,powerfulEnemyHealth=40;
        public int repairCooldownTicks=900;
        public double forgeKnockbackResistance=.20,environmentExplosionReduction=.25,temperedPhysicalReduction=.15,temperedHeavyHit=10;
        public int temperedDurationTicks=80,temperedCooldownTicks=400;
        public double sprintMomentumPerBlock=6.0,maxMomentumPerTick=2.2,momentumDecayPerTick=1.25;
        public int momentumDecayDelayTicks=8;
        public double speedTier0=.10,speedTier25=.20,speedTier50=.30,speedTier75=.40,speedTier100=.50;
        public double slownessDurationReduction=.30,travelerReduction=.35,travelerCost=35;
        public int travelerCooldownTicks=300;
        public double highMomentumAirControl=.018,maxAirSpeed=.58;
    }
    private static Tuning tuning=new Tuning();
    private OlympianArmor98ForgeHermes(){}
    private static Identifier id(String path){return Identifier.fromNamespaceAndPath("everterra_next",path);}
    private static double limit(double v,double def,double min,double max){return Double.isFinite(v)?Math.clamp(v,min,max):def;}
    private static int limit(int v,int min,int max){return Math.clamp(v,min,max);}
    private static void readTuning(){
        final Gson gson=new GsonBuilder().setPrettyPrinting().create();
        Path file=FabricLoader.getInstance().getConfigDir().resolve("everterra_armor98_forge_hermes.json");
        try{
            if(Files.isRegularFile(file)){
                Tuning c=gson.fromJson(Files.readString(file),Tuning.class);
                if(c!=null)tuning=c;
            }else{
                Files.createDirectories(file.getParent());Files.writeString(file,gson.toJson(tuning)+"\n");
            }
        }catch(Exception e){LOG.warn("Could not read Forge/Hermes tuning; using available defaults",e);}
        Tuning c=tuning;
        c.heatGenerationCooldownTicks=limit(c.heatGenerationCooldownTicks,10,200);c.heatIdleTicks=limit(c.heatIdleTicks,60,2400);c.heatDecayTicks=limit(c.heatDecayTicks,20,600);
        c.heatCombatThreshold=limit(c.heatCombatThreshold,12,4,100);c.heatFireReductionPerStack=limit(c.heatFireReductionPerStack,.04,0,.07);c.heatPhysicalReductionPerStack=limit(c.heatPhysicalReductionPerStack,.02,0,.05);c.furnaceFireReduction=limit(c.furnaceFireReduction,.15,0,.25);
        c.thermalHeavyHit=limit(c.thermalHeavyHit,8,4,30);c.thermalBonusDamage=limit(c.thermalBonusDamage,3,0,6);c.thermalRadius=limit(c.thermalRadius,2.5,.5,3.5);c.thermalCooldownTicks=limit(c.thermalCooldownTicks,100,2400);c.thermalFireTicks=limit(c.thermalFireTicks,0,80);
        c.durabilityAvoidance=limit(c.durabilityAvoidance,.20,0,.35);c.repairFraction=limit(c.repairFraction,.02,0,.035);c.powerfulEnemyHealth=limit(c.powerfulEnemyHealth,40,30,200);c.repairCooldownTicks=limit(c.repairCooldownTicks,600,6000);
        c.forgeKnockbackResistance=limit(c.forgeKnockbackResistance,.20,0,.30);c.environmentExplosionReduction=limit(c.environmentExplosionReduction,.25,0,.35);c.temperedPhysicalReduction=limit(c.temperedPhysicalReduction,.15,0,.25);c.temperedHeavyHit=limit(c.temperedHeavyHit,10,5,50);c.temperedDurationTicks=limit(c.temperedDurationTicks,20,160);c.temperedCooldownTicks=limit(c.temperedCooldownTicks,160,2400);
        c.sprintMomentumPerBlock=limit(c.sprintMomentumPerBlock,6,1,10);c.maxMomentumPerTick=limit(c.maxMomentumPerTick,2.2,.5,3);c.momentumDecayPerTick=limit(c.momentumDecayPerTick,1.25,.5,4);c.momentumDecayDelayTicks=limit(c.momentumDecayDelayTicks,0,40);
        c.speedTier0=limit(c.speedTier0,.10,0,.20);c.speedTier25=limit(c.speedTier25,.20,c.speedTier0,.30);c.speedTier50=limit(c.speedTier50,.30,c.speedTier25,.40);c.speedTier75=limit(c.speedTier75,.40,c.speedTier50,.50);c.speedTier100=limit(c.speedTier100,.50,c.speedTier75,.55);
        c.slownessDurationReduction=limit(c.slownessDurationReduction,.30,0,.40);c.travelerReduction=limit(c.travelerReduction,.35,0,.45);c.travelerCost=limit(c.travelerCost,35,25,75);
        c.travelerCooldownTicks=limit(c.travelerCooldownTicks,200,1200);
        c.highMomentumAirControl=limit(c.highMomentumAirControl,.018,0,.025);c.maxAirSpeed=limit(c.maxAirSpeed,.58,.25,.65);
    }
    public static void register(){
        if(registered)return;registered=true;readTuning();
        ServerTickEvents.END_LEVEL_TICK.register(OlympianArmor98ForgeHermes::tick);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(OlympianArmor98ForgeHermes::afterDamage);
        ServerLivingEntityEvents.AFTER_DEATH.register(OlympianArmor98ForgeHermes::afterDeath);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity,source,amount)->
            !(entity instanceof ServerPlayer p&&isFallImmune(p,source)));
        ServerPlayerEvents.JOIN.register(p->reconcileSkywalk(p,true));
        ServerPlayerEvents.LEAVE.register(p->{releaseSkywalk(p,false);STATES.remove(p);});
        // Respawn may copy vanilla abilities into a new entity. Copy our provenance too;
        // reconciliation never revokes permissions whose source was not Talaria.
        ServerPlayerEvents.COPY_FROM.register((old,p,alive)->{
            if(ownsSkywalk(old))p.setAttached(SKYWALK_LEASE,true);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((old,p,alive)->reconcileSkywalk(p,true));
    }
    private static boolean alive(ServerPlayer p){return p.isAlive()&&!p.isSpectator()&&!p.isCreative();}
    private static boolean wears(ServerPlayer p,EquipmentSlot slot,net.minecraft.world.item.Item item){return alive(p)&&item!=null&&p.getItemBySlot(slot).is(item);}
    private static boolean forge(ServerPlayer p){return wears(p,EquipmentSlot.LEGS,OlympianArmor96.DIVINE_FORGED_GREAVES);}
    private static boolean hermes(ServerPlayer p){return wears(p,EquipmentSlot.FEET,OlympianArmor96.TALARIA);}
    /** Native flight permission is shared; only acquire a lease when mayfly was false.
     * Persistent provenance survives autosave, abnormal disconnect and respawn.
     * Creative/spectator mayfly is never ours, even when boots are equipped. */
    private static boolean ownsSkywalk(ServerPlayer p){return p.getAttachedOrElse(SKYWALK_LEASE,false);}
    private static void releaseSkywalk(ServerPlayer p,boolean sync){
        if(!ownsSkywalk(p))return;
        p.removeAttached(SKYWALK_LEASE);
        if(p.isCreative()||p.isSpectator())return;
        var a=p.getAbilities();
        boolean changed=a.mayfly||a.flying;
        a.mayfly=false;a.flying=false;
        // Remove any accumulated fall distance at release, not future fall damage.
        p.resetFallDistance();
        if(changed&&sync)p.onUpdateAbilities();
    }
    private static void reconcileSkywalk(ServerPlayer p,boolean sync){
        var a=p.getAbilities();
        if(p.isCreative()||p.isSpectator()){
            if(ownsSkywalk(p))p.removeAttached(SKYWALK_LEASE);
            return;
        }
        if(!hermes(p)){releaseSkywalk(p,sync);return;}
        if(!a.mayfly){
            p.setAttached(SKYWALK_LEASE,true);
            a.mayfly=true;
            if(sync)p.onUpdateAbilities();
        }
        // Existing true mayfly without a lease remains entirely external.
    }
    public static boolean hasTalariaFlight(ServerPlayer p){return hermes(p)&&p.getAbilities().mayfly;}
    public static boolean isTalariaFlying(ServerPlayer p){return hasTalariaFlight(p)&&p.getAbilities().flying;}
    public static boolean isFallImmune(ServerPlayer p,DamageSource source){
        return hermes(p)&&source.is(DamageTypeTags.IS_FALL)&&appropriate(source);
    }
    private static boolean full(ServerPlayer p){return forge(p)&&hermes(p)&&wears(p,EquipmentSlot.HEAD,OlympianArmor96.OWLCREST_HELM)&&wears(p,EquipmentSlot.CHEST,OlympianArmor96.WARBORN_PLATE);}
    private static int duration(ServerPlayer p,int ticks){return full(p)?(int)Math.ceil(ticks*1.25):ticks;}
    private static double generation(ServerPlayer p){return full(p)?1.15:1;}
    private static State state(ServerPlayer p){
        State s=STATES.computeIfAbsent(p,k->new State(p.level()));
        if(s.level!=p.level()){s.clearForge();s.clearHermes();s.level=p.level();}return s;
    }
    private static long now(ServerPlayer p){return p.level().getGameTime();}
    private static boolean appropriate(DamageSource source){
        return !source.is(DamageTypes.FELL_OUT_OF_WORLD)&&!source.is(DamageTypes.GENERIC_KILL)&&!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)&&!source.is(DamageTypeTags.BYPASSES_RESISTANCE);
    }
    /** Known hostile mobs or enemy PvP attacker only. Never allies, owned pets, or own summons. */
    private static boolean hostile(ServerPlayer p,LivingEntity e,boolean requireAlive){
        if(e==p||e.isRemoved()||e.isSpectator()||(requireAlive&&!e.isAlive())||e.isAlliedTo(p)||p.isAlliedTo(e)||OlympianLegendarySkills.isBoundWraith(e)||OlympianMythicSkills.isPrimordialAvatar(e))return false;
        if(e instanceof TamableAnimal tame&&tame.isOwnedBy(p))return false;
        if(e instanceof Player other)return !other.isCreative()&&p.canHarmPlayer(other);
        return e instanceof Enemy || (e instanceof Mob mob&&mob.getTarget()==p);
    }
    private static boolean enemySource(ServerPlayer p,DamageSource source){
        return source.getEntity() instanceof LivingEntity e&&e.level()==p.level()&&hostile(p,e,true);
    }
    private static boolean physical(DamageSource source){
        return !source.is(DamageTypeTags.IS_FIRE)&&!source.is(DamageTypeTags.IS_FALL)&&!source.is(DamageTypeTags.IS_FREEZING)
            &&!source.is(DamageTypes.MAGIC)&&!source.is(DamageTypes.INDIRECT_MAGIC)
            &&(source.getEntity() instanceof LivingEntity||source.is(DamageTypeTags.IS_PROJECTILE)||source.is(DamageTypes.FALLING_BLOCK)||source.is(DamageTypes.FALLING_ANVIL)||source.is(DamageTypes.FALLING_STALACTITE));
    }
    /** Actual accepted post-armor health damage hook. Bounded nonzero multiplier;
     * one traveler charge consumed at most once per cooldown. */
    public static float incomingFactor(ServerPlayer p,DamageSource source,float amount){
        if(!Float.isFinite(amount)||amount<=0||!appropriate(source)||(!forge(p)&&!hermes(p)))return 1;
        if(isFallImmune(p,source))return 0;
        State s=state(p);long t=now(p);double f=1;
        if(forge(p)){
            if(source.is(DamageTypeTags.IS_FIRE))f*=1-Math.min(.60,s.heat*tuning.heatFireReductionPerStack+(s.heat==MAX_HEAT?tuning.furnaceFireReduction:0));
            else if(physical(source)){
                f*=1-Math.min(.35,s.heat*tuning.heatPhysicalReductionPerStack);
                if(t<s.temperedUntil)f*=1-tuning.temperedPhysicalReduction;
            }
            if(source.is(DamageTypeTags.IS_EXPLOSION)&&!(source.getEntity() instanceof Player))f*=1-tuning.environmentExplosionReduction;
        }
        if(hermes(p)){
            if(s.momentum>=MAX_MOMENTUM&&t>=s.nextTraveler&&enemySource(p,source)){
                s.momentum=(float)Math.max(0,s.momentum-tuning.travelerCost);s.nextTraveler=t+tuning.travelerCooldownTicks;s.travelerUntil=t+10;
                f*=1-tuning.travelerReduction;
                ArmorSounds96.play(p,2,.48f);
                p.level().sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.2,p.getZ(),7,.32,.10,.32,.025);
            }
        }
        return (float)Math.clamp(f,.24,1);
    }
    /** Pure outgoing multiplier for the primary contact of a ready thermal hit.
     * Heat is only consumed by a confirmed AFTER_DAMAGE event below. */
    public static float outgoingFactor(ServerPlayer p,LivingEntity target,DamageSource source,float amount){
        if(!forge(p)||!Float.isFinite(amount)||amount<tuning.thermalHeavyHit||!source.is(DamageTypes.PLAYER_ATTACK)||!hostile(p,target,true))return 1;
        State s=state(p);
        if(s.heat<MAX_HEAT||now(p)<s.nextThermal)return 1;
        return (float)(1+Math.min(.40,tuning.thermalBonusDamage/Math.max(1,amount)));
    }
    private static void afterDamage(LivingEntity target,DamageSource source,float base,float taken,boolean blocked){
        if(blocked||taken<=0||!Float.isFinite(taken)||!appropriate(source))return;
        if(target instanceof ServerPlayer p&&forge(p)){
            State s=state(p);long t=now(p);
            boolean fire=source.is(DamageTypeTags.IS_FIRE),combat=enemySource(p,source);
            if(combat){s.combatHeat=(float)Math.min(tuning.heatCombatThreshold*2,s.combatHeat+taken);s.combatAt=t;}
            if(t>=s.nextHeat&&(fire||s.combatHeat>=tuning.heatCombatThreshold)){
                if(!fire)s.combatHeat-= (float)tuning.heatCombatThreshold;
                // Fractional set bonus preserves one gain per event/cooldown.
                s.heatProgress=Math.min(2,s.heatProgress+(float)generation(p));
                while(s.heatProgress>=1){s.heatProgress-=1;gainHeat(p,s);}
                s.nextHeat=t+tuning.heatGenerationCooldownTicks;s.heatAt=t;
            }
            if(combat&&physical(source)&&base>=tuning.temperedHeavyHit&&t>=s.nextTempered){
                s.temperedUntil=t+duration(p,tuning.temperedDurationTicks);s.nextTempered=t+tuning.temperedCooldownTicks;
                p.level().playSound(null,p.blockPosition(),SoundEvents.ANVIL_LAND,SoundSource.PLAYERS,.22f,1.85f);
                forgeSparks(p,8);
            }
        }
        if(source.is(DamageTypes.PLAYER_ATTACK)&&source.getEntity() instanceof ServerPlayer p&&forge(p)&&target.level()==p.level()&&hostile(p,target,false)&&base>=tuning.thermalHeavyHit){
            State s=state(p);long t=now(p);
            if(s.heat==MAX_HEAT&&t>=s.nextThermal){
                s.heat-=2;s.heatAt=t;s.nextThermal=t+tuning.thermalCooldownTicks;
                thermal(p,target);
            }
        }
    }
    private static void gainHeat(ServerPlayer p,State s){
        int old=s.heat;s.heat=Math.min(MAX_HEAT,s.heat+1);if(old==s.heat)return;
        forgeSparks(p,s.heat==MAX_HEAT?7:2);
        if(s.heat==MAX_HEAT)p.level().playSound(null,p.blockPosition(),SoundEvents.ANVIL_LAND,SoundSource.PLAYERS,.27f,1.6f);
    }
    private static void forgeSparks(ServerPlayer p,int count){
        p.level().sendParticles(ParticleTypes.SMALL_FLAME,p.getX(),p.getY()+.55,p.getZ(),Math.min(count,10),.28,.23,.28,.012);
    }
    private static void thermal(ServerPlayer p,LivingEntity primary){
        ServerLevel l=p.level();Vec3 center=primary.position();
        p.level().playSound(null,p.blockPosition(),SoundEvents.FIRE_EXTINGUISH,SoundSource.PLAYERS,.45f,1.35f);
        if(primary.isAlive()&&tuning.thermalFireTicks>0)primary.setRemainingFireTicks(Math.max(primary.getRemainingFireTicks(),tuning.thermalFireTicks));
        // Radial but bounded low-volume hot metallic embers; no block ignition.
        for(int k=0;k<12;k++){
            double a=k*Math.PI/6,r=tuning.thermalRadius*.76;
            l.sendParticles(ParticleTypes.SMALL_FLAME,center.x+Math.cos(a)*r,center.y+.18,center.z+Math.sin(a)*r,1,.03,.08,.03,.018);
        }
        final UUID primaryId=primary.getUUID(); final double radius=tuning.thermalRadius;
        OlympianAbilities.schedule(l,1,()->{
            if(!forge(p)||p.level()!=l||!p.isAlive()||p.position().distanceToSqr(center)>64)return;
            var foes=l.getEntitiesOfClass(Mob.class,new net.minecraft.world.phys.AABB(center.add(-radius,-radius,-radius),center.add(radius,radius,radius)),
              e->!e.getUUID().equals(primaryId)&&hostile(p,e,true)&&e.position().distanceToSqr(center)<=radius*radius&&p.hasLineOfSight(e));
            foes.sort(Comparator.comparingDouble(e->e.position().distanceToSqr(center)));
            for(int i=0;i<Math.min(8,foes.size());i++){
                Mob e=foes.get(i);
                if(tuning.thermalBonusDamage>0)e.hurtServer(l,l.damageSources().inFire(),(float)tuning.thermalBonusDamage);
                if(e.isAlive()&&tuning.thermalFireTicks>0)e.setRemainingFireTicks(Math.max(e.getRemainingFireTicks(),tuning.thermalFireTicks));
            }
        });
    }
    private static void afterDeath(LivingEntity victim,DamageSource source){
        if(victim instanceof ServerPlayer player)releaseSkywalk(player,true);
        if(!(source.getEntity() instanceof ServerPlayer p)||!forge(p)||victim.level()!=p.level()||victim instanceof Player||!hostile(p,victim,false)||victim.getMaxHealth()<tuning.powerfulEnemyHealth||!appropriate(source))return;
        State s=state(p);long t=now(p);if(t<s.nextRepair)return;
        ItemStack damaged=ItemStack.EMPTY;double maxFraction=-1;
        for(var slot:REPAIR_SLOTS){
            ItemStack stack=p.getItemBySlot(slot);
            if(!stack.isDamageableItem()||!stack.isDamaged()||!stack.has(DataComponents.REPAIRABLE))continue;
            double fraction=stack.getDamageValue()/(double)Math.max(1,stack.getMaxDamage());
            if(fraction>maxFraction){maxFraction=fraction;damaged=stack;}
        }
        if(!damaged.isEmpty()&&tuning.repairFraction>0){
            int repair=Math.min(damaged.getDamageValue(),(int)Math.floor(damaged.getMaxDamage()*tuning.repairFraction));
            if(repair>0){damaged.setDamageValue(damaged.getDamageValue()-repair);s.nextRepair=t+tuning.repairCooldownTicks;forgeSparks(p,5);}
        }
    }
    /** Invoked after Unbreaking's real durability-use computation. Ownership
     * uses actual stack identity; copies and unrelated inventory are ignored. */
    public static int durabilityUse(ServerPlayer p,ItemStack stack,int consumption){
        if(consumption<=0||p==null||!forge(p)||stack.isEmpty()||!stack.isDamageableItem())return consumption;
        boolean equipped=false;for(var slot:REPAIR_SLOTS)if(p.getItemBySlot(slot)==stack){equipped=true;break;}
        if(!equipped)return consumption;
        return p.getRandom().nextDouble()<tuning.durabilityAvoidance?0:consumption;
    }
    /** New effect application only. Infinite or high-amplifier effects are
     * not ordinary Slowness; shortening never reapplies an existing effect. */
    public static MobEffectInstance shortenSlowness(ServerPlayer p,MobEffectInstance effect){
        if(!hermes(p)||state(p).momentum<50||effect==null||!effect.is(MobEffects.SLOWNESS)||effect.isInfiniteDuration()||effect.getAmplifier()>2||effect.getDuration()<2)return effect;
        return effect.withScaledDuration((float)(1-tuning.slownessDurationReduction));
    }
    private static void set(AttributeInstance a,Identifier id,double amount,AttributeModifier.Operation op){
        if(a==null)return;var old=a.getModifier(id);
        if(Math.abs(amount)<.0001){if(old!=null)a.removeModifier(id);return;}
        double value=Math.rint(amount*1000)/1000;
        if(old==null||Math.abs(old.amount()-value)>.0001||old.operation()!=op){
            if(old!=null)a.removeModifier(id);a.addTransientModifier(new AttributeModifier(id,value,op));
        }
    }
    private static void tick(ServerLevel l){
        long t=l.getGameTime();
        for(ServerPlayer p:l.players()){
            reconcileSkywalk(p,true);
            State s=state(p);boolean forge=forge(p),hermes=hermes(p);
            if(!forge){s.clearForge();set(p.getAttribute(Attributes.KNOCKBACK_RESISTANCE),FORGE_KB,0,AttributeModifier.Operation.ADD_VALUE);}
            else{
                set(p.getAttribute(Attributes.KNOCKBACK_RESISTANCE),FORGE_KB,tuning.forgeKnockbackResistance,AttributeModifier.Operation.ADD_VALUE);
                int idle=duration(p,tuning.heatIdleTicks),decay=duration(p,tuning.heatDecayTicks);
                if(s.heat>0&&t-s.heatAt>=idle+decay){int lost=(int)Math.min(s.heat,(t-s.heatAt-idle)/decay);s.heat-=lost;s.heatAt+=lost*(long)decay;}
                if(s.combatHeat>0&&t-s.combatAt>=idle)s.combatHeat=0;
                if(s.heat>=4&&t%20==0){
                    if(p.isInWater())l.sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.5,p.getZ(),2,.23,.17,.23,.008);
                    else forgeSparks(p,1);
                }
            }
            if(!hermes){s.clearHermes();set(p.getAttribute(Attributes.MOVEMENT_SPEED),HERMES_SPEED,0,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);}
            else updateHermes(p,s,l,t);
            if(!alive(p)&&!forge&&!hermes){s.clearForge();s.clearHermes();}
        }
    }
    private static void updateHermes(ServerPlayer p,State s,ServerLevel l,long t){
        Vec3 pos=p.position(),prior=s.lastPosition;boolean grounded=p.onGround();
        boolean skywalk=isTalariaFlying(p);
        boolean excluded=p.isInWater()||p.isInLava()||p.isPassenger()||p.isFallFlying()||p.onClimbable();
        Vec3 delta=prior==null?Vec3.ZERO:pos.subtract(prior);
        double travel=Math.hypot(delta.x,delta.z);
        // Teleports and unphysical displacement cannot generate momentum.
        boolean plausible=prior!=null&&travel<=1.15&&Math.abs(delta.y)<=1.25;
        Vec3 view=p.getLookAngle();Vec3 forward=new Vec3(view.x,0,view.z).normalize();
        var input=p.getLastClientInput();
        boolean sprint=p.isSprinting()&&input.forward()&&!input.backward()&&!excluded&&plausible&&travel>=.045&&delta.x*forward.x+delta.z*forward.z>.025;
        boolean running=(grounded||(skywalk&&Math.abs(delta.y)<=.18))&&sprint;
        if(running){
            float previous=s.momentum;
            s.momentum=(float)Math.min(MAX_MOMENTUM,s.momentum+Math.min(tuning.maxMomentumPerTick,travel*tuning.sprintMomentumPerBlock)*generation(p));
            s.lastSprint=t;
            if(previous<MAX_MOMENTUM&&s.momentum>=MAX_MOMENTUM){ArmorSounds96.play(p,2,.40f);l.sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.1,p.getZ(),6,.23,.08,.23,.015);}
        }
        Vec3 v=p.getDeltaMovement();
        if(!grounded&&!skywalk&&!excluded&&sprint&&s.momentum>=50&&v.y>-.8&&t%2==0){
            // Small air-control correction only while actually moving.
            Vec3 horizontal=new Vec3(v.x,0,v.z).add(forward.scale(tuning.highMomentumAirControl));
            if(horizontal.length()>tuning.maxAirSpeed)horizontal=horizontal.normalize().scale(tuning.maxAirSpeed);
            p.setDeltaMovement(horizontal.x,v.y,horizontal.z);p.push(0,0,0);p.connection.send(new ClientboundSetEntityMotionPacket(p));
        }
        if(!running&&t-s.lastSprint>duration(p,tuning.momentumDecayDelayTicks))s.momentum=(float)Math.max(0,s.momentum-tuning.momentumDecayPerTick/(full(p)?1.25:1));
        double speed=s.momentum>=MAX_MOMENTUM?tuning.speedTier100:s.momentum>=75?tuning.speedTier75:s.momentum>=50?tuning.speedTier50:s.momentum>=25?tuning.speedTier25:tuning.speedTier0;
        s.speedBonus+=Math.clamp(speed-s.speedBonus,-.033,.033);
        if(Math.abs(speed-s.speedBonus)<.002)s.speedBonus=speed;
        set(p.getAttribute(Attributes.MOVEMENT_SPEED),HERMES_SPEED,s.speedBonus,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if(running&&s.momentum>=75&&t%7==0)l.sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.10,p.getZ(),1,.055,.03,.055,.005);
        s.lastPosition=pos;
    }
    public static int heat(ServerPlayer p){return forge(p)?state(p).heat:0;}
    public static int momentum(ServerPlayer p){return hermes(p)?Math.min(MAX_MOMENTUM,(int)Math.floor(state(p).momentum)):0;}
    /** Compatibility for old status consumers; Skywalk has no glide timer. */
    public static int glideRemaining(ServerPlayer p){return 0;}
    public static int temperedRemaining(ServerPlayer p){return forge(p)?(int)Math.max(0,state(p).temperedUntil-now(p)):0;}
    public static int travelerProtectionRemaining(ServerPlayer p){return hermes(p)?(int)Math.max(0,state(p).travelerUntil-now(p)):0;}
    public static int thermalCooldownRemaining(ServerPlayer p){return forge(p)?(int)Math.max(0,state(p).nextThermal-now(p)):0;}
    public static int travelerCooldownRemaining(ServerPlayer p){return hermes(p)?(int)Math.max(0,state(p).nextTraveler-now(p)):0;}
}
