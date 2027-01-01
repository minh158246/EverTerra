package com.everterra.next.c9.mixin;
import com.everterra.next.c9.*;
import com.everterra.next.boss.FourfoldRite;
import com.everterra.next.worldgen.OlympusRegion;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(FourfoldRite.class)
abstract class C9ChaosRiteMixin {
 @Inject(method="find",at=@At("HEAD"),cancellable=true)
 private static void c9$find(ServerLevel l,BlockPos p,CallbackInfoReturnable<OlympusRegion.Site> cb){
  var w=C9World.of(l);if(w!=null&&w.mythic.enabled)cb.setReturnValue(w.mythic.majorAt(p,true,false));
 }
}
