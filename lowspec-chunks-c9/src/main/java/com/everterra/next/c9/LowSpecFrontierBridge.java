package com.everterra.next.c9;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.fabricmc.loader.api.FabricLoader;

/** Optional bridge to the P144.25 engine's existing, main-thread-only generation.
 * No new terrain algorithm, no forced chunks, no changes to save format. */
public final class LowSpecFrontierBridge {
    private LowSpecFrontierBridge(){}
    public static boolean supported(){
        return FabricLoader.getInstance().getModContainer("everterra_c9")
            .map(c->c.getMetadata().getVersion().getFriendlyString().equals("1.0.0-preview.144.25"))
            .orElse(false);
    }
    public static void check(ServerLevel level,int realm){
        var w=C9World.of(level);
        if(w==null || !Frontier.enabled(w) || realm<1||realm>9)
            throw new IllegalArgumentException("Use a supported Nine Heavens world with Frontier enabled, realm 1-9");
    }
    /** 1 = generated, 0 = already generated or inside the native central realm. */
    public static int prepare(ServerLevel level,LevelChunk chunk,int realm){
        check(level,realm);
        if(!level.getServer().isSameThread()||chunk.getLevel()!=level)
            throw new IllegalStateException("Realm preparation must stay on owning server thread");
        var w=C9World.of(level);
        int mask=1<<realm;
        if((Frontier.mask(chunk)&mask)!=0)return 0;
        int rx=chunk.getPos().getMinBlockX()-w.tree.x(), rz=chunk.getPos().getMinBlockZ()-w.tree.z();
        if(Math.hypot(rx+8,rz+8)<w.layout.settings.realmRadius()*.85-12)return 0;
        if(!Frontier.ensure(level,chunk,realm)||(Frontier.mask(chunk)&mask)==0)
            throw new IllegalStateException("Frontier did not finish an eligible column");
        return 1;
    }
}
