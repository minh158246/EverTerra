package com.everterra.next.mining;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import java.util.*;
import java.util.function.BiPredicate;

/** Independent server input, cooldown and Full Moon transaction. */
public final class Artemis98Skills {
    private static final Map<ServerPlayer,long[]> READY=new WeakHashMap<>();
    private static final int[] SECONDS={7,16,60};
    @SuppressWarnings("unchecked")
    private static final BiPredicate<ServerPlayer,Boolean>[] SKILLS=new BiPredicate[3];
    private Artemis98Skills(){}
    public static void bind(int i,BiPredicate<ServerPlayer,Boolean> action){SKILLS[i]=action;}
    public static int cooldown(ServerPlayer p,int mode){
        long[] a=READY.get(p);return a==null?0:(int)Math.clamp(a[mode]-p.level().getGameTime(),0,3600);
    }
    public static boolean cast(ServerPlayer p,int mode){
        if(Artemis112Syzygy.active(p)||Artemis110LunarSkill.active(p)||mode<0||mode>2||!p.isAlive()||p.isSpectator()||p.isUsingItem()||!p.getMainHandItem().is(Moonhunter96.BOW)||SKILLS[mode]==null||cooldown(p,mode)>0)return false;
        boolean full=Artemis98Passive.full(p);
        if(!SKILLS[mode].test(p,full))return false;
        if(full)Artemis98Passive.consume(p);
        long[] a=READY.computeIfAbsent(p,k->new long[3]);a[mode]=p.level().getGameTime()+20L*SECONDS[mode];
        p.sendOverlayMessage(Component.literal((full?"Full Moon · ":"")+new String[]{"Crescent Hunt","Lunar Pursuit","Moonfall: The Final Hunt"}[mode]).withStyle(ChatFormatting.AQUA));
        return true;
    }
    public static void register(){
        PayloadTypeRegistry.serverboundPlay().register(Input.TYPE,Input.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Meter.TYPE,Meter.CODEC);
        Artemis110LunarSkill.register();Artemis112Syzygy.register();
        ServerPlayNetworking.registerGlobalReceiver(Input.TYPE,(m,ctx)->{switch(m.mode()){case 3 -> Artemis110LunarSkill.press(ctx.player());case 4 -> Artemis110LunarSkill.release(ctx.player());case 5 -> Artemis110LunarSkill.cancel(ctx.player());case 6 -> Artemis112Syzygy.cast(ctx.player());default -> cast(ctx.player(),m.mode());}});
        ServerTickEvents.END_LEVEL_TICK.register(l->{
            if(l.getGameTime()%5!=0)return;
            for(var p:l.players()){
                int focus=Artemis98Passive.focus(p),mark=Artemis98Passive.markCount(p),z=cooldown(p,0),x=cooldown(p,1),r=cooldown(p,2);
                if(!p.getMainHandItem().is(Moonhunter96.BOW)&&!p.getOffhandItem().is(Moonhunter96.BOW)&&focus==0&&mark==0&&z+x+r==0)continue;
                var msg=new Meter(p.getId(),focus,Artemis98Passive.phase(p),(float)Artemis98Passive.drawFactor(p),mark,z,x,r,Artemis98Passive.window());
                for(var viewer:l.players())if((viewer==p||viewer.distanceToSqr(p)<=64*64)&&ServerPlayNetworking.canSend(viewer,Meter.TYPE))ServerPlayNetworking.send(viewer,msg);
            }
        });
    }
    public record Input(int mode) implements CustomPacketPayload {
        public static final Type<Input> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","artemis98_input"));
        public static final StreamCodec<FriendlyByteBuf,Input> CODEC=new StreamCodec<>(){
            public Input decode(FriendlyByteBuf b){return new Input(b.readVarInt());}
            public void encode(FriendlyByteBuf b,Input m){b.writeVarInt(m.mode);}
        };
        public Type<Input> type(){return TYPE;}
    }
    public record Meter(int entity,int focus,int phase,float draw,int marks,int z,int x,int r,int window) implements CustomPacketPayload {
        public static final Type<Meter> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","artemis98_meter"));
        public static final StreamCodec<FriendlyByteBuf,Meter> CODEC=new StreamCodec<>(){
            public Meter decode(FriendlyByteBuf b){return new Meter(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readFloat(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt());}
            public void encode(FriendlyByteBuf b,Meter p){b.writeVarInt(p.entity);b.writeVarInt(p.focus);b.writeVarInt(p.phase);b.writeFloat(p.draw);b.writeVarInt(p.marks);b.writeVarInt(p.z);b.writeVarInt(p.x);b.writeVarInt(p.r);b.writeVarInt(p.window);}
        };
        public Type<Meter> type(){return TYPE;}
        public boolean valid(){return entity>=0&&focus>=0&&focus<=5&&phase>=-1&&phase<=7&&Float.isFinite(draw)&&draw>=1&&draw<=2&&marks>=0&&marks<=6&&z>=0&&z<=3600&&x>=0&&x<=3600&&r>=0&&r<=3600&&window>=2&&window<=10;}
    }
}