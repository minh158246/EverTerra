package com.everterra.next.mining;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Separate bounded server-to-client spirit effect events; never handles client commands. */
public record PenglaiSpiritPayload(String dimension,int kind,int owner,Vec3 center,Vec3 bearing,int island,int duration) implements CustomPacketPayload {
    public static final Type<PenglaiSpiritPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,"penglai_spirit_v1"));
    public static final int PEARL=0, ELIXIR=1, ALTAR=2;
    private static final StreamCodec<FriendlyByteBuf,PenglaiSpiritPayload> CODEC=new StreamCodec<>(){
        public PenglaiSpiritPayload decode(FriendlyByteBuf b){return new PenglaiSpiritPayload(b.readUtf(128),b.readVarInt(),b.readVarInt(),read(b),read(b),b.readVarInt(),b.readVarInt());}
        public void encode(FriendlyByteBuf b,PenglaiSpiritPayload p){b.writeUtf(p.dimension,128);b.writeVarInt(p.kind);b.writeVarInt(p.owner);write(b,p.center);write(b,p.bearing);b.writeVarInt(p.island);b.writeVarInt(p.duration);}
    };
    private static Vec3 read(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void write(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    public boolean valid(){return dimension!=null&&dimension.length()<=128&&kind>=PEARL&&kind<=ALTAR&&
         (kind==ALTAR?owner==-1:owner>=0)&&finite(center)&&Math.abs(center.x)<=3.1e7&&Math.abs(center.z)<=3.1e7&&Math.abs(center.y)<=2.1e7&&
         finite(bearing)&&bearing.lengthSqr()<=1.01&&island>=0&&island<=2&&duration>=1&&duration<=240;}
    public static void register(){PayloadTypeRegistry.clientboundPlay().register(TYPE,CODEC);}
    public Type<PenglaiSpiritPayload> type(){return TYPE;}
    public static void send(ServerLevel l,ServerPlayer caster,int kind,Vec3 center,Vec3 bearing,int island,int duration){
        if(!finite(center)||!finite(bearing))return;
        var p=new PenglaiSpiritPayload(l.dimension().identifier().toString(),kind,kind==ALTAR?-1:caster.getId(),center,bearing.normalize(),island,duration);
        if(!p.valid())return;
        com.everterra.next.worldgen.WorldSounds.spirit(l,kind,center);
        for(ServerPlayer viewer:l.players())if((viewer==caster||viewer.position().distanceToSqr(center)<48*48)&&ServerPlayNetworking.canSend(viewer,TYPE))ServerPlayNetworking.send(viewer,p);
    }
}
