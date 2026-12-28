package com.everterra.next.mining;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.function.Consumer;

/** Legacy registry identity retained; Artemis Eternal Moonhunt. Conjured ammo; native world collision. */
public final class Moonhunter96{
    public static Item BOW;
    public static final String ARROW_TAG="everterra_moonhunter",FOCUS_TAG="everterra_moonhunter_focus";
    private static final DustParticleOptions SILVER=new DustParticleOptions(0xddeaff,.48f);
    private static final long[] COUNTS=new long[4];
    private Moonhunter96(){}
    public static long eventCount(int event){return event>=0&&event<COUNTS.length?COUNTS[event]:0;}
    public static void register(){
        var key=ResourceKey.create(Registries.ITEM,Identifier.fromNamespaceAndPath("everterra_next","moonhunter"));
        BOW=Registry.register(BuiltInRegistries.ITEM,key,new LunarBow(new Item.Properties().setId(key).rarity(Rarity.RARE).durability(1340).repairable(OlympianMaterials.ADAMANT).enchantable(18)));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out->out.accept(BOW));
        Moonhunter96Sounds.register();Moonhunter98Payload.register();Artemis98Passive.register();
        ServerLivingEntityEvents.AFTER_DAMAGE.register((target,source,base,actual,blocked)->{
            if(blocked||actual<=0||!(source.getDirectEntity() instanceof AbstractArrow arrow)||!(arrow.getOwner() instanceof ServerPlayer p)||!isMoonhunter(arrow)||!(p.level() instanceof ServerLevel level)||target.level()!=level)return;
            Artemis98Passive.onArrowHit(p,target,arrow);
            if(Artemis98Passive.marked(p,target)){COUNTS[1]++;Artemis98PhantomHunt.redirect(p,target);}
            if(arrow.entityTags().contains(Artemis98Passive.PERFECT))COUNTS[2]++;
        });
    }
    public static boolean isMoonhunter(AbstractArrow a){return a.entityTags().contains(ARROW_TAG);}
    public static int marks(ServerPlayer p,LivingEntity target){return Artemis98Passive.marked(p,target)?1:0;}
    public static boolean focused(ServerPlayer p,LivingEntity target,AbstractArrow a){return a.entityTags().contains(Artemis98Passive.PERFECT);}
    public static double hitMultiplier(AbstractArrow a,LivingEntity t){
        if(!isMoonhunter(a)||!(a.getOwner() instanceof ServerPlayer p)||!ArtemisTargets.valid(p,t))return 1;
        return 2.7*Artemis98Passive.arrowMultiplier(a,p);
    }
    public static void trail(AbstractArrow a,ServerLevel l){
        if(!isMoonhunter(a)||a.tickCount%4!=0||a.tickCount>160||a.getDeltaMovement().lengthSqr()<.2)return;
        // Flight is rendered by the tracked 3D trail, avoiding opaque sprites at the muzzle.
    }
    private record Draw(boolean full,boolean perfect,double speed){}
    private static final ThreadLocal<Draw> DRAW=new ThreadLocal<>();
    private static final class LunarBow extends BowItem{
        LunarBow(Properties props){super(props);}
        @Override public InteractionResult use(Level l,Player p,InteractionHand hand){
            p.startUsingItem(hand);return InteractionResult.CONSUME;
        }
        @Override public boolean releaseUsing(ItemStack stack,Level l,LivingEntity living,int remaining){
            if(!(living instanceof Player player))return false;
            if(!(living instanceof ServerPlayer p))return BowItem.getPowerForTime(Math.max(0,getUseDuration(stack,living)-remaining))>=.1f;
            int max=getUseDuration(stack,living);
            int actual=Math.max(0,max-remaining);double factor=Artemis98Passive.drawFactor(p);
            int adjusted=(int)Math.floor(actual*factor),threshold=(int)Math.ceil(20/factor);
            boolean full=adjusted>=20,perfect=full&&actual-threshold<Artemis98Passive.window();
            DRAW.set(new Draw(full,perfect,Artemis98Passive.velocityFactor(p,perfect)));
            try{
                float power=BowItem.getPowerForTime(adjusted);
                if(power<.1f||!(l instanceof ServerLevel level))return false;
                // The conjured arrow stack is not an inventory stack. Native shoot preserves
                // enchantments, durability and projectile physics without ammo/create-pickup exploits.
                shoot(level,p,p.getUsedItemHand(),stack,java.util.List.of(new ItemStack(Items.ARROW)),power*3f,.65f,full,null);
                p.awardStat(Stats.ITEM_USED.get(this));return true;
            }finally{DRAW.remove();}
        }
        @Override public void onUseTick(Level level,LivingEntity living,ItemStack stack,int remaining){
            super.onUseTick(level,living,stack,remaining);
            if(level instanceof ServerLevel l&&living instanceof ServerPlayer p){
                int ticks=p.getTicksUsingItem(),threshold=(int)Math.ceil(20/Artemis98Passive.drawFactor(p));
                if(ticks==1)Moonhunter96Sounds.play(l,p.position(),3,.34f);
                if(ticks==threshold)Moonhunter96Sounds.play(l,p.position(),4,.55f);
            }
        }
        @Override protected void shootProjectile(LivingEntity shooter,Projectile projectile,int i,float power,float spread,float yaw,LivingEntity target){
            if(projectile instanceof AbstractArrow a&&shooter instanceof ServerPlayer p&&p.level() instanceof ServerLevel level){
                Draw draw=DRAW.get();if(draw==null)draw=new Draw(power>=2.99f,false,Artemis98Passive.velocityFactor(p,false));
                a.pickup=AbstractArrow.Pickup.DISALLOWED;a.addTag(ARROW_TAG);Artemis98Passive.track(a,p,draw.full,draw.perfect);
                super.shootProjectile(shooter,projectile,i,(float)(power*draw.speed),spread*.78f,yaw,target);
                Artemis100ArrowHoming.begin(a,p,draw.perfect);
                if(i==0){
                    Moonhunter96Sounds.play(level,p.position(),draw.perfect?4:0,.72f);COUNTS[0]++;
                    Vec3 direction=a.getDeltaMovement().lengthSqr()>.01?a.getDeltaMovement().normalize():p.getLookAngle();
                    Moonhunter98Payload.send(level,p,0,a.getId(),p.getEyePosition().add(p.getLookAngle().scale(.65)),direction,draw.perfect?3:0,90);
                }
            }else super.shootProjectile(shooter,projectile,i,power,spread,yaw,target);
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext c,TooltipDisplay d,Consumer<Component> out,TooltipFlag f){
            out.accept(Component.translatable("tooltip.everterra_next.moonhunter.rarity").withStyle(ChatFormatting.GOLD));
            out.accept(Component.translatable("tooltip.everterra_next.moonhunter.lore").withStyle(ChatFormatting.GRAY));
            out.accept(Component.translatable("tooltip.everterra_next.moonhunter.mark").withStyle(ChatFormatting.AQUA));
            out.accept(Component.translatable("tooltip.everterra_next.moonhunter.pursuit").withStyle(ChatFormatting.GRAY));
        }
    }
}
