package com.everterra.next.mining;

import com.everterra.next.EverTerraNext;
import com.everterra.next.worldgen.PenglaiStructureWorld;
import com.everterra.next.worldgen.PenglaiWorld;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.stats.Stats;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.phys.BlockHitResult;
import java.util.*;
import java.util.function.Consumer;

/** The three sanctuaries exchange actual minerals for distinct seals.
 * Natural altar states cannot be reproduced by survival placement. */
public final class PenglaiRelicsWorld {
    public static Block ORE,ALTAR,CLOUDJADE_BLOCK;
    public static Item SHARD,PEARL,ELIXIR;
    public static final Item[] SEALS=new Item[3];
    public static final BooleanProperty NATURAL=BooleanProperty.create("natural");
    public static final IntegerProperty ISLAND=IntegerProperty.create("island",0,2);
    private static final Map<ServerPlayer,Long> WARD=new WeakHashMap<>();
    public static final int PEARL_COOLDOWN=600,WARD_DURATION=240;
    public static final int EXCHANGE_COST=3;
    private static Identifier id(String path){return Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,path);}
    private static Item plain(String path,Rarity rarity){var k=ResourceKey.create(Registries.ITEM,id(path));return Registry.register(BuiltInRegistries.ITEM,k,new Item(new Item.Properties().setId(k).rarity(rarity)));}
    private static Block block(String path,java.util.function.Function<BlockBehaviour.Properties,Block> builder,BlockBehaviour.Properties p){
        var k=ResourceKey.create(Registries.BLOCK,id(path));var i=ResourceKey.create(Registries.ITEM,id(path));
        var b=Registry.register(BuiltInRegistries.BLOCK,k,builder.apply(p.setId(k)));Registry.register(BuiltInRegistries.ITEM,i,new BlockItem(b,new Item.Properties().setId(i).useBlockDescriptionPrefix()));return b;
    }
    public static void register(){
        ORE=block("cloudjade_ore",p->new DropExperienceBlock(UniformInt.of(1,3),p),BlockBehaviour.Properties.of().strength(3.6f,6f).requiresCorrectToolForDrops().sound(SoundType.STONE).lightLevel(s->2));
        CLOUDJADE_BLOCK=block("cloudjade_block",Block::new,BlockBehaviour.Properties.of().strength(3f,6f).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(s->3));
        ALTAR=block("sanctuary_altar",SanctuaryAltar::new,BlockBehaviour.Properties.of().strength(4f,1200f).requiresCorrectToolForDrops().sound(SoundType.STONE).lightLevel(s->s.getValue(NATURAL)?7:2));
        SHARD=plain("cloudjade_shard",Rarity.UNCOMMON);
        SEALS[0]=plain("penglai_seal",Rarity.RARE);SEALS[1]=plain("fangzhang_seal",Rarity.RARE);SEALS[2]=plain("yingzhou_seal",Rarity.RARE);
        var pk=ResourceKey.create(Registries.ITEM,id("tideward_pearl"));PEARL=Registry.register(BuiltInRegistries.ITEM,pk,new TidewardPearl(new Item.Properties().setId(pk).durability(80).repairable(SHARD).rarity(Rarity.RARE)));
        var ek=ResourceKey.create(Registries.ITEM,id("longevity_elixir"));ELIXIR=Registry.register(BuiltInRegistries.ITEM,ek,new LongevityElixir(new Item.Properties().setId(ek).stacksTo(16).rarity(Rarity.UNCOMMON)));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(o->{o.accept(ORE);o.accept(CLOUDJADE_BLOCK);o.accept(ALTAR);});
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(o->{o.accept(SHARD);for(var seal:SEALS)o.accept(seal);});
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(o->o.accept(PEARL));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(o->o.accept(ELIXIR));
        var eligible=BiomeSelectors.includeByKey(ResourceKey.create(Registries.BIOME,id("penglai_celestial_peaks")),ResourceKey.create(Registries.BIOME,id("penglai_fangzhang_cliffs")),ResourceKey.create(Registries.BIOME,id("penglai_cloud_terraces")));
        if(!com.everterra.next.ModuleRuntime.world())eligible=BiomeSelectors.tag(net.minecraft.tags.TagKey.create(Registries.BIOME,Identifier.parse("minecraft:is_mountain")));
        BiomeModifications.addFeature(eligible,GenerationStep.Decoration.UNDERGROUND_ORES,ResourceKey.create(Registries.PLACED_FEATURE,id("ore_cloudjade")));
    }
    public static final class SanctuaryAltar extends Block{
        SanctuaryAltar(BlockBehaviour.Properties props){super(props);registerDefaultState(stateDefinition.any().setValue(NATURAL,false).setValue(ISLAND,0));}
        @Override protected float getDestroyProgress(BlockState state,Player player,net.minecraft.world.level.BlockGetter level,BlockPos pos){return state.getValue(NATURAL)&&!player.isCreative()?0:super.getDestroyProgress(state,player,level,pos);}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(NATURAL,ISLAND);}
        @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
            if(level instanceof ServerLevel&&player instanceof ServerPlayer p)p.sendOverlayMessage(Component.translatable(state.getValue(NATURAL)?"message.everterra_next.sanctuary.offer":"message.everterra_next.sanctuary.inert",EXCHANGE_COST));
            return InteractionResult.SUCCESS;
        }
        @Override protected InteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
            if(!state.getValue(NATURAL))return InteractionResult.TRY_WITH_EMPTY_HAND;
            if(!stack.is(SHARD))return InteractionResult.TRY_WITH_EMPTY_HAND;
            if(stack.getCount()<EXCHANGE_COST){if(player instanceof ServerPlayer p)p.sendOverlayMessage(Component.translatable("message.everterra_next.sanctuary.offer",EXCHANGE_COST));return InteractionResult.FAIL;}
            if(!(level instanceof ServerLevel server)||!(player instanceof ServerPlayer sp))return InteractionResult.SUCCESS;
            if(!player.isCreative())stack.shrink(EXCHANGE_COST);
            ItemStack seal=new ItemStack(SEALS[state.getValue(ISLAND)]);
            if(!player.getInventory().add(seal))server.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(server,player.getX(),player.getY()+.3,player.getZ(),seal));
            PenglaiSpiritPayload.send(server,sp,PenglaiSpiritPayload.ALTAR,new Vec3(pos.getX()+.5,pos.getY()+1.1,pos.getZ()+.5),Vec3.ZERO,state.getValue(ISLAND),70);
            server.playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,1.15f,.75f);
            sp.sendOverlayMessage(Component.translatable("message.everterra_next.sanctuary.accepted"));
            return InteractionResult.SUCCESS_SERVER;
        }
    }
    public static boolean warded(ServerPlayer player){return WARD.getOrDefault(player,0L)>player.level().getGameTime();}
    public static final class TidewardPearl extends Item{
        TidewardPearl(Properties p){super(p);}
        @Override public InteractionResult use(Level level,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);if(player.getCooldowns().isOnCooldown(stack))return InteractionResult.FAIL;
            if(!(level instanceof ServerLevel server)||!(player instanceof ServerPlayer sp))return InteractionResult.SUCCESS;
            if(!level.dimension().equals(Level.OVERWORLD)){sp.sendOverlayMessage(Component.translatable("message.everterra_next.pearl.overworld"));return InteractionResult.FAIL;}
            var found=PenglaiStructureWorld.nearest(server,sp.blockPosition(),-1,32768);
            boolean wet=player.isInWater()||player.getVehicle() instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat;
            if(found==null&&!wet){sp.sendOverlayMessage(Component.translatable("message.everterra_next.pearl.no_sanctuary"));return InteractionResult.FAIL;}
            if(found!=null){int dx=found.x()-sp.getBlockX(),dz=found.z()-sp.getBlockZ();sp.sendOverlayMessage(Component.translatable("message.everterra_next.pearl.bearing",PenglaiStructureWorld.displayName(found.kind()),found.x(),found.y(),found.z(),(int)Math.hypot(dx,dz)));}
            WARD.put(sp,server.getGameTime()+WARD_DURATION);
            sp.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,WARD_DURATION,0,true,false));
            if(wet){
                sp.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE,WARD_DURATION,0,true,false));
                sp.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,80,0,true,false));
            }
            Vec3 bearing=found==null?Vec3.ZERO:new Vec3(found.x()-sp.getX(),0,found.z()-sp.getZ()).normalize();
            PenglaiSpiritPayload.send(server,sp,PenglaiSpiritPayload.PEARL,sp.position(),bearing,0,WARD_DURATION);
            server.playSound(null,sp.blockPosition(),SoundEvents.CONDUIT_ACTIVATE,SoundSource.PLAYERS,.85f,1.2f);
            player.getCooldowns().addCooldown(stack,PEARL_COOLDOWN);if(!player.isCreative())stack.hurtAndBreak(1,player,hand);
            player.awardStat(Stats.ITEM_USED.get(this));return InteractionResult.SUCCESS_SERVER;
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext c,TooltipDisplay d,Consumer<Component> out,TooltipFlag f){
            out.accept(Component.translatable("tooltip.everterra_next.pearl.guide"));out.accept(Component.translatable("tooltip.everterra_next.pearl.ward"));out.accept(Component.translatable("tooltip.everterra_next.pearl.cooldown"));
        }
    }
    public static final class LongevityElixir extends Item{
        LongevityElixir(Properties p){super(p);}
        @Override public InteractionResult use(Level level,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(player.getCooldowns().isOnCooldown(stack))return InteractionResult.FAIL;
            if(!(level instanceof ServerLevel server))return InteractionResult.SUCCESS;
            player.heal(4);
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION,160,1,true,false));
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,600,0,true,false));
            player.getCooldowns().addCooldown(stack,1200);
            if(!player.isCreative()){stack.shrink(1);var bottle=new ItemStack(Items.GLASS_BOTTLE);if(!player.getInventory().add(bottle))server.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(server,player.getX(),player.getY()+.3,player.getZ(),bottle));}
            if(player instanceof ServerPlayer sp){
                PenglaiSpiritPayload.send(server,sp,PenglaiSpiritPayload.ELIXIR,sp.position(),Vec3.ZERO,0,92);
                server.playSound(null,sp.blockPosition(),SoundEvents.BEACON_POWER_SELECT,SoundSource.PLAYERS,.75f,1.35f);
            }
            player.awardStat(Stats.ITEM_USED.get(this));return InteractionResult.SUCCESS_SERVER;
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext c,TooltipDisplay d,Consumer<Component> out,TooltipFlag f){out.accept(Component.translatable("tooltip.everterra_next.longevity_elixir"));}
    }
}


