package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Skybreaker is condensed electricity: original world-space tubes, a small
 * luminous nucleus and animated branching arcs within a spherical volume.
 * Runs only for held Skybreaker models, never as detached particles.
 */
public final class SkybreakerPlasmaVisual {
    public static final RenderStateDataKey<Boolean> HELD=RenderStateDataKey.create(()->"everterra:skybreaker_plasma_held");
    private static final Vec3 C=new Vec3(.5,.5,.5), Y=new Vec3(0,1,0);
    private static long frames;
    public static long geometryFrames(){return frames;}
    private SkybreakerPlasmaVisual(){}
    public static void submit(PoseStack pose,SubmitNodeCollector collector){
        var mc=Minecraft.getInstance();if(mc.level==null)return;
        double tick=mc.level.getGameTime()+mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        collector.submitCustomGeometry(pose,RenderTypes.lightning(),(p,v)->draw(p.pose(),v,tick));
    }
    private static double signed(RandomSource r){return 2*r.nextDouble()-1;}
    private static Vec3 radial(Vec3 u,Vec3 v,double angle,double r){
        return C.add(u.scale(Math.cos(angle)*r)).add(v.scale(Math.sin(angle)*r));
    }
    private static void draw(Matrix4fc m,VertexConsumer v,double tick){
        frames++;
        for(int i=0;i<5;i++){
            double turn=tick*.038+i*2.399963;
            Vec3 normal=new Vec3(Math.cos(turn)*.70,Math.sin(i*1.83+tick*.043)*.66,Math.sin(turn)*.70).normalize();
            Vec3 u=normal.cross(Math.abs(normal.y)>.92?new Vec3(1,0,0):Y).normalize();
            Vec3 side=normal.cross(u).normalize();
            long time=(long)Math.floor((tick+i*.44)/2.25);
            var r=RandomSource.createThreadLocalInstance(time*188681+i*9187);
            double phase=turn+(i%2==0?tick*.10:-tick*.09)+signed(r)*.21;
            double span=2.35+r.nextDouble()*1.8;
            double radius=.255+.028*Math.sin(i+tick*.12);
            float intensity=(float)(.66+.34*Math.pow(.5+.5*Math.sin(tick*.48+i*1.5),2));
            int steps=10;
            Vec3 previous=radial(u,side,phase,radius);
            for(int j=1;j<=steps;j++){
                double f=(double)j/steps;
                double a=phase+span*f+signed(r)*.105;
                double rr=Math.clamp(radius+signed(r)*.045,.18,.315);
                Vec3 next=radial(u,side,a,rr).add(normal.scale(signed(r)*.035));
                LightningVisuals.segment(m,v,previous,next,(float)(.0065*(1-.28*f)),intensity,true);
                if((j==4||j==8)&&i%2==0){
                    Vec3 bend=C.lerp(next,.64).add(u.scale(signed(r)*.048)).add(side.scale(signed(r)*.055));
                    Vec3 end=C.lerp(next,.37).add(normal.scale(signed(r)*.035));
                    LightningVisuals.segment(m,v,next,bend,.0045f,intensity*.85f,true);
                    LightningVisuals.segment(m,v,bend,end,.0034f,intensity*.73f,true);
                }
                previous=next;
            }
        }
        // Intersecting flashes preserve the compact white-hot core.
        var r=RandomSource.createThreadLocalInstance((long)(tick/2)*19931L);
        for(int i=0;i<3;i++){
            Vec3 a=C.add(signed(r)*.06,signed(r)*.06,signed(r)*.06);
            Vec3 b=C.add(signed(r)*.105,signed(r)*.105,signed(r)*.105);
            LightningVisuals.segment(m,v,a,b,.011f,.88f,true);
        }
    }
}
