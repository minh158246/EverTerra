package com.everterra.next.client;

import com.everterra.next.mining.NephriteCraftingWorld;
import com.everterra.next.mining.StormveinWorld;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4fc;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import java.lang.reflect.Method;

/** Client-only spell visuals. No damage, hitboxes, charge timings or networking are changed. */
public final class RelicVisuals {
    public static final RenderStateDataKey<Integer> MODE=RenderStateDataKey.create(()->"everterra:relic_motion");
    private static Method accessory, isEquipped;
    private static boolean lookedUp, unavailable;
    private RelicVisuals(){}
    public static int mode(ItemStack stack, ItemDisplayContext context){
        if(context!=ItemDisplayContext.FIRST_PERSON_LEFT_HAND&&context!=ItemDisplayContext.FIRST_PERSON_RIGHT_HAND&&
           context!=ItemDisplayContext.THIRD_PERSON_LEFT_HAND&&context!=ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)return 0;
        int olympian=com.everterra.next.mining.OlympianWeapons.kind(stack);if(olympian==0||olympian==1)return 0;if(olympian>=0)return FabricLoader.getInstance().isModLoaded("bettercombat")&&olympian!=1&&olympian!=2?0:10+olympian;
        if(stack.is(StormveinWorld.DECREE))return 3;
        if(stack.is(com.everterra.next.mining.PenglaiRelicsWorld.PEARL))return 4;
        if(PenglaiAuraVisuals.kind(stack)>=0)return 1;
        if(stack.is(StormveinWorld.SHARD)||stack.is(NephriteCraftingWorld.THUNDER_PENDANT)||stack.is(NephriteCraftingWorld.FROSTCORE_RING))return 2;
        if(stack.is(NephriteCraftingWorld.PENDANT)||stack.is(NephriteCraftingWorld.BRACELET)||stack.is(NephriteCraftingWorld.RING)||
           stack.is(NephriteCraftingWorld.SEAL)||stack.is(NephriteCraftingWorld.BOWL))return 1;
        return 0;
    }
    public static void transform(PoseStack pose,int mode){
        var client=Minecraft.getInstance();
        if(client.level==null)return;
        double t=client.level.getGameTime()+client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        // Actual held model motion; inventory sprites and dropped-item vanilla motion are unchanged.
        if(mode>=10){
            switch(mode-10){
                case 0 -> { // Cronus: restrained pendulum sweep
                    pose.translate(0,.025*Math.sin(t*.125),0);
                    pose.rotateDegrees(Axis.ZP,(float)(3.4*Math.sin(t*.16)));
                    pose.rotateDegrees(Axis.YP,(float)(4*Math.cos(t*.10)));
                }
                case 1 -> { // Chaos: weightless rotating sphere and pulse
                    pose.translate(0,.065*Math.sin(t*.16),0);
                    pose.rotateDegrees(Axis.YP,(float)((t*1.8)%360));
                    pose.rotateDegrees(Axis.ZP,(float)(5*Math.sin(t*.10)));
                }
                case 2 -> { // Zeus: brief discharge pulses, not a continuous spin
                    double pulse=Math.pow(Math.max(0,Math.sin(t*.43)),6);
                    pose.translate(.014*Math.sin(t*1.42)*pulse,.018*pulse,0);
                    pose.rotateDegrees(Axis.ZP,(float)(2.8*Math.sin(t*1.2)*pulse));
                }
                case 3 -> { // Poseidon: smooth wave roll
                    pose.translate(0,.03*Math.sin(t*.115),0);
                    pose.rotateDegrees(Axis.ZP,(float)(4.2*Math.sin(t*.12)));
                    pose.rotateDegrees(Axis.YP,(float)(3.4*Math.cos(t*.12)));
                }
                case 4 -> { // Hades: slow breath and underworld embers
                    pose.translate(0,.014*Math.sin(t*.075),0);
                    pose.rotateDegrees(Axis.YP,(float)(3.2*Math.sin(t*.083)));
                    pose.rotateDegrees(Axis.ZP,(float)(1.8*Math.cos(t*.11)));
                }
            }
        }else if(mode==3){
            double pulse=Math.pow(Math.max(0,Math.sin(t*.29)),5);
            pose.translate(.022*Math.sin(t*1.8)*pulse,.032*Math.sin(t*.16)+.025*pulse,0);
            pose.rotateDegrees(Axis.YP,(float)((t*2.3)%360));
            pose.rotateDegrees(Axis.ZP,(float)(5*Math.sin(t*.1)+4*Math.sin(t*1.4)*pulse));
        }else if(mode==4){
            pose.translate(0,.055*Math.sin(t*.095),0);
            pose.rotateDegrees(Axis.YP,(float)((t*1.1)%360));
            pose.rotateDegrees(Axis.ZP,(float)(8*Math.sin(t*.075)));
        }else{
            double speed=mode==2?.12:.09;
            pose.translate(0,.018*Math.sin(t*speed),0);
            pose.rotateDegrees(Axis.YP,(float)((mode==2?10:7)*Math.sin(t*speed)));
            pose.rotateDegrees(Axis.ZP,(float)((mode==2?6:4)*Math.sin(t*speed+.6)));
        }
    }
    private static int jadeMask;
    public static void register(){
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            if(client.level==null||client.player==null||client.player.isSpectator()||client.options.particles().get()==ParticleStatus.MINIMAL){jadeMask=0;return;}
            if(client.level.getGameTime()%10!=0)return;
            var p=client.player;
            jadeMask=(wears(p,NephriteCraftingWorld.PENDANT)?1:0)|(wears(p,NephriteCraftingWorld.RING)?2:0)|(wears(p,NephriteCraftingWorld.BRACELET)?4:0);
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            var mc=Minecraft.getInstance();if(jadeMask==0||mc.player==null||mc.level==null||mc.options.getCameraType().isFirstPerson())return;
            var cam=ctx.levelState().cameraRenderState;
            Vec3 center=mc.player.position().subtract(cam.pos);
            double t=mc.level.getGameTime()+cam.cameraEntityPartialTicks;
            double yaw=Math.toRadians(mc.player.getYRot());
            Vec3 front=new Vec3(-Math.sin(yaw),0,Math.cos(yaw)),side=new Vec3(front.z,0,-front.x);
            boolean drawing=mc.player.isUsingItem()&&mc.player.getUseItem().is(net.minecraft.world.item.Items.BOW);
            boolean moving=mc.player.getDeltaMovement().horizontalDistanceSqr()>.003;
            int mask=jadeMask;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.debugQuads(),(p,v)->{
                var m=p.pose();
                // Tiny carved nephrite emblems, never a generic dust cloud or giant magic circle.
                if((mask&1)!=0){double pulse=.7+.3*Math.sin(t*.13);facet(m,v,center.add(front.scale(.28)).add(0,1.16,0),side,front,.10*pulse,.13,0x83edb1,.70);}
                if((mask&2)!=0&&drawing)for(int i=0;i<3;i++)facet(m,v,center.add(front.scale(.38+i*.13)).add(side.scale(.40)).add(0,1.30+.06*i,0),side,front,.052,.085,0xc2ffe0,.7);
                if((mask&4)!=0&&moving)for(int i=-1;i<=1;i+=2){
                    Vec3 a=center.add(side.scale(i*.32)).add(0,.18,0),b=a.subtract(front.scale(.48+.15*Math.sin(t*.19+i))).add(0,.11,0);
                    quad(m,v,a.add(side.scale(.035)),a.subtract(side.scale(.035)),b,b,0x8ce4ae,.65,0);
                }
            });
        });
    }
    private static void facet(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 side,Vec3 front,double w,double h,int col,double alpha){
        Vec3 top=c.add(0,h,0),bottom=c.add(0,-h,0),left=c.add(side.scale(-w)),right=c.add(side.scale(w)),peak=c.add(front.scale(.045)),back=c.subtract(front.scale(.025));
        quad(m,v,top,right,peak,peak,col,alpha,alpha);quad(m,v,right,bottom,peak,peak,0x367057,alpha,alpha);
        quad(m,v,bottom,left,peak,peak,0x549f77,alpha,alpha);quad(m,v,left,top,peak,peak,0xc1ffe2,alpha,alpha);
        quad(m,v,top,left,back,back,col,alpha,alpha);quad(m,v,left,bottom,back,back,0x367057,alpha,alpha);
        quad(m,v,bottom,right,back,back,0x549f77,alpha,alpha);quad(m,v,right,top,back,back,0xc1ffe2,alpha,alpha);
    }
    private static void quad(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb,double x,double y){
        vertex(m,v,a,rgb,x);vertex(m,v,b,rgb,x);vertex(m,v,c,rgb,y);vertex(m,v,d,rgb,y);
        vertex(m,v,d,rgb,y);vertex(m,v,c,rgb,y);vertex(m,v,b,rgb,x);vertex(m,v,a,rgb,x);
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,int rgb,double a){
        v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(((rgb>>16)&255)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f,(float)a);
    }
    private static boolean wears(LivingEntity e,Item item){
        if(unavailable||(!FabricLoader.getInstance().isModLoaded("trinkets_updated")&&!FabricLoader.getInstance().isModLoaded("trinkets")))return false;
        try{
            if(!lookedUp){
                accessory=Class.forName("eu.pb4.trinkets.api.TrinketsApi").getMethod("getAttachment",LivingEntity.class);
                isEquipped=Class.forName("eu.pb4.trinkets.api.TrinketAttachment").getMethod("isEquipped",Item.class);
                lookedUp=true;
            }
            Object a=accessory.invoke(null,e);return a!=null&&(boolean)isEquipped.invoke(a,item);
        }catch(ReflectiveOperationException|LinkageError ex){unavailable=true;return false;}
    }
}

