package com.everterra.next.mining;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import java.util.*;
import java.util.function.Consumer;

/** Four independent Olympian Epic pieces. Actual vanilla slots/components;
 * abilities run on the server and never depend on an inventory-only item. */
public final class OlympianArmor96 {
    public static Item OWLCREST_HELM,WARBORN_PLATE,DIVINE_FORGED_GREAVES,TALARIA;
    public static final int MAX_MOMENTUM=5, MOMENTUM_HOLD=600, GLIDE_DURATION=30, GLIDE_COOLDOWN=90;
    private static final Identifier OWL_DEF=id("owlcrest_crowd"),WAR_DAMAGE=id("warborn_momentum"),TALARIA_SPEED=id("talaria_speed");
    private static final Map<ServerPlayer,State> STATES=new WeakHashMap<>();
    private static final class State{
        int momentum,glideRemaining;long momentumExpiry,lastGain=-100;
        boolean glideUsed;int lastThreats;
    }
    private static Identifier id(String name){return Identifier.fromNamespaceAndPath("everterra_next",name);}
    private OlympianArmor96(){}
    private static Item armor(String name,ArmorType type,int factor,int defense,float toughness,float kb,int enchant){
        var key=ResourceKey.create(Registries.ITEM,id(name));
        var asset=ResourceKey.create(EquipmentAssets.ROOT_ID,id(name));
        var repair=TagKey.create(Registries.ITEM,id("olympian_armor_repair"));
        var material=new ArmorMaterial(factor,Map.of(type,defense),enchant,SoundEvents.ARMOR_EQUIP_NETHERITE,toughness,kb,repair,asset);
        return Registry.register(BuiltInRegistries.ITEM,key,new Piece(new Item.Properties().setId(key).humanoidArmor(material,type).rarity(Rarity.EPIC).fireResistant(),name));
    }
    public static void register(){
        ArmorSounds96.register();
        OWLCREST_HELM=armor("owlcrest_helm",ArmorType.HELMET,38,3,3,.03f,18);
        WARBORN_PLATE=armor("warborn_plate",ArmorType.CHESTPLATE,39,8,3,.06f,17);
        DIVINE_FORGED_GREAVES=armor("divine_forged_greaves",ArmorType.LEGGINGS,48,6,4,.16f,14);
        TALARIA=armor("talaria",ArmorType.BOOTS,36,3,2,.02f,19);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out->{out.accept(OWLCREST_HELM);out.accept(WARBORN_PLATE);out.accept(DIVINE_FORGED_GREAVES);out.accept(TALARIA);});
        ServerTickEvents.END_LEVEL_TICK.register(OlympianArmor96::tick);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((target,source,base,taken,blocked)->{
            if(blocked||taken<=0||!source.is(DamageTypes.PLAYER_ATTACK)||!(source.getEntity() instanceof ServerPlayer p)||!OlympianAbilities.valid(p,target)||!wears(p,EquipmentSlot.CHEST,WARBORN_PLATE)||!p.isAlive()||p.isSpectator())return;
            State s=STATES.computeIfAbsent(p,k->new State());long now=p.level().getGameTime();
            if(now-s.lastGain<2)return; // coalesce same-tick multi-target/sweep hit
            s.lastGain=now;
            if(now>=s.momentumExpiry)s.momentum=0;
            int old=s.momentum;s.momentum=Math.min(MAX_MOMENTUM,s.momentum+1);s.momentumExpiry=now+MOMENTUM_HOLD;
            refreshMomentum(p,s);
            if(s.momentum>old){
                if(s.momentum==MAX_MOMENTUM||s.momentum==1)ArmorSounds96.play(p,1,.55f);
                p.level().sendParticles(ParticleTypes.FLAME,p.getX(),p.getY()+1.1,p.getZ(),3,.32,.24,.32,.015);
                p.sendOverlayMessage(Component.translatable("message.everterra_next.warborn_momentum",s.momentum,MAX_MOMENTUM));
            }
        });
    }
    private static boolean wears(ServerPlayer p,EquipmentSlot slot,Item item){return item!=null&&p.getItemBySlot(slot).is(item);}
    private static void set(AttributeInstance a,Identifier id,double value,AttributeModifier.Operation op){
        if(a==null)return;var old=a.getModifier(id);if(value==0){if(old!=null)a.removeModifier(id);return;}
        if(old==null||Double.compare(old.amount(),value)!=0||old.operation()!=op){a.removeModifier(id);a.addTransientModifier(new AttributeModifier(id,value,op));}
    }
    private static void refreshMomentum(ServerPlayer p,State s){
        set(p.getAttribute(Attributes.ATTACK_DAMAGE),WAR_DAMAGE,.06*s.momentum,AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }
    private static void tick(ServerLevel l){
        long now=l.getGameTime();
        for(ServerPlayer p:l.players()){
            boolean alive=p.isAlive()&&!p.isSpectator();
            boolean owl=alive&&wears(p,EquipmentSlot.HEAD,OWLCREST_HELM),war=alive&&wears(p,EquipmentSlot.CHEST,WARBORN_PLATE),boots=alive&&wears(p,EquipmentSlot.FEET,TALARIA);
            State s=STATES.computeIfAbsent(p,k->new State());
            if(!owl){s.lastThreats=0;set(p.getAttribute(Attributes.ARMOR),OWL_DEF,0,AttributeModifier.Operation.ADD_VALUE);}
            else{
                if(p.hasEffect(MobEffects.BLINDNESS))p.removeEffect(MobEffects.BLINDNESS);
                if(now%20==0){
                    var threats=l.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(14,5,14),mob->mob.isAlive()&&!mob.isAlliedTo(p)&&(mob.getTarget()==p||mob instanceof Enemy)&&mob.distanceToSqr(p)<=14*14);
                    threats.sort(Comparator.comparingDouble(mob->mob.distanceToSqr(p)));
                    int count=0;for(int i=0;i<threats.size();i++){Mob mob=threats.get(i);if(mob.distanceToSqr(p)<=7*7)count++;var glow=mob.getEffect(MobEffects.GLOWING);if(i<12&&(glow==null||glow.getDuration()<=20))mob.addEffect(new MobEffectInstance(MobEffects.GLOWING,32,0,true,false));}
                    set(p.getAttribute(Attributes.ARMOR),OWL_DEF,count>=3?2:0,AttributeModifier.Operation.ADD_VALUE);
                    if(count>=3&&s.lastThreats<3){ArmorSounds96.play(p,0,.52f);l.sendParticles(ParticleTypes.ENCHANT,p.getX(),p.getY()+1.8,p.getZ(),8,.4,.12,.4,.1);}
                    s.lastThreats=count;
                }
            }
            if(!war||now>=s.momentumExpiry)s.momentum=0;
            refreshMomentum(p,s);
            set(p.getAttribute(Attributes.MOVEMENT_SPEED),TALARIA_SPEED,boots?.15:0,AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            glide(l,p,s,boots);
            if(!alive){s.glideRemaining=0;s.glideUsed=false;s.momentum=0;}
        }
    }
    private static void glide(ServerLevel l,ServerPlayer p,State s,boolean boots){
        if(p.onGround()||p.isInWater()||p.isInLava()||p.isPassenger()||p.isFallFlying()||p.getAbilities().flying){s.glideRemaining=0;s.glideUsed=false;return;}
        if(!boots||p.isSpectator()||!p.isAlive()){s.glideRemaining=0;return;}
        Vec3 v=p.getDeltaMovement();var stack=p.getItemBySlot(EquipmentSlot.FEET);
        if(s.glideRemaining==0&&!s.glideUsed&&p.isShiftKeyDown()&&v.y<-.12&&!p.getCooldowns().isOnCooldown(stack)){
            s.glideUsed=true;s.glideRemaining=GLIDE_DURATION;p.getCooldowns().addCooldown(stack,GLIDE_COOLDOWN);
            ArmorSounds96.play(p,2,.62f);
            l.sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.2,p.getZ(),10,.38,.08,.38,.04);
        }
        if(s.glideRemaining>0){
            if(!p.isShiftKeyDown()){s.glideRemaining=0;return;}
            s.glideRemaining--;
            // Real descent (no gravity/ability changes, no upward velocity) and limited forward steering.
            Vec3 look=p.getLookAngle();Vec3 flat=new Vec3(look.x,0,look.z).normalize();
            Vec3 horiz=new Vec3(v.x,0,v.z).scale(.90).add(flat.scale(.065));
            if(horiz.length()>.46)horiz=horiz.normalize().scale(.46);
            p.setDeltaMovement(horiz.x,Math.clamp(v.y,-.105,-.035),horiz.z);
            p.resetFallDistance();
            p.push(0,0,0);
            p.connection.send(new ClientboundSetEntityMotionPacket(p));
            if(s.glideRemaining%5==0)l.sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.1,p.getZ(),2,.28,.06,.28,.01);
        }
    }
    public static int momentum(ServerPlayer p){var s=STATES.get(p);return s==null?0:s.momentum;}
    public static int glideRemaining(ServerPlayer p){var s=STATES.get(p);return s==null?0:s.glideRemaining;}
    public static final class Piece extends Item{
        private final String key;
        Piece(Properties properties,String key){super(properties);this.key=key;}
        @Override public void appendHoverText(ItemStack s,TooltipContext context,TooltipDisplay display,Consumer<Component> out,TooltipFlag flag){
            out.accept(Component.translatable("tooltip.everterra_next."+key+".effect"));
            out.accept(Component.translatable("tooltip.everterra_next."+key+".detail"));
        }
    }
}
