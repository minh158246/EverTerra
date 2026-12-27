package com.everterra.next.mining;

import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;

/** S2C visual state only. No cast input, hit authority or client-supplied damage. */
public record Artemis98CrescentPayload(String dimension,int phase,int caster,int arrow,Vec3 center,Vec3 direction,int variant,boolean full,int ticks) implements CustomPacketPayload {
    public static final Type<Artemis98CrescentPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","artemis98_crescent_hunt"));
    private static Vec3 read(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void write(FriendlyByteBuf b,Vec3 p){b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);}
    private static final StreamCodec<FriendlyByteBuf,Artemis98CrescentPayload> CODEC=new StreamCodec<>(){
        public Artemis98CrescentPayload decode(FriendlyByteBuf b){return new Artemis98CrescentPayload(b.readUtf(128),b.readVarInt(),b.readVarInt(),b.readVarInt(),read(b),read(b),b.readVarInt(),b.readBoolean(),b.readVarInt());}
        public void encode(FriendlyByteBuf b,Artemis98CrescentPayload p){b.writeUtf(p.dimension,128);b.writeVarInt(p.phase);b.writeVarInt(p.caster);b.writeVarInt(p.arrow);write(b,p.center);write(b,p.direction);b.writeVarInt(p.variant);b.writeBoolean(p.full);b.writeVarInt(p.ticks);}
    };
    public static void register(){PayloadTypeRegistry.clientboundPlay().register(TYPE,CODEC);}
    public Type<Artemis98CrescentPayload> type(){return TYPE;}
    private static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    public boolean valid(){return dimension!=null&&phase>=0&&phase<=4&&caster>=0&&arrow>=0&&finite(center)&&finite(direction)&&direction.lengthSqr()<=1.01&&variant>=-2&&variant<=2&&ticks>=1&&ticks<=120;}
    public static void send(ServerLevel l,ServerPlayer p,int phase,int arrow,Vec3 c,Vec3 d,int variant,boolean full,int ticks){
        var ev=new Artemis98CrescentPayload(l.dimension().identifier().toString(),phase,p.getId(),arrow,c,d.normalize(),variant,full,ticks);
        if(!ev.valid())return;
        for(ServerPlayer v:l.players())if((v==p||v.position().distanceToSqr(c)<=96*96)&&ServerPlayNetworking.canSend(v,TYPE))ServerPlayNetworking.send(v,ev);
    }
}