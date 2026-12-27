package com.everterra.next.mining;

import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;

/** Server-authoritative visual-only bow events. Existing arrow gameplay remains native. */
public record Moonhunter98Payload(String dimension,int mode,int caster,int entity,Vec3 center,Vec3 direction,int marks,int duration) implements CustomPacketPayload {
    public static final Type<Moonhunter98Payload> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","moonhunter98_visual"));
    private static Vec3 read(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void write(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static final StreamCodec<FriendlyByteBuf,Moonhunter98Payload> CODEC=new StreamCodec<>(){
      public Moonhunter98Payload decode(FriendlyByteBuf b){return new Moonhunter98Payload(b.readUtf(128),b.readVarInt(),b.readVarInt(),b.readVarInt(),read(b),read(b),b.readVarInt(),b.readVarInt());}
      public void encode(FriendlyByteBuf b,Moonhunter98Payload p){b.writeUtf(p.dimension,128);b.writeVarInt(p.mode);b.writeVarInt(p.caster);b.writeVarInt(p.entity);write(b,p.center);write(b,p.direction);b.writeVarInt(p.marks);b.writeVarInt(p.duration);}
    };
    public static void register(){PayloadTypeRegistry.clientboundPlay().register(TYPE,CODEC);}
    public Type<Moonhunter98Payload> type(){return TYPE;}
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    public boolean valid(){return dimension!=null&&mode>=0&&mode<=3&&caster>=0&&entity>=0&&finite(center)&&finite(direction)&&direction.lengthSqr()<1.01&&marks>=0&&marks<=3&&duration>=1&&duration<=600;}
    public static void send(ServerLevel l,ServerPlayer p,int mode,int e,Vec3 c,Vec3 d,int marks,int ticks){
      var packet=new Moonhunter98Payload(l.dimension().identifier().toString(),mode,p.getId(),e,c,d.normalize(),marks,ticks);
      if(!packet.valid())return;
      for(var viewer:l.players()) if((viewer==p||viewer.position().distanceToSqr(c)<=80*80)&&ServerPlayNetworking.canSend(viewer,TYPE))ServerPlayNetworking.send(viewer,packet);
    }
}