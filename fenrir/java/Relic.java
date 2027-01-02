package wolf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.Mob;
public final class Relic extends Item {
    private final String name;
    Relic(Properties props,String n){super(props);name=n;}
    @Override public net.minecraft.network.chat.Component getName(ItemStack stack){
        return super.getName(stack).copy().withStyle(net.minecraft.ChatFormatting.GOLD);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext c,net.minecraft.world.item.component.TooltipDisplay display,java.util.function.Consumer<net.minecraft.network.chat.Component> out,TooltipFlag flag){
        out.accept(net.minecraft.network.chat.Component.literal("Legendary").withStyle(net.minecraft.ChatFormatting.GOLD));
        String lore=switch(name){
            case "divine_fang"->"A god-devouring fang. Used to forge Vanargandr.";
            case "god_eaters_claw"->"A claw of the Bound Calamity. Used to forge Vanargandr.";
            case "gleipnir_remnant"->"Oath-metal of the shattered fetters.";
            case "heart_of_vanargandr","rune_of_ragnarok"->"A fragment of Fenrir's power.";
            case "primordial_wolf_hide"->"Winter-forged hide. Used to craft Fenrir's Mantle.";
            case "vanargandr"->"Predator's Brand: melee hits mark one prey (3 stacks, 7s).";
            case "mantle"->"Wear: resist freezing; Resistance I below 35% health.";
            case "fetter_compass"->"Use at Midgard's heart to reach Lyngvi.";
            default->"";
        };
        if(!lore.isEmpty())out.accept(net.minecraft.network.chat.Component.literal(lore).withStyle(net.minecraft.ChatFormatting.GRAY));
        if(name.equals("vanargandr"))out.accept(net.minecraft.network.chat.Component.literal("Use: Fetterbreaker lunge, consumes marks for 15 + 4 per stack damage. 6s cooldown.").withStyle(net.minecraft.ChatFormatting.DARK_RED));
    }
    @Override public void inventoryTick(ItemStack stack,net.minecraft.server.level.ServerLevel level,net.minecraft.world.entity.Entity entity,net.minecraft.world.entity.EquipmentSlot slot){
        if(!(entity instanceof ServerPlayer p)||p.tickCount%10!=0)return;
        if(name.equals("mantle")&&slot==net.minecraft.world.entity.EquipmentSlot.CHEST){
            p.setTicksFrozen(0);
            if(p.getHealth()<p.getMaxHealth()*.35)p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,30,0,false,false));
        }

    }
    @Override public void postHurtEnemy(ItemStack stack,net.minecraft.world.entity.LivingEntity target,net.minecraft.world.entity.LivingEntity attacker){
        super.postHurtEnemy(stack,target,attacker);
        if(name.equals("vanargandr")&&attacker instanceof ServerPlayer p)VanargandrSkill.mark(p,target);
    }
    @Override public InteractionResult use(Level level,Player player,InteractionHand hand){
        if(!name.equals("fetter_compass")&&!name.equals("vanargandr"))return super.use(level,player,hand);
        if(!(player instanceof ServerPlayer p))return InteractionResult.SUCCESS;
        var stack=p.getItemInHand(hand);if(p.getCooldowns().isOnCooldown(stack))return InteractionResult.FAIL;
        if(name.equals("fetter_compass")){
            if(Midgard.go(p,Midgard.center(p.level())!=null&&p.blockPosition().distSqr(Midgard.center(p.level()))<210*210)==0)
                WolfMod.say(p,"Stand on solid ground in the Overworld or at the Midgard heart.");
        }else if(name.equals("vanargandr")){
            return VanargandrSkill.begin(p,hand)?InteractionResult.SUCCESS:InteractionResult.FAIL;
        }else return InteractionResult.PASS;
        p.getCooldowns().addCooldown(stack,100);return InteractionResult.SUCCESS;
    }
}
