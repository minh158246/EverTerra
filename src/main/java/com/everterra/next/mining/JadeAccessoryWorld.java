package com.everterra.next.mining;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.network.chat.Component;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Consumer;

/** Only equipped trinkets apply buffs. One instance per relic, even when both ring slots match. */
public final class JadeAccessoryWorld {
    private static Method attachment, find, get;
    private static volatile boolean initialized, failed;
    private static final Identifier HEART=id("wyrmheart_health"), WALK=id("twinwyrm_speed"), ATTACK=id("twinwyrm_attack"), FROST_HP=id("frost_health"), FROST_ARMOR=id("frost_armor");
    private JadeAccessoryWorld(){}
    private static Identifier id(String path){return Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,path);}
    public static void register(){ServerTickEvents.END_LEVEL_TICK.register(l->{if(l.getGameTime()%10==0)for(ServerPlayer p:l.players())refresh(p);});}
    public static ItemStack equipped(LivingEntity p,Item item){
        if(item==null||!(p instanceof Player)||!p.isAlive()||p.isSpectator()||failed||(!FabricLoader.getInstance().isModLoaded("trinkets_updated")&&!FabricLoader.getInstance().isModLoaded("trinkets")))return ItemStack.EMPTY;
        try{
            if(!initialized)synchronized(JadeAccessoryWorld.class){if(!initialized){
                attachment=Class.forName("eu.pb4.trinkets.api.TrinketsApi").getMethod("getAttachment",LivingEntity.class);
                find=Class.forName("eu.pb4.trinkets.api.TrinketAttachment").getMethod("findFirst",Item.class);
                get=Class.forName("eu.pb4.trinkets.api.TrinketSlotAccess").getMethod("get");
                initialized=true;
            }}
            Object a=attachment.invoke(null,p);if(a==null)return ItemStack.EMPTY;
            Optional<?> slot=(Optional<?>)find.invoke(a,item);return slot.isPresent()?(ItemStack)get.invoke(slot.get()):ItemStack.EMPTY;
        }catch(ReflectiveOperationException|LinkageError e){failed=true;EverTerraNext.LOGGER.warn("Jade accessory integration unavailable",e);return ItemStack.EMPTY;}
    }
    public static boolean wears(LivingEntity p,Item item){return !equipped(p,item).isEmpty();}
    public static void refresh(ServerPlayer p){
        boolean heart=wears(p,NephriteCraftingWorld.PENDANT), bangle=wears(p,NephriteCraftingWorld.BRACELET);
        ItemStack frost=equipped(p,NephriteCraftingWorld.FROSTCORE_RING);
        set(p.getAttribute(Attributes.MAX_HEALTH),HEART,heart?2:0,AttributeModifier.Operation.ADD_VALUE);
        set(p.getAttribute(Attributes.MOVEMENT_SPEED),WALK,bangle?.05:0,AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p.getAttribute(Attributes.ATTACK_SPEED),ATTACK,bangle?.08:0,AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p.getAttribute(Attributes.MAX_HEALTH),FROST_HP,frost.isEmpty()?0:4,AttributeModifier.Operation.ADD_VALUE);
        set(p.getAttribute(Attributes.ARMOR),FROST_ARMOR,frost.isEmpty()?0:2,AttributeModifier.Operation.ADD_VALUE);
        if(p.getHealth()>p.getMaxHealth())p.setHealth(p.getMaxHealth());
        if(!frost.isEmpty())FrostRelicWorld.update(frost,p.level().getGameTime());
    }
    private static void set(AttributeInstance a,Identifier id,double value,AttributeModifier.Operation op){
        if(a==null)return;var old=a.getModifier(id);
        if(value==0){if(old!=null)a.removeModifier(id);return;}
        if(old==null||Double.compare(old.amount(),value)!=0||old.operation()!=op){a.removeModifier(id);a.addTransientModifier(new AttributeModifier(id,value,op));}
    }
    public static float healing(LivingEntity p,float amount){return amount>0&&p instanceof ServerPlayer&&wears(p,NephriteCraftingWorld.PENDANT)?amount*1.10f:amount;}
    public static float ranged(net.minecraft.world.damagesource.DamageSource source,float amount){
        return amount>0&&source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)&&source.getEntity() instanceof ServerPlayer p&&wears(p,NephriteCraftingWorld.RING)?amount*1.10f:amount;
    }
    public static int bowTicks(LivingEntity owner,int elapsed){return elapsed>0&&wears(owner,NephriteCraftingWorld.RING)?Math.round(elapsed*1.05f):elapsed;}
    public static final class JadeTrinket extends Item {
        private final String key;
        public JadeTrinket(Properties p,String key){super(p);this.key=key;}
        @Override public void appendHoverText(ItemStack s,TooltipContext context,TooltipDisplay display,Consumer<Component> out,TooltipFlag flag){
            out.accept(Component.translatable("tooltip.everterra_next."+key+".buff"));
            out.accept(Component.translatable("tooltip.everterra_next.jade.no_stack"));
        }
    }
}