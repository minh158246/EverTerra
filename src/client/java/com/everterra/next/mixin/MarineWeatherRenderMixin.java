package com.everterra.next.mixin;
import com.everterra.next.worldgen.geography.water.MarineWorld;
import com.everterra.next.worldgen.geography.water.OceanSwellWorld;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla precipitation extraction receives the local marine storm intensity,
 * without changing global rain or unrelated game rules. */
@Mixin(WeatherEffectRenderer.class)
abstract class MarineWeatherRenderMixin {
    @ModifyExpressionValue(method="extractRenderState",at=@At(value="INVOKE",
        target="Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
    private float everterra$marineRain(float original,ClientLevel level,float partial,Vec3 camera,WeatherRenderState state){
        var pos=BlockPos.containing(camera.x,level.getSeaLevel()-1,camera.z);
        if(!level.isLoaded(pos)||!OceanSwellWorld.marine(level,pos))return original;
        return (float)Math.max(original,MarineWorld.weather(level,camera.x,camera.z,level.getGameTime()+partial).rain());
    }
}
