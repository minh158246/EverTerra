package com.everterra.next.mixin;
import com.everterra.next.client.RelicVisuals;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemModelResolver.class)
abstract class RelicModelResolverMixin {
    @Inject(method="updateForTopItem",at=@At("TAIL"))
    private void everterra$motion(ItemStackRenderState state,ItemStack stack,ItemDisplayContext context,Level level,ItemOwner owner,int seed,CallbackInfo ci){
        int kind=com.everterra.next.mining.OlympianWeapons.kind(stack);state.setData(RelicVisuals.MODE,0);state.setData(com.everterra.next.client.AionWeaponModel.STATE,com.everterra.next.client.AionWeaponModel.state(stack,context,owner));state.setData(com.everterra.next.client.ApeironWeaponModel.STATE,com.everterra.next.client.ApeironWeaponModel.state(stack,context,owner));
    }
}
