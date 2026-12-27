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

/** Server-authoritative visual event: bounded lifetime, origin and direction. No client input. */
public record OlympianSpellVisualPayload(String dimension, int kind, int style, Vec3 center, Vec3 direction,
                                         float radius, int duration, int caster) implements CustomPacketPayload {
    public static final Type<OlympianSpellVisualPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "olympian_spell_visual_v1"));
    private static final StreamCodec<FriendlyByteBuf, OlympianSpellVisualPayload> CODEC =
            new StreamCodec<>() {
                @Override public OlympianSpellVisualPayload decode(FriendlyByteBuf b) {
                    return new OlympianSpellVisualPayload(b.readUtf(128), b.readVarInt(), b.readVarInt(),
                            readVec(b), readVec(b), b.readFloat(), b.readVarInt(),b.readVarInt());
                }
                @Override public void encode(FriendlyByteBuf b, OlympianSpellVisualPayload p) {
                    b.writeUtf(p.dimension(),128); b.writeVarInt(p.kind()); b.writeVarInt(p.style());
                    writeVec(b,p.center()); writeVec(b,p.direction()); b.writeFloat(p.radius()); b.writeVarInt(p.duration());b.writeVarInt(p.caster());
                }
            };
    public OlympianSpellVisualPayload(String dimension,int kind,int style,Vec3 center,Vec3 direction,float radius,int duration){this(dimension,kind,style,center,direction,radius,duration,-1);}
    private static Vec3 readVec(FriendlyByteBuf b) { return new Vec3(b.readDouble(), b.readDouble(), b.readDouble()); }
    private static void writeVec(FriendlyByteBuf b, Vec3 v) { b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z); }
    private static boolean finite(Vec3 v) {return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    public boolean valid() {
        return dimension!=null && dimension.length()<=128 && kind>=0 && kind<5 && style>=0 && (style<36||(kind==0||kind==2||kind==4)&&style>=40&&style<60||kind==1&&style>=60&&style<96||(kind<2||kind==2||kind==4)&&style==96)
                && finite(center) && finite(direction) && Float.isFinite(radius) && radius>=.25f
                && radius<=((style>=12?80f:(style==2||style>=7)?40f:style>=4?4f:16f)) && duration>=1 && duration<=260;
    }
    public static void register() {PayloadTypeRegistry.clientboundPlay().register(TYPE,CODEC);}
    @Override public Type<OlympianSpellVisualPayload> type() {return TYPE;}
    public static void send(ServerLevel level, ServerPlayer caster, int kind, int style, Vec3 center,
                            Vec3 direction, float radius, int duration) {
        if(!finite(center)||!finite(direction)||!Float.isFinite(radius)||kind<0||kind>=5||style<0||style>96||style>=36&&!((kind==0||kind==2||kind==4)&&style>=40&&style<60||kind==1&&style>=60&&style<96||(kind<2||kind==2||kind==4)&&style==96))return;
        Vec3 dir=direction.lengthSqr()>.00001?direction.normalize():new Vec3(0,0,1);
        var packet=new OlympianSpellVisualPayload(level.dimension().identifier().toString(),kind,style,center,
                dir,Math.clamp(radius,.25f,(style>=12?80f:(style==2||style>=7)?40f:style>=4?4f:16f)),Math.clamp(duration,1,260),caster.getId());
        for(ServerPlayer player:level.players()) {
            if((player==caster||player.position().distanceToSqr(center)<=96*96)
                    &&ServerPlayNetworking.canSend(player,TYPE))ServerPlayNetworking.send(player,packet);
        }
    }
}
