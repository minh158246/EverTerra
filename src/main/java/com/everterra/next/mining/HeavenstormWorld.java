package com.everterra.next.mining;

import com.everterra.next.EverTerraNext;
import com.everterra.next.boss.OlympianMiniBossEntity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.Consumer;

public final class HeavenstormWorld {
    public static final int MAX_LAYERS=10, LAYER_TICKS=RelicChargeTiming.HOLD_TICKS, MAX_DECAY_TICKS=RelicChargeTiming.MAX_DECAY_TICKS, STRIKE_COOLDOWN=200;
    private static final String EXPIRY="everterra_thunder_layers", COOLDOWN="everterra_thunder_cooldown", UI="everterra_thunder_ui_seconds", TYPES="everterra_thunder_types", TIMING="everterra_thunder_timing";
    private static final Identifier DAMAGE=id("heavenstorm_attack"), SPEED=id("heavenstorm_speed"), BURST=id("heavenstorm_burst");
    private static final Map<ServerPlayer,Set<UUID>> SEEN=new WeakHashMap<>();
    private static Method attachment, find, stackGetter;
    private static boolean initialized, reflectionFailed;
    private HeavenstormWorld(){}
    private static Identifier id(String s){return Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,s);}
    public static void register(){
        ServerTickEvents.END_LEVEL_TICK.register(level->{
            if(level.getGameTime()%10!=0)return;
            for(ServerPlayer player:level.players())refresh(player);
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity,source,base,taken,blocked)->{
            if(blocked||taken<=0)return;
            // Zeus's electrical skills use mobAttack instead of a LightningBolt.
            // Charge from actual successful spell contact only, not idle/melee attacks,
            // other bosses, blocked hits or visual-only electricity. Boss damage remains intact.
            if(entity instanceof ServerPlayer wearer&&wearer.isAlive()&&!wearer.isCreative()&&!wearer.isSpectator()
                && source.is(DamageTypes.MOB_ATTACK)&&source.getEntity() instanceof OlympianMiniBossEntity zeus
                && zeus.getKind()==OlympianMiniBossEntity.Kind.ZEUS&&zeus.skill()!=null
                && zeus.attackTick()>=zeus.windupTicks()&&zeus.attackTick()<zeus.windupTicks()+zeus.activeTicks()){
                var talisman=equipped(wearer);
                if(!talisman.isEmpty())gain(wearer,talisman,true);
            }
            if(!source.is(DamageTypes.PLAYER_ATTACK)||!(source.getEntity() instanceof ServerPlayer player))return;
            var item=equipped(player);
            if(item.isEmpty())return;
            long now=player.level().getGameTime();
            var layers=activeTyped(item,now);
            if(layers.size()<MAX_LAYERS||cooldown(item)>now)return;
            // The flat burst attribute is present on the actual successful melee hit;
            // consume immediately afterwards, preventing a second proc before refresh.
            if(!player.getAttribute(Attributes.ATTACK_DAMAGE).hasModifier(BURST))return;
            write(item,new ArrayList<>(layers.subList(1,layers.size())),now+STRIKE_COOLDOWN,now);
            int variant=0;for(Layer layer:layers)variant|=layer.arcane()?KunlunRelicVisualPayload.ARCANE:KunlunRelicVisualPayload.NATURAL;
            KunlunRelicVisualPayload.send(player.level(),KunlunRelicVisualPayload.THUNDER_BURST,entity.getId(),entity.position(),entity.position().subtract(player.position()),2.45f,MAX_LAYERS,variant,22);
            refresh(player);
        });
    }
    public static ItemStack equipped(ServerPlayer p){
        if(!FabricLoader.getInstance().isModLoaded("trinkets_updated")&&!FabricLoader.getInstance().isModLoaded("trinkets"))return ItemStack.EMPTY;
        if(reflectionFailed)return ItemStack.EMPTY;
        try{
            if(!initialized){
                Class<?> api=Class.forName("eu.pb4.trinkets.api.TrinketsApi");
                attachment=api.getMethod("getAttachment",LivingEntity.class);
                Class<?> att=Class.forName("eu.pb4.trinkets.api.TrinketAttachment");
                find=att.getMethod("findFirst",Item.class);
                stackGetter=Class.forName("eu.pb4.trinkets.api.TrinketSlotAccess").getMethod("get");
                initialized=true;
            }
            Object a=attachment.invoke(null,p);
            if(a==null)return ItemStack.EMPTY;
            Optional<?> o=(Optional<?>)find.invoke(a,NephriteCraftingWorld.THUNDER_PENDANT);
            return o.isEmpty()?ItemStack.EMPTY:(ItemStack)stackGetter.invoke(o.get());
        }catch(ReflectiveOperationException|LinkageError e){
            reflectionFailed=true;EverTerraNext.LOGGER.warn("Heavenstorm accessory integration unavailable",e);return ItemStack.EMPTY;
        }
    }
    private static CompoundTag tag(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
    private record Layer(long expiry,boolean arcane){}
    private static List<Layer> activeTyped(ItemStack s,long now){
        CompoundTag n=tag(s);
        long[] deadlines=n.getLongArray(EXPIRY).orElse(new long[0]);
        int[] types=n.getIntArray(TYPES).orElse(new int[0]);
        List<Layer> result=new ArrayList<>();
        for(int i=0;i<deadlines.length;i++)if(deadlines[i]>now)result.add(new Layer(deadlines[i],i<types.length&&types[i]==1));
        result.sort(Comparator.comparingLong(Layer::expiry));
        return new ArrayList<>(result.subList(0,Math.min(result.size(),MAX_LAYERS)));
    }
    public static long[] active(ItemStack s,long now){return activeTyped(s,now).stream().mapToLong(Layer::expiry).toArray();}
    /** Counts natural and arcane independently, without altering total stack limits or buffs. */
    public static int[] chargeTypes(ItemStack s,long now){
        int[] counts=new int[2];for(Layer l:activeTyped(s,now))counts[l.arcane()?1:0]++;return counts;
    }
    private static long cooldown(ItemStack s){return tag(s).getLongOr(COOLDOWN,0);}
    private static void write(ItemStack s,List<Layer> layers,long cd,long now){
        int seconds=layers.isEmpty()?0:(int)Math.max(0,(layers.getFirst().expiry()-now+19)/20);
        long[] deadlines=layers.stream().mapToLong(Layer::expiry).toArray();
        int[] kinds=layers.stream().mapToInt(l->l.arcane()?1:0).toArray();
        CustomData.update(DataComponents.CUSTOM_DATA,s,n->{n.putLongArray(EXPIRY,deadlines);n.putIntArray(TYPES,kinds);n.putInt(TIMING,1);n.putLong(COOLDOWN,cd);n.putInt(UI,seconds);});
    }
    public static int update(ItemStack s,long now){
        CompoundTag n=tag(s);
        long[] previous=n.getLongArray(EXPIRY).orElse(new long[0]);
        var current=activeTyped(s,now); if(n.getIntOr(TIMING,0)!=1&&!current.isEmpty()){long start=Math.min(current.getFirst().expiry(),now+LAYER_TICKS);for(int i=0;i<current.size();i++)current.set(i,new Layer(start+(long)i*RelicChargeTiming.DECAY_TICKS,current.get(i).arcane()));}
        int seconds=current.isEmpty()?0:(int)Math.max(0,(current.getFirst().expiry()-now+19)/20);
        if(!Arrays.equals(previous,current.stream().mapToLong(Layer::expiry).toArray())||
            n.getIntArray(TYPES).orElse(new int[0]).length!=current.size()||n.getIntOr(UI,0)!=seconds||(current.size()>0&&n.getIntOr(TIMING,0)!=1))write(s,current,cooldown(s),now);
        return current.size();
    }
    public static boolean absorb(ServerPlayer player,LightningBolt bolt){
        ItemStack s=equipped(player);
        if(s.isEmpty())return false;
        Set<UUID> seen=SEEN.computeIfAbsent(player,k->new LinkedHashSet<>());
        if(!seen.add(bolt.getUUID()))return true; // multiple flashes of a single bolt do not stack
        if(seen.size()>32){var it=seen.iterator();it.next();it.remove();}
        gain(player,s,((LightningStyle)bolt).everterra$isArcane());
        return true;
    }
    private static void gain(ServerPlayer player,ItemStack s,boolean arcane){
        long now=player.level().getGameTime();
        var layers=activeTyped(s,now);
        if(layers.size()>=MAX_LAYERS)layers.removeFirst();
        layers.add(new Layer(now+LAYER_TICKS,arcane));
        for(int i=0;i<layers.size();i++)layers.set(i,new Layer(RelicChargeTiming.deadline(now,i),layers.get(i).arcane()));
        write(s,layers,cooldown(s),now);

        refresh(player);
        KunlunRelicVisualPayload.send(player.level(),KunlunRelicVisualPayload.THUNDER_ABSORB,player.getId(),player.position(),player.getLookAngle(),1.30f,layers.size(),arcane?KunlunRelicVisualPayload.ARCANE:KunlunRelicVisualPayload.NATURAL,18);
        player.sendOverlayMessage(Component.translatable("message.everterra_next.heavenstorm.charge",layers.size(),MAX_LAYERS));
    }
    public static void refresh(ServerPlayer player){
        var item=equipped(player);long now=player.level().getGameTime();
        var ad=player.getAttribute(Attributes.ATTACK_DAMAGE);var as=player.getAttribute(Attributes.ATTACK_SPEED);
        if(item.isEmpty()||!player.isAlive()||player.isSpectator()){
            remove(ad,DAMAGE);remove(ad,BURST);remove(as,SPEED);((LightningAuraCarrier)player).everterra$setAuraCounts(0);return;
        }
        int count=update(item,now);int[] kinds=chargeTypes(item,now);((LightningAuraCarrier)player).everterra$setAuraCounts(kinds[0]|(kinds[1]<<4));
        set(ad,DAMAGE,.12+.01*count,AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(as,SPEED,.15+.015*count,AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if(count==MAX_LAYERS&&cooldown(item)<=now)set(ad,BURST,4,AttributeModifier.Operation.ADD_VALUE);
        else remove(ad,BURST);
    }
    private static void set(AttributeInstance a,Identifier id,double value,AttributeModifier.Operation op){
        if(a==null)return;
        var old=a.getModifier(id);
        if(old==null||Double.compare(old.amount(),value)!=0||old.operation()!=op){
            a.removeModifier(id);a.addTransientModifier(new AttributeModifier(id,value,op));
        }
    }
    private static void remove(AttributeInstance a,Identifier id){if(a!=null)a.removeModifier(id);}
    public static final class Talisman extends Item {
        public Talisman(Properties p){super(p);}
        @Override public void inventoryTick(ItemStack stack,ServerLevel level,Entity entity,EquipmentSlot slot){
            if(level.getGameTime()%20==0)update(stack,level.getGameTime());
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext context,TooltipDisplay display,Consumer<Component> out,TooltipFlag flag){
            CompoundTag n=tag(stack);int slots=n.getLongArray(EXPIRY).orElse(new long[0]).length;
            out.accept(Component.translatable("tooltip.everterra_next.heavenstorm.base"));
            out.accept(Component.translatable("tooltip.everterra_next.heavenstorm.layers",slots,MAX_LAYERS,n.getIntOr(UI,0)));
            int[] kinds=n.getIntArray(TYPES).orElse(new int[0]);int arcane=0;for(int k:kinds)if(k==1)arcane++;
            out.accept(Component.translatable("tooltip.everterra_next.heavenstorm.types",Math.max(0,slots-arcane),arcane));
            out.accept(Component.translatable("tooltip.everterra_next.heavenstorm.layer_effect"));
            out.accept(Component.translatable("tooltip.everterra_next.relic.decay"));
            out.accept(Component.translatable("tooltip.everterra_next.heavenstorm.burst"));
        }
    }
}
