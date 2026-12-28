package com.everterra.next.mining;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.function.Consumer; import java.util.Map; import java.util.WeakHashMap; import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents; import net.minecraft.world.level.block.state.StateDefinition; import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Kunlun electrical ore and lightning-invoking relic. The sparks are client-side
 * decoration, not invisible damage. Stormvein is provisionally placed in high mountain biomes. */
public final class StormveinWorld {
    public static Block ORE;
    public static Item SHARD, DECREE;
    public static final int DECREE_COOLDOWN=100, DECREE_DELAY=30, ARC_THREAD_COOLDOWN=40, ARC_THREAD_RANGE=12; private record PendingStrike(java.util.UUID caster,Vec3 target,long at){} private static final Map<ServerLevel,java.util.List<PendingStrike>> PENDING=new WeakHashMap<>(); private static final Map<net.minecraft.world.entity.LivingEntity,Long> MARKS=new WeakHashMap<>();
    public static final BooleanProperty NATURAL=BooleanProperty.create("natural"); private static final Map<ServerPlayer,Long> NEXT_STRIKE=new WeakHashMap<>(); private StormveinWorld(){}
    private static Identifier id(String p){return Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,p);}
    public static void register(){
        var bk=ResourceKey.create(Registries.BLOCK,id("stormvein_ore"));
        var ik=ResourceKey.create(Registries.ITEM,id("stormvein_ore"));
        ORE=Registry.register(BuiltInRegistries.BLOCK,bk,new StormveinOre(BlockBehaviour.Properties.of()
            .strength(4.2f,6f).requiresCorrectToolForDrops().sound(SoundType.STONE).lightLevel(s->5).setId(bk)));
        Registry.register(BuiltInRegistries.ITEM,ik,new BlockItem(ORE,new Item.Properties().setId(ik).useBlockDescriptionPrefix()));
        var sk=ResourceKey.create(Registries.ITEM,id("stormshard"));
        SHARD=Registry.register(BuiltInRegistries.ITEM,sk,new Item(new Item.Properties().setId(sk).rarity(Rarity.UNCOMMON)));
        var dk=ResourceKey.create(Registries.ITEM,id("thunder_decree"));
        DECREE=Registry.register(BuiltInRegistries.ITEM,dk,new ThunderDecree(new Item.Properties().setId(dk).durability(64).repairable(SHARD).rarity(Rarity.RARE).attributes(net.minecraft.world.item.component.ItemAttributeModifiers.builder().add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,new net.minecraft.world.entity.ai.attributes.AttributeModifier(id("skybreaker_melee"),5,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND).add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED,new net.minecraft.world.entity.ai.attributes.AttributeModifier(id("skybreaker_speed"),-2.4,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND).build())));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(o->o.accept(ORE));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(o->o.accept(SHARD));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(o->o.accept(DECREE));
        ServerTickEvents.END_LEVEL_TICK.register(StormveinWorld::tickHazards); ServerTickEvents.END_LEVEL_TICK.register(StormveinWorld::tickCast); net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((target,source,base,taken,blocked)->{if(!blocked&&taken>0&&source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)&&source.getEntity() instanceof ServerPlayer caster&&caster.getMainHandItem().is(DECREE)){MARKS.put(target,caster.level().getGameTime()+100);LegendarySounds.mark(caster,target.position());KunlunRelicVisualPayload.send(caster.level(),KunlunRelicVisualPayload.STORM_MARK,target.getId(),target.position(),target.position().subtract(caster.position()),1.0f,0,KunlunRelicVisualPayload.ARCANE,100);}}); BiomeModifications.addFeature(com.everterra.next.ModuleRuntime.world()?BiomeSelectors.includeByKey(ResourceKey.create(Registries.BIOME,id("kunlun_thunder_valley"))):BiomeSelectors.tag(net.minecraft.tags.TagKey.create(Registries.BIOME,Identifier.parse("minecraft:is_mountain"))),GenerationStep.Decoration.UNDERGROUND_ORES,
            ResourceKey.create(Registries.PLACED_FEATURE,id("ore_stormvein_mountain")));
    }
    public static final class StormveinOre extends DropExperienceBlock {
        StormveinOre(BlockBehaviour.Properties props){super(UniformInt.of(2,5),props); registerDefaultState(stateDefinition.any().setValue(NATURAL,false));} @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(NATURAL);}
        @Override public void animateTick(BlockState state,Level level,BlockPos pos,RandomSource random){
            if(random.nextInt(3)!=0)return;
            Direction d=Direction.getRandom(random);
            if(!level.getBlockState(pos.relative(d)).isAir())return;
            double x=pos.getX()+.5+d.getStepX()*.53, y=pos.getY()+.5+d.getStepY()*.53, z=pos.getZ()+.5+d.getStepZ()*.53;
            double dx=d.getStepX()*(.35+random.nextDouble()*.45),dy=d.getStepY()*(.35+random.nextDouble()*.45),dz=d.getStepZ()*(.35+random.nextDouble()*.45);
            for(int i=0;i<9;i++){
                double f=i/8.0, j=(random.nextDouble()-.5)*.17;
                level.addParticle(ParticleTypes.ELECTRIC_SPARK,x+dx*f+(d.getStepX()==0?j:0),y+dy*f+(d.getStepY()==0?j:0),z+dz*f+(d.getStepZ()==0?j:0),0,.005,0);
            }
        }
    }
    public static final class ThunderDecree extends Item {
        ThunderDecree(Properties p){super(p);}
        @Override public InteractionResult use(Level level,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(player.getCooldowns().isOnCooldown(stack))return InteractionResult.FAIL;
            if(!(level instanceof ServerLevel server))return InteractionResult.SUCCESS;
            if(!(player instanceof ServerPlayer sp))return InteractionResult.FAIL;
            if(player.isShiftKeyDown())return arcThread(server,sp,stack,hand);
            if(level.dimension()!=Level.OVERWORLD){sp.sendOverlayMessage(Component.translatable("message.everterra_next.thunder_decree.overworld"));return InteractionResult.FAIL;}
            Vec3 target;
            
            {
                HitResult hit=player.pick(24,1,false);
                Vec3 start=player.getEyePosition(), view=player.getViewVector(1), end=start.add(view.scale(24));
                if(hit.getType()==HitResult.Type.BLOCK)end=hit.getLocation();
                var entityHit=net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(player,start,end,player.getBoundingBox().expandTowards(view.scale(24)).inflate(1),e->e instanceof net.minecraft.world.entity.LivingEntity && e.isPickable()&&!e.isSpectator(),start.distanceToSqr(end));
                if(entityHit!=null)target=entityHit.getEntity().position();
                else if(hit instanceof BlockHitResult block&&hit.getType()==HitResult.Type.BLOCK)target=Vec3.atBottomCenterOf(block.getBlockPos().above());
                else {sp.sendOverlayMessage(Component.translatable("message.everterra_next.thunder_decree.target"));return InteractionResult.FAIL;}
            }
            if(!server.canSeeSky(BlockPos.containing(target))){
                sp.sendOverlayMessage(Component.translatable("message.everterra_next.thunder_decree.sky"));return InteractionResult.FAIL;
            }
            var pending=PENDING.computeIfAbsent(server,k->new java.util.ArrayList<>());
            if(pending.size()>=128)return InteractionResult.FAIL;
            pending.add(new PendingStrike(sp.getUUID(),target,server.getGameTime()+DECREE_DELAY));
            Vec3 heading=target.subtract(sp.getEyePosition());
            KunlunRelicVisualPayload.send(server,KunlunRelicVisualPayload.DECREE_AIM,-1,target,heading,3.0f,0,KunlunRelicVisualPayload.ARCANE,DECREE_DELAY);
            KunlunRelicVisualPayload.send(server,KunlunRelicVisualPayload.DECREE_CAST,sp.getId(),sp.position(),heading,1.15f,0,KunlunRelicVisualPayload.ARCANE,18);
            LegendarySounds.play(server,target,"skybreaker.thunder_decree.cast",.94f);
            player.getCooldowns().addCooldown(stack,DECREE_COOLDOWN); player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED,60,0,true,false));
            if(!player.isCreative())stack.hurtAndBreak(1,player,hand);
            player.awardStat(Stats.ITEM_USED.get(this));
            return InteractionResult.SUCCESS_SERVER;
        }
        /** A weak directed current brands a visible foe without summoning a
         * real bolt, so it works underground but never charges Heavenstorm. */
        private InteractionResult arcThread(ServerLevel level,ServerPlayer p,ItemStack stack,InteractionHand hand){
            if(!p.isAlive()||p.isSpectator())return InteractionResult.FAIL;
            Vec3 start=p.getEyePosition(),d=p.getViewVector(1),end=start.add(d.scale(ARC_THREAD_RANGE));
            HitResult block=p.pick(ARC_THREAD_RANGE,1,false);
            if(block.getType()==HitResult.Type.BLOCK)end=block.getLocation();
            var hit=net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p,start,end,
                    p.getBoundingBox().expandTowards(d.scale(ARC_THREAD_RANGE)).inflate(1),
                    e->e instanceof net.minecraft.world.entity.LivingEntity le&&e.isPickable()&&OlympianAbilities.valid(p,le),
                    start.distanceToSqr(end));
            if(hit==null||!(hit.getEntity() instanceof net.minecraft.world.entity.LivingEntity target)
                    ||hit.getLocation().distanceToSqr(start)>ARC_THREAD_RANGE*ARC_THREAD_RANGE){
                p.sendOverlayMessage(Component.translatable("message.everterra_next.thunder_decree.thread_target"));
                return InteractionResult.FAIL;
            }
            if(!target.hurtServer(level,level.damageSources().indirectMagic(p,p),4f))return InteractionResult.FAIL;
            Vec3 from=start.add(d.scale(.30)).add(0,-.22,0),delta=hit.getLocation().subtract(from);
            KunlunRelicVisualPayload.send(level,KunlunRelicVisualPayload.ORE_ARC,-1,from,delta,(float)delta.length(),0,KunlunRelicVisualPayload.ARCANE,12);
            if(target.isAlive()){
                MARKS.put(target,level.getGameTime()+100);
                KunlunRelicVisualPayload.send(level,KunlunRelicVisualPayload.STORM_MARK,target.getId(),target.position(),target.position().subtract(p.position()),1.0f,0,KunlunRelicVisualPayload.ARCANE,100);
            }
            LegendarySounds.play(level,start,"skybreaker.arc_thread.cast",.62f);
            LegendarySounds.play(level,hit.getLocation(),"skybreaker.arc_thread.impact",.76f);
            p.getCooldowns().addCooldown(stack,ARC_THREAD_COOLDOWN);
            if(!p.isCreative())stack.hurtAndBreak(1,p,hand);
            p.awardStat(Stats.ITEM_USED.get(this));
            return InteractionResult.SUCCESS_SERVER;
        }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,Consumer<Component> out,TooltipFlag flag){
            out.accept(Component.translatable("tooltip.everterra_next.thunder_decree.cast"));
            out.accept(Component.translatable("tooltip.everterra_next.thunder_decree.delay"));
            out.accept(Component.translatable("tooltip.everterra_next.thunder_decree.cooldown",DECREE_COOLDOWN/20)); out.accept(Component.translatable("tooltip.everterra_next.thunder_decree.mark"));out.accept(Component.translatable("tooltip.everterra_next.thunder_decree.speed"));out.accept(Component.translatable("tooltip.everterra_next.thunder_decree.thread",ARC_THREAD_RANGE,ARC_THREAD_COOLDOWN/20));
        }
    }
    public static float lightningDamage(net.minecraft.world.entity.Entity entity,float original){
        if(!(entity instanceof net.minecraft.world.entity.LivingEntity living))return original;
        Long until=MARKS.remove(living);
        if(until==null||until<=entity.level().getGameTime())return original;
        if(entity.level() instanceof ServerLevel level){KunlunRelicVisualPayload.send(level,KunlunRelicVisualPayload.MARK_CLEAR,entity.getId(),entity.position(),Vec3.ZERO,.1f,0,0,1);
            LegendarySounds.play(level,entity.position(),"skybreaker.storm_mark.discharge",.7f);}
        return original+3f;
    }
    private static void tickCast(ServerLevel level){
        var list=PENDING.get(level);
        if(list==null||list.isEmpty())return;
        long now=level.getGameTime();
        var it=list.iterator();
        while(it.hasNext()){
            var spell=it.next();Vec3 p=spell.target();BlockPos block=BlockPos.containing(p);
            if(!level.hasChunkAt(block)){it.remove();continue;}
            if(now>=spell.at()){
                ServerPlayer caster=level.players().stream().filter(e->e.getUUID().equals(spell.caster())).findFirst().orElse(null);
                if(caster!=null&&level.canSeeSky(block)&&summon(level,caster,p))
                    LegendarySounds.play(level,p,"skybreaker.thunder_decree.impact",.9f);
                it.remove();continue;
            }
        }
        if(list.isEmpty())PENDING.remove(level);
    }
    /** No chunk-wide random lightning: only active near an exposed natural ore vein.
     * Buried ore starts discharging after a mining face is opened. Player-placed ore stays inert. */
    private static void tickHazards(ServerLevel level){
        long now=level.getGameTime();
        if(now%20!=0||level.dimension()!=Level.OVERWORLD)return;
        for(ServerPlayer player:level.players()){
            if(player.isCreative()||player.isSpectator()||!player.isAlive())continue;
            BlockPos p=player.blockPosition();
            if(p.getY()<88){NEXT_STRIKE.remove(player);continue;}
            BlockPos vein=findExposedNatural(level,p);
            if(vein==null){NEXT_STRIKE.remove(player);continue;}
            Long next=NEXT_STRIKE.get(player);
            if(next==null){NEXT_STRIKE.put(player,now+30);warn(level,vein);continue;}
            if(now<next)continue;
            NEXT_STRIKE.put(player,now+80+level.getRandom().nextInt(81));
            pulse(level,player,vein);
        }
    }
    public static BlockPos findExposedNatural(ServerLevel l,BlockPos p){
        BlockPos found=null;double best=64;
        for(BlockPos v:BlockPos.betweenClosed(p.offset(-7,-5,-7),p.offset(7,5,7))){
            double d=v.distSqr(p);
            if(d>=best||!l.hasChunkAt(v))continue;
            BlockState s=l.getBlockState(v);
            if(!s.is(ORE)||!s.getValue(NATURAL))continue;
            boolean exposed=false;
            for(Direction face:Direction.values())if(l.getBlockState(v.relative(face)).isAir()){exposed=true;break;}
            if(!exposed)continue;
            best=d;found=v.immutable();
        }
        return found;
    }
    private static void warn(ServerLevel level,BlockPos ore){
        com.everterra.next.worldgen.WorldSounds.oreHazard(level,ore);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,ore.getX()+.5,ore.getY()+.5,ore.getZ()+.5,18,.5,.5,.5,.04);
    }
    public static boolean pulse(ServerLevel server,ServerPlayer victim,BlockPos ore){
        warn(server,ore);
        boolean direct=ore.distSqr(victim.blockPosition())<=16||server.getRandom().nextFloat()<.4;
        if(direct){
            if(server.canSeeSky(victim.blockPosition()))return summon(server,null,victim.position());
            // Underground arc along the ore face: real lightning damage and the same absorption hook.
            var bolt=net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(server,EntitySpawnReason.TRIGGERED);
            if(bolt==null)return false; ((LightningStyle)bolt).everterra$setArcane(true);
            Vec3 start=Vec3.atCenterOf(ore),end=victim.position().add(0,1,0);
            KunlunRelicVisualPayload.send(server,KunlunRelicVisualPayload.ORE_ARC,-1,start,end.subtract(start),(float)start.distanceTo(end),0,KunlunRelicVisualPayload.ARCANE,12);
            victim.thunderHit(server,bolt);
            return true;
        }
        BlockPos near=ore.offset(server.getRandom().nextInt(7)-3,0,server.getRandom().nextInt(7)-3);
        int y=server.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,near.getX(),near.getZ());
        return summon(server,null,Vec3.atBottomCenterOf(new BlockPos(near.getX(),y,near.getZ())));
    }
    public static boolean summon(ServerLevel server,ServerPlayer cause,Vec3 target){
        var bolt=net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(server,EntitySpawnReason.TRIGGERED);
        if(bolt==null)return false; ((LightningStyle)bolt).everterra$setArcane(true);
        bolt.snapTo(target);
        if(cause!=null)bolt.setCause(cause);
        boolean created=server.addFreshEntity(bolt);
        if(created&&cause!=null)KunlunRelicVisualPayload.send(server,KunlunRelicVisualPayload.DECREE_HIT,-1,target,target.subtract(cause.position()),4.05f,0,KunlunRelicVisualPayload.ARCANE,28);
        return created;
    }
}

