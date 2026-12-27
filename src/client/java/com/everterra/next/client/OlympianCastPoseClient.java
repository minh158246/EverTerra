package com.everterra.next.client;

import com.everterra.next.mining.OlympianCastPosePayload;
import com.everterra.next.mining.OlympianWeapons;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Original authored windup, release and recovery poses; no third-party animation assets. */
public final class OlympianCastPoseClient {
    private record Cast(OlympianCastPosePayload p,long start){}
    private record Pose(float mainPitch,float mainYaw,float mainRoll,float offPitch,float offYaw,float offRoll,float bodyYaw,float bodyPitch,float lift,float turn,float roll){}
    private static final Map<Integer,Cast> CASTS=new HashMap<>();
    private static ClientLevel world;private static long gateFirstPersonFrames,gateThirdPersonFrames;
    private static final Pose NEUTRAL=new Pose(0,0,0,0,0,0,0,0,0,0,0);
    private OlympianCastPoseClient(){}
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(OlympianCastPosePayload.TYPE,(msg,ctx)->{
            ClientLevel l=ctx.client().level;if(l==null||!msg.valid())return;
            touch(l);CASTS.put(msg.entity(),new Cast(msg,l.getGameTime()));AionWeaponModel.cast(msg,l.getGameTime());if(msg.kind()==1&&msg.mode()==SpatialGateGesture.MODE)ApeironWeaponModel.cancel(msg.entity());else ApeironWeaponModel.cast(msg,l.getGameTime());OlympianPalCastBridge.receive(msg,l);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{touch(mc.level);if(world!=null)CASTS.values().removeIf(c->world.getGameTime()-c.start>=c.p.duration());});
    }
    public static void cancel(int id){CASTS.remove(id);OlympianPalCastBridge.cancel(id);AionWeaponModel.cancel(id);ApeironWeaponModel.cancel(id);}
    private static void touch(ClientLevel l){if(world!=l){world=l;CASTS.clear();}}
    private static Pose windup(int k,int mode){float[] g=AscendantPlayerGestures.get(k,mode,false);if(g!=null)return new Pose(g[0],g[1],g[2],g[3],g[4],g[5],g[6],g[7],Math.max(-.15f,-g[0]*.09f),g[1]*30,g[2]*25);
        return switch(k){
            case 0 -> switch(mode){case 2->new Pose(-1.3f,.6f,.45f,-1.05f,-.55f,-.3f,.18f,.03f,.16f,20,12);case 3->new Pose(-2.45f,.14f,.24f,-2.20f,-.36f,-.22f,.12f,-.14f,.22f,10,4);case 4->new Pose(-1.3f,.32f,.36f,-1.13f,-.36f,-.32f,.06f,.08f,.1f,12,3);case 0->new Pose(-1.38f,.12f,.30f,-1.47f,-.41f,-.28f,.06f,-.06f,.14f,12,4);default->new Pose(-.8f,1.05f,.7f,-1.0f,-.4f,-.2f,.48f,.12f,.10f,55,26);};
            case 1 -> mode==1?new Pose(-1.9f,.34f,.34f,-1.85f,-.34f,-.35f,0,-.12f,.25f,7,10):new Pose(-1.05f,.75f,.22f,-.95f,-.5f,-.24f,.08f,-.06f,.10f,25,14);
            case 3 -> mode>=2?new Pose(-1.4f,.14f,.22f,-.9f,-.48f,-.30f,-.10f,-.12f,.28f,0,10):new Pose(-1.25f,.45f,.24f,-.55f,-.5f,-.17f,.30f,.12f,.12f,23,16);
            case 4 -> mode==1?new Pose(-2.0f,.43f,.28f,-1.2f,-.4f,-.25f,.15f,-.12f,.24f,15,25):new Pose(-.45f,.72f,.42f,-.72f,-.25f,-.2f,.28f,.15f,.04f,29,15);
            default -> NEUTRAL;
        };
    }
    private static Pose release(int k,int mode){float[] g=AscendantPlayerGestures.get(k,mode,true);if(g!=null)return new Pose(g[0],g[1],g[2],g[3],g[4],g[5],g[6],g[7],Math.max(-.15f,-g[0]*.09f),g[1]*30,g[2]*25);
        return switch(k){
            case 0 -> switch(mode){case 2->new Pose(-.8f,-.35f,-.28f,-1.2f,-.2f,-.12f,-.2f,-.04f,.0f,-20,-12);case 3->new Pose(-1.88f,.12f,.48f,-1.65f,-.42f,-.44f,.08f,-.04f,.17f,5,5);case 4->new Pose(-.75f,.10f,.25f,-1.08f,-.27f,-.18f,.03f,.12f,.02f,0,5);case 0->new Pose(-1.65f,.08f,.12f,-1.12f,-.41f,-.19f,.04f,.08f,.06f,0,0);default->new Pose(-1.35f,-1.1f,-.48f,-.65f,-.45f,-.15f,-.70f,.15f,-.10f,-58,-34);};
            case 1 -> mode==1?new Pose(-.95f,1.1f,.5f,-.95f,-1.1f,-.5f,0,.02f,.04f,35,20):new Pose(-1.6f,-.12f,.01f,-.72f,-.4f,-.12f,-.10f,.05f,-.10f,-12,0);
            case 3 -> mode==2?new Pose(-2.0f,.12f,.19f,-1.25f,-.38f,-.2f,-.08f,-.14f,.35f,-8,8):new Pose(-1.52f,-.35f,-.14f,-1.0f,-.45f,-.22f,-.28f,.2f,-.12f,-25,-10);
            case 4 -> mode==1?new Pose(-.30f,-.11f,.15f,-.85f,-.35f,-.2f,-.22f,.28f,-.15f,-11,-28):new Pose(-1.42f,-.35f,-.17f,-.65f,-.3f,-.14f,-.26f,.10f,-.09f,-16,-16);
            default -> NEUTRAL;
        };
    }
    private static float mix(float a,float b,float t){return a+(b-a)*t;}
    private static Pose lerp(Pose a,Pose b,float t){
        t=t*t*(3-2*t);
        return new Pose(mix(a.mainPitch,b.mainPitch,t),mix(a.mainYaw,b.mainYaw,t),mix(a.mainRoll,b.mainRoll,t),mix(a.offPitch,b.offPitch,t),mix(a.offYaw,b.offYaw,t),mix(a.offRoll,b.offRoll,t),mix(a.bodyYaw,b.bodyYaw,t),mix(a.bodyPitch,b.bodyPitch,t),mix(a.lift,b.lift,t),mix(a.turn,b.turn,t),mix(a.roll,b.roll,t));
    }
    private static Pose sample(Cast a,float partial){
        float t=world.getGameTime()-a.start+partial;var p=a.p;
        Pose w=windup(p.kind(),p.mode()),r=release(p.kind(),p.mode());
        if(t<p.release())return lerp(NEUTRAL,w,Math.clamp(t/p.release(),0,1));
        if(t<p.release()+5)return lerp(w,r,Math.clamp((t-p.release())/5,0,1));
        return lerp(r,NEUTRAL,Math.clamp((t-p.release()-5)/Math.max(1,p.duration()-p.release()-5),0,1));
    }
    private static boolean gate(Cast c){return c!=null&&c.p.kind()==1&&c.p.mode()==SpatialGateGesture.MODE;}
    private static SpatialGateGesture.Frame gateSample(Cast c,float partial){return SpatialGateGesture.sample(world.getGameTime()-c.start+Math.clamp(partial,0,1),c.p.duration(),c.p.release());}
    public static SpatialGateGesture.Frame gateFirstPerson(ItemStack main,ItemStack off,float partial){
        var mc=Minecraft.getInstance();if(mc.player==null||world==null||OlympianWeapons.kind(main)!=1||off==null||!off.isEmpty())return null;
        var c=CASTS.get(mc.player.getId());if(!gate(c))return null;
        var f=gateSample(c,partial);return f.weight()>.002f?f:null;
    }
    /** Actual held-item render uses the same sub-tick pose as the arms.
     * Never move another weapon or an occupied support hand. */
    public static SpatialGateGesture.Frame gateThirdPersonFrame(int id,ItemStack main,ItemStack off,float partial){
        if(world==null||OlympianWeapons.kind(main)!=1||off==null||!off.isEmpty())return null;
        var c=CASTS.get(id);if(!gate(c))return null;
        var f=gateSample(c,partial);return f.weight()>.002f?f:null;
    }
    private static long gateCradleFrames;
    public static long gateCradleFrames(){return gateCradleFrames;}
    public static void noteGateCradle(){gateCradleFrames++;}
    public static long gateFirstPersonFrames(){return gateFirstPersonFrames;}
    public static long gateThirdPersonFrames(){return gateThirdPersonFrames;}
    public static void noteGateFirstPerson(){gateFirstPersonFrames++;}
    public static void noteGateThirdPerson(){gateThirdPersonFrames++;}
    public static void thirdPerson(HumanoidModel<?> model,HumanoidRenderState state,int id){
        if(OlympianPalCastBridge.handles(id))return;
        Cast a=CASTS.get(id);if(a==null||world==null||state.isFallFlying||state.isVisuallySwimming)return;
        HumanoidArm arm=state.mainArm;var stack=arm==HumanoidArm.RIGHT?state.rightHandItemStack:state.leftHandItemStack;
        if(stack==null||OlympianWeapons.kind(stack)!=a.p.kind())return;
        float mirror=arm==HumanoidArm.RIGHT?1:-1;
        if(gate(a)){
            var f=gateSample(a,Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
            var main=model.getArm(arm);var support=model.getArm(arm.getOpposite());float w=f.weight();
            main.xRot=mix(main.xRot,f.mainPitch(),w);main.yRot=mix(main.yRot,f.mainYaw()*mirror,w);main.zRot=mix(main.zRot,f.mainRoll()*mirror,w);
            var other=arm==HumanoidArm.RIGHT?state.leftHandItemStack:state.rightHandItemStack;
            if(other==null||other.isEmpty()){support.xRot=mix(support.xRot,f.offPitch(),w);support.yRot=mix(support.yRot,f.offYaw()*mirror,w);support.zRot=mix(support.zRot,f.offRoll()*mirror,w);}
            model.body.xRot+=f.torsoPitch()*w;model.body.yRot+=f.torsoYaw()*mirror*w;noteGateThirdPerson();return;
        }
        Pose pose=sample(a,(a.p.kind()==2||a.p.kind()==4)?Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false):0);
        var main=model.getArm(arm);var off=model.getArm(arm==HumanoidArm.RIGHT?HumanoidArm.LEFT:HumanoidArm.RIGHT);
        main.xRot=pose.mainPitch;main.yRot=pose.mainYaw*mirror;main.zRot=pose.mainRoll*mirror;
        var other=arm==HumanoidArm.RIGHT?state.leftHandItemStack:state.rightHandItemStack;
        if(other==null||other.isEmpty()){off.xRot=pose.offPitch;off.yRot=pose.offYaw*mirror;off.zRot=pose.offRoll*mirror;}
        model.body.yRot+=pose.bodyYaw*mirror;model.body.xRot+=pose.bodyPitch;
    }
    public static boolean active(ItemStack stack,InteractionHand hand){
        var mc=Minecraft.getInstance();if(mc.player==null||world==null||hand!=InteractionHand.MAIN_HAND)return false;
        var a=CASTS.get(mc.player.getId());return a!=null&&OlympianWeapons.kind(stack)==a.p.kind();
    }
    public static void firstPerson(PoseStack matrix,ItemStack stack,InteractionHand hand,float tick){
        if(!active(stack,hand))return;var mc=Minecraft.getInstance();var a=CASTS.get(mc.player.getId());if(gate(a)){var f=gateSample(a,tick);float side=mc.player.getMainArm()==HumanoidArm.RIGHT?1:-1;matrix.translate(-side*.22*f.weight(),f.orbLift()*f.weight(),f.orbAdvance()*f.weight());return;}Pose p=sample(a,tick);
        float mirror=mc.player.getMainArm()==HumanoidArm.RIGHT?1:-1;
        matrix.translate(.035*mirror,p.lift,-.08*Math.abs(p.mainPitch));matrix.rotateDegrees(Axis.YP,p.turn*mirror);matrix.rotateDegrees(Axis.ZP,p.roll*mirror);matrix.rotateDegrees(Axis.XP,p.mainPitch*17);
    }
}
