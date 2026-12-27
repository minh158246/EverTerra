package com.everterra.next.mining;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.core.particles.ParticleTypes;
import java.util.*;

/** Composition of four independently equipped passive modules. No additional input. */
public final class OlympianArmor98System {
    private static final Identifier SPEED=id("olympian98_set_speed"),ATTACK=id("olympian98_set_attack");
    private static final Map<ServerPlayer,Ascension> ASC=new WeakHashMap<>();
    private record Ascension(long until,long ready){}
    private static Identifier id(String s){return Identifier.fromNamespaceAndPath("everterra_next",s);}
    private OlympianArmor98System(){}
    public static int flags(ServerPlayer p){
        if(!p.isAlive()||p.isSpectator())return 0;
        return (p.getItemBySlot(EquipmentSlot.HEAD).is(OlympianArmor96.OWLCREST_HELM)?1:0)
             | (p.getItemBySlot(EquipmentSlot.CHEST).is(OlympianArmor96.WARBORN_PLATE)?2:0)
             | (p.getItemBySlot(EquipmentSlot.LEGS).is(OlympianArmor96.DIVINE_FORGED_GREAVES)?4:0)
             | (p.getItemBySlot(EquipmentSlot.FEET).is(OlympianArmor96.TALARIA)?8:0);
    }
    public static int pieces(ServerPlayer p){return Integer.bitCount(flags(p));}
    private static void modifier(AttributeInstance a,Identifier id,boolean active){
        if(a==null)return;
        var old=a.getModifier(id);
        if(!active){if(old!=null)a.removeModifier(id);return;}
        if(old==null)a.addTransientModifier(new AttributeModifier(id,.05,AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }
    public static float incoming(ServerPlayer p,DamageSource source,float amount){
        if(!(amount>0)||!p.isAlive()||p.isSpectator()||source.is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD)||source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)||source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))return amount;
        double f=OlympianArmor98AthenaAres.incomingFactor(p,source,amount)*OlympianArmor98ForgeHermes.incomingFactor(p,source,amount);
        if(pieces(p)>=2)f*=.95;
        return (float)(amount*Math.clamp(f,.40,1));
    }
    public static float outgoing(ServerPlayer p,LivingEntity target,DamageSource source,float amount){
        if(!(amount>0)||p==target||!OlympianAbilities.valid(p,target))return amount;
        double f=OlympianArmor98AthenaAres.outgoingFactor(p,target,source,amount)*OlympianArmor98ForgeHermes.outgoingFactor(p,target,source,amount);
        return (float)(amount*Math.clamp(f,.25,2));
    }
    public static boolean ascended(ServerPlayer p){var a=ASC.get(p);return pieces(p)==4&&a!=null&&p.level().getGameTime()<a.until;}
    public static void register(){
        OlympianArmor98AthenaAres.register();OlympianArmor98ForgeHermes.register();
        PayloadTypeRegistry.clientboundPlay().register(Status.TYPE,Status.CODEC);
        ServerTickEvents.END_LEVEL_TICK.register(l->{
            long now=l.getGameTime();
            for(ServerPlayer p:l.players()){
                int flags=flags(p),pieces=Integer.bitCount(flags);
                modifier(p.getAttribute(Attributes.MOVEMENT_SPEED),SPEED,pieces>=3);
                modifier(p.getAttribute(Attributes.ATTACK_SPEED),ATTACK,pieces>=3);
                int a=OlympianArmor98AthenaAres.adaptation(p),w=OlympianArmor98AthenaAres.fury(p),h=OlympianArmor98ForgeHermes.heat(p),m=OlympianArmor98ForgeHermes.momentum(p);
                int full=(a>=5?1:0)+(w>=10?1:0)+(h>=5?1:0)+(m>=100?1:0);
                var old=ASC.getOrDefault(p,new Ascension(0,0));
                if(pieces==4&&full>=3&&now>=old.ready){old=new Ascension(now+160,now+600);ASC.put(p,old);l.sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+1,p.getZ(),10,.5,.5,.5,.035);}
                if(pieces!=4&&old.until>0)ASC.put(p,new Ascension(0,old.ready));
                if(now%5==0&&flags!=0){
                    var msg=new Status(p.getId(),flags,a,w,h,m,ascended(p),OlympianArmor98ForgeHermes.isTalariaFlying(p));
                    for(var viewer:l.players())if((viewer==p||viewer.distanceToSqr(p)<=64*64)&&ServerPlayNetworking.canSend(viewer,Status.TYPE))ServerPlayNetworking.send(viewer,msg);
                }
            }
        });
    }
    public record Status(int entity,int flags,int athena,int ares,int heat,int momentum,boolean ascended,boolean skywalking) implements CustomPacketPayload{
        public static final Type<Status> TYPE=new Type<>(id("armor98_status"));
        public static final StreamCodec<FriendlyByteBuf,Status> CODEC=new StreamCodec<>(){
            public Status decode(FriendlyByteBuf b){return new Status(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readBoolean());}
            public void encode(FriendlyByteBuf b,Status s){b.writeVarInt(s.entity);b.writeVarInt(s.flags);b.writeVarInt(s.athena);b.writeVarInt(s.ares);b.writeVarInt(s.heat);b.writeVarInt(s.momentum);b.writeBoolean(s.ascended);b.writeBoolean(s.skywalking);}
        };
        public Type<Status> type(){return TYPE;}
        public boolean valid(){return entity>=0&&flags>=0&&flags<=15&&athena>=0&&athena<=5&&ares>=0&&ares<=10&&heat>=0&&heat<=5&&momentum>=0&&momentum<=100;}
    }
}