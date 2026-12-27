package com.everterra.next.mining;

import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;

/** Read-only visual timeline. Server sends every individual flight and exact
 * collision, so no client-created target or phantom damage is possible. */
public record Artemis98MoonfallPayload(String dimension,int mode,int caster,int serial,int shot,boolean full,boolean compact,Vec3 start,Vec3 control,Vec3 end,int delay,int duration) implements CustomPacketPayload {
    public static final Type<Artemis98MoonfallPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","artemis_moonfall98_visual"));
    private static Vec3 readVec(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void writeVec(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static final StreamCodec<FriendlyByteBuf,Artemis98MoonfallPayload> CODEC=new StreamCodec<>(){
        public Artemis98MoonfallPayload decode(FriendlyByteBuf b){return new Artemis98MoonfallPayload(b.readUtf(128),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readBoolean(),readVec(b),readVec(b),readVec(b),b.readVarInt(),b.readVarInt());}
        public void encode(FriendlyByteBuf b,Artemis98MoonfallPayload p){b.writeUtf(p.dimension,128);b.writeVarInt(p.mode);b.writeVarInt(p.caster);b.writeVarInt(p.serial);b.writeVarInt(p.shot);b.writeBoolean(p.full);b.writeBoolean(p.compact);writeVec(b,p.start);writeVec(b,p.control);writeVec(b,p.end);b.writeVarInt(p.delay);b.writeVarInt(p.duration);}
    };
    public static void register(){PayloadTypeRegistry.clientboundPlay().register(TYPE,CODEC);}
    public Type<Artemis98MoonfallPayload> type(){return TYPE;}
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z)&&Math.abs(v.x)<3e7&&Math.abs(v.y)<3e7&&Math.abs(v.z)<3e7;}
    public boolean valid(){return dimension!=null&&mode>=0&&mode<=6&&caster>=0&&serial>=0&&shot>=0&&shot<=32&&finite(start)&&finite(control)&&finite(end)&&start.distanceToSqr(control)<128*128&&start.distanceToSqr(end)<128*128&&delay>=0&&delay<=12&&duration>=1&&duration<=160;}
    public static void send(ServerLevel l,ServerPlayer p,int mode,int serial,int shot,boolean full,boolean compact,Vec3 a,Vec3 b,Vec3 c,int delay,int ticks){
        var packet=new Artemis98MoonfallPayload(l.dimension().identifier().toString(),mode,p.getId(),serial,shot,full,compact,a,b,c,delay,ticks);
        if(!packet.valid())return;
        for(var viewer:l.players())if((viewer==p||Math.min(viewer.position().distanceToSqr(a),viewer.position().distanceToSqr(c))<=96*96)&&ServerPlayNetworking.canSend(viewer,TYPE))ServerPlayNetworking.send(viewer,packet);
    }
    public static Vec3 path(Vec3 a,Vec3 b,Vec3 c,double t){double s=1-t;return a.scale(s*s).add(b.scale(2*t*s)).add(c.scale(t*t));}
}