package com.everterra.next.boss;
import com.everterra.next.EverTerraNext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
import java.util.*;
import static com.everterra.next.boss.BossGeometry.*;
/** One authoritative cast timeline. Clients only observe synchronized pose and cue state. */
public final class OlympusBossEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ATTACK=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> ORIGIN=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<BlockPos> TARGET=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> INTRO=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> RITUAL=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> STAGGER=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TRANSITION=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> TX=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TY=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TZ=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> EFFECT=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.INT);
    // Minecraft clamps the vanilla maximum-health attribute at 1024. A local vitality reserve
    // receives the already-mitigated damage before the vanilla body, not before armor or resistance.
    private static final EntityDataAccessor<Float> RESERVE=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<BlockPos> SWAP_FROM=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<BlockPos> SWAP_TO=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.BLOCK_POS);
    // Staggered physical drops: immutable per-object server target, independently synchronized.
    private static final EntityDataAccessor<Integer> GEAR_MASK=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.INT);
    private static final List<EntityDataAccessor<BlockPos>> GEAR_POSITIONS=List.of(
        SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.BLOCK_POS),
        SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.BLOCK_POS),
        SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.BLOCK_POS),
        SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.BLOCK_POS));
    private static final EntityDataAccessor<Integer> CHAOS_MASK=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CHAOS_SEED=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> INSTABILITY=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.INT);
    private static final List<EntityDataAccessor<BlockPos>> CHAOS_POSITIONS=java.util.stream.IntStream.range(0,ChaosOriginLaw.MAX_LOCKS).mapToObj(k->SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.BLOCK_POS)).toList();
    private static final EntityDataAccessor<Integer> CHAOS_SHIFT=SynchedEntityData.defineId(OlympusBossEntity.class,EntityDataSerializers.INT);
    private Vec3 chaosShiftDestination; private int chaosShiftCooldown;
    private boolean chaosUltimateUsed;
    private final Map<UUID,Integer> decayStacks=new HashMap<>();
    private int chaosResistanceType=-1,chaosResistanceStacks,chaosResistanceUntil;
    private final Set<UUID> redirected=new HashSet<>();
    private record TemporalHold(Vec3 point,int until){}
    private record PausedArrow(AbstractArrow arrow,Vec3 velocity){}
    private final Map<UUID,TemporalHold> temporalHolds=new HashMap<>();
    private final Map<UUID,PausedArrow> pausedArrows=new LinkedHashMap<>();
    private final Map<UUID,Vec3> loopAnchors=new HashMap<>();
    private int acceleratedUntil;
    private final Map<UUID,Integer> rhythm=new HashMap<>();
    private Vec3 anchorPosition,swapPlayerPosition,phantomPosition;
    private float anchorHP;
    private int castSequence;
    private final ServerBossEvent bar=new ServerBossEvent(UUID.randomUUID(),Component.literal("Olympus"),BossEvent.BossBarColor.RED,BossEvent.BossBarOverlay.PROGRESS);
    private final int[] cooldowns=new int[24], skillUses=new int[24];
    private final ArrayDeque<Integer> recentSkills=new ArrayDeque<>();
    private boolean lastFarCast;
    private final Map<UUID,Double> contribution=new HashMap<>();
    private final Map<UUID,Vec3> lawMobPast=new HashMap<>();
    private final Map<UUID,ArrayDeque<Vec3>> history=new HashMap<>();
    private final Map<UUID,Integer> hits=new HashMap<>();
    private final Map<UUID,Float> damageTotals=new HashMap<>();
    private final Map<UUID,Integer> hitWindow=new HashMap<>(),equilibrium=new HashMap<>();
    private float channelDamage;
    private final Set<UUID> participants=new HashSet<>();
    private UUID owner,lockedPlayer,acquiredTarget,rangedThreat;
    private BlockPos home=BlockPos.ZERO;
    private boolean debug=true,creativePreview=false,configured=false,settled=false;
    private int idleTicks=16,absence,combatTicks,stagger,poise,poiseLock,last=-1,confirmedHits;
    private int lastEncounterHurtCue=-1000,lastEncounterMovementCue=-1000;
    private boolean damageInProgress;
    private DamageSource pendingDeath;
    private Vec3 lastOrigin,lastTarget;
    private int lastBlade=-1;
    private Vec3 steering=Vec3.ZERO; private double orbitDirection=1; private double chaosTurnStep;
    private int threatTicks,stalledTicks,routeTicks;
    private Vec3 lastPursuitPosition;
    public int detectionRange(){return isChaos()?192:160;}
    public UUID acquiredTarget(){return acquiredTarget;}
    public OlympusBossEntity(EntityType<? extends PathfinderMob> t, Level level){super(t,level);setPersistenceRequired();xpReward=100;}
    public static AttributeSupplier.Builder attributes(boolean chaos){return Mob.createMobAttributes()
        .add(Attributes.MAX_HEALTH,1024).add(Attributes.ARMOR,chaos?30:26)
        .add(Attributes.ARMOR_TOUGHNESS,chaos?18:14).add(Attributes.KNOCKBACK_RESISTANCE,chaos?.95:.85)
        .add(Attributes.MOVEMENT_SPEED,chaos?.28:.26).add(Attributes.ATTACK_DAMAGE,chaos?27:22)
        .add(Attributes.FOLLOW_RANGE,chaos?192:160);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(PHASE,1);b.define(ATTACK,-1);b.define(AGE,0);b.define(ORIGIN,BlockPos.ZERO);b.define(TARGET,BlockPos.ZERO);b.define(TRANSITION,0);b.define(STAGGER,0);b.define(INTRO,0);b.define(RITUAL,BlockPos.ZERO);b.define(TX,.5f);b.define(TY,0f);b.define(TZ,.5f);b.define(EFFECT,0);b.define(RESERVE,0f);b.define(SWAP_FROM,BlockPos.ZERO);b.define(SWAP_TO,BlockPos.ZERO);b.define(GEAR_MASK,0);for(var key:GEAR_POSITIONS)b.define(key,BlockPos.ZERO);b.define(CHAOS_MASK,0);b.define(CHAOS_SEED,0);b.define(INSTABILITY,0);b.define(CHAOS_SHIFT,0);for(var key:CHAOS_POSITIONS)b.define(key,BlockPos.ZERO);}
    public boolean isChaos(){return getType()==OlympusBosses.CHAOS;}
    public float effectiveMaxHealth(){return isChaos()?2500f:1650f;}
    public float effectiveHealth(){return getHealth()+entityData.get(RESERVE);}
    public float reserveHealth(){return entityData.get(RESERVE);}
    public void debugEffectiveHealth(float health){if(debug)setEffectiveHealth(health);}
    private void setEffectiveHealth(float total){
        float clamped=Math.clamp(total,0,effectiveMaxHealth()),body=Math.min(clamped,getMaxHealth());
        super.setHealth(body);entityData.set(RESERVE,Math.max(0,clamped-body));
    }
    @Override public void setHealth(float requested){
        // Called by vanilla actuallyHurt after all damage processing. Preserve the real vanilla
        // body health until reserve is spent; any surplus damage immediately continues into it.
        if(damageInProgress&&requested<getHealth()){
            float reserve=entityData.get(RESERVE),spent=Math.min(reserve,getHealth()-requested);
            if(spent>0){entityData.set(RESERVE,reserve-spent);requested+=spent;}
        }
        super.setHealth(requested);
    }
    private int phaseArmor(){return (isChaos()?30:26)-((phase()-1)/2)*2;}
    public int phase(){return entityData.get(PHASE);}
    public int attackIndex(){return entityData.get(ATTACK);}
    public int attackTick(){return entityData.get(AGE);}
    public int introTicks(){return entityData.get(INTRO);}
    public int introDuration(){return isChaos()?112:80;}
    public Vec3 ritualAnchor(){return center(entityData.get(RITUAL)).add(0,1,0);}
    public Vec3 ritualOrigin(){return ritualAnchor();}
    public int[] activeSkillIndices(){return isChaos()?ChaosOriginLaw.indices():new int[]{0,1,2,3,4,5,6,7,8,9};}
    private boolean enabledSkill(int i){return i>=0&&i<skills().length;}
    public void configureRitual(BlockPos origin){entityData.set(RITUAL,origin.immutable());}
    public boolean guardActive(){
        if(introTicks()>0||staggerTicks()>0||transitionTicks()>0||!isAlive())return false;
        if(isChaos())return !isCasting()||attackTick()<windupTicks()+activeTicks();
        return isCasting()&&attackTick()<windupTicks();
    }
    private boolean frontal(DamageSource source){
        Entity attacker=source.getEntity();if(attacker==null)return false;
        Vec3 offset=attacker.position().subtract(position());
        return distance(attacker.position(),position())>.4&&flat(offset).dot(attackDirection())>=Math.cos(Math.toRadians(55));
    }
    public int staggerTicks(){return entityData.get(STAGGER);}
    public int transitionTicks(){return entityData.get(TRANSITION);}
    private BossSkill[] skills(){return isChaos()?BossSkill.CHAOS:BossSkill.CRONUS;}
    private BossSkill skill(){int i=attackIndex();return i>=0&&i<skills().length?skills()[i]:null;}
    public int attackDuration(){return skill()==null?0:skill().duration();}
    public int windupTicks(){return skill()==null?0:skill().windup();}
    public int activeTicks(){return skill()==null?0:skill().active();}
    public boolean isCasting(){return attackIndex()>=0;}
    private static Vec3 center(BlockPos p){return new Vec3(p.getX()+.5,p.getY(),p.getZ()+.5);}
    public Vec3 attackOrigin(){return center(entityData.get(ORIGIN));}
    public Vec3 attackTarget(){var b=entityData.get(TARGET);return new Vec3(b.getX()+entityData.get(TX),b.getY()+entityData.get(TY),b.getZ()+entityData.get(TZ));}
    private void setAttackTarget(Vec3 p){var b=BlockPos.containing(p);entityData.set(TARGET,b);entityData.set(TX,(float)(p.x-b.getX()));entityData.set(TY,(float)(p.y-b.getY()));entityData.set(TZ,(float)(p.z-b.getZ()));}
    public Vec3 gearTarget(int k){return (entityData.get(GEAR_MASK)&(1<<k))!=0?center(entityData.get(GEAR_POSITIONS.get(k))):null;}
    public Vec3[] gearTargets(){Vec3[] a=new Vec3[4];for(int k=0;k<a.length;k++)a[k]=gearTarget(k);return a;}
    public ChronosLaw.Zone[] lawZones(int i,int beat){return i==1?ChronosLaw.gearZone(gearTarget(beat)):ChronosLaw.zones(i,beat,attackOrigin(),attackTarget(),attackDirection());}
    public int chaosShift(){return entityData.get(CHAOS_SHIFT);}
    public int chaosSeed(){return entityData.get(CHAOS_SEED);}
    public int instability(){return entityData.get(INSTABILITY);}
    public Vec3 chaosTarget(int k){return (entityData.get(CHAOS_MASK)&(1<<k))!=0?center(entityData.get(CHAOS_POSITIONS.get(k))):null;}
    public Vec3[] chaosTargets(){Vec3[] p=new Vec3[ChaosOriginLaw.MAX_LOCKS];for(int k=0;k<p.length;k++)p[k]=chaosTarget(k);return p;}
    public ChaosOriginLaw.Zone[] chaosZones(int i,int beat){return ChaosOriginLaw.zones(i,beat,attackOrigin(),attackTarget(),attackDirection(),chaosTargets(),chaosSeed());}
    public int effectCount(){return entityData.get(EFFECT);}
    public boolean counterTriggered(){return !isChaos()&&attackIndex()==5&&effectCount()>0;}
    public boolean anchorTriggered(){return !isChaos()&&attackIndex()==4&&effectCount()>0;}
    public Vec3 swapOrigin(){return center(entityData.get(SWAP_FROM));}
    public Vec3 swapDestination(){return center(entityData.get(SWAP_TO));}
    public Vec3 attackDirection(){return flat(attackTarget().subtract(attackOrigin()));}
    public int confirmedHits(){return confirmedHits;}
    public boolean debug(){return debug;}
    public boolean creativePreview(){return creativePreview;}
    public void markCreativePreview(){if(!debug)throw new IllegalStateException("Creative preview must be rewardless");creativePreview=true;xpReward=0;}
    public boolean previewOwnedBy(UUID player){return creativePreview&&player.equals(owner);}
    public boolean dismissCreativePreview(UUID player){if(!previewOwnedBy(player))return false;cancelCast();discard();return true;}
    public BlockPos home(){return home;}
    public String title(){return isChaos()?"Chaos, The Uncreated Origin":"Chronos, Primordial Time";}
    @Override public boolean removeWhenFarAway(double d){return false;}
    @Override public void checkDespawn(){} // encounters manage their own reset (including peaceful).
    @Override public boolean canBeAffected(MobEffectInstance e){return !e.is(MobEffects.SLOWNESS)&&!e.is(MobEffects.WEAKNESS)&&super.canBeAffected(e);}
    @Override public void startSeenByPlayer(ServerPlayer p){super.startSeenByPlayer(p);bar.addPlayer(p);}
    @Override public void stopSeenByPlayer(ServerPlayer p){super.stopSeenByPlayer(p);bar.removePlayer(p);}
    @Override public void onRemoval(Entity.RemovalReason reason){bar.removeAllPlayers();super.onRemoval(reason);}
    public void configure(BlockPos center,UUID summoner,boolean test){
        home=center.immutable();owner=summoner;debug=test;configured=true;setEffectiveHealth(effectiveMaxHealth());setPersistenceRequired();entityData.set(INTRO,introDuration());entityData.set(RITUAL,home);
        bar.setColor(isChaos()?BossEvent.BossBarColor.PURPLE:BossEvent.BossBarColor.RED);
        bar.setName(Component.literal(title()));bar.setProgress(1);
        if(summoner!=null)participants.add(summoner);
        if(isChaos())setNoGravity(true);
    }
    private boolean inArenaPlayer(ServerPlayer p){
        return p.level()==level()&&p.isAlive()&&!p.isSpectator()&&!p.isCreative()
            &&inArena(p.position())&&distance(p.position(),position())<=detectionRange();
    }
    private boolean eligible(ServerPlayer p){return inArenaPlayer(p)&&(creativePreview?p.getUUID().equals(owner):debug||participants.contains(p.getUUID()));}
    private List<ServerPlayer> targets(ServerLevel level){
        // Widen pursuit of actual duel participants, not automatic hostility toward distant bystanders.
        if(!debug&&participants.size()<4){var nearby=new ArrayList<>(level.getPlayers(p->inArenaPlayer(p)&&distance(p.position(),center(home))<=32&&Math.abs(p.getY()-home.getY())<=12,16));nearby.sort(Comparator.comparingDouble(this::distanceToSqr));for(var p:nearby)if(participants.size()<4)participants.add(p.getUUID());}
        return level.getPlayers(this::eligible,debug?16:4);
    }
    private ServerPlayer chooseTarget(List<ServerPlayer> players){
        if(threatTicks>0&&rangedThreat!=null)for(var p:players)if(p.getUUID().equals(rangedThreat))return p;
        return players.stream().min(Comparator.comparingDouble(p->distanceToSqr(p)-Math.min(100,contribution.getOrDefault(p.getUUID(),0.0)*.1)-(p.getUUID().equals(acquiredTarget)?25:0))).orElse(null);
    }
    private void acquire(ServerPlayer p){
        UUID id=p==null?null:p.getUUID();
        if(!Objects.equals(acquiredTarget,id)){acquiredTarget=id;stalledTicks=routeTicks=0;lastPursuitPosition=null;lastFarCast=false;getNavigation().stop();}
    }
    private void remember(List<ServerPlayer> players){

        var alive=new HashSet<UUID>();
        for(var p:players){var id=p.getUUID();alive.add(id);var h=history.computeIfAbsent(id,k->new ArrayDeque<>());h.addLast(p.position());while(h.size()>65)h.removeFirst();}
        history.keySet().retainAll(alive);
    }
    private Vec3 past(ServerPlayer p,int ticks){var h=history.get(p.getUUID());if(h==null||h.isEmpty())return p.position();var it=h.descendingIterator();Vec3 result=p.position();for(int n=0;n<=ticks&&it.hasNext();n++)result=it.next();return result;}
    private static boolean outsideGap(Vec3 q,Vec3 o,Vec3 d,double halfDegrees){return along(q,o,d)<distance(q,o)*Math.cos(Math.toRadians(halfDegrees));}
    /** Circular domain with two opposed escape wedges; its core remains dangerous. */
    private static boolean dualGapDanger(Vec3 q,Vec3 o,Vec3 d,double radius,double core,double half){
        double r=distance(q,o);
        return r<=radius+.3&&(r<core||Math.abs(along(q,o,d))<r*Math.cos(Math.toRadians(half)));
    }
    private static boolean singleGapDanger(Vec3 q,Vec3 o,Vec3 d,double radius,double core,double half){
        double r=distance(q,o);
        return r<=radius+.3&&(r<core||outsideGap(q,o,d,half));
    }
    private static boolean epochDanger(Vec3 q,Vec3 o,Vec3 dir){return dualGapDanger(q,o,dir,36,4.5,30);}
    private static boolean chronicleTile(Vec3 q,Vec3 o,Vec3 d,int parity){
        double r=distance(q,o);
        if(r>25.3)return false;
        if(r<4)return true;
        double degrees=Math.toDegrees(Math.atan2(across(q,o,d),along(q,o,d)));
        int wedge=(int)Math.floor((degrees+360)%360/45);
        return wedge%2==parity;
    }
    private static boolean collapseDanger(Vec3 q,Vec3 t,Vec3 d){return singleGapDanger(q,t,d,38,3.5,48);}
    private int healthPhase(){float f=effectiveHealth()/effectiveMaxHealth();if(isChaos())return f<=.25?4:f<=.5?3:f<=.75?2:1;return f<=.18?4:f<=.45?3:f<=.75?2:1;}
    public void debugPhase(int p){if(!debug)return;entityData.set(INTRO,0);float[] v=isChaos()?new float[]{1,.74f,.49f,.24f}:new float[]{1,.74f,.44f,.17f};if(p>=1&&p<=v.length){setEffectiveHealth(effectiveMaxHealth()*v[p-1]);entityData.set(PHASE,p);getAttribute(Attributes.ARMOR).setBaseValue(phaseArmor());cancelCast();idleTicks=8;entityData.set(TRANSITION,0);}}
    public boolean debugCast(ServerPlayer p,int index){if(!debug||!enabledSkill(index))return false;entityData.set(INTRO,0);cancelCast();entityData.set(TRANSITION,0);begin(p,index);return true;}
    public void debugReset(){if(debug){cancelCast();discard();}}
    private void cancelCast(){entityData.set(CHAOS_MASK,0);entityData.set(CHAOS_SHIFT,0);chaosShiftDestination=null;if(isChaos()&&level() instanceof ServerLevel sl)for(var target:sl.players())if(decayStacks.containsKey(target.getUUID()))target.removeEffect(OlympusBosses.CHAOS_ENTROPY);decayStacks.clear();entityData.set(GEAR_MASK,0);releasePausedArrows();temporalHolds.clear();loopAnchors.clear();lawMobPast.clear();entityData.set(ATTACK,-1);entityData.set(AGE,0);hits.clear();damageTotals.clear();hitWindow.clear();equilibrium.clear();channelDamage=0;redirected.clear();rhythm.clear();anchorPosition=null;phantomPosition=null;entityData.set(EFFECT,0);getNavigation().stop();}
    private SoundEvent windupSound(int i){
        if(isChaos())return switch(i){case 0,11->SoundEvents.WARDEN_SONIC_CHARGE;case 1,3->SoundEvents.RESPAWN_ANCHOR_CHARGE;case 2,4->SoundEvents.AMETHYST_BLOCK_RESONATE;case 5,6,7,8->SoundEvents.PORTAL_TRAVEL;case 9->SoundEvents.CONDUIT_ACTIVATE;default->SoundEvents.ENDERMAN_TELEPORT;};
        return switch(i){case 0->SoundEvents.AMETHYST_BLOCK_CHIME;case 1,5->SoundEvents.BELL_BLOCK;case 2,6->SoundEvents.BEACON_POWER_SELECT;case 3,4->SoundEvents.BELL_RESONATE;case 7->SoundEvents.CHAIN_STEP;default->SoundEvents.AMETHYST_BLOCK_RESONATE;};
    }
    private SoundEvent releaseSound(int i){
        if(isChaos())return switch(i){case 0,7,11->SoundEvents.WARDEN_SONIC_BOOM;case 1,3,5->SoundEvents.WARDEN_ROAR;case 2,9->SoundEvents.SHULKER_SHOOT;case 4->SoundEvents.GENERIC_EXPLODE.value();case 6,8,10->SoundEvents.ENDERMAN_TELEPORT;default->SoundEvents.AMETHYST_BLOCK_CHIME;};
        return switch(i){case 0->SoundEvents.ENDERMAN_TELEPORT;case 1,5,6->SoundEvents.BELL_RESONATE;case 2->SoundEvents.BEACON_ACTIVATE;case 3,4->SoundEvents.TRIDENT_RETURN;case 7->SoundEvents.AMETHYST_BLOCK_CHIME;default->SoundEvents.BELL_BLOCK;};
    }
    private void begin(ServerPlayer p,int i){
        lockedPlayer=p.getUUID();Vec3 at=position(),to=p.position();castSequence++;
        lastFarCast=distance(at,to)>16;skillUses[i]++;
        recentSkills.addLast(i);while(recentSkills.size()>5)recentSkills.removeFirst();
        redirected.clear();rhythm.clear();anchorPosition=null;phantomPosition=null;entityData.set(EFFECT,0);
        if(isChaos()){
            entityData.set(CHAOS_MASK,0);entityData.set(CHAOS_SEED,random.nextInt());
            entityData.set(INSTABILITY,Math.min(100,instability()+5+ChaosOriginLaw.get(i).phase()*2));
            if(i==ChaosOriginLaw.ULTIMATE&&!debug)chaosUltimateUsed=true;
        }
        if(to.distanceToSqr(at)<.25)to=at.add(getLookAngle().scale(3));
        entityData.set(ORIGIN,BlockPos.containing(at));setAttackTarget(to);
        entityData.set(ATTACK,i);entityData.set(AGE,0);hits.clear();damageTotals.clear();hitWindow.clear();equilibrium.clear();channelDamage=0;getNavigation().stop();
        face(attackDirection());
        if(!collapsing()&&level() instanceof ServerLevel l)BossEncounterSounds.skill(l,attackOrigin(),isChaos(),i,"cast",i==(isChaos()?23:6)?1.18f:1.02f);
    }
    private void face(Vec3 d){
        if(d.lengthSqr()<.00001)return;
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        if(isChaos()){chaosTurnStep=ChaosFlightDynamics.turnStep(getYRot(),yaw,chaosTurnStep);setYRot(getYRot()+(float)chaosTurnStep);setYBodyRot(getYRot());setYHeadRot(getYRot());return;} float limit=13f;
        float turn=Math.clamp(net.minecraft.util.Mth.wrapDegrees(yaw-getYRot())*.55f,-limit,limit);
        setYRot(getYRot()+turn);setYBodyRot(getYRot());setYHeadRot(getYRot());
    }
    private boolean inArena(Vec3 p){return distance(p,center(home))<=detectionRange()&&Math.abs(p.y-home.getY())<=64;}
    private boolean safe(ServerLevel l,Vec3 p){return inArena(p)&&l.hasChunkAt(BlockPos.containing(p))&&l.getWorldBorder().isWithinBounds(BlockPos.containing(p));}
    private boolean loadedSegment(ServerLevel l,Vec3 from,Vec3 to){
        // Never ask a raycast or navigation fallback to generate intervening terrain.
        int steps=Math.max(1,(int)Math.ceil(from.distanceTo(to)/4));
        for(int i=0;i<=steps;i++){
            Vec3 q=from.lerp(to,i/(double)steps);
            for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})
                if(!l.hasChunkAt(BlockPos.containing(q.add(x,0,z))))return false;
        }
        return true;
    }
    private boolean loadedBody(ServerLevel l,AABB box){
        for(double x:new double[]{box.minX,box.maxX})for(double z:new double[]{box.minZ,box.maxZ})
            if(!l.hasChunkAt(BlockPos.containing(x,box.minY,z)))return false;
        return true;
    }
    private boolean clear(ServerLevel l,Vec3 from,Vec3 to){
        if(!safe(l,from)||!safe(l,to)||!loadedSegment(l,from,to))return false;
        var h=l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
        return h.getType()!=HitResult.Type.BLOCK||h.getLocation().distanceToSqr(to)<.09;
    }
    private boolean sourceReachable(ServerLevel l,Vec3 source){
        Vec3 o=attackOrigin();
        return source.distanceToSqr(o)<.25||clear(l,o.add(0,1,0),source.add(0,1,0));
    }
    private boolean visible(ServerLevel l,Vec3 from,ServerPlayer p){return clear(l,from.add(0,1,0),p.position().add(0,.8,0));}
    private void sound(ServerLevel l,Vec3 p,SoundEvent s,float v,float pitch){l.playSound(null,p.x,p.y,p.z,s,SoundSource.HOSTILE,v,pitch);}
    private boolean collapsing(){return !isChaos()&&attackIndex()==TemporalCollapse.INDEX;}
    // Explicit accepted-damage cue below handles both vanilla body and vitality
    // reserve, so LivingEntity's generic hurt/death playback must stay silent.
    @Override protected SoundEvent getHurtSound(DamageSource source){return null;}
    @Override protected SoundEvent getDeathSound(){return null;}
    private void temporalCollapse(ServerLevel level,List<ServerPlayer> players,int tick){
        final Vec3 c=attackTarget();
        String cue=switch(tick){
            case 0 -> "summon";
            case 20,36,48,54,62,69,74,77 -> "tick";
            case TemporalCollapse.CONTRACT -> "contract";
            case TemporalCollapse.IMPACT -> "impact";
            case TemporalCollapse.IMPLOSION -> "implode";
            default -> null;
        };
        if(cue!=null)sound(level,c,OlympusBosses.COLLAPSE_SOUNDS.get(cue),cue.equals("tick")?.92f:1.65f,cue.equals("tick")?.82f+tick*.0048f:1f);
        int damage=TemporalCollapse.damage(tick),slow=TemporalCollapse.slowLevel(tick);
        if(damage==0&&(slow==0||tick%4!=0))return;
        if(!sourceReachable(level,c))return;
        for(ServerPlayer player:players){
            Vec3 d=player.position().subtract(c);
            if(!eligible(player)||!TemporalCollapse.inside(tick,d.x,d.y,d.z)||!visible(level,c,player))continue;
            if(slow>0)player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,Math.min(5,TemporalCollapse.END_FIELD-tick),slow-1,false,false,true),this);
            if(damage>0&&hit(level,player,c,damage,2,26,true)&&d.horizontalDistanceSqr()>.01){
                Vec3 impulse=flat(d).scale(tick==TemporalCollapse.IMPACT?.14:-.18);
                force(level,player,impulse.add(0,tick==TemporalCollapse.IMPACT?.065:.025,0));
            }
        }
    }
    private int window(){if(isChaos())return ChaosOriginLaw.window(attackIndex(),attackTick());if(collapsing())return TemporalCollapse.window(attackTick());if(!isChaos()&&ChronosLaw.enabled(attackIndex()))return ChronosLaw.window(attackIndex(),attackTick());int a=attackTick()-windupTicks(),i=attackIndex();return isChaos()?switch(i){case 3->a>=38?2:a>=17?1:0;case 4->a>=20?1:0;case 6->a>=32?1:0;case 7->a>=26?2:a>=14?1:0;case 8->a>=22?1:0;default->0;}:switch(i){case 1->a>=20?1:0;case 6->a>=40?2:a>=20?1:0;case 7->a>=24?2:a>=12?1:0;case 8->a>=22?1:0;default->0;};}
    private boolean hit(ServerLevel l,ServerPlayer p,Vec3 source,float dmg,int max,float cap,boolean magic){
        if(!eligible(p)||!sourceReachable(l,source)||!visible(l,source,p)||hits.getOrDefault(p.getUUID(),0)>=max)return false;
        if(Math.abs(p.getY()-source.y)>3.4)return false;
        float scale=collapsing()?1.0f:isChaos()?1.45f:1.35f;
        float amount=Math.min(dmg*scale,cap*scale-damageTotals.getOrDefault(p.getUUID(),0f));if(amount<=0)return false;
        int window=window();if(hitWindow.getOrDefault(p.getUUID(),-1)==window)return false;
        hitWindow.put(p.getUUID(),window);hits.merge(p.getUUID(),1,Integer::sum);
        if(!p.hurtServer(l,magic?l.damageSources().indirectMagic(this,this):l.damageSources().mobAttack(this),amount))return false;
        damageTotals.merge(p.getUUID(),amount,Float::sum);confirmedHits++;
        if(collapsing())return true;
        l.sendParticles(isChaos()?ParticleTypes.REVERSE_PORTAL:ParticleTypes.CRIT,p.getX(),p.getY()+1,p.getZ(),6,.2,.35,.2,.05);
        int skill=attackIndex();
        boolean impact=isChaos()?(skill==0||skill==2||skill==3||skill==4||skill>=6):(skill==0||skill==1||skill==3||skill>=5);
        if(impact&&distance(p.position(),source)>.3)force(l,p,flat(p.position().subtract(source)).scale(.19).add(0,.055,0));
        return true;
    }
    private void force(ServerLevel l,ServerPlayer p,Vec3 vel){
        if(!eligible(p))return;
        Vec3 add=vel.lengthSqr()>.0361?vel.normalize().scale(.19):vel;
        Vec3 target=p.position().add(add.scale(3));
        if(!safe(l,target)||!clear(l,p.position().add(0,.9,0),target.add(0,.9,0)))return;
        Vec3 now=p.getDeltaMovement();if(Math.hypot(now.x,now.z)>.52&&now.dot(add)>0)return;
        p.push(add.x,Math.clamp(add.y,-.06,.09),add.z);
    }
    private void gravity(ServerLevel l,ServerPlayer p,Vec3 c){
        double r=distance(p.position(),c);if(r<.1||r>30||!sourceReachable(l,c)||!visible(l,c,p))return;
        force(l,p,flat(c.subtract(p.position())).scale(.105*Math.pow(1-r/30,1.65)));
    }
    private boolean moveSafe(ServerLevel l,Vec3 requested){
        if(!safe(l,requested))return false;
        if(!isChaos()){
            BlockPos feet=BlockPos.containing(requested.add(0,.04,0)),floor=feet.below();
            if(l.getBlockState(floor).getCollisionShape(l,floor).isEmpty()||!l.getFluidState(feet).isEmpty())return false;
        }
        Vec3 delta=requested.subtract(position());AABB box=getBoundingBox().move(delta);
        if(!loadedBody(l,box)||!l.noCollision(this,box)||!clear(l,position().add(0,.8,0),requested.add(0,.8,0)))return false;
        setPos(requested);setDeltaMovement(Vec3.ZERO);return true;
    }
    private boolean safeRewind(ServerLevel l,ServerPlayer p,Vec3 t){
        if(!safe(l,t)||distance(p.position(),t)>10||Math.abs(t.y-p.getY())>4)return false;
        Vec3 delta=t.subtract(p.position());if(!l.noCollision(p,p.getBoundingBox().move(delta))||!clear(l,p.position().add(0,.8,0),t.add(0,.8,0)))return false;
        BlockPos b=BlockPos.containing(t);if(l.getBlockState(b.below()).isAir()||!l.getFluidState(b).isEmpty())return false;
        boolean ok=p.teleportTo(l,t.x,t.y,t.z,Set.of(),p.getYRot(),p.getXRot(),false);
        if(ok){p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();}return ok;
    }
    private boolean temporalHold(ServerLevel l,ServerPlayer p,Vec3 center,int a,int duration){
        if(!eligible(p)||!visible(l,center,p))return false;
        var h=temporalHolds.computeIfAbsent(p.getUUID(),id->new TemporalHold(p.position(),a+duration));
        if(a>=h.until())return false;
        // Repeated local inhibition is intentionally bounded. Never change
        // inventory, gamemode, world tick speed or other players' clocks.
        p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,6,12,true,false));
        p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE,8,2,true,false));
        p.setDeltaMovement(Vec3.ZERO);p.push(0,0,0);
        if(p.position().distanceToSqr(h.point())>.10&&a%2==0)safeRewind(l,p,h.point());
        return true;
    }
    private void pauseArrows(ServerLevel l,Vec3 o,Vec3 d){
        for(var ar:l.getEntitiesOfClass(AbstractArrow.class,new AABB(o,o).inflate(30),a->a.getOwner() instanceof ServerPlayer p&&eligible(p))){
            if(!safe(l,ar.position())||!disk(ar.position(),o,30)||!clear(l,o.add(0,1,0),ar.position()))continue;
            if(!pausedArrows.containsKey(ar.getUUID())&&pausedArrows.size()<12&&ar.getDeltaMovement().lengthSqr()>.045)pausedArrows.put(ar.getUUID(),new PausedArrow(ar,ar.getDeltaMovement()));
            if(pausedArrows.containsKey(ar.getUUID()))ar.setDeltaMovement(Vec3.ZERO);
        }
        if(!pausedArrows.isEmpty())entityData.set(EFFECT,pausedArrows.size());
    }
    private void releasePausedArrows(){
        for(PausedArrow a:pausedArrows.values())if(a.arrow().isAlive()&&!a.arrow().isRemoved()&&a.arrow().level()==level())a.arrow().setDeltaMovement(a.velocity());
        pausedArrows.clear();
    }
    private void collectIncoming(ServerLevel l,Vec3 o){
        if(redirected.size()>=6)return;
        for(var arrow:l.getEntitiesOfClass(AbstractArrow.class,new AABB(o,o).inflate(12),a->!(a instanceof ThrownTrident)&&a.getOwner() instanceof ServerPlayer p&&eligible(p)&&a.getDeltaMovement().lengthSqr()>.09&&!redirected.contains(a.getUUID()))){
            if(redirected.size()>=6)break;
            Vec3 q=arrow.position(),v=arrow.getDeltaMovement();Vec3 towards=flat(o.subtract(q));
            if(!safe(l,q)||distance(q,o)>12||v.dot(towards)<.15||!clear(l,q,o.add(0,2,0)))continue;
            // Redirect original arrows, no entity spawning, ownership change or pickup duplication.
            Vec3 away=flat(q.subtract(o));arrow.setDeltaMovement(away.scale(Math.max(.7,Math.min(1.5,v.length()))).add(0,.22,0));
            redirected.add(arrow.getUUID());entityData.set(EFFECT,redirected.size());
        }
    }
    private void stealBuffs(ServerLevel l,List<ServerPlayer> ps,Vec3 t){
        int count=0;
        var allowed=List.of(MobEffects.SPEED,MobEffects.STRENGTH,MobEffects.HASTE,MobEffects.REGENERATION,MobEffects.RESISTANCE,MobEffects.JUMP_BOOST);
        if(!sourceReachable(l,t))return;
        for(var p:ps){if(!disk(p.position(),t,18)||!visible(l,t,p)||count>=4)continue;
            for(var buff:allowed){var inst=p.getEffect(buff);if(inst!=null&&!inst.isInfiniteDuration()&&inst.getDuration()>10&&inst.getDuration()<=600&&!inst.isAmbient()&&inst.isVisible()&&p.removeEffect(buff)){count++;break;}}
        }
        entityData.set(EFFECT,count);
    }
    private void chronosLaw(ServerLevel l,List<ServerPlayer> ps,int i,int age){
        Vec3 o=attackOrigin(),t=attackTarget(),d=attackDirection();
        if(i==1){for(int k=0;k<4;k++)if(age==ChronosLaw.gearLockTick(k)){
            ServerPlayer target=null;for(var candidate:ps)if(candidate.getUUID().equals(lockedPlayer)){target=candidate;break;}
            if(target==null&&!ps.isEmpty())target=chooseTarget(ps);
            Vec3 requested=target==null?(debug?t:null):target.position();
            if(requested!=null){BlockPos site=BlockPos.containing(requested);Vec3 c=center(site);
                if(safe(l,c)&&sourceReachable(l,c)){entityData.set(GEAR_POSITIONS.get(k),site);entityData.set(GEAR_MASK,entityData.get(GEAR_MASK)|(1<<k));BossEncounterSounds.skill(l,c,false,i,"lock",.74f);}}
        }}
        int beat=ChronosLaw.beat(i,age);
        int[] soundBeats=ChronosLaw.impacts(i);
        if(age==Math.min(ChronosLaw.end(i)-1,soundBeats[soundBeats.length-1]+13))
            BossEncounterSounds.skill(l,sourceReachable(l,t)?t:o,false,i,"after",.76f);
        if(i==6&&age>=18&&age<82){if(age<72)pauseArrows(l,o,d);else releasePausedArrows();}
        if((i==3&&age<=58)||(i==6&&age>=32&&age<76)){
            Vec3 c=i==3?t:o;double radius=i==3?18:30;
            for(var mob:l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,new AABB(c,c).inflate(radius,3.4,radius),x->x!=this&&x.isAlive())){
                if(lawMobPast.size()>=64&&!lawMobPast.containsKey(mob.getUUID()))continue;
                if(!disk(mob.position(),c,radius)||!sourceReachable(l,c)||!clear(l,c.add(0,1,0),mob.position().add(0,.8,0)))continue;
                if(i==3&&age<25)lawMobPast.putIfAbsent(mob.getUUID(),mob.position());
                if(i==3&&age==58){Vec3 back=lawMobPast.get(mob.getUUID());if(back!=null&&distance(mob.position(),back)<=10&&safe(l,back)&&l.noCollision(mob,mob.getBoundingBox().move(back.subtract(mob.position())))&&clear(l,mob.position().add(0,.8,0),back.add(0,.8,0))){mob.setPos(back);mob.setDeltaMovement(Vec3.ZERO);mob.hurtServer(l,l.damageSources().indirectMagic(this,this),ChronosLaw.damage(i,0));}}
                if(i==6){lawMobPast.putIfAbsent(mob.getUUID(),mob.position());mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,8,127,true,false));mob.setDeltaMovement(Vec3.ZERO);}
            }
        }
        for(ServerPlayer p:ps){
            if(!eligible(p))continue;Vec3 q=p.position();
            // Reversal genuinely moves toward a stored past position. No inventory/world rollback.
            if(i==3&&age>=24&&age<58&&disk(q,t,18)&&visible(l,t,p)){
                Vec3 back=past(p,Math.min(40,age-16));Vec3 delta=back.subtract(q);if(delta.lengthSqr()>.25)force(l,p,delta.normalize().scale(.11));
            }
            if(i==2&&age>=86&&age<116&&disk(q,o,29)&&visible(l,o,p))p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,8,2,true,false));
            if(i==5&&age>=14&&age<60)for(int k=0;k<3;k++){Vec3 c=ChronosLaw.wellCenter(t,d,k);if(disk(q,c,11)&&visible(l,c,p))gravity(l,p,c);}
            if(i==9&&age>=14&&age<90&&disk(q,o,11)&&visible(l,o,p))gravity(l,p,o);
            // Local stasis only, bounded and confined to the cast. Outer ring remains escapable.
            if(i==6&&age>=32&&age<76&&disk(q,o,30)&&visible(l,o,p)){
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,8,3,true,false));
                if(age>=62)temporalHold(l,p,o,age,10);
            }
            if(i==7&&age>=8&&age<60&&age%12==0)for(int k=0;k<3;k++){
                Vec3 c=ChronosLaw.ageCenter(o,t,d,k);if(disk(q,c,6)&&visible(l,c,p)){
                    int n=rhythm.merge(p.getUUID(),1,(a,b)->Math.min(4,a+b));
                    p.addEffect(new MobEffectInstance(OlympusBosses.AGE_ERASURE,Math.max(6,63-age),n-1,false,true));
                    p.sendOverlayMessage(Component.literal("Age Erasure x"+n));break;}
            }
            if(i==8&&age>=12&&age<72){double r=distance(q,t);int k=age<32?0:age<52?1:2;Vec3 gap=BossGeometry.rotate(d,k*64);
                if(r>17.7&&r<20.6&&BossGeometry.along(q,t,gap)<r*Math.cos(Math.toRadians(38))&&visible(l,t,p))force(l,p,flat(t.subtract(q)).scale(.16));}
            if(beat<0)continue;
            for(var z:lawZones(i,beat))if(z.inside(q)&&sourceReachable(l,z.center())&&visible(l,z.center(),p)){
                int stacks=i==7?rhythm.getOrDefault(p.getUUID(),0):0;
                if(hit(l,p,z.center(),ChronosLaw.damage(i,beat)+stacks*2,ChronosLaw.impacts(i).length,ChronosLaw.cap(i),true)){
                    if(i==3){safeRewind(l,p,past(p,32));entityData.set(EFFECT,Math.min(16,effectCount()+1));}
                    if(i==8&&beat==0)loopAnchors.putIfAbsent(p.getUUID(),q);
                    if(i==8&&beat==2){Vec3 old=loopAnchors.get(p.getUUID());if(old!=null)safeRewind(l,p,old);}
                    if(i==2||i==6)p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,26,2,true,false));
                }break;
            }
        }
        if(beat>=0){boolean heard=false;for(var z:lawZones(i,beat)){
            if(!sourceReachable(l,z.center()))continue;
            if(!heard){BossEncounterSounds.skill(l,z.center(),false,i,"impact",i==6?1.30f:1.10f);heard=true;}
            l.sendParticles(ParticleTypes.CRIT,z.center().x,z.center().y+.4,z.center().z,20,z.radius()*.32,.4,z.radius()*.32,.16);
        }if(i==7){for(ServerPlayer p:ps)p.removeEffect(OlympusBosses.AGE_ERASURE);rhythm.clear();}}
    }
    private void cronus(ServerLevel l,List<ServerPlayer> ps,int index,int a,Vec3 o,Vec3 t,Vec3 d){
        if(index==9&&a==2&&phantomPosition!=null&&moveSafe(l,phantomPosition)){
            entityData.set(EFFECT,1);steering=Vec3.ZERO;
            BossEncounterSounds.life(l,position(),false,"shift_arrive",1.12f);
        }
        if(index==2){if(a>=6&&a<27)pauseArrows(l,o,d);else if(a==27)releasePausedArrows();}
        if(index==3&&a<24)collectIncoming(l,o);
        if(index==7&&a==0)acceleratedUntil=tickCount+100;
        if(index==4&&a==0){for(var p:ps)if(p.getUUID().equals(lockedPlayer)&&distance(p.position(),o)<=30&&sourceReachable(l,p.position())){anchorPosition=p.position();anchorHP=p.getHealth();setAttackTarget(anchorPosition);break;}}
        for(ServerPlayer p:ps){
            Vec3 q=p.position();
            switch(index){
                case 9->{if(a>=2&&a<=9&&disk(q,t,8)&&hit(l,p,t,18,1,18,true))p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,16,1,true,false));}
                case 1->{if((a<9&&sector(q,o,d,.8,21,90)||a>=20&&a<29&&sector(q,o,BossGeometry.rotate(d,180),.8,21,90))&&hit(l,p,o,21,2,30,true))p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,18,0,true,false));}
                case 2->{if(dualGapDanger(q,o,d,16,4.5,25)&&visible(l,o,p)){
                    if(a%4==0){p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,12,1,true,false));p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE,12,0,true,false));}
                    if(a>=10&&a<26)temporalHold(l,p,o,a,12);
                    if(a>=12&&a<24)hit(l,p,o,11,1,11,true);
                }}
                case 3->{if(a>=24&&a<35&&sector(q,o,BossGeometry.rotate(d,180),.8,21,105)&&hit(l,p,o,18+Math.min(4,effectCount()),1,22,true))safeRewind(l,p,past(p,8));}
                case 4->{if(anchorPosition!=null&&!anchorTriggered()&&p.getUUID().equals(lockedPlayer)&&a>=8&&(distance(q,anchorPosition)>5.5||p.getHealth()>anchorHP+2.9f)&&sourceReachable(l,anchorPosition)&&safeRewind(l,p,anchorPosition)){entityData.set(EFFECT,1);sound(l,anchorPosition,SoundEvents.BELL_RESONATE,1.2f,.75f);}}
                case 5->{if(counterTriggered()&&a>=8&&a<19&&sector(q,o,d,.8,18,90)&&hit(l,p,o,22,1,22,true))p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,12,3,true,false));}
                case 6->{int beat=a>=3&&a<8?0:a>=23&&a<28?1:a>=43&&a<48?2:-1;
                    if(beat>=0&&epochDanger(q,o,BossGeometry.rotate(d,beat*35))&&hit(l,p,o,14,3,32,true)){int n=rhythm.merge(p.getUUID(),1,Integer::sum);if(n>=2){p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,24,n-2,true,false));if(n==3)temporalHold(l,p,o,a,6);}}}
                case 7->{int beat=a<7?0:a>=12&&a<19?1:a>=24&&a<31?2:-1;
                    if(beat>=0){
                        Vec3 dir=BossGeometry.rotate(d,beat==0?0:beat==1?110:-110);
                        double inner=beat==0?.8:beat==1?8:16,outer=beat==0?12:beat==1?24:34;
                        if(sector(q,o,dir,inner,outer,beat==0?90:100)&&hit(l,p,o,15,3,30,true))p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,10,1,true,false));
                    }}
                case 8->{int beat=a>=4&&a<10?0:a>=22&&a<28?1:-1;
                    if(beat>=0&&chronicleTile(q,o,d,beat)){
                        if(beat==0&&visible(l,o,p))loopAnchors.putIfAbsent(p.getUUID(),p.position());
                        if(hit(l,p,o,17,2,30,true)&&beat==1){
                            Vec3 anchor=loopAnchors.get(p.getUUID());
                            if(anchor!=null&&safeRewind(l,p,anchor))entityData.set(EFFECT,Math.min(4,effectCount()+1));
                        }
                    }}
            }
        }
    }
    private void chaosOrigin(ServerLevel l,List<ServerPlayer> ps,int i,int age){
        var plan=ChaosOriginLaw.get(i);Vec3 o=attackOrigin(),t=attackTarget(),d=attackDirection();int beat=ChaosOriginLaw.beat(i,age);
        // Every falling body or delayed rupture records a separate current player position.
        for(int k=0;k<plan.locked();k++)if(age==ChaosOriginLaw.lockTick(i,k)){
            Vec3 requested=null;if(!ps.isEmpty()){var sorted=new ArrayList<>(ps);sorted.sort(Comparator.comparing(ServerPlayer::getUUID));requested=sorted.get(k%sorted.size()).position();}else if(debug)requested=t;
            if(requested!=null){BlockPos bp=BlockPos.containing(requested);Vec3 c=center(bp);if(safe(l,c)&&sourceReachable(l,c)){entityData.set(CHAOS_POSITIONS.get(k),bp);entityData.set(CHAOS_MASK,entityData.get(CHAOS_MASK)|(1<<k));BossEncounterSounds.skill(l,c,true,i,"lock",.75f);}}
        }
        if(age==Math.min(plan.end()-1,plan.impacts()[plan.impacts().length-1]+13))
            BossEncounterSounds.skill(l,sourceReachable(l,t)?t:o,true,i,"after",i==23?.94f:.76f);
        for(var p:ps){if(!eligible(p))continue;Vec3 q=p.position();
            if((i==7&&age>=34&&age<110)||(i==11&&age>=52&&age<205))if(distance(q,t)<25&&visible(l,t,p))gravity(l,p,t);
            if(i==8){int k=Math.min(plan.locked()-1,(age-35)/22);if(age>=35&&k>=0){Vec3 c=chaosTarget(k);if(c!=null&&distance(q,c)<6.5&&visible(l,c,p)&&age<plan.impacts()[k]){force(l,p,new Vec3(0,.085,0));p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,45,0,false,false));}}}
            if(i==12&&age>=40&&age<216&&distance(q,o)<32&&visible(l,o,p)){Vec3 current=perp(flat(q.subtract(o))).scale(.10).add(flat(o.subtract(q)).scale(.035));force(l,p,current.add(0,.035*Math.sin(age*.1),0));}
            if(i==13&&age>=35&&age<185&&distance(q,o)<27&&visible(l,o,p)){
                int rule=age<85?0:age<140?1:2;if(age==35||age==85||age==140)p.sendOverlayMessage(Component.literal(rule==0?"Law Dissolution: gravity inversion":rule==1?"Law Dissolution: unstable friction":"Law Dissolution: reversed force"));
                if(rule==0){p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,35,0,false,false));force(l,p,new Vec3(0,.08,0));}
                else if(rule==1)force(l,p,perp(flat(q.subtract(o))).scale(.11));else force(l,p,flat(o.subtract(q)).scale(.075));
            }
            if(i==16&&age>=40&&age<195&&age%15==0){var z=ChaosOriginLaw.zones(i,Math.min(4,age/40),o,t,d,chaosTargets(),chaosSeed())[0];if(z.inside(q)&&visible(l,o,p)){int n=decayStacks.merge(p.getUUID(),1,(a,b)->Math.min(4,a+b));p.addEffect(new MobEffectInstance(OlympusBosses.CHAOS_ENTROPY,35,n-1,false,true));}else decayStacks.computeIfPresent(p.getUUID(),(u,n)->Math.max(0,n-1));}
            if(i==23&&age>=88&&age<300&&distance(q,o)<34&&visible(l,o,p))force(l,p,perp(flat(q.subtract(o))).scale(.095));
            if(beat<0)continue;
            for(var z:chaosZones(i,beat))if(z.inside(q)&&hit(l,p,z.center(),plan.damage()+(i==16?decayStacks.getOrDefault(p.getUUID(),0)*2:0),plan.impacts().length,plan.cap(),true)){if(i==7||i==11||i==12||i==16)p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,20,0,true,false));break;}
        }
        if(beat>=0){boolean heard=false;for(var z:chaosZones(i,beat))if(sourceReachable(l,z.center())){
            if(!heard){BossEncounterSounds.skill(l,z.center(),true,i,"impact",i==23?1.38f:1.12f);heard=true;}
            l.sendParticles(ParticleTypes.REVERSE_PORTAL,z.center().x,z.center().y+.6,z.center().z,12,Math.min(6,z.radius()*.25),.4,Math.min(6,z.radius()*.25),.15);
        }}
    }
    private void chaos(ServerLevel l,List<ServerPlayer> ps,int index,int a,Vec3 o,Vec3 t,Vec3 d){
        if(index==1&&a==0)stealBuffs(l,ps,t);
        if(index==2&&a==12&&phantomPosition!=null&&moveSafe(l,phantomPosition)){
            entityData.set(ORIGIN,BlockPos.containing(position()));setAttackTarget(swapPlayerPosition);entityData.set(EFFECT,1);
            o=attackOrigin();t=attackTarget();d=attackDirection();steering=Vec3.ZERO;BossEncounterSounds.life(l,o,true,"shift_arrive",1.12f);
        }
        for(ServerPlayer p:ps){
            Vec3 q=p.position();
            switch(index){
                case 0->{if(a>=3&&a<16&&sector(q,o,d,.8,32,70))hit(l,p,o,22,1,22,true);}
                case 1->{if(a>=18&&a<28&&singleGapDanger(q,t,d,18,3.5,35))hit(l,p,t,15+Math.min(4,effectCount()),1,19,true);}
                case 2->{if(a>=18&&a<26&&sector(q,o,d,.8,24,90))hit(l,p,o,20,1,20,true);}
                case 3->{int n=a<7?0:a>=17&&a<24?1:a>=38&&a<45?2:-1;
                    if(n>=0){Vec3 dir=BossGeometry.rotate(d,n*70);
                        boolean danger=n==0?singleGapDanger(q,t,dir,10,3.5,35):ring(q,t,n==1?7:15,n==1?19:29)&&outsideGap(q,t,dir,35);
                        if(danger)hit(l,p,t,13,3,30,true);
                    }}
                case 4->{if(a<2&&disk(q,t,3.2))hit(l,p,t,5,2,24,true);if(a>=20&&a<29&&singleGapDanger(q,t,d,10,3.2,40))hit(l,p,t,19,2,24,true);}
                case 5->{if(a%4==0&&sector(q,o,d,.8,30,95)&&visible(l,o,p)){p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,15,1,true,false));p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,12,0,true,false));if(a>=8&&a<20)hit(l,p,o,14,1,14,true);}}
                case 6->{if(collapseDanger(q,t,d)&&distance(q,t)<=30&&a<32&&a%2==0)gravity(l,p,t);if(a>=32&&a<43&&collapseDanger(q,t,d))hit(l,p,t,24,1,24,true);}
                case 7->{int beat=a>=2&&a<8?0:a>=14&&a<20?1:a>=26&&a<32?2:-1;
                    if(beat>=0){Vec3 well=t.add(BossGeometry.rotate(d,beat==0?-120:beat==1?0:120).scale(8));
                        if(disk(q,well,9.5))hit(l,p,well,17,3,32,true);
                    }}
                case 8->{int beat=a>=3&&a<11?0:a>=22&&a<30?1:-1;
                    if(beat>=0&&(distance(q,t)<3||sector(q,t,BossGeometry.rotate(d,beat*180),0,22,90)))hit(l,p,t,18,2,30,true);}
            }
        }
    }
    private void staggerNow(ServerLevel l,int ticks,boolean stopCast){
        if(poiseLock>0)return;
        if(stopCast&&isCasting()){int i=attackIndex();cooldowns[i]=Math.max(50,skills()[i].cooldown()/2);last=i;cancelCast();}
        poise=0;stagger=ticks;entityData.set(STAGGER,ticks);poiseLock=ticks+120;
        getNavigation().stop();BossEncounterSounds.life(l,position(),isChaos(),"stagger",1.08f);

    }
    private void updatePhase(ServerLevel l){
        int wanted=healthPhase();if(wanted<=phase())return;
        entityData.set(PHASE,wanted);entityData.set(TRANSITION,isChaos()?40:20);idleTicks=2;
        getAttribute(Attributes.ARMOR).setBaseValue(phaseArmor());
        BossEncounterSounds.life(l,position(),isChaos(),"phase_"+wanted,1.24f);
        for(var p:l.getPlayers(x->distance(x.position(),center(home))<38,16))p.sendOverlayMessage(Component.literal(title()+" - Phase "+wanted));
    }
    private int select(ServerLevel l,ServerPlayer p){
        double range=distance(p.position(),position());
        if(range>38||Math.abs(p.getY()-getY())>4.5||!visible(l,position(),p))return -1;
        // A distant opener is allowed, but it must not strand the boss at 25 blocks cycling only ranged spells.
        if(range>16&&lastFarCast&&stalledTicks<12)return -1;
        List<Integer> candidates=new ArrayList<>();
        for(int i=0;i<skills().length;i++){var s=skills()[i];if(enabledSkill(i)&&(!isChaos()||i!=ChaosOriginLaw.ULTIMATE||!chaosUltimateUsed)&&s.phase()<=phase()&&cooldowns[i]<=0&&range>=s.minRange()&&range<=s.maxRange()&&i!=last)candidates.add(i);}
        if(candidates.isEmpty())return -1;
        boolean fresh=candidates.stream().anyMatch(i->!recentSkills.contains(i));
        if(fresh)candidates.removeIf(recentSkills::contains);
        // Least-used selection within currently legal moves. Random weights break ties, not the repertoire.
        int min=candidates.stream().mapToInt(i->skillUses[i]).min().orElse(0);
        candidates.removeIf(i->skillUses[i]>min);
        int total=0;int[] score=new int[skills().length];
        for(int i:candidates){score[i]=skills()[i].weight()*(comboFollow(last,i)?2:1)*(isChaos()&&ChaosOriginLaw.targeted(i)&&distance(p.position(),past(p,20))<1.5?2:1)*(isChaos()&&instability()>70&&i%6==5?2:1);total+=score[i];}
        int roll=random.nextInt(total);for(int i:candidates){roll-=score[i];if(roll<0)return i;}return candidates.getFirst();
    }
    private boolean comboFollow(int prior,int next){
        return isChaos()?switch(prior){case 0->next==3||next==4;case 1->next==5;case 2->next==0||next==3;case 4->next==6;default->false;}:
            switch(prior){case 0->next==7||next==4;case 9->next==4||next==7;case 1->next==8;case 2->next==3||next==6;case 4->next==9||next==8;default->false;};
    }
    private boolean drive(ServerLevel l,Vec3 desired){
        getNavigation().stop();routeTicks=0;
        Vec3 v;if(isChaos()){var flight=ChaosFlightDynamics.steer(new ChaosFlightDynamics.Velocity(steering.x,steering.y,steering.z),new ChaosFlightDynamics.Velocity(desired.x,desired.y,desired.z));v=new Vec3(flight.x(),flight.y(),flight.z());}else v=steering.lerp(desired,.34);
        if(v.lengthSqr()<.00004){steering=Vec3.ZERO;return false;}
        double h=Math.hypot(v.x,v.z),cap=isChaos()?.69:tickCount<acceleratedUntil?.84:.60;
        if(h>cap)v=new Vec3(v.x*cap/h,v.y,v.z*cap/h);
        AABB next=getBoundingBox().move(v);
        if(!safe(l,position().add(v).add(0,.1,0))||!loadedBody(l,next)){steering=Vec3.ZERO;return false;}
        if(!isChaos()&&l.noCollision(this,next.move(0,-1.2,0))){steering=Vec3.ZERO;return false;}
        Vec3 before=position();
        move(MoverType.SELF,v);
        Vec3 actual=position().subtract(before);
        steering=actual.lengthSqr()<.00001?Vec3.ZERO:actual;
        if(!isCasting()&&introTicks()==0&&transitionTicks()==0&&chaosShift()==0&&actual.lengthSqr()>.018&&tickCount-lastEncounterMovementCue>=(isChaos()?40:22)){
            lastEncounterMovementCue=tickCount;BossEncounterSounds.life(l,position(),isChaos(),"movement",isChaos()?.48f:.55f);
        }
        return actual.lengthSqr()>.0001;
    }
    private boolean routeAround(ServerLevel l,ServerPlayer p,Vec3 d,double range){
        if(isChaos()||range<3)return false;
        // Bounded waypoint search: navigation is only used after direct steering is obstructed.
        // No distant path computation or artificial chunk ticket.
        double reach=Math.min(16,range);
        for(int angle:new int[]{0,(int)(45*orbitDirection),(int)(-45*orbitDirection),90,-90}){
            Vec3 q=position().add(BossGeometry.rotate(d,angle).scale(reach));
            for(int dy:new int[]{0,1,-1,2,-2,3,-3}){
                Vec3 dest=q.add(0,dy,0);
                if(!safe(l,dest)||!loadedSegment(l,position(),dest)||!loadedBody(l,getBoundingBox().move(dest.subtract(position()))))continue;
                BlockPos floor=BlockPos.containing(dest).below();
                if(l.getBlockState(floor).getCollisionShape(l,floor).isEmpty()||!l.getFluidState(floor.above()).isEmpty())continue;
                // Cap the vanilla pathfinder search region to the already-local waypoint.
                var follow=getAttribute(Attributes.FOLLOW_RANGE);double previous=follow.getBaseValue();
                boolean routed;try{follow.setBaseValue(24);routed=getNavigation().moveTo(dest.x,dest.y,dest.z,1.45);}finally{follow.setBaseValue(previous);}
                if(routed){routeTicks=24;steering=Vec3.ZERO;return true;}
            }
        }
        return false;
    }
    private void pursue(ServerLevel l,ServerPlayer p){
        Vec3 d=flat(p.position().subtract(position()));face(d);double range=distance(p.position(),position());
        double movedByRoute=lastPursuitPosition==null?0:distance(lastPursuitPosition,position());
        if(routeTicks>0&&!getNavigation().isDone()&&range>8){
            routeTicks--;
            stalledTicks=movedByRoute>.055?0:stalledTicks+1;
            if(stalledTicks<22){lastPursuitPosition=position();return;}
            getNavigation().stop();routeTicks=0;
        }
        Vec3 desired;
        if(isChaos()&&phase()>=2&&chaosShiftCooldown<=0&&range>23&&range<45&&stalledTicks>6){
            for(int sign:new int[]{1,-1}){Vec3 dst=p.position().subtract(d.scale(10)).add(perp(d).scale(sign*5)).add(0,2.0,0);BlockPos site=BlockPos.containing(dst);dst=center(site);
                if(safe(l,dst)&&loadedBody(l,getBoundingBox().move(dst.subtract(position())))&&l.noCollision(this,getBoundingBox().move(dst.subtract(position())))&&clear(l,position().add(0,.8,0),dst.add(0,.8,0))){chaosShiftDestination=dst;entityData.set(SWAP_FROM,BlockPos.containing(position()));entityData.set(SWAP_TO,site);entityData.set(CHAOS_SHIFT,18);chaosShiftCooldown=140;BossEncounterSounds.life(l,position(),true,"shift_depart",1.12f);return;}}
        }
        if(isChaos()){
            double orbit=(.035+.095*Math.clamp((18-range)/9,0,1))*orbitDirection;
            Vec3 toward=d.scale(Math.clamp((range-8.5)*.095,-.17,.62));
            desired=toward.add(perp(d).scale(orbit)).add(0,Math.clamp((p.getY()+2.3-getY())*.12,-.28,.28),0);
        }else{
            double forward=Math.clamp((range-4.5)*.11,-.10,tickCount<acceleratedUntil?.78:.54);
            desired=d.scale(forward).add(perp(d).scale(range<7?.11*orbitDirection:.025*orbitDirection));
        }
        boolean moved=drive(l,desired);
        if(!moved&&desired.lengthSqr()>.035){
            // A boss doesn't run in place against terrain or jump off an unloaded cliff.
            if(isChaos()){
                Vec3 sidestep=perp(d).scale(.34*orbitDirection).add(0,.22,0);
                moved=drive(l,sidestep);
                if(!moved)moved=drive(l,perp(d).scale(-.34*orbitDirection).add(0,-.15,0));
            }else{
                moved=drive(l,perp(d).scale(.32*orbitDirection));
                if(!moved)moved=drive(l,perp(d).scale(-.32*orbitDirection));
            }
            if(tickCount%12==0)orbitDirection=-orbitDirection;
        }
        double advanced=range-distance(p.position(),position());
        if(range>16&&advanced<.025&&movedByRoute<.055)stalledTicks=Math.min(240,stalledTicks+1);else stalledTicks=0;
        if(!isChaos()&&stalledTicks>=5&&tickCount%8==0)routeAround(l,p,d,range);
        lastPursuitPosition=position();
    }
    private void castMovement(ServerLevel l,BossSkill plan,int age){
        int i=attackIndex();Vec3 d=attackDirection();
        // Natural 1–3 tick braking into a planted cast, with a small controlled melee windup step.
        double speed=0;
        drive(l,d.scale(speed));face(d);
    }
    private void awakening(ServerLevel l){
        getNavigation().stop();setDeltaMovement(Vec3.ZERO);
        int age=introDuration()-introTicks(),remaining=introTicks();
        bar.setName(Component.literal(title()+" | Awakening"));
        if(age==0||age==introDuration()/3||age==2*introDuration()/3||remaining==1){
            Vec3 anchor=ritualAnchor();
            int stage=age==0?0:remaining==1?3:age<introDuration()/2?1:2;
            BossEncounterSounds.life(l,age==0?anchor:position(),isChaos(),"awakening_"+stage,remaining==1?1.24f:1.05f);
            l.sendParticles(isChaos()?ParticleTypes.REVERSE_PORTAL:ParticleTypes.CRIT,anchor.x,anchor.y,anchor.z,12,.4,.25,.4,.05);
        }
        entityData.set(INTRO,remaining-1);
        if(remaining==1){idleTicks=8;for(var p:l.getPlayers(x->distance(x.position(),center(home))<38,16))p.sendOverlayMessage(Component.literal(title()+" | Challenge begins"));}
    }
    @Override public void tick(){
        if(level() instanceof ServerLevel&&configured){
            Vec3 v=getDeltaMovement();double h=Math.hypot(v.x,v.z),cap=isCasting()?.12:.25;
            if(h>cap)setDeltaMovement(v.x*cap/h,Math.clamp(v.y,-.35,.22),v.z*cap/h);
        }
        super.tick();if(!(level() instanceof ServerLevel l)||!isAlive())return;
        if(!configured)configure(blockPosition(),null,true);
        if(!OlympusBosses.valid(l,this,owner)){cancelCast();discard();return;}
        if(isChaos()){setNoGravity(true);setDeltaMovement(Vec3.ZERO);}
        bar.setProgress(Math.clamp(effectiveHealth()/effectiveMaxHealth(),0,1));bar.setColor(isChaos()?BossEvent.BossBarColor.PURPLE:BossEvent.BossBarColor.RED);
        BossSkill plan=skill();
        String label=title()+" | Phase "+phase();
        if(isChaos()){label=title()+" | Phase "+phase()+" | Instability "+instability();if(plan!=null)label=plan.name()+" | Phase "+phase();if(!isCasting()&&tickCount%20==0)entityData.set(INSTABILITY,Math.max(0,instability()-1));}
        if(collapsing()){
            int t=attackTick();
            if(t<TemporalCollapse.IMPACT)label="Temporal Collapse | "+((TemporalCollapse.IMPACT-t+19)/20)+"s";
            else if(t<TemporalCollapse.IMPLOSION)label="Temporal Collapse | Implosion";
            else if(t<TemporalCollapse.END_FIELD)label="Temporal Collapse | Time Distortion";
        }
        bar.setName(Component.literal(label));
        if(threatTicks>0)threatTicks--;
        var ps=targets(l);remember(ps);
        if(ps.isEmpty()){
            acquire(null);
            if(creativePreview){
                // Keep the practice ritual visible while its Creative owner observes. Unlike command
                // debug encounters this is cleaned up when the owner leaves; no ledger/refund involved.
                var observer=owner==null?null:l.getServer().getPlayerList().getPlayer(owner);
                if(observer!=null&&observer.level()==l&&observer.isAlive()&&inArena(observer.position()))absence=0;
                else if(++absence>200){cancelCast();discard();return;}
                if(isCasting()){cancelCast();idleTicks=12;}
            }else if(!debug&&++absence>200){cancelCast();OlympusBosses.abandon(l,this,owner);discard();return;}
            if(!debug&&isCasting()){cancelCast();idleTicks=12;}
        }else{absence=0;if(introTicks()==0)combatTicks++;if(tickCount%40==0)OlympusBosses.pulse(l,this,owner);if(debug)for(var p:ps)participants.add(p.getUUID());}
        if(!inArena(position())){cancelCast();getNavigation().stop();if(l.hasChunkAt(home)&&l.noCollision(this,getBoundingBox().move(center(home).subtract(position()))))setPos(center(home));else{OlympusBosses.abandon(l,this,owner);discard();}return;}
        if(introTicks()>0){awakening(l);return;}
        for(int i=0;i<cooldowns.length;i++)if(cooldowns[i]>0)cooldowns[i]--;
        if(poiseLock>0)poiseLock--;else if(poise>0&&tickCount%60==0)poise--;
        if(entityData.get(TRANSITION)>0){entityData.set(TRANSITION,entityData.get(TRANSITION)-1);drive(l,Vec3.ZERO);return;}
        if(isChaos()&&chaosShiftCooldown>0)chaosShiftCooldown--;
        if(isChaos()&&chaosShift()>0){int ticks=chaosShift();if(ticks==9&&chaosShiftDestination!=null&&moveSafe(l,chaosShiftDestination))BossEncounterSounds.life(l,position(),true,"shift_arrive",1.20f);
            entityData.set(CHAOS_SHIFT,ticks-1);drive(l,Vec3.ZERO);if(ticks==1){idleTicks=12;chaosShiftDestination=null;}return;}
        if(stagger>0){stagger--;entityData.set(STAGGER,stagger);getNavigation().stop();drive(l,Vec3.ZERO);return;}
        if(isCasting()){
            int i=attackIndex(),age=attackTick();plan=skills()[i];castMovement(l,plan,age);
            if(collapsing())temporalCollapse(l,ps,age);
            else if(isChaos())chaosOrigin(l,ps,i,age);
            else if(ChronosLaw.enabled(i))chronosLaw(l,ps,i,age);
            else if(age==plan.windup()){sound(l,attackOrigin(),releaseSound(i),1.3f,isChaos()?.7f:.8f);}
            if(!isChaos()&&!collapsing()&&!ChronosLaw.enabled(i)&&plan.activeNow(age)){
                int a=plan.activeAt(age);
                if((isChaos()&&(i==1&&a==18||i==3&&(a==17||a==38)||i==4&&a==20||i==6&&a==32||i==7&&(a==14||a==26)||i==8&&a==22))||(!isChaos()&&(i==1&&a==20||i==3&&a==24||i==6&&(a==23||a==43)||i==7&&(a==12||a==24)||i==8&&a==22)))sound(l,attackTarget(),releaseSound(i),1.0f,.85f+a*.004f);
                if(isChaos())chaos(l,ps,i,plan.activeAt(age),attackOrigin(),attackTarget(),attackDirection());
                else cronus(l,ps,i,plan.activeAt(age),attackOrigin(),attackTarget(),attackDirection());
                if(!isCasting())return;
            }
            if(age+1>=plan.duration()){cooldowns[i]=collapsing()?TemporalCollapse.COOLDOWN:(combatTicks>(isChaos()?8400:6000))?plan.cooldown()*85/100:plan.cooldown();last=i;cancelCast();idleTicks=0;if(poiseLock==0&&poise>=(isChaos()?205:145))staggerNow(l,isChaos()?29:31,false);updatePhase(l);}else entityData.set(AGE,age+1);
            return;
        }
        updatePhase(l);if(entityData.get(TRANSITION)>0)return;
        if(ps.isEmpty()){drive(l,Vec3.ZERO);return;}
        ServerPlayer target=chooseTarget(ps);acquire(target);if(target==null)return;
        if(idleTicks>0){idleTicks--;pursue(l,target);return;}
        int attack=select(l,target);if(attack>=0)begin(target,attack);else{pursue(l,target);idleTicks=1;}
    }
    @Override public boolean hurtServer(ServerLevel level,DamageSource source,float amount){
        if(introTicks()>0||isChaos()&&transitionTicks()>0)return false;
        if(source.getEntity() instanceof ServerPlayer p){
            if(creativePreview&&!p.getUUID().equals(owner))return false;
            boolean nearDebug=debug&&p.level()==level()&&p.isCreative()&&distance(p.position(),position())<=32;
            if(!nearDebug){
                if(!inArenaPlayer(p)||(!debug&&!participants.contains(p.getUUID())&&participants.size()>=4))return false;
                if(!debug)participants.add(p.getUUID());
                double range=distance(p.position(),position());
                if(range>32){
                    // A distant initiator becomes a real pursuit target. No free firing beyond the leash,
                    // behind terrain, or while pathing is blocked; within normal skill range damage is unchanged.
                    if(threatTicks<=0||!p.getUUID().equals(rangedThreat))stalledTicks=0;
                    rangedThreat=p.getUUID();threatTicks=140;
                    if(!clear(level,position().add(0,1.5,0),p.position().add(0,1.0,0))
                        ||range>48&&p.getUUID().equals(acquiredTarget)&&stalledTicks>30)return false;
                    amount*=Math.clamp(1-(range-32)/(detectionRange()-32.0),isChaos()?.12:.18,.86);
                }
            }
        }
        if(isChaos()&&source.getEntity() instanceof ServerPlayer){int cat=source.getDirectEntity() instanceof AbstractArrow?1:source.getDirectEntity()==source.getEntity()?0:2;if(tickCount>chaosResistanceUntil||cat!=chaosResistanceType){chaosResistanceType=cat;chaosResistanceStacks=0;}chaosResistanceUntil=tickCount+120;amount*=1-Math.min(.18f,chaosResistanceStacks*.025f);chaosResistanceStacks=Math.min(8,chaosResistanceStacks+1);}
        if(stagger>0)amount*=isChaos()?1.3f:1.25f;
        else if(guardActive()&&(isChaos()||frontal(source)))amount*=isChaos()?(phase()>=4?.60f:.68f):(phase()>=2?.62f:.72f);
        else if(!isChaos()&&isCasting()&&attackTick()>=windupTicks()+activeTicks()&&!frontal(source))amount*=1.12f;
        float before=effectiveHealth();boolean outcome;damageInProgress=true;
        try{outcome=super.hurtServer(level,source,amount);}finally{damageInProgress=false;}
        float after=effectiveHealth();outcome=outcome||after<before;
        if(outcome&&after<before&&isAlive()&&tickCount-lastEncounterHurtCue>=7){
            lastEncounterHurtCue=tickCount;BossEncounterSounds.life(level,position(),isChaos(),"hurt",.72f);
        }
        if(outcome&&source.getEntity() instanceof ServerPlayer p){double damage=Math.max(0,before-after);contribution.merge(p.getUUID(),damage,Double::sum);participants.add(p.getUUID());

            if(isAlive()&&poiseLock==0){poise+=Math.min(10,Math.round((float)damage*.6f));

                if(!isChaos()&&attackIndex()==6&&isCasting()){channelDamage+=(float)damage;if(channelDamage>=45)staggerNow(level,28,true);}
                if(poise>=(isChaos()?205:145)&&!isCasting())staggerNow(level,isChaos()?29:31,false);}}
        if(pendingDeath!=null){DamageSource lethal=pendingDeath;pendingDeath=null;settleDeath(level,lethal);}
        return outcome;
    }
    private void settleDeath(ServerLevel level,DamageSource source){
        if(settled)return;settled=true;
        BossEncounterSounds.life(level,position(),isChaos(),"death",1.25f);
        if(!debug){
            if(contribution.values().stream().anyMatch(d->d>0))OlympusBosses.victory(level,this,owner,contribution,source);
            else OlympusBosses.abandon(level,this,owner);
        }
    }
    @Override public void die(DamageSource s){
        if(!settled&&level() instanceof ServerLevel level){
            cancelCast();bar.removeAllPlayers();
            if(damageInProgress)pendingDeath=s;else settleDeath(level,s);
        }
        super.die(s);
    }
    @Override protected void addAdditionalSaveData(ValueOutput o){super.addAdditionalSaveData(o);o.putBoolean("Configured",configured);o.putBoolean("Debug",debug);o.putBoolean("CreativePreview",creativePreview);o.putBoolean("Settled",settled);o.putInt("BossPhase",phase());if(isChaos())o.putBoolean("ChaosUltimateUsed",chaosUltimateUsed);o.putInt("HomeX",home.getX());o.putInt("HomeY",home.getY());o.putInt("HomeZ",home.getZ());o.putString("Owner",owner==null?"":owner.toString());o.putInt("FightAge",combatTicks);o.putInt("IntroRemaining",introTicks());o.putBoolean("VitalityV84",true);o.putFloat("VitalityReserve",reserveHealth());var ritual=entityData.get(RITUAL);o.putInt("RitualX",ritual.getX());o.putInt("RitualY",ritual.getY());o.putInt("RitualZ",ritual.getZ());StringJoiner saved=new StringJoiner(",");contribution.forEach((u,d)->saved.add(u+"="+d));o.putString("Contribution",saved.toString());StringJoiner enrolled=new StringJoiner(",");participants.forEach(u->enrolled.add(u.toString()));o.putString("Participants",enrolled.toString());}
    @Override protected void readAdditionalSaveData(ValueInput v){super.readAdditionalSaveData(v);configured=v.getBooleanOr("Configured",false);chaosUltimateUsed=v.getBooleanOr("ChaosUltimateUsed",false);debug=v.getBooleanOr("Debug",true);creativePreview=debug&&v.getBooleanOr("CreativePreview",false);if(creativePreview)xpReward=0;settled=v.getBooleanOr("Settled",false);home=new BlockPos(v.getIntOr("HomeX",getBlockX()),v.getIntOr("HomeY",getBlockY()),v.getIntOr("HomeZ",getBlockZ()));entityData.set(PHASE,Math.clamp(v.getIntOr("BossPhase",1),1,4));
        float savedBody=getHealth(),savedMax=getMaxHealth();getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        if(v.getBooleanOr("VitalityV84",false)){
            super.setHealth(Math.clamp(savedBody,0,getMaxHealth()));
            entityData.set(RESERVE,Math.clamp(v.getFloatOr("VitalityReserve",0f),0,effectiveMaxHealth()-getMaxHealth()));
        }else setEffectiveHealth(effectiveMaxHealth()*Math.clamp(savedBody/Math.max(1,savedMax),0,1));
        getAttribute(Attributes.ARMOR).setBaseValue(phaseArmor());getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(isChaos()?18:14);
        combatTicks=v.getIntOr("FightAge",0);entityData.set(INTRO,Math.clamp(v.getIntOr("IntroRemaining",0),0,introDuration()));entityData.set(RITUAL,new BlockPos(v.getIntOr("RitualX",home.getX()),v.getIntOr("RitualY",home.getY()),v.getIntOr("RitualZ",home.getZ())));try{owner=UUID.fromString(v.getStringOr("Owner",""));}catch(IllegalArgumentException ignored){owner=null;}participants.clear();if(owner!=null)participants.add(owner);for(String uid:v.getStringOr("Participants","").split(",")){try{if(participants.size()<4)participants.add(UUID.fromString(uid));}catch(IllegalArgumentException ignored){}}contribution.clear();for(String pair:v.getStringOr("Contribution","").split(",")){try{String[] e=pair.split("=");double value=Double.parseDouble(e[1]);if(Double.isFinite(value)&&value>0&&contribution.size()<64)contribution.put(UUID.fromString(e[0]),Math.min(value,effectiveMaxHealth()*5));}catch(RuntimeException ignored){}}cancelCast();idleTicks=18;if(isChaos())setNoGravity(true);}
}
