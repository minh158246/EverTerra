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

/** Server-owned visual descriptions only: no client requests and no damage in rendering. */
public record KunlunRelicVisualPayload(String dimension,int kind,int entityId,Vec3 center,Vec3 direction,
                                      float radius,int layers,int variant,int duration) implements CustomPacketPayload {
    public static final int DECREE_AIM=0, DECREE_HIT=1, STORM_MARK=2, THUNDER_ABSORB=3,
            THUNDER_BURST=4, FROST_CHARGE=5, FROST_WARD=6, FROST_AURA=7,
            ORE_ARC=8, DECREE_CAST=9, MARK_CLEAR=10;
    public static final int NATURAL=1, ARCANE=2, MIXED=3;
    public static final Type<KunlunRelicVisualPayload> TYPE=
            new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,"kunlun_relic_visual_v1"));
    private static final StreamCodec<FriendlyByteBuf,KunlunRelicVisualPayload> CODEC=new StreamCodec<>(){
        @Override public KunlunRelicVisualPayload decode(FriendlyByteBuf b){
            return new KunlunRelicVisualPayload(b.readUtf(128),b.readVarInt(),b.readVarInt(),read(b),read(b),
                    b.readFloat(),b.readVarInt(),b.readVarInt(),b.readVarInt());
        }
        @Override public void encode(FriendlyByteBuf b,KunlunRelicVisualPayload p){
            b.writeUtf(p.dimension(),128);b.writeVarInt(p.kind());b.writeVarInt(p.entityId());
            write(b,p.center());write(b,p.direction());b.writeFloat(p.radius());b.writeVarInt(p.layers());
            b.writeVarInt(p.variant());b.writeVarInt(p.duration());
        }
    };
    private static Vec3 read(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void write(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    public boolean valid(){
        return dimension!=null&&dimension.length()<=128&&kind>=0&&kind<=MARK_CLEAR&&entityId>=-1
                &&finite(center)&&finite(direction)&&direction.lengthSqr()<=1.01&&Float.isFinite(radius)
                &&radius>=.1f&&radius<=28f&&layers>=0&&layers<=10&&variant>=0&&variant<=3
                &&duration>=1&&duration<=120;
    }
    public static void register(){PayloadTypeRegistry.clientboundPlay().register(TYPE,CODEC);}
    @Override public Type<KunlunRelicVisualPayload> type(){return TYPE;}
    /** Radius is either the bounded effect size or the length of a directed arc. */
    public static void send(ServerLevel level,int kind,int entityId,Vec3 center,Vec3 direction,
                            float radius,int layers,int variant,int duration){
        if(!finite(center)||!finite(direction)||!Float.isFinite(radius))return;
        Vec3 d=direction.lengthSqr()>.0001?direction.normalize():new Vec3(0,0,1);
        var packet=new KunlunRelicVisualPayload(level.dimension().identifier().toString(),kind,entityId,center,d,
                Math.clamp(radius,.1f,28f),Math.clamp(layers,0,10),Math.clamp(variant,0,3),Math.clamp(duration,1,120));
        if(!packet.valid())return;
        com.everterra.next.worldgen.WorldSounds.relic(level,kind,center,layers,variant);
        for(ServerPlayer p:level.players()){
            if(p.position().distanceToSqr(center)<=80*80&&ServerPlayNetworking.canSend(p,TYPE))
                ServerPlayNetworking.send(p,packet);
        }
    }
}

