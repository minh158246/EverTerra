package com.everterra.next.c9;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;

// Share the local landmark only when it is in sight. No search queries or chunk tickets.
public record C9View(int x,int z,int offset,int ground,int transit) implements CustomPacketPayload {
    // Preserve the original five-int packet. Original events are -1, 0, 1 and 20.
    private static final int BEARER=64;
    private static final int MYTHIC=128;
    public boolean mythic(){return transit>=MYTHIC-1;}
    private int original(){return transit-(mythic()?MYTHIC:0);}
    public boolean bearer(){return original()>=BEARER-1;}
    public int event(){return bearer()?original()-BEARER:original();}
    public static final Type<C9View> TYPE=new Type<>(C9.id("tree_horizon"));
    public static final StreamCodec<FriendlyByteBuf,C9View> CODEC=new StreamCodec<>(){
        public C9View decode(FriendlyByteBuf b){return new C9View(b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt());}
        public void encode(FriendlyByteBuf b,C9View p){b.writeInt(p.x).writeInt(p.z).writeInt(p.offset).writeInt(p.ground).writeInt(p.transit);}
    };
    public Type<C9View> type(){return TYPE;}
    public static void send(C9World w,ServerPlayer p,int transit){
        var tree=w.tree;
        boolean near=tree.squared(p.getBlockX(),p.getBlockZ())<=4608L*4608;
        // Always sync the sky-band origin in a Nine Heavens world, including far surface
        // or a spectator relog in a gap. The tree mesh still has its own distance cap.
        if(ServerPlayNetworking.canSend(p,TYPE))
            ServerPlayNetworking.send(p,new C9View(tree.x(),tree.z(),w.layout.settings.c9_y_origin_offset(),tree.ground(),
                (near?transit:20)+(w.realmBearer?BEARER:0)+(w.mythic.enabled?MYTHIC:0)));
    }
}
