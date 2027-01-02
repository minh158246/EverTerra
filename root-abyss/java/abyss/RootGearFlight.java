package abyss;
import java.util.*;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Corpsewing grants native free-flight controls only when a usable actual wing
 * is equipped. The entitlement is tracked persistently; never change game mode
 * or revoke an unrelated mod's existing flight grant. Inspired by flight state
 * and exhaustion handling in Fantastic Wings/Icarus, original implementation. */
public final class RootGearFlight {
    static final float FLIGHT_SPEED=.075f,SPRINT_SPEED=.105f,BOOST_SPEED=.145f;
    static final int MIN_FOOD=6;
    static final AttachmentType<Boolean> LEASE=AttachmentRegistry.createPersistent(RootAbyss.id("corpsewing_flight_lease"),Codec.BOOL);
    static final AttachmentType<Float> BEFORE_SPEED=AttachmentRegistry.createPersistent(RootAbyss.id("corpsewing_previous_fly_speed"),Codec.FLOAT);
    static final AttachmentType<Float> LAST_SPEED=AttachmentRegistry.createPersistent(RootAbyss.id("corpsewing_last_speed"),Codec.FLOAT);
    static final Map<ServerPlayer,Motion> MOTION=new WeakHashMap<>();
    static class Motion {boolean mode;int flags,flightTicks,liftUntil,boostUntil,nextBoost,lastKey=-100;}
    public record Status(int entity,int flags) implements CustomPacketPayload {
        public static final Type<Status> TYPE=new Type<>(RootAbyss.id("corpsewing_flight"));
        public static final StreamCodec<FriendlyByteBuf,Status> CODEC=new StreamCodec<>(){
            public Status decode(FriendlyByteBuf b){return new Status(b.readVarInt(),b.readUnsignedByte());}
            public void encode(FriendlyByteBuf b,Status p){b.writeVarInt(p.entity).writeByte(p.flags);}
        };
        public Type<Status> type(){return TYPE;}
    }
    public record Activate() implements CustomPacketPayload{
        public static final Type<Activate> TYPE=new Type<>(RootAbyss.id("corpsewing_activate"));
        public static final StreamCodec<FriendlyByteBuf,Activate> CODEC=new StreamCodec<>(){
            public Activate decode(FriendlyByteBuf b){return new Activate();}
            public void encode(FriendlyByteBuf b,Activate p){}
        };
        public Type<Activate> type(){return TYPE;}
    }
    static boolean speedLease(ServerPlayer p){return p.getAttachedOrElse(BEFORE_SPEED,-1f)>=0;}
    static void setSpeed(ServerPlayer p,float value){
        var a=p.getAbilities();
        if(!speedLease(p))p.setAttached(BEFORE_SPEED,a.getFlyingSpeed());
        if(Math.abs(a.getFlyingSpeed()-value)<.001f)return;
        a.setFlyingSpeed(value);p.setAttached(LAST_SPEED,value);p.onUpdateAbilities();
    }
    static void restoreSpeed(ServerPlayer p){
        if(!speedLease(p))return;
        var a=p.getAbilities();float old=p.getAttachedOrElse(BEFORE_SPEED,.05f);
        float last=p.getAttachedOrElse(LAST_SPEED,FLIGHT_SPEED);
        p.removeAttached(BEFORE_SPEED);p.removeAttached(LAST_SPEED);
        if(Math.abs(a.getFlyingSpeed()-last)<.001f)a.setFlyingSpeed(old);
    }
    static void activate(ServerPlayer p){
        var wing=RootGear.wingStack(p);
        if(!eligible(p,wing))return;
        var state=RootGear.state(p);if(state.dive)return;
        var s=MOTION.computeIfAbsent(p,k->new Motion());
        if(p.tickCount-s.lastKey<6)return;s.lastKey=p.tickCount;
        var a=p.getAbilities();
        if(!s.mode){
            // Alt from ground or midair enters a real directional flight mode.
            // Native flight permission is merely the collision/network lease, not the controls.
            s.mode=true;s.liftUntil=p.tickCount+(p.onGround()?14:4);s.boostUntil=0;
            if(!a.mayfly){p.setAttached(LEASE,true);a.mayfly=true;}
            setSpeed(p,FLIGHT_SPEED);
            if(p.isFallFlying())p.stopFallFlying();
            a.flying=true;p.onUpdateAbilities();p.resetFallDistance();
            if(p.onGround()){
                p.jumpFromGround();var v=p.getDeltaMovement();
                p.setDeltaMovement(v.x,Math.max(.58,v.y),v.z);p.syncVelocity=true;
            }
            RootGear.say(p,"Corpsewing: Takeoff");
            p.level().playSound(null,p.getX(),p.getY(),p.getZ(),RootAbyss.SOUNDS.get("wing_flap"),SoundSource.PLAYERS,.48f,1.12f);
        }else if(p.tickCount>=s.nextBoost){
            s.boostUntil=p.tickCount+45;s.nextBoost=p.tickCount+70;
            var look=p.getLookAngle();var v=p.getDeltaMovement();
            var impulse=new net.minecraft.world.phys.Vec3(look.x*.45,Math.clamp(look.y*.30,-.20,.30),look.z*.45);
            p.setDeltaMovement(v.add(impulse));p.syncVelocity=true;
            p.causeFoodExhaustion(.55f);RootGear.damageWing(p,wing,1);
            RootGear.say(p,"Corpsewing: Abyssal Surge");
            p.level().playSound(null,p.getX(),p.getY(),p.getZ(),RootAbyss.SOUNDS.get("wing_flap"),SoundSource.PLAYERS,.68f,.85f);
            p.level().sendParticles(RootGear.ASH,p.getX(),p.getY()+.75,p.getZ(),12,.9,.2,.9,.08);
        }
        sync(p,wing,state.dive);
    }
    static boolean owns(ServerPlayer p){return p.getAttachedOrElse(LEASE,false);}
    static boolean usable(ItemStack st){return !st.isEmpty()&&st.is(RootGear.WINGS)&&st.getDamageValue()<st.getMaxDamage()-1;}
    static boolean eligible(ServerPlayer p,ItemStack st){
        return usable(st)&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!p.isPassenger()&&!p.isSleeping()&&!p.isInWater()&&p.getFoodData().getFoodLevel()>=MIN_FOOD;
    }
    static void register(){
        PayloadTypeRegistry.clientboundPlay().register(Status.TYPE,Status.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Activate.TYPE,Activate.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Activate.TYPE,(msg,ctx)->activate(ctx.player()));
        ServerPlayerEvents.JOIN.register(p->release(p,true));
        ServerPlayerEvents.LEAVE.register(p->{release(p,false);MOTION.remove(p);});
        ServerPlayerEvents.COPY_FROM.register((old,p,alive)->{
            if(owns(old))p.setAttached(LEASE,true);if(speedLease(old)){p.setAttached(BEFORE_SPEED,old.getAttachedOrElse(BEFORE_SPEED,.05f));p.setAttached(LAST_SPEED,old.getAttachedOrElse(LAST_SPEED,FLIGHT_SPEED));}
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((old,p,alive)->release(p,true));
    }
    static void release(ServerPlayer p,boolean sync){
        boolean own=owns(p),speed=speedLease(p);
        if(!own&&!speed)return;
        var a=p.getAbilities();restoreSpeed(p);p.removeAttached(LEASE);
        if(own&&!p.isCreative()&&!p.isSpectator()){
            a.mayfly=false;a.flying=false;p.resetFallDistance();
        }
        if(sync)p.onUpdateAbilities();
    }
    static void finish(ServerPlayer p,Motion s,boolean landed){
        s.mode=false;s.liftUntil=0;s.boostUntil=0;
        if(landed&&p.getAbilities().flying&&!p.isCreative()&&!p.isSpectator()){
            p.getAbilities().flying=false;p.onUpdateAbilities();
        }
        release(p,true);
    }
    static boolean powered(ServerPlayer p,ItemStack wing){
        var s=MOTION.get(p);
        return s!=null&&s.mode&&eligible(p,wing)&&p.getAbilities().flying;
    }
    static void stopForDive(ServerPlayer p){
        var s=MOTION.get(p);
        if(s!=null&&s.mode)finish(p,s,true);
    }
    static void tick(ServerPlayer p,ItemStack wing,boolean diving){
        var s=MOTION.computeIfAbsent(p,k->new Motion());
        if(!s.mode){if(owns(p)||speedLease(p))release(p,true);return;}
        var a=p.getAbilities();
        if(!eligible(p,wing)){
            boolean tired=usable(wing)&&p.getFoodData().getFoodLevel()<MIN_FOOD&&!p.onGround()&&p.isAlive();
            finish(p,s,tired);
            if(tired){
                RootGear.say(p,"Corpsewing: too exhausted to flap. Glide or land.");
                if(p.getItemBySlot(EquipmentSlot.CHEST).is(RootGear.WINGS))p.tryToStartFallFlying();
                else p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,100,0,false,false));
            }
            return;
        }
        if(diving){finish(p,s,true);return;}
        // A different owner (e.g. Hermes) may release flight mid-session; the
        // wing acquires the entitlement only if vanilla permission disappeared.
        if(!a.mayfly){p.setAttached(LEASE,true);a.mayfly=true;a.flying=true;p.onUpdateAbilities();}
        if(p.tickCount>s.liftUntil&&(p.onGround()||!a.flying)){
            finish(p,s,p.onGround());return;
        }
        if(!a.flying){a.flying=true;p.onUpdateAbilities();}
        if(p.isFallFlying())p.stopFallFlying();
        p.resetFallDistance();
        s.flightTicks++;
        boolean boost=p.tickCount<s.boostUntil,sprint=p.getLastClientInput().sprint();
        float target=boost?BOOST_SPEED:sprint?SPRINT_SPEED:FLIGHT_SPEED;
        float speed=a.getFlyingSpeed();setSpeed(p,speed+Math.clamp(target-speed,-.012f,.012f));
        if(s.flightTicks%20==0)p.causeFoodExhaustion(sprint?.33f:.24f);
        if(s.flightTicks%100==0)RootGear.damageWing(p,wing,1);
        if(s.flightTicks%26==0&&(p.getXRot()<-10||boost)){
            p.level().playSound(null,p.getX(),p.getY(),p.getZ(),RootAbyss.SOUNDS.get("wing_flap"),SoundSource.PLAYERS,.23f,1.22f);
            var at=p.position();p.level().sendParticles(RootGear.SAP,at.x,at.y+.75,at.z,5,.75,.20,.75,.035);
        }
    }
    static void sync(ServerPlayer p,ItemStack wing,boolean diving){
        var s=MOTION.computeIfAbsent(p,k->new Motion());
        boolean flying=powered(p,wing)&&!diving,boost=flying&&p.tickCount<s.boostUntil,sprint=flying&&p.getLastClientInput().sprint(),lift=flying&&p.tickCount<s.liftUntil;boolean cruise=flying&&!lift;
        int flags=(flying?1:0)|(diving?2:0)|(!wing.isEmpty()&&!p.getItemBySlot(EquipmentSlot.CHEST).is(RootGear.WINGS)?4:0)|(cruise?8:0)|(boost?16:0)|(lift?32:0)|(sprint?64:0);
        if(flags==s.flags&&(flags==0||p.tickCount%10!=0))return;
        s.flags=flags;
        var msg=new Status(p.getId(),flags);
        for(var v:p.level().players())if((v==p||v.distanceToSqr(p)<=64*64)&&ServerPlayNetworking.canSend(v,Status.TYPE))ServerPlayNetworking.send(v,msg);
    }
}




