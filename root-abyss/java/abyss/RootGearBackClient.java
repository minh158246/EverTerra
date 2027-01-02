package abyss;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.EquipmentSlot;

/** The Back stack is validated server side via Trinkets and a small status
 * packet. Render via Fabric's native body layer even when a chestplate is
 * simultaneously present; avoids depending on legacy TrinketRenderer behavior.
 * Chest wins when both are equipped, so exactly one wing mesh is submitted. */
public final class RootGearBackClient {
    private RootGearBackClient(){}
    private static boolean registered;
    public static long backFrames;
    public static synchronized void register(){
        if(registered||!RootGearBack.installed())return;
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type,renderer,helper,context)->{
            if(renderer instanceof AvatarRenderer<?> avatar)helper.register(new BackLayer(avatar));
        });
        registered=true;
    }
    static class BackLayer extends RenderLayer<AvatarRenderState,PlayerModel>{
        private final RootGearClient.Wings wings=new RootGearClient.Wings();
        BackLayer(AvatarRenderer<?> parent){super(parent);}
        @Override @SuppressWarnings({"rawtypes","unchecked"})
        public void submit(PoseStack pose,SubmitNodeCollector collector,int light,AvatarRenderState state,float yRot,float xRot){
            if(state.isInvisible||!RootGearFlightClient.back(state.id)||state.chestEquipment.is(RootGear.WINGS))return;
            backFrames++;
            wings.render(pose,collector,RootGear.WINGS.getDefaultInstance(),state,EquipmentSlot.CHEST,light,
                (HumanoidModel<HumanoidRenderState>)(HumanoidModel)getParentModel());
        }
    }
}
