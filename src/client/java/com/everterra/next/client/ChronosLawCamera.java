package com.everterra.next.client;
import com.everterra.next.boss.ChronosLaw;
import com.everterra.next.boss.OlympusBossEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
/** Impact-only camera movement; never alters server look or the preserved Temporal Collapse. */
public final class ChronosLawCamera {
    public static void shake(CameraRenderState c){
        var mc=Minecraft.getInstance();if(mc.level==null||mc.isPaused())return;
        double scale=mc.options.screenEffectScale().get()*mc.options.damageTiltStrength().get();if(scale<=0)return;
        Vec3 pos=c.pos;double yaw=0,pitch=0;
        for(var b:mc.level.getEntitiesOfClass(OlympusBossEntity.class,new AABB(pos,pos).inflate(64),x->x.isAlive()&&!x.isChaos()&&ChronosLaw.enabled(x.attackIndex()))){
            int index=b.attackIndex();double t=b.attackTick()+c.cameraEntityPartialTicks;
            for(int k=0;k<ChronosLaw.impacts(index).length;k++){
                double delta=t-ChronosLaw.impacts(index)[k];if(delta<0||delta>15)continue;
                double amp=0;for(var z:b.lawZones(index,k))amp=Math.max(amp,Math.max(0,1-pos.distanceTo(z.center())/(z.radius()+18)));
                amp*=Math.pow(1-delta/15.,2)*(index==6?2.9:index==5||index==9?2.1:1.3);
                yaw+=amp*Math.sin(delta*1.6);pitch+=amp*.65*Math.cos(delta*2.2);
            }
        }
        if(Math.abs(yaw)+Math.abs(pitch)>.001)c.viewRotationMatrix.rotateLocalX((float)Math.toRadians(scale*Math.clamp(yaw,-2.8,2.8))).rotateLocalZ((float)Math.toRadians(scale*Math.clamp(pitch,-1.7,1.7)));
    }
}
