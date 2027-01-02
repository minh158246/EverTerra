package wolf;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
import static java.lang.Math.*;
import static wolf.Motion.*;
import static wolf.Move.*;
import static wolf.WolfMod.*;

public final class Fenrir extends PathfinderMob{
    static EntityDataAccessor<Integer> integer(){return SynchedEntityData.defineId(Fenrir.class,EntityDataSerializers.INT);}
    static EntityDataAccessor<Float> decimal(){return SynchedEntityData.defineId(Fenrir.class,EntityDataSerializers.FLOAT);}
    static final EntityDataAccessor<Integer> CAST=integer(),STAGE=integer(),AGE=integer(),FROM_CAST=integer(),FROM_AGE=integer(),FROM_STAGE=integer();
    static final EntityDataAccessor<Float> TURN=decimal(),DIST=decimal(),SPEED=decimal(),FORWARD=decimal();
    static final EntityDataAccessor<BlockPos> LOCK=SynchedEntityData.defineId(Fenrir.class,EntityDataSerializers.BLOCK_POS);
    private final ServerBossEvent bar=new ServerBossEvent(UUID.randomUUID(),Component.literal("Fenrir"),BossEvent.BossBarColor.RED,BossEvent.BossBarOverlay.PROGRESS);
    final Contact[] parts=new Contact[8];
    final Map<UUID,Integer> stacks=new HashMap<>(),expiry=new HashMap<>(),lastHit=new HashMap<>();
    final int[] ready=new int[16];
    BlockPos home=BlockPos.ZERO;
    Vec3 lastSeen=Vec3.ZERO,launch=Vec3.ZERO;
    private float oldTurn,oldStride,clientTurn,clientStride,clientSpeed,oldSpeed,oldForward,clientForward;
    private double drive;
    private int lastPose;
    UUID prey,held;
    float reserve,total;
    int time,previous,before,side=1,stuck,lastScent,heavy,chain;
    boolean taking,connected;
    public Fenrir(EntityType<? extends PathfinderMob> type,Level l){
        super(type,l);setNoAi(true);setNoGravity(true);setPersistenceRequired();
    }
    protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);b.define(CAST,AWAKEN.ordinal()).define(STAGE,1).define(AGE,0).define(FROM_CAST,AWAKEN.ordinal()).define(FROM_AGE,0).define(FROM_STAGE,1).define(TURN,0f).define(DIST,0f).define(SPEED,0f).define(FORWARD,0f).define(LOCK,BlockPos.ZERO);
    }
    public void begin(BlockPos floor,ServerLevel l){
        home=floor.above();setPos(Vec3.atBottomCenterOf(home));launch=position();entityData.set(LOCK,home);
        long players=l.players().stream().filter(p->p.distanceToSqr(this)<180*180&&!p.isSpectator()).count();
        total=Config.HP*(1+Config.MULTI*max(0,players-1));
        super.setHealth(min(1024,total));reserve=max(0,total-1024);sound("howl");
    }
    public float hp(){return reserve+getHealth();}
    public int phase(){return entityData.get(STAGE);}
    public int age(){return entityData.get(AGE);}
    public Move move(){return ALL[entityData.get(CAST)];}
    Vec3 goal(){return Vec3.atBottomCenterOf(entityData.get(LOCK));}
    public Motion pose(float part){
        double turn=entityData.get(TURN),stride=entityData.get(DIST),speed=entityData.get(SPEED),forward=entityData.get(FORWARD);
        if(level().isClientSide()&&lastPose>0){
            double turnDelta=atan2(sin(clientTurn-oldTurn),cos(clientTurn-oldTurn));
            turn=oldTurn+turnDelta*part;
            stride=oldStride+(clientStride-oldStride)*part;
            speed=oldSpeed+(clientSpeed-oldSpeed)*part;
            forward=oldForward+(clientForward-oldForward)*part;
        }else stride+=speed*part;
        double direction=clamp(forward/max(.07,speed),-1,1);
        double at=max(0,age()+part);
        var current=new Motion(move(),at,phase(),turn,stride/8.,speed,tickCount+part,direction);
        if(at<5&&entityData.get(FROM_CAST)!=entityData.get(CAST)){
            var prev=new Motion(ALL[entityData.get(FROM_CAST)],entityData.get(FROM_AGE),entityData.get(FROM_STAGE),
                turn,stride/8.,speed,tickCount+part,direction);
            return current.transition(prev,at);
        }
        return current;
    }
    public void setHealth(float h){
        if(taking&&h<getHealth()){
            float spend=min(getHealth()-h,reserve);reserve-=spend;h+=spend;
            if(h<=0){super.setHealth(1);start(FALL,null);return;}
        }
        super.setHealth(h);
    }
    public boolean hurtServer(ServerLevel l,DamageSource src,float amount){
        if(move()==FALL||!isAlive()||!(src.getEntity() instanceof ServerPlayer p)||p.isSpectator())return false;
        boolean result;
        taking=true;try{result=super.hurtServer(l,src,move()==STAGGER?amount*1.35f:amount);}finally{taking=false;}
        if(result&&amount>=23&&move().skill()&&age()<move().wind&&++heavy>=3){
            heavy=0;start(STAGGER,p);
        }
        return result;
    }
    void sound(String id){
        var cue=SOUNDS.get(id);if(cue!=null)level().playSound(null,blockPosition(),cue,SoundSource.HOSTILE,2f,1f);
    }
    void part(ServerLevel l,int index,Vec3 at){
        var c=parts[index];
        if(c==null||c.isRemoved()){
            c=PART.create(l,EntitySpawnReason.TRIGGERED);if(c==null)return;
            c.owner=this;c.setPos(at.add(0,-1.6,0));if(l.addFreshEntity(c))parts[index]=c;
        }else c.setPos(at.add(0,-1.6,0));
    }
    void cleanup(){
        bar.removeAllPlayers();
        for(var c:parts)if(c!=null&&!c.isRemoved())c.discard();
    }
    public void remove(RemovalReason r){if(bar!=null&&parts!=null)cleanup();super.remove(r);}
    private boolean line(Vec3 a,Vec3 b){
        return level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this)).getType()==HitResult.Type.MISS;
    }
    private Vec3 pivot(){return Vec3.atBottomCenterOf(home);}
    private Vec3 onIsland(Vec3 v,double limit){
        var c=pivot();Vec3 offset=v.subtract(c).multiply(1,0,1);
        return c.add(offset.length()>limit?offset.normalize().scale(limit):offset);
    }
    private ServerPlayer select(List<ServerPlayer> players){
        ServerPlayer best=null;double score=Double.MAX_VALUE;
        for(var p:players){
            double q=distanceTo(p)-stacks.getOrDefault(p.getUUID(),0)*3;
            if(p.getUUID().equals(prey))q+=time%180<18?18:-12;
            if(q<score&&line(position().add(0,4,0),p.getEyePosition())){best=p;score=q;}
        }
        if(best!=null){
            prey=best.getUUID();lastScent=time;
            lastSeen=best.position().add(best.getDeltaMovement().scale(min(9,distanceTo(best)*.2)));
            return best;
        }
        if(time-lastScent>100)lastSeen=pivot();
        return null;
    }
    Move choose(ServerPlayer p){
        if(p==null)return PROWL;
        double d=distanceTo(p),high=-1;Move pick=PROWL;
        for(Move m:ALL){
            int i=m.ordinal();if(!m.skill()||phase()<m.phase||ready[i]>time||d>m.range||i==previous||m==CALAMITY_POUNCE&&d<25)continue;
            double weight=(.2+random.nextFloat())*(1+min(1.5,(time-ready[i])/400.))*(before==i?.28:1);
            if(d<=19&&(m.jaw()||i==2))weight*=2.6;
            if(m.phase==phase())weight*=1.22;
            if(m==RAGNAROK_END_OF_THE_GODS&&ready[i]==0)weight*=2.8;
            if(weight>high){pick=m;high=weight;}
        }
        return pick;
    }
    public void start(Move m,ServerPlayer target){
        if(move()==FALL)return;
        held=null;connected=false;
        entityData.set(FROM_CAST,move().ordinal());entityData.set(FROM_AGE,age());entityData.set(FROM_STAGE,phase());
        if(m==RENDING_CLAWS)drive=clamp(drive,-.18,.38);
        entityData.set(CAST,m.ordinal());entityData.set(AGE,0);
        launch=position();
        if(m==SHATTER)entityData.set(STAGE,2);
        if(m==UNBIND)entityData.set(STAGE,3);
        if(m.skill()){
            if(target!=null)entityData.set(LOCK,BlockPos.containing(onIsland(target.position().add(target.getDeltaMovement().scale(6)),88)));
            before=previous;previous=m.ordinal();
            ready[previous]=time+(int)(m.cooldown*(phase()==1?1:phase()==2?.85:.7)*(1-Config.FURY*(1-hp()/total)));
            sound(m.id()+"_wind");
        }else if(m!=PROWL)sound(switch(m){case SHATTER->"tension";case UNBIND->"stretch";case FALL->"death";case STAGGER->"snarl";default->"alert";});
        if(m==PROWL&&random.nextBoolean())side=-side;
    }
    private void steer(ServerLevel l,ServerPlayer target){
        Move m=move();int t=age(),delta=t-m.nextImpact(t);
        double yaw=entityData.get(TURN);
        Vec3 to=lastSeen.subtract(position()).multiply(1,0,1);
        double distance=to.length();
        boolean rush=m.jaw()||m==EARTHSHATTER_RAMPAGE||m==RAGNAROK_END_OF_THE_GODS;
        boolean lock=rush&&delta>=-11&&delta<=6;
        if(!lock&&!m.breakFree()&&m!=FALL&&m!=STAGGER&&(m!=RIVER_OF_VAN||t<m.wind)&&(m!=CALAMITY_POUNCE||t<m.wind)&&(m!=RAVENOUS_TRENCH||t<m.wind)){
            double targetYaw=atan2(to.x,to.z);
            if(m==PROWL&&distance>8)targetYaw+=side*(distance<26?.72:.32);
            double diff=targetYaw-yaw;
            yaw+=clamp(atan2(sin(diff),cos(diff))*(m==PROWL?.25:1),-.119,.119);
            entityData.set(TURN,(float)yaw);
        }
        double pace=(phase()==1?1:phase()==2?1.2:1.35)*(1+Config.FURY*(1-hp()/total));
        double speed=(distance>29?.75:distance>14?.48:distance<7?-.29:.13)*pace;
        if(m==PROWL&&distance<16)speed=distance<10?-.26:.24;
        if(m==VANARGANDRS_HUNT&&distance>16)speed=1.12*pace;
        // Reach the target with the canine tips, not with the centre of the chest.
        double standOff=12.15*(phase()==3?1.4:1);
        if(m.jaw()&&delta< -11&&distance<standOff+3)speed=-.27;
        if(lock)speed=delta<0?(m==EARTHSHATTER_RAMPAGE||m==RAGNAROK_END_OF_THE_GODS?2.25:clamp((distance-standOff)/(-delta),-.38,m==ODINS_DEMISE?2.65:1.48)):.06;
        if(m==ODINS_DEMISE&&delta>=-24&&delta< -11)speed=distance>29?2:0;
        if(m==RENDING_CLAWS)speed=clamp((distance-10*(phase()==3?1.4:1))*.18,-.18,.38);
        if(m==FETTERSTORM||m==RAVENOUS_TRENCH||m==ECLIPSE_HUNGER||m==DEVOUR_THE_NINE_REALMS||m==RIVER_OF_VAN||m==HOWL_OF_FIMBULWINTER||m==FALL||m==STAGGER||m.breakFree()||m==CALAMITY_POUNCE||held!=null||m==RAGNAROK_END_OF_THE_GODS&&(t<42||t>148))speed=0;
        if(hasEffect(MobEffects.SLOWNESS))speed*=.76;
        // Ease into chase, backstep and ordinary approach. Timed attack
        // lunges and the pounce flight retain their server-authored trajectories.
        if(m==PROWL||!lock&&m.jaw()&&delta< -11||m==RENDING_CLAWS){
            if(m==PROWL)drive=clamp(drive,-.38,1.1*pace);
            double acceleration=abs(speed)<abs(drive)?.19:.115;
            drive+=clamp(speed-drive,-acceleration,acceleration);speed=drive;
        }else drive=speed;
        Vec3 now=position(),dest=now.add(polar(yaw,speed));
        if(m==CALAMITY_POUNCE&&t>=m.wind&&t<=m.hit){
            double f=unit((t-m.wind)/(double)(m.hit-m.wind));
            dest=launch.lerp(goal(),Motion.pounceTravel(f)).add(0,14*pow(max(0,4*f*(1-f)),1.10),0);
        }else dest=onIsland(dest,87).add(0,max(0,getY()-home.getY()-1.6),0);
        Vec3 diff=dest.subtract(now);
        if(l.hasChunkAt(BlockPos.containing(dest))){
            if(l.noCollision(this,getBoundingBox().move(diff))){
                setPos(dest);stuck=0;
            }else if(++stuck>2){
                if(stuck%17==0)side=-side;
                var sidestep=polar(yaw+side*PI/2,.63);
                if(l.noCollision(this,getBoundingBox().move(sidestep)))setPos(now.add(sidestep));else side=-side;
            }
        }
        var velocity=position().subtract(now);
        float moved=(float)velocity.horizontalDistance();
        var old=entityData.get(DIST);
        entityData.set(SPEED,moved);entityData.set(DIST,old+moved);
        entityData.set(FORWARD,(float)velocity.dot(polar(yaw,1)));
        if((int)(old/4)!=(int)((old+moved)/4)&&getY()<=home.getY()+.1){
            sound(moved>1?"gallop":moved>.45?"run":"walk");
            sound(l.getBlockState(blockPosition().below()).is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK)?"snow":"rock");
        }
    }
    private void strike(ServerLevel l,ServerPlayer p,double base,int delay,Vec3 origin){
        var id=p.getUUID();
        if(time-lastHit.getOrDefault(id,-1000)<delay||!line(origin,p.getEyePosition()))return;
        int n=stacks.getOrDefault(id,0);
        float amount=(float)(base*Config.DAMAGE*(1+Config.FURY*(1-hp()/total))*(phase()==3?1.4:phase()==2?1.2:1)*(1+.05*n));
        if(p.hurtServer(l,l.damageSources().mobAttack(this),amount)){
            lastHit.put(id,time);connected=true;expiry.put(id,time+240);stacks.put(id,min(5,n+1));
            if(move()==HOWL_OF_FIMBULWINTER||move()==RIVER_OF_VAN||move()==GLEIPNIRS_WRATH&&phase()<3||move()==RAVENOUS_TRENCH)
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,34,1));
            if(move()==FETTERSTORM)p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,32,2));
            if(move()==RIVER_OF_VAN)p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,50,0));
            if(move()==ECLIPSE_HUNGER)p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,44,0));
            if(move()==HOWL_OF_FIMBULWINTER)p.setTicksFrozen(min(115,p.getTicksFrozen()+55));
            if(move()==DIVINE_FLESH_REND&&!p.isShiftKeyDown())held=id;
            else{
                var dir=p.position().subtract(origin).multiply(1,0,1).normalize();
                double knock=move()==DEVOUR_THE_NINE_REALMS?-.72:move()==RAGNAROK_END_OF_THE_GODS?1.10:move()==FETTERSTORM?.86:.55;
                double lift=move()==RAVENOUS_TRENCH?.67:move()==RAGNAROK_END_OF_THE_GODS?.51:.24;
                p.setDeltaMovement(dir.scale(knock).add(0,lift,0));p.syncVelocity=true;
            }
        }
    }
    static boolean sweep(AABB box,Vec3 a,Vec3 b,double r){var hit=box.inflate(r);return hit.contains(a)||hit.contains(b)||hit.clip(a,b).isPresent();}
    private void combat(ServerLevel l,ServerPlayer p,Motion r,Motion prev,Vec3 old){
        var m=move();int t=age(),d=t-m.nextImpact(t);var base=position();
        var jaw=r.world(r.jaw,base);var pos=p.position();var box=p.getBoundingBox();
        double range=pos.distanceTo(base);
        var from=base.add(0,2,0);
        if(m.jaw()&&d>=-2&&d<=2&&sweep(box,prev.world(prev.jaw,old),jaw,(m==ODINS_DEMISE?5:2.25)*r.size))
            strike(l,p,m==ODINS_DEMISE?68:m==VANARGANDRS_HUNT?26:38,12,from);
        if(m==DIVINE_FLESH_REND&&p.getUUID().equals(held)){
            if(d>22||p.isShiftKeyDown()||!line(from,p.getEyePosition())){
                held=null;p.setDeltaMovement(polar(r.yaw,1.1).add(0,.51,0));
            }else p.setDeltaMovement(jaw.subtract(pos).scale(.29));
            p.syncVelocity=true;
        }
        if(m==RENDING_CLAWS&&abs(d)<=3){
            int i=t<32?0:1;
            if(t>50&&abs(range-(t-56)*1.35)<2.7||sweep(box,prev.world(prev.paw(i),old),r.world(r.paw(i),base),1.8*r.size)||
                t<=50&&abs(d)<=2&&clawArcHits(r,pos.subtract(base)))strike(l,p,t>50?41:27,14,from);
        }
        if(m==CALAMITY_POUNCE&&d>=0&&d<=13&&abs(range-1.45*d)<2.8&&pos.y<home.getY()+1.1)
            strike(l,p,47,18,from);
        if(m==GLEIPNIRS_WRATH&&t>=39&&t<=49&&pos.distanceTo(goal())<(phase()==1?5:7))strike(l,p,phase()==3?51:24,20,goal().add(0,2,0));
        if(m==HOWL_OF_FIMBULWINTER&&d>=0&&d<48&&abs(range-1.4*d)<2&&pos.y<base.y+1.1&&!p.isBlocking())strike(l,p,26,16,from);
        if(m==RIVER_OF_VAN&&t>=31){
            var q=pos.subtract(base).yRot((float)-r.yaw);
            if(q.z>=8&&q.z<=min(55,8+(t-31)*1.6)&&q.y<1.35)
                if(inStream(q.x,q.z))strike(l,p,12,22,from);
        }
        if(m==EARTHSHATTER_RAMPAGE||m==RAGNAROK_END_OF_THE_GODS){
            if(d>=-8&&d<=1&&sweep(box,old.add(0,1,0),base.add(0,1,0),3.4*r.size))strike(l,p,34,16,from);
            if(d>=0&&d<10&&abs(range-1.65*d)<2.6&&pos.y<base.y+1)strike(l,p,39,16,from);
        }
        // Fetter blades sweep horizontally, trench waves excavate three
        // forward paths, eclipse forks split the floor, and Devour contracts
        // nine paths inward. All five attacks have server-side escape lanes.
        Vec3 anchor=m==RAVENOUS_TRENCH?base:goal();
        for(int i=0;i<patternCount(m);i++){
            double dt=t-patternTick(m,i);
            if(patternHits(m,i,r.yaw,dt,pos.subtract(anchor))){
                double dmg=switch(m){case FETTERSTORM->38;case RAVENOUS_TRENCH->42;
                    case ECLIPSE_HUNGER->54;case DEVOUR_THE_NINE_REALMS->60;default->67;};
                strike(l,p,dmg,15,anchor.add(0,2,0));
            }
        }
        if(m==DEVOUR_THE_NINE_REALMS&&t>=161&&t<=166&&pos.distanceTo(goal())<13)
            strike(l,p,75,20,goal().add(0,3,0));
        if(m==RAGNAROK_END_OF_THE_GODS){
            if(t>=232&&t<=235&&pos.distanceTo(goal())<18)strike(l,p,105,20,goal().add(0,3,0));
            if(t>=236&&t<259&&abs(pos.distanceTo(goal())-(t-232)*1.94)<2.6&&pos.y<goal().y+1.4)
                strike(l,p,52,20,goal().add(0,2,0));
        }
    }
    static boolean inStream(double x,double z){
        for(int i=-1;i<=1;i++)if(abs(x-stream(z,i).x)<1.65)return true;
        return false;
    }
    void events(){
        var m=move();int t=age();
        if(m.skill()){
            if(t==m.wind)sound(m.id()+"_strike");
            if(t==m.hit)sound(m.id()+"_impact");
            if(t==m.end-9)sound(m.id()+"_echo");
            if(m.jaw()&&t==m.nextImpact(t)-12)sound("open");
            if(m.jaw()&&t==m.nextImpact(t))sound("bite");
            if(m==RENDING_CLAWS&&t==m.nextImpact(t))sound("claw");
            if(m==FETTERSTORM&&(t==22||t==48||t==71||t==94))sound("fetter_snap");
            if(m==RAVENOUS_TRENCH&&(t==38||t==57||t==76))sound("trench_grind");
            if(m==RAGNAROK_END_OF_THE_GODS){
                if(t==0)sound("heart");
                if(t==35)sound("shatter");
                if(t==m.nextImpact(t))sound("landing");
                if(t==143)sound("tension");
                if(t==156)sound("crack");
                if(t==191)sound("eclipse");
                if(t==232)sound("end");
                if(t==264)sound("breathe");
            }
            if(m==CALAMITY_POUNCE&&t==51)sound("landing");
            if(m==DIVINE_FLESH_REND&&t==34&&held!=null)sound("drag");
            if(m.jaw()&&t==m.nextImpact(t)+3)sound("close");
            if(m==HOWL_OF_FIMBULWINTER&&t==36)sound("winter");
            if(m==ODINS_DEMISE&&t==41)sound("odin");
            if(m==ECLIPSE_HUNGER&&(t==56||t==81||t==106))sound("eclipse");
            if(m==DEVOUR_THE_NINE_REALMS&&(t==49||t==80||t==111))sound("crack");
            if(m==DEVOUR_THE_NINE_REALMS&&t==161)sound("end");
        }
        if(m==FALL&&t==34)sound("howl");
        if(m==PROWL&&age()==1&&time%3==1)sound("growl");
        if(m==SHATTER&&t==61){sound("phase_two");sound("crack");}
        if(m==UNBIND&&t%19==4&&t<80)sound("heart");
        if(m==UNBIND&&t==84){sound("phase_three");sound("shatter");}
        if(m==AWAKEN&&t==52)sound("alert");
        if(m==PROWL&&time%50==0)sound("hunt");
    }
    public void tick(){
        super.tick();setDeltaMovement(Vec3.ZERO);
        if(!(level() instanceof ServerLevel l)){
            oldTurn=clientTurn;oldStride=clientStride;oldSpeed=clientSpeed;oldForward=clientForward;
            clientTurn=entityData.get(TURN);clientStride=entityData.get(DIST);clientSpeed=entityData.get(SPEED);clientForward=entityData.get(FORWARD);
            if(lastPose==0){oldTurn=clientTurn;oldStride=clientStride;oldSpeed=clientSpeed;oldForward=clientForward;}
            lastPose=tickCount;return;
        }
        if(total<=0){discard();return;}
        if(!Trial.of(l).bound.equals(getStringUUID())){discard();return;}
        var nearby=l.players().stream().filter(p->p.isAlive()&&p.position().distanceToSqr(pivot())<=180*180&&!p.isSpectator()).toList();
        for(var p:List.copyOf(bar.getPlayers()))if(!nearby.contains(p))bar.removePlayer(p);
        if(nearby.isEmpty()&&move()!=FALL)return;
        for(var p:nearby)bar.addPlayer(p);
        time++;
        if(time%20==0){
            stacks.keySet().removeIf(id->time>expiry.getOrDefault(id,0));expiry.keySet().retainAll(stacks.keySet());
            lastHit.keySet().removeIf(id->time-lastHit.get(id)>250);
            for(var p:nearby){
                int n=stacks.getOrDefault(p.getUUID(),0);
                if(n>0||Config.DEBUG)p.sendOverlayMessage(Component.literal("Predation "+n+"/5"+(Config.DEBUG?" | "+move()+" "+age()+" | "+Math.round(hp())+" HP | "+String.format(Locale.ROOT,"%.1f b/s",20*entityData.get(SPEED)):"")));
            }
        }
        bar.setProgress((float)unit(hp()/total));
        bar.setDarkenScreen(phase()==3&&move()!=FALL||move()==ECLIPSE_HUNGER);
        if(age()==0||time%20==0)bar.setName(Component.literal("Fenrir • "+(phase()==1?"Bound Calamity":phase()==2?"Unchained God-Eater":"Ragnarök Incarnate")+"  |  "+move().title()));
        var p=select(nearby);var prev=lastMotion!=null&&lastMotion.move==move()?lastMotion:pose(-1);var old=position();steer(l,p);events();
        var r=pose(0);
        lastMotion=r;
        part(l,0,r.world(r.head,position()));part(l,1,r.world(r.jaw,position()));part(l,2,r.world(r.shoulder,position()));part(l,3,r.world(r.hip,position()));
        for(int i=0;i<4;i++)part(l,4+i,r.world(r.paw(i).add(0,.7,0),position()));
        if(move().skill())for(var player:nearby)combat(l,player,r,prev,old);
        int next=age()+1;
        if(move()==FALL){
            if(next>=FALL.end){
                Trial.of(l).set("victory");
                for(String name:DROPS){
                    var it=new net.minecraft.world.entity.item.ItemEntity(l,getX(),getY()+1,getZ(),new ItemStack(ITEMS.get(name)));
                    l.addFreshEntity(it);
                }
                discard();return;
            }
        }else if(!move().breakFree()&&(phase()==1&&hp()<=.7*total||phase()==2&&hp()<=.3*total)){
            start(phase()==1?SHATTER:UNBIND,p);return;
        }else if(next>=move().end){
            if(!connected&&(move()==ODINS_DEMISE||move()==VANARGANDRS_HUNT||move()==RAGNAROK_END_OF_THE_GODS)){start(STAGGER,p);return;}
            if(move().skill()&&phase()==1||chain>=2){chain=0;start(PROWL,p);return;}
            Move nextMove=choose(p);chain=nextMove==PROWL?0:chain+1;start(nextMove,p);return;
        }
        entityData.set(AGE,next);
    }
    private Motion lastMotion;
    protected void addAdditionalSaveData(ValueOutput o){
        super.addAdditionalSaveData(o);
        o.putFloat("Pool",reserve);o.putFloat("Maximum",total);o.putInt("Time",time);o.putInt("Previous",previous);
        o.putInt("Move",move().ordinal());o.putInt("Age",age());o.putInt("Stage",phase());o.putFloat("Heading",entityData.get(TURN));o.putFloat("Stride",entityData.get(DIST));
        o.putLong("Home",home.asLong());o.putLong("Lock",entityData.get(LOCK).asLong());
        o.putDouble("StartX",launch.x);o.putDouble("StartZ",launch.z);
        for(int i=1;i<=15;i++)o.putInt("Ready"+i,ready[i]);
    }
    protected void readAdditionalSaveData(ValueInput v){
        super.readAdditionalSaveData(v);
        reserve=v.getFloatOr("Pool",0);total=v.getFloatOr("Maximum",0);time=v.getIntOr("Time",0);previous=v.getIntOr("Previous",0);
        entityData.set(CAST,clamp(v.getIntOr("Move",0),0,ALL.length-1));entityData.set(AGE,v.getIntOr("Age",0));entityData.set(STAGE,clamp(v.getIntOr("Stage",1),1,3));
        entityData.set(TURN,v.getFloatOr("Heading",0));entityData.set(DIST,v.getFloatOr("Stride",0));
        entityData.set(FROM_CAST,entityData.get(CAST));entityData.set(FROM_AGE,entityData.get(AGE));entityData.set(FROM_STAGE,entityData.get(STAGE));drive=0;
        home=BlockPos.of(v.getLongOr("Home",0));entityData.set(LOCK,BlockPos.of(v.getLongOr("Lock",0)));
        launch=new Vec3(v.getDoubleOr("StartX",getX()),home.getY(),v.getDoubleOr("StartZ",getZ()));
        for(int i=1;i<=15;i++)ready[i]=v.getIntOr("Ready"+i,0);
    }
}
