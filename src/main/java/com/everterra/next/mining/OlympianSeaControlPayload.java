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

import java.util.BitSet;
import java.util.UUID;

/** Native ocean displacement event. The exact connected-water mask and steerable
 * heading synchronize the same analytic surface on server and client. */
public record OlympianSeaControlPayload(String dimension,UUID owner,Vec3 center,Vec3 heading,
        int radius,int charge,int age,int duration,boolean charged,boolean clear,byte[] wetMask)
        implements CustomPacketPayload {
    public static final Type<OlympianSeaControlPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,"olympian_sea_control_v1"));
    private static final StreamCodec<FriendlyByteBuf,OlympianSeaControlPayload> CODEC=new StreamCodec<>(){
        @Override public OlympianSeaControlPayload decode(FriendlyByteBuf b){
            return new OlympianSeaControlPayload(b.readUtf(128),b.readUUID(),read(b),read(b),b.readVarInt(),
                b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readByteArray(1024));
        }
        @Override public void encode(FriendlyByteBuf b,OlympianSeaControlPayload p){
            b.writeUtf(p.dimension(),128);b.writeUUID(p.owner());write(b,p.center());write(b,p.heading());
            b.writeVarInt(p.radius());b.writeVarInt(p.charge());b.writeVarInt(p.age());b.writeVarInt(p.duration());
            b.writeBoolean(p.charged());b.writeBoolean(p.clear());b.writeByteArray(p.wetMask());
        }
    };
    private static Vec3 read(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void write(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    public static void register(){PayloadTypeRegistry.clientboundPlay().register(TYPE,CODEC);}
    @Override public Type<OlympianSeaControlPayload> type(){return TYPE;}
    public boolean valid(){return dimension!=null&&owner!=null&&finite(center)&&finite(heading)&&radius>=1&&radius<=40&&
        charge>=0&&charge<=5&&age>=0&&age<=240&&duration>=1&&duration<=240&&wetMask!=null&&wetMask.length<=1024;}
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    public static void send(ServerLevel l,OlympianSeaControlPayload p){
        if(!p.valid())return;
        for(ServerPlayer viewer:l.players()){
            if((p.clear()||viewer.position().distanceToSqr(p.center())<128*128)&&ServerPlayNetworking.canSend(viewer,TYPE))
                ServerPlayNetworking.send(viewer,p);
        }
    }
    public boolean wet(BitSet bits,double x,double z){
        int dx=(int)Math.floor(x)-(int)Math.floor(center.x),dz=(int)Math.floor(z)-(int)Math.floor(center.z);
        if(Math.abs(dx)>radius||Math.abs(dz)>radius)return false;
        return bits.get((dz+radius)*(2*radius+1)+dx+radius);
    }
    /** Shared pure analytic height; used on both sides before local collision-aware shore code. */
    public static double height(double dx,double dz,Vec3 heading,int radius,int charge,boolean charged,double age,int duration,boolean ocean){
        double life=age/duration,r=Math.hypot(dx,dz);
        if(life<0||life>=1||r>radius)return 0;
        double envelope=Math.clamp(Math.min(age/10.0,(duration-age)/22.0),0,1)*Math.clamp((1-r/radius)*3.0,0,1);
        if(charged&&life>.28&&life<.83){
            double drop=(ocean?2.2+charge*.18:.65+charge*.09)*Math.pow(Math.max(0,1-r/radius),2);
            return (.5*Math.sin(r*.68-age*.22)-drop)*envelope;
        }
        double amp=charged?(ocean?2.8+charge*.16:1.2+.12*charge):(ocean?2.6:.73);
        double phase=(dx*heading.x+dz*heading.z)*(ocean?.29:.55)-age*.19;
        return amp*Math.sin(phase)*envelope;
    }
}
