package com.everterra.next.mining;

import com.everterra.next.boss.OlympusBossEntity;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;
import java.util.function.Consumer;

/** Six Epic trinkets. Actual equipment only (optional Trinkets API via the existing bridge).
 * Timers belong to the wearer, not the stack: swapping, dual rings, and relogging cannot stack procs.
 * All active effects are server-authoritative; no world alteration beyond bounded crop growth.
 */
public final class OlympianAccessories96 {
    public static Item AEGIS_MANTLE,SOVEREIGN_SIGNET,FORGEHEART_GAUNTLET,CESTUS_OF_DESIRE,HARVEST_RING,HEARTHBOUND_CHARM;
    public static final String[] IDS={"aegis_mantle","sovereign_signet","forgeheart_gauntlet","cestus_of_desire","harvest_ring","hearthbound_charm"};
    public static final Item[] ALL=new Item[IDS.length];
    public static final int REFLECT_CD=30,CLEANSE_CD=600,HARVEST_CD=40,HEAL_CD=80,COMBAT_QUIET=200,CESTUS_QUIET=120;
    private static final Identifier AEGIS_ARMOR=id("aegis_mantle_armor"),FORGE_SPEED=id("forgeheart_mining_speed");
    private static final AttachmentType<Long> REFLECT_READY=timer("aegis_reflect_ready"),
        CLEANSE_READY=timer("hera_cleanse_ready"), HARVEST_READY=timer("demeter_harvest_ready"),
        HEAL_READY=timer("hestia_heal_ready"), LAST_COMBAT=timer("olympian_accessory_last_combat");
    private record MiningUse(ServerLevel level,BlockPos pos,ItemStack tool,int damage,long tick){}
    private static final Map<ServerPlayer,MiningUse> BREAKING=new WeakHashMap<>(),REFUND_PENDING=new WeakHashMap<>();
    private static boolean registered;
    private OlympianAccessories96(){}
    private static Identifier id(String path){return Identifier.fromNamespaceAndPath("everterra_next",path);}
    private static AttachmentType<Long> timer(String name){return AttachmentRegistry.createPersistent(id(name),Codec.LONG);}
    private static long now(ServerPlayer p){return p.level().getServer().overworld().getGameTime();}
    private static boolean usable(ServerPlayer p){return p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!p.isCreative();}
    private static boolean wearing(ServerPlayer p,Item item){return JadeAccessoryWorld.wears(p,item);}
    public static boolean equipped(ServerPlayer p,Item item){return p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&wearing(p,item);}
    private static boolean ready(ServerPlayer p,AttachmentType<Long> key,long now){return p.getAttachedOrElse(key,0L)<=now;}
    private static boolean quiet(ServerPlayer p,long now,int ticks){
        long last=p.getAttachedOrElse(LAST_COMBAT,now);
        return last<=now&&now-last>=ticks;
    }
    private static void noteCombat(ServerPlayer p,long now){
        if(p.getAttachedOrElse(LAST_COMBAT,Long.MIN_VALUE)!=now)p.setAttached(LAST_COMBAT,now);
    }
    private static Item make(int index){
        var key=ResourceKey.create(Registries.ITEM,id(IDS[index]));
        return ALL[index]=Registry.register(BuiltInRegistries.ITEM,key,new OlympianAccessory(new Item.Properties().setId(key)
            .rarity(Rarity.EPIC).stacksTo(1).fireResistant(),IDS[index]));
    }
    public static void register(){
        if(registered)return;registered=true;
        AEGIS_MANTLE=make(0);SOVEREIGN_SIGNET=make(1);FORGEHEART_GAUNTLET=make(2);
        CESTUS_OF_DESIRE=make(3);HARVEST_RING=make(4);HEARTHBOUND_CHARM=make(5);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out->{for(Item item:ALL)out.accept(item);});
        ServerTickEvents.END_LEVEL_TICK.register(level->{
            for(ServerPlayer p:level.players()){
                refundToolWear(p);
                long clock=now(p);
                if(p.getAttached(LAST_COMBAT)==null)noteCombat(p,clock);
                if(level.getGameTime()%5==0)refresh(p);
                if(level.getGameTime()%20==0)periodic(p,clock);
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity,source,base,taken,blocked)->{
            if(taken<=0&&base<=0)return;
            // Shield-blocked attacks still count as combat, but never issue a reflect.
            if(source.getEntity() instanceof ServerPlayer owner)noteCombat(owner,now(owner));
            if(!(entity instanceof ServerPlayer p))return;
            long clock=now(p);noteCombat(p,clock);
            if(blocked||taken<=0||!usable(p)||!equipped(p,AEGIS_MANTLE)||!ready(p,REFLECT_READY,clock)||!(source.getEntity() instanceof Mob mob)
                    ||!hostile(p,mob)||mob.position().distanceToSqr(p.position())>16*16)return;
            // Source of reflection is this player. Only a non-player hostile can trigger reflection,
            // therefore reflect cannot recurse or become a friendly fire/PvP effect.
            p.setAttached(REFLECT_READY,clock+REFLECT_CD);
            float reflected=Math.min(3f,taken*.25f);
            if(reflected>0)mob.hurtServer(p.level(),p.level().damageSources().indirectMagic(p,p),reflected);
            p.level().sendParticles(ParticleTypes.ENCHANTED_HIT,mob.getX(),mob.getY()+mob.getBbHeight()*.5,mob.getZ(),5,.25,.3,.25,.02);
        });
        PlayerBlockBreakEvents.BEFORE.register((level,player,pos,state,blockEntity)->{
            if(player instanceof ServerPlayer p&&level instanceof ServerLevel l){
                BREAKING.remove(p);
                ItemStack tool=p.getMainHandItem();
                if(usable(p)&&equipped(p,FORGEHEART_GAUNTLET)&&!tool.isEmpty()&&tool.isDamageableItem()
                        &&(tool.is(ItemTags.PICKAXES)||tool.is(ItemTags.AXES)||tool.is(ItemTags.SHOVELS)||tool.is(ItemTags.HOES))
                        &&tool.isCorrectToolForDrops(state)&&state.getDestroySpeed(l,pos)>0f)
                    BREAKING.put(p,new MiningUse(l,pos.immutable(),tool,tool.getDamageValue(),l.getGameTime()));
            }
            return true;
        });
        PlayerBlockBreakEvents.CANCELED.register((level,player,pos,state,be)->{if(player instanceof ServerPlayer p)BREAKING.remove(p);});
        PlayerBlockBreakEvents.AFTER.register((level,player,pos,state,blockEntity)->{
            if(!(player instanceof ServerPlayer p)||!(level instanceof ServerLevel l))return;
            MiningUse use=BREAKING.remove(p);
            if(use!=null&&use.level==l&&use.pos.equals(pos)&&use.tick==l.getGameTime()
                    &&use.tool==p.getMainHandItem()&&usable(p)&&equipped(p,FORGEHEART_GAUNTLET)){
                // Forgeheart refunds at most one point on a tick with a genuine successful break.
                // Wait until vanilla mineBlock damage has occurred; no repair before actual wear.
                REFUND_PENDING.putIfAbsent(p,use);
            }
            if(usable(p)&&equipped(p,HARVEST_RING)&&state.getBlock() instanceof CropBlock crop&&crop.isMaxAge(state))
                harvest(p,l,pos,now(p));
        });
    }
    /** Exposed for the native equipment audit; does not grant or simulate equipment. */
    public static void refresh(ServerPlayer p){
        boolean active=p.isAlive()&&!p.isRemoved()&&!p.isSpectator();
        modifier(p.getAttribute(Attributes.ARMOR),AEGIS_ARMOR,active&&wearing(p,AEGIS_MANTLE)?2:0,AttributeModifier.Operation.ADD_VALUE);
        modifier(p.getAttribute(Attributes.BLOCK_BREAK_SPEED),FORGE_SPEED,active&&wearing(p,FORGEHEART_GAUNTLET)?.20:0,AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }
    private static void modifier(AttributeInstance attr,Identifier id,double amount,AttributeModifier.Operation op){
        if(attr==null)return;
        var old=attr.getModifier(id);
        if(amount==0){if(old!=null)attr.removeModifier(id);return;}
        if(old==null||Double.compare(old.amount(),amount)!=0||old.operation()!=op){
            attr.removeModifier(id);attr.addTransientModifier(new AttributeModifier(id,amount,op));
        }
    }
    private static boolean hostile(ServerPlayer p,Mob mob){
        if(!(mob instanceof Enemy)||!mob.isAlive()||mob.isRemoved()||mob.level()!=p.level()||p.isAlliedTo(mob)||mob.isAlliedTo(p))return false;
        if(mob instanceof TamableAnimal tame&&tame.isOwnedBy(p))return false;
        return true;
    }
    /** Called from TargetingConditions only after the original combat query accepted.
     * No player detection, allied/tamed mobs, boss targeting, or close combat is weakened.
     */
    public static boolean repelDetection(ServerLevel level,LivingEntity source,LivingEntity target){
        if(!(target instanceof ServerPlayer p)||!(source instanceof Mob mob)||p.level()!=level||!usable(p)||!hostile(p,mob)
                ||mob instanceof OlympusBossEntity||mob.getType()==EntityTypes.WITHER||mob.getType()==EntityTypes.ENDER_DRAGON
                ||mob.getType()==EntityTypes.WARDEN||mob.getType()==EntityTypes.ELDER_GUARDIAN)return false;
        var followAttr=mob.getAttribute(Attributes.FOLLOW_RANGE);if(followAttr==null)return false;double follow=followAttr.getValue();
        double limit=Math.max(12,Math.min(42,follow*.65));
        return mob.position().distanceToSqr(p.position())>limit*limit&&quiet(p,now(p),CESTUS_QUIET)&&wearing(p,CESTUS_OF_DESIRE);
    }
    private static boolean approvedCleanse(MobEffectInstance e){
        var effect=e.getEffect();
        // Omen/trial/raid effects and mechanics not listed here are intentionally untouched.
        return effect.equals(MobEffects.POISON)||effect.equals(MobEffects.WITHER)||effect.equals(MobEffects.SLOWNESS)
            ||effect.equals(MobEffects.WEAKNESS)||effect.equals(MobEffects.MINING_FATIGUE)||effect.equals(MobEffects.HUNGER)
            ||effect.equals(MobEffects.NAUSEA)||effect.equals(MobEffects.BLINDNESS)||effect.equals(MobEffects.DARKNESS);
    }
    private static void periodic(ServerPlayer p,long clock){
        if(!usable(p))return;
        if(wearing(p,SOVEREIGN_SIGNET)&&ready(p,CLEANSE_READY,clock)){
            MobEffectInstance choice=p.getActiveEffects().stream().filter(OlympianAccessories96::approvedCleanse)
                .max(Comparator.comparingInt(MobEffectInstance::getAmplifier).thenComparingInt(MobEffectInstance::getDuration)).orElse(null);
            if(choice!=null&&p.removeEffect(choice.getEffect())){
                p.setAttached(CLEANSE_READY,clock+CLEANSE_CD);
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,100,0,false,false,true));
                p.level().sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+1,p.getZ(),6,.35,.35,.35,.015);
            }
        }
        if(wearing(p,HEARTHBOUND_CHARM)&&quiet(p,clock,COMBAT_QUIET)&&ready(p,HEAL_READY,clock)
                &&p.getHealth()<p.getMaxHealth()&&p.getFoodData().getFoodLevel()>=8&&!p.isOnFire()){
            p.setAttached(HEAL_READY,clock+HEAL_CD);p.heal(1f);p.getFoodData().addExhaustion(.6f);
            p.level().sendParticles(ParticleTypes.HEART,p.getX(),p.getY()+1.1,p.getZ(),1,.18,.22,.18,0);
        }
        if(wearing(p,CESTUS_OF_DESIRE)&&quiet(p,clock,CESTUS_QUIET)){
            // Goal-based targets that were assigned before the wearer moved away get rechecked.
            // Only the actual wearer can be cleared; no global follow-range changes or player hiding.
            int cleared=0;
            for(Mob mob:p.level().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(48),m->m.getTarget()==p)){
                if(cleared>=3)break;
                if(repelDetection(p.level(),mob,p)){mob.setTarget(null);cleared++;}
            }
        }
    }
    private static void refundToolWear(ServerPlayer p){
        MiningUse use=REFUND_PENDING.remove(p);if(use==null)return;
        ItemStack tool=p.getMainHandItem();
        if(use.level!=p.level()||tool!=use.tool||tool.isEmpty()||!tool.isDamageableItem()
                ||!usable(p)||!equipped(p,FORGEHEART_GAUNTLET)||p.level().getGameTime()-use.tick>1)return;
        int current=tool.getDamageValue();
        if(current<=use.damage||p.level().getRandom().nextInt(4)!=0)return;
        // Never recreate broken stacks, undo pre-existing wear, or touch a different item.
        tool.setDamageValue(Math.max(use.damage,current-1));
    }
    private static void harvest(ServerPlayer p,ServerLevel level,BlockPos pos,long clock){
        if(!ready(p,HARVEST_READY,clock))return;
        var candidates=new ArrayList<BlockPos>();
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
            if(dx==0&&dz==0||dx*dx+dz*dz>9)continue;
            BlockPos near=pos.offset(dx,0,dz);
            if(!level.hasChunkAt(near)||!level.hasChunkAt(near.below()))continue;
            var state=level.getBlockState(near);
            if(state.getBlock() instanceof CropBlock crop&&!crop.isMaxAge(state)&&state.canSurvive(level,near))
                candidates.add(near);
        }
        candidates.sort(Comparator.comparingDouble(v->v.distSqr(pos)));
        int changed=0;
        for(BlockPos near:candidates){
            if(changed>=2)break;
            var state=level.getBlockState(near);
            if(!(state.getBlock() instanceof CropBlock crop)||crop.isMaxAge(state))continue;
            int age=Math.min(crop.getMaxAge(),crop.getAge(state)+1);
            if(level.setBlock(near,crop.getStateForAge(age),Block.UPDATE_ALL)){
                changed++;level.sendParticles(ParticleTypes.HAPPY_VILLAGER,near.getX()+.5,near.getY()+.5,near.getZ()+.5,4,.18,.22,.18,.01);
            }
        }
        if(changed>0)p.setAttached(HARVEST_READY,clock+HARVEST_CD);
    }
    private static final class OlympianAccessory extends Item {
        private final String id;
        OlympianAccessory(Properties props,String id){super(props);this.id=id;}
        @Override public void appendHoverText(ItemStack s,TooltipContext context,TooltipDisplay display,Consumer<Component> out,TooltipFlag flag){
            out.accept(Component.translatable("tooltip.everterra_next."+id+".buff"));
            out.accept(Component.translatable("tooltip.everterra_next.jade.no_stack"));
        }
    }
}
