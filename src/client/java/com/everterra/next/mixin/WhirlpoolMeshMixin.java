package com.everterra.next.mixin;

import com.everterra.next.client.OceanWhirlpoolAnimation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(FluidRenderer.class)
abstract class WhirlpoolMeshMixin {
    @Shadow @Final public FluidStateModelSet fluidModels;
    @Shadow private int getLightCoords(BlockAndTintGetter view, BlockPos pos) { throw new AssertionError(); }
    @Shadow private void addFace(VertexConsumer b, float x0,float y0,float z0,float u0,float v0,
            float x1,float y1,float z1,float u1,float v1,float x2,float y2,float z2,float u2,float v2,
            float x3,float y3,float z3,float u3,float v3,int color,int light,boolean back) { throw new AssertionError(); }

    @Inject(method="tesselate", at=@At("HEAD"), cancellable=true)
    private void everterra$deepFunnel(BlockAndTintGetter view, BlockPos pos, FluidRenderer.Output output,
            BlockState block, FluidState fluid, CallbackInfo ci) {
        if (!fluid.is(FluidTags.WATER)) return;
        var front = OceanWhirlpoolAnimation.mesh(pos);
        if (front == null || front.depth() <= 16) return;
        // Only anchor blocks emit the replacement surface. Suppress the original top.
        // Each half-block patch has a shared continuous world-space boundary.
        var model = fluidModels.get(fluid);
        var sprite = model.flowingMaterial().sprite();
        int x = pos.getX(), z = pos.getZ(), baseY = pos.getY() & ~15;
        int color = model.tintSource() == null ? -1 : model.tintSource().colorInWorld(block,view,pos);
        int light = getLightCoords(view,pos);
        for (int i=0;i<2;i++) for (int j=0;j<2;j++) {
            double wx=x+i*0.5, wz=z+j*0.5;
            if (OceanWhirlpoolAnimation.patchAnchor(front,wx,wz) != pos.getY()) continue;
            float a=(float)(OceanWhirlpoolAnimation.waterline(front,wx,wz)-baseY);
            float b=(float)(OceanWhirlpoolAnimation.waterline(front,wx,wz+0.5)-baseY);
            float c=(float)(OceanWhirlpoolAnimation.waterline(front,wx+0.5,wz+0.5)-baseY);
            float d=(float)(OceanWhirlpoolAnimation.waterline(front,wx+0.5,wz)-baseY);
            float lx=(x&15)+i*0.5f, lz=(z&15)+j*0.5f;
            double q = front.drop(wx+0.25,wz+0.25)/front.depth();
            double shade=1-q*(0.52+0.36*front.strength());
            int tint=(color&0xff000000)|((int)((color>>16&255)*shade)<<16)
                    |((int)((color>>8&255)*Math.sqrt(shade))<<8)|(int)((color&255)*shade);
            var v=front.velocity(wx+0.25,wz+0.25,0);
            float theta=(float)Math.atan2(v.z(),v.x());
            float sin=(float)Math.sin(theta)*0.125f, cos=(float)Math.cos(theta)*0.125f;
            float u0=sprite.getU(0.5f-cos+sin), v0=sprite.getV(0.5f-sin-cos);
            float u1=sprite.getU(0.5f-cos-sin), v1=sprite.getV(0.5f-sin+cos);
            float u2=sprite.getU(0.5f+cos-sin), v2=sprite.getV(0.5f+sin+cos);
            float u3=sprite.getU(0.5f+cos+sin), v3=sprite.getV(0.5f+sin-cos);
            addFace(output.getBuilder(model.layer()), lx,a,lz,u0,v0, lx,b,lz+0.5f,u1,v1,
                    lx+0.5f,c,lz+0.5f,u2,v2, lx+0.5f,d,lz,u3,v3,tint,light,true);
        }
        ci.cancel();
    }
    // The dynamic swell renderer owns the exposed top of precisely these
    // real Minecraft water blocks. The vanilla lower/side faces remain intact.
    @ModifyExpressionValue(method="tesselate", at=@At(value="INVOKE", ordinal=0,
            target="Lnet/minecraft/client/renderer/block/FluidRenderer;isNeighborSameFluid(Lnet/minecraft/world/level/material/FluidState;Lnet/minecraft/world/level/material/FluidState;)Z"))
    private boolean everterra$replaceSwellTop(boolean same, BlockAndTintGetter view, BlockPos pos,
            FluidRenderer.Output output, BlockState block, FluidState fluid) {
        return same || (fluid.is(FluidTags.WATER)
                && com.everterra.next.client.OceanSwellAnimation.replaces(pos));
    }
    // Use the vanilla animated flowing-water material, with a different heading on every face.
    @ModifyExpressionValue(method = "tesselate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/material/FluidState;getFlow(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 everterra$flow(Vec3 original, BlockAndTintGetter view, BlockPos pos, FluidRenderer.Output output,
                               BlockState block, FluidState fluid) {
        var front = OceanWhirlpoolAnimation.mesh(pos);
        if (front == null || !fluid.is(FluidTags.WATER)) return original;
        var v = front.velocity(pos.getX() + 0.5, pos.getZ() + 0.5, 0);
        return new Vec3(v.x(), v.y(), v.z());
    }

    // Top face only. Shared world-space corners keep adjoining sections watertight.
    @ModifyArgs(method = "tesselate", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/block/FluidRenderer;addFace(Lcom/mojang/blaze3d/vertex/VertexConsumer;FFFFFFFFFFFFFFFFFFFFIIZ)V"))
    private void everterra$funnel(Args args, BlockAndTintGetter view, BlockPos pos, FluidRenderer.Output output,
                                  BlockState block, FluidState fluid) {
        var front = OceanWhirlpoolAnimation.mesh(pos);
        if (front == null || !fluid.is(FluidTags.WATER)) return;
        int x = pos.getX(), z = pos.getZ();
        for (int corner = 0; corner < 4; corner++) {
            int index = 2 + 5 * corner;
            double drop = front.drop(x + (corner >= 2 ? 1 : 0), z + (corner == 1 || corner == 2 ? 1 : 0));
            args.set(index, args.<Float>get(index) - (float) drop);
        }
        double q = front.drop(x + 0.5, z + 0.5) / front.depth();
        double shade = 1 - q * (0.52 + 0.36 * front.strength());
        int color = args.get(21);
        int r = (int) ((color >> 16 & 255) * shade);
        int g = (int) ((color >> 8 & 255) * Math.sqrt(shade));
        int b = (int) ((color & 255) * shade);
        args.set(21, (color & 0xff000000) | r << 16 | g << 8 | b);
        args.set(23, true);
    }
}
