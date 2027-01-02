package abyss.mixin;
import abyss.RootGearFlightClient;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Local prediction only: replace creative-like WASD movement with look-vector flight. */
@Mixin(Player.class)
public abstract class RootGearDirectionalFlightMixin {
    @Inject(method="travel(Lnet/minecraft/world/phys/Vec3;)V",at=@At("HEAD"),cancellable=true)
    private void everterra$directionalTravel(Vec3 input,CallbackInfo ci){
        if(RootGearFlightClient.travel((Player)(Object)this))ci.cancel();
    }
}
