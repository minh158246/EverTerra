package com.everterra.next.c9.mixin;
import com.everterra.next.c9.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.everterra.next.worldgen.OlympianMiniBossSites;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;

@Mixin(OlympianMiniBossSites.class)
abstract class C9CourtsMixin {
    @Inject(method="at",at=@At("HEAD"),cancellable=true)
    private static void c9$site(ServerLevel l,BlockPos pos,CallbackInfoReturnable<OlympianMiniBossSites.Site> cb){
        C9World w=C9World.of(l);
        if(w==null)return;
        int id=w.layout.realm(pos.getY());
        if(w.mythic.enabled){
            if(id==6){var poseidon=w.mythic.poseidon();if(poseidon!=null&&poseidon.contains(pos,8)&&poseidon.generated(l)){cb.setReturnValue(poseidon);return;}}
            if(id!=1&&id!=6){cb.setReturnValue(null);return;}
        }
        if(id<0)return;
        var site=C9Terrain.arena(w,id);
        cb.setReturnValue(site!=null&&site.contains(pos,8)&&site.generated(l)?site:null);
    }
}
