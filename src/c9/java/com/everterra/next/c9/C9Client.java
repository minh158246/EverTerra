package com.everterra.next.c9;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginNetworking;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.network.FriendlyByteBuf;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import io.netty.buffer.Unpooled;
public final class C9Client implements ClientModInitializer {
    private static final Set<ClientHandshakePacketListenerImpl> confirmed=Collections.synchronizedSet(
        Collections.newSetFromMap(new WeakHashMap<>()));
    public static boolean consume(ClientHandshakePacketListenerImpl listener){return confirmed.contains(listener);}
    public void onInitializeClient(){
        C9WildlingRenderer.register();
        com.everterra.next.client.C9Horizon.register();
        ClientLoginNetworking.registerGlobalReceiver(C9.HELLO,(client,handler,buf,send)->{
            if(buf.readableBytes()!=4||buf.readInt()!=C9.PROTOCOL)return CompletableFuture.completedFuture(null);
            confirmed.add(handler);
            var reply=new FriendlyByteBuf(Unpooled.buffer());reply.writeInt(C9.PROTOCOL);
            return CompletableFuture.completedFuture(reply);
        });
    }
}
