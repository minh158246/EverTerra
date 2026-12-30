package com.everterra.next.c9;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
public final class C9NetworkServer implements DedicatedServerModInitializer {
    ServerPlayer player;int stage=0,ticks=0;boolean passed=false;
    public void onInitializeServer(){
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->{
            if(handler.player.getGameProfile().name().equals("C9NetQA")){
                player=handler.player;stage=1;ticks=0;
                System.out.println("C9 NETWORK real client joined after handshake");
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(s->{if(player!=null&&stage>0)try{tick(s);}catch(Throwable e){System.err.println("C9 NETWORK FAIL "+e);e.printStackTrace();s.halt(false);}});
        ServerPlayConnectionEvents.DISCONNECT.register((handler,s)->{
            if(player!=null&&handler.player.getUUID().equals(player.getUUID())){
                if(passed)System.out.println("C9 NETWORK SERVER PASS");
                else System.err.println("C9 NETWORK FAIL disconnected before travel complete");
                s.halt(false);
            }
        });
    }
    void tick(MinecraftServer server){
        if(++ticks>2400)throw new IllegalStateException("network progress timeout stage "+stage);
        var l=player.level();var w=C9World.of(l);
        if(w==null)return;
        if(stage==1){
            var node=w.node(-1);l.getChunkSource().addTicketWithRadius(net.minecraft.server.level.TicketType.ENDER_PEARL,new net.minecraft.world.level.ChunkPos(node.getX()>>4,node.getZ()>>4),1);
            if(!l.hasChunkAt(node))return;
            w.state.put("last:"+player.getUUID(),-1);
            if(C9Travel.land(w,player,-1)){stage=2;ticks=0;System.out.println("C9 NETWORK Heart ready "+node);}
        }else if(stage==2&&w.nodeAt(player.blockPosition())==2){stage=3;ticks=0;System.out.println("C9 NETWORK MIDGARD PASS "+player.blockPosition());}
        else if(stage==3&&w.nodeAt(player.blockPosition())==-1){stage=4;ticks=0;passed=true;System.out.println("C9 NETWORK RETURN PASS "+player.blockPosition());}
    }
}