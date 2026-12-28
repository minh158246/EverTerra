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
         new Skill("Earth-Shaker",1,26,34,20,135,24,52),new Skill("Abyssal Wall",1,24,70,18,180,32,54),new Skill("World Flood",1,44,130,30,480,38,64)},
        {new Skill("Stygian Cleave",1,18,30,20,105,16,40),new Skill("Soul Chain",1,16,65,18,140,18,45),
         new Skill("Underworld Gate",1,26,65,22,180,31,52),new Skill("Styx Eruption",1,24,70,20,175,28,54),new Skill("King's Sentence",1,44,108,30,460,34,64)}
    };
    private static final EntityDataAccessor<Integer> PHASE=intData(),ATTACK=intData(),AGE=intData(),INTRO=intData(),TRANSITION=intData(),WATER=intData();
    private static final EntityDataAccessor<BlockPos> ORIGIN=posData(),TARGET=posData(),SOURCE=posData(),HOME=posData(),AIM=posData();
    private static EntityDataAccessor<Integer> intData(){return SynchedEntityData.defineId(OlympianMiniBossEntity.class,EntityDataSerializers.INT);}
    private static EntityDataAccessor<BlockPos> posData(){return SynchedEntityData.defineId(OlympianMiniBossEntity.class,EntityDataSerializers.BLOCK_POS);}
    private final ServerBossEvent bar=new ServerBossEvent(UUID.randomUUID(),Component.literal("Olympian"),BossEvent.BossBarColor.YELLOW,BossEvent.BossBarOverlay.PROGRESS);
    private final int[] cooldown=new int[5], uses=new int[5];
    private final Map<UUID,Float> totalDamage=new HashMap<>();
    private final Map<UUID,Double> contribution=new HashMap<>();
    private final Set<UUID> participants=new LinkedHashSet<>();
    private UUID locked;
    private boolean configured,debug=true,settled,damaging;
    private DamageSource pendingDeath;
    private int absence,rest=10,healBudget,confirmedHits;
    private int routeTicks,stalledTicks,prepareTicks,pendingSkill=-1,orbitSign=1,farChaseTicks;
    private UUID pendingTarget;
    private Vec3 steering=Vec3.ZERO,lastChasePosition;
    private double turnStep;
    private Vec3 castDirection=new Vec3(0,0,1);
    private int last=-1, previous=-1;

    public OlympianMiniBossEntity(EntityType<? extends PathfinderMob> t,Level l){super(t,l);setPersistenceRequired();xpReward=0;}
    public Kind getKind(){return getType()==OlympianMiniBosses.POSEIDON?Kind.POSEIDON:getType()==OlympianMiniBosses.HADES?Kind.HADES:Kind.ZEUS;}
    public static AttributeSupplier.Builder attributes(Kind k){return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,k.hp).add(Attributes.ARMOR,k.armor)
        .add(Attributes.ARMOR_TOUGHNESS,k.toughness).add(Attributes.KNOCKBACK_RESISTANCE,.82).add(Attributes.MOVEMENT_SPEED,k.speed).add(Attributes.FOLLOW_RANGE,k.range).add(Attributes.ATTACK_DAMAGE,k.damage);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(PHASE,1);b.define(ATTACK,-1);b.define(AGE,0);b.define(INTRO,0);b.define(TRANSITION,0);b.define(WATER,0);b.define(ORIGIN,BlockPos.ZERO);b.define(TARGET,BlockPos.ZERO);b.define(SOURCE,BlockPos.ZERO);b.define(HOME,BlockPos.ZERO);b.define(AIM,BlockPos.ZERO);}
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
    private boolean visible(ServerLevel l,Vec3 source,ServerPlayer p){return clear(l,source.add(0,1,0),p.position().add(0,.8,0));}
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
        double cap=switch(kind){case ZEUS->.55;case POSEIDON->isInWater()?.46:.43;case HADES->.39;};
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
    private boolean hovering(){return getKind()==Kind.ZEUS&&getY()>home().getY()+.12&&getY()<home().getY()+2.3;}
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
    private void chase(ServerLevel l,ServerPlayer p){
        double d=distance(position(),p.position());Vec3 dir=flat(p.position().subtract(position()));face(dir);
        if(farChaseTicks>0)farChaseTicks--;
        double previousMove=lastChasePosition==null?0:distance(lastChasePosition,position());
        if(routeTicks>0&&!getNavigation().isDone()&&d>6){
            --routeTicks;
            stalledTicks=previousMove>.035?0:stalledTicks+1;
            if(stalledTicks<22){lastChasePosition=position();return;}
            getNavigation().stop();routeTicks=0;
        }
        // Orient while easing acceleration; a near target gets a shallow
        // side-step rather than constant running into the player's hitbox.
        double stand=switch(getKind()){case ZEUS->4.4;case POSEIDON->3.8;case HADES->3.6;};
        double cap=switch(getKind()){case ZEUS->.53;case POSEIDON->isInWater()?.45:.40;case HADES->.37;};
        double fwd=Math.clamp((d-stand)*.10,-.095,cap);double side=(d<9?.075:.025)*orbitSign;
        if(d<3){fwd=Math.min(fwd,0);side*=.4;}
        if(Math.abs(yawError(dir))>65){fwd*=.5;side*=.6;}
        // Zeus floats only briefly and low during a long clear approach,
        // then settles to the real floor before every planted cast.
        boolean ahead=getKind()==Kind.ZEUS&&d>11&&d<30&&Math.abs(p.getY()-home().getY())<3
            &&tickCount%75<37&&visible(l,position(),p);
        boolean hover=ahead||hovering();double lift=hover?Math.clamp((home().getY()+(ahead?.90:0)-getY())*.20,-.16,.14):0;
        Vec3 wish=dir.scale(fwd).add(perp(dir).scale(side)).add(0,lift,0);
        boolean moved=drive(l,wish,hover);
        if(!moved&&wish.horizontalDistance()>.07){
            // A bounded strafe before expensive navigation; do not teleport
            // or repeatedly shove into the same column.
            stalledTicks=Math.min(100,stalledTicks+1);
            if(stalledTicks>=5){
                orbitSign=-orbitSign;
                if(tickCount%7==0&&d>6)routeAround(l,dir,d);
                else if(tickCount%4==0)drive(l,perp(dir).scale(.23*orbitSign),hover);
            }
        }else stalledTicks=0;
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
    private int selectSkill(ServerLevel l,ServerPlayer p){
        double d=distance(position(),p.position());
        if(d>16&&farChaseTicks>0)return -1;
        int selected=-1;double best=Double.NEGATIVE_INFINITY;
        for(int i=0;i<5;i++){
            if(!legal(l,p,i))continue;
            // All are legal from full HP, including the ultimate. The
            // longer cooldown and gentle opener bias prevent ultimate spam.
            double score=30-uses[i]*5-(i==last?22:0)-(i==previous?10:0)+random.nextDouble()*4-(i==4?7:0);
            if(i==4&&uses[i]==0&&Arrays.stream(uses).sum()>=4)score+=12;
            if(score>best){best=score;selected=i;}
        }return selected;
    }
    private void beginApproach(ServerPlayer p,int i){
        pendingTarget=p.getUUID();pendingSkill=i;prepareTicks=0;
    }
    private void resetApproach(){pendingSkill=-1;pendingTarget=null;prepareTicks=0;}
    private boolean prepare(ServerLevel l,List<ServerPlayer> ps){
        if(pendingSkill<0)return false;
        ServerPlayer p=null;for(var q:ps)if(q.getUUID().equals(pendingTarget)){p=q;break;}
        if(p==null||!legal(l,p,pendingSkill)){resetApproach();return false;}
        Vec3 aim=flat(p.position().subtract(position()));face(aim);brake(l);prepareTicks++;
        if(prepareTicks>=10||steering.horizontalDistance()<.047&&!hovering()&&yawError(aim)<13){
            int chosen=pendingSkill;resetApproach();previous=last;last=chosen;
            begin(l,p,chosen);
        }
        return true;
    }
    private void cue(ServerLevel l,Vec3 p,String name,float volume,float pitch){
        if(!loaded(l,p))return;SoundEvent s=OlympianMiniBosses.cue(getKind(),name);if(s!=null)l.playSound(null,p.x,p.y,p.z,s,SoundSource.HOSTILE,volume,pitch);
    }
    private void markTarget(Vec3 p){entityData.set(TARGET,BlockPos.containing(p));}
    private void waterSearch(ServerLevel l,Vec3 from){
        entityData.set(WATER,0);entityData.set(SOURCE,BlockPos.containing(from));
        double best=Double.POSITIVE_INFINITY;BlockPos chosen=null;
        // Fixed work, only existing loaded water; no fake sources, no source-block edits.
        BlockPos center=BlockPos.containing(from);
        for(int radius:new int[]{0,3,6,9,12,16,22,28})for(int k=0;k<(radius==0?1:16);k++){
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
    private float waterScale(){return hasWaterSource()?1f:.65f;}
    private void begin(ServerLevel l,ServerPlayer p,int i){
        Skill s=SKILLS[getKind().ordinal()][i];locked=p.getUUID();
        if(distance(position(),p.position())>16)farChaseTicks=30;
        // The stored origin is the attack reference, not the moving body.
        entityData.set(ORIGIN,blockPosition());markTarget(p.position());entityData.set(AIM,BlockPos.containing(p.position()));castDirection=attackDirection();
        if(getKind()==Kind.POSEIDON)waterSearch(l,position());
        entityData.set(ATTACK,i);entityData.set(AGE,0);totalDamage.clear();healBudget=25;uses[i]++;cooldown[i]=s.cooldown;
        getNavigation().stop();routeTicks=0;face(castDirection);
        cue(l,position(),i+".charge",1.35f,1f);
        for(var q:players(l))q.sendOverlayMessage(Component.literal(title()+" | "+s.name));
    }
    private void cancel(){resetApproach();entityData.set(ATTACK,-1);entityData.set(AGE,0);entityData.set(WATER,0);totalDamage.clear();locked=null;getNavigation().stop();setNoGravity(false);}
    private void push(ServerLevel l,ServerPlayer p,Vec3 v){Vec3 q=p.position().add(v);if(loaded(l,q)&&clear(l,p.position().add(0,.8,0),q.add(0,.8,0)))p.push(v.x,Math.clamp(v.y,-.22,.45),v.z);}
    private boolean hit(ServerLevel l,ServerPlayer p,Vec3 source,float amount){
        if(!eligible(p)||skill()==null||Math.abs(p.getY()-source.y)>5.5||!visible(l,source,p))return false;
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
    private void impact(ServerLevel l,Vec3 source){cue(l,source,attackIndex()+".impact",1.65f,.94f);}
    private void hitDisk(ServerLevel l,List<ServerPlayer> ps,Vec3 c,double radius,float amount,double force){
        if(!loaded(l,c))return;impact(l,c);fx(l,c,16,Math.min(3,radius*.2));
        for(var p:ps)if(disk(p.position(),c,radius)&&hit(l,p,c,amount)&&force>0)push(l,p,flat(p.position().subtract(c)).scale(force).add(0,.15,0));
    }
    private boolean gap(Vec3 p,Vec3 o,Vec3 dir,double half){double r=distance(p,o);return r>3&&Math.abs(along(p,o,dir))>=r*Math.cos(Math.toRadians(half));}
    private void ringHit(ServerLevel l,List<ServerPlayer> ps,Vec3 o,Vec3 d,double inner,double outer,float amount,double force,double safeAngle){
        for(var p:ps)if(ring(p.position(),o,inner,outer)&&!gap(p.position(),o,d,safeAngle)&&hit(l,p,o,amount)&&force>0)push(l,p,flat(p.position().subtract(o)).scale(force).add(0,.19,0));
        impact(l,o);fx(l,o,14,2);
    }
    private boolean relocate(ServerLevel l,Vec3 desired){
        Vec3 best=null;
        for(int dy:new int[]{0,1,-1,2,-2}){Vec3 p=desired.add(0,dy,0);if(!loaded(l,p)||!l.hasChunkAt(BlockPos.containing(p).below())||l.getBlockState(BlockPos.containing(p).below()).isAir()||!l.getFluidState(BlockPos.containing(p)).isEmpty())continue;
            AABB box=getBoundingBox().move(p.subtract(position()));if(!l.hasChunkAt(BlockPos.containing(box.minX,box.minY,box.minZ))||!l.hasChunkAt(BlockPos.containing(box.maxX,box.minY,box.maxZ))||!l.noCollision(this,box))continue;
            if(clear(l,position().add(0,1,0),p.add(0,1,0))){best=p;break;}
        }if(best==null)return false;setPos(best);setDeltaMovement(Vec3.ZERO);steering=Vec3.ZERO;setNoGravity(false);return true;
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
            case 1 -> {if(a==4){Vec3 from=position();hitDisk(l,ps,from,4.5,20,.24);
                Vec3 toward=flat(t.subtract(from));double leap=Math.clamp(distance(from,t)-4,8,12);if(relocate(l,from.add(toward.scale(leap))))hitDisk(l,ps,position(),5.5,25,.31);
            }}
            case 2 -> { // Five independent conductor sectors fire sequentially, not an arena-wide ring.
                if(a>=8&&a<=88&&(a-8)%20==0){int n=(a-8)/20;Vec3 direction=BossGeometry.rotate(d,n*72+24);impact(l,o);
                    Vec3 conductor=o.add(direction.scale(10));fx(l,conductor,18,1.15);
                    for(var p:ps)if(sector(p.position(),o,direction,4,29,25)&&hit(l,p,conductor,22))push(l,p,direction.scale(.23).add(0,.15,0));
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
            case 0 -> {if(a==8||a==20){impact(l,o);fx(l,source,24,1.5);
                for(var p:ps)if(sector(p.position(),o,d,0,14*factor,47)&&hit(l,p,o,(float)(29*factor)))push(l,p,d.scale(.5*factor).add(0,.25,0));
            }}
            case 1 -> {
                Vec3 center=hasWaterSource()?source:t;double r=14*factor;
                if(a%5==0)for(var p:ps)if(disk(p.position(),center,r)&&visible(l,center,p)){
                    Vec3 delta=center.subtract(p.position());if(distance(p.position(),center)>2)push(l,p,flat(delta).scale(.24*factor).add(perp(flat(delta)).scale(.11)));
                }
                if(a%25==20)hitDisk(l,ps,center,4.5*factor,(float)(23*factor),0);
                // Loose entities respond to the virtual vortex; bounded to sixteen per update.
                if(a%10==0&&loaded(l,center)){int n=0;for(Entity e:l.getEntities(this,new AABB(center,center).inflate(r,5,r),x->!(x instanceof ServerPlayer)&&!(x instanceof OlympianMiniBossEntity)&&!(x instanceof OlympusBossEntity)&&x.isAlive())){
                    if(n++>=16)break;if(!disk(e.position(),center,r)||!clear(l,center.add(0,.6,0),e.position().add(0,.6,0)))continue;
                    Vec3 delta=flat(center.subtract(e.position()));if(distance(e.position(),center)>1.5)e.push(delta.x*.18*factor,.03,delta.z*.18*factor);
                }}
            }
            case 2 -> {if(a==4||a==16||a==28){int beat=a/12;ringHit(l,ps,o,d,beat*7,beat*7+9,26,.43,18);if(hasWaterSource())fx(l,source,25,2);}}
            case 3 -> { // A translated heavy front, with a persistent low notch.
                if(a>=8&&a<=62&&a%6==2){double front=(a-8)*.43;
                    for(var p:ps){double along=along(p.position(),o,d),cross=across(p.position(),o,d);if(along>=front-2&&along<=front+2&&Math.abs(cross)<16*factor&&Math.abs(cross-3.8)>2.4&&hit(l,p,o,(float)(25*factor)))push(l,p,d.scale(.55*factor).add(0,.22,0));}
                    if(a%12==2)fx(l,source,18,2);
                }
            }
            case 4 -> {Vec3 center=point(home());if(a>=12&&a<=116&&(a-12)%26==0){int beat=(a-12)/26;Vec3 axis=BossGeometry.rotate(d,beat*31);double radius=38*factor;
                ringHit(l,ps,center,axis,0,radius,(float)(31*factor),.42,36);if(hasWaterSource())fx(l,source,30,2.8);
            }}
        }
    }
    private void hades(ServerLevel l,List<ServerPlayer> ps,int i,int a,Vec3 o,Vec3 t,Vec3 d){
        switch(i){
            case 0 -> {if(a==6||a==22){Vec3 facing=BossGeometry.rotate(d,a==6?-30:32);impact(l,o);fx(l,o,14,1.5);
                for(var p:ps)if(sector(p.position(),o,facing,0,15,66)&&hit(l,p,o,30))push(l,p,flat(p.position().subtract(o)).scale(.28).add(0,.12,0));
            }}
            case 1 -> { // Chain breaks on distance or intervening cover, heals at most 25.
                if(a%5==0)for(var p:ps)if(distance(p.position(),o)<18&&visible(l,o,p)){push(l,p,flat(o.subtract(p.position())).scale(.16));p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,15,0,true,false));}
                if(a==18||a==42||a==60){impact(l,o);for(var p:ps)if(distance(p.position(),o)<14&&hit(l,p,o,18)&&healBudget>0){int heal=Math.min(8,healBudget);healBudget-=heal;heal(heal);}}
            }
            case 2 -> {
                if(a==10){Vec3 v=BossGeometry.rotate(d,105).scale(8);relocate(l,t.add(v));}
                if(a==22||a==48){Vec3 gate=t.add(BossGeometry.rotate(d,a==22?65:-65).scale(5));hitDisk(l,ps,gate,10,27,.35);}
            }
            case 3 -> {
                if(a>=8&&a<=68&&(a-8)%15==0){int beat=(a-8)/15;Vec3 axis=BossGeometry.rotate(d,beat*26);impact(l,o);
                    for(var p:ps){double along=along(p.position(),o,axis),x=across(p.position(),o,axis);if(Math.abs(along)<22&&Math.abs(x)<18&&Math.abs(x%7.0)<2.3&&hit(l,p,o,25))push(l,p,new Vec3(0,.33,0));}
                }
            }
            case 4 -> {Vec3 center=point(home());
                if(a>=10&&a<84&&a%8==2)for(var p:ps)if(disk(p.position(),center,32)&&!gap(p.position(),center,d,33)&&visible(l,center,p))push(l,p,flat(center.subtract(p.position())).scale(.15));
                if(a==40||a==82)ringHit(l,ps,center,BossGeometry.rotate(d,a==82?42:0),0,34,34,.42,35);
                if(a==100){for(var p:ps)if(sector(p.position(),center,BossGeometry.rotate(d,90),0,24,42)||sector(p.position(),center,BossGeometry.rotate(d,-90),0,24,42))hit(l,p,center,36);impact(l,center);fx(l,center,40,3);}
            }
        }
    }
    private void active(ServerLevel l,List<ServerPlayer> ps,Skill s,int age){int a=age-s.windup;if(a<0||a>=s.active)return;Vec3 o=attackOrigin(),t=attackTarget(),d=castDirection;
        switch(getKind()){case ZEUS->zeus(l,ps,attackIndex(),a,o,t,d);case POSEIDON->poseidon(l,ps,attackIndex(),a,o,t,d);case HADES->hades(l,ps,attackIndex(),a,o,t,d);}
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
        var ps=players(l);if(ps.isEmpty()){if(++absence>180){abandon();return;}}else absence=0;
        bar.setColor(switch(getKind()){case ZEUS->BossEvent.BossBarColor.YELLOW;case POSEIDON->BossEvent.BossBarColor.BLUE;case HADES->BossEvent.BossBarColor.PURPLE;});
        bar.setProgress(Math.clamp(getHealth()/getMaxHealth(),0,1));bar.setName(Component.literal(title()+(introTicks()>0?" | Awakening":"")));
        if(introTicks()>0){brake(l);if(introTicks()==introDuration())cue(l,position(),"awaken",1.65f,1);if(introTicks()%8==0)fx(l,position(),16,.7);entityData.set(INTRO,introTicks()-1);return;}
        for(int j=0;j<5;j++)if(cooldown[j]>0)cooldown[j]--;
        if(ps.isEmpty()){if(skill()!=null||pendingSkill>=0)cancel();brake(l);return;}
        Skill s=skill();
        if(s!=null){
            int age=attackTick();if(age<s.windup)face(castDirection);
            // Brake instead of freezing instantly; once planted, preserve
            // cast origin and timing through active/recovery windows.
            brake(l);active(l,ps,s,age);
            if(age+1>=s.duration()){boolean ultimate=attackIndex()==4;cancel();rest=ultimate?23:12;}
            else entityData.set(AGE,age+1);return;
        }
        if(prepare(l,ps))return;
        ServerPlayer target=selectTarget(ps);if(target==null){brake(l);return;}
        if(rest>0){rest--;chase(l,target);return;}
        int chosen=selectSkill(l,target);
        if(chosen>=0){beginApproach(target,chosen);prepare(l,ps);return;}
        if(distance(target.position(),position())<3.2&&tickCount%24==0&&visible(l,position(),target)){
            brake(l);face(flat(target.position().subtract(position())));
            if(target.hurtServer(l,l.damageSources().mobAttack(this),getKind().damage))push(l,target,flat(target.position().subtract(position())).scale(.24).add(0,.12,0));
            swing(net.minecraft.world.InteractionHand.MAIN_HAND,net.minecraft.world.item.component.SwingAnimation.DEFAULT);rest=9;
        }else chase(l,target);
    }
    @Override public boolean hurtServer(ServerLevel l,DamageSource source,float damage){
        if(introTicks()>0||settled)return false;
        if(source.getEntity() instanceof ServerPlayer p){if(!eligible(p))return false;if(!debug&&!participants.contains(p.getUUID())){if(participants.size()>=4)return false;participants.add(p.getUUID());}}
        else if(!debug)return false;
        float before=getHealth();boolean ok;damaging=true;try{ok=super.hurtServer(l,source,damage);}finally{damaging=false;}
        if(source.getEntity() instanceof ServerPlayer p&&getHealth()<before)contribution.merge(p.getUUID(),(double)(before-getHealth()),Double::sum);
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
