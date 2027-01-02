package wolf;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/** Vanargandr: one Legendary weapon, target-specific pursuit loop, no wolf summon.
 * Server-owned state. One marked mob per wielder, one strike per victim and cast.
 * Particle silhouette is a curved, three-layer claw sweep in world space. */
public final class VanargandrSkill {
    static final int MAX_MARKS=3, MARK_LIFETIME=140, COOLDOWN=120;
    public static EntityType<VanargandrSlash> SLASH;
    private static final Map<ServerPlayer,Hunt> HUNTS=new WeakHashMap<>();
    static final DustParticleOptions WINE=new DustParticleOptions(0x98263a,.68f);
    static final DustParticleOptions HOT=new DustParticleOptions(0xe65146,.58f);
    static final DustParticleOptions BONE=new DustParticleOptions(0xf3d5b3,.44f);
    static final DustParticleOptions SMOKE=new DustParticleOptions(0x45414d,.50f);
    static final class Hunt {
        ServerLevel level;
        UUID target;
        int marks,expires,lastMark=-100;
        Cast cast;
    }
    static final class Cast {
        final int start;
        final Vec3 origin,aim,side;
        final InteractionHand hand;
        Vec3 strike;
        VanargandrSlash effect;
        Cast(ServerPlayer p,InteractionHand h){
            start=p.tickCount;origin=p.position();hand=h;
            Vec3 d=p.getLookAngle();d=new Vec3(d.x,0,d.z);
            if(d.lengthSqr()<.001){double a=p.getYRot()*Math.PI/180;d=new Vec3(-Math.sin(a),0,Math.cos(a));}
            aim=d.normalize();side=new Vec3(aim.z,0,-aim.x);
        }
    }
    private static Hunt state(ServerPlayer p){
        Hunt h=HUNTS.computeIfAbsent(p,k->new Hunt());
        if(h.level!=p.level()){h.level=p.level();h.target=null;h.marks=0;h.lastMark=-100;h.cast=null;}
        if(p.tickCount>h.expires){h.target=null;h.marks=0;}
        return h;
    }
    private static boolean held(ServerPlayer p,InteractionHand hand){
        return p.getItemInHand(hand).is(WolfMod.ITEMS.get("vanargandr"));
    }
    private static void overlay(ServerPlayer p,String s){
        p.sendOverlayMessage(Component.literal(s).withStyle(ChatFormatting.GOLD));
    }
    private static void dust(ServerLevel l,DustParticleOptions type,Vec3 v){
        l.sendParticles(type,v.x,v.y,v.z,1,0,0,0,0);
    }
    static void mark(ServerPlayer p,LivingEntity target){
        if(!(target instanceof Mob)||!target.isAlive()||p.isAlliedTo(target))return;
        Hunt h=state(p);if(p.tickCount-h.lastMark<6||h.cast!=null)return;
        UUID id=target.getUUID();
        if(!id.equals(h.target)){h.target=id;h.marks=0;}
        h.lastMark=p.tickCount;h.marks=Math.min(MAX_MARKS,h.marks+1);h.expires=p.tickCount+MARK_LIFETIME;
        overlay(p,"Predator's Brand  "+h.marks+"/"+MAX_MARKS);
        Vec3 mid=target.position().add(0,target.getBbHeight()*.60,0);
        for(int a=0;a<h.marks;a++){
            double x=(a-(h.marks-1)*.5)*.25;
            for(int i=0;i<4;i++)dust(p.level(),i==3?BONE:HOT,mid.add(x+.065*i,.22*i-.34,.25));
        }
        if(h.marks==MAX_MARKS)p.level().playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.AMETHYST_BLOCK_HIT,SoundSource.PLAYERS,.55f,.66f);
    }
    static boolean begin(ServerPlayer p,InteractionHand hand){
        Hunt h=state(p);
        if(h.cast!=null||!p.isAlive()||p.isSpectator()||!held(p,hand)||p.getCooldowns().isOnCooldown(p.getItemInHand(hand)))return false;
        h.cast=new Cast(p,hand);
        VanargandrSlash fx=SLASH.create(p.level(),EntitySpawnReason.TRIGGERED);
        if(fx!=null){
            fx.wielder(p.getId(),hand==InteractionHand.MAIN_HAND);
            fx.setPos(p.position());fx.setYRot(p.getYRot());
            if(p.level().addFreshEntity(fx))h.cast.effect=fx;
        }
        p.getCooldowns().addCooldown(p.getItemInHand(hand),COOLDOWN);
        overlay(p,"Fetterbreaker  •  Hunt!");
        p.level().playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.CHAIN_BREAK,SoundSource.PLAYERS,.85f,.64f);
        return true;
    }
    static void register(){
        var key=ResourceKey.create(Registries.ENTITY_TYPE,WolfMod.id("vanargandr_slash"));
        SLASH=Registry.register(BuiltInRegistries.ENTITY_TYPE,key,EntityType.Builder.of(VanargandrSlash::new,MobCategory.MISC)
            .sized(.1f,.1f).noSave().noSummon().clientTrackingRange(8).updateInterval(1).build(key));
        ServerTickEvents.END_SERVER_TICK.register(server->{
            for(ServerPlayer p:server.getPlayerList().getPlayers()){
                if(!HUNTS.containsKey(p))continue;
                Hunt h=state(p);Cast c=h.cast;
                if(!p.isAlive()){if(c!=null&&c.effect!=null)c.effect.discard();h.cast=null;h.marks=0;h.target=null;continue;}
                if(c==null)continue;
                if(!held(p,c.hand)||c.origin.distanceToSqr(p.position())>100){if(c.effect!=null)c.effect.discard();h.cast=null;continue;}
                int age=p.tickCount-c.start;
                if(c.effect!=null&&age<=8)c.effect.setPos(p.position());
                if(age<=3){
                    // Curling dark-gold windup from wrist to shoulder; no floor circle.
                    Vec3 v=p.position().add(0,1.0,0).add(c.aim.scale(.25)).add(c.side.scale(.6));
                    for(int k=0;k<5;k++){
                        double t=(age*5+k)/20.0, ang=t*3*Math.PI;
                        Vec3 w=v.add(c.side.scale(Math.cos(ang)*.35)).add(c.aim.scale(Math.sin(ang)*.32)).add(0,t*.85,0);
                        dust(p.level(),k%3==0?BONE:WINE,w);
                    }
                }else if(age==4){
                    // Momentum is horizontal and collision-respecting; never teleport through blocks.
                    var previous=p.getDeltaMovement();
                    double gap=nearestPreyGap(p,h,c);
                    double speed=Double.isFinite(gap)?Math.max(0,Math.min(1.23,(gap-1.55)/3.25)):1.23;
                    p.setDeltaMovement(c.aim.scale(speed).add(0,Math.min(previous.y,.08),0));
                    p.syncVelocity=true;
                    p.resetAttackStrengthTicker();
                    p.level().playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,1.12f,.66f);
                }else if(age==8){
                    c.strike=p.position();
                    strike(p,h,c);
                }
                if(age>=5&&age<=8&&nearestPreyGap(p,h,c)<1.48&&p.getDeltaMovement().dot(c.aim)>0){
                    var v=p.getDeltaMovement();p.setDeltaMovement(0,v.y,0);p.syncVelocity=true;
                }
                if(age>=5&&age<=13)claw(p,h,c,age);
                if(age>=14)h.cast=null;
            }
        });
    }
    // Keep melee camera and collision clearance. Charge still has its full
    // momentum when no nearby valid prey blocks the forward corridor.
    private static double nearestPreyGap(ServerPlayer p,Hunt h,Cast c){
        double closest=Double.POSITIVE_INFINITY;
        for(Mob m:p.level().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(8,2.4,8),
            m->m.isAlive()&&!p.isAlliedTo(m)&&(m instanceof Enemy||m.getUUID().equals(h.target)))){
            Vec3 d=m.position().subtract(p.position());double f=d.dot(c.aim),lateral=Math.abs(d.dot(c.side));
            if(f<0||Math.abs(d.y)>2.4||lateral>1.25+m.getBbWidth()*.5||!p.hasLineOfSight(m))continue;
            closest=Math.min(closest,Math.max(0,f-m.getBbWidth()*.5));
        }
        return closest;
    }
    private static void strike(ServerPlayer p,Hunt h,Cast c){
        ServerLevel l=p.level();int hits=0;boolean spent=false;
        // Sweep is centered on the player's real lunge endpoint. Limit to the forward
        // path, line of sight and vertical reach; ignore pets/allies and bystanders.
        var candidates=l.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(5.8,2.4,5.8),
            m->m.isAlive()&&!p.isAlliedTo(m)&&(m instanceof Enemy||m.getUUID().equals(h.target)));
        for(Mob m:candidates){
            Vec3 delta=m.position().subtract(c.origin);double forward=delta.dot(c.aim);
            double sideways=Math.abs(delta.dot(c.side));
            if(forward<.0||forward>8.3||sideways>Math.min(2.8,.95+forward*.28)
                ||Math.abs(delta.y)>2.30||m.distanceToSqr(p)>36||!p.hasLineOfSight(m))continue;
            boolean marked=h.marks>0&&m.getUUID().equals(h.target);
            float damage=marked?15+4*h.marks:15;
            if(!m.hurtServer(l,p.damageSources().playerAttack(p),damage))continue;
            hits++;
            Vec3 center=m.position().add(0,m.getBbHeight()*.55,0);
            l.sendParticles(ParticleTypes.CRIT,center.x,center.y,center.z,marked?18:7,.34,.42,.34,.30);
            if(marked){
                spent=true;
                for(int i=0;i<18;i++){double a=2*Math.PI*i/18;dust(l,i%3==0?BONE:HOT,center.add(Math.cos(a)*.7,.15+Math.sin(a*2)*.4,Math.sin(a)*.7));}
            }
        }
        if(spent){h.marks=0;h.target=null;}
        overlay(p,spent?"Fetterbreaker  •  Prey severed":hits>0?"Fetterbreaker  •  "+hits+" struck":"Fetterbreaker  •  Miss");
        if(hits>0){
            l.playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.PLAYER_ATTACK_CRIT,SoundSource.PLAYERS,.95f,spent?.75f:.95f);
            if(spent)l.playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.IRON_GOLEM_ATTACK,SoundSource.PLAYERS,.65f,1.25f);
        }
    }
    private static void claw(ServerPlayer p,Hunt h,Cast c,int age){
        // Spatial blade-sweep: three diagonal claw ridges, varying radius/height.
        // Each age advances the angular front, behind it lies a short tapering scar.
        ServerLevel l=p.level();
        Vec3 center=c.strike!=null?c.strike:p.position();
        double f=(age-5)/8.0;
        for(int j=0;j<3;j++){
            for(int k=0;k<4;k++){
                double t=Math.max(0,Math.min(1,f-k*.072));
                double a=-1.03+t*2.06+(j-1)*.14;
                double r=1.3+Math.sin(Math.PI*t)*2.0+j*.28;
                double y=.52+j*.47+Math.sin(Math.PI*t)*.88+(t-.5)*1.15;
                Vec3 q=center.add(c.aim.scale(Math.cos(a)*r)).add(c.side.scale(Math.sin(a)*r)).add(0,y,0);
                dust(l,k==0?BONE:k==1?HOT:k==2?WINE:SMOKE,q);
                if(k==0&&age%2==0)l.sendParticles(ParticleTypes.CRIT,q.x,q.y,q.z,2,.06,.08,.06,.12);
            }
        }
    }
}
