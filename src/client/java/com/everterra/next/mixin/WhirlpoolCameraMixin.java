package com.everterra.next.mixin;

import com.everterra.next.client.OceanWhirlpoolAnimation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import com.everterra.next.client.OceanSwellAnimation;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
abstract class WhirlpoolCameraMixin {
    @ModifyReturnValue(method = "getFluidInCamera", at = @At("RETURN"))
    private FogType everterra$eye(FogType original) {
        if (original != FogType.WATER && original != FogType.NONE) return original;
        var p = ((Camera) (Object) this).position();
        var front = OceanWhirlpoolAnimation.at(p.x, p.z, 0);
        if(front != null) return p.y >= OceanWhirlpoolAnimation.waterline(front,p.x,p.z)?FogType.NONE:original;
        var level=Minecraft.getInstance().level;
        if(level!=null){
            var site=com.everterra.next.worldgen.geography.water.MarineCoast.site(level,(int)Math.floor(p.x),(int)Math.floor(p.z));
            if(site!=null&&p.y>=level.getSeaLevel()-2.0&&p.y>=(!site.wet()?site.floor():level.getSeaLevel()-2.0)){
                double h=com.everterra.next.worldgen.geography.water.OceanSwellWorld.waterOffset(level,p.x,p.z,level.getGameTime());
                if(Double.isFinite(h)){
                    double surface=level.getSeaLevel()-1.0/9+h;
                    if(original==FogType.WATER&&p.y>=surface)return FogType.NONE;
                    if(original==FogType.NONE&&p.y<surface&&p.y>=level.getSeaLevel()-2.0)return FogType.WATER;
                }
            }
        }
        return original;
    }
}
