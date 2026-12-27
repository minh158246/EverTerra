package everterra.alpha.mixin;
import everterra.alpha.ApeironServerAudit;

import com.everterra.next.mining.OlympianSpellVisualPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test-only server-side packet-request observer. No effect or hit modification. */
@Mixin(OlympianSpellVisualPayload.class)
abstract class ApeironVisualAuditMixin {
 @Inject(method="send",at=@At("HEAD"))
 private static void observe(ServerLevel level,ServerPlayer caster,int kind,int style,Vec3 center,Vec3 direction,float radius,int duration,CallbackInfo ci){
  ApeironServerAudit.observe(level,caster,kind,style,center,radius,duration);
 }
}

