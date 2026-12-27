package com.everterra.next.mining;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;

/** Bounded one-way utility spell visuals. Not an input or effect authority. */
public record OlympianActive96Payload(String dimension,int style,Vec3 center,float radius,int duration,int caster) implements CustomPacketPayload {
    public static final Type<OlympianActive96Payload> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","active96_visual"));
    private static final StreamCodec<FriendlyByteBuf,OlympianActive96Payload> CODEC=new StreamCodec<>(){
        public OlympianActive96Payload decode(FriendlyByteBuf b){return new OlympianActive96Payload(b.readUtf(128),b.readVarInt(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readFloat(),b.readVarInt(),b.readVarInt());}
        public void encode(FriendlyByteBuf b,OlympianActive96Payload p){b.writeUtf(p.dimension,128);b.writeVarInt(p.style);b.writeDouble(p.center.x);b.writeDouble(p.center.y);b.writeDouble(p.center.z);b.writeFloat(p.radius);b.writeVarInt(p.duration);b.writeVarInt(p.caster);}
    };
    public static void register(){PayloadTypeRegistry.clientboundPlay().register(TYPE,CODEC);}
    public Type<OlympianActive96Payload> type(){return TYPE;}
    public boolean valid(){return dimension!=null&&style>=0&&style<=9&&Double.isFinite(center.x)&&Double.isFinite(center.y)&&Double.isFinite(center.z)&&Float.isFinite(radius)&&radius>=.25&&radius<=12&&duration>=1&&duration<=300;}
    public static void send(ServerLevel l,ServerPlayer p,int style,Vec3 c,float r,int ticks){
        var packet=new OlympianActive96Payload(l.dimension().identifier().toString(),style,c,r,ticks,p.getId());if(!packet.valid())return;
        for(var viewer:l.players())if((viewer==p||viewer.position().distanceToSqr(c)<=64*64)&&ServerPlayNetworking.canSend(viewer,TYPE))ServerPlayNetworking.send(viewer,packet);
    }
}
