package bell;
import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.*;
import com.geckolib.util.GeckoLibUtil;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
import static java.lang.Math.*;
import static bell.Art.*;
import static bell.ZhuMod.*;

public final class Dragon extends PathfinderMob implements GeoEntity {
    final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
    public void registerControllers(AnimatableManager.ControllerRegistrar r){
        var clips=new RawAnimation[ALL.length];
        for(Art a:ALL)clips[a.ordinal()]=RawAnimation.begin().thenLoop("animation.zhulong."+a.key());
        r.add(new AnimationController<Dragon>("breath",5,test->test.setAndContinue(clips[art().ordinal()])));
    }
    static EntityDataAccessor<Integer> integer(){return SynchedEntityData.defineId(Dragon.class,EntityDataSerializers.INT);}
    static final EntityDataAccessor<Integer> SKILL=integer(),AGE=integer(),PHASE=integer(),TIME=integer(),OLD=integer();
    static final EntityDataAccessor<Integer> FALL_FROM=integer(),PREV_POSE=integer(),PREV_PHASE=integer();
    static final EntityDataAccessor<BlockPos> TARGET=SynchedEntityData.defineId(Dragon.class,EntityDataSerializers.BLOCK_POS),PREV_TARGET=SynchedEntityData.defineId(Dragon.class,EntityDataSerializers.BLOCK_POS);
    final ServerBossEvent bar=new ServerBossEvent(UUID.randomUUID(),Component.literal("Zhulong"),BossEvent.BossBarColor.RED,BossEvent.BossBarOverlay.PROGRESS);
    // Muzzle, broad neck (every other joint), thin flank (every joint), paws.
    static final int NECK=18, LAST_SCALE=Orbit.LINKS*8/9;
    static final int PAWS=2+LAST_SCALE+1-NECK;
    final Contact[] contacts=new Contact[PAWS+4];
    final int[] next=new int[ALL.length];
    final Map<UUID,Integer> hit=new HashMap<>();
    float total,pool;boolean taking;
    public Dragon(EntityType<? extends PathfinderMob> type,Level l){
        super(type,l);setNoAi(true);setNoGravity(true);noPhysics=true;setPersistenceRequired();
    }
    public boolean isPickable(){return false;}
    public boolean isPushable(){return false;}
    public boolean canBeHitByProjectile(){return false;}
    public boolean shouldRenderAtSqrDistance(double d){return d<150*150;}
    protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);b.define(SKILL,0).define(AGE,0).define(PHASE,1).define(TIME,0).define(OLD,0).define(FALL_FROM,0);b.define(TARGET,BlockPos.ZERO).define(PREV_TARGET,BlockPos.ZERO).define(PREV_POSE,-1).define(PREV_PHASE,1);
    }
    int phase(){return entityData.get(PHASE);}
    int age(){return entityData.get(AGE);}
    int time(){return entityData.get(TIME);}
    Art art(){return ALL[entityData.get(SKILL)];}
    float hp(){return getHealth()+pool;}
    void init(){total=healthConfig();pool=max(0,total-1024);super.setHealth(min(1024,total));}
    static float healthConfig(){return ZhuMod.health;}
    Orbit orbit(float delta){
        Vec3 target=Vec3.atLowerCornerOf(entityData.get(TARGET));
        Orbit prior=null;
        int snapshot=entityData.get(PREV_POSE);
        if(snapshot>=0&&age()<34){
            int previousAge=(snapshot>>>4)&255;
            Art previous=ALL[clamp(snapshot>>>12,0,ALL.length-1)];
            int previousPhase=entityData.get(PREV_PHASE);
            double continuation=art()==DeathCollapse?0:age()+delta;
            double oldClock=art()==DeathCollapse?time()-age():time()+delta;
            prior=new Orbit(previous,previousAge+continuation,oldClock,previousPhase,snapshot&15,Vec3.atLowerCornerOf(entityData.get(PREV_TARGET)));
        }else if(art()==DeathCollapse&&age()<34){
            int tag=entityData.get(FALL_FROM);
            prior=new Orbit(ALL[tag>>>12],(tag>>>4)&255,time()-age(),phase(),tag&15,target);
        }
        return new Orbit(art(),age()+delta,time()+delta,phase(),entityData.get(OLD),target,prior);
    }
    public void setHealth(float h){
        if(taking&&h<getHealth()){
            float spent=min(pool,getHealth()-h);pool-=spent;h+=spent;
            if(h<=0){super.setHealth(1);start(DeathCollapse,null);return;}
        }
        super.setHealth(h);
    }
    public boolean hurtServer(ServerLevel l,DamageSource src,float amount){
        if(art()==DeathCollapse||!(src.getEntity() instanceof ServerPlayer p)||p.isSpectator()||p.distanceToSqr(this)>72*72)return false;
        taking=true;try{return super.hurtServer(l,src,amount);}finally{taking=false;}
    }
    void sound(String key){level().playSound(null,blockPosition(),SOUNDS.get(key),SoundSource.HOSTILE,2,1);}
    void start(Art a,ServerPlayer p){
        if(art()==DeathCollapse)return;
        int previous=(art().ordinal()<<12)|(min(255,age())<<4)|entityData.get(OLD);
        entityData.set(PREV_POSE,previous);entityData.set(PREV_PHASE,phase());entityData.set(PREV_TARGET,entityData.get(TARGET));
        if(a==DeathCollapse)entityData.set(FALL_FROM,previous);
        entityData.set(OLD,(int)Orbit.after(art(),age(),phase()));
        entityData.set(SKILL,a.ordinal());entityData.set(AGE,0);
        if(a==PhaseTransition)entityData.set(PHASE,min(3,phase()+1));
        if(p!=null){
            Vec3 v=p.position().subtract(position()).multiply(1,0,1);if(v.length()>32)v=v.normalize().scale(32);
            entityData.set(TARGET,BlockPos.containing(v));
        }
        next[a.ordinal()]=time()+a.cooldown;
        sound(a.key());
    }
    Art choose(){
        Art pick=null;double best=-1;
        for(var a:ALL){
            if(!a.skill()||a.phase>phase()||a==art()||time()<next[a.ordinal()])continue;
            double weight=(a.phase==phase()?2.2:1)*(a.eyes==Orbit.after(art(),age(),phase())?.42:1)*(.5+random.nextFloat());
            if(next[a.ordinal()]==0)weight*=3;
            if(weight>best){best=weight;pick=a;}
        }
        return pick==null?DaybreakGaze:pick;
    }
    void bodies(ServerLevel l,Orbit frame){
        for(int i=0;i<contacts.length;i++){
            Vec3 center;
            float size;
            if(i<2){
                center=frame.spine[0].add(Orbit.at(frame.yaw,i==0?5.57:2.87,-.37));
                size=3.02f;
            }else if(i<PAWS){
                int index=i-2+min(i-2,NECK);
                center=frame.spine[index];
                size=(float)max(1.17,Orbit.width(index)*2.02);
            }else{
                var leg=frame.legs[i-PAWS];center=leg.palm();size=(float)(leg.size()*1.55);
            }
            var c=contacts[i];var here=position().add(center).add(0,-size*.5,0);
            if(c==null||c.isRemoved()){
                c=PART.create(l,EntitySpawnReason.TRIGGERED);if(c==null)continue;
                c.owner=this;c.getEntityData().set(Contact.SIZE,size);c.setPos(here);if(l.addFreshEntity(c))contacts[i]=c;
            }else c.setPos(here);
        }
    }
    public void remove(RemovalReason reason){
        if(bar!=null)bar.removeAllPlayers();
        if(contacts!=null)for(Contact c:contacts)if(c!=null&&!c.isRemoved())c.discard();
        super.remove(reason);
    }
    public static boolean scorched(LivingEntity e){return e instanceof ServerPlayer&&SIGNS.size()>3&&e.hasEffect(SIGNS.get(3));}
    static final String[] WARNINGS={
        "Solar Mark • Leave the light or take cover", "Night Seal • Vision dimmed",
        "Deep Winter • Slower movement", "Scorching Season • Healing reduced by 45%",
        "Windbound • Shelter behind a pillar", "Red Rain Brand • Leave crimson pools",
        "Eclipse Fracture • Avoid the next wave", "Nine Darkness • Resist the pull",
        "Torchburn • Retreat from the next flare"};
    void sign(ServerPlayer p,int n){
        if(effectTicks<=0)return;
        if(!p.hasEffect(SIGNS.get(n)))p.sendOverlayMessage(Component.literal(WARNINGS[n]));
        p.addEffect(new MobEffectInstance(SIGNS.get(n),effectTicks,0,false,true,true));
        if(n==1)p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,min(60,effectTicks),0,false,false));
        if(n==2||n==4)p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,min(50,effectTicks),n==2?1:0,false,false));
    }
    static int status(Art a){
        return switch(a){
            case DaybreakGaze->0;case NightfallNineDarknesses->1;case WinterBreath->2;case SummerBreath->3;
            case HeavenSplittingWind->4;case RedRainNorthernWilderness->5;case EclipseJudgment->6;
            case TorchOfNineDarknesses,EternalNightCollapse->7;default->8;
        };
    }
    void force(ServerPlayer p,Vec3 delta){
        var v=p.getDeltaMovement().add(delta);
        p.setDeltaMovement(v.multiply(1,0,1).length()>1.5?delta:v);p.syncVelocity=true;
    }
    void attack(ServerLevel l,ServerPlayer p,Orbit f){
        if(p.isCreative()||p.isSpectator())return;
        Vec3 pos=p.position().subtract(position());double r=pos.horizontalDistance();if(r>43)return;
        Art a=f.art;int t=age(),d=t-a.hit;
        boolean wind=a==HeavenSplittingWind;
        Vec3 src=wind?position().add(0,2,0):position().add(f.spine[0]);
        boolean blocked=l.clip(new ClipContext(src,p.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this)).getType()!=HitResult.Type.MISS;
        if(a==DaybreakGaze&&t==22&&!blocked)sign(p,0);
        if(a==RedRainNorthernWilderness&&t==32)sign(p,5);
        if(wind&&!blocked&&d>=0&&d<58&&t%4==0)
            force(p,pos.multiply(1,0,1).normalize().scale(sin(d*.16)*.46).add(0,d>48?.23:0,0));
        if(a==TorchOfNineDarknesses&&d>=-13&&d<104&&t%5==0){
            var q=f.mark(clamp((d+13)/13,0,8)).subtract(pos);
            if(q.length()<13)force(p,q.normalize().scale(.27));
        }
        int kind=f.hit(pos,blocked);if(kind==0||time()-hit.getOrDefault(p.getUUID(),-200)<16)return;
        boolean radiant=a==DaybreakGaze||a==TorchBreath||a==SummerBreath||a==PrimordialDaybreak;
        boolean marked=(a==DaybreakGaze&&p.hasEffect(SIGNS.get(0)))||
            (a==RedRainNorthernWilderness&&p.hasEffect(SIGNS.get(5)))||
            (a==EclipseJudgment&&p.hasEffect(SIGNS.get(6)))||
            (radiant&&p.hasEffect(SIGNS.get(8)));
        float power=(float)((kind==1?9:a==EternalNightCollapse?29:17)*damage*(1+.18*(radiant?f.day:1-f.day))*(marked?1.1:1));
        if(p.hurtServer(l,l.damageSources().mobAttack(this),power)){
            hit.put(p.getUUID(),time());sign(p,status(a));
            double push=a==NightfallNineDarknesses||a==EclipseJudgment&&sin(atan2(pos.x,pos.z)-f.gap())<=0?-.72:.66;
            if(p.hasEffect(SIGNS.get(7)))push=-.88;
            force(p,pos.multiply(1,0,1).normalize().scale(push).add(0,wind?-.63:.23,0));
        }
    }
    void frost(ServerLevel l,boolean freeze){
        for(int i=0;i<8;i++)for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
            Vec3 v=Orbit.at((i+.5)*Math.TAU/8,26,0);
            var b=blockPosition().offset((int)round(v.x)+x,-1,(int)round(v.z)+z);
            int dx=b.getX()-getBlockX(),dz=b.getZ()-getBlockZ();
            if(abs(hypot(dx,dz)-26)>=1.4||cos(8*atan2(dx,dz))>=-.74)continue;
            var state=l.getBlockState(b);
            if(freeze&&state.is(Blocks.WATER)&&state.getFluidState().isSource())
                l.setBlock(b,Blocks.FROSTED_ICE.defaultBlockState(),2);
            if(!freeze&&state.is(Blocks.FROSTED_ICE))l.setBlock(b,Blocks.WATER.defaultBlockState(),2);
        }
    }
    public void tick(){
        super.tick();setDeltaMovement(Vec3.ZERO);
        if(!(level() instanceof ServerLevel l))return;
        if(total<=0||!Trial.of(l).state.equals(getStringUUID())){discard();return;}
        var nearby=l.players().stream().filter(p->p.isAlive()&&!p.isSpectator()&&distanceToSqr(p)<90*90).toList();
        for(var p:List.copyOf(bar.getPlayers()))if(!nearby.contains(p))bar.removePlayer(p);
        if(nearby.isEmpty()&&art()!=DeathCollapse)return;
        for(var p:nearby)bar.addPlayer(p);
        var a=art();int t=age();var f=orbit(0);bodies(l,f);
        if(t==0||time()%10==0)bar.setName(Component.literal("Zhulong  •  "+phase()+"   |   "+a.label()));
        bar.setProgress(clamp(hp()/total,0f,1f));
        if(t==a.hit)sound(a.key()+"_strike");
        if(a==WinterBreath&&t==32)frost(l,true);
        if(a==WinterBreath&&t==a.end-1||a==DeathCollapse&&t==1||a==PhaseTransition&&t==1)frost(l,false);
        if(a.skill())for(var p:nearby)attack(l,p,f);
        if(time()%100==0)hit.values().removeIf(last->time()-last>40);
        entityData.set(TIME,time()+1);
        if(a==DeathCollapse){
            if(t+1>=a.end){
                Trial.of(l).set("won");
                for(var item:List.of(Items.NETHER_STAR,Items.ECHO_SHARD,Items.HEAVY_CORE))
                    l.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(l,getX()+2,getY()+1,getZ(),new ItemStack(item)));
                discard();return;
            }
        }else if(t+1>=a.end&&a!=PhaseTransition&&(phase()==1&&hp()<=total*.65||phase()==2&&hp()<=total*.3)){
            start(PhaseTransition,null);return;
        }else if(t+1>=a.end){
            var players=nearby.stream().filter(p->!p.isCreative()).toList();
            var targets=players.isEmpty()?nearby:players;
            start(choose(),targets.get(random.nextInt(targets.size())));return;
        }
        entityData.set(AGE,t+1);
    }
    protected void addAdditionalSaveData(ValueOutput o){
        super.addAdditionalSaveData(o);o.putFloat("Total",total);o.putFloat("Pool",pool);
        o.putInt("Skill",art().ordinal());o.putInt("Age",age());o.putInt("Phase",phase());o.putInt("Time",time());
        o.putInt("Old",entityData.get(OLD));o.putLong("Focus",entityData.get(TARGET).asLong());
        o.putInt("FallFrom",entityData.get(FALL_FROM));o.putInt("PrevPose",entityData.get(PREV_POSE));o.putInt("PrevPhase",entityData.get(PREV_PHASE));o.putLong("PrevTarget",entityData.get(PREV_TARGET).asLong());
        for(int i=0;i<next.length;i++)o.putInt("Ready"+i,next[i]);
    }
    protected void readAdditionalSaveData(ValueInput v){
        super.readAdditionalSaveData(v);total=v.getFloatOr("Total",0);pool=v.getFloatOr("Pool",0);
        entityData.set(SKILL,clamp(v.getIntOr("Skill",0),0,ALL.length-1));entityData.set(AGE,v.getIntOr("Age",0));
        entityData.set(PHASE,clamp(v.getIntOr("Phase",1),1,3));entityData.set(TIME,v.getIntOr("Time",0));
        entityData.set(OLD,v.getIntOr("Old",0));entityData.set(TARGET,BlockPos.of(v.getLongOr("Focus",0)));
        entityData.set(FALL_FROM,clamp(v.getIntOr("FallFrom",0),0,(ALL.length<<12)-1));entityData.set(PREV_POSE,clamp(v.getIntOr("PrevPose",-1),-1,(ALL.length<<12)-1));entityData.set(PREV_PHASE,clamp(v.getIntOr("PrevPhase",1),1,3));entityData.set(PREV_TARGET,BlockPos.of(v.getLongOr("PrevTarget",0)));
        for(int i=0;i<next.length;i++)next[i]=v.getIntOr("Ready"+i,0);
    }
}
