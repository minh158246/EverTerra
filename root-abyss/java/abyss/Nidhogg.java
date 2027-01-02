package abyss;

import com.everterra.next.c9.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
import java.util.*;
import static abyss.RootAbyss.*;
import static abyss.Rig.Move.*;
import static abyss.Hazards.*;
import static com.everterra.next.c9.NiflheimChamber.ROOTS;
import static java.lang.Math.*;

public final class Nidhogg extends PathfinderMob {
    private static EntityDataAccessor<Integer> integer(){return SynchedEntityData.defineId(Nidhogg.class,EntityDataSerializers.INT);}
    private static final EntityDataAccessor<Integer> CLOCK=integer(),STAGE=integer(),CAST=integer(),AGE=integer(),NODES=integer(),ROOT=integer();
    private static final EntityDataAccessor<Float> TURN=SynchedEntityData.defineId(Nidhogg.class,EntityDataSerializers.FLOAT),
        TURN_RATE=SynchedEntityData.defineId(Nidhogg.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<BlockPos> AIM=SynchedEntityData.defineId(Nidhogg.class,EntityDataSerializers.BLOCK_POS);
    static final Rig.Move[][] CYCLE={
        {BITE,SWEEP,BREATH,EMERGE,FLOOD,SLAM},
        {MALICE,COLLAPSE,BLOOD,SPIRAL,BREATH,COIL,EMERGE},
        {DESCENT,BREATH,COIL,BLOOD,SPIRAL,SLAM,MALICE,FLOOD}
    };
    private final ServerBossEvent bar=new ServerBossEvent(UUID.randomUUID(),Component.literal("Níðhöggr • The Root-Devouring Dragon"),BossEvent.BossBarColor.PURPLE,BossEvent.BossBarOverlay.PROGRESS);
    final ScalePart[] parts=new ScalePart[23];
    int cursor,boost,hitDelay,markTicks;
    float previousVitality=-1;
    private final Map<UUID,Integer> cleansing=new HashMap<>();
    UUID marked;
    boolean lastUsed;
    public Nidhogg(EntityType<? extends PathfinderMob> type,Level level){
        super(type,level);setNoAi(true);setNoGravity(true);noPhysics=true;setPersistenceRequired();
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);
        b.define(CLOCK,0).define(STAGE,1).define(CAST,0).define(AGE,0).define(NODES,0).define(ROOT,0)
            .define(TURN,-1.15f).define(TURN_RATE,.006f).define(AIM,new BlockPos(0,1,22));
    }
    public int phase(){return entityData.get(STAGE);}
    public int age(){return entityData.get(AGE);}
    public int roots(){return entityData.get(ROOT);}
    public int nodes(){return entityData.get(NODES);}
    public Rig.Move move(){return Rig.Move.values()[entityData.get(CAST)];}
    double desiredSpeed(){
        double normal=(.011+phase()*.005)*(boost>0?1.28:1);
        return switch(move()){
            case BREATH -> {
                var aim=Vec3.atLowerCornerOf(entityData.get(AIM));
                double az=atan2(aim.x,aim.z);
                double target=az-acos(clamp((11.9+(phase()==3?2:phase()==2?.64:0))/max(12.0,aim.horizontalDistance()),0.,1.));
                yield age()<BREATH.wind-6?clamp(Rig.wrap(target-entityData.get(TURN))*.16,-.074,.074):0.;
            }
            case BREAK,BITE,SLAM,EMERGE,DESCENT -> {
                var aim=Vec3.atLowerCornerOf(entityData.get(AIM));
                double target=atan2(aim.x,aim.z);
                yield age()<move().wind-9?clamp(Rig.wrap(target-entityData.get(TURN))*.13,-.065,.065):0.;
            }
            case BLOOD,STAGGER,DEATH,LAST -> 0.;
            case INTRO -> .006;
            case SPIRAL -> normal+.038*Rig.window(age(),move().duration(),21,20);
            case SWEEP -> normal+.031*Rig.window(age(),move().duration(),15,18);
            default -> normal;
        };
    }
    double speed(){return entityData.get(TURN_RATE);}
    public Rig pose(double partial){
        return new Rig(entityData.get(CLOCK)+partial,age()+partial,entityData.get(TURN)+speed()*partial,
            phase(),move(),Vec3.atLowerCornerOf(entityData.get(AIM)));
    }
    @Override public boolean isPushable(){return false;}
    @Override public boolean isPickable(){return false;}
    @Override public boolean canBeHitByProjectile(){return false;}
    @Override public boolean hurtServer(ServerLevel l,DamageSource s,float damage){return false;}
    @Override public boolean canBeAffected(MobEffectInstance e){return false;}
    @Override public boolean shouldRenderAtSqrDistance(double d){return d<10000;}
    private void sound(String name,Vec3 pos){
        level().playSound(null,BlockPos.containing(position().add(pos)),SOUNDS.get(name),SoundSource.HOSTILE,2.3f,1f);
    }
    void cast(Rig.Move move,Vec3 goal){
        cleansing.clear();
        entityData.set(CAST,move.ordinal());entityData.set(AGE,0);
        entityData.set(AIM,BlockPos.containing(goal.add(.5,.5,.5)));
        entityData.set(NODES,move==BLOOD||move==LAST||move==COIL?7:0);
        String cue=switch(move){
            case EMERGE->"burrow";case CHANGE->phase()==3?"ragnarok":"roar";case DEATH->"death";
            case SPIRAL->"spiral_gust";case DESCENT->"descent_dive";case FLOOD->"hvergelmir";case STAGGER->"stagger";
            case BREATH->"gravewind";case LAST->"lastroot_charge";case BLOOD->"blood_siphon";case MALICE->"malice_whisper";case COIL->"coil_grind";case COLLAPSE->"root_collapse";default->null;
        };
        if(cue!=null)sound(cue,goal);
    }
    public boolean skipIntro(){if(move()!=INTRO)return false;cast(REST,Vec3.ZERO);return true;}
    private boolean busy(){return switch(move()){case INTRO,BREAK,CHANGE,DEATH->true;default->false;};}
    boolean strike(ServerLevel l,int part,DamageSource source,float amount){
        if(!(source.getEntity() instanceof ServerPlayer p)||!inside(p.position(),position())||p.isSpectator()||busy()||amount<=0)return false;
        if(part>=20){
            int mask=1<<(part-20);
            if((nodes()&mask)==0||age()>=move().wind)return false;
            entityData.set(NODES,nodes()&~mask);
            sound("root_break",node(part-20));
            if(nodes()==0||move()==LAST&&Integer.bitCount(nodes())<=1)cast(STAGGER,Vec3.ZERO);
            return true;
        }
        if(hitDelay>0||move()==LAST&&age()<move().wind)return false;
        float scale=part==16&&move()==BREATH||part==17&&move()==STAGGER||part>=18&&move()==SPIRAL?2.7f:
            part==0||part==16?1.25f:part>=9?.65f:1f;
        if(move()==COIL&&nodes()!=0)scale*=.28f;
        if(move()==STAGGER)scale*=1.45f;
        int[] gates={864,768,672,336};
        float floor=roots()<4?gates[roots()]:lastUsed?1:96;
        float hit=min(64,amount*scale);
        float hp=max(floor,getHealth()-hit);
        setHealth(hp);hitDelay=5;
        particles(l,parts[part].position().subtract(position()),8);
        if(hp<=floor){
            restore(l);
            if(roots()<4)cast(BREAK,site(ROOTS[roots()]));
            else if(!lastUsed){lastUsed=true;cast(LAST,Vec3.ZERO);}
            else cast(DEATH,Vec3.ZERO);
        }
        return true;
    }
    private void particles(ServerLevel l,Vec3 local,int n){
        var v=position().add(local);
        l.sendParticles(ParticleTypes.SOUL,v.x,v.y,v.z,n,.62,.55,.6,.055);
        l.sendParticles(ParticleTypes.ASH,v.x,v.y,v.z,n*2,1.7,1.3,1.7,.05);
    }
    private void syncParts(ServerLevel l,Rig r){
        for(int i=0;i<parts.length;i++){
            boolean node=i>=20;
            boolean needed=node?(nodes()&(1<<(i-20)))!=0&&age()<move().wind:move()!=DEATH;
            ScalePart part=parts[i];
            if(!needed){if(part!=null)part.discard();parts[i]=null;continue;}
            var pos=position().add(node?node(i-20):r.hit(i));
            if(part==null||part.isRemoved()){
                part=(i>=10?JOINT:PLATE).create(l,EntitySpawnReason.TRIGGERED);
                if(part==null)continue;
                part.owner=this;part.index=i;
                part.setPos(pos.add(0,-part.getBbHeight()*.5,0));
                if(l.addFreshEntity(part))parts[i]=part;
            }else part.setPos(pos.add(0,-part.getBbHeight()*.5,0));
        }
    }
    private void rupture(ServerLevel l,int index){
        int[] root=ROOTS[index];
        var base=blockPosition().offset(root[0],-1,root[1]);
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)if(x*x+z*z<=6){
            var ground=base.offset(x,0,z);
            if(l.getBlockState(ground).is(CRUST))l.setBlock(ground,WOUND.defaultBlockState(),3);
            for(int y=1;y<=5;y++){
                var pos=ground.above(y);var state=l.getBlockState(pos);
                if(state.is(ANCHOR))
                    l.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
            }
        }
        entityData.set(ROOT,index+1);
        particles(l,site(root).add(0,3,0),35);
        sound("root_break",site(root));
    }
    private void pit(ServerLevel l,int[] v,boolean open){
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)if(dx*dx+dz*dz<=5){
            var p=blockPosition().offset(v[0]+dx,-1,v[1]+dz);
            if(open&&l.getBlockState(p).is(CRUST))l.setBlock(p,Blocks.AIR.defaultBlockState(),3);
            else if(!open&&l.getBlockState(p).isAir())l.setBlock(p,CRUST.defaultBlockState(),3);
        }
    }
    private void wall(ServerLevel l,boolean up){
        for(int i=0;i<60;i++)if(i%15>2&&i%15<12){
            var point=BlockPos.containing(position().add(ring(i*TAU/60,18)));
            for(int h=0;h<2;h++){
                var p=point.above(h);
                if(up&&l.getBlockState(p).isAir()&&l.noCollision(null,new AABB(p))&&
                        l.getEntities((Entity)null,new AABB(p),e->e instanceof ServerPlayer).isEmpty())l.setBlock(p,VEIN.defaultBlockState(),3);
                if(!up&&l.getBlockState(p).is(VEIN))l.setBlock(p,Blocks.AIR.defaultBlockState(),3);
            }
        }
    }
    private void restore(ServerLevel l){
        if(move()==COLLAPSE)for(var p:PITS)pit(l,p,false);
        if(move()==COIL)wall(l,false);
    }
    private void fight(ServerLevel l,Rig r,List<ServerPlayer> players){
        int u=age()-move().wind;
        if(move()==INTRO){
            if(age()==2)sound("ambient",Vec3.ZERO);
            if(age()==95){particles(l,r.hit(0),30);sound("bite",r.hit(0));}
            if(age()==134){
                sound("roar",r.hit(0));
                for(var p:players){
                    p.connection.send(new ClientboundSetTitlesAnimationPacket(5,21,8));
                    p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("THE ROOT-DEVOURING DRAGON")));
                    p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("NÍÐHÖGGR").withColor(0xc04153)));
                }
            }
        }
        if(u==0){
            switch(move()){
                case BREAK -> rupture(l,roots());
                case BITE -> sound("bite",r.aim);
                case SLAM -> sound("root_slam",r.aim);
                case SWEEP -> sound("tail_rend",r.hit(12));
                case BREATH -> sound("breath_release",r.hit(16));
                case FLOOD -> sound("flood_impact",r.aim);
                case EMERGE -> sound("emerge",r.aim);
                case COIL -> wall(l,true);
                case BLOOD -> {heal(6*Integer.bitCount(nodes()));boost=160;}
                case LAST -> sound("lastroot_impact",r.aim);
                case DESCENT -> sound("root_slam",r.aim);
                default -> {}
            }
            if(move()!=REST&&move()!=STAGGER)particles(l,r.aim,20);
        }
        if(move()==COLLAPSE&&u>=0&&u<=30&&u%10==0){pit(l,PITS[u/10],true);sound("root_break",site(PITS[u/10]));}
        if(r.lift>3&&age()%26==0)sound("wing_flap",r.hit(3));
        if(tickCount%50==0&&move()!=DEATH)sound("heartbeat",r.hit(3));
        for(var p:players){
            var v=p.position().subtract(position());
            if(v.y< -1.25){
                RootAbyss.travel(p,l,blockPosition().offset(0,0,22),180);continue;
            }
            if(p.isCreative()||p.isSpectator()||move()==DEATH)continue;
            boolean malice=markTicks>0&&p.getUUID().equals(marked);
            boolean inLight=light(v);
            if(inLight){
                int ticks=cleansing.merge(p.getUUID(),1,Integer::sum);
                if(malice&&ticks>=12){
                    markTicks=0;malice=false;previousVitality=-1;
                    p.removeEffect(MobEffects.WEAKNESS);
                }
                if(move()==BLOOD&&age()<BLOOD.wind&&nodes()!=0&&ticks%26==0){
                    int index=Integer.numberOfTrailingZeros(nodes());
                    entityData.set(NODES,nodes()&~(1<<index));sound("root_break",node(index));
                    if(nodes()==0){cast(STAGGER,Vec3.ZERO);return;}
                }
                p.removeEffect(MobEffects.WITHER);
            }else cleansing.remove(p.getUUID());
            if(malice){
                if(previousVitality>=0&&p.getHealth()>previousVitality)
                    p.setHealth(previousVitality+.5f*(p.getHealth()-previousVitality));
                previousVitality=p.getHealth();
                if(age()%4==0)particles(l,v.add(0,2,0),1);
            }
            if(r.lift>3&&age()%26==0&&!inLight&&dist(v,r.hit(3))<13){
                var gust=v.subtract(r.hit(3)).multiply(1,0,1).normalize();
                p.push(gust.x*.21,.055,gust.z*.21);p.syncVelocity=true;
            }
            if(tickCount%20==0&&l.getBlockState(p.blockPosition().below()).is(WOUND)){
                p.addEffect(new MobEffectInstance(MobEffects.WITHER,65,1));
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,45,1));
            }
            if(!hit(r,v))continue;
            if(move()==MALICE){marked=p.getUUID();markTicks=180;previousVitality=p.getHealth();p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,100));}
            float damage=switch(move()){
                case LAST->4+4*Integer.bitCount(nodes());
                case BREAK,BITE,SLAM,DESCENT->11;
                case BREATH,EMERGE,SWEEP->7;
                default->4;
            };
            if(p.hurtServer(l,l.damageSources().mobAttack(this),damage*(malice?1.35f:1))){
                var away=v.subtract(r.aim).normalize();
                if(move()==BREATH){
                    var pull=r.hit(16).subtract(v).normalize();
                    away=pull.scale(-pull.dot(cone(r))>.96?.72:-.57);
                    p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,27));
                }else if(move()==SPIRAL||move()==COIL)away=v.normalize().scale(v.horizontalDistance()<20?-.85:1.1);
                if(move()==FLOOD||move()==BREATH||move()==COIL||move()==BREAK){
                    p.addEffect(new MobEffectInstance(MobEffects.WITHER,65));
                    p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,35,1));
                }
                if(move()==LAST||move()==DESCENT)p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,50));
                p.push(away.x*.82,move()==EMERGE?.87:move()==FLOOD||move()==COIL?-.85:.28,away.z*.82);
                p.syncVelocity=true;
            }
        }
    }
    private void finish(ServerLevel l){
        var w=C9World.of(l);
        if(w!=null&&w.state.get(WON,0)==0){
            w.state.put(WON,1);
            for(var v:ROOTS)for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
                var p=blockPosition().offset(v[0]+x,-1,v[1]+z);
                if(l.getBlockState(p).is(WOUND))l.setBlock(p,SCAR.defaultBlockState(),3);
            }
            for(var item:LOOT.entrySet()){
                if(item.getKey().equals("root_devourer_core")&&random.nextInt(20)!=0)continue;
                var drop=new net.minecraft.world.entity.item.ItemEntity(l,getX(),getY()+1,getZ()+21,new ItemStack(item.getValue()));
                l.addFreshEntity(drop);
            }
        }
        bar.removeAllPlayers();discard();
    }
    @Override public void tick(){
        super.tick();setDeltaMovement(Vec3.ZERO);
        if(!(level() instanceof ServerLevel l))return;
        var players=l.players().stream().filter(p->p.isAlive()&&inside(p.position(),position())).toList();
        for(var p:List.copyOf(bar.getPlayers()))if(!players.contains(p))bar.removePlayer(p);
        if(players.isEmpty())return;
        for(var p:players)if(move()!=INTRO||age()>158)bar.addPlayer(p);
        bar.setProgress(getHealth()/getMaxHealth());
        if(boost>0)boost--;
        if(hitDelay>0)hitDelay--;
        if(markTicks>0)markTicks--;
        entityData.set(CLOCK,entityData.get(CLOCK)+1);
        double rate=speed()+clamp(desiredSpeed()-speed(),-.007,.007);
        entityData.set(TURN_RATE,(float)rate);entityData.set(TURN,(float)Rig.wrap(entityData.get(TURN)+rate));
        var r=pose(0);syncParts(l,r);fight(l,r,players);
        if(age()+1<move().duration()){entityData.set(AGE,age()+1);return;}
        restore(l);
        if(move()==DEATH){finish(l);return;}
        if(move()==BREAK&&(roots()==3||roots()==4)){
            entityData.set(STAGE,roots()-1);cursor=0;cast(CHANGE,Vec3.ZERO);return;
        }
        if(move()==LAST){cast(STAGGER,Vec3.ZERO);return;}
        var fighters=players.stream().filter(p->!p.isSpectator()).toList();
        var target=fighters.isEmpty()?players.getFirst():fighters.get(Math.floorMod(cursor,fighters.size()));
        if(move()==REST){
            var cycle=CYCLE[phase()-1];
            var next=cycle[Math.floorMod(cursor++,cycle.length)];
            if(next==MALICE&&!fighters.isEmpty())target=fighters.get(random.nextInt(fighters.size()));
            cast(next,target.position().subtract(position()));
        }else cast(REST,target.position().subtract(position()));
    }
    @Override public void remove(RemovalReason why){
        if(bar!=null)bar.removeAllPlayers();
        if(parts!=null)for(var p:parts)if(p!=null&&!p.isRemoved())p.discard();
        super.remove(why);
    }
    @Override protected void addAdditionalSaveData(ValueOutput o){
        super.addAdditionalSaveData(o);
        o.putInt("Clock",entityData.get(CLOCK));o.putInt("Phase",phase());o.putInt("Cast",move().ordinal());
        o.putInt("Age",age());o.putInt("Nodes",nodes());o.putInt("Roots",roots());o.putInt("Cycle",cursor);
        o.putFloat("Turn",entityData.get(TURN));o.putFloat("TurnRate",entityData.get(TURN_RATE));o.putBoolean("Last",lastUsed);
        var a=entityData.get(AIM);o.putInt("AimX",a.getX());o.putInt("AimY",a.getY());o.putInt("AimZ",a.getZ());
        o.putInt("Boost",boost);o.putInt("MarkTime",markTicks);o.putString("Marked",marked==null?"":marked.toString());
    }
    @Override protected void readAdditionalSaveData(ValueInput v){
        super.readAdditionalSaveData(v);
        entityData.set(CLOCK,v.getIntOr("Clock",0));entityData.set(STAGE,clamp(v.getIntOr("Phase",1),1,3));
        entityData.set(CAST,clamp(v.getIntOr("Cast",0),0,Rig.Move.values().length-1));
        entityData.set(AGE,v.getIntOr("Age",0));entityData.set(NODES,v.getIntOr("Nodes",0));
        entityData.set(ROOT,clamp(v.getIntOr("Roots",0),0,4));cursor=v.getIntOr("Cycle",0);
        entityData.set(TURN,v.getFloatOr("Turn",0));entityData.set(TURN_RATE,v.getFloatOr("TurnRate",.006f));lastUsed=v.getBooleanOr("Last",false);
        entityData.set(AIM,new BlockPos(v.getIntOr("AimX",0),v.getIntOr("AimY",1),v.getIntOr("AimZ",0)));
        boost=v.getIntOr("Boost",0);markTicks=v.getIntOr("MarkTime",0);
        String id=v.getStringOr("Marked","");marked=id.isEmpty()?null:UUID.fromString(id);
    }
}
