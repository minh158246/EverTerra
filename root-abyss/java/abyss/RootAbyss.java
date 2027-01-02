package abyss;

import com.everterra.next.c9.*;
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
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import java.util.*;

public final class RootAbyss implements ModInitializer {
    public static EntityType<Nidhogg> DRAGON;
    public static EntityType<ScalePart> PLATE, JOINT;
    public static Block CRUST,ANCHOR,SCAR,WOUND,VEIN;
    public static final Map<String,SoundEvent> SOUNDS=new HashMap<>();
    public static final Map<String,Item> LOOT=new LinkedHashMap<>();
    public static final String WON="nidhoggDefeatedV1";
    public static Identifier id(String path){return Identifier.fromNamespaceAndPath("everterra_abyss",path);}
    private static Block block(String path,int light){
        var key=ResourceKey.create(Registries.BLOCK,id(path));
        var props=BlockBehaviour.Properties.of().strength(-1,3600000).pushReaction(PushReaction.IMMOVEABLE)
            .sound(SoundType.DEEPSLATE).lightLevel(s->light).setId(key);
        return Registry.register(BuiltInRegistries.BLOCK,key,new Block(props));
    }
    private static EntityType<ScalePart> part(String path,float size){
        var key=ResourceKey.create(Registries.ENTITY_TYPE,id(path));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE,key,EntityType.Builder.of(ScalePart::new,MobCategory.MISC)
                .noSave().noSummon().fireImmune().sized(size,size).clientTrackingRange(7).updateInterval(2).build(key));
    }
    public void onInitialize(){
        CRUST=block("root_crust",3);ANCHOR=block("root_anchor",10);SCAR=block("scarred_root",8);
        WOUND=block("corrupt_sap",8);VEIN=block("root_vein",4);
        PLATE=part("nidhogg_plate",3.35f);JOINT=part("nidhogg_joint",1.92f);
        var key=ResourceKey.create(Registries.ENTITY_TYPE,id("nidhogg"));
        DRAGON=Registry.register(BuiltInRegistries.ENTITY_TYPE,key,
            EntityType.Builder.of(Nidhogg::new,MobCategory.CREATURE).noSummon().fireImmune()
                .sized(1,1).clientTrackingRange(9).updateInterval(1).build(key));
        FabricDefaultAttributeRegistry.register(DRAGON,Mob.createMobAttributes().add(Attributes.MAX_HEALTH,960)
            .add(Attributes.KNOCKBACK_RESISTANCE,1).add(Attributes.MOVEMENT_SPEED,0));
        for(String cue:"ambient heartbeat roar bite root_break wing_flap burrow emerge gravewind hvergelmir ragnarok stagger death tail_rend root_slam malice_whisper root_collapse blood_siphon coil_grind descent_dive lastroot_charge lastroot_impact flood_impact breath_release spiral_gust".split(" ")){
            var sound=id("nidhogg_"+cue);
            SOUNDS.put(cue,Registry.register(BuiltInRegistries.SOUND_EVENT,sound,SoundEvent.createVariableRangeEvent(sound)));
        }
        for(String name:"nidhogg_fang rootheart_shard corpse_wing_fragment nidhogg_scale root_devourer_core".split(" ")){
            var k=ResourceKey.create(Registries.ITEM,id(name));
            LOOT.put(name,Registry.register(BuiltInRegistries.ITEM,k,new Item(new Item.Properties().setId(k).rarity(Rarity.EPIC))));
        }
        RootGear.register();
        CommandRegistrationCallback.EVENT.register((dispatcher,registry,env)->{
            var root=Commands.literal("nidhogg");
            for(String op:"enter leave skip awaken locate".split(" "))
                root.then(Commands.literal(op).executes(c->action(c.getSource().getPlayerOrException(),op,
                    Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(c.getSource()))));
            dispatcher.register(root);
        });
    }
    private static int say(ServerPlayer p,String line){p.sendSystemMessage(Component.literal(line));return 0;}
    public static Nidhogg find(ServerLevel l,BlockPos center){
        return l.getEntitiesOfClass(Nidhogg.class,new AABB(center).inflate(5),Entity::isAlive).stream().findFirst().orElse(null);
    }
    public static boolean inside(Vec3 p,Vec3 o){return Math.abs(p.y-o.y)<40&&p.subtract(o).horizontalDistanceSqr()<30*30;}
    static boolean travel(ServerPlayer p,ServerLevel l,BlockPos to,float yaw){
        if(!l.getBlockState(to.below()).isSolid()||!l.getBlockState(to).isAir()||!l.getBlockState(to.above()).isAir())return false;
        p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
        return p.teleportTo(l,to.getX()+.5,to.getY(),to.getZ()+.5,Set.of(),yaw,0,false);
    }
    public static int action(ServerPlayer p,String op,boolean admin){
        ServerLevel l=p.level();var w=C9World.of(l);
        if(w==null)return say(p,"The Abyss belongs to Nine Heavens.");
        var o=NiflheimChamber.center(w);var entry=o.offset(0,1,22);
        if(op.equals("locate")){
            if(!admin&&(w.state.unlocked(p.getUUID())&1)==0)return say(p,"Unlock Nether Root first.");
            say(p,"Niflheim Root Abyss • "+entry.toShortString());return 1;
        }
        if(op.equals("enter")){
            if(!admin&&((w.state.unlocked(p.getUUID())&1)==0||w.nodeAt(p.blockPosition())!=0))
                return say(p,"Stand by the unlocked Nether Root heart.");
            if(!l.getBlockState(o).is(SCAR)||!travel(p,l,entry,180))
                return say(p,"No safe Abyss here. Use a fresh Nine Heavens world.");
            say(p,"Niflheim Root Abyss • /nidhogg awaken • /nidhogg leave");return 1;
        }
        if(!inside(p.position(),Vec3.atBottomCenterOf(o.above())))return say(p,"Enter the Abyss first.");
        if(op.equals("leave")){
            l.getChunkAt(w.node(0));var landing=C9Travel.landing(w,l,0);
            if(landing==null||!travel(p,l,landing,0))return say(p,"Nether Root landing is obstructed.");
            return 1;
        }
        if(!l.hasChunkAt(o)||!l.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(o)))
            return say(p,"Wait for the central root.");
        var dragon=find(l,o);
        if(op.equals("skip")){
            if(dragon==null||!dragon.skipIntro())return say(p,"No introduction in progress.");
            return 1;
        }
        if(w.state.get(WON,0)!=0)return say(p,"Only the scar remains.");
        if(dragon!=null)return say(p,"The dragon is already awake.");
        if(!l.getBlockState(o).is(SCAR)||p.isSpectator())return say(p,"Face the root in person.");
        for(int[] v:NiflheimChamber.ROOTS){
            var pos=o.offset(v[0],2,v[1]);
            if(!l.hasChunkAt(pos)||!l.getBlockState(pos).is(ANCHOR))
                return say(p,"All four root anchors must be present. Wait for the chamber to load.");
        }
        dragon=DRAGON.create(l,EntitySpawnReason.TRIGGERED);
        if(dragon==null)return 0;
        dragon.setPos(Vec3.atBottomCenterOf(o.above()));
        if(!l.addFreshEntity(dragon))return 0;
        say(p,"The roots stir. /nidhogg skip");return 1;
    }
}
