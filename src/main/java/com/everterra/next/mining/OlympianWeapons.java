package com.everterra.next.mining;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;

/** Physical relics and provisional melee profiles. Special combat abilities intentionally remain separate. */
public final class OlympianWeapons {
    public static Item CHRONOS_SCYTHE, CRONUS_SCYTHE, LEGACY_CRONUS_SCYTHE, CHAOS_ORB, ZEUS_THUNDERBOLT, POSEIDON_TRIDENT, HADES_BIDENT;
    public static final String[] IDS={"chronos_scythe","chaos_orb","zeus_thunderbolt","poseidon_trident","hades_bident"};
    public static final Item[] ALL=new Item[5];
    private OlympianWeapons(){}
    private static Identifier id(String p){return Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,p);}
    private static Item weapon(int kind, float damage, float speed, int durability){return weapon(kind,damage,speed,durability,IDS[kind]);}
    private static Item weapon(int kind, float damage, float speed, int durability,String registryId){
        var key=ResourceKey.create(Registries.ITEM,id(registryId));
        // Magic relics are ranged by design; no melee attack modifier for BC fallback detection.
        var attributes=ItemAttributeModifiers.builder();
        if(kind!=1&&kind!=2)attributes.add(Attributes.ATTACK_DAMAGE,new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID,damage-1,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND);
        attributes.add(Attributes.ATTACK_SPEED,new AttributeModifier(Item.BASE_ATTACK_SPEED_ID,speed-4,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND);
        var props=new Item.Properties().setId(key).durability(durability).fireResistant()
            .repairable(OlympianMaterials.ADAMANT).enchantable(kind<2?18:14)
            .rarity(kind<2?Rarity.EPIC:Rarity.RARE).attributes(attributes.build());
        return ALL[kind]=Registry.register(BuiltInRegistries.ITEM,key,new DivineWeapon(props,kind));
    }
    public static void register(){
        LEGACY_CRONUS_SCYTHE=weapon(0,28,1.45f,3600,"cronus_scythe");
        CHRONOS_SCYTHE=weapon(0,28,1.45f,3600);CRONUS_SCYTHE=CHRONOS_SCYTHE;
        CHAOS_ORB=weapon(1,32,1.55f,4000);
        ZEUS_THUNDERBOLT=weapon(2,20,1.65f,2200);
        POSEIDON_TRIDENT=weapon(3,22,1.50f,2400);
        HADES_BIDENT=weapon(4,24,1.35f,2400);
        OlympianAbilities.register();
        OlympianChronoParadox.register();
        OlympianWaterLift.register();
        OlympianCastPosePayload.register();
        OlympianExtraTechniques.register();
        OlympianRangedCombat.register();
        OlympianSpellVisualPayload.register();
        OlympianSeaControlPayload.register();
        DivineAscendantSystem.register();AionSounds.register();LegendaryReforged94.register();
        OlympianUnderworldGate.register(); ApeironSpatialGate.register();
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out->{for(Item w:ALL)out.accept(w);});
    }
    /** Stable motif index; returns -1 for unrelated items, even when absent/EMPTY. */
    public static int kind(ItemStack stack){if(stack.isEmpty())return -1;if(LEGACY_CRONUS_SCYTHE!=null&&stack.is(LEGACY_CRONUS_SCYTHE))return 0;for(int i=0;i<ALL.length;i++)if(ALL[i]!=null&&stack.is(ALL[i]))return i;return -1;}
    public static int heldKind(LivingEntity owner){int k=kind(owner.getMainHandItem());return k>=0?k:kind(owner.getOffhandItem());}
    static final class DivineWeapon extends Item{
        private final int kind;
        DivineWeapon(Properties p,int kind){super(p);this.kind=kind;}
        @Override public Component getName(ItemStack stack){return super.getName(stack).copy().withStyle(kind<2?ChatFormatting.RED:ChatFormatting.GOLD);}
        @Override public void postHurtEnemy(ItemStack stack,LivingEntity target,LivingEntity attacker){if(kind==1||kind==2)return;OlympianAbilities.onHit(stack,target,attacker,kind);stack.hurtAndBreak(1,attacker,EquipmentSlot.MAINHAND);}
        @Override public net.minecraft.world.InteractionResult use(net.minecraft.world.level.Level level,net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand){return OlympianAbilities.use(level,player,hand,kind);}
        @Override public void appendHoverText(ItemStack stack,TooltipContext c,TooltipDisplay d,Consumer<Component> out,TooltipFlag f){
            out.accept(Component.translatable(kind<2?"tooltip.everterra_next.olympian.mythic":"tooltip.everterra_next.olympian.legendary").withStyle(kind<2?ChatFormatting.RED:ChatFormatting.GOLD));
            out.accept(Component.translatable("tooltip.everterra_next."+IDS[kind]+".lore").withStyle(ChatFormatting.GRAY));
            if(kind==1||kind==2)out.accept(Component.translatable("tooltip.everterra_next.olympian.ranged",kind==1?32:20).withStyle(ChatFormatting.AQUA));
            if(kind<2){out.accept(Component.literal("V / B / R / Z / X — Skills; G — cycle pages").withStyle(ChatFormatting.AQUA));out.accept(Component.literal(kind==0?"Temporal Charge boosts power; no kills required.":"Primordial Instability rewards varied casts; no kills required.").withStyle(ChatFormatting.GRAY));return;}
            out.accept(Component.translatable("tooltip.everterra_next.olympian.cooldown_only").withStyle(ChatFormatting.AQUA));
            if(LegendaryReforged94.handles(kind)){
                String[] keys={"divine_primary","divine_alternate","temporal_paradox","divine_secondary","divine_ultimate"};
                for(int i=0;i<5;i++)out.accept(Component.empty().append(Component.keybind("key.everterra_next."+keys[i])).append(" - "+LegendaryReforged94.name(kind,i)+" ("+(LegendaryReforged94.cooldown(kind,i)/20)+"s)").withStyle(ChatFormatting.GOLD));
                if(kind==4)out.accept(Component.literal("Sneak + use while looking down: realm travel").withStyle(ChatFormatting.GRAY));
                return;
            }
            out.accept(Component.translatable("tooltip.everterra_next."+IDS[kind]+".primary",Component.keybind("key.everterra_next.divine_primary"),OlympianAbilities.cooldown(kind,false)/20).withStyle(ChatFormatting.GOLD));
            out.accept(Component.translatable("tooltip.everterra_next."+IDS[kind]+".alternate",Component.keybind("key.everterra_next.divine_alternate"),OlympianAbilities.cooldown(kind,true)/20).withStyle(ChatFormatting.LIGHT_PURPLE));
            if(kind==0){out.accept(Component.translatable("tooltip.everterra_next.chronos_scythe.paradox",Component.keybind("key.everterra_next.temporal_paradox")).withStyle(ChatFormatting.RED));out.accept(Component.translatable("tooltip.everterra_next.chronos_scythe.epoch",Component.keybind("key.everterra_next.divine_secondary")).withStyle(ChatFormatting.RED));out.accept(Component.translatable("tooltip.everterra_next.chronos_scythe.end",Component.keybind("key.everterra_next.divine_ultimate")).withStyle(ChatFormatting.RED));}
            if(kind==1){out.accept(Component.translatable("tooltip.everterra_next.chaos_orb.horizon",Component.keybind("key.everterra_next.temporal_paradox")).withStyle(ChatFormatting.RED));out.accept(Component.translatable("tooltip.everterra_next.chaos_orb.stellar",Component.keybind("key.everterra_next.divine_secondary")).withStyle(ChatFormatting.RED));out.accept(Component.translatable("tooltip.everterra_next.chaos_orb.seam",Component.keybind("key.everterra_next.divine_ultimate")).withStyle(ChatFormatting.RED));}
            if(kind==4)out.accept(Component.translatable("tooltip.everterra_next.hades_bident.gate",Component.keybind("key.everterra_next.temporal_paradox")).withStyle(ChatFormatting.RED));
            if(kind==3){out.accept(Component.translatable("tooltip.everterra_next.poseidon_trident.grasp",Component.keybind("key.everterra_next.temporal_paradox")).withStyle(ChatFormatting.AQUA));out.accept(Component.translatable("tooltip.everterra_next.poseidon_trident.waves",Component.keybind("key.everterra_next.divine_secondary")).withStyle(ChatFormatting.AQUA));}
        }
    }
}