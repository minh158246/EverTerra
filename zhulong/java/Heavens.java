package bell;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.*;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.*;
import static bell.ZhuMod.*;

public final class Heavens implements ClientModInitializer{
    public void onInitializeClient(){
        EntityRenderers.register(BOSS,Renderer::new);
        EntityRenderers.register(PART,Empty::new);
    }
    public static Orbit nearby(Vec3 camera,float part){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null)return null;
        for(var w:mc.level.getEntitiesOfClass(Dragon.class,new AABB(camera,camera).inflate(98)))
            if(w.position().distanceToSqr(camera)<98*98)return w.orbit(part);
        return null;
    }
    // Only the model changes with the eyes. C9 controls Taixu's environment.
    static int scaleColor(Orbit pose){
        double sun=pose.day,moon=1-sun;
        double frost=pose.art==Art.WinterBreath?Orbit.gate(pose.tick,0,pose.art.end,20):0;
        int red=(int)(255-43*moon-28*frost),green=(int)(247-45*moon+8*frost);
        return 0xff000000|(red<<16)|(green<<8)|(int)(255-18*sun);
    }
    public static void tremor(CameraRenderState s){
        if(shake==0||s.viewRotationMatrix==null)return;
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        Orbit f=nearby(mc.player.position(),0);
        if(f!=null&&f.d>=0&&f.d<10)s.viewRotationMatrix.rotateLocalX((float)(Math.sin(f.d*2.3)*(1-f.d/10)*shake*(f.stage==3?.047:.022)));
    }
    static final class Empty extends EntityRenderer<Contact,EntityRenderState>{
        Empty(EntityRendererProvider.Context c){super(c);}
        public EntityRenderState createRenderState(){return new EntityRenderState();}
    }
    static final class Face extends GeoModel<Dragon>{
        public Identifier getModelResource(GeoRenderState s){return id("zhulong");}
        public Identifier getTextureResource(GeoRenderState s){return id("textures/entity/zhulong.png");}
        public Identifier getAnimationResource(Dragon d){return id("zhulong");}
    }
    static final class Frame extends LivingEntityRenderState implements GeoRenderState{Orbit pose;}
    static final class Renderer extends GeoEntityRenderer<Dragon,Frame>{
        Renderer(EntityRendererProvider.Context c){super(c,new Face());shadowRadius=0;}
        public Frame createRenderState(Dragon entity,Void ctx){return new Frame();}
        protected AABB getBoundingBoxForCulling(Dragon d,float partial){return d.getBoundingBox().inflate(118);}
        public void addRenderData(Dragon d,Void context,Frame state,float p){
            state.pose=d.orbit(p);
            state.addGeckolibData(com.geckolib.constant.DataTickets.RENDER_COLOR,scaleColor(state.pose));
            state.lightCoords=0xf000f0;
            state.addGeckolibData(com.geckolib.constant.DataTickets.PACKED_LIGHT,state.lightCoords);
        }
        public void adjustRenderPose(RenderPassInfo<Frame> pass){
            var f=pass.renderState().pose;var t=pass.poseStack();var o=f.spine[0];
            t.translate(o.x,o.y,o.z);
            t.mulPose(new org.joml.Matrix4f().rotationY((float)f.yaw));
        }
        public void adjustModelBonesForRender(RenderPassInfo<Frame> pass,BoneSnapshots bones){
            var f=pass.renderState().pose;
            bones.ifPresent("left",b->b.setScaleY((float)Math.max(.005,f.left)).skipRender(f.left<.02));
            bones.ifPresent("right",b->b.setScaleY((float)Math.max(.005,f.right)).skipRender(f.right<.02));
        }
        public void submit(Frame state,PoseStack stack,SubmitNodeCollector nodes,CameraRenderState camera){
            Orbit frame=state.pose;
            super.submit(state,stack,nodes,camera);
            nodes.submitCustomGeometry(stack,RenderTypes.entityTranslucent(id("textures/entity/zhulong.png")),
                (pose,vertex)->new Silk(pose,vertex,frame).draw());
        }
    }
}
