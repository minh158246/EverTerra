package com.everterra.next.mixin;

import com.everterra.next.client.OceanWhirlpoolAnimation;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRendering;
import net.fabricmc.fabric.impl.client.rendering.fluid.FluidRenderingImpl;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep Sodium's fast mesher everywhere except the localized displaced vortex top. */
@Mixin(value = FluidRendering.class, remap = false)
abstract class WhirlpoolFluidRoutingMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private static void everterra$localSurface(FluidRenderer renderer, FluidRenderHandler handler,
            BlockAndTintGetter view, BlockPos pos, FluidRenderer.Output output, BlockState block,
            FluidState fluid, FluidRendering.DefaultRenderer defaultRenderer, CallbackInfo ci) {
        if (!FabricLoader.getInstance().isModLoaded("sodium") || !fluid.is(FluidTags.WATER)
                || (OceanWhirlpoolAnimation.mesh(pos) == null
                && !com.everterra.next.client.OceanSwellAnimation.replaces(pos))) return;
        // Fabric's vanilla fallback writes into the active Sodium chunk vertex consumer.
        // The existing WhirlpoolMeshMixin then deforms this top face.
        FluidRenderingImpl.renderVanillaDefault(renderer, view, pos, output, block, fluid);
        ci.cancel();
    }
}
