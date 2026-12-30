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
        if(id<0)return;
        var site=C9Terrain.arena(w,id);
        cb.setReturnValue(site!=null&&site.contains(pos,8)&&site.generated(l)?site:null);
    }
}
