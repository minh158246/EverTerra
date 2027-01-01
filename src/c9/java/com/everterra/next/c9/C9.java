package com.everterra.next.c9;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import io.netty.buffer.Unpooled;
import java.io.IOException;

public final class C9 implements ModInitializer {
    public static Block SEAL,HEART,APERTURE,SHRINE,VAULT,BARK,ROOT_BARK,CROWN_BARK,SAPWOOD,ECHO;
    public static Item COMPASS,FRAGMENT;
    public static NineHeavens layout;
    static final Identifier HELLO=id("c9_height_14400_v1");
    static final int PROTOCOL=0x09184144;
    static Identifier id(String key){return Identifier.parse("everterra_next:"+key);}
    private static Block register(String name,int light){
        var key=ResourceKey.create(Registries.BLOCK,id(name));
        var block=new Block(BlockBehaviour.Properties.of().strength(-1,3600000).pushReaction(PushReaction.IMMOVEABLE)
            .noLootTable().sound(SoundType.AMETHYST).lightLevel(s->light).setId(key));
        return Registry.register(BuiltInRegistries.BLOCK,key,block);
    }
    private static Block treeMaterial(String name){
        var key=ResourceKey.create(Registries.BLOCK,id(name));
        var block=new Block(BlockBehaviour.Properties.of().strength(4.5f,12).sound(SoundType.WOOD).noLootTable().setId(key));
        return Registry.register(BuiltInRegistries.BLOCK,key,block);
    }
    @Override public void onInitialize(){
        C9Materials.register();
        C9Residents.register();
        C9Wildling.register();
        try{layout=NineHeavens.load(FabricLoader.getInstance().getConfigDir().resolve("everterra-c9.json"));}
        catch(IOException e){throw new IllegalStateException("C9 settings",e);}
        SEAL=register("celestial_seal",6);HEART=register("yggdrasil_heart",15);
        APERTURE=register("yggdrasil_aperture",9);SHRINE=register("norn_sigil",13);VAULT=register("root_vault",8);
        BARK=treeMaterial("world_tree_bark");ROOT_BARK=treeMaterial("nether_root_bark");
        CROWN_BARK=treeMaterial("crown_bark");SAPWOOD=treeMaterial("living_sapwood");ECHO=register("world_root_echo",9);C9Sounds.init();
        var ck=ResourceKey.create(Registries.ITEM,id("norn_compass"));
        COMPASS=Registry.register(BuiltInRegistries.ITEM,ck,new Item(new Item.Properties().stacksTo(1).setId(ck)){
            @Override public InteractionResult use(Level l,Player a,InteractionHand hand){
                if(a instanceof ServerPlayer p)C9Travel.compass(p);
                return InteractionResult.SUCCESS;
            }
        });
        var fk=ResourceKey.create(Registries.ITEM,id("world_root_fragment"));
        FRAGMENT=Registry.register(BuiltInRegistries.ITEM,fk,new Item(new Item.Properties().setId(fk)));
        ServerLifecycleEvents.SERVER_STARTED.register(s->C9World.open(s.overworld(),layout));
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{C9Travel.clear();C9World.close(s.overworld());});
        Frontier.register();
        ServerTickEvents.END_LEVEL_TICK.register(C9Travel::tick);
        C9Vaults.register();
        C9ExpeditionInteraction.register();
        UseBlockCallback.EVENT.register((player,l,hand,hit)->{
            BlockPos pos=hit.getBlockPos();var b=l.getBlockState(pos).getBlock();
            if(Boolean.getBoolean("c9.auditNetwork")&&player instanceof ServerPlayer&&b==HEART)
                System.out.println("C9 NETWORK SERVER HEART CLICK "+pos+" player="+player.blockPosition()+" hand="+hand);
            if(b==ECHO){
                if(player instanceof ServerPlayer p&&hand==InteractionHand.MAIN_HAND&&!p.isSpectator())C9Discovery.interact(p,pos);
                return InteractionResult.SUCCESS;
            }
            if(b==VAULT){
                if(player instanceof ServerPlayer p&&hand==InteractionHand.MAIN_HAND&&!p.isSpectator())C9Vaults.interact(p,pos);
                return InteractionResult.SUCCESS;
            }
            if(b!=HEART&&b!=SHRINE&&b!=APERTURE)return InteractionResult.PASS;
            if(player instanceof ServerPlayer p&&hand==InteractionHand.MAIN_HAND&&!p.isSpectator())
                C9Travel.interact(p,pos,b==SHRINE);
            return InteractionResult.SUCCESS;
        });
        PayloadTypeRegistry.clientboundPlay().register(C9View.TYPE,C9View.CODEC);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,s)->C9Travel.disconnect(handler.player.getUUID()));
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer,newPlayer,alive)->{
            C9Travel.disconnect(oldPlayer.getUUID());
            var w=C9World.of(newPlayer.level());
            if(w!=null){C9ChaosTravel.reset(w,newPlayer.getUUID());if(w.layout.realm(newPlayer.getBlockY())<0)w.state.put("last:"+newPlayer.getUUID(),-1);}
        });
        C9Travel.commands();
        C9ChaosTravel.register();
        ServerLoginConnectionEvents.QUERY_START.register((handler,server,sender,sync)->{
            var buf=new FriendlyByteBuf(Unpooled.buffer());buf.writeInt(PROTOCOL);sender.sendPacket(HELLO,buf);
        });
        ServerLoginNetworking.registerGlobalReceiver(HELLO,(server,handler,ok,buf,sync,sender)->{
            if(!ok||buf==null||buf.readableBytes()!=4||buf.readInt()!=PROTOCOL)
                handler.disconnect(Component.literal("Requires EverTerra C9 P144 (24/16/24)."));
        });
    }
}
