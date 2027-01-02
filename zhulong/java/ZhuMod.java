package bell;
import com.everterra.next.c9.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.*;
import net.minecraft.world.level.saveddata.*;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.phys.*;
import com.mojang.serialization.Codec;

public final class ZhuMod implements ModInitializer{
    public static Identifier id(String s){return Identifier.fromNamespaceAndPath("zhulong",s);}
    static EntityType<Dragon> BOSS;
    static EntityType<Contact> PART;
    static final String[] STATUS="solar_mark night_seal deep_winter scorching_season windbound red_rain_brand eclipse_fracture nine_darkness torchburn".split(" ");
    static final int[] HUES={0xffc653,0x5e132e,0xadd6ee,0xed7022,0xd6e9e3,0xac2531,0x8c4d30,0x371e51,0xfc9234};
    static final List<Holder<MobEffect>> SIGNS=new ArrayList<>();
    static final Map<String,SoundEvent> SOUNDS=new HashMap<>();
    static float health,damage,shake;
    static int effectTicks,quality;
    static boolean debug;
    static final Properties props=new Properties();
    static float option(String key,float def,float lo,float hi){
        try{float v=Float.parseFloat(props.getProperty(key));return Float.isFinite(v)?Math.clamp(v,lo,hi):def;}
        catch(Exception e){return def;}
    }
    static class Sign extends MobEffect{Sign(int hue){super(MobEffectCategory.HARMFUL,hue);}}
    public static final class Trial extends SavedData{
        static final SavedDataType<Trial> KEY=new SavedDataType<>(id("sanctum"),Trial::new,Codec.STRING.xmap(Trial::new,s->s.state),DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
        String state;
        Trial(){this("");} Trial(String s){state=s;}
        void set(String s){state=s;setDirty();}
        public static Trial of(ServerLevel l){return l.getDataStorage().computeIfAbsent(KEY);}
    }
    static int tell(ServerPlayer p,String s){p.sendSystemMessage(Component.literal(s));return 0;}
    static BlockPos center(ServerLevel l){var w=C9World.of(l);return w==null?null:BellMountain.center(w);}
    static int travel(ServerPlayer p,boolean leave){
        var l=p.level();var w=C9World.of(l);
        if(w==null||p.isSpectator()||p.isPassenger()||!p.isAlive())return tell(p,"Use a new Nine Heavens world.");
        if(!p.isCreative()&&((w.state.unlocked(p.getUUID())&8)==0||w.state.last(p.getUUID())!=3))return tell(p,"Reach Taixu first.");
        if(leave?p.blockPosition().distSqr(center(l))>149*149:!p.isCreative()&&w.nodeAt(p.blockPosition())!=3)
            return tell(p,leave?"You are outside Chung Son.":"Stand at the Taixu Heart.");
        BlockPos to=leave?w.node(3):center(l).offset(0,1,35);
        l.getChunkAt(to);
        if(leave)to=C9Travel.landing(w,l,3);
        if(to==null||!l.getWorldBorder().isWithinBounds(to)||!l.getBlockState(to.below()).isSolid()||!l.getBlockState(to).isAir()||!l.getBlockState(to.above()).isAir())
            return tell(p,"Landing obstructed or island missing. Check your world version.");
        p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
        return p.teleportTo(l,to.getX()+.5,to.getY(),to.getZ()+.5,Set.of(),180,0,false)?1:0;
    }
    static int awaken(ServerPlayer p){
        var l=p.level();var b=center(l);if(b==null||p.isSpectator()||p.blockPosition().distSqr(b)>49||!l.getBlockState(b.above()).is(Blocks.BELL))return 0;
        var trial=Trial.of(l);if(!trial.state.isEmpty())return tell(p,trial.state.equals("won")?"The Torch rests.":"The sky is already awake.");
        var z=BOSS.create(l,EntitySpawnReason.TRIGGERED);if(z==null)return 0;
        z.setPos(Vec3.atBottomCenterOf(b.above()));z.init();
        if(!l.addFreshEntity(z))return 0;trial.set(z.getStringUUID());z.sound("wake_up_from_mount_zhong");return 1;
    }
    public void onInitialize(){
        var path=FabricLoader.getInstance().getConfigDir().resolve("zhulong.properties");
        try{
            if(Files.notExists(path))Files.writeString(path,"health=1200\ndamage=1\neffectTicks=90\nshake=0.45\nquality=1\ndebug=false\n",StandardOpenOption.CREATE_NEW);
            try(var in=Files.newInputStream(path)){props.load(in);}
        }catch(java.io.IOException e){System.err.println(e);}
        health=option("health",1200,300,6000);damage=option("damage",1,.1f,3);effectTicks=(int)option("effectTicks",90,0,400);
        shake=option("shake",.45f,0,1);quality=(int)option("quality",1,0,2);debug=Boolean.parseBoolean(props.getProperty("debug","false"));
        var key=ResourceKey.create(Registries.ENTITY_TYPE,id("zhulong_boss"));
        BOSS=Registry.register(BuiltInRegistries.ENTITY_TYPE,key,EntityType.Builder.of(Dragon::new,MobCategory.CREATURE)
            .sized(.1f,.1f).fireImmune().noSummon().clientTrackingRange(13).updateInterval(1).build(key));
        var part=ResourceKey.create(Registries.ENTITY_TYPE,id("zhulong_scale"));
        PART=Registry.register(BuiltInRegistries.ENTITY_TYPE,part,EntityType.Builder.of(Contact::new,MobCategory.MISC)
            .sized(4.1f,4.1f).noSave().noSummon().fireImmune().clientTrackingRange(11).updateInterval(1).build(part));
        FabricDefaultAttributeRegistry.register(BOSS,Mob.createMobAttributes().add(Attributes.MAX_HEALTH,1024).add(Attributes.ARMOR,14)
            .add(Attributes.KNOCKBACK_RESISTANCE,1).add(Attributes.FOLLOW_RANGE,100));
        for(int i=0;i<STATUS.length;i++)SIGNS.add(Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,id(STATUS[i]),new Sign(HUES[i])));
        for(var a:Art.ALL)for(var k:List.of(a.key(),a.key()+"_strike"))SOUNDS.put(k,Registry.register(BuiltInRegistries.SOUND_EVENT,id(k),SoundEvent.createFixedRangeEvent(id(k),115)));
        UseBlockCallback.EVENT.register((player,level,hand,hit)->{
            if(hand==InteractionHand.MAIN_HAND&&player instanceof ServerPlayer p&&level.getBlockState(hit.getBlockPos()).is(Blocks.BELL)){
                var b=center(p.level());if(b!=null&&b.above().equals(hit.getBlockPos()))awaken(p);
            }
            return InteractionResult.PASS;
        });
        CommandRegistrationCallback.EVENT.register((d,r,e)->{
            var root=Commands.literal("zhulong");
            for(var op:List.of("enter","leave","locate","awaken"))root.then(Commands.literal(op).executes(c->{
                var p=c.getSource().getPlayerOrException();
                if(op.equals("locate")){var o=center(p.level());return tell(p,o==null?"Nine Heavens required.":"Bell Mountain • Taixu • "+o.toShortString());}
                return op.equals("awaken")?awaken(p):travel(p,op.equals("leave"));
            }));
            if(debug){
                var test=Commands.literal("test").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
                for(var a:Art.ALL)if(a.skill())test.then(Commands.literal(a.key()).executes(c->{
                    var p=c.getSource().getPlayerOrException();
                    var w=p.level().getEntitiesOfClass(Dragon.class,p.getBoundingBox().inflate(96)).stream().findFirst().orElse(null);
                    if(w==null)return 0;w.start(a,p);return 1;
                }));
                root.then(test);
            }
            d.register(root);
        });
    }
}
