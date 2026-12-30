package com.everterra.next.mining;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;
import java.util.*;
import java.util.function.Consumer;

/** A single inventory item erects a sculpture from sectional baked blocks.
 * All model geometry and collision cuboids are local to their own cell; no oversized renderer,
 * invisible wall, block entity tick or fake display entities. */
public final class OlympianStatues {
    public enum God {
        ZEUS,POSEIDON,HADES,ATHENA,APOLLO,HERMES,HERA,HESTIA,ARES,ARTEMIS,HEPHAESTUS,APHRODITE,DEMETER,DIONYSUS,CHAOS,CRONUS,ANANKE,CHRONOS;
        public String id(){return "statue_"+name().toLowerCase(Locale.ROOT);}
    }
    public static final IntegerProperty PART=IntegerProperty.create("part",0,249);
    public static final IntegerProperty HADES_PART=IntegerProperty.create("part",0,769);
    public static final IntegerProperty CHAOS_PART=IntegerProperty.create("part",0,349);
    public static int partCapacity(God god){return god==God.HADES||god==God.CHRONOS?770:god==God.CHAOS?350:250;}
    public static int partId(BlockState state){return state.hasProperty(HADES_PART)?state.getValue(HADES_PART):state.hasProperty(CHAOS_PART)?state.getValue(CHAOS_PART):state.getValue(PART);}
    private static IntegerProperty partProperty(God god){return god==God.HADES||god==God.CHRONOS?HADES_PART:god==God.CHAOS?CHAOS_PART:PART;}
    private static final int[][] OUTER=outerOffsets();
    private static int[][] outerOffsets(){
        var result=new int[52][2];int i=0;
        for(int z=-3;z<=3;z++)for(int x=-5;x<=5;x++)
            if(Math.abs(x)>2||Math.abs(z)>2)result[i++]=new int[]{x,z};
        return result;
    }
    public static final EnumProperty<Direction> FACING=BlockStateProperties.HORIZONTAL_FACING;
    public static final int ANCHOR_PART=7;
    private static final Map<God,StatueBlock> BLOCKS=new EnumMap<>(God.class);
    private static final Map<God,StatueItem> ITEMS=new EnumMap<>(God.class);
    private static final ThreadLocal<Boolean> REMOVING=ThreadLocal.withInitial(()->false);
    // All statues share a player-wide 75s cooldown + a 180s deity-specific cooldown.
    // A server-scoped UUID key prevents bypass via statue relocation, dimension change,
    // death, logout or any of the repeated physical sections. Restart persistence is not required.
    public static final int PRAYER_GLOBAL_TICKS=1500,PRAYER_GOD_TICKS=3600;
    private record PrayerState(long global,EnumMap<God,Long> gods){}
    private static final WeakHashMap<MinecraftServer,Map<UUID,PrayerState>> PRAYERS=new WeakHashMap<>();
    public static long remainingPrayerTicks(ServerPlayer player,God god){
        var server=player.level().getServer();
        var map=PRAYERS.get(server);if(map==null)return 0;
        var state=map.get(player.getUUID());if(state==null)return 0;
        return Math.max(0,Math.max(state.global(),state.gods().getOrDefault(god,0L))-(long)server.getTickCount());
    }
    private static void buff(ServerPlayer p,Holder<MobEffect> effect,int seconds,int amplifier){p.addEffect(new MobEffectInstance(effect,seconds*20,amplifier));}
    private static String bless(ServerLevel l,ServerPlayer p,God god){
        return switch(god){
            case ZEUS->{buff(p,MobEffects.STRENGTH,35,1);buff(p,MobEffects.HASTE,25,0);yield "Strength II (35s) + Haste I (25s)";}
            case POSEIDON->{buff(p,MobEffects.WATER_BREATHING,90,0);buff(p,MobEffects.DOLPHINS_GRACE,45,0);yield "Water Breathing (90s) + Dolphin's Grace (45s)";}
            case HADES->{buff(p,MobEffects.INVISIBILITY,30,0);buff(p,MobEffects.NIGHT_VISION,65,0);yield "Invisibility (30s) + Night Vision (65s)";}
            case ATHENA->{buff(p,MobEffects.RESISTANCE,35,1);buff(p,MobEffects.HASTE,35,1);yield "Resistance II + Haste II (35s)";}
            case APOLLO->{buff(p,MobEffects.REGENERATION,24,0);buff(p,MobEffects.NIGHT_VISION,60,0);yield "Regeneration I (24s) + Night Vision (60s)";}
            case HERMES->{buff(p,MobEffects.SPEED,45,1);buff(p,MobEffects.JUMP_BOOST,40,0);buff(p,MobEffects.SLOW_FALLING,25,0);yield "Speed II (45s), Jump Boost (40s) + Slow Falling (25s)";}
            case HERA->{buff(p,MobEffects.ABSORPTION,45,1);buff(p,MobEffects.REGENERATION,25,0);yield "Absorption II (45s) + Regeneration I (25s)";}
            case HESTIA->{buff(p,MobEffects.FIRE_RESISTANCE,70,0);buff(p,MobEffects.SATURATION,2,0);yield "Fire Resistance (70s) + Saturation";}
            case ARES->{buff(p,MobEffects.STRENGTH,35,1);buff(p,MobEffects.RESISTANCE,25,0);yield "Strength II (35s) + Resistance I (25s)";}
            case ARTEMIS->{buff(p,MobEffects.NIGHT_VISION,70,0);buff(p,MobEffects.SPEED,40,0);yield "Night Vision (70s) + Speed I (40s)";}
            case HEPHAESTUS->{buff(p,MobEffects.FIRE_RESISTANCE,60,0);buff(p,MobEffects.HASTE,45,1);yield "Fire Resistance (60s) + Haste II (45s)";}
            case APHRODITE->{buff(p,MobEffects.REGENERATION,20,1);buff(p,MobEffects.LUCK,65,0);yield "Regeneration II (20s) + Luck I (65s)";}
            case DEMETER->{buff(p,MobEffects.SATURATION,3,0);buff(p,MobEffects.REGENERATION,28,0);yield "Saturation + Regeneration I (28s)";}
            case DIONYSUS->{buff(p,MobEffects.LUCK,60,1);buff(p,MobEffects.ABSORPTION,40,0);yield "Luck II (60s) + Absorption I (40s)";}
            case CRONUS,CHRONOS->{buff(p,MobEffects.RESISTANCE,45,1);buff(p,MobEffects.SLOW_FALLING,30,0);yield "Eternal Moment: Resistance II (45s) + Slow Falling (30s)";}
            case ANANKE->{buff(p,MobEffects.LUCK,60,1);buff(p,MobEffects.RESISTANCE,35,0);yield "Fatebound: Luck II (60s) + Resistance I (35s)";}
            case CHAOS->{
                int fate=l.getRandom().nextInt(3);
                if(fate==0){buff(p,MobEffects.STRENGTH,30,2);buff(p,MobEffects.WEAKNESS,12,0);yield "Void Fury: Strength III (30s), Weakness (12s)";}
                if(fate==1){buff(p,MobEffects.REGENERATION,20,1);buff(p,MobEffects.DARKNESS,8,0);yield "Astral Renewal: Regeneration II (20s), Darkness (8s)";}
                buff(p,MobEffects.SPEED,40,2);buff(p,MobEffects.MINING_FATIGUE,15,0);yield "Unbound Motion: Speed III (40s), Mining Fatigue (15s)";
            }
        };
    }
    private static InteractionResult pray(ServerLevel level,ServerPlayer p,God god,BlockPos pos,ItemStack offering){
        long left=remainingPrayerTicks(p,god);
        if(left>0){p.sendOverlayMessage(Component.literal("The gods are silent for "+((left+19)/20)+"s."));return InteractionResult.FAIL;}
        if(!offering.is(Items.GOLD_INGOT)){p.sendOverlayMessage(Component.literal("Offer one Gold Ingot to pray."));return InteractionResult.FAIL;}
        var server=level.getServer();long now=server.getTickCount();
        var map=PRAYERS.computeIfAbsent(server,k->new HashMap<>());
        // Remove fully expired UUIDs while processing an accepted prayer.
        map.entrySet().removeIf(e->e.getValue().global()<=now&&e.getValue().gods().values().stream().allMatch(t->t<=now));
        var prev=map.get(p.getUUID());var times=prev==null?new EnumMap<God,Long>(God.class):prev.gods();
        times.put(god,now+PRAYER_GOD_TICKS);map.put(p.getUUID(),new PrayerState(now+PRAYER_GLOBAL_TICKS,times));
        if(!p.isCreative())offering.shrink(1);
        String effect=bless(level,p,god);
        p.sendOverlayMessage(Component.literal((god==God.CRONUS?"CHRONOS":god.name())+" grants "+effect));
        level.sendParticles(god==God.CHAOS?ParticleTypes.PORTAL:ParticleTypes.ENCHANT,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,24,.55,.65,.55,.025);
        return InteractionResult.SUCCESS_SERVER;
    }
    private static int turn(Direction facing){return switch(facing){case EAST->1;case SOUTH->2;case WEST->3;default->0;};}
    public static Block block(God god){return BLOCKS.get(god);}
    public static Item item(God god){return ITEMS.get(god);}
    public static int parts(God god){return BLOCKS.get(god).parts.length;}
    public static void register(){
        long start=System.nanoTime();
        for(God god:God.values()){
            var id=Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,god.id());
            var key=ResourceKey.create(Registries.BLOCK,id);
            var props=BlockBehaviour.Properties.of().strength(4.5f,1200f).sound(SoundType.STONE).noOcclusion().dynamicShape().noLootTable().pushReaction(PushReaction.IMMOVEABLE).setId(key);
            var block=god==God.HADES||god==God.CHRONOS?new HadesStatueBlock(god,props):god==God.CHAOS?new ChaosStatueBlock(props):new StatueBlock(god,props);
            Registry.register(BuiltInRegistries.BLOCK,key,block);BLOCKS.put(god,block);
            var ikey=ResourceKey.create(Registries.ITEM,id);
            var item=new StatueItem(block,new Item.Properties().setId(ikey).useBlockDescriptionPrefix().stacksTo(16).rarity(Rarity.RARE));
            Registry.register(BuiltInRegistries.ITEM,ikey,item);ITEMS.put(god,item);
        }
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(o->{for(God god:God.values())if(god!=God.CRONUS)o.accept(item(god));});
        org.slf4j.LoggerFactory.getLogger("everterra_next/statues").info("STATUE REGISTER {} gods in {} ms",God.values().length,(System.nanoTime()-start)/1_000_000L);
    }
    private static int localX(int part){return part>=250?OUTER[(part-250)%52][0]:part%5-2;}
    private static int localZ(int part){return part>=250?OUTER[(part-250)%52][1]:part<150?part/5%3-1:((part-150)%10<5?-2:2);}
    private static int localY(int part){return part>=250?(part-250)/52:part<150?part/15:(part-150)/10;}
    private static int[] rotateOffset(int x,int z,Direction face){
        return switch(turn(face)){case 1->new int[]{-z,x};case 2->new int[]{-x,-z};case 3->new int[]{z,-x};default->new int[]{x,z};};
    }
    public static BlockPos partPosition(BlockPos anchor,int part,Direction face){
        var off=rotateOffset(localX(part),localZ(part),face);return anchor.offset(off[0],localY(part),off[1]);
    }
    public static BlockPos partPosition(BlockPos anchor,int part,Direction face,God god){
        if(god!=God.CHAOS||part<250)return partPosition(anchor,part,face);
        int i=part-250,x=(i%2==0?-3:3),z=(i%10)/2-2,y=i/10;
        var off=rotateOffset(x,z,face);return anchor.offset(off[0],y,off[1]);
    }
    public static BlockPos anchor(BlockPos partPos,BlockState state){
        if(state.hasProperty(CHAOS_PART)&&partId(state)>=250){
            int i=partId(state)-250;var off=rotateOffset(i%2==0?-3:3,(i%10)/2-2,state.getValue(FACING));
            return partPos.offset(-off[0],-i/10,-off[1]);
        }
        int part=partId(state);var off=rotateOffset(localX(part),localZ(part),state.getValue(FACING));
        return partPos.offset(-off[0],-localY(part),-off[1]);
    }
    public static BlockState partState(God god,int part,Direction face){
        return BLOCKS.get(god).defaultBlockState().setValue(partProperty(god),part).setValue(FACING,face);
    }
    /** Generation writes only to the current owner chunk. Call once per intersecting chunk.
     * anchor is the bottom pedestal centre (first block ABOVE the temple floor). */
    public static boolean place(WorldGenRegion world,BlockPos anchor,God god,Direction face){
        var block=BLOCKS.get(god);if(block==null||!face.getAxis().isHorizontal())return false;
        var owner=world.getCenter();boolean changed=false;
        for(int part:block.parts){
            BlockPos p=partPosition(anchor,part,face,god);
            if((p.getX()>>4)!=owner.x()||(p.getZ()>>4)!=owner.z()||p.getY()<world.getMinY()||p.getY()>=world.getMaxY())continue;
            changed|=world.setBlock(p,partState(god,part,face),Block.UPDATE_CLIENTS,0);
        }
        return changed;
    }
    public static boolean place(ServerLevel level,BlockPos anchor,God god,Direction face,Player placer){
        var block=BLOCKS.get(god);if(block==null||!face.getAxis().isHorizontal())return false;
        // Pre-flight every physical segment. Never consume the stack or partly assemble when blocked.
        if(!Block.canSupportCenter(level,anchor.below(),Direction.UP))return false;
        for(int part:block.parts){
            var p=partPosition(anchor,part,face,god);
            if(!level.isInWorldBounds(p)||!level.hasChunkAt(p)||!level.getWorldBorder().isWithinBounds(p))return false;
            var old=level.getBlockState(p);
            if(!old.isAir()||!level.getFluidState(p).isEmpty())return false;
            if(!level.isUnobstructed(partState(god,part,face),p,placer==null?CollisionContext.empty():CollisionContext.of(placer)))return false;
        }
        List<BlockPos> written=new ArrayList<>();
        for(int part:block.parts){
            var p=partPosition(anchor,part,face,god);
            if(!level.setBlock(p,partState(god,part,face),Block.UPDATE_CLIENTS,0)){
                REMOVING.set(true);
                try{for(var done:written)level.setBlock(done,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS,0);}
                finally{REMOVING.set(false);}
                return false;
            }written.add(p);
        }
        return true;
    }
    /** All generated statue boxes have integer coordinates in one 16x16x16 cell.
     *  Fill their exact union once. Repeated Shapes.or optimized the full shape for
     *  every tiny cuboid and blocked both client and dedicated-server startup.
     *  Preserve the original union path for any future out-of-grid source geometry. */
    static VoxelShape exactCollision(int[][] boxes,int turn){
        if(boxes.length==0)return Shapes.empty();
        for(var b:boxes)if(b.length!=6||b[0]<0||b[1]<0||b[2]<0||b[3]>16||b[4]>16||b[5]>16||b[0]>=b[3]||b[1]>=b[4]||b[2]>=b[5])return legacyCollision(boxes,turn);
        var grid=new BitSetDiscreteVoxelShape(16,16,16);
        int occupied=0;
        for(var b:boxes){
            int x1=b[0],y1=b[1],z1=b[2],x2=b[3],y2=b[4],z2=b[5];
            int[] r=switch(turn){
                case 1->new int[]{16-z2,x1,16-z1,x2};
                case 2->new int[]{16-x2,16-z2,16-x1,16-z1};
                case 3->new int[]{z1,16-x2,z2,16-x1};
                default->new int[]{x1,z1,x2,z2};
            };
            for(int x=r[0];x<r[2];x++)for(int y=y1;y<y2;y++)for(int z=r[1];z<r[3];z++)
                if(!grid.isFull(x,y,z)){grid.fill(x,y,z);occupied++;}
        }
        if(occupied==0)return Shapes.empty();
        if(occupied==4096)return Shapes.block();
        return new CubeVoxelShape(grid);
    }
    private static VoxelShape legacyCollision(int[][] boxes,int turn){
        VoxelShape shape=Shapes.empty();
        for(var b:boxes){
            int x1=b[0],y1=b[1],z1=b[2],x2=b[3],y2=b[4],z2=b[5];
            int[] r=switch(turn){
                case 1->new int[]{16-z2,x1,16-z1,x2};
                case 2->new int[]{16-x2,16-z2,16-x1,16-z1};
                case 3->new int[]{z1,16-x2,z2,16-x1};
                default->new int[]{x1,z1,x2,z2};
            };
            shape=Shapes.or(shape,Block.box(r[0],y1,r[1],r[2],y2,r[3]));
        }
        return shape.optimize();
    }
    public static class StatueBlock extends Block {
        private final God god;
        private final int[] parts;
        private final VoxelShape[][] shapes;
        StatueBlock(God god,Properties props){
            super(props);this.god=god;this.shapes=new VoxelShape[4][partCapacity(god)];
            registerDefaultState(stateDefinition.any().setValue(partProperty(god),ANCHOR_PART).setValue(FACING,Direction.NORTH));
            int[][][] geometry=OlympianStatueGeometry.boxes(god);
            ArrayList<Integer> used=new ArrayList<>();
            for(int i=0;i<geometry.length;i++){
                if(geometry[i].length>0)used.add(i);
                for(int t=0;t<4;t++){
                    // Isolated flat-world combat capture only. Never active in a normal launch.
                    if(Boolean.getBoolean("everterra.alpha.headOnly")&&Boolean.getBoolean("everterra.alpha.lightweightStatues")){
                        shapes[t][i]=geometry[i].length==0?Shapes.empty():Shapes.block();
                        continue;
                    }
                    shapes[t][i]=exactCollision(geometry[i],t);
                }
            }
            parts=used.stream().mapToInt(Integer::intValue).toArray();
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(PART,FACING);}
        @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){
            if(shapes==null)return Shapes.block();
            var shape=shapes[turn(state.getValue(FACING))][partId(state)];return shape==null?Shapes.empty():shape;
        }
        @Override protected VoxelShape getCollisionShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){return getShape(state,world,pos,context);}
        @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
            if(player instanceof ServerPlayer p){
                long left=remainingPrayerTicks(p,god);
                p.sendOverlayMessage(Component.literal(left>0?"The gods are silent for "+((left+19)/20)+"s.":"Offer one Gold Ingot to receive "+god.name()+"'s blessing."));
            }return InteractionResult.SUCCESS;
        }
        @Override protected InteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
            if(!stack.is(Items.GOLD_INGOT))return InteractionResult.TRY_WITH_EMPTY_HAND;
            if(level instanceof ServerLevel server&&player instanceof ServerPlayer p)return pray(server,p,god,pos,stack);
            return InteractionResult.SUCCESS;
        }
        @Override protected void affectNeighborsAfterRemoval(BlockState state,ServerLevel level,BlockPos pos,boolean moved){
            super.affectNeighborsAfterRemoval(state,level,pos,moved);
            if(REMOVING.get()||level.getBlockState(pos).is(this))return;
            var anchor=OlympianStatues.anchor(pos,state);var face=state.getValue(FACING);
            REMOVING.set(true);
            try{
                for(int part:parts){
                    var p=partPosition(anchor,part,face,god);
                    if(p.equals(pos)||!level.hasChunkAt(p))continue;
                    var s=level.getBlockState(p);
                    if(s.is(this)&&partId(s)==part&&s.getValue(FACING)==face)
                        level.setBlock(p,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS,0);
                }
            }finally{REMOVING.set(false);}
        }
        @Override public void playerDestroy(ServerLevel level,ServerPlayer player,BlockPos pos,BlockState state,BlockEntity entity,ItemStack tool){
            super.playerDestroy(level,player,pos,state,entity,tool);
            // All cells have no vanilla loot table. A normal player break yields exactly one complete sculpture item.
            if(!player.isCreative())Block.popResource(level,pos,new ItemStack(item(god)));
        }
    }
    private static final class HadesStatueBlock extends StatueBlock {
        HadesStatueBlock(God god,Properties props){super(god,props);}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(HADES_PART,FACING);}
    }
    private static final class ChaosStatueBlock extends StatueBlock {
        ChaosStatueBlock(Properties props){super(God.CHAOS,props);}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(CHAOS_PART,FACING);}
    }
    private static final class StatueItem extends BlockItem {
        private final StatueBlock statue;
        StatueItem(StatueBlock b,Item.Properties props){super(b,props);statue=b;}
        @Override public InteractionResult place(BlockPlaceContext context){
            var player=context.getPlayer();var world=context.getLevel();
            if(player==null||!context.canPlace())return InteractionResult.FAIL;
            if(!(world instanceof ServerLevel level))return InteractionResult.SUCCESS;
            if(!OlympianStatues.place(level,context.getClickedPos(),statue.god,context.getHorizontalDirection().getOpposite(),player)){
                if(player instanceof ServerPlayer sp)sp.sendOverlayMessage(Component.literal(statue.god==God.CHRONOS?"Chronos needs a solid floor and an empty 11 x 7 x 10 space.":statue.god==God.HADES?"Hades needs a solid floor and an empty 11 x 7 x 10 space.":statue.god==God.CHAOS?"Chaos needs a solid floor and an empty 7 x 5 x 10 space.":"A statue needs a solid floor and an empty 5 x 5 x 10 space."));
                return InteractionResult.FAIL;
            }
            context.getItemInHand().consume(1,player);
            level.playSound(null,context.getClickedPos(),SoundEvents.STONE_PLACE,SoundSource.BLOCKS,1f,.75f);
            return InteractionResult.SUCCESS_SERVER;
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext context,TooltipDisplay display,Consumer<Component> out,TooltipFlag flag){
            out.accept(Component.literal("Monument â€¢ 5 Ã— 5 Ã— 10 blocks"));
            out.accept(Component.literal("Place on solid ground. Break any section to collect the statue."));
            out.accept(Component.literal("Offer one Gold Ingot for a divine blessing."));
        }
    }
}

