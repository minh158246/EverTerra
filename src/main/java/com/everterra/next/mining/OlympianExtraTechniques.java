package com.everterra.next.mining;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.stats.Stats;

/** Additional divine techniques: independent, persistent per-player cooldowns. */
public final class OlympianExtraTechniques {
    private OlympianExtraTechniques(){}
    private static AttachmentType<Long> timer(String id){return AttachmentRegistry.createPersistent(Identifier.fromNamespaceAndPath("everterra_next",id),Codec.LONG);}
    private static final AttachmentType<Long> CRONUS_Z=timer("cronus_epoch_ready"),CRONUS_X=timer("cronus_end_ready");
    private static final AttachmentType<Long> CHAOS_R=timer("chaos_horizon_ready"),CHAOS_Z=timer("chaos_stellar_ready"),CHAOS_X=timer("chaos_seam_ready");
    private static final AttachmentType<Long> POSEIDON_Z=timer("poseidon_ocean_call_ready");
    public record Input(int mode) implements CustomPacketPayload {
        public static final Type<Input> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","extra_divine_technique"));
        public static final StreamCodec<FriendlyByteBuf,Input> CODEC=new StreamCodec<>(){
            public Input decode(FriendlyByteBuf b){return new Input(b.readVarInt());}
            public void encode(FriendlyByteBuf b,Input p){b.writeVarInt(p.mode);}
        };
        public Type<Input> type(){return TYPE;}
    }
    public static void register(){PayloadTypeRegistry.serverboundPlay().register(Input.TYPE,Input.CODEC);ServerPlayNetworking.registerGlobalReceiver(Input.TYPE,(msg,context)->cast(context.player(),msg.mode));}
    public static boolean cast(ServerPlayer p,int mode){
        if(p.isSpectator()||!p.isAlive())return false;
        ItemStack stack=p.getMainHandItem();int k=OlympianWeapons.kind(stack),cd;AttachmentType<Long> key;String name;
        if(k>=0&&k<2){int newMode=switch(mode){case 4->0;case 5->1;case 1->2;case 2->3;case 3->4;default->-1;};return newMode>=0&&DivineAscendantSystem.cast(p,newMode);}
        if(mode==4||mode==5||mode==6){
            if(k<0||mode==6&&k!=4)return false;
            return OlympianAbilities.castSkill(p.level(),p,InteractionHand.MAIN_HAND,k,mode==5,mode==6).consumesAction();
        }
        if(k==0&&mode==2){cd=260;key=CRONUS_Z;name="Epoch Acceleration";}
        else if(k==0&&mode==3){cd=420;key=CRONUS_X;name="End of Ages";}
        else if(k==1&&mode==1){cd=260;key=CHAOS_R;name="Event Horizon";}
        else if(k==1&&mode==2){cd=320;key=CHAOS_Z;name="Cosmic Unmaking";}
        else if(k==1&&mode==3){cd=360;key=CHAOS_X;name="World Seam";}
        else if(k==3&&mode==2){cd=280;key=POSEIDON_Z;name="Call the Waves";}
        else return false;
        long now=p.level().getServer().overworld().getGameTime(),remaining=p.getAttachedOrElse(key,0L)-now;
        if(remaining>0){p.sendOverlayMessage(Component.literal(name+" recharges in "+((remaining+19)/20)+"s."));return false;}
        int charge=OlympianAbilities.fullPower(k);
        boolean accepted;
        if(k==0)accepted=OlympianCronusReborn.cast(p.level(),p,stack,mode,charge);
        else if(k==1)accepted=OlympianChaosReborn.cast(p.level(),p,stack,mode,charge);
        else{
            var source=OlympianOceanDominion.liftSource(p.level(),p);
            if(source!=null&&source.waters()==OlympianOceanDominion.Waters.SEA)accepted=OlympianOceanDominion.cast(p.level(),p,stack,false,charge);else{name=source==null?"Brine Pulse":"Current Pulse";accepted=OlympianPoseidonReborn.cast(p.level(),p,stack,2,charge);}
        }
        if(!accepted)return false;
        p.setAttached(key,now+cd);if(!p.isCreative())stack.hurtAndBreak(1,p,InteractionHand.MAIN_HAND);
        p.awardStat(Stats.ITEM_USED.get(stack.getItem()));OlympianCastPosePayload.send(p,k,k==0&&mode==2?4:mode==1?2:mode==2?2:3,k==0&&mode==2?30:mode==3?52:40,k==0&&mode==2?8:mode==3?18:10);
        p.sendOverlayMessage(Component.literal(name));
        return true;
    }
}
