package com.everterra.next.c9;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;

// Share the local landmark only when it is in sight. No search queries or chunk tickets.
public record C9View(int x,int z,int offset,int ground,int transit) implements CustomPacketPayload {
    public static final Type<C9View> TYPE=new Type<>(C9.id("tree_horizon"));
    public static final StreamCodec<FriendlyByteBuf,C9View> CODEC=new StreamCodec<>(){
        public C9View decode(FriendlyByteBuf b){return new C9View(b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt());}
        public void encode(FriendlyByteBuf b,C9View p){b.writeInt(p.x).writeInt(p.z).writeInt(p.offset).writeInt(p.ground).writeInt(p.transit);}
    };
    public Type<C9View> type(){return TYPE;}
    public static void send(C9World w,ServerPlayer p,int transit){
        var tree=w.tree;
        boolean near=tree.squared(p.getBlockX(),p.getBlockZ())<=4608L*4608;
        boolean distantRealm=Frontier.enabled(w)&&w.layout.realm(p.getBlockY())>0;
        if((near||distantRealm)&&ServerPlayNetworking.canSend(p,TYPE))
            ServerPlayNetworking.send(p,new C9View(tree.x(),tree.z(),w.layout.settings.c9_y_origin_offset(),tree.ground(),near?transit:20));
    }
}
