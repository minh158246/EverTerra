package com.everterra.next.mining;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;

/** Authoritative visual-only sequence: draw, actual launch, or abort. */
public record Artemis100PursuitPayload(String dimension,int caster,int phase,int shot,int ticks,boolean right,boolean full,Vec3 muzzle,Vec3 direction) implements CustomPacketPayload{
    public static final Type<Artemis100PursuitPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","artemis100_pursuit_sequence"));
    private static Vec3 read(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void write(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static final StreamCodec<FriendlyByteBuf,Artemis100PursuitPayload> CODEC=new StreamCodec<>(){
        public Artemis100PursuitPayload decode(FriendlyByteBuf b){return new Artemis100PursuitPayload(b.readUtf(128),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readBoolean(),read(b),read(b));}
        public void encode(FriendlyByteBuf b,Artemis100PursuitPayload v){b.writeUtf(v.dimension,128);b.writeVarInt(v.caster);b.writeVarInt(v.phase);b.writeVarInt(v.shot);b.writeVarInt(v.ticks);b.writeBoolean(v.right);b.writeBoolean(v.full);write(b,v.muzzle);write(b,v.direction);}
    };
    public Type<Artemis100PursuitPayload> type(){return TYPE;}
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    public boolean valid(){return caster>=0&&phase>=0&&phase<=2&&shot>=0&&shot<7&&ticks>0&&ticks<=16&&finite(muzzle)&&finite(direction)&&direction.lengthSqr()<=1.01;}
    public static void register(){PayloadTypeRegistry.clientboundPlay().register(TYPE,CODEC);}
    public static void send(ServerLevel l,ServerPlayer p,int phase,int shot,int ticks,boolean full,Vec3 muzzle,Vec3 dir){
        var a=new Artemis100PursuitPayload(l.dimension().identifier().toString(),p.getId(),phase,shot,ticks,p.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT,full,muzzle,dir.normalize());
        if(!a.valid())return;
        for(ServerPlayer viewer:l.players())if((viewer==p||viewer.distanceToSqr(p)<64*64)&&ServerPlayNetworking.canSend(viewer,TYPE))ServerPlayNetworking.send(viewer,a);
    }
}
