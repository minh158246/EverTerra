package com.everterra.next.mining;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.function.Consumer;

/** A native hunting bow. Only real arrow damage can advance a hunter's mark. */
public final class Moonhunter96{
    public static Item BOW;
    public static final String ARROW_TAG="everterra_moonhunter", FOCUS_TAG="everterra_moonhunter_focus";
    private static final DustParticleOptions SILVER=new DustParticleOptions(0xddeaff,.70f),LILAC=new DustParticleOptions(0xc4a8f7,.75f);
    private static final Map<ServerPlayer,State> HUNT=new WeakHashMap<>();
    private static final long[] COUNTS=new long[4];
    private record State(UUID prey,ServerLevel level,int stacks,long expires,long ready){}
    private Moonhunter96(){}
    public static long eventCount(int event){return event>=0&&event<COUNTS.length?COUNTS[event]:0;}
    public static void register(){
        var key=ResourceKey.create(Registries.ITEM,Identifier.fromNamespaceAndPath("everterra_next","moonhunter"));
        BOW=Registry.register(BuiltInRegistries.ITEM,key,new LunarBow(new Item.Properties().setId(key).rarity(Rarity.EPIC).durability(1340).repairable(OlympianMaterials.ADAMANT).enchantable(18)));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out->out.accept(BOW));
        Moonhunter96Sounds.register();
        ServerLivingEntityEvents.AFTER_DAMAGE.register((target,source,base,actual,blocked)->{
            if(blocked||actual<=0||!(source.getDirectEntity() instanceof AbstractArrow arrow)||!(arrow.getOwner() instanceof ServerPlayer p)||!isMoonhunter(arrow)||!(p.level() instanceof ServerLevel level)||target.level()!=level)return;
            if(!OlympianAbilities.valid(p,target))return;
            int marks=marks(p,target);boolean focus=focused(p,target,arrow);
            State old=HUNT.get(p);long tick=level.getGameTime(),ready=old!=null&&old.level==level?old.ready:0;
            if(focus){
                HUNT.put(p,new State(target.getUUID(),level,0,tick,tick+160));
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,60,1,false,true),p);
                moonMark(level,target,3,true);Moonhunter96Sounds.play(level,target.position(),2,.95f);COUNTS[2]++;
                p.sendOverlayMessage(Component.literal("Moonlit Pursuit • 8s").withStyle(ChatFormatting.LIGHT_PURPLE));
            }else{
                marks=Math.min(3,marks+1);HUNT.put(p,new State(target.getUUID(),level,marks,tick+240,ready));
                moonMark(level,target,marks,false);Moonhunter96Sounds.play(level,target.position(),1,.70f);COUNTS[1]++;
                p.sendOverlayMessage(Component.literal("Hunter's Mark "+marks+"/3").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        });
    }
    public static boolean isMoonhunter(AbstractArrow a){return a.entityTags().contains(ARROW_TAG);}
    public static int marks(ServerPlayer p,LivingEntity target){
        State s=HUNT.get(p);
        return s!=null&&s.level==p.level()&&s.prey.equals(target.getUUID())&&s.expires>p.level().getGameTime()?s.stacks:0;
    }
    public static boolean focused(ServerPlayer p,LivingEntity target,AbstractArrow arrow){
        State s=HUNT.get(p);return marks(p,target)==3&&s.ready<=p.level().getGameTime()&&arrow.entityTags().contains(FOCUS_TAG);
    }
    public static double hitMultiplier(AbstractArrow a,LivingEntity t){
        if(!isMoonhunter(a)||!(a.getOwner() instanceof ServerPlayer p)||!OlympianAbilities.valid(p,t))return 1;
        return focused(p,t,a)?2.60:1+.24*marks(p,t);
    }
    private static void moonMark(ServerLevel l,LivingEntity target,int marks,boolean burst){
        Vec3 center=target.position().add(0,target.getBbHeight()*.71,0);double r=Math.max(.44,target.getBbWidth()*.62);
        // A crescent-shaped trail facing the hunter, distinct from a disc/ring.
        for(int i=0;i<=18;i++){
            double a=-1.2+i*2.4/18;double x=r*Math.cos(a)-r*.44,y=r*Math.sin(a);
            l.sendParticles(i%3==0?LILAC:SILVER,center.x+x,center.y+y,center.z,1,0,0,0,0);
        }
        for(int i=0;i<marks;i++)l.sendParticles(ParticleTypes.END_ROD,center.x-.20+i*.20,center.y+r+.16,center.z,1,0,.02,0,.015);
        if(burst)for(int k=0;k<12;k++){
            double a=k*2.399963;
            l.sendParticles(SILVER,center.x+Math.cos(a)*r,center.y+Math.sin(a)*r,center.z+.28*Math.sin(a*3),2,.10,.12,.10,.04);
        }
    }
    public static void trail(AbstractArrow a,ServerLevel l){
        if(!isMoonhunter(a)||a.tickCount%2!=0||a.tickCount>180||a.getDeltaMovement().lengthSqr()<.2)return;
        Vec3 pos=a.position(),delta=a.getDeltaMovement().normalize();for(int i=0;i<3;i++){
            Vec3 q=pos.subtract(delta.scale(i*.24));
            l.sendParticles(i==0?SILVER:LILAC,q.x,q.y,q.z,1,0,0,0,0);
        }
    }
    private static final class LunarBow extends BowItem{
        LunarBow(Properties props){super(props);}
        @Override protected void shootProjectile(LivingEntity shooter,Projectile projectile,int i,float power,float spread,float yaw,LivingEntity target){
            if(projectile instanceof AbstractArrow a&&shooter instanceof ServerPlayer p&&p.level() instanceof ServerLevel level){
                a.addTag(ARROW_TAG);
                if(power>=2.99f&&p.isShiftKeyDown())a.addTag(FOCUS_TAG);
                if(i==0){Moonhunter96Sounds.play(level,p.position(),0,.72f);COUNTS[0]++;}
                // Higher arrow speed retains gravity and ordinary arrow collision.
                super.shootProjectile(shooter,projectile,i,power*1.14f,spread*.63f,yaw,target);
            }else super.shootProjectile(shooter,projectile,i,power,spread,yaw,target);
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext c,TooltipDisplay d,Consumer<Component> out,TooltipFlag f){
            out.accept(Component.translatable("tooltip.everterra_next.moonhunter.rarity").withStyle(ChatFormatting.LIGHT_PURPLE));
            out.accept(Component.translatable("tooltip.everterra_next.moonhunter.lore").withStyle(ChatFormatting.GRAY));
            out.accept(Component.translatable("tooltip.everterra_next.moonhunter.mark").withStyle(ChatFormatting.LIGHT_PURPLE));
            out.accept(Component.translatable("tooltip.everterra_next.moonhunter.pursuit").withStyle(ChatFormatting.GRAY));
        }
    }
}
