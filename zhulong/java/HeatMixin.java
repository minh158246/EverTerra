package bell.mixin;
import bell.Dragon;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(LivingEntity.class)
abstract class HeatMixin{
    @ModifyVariable(method="heal",at=@At("HEAD"),argsOnly=true)
    private float zhu$heat(float value){return Dragon.scorched((LivingEntity)(Object)this)?value*.55f:value;}
}
