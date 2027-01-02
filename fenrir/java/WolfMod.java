package wolf;
import com.mojang.serialization.Codec;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.saveddata.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.util.datafix.DataFixTypes;

public final class WolfMod implements ModInitializer{
    public static EntityType<Fenrir> WOLF;
    static EntityType<Contact> PART;
    public static Block SEAL,RUNE,LIT;
    static final Map<String,SoundEvent> SOUNDS=new HashMap<>();
    public static final Map<String,Item> ITEMS=new LinkedHashMap<>();
    static final String[] DROPS="divine_fang heart_of_vanargandr gleipnir_remnant rune_of_ragnarok god_eaters_claw primordial_wolf_hide".split(" ");
    static final String[] LEGEND={"Footfall of a cat","Beard of a woman","Roots of a mountain","Sinews of a bear","Breath of a fish","Spittle of a bird"};
    static final Item[] OFFER={Items.FEATHER,Items.STRING,Items.IRON_INGOT,Items.LEATHER,Items.PRISMARINE_SHARD,Items.GOLD_INGOT};
    public static Identifier id(String s){return Identifier.fromNamespaceAndPath("fenrir",s);}
    static class Trial extends SavedData{
        static final SavedDataType<Trial> TYPE=new SavedDataType<>(id("binding"),Trial::new,Codec.STRING.xmap(Trial::new,t->t.bound),DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
        String bound;
        Trial(){this("");}
        Trial(String s){bound=s;}
        static Trial of(ServerLevel l){return l.getDataStorage().computeIfAbsent(TYPE);}
        void set(String s){bound=s;setDirty();}
        boolean occupied(){return !bound.isEmpty()&&!bound.startsWith("runes:");}
        int bits(){return bound.startsWith("runes:")?Integer.parseInt(bound.substring(6)):0;}
        void light(int i){set("runes:"+(bits()|1<<i));}
    }
    static int say(ServerPlayer p,String s){p.sendSystemMessage(Component.literal(s));return 0;}
    static final class Stone extends Block {
        Stone(Properties props){super(props);}
        @Override protected InteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
            if(p instanceof ServerPlayer sp)offer(sp,pos,stack);
            return InteractionResult.SUCCESS;
        }
        @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player p,BlockHitResult hit){
            if(p instanceof ServerPlayer sp)offer(sp,pos,ItemStack.EMPTY);
            return InteractionResult.SUCCESS;
        }
    }
    static int offer(ServerPlayer p,BlockPos pos,ItemStack stack){
        ServerLevel l=p.level();var o=Midgard.center(l);
        if(o==null||p.isSpectator()||p.blockPosition().distSqr(pos)>64)return 0;
        var trial=Trial.of(l);
        if(trial.occupied())return say(p,"The prison has opened.");
        if(pos.equals(o))return open(p,false);
        int i=Lyngvi.near(pos.getX()-o.getX(),pos.getZ()-o.getZ());
        if(i<0||!pos.equals(o.offset(Lyngvi.STONES[i][0],1,Lyngvi.STONES[i][1])))return 0;
        if(l.getBlockState(pos).is(LIT)){trial.light(i);return say(p,"Bound • "+LEGEND[i]);}
        if(!l.getBlockState(pos).is(RUNE))return 0;
        if(Config.COST!=0&&(!stack.is(OFFER[i])||stack.getCount()<Config.COST))
            return say(p,LEGEND[i]+" • "+Config.COST+" × "+new ItemStack(OFFER[i]).getHoverName().getString());
        if(!l.setBlock(pos,LIT.defaultBlockState(),3))return 0;
        trial.light(i);
        if(!p.isCreative())stack.shrink(Config.COST);
        l.playSound(null,pos,SOUNDS.get("tension"),SoundSource.BLOCKS,2,.8f+i*.062f);
        say(p,"Bound • "+LEGEND[i]+" • "+Integer.bitCount(trial.bits())+"/6"+(trial.bits()==63?" • Return to the centre.":""));
        return 1;
    }
    public static int open(ServerPlayer p,boolean force){
        var l=p.level();var o=Midgard.center(l);
        if(o==null||p.blockPosition().distSqr(o)>196||p.isSpectator())return 0;
        var t=Trial.of(l);
        if(t.occupied()||!l.getBlockState(o).is(SEAL)||!l.areEntitiesLoaded(ChunkPos.pack(o)))return say(p,"The prison is sealed or already open.");
        if(!force&&t.bits()!=63)return say(p,"Awaken all six binding stones on the island. "+Integer.bitCount(t.bits())+"/6");
        var w=WOLF.create(l,EntitySpawnReason.TRIGGERED);
        if(w==null)return 0;
        w.begin(o,l);if(!l.addFreshEntity(w))return 0;
        t.set(w.getStringUUID());return 1;
    }
    static Block stone(String name,int light){
        var key=ResourceKey.create(Registries.BLOCK,id(name));
        return Registry.register(BuiltInRegistries.BLOCK,key,new Stone(BlockBehaviour.Properties.of().setId(key)
            .strength(-1f,3600000f).pushReaction(PushReaction.IMMOVEABLE).lightLevel(s->light).noLootTable()));
    }
    static void sound(String name){
        var key=id(name);SOUNDS.put(name,Registry.register(BuiltInRegistries.SOUND_EVENT,key,SoundEvent.createFixedRangeEvent(key,110)));
    }
    public void onInitialize(){
        var k=ResourceKey.create(Registries.ENTITY_TYPE,id("fenrir"));
        WOLF=Registry.register(BuiltInRegistries.ENTITY_TYPE,k,EntityType.Builder.of(Fenrir::new,MobCategory.CREATURE)
            .sized(5,7).clientTrackingRange(14).updateInterval(1).fireImmune().build(k));
        var part=ResourceKey.create(Registries.ENTITY_TYPE,id("contact"));
        PART=Registry.register(BuiltInRegistries.ENTITY_TYPE,part,EntityType.Builder.of(Contact::new,MobCategory.MISC)
            .sized(3.4f,3.4f).noSave().noSummon().fireImmune().clientTrackingRange(12).updateInterval(1).build(part));
        FabricDefaultAttributeRegistry.register(WOLF,Mob.createMobAttributes().add(Attributes.MAX_HEALTH,1024)
            .add(Attributes.ARMOR,30).add(Attributes.ARMOR_TOUGHNESS,20).add(Attributes.KNOCKBACK_RESISTANCE,.86).add(Attributes.FOLLOW_RANGE,180));
        SEAL=stone("prison",4);RUNE=stone("stone",1);LIT=stone("lit_stone",15);
        for(var m:Move.ALL)if(m.skill())for(String step:List.of("wind","strike","impact","echo"))sound(m.id()+"_"+step);
        for(String cue:"breathe growl alert snarl hunt walk run gallop snow rock landing open close bite claw tail drag tension crack stretch shatter howl winter phase_two phase_three fetter_snap trench_grind eclipse odin end death heart".split(" "))sound(cue);
        for(String name:"divine_fang heart_of_vanargandr gleipnir_remnant rune_of_ragnarok god_eaters_claw primordial_wolf_hide vanargandr fetter_compass mantle".split(" ")){
            var key=ResourceKey.create(Registries.ITEM,id(name));
            var prop=new Item.Properties().setId(key).rarity(Rarity.RARE);
            if(!name.equals("fetter_compass"))prop.stacksTo(1);
            if(name.equals("mantle"))prop.humanoidArmor(net.minecraft.world.item.equipment.ArmorMaterials.NETHERITE,net.minecraft.world.item.equipment.ArmorType.CHESTPLATE)
                .component(net.minecraft.core.component.DataComponents.EQUIPPABLE,net.minecraft.world.item.equipment.Equippable.builder(EquipmentSlot.CHEST)
                    .setAsset(ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID,id("mantle"))).build());
            if(name.equals("vanargandr"))prop.sword(ToolMaterial.NETHERITE,13,-2.9f);
            ITEMS.put(name,Registry.register(BuiltInRegistries.ITEM,key,new Relic(prop,name)));
        }
        VanargandrSkill.register();
        CommandRegistrationCallback.EVENT.register((d,r,e)->{
            var root=Commands.literal("fenrir");
            for(var op:List.of("enter","leave","locate"))root.then(Commands.literal(op).executes(c->{
                var p=c.getSource().getPlayerOrException();
                if(op.equals("locate")){
                    var o=Midgard.center(p.level());
                    return say(p,o==null?"Use the Fetter Compass from Midgard or the Overworld.":"Lyngvi • "+o.toShortString());
                }
                int ok=Midgard.go(p,op.equals("leave"));
                if(ok==0)say(p,"Start on solid ground in the Overworld or at Midgard's heart.");
                return ok;
            }));
            if(Config.DEBUG){
                var test=Commands.literal("test").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
                test.then(Commands.literal("awaken").executes(c->open(c.getSource().getPlayerOrException(),true)));
                for(var m:Move.ALL)if(m.skill()||m.breakFree())test.then(Commands.literal(m.id()).executes(c->{
                    var p=c.getSource().getPlayerOrException();
                    var w=p.level().getEntitiesOfClass(Fenrir.class,p.getBoundingBox().inflate(200)).stream().findFirst().orElse(null);
                    if(w==null)return 0;
                    w.start(m,p);return 1;
                }));
                root.then(test);
            }
            d.register(root);
        });
    }
}

