package wolf;
import java.util.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import static java.lang.Math.*;
/** Native 3D blade crescents and keyframed attack poses. The effect is visual only. */
public final class VanargandrSkillClient {
    private static final Set<VanargandrSlash> LIVE=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<VanargandrSlash> BC_STARTED=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<VanargandrSlash> FP_ONLY=Collections.newSetFromMap(new IdentityHashMap<>());
    public static long bcAnimations;
    public static long vfxFrames,firstPersonFrames,thirdPersonFrames,meleeFrames;
    public static void register(){
        EntityRenderers.register(VanargandrSkill.SLASH,Renderer::new);
        ClientEntityEvents.ENTITY_LOAD.register((e,w)->{if(e instanceof VanargandrSlash s)LIVE.add(s);});
        ClientEntityEvents.ENTITY_UNLOAD.register((e,w)->{if(e instanceof VanargandrSlash s){LIVE.remove(s);BC_STARTED.remove(s);FP_ONLY.remove(s);}});
        // If the optional animation engine is installed, play our own clip
        // through its player animator from the synchronized cast, once per caster.
        if(BC)net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.level==null)return;
            for(var e:LIVE)if(e.caster()>=0&&!e.isRemoved()){
                var caster=mc.level.getEntity(e.caster());
                if(caster==null)continue;
                // First-person uses a dedicated, low camera-safe weapon motion.
                // Third-person and remote observers use the two-handed full-body clip.
                if(caster==mc.player&&mc.options.getCameraType().isFirstPerson()){
                    FP_ONLY.add(e);
                    if(BC_STARTED.remove(e)){
                        try{Class.forName("net.bettercombat.client.animation.PlayerAttackAnimatable").getMethod("stopAttackAnimation",float.class).invoke(caster,0f);}
                        catch(ReflectiveOperationException ignored){}
                    }
                    continue;
                }
                if(BC_STARTED.contains(e)||FP_ONLY.contains(e)||e.tickCount>5)continue;
                try{
                    Class<?> resource=Class.forName("com.zigythebird.playeranim.animation.PlayerAnimResources");
                    if(resource.getMethod("getAnimation",net.minecraft.resources.Identifier.class).invoke(null,WolfMod.id("fetterbreaker"))==null)continue;
                    Class<?> type=Class.forName("net.bettercombat.client.animation.PlayerAttackAnimatable");
                    if(!type.isInstance(caster))continue;
                    Class<?> hand=Class.forName("net.bettercombat.logic.AnimatedHand");
                    Object style=hand.getField(e.main()?"TWO_HANDED":"OFF_HAND").get(null);
                    type.getMethod("playAttackAnimation",String.class,hand,float.class,float.class).invoke(caster,"fenrir:fetterbreaker",style,19f,8f/19f);
                    BC_STARTED.add(e);bcAnimations++;
                }catch(ReflectiveOperationException ignored){/* standalone pose remains available */}
            }
        });
    }
    public static boolean isSword(ItemStack s){return s!=null&&!s.isEmpty()&&s.is(WolfMod.ITEMS.get("vanargandr"));}
    static VanargandrSlash active(int id,boolean main){
        VanargandrSlash best=null;var level=Minecraft.getInstance().level;
        for(var s:LIVE)if(!s.isRemoved()&&s.level()==level&&s.caster()==id&&s.main()==main&&(best==null||s.tickCount<best.tickCount))best=s;
        return best;
    }
    // Time keys: wind up, load shoulder, sweeping cut, overshoot, recover.
    static final float[] K={0,3,5,8,11,15,19};
    // camera-space translation xyz and rotation XYZ (degrees), then arm XYZ (radians)
    static final float[][] POSE={
        {0,0,0,0,0,0,0,0,0},
        {.14f,.10f,-.06f,-17,-24,-32,-1.05f,-.52f,.37f},
        {.20f,.16f,-.08f,-26,-33,-46,-1.35f,-.70f,.48f},
        {-.37f,.05f,-.15f,12,36,65,-1.15f,.83f,-.18f},
        {-.22f,-.12f,.04f,20,24,36,-.72f,.47f,-.11f},
        {-.06f,-.04f,.015f,5,7,9,-.24f,.13f,-.04f},
        {0,0,0,0,0,0,0,0,0}};
    static float[] sample(float t){
        t=max(0,min(19,t));int i=0;while(i<K.length-2&&t>K[i+1])i++;
        float f=(t-K[i])/(K[i+1]-K[i]);f=f*f*(3-2*f);
        float[] out=new float[POSE[i].length];for(int j=0;j<out.length;j++)out[j]=POSE[i][j]+(POSE[i+1][j]-POSE[i][j])*f;return out;
    }
    private static final boolean BC=net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("bettercombat");
    public static void applyAtGrip(PoseStack poses,InteractionHand hand,float attack,float partial){
        var p=Minecraft.getInstance().player;if(p==null)return;
        boolean main=hand==InteractionHand.MAIN_HAND,right=(p.getMainArm()==HumanoidArm.RIGHT)==main;
        float sign=right?1:-1;
        var fx=active(p.getId(),main);
        if(fx!=null){
            if(BC_STARTED.contains(fx)){firstPersonFrames++;return;}
            float[] a=sample(fx.tickCount+partial);
            // Transform at the already-resolved hand pivot; small controlled
            // offsets preserve visibility and never drag a detached sword through the HUD.
            // Preserve the resting grip; the blade dips away from the view,
            // sweeps low across the lower-right, then returns. No camera-space
            // arm clip or aggressive zoom toward the eye.
            float cut=Math.max(0,a[5]/65f);
            // The pivot is the actual transformed grip, not the render-stack origin.
            // Keep the pommel anchored below screen edge while the enlarged blade arcs.
            poses.translate(a[0]*.10f*sign,-.065f*cut-.045f,-.065f*cut);
            var q=new org.joml.Quaternionf().rotationXYZ((float)toRadians(a[3]*.42f),(float)toRadians(a[4]*.31f*sign),(float)toRadians(a[5]*.54f*sign));
            poses.rotateAround(q,-4.7f*sign/16,1.15f/16,.8f/16);
            firstPersonFrames++;
        }else if(!BC&&attack>.001f){
            float f=(float)sin(PI*attack);
            var q=new org.joml.Quaternionf().rotationXYZ((float)toRadians(-7*f),0,(float)toRadians(10*f*sign));
            poses.rotateAround(q,-4.7f*sign/16,1.15f/16,.8f/16);
            meleeFrames++;
        }
    }
    public static void third(HumanoidModel<?> model,AvatarRenderState s){
        boolean main=isSword(s.getMainHandItemStack()),off=isSword(s.mainArm==HumanoidArm.RIGHT?s.leftHandItemStack:s.rightHandItemStack);
        var fx=main?active(s.id,true):null;
        if(fx==null&&off)fx=active(s.id,false);
        if(fx==null){
            // Vanilla fallback: body/hand pose, not a camera-space weapon offset.
            if(!BC&&(main||off)){
                boolean r=(s.mainArm==HumanoidArm.RIGHT)==main;
                var arm=r?model.rightArm:model.leftArm;
                arm.xRot-=.30f;arm.yRot+=(r?-.28f:.28f);arm.zRot+=(r?.23f:-.23f);
            }
            return;
        }
        if(BC_STARTED.contains(fx)){thirdPersonFrames++;return;}
        boolean right=(s.mainArm==HumanoidArm.RIGHT)==fx.main();
        float partial=Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float age=fx.tickCount+partial,blend=min(1,min(age/2.5f,(19-age)/3));if(blend<=0)return;
        float[] a=sample(age);var arm=right?model.rightArm:model.leftArm;float sign=right?1:-1;
        arm.xRot+= (a[6]-arm.xRot)*blend;
        arm.yRot+= (a[7]*sign-arm.yRot)*blend;
        arm.zRot+= (a[8]*sign-arm.zRot)*blend;
        // Slight counterbalance of the empty arm gives the heavy weapon momentum.
        var free=right?model.leftArm:model.rightArm;
        if(right?!isSword(s.leftHandItemStack):!isSword(s.rightHandItemStack)){
            free.xRot+=.20f*blend;free.zRot-=.12f*sign*blend;
        }
        thirdPersonFrames++;
    }
    static final class Frame extends EntityRenderState{float age,yaw;}
    static final class Renderer extends EntityRenderer<VanargandrSlash,Frame>{
        Renderer(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=0;}
        public Frame createRenderState(){return new Frame();}
        @Override protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(VanargandrSlash e,float partial){return e.getBoundingBox().inflate(6);}
        @Override public void extractRenderState(VanargandrSlash e,Frame f,float partial){
            super.extractRenderState(e,f,partial);f.age=e.tickCount+partial;f.yaw=e.getYRot();
        }
        @Override public void submit(Frame f,PoseStack pose,SubmitNodeCollector nodes,CameraRenderState cam){
            if(f.age<4||f.age>17)return;
            nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucent(WolfMod.id("textures/item/vanargandr_fx.png")),(p,v)->draw(p,v,f.age,f.yaw));
        }
    }
    static void vertex(PoseStack.Pose p,VertexConsumer v,Vector3f xyz,int rgb,int alpha,Vector3f n,float u,float w){
        v.addVertex(p,xyz.x,xyz.y,xyz.z).setColor((alpha<<24)|rgb).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0).setNormal(p,n.x,n.y,n.z);
    }
    static Vector3f[] cross(double t,int j,float yaw,float alpha){
        // Three genuinely volumetric, tilted crescent edges; each has a four-sided cross section.
        double a=-1.18+t*2.36+(j-1)*.11;
        double r=1.55+sin(PI*t)*1.67+j*.31;
        double y=.37+j*.49+sin(PI*t)*.75+(t-.5)*1.12;
        double width=(.025+.235*sin(PI*t))*alpha;
        double height=(.025+.10*sin(PI*t))*alpha;
        Vector3f[] q={new Vector3f((float)(sin(a)*(r+width)),(float)y,(float)(cos(a)*(r+width))),
                      new Vector3f((float)(sin(a)*r),(float)(y+height),(float)(cos(a)*r)),
                      new Vector3f((float)(sin(a)*(r-width)),(float)y,(float)(cos(a)*(r-width))),
                      new Vector3f((float)(sin(a)*r),(float)(y-height),(float)(cos(a)*r))};
        for(var v:q)v.rotateY((float)-toRadians(yaw));
        return q;
    }
    static void draw(PoseStack.Pose p,VertexConsumer v,float age,float yaw){
        vfxFrames++;
        float grow=max(0,min(1,(age-4)/6f)),fade=max(0,min(1,(17-age)/5f));
        if(grow<=0||fade<=0)return;
        double hi=grow,lo=max(0,grow-.70-max(0,age-10)*.025);
        if(hi-lo<.02)return;
        // Gold-white inner glint, ember-red edge, shadowed burgundy underside.
        int[] palette={0xffd4a1,0xf95a4a,0x691c31,0xb1263a};
        int steps=16;
        for(int j=0;j<3;j++){
            var a=cross(lo,j,yaw,fade);
            for(int k=1;k<=steps;k++){
                double t=lo+(hi-lo)*k/steps;var b=cross(t,j,yaw,fade);
                float rel=(float)k/steps;
                int alp=(int)(fade*(96+135*sin(PI*rel*.83)));
                if(j!=1)alp=(int)(alp*.78);
                for(int face=0;face<4;face++){
                    int next=(face+1)%4;var n=new Vector3f(b[face]).sub(a[face]).cross(new Vector3f(a[next]).sub(a[face])).normalize();
                    int color=palette[face];
                    vertex(p,v,a[face],color,alp,n,0,0);vertex(p,v,b[face],color,alp,n,1,0);
                    vertex(p,v,b[next],color,alp,n,1,1);vertex(p,v,a[next],color,alp,n,0,1);
                }
                a=b;
            }
        }
    }
}

