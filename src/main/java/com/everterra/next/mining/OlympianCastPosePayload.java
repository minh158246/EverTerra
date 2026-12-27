package com.everterra.next.mining;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** A small authoritative cast-start packet. Player animations use the server's phases. */
public record OlympianCastPosePayload(int entity,int kind,int mode,int duration,int release) implements CustomPacketPayload {
    public static final Type<OlympianCastPosePayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","divine_cast_pose"));
    public static final StreamCodec<FriendlyByteBuf,OlympianCastPosePayload> CODEC=new StreamCodec<>(){
        public OlympianCastPosePayload decode(FriendlyByteBuf b){return new OlympianCastPosePayload(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt());}
        public void encode(FriendlyByteBuf b,OlympianCastPosePayload p){b.writeVarInt(p.entity);b.writeVarInt(p.kind);b.writeVarInt(p.mode);b.writeVarInt(p.duration);b.writeVarInt(p.release);}
    };
    public Type<OlympianCastPosePayload> type(){return TYPE;}
    public static void register(){PayloadTypeRegistry.clientboundPlay().register(TYPE,CODEC);}
    public boolean valid(){return kind>=0&&kind<=4&&mode>=0&&(kind==0?mode<10:kind==1?mode<=12:kind==2||kind==4?mode<=4:mode<=3)&&duration>=8&&duration<=260&&release>=1&&release<duration;}
    public static void send(ServerPlayer p,int kind,int mode,int duration,int release){
        var msg=new OlympianCastPosePayload(p.getId(),kind,mode,duration,release);if(!msg.valid())return;
        for(ServerPlayer v:p.level().players())if(v.position().distanceToSqr(p.position())<100*100&&ServerPlayNetworking.canSend(v,TYPE))ServerPlayNetworking.send(v,msg);
    }
}
