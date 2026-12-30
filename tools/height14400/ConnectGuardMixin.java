package com.everterra.height14400.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ConnectScreen.class)
public abstract class ConnectGuardMixin {
    @Inject(method="startConnecting",at=@At("HEAD"),cancellable=true)
    private static void height14400$blockRemote(Screen parent,Minecraft mc,ServerAddress addr,ServerData data,boolean quick,TransferState transfer,CallbackInfo ci){
        mc.gui.setScreen(new DisconnectedScreen(parent,Component.literal("EverTerra Height14400"),Component.literal("This preview changes coordinate encoding. Multiplayer is disabled until a compatible handshake is implemented. Use singleplayer.")));
        ci.cancel();
    }
}

