package com.everterra.next.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
import java.util.*;
import static com.everterra.next.boss.BossGeometry.*;

/** Server-authoritative, site-bound Olympian encounter. No persistent weather or block mutation. */
public final class OlympianMiniBossEntity extends PathfinderMob {
    public enum Kind {
        ZEUS("Zeus, Lord of the Storm",920,22,10,18,112,52,.32),
        POSEIDON("Poseidon, Earth-Shaker of the Deep",850,23,11,20,112,55,.28),
        HADES("Hades, King of the Underworld",980,24,12,22,128,50,.26);
        final String title; public final int hp,armor,toughness,damage,range,leash; final double speed;
        Kind(String t,int hp,int armor,int toughness,int damage,int range,int leash,double speed){this.title=t;this.hp=hp;this.armor=armor;this.toughness=toughness;this.damage=damage;this.range=range;this.leash=leash;this.speed=speed;}
    }
    public record Skill(String name,int phase,int windup,int active,int recovery,int cooldown,double range,float cap){
        public int duration(){return windup+active+recovery;}
    }
    private static final Skill[][] SKILLS={
        {new Skill("Sky Verdict",1,18,46,15,95,40,54),new Skill("Thunderstep",1,10,14,15,85,26,36),
         new Skill("Storm Crown",1,22,100,16,190,29,54),new Skill("Heavenfall",1,30,84,20,210,40,54),new Skill("Olympian Judgment",1,42,72,32,440,36,62)},
        {new Skill("Tidal Spear",1,18,30,16,100,16,36),new Skill("Whirlpool Command",1,24,110,18,210,28,54),
         new Skill("Earth-Shaker",1,26,34,20,135,24,52),new Skill("Abyssal Wall",1,24,70,18,180,32,54),new Skill("World Flood",1,44,140,30,480,38,64)},
        {new Skill("Stygian Cleave",1,18,30,20,105,16,40),new Skill("Soul Chain",1,16,65,18,140,18,45),
         new Skill("Underworld Gate",1,26,65,22,180,31,52),new Skill("Styx Eruption",1,24,70,20,175,28,54),new Skill("King's Sentence",1,44,108,30,460,34,64)}
    };
    private static final EntityDataAccessor<Integer> PHASE=intData(),ATTACK=intData(),AGE=intData(),INTRO=intData(),TRANSITION=intData(),WATER=intData(),MOTION=intData(),MOTION_TICK=intData(),MOTION_LEN=intData(),CHAIN=intData(),IMPACT_SERIAL=intData(),IMPACT_INTENSITY=intData();
    private static final EntityDataAccessor<BlockPos> ORIGIN=posData(),TARGET=posData(),SOURCE=posData(),HOME=posData(),AIM=posData(),MOVE_START=posData(),MOVE_END=posData(),IMPACT_POS=posData();
    private static EntityDataAccessor<Integer> intData(){return SynchedEntityData.defineId(OlympianMiniBossEntity.class,EntityDataSerializers.INT);}
    private static EntityDataAccessor<BlockPos> posData(){return SynchedEntityData.defineId(OlympianMiniBossEntity.class,EntityDataSerializers.BLOCK_POS);}
    private final ServerBossEvent bar=new ServerBossEvent(UUID.randomUUID(),Component.literal("Olympian"),BossEvent.BossBarColor.YELLOW,BossEvent.BossBarOverlay.PROGRESS);
    private final int[] cooldown=new int[5], uses=new int[5], lastCast=new int[5];
    private final Map<UUID,Float> totalDamage=new HashMap<>();
    private final Map<Integer,Set<UUID>> contacts=new HashMap<>();
    private final Map<UUID,SeenMotion> observed=new HashMap<>();
    private record SeenMotion(Vec3 p,Vec3 velocity,int tick){}
    private record Context(double distance,double height,double retreat,double tangent,double speed,boolean sight,int crowd,Vec3 direction){}
    private final ArrayDeque<Integer> recent=new ArrayDeque<>();
    private UUID tether,meleeTarget;
    private int meleeAge=-1,meleeCooldown,meleeCount,comboCount,repositions,pressureTicks,dashUses,chainStart;
    private Vec3 meleeAim=Vec3.ZERO,dashStart,dashEnd;
    private int dashFirst,dashLast,dashMode;
    private boolean dashStopped;
    // Independent tactical traversal: no damage or invulnerability. Only
    // empty spell windows may use it; never Thunderstep's swept hit path.
    private int zeusEvadeAge=-1,zeusEvadeCooldown,zeusEvadeLength,zeusLastShiftTick=-1000;
    private double zeusEvadeArc;
    private boolean zeusEvadeInCast;
    private Vec3 zeusEvadeStart,zeusEvadeEnd;
    private int hadesStepAge=-1,hadesStepReady;
    private Vec3 hadesStepStart,hadesStepEnd;
    private int motionId,lastImpactTick=-1;
    private final Map<String,Integer> cueTicks=new HashMap<>();
    private static final int IDLE=0,WALK=1,ORBIT=2,HOVER=3,DASH=4,LUNGE=5,SHADOW=6,RECOVER=7,MELEE=8;
    private final Map<UUID,Double> contribution=new HashMap<>();
    private final Set<UUID> participants=new LinkedHashSet<>();
    private UUID locked;
    private boolean configured,debug=true,settled,damaging;
    private DamageSource pendingDeath;
    private int absence,rest=10,healBudget,confirmedHits;
    private int routeTicks,stalledTicks,prepareTicks,prepareMin,pendingSkill=-1,orbitSign=1,farChaseTicks;
    private boolean pendingCombo;
    private UUID pendingTarget;
    private Vec3 steering=Vec3.ZERO,lastChasePosition;
    private double turnStep;
    private Vec3 castDirection=new Vec3(0,0,1);
    private int last=-1, previous=-1;

    public OlympianMiniBossEntity(EntityType<? extends PathfinderMob> t,Level l){super(t,l);setPersistenceRequired();xpReward=0;}
    public Kind getKind(){return getType()==OlympianMiniBosses.POSEIDON?Kind.POSEIDON:getType()==OlympianMiniBosses.HADES?Kind.HADES:Kind.ZEUS;}
    public static AttributeSupplier.Builder attributes(Kind k){return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,k.hp).add(Attributes.ARMOR,k.armor)
        .add(Attributes.ARMOR_TOUGHNESS,k.toughness).add(Attributes.KNOCKBACK_RESISTANCE,.82).add(Attributes.MOVEMENT_SPEED,k.speed).add(Attributes.FOLLOW_RANGE,k.range).add(Attributes.ATTACK_DAMAGE,k.damage);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(PHASE,1);b.define(ATTACK,-1);b.define(AGE,0);b.define(INTRO,0);b.define(TRANSITION,0);b.define(WATER,0);b.define(MOTION,0);b.define(MOTION_TICK,0);b.define(MOTION_LEN,0);b.define(CHAIN,0);b.define(IMPACT_SERIAL,0);b.define(IMPACT_INTENSITY,0);b.define(ORIGIN,BlockPos.ZERO);b.define(TARGET,BlockPos.ZERO);b.define(SOURCE,BlockPos.ZERO);b.define(HOME,BlockPos.ZERO);b.define(AIM,BlockPos.ZERO);b.define(MOVE_START,BlockPos.ZERO);b.define(MOVE_END,BlockPos.ZERO);b.define(IMPACT_POS,BlockPos.ZERO);}
    /** All five skills belong to a single encounter phase. */
    public int phase(){return 1;}
    public int attackIndex(){return entityData.get(ATTACK);}
    public int attackTick(){return entityData.get(AGE);}
    public int introTicks(){return entityData.get(INTRO);}
    public int introDuration(){return 52;}
    public int transitionTicks(){return 0;}
    public BlockPos home(){return entityData.get(HOME);}
    public String title(){return getKind().title;}
    private static Vec3 point(BlockPos p){return Vec3.atBottomCenterOf(p);}
    public Vec3 attackOrigin(){return point(entityData.get(ORIGIN));}
    public Vec3 attackTarget(){return point(entityData.get(TARGET));}
    public Vec3 waterSource(){return point(entityData.get(SOURCE));}
    public boolean hasWaterSource(){return entityData.get(WATER)>0;}
    public int movementMode(){return entityData.get(MOTION);}
    public int movementTick(){return entityData.get(MOTION_TICK);}
    public int movementDuration(){return entityData.get(MOTION_LEN);}
    public Vec3 moveOrigin(){return point(entityData.get(MOVE_START));}
    public Vec3 moveTarget(){return point(entityData.get(MOVE_END));}
    public boolean chainAttached(){return entityData.get(CHAIN)>0;}
    public int comboCount(){return comboCount;}
    public int meleeUses(){return meleeCount;}
    public int tacticalRepositions(){return repositions;}
    public int dashUses(){return dashUses;}
    public int impactSerial(){return entityData.get(IMPACT_SERIAL);}
    public int impactIntensity(){return entityData.get(IMPACT_INTENSITY);}
    public Vec3 impactPosition(){return point(entityData.get(IMPACT_POS));}
    private void impactEvent(ServerLevel l,Vec3 source,int intensity){
        if(!loaded(l,source))return;
        if(lastImpactTick==tickCount){
            if(intensity>impactIntensity()){entityData.set(IMPACT_INTENSITY,intensity);entityData.set(IMPACT_POS,BlockPos.containing(source));}
            return;
        }
        lastImpactTick=tickCount;entityData.set(IMPACT_POS,BlockPos.containing(source));
        entityData.set(IMPACT_INTENSITY,intensity);entityData.set(IMPACT_SERIAL,impactSerial()+1);
    }
    private void motion(int m,int duration){
        if(m!=motionId||entityData.get(MOTION_LEN)!=duration){motionId=m;entityData.set(MOTION,m);entityData.set(MOTION_TICK,0);entityData.set(MOTION_LEN,duration);}
    }
    private void motionTick(){if(movementDuration()>0&&movementTick()<movementDuration())entityData.set(MOTION_TICK,movementTick()+1);}
    public Vec3 attackDirection(){return flat(point(entityData.get(AIM)).subtract(attackOrigin()));}
    public Skill skill(){int i=attackIndex();return i<0||i>=5?null:SKILLS[getKind().ordinal()][i];}
    public static Skill skill(Kind k,int i){return SKILLS[k.ordinal()][i];}
    public int windupTicks(){return skill()==null?0:skill().windup;}
    public int activeTicks(){return skill()==null?0:skill().active;}
    public int attackDuration(){return skill()==null?0:skill().duration();}
    public boolean debug(){return debug;}
    public boolean configured(){return configured;}
    public int confirmedHits(){return confirmedHits;}
    public int skillUses(int i){return uses[i];}
    public void setDebug(boolean v){debug=v;}
    public void configure(BlockPos home){this.entityData.set(HOME,home.immutable());configured=true;debug=false;settled=false;setHealth(getMaxHealth());entityData.set(INTRO,introDuration());entityData.set(PHASE,1);setPersistenceRequired();xpReward=0;bar.setName(Component.literal(title()));}
    public void configure(BlockPos home,boolean debug){configure(home);this.debug=debug;}
    @Override public boolean removeWhenFarAway(double d){return false;}
    @Override public void checkDespawn(){}
    @Override public void startSeenByPlayer(ServerPlayer p){super.startSeenByPlayer(p);if(!p.isSpectator())bar.addPlayer(p);}
    @Override public void stopSeenByPlayer(ServerPlayer p){super.stopSeenByPlayer(p);bar.removePlayer(p);}
    @Override public void onRemoval(Entity.RemovalReason reason){bar.removeAllPlayers();super.onRemoval(reason);}
    private boolean within(Vec3 p){return distance(p,point(home()))<=getKind().leash&&Math.abs(p.y-home().getY())<=16;}
    private boolean eligible(ServerPlayer p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&p.level()==level()&&within(p.position());}
    private boolean loaded(ServerLevel l,Vec3 p){BlockPos pos=BlockPos.containing(p);return within(p)&&l.hasChunkAt(pos)&&l.getWorldBorder().isWithinBounds(pos);}
    private boolean clear(ServerLevel l,Vec3 a,Vec3 b){
        if(!loaded(l,a)||!loaded(l,b))return false;
        int n=Math.max(1,(int)Math.ceil(a.distanceTo(b)/4));for(int i=0;i<=n;i++){Vec3 p=a.lerp(b,(double)i/n);if(!l.hasChunkAt(BlockPos.containing(p)))return false;}
        var hit=l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
        return hit.getType()!=HitResult.Type.BLOCK||hit.getLocation().distanceToSqr(b)<.14;
    }
    private boolean visible(ServerLevel l,Vec3 source,Entity p){
        Vec3 from=source.add(0,1,0);AABB b=p.getBoundingBox();Vec3 center=b.getCenter();
        if(clear(l,from,center))return true;
        Vec3 close=new Vec3(Math.clamp(from.x,b.minX+.01,b.maxX-.01),Math.clamp(from.y,b.minY+.05,b.maxY-.05),Math.clamp(from.z,b.minZ+.01,b.maxZ-.01));
        return clear(l,from,close);
    }
    private void face(Vec3 direction){
        if(direction.horizontalDistanceSqr()<.0001)return;
        double yaw=Math.toDegrees(Math.atan2(-direction.x,direction.z)),error=net.minecraft.util.Mth.wrapDegrees(yaw-getYRot());
        double limit=switch(getKind()){case ZEUS->12.;case POSEIDON->9.;case HADES->8.;};
        double accel=switch(getKind()){case ZEUS->3.6;case POSEIDON->2.7;case HADES->2.4;};
        double goal=Math.clamp(error*.38,-limit,limit);
        turnStep+=Math.clamp(goal-turnStep,-accel,accel);
        if(Math.signum(turnStep)==Math.signum(error)&&Math.abs(turnStep)>Math.abs(error))turnStep=error;
        if(Math.abs(error)<.10)turnStep=0;
        float y=(float)(getYRot()+turnStep);setYRot(y);setYHeadRot(y);setYBodyRot(y);
    }
    private double yawError(Vec3 dir){
        return Math.abs(net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(Math.atan2(-dir.x,dir.z))-getYRot()));
    }
    private boolean loadedBody(ServerLevel l,AABB box){
        for(double x:new double[]{box.minX,box.maxX})for(double z:new double[]{box.minZ,box.maxZ}){
            BlockPos q=BlockPos.containing(x,box.minY,z);
            if(!l.hasChunkAt(q)||!l.getWorldBorder().isWithinBounds(q))return false;
        }
        return true;
    }
    /** Direct motion on the already generated court, with acceleration and
     * collision checks. Vanilla navigation is reserved for blocked paths. */
    private boolean drive(ServerLevel l,Vec3 wish,boolean hover){
        getNavigation().stop();routeTicks=0;
        Kind kind=getKind();boolean stopping=wish.horizontalDistance()<.015;
        double response=stopping?.43:switch(kind){case ZEUS->.34;case POSEIDON->.25;case HADES->.22;};
        double maxStep=stopping?.18:switch(kind){case ZEUS->.145;case POSEIDON->.105;case HADES->.09;};
        Vec3 change=new Vec3((wish.x-steering.x)*response,0,(wish.z-steering.z)*response);
        if(change.horizontalDistance()>maxStep)change=change.scale(maxStep/change.horizontalDistance());
        Vec3 next=steering.add(change);
        double vx=next.x,vz=next.z,vy=hover?steering.y+Math.clamp((wish.y-steering.y)*.34,-.046,.046):-.085;
        double cap=switch(kind){case ZEUS->hover?.46:.44;case POSEIDON->isInWater()?.48:.41;case HADES->.37;};
        double h=Math.hypot(vx,vz);
        if(h>cap){vx*=cap/h;vz*=cap/h;}
        if(Math.hypot(vx,vz)<.014){vx=vz=0;}
        if(hover)vy=Math.clamp(vy,-.18,.15);
        Vec3 step=new Vec3(vx,vy,vz);AABB body=getBoundingBox().move(step);
        if(!loaded(l,position().add(step))||!loadedBody(l,body)){
            steering=Vec3.ZERO;setNoGravity(false);return false;
        }
        // Never walk into a drop or off the arena. A shallow natural pool
        // supports Poseidon's swimming steps; no block edits or flight tickets.
        if(!hover&&!isInWater()&&l.noCollision(this,body.move(0,-.85,0))
                &&l.getFluidState(BlockPos.containing(position().add(step))).isEmpty()){
            steering=Vec3.ZERO;setNoGravity(false);return false;
        }
        setNoGravity(hover);Vec3 before=position();move(MoverType.SELF,step);
        Vec3 actual=position().subtract(before);
        steering=new Vec3(actual.x,hover?actual.y:0,actual.z);
        // Direct displacement is the movement for this tick, not an additional
        // impulse for travel() to apply a second time on the following tick.
        Vec3 impulse=getDeltaMovement();
        setDeltaMovement(0,hover?0:Math.clamp(impulse.y,-.2,.2),0);
        if(hover&&wish.y<=0&&getY()<=home().getY()+.06){setNoGravity(false);steering=new Vec3(steering.x,0,steering.z);}
        return actual.horizontalDistanceSqr()>.00015;
    }
    private boolean hovering(){return getKind()==Kind.ZEUS&&getY()>home().getY()+.12&&getY()<home().getY()+5.6;}
    private void brake(ServerLevel l){
        boolean hover=hovering();
        double land=hover?Math.clamp((home().getY()-getY())*.22,-.16,0):0;
        drive(l,new Vec3(0,land,0),hover);
    }
    private boolean routeAround(ServerLevel l,Vec3 direction,double distance){
        double reach=Math.min(13,distance);
        for(int angle:new int[]{0,orbitSign*38,-orbitSign*38,75,-75}){
            Vec3 q=position().add(BossGeometry.rotate(direction,angle).scale(reach));
            for(int dy:new int[]{0,1,-1,2,-2}){
                Vec3 dest=q.add(0,dy,0);AABB body=getBoundingBox().move(dest.subtract(position()));
                if(!loaded(l,dest)||!loadedBody(l,body)||!l.noCollision(this,body))continue;
                BlockPos floor=BlockPos.containing(dest).below();
                if(!l.hasChunkAt(floor)||l.getBlockState(floor).getCollisionShape(l,floor).isEmpty())continue;
                boolean loaded=true;for(int step=0;step<=5;step++)if(!l.hasChunkAt(BlockPos.containing(position().lerp(dest,step/5.)))){loaded=false;break;}
                if(!loaded)continue;
                var follow=getAttribute(Attributes.FOLLOW_RANGE);double old=follow.getBaseValue();
                boolean routed;try{follow.setBaseValue(22);routed=getNavigation().moveTo(dest.x,dest.y,dest.z,1.25);}finally{follow.setBaseValue(old);}
                if(routed){routeTicks=27;steering=Vec3.ZERO;setNoGravity(false);return true;}
            }
        }return false;
    }
    private void observe(List<ServerPlayer> ps){
        var live=new HashSet<UUID>();
        for(var p:ps){
            UUID id=p.getUUID();live.add(id);var prev=observed.get(id);
            Vec3 velocity=Vec3.ZERO;
            if(prev!=null){int dt=Math.max(1,tickCount-prev.tick);Vec3 delta=p.position().subtract(prev.p).scale(1.0/dt);
                if(delta.lengthSqr()<4)velocity=prev.velocity.lerp(delta,.36);}
            observed.put(id,new SeenMotion(p.position(),velocity,tickCount));
        }
        observed.keySet().retainAll(live);
    }
    private Context context(ServerLevel l,ServerPlayer p,int crowd){
        Vec3 direction=flat(p.position().subtract(position()));var m=observed.get(p.getUUID());Vec3 v=m==null?Vec3.ZERO:m.velocity;
        return new Context(distance(position(),p.position()),p.getY()-getY(),v.dot(direction),v.dot(perp(direction)),v.horizontalDistance(),visible(l,position(),p),crowd,direction);
    }
    private void chase(ServerLevel l,ServerPlayer p){
        Context c=context(l,p,1);double d=c.distance;Vec3 dir=c.direction;face(dir);
        if(farChaseTicks>0)farChaseTicks--;
        if(pressureTicks>0)pressureTicks--;
        double previousMove=lastChasePosition==null?0:distance(lastChasePosition,position());
        if(routeTicks>0&&!getNavigation().isDone()&&d>6){
            --routeTicks;motion(WALK,0);stalledTicks=previousMove>.035?0:stalledTicks+1;
            if(stalledTicks<22){lastChasePosition=position();return;}
            getNavigation().stop();routeTicks=0;
        }
        Kind k=getKind();double stand=switch(k){case ZEUS->6.0;case POSEIDON->3.8;case HADES->4.6;};
        double cap=switch(k){
            case ZEUS->d>15?.42:.31;
            case POSEIDON->isInWater()?.46:d>15?.39:.30;
            case HADES->d>15?.36:.27;
        };
        double fwd=Math.clamp((d-stand)*.10+(c.retreat>.065?.055:0),-.11,cap);
        // Circling, pressure step or measured retreat rather than a constant run.
        if(c.retreat<-.07&&d<5)fwd=Math.min(fwd,-.09);
        if(pressureTicks>0&&d<7)fwd=Math.min(fwd,k==Kind.HADES?-.16:-.10);
        if(d<3)fwd=Math.min(fwd,-.08);
        double lateral=k==Kind.ZEUS?(d<13?.32:d<24?.19:.075):d<9?(k==Kind.POSEIDON?.18:.13):.04;
        if(Math.abs(c.tangent)>.07&&d<12)lateral+=.07;
        if(!c.sight)lateral+=.07;
        if(tickCount%67==0||stalledTicks==6)orbitSign=-orbitSign;
        double side=lateral*orbitSign;
        if(Math.abs(yawError(dir))>65){fwd*=.50;side*=.65;}
        boolean ahead=k==Kind.ZEUS&&d>11&&d<29&&Math.abs(p.getY()-home().getY())<3&&tickCount%90<30&&c.sight;
        boolean hover=ahead||hovering();double lift=hover?Math.clamp((home().getY()+(ahead?.85:0)-getY())*.20,-.16,.13):0;
        if(ahead&&d>16)fwd=Math.min(.43,Math.max(fwd,.32));
        Vec3 travel=dir;
        // Lead a running or circling target slightly while keeping the face
        // oriented to the actual player. The lead point is bounded and loaded.
        var seen=observed.get(p.getUUID());
        if(c.sight&&d>7&&seen!=null&&seen.velocity.horizontalDistance()>.05){
            Vec3 projected=p.position().add(seen.velocity.scale(Math.min(7,d*.3)));
            if(loaded(l,projected)&&clear(l,position().add(0,1,0),projected.add(0,1,0)))travel=flat(projected.subtract(position()));
        }
        Vec3 wish=travel.scale(fwd).add(perp(dir).scale(side)).add(0,lift,0);
        boolean moved=drive(l,wish,hover);
        if(!moved&&wish.horizontalDistance()>.07){
            stalledTicks=Math.min(100,stalledTicks+1);
            if(stalledTicks>=5){
                if(tickCount%7==0&&d>6&&routeAround(l,dir,d)){repositions++;motion(WALK,0);}
                else if(tickCount%4==0&&drive(l,perp(dir).scale(.23*orbitSign),hover)){repositions++;}
            }
        }else stalledTicks=0;
        if(hover)motion(HOVER,0);else if(moved){
            boolean orbit=Math.abs(side)>Math.abs(fwd)*.8;if(orbit&&movementMode()!=ORBIT)repositions++;motion(orbit?ORBIT:WALK,0);
        }else motion(IDLE,0);
        lastChasePosition=position();
    }
    private List<ServerPlayer> players(ServerLevel l){
        List<ServerPlayer> nearby=new ArrayList<>(l.getPlayers(this::eligible,16));
        nearby.sort(Comparator.comparingDouble(p->p.distanceToSqr(this)));
        if(debug)return nearby;
        for(var p:nearby)if(participants.size()<4&&distance(p.position(),point(home()))<32)participants.add(p.getUUID());
        return nearby.stream().filter(p->participants.contains(p.getUUID())).toList();
    }
    private ServerPlayer selectTarget(List<ServerPlayer> ps){return ps.stream().min(Comparator.comparingDouble(p->p.distanceToSqr(this)-Math.min(70,contribution.getOrDefault(p.getUUID(),0.0)*.1))).orElse(null);}
    private boolean legal(ServerLevel l,ServerPlayer p,int i){
        return i>=0&&i<5&&cooldown[i]<=0&&distance(position(),p.position())<=SKILLS[getKind().ordinal()][i].range+3
            &&Math.abs(p.getY()-getY())<=5.0&&visible(l,position(),p);
    }
    /** Follow-ups only gain an advantage when the current target state
     * makes the tactical transition useful, never from a fixed chain. */
    private double comboChance(int prior,int next,Context c){
        double d=c.distance,side=Math.abs(c.tangent),ret=c.retreat;
        return switch(getKind()){
            case ZEUS -> prior==0&&next==1&&(ret>.04||d>11)?.64:
                prior==1&&next==2&&(side>.045||d<11)?.50:
                prior==2&&next==3&&(ret>.04||c.speed>.10)?.55:
                prior==3&&next==4&&(c.crowd>1||d<15)?.34:0;
            case POSEIDON -> prior==0&&next==2&&(d<10&&(ret<.025||side>.06))?.57:
                prior==1&&next==3&&(ret>.035||d>13)?.65:
                prior==2&&next==1&&(side>.06||d>11)?.52:
                prior==3&&next==4&&(c.crowd>1||d<19)?.30:0;
            case HADES -> prior==1&&next==0&&d<11?.62:
                prior==2&&next==3&&(side>.04||d>10)?.56:
                prior==0&&next==2&&(ret>.05||d>10||d<3.8)?.52:
                prior==3&&next==4&&(c.crowd>1||d<15)?.30:0;
        };
    }
    private double patternPenalty(int next){
        Integer[] h=recent.toArray(Integer[]::new);int pairs=0,triples=0;
        for(int j=0;j+1<h.length;j++)if(h[j]==last&&h[j+1]==next)pairs++;
        for(int j=0;j+2<h.length;j++)if(h[j]==previous&&h[j+1]==last&&h[j+2]==next)triples++;
        // A repeating full five-skill rotation incurs overlapping pair
        // and triple penalties. Prioritization can still react to context.
        return Math.min(18,5.5*pairs)+Math.min(27,12.*triples);
    }
    private double contextWeight(int i,Context c){
        double d=c.distance,ret=c.retreat,side=Math.abs(c.tangent),s=c.speed;
        return switch(getKind()){
            case ZEUS->switch(i){
                case 0->(d>13?7:0)+(s<.055?6:0);
                case 1->(d>6&&d<23?8:0)+(ret>.075?8:0)+(d<4?3:0);
                case 2->(side>.065?9:0)+(d>6&&d<24?5:0)+2*Math.min(3,c.crowd-1);
                case 3->(d>10?7:0)+(s>.12?7:0);
                default->(d<25?6:0)+4*Math.min(3,c.crowd-1);
            };
            case POSEIDON->switch(i){
                case 0->(d<12?9:0)+(ret<-.045?5:0);
                case 1->(d>6?6:0)+(s>.085?5:0)+3*Math.min(3,c.crowd-1);
                case 2->(d<13?7:0)+(side>.06?7:0)+(ret<-.06?4:0);
                case 3->(d>9?8:0)+(ret>.06?7:0);
                default->(d<25?5:0)+4*Math.min(3,c.crowd-1);
            };
            case HADES->switch(i){
                case 0->(d<11?11:0)+(ret<-.045?6:0);
                case 1->(d>5&&d<17?9:0)+(ret>.06?7:0);
                case 2->(d>11||d<4?10:0)+(side>.08?6:0);
                case 3->(d>8?6:0)+(side>.055?8:0);
                default->(d<25?6:0)+4*Math.min(3,c.crowd-1);
            };
        };
    }
    private int selectSkill(ServerLevel l,ServerPlayer p,int crowd){
        Context c=context(l,p,crowd);double d=c.distance;pendingCombo=false;
        if(!c.sight||Math.abs(c.height)>5||d>16&&farChaseTicks>0)return -1;
        int least=Arrays.stream(uses).min().orElse(0),total=Arrays.stream(uses).sum();
        var legalSkills=new ArrayList<Integer>();
        for(int i=0;i<5;i++)if(legal(l,p,i))legalSkills.add(i);
        if(legalSkills.isEmpty())return -1;
        if(legalSkills.size()>1)legalSkills.remove(Integer.valueOf(last));
        // Whole repertoire is visible in a sustained fight: context remains
        // the selector, but an unused legal ability receives priority after
        // the first four natural spells rather than being starved indefinitely.
        if(getKind()==Kind.ZEUS&&total>=4&&legalSkills.stream().anyMatch(i->uses[i]==0))
            legalSkills.removeIf(i->uses[i]>0);
        double[] score=new double[5],weights=new double[5];boolean[] combo=new boolean[5];
        double best=Double.NEGATIVE_INFINITY;
        for(int i:legalSkills){
            int rep=0;int age=recent.size();for(var old:recent){if(age--<=6&&old==i)rep++;}
            combo[i]=comboChance(last,i,c)>random.nextDouble();
            double neglect=uses[i]==0?Math.min(27,Math.max(0,total-2)*4.5):
                Math.clamp((tickCount-lastCast[i]-500)/95.,0,12);
            score[i]=30-Math.min(9,(uses[i]-least)*2.4)-4.5*rep-(i==last?17:0)-(i==previous?5:0)
                +1.30*contextWeight(i,c)+(combo[i]?8:0)-patternPenalty(i)+neglect-(i==4?8:0);
            if(i==4&&distance(p.position(),point(home()))>24)score[i]-=15;
            best=Math.max(best,score[i]);
        }
        // Softmax over legal candidates: strong context remains favored,
        // but near-best alternate skills retain meaningful probability.
        // Tiny nonzero weight prevents a legal alternative being excluded
        // forever by a once-established order.
        double sum=0;
        for(int i:legalSkills){weights[i]=.045+Math.exp((score[i]-best)/13.0);sum+=weights[i];}
        double roll=random.nextDouble()*sum;
        int selected=legalSkills.get(legalSkills.size()-1);
        for(int i:legalSkills){roll-=weights[i];if(roll<=0){selected=i;break;}}
        pendingCombo=combo[selected];return selected;
    }
    private void beginApproach(ServerPlayer p,int i){
        pendingTarget=p.getUUID();pendingSkill=i;prepareTicks=0;prepareMin=1+random.nextInt(4);
    }
    private void resetApproach(){pendingSkill=-1;pendingTarget=null;prepareTicks=0;pendingCombo=false;}
    private boolean prepare(ServerLevel l,List<ServerPlayer> ps){
        if(pendingSkill<0)return false;
        ServerPlayer p=null;for(var q:ps)if(q.getUUID().equals(pendingTarget)){p=q;break;}
        if(p==null||!legal(l,p,pendingSkill)){resetApproach();return false;}
        Vec3 aim=flat(p.position().subtract(position()));face(aim);prepareTicks++;
        boolean mobile=getKind()==Kind.ZEUS&&pendingSkill!=1;
        if(mobile){double range=distance(position(),p.position());boolean air=hovering();
            double lead=Math.clamp((range-7)*.045,-.11,.13);
            drive(l,aim.scale(lead).add(perp(aim).scale(.18*orbitSign)).add(0,air?-.11:0,0),air);motion(air?HOVER:ORBIT,0);
        }else{motion(RECOVER,0);brake(l);}
        if(prepareTicks>=10||prepareTicks>=prepareMin&&(mobile?yawError(aim)<28:steering.horizontalDistance()<.047&&!hovering()&&yawError(aim)<13)){
            int chosen=pendingSkill;boolean combo=pendingCombo&&comboChance(last,chosen,context(l,p,ps.size()))>0;
            resetApproach();previous=last;last=chosen;if(combo)comboCount++;
            begin(l,p,chosen);
        }
        return true;
    }
    private void cue(ServerLevel l,Vec3 p,String name,float volume,float pitch){
        if(!loaded(l,p))return;
        int minimum=name.startsWith("move.")?12:name.endsWith(".impact")?8:0;
        if(tickCount-cueTicks.getOrDefault(name,-100000)<minimum)return;
        SoundEvent sound=OlympianMiniBosses.cue(getKind(),name);if(sound!=null){
            cueTicks.put(name,tickCount);l.playSound(null,p.x,p.y,p.z,sound,SoundSource.HOSTILE,volume,pitch);
            // Native QA opt-in only: record the successfully dispatched event,
            // not predicted client VFX. Includes exact authoritative cast clock.
            if(Boolean.getBoolean("everterra.qa.audioKeyframes")){
                Skill kf=skill();
                System.out.printf(Locale.ROOT,"[ET_AUDIO_KF] game=%d entity=%d god=%s skill=%d age=%d windup=%d active=%d duration=%d event=%s volume=%.3f pitch=%.3f x=%.3f y=%.3f z=%.3f%n",
                    l.getGameTime(),getId(),getKind().name().toLowerCase(Locale.ROOT),attackIndex(),attackTick(),kf==null?0:kf.windup(),kf==null?0:kf.active(),kf==null?0:kf.duration(),name,volume,pitch,p.x,p.y,p.z);
            }
        }
    }
    private void markTarget(Vec3 p){entityData.set(TARGET,BlockPos.containing(p));}
    private void waterSearch(ServerLevel l,Vec3 from){
        entityData.set(WATER,0);entityData.set(SOURCE,BlockPos.containing(from));
        double best=Double.POSITIVE_INFINITY;BlockPos chosen=null;
        // Fixed work, only existing loaded water; no fake sources, no source-block edits.
        BlockPos center=BlockPos.containing(from);
        for(int radius:new int[]{0,3,6,9,12,18,24,30,36,42})for(int k=0;k<(radius==0?1:16);k++){
            double angle=k*Math.PI/8;
            int x=center.getX()+(int)Math.round(radius*Math.cos(angle)),z=center.getZ()+(int)Math.round(radius*Math.sin(angle));
            for(int y:new int[]{0,-1,-2,1,-3,-4,2,-6,3,-8}){
                BlockPos q=new BlockPos(x,center.getY()+y,z);Vec3 at=point(q);
                if(!loaded(l,at)||!l.getFluidState(q).is(FluidTags.WATER)||l.getFluidState(q.above()).is(FluidTags.WATER))continue;
                double score=at.distanceToSqr(from);if(score<best){chosen=q;best=score;}
            }
            if(chosen!=null&&best<=radius*radius)break;
        }
        if(chosen!=null){entityData.set(WATER,1);entityData.set(SOURCE,chosen);}
    }
    public float waterScale(){return hasWaterSource()?1f:.65f;}
    private void begin(ServerLevel l,ServerPlayer p,int i){
        Skill s=SKILLS[getKind().ordinal()][i];locked=p.getUUID();
        if(distance(position(),p.position())>16)farChaseTicks=27+random.nextInt(11);
        // The stored origin is the attack reference, not the moving body.
        entityData.set(ORIGIN,blockPosition());markTarget(p.position());entityData.set(AIM,BlockPos.containing(p.position()));castDirection=attackDirection();
        if(getKind()==Kind.POSEIDON)waterSearch(l,p.position());
        entityData.set(ATTACK,i);entityData.set(AGE,0);totalDamage.clear();contacts.clear();tether=null;entityData.set(CHAIN,0);healBudget=25;
        recent.addLast(i);while(recent.size()>14)recent.removeFirst();
        uses[i]++;lastCast[i]=tickCount;
        // Small positive, per-cast jitter; never shorten the authored
        // recovery or cooldown. Avoid a repeated cast becoming ready
        // at the exact same instant every rotation.
        cooldown[i]=Math.max(s.cooldown,s.duration()+6)+random.nextInt(5+Math.min(20,s.cooldown/12));
        planDash(l,p,i);
        getNavigation().stop();routeTicks=0;face(castDirection);
        cue(l,position(),i+".charge",1.35f,1f);
        for(var q:players(l))q.sendOverlayMessage(Component.literal(title()+" | "+s.name));
    }
    private void cancel(){hadesStepAge=-1;hadesStepStart=hadesStepEnd=null;resetApproach();entityData.set(ATTACK,-1);entityData.set(AGE,0);entityData.set(WATER,0);entityData.set(CHAIN,0);
        totalDamage.clear();contacts.clear();locked=tether=null;dashStart=dashEnd=null;dashStopped=false;meleeAge=-1;meleeTarget=null;
        zeusEvadeAge=-1;zeusEvadeInCast=false;zeusEvadeStart=zeusEvadeEnd=null;getNavigation().stop();setNoGravity(false);motion(RECOVER,0);}
    private void push(ServerLevel l,Entity p,Vec3 v){
        // Stronger physical reaction only for Zeus, without adding damage or reach.
        boolean lightning=getKind()==Kind.ZEUS;double cap=lightning?(p instanceof ServerPlayer?.64:.86):.52;
        if(lightning&&v.horizontalDistanceSqr()>.0001)v=new Vec3(v.x*1.70,Math.max(v.y,p.onGround()?.32:.12),v.z*1.70);
        double horizontal=v.horizontalDistance();if(horizontal>cap)v=new Vec3(v.x*cap/horizontal,v.y,v.z*cap/horizontal);
        Vec3 current=p.getDeltaMovement();if(current.horizontalDistance()>.85&&current.x*v.x+current.z*v.z>0)v=new Vec3(v.x*.25,v.y,v.z*.25);
        double y=Math.clamp(v.y,-.15,lightning&&!(p instanceof ServerPlayer)?.44:.34);Vec3 q=p.position().add(v.x,y,v.z);
        if(loaded(l,q)&&clear(l,p.position().add(0,.8,0),q.add(0,.8,0)))p.push(v.x,y,v.z);
    }
    private boolean hitOnce(ServerLevel l,LivingEntity p,Vec3 source,float amount,int window){
        var touched=contacts.computeIfAbsent(window,k->new HashSet<>());if(touched.contains(p.getUUID()))return false;
        if(!hit(l,p,source,amount))return false;
        touched.add(p.getUUID());return true;
    }
    private static double bodyNear(Entity e,Vec3 o){
        AABB b=e.getBoundingBox();double x=Math.clamp(o.x,b.minX,b.maxX),z=Math.clamp(o.z,b.minZ,b.maxZ);
        return Math.hypot(x-o.x,z-o.z);
    }
    private static double bodyFar(Entity e,Vec3 o){
        AABB b=e.getBoundingBox();return Math.hypot(Math.max(Math.abs(o.x-b.minX),Math.abs(o.x-b.maxX)),Math.max(Math.abs(o.z-b.minZ),Math.abs(o.z-b.maxZ)));
    }
    private static boolean heightOverlap(Entity e,double y,double down,double up){
        AABB b=e.getBoundingBox();return b.maxY>=y-down&&b.minY<=y+up;
    }
    private static boolean diskBody(Entity e,Vec3 o,double r){return bodyNear(e,o)<=r+.05;}
    private static boolean ringBody(Entity e,Vec3 o,double inner,double outer){return bodyNear(e,o)<=outer+.05&&bodyFar(e,o)>=inner-.05;}
    private static boolean sectorBody(Entity e,Vec3 o,Vec3 d,double inner,double outer,double angle){
        if(!ringBody(e,o,inner,outer))return false;AABB b=e.getBoundingBox();
        Vec3 center=b.getCenter();double reach=Math.clamp(along(center,o,d),inner,outer);
        Vec3 ray=o.add(d.scale(reach));double x=Math.clamp(ray.x,b.minX,b.maxX),z=Math.clamp(ray.z,b.minZ,b.maxZ);
        if(sector(new Vec3(x,center.y,z),o,d,inner,outer,angle))return true;
        for(double px:new double[]{b.minX,center.x,b.maxX})for(double pz:new double[]{b.minZ,center.z,b.maxZ})
            if(sector(new Vec3(px,center.y,pz),o,d,inner,outer,angle))return true;
        return false;
    }
    private static boolean waveBody(Entity e,Vec3 o,Vec3 d,double back,double front,double width,double gapCenter,double gapHalf){
        AABB b=e.getBoundingBox();Vec3 c=b.getCenter();double hx=(b.maxX-b.minX)/2,hz=(b.maxZ-b.minZ)/2;
        double along=along(c,o,d),across=across(c,o,d),longHalf=Math.abs(d.x)*hx+Math.abs(d.z)*hz,crossHalf=Math.abs(d.z)*hx+Math.abs(d.x)*hz;
        boolean swept=along+longHalf>=back&&along-longHalf<=front&&across+crossHalf>=-width&&across-crossHalf<=width;
        return swept&&(gapHalf<=0||across-crossHalf<gapCenter-gapHalf||across+crossHalf>gapCenter+gapHalf);
    }
    private int collateralTick=-1,physicalTick=-1;
    private List<Mob> collateralCache=List.of();
    private List<Entity> physicalCache=List.of();
    private boolean collateral(Mob e){return e instanceof Enemy&&e!=this&&!(e instanceof OlympianMiniBossEntity)&&!(e instanceof OlympusBossEntity)&&e.isAlive()&&within(e.position())&&!isAlliedTo(e);}
    private List<LivingEntity> combatTargets(ServerLevel l,List<ServerPlayer> ps){
        if(collateralTick!=tickCount){collateralTick=tickCount;Vec3 h=point(home());collateralCache=l.getEntitiesOfClass(Mob.class,new AABB(h,h).inflate(getKind().leash,12,getKind().leash),this::collateral).stream().sorted(Comparator.comparingDouble(e->e.distanceToSqr(this))).limit(24).toList();}
        List<LivingEntity> out=new ArrayList<>(ps);out.addAll(collateralCache);return out;
    }
    private List<Entity> physicalTargets(ServerLevel l){
        if(physicalTick!=tickCount){physicalTick=tickCount;Vec3 h=point(home());physicalCache=l.getEntities(this,new AABB(h,h).inflate(getKind().leash,12,getKind().leash),e->e.isAlive()&&within(e.position())&&!(e instanceof ServerPlayer)&&!(e instanceof OlympianMiniBossEntity)&&!(e instanceof OlympusBossEntity)&&(e instanceof Mob||e instanceof ItemEntity||e instanceof AbstractBoat)).stream().sorted(Comparator.comparingDouble(e->e.distanceToSqr(this))).limit(32).toList();}return physicalCache;
    }
    private boolean physicalOnce(ServerLevel l,Entity e,Vec3 source,int window,Vec3 force){
        if(!e.isAlive()||!visible(l,source,e))return false;Set<UUID> touched=contacts.computeIfAbsent(window,k->new HashSet<>());if(!touched.add(e.getUUID()))return false;
        push(l,e,force);return true;
    }
    private boolean hit(ServerLevel l,LivingEntity p,Vec3 source,float amount){
        if((p instanceof ServerPlayer sp?!eligible(sp):!(p instanceof Mob mob)||!collateral(mob))||skill()==null||!heightOverlap(p,source.y,5.5,5.5)||!visible(l,source,p))return false;
        float remain=skill().cap-totalDamage.getOrDefault(p.getUUID(),0f);if(remain<=0)return false;
        float damage=Math.min(remain,amount);
        if(!p.hurtServer(l,l.damageSources().mobAttack(this),damage))return false;
        totalDamage.merge(p.getUUID(),damage,Float::sum);confirmedHits++;return true;
    }
    private void fx(ServerLevel l,Vec3 p,int count,double width){
        if(!loaded(l,p))return;
        var type=switch(getKind()){case ZEUS->ParticleTypes.ELECTRIC_SPARK;case POSEIDON->ParticleTypes.SPLASH;case HADES->ParticleTypes.SOUL;};
        l.sendParticles(type,p.x,p.y+.4,p.z,count,width,.65,width,.11);
    }
    private void impact(ServerLevel l,Vec3 source){
        int i=attackIndex();impactEvent(l,source,i==4?3:i==2||i==3?2:1);
        // King's Sentence has a separate final rupture, not a second
        // stacked sample of the generic pulse on the same keyframe.
        if(getKind()==Kind.HADES&&i==4&&attackTick()-skill().windup()==100)
            cue(l,source,"4.final",1.72f,.96f);
        else cue(l,source,i+".impact",1.65f,.94f);
    }
    private void hitDisk(ServerLevel l,List<ServerPlayer> ps,Vec3 c,double radius,float amount,double force){
        if(!loaded(l,c))return;impact(l,c);fx(l,c,16,Math.min(3,radius*.2));
        for(var p:combatTargets(l,ps))if(diskBody(p,c,radius)&&(!(getKind()==Kind.POSEIDON&&attackIndex()==1)||heightOverlap(p,c.y,.42,1.4*waterScale()))&&hit(l,p,c,amount)&&force>0)push(l,p,flat(p.position().subtract(c)).scale(force).add(0,.15,0));
    }
    private boolean gap(Vec3 p,Vec3 o,Vec3 dir,double half){double r=distance(p,o);return r>3&&Math.abs(along(p,o,dir))>=r*Math.cos(Math.toRadians(half));}
    private void ringHit(ServerLevel l,List<ServerPlayer> ps,Vec3 o,Vec3 d,double inner,double outer,float amount,double force,double safeAngle){
        boolean flood=getKind()==Kind.POSEIDON&&attackIndex()==4;
        for(var p:combatTargets(l,ps))if(ringBody(p,o,inner,outer)&&!gap(p.position(),o,d,safeAngle)&&(!flood||floodContact(p,o,outer,waterScale()))&&hit(l,p,o,amount)&&force>0)push(l,p,flat(p.position().subtract(o)).scale(force).add(0,.19,0));
        if(getKind()==Kind.POSEIDON&&force>0)for(var e:physicalTargets(l))if(!(e instanceof Mob m&&collateral(m))&&ringBody(e,o,inner,outer)&&!gap(e.position(),o,d,safeAngle)&&(!flood||floodContact(e,o,outer,waterScale()))&&heightOverlap(e,o.y,1,5.5))physicalOnce(l,e,o,700+attackTick(),flat(e.position().subtract(o)).scale(force).add(0,.19,0));
        impact(l,o);fx(l,o,14,2);
    }
    private static boolean floodContact(Entity e,Vec3 o,double radius,double factor){
        // Flood interior is ankle-deep; high crest exists only near the outward front.
        double depth=bodyFar(e,o)>=radius-3.6*factor?Math.min(5.45,7.1*factor):.78*factor;
        return heightOverlap(e,o.y,.36,depth);
    }
    private boolean safeDashPath(ServerLevel l,Vec3 from,Vec3 to,boolean wet){
        int n=Math.max(2,(int)Math.ceil(from.distanceTo(to)*2));
        for(int i=0;i<=n;i++){
            Vec3 p=from.lerp(to,(double)i/n);AABB body=getBoundingBox().move(p.subtract(position()));
            if(!loaded(l,p)||!loadedBody(l,body)||!l.noCollision(this,body))return false;
            if(!wet&&l.noCollision(this,body.move(0,-.85,0)))return false;
        }
        return true;
    }
    private void planDash(ServerLevel l,ServerPlayer target,int skill){
        dashStart=dashEnd=null;dashStopped=false;dashMode=0;
        Kind k=getKind();double d=distance(position(),target.position());
        Vec3 forward=flat(target.position().subtract(position()));
        double length;
        if(k==Kind.ZEUS&&skill==1){dashFirst=3;dashLast=10;dashMode=DASH;length=Math.clamp(d-3.5,5,9);}
        else if(k==Kind.POSEIDON&&skill==0&&hasWaterSource()&&d>6&&d<13){dashFirst=2;dashLast=8;dashMode=LUNGE;length=Math.clamp(d-5,2,3.5);}
        else if(k==Kind.HADES&&skill==2){dashFirst=6;dashLast=16;dashMode=SHADOW;length=Math.clamp(d*.5,4,8);}
        else{entityData.set(MOVE_START,blockPosition());entityData.set(MOVE_END,blockPosition());return;}
        int[] angles=k==Kind.HADES?(d<6?new int[]{125*orbitSign,-125*orbitSign,180}:new int[]{60*orbitSign,-60*orbitSign,35*orbitSign,0}):
            k==Kind.ZEUS&&d<7?new int[]{80*orbitSign,-80*orbitSign,125*orbitSign}:new int[]{0,25*orbitSign,-25*orbitSign,55*orbitSign,-55*orbitSign};
        Vec3 start=position();boolean water=k==Kind.POSEIDON&&isInWater();
        for(int angle:angles){
            Vec3 candidate=start.add(BossGeometry.rotate(forward,angle).scale(length));
            if(distance(candidate,target.position())<2.1)continue;
            if(!safeDashPath(l,start,candidate,water))continue;
            dashStart=start;dashEnd=candidate;break;
        }
        entityData.set(MOVE_START,BlockPos.containing(start));entityData.set(MOVE_END,BlockPos.containing(dashEnd==null?start:dashEnd));
    }
    private boolean dashFrame(int a){return dashStart!=null&&dashEnd!=null&&!dashStopped&&a>=dashFirst&&a<=dashLast;}
    private Vec3 dash(ServerLevel l,int a){
        Vec3 before=position();if(!dashFrame(a))return before;
        if(a==dashFirst){dashUses++;repositions++;motion(dashMode,dashLast-dashFirst+1);cue(l,before,dashMode==LUNGE?"move.surge":"move.depart",.95f,1f);}
        double t=(a-dashFirst+1)/(double)(dashLast-dashFirst+1),ease=t*t*(3-2*t);
        double arc=dashMode==DASH?Math.sin(Math.PI*t)*.48:0;
        Vec3 desired=dashStart.lerp(dashEnd,ease).add(0,arc,0),step=desired.subtract(before);
        AABB body=getBoundingBox().move(step);
        if(!loaded(l,desired)||!loadedBody(l,body)||!l.noCollision(this,body)){dashStopped=true;entityData.set(MOVE_END,blockPosition());motion(RECOVER,0);return before;}
        setNoGravity(dashMode==DASH);move(MoverType.SELF,step);setDeltaMovement(Vec3.ZERO);steering=Vec3.ZERO;
        if(position().distanceToSqr(desired)>.25){dashStopped=true;entityData.set(MOVE_END,blockPosition());}
        if(a==dashLast||dashStopped){
            setNoGravity(false);cue(l,position(),dashMode==DASH?"move.land":"move.arrive",.90f,.95f);
            if(position().distanceToSqr(dashStart)>4)impactEvent(l,position(),dashMode==DASH?2:1);
        }
        return before;
    }
    /** Collision-checked non-damaging movement, chosen by pressure, pursuit
     * and player motion instead of an idle timer. Endpoints never leave the
     * court, overlap the opponent, or require a loaded-chunk ticket. */
    private boolean startZeusEvade(ServerLevel l,ServerPlayer target,Context c){return startZeusEvade(l,target,c,false);}
    private boolean startZeusEvade(ServerLevel l,ServerPlayer target,Context c,boolean castShift){
        if(getKind()!=Kind.ZEUS||zeusEvadeAge>=0||tickCount-zeusLastShiftTick<39||!castShift&&zeusEvadeCooldown>0||hovering()||!c.sight||Math.abs(c.height)>3.5)return false;
        boolean pressure=(pressureTicks>0&&c.distance<7.6)||(c.distance<4.8&&c.retreat<-.035);
        boolean chase=!castShift&&c.distance>12&&c.distance<32&&(c.retreat>.055||c.distance>19);
        boolean flank=c.distance>=4&&c.distance<18&&(Math.abs(c.tangent)>.095||rest>0&&tickCount-zeusLastShiftTick>135);
        if(!castShift&&!pressure&&!chase&&!flank)return false;
        if(flank&&!pressure&&!chase&&!castShift&&tickCount%3!=0)return false;
        Vec3 start=position();double length=chase?8.5:pressure?7.3:6.4,arc=chase?1.62:1.34;
        int[] angles=pressure?new int[]{115*orbitSign,-115*orbitSign,155,-155}:chase?new int[]{18*orbitSign,-18*orbitSign,0,40*orbitSign,-40*orbitSign}:new int[]{78*orbitSign,-78*orbitSign,110*orbitSign,-110*orbitSign};
        for(double size:new double[]{length,length*.75})for(int angle:angles){
            Vec3 end=start.add(BossGeometry.rotate(c.direction,angle).scale(size));
            if(distance(end,target.position())<3.0||!safeDashPath(l,start,end,false))continue;
            boolean safe=true;int checks=Math.max(22,(int)Math.ceil(size/.24));
            for(int j=0;j<=checks;j++){
                double u=j/(double)checks,e=u*u*(3-2*u);Vec3 at=start.lerp(end,e).add(0,arc*Math.sin(Math.PI*u),0);
                AABB body=getBoundingBox().move(at.subtract(position()));
                if(!loaded(l,at)||!loadedBody(l,body)||!l.noCollision(this,body)){safe=false;break;}
            }
            if(!safe)continue;
            zeusEvadeStart=start;zeusEvadeEnd=end;zeusEvadeAge=0;zeusEvadeLength=castShift?13:15;zeusEvadeArc=arc;zeusEvadeInCast=castShift;
            zeusLastShiftTick=tickCount;zeusEvadeCooldown=Math.max(zeusEvadeCooldown,pressure?63:chase?76:84);dashUses++;repositions++;
            entityData.set(MOVE_START,BlockPos.containing(start));entityData.set(MOVE_END,BlockPos.containing(end));
            getNavigation().stop();routeTicks=0;steering=Vec3.ZERO;motion(DASH,zeusEvadeLength);
            cue(l,start,"move.depart",1.2f,1.02f);return true;
        }
        return false;
    }
    private boolean advanceZeusEvade(ServerLevel l,ServerPlayer target){
        if(zeusEvadeAge<0||zeusEvadeStart==null||zeusEvadeEnd==null)return false;
        face(flat(target.position().subtract(position())));motion(DASH,zeusEvadeLength);
        double t=(++zeusEvadeAge)/(double)zeusEvadeLength,ease=t*t*(3-2*t);
        Vec3 previous=position(),desired=zeusEvadeStart.lerp(zeusEvadeEnd,ease).add(0,zeusEvadeArc*Math.sin(Math.PI*t),0);
        Vec3 step=desired.subtract(previous);double length=step.length();boolean blocked=false;
        for(int n=Math.max(1,(int)Math.ceil(length/.25)),j=1;j<=n;j++){
            Vec3 at=previous.lerp(desired,j/(double)n);AABB body=getBoundingBox().move(at.subtract(previous));
            if(!loaded(l,at)||!loadedBody(l,body)||!l.noCollision(this,body)){blocked=true;break;}
        }
        if(!blocked){setNoGravity(true);move(MoverType.SELF,step);setDeltaMovement(Vec3.ZERO);steering=Vec3.ZERO;blocked=position().distanceToSqr(desired)>.12;}
        if(blocked||zeusEvadeAge>=zeusEvadeLength){
            boolean castingShift=zeusEvadeInCast;
            zeusEvadeAge=-1;zeusEvadeInCast=false;zeusEvadeStart=zeusEvadeEnd=null;setNoGravity(false);motion(RECOVER,7);
            entityData.set(MOVE_END,blockPosition());cue(l,position(),"move.land",1.06f,.98f);
            if(!castingShift)rest=Math.max(rest,6);
        }
        return true;
    }
    /** Anchored spells retain their published target snapshots and collision
     * origins while the physical caster repositions. Different silhouettes
     * match distinct movement grammars, not random strafing on every tick. */
    private void zeusCastMovement(ServerLevel l,List<ServerPlayer> ps,Skill s,int age){
        int i=attackIndex(),a=age-s.windup;ServerPlayer target=lockedTarget(ps);if(target==null)target=selectTarget(ps);
        // Charge and gaps before the next scheduled conductor beat only:
        // these shifts never move the stored spell origin or target lock.
        if(target!=null&&i!=1){
            if(advanceZeusEvade(l,target))return;
            boolean window=i==0&&age==1||i==2&&(a==10||a==70);
            if(window&&startZeusEvade(l,target,context(l,target,ps.size()),true)){advanceZeusEvade(l,target);return;}
        }
        Vec3 o=attackOrigin(),aim=target==null?castDirection:flat(target.position().subtract(position()));
        double radius=target==null?8:distance(position(),target.position()),side=0,forward=0,alt=0,limit=5;
        boolean air=false,plant=false;face(aim);
        if(i==0){ // Sky Verdict: measured sideways footwork, brief planted bolt release.
            side=.36*orbitSign;forward=Math.clamp((radius-9)*.052,-.12,.13);limit=8.1;
            int rhythm=Math.floorMod(a-12,16);
            // Step through the draw; plant ONLY at contact, then physically
            // recoil in a short angled backstep while the next shot loads.
            plant=a>=11&&a<=45&&(rhythm==0||rhythm==15);
            if(a>=12&&a<=46&&rhythm>=1&&rhythm<=4){forward=-.23;side*=.78;}
            if(a<0&&age>s.windup-3)side*=.48;
        }else if(i==1){ // Thunderstep owns its physical dash. Do not change its planned origin.
            if(a<=12){motion(RECOVER,0);brake(l);return;}
            side=.29*orbitSign;forward=Math.clamp((radius-6)*.07,-.15,.14);limit=14;
        }else if(i==2){ // Storm Crown: maintain a moving orbit around the fixed conductor field.
            side=.39*orbitSign;forward=Math.clamp((radius-8)*.047,-.12,.11);limit=9.4;
            int rhythm=Math.floorMod(a-8,20);
            plant=a>=0&&a<=88&&rhythm==0;
            if(a>=8&&a<=88&&rhythm>0&&rhythm<4)forward=-.17;
        }else if(i==3){ // Heavenfall: rises during gathering and travels in a controlled aerial arc.
            boolean rising=age>=6&&a<s.active-23;
            air=rising||hovering();
            // Fly through a shallow, readable dive-and-rise trajectory at
            // each authored aerial strike, not a rigid floating cast.
            int phase=Math.floorMod(a-10,12);
            double stroke=a>=0&&a<=82?Math.pow(Math.cos(Math.PI*phase/12.),6):0;
            alt=rising?4.12-.63*stroke:0;
            side=.38*orbitSign*(1-.22*stroke);forward=Math.clamp((radius-13)*.05,-.11,.14)-.09*stroke;limit=12.4;
        }else{ // Olympian Judgment: deliberate ascent, descending verdict, lateral recovery.
            boolean ascending=age>=7&&a<0,landing=a>=14&&a<=21;
            air=ascending||hovering();alt=ascending?2.85:0;
            side=(ascending?.22:landing?0:.30)*orbitSign;
            forward=Math.clamp((radius-10)*.035,-.08,.08);limit=6.5;
            plant=landing||a>=29&&a<=33||a>=45&&a<=49||a>=61&&a<=65;
        }
        if(!air&&hovering())air=true;
        double y=air?Math.clamp((home().getY()+alt-getY())*.25,-.17,.14):0;
        Vec3 v=plant?Vec3.ZERO:aim.scale(forward).add(perp(aim).scale(side));
        Vec3 offset=position().subtract(o);double away=offset.horizontalDistance();
        if(!plant&&away>limit*.75){Vec3 inward=flat(o.subtract(position()));v=v.add(inward.scale(Math.clamp((away-limit*.75)*.19,0,.36)));}
        // Floor/collision/leash checks belong to drive(); force falls rather
        // than climbing through a roof or gliding outside the loaded court.
        boolean moved=drive(l,v.add(0,y,0),air);
        if(air&&hovering())motion(HOVER,0);else if(moved)motion(Math.abs(side)>Math.abs(forward)?ORBIT:WALK,0);else motion(RECOVER,0);
    }
    private static Vec3 nearestSegment(Vec3 p,Vec3 a,Vec3 b){
        Vec3 d=b.subtract(a);double length=d.horizontalDistanceSqr();
        double t=length<.00001?0:Math.clamp(((p.x-a.x)*d.x+(p.z-a.z)*d.z)/length,0,1);
        return a.add(d.scale(t));
    }
    private ServerPlayer lockedTarget(List<ServerPlayer> ps){for(var p:ps)if(p.getUUID().equals(locked))return p;return null;}

    private void zeus(ServerLevel l,List<ServerPlayer> ps,int i,int a,Vec3 o,Vec3 t,Vec3 d){
        ServerPlayer target=lockedTarget(ps);
        switch(i){
            case 0 -> {
                // 3 aimed snapshots. Each lock has fourteen ticks for evasion before impact.
                if(a==0||a==16||a==32){if(target!=null)markTarget(target.position());}
                if(a==12||a==28||a==44)hitDisk(l,ps,attackTarget(),3.4,24,.27);
            }
            case 1 -> {
                if(a==2)hitDisk(l,ps,position(),3.7,20,.22);
                if(a>=3&&a<=10){Vec3 from=dash(l,a),to=position();
                    if(from.distanceToSqr(to)>.001)for(var p:combatTargets(l,ps)){Vec3 q=nearestSegment(p.position(),from,to);
                        if(diskBody(p,q,1.65)&&hitOnce(l,p,q,22,101))push(l,p,flat(to.subtract(from)).scale(.22));}
                }
                if(a==11){hitDisk(l,ps,position(),4.4,25,.30);cue(l,position(),"move.land",.9f,.9f);}
            }
            case 2 -> { // Five independent conductor sectors fire sequentially, not an arena-wide ring.
                if(a>=8&&a<=88&&(a-8)%20==0){int n=(a-8)/20;Vec3 direction=BossGeometry.rotate(d,n*72+24);impact(l,o);
                    Vec3 conductor=o.add(direction.scale(10));fx(l,conductor,18,1.15);
                    for(var p:combatTargets(l,ps))if(sectorBody(p,o,direction,4,29,25)&&hit(l,p,conductor,22))push(l,p,direction.scale(.23).add(0,.15,0));
                }
            }
            case 3 -> {
                // Seven staggered strike locks, alternating lateral offset to keep open safe sectors.
                if(a%12==0&&a<=72&&target!=null){int n=a/12;Vec3 q=target.position().add(perp(d).scale(n%3==1?3:n%3==2?-3:0));if(loaded(l,q))markTarget(q);}
                if(a%12==10&&a<=82)hitDisk(l,ps,attackTarget(),4.2,23,.25);
            }
            case 4 -> {Vec3 center=point(home());
                if(a==18)hitDisk(l,ps,center,6.8,36,.42);
                if(a==32||a==48||a==64){double radius=(a-16)/48.0*30+6;ringHit(l,ps,center,d,Math.max(0,radius-8),radius,34,.34,29);}
            }
        }
    }
    private void poseidon(ServerLevel l,List<ServerPlayer> ps,int i,int a,Vec3 o,Vec3 t,Vec3 d){
        double factor=waterScale();Vec3 source=hasWaterSource()?waterSource():o;
        switch(i){
            case 0 -> {
                if(a>=2&&a<=8)dash(l,a);
                if(a==2){impact(l,o);fx(l,source,24,1.5);}
                if(a>=2&&a<=28){
                    double front=Math.min(14*factor,(a-2)*.55*factor);PoseidonWaterShape.LinearBand band=PoseidonWaterShape.linearBand(0,a,factor);
                    double half=band.half();Vec3 force=d.scale(.43*factor).add(0,.22,0);
                    for(var p:combatTargets(l,ps))if(PoseidonWaterShape.intersects(p.getBoundingBox(),o,d,band,tickCount)&&hitOnce(l,p,o,(float)(29*factor),201)&&p instanceof ServerPlayer)push(l,p,force);
                    for(var e:physicalTargets(l))if(PoseidonWaterShape.intersects(e.getBoundingBox(),o,d,band,tickCount))physicalOnce(l,e,o,6201,force);
                    if(a%7==0)fx(l,o.add(d.scale(front)),9,Math.min(2,half*.2));
                }
            }
            case 1 -> {
                Vec3 center=t;double r=14*factor;
                // One true three-axis force field; same radial/tangential/downward law for player, mob, boat and item.
                if(a%3==0){List<Entity> affected=new ArrayList<>(ps);affected.addAll(physicalTargets(l));
                    for(var e:affected){if(!diskBody(e,center,r)||!visible(l,center,e))continue;
                        Vec3 delta=center.subtract(e.position());double radius=distance(e.position(),center);if(radius<1.2)continue;
                        double theta=Math.atan2(e.getZ()-center.z,e.getX()-center.x),surface=PoseidonWaterShape.vortexSurface(6.9*factor,radius/r,theta,tickCount);
                        if(!heightOverlap(e,center.y,.42,surface+.38))continue;
                        Vec3 inward=flat(delta);double f=Math.clamp(1-radius/r,.10,1);
                        double down=(e.isInWater()||!e.onGround())?-.125*f:0;
                        Vec3 pull=inward.scale((.12+.23*f)*factor).add(perp(inward).scale(.155*factor)).add(0,down,0);
                        push(l,e,pull);
                    }
                }
                if(a%25==20)hitDisk(l,ps,center,4.5*factor,(float)(23*factor),0);
            }
            case 2 -> {if(a==4||a==16||a==28){int beat=a/12;ringHit(l,ps,o,d,beat*7,beat*7+9,26,.43,18);if(hasWaterSource())fx(l,source,25,2);}}
            case 3 -> { // Swept physical wave crest. Safe notch travels with it.
                if(a>=8&&a<=62){double front=(a-8)*.43*factor;PoseidonWaterShape.LinearBand band=PoseidonWaterShape.linearBand(3,a,factor);
                    Vec3 force=d.scale(.50*factor).add(0,.22,0);
                    for(var p:combatTargets(l,ps))if(PoseidonWaterShape.intersects(p.getBoundingBox(),o,d,band,tickCount)&&hitOnce(l,p,o,(float)(25*factor),203)&&p instanceof ServerPlayer)push(l,p,force);
                    for(var e:physicalTargets(l))if(PoseidonWaterShape.intersects(e.getBoundingBox(),o,d,band,tickCount))physicalOnce(l,e,o,6203,force);
                    if(a%12==2){impact(l,o.add(d.scale(front)));fx(l,source,18,2);}
                }
            }
            case 4 -> { // Real radial tide: moving contact, no invisible instant disk.
                Vec3 center=point(home());if(a<12||a>138)break;int beat=(a-12)/26,dt=(a-12)%26;if(beat>=5||dt>22)break;
                Vec3 axis=BossGeometry.rotate(d,beat*31);PoseidonWaterShape.FloodBand band=PoseidonWaterShape.worldFloodBand(dt,factor);
                if(dt==0){impact(l,center);if(hasWaterSource())fx(l,source,18,2);}
                for(var p:combatTargets(l,ps))if(PoseidonWaterShape.floodIntersects(p.getBoundingBox(),center,axis,band,beat,tickCount)&&hitOnce(l,p,center,(float)(31*factor),240+beat)&&p instanceof ServerPlayer)
                    push(l,p,flat(p.position().subtract(center)).scale(.42*factor).add(0,.19,0));
                for(var e:physicalTargets(l))if(PoseidonWaterShape.floodIntersects(e.getBoundingBox(),center,axis,band,beat,tickCount))
                    physicalOnce(l,e,center,6240+beat,flat(e.position().subtract(center)).scale(.42*factor).add(0,.19,0));
                if(dt==16)impactEvent(l,center.add(perp(axis).scale(band.front()*.78)),2);
            }
        }
    }
    /** Relocation only: no collision bypass, damage, or invulnerability.
     * The shadow compresses, travels quickly through a clear route and
     * rematerializes. A contextual cooldown prevents repetitive jumps. */
    private boolean startHadesStep(ServerLevel l,ServerPlayer target,Context c){
        if(getKind()!=Kind.HADES||tickCount<hadesStepReady||!c.sight||Math.abs(c.height)>3.2)return false;
        boolean escape=c.distance<5.5&&(pressureTicks>0||c.retreat<-.035);
        boolean close=c.distance>10&&c.distance<26&&(c.retreat>.015||rest==0);
        boolean flank=c.distance>=5.5&&c.distance<13&&Math.abs(c.tangent)>.085;
        if(!escape&&!close&&!flank)return false;
        double length=escape?5.0:close?Math.clamp(c.distance-7,4.5,7):4.6;
        int[] turns=escape?new int[]{115*orbitSign,-115*orbitSign,145,180}:close?new int[]{35*orbitSign,-35*orbitSign,18*orbitSign,0}:new int[]{85*orbitSign,-85*orbitSign,112*orbitSign};
        Vec3 start=position();
        for(int angle:turns){
            Vec3 end=start.add(BossGeometry.rotate(c.direction,angle).scale(length));
            if(distance(end,target.position())<3||!safeDashPath(l,start,end,false))continue;
            hadesStepStart=start;hadesStepEnd=end;hadesStepAge=0;hadesStepReady=tickCount+(escape?78:close?100:92);
            entityData.set(MOVE_START,BlockPos.containing(start));entityData.set(MOVE_END,BlockPos.containing(end));
            getNavigation().stop();routeTicks=0;steering=Vec3.ZERO;motion(SHADOW,13);
            dashUses++;repositions++;cue(l,start,"move.depart",1.10f,.88f);
            return true;
        }
        return false;
    }
    private boolean advanceHadesStep(ServerLevel l,ServerPlayer target){
        if(hadesStepAge<0||hadesStepStart==null||hadesStepEnd==null)return false;
        face(flat(target.position().subtract(position())));motion(SHADOW,13);
        int age=++hadesStepAge;double u=Math.clamp((age-3)/6.,0,1),ease=u*u*(3-2*u);
        Vec3 prev=position(),want=hadesStepStart.lerp(hadesStepEnd,ease);
        boolean valid=safeDashPath(l,prev,want,false);
        if(valid){move(MoverType.SELF,want.subtract(prev));setDeltaMovement(Vec3.ZERO);steering=Vec3.ZERO;valid=position().distanceToSqr(want)<.18;}
        if(age==9||!valid){
            entityData.set(MOVE_END,blockPosition());cue(l,position(),"move.arrive",1.1f,.88f);
            impactEvent(l,position(),1);
        }
        if(!valid||age>=13){
            hadesStepAge=-1;hadesStepStart=hadesStepEnd=null;motion(RECOVER,0);
            rest=Math.max(rest,5);
        }
        return true;
    }
    private void hades(ServerLevel l,List<ServerPlayer> ps,int i,int a,Vec3 o,Vec3 t,Vec3 d){
        switch(i){
            case 0 -> {
                boolean first=a>=4&&a<=12,second=a>=20&&a<=28;
                if(first||second){
                    double angle=first?-82+(a-4)/8.0*138:82-(a-20)/8.0*138;
                    Vec3 facing=BossGeometry.rotate(d,angle);
                    for(var p:combatTargets(l,ps))if(sectorBody(p,o,facing,0,15,22)&&hitOnce(l,p,o,30,first?300:301))
                        push(l,p,flat(p.position().subtract(o)).scale(.26).add(0,.12,0));
                    if(a==4||a==20){impact(l,o);fx(l,o,14,1.5);}
                }
            }
            case 1 -> {
                if(a==5){var target=lockedTarget(ps);if(target!=null&&distance(target.position(),o)<18&&visible(l,o,target)){
                    tether=target.getUUID();chainStart=a;entityData.set(CHAIN,1);markTarget(target.position());cue(l,o,"move.chain",1.2f,1f);impact(l,o);
                }}
                ServerPlayer linked=null;for(var p:ps)if(p.getUUID().equals(tether)){linked=p;break;}
                if(linked!=null&&(!eligible(linked)||distance(linked.position(),o)>18||Math.abs(linked.getY()-o.y)>5||!visible(l,o,linked))){
                    tether=null;entityData.set(CHAIN,0);linked=null;fx(l,attackTarget(),12,.45);
                }
                if(tether!=null&&linked==null){tether=null;entityData.set(CHAIN,0);}
                if(linked!=null){
                    markTarget(linked.position());double radius=distance(linked.position(),o);
                    if(radius>3.2&&a%3==0){
                        double tension=(Math.sin((a-chainStart)*.32)+1)*.5;
                        double taut=Math.clamp((radius-3.2)/9.,0,1);
                        double force=.10+.10*tension+.08*taut;
                        push(l,linked,flat(o.subtract(linked.position())).scale(force).add(0,.018,0));
                    }
                    // Chain remains a readable directional pull, never a permanent immobilize.
                    if(a>=chainStart&&a-chainStart<30&&a%10==5)linked.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,10,0,true,false));
                    if(a==18||a==42||a==60){impact(l,linked.position());
                        if(radius>3.2)push(l,linked,flat(o.subtract(linked.position())).scale(.32).add(0,.08,0));
                        if(radius<16&&hit(l,linked,o,18)&&healBudget>0){
                        int heal=Math.min(8,healBudget);healBudget-=heal;heal(heal);}}
                }
            }
            case 2 -> {
                if(a==5)fx(l,position(),16,1.2);
                if(a>=6&&a<=16)dash(l,a);
                if(a==22||a==48){Vec3 gate=t.add(BossGeometry.rotate(d,a==22?65:-65).scale(5));hitDisk(l,ps,gate,10,27,.35);}
            }
            case 3 -> {
                if(a>=8&&a<=68&&(a-8)%15==0){int beat=(a-8)/15;Vec3 axis=BossGeometry.rotate(d,beat*26);impact(l,o);
                    for(var p:combatTargets(l,ps)){boolean lane=false;for(int j=-2;j<=2;j++)if(waveBody(p,o.add(perp(axis).scale(j*7)),axis,-22,22,2.3,0,0)){lane=true;break;}
                        if(lane&&hit(l,p,o,25))push(l,p,new Vec3(0,.33,0));}
                }
            }
            case 4 -> {Vec3 center=point(home());
                if(a>=10&&a<84&&a%8==2)for(var p:combatTargets(l,ps))if(diskBody(p,center,32)&&!gap(p.position(),center,d,33)&&visible(l,center,p))push(l,p,flat(center.subtract(p.position())).scale(.15));
                if(a==40||a==82)ringHit(l,ps,center,BossGeometry.rotate(d,a==82?42:0),0,34,34,.42,35);
                if(a>=88&&a<100&&a%2==0)for(var p:combatTargets(l,ps)){
                    if((sectorBody(p,center,BossGeometry.rotate(d,90),0,24,42)||sectorBody(p,center,BossGeometry.rotate(d,-90),0,24,42))
                        &&distance(p.position(),center)>3&&visible(l,center,p))push(l,p,flat(center.subtract(p.position())).scale(.22+.018*(a-88)));
                }
                if(a==100){
                    for(var p:combatTargets(l,ps))if(sectorBody(p,center,BossGeometry.rotate(d,90),0,24,42)||sectorBody(p,center,BossGeometry.rotate(d,-90),0,24,42))
                        if(hit(l,p,center,36))push(l,p,flat(p.position().subtract(center)).scale(.50).add(0,.32,0));
                    impact(l,center);fx(l,center,40,3);
                }
            }
        }
    }
    /** Dedicated material release on actual action keyframes, separate
     * from charge and contact. Repeated actions have separate audible attacks.
     * Active ages are the authored animation's Frame.activeAge() clock. */
    private boolean releaseKeyframe(int i,int a){
        return switch(getKind()){
            case ZEUS->switch(i){
                case 0->a==9||a==25||a==41; // bow arc before return-stroke contacts at 12/28/44
                case 1->a==3; // actual directional dash begins
                case 2->a>=6&&a<=86&&(a-6)%20==0; // active conductor flares
                case 3->a>=8&&a<=80&&(a-8)%12==0; // moving storm branch before impact
                default->a==15; // descent/weight shift before first judgment strike
            };
            case POSEIDON->switch(i){
                case 0->a==2; // trident driving crest leaves the weapon
                case 1->a==0; // first physical vortex rotation
                case 2->a==4; // first actual stomp
                case 3->a==8; // front begins moving
                default->a>=12&&a<=116&&(a-12)%26==0; // outward wave-front launches
            };
            case HADES->switch(i){
                case 0->a==4||a==20; // two actual bident sweeps
                case 1->a==0; // chain leaves hand, before optional attachment at 5
                case 2->a==10||a==36; // offensive portals start to open
                case 3->a==8; // first Styx eruption
                default->a==10; // inward verdict pull starts
            };
        };
    }
    private void releaseAudio(ServerLevel l,int i,int a,Vec3 o,Vec3 t){
        if(releaseKeyframe(i,a)){
            boolean simultaneous=getKind()==Kind.POSEIDON&&(i==0||i==2||i==4)
                ||getKind()==Kind.HADES&&(i==0||i==3);
            // Instant-contact moves deliberately layer a quieter launch above
            // the heavier impact on the same authored action, not an extra hit.
            Vec3 at=getKind()==Kind.POSEIDON&&i==1?t:getKind()==Kind.HADES&&i==2?
                t.add(BossGeometry.rotate(castDirection,a==10?65:-65).scale(5)):position();
            cue(l,at,i+".release",simultaneous?.80f:1.02f,1f);
        }
        if(getKind()==Kind.HADES&&i==4&&a==88)
            cue(l,point(home()),"4.implosion",1.22f,1f);
    }
    private void active(ServerLevel l,List<ServerPlayer> ps,Skill s,int age){int a=age-s.windup;if(a<0||a>=s.active)return;Vec3 o=attackOrigin(),t=attackTarget(),d=castDirection;
        int i=attackIndex();releaseAudio(l,i,a,o,t);
        switch(getKind()){case ZEUS->zeus(l,ps,i,a,o,t,d);case POSEIDON->poseidon(l,ps,i,a,o,t,d);case HADES->hades(l,ps,i,a,o,t,d);}
        // Tension cue only after an actual surviving chain attachment and
        // on Hades' actual pull ticks (3-tick cadence). No fake miss audio.
        if(getKind()==Kind.HADES&&i==1&&(a==9||a==30||a==51)&&chainAttached()&&distance(attackTarget(),o)>3.2)
            cue(l,position().lerp(attackTarget(),.45),"1.tighten",.96f,1f);
    }
    private boolean basicMelee(ServerLevel l,ServerPlayer target,Context c){
        if(meleeCooldown>0||c.distance>4.8||Math.abs(c.height)>2.3||!c.sight||c.retreat>.14)return false;
        if(c.distance>3.3&&random.nextDouble()>.78)return false;
        meleeTarget=target.getUUID();meleeAim=c.direction;meleeAge=0;meleeCooldown=44;meleeCount++;
        entityData.set(MOVE_START,blockPosition());entityData.set(MOVE_END,target.blockPosition());motion(MELEE,16);
        cue(l,position(),"move.surge",.8f,1.06f);
        return true;
    }
    private boolean tickMelee(ServerLevel l,List<ServerPlayer> ps){
        if(meleeAge<0)return false;
        int a=meleeAge++;motion(MELEE,16);
        if(a<6)face(meleeAim);
        if(getKind()==Kind.ZEUS&&a<6)drive(l,meleeAim.scale(.13),false);
        else if(getKind()==Kind.ZEUS&&a>11)drive(l,perp(meleeAim).scale(.17*orbitSign),false);
        else brake(l);
        int hitTick=getKind()==Kind.ZEUS?9:getKind()==Kind.POSEIDON?11:10;
        if(a==hitTick){
            double range=getKind()==Kind.POSEIDON?4.7:4.2;double angle=getKind()==Kind.HADES?70:54;
            for(var p:combatTargets(l,ps))if(Math.abs(p.getY()-getY())<2.5&&sectorBody(p,position(),meleeAim,0,range,angle)&&visible(l,position(),p)){
                if(p.hurtServer(l,l.damageSources().mobAttack(this),getKind().damage)){confirmedHits++;push(l,p,flat(p.position().subtract(position())).scale(.21).add(0,.10,0));}
            }
            swing(net.minecraft.world.InteractionHand.MAIN_HAND,net.minecraft.world.item.component.SwingAnimation.DEFAULT);
            impactEvent(l,position().add(meleeAim.scale(2)),1);cue(l,position(),"move.land",.86f,1f);fx(l,position().add(meleeAim.scale(2)),8,.5);
        }
        if(meleeAge>=16){meleeAge=-1;meleeTarget=null;rest=13;motion(RECOVER,0);}
        return true;
    }
    private void abandon(){if(settled)return;settled=true;cancel();bar.removeAllPlayers();if(!debug)OlympianMiniBosses.ENCOUNTER_END.accept(this,false);discard();}
    @Override public void tick(){
        if(level() instanceof ServerLevel&&configured&&routeTicks<=0){
            Vec3 v=getDeltaMovement();double h=v.horizontalDistance(),cap=skill()!=null?.08:.12;
            if(h>cap)setDeltaMovement(v.x*cap/h,Math.clamp(v.y,-.25,.22),v.z*cap/h);
        }
        super.tick();if(!(level() instanceof ServerLevel l)||!isAlive())return;
        if(settled){discard();return;}if(!configured){configure(blockPosition(),true);}
        if(!debug&&!OlympianMiniBosses.VALID.test(this)){settled=true;cancel();discard();return;}
        if(!within(position())){abandon();return;}
        var ps=players(l);observe(ps);motionTick();if(meleeCooldown>0)meleeCooldown--;if(zeusEvadeCooldown>0)zeusEvadeCooldown--;
        if(ps.isEmpty()){if(hadesStepAge>=0){hadesStepAge=-1;hadesStepStart=hadesStepEnd=null;motion(RECOVER,0);}if(++absence>180){abandon();return;}}else absence=0;
        bar.setColor(switch(getKind()){case ZEUS->BossEvent.BossBarColor.YELLOW;case POSEIDON->BossEvent.BossBarColor.BLUE;case HADES->BossEvent.BossBarColor.PURPLE;});
        bar.setProgress(Math.clamp(getHealth()/getMaxHealth(),0,1));bar.setName(Component.literal(title()+(introTicks()>0?" | Awakening":"")));
        if(introTicks()>0){motion(IDLE,0);brake(l);if(introTicks()==introDuration())cue(l,position(),"awaken",1.65f,1);if(introTicks()%8==0)fx(l,position(),16,.7);entityData.set(INTRO,introTicks()-1);return;}
        for(int j=0;j<5;j++)if(cooldown[j]>0)cooldown[j]--;
        if(ps.isEmpty()){if(skill()!=null||pendingSkill>=0||meleeAge>=0||zeusEvadeAge>=0)cancel();motion(IDLE,0);brake(l);return;}
        Skill s=skill();
        if(s!=null){
            int age=attackTick(),a=age-s.windup;
            if(getKind()==Kind.ZEUS){if(!dashFrame(a))zeusCastMovement(l,ps,s,age);}
            else{if(age<s.windup)face(castDirection);if(!dashFrame(a)){motion(RECOVER,0);brake(l);}}
            active(l,ps,s,age);if(age==s.windup+s.active)cue(l,position(),attackIndex()+".after",.95f,1f);
            if(age+1>=s.duration()){boolean ultimate=attackIndex()==4;cancel();rest=ultimate?25+random.nextInt(6):16+random.nextInt(7);}
            else entityData.set(AGE,age+1);return;
        }
        if(getKind()==Kind.HADES&&hadesStepAge>=0){
            var next=selectTarget(ps);if(next!=null&&advanceHadesStep(l,next))return;
            hadesStepAge=-1;hadesStepStart=hadesStepEnd=null;
        }
        if(tickMelee(l,ps))return;
        if(prepare(l,ps))return;
        ServerPlayer target=selectTarget(ps);if(target==null){motion(IDLE,0);brake(l);return;}
        Context c=context(l,target,ps.size());
        if(getKind()==Kind.ZEUS){if(advanceZeusEvade(l,target))return;if(startZeusEvade(l,target,c)){advanceZeusEvade(l,target);return;}}
        if(getKind()==Kind.HADES&&startHadesStep(l,target,c)){advanceHadesStep(l,target);return;}
        if(rest>0){rest--;chase(l,target);return;}
        // Close pressure can trigger a true anticipated melee between spells.
        // It has an independent cooldown so it cannot replace the repertoire.
        if(c.distance<4.3&&(c.retreat<-.03||pressureTicks>0||random.nextDouble()<.32)&&basicMelee(l,target,c))return;
        int chosen=selectSkill(l,target,ps.size());
        if(chosen>=0){beginApproach(target,chosen);prepare(l,ps);return;}
        if(basicMelee(l,target,c))return;
        chase(l,target);
    }
    @Override public boolean hurtServer(ServerLevel l,DamageSource source,float damage){
        if(introTicks()>0||settled)return false;
        if(source.getEntity() instanceof ServerPlayer p){if(!eligible(p))return false;if(!debug&&!participants.contains(p.getUUID())){if(participants.size()>=4)return false;participants.add(p.getUUID());}}
        else if(!debug)return false;
        float before=getHealth();boolean ok;damaging=true;try{ok=super.hurtServer(l,source,damage);}finally{damaging=false;}
        if(source.getEntity() instanceof ServerPlayer p&&getHealth()<before){
            contribution.merge(p.getUUID(),(double)(before-getHealth()),Double::sum);
            if(distance(position(),p.position())<5)pressureTicks=Math.min(30,pressureTicks+12);
        }
        if(pendingDeath!=null){var dd=pendingDeath;pendingDeath=null;settleDeath(dd);}
        return ok;
    }
    @Override public void die(DamageSource source){if(damaging)pendingDeath=source;else settleDeath(source);super.die(source);}
    private void settleDeath(DamageSource source){
        if(settled)return;settled=true;cancel();bar.removeAllPlayers();
        if(level() instanceof ServerLevel l){cue(l,position(),"death",1.7f,.92f);
            if(!debug){Set<UUID> winners=new LinkedHashSet<>();contribution.forEach((id,d)->{if(d>=getMaxHealth()*.03)winners.add(id);});
                if(source.getEntity() instanceof ServerPlayer p&&contribution.getOrDefault(p.getUUID(),0.0)>0)winners.add(p.getUUID());
                OlympianMiniBosses.VICTORY.accept(this,Set.copyOf(winners));OlympianMiniBosses.ENCOUNTER_END.accept(this,true);
            }
        }
    }
    public boolean debugCast(ServerPlayer player,int i){if(!debug||i<0||i>=5||!(level() instanceof ServerLevel l))return false;cancel();entityData.set(INTRO,0);entityData.set(TRANSITION,0);begin(l,player,i);return true;}
    public void debugPhase(int p){if(!debug)return;int n=Math.clamp(p,1,3);cancel();entityData.set(INTRO,0);entityData.set(TRANSITION,0);entityData.set(PHASE,1);setHealth(getMaxHealth()*(n==1?1:n==2?.59f:.24f));}
    @Override protected void addAdditionalSaveData(ValueOutput o){
        super.addAdditionalSaveData(o);o.putBoolean("Configured",configured);o.putBoolean("Debug",debug);o.putBoolean("Settled",settled);o.putInt("HomeX",home().getX());o.putInt("HomeY",home().getY());o.putInt("HomeZ",home().getZ());o.putInt("Phase",phase());o.putInt("Intro",introTicks());
        StringJoiner p=new StringJoiner(",");participants.forEach(id->p.add(id.toString()));o.putString("Participants",p.toString());
        StringJoiner c=new StringJoiner(",");contribution.forEach((id,d)->c.add(id+"="+d));o.putString("Contribution",c.toString());
    }
    @Override protected void readAdditionalSaveData(ValueInput v){
        super.readAdditionalSaveData(v);configured=v.getBooleanOr("Configured",false);debug=v.getBooleanOr("Debug",true);settled=v.getBooleanOr("Settled",false);
        entityData.set(HOME,new BlockPos(v.getIntOr("HomeX",getBlockX()),v.getIntOr("HomeY",getBlockY()),v.getIntOr("HomeZ",getBlockZ())));
        entityData.set(PHASE,1);entityData.set(INTRO,Math.clamp(v.getIntOr("Intro",0),0,introDuration()));
        participants.clear();contribution.clear();for(String t:v.getStringOr("Participants","").split(","))try{participants.add(UUID.fromString(t));}catch(IllegalArgumentException ignored){}
        for(String t:v.getStringOr("Contribution","").split(",")){String[] p=t.split("=");if(p.length==2)try{double d=Double.parseDouble(p[1]);if(Double.isFinite(d)&&d>0)contribution.put(UUID.fromString(p[0]),Math.min(d,getMaxHealth()));}catch(IllegalArgumentException ignored){}}
        cancel();rest=20;
    }
}
