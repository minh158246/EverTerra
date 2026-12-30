package com.everterra.next.c9.mixin;
import com.everterra.next.c9.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
@Mixin(ClientHandshakePacketListenerImpl.class)
abstract class C9LoginMixin {
    @Shadow @Final private Connection connection;
    @Inject(method="handleLoginFinished",at=@At("HEAD"),cancellable=true)
    private void c9$check(CallbackInfo ci){
        if(!connection.isMemoryConnection()&&!C9Client.consume((ClientHandshakePacketListenerImpl)(Object)this)){
            connection.disconnect(Component.literal("Missing matching EverTerra C9 height handshake. Connection blocked."));ci.cancel();
        }
    }
}
