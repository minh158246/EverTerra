package com.everterra.next.client;
import com.everterra.next.boss.ChaosOriginLaw;
import com.everterra.next.boss.OlympusBossEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
/** Authoritative impact-only local camera shake, respects the player's settings. */
public final class ChaosOriginCamera {
    public static void shake(CameraRenderState c){var mc=Minecraft.getInstance();if(mc.level==null||mc.isPaused())return;
        double scale=mc.options.screenEffectScale().get()*mc.options.damageTiltStrength().get();if(scale<=0)return;Vec3 p=c.pos;double x=0,y=0;
        for(var boss:mc.level.getEntitiesOfClass(OlympusBossEntity.class,new AABB(p,p).inflate(80),b->b.isAlive()&&b.isChaos()&&b.isCasting())){
            int i=boss.attackIndex();double time=boss.attackTick()+c.cameraEntityPartialTicks;int[] impacts=ChaosOriginLaw.get(i).impacts();
            for(int k=0;k<impacts.length;k++){double dt=time-impacts[k];if(dt<0||dt>14)continue;double amp=0;for(var z:boss.chaosZones(i,k))amp=Math.max(amp,Math.max(0,1-p.distanceTo(z.center())/(z.radius()+18)));amp*=Math.pow(1-dt/14,2)*(i==23?3.2:i%6==5?2.3:1.25);x+=amp*Math.sin(dt*1.7);y+=amp*.6*Math.cos(dt*2.2);}}
        if(Math.abs(x)+Math.abs(y)>.001)c.viewRotationMatrix.rotateLocalX((float)Math.toRadians(scale*Math.clamp(x,-3,3))).rotateLocalZ((float)Math.toRadians(scale*Math.clamp(y,-1.8,1.8)));}
}
