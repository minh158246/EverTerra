package com.everterra.next.mining;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Athena and Ares passive resources. Actual post-damage/death events award
 * resources; the pre-damage multiplier functions only read state. Every
 * record is player/world scoped, bounded and removed when the piece is taken off.
 * This module never performs an extra attack or force-loads a marked entity.
 */
public final class OlympianArmor98AthenaAres {
    public static final int MAX_ADAPTATION=5, MAX_FURY=10, MAX_ANALYZED=3;
    private static final int MAX_ADAPT_KEYS=10, MAX_OBSERVATIONS=3;
    private static final Identifier FURY_ATTACK=id("armor98_fury_attack"), FURY_SPEED=id("armor98_fury_attack_speed"),
        FURY_KB=id("armor98_fury_knockback"), BLESS_SPEED=id("armor98_ares_bless_speed");
    private static final DustParticleOptions ATHENA_BLUE=new DustParticleOptions(0x92c6f1,.56f),
        ATHENA_SILVER=new DustParticleOptions(0xdce8f2,.48f), ARES_RED=new DustParticleOptions(0xca253c,.62f);
    private static final Map<ServerPlayer,State> STATES=new WeakHashMap<>();
    private static boolean registered;

    /** Configurable server-side tuning, in ticks and decimal fractions. */
    public record Tuning(int adaptationDuration, double adaptationPerStack, int analysisObserveTicks,
            int analysisDuration, double analyzedDamage, int foresightDuration, int foresightCooldown,
            double foresightReduction, int furyGainCooldown, int furyHold, int furyDecay,
            double furyAttack, double furyAttackSpeed, double furyKnockback, double woundedDamage,
            double criticalDamage, double criticalReduction, double triumphHeal,
            int triumphCooldown, double triumphSpeed, double triumphAttackSpeed,
            int triumphDuration, int triumphBlessingCooldown) {
        public Tuning {
            adaptationDuration=Math.clamp(adaptationDuration,20,2400);
            adaptationPerStack=unit(adaptationPerStack,.04,.10);
            analysisObserveTicks=Math.clamp(analysisObserveTicks,20,400);
            analysisDuration=Math.clamp(analysisDuration,20,2400);
            analyzedDamage=unit(analyzedDamage,.12,.50);
            foresightDuration=Math.clamp(foresightDuration,10,400);
            foresightCooldown=Math.clamp(foresightCooldown,20,2400);
            foresightReduction=unit(foresightReduction,.10,.30);
            furyGainCooldown=Math.clamp(furyGainCooldown,2,40);
            furyHold=Math.clamp(furyHold,20,2400);
            furyDecay=Math.clamp(furyDecay,10,1200);
            furyAttack=unit(furyAttack,.02,.05);
            furyAttackSpeed=unit(furyAttackSpeed,.01,.05);
            furyKnockback=unit(furyKnockback,.03,.06);
            woundedDamage=unit(woundedDamage,.10,.40);
            criticalDamage=Math.max(woundedDamage,unit(criticalDamage,.20,.50));
            criticalReduction=unit(criticalReduction,.15,.40);
            triumphHeal=unit(triumphHeal,.03,.10);
            triumphCooldown=Math.clamp(triumphCooldown,20,1200);
            triumphSpeed=unit(triumphSpeed,.10,.40);
            triumphAttackSpeed=unit(triumphAttackSpeed,.10,.40);
            triumphDuration=Math.clamp(triumphDuration,20,400);
            triumphBlessingCooldown=Math.clamp(triumphBlessingCooldown,20,2400);
        }
        private static double unit(double v,double fallback,double max){return Double.isFinite(v)?Math.clamp(v,0,max):fallback;}
        public static Tuning defaults(){return new Tuning(300,.04,60,300,.12,60,160,.10,6,160,40,
                .02,.01,.03,.10,.20,.15,.03,80,.10,.10,100,300);}
    }
    private static final Logger LOGGER=LoggerFactory.getLogger("everterra_next/athena_ares98");
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    private static volatile Tuning tuning=Tuning.defaults();
    public static Tuning tuning(){return tuning;}
    public static void configure(Tuning value){tuning=Objects.requireNonNull(value);}
    /** Missing/malformed individual config keys retain defaults; invalid file is not overwritten. */
    private static void loadConfig(){
        Path path=FabricLoader.getInstance().getConfigDir().resolve("everterra_armor98_athena_ares.json");
        try{
            JsonObject defaults=GSON.toJsonTree(Tuning.defaults()).getAsJsonObject();
            if(!Files.exists(path)){
                Files.createDirectories(path.getParent());
                Files.writeString(path,GSON.toJson(defaults)+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
                return;
            }
            var raw=JsonParser.parseString(Files.readString(path,StandardCharsets.UTF_8));
            if(!raw.isJsonObject())throw new IllegalArgumentException("Expected an armor tuning JSON object");
            var supplied=raw.getAsJsonObject();
            for(var entry:supplied.entrySet())if(defaults.has(entry.getKey())&&entry.getValue().isJsonPrimitive()&&
                entry.getValue().getAsJsonPrimitive().isNumber()&&Double.isFinite(entry.getValue().getAsDouble())){
                defaults.add(entry.getKey(),entry.getValue());
            }
            configure(GSON.fromJson(defaults,Tuning.class));
        }catch(Exception e){LOGGER.warn("Athena/Ares tuning failed; keeping validated defaults",e);}
    }


    private record Adaptation(int count,long until){}
    private record Observation(int ticks,long last){}
    private static final class Threat {
        final int entity;final UUID uuid;final Vec3 initialPlayer;final long until;
        Vec3 prev;double minPass=Double.POSITIVE_INFINITY;
        Threat(Projectile p,Vec3 player,long now){entity=p.getId();uuid=p.getUUID();prev=p.position();initialPlayer=player;until=now+12;}
    }
    private static final class State {
        ServerLevel level;
        final LinkedHashMap<String,Adaptation> adapt=new LinkedHashMap<>();
        final LinkedHashMap<UUID,Long> analyzed=new LinkedHashMap<>();
        final LinkedHashMap<UUID,Observation> observing=new LinkedHashMap<>();
        Threat threat;
        long lastWarning=-100, foresightUntil, foresightReady;
        int fury,healthBand;long lastGain=-100,lastCombat=-100,nextDecay,healReady,blessingReady,blessingUntil;
        UUID lastVictim;
        double adaptationBonus,furyBonus;
        State(ServerLevel level){this.level=level;}
        void clearAthena(){adapt.clear();analyzed.clear();observing.clear();threat=null;foresightUntil=0;adaptationBonus=0;}
        void clearAres(){fury=healthBand=0;lastCombat=-100;nextDecay=blessingUntil=0;lastVictim=null;furyBonus=0;}
        boolean cooldownsExpired(long now){return now>=foresightReady&&now>=healReady&&now>=blessingReady&&now-lastWarning>=12&&now-lastGain>=tuning.furyGainCooldown();}
    }
    private OlympianArmor98AthenaAres(){}
    private static Identifier id(String path){return Identifier.fromNamespaceAndPath("everterra_next",path);}
    private static long now(ServerPlayer p){return p.level().getGameTime();}
    private static boolean wears(ServerPlayer p,EquipmentSlot slot,net.minecraft.world.item.Item item){
        return p.isAlive()&&!p.isSpectator()&&item!=null&&p.getItemBySlot(slot).is(item);
    }
    private static boolean athena(ServerPlayer p){return wears(p,EquipmentSlot.HEAD,OlympianArmor96.OWLCREST_HELM);}
    private static boolean ares(ServerPlayer p){return wears(p,EquipmentSlot.CHEST,OlympianArmor96.WARBORN_PLATE);}
    private static boolean fullSet(ServerPlayer p){return athena(p)&&ares(p)&&
        wears(p,EquipmentSlot.LEGS,OlympianArmor96.DIVINE_FORGED_GREAVES)&&wears(p,EquipmentSlot.FEET,OlympianArmor96.TALARIA);}
    private static int duration(ServerPlayer p,int ticks){return fullSet(p)?(int)Math.ceil(ticks*1.25):ticks;}
    private static State get(ServerPlayer p){
        var s=STATES.get(p);return s!=null&&s.level==p.level()?s:null;
    }
    private static State state(ServerPlayer p){
        var s=get(p);
        if(s==null){
            var old=STATES.get(p);s=new State(p.level());
            if(old!=null){ // cooldowns survive dimension changes (no resource carry-over)
                long oldNow=old.level.getGameTime(),newNow=p.level().getGameTime();
                s.foresightReady=newNow+Math.max(0,old.foresightReady-oldNow);
                s.healReady=newNow+Math.max(0,old.healReady-oldNow);
                s.blessingReady=newNow+Math.max(0,old.blessingReady-oldNow);
            }
            STATES.put(p,s);
        }
        return s;
    }
    // Deliberately stricter than ordinary skill target validity: ordinary livestock,
    // allies, owned companions and the mod's own summoned creatures do not farm fury.
    private static boolean legitimate(ServerPlayer p,LivingEntity e){
        if(e==p||e.isRemoved()||e.isSpectator()||e.isAlliedTo(p)||p.isAlliedTo(e)||
            OlympianLegendarySkills.isBoundWraith(e)||OlympianMythicSkills.isPrimordialAvatar(e))return false;
        if(e instanceof TamableAnimal pet&&pet.isTame()&&pet.isOwnedBy(p))return false;
        if(e instanceof Player other)return !other.isCreative()&&(!(other instanceof ServerPlayer sp)||!sp.isSpectator())&&p.canHarmPlayer(other);
        return e instanceof Enemy || e instanceof Mob mob&&mob.getTarget()==p;
    }
    private static boolean validLiving(ServerPlayer p,LivingEntity e){return e.isAlive()&&legitimate(p,e)&&OlympianAbilities.valid(p,e);}
    private static boolean supported(DamageSource source) {
        return !source.is(DamageTypes.GENERIC_KILL)&&!source.is(DamageTypes.FELL_OUT_OF_WORLD)&&
            !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)&&!source.is(DamageTypeTags.BYPASSES_EFFECTS);
    }
    private static boolean hostileSource(ServerPlayer p,DamageSource source){
        return supported(source)&&source.getEntity() instanceof LivingEntity enemy&&legitimate(p,enemy);
    }
    private static boolean adaptable(ServerPlayer p,DamageSource source){
        if(!supported(source))return false;
        if(source.getEntity() instanceof LivingEntity enemy)return legitimate(p,enemy);
        return source.is(DamageTypeTags.IS_FIRE)||source.is(DamageTypeTags.IS_EXPLOSION)||
            source.is(DamageTypeTags.IS_FREEZING)||source.is(DamageTypeTags.IS_LIGHTNING);
    }
    private static List<String> adaptKeys(DamageSource source){
        String type=source.getMsgId();
        String bucket=source.is(DamageTypeTags.IS_PROJECTILE)?"projectile":
            source.is(DamageTypeTags.IS_FIRE)?"fire":source.is(DamageTypeTags.IS_EXPLOSION)?"explosion":
            source.is(DamageTypeTags.IS_FREEZING)?"freezing":source.is(DamageTypeTags.IS_LIGHTNING)?"lightning":type;
        if(source.getEntity() instanceof LivingEntity e)return List.of("category:"+bucket,"attacker:"+e.getUUID());
        return List.of("category:"+bucket);
    }
    private static <K,V> void boundedPut(LinkedHashMap<K,V> m,K key,V value,int cap){
        m.remove(key);while(m.size()>=cap)m.remove(m.keySet().iterator().next());m.put(key,value);
    }
    private static int count(Adaptation a,long now){return a==null||a.until<=now?0:a.count;}
    public static int adaptation(ServerPlayer p){
        if(!athena(p))return 0;var s=get(p);if(s==null)return 0;
        long n=now(p);int result=0;for(var a:s.adapt.values())result=Math.max(result,count(a,n));return result;
    }
    public static int adaptation(ServerPlayer p,DamageSource source){
        if(!athena(p)||!adaptable(p,source))return 0;var s=get(p);if(s==null)return 0;
        int out=0;long n=now(p);for(String key:adaptKeys(source))out=Math.max(out,count(s.adapt.get(key),n));return out;
    }
    public static int fury(ServerPlayer p){var s=get(p);return ares(p)&&s!=null?s.fury:0;}
    public static int analyzedCount(ServerPlayer p){var s=get(p);return athena(p)&&s!=null?(int)s.analyzed.values().stream().filter(v->v>now(p)).count():0;}
    public static boolean analyzed(ServerPlayer p,LivingEntity e){var s=get(p);return athena(p)&&s!=null&&s.analyzed.getOrDefault(e.getUUID(),0L)>now(p);}
    public static boolean foresightTracking(ServerPlayer p){var s=get(p);return athena(p)&&s!=null&&s.threat!=null;}
    public static boolean foresightActive(ServerPlayer p){var s=get(p);return athena(p)&&s!=null&&now(p)<s.foresightUntil;}
    public static boolean warBlessingActive(ServerPlayer p){var s=get(p);return ares(p)&&s!=null&&now(p)<s.blessingUntil;}

    /** Compose with other armor factors in the single root damage pipeline. */
    public static float incomingFactor(ServerPlayer p,DamageSource source,float amount){
        if(amount<=0||!Float.isFinite(amount)||!supported(source))return 1f;
        var c=tuning;double factor=1;
        if(athena(p)&&adaptable(p,source))factor*=1-Math.min(.50,adaptation(p,source)*c.adaptationPerStack());
        if(foresightActive(p))factor*=1-c.foresightReduction();
        if(ares(p)&&p.getHealth()<p.getMaxHealth()*.25f)factor*=1-c.criticalReduction();
        return (float)Math.clamp(factor,.40,1);
    }
    public static float outgoingFactor(ServerPlayer p,LivingEntity target,DamageSource source,float amount){
        if(amount<=0||!Float.isFinite(amount)||!supported(source)||!validLiving(p,target))return 1f;
        var c=tuning;double factor=1;
        if(analyzed(p,target))factor*=1+c.analyzedDamage();
        // Fury attack damage is applied via the real attribute; do not count it twice.
        if(ares(p)&&source.is(DamageTypes.PLAYER_ATTACK)){
            double hp=p.getHealth()/Math.max(1f,p.getMaxHealth());
            if(hp<.25)factor*=1+c.criticalDamage();
            else if(hp<.50)factor*=1+c.woundedDamage();
        }
        return (float)Math.clamp(factor,1,2.0);
    }
    private static void learnDefense(ServerPlayer p,State s,DamageSource source){
        long n=now(p);int before=adaptation(p);int add=1;
        if(fullSet(p)){s.adaptationBonus+=.15;if(s.adaptationBonus>=1){add++;s.adaptationBonus-=1;}}
        for(String key:adaptKeys(source)){
            int old=count(s.adapt.get(key),n);
            boundedPut(s.adapt,key,new Adaptation(Math.min(MAX_ADAPTATION,old+add),n+duration(p,tuning.adaptationDuration())),MAX_ADAPT_KEYS);
        }
        int after=adaptation(p);
        if(after>before){
            p.level().sendParticles(ATHENA_BLUE,p.getX(),p.getY()+1.75,p.getZ(),after==MAX_ADAPTATION?8:3,.29,.08,.29,.01);
            if(after==MAX_ADAPTATION){
                ArmorSounds96.play(p,0,.54f);
                owlGlyph(p.level(),p.getEyePosition().subtract(p.getLookAngle().scale(.48)).add(0,.38,0),p.getLookAngle());
            }
        }
    }
    private static void owlGlyph(ServerLevel l,Vec3 c,Vec3 forward){
        Vec3 flat=new Vec3(forward.x,0,forward.z);
        if(flat.lengthSqr()<.01)flat=new Vec3(0,0,1);else flat=flat.normalize();
        Vec3 h=new Vec3(flat.z,0,-flat.x);
        // A brief small open-wing/eye silhouette, not a giant magic disc.
        for(int sign:new int[]{-1,1})for(int k=0;k<6;k++){
            double t=k/5.;Vec3 q=c.add(h.scale(sign*(.10+.43*t))).add(0,.15*Math.sin(t*Math.PI)+.10*t,0);
            l.sendParticles(k%2==0?ATHENA_BLUE:ATHENA_SILVER,q.x,q.y,q.z,1,0,0,0,0);
        }
        for(int sign:new int[]{-1,1}){Vec3 q=c.add(h.scale(sign*.09)).add(0,.07,0);l.sendParticles(ATHENA_SILVER,q.x,q.y,q.z,1,0,0,0,0);}
    }
    private static void analyze(ServerPlayer p,State s,LivingEntity e){
        long t=now(p);UUID key=e.getUUID();
        boolean fresh=s.analyzed.getOrDefault(key,0L)<=t;
        boundedPut(s.analyzed,key,t+duration(p,tuning.analysisDuration()),MAX_ANALYZED);
        s.observing.remove(key);
        if(fresh&&p.hasLineOfSight(e))owlGlyph(p.level(),e.position().add(0,e.getBbHeight()+.24,0),p.getLookAngle());
    }
    private static void observation(ServerPlayer p,State s,LivingEntity e,int progress){
        if(!validLiving(p,e))return;long t=now(p);UUID id=e.getUUID();
        if(s.analyzed.getOrDefault(id,0L)>t){boundedPut(s.analyzed,id,t+duration(p,tuning.analysisDuration()),MAX_ANALYZED);return;}
        var old=s.observing.get(id);
        int ticks=old==null||t-old.last>40?0:old.ticks;
        // Real observation is awarded only at elapsed time; repeated same-tick
        // damage callbacks cannot instantly analyze a creature.
        if(old!=null&&old.last==t)return;
        int elapsed=old==null?Math.min(progress,10):(int)Math.clamp(t-old.last,1,progress);
        if(ticks+elapsed>=tuning.analysisObserveTicks())analyze(p,s,e);
        else boundedPut(s.observing,id,new Observation(ticks+elapsed,t),MAX_OBSERVATIONS);
    }
    private static void observeLook(ServerLevel level,ServerPlayer p,State s){
        Vec3 look=p.getLookAngle(),eye=p.getEyePosition();
        Mob best=null;double bestScore=-1;
        var candidates=level.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(16,5,16),e->validLiving(p,e)&&e.distanceToSqr(p)<=16*16);
        candidates.sort(Comparator.comparingDouble(e->e.distanceToSqr(p)));
        for(int n=0;n<Math.min(24,candidates.size());n++){Mob e=candidates.get(n);
            Vec3 toward=e.getEyePosition().subtract(eye);double len=toward.length();if(len<.1)continue;
            double dot=look.dot(toward.scale(1/len));if(dot<.91||!p.hasLineOfSight(e))continue;
            double score=dot-len*.006;if(score>bestScore){best=e;bestScore=score;}
        }
        if(best!=null)observation(p,s,best,10);
    }
    private static void blessing(ServerPlayer p,State s){
        long t=now(p);if(t<s.foresightReady||!athena(p))return;
        s.foresightUntil=t+duration(p,tuning.foresightDuration());s.foresightReady=t+tuning.foresightCooldown();s.threat=null;
        ArmorSounds96.play(p,0,.42f);
        p.level().sendParticles(ATHENA_SILVER,p.getX(),p.getY()+1.4,p.getZ(),7,.34,.36,.34,.015);
    }
    private static Vec3 bodyCenter(ServerPlayer p){return p.position().add(0,p.getBbHeight()*.55,0);}
    private static double segmentDistance(Vec3 a,Vec3 b,Vec3 point){
        Vec3 d=b.subtract(a);double len=d.lengthSqr();double q=len<1e-9?0:Math.clamp(point.subtract(a).dot(d)/len,0,1);
        return point.distanceToSqr(a.add(d.scale(q)));
    }
    private static void checkThreat(ServerLevel level,ServerPlayer p,State s,long t){
        Vec3 center=bodyCenter(p);Threat tracked=s.threat;
        if(tracked!=null){
            Entity e=level.getEntity(tracked.entity);
            if(t>tracked.until||!(e instanceof Projectile projectile)||!e.getUUID().equals(tracked.uuid)||e.isRemoved()||
                    !(projectile.getOwner() instanceof LivingEntity owner)||!legitimate(p,owner)||!p.hasLineOfSight(projectile)){
                s.threat=null;
            }else{
                Vec3 current=projectile.position(),velocity=projectile.getDeltaMovement();
                tracked.minPass=Math.min(tracked.minPass,segmentDistance(tracked.prev,current,center));
                // Passing a miss is a real timing event, measured against actual
                // current projectile motion. Require a prior warning and movement.
                if(velocity.lengthSqr()>.025&&center.subtract(current).dot(velocity)<0&&
                    p.position().distanceToSqr(tracked.initialPlayer)>.12&&tracked.minPass<2.8&&tracked.minPass>.20){
                    blessing(p,s);s.threat=null;
                }else tracked.prev=current;
            }
        }
        if(s.threat!=null||t<s.foresightReady||t-s.lastWarning<12||t%2!=0)return;
        Projectile closest=null;double best=Double.POSITIVE_INFINITY;
        var candidates=level.getEntitiesOfClass(Projectile.class,p.getBoundingBox().inflate(12,6,12),
            pr->!pr.isRemoved()&&pr.getOwner() instanceof LivingEntity owner&&legitimate(p,owner));
        candidates.sort(Comparator.comparingDouble(e->e.distanceToSqr(p)));
        for(int n=0;n<Math.min(32,candidates.size());n++){Projectile projectile=candidates.get(n);
            Vec3 v=projectile.getDeltaMovement(),off=center.subtract(projectile.position());double v2=v.lengthSqr();
            if(v2<.035||off.lengthSqr()>144)continue;
            double future=off.dot(v)/v2;if(future<.3||future>6||future>=best)continue;
            Vec3 approach=projectile.position().add(v.scale(future));
            if(approach.distanceToSqr(center)>.85||!p.hasLineOfSight(projectile))continue;
            // Ensure intervening solid geometry actually permits approach.
            if(level.clip(new net.minecraft.world.level.ClipContext(projectile.position(),approach,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getType()!=net.minecraft.world.phys.HitResult.Type.MISS)continue;
            closest=projectile;best=future;
        }
        if(closest!=null){
            s.threat=new Threat(closest,p.position(),t);s.lastWarning=t;
            Vec3 heading=closest.position().subtract(p.getEyePosition());
            if(heading.lengthSqr()>.01){
                Vec3 unit=heading.normalize(),tip=p.getEyePosition().add(unit.scale(.74));
                Vec3 side=new Vec3(unit.z,0,-unit.x);if(side.lengthSqr()<.01)side=new Vec3(1,0,0);else side=side.normalize();
                for(int sign:new int[]{-1,1})for(int j=0;j<4;j++){
                    Vec3 q=tip.add(unit.scale(-j*.085)).add(side.scale(sign*j*.045));
                    level.sendParticles(j%2==0?ATHENA_BLUE:ATHENA_SILVER,q.x,q.y,q.z,1,0,0,0,0);
                }
            }
            ArmorSounds96.play(p,0,.24f);
        }
    }
    private static void set(AttributeInstance a,Identifier key,double amount,AttributeModifier.Operation op){
        if(a==null)return;var old=a.getModifier(key);
        if(amount==0){if(old!=null)a.removeModifier(key);return;}
        if(old==null||Double.compare(old.amount(),amount)!=0||old.operation()!=op){if(old!=null)a.removeModifier(key);a.addTransientModifier(new AttributeModifier(key,amount,op));}
    }
    private static void applyFury(ServerPlayer p,State s,long t){
        var c=tuning;boolean equipped=ares(p);int f=equipped?s.fury:0;
        boolean blessing=equipped&&s.blessingUntil>t;
        set(p.getAttribute(Attributes.ATTACK_DAMAGE),FURY_ATTACK,c.furyAttack()*f,AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p.getAttribute(Attributes.ATTACK_SPEED),FURY_SPEED,c.furyAttackSpeed()*f+(blessing?c.triumphAttackSpeed():0),AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p.getAttribute(Attributes.KNOCKBACK_RESISTANCE),FURY_KB,c.furyKnockback()*f,AttributeModifier.Operation.ADD_VALUE);
        set(p.getAttribute(Attributes.MOVEMENT_SPEED),BLESS_SPEED,blessing?c.triumphSpeed():0,AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }
    private static void gainFury(ServerPlayer p,State s,LivingEntity enemy,int amount,boolean killUpgrade){
        long t=now(p);var c=tuning;s.lastCombat=t;s.nextDecay=t+duration(p,c.furyHold());
        boolean sameKill=killUpgrade&&Objects.equals(s.lastVictim,enemy.getUUID())&&s.lastGain==t;
        if(!sameKill&&t-s.lastGain<c.furyGainCooldown())return;
        int prev=s.fury;
        if(sameKill){amount=Math.max(0,amount-1);}
        else if(fullSet(p)){s.furyBonus+=.15;if(s.furyBonus>=1){amount++;s.furyBonus-=1;}}
        s.lastGain=t;s.lastVictim=enemy.getUUID();s.fury=Math.min(MAX_FURY,s.fury+amount);
        if(s.fury>prev){
            applyFury(p,s,t);
            if(prev==0||s.fury==MAX_FURY){
                ArmorSounds96.play(p,1,.55f);
                p.level().sendParticles(ARES_RED,p.getX(),p.getY()+1.20,p.getZ(),s.fury==MAX_FURY?9:3,.30,.12,.26,.018);
            }
        }
    }
    public static void register(){
        if(registered)return;registered=true;loadConfig();
        ServerLivingEntityEvents.AFTER_DAMAGE.register((target,source,base,taken,blocked)->{
            if(!supported(source))return;
            if(target instanceof ServerPlayer p&&p.isAlive()&&!p.isSpectator()){
                State s=athena(p)||ares(p)?state(p):null;
                if(s!=null&&athena(p)){
                    if(s.threat!=null&&source.getDirectEntity()!=null&&s.threat.uuid.equals(source.getDirectEntity().getUUID())){
                        if(blocked)blessing(p,s);s.threat=null;
                    }
                    if(taken>0&&!blocked&&adaptable(p,source)){
                        learnDefense(p,s,source);
                        if(source.getEntity() instanceof LivingEntity e&&p.hasLineOfSight(e))observation(p,s,e,15);
                    }
                }
                if(s!=null&&ares(p)&&taken>0&&!blocked&&hostileSource(p,source)&&source.getEntity() instanceof LivingEntity e)gainFury(p,s,e,1,false);
            }
            if(!blocked&&taken>0&&source.getEntity() instanceof ServerPlayer attacker&&attacker.isAlive()&&!attacker.isSpectator()&&legitimate(attacker,target)){
                State s=athena(attacker)||ares(attacker)?state(attacker):null;
                if(s!=null&&athena(attacker)&&target.isAlive()&&attacker.hasLineOfSight(target))observation(attacker,s,target,15);
                if(s!=null&&ares(attacker))gainFury(attacker,s,target,1,false);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((target,source)->{
            if(target instanceof ServerPlayer p){
                var s=STATES.remove(p);if(s!=null){s.clearAthena();s.clearAres();applyFury(p,s,now(p));}
            }
            if(!(source.getEntity() instanceof ServerPlayer killer)||!ares(killer)||!supported(source)||!legitimate(killer,target))return;
            State s=state(killer);long t=now(killer);var c=tuning;
            int award=target.getMaxHealth()>=30?2:1;gainFury(killer,s,target,award,true);
            if(t>=s.healReady){s.healReady=t+c.triumphCooldown();killer.heal((float)(killer.getMaxHealth()*c.triumphHeal()));}
            if(s.fury==MAX_FURY&&t>=s.blessingReady){
                s.blessingReady=t+c.triumphBlessingCooldown();s.blessingUntil=t+duration(killer,c.triumphDuration());applyFury(killer,s,t);
                ArmorSounds96.play(killer,1,.60f);
                killer.level().sendParticles(ARES_RED,killer.getX(),killer.getY()+1.3,killer.getZ(),10,.36,.24,.36,.015);
            }
        });
        ServerTickEvents.END_LEVEL_TICK.register(OlympianArmor98AthenaAres::tick);
    }
    private static void tick(ServerLevel level){
        long t=level.getGameTime();
        for(ServerPlayer p:level.players()){
            boolean helmet=athena(p),plate=ares(p);var s=get(p);
            if(!helmet&&!plate){
                // Retain unexpired internal cooldowns across a brief equipment swap,
                // but discard all resources/procs and remove prior modifiers.
                if(s==null&&STATES.containsKey(p))s=state(p);
                if(s==null)continue;
                s.clearAthena();s.clearAres();applyFury(p,s,t);
                if(s.cooldownsExpired(t))STATES.remove(p);
                continue;
            }
            s=state(p);
            if(!helmet)s.clearAthena();
            else{
                s.adapt.values().removeIf(a->a.until<=t);
                s.analyzed.values().removeIf(until->until<=t);
                s.observing.values().removeIf(o->t-o.last>40);
                if(t%10==0)observeLook(level,p,s);
                checkThreat(level,p,s,t);
            }
            if(!plate)s.clearAres();
            else{
                if(s.fury>0&&t>=s.nextDecay){s.fury--;s.nextDecay=t+tuning.furyDecay();}
                int band=p.getHealth()<p.getMaxHealth()*.25f?2:p.getHealth()<p.getMaxHealth()*.50f?1:0;
                if(band==2&&s.healthBand<2){
                    ArmorSounds96.play(p,1,.36f);
                    level.sendParticles(ARES_RED,p.getX(),p.getY()+1.28,p.getZ(),5,.23,.17,.20,.01);
                }
                s.healthBand=band;
            }
            applyFury(p,s,t);
        }
    }
}