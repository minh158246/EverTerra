package com.everterra.next.c9.mixin;
import com.everterra.next.c9.*;
import com.everterra.next.boss.OlympusBosses;
import com.everterra.next.worldgen.OlympusRegion;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(OlympusBosses.class)
abstract class C9BossAltarMixin {
 @Inject(method="exactSite",at=@At("HEAD"),cancellable=true)
 private static void c9$find(ServerLevel l,BlockPos p,boolean chaos,CallbackInfoReturnable<OlympusRegion.Site> cb){
  var w=C9World.of(l);if(w!=null&&w.mythic.enabled)cb.setReturnValue(w.mythic.majorAt(p,chaos,true));
 }
}
