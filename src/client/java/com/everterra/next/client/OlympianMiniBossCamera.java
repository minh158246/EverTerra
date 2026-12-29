package com.everterra.next.client;

import com.everterra.next.boss.OlympianMiniBossEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.WeakHashMap;

/** Short-lived, position-aware render-only camera impulses from actual server impact events. */
public final class OlympianMiniBossCamera {
    private static final WeakHashMap<OlympianMiniBossEntity,Pulse> PULSES=new WeakHashMap<>();
    private OlympianMiniBossCamera(){}
    public static volatile long impactEvents,shakeFrames;
    private static final class Pulse {
        int serial;
        Vec3 center;
        double start=-100;
        int strength;
        Pulse(int serial){this.serial=serial;}
    }
    public static void shake(CameraRenderState c){
        var mc=Minecraft.getInstance();if(mc.level==null||mc.isPaused()||c.pos==null||c.viewRotationMatrix==null)return;
        final double scale=OlympianMiniBossQuality.cameraShake()*mc.options.screenEffectScale().get()*mc.options.damageTiltStrength().get();
        if(scale<=.001)return;
        Vec3 eye=c.pos;double pitch=0,roll=0;
        for(var b:mc.level.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(eye,eye).inflate(72),e->e.isAlive())){
            int serial=b.impactSerial();double now=b.tickCount+c.cameraEntityPartialTicks;
            Pulse pulse=PULSES.computeIfAbsent(b,k->new Pulse(serial));
            if(pulse.serial!=serial){pulse.serial=serial;pulse.center=b.impactPosition();pulse.start=now;pulse.strength=Math.clamp(b.impactIntensity(),1,3);impactEvents++;}
            if(pulse.center==null)continue;
            double age=now-pulse.start;double duration=8+pulse.strength*3.;
            if(age<0||age>duration)continue;
            double radius=10+pulse.strength*8.;double near=Math.max(0,1-eye.distanceTo(pulse.center)/radius);
            if(near<=0)continue;
            double amp=(.35+pulse.strength*.48)*near*Math.pow(1-age/duration,2.2);double seed=Math.floorMod(pulse.serial,7)*.43;
            pitch+=amp*Math.sin(age*2.15+seed);roll+=amp*.55*Math.cos(age*2.6+seed);
        }
        if(Math.abs(pitch)+Math.abs(roll)>.001){c.viewRotationMatrix.rotateLocalX((float)Math.toRadians(scale*Math.clamp(pitch,-2.25,2.25))).rotateLocalZ((float)Math.toRadians(scale*Math.clamp(roll,-1.10,1.10)));shakeFrames++;}
    }
}
