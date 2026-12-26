package com.everterra.next.mining;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.*;
import java.util.function.Consumer;

public final class FrostRelicWorld {
    public static final int MAX_LAYERS=RelicChargeTiming.MAX_LAYERS, WARD_COOLDOWN=300;
    private static final String EXPIRY="everterra_frost_layers", REM="everterra_frost_remainder", REM_UNTIL="everterra_frost_remainder_until", COOLDOWN="everterra_frost_ward_cooldown", UI="everterra_frost_ui_seconds", UI_CD="everterra_frost_ui_cooldown";
    private static final Map<ServerPlayer,Integer> VISUAL_COUNTS=new WeakHashMap<>();
    private FrostRelicWorld(){}
    /** Refresh the server-authoritative visible Frostforce layers. Expiry is
     * game-time based exactly as before; render state has no effect on combat. */
    public static void register(){
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_LEVEL_TICK.register(level->{
            if(level.getGameTime()%20!=0)return;
            for(ServerPlayer p:level.players()){
                ItemStack ring=JadeAccessoryWorld.equipped(p,NephriteCraftingWorld.FROSTCORE_RING);
                int count=ring.isEmpty()?0:active(ring,level.getGameTime()).length;
                if(count>0||VISUAL_COUNTS.getOrDefault(p,0)>0)sendAura(p,count);
            }
        });
    }
    private static void sendAura(ServerPlayer p,int layers){
        if(layers==0)VISUAL_COUNTS.remove(p);else VISUAL_COUNTS.put(p,layers);
        KunlunRelicVisualPayload.send(p.level(),KunlunRelicVisualPayload.FROST_AURA,p.getId(),p.position(),
                p.getLookAngle(),1.0f,layers,0,layers>0?44:1);
    }
    private static CompoundTag tag(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
    public static long[] active(ItemStack s,long now){return Arrays.stream(tag(s).getLongArray(EXPIRY).orElse(new long[0])).filter(l->l>now).sorted().limit(MAX_LAYERS).toArray();}
    private static int secs(long deadline,long now){return (int)Math.max(0,Math.min(120,(deadline-now+19)/20));}
    private static void write(ItemStack s,long[] layers,float remainder,long remUntil,long cd,long now){
        CustomData.update(DataComponents.CUSTOM_DATA,s,n->{n.putLongArray(EXPIRY,layers);n.putFloat(REM,remainder);n.putLong(REM_UNTIL,remUntil);n.putLong(COOLDOWN,cd);n.putInt(UI,layers.length==0?0:secs(layers[0],now));n.putInt(UI_CD,secs(cd,now));});
    }
    public static int update(ItemStack item,long now){
        CompoundTag n=tag(item);long[] old=n.getLongArray(EXPIRY).orElse(new long[0]),layers=active(item,now);long cd=n.getLongOr(COOLDOWN,0),remUntil=n.getLongOr(REM_UNTIL,0);
        float remainder=remUntil>now?n.getFloatOr(REM,0):0;
        if(!Arrays.equals(old,layers)||n.getFloatOr(REM,0)!=remainder||n.getIntOr(UI,0)!=(layers.length==0?0:secs(layers[0],now))||n.getIntOr(UI_CD,0)!=secs(cd,now))
            write(item,layers,remainder,remUntil,cd,now);
        return layers.length;
    }
    /** Runs once after vanilla armor, magic and absorption, before subtracting real HP.
     * Void/kill and sources explicitly bypassing invulnerability never charge or trigger the ward. */
    public static float onHealthDamage(ServerPlayer player,DamageSource source,float amount){
        if(amount<=0||!Float.isFinite(amount)||source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))return amount;
        ItemStack ring=JadeAccessoryWorld.equipped(player,NephriteCraftingWorld.FROSTCORE_RING);
        if(ring.isEmpty())return amount;
        long now=player.level().getGameTime();long[] layers=active(ring,now);CompoundTag n=tag(ring);
        long cd=n.getLongOr(COOLDOWN,0),remUntil=n.getLongOr(REM_UNTIL,0);
        float rem=remUntil>now?n.getFloatOr(REM,0):0;
        float result=amount*(1-.01f*layers.length);
        if(layers.length==MAX_LAYERS&&cd<=now&&amount>=8f){
            result=Math.max(0,result-6f);
            write(ring,Arrays.copyOfRange(layers,3,layers.length),0,0,now+WARD_COOLDOWN,now);
            player.sendOverlayMessage(Component.translatable("message.everterra_next.frost.ward"));
            net.minecraft.world.phys.Vec3 incoming=source.getEntity()==null?player.getLookAngle():source.getEntity().position().subtract(player.position());
            KunlunRelicVisualPayload.send(player.level(),KunlunRelicVisualPayload.FROST_WARD,player.getId(),player.position(),incoming,1.60f,MAX_LAYERS,0,26);
            sendAura(player,MAX_LAYERS-3);
            return result; // Ward hit cannot instantly refill the layers it just spent.
        }
        float real=Math.min(player.getHealth(),result);
        if(real>0){
            rem+=real;int gain=(int)(rem/4f);rem-=gain*4f;
            if(gain>0){
                int count=Math.min(MAX_LAYERS,layers.length+gain);
                layers=new long[count];for(int i=0;i<count;i++)layers[i]=RelicChargeTiming.deadline(now,i);
                player.sendOverlayMessage(Component.translatable("message.everterra_next.frost.charge",count,MAX_LAYERS));
                KunlunRelicVisualPayload.send(player.level(),KunlunRelicVisualPayload.FROST_CHARGE,player.getId(),player.position(),player.getLookAngle(),1.08f,count,0,18);
                sendAura(player,count);
            }
            write(ring,layers,rem,now+RelicChargeTiming.HOLD_TICKS,cd,now);
        }
        return result;
    }
    public static final class Ring extends Item {
        public Ring(Properties p){super(p);}
        @Override public void inventoryTick(ItemStack s,ServerLevel level,Entity e,EquipmentSlot slot){if(level.getGameTime()%20==0)update(s,level.getGameTime());}
        @Override public void appendHoverText(ItemStack s,TooltipContext context,TooltipDisplay display,Consumer<Component> out,TooltipFlag flag){
            CompoundTag n=tag(s);
            out.accept(Component.translatable("tooltip.everterra_next.frost.base"));
            out.accept(Component.translatable("tooltip.everterra_next.frost.layers",n.getLongArray(EXPIRY).orElse(new long[0]).length,MAX_LAYERS,n.getIntOr(UI,0)));
            out.accept(Component.translatable("tooltip.everterra_next.frost.charge"));
            out.accept(Component.translatable("tooltip.everterra_next.relic.decay"));
            out.accept(Component.translatable("tooltip.everterra_next.frost.ward",n.getIntOr(UI_CD,0)));
        }
    }
}